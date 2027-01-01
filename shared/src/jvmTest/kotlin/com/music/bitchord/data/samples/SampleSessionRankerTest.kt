package com.music.bitchord.data.samples

import com.music.bitchord.data.model.Song
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SampleSessionRankerTest {

    private fun sample(id: String, artist: String, seedKey: String = "clusterA"): SampleItem =
        SampleItem(
            song = Song(
                videoId = id,
                title = "Track $id",
                artist = artist,
                thumbnailUrl = null,
            ),
            reason = SampleReason.ForYou,
            seedKey = seedKey,
        )

    @Test
    fun deduplicatesSeenTracksAcrossBatches() {
        val ranker = SampleSessionRanker()
        val first = ranker.selectBatch(
            listOf(sample("a1", "Artist 1"), sample("a2", "Artist 2")),
            limit = 2,
        )
        assertEquals(listOf("a1", "a2"), first.map { it.song.videoId })

        val second = ranker.selectBatch(
            listOf(sample("a1", "Artist 1"), sample("a3", "Artist 3")),
            limit = 2,
        )
        assertEquals(listOf("a3"), second.map { it.song.videoId })
    }

    @Test
    fun enforcesArtistCooldownWhenAlternativesExist() {
        val ranker = SampleSessionRanker(artistCooldown = 3)
        val candidates = listOf(
            sample("1", "Same Artist", "c1"),
            sample("2", "Same Artist", "c1"),
            sample("3", "Artist B", "c2"),
            sample("4", "Artist C", "c3"),
        )
        val picked = ranker.selectBatch(candidates, limit = 3)
        val artists = picked.map { it.song.artist }
        assertEquals(3, artists.toSet().size)
    }

    @Test
    fun likeBoostsClusterAndQueuesFollowUpSeed() {
        val ranker = SampleSessionRanker()
        val liked = sample("s1", "Daft Punk", "electronic")
        val skipped = sample("s2", "Other", "rock")

        ranker.recordLike(liked)
        ranker.recordDwell(skipped, dwellMs = 1_200L)

        assertTrue(ranker.clusterWeight("electronic") > ranker.clusterWeight("rock"))
        assertEquals("s1", ranker.nextFollowUpSeed()?.videoId)
        assertNull(ranker.nextFollowUpSeed())
    }

    @Test
    fun notInterestedSuppressesArtistForSession() {
        val ranker = SampleSessionRanker()
        val unwanted = sample("u1", "Suppressed Artist", "pop")
        ranker.recordNotInterested(unwanted)

        val picked = ranker.selectBatch(
            listOf(
                sample("u2", "Suppressed Artist", "pop"),
                sample("ok1", "Good Artist", "indie"),
            ),
            limit = 5,
        )
        assertEquals(listOf("ok1"), picked.map { it.song.videoId })
        assertFalse(picked.any { it.song.artist == "Suppressed Artist" })
    }

    @Test
    fun excludesAlreadyLikedTracks() {
        val ranker = SampleSessionRanker()
        ranker.excludeIds(setOf("liked1", "liked2"))

        val picked = ranker.selectBatch(
            listOf(
                sample("liked1", "Artist A"),
                sample("fresh1", "Artist B"),
                sample("liked2", "Artist C"),
                sample("fresh2", "Artist D"),
            ),
            limit = 5,
        )
        assertEquals(listOf("fresh1", "fresh2"), picked.map { it.song.videoId })
    }
}
