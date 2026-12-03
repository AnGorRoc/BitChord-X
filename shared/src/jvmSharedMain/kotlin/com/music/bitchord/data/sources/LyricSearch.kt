package com.music.bitchord.data.sources

import com.music.bitchord.data.model.SearchResult
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.model.TrackFilter

/**
 * Search by a line of lyrics.
 *
 * YouTube Music already matches lyrics: "is this the real life is this just
 * fantasy" puts Bohemian Rhapsody on top. Two things on our side were losing
 * that answer:
 *
 *  - The promoted top result is very often the official video, and the All
 *    tab leaves videos out, so the song it named never reached the list. The
 *    song's own audio usually sits further down the same page.
 *  - All sometimes misses the song outright, while the Songs tab still has it
 *    a few rows down ("porque te vas todas las promesas de mi amor" finds
 *    Jeanette only there).
 *
 * So when a query reads like a line of lyrics, the top video is swapped for
 * its song and the Songs tab's best rows are added near the top. An ordinary
 * search by title or artist is left exactly as it was.
 */
object LyricSearch {

    /** Fewer distinct words than this is a title or a name, never a line of lyrics. */
    const val MIN_WORDS = 4

    /**
     * A result whose title, artist and album hold this share of the query's
     * words is what was typed, so the query names it rather than quoting it.
     */
    private const val NAMED_SHARE = 0.75

    /** How many of the first results are checked for a query that names them. */
    private const val NAMED_LOOKUP = 3

    /** How many rows the Songs tab adds. */
    private const val SONGS_TAB_PICKS = 3

    /** Where the Songs tab's rows go: after the top result and the first row under it. */
    private const val SONGS_TAB_SLOT = 2

    private val NON_WORD = Regex("[^\\p{L}\\p{N}]+")
    private val BRACKETED = Regex("\\s*[(\\[][^)\\]]*[)\\]]")

    /**
     * True when [query] is long enough to be a line of lyrics and none of the
     * first results (the dropped [topVideo] included) is named by it.
     */
    fun isLyricLine(query: String, rows: List<SearchResult>, topVideo: Song?): Boolean {
        val wanted = wordsOf(query)
        if (wanted.size < MIN_WORDS) return false
        val names = buildList {
            topVideo?.let { add(nameOf(it)) }
            rows.take(NAMED_LOOKUP).forEach { row ->
                add(
                    when (row) {
                        is SearchResult.TopTrack -> nameOf(row.song)
                        is SearchResult.Track -> nameOf(row.song)
                        is SearchResult.Browse -> "${row.item.title} ${row.item.subtitle}"
                    },
                )
            }
        }
        val bestShare = names.maxOfOrNull { name ->
            val have = wordsOf(name)
            wanted.count { it in have }.toDouble() / wanted.size
        } ?: 0.0
        return bestShare < NAMED_SHARE
    }

    /**
     * The audio release of [video] among [candidates], judged the way the
     * player's "switch to audio" judges it, or null when none is the same song.
     */
    fun songVersionOf(video: Song, candidates: List<Song>): Song? {
        val pool = candidates.filter { !it.isVideo && it.videoId != video.videoId }
        if (pool.isEmpty()) return null
        val target = TrackMatcher.targetOf(video)
        return TrackMatcher.best(pool, target) ?: TrackMatcher.bestOfficialAudioForVideo(pool, target)
    }

    /**
     * The All tab's [rows] with [top] put first and up to [SONGS_TAB_PICKS] of
     * the Songs tab's rows added after the first two, skipping any song the
     * list already has under the same title and artist.
     */
    fun merge(rows: List<SearchResult>, top: Song?, songsTab: List<SearchResult>): List<SearchResult> {
        val out = rows.toMutableList()
        if (top != null) {
            out.removeAll { it.songOrNull()?.videoId == top.videoId }
            out.add(0, SearchResult.TopTrack(top))
        }
        val ids = out.mapNotNullTo(HashSet()) { it.songOrNull()?.videoId }
        val keys = out.mapNotNullTo(HashSet()) { it.songOrNull()?.let(::keyOf) }
        val picks = songsTab.asSequence()
            .mapNotNull { (it as? SearchResult.Track)?.song ?: (it as? SearchResult.TopTrack)?.song }
            .filter { !it.isVideo && it.videoId !in ids && keyOf(it) !in keys }
            .distinctBy(::keyOf)
            .take(SONGS_TAB_PICKS)
            .map { SearchResult.Track(it) }
            .toList()
        out.addAll(minOf(SONGS_TAB_SLOT, out.size), picks)
        return out
    }

    private fun SearchResult.songOrNull(): Song? = when (this) {
        is SearchResult.TopTrack -> song
        is SearchResult.Track -> song
        is SearchResult.Browse -> null
    }

    private fun nameOf(song: Song): String =
        "${song.title} ${song.artist} ${song.artists.joinToString(" ") { it.name }} ${song.albumName.orEmpty()}"

    /** Same title (packaging in brackets dropped) by the same first artist. */
    private fun keyOf(song: Song): String {
        val title = TrackFilter.fold(song.title.replace(BRACKETED, "")).trim()
        val artist = TrackFilter.fold(song.artists.firstOrNull()?.name ?: song.artist)
            .substringBefore(",").substringBefore(" & ").trim()
        return "$title|$artist"
    }

    private fun wordsOf(text: String): Set<String> =
        TrackFilter.fold(text).split(NON_WORD).filterTo(LinkedHashSet()) { it.isNotBlank() }
}
