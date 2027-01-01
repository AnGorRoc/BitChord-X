package com.music.bitchord

import android.app.Application
import android.content.ComponentCallbacks2
import androidx.annotation.OptIn
import androidx.compose.ui.ComposeUiFlags
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.media3.common.util.UnstableApi
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.disk.directory
import coil3.memory.MemoryCache
import coil3.request.allowHardware
import coil3.request.crossfade
import coil3.svg.SvgDecoder
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import okhttp3.OkHttpClient
import com.music.bitchord.auth.AuthStore
import com.music.bitchord.data.DebugLog
import com.music.bitchord.data.lyrics.LyricsCache
import com.music.bitchord.data.lyrics.LyricsTranslation
import androidx.appcompat.app.AppCompatDelegate
import com.music.bitchord.ui.player.AndroidPlayerHost
import com.music.bitchord.ui.player.PlayerPlatform
import com.music.bitchord.data.canvas.CanvasCache
import com.music.bitchord.data.smb.SmbCoverFetcher
import com.music.bitchord.data.webdav.WebDavCoilAuth
import com.music.bitchord.data.canvas.SpotifyToken
import com.music.bitchord.data.spotify.SpotifyLibrary
import com.music.bitchord.playback.AudioCache
import com.music.bitchord.playback.LastPlayed
import com.music.bitchord.playback.BoundedContextPersistence
import com.music.bitchord.playback.OriginalVersion
import com.music.bitchord.data.innertube.Innertube
import com.music.bitchord.data.innertube.AndroidStreamHooks
import com.music.bitchord.data.listentogether.ListenTogether
import com.music.bitchord.data.scrobbling.LastFM
import com.music.bitchord.data.scrobbling.ScrobbleRetry
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.data.settings.SearchHistory
import com.music.bitchord.data.sources.SourceRegistry
import com.music.bitchord.data.tidal.TidalInstances
import com.music.bitchord.data.stats.ArtistFacts
import com.music.bitchord.data.stats.ListeningStats
import com.music.bitchord.data.stats.routeStatsWarningsToLogcat
import com.music.bitchord.download.Downloads
import androidx.work.Configuration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlin.concurrent.thread

class BitChordApplication : Application(), SingletonImageLoader.Factory, Configuration.Provider {

    init {
        // SLF4J (through Ktor) has no provider here and says so on System.err, which
        // R8's Log stripping cannot reach. Only errors from its own setup in a release
        // build. In the constructor, ahead of the content providers that can reach it first.
        if (!BuildConfig.DEBUG) System.setProperty("slf4j.internal.verbosity", "ERROR")
    }

    /** Asked for on first use rather than at launch; see [com.music.bitchord.data.backup.DriveBackup.init]. */
    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().build()

