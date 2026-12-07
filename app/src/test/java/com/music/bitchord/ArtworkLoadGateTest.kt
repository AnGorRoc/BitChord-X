package com.music.bitchord

import com.music.bitchord.data.image.ArtworkLoadGate
import com.music.bitchord.ui.components.ArtworkPriority
import java.io.IOException
import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ArtworkLoadGateTest {
    @Test
    fun waitingLoadsGoPlayerThenNewestVisibleThenPrefetch() {
        val gate = ArtworkLoadGate(permits = 1)
        gate.enter(ArtworkPriority.VISIBLE) { false } // takes the only permit
        val order = Collections.synchronizedList(mutableListOf<String>())
        val done = CountDownLatch(4)
        fun start(name: String, priority: Int) = thread {
            gate.enter(priority) { false }
            order += name
            gate.leave()
            done.countDown()
        }.also { Thread.sleep(80) }
        start("prefetch", ArtworkPriority.PREFETCH)
        start("visible-old", ArtworkPriority.VISIBLE)
        start("visible-new", ArtworkPriority.VISIBLE)
        start("player", ArtworkPriority.PLAYER)
        gate.leave()
        assertTrue(done.await(5, TimeUnit.SECONDS))
        assertEquals(listOf("player", "visible-new", "visible-old", "prefetch"), order)
    }

    @Test
    fun aCancelledWaiterLeavesWithoutRunning() {
        val gate = ArtworkLoadGate(permits = 1)
        gate.enter(ArtworkPriority.VISIBLE) { false }
        var cancelled = false
        val failure = arrayOfNulls<Throwable>(1)
        val t = thread {
            try { gate.enter(ArtworkPriority.VISIBLE) { cancelled } } catch (e: Throwable) { failure[0] = e }
        }
        Thread.sleep(100)
        cancelled = true
        t.join(2000)
        assertTrue(failure[0] is IOException)
        assertEquals(1, gate.runningCount())
    }

    @Test
    fun prefetchLeavesPermitsFreeForVisibleCovers() {
        val gate = ArtworkLoadGate(permits = 3)
        gate.enter(ArtworkPriority.PREFETCH) { false } // 0 < 3-2: goes
        var second = false
        val t = thread { gate.enter(ArtworkPriority.PREFETCH) { false }; second = true }
        Thread.sleep(150)
        assertTrue(!second)
        gate.enter(ArtworkPriority.VISIBLE) { false } // visible still has room
        t.interrupt()
    }
}
