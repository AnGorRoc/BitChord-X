package com.music.bitchord.playback

import android.os.Bundle
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import com.music.bitchord.data.model.QueueTier
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.data.settings.ShuffleMode
import com.music.bitchord.playback.smart.SmartQueuePlanner
import com.music.bitchord.playback.smart.SmartShuffleStatus
import com.music.bitchord.playback.smart.TrackAnalysis
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

/**
 * Shuffle as an edit to the queue, not a playback mode.
 *
 * ExoPlayer's own `shuffleModeEnabled` leaves the queue exactly as it is and
 * draws the next track from a hidden random order, so the queue panel shows
 * one running order while the player follows another — the user sees the album
 * listed in order and hears it jumping about. Toggling shuffle here rearranges
 * the queue itself and leaves playback strictly sequential: what the queue
 * shows is what plays, in that order.
 *
 * The order the queue was in beforehand is kept so the toggle can be undone.
 * The player's own shuffle mode is deliberately never enabled — it would
 * randomise on top of the order set here.
 *
 * User-queued tracks (USER_QUEUE) are NEVER shuffled: they reflect deliberate user
 * intent and remain pinned at the front. Context tracks (CONTEXT) and AutoPlay tracks
 * (AUTOPLAY) are shuffled among themselves.
 *
 * The rearranging is applied in-place to the player's queue via [Player.replaceMediaItems]
 * so that currently playing playback is completely uninterrupted.
 *
 * Every shuffle here plays what was not heard in the last hours first and moves what was to the
 * back — see [RecentlyHeard]. Nothing is removed: these are songs the listener asked for. Not
 * while repeat-all is looping the queue, where hearing them again is the point.
 */
object QueueShuffle {

    private val _enabled = MutableStateFlow(false)

    /** Whether the queue is currently held in shuffled order. */
    val enabled: StateFlow<Boolean> = _enabled.asStateFlow()

    private val _mode = MutableStateFlow(ShuffleMode.OFF)

    /** Current shuffle mode: [ShuffleMode.OFF], [ShuffleMode.SHUFFLE], or [ShuffleMode.SMART]. */
    val mode: StateFlow<ShuffleMode> = _mode.asStateFlow()

    private val _analysisProgress = MutableStateFlow(0f)

    /** Fraction (0f..1f) of tracks in the active queue that have usable analysis for Smart Shuffle. */
    val analysisProgress: StateFlow<Float> = _analysisProgress.asStateFlow()

    private val _smartStatus = MutableStateFlow(SmartShuffleStatus())

    /** Detailed Smart Shuffle analysis status (counts, active flag, ETA). */
    val smartStatus: StateFlow<SmartShuffleStatus> = _smartStatus.asStateFlow()

    fun setAnalysisProgress(
        analyzed: Int,
        total: Int,
        isAnalysing: Boolean = false,
        etaSeconds: Int? = null,
    ) {
        _analysisProgress.value = if (total <= 0) 1f else (analyzed.toFloat() / total).coerceIn(0f, 1f)
        _smartStatus.value = SmartShuffleStatus(
            analyzedCount = analyzed.coerceAtLeast(0),
            totalCount = total.coerceAtLeast(0),
            isAnalysing = isAnalysing,
            etaSeconds = etaSeconds,
        )
    }

    fun setMode(mode: ShuffleMode) {
        _mode.value = mode
        _enabled.value = mode.isShuffled
        if (mode != ShuffleMode.SMART) {
            _analysisProgress.value = 0f
            _smartStatus.value = SmartShuffleStatus()
        }
    }

    fun setEnabled(enabled: Boolean) {
        setMode(
            if (enabled) {
                if (_mode.value == ShuffleMode.SMART) ShuffleMode.SMART else ShuffleMode.SHUFFLE
            } else {
                ShuffleMode.OFF
            },
        )
    }

    /** Entry IDs in their pre-shuffle order. Empty while shuffle is off. */
    @Volatile private var original: List<String> = emptyList()

    /** Provenance and metadata for a canonical album/playlist queue. */
    internal class CanonicalCtx(
        val items: List<MediaItem>,
        val byEntry: Map<String, Int>,
        val byMediaId: Map<String, Int>,
    )

    @Volatile private var ctx: CanonicalCtx? = null

