package com.music.bitchord.desktop

import com.music.bitchord.ui.theme.Ink
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.MutableStateFlow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.WindowScope
import java.awt.MouseInfo

// The window's own frame, drawn by the application rather than by the system.

/** Whether there is a title bar at all. */
internal object DesktopTitleBarSetting {

    internal const val KEY = "window_title_bar"

    private val _enabled = MutableStateFlow(DesktopPersistence().boolean(KEY, false))

    /** What Settings shows and writes. */
    val enabled: StateFlow<Boolean> = _enabled

    fun set(value: Boolean) {
        DesktopPersistence().saveBoolean(KEY, value)
        _enabled.value = value
    }
}

/** What the caption buttons act on. */
internal class DesktopWindowActions(
    val minimize: () -> Unit,
    val toggleMaximize: () -> Unit,
    val close: () -> Unit,
)

internal val LocalDesktopWindowActions = staticCompositionLocalOf<DesktopWindowActions?> { null }

/** The window, for the drag area. */
internal val LocalDesktopWindowScope = staticCompositionLocalOf<WindowScope?> { null }

/** A region that moves the window, and maximizes it on a double click. */
@Composable
internal fun DesktopTitleBarDragArea(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit = {},
) {
    val scope = LocalDesktopWindowScope.current
    val actions = LocalDesktopWindowActions.current
    if (!DesktopPlatform.drawsOwnWindowFrame || scope == null) {
        Box(modifier) { content() }
        return
    }
    Box(modifier) {
        Box(Modifier.matchParentSize().captionPress(scope, actions))
        content()
    }
}

/** The caption buttons on macOS (traffic lights). */
@Composable
internal fun DesktopWindowButtons(modifier: Modifier = Modifier) {
    if (!DesktopPlatform.drawsOwnWindowFrame) return
    if (DesktopPlatform.isMac) {
        DesktopMacWindowButtons(modifier)
    }
}

