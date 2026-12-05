package com.music.bitchord.playback

import com.music.bitchord.data.model.QueueTier
import com.music.bitchord.data.model.Song
import kotlin.random.Random
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RecentlyHeardTest {

    private var now = 1_000_000_000_000L
    private val hour = 60L * 60 * 1000

    private fun song(id: String, title: String = "Song $id", artist: String = "Artist $id", duration: String? = null) =
        Song(videoId = id, title = title, artist = artist, thumbnailUrl = null, durationText = duration)

    @BeforeTest
    fun setUp() {
        RecentlyHeard.clock = { now }
        RecentlyHeard.clear()
    }

    @AfterTest
    fun tearDown() {
        RecentlyHeard.clear()
        RecentlyHeard.clock = { System.currentTimeMillis() }
    }

    @Test
    fun aSongSkippedRightAwayStillCountsAsHeard() {
        val skipped = song("a")
        assertFalse(RecentlyHeard.view().wasHeard(skipped))
        RecentlyHeard.noteAudible(skipped)
        RecentlyHeard.noteAudible(song("b"))
        assertTrue(RecentlyHeard.view().wasHeard(skipped))
        assertTrue(RecentlyHeard.view().wasHeard(song("b")))
    }

    @Test
    fun resumingTheSameSongKeepsWhenItFirstSounded() {
        val track = song("a")
        RecentlyHeard.noteAudible(track)
        val first = RecentlyHeard.view().heardAt(track)
        now += hour
        RecentlyHeard.noteAudible(track)
        assertEquals(first, RecentlyHeard.view().heardAt(track))
    }

    @Test
    fun aSongComingBackLaterIsHeardAgainFromThen() {
        val track = song("a")
        RecentlyHeard.noteAudible(track)
        now += hour
        RecentlyHeard.noteAudible(song("b"))
        RecentlyHeard.noteAudible(track)
        assertEquals(now, RecentlyHeard.view().heardAt(track))
    }

    @Test
    fun theWindowIsTwelveHours() {
        val track = song("a")
        RecentlyHeard.markHeard(track, now)
        now += 12 * hour - 1
        assertTrue(RecentlyHeard.view().wasHeard(track))
        now += 1
        assertFalse(RecentlyHeard.view().wasHeard(track))
    }

    @Test
    fun theMusicVideoOfAHeardSongCountsAsHeard() {
        RecentlyHeard.markHeard(song("audio1", title = "Kesariya", artist = "Arijit Singh & Pritam"))
        val video = song("video1", title = "Kesariya (Official Video)", artist = "Pritam, Arijit Singh")
        assertTrue(RecentlyHeard.view().wasHeard(video))
        assertNull(RecentlyHeard.view().heardAt(song("other", title = "Kesariya", artist = "Someone Else")))
    }

    @Test
    fun deprioritizeKeepsEverySongAndPlaysTheUnheardFirst() {
        val songs = (0 until 20).map { song("s$it") }
        RecentlyHeard.markHeard(songs[3], now - 10 * hour)
        RecentlyHeard.markHeard(songs[7], now - hour)
        RecentlyHeard.markHeard(songs[12], now - 5 * hour)
        val ordered = RecentlyHeard.view().shuffled(songs, Random(4)) { it }

        assertEquals(songs.toSet(), ordered.toSet())
        assertEquals(listOf(songs[3], songs[12], songs[7]), ordered.takeLast(3))
        assertTrue(ordered.dropLast(3).none { RecentlyHeard.view().wasHeard(it) })
    }

    @Test
    fun aFullyHeardListIsStillShuffledRatherThanReplayedInOrder() {
        val songs = (0 until 30).map { song("s$it") }
        // Heard back to back within the last hour, in this order.
        songs.forEachIndexed { i, s -> RecentlyHeard.markHeard(s, now - hour + i * 60_000L) }
        val ordered = RecentlyHeard.view().shuffled(songs, Random(11)) { it }
        assertEquals(songs.toSet(), ordered.toSet())
        assertTrue(ordered != songs)
    }

    @Test
    fun theLeadOfAShuffledStartIsNeverARecentSongWhenAnotherIsLeft() {
        val songs = (0 until 5).map { song("s$it") }
        songs.take(4).forEach { RecentlyHeard.markHeard(it) }
        repeat(20) { seed ->
            assertEquals(4, RecentlyHeard.view().pickLead(songs, Random(seed)) { it })
        }
    }

    @Test
    fun autoplayLeavesOutWhatWasHeard() {
        val seed = song("seed")
        val candidates = (0 until 6).map { song("c$it") }
        RecentlyHeard.markHeard(candidates[0])
        RecentlyHeard.markHeard(candidates[2])
        val picked = extendWithoutRecent(listOf(seed), candidates, limit = 10)
        assertEquals(listOf("c1", "c3", "c4", "c5"), picked.map { it.videoId })
    }

    @Test
    fun autoplayFallsBackOnHeardSongsOnlyWhenAllowedAndNothingElseIsLeft() {
        val seed = song("seed")
        val candidates = (0 until 3).map { song("c$it") }
        RecentlyHeard.markHeard(candidates[1], now - 2 * hour)
        RecentlyHeard.markHeard(candidates[0], now - 11 * hour)
        RecentlyHeard.markHeard(candidates[2], now - hour)
        assertTrue(extendWithoutRecent(listOf(seed), candidates, limit = 10, allowHeard = false).isEmpty())
        assertEquals(
            listOf("c0", "c1", "c2"),
            extendWithoutRecent(listOf(seed), candidates, limit = 10, allowHeard = true).map { it.videoId },
        )
    }

    @Test
    fun aShuffledPlaylistWindowPlaysTheUnheardFirstOnlyInItsFirstCycle() {
        val heard = setOf(1, 4, 9)
        val window = QueueWindow(12, shuffleSeed = 77L)
        window.recencyRank = { { index -> if (index in heard) 1 else 0 } }
        window.startAt(0, shuffle = true)

        val firstCycle = mutableListOf(window.currentCanonicalIndex!!)
        while (true) firstCycle += (window.advanceAutomatically(repeatAll = false) ?: break).canonicalIndex
        assertEquals(heard, firstCycle.takeLast(3).toSet())

        // A loop is the listener asking for the songs again: no recency in later cycles.
        val looped = QueueWindow(12, shuffleSeed = 77L).also {
            it.recencyRank = { { index -> if (index in heard) 1 else 0 } }
        }.startAt(0, shuffle = true)
        repeat(11) { looped.advanceAutomatically(repeatAll = true) }
        val secondCycle = mutableListOf(looped.advanceAutomatically(repeatAll = true)!!.canonicalIndex)
        repeat(11) { secondCycle += looped.advanceAutomatically(repeatAll = true)!!.canonicalIndex }
        assertEquals(1L, looped.cycleId)
        assertEquals((0 until 12).toSet(), secondCycle.toSet())
        assertTrue(secondCycle.takeLast(3).toSet() != heard)
    }

    @Test
    fun startingAShuffledQueueSendsRecentContextToTheBack() {
        val songs = (0 until 10).map { song("s$it") }
        RecentlyHeard.markHeard(songs[2])
        RecentlyHeard.markHeard(songs[5])
        val order = QueueTimeline.shuffledStartingOrder(songs, 5)
        assertEquals(songs[5], order.first())
        assertEquals(setOf(songs[2]), order.takeLast(1).toSet())
    }

    @Test
    fun autoplayCopiesOfThePlayingSongAreFoundButNotTheListenersOwn() {
        val playing = song("x", title = "Kesariya", artist = "Arijit Singh").copy(queueTier = QueueTier.USER_QUEUE)
        val queue = listOf(
            song("h"),
            playing,
            song("x2", title = "Kesariya (Official Video)", artist = "Arijit Singh").copy(queueTier = QueueTier.AUTOPLAY),
            song("a").copy(queueTier = QueueTier.AUTOPLAY),
            song("x").copy(queueTier = QueueTier.CONTEXT),
            song("x").copy(queueTier = QueueTier.AUTOPLAY),
        )
        assertEquals(listOf(5, 2), upcomingAutoplayCopies(queue, 1))
        assertEquals(listOf(5), upcomingAutoplayCopies(queue, 1, keepNext = true))
        assertTrue(upcomingAutoplayCopies(queue, 5).isEmpty())
    }
}
