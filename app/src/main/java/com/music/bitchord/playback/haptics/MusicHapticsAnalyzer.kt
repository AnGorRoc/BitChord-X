package com.music.bitchord.playback.haptics

import android.content.Context
import android.net.Uri
import com.music.bitchord.playback.smart.AudioDecoder
import com.music.bitchord.playback.smart.StreamAudioSource
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Analizador de "Vibrar con la música".
 *
 * Decodifica la canción entera a mono (con [AudioDecoder], el mismo que usa Automix,
 * que ya entiende PCM de 16 bits, 24 bits y float) y la parte en bloques de 20 ms.
 * De cada bloque guarda dos números: cuánto grave tiene (por debajo de ~200 Hz) y
 * cuánto agudo (por encima de ~2500 Hz), normalizados al máximo de la canción.
 *
 * El patrón de vibración se arma recién después con [pattern], así cambiar la
 * sensibilidad no obliga a volver a analizar.
 *
 * Los canales "hápticos" extra (tonos de Samsung) no aparecen en música: los
 * archivos que reproduce la app son estéreo o mono, así que no hace falta separarlos.
 */
object MusicHapticsAnalyzer {

    /** Largo de cada bloque, en ms. */
    const val BLOCK_MS = 20

    private const val BASS_HZ = 200.0
    private const val TREBLE_HZ = 2500.0

    /** Un toque como mucho cada 60 ms. */
    private const val MIN_TAP_GAP_BLOCKS = 60 / BLOCK_MS

    /** Amplitud de un toque seco; el 255 queda solo para esto. */
    private const val TAP_AMPLITUDE = 255

    /**
     * Resultado del análisis: un byte (0–255) de graves y otro de agudos por bloque.
     * [startMs] es el tiempo de la canción donde empieza el primer bloque.
     */
    class Bands(val startMs: Long, val bass: ByteArray, val treble: ByteArray) {
        val blocks: Int get() = bass.size
        val coveredMs: Long get() = startMs + blocks.toLong() * BLOCK_MS
        fun bassAt(i: Int): Float = (bass[i].toInt() and 0xFF) / 255f
        fun trebleAt(i: Int): Float = (treble[i].toInt() and 0xFF) / 255f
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
            var rate = 0
            var blockSize = 0
            var a = 0.0 // coeficiente del paso bajo
            var b = 0.0 // coeficiente del paso alto
            // Estado de los filtros, que sigue de un pedazo al siguiente.
            var low1 = 0.0
            var low2 = 0.0
            var smooth1 = 0.0
            var smooth2 = 0.0
            // Acumuladores del bloque en curso.
            var inBlock = 0
            var sumLow = 0.0
            var sumHigh = 0.0
            var firstSeconds = -1.0
            val bassRms = FloatList()
            val trebleRms = FloatList()

            val decoded = AudioDecoder.streamRegion(source, 0.0, WHOLE_TRACK_SECONDS, abort) { samples, atSeconds, sampleRate ->
                if (sampleRate != rate) {
                    rate = sampleRate
                    blockSize = (rate * BLOCK_MS / 1000.0).roundToInt().coerceAtLeast(1)
                    a = 1.0 - exp(-2.0 * Math.PI * BASS_HZ / rate)
                    b = 1.0 - exp(-2.0 * Math.PI * TREBLE_HZ / rate)
                }
                if (firstSeconds < 0) firstSeconds = atSeconds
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
                }
            } ?: return null
            if (bassRms.size == 0) return null

            return Bands(
                startMs = (decoded.second.coerceAtLeast(0.0) * 1000).toLong(),
                bass = bassRms.normalizedBytes(),
                treble = trebleRms.normalizedBytes(),
            )
        } finally {
            StreamAudioSource.safeClose(source)
        }
    }

    /**
     * Arma la amplitud (0–255) de cada bloque de 20 ms según la [sensitivity] (0 a 1).
     *  - TOQUE (255) si el agudo es fuerte, subió de golpe y pasaron 60 ms del último.
     *    El bloque anterior se apaga para que se sienta seco.
     *  - GRAVE (80 a 230, en pasos de 25) si hay graves suficientes.
     *  - PAUSA (0) si no.
     */
    fun pattern(bands: Bands, sensitivity: Float): IntArray {
        val s = sensitivity.coerceIn(0f, 1f)
        val bassThreshold = 0.60f - 0.55f * s
        val trebleThreshold = 0.70f - 0.60f * s
        val trebleJump = 0.35f - 0.30f * s

        val out = IntArray(bands.blocks)
        var lastTap = -MIN_TAP_GAP_BLOCKS
        var previousTreble = 0f
        for (i in 0 until bands.blocks) {
            val treble = bands.trebleAt(i)
            val bass = bands.bassAt(i)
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

    /** Bastante más largo que cualquier canción: el decodificador para al final del archivo. */
    private const val WHOLE_TRACK_SECONDS = 24 * 3600.0

    /** Lista de floats que crece sin guardar un objeto por número. */
    private class FloatList {
        private var data = FloatArray(16_384)
        var size = 0
            private set

        fun add(value: Float) {
            if (size == data.size) data = data.copyOf(size * 2)
            data[size++] = value
        }

        /** Divide por el máximo y pasa a bytes 0–255. */
        fun normalizedBytes(): ByteArray {
            var max = 0f
            for (i in 0 until size) if (data[i] > max) max = data[i]
            val scale = if (max > 0f) 255f / max else 0f
            return ByteArray(size) { (data[it] * scale).roundToInt().coerceIn(0, 255).toByte() }
        }
    }
}
