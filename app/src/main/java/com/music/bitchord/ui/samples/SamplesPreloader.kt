package com.music.bitchord.ui.samples

import android.content.Context
import com.music.bitchord.data.YtMusicRepository
import com.music.bitchord.data.canvas.CanvasArtwork
import com.music.bitchord.data.canvas.CanvasRepository
import com.music.bitchord.data.canvas.CanvasUrgency
import com.music.bitchord.data.innertube.InnerTubeXResolver
import com.music.bitchord.data.lyrics.LyricLine
import com.music.bitchord.data.lyrics.LyricsRepository
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.model.durationMillis
import com.music.bitchord.data.samples.SampleFilter
import com.music.bitchord.data.samples.SampleItem
import com.music.bitchord.data.samples.SampleSeed
import com.music.bitchord.data.samples.SampleSessionRanker
import com.music.bitchord.data.samples.SamplesFeedRepository
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.ui.replay.year.BestPart
import com.music.bitchord.ui.replay.year.BestParts
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.ConcurrentHashMap

/**
 * Resolved media bundle for a single Samples card so transitions between pages
 * can render Canvas or Music Video immediately without flashing static artwork.
 */
data class PreloadedSampleMedia(
    val videoId: String,
    val hookStartMs: Long? = null,
    val canvas: CanvasArtwork? = null,
    val canvasResolved: Boolean = false,
    val videoStream: InnerTubeXResolver.VideoStream? = null,
    val videoResolved: Boolean = false,
    val lyrics: List<LyricLine> = emptyList(),
    val lyricsResolved: Boolean = false,
) {
    val hasVisualReady: Boolean
        get() = canvas != null || videoStream != null

    val visualCheckComplete: Boolean
        get() = canvasResolved && videoResolved
}

/**
 * Proactive preloader for BitChordX Samples:
 *  - On Explore open, fetches the initial For You batch and preloads the first
 *    sample's hook, Canvas, Music Video stream, and synced lyrics.
 *  - Publishes upcoming cover artwork URLs for Explore's live vertical carousel.
 *  - While scrolling Samples, preloads `current`, `current + 1`, and `current + 2`
 *    concurrently so swipes start with zero visual pop-in or audio stall.
 */
object SamplesPreloader {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val mediaFlows = ConcurrentHashMap<String, MutableStateFlow<PreloadedSampleMedia>>()
    private val inFlight = ConcurrentHashMap<String, Job>()

    private val _initialBatch = MutableStateFlow<List<SampleItem>>(emptyList())
    val initialBatch: StateFlow<List<SampleItem>> = _initialBatch.asStateFlow()

    private val _previewArtworks = MutableStateFlow<List<String>>(emptyList())
    val previewArtworks: StateFlow<List<String>> = _previewArtworks.asStateFlow()

    private var prewarmJob: Job? = null

    /** Returns a reactive flow of the preloaded media state for [videoId]. */
    fun mediaFlow(videoId: String): StateFlow<PreloadedSampleMedia> =
        mediaFlows.getOrPut(videoId) {
            MutableStateFlow(PreloadedSampleMedia(videoId = videoId))
        }.asStateFlow()

    /** Synchronous snapshot of whatever is already resolved for [videoId]. */
    fun peek(videoId: String): PreloadedSampleMedia? = mediaFlows[videoId]?.value

    /**
     * Triggered when Explore opens: fetches the first Samples batch if empty,
     * publishes artwork URLs for the vertical carousel, and preloads the first
     * three tracks so tapping Samples opens instantaneously with unseen songs.
     */
    /** All currently liked video IDs (YouTube Music session + local/guest playlists). */
    fun currentLikedIds(): Set<String> {
        val out = HashSet<String>()
        com.music.bitchord.data.LikeState.overrides.value.forEach { (id, status) ->
            if (status == com.music.bitchord.data.model.LikeStatus.LIKE) out += id
        }
        val localLists = com.music.bitchord.data.spotify.LocalPlaylistStore.playlists.value
        out += com.music.bitchord.data.spotify.LocalPlaylistStore.likedVideoIds(localLists)
        return out
    }

