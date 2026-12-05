package com.music.bitchord.data.search

import com.music.bitchord.data.DebugLog
import com.music.bitchord.data.lyrics.LrcLib
import com.music.bitchord.data.model.LyricSearchAnswer
import com.music.bitchord.data.model.LyricSearchHit
import com.music.bitchord.data.model.SearchResult
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.sources.TrackMatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

/**
 * The lyrics search the other way round: instead of asking a lyrics site
 * which songs hold the typed line, read the lyrics of the songs YouTube put
 * at the top of the page and see whether they hold it.
 *
 * The lyrics sites miss songs whole — Genius has no "La B Es de Bellaka" —
 * while YouTube, searching its own metadata and its viewers' habits, often
 * has the right song on the page already, just not first. Its lyrics, from
 * LRCLIB by title and artist, say whether it is the line's song; when it is,
 * [LyricMatcher] lifts it with the line like any lyrics-site hit.
 *
 * A hit is kept only when its lyrics hold the line ([LyricMatcher.score]), so
 * the answer adds no noise: a song that merely ranks for the words is not one.
 */
class PageLyrics(
    private val fetch: suspend (Song) -> Result<String?> = { LrcLib.plainLyrics(it.title, it.artist) },
) {
    /** Lyrics by video id, "none" included, so a query typed again asks nothing. */
    private val lyrics = object : LinkedHashMap<String, String>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String>) = size > MAX_SONGS
    }

    /** The last hits per query, for a page shown again from memory. */
    private val answers = object : LinkedHashMap<String, List<LyricSearchHit>>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, List<LyricSearchHit>>) =
            size > MAX_QUERIES
    }

    /** The songs among the first of [rows] whose lyrics hold [query], in the page's order. */
    suspend fun hits(query: String, rows: List<SearchResult>): List<LyricSearchHit> {
        val words = LyricMatcher.queryWords(query)
        if (words.size < LyricMatcher.MIN_QUERY_WORDS) return emptyList()
        val songs = rows.asSequence()
            .mapNotNull { it.songOrNull() }
            .distinctBy { TrackMatcher.parseTitle(it.title, it.artist).core + "\u0000" + it.artist }
            .take(SONGS_CHECKED)
            .toList()
        val found = coroutineScope {
            songs.map { song -> async { lyricsOf(song)?.let { hitOf(song, it) } } }.awaitAll()
        }.filterNotNull().filter { LyricMatcher.score(words, it) != null }
        synchronized(answers) { answers[keyOf(query)] = found }
        DebugLog.d(LyricLift.TAG, "page: ${found.size} of ${songs.size} songs hold the line" + found.joinToString("") { ", ${it.title}" })
        return found
    }

    /** What [hits] last found for [query], without asking. */
    fun cached(query: String): List<LyricSearchHit> =
        synchronized(answers) { answers[keyOf(query)] }.orEmpty()

    private suspend fun lyricsOf(song: Song): String? {
        synchronized(lyrics) { lyrics[song.videoId] }?.let { return it.ifEmpty { null } }
        // Not reached, or turned away: asked again next time rather than
        // remembered as a song without lyrics.
        val text = fetch(song).getOrElse { return null }
        synchronized(lyrics) { lyrics[song.videoId] = text.orEmpty() }
        return text
    }

    private fun hitOf(song: Song, text: String) = LyricSearchHit(
        id = song.videoId.hashCode().toLong(),
        title = song.title,
        artist = song.artist,
        snippet = text,
    )

    private fun keyOf(query: String) = LyricMatcher.queryWords(query).joinToString(" ")

    private fun SearchResult.songOrNull(): Song? = when (this) {
        is SearchResult.TopTrack -> song
        is SearchResult.Track -> song
        is SearchResult.Browse -> null
    }

    companion object {
        /** How many of the page's first songs have their lyrics read. */
        const val SONGS_CHECKED = 5

        private const val MAX_SONGS = 300
        private const val MAX_QUERIES = 50

        /**
         * [answer] with [pageHits] after the lyrics site's own hits, less the
         * songs it already has (the same title and a shared artist); an
         * answer of their own when the site gave none.
         */
        fun merged(answer: LyricSearchAnswer?, pageHits: List<LyricSearchHit>): LyricSearchAnswer? {
            if (pageHits.isEmpty()) return answer
            val site = answer?.lyricHits.orEmpty()
            val extra = pageHits.filterNot { hit ->
                val core = TrackMatcher.parseTitle(hit.title, hit.artist).core
                site.any {
                    TrackMatcher.parseTitle(it.title, it.artist).core == core &&
                        TrackMatcher.sharesArtist(it.artist, hit.artist)
                }
            }
            return LyricSearchAnswer(site + extra, answer?.titleHits.orEmpty())
        }
    }
}
