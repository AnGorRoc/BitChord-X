package com.music.bitchord.desktop

import com.music.bitchord.data.listentogether.ApiError
import com.music.bitchord.data.listentogether.DeviceGroup
import com.music.bitchord.data.listentogether.account.AccountDevice
import com.music.bitchord.data.listentogether.account.AccountDevices
import com.music.bitchord.data.listentogether.account.DeviceSelf
import com.music.bitchord.data.listentogether.JoinRequest
import com.music.bitchord.data.listentogether.PartyActivity
import com.music.bitchord.data.listentogether.PartyIntents
import com.music.bitchord.data.listentogether.account.SeekIntent
import com.music.bitchord.data.listentogether.partyStepTarget
import com.music.bitchord.data.listentogether.PartyMember
import com.music.bitchord.data.listentogether.PartyInvites
import com.music.bitchord.data.listentogether.PartyMembership
import com.music.bitchord.data.listentogether.PartyPlayback
import com.music.bitchord.data.listentogether.PartyPreview
import com.music.bitchord.data.listentogether.PartyProtocol
import com.music.bitchord.data.listentogether.PartyPseudonyms
import com.music.bitchord.data.listentogether.PartyQueue
import com.music.bitchord.data.listentogether.PartyServers
import com.music.bitchord.data.listentogether.PartySnapshot
import com.music.bitchord.data.listentogether.PartyTrack
import com.music.bitchord.data.listentogether.ServerClock
import com.music.bitchord.data.listentogether.decodePartyMembershipPreservingAutoplay
import com.music.bitchord.data.listentogether.decodePartyPlaybackPreservingAutoplay
import com.music.bitchord.data.listentogether.partyPlaybackWithAutoplayFallback
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.timeout
import io.ktor.client.plugins.websocket.DefaultClientWebSocketSession
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.plugins.websocket.webSocket
import io.ktor.client.request.header
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import io.ktor.websocket.Frame
import io.ktor.websocket.readText
import kotlin.random.Random
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.security.MessageDigest
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.PortUnreachableException
import java.net.SocketTimeoutException
import java.net.URI
import java.net.UnknownHostException
import java.util.UUID

/**
 * Listening together: this device's half of a party, ported from Android's `ListenTogether`.
 *
 * The protocol is the server's, documented in `backend/README.md`, and the wire types are the same
 * ones Android uses — both compile `:shared`'s `PartyModels`. What differs here is only the
 * plumbing: CIO rather than OkHttp, [DesktopPersistence] rather than `SharedPreferences`, and a
 * monotonic clock from `System.nanoTime`.
 */
internal object DesktopListenTogether {

    enum class Connection { OFFLINE, CONNECTING, LIVE }
    enum class Health { CHECKING, ONLINE, OFFLINE }

    data class ServerStatus(
        val health: Health = Health.CHECKING,
        val latencyMs: Long = 0,
        val isFallback: Boolean = false,
    )

    data class State(
        val code: String? = null,
        val you: PartyMember? = null,
        val members: List<PartyMember> = emptyList(),
        val maxMembers: Int = 5,
        val hostOnlyControl: Boolean = false,
        val playback: PartyPlayback = PartyPlayback(),
        /** Held apart from [playback]: the state frame carries only a sequence number for it. */
        val queue: PartyQueue = PartyQueue(),
        val connection: Connection = Connection.OFFLINE,
        /** False until the first round trip; the playhead is a guess until then. */
        val clockSynced: Boolean = false,
        val roundTripMs: Long = 0,
        val error: String? = null,
    ) {
        val inParty: Boolean get() = code != null
        /** People, not devices, as the server counts them: one person's two devices are one seat. */
        val isFull: Boolean get() = members.distinctBy { it.person }.size >= maxMembers
        val controlsLocked: Boolean get() = inParty && hostOnlyControl && you?.isHost != true
    }

    /** A refusal from the server, carrying the machine-readable half. */
    open class PartyException(
        val code: String,
        message: String,
        val statusCode: Int? = null,
    ) : Exception(message)