    fun prewarmOnExplore(context: Context) {
        val excluded = AppSettings.samplesSeenIds() + currentLikedIds()
        val remaining = _initialBatch.value.filter { it.song.videoId !in excluded }
        if (remaining.size >= 4) {
            if (remaining.size != _initialBatch.value.size) {
                _initialBatch.value = remaining
            }
            remaining.take(3).forEach { preloadSong(context.applicationContext, it.song) }
            return
        }
        if (prewarmJob?.isActive == true) return
        val appCtx = context.applicationContext
        prewarmJob = scope.launch {
            val liked = currentLikedIds()
            val ranker = SampleSessionRanker().apply {
                excludeIds(AppSettings.samplesSeenIds())
                excludeIds(liked)
            }
            val batch = runCatching {
                SamplesFeedRepository.fetchBatch(
                    seed = SampleSeed.Filter(SampleFilter.FOR_YOU),
                    ranker = ranker,
                    batchIndex = 0,
                    extraExcludedIds = liked,
                )
            }.getOrNull().orEmpty()

            if (batch.isNotEmpty()) {
                _initialBatch.value = batch
                _previewArtworks.value = batch.mapNotNull { it.song.thumbnailUrl }.distinct()
                // Preload the first three tracks immediately.
                batch.take(3).forEach { item ->
                    preloadSong(appCtx, item.song)
                }
            }
        }
    }

    /**
     * Called when leaving Samples so the next entry starts with fresh, unseen tracks
     * while preserving the session history inside an active session.
     */
    fun refreshAfterSession(context: Context) {
        val excluded = AppSettings.samplesSeenIds() + currentLikedIds()
        val remaining = _initialBatch.value.filter { it.song.videoId !in excluded }
        _initialBatch.value = remaining
        if (remaining.size < 4) {
            prewarmOnExplore(context)
        } else {
            remaining.take(3).forEach { preloadSong(context.applicationContext, it.song) }
        }
    }

    /**
     * Preloads media for `currentIndex`, upcoming cards (`+1`, `+2`, `+3`), and `-1`
     * while the user browses the vertical pager.
     */
    fun preloadWindow(context: Context, items: List<SampleItem>, currentIndex: Int) {
        val appCtx = context.applicationContext
        val targets = listOf(currentIndex, currentIndex + 1, currentIndex + 2, currentIndex + 3, currentIndex - 1)
        targets.forEach { idx ->
            items.getOrNull(idx)?.let { item ->
                preloadSong(appCtx, item.song)
            }
        }
    }

