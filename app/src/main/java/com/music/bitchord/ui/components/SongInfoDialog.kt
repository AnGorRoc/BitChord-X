package com.music.bitchord.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.music.bitchord.R
import com.music.bitchord.data.SongInfo
import com.music.bitchord.data.SongInfoRepository
import com.music.bitchord.data.compactCount
import com.music.bitchord.data.model.Song
import com.music.bitchord.ui.icons.SfIcons

/**
 * Song Info as a page of the track menu, which grows to hold it: the rows and
 * credits at their full height — the menu scrolls — with a retry in place of
 * the error when the lookup failed.
 *
 * What names a place in the app leads there, drawn in [accent]: the artist
 * and the album open their pages, and every name in the credits is looked up
 * with [onSearch] — or opens the artist's page, when it is the track's own
 * artist and the track knows where that is.
 */
@Composable
internal fun SongInfoBody(
    song: Song,
    accent: Color,
    onOpenAlbum: (String) -> Unit,
    onOpenArtist: (String) -> Unit,
    onSearch: ((String) -> Unit)?,
) {
    var retry by remember(song.videoId) { mutableIntStateOf(0) }
    val info by produceState<SongInfo?>(null, song, retry) {
        value = null
        value = SongInfoRepository.load(song)
    }
    val openName: ((String) -> Unit)? = run {
        val artistId = song.artistId
        when {
            artistId == null && onSearch == null -> null
            else -> { name: String ->
                if (artistId != null && name.equals(song.artist, ignoreCase = true)) {
                    onOpenArtist(artistId)
                } else {
                    onSearch?.invoke(name)
                }
            }
        }
    }
    Column(Modifier.fillMaxWidth()) {
        SongInfoStandardRows(info, song, accent, onOpenAlbum, onOpenArtist)
        info?.credits?.takeIf { it.isNotEmpty() }?.forEach { credit ->
            AlertRule(Modifier.padding(start = 16.dp))
            SongInfoCreditRow(role = credit.role, names = credit.names, accent = accent, onName = openName)
        }
        if (info?.failed == true) {
            AlertRule()
            AlertAction(label = stringResource(R.string.song_info_retry), emphasised = false, onClick = { retry++ })
        }
    }
}

@Composable
private fun SongInfoStandardRows(
    info: SongInfo?,
    song: Song,
    accent: Color,
    onOpenAlbum: (String) -> Unit,
    onOpenArtist: (String) -> Unit,
) {
    val unavailable = stringResource(R.string.song_info_unavailable)
    Column {
        if (song.artist.isNotBlank()) {
            SongInfoRow(
                label = stringResource(R.string.song_info_artist),
                value = song.artist,
                accent = accent,
                onClick = song.artistId?.let { id -> { onOpenArtist(id) } },
            )
            AlertRule(Modifier.padding(start = 16.dp))
        }
        SongInfoRow(
            label = stringResource(R.string.song_info_album),
            value = (info?.album ?: song.albumName) ?: unavailable.takeIf { info != null },
            accent = accent,
            onClick = song.albumId?.let { id -> { onOpenAlbum(id) } },
        )
        val rest = listOf(
            R.string.song_info_release_date to (info?.releaseDate ?: info?.releaseYear),
            R.string.song_info_views to info?.views?.let(::compactCount),
            R.string.song_info_likes to info?.likes,
            R.string.song_info_comments to info?.comments,
        )
        rest.forEach { (label, value) ->
            AlertRule(Modifier.padding(start = 16.dp))
            SongInfoRow(
                label = stringResource(label),
                value = value ?: unavailable.takeIf { info != null },
                accent = accent,
            )
        }
    }
}

/**
 * Label on the left, value on the right; a small spinner stands in for the
 * value while it loads. With [onClick] the whole row is the link: its value in
 * [accent], a chevron after it.
 */
@Composable
private fun SongInfoRow(label: String, value: String?, accent: Color, onClick: (() -> Unit)? = null) {
    val onSurface = dialogInk()
    val link = onClick != null && value != null
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (link) Modifier.clickable(onClick = onClick!!) else Modifier)
            .heightIn(min = ACTION_HEIGHT)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp),
            color = onSurface.copy(alpha = 0.6f),
        )
        Spacer(Modifier.width(12.dp))
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
            if (value == null) {
                CircularProgressIndicator(
                    modifier = Modifier.size(14.dp),
                    color = onSurface.copy(alpha = 0.5f),
                    strokeWidth = 1.75.dp,
                )
            } else {
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp),
                    color = if (link) accent else onSurface,
                    textAlign = TextAlign.End,
                )
            }
        }
        if (link) {
            Spacer(Modifier.width(4.dp))
            Icon(
                SfIcons.ChevronRight,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(13.dp),
            )
        }
    }
}

/**
 * A role, then its names as they were credited, comma-separated. With [onName]
 * each name is a link of its own, in [accent].
 */
@Composable
private fun SongInfoCreditRow(role: String, names: List<String>, accent: Color, onName: ((String) -> Unit)?) {
    val onSurface = dialogInk()
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Text(
            text = role,
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp, lineHeight = 17.sp),
            color = onSurface.copy(alpha = 0.6f),
        )
        val text = if (onName == null) {
            buildAnnotatedString { append(names.joinToString(", ")) }
        } else {
            // Underlined: the menu's accent is its neutral ink, so colour
            // alone would not tell a name apart from the role above it.
            val styles = TextLinkStyles(style = SpanStyle(color = accent, textDecoration = TextDecoration.Underline))
            buildAnnotatedString {
                names.forEachIndexed { index, name ->
                    if (index > 0) append(", ")
                    withLink(LinkAnnotation.Clickable(tag = name, styles = styles) { onName(name) }) {
                        append(name)
                    }
                }
            }
        }
        Text(
            text = text,
            modifier = Modifier.padding(top = 2.dp),
            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp),
            color = onSurface,
        )
    }
}
