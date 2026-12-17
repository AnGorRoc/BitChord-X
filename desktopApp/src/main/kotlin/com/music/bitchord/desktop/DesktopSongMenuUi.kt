package com.music.bitchord.desktop

import com.music.bitchord.ui.theme.Ink
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.ThumbDown
import androidx.compose.material.icons.rounded.ThumbDownOffAlt
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.music.bitchord.data.model.LikeStatus
import com.music.bitchord.ui.components.ShimmerBox
import com.music.bitchord.data.compactCount
import com.music.bitchord.data.SongInfoRepository
import com.music.bitchord.data.SongInfo
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.runtime.produceState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Info
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.ColumnScope
import com.music.bitchord.data.model.Song
import com.music.bitchord.ui.LyricsProviderState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import com.music.bitchord.ui.icons.AppleIcons
import com.music.bitchord.ui.icons.BitChordIcons
import java.util.Locale

/** The verbs the song menu needs that the player does not otherwise know about. */
internal data class DesktopSongActions(
    val signedIn: Boolean,
    val disliked: Boolean,
    val downloaded: Boolean,
    val downloadInProgress: Boolean,
    val sleepTimerMinutes: Int?,
    val sleepAfterTrack: Boolean,
    val onToggleDislike: (Song) -> Unit,
    val onAddToPlaylist: (Song) -> Unit,
    val onDownload: (Song) -> Unit,
    val onRemoveDownload: (Song) -> Unit,
    val onStartRadio: (Song) -> Unit,
    val onPlayNext: (Song) -> Unit,
    val onAddToQueue: (Song) -> Unit,
    val onOpenAlbum: (String) -> Unit,
    val onOpenArtist: (String) -> Unit,
    val onSleepTimer: (Int?) -> Unit,
    val onSleepAfterTrack: () -> Unit,
    val onShare: (Song) -> Unit,
)

/**
 * One lyrics provider as the song menu's provider drawer shows it: its label,
 * what its lookup turned up, and whether it is the one the sheet shows now.
 */
internal data class DesktopLyricsProviderRow(
    val label: String,
    val state: LyricsProviderState,
    val current: Boolean,
)

/** The "…" beside the player's heart, and the menu it opens. */
@Composable
internal fun DesktopSongMenuAnchor(
    song: Song,
    liked: Boolean,
    actions: DesktopSongActions,
    onToggleLike: () -> Unit,
    onRevertToOriginal: (() -> Unit)?,
    onUpgradeQuality: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    var open by remember(song.videoId) { mutableStateOf(false) }
    Box(modifier) {
        DesktopMoreButton(onClick = { open = true })
        if (open) {
            DesktopSongMenuFor(
                song = song,
                liked = liked,
                actions = actions,
                onToggleLike = onToggleLike,
                onRevertToOriginal = onRevertToOriginal,
                onUpgradeQuality = onUpgradeQuality,
                onDismiss = { open = false },
            )
        }
    }
}

