package com.music.bitchord.data.search

import com.music.bitchord.data.model.BrowseItem
import com.music.bitchord.data.model.BrowseType
import com.music.bitchord.data.model.SearchResult
import com.music.bitchord.data.model.Song
import kotlin.test.Test
import kotlin.test.assertEquals

class VideoRowsTest {

    private fun song(id: String, title: String, artist: String, isVideo: Boolean = false) = Song(
        videoId = id,
        title = title,
        artist = artist,
        thumbnailUrl = null,
        durationText = null,
        isVideo = isVideo,
    )

    private val album = SearchResult.Browse(
        BrowseItem(browseId = "MPRE1", title = "Tusa", subtitle = "Single", thumbnailUrl = null, type = BrowseType.ALBUM),
    )

    private fun ids(rows: List<SearchResult>) = rows.map {
        when (it) {
            is SearchResult.TopTrack -> "top:" + it.song.videoId
            is SearchResult.Track -> it.song.videoId
            is SearchResult.Browse -> it.item.browseId
        }
    }

    @Test
    fun `a video takes its audio release's place and the later copy leaves`() {
        val video = song("vid", "Tusa", "KAROL G & Nicki Minaj", isVideo = true)
        val audio = song("aud", "Tusa", "KAROL G, Nicki Minaj")
        val rows = listOf(SearchResult.TopTrack(video), album, SearchResult.Track(song("x", "La Tusa", "Pastor López")), SearchResult.Track(audio))

        val pairs = VideoRows.pagePairs(rows)
        assertEquals(mapOf("vid" to audio), pairs)
        assertEquals(listOf("top:aud", "MPRE1", "x"), ids(VideoRows.withAudio(rows, pairs)))
    }

    @Test
    fun `a video with no audio release stays a video in its place`() {
        val live = song("live", "Creep (Live at Conan)", "Conan O'Brien", isVideo = true)
        val rows = listOf(SearchResult.Track(song("c", "Creep", "Radiohead")), SearchResult.Track(live))

        assertEquals(emptyMap(), VideoRows.pagePairs(rows))
        assertEquals(listOf(live), VideoRows.unpaired(rows, emptyMap()))
        assertEquals(rows, VideoRows.withAudio(rows, emptyMap()))
    }

    @Test
    fun `a cover is never taken for the video's song`() {
        val video = song("vid", "Sweater Weather", "The Neighbourhood", isVideo = true)
        val cover = song("cov", "Sweater Weather", "Someone Else")
        assertEquals(emptyMap(), VideoRows.pagePairs(listOf(SearchResult.Track(video), SearchResult.Track(cover))))
    }

    @Test
    fun `a second upload of a song shares the release found for the first`() {
        val official = song("v1", "LA B ES DE BELLAKA 💅🏼 - PABLITO MIX ❌ @salonsandunga❌ @Kapostik (Video Oficial)", "Pablito Mix", isVideo = true)
        val other = song("v2", "La B Es De Bellaka 💅🏼 - Pablito Mix x @salonsandunga x @Kapostik", "Pablito Mix", isVideo = true)
        val audio = song("aud", "La B Es de Bellaka", "Pablito Mix, Salon Sandunga, Kapostik")
        val rows = listOf(SearchResult.Track(official), SearchResult.Track(song("g", "Guatauba", "Plan B")), SearchResult.Track(other))

        val pairs = VideoRows.pagePairs(rows, extraAudio = listOf(audio))
        assertEquals(mapOf("v1" to audio, "v2" to audio), pairs)
        assertEquals(listOf("aud", "g"), ids(VideoRows.withAudio(rows, pairs)))
    }
}
