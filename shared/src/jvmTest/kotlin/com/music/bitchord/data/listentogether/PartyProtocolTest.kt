package com.music.bitchord.data.listentogether

import com.music.bitchord.data.listentogether.PartyProtocol.Ending
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class PartyProtocolTest {

    @Test
    fun `a refusal from an old server, naming nothing, gives up the held controls`() {
        assertTrue(PartyProtocol.refusalDropsHeld(null))
    }

    @Test
    fun `refusing a held control gives them up`() {
        for (action in listOf("play", "pause", "seek", "setTrack", "next", "previous")) {
            assertTrue(PartyProtocol.refusalDropsHeld(action), action)
        }
    }

    @Test
    fun `refusing a queue edit or a setting leaves a pending pause alone`() {
        for (refused in listOf("queueAdd", "queueRemove", "queueMove", "setQueue", "setAutoplay", "kick", "ping", "sync")) {
            assertFalse(PartyProtocol.refusalDropsHeld(refused), refused)
        }
    }

    @Test
    fun `error codes map to endings`() {
        assertEquals(Ending.LEAVE, PartyProtocol.endingForError("no_such_party"))
        assertEquals(Ending.REJOIN, PartyProtocol.endingForError("bad_token"))
        assertEquals(Ending.NONE, PartyProtocol.endingForError("rate_limited"))
        assertEquals(Ending.NONE, PartyProtocol.endingForError(null))
    }

    @Test
    fun `membership check statuses map to endings`() {
        assertEquals(Ending.LEAVE, PartyProtocol.endingForCheck(404, "no_such_party"))
        assertEquals(Ending.REJOIN, PartyProtocol.endingForCheck(401, "bad_token"))
        assertEquals(Ending.NONE, PartyProtocol.endingForCheck(200, null))
        assertEquals(Ending.NONE, PartyProtocol.endingForCheck(503, null))
        assertEquals(Ending.NONE, PartyProtocol.endingForCheck(429, "join_rate_limited"))
    }

    @Test
    fun `a bare 404, a server without the route, never ends a party`() {
        assertEquals(Ending.NONE, PartyProtocol.endingForCheck(404, null))
        assertEquals(Ending.NONE, PartyProtocol.endingForCheck(404, ""))
    }

    @Test
    fun `request ids are short and distinct`() {
        val a = PartyProtocol.newRequestId()
        val b = PartyProtocol.newRequestId()
        assertEquals(16, a.length)
        assertNotEquals(a, b)
    }
}
