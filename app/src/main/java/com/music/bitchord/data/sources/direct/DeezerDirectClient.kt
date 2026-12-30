package com.music.bitchord.data.sources.direct

import android.net.Uri
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.sources.ModuleSource
import com.music.bitchord.data.sources.SourceRegistry
import com.music.bitchord.data.sources.SourceStream
import com.music.bitchord.data.sources.StreamFormat
import com.music.bitchord.data.sources.StreamRequest
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.util.Locale

internal class DeezerDirectClient {
    private data class Session(
        val arl: String,
        val sid: String,
        val apiToken: String,
        val licenseToken: String,
        val lossyOk: Boolean,
        val losslessOk: Boolean,
    )

    private val lock = Any()
    private var cachedSession: Session? = null

    fun verifyArl(arl: String): Result<DirectAccountInfo> = runCatching {
        val cleaned = arl.trim()
        require(cleaned.isNotEmpty()) { "ARL is required" }
        val resp = DirectHttp.post(
            "$GW_LIGHT?method=deezer.getUserData&input=3&api_version=1.0&api_token=",
            "{}".toByteArray(Charsets.UTF_8),
            "application/json",
            mapOf(
                "User-Agent" to USER_AGENT,
                "Cookie" to "arl=$cleaned",
            ),
        )
        require(resp.status in 200..299) { "Deezer HTTP ${resp.status}" }
        val root = DirectHttp.parseObject(resp.body) ?: error("Invalid response from Deezer")
        val results = root.obj("results") ?: error("Invalid Deezer session")
        val user = results.obj("USER") ?: error("Invalid Deezer ARL")
        val userId = user.longVal("USER_ID") ?: 0L
        require(userId > 0L) { "Invalid or expired Deezer ARL" }
        val options = user.obj("OPTIONS")
        val lossless = options.boolVal("web_lossless") == true ||
            options.boolVal("mobile_lossless") == true
        val hq = options.boolVal("web_hq") == true ||
            options.boolVal("mobile_hq") == true
        val plan = when {
            lossless -> "HiFi (FLAC)"
            hq -> "Premium (MP3 320)"
            else -> "Free (MP3 128)"
        }
        val name = user.str("BLOG_NAME")?.takeIf { it.isNotBlank() } ?: "Deezer"
        val country = results.str("COUNTRY") ?: "US"
        DirectAccountInfo(
            displayName = name,
            plan = plan,
            country = country,
            qualitySummary = plan,
        )
    }

    fun search(configId: String, query: String, arl: String, limit: Int): List<Song> {
        val q = query.trim()
        if (q.isEmpty()) return emptyList()
        ensureSession(arl)
        val url = "$SEARCH_URL?q=${DirectHttp.urlEncode(q)}&limit=${limit.coerceIn(1, 25)}"
        val resp = DirectHttp.get(url, mapOf("User-Agent" to USER_AGENT, "Accept" to "application/json"))
        if (resp.status !in 200..299) return emptyList()
        val root = DirectHttp.parseObject(resp.body) ?: return emptyList()
        val data = root.arr("data") ?: return emptyList()
        return data.mapNotNull { el ->
            val o = el.asObj() ?: return@mapNotNull null
            val id = o.longVal("id")?.toString() ?: o.str("id") ?: return@mapNotNull null
            val title = o.str("title")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val artist = o.obj("artist").str("name").orEmpty()
            val album = o.obj("album").str("title")
            val cover = o.obj("album").str("cover_xl")
                ?: o.obj("album").str("cover_big")
                ?: o.obj("album").str("cover_medium")
            val durSec = o.longVal("duration")?.toInt()
            Song(
                videoId = SourceRegistry.trackKey(configId, id),
                title = title,
                artist = artist,
                albumName = album?.takeIf { it.isNotBlank() },
                thumbnailUrl = cover,
                durationText = durSec?.let { "${it / 60}:${"%02d".format(Locale.ROOT, it % 60)}" },
                sourceQuality = ModuleSource.LOSSLESS,
                sourceHiRes = false,
            )
        }
    }

    fun resolveStream(
        trackId: String,
        arl: String,
        pickedQuality: String?,
        request: StreamRequest,
    ): SourceStream? {
        val session = ensureSession(arl)
        val trackData = fetchTrackData(session, trackId) ?: return null
        val token = trackData.str("TRACK_TOKEN")?.takeIf { it.isNotBlank() } ?: return null
        val durationSec = trackData.longVal("DURATION")?.toInt()
        val ladder = buildLadder(pickedQuality, request, session)
        val picked = requestMediaUrl(session.licenseToken, token, ladder) ?: return null
        val formatName = picked.first
        val cdnUrl = picked.second
        if (cdnUrl.contains("/preview") || cdnUrl.contains("cdns-preview")) return null

        val isFlac = formatName.equals("FLAC", ignoreCase = true)
        val streamUri = Uri.Builder()
            .scheme(SCHEME)
            .authority("stream")
            .appendQueryParameter("u", cdnUrl)
            .appendQueryParameter("t", trackId)
            .appendQueryParameter("m", if (isFlac) "audio/flac" else "audio/mpeg")
            .build()
            .toString()

        val format = when {
            isFlac -> StreamFormat(
                codec = "flac",
                kbps = 900,
                sampleRateHz = 44100,
                bitDepth = 16,
            )
            formatName == "MP3_320" -> StreamFormat(
                codec = "mp3",
                kbps = 320,
            )
            else -> StreamFormat(
                codec = "mp3",
                kbps = 128,
            )
        }
        return SourceStream(
            url = streamUri,
            format = format,
            durationSec = durationSec,
            belowRequest = request is StreamRequest.Lossless && !isFlac,
        )
    }