/** The menu [DesktopSongMenuAnchor] opens, for a caller that has its own button. */
@Composable
internal fun DesktopSongMenuFor(
    song: Song,
    liked: Boolean,
    actions: DesktopSongActions,
    onToggleLike: () -> Unit,
    onRevertToOriginal: (() -> Unit)?,
    onUpgradeQuality: (() -> Unit)?,
    onDismiss: () -> Unit,
    /** Opens the audio output picker; only the player's menu passes it. */
    onAudioOutput: (() -> Unit)? = null,
    /** Opens Connect (the person's devices and the party); only the player's menu passes it. */
    onConnect: (() -> Unit)? = null,
    /** Whether autoplay is on, and the way to change it; null on a menu raised from a list. */
    autoplayEnabled: Boolean? = null,
    onToggleAutoplay: (() -> Unit)? = null,
    /**
     * Switches the player's content column between the lyric sheet and the queue.
     * One row, labelled with whichever of the two is not showing — see
     * [queueShowing]. Null on a menu raised from a list, which has no player.
     */
    onSwitchLyricsQueue: (() -> Unit)? = null,
    /** Whether the player shows the queue now, so the row offers the lyrics. */
    queueShowing: Boolean = false,
    /**
     * Asks the shared player to switch the lyric sheet between the originals and
     * their translation — the toggle the desktop overflow used to hold, now a row
     * on this menu. Null on a menu raised from a list, which has no player.
     */
    onTranslate: (() -> Unit)? = null,
    /** Whether the sheet shows its translation now, for the row's checkmark. */
    showingTranslation: Boolean = false,
    /** Whether the playing track has lyrics to translate; false greys the row out. */
    translateEnabled: Boolean = true,
    /**
     * The lyrics providers to offer, each with its search state and whether it
     * is the one the sheet shows now. Passing a non-empty list with an
     * [onSelectLyricsProvider] adds a "Lyrics provider" row that opens them —
     * and the manual search box above them — inline. Null on a menu raised from
     * a list, which has no lyrics to switch.
     */
    lyricsProviders: List<DesktopLyricsProviderRow> = emptyList(),
    onSelectLyricsProvider: ((String) -> Unit)? = null,
    /**
     * Runs a manual lyrics lookup for a typed title and artist, across every
     * enabled provider. The submenu stays open through it, so the provider list
     * below the search box updates as the race resolves.
     */
    onSearchLyrics: ((title: String, artist: String) -> Unit)? = null,
    /**
     * The player's current lyrics offset and the means to change it. Passing a
     * setter adds a "Lyrics offset" row that opens a stepper; the offset shifts
     * every synced lyric against the clock and, on desktop, resets to zero for a
     * new track. Null on a menu raised from a list, which has no player to nudge.
     */
    lyricsOffsetMs: Int = 0,
    onSetLyricsOffset: ((Int) -> Unit)? = null,
) {
    val close = onDismiss
    DesktopSongMenu(
        song = song,
        signedIn = actions.signedIn,
        likeStatus = when {
            liked -> LikeStatus.LIKE
            actions.disliked -> LikeStatus.DISLIKE
            else -> LikeStatus.INDIFFERENT
        },
        downloaded = actions.downloaded,
        downloadInProgress = actions.downloadInProgress,
        sleepTimerMinutes = actions.sleepTimerMinutes,
        sleepAfterTrack = actions.sleepAfterTrack,
        onRevertToOriginal = onRevertToOriginal?.let { { it(); close() } },
        onUpgradeQuality = onUpgradeQuality?.let { { it(); close() } },
        // Rating stays open: the menu says what the rating now is, and closing it is the
        // one way to not see that it worked.
        onToggleLike = onToggleLike,
        onToggleDislike = { actions.onToggleDislike(song) },
        onAddToPlaylist = { actions.onAddToPlaylist(song); close() },
        onDownload = { actions.onDownload(song); close() },
        onRemoveDownload = { actions.onRemoveDownload(song); close() },
        onStartRadio = { actions.onStartRadio(song); close() },
        onPlayNext = { actions.onPlayNext(song); close() },
        onAddToQueue = { actions.onAddToQueue(song); close() },
        onOpenAlbum = { id -> actions.onOpenAlbum(id); close() },
        onOpenArtist = { id -> actions.onOpenArtist(id); close() },
        onSleepTimer = { actions.onSleepTimer(it); close() },
        onSleepAfterTrack = { actions.onSleepAfterTrack(); close() },
        onShare = { actions.onShare(song); close() },
        onAudioOutput = onAudioOutput?.let { { it(); close() } },
        onConnect = onConnect?.let { { it(); close() } },
        autoplayEnabled = autoplayEnabled,
        onToggleAutoplay = onToggleAutoplay,
        onSwitchLyricsQueue = onSwitchLyricsQueue?.let { { it(); close() } },
        queueShowing = queueShowing,
        onTranslate = onTranslate?.let { { it(); close() } },
        showingTranslation = showingTranslation,
        translateEnabled = translateEnabled,
        // Neither closes the menu: the provider submenu shows the search running
        // and the state landing on each row, which closing would hide.
        lyricsProviders = lyricsProviders,
        onSelectLyricsProvider = onSelectLyricsProvider,
        onSearchLyrics = onSearchLyrics,
        lyricsOffsetMs = lyricsOffsetMs,
        onSetLyricsOffset = onSetLyricsOffset,
        onDismiss = close,
    )
}

/**
 * What the song menu shows: its rows, or one of the pages they open in place. The panel grows to
 * hold a page rather than opening a second pop-up over itself, as the phone's does.
 */
private enum class MenuPage { Rows, SleepTimer, SongInfo, LyricsProvider, LyricsOffset }

/**
 * Everything that can be done to a track, in one menu laid out as the phone lays it out: the
 * actions reached for most as tiles across the top, then which recording plays, where the track
 * leads, and the rest in groups. The player's menu has no Play next or Add to queue — the track is
 * already playing — and keeps the rows that only mean something there; a list's menu leaves the
 * player's out.
 */
