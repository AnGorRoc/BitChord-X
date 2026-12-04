package com.music.bitchord.data.search

import com.music.bitchord.data.model.LyricMatch
import com.music.bitchord.data.model.LyricMatchStrength
import com.music.bitchord.data.model.LyricSearchAnswer
import com.music.bitchord.data.model.LyricSearchHit
import com.music.bitchord.data.model.SearchResult
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.model.TrackFilter
import com.music.bitchord.data.sources.TrackMatcher

/**
 * Decides when a search query is a line of a song's lyrics, and puts those
 * songs at the head of YouTube's results with the line that matched.
 *
 * YouTube's own order is the backbone and is never re-sorted: the lyrics
 * match only lifts the few rows it can vouch for to the top, in the lyrics
 * site's order, and everything else stays where YouTube put it.
 *
 * Vouching is the whole job, because the lyrics site ([LyricSearchHit])
 * answers every query with something. Measured on real answers:
 *
 *  - a made-up phrase still comes back with songs sharing its common words,
 *    scattered ("de", "mi cabeza", "tenerte"), and the site's own counters
 *    call that 10 matched words out of 10. So the line has to be there *in
 *    order and close together* — [score] aligns the query against the snippet
 *    itself.
 *  - a title or an artist typed as the query also fills the lyrics section
 *    (a song about Bad Bunny, a quote naming "Hips Don't Lie"). YouTube
 *    answers those well on its own, so a query that is a popular song's
 *    title is left alone — see [isTitleQuery].
 *  - lists, translations, track lists and book chapters sit among the
 *    songs, and covers and remixes repeat the same line. Those are dropped
 *    or folded into one ([accepted]).
 *
 * A hit is only shown if YouTube's own results hold that recording ([pair]):
 * nothing unplayable ever reaches the list.
 */
object LyricMatcher {

    /** Below this a query is a title or an artist, not a line; the lyrics site is not asked. */
    const val MIN_QUERY_WORDS = 4

    /** At most this many rows are lifted; more would push YouTube's answer off the screen. */
    const val MAX_MATCHES = 3

    private const val STRONG_COVERAGE = 0.85
    private const val DECENT_COVERAGE = 0.75
    private const val DECENT_RUN = 4

    /** Share of the query's words a song's title and artist must hold for the query to be that title. */
    private const val TITLE_QUERY_COVERAGE = 0.80

    /** How many of the lyrics site's first songs are checked for a title query. */
    private const val TITLE_QUERY_HITS = 3

    /** A second song with the same line must have at least this share of the first one's page views. */
    private const val SECONDARY_PAGEVIEW_SHARE = 0.10

    /**
     * A song missing from YouTube's page is only looked up when the lyrics
     * site counts at least this many page views for it (it hides the count
     * for little-read pages). Lines nobody sang often enough to be known — a
     * pangram, a genre's name — then land on songs too obscure to be what
     * was meant; a page of YouTube results holding the song is evidence
     * enough on its own, but a lookup is not.
     */
    const val MIN_LOOKUP_PAGEVIEWS = 10_000L

    /**
     * For a well-known song the lyrics site often indexes only its covers
     * (the original's lyrics are licensed apart). A row this high on
     * YouTube's page with the cover's title is taken as the song meant,
     * whoever sings it: YouTube ranked it for the line, and the title agrees.
     */
    private const val COVER_PAIR_ROWS = 5

    /**
     * The reverse of the cover rule above: the lyrics site names the original
     * ("Porque Te Vas" by Jeanette) and YouTube's page holds only a cover.
     * The cover is still lifted at once, but a hit read this often, under its
     * plain title, is the recording that was meant, so it is also looked up
     * on its own and put above the cover. The bar is high and the title must
     * be plain because the lyrics site also holds well-read covers ("From
     * Singer 2018", a boy band's "Yesterday"), and those must not push the
     * original YouTube found off the top.
     */
    const val MIN_ORIGINAL_PAGEVIEWS = 100_000L

    /**
     * Words that say the query is a title being looked up ("… lyrics",
     * "… letra", "… official video"), not a line being remembered.
     */
    private val TITLE_MARKERS = setOf("lyrics", "lyric", "letra", "letras", "karaoke", "official", "oficial")

    /** One word of the query found at [range] of the snippet. */
    private data class Token(val text: String, val range: IntRange)

    /** How well a hit's snippet holds the query, and where. */
    data class Score(
        val strength: LyricMatchStrength,
        /** Share of the query's words found in order. */
        val coverage: Double,
        /** Longest stretch of the query found word for word, back to back. */
        val run: Int,
        /** The snippet ranges of the words that aligned. */
        val ranges: List<IntRange>,
    )

