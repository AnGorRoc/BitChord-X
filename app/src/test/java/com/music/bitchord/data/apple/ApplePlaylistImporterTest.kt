package com.music.bitchord.data.apple

import com.music.bitchord.data.model.SPOTIFY_MISSING_PREFIX
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.model.isMatchPending
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ApplePlaylistImporterTest {

    @Test
    fun parseLink_readsSharedPlaylistLinks() {
        assertEquals(
            ApplePlaylistImporter.Ref("us", "pl.f4d106fed2bd41149aaacabb233eb5eb"),
            ApplePlaylistImporter.parseLink("https://music.apple.com/us/playlist/todays-hits/pl.f4d106fed2bd41149aaacabb233eb5eb"),
        )
        assertEquals(
            ApplePlaylistImporter.Ref("ar", "pl.u-AkAmPlyUxKaGgM"),
            ApplePlaylistImporter.parseLink("  https://music.apple.com/ar/playlist/para-el-auto/pl.u-AkAmPlyUxKaGgM?l=es-MX  "),
        )
        assertEquals(
            ApplePlaylistImporter.Ref("us", "pl.u-AkAmPlyUxKaGgM"),
            ApplePlaylistImporter.parseLink("https://music.apple.com/us/playlist/pl.u-AkAmPlyUxKaGgM"),
        )
        assertEquals(
            ApplePlaylistImporter.Ref("gb", "pl.u-AkAmPlyUxKaGgM"),
            ApplePlaylistImporter.parseLink("https://embed.music.apple.com/gb/playlist/x/pl.u-AkAmPlyUxKaGgM"),
        )
    }

    @Test
    fun parseLink_rejectsEverythingElse() {
        assertNull(ApplePlaylistImporter.parseLink("https://music.apple.com/us/album/some-album/1440857781"))
        assertNull(ApplePlaylistImporter.parseLink("https://open.spotify.com/playlist/37i9dQZF1DXcBWIGoYBM5M"))
        assertNull(ApplePlaylistImporter.parseLink("https://evil.example/us/playlist/x/pl.u-AkAmPlyUxKaGgM"))
        assertNull(ApplePlaylistImporter.parseLink("music.apple.com/us/playlist/x/pl.u-AkAmPlyUxKaGgM"))
        assertNull(ApplePlaylistImporter.parseLink(""))
    }

    @Test
    fun parsePlaylist_readsTitleCoverAndFirstPage() {
        val body = """
            {"data":[{"id":"pl.abc","type":"playlists",
              "attributes":{"name":"Para el auto","curatorName":"Mirko",
                "artwork":{"url":"https://is1.mzstatic.com/image/{w}x{h}{c}.{f}"}},
              "relationships":{"tracks":{"next":"/v1/catalog/ar/playlists/pl.abc/tracks?offset=100","data":[
                {"id":"111","type":"songs","attributes":{"name":"Persiana Americana","artistName":"Soda Stereo",
                  "albumName":"Signos","durationInMillis":288000,"artwork":{"url":"https://a/{w}x{h}bb.jpg"}}},
                {"id":"222","type":"songs"},
                {"id":"333","type":"music-videos","attributes":{"name":"  Lamento Boliviano ","artistName":"Enanitos Verdes"}}
              ]}}}]}
        """.trimIndent()

        val head = ApplePlaylistImporter.parsePlaylist(body)!!
        assertEquals("Para el auto", head.title)
        assertEquals("Mirko", head.curator)
        assertEquals("https://is1.mzstatic.com/image/544x544bb.jpg", head.coverUrl)
        assertEquals("/v1/catalog/ar/playlists/pl.abc/tracks?offset=100", head.next)
        // The bare row (pulled from the storefront) is skipped.
        assertEquals(listOf("am111", "am333"), head.tracks.map { it.id })
        val first = head.tracks[0]
        assertEquals("Persiana Americana", first.title)
        assertEquals("Soda Stereo", first.artist)
        assertEquals("Signos", first.album)
        assertEquals(288000, first.durationMs)
        assertEquals("https://a/544x544bb.jpg", first.imageUrl)
        assertEquals("Lamento Boliviano", head.tracks[1].title)
        assertEquals(0, head.tracks[1].durationMs)
    }

    @Test
    fun parsePlaylist_nullForNoPlaylist() {
        assertNull(ApplePlaylistImporter.parsePlaylist("""{"errors":[{"status":"404"}]}"""))
        assertNull(ApplePlaylistImporter.parsePlaylist("not json"))
    }

    @Test
    fun parseTracksPage_lastPageHasNoNext() {
        val page = ApplePlaylistImporter.parseTracksPage(
            """{"data":[{"id":"9","type":"songs","attributes":{"name":"De música ligera","artistName":"Soda Stereo"}}]}""",
        )
        assertEquals(listOf("am9"), page.tracks.map { it.id })
        assertNull(page.next)
    }

    @Test
    fun pendingRow_roundTripsToItsTrack() {
        val head = ApplePlaylistImporter.parsePlaylist(
            """{"data":[{"attributes":{"name":"P"},"relationships":{"tracks":{"data":[
                {"id":"111","attributes":{"name":"Song","artistName":"Artist","albumName":"Album","durationInMillis":245000}}]}}}]}""",
        )!!
        val track = head.tracks.single()
        val row = ApplePlaylistImporter.pendingSong(track)
        assertTrue(row.isMatchPending)
        assertEquals("4:05", row.durationText)

        val back = ApplePlaylistImporter.trackOf(row)!!
        assertEquals(track.copy(durationMs = 245000), back)

        val missing = row.copy(videoId = SPOTIFY_MISSING_PREFIX + track.id)
        assertEquals("am111", ApplePlaylistImporter.trackOf(missing)!!.id)

        assertNull(ApplePlaylistImporter.trackOf(Song(videoId = "dQw4w9WgXcQ", title = "x", artist = "y", thumbnailUrl = null)))
    }

    @Test
    fun durationMs_readsMinutesAndHours() {
        assertEquals(65_000, ApplePlaylistImporter.durationMs("1:05"))
        assertEquals(3_723_000, ApplePlaylistImporter.durationMs("1:02:03"))
        assertEquals(0, ApplePlaylistImporter.durationMs(null))
        assertEquals(0, ApplePlaylistImporter.durationMs("live"))
    }

    @Test
    fun refOf_readsTheSavedLinkBack() {
        val copy = com.music.bitchord.data.spotify.LocalPlaylist(
            id = "x", title = "t", songs = emptyList(), appleId = "ar/pl.u-abc123",
        )
        assertEquals(ApplePlaylistImporter.Ref("ar", "pl.u-abc123"), ApplePlaylistImporter.refOf(copy))
        assertNull(ApplePlaylistImporter.refOf(copy.copy(appleId = null)))
        assertNull(ApplePlaylistImporter.refOf(copy.copy(appleId = "garbage")))
    }
}
