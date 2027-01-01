package com.music.bitchord.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.music.bitchord.R
import com.music.bitchord.auth.AuthStore
import com.music.bitchord.auth.SignedIn
import com.music.bitchord.auth.GoogleAccountSession
import com.music.bitchord.auth.YouTubeProfile
import com.music.bitchord.auth.profileId
import com.music.bitchord.auth.sessionId
import com.music.bitchord.auth.adjacentProfile
import com.music.bitchord.data.AppUpdateChecker
import com.music.bitchord.data.LocalMediaRepository
import com.music.bitchord.data.LikeState
import com.music.bitchord.data.YtMusicRepository
import com.music.bitchord.data.search.LyricLift
import com.music.bitchord.data.listentogether.DeviceGroup
import com.music.bitchord.data.TopPicks
import com.music.bitchord.data.HomeGreeting
import com.music.bitchord.data.CachedHomeFeed
import com.music.bitchord.data.FeedCache
import com.music.bitchord.data.AppleArtistPhotos
import com.music.bitchord.data.AppleCatalogue
import com.music.bitchord.data.canvas.AppleArtistArtRepository
import com.music.bitchord.data.model.USER_PAGE_SUBTITLE
import com.music.bitchord.data.model.ArtistRef
import com.music.bitchord.data.model.TopPick
import com.music.bitchord.data.stats.ListeningStats
import com.music.bitchord.data.stats.ReplayPeriod
import android.util.Log
import java.io.File
import java.time.LocalDateTime
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.first
import kotlin.coroutines.cancellation.CancellationException
import com.music.bitchord.data.model.SPOTIFY_MISSING_PREFIX
import com.music.bitchord.data.model.SPOTIFY_PENDING_PREFIX
import com.music.bitchord.data.spotify.SPOTIFY_PAGE_PREFIX
import com.music.bitchord.data.spotify.SpotifyImporter
import com.music.bitchord.data.spotify.SpotifyLibrary
import com.music.bitchord.data.spotify.SpotifyCache
import com.music.bitchord.data.spotify.SpotifyTrack
import com.music.bitchord.data.spotify.SpotifyTrackMatcher
import com.music.bitchord.data.spotify.TrackMatch
import com.music.bitchord.data.model.isUnresolvedSpotify
import com.music.bitchord.data.lyrics.EmbeddedLyrics
import com.music.bitchord.data.lyrics.LyricLine
import com.music.bitchord.data.lyrics.LyricsRepository
import com.music.bitchord.data.lyrics.LyricsSource
import com.music.bitchord.playback.MusicLinkParser
import com.music.bitchord.playback.ParsedMusicLink
import com.music.bitchord.playback.SearchLinkResolver
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.ui.navigation.AppNavigator
import com.music.bitchord.data.innertube.Innertube
import com.music.bitchord.data.innertube.InnertubeParser
import com.music.bitchord.data.innertube.PlaybackTracker
import com.music.bitchord.data.innertube.StreamResolver
import com.music.bitchord.auth.CapturedSession
import com.music.bitchord.auth.WebSessionMode
import com.music.bitchord.data.model.Account
import com.music.bitchord.data.model.AccountChannel
import com.music.bitchord.data.model.BrowseType
import com.music.bitchord.data.model.DetailPage
import com.music.bitchord.data.model.HomeFeed
import com.music.bitchord.data.model.HomeShelf
import com.music.bitchord.data.model.withoutRepeatsOf
import com.music.bitchord.data.model.albumNeedsArtistShelves
import com.music.bitchord.data.model.ArtistPage
import com.music.bitchord.data.BrowsePrefetcher
import com.music.bitchord.data.model.albumShelvesFromArtist
import com.music.bitchord.data.model.withoutRelease
import com.music.bitchord.data.model.LibraryPage
import com.music.bitchord.data.model.LibraryState
import com.music.bitchord.data.model.LikeStatus
import com.music.bitchord.data.model.MoodGenre
import com.music.bitchord.data.model.MoodGenreSection
import com.music.bitchord.data.model.PlaylistPrivacy
import com.music.bitchord.data.model.SearchFilter
import com.music.bitchord.data.model.SearchResult
import com.music.bitchord.data.model.ShelfItem
import com.music.bitchord.data.model.ShelfLayout
import com.music.bitchord.data.model.selectSpotlightSong
import com.music.bitchord.data.model.AVATAR_ART_PX
import com.music.bitchord.data.model.CARD_ART_PX
import com.music.bitchord.data.model.HEADER_ART_PX
import com.music.bitchord.data.model.ROW_ART_PX
import com.music.bitchord.data.model.artworkAt
import com.music.bitchord.ui.components.prefetchArtwork
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.model.DjSetCategory
import com.music.bitchord.data.model.LiveStation
import com.music.bitchord.data.model.SongMenu
import com.music.bitchord.data.model.SubscriptionState
import com.music.bitchord.data.model.TrackFilter
import com.music.bitchord.data.model.UiState
import com.music.bitchord.data.model.UserPlaylist
import com.music.bitchord.data.model.SearchHistoryEntity
import com.music.bitchord.data.model.EntityType
import com.music.bitchord.data.settings.SearchHistory
import com.music.bitchord.download.Downloads
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import com.music.bitchord.data.sources.AddonSource
import com.music.bitchord.data.sources.SourceRegistry
import com.music.bitchord.data.sources.SourceResolver
import com.music.bitchord.data.sources.TrackMatcher
import com.music.bitchord.playback.AudioCache
import com.music.bitchord.playback.BoundedContextRequests
import com.music.bitchord.playback.contextEntryKey
import com.music.bitchord.ui.screens.CACHE_FOLDER_BROWSE_ID
import com.music.bitchord.ui.screens.prewarmExploreAffinity
import com.music.bitchord.data.LocalGroup
import com.music.bitchord.data.LocalGroups
import com.music.bitchord.data.OfflinePlaylists
import com.music.bitchord.data.matchesSearch
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

/** What the Search tab searches: YouTube Music, or the Local Music folder on this device. */
enum class SearchSource { YOUTUBE, LIBRARY, ADDONS }

class MainViewModel(app: Application) : AndroidViewModel(app) {

    private val authStore = AuthStore(app)

    // Process-wide, so the playback service offers Like on the same tracks.
    private val _signedIn = SignedIn.state(app)
    val signedIn: StateFlow<Boolean> = _signedIn.asStateFlow()

    private val _home = MutableStateFlow<UiState<List<HomeShelf>>>(UiState.Loading)
    val home: StateFlow<UiState<List<HomeShelf>>> = _home.asStateFlow()

    /**
     * Token for the next page of Home shelves; null once there's nothing
     * more. Declared here rather than by [loadMoreHome] because [init] calls
     * [loadHome] synchronously up to its first suspension point — a property
     * declared after [init] would still be null when that runs.
     */
    private var homeContinuation: String? = null

    /** Titles already on screen, so a later page can't repeat a shelf. */
    private val homeSeenTitles = mutableSetOf<String>()

    private val _homeLoadingMore = MutableStateFlow(false)

    /**
     * Requests still filling out the first Play page. The core feed and each
     * supplement browse run in parallel and publish as they land, so the list
     * goes Success while several shelves are still on the wire — counted here
     * so the feed can say more is coming instead of just ending mid-load.
     */
    private val _homePendingShelves = MutableStateFlow(0)

    /** True whenever shelves are still due at the end of the feed, from either source. */
    val homeLoadingMore: StateFlow<Boolean> =
        combine(_homeLoadingMore, _homePendingShelves) { paging, pending -> paging || pending > 0 }
            .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    private val _homeRecentlyPlayedLoading = MutableStateFlow(false)
    val homeRecentlyPlayedLoading: StateFlow<Boolean> = _homeRecentlyPlayedLoading.asStateFlow()
    private val homeLoadGeneration = AtomicLong(0L)
    private var homePagedThisGeneration = false

    /**
     * Home's "Top Picks for You" row: null until built, empty if there was
     * nothing to build it from. Declared ahead of [init] for the same reason
     * as [homeContinuation] — [loadHome] reaches it synchronously.
     */
    private val _topPicks = MutableStateFlow<List<TopPick>?>(null)
    val topPicks: StateFlow<List<TopPick>?> = _topPicks.asStateFlow()
    private val _topPicksLoading = MutableStateFlow(false)
    val topPicksLoading: StateFlow<Boolean> = _topPicksLoading.asStateFlow()
    private var topPicksJob: Job? = null

    /**
     * Whether Home has been given its first look: the saved feed and Top Picks
     * read off disk together, or the skeleton when nothing was saved. The
     * activity holds its first frame until then, so Home is drawn once, whole,
     * instead of a frame of skeleton and then the rows landing one by one.
     */
    private val _homeReady = MutableStateFlow(false)
    val homeReady: StateFlow<Boolean> = _homeReady.asStateFlow()

    /**
     * Covers already asked of Coil for Home. The first page is published in
     * pieces as its requests land, and each piece used to re-ask for the covers
     * of every shelf before it.
     */
    private val prefetchedHomeArt: MutableSet<String> = java.util.concurrent.ConcurrentHashMap.newKeySet()

    private val _explore = MutableStateFlow<UiState<List<MoodGenreSection>>>(UiState.Loading)
    val explore: StateFlow<UiState<List<MoodGenreSection>>> = _explore.asStateFlow()

    private val _charts = MutableStateFlow<UiState<List<HomeShelf>>>(UiState.Loading)
    val charts: StateFlow<UiState<List<HomeShelf>>> = _charts.asStateFlow()

    private val chartsPrefs: android.content.SharedPreferences by lazy {
        getApplication<Application>().getSharedPreferences("charts_preferences", android.content.Context.MODE_PRIVATE)
    }

    private fun detectInitialChartsRegion(): String? {
        chartsPrefs.getString("charts_region", null)?.let { return it }
        chartsPrefs.getString("detected_ip_region", null)?.let { cached ->
            YtMusicRepository.setCachedRegion(cached)
        }
        return null // null indicates Automatic (YouTube / IP) detection mode
    }

    private suspend fun resolveEffectiveGeoRegion(): String {
        chartsPrefs.getString("detected_ip_region", null)?.let { return it }
        val fresh = YtMusicRepository.resolveGeoRegion()
        if (!fresh.isNullOrBlank()) {
            chartsPrefs.edit().putString("detected_ip_region", fresh).apply()
            return fresh
        }
        return "AR"
    }

    private val _chartsRegion = MutableStateFlow<String?>(detectInitialChartsRegion())
    val chartsRegion: StateFlow<String?> = _chartsRegion.asStateFlow()

    private val _newReleases = MutableStateFlow<UiState<List<HomeShelf>>>(UiState.Loading)
    val newReleases: StateFlow<UiState<List<HomeShelf>>> = _newReleases.asStateFlow()

    private val _selectedMoodGenre = MutableStateFlow<MoodGenre?>(null)
    val selectedMoodGenre: StateFlow<MoodGenre?> = _selectedMoodGenre.asStateFlow()

    private val _moodGenreShelves = MutableStateFlow<UiState<List<HomeShelf>>>(UiState.Loading)
    val moodGenreShelves: StateFlow<UiState<List<HomeShelf>>> = _moodGenreShelves.asStateFlow()

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private val _results = MutableStateFlow<UiState<List<SearchResult>>?>(null)
    val results: StateFlow<UiState<List<SearchResult>>?> = _results.asStateFlow()

    /** The mixed YouTube Music result page is the fast, useful default. */
    private val _filter = MutableStateFlow(SearchFilter.ALL)
    val filter: StateFlow<SearchFilter> = _filter.asStateFlow()

    /**
     * True only when the active search query has genuine continuous DJ sets / enganchados.
     * Controls whether the dynamic DJ Sets chip appears between Videos and Albums.
     */
    private val _djSetsAvailable = MutableStateFlow(false)
    val djSetsAvailable: StateFlow<Boolean> = _djSetsAvailable.asStateFlow()
    private var djSetProbeJob: Job? = null
    private var lastProbedDjQuery: String = ""

    private val _searchLoadingMore = MutableStateFlow(false)
    val searchLoadingMore: StateFlow<Boolean> = _searchLoadingMore.asStateFlow()

    /** Increments once per first-page request so the UI can reset its list. */
    private val _searchScrollReset = MutableStateFlow(0)
    val searchScrollReset: StateFlow<Int> = _searchScrollReset.asStateFlow()

    /** True while a committed search is in flight — gates suggestion/media callbacks. */
    private var searchSubmitted = false

    /**
     * What the search page offers while a query is being typed, led by the
     * query itself.
     *
     * Non-empty *is* the signal that the field is mid-edit, so the screen
     * needs no second flag: these rows are shown in place of the results
     * whenever there are any, and cleared the moment a search is actually run
     * — see [submitSearch], [searchFor].
     *
     * Element 0 is always the raw text as typed. It's put there by the
     * keystroke itself rather than taken from the response, so the row the
     * thumb is already heading for is correct before the network answers, and
     * stays correct if it never does — YouTube's list never contains the
     * half-typed text, only completions of it.
     */
    private val _suggestions = MutableStateFlow<List<String>>(emptyList())
    val suggestions: StateFlow<List<String>> = _suggestions.asStateFlow()

    /**
     * Live media results shown alongside typeahead suggestions. Populated by a
     * lightweight search that runs in parallel with text completions; the UI
     * renders these as playable track cards and browse items below the text
     * suggestion rows. Cleared when the user commits to a search or empties
     * the field.
     */
    private val _typeaheadResults = MutableStateFlow<List<SearchResult>>(emptyList())
    val typeaheadResults: StateFlow<List<SearchResult>> = _typeaheadResults.asStateFlow()

    /** Where the Search tab looks — see [setSearchSource]. */
    private val _searchSource = MutableStateFlow(SearchSource.YOUTUBE)
    val searchSource: StateFlow<SearchSource> = _searchSource.asStateFlow()

    /**
     * The Addons source's answer for the submitted query: every enabled addon
     * searched at once and their rows interleaved. Null until something has
     * been submitted. These songs carry source track keys, so a tap plays the
     * addon's own stream with no YouTube lookup in between.
     */
    private val _addonResults = MutableStateFlow<UiState<List<Song>>?>(null)
    val addonResults: StateFlow<UiState<List<Song>>?> = _addonResults.asStateFlow()
    private var addonSearchJob: Job? = null

    /** The words typed into the Addons search before, newest first. */
    val addonSearchHistory: StateFlow<List<String>> = SearchHistory.addonRecent

    fun removeAddonSearch(query: String) = SearchHistory.removeAddonQuery(query)

    fun clearAddonSearchHistory() = SearchHistory.clearAddonQueries()

    /** Every track in the Local Music folder, read when the Library source is picked. */
    private val _librarySongs = MutableStateFlow<UiState<List<Song>>>(UiState.Loading)

