package com.music.bitchord.data.listentogether

import kotlin.math.abs
import kotlin.math.roundToLong

/**
 * Keeps one device's playhead on the party's timeline, closely enough that two of them in the same
 * room sound like one.
 *
 * The party gives every device the same target: where the song should be, right now, on the
 * server's clock translated into this device's (see [ServerClock]). Getting the *sound* onto that
 * target is this class, and it is a control problem with four parts:
 *
 *  - **What is heard, not what is decoded.** The reading fed in is the player's own position — on
 *    Android the audio timestamp of the frame at the speaker, on the desktop the frames the output
 *    has played — less [outputDelayMs], whatever this device's output adds after that (a Bluetooth
 *    speaker that reports no latency, a receiver). The caller subtracts it; this class only ever sees
 *    the heard position.
 *  - **Measured, then believed.** A player's position is not read off the speaker; it is
 *    extrapolated between the timestamps the output hands back, and on an output with a coarse
 *    playback head it runs as a sawtooth — on the Android emulator, 200 ms deep and 1.25 s long,
 *    at a steady 1x. A mean over a window that is not a whole number of those cycles is biased by
 *    wherever it starts in one — tens of milliseconds, which is the whole margin. The midpoint of
 *    the lowest and highest reading is not: read densely over more than a cycle it is the middle of
 *    the sawtooth whatever its phase, and on an output with real timestamps, where the readings are
 *    flat, it is simply the reading. The few most extreme readings at each end are dropped first, so
 *    one hiccup cannot drag it. Nothing is decided until a full window has been taken since the last
 *    discontinuity — a seek, a start, a new track.
 *  - **Small errors are closed by tempo, not by seeking.** A seek is a dropout and a restart, heard
 *    by everyone in the room. A tempo a few percent off, time-stretched so the pitch stays put, is
 *    not heard at all, and it closes tens of milliseconds in a second or two. So anything under
 *    [Tuning.seekAboveMs] is trimmed away.
 *  - **Trimmed in measured pulses, never continuously.** A player's reported position is not to be
 *    trusted while its tempo is changing: ExoPlayer's jumps by a couple of hundred milliseconds
 *    around every change, as the audio already queued plays out at the old rate. A controller that
 *    reads it every tick and moves the tempo every tick chases those jumps — measured on two
 *    emulators, it swung between 0.965x and 1.035x every two seconds and never settled. So the
 *    error is read only at 1x, once the player has been back at 1x for [Tuning.settleMs]; then a
 *    tempo is held for exactly as long as it takes to close that error, and the next reading says
 *    what is left.
 *  - **A seek lands where the party will be when it is heard.** Seeking costs time — a rebuffer
 *    while playing, an output starting up from paused — during which the party moves on. Each jump
 *    therefore aims ahead by a lead, and the error measured once it has settled says how far off that
 *    lead was; it is corrected from there. Starts and seeks cost different amounts and learn apart.
 *
 * An engine that cannot change tempo (a bit-perfect output that takes the stream untouched) says so
 * with `canTrim = false`, and is then corrected by seeking alone, at a much tighter threshold than a
 * tempo-capable one would ever need.
 *
 * Pure and single-threaded: the caller owns the clock and the player.
 */
class PartyPlayheadController(private val tuning: Tuning = Tuning()) {

    data class Tuning(
        /** Errors past this are closed by seeking: trimming them would take longer than is pleasant. */
        val seekAboveMs: Long = 300,
        /** Without tempo control, the error worth a seek. */
        val seekOnlyAboveMs: Long = 40,
        /**
         * Errors inside this are left alone. Two sources this close fuse into one for a listener,
         * and it sits above what a coarse output's readings can resolve — set lower, a device on one
         * pulses back and forth around zero at its own measuring noise.
         */
        val engageMs: Double = 15.0,
        /** A pulse aims to take about this long, within the tempo limits below. */
        val pulseMs: Double = 2_500.0,
        /** The gentlest tempo a pulse uses, so a small error is not stretched out over ages. */
        val minTrim: Double = 0.008,
        /** The furthest the tempo moves from 1x. Time-stretched, 4% is not something a listener hears. */
        val maxTrim: Double = 0.04,
        /** After a pulse, how long the player runs at 1x before it is read again. */
        val settleMs: Long = 1_500,
        /** Readings the error is taken over: three seconds at the callers' tenth-of-a-second tick. */
        val window: Int = 30,
        /** Readings needed after a discontinuity before anything is decided. */
        val settleReadings: Int = 30,
        /** Readings dropped from each end of the window before its midpoint is taken. */
        val dropExtremes: Int = 2,
        /** After a seek, how long before another may be made, whatever the readings say. */
        val seekCooldownMs: Long = 2_000,
        /** A reading this far out is a jump of the party's own (somebody seeked), acted on at once. */
        val jumpMs: Long = 2_000,
        val maxLeadMs: Long = 2_000,
        /** How much of a measured lead error is taken on each time. */
        val leadGain: Double = 0.7,
        val initialSeekLeadMs: Long = 80,
        val initialStartLeadMs: Long = 0,
    )

    /** What to do to the player now. [seekToMs] null means stay; [tempo] is always the rate to run at. */
    data class Step(val seekToMs: Long?, val tempo: Double, val errorMs: Double?)

    enum class Jump { SEEK, START }

    private enum class Phase { MEASURE, PULSE, SETTLE }

    private val readings = ArrayDeque<Double>()
    private var phase = Phase.MEASURE
    private var phaseUntilMs = 0L
    private var tempo = 1.0
    private var cooldownUntilMs = Long.MIN_VALUE

