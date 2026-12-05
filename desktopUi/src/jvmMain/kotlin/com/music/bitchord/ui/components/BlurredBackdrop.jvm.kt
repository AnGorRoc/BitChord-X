package com.music.bitchord.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import coil3.SingletonImageLoader
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import com.music.bitchord.ui.graphics.toImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageInfo
import java.nio.ByteBuffer
import java.nio.ByteOrder

@Composable
actual fun rememberBlurredBackdrop(url: String?): Any? {
    val context = LocalPlatformContext.current
    var blurred by remember(url) { mutableStateOf(url?.let(backdropCache::get)) }
    LaunchedEffect(url) {
        if (url == null || blurred != null) return@LaunchedEffect
        val request = ImageRequest.Builder(context)
            .data(url)
            .build()
        val result = SingletonImageLoader.get(context).execute(request)
        val source = (result as? SuccessResult)?.image?.toImageBitmap() ?: return@LaunchedEffect
        val transformed = withContext(Dispatchers.Default) { blurLowerStripPng(source) } ?: return@LaunchedEffect
        backdropCache[url] = transformed
        blurred = transformed
    }
    return blurred
}

private const val CACHE_ENTRIES = 128

private val backdropCache = object : LinkedHashMap<String, ByteArray>(0, 0.75f, true) {
    override fun removeEldestEntry(eldest: Map.Entry<String, ByteArray>) = size > CACHE_ENTRIES
}

/** The share of the cover, from the bottom, that the backdrop continues. */
private const val STRIP = 0.4f
private const val WIDTH = 48
private const val RADIUS = 3
private const val PASSES = 3

/**
 * The lower part of a cover, shrunk and blurred: what Apple Music lays under a
 * release card's caption, where the cover seems to run on, out of focus.
 *
 * Mirrors Android's `BackdropBlur` step for step and encodes the tiny 48px
 * result as PNG bytes (`ByteArrayFetcher`), since `coil-core-jvm` has no
 * `Transformation` or raw `Bitmap` fetcher of its own.
 */
internal fun blurLowerStripPng(source: ImageBitmap): ByteArray? {
    val srcWidth = source.width
    val srcHeight = source.height
    if (srcWidth <= 0 || srcHeight <= 0) return null

    val top = (srcHeight * (1f - STRIP)).toInt().coerceIn(0, srcHeight - 1)
    val stripHeight = (srcHeight - top).coerceAtLeast(1)
    val height = (stripHeight * WIDTH / srcWidth.toFloat()).toInt().coerceAtLeast(4)

    val stripPixels = IntArray(srcWidth * stripHeight)
    source.readPixels(
        buffer = stripPixels,
        startX = 0,
        startY = top,
        width = srcWidth,
        height = stripHeight,
    )

    val pixels = IntArray(WIDTH * height)
    for (y in 0 until height) {
        val y0 = (y * stripHeight) / height
        val y1 = ((y + 1) * stripHeight / height).coerceAtLeast(y0 + 1).coerceAtMost(stripHeight)
        for (x in 0 until WIDTH) {
            val x0 = (x * srcWidth) / WIDTH
            val x1 = ((x + 1) * srcWidth / WIDTH).coerceAtLeast(x0 + 1).coerceAtMost(srcWidth)
            var r = 0
            var g = 0
            var b = 0
            var count = 0
            for (sy in y0 until y1) {
                val row = sy * srcWidth
                for (sx in x0 until x1) {
                    val p = stripPixels[row + sx]
                    r += (p ushr 16) and 0xFF
                    g += (p ushr 8) and 0xFF
                    b += p and 0xFF
                    count++
                }
            }
            pixels[y * WIDTH + x] = (0xFF shl 24) or ((r / count) shl 16) or ((g / count) shl 8) or (b / count)
        }
    }

    repeat(PASSES) {
        boxBlur(pixels, WIDTH, height, RADIUS, horizontal = true)
        boxBlur(pixels, WIDTH, height, RADIUS, horizontal = false)
    }

    val out = Bitmap()
    out.allocPixels(ImageInfo(WIDTH, height, ColorType.BGRA_8888, ColorAlphaType.OPAQUE))
    // BGRA_8888 little-endian is ARGB as an int, byte for byte.
    val bytes = ByteBuffer.allocate(pixels.size * 4).order(ByteOrder.LITTLE_ENDIAN)
    bytes.asIntBuffer().put(pixels)
    out.installPixels(bytes.array())
    out.setImmutable()
    val encoded = Image.makeFromBitmap(out).encodeToData(EncodedImageFormat.PNG)
    out.close()
    return encoded?.bytes
}

/** One pass of a running-sum box blur along rows or columns, edges clamped. */
private fun boxBlur(pixels: IntArray, width: Int, height: Int, radius: Int, horizontal: Boolean) {
    val lines = if (horizontal) height else width
    val length = if (horizontal) width else height
    val line = IntArray(length)
    val window = radius * 2 + 1
    for (l in 0 until lines) {
        fun at(i: Int) = if (horizontal) l * width + i else i * width + l
        for (i in 0 until length) line[i] = pixels[at(i)]
        var r = 0
        var g = 0
        var b = 0
        for (k in -radius..radius) {
            val p = line[k.coerceIn(0, length - 1)]
            r += p shr 16 and 0xFF
            g += p shr 8 and 0xFF
            b += p and 0xFF
        }
        for (i in 0 until length) {
            pixels[at(i)] = (0xFF shl 24) or ((r / window) shl 16) or ((g / window) shl 8) or (b / window)
            val out = line[(i - radius).coerceIn(0, length - 1)]
            val inn = line[(i + radius + 1).coerceIn(0, length - 1)]
            r += (inn shr 16 and 0xFF) - (out shr 16 and 0xFF)
            g += (inn shr 8 and 0xFF) - (out shr 8 and 0xFF)
            b += (inn and 0xFF) - (out and 0xFF)
        }
    }
}
