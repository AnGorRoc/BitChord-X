package com.music.bitchord.data.lyrics

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LyricsOffsetsTest {

    @Test
    fun `offsetFor returns zero for unknown or blank song`() {
        val offsets = mapOf("songA" to 400)
        assertEquals(0, LyricsOffsets.offsetFor(offsets, null))
        assertEquals(0, LyricsOffsets.offsetFor(offsets, ""))
        assertEquals(0, LyricsOffsets.offsetFor(offsets, "songB"))
        assertEquals(400, LyricsOffsets.offsetFor(offsets, "songA"))
    }

    @Test
    fun `updated stores non-zero clamped values and removes zero`() {
        var offsets = emptyMap<String, Int>()

        offsets = LyricsOffsets.updated(offsets, "songA", 1_200)
        offsets = LyricsOffsets.updated(offsets, "songB", -9_999)
        assertEquals(1_200, LyricsOffsets.offsetFor(offsets, "songA"))
        assertEquals(LyricsOffsets.MIN_OFFSET_MS, LyricsOffsets.offsetFor(offsets, "songB"))

        offsets = LyricsOffsets.updated(offsets, "songA", 0)
        assertEquals(0, LyricsOffsets.offsetFor(offsets, "songA"))
        assertTrue("songA" !in offsets)
        assertEquals(LyricsOffsets.MIN_OFFSET_MS, LyricsOffsets.offsetFor(offsets, "songB"))
    }

    @Test
    fun `encode and decode round-trip per-song offsets and ignore invalid entries`() {
        val encoded = LyricsOffsets.encode(
            mapOf(
                "songA" to 600,
                "songB" to -1_500,
                "zero" to 0,
                "" to 200,
            ),
        )
        val decoded = LyricsOffsets.decode(encoded)
        assertEquals(mapOf("songA" to 600, "songB" to -1_500), decoded)

        assertEquals(emptyMap(), LyricsOffsets.decode(null))
        assertEquals(emptyMap(), LyricsOffsets.decode("not json"))
        assertEquals(
            mapOf("songC" to LyricsOffsets.MAX_OFFSET_MS),
            LyricsOffsets.decode("""{"songC":9000,"bad":"x","zero":0,"":100}"""),
        )
    }
}
