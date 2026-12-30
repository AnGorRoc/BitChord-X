package com.music.bitchord.data.sources.direct

import android.util.Base64
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.sources.ModuleSource
import com.music.bitchord.data.sources.SourceRegistry
import com.music.bitchord.data.sources.SourceStream
import com.music.bitchord.data.sources.StreamFormat
import com.music.bitchord.data.sources.StreamRequest
import java.util.Locale

internal data class TidalDeviceLogin(
    val deviceCode: String,
    val userCode: String,
    val verificationUri: String,
    val link: String,
    val expiresInSec: Long,
    val intervalSec: Long,
)

internal sealed interface TidalDevicePoll {
    data object Pending : TidalDevicePoll
    data object SlowDown : TidalDevicePoll
    data object Expired : TidalDevicePoll
    data object Denied : TidalDevicePoll
    data class Ok(val refreshToken: String) : TidalDevicePoll
    data class Failed(val message: String) : TidalDevicePoll
}

internal class TidalDirectClient {
    private data class Session(
        val refreshToken: String,
        val cdAccessToken: String,
        val hiresAccessToken: String,
        val country: String,
    )

    private val lock = Any()
    private var cachedSession: Session? = null

    fun beginDevice(): Result<TidalDeviceLogin> = runCatching {
        val body = form("client_id" to CD_ID, "scope" to DEVICE_SCOPE)
        val resp = DirectHttp.post(
            "$AUTH/device_authorization",
            body.toByteArray(Charsets.UTF_8),
            FORM,
            mapOf("Accept" to "application/json"),
        )
        require(resp.status in 200..299) { "Tidal device auth HTTP ${resp.status}" }
        val json = DirectHttp.parseObject(resp.body) ?: error("Invalid Tidal response")
        val deviceCode = json.str("deviceCode") ?: error("Missing deviceCode")
        val userCode = json.str("userCode") ?: error("Missing userCode")
        val verifyUri = json.str("verificationUri") ?: "link.tidal.com"
        val complete = json.str("verificationUriComplete")
            ?.let { if (it.startsWith("http", ignoreCase = true)) it else "https://$it" }
        val link = complete ?: if (verifyUri.startsWith("http", ignoreCase = true)) verifyUri else "https://$verifyUri"
        TidalDeviceLogin(
            deviceCode = deviceCode,
            userCode = userCode,
            verificationUri = verifyUri,
            link = link,
            expiresInSec = (json.longVal("expiresIn") ?: 300L).coerceAtLeast(30L),
            intervalSec = (json.longVal("interval") ?: 5L).coerceAtLeast(1L),
        )
    }

    fun pollDevice(deviceCode: String): TidalDevicePoll {
        val body = form(
            "client_id" to CD_ID,
            "device_code" to deviceCode,
            "grant_type" to DEVICE_GRANT,
            "scope" to DEVICE_SCOPE,
        )
        val resp = DirectHttp.post(
            "$AUTH/token",
            body.toByteArray(Charsets.UTF_8),
            FORM,
            mapOf(
                "Authorization" to "Basic ${basic(CD_ID, CD_SECRET)}",
                "Accept" to "application/json",
            ),
        )
        val json = DirectHttp.parseObject(resp.body)
        if (resp.status in 200..299) {
            val refresh = json.str("refresh_token")?.takeIf { it.isNotBlank() }
            return if (refresh != null) TidalDevicePoll.Ok(refresh) else TidalDevicePoll.Failed("Missing refresh token")
        }
        return when (val err = json.str("error").orEmpty()) {
            "authorization_pending" -> TidalDevicePoll.Pending
            "slow_down" -> TidalDevicePoll.SlowDown
            "expired_token" -> TidalDevicePoll.Expired
            "access_denied" -> TidalDevicePoll.Denied
            else -> TidalDevicePoll.Failed(err.ifBlank { "HTTP ${resp.status}" })
        }
    }

    fun verifyRefreshToken(refreshToken: String): Result<DirectAccountInfo> = runCatching {
        val session = ensureSession(refreshToken, force = true)
        DirectAccountInfo(
            displayName = "Tidal",
            plan = "Tidal (${session.country})",
            country = session.country,
            qualitySummary = "Hi-Res · Lossless · Dolby Atmos",
        )
    }

