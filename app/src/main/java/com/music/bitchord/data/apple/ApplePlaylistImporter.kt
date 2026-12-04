package com.music.bitchord.data.apple

import com.music.bitchord.data.canvas.AppleMusicCanvas
import com.music.bitchord.data.model.SPOTIFY_MISSING_PREFIX
import com.music.bitchord.data.model.SPOTIFY_PENDING_PREFIX
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.spotify.SpotifyTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Reads a public Apple Music playlist from a shared link, without Apple's paid
 * developer token: the catalog is read with the web player's own anonymous
 * token, the one the canvas lookups already use (see [AppleMusicCanvas.token]).
 *
 * Only what a link can reach: public playlists, a friend's shared one or one of
 * Apple's own. A private library playlist needs the owner's sign-in and is out
 * of reach here.
 *
 * Nothing is sent to YouTube from here. The tracks come back as rows still
 * waiting on their YouTube Music version (the same `sp:` rows a Spotify page
 * uses), and the playlist's page finds them a few at a time when it is opened.
 */
object ApplePlaylistImporter {

    /** A playlist named by a link: the storefront it was shared from, and its id. */
    data class Ref(val storefront: String, val id: String)

    data class Playlist(
        val ref: Ref,
        val title: String,
        val curator: String?,
        val coverUrl: String?,
        val tracks: List<SpotifyTrack>,
    )

    /** Marks an Apple track id among the source ids, so it can't pass for a Spotify one. */
    const val TRACK_ID_PREFIX = "am"

    private const val ART_SIZE = 544
    private const val MAX_PAGES = 100
    private const val API_HOST = "https://amp-api.music.apple.com"

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    /** Catalog playlist ids: `pl.` and then letters, digits, dashes (`pl.u-…` for a person's). */
    private val PLAYLIST_ID = Regex("""pl\.[A-Za-z0-9-]+""")
    private val STOREFRONT = Regex("""[a-z]{2}""")

    private fun isAppleMusicHost(host: String) =
        host == "music.apple.com" || host == "embed.music.apple.com" || host == "itunes.apple.com"

    /**
     * The playlist a link points at, or null when it isn't an Apple Music
     * playlist link. Accepts `music.apple.com/{country}/playlist/{name}/{id}`,
     * the same without the name, and the embed host.
     */
    fun parseLink(input: String): Ref? {
        val uri = runCatching { java.net.URI(input.trim()) }.getOrNull() ?: return null
        if (uri.scheme?.lowercase() !in setOf("http", "https")) return null
        if (!isAppleMusicHost(uri.host?.lowercase().orEmpty())) return null
        val segments = uri.path.orEmpty().split('/').filter { it.isNotEmpty() }
        val at = segments.indexOf("playlist")
        if (at == -1) return null
        val id = segments.drop(at + 1).lastOrNull { PLAYLIST_ID.matches(it) } ?: return null
        val storefront = segments.firstOrNull()?.lowercase()?.takeIf { STOREFRONT.matches(it) } ?: "us"
        return Ref(storefront, id)
    }

    /** The playlist and every one of its tracks, a page at a time. */
    suspend fun fetch(ref: Ref): Playlist = withContext(Dispatchers.IO) {
        val body = AppleMusicCanvas.catalogGet("$API_HOST/v1/catalog/${ref.storefront}/playlists/${ref.id}")
            ?: error("Apple Music did not answer")
        val head = parsePlaylist(body) ?: error("Apple Music playlist not found or private")

        val tracks = head.tracks.toMutableList()
        var next = head.next
        var pages = 0
        while (next != null && pages++ < MAX_PAGES) {
            val page = AppleMusicCanvas.catalogGet(API_HOST + next) ?: break
            val parsed = parseTracksPage(page)
            tracks += parsed.tracks
            next = parsed.next
        }
        Playlist(ref, head.title, head.curator, head.coverUrl, tracks)
    }

    /**
     * Reads the playlist behind [ref] and keeps it on this device, every row
     * still unmatched. Read again, it refreshes the earlier copy in place.
     */
    suspend fun importToDevice(ref: Ref): com.music.bitchord.data.spotify.LocalPlaylist {
        val playlist = fetch(ref)
        if (playlist.tracks.isEmpty()) error("Apple Music playlist has no tracks")
        return com.music.bitchord.data.spotify.LocalPlaylistStore.saveSourcePlaylist(
            source = com.music.bitchord.data.spotify.PlaylistSource.Apple("${ref.storefront}/${ref.id}"),
            title = playlist.title,
            songs = playlist.tracks.map(::pendingSong),
            trackIds = playlist.tracks.map { it.id },
            coverUrl = playlist.coverUrl,
        )
    }