    private fun buildLadder(
        pickedQuality: String?,
        request: StreamRequest,
        session: Session,
    ): List<String> {
        val wantsLossless = request is StreamRequest.Lossless &&
            (pickedQuality == null || pickedQuality == "lossless")
        val maxKbps = (request as? StreamRequest.Capped)?.maxKbps ?: Int.MAX_VALUE
        val ladder = ArrayList<String>(4)
        if (wantsLossless && session.losslessOk) {
            ladder += "FLAC"
        }
        if (maxKbps >= 320 && (pickedQuality != "low")) {
            ladder += "MP3_320"
        }
        ladder += "MP3_128"
        ladder += "MP3_MISC"
        return ladder.distinct()
    }

    private fun ensureSession(arl: String, force: Boolean = false): Session = synchronized(lock) {
        val cleaned = arl.trim()
        if (!force) {
            val cur = cachedSession
            if (cur != null && cur.arl == cleaned) return cur
        }
        val resp = DirectHttp.post(
            "$GW_LIGHT?method=deezer.getUserData&input=3&api_version=1.0&api_token=",
            "{}".toByteArray(Charsets.UTF_8),
            "application/json",
            mapOf("User-Agent" to USER_AGENT, "Cookie" to "arl=$cleaned"),
        )
        check(resp.status in 200..299) { "Deezer auth HTTP ${resp.status}" }
        val sid = resp.headers.entries
            .firstOrNull { it.key.equals("set-cookie", ignoreCase = true) }
            ?.value
            ?.firstNotNullOfOrNull { c ->
                Regex("sid=([^;]+)").find(c)?.groupValues?.getOrNull(1)
            }.orEmpty()
        val results = DirectHttp.parseObject(resp.body)?.obj("results")
            ?: error("Deezer session missing results")
        val user = results.obj("USER") ?: error("Deezer session missing user")
        check((user.longVal("USER_ID") ?: 0L) > 0L) { "Deezer ARL invalid or expired" }
        val options = user.obj("OPTIONS")
        val apiToken = results.str("checkForm").orEmpty()
        val licenseToken = options.str("license_token").orEmpty()
        check(apiToken.isNotEmpty() && licenseToken.isNotEmpty()) { "Deezer tokens missing" }
        val opened = Session(
            arl = cleaned,
            sid = sid,
            apiToken = apiToken,
            licenseToken = licenseToken,
            lossyOk = options.boolVal("web_hq") == true || options.boolVal("mobile_hq") == true,
            losslessOk = options.boolVal("web_lossless") == true || options.boolVal("mobile_lossless") == true,
        )
        cachedSession = opened
        opened
    }

    private fun fetchTrackData(session: Session, trackId: String): JsonObject? {
        val cookie = buildString {
            append("arl=").append(session.arl)
            if (session.sid.isNotEmpty()) append("; sid=").append(session.sid)
        }
        val payload = """{"sng_id":"$trackId"}"""
        val resp = DirectHttp.post(
            "$GW_LIGHT?method=song.getData&input=3&api_version=1.0&api_token=${session.apiToken}",
            payload.toByteArray(Charsets.UTF_8),
            "application/json",
            mapOf("User-Agent" to USER_AGENT, "Cookie" to cookie),
        )
        if (resp.status !in 200..299) return null
        return DirectHttp.parseObject(resp.body)?.obj("results")
    }

    private fun requestMediaUrl(
        licenseToken: String,
        trackToken: String,
        formats: List<String>,
    ): Pair<String, String>? {
        val payload = buildJsonObject {
            put("license_token", licenseToken)
            put("media", buildJsonArray {
                add(buildJsonObject {
                    put("type", "FULL")
                    put("formats", buildJsonArray {
                        formats.forEach { f ->
                            add(buildJsonObject {
                                put("cipher", "BF_CBC_STRIPE")
                                put("format", f)
                            })
                        }
                    })
                })
            })
            put("track_tokens", buildJsonArray { add(JsonPrimitive(trackToken)) })
        }.toString()
        val resp = DirectHttp.post(
            MEDIA_URL,
            payload.toByteArray(Charsets.UTF_8),
            "application/json",
            mapOf("User-Agent" to USER_AGENT),
        )
        if (resp.status !in 200..299) return null
        val data = DirectHttp.parseObject(resp.body)?.arr("data")?.firstOrNull()?.asObj() ?: return null
        val media = data.arr("media")?.firstOrNull()?.asObj() ?: return null
        val format = media.str("format") ?: return null
        val sourceUrl = media.arr("sources")?.firstOrNull()?.asObj()?.str("url") ?: return null
        return format to sourceUrl
    }

    companion object {
        const val SCHEME = "bitchord-deezer"
        private const val USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Safari/537.36"
        private const val GW_LIGHT = "https://www.deezer.com/ajax/gw-light.php"
        private const val MEDIA_URL = "https://media.deezer.com/v1/get_url"
        private const val SEARCH_URL = "https://api.deezer.com/search"
    }
}
