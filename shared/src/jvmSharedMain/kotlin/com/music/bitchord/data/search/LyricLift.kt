package com.music.bitchord.data.search

import com.music.bitchord.data.DebugLog
import com.music.bitchord.data.YtMusicRepository
import com.music.bitchord.data.model.LyricSearchAnswer
import com.music.bitchord.data.model.LyricSearchHit
import com.music.bitchord.data.model.SearchFilter
import com.music.bitchord.data.model.SearchResult
import com.music.bitchord.data.model.Song
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withTimeoutOrNull

/**
 * The timing of the lyrics match on a search page: when YouTube's page waits
 * for the lyrics site, and when a later answer may still move rows. Shared by
 * the phone and the desktop, which differ only in how they show a page.
 *
 * The lyrics site is asked alongside YouTube, never before it. Then:
 *
 *  - Within [graceMs] of YouTube's page, the page waits for the lyrics answer
 *    and appears once, already lifted — the common case, as the lyrics site
 *    usually answers in under a second.
 *  - Later than that, YouTube's page goes up as it is, and the matches are
 *    lifted into it only while [mayMove] says the listener has neither
 *    scrolled nor acted on the results, and only up to [lateLimitMs] after
 *    YouTube's page was ready. Past either, the answer is only remembered (see
 *    [LyricSearch]) for the next time this query is shown ([remembered]).
 *  - When the best match is a song YouTube's page does not hold, it is looked
 *    up on its own once the page is up, and put at the very top under the
 *    same rule.
 *
 * Alongside the lyrics site, the lyrics of the page's own first songs are
 * read ([PageLyrics]); those that hold the line join the site's answer, after
 * its own hits, and are judged with them.
 */
