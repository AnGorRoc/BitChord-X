package com.music.bitchord.ui.player

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.ui.components.liveMenuFrost
import com.music.bitchord.ui.utils.containSheetGestures
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * The ⋯ menu's colours, for the player's popovers: the app's charcoal or frost
 * slab by theme, with its own label greys — the same values the menu panel
 * uses, so the three read as one menu.
 */
@Immutable
internal data class PopoverColors(
    val dark: Boolean,
    val fill: Color,
    val frostAlpha: Float,
    val rim: Color,
    val label: Color,
    val secondaryLabel: Color,
    val separator: Color,
    val pressed: Color,
    val scrim: Color,
    /** For a warning line, readable on either slab. */
    val warning: Color,
)

private val DarkPopover = PopoverColors(
    dark = true,
    fill = Color(0xFF141416),
    frostAlpha = 0.86f,
    rim = Color.White.copy(alpha = 0.12f),
    label = Color.White,
    secondaryLabel = Color.White.copy(alpha = 0.70f),
    separator = Color.White.copy(alpha = 0.10f),
    pressed = Color.White.copy(alpha = 0.10f),
    scrim = Color.Black.copy(alpha = 0.55f),
    warning = Color(0xFFFFB454),
)

private val LightPopover = PopoverColors(
    dark = false,
    fill = Color(0xFFF6F6F7),
    frostAlpha = 0.88f,
    rim = Color.Black.copy(alpha = 0.08f),
    label = Color(0xFF1A1A1A),
    secondaryLabel = Color(0xFF1A1A1A).copy(alpha = 0.55f),
    separator = Color.Black.copy(alpha = 0.08f),
    pressed = Color.Black.copy(alpha = 0.07f),
    scrim = Color.Black.copy(alpha = 0.28f),
    warning = Color(0xFFB06A00),
)

@Composable
private fun popoverColorsForTheme(): PopoverColors =
    if (MaterialTheme.colorScheme.background.luminance() < 0.5f) DarkPopover else LightPopover

internal val LocalPopoverColors = staticCompositionLocalOf { DarkPopover }

private val POPOVER_SHAPE = RoundedCornerShape(26.dp)

/** How much of the slab covers liquid glass: enough to read the rows over artwork. */
private const val GLASS_SLAB_ALPHA = 0.30f

/** The ⋯ menu's own width. */
internal val POPOVER_WIDTH = 256.dp

/** What a popover grows to when a row opens a page of its own inside it. */
internal val POPOVER_PAGE_WIDTH = 352.dp

/**
 * Where the output-and-party pill is, in window coordinates, and which of its
 * halves has its popover up — so the panel can hang over it and the half that
 * opened it can stay lit while it is.
 */
internal object OutputPill {
    val anchor = mutableStateOf<Rect?>(null)
    val outputOpen = mutableStateOf(false)
    val partyOpen = mutableStateOf(false)
}

/** Where the queue glyph is, and whether its controls' pill is up — see [QueueModesPopover]. */
internal object QueuePill {
    val anchor = mutableStateOf<Rect?>(null)
    val open = mutableStateOf(false)
}

/**
 * A player panel hung over the button that opened it, drawn as the ⋯ menu is:
 * the same slab, rim, shadow and scrim, by theme, grown out of the button and
 * put away back into it. Centred over [anchor] (window coordinates) and settled
 * just above it; with no anchor it sits at the bottom centre. [open] is held
 * true while it is up.
 *
 * Children can close it with its animation through [LocalPlayerDrawerDismiss],
 * as they would a [PlayerDrawer].
 */
