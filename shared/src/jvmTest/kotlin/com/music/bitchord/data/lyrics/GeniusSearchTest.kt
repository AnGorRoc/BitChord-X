package com.music.bitchord.data.lyrics

import com.music.bitchord.data.model.LyricSearchHit
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Reads real Genius multi-search answers, captured December 2026 and trimmed
 * to the fields the parser reads (`resources/genius/lyric-search.json`).
 */
class GeniusSearchTest {

    private val fixtures: Map<String, String> by lazy {
        val text = checkNotNull(javaClass.getResource("/genius/lyric-search.json")).readText()
        Json.parseToJsonElement(text).jsonArray.associate { entry ->
            val obj = entry.jsonObject
            obj["query"]!!.jsonPrimitive.content to obj["response"]!!.toString()
        }
    }

    private fun hits(query: String): List<LyricSearchHit> =
        GeniusSearch.parseLyricHits(checkNotNull(fixtures[query]) { "no fixture for '$query'" })

    private fun LyricSearchHit.matchedText(): String =
        matchedRanges.joinToString(" ") { snippet.substring(it) }

    @Test
    fun `a sung line finds the song with its snippet, ranges and counters`() {
        val top = hits("is this the real life is this just fantasy").first()

        assertEquals("Bohemian Rhapsody", top.title)
        assertEquals("Queen", top.artist)
        assertTrue(top.snippet.startsWith("Is this the real life? Is this just fantasy?"))
        assertEquals("Is this the real life Is this just fantasy", top.matchedText())
        assertEquals(9, top.matchedWords)
        assertEquals(9, top.exactWords)
        assertEquals(0, top.typos)
        assertTrue((top.pageviews ?: 0) > 1_000_000)
        assertNotNull(top.path)
    }

    @Test
    fun `hits keep the site's order`() {
        val titles = hits("never gonna give you up never gonna let you down").take(2).map { "${it.title} - ${it.artist}" }
        assertEquals(listOf("Never Gonna Give You Up - Rick Astley", "Betty (Get Money) - Yung Gravy"), titles)
    }

    @Test
    fun `a forgiven typo is reported as one`() {
        val top = hits("is this the reel life just fantasy").first()
        assertEquals("Bohemian Rhapsody", top.title)
        assertEquals(1, top.typos)
    }

    @Test
    fun `accented lyrics keep their ranges on the right words`() {
        val lavoe = hits("tu amor es un periodico de ayer").first { it.artist == "Héctor Lavoe" }
        assertTrue(lavoe.matchedText().startsWith("Tu amor es un periódico de ayer"))
    }

    @Test
    fun `hits without a lyrics snippet are left out and every range fits its snippet`() {
        fixtures.keys.forEach { query ->
            hits(query).forEach { hit ->
                assertTrue(hit.snippet.isNotBlank(), "blank snippet for '$query'")
                hit.matchedRanges.zipWithNext().forEach { (a, b) -> assertTrue(a.last < b.first) }
                hit.matchedRanges.forEach { assertTrue(it.last < hit.snippet.length) }
            }
        }
    }

    @Test
    fun `responses with no lyric section, or a malformed hit, read as nothing rather than failing`() {
        assertEquals(emptyList(), GeniusSearch.parseLyricHits("""{"meta":{"status":200},"response":{"sections":[]}}"""))
        val odd = """{"response":{"sections":[{"type":"lyric","hits":[
            {"type":"artist","result":{"id":1,"name":"X"}},
            {"type":"song","result":{"id":2,"title":"T","primary_artist":{"name":"A"}},
             "highlights":[{"property":"lyrics","value":"la la","ranges":[{"start":3,"end":99},{"start":0,"end":2}]}]}
        ]}]}}"""
        val parsed = GeniusSearch.parseLyricHits(odd)
        assertEquals(1, parsed.size)
        assertEquals(listOf(0 until 2), parsed.single().matchedRanges)
    }
}