@Composable
internal fun DesktopSongMenu(
    song: Song,
    signedIn: Boolean,
    likeStatus: LikeStatus,
    downloaded: Boolean,
    downloadInProgress: Boolean,
    onRemoveDownload: () -> Unit,
    sleepTimerMinutes: Int?,
    sleepAfterTrack: Boolean,
    /** Sends the playing track back to YouTube's own upload and keeps it there. */
    onRevertToOriginal: (() -> Unit)?,
    /** The way back from a revert, for a track pinned to YouTube's own upload. */
    onUpgradeQuality: (() -> Unit)?,
    onToggleLike: () -> Unit,
    onToggleDislike: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onDownload: () -> Unit,
    onStartRadio: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onOpenAlbum: ((String) -> Unit)?,
    onOpenArtist: ((String) -> Unit)?,
    onSleepTimer: (Int?) -> Unit,
    onSleepAfterTrack: () -> Unit,
    onShare: () -> Unit,
    onAudioOutput: (() -> Unit)? = null,
    onConnect: (() -> Unit)? = null,
    autoplayEnabled: Boolean? = null,
    onToggleAutoplay: (() -> Unit)? = null,
    /** Switch the player between lyrics and queue; null when there is no player. */
    onSwitchLyricsQueue: (() -> Unit)? = null,
    queueShowing: Boolean = false,
    /** Show the translation of the lyric sheet; null when there is no player to switch. */
    onTranslate: (() -> Unit)? = null,
    showingTranslation: Boolean = false,
    translateEnabled: Boolean = true,
    /** Providers to offer with their search state; empty hides the "Lyrics provider" row. */
    lyricsProviders: List<DesktopLyricsProviderRow> = emptyList(),
    onSelectLyricsProvider: ((String) -> Unit)? = null,
    /** Manual title+artist lookup across the enabled providers; null hides the search box. */
    onSearchLyrics: ((title: String, artist: String) -> Unit)? = null,
    /** The player's lyrics offset and its setter; a null setter hides the "Lyrics offset" row. */
    lyricsOffsetMs: Int = 0,
    onSetLyricsOffset: ((Int) -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    var page by remember { mutableStateOf(MenuPage.Rows) }
    val liked = likeStatus == LikeStatus.LIKE
    val disliked = likeStatus == LikeStatus.DISLIKE
    // A local file or a finished download has no YouTube identity behind it to rate, queue into a
    // playlist, fetch again, or share a link for.
    val isOffline = song.localUri != null
    val playerLayout = onSwitchLyricsQueue != null || onAudioOutput != null || onSetLyricsOffset != null
    val canRate = signedIn && !isOffline
    val canShare = !isOffline
    val albumId = song.albumId
    val artistId = song.artistId

    DesktopMenuSurface(
        onDismiss = onDismiss,
        wide = page == MenuPage.SongInfo || page == MenuPage.LyricsProvider,
    ) {
        when (page) {
            // One drawer for both: the manual search box on top, and under it every provider with
            // what its lookup turned up.
            MenuPage.LyricsProvider -> {
                DesktopMenuHeader(DesktopStrings["d_lyrics_provider", "Lyrics provider"]) { page = MenuPage.Rows }
                if (onSearchLyrics != null) {
                    DesktopLyricsSearchForm(
                        initialTitle = song.title,
                        initialArtist = song.artist,
                        onSearch = { title, artist -> onSearchLyrics(title, artist) },
                    )
                    DesktopMenuSeparator()
                }
                lyricsProviders.forEach { provider ->
                    val status = when {
                        provider.current -> DesktopStrings["d_found", "Found"]
                        provider.state == LyricsProviderState.FOUND -> DesktopStrings["d_found", "Found"]
                        provider.state == LyricsProviderState.NOT_FOUND -> DesktopStrings["d_not_found", "Not found"]
                        provider.state == LyricsProviderState.FETCHING -> DesktopStrings["d_searching", "Searching…"]
                        else -> ""
                    }
                    DesktopMenuRow(
                        icon = BitChordIcons.MusicNote,
                        label = provider.label,
                        value = status,
                        selected = provider.current,
                        // A provider the search already drew a blank on cannot be switched to; the
                        // current one is what is already showing.
                        enabled = !provider.current && provider.state != LyricsProviderState.NOT_FOUND,
                    ) { onSelectLyricsProvider?.invoke(provider.label) }
                }
            }

            // The lyric sheet's offset: two steppers and a reset, shifting every synced line
            // against the clock by a tenth of a second at a time.
            MenuPage.LyricsOffset -> {
                DesktopMenuHeader(DesktopStrings["d_lyrics_offset", "Lyrics offset"]) { page = MenuPage.Rows }
                DesktopLyricsOffsetControl(lyricsOffsetMs) { onSetLyricsOffset?.invoke(it) }
            }

            MenuPage.SleepTimer -> {
                DesktopMenuHeader(DesktopStrings["sleep_timer", "Sleep timer"]) { page = MenuPage.Rows }
                DesktopSleepTimer.presets.forEach { minutes ->
                    DesktopMenuRow(
                        icon = Icons.Rounded.Bedtime,
                        label = "$minutes minutes",
                        selected = sleepTimerMinutes == minutes && !sleepAfterTrack,
                    ) { onSleepTimer(minutes) }
                }
                DesktopMenuRow(
                    icon = Icons.Rounded.Bedtime,
                    label = DesktopStrings["d_end_of_this_track", "End of this track"],
                    selected = sleepAfterTrack,
                    onClick = onSleepAfterTrack,
                )
                if (sleepTimerMinutes != null || sleepAfterTrack) {
                    DesktopMenuSeparator()
                    DesktopMenuRow(Icons.Rounded.Bedtime, DesktopStrings["d_turn_off", "Turn off"]) { onSleepTimer(null) }
                }
            }

            MenuPage.SongInfo -> {
                DesktopMenuHeader(
                    title = DesktopStrings["song_info", "Song Info"],
                    subtitle = listOf(song.title, song.artist).filter { it.isNotBlank() }.joinToString(" · "),
                ) { page = MenuPage.Rows }
                DesktopSongInfoBody(song = song, onOpenAlbum = onOpenAlbum, onOpenArtist = onOpenArtist)
            }

            MenuPage.Rows -> {
                // Groups are drawn as they turn out to have something in them, and the separator
                // goes before a group, never after, so a menu whose last group is empty does not
                // end on a stray line.
                var drawnAny = false
                fun startsGroup(): Boolean = drawnAny.also { drawnAny = true }

                if (playerLayout) {
                    // Exact BitChord-PC TrackMenu (`variant="now-playing"`):
                    // QuickActions (Like, Dislike, Share) -> Version -> Add to playlist ->
                    // Radio / Play next / Add to queue / Download -> Open album / Open artist / Song Info ->
                    // Lyrics offset / Sleep timer / Audio output.
                    if (canRate || canShare) {
                        DesktopMenuTiles {
                            if (canRate) {
                                DesktopLikeTile(liked, onToggleLike)
                                DesktopMenuTile(
                                    icon = if (disliked) Icons.Rounded.ThumbDown else Icons.Rounded.ThumbDownOffAlt,
                                    label = DesktopStrings["dislike", "Dislike"],
                                    tint = if (disliked) DesktopKeyColor else null,
                                    onClick = onToggleDislike,
                                )
                            }
                            if (canShare) DesktopCopyLinkTile(onShare)
                        }
                        drawnAny = true
                    }
                    if (onRevertToOriginal != null || onUpgradeQuality != null) {
                        if (startsGroup()) DesktopMenuSeparator()
                        DesktopVersionRow(onRevertToOriginal, onUpgradeQuality)
                    }
                    if (!isOffline) {
                        if (startsGroup()) DesktopMenuSeparator()
                        DesktopMenuRow(
                            Icons.AutoMirrored.Rounded.PlaylistAdd,
                            DesktopStrings["add_to_playlist", "Add to playlist"],
                            onClick = onAddToPlaylist,
                        )
                    }
                    if (startsGroup()) DesktopMenuSeparator()
                    DesktopMenuRow(Icons.Rounded.Radio, DesktopStrings["start_radio", "Start radio"], onClick = onStartRadio)
                    DesktopMenuRow(Icons.AutoMirrored.Rounded.PlaylistPlay, DesktopStrings["play_next", "Play next"], onClick = onPlayNext)
                    DesktopMenuRow(Icons.AutoMirrored.Rounded.QueueMusic, DesktopStrings["add_to_queue", "Add to queue"], onClick = onAddToQueue)
                    when {
                        downloadInProgress -> DesktopMenuRow(
                            icon = BitChordIcons.Download,
                            label = DesktopStrings["cancel_download", "Cancel download"],
                            busy = true,
                            onClick = onDownload,
                        )
                        downloaded -> DesktopSavedRow(onRemoveDownload)
                        !isOffline -> DesktopMenuRow(
                            icon = BitChordIcons.Download,
                            label = DesktopStrings["download", "Download"],
                            onClick = onDownload,
                        )
                    }

                    if (startsGroup()) DesktopMenuSeparator()
                    DesktopGoToRows(song, albumId, artistId, onOpenAlbum, onOpenArtist) { page = MenuPage.SongInfo }

                    if (startsGroup()) DesktopMenuSeparator()
                    if (onSetLyricsOffset != null) {
                        DesktopMenuRow(
                            icon = Icons.Rounded.Tune,
                            label = DesktopStrings["d_lyrics_offset", "Lyrics offset"],
                            value = if (lyricsOffsetMs != 0) formatLyricsOffset(lyricsOffsetMs) else "",
                        ) { page = MenuPage.LyricsOffset }
                    }
                    DesktopMenuRow(
                        icon = Icons.Rounded.Bedtime,
                        label = DesktopStrings["sleep_timer", "Sleep timer"],
                        value = sleepTimerLabel(sleepTimerMinutes, sleepAfterTrack),
                    ) { page = MenuPage.SleepTimer }
                    onAudioOutput?.let {
                        DesktopMenuRow(Icons.Rounded.Headphones, DesktopStrings["audio_output", "Audio output"], onClick = it)
                    }
                } else {
                    // A list's menu leads with the rating, kept up after a tap so the new state
                    // shows in place, and the link.
                    if (canRate || canShare) {
                        DesktopMenuTiles {
                            if (canRate) {
                                DesktopLikeTile(liked, onToggleLike)
                                DesktopMenuTile(
                                    icon = if (disliked) Icons.Rounded.ThumbDown else Icons.Rounded.ThumbDownOffAlt,
                                    label = DesktopStrings["dislike", "Dislike"],
                                    tint = if (disliked) DesktopAccent else null,
                                    onClick = onToggleDislike,
                                )
                            }
                            if (canShare) DesktopCopyLinkTile(onShare)
                        }
                        drawnAny = true
                    }
                    if (onRevertToOriginal != null || onUpgradeQuality != null) {
                        if (startsGroup()) DesktopMenuSeparator()
                        DesktopVersionRow(onRevertToOriginal, onUpgradeQuality)
                    }
                    if (!isOffline) {
                        if (startsGroup()) DesktopMenuSeparator()
                        DesktopMenuRow(
                            Icons.AutoMirrored.Rounded.PlaylistAdd,
                            DesktopStrings["add_to_playlist", "Add to playlist"],
                            onClick = onAddToPlaylist,
                        )
                    }

                    // Where the track goes next, and what is kept of it. A saved copy is offered
                    // its own way out whatever the track is playing from, since a download being
                    // played is a local file; only starting one needs a YouTube identity.
                    if (startsGroup()) DesktopMenuSeparator()
                    DesktopMenuRow(Icons.Rounded.Radio, DesktopStrings["start_radio", "Start radio"], onClick = onStartRadio)
                    DesktopMenuRow(Icons.AutoMirrored.Rounded.PlaylistPlay, DesktopStrings["play_next", "Play next"], onClick = onPlayNext)
                    DesktopMenuRow(Icons.AutoMirrored.Rounded.QueueMusic, DesktopStrings["add_to_queue", "Add to queue"], onClick = onAddToQueue)
                    when {
                        downloadInProgress -> DesktopMenuRow(
                            icon = BitChordIcons.Download,
                            label = DesktopStrings["cancel_download", "Cancel download"],
                            busy = true,
                            onClick = onDownload,
                        )
                        downloaded -> DesktopSavedRow(onRemoveDownload)
                        !isOffline -> DesktopMenuRow(
                            icon = BitChordIcons.Download,
                            label = DesktopStrings["download", "Download"],
                            onClick = onDownload,
                        )
                    }

                    if (startsGroup()) DesktopMenuSeparator()
                    DesktopGoToRows(song, albumId, artistId, onOpenAlbum, onOpenArtist) { page = MenuPage.SongInfo }
                }
            }
        }
    }
}

/** The rating the tiles hold, filled and tinted once it is given. */
@Composable
private fun RowScope.DesktopLikeTile(liked: Boolean, onToggleLike: () -> Unit) {
    DesktopMenuTile(
        icon = if (liked) AppleIcons.StarFilled else AppleIcons.Star,
        label = if (liked) "Liked" else DesktopStrings["like", "Like"],
        tint = if (liked) DesktopKeyColor else null,
        onClick = onToggleLike,
    )
}

/**
 * Share on a computer is copying the track's link, so the tile says so; the window confirms it
 * with a notice once the link is on the clipboard.
 */
@Composable
private fun RowScope.DesktopCopyLinkTile(onShare: () -> Unit) {
    DesktopMenuTile(
        icon = Icons.Rounded.Link,
        label = DesktopStrings["listen_together_copy_link", "Copy link"],
        onClick = onShare,
    )
}

/**
 * The download as a tile: start, watch, cancel — in a glyph and a word. Once saved it only says
 * so; deleting the file is the row's job.
 */
@Composable
private fun RowScope.DesktopDownloadTile(
    downloaded: Boolean,
    inProgress: Boolean,
    isOffline: Boolean,
    onDownload: () -> Unit,
) {
    when {
        inProgress -> DesktopMenuTile(
            icon = BitChordIcons.Download,
            label = DesktopStrings["download_notification_title", "Downloading"],
            tint = DesktopAccent,
            busy = true,
            onClick = onDownload,
        )
        downloaded -> DesktopMenuTile(
            icon = Icons.Rounded.DownloadDone,
            label = DesktopStrings["downloaded", "Downloaded"],
            tint = DesktopAccent,
            onClick = {},
        )
        !isOffline -> DesktopMenuTile(
            icon = BitChordIcons.Download,
            label = DesktopStrings["download", "Download"],
            onClick = onDownload,
        )
    }
}

@Composable
private fun DesktopDislikeRow(disliked: Boolean, onToggleDislike: () -> Unit) {
    DesktopMenuRow(
        icon = if (disliked) Icons.Rounded.ThumbDown else Icons.Rounded.ThumbDownOffAlt,
        label = DesktopStrings["dislike", "Dislike"],
        tint = if (disliked) DesktopAccent else null,
        onClick = onToggleDislike,
    )
}

/** A saved copy, and the way to delete it. */
@Composable
private fun DesktopSavedRow(onRemoveDownload: () -> Unit) {
    DesktopMenuRow(
        icon = Icons.Rounded.DownloadDone,
        label = DesktopStrings["saved_to_downloads", "Saved to Downloads"],
        tint = DesktopAccent,
        value = DesktopStrings["delete", "Delete"],
        onClick = onRemoveDownload,
    )
}

/**
 * Which recording plays. The two are never both offered, and between them they are the whole of
 * the choice, which is why they share a group.
 */
@Composable
private fun DesktopVersionRow(onRevertToOriginal: (() -> Unit)?, onUpgradeQuality: (() -> Unit)?) {
    val action = onRevertToOriginal ?: onUpgradeQuality ?: return
    DesktopMenuRow(
        icon = if (onRevertToOriginal != null) Icons.AutoMirrored.Rounded.Undo else Icons.Rounded.HighQuality,
        label = if (onRevertToOriginal != null) {
            DesktopStrings["d_revert_to_original", "Revert to original"]
        } else {
            DesktopStrings["d_upgrade_quality", "Upgrade quality"]
        },
        onClick = action,
    )
}

/** "Open album" and "Open artist", each naming where it leads, then Song Info. */
@Composable
private fun DesktopGoToRows(
    song: Song,
    albumId: String?,
    artistId: String?,
    onOpenAlbum: ((String) -> Unit)?,
    onOpenArtist: ((String) -> Unit)?,
    onSongInfo: () -> Unit,
) {
    if (albumId != null && onOpenAlbum != null) {
        DesktopMenuRow(
            Icons.Rounded.Album,
            DesktopStrings["open_album", "Open album"],
            description = song.albumName,
        ) { onOpenAlbum(albumId) }
    }
    if (artistId != null && onOpenArtist != null) {
        DesktopMenuRow(
            Icons.Rounded.Person,
            DesktopStrings["open_artist", "Open artist"],
            description = song.artist.takeIf { it.isNotBlank() },
        ) { onOpenArtist(artistId) }
    }
    DesktopMenuRow(Icons.Rounded.Info, DesktopStrings["song_info", "Song Info"], onClick = onSongInfo)
}

private fun sleepTimerLabel(minutes: Int?, afterTrack: Boolean): String = when {
    afterTrack -> "End of track"
    minutes != null -> "$minutes min"
    else -> ""
}

/**
 * The "Search lyrics" submenu's body: a title and an artist field, prefilled
 * with the track's own credits, and the two ways out. A manual ask for when the
 * automatic lookup found nothing and the listener knows better than the tag —
 * a cover, a mislabelled upload, a feature the credits left off.
 */
@Composable
private fun DesktopLyricsSearchForm(
    initialTitle: String,
    initialArtist: String,
    onSearch: (title: String, artist: String) -> Unit,
) {
    var title by remember { mutableStateOf(initialTitle) }
    var artist by remember { mutableStateOf(initialArtist) }
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text(DesktopStrings["d_song_title", "Song title"]) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = artist,
            onValueChange = { artist = it },
            label = { Text(DesktopStrings["d_song_artists", "Song artists"]) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            TextButton(onClick = { onSearch(title.trim(), artist.trim()) }, enabled = title.isNotBlank()) {
                Text(DesktopStrings["d_search", "Search"])
            }
        }
    }
}