    /** Canonical context MediaItems for the active album/playlist. */
    internal var canonicalContext: List<MediaItem>
        get() = ctx?.items ?: emptyList()
        set(value) {
            if (value.isEmpty()) clearCanonicalContext() else setCanonicalContext(value)
        }

    /** Callback to check if CrossfadeController is currently in a transition (ARMING/FADING/etc.). */
    internal var isCrossfadeTransitioning: (() -> Boolean)? = null

    fun setCanonicalContext(items: List<MediaItem>) {
        val byEntry = HashMap<String, Int>(items.size)
        val byMediaId = HashMap<String, Int>(items.size)
        val stamped = items.mapIndexed { idx, item ->
            val entryId = item.queueEntryId ?: UUID.randomUUID().toString()
            val stampedItem = withQueueMetadata(item, newEntryId = entryId, newCanonicalIndex = idx)
            byEntry[entryId] = idx
            byMediaId.putIfAbsent(item.mediaId, idx)
            stampedItem
        }
        ctx = CanonicalCtx(stamped, byEntry, byMediaId)
    }

    fun clearCanonicalContext() {
        ctx = null
    }

    /**
     * Checks if the active [canonicalContext] matches the player's active queue.
     *
     * Only validates when [ctx] is non-empty and the currently playing item is
     * marked [QueueTier.CONTEXT]. If the current item is [QueueTier.USER_QUEUE]
     * or [QueueTier.AUTOPLAY], or if the queue is empty / in transition, the context
     * is left alone.
     */
    internal fun isCanonicalContextValid(player: Player, c: CanonicalCtx? = ctx): Boolean {
        val currentCtx = c ?: return false
        if (currentCtx.items.isEmpty()) return false
        val count = player.mediaItemCount
        val cur = player.currentMediaItemIndex
        if (cur !in 0 until count) return true

        val currentItem = player.getMediaItemAt(cur)
        if (currentItem.queueTier != QueueTier.CONTEXT) {
            return true
        }

        val entryId = currentItem.queueEntryId
        return if (entryId != null) {
            currentCtx.byEntry.containsKey(entryId)
        } else {
            currentCtx.byMediaId.containsKey(currentItem.mediaId)
        }
    }

    fun getCanonicalIndex(item: MediaItem): Int? = getCanonicalIndex(item, ctx)

    internal fun getCanonicalIndex(item: MediaItem, c: CanonicalCtx?): Int? {
        val extraIndex = item.canonicalIndex
        if (extraIndex != null && extraIndex >= 0) return extraIndex
        val currentCtx = c ?: return null
        val entryId = item.queueEntryId
        if (entryId != null) {
            val fromProv = currentCtx.byEntry[entryId]
            if (fromProv != null) return fromProv
        }
        return currentCtx.byMediaId[item.mediaId]
    }

    fun withQueueMetadata(
        item: MediaItem,
        newEntryId: String? = item.queueEntryId,
        newCanonicalIndex: Int? = item.canonicalIndex,
        newTier: QueueTier = item.queueTier,
        newContextCycleId: Long? = item.contextCycleId,
    ): MediaItem {
        val currentExtras = item.mediaMetadata.extras ?: Bundle()
        val newExtras = Bundle(currentExtras).apply {
            if (newEntryId != null) putString(EXTRA_QUEUE_ENTRY_ID, newEntryId)
            if (newCanonicalIndex != null) putInt(EXTRA_CANONICAL_INDEX, newCanonicalIndex)
            if (newContextCycleId != null) putLong(EXTRA_CONTEXT_CYCLE_ID, newContextCycleId)
            putString(EXTRA_QUEUE_TIER, newTier.name)
        }
        val newMetadata = item.mediaMetadata.buildUpon().setExtras(newExtras).build()
        val newItem = item.buildUpon().setMediaMetadata(newMetadata).build()
        if (newEntryId != null) mediaItemEntryIds[newItem] = newEntryId
        if (newCanonicalIndex != null) mediaItemCanonicalIndices[newItem] = newCanonicalIndex
        mediaItemTiers[newItem] = newTier
        return newItem
    }

    /**
     * Checks if a transition to the next item in the queue is imminent
     * (either actively arming/blending in CrossfadeController or within 5 seconds of track completion).
     */
    internal fun isNextItemImminent(player: Player): Boolean {
        if (isCrossfadeTransitioning?.invoke() == true) return true
        val duration = runCatching { player.duration }.getOrDefault(0L)
        val position = runCatching { player.currentPosition }.getOrDefault(0L)
        if (duration > 0 && duration != androidx.media3.common.C.TIME_UNSET && position >= 0) {
            val remaining = duration - position
            if (remaining <= 5000L) return true
        }
        return false
    }

