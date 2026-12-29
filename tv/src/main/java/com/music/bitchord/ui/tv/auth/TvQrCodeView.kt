package com.music.bitchord.ui.tv.auth

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun TvQrCodeView(
    content: String,
    modifier: Modifier = Modifier,
    size: Dp = 152.dp,
    quietZone: Int = 3,
) {
    val density = LocalDensity.current
    val targetPx = maxOf(with(density) { (size - 20.dp).roundToPx() }, 384)
    val image by produceState<ImageBitmap?>(null, content, targetPx, quietZone) {
        value = withContext(Dispatchers.Default) {
            renderTvQr(content, targetPx, quietZone)
        }
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(13.dp))
            .background(Color.White)
            .padding(10.dp),
        contentAlignment = Alignment.Center,
    ) {
        image?.let {
            Image(
                bitmap = it,
                contentDescription = null,
                filterQuality = FilterQuality.None,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

private fun renderTvQr(content: String, sidePx: Int, quietZone: Int): ImageBitmap? {
    if (content.isBlank() || sidePx <= 0) return null
    val matrix = runCatching {
        QRCodeWriter().encode(
            content,
            BarcodeFormat.QR_CODE,
            0,
            0,
            mapOf(
                EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
                EncodeHintType.MARGIN to quietZone.coerceAtLeast(0),
                EncodeHintType.CHARACTER_SET to "UTF-8",
            ),
        )
    }.getOrNull() ?: return null

    val modules = matrix.width
    if (modules <= 0) return null

    val scale = maxOf(4, sidePx / modules)
    val actualPx = modules * scale
    val fgArgb = Color(0xFF08080B).toArgb()
    val pixels = IntArray(actualPx * actualPx)

    for (my in 0 until modules) {
        val rowBase = my * scale * actualPx
        for (mx in 0 until modules) {
            if (!matrix.get(mx, my)) continue
            val colStart = mx * scale
            for (dy in 0 until scale) {
                val offset = rowBase + dy * actualPx + colStart
                pixels.fill(fgArgb, offset, offset + scale)
            }
        }
    }

    return Bitmap.createBitmap(pixels, actualPx, actualPx, Bitmap.Config.ARGB_8888).asImageBitmap()
}