@Composable
internal fun DesktopMacWindowButtons(modifier: Modifier = Modifier) {
    val actions = LocalDesktopWindowActions.current ?: return
    val maximized by DesktopWindowMode.maximized.collectAsState()
    val windowInfo = androidx.compose.ui.platform.LocalWindowInfo.current
    val isFocused = windowInfo.isWindowFocused
    val inactiveFill = if (!isFocused && DesktopPlatform.isMac) Ink.copy(alpha = 0.22f) else null

    Row(
        modifier = modifier.height(CAPTION_HEIGHT).padding(start = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(0.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MacCaptionButton("Close", MAC_CLOSE, onClick = actions.close, inactiveFill = inactiveFill) { glyph ->
            val reach = GLYPH_HALF.toPx()
            val line = HAIRLINE.toPx()
            drawLine(
                color = glyph,
                start = Offset(center.x - reach, center.y - reach),
                end = Offset(center.x + reach, center.y + reach),
                strokeWidth = line,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = glyph,
                start = Offset(center.x + reach, center.y - reach),
                end = Offset(center.x - reach, center.y + reach),
                strokeWidth = line,
                cap = StrokeCap.Round,
            )
        }
        MacCaptionButton("Minimize", MAC_MINIMIZE, onClick = actions.minimize, inactiveFill = inactiveFill) { glyph ->
            drawLine(
                color = glyph,
                start = Offset(center.x - GLYPH_HALF.toPx(), center.y),
                end = Offset(center.x + GLYPH_HALF.toPx(), center.y),
                strokeWidth = HAIRLINE.toPx(),
                cap = StrokeCap.Round,
            )
        }
        MacCaptionButton(
            if (maximized) "Restore" else "Maximize",
            MAC_MAXIMIZE,
            onClick = actions.toggleMaximize,
            inactiveFill = inactiveFill,
        ) { glyph ->
            val reach = GLYPH_HALF.toPx()
            val line = HAIRLINE.toPx()
            drawLine(glyph, Offset(center.x - reach, center.y + reach), Offset(center.x + reach, center.y - reach), line, StrokeCap.Round)
            drawLine(glyph, Offset(center.x + reach, center.y - reach), Offset(center.x + 1.dp.toPx(), center.y - reach), line, StrokeCap.Round)
            drawLine(glyph, Offset(center.x + reach, center.y - reach), Offset(center.x + reach, center.y - 1.dp.toPx()), line, StrokeCap.Round)
            drawLine(glyph, Offset(center.x - reach, center.y + reach), Offset(center.x - 1.dp.toPx(), center.y + reach), line, StrokeCap.Round)
            drawLine(glyph, Offset(center.x - reach, center.y + reach), Offset(center.x - reach, center.y + 1.dp.toPx()), line, StrokeCap.Round)
        }
    }
}

/** Standard Windows caption buttons: Minimize, Maximize/Restore, Close. */
@Composable
internal fun DesktopWindowsCaptionButtons(
    modifier: Modifier = Modifier,
    alpha: Float = 1f,
) {
    if (alpha <= 0.001f) return
    val actions = LocalDesktopWindowActions.current ?: return
    val maximized by DesktopWindowMode.maximized.collectAsState()
    val fullScreen by DesktopWindowMode.fullScreen.collectAsState()

    Row(
        modifier = modifier
            .height(WINDOW_CAPTION_HEIGHT)
            .graphicsLayer { this.alpha = alpha },
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        WindowsCaptionButton(
            label = DesktopStrings["d_chrome_minimize", "Minimize"],
            onClick = actions.minimize,
            isClose = false,
        ) { glyphColor ->
            val stroke = 1.5.dp.toPx()
            val half = 5.5.dp.toPx()
            drawLine(
                color = glyphColor,
                start = Offset(center.x - half, center.y),
                end = Offset(center.x + half, center.y),
                strokeWidth = stroke,
                cap = StrokeCap.Round,
            )
        }
        WindowsCaptionButton(
            label = if (maximized || fullScreen) "Restore" else "Maximize",
            onClick = actions.toggleMaximize,
            isClose = false,
        ) { glyphColor ->
            val stroke = 1.5.dp.toPx()
            val isRestored = maximized || fullScreen
            if (!isRestored) {
                val half = 5.dp.toPx()
                drawRoundRect(
                    color = glyphColor,
                    topLeft = Offset(center.x - half, center.y - half),
                    size = Size(10.dp.toPx(), 10.dp.toPx()),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(1.5.dp.toPx(), 1.5.dp.toPx()),
                    style = Stroke(width = stroke),
                )
            } else {
                val half = 4.dp.toPx()
                val offset = 2.dp.toPx()
                drawLine(glyphColor, Offset(center.x - half + offset, center.y - half - offset), Offset(center.x + half + offset, center.y - half - offset), stroke, StrokeCap.Round)
                drawLine(glyphColor, Offset(center.x + half + offset, center.y - half - offset), Offset(center.x + half + offset, center.y + half - offset), stroke, StrokeCap.Round)
                drawRoundRect(
                    color = glyphColor,
                    topLeft = Offset(center.x - half - 1.dp.toPx(), center.y - half + 1.dp.toPx()),
                    size = Size(8.dp.toPx(), 8.dp.toPx()),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(1.2.dp.toPx(), 1.2.dp.toPx()),
                    style = Stroke(width = stroke),
                )
            }
        }
        WindowsCaptionButton(
            label = DesktopStrings["d_chrome_close", "Close"],
            onClick = actions.close,
            isClose = true,
        ) { glyphColor ->
            val reach = 5.dp.toPx()
            val stroke = 1.5.dp.toPx()
            drawLine(
                color = glyphColor,
                start = Offset(center.x - reach, center.y - reach),
                end = Offset(center.x + reach, center.y + reach),
                strokeWidth = stroke,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = glyphColor,
                start = Offset(center.x + reach, center.y - reach),
                end = Offset(center.x - reach, center.y + reach),
                strokeWidth = stroke,
                cap = StrokeCap.Round,
            )
        }
    }
}

@Composable
private fun WindowsCaptionButton(
    label: String,
    onClick: () -> Unit,
    isClose: Boolean,
    glyph: androidx.compose.ui.graphics.drawscope.DrawScope.(Color) -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val tint = LocalDesktopPageTint.current
    val primaryInk = tint?.primaryText ?: Ink
    val secondaryInk = tint?.secondaryText ?: DesktopSecondary
    val hoverQuinary = tint?.quinary ?: Ink.copy(alpha = 0.06f)
    val bgColor = when {
        isClose && hovered -> Color(0xFFFF453A)
        hovered -> hoverQuinary
        else -> Color.Transparent
    }
    val glyphColor = when {
        isClose && hovered -> Color.White
        hovered -> primaryInk
        else -> secondaryInk
    }

    Box(
        modifier = Modifier
            .size(width = 44.dp, height = WINDOW_CAPTION_HEIGHT)
            .background(bgColor)
            .hoverable(interaction)
            .pointerHoverIcon(PointerIcon.Default)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            )
            .semantics { contentDescription = label }
            .drawBehind { glyph(glyphColor) },
    )
}

internal val WINDOW_CAPTION_HEIGHT = 44.dp

@Composable
private fun MacCaptionButton(
    label: String,
    fill: Color,
    onClick: () -> Unit,
    inactiveFill: Color? = null,
    glyph: androidx.compose.ui.graphics.drawscope.DrawScope.(Color) -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val buttonColor = if (inactiveFill != null && !hovered) inactiveFill else fill
    Box(
        Modifier
            .size(CAPTION_TOUCH_SIZE)
            .hoverable(interaction)
            .pointerHoverIcon(PointerIcon.Default)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            )
            .semantics { contentDescription = label }
            .drawBehind {
                drawCircle(buttonColor, radius = MAC_DOT_RADIUS.toPx())
                if (hovered) glyph(MAC_GLYPH)
            },
    ) {}
}