    fun toggle(player: Player) {
        val c = ctx
        if (c != null && !isCanonicalContextValid(player, c)) {
            clearCanonicalContext()
        }
        when (_mode.value) {
            ShuffleMode.OFF -> shuffle(player, ShuffleMode.SHUFFLE)
            ShuffleMode.SHUFFLE -> enterSmartMode(player)
            ShuffleMode.SMART -> restore(player)
        }
    }

    /**
     * Switches from standard [ShuffleMode.SHUFFLE] to [ShuffleMode.SMART] while
     * preserving [original] and [ctx] so turning Smart Shuffle off restores the
     * canonical order.
     */
    private fun enterSmartMode(player: Player) {
        if (original.isEmpty()) {
            val items = player.queueItems()
            original = items.map { it.key() }
            if (ctx == null) {
                val contextItems = items.filter { it.queueTier == QueueTier.CONTEXT }
                if (contextItems.isNotEmpty()) {
                    setCanonicalContext(contextItems)
                }
            }
        }
        setMode(ShuffleMode.SMART)
        AppSettings.setShuffleMode(ShuffleMode.SMART)
    }

    /**
     * Reorders upcoming [QueueTier.CONTEXT] and [QueueTier.AUTOPLAY] tracks using
     * [SmartQueuePlanner] while preserving [QueueTier.USER_QUEUE] at the front
     * and leaving the currently playing track (and [preserveNextCount] upcoming
     * slots, or more when a crossfade is imminent) untouched.
     */
    fun smartReorder(
        player: Player,
        analyses: Map<String, TrackAnalysis>,
        preserveNextCount: Int = 1,
    ) {
        if (_mode.value != ShuffleMode.SMART) return
        val items = player.queueItems()
        val currentIndex = player.currentMediaItemIndex
        if (currentIndex !in items.indices) return

        val imminent = isNextItemImminent(player)
        val minKeep = if (imminent) 2 else preserveNextCount.coerceAtLeast(1)
        val from = currentIndex + minKeep
        if (from >= items.size) return

        val anchorItem = items[from - 1]
        val anchorSong = anchorItem.toSong()
        val anchorAnalysis = analyses[anchorItem.mediaId]
        val anchorArtist = anchorSong?.artist.orEmpty()

        val upcoming = items.drop(from)
        val userQueueIndices = upcoming.indices.filter { upcoming[it].queueTier == QueueTier.USER_QUEUE }
        val contextIndices = upcoming.indices.filter { upcoming[it].queueTier == QueueTier.CONTEXT }
        val autoplayIndices = upcoming.indices.filter { upcoming[it].queueTier == QueueTier.AUTOPLAY }

        val looping = runCatching { player.repeatMode }.getOrNull() == Player.REPEAT_MODE_ALL
        val recent = if (looping) RecentlyHeard.Recent.EMPTY else RecentlyHeard.view()

        fun buildCandidates(indices: List<Int>): List<SmartQueuePlanner.Candidate> =
            indices.map { idx ->
                val item = upcoming[idx]
                val song = item.toSong()
                val recency = if (song != null && recent.wasHeard(song)) 0.35 else 0.0
                SmartQueuePlanner.Candidate(
                    index = idx,
                    trackId = item.mediaId,
                    artistKey = song?.artist.orEmpty(),
                    analysis = analyses[item.mediaId],
                    recentPenalty = recency,
                )
            }

        val orderedContext = if (contextIndices.size > 1) {
            SmartQueuePlanner.planOrder(
                anchorAnalysis = anchorAnalysis,
                anchorArtistKey = anchorArtist,
                candidates = buildCandidates(contextIndices),
            )
        } else {
            contextIndices
        }

        val lastContextItem = orderedContext.lastOrNull()?.let { upcoming[it] } ?: anchorItem
        val orderedAutoplay = if (autoplayIndices.size > 1) {
            SmartQueuePlanner.planOrder(
                anchorAnalysis = analyses[lastContextItem.mediaId],
                anchorArtistKey = lastContextItem.toSong()?.artist.orEmpty(),
                candidates = buildCandidates(autoplayIndices),
            )
        } else {
            autoplayIndices
        }

        val order = userQueueIndices + orderedContext + orderedAutoplay
        reorder(player, from, order.toIntArray())
    }

