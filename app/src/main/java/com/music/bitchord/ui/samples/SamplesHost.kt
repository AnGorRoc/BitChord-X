package com.music.bitchord.ui.samples

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.TransformOrigin
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.samples.SampleFilter
import com.music.bitchord.data.samples.SampleSeed

/**
 * Exact window-coordinate bounds of the real MiniPlayer's artwork and text column
 * so Samples can fly its cover + title + artist straight onto them with zero fake capsule.
 */
data class MiniPlayerMorphBounds(
    val artBounds: Rect,
    val textBounds: Rect,
)

/**
 * Full-screen host for BitChordX Samples, mounted over the main window
 * alongside [com.music.bitchord.ui.replay.year.ReplayYearHost].
 *
 * Uses a dynamic spring reveal animation on open and cleanly handles
 * pausing/restoring the main player. When handing off into the real MiniPlayer
 * capsule, exits cleanly with zero redundant slide so the morphed elements
 * land 1:1 on the real MiniPlayer.
 */
@Composable
fun SamplesHost(
    open: Boolean,
    initialSeed: SampleSeed = SampleSeed.Filter(SampleFilter.FOR_YOU),
    isMainPlayerPlaying: Boolean,
    miniPlayerTargetBounds: MiniPlayerMorphBounds? = null,
    onPauseMainPlayer: () -> Unit,
    onResumeMainPlayer: () -> Unit,
    onClose: () -> Unit,
    onPlayFullSong: (Song, startPositionMs: Long, openLyrics: Boolean) -> Unit,
    onAddToQueue: (Song) -> Unit,
    onAddToPlaylist: (Song) -> Unit,
    onToggleLike: (Song) -> Unit,
    onOpenArtist: (browseId: String?, name: String) -> Unit,
) {
    BackHandler(enabled = open, onBack = onClose)

    var handedOffToMainPlayer by remember { mutableStateOf(false) }
    LaunchedEffect(open) {
        if (open) handedOffToMainPlayer = false
    }

    AnimatedVisibility(
        visible = open,
        enter = fadeIn(tween(220)) +
            scaleIn(
                initialScale = 0.88f,
                transformOrigin = TransformOrigin(0.5f, 0.35f),
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioLowBouncy,
                    stiffness = Spring.StiffnessMediumLow,
                ),
            ) +
            slideInVertically(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow,
                ),
            ) { it / 8 },
        exit = if (handedOffToMainPlayer) {
            ExitTransition.None
        } else {
            fadeOut(tween(180)) +
                scaleOut(
                    targetScale = 0.92f,
                    transformOrigin = TransformOrigin(0.5f, 0.45f),
                    animationSpec = tween(200),
                ) +
                slideOutVertically(tween(200)) { it / 10 }
        },
    ) {
        // Samples always has priority over the normal player while open.
        LaunchedEffect(open, isMainPlayerPlaying, handedOffToMainPlayer) {
            if (open && isMainPlayerPlaying && !handedOffToMainPlayer) {
                onPauseMainPlayer()
            }
        }

        DisposableEffect(Unit) {
            val wasPlaying = isMainPlayerPlaying
            if (wasPlaying) onPauseMainPlayer()
            onDispose {
                if (wasPlaying && !handedOffToMainPlayer) {
                    onResumeMainPlayer()
                }
            }
        }

        SamplesScreen(
            initialSeed = initialSeed,
            miniPlayerTargetBounds = miniPlayerTargetBounds,
            onClose = onClose,
            onStartPlayFullSong = { song, posMs, openLyrics ->
                handedOffToMainPlayer = true
                onPlayFullSong(song, posMs, openLyrics)
            },
            onFinishPlayFullHandoff = onClose,
            onAddToQueue = onAddToQueue,
            onAddToPlaylist = onAddToPlaylist,
            onToggleLike = onToggleLike,
            onOpenArtist = { browseId, name ->
                onClose()
                onOpenArtist(browseId, name)
            },
        )
    }
}
