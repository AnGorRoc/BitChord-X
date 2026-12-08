package com.music.bitchord.data.listentogether

import kotlin.math.abs
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PartyPlayheadControllerTest {

    /**
     * A player as the controller sees it, with the habits a real one has: a tempo that takes effect
     * only once [tempoLatencyMs] of already-queued audio has played out, readings thrown off by up
     * to [glitchMs] for a second after every tempo change (ExoPlayer's, measured), a clock running
     * [skewPpm] off true time, a seek that freezes it for [seekLagMs], and readings off by up to
     * [noiseMs] at the best of times.
     */
    private class SimPlayer(
        var positionMs: Double,
        val seekLagMs: Long,
        val skewPpm: Double = 0.0,
        val noiseMs: Double = 0.0,
        val trims: Boolean = true,
        val tempoLatencyMs: Long = 400,
        val glitchMs: Double = 200.0,
        /** A reading that runs ahead and snaps back, as the emulator's coarse playback head makes it. */
        val sawtoothMs: Double = 0.0,
        val sawtoothPeriodMs: Long = 1_250,
        seed: Int = 7,
    ) {
        private var heardTempo = 1.0
        private var askedTempo = 1.0
        private var askedAt = Long.MIN_VALUE / 2
        private var frozenUntil = Long.MIN_VALUE
        private val random = Random(seed)
        var seeks = 0
        var now = 0L

        fun setTempo(tempo: Double, nowMs: Long) {
            if (tempo == askedTempo) return
            askedTempo = tempo
            askedAt = nowMs
        }

        fun advance(fromMs: Long, toMs: Long) {
            var t = fromMs
            while (t < toMs) {
                if (t >= askedAt + tempoLatencyMs) heardTempo = askedTempo
                if (t >= frozenUntil) positionMs += heardTempo * (1 + skewPpm / 1e6)
                t++
            }
            now = toMs
        }

        fun settled(nowMs: Long) = nowMs >= frozenUntil

        fun seek(toMs: Long, nowMs: Long) {
            positionMs = toMs.toDouble()
            frozenUntil = nowMs + seekLagMs
            seeks++
        }

        fun read(): Long {
            val glitch = if (now - askedAt < 1_000) (random.nextDouble() * 2 - 1) * glitchMs else 0.0
            val saw = if (sawtoothMs > 0) ((now % sawtoothPeriodMs).toDouble() / sawtoothPeriodMs - 0.5) * sawtoothMs else 0.0
            return (positionMs + glitch + saw + (random.nextDouble() * 2 - 1) * noiseMs).toLong()
        }
    }

    /** Runs [seconds] of party on a 100 ms tick, the callers'; returns the errors seen after the first [settleS]. */
    private fun run(
        controller: PartyPlayheadController,
        player: SimPlayer,
        seconds: Int,
        partyAt: (Long) -> Long = { it },
        settleS: Int = 0,
        startMs: Long = 0,
    ): List<Double> {
        val errors = mutableListOf<Double>()
        var now = startMs
        while (now < startMs + seconds * 1_000L) {
            val next = now + TICK
            player.advance(now, next)
            now = next
            if (!player.settled(now)) continue
            val step = controller.step(now, player.read(), partyAt(now), canTrim = player.trims)
            step.seekToMs?.let { player.seek(it, now) }
            if (player.trims) player.setTempo(step.tempo, now)
            if (now >= startMs + settleS * 1_000L) errors += player.positionMs - partyAt(now)
        }
        return errors
    }

    @Test
    fun aSmallOffsetIsTrimmedAwayWithoutASeek() {
        val controller = PartyPlayheadController()
        // 117 ms behind: what two emulators sat at, for good, under the seek-only follower.
        val player = SimPlayer(positionMs = -117.0, seekLagMs = 400)
        val errors = run(controller, player, seconds = 30, settleS = 20)
        assertEquals(0, player.seeks)
        assertTrue(errors.all { abs(it) <= 15 }, "settled errors $errors")
    }

    @Test
    fun aLargeOffsetSeeksOnceThenTrims() {
        val controller = PartyPlayheadController()
        val player = SimPlayer(positionMs = -1_500.0, seekLagMs = 350)
        val errors = run(controller, player, seconds = 40, settleS = 30)
        assertTrue(player.seeks in 1..2, "seeks ${player.seeks}")
        assertTrue(errors.all { abs(it) <= 15 }, "settled errors $errors")
    }

    @Test
    fun theSeekLeadLearnsTheSeekCost() {
        val controller = PartyPlayheadController()
        // A slow device: every seek costs 600 ms. Two parties' worth of jumps should teach it that.
        val player = SimPlayer(positionMs = 0.0, seekLagMs = 600)
        var offset = 0L
        var at = 0L
        repeat(4) {
            offset += 30_000
            val jump = offset
            run(controller, player, seconds = 8, partyAt = { it + jump }, startMs = at)
            at += 8_000
        }
        assertTrue(abs(controller.seekLeadMs - 600) <= 120, "lead ${controller.seekLeadMs}")
    }

    @Test
    fun clockSkewAndReadingNoiseStayInsideTheReleaseBand() {
        val controller = PartyPlayheadController()
        // A DAC 200 ppm fast (far worse than real hardware) and readings jittering by ±6 ms.
        val player = SimPlayer(positionMs = 40.0, seekLagMs = 300, skewPpm = 200.0, noiseMs = 6.0)
        val errors = run(controller, player, seconds = 180, settleS = 20)
        assertEquals(0, player.seeks)
        assertTrue(errors.all { abs(it) <= 25 }, "max ${errors.maxOf { abs(it) }}")
        assertTrue(errors.map { abs(it) }.average() <= 12, "mean ${errors.map { abs(it) }.average()}")
    }

    @Test
    fun theEmulatorsSawtoothReadingsStillConverge() {
        val controller = PartyPlayheadController()
        // 117 ms behind, read through a 200 ms deep, 1.25 s sawtooth: what two emulators showed.
        val player = SimPlayer(positionMs = -117.0, seekLagMs = 400, sawtoothMs = 200.0, noiseMs = 3.0)
        val errors = run(controller, player, seconds = 60, settleS = 35)
        assertEquals(0, player.seeks)
        assertTrue(errors.all { abs(it) <= 12 }, "max ${errors.maxOf { abs(it) }}")
    }

    @Test
    fun withoutTempoControlItSeeksAtATighterThreshold() {
        val controller = PartyPlayheadController()
        val player = SimPlayer(positionMs = -90.0, seekLagMs = 120, trims = false)
        val errors = run(controller, player, seconds = 20, settleS = 12)
        assertTrue(player.seeks >= 1)
        assertTrue(errors.all { abs(it) <= 45 }, "settled errors $errors")
    }

    @Test
    fun thePartyJumpingIsFollowedAtOnce() {
        val controller = PartyPlayheadController()
        val player = SimPlayer(positionMs = 0.0, seekLagMs = 200)
        run(controller, player, seconds = 5)
        // Somebody seeks a minute ahead: the very next reading moves this device.
        val step = controller.step(5_100, player.read(), 65_100, canTrim = true)
        assertNotNull(step.seekToMs)
    }

    @Test
    fun nothingIsDecidedWhileSettling() {
        val controller = PartyPlayheadController()
        controller.discontinuity()
        val first = controller.step(0, 500, 0, canTrim = true)
        assertNull(first.seekToMs)
        assertNull(first.errorMs)
        assertEquals(1.0, first.tempo)
    }

    @Test
    fun aStartLearnsApartFromASeek() {
        val controller = PartyPlayheadController()
        val seekLead = controller.seekLeadMs
        val aimed = controller.aim(10_000, PartyPlayheadController.Jump.START, nowMs = 0)
        assertEquals(10_000 + controller.startLeadMs, aimed)
        // The output took 90 ms to start: the start lead grows, the seek lead does not move.
        repeat(30) { controller.step(2_500L + it * TICK, 10_000L - 90 + it * TICK, 10_000L + it * TICK, canTrim = true) }
        assertTrue(controller.startLeadMs in 50..90, "start lead ${controller.startLeadMs}")
        assertEquals(seekLead, controller.seekLeadMs)
    }

    private companion object {
        const val TICK = 100L
    }
}
