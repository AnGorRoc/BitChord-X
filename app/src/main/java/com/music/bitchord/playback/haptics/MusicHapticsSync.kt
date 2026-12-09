package com.music.bitchord.playback.haptics

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import androidx.media3.common.Player
import com.music.bitchord.data.settings.AppSettings
import java.lang.ref.WeakReference
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/**
 * Sincronizador de "Vibrar con la música".
 *
 * Mientras la canción suena, cada [TICK_MS] toma la posición real del reproductor y
 * manda al vibrador los próximos [WINDOW_MS] del patrón como una sola forma de onda
 * (uniendo bloques iguales). Cada envío reemplaza al anterior, así que las ventanas
 * se pisan sin cortes. Al pausar se cancela; al adelantar, retroceder, cambiar de
 * canción o de velocidad, [MusicHaptics] llama a [resync] y se arma de nuevo.
 *
 * Todo corre en el hilo principal.
 */
object MusicHapticsSync {

    private const val TAG = "MusicHaptics"
    private const val TICK_MS = 1_000L
    private const val WINDOW_MS = 1_500L

    /**
     * Justo después de play o de un salto, la posición del reproductor todavía no
     * refleja el audio que sale (el buffer de salida tarda en arrancar). Se vuelve a
     * acomodar enseguida, a los [SETTLE_MS], en vez de esperar el segundo entero.
     */
    private const val SETTLE_MS = 250L

    /**
     * Compensación del desfase, en ms. Positivo: la vibración se adelanta respecto
     * de la posición del reproductor (por si el vibrador tarda en arrancar).
     * Se ajusta con lo que se mida en el celu.
     */
    @Volatile var latencyMs = 0L

    private val main = Handler(Looper.getMainLooper())
    private var vibrator: Vibrator? = null
    private var audioManager: AudioManager? = null
    private var playerRef: WeakReference<Player>? = null

    // Patrón de la canción que suena: una amplitud (0–255) por bloque de 20 ms.
    private var patternId: String? = null
    private var pattern: IntArray? = null
    private var patternStartMs = 0L

    /** Si la última ventana tenía algo; para no cancelar de más. */
    private var vibrating = false
    private var wasPlaying = false

    private val tick = Runnable { playerRef?.get()?.let { sendWindow(it) } }

    private var patternComplete = false

    fun setPattern(id: String, startMs: Long, amplitudes: IntArray, complete: Boolean) {
        patternId = id
        pattern = amplitudes
        patternStartMs = startMs
        patternComplete = complete
    }

    /** Si ya hay patrón completo para esta canción (no hace falta analizar). */
    fun hasPattern(id: String): Boolean = patternId == id && patternComplete

    /** Vuelve a armar la vibración desde la posición actual (o la corta si no corresponde). */
    fun resync(context: Context, player: Player, currentId: String?) {
        if (vibrator == null) vibrator = vibratorOf(context.applicationContext)
        if (audioManager == null) audioManager = context.applicationContext.getSystemService(AudioManager::class.java)
        if (playerRef?.get() !== player) playerRef = WeakReference(player)
        main.removeCallbacks(tick)

        val playing = player.isPlaying
        if (!playing || currentId == null || currentId != patternId || pattern == null) {
            stop()
            wasPlaying = playing
            return
        }
        if (!wasPlaying) {
            // Para medir el desfase: comparar con los eventos "started" de `dumpsys audio`.
            Log.i(TAG, "arranca: uptime=${SystemClock.uptimeMillis()} pos=${player.currentPosition}")
        }
        wasPlaying = true
        // Cualquier evento (play, salto, cambio de canción o velocidad) se reacomoda dos veces.
        sendWindow(player, SETTLE_MS)
    }

    /** Corta la vibración y deja de mandar ventanas. */
    fun stop() {
        main.removeCallbacks(tick)
        if (vibrating) vibrator?.cancel()
        vibrating = false
    }

