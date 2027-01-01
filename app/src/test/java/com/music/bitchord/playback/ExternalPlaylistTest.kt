package com.music.bitchord.playback

import com.music.bitchord.data.model.Song
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExternalPlaylistTest {

    // ── URL parsing across providers ──────────────────────────────────────

    @Test
    fun parsesSpotifyPlaylistLinks() {
        val id = "37i9dQZF1DXcBWIGoYBM5M"
        val std = ExternalPlaylist.parseRef("https://open.spotify.com/playlist/$id?si=abc123")
        assertEquals(ExternalPlaylistProvider.SPOTIFY, std?.provider)
        assertEquals(id, std?.id)
        assertEquals("${EXTERNAL_PLAYLIST_PREFIX}spotify:$id", std?.browseId)

        val intl = ExternalPlaylist.parseRef("https://open.spotify.com/intl-es/playlist/$id")
        assertEquals(id, intl?.id)

        val userPath = ExternalPlaylist.parseRef("https://open.spotify.com/user/spotify/playlist/$id")
        assertEquals(id, userPath?.id)

        val uri = ExternalPlaylist.parseRef("spotify:playlist:$id")
        assertEquals(ExternalPlaylistProvider.SPOTIFY, uri?.provider)
        assertEquals(id, uri?.id)

        assertNull(ExternalPlaylist.parseRef("https://open.spotify.com/track/$id"))
        assertNull(ExternalPlaylist.parseRef("https://open.spotify.com/album/$id"))
        assertNull(ExternalPlaylist.parseRef("http://open.spotify.com/playlist/$id"))
    }

    @Test
    fun parsesAppleMusicPlaylistLinks() {
        val ref = ExternalPlaylist.parseRef("https://music.apple.com/us/playlist/todays-hits/pl.f4d106fed2bd41149aaacabb233eb5eb")
        assertEquals(ExternalPlaylistProvider.APPLE_MUSIC, ref?.provider)
        assertEquals("us", ref?.storefront)
        assertEquals("us/pl.f4d106fed2bd41149aaacabb233eb5eb", ref?.id)

        val noSlug = ExternalPlaylist.parseRef("https://music.apple.com/ar/playlist/pl.u-AkAmPlyUxKaGgM?l=es-MX")
        assertEquals("ar", noSlug?.storefront)
        assertEquals("ar/pl.u-AkAmPlyUxKaGgM", noSlug?.id)

        assertNull(ExternalPlaylist.parseRef("https://music.apple.com/us/album/after-hours/1499378108"))
    }

    @Test
    fun parsesDeezerPlaylistLinks() {
        val ref = ExternalPlaylist.parseRef("https://www.deezer.com/en/playlist/908622995")
        assertEquals(ExternalPlaylistProvider.DEEZER, ref?.provider)
        assertEquals("908622995", ref?.id)

        val bare = ExternalPlaylist.parseRef("https://deezer.com/playlist/908622995")
        assertEquals("908622995", bare?.id)

        assertNull(ExternalPlaylist.parseRef("https://www.deezer.com/en/track/3135556"))
    }

    @Test
    fun parsesTidalPlaylistLinks() {
        val uuid = "1b418bb8-90a7-4f8e-9b7a-7e3e4d12c345"
        val ref = ExternalPlaylist.parseRef("https://tidal.com/browse/playlist/$uuid")
        assertEquals(ExternalPlaylistProvider.TIDAL, ref?.provider)
        assertEquals(uuid, ref?.id)

        val listen = ExternalPlaylist.parseRef("https://listen.tidal.com/playlist/${uuid.uppercase()}")
        assertEquals(uuid, listen?.id)

        assertNull(ExternalPlaylist.parseRef("https://tidal.com/browse/track/123456"))
    }

    @Test
    fun parsesSoundCloudPlaylistLinks() {
        val ref = ExternalPlaylist.parseRef("https://soundcloud.com/lofi-girl/sets/beats-to-relax-study-to")
        assertEquals(ExternalPlaylistProvider.SOUNDCLOUD, ref?.provider)
        assertEquals("lofi-girl/beats-to-relax-study-to", ref?.id)
        assertEquals("https://soundcloud.com/lofi-girl/sets/beats-to-relax-study-to", ref?.url)

        val mobile = ExternalPlaylist.parseRef("https://m.soundcloud.com/user1/sets/my-mix?si=xyz")
        assertEquals("user1/my-mix", mobile?.id)

        assertNull(ExternalPlaylist.parseRef("https://soundcloud.com/lofi-girl/single-track"))
    }

    @Test
    fun detectsShortLinks() {
        assertTrue(ExternalPlaylist.isShortLink("https://spotify.link/abc123"))
        assertTrue(ExternalPlaylist.isShortLink("https://deezer.page.link/xyz"))
        assertTrue(ExternalPlaylist.isShortLink("https://on.soundcloud.com/xyz"))
        assertFalse(ExternalPlaylist.isShortLink("https://open.spotify.com/playlist/37i9dQZF1DXcBWIGoYBM5M"))
        assertFalse(ExternalPlaylist.isShortLink("https://evil.example/abc"))
    }

    // ── Provider payload parsers ──────────────────────────────────────────

    @Test
    fun parsesDeezerPlaylistJson() {
        val ref = ExternalPlaylistRef(ExternalPlaylistProvider.DEEZER, "908622995", "https://deezer.com/playlist/908622995")
        val body = """
            {
              "title": "Chill Hits",
              "picture_xl": "https://cdn.deezer.com/cover.jpg",
              "creator": { "name": "Deezer Editors" },
              "tracks": {
                "data": [
                  {
                    "id": 111,
                    "title": "Blinding Lights",
                    "duration": 200,
                    "artist": { "name": "The Weeknd" },
                    "album": { "title": "After Hours", "cover_medium": "https://cdn.deezer.com/a.jpg" }
                  }
                ],
                "next": "https://api.deezer.com/playlist/908622995/tracks?index=25"
              }
            }
        """.trimIndent()

        val (playlist, next) = ExternalPlaylist.parseDeezerPlaylist(ref, body)!!
        assertEquals("Chill Hits", playlist.title)
        assertEquals("Deezer Editors", playlist.creator)
        assertEquals("https://cdn.deezer.com/cover.jpg", playlist.coverUrl)
        assertEquals(1, playlist.tracks.size)
        assertEquals("dz111", playlist.tracks[0].id)
        assertEquals("Blinding Lights", playlist.tracks[0].title)
        assertEquals("The Weeknd", playlist.tracks[0].artist)
        assertEquals(200_000, playlist.tracks[0].durationMs)
        assertEquals("https://api.deezer.com/playlist/908622995/tracks?index=25", next)
    }

    @Test
    fun parsesTidalPlaylistMetaAndTracks() {
        val metaBody = """
            {
              "title": "Hi-Fi Essentials",
              "squareImage": "11111111-2222-3333-4444-555555555555",
              "creator": { "name": "TIDAL" }
            }
        """.trimIndent()
        val meta = ExternalPlaylist.parseTidalPlaylistMeta(metaBody)!!
        assertEquals("Hi-Fi Essentials", meta.title)
        assertEquals("TIDAL", meta.creator)
        assertEquals(
            "https://resources.tidal.com/images/11111111/2222/3333/4444/555555555555/640x640.jpg",
            meta.coverUrl,
        )

        val tracksBody = """
            {
              "totalNumberOfItems": 1,
              "items": [
                {
                  "id": 98765,
                  "title": "Starboy",
                  "duration": 230,
                  "artists": [ { "name": "The Weeknd" }, { "name": "Daft Punk" } ],
                  "album": { "title": "Starboy", "cover": "aaaa-bbbb" }
                }
              ]
            }
        """.trimIndent()
        val (tracks, total) = ExternalPlaylist.parseTidalTracksPage(tracksBody)
        assertEquals(1, total)
        assertEquals(1, tracks.size)
        assertEquals("td98765", tracks[0].id)
        assertEquals("Starboy", tracks[0].title)
        assertEquals("The Weeknd, Daft Punk", tracks[0].artist)
        assertEquals(230_000, tracks[0].durationMs)
    }

    @Test
    fun parsesSoundCloudHydrationHtml() {
        val ref = ExternalPlaylistRef(
            ExternalPlaylistProvider.SOUNDCLOUD,
            "artist/my-set",
            "https://soundcloud.com/artist/sets/my-set",
        )
        val html = """
            <html><body>
            <script>window.__sc_hydration = [
              {"hydratable":"playlist","data":{
                "title":"Late Night Beats",
                "artwork_url":"https://i1.sndcdn.com/art-large.jpg",
                "user":{"username":"DJ Test"},
                "tracks":[
                  {"id":101,"title":"Midnight","duration":185000,"user":{"username":"LoFi"},"artwork_url":"https://i1.sndcdn.com/t1-large.jpg"},
                  {"id":202}
                ]
              }}
            ];</script>
            </body></html>
        """.trimIndent()

        val parsed = ExternalPlaylist.parseSoundCloudHydration(ref, html)!!
        assertEquals("Late Night Beats", parsed.playlist.title)
        assertEquals("DJ Test", parsed.playlist.creator)
        assertEquals("https://i1.sndcdn.com/art-t500x500.jpg", parsed.playlist.coverUrl)
        assertEquals(1, parsed.playlist.tracks.size)
        assertEquals("sc101", parsed.playlist.tracks[0].id)
        assertEquals("Midnight", parsed.playlist.tracks[0].title)
        assertEquals("LoFi", parsed.playlist.tracks[0].artist)
        assertEquals(listOf(101L, 202L), parsed.orderedTrackIds)
        assertEquals(listOf(202L), parsed.missingTrackIds)
    }

    // ── SharedLinkResolver integration ────────────────────────────────────

    @Test
    fun sharedLinkResolverReturnsPlaylistOutcomeForPlaylistLinks() = runBlocking {
        val url = "https://open.spotify.com/playlist/37i9dQZF1DXcBWIGoYBM5M"
        val ref = ExternalPlaylist.parseRef(url)!!
        val data = ExternalPlaylistData(
            ref = ref,
            title = "Today's Top Hits",
            creator = "Spotify",
            coverUrl = null,
            tracks = listOf(ExternalPlaylistTrack("tr1", "Blinding Lights", "The Weeknd")),
        )
        val resolver = SharedLinkResolver(
            read = { error("should not fall back to ExternalLink.resolve") },
            findSong = { null },
            resolvePlaylist = { data },
        )

        val outcome = resolver.open(url)
        assertEquals(SharedLinkOutcome.Playlist(data), outcome)
    }

    @Test
    fun sharedLinkResolverFallsBackToSearchWhenPlaylistCannotBeFetched() = runBlocking {
        val url = "https://open.spotify.com/playlist/37i9dQZF1DXcBWIGoYBM5M"
        val resolver = SharedLinkResolver(
            read = { ExternalLink.Resolved("Private Mix", isTrack = false) },
            findSong = { Song("id", "x", "y", null) },
            resolvePlaylist = { null },
        )

        val outcome = resolver.open(url)
        assertEquals(SharedLinkOutcome.Search("Private Mix"), outcome)
    }

    @Test
    fun spotifyQuerySkipsPlaylistWordInDescription() {
        assertEquals(
            "Road Trip UserName",
            ExternalLink.spotifyQuery("Road Trip", "Playlist · UserName · 42 items"),
        )
    }

    @Test
    fun musicLinkParserRecognizesSpotifyPlaylistUri() {
        val parsed = MusicLinkParser.parseText("spotify:playlist:37i9dQZF1DXcBWIGoYBM5M")
        assertNotNull(parsed)
        assertTrue(parsed is ParsedMusicLink.External)
    }
}
