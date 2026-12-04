package com.music.bitchord.data.model

/** What the lyrics site answered for one query: see [LyricSearchHit]. */
data class LyricSearchAnswer(
    /** Songs whose lyrics hold the query's words, in the site's order. */
    val lyricHits: List<LyricSearchHit>,
    /**
     * Songs whose *title* matches the query (the site's song section), in its
     * order. These carry no snippet. The site only fills this section for a
     * query that reads like a title, which is what makes it useful: a popular
     * song titled like the query says the listener typed a title, not a line.
     */
    val titleHits: List<LyricSearchHit> = emptyList(),
    /**
     * Songs a second, weaker search found by their lyrics (Musixmatch's),
     * judged after [lyricHits] and after the songs on YouTube's own page.
     */
    val fallbackHits: List<LyricSearchHit> = emptyList(),
)

/**
 * One song a lyrics search found by the words of its lyrics rather than by its
 * title: a hit from the `lyric` section of Genius's multi-search, as
 * [com.music.bitchord.data.lyrics.GeniusSearch] reads it.
 *
 * This is only what the lyrics site said. Whether the hit is good enough to
 * tell the listener "this matches the lyrics you typed" is decided later, on
 * the snippet and its [matchedRanges]: the site answers every query with
 * something, including scattered common words of a phrase nobody ever sang.
 */
data class LyricSearchHit(
    /** The site's own id for the song, stable across searches. */
    val id: Long,
    val title: String,
    /** The primary artist as the site names it. */
    val artist: String,
    val featuredArtists: List<String> = emptyList(),
    /** Page views, a popularity signal; null when the site keeps it hidden. */
    val pageviews: Long? = null,
    /** The stretch of lyrics around the match, line breaks kept as `\n`; empty for a title hit. */
    val snippet: String,
    /**
     * The words of [snippet] the site counted as matching the query, as index
     * ranges into [snippet], in order and never overlapping.
     */
    val matchedRanges: List<IntRange> = emptyList(),
    /** How many query words the site found, its own count; null when absent. */
    val matchedWords: Int? = null,
    /** How many of those were exact rather than typo-tolerant. */
    val exactWords: Int? = null,
    /** How many typos the site forgave to match. */
    val typos: Int? = null,
    val instrumental: Boolean = false,
    /** The site's path for the song, e.g. `/Queen-bohemian-rhapsody-lyrics`. */
    val path: String? = null,
    val thumbnailUrl: String? = null,
)
