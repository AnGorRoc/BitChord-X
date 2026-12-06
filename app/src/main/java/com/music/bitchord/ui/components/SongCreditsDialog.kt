package com.music.bitchord.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.music.bitchord.R
import com.music.bitchord.data.SongInfo
import com.music.bitchord.data.SongInfoRepository
import com.music.bitchord.data.model.Song

/**
 * The player's "Credits": who sang, wrote and produced the playing track, one
 * role at a time with every name on its own line. Song Info lists the same
 * credits squeezed under the counts; this is the page for reading them.
 *
 * The same alert card as [SongInfoDialog], in a window [Dialog] for the same
 * reason: it opens from the player's menu, which sits in the player's window.
 */
@Composable
internal fun SongCreditsDialog(song: Song, onDismiss: () -> Unit) {
    var retry by remember(song.videoId) { mutableIntStateOf(0) }
    val info by produceState<SongInfo?>(null, song, retry) {
        value = null
        value = SongInfoRepository.load(song)
    }
    val credits = info?.credits.orEmpty()
    val onSurface = dialogInk()
    val isDarkDialog = MaterialTheme.colorScheme.background.luminance() < 0.5f

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier
                .width(ALERT_WIDTH)
                .dialogFrostBackground(
                    hazeState = null,
                    reduceDynamicBlur = true,
                    shape = RoundedCornerShape(ALERT_CORNER),
                    fill = if (isDarkDialog) DIALOG_DARK_GREY else DIALOG_LIGHT_GREY,
                    borderColor = if (isDarkDialog) DIALOG_EDGE_COLOR else DIALOG_LIGHT_EDGE_COLOR,
                ),
        ) {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 19.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = stringResource(R.string.song_credits),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold, fontSize = 20.sp),
                    color = onSurface,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = song.title,
                    modifier = Modifier.padding(top = 4.dp),
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp, lineHeight = 17.sp),
                    color = onSurface,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (song.artist.isNotBlank()) {
                    Text(
                        text = song.artist,
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp, lineHeight = 17.sp),
                        color = onSurface.copy(alpha = 0.6f),
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            AlertRule()
            when {
                info == null -> Box(Modifier.fillMaxWidth().height(96.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = onSurface.copy(alpha = 0.5f),
                        strokeWidth = 2.dp,
                    )
                }
                credits.isEmpty() -> Text(
                    text = stringResource(if (info?.failed == true) R.string.song_info_error else R.string.song_credits_none),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 24.dp),
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp, lineHeight = 18.sp),
                    color = onSurface.copy(alpha = 0.6f),
                    textAlign = TextAlign.Center,
                )
                else -> Column(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    credits.forEachIndexed { index, credit ->
                        if (index > 0) AlertRule(Modifier.padding(start = 16.dp))
                        CreditGroup(role = credit.role, names = credit.names)
                    }
                }
            }

            AlertRule()
            if (info?.failed == true && credits.isEmpty()) {
                AlertAction(label = stringResource(R.string.song_info_retry), emphasised = false, onClick = { retry++ })
                AlertRule()
            }
            AlertAction(label = stringResource(R.string.done), emphasised = true, onClick = onDismiss)
        }
    }
}

/** A role as a small heading, then each person credited for it on a line of their own. */
@Composable
private fun CreditGroup(role: String, names: List<String>) {
    val onSurface = dialogInk()
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
        Text(
            text = role,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = 13.sp,
                lineHeight = 17.sp,
                fontWeight = FontWeight.SemiBold,
            ),
            color = onSurface.copy(alpha = 0.55f),
        )
        names.forEach { name ->
            Text(
                text = name,
                modifier = Modifier.padding(top = 4.dp),
                style = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp, lineHeight = 20.sp),
                color = onSurface,
            )
        }
    }
}