    /** A hit that holds up, with its score. */
    data class Accepted(val hit: LyricSearchHit, val score: Score)

    /**
     * What a lyrics answer did to a page of results.
     *
     * [rows] is the page with the matched rows lifted and marked. [unpaired]
     * is the best hit when it is strong and YouTube's page did not hold its
     * recording — missing, or only there as someone else's cover (see
     * [MIN_ORIGINAL_PAGEVIEWS]): the one worth a search of its own (see
     * [withSong]).
     */
    data class Outcome(
        val rows: List<SearchResult>,
        val matched: Int,
        val unpaired: Accepted?,
    )

    /** The query's words, folded the way the snippet's are. */
    fun queryWords(query: String): List<String> = tokens(query).map { it.text }

    /** Whether [query] is long enough to be a line rather than a title; the gate for asking at all. */
    fun looksLikeLyrics(query: String): Boolean {
        val words = queryWords(query)
        return words.size >= MIN_QUERY_WORDS && words.none { it in TITLE_MARKERS }
    }

    /**
     * Lifts the rows of [rows] whose songs are good lyrics matches for
     * [query] in [answer], marked with the line that matched. Leaves [rows]
     * exactly as they were when nothing holds up.
     */
    fun apply(query: String, answer: LyricSearchAnswer, rows: List<SearchResult>): Outcome {
        val accepted = accepted(query, answer)
        if (accepted.isEmpty()) return Outcome(rows, matched = 0, unpaired = null)
        val paired = pair(accepted, rows)
        val first = accepted.first()
        val views = first.hit.pageviews ?: 0L
        val firstRow = paired.firstOrNull { it.first == first }?.second
        val unpaired = first.takeIf {
            first.score.strength == LyricMatchStrength.STRONG && when {
                firstRow == null -> views >= MIN_LOOKUP_PAGEVIEWS
                // Paired only with someone else's recording of it.
                !TrackMatcher.sharesArtist(creditOf(first.hit), firstRow.songOrNull()!!.artist) ->
                    views >= MIN_ORIGINAL_PAGEVIEWS && isPlainTitle(first.hit)
                else -> false
            }
        }
        return Outcome(lift(rows, paired), matched = paired.size, unpaired = unpaired)
    }

    /**
     * [rows] with [song] put at the very top as the match for [accepted] — the
     * answer to [Outcome.unpaired], found by a search of its own. First even
     * above rows already lifted, since [Outcome.unpaired] is always the lyrics
     * site's best hit. Any row already holding the same video leaves its
     * place for it, and a cover lifted for the same hit stays where it is
     * but loses its line: the match is now the song itself.
     */
    fun withSong(rows: List<SearchResult>, song: Song, accepted: Accepted): List<SearchResult> {
        val match = lyricMatchOf(accepted)
        val lifted = SearchResult.Track(song, match)
        return listOf(lifted) + rows
            .filterNot { it.videoId() == song.videoId }
            .map { if (it.lyricMatch() == match) it.unmarked() else it }
    }

    /** What to look for on YouTube for [hit]: its title and its full credit. */
    fun targetOf(hit: LyricSearchHit) = TrackMatcher.Target(
        title = hit.title,
        artist = creditOf(hit),
    )

    /**
     * The recording of [hit] among [candidates] — a Songs search for it —
     * or null. [TrackMatcher] judges the title and version; on top of that the
     * artist must be shared, with no fallback to a cover: the line belongs to
     * this artist's song, and a stranger's recording of it is not what the
     * listener typed.
     */
    fun bestSong(candidates: List<Song>, hit: LyricSearchHit): Song? {
        val credit = creditOf(hit)
        return TrackMatcher.ranked(candidates, targetOf(hit))
            .firstOrNull { TrackMatcher.sharesArtist(credit, it.artist) }
    }

    private fun creditOf(hit: LyricSearchHit) =
        (listOf(hit.artist) + hit.featuredArtists).joinToString(", ")

    // ── Judging hits ────────────────────────────────────────────────────────