    fun search(configId: String, query: String, refreshToken: String, limit: Int): List<Song> {
        val q = query.trim()
        if (q.isEmpty()) return emptyList()
        var active = ensureSession(refreshToken)
        val url = "https://api.tidal.com/v1/search/tracks?query=${DirectHttp.urlEncode(q)}" +
            "&limit=${limit.coerceIn(1, 25)}&countryCode=${DirectHttp.urlEncode(active.country)}"
        var resp = DirectHttp.get(
            url,
            mapOf("Authorization" to "Bearer ${active.cdAccessToken}", "Accept" to "application/json"),
        )
        if (resp.status == 401) {
            active = ensureSession(refreshToken, force = true)
            resp = DirectHttp.get(
                url,
                mapOf("Authorization" to "Bearer ${active.cdAccessToken}", "Accept" to "application/json"),
            )
        }
        if (resp.status !in 200..299) return emptyList()
        val items = DirectHttp.parseObject(resp.body)?.arr("items") ?: return emptyList()
        return items.mapNotNull { el ->
            val o = el.asObj() ?: return@mapNotNull null
            val id = o.longVal("id")?.toString() ?: o.str("id") ?: return@mapNotNull null
            val title = o.str("title")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val artists = o.arr("artists")
                ?.mapNotNull { it.asObj()?.str("name")?.takeIf { n -> n.isNotBlank() } }
                ?.joinToString(", ")
                .orEmpty()
                .ifBlank { o.obj("artist").str("name").orEmpty() }
            val album = o.obj("album")
            val coverId = album.str("cover")
            val coverUrl = coverId?.replace('-', '/')?.let { "https://resources.tidal.com/images/$it/640x640.jpg" }
            val rawQuality = o.str("audioQuality")?.uppercase().orEmpty()
            val modes = o.arr("audioModes")?.mapNotNull { it.toString().trim('"').uppercase() }.orEmpty()
            val isAtmos = "DOLBY_ATMOS" in modes || rawQuality == "DOLBY_ATMOS"
            val isHiRes = rawQuality.contains("HI_RES") || "HIRES_LOSSLESS" in modes
            val durSec = o.longVal("duration")?.toInt()
            Song(
                videoId = SourceRegistry.trackKey(configId, id),
                title = title,
                artist = artists,
                albumName = album.str("title")?.takeIf { it.isNotBlank() },
                thumbnailUrl = coverUrl,
                durationText = durSec?.let { "${it / 60}:${"%02d".format(Locale.ROOT, it % 60)}" },
                sourceQuality = when {
                    isAtmos -> ModuleSource.DOLBY
                    isHiRes || rawQuality.contains("LOSSLESS") -> ModuleSource.LOSSLESS
                    else -> ModuleSource.HIGH
                },
                sourceHiRes = !isAtmos && isHiRes,
            )
        }
    }

    fun resolveStream(
        trackId: String,
        refreshToken: String,
        pickedQuality: String?,
        request: StreamRequest,
    ): SourceStream? {
        val active = ensureSession(refreshToken)
        val qualities = when {
            request !is StreamRequest.Lossless -> listOf("HIGH", "LOW")
            pickedQuality == "lossless" -> listOf("LOSSLESS", "HIGH")
            pickedQuality == "high" -> listOf("HIGH", "LOW")
            pickedQuality == "low" -> listOf("LOW")
            else -> listOf("HI_RES_LOSSLESS", "LOSSLESS", "HIGH")
        }
        for (q in qualities) {
            val token = if (q == "HI_RES_LOSSLESS") active.hiresAccessToken else active.cdAccessToken
            val url = "https://api.tidal.com/v1/tracks/$trackId/playbackinfopostpaywall" +
                "?audioquality=$q&playbackmode=STREAM&assetpresentation=FULL"
            var resp = DirectHttp.get(
                url,
                mapOf("Authorization" to "Bearer $token", "Accept" to "application/json"),
            )
            if (resp.status == 401) {
                val refreshed = ensureSession(refreshToken, force = true)
                val newToken = if (q == "HI_RES_LOSSLESS") refreshed.hiresAccessToken else refreshed.cdAccessToken
                resp = DirectHttp.get(
                    url,
                    mapOf("Authorization" to "Bearer $newToken", "Accept" to "application/json"),
                )
            }
            if (resp.status !in 200..299) continue
            val body = DirectHttp.parseObject(resp.body) ?: continue
            val mime = body.str("manifestMimeType").orEmpty()
            val manifestB64 = body.str("manifest")?.takeIf { it.isNotBlank() } ?: continue
            val bitDepth = body.longVal("bitDepth")?.toInt()
            val sampleRate = body.longVal("sampleRate")?.toInt()

            if (mime.contains("dash+xml", ignoreCase = true)) {
                val dataUri = "data:application/dash+xml;base64,$manifestB64"
                val isFlac = q.contains("LOSSLESS")
                return SourceStream(
                    url = dataUri,
                    format = StreamFormat(
                        codec = if (isFlac) "flac" else "aac",
                        kbps = if (q == "HI_RES_LOSSLESS") 2400 else 900,
                        sampleRateHz = sampleRate ?: 44100,
                        bitDepth = bitDepth ?: if (q == "HI_RES_LOSSLESS") 24 else 16,
                    ),
                    belowRequest = request is StreamRequest.Lossless && !isFlac,
                )
            }
            val decoded = runCatching {
                String(Base64.decode(manifestB64, Base64.DEFAULT), Charsets.UTF_8)
            }.getOrNull() ?: continue
            val manifestJson = DirectHttp.parseObject(decoded) ?: continue
            val streamUrl = manifestJson.arr("urls")?.firstOrNull()
                ?.toString()?.trim('"')?.takeIf { it.isNotBlank() } ?: continue
            val codecs = manifestJson.str("codecs").orEmpty().lowercase()
            val isFlac = codecs.contains("flac")
            return SourceStream(
                url = streamUrl,
                format = StreamFormat(
                    codec = if (isFlac) "flac" else "aac",
                    kbps = if (isFlac) 900 else 320,
                    sampleRateHz = sampleRate ?: 44100,
                    bitDepth = bitDepth ?: if (isFlac) 16 else null,
                ),
                belowRequest = request is StreamRequest.Lossless && !isFlac,
            )
        }
        return null
    }

