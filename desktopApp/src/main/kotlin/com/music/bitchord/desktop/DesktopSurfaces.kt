package com.music.bitchord.desktop

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.clickable
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.foundation.border
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import java.awt.AWTEvent
import java.awt.Toolkit
import java.awt.event.AWTEventListener
import java.awt.event.MouseEvent
import javax.swing.SwingUtilities

// The look every modal card in the app shares.

/** The card fill. */
internal val DesktopCardFill: Color
    @Composable get() = com.music.bitchord.ui.theme.LocalDesktopTheme.current?.raised?.copy(alpha = 0.98f)
        ?: com.music.bitchord.ui.theme.themed(Color(0xFA1A1A1D), Color(0xFAFFFFFF))

/** A block inside a card — a settings group — lifted just off the fill. */
internal val DesktopCardInsetFill: Color
    @Composable get() = com.music.bitchord.ui.theme.themed(Color(0x14FFFFFF), Color(0x0A000000))

/** The hairline that bounds a card, and separates one row from the next. */
internal val DesktopCardEdge: Color
    @Composable get() = com.music.bitchord.ui.theme.themed(Color(0x1FFFFFFF), Color(0x1F000000))

/** What a row reads at while the pointer is on it. */
internal val DesktopRowHover: Color
    @Composable get() = com.music.bitchord.ui.theme.themed(Color(0x1AFFFFFF), Color(0x0F000000))

/**
 * The dim behind every modal, floating or bottom, as on the phone: the page stays sharp under a flat
 * dim and only the card itself is frosted. A blurred page behind a frosted card reads as two layers
 * of blur, and no two modals agree on how much.
 */
internal val DesktopScrim = Color.Black.copy(alpha = 0.5f)

/** Card, hairline and all. */
@Composable
internal fun Modifier.desktopCard(shape: Shape): Modifier =
    clip(shape).background(DesktopCardFill).desktopPopupBorder(shape)

/** Electron `tokens.css` `--vibrantDivider` (`#ebebf530` dark / `#3c3c434a` light). */
internal val DesktopVibrantDivider: Color
    @Composable get() = com.music.bitchord.ui.theme.themed(Color(0x30EBEBF5), Color(0x4A3C3C43))

/** Electron `Menu.tsx` border: crisp `0.5dp` `--vibrantDivider` perimeter without thick top bleed. */
internal fun Modifier.desktopPopupBorder(shape: Shape): Modifier = composed {
    val dark = com.music.bitchord.ui.theme.LocalDesktopDark.current
    val sideColor = if (dark) Color(0x30EBEBF5) else Color(0x4A3C3C43)
    this.border(0.5.dp, sideColor, shape)
}

/** A block of rows inside a card. */
@Composable
internal fun Modifier.desktopCardInset(shape: Shape): Modifier =
    clip(shape).background(DesktopCardInsetFill).border(0.5.dp, DesktopCardEdge, shape)

/** The rule between two rows of a card. A page of Settings has none: its rows are spaced, not ruled. */
@Composable
internal fun DesktopCardRule(modifier: Modifier = Modifier) {
    if (LocalDesktopPanelIsPage.current) return
    HorizontalDivider(modifier, thickness = 0.5.dp, color = DesktopCardEdge)
}

/**
 * Whether the panels drawn here are pages of Settings rather than cards over the page. Provided by
 * the Settings host, so the same screen is a card from the player and a page from Settings.
 */
internal val LocalDesktopPanelIsPage = staticCompositionLocalOf { false }

/** The margin either side of a page of Settings (`--body-gutter: 40px` in `settingsStyles.ts`). */
internal val DesktopSettingsPageGutter = 40.dp

/**
 * How wide Settings and its pages run (`max-w-[calc(640px+2*var(--body-gutter))]` = `720dp` in `settingsStyles.ts`).
 */
internal val DesktopSettingsPageWidth = 720.dp

/** A page of Settings: a column down the middle of the page area, as tall as the area. */
@Composable
internal fun DesktopSettingsPageFrame(
    maxWidth: Dp = DesktopSettingsPageWidth,
    content: @Composable ColumnScope.() -> Unit,
) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier
                .widthIn(max = maxWidth)
                .fillMaxWidth()
                .fillMaxHeight()
                .padding(horizontal = DesktopSettingsPageGutter),
            content = content,
        )
    }
}

/**
 * The part of a panel that scrolls. On a card it stops at [cardMax] so the card stays a card; on a
 * page it takes whatever the page has left below the heading and above the actions, which stay
 * where they are rather than scrolling away with the rows. [fill] gives a page the whole of it even
 * while its rows are few.
 */
@Composable
internal fun ColumnScope.desktopPanelBody(
    cardMax: Dp,
    cardMin: Dp = 0.dp,
    fill: Boolean = false,
): Modifier = if (LocalDesktopPanelIsPage.current) {
    Modifier.weight(1f, fill = fill)
} else {
    Modifier.heightIn(min = cardMin, max = cardMax)
}

/**
 * A panel's own side inset: [card] on a card, none on a page, where the page's gutter is the inset
 * and the rows line up under the title.
 */
@Composable
internal fun panelInset(card: Dp): Dp = if (LocalDesktopPanelIsPage.current) 0.dp else card

/**
 * A row's tap. On a page the row does not light up under the pointer — only its switch, slider or
 * chip does; on a card it keeps the usual wash.
 */
