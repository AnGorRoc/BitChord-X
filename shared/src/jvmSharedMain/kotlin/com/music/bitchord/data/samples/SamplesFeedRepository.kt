package com.music.bitchord.data.samples

import com.music.bitchord.data.DebugLog as Log
import com.music.bitchord.data.LikeState
import com.music.bitchord.data.ListenerTaste
import com.music.bitchord.data.YtMusicRepository
import com.music.bitchord.data.innertube.Innertube
import com.music.bitchord.data.model.HomeShelf
import com.music.bitchord.data.model.LikeStatus
import com.music.bitchord.data.model.MoodGenre
import com.music.bitchord.data.model.ShelfItem
import com.music.bitchord.data.model.Song
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.random.Random

/**
 * Generates an endless, taste-aware vertical discovery feed for BitChordX Samples.
 *
 * Designed as a resilient hybrid mixer over [YtMusicRepository], [ListenerTaste],
 * and [SampleSessionRanker]:
 *  - Works both signed in and signed out (guest browsing).
 *  - Blends personal taste radio chains, quick picks, new releases, regional charts,
 *    and mood/genre categories.
 *  - Expands tracks the listener likes/saves mid-session via YouTube Music radio.
 */
object SamplesFeedRepository {

    private const val TAG = "SamplesFeed"
    private const val DEFAULT_BATCH_SIZE = 10

    @Volatile
    private var syncedLikesThisSession = false

    /**
     * Fetches the next batch of [SampleItem]s for [seed], ranked and deduplicated
     * through [ranker]. Already-liked tracks (and their paired audio/video versions)
     * are always excluded so Samples focuses purely on music discovery.
     */
    suspend fun fetchBatch(
        seed: SampleSeed,
        ranker: SampleSessionRanker,
        batchIndex: Int,
        limit: Int = DEFAULT_BATCH_SIZE,
        extraExcludedIds: Set<String> = emptySet(),
    ): List<SampleItem> = coroutineScope {
        // Ensure YouTube Music liked songs are seeded into LikeState once when signed in,
        // even if the user opened Explore -> Samples before visiting Library.
        if (!syncedLikesThisSession && Innertube.cookie != null && LikeState.overrides.value.isEmpty()) {
            syncedLikesThisSession = true
            withTimeoutOrNull(2_000L) {
                runCatching {
                    val page = YtMusicRepository.browseSongs("VLLM").getOrNull()
                    if (page != null) {
                        LikeState.seedLiked(page.songs.mapTo(HashSet()) { it.videoId })
                    }
                }
            }
        }

        val excludedLiked = buildExcludedLikedIds(extraExcludedIds)
        if (excludedLiked.isNotEmpty()) {
            ranker.excludeIds(excludedLiked)
        }

        val candidates = ArrayList<SampleItem>()

        // 1. If the listener liked/saved a track earlier in this session, expand it via radio.
        val followUp = ranker.nextFollowUpSeed()
        val followUpDeferred = followUp?.let { likedSong ->
            async {
                YtMusicRepository.radio(likedSong.videoId).getOrNull().orEmpty()
                    .filter { it.videoId != likedSong.videoId }
                    .map { song ->
                        SampleItem(
                            song = song,
                            reason = SampleReason.SimilarToArtist(likedSong.artist),
                            seedKey = "followup:${likedSong.videoId}",
                        )
                    }
            }
        }

        // 2. Fetch primary candidates based on the active seed / filter.
        val primary = when (seed) {
            is SampleSeed.Filter -> fetchForFilter(seed.filter, batchIndex, excludedLiked)
            is SampleSeed.Track -> fetchForTrackSeed(seed.song)
            is SampleSeed.Artist -> fetchForArtistSeed(seed.browseId, seed.name)
            is SampleSeed.Mood -> fetchForMoodSeed(seed.title, seed.browseId, seed.params)
        }

        candidates += primary
        followUpDeferred?.await()?.let { candidates += it }

        // Strictly exclude any already-liked tracks (including paired audio/video versions).
        val unlikedCandidates = candidates.filterNot { isLikedOrPaired(it.song.videoId, excludedLiked) }.toMutableList()

        // 3. Fallback safety net: if a filter/mood returned too few unliked tracks, blend Quick Picks.
        if (unlikedCandidates.size < limit) {
            val fallback = YtMusicRepository.quickPicks(excludeSongIds = excludedLiked).getOrNull().orEmpty()
                .filterNot { isLikedOrPaired(it.videoId, excludedLiked) }
                .map { song ->
                    SampleItem(
                        song = song,
                        reason = SampleReason.ForYou,
                        seedKey = "fallback:quickpicks",
                    )
                }
            unlikedCandidates += fallback
        }

        val shuffled = unlikedCandidates.shuffled(Random(System.nanoTime()))
        val ranked = ranker.selectBatch(shuffled, limit).ifEmpty {
            // Graceful fallback if all unliked candidates in a small category were seen in prior sessions.
            shuffled.distinctBy { it.song.videoId }.take(limit)
        }
        Log.d(TAG, "batch #$batchIndex for $seed -> ${ranked.size} items (from ${unlikedCandidates.size} unliked candidates)")
        ranked
    }

