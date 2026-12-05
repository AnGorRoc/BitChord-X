package com.music.bitchord.ui.components

import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import com.music.bitchord.ui.graphics.argbPixels
import com.music.bitchord.ui.graphics.imageBitmapOf
import com.music.bitchord.ui.graphics.toImageBitmap
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BlurredBackdropTest {

    @Test
    fun `blurLowerStripPng crops only the lower strip and decodes cleanly through Coil`() = runBlocking {
        // Top 60% pure red, bottom 40% pure blue.
        val size = 100
        val pixels = IntArray(size * size) { idx ->
            val y = idx / size
            if (y < 60) 0xFFFF0000.toInt() else 0xFF0000FF.toInt()
        }
        val input = imageBitmapOf(pixels, size, size)

        val png = blurLowerStripPng(input)
        assertNotNull(png)
        assertTrue(png!!.isNotEmpty())

        val request = ImageRequest.Builder(PlatformContext.INSTANCE)
            .data(png)
            .build()
        val result = SingletonImageLoader.get(PlatformContext.INSTANCE).execute(request) as? SuccessResult
        assertNotNull("Coil must decode the PNG ByteArray backdrop", result)

        val decoded = result!!.image.toImageBitmap()
        assertEquals(48, decoded.width)
        assertEquals(19, decoded.height)

        // Because only the lower 40% (blue) strip was sampled, red must not leak into the backdrop.
        val outPixels = decoded.argbPixels()
        for (p in outPixels) {
            val r = (p ushr 16) and 0xFF
            val b = p and 0xFF
            assertEquals(0, r)
            assertEquals(255, b)
        }
    }
}
