package com.music.bitchord.playback.haptics

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import com.music.bitchord.data.settings.AppSettings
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
 * Cuando la canción que suena ya está lista, analiza por adelantado las próximas
 * [PREFETCH_AHEAD] de la cola apenas terminan de bajar, así empiezan a vibrar enseguida.
 *
 * Se prende con [AppSettings.musicHaptics] (Ajustes › Sonido); la vibración en sí la
 * manda [MusicHapticsSync]. [status] dice en qué anda la canción actual, para su
 * botón en el reproductor.
 */
object MusicHaptics {

    /** En qué anda la canción que suena. */
    enum class Status {
        /** Todavía no se sabe qué suena. */
        IDLE,

        /** Streaming: esperando que termine de bajar para analizarla. */
        WAITING,

        /** Analizándose (o en la fila, detrás de otra). */
        ANALYZING,

        /** Analizada: vibra con la música. */
        READY,

        /** No se pudo leer el audio. */
        FAILED,
    }

    private const val TAG = "MusicHaptics"
    private const val CACHE_DIR = "music_haptics"

    /** 2: además de graves y agudos, los rasgos de Percusión y Melodía. */
    private const val CACHE_VERSION = 2

    /** Si el análisis quedó corto (streaming todavía bajando), se reintenta cada 15 s. */
    private const val RETRY_MS = 15_000L

    /** Cada cuánto se mira si una canción de streaming ya terminó de bajar. */
    private const val WAIT_MS = 3_000L

    /** Una canción se da por completa si el análisis llega a 1 s del final. */
    private const val COMPLETE_SLACK_MS = 1_000L

    /** Cuántas canciones de la cola se analizan por adelantado. */
    private const val PREFETCH_AHEAD = 2

    /** Cada cuánto se vuelve a mirar si las próximas ya bajaron. */
    private const val PREFETCH_RETRY_MS = 10_000L

    private val main = Handler(Looper.getMainLooper())
    private val worker = Executors.newSingleThreadExecutor { Thread(it, "MusicHaptics").apply { priority = Thread.MIN_PRIORITY } }

    // Solo se tocan desde el hilo principal.
    private var playerRef: WeakReference<Player>? = null
    private var contextRef: Context? = null
    private var runningId: String? = null
    private var lastAttemptAt = 0L
    private var lastAttemptId: String? = null
    private var waitingId: String? = null

    /** Canciones de la cola ya analizadas por adelantado (o que ya estaban en disco). */
    private val prefetched = HashSet<String>()

    /** Canción que suena; el hilo de fondo la mira para cortar si cambió. */
    @Volatile private var wantedId: String? = null

    /** Si la canción que suena ya tiene patrón: un análisis por adelantado se corta si no. */
    @Volatile private var currentReady = false

    /** Bandas de la última canción analizada, para rearmar el patrón si cambia la sensibilidad. */
    private var lastBands: Pair<String, MusicHapticsAnalyzer.Bands>? = null
    private var lastComplete = false

    private val _status = MutableStateFlow(Status.IDLE)

    /** En qué anda la canción que suena (para su botón en la fila de la cola). */
    val status: StateFlow<Status> = _status

    private val enabled: Boolean get() = AppSettings.musicHaptics.value

    /** Interruptor "Vibrar con la música" (desde Ajustes o el reproductor, hilo principal). */
    fun setEnabled(value: Boolean) {
        AppSettings.setMusicHaptics(value)
        if (value) resyncNow() else MusicHapticsSync.stop()
    }

    /** Intensidad de 0.2 a 1: se aplica en la próxima ventana, sin re-analizar. */
    fun setIntensity(value: Float) {
        AppSettings.setMusicHapticsIntensity(value)
        resyncNow()
    }

    /** Sensibilidad de 0 a 1: rearma el patrón con las bandas guardadas, sin re-analizar. */
    fun setSensitivity(value: Float) {
        AppSettings.setMusicHapticsSensitivity(value)
        refreshPattern()
    }

    /** Modo: 0 Todo, 1 Percusión, 2 Melodía. Tampoco re-analiza. */
    fun setMode(value: Int) {
        AppSettings.setMusicHapticsMode(value)
        refreshPattern()
    }

    /** Instrumentos del modo Percusión. */
    fun setKick(value: Boolean) { AppSettings.setMusicHapticsKick(value); refreshPattern() }
    fun setSub808(value: Boolean) { AppSettings.setMusicHapticsSub808(value); refreshPattern() }
    fun setSnare(value: Boolean) { AppSettings.setMusicHapticsSnare(value); refreshPattern() }
    fun setHats(value: Boolean) { AppSettings.setMusicHapticsHats(value); refreshPattern() }

