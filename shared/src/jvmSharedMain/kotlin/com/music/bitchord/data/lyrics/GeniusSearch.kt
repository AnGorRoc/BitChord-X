package com.music.bitchord.data.lyrics

import com.music.bitchord.data.Http
import com.music.bitchord.data.model.LyricSearchAnswer
import com.music.bitchord.data.model.LyricSearchHit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import okhttp3.Request
import java.io.IOException
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/**
 * Searches Genius by the words of a song's lyrics, for search's lyrics match.
 *
 * The same open multi-search endpoint [Genius] uses to find a song page, read
 * for a different section: `lyric`, the songs whose lyrics contain the query's
 * words, each with a `highlights` snippet and the character ranges of the
 * words that matched. YouTube Music's own search ranks a typed lyric well but
 * never says that is why; this is what lets the results say so.
 *
 * Nothing here judges the hits. The site answers every query, a made-up phrase
 * included, with whatever shares its common words, so whether a hit is really
 * the lyric the listener typed is decided by the caller on the snippet.
 */
object GeniusSearch {

    /**
     * Genius refused the request outright (a Cloudflare challenge, or rate
     * limiting), as opposed to an ordinary network failure. A caller should
     * stop asking for a while rather than retry on the next search.
     */
    class Refused(val code: Int) : IOException("Genius refused the lyrics search: HTTP $code")

    private val json by lazy { Json { ignoreUnknownKeys = true; isLenient = true } }

    /**
     * Short on purpose: a lyrics match that arrives after the listener has
     * started reading the results is not worth showing, so search stops
     * waiting for it well before the general client would.
     */
    private val httpClient by lazy {
        Http.client.newBuilder()
            .callTimeout(4, TimeUnit.SECONDS)
            .connectTimeout(3, TimeUnit.SECONDS)
            .build()
    }

    /**
     * The songs whose lyrics match [query], and those whose title does, each
     * in the site's own order (its relevance, which follows popularity). An
     * empty answer is a real answer; a failure is a request that did not get
     * one, [Refused] among them.
     */
    suspend fun search(query: String): Result<LyricSearchAnswer> = withContext(Dispatchers.IO) {
        runCatching {
            val url = "https://genius.com/api/search/multi?q=${URLEncoder.encode(query.trim(), "UTF-8")}"
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", Genius.USER_AGENT)
                .header("Accept", "application/json")
                .build()
            httpClient.newCall(request).execute().use { response ->
                when {
                    response.code == 403 || response.code == 429 -> throw Refused(response.code)
                    !response.isSuccessful -> throw IOException("Genius lyrics search: HTTP ${response.code}")
                    else -> parse(response.body.string())
                }
            }
        }
    }

    /**
     * Reads the `lyric` and `song` sections of a multi-search response. Hits
     * that are not songs, and lyric hits with no lyrics snippet, are left out;
     * ranges that do not fit their snippet are dropped rather than trusted.
     */
    fun parse(body: String): LyricSearchAnswer {
        val root = json.parseToJsonElement(body).jsonObject
        val sections = root["response"]?.jsonObject?.get("sections") as? JsonArray
        fun section(type: String): List<JsonObject> =
            ((sections?.firstOrNull { (it as? JsonObject)?.string("type") == type } as? JsonObject)
                ?.get("hits") as? JsonArray)
                .orEmpty()
                .mapNotNull { it as? JsonObject }
        return LyricSearchAnswer(
            lyricHits = section("lyric").mapNotNull { parseHit(it, needsSnippet = true) },
            titleHits = section("song").mapNotNull { parseHit(it, needsSnippet = false) },
        )
    }

    /** The lyric section alone; see [parse]. */
    fun parseLyricHits(body: String): List<LyricSearchHit> = parse(body).lyricHits

    private fun parseHit(hit: JsonObject, needsSnippet: Boolean): LyricSearchHit? {
        if (hit.string("type") != "song") return null
        val result = hit["result"] as? JsonObject ?: return null
        val id = result["id"]?.jsonPrimitive?.longOrNull ?: return null
        val title = result.string("title")?.trim().orEmpty()
        val artist = (result["primary_artist"] as? JsonObject)?.string("name")?.trim()
            ?: result.string("artist_names")?.trim()
            ?: return null
        if (title.isEmpty() || artist.isEmpty()) return null

        val highlight = (hit["highlights"] as? JsonArray)
            ?.mapNotNull { it as? JsonObject }
            ?.firstOrNull { it.string("property") == "lyrics" }
        val snippet = highlight?.string("value")?.takeIf { it.isNotBlank() }
        if (snippet == null && needsSnippet) return null
        val ranges = if (snippet == null) emptyList() else (highlight["ranges"] as? JsonArray).orEmpty()
            .mapNotNull { range ->
                val obj = range as? JsonObject ?: return@mapNotNull null
                val start = obj["start"]?.jsonPrimitive?.intOrNull ?: return@mapNotNull null
                val end = obj["end"]?.jsonPrimitive?.intOrNull ?: return@mapNotNull null
                if (start < 0 || end <= start || end > snippet.length) null else start until end
            }
            .sortedBy { it.first }
            .fold(mutableListOf<IntRange>()) { kept, range ->
                if (kept.isEmpty() || range.first > kept.last().last) kept += range
                kept
            }

        return LyricSearchHit(
            id = id,
            title = title,
            artist = artist,
            featuredArtists = (result["featured_artists"] as? JsonArray).orEmpty()
                .mapNotNull { (it as? JsonObject)?.string("name")?.trim()?.takeIf(String::isNotEmpty) },
            pageviews = (result["stats"] as? JsonObject)?.get("pageviews")?.jsonPrimitive?.longOrNull,
            snippet = snippet.orEmpty(),
            matchedRanges = ranges,
            matchedWords = hit["matched_words"]?.jsonPrimitive?.intOrNull,
            exactWords = hit["nb_exact_words"]?.jsonPrimitive?.intOrNull,
            typos = hit["nb_typos"]?.jsonPrimitive?.intOrNull,
            instrumental = result["instrumental"]?.jsonPrimitive?.booleanOrNull ?: false,
            path = result.string("path"),
            thumbnailUrl = result.string("song_art_image_thumbnail_url"),
        )
    }

    private fun JsonObject.string(key: String): String? =
        (this[key] as? JsonPrimitive)?.contentOrNull
}