    private fun buildExcludedLikedIds(extra: Set<String>): Set<String> {
        val base = HashSet<String>(extra.size + 64)
        base.addAll(extra)
        LikeState.overrides.value.forEach { (id, status) ->
            if (status == LikeStatus.LIKE) base.add(id)
        }
        val expanded = HashSet<String>(base.size)
        base.forEach { id ->
            expanded.add(id)
            expanded.addAll(YtMusicRepository.versionsOf(id))
        }
        return expanded
    }

    private fun isLikedOrPaired(videoId: String, excludedLiked: Set<String>): Boolean {
        if (videoId in excludedLiked) return true
        return YtMusicRepository.versionsOf(videoId).any { it in excludedLiked }
    }

    private suspend fun fetchForFilter(
        filter: SampleFilter,
        batchIndex: Int,
        excludedLiked: Set<String>,
    ): List<SampleItem> = coroutineScope {
        when (filter) {
            SampleFilter.FOR_YOU -> fetchForYouMix(batchIndex, excludedLiked)
            SampleFilter.NEW_RELEASES -> fetchNewReleases()
            SampleFilter.CHARTS -> fetchCharts()
            SampleFilter.CHILL -> fetchMoodByKeywords("Chill", listOf("chill", "calm", "calma", "relax", "sleep"))
            SampleFilter.ENERGIZE -> fetchMoodByKeywords("Energize", listOf("energize", "energía", "energia", "feel good", "happy"))
            SampleFilter.PARTY -> fetchMoodByKeywords("Party", listOf("party", "fiesta", "dance", "club"))
            SampleFilter.FOCUS -> fetchMoodByKeywords("Focus", listOf("focus", "concentración", "concentracion", "study", "instrumental"))
            SampleFilter.WORKOUT -> fetchMoodByKeywords("Workout", listOf("workout", "ejercicio", "gym", "running"))
        }
    }

