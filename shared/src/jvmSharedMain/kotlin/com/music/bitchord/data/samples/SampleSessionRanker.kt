package com.music.bitchord.data.samples

import com.music.bitchord.data.model.Song
import com.music.bitchord.data.model.normalizedArtistName
import kotlin.math.max
import kotlin.math.min

/**
 * In-memory session ranker for the Samples vertical feed.
 *
 * Keeps the reel fresh and responsive to the listener's real-time gestures:
 *  - Deduplicates tracks across the entire session.
 *  - Enforces an artist cooldown window so back-to-back cards vary naturally.
 *  - Boosts seed clusters when the listener likes, saves, plays, or dwells on a track.
 *  - Downweights clusters on fast swipes (< 2.5s) and suppresses artists marked
 *    "Not Interested".
 *  - Collects recently liked/played tracks as follow-up radio seeds for future batches.
 */
class SampleSessionRanker(
    private val artistCooldown: Int = DEFAULT_ARTIST_COOLDOWN,
) {
    private val seenIds = HashSet<String>()
    private val suppressedArtists = HashSet<String>()
    private val clusterWeights = HashMap<String, Double>()
    private val recentArtists = ArrayDeque<String>()
    private val followUpSeeds = ArrayDeque<Song>()

    /** Marks a set of videoIds (e.g. recently heard tracks) as already seen. */
    fun excludeIds(ids: Collection<String>) {
        seenIds.addAll(ids)
    }

    /** Positive signal: listener liked this sample. */
    fun recordLike(item: SampleItem) {
        adjustCluster(item.seedKey, +0.65)
        enqueueFollowUpSeed(item.song)
    }

    /** Positive signal: listener saved this sample to a playlist or queue. */
    fun recordSave(item: SampleItem) {
        adjustCluster(item.seedKey, +0.55)
        enqueueFollowUpSeed(item.song)
    }

    /** Strong positive signal: listener tapped Play Full Song. */
    fun recordPlayFull(item: SampleItem) {
        adjustCluster(item.seedKey, +0.80)
        enqueueFollowUpSeed(item.song)
    }

    /**
     * Implicit feedback from how long the listener stayed on a card before swiping.
     * Fast skips (< 2.5s) gently cool down that cluster; deep listens (>= 12s) warm it up.
     */
    fun recordDwell(item: SampleItem, dwellMs: Long) {
        when {
            dwellMs in 1L until FAST_SKIP_MS -> adjustCluster(item.seedKey, -0.35)
            dwellMs >= LONG_DWELL_MS -> adjustCluster(item.seedKey, +0.25)
        }
    }

    /** Explicit negative signal: suppress this artist for the rest of the session. */
    fun recordNotInterested(item: SampleItem) {
        val artistKey = normalizedArtistName(item.song.artist)
        if (artistKey.isNotEmpty()) suppressedArtists += artistKey
        adjustCluster(item.seedKey, -0.90)
    }

    /** Pops the next positive-feedback track to expand via YouTube Music radio. */
    fun nextFollowUpSeed(): Song? = followUpSeeds.removeFirstOrNull()

    /** Current weight for [seedKey], clamped to [MIN_WEIGHT, MAX_WEIGHT]. */
    fun clusterWeight(seedKey: String): Double = clusterWeights[seedKey] ?: 1.0

    /**
     * Filters and orders [candidates] into the next [limit] cards to append to the feed.
     *
     * Picks greedily by cluster weight while respecting [artistCooldown] and
     * interleaving clusters so no single seed dominates the whole batch.
     */
    fun selectBatch(candidates: List<SampleItem>, limit: Int): List<SampleItem> {
        if (limit <= 0 || candidates.isEmpty()) return emptyList()

        val eligible = candidates.filterTo(ArrayList(candidates.size)) { item ->
            val id = item.song.videoId
            if (id.isBlank() || id in seenIds) return@filterTo false
            val artistKey = normalizedArtistName(item.song.artist)
            artistKey.isEmpty() || artistKey !in suppressedArtists
        }
        if (eligible.isEmpty()) return emptyList()

        val selected = ArrayList<SampleItem>(min(limit, eligible.size))
        val clusterCounts = HashMap<String, Int>()
        val pool = eligible.distinctBy { it.song.videoId }.toMutableList()

        while (selected.size < limit && pool.isNotEmpty()) {
            // Prefer tracks whose artist is not in the cooldown window.
            val bestIndex = pickBestIndex(pool, clusterCounts, enforceCooldown = true)
                ?: pickBestIndex(pool, clusterCounts, enforceCooldown = false)
                ?: break

            val chosen = pool.removeAt(bestIndex)
            selected += chosen
            seenIds += chosen.song.videoId
            clusterCounts[chosen.seedKey] = (clusterCounts[chosen.seedKey] ?: 0) + 1

            val artistKey = normalizedArtistName(chosen.song.artist)
            if (artistKey.isNotEmpty()) {
                recentArtists.addLast(artistKey)
                while (recentArtists.size > artistCooldown) {
                    recentArtists.removeFirst()
                }
            }
        }

        return selected
    }

    /** Resets session state when the listener switches filter or seed. */
    fun reset() {
        seenIds.clear()
        suppressedArtists.clear()
        clusterWeights.clear()
        recentArtists.clear()
        followUpSeeds.clear()
    }

    private fun pickBestIndex(
        pool: List<SampleItem>,
        clusterCounts: Map<String, Int>,
        enforceCooldown: Boolean,
    ): Int? {
        var bestIdx = -1
        var bestScore = Double.NEGATIVE_INFINITY

        for (i in pool.indices) {
            val item = pool[i]
            val artistKey = normalizedArtistName(item.song.artist)
            if (enforceCooldown && artistKey.isNotEmpty() && artistKey in recentArtists) {
                continue
            }
            val baseWeight = clusterWeight(item.seedKey)
            val alreadyPickedFromCluster = clusterCounts[item.seedKey] ?: 0
            // Soft diversity penalty so clusters interleave smoothly within a batch.
            val score = baseWeight / (1.0 + alreadyPickedFromCluster * 0.45)
            if (score > bestScore) {
                bestScore = score
                bestIdx = i
            }
        }
        return bestIdx.takeIf { it >= 0 }
    }

    private fun adjustCluster(seedKey: String, delta: Double) {
        val current = clusterWeights[seedKey] ?: 1.0
        clusterWeights[seedKey] = max(MIN_WEIGHT, min(MAX_WEIGHT, current + delta))
    }

    private fun enqueueFollowUpSeed(song: Song) {
        if (followUpSeeds.any { it.videoId == song.videoId }) return
        if (followUpSeeds.size >= MAX_FOLLOW_UP_SEEDS) followUpSeeds.removeFirst()
        followUpSeeds.addLast(song)
    }

    companion object {
        const val DEFAULT_ARTIST_COOLDOWN = 6
        const val FAST_SKIP_MS = 2_500L
        const val LONG_DWELL_MS = 12_000L
        private const val MIN_WEIGHT = 0.15
        private const val MAX_WEIGHT = 3.0
        private const val MAX_FOLLOW_UP_SEEDS = 8
    }
}
