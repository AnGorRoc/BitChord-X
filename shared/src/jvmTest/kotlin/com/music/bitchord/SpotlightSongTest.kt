package com.music.bitchord

import com.music.bitchord.data.model.HomeShelf
import com.music.bitchord.data.model.ShelfItem
import com.music.bitchord.data.model.ShelfLayout
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.model.selectSpotlightSong
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SpotlightSongTest {

    private fun track(videoId: String, artist: String = "Artist") = ShelfItem(
        title = "Song $videoId",
        subtitle = artist,
        thumbnailUrl = "https://example.com/$videoId.jpg",
        videoId = videoId,
        browseId = null,
    )

    private fun shelf(
        title: String,
        vararg ids: String,
        layout: ShelfLayout = ShelfLayout.CARDS,
        tail: Boolean = false,
        personal: Boolean = false,
    ) = HomeShelf(title = title, items = ids.map { track(it) }, layout = layout, tail = tail, personal = personal)

    @Test
    fun `takes YouTube's first recommendation, whatever its shelf is called`() {
        val shelves = listOf(
            shelf("Selección rápida", "quick1", "quick2", layout = ShelfLayout.LIST),
            shelf("New releases", "new1"),
            shelf("Top charts", "top1"),
        )

        assertEquals("quick1", selectSpotlightSong(shelves)?.videoId)
    }

    @Test
    fun `excludes the current song and what history shelves hold`() {
        val shelves = listOf(
            shelf("Recents", "heard1", "heard2", layout = ShelfLayout.LIST),
            shelf("Quick picks", "playing", "heard2", "fresh", layout = ShelfLayout.LIST),
        )
        val playing = Song(videoId = "playing", title = "Now", artist = "Artist", thumbnailUrl = null)

        assertEquals("fresh", selectSpotlightSong(shelves, currentSong = playing)?.videoId)
    }

    @Test
    fun `shelves this app adds come after YouTube's own`() {
        val shelves = listOf(
            shelf("Continue listening", "mine", personal = true),
            shelf("Quick picks", "yt1", layout = ShelfLayout.LIST),
            shelf("Trending", "borrowed", tail = true),
        )

        assertEquals("yt1", selectSpotlightSong(shelves)?.videoId)
    }

    @Test
    fun `falls back to a borrowed shelf when YouTube's feed has nothing unplayed`() {
        val shelves = listOf(
            shelf("Quick picks", "a", layout = ShelfLayout.LIST),
            shelf("Trending", "borrowed", tail = true),
        )

        assertEquals("borrowed", selectSpotlightSong(shelves, avoid = setOf("a"))?.videoId)
    }

    @Test
    fun `gracefully handles empty feeds`() {
        assertNull(selectSpotlightSong(listOf(shelf("Empty"))))
    }
}
