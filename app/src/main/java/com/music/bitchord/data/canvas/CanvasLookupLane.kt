package com.music.bitchord.data.canvas

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CancellationException

/** How soon a canvas is wanted. Lower is sooner; the cover's [com.music.bitchord.ui.components.ArtworkPriority] levels, in the same order. */
object CanvasUrgency {
    /** The track playing now (or the one the mix is fading into): its clip belongs with its cover. */
    const val PLAYER = 0

    /** A page the listener is looking at, such as an album header. */
    const val VISIBLE = 1

    /** A track that is merely next in line. */
    const val NEXT = 2
}

/**
 * One canvas lookup at a time, served most-urgent first.
 *
 * Lookups used to queue on a plain mutex, first come first served, so skipping
 * through a queue left the clip of the song actually playing waiting behind the
 * lookups of tracks already skipped. Here the waiters are ordered by urgency
 * and, among equals, newest first — the latest request is the one the listener
 * is looking at. A waiter whose caller was cancelled drops out of the line.
 */
internal class CanvasLookupLane {
    private class Waiter(val urgency: Int, val order: Long) {
        val turn = CompletableDeferred<Unit>()
    }

    private val waiting = ArrayList<Waiter>()
    private var busy = false
    private var counter = 0L

    suspend fun <T> run(urgency: Int, block: suspend () -> T): T {
        acquire(urgency)
        try {
            return block()
        } finally {
            release()
        }
    }

    private suspend fun acquire(urgency: Int) {
        val waiter = synchronized(this) {
            if (!busy && waiting.isEmpty()) {
                busy = true
                return
            }
            Waiter(urgency, counter++).also { waiting += it }
        }
        try {
            waiter.turn.await()
        } catch (e: CancellationException) {
            val granted = synchronized(this) { !waiting.remove(waiter) }
            // The turn may have been handed over just as we were cancelled.
            if (granted) release()
            throw e
        }
    }

    private fun release() {
        synchronized(this) {
            val next = waiting.minWithOrNull(compareBy<Waiter> { it.urgency }.thenByDescending { it.order })
            if (next == null) {
                busy = false
            } else {
                waiting.remove(next)
                next.turn.complete(Unit)
            }
        }
    }
}
