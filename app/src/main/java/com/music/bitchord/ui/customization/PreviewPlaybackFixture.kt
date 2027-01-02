package com.music.bitchord.ui.customization

import com.music.bitchord.data.lyrics.LyricLine
import com.music.bitchord.data.model.PlaybackSourceType
import com.music.bitchord.data.model.Song

/**
 * Purely visual playback fixture used inside Live Personalization when nothing
 * is currently playing in ExoPlayer, so the user can still preview the Player,
 * MiniPlayer, Lyrics and Queue styles in real time.
 */
object PreviewPlaybackFixture {
    val sampleSong = Song(
        videoId = "preview_bitchord_1",
        title = "Midnight Resonance",
        artist = "BitChord Studio",
        albumName = "Chromatics",
        thumbnailUrl = "",
        durationText = "3:42",
        playbackSource = "BitChord Preview",
    )

    val sampleQueue: List<Song> = listOf(
        sampleSong,
        Song(
            videoId = "preview_bitchord_2",
            title = "Glass Horizon",
            artist = "BitChord Studio",
            albumName = "Chromatics",
            thumbnailUrl = "",
            durationText = "4:08",
        ),
        Song(
            videoId = "preview_bitchord_3",
            title = "Velvet Pulse",
            artist = "BitChord Studio",
            albumName = "Chromatics",
            thumbnailUrl = "",
            durationText = "3:19",
        ),
    )

    val sampleLyrics: List<LyricLine> = listOf(
        LyricLine(timeMs = 0L, text = "Soft light across the glass tonight"),
        LyricLine(timeMs = 4_000L, text = "Every colour moving with the sound"),
        LyricLine(timeMs = 8_000L, text = "Hold the rhythm while the edges glow"),
        LyricLine(timeMs = 12_000L, text = "Quiet echoes turning into motion"),
        LyricLine(timeMs = 16_000L, text = "Stay right here until the chorus fades"),
    )
}
