package com.music.bitchord.data

import com.music.bitchord.data.model.TopPickMood
import org.junit.Assert.assertEquals
import org.junit.Test

/** The English shelf titles below are the ones YouTube returns for these categories. */
class TopPicksMoodShelfTest {

    private val sad = listOf("Bollywood sad", "Breakups & heartbreak", "Feeling sad")
    private val romance = listOf(
        "Romantic Bollywood & Indian", "Sweethearts & romance", "Pop romance",
        "Hip-hop and R&B romance", "K-Pop romance", "Hopeless romantic", "Latin romance",
    )

    private fun best(titles: List<String>, mood: TopPickMood, hints: List<String>): List<String> {
        val top = titles.maxOf { TopPicks.moodShelfScore(it, mood, hints) }
        return titles.filter { TopPicks.moodShelfScore(it, mood, hints) == top }
    }

    @Test
    fun `heartbreak finds its shelf`() {
        assertEquals(listOf("Breakups & heartbreak"), best(sad, TopPickMood.HEARTBREAK, emptyList()))
    }

    @Test
    fun `feeling blue skips another scene's shelf`() {
        val argentina = TopPicks.regionHintsFor("AR")
        assertEquals(listOf("Feeling sad"), best(sad, TopPickMood.FEELING_BLUE, argentina))
    }

    @Test
    fun `the listener's own scene still wins`() {
        assertEquals(listOf("Bollywood sad"), best(sad, TopPickMood.FEELING_BLUE, TopPicks.regionHintsFor("IN")))
        assertEquals(listOf("Latin romance"), best(romance, TopPickMood.LOVE, TopPicks.regionHintsFor("AR")))
    }

    @Test
    fun `a genre the listener plays steers the shelf`() {
        assertEquals(listOf("Hip-hop and R&B romance"), best(romance, TopPickMood.LOVE, listOf("hip hop")))
    }

    @Test
    fun `pop listeners are not taken for K-pop ones`() {
        assertEquals(0, best(romance, TopPickMood.LOVE, listOf("pop")).count { "K-Pop" in it })
    }
}
