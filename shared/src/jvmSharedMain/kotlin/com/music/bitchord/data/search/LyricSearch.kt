package com.music.bitchord.data.search

import com.music.bitchord.data.lyrics.GeniusSearch
import com.music.bitchord.data.model.LyricSearchAnswer
import com.music.bitchord.data.model.SearchFilter
import com.music.bitchord.data.model.TrackFilter
import kotlinx.coroutines.CancellationException

/**
 * When search asks the lyrics site, and what it remembers of the answers.
 *
 * Asked only for a deliberate search on the All or Songs tab whose query is
 * long enough to be a line ([wanted]); never for the typeahead.
 *
 * Answers are kept per query for [TTL_MS], the same life as a search page, so
 * going back to a query, or switching tabs and back, costs nothing and shows
 * the same match. An empty answer is an answer and is kept too.
 *
 * A refusal ([GeniusSearch.Refused]: a bot challenge or rate limit) pauses
 * all asking for [PAUSE_MS] instead of being retried on every search, which
 * would only keep the block in place.
 */
class LyricSearch(
    private val fetch: suspend (String) -> Result<LyricSearchAnswer>,
    private val now: () -> Long = System::currentTimeMillis,
) {
    private data class Entry(val answer: LyricSearchAnswer, val atMs: Long)

    private val cache = object : LinkedHashMap<String, Entry>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Entry>) = size > MAX_ENTRIES
    }

    @Volatile
    private var pausedUntilMs = 0L

    /**
     * The listener's switch for the whole feature: off, no search is sent to
     * the lyrics site and nothing remembered is shown. Set by each app from
     * its own settings.
     */
    @Volatile
    var enabled: () -> Boolean = { true }

    /** Whether a search for [query] on [filter] should ask about lyrics at all. */
    fun wanted(query: String, filter: SearchFilter): Boolean =
        enabled() &&
            (filter == SearchFilter.ALL || filter == SearchFilter.SONGS) &&
            LyricMatcher.looksLikeLyrics(query) &&
            !TrackFilter.queryRequestsDjSet(query)

    /** The remembered answer for [query], without asking. */
    fun cached(query: String): LyricSearchAnswer? {
        val key = keyOf(query)
        return synchronized(cache) {
            cache[key]?.takeIf { now() - it.atMs <= TTL_MS }?.answer
        }
    }

    /**
     * The lyrics site's answer for [query]: remembered, or asked for. Null
     * when there is no answer — the request failed, or asking is paused.
     */
    suspend fun answer(query: String): LyricSearchAnswer? {
        cached(query)?.let { return it }
        if (now() < pausedUntilMs) return null
        val answer = fetch(query)
        answer.exceptionOrNull()?.let { failure ->
            // runCatching upstream also catches a cancelled search; that is
            // not the site's answer and must keep cancelling.
            if (failure is CancellationException) throw failure
            if (failure is GeniusSearch.Refused) pausedUntilMs = now() + PAUSE_MS
            return null
        }
        val got = answer.getOrThrow()
        synchronized(cache) { cache[keyOf(query)] = Entry(got, now()) }
        return got
    }

    private fun keyOf(query: String) = LyricMatcher.queryWords(query).joinToString(" ")

    companion object {
        const val TTL_MS = 30L * 60 * 1000
        const val PAUSE_MS = 10L * 60 * 1000
        private const val MAX_ENTRIES = 50

        /** The app's one instance, asking Genius and Musixmatch ([LyricSites]). */
        val shared = LyricSearch(LyricSites.shared::search)
    }
}
