package com.music.bitchord.data.sources

import com.music.bitchord.data.model.Song
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class TrackMatcherMixTest {

    private fun song(id: String, title: String, artist: String, isVideo: Boolean = false) =
        Song(videoId = id, title = title, artist = artist, thumbnailUrl = null, durationText = null, isVideo = isVideo)

    @Test
    fun `mix is not a version word`() {
        assertEquals(emptySet(), TrackMatcher.parseTitle("La B Es de Bellaka (Pablito Mix)").versions)
        assertEquals(setOf("remix"), TrackMatcher.parseTitle("La B Es de Bellaka (Remix)").versions)
    }

    @Test
    fun `an official video credited in its title finds its song`() {
        val video = song("v", "LA B ES DE BELLAKA 💅🏼 - PABLITO MIX ❌ @salonsandunga❌ @Kapostik (Video Oficial)", "Pablito Mix", isVideo = true)
        val audio = song("a", "La B Es de Bellaka", "Pablito Mix, Salon Sandunga, Kapostik")
        assertEquals(audio, TrackMatcher.bestOfficialAudioForVideo(listOf(audio), TrackMatcher.targetOf(video)))
    }

    @Test
    fun `a remix still is not the original`() {
        val video = song("v", "Tusa (Remix)", "KAROL G", isVideo = true)
        val audio = song("a", "Tusa", "KAROL G, Nicki Minaj")
        assertNull(TrackMatcher.bestOfficialAudioForVideo(listOf(audio), TrackMatcher.targetOf(video)))
    }
}
