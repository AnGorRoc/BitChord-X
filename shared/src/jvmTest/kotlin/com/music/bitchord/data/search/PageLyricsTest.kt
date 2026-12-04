package com.music.bitchord.data.search

import com.music.bitchord.data.model.LyricSearchAnswer
import com.music.bitchord.data.model.LyricSearchHit
import com.music.bitchord.data.model.SearchResult
import com.music.bitchord.data.model.Song
import kotlinx.coroutines.runBlocking
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals

class PageLyricsTest {

    private fun hit(id: Long, title: String, artist: String) =
        LyricSearchHit(id = id, title = title, artist = artist, snippet = "words")

    @Test
    fun `the page's songs follow the lyrics site's own, once each`() {
        val queen = hit(1, "Bohemian Rhapsody", "Queen")
        val again = hit(2, "Bohemian Rhapsody (Official Video)", "Queen")
        val laB = hit(3, "La B Es de Bellaka", "Pablito Mix")
        val merged = PageLyrics.merged(LyricSearchAnswer(listOf(queen)), listOf(again, laB))!!
        assertEquals(listOf(1L, 3L), merged.lyricHits.map { it.id })
        assertEquals(listOf(3L), PageLyrics.merged(null, listOf(laB))!!.lyricHits.map { it.id })
    }

    @Test
    fun `lyrics LRCLIB could not give are asked for again, not taken for none`() = runBlocking {
        val laB = Song(videoId = "lb", title = "La B Es de Bellaka", artist = "Pablito Mix", thumbnailUrl = null)
        var refused = true
        var asked = 0
        val page = PageLyrics(fetch = {
            asked++
            if (refused) Result.failure(IOException("429")) else Result.success("¿Qué pasó, mi Barbie?\n¿Ya dejaste a tu Ken?")
        })
        val rows = listOf(SearchResult.Track(laB))
        assertEquals(emptyList(), page.hits("que paso mi barbie", rows))
        refused = false
        assertEquals(listOf("La B Es de Bellaka"), page.hits("que paso mi barbie", rows).map { it.title })
        page.hits("que paso mi barbie", rows)
        assertEquals(2, asked)
    }
}
