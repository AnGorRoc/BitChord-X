package com.music.bitchord.data

import com.music.bitchord.data.DailyDiscovery.Kind
import com.music.bitchord.data.DailyDiscovery.Moment
import com.music.bitchord.data.DailyDiscovery.Target
import com.music.bitchord.data.model.MoodGenre
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class DailyDiscoveryTest {

    private fun cat(title: String) = MoodGenre(title = title, browseId = "FEmusic_moods_and_genres_category", params = title)

    // YouTube's Explore list in Spanish, as the API returns it.
    private val categories = listOf(
        "Calma", "Concentración", "Dormir", "Ejercicio", "Energía", "Fiesta", "Gaming", "Romance",
        "Sentirse bien", "Transporte", "Triste", "Africana", "Árabe", "Bachata", "Blues",
        "Bollywood e India", "Brasileña", "Clásica", "Country", "Cristiana y góspel", "Cumbia",
        "Dance y electrónica", "Folk y tradicional", "Hip-hop", "Hiphop en español",
        "Indie y alternativa", "Jazz", "K-Pop", "Metal", "Música mexicana", "Pop", "Pop japonés",
        "Pop Latino", "R&B y soul", "Reggae y caribeña", "Rock", "Rock argentino",
        "Rock en español", "Tropical", "Urbano", "Vallenato",
    ).map(::cat)

    private val rockListener = ListenerTaste.Snapshot(genres = mapOf("rock" to 1.0, "alternative rock" to 0.5))

    // A Friday night in March.
    private val fridayNight = LocalDateTime.of(2027, 3, 12, 22, 0)

    private fun compose(
        taste: ListenerTaste.Snapshot = rockListener,
        now: LocalDateTime = fridayNight,
        seed: Int = 7,
        rates: Map<Kind, Double> = emptyMap(),
    ) = runBlocking {
        DailyDiscovery.compose(
            categories, taste, region = "AR", now = now, seed = seed, rates = rates,
            fetchFansAlso = { null },
            fetchWorld = { DailyDiscovery.Card(Kind.AROUND_THE_WORLD, "BR", target = Target.Chart("BR", emptyList())) },
            artwork = { it },
        )
    }

    @Test
    fun `the moment follows the day and the hour`() {
        assertEquals(Moment.FRIDAY_NIGHT, DailyDiscovery.momentOf(fridayNight))
        assertEquals(Moment.MONDAY, DailyDiscovery.momentOf(LocalDateTime.of(2027, 3, 8, 9, 0)))
        assertEquals(Moment.SUNDAY, DailyDiscovery.momentOf(LocalDateTime.of(2027, 3, 14, 16, 0)))
        assertEquals(Moment.LATE_NIGHT, DailyDiscovery.momentOf(LocalDateTime.of(2027, 3, 10, 3, 0)))
        assertEquals(Moment.HOLIDAYS, DailyDiscovery.momentOf(LocalDateTime.of(2026, 12, 24, 20, 0)))
    }

    @Test
    fun `a row leads with the moment and the listener's own ground`() {
        val row = compose()
        assertEquals(5, row.cards.size)
        assertEquals(Kind.MOMENT, row.cards[0].kind)
        assertTrue(row.cards[0].title in listOf("Fiesta", "Energía"))
        assertEquals(Kind.HOME_GROUND, row.cards[1].kind)
        assertTrue(row.cards[1].title in listOf("Rock", "Rock argentino", "Rock en español", "Indie y alternativa"))
    }

    @Test
    fun `no category appears twice`() {
        repeat(30) { seed ->
            val titles = compose(seed = seed).cards.map { it.title }
            assertEquals(titles.distinct(), titles)
        }
    }

    @Test
    fun `next door is a step from the listener's genres, new territory is unplayed`() {
        repeat(30) { seed ->
            compose(seed = seed).cards.forEach { card ->
                val genres = ListenerTaste.genresOfCategory(card.title).orEmpty()
                when (card.kind) {
                    Kind.NEXT_DOOR -> assertTrue(card.title, genres.any { it in setOf("blues", "indie rock", "hard rock", "psychedelic", "shoegaze", "post punk", "grunge") })
                    Kind.NEW_TERRITORY -> assertFalse(card.title, genres.any { it in rockListener.genres })
                    else -> Unit
                }
            }
        }
    }

    @Test
    fun `without a taste the row still opens doors`() {
        val row = compose(taste = ListenerTaste.Snapshot())
        assertEquals(5, row.cards.size)
        assertEquals(Kind.MOMENT, row.cards.first().kind)
        assertFalse(row.cards.any { it.kind == Kind.HOME_GROUND || it.kind == Kind.NEXT_DOOR })
    }

    @Test
    fun `the same day gives the same row`() {
        assertEquals(compose(seed = 42).cards, compose(seed = 42).cards)
    }

    @Test
    fun `a kind the listener keeps opening comes up more`() {
        fun count(rates: Map<Kind, Double>) = (0 until 200).count { seed ->
            compose(seed = seed, rates = rates).cards.any { it.kind == Kind.AROUND_THE_WORLD }
        }
        val neutral = Kind.entries.associateWith { 0.5 }
        val loves = neutral + (Kind.AROUND_THE_WORLD to 2.0)
        assertTrue(count(loves) > count(neutral))
    }
}
