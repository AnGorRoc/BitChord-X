package com.music.bitchord

import com.music.bitchord.data.canvas.InkRecolorTransformation
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InkRecolorTest {

    private val white = 0xFFFFFFFF.toInt()

    @Test
    fun greyInkTakesThePageColourAndColouredInkStays() {
        val black = 0xFF000000.toInt()
        val halfGrey = 0x80777777.toInt()
        val red = 0xFFD0202A.toInt()
        val pixels = intArrayOf(0, 0, black, halfGrey, red)
        assertTrue(InkRecolorTransformation.recolorInPlace(pixels, white))
        assertEquals(0, pixels[0])
        assertEquals(white, pixels[2])
        assertEquals(0x80FFFFFF.toInt(), pixels[3])
        assertEquals(red, pixels[4])
    }

    @Test
    fun aLogoBoxedOnAnOpaqueBackgroundIsLeftAlone() {
        val boxed = IntArray(10) { 0xFF000000.toInt() }
        val before = boxed.copyOf()
        assertFalse(InkRecolorTransformation.recolorInPlace(boxed, white))
        assertArrayEquals(before, boxed)
    }
}
