package com.music.bitchord.playback

import com.music.bitchord.data.Http
import com.music.bitchord.data.TrackLog
import com.music.bitchord.data.model.SPOTIFY_PENDING_PREFIX
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.spotify.SpotifyImporter
import com.music.bitchord.data.spotify.SpotifyTrack
import com.music.bitchord.data.tidal.TidalApi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Request
import java.util.Locale
import java.util.concurrent.TimeUnit

/** Prefix for transient detail pages opened from an external playlist link. */
const val EXTERNAL_PLAYLIST_PREFIX = "ext:playlist:"

enum class ExternalPlaylistProvider(val slug: String, val displayName: String) {
    SPOTIFY("spotify", "Spotify"),
    APPLE_MUSIC("apple", "Apple Music"),
    DEEZER("deezer", "Deezer"),
    TIDAL("tidal", "Tidal"),
    SOUNDCLOUD("soundcloud", "SoundCloud"),
}

/** Identifies a playlist on an external streaming service. */
data class ExternalPlaylistRef(
    val provider: ExternalPlaylistProvider,
    val id: String,
    val url: String,
    val storefront: String? = null,
) {
    val browseId: String
        get() = "$EXTERNAL_PLAYLIST_PREFIX${provider.slug}:$id"
}

/** A single track extracted from an external playlist before YouTube Music matching. */
data class ExternalPlaylistTrack(
    val id: String,
    val title: String,
    val artist: String,
    val album: String? = null,
    val durationMs: Int = 0,
    val imageUrl: String? = null,
) {
    fun toSpotifyTrack(): SpotifyTrack = SpotifyTrack(
        id = id,
        title = title,
        artist = artist,
        album = album,
        durationMs = durationMs,
        imageUrl = imageUrl,
    )

    fun asPendingSong(): Song = Song(
        videoId = SPOTIFY_PENDING_PREFIX + id,
        title = title,
        artist = artist,
        thumbnailUrl = imageUrl,
        durationText = durationMs.takeIf { it > 0 }?.let { ms ->
            "%d:%02d".format(ms / 60_000, (ms / 1_000) % 60)
        },
        albumName = album,
    )
}

/** A fetched external playlist ready to be displayed and matched in BitChord. */
data class ExternalPlaylistData(
    val ref: ExternalPlaylistRef,
    val title: String,
    val creator: String?,
    val coverUrl: String?,
    val tracks: List<ExternalPlaylistTrack>,
)

/**
 * Recognizes and fetches public playlists from Spotify, Apple Music, Deezer,
 * Tidal, and SoundCloud so shared playlist links open directly as playable
 * playlist pages in BitChord.
 */
object ExternalPlaylist {

    private const val TAG = "ExternalPlaylist"
    private const val CALL_TIMEOUT_S = 10L
    private const val MAX_PAGES = 10
    private const val TIDAL_EMBED_TOKEN = "vNVdglQOjFJJGG2U"
    private const val BROWSER_UA =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"

    private val SPOTIFY_ID = Regex("""[A-Za-z0-9]{22}""")
    private val APPLE_PLAYLIST_ID = Regex("""pl\.[A-Za-z0-9-]+""")
    private val STOREFRONT = Regex("""[a-z]{2}""")
    private val TIDAL_UUID = Regex("""[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}""")

    private val SHORT_LINK_HOSTS = setOf(
        "spotify.link",
        "spotify.app.link",
        "deezer.page.link",
        "link.deezer.com",
        "on.soundcloud.com",
    )

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    /**
     * Platform hook for Apple Music catalog playlist fetching (wired on Android
     * to [com.music.bitchord.data.apple.ApplePlaylistImporter]).
     */
    @Volatile
    var appleFetcher: (suspend (storefront: String, id: String) -> ExternalPlaylistData?)? = null

    /**
     * Platform hook for private Spotify playlist fallback when signed in.
     */
    @Volatile
    var spotifyFallbackFetcher: (suspend (playlistId: String) -> ExternalPlaylistData?)? = null