    private suspend fun fetchForYouMix(
        batchIndex: Int,
        excludedLiked: Set<String>,
    ): List<SampleItem> = coroutineScope {
        val tasteDeferred = async { runCatching { ListenerTaste.load() }.getOrNull() }
        val quickPicksDeferred = async {
            YtMusicRepository.quickPicks(excludeSongIds = excludedLiked).getOrNull().orEmpty()
        }
        val chartsDeferred = async {
            if (batchIndex % 2 == 0) YtMusicRepository.charts().getOrNull().orEmpty() else emptyList()
        }
        val newReleasesDeferred = async {
            if (batchIndex % 2 == 1) YtMusicRepository.newReleases().getOrNull().orEmpty() else emptyList()
        }

        val taste = tasteDeferred.await()
        val quickPicks = quickPicksDeferred.await()
        val out = ArrayList<SampleItem>()

        // Quick Picks tracks (personalized when signed in, curated when guest).
        quickPicks.forEach { song ->
            out += SampleItem(
                song = song,
                reason = SampleReason.ForYou,
                seedKey = "for_you:quick_picks",
            )
        }

        // Expand 1-2 seeds via radio so every batch discovers deeper cuts beyond home shelves.
        val radioSeeds = ArrayList<Pair<String, String>>() // videoId to label
        quickPicks.shuffled().take(2).forEach { song ->
            radioSeeds += song.videoId to song.artist
        }

        // Also pull a top artist from ListenerTaste if available.
        val tasteArtist = taste?.artists?.filter { !it.browseId.isNullOrBlank() }?.randomOrNull()
        val artistTracksDeferred = tasteArtist?.browseId?.let { browseId ->
            async {
                val page = YtMusicRepository.artistLanding(browseId).getOrNull()
                val topSong = page?.songs?.firstOrNull()
                    ?: page?.sections?.extractSongs()?.firstOrNull()
                if (topSong != null) {
                    YtMusicRepository.radio(topSong.videoId).getOrNull().orEmpty()
                        .map { song ->
                            SampleItem(
                                song = song,
                                reason = SampleReason.SimilarToArtist(tasteArtist.name),
                                seedKey = "artist_radio:${tasteArtist.name}",
                            )
                        }
                } else {
                    emptyList()
                }
            }
        }

        val radioBatches = radioSeeds.map { (videoId, artistName) ->
            async {
                YtMusicRepository.radio(videoId).getOrNull().orEmpty()
                    .filter { it.videoId != videoId }
                    .map { song ->
                        SampleItem(
                            song = song,
                            reason = SampleReason.SimilarToArtist(artistName),
                            seedKey = "radio:$videoId",
                        )
                    }
            }
        }.awaitAll().flatten()

        out += radioBatches
        artistTracksDeferred?.await()?.let { out += it }

        // Blend in a slice of charts or new releases for fresh discovery.
        val region = YtMusicRepository.detectedRegion
        chartsDeferred.await().extractSongs().take(12).forEach { song ->
            out += SampleItem(
                song = song,
                reason = SampleReason.Trending(region),
                seedKey = "charts:${region ?: "global"}",
            )
        }
        newReleasesDeferred.await().extractSongs().take(12).forEach { song ->
            out += SampleItem(
                song = song,
                reason = SampleReason.NewRelease,
                seedKey = "new_releases",
            )
        }

        out
    }

    private suspend fun fetchNewReleases(): List<SampleItem> = coroutineScope {
        val shelves = YtMusicRepository.newReleases().getOrNull().orEmpty()
        val directSongs = shelves.extractSongs()
        val out = directSongs.map { song ->
            SampleItem(
                song = song,
                reason = SampleReason.NewRelease,
                seedKey = "new_releases:direct",
            )
        }.toMutableList()

        // Many New Releases shelves contain albums/singles rather than direct track rows;
        // expand up to 3 albums/singles to pull playable tracks from them.
        if (out.size < 12) {
            val albumIds = shelves.flatMap { it.items }
                .mapNotNull { it.browseId }
                .filter { it.startsWith("MPRE") || it.startsWith("VL") || it.startsWith("OLAK") }
                .distinct()
                .shuffled()
                .take(3)
            val expanded = albumIds.map { id ->
                async {
                    YtMusicRepository.browseSongs(id).getOrNull()?.songs.orEmpty()
                        .take(4)
                        .map { song ->
                            SampleItem(
                                song = song,
                                reason = SampleReason.NewRelease,
                                seedKey = "new_releases:$id",
                            )
                        }
                }
            }.awaitAll().flatten()
            out += expanded
        }

        out
    }

    private suspend fun fetchCharts(): List<SampleItem> {
        val region = YtMusicRepository.detectedRegion
        val shelves = YtMusicRepository.charts().getOrNull().orEmpty()
        return shelves.extractSongs().map { song ->
            SampleItem(
                song = song,
                reason = SampleReason.Trending(region),
                seedKey = "charts:${region ?: "global"}",
            )
        }
    }

    private suspend fun fetchMoodByKeywords(
        label: String,
        keywords: List<String>,
    ): List<SampleItem> {
        val sections = YtMusicRepository.moodAndGenres().getOrNull().orEmpty()
        val allCategories = sections.flatMap { it.items }
        val match = findCategory(allCategories, keywords) ?: allCategories.firstOrNull()
        return if (match != null) {
            fetchForMoodSeed(label, match.browseId, match.params)
        } else {
            emptyList()
        }
    }