class LyricLift(
    private val findSong: suspend (LyricSearchHit) -> Song? = YtMusicRepository::songForLyric,
    private val rememberedSong: (LyricSearchHit) -> Song? = YtMusicRepository::rememberedSongForLyric,
    private val search: LyricSearch = LyricSearch.shared,
    private val page: PageLyrics = PageLyrics(),
    private val graceMs: Long = GRACE_MS,
    private val lateLimitMs: Long = LATE_LIMIT_MS,
    private val now: () -> Long = System::currentTimeMillis,
) {
    /** Starts asking the lyrics site for [query], when this search should ask at all; null otherwise. */
    fun start(scope: CoroutineScope, query: String, filter: SearchFilter): Deferred<LyricSearchAnswer?>? =
        if (search.wanted(query, filter)) scope.async { search.answer(query) } else null

    /**
     * Shows YouTube's [rows] for [query], lifting lyrics matches as [lyrics]
     * and the clock allow.
     *
     * [showFirst] is called exactly once, with the page as it first goes up.
     * [showLifted] is called for each later change, with the full new list;
     * it should keep the list at its top. [current] is what is on screen now,
     * [mayMove] whether rows may still move under the listener.
     */
    suspend fun run(
        query: String,
        rows: List<SearchResult>,
        lyrics: Deferred<LyricSearchAnswer?>,
        startedAt: Long,
        showFirst: (List<SearchResult>) -> Unit,
        current: () -> List<SearchResult>?,
        mayMove: () -> Boolean,
        showLifted: (List<SearchResult>) -> Unit,
    ) = coroutineScope {
        val readyAt = now()
        // Left to finish even when it is too late to show: what it finds is
        // remembered, and shown when the query is searched again.
        val pageHits = background.async { page.hits(query, rows) }
        val answer = async {
            val site = lyrics.await()
            // The site's own songs hold the line: the page has nothing to add.
            val held = site != null && LyricMatcher.accepted(query, site).isNotEmpty()
            if (held) {
                site
            } else {
                PageLyrics.merged(site, withTimeoutOrNull(remaining(readyAt)) { pageHits.await() }.orEmpty())
            }
        }
        lift(query, rows, answer, startedAt, readyAt, showFirst, current, mayMove, showLifted)
        // Done with, or given up on: what has not answered by now never will in time.
        lyrics.cancel()
    }

    private suspend fun lift(
        query: String,
        rows: List<SearchResult>,
        lyrics: Deferred<LyricSearchAnswer?>,
        startedAt: Long,
        readyAt: Long,
        showFirst: (List<SearchResult>) -> Unit,
        current: () -> List<SearchResult>?,
        mayMove: () -> Boolean,
        showLifted: (List<SearchResult>) -> Unit,
    ) {
        // Wrapped, so "no answer" and "not yet" stay apart.
        class Answer(val answer: LyricSearchAnswer?)

        val early = withTimeoutOrNull(graceMs) { Answer(lyrics.await()) }
        val outcome: LyricMatcher.Outcome
        if (early != null) {
            val answer = early.answer
            val inTime = answer?.let { LyricMatcher.apply(query, it, rows) }
            log("in time ${elapsed(startedAt)}ms: " + describe(inTime, answer))
            showFirst(inTime?.rows ?: rows)
            outcome = inTime ?: return
        } else {
            showFirst(rows)
            val late = withTimeoutOrNull(remaining(readyAt)) { lyrics.await() }
            if (late == null) {
                log("no answer after ${elapsed(startedAt)}ms")
                lyrics.cancel()
                return
            }
            if (!mayMove()) {
                log("late ${elapsed(startedAt)}ms, kept for next time: results touched or replaced")
                return
            }
            val shown = current() ?: return
            outcome = LyricMatcher.apply(query, late, shown)
            log("late ${elapsed(startedAt)}ms: " + describe(outcome, late))
            if (outcome.matched > 0) showLifted(outcome.rows)
        }
        val missing = outcome.unpaired ?: return

        // The lookup is remembered even when it lands too late to show, so
        // it is never wasted: let it finish.
        val found = coroutineScope {
            val lookup = async { findSong(missing.hit) }
            withTimeoutOrNull(remaining(readyAt)) { lookup.await() }
        }
        val label = "${missing.hit.title} - ${missing.hit.artist}"
        when {
            found == null -> log("looked up $label: not found or too late (${elapsed(startedAt)}ms)")
            !mayMove() -> log("found $label at ${elapsed(startedAt)}ms, kept: results touched or replaced")
            else -> {
                val shown = current() ?: return
                log("found $label at ${elapsed(startedAt)}ms: '${found.title}' by ${found.artist}")
                showLifted(LyricMatcher.withSong(shown, found, missing))
            }
        }
    }

    /**
     * [rows] with what is remembered for [query] applied — a lyrics answer
     * that came too late to show, and a song looked up for it — or [rows]
     * itself when there is nothing, or the rows already carry a match.
     */
    fun remembered(query: String, filter: SearchFilter, rows: List<SearchResult>): List<SearchResult> {
        if (!search.wanted(query, filter)) return rows
        if (rows.any { (it as? SearchResult.Track)?.lyricMatch != null || (it as? SearchResult.TopTrack)?.lyricMatch != null }) {
            return rows
        }
        val answer = PageLyrics.merged(search.cached(query), page.cached(query)) ?: return rows
        val outcome = LyricMatcher.apply(query, answer, rows)
        val withFound = outcome.unpaired?.let { missing ->
            rememberedSong(missing.hit)?.let { LyricMatcher.withSong(outcome.rows, it, missing) }
        }
        return withFound ?: if (outcome.matched == 0) rows else outcome.rows
    }

    private fun elapsed(startedAt: Long) = now() - startedAt

    private fun remaining(readyAt: Long) = (readyAt + lateLimitMs - now()).coerceAtLeast(0L)

    /** Where page checks run, so that one still going when its search is over can finish. */
    private val background = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private fun describe(outcome: LyricMatcher.Outcome?, answer: LyricSearchAnswer?): String = when {
        answer == null -> "no answer"
        outcome == null || outcome.matched == 0 && outcome.unpaired == null ->
            "${answer.lyricHits.size} lyric hits, ${answer.titleHits.size} title hits, none holds up"
        else -> "${outcome.matched} lifted" +
            (outcome.unpaired?.let { ", to look up: ${it.hit.title} - ${it.hit.artist}" } ?: "")
    }

    private fun log(message: String) = DebugLog.d(TAG, message)

    companion object {
        /** How long YouTube's page waits for the lyrics site once it has its own answer. */
        const val GRACE_MS = 600L

        /**
         * After this long from YouTube's page being ready, a lyrics answer or
         * a looked-up song is only remembered. From the page, not the search:
         * a signed-in search can take two seconds, and the page's own songs
         * can only be checked once it is there.
         */
        const val LATE_LIMIT_MS = 4_000L

        const val TAG = "LyricMatch"

        /** The app's one instance. */
        val shared by lazy { LyricLift() }
    }
}