/**
 * The "Lyrics offset" submenu's body: two steppers either side of the current shift and, once it
 * is off zero, a reset. A tenth of a second at a time, within the same five-second range the
 * lyric sheet's own drawer uses, so a line landing a beat early or late can be nudged into place.
 */
@Composable
private fun DesktopLyricsOffsetControl(currentMs: Int, onChange: (Int) -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            DesktopOffsetStepper("−", enabled = currentMs > MIN_LYRICS_OFFSET_MS) {
                onChange(currentMs - LYRICS_OFFSET_STEP_MS)
            }
            Text(
                text = formatLyricsOffset(currentMs),
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.titleMedium,
                color = Ink,
            )
            DesktopOffsetStepper("+", enabled = currentMs < MAX_LYRICS_OFFSET_MS) {
                onChange(currentMs + LYRICS_OFFSET_STEP_MS)
            }
        }
        if (currentMs != 0) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                TextButton(onClick = { onChange(0) }) {
                    Text(DesktopStrings["d_reset", "Reset"])
                }
            }
        }
    }
}

/** One round −/+ button of the offset control, dimmed once the range is reached. */
@Composable
private fun DesktopOffsetStepper(label: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(Ink.copy(alpha = if (enabled) 0.08f else 0.03f))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleLarge,
            color = if (enabled) Ink else DesktopSecondary,
        )
    }
}