    /**
     * The hits worth showing, best first, at most [MAX_MATCHES]. Empty when
     * the query is a title, or when nothing holds the line.
     */
    fun accepted(query: String, answer: LyricSearchAnswer): List<Accepted> {
        val words = queryWords(query)
        if (words.size < MIN_QUERY_WORDS) return emptyList()
        if (isTitleQuery(words, answer)) return emptyList()

        val scored = (answer.lyricHits + answer.fallbackHits).asSequence()
            .filterNot(::isNotASong)
            .mapNotNull { hit -> score(words, hit)?.let { Accepted(hit, it) } }
            .toList()
        if (scored.isEmpty()) return emptyList()

        // Covers, remasters and remixes repeat the line. One entry per
        // song: the first the site ranked, swapped for the plain version
        // when the same artist has one (YouTube then decides which version
        // of it plays, by its own order).
        val bySong = LinkedHashMap<String, Accepted>()
        for (candidate in scored) {
            val core = TrackMatcher.parseTitle(candidate.hit.title, candidate.hit.artist).core
            val kept = bySong[core]
            when {
                kept == null -> bySong[core] = candidate
                sameArtist(kept.hit, candidate.hit) && versionsOf(kept.hit).isNotEmpty() &&
                    versionsOf(candidate.hit).isEmpty() -> bySong[core] = candidate
            }
        }

        val songs = bySong.values.toList()
        val lead = songs.first()
        val leadViews = lead.hit.pageviews
        val followers = songs.drop(1).filter { other ->
            leadViews == null || (other.hit.pageviews ?: 0L) >= leadViews * SECONDARY_PAGEVIEW_SHARE
        }
        return (listOf(lead) + followers).take(MAX_MATCHES)
    }

    /**
     * Aligns the query against [hit]'s snippet: the query's words, in order,
     * within a window not much longer than the query. A word matches if it
     * is the same once folded, or — four letters or more — one edit away
     * ("reel" for "real"). Null when the alignment is too weak to be the line.
     */
    fun score(queryWords: List<String>, hit: LyricSearchHit): Score? {
        if (queryWords.size < MIN_QUERY_WORDS) return null
        val snippet = tokens(hit.snippet)
        if (snippet.isEmpty()) return null
        val window = (queryWords.size * 3 + 1) / 2 + 2

        var best: Alignment? = null
        for (start in snippet.indices) {
            if (queryWords.none { sameWord(it, snippet[start].text) }) continue
            val slice = snippet.subList(start, minOf(snippet.size, start + window))
            val alignment = align(queryWords, slice.map { it.text }).shifted(start)
            if (best == null || alignment.isBetterThan(best)) best = alignment
        }
        val found = best ?: return null
        val coverage = found.pairs.size.toDouble() / queryWords.size
        val strength = when {
            coverage >= STRONG_COVERAGE -> LyricMatchStrength.STRONG
            coverage >= DECENT_COVERAGE && found.run >= DECENT_RUN -> LyricMatchStrength.DECENT
            else -> return null
        }
        return Score(strength, coverage, found.run, found.pairs.map { (_, s) -> snippet[s].range })
    }

    /**
     * Whether the query is a song's title (with or without its artist)
     * rather than a line: nearly all of its words are in the title and artist
     * of one of the first songs found by their lyrics, or of a song found by
     * its title that is about as popular as the one the lyrics point to.
     *
     * "we will we will rock you" is Queen's title; "hello from the other
     * side" is not Adele's, whose song is just "Hello". "shakira hips dont
     * lie" finds a little-read song quoting it by its lyrics, and Shakira's,
     * with a hundred times the readers, by its title.
     *
     * Popularity is what keeps namesakes out. A famous line is often also
     * the title of small uploads ("Hello From The Other Side" by three
     * unknown acts, which YouTube even ranks above Adele's song for that
     * query); a title nobody reads is no sign the listener was after it.
     */
    fun isTitleQuery(queryWords: List<String>, answer: LyricSearchAnswer): Boolean {
        // Distinct words: a title sung back in the line ("never gonna give you
        // up, never gonna…") must not count twice toward being the title.
        val distinct = queryWords.toSet()
        fun names(hit: LyricSearchHit): Boolean {
            val label = "${hit.title} ${hit.artist} ${hit.featuredArtists.joinToString(" ")}"
            val labelWords = queryWords(label).toSet()
            return distinct.count { it in labelWords }.toDouble() / distinct.size >= TITLE_QUERY_COVERAGE
        }

        val songsByLyrics = answer.lyricHits.filterNot(::isNotASong)
        if (songsByLyrics.take(TITLE_QUERY_HITS).any(::names)) return true

        val leadViews = songsByLyrics.firstOrNull()?.pageviews
        return answer.titleHits.asSequence()
            .filterNot(::isNotASong)
            .take(TITLE_QUERY_HITS)
            .any { hit ->
                val views = hit.pageviews ?: return@any false
                (leadViews == null || views * 2 >= leadViews) && names(hit)
            }
    }

