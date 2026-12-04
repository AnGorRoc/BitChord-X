package com.music.bitchord.data.spotify

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaylistRefresherTest {

    private val day = PlaylistRefresher.INTERVAL_MS
    private val apple = LocalPlaylist(id = "a", title = "t", songs = emptyList(), appleId = "us/pl.abc", refreshedAt = 1_000L)

    @Test
    fun isStale_afterADay_forAppleAndSpotifyCopies() {
        assertFalse(PlaylistRefresher.isStale(apple, now = 1_000L + day - 1))
        assertTrue(PlaylistRefresher.isStale(apple, now = 1_000L + day))
        val spotify = apple.copy(appleId = null, spotifyId = "37i9dQZF1DXcBWIGoYBM5M")
        assertFalse(PlaylistRefresher.isStale(spotify, now = 1_000L + day - 1))
        assertTrue(PlaylistRefresher.isStale(spotify, now = 1_000L + day))
    }

    @Test
    fun isStale_whenNeverRefreshed_andNeverForPlaylistsMadeHere() {
        assertTrue(PlaylistRefresher.isStale(apple.copy(refreshedAt = 0L), now = 5_000L))
        val ownPlaylist = apple.copy(appleId = null)
        assertFalse(PlaylistRefresher.canRefresh(ownPlaylist))
        assertFalse(PlaylistRefresher.isStale(ownPlaylist, now = Long.MAX_VALUE))
    }

    @Test
    fun source_namesWhereTheCopyCameFrom() {
        assertEquals(PlaylistSource.Apple("us/pl.abc"), apple.source)
        assertEquals(PlaylistSource.Spotify("x1"), apple.copy(appleId = null, spotifyId = "x1").source)
        assertNull(apple.copy(appleId = null).source)
    }

    @Test
    fun toTrack_keepsSpotifyIds_andGivesIdlessRowsAStableOne() {
        val withId = PlaylistRefresher.toTrack(SpotifyImportTrack("Song", "Artist", id = "abc", durationMs = 1000))
        assertEquals("abc", withId.id)
        assertEquals(1000, withId.durationMs)
        val a = PlaylistRefresher.toTrack(SpotifyImportTrack("Local file", "Me"))
        val b = PlaylistRefresher.toTrack(SpotifyImportTrack("Local file", "Me"))
        assertEquals(a.id, b.id)
        assertTrue(a.id.startsWith("sx"))
    }
}
