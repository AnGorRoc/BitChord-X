package com.music.bitchord.ui.samples

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoAwesomeMotion
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.NotInterested
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.music.bitchord.R
import com.music.bitchord.data.LikeState
import com.music.bitchord.data.model.LikeStatus
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.model.artworkAt
import com.music.bitchord.data.model.durationMillis
import com.music.bitchord.data.samples.SampleFilter
import com.music.bitchord.data.samples.SampleItem
import com.music.bitchord.data.samples.SampleReason
import com.music.bitchord.data.samples.SampleSeed
import com.music.bitchord.data.samples.SampleSessionRanker
import com.music.bitchord.data.samples.SamplesFeedRepository
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.ui.components.IosMenuPopover
import com.music.bitchord.ui.components.IosMenuRow
import com.music.bitchord.ui.components.IosMenuSeparator
import com.music.bitchord.ui.components.backdrop.backdrops.layerBackdrop
import com.music.bitchord.ui.components.backdrop.backdrops.rememberLayerBackdrop
import com.music.bitchord.ui.haptics.Haptic
import com.music.bitchord.ui.haptics.rememberHaptics
import com.music.bitchord.ui.rememberIsForeground
import com.music.bitchord.ui.replay.year.BestPart
import com.music.bitchord.ui.replay.year.BestParts
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.roundToInt
import kotlin.random.Random

private data class HeartBurstEvent(
    val id: Long,
    val position: Offset,
    val tiltDegrees: Float,
)

private data class SamplesMenuTarget(
    val item: SampleItem,
    val pageIndex: Int,
)

private val TopButtonGlassFill = Color.White.copy(alpha = 0.16f)
private val TopButtonGlassBorder = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.24f))

/**
 * Full-screen vertical swipeable music discovery feed (YT Music Samples style).
 */
