package com.music.bitchord.playback

import android.os.SystemClock
import androidx.media3.common.Player
import com.music.bitchord.data.DebugLog as Log
import com.music.bitchord.data.listentogether.spotify.SpotifyJamBridge
import com.music.bitchord.data.listentogether.ListenTogether
import com.music.bitchord.data.listentogether.PartyPlayheadController
import com.music.bitchord.data.listentogether.PartyTrack
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.data.listentogether.partyQueueIndexOf
import com.music.bitchord.data.model.QueueTier
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.sources.TrackMatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs

/**
 * Makes the player obey the party, and the party obey this player.
 *
 * Lives in [PlaybackService] rather than in the UI on purpose: a party has to
 * survive the app being backgrounded and the screen going off, which is most of
 * what listening together actually looks like. Bound to a composable it would
 * desync the moment somebody put their phone down.
 *
 * ## Telling the two directions apart
 *
 * The hard part of this is not moving the playhead, it is knowing *who moved
 * it*. A naive binder that reacts to player events and republishes them ends up
 * echoing its own corrections around the party forever. This one never has to
 * guess, because the two directions arrive through physically different doors:
 *
 *  - **Outbound** is [onLocalIntent], called only from [PlaybackService]'s
 *    `SessionPlayer` — the [androidx.media3.common.ForwardingPlayer] every
 *    *user* action passes through, wherever it came from: the app, the
 *    notification, a headset button, Android Auto. Plus the one thing that is
 *    the user's intent without being their action, the queue moving on by
 *    itself at the end of a track.
 *  - **Inbound** is [reconcile], which writes straight to the ExoPlayer,
 *    underneath that wrapper. So nothing this class does to the player can ever
 *    come back to it as an intent.
 *
 * One deliberate consequence: a pause this app did not ask for — audio focus
 * lost to another app, a call — goes directly to the player and is *not*
 * published. One person taking a call does not stop the music for everyone else.
 *
 * ## Losing the audio to another app
 *
 * That device must then also stop *following*, which is a second thing and not
 * the same one. [reconcile] exists to put a player that is not where the party
 * is back where the party is, and a player silenced by focus loss looks exactly
 * like one that has fallen behind — so it was dutifully seeking it into place
 * and pressing play, which took the audio straight back off whatever the
 * listener had just started. The song they had left came back over the top of
 * it, every seven hundred milliseconds, for as long as they kept trying.
 *
 * So focus loss detaches this device from the party until its own user asks to
 * come back ([focusLost]), and coming back is a catch-up rather than a control
 * ([rejoining]): the gap opened by being away belongs to the device that was
 * away, and publishing it as a seek would haul four other people back to where
 * one of them took a phone call.
 *
 * ## Following in time
 *
 * [reconcile] converges on [ListenTogether.partyPositionMs], which is the
 * party's position translated into this device's own clock. Three details carry
 * most of the weight:
 *
 *  - **Resuming waits for the scheduled start.** The server anchors a resume a
 *    few hundred milliseconds into the future so every device has one instant to
 *    aim at. Calling `play()` as soon as the frame lands would start this device
 *    early by exactly that lead — and being *consistently* early is worse than
 *    being occasionally late, because it is below the drift limit and would
 *    never be corrected. So a resume waits out [ListenTogether.msUntilStart].
 *  - **The playhead is steered, not shoved.** Two devices in one room are heard
 *    as an echo from a few tens of milliseconds apart, so "close enough" is far
 *    tighter than any seek threshold could be without seeking all the time.
 *    [followPlayhead] reads the player ten times a second and hands the error
 *    to a [PartyPlayheadController], which closes small errors by running the
 *    tempo a few percent fast or slow (time-stretched, so the pitch holds) and
 *    only seeks past a few hundred milliseconds — landing ahead by what this
 *    device's seeks have been measured to cost. While it steers it owns the
 *    tempo: the listener's own speed and Skip silence both move the playhead
 *    off the party's clock, and are put back on the way out.
 *  - **A resume is pre-rolled.** During the lead the server gives a resume, the
 *    paused player is seeked to the resume position and buffers there, so the
 *    scheduled instant costs only the output starting.
 *  - **Position is only trusted once the clock is.** Before the first
 *    ping/pong there is no measured offset, so track and play/pause are applied
 *    and the playhead is left alone rather than seeked to a guess.
 */
