package com.music.bitchord.playback.haptics

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.widget.Toast
import androidx.media3.common.C
import androidx.media3.common.Player
import com.music.bitchord.playback.AudioCache
import com.music.bitchord.playback.smart.LocalAudioSource
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.lang.ref.WeakReference
import java.security.MessageDigest
import java.util.concurrent.Executors

/**
 * "Vibrar con la música": coordina el análisis de cada canción y guarda el resultado.
 *
 * [PlaybackService] llama a [onPlayerEvents] con el reproductor activo; desde acá se
 * decide qué canción analizar, en un hilo aparte, y el resultado queda en disco
 * (un archivo chiquito por canción, en la caché de la app) para no repetirlo.
 *
 * ETAPA 1: todavía no vibra. Con el interruptor de prueba de Ajustes › Avanzado
 * prendido, analiza la canción que suena y muestra cuánto tardó.
 */
object MusicHaptics {

    private const val TAG = "MusicHaptics"
    private const val CACHE_DIR = "music_haptics"
    private const val CACHE_VERSION = 1

    /** Si el análisis quedó corto (streaming todavía bajando), se reintenta cada 15 s. */
    private const val RETRY_MS = 15_000L

    /** Cada cuánto se mira si una canción de streaming ya terminó de bajar. */
    private const val WAIT_MS = 3_000L

    /** Una canción se da por completa si el análisis llega a 1 s del final. */
    private const val COMPLETE_SLACK_MS = 1_000L

    private val main = Handler(Looper.getMainLooper())
    private val worker = Executors.newSingleThreadExecutor { Thread(it, "MusicHaptics").apply { priority = Thread.MIN_PRIORITY } }

    // Solo se tocan desde el hilo principal.
    private var playerRef: WeakReference<Player>? = null
    private var contextRef: Context? = null
    private var runningId: String? = null
    private var lastAttemptAt = 0L
    private var lastAttemptId: String? = null
    private var waitingId: String? = null

    /** Canción que se está analizando; el hilo de fondo la mira para cortar si cambió. */
    @Volatile private var wantedId: String? = null

    private val _testEnabled = MutableStateFlow(false)

    /** PRUEBA TEMPORAL (etapa 2): analizar y vibrar con lo que suena. No se guarda. */
    val testEnabled: StateFlow<Boolean> = _testEnabled

    fun setTestEnabled(enabled: Boolean) {
        _testEnabled.value = enabled
        val player = playerRef?.get()
        val context = contextRef
        if (enabled && player != null && context != null) {
            MusicHapticsSync.resync(context, player, check(player))
        } else {
            MusicHapticsSync.stop()
        }
    }

    /** Lo llama [PlaybackService] en cada evento del reproductor activo (hilo principal). */
    fun onPlayerEvents(context: Context, player: Player) {
        contextRef = context.applicationContext
        if (playerRef?.get() !== player) playerRef = WeakReference(player)
        if (_testEnabled.value) MusicHapticsSync.resync(context, player, check(player))
    }

    /**
     * Analiza la canción actual si hace falta y no hay otro análisis andando.
     * Devuelve el id de la canción actual (o null si no se sabe todavía).
     */
    private fun check(player: Player): String? {
        val context = contextRef ?: return null
        val item = player.currentMediaItem ?: return null
        val uri = item.localConfiguration?.uri ?: return null
        val id = item.mediaId.ifEmpty { uri.toString() }
        val durationMs = player.duration.takeIf { it != C.TIME_UNSET && it > 0 } ?: return id

        wantedId = id
        if (runningId != null || MusicHapticsSync.hasPattern(id)) return id
        // Streaming: el analizador lee solo la caché, así que espera a que la canción
        // termine de bajar en vez de analizar un pedazo.
        if (!LocalAudioSource.isLocal(uri) && readCache(context, id) == null && !AudioCache.isFullyCached(uri)) {
            waitForDownload(context, id)
            return id
        }
        if (id == lastAttemptId && SystemClock.elapsedRealtime() - lastAttemptAt < RETRY_MS) return id

        runningId = id
        lastAttemptId = id
        lastAttemptAt = SystemClock.elapsedRealtime()
        worker.execute {
            val started = SystemClock.elapsedRealtime()
            val cached = readCache(context, id)
            val bands = cached ?: MusicHapticsAnalyzer.analyze(context, uri) { wantedId != id }
            val tookMs = SystemClock.elapsedRealtime() - started
            val complete = bands != null && bands.coveredMs >= durationMs - COMPLETE_SLACK_MS
            if (bands != null && complete && cached == null) writeCache(context, id, bands)
            main.post { finished(context, id, bands, complete, cached != null, tookMs, durationMs) }
        }
        return id
    }

