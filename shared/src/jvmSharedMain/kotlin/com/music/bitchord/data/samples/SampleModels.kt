package com.music.bitchord.data.samples

import com.music.bitchord.data.model.Song

/**
 * Top-level discovery filter chips shown over the Samples feed.
 */
enum class SampleFilter {
    FOR_YOU,
    NEW_RELEASES,
    CHARTS,
    CHILL,
    ENERGIZE,
    PARTY,
    FOCUS,
    WORKOUT,
}

/**
 * What the Samples feed is seeded from.
 *
 * Launching Samples from Explore or the navigation bar uses [Filter]; launching
 * from an artist page, track menu, or mood card seeds the entire reel from that
 * entity.
 */
sealed interface SampleSeed {
    data class Filter(val filter: SampleFilter = SampleFilter.FOR_YOU) : SampleSeed
    data class Track(val song: Song) : SampleSeed
    data class Artist(val browseId: String, val name: String) : SampleSeed
    data class Mood(val title: String, val browseId: String, val params: String? = null) : SampleSeed
}

/**
 * Short explanation badge shown on a sample card so the listener understands
 * why a track appeared in their discovery stream.
 */
sealed interface SampleReason {
    data object ForYou : SampleReason
    data class SimilarToArtist(val artistName: String) : SampleReason
    data object NewRelease : SampleReason
    data class Trending(val region: String? = null) : SampleReason
    data class Mood(val label: String) : SampleReason
    data class RadioSeed(val title: String) : SampleReason
}

/**
 * One vertical card in the Samples discovery stream.
 *
 * @property song Canonical track metadata to preview or hand off to the main player.
 * @property reason Why this track was recommended.
 * @property seedKey Cluster identifier used by [SampleSessionRanker] to boost or
 *   downweight similar tracks based on session feedback.
 * @property clipDurationMs Highlight window length in milliseconds.
 */
data class SampleItem(
    val song: Song,
    val reason: SampleReason,
    val seedKey: String,
    val clipDurationMs: Long = DEFAULT_CLIP_DURATION_MS,
) {
    companion object {
        const val DEFAULT_CLIP_DURATION_MS = 25_000L
    }
}
