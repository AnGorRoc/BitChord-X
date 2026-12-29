package com.music.bitchord.playback

import com.music.bitchord.data.YtMusicRepository
import com.music.bitchord.data.listentogether.ListenTogether
import com.music.bitchord.data.model.SearchFilter
import com.music.bitchord.data.model.SearchResult
import com.music.bitchord.data.model.QueueTier
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.data.sources.SourceRegistry
import com.music.bitchord.data.sources.TrackMatcher
import com.music.bitchord.playback.QueueCoordinator.asQueueEntry

/** Most AutoPlay-suggested tracks kept queued ahead of the current one at once. */
const val MAX_QUEUED_AUTOPLAY = 10

/**
 * How many AutoPlay tracks are fetched and held at once. Only [MAX_QUEUED_AUTOPLAY] of them are
 * in the queue; the rest wait in a reserve that tops the queue up as tracks play, so the station
 * is asked for again only once the stock is down to [MAX_QUEUED_AUTOPLAY] — one request every
 * few tracks instead of one per track.
 */
const val AUTOPLAY_STOCK = 15

/**
 * Whether AutoPlay is on for the music this device is playing.
 *
 * In a party it is the party's setting and not this phone's: AutoPlay is shared
 * there, so one member's preference cannot be what decides. [localPreference] is
 * `AppSettings.autoplay` and applies everywhere else.
 *
 * Shared by the playback service and by every surface that draws the toggle,
 * because they went their own ways once and the result was a button that lied:
 * the player read the local preference while the service obeyed the party's, so
 * a listener could sit under "AutoPlay on" getting no suggestions at all, press
 * it, and watch the label stay exactly as it was.
 */
fun autoplayEnabledFor(party: ListenTogether.State, localPreference: Boolean, soloLocal: Boolean = false): Boolean =
    if (party.inParty && !soloLocal) party.playback.autoplayEnabled else localPreference

/**
 * The one device in a party that tops the queue up, or null if there is none.
 *
 * Everybody runs this over the same membership and gets the same answer, which
 * is what stops five phones appending five different sets of suggestions to one
 * queue. The host supplies while it is connected; otherwise the lowest member id
 * takes over, chosen for being stable rather than for meaning anything.
 *
 * Except in a party locked to its host, where there is no stand-in. The server
 * refuses a `queueAdd` from a listener outright — `host_only`, whatever the
 * listener believes it is doing — so electing one produced a control that was
 * always refused, an error on that listener's phone and suggestions for nobody.
 * Returning null instead lets AutoPlay wait for the host, which is what the
 * party's own policy already says should happen.
 */
fun autoplaySupplierId(party: ListenTogether.State): String? {
    if (!party.inParty) return null
    val host = party.members.firstOrNull { it.isHost && it.connected }?.memberId
    if (party.hostOnlyControl) return host
    return host ?: party.members.asSequence()
        .filter { it.connected }
        .minByOrNull { it.memberId }
        ?.memberId
}

/**
 * Whether AutoPlay should forget its last seed and try the current track again.
 *
 * A completed load normally leaves its seed behind to de-duplicate the several
 * player callbacks caused by one queue edit. If that edit leaves the current
 * track with nothing after it, however, the seed is no longer useful: keeping
 * it would make an enabled AutoPlay queue stay empty forever.
 */
fun autoplayQueueNeedsRefresh(
    enabled: Boolean,
    repeatAll: Boolean,
    currentIndex: Int,
    itemCount: Int,
    loadInProgress: Boolean,
): Boolean = enabled &&
    !repeatAll &&
    !loadInProgress &&
    currentIndex >= 0 &&
    currentIndex == itemCount - 1

/**
 * Finds the YouTube id that should seed AutoPlay for a song. Module tracks do not
 * carry YouTube ids, so they are matched on YouTube before the radio request.
 */
suspend fun youtubeSeedFor(song: Song): String? {
    if (SourceRegistry.parseTrackKey(song.videoId) == null) return song.videoId
    val target = TrackMatcher.targetOf(song)
    val query = TrackMatcher.queries(target).firstOrNull() ?: return null
    return YtMusicRepository.search(query, SearchFilter.SONGS)
        .getOrNull()
        ?.filterIsInstance<SearchResult.Track>()
        ?.map { it.song }
        ?.let { TrackMatcher.best(it, target) }
        ?.videoId
}

/**
 * Loads, de-duplicates and resolves one AutoPlay batch, leaving out what was
 * heard in the last hours ([extendWithoutRecent]); [allowHeardFallback] lets a
 * batch fall back to those when the station has nothing else. The playback service is
 * the only caller for the AutoPlay toggle; the player UI's explicit radio start
 * uses this same helper for its initial station batch.
 */
