package com.music.bitchord.data.listentogether

import com.music.bitchord.data.listentogether.PartyProtocol.Ending
import kotlinx.serialization.json.Json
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

    @Test
    fun `omitted autoplayEnabled preserves requested or existing value`() {
        val json = Json { ignoreUnknownKeys = true }
        val rawCreateWithoutField = """
            {
              "code": "ABC123",
              "token": "tok",
              "you": { "memberId": "m1", "displayName": "Host", "isHost": true },
              "party": {
                "code": "ABC123",
                "playback": { "seq": 1 }
              }
            }
        """.trimIndent()
        val preserved = decodePartyMembershipPreservingAutoplay(json, rawCreateWithoutField, requestedAutoplay = true)
        assertTrue(preserved.party.playback.autoplayEnabled)

        val rawCreateExplicitFalse = """
            {
              "code": "ABC123",
              "token": "tok",
              "you": { "memberId": "m1", "displayName": "Host", "isHost": true },
              "party": {
                "code": "ABC123",
                "playback": { "seq": 1, "autoplayEnabled": false }
              }
            }
        """.trimIndent()
        val explicitFalse = decodePartyMembershipPreservingAutoplay(json, rawCreateExplicitFalse, requestedAutoplay = true)
        assertFalse(explicitFalse.party.playback.autoplayEnabled)

        val stateWithoutField = json.parseToJsonElement("""{ "seq": 2 }""")
        val preservedState = decodePartyPlaybackPreservingAutoplay(json, stateWithoutField, fallbackAutoplay = true)
        assertEquals(true, preservedState?.autoplayEnabled)

        val stateExplicitFalse = json.parseToJsonElement("""{ "seq": 2, "autoplayEnabled": false }""")
        val explicitState = decodePartyPlaybackPreservingAutoplay(json, stateExplicitFalse, fallbackAutoplay = true)
        assertEquals(false, explicitState?.autoplayEnabled)
    }
}
