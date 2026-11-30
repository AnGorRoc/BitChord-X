package com.music.bitchord.ui.components

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

/**
 * Lets what follows — a `clickable`, a ripple's bounds — reach past the box it
 * is laid out in, by [start] and [end] across and [vertical] above and below,
 * while the box still lays out at its own size. Nothing around it moves; only
 * the area that answers a tap grows into the dead space beside it.
 *
 * For a touch target, not a glyph: it goes on a layer of its own that fills the
 * glyph's slot (`matchParentSize()` first, so the constraints are fixed), with
 * the glyph drawn beside it rather than inside it.
 *
 * Touches are only taken where the bleed is not clipped by an ancestor, and a
 * later sibling still wins where the two overlap — so a negative [vertical]
 * is the way to give back height that a tighter layout hands to a neighbour.
 * [vertical] is read while laying out, so an animated amount re-places the
 * target each frame without recomposing anything.
 */
fun Modifier.touchBleed(
    start: Dp = 0.dp,
    end: Dp = 0.dp,
    vertical: () -> Dp = { 0.dp },
): Modifier = layout { measurable, constraints ->
    val width = constraints.maxWidth
    val height = constraints.maxHeight
    val startPx = start.roundToPx()
    val endPx = end.roundToPx()
    val left = if (layoutDirection == LayoutDirection.Ltr) startPx else endPx
    val right = if (layoutDirection == LayoutDirection.Ltr) endPx else startPx
    val bleedY = vertical().roundToPx().coerceAtLeast(-height / 2)
    val placeable = measurable.measure(
        Constraints.fixed(
            width = (width + left + right).coerceAtLeast(0),
            height = (height + bleedY * 2).coerceAtLeast(0),
        ),
    )
    // place, not placeRelative: left and right are already the physical sides.
    layout(width, height) { placeable.place(-left, -bleedY) }
}

/** The smallest square a finger lands on reliably, Material's and Android's own. */
val MIN_TOUCH_TARGET = 48.dp

/**
 * A small control laid out at [width] by [height] whose tap reaches out to
 * [MIN_TOUCH_TARGET] around it: [interaction] (its `clickable`) is applied to
 * the grown box, and everything after this modifier — clip, background, the
 * press indication, the content — is back at the control's own size, so it
 * looks and lays out exactly as before. Pass the same interaction source to an
 * `indication` after the clip to keep a ripple at the control's size.
 *
 * Where a later sibling sits close by, it wins the overlap and takes taps
 * inside this control's own circle; [maxStart] and [maxEnd] cap the reach on
 * that side, to half the gap, so neither steals from the other.
 */
inline fun Modifier.touchTarget(
    width: Dp,
    height: Dp = width,
    maxStart: Dp = Dp.Infinity,
    maxEnd: Dp = Dp.Infinity,
    interaction: Modifier.() -> Modifier,
): Modifier {
    val reachX = ((MIN_TOUCH_TARGET - width) / 2).coerceAtLeast(0.dp)
    val reachY = ((MIN_TOUCH_TARGET - height) / 2).coerceAtLeast(0.dp)
    val start = reachX.coerceAtMost(maxStart).coerceAtLeast(0.dp)
    val end = reachX.coerceAtMost(maxEnd).coerceAtLeast(0.dp)
    return size(width, height)
        .touchBleed(start = start, end = end, vertical = { reachY })
        .interaction()
        .padding(start = start, end = end, top = reachY, bottom = reachY)
}