    /** Raised when attempting to join a party that is already running on one of the person's own devices. */
    class AlreadyOnOwnDeviceException(
        val device: AccountDevice,
    ) : PartyException(
        "already_on_your_device",
        "You're already in this party on “${device.name}”, one of your own devices.",
    )

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        isLenient = true
    }

    /** Where the party server lives, injected at build time like the other endpoints. */
    private val DEFAULT_SERVER: String by lazy {
        normalizeServerUrl(System.getProperty("bitchord.listentogether.server").orEmpty())
            .getOrNull()
            .orEmpty()
    }

    /**
     * Where idle operations go when [DEFAULT_SERVER] is down: the original BitChord's official
     * server, which every build can reach. Blank when it already is the default.
     */
    private val FALLBACK_SERVER: String by lazy {
        PartyServers.ORIGINAL_OFFICIAL.takeUnless { it.equals(DEFAULT_SERVER, ignoreCase = true) }.orEmpty()
    }

    private val http = HttpClient(CIO) {
        install(ContentNegotiation) { json(json) }
        install(WebSockets)
        install(HttpTimeout) {
            requestTimeoutMillis = 20_000
            connectTimeoutMillis = 15_000
        }
    }

    private val exceptionHandler = CoroutineExceptionHandler { _, throwable ->
        if (throwable !is CancellationException) {
            DesktopTrackLog.log("desktop party scope uncaught error: ${redact(throwable.message)}")
        }
    }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO + exceptionHandler)
    private val clock = ServerClock()
    private val persistence by lazy { DesktopPersistence() }

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

    /** What this computer asked of the party and has not seen it do. @see playbackControl */
    private val intents = PartyIntents<JsonObject> { System.nanoTime() / 1_000_000L }

    private val _activity = MutableStateFlow<List<PartyActivity>>(emptyList())
    val activity: StateFlow<List<PartyActivity>> = _activity.asStateFlow()

    private val _customServer = MutableStateFlow(DesktopPersistence().string(KEY_SERVER))
    val customServerUrl: StateFlow<String> = _customServer.asStateFlow()

    private val _serverStatus = MutableStateFlow(ServerStatus())
    val serverStatus: StateFlow<ServerStatus> = _serverStatus.asStateFlow()

    /** Whether there is an address to talk to at all. */
    val hasServer: Boolean get() = DEFAULT_SERVER.isNotBlank() || _customServer.value.isNotBlank()

    private var socketJob: Job? = null
    private var healthJob: Job? = null
    private var session: DefaultClientWebSocketSession? = null
    private var token: String? = null

    /**
     * The seat an earlier run left behind, kept in memory until it is released. If handing it
     * back fails, the server still holds that membership for its grace period, and joining the
     * same party again is a rejoin that has to present this token.
     */
    @Volatile private var staleSeat: Pair<String, String>? = null
    @Volatile private var effectiveIdleServerBase: String = DEFAULT_SERVER
    @Volatile private var activePartyServerBase: String? = null

    init {
        // A process cannot resume the old socket safely, and leaving its token around occupies a
        // party slot until the server's grace period expires. Android hands that stale slot back
        // during init; desktop does the same before offering a new room.
        val staleCode = persistence.string(KEY_CODE)
        val staleToken = persistence.string(KEY_TOKEN)
        val staleServer = persistence.string(KEY_ACTIVE_SERVER).ifBlank { defaultHttpBase() }
        persistence.saveString(KEY_CODE, "")
        persistence.saveString(KEY_TOKEN, "")
        persistence.saveString(KEY_ACTIVE_SERVER, "")
        if (staleCode.isNotBlank() && staleToken.isNotBlank()) {
            staleSeat = staleCode to staleToken
            scope.launch {
                runCatching {
                    http.post("$staleServer/api/parties/$staleCode/leave") {
                        header("Authorization", "Bearer $staleToken")
                    }
                }.onSuccess { response ->
                    if (response.status.isSuccess() && staleSeat == (staleCode to staleToken)) staleSeat = null
                }
            }
        }
        refreshServerHealth()
    }

    fun setCustomServerUrl(value: String): Result<Unit> = runCatching {
        check(!_state.value.inParty) { "Leave the current party before changing servers." }
        val normalized = normalizeServerUrl(value).getOrThrow()
        persistence.saveString(KEY_SERVER, normalized)
        _customServer.value = normalized
        refreshServerHealth()
    }

    /** Canonicalises a user-entered server without ever exposing the build's default address. */
    fun normalizeServerUrl(value: String): Result<String> = runCatching {
        val trimmed = value.trim()
        if (trimmed.isEmpty()) return@runCatching ""
        if (trimmed.any(Char::isWhitespace)) throw PartyException("bad_server", "Remove spaces from the server address.")
        val candidate = if ("://" in trimmed) trimmed else "https://$trimmed"
        val uri = runCatching { URI(candidate) }.getOrElse {
            throw PartyException("bad_server", "Enter a valid party server address.")
        }
        val rawHost = uri.host
        if (uri.scheme?.lowercase() !in setOf("http", "https") || rawHost.isNullOrBlank()) {
            throw PartyException("bad_server", "Use an http or https party server address.")
        }
        if (candidate.contains('?') || candidate.contains('#') || uri.userInfo != null) {
            throw PartyException("bad_server", "The server address can't include credentials, a query, or a fragment.")
        }
        if (uri.port != -1 && uri.port !in 1..65535) {
            throw PartyException("bad_server", "The server address has an invalid port.")
        }
        val path = uri.rawPath.orEmpty().trimEnd('/')
        if (path.split('/').any { it == "." || it == ".." }) {
            throw PartyException("bad_server", "The server address has an invalid path.")
        }
        val host = rawHost.lowercase()
        if (host != "localhost" && ':' !in host && '.' !in host) {
            throw PartyException("bad_server", "Enter a complete party server hostname.")
        }
        if (':' !in host && host != "localhost") {
            val validLabel = Regex("^[a-z0-9]([a-z0-9-]*[a-z0-9])?$")
            if (host.split('.').any { it.isEmpty() || it.length > 63 || !validLabel.matches(it) }) {
                throw PartyException("bad_server", "Enter a valid party server hostname.")
            }
        }
        URI(uri.scheme.lowercase(), null, host, uri.port, path.ifBlank { null }, null, null)
            .toASCIIString()
            .trimEnd('/')
    }

    fun refreshServerHealth() {
        healthJob?.cancel()
        _serverStatus.value = ServerStatus(Health.CHECKING)
        healthJob = scope.launch { resolveIdleServer(forceProbe = true) }
    }

    fun nickname(): String = persistence.string(KEY_NICKNAME)

    fun setNickname(value: String) = persistence.saveString(KEY_NICKNAME, value.trim().take(80))

    fun myAvatarUrl(): String? = identity()?.avatar

    /**
     * Public invite for the server that actually owns the current membership. It always names that
     * server, so whoever opens it (a phone, a PC, or the original BitChord) lands on the same
     * party. See [PartyInvites.url].
     */
    fun inviteUrl(code: String): String =
        PartyInvites.url(code, activePartyServerBase ?: effectiveIdleServerBase)

    /**
     * Whether [server] is one this build already talks to on its own: its default, the original
     * official server, or the one the listener set. Anything else came from a link, and the
     * listener should see where it points before joining.
     */
    fun isKnownServer(server: String?): Boolean {
        val normalized = server?.let(PartyServers::normalize).orEmpty()
        if (normalized.isBlank()) return true
        return normalized.equals(DEFAULT_SERVER, ignoreCase = true) ||
            PartyServers.isOriginalOfficial(normalized) ||
            normalized.equals(_customServer.value, ignoreCase = true) ||
            normalized.equals(effectiveIdleServerBase, ignoreCase = true)
    }

    /** The host of a server address, for showing where a link points. */
    fun serverHost(server: String): String = runCatching { URI(server).host }.getOrNull() ?: server

    /** Whether this device can join at all — a party is joined as an account, not anonymously. */
    fun canJoin(): Boolean = identity() != null

    suspend fun createParty(
        nickname: String = nickname(),
        maxMembers: Int = 5,
        autoplayEnabled: Boolean = false,
    ): Result<String> {
        _listenHere.value = true
        return enter(nickname) { who, server ->
            post(
                "$server/api/parties",
                JoinRequest(
                    who.on(server).userId,
                    who.on(server).deviceId,
                    who.name,
                    who.avatar,
                    maxMembers.coerceIn(2, 10),
                    autoplayEnabled,
                ),
            )
        }
    }

    /**
     * Joins [code]. A [server] named by an invite is used as it is: the party lives there and
     * nowhere else, so there is no fallback to try. Without one, the usual idle server is.
     */
    suspend fun joinParty(
        code: String,
        nickname: String = nickname(),
        server: String? = null,
        /** The party was handed over by another of the person's devices, which is the one way in that the same-account refusal does not apply to. */
        fromOwnDevice: Boolean = false,
    ): Result<String> {
        val trimmed = cleanCode(code)
        if (trimmed.length != CODE_LENGTH) {
            return Result.failure(PartyException("bad_code", "A party code is six letters or digits."))
        }
        val target = server?.let(PartyServers::normalize)?.ifBlank { null }
        return runCatching {
            refuseIfRecentlyKicked(trimmed)
            if (!fromOwnDevice) refuseIfOnMyOtherDevice(trimmed)
        }.fold(
            onSuccess = {
                enter(nickname, target) { who, server ->
                    post(
                        "$server/api/parties/$trimmed/join",
                        JoinRequest(who.on(server).userId, who.on(server).deviceId, who.name, who.avatar),
                        heldTokenFor(trimmed),
                    )
                }
            },
            onFailure = { Result.failure(it) },
        )
    }

    private suspend fun enter(
        nickname: String,
        explicitServer: String? = null,
        request: suspend (Identity, String) -> PartyMembership,
    ): Result<String> = withContext(Dispatchers.IO) {
        val who = identity(nickname)
            ?: return@withContext Result.failure(
                PartyException("not_signed_in", "Sign in to listen together."),
            )
        if (!hasServer) {
            return@withContext Result.failure(
                PartyException("no_server", "Set the party server address first."),
            )
        }
        // An invite's server is the only place its party exists. Otherwise try the idle server,
        // then the built-in ones in order, but only past a failure that says the server itself is
        // unreachable: a refusal (full, kicked, no such party) is an answer, not an outage.
        val candidates = if (explicitServer != null) {
            listOf(explicitServer)
        } else {
            listOf(resolveIdleServer(), DEFAULT_SERVER, FALLBACK_SERVER).filter(String::isNotBlank).distinct()
        }
        var usedServer = candidates.firstOrNull().orEmpty()
        var attempt: Result<PartyMembership> = Result.failure(PartyException("no_server", UNREACHABLE))
        for ((index, candidate) in candidates.withIndex()) {
            usedServer = candidate
            attempt = runCatching { request(who, candidate) }
            if (attempt.isSuccess) {
                if (index > 0 && explicitServer == null) {
                    effectiveIdleServerBase = candidate
                    _serverStatus.value = ServerStatus(Health.ONLINE, isFallback = true)
                }
                break
            }
            if (attempt.exceptionOrNull()?.let(::isEligibleForFallback) != true) break
        }

        attempt.onSuccess { membership ->
            activePartyServerBase = usedServer
            token = membership.token
            persistence.saveString(KEY_CODE, membership.code)
            persistence.saveString(KEY_TOKEN, membership.token)
            persistence.saveString(KEY_ACTIVE_SERVER, activePartyServerBase.orEmpty())
            clock.reset()
            _state.value = State(
                code = membership.code,
                you = membership.you,
                members = membership.party.members,
                maxMembers = membership.party.maxMembers,
                hostOnlyControl = membership.party.hostOnlyControl,
                playback = membership.party.playback,
                queue = membership.party.queue,
                connection = Connection.CONNECTING,
            )
            connect()
        }.onFailure { failure ->
            DesktopTrackLog.log("listen together: could not enter a party: ${redact(failure.message)}")
            _state.update { it.copy(error = failure.displayMessage()) }
        }.map { it.code }
    }

    /**
     * Leaves the party. [reason], when given, stays on the screen afterwards: a party that ended
     * under this device, or a seat it could not get back, should not just vanish without a word.
     */
    suspend fun leaveParty(reason: String? = null) = withContext(Dispatchers.IO) {
        val code = _state.value.code
        val held = token
        val server = activePartyServerBase ?: effectiveIdleServerBase
        socketJob?.cancel()
        socketJob = null
        session = null
        clock.reset()
        token = null
        activePartyServerBase = null
        _listenHere.value = true
        persistence.saveString(KEY_CODE, "")
        persistence.saveString(KEY_TOKEN, "")
        persistence.saveString(KEY_ACTIVE_SERVER, "")
        _activity.value = emptyList()
        _state.value = State(error = reason)
        synchronized(intents) { intents.clear() }
        if (code != null && held != null && server.isNotBlank()) {
            runCatching {
                http.post("$server/api/parties/$code/leave") {
                    header("Authorization", "Bearer $held")
                }
            }
        }
        Unit
    }

    fun play(positionMs: Long? = null) {
        if (_state.value.controlsLocked) return
        synchronized(intents) { intents.expectPress(true) }
        playbackControl(controlFrame("play") { positionMs?.let { put("positionMs", it) } })
    }

    fun pause(positionMs: Long? = null) {
        if (_state.value.controlsLocked) return
        synchronized(intents) { intents.expectPress(false) }
        playbackControl(controlFrame("pause") { positionMs?.let { put("positionMs", it) } })
    }

    fun seek(positionMs: Long) {
        if (_state.value.controlsLocked) return
        synchronized(intents) { intents.expectSeek(positionMs, _state.value.playback.track?.videoId) }
        playbackControl(controlFrame("seek") { put("positionMs", positionMs) })
    }

    fun next() = step(1, "next")

    fun previous() = step(-1, "previous")

    /**
     * Sent as the step it is; repeated, if it ever has to be, as the track it leads to, since a
     * second "next" for one the party did apply after all would skip twice. Two quick presses lead
     * on from where the first is heading.
     */
    private fun step(delta: Int, action: String) {
        val party = _state.value
        if (party.controlsLocked) return
        val target = synchronized(intents) {
            partyStepTarget(party.queue, party.playback, intents.skippingTo, delta)
                .also { intents.expectTrack(it?.videoId) }
        }
        playbackControl(controlFrame(action) {}, resendAs = target?.let { setTrackFrame(it, 0L, true) })
    }

    fun setTrack(track: PartyTrack, positionMs: Long = 0, isPlaying: Boolean = true) {
        if (_state.value.controlsLocked) return
        synchronized(intents) { intents.expectTrack(track.videoId, positionMs, isPlaying) }
        playbackControl(setTrackFrame(track, positionMs, isPlaying))
    }

    private fun setTrackFrame(track: PartyTrack, positionMs: Long, isPlaying: Boolean) =
        controlFrame("setTrack") {
            put("track", json.encodeToJsonElement(PartyTrack.serializer(), track))
            put("positionMs", positionMs)
            put("isPlaying", isPlaying)
        }

    fun setQueue(queue: List<PartyTrack>, index: Int) = control("setQueue") {
        put("queue", json.encodeToJsonElement(ListSerializer(PartyTrack.serializer()), queue))
        put("queueIndex", index)
    }

    fun queueAdd(tracks: List<PartyTrack>, playNext: Boolean = false) = control("queueAdd") {
        put("tracks", json.encodeToJsonElement(ListSerializer(PartyTrack.serializer()), tracks))
        put("playNext", playNext)
    }

    fun queueRemove(videoId: String) = control("queueRemove") { put("videoId", videoId) }

    fun queueClear() = control("queueClear") {}

    fun queueMove(fromIndex: Int, toIndex: Int, videoId: String? = null) = control("queueMove") {
        put("fromIndex", fromIndex)
        put("toIndex", toIndex)
        videoId?.let { put("videoId", it) }
    }

    fun setMaxMembers(value: Int) = control("setMaxMembers") { put("maxMembers", value.coerceIn(2, 10)) }

    fun kick(memberId: String) = control("kick") { put("memberId", memberId) }

    fun setAutoplay(enabled: Boolean) = control("setAutoplay") { put("enabled", enabled) }

    fun setHostOnlyControl(enabled: Boolean) =
        control("setHostOnlyControl") { put("enabled", enabled) }

    // ------------------------------------------------------ where it plays --

    private val _listenHere = MutableStateFlow(true)

    /**
     * Whether sound comes out of this computer. False follows the party and can control it while
     * the music plays from somewhere else, such as the host's speakers: nothing is loaded or
     * played here and nothing this player does is published.
     *
     * Kept in memory only, on purpose: it describes this party, and every new one starts aloud.
     */
    val listenHere: StateFlow<Boolean> = _listenHere.asStateFlow()

    /**
     * How much later than the engine says this computer's sound reaches the ear: a Bluetooth speaker
     * that reports no latency, a receiver on the far end of a cable. The listener sets it by ear and
     * the party plays this computer that far ahead. See the phone's `ListenTogether.outputDelayMs`.
     */
    private val _outputDelayMs = MutableStateFlow(
        persistence.long(KEY_OUTPUT_DELAY, 0L).coerceIn(OUTPUT_DELAY_RANGE_MS),
    )
    val outputDelayMs: StateFlow<Long> = _outputDelayMs.asStateFlow()

    fun setOutputDelayMs(value: Long) {
        val clamped = value.coerceIn(OUTPUT_DELAY_RANGE_MS)
        _outputDelayMs.value = clamped
        persistence.saveLong(KEY_OUTPUT_DELAY, clamped)
    }

    /** How far this computer's sound is from the party's playhead, as last measured; null when not followed here. */
    private val _syncErrorMs = MutableStateFlow<Long?>(null)
    val syncErrorMs: StateFlow<Long?> = _syncErrorMs.asStateFlow()

    fun setSyncErrorMs(value: Long?) {
        if (_syncErrorMs.value != value) _syncErrorMs.value = value
    }

    /** What a seek and a start have been measured to cost here, kept for the next party; null before any. */
    fun savedJumpLeads(): Pair<Long, Long>? {
        val seek = persistence.long(KEY_SEEK_LEAD, -1L)
        if (seek < 0) return null
        return seek to persistence.long(KEY_START_LEAD, 0L)
    }

    fun saveJumpLeads(seekLeadMs: Long, startLeadMs: Long) {
        persistence.saveLong(KEY_SEEK_LEAD, seekLeadMs)
        persistence.saveLong(KEY_START_LEAD, startLeadMs)
    }

    /**
     * Whether a party is what this computer's player follows right now. While it is, the party
     * keeps the player where it says, so another of the person's devices handing it music or
     * taking its sound would be undone at once.
     */
    fun partyOwnsPlayer(): Boolean = _state.value.inParty && _listenHere.value

    private val featureCache = java.util.concurrent.ConcurrentHashMap<String, Set<String>>()

    /** What the server holding the current party supports; empty for the original server. */
    private suspend fun serverFeatures(server: String): Set<String> =
        featureCache[server] ?: fetchFeatures(server)?.also { featureCache[server] = it } ?: emptySet()

    /**
     * What a server's `/api/info` lists, or null when it could not be read. Only a real answer is
     * remembered: an unreachable or restarting server must not stay "without features" until the
     * app is closed.
     */
    private suspend fun fetchFeatures(server: String): Set<String>? = runCatching {
        val response = http.get("$server/api/info") { timeout { requestTimeoutMillis = 8_000 } }
        if (response.status.isSuccess()) PartyServers.parseFeatures(response.bodyAsText()) else emptySet()
    }.getOrNull()

    /**
     * Chooses whether sound plays on this computer. The choice always applies here; it is only
     * *announced* to the party (the speaker icon beside the name) on a server that understands it.
     */
    /** The party server this computer's party is on, or null when it is in none. */
    fun activeServer(): String? = activePartyServerBase

    fun setListenHere(enabled: Boolean) {
        _listenHere.value = enabled
        announceListening()
    }


    // ----------------------------------------------------------- my devices --

    /**
     * Opens this person's own room, shared by every device signed in to the same account.
     *
     * The key to it comes from the account itself (see [DeviceGroup]), so there is nothing to type,
     * scan or approve. The first device in plays; later ones arrive as controllers, and "Play on
     * this computer" hands the sound over. Only servers that list `myDevices` have it.
     */
    // ----------------------------------------------------- my devices (account) --

    /**
     * This computer's link to the person's other devices: who is online, what each plays, and
     * handing the sound around. Runs for as long as the app does; a server without the channel
     * makes it settle into UNSUPPORTED by itself. See [AccountDevices].
     */
    /** Tells the person's other devices which party this computer is in. Started once, with the account. */
    fun mirrorPartyToAccount() {
        scope.launch { _state.collect { account.setParty(it.code) } }
    }

    private const val KEY_SAVED_DEVICES = "account_saved_devices_v1"

    val account: AccountDevices by lazy {
        AccountDevices(
            http = http,
            scope = scope,
            serverBase = { resolveIdleServer().takeIf { it.isNotBlank() }?.let(::httpBaseOf) },
            proof = { base -> accountProof(DeviceGroup.ProofUse.ACCOUNT, base) },
            self = { DeviceSelf(deviceId(), deviceName(), "computer") },
            savedStore = com.music.bitchord.data.listentogether.account.SavedDevicesStore(
                loadRaw = { persistence.string(KEY_SAVED_DEVICES).takeIf { it.isNotBlank() } },
                saveRaw = { raw -> persistence.saveString(KEY_SAVED_DEVICES, raw) },
            ),
        )
    }

    /** What this computer is called in the Connect list: the person's choice, else its host name. */
    fun deviceName(): String =
        persistence.string(KEY_DEVICE_NAME).trim().takeIf { it.isNotBlank() } ?: defaultDeviceName()

    fun setDeviceName(name: String) {
        persistence.saveString(KEY_DEVICE_NAME, name.trim().take(60))
        if (name.isNotBlank()) account.rename(name.trim().take(60))
    }

    private fun defaultDeviceName(): String =
        System.getenv("COMPUTERNAME")?.takeIf { it.isNotBlank() }
            ?: System.getenv("HOSTNAME")?.takeIf { it.isNotBlank() }
            ?: runCatching { java.net.InetAddress.getLocalHost().hostName }.getOrNull()?.takeIf { it.isNotBlank() }
            ?: "Computer"

    private fun httpBaseOf(server: String): String =
        if (server.startsWith("http://") || server.startsWith("https://")) server else "https://$server"

    /**
     * The proof this account's devices share, or null when it cannot be had now. Made on first use
     * and remembered, so the library is asked once per account.
     */
    private suspend fun accountProof(use: DeviceGroup.ProofUse, serverBase: String): String? {
        // A test seam: a development run can be put in an account by environment, without a Google
        // sign-in. An ordinary run never has it set.
        (System.getenv("BITCHORD_DEBUG_ACCOUNT_PROOF") ?: System.getProperty("bitchord.debug.accountProof"))?.takeIf { it.length == 64 }?.let { return DeviceGroup.proofFor(it, use, serverBase) }
        val who = signedInIdentity() ?: return null
        val key = KEY_ACCOUNT_SECRET + who.userId
        persistence.string(key).takeIf { it.isNotBlank() }?.let { cached ->
            // Remembered, but a secret from the first start can be the loser of a race with another
            // device that made its own at the same moment; the library settles that (the smallest
            // token wins), so it is looked at once per run and followed if it differs.
            if (secretsChecked.add(key)) scope.launch { recheckSecret(key, cached) }
            return DeviceGroup.proofFor(cached, use, serverBase)
        }
        val secret = DeviceGroup.ensureSecret().getOrNull()?.also {
            persistence.saveString(key, it)
            secretsChecked.add(key)
        } ?: return null
        return DeviceGroup.proofFor(secret, use, serverBase)
    }

    private val secretsChecked = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()

    private suspend fun recheckSecret(key: String, cached: String) {
        val settled = DeviceGroup.ensureSecret().getOrNull()
        if (settled == null) {
            secretsChecked.remove(key) // not reachable now; look again next time
            return
        }
        if (settled != cached) {
            persistence.saveString(key, settled)
            account.restart()
        }
    }

    /**
     * Adds what the listener queued to the device that is playing, when this computer is only a
     * remote for it. True means it was handled and the caller must not touch the local queue.
     */
    fun routeEnqueue(tracks: List<PartyTrack>, playNext: Boolean): Boolean {
        val party = _state.value
        if (!party.inParty || _listenHere.value) return false
        if (!party.controlsLocked && tracks.isNotEmpty()) queueAdd(tracks, playNext)
        return true
    }

    /**
     * Sends what the listener just picked to the device that is playing, when this computer is
     * only a remote for it. True means it was handled and the caller must not start the local
     * engine.
     */
    fun routeToParty(tracks: List<PartyTrack>, index: Int): Boolean {
        val party = _state.value
        if (!party.inParty || _listenHere.value) return false
        // Locked out by the host: nothing to send, and starting it here would play it aloud.
        if (party.controlsLocked || tracks.isEmpty()) return true
        val at = index.coerceIn(tracks.indices)
        // The queue first, then the track pointing into it.
        setQueue(tracks, at)
        setTrack(tracks[at], 0L, true)
        return true
    }

    /** True while this computer follows the party without making its sound: it is a remote. */
    val isRemote: Boolean get() = _state.value.inParty && !_listenHere.value

    private fun announceListening() {
        val server = activePartyServerBase ?: return
        if (!_state.value.inParty) return
        scope.launch {
            if (PartyServers.FEATURE_LISTENING_MODE in serverFeatures(server)) {
                control("setListening") { put("enabled", _listenHere.value) }
            }
        }
    }

    private fun control(action: String, body: JsonObjectBuilder.() -> Unit) {
        if (_state.value.controlsLocked) return
        send(controlFrame(action, body))
    }

    private fun controlFrame(action: String, body: JsonObjectBuilder.() -> Unit) = buildJsonObject {
        put("type", "control")
        put("action", action)
        // Kept by a repeat of this frame, so a server that already applied it does not apply it
        // twice. See [PartyProtocol.newRequestId].
        put("requestId", PartyProtocol.newRequestId())
        body()
    }

    // ------------------------------------------------- what was asked, held --

    private var recheckJob: Job? = null

    /**
     * A playback control: held until the party applies it, sent again once if it never does or
     * when a dropped socket is back. See [PartyIntents].
     */
    private fun playbackControl(frame: JsonObject, resendAs: JsonObject? = frame) {
        synchronized(intents) { intents.sent(resendAs, _state.value.playback.seq) }
        send(frame)
        recheckJob?.cancel()
        recheckJob = scope.launch {
            delay(SeekIntent.RESEND_MS + 50L)
            sendAgain(synchronized(intents) { intents.dueAgain() })
        }
    }

    /** A seek in a playing party goes to where it has got to since, not back to the press. */
    private fun sendAgain(controls: List<Pair<JsonObject, Long>>) {
        if (controls.isEmpty()) return
        val playing = shownPlaying()
        DesktopTrackLog.log("listen together: ${controls.size} control(s) not applied; sending again")
        for ((frame, ageMs) in controls) {
            val position = frame["positionMs"]?.jsonPrimitive?.content?.toLongOrNull()
            val again = if (frame["action"]?.jsonPrimitive?.content == "seek" && playing && position != null) {
                JsonObject(frame + ("positionMs" to JsonPrimitive(position + ageMs)))
            } else {
                frame
            }
            send(again)
        }
    }

    private fun noteApplied(playback: PartyPlayback) {
        synchronized(intents) {
            intents.answeredUpTo(playback.seq)
            intents.onPlayback(playback.track?.videoId, partyPositionMs(), playback.isPlaying)
        }
    }

    /** Whether the party is playing as a remote shows it: what was asked until the party did it. */
    fun shownPlaying(): Boolean =
        synchronized(intents) { intents.shownPlaying(_state.value.playback.isPlaying) }

    /** The party's playhead as a remote shows it; see [shownPlaying]. */
    fun shownPositionMs(): Long? = synchronized(intents) {
        intents.shownPositionMs(partyPositionMs(), _state.value.playback.isPlaying)
    }

    private fun send(frame: JsonObject) {
        val live = session ?: return
        scope.launch { runCatching { live.send(Frame.Text(frame.toString())) } }
    }

    /**
     * Where the party's playhead is right now, on this device's reading of the server's clock.
     *
     * Null when nothing is playing. Before the clock has synced this falls back to the anchor the
     * server stated, which is a guess but a stable one.
     */
    fun partyPositionMs(): Long? {
        val playback = _state.value.playback
        playback.track ?: return null
        if (!playback.isPlaying) return playback.positionMs
        val serverNow = clock.serverNowMs() ?: return playback.effectivePositionMs
        val elapsed = (serverNow - playback.anchorMs).coerceAtLeast(0)
        val position = playback.positionMs + elapsed
        val duration = playback.track?.durationMs
        return if (duration != null) minOf(position, duration) else position
    }

    /** How long the server holds a playing control before it takes effect, as last seen. */
    @Volatile
    private var startLeadMs = 350L

    /** Reads the server's lead off a control as it arrives; see the phone's `ListenTogether.noteStartLead`. */
    private fun noteStartLead(playback: PartyPlayback) {
        if (!playback.isPlaying) return
        val now = clock.serverNowMs() ?: return
        val ahead = playback.anchorMs - now
        if (ahead <= 0) return
        startLeadMs = (ahead + clock.roundTripMs / 2).coerceIn(0L, 2_000L)
    }

    /**
     * How far a control sent now from an engine that is already sounding lands behind it: the trip
     * to the server and the lead it schedules, both of which the engine plays straight through. See
     * the phone's `ListenTogether.controlLeadMs`.
     */
    fun controlLeadMs(): Long = startLeadMs + clock.roundTripMs / 2

    /** How long until the party's start instant, for a device that arrived early. */
    fun msUntilStart(): Long {
        val playback = _state.value.playback
        if (!playback.isPlaying) return 0
        val serverNow = clock.serverNowMs() ?: return 0
        return (playback.anchorMs - serverNow).coerceAtLeast(0)
    }

    // ------------------------------------------------------------- socket --

    private fun connect() {
        socketJob?.cancel()
        socketJob = scope.launch { runSocketLoop() }
    }

    private suspend fun runSocketLoop() {
        var backoffMs = 1_000L
        var failedConnects = 0
        while (currentCoroutineContext().isActive) {
            val code = _state.value.code ?: return
            val held = token ?: return
            var opened = false
            try {
                _state.update { it.copy(connection = Connection.CONNECTING) }
                val server = activePartyServerBase ?: return
                http.webSocket(
                    urlString = "${wsBase(server)}/ws/parties/$code",
                    request = { header("Authorization", "Bearer $held") },
                ) {
                    session = this
                    opened = true
                    failedConnects = 0
                    backoffMs = 1_000L
                    _state.update { it.copy(connection = Connection.LIVE, error = null) }
                    val pingJob = launch { pingLoop() }
                    val reportJob = launch { reportLoop() }
                    try {
                        for (frame in incoming) {
                            if (frame is Frame.Text) onFrame(frame.readText())
                        }
                    } finally {
                        pingJob.cancel()
                        reportJob.cancel()
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                DesktopTrackLog.log("listen together: socket dropped: ${redact(failure.message)}")
            } finally {
                session = null
            }
            if (!currentCoroutineContext().isActive) return
            // A socket that keeps failing to open may be a party that is gone, on a server that
            // says so only with a bare handshake status. See [PartyProtocol.endingForCheck].
            if (!opened && ++failedConnects >= PartyProtocol.FAILED_CONNECTS_BEFORE_CHECK) {
                failedConnects = 0
                when (checkMembership(code, held)) {
                    PartyProtocol.Ending.LEAVE -> {
                        scope.launch { leaveParty(PartyProtocol.PARTY_ENDED) }
                        return
                    }
                    PartyProtocol.Ending.REJOIN -> {
                        scope.launch { rejoinOrLeave() }
                        return
                    }
                    PartyProtocol.Ending.NONE -> Unit
                }
            }
            _state.update { it.copy(connection = Connection.CONNECTING) }
            clock.reset()
            _state.update { it.copy(clockSynced = false) }
            // Jittered, or every client that lost the socket in the same outage
            // retries at the same instants and a recovering server is hit by the
            // whole crowd at once.
            delay(backoffMs / 2 + Random.nextLong(backoffMs + 1))
            backoffMs = (backoffMs * 2).coerceAtMost(30_000L)
        }
    }

    /**
     * Asks the party's server whether this membership still stands. Anything short of a clear
     * answer (no network, a server busy or restarting) is [PartyProtocol.Ending.NONE]: keep trying.
     */
    private suspend fun checkMembership(code: String, held: String): PartyProtocol.Ending {
        val server = activePartyServerBase ?: return PartyProtocol.Ending.NONE
        return runCatching {
            val response = http.get("$server/api/parties/$code") {
                header("Authorization", "Bearer $held")
                timeout { requestTimeoutMillis = 8_000 }
            }
            val errorCode = if (response.status.isSuccess()) null else runCatching {
                json.decodeFromString(ApiError.serializer(), response.bodyAsText()).code
            }.getOrNull()
            PartyProtocol.endingForCheck(response.status.value, errorCode)
        }.getOrElse { PartyProtocol.Ending.NONE }
    }

    @Volatile
    private var lastRejoinAtMs = 0L
    private val rejoining = java.util.concurrent.atomic.AtomicBoolean(false)

    /**
     * The server no longer knows this device's token: its seat lapsed while it was away. Joining
     * again with the same device gets a seat back when there is room (and the host has not removed
     * it). Otherwise, or when a rejoin just happened and did not hold, the party is left with the
     * reason. Same rule as the Android client.
     */
    private suspend fun rejoinOrLeave() {
        if (!rejoining.compareAndSet(false, true)) return
        try {
            val now = System.nanoTime() / 1_000_000L
            val failure: Throwable? = if (lastRejoinAtMs != 0L && now - lastRejoinAtMs < REJOIN_MIN_GAP_MS) {
                PartyException("bad_token", PartyProtocol.SEAT_LOST)
            } else {
                lastRejoinAtMs = now
                runCatching { rejoinCurrentParty() }.exceptionOrNull()
            }
            when {
                failure == null -> Unit
                // No answer at all (the network went again): that says nothing about the seat.
                failure !is PartyException -> {
                    DesktopTrackLog.log("listen together: seat not taken back yet: ${redact(failure.message)}")
                    lastRejoinAtMs = 0L
                    connect()
                }
                else -> {
                    DesktopTrackLog.log("listen together: could not take the seat back: ${redact(failure.message)}")
                    if (failure.code == "removed") _state.value.code?.let(::recordKick)
                    leaveParty(failure.message?.takeIf { it.isNotBlank() } ?: PartyProtocol.SEAT_LOST)
                }
            }
        } finally {
            rejoining.set(false)
        }
    }

    private suspend fun rejoinCurrentParty() = withContext(Dispatchers.IO) {
        val code = _state.value.code ?: return@withContext
        val server = activePartyServerBase ?: throw PartyException("no_server", PartyProtocol.SEAT_LOST)
        val who = identity() ?: throw PartyException("not_signed_in", "Sign in to listen together.")
        socketJob?.cancel()
        socketJob = null
        session = null
        val membership = post(
            "$server/api/parties/$code/join",
            JoinRequest(who.on(server).userId, who.on(server).deviceId, who.name, who.avatar),
            heldTokenFor(code),
        )
        token = membership.token
        persistence.saveString(KEY_TOKEN, membership.token)
        clock.reset()
        _state.update {
            it.copy(
                you = membership.you,
                members = membership.party.members,
                maxMembers = membership.party.maxMembers,
                hostOnlyControl = membership.party.hostOnlyControl,
                playback = membership.party.playback,
                queue = membership.party.queue,
                connection = Connection.CONNECTING,
                clockSynced = false,
                error = null,
            )
        }
        DesktopTrackLog.log("listen together: took the party seat back after it lapsed")
        connect()
    }

    /** A burst on connect converges the offset faster than a long series would. */
    private suspend fun DefaultClientWebSocketSession.pingLoop() {
        try {
            // Eight quick round trips: the offset is only as good as the shortest
            // of them, and a party in a room is heard at tens of milliseconds.
            repeat(8) {
                ping()
                delay(200)
            }
            while (isActive) {
                delay(PING_INTERVAL_MS)
                ping()
            }
        } catch (c: CancellationException) {
            throw c
        } catch (e: Exception) {
            DesktopTrackLog.log("listen together: pingLoop ended: ${redact(e.message)}")
        }
    }

    private suspend fun DefaultClientWebSocketSession.ping() {
        val sentAt = clock.nowMs()
        val frame = buildJsonObject {
            put("type", "ping")
            put("clientMs", sentAt)
        }
        runCatching { send(Frame.Text(frame.toString())) }
    }

    private suspend fun DefaultClientWebSocketSession.reportLoop() {
        try {
            while (isActive) {
                delay(REPORT_INTERVAL_MS)
                val position = partyPositionMs() ?: continue
                val frame = buildJsonObject {
                    put("type", "report")
                    put("positionMs", position)
                    put("isPlaying", _state.value.playback.isPlaying)
                }
                runCatching { send(Frame.Text(frame.toString())) }
            }
        } catch (c: CancellationException) {
            throw c
        } catch (e: Exception) {
            DesktopTrackLog.log("listen together: reportLoop ended: ${redact(e.message)}")
        }
    }

    private fun onFrame(text: String) {
        val received = clock.nowMs()
        val frame = runCatching { json.parseToJsonElement(text).jsonObject }.getOrNull() ?: return
        when (frame["type"]?.jsonPrimitive?.content) {
            "welcome" -> {
                val partyElement = frame["party"] ?: return
                val party = runCatching { json.decodeFromJsonElement(PartySnapshot.serializer(), partyElement) }.getOrNull()
                    ?: return
                val you = frame["you"]?.let {
                    runCatching { json.decodeFromJsonElement(PartyMember.serializer(), it) }.getOrNull()
                }
                _state.update {
                    val resolvedPlayback = partyPlaybackWithAutoplayFallback(party, partyElement, it.playback.autoplayEnabled)
                    it.copy(
                        code = party.code,
                        you = you ?: it.you,
                        members = party.members,
                        maxMembers = party.maxMembers,
                        hostOnlyControl = party.hostOnlyControl,
                        playback = resolvedPlayback,
                        queue = party.queue,
                        connection = Connection.LIVE,
                        error = null,
                    )
                }
                // Controls sent while the socket was down, or into the one that died, never
                // reached the party. Still wanted if they are recent, so they go now.
                sendAgain(synchronized(intents) { intents.dueAfterReconnect(party.playback.seq) })
                noteApplied(party.playback)
                // A first arrival has not yet said how it listens.
                if (!_listenHere.value) announceListening()
            }

            "pong" -> {
                val sentAt = frame["clientMs"]?.jsonPrimitive?.content?.toLongOrNull() ?: return
                val serverMs = frame["serverMs"]?.jsonPrimitive?.content?.toLongOrNull() ?: return
                clock.record(sentAt, serverMs, received)
                _state.update { it.copy(clockSynced = clock.synced, roundTripMs = clock.roundTripMs) }
            }

            "state" -> {
                val playback = frame["playback"]?.let {
                    decodePartyPlaybackPreservingAutoplay(json, it, _state.value.playback.autoplayEnabled)
                } ?: return
                // An out-of-order frame is older news than what is already held.
                if (playback.seq < _state.value.playback.seq) return
                if (playback.seq > _state.value.playback.seq) noteStartLead(playback)
                _state.update { it.copy(playback = playback) }
                noteApplied(playback)
                if (playback.queueSeq != _state.value.queue.seq) {
                    send(buildJsonObject { put("type", "syncQueue") })
                }
            }

            "queue" -> {
                val queue = frame["queue"]?.let {
                    runCatching { json.decodeFromJsonElement(PartyQueue.serializer(), it) }.getOrNull()
                } ?: return
                if (queue.seq < _state.value.queue.seq) return
                _state.update { it.copy(queue = queue) }
            }

            "members" -> {
                val members = frame["members"]?.let {
                    runCatching {
                        json.decodeFromJsonElement(ListSerializer(PartyMember.serializer()), it)
                    }.getOrNull()
                } ?: return
                val maxMembers = frame["maxMembers"]?.jsonPrimitive?.content?.toIntOrNull()
                    ?: _state.value.maxMembers
                val hostOnly = frame["hostOnlyControl"]?.jsonPrimitive?.content?.toBooleanStrictOrNull()
                    ?: _state.value.hostOnlyControl
                _state.update { current ->
                    current.copy(
                        members = members,
                        maxMembers = maxMembers,
                        hostOnlyControl = hostOnly,
                        you = current.you
                            ?.let { mine -> members.firstOrNull { it.memberId == mine.memberId } }
                            ?: current.you,
                    )
                }
            }

            "activity" -> {
                val action = frame["action"]?.jsonPrimitive?.content ?: return
                val by = frame["by"]?.jsonPrimitive?.content?.takeIf(String::isNotBlank) ?: return
                val atMs = frame["atMs"]?.jsonPrimitive?.content?.toLongOrNull() ?: received
                val detail = frame["detail"]?.jsonPrimitive?.content.orEmpty()
                _activity.update { (listOf(PartyActivity(action, by, atMs, detail)) + it).take(100) }
            }

            "error" -> {
                val reason = frame["error"]?.jsonPrimitive?.content
                val message = frame["message"]?.jsonPrimitive?.content
                _state.update { it.copy(error = message) }
                // What was held is not going to happen when the refused control was one of them;
                // a refusal of anything else (a full queue, say) leaves a pending pause alone.
                if (PartyProtocol.refusalDropsHeld(frame["refused"]?.jsonPrimitive?.contentOrNull)) {
                    synchronized(intents) { intents.refused() }
                }
                when (PartyProtocol.endingForError(reason)) {
                    PartyProtocol.Ending.LEAVE -> scope.launch { leaveParty(PartyProtocol.PARTY_ENDED) }
                    PartyProtocol.Ending.REJOIN -> scope.launch { rejoinOrLeave() }
                    PartyProtocol.Ending.NONE -> Unit
                }
            }

            "bye" -> {
                val why = frame["reason"]?.jsonPrimitive?.contentOrNull
                if (why == "kicked") {
                    _state.value.code?.let(::recordKick)
                }
                // Leaving by choice needs no explanation; anything else does.
                val shown = when (why) {
                    "left" -> null
                    "ended" -> PartyProtocol.PARTY_ENDED
                    else -> frame["message"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
                }
                scope.launch { leaveParty(shown) }
            }
        }
    }

    // ----------------------------------------------------------- identity --

    private data class Identity(
        val userId: String,
        val deviceId: String,
        val name: String,
        val avatar: String?,
    )

    /**
     * What [serverBase] is told this identity is: the ids turned into that server's own
     * pseudonyms ([PartyPseudonyms]), so two party servers cannot match up one listener. Every
     * join, create and rejoin sends these, never the ids [identity] holds.
     */
    private fun Identity.on(serverBase: String): Identity {
        val secret = pseudonymSecret()
        val guest = userId.startsWith(GUEST_PREFIX)
        return copy(
            userId = (if (guest) GUEST_PREFIX else "") +
                PartyPseudonyms.derive(secret, serverBase, "user:${userId.removePrefix(GUEST_PREFIX)}"),
            deviceId = PartyPseudonyms.derive(secret, serverBase, "device:$deviceId"),
        )
    }

    /** The key behind [PartyPseudonyms], made once per install and never sent anywhere. */
    private fun pseudonymSecret(): String = synchronized(this) {
        persistence.string(KEY_PSEUDONYM_SECRET).ifBlank {
            UUID.randomUUID().toString().also { persistence.saveString(KEY_PSEUDONYM_SECRET, it) }
        }
    }

    /**
     * Who this device jams as, or null when it cannot.
     *
     * A party is joined as an account: the id is derived from the signed-in account and profile so
     * the server never sees either, and a device with no session has nothing to identify itself by.
     */
    private fun identity(nickname: String = nickname()): Identity? =
        signedInIdentity(nickname) ?: guestIdentity(nickname)

    /** Somebody without an account is still somebody: an id from this install and the name they chose. */
    private fun guestIdentity(nickname: String): Identity {
        val device = deviceId()
        return Identity(
            userId = GUEST_PREFIX + sha256("guest:$device").take(32),
            deviceId = device,
            name = nickname.trim().takeIf { it.isNotBlank() } ?: "Guest",
            avatar = null,
        )
    }

    private fun signedInIdentity(nickname: String = nickname()): Identity? {
        if (!DesktopYouTubeAuth.isSignedIn) return null
        val accountId = DesktopAccounts.activeAccountId() ?: return null
        val account = DesktopAccounts.accounts().firstOrNull { it.accountId == accountId } ?: return null
        val active = account.activeProfileId
        val profile = account.profiles.firstOrNull { it.profileId == active }
            ?: account.profiles.firstOrNull()
        val name = nickname.trim().takeIf { it.isNotBlank() }
            ?: profile?.name?.trim()?.takeIf { it.isNotBlank() }
            ?: account.name.trim().takeIf { it.isNotBlank() }
            ?: account.email.substringBefore('@').trim().takeIf { it.isNotBlank() }
            ?: "User"
        return Identity(
            userId = sha256("$accountId:${profile?.profileId.orEmpty()}").take(32),
            deviceId = deviceId(),
            name = name,
            avatar = profile?.avatar?.takeIf { it.startsWith("http") },
        )
    }

    /** This installation, remembered so a rejoin is recognised as the same device. */
    private fun deviceId(): String {
        persistence.string(KEY_DEVICE).takeIf { it.isNotBlank() }?.let { return it }
        return UUID.randomUUID().toString().also { persistence.saveString(KEY_DEVICE, it) }
    }

    /** The token of a membership this device holds in [code]: the live one, then one an earlier run left. */
    private fun heldTokenFor(code: String): String? {
        if (_state.value.code == code) token?.takeIf { it.isNotBlank() }?.let { return it }
        return staleSeat?.takeIf { it.first == code }?.second
    }

    /**
     * [rejoinToken] is the token of a membership this device already holds in that party. The
     * server no longer hands a seat back for the device id alone, which is not a secret: coming
     * back takes this token, and a fresh join sends none.
     */
    private suspend fun post(url: String, body: JoinRequest, rejoinToken: String? = null): PartyMembership {
        val response = http.post(url) {
            contentType(ContentType.Application.Json)
            if (!rejoinToken.isNullOrBlank()) header("Authorization", "Bearer $rejoinToken")
            setBody(body)
        }
        if (!response.status.isSuccess()) throw response.toPartyException()
        return decodePartyMembershipPreservingAutoplay(json, response.bodyAsText(), body.autoplayEnabled)
    }

    suspend fun previewParty(code: String, server: String? = null): Result<PartyPreview> = withContext(Dispatchers.IO) {
        val cleaned = cleanCode(code)
        if (cleaned.length != CODE_LENGTH) {
            return@withContext Result.failure(
                PartyException("bad_code", "A party code is six letters or digits."),
            )
        }
        runCatching {
            refuseIfRecentlyKicked(cleaned)
            refuseIfOnMyOtherDevice(cleaned)
            val base = server?.let(PartyServers::normalize)?.ifBlank { null } ?: resolveIdleServer()
            if (base.isBlank()) throw PartyException("no_server", "Set the party server address first.")
            val response = http.get("$base/api/parties/$cleaned/preview")
            if (!response.status.isSuccess()) {
                val problem = response.toPartyException()
                // Older self-hosted servers did not expose previews. The confirmation step still
                // works there; it simply cannot show members until the join completes.
                if (problem.statusCode == 404 && problem.code == "http_404") {
                    return@runCatching PartyPreview(code = cleaned)
                }
                throw problem
            }
            response.body<PartyPreview>()
        }.onFailure { failure ->
            DesktopTrackLog.log("listen together: preview failed: ${redact(failure.message)}")
        }
    }

    private fun cleanCode(code: String): String =
        code.filter(Char::isLetterOrDigit).uppercase().take(CODE_LENGTH)

    private suspend fun HttpResponse.toPartyException(): PartyException {
        val body = runCatching { bodyAsText() }.getOrDefault("")
        val parsed = runCatching { json.decodeFromString(ApiError.serializer(), body) }.getOrNull()
        return PartyException(
            code = parsed?.code.orEmpty().ifBlank { "http_${status.value}" },
            message = parsed?.message?.takeIf { it.isNotBlank() }
                ?: if (status.value == 422) "This account can't be used to jam."
                else "The party server said ${status.value}.",
            statusCode = status.value,
        )
    }

    private suspend fun resolveIdleServer(forceProbe: Boolean = false): String {
        if (!forceProbe && _serverStatus.value.health == Health.ONLINE) return effectiveIdleServerBase
        val custom = normalizeServerUrl(_customServer.value).getOrNull().orEmpty()
        if (custom.isNotBlank() && custom != DEFAULT_SERVER) {
            val customProbe = probeHealth(custom, CUSTOM_SERVER_TIMEOUT_MS)
            if (customProbe.first) {
                effectiveIdleServerBase = custom
                _serverStatus.value = ServerStatus(Health.ONLINE, customProbe.second)
                return custom
            }
            if (DEFAULT_SERVER.isNotBlank()) {
                val (server, fallback) = probeBuiltIn()
                effectiveIdleServerBase = server
                _serverStatus.value = if (fallback.first) {
                    ServerStatus(Health.ONLINE, fallback.second, isFallback = true)
                } else {
                    ServerStatus(Health.OFFLINE)
                }
                return server
            }
            effectiveIdleServerBase = custom
            _serverStatus.value = ServerStatus(Health.OFFLINE)
            return custom
        }

        val targetServer = DEFAULT_SERVER.ifBlank { FALLBACK_SERVER }
        effectiveIdleServerBase = targetServer
        if (targetServer.isBlank()) {
            _serverStatus.value = ServerStatus(Health.OFFLINE)
            return ""
        }
        val (server, probe) = probeBuiltIn()
        effectiveIdleServerBase = server
        _serverStatus.value = if (probe.first) {
            ServerStatus(Health.ONLINE, probe.second)
        } else {
            ServerStatus(Health.OFFLINE)
        }
        return server
    }

    /**
     * This build's own server, or the original official one when that is down. To the listener
     * both are simply "the built-in server", and neither address is shown.
     */
    private suspend fun probeBuiltIn(): Pair<String, Pair<Boolean, Long>> {
        if (DEFAULT_SERVER.isNotBlank()) {
            val primary = probeHealth(DEFAULT_SERVER, DEFAULT_SERVER_TIMEOUT_MS)
            if (primary.first || FALLBACK_SERVER.isBlank()) return DEFAULT_SERVER to primary
        }
        val secondary = probeHealth(FALLBACK_SERVER, DEFAULT_SERVER_TIMEOUT_MS)
        val defaultOrFallback = DEFAULT_SERVER.ifBlank { FALLBACK_SERVER }
        return if (secondary.first) FALLBACK_SERVER to secondary else defaultOrFallback to (false to 0L)
    }

    private suspend fun probeHealth(server: String, timeoutMs: Long): Pair<Boolean, Long> {
        val started = clock.nowMs()
        val online = runCatching {
            val response = http.get("$server/healthz") {
                timeout { requestTimeoutMillis = timeoutMs }
            }
            response.status.isSuccess() && response.bodyAsText().contains(HEALTH_OK)
        }.getOrElse { failure ->
            DesktopTrackLog.log("listen together: health check failed: ${redact(failure.message)}")
            false
        }
        return online to if (online) (clock.nowMs() - started).coerceAtLeast(0L) else 0L
    }

    private fun isEligibleForFallback(error: Throwable): Boolean = when (error) {
        is UnknownHostException,
        is ConnectException,
        is NoRouteToHostException,
        is PortUnreachableException,
        is SocketTimeoutException,
        is HttpRequestTimeoutException -> true
        is PartyException -> (error.statusCode ?: 0) in 500..599
        else -> error.cause?.takeIf { it !== error }?.let(::isEligibleForFallback) == true
    }

    private fun defaultHttpBase(): String = normalizeServerUrl(DEFAULT_SERVER).getOrNull().orEmpty()

    private fun wsBase(server: String): String = server.replaceFirst("https://", "wss://")
        .replaceFirst("http://", "ws://")

    private fun recentKicks(): Map<String, Long> {
        val encoded = persistence.string(KEY_KICKED)
        if (encoded.isBlank()) return emptyMap()
        val stored = runCatching {
            json.decodeFromString(MapSerializer(String.serializer(), Long.serializer()), encoded)
        }.getOrDefault(emptyMap())
        val live = stored.filterValues { it > System.currentTimeMillis() }
        if (live.size != stored.size) writeKicks(live)
        return live
    }

    private fun writeKicks(entries: Map<String, Long>) {
        persistence.saveString(
            KEY_KICKED,
            if (entries.isEmpty()) "" else json.encodeToString(
                MapSerializer(String.serializer(), Long.serializer()),
                entries,
            ),
        )
    }

    private fun recordKick(code: String) {
        val normalized = cleanCode(code)
        if (normalized.isBlank()) return
        writeKicks(recentKicks() + (normalized to System.currentTimeMillis() + KICK_BLOCK_MS))
    }

    private fun refuseIfRecentlyKicked(code: String) {
        if (cleanCode(code) in recentKicks()) {
            throw PartyException(
                "recently_kicked",
                "Couldn't let you in — you've recently been removed from this party.",
            )
        }
    }

    /** Returns another of this person's own devices that is currently in [code], if any. */
    fun ownDeviceInParty(code: String): AccountDevice? {
        val clean = cleanCode(code)
        if (clean.length != CODE_LENGTH) return null
        return account.state.value.others.firstOrNull {
            it.connected && it.partyCode.equals(clean, ignoreCase = true)
        }
    }

    /** See the phone's twin: one of the person's own devices already in the party is their seat. */
    private fun refuseIfOnMyOtherDevice(code: String) {
        val own = ownDeviceInParty(code) ?: return
        throw AlreadyOnOwnDeviceException(own)
    }

    /**
     * Keeps the server's address out of the log.
     *
     * The same rule the addon client follows: a failing request's URL is not diagnostic enough to
     * be worth printing when it identifies where someone's party lives.
     */
    private fun redact(text: String?): String {
        var out = text.orEmpty()
        if (out.isEmpty()) return out
        listOf(DEFAULT_SERVER, FALLBACK_SERVER, _customServer.value, activePartyServerBase.orEmpty())
            .filter { it.isNotBlank() }
            .forEach { out = out.replace(it, SERVER_PLACEHOLDER) }
        return out.replace(ABSOLUTE_URL, SERVER_PLACEHOLDER)
    }

    private fun Throwable.displayMessage(): String = when (this) {
        is PartyException -> message.orEmpty().ifBlank { UNREACHABLE }
        else -> UNREACHABLE
    }

    private fun sha256(value: String): String = MessageDigest.getInstance("SHA-256")
        .digest(value.toByteArray())
        .joinToString("") { "%02x".format(it) }

    private const val KEY_SERVER = "listen_together_server"
    private const val KEY_CODE = "listen_together_code"
    private const val KEY_TOKEN = "listen_together_token"
    private const val KEY_PSEUDONYM_SECRET = "listen_together_pseudonym_secret"
    private const val GUEST_PREFIX = "guest-"
    private const val KEY_DEVICE = "listen_together_device"
    private const val KEY_NICKNAME = "listen_together_nickname"
    private const val KEY_OUTPUT_DELAY = "listen_together_output_delay_ms"
    private const val KEY_SEEK_LEAD = "listen_together_seek_lead_ms"
    private const val KEY_START_LEAD = "listen_together_start_lead_ms"

    /** What a listener may set [outputDelayMs] to. */
    val OUTPUT_DELAY_RANGE_MS: LongRange get() = -200L..500L
    private const val KEY_DEVICE_NAME = "listen_together_device_name"
    private const val KEY_ACCOUNT_SECRET = "listen_together_account_secret_"
    private const val KEY_ACTIVE_SERVER = "listen_together_active_server"
    private const val KEY_KICKED = "listen_together_kicked_until"
    private const val SERVER_PLACEHOLDER = "<party server>"
    private const val UNREACHABLE = "Couldn't reach the party server."
    private const val PING_INTERVAL_MS = 10_000L
    /** A lapsed seat is taken back at most this often; a second lapse right after leaves. */
    private const val REJOIN_MIN_GAP_MS = 60_000L
    private const val REPORT_INTERVAL_MS = 10_000L
    private const val CUSTOM_SERVER_TIMEOUT_MS = 4_000L
    private const val DEFAULT_SERVER_TIMEOUT_MS = 3_500L
    private const val KICK_BLOCK_MS = 24L * 60 * 60 * 1000
    private const val HEALTH_OK = "\"ok\":true"
    const val CODE_LENGTH = 6

    private val ABSOLUTE_URL = Regex("""(?:https?|wss?)://[^\s,;)\]}'"]+""", RegexOption.IGNORE_CASE)
}