suspend fun loadAutoplayTracks(
    existing: List<Song>,
    seedSong: Song,
    limit: Int = MAX_QUEUED_AUTOPLAY,
    filterMusicVideos: Boolean = AppSettings.filterMusicVideosInAutoplay.value,
    allowHeardFallback: Boolean = true,
): Result<List<Song>> {
    val seed = youtubeSeedFor(seedSong) ?: return Result.success(emptyList())
    // A music video plays on with music videos, as YouTube Music does — unless
    // strict music-video filtering or MusicOnlyPlayback is active.
    val videos = !filterMusicVideos && !MusicOnlyPlayback.isActive() && seedSong.isVideo && seed == seedSong.videoId
    val related = YtMusicRepository.radio(seed, preferVideo = videos).getOrElse { return Result.failure(it) }
    val extra = extendWithoutRecent(
        existing = existing,
        candidates = related,
        limit = limit,
        preferVideos = videos,
        allowVideoFallback = !filterMusicVideos,
        allowHeard = allowHeardFallback,
    )
    if (extra.isEmpty()) return Result.success(emptyList())

    return Result.success(extra.map {
        it.copy(
            radioName = seedSong.radioName,
            playbackSource = seedSong.playbackSource,
            playbackSourceType = seedSong.playbackSourceType,
            playbackSourceId = seedSong.playbackSourceId,
        ).asQueueEntry(QueueTier.AUTOPLAY)
    })
}

/**
 * Selects up to [limit] offline-available tracks for AutoPlay when there is no network.
 * Ranks tracks related to [seed] (same artist, same album, or sharing a downloaded
 * collection) first, and falls back to any remaining offline tracks so AutoPlay still
 * keeps playing even when no metadata match exists.
 */
fun selectOfflineAutoplayTracks(
    seed: Song,
    offlinePool: List<Song>,
    queuedIds: Set<String>,
    sessionHistoryIds: Set<String>,
    sharedCollectionIds: Set<String>,
    limit: Int = MAX_QUEUED_AUTOPLAY,
    recent: RecentlyHeard.Recent = RecentlyHeard.view(),
): List<Song> {
    if (limit <= 0 || offlinePool.isEmpty()) return emptyList()

    val baseCandidates = offlinePool
        .distinctBy { it.videoId }
        .filter { it.videoId != seed.videoId && it.videoId !in queuedIds }
    if (baseCandidates.isEmpty()) return emptyList()

    val notThisSession = if (sessionHistoryIds.isNotEmpty()) {
        baseCandidates.filter { it.videoId !in sessionHistoryIds }.ifEmpty { baseCandidates }
    } else {
        baseCandidates
    }
    // Nothing heard in the last hours either, unless that leaves nothing at all.
    val freshCandidates = recent.fresh(notThisSession) { it }.ifEmpty { notThisSession }

    val seedArtists = normalizedArtists(seed)
    val seedAlbum = seed.albumName?.trim()?.lowercase()?.takeIf { it.isNotBlank() }
    val seedAlbumId = seed.albumId?.takeIf { it.isNotBlank() }

    val scored = freshCandidates.map { candidate ->
        var score = 0
        val candidateArtists = normalizedArtists(candidate)
        if (seedArtists.isNotEmpty() && candidateArtists.any { it in seedArtists }) {
            score += 30
        }
        val sameAlbum = (seedAlbumId != null && candidate.albumId == seedAlbumId) ||
            (seedAlbum != null && candidate.albumName?.trim()?.lowercase() == seedAlbum)
        if (sameAlbum) {
            score += 20
        }
        if (candidate.videoId in sharedCollectionIds) {
            score += 15
        }
        score to candidate
    }

    return scored
        .groupBy({ it.first }, { it.second })
        .toSortedMap(compareByDescending { it })
        .values
        .flatMap { it.shuffled() }
        .take(limit)
        .map {
            it.copy(
                radioName = seed.radioName,
                playbackSource = seed.playbackSource,
                playbackSourceType = seed.playbackSourceType,
                playbackSourceId = seed.playbackSourceId,
            ).asQueueEntry(QueueTier.AUTOPLAY)
        }
}

private fun normalizedArtists(song: Song): Set<String> = buildSet {
    song.artists.forEach { artist ->
        artist.name.trim().lowercase().takeIf { it.isNotBlank() }?.let(::add)
    }
    song.artist.split(',', '&', '\u2022', '/').forEach { part ->
        part.trim().lowercase().takeIf { it.isNotBlank() }?.let(::add)
    }
}
