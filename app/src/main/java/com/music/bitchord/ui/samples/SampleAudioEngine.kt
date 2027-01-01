package com.music.bitchord.ui.samples

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import com.music.bitchord.data.Http
import com.music.bitchord.data.innertube.StreamResolver
import com.music.bitchord.data.model.Song
import com.music.bitchord.playback.AudioCache
import com.music.bitchord.playback.LoudnessProcessor
import com.music.bitchord.playback.audio.AudioBlock
import com.music.bitchord.ui.replay.year.BestParts
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.nio.ByteBuffer
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Isolated 3-deck ExoPlayer pool for the Samples vertical feed.
 *
 * Follows the same isolation principle as [com.music.bitchord.ui.replay.year.YearClipPlayer]:
 * clips stream through [AudioCache.opusShareSource] on dedicated preview players
 * so scrolling samples never mutates the main [com.music.bitchord.playback.PlaybackService]
 * queue, listening history, Replay stats, scrobbling, or Automix.
 *
 * Three decks allow priming both `current + 1` and `current - 1` simultaneously
 * for zero-gap bi-directional swipes.
 *
 * Must be used on the main thread (like ExoPlayer).
 */
@OptIn(UnstableApi::class)
class SampleAudioEngine(
    private val context: Context,
    private val scope: CoroutineScope,
    private val onClipWindowCompleted: () -> Unit = {},
) {
    data class Clip(
        val key: String,
        val videoId: String,
        val startMs: Long,
        val durationMs: Long,
        val source: () -> MediaSource,
    )

    private class Deck(
        val player: ExoPlayer,
        val loudness: LoudnessProcessor,
    ) {
        var clip: Clip? = null
        var fade: Job? = null
        val key: String? get() = clip?.key
    }

    private val decks = Array(3) {
        val loudness = LoudnessProcessor().apply { gainFor = ::normalizedLinearGain }
        Deck(newPlayer(loudness), loudness)
    }
    private var liveIndex = 0
    private var tickerJob: Job? = null
    private var held = false
    private var released = false

    private val _activeVideoId = MutableStateFlow<String?>(null)
    val activeVideoId: StateFlow<String?> = _activeVideoId.asStateFlow()

    private val _trackDurationMs = MutableStateFlow(0L)
    val trackDurationMs: StateFlow<Long> = _trackDurationMs.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _isBuffering = MutableStateFlow(false)
    val isBuffering: StateFlow<Boolean> = _isBuffering.asStateFlow()

    private val _positionMs = MutableStateFlow(0L)
    val positionMs: StateFlow<Long> = _positionMs.asStateFlow()

    private val _clipProgress = MutableStateFlow(0f)
    val clipProgress: StateFlow<Float> = _clipProgress.asStateFlow()

    private val _windowStartMs = MutableStateFlow(0L)
    val windowStartMs: StateFlow<Long> = _windowStartMs.asStateFlow()

    private val _windowEndMs = MutableStateFlow(25_000L)
    val windowEndMs: StateFlow<Long> = _windowEndMs.asStateFlow()

    var autoAdvance: Boolean = false

    var muted: Boolean = false
        set(value) {
            if (field == value) return
            field = value
            val deck = decks[liveIndex]
            if (deck.key != null) {
                fade(deck, if (value) 0f else 1f, MUTE_FADE_MS)
            }
        }

    private fun newPlayer(loudness: LoudnessProcessor): ExoPlayer {
        val loudnessAudioProcessor = SampleLoudnessAudioProcessor(loudness)
        val renderersFactory = object : DefaultRenderersFactory(context) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean,
            ): AudioSink = DefaultAudioSink.Builder(context)
                .setEnableFloatOutput(enableFloatOutput)
                .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                .setAudioProcessors(arrayOf(loudnessAudioProcessor))
                .build()
        }
        return ExoPlayer.Builder(context, renderersFactory).build().apply {
            setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                false,
            )
            repeatMode = Player.REPEAT_MODE_OFF
            volume = 0f
        }
    }

    private fun normalizedLinearGain(videoId: String): Float {
        val loudnessDb = StreamResolver.loudnessDbFor(videoId) ?: return 1f
        val gainMb = (-loudnessDb * 100.0)
            .roundToInt()
            .coerceIn(MIN_LOUDNESS_GAIN_MB, MAX_LOUDNESS_GAIN_MB)
        return 10.0.pow(gainMb / 2000.0).toFloat()
    }

    /**
     * Always builds a YouTube-only audio source for Samples (never third-party addons,
     * Monochrome, JioSaavn, or local substitutions):
     *  - Uses [AudioCache.opusShareSource] which pins to YouTube Opus via [StreamResolver].
     *  - Falls back to a direct [StreamResolver] YouTube source if [AudioCache] upstream
     *    has not been attached yet (e.g. cold open straight into Explore -> Samples).
     */
    fun clipFor(song: Song, startMs: Long, clipDurationMs: Long): Clip? {
        val id = song.videoId
        if (!BestParts.isYouTubeId(id)) return null
        val key = "$id@$startMs"
        val cachedYoutube = AudioCache.opusShareSource(id)
        if (cachedYoutube != null) {
            val (factory, uri) = cachedYoutube
            return Clip(key, id, startMs, clipDurationMs) {
                DefaultMediaSourceFactory(factory).createMediaSource(MediaItem.fromUri(uri))
            }
        }
        val directYoutubeFactory = ResolvingDataSource.Factory(OkHttpDataSource.Factory(Http.client)) { spec ->
            val resolvedUrl = runBlocking(Dispatchers.IO) {
                withTimeout(DIRECT_RESOLVE_TIMEOUT_MS) { StreamResolver.resolve(id) }
            }
            val headers = StreamResolver.mediaHeadersFor(resolvedUrl)
            spec.buildUpon()
                .setUri(Uri.parse(resolvedUrl))
                .setHttpRequestHeaders(headers)
                .build()
        }
        return Clip(key, id, startMs, clipDurationMs) {
            DefaultMediaSourceFactory(directYoutubeFactory)
                .createMediaSource(MediaItem.fromUri(Uri.parse("bitchord://samples?v=$id")))
        }
    }

    /**
     * Primes [clip] on an idle standby deck so swiping to it starts without a gap.
     */
    fun prime(clip: Clip?) {
        if (released || clip == null) return
        if (decks.any { it.key == clip.key }) return

        val standby = decks.indices
            .filter { it != liveIndex }
            .firstOrNull { decks[it].key == null }
            ?: decks.indices.first { it != liveIndex }

        val deck = decks[standby]
        val fading = deck.fade
        scope.launch {
            fading?.join()
            if (!released && standby != liveIndex && deck.key != clip.key) {
                load(deck, clip)
            }
        }
    }

    /**
     * Crossfades from the active deck to [clip]. If [clip] is already live, ensures
     * playback is active unless held.
     */
    fun play(clip: Clip?) {
        if (released) return
        val current = decks[liveIndex]
        if (clip != null && current.key == clip.key) {
            if (!held) {
                current.player.play()
                _isPlaying.value = true
            }
            return
        }

        stopDeck(current, FADE_OUT_MS)

        if (clip == null) {
            _activeVideoId.value = null
            _trackDurationMs.value = 0L
            _isPlaying.value = false
            _isBuffering.value = false
            _clipProgress.value = 0f
            return
        }

        // Reuse already-primed deck if present, otherwise pick a standby deck.
        val targetIndex = decks.indexOfFirst { it.key == clip.key }
            .takeIf { it >= 0 }
            ?: decks.indices.first { it != liveIndex }

        val next = decks[targetIndex]
        if (next.key != clip.key) {
            load(next, clip)
        }
        liveIndex = targetIndex
        next.loudness.track(clip.videoId, null)
        next.player.volume = 0f
        _activeVideoId.value = clip.videoId
        _trackDurationMs.value = next.player.duration.takeIf { it > 0 && it != C.TIME_UNSET } ?: 0L
        _positionMs.value = clip.startMs
        _windowStartMs.value = clip.startMs
        _windowEndMs.value = clip.startMs + clip.durationMs
        _clipProgress.value = 0f

        if (!held) {
            next.player.play()
            _isPlaying.value = true
            fade(next, if (muted) 0f else 1f, FADE_IN_MS)
        } else {
            _isPlaying.value = false
        }
        startTicker()
    }

    /** Pauses or resumes the active sample deck (tap-to-pause or lifecycle background). */
    fun setPaused(paused: Boolean) {
        if (released || held == paused) return
        held = paused
        val deck = decks[liveIndex]
        if (deck.key == null) return
        if (paused) {
            deck.player.pause()
            _isPlaying.value = false
        } else {
            deck.player.play()
            _isPlaying.value = true
            if (!muted && deck.player.volume < 0.99f) {
                fade(deck, 1f, MUTE_FADE_MS)
            }
        }
    }

    fun togglePlayPause(): Boolean {
        setPaused(!held)
        return !held
    }

    /** Returns the current playback position in ms for seamless handoff to main player. */
    fun currentPlaybackPositionMs(): Long {
        if (released) return 0L
        val deck = decks[liveIndex]
        return deck.player.currentPosition.coerceAtLeast(deck.clip?.startMs ?: 0L)
    }

    /** Seeks within the active highlight window by a 0f..1f fraction (touchable progress bar). */
    fun seekToProgress(fraction: Float) {
        if (released) return
        val deck = decks[liveIndex]
        val clip = deck.clip ?: return
        val clamped = fraction.coerceIn(0f, 1f)
        val start = _windowStartMs.value
        val end = _windowEndMs.value.coerceAtLeast(start + 1_000L)
        val target = start + ((end - start) * clamped).toLong()
        deck.player.seekTo(target)
        _positionMs.value = target
        _clipProgress.value = clamped
    }

    /**
     * Seeks to an exact [targetMs] (e.g. from the interactive lyrics scrubber),
     * clamped strictly within the active 25-second clip window.
     */
    fun seekToAbsoluteMs(targetMs: Long) {
        if (released) return
        val deck = decks[liveIndex]
        if (deck.clip == null) return
        val wStart = _windowStartMs.value
        val wEnd = _windowEndMs.value.coerceAtLeast(wStart + 1_000L)
        val clampedTarget = targetMs.coerceIn(wStart, (wEnd - 500L).coerceAtLeast(wStart))
        deck.player.seekTo(clampedTarget)
        _positionMs.value = clampedTarget
        val windowLen = (wEnd - wStart).coerceAtLeast(1_000L)
        _clipProgress.value = ((clampedTarget - wStart).toFloat() / windowLen).coerceIn(0f, 1f)
    }

    /** Releases all ExoPlayer decks with a short fade-out on an independent scope. */
    fun release() {
        if (released) return
        released = true
        tickerJob?.cancel()
        tickerJob = null
        val after = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        decks.forEach { deck ->
            deck.fade?.cancel()
            val player = deck.player
            if (!player.isPlaying) {
                player.release()
            } else {
                after.launch {
                    try {
                        ramp(player, 0f, FADE_OUT_MS)
                    } finally {
                        player.release()
                    }
                }
            }
        }
    }

    private fun startTicker() {
        if (tickerJob?.isActive == true) return
        tickerJob = scope.launch {
            while (isActive && !released) {
                val deck = decks[liveIndex]
                val clip = deck.clip
                if (clip != null) {
                    val p = deck.player
                    val state = p.playbackState
                    _isBuffering.value = state == Player.STATE_BUFFERING
                    _isPlaying.value = p.isPlaying && !held

                    val pos = p.currentPosition.coerceAtLeast(0L)
                    _positionMs.value = pos

                    val trackDuration = p.duration.takeIf { it > 0 && it != C.TIME_UNSET }
                    if (trackDuration != null && _trackDurationMs.value != trackDuration) {
                        _trackDurationMs.value = trackDuration
                    }
                    val wStart = _windowStartMs.value
                    val effectiveWindowEnd = if (trackDuration != null) {
                        minOf(wStart + clip.durationMs, (trackDuration - 500L).coerceAtLeast(wStart + 5_000L))
                    } else {
                        wStart + clip.durationMs
                    }
                    _windowEndMs.value = effectiveWindowEnd
                    val windowLen = (effectiveWindowEnd - wStart).coerceAtLeast(1_000L)
                    val elapsed = (pos - wStart).coerceIn(0L, windowLen)
                    _clipProgress.value = (elapsed.toFloat() / windowLen.toFloat()).coerceIn(0f, 1f)

                    if (!held && (pos >= effectiveWindowEnd || state == Player.STATE_ENDED)) {
                        if (autoAdvance) {
                            onClipWindowCompleted()
                            delay(400L)
                        } else {
                            // Smooth loop back to the active highlight start.
                            ramp(p, 0f, LOOP_FADE_MS)
                            if (!released && decks[liveIndex] === deck && deck.clip?.key == clip.key) {
                                p.seekTo(wStart)
                                if (state == Player.STATE_ENDED) p.play()
                                if (!muted && !held) ramp(p, 1f, LOOP_FADE_MS)
                            }
                        }
                    }
                }
                delay(TICK_MS)
            }
        }
    }

    private fun load(deck: Deck, clip: Clip) {
        deck.fade?.cancel()
        deck.loudness.track(clip.videoId, null)
        deck.player.volume = 0f
        deck.player.setMediaSource(clip.source(), clip.startMs)
        deck.player.playWhenReady = false
        deck.player.prepare()
        deck.clip = clip
    }

    private fun stopDeck(deck: Deck, millis: Long) {
        if (deck.key == null) return
        deck.fade?.cancel()
        deck.fade = scope.launch {
            ramp(deck.player, 0f, millis)
            deck.player.pause()
            deck.player.stop()
            deck.clip = null
        }
    }

    private fun fade(deck: Deck, to: Float, millis: Long) {
        deck.fade?.cancel()
        deck.fade = scope.launch { ramp(deck.player, to, millis) }
    }

    private suspend fun ramp(player: ExoPlayer, to: Float, millis: Long) {
        val from = player.volume
        val steps = (millis / STEP_MS).coerceAtLeast(1)
        for (i in 1..steps) {
            delay(STEP_MS)
            val t = i.toFloat() / steps
            val eased = if (to > from) sqrt(t) else t * t
            player.volume = (from + (to - from) * eased).coerceIn(0f, 1f)
        }
        player.volume = to.coerceIn(0f, 1f)
    }

    private companion object {
        const val FADE_IN_MS = 320L
        const val FADE_OUT_MS = 260L
        const val MUTE_FADE_MS = 180L
        const val LOOP_FADE_MS = 260L
        const val STEP_MS = 16L
        const val TICK_MS = 60L
        const val DIRECT_RESOLVE_TIMEOUT_MS = 15_000L
        const val MIN_LOUDNESS_GAIN_MB = -1500
        const val MAX_LOUDNESS_GAIN_MB = 600
    }
}

