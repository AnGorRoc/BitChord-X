package com.music.bitchord

import com.music.bitchord.data.canvas.CanvasLookupLane
import com.music.bitchord.data.canvas.CanvasUrgency
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.advanceUntilIdle
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CanvasLookupLaneTest {
    @Test
    fun waitingLookupsRunPlayerFirstThenNewest() = runTest {
        val lane = CanvasLookupLane()
        val gate = CompletableDeferred<Unit>()
        val order = mutableListOf<String>()
        launch { lane.run(CanvasUrgency.NEXT) { gate.await() } }
        advanceUntilIdle()
        launch { lane.run(CanvasUrgency.NEXT) { order += "next" } }
        advanceUntilIdle()
        launch { lane.run(CanvasUrgency.VISIBLE) { order += "visible-old" } }
        advanceUntilIdle()
        launch { lane.run(CanvasUrgency.VISIBLE) { order += "visible-new" } }
        advanceUntilIdle()
        launch { lane.run(CanvasUrgency.PLAYER) { order += "player" } }
        advanceUntilIdle()
        gate.complete(Unit)
        advanceUntilIdle()
        assertEquals(listOf("player", "visible-new", "visible-old", "next"), order)
    }

    @Test
    fun aCancelledWaiterDoesNotBlockTheLine() = runTest {
        val lane = CanvasLookupLane()
        val gate = CompletableDeferred<Unit>()
        val order = mutableListOf<String>()
        launch { lane.run(CanvasUrgency.NEXT) { gate.await() } }
        advanceUntilIdle()
        val skipped = launch { lane.run(CanvasUrgency.PLAYER) { order += "skipped" } }
        advanceUntilIdle()
        launch { lane.run(CanvasUrgency.NEXT) { order += "after" } }
        advanceUntilIdle()
        skipped.cancel()
        advanceUntilIdle()
        gate.complete(Unit)
        advanceUntilIdle()
        assertEquals(listOf("after"), order)
    }
}
