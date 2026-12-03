package com.music.bitchord.data.search

import com.music.bitchord.data.lyrics.GeniusSearch
import com.music.bitchord.data.model.LyricMatch
import com.music.bitchord.data.model.LyricMatchStrength
import com.music.bitchord.data.model.LyricSearchAnswer
import com.music.bitchord.data.model.LyricSearchHit
import com.music.bitchord.data.model.SearchResult
import com.music.bitchord.data.model.Song
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Judged on real Genius answers (`resources/genius/lyric-search.json`) and
 * hand-made YouTube pages standing in for what search would show.
 */
class LyricMatcherTest {

    private val fixtures: Map<String, LyricSearchAnswer> by lazy {
        val text = checkNotNull(javaClass.getResource("/genius/lyric-search.json")).readText()
        Json.parseToJsonElement(text).jsonArray.associate { entry ->
            val obj = entry.jsonObject
            obj["query"]!!.jsonPrimitive.content to GeniusSearch.parse(obj["response"]!!.toString())
        }
    }

    private fun answer(query: String) = checkNotNull(fixtures[query]) { "no fixture for '$query'" }

    private fun hits(query: String) = answer(query).lyricHits

    private fun accepted(query: String) = LyricMatcher.accepted(query, answer(query))

    private fun song(id: String, title: String, artist: String) =
        Song(videoId = id, title = title, artist = artist, thumbnailUrl = null)

    private fun track(id: String, title: String, artist: String) = SearchResult.Track(song(id, title, artist))

    private fun SearchResult.id() = when (this) {
        is SearchResult.TopTrack -> song.videoId
        is SearchResult.Track -> song.videoId
        is SearchResult.Browse -> item.browseId
    }

    private fun SearchResult.match(): LyricMatch? = when (this) {
        is SearchResult.TopTrack -> lyricMatch
        is SearchResult.Track -> lyricMatch
        is SearchResult.Browse -> null
    }

    private fun LyricMatch.highlighted() = highlights.joinToString(" ") { excerpt.substring(it) }

    // ── Which queries are lines ─────────────────────────────────────────────

    @Test
    fun `sung lines are strong matches for their song`() {
        mapOf(
            "is this the real life is this just fantasy" to "Bohemian Rhapsody",
            "caught in a landslide no escape from reality" to "Bohemian Rhapsody",
            "quiero respirar tu cuello despacito" to "Despacito",
            "i got a feeling that tonights gonna be a good night" to "I Gotta Feeling (Edit)",
            "never gonna give you up never gonna let you down" to "Never Gonna Give You Up",
            "hello from the other side" to "Hello",
            "baby baby baby oh" to "Baby",
        ).forEach { (query, title) ->
            val lead = accepted(query).firstOrNull()
            assertNotNull(lead, "no match for '$query'")
            assertEquals(title, lead.hit.title, query)
            assertEquals(LyricMatchStrength.STRONG, lead.score.strength, query)
        }
    }

    @Test
    fun `a misheard word still finds the line`() {
        val lead = accepted("is this the reel life just fantasy").single()
        assertEquals("Queen", lead.hit.artist)
        assertEquals(1.0, lead.score.coverage)
    }

    @Test
    fun `accents in the lyrics do not stand between the query and the line`() {
        val songs = accepted("tu amor es un periodico de ayer").map { it.hit.artist }
        assertTrue("Héctor Lavoe" in songs, songs.toString())
    }

    @Test
    fun `made-up phrases and garbled lines match nothing, however many common words they share`() {
        listOf(
            "y yo que culpa tengo de tenerte en mi cabeza",
            "the purple elephant danced over my broken television",
            "nevr gona giv u up",
            "cuando me enamoro quisiera que fuera para siempre",
        ).forEach { query ->
            assertEquals(emptyList(), accepted(query), query)
        }
    }

    @Test
    fun `short queries are titles or artists and never reach the lyrics site`() {
        assertFalse(LyricMatcher.looksLikeLyrics("despacito"))
        assertFalse(LyricMatcher.looksLikeLyrics("bad bunny"))
        assertFalse(LyricMatcher.looksLikeLyrics("bohemian rhapsody"))
        assertTrue(LyricMatcher.looksLikeLyrics("baby baby baby oh"))
        assertEquals(emptyList(), accepted("bad bunny"))
    }

    @Test
    fun `a query that is a popular song's title is left to YouTube`() {
        assertEquals(emptyList(), accepted("we will we will rock you"))
        assertEquals(emptyList(), accepted("y si fuera ella"))
        // Found by its lyrics: a little-read song quoting it. By its title: Shakira's.
        assertEquals(emptyList(), accepted("shakira hips dont lie"))
    }

