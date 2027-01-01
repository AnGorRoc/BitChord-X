package com.music.bitchord.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.data.settings.AppSettings

/**
 * A unique queue result, so repeating the same action restarts its lifetime.
 *
 * Most notices are a sentence and nothing else. One that offers a way out —
 * see [LosslessDataNotice][com.music.bitchord.data.settings.LosslessDataNotice]
 * — also carries an [actionLabel] with its [onAction], and a close button
 * described by [closeDescription]; [onExpire] hears when it ran out untouched.
 */
data class QueueActionNotice(
    val id: Int,
    val message: String,
    val durationMs: Long = DEFAULT_DURATION_MS,
    val actionLabel: String? = null,
    val onAction: (() -> Unit)? = null,
    val closeDescription: String? = null,
    val onClose: (() -> Unit)? = null,
    val onExpire: (() -> Unit)? = null,
) {
    companion object {
        const val DEFAULT_DURATION_MS = 3_000L
    }
}

/** Brief queue confirmation shown immediately above the mini player. */
@Composable
fun QueueActionNoticeHost(
    notice: QueueActionNotice?,
    modifier: Modifier = Modifier,
) {
    val reduceAnimation by AppSettings.reduceAnimation.collectAsStateWithLifecycle()

    AnimatedContent(
        targetState = notice,
        transitionSpec = {
            if (reduceAnimation) {
                EnterTransition.None togetherWith ExitTransition.None
            } else {
                (fadeIn() + slideInVertically { height -> height / 2 }) togetherWith
                    (fadeOut() + slideOutVertically { height -> height / 2 })
            }
        },
        contentKey = { it?.id },
        label = "queueActionNotice",
        modifier = modifier.fillMaxWidth(),
    ) { current ->
        if (current != null) {
            val shape = remember { RoundedCornerShape(22.dp) }
            val isLight = MaterialTheme.colorScheme.surface.luminance() > 0.5f
            val containerColor = LocalChromeSurface.current()
                ?: MaterialTheme.colorScheme.surfaceContainerHigh
            val contentColor = MaterialTheme.colorScheme.onSurface
            val borderColor = if (isLight) {
                Color.Black.copy(alpha = 0.08f)
            } else {
                Color.White.copy(alpha = 0.12f)
            }
            val useGlass = LocalLiquidGlassEnabled.current && isGlassSupported()

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 8.dp)
                    .shadow(
                        elevation = 8.dp,
                        shape = shape,
                        ambientColor = Color.Black.copy(alpha = if (isLight) 0.12f else 0.35f),
                        spotColor = Color.Black.copy(alpha = if (isLight) 0.12f else 0.35f),
                    )
                    .then(
                        if (useGlass) {
                            Modifier.lightweightLiquidGlass(shape = shape, fallbackColor = containerColor)
                        } else {
                            Modifier
                                .clip(shape)
                                .background(containerColor)
                                .border(0.5.dp, borderColor, shape)
                        },
                    )
                    .semantics { liveRegion = LiveRegionMode.Polite },
            ) {
                CompositionLocalProvider(LocalContentColor provides contentColor) {
                    val action = current.onAction?.takeIf { current.actionLabel != null }
                    val close = current.onClose
                    if (action == null && close == null) {
                        Text(
                            text = current.message,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = contentColor,
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 13.dp),
                        )
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = current.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = contentColor,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(start = 18.dp, top = 12.dp, bottom = 12.dp, end = 8.dp),
                            )
                            if (action != null) {
                                TextButton(onClick = action) {
                                    Text(
                                        text = current.actionLabel!!,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                            }
                            if (close != null) {
                                IconButton(onClick = close) {
                                    Icon(
                                        Icons.Rounded.Close,
                                        contentDescription = current.closeDescription,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
