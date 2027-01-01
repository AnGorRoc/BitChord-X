package com.music.bitchord.ui.samples

import android.graphics.Matrix
import android.view.TextureView
import android.view.ViewGroup
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import coil3.compose.AsyncImage
import com.music.bitchord.data.innertube.InnerTubeXResolver
import com.music.bitchord.data.lyrics.LyricLine
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.model.artworkAt
import com.music.bitchord.ui.player.AndroidCanvasArtworkPlayer
import com.music.bitchord.ui.player.CanvasContentMode
import com.music.bitchord.ui.player.MeshGradientBackground
import com.music.bitchord.ui.player.rememberArtworkColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlin.math.abs

/**
 * Visual presentation mode for a Samples card.
 */
enum class SampleVisualMode {
    AUTO,
    CANVAS,
    VIDEO,
    ARTWORK,
}

/**
 * Full-bleed visual layer for a Samples card.
 *
 * Guarantees:
 *  - Videos and canvases NEVER stretch; aspect ratio is strictly preserved, with
 *    bounded adaptation and blurred ambient edges.
 *  - Never flashes the static square cover before a preloaded/resolving video or
 *    canvas appears (even during pager swipe transitions!).
 *  - If a video fails to decode or times out, automatically falls back cleanly.
 *  - In Cover View, tapping the synced lyrics opens a player-styled interactive
 *    section lyrics scrubber without pausing playback.
 */
