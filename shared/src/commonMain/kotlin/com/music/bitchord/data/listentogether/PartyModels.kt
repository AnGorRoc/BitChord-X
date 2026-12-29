package com.music.bitchord.data.listentogether

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject

/**
 * The party server's wire format, one-for-one.
 *
 * The server speaks camelCase for exactly this reason — it has no other client
 * — so these carry no `@SerialName` and will not need any. If a field ever has
 * to be renamed on one side, rename it on both rather than papering over the
 * difference here; the protocol is documented in `backend/README.md` and that
 * document is the contract.
 */

/**
 * A song as the party knows it.
 *
 * Deliberately *not* [Song][com.music.bitchord.data.model.Song]. What a party
 * shares is which track is playing and where the playhead is; how each device
 * gets the audio — which source answered, at what quality, from the network or
 * from a download — stays that device's own business. Two people in a party can
 * be on entirely different sources and still be in the same place in the same
 * song, and keeping this type small is what guarantees that.
 */
@Serializable
data class PartyTrack(
    val videoId: String,
    val title: String = "",
    val artist: String = "",
    val thumbnailUrl: String? = null,
    val durationMs: Long? = null,
    /** Preserves the queue's shared manual/AutoPlay section boundary. */
    val fromAutoplay: Boolean = false,
    /**
     * Who queued it, stamped by the server (never by the sender). The person's id, name and picture
     * travel with the track so they are still there after that person leaves. Empty on a server that
     * predates it, and for AutoPlay's own suggestions.
     */
    val addedBy: String? = null,
    val addedByName: String? = null,
    val addedByAvatar: String? = null,
)

/** One signed-in device in the party, as every other device sees it. */
@Serializable
data class PartyMember(
    val memberId: String,
    val userId: String = "",
    val displayName: String = "",
    val avatarUrl: String? = null,
    val isHost: Boolean = false,
    /**
     * Who this device belongs to. Devices of one account share it, and the party counts and shows
     * people, not devices. Absent on a server that predates it, where each device is its own person
     * (the member id stands in for it, see [person]).
     */
    val personId: String? = null,
    /** What the person calls this device ("IOP"), shown under their name. */
    val deviceName: String = "",
    /** Whether they are currently holding a socket — not whether they are still in. */
    val connected: Boolean = false,
    /**
     * Whether sound comes out of this member's own device. False means they follow the party
     * (and can control it) while the music plays from somewhere else, such as the host's speakers.
     * Absent on a server that predates the setting, which means everybody plays aloud.
     */
    val playsAudio: Boolean = true,
    val joinedAtMs: Long = 0,
    val lastSeenMs: Long = 0,
) {
    /** The id to group devices by: the person's, or the device's own on an older server. */
    val person: String get() = personId?.takeIf { it.isNotBlank() } ?: memberId
}

/**
 * Where the party is, as of a server timestamp.
 *
 * [positionMs] is not a current position. It is the position at [anchorMs], and
 * it only becomes a current position once the reader adds the time since — see
 * [ListenTogether.partyPositionMs]. That indirection is the entire sync
 * mechanism: a frame delayed by 300 ms carries an anchor 300 ms older and still
 * lands this device in exactly the right place.
 */
@Serializable
data class PartyPlayback(
    /**
     * Bumped by the server on every change. A state whose [seq] is not greater
     * than the one already applied is dropped unread — which is what makes two
     * people hitting pause at the same moment settle rather than oscillate.
     */
    val seq: Long = 0,
    val track: PartyTrack? = null,
    /**
     * Bumped only when the queue's *contents* change, and deliberately the only
     * thing about the queue that rides along with the state.
     *
     * The queue itself travels as [PartyQueue], separately and rarely. This
     * frame is re-sent to every device every few seconds forever, and a queue
     * inside it would be large, near-constant, and paid for continuously on
     * somebody's mobile data. So all that arrives here is a number to compare
     * against the copy already held — see [ListenTogether] for the refetch.
     */
    val queueSeq: Long = 0,
    val queueLength: Int = 0,
    val queueIndex: Int = -1,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0,
    val anchorMs: Long = 0,
    /** The server's own reading of [positionMs] at the instant it sent the frame. */
    val effectivePositionMs: Long = 0,
    val updatedBy: String? = null,
    /** Member who selected this track; stable across pause, play, and seek controls. */
    val startedBy: String? = null,
    /** Snapshot of their name so attribution survives that member leaving. */
    val startedByName: String? = null,
    /** Party-wide setting so a connected listener can refill AutoPlay on host loss. */
    val autoplayEnabled: Boolean = false,
    val updatedAtMs: Long = 0,
)