    /**
     * Turns shuffle on without touching the current queue — for the Shuffle
     * button on an album or playlist page, where the queue it applies to is the
     * one about to replace this one. [playSongs] builds that one shuffled.
     */
    fun enableForNextQueue() {
        original = emptyList()
        clearCanonicalContext()
        setMode(ShuffleMode.SHUFFLE)
        AppSettings.setShuffleMode(ShuffleMode.SHUFFLE)
    }

    /**
     * Turns Smart Shuffle on for the queue about to be built.
     */
    fun enableSmartForNextQueue() {
        original = emptyList()
        clearCanonicalContext()
        setMode(ShuffleMode.SMART)
        AppSettings.setShuffleMode(ShuffleMode.SMART)
    }

    /**
     * Cycles the pending shuffle mode (`OFF -> SHUFFLE -> SMART -> OFF`) without
     * touching or starting any playback queue.
     */
    fun cyclePendingMode(): ShuffleMode {
        val next = _mode.value.next()
        original = emptyList()
        clearCanonicalContext()
        setMode(next)
        AppSettings.setShuffleMode(next)
        return next
    }

    /**
     * Turns shuffle off without touching the current queue — for the Play
     * button on an album or playlist page, so starting a release plays it
     * sequentially from the beginning regardless of whether shuffle was previously on.
     */
    fun disableForNextQueue() {
        original = emptyList()
        clearCanonicalContext()
        setMode(ShuffleMode.OFF)
        AppSettings.setShuffleMode(ShuffleMode.OFF)
    }

    /**
     * The order a queue should go in when it is started while shuffle is on:
     * the track the user picked leads, the rest follow at random. The order it
     * arrived in is remembered, so turning shuffle off restores it.
     */
    fun startingOrder(songs: List<Song>, startIndex: Int): List<Song> {
        original = songs.map { "${it.queueEntryId ?: it.videoId}_${it.queueTier.name}" }
        val contextSongs = songs.filter { it.queueTier == QueueTier.CONTEXT }
        if (contextSongs.isNotEmpty()) {
            setCanonicalContext(contextSongs.mapIndexed { idx, s ->
                val entryId = s.queueEntryId ?: UUID.randomUUID().toString()
                withQueueMetadata(s.toMediaItem(), newEntryId = entryId, newCanonicalIndex = idx)
            })
        }
        val recent = RecentlyHeard.view()
        val rest = songs.filterIndexed { i, _ -> i != startIndex }
        val userQueue = rest.filter { it.queueTier == QueueTier.USER_QUEUE }
        val context = rest.filter { it.queueTier == QueueTier.CONTEXT }
        val shuffledContext = if (context.size > 1) {
            val s = context.shuffled()
            recent.deprioritize(if (s == context) s.drop(1) + s.first() else s) { it }
        } else context
        val autoplay = recent.shuffled(rest.filter { it.queueTier == QueueTier.AUTOPLAY }) { it }
        return listOf(songs[startIndex]) + userQueue + shuffledContext + autoplay
    }