    /** Lists, translations, track lists, chapters and the like: pages on the site that are not songs. */
    fun isNotASong(hit: LyricSearchHit): Boolean {
        if (hit.instrumental) return true
        val artist = TrackFilter.fold(hit.artist)
        if (NOT_A_SONG_ARTIST.containsMatchIn(artist)) return true
        val title = TrackFilter.fold(hit.title)
        return NOT_A_SONG_TITLE.containsMatchIn(title)
    }

    // ── Pairing with YouTube's rows ─────────────────────────────────────────

    /**
     * Each accepted hit with the first of YouTube's song rows that is that
     * song: the same title once the packaging is off, and a shared artist.
     * First in YouTube's order, so YouTube picks among the official audio,
     * the video and the remaster. A row pairs with one hit at most.
     */
    fun pair(accepted: List<Accepted>, rows: List<SearchResult>): List<Pair<Accepted, SearchResult>> {
        val taken = mutableSetOf<String>()
        val top = rows.take(COVER_PAIR_ROWS)
        return accepted.mapNotNull { candidate ->
            val core = TrackMatcher.parseTitle(candidate.hit.title, candidate.hit.artist).core
            val credit = creditOf(candidate.hit)
            fun sameSong(row: SearchResult): Boolean {
                val song = row.songOrNull() ?: return false
                return song.videoId !in taken && TrackMatcher.parseTitle(song.title, song.artist).core == core
            }
            (
                rows.firstOrNull { row -> sameSong(row) && TrackMatcher.sharesArtist(credit, row.songOrNull()!!.artist) }
                    ?: top.firstOrNull(::sameSong)
                )?.let { row ->
                taken += row.videoId()!!
                candidate to row
            }
        }
    }

    private fun lift(rows: List<SearchResult>, paired: List<Pair<Accepted, SearchResult>>): List<SearchResult> {
        if (paired.isEmpty()) return rows
        val liftedIds = paired.mapNotNull { it.second.videoId() }.toSet()
        val lifted = paired.map { (accepted, row) -> row.marked(lyricMatchOf(accepted)) }
        return lifted + rows.filterNot { it.videoId() in liftedIds }
    }

    // ── The excerpt shown under the row ─────────────────────────────────────

    /**
     * The snippet's lines that hold the aligned words, joined on one line
     * with " / ", and those words' ranges moved to match.
     */
    fun lyricMatchOf(accepted: Accepted): LyricMatch {
        val snippet = accepted.hit.snippet
        val ranges = accepted.score.ranges
        val from = snippet.lastIndexOf('\n', ranges.first().first).let { if (it < 0) 0 else it + 1 }
        val to = snippet.indexOf('\n', ranges.last().last).let { if (it < 0) snippet.length else it }

        val excerpt = StringBuilder()
        val offsets = IntArray(to - from + 1)
        for (i in from until to) {
            offsets[i - from] = excerpt.length
            if (snippet[i] == '\n') excerpt.append(" / ") else excerpt.append(snippet[i])
        }
        offsets[to - from] = excerpt.length
        val highlights = ranges.map { offsets[it.first - from] until offsets[it.last + 1 - from] }
        return LyricMatch(excerpt.toString().trim(), highlights.shiftedForTrim(excerpt), accepted.score.strength)
    }

    private fun List<IntRange>.shiftedForTrim(raw: CharSequence): List<IntRange> {
        val lead = raw.length - raw.trimStart().length
        return if (lead == 0) this else map { (it.first - lead)..(it.last - lead) }
    }

    // ── Words ───────────────────────────────────────────────────────────────

    private fun tokens(text: String): List<Token> =
        WORD.findAll(text).mapNotNull { match ->
            val folded = TrackFilter.fold(match.value).replace(APOSTROPHES, "")
            folded.takeIf { it.isNotEmpty() }?.let { Token(it, match.range) }
        }.toList()

    private fun sameWord(a: String, b: String): Boolean =
        a == b || (a.length >= 4 && b.length >= 4 && withinOneEdit(a, b))

    private fun withinOneEdit(a: String, b: String): Boolean {
        if (kotlin.math.abs(a.length - b.length) > 1) return false
        var i = 0
        var j = 0
        var edits = 0
        while (i < a.length && j < b.length) {
            if (a[i] == b[j]) {
                i++; j++; continue
            }
            if (++edits > 1) return false
            when {
                a.length > b.length -> i++
                a.length < b.length -> j++
                else -> { i++; j++ }
            }
        }
        return edits + (a.length - i) + (b.length - j) <= 1
    }

