package com.music.bitchord.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.unit.Dp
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
        if (info == null) {
            // Still loading: two credits' worth of stand-ins, the usual
            // "Performed by" and "Written by", so the page doesn't grow under
            // the finger when they land.
            repeat(SKELETON_CREDITS) { index ->
                AlertRule(Modifier.padding(start = 16.dp))
                SongInfoCreditSkeleton(index)
            }
        }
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
                skeletonWidth = SkeletonValueWidths[0],
                onClick = song.artistId?.let { id -> { onOpenArtist(id) } },
            )
            AlertRule(Modifier.padding(start = 16.dp))
        }
        SongInfoRow(
            label = stringResource(R.string.song_info_album),
            value = (info?.album ?: song.albumName) ?: unavailable.takeIf { info != null },
            accent = accent,
            skeletonWidth = SkeletonValueWidths[1],
            onClick = song.albumId?.let { id -> { onOpenAlbum(id) } },
        )
        val rest = listOf(
            R.string.song_info_release_date to (info?.releaseDate ?: info?.releaseYear),
            R.string.song_info_views to info?.views?.let(::compactCount),
            R.string.song_info_likes to info?.likes,
            R.string.song_info_comments to info?.comments,
        )
        rest.forEachIndexed { index, (label, value) ->
            AlertRule(Modifier.padding(start = 16.dp))
            SongInfoRow(
                label = stringResource(label),
                value = value ?: unavailable.takeIf { info != null },
                accent = accent,
                skeletonWidth = SkeletonValueWidths[(index + 1) % SkeletonValueWidths.size],
            )
        }
    }
}

/** How many credits the page shows stand-ins for while it loads. */
private const val SKELETON_CREDITS = 2

/** Widths for the stand-ins, ragged so they read as text. */
private val SkeletonValueWidths = listOf(72.dp, 96.dp, 52.dp, 44.dp, 40.dp)
private val SkeletonNameFractions = listOf(0.42f, 0.7f)
private val SkeletonLineShape = RoundedCornerShape(4.dp)

/** A line of text still loading, in the panel's own ink rather than the page's grey. */
@Composable
private fun SongInfoSkeletonLine(modifier: Modifier) {
    val ink = dialogInk()
    ShimmerBox(
        modifier = modifier,
        shape = SkeletonLineShape,
        base = ink.copy(alpha = 0.08f),
        highlight = ink.copy(alpha = 0.16f),
    )
}

/** A credit still loading: its role and a line of names, at the real row's height. */
@Composable
private fun SongInfoCreditSkeleton(index: Int) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        // The role's 17sp line and the names' 20sp one, each a bar with the
        // rest of its line height as air around it.
        SongInfoSkeletonLine(Modifier.padding(vertical = 3.dp).width(if (index == 0) 92.dp else 76.dp).height(11.dp))
        SongInfoSkeletonLine(
            Modifier
                .padding(top = 2.dp)
                .padding(vertical = 3.dp)
                .fillMaxWidth(SkeletonNameFractions[index % SkeletonNameFractions.size])
                .height(14.dp),
        )
    }
}

/**
 * Label on the left, value on the right; a shimmering bar stands in for the
 * value while it loads. With [onClick] the whole row is the link: its value in
 * [accent], a chevron after it.
 */
@Composable
private fun SongInfoRow(
    label: String,
    value: String?,
    accent: Color,
    skeletonWidth: Dp,
    onClick: (() -> Unit)? = null,
) {
    val onSurface = dialogInk()
    val link = onClick != null && value != null
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (onClick != null && value != null) Modifier.clickable(onClick = onClick) else Modifier)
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
                SongInfoSkeletonLine(Modifier.width(skeletonWidth).height(14.dp))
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
