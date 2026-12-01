package com.music.bitchord.data.canvas

import com.music.bitchord.data.DebugLog as Log
import com.music.bitchord.data.Http
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request
import org.json.JSONObject
import java.text.Normalizer
import java.util.Locale

/**
 * An album's title logo from Wikidata (`P154`, a file on Wikimedia Commons),
 * for the releases Apple has no title treatment for. Mostly classics
 * (Dangerous, Bad, Thriller); new releases rarely have one.
 *
 * Blocking and never throws: the caller runs it on IO, after Apple came back empty.
 */
object WikidataAlbumLogos {

    data class Logo(val url: String, val aspect: Float)

    private const val TAG = "WikidataAlbumLogo"
    private const val WIKIDATA_API = "https://www.wikidata.org/w/api.php"
    private const val COMMONS_API = "https://commons.wikimedia.org/w/api.php"

    // One of Wikimedia's standard thumbnail steps: other widths get a 429.
    private const val THUMB_WIDTH = 960

    // Wikimedia's policy asks API clients for a descriptive agent.
    private const val USER_AGENT = "BitChord (https://github.com/AnGorRoc/BitChord-X)"
    private const val LANGUAGES = "en|es|mul"

    fun lookup(album: String, artist: String): Logo? = runCatching {
        val title = album.withoutEdition()
        if (title.fold().isEmpty() || artist.fold().isEmpty()) return null
        val ids = searchIds(title).ifEmpty { return null }
        val entities = get(wikidata("wbgetentities", "ids" to ids.joinToString("|"), "props" to "labels|aliases|claims"))
            ?.let { JSONObject(it).optJSONObject("entities") } ?: return null
        val performerIds = ids.flatMap { entities.optJSONObject(it)?.performers().orEmpty() }.distinct()
        val performers = if (performerIds.isEmpty()) null else get(
            wikidata("wbgetentities", "ids" to performerIds.take(50).joinToString("|"), "props" to "labels|aliases"),
        )?.let { JSONObject(it).optJSONObject("entities") }
        val file = pickLogoFile(ids, entities, performers ?: JSONObject(), title, artist) ?: return null
        thumbnail(file)
    }.onFailure { Log.d(TAG, "lookup failed for $album by $artist: $it") }.getOrNull()

    /**
     * The logo file of the first [ids] entity whose label is [album] and one of
     * whose performers is in [artist]'s credit. Same-named releases by someone
     * else (Ariana's "Dangerous Woman" for "Dangerous") and tours sharing a
     * search word never pass both checks.
     */
    internal fun pickLogoFile(
        ids: List<String>,
        entities: JSONObject,
        performers: JSONObject,
        album: String,
        artist: String,
    ): String? {
        val wantedTitle = album.withoutEdition().fold()
        val credited = artist.creditNames()
        for (id in ids) {
            val entity = entities.optJSONObject(id) ?: continue
            if (wantedTitle !in entity.allNames()) continue
            val byArtist = entity.performers().any { performerId ->
                performers.optJSONObject(performerId)?.allNames().orEmpty().any { it in credited }
            }
            if (!byArtist) continue
            entity.claimValues("P154").firstOrNull()?.let { return it }
        }
        return null
    }

    private fun searchIds(title: String): List<String> {
        val query = "${title.replace("\"", "")} haswbstatement:P154 haswbstatement:P175"
        val body = get(wikidata("query", "list" to "search", "srlimit" to "10", "srsearch" to query)) ?: return emptyList()
        val hits = JSONObject(body).optJSONObject("query")?.optJSONArray("search") ?: return emptyList()
        return (0 until hits.length()).mapNotNull { hits.optJSONObject(it)?.optString("title")?.takeIf(String::isNotBlank) }
    }

    /** Commons' own thumbnail at a standard step, with the size for the header's aspect. */
    private fun thumbnail(file: String): Logo? {
        val url = COMMONS_API.toHttpUrl().newBuilder()
            .addQueryParameter("action", "query")
            .addQueryParameter("format", "json")
            .addQueryParameter("prop", "imageinfo")
            .addQueryParameter("iiprop", "url|size")
            .addQueryParameter("iiurlwidth", THUMB_WIDTH.toString())
            .addQueryParameter("titles", "File:$file")
            .build().toString()
        val pages = get(url)?.let { JSONObject(it).optJSONObject("query")?.optJSONObject("pages") } ?: return null
        val page = pages.keys().asSequence().firstNotNullOfOrNull { pages.optJSONObject(it) } ?: return null
        val info = page.optJSONArray("imageinfo")?.optJSONObject(0) ?: return null
        val thumb = info.optString("thumburl").takeIf { it.startsWith("https://") } ?: return null
        val w = info.optInt("thumbwidth").takeIf { it > 0 } ?: return null
        val h = info.optInt("thumbheight").takeIf { it > 0 } ?: return null
        return Logo(thumb, w.toFloat() / h)
    }

    private fun wikidata(action: String, vararg params: Pair<String, String>): String =
        WIKIDATA_API.toHttpUrl().newBuilder()
            .addQueryParameter("action", action)
            .addQueryParameter("format", "json")
            .apply { if (action == "wbgetentities") addQueryParameter("languages", LANGUAGES) }
            .apply { params.forEach { (k, v) -> addQueryParameter(k, v) } }
            .build().toString()

    private fun get(url: String): String? {
        val request = Request.Builder().url(url).header("User-Agent", USER_AGENT).get().build()
        Http.client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return null
            return response.body.string()
        }
    }

    private fun JSONObject.allNames(): Set<String> {
        val out = mutableSetOf<String>()
        optJSONObject("labels")?.let { labels ->
            labels.keys().forEach { labels.optJSONObject(it)?.optString("value")?.let { v -> out += v.fold() } }
        }
        optJSONObject("aliases")?.let { aliases ->
            aliases.keys().forEach { lang ->
                val list = aliases.optJSONArray(lang) ?: return@forEach
                for (i in 0 until list.length()) list.optJSONObject(i)?.optString("value")?.let { out += it.fold() }
            }
        }
        out.remove("")
        return out
    }

    private fun JSONObject.performers(): List<String> = claimValues("P175")

    /** String values, or entity ids for item-valued claims. */
    private fun JSONObject.claimValues(property: String): List<String> {
        val claims = optJSONObject("claims")?.optJSONArray(property) ?: return emptyList()
        return (0 until claims.length()).mapNotNull { i ->
            val value = claims.optJSONObject(i)?.optJSONObject("mainsnak")?.optJSONObject("datavalue")?.opt("value")
            when (value) {
                is String -> value
                is JSONObject -> value.optString("id").takeIf(String::isNotBlank)
                else -> null
            }
        }
    }

    /** "A, B & C feat. D" → every name in it, folded. */
    private fun String.creditNames(): Set<String> =
        split(Regex(",|&| x | X |\\bfeat\\.?|\\bft\\.?|\\bwith\\b", RegexOption.IGNORE_CASE))
            .map { it.fold() }.filter { it.isNotEmpty() }.toSet()

    /** "Thriller (25th Anniversary Edition)" → "Thriller". */
    private fun String.withoutEdition(): String =
        replace(Regex("\\s*[(\\[][^)\\]]*[)\\]]\\s*$"), "").trim().ifEmpty { trim() }

    /** Case, accents and punctuation don't identify: "GIVĒON" is "giveon". */
    private fun String.fold(): String =
        Normalizer.normalize(lowercase(Locale.ROOT), Normalizer.Form.NFD).filter { it.isLetterOrDigit() }
}
