package com.music.bitchord.desktop

import com.music.bitchord.data.model.HomeShelf
import com.music.bitchord.data.model.MoodGenre
import com.music.bitchord.data.model.MoodGenreSection
import com.music.bitchord.data.model.ShelfItem
import com.music.bitchord.data.model.ShelfLayout
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** What a launch keeps of Home and Explore, and that an old or foreign file is not shown. */
class DesktopFeedCacheTest {

    private fun shelf(title: String) = HomeShelf(
        title = title,
        subtitle = "sub",
        items = listOf(
            ShelfItem("Song", "Artist", "https://img/1", "vid1", null),
            ShelfItem("Album", "Artist", null, null, "MPREb_1", isVideo = true),
        ),
        moreBrowseId = "FEmore",
        layout = ShelfLayout.CARDS,
        tail = true,
    )

    private fun fresh(): Long {
        DesktopFeedCache.directory = Files.createTempDirectory("feed-test")
        DesktopFeedCache.clock = { 1_000_000L }
        return 1_000_000L
    }

    @Test
    fun homeComesBackAsItWasSaved() {
        fresh()
        val shelves = listOf(shelf("Listen again"), shelf("Mixes"))
        DesktopFeedCache.saveHome("true/acc", shelves, "token")
        DesktopFeedCache.awaitWrites()

        val kept = assertNotNull(DesktopFeedCache.home("true/acc"))
        assertEquals(shelves, kept.shelves)
        assertEquals("token", kept.continuation)
    }

    @Test
    fun anotherListenersHomeIsNotShown() {
        fresh()
        DesktopFeedCache.saveHome("true/one", listOf(shelf("A")), null)
        DesktopFeedCache.awaitWrites()

        assertNull(DesktopFeedCache.home("true/two"))
    }

    @Test
    fun aHomeOlderThanAWeekIsTreatedAsAbsent() {
        fresh()
        DesktopFeedCache.saveHome("id", listOf(shelf("A")), null)
        DesktopFeedCache.awaitWrites()

        DesktopFeedCache.clock = { 1_000_000L + DesktopFeedCache.MAX_AGE_MS + 1 }
        assertNull(DesktopFeedCache.home("id"))
    }

    @Test
    fun exploreAndShelvesRoundTrip() {
        fresh()
        val sections = listOf(
            MoodGenreSection("Moods", listOf(MoodGenre("Chill", "FEmood", "params", "https://img/c", 0xFF112233L))),
        )
        DesktopFeedCache.saveExplore(sections)
        DesktopFeedCache.saveShelves("charts_default", listOf(shelf("Top")))
        DesktopFeedCache.awaitWrites()

        assertEquals(sections, DesktopFeedCache.explore())
        assertEquals(listOf(shelf("Top")), DesktopFeedCache.shelves("charts_default"))
        assertNull(DesktopFeedCache.shelves("charts_ar"))
    }

    @Test
    fun aFileFromAnotherSchemaIsIgnored() {
        fresh()
        DesktopFeedCache.saveHome("id", listOf(shelf("A")), null)
        DesktopFeedCache.awaitWrites()
        val file = Files.list(DesktopFeedCache.directory!!).use { it.findFirst().get() }
        Files.writeString(file, Files.readString(file).replace("\"schema\":1", "\"schema\":99"))

        assertNull(DesktopFeedCache.home("id"))
    }
}