    private val redirectClient by lazy {
        Http.client.newBuilder()
            .followRedirects(false)
            .followSslRedirects(false)
            .callTimeout(CALL_TIMEOUT_S, TimeUnit.SECONDS)
            .build()
    }

    private val apiClient by lazy {
        Http.client.newBuilder()
            .callTimeout(CALL_TIMEOUT_S, TimeUnit.SECONDS)
            .build()
    }

    private val deezerFetcher by lazy {
        PageFetcher(
            client = redirectClient,
            allows = { it.isHttps && it.host == "api.deezer.com" },
            maxRedirects = 0,
        )
    }

    private val soundCloudPageFetcher by lazy {
        PageFetcher(
            client = redirectClient,
            allows = ExternalLink::isAllowed,
            maxBytes = 2L * 1024 * 1024,
        )
    }

    /** True when [rawUrl] is a short-link domain that may redirect to a playlist. */
    fun isShortLink(rawUrl: String): Boolean {
        val url = ExternalLink.allowedUrl(rawUrl.trim()) ?: return false
        return url.host.lowercase().removePrefix("www.") in SHORT_LINK_HOSTS
    }

    /**
     * Parses a direct playlist URL (or `spotify:playlist:` URI) into an
     * [ExternalPlaylistRef], or returns null if [rawUrl] does not directly
     * point at a supported playlist.
     */
    fun parseRef(rawUrl: String): ExternalPlaylistRef? {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return null

        // spotify:playlist:<22-char-id>
        if (trimmed.startsWith("spotify:playlist:", ignoreCase = true)) {
            val id = trimmed.substringAfter("spotify:playlist:").substringBefore("?").substringBefore("/")
            if (SPOTIFY_ID.matches(id)) {
                return ExternalPlaylistRef(
                    provider = ExternalPlaylistProvider.SPOTIFY,
                    id = id,
                    url = "https://open.spotify.com/playlist/$id",
                )
            }
            return null
        }

        val url = trimmed.toHttpUrlOrNull() ?: return null
        if (!url.isHttps || url.username.isNotEmpty() || url.password.isNotEmpty()) return null
        val host = url.host.lowercase().removePrefix("www.")
        val segments = url.pathSegments.filter { it.isNotEmpty() }

        // Spotify: /playlist/{id}, /intl-xx/playlist/{id}, /user/{u}/playlist/{id}
        if (host == "open.spotify.com" || host == "spotify.com" || host.endsWith(".spotify.com")) {
            val idx = segments.indexOf("playlist")
            val id = if (idx >= 0) segments.getOrNull(idx + 1) else null
            if (id != null && SPOTIFY_ID.matches(id)) {
                return ExternalPlaylistRef(ExternalPlaylistProvider.SPOTIFY, id, url.toString())
            }
            return null
        }

        // Apple Music: /{storefront}/playlist/{name}/{pl.xxx} or /{storefront}/playlist/{pl.xxx}
        if (host == "music.apple.com" || host == "embed.music.apple.com" || host == "itunes.apple.com") {
            val idx = segments.indexOf("playlist")
            if (idx >= 0) {
                val id = segments.drop(idx + 1).lastOrNull { APPLE_PLAYLIST_ID.matches(it) }
                if (id != null) {
                    val storefront = segments.firstOrNull()?.lowercase()?.takeIf { STOREFRONT.matches(it) } ?: "us"
                    return ExternalPlaylistRef(
                        provider = ExternalPlaylistProvider.APPLE_MUSIC,
                        id = "$storefront/$id",
                        url = url.toString(),
                        storefront = storefront,
                    )
                }
            }
            return null
        }

        // Deezer: /playlist/{digits} or /{lang}/playlist/{digits}
        if (host == "deezer.com") {
            val idx = segments.indexOf("playlist")
            val id = if (idx >= 0) segments.getOrNull(idx + 1) else null
            if (id != null && id.isNotEmpty() && id.all(Char::isDigit)) {
                return ExternalPlaylistRef(ExternalPlaylistProvider.DEEZER, id, url.toString())
            }
            return null
        }

        // Tidal: /playlist/{uuid} or /browse/playlist/{uuid}
        if (host == "tidal.com" || host == "listen.tidal.com") {
            val idx = segments.indexOf("playlist")
            val id = if (idx >= 0) segments.getOrNull(idx + 1) else null
            if (id != null && TIDAL_UUID.matches(id)) {
                return ExternalPlaylistRef(ExternalPlaylistProvider.TIDAL, id.lowercase(Locale.ROOT), url.toString())
            }
            return null
        }

        // SoundCloud: /{user}/sets/{slug}
        if (host == "soundcloud.com" || host == "m.soundcloud.com") {
            if (segments.size >= 3 && segments[1].equals("sets", ignoreCase = true)) {
                val user = segments[0]
                val slug = segments[2]
                if (user.isNotBlank() && slug.isNotBlank()) {
                    val canonical = "https://soundcloud.com/$user/sets/$slug"
                    return ExternalPlaylistRef(ExternalPlaylistProvider.SOUNDCLOUD, "$user/$slug", canonical)
                }
            }
            return null
        }

        return null
    }