@Composable
internal fun PlayerPopover(
    hazeState: HazeState,
    anchor: Rect?,
    open: MutableState<Boolean>,
    onDismiss: () -> Unit,
    width: Dp = POPOVER_WIDTH,
    /** The panel's outline; a narrow one can be a capsule. */
    shape: Shape = POPOVER_SHAPE,
    content: @Composable ColumnScope.() -> Unit,
) {
    val reduceDynamicBlur by PlayerSettings.reduceDynamicBlur.collectAsStateWithLifecycle()
    val frost = LocalPlayerFrost.current
    val colors = popoverColorsForTheme()
    val progress = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    var closing by remember { mutableStateOf(false) }
    var overlayOffset by remember { mutableStateOf(Offset.Zero) }
    val insets = WindowInsets.safeDrawing

    DisposableEffect(open) {
        open.value = true
        onDispose { open.value = false }
    }
    LaunchedEffect(Unit) {
        progress.animateTo(1f, spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 600f))
    }
    val requestDismiss: (afterDismiss: (() -> Unit)?) -> Unit = remember(onDismiss) {
        { afterDismiss ->
            if (!closing) {
                closing = true
                open.value = false
                scope.launch {
                    progress.animateTo(0f, tween(durationMillis = 170, easing = FastOutSlowInEasing))
                    onDismiss()
                    afterDismiss?.invoke()
                }
            }
        }
    }
    PlayerBackHandler(enabled = !closing) { requestDismiss(null) }
    val panelWidthDp = width

    Layout(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { overlayOffset = it.positionInWindow() }
            .containSheetGestures(),
        content = {
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = progress.value.coerceIn(0f, 1f) }
                    .background(colors.scrim)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { requestDismiss(null) },
                    ),
            )
            CompositionLocalProvider(
                LocalPlayerDrawerDismiss provides requestDismiss,
                LocalPopoverColors provides colors,
            ) {
                val fill = colors.fill.copy(alpha = colors.frostAlpha)
                Column(
                    Modifier
                        .pointerInput(Unit) {}
                        .shadow(20.dp, shape, ambientColor = Color.Black.copy(alpha = 0.35f), spotColor = Color.Black.copy(alpha = 0.35f))
                        .clip(shape)
                        .then(
                            when {
                                reduceDynamicBlur -> Modifier.background(colors.fill)
                                // With Liquid Glass on: the nav bar's glass, under a
                                // thinner slab so the player shows through it, and the
                                // glass's own rim in place of the hairline.
                                frost != null && frost.glass -> with(frost) {
                                    Modifier.glassPanel(shape, colors.fill.copy(alpha = GLASS_SLAB_ALPHA))
                                }
                                frost != null -> with(frost) { Modifier.frostPanel(shape, fill) }
                                else -> Modifier.liveMenuFrost(hazeState, colors.fill, alpha = colors.frostAlpha)
                            },
                        )
                        .then(if (frost?.glass == true && !reduceDynamicBlur) Modifier else Modifier.border(0.5.dp, colors.rim, shape))
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = 8.dp),
                    content = content,
                )
            }
        },
    ) { measurables, constraints ->
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        val margin = 14.dp.roundToPx()
        val top = insets.getTop(this) + 8.dp.roundToPx()
        val bottom = height - insets.getBottom(this) - 12.dp.roundToPx()
        val scrim = measurables[0].measure(Constraints.fixed(width, height))
        val panelWidth = panelWidthDp.roundToPx().coerceAtMost(width - margin * 2)
        val from = anchor?.translate(-overlayOffset)
        val floor = from?.top?.minus(10.dp.roundToPx())?.roundToInt()?.coerceAtMost(bottom) ?: bottom
        val panel = measurables[1].measure(
            Constraints(minWidth = panelWidth, maxWidth = panelWidth, maxHeight = (floor - top).coerceAtLeast(0)),
        )
        val centreX = from?.center?.x?.roundToInt() ?: (width / 2)
        val panelX = (centreX - panel.width / 2).coerceIn(margin, (width - margin - panel.width).coerceAtLeast(margin))
        val panelY = (floor - panel.height).coerceAtLeast(top)
        layout(width, height) {
            scrim.place(0, 0)
            panel.placeWithLayer(panelX, panelY) {
                val p = progress.value
                alpha = (p * 2.5f).coerceIn(0f, 1f)
                val scale = 0.3f + 0.7f * p
                scaleX = scale
                scaleY = scale
                transformOrigin = if (from != null) {
                    TransformOrigin(
                        ((from.center.x - panelX) / panel.width).coerceIn(0f, 1f),
                        ((from.top - panelY) / panel.height).coerceIn(0f, 1f),
                    )
                } else {
                    TransformOrigin(0.5f, 1f)
                }
            }
        }
    }
}

/** One of the ⋯ menu's rows: glyph, label, an optional line under it, and whatever trails. */
@Composable
internal fun PopoverRow(
    label: String,
    icon: ImageVector?,
    onClick: (() -> Unit)?,
    description: String? = null,
    descriptionColor: Color? = null,
    enabled: Boolean = true,
    bold: Boolean = false,
    trailing: (@Composable () -> Unit)? = null,
) {
    val colors = LocalPopoverColors.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val alpha = if (enabled) 1f else 0.4f
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (pressed) colors.pressed else Color.Transparent)
            .then(
                if (onClick != null) {
                    Modifier.clickable(interactionSource = interaction, indication = null, enabled = enabled, onClick = onClick)
                } else {
                    Modifier
                },
            )
            .heightIn(min = 44.dp)
            .padding(start = 12.dp, end = 14.dp, top = 11.dp, bottom = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(28.dp), contentAlignment = Alignment.Center) {
            if (icon != null) {
                Icon(icon, null, tint = colors.label.copy(alpha = alpha), modifier = Modifier.size(21.dp))
            }
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                text = label,
                color = colors.label.copy(alpha = alpha),
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontSize = 17.sp,
                    lineHeight = 21.sp,
                    letterSpacing = (-0.3).sp,
                    fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (description != null) {
                Text(
                    text = description,
                    color = (descriptionColor ?: colors.secondaryLabel).let { it.copy(alpha = it.alpha * alpha) },
                    fontSize = 14.sp,
                    lineHeight = 17.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        trailing?.invoke()
    }
}

/** The ⋯ menu's hairline between groups. */
@Composable
internal fun PopoverSeparator() {
    val colors = LocalPopoverColors.current
    Box(
        Modifier.fillMaxWidth().height(17.dp).padding(horizontal = 18.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(colors.separator))
    }
}

/** A small grey heading over a group, or a line of explanation in its place. */
@Composable
internal fun PopoverHeading(text: String, hint: Boolean = false) {
    val colors = LocalPopoverColors.current
    Text(
        text = text,
        color = colors.secondaryLabel,
        style = MaterialTheme.typography.bodyMedium.copy(
            fontSize = if (hint) 14.sp else 13.sp,
            fontWeight = if (hint) FontWeight.Normal else FontWeight.SemiBold,
            lineHeight = 18.sp,
        ),
        modifier = Modifier.padding(start = 22.dp, end = 18.dp, top = 6.dp, bottom = 4.dp),
    )
}
