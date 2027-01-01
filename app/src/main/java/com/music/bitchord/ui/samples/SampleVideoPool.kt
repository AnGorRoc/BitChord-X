package com.music.bitchord.ui.samples

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import com.music.bitchord.data.Http
import com.music.bitchord.data.innertube.InnerTubeXResolver
import com.music.bitchord.playback.ChunkedDataSource

/**
 * 3-deck silent ExoPlayer pool for pre-buffering YouTube Music Videos in Samples.
 *
 * Mirrors [SampleAudioEngine]'s 3-deck architecture: while the user watches card N,
 * standby decks pre-buffer the video streams for cards N+1 and N-1 at their exact
 * highlight timestamps so swiping renders the first frame almost instantaneously.
 *
 * Must be used on the main thread (like ExoPlayer).
 */
@OptIn(UnstableApi::class)
class SampleVideoPool(private val context: Context) {

    private class Deck(val player: ExoPlayer) {
        var url: String? = null
        var inUse: Boolean = false
        var lastUsedAt: Long = 0L
    }

    private val decks = Array(3) { Deck(newVideoPlayer()) }
    private var released = false

    private fun newVideoPlayer(): ExoPlayer {
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                /* minBufferMs = */ 4_000,
                /* maxBufferMs = */ 14_000,
                /* bufferForPlaybackMs = */ 500,
                /* bufferForPlaybackAfterRebufferMs = */ 1_000,
            )
            .build()
        return ExoPlayer.Builder(context)
            .setLoadControl(loadControl)
            .build()
            .apply {
                volume = 0f
                repeatMode = Player.REPEAT_MODE_ONE
                playWhenReady = false
            }
    }

    private fun buildSource(stream: InnerTubeXResolver.VideoStream): ProgressiveMediaSource {
        val upstream = OkHttpDataSource.Factory(Http.client)
            .setDefaultRequestProperties(stream.headers)
        val chunked = ChunkedDataSource.Factory(upstream, 1L * 1024 * 1024)
        return ProgressiveMediaSource.Factory(chunked)
            .createMediaSource(MediaItem.fromUri(stream.url))
    }

    /**
     * Pre-buffers [stream] at [startMs] on an idle standby deck so it is already
     * decoded and ready when the user swipes to that card.
     */
    fun prime(stream: InnerTubeXResolver.VideoStream, startMs: Long) {
        if (released || stream.url.isBlank()) return
        if (decks.any { it.url == stream.url }) return

        val standby = decks
            .filter { !it.inUse }
            .minByOrNull { if (it.url == null) 0L else it.lastUsedAt }
            ?: return

        standby.url = stream.url
        standby.lastUsedAt = System.nanoTime()
        standby.player.apply {
            pause()
            clearVideoSurface()
            playWhenReady = false
            setMediaSource(buildSource(stream), startMs.coerceAtLeast(0L))
            prepare()
        }
    }

    /**
     * Acquires an [ExoPlayer] for [stream], reusing an already pre-buffered deck
     * whenever available.
     */
    fun acquire(stream: InnerTubeXResolver.VideoStream, startMs: Long): ExoPlayer {
        val existing = decks.firstOrNull { it.url == stream.url }
        if (existing != null) {
            existing.inUse = true
            existing.lastUsedAt = System.nanoTime()
            val p = existing.player
            val needsReprepare = p.playbackState == Player.STATE_IDLE ||
                p.playbackState == Player.STATE_ENDED ||
                p.playerError != null
            if (needsReprepare) {
                p.pause()
                p.clearVideoSurface()
                p.playWhenReady = false
                p.setMediaSource(buildSource(stream), startMs.coerceAtLeast(0L))
                p.prepare()
            }
            return p
        }

        val target = decks
            .filter { !it.inUse }
            .minByOrNull { if (it.url == null) 0L else it.lastUsedAt }
            ?: decks.minBy { it.lastUsedAt }

        target.url = stream.url
        target.inUse = true
        target.lastUsedAt = System.nanoTime()
        target.player.apply {
            pause()
            clearVideoSurface()
            playWhenReady = false
            setMediaSource(buildSource(stream), startMs.coerceAtLeast(0L))
            prepare()
        }
        return target.player
    }

    /**
     * Returns [player] to the pool without discarding its buffered stream so
     * scrolling back up is also instantaneous.
     */
    fun releaseDeck(player: ExoPlayer) {
        val deck = decks.firstOrNull { it.player === player } ?: return
        deck.inUse = false
        deck.lastUsedAt = System.nanoTime()
        if (!released) {
            player.pause()
            player.clearVideoSurface()
        }
    }

    /** Releases all underlying ExoPlayer instances when Samples closes. */
    fun releaseAll() {
        if (released) return
        released = true
        decks.forEach { deck ->
            deck.inUse = false
            deck.url = null
            deck.player.clearVideoSurface()
            deck.player.release()
        }
    }
}
