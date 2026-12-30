package com.music.bitchord.ui.player

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.SingletonImageLoader
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.toBitmap
import com.music.bitchord.data.model.CARD_ART_PX
import com.music.bitchord.data.model.artworkAt
import com.music.bitchord.ui.graphics.forPixelAccess
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.skia.Paint as SkPaint
import org.jetbrains.skia.Rect as SkRect
import org.jetbrains.skia.RuntimeEffect
import org.jetbrains.skia.RuntimeShaderBuilder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Reduced 3-colour Apple TV-style mood palette matching Electron's `meshPalette.ts`:
 * velvety dark base (`deep`), saturated dominant tone (`prim`), and glowing accent (`acc`).
 */
@Immutable
internal data class ElectronBackdropTrio(
    val deep: FloatArray,
    val prim: FloatArray,
    val acc: FloatArray,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is ElectronBackdropTrio) return false
        return deep.contentEquals(other.deep) &&
            prim.contentEquals(other.prim) &&
            acc.contentEquals(other.acc)
    }

    override fun hashCode(): Int {
        var result = deep.contentHashCode()
        result = 31 * result + prim.contentHashCode()
        result = 31 * result + acc.contentHashCode()
        return result
    }
}

internal val ELECTRON_FALLBACK_TRIO = ElectronBackdropTrio(
    deep = floatArrayOf(0.07f, 0.07f, 0.085f),
    prim = floatArrayOf(0.16f, 0.16f, 0.19f),
    acc = floatArrayOf(0.28f, 0.28f, 0.33f),
)

private const val MAX_TRIO_CACHE = 48
private val trioCache = object : LinkedHashMap<String, ElectronBackdropTrio>(MAX_TRIO_CACHE, 0.75f, true) {
    override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ElectronBackdropTrio>?): Boolean =
        size > MAX_TRIO_CACHE
}

private fun clamp(v: Float, lo: Float, hi: Float): Float = v.coerceIn(lo, hi)

private fun rgbToHsl(r: Float, g: Float, b: Float): Triple<Float, Float, Float> {
    val max = max(r, max(g, b))
    val min = min(r, min(g, b))
    val l = (max + min) * 0.5f
    val d = max - min
    if (d < 1e-4f) return Triple(0f, 0f, l)
    val s = if (l > 0.5f) d / (2f - max - min) else d / (max + min)
    val h = when (max) {
        r -> ((g - b) / d + (if (g < b) 6f else 0f)) / 6f
        g -> ((b - r) / d + 2f) / 6f
        else -> ((r - g) / d + 4f) / 6f
    }
    return Triple(h, s, l)
}

private fun hslToRgb(h: Float, s: Float, l: Float): FloatArray {
    if (s <= 1e-4f) return floatArrayOf(l, l, l)
    val q = if (l < 0.5f) l * (1f + s) else l + s - l * s
    val p = 2f * l - q
    fun hue(t0: Float): Float {
        var x = t0
        if (x < 0f) x += 1f
        if (x > 1f) x -= 1f
        return when {
            x < 1f / 6f -> p + (q - p) * 6f * x
            x < 0.5f -> q
            x < 2f / 3f -> p + (q - p) * (2f / 3f - x) * 6f
            else -> p
        }
    }
    return floatArrayOf(
        clamp(hue(h + 1f / 3f), 0f, 1f),
        clamp(hue(h), 0f, 1f),
        clamp(hue(h - 1f / 3f), 0f, 1f),
    )
}

private fun shapeHsl(h: Float, s: Float, targetLuma: Float): FloatArray {
    var l = targetLuma
    var rgb = hslToRgb(h, s, l)
    val y = 0.2126f * rgb[0] + 0.7152f * rgb[1] + 0.0722f * rgb[2]
    if (y > 1e-4f) {
        l = clamp(l + (targetLuma - y) * 0.75f, 0.05f, 0.72f)
        rgb = hslToRgb(h, s, l)
    }
    return rgb
}

private class HueBin {
    var w = 0f
    var r = 0f
    var g = 0f
    var b = 0f
}

/**
 * Exact Kotlin port of Electron's `trioFromPixels` (`meshPalette.ts` lines 84-160).
 */