@Composable
internal fun SampleVisualLayer(
    song: Song,
    visualMode: SampleVisualMode,
    videoPool: SampleVideoPool,
    isActivePage: Boolean,
    isPlaying: Boolean,
    positionMs: Long,
    windowStartMs: Long,
    windowEndMs: Long,
    lyricsOverlayOpen: Boolean,
    onOpenLyricsOverlay: () -> Unit,
    onSeekToLyricMs: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val highResArtUrl = remember(song.thumbnailUrl) {
        song.thumbnailUrl.artworkAt(1080) ?: song.thumbnailUrl
    }
    val palette = rememberArtworkColors(song.thumbnailUrl)
    val media by SamplesPreloader.mediaFlow(song.videoId).collectAsState()

    LaunchedEffect(song.videoId, isActivePage) {
        if (isActivePage) {
            SamplesPreloader.preloadSong(context, song)
        }
    }

    val resolvedCanvas = media.canvas
    val resolvedVideo = media.videoStream
    val allLyrics = media.lyrics

    // Restrict displayed & scrollable lyrics strictly to the active 25-second sample clip.
    val clipLyrics = remember(allLyrics, windowStartMs, windowEndMs) {
        if (allLyrics.isEmpty() || windowEndMs <= windowStartMs) {
            emptyList()
        } else {
            val activeAtStart = allLyrics.indexOfLast { it.timeMs in 0..windowStartMs }
            val startIdx = if (activeAtStart >= 0 && windowStartMs - allLyrics[activeAtStart].timeMs <= 4_000L) {
                activeAtStart
            } else {
                allLyrics.indexOfFirst { it.timeMs >= windowStartMs }
            }
            if (startIdx < 0) {
                emptyList()
            } else {
                allLyrics.subList(startIdx, allLyrics.size).filter { it.timeMs <= windowEndMs }
            }
        }
    }

    val canShowCanvas = resolvedCanvas != null && when (visualMode) {
        SampleVisualMode.CANVAS, SampleVisualMode.AUTO -> true
        SampleVisualMode.VIDEO, SampleVisualMode.ARTWORK -> false
    }

    val canShowVideo = !canShowCanvas && resolvedVideo != null && when (visualMode) {
        SampleVisualMode.VIDEO, SampleVisualMode.AUTO -> true
        SampleVisualMode.CANVAS, SampleVisualMode.ARTWORK -> false
    }

    val effectiveShowCanvas = isActivePage && canShowCanvas
    val effectiveShowVideo = isActivePage && canShowVideo

    var videoFirstFrameRendered by remember(song.videoId, resolvedVideo?.url) { mutableStateOf(false) }
    var visualGraceExpired by remember(song.videoId, visualMode) { mutableStateOf(false) }

    // Short grace period so preloaded videos/canvases appear without flashing cover,
    // while guaranteeing the screen NEVER stays blank on just the mesh background.
    LaunchedEffect(song.videoId, visualMode, canShowCanvas, canShowVideo, videoFirstFrameRendered) {
        val visualShowing = canShowCanvas || (canShowVideo && videoFirstFrameRendered)
        if (visualShowing) {
            visualGraceExpired = false
        } else {
            delay(450L)
            visualGraceExpired = true
        }
    }

    val effectiveShowArtwork = when {
        visualMode == SampleVisualMode.ARTWORK -> true
        !canShowCanvas && !canShowVideo -> media.visualCheckComplete || visualGraceExpired
        canShowVideo && !videoFirstFrameRendered -> visualGraceExpired
        !isActivePage && !canShowCanvas -> true
        else -> false
    }

    val activeLyricIndex = remember(clipLyrics, positionMs) {
        if (clipLyrics.isEmpty()) -1
        else clipLyrics.indexOfLast { it.timeMs in 0..positionMs }
    }
    val activeLyric = clipLyrics.getOrNull(activeLyricIndex)?.text

    Box(modifier = modifier.fillMaxSize().background(Color.Black)) {
        // 1. Always-on animated artwork mesh backdrop.
        MeshGradientBackground(
            palette = palette,
            trackKey = song.videoId,
            modifier = Modifier.fillMaxSize(),
        )

        // 2. Native Canvas layer (strictly aspect-ratio preserved, never stretched).
        if (effectiveShowCanvas) {
            var canvasAspect by remember(resolvedCanvas.url) { mutableFloatStateOf(0f) }
            AsyncImage(
                model = highResArtUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .blur(44.dp)
                    .alpha(0.55f),
            )
            BoxWithConstraints(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                val screenAspect = if (maxHeight.value > 0f) maxWidth.value / maxHeight.value else 9f / 16f
                val canvasModifier = if (canvasAspect > 0f) {
                    val fitW = if (canvasAspect >= screenAspect) maxWidth else maxHeight * canvasAspect
                    val fitH = if (canvasAspect >= screenAspect) maxWidth / canvasAspect else maxHeight
                    Modifier
                        .width(fitW)
                        .height(fitH)
                } else {
                    Modifier.fillMaxSize()
                }
                // Use CROP on the exact aspect-matched container so AndroidCanvasArtworkPlayer
                // reveals its first frame immediately without blocking on portraitRevealBounds,
                // while preserving 100% of the native aspect ratio with zero stretching.
                AndroidCanvasArtworkPlayer(
                    canvas = resolvedCanvas,
                    isPlaying = isPlaying,
                    contentMode = CanvasContentMode.CROP,
                    onAspectRatioChanged = { aspect ->
                        if (aspect.isFinite() && aspect > 0f) canvasAspect = aspect
                    },
                    modifier = canvasModifier,
                )
            }
        }

        // 3. Official YouTube Music Video layer backed by the pre-buffered video pool.
        if (effectiveShowVideo) {
            SampleSyncedMusicVideo(
                stream = resolvedVideo,
                videoPool = videoPool,
                fallbackArtUrl = highResArtUrl,
                isPlaying = isPlaying,
                audioPositionMs = positionMs,
                onFirstFrameChanged = { videoFirstFrameRendered = it },
                onVideoFailed = {
                    videoFirstFrameRendered = false
                    SamplesPreloader.markVideoFailed(song.videoId)
                },
                modifier = Modifier.fillMaxSize(),
            )
        }

        // 4. Cover + Live Synced Lyrics view (crisp high-res cover sized cleanly above buttons).
        AnimatedVisibility(
            visible = effectiveShowArtwork && !lyricsOverlayOpen,
            enter = fadeIn(tween(240)),
            exit = fadeOut(tween(180)),
            modifier = Modifier.fillMaxSize(),
        ) {
            val artScale by animateFloatAsState(
                targetValue = if (isPlaying && isActivePage) 1f else 0.94f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessLow,
                ),
                label = "sampleArtScale",
            )
            Box(modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 24.dp)
                        .padding(bottom = 116.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    AsyncImage(
                        model = highResArtUrl,
                        contentDescription = song.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth(0.62f)
                            .widthIn(max = 244.dp)
                            .aspectRatio(1f)
                            .graphicsLayer {
                                scaleX = artScale
                                scaleY = artScale
                            }
                            .shadow(28.dp, RoundedCornerShape(22.dp), ambientColor = Color.Black, spotColor = Color.Black)
                            .clip(RoundedCornerShape(22.dp))
                            .background(Color.White.copy(alpha = 0.08f)),
                    )
                    Spacer(Modifier.height(20.dp))
                    // Clickable lyric strip consumes the tap cleanly so opening lyrics NEVER pauses playback.
                    Box(
                        modifier = Modifier
                            .height(68.dp)
                            .fillMaxWidth(0.84f)
                            .clip(RoundedCornerShape(14.dp))
                            .then(
                                if (clipLyrics.isNotEmpty()) {
                                    Modifier.clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                        onClick = onOpenLyricsOverlay,
                                    )
                                } else {
                                    Modifier
                                },
                            )
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        AnimatedContent(
                            targetState = activeLyric,
                            transitionSpec = {
                                fadeIn(tween(220)) togetherWith fadeOut(tween(180))
                            },
                            label = "sampleLyricLine",
                        ) { line ->
                            if (!line.isNullOrBlank()) {
                                Text(
                                    text = line,
                                    color = Color.White.copy(alpha = 0.96f),
                                    fontSize = 19.sp,
                                    lineHeight = 25.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    textAlign = TextAlign.Center,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    style = androidx.compose.ui.text.TextStyle(
                                        shadow = Shadow(
                                            color = Color.Black.copy(alpha = 0.65f),
                                            blurRadius = 10f,
                                        ),
                                    ),
                                )
                            }
                        }
                    }
                }
            }
        }

        // 5. Interactive Section Lyrics Scrubber Overlay (strictly within the 25s clip).
        AnimatedVisibility(
            visible = lyricsOverlayOpen && clipLyrics.isNotEmpty(),
            enter = fadeIn(tween(220)),
            exit = fadeOut(tween(180)),
            modifier = Modifier.fillMaxSize(),
        ) {
            InteractiveSectionLyricsScrubber(
                lyrics = clipLyrics,
                playingIndex = activeLyricIndex,
                positionMs = positionMs,
                onSeekToLine = onSeekToLyricMs,
            )
        }

        // Top scrim for filter chips & back button legibility.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(145.dp)
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = 0.62f),
                            Color.Black.copy(alpha = 0.22f),
                            Color.Transparent,
                        ),
                    ),
                ),
        )

        // Bottom scrim for track metadata & frameless action rail legibility.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(275.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.Black.copy(alpha = 0.32f),
                            Color.Black.copy(alpha = 0.82f),
                        ),
                    ),
                ),
        )
    }
}