private val CAPTION_TOUCH_SIZE = 22.dp
private val CAPTION_HEIGHT = 24.dp
private val MAC_DOT_RADIUS = 6.dp
private val GLYPH_HALF = 2.5.dp
private val HAIRLINE = 0.75.dp

private val MAC_CLOSE = Color(0xFFFF5F57)
private val MAC_MINIMIZE = Color(0xFFFFBD2E)
private val MAC_MAXIMIZE = Color(0xFF28C840)
private val MAC_GLYPH = Color(0xB3000000)

private fun Modifier.captionPress(scope: WindowScope, actions: DesktopWindowActions?): Modifier =
    pointerInput(scope, actions) {
        var lastPressAt = 0L
        var lastPressPosition = Offset.Zero
        awaitEachGesture {
            val down = awaitFirstDown()
            val double = down.uptimeMillis - lastPressAt <= viewConfiguration.doubleTapTimeoutMillis &&
                (down.position - lastPressPosition).getDistance() <= viewConfiguration.touchSlop
            if (double) {
                lastPressAt = 0L
                down.consume()
                actions?.toggleMaximize()
                return@awaitEachGesture
            }
            lastPressAt = down.uptimeMillis
            lastPressPosition = down.position
            // The system's move loop is only entered once the pointer has actually moved: entered
            // on the press itself it swallowed the release, and often the second click of a
            // double click with it, so a double click on the strip only sometimes maximized.
            var moved = false
            while (!moved) {
                val event = awaitPointerEvent()
                val change = event.changes.firstOrNull { it.id == down.id } ?: return@awaitEachGesture
                if (!change.pressed) return@awaitEachGesture
                moved = (change.position - down.position).getDistance() > viewConfiguration.touchSlop
            }
            if (DesktopPlatform.drawsOwnWindowFrame && DesktopWindowsFrame.startDrag()) return@awaitEachGesture
            if (DesktopPlatform.isMac && DesktopMacFrame.startDrag()) return@awaitEachGesture
            val window = scope.window
            val windowAtStart = window.location
            val pointerAtStart = MouseInfo.getPointerInfo()?.location ?: return@awaitEachGesture
            drag(down.id) {
                val pointer = MouseInfo.getPointerInfo()?.location ?: return@drag
                window.setLocation(
                    windowAtStart.x + pointer.x - pointerAtStart.x,
                    windowAtStart.y + pointer.y - pointerAtStart.y,
                )
            }
        }
    }

/**
 * Edge and corner resize grips for undecorated desktop windows when native `WM_NCHITTEST`
 * is shadowed by Compose's heavyweight canvas child window.
 */