    private suspend fun fetchForMoodSeed(
        label: String,
        browseId: String,
        params: String?,
    ): List<SampleItem> = coroutineScope {
        val shelves = YtMusicRepository.moodGenreShelves(browseId, params).getOrNull().orEmpty()
        val direct = shelves.extractSongs().map { song ->
            SampleItem(
                song = song,
                reason = SampleReason.Mood(label),
                seedKey = "mood:$browseId",
            )
        }.toMutableList()

        // Mood pages often return curated playlists; sample tracks from 2-3 playlists.
        if (direct.size < 14) {
            val playlistIds = shelves.flatMap { it.items }
                .mapNotNull { it.browseId }
                .distinct()
                .shuffled()
                .take(3)
            val fromPlaylists = playlistIds.map { id ->
                async {
                    YtMusicRepository.browseSongs(id).getOrNull()?.songs.orEmpty()
                        .shuffled()
                        .take(6)
                        .map { song ->
                            SampleItem(
                                song = song,
                                reason = SampleReason.Mood(label),
                                seedKey = "mood:$browseId:$id",
                            )
                        }
                }
            }.awaitAll().flatten()
            direct += fromPlaylists
        }
        direct
    }

    private suspend fun fetchForTrackSeed(song: Song): List<SampleItem> {
        val radio = YtMusicRepository.radio(song.videoId).getOrNull().orEmpty()
        return radio.map { track ->
            SampleItem(
                song = track,
                reason = SampleReason.RadioSeed(song.title),
                seedKey = "track_radio:${song.videoId}",
            )
        }
    }

    private suspend fun fetchForArtistSeed(browseId: String, name: String): List<SampleItem> = coroutineScope {
        val page = YtMusicRepository.artistLanding(browseId).getOrNull()
        val artistSongs = page?.songs.orEmpty().ifEmpty { page?.sections.orEmpty().extractSongs() }
        val out = artistSongs.take(6).map { song ->
            SampleItem(
                song = song,
                reason = SampleReason.SimilarToArtist(name),
                seedKey = "artist:$browseId",
            )
        }.toMutableList()

        // Expand radio from the artist's top track so the feed discovers similar artists too.
        val anchor = artistSongs.firstOrNull()
        if (anchor != null) {
            val radio = YtMusicRepository.radio(anchor.videoId).getOrNull().orEmpty()
            out += radio.map { song ->
                SampleItem(
                    song = song,
                    reason = SampleReason.SimilarToArtist(name),
                    seedKey = "artist_radio:$browseId",
                )
            }
        }
        out
    }

    private fun findCategory(categories: List<MoodGenre>, keywords: List<String>): MoodGenre? {
        for (keyword in keywords) {
            val exact = categories.firstOrNull { it.title.equals(keyword, ignoreCase = true) }
            if (exact != null) return exact
        }
        for (keyword in keywords) {
            val partial = categories.firstOrNull { it.title.contains(keyword, ignoreCase = true) }
            if (partial != null) return partial
        }
        return null
    }

    private fun List<HomeShelf>.extractSongs(): List<Song> =
        flatMap { it.items }
            .mapNotNull { it.toSampleSong() }
            .distinctBy { it.videoId }

    private fun ShelfItem.toSampleSong(): Song? {
        val id = videoId?.takeIf { it.isNotBlank() } ?: return null
        val artistText = subtitle
            .split(" • ", " · ")
            .firstOrNull { part ->
                val trimmed = part.trim()
                trimmed.isNotEmpty() && !trimmed.equals("Song", ignoreCase = true) &&
                    !trimmed.equals("Video", ignoreCase = true) &&
                    !trimmed.equals("Canción", ignoreCase = true)
            }
            ?.trim()
            .orEmpty()
            .ifBlank { subtitle }
        return Song(
            videoId = id,
            title = title,
            artist = artistText,
            thumbnailUrl = thumbnailUrl,
            isVideo = isVideo,
        )
    }
}
