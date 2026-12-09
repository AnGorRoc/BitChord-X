package com.music.bitchord.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.coroutines.launch

/**
 * A click that answers the finger: the thing shrinks while it is held and springs back, with a
 * little overshoot, when it is let go — so a tap reads as a press even before the page changes.
 */
fun Modifier.bounceClickable(
    pressedScale: Float = 0.93f,
    onClick: () -> Unit,
): Modifier = composed {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = if (pressed) Spring.DampingRatioNoBouncy else Spring.DampingRatioMediumBouncy,
            stiffness = if (pressed) Spring.StiffnessMedium else Spring.StiffnessMediumLow,
        ),
        label = "bounceClickScale",
    )
    this
        .graphicsLayer { scaleX = scale; scaleY = scale }
        .clickable(interactionSource = source, indication = null, onClick = onClick)
}

/**
 * The two scales of a tile that answers a tap with a pop: the tile itself dips and springs back,
 * and what is drawn inside it follows a beat later and overshoots, so a quick tap — too short for
 * a hold to show anything — still plays out in full.
 */
class ClickPop internal constructor(private val scope: kotlinx.coroutines.CoroutineScope) {
    internal val tile = androidx.compose.animation.core.Animatable(1f)
    val icon = androidx.compose.animation.core.Animatable(1f)

    internal fun play() {
        scope.launch {
            tile.animateTo(0.92f, androidx.compose.animation.core.tween(90))
            tile.animateTo(
                1f,
                spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow),
            )
        }
        scope.launch {
            kotlinx.coroutines.delay(70)
            icon.animateTo(1.16f, androidx.compose.animation.core.tween(110))
            icon.animateTo(
                1f,
                spring(dampingRatio = Spring.DampingRatioHighBouncy, stiffness = Spring.StiffnessLow),
            )
        }
    }
}

@androidx.compose.runtime.Composable
fun rememberClickPop(): ClickPop {
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    return remember(scope) { ClickPop(scope) }
}

/** Scales what is drawn inside a [popClickable] tile with its pop. */
fun Modifier.popIcon(pop: ClickPop): Modifier =
    graphicsLayer { scaleX = pop.icon.value; scaleY = pop.icon.value }

/**
 * [bounceClickable] plus [pop]: pressed, the tile sinks; tapped, it dips, springs back and its icon
 * pops after it. The action waits out the dip, so the page does not change before it is seen.
 */
fun Modifier.popClickable(
    pop: ClickPop,
    pressedScale: Float = 0.92f,
    onClick: () -> Unit,
): Modifier = composed {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val press by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "popPress",
    )
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    this
        .graphicsLayer { scaleX = press * pop.tile.value; scaleY = press * pop.tile.value }
        .clickable(interactionSource = source, indication = null) {
            pop.play()
            scope.launch {
                kotlinx.coroutines.delay(POP_ACTION_DELAY_MS)
                onClick()
            }
        }
}

private const val POP_ACTION_DELAY_MS = 150L