class PartySync(
    private val scope: CoroutineScope,
    /** Read fresh every time: the service swaps players at a crossfade. */
    private val player: () -> Player?,
) {

    private val jobs = mutableListOf<Job>()
    private var publishJob: Job? = null
    private var startJob: Job? = null

    /**
     * Until when [reconcile] should keep its hands off.
     *
     * Set when this device's user does something. Between the action and the
     * server's echo of it, the party state still describes the world before the
     * button was pressed — reconciling against it in that window would undo the
     * user's own action in front of them.
     */
    private var reconcileQuietUntilMs = 0L

    /**
     * The party seq at which this device's own controls will have all landed.
     *
     * Not "the seq before I published": choosing a track publishes *two*
     * controls, a queue and a track, and the party is in a torn state between
     * them — new queue, old track. Clearing the quiet window on the first one
     * let [reconcile] run against exactly that state and haul the player back
     * off the song the user had just picked. Which is what it did.
     */
    private var awaitPlaybackSeq = Long.MAX_VALUE
    private var awaitQueueSeq = Long.MAX_VALUE

    /** Guards against re-issuing a load for a track already being loaded. */
    private var loadingVideoId: String? = null

    /** Steers the playhead onto the party's. See [followPlayhead]. */
    private val playhead = PartyPlayheadController()

    /**
     * The tempo this class has put on the player while it steers, or null while
     * the player's tempo and Skip silence are the listener's own.
     */
    private var tempoApplied: Float? = null
    private var tempoPlayer: Player? = null

    /**
     * The player took a tempo and kept running at 1x: a bit-perfect output, which
     * hands the stream to the DAC untouched. Corrected by seeking alone from then on.
     */
    private var tempoRefused = false

    /** The jump leads last written to storage; see [followPlayhead]. */
    private var savedSeekLead = 0L
    private var savedStartLead = 0L

    /** What [followPlayhead] last saw it steering, so a change of track or control starts it afresh. */
    private var steeredKey: SteerKey? = null

    /**
     * A resume this device has accepted but not yet performed.
     *
     * Deferring the local `play()` hides the user's intent from the player:
     * [publish] reads `playWhenReady`, which is still false, and would report
     * "same track, still paused" — so the one control the tap existed to send
     * never goes out, the party stays paused, and the only thing that starts
     * anything is the fallback, a second and a half later. This carries the
     * intent across that gap.
     *
     * Stored on [ListenTogether] rather than here so the player screen can draw
     * the wait — see [ListenTogether.awaitingStart]. One field, one writer, so
     * there is no second copy to fall out of step with this one.
     */
    private var deferredPlayPending: Boolean
        get() = ListenTogether.awaitingStart.value
        set(value) = ListenTogether.setAwaitingStart(value)

    /**
     * This device has been silenced by something its user did not ask for.
     *
     * Set when the player gives up audio focus permanently, which is what
     * another app starting playback looks like from here. While it is set this
     * class does nothing at all to the player: not a resume, not a load, not a
     * corrective seek. The party carries on for everybody else; this device is
     * simply no longer one of the places it is coming out of.
     *
     * Cleared by the user asking for the music back, and as a backstop by the
     * player playing again through any route at all.
     */
    @Volatile
    private var focusLost = false

    /**
     * The user has asked to come back after [focusLost], and this device is
     * behind by however long it was away.
     *
     * That gap is this device's to close. Published as a seek — which is what
     * an ordinary resume does, and exactly what it should do — it would drag
     * four other people back to the moment one of them answered a phone call.
     * So a rejoin sends nothing and lets [reconcile] do the catching up.
     */
    @Volatile
    private var rejoining = false

    private var lastPartyCode: String? = null
    private var lastInPartyPlayback = false
    private var reloadOnPartyReturn = false
    private var lastLoggedSeq = -1L

    /** Whether the player was already silenced for a "play from the host only" party. */
    private var silencedForParty = false

    /**
     * The sound has just come back here after following the party in silence, and [reconcile] has
     * not yet checked whether the player it left behind is prepared. See [showPartyTrackSilenced].
     */
    private var leftSilence = false

    fun start() {
        ListenTogether.savedJumpLeads()?.let { (seek, start) ->
            playhead.restoreLeads(seek, start)
            savedSeekLead = playhead.seekLeadMs
            savedStartLead = playhead.startLeadMs
        }
        jobs += scope.launch {
            combine(ListenTogether.state, ListenTogether.soloLocal) { state, solo ->
                ReconcileKey(state.playback.seq, state.queue.seq, state.code, state.clockSynced, solo)
            }
                // A new state, or leaving/joining. Not every field: this exists
                // to react promptly to a control, and the round-trip counter
                // changing is not one.
                .distinctUntilChanged()
                .collect { key ->
                    if (key.seq != lastLoggedSeq) {
                        lastLoggedSeq = key.seq
                        val pb = ListenTogether.state.value.playback
                        Log.d(TAG, "party control ${pb.seq} by ${pb.updatedBy?.take(6)}: playing=${pb.isPlaying} at ${pb.positionMs}ms, starts in ${ListenTogether.msUntilStart()}ms")
                    }
                    val nowInParty = key.code != null
                    val nowInPartyPlayback = nowInParty && !key.soloLocal
                    val wasInParty = lastPartyCode != null
                    lastPartyCode = key.code
                    if (nowInPartyPlayback != lastInPartyPlayback) {
                        val returningFromSolo = wasInParty && nowInParty && lastInPartyPlayback.not() && !key.soloLocal
                        lastInPartyPlayback = nowInPartyPlayback
                        if (nowInPartyPlayback) {
                            if (returningFromSolo) reloadOnPartyReturn = true
                            onEnteredParty()
                        } else {
                            reloadOnPartyReturn = false
                            onLeftParty()
                        }
                    }
                    // Every control this device sent has come back around, so
                    // the party now describes the world the user made — or
                    // somebody else has moved it on past ours, which is equally
                    // a reason to stop holding reconcile off.
                    if (key.seq >= awaitPlaybackSeq && key.queueSeq >= awaitQueueSeq) {
                        reconcileQuietUntilMs = 0L
                    }
                    reconcile()
                }
        }
        jobs += scope.launch {
            while (true) {
                delay(TICK_MS)
                // The screen is the only thing that opens this socket otherwise,
                // and a party outlives the screen. A process restarted by the
                // system into a party it is still a member of has the membership
                // but no connection, and would sit silently out of step; this is
                // what puts it back. Idempotent — it returns immediately when a
                // socket is already up, or when there is no party.
                if (ListenTogether.state.value.inParty) ListenTogether.ensureConnected()
                reconcile()
            }
        }
        jobs += scope.launch {
            while (true) {
                delay(PLAYHEAD_TICK_MS)
                followPlayhead()
            }
        }
    }

    fun stop() {
        jobs.forEach(Job::cancel)
        jobs.clear()
        publishJob?.cancel()
        startJob?.cancel()
    }

    /**
     * The user did something to playback on this device — or the queue moved on
     * by itself, which is the same thing as far as the party is concerned.
     *
     * Debounced, because one gesture is several calls: choosing a track in the
     * app is `setMediaItems` then `prepare` then `play`, and publishing each
     * would put three controls on the wire for one tap.
     */
    fun onLocalIntent() {
        val party = ListenTogether.state.value
        if (!party.inParty || ListenTogether.soloLocal.value) return
        // Nothing this device does while the host holds control is the party's
        // business. [publish] works by diffing this player against the party's
        // state, so without this an unrelated intent arriving later would read
        // a locally paused player as a pause to send to everybody.
        if (party.controlsLocked) return
        // This device is not playing the party, so what its player does is not the party's
        // business, and a silenced player would read as a pause to send to everybody.
        if (!ListenTogether.listenHere.value) return
        // Whatever the user just pressed, they want this device in the party
        // again — so it follows from here, and this one publish is a catch-up
        // rather than a control. See [focusLost].
        if (focusLost) {
            Log.i(TAG, "rejoining the party after losing the audio")
            focusLost = false
            rejoining = true
        }
        // Protects the local queue from a reconcile stomping it mid-drag too,
        // so this is set on every call — including the ones parked below.
        reconcileQuietUntilMs = SystemClock.elapsedRealtime() + INTENT_QUIET_MS
        // Nothing has been published yet, so there is no seq to wait for and
        // the window must not clear on somebody else's control either — it is
        // protecting an action of ours that has not gone out.
        awaitPlaybackSeq = Long.MAX_VALUE
        awaitQueueSeq = Long.MAX_VALUE
        // A row being dragged through the queue calls this once per neighbour
        // it crosses — see [beginQueueDrag]. Parked here rather than published,
        // so the party hears about the reorder once, when the row lands.
        if (queueDragActive) {
            queueDragDirty = true
            publishJob?.cancel()
            return
        }
        publishJob?.cancel()
        publishJob = scope.launch {
            delay(PUBLISH_DEBOUNCE_MS)
            publish()
        }
    }

    /** A queue row started dragging in the UI. See [onLocalIntent]. */
    private var queueDragActive = false

    /** Whether a move landed while [queueDragActive] was true, awaiting [endQueueDrag]. */
    private var queueDragDirty = false

    fun beginQueueDrag() {
        queueDragActive = true
    }

    /** The row was dropped (or the drag cancelled). Flushes anything parked by [onLocalIntent]. */
    fun endQueueDrag() {
        queueDragActive = false
        if (queueDragDirty) {
            queueDragDirty = false
            onLocalIntent()
        }
    }

    /**
     * The player's `playWhenReady` moved, and why.
     *
     * The *why* is the whole reason this exists and is only available here:
     * [Player] has no getter for it, so a pause caused by another app taking
     * the audio is indistinguishable, a tick later, from any other pause. It
     * has to be caught as it happens. See [focusLost].
     */
    fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
        if (playWhenReady) {
            // Audible again by some route — a rejoin, a headset button, the
            // notification. Whatever it was, following the party is right.
            focusLost = false
            return
        }
        if (reason == Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_FOCUS_LOSS &&
            ListenTogether.inPartyPlayback()
        ) {
            Log.i(TAG, "another app took the audio; dropping out of the party until asked back")
            focusLost = true
            deferredPlayPending = false
            startJob?.cancel()
        }
    }

    /**
     * A listener in a locked party has paused their own device.
     *
     * The party plays on without them — that is the whole point of the pause
     * being local — which puts this device in the one state [reconcile] is
     * built to eliminate: the party is playing and this player is not. Left
     * alone, the very next tick would press play again, 700ms after the
     * listener asked for quiet.
     *
     * So while this is set, [reconcile] still follows the party in every
     * respect that is not audible — the track that is loaded, the queue behind
     * it — and simply does not start the player or chase the playhead. Cleared
     * by the listener pressing play, by the party itself pausing, by the lock
     * being lifted, and by leaving; see [clearLocalPauseIfFreed].
     */
    private var locallyPaused = false

    /**
     * Play or pause for a listener whose party is locked to its host.
     *
     * Returns true when it has handled it, which it has whenever the party is
     * locked to somebody else: the press moves this device and nothing else,
     * publishes nothing, and is never deferred to a party that is not waiting
     * on this device for anything.
     *
     * Resuming rejoins wherever the party has *got to* rather than where this
     * listener left off — the radio model, and the only thing that makes sense
     * when the music never stopped for anybody else. That seek is the one this
     * device performs on its own behalf while locked.
     */
    fun onLockedTransport(playing: Boolean): Boolean {
        if (ListenTogether.soloLocal.value) return false
        val party = ListenTogether.state.value
        if (!party.controlsLocked) return false
        val exo = player() ?: return false
        if (playing) {
            locallyPaused = false
            // Nothing to join while the party itself is paused. Starting here
            // would play alone for the one tick it takes [reconcile] to notice
            // and pause again — which is what a listener saw as the music
            // starting and immediately stopping.
            if (!party.playback.isPlaying) return true
            ListenTogether.partyPositionMs()
                ?.takeIf { party.clockSynced }
                ?.let(exo::seekTo)
            exo.play()
        } else {
            locallyPaused = true
            exo.pause()
        }
        return true
    }

    /**
     * What the listener pressed on a device that is only a remote for the party: Play here is off,
     * so this player is loaded and paused and the music comes out of another device.
     *
     * Those presses have to reach the party — acting on this player would start it aloud on a
     * device that was asked to stay quiet, and nobody else would hear of it. Returns true when it
     * has handled the press, which it has whenever this device is such a remote, locked or not: a
     * lock only means the host refuses it, and the press still must not play here.
     */
    fun routeTransport(action: PartyTransport): Boolean {
        val party = ListenTogether.state.value
        if (!party.inParty || ListenTogether.listenHere.value || ListenTogether.soloLocal.value) return false
        if (party.controlsLocked) return true
        // Where the party is heading, not where its last echo left it: two quick presses of
        // "forward" both read the echo before either had come back, and moved it only once.
        val position = ListenTogether.shownPositionMs() ?: party.playback.positionMs
        when (action) {
            PartyTransport.Play -> ListenTogether.play(position)
            PartyTransport.Pause -> ListenTogether.pause(position)
            is PartyTransport.SeekTo -> ListenTogether.seek(action.positionMs.coerceAtLeast(0L))
            is PartyTransport.SeekBy -> ListenTogether.seek((position + action.deltaMs).coerceAtLeast(0L))
            PartyTransport.Next -> ListenTogether.next()
            PartyTransport.Previous -> ListenTogether.previous()
        }
        return true
    }

    /**
     * Drops a local pause that has stopped meaning anything.
     *
     * Only the lock going away does that: the host handing control back, this
     * device becoming the host, or leaving the party. In each the listener is
     * an ordinary member again and [reconcile] resumes owning the player. The
     * player is left exactly as it is either way — the listener asked for
     * quiet, and only the exemption from [reconcile] is what expires.
     *
     * Notably *not* ended by the party pausing. Somebody who muted their own
     * device does not expect it to come back on because the host paused and
     * pressed play again; the pause is theirs until they lift it.
     */
    private fun clearLocalPauseIfFreed(party: ListenTogether.State) {
        if (!locallyPaused) return
        if (!party.controlsLocked) locallyPaused = false
    }

    /**
     * Whether a `play()` from this device should be held back for the party.
     *
     * True means the caller must *not* start the player: this class will, at the
     * instant the server schedules for everyone. That instant is a few hundred
     * milliseconds out, and the difference between honouring it and not is the
     * difference between a party and a device that is permanently ahead of one.
     * Starting here and letting drift correction sort it out does not work —
     * the head start a resume gives the device that issued it is smaller than
     * any drift threshold worth having, so it would never be corrected at all.
     *
     * False whenever the party could not schedule anything — no party, no
     * socket, no measured clock — in which case play behaves exactly as it does
     * outside this feature. The press is never simply swallowed: [reconcile]
     * starts the player on the echo, and [deferredPlayFallback] starts it anyway
     * if that echo never comes.
     */
    fun shouldDeferPlay(): Boolean {
        val party = ListenTogether.state.value
        if (!party.inParty || ListenTogether.soloLocal.value || party.connection != ListenTogether.Connection.LIVE) return false
        if (!party.clockSynced) return false
        // Already going, so there is nothing to hold back: `play()` on a player
        // that never stopped does nothing anywhere, and swallowing it here made
        // it do one thing — arm a wait that nothing can end. Both the things
        // that clear that wait look for a *stopped* player, so neither ever
        // would, and the transport sat under a spinner over music that was
        // playing, for the rest of the party.
        //
        // These calls are ordinary, not a misuse: every path that replaces the
        // current item and restores playback afterwards reads `isPlaying` to
        // decide, and `isPlaying` is false while a player buffers — which is
        // exactly what replacing an item makes it do. A quality upgrade landing
        // mid-track is the common one.
        if (player()?.playWhenReady == true) return false
        deferredPlayPending = true
        deferredPlayFallback()
        return true
    }

    /**
     * The press must do something even if the party cannot answer.
     *
     * A control can be lost, and a socket can be up in name only. Left to the
     * echo alone, that case is a play button that does nothing — far worse than
     * being briefly out of step, and impossible for the listener to diagnose.
     */
    private fun deferredPlayFallback() {
        startJob?.cancel()
        startJob = scope.launch {
            delay(DEFERRED_PLAY_TIMEOUT_MS)
            // Put down whatever happened, including the two outcomes that are
            // not a failure: the player is already going, or there is no player
            // left to start. This flag is what the transport draws as "the
            // party is about to start" — a wait that is over by any route at
            // all has to end here, not only the route this fallback exists for.
            if (!deferredPlayPending) return@launch
            deferredPlayPending = false
            val exo = player() ?: return@launch
            if (!exo.playWhenReady) {
                Log.w(TAG, "party never acknowledged the resume; starting locally")
                exo.play()
            }
        }
    }

    // ------------------------------------------------------------ inbound --

    private fun reconcile() {
        val party = ListenTogether.state.value
        if (!party.inParty || ListenTogether.soloLocal.value) {
            loadingVideoId = null
            focusLost = false
            rejoining = false
            // Nothing is going to schedule a start now, so a resume still
            // waiting on one is never answered — and the player screen would
            // draw that wait forever.
            deferredPlayPending = false
            locallyPaused = false
            leftSilence = false
            reloadOnPartyReturn = false
            return
        }
        // Following the party without playing it here: the music comes out of another device.
        // Nothing is loaded and nothing is started, which is also what spares this device the
        // stream. The player is silenced once on the way in; onLocalIntent is already closed to it
        // by then, so that pause is never mistaken for the listener pausing the party.
        if (!ListenTogether.listenHere.value) {
            deferredPlayPending = false
            if (!silencedForParty) {
                silencedForParty = true
                player()?.let { if (it.playWhenReady) it.pause() }
            }
            showPartyTrackSilenced(party)
            return
        }
        if (silencedForParty) leftSilence = true
        silencedForParty = false
        // Before any of the early returns below, so a local pause cannot
        // outlive the thing it was held against.
        clearLocalPauseIfFreed(party)
        if (SystemClock.elapsedRealtime() < reconcileQuietUntilMs) return
        // Another app has the audio. Following the party from here means seeking
        // this player into place and pressing play, which takes the audio back
        // off whatever the listener just started — so this device follows
        // nothing until its own user asks it to. See [focusLost].
        if (focusLost) return
        val target = party.playback
        val track = target.track ?: run {
            seedEmptyParty(party)
            return
        }
        val exo = player() ?: return

        // Suppressed, not stopped: a notification chime or a short clip holds
        // the audio for a moment and hands it straight back, with `playWhenReady`
        // never going false. The playhead is frozen meanwhile, so it reads as
        // drift that is not there and would be "corrected" by seeking a player
        // nobody can hear. It converges on its own the moment the audio returns.
        if (exo.playbackSuppressionReason != Player.PLAYBACK_SUPPRESSION_REASON_NONE) return

        // Playing something off this device. The party cannot follow a
        // content:// URI and this device should not be yanked off the file
        // somebody deliberately chose, so the two are simply left uncoupled
        // until playback returns to something with a catalogue id.
        if (exo.currentMediaItem?.toSong()?.isDeviceFile() == true) return

        // Back from following in silence, the party's track can already be on the player without
        // ever having been prepared: the silenced path only shows it, and a device that had played
        // nothing since it was opened is idle under it. Matching ids would skip the load, and the
        // play() below does nothing on an idle player, so the device sat "in sync" and mute until
        // the party changed songs. It is loaded properly instead, once.
        val idleAfterSilence = leftSilence && exo.playbackState == Player.STATE_IDLE
        leftSilence = false
        val forceReload = reloadOnPartyReturn
        reloadOnPartyReturn = false
        if (exo.currentMediaItem?.mediaId != track.videoId || idleAfterSilence || forceReload) {
            if (idleAfterSilence || forceReload) loadingVideoId = null
            load(party)
            return
        }
        loadingVideoId = null
        reconcileQueue(party, exo)

        // Muted by its own listener while the party plays on. Everything above
        // this line still applies — the track the party moved to is loaded, the
        // queue behind it is kept — and everything below it is sound: starting
        // the player, and chasing a playhead nobody here can hear.
        if (locallyPaused) {
            // Nothing below here will start this device while the pause holds,
            // so a resume still waiting on the party is never going to be
            // answered — and the transport would draw that wait for as long as
            // the listener stayed muted.
            deferredPlayPending = false
            return
        }

        if (!target.isPlaying) {
            deferredPlayPending = false
            if (exo.playWhenReady) exo.pause()
            // Held where the party paused it, so that everybody resumes from the
            // same place rather than from wherever their own playhead stopped.
            if (abs(exo.currentPosition - target.positionMs) > PAUSED_TOLERANCE_MS) {
                exo.seekTo(target.positionMs)
            }
            return
        }

        // A playing party cannot be joined *in time* without a measured clock:
        // [PartyPlayback.positionMs] is the position at an anchor that may be
        // minutes old, so seeking to it unsynced would land this device wherever
        // the song was when the last control happened.
        //
        // What that does not justify is withholding the track. This gate used to
        // sit above the load above, so a device joining a party that was already
        // playing put nothing on its player at all and showed "nothing playing"
        // until the first pong landed. Loading needs no clock; only the position
        // does — and [load] prepares without starting for exactly that reason.
        if (!party.clockSynced) return

        // Safe to read as a real position from here down: the party is playing
        // and the clock has been measured, both checked above.
        val want = ListenTogether.partyPositionMs()
        if (!exo.playWhenReady) {
            val now = SystemClock.elapsedRealtime()
            val wait = ListenTogether.msUntilStart()
            if (wait > 0) {
                // The party's resume is scheduled, not immediate. The lead is
                // spent getting ready: the player goes to where the party will
                // start, plus what starting the output has been measured to
                // cost here, and buffers there — so the instant itself only has
                // to press play. Repeated on every pass through here, harmlessly:
                // it seeks only when it is not already there.
                val at = playhead.aim(target.positionMs, PartyPlayheadController.Jump.START, now) +
                    ListenTogether.outputDelayMs.value
                if (abs(exo.currentPosition - at) > PREROLL_TOLERANCE_MS) exo.seekTo(at)
                // Wake up for it rather than waiting for the next tick, which
                // could be most of a tick late — and late is what this avoids.
                startJob?.cancel()
                startJob = scope.launch {
                    delay(wait)
                    reconcile()
                }
                return
            }
            if (want != null) {
                val at = playhead.aim(want, PartyPlayheadController.Jump.START, now) +
                    ListenTogether.outputDelayMs.value
                // Pre-rolled, it is already there; a start that comes late, or
                // with nothing scheduled, is put there now.
                if (abs(exo.currentPosition - at) > PREROLL_TOLERANCE_MS) exo.seekTo(at)
            }
            deferredPlayPending = false
            startJob?.cancel()
            exo.play()
            return
        }

        // Playing, in a party that is playing: whatever start this device was
        // waiting to be allowed to make has been made. Cleared here as well as
        // in the branch above, because the player can reach this line already
        // going — a resume that was never withheld in the first place — and
        // that branch is the only other place that puts the wait down.
        //
        // Where it is against the party is [followPlayhead]'s, on its own
        // faster tick.
        deferredPlayPending = false
    }

    /**
     * Keeps the playing player on the party's playhead, ten times a second.
     *
     * Only in the one state where there is a playhead to follow and a sound to
     * align: in a party that is playing, sounding here, on the party's track,
     * started, with a measured clock and nothing of the listener's own holding
     * it off. Anywhere else the controller is told the readings stopped meaning
     * anything, and the tempo goes back to 1x — or, outside a party sounding
     * here, back to the listener's own.
     *
     * The error read is what is *heard*: the player's position, which ExoPlayer
     * takes from the audio timestamp of the frame at the output, less the delay
     * this device's listener has told it the rest of their output adds.
     */
    private fun followPlayhead() {
        val party = ListenTogether.state.value
        val exo = player() ?: return
        if (!party.inParty || !ListenTogether.listenHere.value) {
            releaseTempo(exo)
            playhead.reset()
            steeredKey = null
            tempoRefused = false
            return
        }
        // In a party that sounds here the party's clock is the only one: the
        // listener's speed and Skip silence would both carry the playhead off it.
        holdTempo(exo, tempoApplied ?: 1f)

        val target = party.playback
        val track = target.track
        val now = SystemClock.elapsedRealtime()
        val steering = track != null &&
            target.isPlaying &&
            party.clockSynced &&
            !focusLost &&
            !locallyPaused &&
            now >= reconcileQuietUntilMs &&
            exo.playWhenReady &&
            exo.currentMediaItem?.mediaId == track.videoId &&
            exo.playbackSuppressionReason == Player.PLAYBACK_SUPPRESSION_REASON_NONE
        if (!steering) {
            holdTempo(exo, 1f)
            playhead.discontinuity()
            steeredKey = null
            return
        }
        val key = SteerKey(track!!.videoId, exo.currentMediaItemIndex)
        if (key != steeredKey) {
            steeredKey = key
            playhead.discontinuity()
        }
        // Buffering: `currentPosition` is where it will resume, not where it is,
        // so nothing read now is an error. What was read before is stale too.
        if (exo.playbackState != Player.STATE_READY) {
            playhead.interrupted()
            return
        }
        // Asked for a tempo and still at 1x: this output will not stretch.
        tempoApplied?.let { asked ->
            if (!tempoRefused && asked != 1f && abs(exo.playbackParameters.speed - asked) > 0.0005f) {
                Log.i(TAG, "the output ignores tempo; following the party by seeking alone")
                tempoRefused = true
            }
        }
        val want = ListenTogether.partyPositionMs() ?: return
        val heard = exo.currentPosition - ListenTogether.outputDelayMs.value
        val step = playhead.step(now, heard, want, canTrim = !tempoRefused)
        step.seekToMs?.let { at ->
            Log.i(TAG, "seeking onto the party: ${step.errorMs?.toLong()}ms out, landing ${at - want}ms ahead")
            exo.seekTo(at + ListenTogether.outputDelayMs.value)
        }
        val tempo = if (tempoRefused) 1f else step.tempo.toFloat()
        if (tempo != 1f && tempo != tempoApplied) {
            Log.d(TAG, "${step.errorMs?.toLong()}ms out; running at ${tempo}x to close it")
        }
        holdTempo(exo, tempo)
        ListenTogether.setSyncErrorMs(step.errorMs?.toLong())
        // Kept for the next party, once they have moved enough to be worth a write.
        if (abs(playhead.seekLeadMs - savedSeekLead) > LEAD_SAVE_STEP_MS ||
            abs(playhead.startLeadMs - savedStartLead) > LEAD_SAVE_STEP_MS
        ) {
            savedSeekLead = playhead.seekLeadMs
            savedStartLead = playhead.startLeadMs
            ListenTogether.saveJumpLeads(savedSeekLead, savedStartLead)
        }
    }

    /** Puts [tempo] on the player, with Skip silence off, if it is not on already. */
    private fun holdTempo(exo: Player, tempo: Float) {
        // The service swaps players; a new one starts at the listener's settings.
        if (tempoPlayer !== exo) {
            tempoPlayer = exo
            tempoApplied = null
        }
        if (tempoApplied == tempo) return
        if (tempoApplied == null) (exo as? androidx.media3.exoplayer.ExoPlayer)?.skipSilenceEnabled = false
        tempoApplied = tempo
        exo.setPlaybackSpeed(tempo)
    }

    /** Hands the tempo and Skip silence back to the listener's settings. */
    private fun releaseTempo(exo: Player) {
        if (tempoApplied == null) return
        tempoApplied = null
        ListenTogether.setSyncErrorMs(null)
        exo.setPlaybackSpeed(AppSettings.playbackSpeed.value)
        (exo as? androidx.media3.exoplayer.ExoPlayer)?.skipSilenceEnabled = AppSettings.skipSilence.value
    }

    /** Whether the party owns the player's tempo right now; the service's settings stay off it meanwhile. */
    fun ownsTempo(): Boolean = tempoApplied != null

    /**
     * Puts the party's running order on this player and starts at its position.
     *
     * The queue comes across as well as the track so that next and previous
     * work locally and so that the next track is prefetched — a device that had
     * only the current song would stall at every change while it resolved a
     * stream from cold.
     */
    private fun load(party: ListenTogether.State) {
        val track = party.playback.track ?: return
        if (loadingVideoId == track.videoId) return
        loadingVideoId = track.videoId

        scope.launch {
            // The queue is only usable if the track is actually in it. It may
            // not be: the queue and the track are two controls, and between them
            // the party holds a new running order with the old song still
            // current. `indexOfFirst(...).coerceAtLeast(0)` turned that
            // not-found into index 0 and played whatever happened to be first —
            // a different song entirely, with nothing on screen to explain it.
            // Falling back to the track alone is always right; falling back to
            // position zero never is.
            val partyQueue = party.queue.items
            val index = partyQueueIndexOf(party.queue, party.playback, track.videoId)
            val queue = if (index >= 0) partyQueue else listOf(track)
            val startIndex = if (index >= 0) index else 0
            // Off the main thread: building an item resolves artwork sizes and
            // asks [com.music.bitchord.download.Downloads] whether each track is
            // already on disk, which is a stat per downloaded song. See
            // [MediaController.playSongs], which moves it for the same reason.
            val items = withContext(Dispatchers.Default) { queue.map { it.toSong().toMediaItem() } }
            val exo = player()
            if (exo == null) {
                // Nothing was applied, so the next tick has to be free to try
                // again rather than believing this track is already on its way.
                loadingVideoId = null
                return@launch
            }
            // Read after the build, not before: assembling a long queue takes
            // real time, and the party's playhead has moved on by exactly that
            // much. Taken beforehand, every track change would start this device
            // a little behind and then be hauled forward by a correcting seek.
            val startAt = ListenTogether.partyPositionMs() ?: party.playback.positionMs
            exo.setMediaItems(items, startIndex, startAt)
            exo.prepare()
            // Not started here even when the party is playing: the resume may be
            // scheduled a moment out, and [reconcile] owns that wait. Preparing
            // now is what makes this device ready to hit that instant.
            //
            // Nor started on an unmeasured clock, which is the state a device
            // joining a playing party is in: [ListenTogether.partyPositionMs]
            // falls back to the server's reading at the moment it sent the frame
            // and [ListenTogether.msUntilStart] answers 0, so starting here would
            // begin at a position nobody has checked. The track is loaded and on
            // screen either way; the pong is moments out, and the [reconcile]
            // below starts it the instant the clock lands.
            if (party.playback.isPlaying &&
                party.clockSynced &&
                ListenTogether.msUntilStart() <= 0L
            ) {
                exo.play()
            }
            reconcile()
        }
    }

    // ----------------------------------------------------------- outbound --

    private fun publish() {
        val party = ListenTogether.state.value
        if (!party.inParty) return
        // Coming back from having lost the audio. This device is behind, and
        // possibly on a track the party left minutes ago — everything it could
        // say right now is stale, and every one of those is a control that would
        // move four other people backwards. So it says nothing and lets
        // [reconcile], which is no longer held off, bring it to the party.
        if (rejoining) {
            rejoining = false
            reconcileQuietUntilMs = 0L
            return
        }
        val exo = player() ?: return
        val song = exo.currentMediaItem?.toSong() ?: return
        // A file on this device is not something a party can play: it is
        // identified by a content:// or file:// URI that means nothing anywhere
        // else, and handing one out would have every other member fail to
        // resolve it. So local playback simply says nothing, and [reconcile]
        // leaves this device alone while it lasts — the party carries on with
        // what it was doing, and normal service resumes on the next track that
        // has a catalogue id. A *downloaded* track is not this case: it has a
        // real id and everybody else can stream it perfectly well.
        if (song.isDeviceFile()) return
        val track = song.toPartyTrack(exo.duration)
        val position = exo.currentPosition.coerceAtLeast(0L)
        // What the user asked for, which during a deferred resume is not what
        // the player is doing yet — that is the whole point of the deferral.
        val wantsPlaying = deferredPlayPending || exo.playWhenReady
        // A player already sounding does not wait for the start the server
        // schedules, so what it sends has to be where it will be by then —
        // see [ListenTogether.controlLeadMs]. A resume is not this: it is held
        // back to that start (deferredPlayPending), and sends where it stands.
        val sounding = exo.playWhenReady && !deferredPlayPending
        val sentPosition = if (sounding) position + ListenTogether.controlLeadMs() else position
        val basePlayback = party.playback.seq
        val baseQueue = party.queue.seq
        var playbackControls = 0
        var queueControls = 0

        // Compared by id first, which is a plain field read per item. Building
        // the full list is not — it parses a metadata bundle per track — and
        // this runs on every pause and every seek, on a queue that can be
        // hundreds long.
        val allItems = (0 until exo.mediaItemCount).map { exo.getMediaItemAt(it) }
        val rawLocalItems = allItems.filterNot { it.mediaId.isDeviceUri() }

        val rawTrackIndex = indexWithoutDeviceFiles(allItems.map { it.mediaId }, exo.currentMediaItemIndex)
        val localItems = if (rawTrackIndex >= 0) {
            val pastAndCurrent = rawLocalItems.subList(0, rawTrackIndex + 1)
            val upcoming = rawLocalItems.subList(rawTrackIndex + 1, rawLocalItems.size)
                .filter { it.queueTier != QueueTier.CONTEXT }
            pastAndCurrent + upcoming
        } else {
            rawLocalItems.filter { it.queueTier != QueueTier.CONTEXT }
        }

        val localIds = localItems.map { it.mediaId }
        val trackIndex = if (rawTrackIndex >= 0) rawTrackIndex else localIds.indexOf(track.videoId)
        val clampedIds = if (trackIndex >= 0) {
            val upcomingEnd = (trackIndex + 1 + MAX_PARTY_UPCOMING_QUEUE).coerceAtMost(localIds.size)
            localIds.subList(0, upcomingEnd)
        } else {
            localIds.take(1 + MAX_PARTY_UPCOMING_QUEUE)
        }

        // Covers the ways a running order changes without the playhead moving —
        // Play next, Add to queue, removing a row, dragging one. Before this,
        // none of them reached the party and its copy of the queue silently went
        // stale until the next track change happened to rebuild it.
        val partyIndex = partyQueueIndexOf(party.queue, party.playback, party.playback.track?.videoId)
        val upcomingPartyTracks = if (partyIndex >= 0) {
            party.queue.items.drop(partyIndex + 1)
        } else {
            emptyList()
        }

        val partyIds = party.queue.items.map(PartyTrack::videoId)
        if (party.playback.track?.videoId != track.videoId && clampedIds.size == 1 && upcomingPartyTracks.isNotEmpty()) {
            val toPreserve = upcomingPartyTracks
                .filterNot { it.fromAutoplay }
                .take(MAX_PARTY_UPCOMING_QUEUE)
            if (exo.mediaItemCount == 1 && toPreserve.isNotEmpty()) {
                exo.addMediaItems(toPreserve.map { it.toSong().toMediaItem() })
            }
            val queue = listOf(track) + toPreserve
            ListenTogether.setQueue(queue, 0)
            queueControls++
        } else if (clampedIds != partyIds) {
            val singleMove = if (partyIds.size == clampedIds.size && trackIndex >= 0 && trackIndex < partyIds.size && partyIds[trackIndex] == clampedIds[trackIndex]) {
                detectSingleMove(partyIds, clampedIds)
            } else {
                null
            }

            if (singleMove != null && singleMove.fromIndex > trackIndex && singleMove.toIndex > trackIndex) {
                ListenTogether.queueMove(singleMove.fromIndex, singleMove.toIndex, singleMove.videoId)
                queueControls++
            } else {
                val countToTake = clampedIds.size
                val queue = (0 until countToTake)
                    .map { localItems[it].toSong() }
                    .filterNot(Song::isDeviceFile)
                    .map { it.toPartyTrack(0L) }
                ListenTogether.setQueue(queue, trackIndex)
                queueControls++
            }
        }

        when {
            party.playback.track?.videoId != track.videoId -> {
                // After the queue, never before: a track change that arrives
                // pointing into a running order nobody has yet is the bug that
                // played the wrong song.
                ListenTogether.setTrack(track, sentPosition, wantsPlaying)
                playbackControls++
                if (SpotifyJamBridge.isBridgeActive) {
                    SpotifyJamBridge.onLocalTrackChanged(song, position, wantsPlaying)
                }
            }
            party.playback.isPlaying != wantsPlaying -> {
                if (wantsPlaying) ListenTogether.play(position) else ListenTogether.pause(position)
                playbackControls++
                if (SpotifyJamBridge.isBridgeActive) {
                    if (wantsPlaying) SpotifyJamBridge.onLocalPlay(position) else SpotifyJamBridge.onLocalPause(position)
                }
            }
            // Same track, same playing state — so what the user did was move
            // the playhead. Unless it did not move far, in which case this is
            // not a seek at all.
            //
            // The case that matters is two devices reaching the end of a track
            // at the same moment: both report the advance, the second one finds
            // the party already on the new track and would otherwise publish its
            // own position as a seek — which drags the first device, which
            // republishes, and so on. Nobody asked for any of it.
            else -> {
                val partyPosition = ListenTogether.partyPositionMs()
                if (partyPosition == null || abs(position - partyPosition) > SEEK_REPORT_FLOOR_MS) {
                    ListenTogether.seek(sentPosition)
                    playbackControls++
                    if (SpotifyJamBridge.isBridgeActive) {
                        SpotifyJamBridge.onLocalSeek(position)
                    }
                }
            }
        }

        // The party has caught up with this device once every control sent has
        // come back around. Nothing sent means nothing to wait for, and the
        // quiet window should stop holding reconcile off immediately.
        awaitPlaybackSeq = basePlayback + playbackControls
        awaitQueueSeq = baseQueue + queueControls
        if (playbackControls == 0 && queueControls == 0) reconcileQuietUntilMs = 0L
    }

    /**
     * Hands a party with nothing in it the music this device is already playing.
     *
     * A party is created empty, and [publish] only ever runs off something the
     * user did — creating a party is not one of those. So a host who was
     * listening when they created it had a party that claimed nothing was
     * playing until they next touched the transport, and anybody who joined in
     * that window arrived to an empty party while the host carried on listening.
     *
     * Only the host, and only while the party has no track of its own. The
     * first keeps it deterministic: several people can arrive already playing
     * different things, and with exactly one device allowed to seed there is no
     * race for the last write to win. The second means this stops the instant
     * the party has music. Neither takes anything away — a listener who presses
     * play still publishes through [onLocalIntent], exactly as before.
     *
     * Called from [reconcile] rather than from [onEnteredParty] so it is retried
     * on the next tick: being in a party and having a socket to say so on are
     * two different moments, and a control sent before the second is dropped
     * without a word.
     */
    private fun seedEmptyParty(party: ListenTogether.State) {
        if (party.connection != ListenTogether.Connection.LIVE) return
        if (party.you?.isHost != true) return
        val exo = player() ?: return
        // The same two things [publish] would refuse to say anything about: an
        // empty player, and a file that only exists on this phone.
        val song = exo.currentMediaItem?.toSong() ?: return
        if (song.isDeviceFile()) return
        Log.i(TAG, "seeding the new party with what this device is already playing")
        val currentIndex = exo.currentMediaItemIndex
        if (currentIndex >= 0 && currentIndex + 1 < exo.mediaItemCount) {
            val toKeep = (currentIndex + 1 until exo.mediaItemCount)
                .map { exo.getMediaItemAt(it) }
                .filter { it.queueTier != QueueTier.CONTEXT }
            if (toKeep.size != exo.mediaItemCount - (currentIndex + 1)) {
                exo.replaceMediaItems(currentIndex + 1, exo.mediaItemCount, toKeep)
            }
        }
        publish()
    }

    /**
     * With Play here off the player loads nothing, so without this it keeps showing whatever this
     * device had before the party — its own queue and track — while the party plays elsewhere. The
     * party's current track goes in paused: the item is set but never prepared, so nothing streams.
     *
     * The party's queue goes in with it — what was played before and what comes next, AutoPlay's
     * suggestions included — because the queue screen and the next and previous buttons read this
     * player. Without it a listener sees an empty AutoPlay and cannot skip.
     */
    private fun showPartyTrackSilenced(party: ListenTogether.State) {
        // What this device asked for until the party has done it: the party's own state lags the
        // press by a round trip, and following it put the song and the bar back where they were.
        val track = ListenTogether.shownTrack() ?: return
        val exo = player() ?: return
        val position = (ListenTogether.shownPositionMs() ?: 0L).coerceAtLeast(0L)
        if (exo.currentMediaItem?.mediaId == track.videoId) {
            // Same track: only the position has to follow the party. Nothing is prepared here, so
            // the seek only moves the paused position and never starts a stream.
            if (abs(exo.currentPosition - position) > DRIFT_LIMIT_MS) {
                exo.seekTo(position)
            }
        } else {
            val queue = party.queue.items
            val index = partyQueueIndexOf(party.queue, party.playback, track.videoId)
            if (index >= 0) {
                val from = (index - SILENCED_HISTORY).coerceAtLeast(0)
                exo.setMediaItems(
                    queue.subList(from, index + 1).map { it.toSong().toMediaItem() },
                    index - from,
                    position,
                )
            } else {
                exo.setMediaItem(track.toSong().toMediaItem(), position)
            }
        }
        reconcileQueue(party, exo)
    }

    private fun onEnteredParty() {
        val exo = player() ?: return
        Log.i(TAG, "entered party, stashing personal queue")
        PartyPersonalQueueStash.stashFromPlayer(exo)
    }

    private fun onLeftParty() {
        Log.i(TAG, "left party, restoring personal queue if stashed")
        loadingVideoId = null
        focusLost = false
        rejoining = false
        val stashed = PartyPersonalQueueStash.load()
        if (stashed != null) {
            val exo = player() ?: return
            val items = stashed.songs.map { it.toMediaItem() }
            exo.setMediaItems(items, stashed.index, stashed.positionMs)
            exo.prepare()
            if (stashed.wasPlaying) {
                exo.play()
            } else {
                exo.pause()
            }
            PartyPersonalQueueStash.clear()
        } else if (ListenTogether.soloLocal.value) {
            val exo = player() ?: return
            exo.pause()
            exo.clearMediaItems()
        }
    }

    private fun reconcileQueue(party: ListenTogether.State, exo: Player) {
        val partyQueue = party.queue.items
        if (partyQueue.isEmpty()) return

        val currentIndex = exo.currentMediaItemIndex
        val currentMediaId = exo.currentMediaItem?.mediaId ?: return
        val partyIndex = partyQueueIndexOf(party.queue, party.playback, currentMediaId)
        if (partyIndex < 0) return

        val desiredUpcoming = partyQueue.subList(partyIndex + 1, partyQueue.size).take(MAX_PARTY_UPCOMING_QUEUE)
        val desiredUpcomingIds = desiredUpcoming.map { it.videoId }

        val localUpcomingIds = (currentIndex + 1 until exo.mediaItemCount).map {
            exo.getMediaItemAt(it).mediaId
        }

        if (localUpcomingIds != desiredUpcomingIds) {
            // The normal case (a listener or AutoPlay appending a song) must
            // never rewrite the timeline. Adding after the active item keeps
            // its decoder and audio renderer untouched on every device.
            if (desiredUpcomingIds.startsWith(localUpcomingIds)) {
                exo.addMediaItems(desiredUpcoming.drop(localUpcomingIds.size).map { it.toSong().toMediaItem() })
                return
            }

            // Likewise, trimming only the tail leaves the active source alone.
            if (localUpcomingIds.startsWith(desiredUpcomingIds)) {
                exo.removeMediaItems(currentIndex + 1 + desiredUpcomingIds.size, exo.mediaItemCount)
                return
            }

            val singleMove = if (localUpcomingIds.size == desiredUpcomingIds.size) {
                detectSingleMove(localUpcomingIds, desiredUpcomingIds)
            } else {
                null
            }

            if (singleMove != null) {
                exo.moveMediaItem(
                    currentIndex + 1 + singleMove.fromIndex,
                    currentIndex + 1 + singleMove.toIndex,
                )
            } else {
                // One atomic timeline edit. Removing and then adding the tail
                // creates an empty intermediate timeline, which can briefly
                // rebuffer or interrupt the current renderer on some devices.
                // The active item is deliberately outside this replacement.
                exo.replaceMediaItems(
                    currentIndex + 1,
                    exo.mediaItemCount,
                    desiredUpcoming.map { it.toSong().toMediaItem() },
                )
            }
        }
    }

    private fun <T> List<T>.startsWith(prefix: List<T>): Boolean =
        size >= prefix.size && prefix.indices.all { this[it] == prefix[it] }

    /**
     * The fields of the party that a reconcile actually turns on.
     *
     * [clockSynced] earns its place: the first pong is what lets a device that
     * joined a playing party seek and start, and without it here that moment
     * raises no state this collector can see — leaving the blind [TICK_MS] poll
     * to notice, up to a tick late.
     */
    /** What is being steered: a new track, or the same one again further down the queue, starts over. */
    private data class SteerKey(val videoId: String, val index: Int)

    private data class ReconcileKey(
        val seq: Long,
        val queueSeq: Long,
        val code: String?,
        val clockSynced: Boolean,
        val soloLocal: Boolean,
    )

    private companion object {
        const val TAG = "PartySync"

        /**
         * How often the playhead is checked against the party's.
         *
         * Frequent enough that a device coming back from a stall is corrected
         * within about a second, and cheap: in-process field reads off the
         * ExoPlayer, no binder call and no allocation on the quiet path.
         */
        const val TICK_MS = 700L

        /**
         * How often [followPlayhead] reads the player. Densely enough that the
         * highest and lowest of a few seconds' readings are the real extremes of
         * a sawtoothing position (see [PartyPlayheadController]), and still only
         * a few field reads off the ExoPlayer.
         */
        const val PLAYHEAD_TICK_MS = 100L

        /**
         * How far a silenced player — one following the party without playing
         * it — may sit from the party before it is moved. Nobody hears it, so
         * this only keeps the screen honest.
         */
        const val DRIFT_LIMIT_MS = 1_200L

        /**
         * How close a pre-rolled player has to be to the start it was put at to
         * be started as it is, rather than seeked again at the instant of the
         * start — which would spend that instant rebuffering.
         */
        const val PREROLL_TOLERANCE_MS = 30L

        /** How far a learned jump lead moves before it is written down again. */
        const val LEAD_SAVE_STEP_MS = 20L

        /** Tracks played before the current one that a device only following the party keeps in its queue. */
        const val SILENCED_HISTORY = 20

        /** While paused there is nothing to hear, so the playhead can be exact. */
        const val PAUSED_TOLERANCE_MS = 400L

        /**
         * Below this, a difference from the party's playhead is not a seek
         * anybody performed — it is two devices being normally, slightly apart.
         */
        const val SEEK_REPORT_FLOOR_MS = 1_000L

        /** How long a deferred resume waits for the party before giving up on it. */
        const val DEFERRED_PLAY_TIMEOUT_MS = 1_800L

        /**
         * Long enough to coalesce the burst one tap makes — choosing a track
         * is `setMediaItems`, `prepare`, `play` within a few milliseconds —
         * and no longer, because a resume is held until this has elapsed and
         * every millisecond here is silence after the button was pressed.
         */
        const val PUBLISH_DEBOUNCE_MS = 120L

        /**
         * How long a local action is protected from being reconciled away.
         *
         * Generous window (4500ms) to accommodate high latency (800ms-1000ms+)
         * before server WebSocket echoes arrive. Cleared as soon as seq >= awaitPlaybackSeq && queueSeq >= awaitQueueSeq.
         */
        const val INTENT_QUIET_MS = 4_500L

    }

    /**
     * Maximum upcoming tracks in a party queue excluding the currently playing one: what the party's
     * server announced (500 on this fork's, 25 on the original), so a long queue is not cut to 25.
     */
    private val MAX_PARTY_UPCOMING_QUEUE: Int get() = ListenTogether.maxUpcomingQueue()
}

