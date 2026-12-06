package com.music.bitchord.desktop

import com.music.bitchord.data.listentogether.PartyPlayheadController
import com.music.bitchord.data.listentogether.PartyTrack
import com.music.bitchord.data.listentogether.partyQueueIndexOf
import com.music.bitchord.data.listentogether.partyUpcomingAfter
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.model.QueueTier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Keeps this device's playback and the party's in step, ported from Android's `PartySync`.
 *
 * The two directions are deliberately separate, and never meet:
 *
 *  - **Outbound** is [onLocalIntent]: something the listener asked for here becomes a control the
 *    party is told about.
 *  - **Inbound** is [reconcile]: it writes to the engine directly, so nothing this class does to
 *    playback can come back round as an intent and be republished.
 *
 * Three details carry most of the weight, and each is a correction of something that reads as a
 * bug without it:
 *
 *  - **Resuming waits for the scheduled start.** The server anchors a resume slightly in the
 *    future so every device has one instant to aim at. Playing the moment the frame lands would
 *    start this device early by exactly that lead — and being *consistently* early is worse than
 *    occasionally late, because it sits under the drift limit and is never corrected.
 *  - **The playhead is steered, not shoved.** [followPlayhead] reads the engine ten times a second
 *    and a [PartyPlayheadController] closes small errors with a tempo a few percent off 1x
 *    (time-stretched, so the pitch holds), seeking only past a few hundred milliseconds and landing
 *    ahead by what this computer's seeks have been measured to cost. While it steers, the engine
 *    renders the party's tempo instead of the listener's speed, with Skip silence off.
 *  - **A resume is pre-rolled.** During the lead the server gives a resume, the paused engine is
 *    put where the party will start, so the instant itself only has to start the output.
 *  - **Position is only trusted once the clock is.** Before the first ping/pong there is no
 *    measured offset, so the track and play/pause are applied and the playhead is left alone
 *    rather than seeked to a guess.
 *
 * What Android has and this does not is audio focus: a desktop does not lose its audio to a phone
 * call, so there is no detach-and-rejoin here. If that changes the Android class is the reference.
 */