    /**
     * The Library source's answer for the current query: the Local Music
     * folder narrowed by the same match its own filter box uses, so the two
     * places never disagree about what is on the device. Null while the field
     * is empty — there is nothing asked yet.
     */
    val libraryResults: StateFlow<UiState<List<Song>>?> = combine(_librarySongs, _query) { state, query ->
        val term = query.trim()
        when {
            term.isEmpty() -> null
            state is UiState.Success -> UiState.Success(state.data.filter { it.matchesSearch(term) })
            else -> state
        }
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    // The search pipeline's own state. Declared here, above [init], because
    // that is where the collector is started from and a property declared
    // below it would still be null when it runs. See [startSearchPipeline].

    /**
     * Buffered so an emission is never lost to a collector that happens to be
     * mid-search, and [BufferOverflow.DROP_OLDEST] because when two arrive
     * together the later one is the one meant.
     */
    private val searchRequests = MutableSharedFlow<SearchRequest>(
        extraBufferCapacity = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )

    /**
     * The same arrangement as [searchRequests], for the typeahead — where the
     * drop policy earns its keep rather than just being safe: this one really
     * does take a keystroke each, and a fast typist's backlog should collapse
     * to the prefix they ended on instead of being worked through a letter at
     * a time.
     */
    private val suggestRequests = MutableSharedFlow<String>(
        extraBufferCapacity = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )

    private val newestRequestId = AtomicLong(0L)

    /**
     * Results of recent searches, so a query searched before is answered
     * without asking again. That covers the two ways a query is repeated most:
     * a filter tab, which re-runs the same text against a different tab and
     * then usually goes back, and a term tapped out of the recent searches.
     *
     * Its other half is [prefixMatch], which is what the typeahead makes worth
     * keeping: picking "coldplay yellow" off a list is normally preceded by
     * having searched "coldplay", and those results are close enough to leave
     * up for the moment the narrower one takes rather than blanking the page
     * to a spinner.
     */
    private data class SearchCacheEntry(
        val rows: List<SearchResult>,
        val continuation: String?,
        val cachedAtMs: Long = System.currentTimeMillis(),
    )

    private data class SearchSession(
        val key: String,
        val requestId: Long,
        val filter: SearchFilter,
        val continuation: String?,
    )

    private val searchCache = LruCache<String, SearchCacheEntry>(SEARCH_CACHE_ENTRIES)
    private var searchSession: SearchSession? = null

    /** Whether the listener has scrolled or tapped the current results; see [onSearchResultsTouched]. */
    @Volatile
    private var searchTouched = false
    private var searchPrefetchJob: Job? = null
    private var artistSongsPrefetchJob: Job? = null
    private var linkResolveJob: Job? = null
    private var resolvingLinkQuery: String? = null

    /** Synced lyrics for whatever is playing; null while unknown or absent. */
    private val _lyrics = MutableStateFlow<List<LyricLine>?>(null)
    val lyrics: StateFlow<List<LyricLine>?> = _lyrics.asStateFlow()

    /** Which of the four databases [lyrics] came from, for the panel's credit. */
    private val _lyricsSource = MutableStateFlow<LyricsSource?>(null)
    val lyricsSource: StateFlow<LyricsSource?> = _lyricsSource.asStateFlow()

    /**
     * Whether the lookup for the current track has finished. [lyrics] alone
     * can't tell "still looking" apart from "looked, found nothing" — both
     * are null — and the player needs that distinction to show "Lyrics not
     * available" only once it actually means that.
     */
    private val _lyricsChecked = MutableStateFlow(false)
    val lyricsChecked: StateFlow<Boolean> = _lyricsChecked.asStateFlow()

    private var lyricsJob: Job? = null
    private val manualLyricsJobs = mutableMapOf<LyricsSource, Job>()

    private val _lyricsProviderStates = MutableStateFlow(
        LyricsSource.entries.associateWith { LyricsProviderState.NOT_FETCHED },
    )
    val lyricsProviderStates: StateFlow<Map<LyricsSource, LyricsProviderState>> =
        _lyricsProviderStates.asStateFlow()

    /** Completed hits are retained for the playing track so choosing one is instant. */
    private val lyricsProviderResults = ConcurrentHashMap<LyricsSource, LyricsRepository.Result>()

    private data class LyricsRequest(
        val videoId: String,
        val title: String,
        val artist: String,
        val durationMs: Long,
        val album: String?,
    )

    private var currentLyricsRequest: LyricsRequest? = null
    private var lyricsGeneration = 0L
    private var selectedLyricsSource: LyricsSource? = null

    /**
     * What the loaded lyrics are for. Both the track *and* the settings that
     * chose them, so switching a source on or off re-runs the lookup rather
     * than leaving the last answer sitting on a player that would now find a
     * different one.
     */
    private var lyricsFor: List<Any>? = null

    /**
     * Called as the playing track changes; cheap no-op when already loaded.
     *
     * [localUri] is the file this track plays from when it is on the device,
     * and it is tried before the network: a downloaded track had its lyrics
     * fetched once already and written into its own file (see `LyricsTag`), so
     * asking the same servers again is a round trip to arrive at a string that
     * is on disk — and one that fails outright with the connection off, which
     * is what made a downloaded song show nothing offline.
     */
    fun loadLyrics(
        videoId: String,
        title: String,
        artist: String,
        durationMs: Long,
        album: String? = null,
        localUri: String? = null,
        /** A broadcast: hours of songs under one title, with no lyrics to match. */
        live: Boolean = false,
    ) {
        val sources = if (AppSettings.syncedLyrics.value && !live) {
            AppSettings.lyricsSources.value
        } else {
            emptySet()
        }
        val key = lyricsLookupKey(
            videoId, sources, AppSettings.lyricsSourceOrder.value, AppSettings.prioritizeSyllableSync.value,
        )
        if (lyricsFor == key) return
        // The duration lands a beat after the track, and a database match needs
        // it. Turned away here rather than inside the job below: claiming the
        // lookup first and giving it up asynchronously means the very re-trigger
        // that carries the duration can arrive while the claim still stands, be
        // dropped as a duplicate, and leave the track marked as being looked up
        // by nobody — which is what left a paused track loading for ever, since
        // pausing is when the duration is most likely to arrive a frame late.
        if (localUri == null && durationMs <= 0L) return
        lyricsFor = key
        lyricsGeneration += 1
        val generation = lyricsGeneration
        currentLyricsRequest = LyricsRequest(videoId, title, artist, durationMs, album)
        selectedLyricsSource = null
        manualLyricsJobs.values.forEach(Job::cancel)
        manualLyricsJobs.clear()
        lyricsProviderResults.clear()
        _lyricsProviderStates.value =
            LyricsSource.entries.associateWith { LyricsProviderState.NOT_FETCHED }
        _lyrics.value = null
        _lyricsSource.value = null
        lyricsJob?.cancel()
        if (sources.isEmpty()) {
            // Switched off, or every source unticked. Nothing to look up, and
            // nothing to say about it — the player drops the lyric strip
            // rather than reporting a track with no lyrics.
            _lyricsChecked.value = true
            return
        }
        _lyricsChecked.value = false
        lyricsJob = viewModelScope.launch {
            // The file first, and without the duration gate below: a length is
            // only needed to *match* a track against a stranger's database, and
            // nothing is being matched here — these lyrics were written into
            // this exact file, for this exact recording.
            if (localUri != null) {
                EmbeddedLyrics.forUri(getApplication(), localUri)?.let { embedded ->
                    _lyrics.value = embedded
                    // No source to name: what the file records is the lyrics,
                    // not which of the eight services they came from months ago.
                    _lyricsSource.value = null
                    _lyricsChecked.value = true
                    return@launch
                }
            }
            if (durationMs <= 0L) {
                // Duration arrives a beat after the track does; wait for it.
                lyricsFor = null
                return@launch
            }
            val found = LyricsRepository.lyrics(
                videoId, title, artist, durationMs, album, sources,
                AppSettings.lyricsSourceOrder.value, AppSettings.prioritizeSyllableSync.value,
                onSourceStarted = { source -> providerStarted(generation, source) },
                onSourceResult = { source, result ->
                    providerFinished(generation, source, result)
                },
                onSourceCancelled = { source -> providerCancelled(generation, source) },
            )
            val selected = selectedLyricsSource?.let(lyricsProviderResults::get) ?: found
            _lyrics.value = selected?.lines
            _lyricsSource.value = selected?.source
            _lyricsChecked.value = true
        }
    }

    /**
     * Selects a provider from the player drawer. Completed hits are applied
     * from memory; misses are inert; only an untouched provider goes online.
     */
    fun selectLyricsProvider(source: LyricsSource) {
        val request = currentLyricsRequest ?: return
        when (_lyricsProviderStates.value[source]) {
            LyricsProviderState.FOUND -> {
                selectedLyricsSource = source
                lyricsProviderResults[source]?.let(::showLyricsResult)
            }
            LyricsProviderState.FETCHING -> {
                // Apply it as soon as the already-running automatic attempt completes.
                selectedLyricsSource = source
            }
            LyricsProviderState.NOT_FETCHED, null -> {
                selectedLyricsSource = source
                fetchLyricsProvider(request, lyricsGeneration, source)
            }
            LyricsProviderState.NOT_FOUND -> Unit
        }
    }

    private fun fetchLyricsProvider(
        request: LyricsRequest,
        generation: Long,
        source: LyricsSource,
    ) {
        if (manualLyricsJobs[source]?.isActive == true) return
        manualLyricsJobs[source] = viewModelScope.launch {
            LyricsRepository.lyrics(
                videoId = request.videoId,
                title = request.title,
                artist = request.artist,
                durationMs = request.durationMs,
                album = request.album,
                sources = setOf(source),
                order = listOf(source),
                prioritizeSyllableSync = false,
                onSourceStarted = { provider -> providerStarted(generation, provider) },
                onSourceResult = { provider, result ->
                    providerFinished(generation, provider, result)
                },
                onSourceCancelled = { provider -> providerCancelled(generation, provider) },
            )
        }
    }

    private fun providerStarted(generation: Long, source: LyricsSource) {
        if (generation != lyricsGeneration) return
        _lyricsProviderStates.update { it + (source to LyricsProviderState.FETCHING) }
    }

    private fun providerFinished(
        generation: Long,
        source: LyricsSource,
        result: LyricsRepository.Result?,
    ) {
        if (generation != lyricsGeneration) return
        if (result == null) {
            _lyricsProviderStates.update { it + (source to LyricsProviderState.NOT_FOUND) }
            return
        }
        lyricsProviderResults[source] = result
        _lyricsProviderStates.update { it + (source to LyricsProviderState.FOUND) }
        if (selectedLyricsSource == source) showLyricsResult(result)
    }

    private fun providerCancelled(generation: Long, source: LyricsSource) {
        if (generation != lyricsGeneration) return
        _lyricsProviderStates.update { states ->
            if (states[source] == LyricsProviderState.FETCHING) {
                states + (source to LyricsProviderState.NOT_FETCHED)
            } else {
                states
            }
        }
        // A tap may have selected a provider while the priority race was still
        // using it. If that race then cancels the loser, honour the tap with a
        // dedicated request instead of leaving the row stuck at "Fetching".
        if (selectedLyricsSource == source) {
            currentLyricsRequest?.let { fetchLyricsProvider(it, generation, source) }
        }
    }

    private fun showLyricsResult(result: LyricsRepository.Result) {
        _lyrics.value = result.lines
        _lyricsSource.value = result.source
        _lyricsChecked.value = true
    }

    private fun activeSessionAccount(): Account? =
        authStore.activeSession?.let { session ->
            val profile = session.profiles.firstOrNull { it.profileId == (authStore.activeProfileId ?: session.activeProfileId) }
                ?: session.profiles.firstOrNull()
            Account(
                name = profile?.name?.ifBlank { null } ?: session.name,
                email = profile?.handle?.ifBlank { null } ?: session.email,
                thumbnailUrl = profile?.avatar.artworkAt(AVATAR_ART_PX),
            ).takeIf { it.name.isNotBlank() || !it.thumbnailUrl.isNullOrBlank() }
        }

    private val _account = MutableStateFlow<Account?>(activeSessionAccount())
    val account: StateFlow<Account?> = _account.asStateFlow()

    /**
     * The channels this login can act as. Empty until the picker asks for
     * them — it is one more request per sign-in and nothing else on the
     * settings page needs the answer.
     */
    private val _channels = MutableStateFlow<List<AccountChannel>>(emptyList())
    val channels: StateFlow<List<AccountChannel>> = _channels.asStateFlow()

    private val _channelsLoading = MutableStateFlow(false)
    val channelsLoading: StateFlow<Boolean> = _channelsLoading.asStateFlow()

    /**
     * The chosen channel's [AccountChannel.key], or null while the app is
     * acting as whichever channel YouTube Music serves by default.
     */
    private val _selectedChannelKey = MutableStateFlow(
        authStore.activeSession?.activeProfileId ?: authStore.channelPageId ?: authStore.channelDataSyncId,
    )
    val selectedChannelKey: StateFlow<String?> = _selectedChannelKey.asStateFlow()

    private val _selectedChannelName = MutableStateFlow(
        authStore.activeSession?.profiles?.firstOrNull { it.profileId == authStore.activeProfileId }?.name
            ?: authStore.channelName,
    )
    val selectedChannelName: StateFlow<String?> = _selectedChannelName.asStateFlow()

    /** Source of truth for Google sessions and their YouTube identities. */
    private val _googleAccounts = MutableStateFlow(authStore.sessions)
    val googleAccounts: StateFlow<List<GoogleAccountSession>> = _googleAccounts.asStateFlow()
    private val _activeAccountId = MutableStateFlow(authStore.activeSession?.accountId)
    val activeAccountId: StateFlow<String?> = _activeAccountId.asStateFlow()

    private val _accountSwitching = MutableStateFlow(false)
    val accountSwitching: StateFlow<Boolean> = _accountSwitching.asStateFlow()
    private val _activeProfileId = MutableStateFlow(authStore.activeProfileId)
    val activeProfileId: StateFlow<String?> = _activeProfileId.asStateFlow()

    private val _history = MutableStateFlow<UiState<List<Song>>>(UiState.Loading)
    val history: StateFlow<UiState<List<Song>>> = _history.asStateFlow()

    private val _library = MutableStateFlow<UiState<LibraryPage>>(UiState.Loading)
    val library: StateFlow<UiState<LibraryPage>> = _library.asStateFlow()

    /** In-memory cache is partitioned by account and profile; it is never shared. */
    private data class ListenerSnapshot(
        val account: Account?, val library: UiState<LibraryPage>,
        val history: UiState<List<Song>>, val playlists: List<UserPlaylist>,
        val owned: Map<String, Boolean>,
    )
    private val listenerCache = mutableMapOf<String, ListenerSnapshot>()

    /**
     * Album / artist / playlist pages, as a stack — opening an artist from an
     * album page and pressing back returns to the album, not to search.
     */
    private val _detailStack = MutableStateFlow<List<DetailPage>>(emptyList())
    val detailStack: StateFlow<List<DetailPage>> = _detailStack.asStateFlow()

    /**
     * The app's back stack: the routes pushed over the tabs, interleaved with
     * [detailStack]. Held here so it survives a configuration change along
     * with the release pages it is ordered against.
     */
    val navigator = AppNavigator(
        detailDepth = { _detailStack.value.size },
        popDetail = ::closeDetail,
        clearDetails = ::clearDetail,
    )

    /** UI-side continuation fetches that can be handed to the playback service. */
    private val fillInJobs = mutableMapOf<String, Job>()

    private val _releaseLibrary = MutableStateFlow<Map<String, LibraryState>>(emptyMap())

    /**
     * Library state of releases that are only a card on some page — the artist
     * page's top release — keyed by browse id. They have no page of their own on
     * the stack to carry it, so it is read off the release and kept here.
     */
    val releaseLibrary: StateFlow<Map<String, LibraryState>> = _releaseLibrary.asStateFlow()

    /** Reads whether the release [browseId] is saved, once; a no-op if already known. */
    fun loadReleaseLibrary(browseId: String) {
        if (browseId in _releaseLibrary.value) return
        viewModelScope.launch {
            YtMusicRepository.releaseLibraryState(browseId).getOrNull()?.let { state ->
                _releaseLibrary.value += (browseId to state)
            }
        }
    }

    /** Saves the release [browseId] to the library or takes it out, as [toggleLibrary] does for a page. */
    fun toggleReleaseLibrary(browseId: String) {
        if (!requireSignIn()) return
        viewModelScope.launch {
            val current = _releaseLibrary.value[browseId]
                ?: YtMusicRepository.releaseLibraryState(browseId).getOrNull()
                ?: return@launch
            val target = !current.saved
            _releaseLibrary.value += (browseId to current.copy(saved = target))
            if (YtMusicRepository.setSaved(current.playlistId, target).isSuccess) {
                libraryStale = true
            } else {
                _releaseLibrary.value += (browseId to current)
            }
        }
    }


    /** Set once per launch if GitHub has a release newer than this build. */
    val updateAvailable: StateFlow<AppUpdateChecker.UpdateInfo?> = AppUpdateChecker.available

    // ---- Ratings, library and playlists -------------------------------------

    /**
     * Ratings this session has set, which win over whatever the library feed
     * last said.
     *
     * Kept apart from the library rather than folded into it because the two
     * answer different questions: Liked Music is what YouTube knew when the
     * page was fetched, and this is what the user has done since. Layering
     * them ([likeStatuses]) means a tap shows immediately without the library
     * having to be re-fetched, and a later refresh can't undo it.
     */
    /** Every rating known for this account: the library's, then this session's. */
    val likeStatuses: StateFlow<Map<String, LikeStatus>> =
        combine(_library, LikeState.overrides) { library, overrides ->
            val liked = (library as? UiState.Success)?.data?.likedSongs
                ?.associate { it.videoId to LikeStatus.LIKE }
                .orEmpty()
            liked + overrides
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    fun likeStatusOf(videoId: String): LikeStatus =
        likeStatuses.value[videoId] ?: LikeStatus.INDIFFERENT

    /**
     * Sets (or clears) the thumbs rating on [videoId].
     *
     * Written to the screen first and rolled back if YouTube refuses. A rating
     * is a one-tap, low-stakes action taken while a song is playing; waiting
     * on a round trip before the heart fills reads as the tap not having
     * registered, and people tap again.
     */
    fun setLike(videoId: String, status: LikeStatus) {
        if (!requireSignIn()) return
        val previous = likeStatusOf(videoId)
        if (previous == status) return
        LikeState.set(videoId, status)
        viewModelScope.launch {
            YtMusicRepository.rate(videoId, status).fold(
                onSuccess = {
                    // Liked Music is now out of date either way.
                    libraryStale = true
                    if (status != LikeStatus.LIKE) dropFromLikedLists(videoId)
                    // Clearing the heart means forgetting the song, not
                    // demoting it — see [forgetFromLibrary].
                    val unliked = previous == LikeStatus.LIKE &&
                        status == LikeStatus.INDIFFERENT
                    if (unliked) forgetFromLibrary(videoId)
                },
                onFailure = {
                    LikeState.set(videoId, previous)
                },
            )
        }
    }

    /**
     * Takes an un-liked track out of the library as well, and reports whether
     * it did.
     *
     * Liking and saving are two independent flags on YouTube's side, and
     * clearing only the first leaves the song saved — still feeding the
     * Library tab's Artists shelf, still in the library feeds, with nowhere
     * left in this app to reach it and finish the job. Clearing the heart
     * reads as "forget this song", so it clears both.
     *
     * The token is fetched here rather than taken from [songMenu] because the
     * heart in the player never opens a menu, so there is often nothing
     * cached to take. One extra request, on an action nobody performs in bulk.
     * A song that was never saved has no removal token and this is a no-op.
     */
    private suspend fun forgetFromLibrary(videoId: String): Boolean {
        val menu = YtMusicRepository.songMenu(videoId).getOrNull() ?: return false
        val token = menu.removeFromLibraryToken?.takeIf { menu.inLibrary } ?: return false
        if (YtMusicRepository.setLibraryStatus(token).isFailure) return false
        // The menu may be the one on screen; don't leave it offering a
        // removal that has already happened.
        _songMenu.value = _songMenu.value?.copy(inLibrary = false)
        return true
    }

    /**
     * Takes an un-liked track out of the lists that exist *because* it was
     * liked — the Library tab's Liked Music section, and the Liked Music page
     * itself if it happens to be open.
     *
     * Marking the library stale isn't enough on its own: that only acts when
     * the tab is next opened, and un-liking is nearly always done from inside
     * one of these two lists, looking straight at the row. Leaving it there
     * reads as the tap not having worked — the menu says "Like" again while
     * the song sits in Liked Music.
     *
     * Only ever removes. A track liked from somewhere else doesn't get spliced
     * into a list that YouTube orders for itself; the next fetch places it.
     */
    private fun dropFromLikedLists(videoId: String) {
        val library = (_library.value as? UiState.Success)?.data
        if (library != null && library.likedSongs.any { it.videoId == videoId }) {
            _library.value = UiState.Success(
                library.copy(likedSongs = library.likedSongs.filterNot { it.videoId == videoId }),
            )
        }
        _detailStack.value = _detailStack.value.map { page ->
            val songs = (page.songs as? UiState.Success)?.data
            if (page.browseId != YtMusicRepository.LIKED_MUSIC || songs == null) {
                page
            } else {
                page.copy(songs = UiState.Success(songs.filterNot { it.videoId == videoId }))
            }
        }
    }

    /** The heart: liked becomes neutral, anything else becomes liked. */
    fun toggleLike(videoId: String) = setLike(
        videoId,
        if (likeStatusOf(videoId) == LikeStatus.LIKE) LikeStatus.INDIFFERENT else LikeStatus.LIKE,
    )

    /**
     * The player's star for [song]: [toggleLike] on whichever version of it
     * holds the rating — see [LikeState.ratedIdOf]. A track shown liked only
     * because it plays out of Liked Music has no rated id in hand; liking the
     * id it plays under would add a second like, so the version YouTube pairs
     * with it is asked for first and that is the one cleared.
     */
    fun toggleLikeOf(song: Song) {
        val known: (String) -> Boolean = { it in likeStatuses.value }
        val id = LikeState.ratedIdOf(song.videoId, known)
        if (known(id) || !LikeState.fromLikedMusic(song)) {
            toggleLike(id)
            return
        }
        if (!requireSignIn()) return
        viewModelScope.launch {
            val liked = runCatching { YtMusicRepository.pairedVersion(song) }.getOrNull() ?: song.videoId
            // What YouTube holds, so the change below is a clear, not a second like.
            LikeState.set(liked, LikeStatus.LIKE)
            if (liked != song.videoId) YtMusicRepository.pairVersions(listOf(liked, song.videoId))
            setLike(liked, LikeStatus.INDIFFERENT)
        }
    }

    /** As [toggleLike], for the thumb-down. */
    fun toggleDislike(videoId: String): LikeStatus? {
        if (!requireSignIn()) return null
        val previous = likeStatusOf(videoId)
        setLike(
            videoId,
            if (previous == LikeStatus.DISLIKE) {
                LikeStatus.INDIFFERENT
            } else {
                LikeStatus.DISLIKE
            },
        )
        return previous
    }

    private val trendingSavedPrefs: android.content.SharedPreferences by lazy {
        getApplication<Application>().getSharedPreferences("trending_saved_playlists", android.content.Context.MODE_PRIVATE)
    }

    fun isTrendingSaved(browseId: String): Boolean =
        trendingSavedPrefs.getBoolean(browseId, false)

    private fun setTrendingSaved(browseId: String, saved: Boolean) {
        trendingSavedPrefs.edit().putBoolean(browseId, saved).apply()
    }

    /**
     * Saves the album or playlist [browseId] to the library, or takes it out.
     *
     * Written to the screen first and rolled back if YouTube refuses, for the
     * same reason [setLike] is: it is one tap on a page the user is looking at,
     * and a control that waits on a round trip before it changes reads as a tap
     * that missed.
     *
     * A page with no [DetailPage.library] is one YouTube never offered to save
     * — a local page, an auto-playlist, a generated mix — and the UI has no
     * control on it to have been tapped, so this is a no-op rather than a guess.
     */
    fun toggleLibrary(browseId: String) {
        if (browseId.startsWith("charts:trending") || browseId.startsWith("topic:")) {
            val current = _detailStack.value.firstOrNull { it.browseId == browseId }?.library ?: return
            val target = !current.saved
            setTrendingSaved(browseId, target)
            setSavedOnPage(browseId, target)
            return
        }
        if (!requireSignIn()) return
        val current = _detailStack.value.firstOrNull { it.browseId == browseId }?.library ?: return
        val target = !current.saved
        setSavedOnPage(browseId, target)
        viewModelScope.launch {
            if (YtMusicRepository.setSaved(current.playlistId, target).isSuccess) {
                // The Library tab's Albums/Playlists shelf is now out of date.
                libraryStale = true
            } else {
                setSavedOnPage(browseId, current.saved)
            }
        }
    }

    /**
     * Subscribes to the artist page [browseId]'s channel, or unsubscribes.
     *
     * The release equivalent is [toggleLibrary], and this behaves the same way:
     * optimistic, rolled back on refusal, and a no-op on a page whose header
     * never offered a subscribe button — a signed-out response among them.
     */
    fun toggleSubscription(browseId: String) {
        if (!requireSignIn()) return
        val current = _detailStack.value
            .firstOrNull { it.browseId == browseId }?.subscription ?: return
        val target = !current.subscribed
        setSubscribedOnPage(browseId, target)
        viewModelScope.launch {
            if (YtMusicRepository.setSubscribed(current.channelId, target).isSuccess) {
                // The Library tab's Subscriptions shelf is now out of date.
                libraryStale = true
            } else {
                setSubscribedOnPage(browseId, current.subscribed)
            }
        }
    }

    /** As [setSavedOnPage], for the artist header's subscribe button. */
    private fun setSubscribedOnPage(browseId: String, subscribed: Boolean) {
        _detailStack.value = _detailStack.value.map { page ->
            val subscription = page.subscription
            if (page.browseId != browseId || subscription == null) {
                page
            } else {
                page.copy(subscription = subscription.copy(subscribed = subscribed))
            }
        }
    }

    /**
     * Restates whether a page is saved. By id rather than by index: the user may
     * have pushed or popped pages while the write was in flight.
     */
    private fun setSavedOnPage(browseId: String, saved: Boolean) {
        _detailStack.value = _detailStack.value.map { page ->
            val library = page.library
            if (page.browseId != browseId || library == null) {
                page
            } else {
                page.copy(library = library.copy(saved = saved))
            }
        }
    }

    /**
     * The open track menu's account state, or null while it is still being
     * fetched. Only one menu can be open at a time, so one slot is enough.
     */
    private val _songMenu = MutableStateFlow<SongMenu?>(null)
    val songMenu: StateFlow<SongMenu?> = _songMenu.asStateFlow()

    private var songMenuJob: Job? = null

    /** In-flight liked-library continuation sync — see [syncLikedMusic]. */
    private var likedSyncJob: Job? = null

    /**
     * Loads the account state behind an opening track menu — the library
     * tokens, and any rating the response happens to state.
     *
     * The rating is only ever taken when it *adds* something: a LIKE or a
     * DISLIKE the library couldn't have told us, such as a disliked track or
     * one liked past the tenth page of Liked Music. An INDIFFERENT is
     * discarded.
     *
     * That asymmetry is not fussiness. This lookup reads a watch queue, and a
     * watch queue routinely renders a liked track with no rating on it at all;
     * believing that silence downgraded songs sitting in Liked Music to
     * "not liked" a beat after their menu opened — the label changing under
     * the user, with no request sent and nothing removed.
     */
    fun loadSongMenu(videoId: String?) {
        songMenuJob?.cancel()
        _songMenu.value = null
        if (videoId == null || !_signedIn.value) return
        songMenuJob = viewModelScope.launch {
            val menu = YtMusicRepository.songMenu(videoId).getOrNull() ?: return@launch
            _songMenu.value = menu
            LikeState.rememberStated(videoId, menu.likeStatus)
        }
    }

    /** The account's own playlists, for the picker and the library tab. */
    private val _playlists = MutableStateFlow<List<UserPlaylist>>(emptyList())
    val playlists: StateFlow<List<UserPlaylist>> = _playlists.asStateFlow()

    private val _playlistsLoading = MutableStateFlow(false)
    val playlistsLoading: StateFlow<Boolean> = _playlistsLoading.asStateFlow()

    /** Re-fetched rather than cached for the session: playlists are edited here. */
    fun loadPlaylists() {
        if (!_signedIn.value || _playlistsLoading.value) return
        val identity = listenerKey()
        _playlistsLoading.value = true
        viewModelScope.launch {
            YtMusicRepository.userPlaylists().onSuccess {
                if (identity == listenerKey()) {
                    _playlists.value = it
                    if (!com.music.bitchord.data.spotify.SpotifySync.running &&
                        com.music.bitchord.data.spotify.LocalPlaylistExporter.states.value.values.none { state ->
                            state is com.music.bitchord.data.spotify.ExportState.Running ||
                                state is com.music.bitchord.data.spotify.ExportState.Queued
                        }
                    ) {
                        com.music.bitchord.data.spotify.YouTubeExportLedger.retainYoutubeIds(
                            it.mapTo(HashSet()) { playlist -> playlist.playlistId },
                        )
                    }
                }
            }
            if (identity == listenerKey()) _playlistsLoading.value = false
        }
    }

    /**
     * The library feed's Playlists shelf, rewritten by [edit].
     *
     * Every playlist edit has to do this by hand, because the library tab reads
     * `_library` and nothing else — [playlists] is the picker's list, not the
     * tab's — so a rename that only updated that list left the card on screen
     * still bearing the old name.
     *
     * Re-fetching instead is what this replaces, and it did not work: YouTube's
     * `FEmusic_liked_playlists` is eventually consistent, and a fetch fired the
     * moment an edit returns reliably answers with the state from *before* it.
     * So the edit was applied, the feed denied it, and the denial is what
     * reached the screen — the bug this exists to fix. The re-fetch still
     * happens, via [libraryStale], once the tab is next opened and the feed has
     * caught up.
     *
     * A shelf that isn't there yet is created by [edit] returning rows for it
     * (a first playlist has no shelf to add to), and one left empty is dropped —
     * see [LibraryScreen], which draws the create tile with or without a shelf.
     */
    private fun editPlaylistShelf(edit: (List<ShelfItem>) -> List<ShelfItem>) {
        val page = (_library.value as? UiState.Success)?.data ?: return
        val existing = page.shelves.firstOrNull { it.title == YtMusicRepository.PLAYLISTS_SHELF }
        val items = edit(existing?.items.orEmpty()).filterNot { DeviceGroup.isDeviceGroupPlaylist(it.title) }
        if (items == existing?.items) return
        val shelves = when {
            existing == null && items.isEmpty() -> return
            // No shelf yet: this is the account's first playlist, so the feed
            // has never had one to send. Leads the page, as the feed orders it.
            existing == null ->
                listOf(HomeShelf(YtMusicRepository.PLAYLISTS_SHELF, items)) + page.shelves
            // Emptied by deleting the last playlist. Dropped rather than left as
            // a heading over nothing; the create tile is drawn either way.
            items.isEmpty() -> page.shelves.filterNot { it === existing }
            else -> page.shelves.map { if (it === existing) existing.copy(items = items) else it }
        }
        _library.value = UiState.Success(page.copy(shelves = shelves))
    }

    /**
     * Restates a playlist's name everywhere it is currently drawn: its card in
     * the library, the picker's list, and its own open page — header and top
     * bar both, which read [DetailPage.title].
     */
    private fun setPlaylistTitle(playlist: UserPlaylist, title: String) {
        _playlists.value = _playlists.value.map {
            if (it.playlistId == playlist.playlistId) it.copy(title = title) else it
        }
        editPlaylistShelf { items ->
            items.map { if (it.browseId == playlist.browseId) it.copy(title = title) else it }
        }
        _detailStack.value = _detailStack.value.map {
            if (it.browseId == playlist.browseId) it.copy(title = title) else it
        }
    }

    /**
     * Adds [song] to every playlist in [playlists] — the picker's ticked rows —
     * and reports how each went, once, when they all have.
     *
     * Not optimistic, unlike a rating: the picker closes on the tap and there is
     * nothing left of it to update, and a playlist that shows a track it turned
     * out not to have taken is worse than one that shows it a moment late. The
     * playlist's own page is the exception — see [addOne].
     *
     * YouTube itself has no objection to a duplicate row, so whether the track
     * is already there is checked here, against the playlist's open page or a
     * fresh fetch of it, and a real duplicate is never sent.
     *
     * One at a time rather than all at once: each check reads the playlist it
     * is about, and a burst of parallel edits is exactly what YouTube answers
     * with a rate limit. The duplicate check is per playlist, so a track
     * already in one of them is skipped there and still added to the rest.
     */
    fun addToPlaylists(
        playlists: List<UserPlaylist>,
        song: Song,
        onResult: (added: Int, alreadyThere: Int, failed: Int) -> Unit = { _, _, _ -> },
    ) {
        if (playlists.isEmpty()) return
        // A playlist on the device takes the track with or without an account;
        // only the account's own ask for one.
        val (onDevice, onAccount) = playlists.partition {
            com.music.bitchord.data.spotify.LocalPlaylistStore.getPlaylist(it.playlistId) != null
        }
        val remote = if (onAccount.isNotEmpty() && !requireSignIn()) emptyList() else onAccount
        if (onDevice.isEmpty() && remote.isEmpty()) return
        viewModelScope.launch {
            val outcomes = onDevice.map { addToDevicePlaylist(it, song) } + remote.map { addOne(it, song) }
            onResult(
                outcomes.count { it == AddOutcome.ADDED },
                outcomes.count { it == AddOutcome.ALREADY_THERE },
                outcomes.count { it == AddOutcome.FAILED },
            )
        }
    }

    fun addSongsToPlaylists(
        playlists: List<UserPlaylist>,
        songs: List<Song>,
        onResult: (added: Int, alreadyThere: Int, failed: Int) -> Unit = { _, _, _ -> },
    ) {
        if (playlists.isEmpty() || songs.isEmpty()) return
        viewModelScope.launch {
            val videoIds = songs.map { it.videoId }
            var addedCount = 0
            var alreadyCount = 0
            var failedCount = 0
            playlists.forEach { playlist ->
                val local = com.music.bitchord.data.spotify.LocalPlaylistStore.getPlaylist(playlist.playlistId)
                if (local != null) {
                    // Nothing new for it means every track was in it already.
                    if (com.music.bitchord.data.spotify.LocalPlaylistStore.addSongs(local.id, songs) > 0) {
                        addedCount++
                    } else {
                        alreadyCount++
                    }
                } else if (authStore.isSignedIn) {
                    var allSuccess = true
                    videoIds.chunked(50).forEach { chunk ->
                        YtMusicRepository.addToPlaylist(playlist.playlistId, chunk).fold(
                            onSuccess = { addedMap ->
                                libraryStale = true
                                songs.forEach { s ->
                                    appendToOpenPlaylist(playlist.browseId, s, addedMap[s.videoId])
                                }
                            },
                            onFailure = {
                                allSuccess = false
                            },
                        )
                    }
                    if (allSuccess) addedCount++ else failedCount++
                }
            }
            onResult(addedCount, alreadyCount, failedCount)
        }
    }

    /**
     * Tells [onFound] each of [playlists] that already holds [song], as it finds out: the device's
     * own at once, the account's one read at a time (a list already open or kept costs nothing).
     */
    private val holdingEntries = HashMap<String, Song>()

    /** What each account playlist held when the picker last read it, so reopening it does not read them all again. */
    private val playlistReads = HashMap<String, Pair<Long, List<Song>>>()
    private val PLAYLIST_READ_TTL_MS = 5 * 60_000L

    /** Takes [song] out of each of [playlists] that holds it; told how many went and how many did not. */
    fun removeFromPlaylists(playlists: List<UserPlaylist>, song: Song, onResult: (removed: Int, failed: Int) -> Unit) {
        viewModelScope.launch {
            var removed = 0
            var failed = 0
            for (playlist in playlists) {
                if (com.music.bitchord.data.spotify.LocalPlaylistStore.getPlaylist(playlist.playlistId) != null) {
                    com.music.bitchord.data.spotify.LocalPlaylistStore.removeSong(playlist.playlistId, song.videoId)
                    removed++
                    continue
                }
                val entry = holdingEntries["${playlist.playlistId}|${song.videoId}"]
                val setVideoId = entry?.setVideoId
                if (setVideoId == null || !requireSignIn()) { failed++; continue }
                YtMusicRepository.removeFromPlaylist(playlist.playlistId, listOf(setVideoId to song.videoId)).fold(
                    onSuccess = {
                        libraryStale = true
                        playlistReads.remove(playlist.playlistId)
                        _detailStack.value = _detailStack.value.map { page ->
                            val songs = (page.songs as? UiState.Success)?.data
                            if (page.browseId != playlist.browseId || songs == null) page
                            else page.copy(songs = UiState.Success(songs.filterNot { it.setVideoId == setVideoId }))
                        }
                        removed++
                    },
                    onFailure = { failed++ },
                )
            }
            onResult(removed, failed)
        }
    }

    suspend fun findPlaylistsHolding(song: Song, playlists: List<UserPlaylist>, onFound: (String) -> Unit) {
        for (playlist in playlists) {
            val local = com.music.bitchord.data.spotify.LocalPlaylistStore.getPlaylist(playlist.playlistId)
            val songs = if (local != null) {
                local.songs
            } else {
                (_detailStack.value.firstOrNull { it.browseId == playlist.browseId }?.songs as? UiState.Success)?.data
                    ?: playlistReads[playlist.playlistId]?.takeIf { System.currentTimeMillis() - it.first < PLAYLIST_READ_TTL_MS }?.second
                    ?: YtMusicRepository.allSongs(playlist.browseId).getOrNull()
                        ?.also { playlistReads[playlist.playlistId] = System.currentTimeMillis() to it }
                    ?: continue
            }
            val entry = songs.firstOrNull { it.videoId == song.videoId } ?: continue
            holdingEntries["${playlist.playlistId}|${song.videoId}"] = entry
            onFound(playlist.playlistId)
        }
    }

    private enum class AddOutcome { ADDED, ALREADY_THERE, FAILED }

    /** [addOne] for a playlist in the app's own store: no request, no wait. */
    private fun addToDevicePlaylist(playlist: UserPlaylist, song: Song): AddOutcome {
        val added = com.music.bitchord.data.spotify.LocalPlaylistStore.addSongs(playlist.playlistId, listOf(song))
        return if (added > 0) AddOutcome.ADDED else AddOutcome.ALREADY_THERE
    }

    private suspend fun addOne(playlist: UserPlaylist, song: Song): AddOutcome {
        val openSongs = (_detailStack.value.firstOrNull { it.browseId == playlist.browseId }
            ?.songs as? UiState.Success)?.data
        val known = openSongs
            ?: YtMusicRepository.allSongs(playlist.browseId).getOrNull()
        if (known?.any { it.videoId == song.videoId } == true) return AddOutcome.ALREADY_THERE
        return YtMusicRepository.addToPlaylist(playlist.playlistId, listOf(song.videoId)).fold(
            onSuccess = { added ->
                libraryStale = true
                playlistReads.remove(playlist.playlistId)
                // The playlist's page may be open behind the picker — it is
                // reachable from a row's own menu on it — so the track goes
                // into it for the same reason [addSuggestedSong] does.
                appendToOpenPlaylist(playlist.browseId, song, added[song.videoId])
                Downloads.autoDownload(getApplication(), playlist.browseId, song)
                AddOutcome.ADDED
            },
            onFailure = { AddOutcome.FAILED },
        )
    }

    /**
     * Creates a playlist, seeded with [song] when the flow started from a
     * track's menu — one request, so it can't half-succeed into an empty
     * playlist the user has to add to again.
     */
    fun createPlaylist(
        title: String,
        privacy: PlaylistPrivacy,
        song: Song? = null,
        /** Told the new playlist's id once it exists, or null if it could not be made. */
        onResult: (String?) -> Unit = {},
    ) {
        val name = title.trim().ifBlank { text(R.string.new_playlist) }
        if (!requireSignIn()) {
            // No account: the playlist lives on this device, as the On Device shelf's do.
            val local = com.music.bitchord.data.spotify.LocalPlaylistStore.savePlaylist(name, listOfNotNull(song))
            onResult(local.browseId)
            return
        }
        viewModelScope.launch {
            YtMusicRepository.createPlaylist(
                title = name,
                privacy = privacy,
                videoIds = listOfNotNull(song?.videoId),
            ).fold(
                onSuccess = { playlistId ->
                    // Nothing to look up for a playlist this account has just
                    // made: it is the owner by construction, so its card is
                    // editable the moment it appears rather than one request
                    // after someone holds it.
                    setPlaylistOwned("VL$playlistId", true)
                    libraryStale = true
                    val created = UserPlaylist(
                        playlistId = playlistId,
                        title = name,
                        // Only what this request itself establishes. Both
                        // surfaces that draw it leave a blank one out, so an
                        // unseeded playlist gets a card of just its name rather
                        // than a guess at what the feed will call it.
                        subtitle = if (song != null) "1 song" else "",
                        thumbnailUrl = song?.thumbnailUrl,
                    )
                    // Drawn from what was just sent rather than waited for: the
                    // library feed does not have this playlist yet, and the
                    // fetch that used to run here answered without it — see
                    // [editPlaylistShelf]. Leads the shelf because it is the
                    // newest, which is the order the feed itself comes in.
                    _playlists.value = listOf(created) +
                        _playlists.value.filterNot { it.playlistId == created.playlistId }
                    editPlaylistShelf { items ->
                        listOf(
                            ShelfItem(
                                title = created.title,
                                subtitle = created.subtitle,
                                thumbnailUrl = created.thumbnailUrl,
                                videoId = null,
                                browseId = created.browseId,
                            ),
                        ) + items.filterNot { it.browseId == created.browseId }
                    }
                    onResult(playlistId)
                },
                onFailure = { onResult(null) },
            )
        }
    }

    fun createPlaylistWithVideoIds(
        title: String,
        privacy: PlaylistPrivacy,
        videoIds: List<String>,
        songs: List<Song> = emptyList(),
        forceLocal: Boolean = false,
        /**
         * [savedLocally] is true when the playlist went to this device, not YouTube Music.
         * [missing] songs were left out because YouTube Music refused every try to add them.
         */
        onResult: ((browseId: String?, title: String, savedLocally: Boolean, missing: Int) -> Unit)? = null,
    ) {
        val name = title.trim().ifBlank { text(R.string.new_playlist) }
        viewModelScope.launch {
            if (authStore.isSignedIn && !forceLocal) {
                val initialBatch = videoIds.take(50)
                YtMusicRepository.createPlaylist(
                    title = name,
                    privacy = privacy,
                    videoIds = initialBatch,
                ).fold(
                    onSuccess = { playlistId ->
                        // Each later batch is its own request; one that fails is
                        // tried again after a pause, and what still doesn't land is
                        // counted and said, not dropped without a word.
                        var missing = 0
                        videoIds.drop(50).chunked(50).forEach { chunk ->
                            if (!addBatchWithRetry(playlistId, chunk)) missing += chunk.size
                        }
                        setPlaylistOwned("VL$playlistId", true)
                        libraryStale = true
                        val created = UserPlaylist(
                            playlistId = playlistId,
                            title = name,
                            subtitle = songCountText(videoIds.size - missing),
                            thumbnailUrl = null,
                        )
                        _playlists.value = listOf(created) +
                            _playlists.value.filterNot { it.playlistId == created.playlistId }
                        editPlaylistShelf { items ->
                            listOf(
                                ShelfItem(
                                    title = created.title,
                                    subtitle = created.subtitle,
                                    thumbnailUrl = created.thumbnailUrl,
                                    videoId = null,
                                    browseId = created.browseId,
                                ),
                            ) + items.filterNot { it.browseId == created.browseId }
                        }
                        onResult?.invoke(created.browseId, created.title, false, missing)
                    },
                    onFailure = {
                        val local = com.music.bitchord.data.spotify.LocalPlaylistStore.savePlaylist(name, songs)
                        onResult?.invoke(local.browseId, local.title, true, 0)
                    },
                )
            } else {
                val local = com.music.bitchord.data.spotify.LocalPlaylistStore.savePlaylist(name, songs)
                onResult?.invoke(local.browseId, local.title, true, 0)
            }
        }
    }

    /**
     * Adds [videoIds] to [playlistId], trying again after a pause when the
     * connection drops or YouTube asks to slow down. Before a retry the playlist
     * is asked what it holds, so an add whose answer was lost isn't sent twice.
     * Returns whether the batch is there.
     */
    private suspend fun addBatchWithRetry(playlistId: String, videoIds: List<String>): Boolean {
        var pending = videoIds
        for ((attempt, wait) in (listOf(0L) + ADD_RETRY_WAITS_MS).withIndex()) {
            if (wait > 0) kotlinx.coroutines.delay(wait)
            if (attempt > 0) {
                val held = YtMusicRepository.playlistEntries("VL$playlistId").getOrNull()
                    ?.mapTo(HashSet()) { it.videoId }
                if (held != null) pending = pending.filter { it !in held }
                if (pending.isEmpty()) return true
            }
            val error = YtMusicRepository.addToPlaylist(playlistId, pending).exceptionOrNull() ?: return true
            val kind = com.music.bitchord.data.spotify.exportErrorKind(error)
            if (kind != com.music.bitchord.data.spotify.ExportErrorKind.NETWORK &&
                kind != com.music.bitchord.data.spotify.ExportErrorKind.RATE_LIMITED
            ) {
                return false
            }
        }
        return false
    }

    /**
     * Puts a playlist exported from this device on the account's own Playlists
     * list, or updates its song count, as the export goes. Called once per
     * batch, so the list fills while the export runs rather than after it.
     * The same two places [createPlaylistWithVideoIds] writes to on success.
     */
    fun upsertExportedPlaylist(playlistId: String, title: String, songCount: Int) {
        setPlaylistOwned("VL$playlistId", true)
        libraryStale = true
        val item = UserPlaylist(
            playlistId = playlistId,
            title = title,
            subtitle = songCountText(songCount),
            thumbnailUrl = _playlists.value.firstOrNull { it.playlistId == playlistId }?.thumbnailUrl,
        )
        _playlists.value = listOf(item) + _playlists.value.filterNot { it.playlistId == playlistId }
        editPlaylistShelf { items ->
            listOf(
                ShelfItem(
                    title = item.title,
                    subtitle = item.subtitle,
                    thumbnailUrl = item.thumbnailUrl,
                    videoId = null,
                    browseId = item.browseId,
                ),
            ) + items.filterNot { it.browseId == item.browseId }
        }
    }

    /**
     * Drops [song] from the playlist page it is being read on, and takes the
     * row out from under the reader rather than waiting for a re-fetch.
     */
    fun removeFromPlaylist(browseId: String, song: Song) {
        val setVideoId = song.setVideoId ?: return
        if (!requireSignIn()) return
        val playlistId = browseId.removePrefix("VL")
        viewModelScope.launch {
            YtMusicRepository.removeFromPlaylist(
                playlistId,
                listOf(setVideoId to song.videoId),
            ).fold(
                onSuccess = {
                    libraryStale = true
                    _detailStack.value = _detailStack.value.map { page ->
                        val songs = (page.songs as? UiState.Success)?.data
                        if (page.browseId != browseId || songs == null) {
                            page
                        } else {
                            page.copy(
                                songs = UiState.Success(
                                    songs.filterNot { it.setVideoId == setVideoId },
                                ),
                            )
                        }
                    }
                },
                onFailure = {},
            )
        }
    }

    /**
     * Adds one of [DetailPage.suggestedSongs] to the playlist it was suggested
     * for: out of that section, and into the track list above it.
     *
     * Both halves, because either alone is a worse answer than doing nothing.
     * Only removing it — which is what this used to do — reads as the track
     * having been discarded rather than added: it leaves the Suggested list and
     * turns up nowhere, and the playlist it was added to looks unchanged until
     * the page is closed and reopened. Only adding it would leave YouTube still
     * suggesting a track that is now in the playlist.
     *
     * The row goes in complete, per-entry id included, because
     * [YtMusicRepository.addToPlaylist] reports the one it was just filed
     * under — so "Remove from this playlist" works on it immediately rather
     * than after a re-fetch. A response that named no id still adds the row;
     * it just can't offer to take it back out yet.
     */
    fun addSuggestedSong(browseId: String, song: Song) {
        if (!requireSignIn()) return
        val playlistId = browseId.removePrefix("VL")
        viewModelScope.launch {
            YtMusicRepository.addToPlaylist(playlistId, listOf(song.videoId)).fold(
                onSuccess = { added ->
                    libraryStale = true
                    _detailStack.value = _detailStack.value.map { page ->
                        if (page.browseId != browseId) {
                            page
                        } else {
                            page.copy(
                                suggestedSongs = page.suggestedSongs
                                    .filterNot { it.videoId == song.videoId },
                            )
                        }
                    }
                    appendToOpenPlaylist(browseId, song, added[song.videoId])
                    Downloads.autoDownload(getApplication(), browseId, song)
                },
                onFailure = {},
            )
        }
    }

    /**
     * Puts [song] at the end of the playlist page at [browseId], if that page
     * is open — where YouTube itself puts it, so the order survives the next
     * fetch.
     *
     * An empty playlist counts as open: it renders as an empty-state message, and the
     * first track added to one has to replace that message rather than be
     * dropped for want of a list to join. Only that message, though — any other
     * error is a page that failed to load, whose real contents are unknown, and
     * answering it with a one-track listing would be a playlist invented out of
     * a network failure. A page still loading is left alone too: the fetch in
     * flight is newer than this and will land with the addition already in it.
     */
    private fun appendToOpenPlaylist(browseId: String, song: Song, setVideoId: String?) {
        val added = song.copy(setVideoId = setVideoId)
        _detailStack.value = _detailStack.value.map { page ->
            if (page.browseId != browseId) return@map page
            val songs = when (val state = page.songs) {
                is UiState.Success -> state.data
                is UiState.Error -> if (state.message == text(R.string.no_tracks_here)) emptyList() else return@map page
                UiState.Loading -> return@map page
            }
            // Already there — a track added twice is two real entries on
            // YouTube's side, but a duplicate row from a double tap is not
            // something the user asked for.
            if (songs.any { it.videoId == song.videoId }) return@map page
            page.copy(
                songs = UiState.Success(
                    songs + added.copy(
                        thumbnailUrl = added.thumbnailUrl ?: page.thumbnailUrl,
                    ),
                ),
            )
        }
    }

    /**
     * Renames a playlist, and says so everywhere it is named — see
     * [setPlaylistTitle]. Renaming is nearly always done from the playlist's
     * own page or its card, so there is always something on screen still
     * showing the old name.
     */
    fun renamePlaylist(playlist: UserPlaylist, title: String) {
        if (!requireSignIn()) return
        val name = title.trim()
        if (name.isBlank() || name == playlist.title) return
        viewModelScope.launch {
            YtMusicRepository.renamePlaylist(playlist.playlistId, name).fold(
                onSuccess = {
                    setPlaylistTitle(playlist, name)
                    libraryStale = true
                },
                onFailure = {},
            )
        }
    }

    /**
     * The playlist's entries as they stand on YouTube, for the reorder page —
     * see [YtMusicRepository.playlistEntries] for why not the open page's list.
     */
    fun loadPlaylistEntries(playlist: UserPlaylist, onResult: (Result<List<Song>>) -> Unit) {
        if (!requireSignIn()) return onResult(Result.failure(IllegalStateException("signed out")))
        viewModelScope.launch {
            onResult(YtMusicRepository.playlistEntries(playlist.browseId))
        }
    }

    /**
     * Saves a new running order for [playlist], sent as the fewest moves that
     * get from [original] to [reordered], and puts the open page — if this
     * playlist's is — into that order straight away rather than after a
     * re-fetch the feed may answer with the old order.
     */
    fun reorderPlaylist(
        playlist: UserPlaylist,
        original: List<Song>,
        reordered: List<Song>,
        onResult: (Boolean) -> Unit = {},
    ) {
        if (!requireSignIn()) return onResult(false)
        viewModelScope.launch {
            YtMusicRepository.reorderPlaylist(
                playlist.playlistId,
                current = original.mapNotNull { it.setVideoId },
                target = reordered.mapNotNull { it.setVideoId },
            ).fold(
                onSuccess = {
                    libraryStale = true
                    _detailStack.value = _detailStack.value.map { page ->
                        if (page.browseId != playlist.browseId || page.songs !is UiState.Success) {
                            page
                        } else {
                            page.copy(songs = UiState.Success(reordered.withArtwork(page.thumbnailUrl)))
                        }
                    }
                    onResult(true)
                },
                onFailure = { onResult(false) },
            )
        }
    }

    fun deletePlaylist(playlist: UserPlaylist) {
        if (!requireSignIn()) return
        viewModelScope.launch {
            YtMusicRepository.deletePlaylist(playlist.playlistId).fold(
                onSuccess = {
                    com.music.bitchord.data.spotify.YouTubeExportLedger.removeByYoutubeId(playlist.playlistId)
                    _playlists.value = _playlists.value
                        .filterNot { it.playlistId == playlist.playlistId }
                    // The card in the library tab, which is the surface the
                    // deletion was almost certainly ordered from — and which the
                    // re-fetch that used to stand in for this left in place; see
                    // [editPlaylistShelf].
                    editPlaylistShelf { items ->
                        items.filterNot { it.browseId == playlist.browseId }
                    }
                    // Its page may be the one open; a deleted playlist has
                    // nothing left to show.
                    _detailStack.value = _detailStack.value
                        .filterNot { it.browseId == playlist.browseId }
                    navigator.onDetailStackShrunk(_detailStack.value.size)
                    libraryStale = true
                },
                onFailure = {},
            )
        }
    }

    /**
     * Whether [browseId] is a playlist this account can be asked to edit.
     *
     * Only ever yes for a playlist [playlistOwned] has confirmed the account
     * made. "In this account's library" is not the same thing and cannot stand
     * in for it: `FEmusic_liked_playlists` lists a playlist saved from someone
     * else in exactly the shape it lists one this account created, so a lookup
     * in [playlists] alone called a stranger's playlist editable and the menus
     * offered Rename and Delete on it — neither of which YouTube would have
     * honoured.
     *
     * Strict rather than permissive-until-proven, so that every surface gives
     * the same answer for the same playlist. The permissive version was right on
     * a playlist's own page — where the page load supplies the answer — and
     * wrong on a card until that page had been opened once, which is a menu that
     * changes its mind about what a playlist is depending on where it is held.
     */
    fun editablePlaylist(browseId: String?): UserPlaylist? {
        if (browseId == null || _playlistOwned.value[browseId] != true) return null
        return _playlists.value.firstOrNull { it.browseId == browseId }
    }

    /**
     * Which playlists in this account's library the account actually made, by
     * browse id — see
     * [com.music.bitchord.data.innertube.InnertubeParser.parsePlaylistOwned].
     * An id absent from the map is one nothing has asked about yet, which is not
     * the same as a no.
     *
     * Observable, because the answer routinely arrives after whatever wanted it
     * is already on screen: a card's menu opens with nothing fetched, and the
     * rows that depend on this appear as [resolvePlaylistOwnership] answers.
     */
    private val _playlistOwned = MutableStateFlow<Map<String, Boolean>>(emptyMap())
    val playlistOwned: StateFlow<Map<String, Boolean>> = _playlistOwned.asStateFlow()

    /**
     * Finds out who made the playlist at [browseId], if it isn't already known.
     *
     * Only the playlist's own page states this, so a surface that has no page —
     * a card in the library, a search result — has to ask for one. Which is why
     * this is on demand rather than swept up front: the alternative is a request
     * per playlist every time the library loads, for a question most of them
     * will never be asked.
     *
     * Silent about anything that isn't a playlist in this account's library.
     * Nothing else can be renamed or deleted whatever the answer, so asking
     * would be a request spent to rule out what was never on offer.
     */
    fun resolvePlaylistOwnership(browseId: String?) {
        if (!_signedIn.value || browseId == null) return
        if (browseId in _playlistOwned.value || browseId in ownershipInFlight) return
        val isPlaylist = browseId.startsWith("VL") || browseId.startsWith("PL") || _playlists.value.any { it.browseId == browseId }
        if (!isPlaylist) return
        ownershipInFlight += browseId
        viewModelScope.launch {
            YtMusicRepository.playlistOwned(browseId).onSuccess { owned ->
                if (owned != null) setPlaylistOwned(browseId, owned)
            }
            // Released either way. A failed lookup that stayed marked would
            // never be retried, leaving Rename off the user's own playlist for
            // the rest of the session over one dropped request.
            ownershipInFlight -= browseId
        }
    }

    /** Guards against a second lookup while the first is still out. */
    private val ownershipInFlight = mutableSetOf<String>()

    private fun setPlaylistOwned(browseId: String, owned: Boolean) {
        _playlistOwned.value = _playlistOwned.value + (browseId to owned)
    }


    /**
     * Guards every account write. All of them are signed-in-only, and the UI
     * hides them for guests — this is the backstop for a session that expired
     * between the menu opening and the tap.
     */
    private fun requireSignIn(): Boolean = _signedIn.value

    /**
     * Whether the library needs re-fetching. Set by every write above and
     * acted on when the tab is next opened, for the same reason [homeStale]
     * exists: rearranging a page under whoever is reading it is worse than
     * showing it a moment out of date.
     */
    private var libraryStale = false

    /** Call when the library tab becomes visible. */
    fun onLibraryShown() {
        loadPlaylists()
        if (!libraryStale) return
        libraryStale = false
        if (_library.value is UiState.Success) refresh(Feed.LIBRARY)
    }

    /**
     * A first look read off disk and not yet shown.
     */
    private val pendingFirstLook = java.util.concurrent.atomic.AtomicReference<HomeFirstLook?>(null)

    /**
     * Whether a play has been registered since the home feed was last fetched.
     *
     * The feed leads with listening history, so it's out of date the moment a
     * track starts — but re-fetching there would rearrange the page under
     * whoever is reading it, and the tab is usually in the background anyway.
     * It's re-fetched when the tab is next opened instead.
     */
    private var homeStale = false

    /** Call when the home tab becomes visible. */
    fun onHomeShown() {
        if (!homeStale) return
        homeStale = false
        // A first load already in flight will pick the new play up by itself.
        if (_home.value is UiState.Success) refreshHomeRecents()
    }

    /**
     * Re-fetches only the Recents shelf, swapping it in place. The rest of
     * Home stays exactly as it was, so a shelf someone was eyeing doesn't
     * vanish because a track started playing.
     */
    private fun refreshHomeRecents() {
        val identity = listenerKey()
        val generation = homeLoadGeneration.get()
        viewModelScope.launch {
            YtMusicRepository.homeRecentlyPlayed().onSuccess { shelf ->
                // A full load that started meanwhile fetches Recents itself.
                if (!isCurrentHomeLoad(identity, generation)) return@onSuccess
                shelf?.let { publishHomeShelves(listOf(it), prepend = true) }
            }
        }
    }

    private fun loadAccount() {
        val identity = listenerKey()
        viewModelScope.launch {
            val rawAccount = YtMusicRepository.account().getOrNull()
            if (identity != listenerKey()) return@launch
            val account = rawAccount?.copy(
                thumbnailUrl = rawAccount.thumbnailUrl.artworkAt(AVATAR_ART_PX),
            )
            if (account != null && _account.value != account) {
                _account.value = account
            }
            // A channel picked in the in-app browser arrives as ids and nothing
            // else — the page's `ytcfg` never says what the channel is called.
            // The account menu, asked *as* that channel, answers with its name,
            // which is what the settings row needs to show.
            if (account != null && _selectedChannelKey.value != null) {
                _selectedChannelName.value = account.name
                val accountId = _activeAccountId.value
                val profileId = _activeProfileId.value
                val session = accountId?.let { id -> authStore.sessions.firstOrNull { it.accountId == id } }
                val updated = session?.let { saved -> saved.copy(
                    name = account.name, email = account.email,
                    profiles = saved.profiles.map { profile ->
                        if (profile.profileId == profileId) profile.copy(
                            name = account.name, handle = account.email, avatar = account.thumbnailUrl.artworkAt(AVATAR_ART_PX),
                        ) else profile
                    },
                ) }
                if (updated != null) {
                    authStore.upsertSession(updated, activate = false)
                    _googleAccounts.value = authStore.sessions
                }
            }
        }
    }

    /**
     * A feed that can be pulled down to refresh. Tracked per feed rather than
     * as one flag: a pull on Library while Home is still refreshing in the
     * background shouldn't leave the wrong tab showing a loader.
     */
    enum class Feed { HOME, EXPLORE, LIBRARY }

    private val _refreshing = MutableStateFlow(emptySet<Feed>())
    val refreshing: StateFlow<Set<Feed>> = _refreshing.asStateFlow()

    /**
     * Re-fetches [feed] in place. Unlike the `load*` entry points this leaves
     * the current content on screen rather than dropping back to the loading
     * state — a refresh that swapped the page for a spinner would be a worse
     * experience than the stale content it replaces.
     */
    fun refresh(feed: Feed) {
        if (feed in _refreshing.value) return
        if (feed == Feed.LIBRARY && !_signedIn.value) return
        val identity = listenerKey()
        _refreshing.value = _refreshing.value + feed
        viewModelScope.launch {
            when (feed) {
                Feed.HOME -> {
                    loadPersonalShelves()
                    refreshHome(identity)
                }
                Feed.EXPLORE -> {
                    coroutineScope {
                        launch { fetchExplore() }
                        launch { fetchCharts(force = true) }
                        launch { fetchNewReleases(force = true) }
                        launch { fetchLive(force = true) }
                        launch { fetchDjSets(force = true) }
                    }
                }
                Feed.LIBRARY -> fetchLibrary(identity)
            }
            _refreshing.value = _refreshing.value - feed
        }
    }

    private var exploreRequested = false
    private var exploreFetchJob: Job? = null
    private var chartsFetchJob: Job? = null
    private var newReleasesFetchJob: Job? = null
    private var liveFetchJob: Job? = null
    private var djSetsFetchJob: Job? = null

    /** The station Explore's live section is tuned to — see [LiveStation]. */
    private val _liveStation = MutableStateFlow(LiveStation.MIX)
    val liveStation: StateFlow<LiveStation> = _liveStation.asStateFlow()

    /** Broadcasts on the air for [liveStation]: the only live rows the app shows. */
    private val _live = MutableStateFlow<UiState<List<Song>>>(UiState.Loading)
    val live: StateFlow<UiState<List<Song>>> = _live.asStateFlow()

    /** Active category for Explore's continuous DJ sets & enganchados section. */
    private val _djSetCategory = MutableStateFlow(DjSetCategory.FEATURED)
    val djSetCategory: StateFlow<DjSetCategory> = _djSetCategory.asStateFlow()

    /** Continuous DJ sets & enganchados for [djSetCategory]. */
    private val _djSets = MutableStateFlow<UiState<List<Song>>>(UiState.Loading)
    val djSets: StateFlow<UiState<List<Song>>> = _djSets.asStateFlow()

    fun selectDjSetCategory(category: DjSetCategory) {
        if (_djSetCategory.value == category) return
        _djSetCategory.value = category
        _djSets.value = UiState.Loading
        djSetsFetchJob?.cancel()
        loadDjSets()
    }

    fun loadDjSets(force: Boolean = false) {
        if (AppSettings.effectiveOffline.value) return
        if (djSetsFetchJob?.isActive == true && !force) return
        djSetsFetchJob = viewModelScope.launch { fetchDjSets(force) }
    }

    private suspend fun fetchDjSets(force: Boolean = false) {
        val category = _djSetCategory.value
        YtMusicRepository.djSets(category, force).fold(
            onSuccess = { sets ->
                if (_djSetCategory.value != category) return@fold
                _djSets.value = if (sets.isNotEmpty()) {
                    UiState.Success(sets)
                } else {
                    UiState.Error(text(R.string.nothing_to_explore))
                }
            },
            onFailure = { failure ->
                if (_djSetCategory.value == category && _djSets.value !is UiState.Success) {
                    _djSets.value = UiState.Error(failure.friendly())
                }
            },
        )
    }

    fun selectLiveStation(station: LiveStation) {
        if (_liveStation.value == station) return
        _liveStation.value = station
        _live.value = UiState.Loading
        liveFetchJob?.cancel()
        loadLive()
    }

    fun loadLive(force: Boolean = false) {
        if (AppSettings.effectiveOffline.value) return
        if (liveFetchJob?.isActive == true && !force) return
        liveFetchJob = viewModelScope.launch { fetchLive(force) }
    }

    private suspend fun fetchLive(force: Boolean = false) {
        val station = _liveStation.value
        YtMusicRepository.liveBroadcasts(station, force).fold(
            onSuccess = { broadcasts ->
                if (_liveStation.value != station) return@fold
                _live.value = if (broadcasts.isNotEmpty()) {
                    UiState.Success(broadcasts)
                } else {
                    UiState.Error(text(R.string.nothing_to_explore))
                }
            },
            onFailure = { failure ->
                if (_liveStation.value == station && _live.value !is UiState.Success) {
                    _live.value = UiState.Error(failure.friendly())
                }
            },
        )
    }

    fun loadExplore() {
        exploreRequested = true
        loadCharts()
        loadNewReleases()
        loadLive()
        loadDjSets()
        val cached = FeedCache.getExplore()
        if (!cached.isNullOrEmpty()) {
            _explore.value = UiState.Success(cached)
            val urls = cached.flatMap { it.items }.mapNotNull { it.thumbnailUrl }.take(24)
            if (urls.isNotEmpty()) {
                prefetchArtwork(getApplication(), urls)
            }
        } else if (AppSettings.effectiveOffline.value) {
            _explore.value = UiState.Error(text(R.string.listen_together_server_offline_dash))
        } else {
            _explore.value = UiState.Loading
        }
        if (!AppSettings.effectiveOffline.value && exploreFetchJob?.isActive != true) {
            exploreFetchJob = viewModelScope.launch { fetchExplore() }
        }
    }

    fun loadCharts(force: Boolean = false) {
        if (AppSettings.effectiveOffline.value) {
            if (_charts.value !is UiState.Success) {
                _charts.value = UiState.Error(text(R.string.listen_together_server_offline_dash))
            }
            return
        }
        val region = _chartsRegion.value
        if (chartsFetchJob?.isActive == true && !force) return
        chartsFetchJob = viewModelScope.launch {
            fetchCharts(region, force)
        }
    }

    private suspend fun fetchCharts(region: String? = _chartsRegion.value, force: Boolean = false) {
        if (_charts.value !is UiState.Success || force) {
            if (!force) _charts.value = UiState.Loading
        }
        val targetRegion = if (region == null || region.equals("AUTO", ignoreCase = true)) {
            resolveEffectiveGeoRegion()
        } else {
            region
        }
        val result = YtMusicRepository.charts(region = targetRegion, force = force)
        result.fold(
            onSuccess = { shelves ->
                if (shelves.isNotEmpty()) {
                    _charts.value = UiState.Success(shelves)
                    val urls = shelves.flatMap { it.items }.mapNotNull { it.thumbnailUrl }.take(10)
                    if (urls.isNotEmpty()) {
                        prefetchArtwork(getApplication(), urls)
                    }
                } else if (_charts.value !is UiState.Success) {
                    _charts.value = UiState.Error(text(R.string.nothing_to_explore))
                }
            },
            onFailure = { failure ->
                if (_charts.value !is UiState.Success) {
                    _charts.value = UiState.Error(failure.friendly())
                }
            }
        )
    }

    fun loadNewReleases(force: Boolean = false) {
        if (AppSettings.effectiveOffline.value) {
            if (_newReleases.value !is UiState.Success) {
                _newReleases.value = UiState.Error(text(R.string.listen_together_server_offline_dash))
            }
            return
        }
        val region = _chartsRegion.value
        if (newReleasesFetchJob?.isActive == true && !force) return
        newReleasesFetchJob = viewModelScope.launch {
            fetchNewReleases(region, force)
        }
    }

    private suspend fun fetchNewReleases(region: String? = _chartsRegion.value, force: Boolean = false) {
        if (_newReleases.value !is UiState.Success || force) {
            if (!force) _newReleases.value = UiState.Loading
        }
        val targetRegion = if (region == null || region.equals("AUTO", ignoreCase = true)) {
            resolveEffectiveGeoRegion()
        } else {
            region
        }
        val result = YtMusicRepository.newReleases(region = targetRegion, force = force)
        result.fold(
            onSuccess = { shelves ->
                if (shelves.isNotEmpty()) {
                    _newReleases.value = UiState.Success(shelves)
                    val urls = shelves.flatMap { it.items }.mapNotNull { it.thumbnailUrl }.take(10)
                    if (urls.isNotEmpty()) {
                        prefetchArtwork(getApplication(), urls)
                    }
                } else if (_newReleases.value !is UiState.Success) {
                    _newReleases.value = UiState.Error(text(R.string.nothing_to_explore))
                }
            },
            onFailure = { failure ->
                if (_newReleases.value !is UiState.Success) {
                    _newReleases.value = UiState.Error(failure.friendly())
                }
            }
        )
    }

    fun setChartsRegion(region: String?) {
        val normalized = if (region.equals("AUTO", ignoreCase = true)) null else region
        if (_chartsRegion.value == normalized) return
        _chartsRegion.value = normalized
        if (normalized != null) {
            chartsPrefs.edit().putString("charts_region", normalized).apply()
        } else {
            chartsPrefs.edit().remove("charts_region").apply()
        }
        loadCharts(force = true)
        loadNewReleases(force = true)
    }

    fun refreshCharts() {
        loadCharts(force = true)
        loadNewReleases(force = true)
    }

    /** Call when the Explore tab becomes visible; loads it the first time. */
    fun onExploreShown() {
        if (!exploreRequested) loadExplore()
    }

    /**
     * Pre-warms Explore from cache on startup and warms Coil with its sleeve covers,
     * then predictively fetches fresh Explore data after Home network traffic settles.
     */
    private fun prewarmExplore() {
        viewModelScope.launch(Dispatchers.IO) {
            val userExplicit = chartsPrefs.getString("charts_region", null)
            val cachedGeo = chartsPrefs.getString("detected_ip_region", null)
            cachedGeo?.let { YtMusicRepository.setCachedRegion(it) }

            // Ensure background resolution of YouTube / IP country
            val freshGeo = YtMusicRepository.resolveGeoRegion()
            if (!freshGeo.isNullOrBlank()) {
                val previous = chartsPrefs.getString("detected_ip_region", null)
                chartsPrefs.edit().putString("detected_ip_region", freshGeo).apply()
                if (userExplicit == null && previous != freshGeo) {
                    loadCharts(force = true)
                    loadNewReleases(force = true)
                }
            }

            loadCharts()
            loadNewReleases()
            val cached = FeedCache.getExplore()
            if (!cached.isNullOrEmpty()) {
                if (_explore.value !is UiState.Success) {
                    _explore.value = UiState.Success(cached)
                }
                val urls = cached.flatMap { it.items }.mapNotNull { it.thumbnailUrl }.take(24)
                if (urls.isNotEmpty()) {
                    prefetchArtwork(getApplication(), urls)
                }
            }
            // Resolve the ordering keywords before the first visit, so Explore's
            // first frame already has its final order instead of reshuffling.
            runCatching { prewarmExploreAffinity() }
            delay(4_000)
            if (!exploreRequested) loadLive()
            if (!exploreRequested && exploreFetchJob?.isActive != true) {
                exploreFetchJob = viewModelScope.launch { fetchExplore() }
            }
        }
    }

    private suspend fun fetchExplore() {
        val result = YtMusicRepository.moodAndGenres()
        result.fold(
            onSuccess = { freshSections ->
                if (freshSections.isEmpty()) {
                    if (_explore.value !is UiState.Success) {
                        _explore.value = UiState.Error(text(R.string.nothing_to_explore))
                    }
                    return
                }

                val currentSections = (_explore.value as? UiState.Success)?.data ?: FeedCache.getExplore().orEmpty()
                val knownThumbnails = currentSections.flatMap { it.items }
                    .filter { !it.thumbnailUrl.isNullOrEmpty() }
                    .associateBy { it.browseId to it.params }

                val mergedSections = freshSections.map { section ->
                    section.copy(items = section.items.map { item ->
                        val existingThumb = knownThumbnails[item.browseId to item.params]?.thumbnailUrl
                        if (item.thumbnailUrl.isNullOrEmpty() && existingThumb != null) {
                            item.copy(thumbnailUrl = existingThumb)
                        } else {
                            item
                        }
                    })
                }

                val changed = _explore.value !is UiState.Success ||
                    !FeedCache.areExploreSectionsEqual(currentSections, mergedSections)

                if (changed) {
                    _explore.value = UiState.Success(mergedSections)
                }
                FeedCache.saveExplore(mergedSections)

                val prewarmUrls = mergedSections.flatMap { it.items }.mapNotNull { it.thumbnailUrl }.take(24)
                if (prewarmUrls.isNotEmpty()) {
                    prefetchArtwork(getApplication(), prewarmUrls)
                }

                loadMoodGenreArtwork(mergedSections)
            },
            onFailure = { failure ->
                if (_explore.value !is UiState.Success) {
                    _explore.value = UiState.Error(failure.friendly())
                }
            }
        )
    }

    /**
     * Category buttons do not carry thumbnails themselves. Resolve a small
     * number at a time from the shelves they open, so the grid gains real art
     * without saturating the browse client or delaying the category list.
     */
    private fun loadMoodGenreArtwork(sections: List<MoodGenreSection>) {
        viewModelScope.launch {
            val limiter = Semaphore(4)
            val newlyResolved = ConcurrentHashMap<Pair<String, String?>, String>()
            val missingItems = sections.flatMap(MoodGenreSection::items).filter { it.thumbnailUrl.isNullOrEmpty() }
            if (missingItems.isEmpty()) return@launch

            var count = 0
            val lock = Any()

            coroutineScope {
                missingItems.forEach { item ->
                    launch {
                        val artwork = limiter.withPermit {
                            YtMusicRepository.moodGenreArtwork(item.browseId, item.params).getOrNull()
                        } ?: return@launch
                        newlyResolved[item.browseId to item.params] = artwork
                        prefetchArtwork(getApplication(), listOf(artwork))

                        val shouldFlush = synchronized(lock) {
                            count++
                            count % 6 == 0
                        }
                        if (shouldFlush) {
                            applyResolvedArtwork(newlyResolved)
                        }
                    }
                }
            }

            applyResolvedArtwork(newlyResolved)
        }
    }

    private fun applyResolvedArtwork(resolved: Map<Pair<String, String?>, String>) {
        if (resolved.isEmpty()) return
        val current = (_explore.value as? UiState.Success)?.data ?: return
        val updated = current.map { section ->
            section.copy(items = section.items.map { currentItem ->
                val art = resolved[currentItem.browseId to currentItem.params]
                if (art != null && currentItem.thumbnailUrl.isNullOrEmpty()) currentItem.copy(thumbnailUrl = art) else currentItem
            })
        }
        _explore.value = UiState.Success(updated)
        FeedCache.saveExplore(updated)
    }

    fun openMoodGenre(item: MoodGenre) {
        _selectedMoodGenre.value = item
        val cacheKey = "${item.browseId}_${item.params.orEmpty()}"
        val cached = FeedCache.getMoodGenreShelves(cacheKey)
        if (!cached.isNullOrEmpty()) {
            _moodGenreShelves.value = UiState.Success(cached)
        } else {
            _moodGenreShelves.value = UiState.Loading
        }
        viewModelScope.launch {
            val result = YtMusicRepository.moodGenreShelves(item.browseId, item.params)
            result.fold(
                onSuccess = { shelves ->
                    if (shelves.isEmpty()) {
                        if (_moodGenreShelves.value !is UiState.Success) {
                            _moodGenreShelves.value = UiState.Error(text(R.string.nothing_to_explore))
                        }
                    } else {
                        val currentShelves = (_moodGenreShelves.value as? UiState.Success)?.data.orEmpty()
                        if (!FeedCache.areShelvesEqual(currentShelves, shelves)) {
                            _moodGenreShelves.value = UiState.Success(shelves)
                        }
                        FeedCache.saveMoodGenreShelves(cacheKey, shelves)
                    }
                },
                onFailure = { failure ->
                    if (_moodGenreShelves.value !is UiState.Success) {
                        _moodGenreShelves.value = UiState.Error(failure.friendly())
                    }
                }
            )
        }
    }

    fun closeMoodGenre(): Boolean {
        if (_selectedMoodGenre.value == null) return false
        _selectedMoodGenre.value = null
        return true
    }

    /** Tapping a tab should leave any pushed page behind. */
    fun clearDetail() {
        if (_detailStack.value.isNotEmpty()) _detailStack.value = emptyList()
        navigator.onDetailStackShrunk(0)
    }

    /**
     * Home's own shelves (Continue listening, Listen again, Because you
     * listened to X, New from your artists), built from this device's history
     * beside the feed rather than in it, so a revalidated feed never drops them.
     */
    private val _personalShelves = MutableStateFlow<List<HomeShelf>>(emptyList())
    val personalShelves: StateFlow<List<HomeShelf>> = _personalShelves.asStateFlow()
    private var personalShelvesJob: Job? = null

    private fun loadPersonalShelves() {
        if (AppSettings.effectiveOffline.value && _personalShelves.value.isNotEmpty()) return
        personalShelvesJob?.cancel()
        personalShelvesJob = viewModelScope.launch(Dispatchers.IO) {
            runCatching { com.music.bitchord.data.PersonalShelves.build() }
                .onSuccess { _personalShelves.value = it }
        }
    }

    fun loadHome() {
        loadPersonalShelves()
        val identity = listenerKey()
        val generation = homeLoadGeneration.incrementAndGet()
        homePagedThisGeneration = false
        viewModelScope.launch {
            // What the first look is made of is read off disk in one go, off
            // the main thread: the saved feed and the saved Top Picks row.
            // Read apart, the feed was drawn first and the row landed a moment
            // later above it, pushing the whole page down.
            val look = withContext(Dispatchers.IO) {
                HomeFirstLook(
                    identity = identity,
                    generation = generation,
                    cached = FeedCache.getHome(identity)?.takeIf { it.shelves.isNotEmpty() },
                    picks = StoredTopPicks(readStoredTopPicks(identity)),
                ).also { pendingFirstLook.set(it) }
            }
            showFirstLook(look)
        }
    }

    /** What Home opens on, read and waiting to be put on screen. */
    private class HomeFirstLook(
        val identity: String?,
        val generation: Long,
        val cached: CachedHomeFeed?,
        val picks: StoredTopPicks,
    )

    /** Main thread only. Shows [look] unless it has been shown already or a newer load took over. */
    private fun showFirstLook(look: HomeFirstLook) {
        if (!pendingFirstLook.compareAndSet(look, null)) return
        if (!isCurrentHomeLoad(look.identity, look.generation)) return
        // Both are published here, without a suspension between them, so
        // they reach the screen in the same frame.
        if (look.cached != null) {
            showCachedHome(look.cached, look.identity, look.generation, look.picks)
        } else {
            loadFreshHome(look.identity, look.generation, look.picks)
        }
        _homeReady.value = true
    }

    /**
     * Shows Home's first look now if it has been read and is only waiting on
     * the main thread; whether Home is ready. For the activity's first frame.
     */
    @androidx.annotation.MainThread
    fun showPendingHomeNow(): Boolean {
        pendingFirstLook.get()?.let(::showFirstLook)
        return _homeReady.value
    }

    /** The saved feed on screen at once, then revalidated without moving what is on screen. */
    private fun showCachedHome(
        cached: CachedHomeFeed,
        identity: String?,
        generation: Long,
        storedPicks: StoredTopPicks,
    ) {
        _home.value = UiState.Success(cached.shelves)
        homeContinuation = cached.continuation
        homeSeenTitles.clear()
        homeSeenTitles.addAll(cached.shelves.map { it.title.lowercase(Locale.ROOT) })
        _homeLoadingMore.value = false
        _homeRecentlyPlayedLoading.value = false
        _homePendingShelves.value = 0
        loadTopPicks(identity, rebuild = false, preread = storedPicks)
        if (AppSettings.effectiveOffline.value) return

        viewModelScope.launch {
            val fetched = fetchHome()
            if (!isCurrentHomeLoad(identity, generation)) return@launch

            fetched.core.onSuccess { feed ->
                val currentShelves = (_home.value as? UiState.Success)?.data.orEmpty()
                val previousRecent = previousRecent(currentShelves)
                val freshRecent = fetched.recentShelf(previous = previousRecent)
                // A part of the feed that could not be fetched leaves the
                // screen with fewer shelves than the saved feed has. The
                // screen can show what arrived; what is saved must not be
                // replaced by less than it held.
                val partial = fetched.partial

                if (feed.shelves.isEmpty()) {
                    FeedCache.touchHome(identity)
                    return@onSuccess
                }

                val assembled = assembleHomeShelves(freshRecent, feed.shelves, fetched.supplementShelves)

                if (homePagedThisGeneration) {
                    FeedCache.touchHome(identity)
                    return@onSuccess
                }

                // The fresh feed in its own order is what the next open shows;
                // this one keeps the order it was opened with.
                val shown = stableHomeMerge(currentShelves, assembled, previousRecent, freshRecent)
                if (!FeedCache.areShelvesEqual(currentShelves, shown)) {
                    homeContinuation = feed.continuation
                    homeSeenTitles.clear()
                    homeSeenTitles.addAll(shown.map { it.title.lowercase(Locale.ROOT) })
                    _home.value = UiState.Success(shown)
                    prefetchHomeArtwork(shown)
                } else if (homeContinuation == null) {
                    homeContinuation = feed.continuation
                }
                when {
                    FeedCache.areShelvesEqual(cached.shelves, assembled) -> FeedCache.touchHome(identity)
                    !partial -> FeedCache.saveHome(identity, assembled, feed.continuation)
                }
            }.onFailure {
                // Cached shelves remain visible; no error screen replacing cached content.
            }
        }
        // After the request above is on its way, so the covers don't queue ahead of the feed.
        prefetchHomeArtwork(cached.shelves)
    }

    /** Nothing saved: the skeleton, filled in as each part of the first page lands. */
    private fun loadFreshHome(identity: String?, generation: Long, storedPicks: StoredTopPicks) {
        if (AppSettings.effectiveOffline.value) {
            _home.value = UiState.Error(text(R.string.listen_together_server_offline_dash))
            homeContinuation = null
            homeSeenTitles.clear()
            _homeLoadingMore.value = false
            _homeRecentlyPlayedLoading.value = false
            _homePendingShelves.value = 0
            _topPicksLoading.value = false
            return
        }
        _home.value = UiState.Loading
        homeContinuation = null
        homeSeenTitles.clear()
        _homeLoadingMore.value = false
        // Signed out as well: Recents is then read from this device's history.
        _homeRecentlyPlayedLoading.value = true
        _homePendingShelves.value = 1 + YtMusicRepository.HOME_SUPPLEMENT_BROWSE_IDS.size
        loadTopPicks(identity, rebuild = false, preread = storedPicks)
        viewModelScope.launch {
            launch {
                try {
                    YtMusicRepository.home()
                        .onSuccess { feed ->
                            if (!isCurrentHomeLoad(identity, generation)) return@onSuccess
                            homeContinuation = feed.continuation
                            publishHomeShelves(feed.shelves)
                        }
                        .onFailure { failure ->
                            if (isCurrentHomeLoad(identity, generation) && _home.value !is UiState.Success) {
                                _home.value = UiState.Error(failure.friendly())
                            }
                        }
                } finally {
                    homeShelfRequestSettled(identity, generation)
                }
            }
            launch {
                YtMusicRepository.homeRecentlyPlayed()
                    .onSuccess { shelf ->
                        if (isCurrentHomeLoad(identity, generation)) {
                            _homeRecentlyPlayedLoading.value = false
                            shelf?.let { publishHomeShelves(listOf(it), prepend = true) }
                        }
                    }
                    .onFailure {
                        if (isCurrentHomeLoad(identity, generation)) _homeRecentlyPlayedLoading.value = false
                    }
            }
            YtMusicRepository.HOME_SUPPLEMENT_BROWSE_IDS.forEach { browseId ->
                launch {
                    try {
                        YtMusicRepository.homeSupplement(browseId).onSuccess { shelves ->
                            if (isCurrentHomeLoad(identity, generation)) publishHomeShelves(shelves)
                        }
                    } finally {
                        homeShelfRequestSettled(identity, generation)
                    }
                }
            }
        }
    }

    /** The Top Picks row read off disk, or null when none was saved — read, either way. */
    private class StoredTopPicks(val value: TopPicks.Stored?)

    /** The saved Top Picks row when it is this listener's. Blocking: call off the main thread. */
    private fun readStoredTopPicks(identity: String?): TopPicks.Stored? {
        val file = File(getApplication<Application>().filesDir, TOP_PICKS_FILE)
        return runCatching { file.takeIf { it.exists() }?.readText() }.getOrNull()
            ?.let(TopPicks::decode)
            ?.takeIf { it.listener == identity && it.picks.isNotEmpty() }
    }

    /**
     * Puts the saved row on screen. True when it is this hour's and nothing
     * more is to be built; otherwise the loading flag is set for the build.
     */
    private fun showStoredTopPicks(stored: TopPicks.Stored?, rebuild: Boolean, slot: String): Boolean {
        stored?.let { AppleArtistPhotos.seed(it.photos) }
        if (stored != null) {
            _topPicks.value = stored.picks
            topPicksSlotShown = stored.day
        } else if (!rebuild) {
            _topPicks.value = null
        }
        if (!rebuild && stored?.day == slot) {
            _topPicksLoading.value = false
            return true
        }
        _topPicksLoading.value = _topPicks.value == null
        return false
    }

    /**
     * Puts the Top Picks row on screen. A row lasts one hour of the clock —
     * 3:00 to 4:00, not sixty minutes from whenever it was first built — and
     * the first open in a new hour builds the next one. Until that's ready the
     * last row stays up, so Home never waits on it; within the hour an open
     * makes no requests for it at all. [rebuild] builds one regardless.
     * [preread] is the saved row when the caller has already read it, which
     * is then shown at once rather than after a read of its own.
     */
    private fun loadTopPicks(identity: String?, rebuild: Boolean, preread: StoredTopPicks? = null) {
        topPicksJob?.cancel()
        val slot = topPicksSlot()
        if (preread != null && showStoredTopPicks(preread.value, rebuild, slot)) return
        topPicksJob = viewModelScope.launch {
            if (preread == null) {
                val stored = withContext(Dispatchers.IO) { readStoredTopPicks(identity) }
                if (showStoredTopPicks(stored, rebuild, slot)) return@launch
            }
            if (AppSettings.effectiveOffline.value) {
                _topPicksLoading.value = false
                return@launch
            }
            val picks = buildTopPicks()?.takeIf { it.isNotEmpty() }
            if (identity != listenerKey()) return@launch
            _topPicksLoading.value = false
            if (picks == null) {
                if (_topPicks.value == null) _topPicks.value = emptyList()
                return@launch
            }
            _topPicks.value = picks
            topPicksSlotShown = slot
            withContext(Dispatchers.IO) {
                runCatching {
                    File(getApplication<Application>().filesDir, TOP_PICKS_FILE).writeText(
                        TopPicks.encode(TopPicks.Stored(identity, slot, picks, AppleArtistPhotos.snapshot())),
                    )
                }
            }
        }
    }

    /** The hour the row on screen was built in, e.g. `2026-10-21T15`. */
    private var topPicksSlotShown: String? = null

    /**
     * Called when the app comes back to the foreground: if the clock has
     * crossed into a new hour since the row on screen was built, build the
     * next one. A no-op otherwise, and while one is building.
     */
    fun refreshTopPicksIfStale() {
        if (topPicksJob?.isActive == true) return
        if (topPicksSlotShown == null || topPicksSlotShown == topPicksSlot()) return
        loadTopPicks(listenerKey(), rebuild = false)
    }

    /** Which hour of the clock [now] falls in: the date and the hour, 00 to 23. */
    private fun topPicksSlot(now: LocalDateTime = LocalDateTime.now()): String =
        "${now.toLocalDate()}T%02d".format(now.hour)

    private suspend fun buildTopPicks(): List<TopPick>? {
        // Home's first page may already hold the account's mixes; give it a
        // moment to land so the builder reads them off it instead of asking.
        val shelves = withTimeoutOrNull(8_000L) { _home.first { it !is UiState.Loading } }
            .let { (it as? UiState.Success)?.data.orEmpty() }
        return try {
            // Lead with a card chosen to match a greeting, never the one shown last.
            TopPicks.build(shelves, localTaste(), headline = true, previous = _topPicks.value?.firstOrNull()?.headline)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("BitChord", "topPicks failed: ${e.message}")
            null
        }
    }

    /** This app's own Replay chart for the month — Top Picks' second opinion, and all it has signed out. */
    private suspend fun localTaste(): TopPicks.LocalTaste {
        val month = runCatching { ListeningStats.summary(ReplayPeriod.THIS_MONTH) }.getOrNull()
        val week = runCatching { ListeningStats.summary(ReplayPeriod.THIS_WEEK) }.getOrNull()
        val allTime = runCatching { ListeningStats.summary(ReplayPeriod.ALL_TIME) }.getOrNull()
        val last = runCatching { ListeningStats.recent(1).firstOrNull() }.getOrNull()
        val monthArtists = month?.artists.orEmpty().mapTo(HashSet()) { it.title }
        return TopPicks.LocalTaste(
            artists = month?.artists.orEmpty().take(10).map { ArtistRef(name = it.title, browseId = it.browseId) },
            songs = month?.songs.orEmpty().take(5).map { it.song },
            genres = month?.genres.orEmpty().take(3).map { it.title },
            lastPlayedAtMs = last?.second,
            lastArtist = last?.first?.let { song ->
                song.artists.firstOrNull { it.browseId != null }
                    ?: ArtistRef(name = HomeGreeting.leadArtist(song.artist), browseId = song.artistId)
            },
            // Played enough this week to be called its song, not just its only one.
            weekSong = week?.songs?.firstOrNull()?.takeIf { it.plays >= WEEK_SONG_MIN_PLAYS }?.song,
            // One of the listener's all-time artists with nothing this month.
            missedArtist = allTime?.artists.orEmpty().take(10)
                .filter { it.browseId != null && it.title !in monthArtists }
                .randomOrNull()
                ?.let { ArtistRef(name = it.title, browseId = it.browseId) },
        )
    }

    /**
     * One of the parallel first-page requests has finished. Ignored once a newer
     * load has taken over, which has already reset the count for its own fan-out.
     */
    private fun homeShelfRequestSettled(identity: String?, generation: Long) {
        if (!isCurrentHomeLoad(identity, generation)) return
        _homePendingShelves.value = (_homePendingShelves.value - 1).coerceAtLeast(0)
    }

    private fun isCurrentHomeLoad(identity: String?, generation: Long) =
        identity == listenerKey() && generation == homeLoadGeneration.get()

    /**
     * The title YouTube gave the Recently played shelf, once it has been seen.
     * The shelf is found by it because the title is YouTube's, in the language
     * of the account, and the English words are only a first guess.
     */
    private var homeRecentTitle: String? = null

    /** The Recently played shelf already on screen, kept when the request for a fresh one fails. */
    private fun previousRecent(shelves: List<HomeShelf>): HomeShelf? =
        shelves.firstOrNull { it.title.equals(homeRecentTitle ?: "recently played", ignoreCase = true) }

    private fun assembleHomeShelves(
        recent: HomeShelf?,
        core: List<HomeShelf>,
        supplements: List<HomeShelf>,
    ): List<HomeShelf> {
        val seen = mutableSetOf<String>()
        val result = mutableListOf<HomeShelf>()

        val coreShelves = core.withoutRepeatsOf(emptyList()).filter { seen.add(it.title.lowercase(Locale.ROOT)) }
        result.addAll(coreShelves)

        val addedSupplements = supplements.withoutRepeatsOf(result).filter { seen.add(it.title.lowercase(Locale.ROOT)) }
        result.addAll(addedSupplements)

        if (recent != null) {
            val replacing = recent.title.lowercase(Locale.ROOT)
            result.removeAll { it.title.lowercase(Locale.ROOT) == replacing }
            result.add(0, recent)
        }
        return result
    }

    private fun publishHomeShelves(shelves: List<HomeShelf>, prepend: Boolean = false) {
        val existing = (_home.value as? UiState.Success)?.data.orEmpty()
        val updated = if (prepend) {
            // YouTube's core home can also contain a stale "Recently played"
            // shelf. The dedicated history endpoint wins and replaces it.
            val replacing = shelves.map { it.title.lowercase(Locale.ROOT) }.toSet()
            shelves.firstOrNull()?.let { homeRecentTitle = it.title }
            homeSeenTitles.addAll(replacing)
            shelves + existing.filterNot {
                it.title.lowercase(Locale.ROOT) in replacing
            }
        } else {
            val added = shelves.withoutRepeatsOf(existing)
                .filter { homeSeenTitles.add(it.title.lowercase(Locale.ROOT)) }
            if (added.isEmpty()) return
            existing + added
        }
        _home.value = UiState.Success(updated)
        FeedCache.saveHome(listenerKey(), updated, homeContinuation)
        prefetchHomeArtwork(updated)
    }

    private fun prefetchHomeArtwork(shelves: List<HomeShelf>) {
        viewModelScope.launch(Dispatchers.IO) {
            val urls = buildList {
                // The spotlight billboard at the top: YouTube's first unplayed pick, at header size.
                val spotlight = selectSpotlightSong(shelves, currentSong = null)
                    ?: shelves.firstOrNull { it.layout == ShelfLayout.CARDS && !it.title.equals("Recents", ignoreCase = true) }?.items?.firstOrNull()
                spotlight?.thumbnailUrl?.artworkAt(HEADER_ART_PX)
                    ?.takeIf { prefetchedHomeArt.add(it) }
                    ?.let(::add)
                shelves.take(5).forEachIndexed { index, shelf ->
                    val count = minOf(shelf.items.size, 6)
                    shelf.items.take(count).forEach { item ->
                        val url = if (shelf.layout == ShelfLayout.VIDEO) {
                            item.thumbnailUrl
                        } else if (shelf.layout == ShelfLayout.CARDS && index == 0) {
                            item.thumbnailUrl.artworkAt(HEADER_ART_PX)
                        } else if (shelf.layout == ShelfLayout.LIST) {
                            item.thumbnailUrl.artworkAt(ROW_ART_PX)
                        } else {
                            item.thumbnailUrl.artworkAt(CARD_ART_PX)
                        }
                        if (!url.isNullOrBlank() && prefetchedHomeArt.add(url)) add(url)
                    }
                }
            }
            if (urls.isNotEmpty()) {
                prefetchArtwork(getApplication(), urls)
            }
        }
    }

    /**
     * Everything a fresh Home is made of, fetched at once: the core feed, the
     * Recently played shelf for a signed-in listener, and the supplements. Each
     * keeps its own outcome, because one that failed must leave what was there
     * rather than take it away.
     */
    private class HomeFetch(
        val core: Result<HomeFeed>,
        /** Null when the listener is signed out and the shelf is not asked for. */
        val recent: Result<HomeShelf?>?,
        val supplements: List<Result<List<HomeShelf>>>,
    ) {
        /** Part of the feed could not be fetched. */
        val partial: Boolean get() = recent?.isFailure == true || supplements.any { it.isFailure }

        val supplementShelves: List<HomeShelf> get() = supplements.flatMap { it.getOrNull().orEmpty() }
    }

    private suspend fun fetchHome(): HomeFetch = coroutineScope {
        val core = async { YtMusicRepository.home() }
        // Signed out too: Recents then comes from this device's own history.
        val recent = async { YtMusicRepository.homeRecentlyPlayed() }
        val supplements = YtMusicRepository.HOME_SUPPLEMENT_BROWSE_IDS.map { browseId ->
            async { YtMusicRepository.homeSupplement(browseId) }
        }
        HomeFetch(core.await(), recent.await(), supplements.map { it.await() })
    }

    /**
     * The Recently played shelf to show: the fresh one when it was fetched
     * (null when there is none to show), the [previous] one when asking for it
     * failed, and none when the listener is signed out.
     */
    private fun HomeFetch.recentShelf(previous: HomeShelf?): HomeShelf? = when {
        recent == null -> null
        recent.isSuccess -> recent.getOrNull()?.also { homeRecentTitle = it.title }
        else -> previous
    }

    /** Refreshes the core feed without blanking the current Play page first. */
    private suspend fun refreshHome(identity: String?) = coroutineScope {
        // Top Picks keeps to its hour; a pull refreshes the feed, not the
        // picks, unless the hour has already turned over.
        if (topPicksJob?.isActive != true) loadTopPicks(identity, rebuild = false)
        val fetched = fetchHome()
        fetched.core.onSuccess { feed ->
            if (identity != listenerKey()) return@onSuccess
            val current = (_home.value as? UiState.Success)?.data.orEmpty()
            val freshRecent = fetched.recentShelf(previous = previousRecent(current))
            val assembled = assembleHomeShelves(freshRecent, feed.shelves, fetched.supplementShelves)
            homeContinuation = feed.continuation
            homeSeenTitles.clear()
            homeSeenTitles.addAll(assembled.map { it.title.lowercase(Locale.ROOT) })
            if (assembled.isNotEmpty()) {
                _home.value = UiState.Success(assembled)
                // Shown, but not saved over a fuller feed; see [loadHome].
                if (!fetched.partial) FeedCache.saveHome(identity, assembled, feed.continuation)
            }
        }
    }

    /**
     * Called as the Home list nears its end. A no-op while a page is already
     * in flight, once the feed is exhausted, or before the first page has
     * loaded — [homeContinuation] covers all three by construction.
     */
    fun loadMoreHome() {
        val token = homeContinuation ?: return
        if (_homeLoadingMore.value) return
        homePagedThisGeneration = true
        val identity = listenerKey()
        _homeLoadingMore.value = true
        viewModelScope.launch {
            YtMusicRepository.moreHome(token).onSuccess { feed ->
                if (identity == listenerKey()) {
                    val existing = (_home.value as? UiState.Success)?.data ?: emptyList()
                    val added = feed.shelves.withoutRepeatsOf(existing)
                        .filter { homeSeenTitles.add(it.title.lowercase(Locale.ROOT)) }
                    // A page with nothing new signals the feed has looped back on
                    // itself rather than run dry with a token still attached —
                    // treat it the same as exhausted so scrolling can't spin here.
                    homeContinuation = feed.continuation.takeIf { added.isNotEmpty() }
                    if (added.isNotEmpty()) {
                        val all = existing + added
                        _home.value = UiState.Success(all)
                        FeedCache.saveHome(identity, all, homeContinuation)
                    }
                }
            }
            if (identity == listenerKey()) _homeLoadingMore.value = false
        }
    }

    fun loadLibrary() {
        if (!_signedIn.value) return
        val identity = listenerKey()
        _library.value = UiState.Loading
        viewModelScope.launch { fetchLibrary(identity) }
    }

    private suspend fun fetchLibrary(identity: String?) {
        val next = YtMusicRepository.library().fold(
            onSuccess = { page ->
                // Liked Music is published with just its first page on the tab;
                // the rest of the collection is synced into LikeState here, in
                // this ViewModel's scope, so it is cancelled with the screen and
                // a liked track past the first page still reads as liked.
                page.likedContinuation?.let { token -> syncLikedMusic(identity, token) }
                if (page.isEmpty) UiState.Error(text(R.string.library_empty))
                else UiState.Success(page.copy(likedContinuation = null))
            },
            onFailure = { UiState.Error(it.friendly()) },
        )
        if (identity == listenerKey()) _library.value = next
    }

    /**
     * Follows Liked Music's continuation chain to exhaustion, seeding each
     * page's ids into [LikeState] so every liked track reads as liked.
     *
     * Scoped to [viewModelScope] — a re-fetch of the library cancels and
     * replaces it, and it dies with the screen. It only ever seeds ids, never
     * retaining the full songs for pages already behind the tab.
     *
     * [identity] is the listener this token belongs to, checked before every
     * page: [LikeState] is a single shared map, not scoped per account, so a
     * sync still in flight when the listener switches must stop rather than
     * go on seeding the old account's likes into the new one's session.
     */
    private fun syncLikedMusic(identity: String?, token: String) {
        likedSyncJob?.cancel()
        likedSyncJob = viewModelScope.launch {
            YtMusicRepository.syncLikedMusic(token) { next ->
                if (identity != listenerKey()) null else YtMusicRepository.moreSongs(next).getOrNull()
            }
        }
    }

    /**
     * The account's listening history.
     *
     * Loaded on each visit rather than cached: it is a page whose whole subject
     * is what happened most recently, and one that opened showing the state it
     * was in last time would be answering a different question. Guests get the
     * signed-out message straight away, since there is no account to have a
     * history on.
     */
    fun loadHistory() {
        if (!_signedIn.value) {
            _history.value = UiState.Error(text(R.string.history_sign_in_required))
            return
        }
        if (AppSettings.effectiveOffline.value) {
            _history.value = UiState.Error(text(R.string.listen_together_server_offline_dash))
            return
        }
        val identity = listenerKey()
        _history.value = UiState.Loading
        viewModelScope.launch {
            val next = YtMusicRepository.history().fold(
                onSuccess = { songs ->
                    if (songs.isEmpty()) UiState.Error(text(R.string.history_empty))
                    else UiState.Success(songs)
                },
                onFailure = { UiState.Error(it.friendly()) },
            )
            if (identity == listenerKey()) _history.value = next
        }
    }

    /** Removes a track from the account's listening history via its feedback token. Optimistically removes it from the in-memory list on success; leaves the list untouched on failure. */
    fun removeFromHistory(token: String, onSuccess: () -> Unit = {}, onFailure: (Throwable) -> Unit = {}) {
        viewModelScope.launch {
            YtMusicRepository.removeFromHistory(token).onSuccess {
                // Optimistically remove only the first entry whose feedbackToken matches, so the list updates immediately without a loading flash
                val current = _history.value
                if (current is UiState.Success) {
                    _history.value = current.copy(data = current.data.filterNot { it.feedbackToken == token })
                }
                // Invalidate the in-memory history cache so the next load fetches fresh data from YouTube
                YtMusicRepository.invalidateHistoryCache()
                onSuccess()
            }.onFailure {
                // Keep the existing history list untouched — do NOT replace it with an error
                Log.w("BitChord", "removeFromHistory failed: ${it.message}")
                onFailure(it)
            }
        }
    }

    /** Recent searches, kept on device as rich entity records. */
    val searchHistory: StateFlow<List<SearchHistoryEntity>> = SearchHistory.recent

    /**
     * Records a full entity payload in the history — used when the user taps
     * a suggestion, result row, or typeahead card so the recents list shows
     * real artwork and metadata instead of raw text.
     */
    fun recordEntity(entity: SearchHistoryEntity) = SearchHistory.record(entity)

    /**
     * Records a track entity from a search hit.
     * Checks _typeaheadResults first (live media while typing), then _results
     * (committed search). Falls back to recording the raw query if no song data
     * is available.
     */
    fun recordSearch() {
        val q = _query.value.trim()
        if (q.isEmpty()) return
        // Prefer typeahead results — they are live and always available while typing.
        val fromTypeahead = _typeaheadResults.value.firstOrNull {
            it is SearchResult.TopTrack || it is SearchResult.Track
        }
        if (fromTypeahead is SearchResult.Track) {
            recordEntity(SearchHistoryEntity(
                id = fromTypeahead.song.videoId,
                title = fromTypeahead.song.title,
                subtitle = listOfNotNull(fromTypeahead.song.artist).joinToString(" · "),
                artworkUrl = fromTypeahead.song.thumbnailUrl,
                entityType = EntityType.TRACK,
            ))
            return
        }
        if (fromTypeahead is SearchResult.TopTrack) {
            recordEntity(SearchHistoryEntity(
                id = fromTypeahead.song.videoId,
                title = fromTypeahead.song.title,
                subtitle = listOfNotNull(fromTypeahead.song.artist).joinToString(" · "),
                artworkUrl = fromTypeahead.song.thumbnailUrl,
                entityType = EntityType.TRACK,
            ))
            return
        }
        // Fall back to committed search results.
        val topResult = (_results.value as? UiState.Success)?.data?.firstOrNull {
            it is SearchResult.TopTrack || it is SearchResult.Track
        }
        if (topResult is SearchResult.Track) {
            recordEntity(SearchHistoryEntity(
                id = topResult.song.videoId,
                title = topResult.song.title,
                subtitle = listOfNotNull(topResult.song.artist).joinToString(" · "),
                artworkUrl = topResult.song.thumbnailUrl,
                entityType = EntityType.TRACK,
            ))
        } else if (topResult is SearchResult.TopTrack) {
            recordEntity(SearchHistoryEntity(
                id = topResult.song.videoId,
                title = topResult.song.title,
                subtitle = listOfNotNull(topResult.song.artist).joinToString(" · "),
                artworkUrl = topResult.song.thumbnailUrl,
                entityType = EntityType.TRACK,
            ))
        } else {
            // Fallback: record as a raw-text entity for backwards compatibility
            recordEntity(SearchHistoryEntity(
                id = "q:$q",
                title = q,
                subtitle = "",
                artworkUrl = null,
                entityType = EntityType.TRACK,
            ))
        }
    }

    /**
     * Runs a term the user picked out of a list rather than typed — a recent
     * search, or one of [suggestions] — and floats it to the top of the
     * history. Picking is as deliberate as submitting, so it searches on the
     * spot.
     *
     * Recording happens downstream via [recordSearch] when the user actually
     * interacts with a result (taps a song, album, or artist card), which
     * ensures the saved entity carries real artwork and metadata instead of
     * a blank placeholder.
     */
    fun searchFor(term: String) {
        linkResolveJob?.cancel()
        resolvingLinkQuery = null
        _query.value = term
        searchSubmitted = true
        _suggestions.value = emptyList()
        _typeaheadResults.value = emptyList()
        // Signed in, like any search the user commits to: an anonymous search
        // ranks by what is popular, not by what this account listens to. A
        // term picked here is a whole query, the same one YouTube Music's own
        // app files in history when its suggestion is tapped.
        runSearch()
    }

    fun removeSearch(id: String) = SearchHistory.remove(id)

    fun clearSearchHistory() = SearchHistory.clear()

    fun onQueryChange(newValue: String) {
        _query.value = newValue
        if (newValue != resolvingLinkQuery) {
            linkResolveJob?.cancel()
            resolvingLinkQuery = null
        }
        if (newValue.isBlank()) {
            searchSubmitted = false
            _suggestions.value = emptyList()
            _typeaheadResults.value = emptyList()
            _results.value = null
            addonSearchJob?.cancel()
            _addonResults.value = null
            // The list is about to switch from search results to recent
            // searches (or the empty state) — without this it can keep
            // whatever scroll offset the results list was left at, landing
            // the new, much shorter list somewhere other than the top.
            _searchScrollReset.value += 1
            return
        }
        // Reset the submission gate so typeahead pipelines fire again.
        searchSubmitted = false
        // The Library source answers from the device on every keystroke (see
        // [libraryResults]); YouTube's completions and link resolution have
        // nothing to add to it.
        if (_searchSource.value == SearchSource.LIBRARY) return
        val parsedLink = MusicLinkParser.parseText(newValue)
        if (parsedLink != null) {
            resolveLinkAndSearch(newValue, parsedLink)
            return
        }
        if (_searchSource.value != SearchSource.YOUTUBE) return
        // While typing, surface text completions — the pipeline already feeds
        // them through [suggestRequests] and publishes results via typeahead.
        suggestRequests.tryEmit(newValue)
    }

    /**
     * Commits the current query text: clears suggestions/typeahead, runs the
     * full search, and records the term in history for future recall.
     */
    fun submitSearch() {
        val q = _query.value.trim()
        if (q.isEmpty() || _searchSource.value == SearchSource.LIBRARY) return
        val parsedLink = MusicLinkParser.parseText(q)
        if (parsedLink != null) {
            if (linkResolveJob?.isActive == true && resolvingLinkQuery?.trim() == q) return
            resolveLinkAndSearch(_query.value, parsedLink)
            return
        }
        searchSubmitted = true
        _suggestions.value = emptyList()
        _typeaheadResults.value = emptyList()
        if (_searchSource.value == SearchSource.ADDONS) {
            runAddonSearch(q)
            return
        }
        runSearch(refresh = true)
    }

    /**
     * Deciphers a pasted YT Music or external platform link into `"title artist"`
     * and runs a normal search with that resolved query.
     */
    private fun resolveLinkAndSearch(rawInput: String, parsedLink: ParsedMusicLink) {
        linkResolveJob?.cancel()
        resolvingLinkQuery = rawInput
        searchSubmitted = true
        _suggestions.value = emptyList()
        _typeaheadResults.value = emptyList()
        _searchScrollReset.value += 1
        val targetSource = _searchSource.value
        if (targetSource == SearchSource.ADDONS) {
            addonSearchJob?.cancel()
            _addonResults.value = UiState.Loading
        } else {
            _results.value = UiState.Loading
        }
        linkResolveJob = viewModelScope.launch {
            if (parsedLink is ParsedMusicLink.External &&
                (com.music.bitchord.playback.ExternalPlaylist.parseRef(parsedLink.url) != null ||
                    com.music.bitchord.playback.ExternalPlaylist.isShortLink(parsedLink.url))
            ) {
                val playlist = com.music.bitchord.playback.ExternalPlaylist.resolve(parsedLink.url)
                if (_query.value != rawInput) return@launch
                if (playlist != null && playlist.tracks.isNotEmpty()) {
                    resolvingLinkQuery = null
                    if (targetSource == SearchSource.ADDONS) {
                        _addonResults.value = null
                    } else {
                        _results.value = null
                    }
                    openExternalPlaylist(playlist)
                    return@launch
                }
            }
            val resolvedQuery = SearchLinkResolver.default.resolve(parsedLink)
            if (_query.value != rawInput) return@launch
            resolvingLinkQuery = null
            if (resolvedQuery.isNullOrBlank()) {
                val error = UiState.Error(text(R.string.couldnt_open_link))
                if (targetSource == SearchSource.ADDONS) {
                    _addonResults.value = error
                } else {
                    _results.value = error
                }
                return@launch
            }
            if (targetSource == SearchSource.ADDONS) {
                _query.value = resolvedQuery
                searchSubmitted = true
                runAddonSearch(resolvedQuery)
            } else {
                searchFor(resolvedQuery)
            }
        }
    }

    /**
     * Asks every enabled addon for [q] in parallel. A slow or failing addon
     * only costs its own rows; the list is the rest of them, round-robin so
     * no single catalogue buries the others.
     */
    private fun runAddonSearch(q: String) {
        SearchHistory.recordAddonQuery(q)
        addonSearchJob?.cancel()
        _searchScrollReset.value += 1
        // Every enabled addon, including ones the connection's quality setting
        // skips for playback: their rows are still worth seeing, and the
        // search page dims them and says why on a tap — see `isBlocked` there.
        val addons = SourceRegistry.active().filterIsInstance<AddonSource>()
        if (addons.isEmpty()) {
            _addonResults.value = UiState.Error(text(R.string.search_addons_none))
            return
        }
        _addonResults.value = UiState.Loading
        addonSearchJob = viewModelScope.launch {
            val perAddon = coroutineScope {
                addons.map { addon ->
                    async {
                        withTimeoutOrNull(ADDON_SEARCH_TIMEOUT_MS) {
                            runCatching { addon.search(q, limit = ADDON_SEARCH_LIMIT) }.getOrDefault(emptyList())
                        } ?: emptyList()
                    }
                }.map { it.await() }
            }
            val merged = buildList {
                val longest = perAddon.maxOfOrNull { it.size } ?: 0
                for (i in 0 until longest) perAddon.forEach { rows -> rows.getOrNull(i)?.let(::add) }
            }
            _addonResults.value = UiState.Success(merged)
        }
    }

    /**
     * Points the Search tab at YouTube Music or at the Local Music folder.
     *
     * The query carries over: whatever is in the field is answered again by
     * the source just picked, so flipping is a way to compare the two rather
     * than a reset.
     */
    fun setSearchSource(source: SearchSource) {
        if (_searchSource.value == source) return
        _searchSource.value = source
        _suggestions.value = emptyList()
        _typeaheadResults.value = emptyList()
        _searchScrollReset.value += 1
        when (source) {
            SearchSource.LIBRARY -> loadLibrarySongs()
            SearchSource.YOUTUBE -> submitSearch()
            SearchSource.ADDONS -> if (_query.value.isNotBlank()) submitSearch()
        }
    }

    /**
     * Reads the Local Music folder for the Library source. Re-read on every
     * switch to it, so files added since — or a permission granted since —
     * are in the next answer; the last list stays up meanwhile.
     */
    fun loadLibrarySongs() {
        viewModelScope.launch {
            val context = getApplication<Application>()
            _librarySongs.value = if (!LocalMediaRepository.hasStoragePermission(context)) {
                UiState.Error(text(R.string.storage_required_read))
            } else {
                runCatching { LocalMediaRepository.getLocalMusic(context) }.fold(
                    onSuccess = { songs ->
                        if (songs.isEmpty()) UiState.Error(text(R.string.no_local_audio_found))
                        else UiState.Success(songs)
                    },
                    onFailure = { UiState.Error(text(R.string.no_local_audio_found)) },
                )
            }
        }
    }

    fun onFilterChange(value: SearchFilter) {
        if (_filter.value == value) return
        _filter.value = value
        searchSubmitted = true
        // A tab already fetched for this query is shown from the cache rather
        // than asked again; one that has not been is fetched signed in, so its
        // ranking is the account's like the rest of the search.
        runSearch()
    }

    /**
     * A search asked for, as a request the pipeline below decides what to do
     * with.
     *
     * [requestId] is what makes a late answer harmless: a response is only
     * written to the screen if its id is still the newest one asked for.
     *
     * [refresh] sends the request even when this exact query is cached: an
     * explicit submit is what files the query in the account's history, and
     * what the user reaches for to get a fresh answer.
     */
    private data class SearchRequest(
        val query: String,
        val filter: SearchFilter,
        val requestId: Long,
        val refresh: Boolean = false,
    )

    private fun cacheKey(query: String, filter: SearchFilter) =
        "${filter.name}:${query.trim().lowercase(Locale.ROOT)}"

    /**
     * The results of the longest earlier query this one starts with — near
     * enough to leave up while the narrower search runs.
     */
    private fun prefixMatch(query: String, filter: SearchFilter): List<SearchResult>? {
        val normalized = query.trim()
        if (normalized.isEmpty()) return null
        val prefix = "${filter.name}:"
        return searchCache.snapshot()
            .filterKeys { it.startsWith(prefix) && normalized.startsWith(it.removePrefix(prefix), true) }
            .maxByOrNull { it.key.length }
            ?.value
            ?.rows
    }

    private fun runSearch(refresh: Boolean = false) {
        val query = _query.value
        if (query.isBlank()) {
            // Nothing in flight can still be waiting to overwrite this: the
            // id it would be checked against has already moved past it.
            newestRequestId.incrementAndGet()
            searchPrefetchJob?.cancel()
            djSetProbeJob?.cancel()
            lastProbedDjQuery = ""
            _djSetsAvailable.value = false
            if (_filter.value == SearchFilter.DJ_SETS) {
                _filter.value = SearchFilter.ALL
            }
            searchSession = null
            _searchLoadingMore.value = false
            _results.value = null
            return
        }
        probeDjSetsAvailability(query, refresh)
        val id = newestRequestId.incrementAndGet()
        _searchScrollReset.value += 1
        searchSession = null
        searchTouched = false
        _searchLoadingMore.value = false
        searchRequests.tryEmit(SearchRequest(query, _filter.value, id, refresh))
    }

    /**
     * Checks in the background whether [query] has continuous DJ sets / enganchados.
     * Populates [searchCache] on hit so switching to [SearchFilter.DJ_SETS] is instant.
     */
    private fun probeDjSetsAvailability(query: String, force: Boolean) {
        val norm = query.trim().lowercase(Locale.ROOT)
        if (norm.isEmpty()) return
        // When the user explicitly searches for a set, enganchado, or mix,
        // those results stay directly in SearchFilter.ALL — do not split them
        // into a separate DJ_SETS tab.
        if (TrackFilter.queryRequestsDjSet(query)) {
            djSetProbeJob?.cancel()
            lastProbedDjQuery = norm
            _djSetsAvailable.value = false
            if (_filter.value == SearchFilter.DJ_SETS) {
                _filter.value = SearchFilter.ALL
            }
            return
        }
        if (!force && norm == lastProbedDjQuery) return
        lastProbedDjQuery = norm
        djSetProbeJob?.cancel()

        val djKey = cacheKey(query, SearchFilter.DJ_SETS)
        val cached = searchCache.get(djKey)
        val isFresh = cached != null &&
            (System.currentTimeMillis() - cached.cachedAtMs) <= SEARCH_CACHE_TTL_MS
        if (cached != null && isFresh && !force) {
            val hasSets = cached.rows.isNotEmpty()
            _djSetsAvailable.value = hasSets
            if (!hasSets && _filter.value == SearchFilter.DJ_SETS) {
                _filter.value = SearchFilter.ALL
            }
            return
        }

        if (_filter.value != SearchFilter.DJ_SETS) {
            _djSetsAvailable.value = false
        }
        djSetProbeJob = viewModelScope.launch {
            val result = YtMusicRepository.searchPage(query, SearchFilter.DJ_SETS, anonymous = false)
            if (_query.value.trim().lowercase(Locale.ROOT) != norm) return@launch
            result.onSuccess { page ->
                searchCache.put(djKey, SearchCacheEntry(page.rows, page.continuation))
                val hasSets = page.rows.isNotEmpty()
                _djSetsAvailable.value = hasSets
                if (!hasSets && _filter.value == SearchFilter.DJ_SETS) {
                    _filter.value = SearchFilter.ALL
                    runSearch()
                }
            }
        }
    }

    /**
     * The search pipeline, started once and left running for the lifetime of
     * the view model.
     *
     * The point of it being one long-lived collector is that a new search no
     * longer cancels the request before it out of a fresh coroutine.
     * Cancelling a call mid-flight tears down its socket, and on a pooled HTTP
     * client that is felt by whatever picks that connection up next — which is
     * how one search could end in "Software caused connection abort" for a
     * request that was never itself in any trouble.
     *
     * There is no debounce here any more, and nothing to absorb: a search is
     * only ever asked for by a deliberate act — the search button, a
     * suggestion or history row, a filter tab — so the request that arrives is
     * already the one the user meant, and making them wait out a timer for it
     * would be a delay with nothing behind it. Typing asks
     * [startSuggestPipeline] for completions instead and leaves the results
     * alone.
     */
    private fun startSearchPipeline() = viewModelScope.launch {
        searchRequests
            .collectLatest { request ->
                val key = cacheKey(request.query, request.filter)
                // Something to look at immediately: the exact answer if this
                // query has been run before, otherwise the closest earlier
                // one. Only fall back to a spinner with neither.
                val exact = searchCache.get(key)
                val isFresh = exact != null &&
                    (System.currentTimeMillis() - exact.cachedAtMs) <= SEARCH_CACHE_TTL_MS
                val cached = exact?.rows ?: prefixMatch(request.query, request.filter)
                _results.value = cached?.let { UiState.Success(it) } ?: UiState.Loading
                // An explicit submit still has to reach the server even when
                // the same query is cached: that call is what records it in
                // the account's history.
                if (exact != null && isFresh && !request.refresh) {
                    // A lyrics answer that came too late to show the first
                    // time is remembered; going back to the query shows it.
                    val rows = LyricLift.shared.remembered(request.query, request.filter, exact.rows)
                    if (rows !== exact.rows) {
                        searchCache.put(key, exact.copy(rows = rows))
                        _results.value = UiState.Success(rows)
                    }
                    searchSession = SearchSession(key, request.requestId, request.filter, exact.continuation)
                    prefetchSearchResults(rows)
                    return@collectLatest
                }

                if (request.filter.requiresAuth && !_signedIn.value) {
                    _results.value = UiState.Error(text(R.string.library_sign_in_description))
                    return@collectLatest
                }

                // Search is YouTube's alone. A module is a *substitution*
                // layer, not a catalogue to browse: it never has cover art,
                // radio, related tracks or an album page, so its rows arrived
                // in the results list looking like YouTube's and then behaved
                // nothing like them. Every track found here takes the ordinary
                // YouTube path and is handed to the module at playback time —
                // see [SourceResolver.substituteForYouTube] — which upgrades
                // the ones it holds without any of them having to be a
                // separate row to pick between.
                // Signed in whenever there is an account: YouTube ranks a
                // search by the listener's history, and an anonymous one is
                // what filled results with songs the user never plays.
                coroutineScope {
                    // Asked alongside YouTube, never before it: the lyrics
                    // site must not make the results wait. See [LyricLift].
                    val startedAt = System.currentTimeMillis()
                    val lyrics = LyricLift.shared.start(this, request.query, request.filter)
                    val result = YtMusicRepository.searchPage(request.query, request.filter, anonymous = false)
                    // A search that has been superseded shouldn't land on screen,
                    // whether it succeeded or failed.
                    if (request.requestId != newestRequestId.get()) {
                        lyrics?.cancel()
                        return@coroutineScope
                    }
                    val page = result.getOrElse { failure ->
                        lyrics?.cancel()
                        _results.value = UiState.Error(failure.friendly())
                        return@coroutineScope
                    }
                    if (lyrics == null) {
                        _results.value = published(page, key, request.requestId)
                        return@coroutineScope
                    }
                    LyricLift.shared.run(
                        query = request.query,
                        rows = page.rows,
                        lyrics = lyrics,
                        startedAt = startedAt,
                        showFirst = { rows -> _results.value = published(page.copy(rows = rows), key, request.requestId) },
                        current = { (_results.value as? UiState.Success)?.data },
                        mayMove = { request.requestId == newestRequestId.get() && !searchTouched },
                        showLifted = { rows -> showLifted(key, rows) },
                    )
                }
            }
    }

    /** Shows [rows] in place of the current results, remembers them, and keeps the list at the top. */
    private fun showLifted(key: String, rows: List<SearchResult>) {
        val session = searchSession ?: return
        searchCache.put(key, SearchCacheEntry(rows, session.continuation))
        _results.value = UiState.Success(rows)
        // The list is resting at the top (or it would count as touched):
        // keep it there, so the lifted rows are what shows, not the row that
        // used to be first.
        _searchScrollReset.value += 1
    }

    /**
     * The listener scrolled the results or acted on one. From then until the
     * next search, a late lyrics answer no longer moves rows to the top.
     */
    fun onSearchResultsTouched() {
        searchTouched = true
    }

    /**
     * Continues the visible search only when the list reaches its end. This is
     * deliberately separate from the first-page request: waiting for every
     * continuation was the reason a search sat on a spinner for seconds.
     */
    fun loadMoreSearchResults() {
        val session = searchSession ?: return
        val token = session.continuation ?: return
        if (_searchLoadingMore.value) return
        _searchLoadingMore.value = true
        viewModelScope.launch {
            val next = YtMusicRepository.searchContinuation(
                token = token,
                filter = session.filter,
                anonymous = false,
                query = _query.value,
            )
            val stillCurrent = searchSession == session && session.requestId == newestRequestId.get()
            if (stillCurrent) {
                next.onSuccess { page ->
                    val current = (_results.value as? UiState.Success)?.data.orEmpty()
                    val merged = (current + page.rows).distinctBy(::searchResultKey)
                    searchCache.put(session.key, SearchCacheEntry(merged, page.continuation))
                    searchSession = session.copy(continuation = page.continuation)
                    _results.value = UiState.Success(merged)
                }
                _searchLoadingMore.value = false
            }
        }
    }

    /**
     * The typeahead pipeline, alongside [startSearchPipeline] and for the same
     * structural reason — one long-lived collector rather than a coroutine per
     * keystroke, so a lookup the user has typed past doesn't take a pooled
     * socket down with it.
     *
     * This one *does* debounce, and that isn't the timer that was taken off the
     * search. It's two orders of magnitude shorter, and it's paid for by the
     * request behind it being a few hundred bytes rather than a full page of
     * results — a burst of keystrokes shouldn't each cost a round trip, but the
     * gap has to be short enough that the list is up before the next letter is
     * typed. Nothing is waiting on it either way: the row the user typed is
     * already on screen from the keystroke itself.
     *
     * A failure is left on the floor. There is no worthwhile way to report
     * "couldn't suggest anything" in a list of suggestions, and the typed text
     * is standing there as a working first row regardless.
     */
    @OptIn(FlowPreview::class)
    private fun startSuggestPipeline() = viewModelScope.launch {
        // Whether a list for [input] is still wanted. False once the field has
        // moved on: typed further, or searched — which empties [_suggestions],
        // and a late answer writing to it would reopen the suggestions over
        // the results the user is by then reading.
        fun stillWanted(input: String) = _query.value == input && !searchSubmitted

        suggestRequests
            .debounce(SUGGEST_DEBOUNCE_MS)
            .collectLatest { input ->
                if (!stillWanted(input)) return@collectLatest
                val fetched = YtMusicRepository.searchSuggestions(input).getOrNull()
                    ?: return@collectLatest
                // Asked again on the way back; the field is live throughout.
                if (!stillWanted(input)) return@collectLatest
                _suggestions.value = listOf(input) +
                    fetched.filterNot { it.equals(input, ignoreCase = true) }
            }
    }

    /**
     * Parallel pipeline that fetches live media results (tracks, artists,
     * albums) for the current query text. Runs alongside [startSuggestPipeline]
     * with its own debounce so a fast typist doesn't saturate the network.
     */
    @OptIn(FlowPreview::class)
    private fun startTypeaheadMediaPipeline() = viewModelScope.launch {
        suggestRequests
            .debounce(TYPEAHEAD_MEDIA_DEBOUNCE_MS)
            .collectLatest { input ->
                if (input.isBlank()) {
                    _typeaheadResults.value = emptyList()
                    return@collectLatest
                }
                // Only show media results while the user is still typing — not
                // reading committed search results. The query-text check on its
                // own isn't enough: a late suggestion callback can repopulate
                // _suggestions after submission, and we must not re-open the
                // typeahead dropdown under an already-committed search.
                if (searchSubmitted) {
                    _typeaheadResults.value = emptyList()
                    return@collectLatest
                }
                val result = YtMusicRepository.searchTypeahead(input).getOrNull()
                // If the field moved on, drop the result silently.
                if (_query.value != input) {
                    _typeaheadResults.value = emptyList()
                    return@collectLatest
                }
                // Cap results so the dropdown doesn't grow unbounded.
                val typeaheadRows = result?.rows.orEmpty().take(TYPEAHEAD_MAX_RESULTS)
                _typeaheadResults.value = typeaheadRows
                if (typeaheadRows.isNotEmpty()) {
                    prefetchSearchResults(typeaheadRows)
                }
            }
    }

    /** Caches and publishes the initial result page without waiting for later pages. */
    private fun published(
        page: YtMusicRepository.SearchPage,
        key: String,
        requestId: Long,
    ): UiState<List<SearchResult>> {
        val rows = page.rows
        if (rows.isEmpty()) return UiState.Error(text(R.string.no_results))
        searchCache.put(key, SearchCacheEntry(rows, page.continuation))
        searchSession = SearchSession(key, requestId, _filter.value, page.continuation)
        prefetchSearchResults(rows)
        return UiState.Success(rows)
    }

    private fun searchResultKey(row: SearchResult): String = when (row) {
        is SearchResult.TopTrack -> "v:${row.song.videoId}"
        is SearchResult.Track -> "v:${row.song.videoId}"
        is SearchResult.Browse -> "b:${row.item.browseId}"
    }

    private fun Song.toUpcoming(): AudioCache.Upcoming = AudioCache.Upcoming(
        mediaId = videoId,
        target = TrackMatcher.Target(
            title = title,
            artist = artist,
            durationSec = TrackMatcher.secondsOf(durationText),
            album = albumName,
            isExplicit = isExplicit,
            isVideo = isVideo,
        ),
    )

    /**
     * Preloads search results as soon as they land (or hit cache):
     * 1. Any artist appearing in the first [SEARCH_ARTIST_PREFETCH_LIMIT] results
     *    has their full artist page fetched and cached so opening it is instant.
     * 2. The first [SEARCH_SONG_PREFETCH_LIMIT] songs have their opening seconds
     *    preloaded in priority order at the best available quality.
     */
    private fun prefetchSearchResults(rows: List<SearchResult>) {
        searchPrefetchJob?.cancel()
        val artistItems = rows.take(SEARCH_ARTIST_PREFETCH_LIMIT)
            .mapNotNull { row ->
                (row as? SearchResult.Browse)
                    ?.item
                    ?.takeIf { browseTypeOf(it.browseId, it.type) == BrowseType.ARTIST }
            }
            .distinctBy { it.browseId }
        val topSongs = rows.mapNotNull { row ->
            when (row) {
                is SearchResult.TopTrack -> row.song
                is SearchResult.Track -> row.song
                is SearchResult.Browse -> null
            }
        }.distinctBy { it.videoId }.take(SEARCH_SONG_PREFETCH_LIMIT)

        if (artistItems.isEmpty() && topSongs.isEmpty()) return

        searchPrefetchJob = viewModelScope.launch {
            artistItems.forEach { item ->
                launch {
                    val artistId = item.browseId
                    val artistName = item.title
                    YtMusicRepository.artistPage(artistId).onSuccess { page ->
                        val effectiveName = page.name ?: artistName
                        val catalogue = AppleCatalogue.titlesOf(page)
                        val appleArt = AppleArtistArtRepository.artFor(artistId, effectiveName) { catalogue }
                        val finalPhoto = appleArt?.heroUrl
                            ?: page.thumbnailUrl?.artworkAt(HEADER_ART_PX)
                            ?: page.thumbnailUrl
                        val urls = buildList {
                            finalPhoto?.let { add(it) }
                            appleArt?.logoUrl?.let { add(it) }
                        }
                        if (urls.isNotEmpty()) {
                            prefetchArtwork(getApplication(), urls)
                        }
                    }
                }
            }
            if (topSongs.isNotEmpty()) {
                AudioCache.prefetchSongsHead(topSongs.map { it.toUpcoming() })
            }
        }
    }

    private fun prefetchArtistSongs(songs: List<Song>) {
        val topSongs = songs.distinctBy { it.videoId }.take(SEARCH_SONG_PREFETCH_LIMIT)
        if (topSongs.isEmpty()) return
        artistSongsPrefetchJob?.cancel()
        artistSongsPrefetchJob = viewModelScope.launch {
            AudioCache.prefetchSongsHead(topSongs.map { it.toUpcoming() })
        }
    }

    companion object {
        /** Pauses before each new try of a playlist batch that failed to add. */
        private val ADD_RETRY_WAITS_MS = listOf(3_000L, 10_000L)

        /** Today's Top Picks row, kept so the next launch paints it before any request. */
        private const val TOP_PICKS_FILE = "top_picks_v4.json"

        /** Plays this week below which the top song is not called "your song of the week". */
        private const val WEEK_SONG_MIN_PLAYS = 3

        /** Per-addon budget for the Addons search tab; a slow addon is left out, not waited on. */
        private const val ADDON_SEARCH_TIMEOUT_MS = 12_000L
        private const val ADDON_SEARCH_LIMIT = 20

        /** How many Spotify songs are found between two saves of the playlist being matched. */
        private const val SPOTIFY_SAVE_EVERY = 20

        /** Apple rows looked up at once: gentler than a Spotify import, it runs on every visit. */
        private const val APPLE_MATCH_PARALLELISM = 3
        private const val APPLE_REFRESH_LAUNCH_DELAY_MS = 20_000L

        /**
         * How long a keystroke waits before the typeahead is asked about it.
         *
         * Not the search's timer — searches aren't on a timer any more. This
         * one only stops a fast typist spending a round trip per letter, so it
         * wants to be as short as it can be while still collapsing a burst:
         * long enough that "cold" isn't four lookups, short enough that the
         * list is up by the time the thumb has left the key.
         */
        const val SUGGEST_DEBOUNCE_MS = 180L

        /**
         * Debounce for the parallel media-search pipeline. Slightly longer than
         * text suggestions so it doesn't fire on every single keystroke — a
         * full search is heavier than a suggestion request, and the UI only
         * needs a few results to fill the dropdown.
         */
        const val TYPEAHEAD_MEDIA_DEBOUNCE_MS = 350L

        /**
         * Maximum number of live media results shown in the typeahead dropdown.
         * Enough to give variety without making the list unscrollable.
         */
        const val TYPEAHEAD_MAX_RESULTS = 15

        const val SEARCH_CACHE_ENTRIES = 200
        private const val SEARCH_CACHE_TTL_MS = 30L * 60 * 1000
        private const val SEARCH_ARTIST_PREFETCH_LIMIT = 7
        private const val SEARCH_SONG_PREFETCH_LIMIT = 2

        /**
         * What a page with an empty listing says.
         *
         * Named because it is a state one can be got *out* of, not just a
         * message: an own playlist with nothing in it lands here, and adding the
         * first track to it has to be able to tell "this page is empty" apart
         * from "this page failed to load" — see [appendToOpenPlaylist].
         */

        /**
         * What a downloaded playlist's page says once the files under it are
         * gone.
         *
         * A record here outlives the folder it names — the user is expected to
         * manage Downloads with a file manager — so this is a state its page has
         * to be able to reach, not an error. Named because three places say it:
         * the page, its refresh, and the long-press menu that queues it without
         * opening it.
         */

        fun browseTypeOf(browseId: String, fallback: BrowseType = BrowseType.OTHER): BrowseType {
            val cleanId = if (browseId.startsWith("MPLA")) browseId.removePrefix("MPLA") else browseId
            return when {
                // Built for playlists, but an album downloaded whole opens through
                // the same prefix, and its page should read as the album it is.
                cleanId.startsWith(Downloads.PLAYLIST_PREFIX) ->
                    Downloads.recordIdOf(cleanId)
                        ?.let { Downloads.collections.value[it] }
                        ?.takeIf { !it.playlist }
                        ?.let { BrowseType.ALBUM }
                        ?: BrowseType.PLAYLIST
                cleanId.startsWith(LocalGroups.PREFIX) -> LocalGroups.typeOf(cleanId) ?: fallback
                cleanId.startsWith(OfflinePlaylists.PREFIX) -> BrowseType.PLAYLIST
                cleanId.startsWith("UC") -> BrowseType.ARTIST
                cleanId.startsWith("MPREb") || cleanId.startsWith("VLOLAK") || cleanId.startsWith("OLAK") -> BrowseType.ALBUM
                cleanId.startsWith("VL") || cleanId.startsWith("PL") -> BrowseType.PLAYLIST
                else -> fallback
            }
        }
    }

    /**
     * A remote file library behind a `local:` page: how to list it and what
     * an empty listing says. One entry per library keeps the detail loader,
     * the refresher and the queue collector from each repeating the switch —
     * a third library adds one line here and nothing anywhere else.
     */
    private data class RemoteLibrary(
        val emptyRes: Int,
        val songs: suspend () -> List<Song>,
    )

    private fun remoteLibrary(browseId: String): RemoteLibrary? = when (browseId) {
        com.music.bitchord.data.webdav.WebDavConfig.BROWSE_ID ->
            RemoteLibrary(
                R.string.webdav_empty,
                com.music.bitchord.data.webdav.WebDavRepository::getSongs,
            )
        com.music.bitchord.data.smb.SmbConfig.BROWSE_ID ->
            RemoteLibrary(
                R.string.smb_empty,
                com.music.bitchord.data.smb.SmbRepository::getSongs,
            )
        else -> null
    }

    private suspend fun remoteSongsState(remote: RemoteLibrary): UiState<List<Song>> =
        com.music.bitchord.data.remote.RemoteListing.state(runCatching { remote.songs() }, text(remote.emptyRes))

    /**
     * Re-reads an open remote-library page after its server settings change.
     * A no-op when the page isn't open — the next visit lists fresh anyway.
     */
    private fun reloadRemoteDetail(browseId: String) {
        if (_detailStack.value.any { page -> page.browseId == browseId }) {
            reloadLocalDetail(browseId)
        }
    }

    fun openDetail(
        browseId: String,
        title: String,
        subtitle: String = "",
        thumbnailUrl: String? = null,
        type: BrowseType = BrowseType.OTHER,
    ) {
        val cleanBrowseId = if (browseId.startsWith("MPLA")) browseId.removePrefix("MPLA") else browseId
        // A fast double tap used to push two identical loading pages and launch
        // two identical browse requests. Besides wasting the connection, both
        // completions then raced to update every matching browse id in the
        // stack. The page is pushed synchronously, so this closes that window
        // without suppressing a deliberate revisit after the first page loads.
        if (_detailStack.value.lastOrNull()?.let {
                it.browseId == cleanBrowseId && it.songs is UiState.Loading
            } == true
        ) return
        if (cleanBrowseId.startsWith(SPOTIFY_PAGE_PREFIX)) {
            openSpotifyPage(cleanBrowseId, title, subtitle, thumbnailUrl)
            return
        }
        if (cleanBrowseId.startsWith("radio:")) {
            val videoId = cleanBrowseId.removePrefix("radio:")
            openRadioDetail(
                seedVideoId = videoId,
                title = title,
                artist = subtitle,
                thumbnailUrl = thumbnailUrl,
                songs = emptyList(),
            )
            return
        }
        val resolved = browseTypeOf(cleanBrowseId, type)
        if (resolved == BrowseType.ARTIST && cleanBrowseId.startsWith("UC")) {
            openArtistDetail(cleanBrowseId, title, subtitle, thumbnailUrl)
            return
        }
        if (openKeptCollection(cleanBrowseId, title, subtitle, thumbnailUrl, resolved)) return
        _detailStack.value += DetailPage(
            browseId = cleanBrowseId,
            title = title,
            subtitle = subtitle,
            thumbnailUrl = thumbnailUrl,
            songs = UiState.Loading,
            type = resolved,
        )
        matchApplePlaylist(cleanBrowseId)
        val autoSync = AppSettings.spotifyAutoSync.value
        val localSource = com.music.bitchord.data.spotify.LocalPlaylistStore.getPlaylist(cleanBrowseId)
        if (localSource != null && (
                com.music.bitchord.data.spotify.PlaylistRefresher.isStale(localSource) ||
                    (localSource.spotifyId != null && autoSync)
                )
        ) {
            refreshSourcePlaylist(localSource.browseId)
        } else if (autoSync && _signedIn.value && (cleanBrowseId.startsWith("VL") || cleanBrowseId.startsWith("PL"))) {
            com.music.bitchord.data.spotify.YouTubeExportLedger.spotifyIdForYoutubeId(cleanBrowseId)?.let { spotifyId ->
                val sp = SpotifyCache.getPlaylists()?.firstOrNull { it.id == spotifyId }
                    ?: com.music.bitchord.data.spotify.SpotifyPlaylist(
                        id = spotifyId,
                        name = title,
                        owner = null,
                        imageUrl = thumbnailUrl,
                    )
                com.music.bitchord.data.spotify.SpotifySync.start(
                    listOf(sp),
                    com.music.bitchord.data.spotify.SyncTarget.YouTube(),
                    automatic = true,
                )
            }
        }
        viewModelScope.launch {
            var sections = emptyList<HomeShelf>()
            // Callers that open an artist from a track — the player, the
            // long-press menu — only have that track's cover art and its full
            // credit ("A, B & C") to hand, so the page swaps in the artist's
            // own picture and name once they arrive.
            var artwork: String? = null
            var name: String? = null
            /**
             * The credit line, when the page had to supply its own.
             *
             * Only a link tapped outside the app arrives with neither — see
             * [com.music.bitchord.playback.MusicLink]. Every other caller was
             * looking at a card that already said this.
             */
            var credit: String? = null
            /** Set when the track list carries on past its first response. */
            var more: String? = null
            /** Tracks YouTube offers to round the playlist out — see [DetailPage.suggestedSongs]. */
            var suggested: List<Song> = emptyList()
            /** Whether this release is already saved — see [DetailPage.library]. */
            var library: LibraryState? = null
            /** YouTube's own "About" blurb — see [DetailPage.description]. */
            var description: String? = null
            /** Artist header stats — see [DetailPage.subscriberCountText]. */
            var subscriberCountText: String? = null
            var monthlyListenerCount: String? = null
            /** Whether this artist is subscribed to — see [DetailPage.subscription]. */
            var subscription: SubscriptionState? = null
            val localPlaylist = com.music.bitchord.data.spotify.LocalPlaylistStore.getPlaylist(cleanBrowseId)
            val remote = remoteLibrary(cleanBrowseId)
            // A release downloaded whole and opened by its YouTube id — the
            // Playlists shelf, a search hit — used to wait on the network for
            // tracks already on the device, and showed an error with no
            // connection at all. Its downloaded copy goes up first; the
            // online listing replaces it if and when that arrives.
            val onDevice = if (localPlaylist == null && remote == null && !cleanBrowseId.startsWith("local:")) {
                downloadedCopyOf(cleanBrowseId)
            } else {
                emptyList()
            }
            if (onDevice.isNotEmpty()) {
                _detailStack.value = _detailStack.value.map {
                    if (it.browseId == cleanBrowseId && it.songs is UiState.Loading) it.copy(songs = UiState.Success(onDevice)) else it
                }
            }
            if (localPlaylist != null) {
                name = localPlaylist.title
                credit = getApplication<Application>().getString(R.string.local_playlist_subtitle, localPlaylist.songs.size)
                artwork = localPlaylist.coverUrl
                    ?: localPlaylist.songs.firstOrNull { !it.thumbnailUrl.isNullOrBlank() }?.thumbnailUrl
            }
            // Named by the store rather than by whatever opened it, which
            // may be a "Playing from" label from before a rename.
            OfflinePlaylists.get(cleanBrowseId)?.let { name = it.title }
            val local = localPageState(cleanBrowseId)
            // Reopened by id alone — the player's "Playing from" — a page off
            // the device arrives with only its title, and offline nothing from
            // YouTube or Apple ever lends it a cover. It takes the cover and
            // credit its own card had instead.
            if (local is UiState.Success) {
                val record = Downloads.recordIdOf(cleanBrowseId)?.let { Downloads.collections.value[it] }
                val group = LocalGroups.groupOf(cleanBrowseId, local.data)
                if (thumbnailUrl == null) artwork = record?.thumbnailUrl ?: group?.thumbnailUrl
                if (subtitle.isBlank()) credit = (record?.subtitle ?: group?.subtitle)?.ifBlank { null }
            }
            val state = when {
                local != null -> local
                resolved == BrowseType.ARTIST -> {
                    YtMusicRepository.artistPage(cleanBrowseId).fold(
                        onSuccess = { page ->
                            sections = page.sections
                            artwork = page.thumbnailUrl
                            name = page.name
                            description = page.description
                            subscriberCountText = page.subscriberCountText
                            monthlyListenerCount = page.monthlyListenerCount
                            subscription = page.subscription
                            if (page.songs.isEmpty()) {
                                UiState.Error(text(R.string.no_tracks_here))
                            } else {
                                prefetchArtistSongs(page.songs)
                                UiState.Success(page.songs.withArtwork(thumbnailUrl ?: artwork))
                            }
                        },
                        onFailure = { UiState.Error(it.friendly()) },
                    )
                }
                else -> {
                    YtMusicRepository.browseSongs(cleanBrowseId).fold(
                        onSuccess = { page ->
                            // Free here — the page that returned these rows is
                            // the one thing that states who made the playlist,
                            // so its own menu never has to go and ask. Recorded
                            // even when the listing came back empty.
                            page.owned?.let { setPlaylistOwned(cleanBrowseId, it) }
                            // Only for the caller that had nothing: a card's own
                            // title is what the user just tapped, and must not
                            // be swapped for the header's wording underneath them.
                            page.header?.let { header ->
                                if (title.isBlank()) name = header.title
                                // Album cards often only carry the artist, while
                                // the page header also carries the release year.
                                // Prefer that richer line so the year appears
                                // directly below the artist on the album page.
                                if (resolved == BrowseType.ALBUM && header.subtitle.isNotBlank()) {
                                    credit = header.subtitle
                                } else if (subtitle.isBlank()) {
                                    credit = header.subtitle
                                }
                                if (thumbnailUrl == null) artwork = header.thumbnailUrl
                            }
                            description = page.description
                            if (resolved == BrowseType.ALBUM) {
                                sections = page.sections.withoutRelease(cleanBrowseId)
                            }
                            if (page.songs.isEmpty()) {
                                UiState.Error(text(R.string.no_tracks_here))
                            } else {
                                more = page.continuation
                                suggested = page.suggested.withArtwork(thumbnailUrl ?: artwork)
                                library = page.library
                                UiState.Success(page.songs.withArtwork(thumbnailUrl ?: artwork))
                            }
                        },
                        onFailure = { UiState.Error(it.friendly()) },
                    )
                }
            }
            // Update by id — the user may have pushed another page meanwhile.
            // A page showing its downloaded copy takes only a real listing: a
            // failed or empty fetch leaves the downloaded tracks up.
            _detailStack.value = _detailStack.value.map {
                if (it.browseId == cleanBrowseId &&
                    (it.songs is UiState.Loading || (onDevice.isNotEmpty() && state is UiState.Success))
                ) {
                    it.copy(
                        songs = state,
                        sections = sections,
                        thumbnailUrl = artwork ?: it.thumbnailUrl,
                        title = name ?: it.title,
                        subtitle = credit ?: it.subtitle,
                        suggestedSongs = suggested,
                        continuation = more,
                        library = library,
                        description = description,
                        subscriberCountText = subscriberCountText,
                        monthlyListenerCount = monthlyListenerCount,
                        subscription = subscription,
                    )
                } else {
                    it
                }
            }
            // Only once the first page is on screen: [fillIn] appends to it,
            // and has nothing to append to before this.
            more?.let { fillIn(browseId, it, thumbnailUrl ?: artwork) }
            // Read whole in one response — most albums: kept now, so the next
            // open shows it at once. A longer one is kept once [fillIn] ends.
            if (more == null && state is UiState.Success && local == null && onDevice.isEmpty()) {
                keepOpenCollection(browseId)
            }

            if (resolved == BrowseType.ALBUM && state is UiState.Success) {
                addArtistShelvesToAlbum(browseId, state.data, sections)
            }
        }
    }

    /**
     * An album page's own carousels are often thin. When it names no other
     * releases or no similar artists, they come from its artist's page — kept
     * after the first read, so usually without a request.
     */
    private fun addArtistShelvesToAlbum(browseId: String, songs: List<Song>, sections: List<HomeShelf>) {
        val artistId = songs.firstNotNullOfOrNull { it.artistId } ?: return
        if (!albumNeedsArtistShelves(sections, browseId)) return
        viewModelScope.launch {
            val artistPage = YtMusicRepository.cachedArtistPage(artistId)
                ?: YtMusicRepository.artistPage(artistId).getOrNull()
                ?: return@launch
            _detailStack.value = _detailStack.value.map { pageItem ->
                if (pageItem.browseId != browseId) return@map pageItem
                val extra = albumShelvesFromArtist(pageItem.sections, browseId, artistPage)
                if (extra.isEmpty()) pageItem else pageItem.copy(sections = pageItem.sections + extra)
            }
        }
    }

    /**
     * Reads ahead what the player's credits lead to — the playing track's
     * artist and album — so tapping either opens a page already read.
     */
    fun warmForNowPlaying(song: Song) {
        song.artistId?.let(BrowsePrefetcher::warmArtistNow)
        song.albumId?.let(BrowsePrefetcher::warmCollectionNow)
    }

    /**
     * An artist's page, opened on whatever is kept of it.
     *
     * A page read before goes up whole at once, at any age, and is read again
     * behind it when it is no longer current. One never read opens on its
     * landing — one request: photo, name, first songs, first card of every
     * shelf — and fills in with the full song list and discography when those
     * arrive, rather than holding a spinner until the last of them has.
     */
    private fun openArtistDetail(browseId: String, title: String, subtitle: String, thumbnailUrl: String?) {
        // A fast double tap: the page is already on top, drawn from what was kept.
        if (_detailStack.value.lastOrNull()?.browseId == browseId) return
        val kept = YtMusicRepository.cachedArtist(browseId)
        val cachedApple = AppleArtistArtRepository.cached(browseId)
        val initialThumbnail = cachedApple?.heroUrl
            ?: kept?.value?.thumbnailUrl?.artworkAt(HEADER_ART_PX)
            ?: kept?.value?.thumbnailUrl
            ?: thumbnailUrl
        _detailStack.value += DetailPage(
            browseId = browseId,
            title = title,
            subtitle = subtitle,
            thumbnailUrl = initialThumbnail,
            songs = UiState.Loading,
            type = BrowseType.ARTIST,
        )
        kept?.let { applyArtistPage(browseId, initialThumbnail, it.value, whole = it.complete) }
        if (kept != null && kept.complete && kept.ageMs() < YtMusicRepository.ARTIST_FRESH_MS) return
        // Only a page with nothing better on it takes a landing: one showing a
        // whole page, if an old one, would lose most of its songs to it.
        val takesLanding = kept?.complete != true
        viewModelScope.launch {
            YtMusicRepository.artistPage(browseId) { landing ->
                if (takesLanding) applyArtistPage(browseId, initialThumbnail, landing, whole = false)
            }.fold(
                onSuccess = { page ->
                    applyArtistPage(browseId, initialThumbnail, page, whole = true)
                    if (subtitle != USER_PAGE_SUBTITLE && AppleArtistArtRepository.cached(browseId) == null) {
                        val catalogue = AppleCatalogue.titlesOf(page)
                        val apple = AppleArtistArtRepository.artFor(browseId, page.name ?: title) { catalogue }
                        apple?.heroUrl?.let { hero ->
                            applyArtistPhoto(browseId, hero)
                        }
                    }
                },
                onFailure = { error ->
                    // Whatever was kept stays up; only an empty page says it failed.
                    _detailStack.value = _detailStack.value.map {
                        if (it.browseId == browseId && it.songs is UiState.Loading) {
                            it.copy(songs = UiState.Error(error.friendly()))
                        } else {
                            it
                        }
                    }
                },
            )
        }
    }

    /** Puts [page] on every open copy of the artist [browseId]; [whole] says it is all there is. */
    private fun applyArtistPage(browseId: String, thumbnailUrl: String?, page: ArtistPage, whole: Boolean) {
        val cachedApple = AppleArtistArtRepository.cached(browseId)
        val songsState: UiState<List<Song>>? = when {
            page.songs.isNotEmpty() -> UiState.Success(page.songs.withArtwork(thumbnailUrl ?: page.thumbnailUrl))
            // A landing with no songs may still be followed by a list that has some.
            // A person's page is their playlists; having no songs of its own is no failure.
            whole && _detailStack.value.any { it.browseId == browseId && it.subtitle == USER_PAGE_SUBTITLE } ->
                UiState.Success(emptyList())
            whole -> UiState.Error(text(R.string.no_tracks_here))
            else -> null
        }
        val targetPhoto = cachedApple?.heroUrl
            ?: page.thumbnailUrl?.artworkAt(HEADER_ART_PX)
            ?: page.thumbnailUrl
            ?: thumbnailUrl
        _detailStack.value = _detailStack.value.map {
            if (it.browseId != browseId) return@map it
            it.copy(
                title = page.name ?: it.title,
                thumbnailUrl = targetPhoto ?: it.thumbnailUrl,
                songs = songsState ?: it.songs,
                sections = page.sections,
                description = page.description ?: it.description,
                subscriberCountText = page.subscriberCountText ?: it.subscriberCountText,
                monthlyListenerCount = page.monthlyListenerCount ?: it.monthlyListenerCount,
                subscription = page.subscription ?: it.subscription,
            )
        }
        if (whole && page.songs.isNotEmpty()) prefetchArtistSongs(page.songs)
    }

    private fun applyArtistPhoto(browseId: String, photoUrl: String) {
        _detailStack.value = _detailStack.value.map {
            if (it.browseId != browseId) return@map it
            it.copy(thumbnailUrl = photoUrl)
        }
    }

    /**
     * An album or playlist read before, opened on its kept copy — every row,
     * at once — and read again behind it; the page changes only if YouTube's
     * copy did. False when nothing is kept (or the page is not YouTube's), and
     * [openDetail] goes on to read it as usual.
     */
    private fun openKeptCollection(
        browseId: String,
        title: String,
        subtitle: String,
        thumbnailUrl: String?,
        resolved: BrowseType,
    ): Boolean {
        if (!YtMusicRepository.isKeptCollection(browseId)) return false
        if (OfflinePlaylists.isOfflinePlaylist(browseId) ||
            com.music.bitchord.data.spotify.LocalPlaylistStore.getPlaylist(browseId) != null ||
            remoteLibrary(browseId) != null
        ) {
            return false
        }
        val kept = YtMusicRepository.cachedCollection(browseId) ?: return false
        // A fast double tap: the page is already on top, drawn from what was kept.
        if (_detailStack.value.lastOrNull()?.browseId == browseId) return true
        val base = DetailPage(
            browseId = browseId,
            title = title,
            subtitle = subtitle,
            thumbnailUrl = thumbnailUrl,
            songs = UiState.Loading,
            type = resolved,
        )
        val shown = collectionPage(base, kept.value, title, subtitle, thumbnailUrl, resolved)
        _detailStack.value += shown
        kept.value.owned?.let { setPlaylistOwned(browseId, it) }
        val shownSongs = (shown.songs as? UiState.Success)?.data
        if (resolved == BrowseType.ALBUM && shownSongs != null) {
            addArtistShelvesToAlbum(browseId, shownSongs, shown.sections)
        }
        viewModelScope.launch {
            val fresh = YtMusicRepository.collectionFull(browseId).getOrNull() ?: return@launch
            fresh.owned?.let { setPlaylistOwned(browseId, it) }
            _detailStack.value = _detailStack.value.map { current ->
                if (current.browseId != browseId) return@map current
                val updated = collectionPage(current, fresh, title, subtitle, thumbnailUrl, resolved)
                val unchanged = updated.songs == current.songs &&
                    updated.suggestedSongs == current.suggestedSongs &&
                    updated.library == current.library &&
                    updated.description == current.description
                // The carousels stay as drawn: an album's own come back the same, and
                // the artist's added on top would otherwise be lost to the re-read.
                if (unchanged) current else updated.copy(sections = current.sections)
            }
        }
        return true
    }

    /** [base] filled from a whole [page], the way [openDetail] fills one from its first response. */
    private fun collectionPage(
        base: DetailPage,
        page: YtMusicRepository.SongPage,
        title: String,
        subtitle: String,
        thumbnailUrl: String?,
        resolved: BrowseType,
    ): DetailPage {
        val header = page.header
        val artwork = thumbnailUrl ?: header?.thumbnailUrl ?: base.thumbnailUrl
        val credit = when {
            header == null -> base.subtitle
            resolved == BrowseType.ALBUM && header.subtitle.isNotBlank() -> header.subtitle
            subtitle.isBlank() -> header.subtitle
            else -> base.subtitle
        }
        return base.copy(
            title = if (title.isBlank()) header?.title ?: base.title else base.title,
            subtitle = credit,
            thumbnailUrl = artwork,
            songs = if (page.songs.isEmpty()) {
                UiState.Error(text(R.string.no_tracks_here))
            } else {
                UiState.Success(page.songs.withArtwork(artwork))
            },
            suggestedSongs = page.suggested.withArtwork(artwork),
            continuation = null,
            library = page.library ?: base.library,
            description = page.description ?: base.description,
            sections = if (resolved == BrowseType.ALBUM) page.sections.withoutRelease(base.browseId) else base.sections,
        )
    }

    /**
     * Keeps an open album or playlist once every row of it is on the page, so
     * the next visit opens on it at once — see [openKeptCollection].
     */
    private fun keepOpenCollection(browseId: String) {
        if (!YtMusicRepository.isKeptCollection(browseId)) return
        val page = _detailStack.value.lastOrNull { it.browseId == browseId } ?: return
        if (page.continuation != null) return
        val songs = (page.songs as? UiState.Success)?.data?.takeIf { it.isNotEmpty() } ?: return
        YtMusicRepository.keepCollection(
            browseId,
            YtMusicRepository.SongPage(
                songs = songs,
                continuation = null,
                suggested = page.suggestedSongs,
                library = page.library,
                owned = _playlistOwned.value[browseId],
                header = com.music.bitchord.data.innertube.InnertubeParser.BrowseHeader(
                    page.title,
                    page.subtitle,
                    page.thumbnailUrl,
                ),
                description = page.description,
                sections = page.sections,
            ),
        )
    }

    /**
     * A Spotify playlist opened as an ordinary playlist page.
     *
     * Spotify's rows go up as soon as they are read, each marked as still
     * waiting on its YouTube Music version (see [isMatchPending]); the matches
     * then arrive in order and swap the rows in place, so the page is usable
     * before the last song has been found.
     */
    private fun openSpotifyPage(browseId: String, title: String, subtitle: String, thumbnailUrl: String?) {
        val playlistId = browseId.removePrefix(SPOTIFY_PAGE_PREFIX)
        val cached = SpotifyCache.getPlaylist(playlistId)

        val initialSongs: UiState<List<Song>> = if (cached != null && cached.songs.isNotEmpty()) {
            UiState.Success(cached.songs)
        } else {
            UiState.Loading
        }

        val initialCover = cached?.coverUrl ?: thumbnailUrl

        _detailStack.value += DetailPage(
            browseId = browseId,
            title = title,
            subtitle = subtitle,
            thumbnailUrl = initialCover,
            songs = initialSongs,
            type = BrowseType.PLAYLIST,
        )
        viewModelScope.launch {
            fun open() = _detailStack.value.any { it.browseId == browseId }
            fun setSongs(songs: UiState<List<Song>>) {
                _detailStack.value = _detailStack.value.map {
                    if (it.browseId == browseId) it.copy(songs = songs) else it
                }
            }
            fun setCover(cover: String) {
                _detailStack.value = _detailStack.value.map {
                    if (it.browseId == browseId) it.copy(thumbnailUrl = cover) else it
                }
            }
            // The list only had a thumbnail; the full-size cover replaces it
            // once this page has asked for it.
            launch {
                val cover = runCatching { SpotifyLibrary.cover(playlistId) }.getOrNull() ?: return@launch
                if (cover != initialCover) {
                    setCover(cover)
                    SpotifyCache.updateCover(playlistId, cover)
                }
            }
            val tracks = runCatching {
                SpotifyLibrary.tracks(playlistId) { soFar ->
                    if (cached == null || cached.songs.isEmpty()) {
                        setSongs(UiState.Success(soFar.map { it.asPendingSong() }))
                    }
                }
            }.getOrElse { error ->
                if (cached == null || cached.songs.isEmpty()) {
                    setSongs(UiState.Error(error.message ?: text(R.string.failed)))
                }
                return@launch
            }
            if (tracks.isEmpty()) {
                if (cached == null || cached.songs.isEmpty()) {
                    setSongs(UiState.Error(text(R.string.spotify_empty_tracks)))
                }
                return@launch
            }

            val freshTrackIds = tracks.map { it.id }
            val cachedTrackIds = cached?.trackIds?.takeIf { it.isNotEmpty() }
                ?: cached?.tracks?.map { it.id }.orEmpty()

            val allCachedResolved = cached != null && cached.songs.size == tracks.size &&
                cached.songs.none { it.isUnresolvedSpotify }

            if (cached != null && freshTrackIds == cachedTrackIds && allCachedResolved) {
                SpotifyCache.touch(playlistId)
                return@launch
            }

            val knownSongs = mutableMapOf<String, Song>()
            // Paired only when the two lists line up: a cache that lost a song
            // on the way in would otherwise attach ids to the wrong ones.
            if (cached != null && cachedTrackIds.size == cached.songs.size) {
                cachedTrackIds.zip(cached.songs).forEach { (id, song) ->
                    if (!song.isUnresolvedSpotify) knownSongs[id] = song
                }
            }

            val currentList = tracks.map { track ->
                knownSongs[track.id]
                    ?: SpotifyCache.getMatch(track.id)
                    ?: track.asPendingSong()
            }.toMutableList()

            if (cached == null || cached.songs.isEmpty() || freshTrackIds != cachedTrackIds) {
                setSongs(UiState.Success(currentList.toList()))
            }

            // Filed as often as it moves, not only when the last song is found: the
            // lookups take minutes on a long playlist, and leaving the page and coming
            // back meanwhile found nothing filed and read the whole list again.
            fun save() {
                val cover = _detailStack.value.firstOrNull { it.browseId == browseId }?.thumbnailUrl ?: initialCover
                val songs = synchronized(currentList) { currentList.toList() }
                SpotifyCache.savePlaylist(
                    playlistId = playlistId,
                    title = title,
                    coverUrl = cover,
                    tracks = tracks,
                    songs = songs,
                )
            }
            save()

            val needsMatching = tracks.indices.filter { currentList[it].isUnresolvedSpotify }
            val matched = AtomicInteger()
            if (needsMatching.isNotEmpty()) {
                val matcher = SpotifyTrackMatcher(SpotifyImporter::lookUp)
                coroutineScope {
                    needsMatching.forEach { index ->
                        launch {
                            // The page was closed: the rest of its songs are not worth asking for.
                            if (!open()) return@launch
                            val track = tracks[index]
                            // A lookup that failed is shown like one that found
                            // nothing, but is never remembered as a match, so
                            // the next visit asks again.
                            val found = when (val outcome = matcher.match(track)) {
                                is TrackMatch.Found -> outcome.song
                                else -> track.asPendingSong().copy(videoId = SPOTIFY_MISSING_PREFIX + track.id)
                            }

                            if (!found.isUnresolvedSpotify) {
                                SpotifyCache.putMatch(track.id, found)
                            }

                            synchronized(currentList) {
                                if (index < currentList.size) {
                                    currentList[index] = found
                                }
                            }
                            if (matched.incrementAndGet() % SPOTIFY_SAVE_EVERY == 0) save()

                            if (open()) {
                                _detailStack.update { stack ->
                                    stack.map { page ->
                                        val list = (page.songs as? UiState.Success<List<Song>>)?.data
                                        if (page.browseId == browseId && list != null && index < list.size) {
                                            page.copy(songs = UiState.Success(list.toMutableList().also { it[index] = found }))
                                        } else page
                                    }
                                }
                            }
                        }
                    }
                }
            }

            save()
        }
    }

    /**
     * Opens a playlist fetched from an external streaming service (Spotify,
     * Apple Music, Deezer, Tidal, SoundCloud) as a live detail page and
     * progressively matches its tracks to YouTube Music while the page is open.
     */
    fun openExternalPlaylist(playlist: com.music.bitchord.playback.ExternalPlaylistData) {
        val browseId = playlist.ref.browseId
        if (_detailStack.value.lastOrNull()?.browseId == browseId) return
        val subtitle = listOfNotNull(
            playlist.creator?.takeIf { it.isNotBlank() },
            playlist.ref.provider.displayName,
        ).joinToString(" · ")
        val isSpotify = playlist.ref.provider == com.music.bitchord.playback.ExternalPlaylistProvider.SPOTIFY
        val spotifyTracks = playlist.tracks.map { it.toSpotifyTrack() }
        val currentList = playlist.tracks.map { track ->
            val cached = (if (isSpotify) SpotifyCache.getMatch(track.id) else null)
                ?: com.music.bitchord.data.MatchCache.get(
                    com.music.bitchord.data.MatchCache.key(track.title, track.artist),
                )
            cached ?: track.asPendingSong()
        }.toMutableList()

        _detailStack.value += DetailPage(
            browseId = browseId,
            title = playlist.title,
            subtitle = subtitle,
            thumbnailUrl = playlist.coverUrl,
            songs = UiState.Success(currentList.toList()),
            type = BrowseType.PLAYLIST,
        )

        val needsMatching = spotifyTracks.indices.filter { currentList[it].isUnresolvedSpotify }
        if (needsMatching.isEmpty()) return

        viewModelScope.launch {
            fun open() = _detailStack.value.any { it.browseId == browseId }
            val matcher = SpotifyTrackMatcher(SpotifyImporter::lookUp, parallelism = APPLE_MATCH_PARALLELISM)
            coroutineScope {
                needsMatching.forEach { index ->
                    launch {
                        if (!open()) return@launch
                        val track = spotifyTracks[index]
                        val found = when (val outcome = matcher.match(track)) {
                            is TrackMatch.Found -> outcome.song
                            else -> track.asPendingSong().copy(videoId = SPOTIFY_MISSING_PREFIX + track.id)
                        }
                        if (isSpotify && !found.isUnresolvedSpotify) {
                            SpotifyCache.putMatch(track.id, found)
                        }
                        synchronized(currentList) {
                            if (index < currentList.size) {
                                currentList[index] = found
                            }
                        }
                        if (open()) {
                            _detailStack.update { stack ->
                                stack.map { page ->
                                    val list = (page.songs as? UiState.Success<List<Song>>)?.data
                                    if (page.browseId == browseId && list != null && index < list.size) {
                                        page.copy(songs = UiState.Success(list.toMutableList().also { it[index] = found }))
                                    } else page
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    /** Apple Music / Spotify copies whose page is finding their songs right now. */
    private val appleMatching = java.util.Collections.synchronizedSet(mutableSetOf<String>())

    /**
     * Finds the YouTube Music version of every row of an Apple Music or Spotify
     * copy that is still without one, while its page is open.
     *
     * Only searches: nothing is written to the YouTube account. Each find is
     * filed in the playlist's store as it lands, so leaving halfway keeps what
     * was found and the next visit carries on from there. A row with no match,
     * or whose lookup failed, shows as missing and is asked about again on the
     * next visit.
     */
    private fun matchApplePlaylist(browseId: String) {
        val playlist = com.music.bitchord.data.spotify.LocalPlaylistStore.getPlaylist(browseId) ?: return
        val source = playlist.source ?: return
        val todo = playlist.songs.mapNotNull { com.music.bitchord.data.apple.ApplePlaylistImporter.trackOf(it) }
            .distinctBy { it.id }
        if (todo.isEmpty() || !appleMatching.add(playlist.id)) return
        val todoIds = todo.mapTo(HashSet()) { it.id }

        fun open() = _detailStack.value.any { it.browseId == browseId }
        fun showStore() {
            val songs = com.music.bitchord.data.spotify.LocalPlaylistStore.getPlaylist(browseId)?.songs ?: return
            _detailStack.update { stack ->
                stack.map { page ->
                    if (page.browseId == browseId && page.songs is UiState.Success) page.copy(songs = UiState.Success(songs)) else page
                }
            }
        }
        viewModelScope.launch {
            try {
                val matcher = SpotifyTrackMatcher(SpotifyImporter::lookUp, parallelism = APPLE_MATCH_PARALLELISM)
                coroutineScope {
                    todo.forEach { track ->
                        launch {
                            if (!open()) return@launch
                            // A Spotify track another import already found needs no search.
                            val cached = if (source is com.music.bitchord.data.spotify.PlaylistSource.Spotify) {
                                SpotifyCache.getMatch(track.id)
                            } else {
                                null
                            }
                            val found = cached ?: when (val outcome = matcher.match(track)) {
                                is TrackMatch.Found -> outcome.song.also {
                                    if (source is com.music.bitchord.data.spotify.PlaylistSource.Spotify && !it.isUnresolvedSpotify) {
                                        SpotifyCache.putMatch(track.id, it)
                                    }
                                }
                                else -> track.asPendingSong().copy(videoId = SPOTIFY_MISSING_PREFIX + track.id)
                            }
                            com.music.bitchord.data.spotify.LocalPlaylistStore.replaceTrack(playlist.id, track.id, found)
                            if (open()) showStore()
                        }
                    }
                }
            } finally {
                appleMatching.remove(playlist.id)
            }
            // A refresh while this ran can have brought in rows it never saw.
            val newPending = com.music.bitchord.data.spotify.LocalPlaylistStore.getPlaylist(browseId)
                ?.songs?.any { song ->
                    song.videoId.startsWith(SPOTIFY_PENDING_PREFIX) &&
                        song.videoId.removePrefix(SPOTIFY_PENDING_PREFIX) !in todoIds
                } == true
            if (newPending && open()) matchApplePlaylist(browseId)
        }
    }

    private val _sourceRefreshing = MutableStateFlow<Set<String>>(emptySet())

    /** Apple Music / Spotify copies being read again from their source right now, by local id. */
    val sourceRefreshing: StateFlow<Set<String>> = _sourceRefreshing.asStateFlow()

    /**
     * Reads an Apple Music or Spotify copy again, so songs added to or removed
     * from the original show up here. What was already found is kept; new rows
     * are looked up as usual if its page is open. [onDone] gets the new song
     * count, or the failure.
     */
    fun refreshSourcePlaylist(browseId: String, onDone: (Result<Int>) -> Unit = {}) {
        val playlist = com.music.bitchord.data.spotify.LocalPlaylistStore.getPlaylist(browseId)
            ?.takeIf { com.music.bitchord.data.spotify.PlaylistRefresher.canRefresh(it) } ?: return
        if (playlist.id in _sourceRefreshing.value) return
        _sourceRefreshing.update { it + playlist.id }
        viewModelScope.launch {
            val result = runCatching { com.music.bitchord.data.spotify.PlaylistRefresher.refresh(playlist) }
            _sourceRefreshing.update { it - playlist.id }
            result.onSuccess { fresh ->
                _detailStack.update { stack ->
                    stack.map { page ->
                        if (page.browseId == fresh.browseId && page.songs is UiState.Success) {
                            page.copy(songs = UiState.Success(fresh.songs))
                        } else {
                            page
                        }
                    }
                }
                if (_detailStack.value.any { it.browseId == fresh.browseId }) matchApplePlaylist(fresh.browseId)
            }.onFailure {
                if (it is kotlinx.coroutines.CancellationException) throw it
                com.music.bitchord.data.TrackLog.w("PlaylistRefresh", "Refresh of ${playlist.source} failed: ${it.message}")
            }
            onDone(result.map { it.songs.size })
        }
    }

    /** Reads again every Apple Music / Spotify copy not refreshed in the last day. */
    fun refreshStaleSourcePlaylists() {
        com.music.bitchord.data.spotify.LocalPlaylistStore.playlists.value
            .filter { com.music.bitchord.data.spotify.PlaylistRefresher.isStale(it) }
            .forEach { refreshSourcePlaylist(it.browseId) }
    }

    /**
     * Checks all Spotify-imported playlists (on device and on YouTube Music) for
     * new songs when "Keep up to date" ([AppSettings.spotifyAutoSync]) is enabled.
     */
    private suspend fun syncKeepUpToDatePlaylists() {
        if (!AppSettings.spotifyAutoSync.value) return
        com.music.bitchord.data.spotify.LocalPlaylistStore.playlists.value
            .filter { it.spotifyId != null }
            .forEach { refreshSourcePlaylist(it.browseId) }

        if (_signedIn.value) {
            val cached = SpotifyCache.getPlaylists()
                ?: if (AppSettings.spotifySpdcToken.value.isNotBlank()) {
                    runCatching { SpotifyLibrary.playlists() }.getOrNull()
                        ?.also { SpotifyCache.savePlaylists(it) }
                } else {
                    null
                }
            val ytDue = cached.orEmpty().filter { com.music.bitchord.data.spotify.SpotifySync.isOnYouTube(it.id) }
            if (ytDue.isNotEmpty()) {
                com.music.bitchord.data.spotify.SpotifySync.start(
                    ytDue,
                    com.music.bitchord.data.spotify.SyncTarget.YouTube(),
                    automatic = true,
                )
            }
        }
    }

    private fun SpotifyTrack.asPendingSong() = Song(
        videoId = SPOTIFY_PENDING_PREFIX + id,
        title = title,
        artist = artist,
        thumbnailUrl = imageUrl,
        durationText = durationMs.takeIf { it > 0 }?.let { ms ->
            "%d:%02d".format(ms / 60000, ms / 1000 % 60)
        },
        albumName = album,
    )

    /**
     * Pushes one album, playlist or artist out of a device folder as a page of
     * its own, with the rows the folder already had in hand — so it opens on
     * its tracks rather than on a skeleton while the folder is read again.
     * [reloadLocalDetail] keeps it current from there, like any `local:` page.
     */
    fun openLocalGroup(group: LocalGroup) {
        if (_detailStack.value.lastOrNull()?.browseId == group.browseId) return
        _detailStack.value += DetailPage(
            browseId = group.browseId,
            title = group.title,
            subtitle = group.subtitle,
            thumbnailUrl = group.thumbnailUrl,
            songs = if (group.songs.isEmpty()) UiState.Error(text(R.string.no_tracks_here)) else UiState.Success(group.songs),
            type = group.type,
        )
    }

    /**
     * Opens a dedicated station/radio page with its tracks loaded immediately
     * from the active queue or fetched from the radio endpoint.
     */
    fun openRadioDetail(
        seedVideoId: String,
        title: String,
        artist: String = "",
        thumbnailUrl: String? = null,
        songs: List<Song> = emptyList(),
    ) {
        val browseId = "radio:$seedVideoId"
        val existingIndex = _detailStack.value.indexOfLast { it.browseId == browseId }
        val radioTitle = if (title.endsWith("Radio", ignoreCase = true) || title.startsWith("Radio", ignoreCase = true)) {
            title
        } else {
            "$title Radio"
        }
        val seedSong = songs.firstOrNull { it.videoId == seedVideoId } ?: songs.firstOrNull()
        val cover = thumbnailUrl ?: seedSong?.thumbnailUrl
        val artistName = artist.ifBlank { seedSong?.artist.orEmpty() }
        val subtitle = if (artistName.isNotBlank()) "Radio • $artistName" else "Radio"

        if (existingIndex >= 0) {
            if (songs.isNotEmpty()) {
                _detailStack.value = _detailStack.value.mapIndexed { index, page ->
                    if (index == existingIndex) {
                        page.copy(
                            title = radioTitle,
                            subtitle = subtitle,
                            thumbnailUrl = cover ?: page.thumbnailUrl,
                            songs = UiState.Success(songs),
                        )
                    } else page
                }
            }
            if (existingIndex == _detailStack.value.lastIndex) return
        } else {
            _detailStack.value += DetailPage(
                browseId = browseId,
                title = radioTitle,
                subtitle = subtitle,
                thumbnailUrl = cover,
                songs = if (songs.isNotEmpty()) UiState.Success(songs) else UiState.Loading,
                type = BrowseType.OTHER,
            )
        }

        if (songs.isEmpty()) {
            viewModelScope.launch {
                val result = YtMusicRepository.radio(seedVideoId).getOrNull().orEmpty()
                _detailStack.value = _detailStack.value.map {
                    if (it.browseId == browseId) {
                        it.copy(
                            songs = if (result.isNotEmpty()) {
                                UiState.Success(result)
                            } else {
                                UiState.Error(text(R.string.no_tracks_here))
                            },
                        )
                    } else it
                }
            }
        }
    }

    fun openTrendingDetail(
        regionCode: String?,
        regionName: String,
        items: List<ShelfItem>,
        videoShelf: HomeShelf? = null,
        artistShelf: HomeShelf? = null,
    ) {
        val effectiveRegion = if (regionCode == null || regionCode.equals("AUTO", ignoreCase = true)) {
            chartsPrefs.getString("detected_ip_region", null) ?: YtMusicRepository.detectedRegion ?: "AR"
        } else {
            regionCode
        }
        val browseId = "charts:trending:$effectiveRegion"
        if (_detailStack.value.lastOrNull()?.browseId == browseId) return

        val title = "${text(R.string.trending_title)} $regionName"
        val subtitle = text(R.string.created_by_bitchord)

        val songs = items.mapNotNull { item ->
            val id = item.videoId ?: item.browseId ?: return@mapNotNull null
            Song(
                videoId = id,
                title = item.title,
                artist = item.subtitle,
                thumbnailUrl = item.thumbnailUrl,
                isVideo = item.isVideo,
            )
        }
        val cover = songs.firstOrNull()?.thumbnailUrl
        val isSaved = isTrendingSaved(browseId)
        val libraryState = LibraryState(playlistId = browseId, saved = isSaved)
        val sections = listOfNotNull(videoShelf, artistShelf)

        val newPage = DetailPage(
            browseId = browseId,
            title = title,
            subtitle = subtitle,
            thumbnailUrl = cover,
            songs = UiState.Success(songs),
            type = BrowseType.PLAYLIST,
            sections = sections,
            library = libraryState,
        )
        _detailStack.value = _detailStack.value.filterNot { it.browseId == browseId } + newPage
    }

    /** Renames an open page in place — a device playlist, whose title is the store's. */
    fun retitleDetail(browseId: String, title: String) {
        if (title.isBlank()) return
        _detailStack.value = _detailStack.value.map { if (it.browseId == browseId) it.copy(title = title) else it }
    }

    private val _detailReloading = MutableStateFlow<Set<String>>(emptySet())

    /** Album, playlist and artist pages being read again right now, by browse id — see [reloadDetail]. */
    val detailReloading: StateFlow<Set<String>> = _detailReloading.asStateFlow()

    /**
     * Reads an open album, playlist or artist page again, the pull at its top:
     * a copy of an Apple Music or Spotify playlist from its source, a page off
     * this device from the device, an artist past what was kept of it, anything
     * else from YouTube whole. What is on screen stays up until the new listing
     * is in, and stays if it fails.
     */
    fun reloadDetail(browseId: String) {
        if (browseId in _detailReloading.value) return
        val local = com.music.bitchord.data.spotify.LocalPlaylistStore.getPlaylist(browseId)
        if (local != null && com.music.bitchord.data.spotify.PlaylistRefresher.canRefresh(local)) {
            _detailReloading.update { it + browseId }
            refreshSourcePlaylist(browseId) { _detailReloading.update { it - browseId } }
            return
        }
        _detailReloading.update { it + browseId }
        viewModelScope.launch {
            try {
                val state = localPageState(browseId)
                if (state != null) {
                    _detailStack.update { stack ->
                        stack.map { if (it.browseId == browseId) it.copy(songs = state) else it }
                    }
                    return@launch
                }
                if (browseId.startsWith(SPOTIFY_PAGE_PREFIX) ||
                    browseId.startsWith(com.music.bitchord.playback.EXTERNAL_PLAYLIST_PREFIX) ||
                    browseId.startsWith("radio:")
                ) return@launch
                val open = _detailStack.value.lastOrNull { it.browseId == browseId }
                if (open?.type == BrowseType.ARTIST) {
                    YtMusicRepository.artistPage(browseId, forceRefresh = true)
                        .onSuccess { applyArtistPage(browseId, open.thumbnailUrl, it, whole = true) }
                        .onFailure {
                            if (it is kotlinx.coroutines.CancellationException) throw it
                            com.music.bitchord.data.TrackLog.w("DetailReload", "Reload of $browseId failed: ${it.message}")
                        }
                    return@launch
                }
                val fresh = YtMusicRepository.collectionFull(browseId).getOrElse {
                    com.music.bitchord.data.TrackLog.w("DetailReload", "Reload of $browseId failed: ${it.message}")
                    return@launch
                }
                if (fresh.songs.isEmpty()) return@launch
                fresh.owned?.let { setPlaylistOwned(browseId, it) }
                fillInJobs[browseId]?.cancel()
                _detailStack.update { stack ->
                    stack.map { current ->
                        if (current.browseId != browseId) return@map current
                        // The carousels stay as drawn, as on a reopen: the artist's
                        // added on top of an album's own would be lost to the re-read.
                        collectionPage(current, fresh, current.title, current.subtitle, current.thumbnailUrl, current.type)
                            .copy(sections = current.sections)
                    }
                }
            } finally {
                _detailReloading.update { it - browseId }
            }
        }
    }

    fun reloadLocalDetail(browseId: String) {
        viewModelScope.launch {
            val state = localPageState(browseId) ?: return@launch
            _detailStack.value = _detailStack.value.map {
                if (it.browseId == browseId) {
                    it.copy(songs = state)
                } else it
            }
        }
    }

    /**
     * The listing behind a page whose tracks come from this device or a file
     * server rather than YouTube — a device folder, a release downloaded whole,
     * a playlist in the app's own store, a remote library, or one album or
     * artist grouped out of a folder — or null for every other page.
     *
     * The one place each of those is read, so opening a page, refreshing it
     * and queueing it from a menu can't disagree about what is on it.
     */
    private suspend fun localPageState(browseId: String): UiState<List<Song>>? {
        val context = getApplication<Application>()
        fun nonEmpty(songs: List<Song>, empty: () -> String): UiState<List<Song>> =
            if (songs.isEmpty()) UiState.Error(empty()) else UiState.Success(songs)

        if (OfflinePlaylists.isOfflinePlaylist(browseId)) {
            // A playlist deleted while its page was still reachable — from
            // "Playing from", say — is an empty page, not a YouTube lookup.
            val playlist = OfflinePlaylists.get(browseId) ?: return UiState.Error(text(R.string.no_tracks_here))
            return nonEmpty(LocalMediaRepository.present(context, playlist.songs)) {
                text(if (playlist.isLiked) R.string.offline_liked_empty else R.string.offline_playlist_empty)
            }
        }
        com.music.bitchord.data.spotify.LocalPlaylistStore.getPlaylist(browseId)?.let { playlist ->
            return nonEmpty(playlist.songs) { text(R.string.spotify_import_empty_playlist) }
        }
        remoteLibrary(browseId)?.let { return remoteSongsState(it) }
        LocalGroups.folderOf(browseId)?.let { folderId ->
            // Read off a fresh listing of the folder it came from: a grouping
            // has nothing of its own to read, and whatever the folder says
            // when it can't be listed is what this page says too.
            return when (val folder = localPageState(folderId)) {
                is UiState.Success -> nonEmpty(LocalGroups.songsOf(browseId, folder.data)) { text(R.string.no_tracks_here) }
                null -> UiState.Error(text(R.string.no_tracks_here))
                else -> folder
            }
        }
        return when {
            Downloads.recordIdOf(browseId) != null ->
                nonEmpty(downloadedPlaylist(browseId)) { text(R.string.downloaded_playlist_empty) }
            browseId == "local:downloads" ->
                nonEmpty(Downloads.getDownloadedSongs(context)) { "No downloaded tracks" }
            browseId == CACHE_FOLDER_BROWSE_ID -> cachedSongsState()
            browseId == com.music.bitchord.ui.screens.OFFLINE_MUSIC_BROWSE_ID -> offlineMusicState()
            browseId == "local:all" -> if (!LocalMediaRepository.hasStoragePermission(context)) {
                UiState.Error(text(R.string.storage_required_read))
            } else {
                nonEmpty(LocalMediaRepository.getLocalMusic(context)) { text(R.string.no_local_audio_found) }
            }
            else -> null
        }
    }

    /**
     * The tracks of the downloaded playlist [browseId] names that are still on
     * disk, in the order the playlist had.
     *
     * The download record already names those files, so opening this page must
     * not scan every unrelated download first. [Downloads.getCollectionSongs]
     * verifies only this collection and still collapses aliases that point to
     * the same saved file.
     *
     * Empty is the honest answer for a record whose files have all been deleted
     * from under it, and callers turn that into an empty-state message rather than
     * into a blank page.
     */
    private suspend fun downloadedPlaylist(browseId: String): List<Song> {
        val id = Downloads.recordIdOf(browseId) ?: return emptyList()
        return Downloads.getCollectionSongs(getApplication(), id)
    }

    /**
     * The downloaded copy of the release YouTube calls [browseId], if there
     * is one. A playlist is filed under whichever id it was downloaded from,
     * which may or may not carry the `VL` its page id does.
     */
    private suspend fun downloadedCopyOf(browseId: String): List<Song> {
        val bare = browseId.removePrefix("VL")
        val id = Downloads.collections.value.keys.firstOrNull { it.removePrefix("VL") == bare } ?: return emptyList()
        return Downloads.getCollectionSongs(getApplication(), id)
    }

    /**
     * The Cached songs folder: the YouTube and JioSaavn tracks the song cache
     * is holding, most recently played first. See [AudioCache.cachedSongs].
     */
    /** The Offline music playlist: what the phone can play with no connection, downloads first. */
    private suspend fun offlineMusicState(): UiState<List<Song>> {
        val songs = com.music.bitchord.data.offline.OfflineLibrary.offlineMusic(getApplication())
        return if (songs.isEmpty()) UiState.Error(text(R.string.offline_music_empty)) else UiState.Success(songs)
    }

    private suspend fun cachedSongsState(): UiState<List<Song>> {
        val songs = AudioCache.cachedSongs().map { it.song }
        return if (songs.isEmpty()) UiState.Error(text(R.string.cached_songs_empty)) else UiState.Success(songs)
    }

    /**
     * Follows a detail page's continuations in the background, appending each
     * page to what is already being read.
     *
     * A playlist of a few hundred tracks is several round trips, and taking
     * them before showing anything meant a spinner for all of them. Growing
     * the list underneath the reader is also what makes it safe to keep
     * following continuations however deep the playlist runs — nobody is
     * waiting on the last one — so a playlist past YouTube's ~1000-track,
     * ten-page shelf still loads to the end instead of stopping there.
     *
     * Stops the moment the page leaves the stack: there is no one to append
     * for. A page that adds nothing new (below) is the other exit, for a feed
     * that loops back on itself instead of running dry.
     */
    private fun fillIn(browseId: String, token: String, artworkFallback: String?) {
        fillInJobs[browseId]?.cancel()
        fillInJobs[browseId] = viewModelScope.launch {
            // Publish and draw the first response before spending the shared
            // connection on page two. On a long playlist the continuation can
            // otherwise start in the same main-loop turn as the state update,
            // making a ready first screen feel as if it were still loading.
            delay(150)
            var next: String? = token
            while (next != null) {
                val token = next
                // One dropped request used to end the walk for good, leaving a
                // long playlist cut short on screen and in its menu (#1178).
                val fetched = retryingOrNull(FILL_IN_RETRIES_MS) {
                    YtMusicRepository.moreSongs(token).getOrNull()
                } ?: return@launch
                // Repository calls may finish after cancellation. Do not let
                // an in-flight UI page append after the playback service has
                // taken the continuation over.
                currentCoroutineContext().ensureActive()
                // The same page can be on the stack twice (opened again from
                // inside itself). One walk per browseId grows every copy; a
                // second walk replaces the first, so each copy merges by key
                // and only takes a token from a page that taught it something.
                val stack = _detailStack.value
                if (stack.none { it.browseId == browseId }) return@launch
                var progressed = false
                val updated = stack.map { current ->
                    if (current.browseId != browseId) return@map current
                    val existing = (current.songs as? UiState.Success)?.data ?: return@map current
                    val known = existing.mapTo(HashSet()) { it.contextEntryKey() }
                    val added = fetched.songs
                        .filter { known.add(it.contextEntryKey()) }
                        .withArtwork(artworkFallback)
                    val knownVideoIds = (existing + added).mapTo(HashSet()) { it.videoId }
                    // Suggestions can arrive on a later page than the real
                    // tracks, once the playlist's own continuation runs dry —
                    // see parsePlaylistShelf — so they're tracked separately
                    // rather than folded into [known].
                    val knownSuggested = current.suggestedSongs.mapTo(HashSet()) { it.videoId }
                    val addedSuggested = fetched.suggested
                        .filter { it.videoId !in knownVideoIds && knownSuggested.add(it.videoId) }
                        .withArtwork(artworkFallback)
                    if (added.isEmpty() && addedSuggested.isEmpty()) return@map current
                    progressed = true
                    current.copy(
                        songs = UiState.Success(existing + added),
                        suggestedSongs = current.suggestedSongs + addedSuggested,
                        continuation = fetched.continuation,
                    )
                }
                // A page with nothing new for any copy means the feed has looped
                // back rather than run dry with a token still attached.
                if (!progressed) break
                _detailStack.value = updated
                next = fetched.continuation
            }
            // Every row is on the page now: kept, so the next visit has them all at once.
            _detailStack.value = _detailStack.value.map {
                if (it.browseId == browseId && it.continuation != null) it.copy(continuation = null) else it
            }
            keepOpenCollection(browseId)
        }.also { job ->
            job.invokeOnCompletion {
                if (fillInJobs[browseId] === job) fillInJobs.remove(browseId)
            }
        }
    }

    /**
     * Applies the service-owned canonical context to its matching open page.
     *
     * The service only materialises a small queue window, while its registry
     * keeps the complete canonical list. Mirroring that registry here avoids a
     * page that appears to stop growing as soon as playback starts.
     */
    private fun applyBoundedContextSnapshot(snapshot: BoundedContextRequests.Snapshot) {
        val browseId = snapshot.request.source.id ?: return
        val stack = _detailStack.value
        val index = stack.indexOfLast { it.browseId == browseId }
        if (index < 0) return
        val page = stack[index]
        if (page.type != BrowseType.ALBUM && page.type != BrowseType.PLAYLIST) return
        // Exactly one loader walks the continuation. While the service owns
        // it the page's own fill-in stops; when the service gives up (or never
        // took it — a party, a Cast race) the page resumes from the newest token.
        if (snapshot.serviceOwned) {
            if (snapshot.continuationToken != null) fillInJobs.remove(browseId)?.cancel()
        } else if (snapshot.released && snapshot.continuationToken != null &&
            fillInJobs[browseId]?.isActive != true
        ) {
            fillIn(browseId, snapshot.continuationToken, page.thumbnailUrl)
        }
        val existing = (page.songs as? UiState.Success)?.data ?: return
        val known = existing.mapTo(HashSet()) { it.contextEntryKey() }
        val added = snapshot.songs
            .filter { known.add(it.contextEntryKey()) }
            .withArtwork(page.thumbnailUrl)
        // Never move the page's token backwards: a page whose own fill-in is
        // ahead of the service would otherwise hand a later tap a token for
        // songs it already has, which the registry rejects as a duplicate page.
        val continuation = if (snapshot.songs.size >= existing.size) snapshot.continuationToken else page.continuation
        if (added.isEmpty() && page.continuation == continuation) return
        _detailStack.value = stack.toMutableList().also {
            it[index] = page.copy(
                songs = UiState.Success(existing + added),
                continuation = continuation,
            )
        }
        if (continuation == null) keepOpenCollection(browseId)
    }

    /**
     * Returns the newest page snapshot for a bounded playback handoff. The
     * page's own fill-in keeps running until the service reports that it has
     * taken the continuation over (see [applyBoundedContextSnapshot]); the
     * tap may yet go down another path, and cancelling here left the page
     * permanently cut short whenever it did.
     */
    fun takePlaybackContext(browseId: String): DetailPage? {
        val stack = _detailStack.value
        val index = stack.indexOfLast { it.browseId == browseId }
        if (index < 0) return null
        val mirrored = BoundedContextRequests.snapshot.value
            ?.takeIf { it.request.source.id == browseId }
        if (mirrored != null) {
            applyBoundedContextSnapshot(mirrored)
            return _detailStack.value.getOrNull(index)
        }
        return stack[index]
    }

    /**
     * An album's track listing doesn't repeat the cover on every row — the
     * page carries it once — so rows arrive with no artwork and stay blank
     * through to the queue and the notification. Fall back to the page's.
     */
    private fun List<Song>.withArtwork(fallback: String?): List<Song> {
        if (fallback == null) return this
        return map { if (it.thumbnailUrl == null) it.copy(thumbnailUrl = fallback) else it }
    }

    /**
     * Home and Explore cards don't say what they point at, and an artist
     * fetched as an album only yields the five songs on its landing page.
     * YouTube's browse ids are prefixed by kind, so use that.
     *
     * Public because the long-press menus ask the same question of a card
     * before offering to queue what is behind it — an artist is not a running
     * order, so it gets no queue actions.
     */
    fun browseTypeOf(browseId: String, fallback: BrowseType = BrowseType.OTHER): BrowseType =
        Companion.browseTypeOf(browseId, fallback)

    /**
     * Every track behind an album or playlist, handed to [onResult] once it is
     * all in.
     *
     * What a long-press on a card is acting on. A card has nothing but a browse
     * id — its page was never opened, so there is no track list anywhere to
     * read — and "add this album to the queue" means the whole album, so this
     * follows continuations to the end rather than taking the first page.
     *
     * Runs in [viewModelScope], not the caller's: the sheet the tap came from
     * closes immediately, and a three-hundred-track playlist must not be
     * abandoned halfway because of it.
     */
    fun collectSongs(
        browseId: String,
        artworkFallback: String? = null,
        onResult: (Result<List<Song>>) -> Unit,
    ) {
        viewModelScope.launch {
            val result = when (val local = localPageState(browseId)) {
                is UiState.Success -> Result.success(local.data)
                is UiState.Error -> Result.failure(IllegalStateException(local.message))
                UiState.Loading -> Result.failure(IllegalStateException(text(R.string.no_tracks_here)))
                null -> YtMusicRepository.allSongs(browseId)
            }
            onResult(result.map { it.withArtwork(artworkFallback) })
        }
    }

    /** Pops one page; returns false when there was nothing to pop. */
    fun closeDetail(): Boolean {
        val stack = _detailStack.value
        if (stack.isEmpty()) return false
        _detailStack.value = stack.dropLast(1)
        navigator.onDetailStackShrunk(_detailStack.value.size)
        return true
    }

    /** Pops the detail page matching [browseId] if present; returns false when it wasn't on the stack. */
    fun closeDetail(browseId: String): Boolean {
        val stack = _detailStack.value
        val updated = stack.filterNot { it.browseId == browseId }
        if (updated.size == stack.size) return false
        _detailStack.value = updated
        navigator.onDetailStackShrunk(updated.size)
        return true
    }

    /**
     * Loads the channel list, unless it is already in hand.
     *
     * @param force refetch even if it is — after a switch, since the list
     *   itself reports which channel is active.
     */
    fun loadChannels(force: Boolean = false) {
        if (!_signedIn.value) return
        if (_channelsLoading.value) return
        if (!force && _channels.value.isNotEmpty()) return
        viewModelScope.launch {
            _channelsLoading.value = true
            YtMusicRepository.accountChannels()
                .onSuccess {
                    _channels.value = it
                    persistDetectedProfiles(it)
                }
            _channelsLoading.value = false
        }
    }

    /**
     * Acts as [channel] from here on.
     *
     * Everything already on screen belongs to the channel being left — its
     * library, its hearts, its playlists — so the switch clears them and
     * refetches rather than letting the new identity's pages arrive one at a
     * time on top of the old one's.
     */
    fun selectChannel(channel: AccountChannel) {
        val accountId = _activeAccountId.value ?: return
        val profile = YouTubeProfile(
            profileId = profileId(channel.pageId, channel.dataSyncId, channel.name),
            name = channel.name, handle = channel.subtitle, avatar = channel.thumbnailUrl.artworkAt(AVATAR_ART_PX),
            pageId = channel.pageId, dataSyncId = channel.dataSyncId,
            isBrandAccount = channel.pageId != null,
        )
        selectProfile(accountId, profile.profileId, profile)
    }

    /**
     * A session lifted out of the in-app browser — a fresh sign-in, or the same
     * login now pointed at a different channel.
     *
     * One path for both because they differ in exactly one thing: whether the
     * cookie is new. What follows — adopt the identity the captured page
     * reported, remember it, and refetch everything that belongs to a listener
     * — is the same work either way.
     *
     * With [autoConfirm] the listener never pressed anything: the session is
     * only kept when the login has a single channel to be. A login with several
     * (or one whose channels could not be listed) is rolled back untouched and
     * reported through [onNeedsChoice], so the browser stays open for them to
     * pick one themselves.
     */
    fun onWebSession(
        session: CapturedSession,
        mode: WebSessionMode,
        autoConfirm: Boolean = false,
        onNeedsChoice: () -> Unit = {},
        onComplete: (Boolean) -> Unit = {},
    ) {
        if (!session.loggedIn) {
            onComplete(false)
            return
        }
        val oldAccountId = _activeAccountId.value
        val oldProfileId = _activeProfileId.value
        viewModelScope.launch {
            // Validate the exact cookie/profile pair before writing any of it.
            // The old implementation persisted first and unconditionally set
            // signedIn=true; a half-finished channel chooser therefore became
            // a durable broken "Personal" account.
            Innertube.cookie = session.cookie
            Innertube.adoptSessionScope(
                pageId = session.pageId,
                dataSyncId = session.dataSyncId,
                authUser = session.authUser,
                visitorData = session.visitorData,
                clientVersion = session.clientVersion,
                loggedIn = true,
            )
            Innertube.selectChannel(session.pageId, session.dataSyncId, session.authUser)

            val account = withTimeoutOrNull(20_000L) {
                var result = YtMusicRepository.account()
                if (result.isFailure) {
                    delay(750L)
                    result = YtMusicRepository.account()
                }
                result.getOrNull()
            }
            if (account == null) {
                restoreActiveSession(oldAccountId, oldProfileId)
                onComplete(false)
                return@launch
            }

            if (autoConfirm) {
                val single = YtMusicRepository.accountChannels().getOrNull()?.size?.let { it <= 1 } == true
                if (!single) {
                    restoreActiveSession(oldAccountId, oldProfileId)
                    onNeedsChoice()
                    return@launch
                }
            }

            // A channel switch is another identity under the same Google
            // login, never a new Google account. For a fresh sign-in, matching
            // a non-empty email upgrades the existing entry instead of adding
            // a duplicate after cookies rotate.
            val accountId = when (mode) {
                WebSessionMode.SWITCH_CHANNEL -> oldAccountId
                WebSessionMode.SIGN_IN -> authStore.sessions.firstOrNull {
                    account.email.isNotBlank() && it.email.equals(account.email, ignoreCase = true)
                }?.accountId ?: sessionId(session.cookie, null)
            }
            if (accountId == null) {
                restoreActiveSession(oldAccountId, oldProfileId)
                onComplete(false)
                return@launch
            }
            val previous = authStore.sessions.firstOrNull { it.accountId == accountId }
            val selectedProfileId = profileId(session.pageId, session.dataSyncId, account.name)
            val profile = YouTubeProfile(
                profileId = selectedProfileId,
                name = account.name,
                handle = account.email,
                avatar = account.thumbnailUrl.artworkAt(AVATAR_ART_PX),
                pageId = session.pageId,
                dataSyncId = session.dataSyncId,
                authUser = session.authUser,
                isBrandAccount = session.pageId != null,
            )
            val hasRealIdentity = profile.pageId != null || profile.dataSyncId != null
            val profiles = previous?.profiles.orEmpty().filterNot { known ->
                known.profileId == profile.profileId ||
                    (hasRealIdentity && known.profileId.startsWith("profile:"))
            } + profile
            val stored = GoogleAccountSession(
                accountId = accountId,
                cookie = session.cookie,
                name = account.name,
                email = account.email,
                profiles = profiles,
                activeProfileId = profile.profileId,
            )

            val wasSignedIn = _signedIn.value
            if (wasSignedIn) cacheCurrentListener()
            authStore.upsertSession(stored)
            authStore.cookie = session.cookie // legacy compatibility only
            _googleAccounts.value = authStore.sessions
            _activeAccountId.value = accountId
            _activeProfileId.value = profile.profileId
            _selectedChannelKey.value = profile.profileId
            _selectedChannelName.value = account.name
            _account.value = account
            _channels.value = emptyList()
            _signedIn.value = true

            // Every resolver verdict and personalised page belongs to the
            // identity that was active before validation succeeded.
            StreamResolver.onSessionChanged()
            if (wasSignedIn) clearListenerState()
            reloadForAccount()
            loadChannels(force = true)
            onComplete(true)
        }
    }

    /** Put request signing back exactly as it was after a rejected candidate. */
    private fun restoreActiveSession(accountId: String?, selectedProfileId: String?) {
        val account = authStore.sessions.firstOrNull { it.accountId == accountId }
        val profile = account?.profiles?.firstOrNull { it.profileId == selectedProfileId }
        Innertube.cookie = account?.cookie
        Innertube.selectChannel(profile?.pageId, profile?.dataSyncId, profile?.authUser)
    }

    /** Selects an identity without ever allowing a response to replace it. */
    fun selectProfile(accountId: String, selectedProfileId: String, supplied: YouTubeProfile? = null) {
        val source = _googleAccounts.value.firstOrNull { it.accountId == accountId } ?: return
        val profile = supplied ?: source.profiles.firstOrNull { it.profileId == selectedProfileId } ?: return
        if (accountId == _activeAccountId.value && profile.profileId == _activeProfileId.value) return
        cacheCurrentListener()
        val index = source.profiles.indexOfFirst { it.profileId == profile.profileId }
        val updatedProfiles = if (index >= 0) {
            source.profiles.toMutableList().apply { set(index, profile) }
        } else {
            source.profiles + profile
        }
        val updated = source.copy(
            profiles = updatedProfiles,
            activeProfileId = profile.profileId,
        )
        authStore.upsertSession(updated)
        authStore.select(accountId, profile.profileId)
        _googleAccounts.value = authStore.sessions
        _activeAccountId.value = accountId
        _activeProfileId.value = profile.profileId
        authStore.cookie = updated.cookie
        Innertube.cookie = updated.cookie
        Innertube.selectChannel(profile.pageId, profile.dataSyncId, profile.authUser)
        _selectedChannelKey.value = profile.profileId
        _selectedChannelName.value = profile.name
        StreamResolver.onSessionChanged()
        clearListenerState(restoreCached = true)
        reloadForAccount()
    }

    /**
     * Transactionally switches from the currently active Google account to [targetAccountId].
     * Records a pending transition in encrypted [AuthStore] before detaching the leaving account
     * so process death mid-switch can be recovered or rolled back on the next launch.
     */
    fun switchAccount(targetAccountId: String) {
        if (targetAccountId.isBlank() || targetAccountId == _activeAccountId.value) return
        val target = authStore.sessions.firstOrNull { it.accountId == targetAccountId } ?: return
        if (target.profiles.isEmpty()) return
        val targetProfileId = target.activeProfileId
            ?.takeIf { id -> target.profiles.any { it.profileId == id } }
            ?: target.profiles.first().profileId
        viewModelScope.launch {
            _accountSwitching.value = true
            val from = _activeAccountId.value
            authStore.beginTransition(from, targetAccountId)
            try {
                runCatching { com.music.bitchord.data.listentogether.ListenTogether.leaveParty() }
                com.music.bitchord.auth.BrowserSession.clearGoogleCookies()
                selectProfile(targetAccountId, targetProfileId)
                authStore.clearTransition()
            } finally {
                _accountSwitching.value = false
            }
        }
    }

    private fun recoverPendingAccountTransition() {
        val transition = authStore.pendingTransition() ?: return
        if (com.music.bitchord.auth.AccountTransitionRules.shouldClear(transition, _activeAccountId.value)) {
            authStore.clearTransition()
            return
        }
        val available = authStore.sessions.map { it.accountId }.toSet()
        viewModelScope.launch {
            when {
                com.music.bitchord.auth.AccountTransitionRules.isRecoverable(transition, available) -> {
                    switchAccount(transition.to)
                }
                com.music.bitchord.auth.AccountTransitionRules.rollbackTarget(transition, available) != null -> {
                    val source = transition.from
                    authStore.clearTransition()
                    if (source != null && source in available) switchAccount(source)
                }
                else -> authStore.clearTransition()
            }
        }
    }

    /** Returns false at an edge, allowing the avatar to play its elastic cue. */
    fun stepProfile(forward: Boolean): Boolean {
        val target = adjacentProfile(_googleAccounts.value, _activeAccountId.value, _activeProfileId.value, forward)
            ?: return false
        selectProfile(target.first, target.second)
        return true
    }

    fun removeAccount(accountId: String) {
        forgetListenerCache(accountId)
        val fallback = authStore.removeAccount(accountId)
        _googleAccounts.value = authStore.sessions
        if (fallback == null) { signOut(); return }
        selectProfile(fallback.accountId, fallback.activeProfileId ?: fallback.profiles.firstOrNull()?.profileId ?: return)
    }

    private fun persistDetectedProfiles(channels: List<AccountChannel>) {
        val accountId = _activeAccountId.value ?: return
        val current = authStore.sessions.firstOrNull { it.accountId == accountId } ?: return
        val detected = channels.map { channel -> YouTubeProfile(
            profileId(channel.pageId, channel.dataSyncId, channel.name), channel.name, channel.subtitle,
            channel.thumbnailUrl.artworkAt(AVATAR_ART_PX), channel.pageId, channel.dataSyncId,
            isBrandAccount = channel.pageId != null,
        ) }
        // A profile captured before its channel existed carries a provisional,
        // name-hash id (see profileId()) rather than the pageId/dataSyncId Google
        // reports here once the channel is live. Once Google actually reports a
        // channel, that placeholder is stale — it would have been listed here
        // too if it still lacked real ids — and it's dropped rather than kept
        // alongside the identity it was standing in for. An empty response
        // (channel not created yet, or a transient miss) must never drop it.
        val stalePlaceholder = if (detected.isEmpty()) emptySet() else current.profiles
            .filter { it.profileId.startsWith("profile:") }
            .map { it.profileId }
            .toSet()
        // Keep the captured active identity if Google's endpoint temporarily
        // omits it; an empty/partial response must never erase a selection.
        val profiles = (current.profiles.filter { known ->
            known.profileId !in stalePlaceholder && detected.none { it.profileId == known.profileId }
        } + detected)
        val selected = when {
            current.activeProfileId != null && current.activeProfileId !in stalePlaceholder -> current.activeProfileId
            current.activeProfileId in stalePlaceholder -> detected.singleOrNull()?.profileId
            else -> null
        } ?: profiles.firstOrNull()?.profileId
        authStore.upsertSession(current.copy(profiles = profiles, activeProfileId = selected), activate = false)
        _googleAccounts.value = authStore.sessions
        val activeAcc = activeSessionAccount()
        if (activeAcc != null && _account.value != activeAcc) {
            _account.value = activeAcc
        }
    }

    /**
     * Drops everything on screen that belongs to the identity being left.
     *
     * The hearts, the playlists and the library are all answers to "who is
     * asking", so keeping them across a switch shows the new channel the old
     * one's music until each page happens to be refetched.
     */
    private fun cacheCurrentListener() {
        val key = listenerKey() ?: return
        listenerCache[key] = ListenerSnapshot(
            _account.value, _library.value, _history.value, _playlists.value, _playlistOwned.value,
        )
    }

    /**
     * Drops what is held in memory for an account that is no longer signed in, every profile of
     * it, or for everyone when [accountId] is null. The snapshots are kept so switching back is
     * instant; a removed login's library, history and playlists have no business staying readable
     * in the process after the account itself is gone, nor coming back if it is added again.
     */
    private fun forgetListenerCache(accountId: String?) {
        if (accountId == null) listenerCache.clear()
        else listenerCache.keys.removeAll { it.startsWith("$accountId:") }
    }

    private fun listenerKey(): String? = _activeAccountId.value?.let { accountId ->
        _activeProfileId.value?.let { profileId -> "$accountId:$profileId" }
    }

    private fun clearListenerState(restoreCached: Boolean = false) {
        _account.value = activeSessionAccount()
        likedSyncJob?.cancel()
        LikeState.clear()
        _playlistsLoading.value = false
        _playlists.value = emptyList()
        _playlistOwned.value = emptyMap()
        ownershipInFlight.clear()
        _songMenu.value = null
        _library.value = UiState.Loading
        _history.value = UiState.Loading
        if (restoreCached) listenerCache[listenerKey()]?.let { cached ->
            _account.value = cached.account
            _library.value = cached.library
            _history.value = cached.history
            _playlists.value = cached.playlists.filterNot { DeviceGroup.isDeviceGroupPlaylist(it.title) }
            _playlistOwned.value = cached.owned
        }
    }

    /**
     * Everything that is "the signed-in listener's", refetched.
     *
     * The scope comes first, and inside one coroutine rather than beside them:
     * which channel the session acts as decides what "the library" and "the
     * history" even refer to, so loading them first and scoping second shows
     * the listener the wrong account's music and then silently disagrees with
     * itself.
     */
    private fun reloadForAccount() {
        viewModelScope.launch {
            Innertube.ensureSessionScope()
            loadHome()
            loadLibrary()
            loadAccount()
            loadPlaylists()
        }
    }

    fun signOut() {
        // In a multi-account install, sign out removes only the current Google
        // session and restores another one. A legacy single-account install
        // retains the familiar full sign-out behaviour.
        val current = _activeAccountId.value
        if (current != null && authStore.sessions.size > 1) {
            removeAccount(current)
            return
        }
        viewModelScope.launch { runCatching { com.music.bitchord.data.listentogether.ListenTogether.leaveParty() } }
        authStore.signOut()
        forgetListenerCache(null)
        Innertube.cookie = null
        // The mirror image: verdicts reached with a session in hand say nothing
        // about what an anonymous walk will be told, and the clients stood down
        // for refusing the session deserve a fresh hearing without it.
        StreamResolver.onSessionChanged()
        _signedIn.value = false
        _account.value = null
        Innertube.selectChannel(null, null)
        _channels.value = emptyList()
        _selectedChannelKey.value = null
        _selectedChannelName.value = null
        _googleAccounts.value = emptyList()
        _activeAccountId.value = null
        _activeProfileId.value = null
        _library.value = UiState.Loading
        // Ratings and playlists belong to the account that just left; keeping
        // them would show the next signed-in user someone else's hearts.
        likedSyncJob?.cancel()
        LikeState.clear()
        _playlists.value = emptyList()
        _playlistOwned.value = emptyMap()
        ownershipInFlight.clear()
        _songMenu.value = null
        loadHome()
    }

    private fun Throwable.friendly(): String = when {
        message?.contains("resolve host", true) == true ||
            message?.contains("Unable to resolve", true) == true -> text(R.string.no_internet_connection)
        message?.contains("401") == true || message?.contains("403") == true ->
            text(R.string.youtube_request_rejected)
        else -> message ?: text(R.string.something_went_wrong)
    }

    private fun text(id: Int): String = getApplication<Application>().getString(id)

    /** "1 song", "12 songs": the plural of the language in use, not English. */
    private fun songCountText(count: Int): String =
        getApplication<Application>().resources.getQuantityString(R.plurals.song_count_plural, count, count)

    // Kept at the end of the class so every property initializer (StateFlows, jobs,
    // flags) has completed before any coroutine or loader started here can read or
    // write them on another dispatcher.
    init {
        recoverPendingAccountTransition()
        startSearchPipeline()
        startSuggestPipeline()
        startTypeaheadMediaPipeline()
        loadHome()
        prewarmExplore()
        // Explore is pre-warmed from cache and revalidated predictively
        // without delaying launch or saturating network.
        if (_signedIn.value) {
            loadLibrary()
            loadAccount()
            loadPlaylists()
        }
        viewModelScope.launch {
            // Wait until launch has settled (home ready and initial shelves loaded),
            // with a fallback timeout so slow/offline launches still proceed.
            kotlinx.coroutines.withTimeoutOrNull(APPLE_REFRESH_LAUNCH_DELAY_MS) {
                combine(homeReady, homeLoadingMore) { ready, loading -> ready && !loading }
                    .first { it }
            }
            kotlinx.coroutines.delay(2_000L)
            refreshStaleSourcePlaylists()
            if (AppSettings.spotifyAutoSync.value) {
                syncKeepUpToDatePlaylists()
            }
        }
        viewModelScope.launch {
            // drop(1): the current value is just the count so far, not a play.
            PlaybackTracker.registeredPlays.drop(1).collect { homeStale = true }
        }
        viewModelScope.launch {
            // The Spotify library is read ahead whenever there is an account to read it from.
            AppSettings.spotifySpdcToken.collect { cookie ->
                if (cookie.isBlank()) {
                    com.music.bitchord.data.spotify.SpotifyPrefetch.stop()
                } else {
                    com.music.bitchord.data.spotify.SpotifyPrefetch.start { playlistId ->
                        _detailStack.value.any { it.browseId == SPOTIFY_PAGE_PREFIX + playlistId }
                    }
                }
            }
        }
        viewModelScope.launch {
            BoundedContextRequests.snapshot.collect { snapshot ->
                snapshot?.let(::applyBoundedContextSnapshot)
            }
        }
        viewModelScope.launch {
            AppSettings.filterNonMusicAudio.drop(1).collect {
                if (_detailStack.value.any { page -> page.browseId == "local:all" }) {
                    reloadLocalDetail("local:all")
                }
            }
        }
        viewModelScope.launch {
            // The Offline music playlist exists only while offline: it follows what is saved, and closes
            // itself when the connection returns.
            com.music.bitchord.data.offline.OfflineLibrary.playable.collect { playable ->
                val id = com.music.bitchord.ui.screens.OFFLINE_MUSIC_BROWSE_ID
                if (playable == null) {
                    closeDetail(id)
                } else if (_detailStack.value.any { page -> page.browseId == id }) {
                    reloadLocalDetail(id)
                }
            }
        }
        viewModelScope.launch {
            var wasOffline = AppSettings.effectiveOffline.value
            AppSettings.effectiveOffline.collect { offline ->
                if (wasOffline && !offline) {
                    // Connection restored: reload sections that were deferred while offline
                    loadHome()
                    if (exploreRequested) loadExplore()
                    if (_signedIn.value && _library.value !is UiState.Success) loadLibrary()
                } else if (!wasOffline && offline) {
                    // Went offline: discard pending loading skeletons
                    _homeRecentlyPlayedLoading.value = false
                    _topPicksLoading.value = false
                    _homeLoadingMore.value = false
                    _homePendingShelves.value = 0
                }
                wasOffline = offline
            }
        }
        viewModelScope.launch {
            // Emptied from Settings while the folder sits open underneath.
            AudioCache.contentsChanged.drop(1).collect {
                if (_detailStack.value.any { page -> page.browseId == CACHE_FOLDER_BROWSE_ID }) {
                    reloadLocalDetail(CACHE_FOLDER_BROWSE_ID)
                }
            }
        }
        viewModelScope.launch {
            AppSettings.webdavUrl.drop(1).collect {
                reloadRemoteDetail(com.music.bitchord.data.webdav.WebDavConfig.BROWSE_ID)
            }
        }
        @OptIn(FlowPreview::class)
        viewModelScope.launch {
            combine(
                AppSettings.smbHost,
                AppSettings.smbShare,
                AppSettings.smbBasePath,
                AppSettings.smbUsername,
                AppSettings.smbPassword,
            ) { fields -> fields.toList() }
                .drop(1)
                .debounce(300)
                .collect { reloadRemoteDetail(com.music.bitchord.data.smb.SmbConfig.BROWSE_ID) }
        }
        viewModelScope.launch {
            // A leftover APK only means "Install Now" for the session that
            // downloaded it — see AppUpdateChecker.clearCache.
            AppUpdateChecker.clearCache(getApplication())
            AppUpdateChecker.check()
            AppUpdateChecker.autoDownloadIfEligible(getApplication())
        }
    }
}

/**
 * What one lyrics lookup for the playing track was made under. The order and
 * the syllable preference pick a different answer from the same providers, so
 * a change in either is a new lookup, as switching a source on or off is.
 */
/** Waits before each retry of a page's fill-in, as the service's own loader waits. */
private val FILL_IN_RETRIES_MS = longArrayOf(2_000L, 5_000L, 15_000L)

/** [attempt], then again after each of [waitsMs] while it answers null; null if it never answers. */
internal suspend fun <T : Any> retryingOrNull(waitsMs: LongArray, attempt: suspend () -> T?): T? {
    attempt()?.let { return it }
    for (wait in waitsMs) {
        delay(wait)
        attempt()?.let { return it }
    }
    return null
}

internal fun lyricsLookupKey(
    videoId: String,
    sources: Set<LyricsSource>,
    order: List<LyricsSource>,
    prioritizeSyllableSync: Boolean,
): List<Any> = listOf(videoId, sources, order, prioritizeSyllableSync)