@Composable
internal fun Modifier.desktopRowClickable(enabled: Boolean = true, onClick: () -> Unit): Modifier {
    val interaction = remember { MutableInteractionSource() }
    return if (LocalDesktopPanelIsPage.current) {
        clickable(interactionSource = interaction, indication = null, enabled = enabled, onClick = onClick)
    } else {
        clickable(enabled = enabled, onClick = onClick)
    }
}

/**
 * The dialog shell: the same card the song menu is drawn on — or, inside Settings, a page of it.
 *
 * [popup] keeps it a card even there, for a prompt a page opens over itself.
 *
 * [solid] is for a panel that carries a lot of reading — forms, long secondary text: the card is the
 * near-opaque card fill rather than the mini player's glass, so the page's own text and artwork do
 * not show behind the panel's, and grey secondary text stays readable.
 */
/**
 * Dismisses an in-window overlay on outside press without consuming the pointer event,
 * so the click passes straight through to the underlying UI.
 */
@Composable
internal fun Modifier.dismissOnOutsidePress(
    cardBoundsInWindow: () -> Rect?,
    onDismiss: () -> Unit,
): Modifier {
    var overlayCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val latestOnDismiss by rememberUpdatedState(onDismiss)
    return this
        .onGloballyPositioned { overlayCoords = it }
        .pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    if (event.type == PointerEventType.Press) {
                        val pos = event.changes.firstOrNull()?.position
                        val winPos = if (pos != null) overlayCoords?.localToWindow(pos) ?: pos else null
                        val bounds = cardBoundsInWindow()
                        if (winPos != null && bounds != null && !bounds.contains(winPos)) {
                            latestOnDismiss()
                        }
                    }
                }
            }
        }
}

private object PopupPressTracker {
    @Volatile
    var lastInsidePressMs: Long = 0L
}

/** Marks pointer presses inside a non-focusable `Popup` so [PopupOutsideClickDismiss] never swallows them. */
internal fun Modifier.trackPopupInsidePress(): Modifier = this.pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            if (event.type == PointerEventType.Press) {
                PopupPressTracker.lastInsidePressMs = System.currentTimeMillis()
            }
        }
    }
}

/**
 * Dismisses a non-focusable native `Popup` when the user presses the mouse on the main window
 * outside the popup, without swallowing the click.
 */
@Composable
internal fun PopupOutsideClickDismiss(onDismiss: () -> Unit) {
    val mainWindow = LocalDesktopWindowScope.current?.window
    val latestOnDismiss by rememberUpdatedState(onDismiss)
    DisposableEffect(mainWindow) {
        val listener = AWTEventListener { event ->
            val me = event as? MouseEvent ?: return@AWTEventListener
            if (me.id != MouseEvent.MOUSE_PRESSED) return@AWTEventListener
            val targetWindow = SwingUtilities.getWindowAncestor(me.component) ?: me.component as? java.awt.Window
            if (mainWindow == null || targetWindow === mainWindow) {
                SwingUtilities.invokeLater {
                    if (System.currentTimeMillis() - PopupPressTracker.lastInsidePressMs > 120L) {
                        latestOnDismiss()
                    }
                }
            }
        }
        Toolkit.getDefaultToolkit().addAWTEventListener(listener, AWTEvent.MOUSE_EVENT_MASK)
        onDispose {
            Toolkit.getDefaultToolkit().removeAWTEventListener(listener)
        }
    }
}

@Composable
internal fun DesktopDialogPanel(
    onDismiss: () -> Unit,
    maxWidth: Int,
    popup: Boolean = false,
    solid: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (!popup && LocalDesktopPanelIsPage.current) {
        DesktopSettingsPageFrame(
            maxWidth = maxOf(maxWidth.dp, DesktopSettingsPageWidth),
            content = content,
        )
        return
    }
    var entered by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(Unit) { entered = true }
    val dialogScale by animateFloatAsState(
        targetValue = if (entered) 1f else 0.97f,
        animationSpec = tween(200, easing = FastOutSlowInEasing),
        label = "dialogSpringScale",
    )
    val dialogAlpha by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = tween(150, easing = FastOutSlowInEasing),
        label = "dialogAlpha",
    )
    var cardBounds by remember { mutableStateOf<Rect?>(null) }
    Box(
        Modifier
            .fillMaxSize()
            .dismissOnOutsidePress(
                cardBoundsInWindow = { cardBounds },
                onDismiss = onDismiss,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = dialogAlpha }
                .background(DesktopScrim),
        )
        val shape = RoundedCornerShape(16.dp)
        Box(
            Modifier
                .padding(24.dp)
                .widthIn(max = maxWidth.dp)
                .fillMaxWidth()
                .onGloballyPositioned { cardBounds = it.boundsInWindow() }
                .graphicsLayer {
                    scaleX = dialogScale
                    scaleY = dialogScale
                    alpha = dialogAlpha
                }
                .shadow(24.dp, shape)
                .then(
                    if (solid) Modifier.desktopCard(shape)
                    else Modifier.clip(shape).desktopPlayerGlass(shape, showBorder = false).desktopPopupBorder(shape),
                ),
        ) {
            Column(
                Modifier.padding(bottom = 4.dp),
                verticalArrangement = Arrangement.Top,
            ) {
                // A prompt opened from a page is a card, and so is anything it opens in turn.
                CompositionLocalProvider(LocalDesktopPanelIsPage provides false) {
                    content()
                }
            }
        }
    }
}
