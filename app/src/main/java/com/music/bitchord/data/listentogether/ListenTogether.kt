package com.music.bitchord.data.listentogether

import android.content.Context
import android.os.SystemClock
import android.content.SharedPreferences
import com.music.bitchord.data.listentogether.account.AccountDevice
import com.music.bitchord.data.listentogether.account.AccountDevices
import com.music.bitchord.data.listentogether.account.DevicePrefs
import com.music.bitchord.data.listentogether.account.DeviceSelf
import android.net.ConnectivityManager
import android.net.Network
import com.music.bitchord.BitChordApplication
import com.music.bitchord.BuildConfig
import com.music.bitchord.auth.EncryptedPrefs
import com.music.bitchord.data.DebugLog as Log
import com.music.bitchord.data.settings.AppSettings
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.timeout
import io.ktor.client.plugins.websocket.DefaultClientWebSocketSession
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.plugins.websocket.webSocket
import io.ktor.client.request.get
import io.ktor.client.request.header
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
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import java.net.URI
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.TimeUnit

sealed interface ServerUrlError {
    data object Whitespace : ServerUrlError
    data object InvalidScheme : ServerUrlError
    data object InvalidHost : ServerUrlError
    data object InvalidPort : ServerUrlError
    data object InvalidPath : ServerUrlError
    data object HasPath : ServerUrlError
    data object HasQuery : ServerUrlError
    data object HasFragment : ServerUrlError
    data object Malformed : ServerUrlError
}

sealed interface ServerUrlValidationResult {
    data class Valid(val normalizedUrl: String) : ServerUrlValidationResult
    data class Invalid(val error: ServerUrlError) : ServerUrlValidationResult
}

sealed interface ServerConnectionState {
    data object Checking : ServerConnectionState
    data class DefaultOnline(val latencyMs: Long) : ServerConnectionState
    data class CustomOnline(val latencyMs: Long) : ServerConnectionState
    data class CustomFallback(val latencyMs: Long) : ServerConnectionState
    data object Offline : ServerConnectionState
}

data class ProbeResult(val isOnline: Boolean, val latencyMs: Long = 0L)

val ServerConnectionState.latencyMs: Long?
    get() = when (this) {
        is ServerConnectionState.DefaultOnline -> latencyMs
        is ServerConnectionState.CustomOnline -> latencyMs
        is ServerConnectionState.CustomFallback -> latencyMs
        ServerConnectionState.Checking, ServerConnectionState.Offline -> null
    }

val ServerConnectionState.isFallback: Boolean
    get() = this is ServerConnectionState.CustomFallback

val ServerConnectionState.health: ListenTogether.Health
    get() = when (this) {
        ServerConnectionState.Checking -> ListenTogether.Health.CHECKING
        is ServerConnectionState.DefaultOnline,
        is ServerConnectionState.CustomOnline,
        is ServerConnectionState.CustomFallback -> ListenTogether.Health.ONLINE
        ServerConnectionState.Offline -> ListenTogether.Health.OFFLINE
    }

/**
 * Listen together: one party, shared by up to five signed-in devices.
 *
 * This object is the whole client half of the feature — membership, the socket,
 * the clock, and the controls any member may send. It does **not** touch the
 * player. What it publishes instead is [partyPositionMs]: where this device
 * ought to be, right now, on its own clock.
 * [PartySync][com.music.bitchord.playback.PartySync] is what binds that to
 * Media3, and it lives in the playback service rather than here, because
 * everything above that line is testable and everything below it is not.
 *
 * ## A party lasts as long as the app is open
 *
 * Backgrounding, the screen going off, a tunnel, a handover — none of those end
 * a party; that is most of what listening together looks like and the whole
 * reconnect loop below exists for it. Closing the app does end it. The slot is
 * given back at the next launch (see [init]) rather than kept warm, because a
 * party nobody is in is a party of five that only holds four.
 *
 * ## How it stays in time
 *
 * Nothing here acts on "play now" messages, and correctness never depends on
 * when a frame arrived. The server holds a position and the server time that
 * position was true at; [ServerClock] measures this device's offset from that
 * clock; and the playhead is arithmetic from the two. A frame delayed 300 ms
 * carries an anchor 300 ms older and still lands in exactly the right place —
 * which is what makes a party survive one member being on bad mobile data.
 *
 * Three things back that up:
 *
 *  - **Sequence numbers.** Every state the server sends carries a [seq]
 *    [PartyPlayback.seq] that only climbs. Anything not newer than what has
 *    already been applied is dropped unread, so two people pressing pause at
 *    the same moment settle instead of fighting.
 *  - **A heartbeat from the server.** Every few seconds the party is re-told
 *    where it is, unprompted. Lost frames, a phone back from doze, an offset
 *    that has wandered — none of those announce themselves, so nothing waits
 *    to be asked.
 *  - **A reconnect loop that assumes the socket will die.** On a phone it will:
 *    tunnels, handovers, screen-off. The membership outlives the socket (the
 *    server holds the slot through a grace period), so reconnecting is
 *    invisible to everyone else, and the clock is re-sampled on arrival rather
 *    than trusted across the gap.
 *
 * ## Identity
 *
 * Creating or joining requires a signed-in account — that is what puts real
 * names and faces in the member list on every device — and [identity] is where
 * that is enforced on this side. The server cannot verify the claim; what it
 * can do is refuse anyone without the token it minted, which is why the token
 * is stored and never shown.
 */
object ListenTogether {

    enum class Connection { OFFLINE, CONNECTING, LIVE }

    data class State(
        val code: String? = null,
        val you: PartyMember? = null,
        val members: List<PartyMember> = emptyList(),
        val maxMembers: Int = 5,
        /** @see controlsLocked */
        val hostOnlyControl: Boolean = false,
        val playback: PartyPlayback = PartyPlayback(),
        /**
         * Held separately from [playback] because it arrives separately: the
         * state frame carries only a sequence number for it, and this is
         * replaced when the server says the list has actually changed.
         */
        val queue: PartyQueue = PartyQueue(),
        val connection: Connection = Connection.OFFLINE,
        /** False until the first round trip; the playhead is a guess until then. */
        val clockSynced: Boolean = false,
        val roundTripMs: Long = 0,
        /** The last thing that went wrong, for the screen to show. */
        val error: String? = null,
    ) {
        val inParty: Boolean get() = code != null
        /** People, not devices, as the server counts them: one person's two devices are one seat. */
        val isFull: Boolean get() = members.distinctBy { it.person }.size >= maxMembers

        /**
         * Whether this device may not drive the music.
         *
         * True only for a listener in a party whose host has taken control of
         * it — the host is never locked out of their own party, and a device
         * that is not in one is not in this feature's business at all. The
         * server enforces the same rule, so this is what the app shows rather
         * than what makes it true; see `backend/party.MayControl`.
         *
         * Host is reassigned when a host leaves, so this can go false under a
         * listener mid-party. Everything reading it has to follow.
         */
        val controlsLocked: Boolean
            get() = inParty && hostOnlyControl && you?.isHost != true
    }

    /** A refusal from the server, carrying the machine-readable half. */
    open class PartyException(val code: String, message: String, val statusCode: Int? = null) : Exception(message)

    /** Raised when attempting to join a party that is already running on one of the person's own devices. */
    class AlreadyOnOwnDeviceException(
        val device: AccountDevice,
    ) : PartyException(
        "already_on_your_device",
        "You’re already in this party on “${device.name}”, one of your own devices.",
    )

