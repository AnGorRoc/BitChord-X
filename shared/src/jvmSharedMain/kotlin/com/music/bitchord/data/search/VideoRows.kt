package com.music.bitchord.data.search

import com.music.bitchord.data.model.SearchResult
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.sources.TrackMatcher

/**
 * The videos on a mixed search page, shown as their songs.
 *
 * YouTube often answers a search with a music video: its promoted top result
 * for "que paso mi barbie" is the official video of "La B Es de Bellaka", and
 * for most famous titles it is the video too. Dropping every video row from
 * the "All" page threw that answer away, and with an account, whose song rows
 * follow the listener's taste, the audio release was nowhere else on the page.
 *
 * So a video row keeps the place YouTube gave it and holds the song it
 * promotes instead when that is known without asking: the audio release on
 * the same page, or one remembered from playing the video. Any other video
 * stays a video; playback turns it into its song.
 */
object VideoRows {

    /**
     * For each video on [rows], the audio track on the same page that is its
     * release, by the video's id. Strict on purpose: the same recording title
     * and version and a shared artist, so a cover or a remix never stands in.
     * [extraAudio] are releases found for this page's videos elsewhere, so a
     * second upload of the same song is paired with what the first one found.
     */
    fun pagePairs(rows: List<SearchResult>, extraAudio: List<Song> = emptyList()): Map<String, Song> {
        val songs = rows.mapNotNull { it.song() }
        val audio = songs.filterNot(Song::isVideo) + extraAudio
        if (audio.isEmpty()) return emptyMap()
        return songs.filter(Song::isVideo).mapNotNull { video ->
            TrackMatcher.bestOfficialAudioForVideo(audio, TrackMatcher.targetOf(video))
                ?.let { video.videoId to it }
        }.toMap()
    }

    /** The videos still without an audio release in [known]. */
    fun unpaired(rows: List<SearchResult>, known: Map<String, Song>): List<Song> =
        rows.mapNotNull { it.song() }.filter { it.isVideo && it.videoId !in known }

    /**
     * [rows] with each video in [audioFor] replaced, in its own place, by its
     * audio release. A song appears once, where it ranked highest: the audio
     * row further down that a video now stands for leaves the page.
     */
    fun withAudio(rows: List<SearchResult>, audioFor: Map<String, Song>): List<SearchResult> {
        val seen = HashSet<String>()
        return rows.mapNotNull { row ->
            when (row) {
                is SearchResult.Browse -> row
                is SearchResult.TopTrack -> audioOf(row.song, audioFor)
                    .takeIf { seen.add(it.videoId) }
                    ?.let { row.copy(song = it) }
                is SearchResult.Track -> audioOf(row.song, audioFor)
                    .takeIf { seen.add(it.videoId) }
                    ?.let { row.copy(song = it) }
            }
        }
    }

    private fun audioOf(song: Song, audioFor: Map<String, Song>): Song =
        if (song.isVideo) audioFor[song.videoId] ?: song else song

    private fun SearchResult.song(): Song? = when (this) {
        is SearchResult.TopTrack -> song
        is SearchResult.Track -> song
        is SearchResult.Browse -> null
    }
}