@Composable
fun SamplesScreen(
    initialSeed: SampleSeed = SampleSeed.Filter(SampleFilter.FOR_YOU),
    miniPlayerTargetBounds: MiniPlayerMorphBounds? = null,
    onClose: () -> Unit,
    onStartPlayFullSong: (Song, startPositionMs: Long, openLyrics: Boolean) -> Unit,
    onFinishPlayFullHandoff: () -> Unit,
    onAddToQueue: (Song) -> Unit,
    onAddToPlaylist: (Song) -> Unit,
    onToggleLike: (Song) -> Unit,
    onOpenArtist: (browseId: String?, name: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val haptics = rememberHaptics()
    val isForeground = rememberIsForeground()

    // Live layer backdrop so IosMenuPopover renders with the exact frosted Liquid Glass blur as the player.
    val samplesBackdrop = rememberLayerBackdrop()

    var activeSeed by remember(initialSeed) { mutableStateOf(initialSeed) }
    val ranker = remember {
        SampleSessionRanker().apply { excludeIds(AppSettings.samplesSeenIds()) }
    }

    val preloadedInitial = remember(initialSeed) {
        if (initialSeed == SampleSeed.Filter(SampleFilter.FOR_YOU)) {
            val excluded = AppSettings.samplesSeenIds() + SamplesPreloader.currentLikedIds()
            SamplesPreloader.initialBatch.value.filter { it.song.videoId !in excluded }
        } else {
            emptyList()
        }
    }

    val items = remember {
        mutableStateListOf<SampleItem>().apply { addAll(preloadedInitial) }
    }
    var isLoadingInitial by remember { mutableStateOf(preloadedInitial.isEmpty()) }
    var isLoadingMore by remember { mutableStateOf(false) }
    var loadError by remember { mutableStateOf(false) }
    var batchIndex by remember { mutableIntStateOf(if (preloadedInitial.isNotEmpty()) 1 else 0) }
    var usedPreloadedBatch by remember { mutableStateOf(preloadedInitial.isNotEmpty()) }

    var muted by remember { mutableStateOf(false) }
    var visualMode by remember { mutableStateOf(SampleVisualMode.AUTO) }
    var autoAdvance by remember { mutableStateOf(AppSettings.samplesAutoAdvance.value) }
    var cleanView by remember { mutableStateOf(false) }
    var lyricsOverlayOpen by remember { mutableStateOf(false) }
    var statusBanner by remember { mutableStateOf<String?>(null) }

    var menuTarget by remember { mutableStateOf<SamplesMenuTarget?>(null) }
    var menuAnchor by remember { mutableStateOf<Rect?>(null) }

    var handoffItem by remember { mutableStateOf<SampleItem?>(null) }
    var handoffSourceBounds by remember { mutableStateOf<MiniPlayerMorphBounds?>(null) }
    val handoffProgress = remember { Animatable(0f) }

    val pagerState = rememberPagerState(pageCount = { items.size })

    val videoPool = remember(context) { SampleVideoPool(context.applicationContext) }
    DisposableEffect(videoPool) {
        onDispose {
            videoPool.releaseAll()
            SamplesPreloader.refreshAfterSession(context)
        }
    }

    // Close lyrics overlay cleanly when switching cards.
    LaunchedEffect(pagerState.currentPage) {
        lyricsOverlayOpen = false
    }

    // True immersive fullscreen when holding for cleanView: hide Android status bar & nav bar.
    DisposableEffect(cleanView, view) {
        val window = context.findActivity()?.window
        if (window != null) {
            val controller = WindowCompat.getInsetsController(window, view)
            if (cleanView) {
                controller.systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                controller.hide(WindowInsetsCompat.Type.systemBars())
            } else {
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
        onDispose {
            val win = context.findActivity()?.window
            if (win != null) {
                WindowCompat.getInsetsController(win, view)
                    .show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    val audioEngine = remember(context) {
        SampleAudioEngine(
            context = context.applicationContext,
            scope = scope,
            onClipWindowCompleted = {
                scope.launch {
                    val next = pagerState.currentPage + 1
                    if (next < items.size) {
                        pagerState.animateScrollToPage(next)
                    }
                }
            },
        )
    }

    DisposableEffect(audioEngine) {
        onDispose { audioEngine.release() }
    }

    LaunchedEffect(muted) { audioEngine.muted = muted }
    LaunchedEffect(autoAdvance) { audioEngine.autoAdvance = autoAdvance }
    LaunchedEffect(isForeground) { audioEngine.setPaused(!isForeground) }

    val activeAudioVideoId by audioEngine.activeVideoId.collectAsStateWithLifecycle()
    val trackDurationMs by audioEngine.trackDurationMs.collectAsStateWithLifecycle()
    val isPlaying by audioEngine.isPlaying.collectAsStateWithLifecycle()
    val isBuffering by audioEngine.isBuffering.collectAsStateWithLifecycle()
    val positionMs by audioEngine.positionMs.collectAsStateWithLifecycle()
    val clipProgress by audioEngine.clipProgress.collectAsStateWithLifecycle()
    val windowStartMs by audioEngine.windowStartMs.collectAsStateWithLifecycle()
    val windowEndMs by audioEngine.windowEndMs.collectAsStateWithLifecycle()

    // When ExoPlayer reports the real duration for a song whose catalog metadata lacked it,
    // retry lyrics lookup with exact duration so synced lyrics always match the right version.
    LaunchedEffect(activeAudioVideoId, trackDurationMs) {
        val id = activeAudioVideoId ?: return@LaunchedEffect
        if (trackDurationMs <= 0L) return@LaunchedEffect
        val song = items.firstOrNull { it.song.videoId == id }?.song ?: return@LaunchedEffect
        SamplesPreloader.refreshLyricsWithDuration(song, trackDurationMs)
    }

    LaunchedEffect(statusBanner) {
        if (statusBanner != null) {
            delay(1_800L)
            statusBanner = null
        }
    }

    fun showBanner(msg: String) {
        statusBanner = msg
    }

    LaunchedEffect(activeSeed) {
        if (usedPreloadedBatch && activeSeed == SampleSeed.Filter(SampleFilter.FOR_YOU) && items.isNotEmpty()) {
            usedPreloadedBatch = false
            ranker.excludeIds(items.map { it.song.videoId })
            return@LaunchedEffect
        }
        isLoadingInitial = true
        loadError = false
        batchIndex = 0
        ranker.reset()
        ranker.excludeIds(AppSettings.samplesSeenIds())
        items.clear()
        audioEngine.play(null)

        val fetched = withContext(Dispatchers.IO) {
            runCatching {
                SamplesFeedRepository.fetchBatch(
                    seed = activeSeed,
                    ranker = ranker,
                    batchIndex = 0,
                    extraExcludedIds = SamplesPreloader.currentLikedIds(),
                )
            }.getOrNull().orEmpty()
        }
        items.addAll(fetched)
        batchIndex = 1
        isLoadingInitial = false
        loadError = fetched.isEmpty()
    }

    LaunchedEffect(pagerState.currentPage, items.size) {
        if (items.isNotEmpty() && !isLoadingMore && pagerState.currentPage >= items.size - 4) {
            isLoadingMore = true
            val nextBatch = withContext(Dispatchers.IO) {
                runCatching {
                    SamplesFeedRepository.fetchBatch(
                        seed = activeSeed,
                        ranker = ranker,
                        batchIndex = batchIndex,
                        extraExcludedIds = SamplesPreloader.currentLikedIds(),
                    )
                }.getOrNull().orEmpty()
            }
            if (nextBatch.isNotEmpty()) {
                items.addAll(nextBatch)
                batchIndex++
            }
            isLoadingMore = false
        }
    }

    var lastSettledIndex by remember { mutableIntStateOf(-1) }
    var pageEnteredAtMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(pagerState.settledPage, items.size) {
        val currentIdx = pagerState.settledPage
        val currentItem = items.getOrNull(currentIdx) ?: return@LaunchedEffect

        val now = System.currentTimeMillis()
        if (lastSettledIndex >= 0 && lastSettledIndex != currentIdx) {
            items.getOrNull(lastSettledIndex)?.let { prev ->
                ranker.recordDwell(prev, now - pageEnteredAtMs)
            }
        }
        lastSettledIndex = currentIdx
        pageEnteredAtMs = now

        // Persist seen ID so future Samples sessions never repeat this track,
        // while keeping it in `items` so scrolling back up works seamlessly.
        AppSettings.recordSampleSeen(currentItem.song.videoId)

        SamplesPreloader.preloadWindow(context, items, currentIdx)

        val startMs = resolveHookStartFast(context, currentItem.song)
        val clip = audioEngine.clipFor(currentItem.song, startMs, currentItem.clipDurationMs)
        audioEngine.setPaused(!isForeground)
        audioEngine.play(clip)

        // Prime both audio AND video ExoPlayers for neighbour cards (+1 prioritized, then -1)
        // so swiping starts with buffered frames ready immediately.
        listOf(currentIdx + 1, currentIdx - 1).forEach { neighbourIdx ->
            items.getOrNull(neighbourIdx)?.let { neighbour ->
                scope.launch {
                    val neighbourStart = resolveHookStartFast(context, neighbour.song)
                    val neighbourClip = audioEngine.clipFor(
                        neighbour.song,
                        neighbourStart,
                        neighbour.clipDurationMs,
                    )
                    audioEngine.prime(neighbourClip)

                    // Wait for neighbour's video stream URL if resolving, then pre-buffer on videoPool.
                    val resolved = withTimeoutOrNull(6_000L) {
                        SamplesPreloader.mediaFlow(neighbour.song.videoId)
                            .first { it.videoStream != null || it.videoResolved }
                    }
                    resolved?.videoStream?.let { stream ->
                        videoPool.prime(stream, neighbourStart)
                    }
                }
            }
        }
    }

    fun triggerPlayFullHandoff(item: SampleItem, isActive: Boolean, sourceBounds: MiniPlayerMorphBounds?) {
        if (handoffItem != null) return
        haptics.play(Haptic.Select)
        ranker.recordPlayFull(item)
        val pos = if (isActive) audioEngine.currentPlaybackPositionMs() else 0L
        val fromLyrics = lyricsOverlayOpen
        if (fromLyrics) {
            // Playing from lyrics opens the full player directly on its Lyrics screen.
            onStartPlayFullSong(item.song, pos, true)
            onFinishPlayFullHandoff()
            return
        }
        // Start playback immediately so the real MiniPlayer behind Samples updates and
        // reports its exact window bounds, then morph directly into those real bounds.
        handoffSourceBounds = sourceBounds
        handoffItem = item
        onStartPlayFullSong(item.song, pos, false)
        scope.launch {
            handoffProgress.snapTo(0f)
            handoffProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 340, easing = FastOutSlowInEasing),
            )
            onFinishPlayFullHandoff()
        }
    }

    val contentFade = 1f - handoffProgress.value

    Box(modifier = modifier.fillMaxSize()) {
        // Main Samples layer captured into samplesBackdrop so IosMenuPopover blurs it live.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(samplesBackdrop)
                .background(Color.Black.copy(alpha = contentFade)),
        ) {
            when {
                isLoadingInitial -> {
                    Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(34.dp),
                        )
                        Text(
                            text = stringResource(R.string.samples_loading),
                            color = Color.White.copy(alpha = 0.8f),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
                loadError || items.isEmpty() -> {
                    Column(
                        modifier = Modifier.align(Alignment.Center).padding(horizontal = 32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.samples_empty_title),
                            color = Color.White,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Surface(
                            onClick = { activeSeed = SampleSeed.Filter(SampleFilter.FOR_YOU) },
                            shape = RoundedCornerShape(50),
                            color = TopButtonGlassFill,
                            border = TopButtonGlassBorder,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                Text(
                                    text = stringResource(R.string.retry),
                                    color = Color.White,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp,
                                )
                            }
                        }
                    }
                }
                else -> {
                    VerticalPager(
                        state = pagerState,
                        beyondViewportPageCount = 1,
                        // Disable pager vertical swipe while lyrics overlay is open so scrolling lyrics never fights the pager.
                        userScrollEnabled = handoffItem == null && !lyricsOverlayOpen,
                        key = { index -> items.getOrNull(index)?.song?.videoId ?: index },
                        modifier = Modifier
                            .fillMaxSize()
                            .alpha(contentFade),
                    ) { page ->
                        val item = items[page]
                        val isActivePage = page == pagerState.settledPage
                        val audioMatchesCard = isActivePage && activeAudioVideoId == item.song.videoId
                        val fallbackStart = SamplesPreloader.peek(item.song.videoId)?.hookStartMs ?: 0L

                        SampleCardPage(
                            item = item,
                            visualMode = visualMode,
                            videoPool = videoPool,
                            isActivePage = isActivePage,
                            isPlaying = isPlaying && audioMatchesCard,
                            isBuffering = isBuffering && audioMatchesCard,
                            positionMs = if (audioMatchesCard) positionMs else fallbackStart,
                            windowStartMs = if (audioMatchesCard) windowStartMs else fallbackStart,
                            windowEndMs = if (audioMatchesCard) windowEndMs else fallbackStart + item.clipDurationMs,
                            clipProgress = if (audioMatchesCard) clipProgress else 0f,
                            cleanView = cleanView,
                            lyricsOverlayOpen = lyricsOverlayOpen && isActivePage,
                            onOpenLyricsOverlay = { lyricsOverlayOpen = true },
                            hideBottomMetadata = handoffItem != null,
                            onTogglePlayPause = {
                                haptics.play(Haptic.Tick)
                                audioEngine.togglePlayPause()
                            },
                            onCleanViewChange = { cleanView = it },
                            onEnsureLiked = {
                                haptics.play(Haptic.Select)
                                ranker.recordLike(item)
                                val likedNow = LikeState.overrides.value[item.song.videoId] == LikeStatus.LIKE
                                if (!likedNow) {
                                    onToggleLike(item.song)
                                }
                            },
                            onToggleLike = {
                                haptics.play(Haptic.Select)
                                ranker.recordLike(item)
                                onToggleLike(item.song)
                            },
                            onAddToPlaylist = {
                                haptics.play(Haptic.Tick)
                                ranker.recordSave(item)
                                onAddToPlaylist(item.song)
                            },
                            onAddToQueue = {
                                haptics.play(Haptic.Select)
                                ranker.recordSave(item)
                                onAddToQueue(item.song)
                                showBanner(context.getString(R.string.samples_added_to_queue))
                            },
                            onShare = {
                                haptics.play(Haptic.Tick)
                                shareSampleTrack(context, item.song)
                            },
                            onPlayFull = { sourceBounds ->
                                triggerPlayFullHandoff(item, isActivePage, sourceBounds)
                            },
                            onSwipeNextFromLyrics = {
                                val next = page + 1
                                if (next < items.size) {
                                    lyricsOverlayOpen = false
                                    scope.launch { pagerState.animateScrollToPage(next) }
                                }
                            },
                            onSwipePrevFromLyrics = {
                                val prev = page - 1
                                if (prev >= 0) {
                                    lyricsOverlayOpen = false
                                    scope.launch { pagerState.animateScrollToPage(prev) }
                                }
                            },
                            onOpenArtist = {
                                haptics.play(Haptic.Tick)
                                onOpenArtist(item.song.artistId, item.song.artist)
                            },
                            onOpenMenu = { anchor ->
                                haptics.play(Haptic.Tap)
                                menuAnchor = anchor
                                menuTarget = SamplesMenuTarget(item, page)
                            },
                            onSeekProgress = { fraction ->
                                audioEngine.seekToProgress(fraction)
                            },
                            onSeekLyricMs = { targetMs ->
                                haptics.play(Haptic.Tick)
                                audioEngine.seekToAbsoluteMs(targetMs)
                            },
                        )
                    }
                }
            }

            // Top Chrome: Back button, filter chips, and Mute/Close-Lyrics toggle (all sharing the exact X frosted glass style).
            AnimatedVisibility(
                visible = !cleanView && handoffItem == null,
                enter = fadeIn(tween(180)),
                exit = fadeOut(tween(180)),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(top = 10.dp),
            ) {
                SamplesTopOverlay(
                    activeSeed = activeSeed,
                    muted = muted,
                    lyricsOverlayOpen = lyricsOverlayOpen,
                    onBack = {
                        if (lyricsOverlayOpen) lyricsOverlayOpen = false else onClose()
                    },
                    onSelectFilter = { filter ->
                        haptics.play(Haptic.Tick)
                        lyricsOverlayOpen = false
                        activeSeed = SampleSeed.Filter(filter)
                    },
                    onToggleMute = {
                        haptics.play(Haptic.Tick)
                        muted = !muted
                    },
                    onCloseLyrics = {
                        haptics.play(Haptic.Tick)
                        lyricsOverlayOpen = false
                    },
                )
            }

            // Transient pill banner.
            AnimatedVisibility(
                visible = statusBanner != null && handoffItem == null,
                enter = fadeIn(tween(160)) + scaleIn(initialScale = 0.92f),
                exit = fadeOut(tween(160)) + scaleOut(targetScale = 0.92f),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 64.dp),
            ) {
                statusBanner?.let { text ->
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color.Black.copy(alpha = 0.72f),
                        border = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.2f)),
                    ) {
                        Text(
                            text = text,
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        )
                    }
                }
            }

            // Play -> Real MiniPlayer capsule morph overlay (pixel-aligned to actual MiniPlayer bounds).
            handoffItem?.let { morphItem ->
                MiniPlayerMorphOverlay(
                    song = morphItem.song,
                    progress = handoffProgress.value,
                    sourceBounds = handoffSourceBounds,
                    targetBounds = miniPlayerTargetBounds,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        // Three-dots popup using the exact player IosMenuPopover style with live blurred backdrop!
        IosMenuPopover(
            item = menuTarget,
            anchor = menuAnchor,
            onDismiss = { menuTarget = null },
            backdrop = samplesBackdrop,
        ) { target ->
            val targetMedia by SamplesPreloader.mediaFlow(target.item.song.videoId).collectAsState()
            val hasCanvas = targetMedia.canvas != null
            val hasVideo = targetMedia.videoStream != null
            val canvasActive = hasCanvas && (visualMode == SampleVisualMode.CANVAS || visualMode == SampleVisualMode.AUTO)
            val videoActive = hasVideo && (visualMode == SampleVisualMode.VIDEO || (visualMode == SampleVisualMode.AUTO && !hasCanvas))
            val coverActive = visualMode == SampleVisualMode.ARTWORK || (!hasCanvas && !hasVideo)

            Column(
                modifier = Modifier
                    .width(256.dp)
                    .padding(vertical = 8.dp),
            ) {
                // Song header matching player popup style.
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    AsyncImage(
                        model = target.item.song.thumbnailUrl,
                        contentDescription = target.item.song.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.White.copy(alpha = 0.1f)),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = target.item.song.title,
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = target.item.song.artist,
                            color = Color.White.copy(alpha = 0.68f),
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                IosMenuSeparator()
                if (hasCanvas) {
                    IosMenuRow(
                        label = stringResource(R.string.samples_visual_canvas),
                        icon = if (canvasActive) Icons.Rounded.Check else Icons.Rounded.AutoAwesomeMotion,
                        onClick = {
                            menuTarget = null
                            visualMode = SampleVisualMode.CANVAS
                            showBanner(context.getString(R.string.samples_visual_canvas_active))
                        },
                    )
                }
                if (hasVideo) {
                    IosMenuRow(
                        label = stringResource(R.string.samples_visual_video),
                        icon = if (videoActive) Icons.Rounded.Check else Icons.Rounded.Movie,
                        onClick = {
                            menuTarget = null
                            visualMode = SampleVisualMode.VIDEO
                            showBanner(context.getString(R.string.samples_visual_video_active))
                        },
                    )
                }
                IosMenuRow(
                    label = stringResource(R.string.samples_visual_cover),
                    icon = if (coverActive) Icons.Rounded.Check else Icons.Rounded.Album,
                    onClick = {
                        menuTarget = null
                        visualMode = SampleVisualMode.ARTWORK
                        showBanner(context.getString(R.string.samples_visual_cover_active))
                    },
                )
                IosMenuSeparator()
                IosMenuRow(
                    label = stringResource(R.string.samples_menu_open_artist),
                    icon = Icons.Rounded.Person,
                    onClick = {
                        menuTarget = null
                        onOpenArtist(target.item.song.artistId, target.item.song.artist)
                    },
                )
                IosMenuRow(
                    label = stringResource(
                        if (autoAdvance) R.string.samples_menu_loop_clip
                        else R.string.samples_menu_auto_advance,
                    ),
                    icon = if (autoAdvance) Icons.Rounded.Repeat else Icons.Rounded.SkipNext,
                    onClick = {
                        menuTarget = null
                        autoAdvance = !autoAdvance
                        AppSettings.setSamplesAutoAdvance(autoAdvance)
                        showBanner(
                            context.getString(
                                if (autoAdvance) R.string.samples_auto_advance_on
                                else R.string.samples_auto_advance_off,
                            ),
                        )
                    },
                )
                IosMenuSeparator()
                IosMenuRow(
                    label = stringResource(R.string.samples_menu_not_interested),
                    icon = Icons.Rounded.NotInterested,
                    onClick = {
                        menuTarget = null
                        haptics.play(Haptic.Tick)
                        ranker.recordNotInterested(target.item)
                        showBanner(context.getString(R.string.samples_not_interested_done))
                        scope.launch {
                            val next = target.pageIndex + 1
                            if (next < items.size) {
                                pagerState.animateScrollToPage(next)
                            }
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun SampleCardPage(
    item: SampleItem,
    visualMode: SampleVisualMode,
    videoPool: SampleVideoPool,
    isActivePage: Boolean,
    isPlaying: Boolean,
    isBuffering: Boolean,
    positionMs: Long,
    windowStartMs: Long,
    windowEndMs: Long,
    clipProgress: Float,
    cleanView: Boolean,
    lyricsOverlayOpen: Boolean,
    onOpenLyricsOverlay: () -> Unit,
    hideBottomMetadata: Boolean,
    onTogglePlayPause: () -> Unit,
    onCleanViewChange: (Boolean) -> Unit,
    onEnsureLiked: () -> Unit,
    onToggleLike: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onAddToQueue: () -> Unit,
    onShare: () -> Unit,
    onPlayFull: (sourceBounds: MiniPlayerMorphBounds?) -> Unit,
    onSwipeNextFromLyrics: () -> Unit,
    onSwipePrevFromLyrics: () -> Unit,
    onOpenArtist: () -> Unit,
    onOpenMenu: (Rect?) -> Unit,
    onSeekProgress: (Float) -> Unit,
    onSeekLyricMs: (Long) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val likeOverrides by LikeState.overrides.collectAsState()
    val isLiked = likeOverrides[item.song.videoId] == LikeStatus.LIKE

    var showPauseIndicator by remember(item.song.videoId) { mutableStateOf(false) }
    var moreButtonBounds by remember { mutableStateOf<Rect?>(null) }
    var artBounds by remember { mutableStateOf<Rect?>(null) }
    var textBounds by remember { mutableStateOf<Rect?>(null) }
    fun currentMorphSource(): MiniPlayerMorphBounds? {
        val a = artBounds ?: return null
        val t = textBounds ?: return null
        return MiniPlayerMorphBounds(artBounds = a, textBounds = t)
    }

    val heartBursts = remember(item.song.videoId) { mutableStateListOf<HeartBurstEvent>() }
    var lastTapMs by remember(item.song.videoId) { mutableLongStateOf(0L) }
    var rapidTapCount by remember(item.song.videoId) { mutableIntStateOf(0) }
    var pendingSingleTapJob by remember(item.song.videoId) { mutableStateOf<Job?>(null) }

    LaunchedEffect(showPauseIndicator) {
        if (showPauseIndicator) {
            delay(520L)
            showPauseIndicator = false
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Background gesture container: only active when NOT in lyrics overlay so lyrics scrolling/tapping NEVER pauses.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (!lyricsOverlayOpen) {
                        Modifier.pointerInput(item.song.videoId, cleanView, lyricsOverlayOpen) {
                            detectTapGestures(
                                onTap = { tapOffset ->
                                    if (lyricsOverlayOpen) return@detectTapGestures
                                    if (cleanView) {
                                        onCleanViewChange(false)
                                        return@detectTapGestures
                                    }
                                    val now = System.currentTimeMillis()
                                    if (now - lastTapMs <= 300L) {
                                        pendingSingleTapJob?.cancel()
                                        pendingSingleTapJob = null
                                        rapidTapCount++
                                        lastTapMs = now
                                        onEnsureLiked()
                                        val burstId = System.nanoTime()
                                        val tilt = Random.nextFloat() * 20f - 10f
                                        if (heartBursts.size >= MAX_CONCURRENT_HEARTS) {
                                            heartBursts.removeAt(0)
                                        }
                                        heartBursts += HeartBurstEvent(burstId, tapOffset, tilt)
                                        scope.launch {
                                            delay(560L)
                                            heartBursts.removeAll { it.id == burstId }
                                        }
                                    } else {
                                        rapidTapCount = 1
                                        lastTapMs = now
                                        pendingSingleTapJob?.cancel()
                                        pendingSingleTapJob = scope.launch {
                                            delay(240L)
                                            if (rapidTapCount == 1 && !lyricsOverlayOpen) {
                                                onTogglePlayPause()
                                                showPauseIndicator = true
                                            }
                                            rapidTapCount = 0
                                        }
                                    }
                                },
                                onLongPress = {
                                    pendingSingleTapJob?.cancel()
                                    pendingSingleTapJob = null
                                    onCleanViewChange(true)
                                },
                            )
                        }
                    } else {
                        Modifier
                    },
                ),
        ) {
            SampleVisualLayer(
                song = item.song,
                visualMode = visualMode,
                videoPool = videoPool,
                isActivePage = isActivePage,
                isPlaying = isPlaying,
                positionMs = positionMs,
                windowStartMs = windowStartMs,
                windowEndMs = windowEndMs,
                lyricsOverlayOpen = lyricsOverlayOpen,
                onOpenLyricsOverlay = {
                    // Cancel any pending tap so opening lyrics NEVER pauses playback.
                    pendingSingleTapJob?.cancel()
                    pendingSingleTapJob = null
                    rapidTapCount = 0
                    onOpenLyricsOverlay()
                },
                onSeekToLyricMs = onSeekLyricMs,
            )
        }

        if (isBuffering && isActivePage && !lyricsOverlayOpen) {
            CircularProgressIndicator(
                color = Color.White.copy(alpha = 0.72f),
                strokeWidth = 2.dp,
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(28.dp),
            )
        }

        AnimatedVisibility(
            visible = showPauseIndicator && heartBursts.isEmpty(),
            enter = fadeIn(tween(110)) + scaleIn(initialScale = 0.75f),
            exit = fadeOut(tween(180)) + scaleOut(targetScale = 0.85f),
            modifier = Modifier.align(Alignment.Center),
        ) {
            Surface(
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.48f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
                modifier = Modifier.size(64.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(34.dp),
                    )
                }
            }
        }

        heartBursts.forEach { burst ->
            key(burst.id) {
                SubtleHeartBurst(
                    event = burst,
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        }

        // Bottom overlay: metadata on left, frameless shadowed icons + accented Play pill on right, touchable progress bar.
        AnimatedVisibility(
            visible = !cleanView && !hideBottomMetadata,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(180)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding(),
        ) {
            var lyricsSwipeDragY by remember(item.song.videoId, lyricsOverlayOpen) { mutableFloatStateOf(0f) }
            val swipeThresholdPx = with(density) { 48.dp.toPx() }
            val thumbArtUrl = remember(item.song.thumbnailUrl) {
                item.song.thumbnailUrl.artworkAt(256) ?: item.song.thumbnailUrl
            }

            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 14.dp, bottom = 12.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 12.dp, bottom = 4.dp)
                            .then(
                                if (lyricsOverlayOpen) {
                                    Modifier
                                        .graphicsLayer {
                                            translationY = (lyricsSwipeDragY * 0.25f).coerceIn(-40f, 40f)
                                        }
                                        .pointerInput(item.song.videoId, lyricsOverlayOpen) {
                                            detectVerticalDragGestures(
                                                onDragStart = { lyricsSwipeDragY = 0f },
                                                onVerticalDrag = { change, dragAmount ->
                                                    change.consume()
                                                    lyricsSwipeDragY += dragAmount
                                                },
                                                onDragEnd = {
                                                    when {
                                                        lyricsSwipeDragY < -swipeThresholdPx -> onSwipeNextFromLyrics()
                                                        lyricsSwipeDragY > swipeThresholdPx -> onSwipePrevFromLyrics()
                                                    }
                                                    lyricsSwipeDragY = 0f
                                                },
                                                onDragCancel = { lyricsSwipeDragY = 0f },
                                            )
                                        }
                                } else {
                                    Modifier
                                },
                            ),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ReasonBadge(item.reason)

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onPlayFull(currentMorphSource()) }
                                .padding(vertical = 2.dp),
                        ) {
                            AsyncImage(
                                model = thumbArtUrl,
                                contentDescription = item.song.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(48.dp)
                                    .onGloballyPositioned { coords ->
                                        artBounds = coords.boundsInWindow()
                                    }
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color.White.copy(alpha = 0.1f)),
                            )
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .onGloballyPositioned { coords ->
                                        textBounds = coords.boundsInWindow()
                                    },
                            ) {
                                Text(
                                    text = item.song.title,
                                    color = Color.White,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = TextStyle(
                                        shadow = Shadow(Color.Black.copy(alpha = 0.55f), Offset(0f, 1.5f), 8f),
                                    ),
                                )
                                Text(
                                    text = item.song.artist,
                                    color = Color.White.copy(alpha = 0.86f),
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = TextStyle(
                                        shadow = Shadow(Color.Black.copy(alpha = 0.55f), Offset(0f, 1.5f), 8f),
                                    ),
                                    modifier = Modifier.clickable(onClick = onOpenArtist),
                                )
                            }
                        }
                    }

                    // Right-side rail: frameless icons with soft dual shadow + accented Play circle pill.
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(15.dp),
                    ) {
                        val likeScale by animateFloatAsState(
                            targetValue = if (isLiked) 1.15f else 1f,
                            animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                            label = "sampleLikeScale",
                        )
                        FramelessRailButton(
                            icon = if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            label = stringResource(R.string.samples_action_like),
                            tint = if (isLiked) MaterialTheme.colorScheme.primary else Color.White,
                            iconScale = likeScale,
                            onClick = onToggleLike,
                        )
                        FramelessRailButton(
                            icon = Icons.AutoMirrored.Rounded.PlaylistAdd,
                            label = stringResource(R.string.samples_action_save),
                            onClick = onAddToPlaylist,
                        )
                        FramelessRailButton(
                            icon = Icons.AutoMirrored.Rounded.QueueMusic,
                            label = stringResource(R.string.samples_action_queue),
                            onClick = onAddToQueue,
                        )
                        FramelessRailButton(
                            icon = Icons.Rounded.Share,
                            label = stringResource(R.string.samples_action_share),
                            onClick = onShare,
                        )
                        // Play button kept as accented circular pill (as before).
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Surface(
                                onClick = { onPlayFull(currentMorphSource()) },
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primary,
                                shadowElevation = 6.dp,
                                modifier = Modifier.size(46.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = stringResource(R.string.samples_action_play),
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(26.dp),
                                    )
                                }
                            }
                            Text(
                                text = stringResource(R.string.samples_action_play),
                                color = Color.White.copy(alpha = 0.94f),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                style = TextStyle(
                                    shadow = Shadow(
                                        color = Color.Black.copy(alpha = 0.55f),
                                        offset = Offset(0f, 1.5f),
                                        blurRadius = 8f,
                                    ),
                                ),
                            )
                        }
                        FramelessRailButton(
                            icon = Icons.Rounded.MoreVert,
                            label = null,
                            onClick = { onOpenMenu(moreButtonBounds) },
                            modifier = Modifier.onGloballyPositioned { coords ->
                                moreButtonBounds = coords.boundsInWindow()
                            },
                        )
                    }
                }

                // Touchable & draggable progress bar (consumes events so scrubbing never pauses).
                TouchableSampleProgressBar(
                    progress = clipProgress,
                    onSeek = onSeekProgress,
                )
            }
        }
    }
}