    /** The link an Apple copy was read from, back out of its `{storefront}/{id}`. */
    fun refOf(playlist: com.music.bitchord.data.spotify.LocalPlaylist): Ref? {
        val (storefront, id) = playlist.appleId?.split('/')?.takeIf { it.size == 2 } ?: return null
        return Ref(storefront, id).takeIf { PLAYLIST_ID.matches(id) }
    }

    internal data class Head(
        val title: String,
        val curator: String?,
        val coverUrl: String?,
        val tracks: List<SpotifyTrack>,
        val next: String?,
    )

    internal data class Page(val tracks: List<SpotifyTrack>, val next: String?)

    /** The answer to `/playlists/{id}`: its name and cover, and the first page of tracks. */
    internal fun parsePlaylist(body: String): Head? {
        val root = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull() ?: return null
        val item = root["data"]?.jsonArray?.firstOrNull() as? JsonObject ?: return null
        val attributes = item["attributes"]?.jsonObject ?: return null
        val title = attributes.string("name")?.takeIf { it.isNotBlank() } ?: return null
        val relation = item["relationships"]?.jsonObject?.get("tracks")?.jsonObject
        val first = relation?.let { parseTracks(it) } ?: Page(emptyList(), null)
        return Head(
            title = title,
            curator = attributes.string("curatorName"),
            coverUrl = attributes["artwork"]?.jsonObject?.string("url")?.let(::artwork),
            tracks = first.tracks,
            next = first.next,
        )
    }

    /** The answer to a `tracks?offset=` page. */
    internal fun parseTracksPage(body: String): Page {
        val root = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull()
            ?: return Page(emptyList(), null)
        return parseTracks(root)
    }

    private fun parseTracks(container: JsonObject): Page {
        val tracks = container["data"]?.jsonArray.orEmpty().mapNotNull { element ->
            val item = element as? JsonObject ?: return@mapNotNull null
            val id = item.string("id") ?: return@mapNotNull null
            // A track Apple has pulled from this storefront comes back bare.
            val attributes = item["attributes"]?.jsonObject ?: return@mapNotNull null
            val title = attributes.string("name")?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
            SpotifyTrack(
                id = TRACK_ID_PREFIX + id,
                title = title,
                artist = attributes.string("artistName")?.trim().orEmpty(),
                album = attributes.string("albumName")?.trim()?.takeIf { it.isNotEmpty() },
                durationMs = attributes["durationInMillis"]?.jsonPrimitive?.intOrNull ?: 0,
                imageUrl = attributes["artwork"]?.jsonObject?.string("url")?.let(::artwork),
            )
        }
        return Page(tracks, container.string("next"))
    }

    /** Apple hands out art as a template; this fills in a square size. */
    internal fun artwork(template: String): String =
        template.replace("{w}", "$ART_SIZE").replace("{h}", "$ART_SIZE")
            .replace("{c}", "bb").replace("{f}", "jpg")

    private fun JsonObject.string(key: String): String? =
        (this[key] as? kotlinx.serialization.json.JsonPrimitive)?.contentOrNull

    /** The row a track shows as until its YouTube Music version is found. */
    fun pendingSong(track: SpotifyTrack) = Song(
        videoId = SPOTIFY_PENDING_PREFIX + track.id,
        title = track.title,
        artist = track.artist,
        thumbnailUrl = track.imageUrl,
        durationText = track.durationMs.takeIf { it > 0 }?.let { ms ->
            "%d:%02d".format(ms / 60000, ms / 1000 % 60)
        },
        albumName = track.album,
    )

    /**
     * The track a still-unmatched row stands for, read back off the row, or
     * null for a row that already plays. What a saved playlist needs to look
     * its songs up again on a later visit.
     */
    fun trackOf(song: Song): SpotifyTrack? {
        val id = when {
            song.videoId.startsWith(SPOTIFY_MISSING_PREFIX) -> song.videoId.removePrefix(SPOTIFY_MISSING_PREFIX)
            song.videoId.startsWith(SPOTIFY_PENDING_PREFIX) -> song.videoId.removePrefix(SPOTIFY_PENDING_PREFIX)
            else -> return null
        }
        return SpotifyTrack(
            id = id,
            title = song.title,
            artist = song.artist,
            album = song.albumName,
            durationMs = durationMs(song.durationText),
            imageUrl = song.thumbnailUrl,
        )
    }

    internal fun durationMs(text: String?): Int {
        val parts = text?.split(':')?.map { it.trim().toIntOrNull() ?: return 0 } ?: return 0
        return parts.fold(0) { total, part -> total * 60 + part } * 1000
    }
}
