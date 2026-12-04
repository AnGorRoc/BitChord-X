package com.music.bitchord.data.search

import com.music.bitchord.data.model.LyricSearchAnswer
import com.music.bitchord.data.model.LyricSearchHit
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
}