/**
 * What the party needs to know about a track: enough to name it and show it.
 *
 * Everything else about how this device is playing it — which source answered,
 * at what quality, from the network or from a download — stays here, which is
 * what lets two people in a party be on different sources and still be in the
 * same place in the same song.
 */
/**
 * Whether this is a file on the device rather than a track from a catalogue.
 *
 * Asked of the *id*, not of where the bytes are coming from, and the difference
 * matters: a downloaded catalogue track also plays off disk, but it has a real
 * id, so every other device in the party can find and stream it. Only something
 * whose whole identity is a `content://` or `file://` URI is unshareable — that
 * URI names a row in this device's media store and nothing at all anywhere else.
 */
private fun Song.isDeviceFile(): Boolean = videoId.isDeviceUri()

private fun String.isDeviceUri(): Boolean = startsWith("content://") || startsWith("file://")

/**
 * Where the item at [currentIndex] lands once this device's own files are left
 * out of [mediaIds], or -1 when it is one of them.
 *
 * By position, never by id: the timeline is the party's queue, history and all,
 * so a song queued again is in it twice. Looking it up by id found the played
 * copy, and the next publish pointed the whole party back at it.
 */
internal fun indexWithoutDeviceFiles(mediaIds: List<String>, currentIndex: Int): Int {
    if (currentIndex !in mediaIds.indices || mediaIds[currentIndex].isDeviceUri()) return -1
    return mediaIds.subList(0, currentIndex).count { !it.isDeviceUri() }
}