    /**
     * Resolves hook timestamp, Canvas, Music Video stream, and synced lyrics for [song]
     * in parallel, with strict timeouts so UI never stalls on an empty backdrop.
     */
    fun preloadSong(context: Context, song: Song) {
        val id = song.videoId
        if (id.isBlank()) return
        val flow = mediaFlows.getOrPut(id) { MutableStateFlow(PreloadedSampleMedia(videoId = id)) }
        val current = flow.value
        if (current.hookStartMs != null && current.canvasResolved && current.videoResolved && current.lyricsResolved) {
            return
        }
        if (inFlight[id]?.isActive == true) return

        val appCtx = context.applicationContext
        inFlight[id] = scope.launch {
            try {
                coroutineScope {
                    // 1. Canvas lookup (fast, native portrait) with timeout guard.
                    val canvasJob = async {
                        if (flow.value.canvasResolved) return@async
                        val cached = CanvasRepository.cached(song)
                        val found = cached ?: withTimeoutOrNull(4_000L) {
                            runCatching {
                                CanvasRepository.canvasFor(song, urgency = CanvasUrgency.PLAYER)
                            }.getOrNull()
                        }
                        update(id) { it.copy(canvas = found, canvasResolved = true) }
                    }

                    // 2. Official YouTube Music Video stream (720p) with visionOS fallback & timeout guard.
                    val videoJob = async {
                        if (flow.value.videoResolved) return@async
                        val stream = withTimeoutOrNull(6_000L) {
                            runCatching {
                                val mvId = if (song.isVideo) {
                                    song.videoId
                                } else {
                                    YtMusicRepository.pairedVersion(song)
                                        ?: YtMusicRepository.resolveVideo(song)?.videoId
                                }
                                if (mvId.isNullOrBlank()) {
                                    null
                                } else {
                                    runCatching { InnerTubeXResolver.extractVideo(mvId, 720) }.getOrNull()
                                        ?: runCatching {
                                            InnerTubeXResolver.extractVideo(
                                                mvId,
                                                720,
                                                client = InnerTubeXResolver.VISIONOS_CLIENT,
                                            )
                                        }.getOrNull()
                                }
                            }.getOrNull()
                        }
                        update(id) { it.copy(videoStream = stream, videoResolved = true) }
                    }

                    // 3. BestPart hook timestamp.
                    val hookJob = async {
                        if (flow.value.hookStartMs != null) return@async
                        val known = BestParts.known(id)?.startMs
                        val startMs = known ?: withTimeoutOrNull(2_500L) {
                            runCatching { BestParts.startFor(appCtx, song).startMs }.getOrNull()
                        } ?: BestPart.fallbackMs(song.durationText.durationMillis())
                        update(id) { it.copy(hookStartMs = startMs) }
                    }

                    // 4. Synced lyrics (for Cover & Lyrics interactive scrubber).
                    // Matches the main player's exact provider selection, order, and sync rules.
                    val lyricsJob = async {
                        if (flow.value.lyricsResolved) return@async
                        val lines = if (AppSettings.syncedLyrics.value) {
                            runCatching {
                                val dur = song.durationText.durationMillis()
                                LyricsRepository.lyrics(
                                    videoId = song.videoId,
                                    title = song.title,
                                    artist = song.artist,
                                    durationMs = dur,
                                    album = song.albumName,
                                    sources = AppSettings.lyricsSources.value,
                                    order = AppSettings.lyricsSourceOrder.value,
                                    prioritizeSyllableSync = AppSettings.prioritizeSyllableSync.value,
                                )?.lines.orEmpty()
                                    .filter { it.timeMs >= 0 && it.text.isNotBlank() }
                                    // Only keep genuinely timestamped synced lyrics so plain text
                                    // lyrics (all timeMs == 0) never display the wrong section.
                                    .takeIf { synced -> synced.any { it.timeMs > 0L } }
                                    .orEmpty()
                            }.getOrNull().orEmpty()
                        } else {
                            emptyList()
                        }
                        update(id) { it.copy(lyrics = lines, lyricsResolved = true) }
                    }

                    canvasJob.await()
                    videoJob.await()
                    hookJob.await()
                    lyricsJob.await()
                }
            } finally {
                inFlight.remove(id)
            }
        }
    }

    /** Marks a video stream as unusable (e.g. 403 or decode error) so UI falls back cleanly. */
    fun markVideoFailed(videoId: String) {
        update(videoId) { it.copy(videoStream = null, videoResolved = true) }
    }

    /**
     * Re-fetches synced lyrics with the exact ExoPlayer-reported [durationMs] when
     * the song's catalog metadata lacked a duration (preventing wrong-version matches).
     */
    fun refreshLyricsWithDuration(song: Song, durationMs: Long) {
        val id = song.videoId
        if (id.isBlank() || durationMs <= 0L || song.durationText.durationMillis() > 0L) return
        if (!AppSettings.syncedLyrics.value) return
        val existing = mediaFlows[id]?.value ?: return
        if (existing.lyrics.isNotEmpty()) return
        scope.launch {
            val lines = runCatching {
                LyricsRepository.lyrics(
                    videoId = song.videoId,
                    title = song.title,
                    artist = song.artist,
                    durationMs = durationMs,
                    album = song.albumName,
                    sources = AppSettings.lyricsSources.value,
                    order = AppSettings.lyricsSourceOrder.value,
                    prioritizeSyllableSync = AppSettings.prioritizeSyllableSync.value,
                )?.lines.orEmpty()
                    .filter { it.timeMs >= 0 && it.text.isNotBlank() }
                    .takeIf { synced -> synced.any { it.timeMs > 0L } }
                    .orEmpty()
            }.getOrNull().orEmpty()
            if (lines.isNotEmpty()) {
                update(id) { it.copy(lyrics = lines, lyricsResolved = true) }
            }
        }
    }

    private fun update(videoId: String, transform: (PreloadedSampleMedia) -> PreloadedSampleMedia) {
        val flow = mediaFlows.getOrPut(videoId) { MutableStateFlow(PreloadedSampleMedia(videoId = videoId)) }
        flow.value = transform(flow.value)
    }
}