internal fun electronTrioFromArgb(pixels: IntArray): ElectronBackdropTrio {
    val binsCount = 12
    val bins = Array(binsCount) { HueBin() }
    var sumR = 0f
    var sumG = 0f
    var sumB = 0f
    var sumL = 0f
    var sumS = 0f
    var count = 0

    for (argb in pixels) {
        val r = ((argb ushr 16) and 0xFF) / 255f
        val g = ((argb ushr 8) and 0xFF) / 255f
        val b = (argb and 0xFF) / 255f
        val (h, s, l) = rgbToHsl(r, g, b)
        sumR += r
        sumG += g
        sumB += b
        sumL += l
        sumS += s
        count++

        val midtone = sin(PI * l).toFloat()
        val w = s * s * midtone
        if (w > 0.008f) {
            val idx = floor(h * binsCount).toInt().mod(binsCount)
            val bin = bins[idx]
            bin.w += w
            bin.r += r * w
            bin.g += g * w
            bin.b += b * w
        }
    }
    if (count == 0) return ELECTRON_FALLBACK_TRIO

    val avgL = sumL / count
    val avgS = sumS / count
    var bestIdx = 0
    for (i in 1 until binsCount) {
        if (bins[i].w > bins[bestIdx].w) bestIdx = i
    }
    val best = bins[bestIdx]

    if (best.w / count < 0.012f || avgS < 0.08f) {
        val (nh, ns, _) = rgbToHsl(sumR / count, sumG / count, sumB / count)
        val s = min(ns, 0.07f)
        val k = if (avgL < 0.18f) 0.78f else 1f
        return ElectronBackdropTrio(
            deep = hslToRgb(nh, s, 0.08f * k),
            prim = hslToRgb(nh, s, 0.17f * k),
            acc = hslToRgb(nh, s, 0.30f * k),
        )
    }

    val (ph, ps, pl) = rgbToHsl(best.r / best.w, best.g / best.w, best.b / best.w)

    var secondIdx = -1
    for (i in 0 until binsCount) {
        val dist = min(abs(i - bestIdx), binsCount - abs(i - bestIdx))
        if (dist < 2) continue
        if (bins[i].w >= best.w * 0.25f && (secondIdx == -1 || bins[i].w > bins[secondIdx].w)) {
            secondIdx = i
        }
    }
    val (ah, asat, al) = if (secondIdx != -1) {
        val sec = bins[secondIdx]
        rgbToHsl(sec.r / sec.w, sec.g / sec.w, sec.b / sec.w)
    } else {
        Triple((ph + 0.06f) % 1f, ps, pl)
    }

    val darkScale = if (avgL < 0.18f) 0.72f + (avgL / 0.18f) * 0.28f else 1f
    return ElectronBackdropTrio(
        deep = shapeHsl(ph, clamp(ps * 0.85f, 0.24f, 0.58f), clamp(0.08f + pl * 0.05f, 0.07f, 0.12f) * darkScale),
        prim = shapeHsl(ph, clamp(ps * 1.12f, 0.42f, 0.76f), clamp(0.18f + pl * 0.1f, 0.17f, 0.27f) * darkScale),
        acc = shapeHsl(ah, clamp(asat * 1.18f, 0.48f, 0.84f), clamp(0.28f + al * 0.12f, 0.28f, 0.4f) * darkScale),
    )
}

@Composable
internal fun rememberElectronBackdropTrio(
    imageUrl: String?,
    artPx: Int = CARD_ART_PX,
): ElectronBackdropTrio {
    val context = LocalPlatformContext.current
    val held = remember { mutableStateOf(ELECTRON_FALLBACK_TRIO) }
    var trio by remember(imageUrl) {
        val cached = imageUrl?.let { synchronized(trioCache) { trioCache[it] } }
        mutableStateOf(cached ?: held.value)
    }
    var resolvedUrl by remember(imageUrl) {
        val hasCached = imageUrl != null && synchronized(trioCache) { trioCache.containsKey(imageUrl) }
        mutableStateOf(if (hasCached) imageUrl else null)
    }
    LaunchedEffect(trio) { held.value = trio }

    LaunchedEffect(imageUrl, artPx) {
        if (imageUrl == null || resolvedUrl == imageUrl) return@LaunchedEffect
        val request = ImageRequest.Builder(context)
            .data(imageUrl.artworkAt(artPx))
            .size(24)
            .forPixelAccess()
            .build()
        val result = SingletonImageLoader.get(context).execute(request) as? SuccessResult ?: return@LaunchedEffect
        val computed = withContext(Dispatchers.Default) {
            val bmp = result.image.toBitmap()
            val w = bmp.width
            val h = bmp.height
            if (w <= 0 || h <= 0) return@withContext ELECTRON_FALLBACK_TRIO
            val pixels = IntArray(w * h)
            for (y in 0 until h) {
                for (x in 0 until w) {
                    pixels[y * w + x] = bmp.getColor(x, y)
                }
            }
            electronTrioFromArgb(pixels)
        }
        synchronized(trioCache) { trioCache[imageUrl] = computed }
        resolvedUrl = imageUrl
        trio = computed
    }
    return trio
}