    /** Avisa una vez por canción y vuelve a mirar cada [WAIT_MS] si ya bajó. */
    private fun waitForDownload(context: Context, id: String) {
        if (waitingId != id) {
            waitingId = id
            Log.i(TAG, "$id: esperando que termine de bajar")
            if (_testEnabled.value) {
                Toast.makeText(context, "Esperando que termine de bajar la canción…", Toast.LENGTH_SHORT).show()
            }
        }
        main.removeCallbacks(recheck)
        main.postDelayed(recheck, WAIT_MS)
    }

    private val recheck = Runnable { if (_testEnabled.value) playerRef?.get()?.let { check(it) } }

    private fun finished(
        context: Context,
        id: String,
        bands: MusicHapticsAnalyzer.Bands?,
        complete: Boolean,
        fromCache: Boolean,
        tookMs: Long,
        durationMs: Long,
    ) {
        runningId = null

        val message = if (bands == null) {
            "No se pudo leer el audio (¿streaming sin cachear?)"
        } else {
            val pattern = MusicHapticsAnalyzer.pattern(bands, 0.5f)
            MusicHapticsSync.setPattern(id, bands.startMs, pattern, complete)
            val taps = pattern.count { it == 255 }
            val bass = pattern.count { it in 1..254 }
            val pauses = pattern.size - taps - bass
            (if (fromCache) "De la caché" else "Analizada") +
                " en $tookMs ms · ${bands.coveredMs / 1000} de ${durationMs / 1000} s" +
                (if (complete) "" else " (incompleta, se reintenta)") +
                "\ntoques $taps · graves $bass · pausas $pauses"
        }
        Log.i(TAG, "$id: $message")
        if (_testEnabled.value) Toast.makeText(context, message, Toast.LENGTH_LONG).show()
        // Si mientras tanto cambió la canción, analizar la nueva; si no, empezar a vibrar.
        val player = playerRef?.get()
        if (wantedId != id) {
            player?.let { check(it) }
        } else if (player != null && _testEnabled.value) {
            MusicHapticsSync.resync(context, player, id)
        }
        if (wantedId == id && !complete) {
            main.postDelayed({ if (_testEnabled.value) playerRef?.get()?.let { check(it) } }, RETRY_MS)
        }
    }

    // ---- Caché en disco: versión, inicio, cantidad de bloques, graves y agudos. ----

    private fun cacheFile(context: Context, id: String): File {
        val digest = MessageDigest.getInstance("SHA-1").digest(id.toByteArray())
        val name = digest.joinToString("") { "%02x".format(it) }
        return File(File(context.cacheDir, CACHE_DIR), "$name.bin")
    }

    private fun readCache(context: Context, id: String): MusicHapticsAnalyzer.Bands? = runCatching {
        val file = cacheFile(context, id)
        if (!file.exists()) return null
        DataInputStream(file.inputStream().buffered()).use { input ->
            if (input.readInt() != CACHE_VERSION) return null
            val startMs = input.readLong()
            val blocks = input.readInt()
            val bass = ByteArray(blocks).also { input.readFully(it) }
            val treble = ByteArray(blocks).also { input.readFully(it) }
            MusicHapticsAnalyzer.Bands(startMs, bass, treble)
        }
    }.getOrNull()

    private fun writeCache(context: Context, id: String, bands: MusicHapticsAnalyzer.Bands) {
        runCatching {
            val file = cacheFile(context, id)
            file.parentFile?.mkdirs()
            val temp = File(file.path + ".tmp")
            DataOutputStream(temp.outputStream().buffered()).use { out ->
                out.writeInt(CACHE_VERSION)
                out.writeLong(bands.startMs)
                out.writeInt(bands.blocks)
                out.write(bands.bass)
                out.write(bands.treble)
            }
            temp.renameTo(file)
        }.onFailure { Log.w(TAG, "No se pudo guardar el análisis", it) }
    }
}
