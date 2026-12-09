package com.music.bitchord.playback.haptics

import android.content.Context
import android.net.Uri
import com.music.bitchord.playback.smart.AudioDecoder
import com.music.bitchord.playback.smart.StreamAudioSource
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Analizador de "Vibrar con la música".
 *
 * Decodifica la canción entera a mono (con [AudioDecoder], el mismo que usa Automix,
 * que ya entiende PCM de 16 bits, 24 bits y float) y la parte en bloques de 20 ms.
 * Por cada bloque guarda, normalizado a la canción (0–255):
 *  - Modo "Todo": cuánto grave (< ~200 Hz) y cuánto agudo (> ~2500 Hz) tiene.
 *  - Modos "Percusión" y "Melodía": un espectro (FFT) cada 20 ms, separado en lo que
 *    GOLPEA (percusión) y lo que SUENA SOSTENIDO (voces, sintes, pianos, guitarras)
 *    con la técnica clásica de separación armónica/percusiva por medianas. De ahí:
 *    golpes de bombo, caja y hats, el 808 (grave sostenido), y la melodía con sus notas.
 *
 * El patrón de vibración se arma recién después con [pattern], así cambiar el modo,
 * los instrumentos o la sensibilidad no obliga a volver a analizar.
 */
object MusicHapticsAnalyzer {

    /** Largo de cada bloque, en ms. */
    const val BLOCK_MS = 20

    private const val BASS_HZ = 200.0
    private const val TREBLE_HZ = 2500.0

    /** Un toque como mucho cada 60 ms (modo Todo). */
    private const val MIN_TAP_GAP_BLOCKS = 60 / BLOCK_MS

    /** Amplitud de un toque seco; el 255 queda solo para esto. */
    private const val TAP_AMPLITUDE = 255

    enum class Mode { ALL, PERCUSSION, MELODY }

    /** Lo que el usuario eligió en Ajustes. */
    class Options(
        val mode: Mode,
        val sensitivity: Float,
        val kick: Boolean = true,
        val sub808: Boolean = true,
        val snare: Boolean = true,
        val hats: Boolean = false,
    )

    /**
     * Resultado del análisis: un byte (0–255) por bloque y por rasgo.
     * [startMs] es el tiempo de la canción donde empieza el primer bloque.
     */
    class Bands(
        val startMs: Long,
        val bass: ByteArray,
        val treble: ByteArray,
        val kick: ByteArray, // golpes de bombo (fuerza del ataque)
        val snare: ByteArray, // golpes de caja
        val hats: ByteArray, // golpes de hats
        val sub: ByteArray, // grave sostenido (808, bajo)
        val melody: ByteArray, // nivel de la melodía (medios y agudos sostenidos)
        val notes: ByteArray, // arranque de notas de la melodía
    ) {
        val blocks: Int get() = bass.size
        val coveredMs: Long get() = startMs + blocks.toLong() * BLOCK_MS

        fun all(): List<ByteArray> = listOf(bass, treble, kick, snare, hats, sub, melody, notes)
    }

    /**
     * Analiza [uri]. Lee archivos locales o, si es streaming, solo lo que ya está en
     * la caché de audio (nunca baja nada). Devuelve null si no se pudo leer nada.
     * [abort] se consulta seguido: si devuelve true, se corta y devuelve null.
     * Llamar desde un hilo de fondo.
     */
    fun analyze(context: Context, uri: Uri, abort: () -> Boolean): Bands? {
        val source = StreamAudioSource.open(context, uri) ?: return null
        try {
            var collector: Collector? = null
            val decoded = AudioDecoder.streamRegion(source, 0.0, WHOLE_TRACK_SECONDS, abort) { samples, _, sampleRate ->
                val current = collector ?: Collector(sampleRate).also { collector = it }
                current.add(samples)
            } ?: return null
            return collector?.finish(startMs = (decoded.second.coerceAtLeast(0.0) * 1000).toLong())
        } finally {
            StreamAudioSource.safeClose(source)
        }
    }

