package com.music.bitchord.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.R
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.data.spotify.DeviceLikesImporter
import com.music.bitchord.data.spotify.DeviceLikesState
import com.music.bitchord.data.spotify.ExportErrorKind
import dev.chrisbanes.haze.HazeState
import androidx.compose.ui.graphics.luminance

private enum class LikesStep { INTRO, RUNNING, DONE, FAILED }

/**
 * Hands the songs liked on this device over to the signed-in YouTube Music
 * account, as likes. It wears the same frosted card as the other dialogs and
 * follows [DeviceLikesImporter], which runs in its own scope: closing the
 * dialog while it runs only hides it, and the menu row keeps showing the count.
 */
@Composable
fun DeviceLikesImportAlert(
    hazeState: HazeState,
    songs: List<Song>,
    onDismiss: () -> Unit,
) {
    val reduceDynamicBlur by AppSettings.reduceDynamicBlur.collectAsStateWithLifecycle()
    val state by DeviceLikesImporter.state.collectAsStateWithLifecycle()
    val step = when (state) {
        DeviceLikesState.Idle -> LikesStep.INTRO
        is DeviceLikesState.Running -> LikesStep.RUNNING
        is DeviceLikesState.Done -> LikesStep.DONE
        is DeviceLikesState.Failed -> LikesStep.FAILED
    }
    val total = remember(songs) { songs.map { it.videoId }.distinct().size }
    val pendingCount = remember(songs, state) { DeviceLikesImporter.pending(songs).size }

    fun close() {
        DeviceLikesImporter.dismiss()
        onDismiss()
    }

    val dialogShape = RoundedCornerShape(26.dp)
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val glass = rememberModalGlass()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .hiddenUntilReady(glass)
            .background(MODAL_SCRIM_COLOR)
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() },
                onClick = { if (step != LikesStep.RUNNING) close() else onDismiss() },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 24.dp)
                .widthIn(min = 300.dp, max = 360.dp)
                .fillMaxWidth()
                .dialogFrostBackground(
                    hazeState = hazeState,
                    reduceDynamicBlur = reduceDynamicBlur,
                    shape = dialogShape,
                    fill = dialogCardFill(),
                    borderColor = if (isDark) DIALOG_EDGE_COLOR else DIALOG_LIGHT_EDGE_COLOR,
                    alpha = if (isDark) DIALOG_FROST_ALPHA else DIALOG_LIGHT_FROST_ALPHA,
                    glass = glass,
                )
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() },
                    onClick = {},
                )
                .animateContentSize(spring(dampingRatio = 0.82f, stiffness = 380f))
                .padding(horizontal = 22.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            AnimatedContent(
                targetState = step,
                transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(160)) },
                label = "DeviceLikesStep",
            ) { current ->
                when (current) {
                    LikesStep.INTRO -> IntroView(
                        total = total,
                        pending = pendingCount,
                        onStart = { DeviceLikesImporter.start(songs) },
                        onCancel = ::close,
                    )
                    LikesStep.RUNNING -> {
                        val running = state as? DeviceLikesState.Running
                        RunningView(
                            done = running?.done ?: 0,
                            total = running?.total ?: pendingCount,
                            throttled = running?.throttled == true,
                            onBackground = onDismiss,
                            onStop = { DeviceLikesImporter.cancel() },
                        )
                    }
                    LikesStep.DONE -> {
                        val done = state as? DeviceLikesState.Done
                        DoneView(liked = done?.liked ?: 0, onDone = ::close)
                    }
                    LikesStep.FAILED -> {
                        val failed = state as? DeviceLikesState.Failed
                        FailedView(
                            failed = failed,
                            onRetry = {
                                DeviceLikesImporter.dismiss()
                                DeviceLikesImporter.start(songs)
                            },
                            onClose = ::close,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PrimaryButton(text: String, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp),
        shape = RoundedCornerShape(percent = 50),
        colors = ButtonDefaults.buttonColors(
            containerColor = dialogInk(),
            contentColor = dialogInkInverse(),
        ),
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold, fontSize = 14.sp))
    }
}

@Composable
private fun QuietButton(text: String, onClick: () -> Unit) {
    TextButton(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = dialogInk().copy(alpha = 0.60f),
        )
    }
}

@Composable
private fun Title(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold, fontSize = 20.sp),
        color = dialogInk(),
        textAlign = TextAlign.Center,
    )
}

@Composable
private fun Body(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp, lineHeight = 17.sp),
        color = dialogInk().copy(alpha = 0.70f),
        textAlign = TextAlign.Center,
        modifier = Modifier.padding(top = 6.dp),
    )
}

@Composable
private fun Chip(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold, fontSize = 12.sp),
        color = dialogInk(),
        modifier = Modifier
            .clip(RoundedCornerShape(percent = 50))
            .background(dialogInk().copy(alpha = 0.10f))
            .padding(horizontal = 11.dp, vertical = 5.dp),
    )
}