    /**
     * Resolves a direct playlist link or a short link (e.g. `spotify.link`,
     * `deezer.page.link`, `on.soundcloud.com`) and fetches its tracks.
     * Returns null if [rawUrl] is not a playlist or cannot be read.
     */
    suspend fun resolve(rawUrl: String): ExternalPlaylistData? = withContext(Dispatchers.IO) {
        val directRef = parseRef(rawUrl)
        if (directRef != null) {
            return@withContext fetch(directRef)
        }
        if (!isShortLink(rawUrl)) return@withContext null
        val start = ExternalLink.allowedUrl(rawUrl.trim()) ?: return@withContext null
        val finalUrl = resolveRedirectTarget(start) ?: return@withContext null
        val redirectedRef = parseRef(finalUrl.toString()) ?: return@withContext null
        fetch(redirectedRef)
    }

    /** Follows redirects within [ExternalLink.isAllowed] without downloading the full body. */
    private fun resolveRedirectTarget(start: HttpUrl): HttpUrl? {
        var url = start
        repeat(PageFetcher.MAX_REDIRECTS + 1) {
            if (!ExternalLink.isAllowed(url)) return null
            if (parseRef(url.toString()) != null) return url
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", PageFetcher.userAgent)
                .header("Accept-Language", "en")
                .build()
            try {
                redirectClient.newCall(request).execute().use { response ->
                    if (response.isRedirect) {
                        val next = response.header("Location")?.let { url.resolve(it) } ?: return null
                        url = next
                        return@use
                    }
                    return url
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                TrackLog.w(TAG, "short link redirect failed for ${start.host}: ${e.message}")
                return null
            }
        }
        return null
    }

    /** Fetches playlist metadata and tracks for [ref], or null on failure. */
    suspend fun fetch(ref: ExternalPlaylistRef): ExternalPlaylistData? = withContext(Dispatchers.IO) {
        try {
            val data = when (ref.provider) {
                ExternalPlaylistProvider.SPOTIFY -> fetchSpotify(ref)
                ExternalPlaylistProvider.APPLE_MUSIC -> fetchAppleMusic(ref)
                ExternalPlaylistProvider.DEEZER -> fetchDeezer(ref)
                ExternalPlaylistProvider.TIDAL -> fetchTidal(ref)
                ExternalPlaylistProvider.SOUNDCLOUD -> fetchSoundCloud(ref)
            }
            data?.takeIf { it.tracks.isNotEmpty() }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            TrackLog.w(TAG, "failed to fetch ${ref.provider.displayName} playlist ${ref.id}: ${e.message}")
            null
        }
    }

    // ── Spotify ───────────────────────────────────────────────────────────

    private suspend fun fetchSpotify(ref: ExternalPlaylistRef): ExternalPlaylistData? {
        return try {
            val embed = SpotifyImporter.fetchPlaylist(ref.id)
            val tracks = embed.tracks.mapIndexed { idx, t ->
                val trackId = t.id ?: "sx_${ref.id}_$idx"
                ExternalPlaylistTrack(
                    id = trackId,
                    title = t.title,
                    artist = t.artist,
                    durationMs = t.durationMs,
                )
            }
            ExternalPlaylistData(
                ref = ref,
                title = embed.title,
                creator = null,
                coverUrl = embed.coverUrl,
                tracks = tracks,
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            TrackLog.w(TAG, "public Spotify embed fetch failed for ${ref.id}: ${e.message}")
            spotifyFallbackFetcher?.invoke(ref.id)
        }
    }

    // ── Apple Music ───────────────────────────────────────────────────────

    private suspend fun fetchAppleMusic(ref: ExternalPlaylistRef): ExternalPlaylistData? {
        val parts = ref.id.split('/', limit = 2)
        val storefront = ref.storefront ?: parts.getOrNull(0) ?: "us"
        val playlistId = parts.getOrNull(1) ?: ref.id
        appleFetcher?.invoke(storefront, playlistId)?.let { return it }
        return null
    }

    // ── Deezer ────────────────────────────────────────────────────────────

    private fun fetchDeezer(ref: ExternalPlaylistRef): ExternalPlaylistData? {
        val apiUrl = "https://api.deezer.com/playlist/${ref.id}".toHttpUrlOrNull() ?: return null
        val body = deezerFetcher.fetch(apiUrl)?.html ?: return null
        val parsed = parseDeezerPlaylist(ref, body) ?: return null
        val tracks = parsed.first.tracks.toMutableList()
        var nextUrl = parsed.second
        var pages = 0
        while (nextUrl != null && pages++ < MAX_PAGES) {
            val nextHttp = nextUrl.toHttpUrlOrNull() ?: break
            val pageBody = deezerFetcher.fetch(nextHttp)?.html ?: break
            val (moreTracks, nextPage) = parseDeezerTracksPage(pageBody)
            if (moreTracks.isEmpty()) break
            tracks += moreTracks
            nextUrl = nextPage
        }
        return parsed.first.copy(tracks = tracks)
    }

    fun parseDeezerPlaylist(ref: ExternalPlaylistRef, body: String): Pair<ExternalPlaylistData, String?>? {
        val root = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull() ?: return null
        if (root.containsKey("error")) return null
        val title = root.string("title")?.takeIf { it.isNotBlank() } ?: return null
        val creator = root["creator"]?.jsonObject?.string("name")?.takeIf { it.isNotBlank() }
        val cover = root.string("picture_xl")
            ?: root.string("picture_big")
            ?: root.string("picture_medium")
            ?: root.string("picture")
        val tracksObj = root["tracks"]?.jsonObject ?: return null
        val (tracks, next) = parseDeezerTracksContainer(tracksObj)
        return ExternalPlaylistData(
            ref = ref,
            title = title,
            creator = creator,
            coverUrl = cover,
            tracks = tracks,
        ) to next
    }

    fun parseDeezerTracksPage(body: String): Pair<List<ExternalPlaylistTrack>, String?> {
        val root = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull()
            ?: return emptyList<ExternalPlaylistTrack>() to null
        return parseDeezerTracksContainer(root)
    }

    private fun parseDeezerTracksContainer(container: JsonObject): Pair<List<ExternalPlaylistTrack>, String?> {
        val items = container["data"]?.jsonArray.orEmpty()
        val tracks = items.mapNotNull { element ->
            val obj = element as? JsonObject ?: return@mapNotNull null
            val id = obj.string("id") ?: return@mapNotNull null
            val title = obj.string("title")?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
            val artist = obj["artist"]?.jsonObject?.string("name")?.trim().orEmpty()
            val albumObj = obj["album"]?.jsonObject
            val album = albumObj?.string("title")?.trim()?.takeIf { it.isNotEmpty() }
            val cover = albumObj?.string("cover_medium") ?: albumObj?.string("cover_big")
            val durationSec = obj["duration"]?.jsonPrimitive?.intOrNull ?: 0
            ExternalPlaylistTrack(
                id = "dz$id",
                title = title,
                artist = artist,
                album = album,
                durationMs = durationSec * 1_000,
                imageUrl = cover,
            )
        }
        val next = container.string("next")?.takeIf { it.startsWith("https://api.deezer.com/") }
        return tracks to next
    }

    // ── Tidal ─────────────────────────────────────────────────────────────

    private fun fetchTidal(ref: ExternalPlaylistRef): ExternalPlaylistData? {
        val country = Locale.getDefault().country.takeIf { it.length == 2 }?.uppercase(Locale.ROOT) ?: "US"
        val metaUrl = "https://api.tidal.com/v1/playlists/${ref.id}".toHttpUrlOrNull()
            ?.newBuilder()
            ?.addQueryParameter("countryCode", country)
            ?.build()
            ?: return null
        val metaBody = tidalGet(metaUrl) ?: return null
        val meta = parseTidalPlaylistMeta(metaBody) ?: return null

        val tracks = mutableListOf<ExternalPlaylistTrack>()
        var offset = 0
        val limit = 100
        var pages = 0
        while (pages++ < MAX_PAGES) {
            val tracksUrl = "https://api.tidal.com/v1/playlists/${ref.id}/tracks".toHttpUrlOrNull()
                ?.newBuilder()
                ?.addQueryParameter("countryCode", country)
                ?.addQueryParameter("limit", limit.toString())
                ?.addQueryParameter("offset", offset.toString())
                ?.build()
                ?: break
            val pageBody = tidalGet(tracksUrl) ?: break
            val (pageTracks, total) = parseTidalTracksPage(pageBody)
            if (pageTracks.isEmpty()) break
            tracks += pageTracks
            offset += pageTracks.size
            if (total > 0 && offset >= total) break
            if (pageTracks.size < limit) break
        }
        if (tracks.isEmpty()) return null
        return ExternalPlaylistData(
            ref = ref,
            title = meta.title,
            creator = meta.creator,
            coverUrl = meta.coverUrl,
            tracks = tracks,
        )
    }

    private fun tidalGet(url: HttpUrl): String? {
        if (!url.isHttps || url.host != "api.tidal.com") return null
        val request = Request.Builder()
            .url(url)
            .header("X-Tidal-Token", TIDAL_EMBED_TOKEN)
            .header("User-Agent", BROWSER_UA)
            .build()
        return runCatching {
            apiClient.newCall(request).execute().use { response ->
                if (response.isSuccessful) response.body.string() else null
            }
        }.getOrNull()
    }

    data class TidalPlaylistMeta(val title: String, val creator: String?, val coverUrl: String?)

    fun parseTidalPlaylistMeta(body: String): TidalPlaylistMeta? {
        val root = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull() ?: return null
        val title = root.string("title")?.takeIf { it.isNotBlank() } ?: return null
        val creator = root["creator"]?.jsonObject?.string("name")?.takeIf { it.isNotBlank() }
        val coverSlug = root.string("squareImage") ?: root.string("image")
        val coverUrl = coverSlug?.takeIf { it.isNotBlank() }?.let { TidalApi.coverUrl(it, 640) }
        return TidalPlaylistMeta(title = title, creator = creator, coverUrl = coverUrl)
    }

    fun parseTidalTracksPage(body: String): Pair<List<ExternalPlaylistTrack>, Int> {
        val root = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull()
            ?: return emptyList<ExternalPlaylistTrack>() to 0
        val total = root["totalNumberOfItems"]?.jsonPrimitive?.intOrNull ?: 0
        val items = root["items"]?.jsonArray.orEmpty()
        val tracks = items.mapNotNull { element ->
            val obj = element as? JsonObject ?: return@mapNotNull null
            val id = obj.string("id") ?: return@mapNotNull null
            val title = obj.string("title")?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
            val artists = obj["artists"]?.jsonArray
                ?.mapNotNull { (it as? JsonObject)?.string("name")?.trim()?.takeIf { n -> n.isNotEmpty() } }
                ?.joinToString(", ")
                ?.takeIf { it.isNotBlank() }
                ?: obj["artist"]?.jsonObject?.string("name")?.trim()
                ?: ""
            val albumObj = obj["album"]?.jsonObject
            val album = albumObj?.string("title")?.trim()?.takeIf { it.isNotEmpty() }
            val cover = albumObj?.string("cover")?.takeIf { it.isNotBlank() }?.let { TidalApi.coverUrl(it, 320) }
            val durationSec = obj["duration"]?.jsonPrimitive?.intOrNull ?: 0
            ExternalPlaylistTrack(
                id = "td$id",
                title = title,
                artist = artists,
                album = album,
                durationMs = durationSec * 1_000,
                imageUrl = cover,
            )
        }
        return tracks to total
    }

    // ── SoundCloud ────────────────────────────────────────────────────────

    private fun fetchSoundCloud(ref: ExternalPlaylistRef): ExternalPlaylistData? {
        val url = ref.url.toHttpUrlOrNull() ?: return null
        val html = soundCloudPageFetcher.fetch(url)?.html ?: return null
        val parsed = parseSoundCloudHydration(ref, html) ?: return null
        if (parsed.missingTrackIds.isEmpty()) return parsed.playlist

        // Hydrate any stub track IDs beyond SoundCloud's initial inline batch.
        val clientId = extractSoundCloudClientId(html) ?: return parsed.playlist
        val hydrated = fetchSoundCloudTracksByIds(parsed.missingTrackIds, clientId)
        if (hydrated.isEmpty()) return parsed.playlist

        val byId = hydrated.associateBy { it.id }
        val merged = parsed.orderedTrackIds.mapNotNull { rawId ->
            val key = "sc$rawId"
            parsed.inlineById[key] ?: byId[key]
        }
        return if (merged.isNotEmpty()) parsed.playlist.copy(tracks = merged) else parsed.playlist
    }

    data class SoundCloudParsed(
        val playlist: ExternalPlaylistData,
        val orderedTrackIds: List<Long>,
        val inlineById: Map<String, ExternalPlaylistTrack>,
        val missingTrackIds: List<Long>,
    )

    fun parseSoundCloudHydration(ref: ExternalPlaylistRef, html: String): SoundCloudParsed? {
        val marker = "window.__sc_hydration"
        val markerIdx = html.indexOf(marker)
        if (markerIdx < 0) return null
        val eqIdx = html.indexOf('=', markerIdx)
        if (eqIdx < 0) return null
        val arrayStart = html.indexOf('[', eqIdx)
        if (arrayStart < 0) return null
        val scriptEnd = html.indexOf("</script>", arrayStart).takeIf { it > arrayStart } ?: html.length
        val rawJson = html.substring(arrayStart, scriptEnd).trim().removeSuffix(";")

        val hydration = runCatching { json.parseToJsonElement(rawJson).jsonArray }.getOrNull() ?: return null
        val playlistObj = hydration.firstNotNullOfOrNull { el ->
            val obj = el as? JsonObject ?: return@firstNotNullOfOrNull null
            if (obj.string("hydratable") == "playlist") obj["data"] as? JsonObject else null
        } ?: return null

        val title = playlistObj.string("title")?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val creator = playlistObj["user"]?.jsonObject?.string("username")?.trim()?.takeIf { it.isNotEmpty() }
        val cover = (playlistObj.string("artwork_url")
            ?: playlistObj["user"]?.jsonObject?.string("avatar_url"))
            ?.replace("-large.", "-t500x500.")

        val rawTracks = playlistObj["tracks"]?.jsonArray ?: JsonArray(emptyList())
        val orderedIds = mutableListOf<Long>()
        val inlineById = LinkedHashMap<String, ExternalPlaylistTrack>()
        val missingIds = mutableListOf<Long>()

        for (el in rawTracks) {
            val obj = el as? JsonObject ?: continue
            val id = obj["id"]?.jsonPrimitive?.longOrNull ?: continue
            orderedIds += id
            val track = parseSoundCloudTrackObj(obj, id)
            if (track != null) {
                inlineById[track.id] = track
            } else {
                missingIds += id
            }
        }

        val playlist = ExternalPlaylistData(
            ref = ref,
            title = title,
            creator = creator,
            coverUrl = cover,
            tracks = inlineById.values.toList(),
        )
        return SoundCloudParsed(
            playlist = playlist,
            orderedTrackIds = orderedIds,
            inlineById = inlineById,
            missingTrackIds = missingIds,
        )
    }

    private fun parseSoundCloudTrackObj(obj: JsonObject, id: Long): ExternalPlaylistTrack? {
        val title = obj.string("title")?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val artist = obj["user"]?.jsonObject?.string("username")?.trim().orEmpty()
        val durationMs = obj["duration"]?.jsonPrimitive?.intOrNull ?: 0
        val cover = obj.string("artwork_url")?.replace("-large.", "-t500x500.")
        return ExternalPlaylistTrack(
            id = "sc$id",
            title = title,
            artist = artist,
            durationMs = durationMs,
            imageUrl = cover,
        )
    }

    private fun extractSoundCloudClientId(html: String): String? {
        val scriptUrls = Regex("""https://a-v2\.sndcdn\.com/assets/[^\s"']+\.js""")
            .findAll(html)
            .map { it.value }
            .toList()
            .takeLast(6)
        val clientIdRegex = Regex("""client_id\s*:\s*"([A-Za-z0-9]{20,40})"""")
        for (jsUrl in scriptUrls.asReversed()) {
            val req = Request.Builder().url(jsUrl).header("User-Agent", BROWSER_UA).build()
            val body = runCatching {
                apiClient.newCall(req).execute().use { if (it.isSuccessful) it.body.string() else null }
            }.getOrNull() ?: continue
            val match = clientIdRegex.find(body)?.groupValues?.getOrNull(1)
            if (!match.isNullOrBlank()) return match
        }
        return null
    }

    private fun fetchSoundCloudTracksByIds(ids: List<Long>, clientId: String): List<ExternalPlaylistTrack> {
        val result = mutableListOf<ExternalPlaylistTrack>()
        for (chunk in ids.take(250).chunked(50)) {
            val url = "https://api-v2.soundcloud.com/tracks".toHttpUrlOrNull()
                ?.newBuilder()
                ?.addQueryParameter("ids", chunk.joinToString(","))
                ?.addQueryParameter("client_id", clientId)
                ?.build()
                ?: continue
            val req = Request.Builder().url(url).header("User-Agent", BROWSER_UA).build()
            val body = runCatching {
                apiClient.newCall(req).execute().use { if (it.isSuccessful) it.body.string() else null }
            }.getOrNull() ?: continue
            val arr = runCatching { json.parseToJsonElement(body).jsonArray }.getOrNull() ?: continue
            for (el in arr) {
                val obj = el as? JsonObject ?: continue
                val id = obj["id"]?.jsonPrimitive?.longOrNull ?: continue
                parseSoundCloudTrackObj(obj, id)?.let { result += it }
            }
        }
        return result
    }

    private fun JsonObject.string(key: String): String? =
        (this[key] as? JsonPrimitive)?.contentOrNull
}
