package com.music.bitchord.desktop

import com.music.bitchord.ui.theme.LocalDesktopDark

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.background
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.util.lerp
import com.music.bitchord.ui.icons.LucideIcons
import androidx.compose.material3.Icon
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/** Live window-space bounds of the bottom MiniPlayer pill, for the FullScreenPlayer morph. */
internal object DesktopPillBounds {
    var rect: Rect? = null
    var artworkRect: Rect? = null
}

private val FsOpenEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
private val FsCloseEasing = CubicBezierEasing(0.32f, 0.72f, 0f, 1f)

/**
 * Clips the full-screen player from the exact rounded-pill bounds of [DesktopPlayerCapsule]
 * (`inset(top right bottom left round r)` -> `inset(0)`), or rounds top corners smoothly
 * like a modal sheet while the user drags down before releasing into the capsule morph.
 */
private class PillToWindowMorphShape(
    private val pillRect: Rect?,
    private val progress: Float,
    private val dragTopPx: Float,
    private val dragTopRadiusPx: Float,
) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val p = progress.coerceIn(0f, 1f)
        if (p >= 0.999f && dragTopPx <= 0.5f) {
            return Outline.Rectangle(Rect(0f, 0f, size.width, size.height))
        }
        val fallbackW = minOf(668f * density.density, (size.width - 40f * density.density).coerceAtLeast(120f))
        val fallbackH = 56f * density.density
        val fallbackLeft = (size.width - fallbackW) / 2f
        val fallbackTop = (size.height - fallbackH - 20f * density.density).coerceAtLeast(0f)
        val from = pillRect ?: Rect(fallbackLeft, fallbackTop, fallbackLeft + fallbackW, fallbackTop + fallbackH)

        val openTop = dragTopPx.coerceAtLeast(0f)
        val left = lerp(from.left, 0f, p)
        val top = lerp(from.top, openTop, p)
        val right = lerp(from.right, size.width, p)
        val bottom = lerp(from.bottom, size.height, p)
        val topRadius = lerp(from.height / 2f, dragTopRadiusPx, p)
        val bottomRadius = lerp(from.height / 2f, 0f, p)
        return Outline.Rounded(
            RoundRect(
                left = left,
                top = top,
                right = right.coerceAtLeast(left + 1f),
                bottom = bottom.coerceAtLeast(top + 1f),
                topLeftCornerRadius = CornerRadius(topRadius, topRadius),
                topRightCornerRadius = CornerRadius(topRadius, topRadius),
                bottomLeftCornerRadius = CornerRadius(bottomRadius, bottomRadius),
                bottomRightCornerRadius = CornerRadius(bottomRadius, bottomRadius),
            ),
        )
    }
}

/**
 * The phone's player sheet, for a window: the shared player rises over the page
 * the way Android's full-screen bottom sheet brings it up, and goes back down
 * the same ways — a downward drag anywhere the player does not claim for
 * itself, a click on the handle it draws at the top, or Escape (which the
 * window routes through [com.music.bitchord.ui.player.PlayerBack] first, so the
 * lyrics or the queue close before the sheet does).
 *
 * Drawn inside the window rather than as Material's modal sheet: that one is a
 * focusable popup on the desktop, and would take the media keys and the
 * window's shortcuts away for as long as the player was up.
 */