/**
 * Interactive lyrics scrubber matching BitChordX's [com.music.bitchord.ui.player.LyricsPanel]:
 *  - Identical typography (34sp ExtraBold, 41sp lineHeight), left-anchored scale (1f active / 0.94f inactive),
 *    easing curve (CubicBezierEasing(0.41f, 0f, 0.12f, 0.99f)), and scroll lead speed (350..500ms).
 *  - Viewport-centered contentPadding (half height top & bottom) so BOTH the first and last
 *    lines stop cleanly at the vertical center (the selection anchor).
 *  - Strictly separates user drag/fling from programmatic auto-scroll so auto-scroll NEVER
 *    triggers a spurious seek or bounces a line down and back up.
 *  - Music continues playing while scrolling; seeks ONLY when a user drag/fling settles on a
 *    line different from [playingIndex].
 */
@Composable
private fun InteractiveSectionLyricsScrubber(
    lyrics: List<LyricLine>,
    playingIndex: Int,
    positionMs: Long,
    onSeekToLine: (Long) -> Unit,
) {
    val listState = rememberLazyListState()
    var userDragging by remember { mutableStateOf(false) }
    var settlingUserScroll by remember { mutableStateOf(false) }
    var pendingSeekIndex by remember { mutableIntStateOf(-1) }
    var placedInitially by remember(lyrics) { mutableStateOf(false) }

    val centeredIndex by remember {
        derivedStateOf {
            val layoutInfo = listState.layoutInfo
            val visible = layoutInfo.visibleItemsInfo
            if (visible.isEmpty()) return@derivedStateOf playingIndex.coerceAtLeast(0)
            val viewportCenter = (layoutInfo.viewportStartOffset + layoutInfo.viewportEndOffset) / 2
            visible.minByOrNull { item ->
                abs((item.offset + item.size / 2) - viewportCenter)
            }?.index ?: playingIndex.coerceAtLeast(0)
        }
    }

    // Clear pending seek once playback arrives at the target line (or after 800ms safety timeout).
    LaunchedEffect(pendingSeekIndex, playingIndex) {
        if (pendingSeekIndex < 0) return@LaunchedEffect
        if (playingIndex in (pendingSeekIndex - 1)..(pendingSeekIndex + 1)) {
            pendingSeekIndex = -1
        } else {
            delay(800L)
            pendingSeekIndex = -1
        }
    }

    // Center the active line smoothly with the exact same easing & speed as PlayerLyrics.
    // Never runs while the user is dragging, flinging, or waiting on a pending seek.
    LaunchedEffect(playingIndex, userDragging, settlingUserScroll, pendingSeekIndex, lyrics) {
        if (userDragging || settlingUserScroll || pendingSeekIndex >= 0) return@LaunchedEffect
        val target = playingIndex.takeIf { it in lyrics.indices } ?: 0
        if (lyrics.isEmpty()) return@LaunchedEffect

        // Wait until LazyColumn has measured its viewport and padding.
        snapshotFlow { listState.layoutInfo.viewportSize.height > 0 && listState.layoutInfo.visibleItemsInfo.isNotEmpty() }
            .first { it }

        val info = listState.layoutInfo
        val viewportCenter = (info.viewportStartOffset + info.viewportEndOffset) / 2
        val visibleItem = info.visibleItemsInfo.firstOrNull { it.index == target }

        if (!placedInitially) {
            listState.scrollToItem(target, scrollOffset = 0)
            val after = listState.layoutInfo
            val center = (after.viewportStartOffset + after.viewportEndOffset) / 2
            after.visibleItemsInfo.firstOrNull { it.index == target }?.let { item ->
                val delta = (item.offset + item.size / 2 - center).toFloat()
                if (abs(delta) > 1f) listState.scrollBy(delta)
            }
            placedInitially = true
            return@LaunchedEffect
        }

        val spanMs = sampleLyricScrollLead(lyrics, positionMs).toInt()
        if (visibleItem != null) {
            val distance = (visibleItem.offset + visibleItem.size / 2 - viewportCenter).toFloat()
            if (abs(distance) > 2f) {
                listState.animateScrollBy(
                    value = distance,
                    animationSpec = tween(durationMillis = spanMs, easing = PLAYER_LYRIC_EASING),
                )
            }
        } else {
            listState.animateScrollToItem(target, scrollOffset = 0)
            val after = listState.layoutInfo
            val center = (after.viewportStartOffset + after.viewportEndOffset) / 2
            after.visibleItemsInfo.firstOrNull { it.index == target }?.let { item ->
                val distance = (item.offset + item.size / 2 - center).toFloat()
                if (abs(distance) > 2f) {
                    listState.animateScrollBy(
                        value = distance,
                        animationSpec = tween(durationMillis = PLAYER_LYRIC_SETTLE_MS, easing = PLAYER_LYRIC_EASING),
                    )
                }
            }
        }
    }

    // Track ONLY genuine user drags + fling settle (never programmatic animateScrollBy),
    // so auto-scroll never triggers a seek or fights the current line.
    LaunchedEffect(listState.interactionSource) {
        listState.interactionSource.interactions.collect { interaction ->
            when (interaction) {
                is DragInteraction.Start -> {
                    userDragging = true
                    settlingUserScroll = false
                }
                is DragInteraction.Stop, is DragInteraction.Cancel -> {
                    if (userDragging) {
                        userDragging = false
                        settlingUserScroll = true
                    }
                }
            }
        }
    }

    LaunchedEffect(settlingUserScroll) {
        if (!settlingUserScroll) return@LaunchedEffect
        // Wait for fling momentum to finish before deciding the centered line.
        snapshotFlow { listState.isScrollInProgress }.first { !it }
        val targetIdx = centeredIndex
        if (targetIdx in lyrics.indices && targetIdx != playingIndex) {
            pendingSeekIndex = targetIdx
            onSeekToLine(lyrics[targetIdx].timeMs)
        }
        settlingUserScroll = false
    }

    val isUserBrowsing = userDragging || settlingUserScroll
    val focusIdx = when {
        isUserBrowsing -> centeredIndex
        pendingSeekIndex >= 0 -> pendingSeekIndex
        else -> playingIndex
    }

    // Consume background taps so touching anywhere on the lyrics overlay never pauses music.
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.56f))
            .pointerInput(Unit) { detectTapGestures { /* consume */ } },
    ) {
        // Half-viewport vertical padding ensures line 0 and the last line both stop dead-center.
        val halfViewportPad = (maxHeight / 2 - 22.dp).coerceAtLeast(140.dp)

        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(
                top = halfViewportPad,
                bottom = halfViewportPad,
                start = 24.dp,
                end = 56.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(24.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            itemsIndexed(lyrics, key = { idx, line -> "${idx}_${line.timeMs}" }) { index, line ->
                val distance = abs(index - focusIdx)
                val highlighted = distance == 0

                val targetAlpha = when {
                    highlighted -> 1f
                    isUserBrowsing && distance == 1 -> 0.64f
                    isUserBrowsing -> 0.42f
                    distance == 1 -> 0.50f
                    distance == 2 -> 0.34f
                    else -> 0.22f
                }
                val alpha by animateFloatAsState(
                    targetValue = targetAlpha,
                    animationSpec = tween(durationMillis = PLAYER_LYRIC_SETTLE_MS, easing = PLAYER_LYRIC_EASING),
                    label = "lyricRowAlpha",
                )
                val blurDp by animateDpAsState(
                    targetValue = when {
                        isUserBrowsing -> 0.dp
                        highlighted -> 0.dp
                        distance == 1 -> 1.2.dp
                        distance == 2 -> 2.4.dp
                        else -> 3.4.dp
                    },
                    animationSpec = tween(durationMillis = PLAYER_LYRIC_SETTLE_MS, easing = PLAYER_LYRIC_EASING),
                    label = "lyricRowBlur",
                )
                val scale by animateFloatAsState(
                    targetValue = if (highlighted) 1f else 0.94f,
                    animationSpec = tween(durationMillis = PLAYER_LYRIC_SETTLE_MS, easing = PLAYER_LYRIC_EASING),
                    label = "lyricRowScale",
                )

                Text(
                    text = line.text,
                    color = Color.White.copy(alpha = alpha),
                    fontSize = 34.sp,
                    lineHeight = 41.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            transformOrigin = TransformOrigin(0f, 0.5f)
                        }
                        .then(
                            if (blurDp > 0.dp) Modifier.blur(blurDp, BlurredEdgeTreatment.Unbounded)
                            else Modifier,
                        )
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            if (index != playingIndex) {
                                pendingSeekIndex = index
                                onSeekToLine(line.timeMs)
                            }
                        }
                        .padding(vertical = 2.dp),
                )
            }
        }
    }
}