    private fun sendWindow(player: Player, nextMs: Long = TICK_MS) {
        val amplitudes = pattern ?: return
        val vib = vibrator ?: return
        if (!player.isPlaying) {
            stop()
            return
        }
        // En modo silencio no vibra, pero sigue mirando por si lo sacan.
        if (audioManager?.ringerMode == AudioManager.RINGER_MODE_SILENT) {
            if (vibrating) vib.cancel()
            vibrating = false
            main.postDelayed(tick, TICK_MS)
            return
        }
        val speed = player.playbackParameters.speed.coerceAtLeast(0.1f)
        // Posición en el patrón, en ms de canción.
        val songMs = player.currentPosition + latencyMs - patternStartMs

        // Tramos (amplitud, duración en ms de canción), uniendo bloques iguales.
        val segAmp = ArrayList<Int>()
        val segLen = ArrayList<Long>()
        fun add(amp: Int, len: Long) {
            if (len <= 0) return
            if (segAmp.isNotEmpty() && segAmp.last() == amp) {
                segLen[segLen.size - 1] = segLen.last() + len
            } else {
                segAmp += amp
                segLen += len
            }
        }
        var t = songMs
        var left = WINDOW_MS
        if (t < 0) {
            val gap = minOf(-t, left)
            add(0, gap)
            left -= gap
            t = 0
        }
        val block = MusicHapticsAnalyzer.BLOCK_MS.toLong()
        var index = (t / block).toInt()
        var inBlock = block - t % block
        while (left > 0 && index < amplitudes.size) {
            val len = minOf(inBlock, left)
            add(amplitudes[index], len)
            left -= len
            index++
            inBlock = block
        }

        if (segAmp.none { it > 0 }) {
            if (vibrating) vib.cancel()
            vibrating = false
        } else {
            vib.vibrateMedia(toEffect(vib, segAmp, segLen, speed))
            vibrating = true
        }
        if (index < amplitudes.size) main.postDelayed(tick, nextMs)
    }

    /** Pasa los tramos a una forma de onda, en ms reales según la velocidad. */
    private fun toEffect(vib: Vibrator, amps: List<Int>, lens: List<Long>, speed: Float): VibrationEffect {
        // Bordes redondeados en tiempo real, para que el redondeo no se acumule.
        val timings = LongArray(lens.size)
        var songEnd = 0L
        var realStart = 0L
        for (i in lens.indices) {
            songEnd += lens[i]
            val realEnd = (songEnd / speed).roundToLong()
            timings[i] = realEnd - realStart
            realStart = realEnd
        }
        if (vib.hasAmplitudeControl()) {
            // Intensidad elegida en Ajustes (0.2 a 1); lo que vibra nunca baja a 0.
            val k = AppSettings.musicHapticsIntensity.value
            val scaled = IntArray(amps.size) { if (amps[it] == 0) 0 else (amps[it] * k).roundToInt().coerceIn(1, 255) }
            return VibrationEffect.createWaveform(timings, scaled, -1)
        }
        // Sin control de amplitud: apagado/prendido. El patrón empieza siempre apagado.
        val onOff = ArrayList<Long>()
        var on = false
        for (i in timings.indices) {
            val wantOn = amps[i] > 0
            if (wantOn == on && onOff.isNotEmpty()) {
                onOff[onOff.size - 1] = onOff.last() + timings[i]
            } else {
                if (onOff.isEmpty() && wantOn) onOff += 0L
                onOff += timings[i]
                on = wantOn
            }
        }
        return VibrationEffect.createWaveform(onOff.toLongArray(), -1)
    }

    private fun Vibrator.vibrateMedia(effect: VibrationEffect) {
        if (Build.VERSION.SDK_INT >= 33) {
            vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_MEDIA))
        } else {
            @Suppress("DEPRECATION")
            vibrate(effect, AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).build())
        }
    }

    private fun vibratorOf(context: Context): Vibrator =
        if (Build.VERSION.SDK_INT >= 31) {
            context.getSystemService(VibratorManager::class.java).defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Vibrator::class.java)
        }
}