@Composable
internal fun androidx.compose.foundation.layout.BoxScope.DesktopWindowResizeBorders() {
    val scope = LocalDesktopWindowScope.current ?: return
    val maximized by DesktopWindowMode.maximized.collectAsState()
    val fullScreen by DesktopWindowMode.fullScreen.collectAsState()
    if (!DesktopPlatform.drawsOwnWindowFrame || maximized || fullScreen) return

    val edge = 6.dp
    val corner = 12.dp

    @Composable
    fun Grip(modifier: Modifier, cursorId: Int, dxSign: Int, dySign: Int, dwSign: Int, dhSign: Int) {
        Box(
            modifier
                .pointerHoverIcon(PointerIcon(java.awt.Cursor.getPredefinedCursor(cursorId)))
                .pointerInput(scope, dxSign, dySign, dwSign, dhSign) {
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        down.consume()
                        val win = scope.window
                        val startBounds = win.bounds
                        val startPt = MouseInfo.getPointerInfo()?.location ?: return@awaitEachGesture
                        val scaleX = win.graphicsConfiguration?.defaultTransform?.scaleX ?: 1.0
                        val scaleY = win.graphicsConfiguration?.defaultTransform?.scaleY ?: 1.0
                        val minW = win.minimumSize.width.coerceAtLeast((900 * scaleX).toInt())
                        val minH = win.minimumSize.height.coerceAtLeast((600 * scaleY).toInt())
                        drag(down.id) {
                            val curPt = MouseInfo.getPointerInfo()?.location ?: return@drag
                            val dx = curPt.x - startPt.x
                            val dy = curPt.y - startPt.y
                            var newX = startBounds.x
                            var newY = startBounds.y
                            var newW = startBounds.width
                            var newH = startBounds.height
                            if (dwSign < 0) {
                                val candW = (startBounds.width - dx).coerceAtLeast(minW)
                                newX = startBounds.x + (startBounds.width - candW)
                                newW = candW
                            } else if (dwSign > 0) {
                                newW = (startBounds.width + dx).coerceAtLeast(minW)
                            }
                            if (dhSign < 0) {
                                val candH = (startBounds.height - dy).coerceAtLeast(minH)
                                newY = startBounds.y + (startBounds.height - candH)
                                newH = candH
                            } else if (dhSign > 0) {
                                newH = (startBounds.height + dy).coerceAtLeast(minH)
                            }
                            win.setBounds(newX, newY, newW, newH)
                        }
                    }
                },
        )
    }

    // 4 edges
    Grip(Modifier.align(Alignment.CenterStart).size(width = edge, height = 10_000.dp).padding(vertical = corner), java.awt.Cursor.W_RESIZE_CURSOR, 1, 0, -1, 0)
    Grip(Modifier.align(Alignment.CenterEnd).size(width = edge, height = 10_000.dp).padding(vertical = corner), java.awt.Cursor.E_RESIZE_CURSOR, 0, 0, 1, 0)
    Grip(Modifier.align(Alignment.TopCenter).size(width = 10_000.dp, height = edge).padding(horizontal = corner), java.awt.Cursor.N_RESIZE_CURSOR, 0, 1, 0, -1)
    Grip(Modifier.align(Alignment.BottomCenter).size(width = 10_000.dp, height = edge).padding(horizontal = corner), java.awt.Cursor.S_RESIZE_CURSOR, 0, 0, 0, 1)
    // 4 corners
    Grip(Modifier.align(Alignment.TopStart).size(corner), java.awt.Cursor.NW_RESIZE_CURSOR, 1, 1, -1, -1)
    Grip(Modifier.align(Alignment.TopEnd).size(corner), java.awt.Cursor.NE_RESIZE_CURSOR, 0, 1, 1, -1)
    Grip(Modifier.align(Alignment.BottomStart).size(corner), java.awt.Cursor.SW_RESIZE_CURSOR, 1, 0, -1, 1)
    Grip(Modifier.align(Alignment.BottomEnd).size(corner), java.awt.Cursor.SE_RESIZE_CURSOR, 0, 0, 1, 1)
}
