package com.music.bitchord.ui.components

import coil3.Extras
import coil3.request.ImageRequest

/**
 * How urgently a cover is wanted, which decides who gets the network first when
 * a long list asks for more covers than the connection should be handed at once.
 *
 * Lower is more urgent. The platform's image loader reads it from the request
 * (see [artworkPriority]); a request that never says is [VISIBLE].
 */
object ArtworkPriority {
    /** The cover of the song playing, and the surfaces that draw it. Never waits. */
    const val PLAYER = 0

    /** A row or card that is on screen now. Newest first, since that is where the scroll is. */
    const val VISIBLE = 1

    /** Warming the cache for rows the scroll has not reached. Yields to everything else. */
    const val PREFETCH = 2
}

/** The [ArtworkPriority] a request carries. */
val ArtworkPriorityKey: Extras.Key<Int> = Extras.Key(default = ArtworkPriority.VISIBLE)

/** Marks this request with an [ArtworkPriority] level. */
fun ImageRequest.Builder.artworkPriority(level: Int): ImageRequest.Builder =
    apply { extras[ArtworkPriorityKey] = level }