internal class DesktopPartySync(
    private val scope: CoroutineScope,
    private val engine: DesktopPlaybackEngine,
    /**
     * Puts the party's track on this device, resolving a stream for it: the party's running order
     * and the index of the track within it, as the phone's `PartySync.load` takes them.
     */
    private val playTrack: (queue: List<PartyTrack>, index: Int) -> Unit,
    /** The visible desktop queue, used to publish queue edits with playback intents. */
    private val localQueue: () -> Pair<List<Song>, Int> = { emptyList<Song>() to -1 },
    /**
     * Puts the party's upcoming tracks after the one playing here, without feeding them back
     * through [onLocalIntent] — the phone's `reconcileQueue`.
     */
    private val applyPartyUpcoming: (List<PartyTrack>) -> Unit = {},
    private val applyPartyAutoplay: (Boolean) -> Unit = {},
    private val onEnteredParty: () -> Unit = {},
    private val onLeftParty: () -> Unit = {},
) {

    private val jobs = mutableListOf<Job>()
    private var startJob: Job? = null
    private var publishJob: Job? = null

    private var loadingVideoId: String? = null

    /** Steers the playhead onto the party's. See [followPlayhead]. */
    private val playhead = PartyPlayheadController()

    /** The tempo put on the engine while steering, or null while its speed is the listener's own. */
    private var tempoApplied: Float? = null

    /** What [followPlayhead] last saw it steering, so a new track starts it afresh. */
    private var steeredVideoId: String? = null

    /** The error at the last seek, and how many in a row left it no smaller: see [followPlayhead]. */
    private var lastSeekErrorMs = 0L
    private var futileSeeks = 0
    private var seeksPausedUntilMs = 0L

    /** The jump leads last written to storage. */
    private var savedSeekLead = 0L
    private var savedStartLead = 0L
    /**
     * The seqs the party reaches once every control this device last sent has come back round.
     * Until then a reconcile would undo the very thing the listener just did; past them the quiet
     * window is over, however long it was meant to last.
     */
    private var awaitPlaybackSeq = Long.MAX_VALUE
    private var awaitQueueSeq = Long.MAX_VALUE
    private var locallyPaused = false

    /** Whether the engine was already silenced for a "play from the host only" party. */
    private var silencedForParty = false
    private var lastPartyCode: String? = null
    private var appliedAutoplay: Boolean? = null
    /** A track selection whose decoder is still resolving. */
    private var pendingIntentVideoId: String? = null

    /**
     * Until when inbound reconciliation is held off.
     *
     * A control this device issued takes a moment to come back as a state frame; without a quiet
     * window the device that *issued* a seek would immediately fight its own echo.
     */
    private var quietUntilMs = 0L

    fun start() {
        stop()
        DesktopListenTogether.savedJumpLeads()?.let { (seek, start) ->
            playhead.restoreLeads(seek, start)
            savedSeekLead = playhead.seekLeadMs
            savedStartLead = playhead.startLeadMs
        }
        jobs += scope.launch {
            DesktopListenTogether.state
                .map { Triple(it.playback.seq, it.queue.seq, it.code) }
                .distinctUntilChanged()
                .collect { key ->
                    if (key.third != lastPartyCode) {
                        val wasInParty = lastPartyCode != null
                        val nowInParty = key.third != null
                        lastPartyCode = key.third
                        if (!wasInParty && nowInParty) onEnteredParty()
                        if (wasInParty && !nowInParty) onLeftParty()
                    }
                    // Every control sent has come back, so the party now describes what the
                    // listener did — or somebody else has moved it on past that, which is as good
                    // a reason to stop holding reconcile off.
                    if (pendingIntentVideoId == null &&
                        key.first >= awaitPlaybackSeq &&
                        key.second >= awaitQueueSeq
                    ) {
                        quietUntilMs = 0L
                    }
                    reconcile()
                }
        }
        // A steady tick as well as the frames: drift accumulates between controls, and nothing
        // arrives to announce it.
        jobs += scope.launch {
            while (true) {
                delay(RECONCILE_INTERVAL_MS)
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
        startJob?.cancel()
        startJob = null
        publishJob?.cancel()
        publishJob = null
        loadingVideoId = null
        playhead.reset()
        steeredVideoId = null
        futileSeeks = 0
        lastSeekErrorMs = 0L
        seeksPausedUntilMs = 0L
        tempoApplied = null
        engine.setPartyTempo(null)
        awaitPlaybackSeq = Long.MAX_VALUE
        awaitQueueSeq = Long.MAX_VALUE
        locallyPaused = false
        lastPartyCode = null
        appliedAutoplay = null
        pendingIntentVideoId = null
    }

    /** Something the listener asked for here, which the party should be told about. */
    fun onLocalIntent(expectedVideoId: String? = null) {
        val party = DesktopListenTogether.state.value
        if (!party.inParty || party.controlsLocked) return
        // Not playing the party here, so this engine's state is not the party's business.
        if (!DesktopListenTogether.listenHere.value) return
        // Queue/transport gestures can arrive while a preceding song selection is still loading.
        // Keep waiting for that selection rather than letting the later gesture cancel its guard.
        val waitForVideoId = expectedVideoId
            ?: engine.state.value.takeIf { it.isLoading }?.song?.videoId
        pendingIntentVideoId = waitForVideoId
        // Nothing has gone out yet, so there is nothing to wait for and somebody else's control
        // must not end the window protecting this one.
        awaitPlaybackSeq = Long.MAX_VALUE
        awaitQueueSeq = Long.MAX_VALUE
        // A song selection first updates the visible state, then resolves a stream on a worker.
        // Keep reconciliation out of the way until that new track is actually playable; otherwise
        // the old party state can arrive during the resolve and pause/replace the new selection.
        quietUntilMs = if (waitForVideoId != null) Long.MAX_VALUE else nowMs() + INTENT_QUIET_MS
        publishJob?.cancel()
        publishJob = scope.launch {
            delay(PUBLISH_DEBOUNCE_MS)
            if (waitForVideoId != null) {
                repeat(PUBLISH_WAIT_ATTEMPTS) {
                    val playback = engine.state.value
                    if (playback.song?.videoId == waitForVideoId && !playback.isLoading) {
                        pendingIntentVideoId = null
                        quietUntilMs = nowMs() + INTENT_QUIET_MS
                        publish()
                        return@launch
                    }
                    delay(PUBLISH_WAIT_STEP_MS)
                }
                // The requested stream failed or was superseded. Do not publish the stale player
                // state; the regular party reconciliation will recover it.
                pendingIntentVideoId = null
                quietUntilMs = nowMs()
                return@launch
            }
            publish()
        }
    }

    /** In a host-locked party, play/pause affects only this computer. */
    fun handleLockedPlayPause(): Boolean {
        val party = DesktopListenTogether.state.value
        if (!party.controlsLocked) return false
        if (engine.state.value.isPlaying) {
            locallyPaused = true
            engine.pause()
        } else {
            locallyPaused = false
            DesktopListenTogether.partyPositionMs()?.let(engine::seekTo)
            engine.play()
        }
        return true
    }

    /** Puts this device where the party is, writing to the engine rather than through intents. */
    fun reconcile() {
        val party = DesktopListenTogether.state.value
        if (!party.inParty) {
            loadingVideoId = null
            locallyPaused = false
            appliedAutoplay = null
            return
        }
        // Following the party without playing it here: the music comes out of another device.
        // Nothing is loaded or started, and the engine is silenced once on the way in;
        // onLocalIntent is already closed to it by then, so that pause is never published.
        if (!DesktopListenTogether.listenHere.value) {
            startJob?.cancel()
            if (!silencedForParty) {
                silencedForParty = true
                if (engine.state.value.isPlaying) engine.pause()
            }
            return
        }
        silencedForParty = false
        if (!party.controlsLocked) locallyPaused = false
        if (nowMs() < quietUntilMs) return
        val target = party.playback
        if (target.autoplayEnabled != appliedAutoplay) {
            appliedAutoplay = target.autoplayEnabled
            applyPartyAutoplay(target.autoplayEnabled)
        }
        val track = target.track
        if (track == null) {
            // A newly created party is empty. Its host seeds it with the music already playing;
            // listeners never race the host for that first state.
            if (party.you?.isHost == true && party.connection == DesktopListenTogether.Connection.LIVE) publish()
            return
        }
        val playback = engine.state.value

        // A local file is this device's own business; the party has no copy of it to agree on.
        if (playback.song?.localPath != null || playback.song?.localUri != null) return

        // Before the first round trip the playhead is a guess, so the track and play/pause are
        // applied and the position is left alone.
        if (target.isPlaying && !party.clockSynced) return

        if (playback.song?.videoId != track.videoId) {
            if (loadingVideoId != track.videoId) {
                loadingVideoId = track.videoId
                // The queue is only usable if the track is actually in it. It may not be: the
                // queue and the track are two controls, and between them the party holds a new
                // running order with the old song still current. Falling back to the track alone
                // is always right; falling back to position zero never is.
                val at = partyQueueIndexOf(party.queue, target, track.videoId)
                if (at >= 0) playTrack(party.queue.items, at) else playTrack(listOf(track), 0)
            }
            return
        }
        loadingVideoId = null
        reconcileQueue(party)

        if (!target.isPlaying) {
            locallyPaused = false
            if (playback.isPlaying) engine.pause()
            if (abs(playback.positionMs - target.positionMs) > PAUSED_TOLERANCE_MS) {
                engine.seekTo(target.positionMs)
            }
            return
        }

        val want = DesktopListenTogether.partyPositionMs()
        if (locallyPaused) return
        if (!playback.isPlaying) {
            val wait = DesktopListenTogether.msUntilStart()
            val delayMs = DesktopListenTogether.outputDelayMs.value
            if (wait > 0) {
                // Pre-rolled: put where the party will start, plus what starting the output has been
                // measured to cost here, so the instant itself only has to start it.
                val at = playhead.aim(target.positionMs, PartyPlayheadController.Jump.START, nowMs()) + delayMs
                if (abs(playback.positionMs - at) > PREROLL_TOLERANCE_MS) engine.seekTo(at)
                startJob?.cancel()
                startJob = scope.launch {
                    delay(wait)
                    reconcile()
                }
                return
            }
            if (want != null) {
                val at = playhead.aim(want, PartyPlayheadController.Jump.START, nowMs()) + delayMs
                if (abs(playback.positionMs - at) > PREROLL_TOLERANCE_MS) engine.seekTo(at)
            }
            startJob?.cancel()
            engine.play()
            return
        }
        // Playing in a playing party: where it is against the party is [followPlayhead]'s.
    }

    /**
     * Keeps the playing engine on the party's playhead, ten times a second — the phone's
     * `PartySync.followPlayhead`. Only while there is a playhead to follow and a sound to align;
     * otherwise the tempo goes back to 1x, or, outside a party sounding here, to the listener's own.
     */
    private fun followPlayhead() {
        val party = DesktopListenTogether.state.value
        if (!party.inParty || !DesktopListenTogether.listenHere.value) {
            if (tempoApplied != null) {
                tempoApplied = null
                engine.setPartyTempo(null)
                DesktopListenTogether.setSyncErrorMs(null)
            }
            playhead.reset()
            steeredVideoId = null
            return
        }
        val target = party.playback
        val track = target.track
        val playback = engine.state.value
        val now = nowMs()
        val steering = track != null &&
            target.isPlaying &&
            party.clockSynced &&
            !locallyPaused &&
            now >= quietUntilMs &&
            playback.isPlaying &&
            playback.song?.videoId == track.videoId &&
            playback.song?.localPath == null && playback.song?.localUri == null
        if (!steering) {
            holdTempo(1f)
            playhead.discontinuity()
            steeredVideoId = null
            return
        }
        if (track!!.videoId != steeredVideoId) {
            steeredVideoId = track.videoId
            playhead.discontinuity()
        }
        // Still fetching or opening: the position is where it will start, not where it is.
        if (playback.awaitingAudio || playback.positionSampledAtNanos == 0L) {
            playhead.interrupted()
            holdTempo(tempoApplied ?: 1f)
            return
        }
        val want = DesktopListenTogether.partyPositionMs() ?: return
        // The engine publishes its position a quarter-second at a time, stamped with when it was
        // read; carried forward to now at the tempo it is playing, it is exact.
        val sinceMs = (System.nanoTime() - playback.positionSampledAtNanos) / 1_000_000.0
        val playing = playback.positionMs + sinceMs * (tempoApplied ?: 1f)
        val heard = playing.toLong() - DesktopListenTogether.outputDelayMs.value
        val step = playhead.step(now, heard, want, canTrim = true)
        step.seekToMs?.let { at ->
            val error = step.errorMs?.toLong() ?: (heard - want)
            // A seek that does not bring the position any closer means the engine is not playing
            // at all (no output, a stream that never opened). Seeking again every few seconds would
            // only repeat that for as long as the party runs, so after a few it stops and says so.
            futileSeeks = if (lastSeekErrorMs != 0L && abs(error) >= abs(lastSeekErrorMs) - FUTILE_PROGRESS_MS) {
                futileSeeks + 1
            } else {
                0
            }
            lastSeekErrorMs = error
            if (now < seeksPausedUntilMs) return
            if (futileSeeks >= FUTILE_LIMIT) {
                DesktopTrackLog.log("party: seeks are not taking (${error}ms out); leaving the position alone")
                futileSeeks = 0
                seeksPausedUntilMs = now + FUTILE_COOLDOWN_MS
                return
            }
            DesktopTrackLog.log("party: seeking onto the party, ${error}ms out, landing ${at - want}ms ahead")
            engine.seekTo(at + DesktopListenTogether.outputDelayMs.value)
        }
        if (step.seekToMs == null && step.errorMs != null && abs(step.errorMs!!) < FUTILE_PROGRESS_MS) {
            futileSeeks = 0
            lastSeekErrorMs = 0L
        }
        holdTempo(step.tempo.toFloat())
        DesktopListenTogether.setSyncErrorMs(step.errorMs?.toLong())
        if (abs(playhead.seekLeadMs - savedSeekLead) > LEAD_SAVE_STEP_MS ||
            abs(playhead.startLeadMs - savedStartLead) > LEAD_SAVE_STEP_MS
        ) {
            savedSeekLead = playhead.seekLeadMs
            savedStartLead = playhead.startLeadMs
            DesktopListenTogether.saveJumpLeads(savedSeekLead, savedStartLead)
        }
    }

    private fun holdTempo(tempo: Float) {
        if (tempoApplied == tempo) return
        tempoApplied = tempo
        engine.setPartyTempo(tempo)
    }

    /**
     * Brings what plays after this track into line with the party's — every tick, not just when
     * the queue's seq moves, so a local edit the party never took is put right rather than lived
     * with until the next track. Only while the track playing here is in the party's queue; a new
     * empty party keeps the host's queue, which [publish] is about to seed it with.
     */
    private fun reconcileQueue(party: DesktopListenTogether.State) {
        if (party.queue.items.isEmpty()) return
        val (songs, index) = localQueue()
        val currentId = songs.getOrNull(index)?.videoId ?: return
        if (partyQueueIndexOf(party.queue, party.playback, currentId) < 0) return
        applyPartyUpcoming(
            partyUpcomingAfter(party.queue, party.playback, currentId).take(MAX_PARTY_UPCOMING_QUEUE),
        )
    }

    /** Tells the party what this device just did. */
    private fun publish() {
        val party = DesktopListenTogether.state.value
        if (!party.inParty) return
        val playback = engine.state.value
        // Unlike ExoPlayer, the desktop state cannot represent "play when ready" while a stream
        // is still resolving: it temporarily reads as paused. Wait for the decoder so creating a
        // party during a load cannot seed a false pause or an incomplete current track.
        if (playback.isLoading) return
        val song = playback.song ?: return
        if (song.localPath != null || song.localUri != null) return
        val track = song.toPartyTrack(playback.durationMs)
        val position = playback.positionMs.coerceAtLeast(0L)
        // The engine does not wait for the start the server schedules: a control it sends while
        // sounding has to say where it will be by then, or the party starts behind it.
        val sentPosition = if (playback.isPlaying) position + DesktopListenTogether.controlLeadMs() else position
        val basePlayback = party.playback.seq
        val baseQueue = party.queue.seq
        var playbackControls = 0
        var queueControls = 0

        val (songs, index) = localQueue()
        val (shareable, shareIndex) = queueForPartyPublish(
            songs = songs,
            currentIndex = index,
            currentVideoId = song.videoId,
            currentDurationMs = playback.durationMs,
        )
        // Compared from the playing track on, by the tracks and their sections. Not by the party
        // queue's index, which only moves when the queue is resent and so read as different after
        // every ordinary track change; and not over history, which each device trims to its own
        // length, so two devices would otherwise resend their own pasts at each other on every
        // pause.
        val partyAt = partyQueueIndexOf(party.queue, party.playback, song.videoId)
        if (partyAt < 0 || shareIndex < 0 ||
            shareable.drop(shareIndex).map { it.videoId to it.fromAutoplay } !=
            party.queue.items.drop(partyAt).map { it.videoId to it.fromAutoplay }
        ) {
            DesktopListenTogether.setQueue(shareable, shareIndex)
            queueControls++
        }

        // After the queue, never before: a track change that arrives pointing into a running order
        // nobody has yet is the bug that played the wrong song.
        when {
            party.playback.track?.videoId != track.videoId -> {
                DesktopListenTogether.setTrack(track, sentPosition, playback.isPlaying)
                playbackControls++
            }
            playback.isPlaying && !party.playback.isPlaying -> {
                DesktopListenTogether.play(sentPosition)
                playbackControls++
            }
            !playback.isPlaying && party.playback.isPlaying -> {
                DesktopListenTogether.pause(position)
                playbackControls++
            }
            abs(position - (DesktopListenTogether.partyPositionMs() ?: position)) > SEEK_REPORT_FLOOR_MS -> {
                DesktopListenTogether.seek(sentPosition)
                playbackControls++
            }
        }
        awaitPlaybackSeq = basePlayback + playbackControls
        awaitQueueSeq = baseQueue + queueControls
        if (playbackControls == 0 && queueControls == 0) quietUntilMs = 0L
    }

    private fun nowMs(): Long = System.nanoTime() / 1_000_000L

    internal companion object {
        /** How often [followPlayhead] reads the engine. */
        const val PLAYHEAD_TICK_MS = 100L

        /** How close a pre-rolled engine has to be to its start to be started as it is. */
        const val PREROLL_TOLERANCE_MS = 30L

        /** How far a learned jump lead moves before it is written down again. */
        const val LEAD_SAVE_STEP_MS = 20L

        /** Seeks in a row that leave the error no smaller before they are given up on. */
        const val FUTILE_LIMIT = 3
        const val FUTILE_PROGRESS_MS = 500L
        const val FUTILE_COOLDOWN_MS = 60_000L
        const val PAUSED_TOLERANCE_MS = 400L
        const val SEEK_REPORT_FLOOR_MS = 1_000L
        /**
         * The longest a local action is protected from being reconciled away. Normally it ends
         * sooner, when the controls it sent come back; this covers an echo that never does.
         */
        const val INTENT_QUIET_MS = 4_500L
        const val PUBLISH_DEBOUNCE_MS = 120L
        const val PUBLISH_WAIT_STEP_MS = 100L
        const val PUBLISH_WAIT_ATTEMPTS = 100
        const val RECONCILE_INTERVAL_MS = 700L
        const val MAX_PARTY_UPCOMING_QUEUE = 25

        /** The same queue projection Android publishes to a party. */
        internal fun queueForPartyPublish(
            songs: List<Song>,
            currentIndex: Int,
            currentVideoId: String,
            currentDurationMs: Long,
        ): Pair<List<PartyTrack>, Int> {
            val raw = songs.withIndex()
                .filter { (_, song) -> song.localPath == null && song.localUri == null }
            val rawCurrent = raw.indexOfFirst { (originalIndex, song) ->
                originalIndex == currentIndex && song.videoId == currentVideoId
            }.takeIf { it >= 0 } ?: raw.indexOfFirst { it.value.videoId == currentVideoId }

            val withoutContextTail = if (rawCurrent >= 0) {
                raw.take(rawCurrent + 1) + raw.drop(rawCurrent + 1)
                    .filter { it.value.queueTier != QueueTier.CONTEXT }
            } else {
                raw.filter { it.value.queueTier != QueueTier.CONTEXT }
            }
            val projectedCurrent = withoutContextTail.indexOfFirst { (originalIndex, song) ->
                originalIndex == currentIndex && song.videoId == currentVideoId
            }.takeIf { it >= 0 }
                ?: withoutContextTail.indexOfFirst { it.value.videoId == currentVideoId }
            val endExclusive = if (projectedCurrent >= 0) {
                (projectedCurrent + 1 + MAX_PARTY_UPCOMING_QUEUE)
                    .coerceAtMost(withoutContextTail.size)
            } else {
                (1 + MAX_PARTY_UPCOMING_QUEUE).coerceAtMost(withoutContextTail.size)
            }
            val tracks = withoutContextTail.take(endExclusive).map { (_, queued) ->
                queued.toPartyTrack(
                    if (queued.videoId == currentVideoId) currentDurationMs else 0L,
                )
            }
            return tracks to tracks.indexOfFirst { it.videoId == currentVideoId }
        }
    }
}

/** This device's row as the party knows it — identity and artwork, not how the audio was got. */
internal fun Song.toPartyTrack(durationMs: Long): PartyTrack = PartyTrack(
    videoId = videoId,
    title = title,
    artist = artist,
    thumbnailUrl = thumbnailUrl,
    durationMs = durationMs.takeIf { it > 0 },
    fromAutoplay = queueTier == QueueTier.AUTOPLAY,
)

/**
 * A shared queue item as a desktop-playable catalogue song, in the section the phone puts it in:
 * AutoPlay's, or the listener's own queue.
 */
internal fun PartyTrack.toDesktopSong(): Song = Song(
    videoId = videoId,
    title = title,
    artist = artist,
    thumbnailUrl = thumbnailUrl,
    // Not cosmetic: a cross-source match is made on it, as on the phone.
    durationText = durationMs?.let { ms ->
        val total = ms / 1000
        "%d:%02d".format(total / 60, total % 60)
    },
    queueTier = if (fromAutoplay) QueueTier.AUTOPLAY else QueueTier.USER_QUEUE,
)
