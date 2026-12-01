package com.music.bitchord.data.canvas

import android.graphics.Bitmap
import coil3.size.Size
import coil3.transform.Transformation

/**
 * Paints a logo's black, white and grey ink in [color], keeping each pixel's
 * alpha, and leaves coloured ink alone: "BAD" keeps its red while the black
 * "MICHAEL JACKSON" above it turns to the page's text colour instead of
 * vanishing on a dark page.
 *
 * A logo boxed on an opaque background is returned untouched, since recolouring
 * it would paint the whole box.
 */
class InkRecolorTransformation(private val color: Int) : Transformation() {

    override val cacheKey = "ink-recolor-v1-$color"

    override suspend fun transform(input: Bitmap, size: Size): Bitmap {
        val width = input.width
        val height = input.height
        if (width <= 0 || height <= 0) return input
        val pixels = IntArray(width * height)
        input.getPixels(pixels, 0, width, 0, 0, width, height)
        if (!recolorInPlace(pixels, color)) return input
        return Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also {
            it.setPixels(pixels, 0, width, 0, 0, width, height)
        }
    }

    companion object {
        /** Below this share of see-through pixels the image is a box, not a wordmark. */
        private const val MIN_TRANSPARENT_FRACTION = 0.2f

        /** Max minus min channel (0..255) still read as grey ink. */
        private const val MAX_GREY_SPREAD = 40

        /** Recolours [pixels] (ARGB) in place; false, untouched, for a boxed image. */
        internal fun recolorInPlace(pixels: IntArray, color: Int): Boolean {
            if (pixels.isEmpty()) return false
            val clear = pixels.count { (it ushr 24) < 16 }
            if (clear.toFloat() / pixels.size < MIN_TRANSPARENT_FRACTION) return false
            val rgb = color and 0x00FFFFFF
            for (i in pixels.indices) {
                val pixel = pixels[i]
                val alpha = pixel ushr 24
                if (alpha == 0) continue
                val r = (pixel ushr 16) and 0xFF
                val g = (pixel ushr 8) and 0xFF
                val b = pixel and 0xFF
                if (maxOf(r, g, b) - minOf(r, g, b) <= MAX_GREY_SPREAD) pixels[i] = (alpha shl 24) or rgb
            }
            return true
        }
    }
}
