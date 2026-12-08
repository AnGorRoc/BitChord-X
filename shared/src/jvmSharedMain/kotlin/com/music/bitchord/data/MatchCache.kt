package com.music.bitchord.data

import com.music.bitchord.data.listentogether.PartyServers
import com.music.bitchord.data.model.Song
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import kotlinx.serialization.json.JsonArray
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import java.io.File
import java.util.Locale

/**
 * What the other services' songs turned out to be on YouTube Music, kept so the same question is
 * never asked of the provider twice.
 *
 * Importing a Spotify or Apple Music playlist means one search per track, and a song that is on a
 * hundred playlists is searched a hundred times. The answer — "this title by this artist is that
 * video" — does not change from one import to the next, so it is filed here, on disk as well as in
 * memory, and the next import reads it back instead of asking again.
 *
 * Without [init] it works in memory only.
 */
object MatchCache {

    private const val FILE_NAME = "matches.json"
    private const val MAX_ENTRIES = 20_000
    private const val SAVE_DELAY_MS = 1_500L

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    @Volatile
    private var file: File? = null

    private val entries = object : LinkedHashMap<String, Song>(256, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Song>?): Boolean = size > MAX_ENTRIES
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val writer = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))
    private var pendingSave: Job? = null

    /** Opens the folder the matches are kept in and reads back what an earlier run filed. */
    fun init(dir: File) {
        dir.mkdirs()
        val target = File(dir, FILE_NAME)
        file = target
        runCatching {
            if (!target.isFile) return@runCatching
            val root = json.parseToJsonElement(target.readText()).jsonObject
            synchronized(entries) {
                root.forEach { (key, value) -> decode(value as? JsonObject)?.let { entries[key] = it } }
            }
        }
    }

    /** The key a track is filed under: what the other service calls it, which is all that is known. */
    fun key(title: String, artist: String, language: String? = null): String =
        listOf(title, artist, language.orEmpty()).joinToString("|") { it.trim().lowercase(Locale.ROOT) }

    fun get(key: String): Song? = synchronized(entries) { entries[key] }

    fun put(key: String, song: Song) {
        synchronized(entries) { entries[key] = song }
        scheduleSave()
    }

    // ---- The server's copy -------------------------------------------------

    private const val REMOTE_BATCH = 200
    private const val REMOTE_RETRY_MS = 5L * 60 * 1000
    private val jsonType = "application/json".toMediaType()

    @Volatile
    private var serverUrl: String? = null

    /** Whether the server lists "matches" in its /api/info; null until asked, and again after a failure. */
    @Volatile
    private var serverTakesMatches: Boolean? = null

    @Volatile
    private var askedAtMs = 0L

    /**
     * Names the server whose shared copy of the matches is read and added to. Without it the cache is
     * the device's alone. A server that does not list "matches" (the original one, say) is left out.
     */
    fun useServer(baseUrl: String?) {
        serverUrl = baseUrl?.trim()?.trimEnd('/')?.takeIf { it.isNotEmpty() }
        serverTakesMatches = null
    }

    private fun serverReady(): String? {
        val base = serverUrl ?: return null
        when (serverTakesMatches) {
            true -> return base
            false -> return null
            null -> Unit
        }
        if (System.currentTimeMillis() - askedAtMs < REMOTE_RETRY_MS) return null
        askedAtMs = System.currentTimeMillis()
        val listed = runCatching {
            val call = Http.client.newCall(Request.Builder().url("$base/api/info").get().build())
            call.timeout().timeout(8, TimeUnit.SECONDS)
            call.execute().use { response ->
                // A 404 is the original server: it will not take them. Anything else is not an answer.
                when {
                    response.isSuccessful -> "matches" in PartyServers.parseFeatures(response.body.string())
                    response.code == 404 -> false
                    else -> null
                }
            }
        }.getOrNull()
        serverTakesMatches = listed
        return if (listed == true) base else null
    }

    /**
     * Asks the server which of [keys] it already knows and files the answers here, so the importer's
     * next [get] finds them. Blocking; call off the main thread. Silent when there is no server.
     */
    fun pullKnown(keys: Collection<String>) {
        val base = serverReady() ?: return
        val missing = keys.filter { get(it) == null }.distinct()
        for (batch in missing.chunked(REMOTE_BATCH)) {
            val answer = runCatching {
                val body = buildJsonObject { put("keys", JsonArray(batch.map(::JsonPrimitive))) }.toString()
                val request = Request.Builder().url("$base/api/matches/lookup").post(body.toRequestBody(jsonType)).build()
                val call = Http.client.newCall(request)
                call.timeout().timeout(15, TimeUnit.SECONDS)
                call.execute().use { if (it.isSuccessful) it.body.string() else null }
            }.getOrNull() ?: return
            runCatching {
                json.parseToJsonElement(answer).jsonObject["matches"]?.jsonObject?.forEach { (key, value) ->
                    decode(value as? JsonObject)?.let { song -> synchronized(entries) { entries[key] = song } }
                }
            }
        }
        scheduleSave()
    }

    /** Offers the server what this device matched itself. Blocking; best effort. */
    fun pushLearned(learned: Map<String, Song>) {
        val base = serverReady() ?: return
        for (batch in learned.entries.chunked(REMOTE_BATCH)) {
            runCatching {
                val body = buildJsonObject {
                    put("entries", buildJsonObject { batch.forEach { (key, song) -> put(key, encode(song)) } })
                }.toString()
                val request = Request.Builder().url("$base/api/matches").post(body.toRequestBody(jsonType)).build()
                val call = Http.client.newCall(request)
                call.timeout().timeout(15, TimeUnit.SECONDS)
                call.execute().close()
            }
        }
    }

    /** How many matches are kept, and roughly what they weigh on disk. */
    fun stats(): Pair<Int, Long> = synchronized(entries) { entries.size } to (file?.takeIf { it.isFile }?.length() ?: 0L)

    fun clear() {
        synchronized(entries) { entries.clear() }
        pendingSave?.cancel()
        runCatching { file?.delete() }
    }

    private fun scheduleSave() {
        val target = file ?: return
        pendingSave?.cancel()
        pendingSave = writer.launch {
            delay(SAVE_DELAY_MS)
            val snapshot = synchronized(entries) { entries.toMap() }
            val root = buildJsonObject { snapshot.forEach { (key, song) -> put(key, encode(song)) } }
            runCatching { target.writeText(root.toString()) }
        }
    }

    private fun encode(song: Song): JsonObject = buildJsonObject {
        put("v", song.videoId)
        put("t", song.title)
        put("a", song.artist)
        song.thumbnailUrl?.let { put("i", it) }
        song.durationText?.let { put("d", it) }
        song.artistId?.let { put("ai", it) }
        song.albumId?.let { put("al", it) }
        song.albumName?.let { put("an", it) }
    }

    private fun decode(o: JsonObject?): Song? {
        o ?: return null
        fun str(name: String) = (o[name] as? JsonPrimitive)?.contentOrNull
        return Song(
            videoId = str("v") ?: return null,
            title = str("t") ?: return null,
            artist = str("a") ?: return null,
            thumbnailUrl = str("i"),
            durationText = str("d"),
            artistId = str("ai"),
            albumId = str("al"),
            albumName = str("an"),
        )
    }
}
