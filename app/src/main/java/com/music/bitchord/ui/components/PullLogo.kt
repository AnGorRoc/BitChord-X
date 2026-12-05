package com.music.bitchord.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.State
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.data.settings.AppSettings
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin

private val LOGO_W = 36.dp
private val LOGO_H = 24.dp

/** How far the mark drops out of the camera as it forms. */
private val LOGO_TRAVEL = 30.dp

/** The pull that forms the whole mark; letting go past it plays the pulses. */
private val PULL_THRESHOLD = 90.dp

/** Drag given to the pull, so the finger travels further than the mark grows. */
private const val PULL_RESISTANCE = 0.5f

/** Beats the mark plays at the least, however quickly the reload is over. */
private const val MIN_BEATS = 2
private const val PULSE_MS = 220
private const val SETTLE_MS = 140
private const val EXIT_MS = 220

/** Each wave starts forming this much of the pull after the one above it. */
private const val WAVE_STAGGER = 0.15f

/**
 * A page's pull at the top, drawn as BitChord's mark instead of the list
 * moving: the pull is taken off the list (so a full-bleed sleeve stays put),
 * the three waves sweep out of the camera as it grows, and letting go past
 * [PULL_THRESHOLD] reloads the page: the mark beats in BitChord red while the
 * reload runs and goes back up once it is done.
 */
@Stable
class PullLogoState internal constructor(
    private val scope: CoroutineScope,
    private val thresholdPx: Float,
    private val refreshing: State<Boolean>,
    private val onRefresh: State<() -> Unit>,
) {
    /** 0 to 1: how far the mark has formed. */
    internal var formed by mutableFloatStateOf(0f)
        private set
    private var pullPx = 0f
    private var playing by mutableStateOf(false)

    /** Beats played so far, counting up; each wave follows a little behind the one above. */
    internal val pulse = Animatable(0f)

    /** Where the beats stop: the waves still behind finish theirs, and none starts another. */
    internal var pulseEnd by mutableFloatStateOf(Float.MAX_VALUE)
        private set
    internal val exit = Animatable(0f)

    private fun setPull(px: Float) {
        pullPx = px.coerceIn(0f, thresholdPx * 1.4f)
        formed = (pullPx / thresholdPx).coerceIn(0f, 1f)
    }

    val connection = object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
            // Scrolling back up first gives back the pull.
            if (playing || available.y >= 0f || pullPx <= 0f) return Offset.Zero
            val used = maxOf(available.y, -pullPx / PULL_RESISTANCE)
            setPull(pullPx + used * PULL_RESISTANCE)
            return Offset(0f, used)
        }

        override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
            // What the list could not take at its top is the pull, all of it, so
            // nothing is left over for the bounce to move the page with.
            if (playing || source != NestedScrollSource.UserInput || available.y <= 0f) return Offset.Zero
            setPull(pullPx + available.y * PULL_RESISTANCE)
            return Offset(0f, available.y)
        }

        override suspend fun onPreFling(available: Velocity): Velocity {
            if (playing || pullPx <= 0f) return Velocity.Zero
            if (pullPx >= thresholdPx) play() else retract()
            return available
        }
    }

    private fun play() {
        playing = true
        onRefresh.value()
        scope.launch {
            try {
                Animatable(formed).animateTo(1f, tween(SETTLE_MS)) { setPull(value * thresholdPx) }
                pulseEnd = Float.MAX_VALUE
                pulse.snapTo(0f)
                var beats = 0
                // Read after each beat: the reload's flag reaches here a frame
                // after it starts, well inside the first one.
                while (beats < MIN_BEATS || refreshing.value) {
                    beats++
                    pulse.animateTo(beats.toFloat(), tween(PULSE_MS, easing = LinearEasing))
                }
                pulseEnd = beats.toFloat()
                pulse.animateTo(beats + (WAVES - 1) * BEAT_STAGGER, tween((PULSE_MS * (WAVES - 1) * BEAT_STAGGER).toInt(), easing = LinearEasing))
                exit.animateTo(1f, tween(EXIT_MS, easing = FastOutSlowInEasing))
            } finally {
                setPull(0f)
                pulse.snapTo(0f)
                exit.snapTo(0f)
                playing = false
            }
        }
    }

    private fun retract() {
        scope.launch {
            Animatable(formed).animateTo(0f, tween(SETTLE_MS)) { setPull(value * thresholdPx) }
        }
    }
}

/** The mark's three waves. */
private const val WAVES = 3

/** How far behind the wave above each wave beats, in beats. */
private const val BEAT_STAGGER = 0.15f

/**
 * [refreshing] is whether the reload [onRefresh] started is still running; the
 * mark keeps beating until it is not.
 */
@Composable
fun rememberPullLogoState(refreshing: Boolean, onRefresh: () -> Unit): PullLogoState {
    val scope = rememberCoroutineScope()
    val threshold = with(LocalDensity.current) { PULL_THRESHOLD.toPx() }
    val currentRefreshing = rememberUpdatedState(refreshing)
    val currentOnRefresh = rememberUpdatedState(onRefresh)
    return remember(scope, threshold) { PullLogoState(scope, threshold, currentRefreshing, currentOnRefresh) }
}

/** The mark itself, centred under the camera at the top of [modifier]'s box. */
@Composable
fun PullLogo(
    state: PullLogoState,
    modifier: Modifier = Modifier,
    /** The mark's colour at rest; white over a sleeve, the page's ink over a plain page. */
    tint: Color = Color.White,
    /** Off over a plain page, where the mark sits on flat colour and needs no lift. */
    shadow: Boolean = true,
) {
    val reduceAnimation by AppSettings.reduceAnimation.collectAsStateWithLifecycle()
    val statusTop = WindowInsets.statusBars.getTop(LocalDensity.current)
    Box(
        modifier.size(LOGO_W, LOGO_H).drawWithCache {
            val waves = logoWavePaths(size, startInset = 0f)
            val shadowColor = Color.Black.copy(alpha = 0.35f)
            onDrawBehind {
                val formed = state.formed
                if (formed <= 0f) return@onDrawBehind
                val exit = state.exit.value
                val travel = LOGO_TRAVEL.toPx()
                // From the camera's centre, down by how far the mark has formed.
                val top = statusTop / 2f - size.height / 2f + travel * formed - travel * 1.4f * exit
                val alpha = (formed * 3f).coerceAtMost(1f) * (1f - exit)
                translate(top = top) {
                    waves.forEachIndexed { i, wave ->
                        val grow = ((formed - i * WAVE_STAGGER) / (1f - 2 * WAVE_STAGGER)).coerceIn(0f, 1f)
                        if (grow <= 0f) return@forEachIndexed
                        // A beat per pulse, each wave a little after the one above it.
                        val beat = (state.pulse.value - i * BEAT_STAGGER).let { p ->
                            if (p <= 0f || p >= state.pulseEnd) 0f else sin((p % 1f) * PI).toFloat()
                        }
                        val half = size.width / 2f * grow
                        // Reduce animation keeps the red and drops the swell.
                        scale(if (reduceAnimation) 1f else 1f + 0.14f * beat, pivot = center) {
                            clipRect(left = center.x - half, right = center.x + half) {
                                if (shadow) translate(top = 1.dp.toPx()) { drawPath(wave, shadowColor, alpha = alpha) }
                                drawPath(wave, lerp(tint, LOGO_RED, beat), alpha = alpha)
                            }
                        }
                    }
                }
            }
        },
    )
}
