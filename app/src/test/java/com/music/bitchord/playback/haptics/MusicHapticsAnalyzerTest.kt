package com.music.bitchord.playback.haptics

import com.music.bitchord.playback.haptics.MusicHapticsAnalyzer.Mode
import com.music.bitchord.playback.haptics.MusicHapticsAnalyzer.Options
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * "Vibrar con la música" con audio armado a mano: un bombo cada segundo (en x,5 s),
 * una caja en medio (en x,0 s) y una melodía que cambia de nota cada 0,4 s.
 * Cada modo tiene que encontrar lo suyo y no confundirlo con lo del otro.
 */
class MusicHapticsAnalyzerTest {

    private val rate = 44_100
    private val seconds = 8
    private val kicks = (0 until seconds).map { it + 0.5 }
    private val snares = (1 until seconds).map { it.toDouble() }
    private val notes = (1 until (seconds / 0.4).toInt()).map { it * 0.4 }

    private fun song(withKick: Boolean = true, withSnare: Boolean = true, withMelody: Boolean = true): FloatArray {
        val random = Random(7)
        val out = FloatArray(rate * seconds)
        for (i in out.indices) {
            val t = i.toDouble() / rate
            var x = 0.0
            if (withKick) {
                for (k in kicks) {
                    val d = t - k
                    // Bombo: seno grave que baja de 90 a 50 Hz y se apaga en ~100 ms.
                    if (d in 0.0..0.4) x += 0.8 * exp(-d / 0.08) * sin(2 * PI * (50 * d + 40 * 0.05 * (1 - exp(-d / 0.05))))
                }
            }
            if (withSnare) {
                for (s in snares) {
                    val d = t - s
                    // Caja: ruido + un cuerpo a 200 Hz, que se apagan en ~60 ms.
                    if (d in 0.0..0.3) x += exp(-d / 0.06) * (0.35 * (random.nextDouble() * 2 - 1) + 0.2 * sin(2 * PI * 200 * d))
                }
            }
            if (withMelody) {
                // Melodía: tres notas que se turnan, con un ataque de 10 ms.
                val index = (t / 0.4).toInt()
                val freq = listOf(440.0, 554.4, 659.3)[index % 3]
                val since = t - index * 0.4
                val attack = (since / 0.01).coerceAtMost(1.0)
                x += 0.18 * attack * (sin(2 * PI * freq * t) + 0.4 * sin(2 * PI * 2 * freq * t))
            }
            out[i] = x.toFloat()
        }
        return out
    }

    private fun analyze(samples: FloatArray): MusicHapticsAnalyzer.Bands {
        val collector = MusicHapticsAnalyzer.Collector(rate)
        // En pedazos, como llegan del decodificador.
        samples.toList().chunked(4096).forEach { collector.add(it.toFloatArray()) }
        return requireNotNull(collector.finish(startMs = 0))
    }

    /** Tiempos (s) de los bloques con amplitud >= [min] que arrancan un golpe. */
    private fun hits(pattern: IntArray, min: Int): List<Double> =
        pattern.indices.filter { pattern[it] >= min && (it == 0 || pattern[it - 1] < min) }
            .map { it * MusicHapticsAnalyzer.BLOCK_MS / 1000.0 }

    private fun near(times: List<Double>, targets: List<Double>, tolerance: Double = 0.06) =
        times.count { t -> targets.any { abs(it - t) <= tolerance } }

    @Test
    fun percussionFindsKicksAndSnaresApart() {
        val bands = analyze(song())
        val kickOnly = MusicHapticsAnalyzer.pattern(
            bands,
            Options(Mode.PERCUSSION, 0.5f, kick = true, sub808 = false, snare = false, hats = false),
        )
        val kickHits = hits(kickOnly, 255)
        println("bombos: $kickHits")
        assertTrue("faltan bombos: $kickHits", near(kickHits, kicks) >= kicks.size - 1)
        assertTrue("bombos de más: $kickHits", kickHits.size - near(kickHits, kicks) <= 1)

        val snareOnly = MusicHapticsAnalyzer.pattern(
            bands,
            Options(Mode.PERCUSSION, 0.5f, kick = false, sub808 = false, snare = true, hats = false),
        )
        val snareHits = hits(snareOnly, 215)
        println("cajas: $snareHits")
        assertTrue("faltan cajas: $snareHits", near(snareHits, snares) >= snares.size - 1)
        assertTrue("cajas de más: $snareHits", snareHits.size - near(snareHits, snares) <= 1)
    }

    @Test
    fun melodyFollowsNotesNotDrums() {
        val bands = analyze(song())
        val melody = MusicHapticsAnalyzer.pattern(bands, Options(Mode.MELODY, 0.5f))
        // Un toque de nota viene después de un bloque apagado; la vibración continua no.
        val noteHits = melody.indices.filter { it > 0 && melody[it] >= 150 && melody[it - 1] == 0 }
            .map { it * MusicHapticsAnalyzer.BLOCK_MS / 1000.0 }
        println("notas: $noteHits")
        assertTrue("faltan notas: $noteHits", near(noteHits, notes) >= notes.size * 2 / 3)
        assertTrue("toques fuera de las notas: $noteHits", noteHits.size - near(noteHits, notes) <= 3)
        // Entre notas la melodía sigue sonando: tiene que haber vibración continua.
        assertTrue(melody.count { it > 0 } > melody.size / 2)
    }

    @Test
    fun silenceDoesNotVibrate() {
        val bands = analyze(FloatArray(rate * 2))
        for (mode in Mode.entries) {
            val pattern = MusicHapticsAnalyzer.pattern(bands, Options(mode, 1f, hats = true))
            assertTrue("$mode vibra en silencio", pattern.all { it == 0 })
        }
    }
}
