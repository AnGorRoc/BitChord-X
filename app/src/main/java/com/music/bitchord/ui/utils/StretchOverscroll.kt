package com.music.bitchord.ui.utils

import android.os.Build
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.OverscrollEffect
import androidx.compose.foundation.OverscrollFactory
import androidx.compose.foundation.rememberPlatformOverscrollFactory
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Velocity
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sign

/**
 * Overscroll for every scroll container in the app: pulled past an end, the
 * content stretches a little from that edge and settles back when let go.
 *
 * It never travels past the end and back. The rubber band that was here before
 * moved the whole list past its edge and sprang it home, and a fling that hit an
 * end threw the list over and back with it; the stretch keeps the content where
 * it is and only gives.
 *
 * Android 12 and up draw this themselves — the system's stretch, the same one
 * every other app scrolls with. Older versions only have the glow, so there the
 * stretch is drawn here: a scale from the pulled edge that eases off the further
 * it goes, and returns without overshooting.
 */
@Composable
fun rememberStretchOverscrollFactory(): OverscrollFactory =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        rememberPlatformOverscrollFactory()
    } else {
        remember { StretchOverscrollFactory }
    }

/** The most the content grows along the pulled axis, as a fraction of its size. */
private const val maxStretch = 0.08f

/** How much pull, in container sizes, takes the stretch halfway to [maxStretch]. */
private const val halfStretchPull = 0.5f

private const val fallbackContainerPx = 2_000f
private const val maxAbsorbVelocity = 10_000f
private const val settleStiffness = 300f

/** Pull distance to stretch: steady at first, then ever harder to pull further. */
private fun stretchFor(rawPull: Float, containerPx: Float): Float {
    val size = containerPx.takeIf { it > 0f } ?: fallbackContainerPx
    val pulled = abs(rawPull) / (size * halfStretchPull)
    return maxStretch * pulled / (1f + pulled)
}

private object StretchOverscrollFactory : OverscrollFactory {
    override fun createOverscrollEffect(): OverscrollEffect = StretchOverscrollEffect()

    override fun equals(other: Any?): Boolean = other === this

    override fun hashCode(): Int = System.identityHashCode(this)
}

private class StretchOverscrollEffect : OverscrollEffect {
    private val rawPullX = mutableFloatStateOf(0f)
    private val rawPullY = mutableFloatStateOf(0f)
    private var containerWidthPx = 0f
    private var containerHeightPx = 0f

    // The release runs outside the scrollable's scroll mutex, so a new drag
    // doesn't cancel it on its own. Tracked here so a touch can catch the content.
    private var settleJobs: List<Job> = emptyList()

    override val isInProgress: Boolean
        get() = rawPullX.floatValue != 0f || rawPullY.floatValue != 0f

    override fun applyToScroll(
        delta: Offset,
        source: NestedScrollSource,
        performScroll: (Offset) -> Offset,
    ): Offset {
        // A finger landing while the stretch eases off picks it up where it is.
        if (source == NestedScrollSource.UserInput) stopSettling()

        // Pushing back against a stretch relaxes it before the list scrolls again.
        val paidX = payDown(rawPullX, delta.x)
        val paidY = payDown(rawPullY, delta.y)
        val remaining = Offset(delta.x - paidX, delta.y - paidY)
        val consumed = performScroll(remaining)
        val leftover = remaining - consumed

        // Only a finger stretches. A fling's leftover goes back so Compose stops its
        // decay at the end and hands the speed to applyToFling.
        var stretchedX = 0f
        var stretchedY = 0f
        if (source == NestedScrollSource.UserInput) {
            if (leftover.x != 0f) {
                rawPullX.floatValue += leftover.x
                stretchedX = leftover.x
            }
            if (leftover.y != 0f) {
                rawPullY.floatValue += leftover.y
                stretchedY = leftover.y
            }
        }
        return Offset(consumed.x + paidX + stretchedX, consumed.y + paidY + stretchedY)
    }

