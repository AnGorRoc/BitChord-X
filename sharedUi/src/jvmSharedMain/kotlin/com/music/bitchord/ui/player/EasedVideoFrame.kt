package com.music.bitchord.ui.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.ui.graphics.argbPixels
import com.music.bitchord.ui.graphics.imageBitmapOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * The music video [videoId]'s stills ([PlayerHost.musicVideoFrame]), eased into
 * a picture whose colours drift rather than jump, for the mesh backdrop to read
 * as it reads a Canvas clip's frames. Null until the first still of it arrives,
 * and while [videoId] is null.
 *
 * A still lands only every second and a half, and handed straight to the mesh
 * each one was a visible step: a short fade, then nothing until the next. Here
 * every still only moves a target ([VideoFrameEaser]), and the picture walks
 * toward it a little every [VIDEO_EASE_STEP_MS], so the backdrop is always
 * moving slowly and a scene cut takes a few seconds to arrive. No more stills
 * are taken for it; each step is a few thousand multiplies on a 64-pixel picture,
 * and the steps stop once the picture has caught up.
 */
@Composable
internal fun rememberEasedVideoFrame(videoId: String?): ImageBitmap? {
    val still by PlayerPlatform.host.musicVideoFrame.collectAsStateWithLifecycle()
    val easer = remember(videoId) { VideoFrameEaser() }
    var frame by remember(videoId) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(videoId, still) {
        val (id, bitmap) = still ?: return@LaunchedEffect
        if (videoId == null || id != videoId) return@LaunchedEffect
        val width = bitmap.width
        val height = bitmap.height
        withContext(Dispatchers.Default) { easer.take(bitmap.argbPixels(), width, height) }
        while (true) {
            val pixels = withContext(Dispatchers.Default) { easer.step() } ?: break
            frame = imageBitmapOf(pixels, width, height)
            delay(VIDEO_EASE_STEP_MS)
        }
    }
    return frame
}

/**
 * Two stages of smoothing over a video's stills, all at the stills' own size.
 *
 * [take] mixes each still into a target, half and half, so one still of a cut
 * moves the target only halfway and a flash between two shots barely at all.
 * [step] moves the shown picture [STEP_EASE] of the way to that target; the
 * first still is shown as it is, with nothing to ease from.
 */
internal class VideoFrameEaser {
    private var width = 0
    private var height = 0
    private var target: FloatArray? = null
    private var shown: FloatArray? = null

    /** A new still, packed ARGB. Stills that are all but black are left out. */
    @Synchronized
    fun take(pixels: IntArray, width: Int, height: Int) {
        if (pixels.size != width * height || pixels.isEmpty() || pixels.isNearlyBlack()) return
        val incoming = FloatArray(pixels.size * 3)
        pixels.forEachIndexed { i, pixel ->
            incoming[i * 3] = ((pixel shr 16) and 0xFF).toFloat()
            incoming[i * 3 + 1] = ((pixel shr 8) and 0xFF).toFloat()
            incoming[i * 3 + 2] = (pixel and 0xFF).toFloat()
        }
        val current = target
        if (current == null || width != this.width || height != this.height) {
            this.width = width
            this.height = height
            target = incoming
            shown = null
            return
        }
        for (i in current.indices) current[i] += (incoming[i] - current[i]) * TAKE_MIX
    }

    /** The next picture to show, or null when it already matches the target. */
    @Synchronized
    fun step(): IntArray? {
        val goal = target ?: return null
        val current = shown
        if (current == null) {
            shown = goal.copyOf()
            return packed(goal)
        }
        var furthest = 0f
        for (i in current.indices) {
            val gap = goal[i] - current[i]
            if (gap > furthest) furthest = gap else if (-gap > furthest) furthest = -gap
            current[i] += gap * STEP_EASE
        }
        return if (furthest < SETTLED) null else packed(current)
    }

    private fun packed(channels: FloatArray) = IntArray(channels.size / 3) { i ->
        (0xFF shl 24) or
            (channels[i * 3].toInt().coerceIn(0, 255) shl 16) or
            (channels[i * 3 + 1].toInt().coerceIn(0, 255) shl 8) or
            channels[i * 3 + 2].toInt().coerceIn(0, 255)
    }

    private fun IntArray.isNearlyBlack(): Boolean = all { pixel ->
        ((pixel shr 16) and 0xFF) < BLACK_LEVEL &&
            ((pixel shr 8) and 0xFF) < BLACK_LEVEL &&
            (pixel and 0xFF) < BLACK_LEVEL
    }

    private companion object {
        const val TAKE_MIX = 0.5f
        const val STEP_EASE = 0.3f
        const val SETTLED = 1.5f
        const val BLACK_LEVEL = 16
    }
}

/**
 * How often the eased picture moves. Shorter than the mesh's own fade, so each
 * small change is still fading in when the next begins and none of them settles
 * long enough to read as a step.
 */
private const val VIDEO_EASE_STEP_MS = 250L
