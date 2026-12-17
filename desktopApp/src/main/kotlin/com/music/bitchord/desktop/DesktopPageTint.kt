package com.music.bitchord.desktop

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.lerp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Exact port of BitChord-PC's `artworkColor.ts` & `usePageTint.ts` (`data-tint` + `--artist-icon`).
 *
 * Album, Playlist and Artist pages tint the scrolling page background with `background` and adapt
 * text/divider contrast via [dark], while Artist pages also tint sidebar chrome icons via `accent`.
 */
@Immutable
internal data class DesktopArtworkColor(
    val background: Color,
    val dark: Boolean,
    val accent: Color?,
) {
    val primaryText: Color
        get() = if (dark) Color(0xEBFFFFFF) else Color(0xE0000000)

    val secondaryText: Color
        get() = if (dark) lerp(background, Color.White, 0.64f) else lerp(background, Color.Black, 0.60f)

    val tertiaryText: Color
        get() = if (dark) lerp(background, Color.White, 0.40f) else lerp(background, Color.Black, 0.40f)

    val divider: Color
        get() = if (dark) Color(0x1FFFFFFF) else Color(0x1F000000)

    val trackHover: Color
        get() = if (dark) Color(0x14FFFFFF) else Color(0x12000000)

    val quinary: Color
        get() = if (dark) Color(0x12FFFFFF) else Color(0x0F000000)

    val quaternary: Color
        get() = if (dark) Color(0x24FFFFFF) else Color(0x24000000)

    val pillFill: Color
        get() = if (dark) Color.White else Color.Black

    val pillInk: Color
        get() = if (dark) Color.Black else Color.White
}

internal val LocalDesktopPageTint = compositionLocalOf<DesktopArtworkColor?> { null }

private val artworkTintCache = ConcurrentHashMap<String, DesktopArtworkColor>()

@Composable
internal fun rememberDesktopArtworkTint(url: String?): DesktopArtworkColor? {
    val clean = url?.takeIf { it.isNotBlank() }
    val cached = clean?.let { artworkTintCache[it] }
    val state by produceState<DesktopArtworkColor?>(initialValue = cached, key1 = clean) {
        if (clean == null) {
            value = null
            return@produceState
        }
        artworkTintCache[clean]?.let {
            value = it
            return@produceState
        }
        val measured = withContext(Dispatchers.IO) {
            runCatching { measureArtworkColor(DesktopArtworkCache.load(clean)) }.getOrNull()
        }
        if (measured != null) {
            artworkTintCache[clean] = measured
        }
        value = measured
    }
    return state
}

private fun measureArtworkColor(bitmap: ImageBitmap?): DesktopArtworkColor? {
    if (bitmap == null || bitmap.width <= 0 || bitmap.height <= 0) return null
    val w = bitmap.width
    val h = bitmap.height
    val pixels = IntArray(w * h)
    bitmap.readPixels(pixels)

    // Sample an 8x8 grid across the image, matching artworkColor.ts's 8x8 canvas downsample.
    var sumR = 0.0
    var sumG = 0.0
    var sumB = 0.0
    var count = 0
    var bestScore = 0.0
    var bestR = 0
    var bestG = 0
    var bestB = 0
    var hasBest = false

    val gridX = min(8, w)
    val gridY = min(8, h)
    for (gy in 0 until gridY) {
        val py = ((gy + 0.5) * h / gridY).toInt().coerceIn(0, h - 1)
        for (gx in 0 until gridX) {
            val px = ((gx + 0.5) * w / gridX).toInt().coerceIn(0, w - 1)
            val argb = pixels[py * w + px]
            val pr = (argb ushr 16) and 0xFF
            val pg = (argb ushr 8) and 0xFF
            val pb = argb and 0xFF
            sumR += pr
            sumG += pg
            sumB += pb
            count++

            val maxC = max(pr, max(pg, pb))
            val minC = min(pr, min(pg, pb))
            val chroma = (maxC - minC).toDouble()
            val luma = 0.2126 * pr + 0.7152 * pg + 0.0722 * pb
            if (chroma >= 24.0 && luma in 28.0..232.0) {
                val score = chroma * (1.0 - abs(luma - 130.0) / 160.0)
                if (score > bestScore) {
                    bestScore = score
                    bestR = pr
                    bestG = pg
                    bestB = pb
                    hasBest = true
                }
            }
        }
    }
    if (count == 0) return null

    val r = sumR / count
    val g = sumG / count
    val b = sumB / count
    val avgChroma = max(r, max(g, b)) - min(r, min(g, b))
    val accent = when {
        hasBest -> Color(bestR, bestG, bestB)
        avgChroma >= 20.0 -> Color(r.roundToInt().coerceIn(0, 255), g.roundToInt().coerceIn(0, 255), b.roundToInt().coerceIn(0, 255))
        else -> null
    }

    val luminance = (0.2126 * r + 0.7152 * g + 0.0722 * b) / 255.0
    val dark = luminance < 0.6
    val k = if (dark) min(1.0, 0.55 / max(luminance, 0.05)) * 0.6 else 1.0
    fun scale(v: Double): Int = if (dark) min(v * k, 90.0).roundToInt().coerceIn(0, 255) else v.roundToInt().coerceIn(0, 255)

    return DesktopArtworkColor(
        background = Color(scale(r), scale(g), scale(b)),
        dark = dark,
        accent = accent,
    )
}

internal fun srgbRelativeLuminance(color: Color): Float {
    fun lin(c: Float): Double {
        val d = c.toDouble().coerceIn(0.0, 1.0)
        return if (d <= 0.03928) d / 12.92 else ((d + 0.055) / 1.055).pow(2.4)
    }
    return (0.2126 * lin(color.red) + 0.7152 * lin(color.green) + 0.0722 * lin(color.blue)).toFloat()
}

/** Exact port of `fitContrast` from BitChord-PC `ArtistPage.tsx`. */
internal fun fitArtistContrast(
    color: Color,
    onDarkSurface: Boolean,
    minDarkLuminance: Float = 0.22f,
): Color {
    var lum = srgbRelativeLuminance(color)
    var cur = color
    if (onDarkSurface && lum < minDarkLuminance) {
        var t = 0.15f
        while (t <= 1.001f) {
            cur = lerp(color, Color.White, t.coerceIn(0f, 1f))
            lum = srgbRelativeLuminance(cur)
            if (lum >= minDarkLuminance) break
            t += 0.10f
        }
    } else if (!onDarkSurface && lum > 0.38f) {
        var t = 0.15f
        while (t <= 1.001f) {
            cur = lerp(color, Color.Black, t.coerceIn(0f, 1f))
            lum = srgbRelativeLuminance(cur)
            if (lum <= 0.34f) break
            t += 0.10f
        }
    }
    return cur
}

/** Exact port of `pickArtistIconColor` from BitChord-PC `ArtistPage.tsx`. */
internal fun pickArtistIconColor(rawColor: Color?, isDarkTheme: Boolean): Color? {
    if (rawColor == null) return null
    val lum = srgbRelativeLuminance(rawColor)
    if (isDarkTheme && lum < 0.08f) return fitArtistContrast(rawColor, onDarkSurface = true)
    if (!isDarkTheme && lum > 0.65f) return fitArtistContrast(rawColor, onDarkSurface = false)
    return rawColor
}
