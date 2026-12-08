package com.music.bitchord.playback

import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SearchLinkResolverTest {

    @Test
    fun formatTitleArtistCombinesTitleAndArtist() {
        assertEquals(
            "Blinding Lights The Weeknd",
            SearchLinkResolver.formatTitleArtist("Blinding Lights", "The Weeknd"),
        )
    }

    @Test
    fun formatTitleArtistStripsTopicSuffixAndAvoidsDuplicateArtist() {
        assertEquals(
            "Blinding Lights The Weeknd",
            SearchLinkResolver.formatTitleArtist("Blinding Lights", "The Weeknd - Topic"),
        )
        assertEquals(
            "The Weeknd - Blinding Lights",
            SearchLinkResolver.formatTitleArtist("The Weeknd - Blinding Lights", "The Weeknd"),
        )
        assertEquals(
            "Some Video",
            SearchLinkResolver.formatTitleArtist("Some Video", "YouTube"),
        )
        assertNull(SearchLinkResolver.formatTitleArtist("   ", "The Weeknd"))
    }

    @Test
    fun resolvesYouTubeMusicTrackLink() = runBlocking {
        val resolver = SearchLinkResolver(
            resolveTrack = { videoId ->
                assertEquals("dQw4w9WgXcQ", videoId)
                "Never Gonna Give You Up Rick Astley"
            },
        )
        assertEquals(
            "Never Gonna Give You Up Rick Astley",
            resolver.resolveText("https://music.youtube.com/watch?v=dQw4w9WgXcQ&si=xyz"),
        )
        assertEquals(
            "Never Gonna Give You Up Rick Astley",
            resolver.resolveText("https://youtu.be/dQw4w9WgXcQ"),
        )
    }

    @Test
    fun resolvesYouTubeMusicArtistAndCollectionLinks() = runBlocking {
        val resolver = SearchLinkResolver(
            resolveArtist = { id ->
                assertEquals("UC12345", id)
                "Daft Punk"
            },
            resolveCollection = { id ->
                assertEquals("VLOLAK5uy_abc", id)
                "Discovery Daft Punk"
            },
        )
        assertEquals(
            "Daft Punk",
            resolver.resolveText("https://music.youtube.com/channel/UC12345"),
        )
        assertEquals(
            "Discovery Daft Punk",
            resolver.resolveText("https://music.youtube.com/playlist?list=OLAK5uy_abc"),
        )
    }

    @Test
    fun resolvesYouTubeSearchLinkDirectly() = runBlocking {
        val resolver = SearchLinkResolver()
        assertEquals(
            "Starboy The Weeknd",
            resolver.resolveText("https://music.youtube.com/search?q=Starboy%20The%20Weeknd"),
        )
    }

    @Test
    fun resolvesExternalPlatformLinkWithShareText() = runBlocking {
        val resolver = SearchLinkResolver(
            resolveExternal = { url ->
                assertEquals("https://open.spotify.com/track/0VjIjW4GlUZAMYd2vXMi3b", url)
                "Blinding Lights The Weeknd"
            },
        )
        assertEquals(
            "Blinding Lights The Weeknd",
            resolver.resolveText("Check this out https://open.spotify.com/track/0VjIjW4GlUZAMYd2vXMi3b"),
        )
    }

    @Test
    fun ignoresPlainTextAndUnsupportedLinks() = runBlocking {
        val resolver = SearchLinkResolver()
        assertNull(resolver.resolveText("blinding lights the weeknd"))
        assertNull(resolver.resolveText("https://example.com/not-a-music-service"))
    }

    @Test
    fun timesOutSlowLinkResolution() = runBlocking {
        val resolver = SearchLinkResolver(
            resolveExternal = {
                delay(10_000)
                "Song Artist"
            },
            timeoutMs = 50L,
        )
        assertNull(resolver.resolveText("https://open.spotify.com/track/abc"))
    }
}