    /**
     * Junta los rasgos de cada bloque a medida que llegan las muestras (mono, [-1, 1]).
     * Separado del decodificador para poder probarlo con audio armado a mano.
     */
    internal class Collector(rate: Int) {
        private val blockSize = (rate * BLOCK_MS / 1000.0).roundToInt().coerceAtLeast(1)
        private val a = 1.0 - exp(-2.0 * PI * BASS_HZ / rate) // coeficiente del paso bajo
        private val b = 1.0 - exp(-2.0 * PI * TREBLE_HZ / rate) // coeficiente del paso alto

        // Estado de los filtros, que sigue de un pedazo al siguiente.
        private var low1 = 0.0
        private var low2 = 0.0
        private var smooth1 = 0.0
        private var smooth2 = 0.0

        // Acumuladores del bloque en curso.
        private var inBlock = 0
        private var sumLow = 0.0
        private var sumHigh = 0.0
        private val bassRms = FloatList()
        private val trebleRms = FloatList()
        private val spectral = Spectral(rate)

        fun add(samples: FloatArray) {
            for (sample in samples) {
                val x = sample.toDouble()
                // Graves: paso bajo de 2 polos (dos de 1 polo en cascada).
                low1 += a * (x - low1)
                low2 += a * (low1 - low2)
                // Agudos: paso alto de 2 polos (la señal menos su versión suavizada, dos veces).
                smooth1 += b * (x - smooth1)
                val high1 = x - smooth1
                smooth2 += b * (high1 - smooth2)
                val high2 = high1 - smooth2

                sumLow += low2 * low2
                sumHigh += high2 * high2
                if (++inBlock == blockSize) {
                    bassRms.add(sqrt(sumLow / blockSize).toFloat())
                    trebleRms.add(sqrt(sumHigh / blockSize).toFloat())
                    inBlock = 0
                    sumLow = 0.0
                    sumHigh = 0.0
                }
                spectral.push(sample)
            }
        }

        /** Cierra el análisis y normaliza todo a la canción. Null si no llegó audio. */
        fun finish(startMs: Long): Bands? {
            if (bassRms.size == 0) return null
            spectral.finish()
            val blocks = min(bassRms.size, spectral.frames)
            // Un golpe es "bombo" si su energía está concentrada en el grave, y "caja" si
            // tiene chasquido: así el click de una caja no se cuenta como bombo.
            val kickShare = FloatArray(blocks)
            val snareShare = FloatArray(blocks)
            for (i in 0 until blocks) {
                val low = spectral.kick[i]
                val crack = spectral.crack[i]
                val total = low + crack
                val share = if (total > 0f) low / total else 0f
                kickShare[i] = ((share - 0.35f) / 0.30f).coerceIn(0f, 1f)
                snareShare[i] = ((0.80f - share) / 0.30f).coerceIn(0f, 1f)
            }
            return Bands(
                startMs = startMs,
                bass = bassRms.normalizedByMax(blocks),
                treble = trebleRms.normalizedByMax(blocks),
                kick = spectral.kick.onsets(blocks, kickShare),
                snare = spectral.snare.onsets(blocks, snareShare),
                hats = spectral.hats.onsets(blocks),
                sub = spectral.sub.levels(blocks),
                melody = spectral.melody.levels(blocks),
                notes = spectral.notes.normalizedByPercentile(blocks, 0.99f),
            )
        }
    }

    /** Arma la amplitud (0–255) de cada bloque de 20 ms según el modo elegido. */
    fun pattern(bands: Bands, options: Options): IntArray = when (options.mode) {
        Mode.ALL -> patternAll(bands, options.sensitivity)
        Mode.PERCUSSION -> patternPercussion(bands, options)
        Mode.MELODY -> patternMelody(bands, options.sensitivity)
    }