internal fun Song.toPartyTrack(playerDurationMs: Long): PartyTrack = PartyTrack(
    videoId = videoId,
    title = title,
    artist = artist,
    thumbnailUrl = thumbnailUrl,
    // The player's own figure when it has one, since it comes from the decoder;
    // otherwise what the row that queued the track claimed.
    durationMs = playerDurationMs.takeIf { it > 0L }
        ?: TrackMatcher.secondsOf(durationText)?.let { it * 1000L },
    fromAutoplay = fromAutoplay,
)

/** A transport press that [PartySync.routeTransport] sends to the party instead of the local player. */
sealed interface PartyTransport {
    data object Play : PartyTransport
    data object Pause : PartyTransport
    data class SeekTo(val positionMs: Long) : PartyTransport
    data class SeekBy(val deltaMs: Long) : PartyTransport
    data object Next : PartyTransport
    data object Previous : PartyTransport
}

internal fun PartyTrack.toSong(): Song = Song(
    videoId = videoId,
    title = title,
    artist = artist,
    thumbnailUrl = thumbnailUrl,
    // Not cosmetic: this is what a cross-source match is made on, so a device
    // whose sources differ from the sender's needs it to find the same
    // recording. See [Song.matchQuery].
    durationText = durationMs?.let { ms ->
        val total = ms / 1000
        "%d:%02d".format(total / 60, total % 60)
    },
    queueTier = if (fromAutoplay) QueueTier.AUTOPLAY else QueueTier.USER_QUEUE,
)

internal data class QueueMoveDelta(
    val fromIndex: Int,
    val toIndex: Int,
    val videoId: String,
)

/**
 * Detects if [newList] is the result of moving exactly one item in [oldList].
 * If so, returns the from and to indices (offset by [baseOffset]) and the item's id.
 * Returns null if the lists cannot be explained by a single move.
 */
internal fun detectSingleMove(
    oldList: List<String>,
    newList: List<String>,
    baseOffset: Int = 0,
): QueueMoveDelta? {
    if (oldList.size != newList.size || oldList == newList || oldList.isEmpty()) return null
    if (oldList.groupingBy { it }.eachCount() != newList.groupingBy { it }.eachCount()) return null

    for (from in oldList.indices) {
        val item = oldList[from]
        val withoutItem = oldList.toMutableList().apply { removeAt(from) }
        for (to in oldList.indices) {
            if (from == to) continue
            val simulated = withoutItem.toMutableList().apply { add(to, item) }
            if (simulated == newList) {
                return QueueMoveDelta(
                    fromIndex = baseOffset + from,
                    toIndex = baseOffset + to,
                    videoId = item,
                )
            }
        }
    }
    return null
}