private const val MAX_CONCURRENT_HEARTS = 8

/**
 * Subtle, high-FPS single-layer heart pop for double-tap likes.
 * Keyed per burst ID so rapid repeated double-taps never cancel earlier hearts
 * and render with pure GPU transforms (zero blur / zero extra child nodes).
 */
@Composable
private fun SubtleHeartBurst(
    event: HeartBurstEvent,
    tint: Color,
) {
    val progress = remember(event.id) { Animatable(0f) }
    val density = LocalDensity.current

    LaunchedEffect(event.id) {
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing),
        )
    }

    val p = progress.value
    val scale = when {
        p < 0.24f -> lerp(0.55f, 1.08f, p / 0.24f)
        p < 0.42f -> lerp(1.08f, 0.98f, (p - 0.24f) / 0.18f)
        else -> lerp(0.98f, 1.06f, (p - 0.42f) / 0.58f)
    }
    val alpha = when {
        p < 0.12f -> (p / 0.12f).coerceIn(0f, 1f)
        p < 0.52f -> 1f
        else -> (1f - (p - 0.52f) / 0.48f).coerceIn(0f, 1f)
    }
    val risePx = with(density) { (p * 28.dp.toPx()) }
    val halfSizePx = with(density) { 32.dp.toPx() }

    Icon(
        imageVector = Icons.Rounded.Favorite,
        contentDescription = null,
        tint = tint,
        modifier = Modifier
            .offset {
                IntOffset(
                    x = (event.position.x - halfSizePx).roundToInt(),
                    y = (event.position.y - halfSizePx - risePx).roundToInt(),
                )
            }
            .size(64.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                rotationZ = event.tiltDegrees
                this.alpha = alpha
            },
    )
}