    /**
     * Modo Todo (el original), con sensibilidad `s` de 0 a 1:
     *  - TOQUE (255) si el agudo es fuerte, subió de golpe y pasaron 60 ms del último.
     *    El bloque anterior se apaga para que se sienta seco.
     *  - GRAVE (80 a 230, en pasos de 25) si hay graves suficientes.
     *  - PAUSA (0) si no.
     */
    private fun patternAll(bands: Bands, sensitivity: Float): IntArray {
        val s = sensitivity.coerceIn(0f, 1f)
        val bassThreshold = 0.60f - 0.55f * s
        val trebleThreshold = 0.70f - 0.60f * s
        val trebleJump = 0.35f - 0.30f * s

        val out = IntArray(bands.blocks)
        var lastTap = -MIN_TAP_GAP_BLOCKS
        var previousTreble = 0f
        for (i in 0 until bands.blocks) {
            val treble = bands.treble.at(i)
            val bass = bands.bass.at(i)
            if (treble >= trebleThreshold &&
                treble - previousTreble >= trebleJump &&
                i - lastTap >= MIN_TAP_GAP_BLOCKS
            ) {
                out[i] = TAP_AMPLITUDE
                if (i > 0) out[i - 1] = 0
                lastTap = i
            } else if (bass >= bassThreshold) {
                // Fuerza de 0 a 1 por encima del umbral → 80, 105, …, 230.
                val strength = ((bass - bassThreshold) / (1f - bassThreshold)).coerceIn(0f, 1f)
                out[i] = 80 + 25 * (strength * 6).roundToInt()
            }
            previousTreble = treble
        }
        return out
    }

    /**
     * Modo Percusión: marca el ritmo.
     *  - 808 (si está prendido): vibración continua de 60 a 200 con el grave sostenido.
     *  - Hats: toque suave (110), como mucho cada 60 ms.
     *  - Caja: toque firme (215), como mucho cada 100 ms.
     *  - Bombo: el golpe más fuerte, 255 durante 40 ms, como mucho cada 100 ms.
     * Antes de cada golpe de caja o bombo se apaga el bloque anterior, para que se sienta seco.
     */
    private fun patternPercussion(bands: Bands, options: Options): IntArray {
        val s = options.sensitivity.coerceIn(0f, 1f)
        val onsetThreshold = 0.50f - 0.35f * s
        val subThreshold = 0.55f - 0.40f * s
        val out = IntArray(bands.blocks)

        if (options.sub808) {
            for (i in 0 until bands.blocks) {
                val sub = bands.sub.at(i)
                if (sub >= subThreshold) {
                    val strength = ((sub - subThreshold) / (1f - subThreshold)).coerceIn(0f, 1f)
                    out[i] = (60 + 14 * (strength * 10).roundToInt()).coerceAtMost(200)
                }
            }
        }
        if (options.hats) {
            var last = -100
            for (i in 0 until bands.blocks) {
                if (isPeak(bands.hats, i, onsetThreshold + 0.10f) && i - last >= 3) {
                    out[i] = max(out[i], 110)
                    last = i
                }
            }
        }
        if (options.snare) {
            var last = -100
            for (i in 0 until bands.blocks) {
                if (isPeak(bands.snare, i, onsetThreshold) && i - last >= 5) {
                    if (i > 0) out[i - 1] = 0
                    out[i] = 215
                    last = i
                }
            }
        }
        if (options.kick) {
            var last = -100
            for (i in 0 until bands.blocks) {
                if (isPeak(bands.kick, i, onsetThreshold) && i - last >= 5) {
                    if (i > 0) out[i - 1] = 0
                    out[i] = TAP_AMPLITUDE
                    if (i + 1 < out.size) out[i + 1] = 230
                    last = i
                }
            }
        }
        return out
    }

    /**
     * Modo Melodía: sigue lo que suena sostenido en medios y agudos.
     *  - Vibración continua suave (45 a 170) con la fuerza de la melodía.
     *  - Un toque (150 a 230, según qué tan marcado) cuando arranca una nota,
     *    como mucho cada 80 ms, apagando el bloque anterior.
     */
    private fun patternMelody(bands: Bands, sensitivity: Float): IntArray {
        val s = sensitivity.coerceIn(0f, 1f)
        val levelThreshold = 0.50f - 0.40f * s
        val noteThreshold = 0.45f - 0.30f * s
        val out = IntArray(bands.blocks)
        var last = -100
        for (i in 0 until bands.blocks) {
            val level = bands.melody.at(i)
            if (level >= levelThreshold) {
                val strength = ((level - levelThreshold) / (1f - levelThreshold)).coerceIn(0f, 1f)
                out[i] = 45 + (125 * strength).roundToInt()
            }
        }
        for (i in 0 until bands.blocks) {
            if (isPeak(bands.notes, i, noteThreshold) && i - last >= 4) {
                if (i > 0) out[i - 1] = 0
                out[i] = 150 + (80 * bands.notes.at(i)).roundToInt()
                last = i
            }
        }
        return out
    }