    @Test
    fun `namesake uploads titled with a famous line do not make it a title`() {
        // The site's title section holds three unknown "Hello From The Other Side"s.
        assertTrue(answer("hello from the other side").titleHits.isNotEmpty())
        assertEquals("Adele", accepted("hello from the other side").first().hit.artist)
        // "Oh Baby Baby I Love You" names every word, with a thousandth of the readers.
        assertEquals("Justin Bieber", accepted("baby baby baby oh").first().hit.artist)
    }

    @Test
    fun `a line that opens with the title is still a line`() {
        val lead = accepted("never gonna give you up never gonna let you down").first()
        assertEquals("Rick Astley", lead.hit.artist)
    }

    @Test
    fun `lists, translations and quote pages are not songs`() {
        val bohemianTitleHits = hits("bohemian rhapsody")
        assertTrue(LyricMatcher.isNotASong(bohemianTitleHits.first { it.artist == "Genius Lists" }))
        assertTrue(LyricMatcher.isNotASong(hits("shakira hips dont lie").first { it.artist == "Rock Genius" }))
        assertTrue(
            hits("cuando me enamoro quisiera que fuera para siempre")
                .filter { it.title.contains("Traducción") }
                .all(LyricMatcher::isNotASong),
        )
        assertFalse(LyricMatcher.isNotASong(hits("is this the real life is this just fantasy").first()))
    }

    // ── One entry per song ──────────────────────────────────────────────────

    @Test
    fun `covers and remasters of the same song fold into the original`() {
        val songs = accepted("is this the real life is this just fantasy").map { "${it.hit.title} - ${it.hit.artist}" }
        assertEquals("Bohemian Rhapsody - Queen", songs.first())
        assertTrue(songs.none { it.startsWith("Bohemian Rhapsody") && it != "Bohemian Rhapsody - Queen" }, songs.toString())
    }

    @Test
    fun `the plain version stands for its remix by the same artist`() {
        val lead = accepted("quiero respirar tu cuello despacito").first()
        assertEquals("Despacito", lead.hit.title)
        assertEquals("Luis Fonsi", lead.hit.artist)
    }

    @Test
    fun `another song quoting the line needs a real share of the first one's audience`() {
        val rick = accepted("never gonna give you up never gonna let you down").map { it.hit.artist }
        assertFalse("Yung Gravy" in rick, rick.toString())
        val adele = accepted("hello from the other side").map { it.hit.artist }
        assertEquals(listOf("Adele"), adele)
    }

    @Test
    fun `no more than three songs are lifted`() {
        fixtures.keys.forEach { query -> assertTrue(accepted(query).size <= LyricMatcher.MAX_MATCHES, query) }
    }

    // ── Lifting YouTube's rows ──────────────────────────────────────────────

    @Test
    fun `a match YouTube already put first is marked where it is and nothing moves`() {
        val rows = listOf(
            SearchResult.TopTrack(song("q1", "Bohemian Rhapsody", "Queen")),
            track("x1", "Dark Fantasy", "Kanye West"),
            track("x2", "Is this the real life? Is this just fantasy?", "Lawrence"),
        )
        val outcome = LyricMatcher.apply("is this the real life is this just fantasy", answer("is this the real life is this just fantasy"), rows)

        assertEquals(rows.map { it.id() }, outcome.rows.map { it.id() })
        assertTrue(outcome.rows.first() is SearchResult.TopTrack)
        assertNotNull(outcome.rows.first().match())
        assertTrue(outcome.rows.drop(1).all { it.match() == null })
        assertEquals(1, outcome.matched)
        assertNull(outcome.unpaired)
    }

    @Test
    fun `a match further down is lifted to the top and YouTube's order holds for the rest`() {
        val rows = listOf(
            track("x1", "Dark Fantasy", "Kanye West"),
            SearchResult.Browse(com.music.bitchord.data.model.BrowseItem("UCq", "Queen", "Artist", null, com.music.bitchord.data.model.BrowseType.ARTIST)),
            track("p1", "Bohemian Rhapsody", "Panic! At The Disco"),
            track("q1", "Bohemian Rhapsody (Remastered 2011)", "Queen"),
            track("q2", "Bohemian Rhapsody (Official Video Remastered)", "Queen"),
        )
        val outcome = LyricMatcher.apply("is this the real life is this just fantasy", answer("is this the real life is this just fantasy"), rows)

        assertEquals(listOf("q1", "x1", "UCq", "p1", "q2"), outcome.rows.map { it.id() })
        assertNotNull(outcome.rows.first().match())
        assertNull(outcome.rows.first { it.id() == "p1" }.match(), "a cover by someone else is not the match")
        assertNull(outcome.rows.first { it.id() == "q2" }.match(), "YouTube's first version stands for the song")
    }