private fun formatLyricsOffset(offsetMs: Int): String =
    String.format(Locale.getDefault(), "%+.1f s", offsetMs / 1_000f)

/** The offset's step and its five-second range either way, matching the lyric sheet's drawer. */
private const val LYRICS_OFFSET_STEP_MS = 100
private const val MIN_LYRICS_OFFSET_MS = -5_000
private const val MAX_LYRICS_OFFSET_MS = 5_000

/** BitChord-PC's Menu.tsx surface (`rounded-[16px] w-[252px] p-[6px]`) with spring morph reveal. */
private val MenuShape = RoundedCornerShape(16.dp)

private val MENU_WIDTH = 252.dp
private val MENU_PAGE_WIDTH = 320.dp

@Composable
private fun DesktopMenuSurface(onDismiss: () -> Unit, wide: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    val positionProvider = remember { DesktopMenuPosition() }
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }
    val scale by animateFloatAsState(
        targetValue = if (entered) 1f else 0.84f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 440f),
        label = "menuSpringScale",
    )
    val alpha by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = tween(150),
        label = "menuAlpha",
    )
    Popup(
        popupPositionProvider = positionProvider,
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = false),
    ) {
        PopupOutsideClickDismiss(onDismiss)
        Column(
            Modifier
                .trackPopupInsidePress()
                .width(if (wide) MENU_PAGE_WIDTH else MENU_WIDTH)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    this.alpha = alpha
                    transformOrigin = positionProvider.origin
                }
                .shadow(24.dp, MenuShape)
                .clip(MenuShape)
                .desktopPlayerGlass(MenuShape, showBorder = false)
                .desktopPopupBorder(MenuShape)
                .padding(6.dp)
                .heightIn(max = 560.dp)
                .verticalScroll(rememberScrollState()),
            content = content,
        )
    }
}

