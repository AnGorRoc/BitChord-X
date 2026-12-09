package com.music.bitchord.ui.components

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.music.bitchord.sharedui.resources.Res
import com.music.bitchord.sharedui.resources.app_logo
import org.jetbrains.compose.resources.imageResource
import kotlin.math.roundToInt

/** Logo.png's pixels: the icon is the leftmost square, the wordmark follows to [LOGO_CONTENT_W]. */
private const val LOGO_H = 512
private const val LOGO_ICON_W = 512
private const val LOGO_CONTENT_W = 1997
private const val LOGO_WORD_START = 560

/**
 * The app's logo, drawn from Logo.png — the one source of the mark everywhere in the UI.
 *
 * The whole lockup (icon and wordmark) unless [markOnly]. The file's wordmark is white, so it is
 * recoloured to [wordColor] to stay legible on light surfaces; the icon keeps its own colours.
 * Size it by its height: the width follows the artwork's proportions.
 */
@Composable
fun AppLogo(
    modifier: Modifier = Modifier,
    markOnly: Boolean = false,
    wordColor: Color = MaterialTheme.colorScheme.onBackground,
    contentDescription: String? = null,
) {
    val image = imageResource(Res.drawable.app_logo)
    val sourceW = if (markOnly) LOGO_ICON_W else LOGO_CONTENT_W
    Spacer(
        modifier
            .aspectRatio(sourceW.toFloat() / LOGO_H)
            .then(if (contentDescription != null) Modifier.semantics { this.contentDescription = contentDescription } else Modifier)
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawBehind {
                drawImage(
                    image = image,
                    srcOffset = IntOffset.Zero,
                    srcSize = IntSize(sourceW, LOGO_H),
                    dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
                    filterQuality = FilterQuality.High,
                )
                if (!markOnly) {
                    val from = size.width * LOGO_WORD_START / LOGO_CONTENT_W
                    // SrcIn keeps the colour only where the wordmark's pixels are.
                    drawRect(
                        color = wordColor,
                        topLeft = Offset(from, 0f),
                        size = Size(size.width - from, size.height),
                        blendMode = BlendMode.SrcIn,
                    )
                }
            },
    )
}