private fun sampleLyricScrollLead(lines: List<LyricLine>, positionMs: Long): Long {
    val current = lines.indexOfLast { it.timeMs <= positionMs }
    if (current < 0) return PLAYER_SCROLL_LEAD_MIN_MS
    val next = lines.getOrNull(current + 1) ?: return PLAYER_SCROLL_LEAD_MIN_MS
    val gap = next.timeMs - lines[current].endMs
    return gap.coerceIn(PLAYER_SCROLL_LEAD_MIN_MS, PLAYER_SCROLL_LEAD_MAX_MS)
}

/**
 * Silent video-only ExoPlayer rendering a YouTube Music Video with ZERO stretching,
 * blurred ambient edges, resilient repeated Video <-> Cover toggling, and automatic
 * fallback if the stream genuinely errors.
 */
@OptIn(UnstableApi::class)
@Composable
private fun SampleSyncedMusicVideo(
    stream: InnerTubeXResolver.VideoStream,
    videoPool: SampleVideoPool,
    fallbackArtUrl: String?,
    isPlaying: Boolean,
    audioPositionMs: Long,
    onFirstFrameChanged: (Boolean) -> Unit,
    onVideoFailed: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val videoPlayer = remember(stream.url, videoPool) {
        videoPool.acquire(stream, audioPositionMs.coerceAtLeast(0L))
    }

    var firstFrameRendered by remember(stream.url, videoPlayer) { mutableStateOf(false) }
    var textureView by remember(stream.url, videoPlayer) { mutableStateOf<TextureView?>(null) }
    var videoAspect by remember(stream.url, videoPlayer) {
        val knownSize = videoPlayer.videoSize
        val initialAspect = when {
            knownSize.width > 0 && knownSize.height > 0 ->
                (knownSize.width * knownSize.pixelWidthHeightRatio) / knownSize.height
            stream.width > 0 && stream.height > 0 ->
                stream.width.toFloat() / stream.height.toFloat()
            else -> 16f / 9f
        }
        mutableFloatStateOf(initialAspect)
    }

    LaunchedEffect(firstFrameRendered) {
        onFirstFrameChanged(firstFrameRendered)
    }

    // Release the deck back to the pool only when this composable leaves the tree.
    DisposableEffect(videoPlayer) {
        onDispose {
            videoPool.releaseDeck(videoPlayer)
            onFirstFrameChanged(false)
        }
    }

    // Attach Player.Listener BEFORE binding the TextureView so onRenderedFirstFrame()
    // is never missed when toggling repeatedly between Video and Cover.
    DisposableEffect(videoPlayer, textureView) {
        val tv = textureView
        val listener = object : Player.Listener {
            override fun onRenderedFirstFrame() {
                firstFrameRendered = true
            }
            override fun onVideoSizeChanged(videoSize: VideoSize) {
                val w = videoSize.width * videoSize.pixelWidthHeightRatio
                if (w > 0f && videoSize.height > 0) {
                    videoAspect = w / videoSize.height
                }
            }
            override fun onPlayerError(error: PlaybackException) {
                onVideoFailed()
            }
        }
        videoPlayer.addListener(listener)
        if (tv != null) {
            tv.setTransform(Matrix())
            videoPlayer.setVideoTextureView(tv)
            if (videoPlayer.playbackState == Player.STATE_READY) {
                // Nudge to current audio timestamp so ExoPlayer immediately renders a fresh
                // frame onto the newly attached TextureView even when returning from Cover view.
                if (audioPositionMs > 0L) {
                    videoPlayer.seekTo(audioPositionMs)
                }
                if (isPlaying) {
                    videoPlayer.play()
                }
            }
        }
        onDispose {
            videoPlayer.removeListener(listener)
            if (tv != null) {
                videoPlayer.clearVideoTextureView(tv)
            }
        }
    }

    // Safety net: if a reused STATE_READY deck renders without re-firing onRenderedFirstFrame
    // (e.g. while paused), reveal it once the TextureView surface is available; only mark the
    // stream failed if the player actually fails to reach STATE_READY within 5s.
    LaunchedEffect(stream.url, videoPlayer, textureView, firstFrameRendered) {
        if (firstFrameRendered) return@LaunchedEffect
        delay(350L)
        if (!firstFrameRendered &&
            videoPlayer.playbackState == Player.STATE_READY &&
            textureView?.isAvailable == true
        ) {
            firstFrameRendered = true
            return@LaunchedEffect
        }
        delay(4_650L)
        if (!firstFrameRendered) {
            if (videoPlayer.playbackState == Player.STATE_READY && textureView?.isAvailable == true) {
                firstFrameRendered = true
            } else {
                onVideoFailed()
            }
        }
    }

    LaunchedEffect(videoPlayer, isPlaying) {
        if (isPlaying) videoPlayer.play() else videoPlayer.pause()
    }

    LaunchedEffect(videoPlayer, audioPositionMs) {
        if (audioPositionMs > 0L) {
            val drift = abs(videoPlayer.currentPosition - audioPositionMs)
            if (drift > 850L) {
                videoPlayer.seekTo(audioPositionMs)
            }
        }
    }

    val alpha by animateFloatAsState(
        targetValue = if (firstFrameRendered) 1f else 0f,
        animationSpec = tween(240),
        label = "sampleVideoAlpha",
    )

    BoxWithConstraints(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        if (!fallbackArtUrl.isNullOrBlank()) {
            AsyncImage(
                model = fallbackArtUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .blur(48.dp)
                    .alpha(0.60f),
            )
        }

        // Size the TextureView itself to the exact native video aspect ratio so Android
        // can NEVER stretch the video vertically or horizontally regardless of layout timing.
        val safeAspect = videoAspect.takeIf { it.isFinite() && it > 0.1f } ?: (16f / 9f)
        val screenAspect = if (maxHeight.value > 0f) maxWidth.value / maxHeight.value else (9f / 16f)
        val fitWidth = if (safeAspect >= screenAspect) maxWidth else maxHeight * safeAspect
        val fitHeight = if (safeAspect >= screenAspect) maxWidth / safeAspect else maxHeight

        // Optional subtle uniform zoom (strictly identical scaleX == scaleY, zero distortion).
        val coverZoom = if (safeAspect >= screenAspect) {
            (maxHeight.value / fitHeight.value).coerceIn(1f, MAX_ADAPT_ZOOM)
        } else {
            (maxWidth.value / fitWidth.value).coerceIn(1f, MAX_ADAPT_ZOOM)
        }

        AndroidView(
            factory = { ctx ->
                TextureView(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                    setTransform(Matrix())
                    textureView = this
                }
            },
            update = { view ->
                view.setTransform(Matrix())
                if (textureView !== view) {
                    textureView = view
                }
            },
            modifier = Modifier
                .width(fitWidth)
                .height(fitHeight)
                .graphicsLayer {
                    scaleX = coverZoom
                    scaleY = coverZoom
                }
                .alpha(alpha),
        )
    }
}

private const val MAX_ADAPT_ZOOM = 1.15f
private val PLAYER_LYRIC_EASING = CubicBezierEasing(0.41f, 0f, 0.12f, 0.99f)
private const val PLAYER_LYRIC_SETTLE_MS = 400
private const val PLAYER_SCROLL_LEAD_MIN_MS = 350L
private const val PLAYER_SCROLL_LEAD_MAX_MS = 500L