    /** Rearma el patrón de la canción actual con lo elegido en Ajustes y lo aplica ya. */
    private fun refreshPattern() {
        lastBands?.let { (id, bands) -> applyBands(id, bands, lastComplete) }
        resyncNow()
    }

    private fun options() = MusicHapticsAnalyzer.Options(
        mode = MusicHapticsAnalyzer.Mode.entries.getOrElse(AppSettings.musicHapticsMode.value) {
            MusicHapticsAnalyzer.Mode.ALL
        },
        sensitivity = AppSettings.musicHapticsSensitivity.value,
        kick = AppSettings.musicHapticsKick.value,
        sub808 = AppSettings.musicHapticsSub808.value,
        snare = AppSettings.musicHapticsSnare.value,
        hats = AppSettings.musicHapticsHats.value,
    )

    private fun resyncNow() {
        val player = playerRef?.get() ?: return
        val context = contextRef ?: return
        if (enabled) MusicHapticsSync.resync(context, player, check(player))
    }

    /** Lo llama [PlaybackService] en cada evento del reproductor activo (hilo principal). */
    fun onPlayerEvents(context: Context, player: Player) {
        contextRef = context.applicationContext
        if (playerRef?.get() !== player) playerRef = WeakReference(player)
        if (enabled) MusicHapticsSync.resync(context, player, check(player))
    }

    private fun applyBands(id: String, bands: MusicHapticsAnalyzer.Bands, complete: Boolean) {
        lastBands = id to bands
        lastComplete = complete
        val pattern = MusicHapticsAnalyzer.pattern(bands, options())
        MusicHapticsSync.setPattern(id, bands.startMs, pattern, complete)
    }

    private fun idOf(item: MediaItem): String? {
        val uri = item.localConfiguration?.uri ?: return null
        return item.mediaId.ifEmpty { uri.toString() }
    }

    /**
     * Analiza la canción actual si hace falta y no hay otro análisis andando.
     * Devuelve el id de la canción actual (o null si no se sabe todavía).
     */
    private fun check(player: Player): String? {
        val context = contextRef ?: return null
        val item = player.currentMediaItem ?: return null
        val uri = item.localConfiguration?.uri ?: return null
        val id = idOf(item) ?: return null
        if (wantedId != id) {
            wantedId = id
            currentReady = false
            _status.value = Status.ANALYZING
        }
        if (MusicHapticsSync.hasPattern(id)) {
            currentReady = true
            _status.value = Status.READY
            prefetchNext(player)
            return id
        }
        currentReady = false
        val durationMs = player.duration.takeIf { it != C.TIME_UNSET && it > 0 } ?: return id
        // Otro análisis andando: si es uno por adelantado, se corta solo (mira [currentReady]).
        if (runningId != null) return id
        // Streaming: el analizador lee solo la caché, así que espera a que la canción
        // termine de bajar en vez de analizar un pedazo.
        if (!LocalAudioSource.isLocal(uri) && !isCached(context, id) && !AudioCache.isFullyCached(uri)) {
            _status.value = Status.WAITING
            waitForDownload(id)
            return id
        }
        if (id == lastAttemptId && SystemClock.elapsedRealtime() - lastAttemptAt < RETRY_MS) return id

        _status.value = Status.ANALYZING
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

    /** Anota una vez por canción y vuelve a mirar cada [WAIT_MS] si ya bajó. */
    private fun waitForDownload(id: String) {
        if (waitingId != id) {
            waitingId = id
            Log.i(TAG, "$id: esperando que termine de bajar")
        }
        main.removeCallbacks(recheck)
        main.postDelayed(recheck, WAIT_MS)
    }

    private val recheck = Runnable { if (enabled) playerRef?.get()?.let { check(it) } }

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
        val current = wantedId == id

        if (bands == null) {
            Log.i(TAG, "$id: no se pudo leer el audio")
            if (current) _status.value = Status.FAILED
        } else {
            // Solo si sigue sonando: no pisar el patrón de la canción actual con uno viejo.
            if (current) applyBands(id, bands, complete)
            Log.i(
                TAG,
                "$id: ${if (fromCache) "de la caché" else "analizada"} en $tookMs ms · " +
                    "${bands.coveredMs / 1000} de ${durationMs / 1000} s",
            )
        }
        // Si mientras tanto cambió la canción, analizar la nueva; si no, empezar a vibrar.
        val player = playerRef?.get() ?: return
        if (!current) {
            check(player)
        } else if (enabled) {
            MusicHapticsSync.resync(context, player, check(player))
        }
        if (current && !complete) {
            main.postDelayed({ if (enabled) playerRef?.get()?.let { check(it) } }, RETRY_MS)
        }
    }

