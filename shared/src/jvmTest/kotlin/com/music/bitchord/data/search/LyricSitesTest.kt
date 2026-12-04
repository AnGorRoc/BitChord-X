package com.music.bitchord.data.search

import com.music.bitchord.data.lyrics.GeniusSearch
import com.music.bitchord.data.model.LyricSearchAnswer
import com.music.bitchord.data.model.LyricSearchHit
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LyricSitesTest {

    private fun hit(id: Long, title: String, artist: String, views: Long? = null) =
        LyricSearchHit(id = id, title = title, artist = artist, pageviews = views, snippet = "words")

    private val queen = hit(1, "Bohemian Rhapsody", "Queen", views = 5_000_000)
    private val laB = hit(2, "La B Es de Bellaka", "Suzuki")

    private var clock = 0L
    private var geniusCalls = 0
    private var musixmatchCalls = 0

    private fun sites(
        genius: Result<LyricSearchAnswer>,
        musixmatch: List<LyricSearchHit>?,
    ) = LyricSites(
        genius = { geniusCalls++; genius },
        musixmatch = { musixmatchCalls++; musixmatch },
        now = { clock },
    )

    @Test
    fun `Musixmatch's songs are a fallback after Genius's, less the ones Genius has`() = runBlocking {
        val again = hit(9, "Bohemian Rhapsody (Remastered 2011)", "Queen")
        val answer = sites(Result.success(LyricSearchAnswer(listOf(queen))), listOf(again, laB))
            .search("q").getOrThrow()
        assertEquals(listOf(1L), answer.lyricHits.map { it.id })
        assertEquals(listOf(2L), answer.fallbackHits.map { it.id })
    }

    @Test
    fun `Musixmatch is not waited for when Genius holds the line`() = runBlocking {
        val line = "is this the real life is this just fantasy"
        val holding = queen.copy(snippet = "Is this the real life?\nIs this just fantasy?")
        val sites = LyricSites(
            genius = { Result.success(LyricSearchAnswer(listOf(holding))) },
            musixmatch = { awaitCancellation() },
        )
        val answer = withTimeout(2_000) { sites.search(line).getOrThrow() }
        assertEquals(listOf(holding), answer.lyricHits)
        assertTrue(answer.fallbackHits.isEmpty())
    }

    @Test
    fun `one site answering is enough`() = runBlocking {
        val answer = sites(Result.failure(GeniusSearch.Refused(403)), listOf(laB)).search("q").getOrThrow()
        assertEquals(listOf(laB), answer.fallbackHits)
    }

    @Test
    fun `the page's songs go between the site's own and its fallback, once each`() {
        val onPage = hit(3, "La B Es de Bellaka (Official Video)", "Suzuki")
        val other = hit(4, "Barbie Gyal", "MADE")
        val merged = LyricSites.merged(
            LyricSearchAnswer(listOf(queen), fallbackHits = listOf(laB, other)),
            listOf(onPage),
        )!!
        assertEquals(listOf(1L, 3L), merged.lyricHits.map { it.id })
        assertEquals(listOf(4L), merged.fallbackHits.map { it.id })
        assertEquals(listOf(3L), LyricSites.merged(null, listOf(onPage))!!.lyricHits.map { it.id })
    }

    @Test
    fun `the search fails only when neither site answers, and not as Genius's refusal`() = runBlocking {
        val failure = sites(Result.failure(GeniusSearch.Refused(403)), null).search("q").exceptionOrNull()
        assertTrue(failure != null && failure !is GeniusSearch.Refused)
    }

    @Test
    fun `a site that refused or failed is left alone for a while, the other still asked`() = runBlocking {
        val sites = sites(Result.failure(GeniusSearch.Refused(403)), null)
        sites.search("q")
        clock += 60_000
        sites.search("q")
        assertEquals(1, geniusCalls)
        assertEquals(1, musixmatchCalls)
        clock += LyricSites.PAUSE_MS
        sites.search("q")
        assertEquals(2, geniusCalls)
        assertEquals(2, musixmatchCalls)
    }
}