/**
 * The party's running order, which travels on its own schedule.
 *
 * Sent whole when a device joins — there is no other way for it to learn the
 * list — and after that only when it actually changes. [seq] is how a device
 * knows its copy is stale: every state frame carries the server's current one,
 * so a missed update is noticed on the very next heartbeat rather than lived
 * with until somebody presses something.
 */
@Serializable
data class PartyQueue(
    val seq: Long = 0,
    val index: Int = -1,
    val items: List<PartyTrack> = emptyList(),
)

@Serializable
data class PartySnapshot(
    val code: String = "",
    val createdAtMs: Long = 0,
    val maxMembers: Int = 5,
    /**
     * Whether only the host may drive the music here.
     *
     * Defaulted false so a party on a server that predates the setting reads as
     * the shared free-for-all this feature shipped as, rather than as locked.
     */
    val hostOnlyControl: Boolean = false,
    val members: List<PartyMember> = emptyList(),
    val playback: PartyPlayback = PartyPlayback(),
    val queue: PartyQueue = PartyQueue(),
    val serverMs: Long = 0,
)

/**
 * Who is in a party, to somebody who has not joined it.
 *
 * Deliberately smaller than [PartySnapshot]: enough to show a face and a name
 * before committing a device slot, and nothing that would let the holder of a
 * code act on a party they are not in.
 */
@Serializable
data class PartyPreview(
    val code: String = "",
    val hostName: String = "",
    val memberCount: Int = 0,
    val maxMembers: Int = 5,
    val isFull: Boolean = false,
    val members: List<PartyPreviewMember> = emptyList(),
)

@Serializable
data class PartyPreviewMember(
    val displayName: String = "",
    val avatarUrl: String? = null,
    val isHost: Boolean = false,
)

/** The answer to a create or a join: the code, and this device's key to it. */
@Serializable
data class PartyMembership(
    val code: String,
    val token: String,
    val you: PartyMember,
    val party: PartySnapshot,
    val serverMs: Long = 0,
)

/** A compact local-only record of a live party action. */
@Serializable
data class PartyActivity(
    val action: String,
    val by: String,
    val atMs: Long,
    val detail: String = "",
)

@Serializable
data class JoinRequest(
    val userId: String,
    val deviceId: String,
    val displayName: String,
    val avatarUrl: String? = null,
    val maxMembers: Int? = null,
    val autoplayEnabled: Boolean? = null,
    /**
     * A hash only this person's own devices can make; devices sending the same one are the same
     * person in the party. Ignored by a server that predates it.
     */
    val accountProof: String? = null,
    val deviceName: String? = null,
)

@Serializable
data class ApiError(
    @SerialName("error") val code: String = "",
    val message: String = "",
)

/**
 * Decodes a [PartyMembership] response while preserving [requestedAutoplay] if the server
 * omitted `autoplayEnabled` from `party.playback` (e.g. a server predating the field).
 */
fun decodePartyMembershipPreservingAutoplay(
    json: Json,
    rawBody: String,
    requestedAutoplay: Boolean? = null,
): PartyMembership {
    val root = json.parseToJsonElement(rawBody).jsonObject
    val membership = json.decodeFromJsonElement(PartyMembership.serializer(), root)
    val hasAutoplay = root["party"]?.jsonObject?.get("playback")?.jsonObject?.containsKey("autoplayEnabled") == true
    return if (!hasAutoplay && requestedAutoplay != null) {
        membership.copy(
            party = membership.party.copy(
                playback = membership.party.playback.copy(autoplayEnabled = requestedAutoplay),
            ),
        )
    } else {
        membership
    }
}

/**
 * Decodes a [PartyPlayback] frame while preserving [fallbackAutoplay] if the server
 * omitted `autoplayEnabled` (e.g. a server predating the field).
 */
fun decodePartyPlaybackPreservingAutoplay(
    json: Json,
    element: JsonElement,
    fallbackAutoplay: Boolean,
): PartyPlayback? {
    val playback = runCatching { json.decodeFromJsonElement(PartyPlayback.serializer(), element) }.getOrNull()
        ?: return null
    val hasAutoplay = (element as? JsonObject)?.containsKey("autoplayEnabled") == true
    return if (hasAutoplay) playback else playback.copy(autoplayEnabled = fallbackAutoplay)
}

/**
 * Returns [snapshot.playback] with [fallbackAutoplay] preserved if [snapshotElement]
 * omitted `autoplayEnabled` from `playback`.
 */
fun partyPlaybackWithAutoplayFallback(
    snapshot: PartySnapshot,
    snapshotElement: JsonElement,
    fallbackAutoplay: Boolean,
): PartyPlayback {
    val hasAutoplay = (snapshotElement as? JsonObject)
        ?.get("playback")
        ?.let { it as? JsonObject }
        ?.containsKey("autoplayEnabled") == true
    return if (hasAutoplay) snapshot.playback else snapshot.playback.copy(autoplayEnabled = fallbackAutoplay)
}
