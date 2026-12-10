package com.music.bitchord.data.spotify

import com.music.bitchord.data.LikeState
import com.music.bitchord.data.YtMusicRepository
import com.music.bitchord.data.model.LikeStatus
import com.music.bitchord.data.model.Song
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.random.Random

/** Where the hand-over of the device's liked songs to the account stands. */
sealed interface DeviceLikesState {
    data object Idle : DeviceLikesState

    /** [done] of [total] are liked on the account; [throttled] while YouTube has asked for a pause. */
    data class Running(val done: Int, val total: Int, val throttled: Boolean = false) : DeviceLikesState

    /** [liked] went across now; [already] were liked there before. */
    data class Done(val liked: Int, val already: Int) : DeviceLikesState

    /** Stopped at [done] of [total]; what was liked stays liked. */
    data class Failed(val kind: ExportErrorKind, val done: Int, val total: Int) : DeviceLikesState
}

/**
 * Likes, on the signed-in YouTube Music account, the songs hearted on this
 * device while there was no account.
 *
 * Paced like the Spotify likes import (every like is a write of its own, and
 * the limits are the account's): a gap between likes that doubles whenever
 * YouTube pushes back, and the same waits the playlist uploader uses. The work
 * runs in its own scope, so closing the dialog does not stop it.
 */
object DeviceLikesImporter {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var job: Job? = null

    private val _state = MutableStateFlow<DeviceLikesState>(DeviceLikesState.Idle)
    val state: StateFlow<DeviceLikesState> = _state.asStateFlow()

    private const val LIKE_GAP_MS = 1_500L

    val running: Boolean get() = _state.value is DeviceLikesState.Running

    /** The songs of the device's liked list that a like can be written for, oldest first. */
    fun pending(songs: List<Song>): List<String> {
        val alreadyLiked = LikeState.overrides.value
        return songs.asReversed()
            .map { it.videoId }
            .filter { PlaylistUploader.VIDEO_ID.matches(it) }
            .distinct()
            .filter { alreadyLiked[it] != LikeStatus.LIKE }
    }

    @Synchronized
    fun start(songs: List<Song>) {
        if (running) return
        val all = songs.map { it.videoId }.filter { PlaylistUploader.VIDEO_ID.matches(it) }.distinct()
        val todo = pending(songs)
        val already = all.size - todo.size
        if (todo.isEmpty()) {
            _state.value = DeviceLikesState.Done(0, already)
            return
        }
        _state.value = DeviceLikesState.Running(0, todo.size)
        job = scope.launch { run(todo, already) }
    }

    /** Stops the hand-over; what was liked stays liked. */
    fun cancel() {
        job?.cancel()
        if (running) _state.value = DeviceLikesState.Idle
    }

    /** Puts the result away once it has been read. */
    fun dismiss() {
        if (!running) _state.value = DeviceLikesState.Idle
    }

    private suspend fun run(pending: List<String>, already: Int) {
        var gap = LIKE_GAP_MS
        var done = 0
        try {
            pending.forEachIndexed { index, videoId ->
                if (index > 0) delay((gap * Random.nextDouble(0.8, 1.2)).toLong())
                var attempt = 0
                while (true) {
                    val error = YtMusicRepository.rate(videoId, LikeStatus.LIKE).exceptionOrNull() ?: break
                    if (error is CancellationException) throw error
                    val kind = exportErrorKind(error)
                    val waits = when (kind) {
                        ExportErrorKind.RATE_LIMITED -> PlaylistUploader.RATE_LIMIT_WAITS_MS
                        ExportErrorKind.NETWORK -> PlaylistUploader.NETWORK_WAITS_MS
                        else -> emptyList()
                    }
                    if (attempt >= waits.size) {
                        _state.value = DeviceLikesState.Failed(kind, done, pending.size)
                        return
                    }
                    gap = minOf(gap * 2, PlaylistUploader.MAX_GAP_MS)
                    _state.value = DeviceLikesState.Running(done, pending.size, throttled = true)
                    delay(waits[attempt++])
                }
                LikeState.set(videoId, LikeStatus.LIKE)
                done = index + 1
                _state.value = DeviceLikesState.Running(done, pending.size)
            }
            _state.value = DeviceLikesState.Done(pending.size, already)
        } catch (e: CancellationException) {
            _state.value = DeviceLikesState.Idle
            throw e
        }
    }
}