private const val ELECTRON_MESH_SKSL = """
uniform float2 uRes;
uniform float uTime;
uniform float3 uDeep;
uniform float3 uPrim;
uniform float3 uAcc;
uniform float4 uOrbit;
uniform float2 uRot;

float2 rotVec(float2 cs, float2 v) {
  return float2(cs.x * v.x - cs.y * v.y, cs.y * v.x + cs.x * v.y);
}

half4 main(float2 fragCoord) {
  float2 uv = fragCoord / max(uRes, float2(1.0));
  float aspect = clamp(uRes.x / max(uRes.y, 1.0), 0.7, 2.0);
  float2 p = (uv - 0.5) * float2(aspect, 1.0);

  float t = uTime;

  float2 d1 = p - uOrbit.xy;
  float2 d2 = p - uOrbit.zw;
  float2 d3 = p + uOrbit.xy * 0.65;
  float pool1 = exp(-dot(d1, d1) * 1.35);
  float pool2 = exp(-dot(d2, d2) * 1.65);
  float pool3 = exp(-dot(d3, d3) * 1.15);

  float3 color = uDeep;
  color = mix(color, uPrim, clamp(pool1 * 0.76 + pool3 * 0.32, 0.0, 0.86));
  color = mix(color, uAcc * 0.88, clamp(pool2 * 0.46, 0.0, 0.56));

  float2 rp = rotVec(uRot, p);
  float curve = 0.16 * sin(rp.x * 1.85 + t * 0.055) + 0.06 * cos(rp.x * 1.1 - t * 0.038);
  float dist = rp.y - curve;

  float halo = exp(-dist * dist * 6.5);
  float core = exp(-dist * dist * 20.0);
  float3 lineTint = mix(uPrim, uAcc, 0.72);
  color = mix(color, lineTint, halo * 0.44);
  color += lineTint * (core * 0.28);

  color = clamp(color, 0.0, 1.0);
  color = mix(color, color * color * (3.0 - 2.0 * color), 0.22);
  float luma = dot(color, float3(0.2126, 0.7152, 0.0722));
  if (luma > 0.44) {
    float target = 0.44 + (luma - 0.44) * 0.28;
    color *= target / luma;
  }

  float vig = 1.0 - 0.24 * dot(uv - 0.5, uv - 0.5) * 2.2;
  color *= clamp(vig, 0.70, 1.0);

  return half4(clamp(color, 0.0, 1.0), 1.0);
}
"""

private val electronRuntimeEffect: RuntimeEffect? by lazy {
    runCatching { RuntimeEffect.makeForShader(ELECTRON_MESH_SKSL) }.getOrNull()
}

private fun mixVec3(a: FloatArray, b: FloatArray, k: Float): FloatArray = floatArrayOf(
    a[0] + (b[0] - a[0]) * k,
    a[1] + (b[1] - a[1]) * k,
    a[2] + (b[2] - a[2]) * k,
)

private fun vec3ToColor(v: FloatArray, alpha: Float = 1f): Color = Color(
    red = v[0].coerceIn(0f, 1f),
    green = v[1].coerceIn(0f, 1f),
    blue = v[2].coerceIn(0f, 1f),
    alpha = alpha,
)

