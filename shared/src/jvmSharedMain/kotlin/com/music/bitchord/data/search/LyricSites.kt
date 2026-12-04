package com.music.bitchord.data.search

import com.music.bitchord.data.DebugLog
import com.music.bitchord.data.lyrics.GeniusSearch
import com.music.bitchord.data.lyrics.Musixmatch
import com.music.bitchord.data.model.LyricSearchAnswer
import com.music.bitchord.data.model.LyricSearchHit
import com.music.bitchord.data.sources.TrackMatcher
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import java.io.IOException

/**
 * The lyrics sites a typed line is looked up on: Genius, and Musixmatch when
 * Genius has nothing that holds the line.
 *
 * Genius leads: its hits come with page views, the popularity that tells a
 * famous song from a small one quoting it, and its search ranks well.
 * Musixmatch has songs Genius misses, but its lyrics search ranks poorly (for
 * "que paso mi barbie" its first songs merely share a word or two), so its
 * songs are only a fallback ([LyricSearchAnswer.fallbackHits]), judged after
 * Genius's and after the songs on YouTube's own page ([merged]). When Genius
 * already holds the line, Musixmatch is not waited for.
 *
 * Each site that refuses or fails is left alone for [PAUSE_MS] on its own,
 * while the other keeps answering; the search fails only when neither does.
 */
class LyricSites(
    private val genius: suspend (String) -> Result<LyricSearchAnswer> = GeniusSearch::search,
    private val musixmatch: suspend (String) -> List<LyricSearchHit>? = Musixmatch::searchByLyrics,
    private val now: () -> Long = System::currentTimeMillis,
) {
    @Volatile
    private var geniusPausedUntil = 0L

    @Volatile
    private var musixmatchPausedUntil = 0L

    suspend fun search(query: String): Result<LyricSearchAnswer> = coroutineScope {
        val at = now()
        val fromMusixmatch = async {
            if (at < musixmatchPausedUntil) {
                null
            } else {
                musixmatch(query).also { if (it == null) musixmatchPausedUntil = at + PAUSE_MS }
            }
        }
        val geniusResult = if (at < geniusPausedUntil) null else genius(query)
        geniusResult?.exceptionOrNull()?.let { failure ->
            if (failure is CancellationException) throw failure
            if (failure is GeniusSearch.Refused) geniusPausedUntil = at + PAUSE_MS
        }
        val geniusAnswer = geniusResult?.getOrNull()
        if (geniusAnswer != null && LyricMatcher.accepted(query, geniusAnswer).isNotEmpty()) {
            DebugLog.d(LyricLift.TAG, "Genius holds the line (${geniusAnswer.lyricHits.size} hits); Musixmatch not waited for")
            fromMusixmatch.cancel()
            return@coroutineScope Result.success(geniusAnswer)
        }
        val musixmatchHits = fromMusixmatch.await()
        DebugLog.d(
            LyricLift.TAG,
            "Genius: ${geniusAnswer?.lyricHits?.size ?: "no answer"}, " +
                "Musixmatch: ${musixmatchHits?.size ?: "no answer"} after ${now() - at}ms",
        )
        when {
            geniusAnswer == null && musixmatchHits == null ->
                // Not Genius's own refusal: the pauses are kept here, per site.
                Result.failure(IOException("no lyrics site answered", geniusResult?.exceptionOrNull()))
            else -> Result.success(
                LyricSearchAnswer(
                    lyricHits = geniusAnswer?.lyricHits.orEmpty(),
                    titleHits = geniusAnswer?.titleHits.orEmpty(),
                    fallbackHits = musixmatchHits.orEmpty().filterNot { it.isIn(geniusAnswer?.lyricHits.orEmpty()) },
                ),
            )
        }
    }

    companion object {
        const val PAUSE_MS = 10L * 60 * 1000

        /** The app's one instance. */
        val shared = LyricSites()

        /**
         * [answer] with [pageHits], the songs on YouTube's page whose lyrics
         * hold the line, between the site's own hits and its fallback ones,
         * less the songs already there; an answer of their own when the
         * sites gave none.
         */
        fun merged(answer: LyricSearchAnswer?, pageHits: List<LyricSearchHit>): LyricSearchAnswer? {
            if (pageHits.isEmpty()) return answer
            val site = answer?.lyricHits.orEmpty()
            val page = pageHits.filterNot { it.isIn(site) }
            return LyricSearchAnswer(
                lyricHits = site + page,
                titleHits = answer?.titleHits.orEmpty(),
                fallbackHits = answer?.fallbackHits.orEmpty().filterNot { it.isIn(page) },
            )
        }

        /** Whether [hits] has this song: the same title and a shared artist. */
        private fun LyricSearchHit.isIn(hits: List<LyricSearchHit>): Boolean {
            val core = TrackMatcher.parseTitle(title, artist).core
            return hits.any {
                TrackMatcher.parseTitle(it.title, it.artist).core == core && TrackMatcher.sharesArtist(it.artist, artist)
            }
        }
    }
}
