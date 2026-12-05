package com.music.bitchord.data.search

import com.music.bitchord.data.innertube.InnertubeParser
import com.music.bitchord.data.model.SearchFilter
import com.music.bitchord.data.model.SearchResult
import com.music.bitchord.data.model.TrackFilter
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The "All" page in YouTube Music's own order, read from a real answer for
 * "sencillamente bersuit": the promoted video stands as its song, and neither
 * the card's "More from YouTube" aside nor strangers' re-uploads sit among
 * the results.
 */
class AllPageOrderTest {

    private val query = "sencillamente bersuit"

    private fun page(): List<SearchResult> {
        val text = checkNotNull(javaClass.getResource("/search/sencillamente-bersuit.json")).readText()
        val parsed = InnertubeParser.parseSearchPage(Json.parseToJsonElement(text).jsonObject, includeMixedVideos = true)
        val filtered = TrackFilter.filterSearchResults(parsed.rows.distinctBy(::label), query, SearchFilter.ALL)
        return VideoRows.withAudio(filtered, VideoRows.pagePairs(filtered))
    }

    private fun label(row: SearchResult): String = when (row) {
        is SearchResult.TopTrack -> "${row.song.title} / ${row.song.artist}${if (row.song.isVideo) " (video)" else ""}"
        is SearchResult.Track -> "${row.song.title} / ${row.song.artist}${if (row.song.isVideo) " (video)" else ""}"
        is SearchResult.Browse -> "${row.item.title} [${row.item.type}]"
    }

    @Test
    fun `the song YouTube promotes comes first and its card's aside stays out`() {
        val rows = page().map(::label)
        assertEquals("Sencillamente / Bersuit Vergarabat", rows.first())
        assertTrue(rows.toString(), rows.none { "Luna Park" in it })
        assertEquals(rows.toString(), 1, rows.count { it == "Sencillamente / Bersuit Vergarabat" })
    }

    @Test
    fun `strangers' uploads of the band are gone and the band's rows keep YouTube's order`() {
        val rows = page().map(::label)
        assertTrue(rows.toString(), rows.none { "aurorajavier" in it || it.startsWith("Sencillamente - Bersuit") })
        val soledad = rows.indexOf("La Soledad / Bersuit Vergarabat")
        val pacto = rows.indexOfFirst { it.startsWith("Un Pacto") }
        assertTrue(rows.toString(), soledad in 1 until pacto)
    }
}