    override suspend fun applyToFling(
        velocity: Velocity,
        performFling: suspend (Velocity) -> Velocity,
    ) {
        val consumed = performFling(velocity)
        val leftover = velocity - consumed
        stopSettling()
        if (!isInProgress && leftover == Velocity.Zero) return

        coroutineScope {
            val jobs = listOf(
                launch { settle(rawPullX, leftover.x) },
                launch { settle(rawPullY, leftover.y) },
            )
            settleJobs = jobs
            jobs.forEach { it.join() }
            if (settleJobs === jobs) settleJobs = emptyList()
        }
    }

    private fun stopSettling() {
        if (settleJobs.isEmpty()) return
        settleJobs.forEach { it.cancel() }
        settleJobs = emptyList()
    }

    private fun payDown(pull: MutableFloatState, delta: Float): Float {
        val current = pull.floatValue
        if (current == 0f || delta == 0f || sign(current) == sign(delta)) return 0f
        val target = current + delta
        val next = if (sign(target) != sign(current)) 0f else target
        pull.floatValue = next
        return next - current
    }

    /**
     * Lets the stretch go. A fling that reached the end arrives with its leftover
     * speed, which stretches the edge briefly before it eases back — critically
     * damped, so it never swings past rest into the other edge.
     */
    private suspend fun settle(pull: MutableFloatState, leftoverVelocity: Float) {
        if (pull.floatValue == 0f && leftoverVelocity == 0f) return
        val velocity = leftoverVelocity.coerceIn(-maxAbsorbVelocity, maxAbsorbVelocity)
        val job = currentCoroutineContext()[Job]
        // The edge it is stretching from; a release thrown hard the other way
        // must not carry it over to stretch the opposite edge.
        val side = if (pull.floatValue != 0f) sign(pull.floatValue) else sign(velocity)
        animate(
            initialValue = pull.floatValue,
            targetValue = 0f,
            initialVelocity = velocity,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = settleStiffness,
            ),
        ) { value, _ ->
            // A frame already in flight when a drag cancels us must not stomp the drag.
            if (job?.isActive != false) {
                pull.floatValue = if (value * side < 0f) 0f else value
            }
        }
    }

    override val node: DelegatableNode = StretchOverscrollNode(
        pullX = { rawPullX.floatValue },
        pullY = { rawPullY.floatValue },
        stretchX = { stretchFor(rawPullX.floatValue, containerWidthPx) },
        stretchY = { stretchFor(rawPullY.floatValue, containerHeightPx) },
        onMeasured = { width, height ->
            containerWidthPx = width
            containerHeightPx = height
        },
    )
}

private class StretchOverscrollNode(
    private val pullX: () -> Float,
    private val pullY: () -> Float,
    private val stretchX: () -> Float,
    private val stretchY: () -> Float,
    private val onMeasured: (Float, Float) -> Unit,
) : Modifier.Node(), LayoutModifierNode {
    override fun MeasureScope.measure(
        measurable: Measurable,
        constraints: Constraints,
    ): MeasureResult {
        val placeable = measurable.measure(constraints)
        onMeasured(
            (if (constraints.hasBoundedWidth) constraints.maxWidth else placeable.width).toFloat(),
            (if (constraints.hasBoundedHeight) constraints.maxHeight else placeable.height).toFloat(),
        )
        return layout(placeable.width, placeable.height) {
            placeable.placeWithLayer(0, 0) {
                val x = pullX()
                val y = pullY()
                scaleX = 1f + stretchX()
                scaleY = 1f + stretchY()
                // Grown from the edge being pulled, which stays put: pulling down
                // at the top (a positive pull) stretches from the top, and so on.
                transformOrigin = TransformOrigin(
                    pivotFractionX = if (x > 0f) 0f else if (x < 0f) 1f else 0.5f,
                    pivotFractionY = if (y > 0f) 0f else if (y < 0f) 1f else 0.5f,
                )
            }
        }
    }
}
