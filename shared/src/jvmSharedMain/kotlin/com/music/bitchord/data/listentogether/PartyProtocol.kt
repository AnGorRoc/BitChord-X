package com.music.bitchord.data.listentogether

import java.util.UUID

/**
 * The decisions both party clients (Android's `ListenTogether`, the desktop's) make about what the
 * server tells them, kept in one place so the two cannot drift apart and so they can be tested
 * without a socket.
 */
object PartyProtocol {

    /**
     * The controls a client holds until the party applies them (see [PartyIntents]). A refusal of
     * anything else — a queue edit, a setting — says nothing about those.
     */
    val HELD_ACTIONS: Set<String> = setOf("play", "pause", "seek", "setTrack", "next", "previous")

    /**
     * Whether an `error` frame means the held playback controls are not going to happen.
     *
     * [refused] is what the server names as refused: a control's action or a frame type. A server
     * that predates the field sends nothing, and then there is no telling what was refused, so the
     * held controls are given up as they always were. Otherwise only a refusal of a held control
     * gives them up: a full queue refusing a `queueAdd` used to also cancel a pause the person had
     * just pressed, and the button snapped back.
     */
    fun refusalDropsHeld(refused: String?): Boolean = refused == null || refused in HELD_ACTIONS

    /** What a client does about a membership the server no longer honours. */
    enum class Ending {
        /** Keep going: nothing final was said. */
        NONE,

        /** The party is gone: leave it, and say so. */
        LEAVE,

        /**
         * The party is there but this device's seat is not: its grace ran out while it was away
         * (a long tunnel, a phone asleep). Joining again with the same device takes a seat back if
         * there is room, which is what the person expects, rather than dropping them out.
         */
        REJOIN,
    }

    /** The ending an `error` frame's code calls for. */
    fun endingForError(code: String?): Ending = when (code) {
        "no_such_party" -> Ending.LEAVE
        "bad_token" -> Ending.REJOIN
        else -> Ending.NONE
    }

    /**
     * The ending a membership check calls for: `GET /api/parties/{code}` with the token, made when
     * the socket keeps failing to open. A server that answers its handshake with a bare 404 or 401
     * (the original one, and this fork's before it learnt to explain itself) is indistinguishable
     * from a network failure at the socket, so the reconnect loop would otherwise dial a party that
     * no longer exists for as long as the app stays open.
     *
     * [code] is the `error` field of the answer's JSON body. A 404 only ends the party when it says
     * `no_such_party`: a bare 404 is a server without that route, and dropping a party over a
     * missing route would be far worse than reconnecting a while longer.
     */
    fun endingForCheck(status: Int, code: String?): Ending = when {
        status == 404 && code == "no_such_party" -> Ending.LEAVE
        status == 401 -> Ending.REJOIN
        else -> Ending.NONE
    }

    /** How many socket attempts in a row may fail before the membership is checked. */
    const val FAILED_CONNECTS_BEFORE_CHECK = 3

    /**
     * A fresh id for one control. The server treats a control repeated with the same id as the
     * repeat it is and does not apply it twice, so a control sent again keeps the id it was first
     * sent with. Ignored by servers that predate ids.
     */
    fun newRequestId(): String = UUID.randomUUID().toString().replace("-", "").take(16)

    /** The message for a party that ended under this device. */
    const val PARTY_ENDED = "This party has ended."
    const val SEAT_LOST = "You were away too long and lost your place in the party."
}