    /**
     * Rearranges unconsumed upcoming tracks after the playing track into a shuffled session.
     *
     * Invariants:
     * - The currently playing occurrence and preceding history occurrences remain untouched.
     * - Only unconsumed upcoming context tracks are shuffled among themselves.
     * - History tracks are NEVER reintroduced into upcoming, preventing phantom duplicates in the context queue.
     * - USER_QUEUE tracks are never shuffled and stay pinned at the front.
     * - AUTOPLAY tracks sit at the tail.
     * - If the next item is imminent (within 5s or crossfade arming/fading), cur + 1 is preserved in place
     *   and shuffle applies from cur + 2 onward.
     */
    private fun shuffle(player: Player, targetMode: ShuffleMode = ShuffleMode.SHUFFLE) {
        val c = ctx
        if (c != null && !isCanonicalContextValid(player, c)) {
            clearCanonicalContext()
        }
        val items = player.queueItems()
        val currentIndex = player.currentMediaItemIndex
        val imminent = isNextItemImminent(player)
        val from = if (imminent) currentIndex + 2 else currentIndex + 1
        original = items.map { it.key() }

        if (currentIndex !in items.indices || from >= items.size) {
            setMode(targetMode)
            AppSettings.setShuffleMode(targetMode)
            return
        }

        // If canonicalContext is empty, discover it from the player's context tracks
        if (ctx == null) {
            val contextItems = items.filter { it.queueTier == QueueTier.CONTEXT }
            if (contextItems.isNotEmpty()) {
                setCanonicalContext(contextItems)
            }
        }

        val upcoming = items.drop(from)
        val userQueueIndices = upcoming.indices.filter { upcoming[it].queueTier == QueueTier.USER_QUEUE }
        val contextIndices = upcoming.indices.filter { upcoming[it].queueTier == QueueTier.CONTEXT }
        val autoplayIndices = upcoming.indices.filter { upcoming[it].queueTier == QueueTier.AUTOPLAY }

        // A loop is the listener asking to hear these again: no recency there.
        val looping = runCatching { player.repeatMode }.getOrNull() == Player.REPEAT_MODE_ALL
        val recent = if (looping) {
            RecentlyHeard.Recent.EMPTY
        } else {
            RecentlyHeard.view()
        }
        val songAt = { index: Int -> upcoming[index].toSong() }
        val shuffledContext = if (contextIndices.size > 1) {
            recent.deprioritizeIndices(
                avoidIdentityShuffle(contextIndices, contextIndices.shuffled()),
                songAt,
            )
        } else {
            contextIndices
        }
        val shuffledAutoplay = recent.deprioritizeIndices(autoplayIndices, songAt)

        val order = userQueueIndices + shuffledContext + shuffledAutoplay
        val ok = reorder(player, from, order.toIntArray())
        if (ok) {
            setMode(targetMode)
            AppSettings.setShuffleMode(targetMode)
        }
    }

    internal fun avoidIdentityShuffle(original: List<Int>, shuffled: List<Int>): List<Int> {
        if (original.size <= 1 || shuffled != original) return shuffled
        return shuffled.drop(1) + shuffled.first()
    }

