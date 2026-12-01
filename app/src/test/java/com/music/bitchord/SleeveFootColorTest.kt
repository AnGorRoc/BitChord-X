package com.music.bitchord

import androidx.compose.ui.graphics.Color
import com.music.bitchord.ui.screens.footColor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SleeveFootColorTest {

    private val black = 0xFF000000.toInt()
    private val white = 0xFFFFFFFF.toInt()
    private val red = 0xFFD02020.toInt()

    /** A 10x10 sleeve: [body] everywhere, [foot] on the bottom row from column [from]. */
    private fun sleeve(body: Int, foot: Int, from: Int = 0) =
        IntArray(100) { i -> if (i / 10 == 9 && i % 10 >= from) foot else body }

    @Test
    fun theFootsMostCommonColourWinsRatherThanAGreyMean() {
        // Half black, half white along the foot: a mean would be grey.
        val pixels = IntArray(100) { i -> if (i % 10 < 6) black else white }
        assertEquals(Color.Black, footColor(pixels, 10, 10))
    }

    @Test
    fun theLastRowOutweighsTheRowsAboveIt() {
        // The band is the bottom 12%: two rows of a 10px sleeve, the last weighted 3 to 2.
        assertEquals(Color(0xFFD02020), footColor(sleeve(body = white, foot = red), 10, 10))
    }

    @Test
    fun columnsTheCropHidesAreIgnored() {
        val pixels = IntArray(100) { i -> if (i % 10 == 0 || i % 10 == 9) red else white }
        assertEquals(Color.White, footColor(pixels, 10, 10, visibleWidth = 0.8f))
    }

    @Test
    fun nothingToReadGivesNull() {
        assertNull(footColor(IntArray(0), 0, 0))
        assertNull(footColor(IntArray(100) { 0 }, 10, 10))
    }
}