    /** Si el bloque [i] es un pico (más alto que sus vecinos) y pasa el [threshold]. */
    private fun isPeak(curve: ByteArray, i: Int, threshold: Float): Boolean {
        val v = curve.at(i)
        if (v < threshold) return false
        if (i > 0 && curve.at(i - 1) > v) return false
        if (i + 1 < curve.size && curve.at(i + 1) >= v) return false
        return true
    }

    private fun ByteArray.at(i: Int): Float = (this[i].toInt() and 0xFF) / 255f

    /** Bastante más largo que cualquier canción: el decodificador para al final del archivo. */
    private const val WHOLE_TRACK_SECONDS = 24 * 3600.0

    /**
     * Espectro cada 20 ms y separación armónica/percusiva.
     *
     * La idea: en un espectrograma, un golpe es una línea VERTICAL (mucha frecuencia a
     * la vez, poco tiempo) y una nota es una línea HORIZONTAL (una frecuencia, mucho
     * tiempo). La mediana a lo largo del tiempo se queda con lo horizontal (armónico) y
     * la mediana a lo largo de las frecuencias con lo vertical (percusivo). Con eso se
     * reparte la energía de cada punto entre "golpea" y "suena".
     *
     * Para no gastar de más, trabaja a ~22 kHz (promediando muestras) y guarda solo
     * los últimos [MEDIAN] espectros.
     */
    private class Spectral(nativeRate: Int) {
        private val decimation = max(1, (nativeRate / 22_050.0).roundToInt())
        private val rate = nativeRate.toDouble() / decimation
        private val hop = (rate * BLOCK_MS / 1000).roundToInt().coerceAtLeast(1)
        private val bins = FFT_SIZE / 2 + 1
        private val hzPerBin = rate / FFT_SIZE

        private val window = FloatArray(FFT_SIZE) { (0.5 - 0.5 * cos(2 * PI * it / FFT_SIZE)).toFloat() }
        private val ring = FloatArray(FFT_SIZE)
        private var ringPos = 0
        private var decimSum = 0f
        private var decimCount = 0
        private var samples = 0L
        // El espectro j se centra en el bloque j: hace falta hasta la muestra j·hop + hop/2 + N/2.
        private var nextFrameAt = (hop / 2 + FFT_SIZE / 2).toLong()

        private val re = FloatArray(FFT_SIZE)
        private val im = FloatArray(FFT_SIZE)
        private val history = Array(MEDIAN) { FloatArray(bins) }
        private var pushed = 0
        private val scratch = FloatArray(MEDIAN)

        // Rangos de frecuencia de cada rasgo, en índices del espectro.
        private val kickBins = binRange(40.0, 120.0)
        private val subBins = binRange(30.0, 110.0)
        private val snareBodyBins = binRange(150.0, 300.0)
        private val snareCrackBins = binRange(1_500.0, 5_000.0)
        private val hatBins = binRange(7_000.0, 11_000.0)
        private val melodyBins = binRange(250.0, 4_000.0)

        val kick = FloatList()
        val snare = FloatList()
        val crack = FloatList() // solo el chasquido (1,5–5 kHz) de lo que golpea
        val hats = FloatList()
        val sub = FloatList()
        val melody = FloatList()
        val notes = FloatList()

        /** Cuántos bloques salieron. */
        val frames: Int get() = kick.size

        fun push(sample: Float) {
            decimSum += sample
            if (++decimCount < decimation) return
            ring[ringPos] = decimSum / decimation
            ringPos = (ringPos + 1) % FFT_SIZE
            decimSum = 0f
            decimCount = 0
            if (++samples == nextFrameAt) {
                nextFrameAt += hop
                spectrum()
            }
        }