/**
 * Lightweight Media3 [AudioProcessor] that runs [LoudnessProcessor] (glided ReplayGain/YouTube
 * loudness normalization + soft peak limiter) on each Samples deck's PCM stream.
 */
@OptIn(UnstableApi::class)
private class SampleLoudnessAudioProcessor(
    private val loudness: LoudnessProcessor,
) : BaseAudioProcessor() {

    private var block: AudioBlock? = null

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT &&
            inputAudioFormat.encoding != C.ENCODING_PCM_FLOAT
        ) {
            throw AudioProcessor.UnhandledAudioFormatException(inputAudioFormat)
        }
        loudness.configure(inputAudioFormat.sampleRate, inputAudioFormat.channelCount)
        return inputAudioFormat
    }

    private fun ensureBlock(channels: Int, frames: Int): AudioBlock {
        val current = block
        if (current != null && current.channelCount == channels && current.capacityFrames >= frames) {
            current.setFrameCount(frames)
            return current
        }
        val allocated = AudioBlock(channelCount = channels, capacityFrames = frames.coerceAtLeast(1024))
        allocated.setFrameCount(frames)
        block = allocated
        return allocated
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return
        val channels = inputAudioFormat.channelCount.coerceAtLeast(1)
        val out = replaceOutputBuffer(remaining)

        when (inputAudioFormat.encoding) {
            C.ENCODING_PCM_16BIT -> {
                val sampleCount = remaining / 2
                val frameCount = sampleCount / channels
                if (frameCount <= 0) {
                    out.flip()
                    return
                }
                val audioBlock = ensureBlock(channels, frameCount)
                val samples = audioBlock.samples
                for (i in 0 until sampleCount) {
                    samples[i] = inputBuffer.short.toFloat() / 32768f
                }
                loudness.process(audioBlock)
                for (i in 0 until sampleCount) {
                    val clamped = (samples[i] * 32768f)
                        .roundToInt()
                        .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                    out.putShort(clamped.toShort())
                }
            }
            C.ENCODING_PCM_FLOAT -> {
                val sampleCount = remaining / 4
                val frameCount = sampleCount / channels
                if (frameCount <= 0) {
                    out.flip()
                    return
                }
                val audioBlock = ensureBlock(channels, frameCount)
                val samples = audioBlock.samples
                for (i in 0 until sampleCount) {
                    samples[i] = inputBuffer.float
                }
                loudness.process(audioBlock)
                for (i in 0 until sampleCount) {
                    out.putFloat(samples[i])
                }
            }
        }
        out.flip()
    }

    override fun onFlush() {
        loudness.flush()
    }

    override fun onReset() {
        loudness.reset()
        block = null
    }
}
