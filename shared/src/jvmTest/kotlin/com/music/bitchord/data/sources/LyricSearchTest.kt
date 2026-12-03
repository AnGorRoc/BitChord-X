package com.music.bitchord.data.sources

import com.music.bitchord.data.model.ArtistRef
import com.music.bitchord.data.model.BrowseItem
import com.music.bitchord.data.model.BrowseType
import com.music.bitchord.data.model.SearchResult
import com.music.bitchord.data.model.Song
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The rows below are the ones YouTube Music answered with (hl=es, gl=AR). */
class LyricSearchTest {

    private fun song(id: String, title: String, artist: String, video: Boolean = false, duration: String? = null) =
        Song(
            videoId = id,
            title = title,
            artist = artist,
            thumbnailUrl = null,
            durationText = duration,
            artists = listOf(ArtistRef(artist)),
            isVideo = video,
        )

    private fun track(id: String, title: String, artist: String) = SearchResult.Track(song(id, title, artist))

    private fun artistCard(name: String) =
        SearchResult.Browse(BrowseItem("UC$name", name, "Artista • 13,7 M usuarios mensuales", null, BrowseType.ARTIST))

    private val bohemianVideo = song("vQueen", "Bohemian Rhapsody (Digital Remaster)", "Queen", video = true, duration = "6:00")
    private val bohemianSong = song("aQueen", "Bohemian Rhapsody", "Queen")

    @Test
    fun `a line of lyrics is told apart from a title or a name`() {
        val queen = listOf(track("aQueen", "Bohemian Rhapsody", "Queen"), artistCard("Queen"))
        assertTrue(LyricSearch.isLyricLine("is this the real life is this just fantasy", queen, bohemianVideo))

        val soda = listOf(artistCard("Soda Stereo"), track("p", "Persiana Americana", "Soda Stereo"))
        assertTrue(LyricSearch.isLyricLine("persiana americana yo te prefiero", soda, null))
        assertFalse(LyricSearch.isLyricLine("soda stereo persiana americana", soda, null))

        // Fewer than four words is never a lyric, however little it matches.
        assertFalse(LyricSearch.isLyricLine("hola que tal", queen, null))
    }

    @Test
    fun `the query's words are matched without accents or case`() {
        val temblor = listOf(track("t", "Cuando Pase El Temblor (Remasterizado 2007)", "Soda Stereo"))
        assertFalse(LyricSearch.isLyricLine("CUÁNDO pase el temblor despiértame", temblor, null))
    }

    @Test
    fun `the top video is swapped for its own song`() {
        val candidates = listOf(song("x", "Queen", "Queen"), bohemianSong)
        assertEquals(bohemianSong, LyricSearch.songVersionOf(bohemianVideo, candidates))
    }

    @Test
    fun `a video with no song of its own on the page swaps for nothing`() {
        val attaque = song("vAtt", "Porque te vas...", "Attaque 77", video = true, duration = "2:57")
        val others = listOf(song("g", "Por Que te Vas", "Gaby Moreno"), song("j", "Porque te vas", "Jeanette"))
        assertNull(LyricSearch.songVersionOf(attaque, others))
    }

    @Test
    fun `the top song goes first and the songs tab is added under the first row`() {
        val all = listOf(
            artistCard("Queen"),
            SearchResult.Track(bohemianSong),
            track("live", "Bohemian Rhapsody (Live at Rock Montreal)", "Queen"),
        )
        val songsTab = listOf(
            track("aQueen", "Bohemian Rhapsody", "Queen"),
            track("rh", "Everything In Its Right Place", "Radiohead"),
            track("kp", "Legendary Lovers", "Katy Perry"),
            track("kw", "OUT OF MY MIND", "Kanye West"),
            track("ep", "Just a Man", "Jorge Rivera-Herrans"),
        )

        val merged = LyricSearch.merge(all, bohemianSong, songsTab)

        assertEquals(SearchResult.TopTrack(bohemianSong), merged[0])
        val songIds = merged.mapNotNull {
            (it as? SearchResult.Track)?.song?.videoId ?: (it as? SearchResult.TopTrack)?.song?.videoId
        }
        assertEquals(1, songIds.count { it == "aQueen" })
        assertEquals(listOf("rh", "kp", "kw"), merged.subList(2, 5).map { (it as SearchResult.Track).song.videoId })
        assertEquals(6, merged.size)
    }

    @Test
    fun `a songs-tab copy of a song already listed is not added again`() {
        val all = listOf(track("ml", "De Música Ligera (Remasterizado 2007)", "Soda Stereo"))
        val songsTab = listOf(
            track("mlLive", "De Música Ligera (Remasterizado 2007)", "Soda Stereo"),
            track("med", "Médium", "Gustavo Cerati"),
        )
        val merged = LyricSearch.merge(all, null, songsTab)
        assertEquals(listOf("ml", "med"), merged.map { (it as SearchResult.Track).song.videoId })
    }

    @Test
    fun `jeanette, found only in the songs tab, now reaches the list`() {
        val all = listOf(track("g", "Por Que te Vas", "Gaby Moreno"), track("x", "Otra", "Alguien"))
        val songsTab = listOf(
            track("jv", "A Donde Va El Viento", "Julieta Venegas"),
            track("tm", "Son Lágrimas por Tu Recuerdo", "Tormenta"),
            track("jea", "Porque te vas", "Jeanette"),
        )
        val merged = LyricSearch.merge(all, null, songsTab)
        assertTrue(merged.any { (it as? SearchResult.Track)?.song?.videoId == "jea" })
    }
}