    /**
     * Restores the queue to the full canonical collection order around the active track.
     * Preceding canonical tracks are placed in history before current track.
     * User-queued tracks remain pinned immediately behind current track.
     * Following canonical tracks fill the upcoming context queue.
     *
     * Applied via two-segment [Player.replaceMediaItems] (tail first, then history)
     * skipping common prefixes and suffixes via [replaceChanged] so that the currently
     * playing item and preloaded next items are completely untouched: no gap, no rebuffer,
     * and no playback position reset.
     *
     * If the next item is imminent (within 5s or crossfade arming/fading), cur + 1 is preserved
     * in place and restore applies from cur + 2 onward.
     */
    private fun restore(player: Player) {
        var c = ctx
        if (c != null && !isCanonicalContextValid(player, c)) {
            clearCanonicalContext()
            c = null
        }
        val items = player.queueItems()
        val currentIndex = player.currentMediaItemIndex
        val imminent = isNextItemImminent(player)
        val from = if (imminent) currentIndex + 2 else currentIndex + 1
        if (currentIndex !in items.indices || currentIndex + 1 >= items.size) {
            original = emptyList()
            setMode(ShuffleMode.OFF)
            AppSettings.setShuffleMode(ShuffleMode.OFF)
            return
        }

        val currentItem = items[currentIndex]
        val isCurrentContext = currentItem.queueTier == QueueTier.CONTEXT
        var currentCanonicalIndex: Int? = null

        // If currently playing track is CONTEXT, use its canonical index directly.
        // If USER_QUEUE or AUTOPLAY, bypass getCanonicalIndex so a queued copy of an album song
        // doesn't falsely resolve, and scan backward for the most recent CONTEXT item.
        if (isCurrentContext) {
            currentCanonicalIndex = getCanonicalIndex(currentItem, c)
        } else {
            for (i in (currentIndex - 1) downTo 0) {
                val itm = items[i]
                if (itm.queueTier == QueueTier.CONTEXT) {
                    val cIdx = getCanonicalIndex(itm, c)
                    if (cIdx != null) {
                        currentCanonicalIndex = cIdx
                        break
                    }
                }
            }
            if (currentCanonicalIndex == null) {
                // Forward scan if session began on USER_QUEUE before any CONTEXT played
                for (i in (currentIndex + 1) until items.size) {
                    val itm = items[i]
                    if (itm.queueTier == QueueTier.CONTEXT) {
                        val cIdx = getCanonicalIndex(itm, c)
                        if (cIdx != null) {
                            currentCanonicalIndex = cIdx - 1
                            break
                        }
                    }
                }
            }
        }

        val resolvedCurrentIndex = if (isCurrentContext) {
            currentCanonicalIndex ?: getCanonicalIndex(currentItem, c)
        } else {
            currentCanonicalIndex
        }

        val canonicalList = c?.items ?: emptyList()

        // Fallback for ad-hoc / radio queues without canonical context
        if (resolvedCurrentIndex == null || canonicalList.isEmpty()) {
            if (from < items.size) {
                val upcoming = items.drop(from)
                val currentId = if (imminent) items[currentIndex + 1].key() else currentItem.key()
                val restored = restoreOrder(
                    upcoming = upcoming.map { it.key() },
                    original = original,
                    currentId = currentId,
                )
                val order = sections(restored, upcoming)
                reorder(player, from, order.toIntArray())
            }
            original = emptyList()
            setMode(ShuffleMode.OFF)
            AppSettings.setShuffleMode(ShuffleMode.OFF)
            return
        }

        // Map all existing context MediaItems by canonicalIndex so we preserve existing instances & metadata
        val existingByCanonical = HashMap<Int, MediaItem>()
        // Context rows the canonical order can't place (no index, or a second
        // copy of one). They stay in the queue on the side of the current
        // track they were on, rather than being dropped.
        val unplacedHistory = ArrayList<MediaItem>()
        val unplacedUpcoming = ArrayList<MediaItem>()
        for (i in items.indices) {
            if (i == currentIndex) continue
            val item = items[i]
            if (item.queueTier == QueueTier.CONTEXT) {
                val idx = getCanonicalIndex(item, c)
                if (idx != null && idx in canonicalList.indices && !existingByCanonical.containsKey(idx)) {
                    existingByCanonical[idx] = item
                } else if (i < currentIndex) {
                    unplacedHistory += item
                } else {
                    unplacedUpcoming += item
                }
            }
        }

        val precedingRange = if (isCurrentContext) {
            0 until resolvedCurrentIndex
        } else {
            0 until (resolvedCurrentIndex + 1).coerceAtLeast(0)
        }
        val followingRange = ((resolvedCurrentIndex + 1).coerceAtLeast(0)) until canonicalList.size

        // Only rows still in the queue are reordered. Filling gaps from the
        // canonical list put back every track the listener had removed, and
        // re-grew history the service had already trimmed to its 25 rows.
        // Canonical context preceding the current track (history)
        val precedingContext = unplacedHistory + precedingRange.mapNotNull { existingByCanonical[it] }

        // Canonical context following the current track (upcoming)
        val followingContext = followingRange.mapNotNull { existingByCanonical[it] } + unplacedUpcoming

        // Played manual user queue tracks in history (before current track)
        val historyUserQueue = items.filterIndexed { idx, it -> idx < currentIndex && it.queueTier == QueueTier.USER_QUEUE }

        // Unplayed manual user queue tracks remain pinned immediately behind current track
        val userQueue = items.drop(currentIndex + 1).filter { it.queueTier == QueueTier.USER_QUEUE }

        // AutoPlay tracks remain at the tail
        val autoplay = items.drop(currentIndex + 1).filter { it.queueTier == QueueTier.AUTOPLAY }

        val cur = player.currentMediaItemIndex

        if (imminent && currentIndex + 1 < items.size) {
            val nextItem = items[currentIndex + 1]
            val nextKey = nextItem.key()
            // nextItem stays in place at cur + 1. Exclude it from restored history and upcoming so it isn't duplicated.
            val cleanPreceding = precedingContext.filter { it.key() != nextKey }
            val cleanHistory = historyUserQueue + cleanPreceding

            val rawUpcoming = userQueue.filter { it.key() != nextKey } +
                followingContext.filter { it.key() != nextKey } +
                autoplay.filter { it.key() != nextKey }

            replaceChanged(player, cur + 2, player.mediaItemCount, rawUpcoming)
            if (cur > 0 || cleanHistory.isNotEmpty()) {
                replaceChanged(player, 0, cur, cleanHistory)
            }
        } else {
            val upcoming = userQueue + followingContext + autoplay
            val history = historyUserQueue + precedingContext

            replaceChanged(player, cur + 1, player.mediaItemCount, upcoming)
            if (cur > 0 || history.isNotEmpty()) {
                replaceChanged(player, 0, cur, history)
            }
        }

        original = emptyList()
        setMode(ShuffleMode.OFF)
        AppSettings.setShuffleMode(ShuffleMode.OFF)
    }

