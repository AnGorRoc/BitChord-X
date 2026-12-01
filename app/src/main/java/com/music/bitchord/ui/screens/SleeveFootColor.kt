package com.music.bitchord.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.ColorUtils
import coil3.SingletonImageLoader
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import com.music.bitchord.ui.theme.ArtworkPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The bottom share of the sleeve the page colour is read from. */
private const val FOOT_BAND = 0.12f

/** Below this luminance a page is dark: white text, the dark scheme. */
internal const val PAGE_DARK_LUMINANCE = 0.36f

/** A light page stops short of white, or the white glass buttons on it vanish. */
private const val LIGHT_PAGE_MAX_LIGHTNESS = 0.93f

/** Decoded this small: a colour count needs no detail. */
private const val FOOT_READ_PX = 96

/**
 * The colour a full-bleed sleeve's foot is mostly made of, or null until read.
 * The page continues in it, so the dissolve runs into the sleeve's own colour.
 */
@Composable
internal fun rememberSleeveFootColor(url: String?, visibleWidth: Float): Color? {
    val context = LocalPlatformContext.current
    var color by remember(url) { mutableStateOf(url?.let(footCache::get)) }
    LaunchedEffect(url, visibleWidth) {
        if (url == null || color != null) return@LaunchedEffect
        val request = ImageRequest.Builder(context)
            .data(url)
            .size(FOOT_READ_PX)
            .allowHardware(false)
            .build()
        val bitmap = (SingletonImageLoader.get(context).execute(request) as? SuccessResult)?.image?.toBitmap()
            ?: return@LaunchedEffect
        val found = withContext(Dispatchers.Default) {
            val pixels = IntArray(bitmap.width * bitmap.height)
            bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
            footColor(pixels, bitmap.width, bitmap.height, visibleWidth)
        } ?: return@LaunchedEffect
        footCache[url] = found
        color = found
    }
    return color
}

private val footCache = object : LinkedHashMap<String, Color>(0, 0.75f, true) {
    override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Color>) = size > 64
}

/**
 * The most common colour along the bottom [FOOT_BAND] of [pixels] (ARGB rows
 * of [width]), within the centred [visibleWidth] share the crop leaves on
 * screen. Rows nearer the edge count for more, since that is where the fade
 * hands over. Colours are pooled into coarse buckets and the winning bucket's
 * members averaged, so a black jacket on a white wall comes out black or
 * white, never the grey a plain mean would make of them.
 */
internal fun footColor(pixels: IntArray, width: Int, height: Int, visibleWidth: Float = 1f): Color? {
    if (width <= 0 || height <= 0 || pixels.size < width * height) return null
    val firstRow = (height * (1f - FOOT_BAND)).toInt().coerceIn(0, height - 1)
    val margin = ((width * (1f - visibleWidth.coerceIn(0.1f, 1f))) / 2f).toInt()
    val weights = HashMap<Int, FloatArray>()
    for (y in firstRow until height) {
        // 1 at the top of the band, 3 on the last row.
        val weight = 1f + 2f * (y - firstRow + 1) / (height - firstRow)
        for (x in margin until width - margin) {
            val pixel = pixels[y * width + x]
            if ((pixel ushr 24) < 128) continue
            val r = (pixel shr 16) and 0xFF
            val g = (pixel shr 8) and 0xFF
            val b = pixel and 0xFF
            val key = ((r shr 5) shl 6) or ((g shr 5) shl 3) or (b shr 5)
            val sums = weights.getOrPut(key) { FloatArray(4) }
            sums[0] += weight
            sums[1] += r * weight
            sums[2] += g * weight
            sums[3] += b * weight
        }
    }
    val best = weights.values.maxByOrNull { it[0] } ?: return null
    return Color(
        red = (best[1] / best[0]).toInt(),
        green = (best[2] / best[0]).toInt(),
        blue = (best[3] / best[0]).toInt(),
    )
}

/**
 * This palette re-cut for a page that is [page] rather than its own tint:
 * text black on a light page and white on a dark one, whatever the app's
 * theme, as Apple's release pages do, with the secondary line and accent
 * keeping the sleeve's hues at a lightness that reads on it.
 */
internal fun ArtworkPalette.onPage(foot: Color): ArtworkPalette {
    fun Color.at(lightness: Float, maxSaturation: Float = 1f): Color {
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(toArgb(), hsl)
        return Color(ColorUtils.HSLToColor(floatArrayOf(hsl[0], hsl[1].coerceAtMost(maxSaturation), lightness)))
    }
    val footHsl = FloatArray(3).also { ColorUtils.colorToHSL(foot.toArgb(), it) }
    val page = if (footHsl[2] > LIGHT_PAGE_MAX_LIGHTNESS) foot.at(LIGHT_PAGE_MAX_LIGHTNESS) else foot
    val light = page.luminance() >= PAGE_DARK_LUMINANCE
    val pageHsl = FloatArray(3).also { ColorUtils.colorToHSL(page.toArgb(), it) }
    return copy(
        background = page,
        wash = page,
        elevated = page.at((pageHsl[2] + if (light) -0.07f else 0.09f).coerceIn(0f, 1f)),
        accent = accent.at(if (light) 0.36f else 0.70f),
        onBackground = if (light) Color.Black else Color.White,
        onBackgroundVariant = page.at(if (light) 0.30f else 0.78f, maxSaturation = 0.5f),
        divider = (if (light) Color.Black else Color.White).copy(alpha = 0.12f),
    )
}