    @OptIn(UnstableApi::class)
    @kotlin.OptIn(ExperimentalComposeUiApi::class)
    override fun onCreate() {
        super.onCreate()
        // The encrypted stores take the Keystore's time to open, the longest single
        // step of startup, and nothing until [authStore] is read below needs them. Opened
        // beside the hooks and platform installs that come first and joined where it is
        // used. Opening is synchronized inside [EncryptedPrefs], so the one master key
        // is still created by one thread, and the thread below that opens the other
        // encrypted store starts only after this is joined.
        var openedAuthStore: AuthStore? = null
        val authInit = thread(name = "startup-auth") { openedAuthStore = AuthStore(this) }
        // The player is drawn by the shared UI module; this is what it reads
        // underneath — settings, the Canvas decoder, outputs, the party.
        AndroidStreamHooks.installEarly()
        PlayerPlatform.install(AndroidPlayerHost(this))
        com.music.bitchord.ui.AppUi.install(com.music.bitchord.ui.AndroidAppUiHost)
        // The shared data layer (lyrics, the YouTube Music client) logs to
        // logcat on debug builds only, as the app's own DebugLog always has.
        if (BuildConfig.DEBUG) {
            DebugLog.sink = DebugLog.Sink { level, tag, message, error ->
                when (level) {
                    'D' -> android.util.Log.d(tag, message, error)
                    'I' -> android.util.Log.i(tag, message, error)
                    'W' -> android.util.Log.w(tag, message, error)
                    else -> android.util.Log.e(tag, message, error)
                }
            }
        } else {
            // R8 strips android.util.Log from a release build (proguard-rules.pro);
            // this stops Media3 composing the lines it would have handed it.
            androidx.media3.common.util.Log.setLogLevel(androidx.media3.common.util.Log.LOG_LEVEL_OFF)
            // java.util.logging reaches logcat without android.util.Log, through
            // the handler Android installs on its root logger — the Discord
            // gateway's connection chatter went out that way.
            java.util.logging.LogManager.getLogManager().reset()
            java.util.logging.Logger.getLogger("").level = java.util.logging.Level.OFF
        }
        // Compose re-votes the window's frame rate from dispatchDraw on every
        // frame (API 35+), and Samsung's View logs each vote together with a
        // stack walk of its caller: measured on an S22, 8,000 lines in two
        // minutes, two stack traces built on the main thread per frame. The app
        // asks for its refresh rate itself (MainActivity.applyPerformanceMode),
        // so those votes buy nothing — and they kept resetting that request.
        ComposeUiFlags.isAdaptiveRefreshRateEnabled = false
        // The Spotify library and import live in the shared module; the tokens are the WebView's.
        SpotifyLibrary.auth = SpotifyLibrary.Auth {
            SpotifyToken.accessToken()?.let { SpotifyLibrary.Tokens(it, SpotifyToken.clientToken()) }
        }
        // External playlist link handlers that depend on Android-only catalog/session helpers.
        com.music.bitchord.playback.ExternalPlaylist.appleFetcher = { storefront, id ->
            runCatching {
                val p = com.music.bitchord.data.apple.ApplePlaylistImporter.fetch(
                    com.music.bitchord.data.apple.ApplePlaylistImporter.Ref(storefront, id),
                )
                com.music.bitchord.playback.ExternalPlaylistData(
                    ref = com.music.bitchord.playback.ExternalPlaylistRef(
                        provider = com.music.bitchord.playback.ExternalPlaylistProvider.APPLE_MUSIC,
                        id = "$storefront/$id",
                        url = "https://music.apple.com/$storefront/playlist/$id",
                        storefront = storefront,
                    ),
                    title = p.title,
                    creator = p.curator,
                    coverUrl = p.coverUrl,
                    tracks = p.tracks.map { t ->
                        com.music.bitchord.playback.ExternalPlaylistTrack(
                            id = t.id,
                            title = t.title,
                            artist = t.artist,
                            album = t.album,
                            durationMs = t.durationMs,
                            imageUrl = t.imageUrl,
                        )
                    },
                )
            }.getOrNull()
        }
        com.music.bitchord.playback.ExternalPlaylist.spotifyFallbackFetcher = { playlistId ->
            if (AppSettings.spotifySpdcToken.value.isNotBlank()) {
                runCatching {
                    val tracks = SpotifyLibrary.tracks(playlistId)
                    val cover = runCatching { SpotifyLibrary.cover(playlistId) }.getOrNull()
                    if (tracks.isEmpty()) {
                        null
                    } else {
                        com.music.bitchord.playback.ExternalPlaylistData(
                            ref = com.music.bitchord.playback.ExternalPlaylistRef(
                                provider = com.music.bitchord.playback.ExternalPlaylistProvider.SPOTIFY,
                                id = playlistId,
                                url = "https://open.spotify.com/playlist/$playlistId",
                            ),
                            title = com.music.bitchord.data.spotify.SpotifyCache.getPlaylists()
                                ?.firstOrNull { it.id == playlistId }?.name ?: "Spotify Playlist",
                            creator = null,
                            coverUrl = cover,
                            tracks = tracks.map { t ->
                                com.music.bitchord.playback.ExternalPlaylistTrack(
                                    id = t.id,
                                    title = t.title,
                                    artist = t.artist,
                                    album = t.album,
                                    durationMs = t.durationMs,
                                    imageUrl = t.imageUrl,
                                )
                            },
                        )
                    }
                }.getOrNull()
            } else {
                null
            }
        }
        // The per-app language picker, which YouTube Music's `hl` follows.
        // Full tag (zh-Hant / zh-Hans preserved); Innertube maps to hl/gl.
        Innertube.appLanguage = { AppCompatDelegate.getApplicationLocales().get(0)?.toLanguageTag() }
        migrateScriptOnlyAppLocale()
        LyricsTranslation.cacheDir = cacheDir
        LyricsCache.cacheDir = cacheDir
        // PlaybackService shares this process, so seeding the cookie here means
        // stream resolution is authenticated from the first play onwards.
        authInit.join()
        authStore = openedAuthStore!!
        com.music.bitchord.data.discord.SuperProperties.init(this)
        // Opened off the main thread, alongside everything below: none of these
        // reads a setting or the session, and between them they are the slowest
        // opens at startup — SourceRegistry's encrypted store most of all.
        // Started only once [AuthStore] exists, because both encrypted stores
        // share one keystore master key and a first launch must not have two
        // threads racing to create it. Joined before onCreate returns, so
        // nothing that runs after startup can see any of them half open.
        val backgroundInit = thread(name = "startup-init") {
            SourceRegistry.init(this)
            // The manual providers and the auto-update switch live here; without
            // this they are neither read at launch nor ever written.
            TidalInstances.init(this)
            AndroidStreamHooks.initInnerTubeX(this)
            // Its own directory: canvas clips are looping video, not audio, and
            // belong in a cache AudioCache's own limit and eviction policy were
            // never sized for. See CanvasCache's doc for why this one exists at
            // all — it is the fix for canvas clips re-fetching the same few
            // seconds of video from the network on every loop.
            CanvasCache.init(this)
            // A small JSON file read, which Explore's daily cards ask of later.
            com.music.bitchord.data.DailyDiscovery.init(java.io.File(filesDir, "daily_discovery"))
        }
        CoroutineScope(Dispatchers.IO).launch {
            runCatching {
                val cutoff = System.currentTimeMillis() - 24L * 3600_000L
                cacheDir.listFiles()?.forEach { file ->
                    if (!file.isFile) return@forEach
                    val name = file.name
                    val stray = name.startsWith("tagging-") ||
                        name.startsWith("manifest-") ||
                        name.startsWith("webdav-upload") ||
                        name.endsWith(".tmp")
                    if (stray && file.lastModified() < cutoff) file.delete()
                }
            }
        }
        // Migration-safe: an old single cookie becomes the first encrypted
        // session, while newer installs restore the profile the listener chose.
        val restoredSession = authStore.activeSession
        if (restoredSession != null && authStore.activeAccountId == null) {
            authStore.select(restoredSession.accountId, restoredSession.activeProfileId)
        }
        authStore.cookie = restoredSession?.cookie
        Innertube.cookie = restoredSession?.cookie
        // Which account that cookie actually acts as. Read here rather than on
        // demand so the answer is usually in hand before the first request needs
        // it: a play registered under the wrong account is indistinguishable, to
        // the listener, from one that was never registered at all. Fire and
        // forget — every caller works without it, just less precisely.
        if (restoredSession != null) {
            // After the cookie, never before: setting the cookie clears any
            // channel the last session was acting as, so restoring the choice
            // first would restore it into the value about to be wiped.
            restoredSession.profiles.firstOrNull { it.profileId == restoredSession.activeProfileId }
                ?.let { Innertube.selectChannel(it.pageId, it.dataSyncId, it.authUser) }
            CoroutineScope(Dispatchers.IO).launch { Innertube.ensureSessionScope() }
        }
        com.music.bitchord.playback.SourceResolutionTracker.init(this)
        // Before AppSettings: its init may start a model download, which needs a directory.
        com.music.bitchord.playback.smart.AutomixModels.init(this)
        AppSettings.init(this, authStore)
        // Opened beside everything below rather than ahead of it: the song cache
        // opens its index database and walks its entries, which is the longest
        // single step left on the main thread. It needs only the cache limit
        // AppSettings has just loaded, and nothing before OfflineLibrary.start()
        // reads it. One cache directory can only be opened once per process, and
        // PlaybackService shares this one, hence here and not there.
        val cacheInit = thread(name = "startup-audio-cache") { AudioCache.init(this) }
        // Durable scrobble queue: open before the first listen can be accepted.
        com.music.bitchord.data.scrobbling.ScrobbleRetry.install(this)
        // After AppSettings (the scan reads the Local Music folder and filter):
        // which catalogue tracks the listener already has on the phone.
        // The scan feeds LocalCopies itself.
        CoroutineScope(Dispatchers.IO).launch {
            runCatching { com.music.bitchord.data.LocalMediaRepository.getLocalMusic(this@BitChordApplication) }
        }
        // Before anything resolves a track: an addon with `checkValidLossless`
        // is gated on this, and the gate reads "no" until it has looked.
        com.music.bitchord.playback.audio.LosslessOutput.init(this)
        // Restores a party this device is still a member of, so a process death
        // mid-session is something the rest of the party never sees. The socket
        // and the clock offset are not restored — both are re-established on
        // the next connect, which is the only way to be sure they are current.
        ListenTogether.init(this)
        androidx.lifecycle.ProcessLifecycleOwner.get().lifecycle.addObserver(object : androidx.lifecycle.DefaultLifecycleObserver {
            override fun onStart(owner: androidx.lifecycle.LifecycleOwner) {
                com.music.bitchord.playback.DeviceLink.setAppInForeground(true)
            }
            override fun onStop(owner: androidx.lifecycle.LifecycleOwner) {
                com.music.bitchord.playback.DeviceLink.setAppInForeground(false)
            }
        })
        // This device joins its owner's other devices, so each can see and pick the others.
        ListenTogether.account.start()
        ListenTogether.mirrorPartyToAccount()
        SearchHistory.init(this)
        LastPlayed.init(this)
        BoundedContextPersistence.init(this)
        com.music.bitchord.playback.PartyPersonalQueueStash.init(this)
        // Which tracks the listener has reverted to YouTube's own upload. Read
        // by [Song.toMediaItem], so it has to be open before the restart
        // snapshot below is turned back into queue items.
        OriginalVersion.init(this)
        // What's already saved to Downloads. Parsed on its own thread so decoding
        // large JSON download libraries doesn't block the first frame.
        val recordInit = thread(name = "startup-records") {
            Downloads.init(this)
        }
        // Before anything could run a scheduled backup: its worker reads the
        // account and the schedule this loads.
        com.music.bitchord.data.backup.DriveBackup.init(this)
        // The device's own listening record. Opened here rather than in
        // PlaybackService because the Replay page reads it from the UI side and
        // both live in this process — one owner, one directory.
        routeStatsWarningsToLogcat()
        ListeningStats.init(this)
        // After AppSettings, whose switch decides whether half of it runs.
        ArtistFacts.apiKeyProvider = { BuildConfig.LASTFM_API_KEY }
        ArtistFacts.replayGenresEnabledProvider = { com.music.bitchord.data.settings.AppSettings.replayGenres.value }
        com.music.bitchord.data.search.LyricSearch.shared.enabled = {
            com.music.bitchord.data.settings.AppSettings.lyricsInSearch.value
        }
        ArtistFacts.userAgentProvider = { "BitChord/${BuildConfig.VERSION_NAME}" }
        com.music.bitchord.data.lyrics.LrcLib.clientVersion = BuildConfig.VERSION_NAME
        ArtistFacts.init(this)
        // Artist, album and playlist pages already read once, so they open at once next time.
        com.music.bitchord.data.BrowseCache.init(java.io.File(filesDir, "browse_cache"))
        // What other services' songs matched to on YouTube Music, so a playlist import never asks twice.
        com.music.bitchord.data.MatchCache.init(java.io.File(filesDir, "match_cache"))
        com.music.bitchord.data.MatchCache.useServer(
            BuildConfig.LISTEN_TOGETHER_SERVER.trim().ifEmpty { "https://bitchord.pymp.net" },
        )
        com.music.bitchord.data.stats.initAndroidBackup()
        // Joined before anything reads the song cache (see [cacheInit]).
        cacheInit.join()
        com.music.bitchord.data.offline.OfflineLibrary.start()
        // The offscreen WebView that mints a Spotify access token from the
        // listener's own session cookie needs a Context, and nothing in the
        // suspend call chain that reaches it (a track's canvas lookup) has
        // one to hand — see SpotifyToken's doc for why.
        SpotifyToken.init(this)
        // A sideloaded update is just a new APK over the old one, so app data —
        // including whatever the old build left in the image cache — survives
        // it untouched. Wipe that on the first launch of a higher versionCode so
        // a format change between builds can't serve stale bytes.
        //
        // The song cache is deliberately *not* wiped here any more. It is the
        // Cached songs folder and what plays offline, and clearing it on every
        // update is what made the whole folder disappear overnight whenever a
        // new build was installed. A build that really does change its keys or
        // its bytes says so through AudioCache's own cache format instead.
        if (AppSettings.consumeVersionUpdate(BuildConfig.VERSION_CODE)) {
            SingletonImageLoader.get(this).let { loader ->
                loader.memoryCache?.clear()
                loader.diskCache?.clear()
            }
        }
        // Initialize LastFM with saved settings if available
        initLastfm()
        // The public "apps open right now" count; see Presence.
        com.music.bitchord.data.presence.AndroidPresence.install(this)
        // Bug reports and ideas, and the developer's answers; see FeedbackCenter.
        com.music.bitchord.data.feedback.AndroidFeedback.install(this)
        recordInit.join()
        backgroundInit.join()
        // Reclaim orphaned offline packages and artwork sidecars away from startup.
        CoroutineScope(Dispatchers.IO).launch {
            Downloads.reclaimOrphanedPackages(this@BitChordApplication)
            Downloads.reclaimOrphanedArtwork(this@BitChordApplication)
        }
        // Flush listens queued before the app was killed.
        ScrobbleRetry.flushAsync()
    }