    /** Query word index to snippet word index, in order; and the longest back-to-back stretch. */
    private data class Alignment(val pairs: List<Pair<Int, Int>>) {
        val run: Int = pairs.zipWithNext().fold(1 to 1) { (longest, current), (a, b) ->
            val next = if (b.first == a.first + 1 && b.second == a.second + 1) current + 1 else 1
            maxOf(longest, next) to next
        }.first.let { if (pairs.isEmpty()) 0 else it }
        val span: Int = if (pairs.isEmpty()) 0 else pairs.last().second - pairs.first().second

        fun shifted(by: Int) = Alignment(pairs.map { (q, s) -> q to s + by })

        fun isBetterThan(other: Alignment): Boolean = when {
            pairs.size != other.pairs.size -> pairs.size > other.pairs.size
            run != other.run -> run > other.run
            else -> span < other.span
        }
    }

    /** Longest common subsequence of [query] in [snippet], under [sameWord]. */
    private fun align(query: List<String>, snippet: List<String>): Alignment {
        val n = query.size
        val m = snippet.size
        val table = Array(n + 1) { IntArray(m + 1) }
        for (i in n - 1 downTo 0) {
            for (j in m - 1 downTo 0) {
                table[i][j] = if (sameWord(query[i], snippet[j])) {
                    table[i + 1][j + 1] + 1
                } else {
                    maxOf(table[i + 1][j], table[i][j + 1])
                }
            }
        }
        val pairs = mutableListOf<Pair<Int, Int>>()
        var i = 0
        var j = 0
        while (i < n && j < m) {
            when {
                sameWord(query[i], snippet[j]) && table[i][j] == table[i + 1][j + 1] + 1 -> {
                    pairs += i to j; i++; j++
                }
                table[i + 1][j] >= table[i][j + 1] -> i++
                else -> j++
            }
        }
        return Alignment(pairs)
    }

    /** No version marker and no aside ("From Singer 2018"): the song's own listing. */
    private fun isPlainTitle(hit: LyricSearchHit) =
        TrackMatcher.parseTitle(hit.title, hit.artist).let { it.versions.isEmpty() && it.context.isEmpty() }

    private fun versionsOf(hit: LyricSearchHit) = TrackMatcher.parseTitle(hit.title, hit.artist).versions

    private fun sameArtist(a: LyricSearchHit, b: LyricSearchHit) = TrackMatcher.sharesArtist(a.artist, b.artist)

    private fun SearchResult.songOrNull(): Song? = when (this) {
        is SearchResult.TopTrack -> song
        is SearchResult.Track -> song
        is SearchResult.Browse -> null
    }

    private fun SearchResult.videoId(): String? = songOrNull()?.videoId

    private fun SearchResult.marked(): Boolean = when (this) {
        is SearchResult.TopTrack -> lyricMatch != null
        is SearchResult.Track -> lyricMatch != null
        is SearchResult.Browse -> false
    }

    private fun SearchResult.lyricMatch(): LyricMatch? = when (this) {
        is SearchResult.TopTrack -> lyricMatch
        is SearchResult.Track -> lyricMatch
        is SearchResult.Browse -> null
    }

    private fun SearchResult.unmarked(): SearchResult = when (this) {
        is SearchResult.TopTrack -> copy(lyricMatch = null)
        is SearchResult.Track -> copy(lyricMatch = null)
        is SearchResult.Browse -> this
    }

    private fun SearchResult.marked(match: LyricMatch): SearchResult = when (this) {
        is SearchResult.TopTrack -> copy(lyricMatch = match)
        is SearchResult.Track -> copy(lyricMatch = match)
        is SearchResult.Browse -> this
    }

    private val WORD = Regex("""[\p{L}\p{N}]+(?:['’][\p{L}\p{N}]+)*""")
    private val APOSTROPHES = Regex("""['’]""")

    /** The site's own editorial accounts: lists, translations, romanizations, genre staff. */
    private val NOT_A_SONG_ARTIST = Regex("""\bgenius\b|\bmovie scripts\b|\bpitchfork\b""")

    private val NOT_A_SONG_TITLE = Regex(
        """\btranslation\b|\btraduccion\b|\btraducao\b|\btraduction\b|\bubersetzung\b|""" +
            """\bromanized\b|\bromanization\b|\btrack ?list\b|\bscript\b|\bchapter\b|""" +
            """\bcontribution log\b|\bquotes\b|\bbest songs\b|\bsongs based on\b|\bliner notes\b""",
    )
}