    // ---- Análisis por adelantado de la cola ----

    private val prefetchRecheck = Runnable { if (enabled) playerRef?.get()?.let { prefetchNext(it) } }

    /**
     * Analiza la próxima canción de la cola que todavía no lo esté, si ya bajó entera
     * (o es un archivo propio). De a una, y solo mientras la actual ya vibra: si cambiás
     * a una canción sin analizar, lo de adelanto se corta para atenderla primero.
     */
    private fun prefetchNext(player: Player) {
        val context = contextRef ?: return
        if (!enabled || runningId != null || !currentReady) return
        main.removeCallbacks(prefetchRecheck)

        val timeline = player.currentTimeline
        if (timeline.isEmpty) return
        var index = player.currentMediaItemIndex
        var waitingForDownload = false
        repeat(PREFETCH_AHEAD) {
            // El orden real de la cola, respetando el aleatorio.
            index = timeline.getNextWindowIndex(index, Player.REPEAT_MODE_OFF, player.shuffleModeEnabled)
            if (index == C.INDEX_UNSET) return@repeat
            val item = player.getMediaItemAt(index)
            val uri = item.localConfiguration?.uri ?: return@repeat
            val id = idOf(item) ?: return@repeat
            if (id in prefetched || id == wantedId) return@repeat
            if (isCached(context, id)) {
                prefetched += id
                return@repeat
            }
            if (!LocalAudioSource.isLocal(uri) && !AudioCache.isFullyCached(uri)) {
                waitingForDownload = true
                return@repeat
            }
            startPrefetch(context, player, id, uri)
            return
        }
        if (waitingForDownload) main.postDelayed(prefetchRecheck, PREFETCH_RETRY_MS)
    }

    private fun startPrefetch(context: Context, player: Player, id: String, uri: android.net.Uri) {
        runningId = id
        worker.execute {
            val started = SystemClock.elapsedRealtime()
            // Se corta si la que suena dejó de estar lista (salvo que justo sea esta).
            val bands = MusicHapticsAnalyzer.analyze(context, uri) { !currentReady && wantedId != id }
            val tookMs = SystemClock.elapsedRealtime() - started
            if (bands != null) writeCache(context, id, bands)
            main.post {
                runningId = null
                if (bands != null) prefetched += id
                Log.i(TAG, "$id: por adelantado ${if (bands != null) "en $tookMs ms" else "cortado o sin audio"}")
                // Si justo pasó a sonar esta, o la actual necesita análisis, atenderla ya.
                if (wantedId == id || !currentReady) check(player) else prefetchNext(player)
            }
        }
    }

    // ---- Caché en disco: versión, inicio, cantidad de bloques y los 8 rasgos. ----

    private fun cacheFile(context: Context, id: String): File {
        val digest = MessageDigest.getInstance("SHA-1").digest(id.toByteArray())
        val name = digest.joinToString("") { "%02x".format(it) }
        return File(File(context.cacheDir, CACHE_DIR), "$name.bin")
    }

    /** Si ya hay un análisis guardado de esta versión (lee solo el encabezado). */
    private fun isCached(context: Context, id: String): Boolean = runCatching {
        val file = cacheFile(context, id)
        file.exists() && DataInputStream(file.inputStream()).use { it.readInt() == CACHE_VERSION }
    }.getOrDefault(false)

    private fun readCache(context: Context, id: String): MusicHapticsAnalyzer.Bands? = runCatching {
        val file = cacheFile(context, id)
        if (!file.exists()) return null
        DataInputStream(file.inputStream().buffered()).use { input ->
            if (input.readInt() != CACHE_VERSION) return null
            val startMs = input.readLong()
            val blocks = input.readInt()
            // Mismo orden que [MusicHapticsAnalyzer.Bands.all].
            val a = List(8) { ByteArray(blocks).also { input.readFully(it) } }
            MusicHapticsAnalyzer.Bands(startMs, a[0], a[1], a[2], a[3], a[4], a[5], a[6], a[7])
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
                bands.all().forEach { out.write(it) }
            }
            temp.renameTo(file)
        }.onFailure { Log.w(TAG, "No se pudo guardar el análisis", it) }
    }
}