    /**
     * Where each of [upcoming] belongs once [original] is put back, as indices
     * into [upcoming].
     *
     * Each track still queued goes back to where it stood in the old order.
     * Whatever is left over was queued after the shuffle and was never part of
     * that order, so it keeps its place at the end. A track named by [original]
     * that has since been removed is simply skipped.
     *
     * When [currentId] is provided and found in [original], the restoration
     * begins strictly after the current track's position in [original] in
     * original forward positional order without wrapping around to the
     * beginning, preserving history and unplayed upcoming context items.
     */
    internal fun restoreOrder(
        upcoming: List<String>,
        original: List<String>,
        currentId: String? = null,
    ): List<Int> {
        val positions = HashMap<String, ArrayDeque<Int>>(upcoming.size)
        upcoming.forEachIndexed { index, id ->
            positions.getOrPut(id) { ArrayDeque() }.addLast(index)
        }
        val placed = BooleanArray(upcoming.size)
        val out = ArrayList<Int>(upcoming.size)

        val currentIndex = if (currentId != null) original.indexOf(currentId) else -1
        val searchOrder: Iterable<String> = if (currentIndex in 0 until original.size) {
            // Restore strictly forward after current track; do not wrap around to the beginning
            original.subList(currentIndex + 1, original.size)
        } else {
            original
        }

        for (id in searchOrder) {
            val index = positions[id]?.removeFirstOrNull() ?: continue
            placed[index] = true
            out += index
        }
        for (index in upcoming.indices) if (!placed[index]) out += index
        return out
    }

    /** [order] with sections strictly maintained: USER_QUEUE -> CONTEXT -> AUTOPLAY. */
    private fun sections(order: List<Int>, upcoming: List<MediaItem>): List<Int> =
        order.filter { upcoming[it].queueTier == QueueTier.USER_QUEUE } +
            order.filter { upcoming[it].queueTier == QueueTier.CONTEXT } +
            order.filter { upcoming[it].queueTier == QueueTier.AUTOPLAY }

    /**
     * Replaces items in [player] from [from] to [to] with [new], skipping any unchanged
     * common prefix and common suffix to avoid discarding preloaded buffers (e.g. for the next item)
     * and avoiding redundant timeline change events.
     *
     * Returns true if any items were replaced, false if the range was already identical.
     */
    internal fun replaceChanged(player: Player, from: Int, to: Int, new: List<MediaItem>): Boolean {
        if (from < 0 || to < from || to > player.mediaItemCount) return false
        val old = (from until to).map { player.getMediaItemAt(it).key() }
        val n = new.map { it.key() }
        var p = 0
        while (p < old.size && p < n.size && old[p] == n[p]) p++
        var s = 0
        while (s < old.size - p && s < n.size - p &&
            old[old.size - 1 - s] == n[n.size - 1 - s]
        ) s++
        if (p == old.size && p == n.size) return false
        player.replaceMediaItems(from + p, to - s, new.subList(p, n.size - s))
        return true
    }

    internal fun MediaItem.key(): String = "${queueEntryId ?: mediaId}_${queueTier.name}"

    internal val originalOrder: List<String> get() = original

    /**
     * Rearranges the live queue from [from] onwards, [order] naming where each
     * slot's new occupant is standing now.
     */
    internal fun reorder(player: Player, from: Int, order: IntArray): Boolean {
        if (order.isEmpty() || from < 0 || from + order.size > player.mediaItemCount) return false
        val target = List(order.size) { player.getMediaItemAt(from + order[it]) }
        replaceChanged(player, from, from + order.size, target)
        return true
    }

    private fun Player.queueItems(): List<MediaItem> =
        List(mediaItemCount) { getMediaItemAt(it) }
}

/** Repeat-all cycle identity for a bounded CONTEXT materialization. */
const val EXTRA_CONTEXT_CYCLE_ID = "bitchord.contextCycleId"

val MediaItem.contextCycleId: Long?
    get() = mediaMetadata.extras
        ?.takeIf { it.containsKey(EXTRA_CONTEXT_CYCLE_ID) }
        ?.getLong(EXTRA_CONTEXT_CYCLE_ID)
