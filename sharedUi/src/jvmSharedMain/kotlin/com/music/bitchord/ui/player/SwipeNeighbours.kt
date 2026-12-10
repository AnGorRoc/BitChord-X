package com.music.bitchord.ui.player

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.constrain
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.offset
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.model.artworkAt

/** The layer of [transition] that is not [song]: the neighbour the finger is pulling in. */
private fun SongInfoTransition.neighbourOf(song: Song): SongInfoLayer? =
    layers.firstOrNull { it.song.videoId != song.videoId || it.song.queueEntryId != song.queueEntryId }

/**
 * The neighbouring track's cover, riding in beside the sleeve while a swipe is under way, so the
 * gesture reads as sliding a carousel rather than dragging one picture off the screen. It exists
 * only while the transition holds a second layer, and settles to the sleeve's place with it.
 */
@Composable
internal fun SwipeNeighbourSleeve(
    transition: SongInfoTransition,
    song: Song,
    start: () -> Dp,
    top: () -> Dp,
    size: () -> Dp,
    visibility: () -> Float,
    modifier: Modifier = Modifier,
    /** Wider than tall, for the full-bleed banner; false means the sleeve's square. */
    fillWidth: Boolean = false,
    shape: Shape = TileShape,
    scale: () -> Float = { 1f },
    /** Melts the bottom edge into the backdrop the way the full-bleed hero does, so the banner has no hard edge. */
    bottomFade: Boolean = false,
) {
    val layer = transition.neighbourOf(song) ?: return
    val url = rememberRemoteArtworkUrl(layer.song)
    val context = LocalPlatformContext.current
    val request = remember(url) {
        ImageRequest.Builder(context).data(url?.artworkAt(ART_PX)).size(ART_PX).build()
    }
    Box(
        modifier = modifier
            .offset { IntOffset(start().roundToPx(), top().roundToPx()) }
            .layout { measurable, constraints ->
                val w = if (fillWidth) constraints.maxWidth else size().roundToPx()
                val placeable = measurable.measure(
                    constraints.constrain(Constraints.fixed(w, size().roundToPx())),
                )
                layout(placeable.width, placeable.height) { placeable.placeRelative(0, 0) }
            }
            .graphicsLayer {
                // The same pitch and the same x as the current layer and the title: one carousel.
                translationX = layer.x * transition.width
                val s = scale()
                scaleX = s
                scaleY = s
                alpha = visibility()
                if (bottomFade) compositingStrategy = CompositingStrategy.Offscreen
            }
            .clip(shape)
            .then(if (bottomFade) Modifier.artworkBottomFade({ 1f }, { HERO_FADE_FRACTION }) else Modifier),
    ) {
        if (url != null) {
            AsyncImage(
                model = request,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

/**
 * The neighbouring track's blurred backdrop, sliding in from the side the finger pulls towards
 * while the current one slides out, so the colour behind the player travels with the cover.
 */
@Composable
internal fun SwipeNeighbourBackdrop(
    transition: SongInfoTransition,
    song: Song,
    /** Where the artwork stops and the mesh hangs from: the same seam the current backdrop has. */
    seamTarget: () -> Dp = { 0.dp },
    modifier: Modifier = Modifier,
) {
    val layer = transition.neighbourOf(song) ?: return
    val url = rememberRemoteArtworkUrl(layer.song)
    Box(modifier = modifier.fillMaxSize()) {
        PlayerMeshBackdrop(
            trackKey = layer.song.videoId,
            imageUrl = url,
            canvasFrame = { null },
            seamTarget = seamTarget,
            alpha = { 1f },
            snap = true,
            modifier = Modifier.graphicsLayer {
                translationX = layer.x * transition.width
            },
        )
    }
}

/** How far (in viewport widths) the current track's layer has been pulled; 0 when nothing is. */
internal fun SongInfoTransition.currentShift(song: Song): Float =
    layers.firstOrNull { it.song.videoId == song.videoId && it.song.queueEntryId == song.queueEntryId }?.x ?: 0f

/** [currentShift] in pixels: what every part of the current track's picture is translated by. */
internal fun SongInfoTransition.currentShiftPx(song: Song): Float = currentShift(song) * width
