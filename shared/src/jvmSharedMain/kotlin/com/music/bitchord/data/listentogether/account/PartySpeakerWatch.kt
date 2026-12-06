package com.music.bitchord.data.listentogether.account

/**
 * Tells a device that follows its party in silence when the device sounding for it has gone.
 *
 * A device in a party can leave the sound to somewhere else in two ways. The person can hand it to
 * another of their own devices, which joins the same party and plays while this one controls it;
 * or a guest can join to hear the host's speakers, "Play on the host's device". Only the first has
 * a speaker on the person's account to lose. Taking "no device of mine in the party" for "my
 * speaker left" made every guest listening through the host lose that choice fifteen seconds in,
 * with a notice that a device had disconnected when none had.
 *
 * So the watch only starts once one of the person's own devices has been seen in the party while
 * this one was silent, and a return to sound here, or leaving the party, forgets it.
 */
class PartySpeakerWatch {

    enum class Verdict {
        /** This device sounds itself, is in no party, or follows the host rather than a device of its own. */
        NOT_WATCHING,

        /** Another of the person's devices is in the party and sounding for this one. */
        SPEAKER_HERE,

        /** The person's device that was sounding for this one is no longer in the party. */
        SPEAKER_GONE,
    }

    private var speakerSeenIn: String? = null

    /**
     * Reads one moment: the party this device is in ([partyCode], null when none), whether the sound
     * comes out of this device, and whether one of the person's other devices is in that party now.
     */
    fun observe(partyCode: String?, listenHere: Boolean, speakerPresent: Boolean): Verdict {
        if (partyCode == null || listenHere) {
            speakerSeenIn = null
            return Verdict.NOT_WATCHING
        }
        if (speakerPresent) {
            speakerSeenIn = partyCode
            return Verdict.SPEAKER_HERE
        }
        return if (speakerSeenIn.equals(partyCode, ignoreCase = true)) Verdict.SPEAKER_GONE else Verdict.NOT_WATCHING
    }

    companion object {
        /** Whether one of [others], the person's other devices, is connected and in the party [code]. */
        fun speakerIn(code: String, others: List<AccountDevice>): Boolean =
            others.any { it.connected && it.partyCode.equals(code, ignoreCase = true) }
    }
}
