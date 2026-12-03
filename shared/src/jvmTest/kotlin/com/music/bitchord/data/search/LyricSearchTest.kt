package com.music.bitchord.data.search

import com.music.bitchord.data.lyrics.GeniusSearch
import com.music.bitchord.data.model.LyricSearchAnswer
import com.music.bitchord.data.model.LyricSearchHit
import com.music.bitchord.data.model.SearchFilter
import kotlinx.coroutines.runBlocking
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LyricSearchTest {

    private val line = "is this the real life is this just fantasy"
    private val hit = LyricSearchHit(id = 1, title = "Bohemian Rhapsody", artist = "Queen", snippet = "Is this the real life?")
    private val found = LyricSearchAnswer(listOf(hit))
    private val nothing = LyricSearchAnswer(emptyList())

    private var clock = 1_000_000L
    private var calls = 0
    private var answer: Result<LyricSearchAnswer> = Result.success(found)
    private val search = LyricSearch(fetch = { calls++; answer }, now = { clock })

    @Test
    fun `only deliberate All and Songs searches that read like a line ask`() {
        assertTrue(search.wanted(line, SearchFilter.ALL))
        assertTrue(search.wanted(line, SearchFilter.SONGS))
        assertFalse(search.wanted(line, SearchFilter.VIDEOS))
        assertFalse(search.wanted(line, SearchFilter.ARTISTS))
        assertFalse(search.wanted("bad bunny", SearchFilter.ALL))
        assertFalse(search.wanted("bad bunny enganchado 2024 mix", SearchFilter.ALL))
    }

    @Test
    fun `switched off, nothing asks`() {
        search.enabled = { false }
        assertFalse(search.wanted(line, SearchFilter.ALL))
        search.enabled = { true }
        assertTrue(search.wanted(line, SearchFilter.ALL))
    }

    @Test
    fun `an answer is remembered for the query however it is spelled, until it expires`() = runBlocking {
        assertEquals(found, search.answer(line))
        assertEquals(found, search.answer("Is this the real life, is this just fantasy?"))
        assertEquals(1, calls)
        assertEquals(found, search.cached(line))

        clock += LyricSearch.TTL_MS + 1
        assertNull(search.cached(line))
        search.answer(line)
        assertEquals(2, calls)
    }

    @Test
    fun `an empty answer is still an answer`() = runBlocking {
        answer = Result.success(nothing)
        assertEquals(nothing, search.answer(line))
        assertEquals(nothing, search.answer(line))
        assertEquals(1, calls)
    }

    @Test
    fun `a failure is no answer and is asked again next time`() = runBlocking {
        answer = Result.failure(IOException("offline"))
        assertNull(search.answer(line))
        assertNull(search.answer(line))
        assertEquals(2, calls)
    }

    @Test
    fun `a refusal pauses all asking for a while`() = runBlocking {
        answer = Result.failure(GeniusSearch.Refused(403))
        assertNull(search.answer(line))
        answer = Result.success(found)
        assertNull(search.answer("never gonna give you up never gonna let you down"))
        assertEquals(1, calls)

        clock += LyricSearch.PAUSE_MS + 1
        assertEquals(found, search.answer(line))
        assertEquals(2, calls)
    }
}
