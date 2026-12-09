package com.music.bitchord.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.music.bitchord.R
import com.music.bitchord.data.SongInfo
import com.music.bitchord.data.SongInfoRepository
import com.music.bitchord.data.model.Song

/**
 * Credits as a page of the track menu, which grows to hold it: each role and
 * its names, at full height — the menu scrolls — or a line saying there are
 * none, with a retry when the lookup failed.
 */
@Composable
internal fun SongCreditsBody(song: Song) {
    var retry by remember(song.videoId) { mutableIntStateOf(0) }
    val info by produceState<SongInfo?>(null, song, retry) {
        value = null
        value = SongInfoRepository.load(song)
    }
    val credits = info?.credits.orEmpty()
    val onSurface = dialogInk()
    Column(Modifier.fillMaxWidth()) {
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
            else -> credits.forEachIndexed { index, credit ->
                if (index > 0) AlertRule(Modifier.padding(start = 16.dp))
                CreditGroup(role = credit.role, names = credit.names)
            }
        }
        if (info?.failed == true && credits.isEmpty()) {
            AlertRule()
            AlertAction(label = stringResource(R.string.song_info_retry), emphasised = false, onClick = { retry++ })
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
