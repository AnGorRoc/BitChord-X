package com.music.bitchord.data

import com.music.bitchord.data.model.MoodGenre
import com.music.bitchord.data.model.MoodGenreSection
import org.junit.Assert.assertEquals
import org.junit.Test

class ListenerTasteTest {

    private fun cat(title: String) = MoodGenre(title = title, browseId = "FEmusic_moods_and_genres_category", params = title)

    // As YouTube returns the page: two sections, each alphabetical.
    private val page = listOf(
        MoodGenreSection("Estados de ánimo y momentos", listOf(cat("Calma"), cat("Fiesta"), cat("Triste"))),
        MoodGenreSection("Géneros", listOf(cat("Árabe"), cat("Bollywood e India"), cat("Hip-hop"), cat("Rock"), cat("Urbano"))),
    )

    private fun order(genres: Map<String, Double>, sections: List<MoodGenreSection> = page) =
        ListenerTaste.orderCategories(sections, ListenerTaste.Snapshot(genres = genres)).map { it.title }

    @Test
    fun `without a taste the order is YouTube's`() {
        assertEquals(page.flatMap { it.items }.map { it.title }, order(emptyMap()))
    }

    @Test
    fun `played genres come first, most played first, ties and the rest in YouTube's order`() {
        assertEquals(
            listOf("Rock", "Fiesta", "Urbano", "Calma", "Triste", "Árabe", "Bollywood e India", "Hip-hop"),
            order(mapOf("rock" to 1.0, "reggaeton" to 0.6, "trap" to 0.1)),
        )
    }

    @Test
    fun `no category is pushed below one the listener has never played`() {
        val out = order(mapOf("bollywood" to 1.0))
        assertEquals("Bollywood e India", out.first())
        assertEquals(listOf("Calma", "Fiesta", "Triste", "Árabe", "Hip-hop", "Rock", "Urbano"), out.drop(1))
    }

    @Test
    fun `YouTube's own section for the account stays first`() {
        val forYou = MoodGenreSection("Para ti", listOf(cat("Triste"), cat("Árabe")))
        val out = order(mapOf("rock" to 1.0), listOf(forYou) + page)
        assertEquals(listOf("Triste", "Árabe", "Rock"), out.take(3))
    }

    @Test
    fun `categories are read in English too`() {
        assertEquals(1.0, ListenerTaste.weightOfTitle("Dance & electronic", mapOf("techno" to 1.0)), 0.0)
        assertEquals(1.0, ListenerTaste.weightOfTitle("Música mexicana", mapOf("latin" to 1.0)), 0.0)
        assertEquals(1.0, ListenerTaste.weightOfTitle("R&B y soul", mapOf(ListenerTaste.canonicalGenre("R&B") to 1.0)), 0.0)
    }
}