/** Where a menu hangs relative to the button that opened it, keeping a clean gap and origin. */
private class DesktopMenuPosition : PopupPositionProvider {

    private var above: Boolean? = null
    var origin by mutableStateOf(TransformOrigin(0.5f, 0f))

    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        val margin = MENU_MARGIN
        // Give upward menus (such as those from the floating MiniPlayer) a generous 28px clearance.
        val below = anchorBounds.bottom + 12
        val above = anchorBounds.top - popupContentSize.height - 28
        val fitsBelow = below + popupContentSize.height + margin <= windowSize.height
        val fitsAbove = above >= margin
        val placeAbove = this.above ?: (!fitsBelow && fitsAbove)
        if (this.above == null) this.above = placeAbove
        val rawY = when {
            placeAbove && fitsAbove -> above
            fitsBelow -> below
            else -> margin
        }
        val clampedY = rawY.coerceIn(
            margin,
            (windowSize.height - popupContentSize.height - margin).coerceAtLeast(margin),
        )
        // Popups opened from the right half of the window (e.g. MiniPlayer actions or row ... buttons)
        // extend leftward from the anchor's right edge rather than spilling right.
        val openLeft = anchorBounds.center.x > windowSize.width / 2 ||
            anchorBounds.left + popupContentSize.width + margin > windowSize.width
        val rawX = if (openLeft) anchorBounds.right - popupContentSize.width else anchorBounds.left
        val clampedX = rawX.coerceIn(
            margin,
            (windowSize.width - popupContentSize.width - margin).coerceAtLeast(margin),
        )
        val originX = ((anchorBounds.center.x - clampedX).toFloat() / popupContentSize.width.coerceAtLeast(1))
            .coerceIn(0f, 1f)
        val originY = if (placeAbove) 1f else 0f
        origin = TransformOrigin(originX, originY)
        return IntOffset(clampedX, clampedY)
    }
}