@Composable
private fun IntroView(total: Int, pending: Int, onStart: () -> Unit, onCancel: () -> Unit) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        DeviceLikedCover(
            modifier = Modifier
                .size(76.dp)
                .clip(RoundedCornerShape(18.dp)),
        )
        Spacer(Modifier.height(16.dp))
        Title(stringResource(R.string.device_likes_title))
        Body(stringResource(R.string.device_likes_desc))
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Chip(stringResource(R.string.device_likes_stat_songs, total))
            if (total > pending) Chip(stringResource(R.string.device_likes_stat_already, total - pending))
        }
        Spacer(Modifier.height(20.dp))
        if (pending > 0) {
            PrimaryButton(stringResource(R.string.device_likes_start, pending), onStart)
            Spacer(Modifier.height(4.dp))
            QuietButton(stringResource(R.string.spotify_import_cancel), onCancel)
        } else {
            Text(
                text = stringResource(R.string.device_likes_nothing),
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                color = dialogInk().copy(alpha = 0.70f),
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(16.dp))
            PrimaryButton(stringResource(R.string.device_likes_close), onCancel)
        }
    }
}

/**
 * A ring that fills as likes land: a rounded arc over a faint track, with a
 * soft glow chasing its head while it runs. The percentage sits in the middle.
 */
@Composable
private fun ProgressRing(progress: Float, running: Boolean, content: @Composable () -> Unit) {
    val animated by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 0.9f, stiffness = 120f),
        label = "likesRing",
    )
    val spin by rememberInfiniteTransition(label = "likesSpin").animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(2600, easing = LinearEasing), RepeatMode.Restart),
        label = "likesSpinAngle",
    )
    val ink = dialogInk()
    val accent = MaterialTheme.colorScheme.primary
    Box(Modifier.size(132.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 9.dp.toPx()
            val inset = stroke / 2 + 4.dp.toPx()
            val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
            val topLeft = Offset(inset, inset)
            drawArc(
                color = ink.copy(alpha = 0.12f),
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(stroke, cap = StrokeCap.Round),
            )
            if (running) {
                // The idle shimmer: a short bright dash orbiting the ring.
                drawArc(
                    brush = Brush.sweepGradient(listOf(Color.Transparent, accent.copy(alpha = 0.35f))),
                    startAngle = spin - 60f,
                    sweepAngle = 60f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(stroke * 0.55f, cap = StrokeCap.Round),
                )
            }
            if (animated > 0f) {
                drawArc(
                    brush = Brush.sweepGradient(listOf(accent.copy(alpha = 0.55f), ink, accent.copy(alpha = 0.55f))),
                    startAngle = -90f,
                    sweepAngle = 360f * animated,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(stroke, cap = StrokeCap.Round),
                )
            }
        }
        content()
    }
}

@Composable
private fun RunningView(done: Int, total: Int, throttled: Boolean, onBackground: () -> Unit, onStop: () -> Unit) {
    val progress = if (total > 0) done.toFloat() / total else 0f
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        ProgressRing(progress, running = !throttled) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "${(progress * 100).toInt()}%",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold, fontSize = 28.sp),
                    color = dialogInk(),
                )
                Text(
                    text = stringResource(R.string.yt_export_value_progress, done, total),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                    color = dialogInk().copy(alpha = 0.60f),
                )
            }
        }
        Spacer(Modifier.height(18.dp))
        Title(stringResource(R.string.device_likes_running_title))
        Body(
            stringResource(
                if (throttled) R.string.device_likes_throttled else R.string.device_likes_running_desc,
            ),
        )
        Spacer(Modifier.height(20.dp))
        PrimaryButton(stringResource(R.string.device_likes_background), onBackground)
        Spacer(Modifier.height(4.dp))
        QuietButton(stringResource(R.string.device_likes_stop), onStop)
    }
}

@Composable
private fun DoneView(liked: Int, onDone: () -> Unit) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(Icons.Rounded.CheckCircle, null, tint = dialogInk(), modifier = Modifier.size(56.dp))
        Spacer(Modifier.height(14.dp))
        Title(stringResource(R.string.device_likes_done_title))
        Body(
            if (liked > 0) stringResource(R.string.device_likes_done_desc, liked)
            else stringResource(R.string.device_likes_nothing),
        )
        Spacer(Modifier.height(20.dp))
        PrimaryButton(stringResource(R.string.spotify_import_done_button), onDone)
    }
}

@Composable
private fun FailedView(failed: DeviceLikesState.Failed?, onRetry: () -> Unit, onClose: () -> Unit) {
    val done = failed?.done ?: 0
    val total = failed?.total ?: 0
    val message = when (failed?.kind) {
        ExportErrorKind.RATE_LIMITED -> stringResource(R.string.device_likes_failed_rate, done, total)
        ExportErrorKind.NETWORK -> stringResource(R.string.device_likes_failed_network, done, total)
        ExportErrorKind.SIGNED_OUT -> stringResource(R.string.yt_export_failed_signed_out)
        else -> stringResource(R.string.device_likes_failed_other, done, total)
    }
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(Icons.Rounded.ErrorOutline, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(52.dp))
        Spacer(Modifier.height(14.dp))
        Title(stringResource(R.string.device_likes_failed_title))
        Body(message)
        Spacer(Modifier.height(20.dp))
        if (failed?.kind != ExportErrorKind.SIGNED_OUT) {
            PrimaryButton(stringResource(R.string.device_likes_retry), onRetry)
            Spacer(Modifier.height(4.dp))
            QuietButton(stringResource(R.string.device_likes_close), onClose)
        } else {
            PrimaryButton(stringResource(R.string.device_likes_close), onClose)
        }
    }
}
