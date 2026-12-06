package com.music.bitchord.data.listentogether.account

import com.music.bitchord.data.listentogether.account.PartySpeakerWatch.Verdict
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PartySpeakerWatchTest {

    @Test
    fun `a guest listening through the host is never told its speaker left`() {
        val watch = PartySpeakerWatch()
        repeat(5) { assertEquals(Verdict.NOT_WATCHING, watch.observe("AB12CD", listenHere = false, speakerPresent = false)) }
    }

    @Test
    fun `a speaker of the person's own that leaves the party is noticed`() {
        val watch = PartySpeakerWatch()
        assertEquals(Verdict.SPEAKER_HERE, watch.observe("AB12CD", listenHere = false, speakerPresent = true))
        assertEquals(Verdict.SPEAKER_GONE, watch.observe("AB12CD", listenHere = false, speakerPresent = false))
        assertEquals(Verdict.SPEAKER_HERE, watch.observe("ab12cd", listenHere = false, speakerPresent = true))
    }

    @Test
    fun `sound back here or another party forgets the speaker`() {
        val watch = PartySpeakerWatch()
        watch.observe("AB12CD", listenHere = false, speakerPresent = true)
        assertEquals(Verdict.NOT_WATCHING, watch.observe("AB12CD", listenHere = true, speakerPresent = true))
        assertEquals(Verdict.NOT_WATCHING, watch.observe("AB12CD", listenHere = false, speakerPresent = false))

        watch.observe("AB12CD", listenHere = false, speakerPresent = true)
        assertEquals(Verdict.NOT_WATCHING, watch.observe("ZZ99ZZ", listenHere = false, speakerPresent = false))

        watch.observe("AB12CD", listenHere = false, speakerPresent = true)
        assertEquals(Verdict.NOT_WATCHING, watch.observe(null, listenHere = false, speakerPresent = false))
        assertEquals(Verdict.NOT_WATCHING, watch.observe("AB12CD", listenHere = false, speakerPresent = false))
    }

    @Test
    fun `only a connected device in the same party counts as the speaker`() {
        val inParty = AccountDevice(deviceId = "pc", name = "PC", connected = true, partyCode = "AB12CD")
        assertTrue(PartySpeakerWatch.speakerIn("ab12cd", listOf(inParty)))
        assertFalse(PartySpeakerWatch.speakerIn("AB12CD", listOf(inParty.copy(connected = false))))
        assertFalse(PartySpeakerWatch.speakerIn("AB12CD", listOf(inParty.copy(partyCode = "ZZ99ZZ"))))
        assertFalse(PartySpeakerWatch.speakerIn("AB12CD", emptyList()))
    }
}