    @Test
    fun `nothing holds up and the page comes back untouched`() {
        val rows = listOf(track("a", "Distancia", "Porta"), track("b", "Something", "Someone"))
        val outcome = LyricMatcher.apply("y yo que culpa tengo de tenerte en mi cabeza", answer("y yo que culpa tengo de tenerte en mi cabeza"), rows)
        assertEquals(rows, outcome.rows)
        assertEquals(0, outcome.matched)
        assertNull(outcome.unpaired)
    }

    @Test
    fun `a strong match missing from YouTube's page is handed back for a search of its own`() {
        val rows = listOf(track("x1", "Dark Fantasy", "Kanye West"), track("x2", "Fantasy", "Mariah Carey"))
        val query = "is this the real life is this just fantasy"
        val outcome = LyricMatcher.apply(query, answer(query), rows)

        assertEquals(rows, outcome.rows)
        val unpaired = assertNotNull(outcome.unpaired)
        assertEquals("Queen", unpaired.hit.artist)

        val found = song("q9", "Bohemian Rhapsody", "Queen")
        val withIt = LyricMatcher.withSong(outcome.rows + track("q9", "Bohemian Rhapsody", "Queen"), found, unpaired)
        assertEquals(listOf("q9", "x1", "x2"), withIt.map { it.id() })
        assertNotNull(withIt.first().match())
    }

    @Test
    fun `a song the lyrics site knows only by a cover pairs with YouTube's own top row of that title`() {
        val query = "is this the real life is this just fantasy"
        val cover = answer(query).lyricHits.first()
            .copy(artist = "Some Cover Band", featuredArtists = emptyList(), pageviews = 20_000)
        val rows = listOf(
            track("x1", "Dark Fantasy", "Kanye West"),
            track("q1", "Bohemian Rhapsody", "Queen"),
        )
        val outcome = LyricMatcher.apply(query, LyricSearchAnswer(listOf(cover)), rows)
        assertEquals(listOf("q1", "x1"), outcome.rows.map { it.id() })
        assertNull(outcome.unpaired)

        // Far down the page, a namesake is not taken for it.
        val far = List(5) { track("f$it", "Filler $it", "Nobody") } + track("q1", "Bohemian Rhapsody", "Queen")
        assertEquals(0, LyricMatcher.apply(query, LyricSearchAnswer(listOf(cover)), far).matched)
    }

    @Test
    fun `a well-read original with only a cover on the page is lifted as the cover, then looked up`() {
        val query = "is this the real life is this just fantasy"
        val original = answer(query).lyricHits.first()
        val rows = listOf(
            track("x1", "Dark Fantasy", "Kanye West"),
            track("c1", "Bohemian Rhapsody", "Some Cover Band"),
        )
        val outcome = LyricMatcher.apply(query, LyricSearchAnswer(listOf(original)), rows)
        assertEquals(listOf("c1", "x1"), outcome.rows.map { it.id() })
        assertNotNull(outcome.rows.first().match())
        assertEquals(original, assertNotNull(outcome.unpaired).hit)

        // Found: the original goes on top, the cover stays but loses the line.
        val withIt = LyricMatcher.withSong(outcome.rows, song("q9", "Bohemian Rhapsody", "Queen"), outcome.unpaired!!)
        assertEquals(listOf("q9", "c1", "x1"), withIt.map { it.id() })
        assertNotNull(withIt.first().match())
        assertNull(withIt[1].match())
    }

    @Test
    fun `a well-read cover in the lyrics site, or a version, does not displace YouTube's original`() {
        val query = "is this the real life is this just fantasy"
        val rows = listOf(track("x1", "Dark Fantasy", "Kanye West"), track("q1", "Bohemian Rhapsody", "Queen"))
        val hit = answer(query).lyricHits.first()
        val modest = hit.copy(artist = "Boy Band", featuredArtists = emptyList(), pageviews = 13_000)
        val version = hit.copy(title = "Bohemian Rhapsody (From Singer 2018)", artist = "Boy Band", featuredArtists = emptyList())
        for (cover in listOf(modest, version)) {
            val outcome = LyricMatcher.apply(query, LyricSearchAnswer(listOf(cover)), rows)
            assertEquals("q1", outcome.rows.first().id())
            assertNull(outcome.unpaired, cover.title)
        }
    }