        /** Termina los últimos bloques, que esperaban espectros "del futuro" para la mediana. */
        fun finish() {
            repeat(MEDIAN / 2) {
                history[Math.floorMod(pushed, MEDIAN)].fill(0f)
                pushed++
                separate()
            }
        }

        private fun spectrum() {
            for (i in 0 until FFT_SIZE) {
                re[i] = ring[(ringPos + i) % FFT_SIZE] * window[i]
                im[i] = 0f
            }
            fft(re, im)
            val mag = history[Math.floorMod(pushed, MEDIAN)]
            for (k in 0 until bins) mag[k] = sqrt(re[k] * re[k] + im[k] * im[k])
            pushed++
            separate()
        }

        /** Procesa el espectro del medio de la historia, cuando ya tiene vecinos a los dos lados. */
        private fun separate() {
            val center = pushed - 1 - MEDIAN / 2
            if (center < 0) return
            val mag = history[Math.floorMod(center, MEDIAN)]
            val prev = history[Math.floorMod(center - 1, MEDIAN)]
            val prev2 = history[Math.floorMod(center - 2, MEDIAN)]
            val half = MEDIAN / 2

            var kickE = 0.0
            var subE = 0.0
            var snareE = 0.0
            var crackE = 0.0
            var hatE = 0.0
            var melodyE = 0.0
            var melodyHit = 0.0 // parte de lo que golpea dentro del rango de la melodía
            var melodyAll = 0.0
            var flux = 0.0
            for (k in 1 until bins) {
                val inKick = k in kickBins
                val inSub = k in subBins
                val inSnare = k in snareBodyBins || k in snareCrackBins
                val inHat = k in hatBins
                val inMelody = k in melodyBins
                if (!inKick && !inSub && !inSnare && !inHat && !inMelody) continue

                // Mediana en el tiempo (lo que suena) y en frecuencia (lo que golpea).
                for (t in 0 until MEDIAN) scratch[t] = history[t][k]
                val harmonic = median(scratch)
                for (d in -half..half) {
                    val kk = k + d
                    scratch[d + half] = if (kk in 0 until bins) mag[kk] else 0f
                }
                val percussive = median(scratch)
                val h2 = harmonic * harmonic
                val p2 = percussive * percussive
                val toPercussion = if (h2 + p2 > 1e-12f) p2 / (h2 + p2) else 0f
                val power = (mag[k] * mag[k]).toDouble()

                if (inKick) kickE += power * toPercussion
                if (inSub) subE += power * (1f - toPercussion)
                if (inSnare) snareE += power * toPercussion
                if (k in snareCrackBins) crackE += power * toPercussion
                if (inHat) hatE += power * toPercussion
                if (inMelody) {
                    melodyE += power * (1f - toPercussion)
                    melodyHit += power * toPercussion
                    melodyAll += power
                    // Arranque de notas: cuánto subió cada frecuencia "que suena" desde el anterior.
                    // Contra los dos anteriores: el ruido sube y baja, una nota sube y se queda.
                    val rise = ln(1.0 + 100.0 * mag[k]) - ln(1.0 + 100.0 * max(prev[k], prev2[k]))
                    // Al cuadrado: un golpe a medias (caja, platillo) casi no cuenta como nota.
                    val sustained = 1f - toPercussion
                    if (rise > 0) flux += rise * sustained * sustained
                }
            }
            kick.add(sqrt(kickE).toFloat())
            sub.add(sqrt(subE).toFloat())
            snare.add(sqrt(snareE).toFloat())
            crack.add(sqrt(crackE).toFloat())
            hats.add(sqrt(hatE).toFloat())
            melody.add(sqrt(melodyE).toFloat())
            // Si en este instante manda un golpe (caja, platillo), el arranque no cuenta como nota.
            val hitShare = if (melodyAll > 0) melodyHit / melodyAll else 0.0
            notes.add((flux * (1 - hitShare) * (1 - hitShare)).toFloat())
        }

        private fun binRange(fromHz: Double, toHz: Double): IntRange =
            (fromHz / hzPerBin).roundToInt().coerceAtLeast(1)..(toHz / hzPerBin).roundToInt().coerceAtMost(bins - 1)