    private fun ensureSession(refreshToken: String, force: Boolean = false): Session = synchronized(lock) {
        val cleaned = refreshToken.trim()
        require(cleaned.isNotEmpty()) { "Tidal refresh token is missing" }
        if (!force) {
            val cur = cachedSession
            if (cur != null && cur.refreshToken == cleaned) return cur
        }
        val cd = exchange(cleaned, CD_ID, CD_SECRET) ?: error("Tidal refresh token rejected")
        val hires = exchange(cleaned, HIRES_ID, HIRES_SECRET) ?: cd
        val sessResp = DirectHttp.get(
            SESSIONS_URL,
            mapOf("Authorization" to "Bearer $cd", "Accept" to "application/json"),
        )
        check(sessResp.status in 200..299) { "Tidal session HTTP ${sessResp.status}" }
        val country = DirectHttp.parseObject(sessResp.body)?.str("countryCode") ?: "US"
        val opened = Session(cleaned, cd, hires, country)
        cachedSession = opened
        opened
    }

    private fun exchange(refreshToken: String, id: String, secret: String): String? {
        val body = form(
            "client_id" to id,
            "refresh_token" to refreshToken,
            "grant_type" to "refresh_token",
            "scope" to REFRESH_SCOPE,
        )
        val resp = DirectHttp.post(
            "$AUTH/token",
            body.toByteArray(Charsets.UTF_8),
            FORM,
            mapOf(
                "Authorization" to "Basic ${basic(id, secret)}",
                "Accept" to "application/json",
            ),
        )
        if (resp.status !in 200..299) return null
        return DirectHttp.parseObject(resp.body)?.str("access_token")?.takeIf { it.isNotBlank() }
    }

    private fun basic(id: String, secret: String): String =
        Base64.encodeToString("$id:$secret".toByteArray(Charsets.UTF_8), Base64.NO_WRAP)

    private fun form(vararg pairs: Pair<String, String>): String =
        pairs.joinToString("&") { (k, v) -> "${DirectHttp.urlEncode(k)}=${DirectHttp.urlEncode(v)}" }

    companion object {
        private const val HIRES_ID = "fX2JxdmntZWK0ixT"
        private const val HIRES_SECRET = "1Nn9AfDAjxrgJFJbKNWLeAyKGVGmINuXPPLHVXAvxAg="
        private const val CD_ID = "4N3n6Q1x95LL5K7p"
        private const val CD_SECRET = "oKOXfJW371cX6xaZ0PyhgGNBdNLlBZd4AKKYougMjik="
        private const val AUTH = "https://auth.tidal.com/v1/oauth2"
        private const val DEVICE_GRANT = "urn:ietf:params:oauth:grant-type:device_code"
        private const val SESSIONS_URL = "https://api.tidal.com/v1/sessions"
        private const val FORM = "application/x-www-form-urlencoded"
        private const val DEVICE_SCOPE = "r_usr w_usr w_sub"
        private const val REFRESH_SCOPE = "r_usr+w_usr+w_sub"
    }
}