/**
 * Pure shared-element morph: moves ONLY the floating artwork and title/artist text
 * directly in window coordinates from their exact Samples positions to the exact
 * measured positions of the real [com.music.bitchord.ui.components.MiniPlayer]'s
 * artwork and text underneath — with NO fake background, NO fake border, and NO
 * fake buttons. As Samples fades out, the real MiniPlayer glass capsule reveals
 * itself naturally right underneath them.
 */
@Composable
private fun MiniPlayerMorphOverlay(
    song: Song,
    progress: Float,
    sourceBounds: MiniPlayerMorphBounds?,
    targetBounds: MiniPlayerMorphBounds?,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    var overlayOrigin by remember { mutableStateOf(Offset.Zero) }
    var overlaySize by remember { mutableStateOf(androidx.compose.ui.unit.IntSize.Zero) }

    val fallbackSource = remember(overlaySize, density) {
        with(density) {
            val w = overlaySize.width.toFloat().coerceAtLeast(1f)
            val h = overlaySize.height.toFloat().coerceAtLeast(1f)
            val artLeft = 16.dp.toPx()
            val artTop = h - 100.dp.toPx()
            val artSize = 48.dp.toPx()
            MiniPlayerMorphBounds(
                artBounds = Rect(artLeft, artTop, artLeft + artSize, artTop + artSize),
                textBounds = Rect(artLeft + artSize + 12.dp.toPx(), artTop + 4.dp.toPx(), w - 84.dp.toPx(), artTop + artSize - 4.dp.toPx()),
            )
        }
    }
    val fallbackTarget = remember(overlaySize, density) {
        with(density) {
            val w = overlaySize.width.toFloat().coerceAtLeast(1f)
            val h = overlaySize.height.toFloat().coerceAtLeast(1f)
            val artLeft = 28.dp.toPx()
            val artTop = h - 132.dp.toPx()
            val artSize = 40.dp.toPx()
            MiniPlayerMorphBounds(
                artBounds = Rect(artLeft, artTop, artLeft + artSize, artTop + artSize),
                textBounds = Rect(artLeft + artSize + 10.dp.toPx(), artTop + 2.dp.toPx(), w - 120.dp.toPx(), artTop + artSize - 2.dp.toPx()),
            )
        }
    }

    val src = sourceBounds ?: fallbackSource
    val dst = targetBounds ?: fallbackTarget

    val artLeftPx = lerp(src.artBounds.left, dst.artBounds.left, progress) - overlayOrigin.x
    val artTopPx = lerp(src.artBounds.top, dst.artBounds.top, progress) - overlayOrigin.y
    val artWidthDp = with(density) { lerp(src.artBounds.width, dst.artBounds.width, progress).coerceAtLeast(1f).toDp() }
    val artHeightDp = with(density) { lerp(src.artBounds.height, dst.artBounds.height, progress).coerceAtLeast(1f).toDp() }
    val artCorner = lerp(10.dp, 8.dp, progress)

    val textLeftPx = lerp(src.textBounds.left, dst.textBounds.left, progress) - overlayOrigin.x
    val textTopPx = lerp(src.textBounds.top, dst.textBounds.top, progress) - overlayOrigin.y
    val textWidthDp = with(density) { lerp(src.textBounds.width, dst.textBounds.width, progress).coerceAtLeast(1f).toDp() }
    val textHeightDp = with(density) { lerp(src.textBounds.height, dst.textBounds.height, progress).coerceAtLeast(1f).toDp() }

    // Gentle dissolve over the final 12% right on top of the real MiniPlayer elements.
    val elementAlpha = if (progress < 0.88f) 1f else ((1f - progress) / 0.12f).coerceIn(0f, 1f)

    val titleColor = androidx.compose.ui.graphics.lerp(
        Color.White,
        MaterialTheme.colorScheme.onBackground,
        progress,
    )
    val artistColor = androidx.compose.ui.graphics.lerp(
        Color.White.copy(alpha = 0.86f),
        MaterialTheme.colorScheme.onSurfaceVariant,
        progress,
    )
    val thumbArtUrl = remember(song.thumbnailUrl) {
        song.thumbnailUrl.artworkAt(256) ?: song.thumbnailUrl
    }

    Box(
        modifier = modifier
            .onGloballyPositioned { coords ->
                overlayOrigin = coords.boundsInWindow().topLeft
                overlaySize = coords.size
            },
    ) {
        AsyncImage(
            model = thumbArtUrl,
            contentDescription = song.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .offset { IntOffset(artLeftPx.roundToInt(), artTopPx.roundToInt()) }
                .size(width = artWidthDp, height = artHeightDp)
                .graphicsLayer { alpha = elementAlpha }
                .clip(RoundedCornerShape(artCorner))
                .background(Color.White.copy(alpha = 0.1f)),
        )

        Column(
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .offset { IntOffset(textLeftPx.roundToInt(), textTopPx.roundToInt()) }
                .size(width = textWidthDp, height = textHeightDp)
                .graphicsLayer { alpha = elementAlpha },
        ) {
            Text(
                text = song.title,
                color = titleColor,
                fontSize = lerp(18f, 16f, progress).sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = song.artist,
                color = artistColor,
                fontSize = 14.sp,
                fontWeight = FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun TouchableSampleProgressBar(
    progress: Float,
    onSeek: (Float) -> Unit,
) {
    var widthPx by remember { mutableFloatStateOf(1f) }
    var scrubbing by remember { mutableStateOf(false) }
    var scrubFraction by remember { mutableFloatStateOf(progress) }

    val displayedProgress = if (scrubbing) scrubFraction else progress
    val barHeight by animateDpAsState(
        targetValue = if (scrubbing) 7.dp else 3.dp,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy),
        label = "sampleBarHeight",
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(24.dp)
            .onSizeChanged { widthPx = it.width.toFloat().coerceAtLeast(1f) }
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val frac = (offset.x / widthPx).coerceIn(0f, 1f)
                    onSeek(frac)
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        scrubbing = true
                        scrubFraction = (offset.x / widthPx).coerceIn(0f, 1f)
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        scrubFraction = (change.position.x / widthPx).coerceIn(0f, 1f)
                    },
                    onDragEnd = {
                        onSeek(scrubFraction)
                        scrubbing = false
                    },
                    onDragCancel = {
                        scrubbing = false
                    },
                )
            },
        contentAlignment = Alignment.BottomStart,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(barHeight)
                .background(Color.White.copy(alpha = 0.22f)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(displayedProgress.coerceIn(0f, 1f))
                    .height(barHeight)
                    .background(Color.White.copy(alpha = 0.96f)),
            )
        }
    }
}