    sealed interface SwitchPartyResult {
        data class Success(val partyCode: String) : SwitchPartyResult
        data class TargetFailedRecovered(val partyCode: String, val targetError: String) : SwitchPartyResult
        data class TargetFailedNoParty(val targetError: String) : SwitchPartyResult
    }

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = false
    }

    private val http = HttpClient(OkHttp) {
        engine {
            config {
                // Not the shared [Http.client]: that one is tuned for streaming
                // media, and its read timeout would take down a socket that is
                // merely quiet. A party can sit paused for ten minutes and the
                // connection is not in trouble — the server's own heartbeat and
                // the ping below are what say whether it is.
                readTimeout(0, TimeUnit.MILLISECONDS)
                connectTimeout(15, TimeUnit.SECONDS)
                pingInterval(20, TimeUnit.SECONDS)
                retryOnConnectionFailure(true)
            }
        }
        install(ContentNegotiation) { json(json) }
        // Installed with no defaults so it changes nothing on its own — the
        // socket in particular must stay open indefinitely. It exists so the
        // health check can set a bound of its own; every other request is
        // left to OkHttp's connect timeout above.
        install(HttpTimeout)
        install(WebSockets)
        // Off, so a 409 "party full" can be read out of the body and shown as
        // itself rather than arriving as a transport exception.
        expectSuccess = false
    }

    private val exceptionHandler = CoroutineExceptionHandler { _, throwable ->
        if (throwable !is CancellationException) {
            Log.w(TAG, "party scope uncaught error: ${redact(throwable.message)}")
        }
    }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO + exceptionHandler)
    private val clock = ServerClock(SystemClock::elapsedRealtime)
    private val switchMutex = Mutex()

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

    /** @see playbackControl */
    private val intents = PartyIntents<JsonObject>(SystemClock::elapsedRealtime)

    private val _activity = MutableStateFlow<List<PartyActivity>>(emptyList())
    /** Last 100 actions for this app session only. */
    val activity: StateFlow<List<PartyActivity>> = _activity.asStateFlow()

    /**
     * A server the user has pointed this install at instead of the built-in one.
     *
     * Blank means "the one this build ships with", and that address is
     * deliberately never published — not through this flow, not on screen, and
     * not in a log. See [redact]. So this is the only server address the app
     * will ever show back, because it is the only one the user typed.
     */
    fun parseAndNormalizeServerUrl(raw: String): ServerUrlValidationResult {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ServerUrlValidationResult.Valid("")
        if (trimmed.any { it.isWhitespace() }) return ServerUrlValidationResult.Invalid(ServerUrlError.Whitespace)

        val candidate = if (trimmed.contains("://")) trimmed else "https://$trimmed"

        val uri = try {
            URI(candidate)
        } catch (_: Exception) {
            val authority = candidate.substringAfter("://").substringBefore("/").substringBefore("?").substringBefore("#")
            if (authority.isEmpty()) {
                return ServerUrlValidationResult.Invalid(ServerUrlError.InvalidHost)
            }
            val portStr = authority.substringAfterLast(':', "")
            if (portStr.isNotEmpty() && portStr.all { it.isDigit() }) {
                val portNum = portStr.toLongOrNull()
                if (portNum != null && portNum !in 1..65535) {
                    return ServerUrlValidationResult.Invalid(ServerUrlError.InvalidPort)
                }
            }
            return ServerUrlValidationResult.Invalid(ServerUrlError.InvalidHost)
        }

        val scheme = uri.scheme?.lowercase() ?: return ServerUrlValidationResult.Invalid(ServerUrlError.InvalidScheme)
        if (scheme != "http" && scheme != "https") {
            return ServerUrlValidationResult.Invalid(ServerUrlError.InvalidScheme)
        }

        if (!uri.rawQuery.isNullOrEmpty() || candidate.contains("?")) {
            return ServerUrlValidationResult.Invalid(ServerUrlError.HasQuery)
        }

        if (!uri.rawFragment.isNullOrEmpty() || candidate.contains("#")) {
            return ServerUrlValidationResult.Invalid(ServerUrlError.HasFragment)
        }

        val pathSegments = uri.rawPath.orEmpty().split('/').filter { it.isNotEmpty() }
        for (segment in pathSegments) {
            if (segment == "." || segment == "..") {
                return ServerUrlValidationResult.Invalid(ServerUrlError.InvalidPath)
            }
        }
        val canonicalPath = if (pathSegments.isEmpty()) "" else "/" + pathSegments.joinToString("/")

        val port = uri.port
        if (port != -1 && port !in 1..65535) {
            return ServerUrlValidationResult.Invalid(ServerUrlError.InvalidPort)
        }
        val authority = candidate.substringAfter("://").substringBefore("/").substringBefore("?").substringBefore("#")
        val portStr = authority.substringAfterLast(':', "")
        if (portStr.isNotEmpty() && portStr.all { it.isDigit() } && authority.contains(":")) {
            val portNum = portStr.toLongOrNull()
            if (portNum != null && portNum !in 1..65535) {
                return ServerUrlValidationResult.Invalid(ServerUrlError.InvalidPort)
            }
        }

        val rawHost = uri.host ?: return ServerUrlValidationResult.Invalid(ServerUrlError.InvalidHost)
        if (rawHost.isEmpty()) return ServerUrlValidationResult.Invalid(ServerUrlError.InvalidHost)

        val canonicalHost: String = when {
            rawHost.startsWith("[") && rawHost.endsWith("]") -> {
                val unbracketed = rawHost.substring(1, rawHost.length - 1)
                if (!unbracketed.contains(":")) return ServerUrlValidationResult.Invalid(ServerUrlError.InvalidHost)
                "[${unbracketed.lowercase()}]"
            }
            rawHost.contains(":") -> {
                "[${rawHost.lowercase()}]"
            }
            rawHost.equals("localhost", ignoreCase = true) -> {
                "localhost"
            }
            else -> {
                if (rawHost.length > 253) return ServerUrlValidationResult.Invalid(ServerUrlError.InvalidHost)
                if (rawHost.startsWith(".") || rawHost.endsWith(".")) {
                    return ServerUrlValidationResult.Invalid(ServerUrlError.InvalidHost)
                }
                val labels = rawHost.split('.')
                if (labels.size < 2) return ServerUrlValidationResult.Invalid(ServerUrlError.InvalidHost)
                val labelRegex = Regex("^[a-zA-Z0-9]([a-zA-Z0-9-]*[a-zA-Z0-9])?$")
                for (label in labels) {
                    if (label.isEmpty() || label.length > 63 || !label.matches(labelRegex)) {
                        return ServerUrlValidationResult.Invalid(ServerUrlError.InvalidHost)
                    }
                }
                rawHost.lowercase()
            }
        }

        val portSuffix = if (port != -1) ":$port" else ""
        return ServerUrlValidationResult.Valid("${scheme.lowercase()}://$canonicalHost$portSuffix$canonicalPath")
    }

    private val _customServer = MutableStateFlow("")
    val customServerUrl: StateFlow<String> = _customServer.asStateFlow()

    /**
     * The default party server this build ships pointed at, from `LISTEN_TOGETHER_SERVER`
     * in `local.properties` or build environment.
     */
    val defaultServer: String = when (val res = parseAndNormalizeServerUrl(BuildConfig.LISTEN_TOGETHER_SERVER)) {
        is ServerUrlValidationResult.Valid -> res.normalizedUrl
        is ServerUrlValidationResult.Invalid -> error("Invalid BuildConfig.LISTEN_TOGETHER_SERVER: ${BuildConfig.LISTEN_TOGETHER_SERVER}")
    }

    /**
     * Where idle operations go when [defaultServer] is down: the original BitChord's official
     * server, which every build can reach. Blank when it already is the default.
     */
    val fallbackServer: String = PartyServers.ORIGINAL_OFFICIAL
        .takeUnless { it.equals(defaultServer, ignoreCase = true) }
        .orEmpty()

    /**
     * The dynamic server currently determined to be healthy and available for IDLE operations.
     * Probes custom server first if configured; falls back to [defaultServer] if custom is down.
     */
    private val _effectiveIdleServer = MutableStateFlow(defaultServer)
    fun effectiveIdleServerBase(): String = _effectiveIdleServer.value

    /**
     * The server idle operations should be on once everything is reachable: the one the
     * listener chose, or this build's own when none is chosen. Anything else is a fallback
     * that has to be left as soon as the preferred server answers again.
     */
    fun preferredIdleServer(): String = _customServer.value.ifBlank { defaultServer }

    private fun isOnFallbackServer(): Boolean = effectiveIdleServerBase() != preferredIdleServer()

    /**
     * Re-probes before an idle create or join when idle operations are on a fallback, so a
     * server that came back is used at once rather than after the next poll.
     */
    private suspend fun ensureIdleServerCurrent() {
        if (!isOnFallbackServer()) return
        resolveServerConnectionSerialized(showChecking = false)
    }

    /**
     * The server a party switch should target when the invite itself does not
     * name one.
     *
     * [customServer] is `""` when nobody has configured one — not the
     * default server's address — so a switch with no explicit target (a
     * typed code, entered while already live in a party) has to fall back to
     * whichever server idle joins already resolve to. Handed the raw empty
     * string instead, [switchPartyWithRecovery] treats it as a malformed
     * target and refuses the switch outright.
     */
    fun resolveSwitchTarget(
        inviteServer: String?,
        customServer: String,
        idleServer: String = effectiveIdleServerBase(),
    ): String = inviteServer ?: customServer.ifBlank { idleServer }

    /**
     * The actual server hosting the active party session. Non-null while [State.inParty] is true.
     * Immutable during the party session and never mutated by idle health checks.
     */
    @Volatile
    private var activePartyServerBase: String? = null
    fun activePartyServerBase(): String? = activePartyServerBase

    /** Whether idle operations are currently falling back to the default server. */
    val isUsingDefaultFallback: Boolean
        get() {
            val configured = _customServer.value
            return configured.isNotBlank() &&
                effectiveIdleServerBase() == defaultServer &&
                configured != defaultServer
        }

    /** Whether a party can be reached at all — a built-in or a custom address. */
    val hasServer: Boolean get() = effectiveIdleServerBase().isNotBlank()

    enum class Health { UNKNOWN, CHECKING, ONLINE, OFFLINE }

    data class ServerStatus(
        val health: Health = Health.UNKNOWN,
        val latencyMs: Long = 0,
        val isFallback: Boolean = false,
    )

    private val _serverConnectionState = MutableStateFlow<ServerConnectionState>(ServerConnectionState.Checking)
    val serverConnectionState: StateFlow<ServerConnectionState> = _serverConnectionState.asStateFlow()

    private val _serverStatus = MutableStateFlow(ServerStatus())
    val serverStatus: StateFlow<ServerStatus> = _serverStatus.asStateFlow()

    fun isEligibleForFallback(error: Throwable): Boolean = when (error) {
        is java.net.UnknownHostException,
        is java.net.ConnectException,
        is java.net.NoRouteToHostException,
        is java.net.PortUnreachableException,
        is java.net.SocketTimeoutException,
        is io.ktor.client.plugins.HttpRequestTimeoutException,
        is io.ktor.client.network.sockets.SocketTimeoutException,
        is io.ktor.client.network.sockets.ConnectTimeoutException -> true
        is PartyException -> (error.statusCode ?: 0) in 500..599
        else -> {
            val cause = error.cause
            if (cause != null && cause !== error && isEligibleForFallback(cause)) true
            else false
        }
    }

    const val CUSTOM_SERVER_TIMEOUT_MS = 6_000L
    const val DEFAULT_SERVER_TIMEOUT_MS = 30_000L

    private var isScreenActive: Boolean = false
    private var healthMonitorJob: Job? = null
    private var lastHealthProbeMs = 0L
    private val resolutionMutex = Mutex()
    private var activeResolutionJob: Job? = null
    private var resolutionGeneration = 0L

    fun setScreenActive(active: Boolean) {
        isScreenActive = active
        if (active && shouldProbeIdleNow(screenActive = true)) {
            refreshServerHealth(showChecking = false)
        }
    }

    /**
     * Whether the periodic idle health poll should be skipped.
     *
     * Pure so it can be unit-tested without Android. Issue #788: the old
     * monitor polled `/healthz` every 10s whenever the screen was open, even
     * on metered data with no party. The socket itself proves reachability
     * while live, and nothing reads the status row unless the screen is open.
     *
     * [onFallback] is the exception that keeps the app honest: while idle
     * operations sit on a fallback server, the preferred one must be noticed
     * when it returns, even with the screen closed. Metered and live-socket
     * rules still apply, so this never polls where the rules above forbid it.
     */
    internal fun shouldSkipIdleProbe(
        screenActive: Boolean,
        connectionLive: Boolean,
        inParty: Boolean,
        metered: Boolean?,
        onFallback: Boolean = false,
    ): Boolean {
        if (!screenActive && !onFallback) return true
        if (connectionLive) return true
        if (!inParty && metered == true) return true
        return false
    }

    private fun shouldProbeIdleNow(screenActive: Boolean): Boolean {
        val snapshot = _state.value
        return !shouldSkipIdleProbe(
            screenActive = screenActive,
            connectionLive = snapshot.connection == Connection.LIVE,
            inParty = snapshot.code != null,
            metered = runCatching { AppSettings.meteredConnection.value }.getOrNull(),
            onFallback = isOnFallbackServer(),
        )
    }

    private fun startHealthMonitor() {
        healthMonitorJob?.cancel()
        healthMonitorJob = scope.launch {
            while (isActive) {
                // Open screen: poll quickly. Closed screen: only a fallback needs
                // watching, and a slow check is enough to leave it.
                delay(if (isScreenActive) HEALTH_POLL_INTERVAL_MS else HEALTH_BACKGROUND_RECHECK_MS)
                // Nobody is looking at the status row unless the screen is open,
                // and every poll is a request to a server shared by every install.
                // A live party socket already proves the server is reachable.
                // Off-party polls are also skipped on metered connections (#788).
                if (shouldProbeIdleNow(screenActive = isScreenActive)) {
                    refreshServerHealth(showChecking = false)
                }
            }
        }
    }

    suspend fun resolveServerConnection(
        customServer: String,
        defaultServer: String,
        probeCustom: suspend () -> ProbeResult,
        probeDefault: suspend () -> ProbeResult,
        fallbackServer: String = "",
        probeFallback: suspend () -> ProbeResult = { ProbeResult(isOnline = false) },
    ): Pair<String, ServerConnectionState> {
        // The built-in servers in order: this build's own, then the original official one. Both
        // are "the default" to the listener, and neither address is ever shown.
        suspend fun builtIn(): Pair<String, ProbeResult> {
            val primary = probeDefault()
            if (primary.isOnline || fallbackServer.isBlank() || fallbackServer == defaultServer) {
                return defaultServer to primary
            }
            val secondary = probeFallback()
            return if (secondary.isOnline) fallbackServer to secondary else defaultServer to primary
        }

        val normCustom = when (val res = parseAndNormalizeServerUrl(customServer)) {
            is ServerUrlValidationResult.Valid -> res.normalizedUrl
            is ServerUrlValidationResult.Invalid -> ""
        }
        val hasCustom = normCustom.isNotBlank() && normCustom != defaultServer

        return if (hasCustom) {
            val customProbe = probeCustom()
            if (customProbe.isOnline) {
                normCustom to ServerConnectionState.CustomOnline(customProbe.latencyMs)
            } else {
                val (server, defaultProbe) = builtIn()
                if (defaultProbe.isOnline) {
                    // Invariant: CustomFallback latency is strictly the built-in server's latency
                    server to ServerConnectionState.CustomFallback(defaultProbe.latencyMs)
                } else {
                    defaultServer to ServerConnectionState.Offline
                }
            }
        } else {
            val (server, defaultProbe) = builtIn()
            if (defaultProbe.isOnline) {
                server to ServerConnectionState.DefaultOnline(defaultProbe.latencyMs)
            } else {
                defaultServer to ServerConnectionState.Offline
            }
        }
    }

    private suspend fun resolveServerConnectionSerialized(
        showChecking: Boolean = false,
        targetGeneration: Long? = null,
    ): ServerConnectionState {
        if (showChecking) {
            resolutionMutex.withLock {
                if (targetGeneration == null || targetGeneration == resolutionGeneration) {
                    _serverConnectionState.value = ServerConnectionState.Checking
                    _serverStatus.value = ServerStatus(Health.CHECKING)
                }
            }
        }

        val custom = _customServer.value
        val (effectiveServer, state) = resolveServerConnection(
            customServer = custom,
            defaultServer = defaultServer,
            probeCustom = { probeHealthWithLatency(custom, CUSTOM_SERVER_TIMEOUT_MS) },
            probeDefault = { probeHealthWithLatency(defaultServer, DEFAULT_SERVER_TIMEOUT_MS) },
            fallbackServer = fallbackServer,
            probeFallback = { probeHealthWithLatency(fallbackServer, DEFAULT_SERVER_TIMEOUT_MS) },
        )

        resolutionMutex.withLock {
            if (targetGeneration == null || targetGeneration == resolutionGeneration) {
                _effectiveIdleServer.value = effectiveServer
                _serverConnectionState.value = state
                _serverStatus.value = ServerStatus(
                    health = state.health,
                    latencyMs = state.latencyMs ?: 0L,
                    isFallback = state.isFallback,
                )
            }
        }
        return state
    }

    fun refreshServerHealth(showChecking: Boolean = false) {
        val now = clock.nowMs()
        if (!showChecking && now - lastHealthProbeMs < HEALTH_MIN_GAP_MS) return
        lastHealthProbeMs = now
        scope.launch {
            val (job, _) = resolutionMutex.withLock {
                activeResolutionJob?.cancel()
                val nextGen = ++resolutionGeneration
                val newJob = scope.async(start = CoroutineStart.LAZY) {
                    resolveServerConnectionSerialized(showChecking = showChecking, targetGeneration = nextGen)
                }
                activeResolutionJob = newJob
                Pair(newJob, nextGen)
            }
            job.start()
        }
    }

    suspend fun probeHealthWithLatency(serverUrl: String, timeoutMs: Long): ProbeResult {
        val raw = resolveHttpBase(serverUrl)
        if (raw.isBlank()) return ProbeResult(isOnline = false, latencyMs = 0L)
        val start = clock.nowMs()
        val isOnline = runCatching {
            val response = http.get("$raw/healthz") {
                timeout { requestTimeoutMillis = timeoutMs }
            }
            if (!response.status.isSuccess()) return@runCatching false
            val body = runCatching { response.bodyAsText() }.getOrDefault("")
            body.contains("\"ok\":true")
        }.getOrElse {
            Log.w(TAG, "health check failed for ${redact(raw)}: ${redact(it.message)}")
            false
        }
        val elapsed = clock.nowMs() - start
        return ProbeResult(isOnline = isOnline, latencyMs = if (isOnline) elapsed.coerceAtLeast(0L) else 0L)
    }

    data class HealthResolution(
        val resolvedServer: String,
        val health: Health,
        val isFallback: Boolean,
    )

    suspend fun computeHealthResolution(
        customServer: String,
        probeCustom: suspend () -> Boolean,
        probeDefault: suspend () -> Boolean,
    ): HealthResolution {
        val custom = normalizeServerBase(customServer)
        val hasCustom = custom.isNotBlank() && custom != defaultServer
        return if (hasCustom) {
            if (probeCustom()) {
                HealthResolution(resolvedServer = custom, health = Health.ONLINE, isFallback = false)
            } else if (probeDefault()) {
                HealthResolution(resolvedServer = defaultServer, health = Health.ONLINE, isFallback = true)
            } else {
                HealthResolution(resolvedServer = defaultServer, health = Health.OFFLINE, isFallback = false)
            }
        } else {
            if (probeDefault()) {
                HealthResolution(resolvedServer = defaultServer, health = Health.ONLINE, isFallback = false)
            } else {
                HealthResolution(resolvedServer = defaultServer, health = Health.OFFLINE, isFallback = false)
            }
        }
    }

    private lateinit var prefs: SharedPreferences
    private lateinit var appContext: Context
    private var token: String? = null

    /**
     * Keeps the party bearer token in the Keystore-backed store rather than in
     * plain preferences, migrating any copy left by an earlier build on first read.
     */
    private fun secretPrefs(): SharedPreferences =
        EncryptedPrefs.open(appContext, SECRET_PREFS, SECRET_PREFS_PLAIN)

    private fun readStoredToken(): String? {
        val legacy = prefs.getString(KEY_TOKEN, null)
        val store = runCatching { secretPrefs() }.getOrNull()
        if (legacy != null) {
            prefs.edit().remove(KEY_TOKEN).apply()
            store?.edit()?.putString(KEY_TOKEN, legacy)?.apply()
            return legacy
        }
        return store?.getString(KEY_TOKEN, null)
    }

    private fun writeStoredToken(value: String?) {
        val store = runCatching { secretPrefs() }.getOrNull() ?: return
        if (value == null) {
            store.edit().remove(KEY_TOKEN).apply()
        } else {
            store.edit().putString(KEY_TOKEN, value).apply()
        }
    }

    @Volatile
    private var session: DefaultClientWebSocketSession? = null
    private var socketJob: Job? = null

    fun init(context: Context) {
        appContext = context.applicationContext
        prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        _outputDelayMs.value = prefs.getLong(KEY_OUTPUT_DELAY, 0L).coerceIn(OUTPUT_DELAY_RANGE_MS)
        val rawSaved = prefs.getString(KEY_SERVER, null)?.trim().orEmpty()
        val normalizedSaved = when (val res = parseAndNormalizeServerUrl(rawSaved)) {
            is ServerUrlValidationResult.Valid -> res.normalizedUrl
            is ServerUrlValidationResult.Invalid -> ""
        }
        _customServer.value = normalizedSaved
        _effectiveIdleServer.value = if (normalizedSaved.isNotBlank()) {
            normalizedSaved
        } else {
            defaultServer
        }

        val code = prefs.getString(KEY_CODE, null)
        val saved = readStoredToken()
        val savedServer = prefs.getString(KEY_ACTIVE_SERVER, null)
        prefs.edit().remove(KEY_CODE).remove(KEY_ACTIVE_SERVER).apply()
        writeStoredToken(null)
        if (!code.isNullOrBlank() && !saved.isNullOrBlank()) {
            staleSeat = code to saved
            releaseStaleSlot(code, saved, savedServer)
        }

        val manager = context.getSystemService(ConnectivityManager::class.java)
        if (manager != null) {
            runCatching {
                manager.registerDefaultNetworkCallback(
                    object : ConnectivityManager.NetworkCallback() {
                        override fun onAvailable(network: Network) {
                            // A real network switch is worth one recheck, unless
                            // it would be skipped as idle anyway (#788).
                            if (shouldProbeIdleNow(screenActive = isScreenActive)) {
                                refreshServerHealth(showChecking = false)
                            }
                        }
                        override fun onLost(network: Network) {
                            _serverConnectionState.value = ServerConnectionState.Offline
                            _serverStatus.value = ServerStatus(Health.OFFLINE)
                        }
                        // onCapabilitiesChanged is deliberately not handled: it fires on
                        // every signal-strength change, and each one used to cost a
                        // /healthz request. onAvailable covers a real network switch.
                    }
                )
            }
        }

        startHealthMonitor()
        // One resolution per process so create/join targets the right server
        // (custom vs default fallback) without opening the screen first. The
        // periodic monitor above is what was draining in #788, not this.
        refreshServerHealth(showChecking = true)
    }

    /**
     * Hands a previous process's slot back, so the others see them leave now
     * rather than when the server's disconnect grace sweeps it.
     */
    private fun releaseStaleSlotOnServer(serverBase: String, code: String, held: String) {
        if (serverBase.isBlank() || code.isBlank() || held.isBlank()) return
        scope.launch {
            runCatching {
                http.post("$serverBase/api/parties/$code/leave") {
                    header("Authorization", "Bearer $held")
                }
            }.onSuccess { response ->
                if (response.status.isSuccess() && staleSeat == (code to held)) staleSeat = null
            }.onFailure { failure ->
                Log.i(TAG, "stale party slot left to the server's grace: ${redact(failure.message)}")
            }
        }
    }

    /**
     * The seat an earlier run left behind, kept in memory until it is released. If handing it
     * back fails, the server still holds that membership for its grace period, and joining the
     * same party again is a rejoin that has to present this token.
     */
    @Volatile
    private var staleSeat: Pair<String, String>? = null

    /**
     * The token of a membership this device holds in [code]: the live one first, then one an
     * earlier run left behind. The live token is read before storage because where the Keystore
     * is unusable it is never persisted, and a rejoin without it would be refused.
     */
    private fun heldTokenFor(code: String): String? {
        if (_state.value.code == code) token?.takeIf { it.isNotBlank() }?.let { return it }
        return staleSeat?.takeIf { it.first == code }?.second
    }

    private fun releaseStaleSlot(code: String, held: String, savedServer: String? = null) {
        val server = savedServer?.takeIf(String::isNotBlank)
            ?: activePartyServerBase
            ?: resolveHttpBase(effectiveIdleServerBase())
        releaseStaleSlotOnServer(server, code, held)
    }

    /** Points this install at another server, or back at the default one if blank. */
    suspend fun setCustomServerUrl(normalizedUrl: String): ServerConnectionState {
        require(parseAndNormalizeServerUrl(normalizedUrl) == ServerUrlValidationResult.Valid(normalizedUrl)) {
            "setCustomServerUrl accepts only canonical URLs produced by parseAndNormalizeServerUrl"
        }

        prefs.edit().putString(KEY_SERVER, normalizedUrl).apply()
        _customServer.value = normalizedUrl

        val (job, _) = resolutionMutex.withLock {
            activeResolutionJob?.cancel()
            val nextGen = ++resolutionGeneration
            val newJob = scope.async(start = CoroutineStart.LAZY) {
                resolveServerConnectionSerialized(showChecking = true, targetGeneration = nextGen)
            }
            activeResolutionJob = newJob
            Pair(newJob, nextGen)
        }
        job.start()
        return job.await()
    }

    fun nickname(): String {
        val configured = com.music.bitchord.data.settings.AppSettings.userName.value.takeIf { it.isNotBlank() }
        if (configured != null) return configured
        return if (this::prefs.isInitialized) prefs.getString(KEY_NICKNAME, null).orEmpty() else ""
    }

    fun setNickname(value: String) {
        val trimmed = value.trim().take(80)
        if (this::prefs.isInitialized) {
            prefs.edit().putString(KEY_NICKNAME, trimmed).apply()
        }
        if (com.music.bitchord.data.settings.AppSettings.userName.value != trimmed) {
            com.music.bitchord.data.settings.AppSettings.userName.value = trimmed
        }
    }

    /**
     * Opens the socket for a membership that was restored from storage.
     */
    fun ensureConnected() {
        if (_state.value.code == null || token == null) return
        if (socketJob?.isActive == true) return
        connect()
    }

    // ------------------------------------------------------------ joining --

    suspend fun createParty(nickname: String = nickname(), maxMembers: Int = 5): Result<String> = switchMutex.withLock {
        ensureIdleServerCurrent()
        val primary = effectiveIdleServerBase()
        val primaryNormalized = resolveHttpBase(primary)
        val attempt = runCatching {
            doCreateOnServer(primaryNormalized, nickname, maxMembers)
        }

        if (attempt.isSuccess) {
            return@withLock Result.success(attempt.getOrThrow())
        }

        val failure = attempt.exceptionOrNull() ?: return@withLock Result.failure(IllegalStateException("Unknown create failure"))

        if (normalizeServerBase(primary) != defaultServer && isEligibleForFallback(failure)) {
            Log.w(TAG, "createParty failed on custom server, falling back to default: ${redact(failure.message)}")
            val fallbackNormalized = resolveHttpBase(defaultServer)
            val fallbackAttempt = runCatching {
                doCreateOnServer(fallbackNormalized, nickname, maxMembers)
            }
            if (fallbackAttempt.isSuccess) {
                return@withLock Result.success(fallbackAttempt.getOrThrow())
            }
            val fallbackFailure = fallbackAttempt.exceptionOrNull() ?: failure
            _state.update { it.copy(error = fallbackFailure.displayMessage()) }
            return@withLock Result.failure(fallbackFailure)
        }

        _state.update { it.copy(error = failure.displayMessage()) }
        Result.failure(failure)
    }

    private suspend fun doCreateOnServer(serverBase: String, nickname: String, maxMembers: Int): String {
        val who = identity(nickname) ?: throw PartyException("not_signed_in", "Sign in to listen together.")
        if (serverBase.isBlank()) throw PartyException("no_server", "Set the party server address first.")
        val membership = post(
            "$serverBase/api/parties",
            JoinRequest(
                who.on(serverBase).userId, who.on(serverBase).deviceId, who.name, who.avatar, maxMembers,
                autoplayEnabled = AppSettings.autoplay.value,
                accountProof = proofForJoin(serverBase),
                deviceName = deviceName(),
            ),
        )

        withContext(NonCancellable) {
            _listenHere.value = true
            _soloLocal.value = false
            activePartyServerBase = serverBase
            token = membership.token
            prefs.edit()
                .putString(KEY_CODE, membership.code)
                .putString(KEY_ACTIVE_SERVER, activePartyServerBase)
                .apply()
            writeStoredToken(membership.token)
            clock.reset()
            _state.value = State(
                code = membership.code,
                you = membership.you,
                members = membership.party.members,
                maxMembers = membership.party.maxMembers,
                playback = membership.party.playback,
                queue = membership.party.queue,
                connection = Connection.CONNECTING,
            )
        }
        connect()
        return membership.code
    }

    /**
     * Joins a party from the currently active server.
     *
     * Architectural contract:
     * - Precondition: IDLE only.
     * - Used by manual party-code entry.
     * - Performs a direct Idle -> Live transition.
     *
     * Do not merge this with [switchPartyWithRecovery]. Deep-link invites
     * require target-first transactional semantics and recovery guarantees
     * that are intentionally not part of this API.
     */
    suspend fun joinParty(code: String, nickname: String = nickname()): Result<String> = switchMutex.withLock {
        ensureIdleServerCurrent()
        val targetServer = resolveHttpBase(effectiveIdleServerBase())
        runCatching {
            doJoinOnServer(targetServer, code, nickname)
        }.onFailure { failure ->
            Log.w(TAG, "could not enter a party: ${redact(failure.message)}")
            _state.update { it.copy(error = failure.displayMessage()) }
        }
    }

    private suspend fun doJoinOnServer(serverBase: String, code: String, nickname: String): String {
        val who = identity(nickname) ?: throw PartyException("not_signed_in", "Sign in to listen together.")
        if (serverBase.isBlank()) throw PartyException("no_server", "Set the party server address first.")
        val cleaned = code.filter { it.isLetterOrDigit() }.uppercase()
        if (cleaned.length != CODE_LENGTH) {
            throw PartyException("bad_code", "A party code is six letters or digits.")
        }
        refuseIfRecentlyKicked(cleaned)
        refuseIfOnMyOtherDevice(cleaned)
        val membership = post(
            "$serverBase/api/parties/$cleaned/join",
            JoinRequest(
                who.on(serverBase).userId, who.on(serverBase).deviceId, who.name, who.avatar,
                accountProof = proofForJoin(serverBase), deviceName = deviceName(),
            ),
            heldTokenFor(cleaned),
        )

        withContext(NonCancellable) {
            _soloLocal.value = false
            activePartyServerBase = serverBase
            token = membership.token
            prefs.edit()
                .putString(KEY_CODE, membership.code)
                .putString(KEY_ACTIVE_SERVER, activePartyServerBase)
                .apply()
            writeStoredToken(membership.token)
            clock.reset()
            _state.value = State(
                code = membership.code,
                you = membership.you,
                members = membership.party.members,
                maxMembers = membership.party.maxMembers,
                playback = membership.party.playback,
                queue = membership.party.queue,
                connection = Connection.CONNECTING,
            )
        }
        connect()
        return membership.code
    }

    /**
     * Transactionally transitions to an invite target.
     *
     * Architectural contract:
     *
     * Before successful target `/join`, this method must not mutate the current
     * party membership, current token, or persisted server preference.
     *
     * Phase 1 — Target join (cancellable):
     * - Target /join is attempted before mutating the current party or
     *   persisted server preference.
     * - If the target fails, the current party remains untouched.
     *
     * Phase 2 — Local commit (NonCancellable):
     * - Begins only after the target join succeeds.
     * - Commits the target server/token and local CONNECTING state.
     * - Dispatches old-party cleanup asynchronously.
     * - Target WebSocket establishment occurs outside the commit boundary.
     *
     * This API is intentionally separate from [joinParty]. It is the
     * deep-link transition state machine and may begin from either IDLE
     * or LIVE. It strictly contacts [targetCustomServer] and NEVER queries
     * or triggers idle fallback.
     */
    suspend fun switchPartyWithRecovery(
        targetCustomServer: String,
        targetCode: String,
        nickname: String = nickname(),
    ): SwitchPartyResult = switchMutex.withLock {
        withContext(Dispatchers.IO) {
            val who = identity(nickname)
                ?: return@withContext if (_state.value.inParty) {
                    SwitchPartyResult.TargetFailedRecovered(_state.value.code.orEmpty(), "Sign in to listen together.")
                } else {
                    SwitchPartyResult.TargetFailedNoParty("Sign in to listen together.")
                }

            val normTarget = when (val res = parseAndNormalizeServerUrl(targetCustomServer)) {
                is ServerUrlValidationResult.Valid -> res.normalizedUrl
                is ServerUrlValidationResult.Invalid -> return@withContext if (_state.value.inParty) {
                    SwitchPartyResult.TargetFailedRecovered(_state.value.code.orEmpty(), "Target server address is invalid.")
                } else {
                    SwitchPartyResult.TargetFailedNoParty("Target server address is invalid.")
                }
            }

            val targetBase = resolveHttpBase(normTarget)
            if (targetBase.isBlank()) {
                return@withContext if (_state.value.inParty) {
                    SwitchPartyResult.TargetFailedRecovered(_state.value.code.orEmpty(), "Target server address is invalid or missing.")
                } else {
                    SwitchPartyResult.TargetFailedNoParty("Target server address is invalid or missing.")
                }
            }

            val cleanedTargetCode = targetCode.filter { it.isLetterOrDigit() }.uppercase()
            if (cleanedTargetCode.length != CODE_LENGTH) {
                return@withContext if (_state.value.inParty) {
                    SwitchPartyResult.TargetFailedRecovered(_state.value.code.orEmpty(), "A party code is six letters or digits.")
                } else {
                    SwitchPartyResult.TargetFailedNoParty("A party code is six letters or digits.")
                }
            }

            if (recentKicks().containsKey(cleanedTargetCode)) {
                val refusal = "Couldn’t let you in — you’ve recently been kicked out of this party."
                return@withContext if (_state.value.inParty) {
                    SwitchPartyResult.TargetFailedRecovered(_state.value.code.orEmpty(), refusal)
                } else {
                    SwitchPartyResult.TargetFailedNoParty(refusal)
                }
            }

            val oldServerBase = activePartyServerBase ?: resolveHttpBase(_customServer.value)
            val oldCode = _state.value.code
            val oldToken = token

            // Step 1: Join Target First while old party stays connected & playing
            val targetJoinResult = runCatching {
                post(
                    "$targetBase/api/parties/$cleanedTargetCode/join",
                    JoinRequest(
                        who.on(targetBase).userId, who.on(targetBase).deviceId, who.name, who.avatar,
                        accountProof = proofForJoin(targetBase), deviceName = deviceName(),
                    ),
                    heldTokenFor(cleanedTargetCode),
                )
            }

            val membership = targetJoinResult.getOrElse { failure ->
                Log.w(TAG, "failed to join target party: ${redact(failure.message)}")
                val errorMsg = failure.displayMessage()
                return@withContext if (oldCode != null) {
                    SwitchPartyResult.TargetFailedRecovered(oldCode, errorMsg)
                } else {
                    SwitchPartyResult.TargetFailedNoParty(errorMsg)
                }
            }

            // Step 2: Target join succeeded! Commit switch & leave old party inside NonCancellable
            withContext(NonCancellable) {
                // Asynchronously release old party slot on old server
                if (!oldCode.isNullOrBlank() && !oldToken.isNullOrBlank() &&
                    (oldServerBase != targetBase || !oldCode.equals(membership.code, ignoreCase = true))
                ) {
                    releaseStaleSlotOnServer(oldServerBase, oldCode, oldToken)
                }

                // Stop old socket
                socketJob?.cancel()
                socketJob = null
                session = null

                // Commit active party server authority
                activePartyServerBase = targetBase

                // The user's own server setting is deliberately left alone: joining a
                // friend's party on another server is a visit, not a move. The party's
                // server lives in activePartyServerBase (and KEY_ACTIVE_SERVER) only.

                // Commit new party session
                token = membership.token
                prefs.edit()
                    .putString(KEY_CODE, membership.code)
                    .putString(KEY_ACTIVE_SERVER, activePartyServerBase)
                    .apply()
                writeStoredToken(membership.token)
                clock.reset()
                _state.value = State(
                    code = membership.code,
                    you = membership.you,
                    members = membership.party.members,
                    maxMembers = membership.party.maxMembers,
                    playback = membership.party.playback,
                    queue = membership.party.queue,
                    connection = Connection.CONNECTING,
                )
            }

            // Outside NonCancellable: establish socket connection
            connect()

            SwitchPartyResult.Success(membership.code)
        }
    }

    /**
     * Give up this device's slot. The party carries on without it.
     *
     * [reason], when given, is left on the screen afterwards: a party that ended under this
     * device, or a seat it could not get back, should not just vanish without a word.
     */
    suspend fun leaveParty(reason: String? = null) = switchMutex.withLock {
        withContext(Dispatchers.IO) {
            val code = _state.value.code
            val held = token
            val currentServer = activePartyServerBase ?: resolveHttpBase(effectiveIdleServerBase())
            socketJob?.cancel()
            socketJob = null
            session = null
            clock.reset()
            token = null
            activePartyServerBase = null
            _listenHere.value = true
            _soloLocal.value = false
            prefs.edit().remove(KEY_CODE).remove(KEY_ACTIVE_SERVER).apply()
            writeStoredToken(null)
            _state.value = State(error = reason)
            synchronized(intents) { intents.clear() }
            if (code != null && held != null) {
                releaseStaleSlotOnServer(currentServer, code, held)
            }
        }
    }

    // ------------------------------------------------------------ controls --
    //
    // Any member may send any of these, unless the host has taken control of
    // the party — see [State.controlsLocked] and [setHostOnlyControl]. The
    // server enforces that independently of anything the app does, so a control
    // sent anyway comes back refused rather than quietly obeyed.

    fun play(positionMs: Long? = null) {
        synchronized(intents) { intents.expectPress(true) }
        playbackControl(controlFrame("play") { positionMs?.let { put("positionMs", it) } })
    }

    fun pause(positionMs: Long? = null) {
        synchronized(intents) { intents.expectPress(false) }
        playbackControl(controlFrame("pause") { positionMs?.let { put("positionMs", it) } })
    }

    fun seek(positionMs: Long) {
        synchronized(intents) { intents.expectSeek(positionMs, _state.value.playback.track?.videoId) }
        playbackControl(controlFrame("seek") { put("positionMs", positionMs) })
    }

    fun next() = step(1, "next")

    fun previous() = step(-1, "previous")

    /**
     * Sent as the step it is, so the server resolves it against the queue it holds; repeated, if it
     * ever has to be, as the track it leads to — a second "next" for one the party did apply after
     * all would skip twice. Two quick presses lead on from where the first is heading.
     */
    private fun step(delta: Int, action: String) {
        val party = _state.value
        val target = synchronized(intents) {
            partyStepTarget(party.queue, party.playback, intents.skippingTo, delta)
                .also { intents.expectTrack(it?.videoId) }
        }
        playbackControl(controlFrame(action) {}, resendAs = target?.let { setTrackFrame(it, 0L, true) })
    }

    fun setTrack(track: PartyTrack, positionMs: Long = 0, isPlaying: Boolean = true) {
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
        put("queue", json.encodeToJsonElement(kotlinx.serialization.builtins.ListSerializer(PartyTrack.serializer()), queue))
        put("queueIndex", index)
    }

    fun queueAdd(tracks: List<PartyTrack>, playNext: Boolean = false) = control("queueAdd") {
        put("tracks", json.encodeToJsonElement(kotlinx.serialization.builtins.ListSerializer(PartyTrack.serializer()), tracks))
        put("playNext", playNext)
    }

    fun queueRemove(videoId: String) = control("queueRemove") {
        put("videoId", videoId)
    }

    fun queueClear() = control("queueClear") {}

    fun queueMove(fromIndex: Int, toIndex: Int, videoId: String? = null) = control("queueMove") {
        put("fromIndex", fromIndex)
        put("toIndex", toIndex)
        if (videoId != null) put("videoId", videoId)
    }

    fun setMaxMembers(value: Int) = control("setMaxMembers") { put("maxMembers", value) }

    fun kick(memberId: String) = control("kick") { put("memberId", memberId) }

    fun setAutoplay(enabled: Boolean) = control("setAutoplay") { put("enabled", enabled) }

    /** Host only, and refused by the server from anybody else. @see State.controlsLocked */
    fun setHostOnlyControl(enabled: Boolean) =
        control("setHostOnlyControl") { put("enabled", enabled) }

    // ------------------------------------------------------ where it plays --

    private val _listenHere = MutableStateFlow(true)

    /**
     * Whether sound comes out of this device. False follows the party and can control it while the
     * music plays from somewhere else, such as the host's speakers: nothing is loaded or played
     * here and nothing this player does is published.
     *
     * Kept in memory only, on purpose: it describes this party, and every new one starts aloud.
     */
    val listenHere: StateFlow<Boolean> = _listenHere.asStateFlow()

    private val _soloLocal = MutableStateFlow(false)

    /**
     * Whether the listener stepped out of the party's audio to play their own music locally on
     * this device while staying connected to the party so they can return to it from the devices
     * list at any time.
     */
    val soloLocal: StateFlow<Boolean> = _soloLocal.asStateFlow()

    /** Whether the local player is currently driven by a party (connected and not in solo mode). */
    fun inPartyPlayback(): Boolean = _state.value.inParty && !_soloLocal.value

    /** Whether host-only control currently locks this device's local playback. */
    fun isControlsLocked(): Boolean = _state.value.controlsLocked && !_soloLocal.value

    /**
     * Whether a party is what this device's player follows right now. While it is, the party
     * reconciles the player against its own state many times a second, so another of the person's
     * devices handing it music or taking its sound would be undone at once.
     */
    fun partyOwnsPlayer(): Boolean = _state.value.inParty && _listenHere.value && !_soloLocal.value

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
        if (response.status.isSuccess()) {
            val body = response.bodyAsText()
            limitCache[server] = PartyServers.parseMaxUpcoming(body)
            PartyServers.parseFeatures(body)
        } else {
            limitCache[server] = PartyServers.ORIGINAL_MAX_UPCOMING
            emptySet()
        }
    }.getOrNull()

    private val limitCache = java.util.concurrent.ConcurrentHashMap<String, Int>()

    /**
     * How many upcoming songs the current party's server keeps. The original's 25 until the server
     * has said otherwise, so an unread answer never makes this device publish more than it will take.
     */
    fun maxUpcomingQueue(): Int {
        val server = activePartyServerBase ?: return PartyServers.ORIGINAL_MAX_UPCOMING
        limitCache[server]?.let { return it }
        // Not read yet: carry on with the safe figure and learn it for next time.
        scope.launch { serverFeatures(server) }
        return PartyServers.ORIGINAL_MAX_UPCOMING
    }

    /** What to tell the server so this device's devices are one person; null when it cannot be had. */
    private suspend fun proofForJoin(serverBase: String): String? =
        runCatching { accountProof(DeviceGroup.ProofUse.PARTY, serverBase) }.getOrNull()

    /**
     * Chooses whether sound plays on this device. The choice always applies here; it is only
     * *announced* to the party (the speaker icon beside the name) on a server that understands it.
     */
    fun setListenHere(enabled: Boolean) {
        if (enabled) _soloLocal.value = false
        _listenHere.value = enabled
        announceListening()
    }

    /**
     * Switches between playing personal music solo on this device and returning to the party's
     * synced audio without disconnecting from the party.
     */
    fun setSoloLocal(enabled: Boolean) {
        if (_soloLocal.value == enabled && (!enabled || !_listenHere.value)) return
        _soloLocal.value = enabled
        _listenHere.value = !enabled
        announceListening()
    }

    /**
     * Adds what the listener queued to the device that is playing, when this one is only a remote
     * for it. True means it was handled and the caller must not touch the local queue.
     */
    fun routeEnqueue(tracks: List<PartyTrack>, playNext: Boolean): Boolean {
        val party = _state.value
        if (!party.inParty || _listenHere.value) return false
        if (!party.controlsLocked && tracks.isNotEmpty()) queueAdd(tracks, playNext)
        return true
    }

    /**
     * Sends what the listener just picked to the device that is playing, when this one is only a
     * remote for it. True means it was handled and the caller must not start the local player.
     */
    fun routeToParty(tracks: List<PartyTrack>, index: Int): Boolean {
        val party = _state.value
        if (!party.inParty || _listenHere.value) return false
        // Locked out by the host: nothing to send, and starting it here would play it aloud.
        if (party.controlsLocked || tracks.isEmpty()) return true
        val at = index.coerceIn(tracks.indices)
        // The queue first, then the track pointing into it, so nobody holds an index into a list
        // they have not been given.
        setQueue(tracks, at)
        setTrack(tracks[at], 0L, true)
        return true
    }

    private fun announceListening() {
        val server = activePartyServerBase ?: return
        if (!_state.value.inParty) return
        scope.launch {
            if (PartyServers.FEATURE_LISTENING_MODE in serverFeatures(server)) {
                control("setListening") { put("enabled", _listenHere.value) }
            }
        }
    }

    private fun control(action: String, body: kotlinx.serialization.json.JsonObjectBuilder.() -> Unit) {
        send(controlFrame(action, body))
    }

    private fun controlFrame(action: String, body: kotlinx.serialization.json.JsonObjectBuilder.() -> Unit) =
        buildJsonObject {
            put("type", "control")
            put("action", action)
            // Kept by a repeat of this frame (see [sendAgain]), so a server that already applied it
            // does not apply it twice. See [PartyProtocol.newRequestId].
            put("requestId", PartyProtocol.newRequestId())
            body()
        }

    // ------------------------------------------------- what was asked, held --

    /**
     * The playback controls this device sent and the party has not yet applied, and what they ask
     * for. Kept until the echo; sent again once if it never comes, or when a dropped socket is back;
     * shown on a device that only follows the party until then. See [PartyIntents].
     */
    private var recheckJob: Job? = null

    /** A playback control: held until the party applies it. See [intents]. */
    private fun playbackControl(frame: JsonObject, resendAs: JsonObject? = frame) {
        synchronized(intents) { intents.sent(resendAs, _state.value.playback.seq) }
        send(frame)
        recheckJob?.cancel()
        recheckJob = scope.launch {
            delay(com.music.bitchord.data.listentogether.account.SeekIntent.RESEND_MS + 50L)
            sendAgain(synchronized(intents) { intents.dueAgain() })
        }
    }

    /**
     * Sends held controls once more. A seek in a playing party goes to where it has got to since,
     * so a repeat does not throw everybody back to the moment of the press.
     */
    private fun sendAgain(controls: List<Pair<JsonObject, Long>>) {
        if (controls.isEmpty()) return
        val playing = shownPlaying()
        Log.i(TAG, "party has not applied ${controls.size} control(s); sending again")
        for ((frame, ageMs) in controls) {
            val position = frame["positionMs"]?.jsonPrimitive?.content?.toLongOrNull()
            val again = if (frame["action"]?.jsonPrimitive?.content == "seek" && playing && position != null) {
                JsonObject(frame + ("positionMs" to kotlinx.serialization.json.JsonPrimitive(position + ageMs)))
            } else {
                frame
            }
            send(again)
        }
    }

    /** The party's state arrived: let go of what it shows applied, and of what it agrees with. */
    private fun noteApplied(playback: PartyPlayback) {
        synchronized(intents) {
            intents.answeredUpTo(playback.seq)
            intents.onPlayback(playback.track?.videoId, partyPositionMs(), playback.isPlaying)
        }
    }

    /**
     * Whether the party is playing, as a device that only follows it should show it: what this
     * device asked for until the party has done it, then the party's own state.
     */
    fun shownPlaying(): Boolean =
        synchronized(intents) { intents.shownPlaying(_state.value.playback.isPlaying) }

    /** The party's playhead as such a device should show it; see [shownPlaying]. */
    fun shownPositionMs(): Long? = synchronized(intents) {
        intents.shownPositionMs(partyPositionMs(), _state.value.playback.isPlaying)
    }

    /** The party's track as such a device should show it, the one a skip is heading to included. */
    fun shownTrack(): PartyTrack? {
        val party = _state.value
        val id = synchronized(intents) { intents.shownTrackId(party.playback.track?.videoId) }
        if (id == null || id == party.playback.track?.videoId) return party.playback.track
        return party.queue.items.firstOrNull { it.videoId == id } ?: party.playback.track
    }

    private fun send(frame: JsonObject) {
        val live = session ?: return
        scope.launch {
            runCatching { live.send(Frame.Text(frame.toString())) }
                .onFailure { Log.w(TAG, "control not sent: ${redact(it.message)}") }
        }
    }

    /**
     * A resume this device has accepted but is not allowed to perform yet.
     *
     * In a party a local `play()` is withheld and performed later, on the
     * instant the server schedules for everyone — see `PartySync.shouldDeferPlay`.
     * Nothing about the player moves during that wait, so a play button reading
     * `isPlaying` sat on "play" and then snapped to "pause" once the echo landed,
     * which reads as a glitch rather than as the deliberate wait it is.
     *
     * Written only by `PartySync`, which owns the wait; held here because the
     * player screen is the only thing that needs to see it and the playback
     * service is not something the UI can reach.
     */
    private val _awaitingStart = MutableStateFlow(false)
    val awaitingStart: StateFlow<Boolean> = _awaitingStart.asStateFlow()

    /** @see awaitingStart */
    fun setAwaitingStart(value: Boolean) {
        _awaitingStart.value = value
    }

    /**
     * How much later than its player says this device's sound reaches the ear.
     *
     * The player's position is the frame at the output as Android reports it, and on most outputs
     * that is the whole story. Some add delay nobody reports — a Bluetooth speaker without delay
     * reporting, a TV or receiver on the far end of a cable — and in a party that device is then
     * heard late by exactly that much, however well everything else lines up. The listener sets it
     * by ear, and the party plays this device that far ahead.
     */
    private val _outputDelayMs = MutableStateFlow(0L)
    val outputDelayMs: StateFlow<Long> = _outputDelayMs.asStateFlow()

    fun setOutputDelayMs(value: Long) {
        val clamped = value.coerceIn(OUTPUT_DELAY_RANGE_MS)
        _outputDelayMs.value = clamped
        if (this::prefs.isInitialized) prefs.edit().putLong(KEY_OUTPUT_DELAY, clamped).apply()
    }

    /**
     * How far this device's sound is from the party's playhead, as last measured, or null when it is
     * not being followed here. Written by `PartySync`, shown on the party screen.
     */
    private val _syncErrorMs = MutableStateFlow<Long?>(null)
    val syncErrorMs: StateFlow<Long?> = _syncErrorMs.asStateFlow()

    fun setSyncErrorMs(value: Long?) {
        if (_syncErrorMs.value != value) _syncErrorMs.value = value
    }

    /**
     * What a seek and a start have been measured to cost on this device, kept for the next party:
     * `PartySync` aims its jumps ahead by them. Null before anything has been learned.
     */
    fun savedJumpLeads(): Pair<Long, Long>? {
        if (!this::prefs.isInitialized || !prefs.contains(KEY_SEEK_LEAD)) return null
        return prefs.getLong(KEY_SEEK_LEAD, 0L) to prefs.getLong(KEY_START_LEAD, 0L)
    }

    fun saveJumpLeads(seekLeadMs: Long, startLeadMs: Long) {
        if (!this::prefs.isInitialized) return
        prefs.edit().putLong(KEY_SEEK_LEAD, seekLeadMs).putLong(KEY_START_LEAD, startLeadMs).apply()
    }

    /**
     * How long the server holds a playing control before it takes effect, as last seen: the time
     * between it receiving the control and the start it schedules. 350 ms on the stock server.
     */
    @Volatile
    private var startLeadMs = DEFAULT_START_LEAD_MS

    /**
     * Reads the server's lead off a control as it arrives: its start is still this far ahead, and it
     * has been half a round trip since the server set it.
     */
    private fun noteStartLead(playback: PartyPlayback) {
        if (!playback.isPlaying) return
        val now = clock.serverNowMs() ?: return
        val ahead = playback.anchorMs - now
        if (ahead <= 0) return
        startLeadMs = (ahead + clock.roundTripMs / 2).coerceIn(0L, MAX_START_LEAD_MS)
    }

    /**
     * How far a control sent now from a player that is already sounding lands behind that player.
     *
     * The server takes such a control as "this position, starting a lead from now", and it gets
     * there half a round trip after it leaves. The sender's player does not wait for either: it is
     * playing, and by the scheduled start it is that much further on — so the party, everybody else
     * on it, would begin exactly that far behind the device that sent the control, and the device
     * would have to be pulled back to them. That is what every track change at the end of a song
     * did, because the device whose queue moved on is the one sending it. Adding this to the
     * position sent puts the party where the sender will be.
     */
    fun controlLeadMs(): Long = startLeadMs + clock.roundTripMs / 2

    // --------------------------------------------------------- the playhead --

    /**
     * Where this device should be in the current track, right now.
     *
     * The one number the player layer will need, and the reason the rest of
     * this class exists. Null when there is no party, or nothing playing in it.
     *
     * Before the first pong lands there is no offset to convert with, and this
     * falls back to the server's own reading at the moment it sent the frame —
     * which is right to within the age of that frame, and wrong by exactly the
     * amount the clock sync exists to remove. So it is a starting point, not a
     * thing to seek to: wait for [State.clockSynced] before acting on it.
     */
    fun partyPositionMs(): Long? {
        val playback = _state.value.playback
        val track = playback.track ?: return null
        if (!playback.isPlaying) return playback.positionMs
        val serverNow = clock.serverNowMs() ?: return playback.effectivePositionMs
        val elapsed = (serverNow - playback.anchorMs).coerceAtLeast(0)
        val position = playback.positionMs + elapsed
        val duration = track.durationMs
        return if (duration != null) minOf(position, duration) else position
    }

    /**
     * How far in the future the party's next resume is scheduled, or 0 if it is
     * already under way. The player layer waits this out rather than starting
     * early and seeking.
     */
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

    /**
     * Connect, pump frames until the connection goes away for any reason, back
     * off, go round again.
     *
     * The loop is the design, not error handling bolted onto one. A socket held
     * by a backgrounded music app will be dropped repeatedly over a listening
     * session — the radio sleeping, a Wi-Fi handover, a captive portal, the
     * server's free instance spinning down — and every one of those has to heal
     * without anyone reopening the app.
     */
    private suspend fun runSocketLoop() {
        var backoffMs = 1_000L
        var failedConnects = 0
        while (currentScopeActive()) {
            val code = _state.value.code ?: return
            val held = token ?: return
            var opened = false
            try {
                _state.update { it.copy(connection = Connection.CONNECTING) }
                http.webSocket(
                    urlString = "${wsBase()}/ws/parties/$code",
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
                Log.w(TAG, "party socket dropped: ${redact(failure.message)}")
            } finally {
                session = null
            }
            if (!currentScopeActive()) return
            // A socket that keeps failing to open may be a party that is gone, on a server that
            // says so only with a bare handshake status. Asked plainly, it answers. See
            // [PartyProtocol.endingForCheck].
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
            // The clock is not carried across a gap. Whatever the offset was
            // before the socket died, the only honest thing to say afterwards is
            // that it has not been measured since.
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

    /** When this device last took its seat back; see [rejoinOrLeave]. */
    @Volatile
    private var lastRejoinAtMs = 0L
    private val rejoining = java.util.concurrent.atomic.AtomicBoolean(false)

    /**
     * The server no longer knows this device's token: its seat lapsed while it was away. Joining
     * again with the same device gets a seat back when there is room (and the host has not removed
     * it), and the person stays in the party they never chose to leave. Otherwise, or when a rejoin
     * just happened and did not hold, the party is left with the reason.
     */
    private suspend fun rejoinOrLeave() {
        if (!rejoining.compareAndSet(false, true)) return
        try {
            val now = SystemClock.elapsedRealtime()
            val failure: Throwable? = if (now - lastRejoinAtMs < REJOIN_MIN_GAP_MS && lastRejoinAtMs != 0L) {
                PartyException("bad_token", PartyProtocol.SEAT_LOST)
            } else {
                lastRejoinAtMs = now
                switchMutex.withLock { runCatching { rejoinCurrentParty() }.exceptionOrNull() }
            }
            when {
                failure == null -> Unit
                // No answer at all (the network went again): that says nothing about the seat.
                // Back to reconnecting, and the next refusal tries again.
                failure !is PartyException -> {
                    Log.w(TAG, "seat not taken back yet: ${redact(failure.message)}")
                    lastRejoinAtMs = 0L
                    connect()
                }
                else -> {
                    Log.w(TAG, "could not take the party seat back: ${redact(failure.message)}")
                    // Removed by the host while away: shut the door here too, as a kick does.
                    if (failure.code == "removed") _state.value.code?.let(::recordKick)
                    leaveParty(failure.message?.takeIf { it.isNotBlank() } ?: PartyProtocol.SEAT_LOST)
                }
            }
        } finally {
            rejoining.set(false)
        }
    }

    /** The join half of [rejoinOrLeave]. The caller holds [switchMutex]. */
    private suspend fun rejoinCurrentParty() {
        val code = _state.value.code ?: return
        val server = activePartyServerBase ?: throw PartyException("no_server", PartyProtocol.SEAT_LOST)
        val who = identity() ?: throw PartyException("not_signed_in", "Sign in to listen together.")
        socketJob?.cancel()
        socketJob = null
        session = null
        val membership = post(
            "$server/api/parties/$code/join",
            JoinRequest(
                who.on(server).userId, who.on(server).deviceId, who.name, who.avatar,
                accountProof = proofForJoin(server), deviceName = deviceName(),
            ),
            heldTokenFor(code),
        )
        withContext(NonCancellable) {
            token = membership.token
            writeStoredToken(membership.token)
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
        }
        Log.i(TAG, "took the party seat back after it lapsed")
        connect()
    }

    private suspend fun currentScopeActive(): Boolean =
        kotlinx.coroutines.currentCoroutineContext().isActive

    /**
     * A burst on arrival, then a slow trickle.
     *
     * The burst is what makes the first seconds of a party accurate: the best of
     * several quick round trips is a far better offset than the first one, and
     * the first one is what the playhead would otherwise be built on. After
     * that the offset only has to keep up with clock drift, which on a phone is
     * milliseconds per minute.
     */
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
            Log.d(TAG, "party pingLoop terminated: ${redact(e.message)}")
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

    /**
     * Tells the server where this device actually is.
     *
     * Nothing is decided by it — the server's state is the truth, and a party
     * averaged towards its slowest member would be a party that drags. It keeps
     * the membership alive and makes real drift visible in the server log,
     * which is the only place the two halves of this feature can be compared.
     */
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
            Log.d(TAG, "party reportLoop terminated: ${redact(e.message)}")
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
                        // A snapshot is the one message that carries the queue
                        // unconditionally — a device that has just arrived has no
                        // other way to learn it.
                        queue = party.queue,
                        connection = Connection.LIVE,
                        error = null,
                    )
                }
                // Controls sent while the socket was down, or into the one that died, never
                // reached the party. Still wanted if they are recent, so they go now.
                sendAgain(synchronized(intents) { intents.dueAfterReconnect(party.playback.seq) })
                noteApplied(party.playback)
                // A reconnect forgets nothing on the server, but a first arrival has not yet said
                // how it listens.
                if (!_listenHere.value) announceListening()
            }

            "pong" -> {
                val sentAt = frame["clientMs"]?.jsonPrimitive?.content?.toLongOrNull() ?: return
                val serverMs = frame["serverMs"]?.jsonPrimitive?.content?.toLongOrNull() ?: return
                clock.record(sentAt, serverMs, received)
                _state.update { it.copy(
                    clockSynced = clock.synced,
                    roundTripMs = clock.roundTripMs,
                ) }
            }

            "state" -> {
                val playback = frame["playback"]?.let {
                    decodePartyPlaybackPreservingAutoplay(json, it, _state.value.playback.autoplayEnabled)
                } ?: return
                // Older than what is already applied, so it says nothing. This
                // is the guard that keeps two simultaneous controllers from
                // sending each other backwards.
                if (playback.seq < _state.value.playback.seq) return
                if (playback.seq > _state.value.playback.seq) noteStartLead(playback)
                _state.update { it.copy(playback = playback) }
                noteApplied(playback)
                // The queue does not ride along with the state — only its
                // sequence number does. Disagreeing with the copy held here
                // means a queue frame was missed, which the heartbeat therefore
                // heals within a few seconds rather than leaving the running
                // order wrong until somebody happens to change it.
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
                        json.decodeFromJsonElement(
                            kotlinx.serialization.builtins.ListSerializer(PartyMember.serializer()),
                            it,
                        )
                    }.getOrNull()
                } ?: return
                val maxMembers = frame["maxMembers"]?.jsonPrimitive?.content?.toIntOrNull() ?: _state.value.maxMembers
                // Absent on a server that predates the setting, which is not
                // the same as "off": keeping the value already held means an
                // upgrade mid-party does not silently unlock the party.
                val hostOnly = frame["hostOnlyControl"]?.jsonPrimitive?.content?.toBooleanStrictOrNull()
                    ?: _state.value.hostOnlyControl
                _state.update { current ->
                    current.copy(
                        members = members,
                        maxMembers = maxMembers,
                        hostOnlyControl = hostOnly,
                        // This frame is the only place a promotion is ever
                        // announced — the server hands the role to an arbitrary
                        // survivor when a host leaves and says so nowhere else.
                        // Left unread, [State.you] keeps saying "not the host"
                        // for the rest of the party, which hides the host's own
                        // controls from them and, with [hostOnlyControl] on,
                        // locks them out of a party they now own.
                        you = current.you
                            ?.let { mine -> members.firstOrNull { it.memberId == mine.memberId } }
                            ?: current.you,
                    )
                }
            }

            "activity" -> {
                val action = frame["action"]?.jsonPrimitive?.content ?: return
                val by = frame["by"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() } ?: return
                val atMs = frame["atMs"]?.jsonPrimitive?.content?.toLongOrNull() ?: received
                val detail = frame["detail"]?.jsonPrimitive?.content.orEmpty()
                recordActivity(PartyActivity(action, by, atMs, detail))
            }

            "error" -> {
                val reason = frame["error"]?.jsonPrimitive?.content
                val message = frame["message"]?.jsonPrimitive?.content
                Log.w(TAG, "party server refused a frame: $reason ${redact(message)}")
                _state.update { it.copy(error = message) }
                // What was held is not going to happen when the refused control was one of them;
                // sending it again would only be refused again, and showing it would be a lie. A
                // refusal of anything else (a full queue, say) leaves a pending pause alone.
                val refused = frame["refused"]?.jsonPrimitive?.contentOrNull
                if (PartyProtocol.refusalDropsHeld(refused)) {
                    synchronized(intents) { intents.refused() }
                }
                // Terminal, and the reconnect loop cannot learn that on its own — it would keep
                // dialling a party that no longer knows this device for as long as the app is
                // open. The ordinary way to reach here is the server having restarted.
                when (PartyProtocol.endingForError(reason)) {
                    PartyProtocol.Ending.LEAVE -> scope.launch { leaveParty(PartyProtocol.PARTY_ENDED) }
                    PartyProtocol.Ending.REJOIN -> scope.launch { rejoinOrLeave() }
                    PartyProtocol.Ending.NONE -> Unit
                }
            }

            "bye" -> {
                // The server has let this membership go — the slot was swept, or
                // the party ended. Reconnecting would be answered with 4401
                // forever, so the loop is stopped rather than left spinning.
                //
                // A removal is the one kind worth remembering: the code goes on
                // this device's own shut-out list before the state carrying it
                // is torn down. See [recentKicks].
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

    // ------------------------------------------------------------- plumbing --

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

    /**
     * The key behind [PartyPseudonyms], made once per install and kept beside the party token: in
     * the Keystore-backed store, out of backups, never sent anywhere. Losing it only gives every
     * server a new pseudonym. Where that store cannot be opened at all a key for this process alone
     * is used, so the ids still never go out raw; a restart already hands the old seat back.
     */
    private fun pseudonymSecret(): String {
        cachedPseudonymSecret?.let { return it }
        return synchronized(pseudonymSecretLock) {
            cachedPseudonymSecret ?: run {
                val store = runCatching { secretPrefs() }.getOrNull()
                val saved = store?.getString(KEY_PSEUDONYM_SECRET, null)?.takeIf { it.isNotBlank() }
                saved ?: UUID.randomUUID().toString().also { fresh ->
                    store?.edit()?.putString(KEY_PSEUDONYM_SECRET, fresh)?.commit()
                }
            }.also { cachedPseudonymSecret = it }
        }
    }

    @Volatile private var cachedPseudonymSecret: String? = null
    private val pseudonymSecretLock = Any()

    /**
     * Who this device is jamming as, or null if it cannot.
     *
     * [AuthStore.isSignedIn][com.music.bitchord.auth.AuthStore.isSignedIn]
     * rather than "is there a cookie": a jar with no signable secret in it is a
     * session the app is already treating as signed out everywhere else, and a
     * party is not the place to start disagreeing with that.
     *
     * [userId] is a hash of the account and profile ids, not either of them. It
     * only has to be stable and comparable — the server never needs to know
     * which Google account it stands for, and a party server that accumulated
     * real account identifiers would be holding something it has no use for.
     */
    private fun identity(nickname: String = nickname()): Identity? =
        signedInIdentity(nickname) ?: guestIdentity(nickname)

    /**
     * A person without an account is a person all the same: the party only needs somebody to call
     * them and a stable id to tell a rejoin from a new device. The id comes from this install, so
     * nobody can tell that two of their devices are one person; the party counts them as two, which
     * costs nothing but the devices-per-person limit and the same-owner hand-over between them.
     */
    private fun guestIdentity(nickname: String): Identity {
        val device = deviceId()
        val name = nickname.trim().takeIf { it.isNotBlank() }
            ?: com.music.bitchord.data.settings.AppSettings.userName.value.trim().takeIf { it.isNotBlank() }
            ?: com.music.bitchord.data.settings.AppSettings.defaultUserName()
        return Identity(
            userId = GUEST_PREFIX + sha256("guest:$device").take(32),
            deviceId = device,
            name = name,
            avatar = null,
        )
    }

    /** Who the signed-in account is, or null without a session. The account-bound features need this one. */
    private fun signedInIdentity(nickname: String = nickname()): Identity? {
        val store = BitChordApplication.authStore
        if (!store.isSignedIn) return null
        val account = store.activeSession ?: return null
        val profile = account.profiles.firstOrNull { it.profileId == account.activeProfileId }
            ?: account.profiles.firstOrNull()
        val name = nickname.trim().takeIf { it.isNotBlank() }
            ?: com.music.bitchord.data.settings.AppSettings.userName.value.trim().takeIf { it.isNotBlank() }
            ?: profile?.name?.trim()?.takeIf { it.isNotBlank() }
            ?: account.name.trim().takeIf { it.isNotBlank() }
            ?: account.email.substringBefore('@').trim().takeIf { it.isNotBlank() }
            ?: com.music.bitchord.data.settings.AppSettings.defaultUserName()
        return Identity(
            userId = sha256("${account.accountId}:${profile?.profileId.orEmpty()}").take(32),
            deviceId = deviceId(),
            name = name,
            avatar = profile?.avatar?.takeIf { it.startsWith("http") },
        )
    }

    // ------------------------------------------------------- recent kicks --

    /**
     * Parties this device was removed from, and when it may ask again.
     *
     * Held here rather than on the server, which forgets a party minutes after
     * it empties and would have to keep a list of who is not welcome where for
     * far longer than it keeps the party itself. A host who removes somebody
     * gets a door that stays shut for a day without the server carrying a
     * grudge; somebody determined to get back in can clear the app's data, and
     * that is an acceptable trade for a guard rail rather than a ban.
     *
     * Stored as code → the epoch millisecond it lapses, pruned on every read.
     */
    private fun recentKicks(): Map<String, Long> {
        val raw = prefs.getString(KEY_KICKED, null) ?: return emptyMap()
        val stored = runCatching {
            json.decodeFromString(MapSerializer(String.serializer(), Long.serializer()), raw)
        }.getOrNull() ?: return emptyMap()
        val now = System.currentTimeMillis()
        val live = stored.filterValues { it > now }
        if (live.size != stored.size) writeKicks(live)
        return live
    }

    private fun writeKicks(entries: Map<String, Long>) {
        if (entries.isEmpty()) {
            prefs.edit().remove(KEY_KICKED).apply()
            return
        }
        val encoded = json.encodeToString(
            MapSerializer(String.serializer(), Long.serializer()),
            entries,
        )
        prefs.edit().putString(KEY_KICKED, encoded).apply()
    }

    /** @see recentKicks */
    private fun recordKick(code: String) {
        val normalised = code.filter { it.isLetterOrDigit() }.uppercase()
        if (normalised.isEmpty()) return
        writeKicks(recentKicks() + (normalised to System.currentTimeMillis() + KICK_BLOCK_MS))
    }

    /**
     * Refuses a party this device was recently removed from.
     *
     * The refusal says it was removed and not for how long: a countdown is an
     * invitation to wait it out, and the listener's business is with the host
     * rather than with a timer.
     */
    private fun refuseIfRecentlyKicked(code: String) {
        if (recentKicks().containsKey(code)) {
            throw PartyException(
                "recently_kicked",
                "Couldn’t let you in — you’ve recently been kicked out of this party.",
            )
        }
    }

    /**
     * Joins the party another of the person's devices is in, because that device asked: the party
     * moves between their own devices, so it is the one way in that the refusal below does not
     * apply to. The same person again, sounding here.
     */
    suspend fun joinFromOwnDevice(code: String, server: String?): Result<String> {
        setListenHere(true)
        val target = resolveSwitchTarget(server, _customServer.value)
        return when (val switched = switchPartyWithRecovery(target, code, nickname())) {
            is SwitchPartyResult.Success -> Result.success(switched.partyCode)
            is SwitchPartyResult.TargetFailedRecovered -> Result.failure(PartyException("join_failed", switched.targetError))
            is SwitchPartyResult.TargetFailedNoParty -> Result.failure(PartyException("join_failed", switched.targetError))
        }
    }

    /** Returns another of this person's own devices that is currently in [code], if any. */
    fun ownDeviceInParty(code: String): AccountDevice? {
        val cleaned = code.filter { it.isLetterOrDigit() }.uppercase()
        if (cleaned.length != CODE_LENGTH) return null
        return account.state.value.others.firstOrNull {
            it.connected && it.partyCode.equals(cleaned, ignoreCase = true)
        }
    }

    /**
     * A party that one of the person's own devices is already in is that person's seat: a second
     * device does not join it, whatever way the invite came. The sound moves between their devices
     * with the others, not by sitting twice in the same party.
     */
    private fun refuseIfOnMyOtherDevice(code: String) {
        val own = ownDeviceInParty(code) ?: return
        throw AlreadyOnOwnDeviceException(own)
    }

    /**
     * The picture the rest of the party will see against this device's name.
     *
     * Read off [identity] rather than the account directly, so the settings
     * screen shows what will actually be sent rather than a second guess at it
     * — including answering null in the cases a party cannot be joined at all.
     */
    fun myAvatarUrl(): String? = identity()?.avatar

    /**
     * This install's identity to the party, independent of who is signed in.
     *
     * The server counts devices, not people, and uses this to tell a rejoin
     * from a sixth device — so it has to survive a sign-out, an account switch
     * and a process death, and must not survive an uninstall.
     */
    // ----------------------------------------------------- my devices (account) --

    /**
     * This device's link to the person's other devices: who is online, what each is playing, and
     * handing the sound from one to another. It runs for as long as the app does, with no button to
     * start it. Servers without the channel make it settle into UNSUPPORTED by itself.
     *
     * @see AccountDevices
     */
    private const val KEY_SAVED_DEVICES = "account_saved_devices_v1"

    val account: AccountDevices by lazy {
        AccountDevices(
            http = http,
            scope = scope,
            serverBase = { effectiveIdleServerBase().takeIf { it.isNotBlank() }?.let(::resolveHttpBase) },
            proof = { base -> accountProof(DeviceGroup.ProofUse.ACCOUNT, base) },
            self = { DeviceSelf(deviceId(), deviceName(), deviceType()) },
            savedStore = com.music.bitchord.data.listentogether.account.SavedDevicesStore(
                loadRaw = { prefs.getString(KEY_SAVED_DEVICES, null) },
                saveRaw = { raw -> prefs.edit().putString(KEY_SAVED_DEVICES, raw).apply() },
            ),
        )
    }

    /** Tells the person's other devices which party this device is in. Started once, with the account. */
    fun mirrorPartyToAccount() {
        scope.launch { _state.collect { account.setParty(it.code) } }
        // How this device asks to be treated by the others: the person's two settings, and whether
        // the playback service that would carry out a command is up or the app is in foreground.
        scope.launch {
            kotlinx.coroutines.flow.combine(
                com.music.bitchord.data.settings.AppSettings.deviceVisible,
                com.music.bitchord.data.settings.AppSettings.deviceAcceptsControl,
                com.music.bitchord.playback.DeviceLink.serviceRunning,
                com.music.bitchord.playback.DeviceLink.appInForeground,
            ) { visible, accepts, running, foreground ->
                DevicePrefs(
                    hidden = !visible,
                    noControl = !accepts,
                    unreachable = !(running || foreground),
                )
            }.collect { account.setPrefs(it) }
        }
    }

    /** What this device is called in the person's Connect list. Their choice, else the model. */
    fun deviceName(): String =
        prefs.getString(KEY_DEVICE_NAME, null)?.trim()?.takeIf { it.isNotBlank() } ?: defaultDeviceName()

    fun setDeviceName(name: String) {
        prefs.edit().putString(KEY_DEVICE_NAME, name.trim()).apply()
        if (name.isNotBlank()) account.rename(name.trim())
    }

    private fun defaultDeviceName(): String {
        val model = android.os.Build.MODEL.orEmpty().trim()
        val maker = android.os.Build.MANUFACTURER.orEmpty().trim()
        return when {
            model.isBlank() -> "Android"
            maker.isNotBlank() && !model.startsWith(maker, ignoreCase = true) ->
                "${maker.replaceFirstChar { it.uppercase() }} $model"
            else -> model
        }
    }

    private fun deviceType(): String {
        val ui = appContext.resources.configuration
        val television = (ui.uiMode and android.content.res.Configuration.UI_MODE_TYPE_MASK) ==
            android.content.res.Configuration.UI_MODE_TYPE_TELEVISION
        return when {
            television -> "tv"
            ui.smallestScreenWidthDp >= 600 -> "tablet"
            else -> "phone"
        }
    }

    /**
     * The proof this account's devices share, or null when it cannot be had right now (signed out,
     * offline). Made on first use and remembered, so the library is only asked once per account.
     */
    private suspend fun accountSecret(): String? {
        // A test seam for the dev build only: lets a device that is not signed in to Google be put in
        // an account by writing a secret into its private preferences (adb run-as), so two devices can
        // be exercised without the real library. Release builds never read it.
        if (BuildConfig.FLAVOR == "dev") {
            prefs.getString(KEY_DEBUG_PROOF, null)?.takeIf { it.length == 64 }?.let { return it }
        }
        val who = signedInIdentity() ?: return null
        val key = KEY_ACCOUNT_SECRET + who.userId
        prefs.getString(key, null)?.takeIf { it.isNotBlank() }?.let { cached ->
            // Remembered, so the library is not asked on every connect. But a secret remembered
            // from the first start can be the loser of a race with another device that made its own
            // at the same moment; the library settles that (the smallest token wins), so it is
            // looked at once per run, and this device follows it if it differs.
            if (secretsChecked.add(key)) scope.launch { recheckSecret(key, cached) }
            return cached
        }
        return DeviceGroup.ensureSecret().getOrNull()?.also {
            prefs.edit().putString(key, it).apply()
            secretsChecked.add(key)
        }
    }

    private val secretsChecked = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()

    private suspend fun recheckSecret(key: String, cached: String) {
        val settled = DeviceGroup.ensureSecret().getOrNull()
        if (settled == null) {
            secretsChecked.remove(key) // not reachable now; look again next time it is asked for
            return
        }
        if (settled != cached) {
            prefs.edit().putString(key, settled).apply()
            account.restart()
        }
    }

    /**
     * What this device shows [serverBase] to be recognised as the same person, for one [use]. The
     * secret is never sent: each server and each purpose gets its own derived value, so one that
     * leaks (a server somebody else runs, an invite pointing at it) opens nothing anywhere else.
     */
    private suspend fun accountProof(use: DeviceGroup.ProofUse, serverBase: String): String? =
        accountSecret()?.let { DeviceGroup.proofFor(it, use, serverBase) }

    private fun deviceId(): String {
        prefs.getString(KEY_DEVICE, null)?.let { return it }
        return UUID.randomUUID().toString().also {
            prefs.edit().putString(KEY_DEVICE, it).apply()
        }
    }

    private fun recordActivity(entry: PartyActivity) {
        val next = (listOf(entry) + _activity.value).take(100)
        _activity.value = next
    }

    /**
     * Who is in a party, before committing a slot to it.
     *
     * Unauthenticated on both sides — see the server's `handlePreviewParty` for
     * why that is safe — so this works from the code somebody read out as
     * readily as from a tapped link. A party this device was recently removed
     * from is refused here too, so the refusal arrives while the code is still
     * on screen rather than after a confirmation the listener cannot act on.
     */
    suspend fun previewParty(code: String, server: String? = null): Result<PartyPreview> {
        val cleaned = code.filter { it.isLetterOrDigit() }.uppercase()
        if (cleaned.length != CODE_LENGTH) {
            return Result.failure(PartyException("bad_code", "A party code is six letters or digits."))
        }
        return runCatching {
            refuseIfRecentlyKicked(cleaned)
            refuseIfOnMyOtherDevice(cleaned)
            val base = resolveHttpBase(server ?: effectiveIdleServerBase())
            if (base.isBlank()) throw PartyException("no_server", "Set the party server address first.")
            val response = http.get("$base/api/parties/$cleaned/preview")
            if (!response.status.isSuccess()) {
                val problem = response.toPartyException()
                // A server that predates this endpoint is not the same answer
                // as a code that does not exist, and the two arrive as the same
                // status. What tells them apart is the body: the handler's own
                // 404 is JSON with a code in it, while a route the router has
                // never heard of is answered by the router, in plain text, so
                // nothing parses and the code falls back to the status.
                //
                // Worth the paragraph because the invite in somebody's hand may
                // point at any server at all — an older deploy, or a copy they
                // run themselves — and a party that cannot be *looked at* is a
                // party that cannot be joined. Without a face to show, the
                // confirmation is still a confirmation.
                if (problem.statusCode == 404 && problem.code == "http_404") {
                    return@runCatching PartyPreview(code = cleaned)
                }
                throw problem
            }
            response.body<PartyPreview>()
        }.onFailure {
            Log.w(TAG, "could not look up a party: ${redact(it.message)}")
        }
    }

    /**
     * [rejoinToken] is the token of a membership this device already holds in that party. The
     * server no longer hands a seat back for the device id alone, which is not a secret: coming
     * back takes this token (or the same account proof), and a fresh join sends none.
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

    private suspend fun HttpResponse.toPartyException(): PartyException {
        val body = runCatching { bodyAsText() }.getOrDefault("")
        val parsed = runCatching { json.decodeFromString(ApiError.serializer(), body) }.getOrNull()
        return PartyException(
            code = parsed?.code.orEmpty().ifBlank { "http_${status.value}" },
            message = parsed?.message?.takeIf { it.isNotBlank() }
                // 422 is the server rejecting an identity, which here can only
                // mean the account layer handed over something blank.
                ?: if (status.value == 422) "This account can't be used to jam."
                else "The party server said ${status.value}.",
            statusCode = status.value,
        )
    }

    fun normalizeServerBase(value: String): String =
        value.trim().trimEnd('/')

    /**
     * Resolves the given custom server (or default server if blank) to a fully qualified HTTP base URL.
     */
    private fun resolveHttpBase(server: String): String {
        val raw = normalizeServerBase(server).ifBlank { defaultServer }
        if (raw.isBlank()) return ""
        return if (raw.startsWith("http://") || raw.startsWith("https://")) raw else "https://$raw"
    }

    /**
     * A message with every server address taken out of it.
     *
     * Failures from the HTTP and WebSocket layers name the host they were
     * talking to — that is what they are for — and those messages end up in two
     * places that must not carry it: logcat, and the error line on the Listen
     * Together screen. So nothing from below this class reaches either without
     * passing through here.
     */
    private fun redact(text: String?): String {
        var out = text.orEmpty()
        if (out.isEmpty()) return out
        listOfNotNull(defaultServer, _customServer.value, activePartyServerBase)
            .filter { it.isNotBlank() }
            .flatMap { listOf(it, it.substringAfter("://")) }
            .sortedByDescending(String::length)
            .forEach { out = out.replace(it, SERVER_PLACEHOLDER, ignoreCase = true) }
        return out.replace(ABSOLUTE_URL, SERVER_PLACEHOLDER)
    }

    /**
     * What the listener is told when the transport fails.
     */
    private fun Throwable.displayMessage(): String = when (this) {
        is AlreadyOnOwnDeviceException -> ""
        is PartyException -> message ?: UNREACHABLE
        else -> UNREACHABLE
    }

    private fun wsBase(): String {
        val base = activePartyServerBase ?: effectiveIdleServerBase()
        return resolveHttpBase(base)
            .replaceFirst("https://", "wss://")
            .replaceFirst("http://", "ws://")
    }

    private fun sha256(value: String): String = MessageDigest.getInstance("SHA-256")
        .digest(value.toByteArray())
        .joinToString("") { "%02x".format(it) }

    const val CODE_LENGTH = 6

    private const val TAG = "ListenTogether"
    private const val PREFS = "bitchord_listen_together"
    private const val SECRET_PREFS = "bitchord_party_secret"
    private const val SECRET_PREFS_PLAIN = "bitchord_party_secret_plain"
    private const val KEY_SERVER = "server_url"
    private const val KEY_OUTPUT_DELAY = "output_delay_ms"
    private const val KEY_SEEK_LEAD = "party_seek_lead_ms"
    private const val KEY_START_LEAD = "party_start_lead_ms"
    private const val DEFAULT_START_LEAD_MS = 350L
    private const val MAX_START_LEAD_MS = 2_000L

    /** What a listener may set [outputDelayMs] to; past half a second it is not a speaker any more. */
    val OUTPUT_DELAY_RANGE_MS = -200L..500L

    /** What a redacted address reads as. Not a hostname, so it cannot be resolved back. */
    private const val SERVER_PLACEHOLDER = "<party server>"

    private const val UNREACHABLE = "Couldn’t reach the party server."

    private val ABSOLUTE_URL = Regex("""(?:https?|wss?)://[^\s,;)\]}'\"]+""", RegexOption.IGNORE_CASE)
    private const val KEY_CODE = "party_code"
    private const val KEY_TOKEN = "party_token"
    private const val KEY_PSEUDONYM_SECRET = "pseudonym_secret"
    private const val GUEST_PREFIX = "guest-"
    private const val KEY_DEVICE = "device_id"
    private const val KEY_NICKNAME = "party_nickname"
    private const val KEY_DEVICE_NAME = "device_name"
    private const val KEY_DEBUG_PROOF = "debug_account_proof"
    private const val KEY_ACCOUNT_SECRET = "account_secret_"
    private const val KEY_KICKED = "party_kicked_until"
    private const val KEY_ACTIVE_SERVER = "party_active_server"

    /** How long a removal keeps this device out of that party. */
    private const val KICK_BLOCK_MS = 24L * 60 * 60 * 1000

    private const val PING_INTERVAL_MS = 10_000L
    // Polled only while the Listen Together screen is open and no party socket is
    // live (see shouldSkipIdleProbe), so 10s costs nothing when nobody is looking.
    private const val HEALTH_POLL_INTERVAL_MS = 10_000L
    // With the screen closed, only a fallback server is checked, and only this often,
    // so the preferred one is noticed again without polling in the background.
    private const val HEALTH_BACKGROUND_RECHECK_MS = 60_000L
    // Debounces rapid screen toggles and network-callback bursts. Must stay at or
    // below the poll interval, or the debounce silently stretches the poll.
    private const val HEALTH_MIN_GAP_MS = 5_000L
    /** A lapsed seat is taken back at most this often; a second lapse right after leaves. */
    private const val REJOIN_MIN_GAP_MS = 60_000L
    private const val REPORT_INTERVAL_MS = 10_000L
}