/** Air kept between a menu and the window's edges. */
private const val MENU_MARGIN = FLOATING_PANEL_GAP_PX

/** A page's title, the way back out of it, and under it what it is about. */
@Composable
private fun DesktopMenuHeader(title: String, subtitle: String = "", onBack: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onBack)
            .heightIn(min = 44.dp)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.AutoMirrored.Rounded.ArrowBack, DesktopStrings["back", "Back"], tint = DesktopSecondary, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = Ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle.isNotBlank()) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = DesktopSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
    DesktopMenuSeparator()
}

/** The break between groups: a hairline inset from the panel's edges, with air either side. */
@Composable
private fun DesktopMenuSeparator() {
    Box(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 5.dp).height(0.5.dp).background(DesktopCardEdge))
}

@Composable
private fun DesktopMenuTiles(content: @Composable RowScope.() -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(58.dp).padding(horizontal = 2.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        content = content,
    )
}

@Composable
private fun RowScope.DesktopMenuTile(
    icon: ImageVector,
    label: String,
    tint: Color? = null,
    busy: Boolean = false,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    Column(
        Modifier
            .weight(1f)
            .fillMaxHeight()
            .clip(RoundedCornerShape(10.dp))
            .background(if (hovered) DesktopRowHover else Color.Transparent)
            .hoverable(interaction)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        if (busy) {
            CircularProgressIndicator(Modifier.size(20.dp), color = tint ?: Ink, strokeWidth = 2.dp)
        } else {
            Icon(icon, null, tint = tint ?: Ink, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.height(4.dp))
        Text(
            label,
            color = tint ?: Ink,
            fontSize = 11.sp,
            lineHeight = 14.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * One line of the menu: the glyph leading in a fixed column, so the labels line up whether a row
 * has one or not, then the label with an optional dimmer line under it, and an optional value at
 * the far end.
 */
@Composable
private fun DesktopMenuRow(
    icon: ImageVector,
    label: String,
    tint: Color? = null,
    description: String? = null,
    value: String = "",
    selected: Boolean = false,
    enabled: Boolean = true,
    busy: Boolean = false,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val ink = if (enabled) Ink else Ink.copy(alpha = 0.4f)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(9.dp))
            .background(if (hovered && enabled) DesktopRowHover else Color.Transparent)
            .hoverable(interaction, enabled = enabled)
            .clickable(enabled = enabled, interactionSource = interaction, indication = null, onClick = onClick)
            .heightIn(min = 30.dp)
            .padding(horizontal = 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(20.dp), contentAlignment = Alignment.Center) {
            if (busy) {
                CircularProgressIndicator(Modifier.size(16.dp), color = DesktopKeyColor, strokeWidth = 2.dp)
            } else {
                Icon(icon, null, tint = tint ?: if (enabled) DesktopSecondary else ink, modifier = Modifier.size(17.dp))
            }
        }
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                label,
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp, lineHeight = 16.sp),
                color = tint ?: ink,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (!description.isNullOrBlank()) {
                Text(
                    description,
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    color = DesktopSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (value.isNotBlank()) {
            Spacer(Modifier.width(8.dp))
            Text(value, fontSize = 12.sp, color = DesktopSecondary, maxLines = 1)
        }
        if (selected) {
            Spacer(Modifier.width(6.dp))
            Icon(BitChordIcons.Check, null, tint = DesktopKeyColor, modifier = Modifier.size(14.dp))
        }
    }
}

/**
 * Song Info as a page of the menu: the album, the artist, the numbers and every credit, with
 * stand-ins where a value is still loading so the page does not grow under the pointer when they
 * land, and a retry in place of the error when the lookup failed. The artist and the album are
 * links to their pages.
 */
@Composable
private fun DesktopSongInfoBody(
    song: Song,
    onOpenAlbum: ((String) -> Unit)?,
    onOpenArtist: ((String) -> Unit)?,
) {
    var retry by remember(song.videoId) { mutableIntStateOf(0) }
    val info by produceState<SongInfo?>(null, song, retry) {
        value = null
        value = SongInfoRepository.load(song)
    }
    val unavailable = DesktopStrings["song_info_unavailable", "Not available"]
    val loaded = info
    Column(Modifier.fillMaxWidth()) {
        if (song.artist.isNotBlank()) {
            DesktopSongInfoRow(
                label = DesktopStrings["song_info_artist", "Artist"],
                value = song.artist,
                skeletonWidth = SKELETON_WIDTHS[0],
                onClick = song.artistId?.let { id -> onOpenArtist?.let { open -> { open(id) } } },
            )
        }
        DesktopSongInfoRow(
            label = DesktopStrings["song_info_album", "Album"],
            value = (loaded?.album ?: song.albumName) ?: unavailable.takeIf { loaded != null },
            skeletonWidth = SKELETON_WIDTHS[1],
            onClick = song.albumId?.let { id -> onOpenAlbum?.let { open -> { open(id) } } },
        )
        listOf(
            DesktopStrings["song_info_release_date", "Release date"] to (loaded?.releaseDate ?: loaded?.releaseYear),
            DesktopStrings["song_info_views", "Plays / views"] to loaded?.views?.let(::compactCount),
            DesktopStrings["song_info_likes", "Likes"] to loaded?.likes,
            DesktopStrings["song_info_comments", "Comments"] to loaded?.comments,
        ).forEachIndexed { index, (label, value) ->
            DesktopSongInfoRow(
                label = label,
                value = value ?: unavailable.takeIf { loaded != null },
                skeletonWidth = SKELETON_WIDTHS[(index + 2) % SKELETON_WIDTHS.size],
            )
        }
        if (loaded == null) {
            // The usual "Performed by" and "Written by".
            repeat(2) { index -> DesktopSongInfoCreditSkeleton(index) }
        }
        loaded?.credits?.forEach { credit ->
            DesktopMenuSeparator()
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp)) {
                Text(credit.role, fontSize = 12.sp, lineHeight = 16.sp, color = DesktopSecondary)
                Text(credit.text, fontSize = 14.sp, lineHeight = 19.sp, color = Ink, modifier = Modifier.padding(top = 2.dp))
            }
        }
        if (loaded?.failed == true) {
            DesktopMenuSeparator()
            DesktopMenuRow(
                icon = Icons.Rounded.Refresh,
                label = DesktopStrings["song_info_retry", "Retry"],
            ) { retry++ }
        }
    }
}

/** Widths for the stand-ins, ragged so they read as text. */
private val SKELETON_WIDTHS = listOf(72.dp, 96.dp, 52.dp, 44.dp, 40.dp)

/** Label on the left, value on the right; a shimmering bar stands in for a value still loading. */
@Composable
private fun DesktopSongInfoRow(label: String, value: String?, skeletonWidth: Dp, onClick: (() -> Unit)? = null) {
    val link = onClick != null && value != null
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp)
            .clip(RoundedCornerShape(14.dp))
            .then(if (link) Modifier.clickable(onClick = onClick!!) else Modifier)
            .heightIn(min = 38.dp)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, fontSize = 14.sp, color = DesktopSecondary)
        Spacer(Modifier.width(12.dp))
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
            if (value == null) {
                ShimmerBox(Modifier.width(skeletonWidth).height(14.dp), RoundedCornerShape(4.dp))
            } else {
                Text(
                    value,
                    fontSize = 14.sp,
                    color = if (link) DesktopAccent else Ink,
                    textAlign = TextAlign.End,
                    textDecoration = if (link) TextDecoration.Underline else null,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (link) {
            Spacer(Modifier.width(4.dp))
            Icon(BitChordIcons.ChevronRight, null, tint = DesktopAccent, modifier = Modifier.size(13.dp))
        }
    }
}

/** A credit still loading: its role and a line of names, at the real row's height. */
@Composable
private fun DesktopSongInfoCreditSkeleton(index: Int) {
    DesktopMenuSeparator()
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp)) {
        ShimmerBox(Modifier.padding(vertical = 3.dp).width(if (index == 0) 92.dp else 76.dp).height(11.dp), RoundedCornerShape(4.dp))
        ShimmerBox(
            Modifier.padding(top = 2.dp, bottom = 3.dp).fillMaxWidth(if (index == 0) 0.42f else 0.7f).height(14.dp),
            RoundedCornerShape(4.dp),
        )
    }
}

/** The "…" the menu hangs off, sized and tinted to sit beside the player's heart. */
@Composable
internal fun DesktopMoreButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    Box(
        modifier
            .size(34.dp)
            .clip(RoundedCornerShape(17.dp))
            .background(if (hovered) Ink.copy(alpha = 0.12f) else Color.Transparent)
            .hoverable(interaction)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        // Three dots drawn rather than taken from the icon set.
        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            repeat(3) {
                Box(
                    Modifier
                        .size(3.5.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(Ink.copy(alpha = 0.75f)),
                )
            }
        }
    }
}