        /** FFT compleja en el lugar, radix 2. */
        private fun fft(re: FloatArray, im: FloatArray) {
            val n = re.size
            var j = 0
            for (i in 1 until n) {
                var bit = n shr 1
                while (j and bit != 0) {
                    j = j xor bit
                    bit = bit shr 1
                }
                j = j xor bit
                if (i < j) {
                    var t = re[i]; re[i] = re[j]; re[j] = t
                    t = im[i]; im[i] = im[j]; im[j] = t
                }
            }
            var len = 2
            while (len <= n) {
                val step = n / len
                val halfLen = len / 2
                var start = 0
                while (start < n) {
                    for (k in 0 until halfLen) {
                        val wr = COS[k * step]
                        val wi = -SIN[k * step]
                        val a = start + k
                        val b = a + halfLen
                        val xr = re[b] * wr - im[b] * wi
                        val xi = re[b] * wi + im[b] * wr
                        re[b] = re[a] - xr
                        im[b] = im[a] - xi
                        re[a] += xr
                        im[a] += xi
                    }
                    start += len
                }
                len = len shl 1
            }
        }

        companion object {
            const val FFT_SIZE = 1024

            /** Ventana de la mediana: 17 espectros (~340 ms) o 17 frecuencias (~370 Hz). */
            const val MEDIAN = 17

            private val COS = FloatArray(FFT_SIZE / 2) { cos(2 * PI * it / FFT_SIZE).toFloat() }
            private val SIN = FloatArray(FFT_SIZE / 2) { sin(2 * PI * it / FFT_SIZE).toFloat() }

            /** Mediana de [values] (los desordena). */
            fun median(values: FloatArray): Float {
                values.sort()
                return values[values.size / 2]
            }
        }
    }

    /** Lista de floats que crece sin guardar un objeto por número. */
    private class FloatList {
        private var data = FloatArray(16_384)
        var size = 0
            private set

        operator fun get(i: Int): Float = data[i]

        fun add(value: Float) {
            if (size == data.size) data = data.copyOf(size * 2)
            data[size++] = value
        }

        /** Divide por el máximo y pasa a bytes 0–255 (como el algoritmo original). */
        fun normalizedByMax(count: Int): ByteArray {
            var max = 0f
            for (i in 0 until count) if (data[i] > max) max = data[i]
            return toBytes(count, max)
        }

        /** Divide por un percentil alto, para que un pico suelto no aplaste el resto. */
        fun normalizedByPercentile(count: Int, percentile: Float): ByteArray {
            if (count == 0) return ByteArray(0)
            val sorted = data.copyOf(count).also { it.sort() }
            val ref = sorted[((count - 1) * percentile).roundToInt()].takeIf { it > 0f } ?: sorted.last()
            return toBytes(count, ref)
        }

        /** Nivel sostenido (808, melodía): normalizado al percentil 98. */
        fun levels(count: Int): ByteArray = normalizedByPercentile(count, 0.98f)

        /**
         * Fuerza del ataque de cada golpe: cuánto subió la energía (en escala logarítmica,
         * como la oye el oído) respecto de los dos bloques anteriores.
         */
        fun onsets(count: Int, weight: FloatArray? = null): ByteArray {
            if (count == 0) return ByteArray(0)
            val sorted = data.copyOf(count).also { it.sort() }
            val ref = sorted[((count - 1) * 0.99f).roundToInt()].takeIf { it > 0f } ?: 1f
            val loud = FloatArray(count) { ln(1f + 20f * data[it] / ref) }
            val rise = FloatList()
            for (i in 0 until count) {
                val before = max(if (i > 0) loud[i - 1] else 0f, if (i > 1) loud[i - 2] else 0f)
                rise.add(max(0f, loud[i] - before) * (weight?.get(i) ?: 1f))
            }
            return rise.normalizedByPercentile(count, 0.99f)
        }

        private fun toBytes(count: Int, ref: Float): ByteArray {
            val scale = if (ref > 0f) 255f / ref else 0f
            return ByteArray(count) { (data[it] * scale).roundToInt().coerceIn(0, 255).toByte() }
        }
    }
}
