package com.music.bitchord.playback

import com.music.bitchord.data.Http
import com.music.bitchord.data.TrackLog
import com.music.bitchord.data.YtMusicRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Request
import java.util.concurrent.TimeUnit

/**
 * Deciphers a pasted music URL (YouTube, YouTube Music, or external streaming
 * services like Spotify, Apple Music, Deezer, SoundCloud, Tidal, Amazon Music)
 * into a searchable `"title artist"` query string.
 */
class SearchLinkResolver(
    private val resolveExternal: suspend (String) -> String? = { url -> ExternalLink.resolve(url)?.query },
    private val resolveTrack: suspend (String) -> String? = ::defaultTrackQuery,
    private val resolveCollection: suspend (String) -> String? = ::defaultCollectionQuery,
    private val resolveArtist: suspend (String) -> String? = ::defaultArtistQuery,
    private val timeoutMs: Long = TIMEOUT_MS,
) {
    /**
     * Parses [text] for a supported music URL and resolves it to a search query,
     * or returns null if [text] is not a supported link or cannot be resolved.
     */
    suspend fun resolveText(text: String): String? {
        val parsed = MusicLinkParser.parseText(text) ?: return null
        return resolve(parsed)
    }

    /**
     * Resolves [link] to a `"title artist"` search query, bounded by [timeoutMs].
     */
    suspend fun resolve(link: ParsedMusicLink): String? = withTimeoutOrNull(timeoutMs) {
        when (link) {
            is ParsedMusicLink.Search -> link.query.trim().takeIf { it.isNotEmpty() }
            is ParsedMusicLink.External -> resolveExternal(link.url)?.trim()?.takeIf { it.isNotEmpty() }
            is ParsedMusicLink.Track -> resolveTrack(link.videoId)?.trim()?.takeIf { it.isNotEmpty() }
            is ParsedMusicLink.Page -> {
                if (link.browseId.startsWith("UC")) {
                    resolveArtist(link.browseId)?.trim()?.takeIf { it.isNotEmpty() }
                } else {
                    resolveCollection(link.browseId)?.trim()?.takeIf { it.isNotEmpty() }
                }
            }
        }
    }

    companion object {
        const val TIMEOUT_MS = 12_000L
        private const val OEMBED_TIMEOUT_S = 6L
        private const val TAG = "SearchLinkResolver"

        private val json = Json { ignoreUnknownKeys = true }

        private val oEmbedClient by lazy {
            Http.client.newBuilder()
                .callTimeout(OEMBED_TIMEOUT_S, TimeUnit.SECONDS)
                .build()
        }

        val default = SearchLinkResolver()

        fun formatTitleArtist(title: String, artist: String): String? {
            val cleanTitle = title.trim()
            if (cleanTitle.isEmpty()) return null
            val cleanArtist = artist.trim().removeSuffix(" - Topic").trim()
            if (cleanArtist.isEmpty() ||
                cleanArtist.equals("YouTube", ignoreCase = true) ||
                cleanTitle.contains(cleanArtist, ignoreCase = true)
            ) {
                return cleanTitle
            }
            return "$cleanTitle $cleanArtist"
        }

        private suspend fun defaultTrackQuery(videoId: String): String? {
            val song = YtMusicRepository.trackLinks(videoId).getOrNull()
            if (song != null) {
                formatTitleArtist(song.title, song.artist)?.let { return it }
            }
            return fetchYouTubeOEmbed(videoId)
        }

        private suspend fun defaultCollectionQuery(browseId: String): String? {
            val page = YtMusicRepository.browseSongs(browseId).getOrNull() ?: return null
            val title = page.header?.title?.trim().orEmpty()
            if (title.isEmpty()) return null
            val isAlbum = browseId.startsWith("MPREb") || browseId.startsWith("VLOLAK")
            if (isAlbum) {
                val artist = page.songs.firstOrNull()?.artist.orEmpty()
                return formatTitleArtist(title, artist)
            }
            return title
        }

        private suspend fun defaultArtistQuery(browseId: String): String? =
            YtMusicRepository.artistLanding(browseId).getOrNull()?.name?.trim()?.takeIf { it.isNotEmpty() }

        private suspend fun fetchYouTubeOEmbed(videoId: String): String? = withContext(Dispatchers.IO) {
            val url = "https://www.youtube.com/oembed".toHttpUrlOrNull()
                ?.newBuilder()
                ?.addQueryParameter("url", "https://www.youtube.com/watch?v=$videoId")
                ?.addQueryParameter("format", "json")
                ?.build()
                ?: return@withContext null
            try {
                val request = Request.Builder().url(url).get().build()
                oEmbedClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@withContext null
                    val body = response.body.string()
                    if (body.isBlank()) return@withContext null
                    val obj = json.parseToJsonElement(body) as? JsonObject ?: return@withContext null
                    val title = obj["title"]?.jsonPrimitive?.contentOrNull.orEmpty()
                    val author = obj["author_name"]?.jsonPrimitive?.contentOrNull.orEmpty()
                    formatTitleArtist(title, author)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                TrackLog.w(TAG, "YouTube oEmbed lookup failed for $videoId: ${e.message}")
                null
            }
        }
    }
}
