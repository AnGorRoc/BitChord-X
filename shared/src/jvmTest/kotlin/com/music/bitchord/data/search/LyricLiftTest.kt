package com.music.bitchord.data.search

import com.music.bitchord.data.lyrics.GeniusSearch
import com.music.bitchord.data.model.LyricSearchAnswer
import com.music.bitchord.data.model.LyricSearchHit
import com.music.bitchord.data.model.SearchResult
import com.music.bitchord.data.model.Song
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The timing of [LyricLift], on a real Genius answer and short, real clocks. */
class LyricLiftTest {

    private val query = "is this the real life is this just fantasy"

    private val answer: LyricSearchAnswer by lazy {
        val text = checkNotNull(javaClass.getResource("/genius/lyric-search.json")).readText()
        Json.parseToJsonElement(text).jsonArray.first { it.jsonObject["query"]!!.jsonPrimitive.content == query }
            .jsonObject["response"]!!.toString().let(GeniusSearch::parse)
    }

    private fun track(id: String, title: String, artist: String) =
        SearchResult.Track(Song(videoId = id, title = title, artist = artist, thumbnailUrl = null))

    private val page = listOf(
        track("a", "Is This The Real Life (Live)", "Some Band"),
        track("b", "Fantasy", "Mariah Carey"),
        track("q", "Bohemian Rhapsody", "Queen"),
    )
    private val pageWithoutIt = page.take(2)

    private var looked = 0

    /** The lyrics LRCLIB would give for each video on the page; none by default. */
    private val pageLyrics = mutableMapOf<String, String>()

    private val lift = LyricLift(
        findSong = { looked++; Song(videoId = "q9", title = "Bohemian Rhapsody", artist = "Queen", thumbnailUrl = null) },
        rememberedSong = { null },
        search = LyricSearch(fetch = { Result.success(answer) }),
        page = PageLyrics(fetch = { Result.success(pageLyrics[it.videoId]) }),
        graceMs = 100,
        lateLimitMs = 600,
    )

    private class Screen {
        val shown = mutableListOf<List<SearchResult>>()
        var lifted = 0
        val current get() = shown.lastOrNull()
    }

    private fun SearchResult.id() = (this as SearchResult.Track).song.videoId

    /** Runs the lift on [rows], the lyrics [reply] arriving [after] ms in (never, when null). */
    private fun lift(
        rows: List<SearchResult>,
        reply: LyricSearchAnswer?,
        after: Long? = 0,
        lyrics: CompletableDeferred<LyricSearchAnswer?> = CompletableDeferred(),
        mayMove: () -> Boolean = { true },
    ) =
        Screen().also { screen ->
            runBlocking {
                if (after != null) launch { delay(after); lyrics.complete(reply) }
                lift.run(
                    query = query,
                    rows = rows,
                    lyrics = lyrics,
                    startedAt = System.currentTimeMillis(),
                    showFirst = { screen.shown += it },
                    current = { screen.current },
                    mayMove = mayMove,
                    showLifted = { screen.lifted++; screen.shown += it },
                )
            }
        }

    @Test
    fun `an answer within the grace goes up with the page, already lifted`() {
        val screen = lift(page, answer)
        assertEquals(1, screen.shown.size)
        assertEquals("q", screen.shown.single().first().id())
    }

    @Test
    fun `a late answer lifts into a page nobody touched`() {
        val screen = lift(page, answer, after = 250)
        assertEquals(listOf("a", "b", "q"), screen.shown.first().map { it.id() })
        assertEquals(1, screen.lifted)
        assertEquals("q", screen.current!!.first().id())
    }

    @Test
    fun `a late answer leaves a touched page alone`() {
        val screen = lift(page, answer, after = 250, mayMove = { false })
        assertEquals(1, screen.shown.size)
        assertEquals(0, screen.lifted)
    }

    @Test
    fun `an answer past the limit is not waited for`() {
        val lyrics = CompletableDeferred<LyricSearchAnswer?>()
        val started = System.currentTimeMillis()
        val screen = lift(page, answer, after = null, lyrics = lyrics)
        assertTrue(System.currentTimeMillis() - started < 1_500)
        assertEquals(1, screen.shown.size)
        assertTrue(lyrics.isCancelled)
    }

    @Test
    fun `a match missing from the page is looked up and put on top`() {
        val screen = lift(pageWithoutIt, answer)
        assertEquals(1, looked)
        assertEquals(2, screen.shown.size)
        assertEquals("q9", screen.current!!.first().id())
    }

    @Test
    fun `a song on the page whose lyrics hold the line is lifted when the lyrics site has nothing`() {
        pageLyrics["q"] = "Is this the real life?\nIs this just fantasy?\nCaught in a landslide"
        val screen = lift(page, null)
        assertEquals(1, screen.shown.size)
        assertEquals(listOf("q", "a", "b"), screen.shown.single().map { it.id() })
        assertTrue((screen.shown.single().first() as SearchResult.Track).lyricMatch != null)
    }

    @Test
    fun `a song on the page whose lyrics do not hold the line stays where it is`() {
        pageLyrics["b"] = "Oh, when you walk by every night\nTalking sweet and looking fine"
        val screen = lift(page, null)
        assertEquals<List<List<SearchResult>>>(listOf(page), screen.shown)
    }

    @Test
    fun `no answer leaves the page as YouTube gave it`() {
        val screen = lift(page, null)
        assertEquals<List<List<SearchResult>>>(listOf(page), screen.shown)
    }
}
