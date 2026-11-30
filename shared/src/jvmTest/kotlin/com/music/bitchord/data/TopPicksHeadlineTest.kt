package com.music.bitchord.data

import com.music.bitchord.data.model.TopPickHeadline
import java.time.LocalDateTime
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TopPicksHeadlineTest {

    // A Wednesday, mid-afternoon.
    private val afternoon = LocalDateTime.of(2026, 11, 25, 15, 0)

    @Test
    fun `back after days away and a new release come first`() {
        val order = TopPicks.headlineOrder(
            afternoon,
            away = true,
            available = setOf(TopPickHeadline.WELCOME_BACK, TopPickHeadline.NEW_RELEASE),
            previous = null,
        )
        assertEquals(listOf(TopPickHeadline.WELCOME_BACK, TopPickHeadline.NEW_RELEASE), order.take(2))
    }

    @Test
    fun `the last greeting shown is never the first one tried again`() {
        repeat(50) { seed ->
            val order = TopPicks.headlineOrder(
                afternoon,
                away = false,
                available = setOf(TopPickHeadline.CONTINUE_ARTIST, TopPickHeadline.SONG_OF_WEEK),
                previous = TopPickHeadline.CONTINUE_ARTIST,
                random = Random(seed),
            )
            assertNotEquals(TopPickHeadline.CONTINUE_ARTIST, order.first())
        }
    }

    @Test
    fun `only greetings with something behind them are offered, and the hour's always is`() {
        val order = TopPicks.headlineOrder(afternoon, away = false, available = emptySet(), previous = null)
        assertFalse(TopPickHeadline.CONTINUE_ARTIST in order)
        assertFalse(TopPickHeadline.FRIDAY in order)
        assertTrue(TopPickHeadline.AFTERNOON in order)
        assertEquals(order.distinct(), order)
    }
}