    @Test
    fun `an obscure song missing from the page is not looked up`() {
        val query = "is this the real life is this just fantasy"
        val obscure = answer(query).lyricHits.first().copy(pageviews = null)
        val rows = listOf(track("x1", "Dark Fantasy", "Kanye West"))
        assertNull(LyricMatcher.apply(query, LyricSearchAnswer(listOf(obscure)), rows).unpaired)
        val known = obscure.copy(pageviews = LyricMatcher.MIN_LOOKUP_PAGEVIEWS)
        assertNotNull(LyricMatcher.apply(query, LyricSearchAnswer(listOf(known)), rows).unpaired)
    }

    @Test
    fun `a query asking for a title's lyrics is a title, not a line`() {
        assertFalse(LyricMatcher.looksLikeLyrics("the weeknd blinding lights lyrics"))
        assertFalse(LyricMatcher.looksLikeLyrics("bad bunny titi me pregunto letra"))
        assertFalse(LyricMatcher.looksLikeLyrics("ed sheeran perfect official video"))
        assertTrue(LyricMatcher.looksLikeLyrics("is this the real life is this just fantasy"))
    }

    @Test
    fun `a song found on its own goes above matches already lifted`() {
        val query = "is this the real life is this just fantasy"
        val lead = accepted(query).first()
        val rows = listOf(track("m1", "Lifted Earlier", "Someone"), track("x1", "Dark Fantasy", "Kanye West"))
        val withIt = LyricMatcher.withSong(rows, song("q9", "Bohemian Rhapsody", "Queen"), lead)
        assertEquals(listOf("q9", "m1", "x1"), withIt.map { it.id() })
    }

    // ── Finding a missing match on its own ──────────────────────────────────

    @Test
    fun `the lookup takes the song by its own artist, featured credits and all`() {
        val despacito = accepted("quiero respirar tu cuello despacito").first().hit
        val candidates = listOf(
            song("c1", "Despacito", "Chavitos, Alvin y las Ardillas"),
            song("r1", "Despacito (Remix)", "Luis Fonsi, Daddy Yankee, Justin Bieber"),
            song("o1", "Despacito (feat. Daddy Yankee)", "Luis Fonsi, Daddy Yankee"),
        )
        assertEquals("o1", LyricMatcher.bestSong(candidates, despacito)?.videoId)
    }

    @Test
    fun `the lookup never settles for somebody else's recording`() {
        val rick = accepted("never gonna give you up never gonna let you down").first().hit
        val covers = listOf(
            song("c1", "Never Gonna Give You Up", "Cover Band"),
            song("c2", "Never Gonna Give You Up (Live)", "Rick Astley"),
        )
        assertNull(LyricMatcher.bestSong(covers, rick))
        val withOriginal = covers + song("o1", "Never Gonna Give You Up", "Rick Astley")
        assertEquals("o1", LyricMatcher.bestSong(withOriginal, rick)?.videoId)
    }

    // ── The excerpt ─────────────────────────────────────────────────────────

    @Test
    fun `the excerpt is the matched line with the query's words highlighted`() {
        val lead = accepted("is this the real life is this just fantasy").first()
        val match = LyricMatcher.lyricMatchOf(lead)
        assertEquals("Is this the real life? Is this just fantasy?", match.excerpt)
        assertEquals("Is this the real life Is this just fantasy", match.highlighted())
    }

    @Test
    fun `a match across two lines shows both, joined`() {
        val lead = accepted("never gonna give you up never gonna let you down").first()
        val match = LyricMatcher.lyricMatchOf(lead)
        assertTrue(" / " in match.excerpt, match.excerpt)
        assertEquals("Never gonna give you up Never gonna let you down", match.highlighted())
        assertFalse('\n' in match.excerpt)
    }

    @Test
    fun `a match deep in its line is shown from just before it`() {
        val match = LyricMatch(
            excerpt = "van pidiendo más / Esto hay que tomarlo sin ningún apuro / Despacito / Quiero respirar tu cuello",
            highlights = listOf(71 until 77, 78 until 86),
            strength = LyricMatchStrength.STRONG,
        )
        val focused = match.focused()
        assertTrue(focused.excerpt.startsWith("… "), focused.excerpt)
        assertEquals("Quiero respirar", focused.highlighted())
        assertTrue(focused.excerpt.indexOf("Quiero") <= 2 + 16)
        val near = LyricMatch("Is this the real life?", listOf(0 until 2), LyricMatchStrength.STRONG)
        assertEquals(near, near.focused())
    }

    @Test
    fun `a typo is highlighted on the word as sung`() {
        val match = LyricMatcher.lyricMatchOf(accepted("is this the reel life just fantasy").single())
        assertTrue("real" in match.highlighted(), match.highlighted())
    }
}