@Composable
private fun SamplesTopOverlay(
    activeSeed: SampleSeed,
    muted: Boolean,
    lyricsOverlayOpen: Boolean,
    onBack: () -> Unit,
    onSelectFilter: (SampleFilter) -> Unit,
    onToggleMute: () -> Unit,
    onCloseLyrics: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Surface(
            onClick = onBack,
            shape = CircleShape,
            color = TopButtonGlassFill,
            border = TopButtonGlassBorder,
            modifier = Modifier.size(40.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.back),
                    tint = Color.White,
                    modifier = Modifier.size(20.dp),
                )
            }
        }

        val currentFilter = (activeSeed as? SampleSeed.Filter)?.filter
        LazyRow(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(horizontal = 2.dp),
        ) {
            items(SampleFilter.entries) { filter ->
                val selected = currentFilter == filter
                Surface(
                    onClick = { onSelectFilter(filter) },
                    shape = RoundedCornerShape(50),
                    color = if (selected) Color.White else TopButtonGlassFill,
                    border = if (selected) BorderStroke(0.75.dp, Color.White) else TopButtonGlassBorder,
                ) {
                    Text(
                        text = filterLabel(filter),
                        color = if (selected) Color.Black else Color.White,
                        fontSize = 13.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                    )
                }
            }
        }

        Surface(
            onClick = if (lyricsOverlayOpen) onCloseLyrics else onToggleMute,
            shape = CircleShape,
            color = TopButtonGlassFill,
            border = TopButtonGlassBorder,
            modifier = Modifier.size(40.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = when {
                        lyricsOverlayOpen -> Icons.Rounded.Close
                        muted -> Icons.AutoMirrored.Rounded.VolumeOff
                        else -> Icons.AutoMirrored.Rounded.VolumeUp
                    },
                    contentDescription = if (lyricsOverlayOpen) stringResource(R.string.close) else null,
                    tint = Color.White,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
private fun ReasonBadge(reason: SampleReason) {
    val label = when (reason) {
        SampleReason.ForYou -> stringResource(R.string.samples_reason_for_you)
        is SampleReason.SimilarToArtist -> stringResource(R.string.samples_reason_similar, reason.artistName)
        SampleReason.NewRelease -> stringResource(R.string.samples_reason_new_release)
        is SampleReason.Trending -> if (reason.region.isNullOrBlank()) {
            stringResource(R.string.samples_reason_trending)
        } else {
            stringResource(R.string.samples_reason_trending_region, reason.region!!)
        }
        is SampleReason.Mood -> reason.label
        is SampleReason.RadioSeed -> stringResource(R.string.samples_reason_radio, reason.title)
    }

    Surface(
        shape = RoundedCornerShape(50),
        color = TopButtonGlassFill,
        border = TopButtonGlassBorder,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.92f),
                modifier = Modifier.size(13.dp),
            )
            Text(
                text = label,
                color = Color.White.copy(alpha = 0.94f),
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Frameless right-side action icon with soft dual-layer social-media drop shadow:
 *  1. Wide, very transparent black ambient halo around the icon.
 *  2. Smaller, softer blurred offset shadow directly beneath the icon.
 */
@Composable
private fun FramelessRailButton(
    icon: ImageVector,
    label: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = Color.White,
    iconSizeDp: Float = 28f,
    iconScale: Float = 1f,
) {
    Column(
        modifier = modifier
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 2.dp, vertical = 1.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Box(
            modifier = Modifier.size((iconSizeDp + 16f).dp),
            contentAlignment = Alignment.Center,
        ) {
            // Layer 1: Wide, very transparent ambient black glow.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            0.0f to Color.Black.copy(alpha = 0.22f),
                            0.55f to Color.Black.copy(alpha = 0.08f),
                            1.0f to Color.Transparent,
                        ),
                    ),
            )
            // Layer 2: Tighter, softer blurred icon shadow.
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color.Black.copy(alpha = 0.34f),
                modifier = Modifier
                    .offset(x = 0.dp, y = 1.5.dp)
                    .size((iconSizeDp * 0.96f).dp)
                    .blur(2.5.dp)
                    .graphicsLayer {
                        scaleX = iconScale
                        scaleY = iconScale
                    },
            )
            // Crisp foreground icon.
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier
                    .size(iconSizeDp.dp)
                    .graphicsLayer {
                        scaleX = iconScale
                        scaleY = iconScale
                    },
            )
        }
        if (!label.isNullOrBlank()) {
            Text(
                text = label,
                color = Color.White.copy(alpha = 0.94f),
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                style = TextStyle(
                    shadow = Shadow(
                        color = Color.Black.copy(alpha = 0.50f),
                        offset = Offset(0f, 1.5f),
                        blurRadius = 10f,
                    ),
                ),
            )
        }
    }
}

