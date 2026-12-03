package com.music.bitchord.ui.player

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class VideoFrameEaserTest {
    private val red = IntArray(4) { 0xFFC80000.toInt() }
    private val blue = IntArray(4) { 0xFF0000C8.toInt() }

    @Test
    fun firstStillShowsAsItIsThenSettles() {
        val easer = VideoFrameEaser()
        easer.take(red, 2, 2)
        assertContentEquals(red, easer.step())
        assertNull(easer.step())
    }

    @Test
    fun aCutDriftsOverManyStepsInsteadOfJumping() {
        val easer = VideoFrameEaser()
        easer.take(red, 2, 2)
        easer.step()
        easer.take(blue, 2, 2)
        val first = assertNotNull(easer.step())
        val redLeft = (first[0] shr 16) and 0xFF
        assertTrue(redLeft in 150..199, "one step moves only part of the way: $redLeft")

        var steps = 1
        while (easer.step() != null) steps++
        assertTrue(steps >= 5, "settles gradually, took $steps steps")
    }

    @Test
    fun blackStillsAreIgnored() {
        val easer = VideoFrameEaser()
        easer.take(IntArray(4) { 0xFF050505.toInt() }, 2, 2)
        assertNull(easer.step())
    }
}
