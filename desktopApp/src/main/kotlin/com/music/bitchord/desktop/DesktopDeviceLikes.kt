package com.music.bitchord.desktop

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.Modifier
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import bitchord.desktopapp.generated.resources.Res
import bitchord.desktopapp.generated.resources.liked_on_device
import com.music.bitchord.data.model.LikeStatus
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.spotify.PlaylistUploader
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.painterResource

/**
 * The cover of the Liked songs kept on this computer while there is no account: the image YouTube
 * Music gives its own Liked Music, with a phone drawn over its corner to say these likes live on the
 * device — the same picture the phone uses.
 */
@Composable
internal fun DesktopDeviceLikedCover(modifier: Modifier = Modifier) {
    Image(
        painter = painterResource(Res.drawable.liked_on_device),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = modifier,
    )
}

internal sealed interface DeviceLikesState {
    data object Idle : DeviceLikesState
    data class Running(val done: Int, val total: Int) : DeviceLikesState
    data class Done(val liked: Int) : DeviceLikesState
    data class Failed(val done: Int, val total: Int, val reason: String) : DeviceLikesState
}

/**
 * Hands the songs liked on this computer over to the signed-in YouTube Music account, one like at
 * a time to stay inside YouTube's limits. Runs in its own scope, so closing the dialog does not stop it.
 */
internal object DesktopDeviceLikesImporter {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var job: Job? = null
    private const val GAP_MS = 1_500L

    private val _state = MutableStateFlow<DeviceLikesState>(DeviceLikesState.Idle)
    val state: StateFlow<DeviceLikesState> = _state.asStateFlow()

    /** The songs a like can be written for: those with a YouTube id. */
    fun eligible(songs: List<Song>): List<String> =
        songs.asReversed().map { it.videoId }.filter { PlaylistUploader.VIDEO_ID.matches(it) }.distinct()

    @Synchronized
    fun start(songs: List<Song>) {
        if (_state.value is DeviceLikesState.Running) return
        val todo = eligible(songs)
        if (todo.isEmpty()) {
            _state.value = DeviceLikesState.Done(0)
            return
        }
        _state.value = DeviceLikesState.Running(0, todo.size)
        job = scope.launch {
            var done = 0
            for ((index, id) in todo.withIndex()) {
                if (index > 0) delay(GAP_MS)
                val failure = DesktopSearchClient.rate(id, LikeStatus.LIKE).exceptionOrNull()
                if (failure != null) {
                    _state.value = DeviceLikesState.Failed(done, todo.size, failure.message.orEmpty())
                    return@launch
                }
                done++
                _state.value = DeviceLikesState.Running(done, todo.size)
            }
            _state.value = DeviceLikesState.Done(done)
        }
    }

    fun cancel() {
        job?.cancel()
        if (_state.value is DeviceLikesState.Running) _state.value = DeviceLikesState.Idle
    }

    fun dismiss() {
        if (_state.value !is DeviceLikesState.Running) _state.value = DeviceLikesState.Idle
    }
}

/** The dialog for the hand-over: what will be sent, how far it is, and how it ended. */
@Composable
internal fun DesktopDeviceLikesDialog(songs: List<Song>, onDismiss: () -> Unit) {
    val state by DesktopDeviceLikesImporter.state.collectAsState()
    val total = DesktopDeviceLikesImporter.eligible(songs).size
    val close = {
        DesktopDeviceLikesImporter.dismiss()
        onDismiss()
    }
    DesktopAlertDialog(
        onDismissRequest = close,
        title = {
            Text(
                when (state) {
                    is DeviceLikesState.Running -> DesktopStrings["device_likes_running_title", "Importing your likes"]
                    is DeviceLikesState.Done -> DesktopStrings["device_likes_done_title", "Likes imported"]
                    is DeviceLikesState.Failed -> DesktopStrings["device_likes_failed_title", "Import paused"]
                    DeviceLikesState.Idle -> DesktopStrings["device_likes_title", "Bring your likes along"]
                },
            )
        },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                when (val current = state) {
                    DeviceLikesState.Idle -> {
                        Text(
                            if (total == 0) {
                                DesktopStrings["device_likes_nothing", "Every song here is already liked on your account."]
                            } else {
                                DesktopStrings["device_likes_desc", "These songs were liked on this device. Import them to like them on your YouTube Music account too."]
                            },
                            color = DesktopSecondary,
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            DesktopStrings.format("device_likes_stat_songs", total, fallback = "Songs: %1\$d"),
                            style = MaterialTheme.typography.bodySmall,
                            color = DesktopSecondary,
                        )
                    }
                    is DeviceLikesState.Running -> {
                        LinearProgressIndicator(
                            progress = { if (current.total == 0) 0f else current.done / current.total.toFloat() },
                            color = DesktopAccent,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Text("${current.done} / ${current.total}", color = DesktopSecondary)
                        Text(
                            DesktopStrings["device_likes_running_desc", "Likes go in one at a time to stay within YouTube's limits. You can close this and it keeps going."],
                            style = MaterialTheme.typography.bodySmall,
                            color = DesktopSecondary,
                            textAlign = TextAlign.Center,
                        )
                    }
                    is DeviceLikesState.Done -> Text(
                        DesktopStrings.format("device_likes_done_desc", current.liked, fallback = "%1\$d songs are now liked on YouTube Music."),
                        color = DesktopSecondary,
                        textAlign = TextAlign.Center,
                    )
                    is DeviceLikesState.Failed -> Text(
                        DesktopStrings.format(
                            "device_likes_failed_other",
                            current.done,
                            current.total,
                            fallback = "Something went wrong. %1\$d of %2\$d liked so far.",
                        ),
                        color = DesktopSecondary,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        },
        confirmButton = {
            when (state) {
                DeviceLikesState.Idle -> TextButton(
                    onClick = { DesktopDeviceLikesImporter.start(songs) },
                    enabled = total > 0,
                ) {
                    Text(
                        DesktopStrings.format("device_likes_start", total, fallback = "Import %1\$d songs"),
                        color = if (total > 0) DesktopAccent else DesktopSecondary,
                    )
                }
                is DeviceLikesState.Running -> TextButton(onClick = close) {
                    Text(DesktopStrings["device_likes_background", "Keep going in background"], color = DesktopAccent)
                }
                is DeviceLikesState.Failed -> TextButton(onClick = { DesktopDeviceLikesImporter.start(songs) }) {
                    Text(DesktopStrings["device_likes_retry", "Try again"], color = DesktopAccent)
                }
                is DeviceLikesState.Done -> TextButton(onClick = close) {
                    Text(DesktopStrings["device_likes_close", "Close"], color = DesktopAccent)
                }
            }
        },
        dismissButton = {
            if (state is DeviceLikesState.Running) {
                TextButton(onClick = { DesktopDeviceLikesImporter.cancel() }) {
                    Text(DesktopStrings["device_likes_stop", "Stop"], color = DesktopSecondary)
                }
            } else if (state !is DeviceLikesState.Done) {
                TextButton(onClick = close) { Text(DesktopStrings["cancel", "Cancel"], color = DesktopSecondary) }
            }
        },
    )
}