@Composable
private fun filterLabel(filter: SampleFilter): String = when (filter) {
    SampleFilter.FOR_YOU -> stringResource(R.string.samples_filter_for_you)
    SampleFilter.NEW_RELEASES -> stringResource(R.string.samples_filter_new)
    SampleFilter.CHARTS -> stringResource(R.string.samples_filter_charts)
    SampleFilter.CHILL -> stringResource(R.string.samples_filter_chill)
    SampleFilter.ENERGIZE -> stringResource(R.string.samples_filter_energize)
    SampleFilter.PARTY -> stringResource(R.string.samples_filter_party)
    SampleFilter.FOCUS -> stringResource(R.string.samples_filter_focus)
    SampleFilter.WORKOUT -> stringResource(R.string.samples_filter_workout)
}

private suspend fun resolveHookStartFast(
    context: Context,
    song: Song,
): Long {
    SamplesPreloader.peek(song.videoId)?.hookStartMs?.let { return it }
    BestParts.known(song.videoId)?.let { return it.startMs }
    return withTimeoutOrNull(2_200L) {
        withContext(Dispatchers.IO) {
            runCatching { BestParts.startFor(context, song).startMs }.getOrNull()
        }
    } ?: BestPart.fallbackMs(song.durationText.durationMillis())
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun shareSampleTrack(context: Context, song: Song) {
    val url = "https://music.youtube.com/watch?v=${song.videoId}"
    val text = "${song.title} - ${song.artist}\n$url"
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(intent, song.title))
}