    /**
     * Coil's own transport, separate from [Http][com.music.bitchord.data.Http]'s
     * playback-tuned client.
     *
     * Wikimedia (which serves signature art) answers generic clients with
     * HTTP 403 under its User-Agent policy, so every image request carries an
     * identifying agent. Anything else falls through to Coil's own fetchers.
     */
    private val coilHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .dispatcher(okhttp3.Dispatcher().apply {
                // Wide open on purpose: ArtworkLoadGate does the queueing, by
                // priority. A FIFO queue here would put covers for rows already
                // scrolled past ahead of the ones on screen.
                maxRequestsPerHost = 256
                maxRequests = 256
            })
            .addInterceptor(com.music.bitchord.data.image.ArtworkLoadGate())
            .connectionPool(okhttp3.ConnectionPool(24, 5, java.util.concurrent.TimeUnit.MINUTES))
            .connectTimeout(15, java.util.concurrent.TimeUnit.SECONDS)
            .readTimeout(20, java.util.concurrent.TimeUnit.SECONDS)
            .addInterceptor { chain ->
                chain.proceed(
                    chain.request().newBuilder()
                        .header(
                            "User-Agent",
                            "BitChord-X/${BuildConfig.VERSION_NAME} (Android; +https://github.com/AnGorRoc/BitChord-X)",
                        )
                        .build(),
                )
            }
            .build()
    }

    /**
     * Artwork loading, which was previously left entirely on Coil's defaults.
     *
     * The defaults aren't unreasonable, but the disk cache is sized at 2% of
     * free space — which on a full phone is the 10MB floor, a few screens of
     * covers, and covers are exactly the thing worth still having tomorrow.
     * Naming a directory alongside it keeps that cache somewhere identifiable
     * rather than in the process's temp dir.
     */
    override fun newImageLoader(context: PlatformContext): ImageLoader =
        ImageLoader.Builder(context)
            // Covers on the WebDAV server need the credential or every one
            // of them 401s — which reads as "this track has no artwork".
            // Coil's own transport never sees Http.client's interceptor, so
            // the header is attached per request instead. See WebDavCoilAuth.
            .components {
                add(com.music.bitchord.data.image.ArtworkPriorityHeader())
                add(WebDavCoilAuth())
                // Covers filed on the SMB share; anything else falls
                // through to Coil's own fetchers. See SmbCoverFetcher.
                add(SmbCoverFetcher.Factory())
                // Artist signatures are usually SVG, which Coil can't
                // decode without this. See ArtistSignatureRepository.
                add(SvgDecoder.Factory())
                // Wikimedia 403s Coil's default client; see [coilHttpClient].
                add(OkHttpNetworkFetcherFactory(callFactory = { coilHttpClient }))
            }
            .memoryCache {
                MemoryCache.Builder()
                    .maxSizePercent(context, 0.20)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("image_cache"))
                    .maxSizeBytes(150L * 1024 * 1024)
                    .build()
            }
            // Covers arriving with a hard cut read as the list flickering as
            // it scrolls; a short fade reads as them developing.
            .crossfade(200)
            .allowHardware(!emulatedGpu)
            .build()

    /**
     * Whether graphics here go through an emulator's GL translator rather than
     * a real GPU driver — see [newImageLoader].
     *
     * On BlueStacks (Android 9) uploading a hardware bitmap aborts the whole
     * process: the renderer turns a cover into a texture, the translator
     * answers GL_INVALID_ENUM, and hwui's own error check kills the app —
     * `glGenTextures error! GL_INVALID_ENUM`, from RenderThread, each time the
     * app came back to the foreground with a 640px cover to decode. Covers in
     * ordinary bitmaps never take that path.
     *
     * Asked of the driver on disk rather than of build properties, because
     * emulators spoof those — BlueStacks reports itself as a Qualcomm Galaxy
     * S22. `libEGL_emulation` is the AOSP emulator's translator, which no
     * phone ships.
     */
    private val emulatedGpu: Boolean by lazy {
        listOf("/vendor/lib64", "/vendor/lib", "/system/lib64", "/system/lib")
            .any { java.io.File("$it/egl/libEGL_emulation.so").exists() }
    }

    private fun initLastfm() {
        val sessionKey = AppSettings.lastfmSessionKey.value
        if (sessionKey.isBlank()) return
        val endpoint = AppSettings.lastfmEndpoint.value.ifBlank { LastFM.DEFAULT_API_ENDPOINT }
        val apiKey = AppSettings.lastfmApiKey.value.trim()
        val secret = AppSettings.lastfmSecret.value.trim()
        if (apiKey.isBlank() || secret.isBlank()) return
        LastFM.configure(
            endpoint = endpoint,
            apiKey = apiKey,
            secret = secret,
            sessionKey = sessionKey,
        )
    }

    @Suppress("DEPRECATION")
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW || level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND) {
            runCatching {
                SingletonImageLoader.get(this).memoryCache?.clear()
            }
            runCatching { com.music.bitchord.data.BrowseCache.clearMemory() }
            runCatching { com.music.bitchord.data.FeedCache.clearMemory() }
            runCatching { com.music.bitchord.data.lyrics.LyricsCache.clearMemory() }
        }
    }

    override fun onLowMemory() {
        super.onLowMemory()
        runCatching {
            SingletonImageLoader.get(this).memoryCache?.clear()
        }
        runCatching { com.music.bitchord.data.BrowseCache.clearMemory() }
        runCatching { com.music.bitchord.data.FeedCache.clearMemory() }
        runCatching { com.music.bitchord.data.lyrics.LyricsCache.clearMemory() }
    }

    companion object {
        lateinit var authStore: AuthStore
            private set

        /**
         * One-time move from region-less script tags to regional ones.
         *
         * Early builds of the Simplified/Traditional picker stored `zh-Hant` /
         * `zh-Hans`. Android Views resolve those (script qualifiers), but the
         * shared Compose resources only match language + region — so Settings
         * read Traditional while the player read Simplified. Regional tags
         * match on both systems. Bare `zh` is left alone: it historically
         * meant Simplified.
         */
        private fun migrateScriptOnlyAppLocale() {
            val current = AppCompatDelegate.getApplicationLocales().get(0)?.toLanguageTag()
            val replacement = when (current) {
                "zh-Hant" -> "zh-TW"
                "zh-Hans" -> "zh-CN"
                else -> return
            }
            AppCompatDelegate.setApplicationLocales(
                androidx.core.os.LocaleListCompat.forLanguageTags(replacement),
            )
        }
    }
}
