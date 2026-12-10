package com.music.bitchord.ui.components

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetDefaults
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.SheetState
import androidx.compose.material3.contentColorFor
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindowProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.ui.components.backdrop.backdrops.SnapshotBackdrop
import com.music.bitchord.ui.components.backdrop.backdrops.SnapshotBackdropHub
import com.music.bitchord.ui.components.backdrop.backdrops.rememberSnapshotBackdrop
import com.music.bitchord.ui.player.GLASS_POPUP_SLAB_ALPHA
import kotlinx.coroutines.delay

/**
 * The whole window, for the alerts, sheets and pop-ups raised over it to take a
 * still of while Liquid Glass is on — see [rememberModalGlass]. Null where
 * nothing is the source (a window of its own that isn't the app's).
 */
val LocalModalStills = staticCompositionLocalOf<SnapshotBackdropHub?> { null }

/**
 * A modal's own still of the window under it, for its panel to be drawn in the
 * nav bar's glass. Its own, so a second modal opening over it doesn't swap the
 * picture under the first.
 */
@Stable
class ModalGlass internal constructor(
    val backdrop: SnapshotBackdrop,
    /** Liquid Glass on: the nav bar's glass. Off, the panel is frosted over the same still. */
    val liquid: Boolean = true,
) {
    internal var waited by mutableStateOf(false)

    /**
     * Whether the panel may be drawn: once its still is in, or it has waited
     * long enough without one. Until then it draws nothing, so the still is of
     * the window without the panel in it.
     */
    val ready: Boolean get() = backdrop.hasStill || waited
}

/**
 * The glass for a modal drawn while it is up — null with Liquid Glass off, on
 * a system without the effects, or with reduced blur, where it keeps its frost
 * or fill. Takes a still of the window as it opens and lets it go as it leaves.
 *
 * With [frost], Liquid Glass off no longer means no still: the modal gets one to frost
 * over, as the menus and the player's drawers do, and only reduced blur or a system
 * without the effects leave it a plain fill.
 *
 * [ownWindow] for a modal in a window of its own, which the still never has in
 * it: that one is taken again once what it replaced — a menu closing behind a
 * sheet — has played its way out, so the glass doesn't hold on to it.
 */
@Composable
fun rememberModalGlass(ownWindow: Boolean = false, frost: Boolean = false): ModalGlass? {
    val hub = LocalModalStills.current
    val reduceDynamicBlur by AppSettings.reduceDynamicBlur.collectAsStateWithLifecycle()
    val liquid = LocalLiquidGlassEnabled.current
    if (hub == null || (!liquid && !frost) || !isGlassSupported() || reduceDynamicBlur) return null
    val backdrop = rememberSnapshotBackdrop()
    val glass = remember(backdrop, liquid) { ModalGlass(backdrop, liquid) }
    DisposableEffect(hub, backdrop) {
        hub.add(backdrop)
        backdrop.capture()
        onDispose {
            hub.remove(backdrop)
            backdrop.release()
        }
    }
    LaunchedEffect(glass, ownWindow) {
        delay(MODAL_STILL_WAIT_MS)
        glass.waited = true
        if (ownWindow) {
            delay(MODAL_STILL_RETAKE_MS)
            backdrop.capture()
        }
    }
    return glass
}

/**
 * The modal's panel in the nav bar's glass — or, with Liquid Glass off, frosted like
 * a menu — in [shape], under [fill] thinned to a slab that keeps its text readable;
 * plain [fill] until the still is in.
 * Draws nothing at all, content included, until [ModalGlass.ready].
 */
fun Modifier.modalGlassSurface(
    glass: ModalGlass,
    shape: CornerBasedShape,
    fill: Color,
    castsShadow: Boolean = false,
): Modifier = drawWithContent { if (glass.ready) drawContent() }
    .then(if (castsShadow) Modifier.shadow(elevation = 20.dp, shape = shape) else Modifier)
    .then(
        if (glass.backdrop.hasStill && glass.liquid) {
            Modifier.menuBackdropGlass(glass.backdrop, shape, fill.copy(alpha = GLASS_POPUP_SLAB_ALPHA))
        } else if (glass.backdrop.hasStill) {
            val alpha = if (fill.luminance() < 0.5f) DIALOG_FROST_ALPHA else DIALOG_LIGHT_FROST_ALPHA
            Modifier.menuBackdropFrost(glass.backdrop, shape, fill.copy(alpha = alpha))
        } else {
            Modifier.clip(shape).background(fill)
        },
    )
    .clip(shape)

/** Hides what this draws until [glass] is ready — for a modal's own scrim, kept out of its still. */
fun Modifier.hiddenUntilReady(glass: ModalGlass?): Modifier =
    if (glass == null) this else drawWithContent { if (glass.ready) drawContent() }

/**
 * M3's [ModalBottomSheet] in the app's sheet style: Liquid Glass while that is on,
 * frosted while only blur is, and the plain surface under reduced blur. Takes the same
 * arguments.
 *
 * In glass or frost, the sheet's own surface is left clear and the glass is drawn under
 * the content instead, with the handle and the insets inside it: the sheet's
 * surface is offset to where it slides by a modifier inside it, where a glass
 * laid on from outside would stay at the top of the screen.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppModalBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    sheetState: SheetState = rememberModalBottomSheetState(),
    sheetMaxWidth: Dp = BottomSheetDefaults.SheetMaxWidth,
    shape: Shape = BottomSheetDefaults.ExpandedShape,
    containerColor: Color = modalSheetContainer(),
    scrimColor: Color = MODAL_SCRIM_COLOR,
    dragHandle: @Composable (() -> Unit)? = { BottomSheetDefaults.DragHandle() },
    contentWindowInsets: @Composable () -> WindowInsets = { BottomSheetDefaults.windowInsets },
    properties: ModalBottomSheetProperties = ModalBottomSheetDefaults.properties,
    content: @Composable ColumnScope.() -> Unit,
) {
    val glass = rememberModalGlass(ownWindow = true, frost = true)
    val glassShape = shape as? CornerBasedShape
    if (glass == null || glassShape == null) {
        ModalBottomSheet(
            onDismissRequest = onDismissRequest,
            modifier = modifier,
            sheetState = sheetState,
            sheetMaxWidth = sheetMaxWidth,
            shape = shape,
            containerColor = containerColor,
            scrimColor = scrimColor,
            dragHandle = dragHandle,
            contentWindowInsets = contentWindowInsets,
            properties = properties,
            content = content,
        )
        return
    }
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        sheetState = sheetState,
        sheetMaxWidth = sheetMaxWidth,
        shape = shape,
        containerColor = Color.Transparent,
        contentColor = contentColorFor(containerColor),
        scrimColor = scrimColor,
        dragHandle = null,
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
        properties = properties,
    ) {
        // The sheet's window keeps the system's navigation bar colour, which an
        // opaque sheet hid; through the glass it reads as a band of its own.
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect {
            window?.navigationBarColor = android.graphics.Color.TRANSPARENT
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) window?.isNavigationBarContrastEnforced = false
        }
        Column(
            Modifier
                .fillMaxWidth()
                .modalGlassSurface(glass, glassShape, containerColor)
                .windowInsetsPadding(contentWindowInsets()),
        ) {
            if (dragHandle != null) {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { dragHandle() }
            }
            content()
        }
    }
}

/** How long a modal waits for its still before showing without it. */
private const val MODAL_STILL_WAIT_MS = 150L

/** Longer than a menu's exit, after that wait, before a modal in its own window retakes its still. */
private const val MODAL_STILL_RETAKE_MS = 300L