/**
 * Exact port of Electron's `MeshBackdrop.tsx` WebGL shader:
 * Apple TV-style ambient colour pools, velvety curved ribbon, luminance ceiling (<= 0.44)
 * so white text and lyrics always remain legible, and subtle vignette.
 */
@Composable
internal fun ElectronMeshBackdrop(
    trio: ElectronBackdropTrio,
    playing: Boolean,
    modifier: Modifier = Modifier,
) {
    val reduceAnimation by PlayerSettings.reduceAnimation.collectAsStateWithLifecycle()
    var trioA by remember { mutableStateOf(trio) }
    var trioB by remember { mutableStateOf(trio) }
    var mixK by remember { mutableFloatStateOf(1f) }

    LaunchedEffect(trio) {
        if (trio == trioB) return@LaunchedEffect
        trioA = if (mixK > 0.001f) {
            ElectronBackdropTrio(
                deep = mixVec3(trioA.deep, trioB.deep, mixK),
                prim = mixVec3(trioA.prim, trioB.prim, mixK),
                acc = mixVec3(trioA.acc, trioB.acc, mixK),
            )
        } else {
            trioA
        }
        trioB = trio
        mixK = 0f
        val fadeMs = 1400f
        val start = withFrameMillis { it }
        while (mixK < 1f) {
            val now = withFrameMillis { it }
            mixK = ((now - start) / fadeMs).coerceIn(0f, 1f)
        }
        trioA = trioB
    }

    var seconds by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(playing, reduceAnimation) {
        if (!playing || reduceAnimation) return@LaunchedEffect
        var lastMs = withFrameMillis { it }
        while (true) {
            val nowMs = withFrameMillis { it }
            val dt = ((nowMs - lastMs).coerceIn(0L, 100L)) / 1000f
            lastMs = nowMs
            seconds += dt
        }
    }

    val effect = electronRuntimeEffect
    if (effect != null) {
        val builder = remember(effect) { RuntimeShaderBuilder(effect) }
        Canvas(modifier.fillMaxSize()) {
            val deep = if (mixK > 0.001f) mixVec3(trioA.deep, trioB.deep, mixK) else trioA.deep
            val prim = if (mixK > 0.001f) mixVec3(trioA.prim, trioB.prim, mixK) else trioA.prim
            val acc = if (mixK > 0.001f) mixVec3(trioA.acc, trioB.acc, mixK) else trioA.acc

            val angle = -0.26f + 0.14f * sin(seconds * 0.022f)
            builder.uniform("uRes", size.width.coerceAtLeast(1f), size.height.coerceAtLeast(1f))
            builder.uniform("uTime", seconds)
            builder.uniform("uDeep", deep[0], deep[1], deep[2])
            builder.uniform("uPrim", prim[0], prim[1], prim[2])
            builder.uniform("uAcc", acc[0], acc[1], acc[2])
            builder.uniform(
                "uOrbit",
                -0.42f + 0.18f * sin(seconds * 0.024f),
                -0.18f + 0.14f * cos(seconds * 0.019f),
                0.44f + 0.16f * cos(seconds * 0.021f),
                0.16f + 0.15f * sin(seconds * 0.017f),
            )
            builder.uniform("uRot", cos(angle), sin(angle))
            val shader = builder.makeShader()
            val paint = SkPaint().apply { this.shader = shader }
            try {
                drawContext.canvas.nativeCanvas.drawRect(
                    SkRect.makeWH(size.width, size.height),
                    paint,
                )
            } finally {
                paint.close()
                shader.close()
            }
        }
    } else {
        val deep = if (mixK > 0.001f) mixVec3(trioA.deep, trioB.deep, mixK) else trioA.deep
        val prim = if (mixK > 0.001f) mixVec3(trioA.prim, trioB.prim, mixK) else trioA.prim
        val acc = if (mixK > 0.001f) mixVec3(trioA.acc, trioB.acc, mixK) else trioA.acc
        Box(
            modifier
                .fillMaxSize()
                .background(vec3ToColor(deep))
                .background(
                    Brush.radialGradient(
                        colors = listOf(vec3ToColor(prim, 0.85f), Color.Transparent),
                    ),
                )
                .background(
                    Brush.radialGradient(
                        colors = listOf(vec3ToColor(acc, 0.58f), Color.Transparent),
                    ),
                ),
        )
    }
}