@Composable
internal fun DesktopPlayerSheet(
    visible: Boolean,
    onDismiss: () -> Unit,
    content: @Composable BoxScope.(windowWidth: Dp, windowHeight: Dp) -> Unit,
) {
    // Mounted while it animates out, so the slide down is seen.
    var mounted by remember { mutableStateOf(visible) }
    if (visible) mounted = true
    if (!mounted) return

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val windowWidth = maxWidth
        val windowHeight = maxHeight
        val density = LocalDensity.current.density
        val heightPx = with(LocalDensity.current) { maxHeight.toPx() }
        val morphProgress = remember { Animatable(0f) }
        val shellAlpha = remember { Animatable(1f) }
        val contentAlpha = remember { Animatable(0f) }
        val dragOffsetY = remember { Animatable(0f) }
        var closeStartTopPx by remember(mounted) { mutableStateOf(0f) }
        var closeStartRadiusPx by remember(mounted) { mutableStateOf(0f) }
        val pillSnapshot = remember(mounted) { DesktopPillBounds.rect }
        val artSnapshot = remember(mounted) { DesktopPillBounds.artworkRect }
        val scope = rememberCoroutineScope()

        LaunchedEffect(visible) {
            if (visible) {
                closeStartTopPx = 0f
                closeStartRadiusPx = 0f
                shellAlpha.snapTo(1f)
                dragOffsetY.snapTo(0f)
                coroutineScope {
                    launch {
                        morphProgress.animateTo(1f, tween(420, easing = FsOpenEasing))
                    }
                    launch {
                        contentAlpha.animateTo(1f, tween(280, delayMillis = 90, easing = FastOutSlowInEasing))
                    }
                }
            } else {
                closeStartTopPx = dragOffsetY.value
                closeStartRadiusPx = lerp(0f, 28f * density, (dragOffsetY.value / (180f * density)).coerceIn(0f, 1f))
                coroutineScope {
                    launch {
                        morphProgress.animateTo(0f, tween(360, easing = FsCloseEasing))
                    }
                    launch {
                        contentAlpha.animateTo(0f, tween(150, easing = FastOutSlowInEasing))
                    }
                    launch {
                        shellAlpha.animateTo(0f, tween(140, delayMillis = 220, easing = FastOutSlowInEasing))
                    }
                }
                mounted = false
            }
        }

        val dragState = rememberDraggableState { delta ->
            scope.launch { dragOffsetY.snapTo((dragOffsetY.value + delta).coerceIn(0f, heightPx)) }
        }
        val activeDragPx = if (visible) dragOffsetY.value else closeStartTopPx
        val activeDragRadiusPx = if (visible) {
            lerp(0f, 28f * density, (dragOffsetY.value / (180f * density)).coerceIn(0f, 1f))
        } else {
            closeStartRadiusPx
        }
        val effectiveProgress = morphProgress.value.coerceIn(0f, 1f)
        val cornerScale = lerp(0.84f, 1f, effectiveProgress)
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = shellAlpha.value
                    shape = PillToWindowMorphShape(pillSnapshot, effectiveProgress, activeDragPx, activeDragRadiusPx)
                    clip = true
                }
                .draggable(
                    state = dragState,
                    orientation = Orientation.Vertical,
                    onDragStopped = { velocity ->
                        if (dragOffsetY.value > heightPx * DISMISS_FRACTION || velocity > DISMISS_VELOCITY) {
                            onDismiss()
                        } else {
                            dragOffsetY.animateTo(0f, tween(SHEET_SETTLE_MS, easing = FsOpenEasing))
                        }
                    },
                ),
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        translationY = activeDragPx * effectiveProgress
                    },
            ) {
                // Panels opened from the player sit over its moving artwork and lyrics, which the page's
                // blur does not sample: they need a backing of their own (see desktopPlayerGlass).
                // Dark whatever the theme says: the player is drawn over the artwork, as on the phone.
                androidx.compose.runtime.CompositionLocalProvider(
                    LocalOverPlayer provides true,
                    LocalDesktopHaze provides DesktopPlayerHaze,
                    LocalDesktopDark provides true,
                    com.music.bitchord.ui.player.LocalPlayerMorphState provides com.music.bitchord.ui.player.PlayerMorphState(
                        progress = effectiveProgress,
                        contentAlpha = contentAlpha.value,
                        dragOffsetPx = activeDragPx,
                        pillArtworkRect = artSnapshot,
                    ),
                    // And in its own colours: a colour theme dresses the pages, not the player.
                    com.music.bitchord.ui.theme.LocalDesktopTheme provides null,
                    androidx.compose.material3.LocalContentColor provides Color.White,
                ) {
                    androidx.compose.material3.MaterialTheme(
                        colorScheme = desktopDarkScheme(),
                        typography = androidx.compose.material3.MaterialTheme.typography,
                    ) {
                        content(windowWidth, windowHeight)
                    }
                }
            }
            // The handle the landscape player draws at its top edge, made to do
            // on a click what it promises for a drag.
            Box(
                Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth(HANDLE_HIT_WIDTH_FRACTION)
                    .height(HANDLE_HIT_HEIGHT)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss,
                    ),
            )
            val fullScreen by DesktopWindowMode.fullScreen.collectAsState()
            val showWindowFullScreen = true
            androidx.compose.runtime.CompositionLocalProvider(
                LocalDesktopDark provides true,
                com.music.bitchord.ui.theme.LocalDesktopTheme provides null,
            ) {
                // Top-left collapse chevron (`FullScreenPlayer.tsx` line 850: `top-4 left-5 size-8 ChevronDown(22)`)
                DesktopFullScreenCornerButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(start = 20.dp, top = 16.dp)
                        .graphicsLayer {
                            alpha = contentAlpha.value
                            scaleX = cornerScale
                            scaleY = cornerScale
                        },
                ) { tint ->
                    Icon(
                        LucideIcons.ChevronDown,
                        DesktopStrings["close", "Minimize player"],
                        tint = tint,
                        modifier = Modifier.size(22.dp),
                    )
                }
                // Top-right OS fullscreen toggle (`FullScreenPlayer.tsx` line 873: `top-4 right-5 size-8 Maximize/Minimize(18)`)
                if (showWindowFullScreen) {
                    DesktopFullScreenCornerButton(
                        onClick = { DesktopWindowMode.toggle() },
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(end = 20.dp, top = 16.dp),
                    ) { tint ->
                        Icon(
                            if (fullScreen) LucideIcons.Minimize else LucideIcons.Maximize,
                            if (fullScreen) DesktopStrings["exit_fullscreen", "Exit full screen"] else DesktopStrings["fullscreen", "Enter full screen"],
                            tint = tint,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DesktopFullScreenCornerButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (tint: Color) -> Unit,
) {
    val hoverInteraction = remember { MutableInteractionSource() }
    val hovered by hoverInteraction.collectIsHoveredAsState()
    val pressInteraction = remember { MutableInteractionSource() }
    val pressed by pressInteraction.collectIsPressedAsState()
    val scale by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (pressed) 0.90f else 1f,
        animationSpec = tween(100),
        label = "fsSheetCornerScale",
    )
    Box(
        modifier
            .size(32.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .background(if (hovered) Color.White.copy(alpha = 0.12f) else Color.Transparent)
            .hoverable(hoverInteraction)
            .clickable(
                interactionSource = pressInteraction,
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        content(if (hovered) Color.White else Color.White.copy(alpha = 0.62f))
    }
}

private const val SHEET_OPEN_MS = 360
private const val SHEET_CLOSE_MS = 280
private const val SHEET_SETTLE_MS = 220
private const val DISMISS_FRACTION = 0.25f
private const val DISMISS_VELOCITY = 1_600f
private const val HANDLE_HIT_WIDTH_FRACTION = 0.2f
private val HANDLE_HIT_HEIGHT = 24.dp
