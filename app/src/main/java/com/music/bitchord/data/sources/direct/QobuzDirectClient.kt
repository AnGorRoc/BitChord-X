package com.music.bitchord.data.sources.direct

import com.music.bitchord.data.model.Song
import com.music.bitchord.data.sources.ModuleSource
import com.music.bitchord.data.sources.SourceRegistry
import com.music.bitchord.data.sources.SourceStream
import com.music.bitchord.data.sources.StreamFormat
import com.music.bitchord.data.sources.StreamRequest
import kotlinx.serialization.json.JsonObject
import java.util.Locale
import kotlin.math.roundToInt

internal class QobuzDirectClient {

    fun verifyToken(token: String): Result<DirectAccountInfo> = runCatching {
        val cleaned = token.trim()
        require(cleaned.isNotEmpty()) { "Qobuz user token is required" }
        val resp = callApi("user/get", mapOf("app_id" to APP_ID), cleaned)
        require(resp.status in 200..299) { "Qobuz auth failed (HTTP ${resp.status})" }
        val me = DirectHttp.parseObject(resp.body) ?: error("Invalid response from Qobuz")
        val sub = me.obj("subscription")
        val params = me.obj("credential")?.obj("parameters")
        val plan = sub.str("offer")?.replaceFirstChar { it.uppercase() }
            ?: sub.str("label")
            ?: "Qobuz"
        val hires = params.boolVal("hires_streaming") == true ||
            params.boolVal("hires_purchases_streaming") == true
        val lossless = params.boolVal("lossless_streaming") == true
        val summary = when {
            hires -> "Hi-Res · Lossless"
            lossless -> "Lossless"
            else -> "MP3 320"
        }
        val name = me.str("display_name")?.takeIf { it.isNotBlank() }
            ?: me.str("login")?.takeIf { it.isNotBlank() }
            ?: "Qobuz"
        DirectAccountInfo(
            displayName = name,
            plan = plan,
            country = me.str("country_code") ?: "US",
            qualitySummary = summary,
        )
    }

    fun search(configId: String, query: String, token: String, limit: Int): List<Song> {
        val q = query.trim()
        if (q.isEmpty()) return emptyList()
        val resp = callApi(
            "track/search",
            mapOf(
                "query" to q,
                "limit" to limit.coerceIn(1, 25).toString(),
                "app_id" to APP_ID,
            ),
            token,
        )
        if (resp.status !in 200..299) return emptyList()
        val items = DirectHttp.parseObject(resp.body)?.obj("tracks")?.arr("items") ?: return emptyList()
        return items.mapNotNull { el ->
            val o = el.asObj() ?: return@mapNotNull null
            val id = o.longVal("id")?.toString() ?: o.str("id") ?: return@mapNotNull null
            val title = o.str("title")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val album = o.obj("album")
            val artist = o.obj("performer").str("name")
                ?: album?.obj("artist").str("name").orEmpty()
            val img = o.obj("image") ?: album?.obj("image")
            val cover = normalizeCover(img.str("large") ?: img.str("small") ?: img.str("thumbnail"))
            val bitDepth = o.longVal("maximum_bit_depth")?.toInt() ?: 16
            val hires = o.boolVal("hires") == true || o.boolVal("hires_streamable") == true || bitDepth >= 24
            val durSec = o.longVal("duration")?.toInt() ?: o.doubleVal("duration")?.roundToInt()
            Song(
                videoId = SourceRegistry.trackKey(configId, id),
                title = title,
                artist = artist,
                albumName = album?.str("title")?.takeIf { it.isNotBlank() },
                thumbnailUrl = cover,
                durationText = durSec?.let { "${it / 60}:${"%02d".format(Locale.ROOT, it % 60)}" },
                sourceQuality = ModuleSource.LOSSLESS,
                sourceHiRes = hires,
            )
        }
    }

    fun resolveStream(
        trackId: String,
        token: String,
        pickedQuality: String?,
        request: StreamRequest,
    ): SourceStream? {
        val ladder = when {
            request !is StreamRequest.Lossless -> listOf(5, 6)
            pickedQuality == "lossless" -> listOf(6, 5)
            else -> listOf(27, 7, 6, 5)
        }
        for (formatId in ladder) {
            val ts = System.currentTimeMillis() / 1000L
            val sig = DirectHttp.md5Hex("trackgetFileUrlformat_id${formatId}intentstreamtrack_id$trackId${ts}$APP_SECRET")
            val resp = callApi(
                "track/getFileUrl",
                mapOf(
                    "app_id" to APP_ID,
                    "request_ts" to ts.toString(),
                    "request_sig" to sig,
                    "track_id" to trackId,
                    "format_id" to formatId.toString(),
                    "intent" to "stream",
                ),
                token,
            )
            if (resp.status !in 200..299) {
                if (resp.status == 401 || resp.status == 429) return null
                continue
            }
            val body = DirectHttp.parseObject(resp.body) ?: continue
            val url = body.str("url")?.takeIf { it.isNotBlank() } ?: continue
            val bits = body.doubleVal("bit_depth")?.toInt()?.takeIf { it > 0 } ?: if (formatId == 6) 16 else 24
            val rawRate = body.doubleVal("sampling_rate")?.takeIf { it > 0.0 } ?: if (formatId == 6) 44.1 else 96.0
            val rate = if (rawRate < 1000.0) (rawRate * 1000.0).roundToInt() else rawRate.roundToInt()
            val isFlac = formatId != 5
            return SourceStream(
                url = url,
                format = if (isFlac) {
                    StreamFormat(
                        codec = "flac",
                        kbps = if (bits >= 24) 2400 else 900,
                        sampleRateHz = rate,
                        bitDepth = bits,
                    )
                } else {
                    StreamFormat(
                        codec = "mp3",
                        kbps = 320,
                    )
                },
                belowRequest = request is StreamRequest.Lossless && !isFlac,
            )
        }
        return null
    }

    private fun callApi(
        endpoint: String,
        params: Map<String, String>,
        token: String,
    ): DirectHttpResult {
        val query = params.entries.joinToString("&") { (k, v) -> "$k=${DirectHttp.urlEncode(v)}" }
        return DirectHttp.get(
            "$API/$endpoint?$query",
            mapOf(
                "X-User-Auth-Token" to token.trim(),
                "X-App-Id" to APP_ID,
                "Accept" to "application/json",
            ),
        )
    }

    private fun normalizeCover(raw: String?): String? {
        val s = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return when {
            s.startsWith("//") -> "https:$s"
            s.startsWith("http://", ignoreCase = true) -> "https://" + s.removePrefix("http://")
            else -> s
        }
    }

    companion object {
        private const val API = "https://www.qobuz.com/api.json/0.2"
        private const val APP_ID = "798273057"
        private const val APP_SECRET = "abb21364945c0583309667d13ca3d93a"
    }
}