    /** The jump whose result is still to be measured, and the lead it was made with. */
    private var pendingJump: Jump? = null

    var seekLeadMs: Long = tuning.initialSeekLeadMs
        private set
    var startLeadMs: Long = tuning.initialStartLeadMs
        private set

    /** The filtered error of the last decision, for showing; null while settling. */
    var errorMs: Double? = null
        private set

    /**
     * What earlier sessions learned jumps cost on this device, so the first seek of this one lands
     * where the tenth would. Both are re-learned from here as usual.
     */
    fun restoreLeads(seekLeadMs: Long, startLeadMs: Long) {
        this.seekLeadMs = seekLeadMs.coerceIn(0, tuning.maxLeadMs)
        this.startLeadMs = startLeadMs.coerceIn(0, tuning.maxLeadMs)
    }

    /**
     * Something moved the playhead that this class did not ask for — a new track, a pause, the user
     * seeking. What was measured before it no longer describes anything.
     */
    fun discontinuity() {
        readings.clear()
        pendingJump = null
        errorMs = null
        phase = Phase.MEASURE
        tempo = 1.0
    }

    /**
     * The player stopped producing readings worth having for a moment — it is buffering — and what
     * was read before describes the time before the stall. A jump still waiting to be measured stays
     * armed: buffering is usually the jump itself.
     */
    fun interrupted() {
        readings.clear()
        errorMs = null
    }

    /**
     * Where to put the player to be at [targetMs] once a jump of [kind] has taken effect. Arms the
     * measurement of how well that landed; the caller performs the jump.
     */
    fun aim(targetMs: Long, kind: Jump, nowMs: Long): Long {
        readings.clear()
        errorMs = null
        pendingJump = kind
        cooldownUntilMs = nowMs + tuning.seekCooldownMs
        phase = Phase.MEASURE
        tempo = 1.0
        return targetMs + leadFor(kind)
    }

    /**
     * One reading of a playing, settled player: [heardMs] where it is (output delay already taken
     * off), [targetMs] where the party is at the same instant.
     */
    fun step(nowMs: Long, heardMs: Long, targetMs: Long, canTrim: Boolean): Step {
        val raw = (heardMs - targetMs).toDouble()

        // The party itself jumped — a seek by somebody — or this device is wildly elsewhere. Waiting
        // for the filter would only leave it playing the wrong part of the song for longer.
        if (abs(raw) >= tuning.jumpMs && nowMs >= cooldownUntilMs) {
            return Step(aim(targetMs, Jump.SEEK, nowMs), 1.0, raw)
        }

        // Mid-pulse the readings are not worth taking; the pulse was sized from the last good one.
        if (phase == Phase.PULSE) {
            if (nowMs < phaseUntilMs) return Step(null, tempo, errorMs)
            phase = Phase.SETTLE
            phaseUntilMs = nowMs + tuning.settleMs
            tempo = 1.0
            readings.clear()
            return Step(null, tempo, errorMs)
        }
        if (phase == Phase.SETTLE) {
            if (nowMs < phaseUntilMs) return Step(null, tempo, errorMs)
            phase = Phase.MEASURE
        }


        readings.addLast(raw)
        while (readings.size > maxOf(tuning.window, tuning.settleReadings)) readings.removeFirst()
        if (readings.size < tuning.settleReadings) return Step(null, tempo, null)

        val error = midpoint(readings.toList().takeLast(tuning.window))
        errorMs = error

        // The first settled reading after a jump is the verdict on its lead.
        pendingJump?.let { kind ->
            pendingJump = null
            learn(kind, error)
        }

        val seekPast = if (canTrim) tuning.seekAboveMs else tuning.seekOnlyAboveMs
        if (abs(error) > seekPast) {
            // Too far for a pulse. Straight after a seek, that is a seek still landing — or one whose
            // lead was wrong, which the next will correct — so it waits rather than trims for ages.
            if (nowMs < cooldownUntilMs) {
                tempo = 1.0
                return Step(null, tempo, error)
            }
            return Step(aim(targetMs, Jump.SEEK, nowMs), 1.0, error)
        }
        if (!canTrim || abs(error) <= tuning.engageMs) {
            tempo = 1.0
            return Step(null, tempo, error)
        }

        // A pulse: ahead (positive) runs slow, behind runs fast, for exactly as long as closes it.
        val trim = (abs(error) / tuning.pulseMs).coerceIn(tuning.minTrim, tuning.maxTrim)
        tempo = if (error > 0) 1.0 - trim else 1.0 + trim
        phase = Phase.PULSE
        phaseUntilMs = nowMs + (abs(error) / trim).roundToLong()
        return Step(null, tempo, error)
    }

    /** Back to the start: no party, or a different one. Leads are kept — they describe this device. */
    fun reset() {
        discontinuity()
        cooldownUntilMs = Long.MIN_VALUE
    }

    private fun midpoint(values: List<Double>): Double {
        val sorted = values.sorted()
        val drop = tuning.dropExtremes.coerceAtMost((sorted.size - 1) / 2)
        return (sorted[drop] + sorted[sorted.size - 1 - drop]) / 2
    }

    private fun leadFor(kind: Jump): Long = when (kind) {
        Jump.SEEK -> seekLeadMs
        Jump.START -> startLeadMs
    }

    private fun learn(kind: Jump, error: Double) {
        // Landed behind (negative): the jump took longer than the lead allowed for, so aim further.
        val corrected = (leadFor(kind) - error * tuning.leadGain).roundToLong().coerceIn(0, tuning.maxLeadMs)
        when (kind) {
            Jump.SEEK -> seekLeadMs = corrected
            Jump.START -> startLeadMs = corrected
        }
    }
}
