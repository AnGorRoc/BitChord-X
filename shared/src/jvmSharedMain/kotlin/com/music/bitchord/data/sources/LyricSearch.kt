package com.music.bitchord.data.sources

import com.music.bitchord.data.model.BrowseType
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

    // ── Checking against the words ──────────────────────────────────────────

    /** How many songs near the top have their lyrics read. */
    const val CHECKED_SONGS = 5

    /** How far down the list those songs are looked for. */
    private const val CHECKED_ROWS = 8

    /** Fewest query words that must follow each other in the lyrics for a match. */
    private const val MIN_RUN = 3

    /** Share of the query that run must cover. */
    private const val MIN_RUN_SHARE = 0.5

    /** The longest verse shown under a result. */
    private const val VERSE_CHARS = 90

    /**
     * How well a song's lyrics hold the typed line, and the verse that does.
     * [original] marks the song found by [originalArtists]: the release the
     * matching covers are covers of, which goes above them.
     */
    data class Match(val score: Double, val verse: String, val original: Boolean = false)

    /** What a lyric check found: the matches by videoId, and any song it had to look up. */
    data class Check(val matches: Map<String, Match>, val added: List<Song> = emptyList())

    /** How many rows down an artist or album card still counts as part of the answer. */
    private const val CARD_LOOKUP = 8

    /** A title with its packaging in brackets dropped, folded for comparing. */
    fun coreTitle(title: String): String =
        TrackFilter.fold(title.replace(BRACKETED, "")).split(NON_WORD).filter { it.isNotBlank() }.joinToString(" ")

    /**
     * Who may have recorded the original of [title] when the songs that
     * matched are by [matchedArtists]: a lyric search often lists covers as
     * songs while the original only shows up as a card — "porque te vas…"
     * brings back covers of the song plus Jeanette's album "Porque te vas"
     * and her artist card, but not her track. An album card with that very
     * title names its artist first; then the artist cards near the top,
     * unless one of them is already among the matches. Artists already among
     * the matches are left out.
     */
    fun originalArtists(rows: List<SearchResult>, title: String, matchedArtists: Collection<String>): List<String> {
        val matched = matchedArtists.map(TrackFilter::fold)
        fun isNew(name: String) = name.isNotBlank() && matched.none { TrackFilter.fold(name) in it }
        val cards = rows.take(CARD_LOOKUP).filterIsInstance<SearchResult.Browse>().map { it.item }
        val fromAlbums = cards
            .filter { it.type == BrowseType.ALBUM && coreTitle(it.title) == title }
            .mapNotNull { album -> album.subtitle.split(" • ").getOrNull(1)?.trim() }
        val artistCards = cards.filter { it.type == BrowseType.ARTIST }.map { it.title.trim() }
        // A card for an artist who already matched says the answer is in:
        // "ella durmió…" shows Soda Stereo's card next to their own song, and
        // following Cerati's card from there would only find a live take.
        val fromArtists = if (artistCards.any { !isNew(it) }) emptyList() else artistCards
        return (fromAlbums + fromArtists).filter(::isNew).distinctBy(TrackFilter::fold)
    }

    /** The song in [candidates] titled [title] and credited to [artist], if any. */
    fun recordingBy(candidates: List<Song>, title: String, artist: String): Song? {
        val wanted = TrackFilter.fold(artist)
        return candidates.firstOrNull { song ->
            !song.isVideo && coreTitle(song.title) == title &&
                (wanted in TrackFilter.fold(song.artist) || song.artists.any { TrackFilter.fold(it.name) == wanted })
        }
    }

    /** The songs near the top whose lyrics are worth reading, best-placed first. */
    fun songsToCheck(rows: List<SearchResult>): List<Song> = rows.asSequence()
        .take(CHECKED_ROWS)
        .mapNotNull { it.songOrNull() }
        .filter { !it.isVideo }
        .distinctBy { it.videoId }
        .take(CHECKED_SONGS)
        .toList()

    /**
     * Whether [lines] hold [query], forgiving accents, case, punctuation and a
     * few words off either end. The score is the longest run of the query's
     * words found one after another in the lyrics, as a share of the query; a
     * query found whole once spaces are ignored ("porque" against "por que")
     * scores 1. Null when the lyrics don't hold enough of it.
     */
    fun match(query: String, lines: List<String>): Match? {
        val wanted = TrackFilter.fold(query).split(NON_WORD).filter { it.isNotBlank() }
        if (wanted.isEmpty()) return null
        val words = ArrayList<String>()
        val lineOf = ArrayList<Int>()
        lines.forEachIndexed { index, line ->
            TrackFilter.fold(line).split(NON_WORD).filter { it.isNotBlank() }.forEach {
                words += it
                lineOf += index
            }
        }
        if (words.isEmpty()) return null

        // Longest run of query words appearing consecutively in the lyrics.
        var bestRun = 0
        var bestEnd = -1
        var previous = IntArray(words.size + 1)
        for (q in wanted.indices) {
            val current = IntArray(words.size + 1)
            for (w in words.indices) {
                if (wanted[q] == words[w]) {
                    current[w + 1] = previous[w] + 1
                    if (current[w + 1] > bestRun) {
                        bestRun = current[w + 1]
                        bestEnd = w
                    }
                }
            }
            previous = current
        }

        val whole = wanted.joinToString("") in words.joinToString("")
        val share = bestRun.toDouble() / wanted.size
        if (!whole && (bestRun < minOf(MIN_RUN, wanted.size) || share < MIN_RUN_SHARE)) return null

        val verse = if (bestEnd >= 0) {
            val first = lineOf[bestEnd - bestRun + 1]
            val last = lineOf[bestEnd]
            lines.subList(first, last + 1).joinToString(" / ") { it.trim() }
        } else {
            lines.firstOrNull { line -> wanted.first() in TrackFilter.fold(line) }.orEmpty().trim()
        }
        return Match(if (whole) 1.0 else share, verse.ellipsize(VERSE_CHARS))
    }

    /**
     * [rows] with the songs whose lyrics hold the line moved to the top, best
     * match first; the first of them becomes the top result. Everything else
     * keeps its order. Unchanged when nothing matched.
     *
     * Covers hold the same words as the original, so a tie is the rule, not
     * the exception. The original found by [originalArtists] goes first; then
     * the better match; then a song whose artist has their own card on the
     * page — "hello darkness…" lists Simon & Garfunkel's card, and the covers'
     * artists have none — and only then YouTube's own order.
     */
    fun rerank(rows: List<SearchResult>, matches: Map<String, Match>): List<SearchResult> {
        if (matches.isEmpty()) return rows
        val carded = rows.filterIsInstance<SearchResult.Browse>()
            .filter { it.item.type == BrowseType.ARTIST }
            .map { TrackFilter.fold(it.item.title.trim()) }
        fun hasCard(song: Song) = carded.any { card ->
            TrackFilter.fold(song.artist) == card || song.artists.any { TrackFilter.fold(it.name) == card }
        }
        val matched = rows.mapNotNull { it.songOrNull() }
            .filter { it.videoId in matches }
            .distinctBy { it.videoId }
            .sortedWith(
                compareByDescending<Song> { matches.getValue(it.videoId).original }
                    .thenByDescending { matches.getValue(it.videoId).score }
                    .thenByDescending { hasCard(it) },
            )
        if (matched.isEmpty()) return rows
        val rest = rows
            .filter { it.songOrNull()?.videoId !in matches }
            .map { if (it is SearchResult.TopTrack) SearchResult.Track(it.song) else it }
        return listOf(SearchResult.TopTrack(matched.first())) +
            matched.drop(1).map { SearchResult.Track(it) } +
            rest
    }

    private fun String.ellipsize(max: Int): String =
        if (length <= max) this else take(max - 1).trimEnd() + "…"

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
