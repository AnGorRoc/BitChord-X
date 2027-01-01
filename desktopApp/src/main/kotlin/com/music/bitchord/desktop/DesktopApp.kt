package com.music.bitchord.desktop

import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import com.music.bitchord.ui.icons.AppleIcons
import com.music.bitchord.ui.icons.ApplePlayPauseMorphIcon
import com.music.bitchord.ui.icons.AppleVolumeIcon
import com.music.bitchord.ui.icons.BitChordLogoMark
import com.music.bitchord.ui.icons.BitChordWordmark
import com.music.bitchord.ui.icons.LocalArtistIconColor
import com.music.bitchord.ui.icons.LucideIcons
import com.music.bitchord.ui.components.LocalShelfRowChrome
import com.music.bitchord.ui.components.ShelfRowChrome
import com.music.bitchord.ui.components.ShelfRow
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.pointer.isBackPressed
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.mutableStateListOf
import com.music.bitchord.ui.components.PAGE_GUTTER
import com.music.bitchord.ui.components.SourceQualityBadge
import com.music.bitchord.ui.components.sourceQualityBadge
import com.music.bitchord.ui.components.contextClick
import com.music.bitchord.ui.components.trackColumnWidth
import com.music.bitchord.ui.replay.ReplayCreditCard
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import com.music.bitchord.data.search.LyricLift
import com.music.bitchord.data.YtMusicRepository
import com.music.bitchord.data.model.EntityType
import com.music.bitchord.data.model.SearchHistoryEntity
import com.music.bitchord.ui.LocalPullToRefreshEnabled
import com.music.bitchord.ui.screens.ExploreScreen
import com.music.bitchord.ui.screens.HomeScreen
import com.music.bitchord.ui.screens.CompactTrackRow
import com.music.bitchord.ui.screens.LibraryGridPage
import com.music.bitchord.ui.screens.LibraryLink
import com.music.bitchord.ui.screens.LibraryScreen
import com.music.bitchord.ui.screens.MoodGenrePlaylistsScreen
import com.music.bitchord.ui.screens.SearchScreen
import com.music.bitchord.ui.screens.SettingsQuery
import com.music.bitchord.data.NerdStats
import com.music.bitchord.data.LocalGroup
import com.music.bitchord.data.LocalGroups
import com.music.bitchord.data.matchesSearch
import com.music.bitchord.data.sortedForAlbum
import com.music.bitchord.data.artwork.ArtworkFileDownload
import com.music.bitchord.download.DOWNLOAD_PLAYLIST_PREFIX
import com.music.bitchord.download.DownloadTarget
import com.music.bitchord.download.downloadPageIdFor
import com.music.bitchord.data.AppleCatalogue
import androidx.compose.ui.layout.boundsInWindow
import com.music.bitchord.data.canvas.AppleArtistArt
import com.music.bitchord.data.canvas.AppleArtistArtRepository
import com.music.bitchord.data.canvas.CanvasArtwork
import com.music.bitchord.data.canvas.CanvasSource
import com.music.bitchord.data.TopPicks
import com.music.bitchord.data.model.ArtistRef
import com.music.bitchord.data.model.TopPick
import com.music.bitchord.data.model.TopPickKind
import com.music.bitchord.data.model.TopPickMood
import com.music.bitchord.data.spotify.ExportState
import com.music.bitchord.playback.AutoplayRefill
import com.music.bitchord.playback.ContextQueueResult
import com.music.bitchord.playback.MusicLinkParser
import com.music.bitchord.playback.ParsedMusicLink
import com.music.bitchord.playback.PlaybackPosition
import com.music.bitchord.playback.QueueSource
import com.music.bitchord.playback.QueueTimeline
import com.music.bitchord.playback.QueueTimeline.asQueueEntry
import com.music.bitchord.playback.RecentlyHeard
import com.music.bitchord.playback.QueueBuilder
import com.music.bitchord.playback.upcomingAutoplayCopies
import com.music.bitchord.playback.SharedLinkOutcome
import com.music.bitchord.playback.SharedLinkResolver
import com.music.bitchord.sharedui.resources.vazirmatn_regular
import java.time.LocalDateTime
import com.music.bitchord.data.listentogether.partyQueueIndexOf
import com.music.bitchord.data.listentogether.partyUpcomingAfter
import com.music.bitchord.ui.LyricsProviderState
import com.music.bitchord.data.lyrics.LyricsSource
import com.music.bitchord.ui.player.CanvasArtworkPlayer
import com.music.bitchord.ui.player.CanvasContentMode
import com.music.bitchord.ui.player.LyricsSidePanel
import com.music.bitchord.ui.player.NowPlayingScreen
import com.music.bitchord.ui.player.PlayerPanel
import com.music.bitchord.ui.player.QueueSidePanel
import com.music.bitchord.ui.player.PlayerBack
import com.music.bitchord.ui.player.RepeatModes
import com.music.bitchord.ui.player.rememberMixPulse
import androidx.compose.runtime.SideEffect
import com.music.bitchord.data.model.QueueTier
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import com.music.bitchord.ui.components.ExplicitBadge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Feedback
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Tab
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import com.music.bitchord.ui.theme.DesktopUiTheme
import com.music.bitchord.ui.theme.LocalDesktopDark
import androidx.compose.runtime.ReadOnlyComposable
import com.music.bitchord.ui.theme.Ink
import com.music.bitchord.ui.theme.InkInverse
import com.music.bitchord.ui.theme.InkGround
import com.music.bitchord.ui.theme.LocalDesktopTheme
import com.music.bitchord.ui.theme.DesktopThemeColors
import com.music.bitchord.ui.theme.ColorThemes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Search
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import bitchord.desktopapp.generated.resources.Res
import bitchord.desktopapp.generated.resources.logo
import bitchord.desktopapp.generated.resources.logo_mark
import bitchord.desktopapp.generated.resources.sf_pro_display_bold
import bitchord.desktopapp.generated.resources.sf_pro_display_heavy
import bitchord.desktopapp.generated.resources.sf_pro_display_medium
import bitchord.desktopapp.generated.resources.sf_pro_display_regular
import bitchord.desktopapp.generated.resources.sf_pro_display_semibold
import com.music.bitchord.data.model.ArtistPage
import com.music.bitchord.data.model.BrowseItem
import com.music.bitchord.data.model.BrowseType
import com.music.bitchord.data.model.albumNeedsArtistShelves
import com.music.bitchord.data.model.albumShelvesFromArtist
import com.music.bitchord.data.model.HomeShelf
import com.music.bitchord.data.model.LibraryPage
import com.music.bitchord.data.model.LikeStatus
import com.music.bitchord.data.model.MoodGenre
import com.music.bitchord.data.model.MoodGenreSection
import com.music.bitchord.data.model.PLAYER_ART_PX
import com.music.bitchord.data.model.PlaylistPrivacy
import com.music.bitchord.data.model.ROW_ART_PX
import com.music.bitchord.data.model.SearchFilter
import com.music.bitchord.data.model.SearchResult
import com.music.bitchord.data.model.ShelfItem
import com.music.bitchord.data.model.PlaybackSourceType
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.model.SubscriptionState
import com.music.bitchord.data.model.UiState
import com.music.bitchord.data.model.durationMillis
import com.music.bitchord.data.model.isMatchMissing
import com.music.bitchord.data.model.isMatchPending
import com.music.bitchord.data.model.isSameTrackAs
import com.music.bitchord.data.model.playingRowMatcher
import com.music.bitchord.data.model.isUnresolvedSpotify
import com.music.bitchord.data.spotify.SPOTIFY_PAGE_PREFIX
import com.music.bitchord.data.BrowsePrefetcher
import com.music.bitchord.data.spotify.SpotifyLibrary
import com.music.bitchord.sharedui.resources.Res as SharedRes
import com.music.bitchord.sharedui.resources.spotify_logo
import com.music.bitchord.sharedui.resources.ic_player_next
import com.music.bitchord.sharedui.resources.ic_player_pause
import com.music.bitchord.sharedui.resources.ic_player_play
import com.music.bitchord.data.model.withoutRepeatsOf
import com.music.bitchord.data.settings.AutomixPerformanceMode
import com.music.bitchord.data.settings.TrackAnalysisState
import com.music.bitchord.ui.icons.BitChordIcons
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource
import java.util.UUID
import kotlin.math.roundToInt
import kotlin.system.exitProcess
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.jetbrains.compose.resources.Font as composeFont
import org.jetbrains.compose.resources.painterResource

/**
 * The margin every page keeps from the window's edge.
 *
 * Desktop-only pages share Library's edge inset so switching destinations does not move the page
 * content sideways.
 */
internal val DesktopPageGutter = PAGE_GUTTER

// Each colour below has a dark and a light value, picked by DesktopUiTheme as the
// theme setting says; the light ones are the phone's light theme. A colour theme in force
// (LocalDesktopTheme) stands in for both: its half for the mode on screen.
internal val DesktopBackground: Color @Composable @ReadOnlyComposable get() =
    LocalDesktopTheme.current?.background ?: if (LocalDesktopDark.current) Color(0xFF1F1F1F) else Color(0xFFFFFFFF)
internal val DesktopSurface: Color @Composable @ReadOnlyComposable get() =
    LocalDesktopTheme.current?.surface ?: if (LocalDesktopDark.current) Color(0xFF262628) else Color(0xFFF5F5F7)
private val DesktopSurfaceRaised: Color @Composable @ReadOnlyComposable get() =
    LocalDesktopTheme.current?.raised ?: if (LocalDesktopDark.current) Color(0xFF2B2B2B) else Color(0xFFF2F2F2)
internal val DesktopGlass: Color @Composable @ReadOnlyComposable get() =
    LocalDesktopTheme.current?.glass(if (LocalDesktopDark.current) 0.6f else 0.55f)
        ?: if (LocalDesktopDark.current) Color(0x99262628) else Color(0x8CF5F5F7)
internal val DesktopGlassStrong: Color @Composable @ReadOnlyComposable get() =
    LocalDesktopTheme.current?.let { it.surface.copy(alpha = if (LocalDesktopDark.current) 0.8f else 0.9f) }
        ?: if (LocalDesktopDark.current) Color(0xCC18181C) else Color(0xE6FFFFFF)

/** The floating bars in the narrow layout. */
private val DesktopBarGlass: Color @Composable @ReadOnlyComposable get() =
    LocalDesktopTheme.current?.glass(0.6f) ?: if (LocalDesktopDark.current) Color(0x99262628) else Color(0xCCF5F5F5)

/** The backdrop the floating bars blur. */
internal val LocalDesktopHaze = staticCompositionLocalOf<HazeState?> { null }

/** The full player's own blur source (its blurred cover and lyrics); panels opened from it blur that, not the page. */
internal val DesktopPlayerHaze = HazeState()

/** How much a page's scrollable should keep clear of the floating bars. */
private val LocalDesktopBottomInset = staticCompositionLocalOf { 0.dp }

internal val DesktopAccent: Color @Composable @ReadOnlyComposable get() = LocalDesktopTheme.current?.accent ?: Ink

/** Signature Apple Music key color when on the Original theme, or the active custom theme's accent. */
internal val DesktopKeyColor: Color @Composable @ReadOnlyComposable get() =
    LocalDesktopTheme.current?.accent ?: if (LocalDesktopDark.current) Color(0xFFFA586A) else Color(0xFFD60017)

/** Deleting, signing out, and anything that failed — the one place a colour survives, as on Android. */
internal val DesktopDestructive = Color(0xFFFF453A)

/** A chip the way Android draws a chosen segment: solid white with black on it, or nothing at all. */
@Composable
internal fun desktopChipColors() = FilterChipDefaults.filterChipColors(
    containerColor = Color.Transparent,
    labelColor = DesktopSecondary,
    selectedContainerColor = DesktopAccent,
    selectedLabelColor = InkInverse,
)

/** Apple/Electron iOS-style green toggle colors (`#30D158` dark / `#34C759` light). */
@Composable
internal fun desktopSwitchColors(): androidx.compose.material3.SwitchColors {
    val dark = LocalDesktopDark.current
    val green = if (dark) Color(0xFF30D158) else Color(0xFF34C759)
    return SwitchDefaults.colors(
        checkedTrackColor = green,
        checkedThumbColor = Color.White,
        checkedBorderColor = Color.Transparent,
        uncheckedTrackColor = Ink.copy(alpha = 0.16f),
        uncheckedThumbColor = Color.White,
        uncheckedBorderColor = Color.Transparent,
    )
}

/**
 * Compact 38x22dp pill switch matching Electron `settingsStyles.ts` (`h-[22px] w-[38px]`,
 * `18px` white thumb, `#30D158`/`#34C759` green track when checked).
 */
@Composable
internal fun DesktopSettingsSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val dark = LocalDesktopDark.current
    val trackColor by androidx.compose.animation.animateColorAsState(
        targetValue = if (checked) {
            if (dark) Color(0xFF30D158) else Color(0xFF34C759)
        } else {
            Ink.copy(alpha = 0.16f)
        },
        animationSpec = tween(durationMillis = 160),
    )
    val thumbOffset by androidx.compose.animation.core.animateDpAsState(
        targetValue = if (checked) 16.dp else 0.dp,
        animationSpec = tween(durationMillis = 160),
    )
    Box(
        modifier = modifier
            .size(width = 38.dp, height = 22.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(trackColor)
            .clickable { onCheckedChange(!checked) }
            .padding(2.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            Modifier
                .offset(x = thumbOffset)
                .size(18.dp)
                .shadow(2.dp, CircleShape, ambientColor = Color.Black.copy(alpha = 0.30f), spotColor = Color.Black.copy(alpha = 0.30f))
                .clip(CircleShape)
                .background(Color.White),
        )
    }
}
internal val DesktopSecondary: Color @Composable @ReadOnlyComposable get() =
    LocalDesktopTheme.current?.secondary
        ?: LocalDesktopPageTint.current?.secondaryText
        ?: if (LocalDesktopDark.current) Color(0xA3FFFFFF) else Color(0x99000000)
internal val DesktopDivider: Color @Composable @ReadOnlyComposable get() =
    LocalDesktopTheme.current?.divider
        ?: LocalDesktopPageTint.current?.divider
        ?: if (LocalDesktopDark.current) Color(0x1AFFFFFF) else Color(0x1A000000)
private const val STATS_SAMPLE_MS = 5_000L

/** How often the playhead is offered to the history tracker. */
private const val HISTORY_SAMPLE_MS = 5_000L

/** How long the search field is left alone before its typeahead is asked for. */
private const val SUGGESTION_DEBOUNCE_MS = 220L

/** How many tracks a station is built with when one is started explicitly. */
/** A search costs more than a completion, so the live rows wait for a longer pause. */
private const val TYPEAHEAD_MEDIA_DEBOUNCE_MS = 400L

/** How many playable rows the dropdown shows, matching Android's own limit. */
private const val TYPEAHEAD_MEDIA_LIMIT = 8

private const val INITIAL_RADIO_TRACKS = 24

/** How many of a search's first results get their artist page fetched ahead of a click. */
private const val SEARCH_ARTIST_PREFETCH_LIMIT = 7

/** An artist's top songs, capped so the release shelves are not buried. */
private const val MAX_ARTIST_SONGS = 20
private const val ARTIST_SONGS_PER_COLUMN = 4

/** The artist photograph's height. */
private val ARTIST_BANNER_HEIGHT = 340.dp

/** The library shelf the account's own playlists arrive on, and the one edits are spliced into. */
private const val PLAYLISTS_SHELF = "Playlists"
private const val STATS_MAX_DELTA_MS = 15_000L
private const val SCROBBLE_THRESHOLD_MS = 180_000L

/** Used for tracking restart of the current song when previous button is pressed. */
private const val BACK_RESTARTS_AFTER_MS = 10_000L

/** How long a manual skip takes to blend into the next track when Automix on skip is on. */
private const val SKIP_MIX_ON_SKIP_SECONDS = 15

/** How long the supplier waits for the server to echo an AutoPlay queue addition. */
private const val PARTY_AUTOPLAY_ECHO_TIMEOUT_MS = 5_000L

/** The phone's scheme, dark or light as [DesktopUiTheme] says, which the shared pages are drawn against. */
@Composable
internal fun desktopColorScheme() = LocalDesktopTheme.current?.scheme
    ?: if (LocalDesktopDark.current) desktopDarkScheme() else desktopLightScheme()

/** The player's own scheme: always dark, as it is drawn over the artwork. */
internal fun desktopDarkScheme() = darkColorScheme(
    primary = Color.White,
    // Black on the accent, now that the accent is white.
    onPrimary = Color.Black,
    primaryContainer = Color.White.copy(alpha = 0.16f),
    onPrimaryContainer = Color.White,
    background = Color(0xFF1F1F1F),
    onBackground = Color.White,
    surface = Color(0xFF262628),
    onSurface = Color.White,
    surfaceVariant = Color(0xFF2B2B2B),
    onSurfaceVariant = Color(0xFF8E8E93),
    outline = Color(0xFF38383A),
    outlineVariant = Color(0xFF38383A),
    surfaceTint = Color.White,
)

@Composable
private fun desktopLightScheme() = lightColorScheme(
    primary = DesktopAccent,
    onPrimary = InkInverse,
    primaryContainer = Ink.copy(alpha = 0.08f),
    onPrimaryContainer = Ink,
    background = DesktopBackground,
    onBackground = Ink,
    surface = DesktopSurface,
    onSurface = Ink,
    surfaceVariant = DesktopSurfaceRaised,
    onSurfaceVariant = DesktopSecondary,
    outline = DesktopDivider,
    outlineVariant = DesktopDivider,
    surfaceTint = DesktopAccent,
)

@Composable
internal fun desktopTypography(): Typography {
    val selectedFont by DesktopAppearanceSettings.appFont.collectAsState()
    val fontFamily = when (selectedFont) {
        DesktopAppFont.SF_PRO -> FontFamily(
            composeFont(Res.font.sf_pro_display_regular, FontWeight.W400),
            composeFont(Res.font.sf_pro_display_medium, FontWeight.W500),
            composeFont(Res.font.sf_pro_display_semibold, FontWeight.W600),
            composeFont(Res.font.sf_pro_display_bold, FontWeight.W700),
            composeFont(Res.font.sf_pro_display_heavy, FontWeight.W800),
        )
        DesktopAppFont.VAZIRMATN -> FontFamily(
            composeFont(SharedRes.font.vazirmatn_regular, FontWeight.W400),
            composeFont(SharedRes.font.vazirmatn_regular, FontWeight.W500),
            composeFont(SharedRes.font.vazirmatn_regular, FontWeight.W600),
            composeFont(SharedRes.font.vazirmatn_regular, FontWeight.W700),
            composeFont(SharedRes.font.vazirmatn_regular, FontWeight.W800),
        )
    }
    val defaults = Typography()
    return defaults.copy(
        displayLarge = defaults.displayLarge.copy(fontFamily = fontFamily, fontWeight = FontWeight.W800, fontSize = 34.sp, letterSpacing = (-0.8).sp),
        displayMedium = defaults.displayMedium.copy(fontFamily = fontFamily),
        displaySmall = defaults.displaySmall.copy(fontFamily = fontFamily),
        headlineLarge = defaults.headlineLarge.copy(fontFamily = fontFamily, fontWeight = FontWeight.W800, fontSize = 30.sp, letterSpacing = (-0.7).sp),
        headlineMedium = defaults.headlineMedium.copy(fontFamily = fontFamily, fontWeight = FontWeight.W700, fontSize = 22.sp, letterSpacing = (-0.4).sp),
        headlineSmall = defaults.headlineSmall.copy(fontFamily = fontFamily),
        titleLarge = defaults.titleLarge.copy(fontFamily = fontFamily, fontWeight = FontWeight.W700, fontSize = 20.sp, letterSpacing = (-0.3).sp),
        titleMedium = defaults.titleMedium.copy(fontFamily = fontFamily, fontWeight = FontWeight.W600, fontSize = 16.sp, letterSpacing = (-0.2).sp),
        titleSmall = defaults.titleSmall.copy(fontFamily = fontFamily),
        bodyLarge = defaults.bodyLarge.copy(fontFamily = fontFamily, fontWeight = FontWeight.W400, fontSize = 16.sp),
        bodyMedium = defaults.bodyMedium.copy(fontFamily = fontFamily, fontWeight = FontWeight.W400, fontSize = 14.sp),
        bodySmall = defaults.bodySmall.copy(fontFamily = fontFamily),
        labelLarge = defaults.labelLarge.copy(fontFamily = fontFamily),
        labelMedium = defaults.labelMedium.copy(fontFamily = fontFamily, fontWeight = FontWeight.W600, fontSize = 12.sp),
        labelSmall = defaults.labelSmall.copy(fontFamily = fontFamily, fontWeight = FontWeight.W600, fontSize = 11.sp),
    )
}

private enum class DesktopDestination(val id: String, val label: String) {
    LISTEN_NOW("listen-now", "Home"),
    EXPLORE("explore", "New"),
    LIBRARY("library", "Library"),
    SEARCH("search", "Search"),
    HISTORY("history", "History"),
    DOWNLOADS("downloads", "Downloads"),
    LOCAL_MUSIC("local-music", "Local Music"),
    WEBDAV("webdav", "WebDAV"),
    SMB("smb", "SMB"),
    SETTINGS("settings", "Settings"),
}

internal enum class DesktopRepeatMode {
    OFF,
    ALL,
    ONE,
    ;

    fun next(): DesktopRepeatMode = when (this) {
        OFF -> ALL
        ALL -> ONE
        ONE -> OFF
    }

    fun label(): String = when (this) {
        OFF -> "Off"
        ALL -> "All"
        ONE -> "One"
    }
}

@Composable
fun BitChordDesktopApp() {
    val scope = rememberCoroutineScope()
    // Filled once the audio engine exists. Local playback helpers use this single hook so every
    // transport and queue gesture reaches Listen Together without duplicating protocol logic.
    val partySyncHolder = remember { arrayOfNulls<DesktopPartySync>(1) }
    // Another of the person's devices as the speaker; set once the window has its engine.
    val deviceLinkHolder = remember { arrayOfNulls<DesktopDeviceLink>(1) }
    val partyState by DesktopListenTogether.state.collectAsState()
    var personalQueueStash by remember { mutableStateOf<DesktopQueue?>(null) }
    var personalPositionStash by remember { mutableStateOf(0L) }
    var personalPlayingStash by remember { mutableStateOf(false) }
    val persistence = remember { DesktopPersistence() }
    var availableUpdate by remember { mutableStateOf<DesktopUpdateChecker.UpdateInfo?>(null) }
    LaunchedEffect(Unit) { availableUpdate = DesktopUpdateChecker.check() }
    availableUpdate?.let { update ->
        DesktopAlertDialog(
            onDismissRequest = { availableUpdate = null },
            title = { Text(DesktopStrings["d_update_available", "Update available"]) },
            text = {
                Column(Modifier.heightIn(max = 260.dp).verticalScroll(rememberScrollState())) {
                    Text(
                        "BitChord ${update.version} is out — you have ${DesktopUpdateChecker.currentVersion}." +
                            (update.notes?.takeIf { it.isNotBlank() }?.let { "\n\n${it.take(600)}" } ?: ""),
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    DesktopExternalLinks.open(update.downloadUrl ?: update.releaseUrl)
                    availableUpdate = null
                }) { Text(DesktopStrings["d_download", "Download"]) }
            },
            dismissButton = {
                TextButton(onClick = { availableUpdate = null }) {
                    Text(DesktopStrings["d_later", "Later"])
                }
            },
        )
    }
    var destination by remember { mutableStateOf(DesktopDestination.LISTEN_NOW) }
    var query by remember { mutableStateOf("") }
    var searchFilter by remember { mutableStateOf(SearchFilter.ALL) }
    var searchRows by remember { mutableStateOf<List<SearchResult>>(emptyList()) }
    // What has been searched before, and what YouTube thinks is being typed.
    val searchHistory by DesktopSearchHistory.recent.collectAsState()
    // Whether anything has been searched for since the field was last emptied: until then the
    // page shows recent searches rather than a result set.
    var searchCommitted by remember { mutableStateOf(false) }
    var searchScrollReset by remember { mutableStateOf(0) }
    // Which search the page shows, and whether the listener has acted on it: a lyrics match
    // that lands late may only move rows nobody has touched yet (see LyricLift).
    var searchGeneration by remember { mutableStateOf(0) }
    var searchTouched by remember { mutableStateOf(false) }
    var searchFocusRequested by remember { mutableStateOf(false) }
    var searchSuggestions by remember { mutableStateOf<List<String>>(emptyList()) }
    // Playable rows for the half-typed query, shown under the text completions.
    var searchTypeahead by remember { mutableStateOf<List<SearchResult>>(emptyList()) }
    // False while the query is being set *by* the app.
    var searchTyping by remember { mutableStateOf(false) }
    var searchLoading by remember { mutableStateOf(false) }
    var searchError by remember { mutableStateOf<String?>(null) }
    var homeState by remember { mutableStateOf<UiState<List<HomeShelf>>>(UiState.Loading) }
    // The home feed is paged: `FEmusic_home` answers with a couple of shelves and a token, and
    // everything else arrives by following it.
    var homeContinuation by remember { mutableStateOf<String?>(null) }
    var homeLoadingMore by remember { mutableStateOf(false) }
    // Recently Played has its own request and its own skeleton at the head of the page, as on the
    // phone; it is only asked for with an account to have played on.
    var homeRecentsLoading by remember { mutableStateOf(false) }
    // Home's own shelves, from this computer's history — see PersonalShelves. Kept beside the
    // feed rather than in it, so a reloaded feed never drops them.
    var personalShelves by remember { mutableStateOf<List<HomeShelf>>(emptyList()) }
    var topPicks by remember {
        val currentHour = LocalDateTime.now().let { "${it.toLocalDate()}T${it.hour}" }
        mutableStateOf(
            TopPicks.decode(persistence.string("top_picks_cache", ""))
                ?.takeIf { it.day == currentHour }
                ?.picks,
        )
    }
    var topPicksLoading by remember { mutableStateOf(false) }
    var exportState by remember { mutableStateOf<ExportState?>(null) }
    var exportJob by remember { mutableStateOf<Job?>(null) }
    // Held out here so a page keeps its place when another is visited and it is come back to.
    val homeListState = rememberLazyListState()
    val exploreListState = rememberLazyListState()
    val searchListState = rememberLazyListState()
    val libraryListState = rememberLazyListState()
    val libraryGridState = rememberLazyGridState()
    /** A Library shelf's "Show all", open as a grid in place of the page. */
    var libraryShowAll by remember { mutableStateOf<HomeShelf?>(null) }
    /** What the Spotify grid is waiting on, or why it is empty; null once its playlists are in. */
    var spotifyLibraryStatus by remember { mutableStateOf<String?>(null) }
    var spotifyImportOpen by remember { mutableStateOf(false) }
    var showWebDavDialog by remember { mutableStateOf(false) }
    var showSmbDialog by remember { mutableStateOf(false) }
    /** Where the one back button in the top bar goes: every place visited, oldest first. */
    val navHistory = remember { mutableStateListOf<DesktopNavEntry>() }
    /** Set while [goBack] puts a place back, so that move is not itself recorded as a visit. */
    val navRestoring = remember { booleanArrayOf(false) }
    /** Opens a song's menu at the pointer; set by the pages' menu host once it is in place. */
    var pageMenu by remember { mutableStateOf<(Song) -> Unit>({}) }
    val homeSeenTitles = remember { HashSet<String>() }
    // Set while Home shows what the last launch kept (see DesktopFeedCache): whatever the network
    // lays down meanwhile waits here, and replaces the kept page once the core feed has landed.
    val homeBuffer = remember { arrayOfNulls<MutableList<Pair<List<HomeShelf>, Boolean>>>(1) }
    var homeShowingKept by remember { mutableStateOf(false) }
    var homeGeneration by remember { mutableStateOf(0) }
    var homeIdentity by remember { mutableStateOf<String?>(null) }
    var exploreState by remember { mutableStateOf<UiState<List<MoodGenreSection>>>(UiState.Loading) }
    var newShelvesState by remember { mutableStateOf<UiState<List<HomeShelf>>>(UiState.Loading) }
    var chartsState by remember { mutableStateOf<UiState<List<HomeShelf>>>(UiState.Loading) }
    var newReleasesState by remember { mutableStateOf<UiState<List<HomeShelf>>>(UiState.Loading) }
    var chartsRegion by remember { mutableStateOf<String?>(null) }
    var selectedMoodGenre by remember { mutableStateOf<MoodGenre?>(null) }
    // One per category: a single shared state opened each category at the last one's scroll.
    val moodGenreListState = remember(selectedMoodGenre?.browseId, selectedMoodGenre?.params) { LazyListState() }
    // Bumped by a retry so the loaders below re-run without the state they are keyed on having to
    // change to something and back again.
    var exploreReloads by remember { mutableStateOf(0) }
    var moodGenreReloads by remember { mutableStateOf(0) }
    var moodGenreShelves by remember { mutableStateOf<UiState<List<HomeShelf>>>(UiState.Loading) }
    // The live queue: what is playing, what played before it, what is next.
    var liveQueue by remember {
        mutableStateOf(
            DesktopQueue.restored(
                persistence.queue(),
                persistence.string("queue_index", "0").toIntOrNull() ?: 0,
            ),
        )
    }
    // Starts on the restored current track, so the player shows what was playing last session.
    var selectedSong by remember { mutableStateOf(liveQueue.current) }
    // The order the queue was in before shuffle rearranged it, so the toggle can be undone.
    var preShuffleOrder by remember { mutableStateOf<List<String>>(emptyList()) }
    // One party AutoPlay top-up at a time; see topUpPartyAutoplay.
    val partyAutoplayLock = remember { Mutex() }
    val queue = liveQueue.songs
    // What was played on this computer. The account's own history replaces it
    // while signed in — see [remoteHistory] — because that is what Android's
    // History screen is and what makes a phone and a desktop agree.
    var history by remember { mutableStateOf(persistence.history()) }
    var remoteHistory by remember { mutableStateOf<List<Song>>(emptyList()) }
    var likedIds by remember { mutableStateOf(persistence.likedIds()) }
    // In-flight tail of the Liked Music chain; replaced whenever the library is fetched again.
    var likedSyncJob by remember { mutableStateOf<Job?>(null) }
    var dislikedIds by remember { mutableStateOf(persistence.dislikedIds()) }
    val overlays = remember { DesktopOverlays() }
    // The top bar's Connect button opens the party page through this; the bar has no overlays of its own.
    DesktopPlayerHost.openListenTogether = { overlays.listenTogether = true }
    var downloads by remember { mutableStateOf(persistence.downloads()) }
    var localSongs by remember { mutableStateOf<List<Song>>(emptyList()) }
    val downloadQueue by DesktopDownloadQueue.active.collectAsState()
    val downloadInProgress = downloadQueue.keys
    var playlists by remember { mutableStateOf(persistence.playlists()) }
    var statsRevision by remember { mutableStateOf(0L) }
    var replayPeriod by remember { mutableStateOf(DesktopReplayPeriod.ALL_TIME) }
    val replayHolder = remember { DesktopAccounts.active()?.name.orEmpty() }
    var replaySummary by remember { mutableStateOf(DesktopListeningStats.summary()) }
    var statsCountedSongs by remember { mutableStateOf<Set<String>>(emptySet()) }
    var playlistTarget by remember { mutableStateOf<Song?>(null) }
    // Which playlists already hold the track the picker is open for, filled in as each is read, and
    // the entry each held it as, which is what taking it out names.
    var playlistHolding by remember { mutableStateOf(emptySet<String>()) }
    val playlistHoldingEntries = remember { HashMap<String, Song>() }
    // One busy flag and one message for every playlist edit: only one of them can be in flight,
    // because each is driven by a dialog that is modal.
    var playlistBusy by remember { mutableStateOf(false) }
    var playlistError by remember { mutableStateOf<String?>(null) }
    // The album and artist pages the playing track belongs to, looked up while
    // the player is open. Whatever started a track knew its title and artwork
    // but rarely its ids — a home-feed tile carries neither — so without this
    // the credit under the title is not a link at all. Android does the same
    // thing, and for the same reason; see its `links` in MainActivity.
    var trackLinks by remember { mutableStateOf<Song?>(null) }
    // Settings is a modal over whatever page is open, the way Music puts its own preferences in a
    // sheet rather than a navigation destination.
    var autoplay by remember { mutableStateOf(persistence.boolean("autoplay", true)) }
    var dontRepeatSuggestions by remember {
        mutableStateOf(persistence.boolean(KEY_DONT_REPEAT_SUGGESTIONS, false))
    }
    /** Everything AutoPlay has played or offered this run — see [KEY_DONT_REPEAT_SUGGESTIONS]. */
    val sessionSongHistory = remember { mutableListOf<Song>() }
    var filterNonMusicAudio by remember {
        mutableStateOf(persistence.boolean(DesktopLocalMusic.KEY_FILTER_NON_MUSIC_AUDIO, false))
    }
    var localMusicRevision by remember { mutableStateOf(0) }
    // The track the queued station was built around, so a top-up is asked for once per song rather
    // than once per recomposition.
    var autoplaySeed by remember { mutableStateOf<String?>(null) }
    var autoplayJob by remember { mutableStateOf<Job?>(null) }
    // Tracks fetched but not queued yet: the part of the stock beyond what the queue shows.
    var autoplayReserve by remember { mutableStateOf<List<Song>>(emptyList()) }
    // The last hand-picked track the tail was built around; see DesktopAutoplay.baseOf.
    var autoplayBaseId by remember { mutableStateOf<String?>(null) }
    var automix by remember { mutableStateOf(persistence.boolean("automix", false)) }
    // A manual skip blends into the already-prepared next track over ~15s instead of cutting.
    var automixOnSkip by remember { mutableStateOf(persistence.boolean("automix_on_skip", false)) }
    var automixSkipAlbums by remember { mutableStateOf(persistence.boolean("automix_skip_albums", true)) }
    var automixAnalyzeAlbums by remember { mutableStateOf(persistence.boolean("automix_analyze_albums", true)) }
    // Apple-style Automix phrase length in bars: 0 = adaptive (default), 8 or 16 = fixed.
    var automixPhraseBars by remember {
        mutableStateOf(persistence.string("automix_phrase_bars", "0").toIntOrNull()?.let { if (it == 8 || it == 16) it else 0 } ?: 0)
    }
    var automixPerformance by remember {
        mutableStateOf(
            runCatching { AutomixPerformanceMode.valueOf(persistence.string("automix_performance", "EFFICIENT")) }
                .getOrDefault(AutomixPerformanceMode.EFFICIENT),
        )
    }
    var shuffle by remember { mutableStateOf(persistence.boolean("shuffle", false)) }
    var repeatMode by remember {
        mutableStateOf(
            runCatching { DesktopRepeatMode.valueOf(persistence.string("repeat_mode", "OFF")) }
                .getOrDefault(DesktopRepeatMode.OFF),
        )
    }
    var playbackSpeed by remember { mutableStateOf(persistence.string("playback_speed", "1.0").toFloatOrNull() ?: 1.0f) }
    var volume by remember { mutableStateOf(persistence.string("volume", "1.0").toFloatOrNull()?.coerceIn(0.0f, 1.0f) ?: 1.0f) }
    var volumeBeforeMute by remember { mutableStateOf<Float?>(null) }
    fun toggleMute() {
        if (volume > 0f) {
            volumeBeforeMute = volume
            volume = 0f
            persistence.saveString("volume", "0.0")
        } else {
            val restored = (volumeBeforeMute ?: 1.0f).coerceIn(0.05f, 1.0f)
            volume = restored
            volumeBeforeMute = null
            persistence.saveString("volume", restored.toString())
        }
    }
    var crossfadeSeconds by remember { mutableStateOf(persistence.string("crossfade_seconds", "0").toIntOrNull()?.coerceIn(0, 12) ?: 0) }
    var downloadQuality by remember { mutableStateOf(persistence.string("download_quality", "LOSSLESS")) }
    var trayIconEnabled by remember { mutableStateOf(persistence.boolean("tray_icon", true)) }
    var closeToTray by remember { mutableStateOf(persistence.boolean("close_to_tray", false)) }
    // The three the FFmpeg engine unlocked: none of them could exist while JavaFX owned the decode,
    // because none of them can be done without the samples themselves.
    var spatialAudio by remember { mutableStateOf(persistence.boolean("spatial_audio", false)) }
    var dolbyAtmos by remember { mutableStateOf(persistence.boolean("dolby_atmos", true)) }
    var skipSilence by remember { mutableStateOf(persistence.boolean("skip_silence", true)) }
    var outputPrecision by remember { mutableStateOf(persistence.string("output_precision", "PCM_16")) }
    // The blob backdrop the mesh replaced, kept as an opt-out.
    var legacyMeshGradient by remember { mutableStateOf(persistence.boolean("legacy_mesh_gradient", false)) }
    var animatedCanvas by remember { mutableStateOf(persistence.boolean("animated_canvas", true)) }
    var spotifyCanvasCookie by remember { mutableStateOf(DesktopSpotifyToken.cookie()) }
    // Held here rather than by the Integrations page, so leaving the page does not close the
    // sign-in window.
    var spotifySignInJob by remember { mutableStateOf<Job?>(null) }
    var spotifySignInError by remember { mutableStateOf<String?>(null) }
    var showNerdStats by remember { mutableStateOf(persistence.boolean("show_nerd_stats", false)) }
    var syncedLyrics by remember {
        mutableStateOf(persistence.boolean(DesktopLyricsClient.KEY_SYNCED_LYRICS, true))
    }
    var lyricsBlur by remember {
        mutableStateOf(persistence.boolean(DesktopLyricsClient.KEY_LYRICS_BLUR, true))
    }
    var prioritizeSyllables by remember {
        mutableStateOf(persistence.boolean(DesktopLyricsClient.KEY_PRIORITIZE_SYLLABLES, false))
    }
    var lyricsOrder by remember { mutableStateOf(persistence.lyricsSourceOrder()) }
    var lyricsOn by remember { mutableStateOf(persistence.lyricsEnabledSources()) }
    var fullBleedArtwork by remember { mutableStateOf(persistence.boolean("full_bleed_artwork", false)) }
    var accounts by remember { mutableStateOf(DesktopAccounts.accounts()) }
    var activeAccountId by remember { mutableStateOf(DesktopAccounts.activeAccountId()) }
    var activeProfileId by remember { mutableStateOf(DesktopAccounts.activeProfileId()) }
    var offlineMode by remember { mutableStateOf(persistence.offlineMode()) }
    var signInBusy by remember { mutableStateOf<String?>(null) }
    var signInError by remember { mutableStateOf<String?>(null) }
    var webSignInJob by remember { mutableStateOf<Job?>(null) }
    val activeAccount = accounts.firstOrNull { it.accountId == activeAccountId } ?: accounts.firstOrNull()
    // The account's own library, fetched once a session is in force.
    var libraryState by remember { mutableStateOf<UiState<LibraryPage>>(UiState.Loading) }
    // Whether YouTube is actually accepting the session, which is not the same as having an account
    // saved.
    var youtubeSignedIn by remember { mutableStateOf(false) }
    // Set by an edit that the library feed has not caught up with yet.
    var libraryStale by remember { mutableStateOf(false) }
    // Bumped when the session changes underneath, so the loader below re-runs without anything it
    // is keyed on having to change to something and back.
    var sessionRevision by remember { mutableStateOf(0) }
    // Read off the library rather than fetched again: the Playlists shelf is the same feed the
    // picker wants, minus the entries no edit can be aimed at.
    val accountPlaylists = remember(libraryState) {
        (libraryState as? UiState.Success)?.data?.shelves
            ?.firstOrNull { it.title == PLAYLISTS_SHELF }
            ?.items
            ?.let(DesktopSearchClient::userPlaylists)
            .orEmpty()
    }
    // What the picker lists: the ones kept on this computer, then the account's, as the phone's does.
    val playlistChoices = remember(playlists, accountPlaylists, playlistTarget?.videoId) {
        val canUseAccount = playlistTarget?.let { DesktopSearchClient.isVideoId(it.videoId) } ?: true
        playlists.map { local ->
            DesktopPlaylistChoice(
                id = local.id,
                title = local.title,
                subtitle = "${local.songs.size} songs",
                thumbnailUrl = local.songs.firstOrNull { !it.thumbnailUrl.isNullOrBlank() }?.thumbnailUrl,
                local = local,
            )
        } + if (canUseAccount) {
            accountPlaylists.map { account ->
                DesktopPlaylistChoice(
                    id = account.playlistId,
                    title = account.title,
                    subtitle = account.subtitle,
                    thumbnailUrl = account.thumbnailUrl,
                    account = account,
                )
            }
        } else {
            emptyList()
        }
    }
    LaunchedEffect(playlistTarget?.videoId, playlistChoices.map { it.id }) {
        playlistHolding = emptySet()
        playlistHoldingEntries.clear()
        val song = playlistTarget ?: return@LaunchedEffect
        for (choice in playlistChoices) {
            val songs = choice.local?.songs
                ?: choice.account?.let { account ->
                    DesktopSearchClient.cachedCollection(account.browseId)?.songs
                        ?: DesktopSearchClient.collectionFull(account.browseId).getOrNull()?.songs
                }
                ?: continue
            val entry = songs.firstOrNull { it.videoId == song.videoId } ?: continue
            playlistHoldingEntries[choice.id] = entry
            playlistHolding = playlistHolding + choice.id
        }
    }
    // The add-to-playlist dialog intentionally keeps only playlists owned by the account. The
    // sidebar is a library browser instead, so it shows the complete paged shelf: owned, saved,
    // and YouTube's built-in playlists such as Liked Music.
    val sidebarAccountPlaylists = remember(libraryState) {
        (libraryState as? UiState.Success)?.data?.shelves
            ?.firstOrNull { it.title == PLAYLISTS_SHELF }
            ?.items
            ?.filter { it.browseId != null && !com.music.bitchord.data.listentogether.DeviceGroup.isDeviceGroupPlaylist(it.title) }
            .orEmpty()
    }

    fun reloadLibrary() {
        libraryState = UiState.Loading
        sessionRevision++
    }

    /** Edits the Playlists shelf in place, without re-fetching it. */
    fun editPlaylistShelf(edit: (List<ShelfItem>) -> List<ShelfItem>) {
        val page = (libraryState as? UiState.Success)?.data ?: return
        val index = page.shelves.indexOfFirst { it.title == PLAYLISTS_SHELF }
        val shelves = if (index >= 0) {
            page.shelves.toMutableList().apply {
                this[index] = this[index].copy(items = edit(this[index].items).filterNot { com.music.bitchord.data.listentogether.DeviceGroup.isDeviceGroupPlaylist(it.title) })
            }
        } else {
            // A fresh account has no Playlists shelf at all, and it is exactly the account most
            // likely to be making its first one.
            val items = edit(emptyList()).filterNot { com.music.bitchord.data.listentogether.DeviceGroup.isDeviceGroupPlaylist(it.title) }
            if (items.isEmpty()) return
            listOf(HomeShelf(PLAYLISTS_SHELF, items)) + page.shelves
        }
        libraryState = UiState.Success(page.copy(shelves = shelves.toList()))
    }

    // Whoever was signed in last is signed in again, before anything asks YouTube for something
    // that depends on it.
    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) { DesktopAccounts.activate() }
        sessionRevision++
    }
    var audioQuality by remember { mutableStateOf(persistence.audioQuality()) }
    var sourceConfigs by remember { mutableStateOf(persistence.sourceConfigs()) }
    var sourceStatus by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    val youtubeSourceEnabled = sourceConfigs.any {
        it.kind == DesktopSourceKind.YOUTUBE && it.enabled
    }
    val sleepTimerMinutes by DesktopSleepTimer.minutes.collectAsState()
    val sleepAfterTrack by DesktopSleepTimer.afterTrack.collectAsState()
    var sleepTimerTick by remember { mutableStateOf(0L) }
    LaunchedEffect(sleepTimerMinutes) {
        while (sleepTimerMinutes != null && currentCoroutineContext().isActive) {
            delay(1_000L)
            sleepTimerTick++
        }
    }
    val sleepRemainingMs = remember(sleepTimerMinutes, sleepTimerTick) {
        DesktopSleepTimer.remainingMs()
    }
    var openedCollection by remember { mutableStateOf<DesktopCollection?>(null) }
    var collectionLoadingMore by remember { mutableStateOf(false) }
    var collectionError by remember { mutableStateOf<String?>(null) }
    var collectionReloads by remember { mutableStateOf(0) }
    // The artist page is its own destination rather than a collection with a different header.
    var openedArtist by remember { mutableStateOf<DesktopArtistTarget?>(null) }
    var artistState by remember { mutableStateOf<UiState<ArtistPage>>(UiState.Loading) }
    var artistReloads by remember { mutableStateOf(0) }
    /** Spotify playlists read this run: a kept one is checked for changes once, not on every visit. */
    val spotifyChecked = remember { mutableSetOf<String>() }

    fun canonicalSong(song: Song): Song {
        val homeSong = (homeState as? UiState.Success)?.data.orEmpty()
            .asSequence()
            .flatMap { it.items.asSequence() }
            .filter { it.videoId == song.videoId }
            .map(ShelfItem::toSong)
            .firstOrNull()
        return if (homeSong != null && song.artist.isUnknownArtist()) {
            song.copy(
                artist = homeSong.artist,
                durationText = song.durationText ?: homeSong.durationText,
                thumbnailUrl = song.thumbnailUrl ?: homeSong.thumbnailUrl,
            )
        } else {
            song
        }
    }

    lateinit var startSong: (Song, Boolean) -> Unit
    lateinit var playbackEngine: DesktopPlaybackEngine

    fun saveQueue() {
        // A party queue is temporary. The phone keeps the listener's own queue aside and so does
        // desktop; never let a shared running order overwrite the queue restored after leaving or
        // after a process restart.
        if (DesktopListenTogether.state.value.inParty) return
        persistence.saveQueue(liveQueue.songs)
        persistence.saveString("queue_index", liveQueue.index.toString())
    }

    /** Opens whatever the queue is currently pointing at. */
    fun playCurrent(startPlaying: Boolean = true) {
        val song = liveQueue.current ?: return
        selectedSong = song
        history = (listOf(song) + history.filterNot { it.videoId == song.videoId }).take(50)
        saveQueue()
        persistence.saveHistory(history)
        playbackEngine.load(song, startPlaying)
        partySyncHolder[0]?.onLocalIntent(song.videoId)
        scope.launch { DesktopScrobbling.updateNowPlaying(song) }
    }

    fun partyTrackChangeBlocked(): Boolean {
        if (!DesktopListenTogether.state.value.controlsLocked) return false
        DesktopPlayerHost.showMessage("Only the party host can change playback")
        return true
    }

    /**
     * While this computer is only a remote for the device that is playing, a song picked here goes
     * to the party, not to the local engine: starting it here would play it aloud on a computer
     * that was asked to stay quiet. True means it was handled.
     */
    fun routedToRemote(songs: List<Song>, startIndex: Int): Boolean {
        // Another of the person's devices is the speaker: the song plays there.
        deviceLinkHolder[0]?.takeIf { it.active }?.let { link ->
            link.playOnRemote(
                songs.drop(startIndex.coerceAtLeast(0))
                    .filter { it.localPath == null && it.localUri == null }
                    .take(DesktopPartySync.MAX_PARTY_UPCOMING_QUEUE + 1),
            )
            return true
        }
        if (!DesktopListenTogether.isRemote) return false
        val tracks = songs.drop(startIndex.coerceAtLeast(0))
            .filter { it.localPath == null && it.localUri == null }
            .take(1 + DesktopPartySync.MAX_PARTY_UPCOMING_QUEUE)
            .map { it.toPartyTrack(0L) }
        return DesktopListenTogether.routeToParty(tracks, 0)
    }

    /** Transport while another of the person's devices is the speaker drives that device. True if handled. */
    fun deviceTransport(send: (DesktopDeviceLink) -> Unit): Boolean {
        val link = deviceLinkHolder[0]?.takeIf { it.active } ?: return false
        send(link)
        return true
    }

    /** Transport keys on a remote computer drive the party instead of the (silent) local engine. */
    fun remoteTransport(send: () -> Unit): Boolean {
        if (!DesktopListenTogether.isRemote) return false
        if (!DesktopListenTogether.state.value.controlsLocked) send()
        return true
    }

    /**
     * The phone's party queue for a track picked here: that track, then what the party's members
     * queued by hand. Never the album around it, and never the last track's AutoPlay — the party
     * shares one running order, and the phone builds it exactly this way.
     */
    fun partyPlaybackQueue(tapped: Song): List<Song> {
        val party = DesktopListenTogether.state.value
        val upcoming = partyUpcomingAfter(party.queue, party.playback, party.playback.track?.videoId)
        return QueueTimeline.buildPartyPlaybackQueue(
            tapped,
            tapped.queueSource(),
            DesktopQueue.adopt(liveQueue.upcoming, upcoming.map { it.toDesktopSong() }),
        )
    }

    /** A song played on its own — from a search row, a shelf card, history. */
    fun playSong(song: Song, startPlaying: Boolean = true, source: DesktopQueueSource? = null) {
        if (partyTrackChangeBlocked()) return
        if (routedToRemote(listOf(song), 0)) return
        val tapped = canonicalSong(song).withSource(source)
        val songs = if (DesktopListenTogether.state.value.inParty) {
            ContextQueueResult(partyPlaybackQueue(tapped), 0)
        } else {
            // The phone's one-off queue: the song, then whatever the listener had queued by hand.
            QueueTimeline.buildOneOffQueue(liveQueue.songs, liveQueue.index, tapped, tapped.queueSource())
        }
        liveQueue = DesktopQueue(songs.timeline, index = songs.startIndex)
        preShuffleOrder = emptyList()
        playCurrent(startPlaying)
    }

    /** Opens the Spotify sign-in window for an `sp_dc`, or closes the one already open. */
    fun signInToSpotify() {
        spotifySignInJob?.let {
            it.cancel()
            return
        }
        spotifySignInError = null
        spotifySignInJob = scope.launch {
            try {
                val cookie = DesktopWebSignIn.captureSpotify()
                DesktopSpotifyToken.setCookie(cookie)
                spotifyCanvasCookie = cookie
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                DesktopTrackLog.log("sign-in: Spotify failed: ${failure.message}")
                spotifySignInError = failure.message ?: "Could not complete the Spotify sign-in."
            } finally {
                spotifySignInJob = null
            }
        }
    }

    /** Takes a captured cookie all the way to a saved account. */
    suspend fun signIn(cookie: String, label: String, sourceProfile: String? = null) {
        signInError = null
        signInBusy = label
        try {
            val scope = withContext(Dispatchers.IO) { DesktopYouTubeSession.adoptSessionScope(cookie) }
            if (scope == null) {
                signInError = "$label is not signed in to YouTube Music."
                return
            }
            DesktopYouTubeAuth.adopt(scope)
            // Asked with the session in force, so they describe the account that was just captured
            // rather than nobody in particular.
            val details = DesktopSearchClient.accountMenu().getOrNull()?.let(DesktopAccountParser::account)
            val channels = DesktopSearchClient.accountsList().getOrNull()
                ?.let(DesktopAccountParser::channels)
                .orEmpty()
            // Off the UI thread: saving reaches the platform keyring over D-Bus, and a blocking
            // call to another process is not something to do on the thread that is drawing.
            withContext(Dispatchers.IO) { DesktopAccounts.save(cookie, scope, details, channels, sourceProfile) }
            accounts = withContext(Dispatchers.IO) { DesktopAccounts.accounts() }
            activeAccountId = DesktopAccounts.activeAccountId()
            activeProfileId = DesktopAccounts.activeProfileId()
            overlays.signIn = false
            overlays.accounts = false
        } finally {
            signInBusy = null
        }
    }

    fun playSongs(songs: List<Song>, startIndex: Int = 0, source: DesktopQueueSource? = null) {
        // A Spotify playlist's rows still being matched to YouTube Music, or with no match, have
        // nothing to play: they stay out of the queue, and the pick moves to the next playable row.
        val resolved = songs.withIndex().filterNot { it.value.isUnresolvedSpotify }
        if (resolved.isEmpty()) return
        if (partyTrackChangeBlocked()) return
        val playable = resolved.map { canonicalSong(it.value).withSource(source) }
        // Past the end still means the last row, as the clamp here always did.
        val at = resolved.indexOfFirst { it.index >= startIndex }.takeIf { it >= 0 } ?: resolved.lastIndex
        if (routedToRemote(playable, at)) return
        if (DesktopListenTogether.state.value.inParty) {
            liveQueue = DesktopQueue(partyPlaybackQueue(playable[at]), index = 0)
            preShuffleOrder = emptyList()
            playCurrent()
            return
        }
        // The phone's context queue: the album up to the pick, the pick, what the listener had
        // queued by hand, then the rest of the album.
        val built = QueueTimeline.buildContextQueue(
            currentTimeline = liveQueue.songs,
            currentIndex = liveQueue.index,
            newContextSongs = playable,
            selectedIndex = at,
            contextSource = playable[at].queueSource(),
        )
        liveQueue = if (shuffle) {
            // What was heard stays where it is; only the new music is shuffled.
            val kept = built.timeline.take(built.keptHistory)
            val shuffled = DesktopQueue.shuffledStartingAt(
                built.timeline.drop(built.keptHistory),
                built.startIndex - built.keptHistory,
            )
            shuffled.copy(songs = kept + shuffled.songs, index = built.keptHistory)
        } else {
            // Keep the complete queue so Previous can navigate to the tracks before the selected one.
            DesktopQueue.startingAt(built.timeline, built.startIndex)
        }
        preShuffleOrder = if (shuffle) built.timeline.map(DesktopQueue::orderKey) else emptyList()
        playCurrent()
    }

    /** Moves within the queue, dropping whatever a forward jump passed over. */
    fun playQueueIndex(target: Int) {
        if (target !in liveQueue.songs.indices) return
        if (partyTrackChangeBlocked()) return
        liveQueue = liveQueue.jumpTo(target)
        playCurrent()
    }

    fun cycleSleepTimer() {
        when {
            sleepAfterTrack -> DesktopSleepTimer.cancel()
            sleepTimerMinutes == null -> DesktopSleepTimer.start(DesktopSleepTimer.presets.first())
            sleepTimerMinutes == DesktopSleepTimer.presets.last() -> DesktopSleepTimer.startAfterTrack()
            else -> {
                val current = DesktopSleepTimer.presets.indexOf(sleepTimerMinutes)
                DesktopSleepTimer.start(DesktopSleepTimer.presets.getOrElse(current + 1) { DesktopSleepTimer.presets.last() })
            }
        }
    }
    startSong = ::playSong

    /** Applies a rating locally and carries it to the account. */
    fun rate(song: Song, status: LikeStatus) {
        likedIds = if (status == LikeStatus.LIKE) likedIds + song.videoId else likedIds - song.videoId
        dislikedIds = if (status == LikeStatus.DISLIKE) {
            dislikedIds + song.videoId
        } else {
            dislikedIds - song.videoId
        }
        persistence.saveLikedIds(likedIds)
        persistence.saveDislikedIds(dislikedIds)
        // With no account there is nowhere else for a like to live: it goes on the device's own
        // Liked songs, the list the phone keeps for the same case, so it has a page to be found on.
        if (!DesktopYouTubeAuth.isSignedIn && (status == LikeStatus.LIKE) != DesktopOfflinePlaylists.isLiked(song)) {
            DesktopOfflinePlaylists.toggleLike(song)
        }
        scope.launch {
            DesktopSearchClient.rate(song.videoId, status)
                .onFailure { DesktopTrackLog.log("youtube: rating ${song.videoId} failed: ${it.message}") }
        }
    }

    fun toggleLike(song: Song) =
        rate(song, if (song.videoId in likedIds) LikeStatus.INDIFFERENT else LikeStatus.LIKE)

    fun toggleDislike(song: Song) =
        rate(song, if (song.videoId in dislikedIds) LikeStatus.INDIFFERENT else LikeStatus.DISLIKE)

    /** The origin the live queue is carrying, for anything appended to it. */
    fun currentQueueSource(): DesktopQueueSource? = liveQueue.current?.playbackSource?.let {
        DesktopQueueSource(
            it,
            liveQueue.current?.playbackSourceType ?: PlaybackSourceType.QUEUE,
            liveQueue.current?.playbackSourceId,
        )
    }

    /**
     * Queues a track by hand, into the listener's own section — "Play next" at its head, "Add to
     * queue" at its end, above the album and AutoPlay either way. In a party, held to the same
     * twenty-five upcoming songs the phone and the server allow.
     */
    fun enqueue(song: Song, next: Boolean) {
        val party = DesktopListenTogether.state.value
        if (party.controlsLocked) return
        // Another of the person's devices is the speaker: the song joins the queue of that one.
        if (deviceTransport { it.enqueueOnRemote(song, next) }) {
            DesktopPlayerHost.showMessage(if (next) "Will play next" else "Added to the queue")
            return
        }
        // A remote for another device: the song joins the queue of the one that is playing.
        if (DesktopListenTogether.routeEnqueue(listOf(song.toPartyTrack(0L)), next)) {
            DesktopPlayerHost.showMessage(if (next) "Will play next" else "Added to the queue")
            return
        }
        if (party.inParty && liveQueue.upcoming.size >= DesktopPartySync.MAX_PARTY_UPCOMING_QUEUE) {
            DesktopPlayerHost.showMessage(
                "Queue is full (maximum ${DesktopPartySync.MAX_PARTY_UPCOMING_QUEUE} songs in party)",
            )
            return
        }
        val queued = canonicalSong(song).copy(radioName = liveQueue.current?.radioName)
            .withSource(currentQueueSource())
        liveQueue = liveQueue.enqueue(queued, playNext = next)
        saveQueue()
        partySyncHolder[0]?.onLocalIntent()
    }

    /** Slots a track in right after the one playing. */
    fun playNext(song: Song) = enqueue(song, next = true)

    /** Puts a track at the end of what the listener queued — not the end of the queue. */
    fun addToQueue(song: Song) = enqueue(song, next = false)

    /** Starts the station YouTube Music builds around one track. */
    fun startRadio(song: Song) {
        if (partyTrackChangeBlocked()) return
        val radioTitle = if (song.title.endsWith("Radio", ignoreCase = true)) song.title else "${song.title} Radio"
        val seed = canonicalSong(song).copy(
            radioName = song.title,
            playbackSource = radioTitle,
            playbackSourceType = PlaybackSourceType.RADIO,
        )
        scope.launch {
            // AutoPlay's section behind the seed, as the phone queues a station — which is also
            // what lets a party share it: a context tail is never published.
            val related = DesktopAutoplay.tracksFor(listOf(seed), seed, INITIAL_RADIO_TRACKS)
                .getOrNull()
                .orEmpty()
                .map {
                    it.copy(
                        radioName = song.title,
                        playbackSource = radioTitle,
                        playbackSourceType = PlaybackSourceType.RADIO,
                    )
                }
            if (related.isEmpty()) {
                DesktopTrackLog.log("radio: nothing to build a station on for '${song.title}'")
                return@launch
            }
            if (partyTrackChangeBlocked()) return@launch
            if (liveQueue.current?.videoId == seed.videoId) {
                // What was heard stays behind the station.
                liveQueue = DesktopQueue(
                    liveQueue.songs.take(liveQueue.index + 1) + related,
                    index = liveQueue.index,
                ).trimmed()
                saveQueue()
                partySyncHolder[0]?.onLocalIntent()
            } else {
                val station = listOf(seed.asQueueEntry(QueueTier.CONTEXT)) + related
                val kept = QueueTimeline.playedHistory(liveQueue.songs, liveQueue.index)
                liveQueue = if (shuffle) {
                    DesktopQueue.shuffledStartingAt(station, 0).let { it.copy(songs = kept + it.songs, index = kept.size) }
                } else {
                    DesktopQueue(kept + station, kept.size)
                }
                preShuffleOrder = if (shuffle) station.map(DesktopQueue::orderKey) else emptyList()
                playCurrent()
            }
            DesktopTrackLog.log("radio: started a station on '${song.title}' with ${related.size} tracks")
        }
    }

    /**
     * Opens an album or playlist in place of whatever page was open. The page it replaces is kept
     * in the history, not underneath: an artist page left standing under an album would be drawn
     * over it, which is how an album opened from an artist once went nowhere.
     */
    fun showCollection(collection: DesktopCollection) {
        openedArtist = null
        overlays.replay = false
        overlays.settingsPage = null
        overlays.settingsCategory = null
        collectionError = null
        openedCollection = collection
    }

    /**
     * Opens an album or playlist by id straight away, with a loader where the tracks go, the way an
     * artist's page opens — rather than leaving the click with nothing to show until YouTube answers.
     * [fallback] is what the card that was clicked already knew.
     */
    fun openCollection(browseId: String, fallback: BrowseItem? = null) {
        val current = openedCollection
        if (current?.browseId == browseId && !current.loading) {
            showCollection(current)
            return
        }
        // Read before: every row goes up at once, and the page is read again behind it, changing
        // only if YouTube's copy did.
        val kept = DesktopSearchClient.cachedCollection(browseId, fallback)
        if (kept != null) {
            showCollection(kept)
            scope.launch {
                DesktopSearchClient.collectionFull(browseId, fallback).onSuccess { fresh ->
                    val shown = openedCollection?.takeIf { it.browseId == browseId && !it.loading } ?: return@onSuccess
                    if (fresh.songs != shown.songs || fresh.owned != shown.owned || fresh.title != shown.title) {
                        // The carousels stay as drawn: the artist's were added on top of the album's own.
                        openedCollection = fresh.copy(sections = shown.sections.ifEmpty { fresh.sections })
                    }
                }
            }
            return
        }
        showCollection(
            DesktopCollection(
                browseId = browseId,
                title = fallback?.title.orEmpty(),
                subtitle = fallback?.subtitle.orEmpty(),
                thumbnailUrl = fallback?.thumbnailUrl,
                type = fallback?.type?.takeIf { it != BrowseType.OTHER } ?: browseTypeOf(browseId),
                songs = emptyList(),
                loading = true,
            ),
        )
        collectionReloads++
    }

    /** Opens dynamic radio detail page with tracks for a station. */
    fun openRadioDetail(song: Song) {
        val seed = canonicalSong(song)
        val radioTitle = if (seed.title.endsWith("Radio", ignoreCase = true)) seed.title else "${seed.title} Radio"
        val radioSubtitle = if (seed.artist.isNotBlank()) "Radio • ${seed.artist}" else "Radio"
        val existingRadioSongs = liveQueue.songs.filter {
            (it.playbackSourceType == PlaybackSourceType.RADIO || it.radioName != null) &&
                (it.radioName == seed.title || it.playbackSource == radioTitle)
        }
        if (existingRadioSongs.isNotEmpty()) {
            showCollection(
                DesktopCollection(
                    browseId = "radio:${seed.videoId}",
                    title = radioTitle,
                    subtitle = radioSubtitle,
                    thumbnailUrl = seed.thumbnailUrl,
                    type = BrowseType.PLAYLIST,
                    songs = existingRadioSongs,
                    loading = false,
                ),
            )
        } else {
            showCollection(
                DesktopCollection(
                    browseId = "radio:${seed.videoId}",
                    title = radioTitle,
                    subtitle = radioSubtitle,
                    thumbnailUrl = seed.thumbnailUrl,
                    type = BrowseType.PLAYLIST,
                    songs = listOf(seed.copy(radioName = seed.title, playbackSource = radioTitle, playbackSourceType = PlaybackSourceType.RADIO)),
                    loading = true,
                ),
            )
        }
    }

    // Keyed on the id, so a second page opened before the first answered cancels the first rather
    // than racing it; and a loading page restored by Back fetches again.
    LaunchedEffect(openedCollection?.browseId, openedCollection?.loading, collectionReloads) {
        val pending = openedCollection
            ?.takeIf {
                it.loading &&
                    !it.browseId.startsWith(SPOTIFY_PAGE_PREFIX) &&
                    !it.browseId.startsWith(com.music.bitchord.playback.EXTERNAL_PLAYLIST_PREFIX) &&
                    !it.browseId.startsWith("radio:")
            }
            ?: return@LaunchedEffect
        collectionError = null
        DesktopSearchClient.browse(
            browseId = pending.browseId,
            fallback = BrowseItem(
                browseId = pending.browseId,
                title = pending.title,
                subtitle = pending.subtitle,
                thumbnailUrl = pending.thumbnailUrl,
                type = pending.type,
            ),
        ).fold(
            onSuccess = { loaded ->
                if (openedCollection?.browseId == pending.browseId) openedCollection = loaded
            },
            onFailure = { collectionError = it.message ?: "Could not open ${pending.title.ifBlank { "this page" }}" },
        )
    }

    // An album page's own carousels are often thin. When it names no other releases, or no similar
    // artists, they come from the artist's page (cached after the first time), as on the phone.
    LaunchedEffect(openedCollection?.browseId, openedCollection?.loading) {
        val album = openedCollection
            ?.takeIf { it.type == BrowseType.ALBUM && !it.loading && it.songs.isNotEmpty() }
            ?: return@LaunchedEffect
        val artistId = album.songs.firstNotNullOfOrNull { it.artistId } ?: return@LaunchedEffect
        if (!albumNeedsArtistShelves(album.sections, album.browseId)) return@LaunchedEffect
        DesktopSearchClient.artistPage(artistId).onSuccess { artist ->
            val current = openedCollection?.takeIf { it.browseId == album.browseId } ?: return@onSuccess
            val extra = albumShelvesFromArtist(current.sections, current.browseId, artist)
            if (extra.isNotEmpty()) openedCollection = current.copy(sections = current.sections + extra)
        }
    }

    // A Spotify playlist: its tracks, then each one's YouTube Music match. Keyed like the browse
    // above, so opening another page cancels it, and Back to a page left half matched (or Retry
    // on one that failed) reads it again.
    LaunchedEffect(openedCollection?.browseId, collectionReloads) {
        val page = openedCollection?.takeIf { it.browseId.startsWith(SPOTIFY_PAGE_PREFIX) }
            ?: return@LaunchedEffect
        // A kept list fully matched is still read once a run, for songs added or taken out since.
        if (!page.loading && page.songs.none { it.isMatchPending } && page.browseId in spotifyChecked) return@LaunchedEffect
        collectionError = null
        val playlistId = page.browseId.removePrefix(SPOTIFY_PAGE_PREFIX)
        fun update(change: (DesktopCollection) -> DesktopCollection) {
            openedCollection?.takeIf { it.browseId == page.browseId }?.let { openedCollection = change(it) }
        }
        runCatching { loadSpotifyPlaylist(playlistId, ::update) }
            .onSuccess {
                spotifyChecked += page.browseId
                openedCollection?.takeIf { it.browseId == page.browseId }?.let {
                    DesktopSpotifyCache.savePlaylistRows(playlistId, it.songs)
                }
            }
            .onFailure { failure ->
                if (failure is kotlinx.coroutines.CancellationException) throw failure
                DesktopTrackLog.log("spotify: playlist ${page.title} failed: ${failure.message}")
                collectionError = failure.message ?: "Could not open ${page.title}"
                // The error page stands in for the list only while there is no list.
                update { if (it.songs.isEmpty()) it.copy(loading = true) else it }
            }
    }

    // Dynamic radio station: seeds the station with related tracks via DesktopAutoplay
    LaunchedEffect(openedCollection?.browseId, collectionReloads) {
        val page = openedCollection?.takeIf { it.browseId.startsWith("radio:") && it.loading }
            ?: return@LaunchedEffect
        collectionError = null
        val seedVideoId = page.browseId.removePrefix("radio:")
        val seed = page.songs.firstOrNull { it.videoId == seedVideoId }
            ?: Song(videoId = seedVideoId, title = page.title.removeSuffix(" Radio"), artist = page.subtitle.removePrefix("Radio • "), thumbnailUrl = page.thumbnailUrl)
        val related = DesktopAutoplay.tracksFor(listOf(seed), seed, INITIAL_RADIO_TRACKS).getOrNull().orEmpty()
        val radioSongs = (listOf(seed) + related).map {
            it.copy(
                radioName = seed.title,
                playbackSource = page.title,
                playbackSourceType = PlaybackSourceType.RADIO,
            )
        }
        if (openedCollection?.browseId == page.browseId) {
            openedCollection = page.copy(songs = radioSongs, loading = false)
        }
    }

    fun openAlbum(browseId: String) = openCollection(browseId)

    /** Copies the track's YouTube Music link. */
    fun shareSong(song: Song) {
        DesktopExternalLinks.copy("https://music.youtube.com/watch?v=${song.videoId}")
        DesktopPlayerHost.showMessage(DesktopStrings["link_copied", "Link copied"])
        DesktopTrackLog.log("copied a link to '${song.title}'")
    }

    /**
     * The link YouTube Music's own overflow shares for a release, built from the browse id rather
     * than fetched — nothing about it depends on the tracks or the account. Albums and playlists
     * only: an artist's is a channel link, not a release.
     */
    fun shareCollection(collection: DesktopCollection) {
        val id = collection.browseId
        val url = when (collection.type) {
            BrowseType.PLAYLIST -> "https://music.youtube.com/playlist?list=${id.removePrefix("VL")}"
            BrowseType.ALBUM -> "https://music.youtube.com/browse/$id"
            else -> return
        }
        DesktopExternalLinks.copy(url)
        DesktopPlayerHost.showMessage(DesktopStrings["link_copied", "Link copied"])
        DesktopTrackLog.log("copied a link to '${collection.title}'")
    }

    fun downloadSong(song: Song) {
        // A second tap on something already queued or running calls it off.
        if (song.videoId in downloadInProgress) {
            DesktopDownloadQueue.cancel(song.videoId)
            return
        }
        if (song.videoId in downloads.map(Song::videoId) || song.localPath != null) return
        DesktopDownloadQueue.enqueue(song)
    }

    /** Deletes the file a download saved and forgets the record. */
    fun removeDownload(song: Song) {
        scope.launch {
            withContext(Dispatchers.IO) { DesktopDownloadManager.delete(song) }
            downloads = downloads.filterNot { it.videoId == song.videoId }
            persistence.saveDownloads(downloads)
        }
    }

    /** Everything on a page, in the order it is listed. */
    fun downloadAll(songs: List<Song>) {
        openedCollection?.let { collection ->
            DesktopDownloadManager.rememberCollection(
                DownloadTarget(
                    id = collection.browseId,
                    title = collection.title,
                    subtitle = collection.subtitle,
                    thumbnailUrl = collection.thumbnailUrl,
                    playlist = collection.type == BrowseType.PLAYLIST,
                ),
                songs,
            )
        }
        val have = downloads.map(Song::videoId).toSet()
        DesktopDownloadQueue.enqueueAll(
            songs.filterNot { it.videoId in have || it.localPath != null || it.isUnresolvedSpotify },
        )
    }

    /** Keeps a station queued ahead of whatever is playing. */

    /**
     * How many AutoPlay tracks the party already has waiting after [videoId], or null outside a
     * party or while its queue does not hold that track yet.
     */
    fun partyAutoplayWaiting(party: DesktopListenTogether.State, videoId: String): Int? {
        if (!party.inParty) return null
        if (partyQueueIndexOf(party.queue, party.playback, videoId) < 0) return null
        return partyUpcomingAfter(party.queue, party.playback, videoId).count { it.fromAutoplay }
    }

    /**
     * Sends [suggestions] to the party and waits for them to come back; the phone's
     * `topUpPartyAutoplay`.
     *
     * Serialised, and the send-and-wait not cancellable, because a track change cancels the load in
     * flight and starts another: the second used to read the party before the first batch had
     * echoed, find nothing waiting, and send the same station again — every suggestion twice, on
     * every device. Holding the lock until the echo means the next top-up reads a queue that
     * already has these in it, and filters against it.
     */
    suspend fun topUpPartyAutoplay(currentId: String, suggestions: List<Song>): Boolean =
        partyAutoplayLock.withLock {
            withContext(NonCancellable) {
                val party = DesktopListenTogether.state.value
                val waiting = partyUpcomingAfter(party.queue, party.playback, currentId)
                val waitingIds = waiting.mapTo(HashSet()) { it.videoId }
                val room = MAX_QUEUED_AUTOPLAY - waiting.count { it.fromAutoplay }
                val fresh = suggestions.filterNot { it.videoId in waitingIds }.take(room.coerceAtLeast(0))
                if (fresh.isEmpty()) return@withContext true
                DesktopListenTogether.queueAdd(fresh.map { it.toPartyTrack(0L) })
                val added = fresh.first().videoId
                withTimeoutOrNull(PARTY_AUTOPLAY_ECHO_TIMEOUT_MS) {
                    DesktopListenTogether.state.first { state -> state.queue.items.any { it.videoId == added } }
                } != null
            }
        }

    fun loadAutoplaySongs(playFirst: Boolean = false) {
        val current = selectedSong ?: return
        val party = DesktopListenTogether.state.value
        if (!DesktopAutoplay.enabled(party, autoplay) ||
            repeatMode == DesktopRepeatMode.ALL ||
            (party.inParty && DesktopAutoplay.supplierId(party) != party.you?.memberId)
        ) return

        if (dontRepeatSuggestions) sessionSongHistory += current

        // The station follows the end of what the listener chose, not the song that happens to be
        // playing: a track queued by hand, or one played on its own, becomes the base and the tail
        // is rebuilt around it. Not in a party, where the server's queue is the one topped up.
        val base = if (party.inParty) null else DesktopAutoplay.baseOf(liveQueue.songs, liveQueue.index)
        if (base != null && base.videoId != autoplayBaseId) {
            autoplayBaseId = base.videoId
            autoplayReserve = emptyList()
            autoplayJob?.cancel()
            autoplayJob = null
            autoplaySeed = null
            val trimmed = liveQueue.withoutAutoplay()
            if (trimmed !== liveQueue) {
                liveQueue = trimmed
                saveQueue()
            }
        }
        fun autoplayAhead() = liveQueue.songs.drop(liveQueue.index + 1).count { it.fromAutoplay }
        if (!party.inParty) {
            // Tracks already fetched go in first, so the queue stays full without a request.
            val room = MAX_QUEUED_AUTOPLAY - autoplayAhead()
            if (room > 0 && autoplayReserve.isNotEmpty()) {
                val queuedIds = liveQueue.songs.mapTo(HashSet()) { it.videoId }
                // One heard since it was fetched is dropped: see RecentlyHeard.
                val recent = RecentlyHeard.view()
                val usable = autoplayReserve.filter { it.videoId !in queuedIds && !recent.wasHeard(it) }
                val (take, rest) = DesktopAutoplay.split(usable, room)
                autoplayReserve = rest
                if (take.isNotEmpty()) {
                    liveQueue = liveQueue.append(take)
                    saveQueue()
                }
            }
        }
        // In a party the server's queue is the one being topped up, and this computer's copy of it
        // lags by however long reconcile is held off. Counted from the copy, a batch that had
        // already landed read as missing and the same station went out again.
        val queued = partyAutoplayWaiting(party, current.videoId) ?: autoplayAhead()
        // Outside a party the stock is what is queued plus what is held back, and the station is
        // asked for again only once that is down to a full queue.
        val needed = if (party.inParty) {
            MAX_QUEUED_AUTOPLAY - queued
        } else {
            DesktopAutoplay.neededFor(queued, autoplayReserve.size)
        }
        if (needed <= 0 && !playFirst) return
        // One request per seed.
        if (!playFirst && autoplaySeed == current.videoId) return
        autoplaySeed = current.videoId

        autoplayJob?.cancel()
        autoplayJob = scope.launch {
            var remaining = needed.coerceAtLeast(1)
            var emptyRefreshesRemaining = 1
            // Which song seeds the station, as on the phone: this one, the last one queued, then the
            // rest. Music already queued (Recents, say) often has nothing new in its station, so a
            // pass tries several seeds back to back before it waits.
            var attempt = 0
            var passAttempts = 0
            while (isActive) {
                DesktopTrackLog.log("autoplay: building a station from '${current.title}'")
                val at = liveQueue.songs.size
                // What the queue holds — the party's too — plus everything this session has
                // already offered.
                val partyQueue = DesktopListenTogether.state.value
                    .takeIf { it.inParty }?.queue?.items.orEmpty().map { it.toDesktopSong() }
                val suggestions = DesktopAutoplay.tracksFor(
                    existing = if (dontRepeatSuggestions) {
                        liveQueue.songs + partyQueue + autoplayReserve + sessionSongHistory
                    } else {
                        liveQueue.songs + partyQueue + autoplayReserve
                    },
                    seedSong = if (attempt == 0 && base != null) {
                        base
                    } else {
                        AutoplayRefill.seedOrder(liveQueue.index, liveQueue.songs.size)
                            .let { order -> order.getOrNull(attempt % order.size.coerceAtLeast(1)) }
                            ?.let { liveQueue.songs.getOrNull(it) }
                            ?.takeIf { attempt > 0 } ?: current
                    },
                    limit = remaining,
                    // Songs heard in the last hours stay out; only once a whole pass of seeds has
                    // found nothing else may a batch fall back on them.
                    allowHeardFallback = attempt >= AutoplayRefill.SEEDS_PER_PASS,
                ).getOrElse { failure ->
                    DesktopTrackLog.log("autoplay: could not build a station: ${failure.message}")
                    emptyList()
                }
                // The listener may have moved on while the station was being fetched; appending
                // then would attach it to the wrong seed.
                val latestParty = DesktopListenTogether.state.value
                if (selectedSong?.videoId != current.videoId ||
                    !DesktopAutoplay.enabled(latestParty, autoplay) ||
                    (latestParty.inParty && DesktopAutoplay.supplierId(latestParty) != latestParty.you?.memberId)
                ) return@launch
                if (suggestions.isEmpty()) {
                    DesktopTrackLog.log("autoplay: no station came back for '${current.title}'")
                    if (liveQueue.index < 0) return@launch
                    // The tail must stay full: try the next seed at once, a few per pass, then
                    // wait and go again for as long as this track is the one playing.
                    attempt++
                    if (++passAttempts < AutoplayRefill.SEEDS_PER_PASS) {
                        delay(AutoplayRefill.NEXT_SEED_DELAY_MS)
                    } else {
                        passAttempts = 0
                        delay(if (emptyRefreshesRemaining-- > 0) AutoplayRefill.RETRY_DELAY_MS else AutoplayRefill.WATCHDOG_MS)
                    }
                    remaining = (
                        if (latestParty.inParty) {
                            AutoplayRefill.missing(autoplayAhead())
                        } else {
                            DesktopAutoplay.neededFor(autoplayAhead(), autoplayReserve.size)
                        }
                        ).coerceAtLeast(1)
                    continue
                }
                // The station carries on from what was playing, so it keeps that queue's origin —
                // Android holds the source on every queue item, not just the ones picked by hand.
                val inherited = current.playbackSource?.let {
                    DesktopQueueSource(it, current.playbackSourceType ?: PlaybackSourceType.QUEUE, current.playbackSourceId)
                }
                val queuedSuggestions = suggestions.map { it.withSource(inherited) }
                if (latestParty.inParty) {
                    // Match the phone: the server owns the party queue. Do not mutate this one
                    // device first; queueAdd is echoed back and all members apply it atomically.
                    val landed = topUpPartyAutoplay(current.videoId, queuedSuggestions)
                    if (!landed) {
                        autoplaySeed = null
                        DesktopTrackLog.log("autoplay: party refused the queue top-up; retry is armed")
                        return@launch
                    }
                    if (playFirst) DesktopListenTogether.next()
                } else {
                    // What does not fit waits in the reserve for the queue to make room. Playing the
                    // first one on the spot needs it queued, so that batch goes in whole.
                    val (toQueue, held) = if (playFirst) {
                        queuedSuggestions to emptyList()
                    } else {
                        DesktopAutoplay.split(queuedSuggestions, MAX_QUEUED_AUTOPLAY - autoplayAhead())
                    }
                    liveQueue = liveQueue.append(toQueue)
                    saveQueue()
                    autoplayReserve = (autoplayReserve + held).distinctBy { it.videoId }
                    // The mix continues from where it was added rather than starting a queue of
                    // its own.
                    if (playFirst) playQueueIndex(at)
                }
                if (dontRepeatSuggestions) sessionSongHistory += suggestions
                DesktopTrackLog.log(
                    "autoplay: queued ${suggestions.size} after '${current.title}'",
                )
                // A batch can come back short; keep asking, from an earlier seed, until full.
                if (latestParty.inParty || playFirst) return@launch
                val stillMissing = DesktopAutoplay.neededFor(autoplayAhead(), autoplayReserve.size)
                if (stillMissing <= 0) return@launch
                remaining = stillMissing
                delay(AutoplayRefill.NEXT_SEED_DELAY_MS)
                attempt++
            }
        }
    }

    /**
     * Turning AutoPlay on or off, and what that does to the queue.
     *
     * Android runs one path for this — `toggleAutoplayFromNotification` — whether the switch was
     * thrown in the player or anywhere else, and it does more than set a flag. Off drops the
     * suggestions it had already queued, because switching it off is the listener saying they do
     * not want them. On clears the seed first, so the station is fetched again for the track
     * already playing rather than being refused as one this seed has been loaded for.
     */
    fun setAutoplay(enabled: Boolean) {
        if (DesktopListenTogether.state.value.controlsLocked) return
        autoplay = enabled
        persistence.saveBoolean("autoplay", enabled)
        autoplayJob?.cancel()
        autoplayJob = null
        autoplaySeed = null
        if (DesktopListenTogether.state.value.inParty) {
            // As on the phone, the server owns the effective setting and queue while connected.
            // Keep the personal preference for after leaving, but do not trim or top up this one
            // device ahead of the server's state broadcast.
            DesktopListenTogether.setAutoplay(enabled)
            return
        }
        if (enabled) {
            loadAutoplaySongs()
        } else {
            autoplayReserve = emptyList()
            autoplayBaseId = null
            val trimmed = liveQueue.withoutAutoplay()
            if (trimmed !== liveQueue) {
                liveQueue = trimmed
                saveQueue()
            }
        }
    }

    fun playNext() {
        if (DesktopListenTogether.state.value.controlsLocked) return
        if (deviceTransport { it.skipNext() }) return
        if (remoteTransport { DesktopListenTogether.next() }) return
        // Automix on skip: when enabled and the next deck is already prepared, blend into it over a
        // short crossfade instead of cutting. The blend's own hand-off advances the queue, so a
        // successful mix returns here without touching liveQueue; anything else falls through to the
        // ordinary skip below.
        if (automixOnSkip && repeatMode != DesktopRepeatMode.ONE) {
            val currentId = selectedSong?.videoId
            val upcoming = currentId?.let {
                liveQueue.followingFor(it, repeatAll = repeatMode == DesktopRepeatMode.ALL)
            }
            if (upcoming != null && playbackEngine.beginSkipMix(upcoming.videoId, SKIP_MIX_ON_SKIP_SECONDS)) {
                return
            }
        }
        when {
            liveQueue.hasNext -> {
                liveQueue = liveQueue.next()
                playCurrent()
            }
            repeatMode == DesktopRepeatMode.ALL && liveQueue.songs.isNotEmpty() -> {
                liveQueue = liveQueue.copy(index = 0)
                playCurrent()
            }
            DesktopAutoplay.enabled(DesktopListenTogether.state.value, autoplay) ->
                loadAutoplaySongs(playFirst = true)
        }
    }

    fun playPrevious() {
        if (DesktopListenTogether.state.value.controlsLocked) return
        if (deviceTransport { it.skipPrevious() }) return
        if (remoteTransport { DesktopListenTogether.previous() }) return
        val positionMs = playbackEngine.state.value.positionMs

        // After 10 seconds, Previous restarts the current song.
        if (positionMs > BACK_RESTARTS_AFTER_MS) {
            playbackEngine.seekTo(0L)
            partySyncHolder[0]?.onLocalIntent()
            return
        }

        // Within 10 seconds, Previous goes to the previous song in queue.
        if (!liveQueue.hasPrevious) return
        liveQueue = liveQueue.previous()
        playCurrent()
    }

    /**
     * Shuffle rearranges the queue rather than switching playback to a hidden random order, so what
     * the queue shows stays what plays.
     */
    fun setShuffle(enabled: Boolean) {
        if (DesktopListenTogether.state.value.controlsLocked) return
        shuffle = enabled
        persistence.saveBoolean("shuffle", enabled)
        liveQueue = if (enabled) {
            preShuffleOrder = liveQueue.orderKeys()
            liveQueue.shuffledAhead(looping = repeatMode == DesktopRepeatMode.ALL)
        } else {
            liveQueue.inOrderOf(preShuffleOrder).also { preShuffleOrder = emptyList() }
        }
        saveQueue()
        partySyncHolder[0]?.onLocalIntent()
    }

    fun closePlaylistDialogs() {
        overlays.playlistDialog = false
        playlistTarget = null
        overlays.rename = false
        overlays.delete = false
        overlays.reorder = false
        playlistError = null
        playlistBusy = false
    }

    /** Creates a playlist — on the account when there is one, otherwise here. */
    fun createPlaylist(title: String, privacy: PlaylistPrivacy) {
        val name = title.trim()
        if (name.isBlank()) return
        val seed = playlistTarget
        // A track from another source cannot go in an account playlist, so the playlist made to
        // hold it is one kept here.
        if (!DesktopYouTubeAuth.isSignedIn || (seed != null && !DesktopSearchClient.isVideoId(seed.videoId))) {
            playlists = playlists + DesktopPlaylist(title = name, songs = listOfNotNull(seed))
            persistence.savePlaylists(playlists)
            closePlaylistDialogs()
            return
        }
        playlistBusy = true
        playlistError = null
        scope.launch {
            DesktopSearchClient.createPlaylist(name, privacy, listOfNotNull(seed?.videoId))
                .onSuccess { playlistId ->
                    closePlaylistDialogs()
                    editPlaylistShelf { items ->
                        val card = ShelfItem(
                            title = name,
                            // Only what this request itself establishes: an unseeded playlist gets
                            // a card of just its name rather than a guess at what the feed will
                            // call it.
                            subtitle = if (seed != null) "1 song" else "",
                            thumbnailUrl = seed?.thumbnailUrl,
                            videoId = null,
                            browseId = "VL$playlistId",
                        )
                        // Leads the shelf because it is the newest, which is the order the feed
                        // itself comes in.
                        listOf(card) + items.filterNot { it.browseId == card.browseId }
                    }
                    libraryStale = true
                }
                .onFailure {
                    playlistBusy = false
                    playlistError = it.message ?: "Could not create the playlist"
                }
        }
    }

    fun openPlaylist(playlist: DesktopPlaylist) {
        showCollection(
            DesktopCollection(
                browseId = playlist.id,
                title = playlist.title,
                subtitle = "Playlist • ${playlist.songs.size} songs",
                thumbnailUrl = playlist.songs.firstOrNull()?.thumbnailUrl,
                type = BrowseType.PLAYLIST,
                songs = playlist.songs,
            ),
        )
    }

    /**
     * Keeps an imported Spotify playlist where the phone does: on the account when signed in,
     * otherwise on this computer, which is also the fallback if the account refuses it. Returns a
     * note only for that fallback.
     */
    suspend fun importSpotifyPlaylist(title: String, songs: List<Song>): String? {
        val signedIn = DesktopYouTubeAuth.isSignedIn
        if (signedIn) {
            val created = DesktopSearchClient.createPlaylist(title, PlaylistPrivacy.PRIVATE, songs.map(Song::videoId))
            created.getOrNull()?.let { playlistId ->
                editPlaylistShelf { items ->
                    val card = ShelfItem(
                        title = title,
                        subtitle = "${songs.size} songs",
                        thumbnailUrl = songs.firstOrNull()?.thumbnailUrl,
                        videoId = null,
                        browseId = "VL$playlistId",
                    )
                    listOf(card) + items.filterNot { it.browseId == card.browseId }
                }
                libraryStale = true
                openCollection("VL$playlistId")
                return null
            }
            DesktopTrackLog.log("spotify import: account playlist failed: ${created.exceptionOrNull()?.message}")
        }
        val playlist = DesktopPlaylist(title = title, songs = songs)
        playlists = playlists + playlist
        persistence.savePlaylists(playlists)
        openPlaylist(playlist)
        return if (signedIn) {
            DesktopStrings.format(
                "spotify_import_local_fallback",
                title,
                fallback = "Couldn't create it on YouTube Music, so '%1\$s' was saved on this device instead.",
            )
        } else {
            null
        }
    }

    /**
     * Files the picker's ticks as they stood when it closed: the track goes into every ticked
     * playlist and out of every one that held it and was unticked. One notice says how it went.
     */
    fun fileToPlaylists(add: List<DesktopPlaylistChoice>, remove: List<DesktopPlaylistChoice>) {
        val song = playlistTarget ?: return
        val held = playlistHoldingEntries.toMap()
        scope.launch {
            var added = 0
            var removed = 0
            var failed = 0
            val have = downloads.mapTo(HashSet(), Song::videoId)
            for (choice in add) {
                val local = choice.local
                val account = choice.account
                when {
                    local != null -> {
                        playlists = playlists.map { current ->
                            if (current.id == local.id) current.copy(songs = (current.songs + song).distinctBy(Song::videoId)) else current
                        }
                        persistence.savePlaylists(playlists)
                        DesktopDownloadManager.autoDownload(local.id, song, have)
                        added++
                    }
                    account != null -> DesktopSearchClient.addToPlaylist(account.playlistId, listOf(song.videoId))
                        .onSuccess {
                            DesktopDownloadManager.autoDownload(account.playlistId, song, have)
                            DesktopDownloadManager.autoDownload("VL${account.playlistId}", song, have)
                            libraryStale = true
                            added++
                        }
                        .onFailure {
                            DesktopTrackLog.log("playlist: could not add ${song.videoId}: ${it.message}")
                            failed++
                        }
                }
            }
            for (choice in remove) {
                val local = choice.local
                val account = choice.account
                when {
                    local != null -> {
                        playlists = playlists.map { current ->
                            if (current.id == local.id) current.copy(songs = current.songs.filterNot { it.videoId == song.videoId }) else current
                        }
                        persistence.savePlaylists(playlists)
                        removed++
                    }
                    account != null -> {
                        val setVideoId = held[choice.id]?.setVideoId
                        if (setVideoId == null) {
                            failed++
                        } else {
                            DesktopSearchClient.removeFromPlaylist(account.playlistId, listOf(setVideoId to song.videoId))
                                .onSuccess {
                                    libraryStale = true
                                    removed++
                                }
                                .onFailure {
                                    DesktopTrackLog.log("playlist: could not remove ${song.videoId}: ${it.message}")
                                    failed++
                                }
                        }
                    }
                }
            }
            DesktopPlayerHost.showMessage(
                when {
                    failed > 0 -> DesktopStrings["failed", "Failed"]
                    added > 0 -> DesktopStrings["song_added_to_playlist", "Added to playlist"]
                    else -> DesktopStrings["song_removed_from_playlist", "Removed from the playlist"]
                },
            )
        }
    }

    /** Saves the current live queue or station as a playlist (on YouTube Music if signed in, or locally). */
    fun saveCurrentQueueAsPlaylist() {
        val songs = liveQueue.songs.filterNot { it.isUnresolvedSpotify }
        if (songs.isEmpty()) return
        val title = liveQueue.current?.radioName?.takeIf(String::isNotBlank)?.let { "$it Radio" }
            ?: liveQueue.current?.playbackSource?.takeIf(String::isNotBlank)
            ?: "Saved Queue"
        if (DesktopYouTubeAuth.isSignedIn && songs.all { DesktopSearchClient.isVideoId(it.videoId) }) {
            scope.launch {
                DesktopSearchClient.createPlaylist(title, PlaylistPrivacy.PRIVATE, songs.map(Song::videoId))
                    .onSuccess { playlistId ->
                        editPlaylistShelf { items ->
                            val card = ShelfItem(
                                title = title,
                                subtitle = "${songs.size} songs",
                                thumbnailUrl = songs.firstOrNull()?.thumbnailUrl,
                                videoId = null,
                                browseId = "VL$playlistId",
                            )
                            listOf(card) + items.filterNot { it.browseId == card.browseId }
                        }
                        libraryStale = true
                        DesktopPlayerHost.showMessage("Saved '$title' to YouTube Music")
                    }
                    .onFailure {
                        playlists = playlists + DesktopPlaylist(title = title, songs = songs)
                        persistence.savePlaylists(playlists)
                        DesktopPlayerHost.showMessage("Saved '$title' on this device")
                    }
            }
        } else {
            playlists = playlists + DesktopPlaylist(title = title, songs = songs)
            persistence.savePlaylists(playlists)
            DesktopPlayerHost.showMessage("Saved '$title'")
        }
    }

    fun exportOpenPlaylist() {
        val collection = openedCollection ?: return
        val sourceKey = when {
            collection.browseId.startsWith(SPOTIFY_PAGE_PREFIX) -> collection.browseId
            playlists.any { it.id == collection.browseId } -> LOCAL_PLAYLIST_PREFIX + collection.browseId
            else -> collection.browseId
        }
        exportJob?.cancel()
        exportJob = scope.launch {
            val result = DesktopPlaylistExporter.export(
                persistence = persistence,
                localId = sourceKey,
                title = collection.title,
                songs = collection.songs,
                onState = { exportState = it },
            )
            if (result is ExportState.Done) {
                libraryStale = true
            }
        }
    }

    playbackEngine = remember {
        DesktopPlaybackEngine(
            onEnded = {
                selectedSong?.let(DesktopScrobbling::onPlaybackEnded)
                if (DesktopSleepTimer.afterTrack.value) {
                    DesktopSleepTimer.cancel()
                } else if (repeatMode == DesktopRepeatMode.ONE) {
                    // Replayed in place. [startSong] makes the track a queue of one, which threw
                    // the rest of the queue away the first time it repeated.
                    val song = selectedSong
                    if (song != null && liveQueue.current?.videoId == song.videoId) {
                        playCurrent()
                    } else {
                        song?.let { startSong(it, true) }
                    }
                } else {
                    playNext()
                }
            },
            onCrossfaded = { song ->
                scope.launch {
                    // The queue moves with the audio. Only the selection used to, which left the
                    // queue on the track that had just finished — so Next "advanced" onto the song
                    // already playing, and every later skip landed one behind.
                    liveQueue = liveQueue.afterHandoffTo(song.videoId)
                    saveQueue()
                    selectedSong = song
                    history = (listOf(song) + history.filterNot { it.videoId == song.videoId }).take(50)
                    persistence.saveHistory(history)
                    DesktopScrobbling.updateNowPlaying(song)
                    partySyncHolder[0]?.onLocalIntent()
                }
            },
        )
    }
    val partySync = remember(playbackEngine) {
        DesktopPartySync(
            scope = scope,
            engine = playbackEngine,
            playTrack = { shared, at ->
                // The phone's PartySync.load: the party's running order, standing on its track —
                // so the queue on screen moves with the song rather than keeping the old one as
                // "now playing" and the new one as the first thing still to come.
                val songs = DesktopQueue.adopt(liveQueue.songs, shared.map { it.toDesktopSong() })
                liveQueue = DesktopQueue(songs, at.coerceIn(songs.indices)).trimmed()
                liveQueue.current?.let { song ->
                    selectedSong = song
                    playbackEngine.load(song, playWhenReady = false)
                }
            },
            localQueue = { liveQueue.songs to liveQueue.index },
            applyPartyUpcoming = { upcoming ->
                val aligned = liveQueue.withPartyUpcoming(upcoming.map { it.toDesktopSong() })
                if (aligned !== liveQueue) liveQueue = aligned
            },
            applyPartyAutoplay = { _ ->
                // The party setting overrides the personal preference only while connected. The
                // phone deliberately does not persist it or delete queue rows on this device.
                autoplayJob?.cancel()
                autoplayJob = null
                autoplaySeed = null
            },
            onEnteredParty = {
                if (personalQueueStash == null) {
                    personalQueueStash = liveQueue
                    personalPositionStash = playbackEngine.state.value.positionMs
                    personalPlayingStash = playbackEngine.state.value.isPlaying
                }
            },
            onLeftParty = {
                personalQueueStash?.let { stashed ->
                    liveQueue = stashed
                    selectedSong = stashed.current
                    stashed.current?.let {
                        playbackEngine.load(it, personalPlayingStash, personalPositionStash)
                    }
                    saveQueue()
                }
                personalQueueStash = null
            },
        )
    }
    val deviceLink = remember(playbackEngine) {
        DesktopDeviceLink(
            scope = scope,
            account = DesktopListenTogether.account,
            engine = playbackEngine,
            queue = { liveQueue },
            setQueue = { replaced ->
                liveQueue = replaced
                selectedSong = replaced.current
                saveQueue()
            },
            next = { playNext() },
            previous = { playPrevious() },
            enqueue = { song, next -> enqueue(song, next) },
            say = { DesktopPlayerHost.showMessage(it.english()) },
            userPlay = {
                if (DesktopListenTogether.state.value.controlsLocked) {
                    if (!playbackEngine.state.value.isPlaying) partySync.handleLockedPlayPause()
                } else {
                    playbackEngine.play()
                    partySync.onLocalIntent()
                }
            },
            userPause = {
                if (DesktopListenTogether.state.value.controlsLocked) {
                    if (playbackEngine.state.value.isPlaying) partySync.handleLockedPlayPause()
                } else {
                    playbackEngine.pause()
                    partySync.onLocalIntent()
                }
            },
            userSeek = { positionMs ->
                if (!DesktopListenTogether.state.value.controlsLocked) {
                    playbackEngine.seekTo(positionMs)
                    partySync.onLocalIntent()
                }
            },
        )
    }
    // Set before the window first draws, since the player reads its overlay straight away.
    deviceLinkHolder[0] = deviceLink
    DisposableEffect(deviceLink) {
        DesktopListenTogether.account.start()
        DesktopListenTogether.mirrorPartyToAccount()
        deviceLink.start()
        val connectingWatch = scope.launch { deviceLink.connecting.collect { DesktopPlayerHost.setConnectingDevice(it) } }
        DesktopPlayerHost.onPickDevice = { id, force -> deviceLink.pick(id, force) }
        DesktopPlayerHost.onComeBack = { deviceLink.comeBack() }
        var lastDesktopVolumeSendMs = 0L
        var lastDesktopSentVolume = -1f
        var desktopVolumeJob: kotlinx.coroutines.Job? = null
        DesktopPlayerHost.onSetDeviceVolume = { id, vol ->
            val clamped = vol.coerceIn(0f, 1f)
            val selfId = DesktopListenTogether.account.state.value.selfId
            DesktopListenTogether.account.updateDeviceVolume(id, clamped)
            if (id == selfId || DesktopListenTogether.account.state.value.self?.deviceId == id) {
                playbackEngine.setVolume(clamped)
            } else {
                desktopVolumeJob?.cancel()
                val now = System.currentTimeMillis()
                val elapsed = now - lastDesktopVolumeSendMs
                fun send() {
                    lastDesktopVolumeSendMs = System.currentTimeMillis()
                    lastDesktopSentVolume = clamped
                    DesktopListenTogether.account.command(
                        to = id,
                        action = com.music.bitchord.data.listentogether.account.DeviceActions.SET_VOLUME,
                        payload = kotlinx.serialization.json.buildJsonObject {
                            put("volume", kotlinx.serialization.json.JsonPrimitive(clamped.toDouble()))
                        },
                    )
                }
                if (elapsed >= 50L || clamped == 0f || clamped == 1f) {
                    send()
                } else {
                    desktopVolumeJob = scope.launch {
                        kotlinx.coroutines.delay(50L - elapsed)
                        send()
                    }
                }
            }
        }
        onDispose {
            if (deviceLinkHolder[0] === deviceLink) deviceLinkHolder[0] = null
            runCatching { connectingWatch.cancel() }
            DesktopPlayerHost.resetDeviceCallbacks()
        }
    }
    DisposableEffect(partySync) {
        partySyncHolder[0] = partySync
        partySync.start()
        onDispose {
            partySync.stop()
            if (partySyncHolder[0] === partySync) partySyncHolder[0] = null
        }
    }
    fun togglePlayPauseFromUser() {
        if (deviceTransport { if (it.overlay.value?.isPlaying == true) it.pause() else it.play() }) return
        if (remoteTransport {
                // What was last asked, not the last echo: a second press before the echo would
                // otherwise send the first one again.
                val at = DesktopListenTogether.shownPositionMs()
                if (DesktopListenTogether.shownPlaying()) DesktopListenTogether.pause(at)
                else DesktopListenTogether.play(at)
            }
        ) return
        if (partySync.handleLockedPlayPause()) return
        playbackEngine.togglePlayPause()
        partySync.onLocalIntent()
    }
    fun playFromUser() {
        if (deviceTransport { it.play() }) return
        if (remoteTransport { DesktopListenTogether.play(DesktopListenTogether.shownPositionMs()) }) return
        if (DesktopListenTogether.state.value.controlsLocked) {
            if (!playbackEngine.state.value.isPlaying) partySync.handleLockedPlayPause()
            return
        }
        playbackEngine.play()
        partySync.onLocalIntent()
    }
    fun pauseFromUser() {
        if (deviceTransport { it.pause() }) return
        if (remoteTransport { DesktopListenTogether.pause(DesktopListenTogether.shownPositionMs()) }) return
        if (DesktopListenTogether.state.value.controlsLocked) {
            if (playbackEngine.state.value.isPlaying) partySync.handleLockedPlayPause()
            return
        }
        playbackEngine.pause()
        partySync.onLocalIntent()
    }
    val mprisController = remember(playbackEngine) {
        DesktopMprisController(
            onPlay = ::playFromUser,
            onPause = ::pauseFromUser,
            onPlayPause = ::togglePlayPauseFromUser,
            onNext = ::playNext,
            onPrevious = ::playPrevious,
            onShuffleChanged = { enabled ->
                shuffle = enabled
                persistence.saveBoolean("shuffle", enabled)
            },
            onLoopStatusChanged = { status ->
                repeatMode = when (status) {
                    "Track" -> DesktopRepeatMode.ONE
                    "Playlist" -> DesktopRepeatMode.ALL
                    else -> DesktopRepeatMode.OFF
                }
                persistence.saveString("repeat_mode", repeatMode.name)
            },
            onRateChanged = { value ->
                playbackSpeed = value.toFloat().coerceIn(0.25f, 3.0f)
                persistence.saveString("playback_speed", playbackSpeed.toString())
            },
            onVolumeChanged = { value ->
                volume = value.toFloat().coerceIn(0.0f, 1.0f)
                persistence.saveString("volume", volume.toString())
            },
            onSeek = { positionMs ->
                if (!deviceTransport { it.seekTo(positionMs) } && !DesktopListenTogether.state.value.controlsLocked) {
                    playbackEngine.seekTo(positionMs)
                    partySync.onLocalIntent()
                }
            },
        )
    }
    DisposableEffect(mprisController) {
        mprisController.start()
        onDispose { mprisController.stop() }
    }
    // The Windows half of the same idea. Linux has MPRIS above; on Windows this
    // is what the media keys and the volume flyout's card talk to.
    DisposableEffect(playbackEngine) {
        DesktopWindowsMedia.start(
            DesktopWindowsMedia.Controller(
                onPlay = ::playFromUser,
                onPause = ::pauseFromUser,
                onNext = ::playNext,
                onPrevious = ::playPrevious,
                onStop = ::pauseFromUser,
                onSeek = { positionMs ->
                    if (!DesktopListenTogether.state.value.controlsLocked) {
                        playbackEngine.seekTo(positionMs)
                        partySync.onLocalIntent()
                    }
                },
            ),
        )
        onDispose { DesktopWindowsMedia.stop() }
    }
    DisposableEffect(playbackEngine) {
        DesktopWindowsThumbar.bind { action ->
            when (action) {
                DesktopWindowsThumbar.Action.TOGGLE_SHUFFLE -> setShuffle(!shuffle)
                DesktopWindowsThumbar.Action.PREVIOUS -> playPrevious()
                DesktopWindowsThumbar.Action.TOGGLE_PLAY -> if (selectedSong != null) togglePlayPauseFromUser()
                DesktopWindowsThumbar.Action.NEXT -> playNext()
                DesktopWindowsThumbar.Action.CYCLE_REPEAT -> {
                    val next = repeatMode.next()
                    repeatMode = next
                    persistence.saveString("repeat_mode", next.name)
                }
            }
        }
        onDispose { DesktopWindowsThumbar.dispose() }
    }

    LaunchedEffect(playbackSpeed) { playbackEngine.setPlaybackSpeed(playbackSpeed) }
    LaunchedEffect(volume) { playbackEngine.setVolume(volume) }
    LaunchedEffect(audioQuality) { playbackEngine.setAudioQuality(audioQuality.name) }
    LaunchedEffect(automixPerformance) {
        playbackEngine.setAutomixPerformance(automixPerformance)
    }
    // Every one of the seven settings renders the same curve, so they are collected together
    // rather than destructured — seven sources of one tuning is seven chances to read them in the
    // wrong order.
    val eqEnabled by DesktopEqualizerSettings.enabled.collectAsState()
    val eqMode by DesktopEqualizerSettings.mode.collectAsState()
    val eqToneX by DesktopEqualizerSettings.toneX.collectAsState()
    val eqToneY by DesktopEqualizerSettings.toneY.collectAsState()
    val eqFocused by DesktopEqualizerSettings.focused.collectAsState()
    val eqBalance by DesktopEqualizerSettings.balance.collectAsState()
    val eqBands by DesktopEqualizerSettings.bands.collectAsState()
    val replayGainEnabled by DesktopEqualizerSettings.replayGainEnabled.collectAsState()
    val replayGainPreamp by DesktopEqualizerSettings.replayGainPreamp.collectAsState()
    val replayGainAlbum by DesktopEqualizerSettings.replayGainAlbum.collectAsState()
    val replayGainPreventClipping by DesktopEqualizerSettings.replayGainPreventClipping.collectAsState()

    LaunchedEffect(eqEnabled, eqMode, eqToneX, eqToneY, eqFocused, eqBalance, eqBands) {
        playbackEngine.setEqualizer(eqEnabled, DesktopEqualizerSettings.curve(), eqBalance)
    }
    LaunchedEffect(replayGainEnabled, replayGainPreamp, replayGainAlbum, replayGainPreventClipping) {
        playbackEngine.setReplayGain(replayGainEnabled, replayGainPreamp, replayGainAlbum, replayGainPreventClipping)
    }
    LaunchedEffect(spatialAudio, skipSilence, outputPrecision) {
        playbackEngine.setSpatialAudio(spatialAudio)
        playbackEngine.setSkipSilence(skipSilence)
        playbackEngine.setOutputPrecision(outputPrecision)
    }
    // Not while listening together, exactly as on the phone: a blend starts the next track early,
    // by a length this computer decides from its own copy of the audio, so every member would begin
    // the next song at a different moment and be dragged back by a correcting seek. The transition a
    // party shares is the plain one. The settings themselves are left alone and come back after.
    val inParty = partyState.inParty
    // The Automix models are downloaded on first use, both when it is switched on and at launch.
    LaunchedEffect(automix) {
        if (automix) DesktopAutomixModels.ensureDownloaded() else DesktopAutomixModels.cancel()
    }
    LaunchedEffect(automix, automixOnSkip, automixSkipAlbums, automixAnalyzeAlbums, automixPhraseBars, crossfadeSeconds, inParty, audioQuality, selectedSong?.videoId, queue, liveQueue.index, shuffle, repeatMode) {
        playbackEngine.setAutomixEnabled(automix && !inParty)
        playbackEngine.setAutomixSkipAlbums(automixSkipAlbums, automixAnalyzeAlbums)
        playbackEngine.setAutomixPhraseBars(if (automix && !inParty) automixPhraseBars else 0)
        playbackEngine.setCrossfadeSeconds(if (inParty) 0 else crossfadeSeconds)
        // A party mixes only with the plain transition, so a skip there cuts like it always did.
        playbackEngine.setSkipMixEnabled(automixOnSkip && !inParty)
        // Exactly what Next would play, so a crossfade can never blend into anything else. Shuffle
        // is already the queue's order; picking "the first track that is not this one" under it
        // blended into a song from history whenever the current one was not at the top.
        // Repeat-one prepares nothing: the track ends and [onEnded] starts it again, rather than
        // blending into the next one.
        val next = selectedSong
            ?.takeIf { repeatMode != DesktopRepeatMode.ONE }
            ?.let { liveQueue.followingFor(it.videoId, repeatAll = repeatMode == DesktopRepeatMode.ALL) }
        playbackEngine.prepareNext(next)
    }
    // Topped up on every track change, the way Android does it, rather than only once the queue has
    // run dry.
    LaunchedEffect(selectedSong?.videoId, autoplay, repeatMode) {
        loadAutoplaySongs()
    }
    val partyAutoplaySupplier = DesktopAutoplay.supplierId(partyState)
    LaunchedEffect(
        partyState.code,
        partyState.playback.autoplayEnabled,
        partyAutoplaySupplier,
    ) {
        if (partyState.inParty &&
            partyState.playback.autoplayEnabled &&
            partyAutoplaySupplier == partyState.you?.memberId
        ) {
            autoplayJob?.cancel()
            autoplayJob = null
            autoplaySeed = null
            loadAutoplaySongs()
        }
    }
    // Loads the restored track paused, once, so pressing play resumes it instead of doing nothing.
    LaunchedEffect(Unit) {
        val restored = liveQueue.current ?: return@LaunchedEffect
        if (!DesktopListenTogether.state.value.inParty) playbackEngine.load(restored, playWhenReady = false)
    }
    LaunchedEffect(liveQueue.songs.size, liveQueue.index, partyState.queue.seq) {
        val currentId = selectedSong?.videoId
        // A track queued by hand (or taken out) moves the end of what the listener chose, and the
        // station follows that end: rebuild the tail around the new one.
        if (!partyState.inParty && DesktopAutoplay.enabled(partyState, autoplay)) {
            val base = DesktopAutoplay.baseOf(liveQueue.songs, liveQueue.index)
            if (base != null && base.videoId != autoplayBaseId) {
                loadAutoplaySongs()
                return@LaunchedEffect
            }
        }
        val shouldRefresh = DesktopAutoplay.queueNeedsRefresh(
            enabled = DesktopAutoplay.enabled(partyState, autoplay),
            repeatAll = repeatMode == DesktopRepeatMode.ALL,
            currentIndex = liveQueue.index,
            itemCount = liveQueue.songs.size,
            loadInProgress = autoplayJob?.isActive == true,
        )
        // Only re-arm a seed that has already been attempted. The track-change effect above owns
        // the initial load; this effect owns later local or server queue edits that expose a tail.
        if (shouldRefresh && currentId != null && autoplaySeed == currentId) {
            autoplayJob = null
            autoplaySeed = null
            loadAutoplaySongs()
        }
    }
    LaunchedEffect(Unit) {
        var isFadingForSleep = false
        while (currentCoroutineContext().isActive) {
            delay(100L)
            val remainingMs = DesktopSleepTimer.remainingMs()
            if (DesktopSleepTimer.isExpired()) {
                DesktopSleepTimer.cancel()
                playbackEngine.pause()
                playbackEngine.setVolume(volume)
                isFadingForSleep = false
            } else if (remainingMs != null && remainingMs in 1..4_000L && playbackEngine.state.value.isPlaying) {
                isFadingForSleep = true
                val fraction = (remainingMs.toFloat() / 4_000f).coerceIn(0f, 1f)
                playbackEngine.setVolume(volume * fraction)
            } else if (isFadingForSleep) {
                isFadingForSleep = false
                playbackEngine.setVolume(volume)
            }
        }
    }
    val enginePlayback by playbackEngine.state.collectAsState()
    // While another of the person's devices is the speaker, the player draws that device's clock.
    val remotePlayback by deviceLink.overlay.collectAsState()
    val playback = remotePlayback ?: enginePlayback

    // The shared player reads the playhead off this one object, and only where it
    // draws it — see PlaybackPosition — so a tick never recomposes the player.
    val playerPosition = remember { PlaybackPosition() }
    LaunchedEffect(playbackEngine, deviceLink) {
        // While another device is the speaker the bar follows its clock, not this computer's own
        // (which is paused at wherever the hand-over left it).
        kotlinx.coroutines.flow.combine(playbackEngine.state, deviceLink.overlay) { own, remote -> own to remote }
            .collect { (own, remote) ->
                // The audio thread's own timestamp, not this collector's: it runs on the UI thread and
                // gets to a reading as late as the UI is busy.
                val shown = remote ?: own
                playerPosition.report(shown.positionMs, shown.positionSampledAtNanos)
                playerPosition.seeks = shown.seeks
                playerPosition.advancing = if (remote != null) remote.isPlaying && !remote.isLoading else !own.awaitingAudio
            }
    }

    // Lyrics and motion artwork follow whatever is *playing*, not whatever page happens to be open.
    // This is where Android keeps it — `MainActivity`, keyed on the player's own track — so the
    // lookup starts the moment a track does and the panel is already populated by the time anyone
    // opens the player. Run from the player page instead, nothing was fetched until it was opened,
    // and a track half a minute in then showed a skeleton and arrived mid-song.
    var lyrics by remember { mutableStateOf<DesktopLyrics?>(null) }
    // The provider picked for this track in the player's lyrics drawer, if any.
    var lyricsOnly by remember(selectedSong?.videoId) { mutableStateOf<String?>(null) }
    // A title and artist typed into the song menu's lyrics search, overriding the
    // track's own credits for the lookup — for a cover or a mislabelled upload.
    var lyricsQuery by remember(selectedSong?.videoId) { mutableStateOf<Pair<String, String>?>(null) }
    // Bumped on every search so re-running the same query still refetches.
    var lyricsSearchTick by remember(selectedSong?.videoId) { mutableStateOf(0) }
    // What each provider's most recent race turned up, so the song menu's
    // provider drawer can say "Found" or "Not found" per source, not just name
    // the winner. It is keyed on the track and is only ever added to, never
    // cleared mid-track: a repeat search a cache answers straight away fires no
    // callbacks, so clearing on start would blank the very states it should hold.
    val lyricsProviderResults = remember(selectedSong?.videoId) {
        mutableStateOf<Map<LyricsSource, LyricsProviderState>>(emptyMap())
    }
    var lyricsLoading by remember { mutableStateOf(false) }
    var lyricsError by remember { mutableStateOf<String?>(null) }
    var canvas by remember { mutableStateOf<DesktopCanvasArtwork?>(null) }

    // The length the lyrics are matched on, taken once per track. A better rendition swapped in
    // mid-song reports its own, slightly different length — or none, for a manifest — and keyed
    // on the live duration, every such upgrade threw away the lyrics on screen and fetched them
    // all over again. Only the playing track's own report counts: right after a skip, [playback]
    // still describes the track before.
    var lyricsLengthMs by remember(selectedSong?.videoId) { mutableStateOf(0L) }
    val playingLengthMs = playback.durationMs.takeIf { playback.song?.videoId == selectedSong?.videoId } ?: 0L
    LaunchedEffect(selectedSong?.videoId, playingLengthMs > 0L) {
        if (lyricsLengthMs <= 0L && playingLengthMs > 0L) lyricsLengthMs = playingLengthMs
    }

    // Keyed on the duration too: it lands a beat after the track, and a database match needs it,
    // so looking up against a length of zero would settle on the wrong recording.
    LaunchedEffect(
        selectedSong?.videoId,
        lyricsLengthMs,
        syncedLyrics,
        prioritizeSyllables,
        lyricsOn,
        lyricsOrder,
        lyricsOnly,
        lyricsQuery,
        lyricsSearchTick,
    ) {
        val current = selectedSong
        lyrics = null
        lyricsError = null
        if (current == null) {
            lyricsLoading = false
            return@LaunchedEffect
        }
        if (!syncedLyrics) {
            lyricsError = "Synced lyrics are switched off"
            lyricsLoading = false
            return@LaunchedEffect
        }
        // A length is what a database match is made on, and it lands a beat after the track. Looking
        // up without one would settle on whichever recording shares the name — so this waits, the
        // same way Android's `loadLyrics` turns the call away until a duration exists.
        val length = lyricsLengthMs.takeIf { it > 0L } ?: current.durationMillis()
        if (length <= 0L) {
            lyricsLoading = true
            return@LaunchedEffect
        }
        lyricsLoading = true
        // The manual search asks the same providers under the typed words rather
        // than the track's own credits; a provider switch keeps that query.
        val probe = lyricsQuery?.let { (title, artist) -> current.copy(title = title, artist = artist) } ?: current
        DesktopLyricsClient.lookup(
            probe,
            length,
            only = lyricsOnly,
            // Each provider reports itself as the race runs; the callback is on
            // the IO thread, so the map is updated back on the composition's own.
            onSourceResult = { source, found ->
                scope.launch {
                    lyricsProviderResults.value += source to
                        if (found) LyricsProviderState.FOUND else LyricsProviderState.NOT_FOUND
                }
            },
        ).fold(
            onSuccess = { lyrics = it },
            onFailure = { lyricsError = it.message ?: "Lyrics unavailable" },
        )
        lyricsLoading = false
    }

    // A manual ask from the song menu's lyrics drawer, for a track whose automatic
    // lookup came up empty and whose real title or artist the listener knows
    // better than the tag. It just sets the query and nudges the effect above,
    // which owns the loading state and the result — so the drawer's provider
    // list updates through the same path as the automatic lookup.
    fun searchLyrics(title: String, artist: String) {
        lyricsQuery = title to artist
        lyricsSearchTick++
    }

    // The song menu's lyrics offset nudges the whole synced lyric against the clock. It is a
    // per-track setting remembered by videoId, so switching tracks restores each track's offset.
    val lyricsOffsetMs by DesktopPlayerSettings.lyricsOffsetMs.collectAsState()
    LaunchedEffect(selectedSong?.videoId) {
        DesktopPlayerSettings.setLyricsOffsetSong(selectedSong?.videoId)
    }

    LaunchedEffect(selectedSong?.videoId, animatedCanvas) {
        val current = selectedSong
        if (current == null || !animatedCanvas) {
            canvas = null
            return@LaunchedEffect
        }
        // Paint what is already known before waiting on anything: re-opening the player on a track
        // resolved a minute ago should not go dark on its way back to the same clip.
        canvas = DesktopCanvasClient.cached(current)
        canvas = withContext(Dispatchers.IO) { DesktopCanvasClient.lookup(current) }
    }

    LaunchedEffect(
        playback.song?.videoId,
        playback.isPlaying,
        playback.durationMs,
        playback.volume,
        playback.error,
        shuffle,
        repeatMode,
        playbackSpeed,
    ) {
        mprisController.update(
            playback = playback,
            shuffle = shuffle,
            loopStatus = when (repeatMode) {
                DesktopRepeatMode.OFF -> "None"
                DesktopRepeatMode.ALL -> "Playlist"
                DesktopRepeatMode.ONE -> "Track"
            },
            rate = playbackSpeed.toDouble(),
        )
    }
    LaunchedEffect(playback.song?.videoId, playback.isPlaying, playback.durationMs) {
        DesktopScrobbling.onPlaybackStateChanged(playback)
        DesktopWindowsMedia.publish(playback)
    }
    LaunchedEffect(selectedSong?.videoId, playback.isPlaying, liveQueue.hasNext, shuffle, repeatMode, autoplay) {
        DesktopWindowsThumbar.update(
            DesktopWindowsThumbar.State(
                hasTrack = selectedSong != null,
                playing = playback.isPlaying,
                hasNext = selectedSong != null && (liveQueue.hasNext || repeatMode != DesktopRepeatMode.OFF || autoplay),
                shuffle = shuffle,
                repeat = repeatMode,
            ),
        )
    }
    // Refetched on opening the page rather than cached for the session: the
    // point of it is that something played elsewhere shows up here.
    LaunchedEffect(destination, youtubeSignedIn, sessionRevision) {
        if (destination != DesktopDestination.HISTORY || !youtubeSignedIn) return@LaunchedEffect
        DesktopSearchClient.history().onSuccess { remoteHistory = it }
    }
    LaunchedEffect(selectedSong?.videoId, overlays.nowPlaying) {
        trackLinks = null
        val current = selectedSong ?: return@LaunchedEffect
        // Only while the player is up, so playing from the mini player costs
        // nothing, and only when something is actually missing.
        if (!overlays.nowPlaying) return@LaunchedEffect
        if (current.artistId != null && current.albumId != null) return@LaunchedEffect
        trackLinks = DesktopSearchClient.trackLinks(current.videoId).getOrNull()
    }
    // Keyed on the same things, plus the rate: Discord counts the bar down on
    // its own clock, so only a change to what it was told is worth another push.
    LaunchedEffect(playback.song?.videoId, playback.isPlaying, playback.durationMs, playbackSpeed, playback.streamFormat) {
        DesktopDiscordRpc.onPlaybackStateChanged(playback, playbackSpeed)
    }
    // The account's own history on YouTube Music, which is what the home feed is built out of.
    DisposableEffect(playback.song?.videoId) {
        val previous = playbackEngine.state.value.positionMs / 1_000
        onDispose { DesktopPlaybackTracker.onTrackChanged(previous) }
    }
    LaunchedEffect(playback.song?.videoId, playback.isPlaying) {
        val songId = playback.song?.videoId ?: return@LaunchedEffect
        if (!playback.isPlaying) return@LaunchedEffect
        DesktopPlaybackTracker.onPlaying(songId)
        // Heard the moment it sounds, even if skipped a second later: see RecentlyHeard.
        playback.song?.takeUnless { it.isLive }?.let { heard ->
            RecentlyHeard.noteAudible(heard)
            // AutoPlay suggestions that are this song again go, from the queue and the reserve,
            // so AutoPlay refills with something else. Not in a party: the server's queue rules.
            if (!DesktopListenTogether.state.value.inParty) {
                autoplayReserve = autoplayReserve.filterNot { QueueBuilder.isSameRecording(it, heard) }
                val copies = upcomingAutoplayCopies(liveQueue.songs, liveQueue.index)
                if (copies.isNotEmpty()) {
                    val drop = copies.toHashSet()
                    liveQueue = liveQueue.copy(songs = liveQueue.songs.filterIndexed { at, _ -> at !in drop })
                    saveQueue()
                }
            }
        }
        while (currentCoroutineContext().isActive) {
            delay(HISTORY_SAMPLE_MS)
            val snapshot = playbackEngine.state.value
            if (snapshot.song?.videoId != songId) break
            DesktopPlaybackTracker.onProgress(songId, snapshot.positionMs / 1_000)
        }
    }
    LaunchedEffect(playback.song?.videoId, playback.isPlaying) {
        val songId = playback.song?.videoId ?: return@LaunchedEffect
        if (!playback.isPlaying) return@LaunchedEffect
        var previousPosition = playback.positionMs
        var countedAsPlay = songId in statsCountedSongs
        while (currentCoroutineContext().isActive) {
            delay(STATS_SAMPLE_MS)
            val snapshot = playbackEngine.state.value
            if (!snapshot.isPlaying || snapshot.song?.videoId != songId) break
            val position = snapshot.positionMs
            val delta = (position - previousPosition).takeIf { it in 1L..STATS_MAX_DELTA_MS } ?: 0L
            if (delta > 0L) {
                val threshold = snapshot.durationMs.takeIf { it > 0L }?.let { minOf(it / 2L, SCROBBLE_THRESHOLD_MS) }
                    ?: SCROBBLE_THRESHOLD_MS
                val reachedThreshold = !countedAsPlay && position >= threshold
                DesktopListeningStats.record(snapshot.song, delta, reachedThreshold)
                if (reachedThreshold) {
                    countedAsPlay = true
                    statsCountedSongs = statsCountedSongs + songId
                }
                statsRevision++
            }
            previousPosition = position
        }
    }
    LaunchedEffect(statsRevision) {
        replaySummary = withContext(Dispatchers.IO) { DesktopListeningStats.loadSummary(replayPeriod) }
    }
    DisposableEffect(playbackEngine) {
        onDispose { playbackEngine.release() }
    }

    /** Opens an artist's page, from a card, a search row or the player's credit. */
    fun openArtist(browseId: String, name: String) {
        val target = DesktopArtistTarget(browseId, name)
        if (openedArtist == target && artistState is UiState.Success) return
        openedCollection = null
        overlays.replay = false
        overlays.settingsPage = null
        overlays.settingsCategory = null
        openedArtist = target
        artistState = UiState.Loading
        artistReloads++
    }

    /**
     * The "…" menu for one row, wherever it is drawn.
     *
     * Built once so a row on Downloads or Local Music offers what the player's own "…" offers —
     * Android opens the same `SongActionsSheet` from every one of them.
     */
    fun songActionsFor(song: Song) = DesktopSongActions(
        signedIn = youtubeSignedIn,
        disliked = song.videoId in dislikedIds,
        downloaded = downloads.any { it.videoId == song.videoId },
        downloadInProgress = song.videoId in downloadInProgress,
        sleepTimerMinutes = sleepTimerMinutes,
        sleepAfterTrack = sleepAfterTrack,
        onToggleDislike = ::toggleDislike,
        onAddToPlaylist = { playlistTarget = it },
        onDownload = ::downloadSong,
        onRemoveDownload = ::removeDownload,
        onStartRadio = ::startRadio,
        onPlayNext = ::playNext,
        onAddToQueue = ::addToQueue,
        onOpenAlbum = ::openAlbum,
        onOpenArtist = { id -> openArtist(id, song.artist) },
        onSleepTimer = { minutes ->
            if (minutes == null) DesktopSleepTimer.cancel() else DesktopSleepTimer.start(minutes)
        },
        onSleepAfterTrack = { DesktopSleepTimer.startAfterTrack() },
        onShare = ::shareSong,
    )

    /** The "…" a song row hangs off, built the same way on every page that offers one. */
    @Composable
    fun songMenu(song: Song) = DesktopSongMenuAnchor(
        song = song,
        liked = song.videoId in likedIds,
        actions = songActionsFor(song),
        onToggleLike = { toggleLike(song) },
        onRevertToOriginal = null,
        onUpgradeQuality = null,
    )

    /** Replay counts artists by name, so the page has to be found from the name alone. */
    fun openArtistByName(name: String) {
        scope.launch {
            val match = DesktopSearchClient.search(name, SearchFilter.ARTISTS)
                .getOrDefault(emptyList())
                .filterIsInstance<SearchResult.Browse>()
                .map { it.item }
                .firstOrNull { it.browseId.isNotBlank() }
                ?: return@launch
            openArtist(match.browseId, match.title)
        }
    }

    // An artist's page opens on what is kept of it, at any age, and is read again behind it once
    // that is no longer current. One never read opens on its landing (one request) and fills in
    // with every song and release as they arrive.
    LaunchedEffect(openedArtist, artistReloads) {
        val target = openedArtist ?: return@LaunchedEffect
        if (artistState !is UiState.Loading) return@LaunchedEffect
        val kept = DesktopSearchClient.cachedArtist(target.browseId)
        if (kept != null) artistState = UiState.Success(kept.value)
        if (kept != null && kept.complete && kept.ageMs() < YtMusicRepository.ARTIST_FRESH_MS) return@LaunchedEffect
        // A whole page, if old, is not traded for a landing that has a fraction of its songs.
        val takesLanding = kept?.complete != true
        DesktopSearchClient.artistPage(target.browseId) { landing ->
            if (takesLanding && openedArtist == target) artistState = UiState.Success(landing)
        }.fold(
            onSuccess = { if (openedArtist == target) artistState = UiState.Success(it) },
            onFailure = {
                // Whatever is up stays up; only an empty page says it failed.
                if (openedArtist == target && artistState !is UiState.Success) {
                    artistState = UiState.Error(it.message ?: "Could not open ${target.name}")
                }
            },
        )
    }

    // The pages the player's credits lead to are the likeliest next: read ahead, once per track.
    LaunchedEffect(liveQueue.current?.videoId) {
        val song = liveQueue.current ?: return@LaunchedEffect
        song.artistId?.let(BrowsePrefetcher::warmArtistNow)
        song.albumId?.let(BrowsePrefetcher::warmCollectionNow)
    }

    // The Spotify library is read ahead whenever there is an account to read it from.
    LaunchedEffect(spotifyCanvasCookie) {
        if (spotifyCanvasCookie.isBlank()) {
            DesktopSpotifyPrefetch.stop()
        } else {
            DesktopSpotifyPrefetch.start { playlistId -> openedCollection?.browseId == SPOTIFY_PAGE_PREFIX + playlistId }
        }
    }

    fun toggleSubscription(subscription: SubscriptionState) {
        val target = openedArtist ?: return
        val next = !subscription.subscribed
        // Painted before the network answers and put back if it refuses.
        artistState = (artistState as? UiState.Success)?.let { current ->
            UiState.Success(current.data.copy(subscription = subscription.copy(subscribed = next)))
        } ?: artistState
        scope.launch {
            DesktopSearchClient.setSubscribed(subscription.channelId, next).onFailure { failure ->
                DesktopTrackLog.log("subscription: ${target.name} failed: ${failure.message}")
                artistState = (artistState as? UiState.Success)?.let { current ->
                    UiState.Success(current.data.copy(subscription = subscription))
                } ?: artistState
            }
        }
    }

    /** A search hit or a recent search that is a page: an artist's own, or a collection's. */
    fun openBrowseItem(item: BrowseItem) {
        if (item.type == BrowseType.ARTIST) {
            openArtist(item.browseId, item.title)
        } else {
            openCollection(item.browseId, item)
        }
    }

    /** The shelf of [shelves] that holds [item], so a tap can queue its neighbours. */
    fun shelfOf(item: ShelfItem, shelves: UiState<List<HomeShelf>>): List<ShelfItem>? =
        ((shelves as? UiState.Success)?.data?.firstOrNull { shelf -> item in shelf.items }
            // Home's own shelves live beside the feed, not in it.
            ?: personalShelves.firstOrNull { shelf -> item in shelf.items })
            // A song from Recents plays alone and the queue goes on from there, rather than
            // replaying everything just heard.
            ?.takeUnless(YtMusicRepository::isRecentsShelf)
            ?.items

    fun openShelfItem(item: ShelfItem, shelfTitle: String? = null, siblings: List<ShelfItem>? = null) {
        val videoId = item.videoId
        val browseId = item.browseId
        when {
            videoId != null -> {
                val source = shelfTitle?.let { DesktopQueueSource(it, PlaybackSourceType.HOME) }
                // The shelf around the song queues behind it, the way an album does; AutoPlay
                // only comes in once it runs out. A shelf with nothing else to play stays a lone song.
                val songs = siblings.orEmpty().filter { it.videoId != null }.map { it.toSong() }
                val at = songs.indexOfFirst { it.videoId == videoId }
                if (at >= 0 && songs.size > 1) {
                    playSongs(songs, at, source)
                } else {
                    playSong(item.toSong(), source = source)
                }
            }
            // An artist is a page of its own, not a list of tracks with a photograph on top.
            browseTypeOf(browseId.orEmpty()) == BrowseType.ARTIST ->
                openArtist(browseId!!.removePrefix("MPLA"), item.title)
            browseId != null -> openCollection(
                browseId = browseId,
                fallback = BrowseItem(
                    browseId = browseId,
                    title = item.title,
                    subtitle = item.subtitle,
                    thumbnailUrl = item.thumbnailUrl,
                    type = BrowseType.OTHER,
                ),
            )
        }
    }

    fun openMenu(song: Song) = pageMenu(song)

    /** What the phone records for a search hit: the thing picked, not the words typed to find it. */
    fun recordSongSearch(song: Song) = DesktopSearchHistory.record(
        SearchHistoryEntity(
            id = song.videoId,
            title = song.title,
            subtitle = song.artist,
            artworkUrl = song.thumbnailUrl,
            entityType = EntityType.TRACK,
        ),
    )

    fun recordBrowseSearch(item: BrowseItem) = DesktopSearchHistory.record(
        SearchHistoryEntity(
            id = item.browseId,
            title = item.title,
            subtitle = item.subtitle,
            artworkUrl = item.thumbnailUrl,
            entityType = when (item.type) {
                BrowseType.ALBUM -> EntityType.ALBUM
                BrowseType.ARTIST -> EntityType.ARTIST
                BrowseType.PLAYLIST -> EntityType.PLAYLIST
                else -> EntityType.TRACK
            },
        ),
    )

    /** Typing, from the page's field or the sidebar's: the typeahead follows, and an empty field goes back to recents. */
    fun editQuery(text: String) {
        query = text
        searchTyping = true
        if (text.isBlank()) {
            searchCommitted = false
            searchRows = emptyList()
            searchError = null
        }
    }

    var searchPrefetchJob by remember { mutableStateOf<Job?>(null) }

    /**
     * Fetches the pages of the artists the first results name, so opening one is instant: the
     * repository keeps them for twenty minutes and hands the same request to whoever asks while it
     * is in flight. A newer search replaces the one running.
     */
    fun prefetchSearchArtists(rows: List<SearchResult>) {
        searchPrefetchJob?.cancel()
        val artistIds = rows.take(SEARCH_ARTIST_PREFETCH_LIMIT)
            .mapNotNull { (it as? SearchResult.Browse)?.item }
            .filter { it.type == BrowseType.ARTIST || it.browseId.startsWith("UC") }
            .map { it.browseId }
            .distinct()
        if (artistIds.isEmpty()) return
        searchPrefetchJob = scope.launch(Dispatchers.IO) {
            artistIds.forEach { id -> launch { DesktopSearchClient.artistPage(id) } }
        }
    }

    fun search() {
        if (query.isBlank() || searchLoading) return
        when (val link = MusicLinkParser.parseText(query)) {
            is ParsedMusicLink.Track -> {
                searchTyping = false
                searchSuggestions = emptyList()
                scope.launch {
                    val resolved = DesktopSearchClient.trackLinks(link.videoId).getOrNull()
                        ?: Song(videoId = link.videoId, title = link.videoId, artist = "", thumbnailUrl = null)
                    playSong(resolved)
                }
                return
            }
            is ParsedMusicLink.Page -> {
                searchTyping = false
                searchSuggestions = emptyList()
                if (link.browseId.startsWith("UC")) {
                    openArtist(link.browseId, link.browseId)
                } else {
                    openCollection(link.browseId)
                }
                return
            }
            is ParsedMusicLink.Search -> {
                query = link.query
            }
            is ParsedMusicLink.External -> {
                overlays.settingsPage = null
                overlays.settingsCategory = null
                destination = DesktopDestination.SEARCH
                searchTyping = false
                searchSuggestions = emptyList()
                searchCommitted = true
                searchLoading = true
                searchError = null
                scope.launch {
                    when (val outcome = withContext(Dispatchers.IO) { SharedLinkResolver.default.open(link.url) }) {
                        is SharedLinkOutcome.Play -> {
                            searchLoading = false
                            playSong(outcome.song, source = DesktopQueueSource(DesktopStrings["search", "Search"], PlaybackSourceType.SHARED_LINK))
                        }
                        is SharedLinkOutcome.Playlist -> {
                            searchLoading = false
                            val playlist = outcome.playlist
                            val browseId = playlist.ref.browseId
                            val subtitle = listOfNotNull(
                                playlist.creator?.takeIf { it.isNotBlank() },
                                playlist.ref.provider.displayName,
                            ).joinToString(" · ")
                            val spotifyTracks = playlist.tracks.map { it.toSpotifyTrack() }
                            val rows = playlist.tracks.map { track ->
                                com.music.bitchord.data.MatchCache.get(
                                    com.music.bitchord.data.MatchCache.key(track.title, track.artist),
                                ) ?: track.asPendingSong()
                            }.toMutableList()
                            showCollection(
                                DesktopCollection(
                                    browseId = browseId,
                                    title = playlist.title,
                                    subtitle = subtitle,
                                    thumbnailUrl = playlist.coverUrl,
                                    type = BrowseType.PLAYLIST,
                                    songs = rows.toList(),
                                    loading = false,
                                ),
                            )
                            val needsMatching = spotifyTracks.indices.filter { rows[it].isUnresolvedSpotify }
                            if (needsMatching.isNotEmpty()) {
                                scope.launch {
                                    val matcher = com.music.bitchord.data.spotify.SpotifyTrackMatcher(
                                        com.music.bitchord.data.spotify.SpotifyImporter::lookUp,
                                    )
                                    kotlinx.coroutines.coroutineScope {
                                        needsMatching.forEach { index ->
                                            launch {
                                                if (openedCollection?.browseId != browseId) return@launch
                                                val track = spotifyTracks[index]
                                                val found = when (val m = matcher.match(track)) {
                                                    is com.music.bitchord.data.spotify.TrackMatch.Found -> m.song
                                                    else -> playlist.tracks[index].asPendingSong().copy(
                                                        videoId = com.music.bitchord.data.model.SPOTIFY_MISSING_PREFIX + track.id,
                                                    )
                                                }
                                                synchronized(rows) {
                                                    if (index < rows.size) rows[index] = found
                                                }
                                                val current = openedCollection
                                                if (current?.browseId == browseId) {
                                                    openedCollection = current.copy(songs = synchronized(rows) { rows.toList() })
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        is SharedLinkOutcome.Search -> {
                            query = outcome.query
                            DesktopMusicSources.search(outcome.query, searchFilter).fold(
                                onSuccess = { searchRows = it },
                                onFailure = { searchError = it.message ?: "Search failed" },
                            )
                            searchLoading = false
                        }
                        SharedLinkOutcome.Unresolved -> {
                            searchLoading = false
                            searchError = "Could not resolve that music link"
                        }
                    }
                }
                return
            }
            null -> Unit
        }
        overlays.settingsPage = null
        overlays.settingsCategory = null
        destination = DesktopDestination.SEARCH
        searchTyping = false
        searchSuggestions = emptyList()
        // Submitting is picking the first track the typeahead offered, as on the phone — or, with
        // none, the first the results bring back.
        val typedHit = searchTypeahead.firstNotNullOfOrNull { row ->
            when (row) {
                is SearchResult.TopTrack -> row.song
                is SearchResult.Track -> row.song
                else -> null
            }
        }
        typedHit?.let(::recordSongSearch)
        searchCommitted = true
        searchScrollReset++
        searchLoading = true
        searchError = null
        val generation = ++searchGeneration
        searchTouched = false
        val searchedQuery = query
        val searchedFilter = searchFilter
        scope.launch {
            try {
                val startedAt = System.currentTimeMillis()
                // The lyrics site is asked alongside YouTube; its matches are lifted to the top.
                val lyrics = LyricLift.shared.start(this, searchedQuery, searchedFilter)
                DesktopMusicSources.search(searchedQuery, searchedFilter).fold(
                    onSuccess = { found ->
                        val rows = if (lyrics == null) {
                            LyricLift.shared.remembered(searchedQuery, searchedFilter, found)
                        } else {
                            var shown = found
                            LyricLift.shared.run(
                                query = searchedQuery,
                                rows = found,
                                lyrics = lyrics,
                                startedAt = startedAt,
                                showFirst = { first ->
                                    shown = first
                                    searchRows = first
                                    searchLoading = false
                                    prefetchSearchArtists(first)
                                },
                                current = { searchRows.takeIf { generation == searchGeneration } },
                                mayMove = {
                                    generation == searchGeneration && searchCommitted && !searchTouched &&
                                        searchListState.firstVisibleItemIndex == 0 &&
                                        searchListState.firstVisibleItemScrollOffset == 0
                                },
                                showLifted = { lifted ->
                                    searchRows = lifted
                                    searchScrollReset++
                                },
                            )
                            shown
                        }
                        if (lyrics == null) {
                            searchRows = rows
                            prefetchSearchArtists(rows)
                        }
                        if (typedHit == null) {
                            rows.firstNotNullOfOrNull { row ->
                                when (row) {
                                    is SearchResult.TopTrack -> row.song
                                    is SearchResult.Track -> row.song
                                    else -> null
                                }
                            }?.let(::recordSongSearch)
                        }
                    },
                    onFailure = { searchError = it.message ?: "Search failed" },
                )
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Throwable) {
                searchError = failure.message ?: "Search failed"
            } finally {
                // OBS and other desktop capture tools can briefly interrupt focus/coroutines.
                if (generation == searchGeneration) searchLoading = false
            }
        }
    }

    /** The typeahead, one request behind the keystrokes rather than one per. */
    LaunchedEffect(query, searchTyping) {
        if (!searchTyping || query.isBlank()) {
            searchSuggestions = emptyList()
            return@LaunchedEffect
        }
        delay(SUGGESTION_DEBOUNCE_MS)
        DesktopSearchClient.searchSuggestions(query)
            .onSuccess { if (searchTyping) searchSuggestions = it }
            .onFailure { searchSuggestions = emptyList() }
    }

    // Its own pass, on its own delay: a search costs far more than a completion, so it waits for a
    // longer pause in the typing rather than riding the same one.
    LaunchedEffect(query, searchTyping) {
        if (!searchTyping || query.isBlank()) {
            searchTypeahead = emptyList()
            return@LaunchedEffect
        }
        delay(TYPEAHEAD_MEDIA_DEBOUNCE_MS)
        DesktopSearchClient.searchTypeahead(query)
            .onSuccess { if (searchTyping) searchTypeahead = it.take(TYPEAHEAD_MEDIA_LIMIT) }
            .onFailure { searchTypeahead = emptyList() }
    }

    fun runSearch(term: String) {
        query = term
        searchTyping = false
        searchSuggestions = emptyList()
        searchTypeahead = emptyList()
        search()
    }

    fun selectDestination(next: DesktopDestination) {
        if (next == DesktopDestination.LIBRARY && libraryStale) {
            libraryStale = false
            reloadLibrary()
        }
        openedArtist = null
        openedCollection = null
        overlays.replay = false
        overlays.settingsPage = null
        overlays.settingsCategory = null
        selectedMoodGenre = null
        libraryShowAll = null
        if (next == DesktopDestination.SEARCH) searchFocusRequested = true
        destination = next
    }

    // Settings' search and scroll outlive a visit to one of its pages, and start over each time
    // Settings itself is opened.
    var settingsSession by remember { mutableStateOf(0) }
    var settingsQuery by remember(settingsSession) { mutableStateOf("") }
    val settingsListState = remember(settingsSession) { LazyListState() }

    /** Settings in place of the page — from the sidebar, the account switcher or the tray. */
    fun openSettings() {
        overlays.nowPlaying = false
        if (overlays.settingsPage == null) settingsSession++
        overlays.settingsPage = DesktopSettingsPage.MAIN
        overlays.settingsCategory = null
    }
    DesktopPlayerHost.onOpenSettings = { overlays.lyricsSources = true }

    /** The Library's folder rows: the two folders this computer has, and Spotify once connected. */
    val libraryLinks = remember(spotifyCanvasCookie.isNotBlank()) {
        listOfNotNull(
            LibraryLink(
                item = ShelfItem(
                    title = DesktopStrings["downloads", "Downloads"],
                    subtitle = DesktopStrings["downloaded_songs", "Downloaded songs"],
                    thumbnailUrl = null,
                    videoId = null,
                    browseId = LOCAL_DOWNLOADS_ID,
                ),
                icon = Icons.Rounded.Download,
            ),
            LibraryLink(
                item = ShelfItem(
                    title = DesktopStrings["local_music", "Local Music"],
                    subtitle = DesktopStrings["d_audio_files_on_this_computer", "Audio files on this computer"],
                    thumbnailUrl = null,
                    videoId = null,
                    browseId = LOCAL_MUSIC_ID,
                ),
                icon = Icons.Rounded.Folder,
            ),
            LibraryLink(
                item = ShelfItem(
                    title = "WebDAV",
                    subtitle = DesktopStrings["d_webdav_folder", "Remote WebDAV music folder"],
                    thumbnailUrl = null,
                    videoId = null,
                    browseId = "remote:webdav",
                ),
                icon = Icons.Rounded.Cloud,
            ).takeIf { DesktopWebDav.isConfigured() },
            LibraryLink(
                item = ShelfItem(
                    title = "SMB Share",
                    subtitle = DesktopStrings["d_smb_folder", "Network share music folder"],
                    thumbnailUrl = null,
                    videoId = null,
                    browseId = "remote:smb",
                ),
                icon = Icons.Rounded.Folder,
            ).takeIf { DesktopSmb.isConfigured() },
            // As on the phone, only while signed in to Spotify in Account & integrations.
            LibraryLink(
                item = ShelfItem(
                    title = SPOTIFY_SHELF,
                    subtitle = DesktopStrings["spotify_library_subtitle", "Your playlists and Liked Songs"],
                    thumbnailUrl = null,
                    videoId = null,
                    browseId = SPOTIFY_LIBRARY_ID,
                ),
                icon = Icons.Rounded.Cloud,
                logo = SharedRes.drawable.spotify_logo,
            ).takeIf { spotifyCanvasCookie.isNotBlank() },
        )
    }

    /** The Spotify account's playlists, as a Library grid; Liked Songs first, as on the phone. */
    fun openSpotifyLibrary() {
        // The list kept from the last read goes up at once; the read below only changes it.
        val kept = DesktopSpotifyCache.playlists().orEmpty()
        libraryShowAll = HomeShelf(SPOTIFY_SHELF, kept.map { it.toShelfItem() })
        spotifyLibraryStatus = if (kept.isEmpty()) "Loading your Spotify playlists…" else null
        scope.launch {
            runCatching { SpotifyLibrary.playlists() }
                .onSuccess { found ->
                    DesktopSpotifyCache.savePlaylists(found)
                    spotifyLibraryStatus = null
                    if (libraryShowAll?.title == SPOTIFY_SHELF) {
                        libraryShowAll = HomeShelf(SPOTIFY_SHELF, found.map { it.toShelfItem() })
                    }
                }
                .onFailure {
                    DesktopTrackLog.log("spotify: playlists failed: ${it.message}")
                    if (libraryShowAll?.items.isNullOrEmpty()) {
                        spotifyLibraryStatus = "Could not load your Spotify playlists: ${it.message}"
                    }
                }
        }
    }

    /**
     * The Library's "On device" shelf: the playlists kept on this computer rather than on the
     * account — the desktop's counterpart of the phone's downloaded releases, and like them
     * reachable from nowhere else.
     */
    val libraryDeviceItems = remember(playlists, downloads) {
        val localPlaylistItems = playlists.map { playlist ->
            ShelfItem(
                title = playlist.title,
                subtitle = "Playlist • ${playlist.songs.size} songs",
                thumbnailUrl = playlist.songs.firstOrNull()?.thumbnailUrl,
                videoId = null,
                browseId = LOCAL_PLAYLIST_PREFIX + playlist.id,
            )
        }
        val downloadedCollections = DesktopDownloadManager.collectionsAmong(downloads).map { entry ->
            val kind = if (entry.playlist) "Playlist" else "Album"
            ShelfItem(
                title = entry.title,
                subtitle = "$kind • ${entry.songs.size} songs",
                thumbnailUrl = entry.thumbnailUrl ?: entry.songs.firstOrNull()?.thumbnailUrl,
                videoId = null,
                browseId = downloadPageIdFor(entry.id),
            )
        }
        localPlaylistItems + downloadedCollections
    }

    /** A Library card: a folder is a page of this app's, a local playlist is opened from here. */
    fun openLibraryItem(item: ShelfItem) {
        val browseId = item.browseId.orEmpty()
        when {
            browseId == LOCAL_DOWNLOADS_ID -> selectDestination(DesktopDestination.DOWNLOADS)
            browseId == LOCAL_MUSIC_ID -> selectDestination(DesktopDestination.LOCAL_MUSIC)
            browseId == "remote:webdav" -> selectDestination(DesktopDestination.WEBDAV)
            browseId == "remote:smb" -> selectDestination(DesktopDestination.SMB)
            browseId == SPOTIFY_LIBRARY_ID -> openSpotifyLibrary()
            // Spotify's tracks fill in below, as they are read and matched.
            browseId.startsWith(SPOTIFY_PAGE_PREFIX) -> {
                // Kept from the last read: up at once, and checked behind for added or removed songs.
                val kept = DesktopSpotifyCache.playlistRows(browseId.removePrefix(SPOTIFY_PAGE_PREFIX))
                showCollection(
                    DesktopCollection(
                        browseId = browseId,
                        title = item.title,
                        subtitle = item.subtitle,
                        thumbnailUrl = item.thumbnailUrl,
                        type = BrowseType.PLAYLIST,
                        songs = kept.orEmpty(),
                        loading = kept.isNullOrEmpty(),
                    ),
                )
            }
            browseId.startsWith(LOCAL_PLAYLIST_PREFIX) ->
                playlists.firstOrNull { it.id == browseId.removePrefix(LOCAL_PLAYLIST_PREFIX) }?.let(::openPlaylist)
            browseId.startsWith(DOWNLOAD_PLAYLIST_PREFIX) -> {
                val targetId = browseId.removePrefix(DOWNLOAD_PLAYLIST_PREFIX)
                DesktopDownloadManager.collectionsAmong(downloads)
                    .firstOrNull { it.id == targetId }
                    ?.let { entry ->
                        showCollection(
                            DesktopCollection(
                                browseId = entry.id,
                                title = entry.title,
                                subtitle = entry.subtitle,
                                thumbnailUrl = entry.thumbnailUrl ?: entry.songs.firstOrNull()?.thumbnailUrl,
                                type = if (entry.playlist) BrowseType.PLAYLIST else BrowseType.ALBUM,
                                songs = entry.songs,
                            ),
                        )
                    }
            }
            else -> openShelfItem(item)
        }
    }

    /**
     * Adds shelves to the page as they arrive, skipping any heading already on it and any shelf
     * that repeats one's releases — the phone's `publishHomeShelves`. Recently Played is
     * [prepend]ed and replaces any stale copy the core feed carried.
     */
    fun publishHomeShelves(shelves: List<HomeShelf>, prepend: Boolean = false) {
        // The kept page stays on screen, untouched, until the core feed is there to replace it.
        homeBuffer[0]?.let {
            it.add(shelves to prepend)
            return
        }
        val existing = (homeState as? UiState.Success)?.data.orEmpty()
        if (prepend) {
            val replacing = shelves.map { it.title.lowercase() }.toSet()
            homeSeenTitles.addAll(replacing)
            homeState = UiState.Success(shelves + existing.filterNot { it.title.lowercase() in replacing })
            return
        }
        val added = shelves.withoutRepeatsOf(existing)
            .filter { it.items.isNotEmpty() && homeSeenTitles.add(it.title.lowercase()) }
        if (added.isNotEmpty()) homeState = UiState.Success(existing + added)
    }

    fun openTopPick(pick: TopPick, label: String = "") {
        if (pick.kind == TopPickKind.LATEST_RELEASE && pick.browseId != null) {
            openCollection(pick.browseId!!)
            return
        }
        scope.launch {
            TopPicks.queue(pick).onSuccess { songs ->
                if (songs.isNotEmpty()) {
                    playSongs(songs, 0, DesktopQueueSource(label.ifBlank { pick.title }, PlaybackSourceType.HOME))
                }
            }
        }
    }

    fun openTopPickMood(mood: TopPickMood, label: String) {
        openTopPick(TopPicks.moodStation(mood).copy(title = label), label)
    }

    LaunchedEffect(homeState) {
        val shelves = (homeState as? UiState.Success)?.data ?: return@LaunchedEffect
        val now = LocalDateTime.now()
        val hourKey = "${now.toLocalDate()}T${now.hour}"
        val listener = activeAccount?.profiles?.firstOrNull { it.profileId == activeProfileId }?.name?.takeIf(String::isNotBlank)
            ?: activeAccount?.name?.takeIf(String::isNotBlank)
        val cached = TopPicks.decode(persistence.string("top_picks_cache", ""))
        if (cached != null && cached.day == hourKey && cached.listener == listener && cached.picks.isNotEmpty()) {
            topPicks = cached.picks
            topPicksLoading = false
            return@LaunchedEffect
        }
        if (topPicks == null) topPicksLoading = true
        val built = withContext(Dispatchers.IO) {
            val monthStats = DesktopListeningStats.summary(DesktopReplayPeriod.THIS_MONTH)
            val stats = if (monthStats.songs.isNotEmpty()) monthStats else DesktopListeningStats.summary()
            TopPicks.build(
                homeShelves = shelves,
                local = TopPicks.LocalTaste(
                    artists = stats.artists.map { ArtistRef(name = it.title, browseId = it.browseId) },
                    songs = stats.songs.map { it.song },
                ),
                now = now,
            )
        }
        if (built.isNotEmpty()) {
            topPicks = built
            persistence.saveString(
                "top_picks_cache",
                TopPicks.encode(TopPicks.Stored(listener = listener, day = hourKey, picks = built)),
            )
        }
        topPicksLoading = false
    }

    /**
     * The phone's Home: the core feed, the account's own Recently Played at its head, and the
     * supplementary browse feeds, all asked for at once and laid down as each lands. Signed out
     * there is no Recently Played to ask for, which is also how the phone has it.
     */
    fun loadHome() {
        if (!youtubeSourceEnabled) {
            homeState = UiState.Error("YouTube Music is disabled")
            return
        }
        val generation = ++homeGeneration
        val signedIn = DesktopYouTubeAuth.isSignedIn
        homeIdentity = "$signedIn/${DesktopAccounts.activeAccountId()}"
        homeState = UiState.Loading
        homeBuffer[0] = null
        homeShowingKept = false
        homeContinuation = null
        homeSeenTitles.clear()
        homeLoadingMore = false
        // Signed out as well: Recents is then read from this computer's own history.
        homeRecentsLoading = true
        val identity = homeIdentity.orEmpty()
        // What the last launch showed goes up at once, so the page is not a skeleton for as long as
        // the network takes. If the network has already answered by the time it is read, it is moot.
        scope.launch {
            val kept = withContext(Dispatchers.IO) { DesktopFeedCache.home(identity) }
            if (kept != null && generation == homeGeneration && homeState !is UiState.Success) {
                homeBuffer[0] = mutableListOf()
                homeShowingKept = true
                homeState = UiState.Success(kept.shelves)
            }
        }
        scope.launch {
            runCatching { withContext(Dispatchers.IO) { com.music.bitchord.data.PersonalShelves.build() } }
                .onSuccess { if (generation == homeGeneration) personalShelves = it }
        }
        scope.launch {
            launch {
                DesktopSearchClient.home().fold(
                    onSuccess = { feed ->
                        if (generation != homeGeneration) return@fold
                        homeContinuation = feed.continuation
                        val waiting = homeBuffer[0]
                        if (waiting == null) {
                            publishHomeShelves(feed.shelves)
                        } else {
                            // The live feed replaces the kept page, then what arrived meanwhile joins it.
                            val kept = homeState
                            homeBuffer[0] = null
                            homeShowingKept = false
                            homeSeenTitles.clear()
                            homeState = UiState.Success(emptyList())
                            publishHomeShelves(feed.shelves)
                            if ((homeState as? UiState.Success)?.data.isNullOrEmpty()) homeState = kept
                            waiting.forEach { (shelves, prepend) -> publishHomeShelves(shelves, prepend) }
                        }
                    },
                    onFailure = {
                        if (generation != homeGeneration) return@fold
                        // Offline: what was kept stays, with whatever else arrived put on it.
                        val waiting = homeBuffer[0]
                        homeBuffer[0] = null
                        homeShowingKept = false
                        waiting?.forEach { (shelves, prepend) -> publishHomeShelves(shelves, prepend) }
                        if (homeState !is UiState.Success) {
                            homeState = UiState.Error(it.message ?: "Could not load Home")
                        }
                    },
                )
            }
            launch {
                YtMusicRepository.homeRecentlyPlayed()
                    .onSuccess { shelf ->
                        if (generation != homeGeneration) return@onSuccess
                        homeRecentsLoading = false
                        shelf?.let { publishHomeShelves(listOf(it), prepend = true) }
                    }
                    .onFailure { if (generation == homeGeneration) homeRecentsLoading = false }
            }
            DesktopSearchClient.HOME_SUPPLEMENT_BROWSE_IDS.forEach { browseId ->
                launch {
                    DesktopSearchClient.homeSupplement(browseId).onSuccess { shelves ->
                        if (generation == homeGeneration) publishHomeShelves(shelves)
                    }
                }
            }
        }
    }

    /** The next page of the core feed, as the list nears its end; a no-op once it has run dry. */
    fun loadMoreHome() {
        val token = homeContinuation ?: return
        if (homeLoadingMore || homeState !is UiState.Success) return
        val generation = homeGeneration
        homeLoadingMore = true
        scope.launch {
            DesktopSearchClient.moreHome(token).fold(
                onSuccess = { feed ->
                    if (generation != homeGeneration) return@fold
                    val before = homeSeenTitles.size
                    publishHomeShelves(feed.shelves)
                    // A page with nothing new is the feed looping back on itself, not running dry.
                    homeContinuation = feed.continuation.takeIf { homeSeenTitles.size > before }
                },
                onFailure = { homeContinuation = null },
            )
            homeLoadingMore = false
        }
    }

    // The tray icon speaks StatusNotifierItem rather than going through AWT, which only implements
    // the XEmbed tray a Wayland session does not have.
    val tray = remember {
        DesktopStatusNotifierController(
            // Clicking the icon is how the window comes back once it has been closed to the tray,
            // so it has to raise the window before it does anything inside it.
            onActivate = {
                DesktopWindowVisibility.show()
                overlays.nowPlaying = true
            },
            onPlayPause = { if (selectedSong != null) togglePlayPauseFromUser() },
        )
    }
    DisposableEffect(tray, trayIconEnabled) {
        if (trayIconEnabled) tray.start()
        onDispose { tray.stop() }
    }
    // Deliberately not a key on the effect above.
    DisposableEffect(trayIconEnabled, closeToTray) {
        // The listener's choice, with the tray as its precondition: hiding with no tray to come
        // back from leaves an audible process and no window.
        DesktopWindowVisibility.keepRunningWhenClosed = trayIconEnabled && closeToTray
        onDispose { DesktopWindowVisibility.keepRunningWhenClosed = false }
    }
    LaunchedEffect(tray, trayIconEnabled) {
        if (!trayIconEnabled) return@LaunchedEffect
        // The logo travels to the tray as pixels: a themed icon name would be whatever the user's
        // theme draws for a generic music player.
        runCatching { Res.readBytes("drawable/logo.svg") }.onSuccess(tray::setIcon)
    }
    LaunchedEffect(tray) {
        DesktopTrayMenu.bind(
            onPlayPause = { if (selectedSong != null) togglePlayPauseFromUser() },
            onNext = ::playNext,
            onPrevious = ::playPrevious,
            onOpenPlayer = {
                DesktopWindowVisibility.show()
                overlays.nowPlaying = true
            },
            onOpenSettings = {
                DesktopWindowVisibility.show()
                openSettings()
            },
            onQuit = {
                // Native work first: the audio thread and the media controls are inside FFmpeg,
                // WASAPI and WinRT, and exitProcess would unload those libraries under them.
                playbackEngine.shutdown()
                DesktopWindowsMedia.stop()
                DesktopWindowsThumbar.dispose()
                exitProcess(0)
            },
        )
        DesktopTrayPopup.bind(
            DesktopTrayPopup.Actions(
                onPlayPause = { if (selectedSong != null) togglePlayPauseFromUser() },
                onPrevious = ::playPrevious,
                onNext = ::playNext,
                onToggleShuffle = { setShuffle(!shuffle) },
                onCycleRepeat = {
                    val next = repeatMode.next()
                    repeatMode = next
                    persistence.saveString("repeat_mode", next.name)
                },
                onToggleLike = { selectedSong?.let(::toggleLike) },
                onAddToPlaylist = {
                    DesktopWindowVisibility.show()
                    selectedSong?.let(::openMenu)
                },
                onStartRadio = {
                    selectedSong?.let(::startRadio)
                },
                onToggleMute = {
                    val next = if (volume > 0.001f) 0f else 0.8f
                    volume = next
                    persistence.saveString("volume", next.toString())
                },
                onMinimizeToTray = {
                    DesktopWindowVisibility.hide()
                },
                onOpenPlayer = {
                    DesktopWindowVisibility.show()
                    overlays.nowPlaying = true
                },
                onOpenSettings = {
                    DesktopWindowVisibility.show()
                    openSettings()
                },
                onQuit = {
                    playbackEngine.shutdown()
                    DesktopWindowsMedia.stop()
                    DesktopWindowsThumbar.dispose()
                    exitProcess(0)
                },
            ),
        )
    }
    val trayWindowVisible by DesktopWindowVisibility.visible.collectAsState()
    LaunchedEffect(selectedSong, playback.isPlaying, liveQueue.hasNext, shuffle, repeatMode, autoplay, playback.volume, likedIds, trayWindowVisible) {
        val title = selectedSong?.let { "${it.title} — ${it.artist}" }
        tray.update(title = title, isPlaying = playback.isPlaying)
        DesktopTrayMenu.publish(title = title, playing = playback.isPlaying)
        DesktopTrayPopup.publish(
            DesktopTrayPopup.State(
                hasTrack = selectedSong != null,
                playing = playback.isPlaying,
                hasNext = selectedSong != null && (liveQueue.hasNext || repeatMode != DesktopRepeatMode.OFF || autoplay),
                shuffle = shuffle,
                repeat = repeatMode,
                muted = playback.volume <= 0.001f,
                liked = selectedSong?.videoId in likedIds,
                windowVisible = trayWindowVisible,
                title = selectedSong?.title,
                artist = selectedSong?.artist,
                artworkUrl = selectedSong?.thumbnailUrl,
            ),
        )
    }

    LaunchedEffect(Unit) {
        // The analyser is loaded on first use instead (DesktopAnalysisRuntime.available
        // self-starts): unpacking and loading its native library at every launch cost startup
        // time and memory even when Automix is off and nothing is ever measured.
        DesktopHorizontalScroll.install()
        localSongs = withContext(Dispatchers.IO) { DesktopLocalMusic.scan() }
        // A download record is a claim about a folder this app does not own, so it can outlive the
        // file it names. Checked once at startup rather than trusted: a stale entry showed the
        // track as downloaded, refused to fetch it again, and then would not play.
        val onDisk = withContext(Dispatchers.IO) { DesktopDownloadManager.verified(downloads) }
        if (onDisk.size != downloads.size) {
            DesktopTrackLog.log(
                "downloads: ${downloads.size - onDisk.size} recorded file(s) are gone; forgetting them",
            )
            downloads = onDisk
            persistence.saveDownloads(onDisk)
        }
    }

    // Home does not wait behind the local-music scan, the analyser's unpacking or the downloads
    // check above: none of them is something it needs, and each can take seconds.
    LaunchedEffect(Unit) { loadHome() }

    // What Home shows is kept for the next launch once it has settled — not while it is still the
    // page the last launch kept, and not on every shelf that lands.
    LaunchedEffect(homeState, homeShowingKept) {
        if (homeShowingKept) return@LaunchedEffect
        val shelves = (homeState as? UiState.Success)?.data?.takeIf { it.isNotEmpty() } ?: return@LaunchedEffect
        val identity = homeIdentity ?: return@LaunchedEffect
        delay(2_000)
        DesktopFeedCache.saveHome(identity, shelves, homeContinuation)
    }

    // The feed is the account's: signing in, out or across to another channel is a different Home,
    // and Recently Played only exists with an account behind it.
    LaunchedEffect(youtubeSignedIn, activeAccountId) {
        val identity = "${DesktopYouTubeAuth.isSignedIn}/${DesktopAccounts.activeAccountId()}"
        if (homeIdentity != null && identity != homeIdentity) loadHome()
        DesktopListenTogether.account.restart()
    }

    // The mark on a downloaded row, for the shared pages.
    LaunchedEffect(downloads) {
        DesktopAppUiHost.downloaded.value = downloads.mapTo(HashSet(), Song::videoId)
    }

    // What reached disk goes into the library's own record, which is what the Downloads page and
    // every row's tick read from.
    LaunchedEffect(Unit) {
        DesktopDownloadQueue.finished.collect { saved ->
            downloads = (listOf(saved) + downloads.filterNot { it.videoId == saved.videoId }).take(200)
            persistence.saveDownloads(downloads)
        }
    }

    // The charts are period-filtered at read time, so a different period is a different read.
    LaunchedEffect(replayPeriod) {
        replaySummary = withContext(Dispatchers.IO) { DesktopListeningStats.loadSummary(replayPeriod) }
    }

    // Re-scanned when the filter or the folder changes, never on first composition.
    LaunchedEffect(localMusicRevision) {
        if (localMusicRevision == 0) return@LaunchedEffect
        localSongs = withContext(Dispatchers.IO) { DesktopLocalMusic.scan() }
        DesktopLocalMusicWatcher.restart()
    }

    // A track dropped into the folder appears without a relaunch.
    LaunchedEffect(Unit) {
        DesktopLocalMusicWatcher.restart()
        DesktopLocalMusicWatcher.changes.collect {
            localSongs = withContext(Dispatchers.IO) { DesktopLocalMusic.scan() }
        }
    }

    suspend fun loadExplore() {
        if (!youtubeSourceEnabled) {
            exploreState = UiState.Error("YouTube Music is disabled")
            return
        }
        // What the last launch showed goes up first; the network's answer replaces it.
        val kept = if (exploreState is UiState.Success) null else withContext(Dispatchers.IO) { DesktopFeedCache.explore() }
        exploreState = kept?.let { UiState.Success(it) } ?: UiState.Loading
        DesktopSearchClient.moodAndGenres().fold(
            onSuccess = { sections ->
                if (sections.isEmpty()) {
                    if (kept == null) exploreState = UiState.Error("Nothing to explore right now")
                } else {
                    exploreState = UiState.Success(sections)
                    DesktopFeedCache.saveExplore(sections)
                }
            },
            onFailure = { if (kept == null) exploreState = UiState.Error(it.message ?: "Could not load Explore") },
        )
    }

    suspend fun loadCharts(region: String? = chartsRegion, force: Boolean = false) {
        if (!youtubeSourceEnabled) return
        if (!force && chartsState is UiState.Success) return
        val name = "charts_${region ?: "default"}"
        val kept = if (force) null else withContext(Dispatchers.IO) { DesktopFeedCache.shelves(name) }
        chartsState = kept?.let { UiState.Success(it) } ?: UiState.Loading
        YtMusicRepository.charts(region, force).fold(
            onSuccess = { shelves ->
                chartsState = UiState.Success(shelves)
                DesktopFeedCache.saveShelves(name, shelves)
            },
            onFailure = { if (kept == null) chartsState = UiState.Error(it.message ?: "Could not load charts") },
        )
    }

    suspend fun loadNewReleases(region: String? = chartsRegion, force: Boolean = false) {
        if (!youtubeSourceEnabled) return
        if (!force && newReleasesState is UiState.Success) return
        val name = "new_releases_${region ?: "default"}"
        val kept = if (force) null else withContext(Dispatchers.IO) { DesktopFeedCache.shelves(name) }
        newReleasesState = kept?.let { UiState.Success(it) } ?: UiState.Loading
        YtMusicRepository.newReleases(region, force).fold(
            onSuccess = { shelves ->
                newReleasesState = UiState.Success(shelves)
                DesktopFeedCache.saveShelves(name, shelves)
            },
            onFailure = { if (kept == null) newReleasesState = UiState.Error(it.message ?: "Could not load new releases") },
        )
    }

    suspend fun loadNewShelves(force: Boolean = false) {
        if (!youtubeSourceEnabled) {
            newShelvesState = UiState.Error("YouTube Music is disabled")
            return
        }
        val kept = if (force || newShelvesState is UiState.Success) null else withContext(Dispatchers.IO) { DesktopFeedCache.shelves("new") }
        newShelvesState = kept?.let { UiState.Success(it) } ?: UiState.Loading
        YtMusicRepository.exploreShelves().fold(
            onSuccess = { shelves ->
                if (shelves.isEmpty()) {
                    if (kept == null) newShelvesState = UiState.Error("Nothing new right now")
                } else {
                    newShelvesState = UiState.Success(shelves)
                    DesktopFeedCache.saveShelves("new", shelves)
                }
            },
            onFailure = { if (kept == null) newShelvesState = UiState.Error(it.message ?: "Could not load New") },
        )
    }

    LaunchedEffect(destination, exploreReloads) {
        if (destination == DesktopDestination.EXPLORE &&
            (newShelvesState is UiState.Loading || exploreReloads > 0)
        ) {
            loadNewShelves(force = exploreReloads > 0)
        }
    }

    // Category buttons carry no artwork of their own, so a few are resolved at a time from the
    // shelves they open.
    LaunchedEffect(exploreState) {
        val sections = (exploreState as? UiState.Success)?.data ?: return@LaunchedEffect
        if (sections.all { section -> section.items.all { it.thumbnailUrl != null } }) return@LaunchedEffect
        val limiter = Semaphore(4)
        coroutineScope {
            sections.flatMap(MoodGenreSection::items)
                .filter { it.thumbnailUrl == null }
                .forEach { item ->
                    launch {
                        val artwork = limiter.withPermit {
                            DesktopSearchClient.moodGenreArtwork(item.browseId, item.params).getOrNull()
                        } ?: return@launch
                        val current = (exploreState as? UiState.Success)?.data ?: return@launch
                        exploreState = UiState.Success(
                            current.map { section ->
                                section.copy(
                                    items = section.items.map { entry ->
                                        if (entry.browseId == item.browseId && entry.params == item.params) {
                                            entry.copy(thumbnailUrl = artwork)
                                        } else {
                                            entry
                                        }
                                    },
                                )
                            },
                        )
                    }
                }
        }
    }

    /** The next page of the open collection, appended in place. */
    fun loadMoreCollectionSongs() {
        val collection = openedCollection ?: return
        val token = collection.continuation ?: return
        if (collectionLoadingMore) return
        collectionLoadingMore = true
        scope.launch {
            DesktopSearchClient.moreCollectionSongs(token)
                .onSuccess { (songs, next) ->
                    val current = openedCollection
                    if (current != null && current.browseId == collection.browseId) {
                        openedCollection = current.copy(
                            songs = (current.songs + songs).distinctBy(Song::videoId),
                            continuation = next,
                        )
                    }
                }
                .onFailure {
                    DesktopTrackLog.log("collection: no more rows for ${collection.browseId}: ${it.message}")
                    val current = openedCollection
                    if (current != null && current.browseId == collection.browseId) {
                        // Dropped rather than retried on scroll for ever: the trailing row is what
                        // asks, and leaving the token in place would have it ask again on every
                        // frame.
                        openedCollection = current.copy(continuation = null)
                    }
                }
            collectionLoadingMore = false
        }
    }

    fun renameOpenPlaylist(title: String) {
        val collection = openedCollection ?: return
        val localPlaylist = playlists.firstOrNull { it.id == collection.browseId }
        if (localPlaylist != null) {
            playlists = playlists.map { if (it.id == localPlaylist.id) it.copy(title = title) else it }
            persistence.savePlaylists(playlists)
            openedCollection = openedCollection
                ?.takeIf { it.browseId == collection.browseId }
                ?.copy(title = title)
                ?: openedCollection
            closePlaylistDialogs()
            return
        }
        playlistBusy = true
        playlistError = null
        scope.launch {
            DesktopSearchClient.renamePlaylist(collection.playlistId, title)
                .onSuccess {
                    // Renamed in place as well as re-fetched: the page that ordered it is still on
                    // screen showing the old name, and the library reload behind it takes a moment.
                    openedCollection = openedCollection
                        ?.takeIf { it.browseId == collection.browseId }
                        ?.copy(title = title)
                        ?: openedCollection
                    editPlaylistShelf { items ->
                        items.map { if (it.browseId == collection.browseId) it.copy(title = title) else it }
                    }
                    closePlaylistDialogs()
                    libraryStale = true
                }
                .onFailure {
                    playlistBusy = false
                    playlistError = it.message ?: "Could not rename the playlist"
                }
        }
    }

    fun deleteOpenPlaylist() {
        val collection = openedCollection ?: return
        val localPlaylist = playlists.firstOrNull { it.id == collection.browseId }
        if (localPlaylist != null) {
            playlists = playlists.filterNot { it.id == localPlaylist.id }
            persistence.savePlaylists(playlists)
            closePlaylistDialogs()
            if (openedCollection?.browseId == collection.browseId) openedCollection = null
            return
        }
        playlistBusy = true
        playlistError = null
        scope.launch {
            DesktopSearchClient.deletePlaylist(collection.playlistId)
                .onSuccess {
                    closePlaylistDialogs()
                    // Its page is the one open, and a deleted playlist has nothing left to show.
                    if (openedCollection?.browseId == collection.browseId) openedCollection = null
                    editPlaylistShelf { items -> items.filterNot { it.browseId == collection.browseId } }
                    libraryStale = true
                }
                .onFailure {
                    playlistBusy = false
                    playlistError = it.message ?: "Could not delete the playlist"
                }
        }
    }

    /** Takes one row back out of the playlist it is being read in. */
    fun removeFromOpenPlaylist(song: Song) {
        val collection = openedCollection ?: return
        val localPlaylist = playlists.firstOrNull { it.id == collection.browseId }
        if (localPlaylist != null) {
            val updatedSongs = localPlaylist.songs.filterNot { it.videoId == song.videoId }
            playlists = playlists.map { if (it.id == localPlaylist.id) it.copy(songs = updatedSongs) else it }
            persistence.savePlaylists(playlists)
            openedCollection = openedCollection
                ?.takeIf { it.browseId == collection.browseId }
                ?.copy(songs = updatedSongs)
                ?: openedCollection
            return
        }
        val setVideoId = song.setVideoId ?: return
        scope.launch {
            DesktopSearchClient.removeFromPlaylist(
                collection.playlistId,
                listOf(setVideoId to song.videoId),
            ).onSuccess {
                val current = openedCollection
                if (current != null && current.browseId == collection.browseId) {
                    openedCollection = current.copy(
                        songs = current.songs.filterNot { it.setVideoId == setVideoId },
                    )
                }
            }.onFailure {
                DesktopTrackLog.log("playlist: could not remove ${song.videoId}: ${it.message}")
            }
        }
    }

    /**
     * Sends a new order for the playlist being read. [original] and [reordered] are the same whole
     * list of entries — as it was and as the user left it — since a reorder is sent as moves relative
     * to neighbours and needs every entry to move against.
     */
    fun reorderOpenPlaylist(original: List<Song>, reordered: List<Song>) {
        val collection = openedCollection ?: return
        val localPlaylist = playlists.firstOrNull { it.id == collection.browseId }
        if (localPlaylist != null) {
            playlists = playlists.map { if (it.id == localPlaylist.id) it.copy(songs = reordered) else it }
            persistence.savePlaylists(playlists)
            openedCollection = openedCollection
                ?.takeIf { it.browseId == collection.browseId }
                ?.copy(songs = reordered, continuation = null)
                ?: openedCollection
            closePlaylistDialogs()
            return
        }
        playlistBusy = true
        playlistError = null
        scope.launch {
            DesktopSearchClient.reorderPlaylist(
                collection.playlistId,
                current = original.mapNotNull { it.setVideoId },
                target = reordered.mapNotNull { it.setVideoId },
            ).onSuccess {
                val current = openedCollection
                if (current != null && current.browseId == collection.browseId) {
                    // The whole list arrived to be reordered, so the page now shows all of it and has
                    // no further page to ask for.
                    openedCollection = current.copy(songs = reordered, continuation = null)
                }
                closePlaylistDialogs()
                libraryStale = true
            }.onFailure {
                playlistBusy = false
                playlistError = it.message ?: "Could not reorder the playlist"
            }
        }
    }

    /**
     * The account's library, re-read whenever the session behind it changes — signing in, switching
     * channel, signing out.
     */
    LaunchedEffect(activeAccountId, activeProfileId, sessionRevision) {
        youtubeSignedIn = DesktopYouTubeAuth.isSignedIn
        if (!DesktopYouTubeAuth.isSignedIn) {
            libraryState = UiState.Success(LibraryPage(emptyList(), emptyList(), emptyList()))
            return@LaunchedEffect
        }
        libraryState = UiState.Loading
        DesktopSearchClient.library().fold(
            onSuccess = { page ->
                // The continuation is a job to run, not page state — it is consumed below.
                libraryState = UiState.Success(page.copy(likedContinuation = null))
                DesktopTrackLog.log(
                    "library: ${page.likedSongs.size} liked, ${page.librarySongs.size} added, " +
                        "shelves ${page.shelves.joinToString { "${it.title}=${it.items.size}" }}",
                )
                val fromAccount = page.likedSongs.mapTo(HashSet(), Song::videoId)
                if (!likedIds.containsAll(fromAccount)) {
                    likedIds = likedIds + fromAccount
                    // Off the drawing thread: an account with a long Liked Music writes a few tens
                    // of kilobytes through the preference store, and that is a disk flush.
                    withContext(Dispatchers.IO) { persistence.saveLikedIds(likedIds) }
                }
                // Liked Music is published to the tab a page budget deep; the rest is followed here
                // for its ids alone, so a liked track past the budget still reads as liked.
                // Tied to the account it was fetched for: the liked set is one shared map, and a
                // sync still running after a switch would seed it with a stranger's likes.
                val syncingFor = activeAccountId
                page.likedContinuation?.let { token ->
                    likedSyncJob?.cancel()
                    likedSyncJob = scope.launch {
                        val extra = HashSet<String>()
                        DesktopSearchClient.syncLikedIds(token, onIds = { ids -> extra += ids })
                        if (syncingFor != DesktopAccounts.activeAccountId()) return@launch
                        if (!likedIds.containsAll(extra)) {
                            likedIds = likedIds + extra
                            withContext(Dispatchers.IO) { persistence.saveLikedIds(likedIds) }
                            DesktopTrackLog.log("library: liked sync added ${extra.size} ids past the first pages")
                        }
                    }
                }
            },
            onFailure = { libraryState = UiState.Error(it.message ?: "Could not load your library") },
        )
        // A session refused mid-flight is dropped by the request itself, so the answer to "are we
        // signed in" is only settled once the call is over.
        youtubeSignedIn = DesktopYouTubeAuth.isSignedIn
    }

    fun here() = DesktopNavEntry(
        destination = destination,
        artist = openedArtist,
        collection = openedCollection,
        mood = selectedMoodGenre,
        showAll = libraryShowAll,
        replay = overlays.replay,
        settings = overlays.settingsPage,
        settingsCategory = overlays.settingsCategory,
    )

    // Every move between places is a visit, however it was made — the sidebar, a card, a search
    // hit, the player's credits. The place left is what back returns to.
    LaunchedEffect(Unit) {
        var last: DesktopNavEntry? = null
        snapshotFlow { here() }.collect { now ->
            val before = last
            if (before != null && before.key != now.key) {
                if (navRestoring[0]) {
                    navRestoring[0] = false
                } else {
                    navHistory.add(before)
                    if (navHistory.size > NAV_HISTORY_LIMIT) navHistory.removeAt(0)
                }
            }
            // The newest copy of the same place, so an album that has paged in more tracks comes
            // back with them.
            last = now
        }
    }

    /** Back to the place before this one — the top bar's arrow, the mouse's back button, Alt+Left. */
    fun goBack() {
        // A theme with changes not saved asks first.
        if (overlays.settingsPage == DesktopSettingsPage.COLOR_THEME_EDITOR && DesktopThemeEditorGuard.interceptBack()) return
        val entry = navHistory.removeLastOrNull() ?: return
        if (entry.key == here().key) return
        navRestoring[0] = true
        destination = entry.destination
        overlays.replay = entry.replay
        overlays.settingsPage = entry.settings
        overlays.settingsCategory = entry.settingsCategory
        collectionError = null
        openedCollection = entry.collection
        libraryShowAll = entry.showAll
        if (entry.mood != selectedMoodGenre) {
            selectedMoodGenre = entry.mood
            moodGenreShelves = UiState.Loading
        }
        if (entry.artist != openedArtist) {
            openedArtist = entry.artist
            if (entry.artist != null) {
                artistState = UiState.Loading
                artistReloads++
            }
        }
    }

    fun openMoodGenre(item: MoodGenre) {
        selectedMoodGenre = item
        moodGenreShelves = UiState.Loading
    }

    LaunchedEffect(selectedMoodGenre, moodGenreReloads) {
        val item = selectedMoodGenre ?: return@LaunchedEffect
        if (moodGenreShelves !is UiState.Loading) return@LaunchedEffect
        DesktopSearchClient.moodGenreShelves(item.browseId, item.params).fold(
            onSuccess = { shelves ->
                moodGenreShelves = if (shelves.isEmpty()) {
                    UiState.Error("Nothing to explore here yet")
                } else {
                    UiState.Success(shelves)
                }
            },
            onFailure = { moodGenreShelves = UiState.Error(it.message ?: "Could not load this category") },
        )
    }

    // The menu the shared player's "…" opens.
    var playerMenuOpen by remember(selectedSong?.videoId) { mutableStateOf(false) }
    // The player's own overflow (volume, the lyrics/output/queue row, the lyric
    // footer), raised from the song menu's "More…" and drawn by the shared
    // player. Held here so the desktop song menu can open it.
    val playerPanelRequest = remember(selectedSong?.videoId) { mutableStateOf<PlayerPanel?>(null) }
    // Requests the song menu sends the player (switch lyrics/queue, translate),
    // flipped here and consumed by it, and the player's state mirrored back so the
    // menu's rows say what is on screen. Not keyed to the track: the player's own
    // panel and translation state outlive a skip, so copies recreated per track
    // would contradict it until it next changed.
    val playerQueueToggle = remember { mutableStateOf(false) }
    val playerQueueShowing = remember { mutableStateOf(false) }
    val playerTranslateToggle = remember { mutableStateOf(false) }
    val playerShowingTranslation = remember { mutableStateOf(false) }
    // Where the player's "…" is, in window coordinates, so its menu hangs off it.
    val playerMenuAnchor = remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }

    /** The song menu's verbs for [song], as the player sheet offers them. */
    fun playerSongActions(song: Song) = DesktopSongActions(
        signedIn = youtubeSignedIn,
        disliked = song.videoId in dislikedIds,
        downloaded = downloads.any { it.videoId == song.videoId },
        downloadInProgress = song.videoId in downloadInProgress,
        sleepTimerMinutes = sleepTimerMinutes,
        sleepAfterTrack = sleepAfterTrack,
        onToggleDislike = ::toggleDislike,
        onAddToPlaylist = { playlistTarget = it },
        onDownload = ::downloadSong,
        onRemoveDownload = ::removeDownload,
        onStartRadio = ::startRadio,
        onPlayNext = ::playNext,
        onAddToQueue = ::addToQueue,
        // Both leave the player, the way opening a page from Android's sheet collapses it.
        onOpenAlbum = { id ->
            overlays.nowPlaying = false
            openAlbum(id)
        },
        onOpenArtist = { id ->
            overlays.nowPlaying = false
            openArtist(id, song.artist)
        },
        onSleepTimer = { minutes ->
            if (minutes == null) DesktopSleepTimer.cancel() else DesktopSleepTimer.start(minutes)
        },
        onSleepAfterTrack = { DesktopSleepTimer.startAfterTrack() },
        onShare = ::shareSong,
    )

    // What the shared player reads as settings, kept in step with the window's own.
    SideEffect {
        DesktopPlayerSettings.animatedCanvas.value = animatedCanvas
        DesktopPlayerSettings.fullBleedArtwork.value = fullBleedArtwork
        DesktopPlayerSettings.legacyMeshGradient.value = legacyMeshGradient
        DesktopPlayerSettings.lyricsBlur.value = lyricsBlur
        DesktopPlayerSettings.syncedLyrics.value = syncedLyrics
        DesktopPlayerSettings.showNerdStats.value = showNerdStats
        DesktopPlayerSettings.smartFadeEnabled.value = automix
        DesktopPlayerSettings.smartAnalysis.value = playback.smartAnalysis
        DesktopPlayerSettings.smartMixInProgress.value = playback.mixing
        DesktopPlayerSettings.smartTransitionWindow.value = playback.transitionWindow
        DesktopPlayerSettings.lyricsSourceOrder.value =
            DesktopLyricsClient.enabledSources(lyricsOrder, lyricsOn).mapNotNull(::lyricsSourceNamed)
        DesktopPlayerHost.volumeLevel.value = volume
        DesktopPlayerHost.onVolumeChange = {
            volume = it
            persistence.saveString("volume", it.toString())
        }
    }

    // The engine's measured stream, as the player's quality badge and stats line read it — with
    // the source named the way the badge shows it: a configured source by its own name, and a
    // stream from no source at all as a file on this computer (a download or the listener's own
    // copy), which the badge describes by its own figures.
    LaunchedEffect(playback.streamFormat, playback.streamSourceId, sourceConfigs) {
        val sourceName = when (val id = playback.streamSourceId) {
            null -> NerdStats.LOCAL_SOURCE.takeIf { playback.song?.isLive != true }
            else -> sourceConfigs.firstOrNull { it.id == id }?.displayName ?: id
        }
        NerdStats.current.value = playback.streamFormat?.nerdSnapshot(sourceName)
    }
    LaunchedEffect(playback.searchingBetter, selectedSong?.videoId) {
        NerdStats.racingLossless.value = selectedSong?.videoId
            ?.takeIf { playback.searchingBetter }
            ?.let(::setOf)
            .orEmpty()
    }
    LaunchedEffect(playback.streamFormat, playback.isPlaying) {
        DesktopPlayerHost.pipeline.value = playbackEngine.pipeline()
    }
    DesktopPlayerHost.pipelineDialog = { onDismiss ->
        DesktopAudioPipelineDialog(
            format = playback.streamFormat,
            sourceName = playback.streamSourceId?.let { id ->
                sourceConfigs.firstOrNull { it.id == id }?.displayName
            },
            pipeline = playbackEngine.pipeline(),
            onDismiss = onDismiss,
        )
    }

    // What the player and the lyrics column beside the page both read, worked out once for the two.
    val sharedLyrics = lyrics?.lines
    val sharedLyricsSource = remember(lyrics) { lyrics?.source?.let(::lyricsSourceNamed) }
    val sharedLyricsUnavailable = !lyricsLoading && sharedLyrics.isNullOrEmpty()
    val providerStates = remember(lyricsOrder, lyricsOn, sharedLyricsSource, lyricsLoading) {
        DesktopLyricsClient.enabledSources(lyricsOrder, lyricsOn)
            .mapNotNull(::lyricsSourceNamed)
            .associateWith { source ->
                when {
                    source == sharedLyricsSource -> LyricsProviderState.FOUND
                    lyricsProviderResults.value[source] != null -> lyricsProviderResults.value.getValue(source)
                    lyricsLoading -> LyricsProviderState.FETCHING
                    else -> LyricsProviderState.NOT_FETCHED
                }
            }
    }

    // Every provider the song menu's lyrics drawer lists — all of them, in the
    // saved order, not just the enabled ones — each carrying what its last race
    // turned up so the row can read "Found", "Not found" or "Searching…". The
    // winner is the one the sheet shows now.
    val menuLyricsProviders = remember(
        lyricsOrder,
        lyricsOn,
        lyricsOnly,
        lyricsLoading,
        lyrics?.source,
        lyricsProviderResults.value,
    ) {
        val currentLabel = lyrics?.source
        val asked = lyricsOnly?.let { listOf(it) } ?: DesktopLyricsClient.enabledSources(lyricsOrder, lyricsOn)
        lyricsOrder.map { label ->
            val source = lyricsSourceNamed(label)
            val state = when {
                label == currentLabel -> LyricsProviderState.FOUND
                source != null && lyricsProviderResults.value[source] != null -> lyricsProviderResults.value.getValue(source)
                lyricsLoading && label in asked -> LyricsProviderState.FETCHING
                else -> LyricsProviderState.NOT_FETCHED
            }
            DesktopLyricsProviderRow(label, state, label == currentLabel)
        }
    }

    // The queue's edits, for the player's queue and the queue column alike.
    fun removeFromQueue(at: Int) {
        if (DesktopListenTogether.state.value.controlsLocked) return
        val edited = liveQueue.removeAt(at)
        if (edited !== liveQueue) {
            liveQueue = edited
            saveQueue()
            partySyncHolder[0]?.onLocalIntent()
        }
    }

    fun moveInQueue(from: Int, to: Int) {
        if (DesktopListenTogether.state.value.controlsLocked) return
        val edited = liveQueue.move(from, to)
        if (edited !== liveQueue) {
            liveQueue = edited
            saveQueue()
            partySyncHolder[0]?.onLocalIntent()
        }
    }

    // Clears what the listener queued by hand, as the phone's Clear does; the album and AutoPlay
    // stay where they are.
    fun clearQueue() {
        if (DesktopListenTogether.state.value.controlsLocked) return
        val edited = liveQueue.withoutUserQueue()
        if (edited === liveQueue) return
        liveQueue = edited
        saveQueue()
        partySyncHolder[0]?.onLocalIntent()
    }

    fun seekPlayer(target: Long) {
        if (DesktopListenTogether.state.value.controlsLocked) return
        if (deviceTransport { it.seekTo(target.coerceAtLeast(0L)) }) return
        val duration = playback.durationMs
        playbackEngine.seekTo(
            if (duration > 0) target.coerceIn(0L, duration) else target.coerceAtLeast(0L),
        )
        partySyncHolder[0]?.onLocalIntent()
    }

    val themeMode by DesktopAppearanceSettings.themeMode.collectAsState()
    LaunchedEffect(themeMode) {
        when (themeMode) {
            DesktopThemeMode.DARK -> DesktopUiTheme.dark = true
            DesktopThemeMode.LIGHT -> DesktopUiTheme.dark = false
            // The system's mode is read again every few seconds, so a switch there carries over.
            DesktopThemeMode.SYSTEM -> while (true) {
                DesktopUiTheme.dark = withContext(Dispatchers.IO) { DesktopSystemTheme.isDark() }
                delay(DesktopSystemTheme.POLL_MS)
            }
        }
    }

    val colorThemeId by DesktopAppearanceSettings.colorThemeId.collectAsState()
    val customColorThemes by DesktopAppearanceSettings.customColorThemes.collectAsState()
    val colorTheme = remember(colorThemeId, customColorThemes) { ColorThemes.resolve(colorThemeId, customColorThemes) }
    val themeColors = remember(colorTheme, DesktopUiTheme.dark) {
        if (colorTheme.isOriginal) null else DesktopThemeColors(colorTheme.palette(DesktopUiTheme.dark))
    }

    CompositionLocalProvider(
        LocalDesktopDark provides DesktopUiTheme.dark,
        LocalDesktopTheme provides themeColors,
    ) {
    MaterialTheme(
        colorScheme = desktopColorScheme(),
        typography = desktopTypography(),
    ) {
        val ambientBackdrop by DesktopAppearanceSettings.ambientBackdrop.collectAsState()
        val ambientArtworkUrl = replaySummary.songs.firstOrNull()?.song?.thumbnailUrl
            .takeIf { overlays.replay }
            ?: selectedSong?.thumbnailUrl.takeIf { ambientBackdrop }
        val windowScope = LocalDesktopWindowScope.current
        val dark = DesktopUiTheme.dark
        val openedArtistSuccess = (artistState as? UiState.Success)?.data
        val openedAppleArtistArt by produceState<AppleArtistArt?>(
            initialValue = openedArtist?.browseId?.let(AppleArtistArtRepository::cached),
            key1 = openedArtist?.browseId,
            key2 = openedArtistSuccess?.songs?.size,
        ) {
            val browseId = openedArtist?.browseId ?: run {
                value = null
                return@produceState
            }
            AppleArtistArtRepository.cached(browseId)?.let {
                value = it
                return@produceState
            }
            val artist = openedArtistSuccess ?: return@produceState
            val name = artist.name?.takeIf(String::isNotBlank) ?: openedArtist?.name.orEmpty()
            if (name.isNotBlank() && artist.songs.isNotEmpty()) {
                value = AppleArtistArtRepository.artFor(browseId, name) {
                    AppleCatalogue.titlesOf(artist)
                }
            }
        }
        val appleArtistTint = remember(openedArtist?.browseId, openedAppleArtistArt) {
            val art = openedAppleArtistArt ?: return@remember null
            if (openedArtist == null) return@remember null
            val bg = Color(art.background)
            val rawAccent = art.keyColor?.let(::Color)?.takeIf { it != bg }
                ?: Color(art.accent).takeIf { it != bg }
            DesktopArtworkColor(
                background = bg,
                dark = srgbRelativeLuminance(bg) < 0.34f,
                accent = rawAccent,
            )
        }
        val detailTintUrl = when {
            overlays.replay || overlays.settingsPage != null -> null
            openedArtist != null && appleArtistTint == null ->
                openedArtistSuccess?.let { art ->
                    openedAppleArtistArt?.heroUrl ?: art.bannerUrl ?: art.thumbnailUrl
                }
            openedCollection != null && !openedCollection!!.loading &&
                openedCollection!!.let { col ->
                    val rawId = col.browseId.removePrefix("VL")
                    rawId != "LM" &&
                        col.browseId != "FEmusic_liked_videos" &&
                        col.browseId != "local:liked" &&
                        !col.title.equals("Liked Music", ignoreCase = true) &&
                        !col.title.equals("Your Likes", ignoreCase = true) &&
                        !col.title.equals("Me gusta", ignoreCase = true) &&
                        !col.title.equals("Música que me gusta", ignoreCase = true)
                } ->
                openedCollection!!.thumbnailUrl ?: openedCollection!!.songs.firstOrNull()?.thumbnailUrl
            else -> null
        }
        val measuredTint = rememberDesktopArtworkTint(detailTintUrl)
        val activePageTint = (appleArtistTint ?: measuredTint).takeIf {
            themeColors == null && !overlays.replay && overlays.settingsPage == null &&
                (openedArtist != null || openedCollection != null)
        }
        val activeArtistIconColor = remember(activePageTint, openedArtist?.browseId, dark) {
            if (openedArtist != null) pickArtistIconColor(activePageTint?.accent, dark) else null
        }
        val animatedPageBg by animateColorAsState(
            targetValue = activePageTint?.background ?: DesktopBackground,
            animationSpec = tween(durationMillis = 300),
            label = "desktopPageTintBg",
        )
        // The title bar takes on the top of the page: the theme's own, or the active page tint.
        val titleBarColor = themeColors?.palette?.gradient?.firstOrNull() ?: themeColors?.background
            ?: activePageTint?.background
            ?: DesktopWindowsTheme.backgroundFor(dark)
        LaunchedEffect(windowScope?.window, titleBarColor) {
            val window = windowScope?.window ?: return@LaunchedEffect
            DesktopWindowsTheme.updateTitleBar(window, titleBarColor)
        }
        val windowActions = LocalDesktopWindowActions.current
        CompositionLocalProvider(
            LocalDesktopPageTint provides activePageTint,
            LocalArtistIconColor provides activeArtistIconColor,
            LocalContentColor provides (activePageTint?.primaryText ?: Ink),
            LocalNowPlaying provides selectedSong,
        ) {
            DesktopFrame(
                containerColor = animatedPageBg,
                baseChromeColor = DesktopBackground,
                isNowPlaying = overlays.nowPlaying && selectedSong != null,
                backdrop = { transparentBase ->
                    val ambientArtworkUrl = replaySummary.songs.firstOrNull()?.song?.thumbnailUrl
                        .takeIf { overlays.replay }
                        ?: selectedSong?.thumbnailUrl.takeIf { ambientBackdrop && activePageTint == null }
                    DesktopPageBackdrop(
                        artworkUrl = ambientArtworkUrl,
                        transparentBase = transparentBase || activePageTint != null,
                    )
                },
                modifier = Modifier
                    .onPreviewKeyEvent { event ->
                        if (event.type != KeyEventType.KeyUp) return@onPreviewKeyEvent false
                        val isCmdOrCtrl = if (DesktopPlatform.isMac) event.isMetaPressed else event.isCtrlPressed
                        when {
                            event.key == Key.MediaPlayPause -> {
                                if (selectedSong != null) togglePlayPauseFromUser()
                                true
                            }
                            event.key == Key.MediaNext -> {
                                playNext()
                                true
                            }
                            event.key == Key.MediaPrevious -> {
                                playPrevious()
                                true
                            }
                            event.key == Key.MediaStop -> {
                                if (playback.isPlaying) togglePlayPauseFromUser()
                                playbackEngine.seekTo(0L)
                                true
                            }
                            event.key == Key.F11 -> {
                                DesktopWindowMode.toggle()
                                true
                            }
                            event.key == Key.F1 || (isCmdOrCtrl && event.key == Key.Slash) -> {
                                overlays.keyboardShortcuts = !overlays.keyboardShortcuts
                                true
                            }
                            event.key == Key.DirectionLeft && event.isAltPressed && !overlays.nowPlaying -> {
                                goBack()
                                true
                            }
                            isCmdOrCtrl && event.key == Key.Comma -> {
                                openSettings()
                                true
                            }
                            isCmdOrCtrl && (event.key == Key.F || event.key == Key.K) -> {
                                searchFocusRequested = true
                                true
                            }
                            isCmdOrCtrl && event.key == Key.W -> {
                                when {
                                    overlays.keyboardShortcuts -> overlays.keyboardShortcuts = false
                                    overlays.nowPlaying -> overlays.nowPlaying = false
                                    overlays.sidePanel != null -> overlays.sidePanel = null
                                    overlays.settingsPage != null -> goBack()
                                    else -> windowActions?.close?.invoke()
                                }
                                true
                            }
                            DesktopPlatform.isMac && event.isMetaPressed && !event.isShiftPressed && event.key == Key.M -> {
                                windowActions?.minimize?.invoke()
                                true
                            }
                            (if (DesktopPlatform.isMac) (event.isMetaPressed && event.isShiftPressed) else (isCmdOrCtrl && !event.isShiftPressed)) && event.key == Key.M -> {
                                toggleMute()
                                true
                            }
                            // One layer at a time, innermost first: the shortcuts dialog, the player's own side panel, then
                            // the player.
                            event.key == Key.Escape -> when {
                                overlays.keyboardShortcuts -> {
                                    overlays.keyboardShortcuts = false
                                    true
                                }
                                // The player's own layers first — the lyrics, the queue, a
                                // drawer — in the order Android's back reaches them.
                                overlays.nowPlaying && PlayerBack.dispatch() -> true
                                overlays.nowPlaying -> {
                                    overlays.nowPlaying = false
                                    true
                                }
                                overlays.sidePanel != null -> {
                                    overlays.sidePanel = null
                                    true
                                }
                                // A page of Settings steps back the way the back button does, unless
                                // one of its prompts is up over it.
                                overlays.settingsPage != null &&
                                    !overlays.lastfmLogin && !overlays.listenBrainzToken && !overlays.discordToken -> {
                                    goBack()
                                    true
                                }
                                else -> false
                            }
                            else -> false
                        }
                    }
                    .onKeyEvent { event ->
                        if (event.type != KeyEventType.KeyUp) return@onKeyEvent false
                        val isCmdOrCtrl = if (DesktopPlatform.isMac) event.isMetaPressed else event.isCtrlPressed
                        when {
                            // Spacebar toggles playback when not consumed by an active text field
                            event.key == Key.Spacebar && !isCmdOrCtrl && !event.isAltPressed -> {
                                if (selectedSong != null) {
                                    togglePlayPauseFromUser()
                                    true
                                } else false
                            }
                            // Next track: Ctrl + Right arrow
                            isCmdOrCtrl && !event.isAltPressed && event.key == Key.DirectionRight -> {
                                playNext()
                                true
                            }
                            // Previous track: Ctrl + Left arrow
                            isCmdOrCtrl && !event.isAltPressed && event.key == Key.DirectionLeft -> {
                                playPrevious()
                                true
                            }
                            // Toggle shuffle: Ctrl + S
                            isCmdOrCtrl && !event.isShiftPressed && event.key == Key.S -> {
                                setShuffle(!shuffle)
                                true
                            }
                            // Toggle repeat mode: Ctrl + R
                            isCmdOrCtrl && !event.isShiftPressed && event.key == Key.R -> {
                                val nextMode = repeatMode.next()
                                repeatMode = nextMode
                                persistence.saveString("repeat_mode", nextMode.name)
                                true
                            }
                            // Toggle lyrics side panel: Ctrl + L
                            isCmdOrCtrl && !event.isShiftPressed && event.key == Key.L -> {
                                overlays.toggleSidePanel(DesktopSidePanel.LYRICS)
                                true
                            }
                            // Toggle queue side panel: Ctrl + Q (non-Mac) or Ctrl/Cmd + J
                            ((!DesktopPlatform.isMac && isCmdOrCtrl && event.key == Key.Q) || (isCmdOrCtrl && event.key == Key.J)) -> {
                                overlays.toggleSidePanel(DesktopSidePanel.QUEUE)
                                true
                            }
                            // Toggle Now Playing overlay: Ctrl + N or Ctrl + P
                            isCmdOrCtrl && !event.isShiftPressed && (event.key == Key.N || event.key == Key.P) -> {
                                overlays.nowPlaying = !overlays.nowPlaying
                                true
                            }
                            // Favorite / Like current track: Ctrl + D
                            isCmdOrCtrl && !event.isShiftPressed && event.key == Key.D -> {
                                selectedSong?.let { toggleLike(it) }
                                true
                            }
                            // Toggle audio output dialog: Ctrl + O
                            isCmdOrCtrl && !event.isShiftPressed && event.key == Key.O -> {
                                overlays.audioOutput = !overlays.audioOutput
                                true
                            }
                            // Shift + Left / Right arrow keys seek 15s (faster seek)
                            event.key == Key.DirectionRight && !event.isAltPressed && !isCmdOrCtrl && event.isShiftPressed -> {
                                val current = playback.positionMs
                                val duration = playback.durationMs
                                val nextPos = (current + 15_000L).coerceAtMost(if (duration > 0) duration else current + 15_000L)
                                playbackEngine.seekTo(nextPos)
                                true
                            }
                            event.key == Key.DirectionLeft && !event.isAltPressed && !isCmdOrCtrl && event.isShiftPressed -> {
                                val current = playback.positionMs
                                val nextPos = (current - 15_000L).coerceAtLeast(0L)
                                playbackEngine.seekTo(nextPos)
                                true
                            }
                            // Left / Right arrow keys seek 5s
                            event.key == Key.DirectionRight && !event.isAltPressed && !isCmdOrCtrl && !event.isShiftPressed -> {
                                val current = playback.positionMs
                                val duration = playback.durationMs
                                val nextPos = (current + 5_000L).coerceAtMost(if (duration > 0) duration else current + 5_000L)
                                playbackEngine.seekTo(nextPos)
                                true
                            }
                            event.key == Key.DirectionLeft && !event.isAltPressed && !isCmdOrCtrl && !event.isShiftPressed -> {
                                val current = playback.positionMs
                                val nextPos = (current - 5_000L).coerceAtLeast(0L)
                                playbackEngine.seekTo(nextPos)
                                true
                            }
                            // Ctrl + Shift + Down: Mute volume (Spotify standard)
                            isCmdOrCtrl && event.isShiftPressed && event.key == Key.DirectionDown -> {
                                if (volume > 0f) {
                                    volumeBeforeMute = volume
                                    volume = 0f
                                    persistence.saveString("volume", "0.0")
                                }
                                true
                            }
                            // Ctrl + Shift + Up: Restore or max volume
                            isCmdOrCtrl && event.isShiftPressed && event.key == Key.DirectionUp -> {
                                val restored = (volumeBeforeMute ?: 1.0f).coerceIn(0.05f, 1.0f)
                                volume = restored
                                volumeBeforeMute = null
                                persistence.saveString("volume", restored.toString())
                                true
                            }
                            // Ctrl + Up / Down adjusts volume by 5%
                            isCmdOrCtrl && !event.isShiftPressed && event.key == Key.DirectionUp -> {
                                volume = (volume + 0.05f).coerceAtMost(1.0f)
                                persistence.saveString("volume", volume.toString())
                                true
                            }
                            isCmdOrCtrl && !event.isShiftPressed && event.key == Key.DirectionDown -> {
                                volume = (volume - 0.05f).coerceAtLeast(0.0f)
                                persistence.saveString("volume", volume.toString())
                                true
                            }
                            else -> false
                        }
                    },
                topBar = { compact ->
                    DesktopTopBar(
                        compact = compact,
                        offlineMode = offlineMode,
                        onToggleOfflineMode = {
                            offlineMode = !offlineMode
                            persistence.saveOfflineMode(offlineMode)
                        },
                        song = selectedSong,
                        isPlaying = playback.isPlaying,
                        isLoading = playback.isLoading,
                        previousEnabled = liveQueue.hasPrevious ||
                            playback.positionMs > BACK_RESTARTS_AFTER_MS,
                        progress = if (playback.durationMs > 0L) {
                            playback.positionMs.toFloat() / playback.durationMs.toFloat()
                        } else {
                            0f
                        },
                        volume = playback.volume,
                        shuffle = shuffle,
                        repeatMode = repeatMode,
                        onPlayPause = { if (selectedSong != null) togglePlayPauseFromUser() },
                        onPrevious = ::playPrevious,
                        onNext = ::playNext,
                        onShuffleChange = ::setShuffle,
                        onRepeatModeChange = {
                            repeatMode = it
                            persistence.saveString("repeat_mode", it.name)
                        },
                        onOpenNowPlaying = { overlays.nowPlaying = true },
                        onVolumeChange = {
                            volume = it
                            persistence.saveString("volume", it.toString())
                        },
                        onOpenAudioOutput = { overlays.audioOutput = true },
                        // A second click on the same button puts the column away, as in Apple Music.
                        onOpenLyrics = { overlays.toggleSidePanel(DesktopSidePanel.LYRICS) },
                        onOpenQueue = { overlays.toggleSidePanel(DesktopSidePanel.QUEUE) },
                        sidePanel = overlays.sidePanel,
                        accountAvatar = activeAccount?.profiles?.firstOrNull { it.profileId == activeProfileId }?.avatar?.takeIf { it.isNotBlank() }
                            ?: activeAccount?.avatar?.takeIf { it.isNotBlank() }
                            ?: activeAccount?.profiles?.firstOrNull()?.avatar?.takeIf { it.isNotBlank() },
                        onOpenAccounts = { DesktopTrackLog.log("accounts: opening the switcher"); overlays.accounts = !overlays.accounts },
                        canGoBack = navHistory.isNotEmpty(),
                        onBack = ::goBack,
                    )
                },
                sidebar = {
                    val libraryShelves = (libraryState as? UiState.Success)?.data?.shelves.orEmpty()
                    DesktopSidebar(
                        destination = destination,
                        accountPlaylists = sidebarAccountPlaylists,
                        localPlaylists = playlists,
                        libraryShelves = libraryShelves,
                        activeLibraryShelfTitle = libraryShowAll?.title,
                        openedCollectionId = openedCollection?.browseId,
                        inDetailOrOverlay = openedArtist != null || openedCollection != null || overlays.replay || overlays.settingsPage != null,
                        inSettings = overlays.settingsPage != null || destination == DesktopDestination.SETTINGS,
                        signedIn = youtubeSignedIn,
                        onDestinationSelected = { dest ->
                            libraryShowAll = null
                            selectDestination(dest)
                        },
                        onOpenLibrarySection = { sectionKey ->
                            if (sectionKey == "made-for-you") {
                                selectDestination(DesktopDestination.LIBRARY)
                                libraryShowAll = HomeShelf("Made for You", emptyList())
                                scope.launch {
                                    YtMusicRepository.mixedForYou().onSuccess { items ->
                                        if (libraryShowAll?.title == "Made for You") {
                                            libraryShowAll = HomeShelf("Made for You", items)
                                        }
                                    }
                                }
                            } else {
                                val targetShelf = libraryShelves.firstOrNull { shelf ->
                                    val t = shelf.title.lowercase()
                                    when (sectionKey) {
                                        "artists" -> "artist" in t
                                        "albums" -> "album" in t
                                        "songs" -> "song" in t || "liked" in t
                                        "playlists" -> "playlist" in t
                                        else -> false
                                    }
                                }
                                selectDestination(DesktopDestination.LIBRARY)
                                libraryShowAll = targetShelf
                            }
                        },
                        onOpenAccountPlaylist = { openShelfItem(it, PLAYLISTS_SHELF) },
                        onOpenLocalPlaylist = ::openPlaylist,
                        onToggleSettings = {
                            if (overlays.settingsPage != null || destination == DesktopDestination.SETTINGS) {
                                goBack()
                            } else {
                                openSettings()
                            }
                        },
                        accountAvatar = activeAccount?.profiles?.firstOrNull { it.profileId == activeProfileId }?.avatar?.takeIf { it.isNotBlank() }
                            ?: activeAccount?.avatar?.takeIf { it.isNotBlank() }
                            ?: activeAccount?.profiles?.firstOrNull()?.avatar?.takeIf { it.isNotBlank() },
                        accountName = activeAccount?.profiles?.firstOrNull { it.profileId == activeProfileId }?.name?.takeIf { it.isNotBlank() }
                            ?: activeAccount?.name?.takeIf { it.isNotBlank() },
                        accountsOpen = overlays.accounts,
                        onOpenAccounts = { DesktopTrackLog.log("accounts: opening the switcher"); overlays.accounts = !overlays.accounts },
                    )
                },
                bottomBar = { compact ->
                    if (!compact) DesktopPlayerCapsule(
                        song = selectedSong,
                        isPlaying = playback.isPlaying,
                        isLoading = playback.isLoading,
                        previousEnabled = liveQueue.hasPrevious || playback.positionMs > BACK_RESTARTS_AFTER_MS,
                        nextEnabled = liveQueue.hasNext || repeatMode != DesktopRepeatMode.OFF || DesktopAutoplay.enabled(partyState, autoplay),
                        hidden = overlays.nowPlaying && selectedSong != null,
                        progress = if (playback.durationMs > 0L) {
                            playback.positionMs.toFloat() / playback.durationMs.toFloat()
                        } else {
                            0f
                        },
                        positionMs = playback.positionMs,
                        durationMs = playback.durationMs,
                        liked = selectedSong?.videoId in likedIds,
                        volume = playback.volume,
                        shuffle = shuffle,
                        repeatMode = repeatMode,
                        onPlayPause = { if (selectedSong != null) togglePlayPauseFromUser() },
                        onPrevious = ::playPrevious,
                        onNext = ::playNext,
                        onSeek = ::seekPlayer,
                        onToggleLike = { selectedSong?.let(::toggleLike) },
                        onShuffleChange = ::setShuffle,
                        onRepeatModeChange = {
                            repeatMode = it
                            persistence.saveString("repeat_mode", it.name)
                        },
                        onOpenNowPlaying = { overlays.nowPlaying = true },
                        onOpenAlbum = { id -> openAlbum(id) },
                        onOpenArtist = { id, name ->
                            if (id != null) {
                                openArtist(id, name)
                            } else {
                                scope.launch {
                                    YtMusicRepository.findArtistPageId(name).getOrNull()
                                        ?.let { found -> openArtist(found, name) }
                                }
                            }
                        },
                        onVolumeChange = {
                            volume = it
                            persistence.saveString("volume", it.toString())
                        },
                        onOpenLyrics = { overlays.toggleSidePanel(DesktopSidePanel.LYRICS) },
                        onOpenQueue = { overlays.toggleSidePanel(DesktopSidePanel.QUEUE) },
                        sidePanel = overlays.sidePanel.takeIf { selectedSong != null },
                        songContextMenu = { song, onDismiss ->
                            DesktopSongMenuFor(
                                song = song,
                                liked = song.videoId in likedIds,
                                actions = songActionsFor(song),
                                onToggleLike = { toggleLike(song) },
                                onRevertToOriginal = null,
                                onUpgradeQuality = null,
                                onAudioOutput = {
                                    onDismiss()
                                    overlays.audioOutput = true
                                },
                                lyricsOffsetMs = lyricsOffsetMs,
                                onSetLyricsOffset = { DesktopPlayerSettings.setLyricsOffsetMs(it) },
                                onDismiss = onDismiss,
                            )
                        },
                    ) else DesktopBottomChrome(
                        compact = compact,
                        destination = destination,
                        song = selectedSong,
                        isPlaying = playback.isPlaying,
                        onDestinationSelected = ::selectDestination,
                        onExpand = { overlays.nowPlaying = true },
                        onPlayPause = { if (selectedSong != null) togglePlayPauseFromUser() },
                        onNext = ::playNext,
                    )
                },
                trailing = {
                    val current = selectedSong
                    DesktopSidePanelColumn(
                        panel = overlays.sidePanel.takeIf { current != null },
                        onClose = { overlays.sidePanel = null },
                    ) { which ->
                        if (current == null) return@DesktopSidePanelColumn
                        when (which) {
                            DesktopSidePanel.LYRICS -> LyricsSidePanel(
                                song = current,
                                isPlaying = playback.isPlaying,
                                position = playerPosition,
                                lyrics = sharedLyrics,
                                lyricsSource = sharedLyricsSource,
                                lyricsProviderStates = providerStates,
                                onSelectLyricsProvider = { source -> lyricsOnly = source.label },
                                lyricsUnavailable = sharedLyricsUnavailable,
                                onSeek = ::seekPlayer,
                                modifier = Modifier.fillMaxSize(),
                            )
                            DesktopSidePanel.QUEUE -> QueueSidePanel(
                                queue = liveQueue.songs,
                                queueIndex = liveQueue.index,
                                autoplayEnabled = DesktopAutoplay.enabled(partyState, autoplay),
                                onJumpTo = ::playQueueIndex,
                                onRemove = ::removeFromQueue,
                                onMove = ::moveInQueue,
                                onClear = ::clearQueue,
                                onSaveQueue = ::saveCurrentQueueAsPlaylist,
                                onToggleAutoplay = {
                                    autoplay = !autoplay
                                    persistence.saveBoolean("autoplay", autoplay)
                                },
                                crossfadeSeconds = crossfadeSeconds,
                                onCrossfadeChange = { secs ->
                                    automix = false
                                    crossfadeSeconds = secs
                                    persistence.saveBoolean("automix", false)
                                    persistence.saveString("crossfade_seconds", secs.toString())
                                },
                                automixEnabled = automix,
                                onAutomixToggle = {
                                    automix = !automix
                                    persistence.saveBoolean("automix", automix)
                                },
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                },
                overlay = {
                    DesktopPlayerSheet(
                        visible = overlays.nowPlaying && selectedSong != null,
                        onDismiss = {
                            DesktopWindowMode.exit()
                            overlays.nowPlaying = false
                        },
                    ) { windowWidth, windowHeight ->
                        val current = selectedSong ?: return@DesktopPlayerSheet
                        val playerSong = trackLinks?.takeIf { it.videoId == current.videoId }
                            ?.let { extra ->
                                current.copy(
                                    artistId = current.artistId ?: extra.artistId,
                                    // Same as on the phone: the watch-queue lookup
                                    // is what carries a channel per credited
                                    // artist, so it is what makes every name in
                                    // the credit line openable.
                                    artists = current.artists.ifEmpty { extra.artists },
                                    albumId = current.albumId ?: extra.albumId,
                                    albumName = current.albumName ?: extra.albumName,
                                )
                            }
                            ?: current
                        NowPlayingScreen(
                            song = playerSong,
                            isPlaying = playback.isPlaying,
                            isLoading = playback.isLoading,
                            position = playerPosition,
                            durationMs = playback.durationMs,
                            audioVersionSwitching = false,
                            qualityUpgraded = false,
                            queue = liveQueue.songs,
                            queueIndex = liveQueue.index,
                            hasPrevious = liveQueue.hasPrevious,
                            hasNext = liveQueue.hasNext,
                            repeatMode = when (repeatMode) {
                                DesktopRepeatMode.OFF -> RepeatModes.OFF
                                DesktopRepeatMode.ONE -> RepeatModes.ONE
                                DesktopRepeatMode.ALL -> RepeatModes.ALL
                            },
                            shuffleEnabled = shuffle,
                            autoplayEnabled = DesktopAutoplay.enabled(partyState, autoplay),
                            signedIn = youtubeSignedIn,
                            // This app keeps its own likes on disk, so the heart
                            // stays even before an account is connected.
                            localLikes = true,
                            accountName = activeAccount?.profiles?.firstOrNull { it.profileId == activeProfileId }?.name?.takeIf(String::isNotBlank)
                                ?: activeAccount?.name?.takeIf(String::isNotBlank),
                            likeStatus = when (current.videoId) {
                                in likedIds -> LikeStatus.LIKE
                                in dislikedIds -> LikeStatus.DISLIKE
                                else -> LikeStatus.INDIFFERENT
                            },
                            onToggleLike = { toggleLike(current) },
                            onHoldLike = { playlistTarget = current },
                            onPlayPause = ::togglePlayPauseFromUser,
                            onNext = ::playNext,
                            onPrevious = ::playPrevious,
                            onBlockedControl = {
                                DesktopPlayerHost.showMessage("Only the party host can change playback")
                            },
                            onSeek = ::seekPlayer,
                            onSeekFraction = { fraction ->
                                val duration = playbackEngine.state.value.durationMs
                                if (duration > 0) seekPlayer((fraction * duration).toLong())
                            },
                            onToggleShuffle = { setShuffle(!shuffle) },
                            // The phone's order: off, all, one.
                            onCycleRepeat = {
                                repeatMode = when (repeatMode) {
                                    DesktopRepeatMode.OFF -> DesktopRepeatMode.ALL
                                    DesktopRepeatMode.ALL -> DesktopRepeatMode.ONE
                                    DesktopRepeatMode.ONE -> DesktopRepeatMode.OFF
                                }
                                persistence.saveString("repeat_mode", repeatMode.name)
                            },
                            onToggleAutoplay = {
                                setAutoplay(!DesktopAutoplay.enabled(DesktopListenTogether.state.value, autoplay))
                            },
                            onJumpTo = ::playQueueIndex,
                            onRemoveFromQueue = ::removeFromQueue,
                            onMoveInQueue = ::moveInQueue,
                            onClearQueue = ::clearQueue,
                            onSaveQueue = ::saveCurrentQueueAsPlaylist,
                            onOpenMenu = { playerMenuOpen = true },
                            onOpenAlbum = { id ->
                                overlays.nowPlaying = false
                                openAlbum(id)
                            },
                            // The lead credit carries the track's own channel
                            // id and opens straight away; anyone else on the
                            // line has no id, so the page is found from the
                            // name — and only when the answer is that name
                            // exactly, so a fragment like "2115" opens nothing
                            // rather than White 2115.
                            onOpenArtist = { id, name ->
                                overlays.nowPlaying = false
                                if (id != null) {
                                    openArtist(id, name)
                                } else {
                                    scope.launch {
                                        YtMusicRepository.findArtistPageId(name).getOrNull()
                                            ?.let { found -> openArtist(found, name) }
                                    }
                                }
                            },
                            onOpenPlaybackSource = {
                                val id = playerSong.playbackSourceId
                                overlays.nowPlaying = false
                                if (playerSong.playbackSourceType == PlaybackSourceType.BROWSE && id != null) {
                                    openAlbum(id)
                                } else if (playerSong.playbackSourceType == PlaybackSourceType.RADIO || playerSong.radioName != null) {
                                    openRadioDetail(playerSong)
                                }
                            },
                            onListenTogether = {
                                overlays.listenTogether = true
                            },
                            lyrics = sharedLyrics,
                            lyricsSource = sharedLyricsSource,
                            lyricsProviderStates = providerStates,
                            onSelectLyricsProvider = { source -> lyricsOnly = source.label },
                            lyricsUnavailable = sharedLyricsUnavailable,
                            lyricsOffsetOpen = false,
                            onDismissLyricsOffset = {},
                            windowWidth = windowWidth,
                            windowHeight = windowHeight,
                            playerPanelRequest = playerPanelRequest,
                            playerHazeState = DesktopPlayerHaze,
                            playerQueueToggle = playerQueueToggle,
                            playerQueueShowing = playerQueueShowing,
                            playerMenuAnchor = playerMenuAnchor,
                            playerTranslateToggle = playerTranslateToggle,
                            playerShowingTranslation = playerShowingTranslation,
                        )
                        // The sheet's own origin in the window, so the menu below can be
                        // placed on the "…" button the player reports in window terms.
                        val sheetOrigin = remember { mutableStateOf(Offset.Zero) }
                        Spacer(
                            Modifier
                                .matchParentSize()
                                .onGloballyPositioned { sheetOrigin.value = it.positionInWindow() },
                        )
                        if (playerMenuOpen) {
                            // Hung off the "…" itself, wherever the layout put it. Read in
                            // the offset block, so the sheet moving relays this out and
                            // recomposes nothing.
                            val anchorSize = playerMenuAnchor.value?.let { anchor ->
                                with(LocalDensity.current) { DpSize(anchor.width.toDp(), anchor.height.toDp()) }
                            } ?: DpSize(34.dp, 34.dp)
                            Box(
                                Modifier
                                    .offset {
                                        val anchor = playerMenuAnchor.value
                                            ?: return@offset IntOffset(
                                                (windowWidth.roundToPx() - 34.dp.roundToPx()) / 2,
                                                (windowHeight.roundToPx() - 34.dp.roundToPx()) / 2,
                                            )
                                        IntOffset(
                                            (anchor.left - sheetOrigin.value.x).roundToInt(),
                                            (anchor.top - sheetOrigin.value.y).roundToInt(),
                                        )
                                    }
                                    .size(anchorSize),
                            ) {
                                DesktopSongMenuFor(
                                    song = playerSong,
                                    liked = current.videoId in likedIds,
                                    actions = playerSongActions(current),
                                    onToggleLike = { toggleLike(current) },
                                    onRevertToOriginal = {
                                        DesktopOriginalVersion.pin(current.videoId)
                                        playbackEngine.reloadCurrent()
                                    }.takeIf {
                                        playback.streamSourceId != null &&
                                            playback.streamSourceId != "youtube" &&
                                            DesktopMusicSources.hasYouTubeOriginal(current) &&
                                            !DesktopOriginalVersion.isPinned(current.videoId)
                                    },
                                    onUpgradeQuality = {
                                        DesktopOriginalVersion.clear(current.videoId)
                                        playbackEngine.reloadCurrent(forceSourceRefresh = true)
                                    }.takeIf { DesktopOriginalVersion.isPinned(current.videoId) },
                                    onAudioOutput = {
                                        playerMenuOpen = false
                                        playerPanelRequest.value = PlayerPanel.OUTPUT
                                    },
                                    onConnect = {
                                        playerMenuOpen = false
                                        playerPanelRequest.value = PlayerPanel.CONNECT
                                    },
                                    autoplayEnabled = autoplay,
                                    onToggleAutoplay = {
                                        autoplay = !autoplay
                                        persistence.saveBoolean("autoplay", autoplay)
                                    },
                                    onSwitchLyricsQueue = {
                                        playerMenuOpen = false
                                        playerQueueToggle.value = true
                                    },
                                    queueShowing = playerQueueShowing.value,
                                    onTranslate = {
                                        playerMenuOpen = false
                                        playerTranslateToggle.value = true
                                    },
                                    showingTranslation = playerShowingTranslation.value,
                                    translateEnabled = !sharedLyrics.isNullOrEmpty(),
                                    lyricsProviders = menuLyricsProviders,
                                    onSelectLyricsProvider = { label -> lyricsOnly = label },
                                    onSearchLyrics = { title, artist -> searchLyrics(title, artist) },
                                    lyricsOffsetMs = lyricsOffsetMs,
                                    onSetLyricsOffset = { DesktopPlayerSettings.setLyricsOffsetMs(it) },
                                    onDismiss = { playerMenuOpen = false },
                                )
                            }
                        }
                        val message by DesktopPlayerHost.messages.collectAsState()
                        LaunchedEffect(message) {
                            if (message != null) {
                                delay(2_500)
                                DesktopPlayerHost.messages.value = null
                            }
                        }
                        message?.let { text ->
                            Text(
                                text = text,
                                color = Color.White,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(bottom = 36.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(Color.Black.copy(alpha = 0.72f))
                                    .padding(horizontal = 18.dp, vertical = 10.dp),
                            )
                        }
                    }
                    if (overlays.accounts) {
                        DesktopAccountSelector(
                            accounts = accounts,
                            activeAccountId = activeAccountId,
                            activeProfileId = activeProfileId,
                            busy = signInBusy != null,
                            onSelect = { account, profile ->
                                DesktopAccounts.select(account.accountId, profile.profileId)
                                activeAccountId = account.accountId
                                activeProfileId = profile.profileId
                            },
                            onAddAccount = { overlays.accounts = false; overlays.signIn = true },
                            onRemoveAccount = { account ->
                                // Signing out clears the window's Google login, so the removed account is
                                // not detected again on the next sign-in.
                                DesktopWebCookies.reset()
                                scope.launch {
                                    accounts = withContext(Dispatchers.IO) {
                                        DesktopAccounts.remove(account.accountId)
                                        DesktopAccounts.accounts()
                                    }
                                    activeAccountId = DesktopAccounts.activeAccountId()
                                    activeProfileId = DesktopAccounts.activeProfileId()
                                }
                            },
                            onOpenSettings = { overlays.accounts = false; openSettings() },
                            onDismiss = { overlays.accounts = false },
                        )
                    }

                    if (spotifyImportOpen) {
                        DesktopSpotifyImportDialog(
                            signedIn = youtubeSignedIn,
                            onImported = ::importSpotifyPlaylist,
                            onDismiss = { spotifyImportOpen = false },
                        )
                    }

                    if (showWebDavDialog) {
                        DesktopWebDavDialog(
                            onDismiss = { showWebDavDialog = false },
                            onSaved = { showWebDavDialog = false },
                        )
                    }

                    if (showSmbDialog) {
                        DesktopSmbDialog(
                            onDismiss = { showSmbDialog = false },
                            onSaved = { showSmbDialog = false },
                        )
                    }

                    if (overlays.signIn) {
                        DesktopSignInDialog(
                            busy = signInBusy,
                            error = signInError,
                            webSignIn = DesktopWebSignIn.available,
                            onWebSignIn = {
                                webSignInJob?.cancel()
                                webSignInJob = scope.launch {
                                    signInError = null
                                    signInBusy = WEB_SIGN_IN
                                    try {
                                        val cookie = DesktopWebSignIn.captureYouTube()
                                        signIn(cookie, WEB_SIGN_IN)
                                    } catch (cancelled: kotlinx.coroutines.CancellationException) {
                                        throw cancelled
                                    } catch (failure: Exception) {
                                        DesktopTrackLog.log("sign-in: YouTube Music failed: ${failure.message}")
                                        signInError = failure.message ?: "Could not complete the sign-in."
                                    } finally {
                                        signInBusy = null
                                        webSignInJob = null
                                    }
                                }
                            },
                            onImport = { profile ->
                                scope.launch {
                                    when (val found = withContext(Dispatchers.IO) { DesktopBrowserCookies.read(profile) }) {
                                        is DesktopBrowserCookies.Result.Session ->
                            signIn(found.cookie, profile.label, profile.database.toString())
                                        DesktopBrowserCookies.Result.SignedOut ->
                                            signInError = "${profile.label} is not signed in."
                                        is DesktopBrowserCookies.Result.Unavailable ->
                                            signInError = "${profile.label}: ${found.reason}."
                                    }
                                }
                            },
                            onPaste = { pasted ->
                                scope.launch {
                                    if (!DesktopBrowserCookies.hasSigningSecret(pasted)) {
                                        signInError = "That cookie has no signing secret in it — copy the whole header."
                                    } else {
                                        signIn(pasted, "the cookie you pasted")
                                    }
                                }
                            },
                            onDismiss = {
                                webSignInJob?.cancel()
                                overlays.signIn = false
                                signInError = null
                            },
                        )
                    }
                    if (overlays.playlistDialog || playlistTarget != null) {
                        DesktopPlaylistDialog(
                            song = playlistTarget,
                            choices = playlistChoices,
                            signedIn = youtubeSignedIn,
                            canUseAccount = playlistTarget
                                ?.let { DesktopSearchClient.isVideoId(it.videoId) } ?: true,
                            busy = playlistBusy,
                            error = playlistError,
                            holding = playlistHolding,
                            onFile = ::fileToPlaylists,
                            onCreate = ::createPlaylist,
                            onDismiss = ::closePlaylistDialogs,
                        )
                    }
                    if (overlays.rename) {
                        DesktopRenamePlaylistDialog(
                            current = openedCollection?.title.orEmpty(),
                            busy = playlistBusy,
                            error = playlistError,
                            onRename = ::renameOpenPlaylist,
                            onDismiss = ::closePlaylistDialogs,
                        )
                    }
                    if (overlays.delete) {
                        DesktopDeletePlaylistDialog(
                            title = openedCollection?.title.orEmpty(),
                            busy = playlistBusy,
                            error = playlistError,
                            onDelete = ::deleteOpenPlaylist,
                            onDismiss = ::closePlaylistDialogs,
                        )
                    }
                    val reorderCollection = openedCollection?.takeIf { overlays.reorder }
                    if (reorderCollection != null) {
                        val localForReorder = playlists.firstOrNull { it.id == reorderCollection.browseId }
                        DesktopReorderPlaylistDialog(
                            browseId = reorderCollection.browseId,
                            localSongs = localForReorder?.songs,
                            busy = playlistBusy,
                            error = playlistError,
                            onSave = ::reorderOpenPlaylist,
                            onDismiss = ::closePlaylistDialogs,
                            songContextMenu = { song, onDismiss ->
                                DesktopSongMenuFor(
                                    song = song,
                                    liked = song.videoId in likedIds,
                                    actions = songActionsFor(song),
                                    onToggleLike = { toggleLike(song) },
                                    onRevertToOriginal = null,
                                    onUpgradeQuality = null,
                                    onDismiss = onDismiss,
                                )
                            },
                        )
                    }
                    exportState?.let { currentExport ->
                        DesktopExportPlaylistDialog(
                            title = openedCollection?.title.orEmpty(),
                            state = currentExport,
                            onDismiss = {
                                exportJob?.cancel()
                                exportJob = null
                                exportState = null
                            },
                        )
                    }
                    if (overlays.downloadManager) {
                        DesktopDownloadManagerDialog(onDismiss = { overlays.downloadManager = false })
                    }
                    if (overlays.lastfmLogin) {
                        DesktopLastfmLoginDialog(onDismiss = { overlays.lastfmLogin = false })
                    }
                    if (overlays.listenBrainzToken) {
                        DesktopListenBrainzTokenDialog(onDismiss = { overlays.listenBrainzToken = false })
                    }
                    if (overlays.discordToken) {
                        DesktopDiscordTokenDialog(onDismiss = { overlays.discordToken = false })
                    }
                    DesktopTelemetryDialogHost()
                    LaunchedEffect(Unit) { DesktopPresence.showNoticeIfNew() }
                    if (overlays.listenTogether) {
                        DesktopListenTogetherDialog(
                            autoplayEnabled = autoplay,
                            onDismiss = { overlays.listenTogether = false },
                        )
                    }
                    if (overlays.lyricsSources) {
                        DesktopLyricsSourcesModal(
                            order = lyricsOrder,
                            enabled = lyricsOn,
                            prioritizeSyllables = prioritizeSyllables,
                            onReorder = {
                                lyricsOrder = it
                                persistence.saveLyricsSourceOrder(it)
                            },
                            onToggle = { name ->
                                lyricsOn = if (name in lyricsOn) lyricsOn - name else lyricsOn + name
                                persistence.saveLyricsEnabledSources(lyricsOn)
                            },
                            onPrioritizeSyllables = {
                                prioritizeSyllables = it
                                persistence.saveBoolean(DesktopLyricsClient.KEY_PRIORITIZE_SYLLABLES, it)
                            },
                            onReset = {
                                lyricsOrder = DesktopLyricsClient.sources.map { it.name }
                                lyricsOn = lyricsOrder.toSet()
                                prioritizeSyllables = false
                                persistence.saveLyricsSourceOrder(lyricsOrder)
                                persistence.saveLyricsEnabledSources(lyricsOn)
                                persistence.saveBoolean(DesktopLyricsClient.KEY_PRIORITIZE_SYLLABLES, false)
                            },
                            onDismiss = { overlays.lyricsSources = false },
                        )
                    }
                    if (overlays.equalizerDialog) {
                        DesktopEqualizerDialog(onDismiss = { overlays.equalizerDialog = false })
                    }
                    if (overlays.audioOutput) {
                        DesktopAudioOutputDialog(onDismiss = { overlays.audioOutput = false })
                    }
                    if (overlays.pipeline) {
                        DesktopAudioPipelineDialog(
                            format = playback.streamFormat,
                            sourceName = playback.streamSourceId?.let { id ->
                                sourceConfigs.firstOrNull { it.id == id }?.displayName
                            },
                            pipeline = playbackEngine.pipeline(),
                            onDismiss = { overlays.pipeline = false },
                        )
                    }
                    if (overlays.keyboardShortcuts) {
                        DesktopShortcutsDialog(onDismiss = { overlays.keyboardShortcuts = false })
                    }
                },
            ) { contentPadding ->
                // Desktop pages start at the same top edge as Library. Only preserve space for the
                // floating player/navigation bar at the bottom in compact windows.
                val sharedPagePadding = PaddingValues(bottom = contentPadding.calculateBottomPadding())
                CompositionLocalProvider(
                    LocalPullToRefreshEnabled provides false,
                    LocalShelfRowChrome provides DesktopShelfRowChrome,
                ) {
                DesktopPointerMenuHost<Song>(
                    menu = { song, onDismiss ->
                        DesktopSongMenuFor(
                            song = song,
                            liked = song.videoId in likedIds,
                            actions = songActionsFor(song),
                            onToggleLike = { toggleLike(song) },
                            onRevertToOriginal = null,
                            onUpgradeQuality = null,
                            onDismiss = onDismiss,
                        )
                    },
                ) { openMenu ->
                pageMenu = openMenu
                CompositionLocalProvider(LocalDesktopContextMenu provides openMenu) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            awaitPointerEventScope {
                                while (true) {
                                    val event = awaitPointerEvent(PointerEventPass.Initial)
                                    if (event.type == PointerEventType.Press && event.buttons.isBackPressed) goBack()
                                }
                            }
                        },
                ) {
                    when {
                        // Settings and its pages stand in for the page, held to the width the
                        // Settings card had. Its prompts are still cards, over the page.
                        overlays.settingsPage != null -> Box(
                            Modifier.fillMaxSize(),
                        ) {
                            CompositionLocalProvider(LocalDesktopPanelIsPage provides true) {
                            when (overlays.settingsPage!!) {
                                DesktopSettingsPage.MAIN -> DesktopSettingsScreen(
                                    category = overlays.settingsCategory,
                                    onCategoryChange = { overlays.settingsCategory = it },
                                    query = settingsQuery,
                                    onQueryChange = { settingsQuery = it },
                                    listState = settingsListState,
                                    autoplay = autoplay,
                                    onAutoplayChange = ::setAutoplay,
                                    automix = automix,
                                    onAutomixChange = {
                                        automix = it
                                        persistence.saveBoolean("automix", it)
                                    },
                                    automixOnSkip = automixOnSkip,
                                    onAutomixOnSkipChange = {
                                        automixOnSkip = it
                                        persistence.saveBoolean("automix_on_skip", it)
                                    },
                                    automixSkipAlbums = automixSkipAlbums,
                                    onAutomixSkipAlbumsChange = {
                                        automixSkipAlbums = it
                                        persistence.saveBoolean("automix_skip_albums", it)
                                    },
                                    automixAnalyzeAlbums = automixAnalyzeAlbums,
                                    onAutomixAnalyzeAlbumsChange = {
                                        automixAnalyzeAlbums = it
                                        persistence.saveBoolean("automix_analyze_albums", it)
                                    },
                                    automixPerformance = automixPerformance,
                                    onAutomixPerformanceChange = {
                                        automixPerformance = it
                                        persistence.saveString("automix_performance", it.name)
                                    },
                                    automixPhraseBars = automixPhraseBars,
                                    onAutomixPhraseBarsChange = {
                                        automixPhraseBars = it
                                        persistence.saveString("automix_phrase_bars", it.toString())
                                    },
                                    shuffle = shuffle,
                                    onShuffleChange = ::setShuffle,
                                    repeatMode = repeatMode,
                                    onRepeatModeChange = {
                                        repeatMode = it
                                        persistence.saveString("repeat_mode", it.name)
                                    },
                                    playbackSpeed = playbackSpeed,
                                    onPlaybackSpeedChange = {
                                        playbackSpeed = it
                                        persistence.saveString("playback_speed", it.toString())
                                    },
                                    crossfadeSeconds = crossfadeSeconds,
                                    onCrossfadeSecondsChange = {
                                        crossfadeSeconds = it
                                        persistence.saveString("crossfade_seconds", it.toString())
                                    },
                                    animatedCanvas = animatedCanvas,
                                    showNerdStats = showNerdStats,
                                    fullBleedArtwork = fullBleedArtwork,
                                    onAnimatedCanvasChange = {
                                        animatedCanvas = it
                                        persistence.saveBoolean("animated_canvas", it)
                                    },
                                    spotifyCanvasReady = spotifyCanvasCookie.isNotBlank(),
                                    onOpenSpotifyCanvasSetup = { overlays.settingsPage = DesktopSettingsPage.SPOTIFY_CANVAS },
                                    dontRepeatSuggestions = dontRepeatSuggestions,
                                    onDontRepeatSuggestionsChange = {
                                        dontRepeatSuggestions = it
                                        persistence.saveBoolean(KEY_DONT_REPEAT_SUGGESTIONS, it)
                                    },
                                    onChooseLocalMusicFolder = { onChosen ->
                                        DesktopLocalMusic.chooseFolder()?.let { chosen ->
                                            DesktopLocalMusic.setFolder(chosen)
                                            onChosen()
                                            localMusicRevision++
                                        }
                                    },
                                    onLocalMusicFolderChanged = { localMusicRevision++ },
                                    filterNonMusicAudio = filterNonMusicAudio,
                                    onFilterNonMusicAudioChange = {
                                        filterNonMusicAudio = it
                                        persistence.saveBoolean(DesktopLocalMusic.KEY_FILTER_NON_MUSIC_AUDIO, it)
                                        // The scan's result changes with it, so it has to be taken again.
                                        localMusicRevision++
                                    },
                                    syncedLyrics = syncedLyrics,
                                    onSyncedLyricsChange = {
                                        syncedLyrics = it
                                        persistence.saveBoolean(DesktopLyricsClient.KEY_SYNCED_LYRICS, it)
                                    },
                                    lyricsBlur = lyricsBlur,
                                    onLyricsBlurChange = {
                                        lyricsBlur = it
                                        persistence.saveBoolean(DesktopLyricsClient.KEY_LYRICS_BLUR, it)
                                    },
                                    enabledLyricsSources = DesktopLyricsClient.enabledSources(lyricsOrder, lyricsOn),
                                    onOpenLyricsSources = { overlays.settingsPage = DesktopSettingsPage.LYRICS_SOURCES },
                                    onOpenTranslationLanguage = { overlays.settingsPage = DesktopSettingsPage.TRANSLATION_LANGUAGE },
                                    onOpenEqualizer = { overlays.settingsPage = DesktopSettingsPage.EQUALIZER },
                                    onOpenAudioOutput = { overlays.settingsPage = DesktopSettingsPage.AUDIO_OUTPUT },
                                    onOpenListenTogether = { overlays.settingsPage = DesktopSettingsPage.LISTEN_TOGETHER },
                                    onShowNerdStatsChange = {
                                        showNerdStats = it
                                        persistence.saveBoolean("show_nerd_stats", it)
                                    },
                                    onFullBleedArtworkChange = {
                                        fullBleedArtwork = it
                                        persistence.saveBoolean("full_bleed_artwork", it)
                                    },
                                    legacyMeshGradient = legacyMeshGradient,
                                    onLegacyMeshGradientChange = {
                                        legacyMeshGradient = it
                                        persistence.saveBoolean("legacy_mesh_gradient", it)
                                    },
                                    spatialAudio = spatialAudio,
                                    onSpatialAudioChange = {
                                        spatialAudio = it
                                        persistence.saveBoolean("spatial_audio", it)
                                    },
                                    dolbyAtmos = dolbyAtmos,
                                    onDolbyAtmosChange = {
                                        dolbyAtmos = it
                                        DesktopAddonSettings.dolbyAtmosEnabled = it
                                        persistence.saveBoolean("dolby_atmos", it)
                                        DesktopAddonSource.clearCompletedTrackCalls()
                                    },
                                    skipSilence = skipSilence,
                                    onSkipSilenceChange = {
                                        skipSilence = it
                                        persistence.saveBoolean("skip_silence", it)
                                    },
                                    outputPrecision = outputPrecision,
                                    onOutputPrecisionChange = {
                                        outputPrecision = it
                                        persistence.saveString("output_precision", it)
                                    },
                                    outputSummary = playbackEngine.outputSummary(),
                                    trayIconEnabled = trayIconEnabled,
                                    closeToTray = closeToTray,
                                    onCloseToTrayChange = {
                                        closeToTray = it
                                        persistence.saveBoolean("close_to_tray", it)
                                    },
                                    onTrayIconChange = {
                                        trayIconEnabled = it
                                        persistence.saveBoolean("tray_icon", it)
                                    },
                                    downloadQuality = downloadQuality,
                                    onDownloadQualityChange = {
                                        downloadQuality = it
                                        persistence.saveString("download_quality", it)
                                    },
                                    audioQuality = audioQuality,
                                    onAudioQualityChange = {
                                        audioQuality = it
                                        persistence.saveAudioQuality(it)
                                    },
                                    sleepAfterTrack = sleepAfterTrack,
                                    sleepRemainingMs = sleepRemainingMs,
                                    onSleepTimerCycle = ::cycleSleepTimer,
                                    offlineMode = offlineMode,
                                    onOfflineModeChange = {
                                        offlineMode = it
                                        persistence.saveOfflineMode(it)
                                    },
                                    sourceConfigs = sourceConfigs,
                                    sourceStatus = sourceStatus,
                                    onSourceEnabledChange = { config, enabled ->
                                        val next = sourceConfigs.map {
                                            if (it.id == config.id && it.kind != DesktopSourceKind.YOUTUBE) {
                                                it.copy(enabled = enabled)
                                            } else {
                                                it
                                            }
                                        }
                                        persistence.saveSourceConfigs(next)
                                        sourceConfigs = persistence.sourceConfigs()
                                        DesktopModuleSource.reload()
                                    },
                                    onSaveSource = { saved ->
                                        // Replaced by id, so any number of addons can be configured.
                                        val without = sourceConfigs.filterNot {
                                            it.id == saved.id ||
                                                (saved.kind == DesktopSourceKind.CUSTOM_MODULE &&
                                                    it.kind == DesktopSourceKind.CUSTOM_MODULE)
                                        }
                                        persistence.saveSourceConfigs((without + saved).inSourceOrder())
                                        sourceConfigs = persistence.sourceConfigs()
                                        // Whatever was held for this entry describes a server that may no
                                        // longer be the one selected.
                                        DesktopAddonSource.forget(saved.id)
                                        DesktopModuleSource.reload()
                                    },
                                    onRemoveSource = { config ->
                                        if (config.isUserAdded) {
                                            persistence.saveSourceConfigs(sourceConfigs.filterNot { it.id == config.id })
                                            sourceConfigs = persistence.sourceConfigs()
                                            DesktopAddonSource.forget(config.id)
                                            DesktopModuleSource.reload()
                                        }
                                    },
                                    onMoveSource = { config, delta ->
                                        val next = moveUserSource(sourceConfigs, config.id, delta)
                                        persistence.saveSourceConfigs(next)
                                        sourceConfigs = persistence.sourceConfigs()
                                    },
                                    onTestSource = { candidate ->
                                        sourceStatus = sourceStatus + (candidate.id to "Checking source…")
                                        scope.launch {
                                            val health = if (candidate.kind == DesktopSourceKind.ADDON) {
                                                DesktopAddonSource.health(candidate)
                                            } else {
                                                DesktopModuleSource.health(candidate)
                                            }
                                            health.fold(
                                                onSuccess = { sourceStatus = sourceStatus + (candidate.id to it) },
                                                onFailure = {
                                                    sourceStatus = sourceStatus +
                                                        (candidate.id to (it.message ?: "Source unavailable"))
                                                },
                                            )
                                        }
                                    },
                                    onOpenIntegrations = { overlays.settingsPage = DesktopSettingsPage.INTEGRATIONS },
                                    onOpenLicenses = { overlays.settingsPage = DesktopSettingsPage.LICENSES },
                                    onOpenColorThemes = { overlays.settingsPage = DesktopSettingsPage.COLOR_THEMES },
                                    onOpenReplay = {
                                        overlays.replay = true
                                        overlays.settingsPage = null
                                        overlays.settingsCategory = null
                                    },
                                    onConfigureWebDav = { showWebDavDialog = true },
                                    onConfigureSmb = { showSmbDialog = true },
                                    onOpenFeedback = { overlays.settingsPage = DesktopSettingsPage.FEEDBACK },
                                    onOpenKeyboardShortcuts = { overlays.keyboardShortcuts = true },
                                )
                                DesktopSettingsPage.EQUALIZER -> DesktopEqualizerDialog(onDismiss = ::goBack)
                                DesktopSettingsPage.AUDIO_OUTPUT -> DesktopAudioOutputDialog(onDismiss = ::goBack)
                                DesktopSettingsPage.LISTEN_TOGETHER -> DesktopListenTogetherDialog(
                                    autoplayEnabled = autoplay,
                                    onDismiss = ::goBack,
                                )
                                DesktopSettingsPage.LYRICS_SOURCES -> DesktopLyricsSourcesDialog(
                                    order = lyricsOrder,
                                    enabled = lyricsOn,
                                    prioritizeSyllables = prioritizeSyllables,
                                    onReorder = {
                                        lyricsOrder = it
                                        persistence.saveLyricsSourceOrder(it)
                                    },
                                    onToggle = { name ->
                                        lyricsOn = if (name in lyricsOn) lyricsOn - name else lyricsOn + name
                                        persistence.saveLyricsEnabledSources(lyricsOn)
                                    },
                                    onPrioritizeSyllables = {
                                        prioritizeSyllables = it
                                        persistence.saveBoolean(DesktopLyricsClient.KEY_PRIORITIZE_SYLLABLES, it)
                                    },
                                    onReset = {
                                        lyricsOrder = DesktopLyricsClient.sources.map { it.name }
                                        lyricsOn = lyricsOrder.toSet()
                                        prioritizeSyllables = false
                                        persistence.saveLyricsSourceOrder(lyricsOrder)
                                        persistence.saveLyricsEnabledSources(lyricsOn)
                                        persistence.saveBoolean(DesktopLyricsClient.KEY_PRIORITIZE_SYLLABLES, false)
                                    },
                                    onDismiss = ::goBack,
                                )
                                DesktopSettingsPage.TRANSLATION_LANGUAGE -> DesktopTranslationLanguageDialog(onDismiss = ::goBack)
                                DesktopSettingsPage.SPOTIFY_CANVAS -> DesktopSpotifyCanvasDialog(
                                    onDismiss = ::goBack,
                                    onSaved = { spotifyCanvasCookie = it },
                                )
                                DesktopSettingsPage.INTEGRATIONS -> DesktopIntegrationsDialog(
                                    song = playback.song,
                                    spotify = DesktopSpotifyConnection(
                                        connected = spotifyCanvasCookie.isNotBlank(),
                                        canSignIn = DesktopWebSignIn.available,
                                        signingIn = spotifySignInJob != null,
                                        error = spotifySignInError,
                                        onSignIn = ::signInToSpotify,
                                        onPasteCookie = { overlays.settingsPage = DesktopSettingsPage.SPOTIFY_CANVAS },
                                        onDisconnect = {
                                            DesktopSpotifyToken.setCookie("")
                                            DesktopSpotifyCache.clearPlaylists()
                                            spotifyCanvasCookie = ""
                                        },
                                    ),
                                    onOpenLastfm = { overlays.lastfmLogin = true },
                                    onOpenListenBrainz = { overlays.listenBrainzToken = true },
                                    onOpenDiscordToken = { overlays.discordToken = true },
                                    onDismiss = ::goBack,
                                )
                                DesktopSettingsPage.LICENSES -> DesktopLicensesPage(onDismiss = ::goBack)
                                DesktopSettingsPage.FEEDBACK -> DesktopFeedbackPanel(onDismiss = ::goBack)
                                DesktopSettingsPage.COLOR_THEMES -> DesktopColorThemesPage(
                                    onEdit = { id, asCopy ->
                                        DesktopThemeEditorRequest.open(id, asCopy)
                                        overlays.settingsPage = DesktopSettingsPage.COLOR_THEME_EDITOR
                                    },
                                    onDismiss = ::goBack,
                                )
                                DesktopSettingsPage.COLOR_THEME_EDITOR -> DesktopColorThemeEditorPage(onDone = ::goBack)
                            }
                            }
                        }
                        overlays.replay -> DesktopReplayPage(
                            summary = replaySummary,
                            period = replayPeriod,
                            holder = replayHolder,
                            onPeriodChange = { replayPeriod = it },
                            onPlaySong = { playSong(it) },
                            onOpenArtist = ::openArtistByName,
                            contentPadding = contentPadding,
                        )
                        openedArtist != null -> DesktopArtistPage(
                            browseId = openedArtist!!.browseId,
                            state = artistState,
                            fallbackName = openedArtist!!.name,
                            onBack = ::goBack,
                            onRetry = {
                                artistState = UiState.Loading
                                artistReloads++
                            },
                            onPlaySongs = { songs, index ->
                                playSongs(songs, index, openedArtist?.let { artistSource(it) })
                            },
                            onShuffle = { songs ->
                                playSongs(songs, 0, openedArtist?.let { artistSource(it) })
                            },
                            onOpenMenu = { song -> openMenu(song) },
                            onShelfItemClick = ::openShelfItem,
                            // A channel subscription is the account's, so a guest is never shown
                            // the button.
                            onToggleSubscription = if (youtubeSignedIn) ::toggleSubscription else null,
                            contentPadding = contentPadding,
                        )
                        openedCollection?.loading == true -> DesktopPageScaffold(contentPadding) {
                            Box(Modifier.fillMaxSize()) {
                                val error = collectionError
                                if (error != null) {
                                    DesktopErrorPage(error) { collectionReloads++ }
                                } else {
                                    val title = openedCollection?.title.orEmpty()
                                    DesktopLoadingPage(if (title.isBlank()) "Loading…" else "Loading $title…")
                                }
                            }
                        }
                        openedCollection != null -> {
                            val collection = openedCollection!!
                            val isLocalPlaylist = playlists.any { it.id == collection.browseId }
                            val isSpotifyPlaylist = collection.browseId.startsWith(SPOTIFY_PAGE_PREFIX)
                            val canEditPlaylist = collection.owned == true || isLocalPlaylist
                            val pinnedIds by DesktopAppUiHost.pinnedPlaylists.collectAsState()
                            val pinKey = if (isLocalPlaylist) LOCAL_PLAYLIST_PREFIX + collection.browseId else collection.browseId
                            DesktopCollectionPage(
                                collection = collection,
                                onBack = ::goBack,
                                loadingMore = collectionLoadingMore,
                                onLoadMore = ::loadMoreCollectionSongs,
                                onRename = { overlays.rename = true }.takeIf { canEditPlaylist },
                                // As on the phone, the credit opens whoever the first row names — an
                                // album's artist, or the person behind a playlist that is not the
                                // account's own.
                                onOpenCredit = collection
                                    .takeIf {
                                        it.type == BrowseType.ALBUM ||
                                            (it.type == BrowseType.PLAYLIST && !canEditPlaylist && !isLocalPlaylist && !isSpotifyPlaylist)
                                    }
                                    ?.let { album ->
                                        val id = album.songs.firstNotNullOfOrNull { it.artistId }
                                        val name = album.songs.firstOrNull()?.artist
                                        if (id != null && !name.isNullOrBlank()) ({ openArtist(id, name) }) else null
                                    },
                                onShare = collection
                                    .takeIf { !isLocalPlaylist && !isSpotifyPlaylist && (it.type == BrowseType.ALBUM || it.type == BrowseType.PLAYLIST) }
                                    ?.let { { shareCollection(it) } },
                                onDelete = { overlays.delete = true }.takeIf { canEditPlaylist },
                                onReorder = { overlays.reorder = true }.takeIf {
                                    canEditPlaylist && collection.type == BrowseType.PLAYLIST
                                },
                                onRemoveFromPlaylist = ::removeFromOpenPlaylist
                                    .takeIf { canEditPlaylist },
                                isPinned = pinKey in pinnedIds,
                                onTogglePin = {
                                    if (!DesktopAppUiHost.togglePinnedPlaylist(pinKey)) {
                                        DesktopPlayerHost.showMessage("You can pin up to ${DesktopAppUiHost.MAX_PINNED_PLAYLISTS} playlists")
                                    }
                                }.takeIf { collection.type == BrowseType.PLAYLIST },
                                onExportToYouTube = ::exportOpenPlaylist.takeIf {
                                    youtubeSignedIn && (isLocalPlaylist || isSpotifyPlaylist) && collection.songs.isNotEmpty()
                                },
                                likedIds = likedIds,
                                onPlaySongs = { songs, index ->
                                    playSongs(songs, index, openedCollection?.let { collectionSource(it) })
                                },
                                onShuffle = { songs ->
                                    playSongs(RecentlyHeard.view().shuffled(songs) { it }, 0, openedCollection?.let { collectionSource(it) })
                                },
                                onDownloadAll = ::downloadAll,
                                animatedCanvas = animatedCanvas,
                                onToggleLike = { song ->
                                    toggleLike(song)
                                },
                                onAddToPlaylist = { playlistTarget = it },
                                onDownload = ::downloadSong,
                                downloadedIds = downloads.map(Song::videoId).toSet(),
                                downloadInProgress = downloadInProgress,
                                onShelfItemClick = ::openShelfItem,
                                contentPadding = contentPadding,
                            )
                        }
                        destination == DesktopDestination.LISTEN_NOW -> HomeScreen(
                            state = homeState,
                            listState = homeListState,
                            onItemClick = { item, shelfTitle -> openShelfItem(item, shelfTitle, shelfOf(item, homeState)) },
                            onRetry = ::loadHome,
                            refreshing = false,
                            onRefresh = ::loadHome,
                            pullState = rememberPullToRefreshState(),
                            contentPadding = sharedPagePadding,
                            title = "Home",
                            signedIn = youtubeSignedIn,
                            onSignIn = { overlays.accounts = true },
                            onItemLongPress = { item -> if (item.videoId != null) openMenu(item.toSong()) },
                            onLoadMore = ::loadMoreHome,
                            loadingMore = homeLoadingMore,
                            recentlyPlayedLoading = homeRecentsLoading,
                            leadHero = false,
                            topPicks = null,
                            topPicksLoading = false,
                            listenerName = activeAccount?.profiles?.firstOrNull { it.profileId == activeProfileId }?.name?.takeIf(String::isNotBlank)
                                ?: activeAccount?.name?.takeIf(String::isNotBlank),
                            onTopPickClick = null,
                            onTopPickLongPress = null,
                            onMoodClick = null,
                            onMoodsShowAll = { selectDestination(DesktopDestination.EXPLORE) },
                            artworkMotion = animatedCanvas,
                            onOpenDownloads = { selectDestination(DesktopDestination.DOWNLOADS) },
                            personalShelves = personalShelves,
                        )
                        destination == DesktopDestination.EXPLORE && selectedMoodGenre != null -> Column(Modifier.fillMaxSize()) {
                            MoodGenrePlaylistsScreen(
                                title = selectedMoodGenre!!.title,
                                state = moodGenreShelves,
                                listState = moodGenreListState,
                                onItemClick = { item -> openShelfItem(item, selectedMoodGenre?.title, shelfOf(item, moodGenreShelves)) },
                                onRetry = {
                                    moodGenreShelves = UiState.Loading
                                    moodGenreReloads++
                                },
                                contentPadding = PaddingValues(bottom = sharedPagePadding.calculateBottomPadding()),
                                modifier = Modifier.weight(1f),
                            )
                        }
                        destination == DesktopDestination.EXPLORE -> HomeScreen(
                            state = newShelvesState,
                            listState = exploreListState,
                            onItemClick = { item, shelfTitle -> openShelfItem(item, shelfTitle, shelfOf(item, newShelvesState)) },
                            onRetry = { exploreReloads++ },
                            refreshing = false,
                            onRefresh = { exploreReloads++ },
                            pullState = rememberPullToRefreshState(),
                            contentPadding = sharedPagePadding,
                            title = "New",
                            signedIn = true,
                            onSignIn = null,
                            onItemLongPress = { item -> if (item.videoId != null) openMenu(item.toSong()) },
                            onLoadMore = null,
                            loadingMore = false,
                            recentlyPlayedLoading = false,
                            leadHero = false,
                            topPicks = null,
                            topPicksLoading = false,
                            listenerName = null,
                            onTopPickClick = null,
                            onTopPickLongPress = null,
                            onMoodClick = null,
                            onMoodsShowAll = {},
                            artworkMotion = animatedCanvas,
                            onOpenDownloads = null,
                            personalShelves = emptyList(),
                        )
                        destination == DesktopDestination.SEARCH -> SearchScreen(
                            query = query,
                            onQueryChange = ::editQuery,
                            filter = searchFilter,
                            // The playing row's indicator, as the phone passes it: the engine's
                            // live state, not the selection a track change publishes behind it.
                            currentSong = playback.song,
                            isPlaying = playback.isPlaying,
                            onFilterChange = {
                                searchFilter = it
                                if (query.isNotBlank()) search()
                            },
                            results = when {
                                searchLoading -> UiState.Loading
                                searchError != null -> UiState.Error(searchError!!)
                                searchCommitted -> UiState.Success(searchRows)
                                else -> null
                            },
                            loadingMore = false,
                            onLoadMore = {},
                            listState = searchListState,
                            scrollResetTrigger = searchScrollReset,
                            focusRequested = searchFocusRequested,
                            onFocusHandled = { searchFocusRequested = false },
                            onSongClick = { songs, index ->
                                searchTouched = true
                                songs.getOrNull(index)?.let { song ->
                                    recordSongSearch(song)
                                    playSong(song, source = DesktopQueueSource(DesktopStrings["search", "Search"], PlaybackSourceType.SEARCH))
                                }
                            },
                            onSongLongPress = { song ->
                                searchTouched = true
                                openMenu(song)
                            },
                            onSongSwipe = { song ->
                                searchTouched = true
                                if (DesktopAppUiHost.swipeToPlayNext.value) playNext(song) else addToQueue(song)
                            },
                            onTopResultPlay = { song ->
                                searchTouched = true
                                recordSongSearch(song)
                                playSong(song, source = DesktopQueueSource(DesktopStrings["search", "Search"], PlaybackSourceType.SEARCH))
                            },
                            onBrowseClick = { item ->
                                searchTouched = true
                                recordBrowseSearch(item)
                                openBrowseItem(item)
                            },
                            history = searchHistory,
                            // The typed text leads the list, put there by the keystroke rather than
                            // taken from the response — the page drops it, as the phone's does.
                            suggestions = if (searchTyping && query.isNotBlank()) {
                                listOf(query) +
                                    searchSuggestions.filterNot { it.equals(query, ignoreCase = true) }
                            } else {
                                emptyList()
                            },
                            typeaheadResults = if (searchTyping && query.isNotBlank()) searchTypeahead else emptyList(),
                            onSubmit = ::search,
                            onSuggestionClick = ::runSearch,
                            onHistoryClick = { entity ->
                                // Going back to a recent does not record it again, as on the phone.
                                when (entity.entityType) {
                                    EntityType.TRACK -> playSong(
                                        Song(
                                            videoId = entity.id,
                                            title = entity.title,
                                            artist = entity.subtitle,
                                            thumbnailUrl = entity.artworkUrl,
                                        ),
                                        source = DesktopQueueSource(entity.title, PlaybackSourceType.SEARCH),
                                    )
                                    EntityType.ARTIST -> openArtist(entity.id, entity.title)
                                    EntityType.ALBUM, EntityType.PLAYLIST -> openBrowseItem(
                                        BrowseItem(
                                            browseId = entity.id,
                                            title = entity.title,
                                            subtitle = entity.subtitle,
                                            thumbnailUrl = entity.artworkUrl,
                                            type = if (entity.entityType == EntityType.ALBUM) BrowseType.ALBUM else BrowseType.PLAYLIST,
                                        ),
                                    )
                                    EntityType.OTHER -> Unit
                                }
                            },
                            onHistoryRemove = DesktopSearchHistory::remove,
                            onHistoryClear = DesktopSearchHistory::clear,
                            onTypeaheadLongPress = ::openMenu,
                            contentPadding = sharedPagePadding,
                            topPadding = 16.dp,
                            showField = true,
                        )
                        destination == DesktopDestination.LIBRARY && libraryShowAll != null -> Column(Modifier.fillMaxSize()) {
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(
                                        start = PAGE_GUTTER,
                                        end = PAGE_GUTTER,
                                        top = 32.dp,
                                        bottom = 14.dp,
                                    ),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (navHistory.isNotEmpty()) {
                                        DesktopBackButton(onClick = ::goBack)
                                        Spacer(Modifier.width(14.dp))
                                    }
                                    Text(
                                        text = libraryShowAll!!.title,
                                        fontSize = 34.sp,
                                        lineHeight = 40.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Ink,
                                    )
                                }
                                DesktopLibrarySortMenu()
                            }
                            spotifyLibraryStatus?.takeIf { libraryShowAll?.title == SPOTIFY_SHELF }?.let { status ->
                                Text(
                                    status,
                                    color = DesktopSecondary,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.padding(horizontal = PAGE_GUTTER, vertical = 12.dp),
                                )
                            }
                            LibraryGridPage(
                                shelf = libraryShowAll!!,
                                gridState = libraryGridState,
                                onItemClick = ::openLibraryItem,
                                onItemLongPress = { item -> if (item.videoId != null) openMenu(item.toSong()) },
                                contentPadding = PaddingValues(bottom = sharedPagePadding.calculateBottomPadding()),
                                modifier = Modifier.weight(1f),
                                onNewPlaylist = { overlays.playlistDialog = true }
                                    .takeIf { libraryShowAll?.title == PLAYLISTS_SHELF },
                            )
                        }
                        destination == DesktopDestination.LIBRARY -> LibraryScreen(
                            signedIn = youtubeSignedIn,
                            state = libraryState,
                            listState = libraryListState,
                            onShelfItemClick = ::openLibraryItem,
                            onShelfItemLongPress = { item -> if (item.videoId != null) openMenu(item.toSong()) },
                            onNewPlaylist = { overlays.playlistDialog = true },
                            onImportSpotifyPlaylist = { spotifyImportOpen = true },
                            onShowAll = { shelf -> libraryShowAll = shelf },
                            replay = {
                                // The phone's wallet of Replay cards, or nothing until there is
                                // listening to deal them from.
                                val cards = remember(replaySummary) { replaySummary.heroCards() }
                                if (!replaySummary.isEmpty && cards.isNotEmpty()) {
                                    ShelfRow(
                                        modifier = Modifier.padding(vertical = 6.dp),
                                        contentPadding = PaddingValues(horizontal = PAGE_GUTTER),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        items(cards, key = { it.label }) { card ->
                                            ReplayCreditCard(
                                                label = card.label,
                                                value = card.value,
                                                detail = card.detail,
                                                artworkUrl = card.artworkUrl,
                                                holder = replayHolder,
                                                memberSince = replaySummary.memberSince(),
                                                onClick = { overlays.replay = true },
                                                modifier = Modifier.width(300.dp),
                                            )
                                        }
                                    }
                                }
                            },
                            onSignIn = { overlays.accounts = true },
                            onRetry = ::reloadLibrary,
                            refreshing = false,
                            onRefresh = ::reloadLibrary,
                            pullState = rememberPullToRefreshState(),
                            contentPadding = sharedPagePadding,
                            links = libraryLinks,
                            deviceItems = libraryDeviceItems,
                            showTitle = true,
                        )
                        destination == DesktopDestination.HISTORY -> DesktopHistoryPage(
                            // The account's history when there is one, and what
                            // this computer played when there is not.
                            history = remoteHistory.ifEmpty { history },
                            onSongClick = { playSong(it, source = DesktopQueueSource(DesktopStrings["history", "History"], PlaybackSourceType.HISTORY)) },
                            onDownload = ::downloadSong,
                            onAddToPlaylist = { playlistTarget = it },
                            downloadedIds = downloads.map(Song::videoId).toSet(),
                            downloadInProgress = downloadInProgress,
                            contentPadding = contentPadding,
                            menu = { song -> songMenu(song) },
                        )
                        destination == DesktopDestination.DOWNLOADS -> Box(Modifier.fillMaxSize()) {
                            DesktopDownloadsPage(
                                downloads = downloads,
                                onSongClick = { playSong(it, source = DesktopQueueSource(DesktopStrings["downloads", "Downloads"], PlaybackSourceType.BROWSE)) },
                                contentPadding = contentPadding,
                                menu = { song -> songMenu(song) },
                            )
                            // Only while there is a queue to look at.
                            if (downloadInProgress.isNotEmpty()) {
                                DesktopActionButton(
                                    "Queue · ${downloadInProgress.size}",
                                    BitChordIcons.Download,
                                    onClick = { overlays.downloadManager = true },
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(end = 28.dp, bottom = 28.dp + contentPadding.calculateBottomPadding()),
                                )
                            }
                        }
                        destination == DesktopDestination.LOCAL_MUSIC -> DesktopLocalMusicPage(
                            songs = localSongs,
                            onSongClick = { playSong(it, source = DesktopQueueSource(DesktopStrings["local_music", "Local Music"], PlaybackSourceType.BROWSE)) },
                            contentPadding = contentPadding,
                            menu = { song -> songMenu(song) },
                        )
                        destination == DesktopDestination.WEBDAV -> {
                            val webdavSongs by produceState<List<Song>>(emptyList()) {
                                value = DesktopWebDav.getSongs()
                            }
                            DesktopLocalMusicPage(
                                songs = webdavSongs,
                                onSongClick = { playSong(it, source = DesktopQueueSource("WebDAV", PlaybackSourceType.BROWSE)) },
                                contentPadding = contentPadding,
                                title = "WebDAV",
                                subtitle = DesktopStrings["d_webdav_folder", "Remote WebDAV music folder"],
                                emptyTitle = DesktopStrings["d_webdav_empty", "No WebDAV music found"],
                                emptyDescription = "Configure your WebDAV server and check the connection.",
                                persistenceKey = "webdav",
                                menu = { song -> songMenu(song) },
                            )
                        }
                        destination == DesktopDestination.SMB -> {
                            val smbSongs by produceState<List<Song>>(emptyList()) {
                                value = DesktopSmb.getSongs()
                            }
                            DesktopLocalMusicPage(
                                songs = smbSongs,
                                onSongClick = { playSong(it, source = DesktopQueueSource("SMB", PlaybackSourceType.BROWSE)) },
                                contentPadding = contentPadding,
                                title = DesktopStrings["d_remote_library_smb_title", "SMB / Windows Share"],
                                subtitle = DesktopStrings["d_smb_folder", "Network share music folder"],
                                emptyTitle = DesktopStrings["d_smb_empty", "No SMB music found"],
                                emptyDescription = "Configure your SMB network share and check the connection.",
                                persistenceKey = "smb",
                                menu = { song -> songMenu(song) },
                            )
                        }
                    }
                }
                }
                }

            }
        }
        }
    }
    }

}

@Composable
private fun DesktopTopBar(
    compact: Boolean,
    song: Song?,
    isPlaying: Boolean,
    isLoading: Boolean,
    previousEnabled: Boolean,
    progress: Float,
    volume: Float,
    shuffle: Boolean,
    repeatMode: DesktopRepeatMode,
    onPlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onShuffleChange: (Boolean) -> Unit,
    onRepeatModeChange: (DesktopRepeatMode) -> Unit,
    onOpenNowPlaying: () -> Unit,
    onVolumeChange: (Float) -> Unit,
    onOpenAudioOutput: () -> Unit,
    onOpenLyrics: () -> Unit,
    onOpenQueue: () -> Unit,
    /** Which of the two the column beside the page is showing, lit on its button. */
    sidePanel: DesktopSidePanel?,
    accountAvatar: String?,
    onOpenAccounts: () -> Unit,
    /** The app's one way back — every page's own arrow was folded into this. */
    canGoBack: Boolean,
    onBack: () -> Unit,
    offlineMode: Boolean = false,
    onToggleOfflineMode: () -> Unit = {},
) {
    val titleBarEnabled by DesktopTitleBarSetting.enabled.collectAsState()
    val inlineCaption = DesktopPlatform.drawsOwnWindowFrame && !titleBarEnabled
    // The same claim the player's scrubber runs through an Automix blend, but breathing slowly and
    // gently rather than strobing on the beat — the desktop's calm reading of a mix.
    val mixBlend = DesktopPlayerSettings.smartMixBlend.collectAsState()
    val reduceAnimation by DesktopPlayerSettings.reduceAnimation.collectAsState()
    val mixPulse = rememberMixPulse({ mixBlend.value }, enabled = !reduceAnimation, slow = true)
    val currentProgress by rememberUpdatedState(progress)

    // Apple Music uses one calm strip for both player controls and window furniture. The left
    // sidebar owns the traffic lights; the rest is a balanced transport / now-playing / utility
    // layout with deliberately smaller glyphs than the phone player.
    DesktopTitleBarDragArea(Modifier.fillMaxWidth().height(64.dp)) {
        Box(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            // The window's own buttons live at the head of the sidebar; a compact window has no
            // sidebar, so there they lead this bar instead.
            if (compact && inlineCaption) {
                Box(
                    Modifier
                        .fillMaxHeight()
                        .desktopWindowGlass(DesktopChromeEdge.BOTTOM)
                        .padding(start = if (DesktopPlatform.isMac) 16.dp else 10.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    DesktopWindowButtons()
                }
            }
            Row(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .desktopWindowGlass(DesktopChromeEdge.BOTTOM)
                    .padding(start = 14.dp, end = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // The mark leads the player's own controls, now that the sidebar runs to the top.
                BitChordLogoMark(width = 26.dp, tint = Ink)
                Spacer(Modifier.width(14.dp))
                DesktopToolbarButton(onClick = onBack, enabled = canGoBack, size = 32.dp) {
                    Icon(
                        Icons.AutoMirrored.Rounded.ArrowBack,
                        DesktopStrings["back", "Back"],
                        tint = if (canGoBack) Ink else DesktopSecondary.copy(alpha = 0.40f),
                        modifier = Modifier.size(20.dp),
                    )
                }
                Spacer(Modifier.width(6.dp))
                if (!compact) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(0.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        DesktopToolbarButton(onClick = { onShuffleChange(!shuffle) }, size = 32.dp) {
                            Icon(
                                BitChordIcons.Shuffle,
                                DesktopStrings["shuffle", "Shuffle"],
                                tint = if (shuffle) DesktopAccent else DesktopSecondary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        DesktopToolbarButton(onClick = onPrevious, enabled = previousEnabled, size = 32.dp) {
                            Icon(
                                Icons.Rounded.FastRewind,
                                DesktopStrings["widget_previous", "Previous"],
                                tint = if (previousEnabled) Ink else DesktopSecondary.copy(alpha = 0.40f),
                                modifier = Modifier.size(21.dp),
                            )
                        }
                        DesktopToolbarButton(onClick = onPlayPause, size = 32.dp) {
                            if (isLoading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    color = Ink,
                                    strokeWidth = 2.dp,
                                )
                            } else {
                                Icon(
                                    if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    if (isPlaying) "Pause" else "Play",
                                    tint = Ink,
                                    modifier = Modifier.size(23.dp),
                                )
                            }
                        }
                        DesktopToolbarButton(onClick = onNext, size = 32.dp) {
                            Icon(
                                Icons.Rounded.FastForward,
                                DesktopStrings["widget_next", "Next"],
                                tint = Ink,
                                modifier = Modifier.size(21.dp),
                            )
                        }
                        DesktopToolbarButton(
                            onClick = { onRepeatModeChange(repeatMode.next()) },
                            size = 32.dp,
                        ) {
                            val tint = if (repeatMode != DesktopRepeatMode.OFF) DesktopAccent else DesktopSecondary
                            if (repeatMode == DesktopRepeatMode.ONE) {
                                Text(
                                    "1",
                                    color = tint,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.labelMedium,
                                    modifier = Modifier.semantics { contentDescription = "Repeat one" },
                                )
                            } else {
                                Icon(
                                    BitChordIcons.Repeat,
                                    "Repeat ${repeatMode.label()}",
                                    tint = tint,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }

                    Box(
                        Modifier.weight(1f).padding(horizontal = 14.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Surface(
                            modifier = Modifier
                                .widthIn(min = 300.dp, max = 520.dp)
                                .fillMaxWidth()
                                .height(46.dp)
                                .border(1.dp, Ink.copy(alpha = 0.06f), RoundedCornerShape(4.dp))
                                .clip(RoundedCornerShape(4.dp))
                                .clickable(onClick = onOpenNowPlaying),
                            color = com.music.bitchord.ui.theme.themed(Color(0xFF323236), Color(0xFFE8E8EB)),
                            tonalElevation = 0.dp,
                        ) {
                            Box(Modifier.fillMaxSize()) {
                                if (song == null) {
                                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                        Icon(
                                            BitChordIcons.MusicNote,
                                            DesktopStrings["playback_channel_name", "Now playing"],
                                            tint = DesktopSecondary.copy(alpha = 0.65f),
                                            modifier = Modifier.size(21.dp),
                                        )
                                    }
                                } else {
                                    Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                                        DesktopArtwork(
                                            song.thumbnailUrl,
                                            Modifier.size(44.dp).clip(RoundedCornerShape(3.dp)),
                                            px = ROW_ART_PX,
                                        )
                                        Column(
                                            Modifier.weight(1f).padding(start = 12.dp, end = 56.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                        ) {
                                            Text(
                                                song.title,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                            Text(
                                                song.artist,
                                                color = DesktopSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                style = MaterialTheme.typography.labelSmall,
                                            )
                                        }
                                    }
                                    // Drawn rather than sized: through a blend the line covers
                                    // the full width and pulses on the beat, as the player's
                                    // scrubber does, and reading either in draw keeps the frame
                                    // clock from recomposing the whole bar.
                                    val barInk = Ink
                                    Box(
                                        Modifier
                                            .align(Alignment.BottomStart)
                                            .padding(start = 44.dp)
                                            .fillMaxWidth()
                                            .height(2.dp)
                                            .drawBehind {
                                                val base = currentProgress.coerceIn(0f, 1f)
                                                val fraction = base + (1f - base) * mixPulse.cover
                                                drawRect(
                                                    color = barInk.copy(alpha = mixPulse.alpha(0.48f)),
                                                    size = Size(size.width * fraction, size.height),
                                                )
                                            },
                                    )
                                }
                            }
                        }
                    }
                } else {
                    Spacer(Modifier.weight(1f))
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(1.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.VolumeUp,
                        DesktopStrings["d_volume", "Volume"],
                        tint = DesktopSecondary,
                        modifier = Modifier.size(17.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    DesktopThinSlider(
                        value = volume,
                        onValueChange = onVolumeChange,
                        idleHeight = 4.dp,
                        activeHeight = 8.dp,
                        modifier = Modifier.width(78.dp),
                    )
                    Spacer(Modifier.width(5.dp))
                    AnimatedVisibility(
                        visible = offlineMode,
                        enter = fadeIn() + expandHorizontally(),
                        exit = fadeOut() + shrinkHorizontally(),
                    ) {
                        Row(
                            Modifier
                                .padding(end = 4.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Ink.copy(alpha = 0.08f))
                                .clickable(onClick = onToggleOfflineMode)
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                Icons.Rounded.CloudOff,
                                contentDescription = DesktopStrings["offline_mode", "Offline mode"],
                                tint = DesktopAccent,
                                modifier = Modifier.size(14.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                DesktopStrings["d_offline", "Offline"],
                                style = MaterialTheme.typography.labelSmall,
                                color = Ink,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                    DesktopConnectButton()
                    DesktopToolbarButton(onClick = onOpenAudioOutput, size = 32.dp) {
                        Icon(
                            Icons.Rounded.Headphones,
                            DesktopStrings["audio_output", "Audio output"],
                            tint = DesktopSecondary,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                    DesktopToolbarButton(onClick = onOpenLyrics, size = 32.dp) {
                        Icon(
                            BitChordIcons.LyricsQuote,
                            DesktopStrings["lyrics", "Lyrics"],
                            tint = if (sidePanel == DesktopSidePanel.LYRICS) Ink else DesktopSecondary,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                    DesktopToolbarButton(onClick = onOpenQueue, size = 32.dp) {
                        Icon(
                            BitChordIcons.Queue,
                            DesktopStrings["queue", "Queue"],
                            tint = if (sidePanel == DesktopSidePanel.QUEUE) Ink else DesktopSecondary,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                    DesktopAccountButton(avatar = accountAvatar, onClick = onOpenAccounts)
                }
            }
            }
            HorizontalDivider(
                modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth(),
                thickness = 1.dp,
                color = desktopChromeDivider(),
            )
        }
    }
}

/**
 * Botón para la cápsula del reproductor: sin fondo/halo gris al hacer hover,
 * con respuesta limpia de opacidad y clic sin indicación gris.
 */
@Composable
private fun DesktopCapsuleButton(
    onClick: () -> Unit,
    enabled: Boolean = true,
    size: Dp = 28.dp,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val alpha by animateFloatAsState(
        targetValue = when {
            !enabled -> 0.35f
            hovered -> 1f
            else -> 0.85f
        },
        animationSpec = tween(120),
        label = "capsuleButtonAlpha",
    )
    Box(
        modifier
            .size(size)
            .clip(CircleShape)
            .clickable(
                enabled = enabled,
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            )
            .graphicsLayer { this.alpha = alpha },
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

/**
 * BitChord-PC's floating glass player pill (`PlayerBar.tsx` + `Lcd.tsx` + `VolumeControl.tsx`):
 * `668dp` max width, `56dp` height, `20dp` bottom offset, `AppleIcons` SVG transport, press scale `0.986f`,
 * horizontal glide when `SidePanel` opens, fade-out while `FullScreenPlayer` is open, and overlaid hover volume slider.
 */
@Composable
private fun DesktopPlayerCapsule(
    song: Song?,
    isPlaying: Boolean,
    isLoading: Boolean,
    previousEnabled: Boolean,
    nextEnabled: Boolean = true,
    hidden: Boolean = false,
    progress: Float,
    positionMs: Long = 0L,
    durationMs: Long = 0L,
    liked: Boolean = false,
    volume: Float,
    shuffle: Boolean,
    repeatMode: DesktopRepeatMode,
    onPlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSeek: (Long) -> Unit = {},
    onToggleLike: () -> Unit = {},
    onShuffleChange: (Boolean) -> Unit,
    onRepeatModeChange: (DesktopRepeatMode) -> Unit,
    onOpenNowPlaying: () -> Unit,
    onOpenAlbum: ((String) -> Unit)? = null,
    onOpenArtist: ((String?, String) -> Unit)? = null,
    onVolumeChange: (Float) -> Unit,
    onOpenLyrics: () -> Unit,
    onOpenQueue: () -> Unit,
    sidePanel: DesktopSidePanel?,
    songContextMenu: (@Composable (Song, onDismiss: () -> Unit) -> Unit)? = null,
) {
    val currentProgress by rememberUpdatedState(progress)
    val currentDurationMs by rememberUpdatedState(durationMs)
    val currentVolume by rememberUpdatedState(volume)
    val currentOnVolumeChange by rememberUpdatedState(onVolumeChange)
    val shape = RoundedCornerShape(percent = 50)
    val inactiveColor = Ink.copy(alpha = 0.35f)
    val activeSecondaryColor = Ink.copy(alpha = 0.65f)
    val scope = rememberCoroutineScope()

    val pillHoverInteraction = remember { MutableInteractionSource() }
    val pillHovered by pillHoverInteraction.collectIsHoveredAsState()
    val pillPressInteraction = remember { MutableInteractionSource() }
    val pillPressed by pillPressInteraction.collectIsPressedAsState()

    val pillScale by animateFloatAsState(
        targetValue = if (pillPressed && !hidden && song != null) 0.986f else 1f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 420f),
        label = "playerPillScale",
    )
    val pillAlpha by animateFloatAsState(
        targetValue = if (hidden) 0f else 1f,
        animationSpec = tween(if (hidden) 90 else 220),
        label = "playerPillAlpha",
    )

    // Volume open state with 450ms grace delay (`VOLUME_LEAVE_GRACE_MS` in `VolumeControl.tsx`)
    val volumeAreaInteraction = remember { MutableInteractionSource() }
    val volumeAreaHovered by volumeAreaInteraction.collectIsHoveredAsState()
    var volumeDragging by remember { mutableStateOf(false) }
    var sliderHovered by remember { mutableStateOf(false) }
    var volumeOpen by remember { mutableStateOf(false) }
    var volumeWheelRevealTick by remember { mutableStateOf(0) }
    var lastNonZeroVolume by remember { mutableStateOf(0.8f) }
    if (volume > 0.01f) lastNonZeroVolume = volume

    // Opens on click (or briefly on wheel scroll), never on hover alone; auto-closes after pointer leaves.
    val volumeEngaged = volumeAreaHovered || sliderHovered || volumeDragging
    LaunchedEffect(volumeOpen, volumeEngaged, volumeWheelRevealTick) {
        if (!volumeOpen || volumeEngaged) return@LaunchedEffect
        delay(if (volumeWheelRevealTick > 0) 1_100L else 600L)
        if (!volumeAreaHovered && !sliderHovered && !volumeDragging) {
            volumeOpen = false
            volumeWheelRevealTick = 0
        }
    }

    // Pulse scales on transport taps (`Transport.tsx` pulse animation)
    val shuffleScale = remember { Animatable(1f) }
    val prevScale = remember { Animatable(1f) }
    val nextScale = remember { Animatable(1f) }
    val repeatScale = remember { Animatable(1f) }
    fun triggerPulse(anim: Animatable<Float, *>) {
        scope.launch {
            anim.snapTo(0.84f)
            anim.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = 520f))
        }
    }

    BoxWithConstraints(
        Modifier.fillMaxWidth(),
        contentAlignment = Alignment.BottomCenter,
    ) {
        val wideForSidePanel = maxWidth >= 1020.dp // 1020dp + 260dp sidebar = 1280dp (`min-[1280px]` in PlayerBar.tsx)
        val panelOpen = sidePanel != null
        val targetTranslateX = if (panelOpen && wideForSidePanel) (-150).dp else 0.dp
        val targetEndPad = if (panelOpen && !wideForSidePanel) 320.dp else 20.dp
        val pillOffsetX by animateDpAsState(
            targetValue = targetTranslateX,
            animationSpec = tween(280),
            label = "pillPanelTranslateX",
        )
        val pillEndPad by animateDpAsState(
            targetValue = targetEndPad,
            animationSpec = tween(280),
            label = "pillPanelEndPad",
        )
        val showTransportExtras = (maxWidth - pillEndPad) >= 520.dp

        Box(
            Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = pillEndPad, top = 8.dp, bottom = 20.dp),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Row(
                Modifier
                    .offset(x = pillOffsetX)
                    .widthIn(max = 668.dp)
                    .onGloballyPositioned { coords ->
                        if (!hidden) DesktopPillBounds.rect = coords.boundsInWindow()
                    }
                    .fillMaxWidth()
                    .height(56.dp)
                    .graphicsLayer {
                        scaleX = pillScale
                        scaleY = pillScale
                        alpha = pillAlpha
                    }
                    .clip(shape)
                    .desktopPlayerGlass(shape)
                    .hoverable(pillHoverInteraction)
                    .then(
                        if (!hidden && song != null) {
                            Modifier.clickable(
                                interactionSource = pillPressInteraction,
                                indication = null,
                                onClick = onOpenNowPlaying,
                            )
                        } else {
                            Modifier
                        },
                    )
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // 1. Left Transport Zone (`184px` in `PlayerBar.tsx` line 182)
                Row(
                    modifier = if (showTransportExtras) {
                        Modifier.width(184.dp).padding(end = 8.dp)
                    } else {
                        Modifier.padding(end = 8.dp)
                    },
                    horizontalArrangement = if (showTransportExtras) Arrangement.SpaceBetween else Arrangement.Start,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (showTransportExtras) {
                        DesktopPillControlButton(
                            onClick = {
                                triggerPulse(shuffleScale)
                                onShuffleChange(!shuffle)
                            },
                            active = shuffle,
                            size = 28.dp,
                        ) { tint ->
                            Icon(
                                imageVector = AppleIcons.Shuffle,
                                contentDescription = DesktopStrings["shuffle", "Shuffle"],
                                tint = tint,
                                modifier = Modifier
                                    .size(26.dp)
                                    .graphicsLayer {
                                        scaleX = shuffleScale.value
                                        scaleY = shuffleScale.value
                                    },
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        DesktopPillControlButton(
                            onClick = {
                                triggerPulse(prevScale)
                                onPrevious()
                            },
                            enabled = song != null && previousEnabled,
                            primaryTone = true,
                            size = 28.dp,
                        ) { tint ->
                            Icon(
                                imageVector = AppleIcons.Backward,
                                contentDescription = DesktopStrings["widget_previous", "Previous"],
                                tint = tint,
                                modifier = Modifier
                                    .size(26.dp)
                                    .graphicsLayer {
                                        scaleX = prevScale.value
                                        scaleY = prevScale.value
                                    },
                            )
                        }
                        DesktopPillControlButton(
                            onClick = onPlayPause,
                            enabled = song != null,
                            primaryTone = true,
                            size = 28.dp,
                        ) { tint ->
                            if (isLoading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = Ink,
                                    strokeWidth = 2.2.dp,
                                )
                            } else {
                                ApplePlayPauseMorphIcon(
                                    playing = isPlaying,
                                    size = 28.dp,
                                    tint = tint,
                                )
                            }
                        }
                        DesktopPillControlButton(
                            onClick = {
                                triggerPulse(nextScale)
                                onNext()
                            },
                            enabled = song != null && nextEnabled,
                            primaryTone = true,
                            size = 28.dp,
                        ) { tint ->
                            Icon(
                                imageVector = AppleIcons.Forward,
                                contentDescription = DesktopStrings["widget_next", "Next"],
                                tint = tint,
                                modifier = Modifier
                                    .size(26.dp)
                                    .graphicsLayer {
                                        scaleX = nextScale.value
                                        scaleY = nextScale.value
                                    },
                            )
                        }
                    }

                    if (showTransportExtras) {
                        val repeatActive = repeatMode != DesktopRepeatMode.OFF
                        DesktopPillControlButton(
                            onClick = {
                                triggerPulse(repeatScale)
                                onRepeatModeChange(repeatMode.next())
                            },
                            active = repeatActive,
                            size = 28.dp,
                        ) { tint ->
                            Icon(
                                imageVector = if (repeatMode == DesktopRepeatMode.ONE) {
                                    AppleIcons.RepeatOne
                                } else {
                                    AppleIcons.Repeat
                                },
                                contentDescription = "Repeat ${repeatMode.label()}",
                                tint = tint,
                                modifier = Modifier
                                    .size(26.dp)
                                    .graphicsLayer {
                                        scaleX = repeatScale.value
                                        scaleY = repeatScale.value
                                    },
                            )
                        }
                    }
                }

                // 2. Center LCD (`Lcd.tsx`): monochrome LogoMark when idle; 34dp art + hover links + 2dp->4dp bottom seek bar
                if (song == null) {
                    Box(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .padding(horizontal = 16.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        BitChordLogoMark(
                            width = 26.dp,
                            tint = inactiveColor,
                        )
                    }
                } else {
                    val scrubInteraction = remember { MutableInteractionSource() }
                    val scrubHovered by scrubInteraction.collectIsHoveredAsState()
                    var scrubDragging by remember { mutableStateOf(false) }
                    var scrubDragFraction by remember { mutableStateOf(0f) }
                    val scrubActive = scrubHovered || scrubDragging
                    val displayedFraction = (if (scrubDragging) scrubDragFraction else currentProgress).coerceIn(0f, 1f)

                    val barHeight by animateDpAsState(
                        targetValue = if (scrubActive) 4.dp else 2.dp,
                        animationSpec = tween(100),
                        label = "lcdBarHeight",
                    )
                    val barBottomOffset by animateDpAsState(
                        targetValue = if (scrubActive) 5.dp else 6.dp,
                        animationSpec = tween(100),
                        label = "lcdBarBottom",
                    )
                    val metaAlpha by animateFloatAsState(
                        targetValue = if (scrubActive) 0.30f else 1f,
                        animationSpec = tween(140),
                        label = "lcdMetaAlpha",
                    )
                    val metaBlur by animateDpAsState(
                        targetValue = if (scrubActive) 3.dp else 0.dp,
                        animationSpec = tween(140),
                        label = "lcdMetaBlur",
                    )

                    Box(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .padding(horizontal = 16.dp),
                    ) {
                        Row(
                            Modifier
                                .fillMaxSize()
                                .padding(bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            val artShape = RoundedCornerShape(6.dp)
                            val artInteraction = remember { MutableInteractionSource() }
                            val artHovered by artInteraction.collectIsHoveredAsState()
                            Box(
                                Modifier
                                    .size(34.dp)
                                    .onGloballyPositioned { coords ->
                                        if (!hidden) DesktopPillBounds.artworkRect = coords.boundsInWindow()
                                    }
                                    .clip(artShape)
                                    .desktopArtworkInnerStroke(artShape)
                                    .hoverable(artInteraction)
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                        onClick = onOpenNowPlaying,
                                    ),
                            ) {
                                Box(
                                    Modifier
                                        .fillMaxSize()
                                        .then(
                                            if (metaBlur > 0.dp) {
                                                Modifier.blur(metaBlur, androidx.compose.ui.draw.BlurredEdgeTreatment.Rectangle)
                                            } else {
                                                Modifier
                                            },
                                        )
                                        .graphicsLayer { alpha = metaAlpha },
                                ) {
                                    DesktopArtwork(song.thumbnailUrl, Modifier.fillMaxSize(), px = ROW_ART_PX)
                                }
                                val expandAlpha by animateFloatAsState(
                                    targetValue = if (artHovered && !scrubActive) 1f else 0f,
                                    animationSpec = tween(180),
                                    label = "lcdArtExpand",
                                )
                                if (expandAlpha > 0.01f) {
                                    Box(
                                        Modifier
                                            .fillMaxSize()
                                            .graphicsLayer { alpha = expandAlpha }
                                            .background(Color.Black.copy(alpha = 0.50f)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            LucideIcons.Maximize2,
                                            contentDescription = "Open full screen player",
                                            tint = Color.White,
                                            modifier = Modifier.size(14.dp),
                                        )
                                    }
                                }
                            }

                            Spacer(Modifier.width(8.dp))

                            Column(
                                Modifier
                                    .weight(1f)
                                    .then(
                                        if (metaBlur > 0.dp) {
                                            Modifier.blur(metaBlur, androidx.compose.ui.draw.BlurredEdgeTreatment.Unbounded)
                                        } else {
                                            Modifier
                                        },
                                    )
                                    .graphicsLayer { alpha = metaAlpha },
                                verticalArrangement = Arrangement.Center,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    val titleInteraction = remember { MutableInteractionSource() }
                                    val titleHovered by titleInteraction.collectIsHoveredAsState()
                                    val albumTarget = song.albumId
                                    Text(
                                        song.title,
                                        color = Ink,
                                        fontWeight = FontWeight.SemiBold,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontSize = 13.sp,
                                            lineHeight = 16.sp,
                                            textDecoration = if (titleHovered) {
                                                androidx.compose.ui.text.style.TextDecoration.Underline
                                            } else {
                                                androidx.compose.ui.text.style.TextDecoration.None
                                            },
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier
                                            .weight(1f, fill = false)
                                            .hoverable(titleInteraction)
                                            .then(
                                                if (albumTarget != null && onOpenAlbum != null) {
                                                    Modifier.clickable(
                                                        interactionSource = remember { MutableInteractionSource() },
                                                        indication = null,
                                                        onClick = { onOpenAlbum(albumTarget) },
                                                    )
                                                } else {
                                                    Modifier
                                                },
                                            ),
                                    )
                                    if (song.isExplicit == true) {
                                        ExplicitBadge(Ink.copy(alpha = 0.70f))
                                    }
                                    song.sourceQualityBadge()?.let { quality ->
                                        SourceQualityBadge(
                                            quality = quality,
                                            color = activeSecondaryColor,
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                                        )
                                    }
                                }
                                val artistInteraction = remember { MutableInteractionSource() }
                                val artistHovered by artistInteraction.collectIsHoveredAsState()
                                Text(
                                    song.artist,
                                    color = activeSecondaryColor,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 12.sp,
                                        lineHeight = 15.sp,
                                        fontWeight = FontWeight.Medium,
                                        textDecoration = if (artistHovered && song.artist.isNotBlank()) {
                                            androidx.compose.ui.text.style.TextDecoration.Underline
                                        } else {
                                            androidx.compose.ui.text.style.TextDecoration.None
                                        },
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .hoverable(artistInteraction)
                                        .then(
                                            if (onOpenArtist != null && song.artist.isNotBlank()) {
                                                Modifier.clickable(
                                                    interactionSource = remember { MutableInteractionSource() },
                                                    indication = null,
                                                    onClick = { onOpenArtist(song.artistId, song.artist) },
                                                )
                                            } else {
                                                Modifier
                                            },
                                        ),
                                )
                            }
                        }

                        if (scrubActive && currentDurationMs > 0L) {
                            val elapsedMs = (displayedFraction * currentDurationMs).toLong()
                            val remainingMs = (currentDurationMs - elapsedMs).coerceAtLeast(0L)
                            Row(
                                Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .padding(bottom = 11.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    formatTime(elapsedMs),
                                    color = Ink,
                                    fontSize = 11.sp,
                                    lineHeight = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                )
                                Text(
                                    "-${formatTime(remainingMs)}",
                                    color = Ink,
                                    fontSize = 11.sp,
                                    lineHeight = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                )
                            }
                        }

                        // Interactive 14dp scrubber hit area at the bottom of the LCD (`Lcd.tsx` lines 207-237)
                        Box(
                            Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .height(14.dp)
                                .hoverable(scrubInteraction)
                                .pointerInput(currentDurationMs) {
                                    detectTapGestures { offset ->
                                        if (size.width > 0 && currentDurationMs > 0L) {
                                            val frac = (offset.x / size.width).coerceIn(0f, 1f)
                                            onSeek((frac * currentDurationMs).toLong())
                                        }
                                    }
                                }
                                .pointerInput(currentDurationMs) {
                                    detectHorizontalDragGestures(
                                        onDragStart = { offset ->
                                            scrubDragging = true
                                            if (size.width > 0) {
                                                scrubDragFraction = (offset.x / size.width).coerceIn(0f, 1f)
                                            }
                                        },
                                        onHorizontalDrag = { change, _ ->
                                            change.consume()
                                            if (size.width > 0) {
                                                scrubDragFraction = (change.position.x / size.width).coerceIn(0f, 1f)
                                            }
                                        },
                                        onDragEnd = {
                                            if (currentDurationMs > 0L) {
                                                onSeek((scrubDragFraction * currentDurationMs).toLong())
                                            }
                                            scrubDragging = false
                                        },
                                        onDragCancel = {
                                            scrubDragging = false
                                        },
                                    )
                                },
                        ) {
                            Box(
                                Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .padding(bottom = barBottomOffset)
                                    .height(barHeight)
                                    .clip(RoundedCornerShape(1.dp))
                                    .background(Ink.copy(alpha = 0.16f)),
                            ) {
                                Box(
                                    Modifier
                                        .fillMaxHeight()
                                        .fillMaxWidth(displayedFraction)
                                        .background(DesktopSecondary),
                                )
                            }
                        }
                    }
                }

                // 3. Right Actions Zone (`PlayerBar.tsx` lines 232-281 + `VolumeControl.tsx`):
                // [Favorite] [More] [Lyrics] [Up Next] [Connect] [Volume]
                val fadingAlpha by animateFloatAsState(
                    targetValue = if (volumeOpen) 0f else 1f,
                    animationSpec = tween(150),
                    label = "pillActionsFade",
                )
                val volumeSliderAlpha by animateFloatAsState(
                    targetValue = if (volumeOpen) 1f else 0f,
                    animationSpec = tween(150),
                    label = "pillVolumeAlpha",
                )
                val volumeSliderShift by animateDpAsState(
                    targetValue = if (volumeOpen) 0.dp else 8.dp,
                    animationSpec = tween(150),
                    label = "pillVolumeShift",
                )

                Box(
                    modifier = Modifier
                        .pointerInput(Unit) {
                            awaitPointerEventScope {
                                while (true) {
                                    val event = awaitPointerEvent(PointerEventPass.Main)
                                    if (event.type == PointerEventType.Scroll) {
                                        val deltaY = event.changes.firstOrNull()?.scrollDelta?.y ?: 0f
                                        if (deltaY != 0f) {
                                            val step = if (deltaY < 0f) 0.05f else -0.05f
                                            val next = (currentVolume + step).coerceIn(0f, 1f)
                                            if (next != currentVolume) {
                                                volumeOpen = true
                                                volumeWheelRevealTick++
                                                currentOnVolumeChange(next)
                                                event.changes.forEach { it.consume() }
                                            }
                                        }
                                    }
                                }
                            }
                        },
                    contentAlignment = Alignment.CenterEnd,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Row(
                            Modifier.graphicsLayer { alpha = fadingAlpha },
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            DesktopPillActionButton(
                                onClick = onToggleLike,
                                enabled = song != null && !volumeOpen,
                                active = false,
                            ) { hoverTint ->
                                Icon(
                                    imageVector = if (liked) AppleIcons.StarFilled else AppleIcons.Star,
                                    contentDescription = DesktopStrings["favorite", "Favorite"],
                                    tint = when {
                                        song == null -> inactiveColor
                                        liked -> Ink
                                        else -> hoverTint
                                    },
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            if (song != null && songContextMenu != null) {
                                Box {
                                    var menuOpen by remember(song.videoId) { mutableStateOf(false) }
                                    DesktopPillActionButton(
                                        onClick = { menuOpen = true },
                                        enabled = !volumeOpen,
                                        active = menuOpen,
                                    ) { tint ->
                                        Icon(
                                            LucideIcons.MoreHorizontal,
                                            DesktopStrings["more", "More"],
                                            tint = tint,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                    if (menuOpen) {
                                        songContextMenu(song) { menuOpen = false }
                                    }
                                }
                            }
                            val lyricsActive = sidePanel == DesktopSidePanel.LYRICS && song != null
                            DesktopPillActionButton(
                                onClick = onOpenLyrics,
                                enabled = song != null && !volumeOpen,
                                active = lyricsActive,
                            ) { tint ->
                                Icon(
                                    imageVector = if (lyricsActive) AppleIcons.LyricsActive else AppleIcons.Lyrics,
                                    contentDescription = DesktopStrings["lyrics", "Lyrics"],
                                    tint = tint,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            val queueActive = sidePanel == DesktopSidePanel.QUEUE && song != null
                            DesktopPillActionButton(
                                onClick = onOpenQueue,
                                enabled = song != null && !volumeOpen,
                                active = queueActive,
                            ) { tint ->
                                Icon(
                                    imageVector = AppleIcons.UpNext,
                                    contentDescription = DesktopStrings["queue", "Up Next"],
                                    tint = tint,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            if (!volumeOpen) {
                                DesktopConnectButton()
                            } else {
                                Spacer(Modifier.width(26.dp))
                            }
                        }

                        // Speaker toggle: opens/closes the volume slider on click
                        DesktopPillActionButton(
                            onClick = {
                                volumeWheelRevealTick = 0
                                volumeOpen = !volumeOpen
                            },
                            active = volumeOpen || volume <= 0.001f,
                            hoverSource = volumeAreaInteraction,
                        ) { tint ->
                            AppleVolumeIcon(
                                level = volume,
                                size = 18.dp,
                                tint = tint,
                            )
                        }
                    }

                    // Overlaid 96dp (`w-24`) Apple pill volume slider sliding in over the faded actions (`VolumeControl.tsx` lines 100-128)
                    if (volumeSliderAlpha > 0.01f) {
                        DesktopAppleVolumeBar(
                            value = volume,
                            onValueChange = onVolumeChange,
                            onDraggingChange = { volumeDragging = it },
                            onHoverChange = { sliderHovered = it },
                            modifier = Modifier
                                .padding(end = 32.dp)
                                .offset(x = volumeSliderShift)
                                .width(96.dp)
                                .graphicsLayer { alpha = volumeSliderAlpha },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DesktopPillControlButton(
    onClick: () -> Unit,
    enabled: Boolean = true,
    active: Boolean = false,
    primaryTone: Boolean = false,
    size: Dp = 28.dp,
    content: @Composable (tint: Color) -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val pressInteraction = remember { MutableInteractionSource() }
    val pressed by pressInteraction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.90f else 1f,
        animationSpec = tween(100),
        label = "pillControlScale",
    )
    val tint = when {
        !enabled -> Ink.copy(alpha = 0.38f)
        primaryTone || active || hovered -> Ink
        else -> Ink.copy(alpha = 0.62f)
    }
    Box(
        Modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(6.dp))
            .background(if (active && enabled) Ink.copy(alpha = 0.10f) else Color.Transparent)
            .hoverable(interaction)
            .clickable(
                enabled = enabled,
                interactionSource = pressInteraction,
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        content(tint)
    }
}

@Composable
private fun DesktopPillActionButton(
    onClick: () -> Unit,
    enabled: Boolean = true,
    active: Boolean = false,
    hoverSource: MutableInteractionSource? = null,
    content: @Composable (tint: Color) -> Unit,
) {
    val interaction = hoverSource ?: remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val pressInteraction = remember { MutableInteractionSource() }
    val pressed by pressInteraction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.90f else 1f,
        animationSpec = tween(100),
        label = "pillActionScale",
    )
    val tint = when {
        !enabled -> Ink.copy(alpha = 0.38f)
        active || hovered -> Ink
        else -> Ink.copy(alpha = 0.62f)
    }
    Box(
        Modifier
            .size(width = 25.dp, height = 28.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(6.dp))
            .background(if (active && enabled) Ink.copy(alpha = 0.10f) else Color.Transparent)
            .hoverable(interaction)
            .clickable(
                enabled = enabled,
                interactionSource = pressInteraction,
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        content(tint)
    }
}

/**
 * Apple Music's thumb-less pill volume bar (`VolumeControl.tsx` lines 101-109):
 * `4dp` (`h-1`) at rest -> `8dp` (`h-2`) when hovered/dragged, `quaternary` track, `secondary -> primary` fill.
 */
@Composable
internal fun DesktopAppleVolumeBar(
    value: Float,
    onValueChange: (Float) -> Unit,
    onDraggingChange: (Boolean) -> Unit = {},
    onHoverChange: (Boolean) -> Unit = {},
    trackColor: Color = Ink.copy(alpha = 0.18f),
    idleFillColor: Color = Ink.copy(alpha = 0.60f),
    activeFillColor: Color = Ink,
    modifier: Modifier = Modifier,
) {
    val hoverInteraction = remember { MutableInteractionSource() }
    val hovered by hoverInteraction.collectIsHoveredAsState()
    LaunchedEffect(hovered) { onHoverChange(hovered) }
    var dragging by remember { mutableStateOf(false) }
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    val currentOnDraggingChange by rememberUpdatedState(onDraggingChange)
    val active = hovered || dragging
    val barHeight by animateDpAsState(
        targetValue = if (active) 8.dp else 4.dp,
        animationSpec = tween(120),
        label = "appleVolHeight",
    )
    val fillColor by animateColorAsState(
        targetValue = if (active) activeFillColor else idleFillColor,
        animationSpec = tween(120),
        label = "appleVolFill",
    )

    Box(
        modifier
            .height(28.dp)
            .hoverable(hoverInteraction)
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    if (size.width > 0) {
                        currentOnValueChange((offset.x / size.width).coerceIn(0f, 1f))
                    }
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        dragging = true
                        currentOnDraggingChange(true)
                        if (size.width > 0) {
                            currentOnValueChange((offset.x / size.width).coerceIn(0f, 1f))
                        }
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        if (size.width > 0) {
                            currentOnValueChange((change.position.x / size.width).coerceIn(0f, 1f))
                        }
                    },
                    onDragEnd = {
                        dragging = false
                        currentOnDraggingChange(false)
                    },
                    onDragCancel = {
                        dragging = false
                        currentOnDraggingChange(false)
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(barHeight)
                .clip(RoundedCornerShape(percent = 50))
                .background(trackColor),
        ) {
            Box(
                Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(value.coerceIn(0f, 1f))
                    .background(fillColor),
            )
        }
    }
}
@Composable
internal fun DesktopToolbarButton(
    onClick: () -> Unit,
    enabled: Boolean = true,
    size: Dp = 36.dp,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(
        modifier
            .size(size)
            .clip(CircleShape)
            .desktopHoverWash()
            .clickable(
                enabled = enabled,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

@Composable
private fun DesktopSidebar(
    destination: DesktopDestination,
    accountPlaylists: List<ShelfItem>,
    localPlaylists: List<DesktopPlaylist>,
    libraryShelves: List<HomeShelf> = emptyList(),
    activeLibraryShelfTitle: String? = null,
    openedCollectionId: String?,
    inDetailOrOverlay: Boolean = false,
    inSettings: Boolean = false,
    signedIn: Boolean = false,
    onDestinationSelected: (DesktopDestination) -> Unit,
    onOpenLibrarySection: (String) -> Unit = {},
    onOpenAccountPlaylist: (ShelfItem) -> Unit,
    onOpenLocalPlaylist: (DesktopPlaylist) -> Unit,
    onToggleSettings: () -> Unit = {},
    accountAvatar: String?,
    accountName: String?,
    accountsOpen: Boolean = false,
    onOpenAccounts: () -> Unit,
) {
    val titleBarEnabled by DesktopTitleBarSetting.enabled.collectAsState()
    val inlineCaption = DesktopPlatform.drawsOwnWindowFrame && !titleBarEnabled
    val hiddenSidebar by DesktopSidebarVisibility.hidden.collectAsState()
    val artistIconTint = LocalArtistIconColor.current
    val activeDest = !inDetailOrOverlay && !inSettings

    Box(
        Modifier
            .width(260.dp)
            .fillMaxHeight()
            .desktopSidebarGlass(),
    ) {
        Column(Modifier.fillMaxSize()) {
            if (DesktopPlatform.isMac && inlineCaption) {
                DesktopTitleBarDragArea(Modifier.fillMaxWidth().height(40.dp)) {
                    Box(
                        Modifier.fillMaxSize().padding(start = 16.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        DesktopWindowButtons()
                    }
                }
            }
            // Sidebar header (`Sidebar.tsx` lines 251-269): monochrome LogoMark (22dp) + bold "BitChord" (19sp), no Back button.
            DesktopTitleBarDragArea(
                Modifier
                    .fillMaxWidth()
                    .padding(top = if (DesktopPlatform.isMac && inlineCaption) 0.dp else 4.dp)
                    .height(if (DesktopPlatform.isMac && inlineCaption) 48.dp else 60.dp),
            ) {
                Row(
                    Modifier
                        .fillMaxSize()
                        .padding(horizontal = 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { onDestinationSelected(DesktopDestination.LISTEN_NOW) }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        BitChordWordmark(
                            wordColor = Ink,
                            markColor = artistIconTint ?: Ink,
                            markWidth = 22.dp,
                        )
                    }
                }
            }

            // Scrollable navigation body (`px-3 py-1`)
            val queued by DesktopDownloadQueue.active.collectAsState()
            val visibleAccount = accountPlaylists.filterNot { "account:${it.browseId}" in hiddenSidebar }
            val visibleLocal = localPlaylists.filterNot { "local:${it.id}" in hiddenSidebar }
            val activeShelfLower = activeLibraryShelfTitle?.lowercase().orEmpty()

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 12.dp)
                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                    .drawWithContent {
                        drawContent()
                        val topFade = 10.dp.toPx().coerceAtMost(size.height * 0.25f)
                        val bottomFade = 12.dp.toPx().coerceAtMost(size.height * 0.25f)
                        if (size.height > topFade + bottomFade) {
                            drawRect(
                                brush = Brush.verticalGradient(
                                    0f to Color.Transparent,
                                    (topFade / size.height) to Color.Black,
                                    (1f - bottomFade / size.height) to Color.Black,
                                    1f to Color.Transparent,
                                ),
                                blendMode = BlendMode.DstIn,
                            )
                        }
                    },
                contentPadding = PaddingValues(top = 8.dp, bottom = 12.dp),
            ) {
                item(key = "nav-search") {
                    DesktopSidebarItem(
                        icon = AppleIcons.Search,
                        label = DesktopStrings["search", "Search"],
                        selected = activeDest && destination == DesktopDestination.SEARCH,
                        onClick = { onDestinationSelected(DesktopDestination.SEARCH) },
                    )
                }
                item(key = "nav-home") {
                    DesktopSidebarItem(
                        icon = AppleIcons.Home,
                        label = DesktopStrings["home", "Home"],
                        selected = activeDest && destination == DesktopDestination.LISTEN_NOW,
                        onClick = { onDestinationSelected(DesktopDestination.LISTEN_NOW) },
                    )
                }
                item(key = "nav-new") {
                    DesktopSidebarItem(
                        icon = AppleIcons.New,
                        label = "New",
                        selected = activeDest && destination == DesktopDestination.EXPLORE,
                        onClick = { onDestinationSelected(DesktopDestination.EXPLORE) },
                    )
                }

                item(key = "sec-library") {
                    DesktopSidebarSection(DesktopStrings["library", "Library"])
                }
                if (HISTORY_KEY !in hiddenSidebar) {
                    item(key = "lib-recent") {
                        DesktopSidebarItem(
                            icon = AppleIcons.RecentlyAdded,
                            label = "Recently Added",
                            selected = activeDest && destination == DesktopDestination.HISTORY,
                            onClick = { onDestinationSelected(DesktopDestination.HISTORY) },
                            onHide = { DesktopSidebarVisibility.hide(HISTORY_KEY, "Recently Added") },
                        )
                    }
                }
                if (signedIn && libraryShelves.any { "artist" in it.title.lowercase() }) {
                    item(key = "lib-artists") {
                        DesktopSidebarItem(
                            icon = AppleIcons.Artists,
                            label = "Artists",
                            selected = activeDest && destination == DesktopDestination.LIBRARY && "artist" in activeShelfLower,
                            onClick = { onOpenLibrarySection("artists") },
                        )
                    }
                }
                if (signedIn && libraryShelves.any { "album" in it.title.lowercase() }) {
                    item(key = "lib-albums") {
                        DesktopSidebarItem(
                            icon = AppleIcons.Albums,
                            label = "Albums",
                            selected = activeDest && destination == DesktopDestination.LIBRARY && "album" in activeShelfLower,
                            onClick = { onOpenLibrarySection("albums") },
                        )
                    }
                }
                if (signedIn && libraryShelves.any { "song" in it.title.lowercase() || "liked" in it.title.lowercase() }) {
                    item(key = "lib-songs") {
                        DesktopSidebarItem(
                            icon = AppleIcons.Songs,
                            label = "Songs",
                            selected = activeDest && destination == DesktopDestination.LIBRARY && ("song" in activeShelfLower || "liked" in activeShelfLower),
                            onClick = { onOpenLibrarySection("songs") },
                        )
                    }
                }
                item(key = "lib-made-for-you") {
                    DesktopSidebarItem(
                        icon = AppleIcons.MadeForYou,
                        label = if (signedIn) "Made for You" else DesktopStrings["library", "Library"],
                        selected = activeDest && destination == DesktopDestination.LIBRARY &&
                            if (signedIn) activeShelfLower == "made for you" else activeLibraryShelfTitle == null,
                        onClick = {
                            if (signedIn) onOpenLibrarySection("made-for-you")
                            else onDestinationSelected(DesktopDestination.LIBRARY)
                        },
                    )
                }
                if (DOWNLOADS_KEY !in hiddenSidebar) {
                    item(key = "lib-downloads") {
                        DesktopSidebarItem(
                            icon = AppleIcons.Downloads,
                            label = if (queued.isEmpty()) "Downloads" else "Downloads · ${queued.size}",
                            selected = activeDest && destination == DesktopDestination.DOWNLOADS,
                            onClick = { onDestinationSelected(DesktopDestination.DOWNLOADS) },
                            onHide = { DesktopSidebarVisibility.hide(DOWNLOADS_KEY, "Downloads") },
                        )
                    }
                }
                if (LOCAL_MUSIC_KEY !in hiddenSidebar) {
                    item(key = "lib-local") {
                        DesktopSidebarItem(
                            icon = AppleIcons.MusicVideos,
                            label = "Local Music",
                            selected = activeDest && destination == DesktopDestination.LOCAL_MUSIC,
                            onClick = { onDestinationSelected(DesktopDestination.LOCAL_MUSIC) },
                            onHide = { DesktopSidebarVisibility.hide(LOCAL_MUSIC_KEY, "Local Music") },
                        )
                    }
                }

                item(key = "sec-playlists") {
                    DesktopSidebarSection(DesktopStrings["playlists", "Playlists"])
                }
                item(key = "pl-all") {
                    DesktopSidebarItem(
                        icon = AppleIcons.AllPlaylists,
                        label = "All Playlists",
                        selected = activeDest && destination == DesktopDestination.LIBRARY && "playlist" in activeShelfLower,
                        onClick = { onOpenLibrarySection("playlists") },
                    )
                }
                items(visibleAccount, key = { "account:${it.browseId}" }) { playlist ->
                    DesktopSidebarItem(
                        icon = AppleIcons.PlaylistRow,
                        label = playlist.title,
                        selected = openedCollectionId == playlist.browseId,
                        iconSize = 17.dp,
                        onClick = { onOpenAccountPlaylist(playlist) },
                        onHide = { DesktopSidebarVisibility.hide("account:${playlist.browseId}", playlist.title) },
                    )
                }
                items(visibleLocal, key = { "local:${it.id}" }) { playlist ->
                    DesktopSidebarItem(
                        icon = AppleIcons.PlaylistRow,
                        label = playlist.title,
                        selected = openedCollectionId == playlist.id,
                        iconSize = 17.dp,
                        onClick = { onOpenLocalPlaylist(playlist) },
                        onHide = { DesktopSidebarVisibility.hide("local:${playlist.id}", playlist.title) },
                    )
                }
                if (hiddenSidebar.isNotEmpty()) {
                    item(key = "restore-hidden") {
                        DesktopSidebarRestoreRow(hiddenSidebar)
                    }
                }
            }

            // Footer (`Sidebar.tsx` lines 315-342 + `AccountButton.tsx`): Account pill/row on left + Settings gear (28dp) on right.
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (!signedIn && accountName.isNullOrBlank()) {
                    Row(
                        Modifier
                            .weight(1f)
                            .height(40.dp)
                            .clip(CircleShape)
                            .background(Color.White)
                            .border(1.dp, Color.Black.copy(alpha = 0.10f), CircleShape)
                            .clickable(onClick = onOpenAccounts)
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = AppleIcons.GoogleG,
                            contentDescription = null,
                            tint = Color.Unspecified,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "Continue with Google",
                            color = Color.Black,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                } else {
                    Row(
                        Modifier
                            .weight(1f)
                            .height(36.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .desktopHoverFill(corner = 8.dp)
                            .background(if (accountsOpen) Ink.copy(alpha = 0.10f) else Color.Transparent)
                            .clickable(onClick = onOpenAccounts)
                            .padding(horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        DesktopAccountButton(avatar = accountAvatar, onClick = null)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            accountName?.takeIf { it.isNotBlank() } ?: DesktopStrings["accounts", "Account"],
                            color = Ink,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                val settingsInteraction = remember { MutableInteractionSource() }
                val settingsHovered by settingsInteraction.collectIsHoveredAsState()
                Box(
                    Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            if (inSettings || settingsHovered) Ink.copy(alpha = 0.08f) else Color.Transparent,
                        )
                        .hoverable(settingsInteraction)
                        .clickable(onClick = onToggleSettings),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = AppleIcons.SettingsGear,
                        contentDescription = DesktopStrings["settings", "Settings"],
                        tint = artistIconTint ?: if (inSettings || settingsHovered) Ink else DesktopSecondary,
                        modifier = Modifier.size(17.dp),
                    )
                }
            }
        }
        // 0.5dp inner right stroke (`after:shadow-[inset_-1px_0_0_var(--glassMaterialInnerStroke)]` in Sidebar.tsx)
        Box(
            Modifier
                .align(Alignment.CenterEnd)
                .width(0.5.dp)
                .fillMaxHeight()
                .background(Ink.copy(alpha = if (LocalDesktopDark.current) 0.18f else 0.08f)),
        )
    }
}

/** Apple Music's small grey caption over a group of sidebar rows (`12px/15px 600, secondary`). */
@Composable
private fun DesktopSidebarSection(title: String) {
    Text(
        title,
        modifier = Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, top = 16.dp, bottom = 4.dp),
        color = DesktopSecondary,
        fontSize = 12.sp,
        lineHeight = 15.sp,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
    )
}

@Composable
private fun DesktopSidebarItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    selected: Boolean,
    iconSize: Dp = 24.dp,
    /** When set, a right-click offers to hide the row — see [DesktopSidebarVisibility]. */
    onHide: (() -> Unit)? = null,
    onClick: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val artistIconTint = LocalArtistIconColor.current
    Box(Modifier.padding(bottom = 2.dp)) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(36.dp)
                .clip(RoundedCornerShape(11.dp))
                .desktopHoverFill(corner = 11.dp)
                .background(if (selected) Ink.copy(alpha = 0.10f) else Color.Transparent)
                .clickable(onClick = onClick)
                .then(
                    if (onHide == null) Modifier
                    else Modifier.pointerInput(onHide) {
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                if (event.type == PointerEventType.Press && event.buttons.isSecondaryPressed) {
                                    menuOpen = true
                                    event.changes.forEach { it.consume() }
                                }
                            }
                        }
                    },
                )
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = artistIconTint ?: if (selected) DesktopKeyColor else Ink,
                    modifier = Modifier.size(iconSize),
                )
            }
            Spacer(Modifier.width(10.dp))
            Text(
                label,
                color = Ink,
                fontSize = 14.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (onHide != null) {
            DesktopDropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                DesktopDropdownMenuItem(
                    text = { Text(DesktopStrings["hide_from_sidebar", "Hide from sidebar"]) },
                    leadingIcon = {
                        Icon(
                            Icons.Rounded.VisibilityOff,
                            contentDescription = null,
                            tint = DesktopSecondary,
                            modifier = Modifier.size(16.dp),
                        )
                    },
                    onClick = {
                        menuOpen = false
                        onHide()
                    },
                )
            }
        }
    }
}

/** The secondary destinations that can be tucked away, by the key they hide under. */
private const val HISTORY_KEY = "dest:HISTORY"
private const val DOWNLOADS_KEY = "dest:DOWNLOADS"
private const val LOCAL_MUSIC_KEY = "dest:LOCAL_MUSIC"

/**
 * The "N hidden" row that brings tucked-away rows back: a menu of everything
 * hidden, each restoring on its own, plus a "Show all". Only drawn while
 * something is hidden, so an ordinary sidebar never shows it.
 */
@Composable
private fun DesktopSidebarRestoreRow(hidden: Map<String, String>) {
    var open by remember { mutableStateOf(false) }
    Box {
        Row(
            Modifier
                .fillMaxWidth()
                .desktopHoverFill()
                .clip(RoundedCornerShape(7.dp))
                .clickable { open = true }
                .padding(horizontal = 9.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                Icons.Rounded.RemoveCircleOutline,
                null,
                tint = DesktopSecondary,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(10.dp))
            Text(
                DesktopStrings.format("n_hidden", hidden.size, fallback = "%1\$d hidden"),
                color = DesktopSecondary,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        DesktopDropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            hidden.forEach { (key, label) ->
                DesktopDropdownMenuItem(
                    text = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    leadingIcon = {
                        Icon(
                            Icons.AutoMirrored.Rounded.PlaylistPlay,
                            contentDescription = null,
                            tint = DesktopSecondary,
                            modifier = Modifier.size(16.dp),
                        )
                    },
                    onClick = {
                        DesktopSidebarVisibility.show(key)
                        if (DesktopSidebarVisibility.hidden.value.isEmpty()) open = false
                    },
                )
            }
            if (hidden.size > 1) {
                DesktopDropdownMenuDivider()
                DesktopDropdownMenuItem(
                    text = { Text(DesktopStrings["show_all", "Show all"]) },
                    leadingIcon = {
                        Icon(
                            Icons.Rounded.RemoveCircleOutline,
                            contentDescription = null,
                            tint = DesktopSecondary,
                            modifier = Modifier.size(16.dp),
                        )
                    },
                    onClick = {
                        DesktopSidebarVisibility.showAll()
                        open = false
                    },
                )
            }
        }
    }
}

@Composable
private fun DesktopBottomChrome(
    compact: Boolean,
    destination: DesktopDestination,
    song: Song?,
    isPlaying: Boolean,
    onDestinationSelected: (DesktopDestination) -> Unit,
    onExpand: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (compact && song != null) {
            DesktopMiniPlayer(
                song = song,
                isPlaying = isPlaying,
                onExpand = onExpand,
                onPlayPause = onPlayPause,
                onNext = onNext,
            )
        }
        DesktopFloatingNavigation(destination, onDestinationSelected)
    }
}

@Composable
private fun DesktopFloatingNavigation(
    destination: DesktopDestination,
    onDestinationSelected: (DesktopDestination) -> Unit,
) {
    val tabs = listOf(
        DesktopDestination.LISTEN_NOW to (BitChordIcons.Home to DesktopStrings["home", "Home"]),
        DesktopDestination.EXPLORE to (BitChordIcons.TabExplore to "New"),
        DesktopDestination.LIBRARY to (BitChordIcons.TabLibrary to "Library"),
        DesktopDestination.SEARCH to (BitChordIcons.TabSearch to "Search"),
    )
    val selected = tabs.firstOrNull { it.first == destination }?.first ?: DesktopDestination.LIBRARY
    val shape = RoundedCornerShape(percent = 50)
    Surface(
        modifier = Modifier
            .widthIn(max = 440.dp)
            .fillMaxWidth()
            .clip(shape)
            .desktopBarGlass(shape),
        shape = shape,
        color = Color.Transparent,
        tonalElevation = 0.dp,
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            tabs.forEach { (item, iconAndLabel) ->
                val isSelected = item == selected
                Column(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(percent = 50))
                        .background(if (isSelected) DesktopAccent.copy(alpha = 0.18f) else Color.Transparent)
                        .clickable { onDestinationSelected(item) }
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(iconAndLabel.first, iconAndLabel.second, tint = if (isSelected) DesktopAccent else DesktopSecondary, modifier = Modifier.size(20.dp))
                    Text(iconAndLabel.second, color = if (isSelected) Ink else DesktopSecondary, style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

@Composable
private fun DesktopMiniPlayer(
    song: Song,
    isPlaying: Boolean,
    onExpand: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
) {
    val shape = RoundedCornerShape(percent = 50)
    val scope = rememberCoroutineScope()
    val nextKickOffset = remember { Animatable(0f) }
    Row(
        Modifier
            .widthIn(max = 440.dp)
            .fillMaxWidth()
            .clip(shape)
            .desktopBarGlass(shape)
            .clickable(onClick = onExpand)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DesktopArtwork(song.thumbnailUrl, Modifier.size(40.dp).clip(RoundedCornerShape(8.dp)), px = ROW_ART_PX)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(song.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
            Text(song.artist, color = DesktopSecondary, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        IconButton(onClick = onPlayPause) {
            AnimatedContent(
                targetState = isPlaying,
                transitionSpec = {
                    (fadeIn(animationSpec = tween(140)) + scaleIn(initialScale = 0.45f, animationSpec = spring(dampingRatio = 0.42f, stiffness = 420f)))
                        .togetherWith(fadeOut(animationSpec = tween(100)) + scaleOut(targetScale = 0.45f, animationSpec = tween(100, easing = LinearEasing)))
                },
                label = "miniPlayerPlayPauseMorph",
            ) { playing ->
                Icon(
                    painter = painterResource(if (playing) SharedRes.drawable.ic_player_pause else SharedRes.drawable.ic_player_play),
                    contentDescription = if (playing) "Pause" else "Play",
                    tint = Ink,
                    modifier = Modifier.size(24.dp),
                )
            }
        }
        IconButton(
            onClick = {
                scope.launch {
                    nextKickOffset.snapTo(8f)
                    nextKickOffset.animateTo(0f, spring(dampingRatio = 0.55f, stiffness = 420f))
                }
                onNext()
            },
        ) {
            Icon(
                painter = painterResource(SharedRes.drawable.ic_player_next),
                contentDescription = DesktopStrings["widget_next", "Next"],
                tint = Ink,
                modifier = Modifier
                    .size(24.dp)
                    .graphicsLayer { translationX = nextKickOffset.value.dp.toPx() },
            )
        }
    }
}

@Composable
internal fun DesktopSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester = remember { FocusRequester() },
    onFocusChanged: (Boolean) -> Unit = {},
    placeholder: String = "Search",
) {
    val searchShape = RoundedCornerShape(percent = 50)
    var focused by remember { mutableStateOf(false) }
    Box(
        modifier
            .fillMaxWidth()
            .height(38.dp)
            .clip(searchShape)
            .background(DesktopBackground)
            .border(
                width = if (focused) 1.5.dp else 1.dp,
                color = if (focused) DesktopKeyColor.copy(alpha = 0.65f) else Ink.copy(alpha = 0.15f),
                shape = searchShape,
            )
            .clickable { focusRequester.requestFocus() }
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        BasicTextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(focusRequester)
                .onFocusChanged {
                    focused = it.isFocused
                    onFocusChanged(it.isFocused)
                }
                .onPreviewKeyEvent { event ->
                    if (event.type == KeyEventType.KeyDown && event.key == Key.Enter) {
                        onSearch()
                        true
                    } else {
                        false
                    }
                }
                .onKeyEvent { it.type == KeyEventType.KeyUp },
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyMedium.copy(color = Ink, fontSize = 13.sp),
            cursorBrush = SolidColor(DesktopKeyColor),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onSearch() }),
            decorationBox = { innerTextField ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        AppleIcons.Search,
                        contentDescription = null,
                        tint = DesktopSecondary,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Box(Modifier.weight(1f)) {
                        if (query.isBlank()) {
                            Text(placeholder, color = Ink.copy(alpha = 0.35f), fontSize = 13.sp, maxLines = 1)
                        }
                        innerTextField()
                    }
                }
            },
        )
    }
}

@Composable
private fun DesktopFrame(
    containerColor: Color,
    baseChromeColor: Color = containerColor,
    modifier: Modifier = Modifier,
    isNowPlaying: Boolean = false,
    /**
     * The open page's own colours, painted across the whole window rather than only the content
     * area, so the title bar, top bar and sidebar take their tint from the page they are framing
     * instead of staying a flat slab beside it.
     */
    /** Receives true when its solid base should be left clear for the system material. */
    backdrop: @Composable (transparentBase: Boolean) -> Unit,
    topBar: @Composable (Boolean) -> Unit,
    sidebar: @Composable () -> Unit,
    bottomBar: @Composable (Boolean) -> Unit,
    /** The column on the far side of the page — the lyrics or the queue, when one is open. */
    trailing: @Composable () -> Unit = {},
    overlay: @Composable () -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) {
    // Held out here rather than inside the constraints box.
    val haze = remember { HazeState() }
    // With a system material active, the window stays clear under its chrome. The app-background
    // preference decides whether the page and side column also stay clear or retain their solid
    // gray ground.
    val material by DesktopWindowBackdrop.active.collectAsState()
    val appBackground by DesktopWindowBackdrop.appBackground.collectAsState()
    val glass = material != DesktopBackdrop.OFF
    val materialBehindApp = glass && appBackground
    val maximized by DesktopWindowMode.maximized.collectAsState()
    val roundCorners = DesktopPlatform.isMac && !maximized
    val depthScale by animateFloatAsState(
        targetValue = if (isNowPlaying) 0.92f else 1f,
        animationSpec = spring(dampingRatio = 0.86f, stiffness = 300f),
        label = "shellDepthScale",
    )
    val depthAlpha by animateFloatAsState(
        targetValue = if (isNowPlaying) 0.55f else 1f,
        animationSpec = tween(durationMillis = if (isNowPlaying) 360 else 320),
        label = "shellDepthAlpha",
    )
    val depthActive = isNowPlaying || depthScale < 0.999f
    CompositionLocalProvider(LocalDesktopHaze provides haze) {
        Box(
            modifier
                .fillMaxSize()
                .then(if (roundCorners) Modifier.clip(RoundedCornerShape(10.dp)) else Modifier)
                .background(if (depthActive) Color.Black else Color.Transparent),
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = depthScale
                        scaleY = depthScale
                        alpha = depthAlpha
                        if (depthActive) {
                            shape = RoundedCornerShape(22.dp)
                            clip = true
                        }
                    }
                    .then(if (glass) Modifier else Modifier.background(containerColor)),
            ) {
            // Both sources of the same state: the chrome blurs the backdrop behind it, and the
            // floating bottom bar blurs the page scrolling under it.
            if (!glass) Box(Modifier.fillMaxSize().hazeSource(haze)) { backdrop(false) }

            BoxWithConstraints(Modifier.fillMaxSize()) {
                val compact = maxWidth < 980.dp
                val sidebarWidth = if (compact) 0.dp else 260.dp
                val captionStrip = DesktopPlatform.drawsOwnWindowFrame && !DesktopPlatform.isMac
                val stripInset = if (captionStrip && !compact) 32.dp else 0.dp

                // Main content layer: spans full window width under the overlay glass sidebar (`AppShell.tsx` lines 155-174).
                Box(Modifier.fillMaxSize()) {
                    Column(Modifier.fillMaxSize()) {
                        if (captionStrip && compact) {
                            DesktopTitleBarDragArea(
                                Modifier.fillMaxWidth().height(WINDOW_CAPTION_HEIGHT),
                            )
                        }
                        if (compact) topBar(compact)
                        Box(Modifier.fillMaxWidth().weight(1f)) {
                            val pageTint = LocalDesktopPageTint.current
                            Box(Modifier.fillMaxSize()) {
                                Box(
                                    Modifier
                                        .fillMaxSize()
                                        .hazeSource(haze)
                                        .background(containerColor),
                                ) {
                                    backdrop(false)
                                    val pageDark = pageTint?.dark ?: LocalDesktopDark.current
                                    val baseScheme = desktopColorScheme()
                                    val pageScheme = if (pageTint != null) {
                                        baseScheme.copy(
                                            background = pageTint.background,
                                            surface = pageTint.background,
                                            onBackground = pageTint.primaryText,
                                            onSurface = pageTint.primaryText,
                                            onSurfaceVariant = pageTint.secondaryText,
                                            outline = pageTint.divider,
                                            surfaceVariant = pageTint.quinary,
                                        )
                                    } else {
                                        baseScheme
                                    }
                                    Box(
                                        Modifier
                                            .fillMaxSize()
                                            .padding(start = sidebarWidth),
                                    ) {
                                        CompositionLocalProvider(
                                            LocalDesktopDark provides pageDark,
                                            LocalContentColor provides (pageTint?.primaryText ?: Ink),
                                        ) {
                                            MaterialTheme(colorScheme = pageScheme) {
                                                content(
                                                    PaddingValues(
                                                        start = 0.dp,
                                                        end = 0.dp,
                                                        top = stripInset,
                                                        // BitChord-PC: pb-[calc(var(--player-pill-height)+var(--player-bottom-offset)+40px)] = 116dp
                                                        bottom = if (compact) 128.dp else 116.dp,
                                                    ),
                                                )
                                            }
                                        }
                                    }
                                    // Fade page tint out into the app background as it approaches and passes under the sidebar (`AppShell.tsx` lines 166-170).
                                    if (!compact && pageTint != null) {
                                        val fadeBase = if (glass) DesktopBackground.copy(alpha = 0.72f) else DesktopBackground
                                        Box(
                                            Modifier
                                                .align(Alignment.CenterStart)
                                                .width(sidebarWidth)
                                                .fillMaxHeight()
                                                .background(
                                                    Brush.horizontalGradient(
                                                        0.000f to fadeBase,
                                                        0.120f to fadeBase,
                                                        0.175f to fadeBase.copy(alpha = fadeBase.alpha * 0.990f),
                                                        0.230f to fadeBase.copy(alpha = fadeBase.alpha * 0.962f),
                                                        0.285f to fadeBase.copy(alpha = fadeBase.alpha * 0.916f),
                                                        0.340f to fadeBase.copy(alpha = fadeBase.alpha * 0.854f),
                                                        0.395f to fadeBase.copy(alpha = fadeBase.alpha * 0.778f),
                                                        0.450f to fadeBase.copy(alpha = fadeBase.alpha * 0.691f),
                                                        0.505f to fadeBase.copy(alpha = fadeBase.alpha * 0.598f),
                                                        0.560f to fadeBase.copy(alpha = fadeBase.alpha * 0.500f),
                                                        0.615f to fadeBase.copy(alpha = fadeBase.alpha * 0.402f),
                                                        0.670f to fadeBase.copy(alpha = fadeBase.alpha * 0.309f),
                                                        0.725f to fadeBase.copy(alpha = fadeBase.alpha * 0.222f),
                                                        0.780f to fadeBase.copy(alpha = fadeBase.alpha * 0.146f),
                                                        0.835f to fadeBase.copy(alpha = fadeBase.alpha * 0.084f),
                                                        0.890f to fadeBase.copy(alpha = fadeBase.alpha * 0.038f),
                                                        0.945f to fadeBase.copy(alpha = fadeBase.alpha * 0.010f),
                                                        1.000f to Color.Transparent,
                                                    ),
                                                ),
                                        )
                                    }
                                }
                                Box(
                                    Modifier
                                        .align(Alignment.BottomCenter)
                                        .padding(start = sidebarWidth),
                                ) {
                                    bottomBar(compact)
                                }
                                // Overlay right-hand glass side panel (`SidePanel.tsx`: `absolute inset-y-0 right-0 z-(--z-web-chrome)`),
                                // suppressed when FullScreenPlayer is open (`!isNowPlaying`).
                                if (!isNowPlaying) {
                                    Box(
                                        Modifier
                                            .align(Alignment.CenterEnd)
                                            .fillMaxHeight(),
                                    ) {
                                        trailing()
                                    }
                                }
                            }
                            if (stripInset > 0.dp) {
                                DesktopTitleBarDragArea(
                                    Modifier.fillMaxWidth().height(32.dp),
                                )
                            }
                        }
                    }

                    // Overlay glass sidebar (`Sidebar.tsx`)
                    if (!compact) {
                        CompositionLocalProvider(
                            LocalDesktopPageTint provides null,
                            LocalContentColor provides Ink,
                        ) {
                            Box(Modifier.align(Alignment.CenterStart).fillMaxHeight()) {
                                sidebar()
                            }
                        }
                    }
                }
            }
            } // end depth-scaled shell
            overlay()

            if (DesktopPlatform.drawsOwnWindowFrame && !DesktopPlatform.isMac && !isNowPlaying) {
                SideEffect {
                    if (DesktopPlatform.isWindows) {
                        DesktopWindowsFrame.snapLayoutsAllowed = true
                        DesktopWindowsFrame.isNowPlaying = false
                    }
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(width = 132.dp, height = WINDOW_CAPTION_HEIGHT),
                    contentAlignment = Alignment.TopEnd,
                ) {
                    DesktopWindowsCaptionButtons(alpha = 1f)
                }
            } else if (DesktopPlatform.isWindows && isNowPlaying) {
                SideEffect {
                    DesktopWindowsFrame.snapLayoutsAllowed = false
                    DesktopWindowsFrame.isNowPlaying = true
                }
            }
            DesktopWindowResizeBorders()
        }
    }
}

/**
 * What [DesktopFrame] paints behind the window.
 *
 * [artworkUrl] is the page's lead artwork when it has one, and the mesh built from it is laid under
 * ink so a page of text stays readable over it.
 */
@Composable
private fun DesktopPageBackdrop(artworkUrl: String?, transparentBase: Boolean) {
    if (artworkUrl == null) {
        val gradient = LocalDesktopTheme.current?.gradient
        if (gradient != null && gradient.size >= 2) {
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(gradient)))
        }
        return
    }
    Box(Modifier.fillMaxSize()) {
        DesktopMesh(artworkUrl)
        val veil = InkGround
        val light = !LocalDesktopDark.current
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    listOf(
                        veil.copy(alpha = if (light) 0.72f else 0.30f),
                        veil.copy(alpha = if (light) 0.84f else 0.72f),
                        veil.copy(alpha = if (light) 0.90f else 0.88f),
                    ),
                ),
            ),
        )
    }
}

/** What the mesh is averaged from — coarse by design. */
/** Whether AutoPlay may offer a song this session has already played or suggested. */
internal const val KEY_DONT_REPEAT_SUGGESTIONS = "dont_repeat_suggestions"

internal const val KEY_LIBRARY_SORT = "library_sort"

/** Enough to scroll through, short of turning the shelf into the history page. */
/** The Library's "On device" cards — the phone's ids for the two folders, so their cards draw alike. */
private const val LOCAL_DOWNLOADS_ID = "local:downloads"
private const val LOCAL_MUSIC_ID = "local:all"
private const val LOCAL_PLAYLIST_PREFIX = "desktop-playlist:"



/**
 * An artist: their picture, the numbers under it, their top songs, and the carousels of what they
 * have released.
 */
/**
 * Exact port of BitChord-PC's `BackButton.tsx` (`36dp` circle, default `bg-quinary` or hero `overlay` smoky glass).
 */
@Composable
internal fun DesktopBackButton(
    onClick: () -> Unit,
    overlay: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val pressInteraction = remember { MutableInteractionSource() }
    val pressed by pressInteraction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.92f else 1f,
        animationSpec = tween(100),
        label = "backButtonScale",
    )
    val tint = LocalDesktopPageTint.current
    val artistIcon = LocalArtistIconColor.current
    val bg = when {
        overlay && hovered -> Color(0xAD36363C)
        overlay -> Color(0x8526262A)
        hovered -> tint?.quaternary ?: Ink.copy(alpha = 0.12f)
        else -> tint?.quinary ?: Ink.copy(alpha = 0.06f)
    }
    val glyph = if (overlay) (artistIcon ?: Color.White) else (tint?.primaryText ?: Ink)
    Box(
        modifier = modifier
            .size(36.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .background(bg)
            .then(if (overlay) Modifier.border(1.dp, Color.White.copy(alpha = 0.26f), CircleShape) else Modifier)
            .hoverable(interaction)
            .clickable(
                interactionSource = pressInteraction,
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
            contentDescription = DesktopStrings["back", "Back"],
            tint = glyph,
            modifier = Modifier.size(22.dp),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DesktopArtistPage(
    browseId: String,
    state: UiState<ArtistPage>,
    fallbackName: String,
    onBack: () -> Unit = {},
    onRetry: () -> Unit,
    onPlaySongs: (List<Song>, Int) -> Unit,
    onShuffle: (List<Song>) -> Unit,
    /** The ⋮ on a top song, or a right-click on it. */
    onOpenMenu: (Song) -> Unit,
    onShelfItemClick: (ShelfItem, String?) -> Unit,
    /** Null for a guest: a channel subscription is the account's. */
    onToggleSubscription: ((SubscriptionState) -> Unit)?,
    contentPadding: PaddingValues,
) {
    // Full-bleed hero starts at the very top of the window (ignoring top stripInset), matching ArtistPage.tsx!
    val heroPadding = PaddingValues(
        start = contentPadding.calculateStartPadding(LocalLayoutDirection.current),
        end = contentPadding.calculateEndPadding(LocalLayoutDirection.current),
        top = 0.dp,
        bottom = contentPadding.calculateBottomPadding(),
    )
    DesktopPageScaffold(heroPadding) {
        when (state) {
            UiState.Loading -> Box(Modifier.fillMaxSize()) {
                DesktopLoadingPage("Loading $fallbackName…")
            }
            is UiState.Error -> Box(Modifier.fillMaxSize()) {
                DesktopErrorPage(state.message, onRetry)
            }
            is UiState.Success -> {
                val artist = state.data
                val name = artist.name?.takeIf(String::isNotBlank) ?: fallbackName

                var appleArt by remember(browseId) {
                    mutableStateOf(AppleArtistArtRepository.cached(browseId))
                }
                LaunchedEffect(browseId, name, artist.songs.size) {
                    if (appleArt == null && artist.songs.isNotEmpty()) {
                        val loaded = AppleArtistArtRepository.artFor(browseId, name) {
                            AppleCatalogue.titlesOf(artist)
                        }
                        if (loaded != null) {
                            appleArt = loaded
                        }
                    }
                }

                val bannerUrl = appleArt?.heroUrl ?: artist.bannerUrl
                val hasBanner = !bannerUrl.isNullOrBlank()
                val displayArtUrl = if (hasBanner) bannerUrl else artist.thumbnailUrl
                val palette = rememberDesktopArtworkPalette(displayArtUrl ?: artist.thumbnailUrl)
                val top = artist.songs.take(MAX_ARTIST_SONGS)
                val latestRelease = remember(artist.sections) {
                    artist.sections
                        .flatMap { it.items }
                        .filter { it.videoId == null && !it.browseId.isNullOrBlank() && !it.browseId!!.startsWith("UC") }
                        .firstOrNull()
                }

                Box(Modifier.fillMaxSize()) {
                    LazyColumn(
                        contentPadding = pagePadding(bottom = 32.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        item(key = "artist-header") {
                            DesktopArtistBanner(
                                url = displayArtUrl,
                                isBanner = hasBanner,
                                appleArt = appleArt,
                                name = name,
                                audience = artist.monthlyListenerCount ?: artist.subscriberCountText,
                                subscription = artist.subscription,
                                onToggleSubscription = onToggleSubscription,
                                canPlay = top.isNotEmpty(),
                                onPlay = { if (top.isNotEmpty()) onPlaySongs(top, 0) },
                                onBack = onBack,
                            )
                        }
                        if (top.isNotEmpty()) {
                            item(key = "artist-top-songs") {
                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(top = 18.dp, bottom = 6.dp),
                                    verticalAlignment = Alignment.Top,
                                ) {
                                    if (latestRelease != null) {
                                        Column(
                                            Modifier
                                                .padding(start = DesktopPageGutter, end = 16.dp)
                                                .width(204.dp),
                                        ) {
                                            Text(
                                                text = "Latest Release",
                                                fontSize = 17.sp,
                                                lineHeight = 22.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = LocalDesktopPageTint.current?.primaryText ?: Ink,
                                                modifier = Modifier.padding(bottom = 12.dp, start = 7.dp),
                                            )
                                            DesktopShelfCard(
                                                item = latestRelease,
                                                onClick = { onShelfItemClick(it, "Latest Release") },
                                            )
                                        }
                                    }
                                    Column(Modifier.weight(1f)) {
                                        SectionTitle(DesktopStrings["top_songs", "Top Songs"])
                                        Spacer(Modifier.height(8.dp))
                                        BoxWithConstraints {
                                            val hoverPad = 6.dp
                                            val columnWidth = trackColumnWidth(maxWidth)
                                            ShelfRow(
                                                contentPadding = PaddingValues(
                                                    start = if (latestRelease != null) 0.dp else (DesktopPageGutter - hoverPad).coerceAtLeast(0.dp),
                                                    end = (DesktopPageGutter - hoverPad).coerceAtLeast(0.dp),
                                                ),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                items(top.withIndex().chunked(ARTIST_SONGS_PER_COLUMN)) { column ->
                                                    Column(Modifier.width(columnWidth + hoverPad * 2)) {
                                                        column.forEach { (index, song) ->
                                                            CompactTrackRow(
                                                                title = song.title,
                                                                subtitle = song.plays ?: song.artist,
                                                                thumbnailUrl = song.thumbnailUrl,
                                                                onClick = { onPlaySongs(top, index) },
                                                                onLongPress = { onOpenMenu(song) },
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        artist.sections.forEach { shelf ->
                            item(key = "artist-shelf-${shelf.title}") {
                                Box(Modifier.padding(top = 18.dp)) {
                                    DesktopShelf(shelf, onItemClick = onShelfItemClick)
                                }
                            }
                        }
                        val hasStats = artist.subscriberCountText != null || artist.monthlyListenerCount != null
                        val showAbout = !artist.description.isNullOrBlank() || hasStats
                        if (showAbout) {
                            item(key = "artist-about") {
                                DesktopArtistAboutCard(
                                    title = DesktopStrings["about_artist", "About"],
                                    text = artist.description?.takeIf(String::isNotBlank),
                                    subscriberCountText = artist.subscriberCountText,
                                    monthlyListenerCount = artist.monthlyListenerCount,
                                    palette = palette,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = DesktopPageGutter)
                                        .padding(top = 28.dp, bottom = 28.dp),
                                )
                            }
                        }
                        if (top.isEmpty() && artist.sections.isEmpty() && !showAbout) {
                            item {
                                DesktopEmptyPage(
                                    Icons.Rounded.Person,
                                    "Nothing to show for $name",
                                    "YouTube Music has no songs or releases on this page.",
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Full-bleed 1165/604 hero banner matching BitChord-PC's `ArtistPage.tsx`:
 * left & bottom gradient melt into active page tint, floating smoky glass Back button,
 * centered Artist Name + audience + 56dp key-colour circular Play button.
 */
@Composable
private fun DesktopArtistBanner(
    url: String?,
    isBanner: Boolean,
    appleArt: AppleArtistArt?,
    name: String,
    audience: String?,
    subscription: SubscriptionState?,
    onToggleSubscription: ((SubscriptionState) -> Unit)?,
    canPlay: Boolean,
    onPlay: () -> Unit,
    onBack: () -> Unit,
) {
    val pageTint = LocalDesktopPageTint.current
    val pageBg = pageTint?.background ?: DesktopBackground
    val playInteraction = remember { MutableInteractionSource() }
    val playHovered by playInteraction.collectIsHoveredAsState()
    val playScale by animateFloatAsState(
        targetValue = if (playHovered && canPlay) 1.05f else 1f,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 360f),
        label = "artistHeroPlayScale",
    )
    val animatedCanvas by DesktopPlayerSettings.animatedCanvas.collectAsState()

    Box(
        Modifier
            .fillMaxWidth()
            .aspectRatio(1165f / 604f)
            .heightIn(min = 340.dp, max = 560.dp)
            .clipToBounds(),
    ) {
        DesktopArtwork(
            url = url,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
            alignment = Alignment.TopCenter,
            px = if (isBanner) null else PLAYER_ART_PX,
        )
        val motionUrl = appleArt?.videoUrl?.takeIf { animatedCanvas }
        if (motionUrl != null) {
            CanvasArtworkPlayer(
                canvas = CanvasArtwork(
                    url = motionUrl,
                    source = CanvasSource.APPLE,
                ),
                isPlaying = true,
                contentMode = CanvasContentMode.CROP,
                alignPortraitTop = true,
                modifier = Modifier.fillMaxSize(),
            )
        }
        // Left edge melt into page tint so no hard vertical seam sits beside the sidebar (`ArtistPage.tsx` line 628)
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        0.00f to pageBg,
                        0.03f to pageBg.copy(alpha = 0.86f),
                        0.08f to pageBg.copy(alpha = 0.48f),
                        0.13f to pageBg.copy(alpha = 0.14f),
                        0.18f to Color.Transparent,
                    ),
                ),
        )
        // Bottom melt into page tint (`ArtistPage.tsx` line 633)
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.00f to Color.Black.copy(alpha = 0.14f),
                        0.45f to Color.Transparent,
                        0.80f to pageBg.copy(alpha = 0.72f),
                        1.00f to pageBg,
                    ),
                ),
        )

        DesktopBackButton(
            onClick = onBack,
            overlay = true,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(top = 18.dp, start = DesktopPageGutter),
        )

        if (subscription != null && onToggleSubscription != null) {
            val subInteraction = remember { MutableInteractionSource() }
            val subHovered by subInteraction.collectIsHoveredAsState()
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 52.dp, end = DesktopPageGutter)
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(if (subHovered) Color(0xAD36363C) else Color(0x8526262A))
                    .border(1.dp, Color.White.copy(alpha = 0.26f), CircleShape)
                    .hoverable(subInteraction)
                    .clickable { onToggleSubscription(subscription) },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (subscription.subscribed) BitChordIcons.Check else BitChordIcons.Plus,
                    contentDescription = if (subscription.subscribed) "Unsubscribe" else "Subscribe",
                    tint = Color.White,
                    modifier = Modifier.size(18.dp),
                )
            }
        }

        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(start = DesktopPageGutter, end = DesktopPageGutter, bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val logoUrl = appleArt?.logoUrl
            if (logoUrl != null) {
                DesktopArtwork(
                    url = logoUrl,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .heightIn(min = 48.dp, max = 112.dp)
                        .widthIn(max = 520.dp),
                )
            } else {
                Text(
                    text = name,
                    fontSize = 44.sp,
                    lineHeight = 48.sp,
                    fontWeight = FontWeight.Bold,
                    color = pageTint?.primaryText ?: Ink,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (!audience.isNullOrBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = audience,
                    fontSize = 12.sp,
                    lineHeight = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = pageTint?.secondaryText ?: DesktopSecondary,
                    maxLines = 1,
                )
            }
            Spacer(Modifier.height(12.dp))
            val playFill = if (appleArt != null) {
                appleArt.keyColor?.let(::Color) ?: if (pageTint?.dark != false) Color.White else Color(0xFF111111)
            } else {
                Color(0xFFFA233B)
            }
            val playGlyph = if (appleArt != null) Color(appleArt.background) else Color.White
            Box(
                Modifier
                    .size(56.dp)
                    .graphicsLayer {
                        scaleX = playScale
                        scaleY = playScale
                    }
                    .shadow(6.dp, CircleShape, ambientColor = Color.Black.copy(alpha = 0.35f))
                    .clip(CircleShape)
                    .background(playFill)
                    .hoverable(playInteraction)
                    .clickable(enabled = canPlay, onClick = onPlay),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = AppleIcons.Play,
                    contentDescription = "Play $name",
                    tint = playGlyph,
                    modifier = Modifier.size(26.dp),
                )
            }
        }
    }
}

/**
 * The artist page's "About the artist" section enclosed within a clean card at the bottom of the page,
 * matching the mobile design.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DesktopArtistAboutCard(
    title: String,
    text: String?,
    subscriberCountText: String?,
    monthlyListenerCount: String?,
    palette: DesktopArtworkPalette,
    modifier: Modifier = Modifier,
) {
    val shape = remember { RoundedCornerShape(20.dp) }
    var expanded by remember(text) { mutableStateOf(false) }
    var clipped by remember(text) { mutableStateOf(false) }
    val hasStats = subscriberCountText != null || monthlyListenerCount != null

    Column(
        modifier = modifier
            .clip(shape)
            .background(Ink.copy(alpha = 0.07f), shape)
            .border(1.dp, Ink.copy(alpha = 0.10f), shape)
            .padding(20.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = Ink,
        )

        if (hasStats) {
            Spacer(Modifier.height(14.dp))
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                subscriberCountText?.let {
                    DesktopStatChip(
                        icon = Icons.Rounded.Person,
                        text = DesktopStrings.format("subscribers", it.substringBefore(' '), fallback = "$it subscribers"),
                        palette = palette,
                    )
                }
                monthlyListenerCount?.let {
                    DesktopStatChip(
                        icon = Icons.Rounded.GraphicEq,
                        text = DesktopStrings.format("monthly_listeners", it.substringBefore(' '), fallback = "$it monthly listeners"),
                        palette = palette,
                    )
                }
            }
        }

        if (text != null) {
            Spacer(Modifier.height(if (hasStats) 14.dp else 12.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = DesktopSecondary,
                lineHeight = 22.sp,
                maxLines = if (expanded) Int.MAX_VALUE else 3,
                overflow = TextOverflow.Ellipsis,
                onTextLayout = { result -> if (!expanded) clipped = result.hasVisualOverflow },
                modifier = Modifier
                    .fillMaxWidth()
                    .animateContentSize()
                    .let { m -> if (clipped || expanded) m.clickable { expanded = !expanded } else m },
            )
            if (clipped || expanded) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (expanded) DesktopStrings["less", "Less"] else DesktopStrings["more", "More"],
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.primary,
                    modifier = Modifier
                        .clickable { expanded = !expanded }
                        .padding(vertical = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun DesktopStatChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
    palette: DesktopArtworkPalette,
) {
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(Ink.copy(alpha = 0.08f), CircleShape)
            .border(0.5.dp, Ink.copy(alpha = 0.14f), CircleShape)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = palette.primary,
            modifier = Modifier.size(15.dp),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Medium,
            color = Ink,
        )
    }
}

/** The artist page that is open, and the name to bill it under until it loads. */
/** The page an artist's tracks were started from. */
private fun artistSource(target: DesktopArtistTarget) =
    DesktopQueueSource(target.name, PlaybackSourceType.BROWSE, target.browseId)

/** The album or playlist a queue was started from. */
private fun collectionSource(collection: DesktopCollection) =
    DesktopQueueSource(collection.title, PlaybackSourceType.BROWSE, collection.browseId)

/** Where a queue was started from, for the player's "Playing from" caption. */
internal data class DesktopQueueSource(
    val title: String,
    val type: PlaybackSourceType,
    val id: String? = null,
)

/**
 * Where this row says it was played from, as the shared queue rules take it — the phone's
 * `play()` makes the same one from the first row of what it was handed.
 */
private fun Song.queueSource(): QueueSource = QueueSource(
    title = playbackSource ?: albumName ?: "Queue",
    type = playbackSourceType ?: PlaybackSourceType.QUEUE,
    id = playbackSourceId,
)

/** Stamps [source] onto a row, leaving one that already names its origin alone. */
private fun Song.withSource(source: DesktopQueueSource?): Song = when {
    source == null || playbackSource != null -> this
    else -> copy(
        playbackSource = source.title,
        playbackSourceType = source.type,
        playbackSourceId = source.id,
    )
}

private data class DesktopArtistTarget(val browseId: String, val name: String)

/** One place the window has been: which page, and whatever was open on it. */
private data class DesktopNavEntry(
    val destination: DesktopDestination,
    val artist: DesktopArtistTarget?,
    val collection: DesktopCollection?,
    val mood: MoodGenre?,
    val showAll: HomeShelf?,
    val replay: Boolean,
    val settings: DesktopSettingsPage?,
    val settingsCategory: DesktopSettingsCategory? = null,
) {
    /** What makes two entries the same place: an album that paged in more tracks has not moved. */
    val key: List<Any?>
        get() = listOf(destination, artist?.browseId, collection?.browseId, mood?.browseId, mood?.params, showAll?.title, replay, settings, settingsCategory)
}

/** Deep enough for any way back anyone takes; the oldest fall off. */
private const val NAV_HISTORY_LIMIT = 50

/** The strip at the head of the sidebar that holds the window's buttons and can be dragged by. */
private val SIDEBAR_CAPTION_HEIGHT = 34.dp


@Composable
private fun DesktopHistoryPage(
    history: List<Song>,
    onSongClick: (Song) -> Unit,
    onDownload: (Song) -> Unit,
    onAddToPlaylist: (Song) -> Unit,
    downloadedIds: Set<String>,
    downloadInProgress: Set<String>,
    contentPadding: PaddingValues,
    menu: (@Composable (Song) -> Unit)? = null,
) {
    DesktopPageScaffold(contentPadding) {
        val isCurrentRow = rememberPlayingRowMatcher(history)
        LazyColumn(
            contentPadding = pagePadding(start = DesktopPageGutter, end = DesktopPageGutter, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            item(key = "history-header") {
                Text(
                    text = DesktopStrings["recently_added", "Recently Added"],
                    fontSize = 34.sp,
                    lineHeight = 40.sp,
                    fontWeight = FontWeight.Bold,
                    color = Ink,
                    modifier = Modifier.padding(top = 32.dp, bottom = 14.dp),
                )
            }
            if (history.isEmpty()) item { DesktopEmptyPage(BitChordIcons.Clock, "Nothing played yet", "Songs you play will show up here.") }
            else items(history, key = Song::videoId) {
                DesktopSongRow(
                    song = it,
                    isCurrent = isCurrentRow(it),
                    liked = false,
                    onClick = onSongClick,
                    onToggleLike = null,
                    onDownload = onDownload,
                    onAddToPlaylist = onAddToPlaylist,
                    downloaded = it.videoId in downloadedIds,
                    downloadInProgress = it.videoId in downloadInProgress,
                    menu = menu,
                )
            }
        }
    }
}

@Composable
private fun DesktopDownloadsPage(
    downloads: List<Song>,
    onSongClick: (Song) -> Unit,
    contentPadding: PaddingValues,
    menu: (@Composable (Song) -> Unit)? = null,
) {
    DesktopLocalMusicPage(
        songs = downloads,
        onSongClick = onSongClick,
        contentPadding = contentPadding,
        menu = menu,
        title = DesktopStrings["downloads", "Downloads"],
        subtitle = DesktopStrings["d_available_offline", "Available offline"],
        emptyIcon = BitChordIcons.Download,
        emptyTitle = DesktopStrings["d_no_downloads", "No downloads"],
        emptyDescription = DesktopStrings["d_downloaded_songs_will_appear_here", "Downloaded songs will appear here."],
        persistenceKey = "downloaded",
    )
}

@Composable
private fun DesktopLocalMusicPage(
    songs: List<Song>,
    onSongClick: (Song) -> Unit,
    contentPadding: PaddingValues,
    title: String = "Local Music",
    subtitle: String = "Audio files found in Music and Downloads",
    emptyIcon: androidx.compose.ui.graphics.vector.ImageVector = BitChordIcons.MusicNote,
    emptyTitle: String = "No local music",
    emptyDescription: String = "Put audio files in your Music folder and reopen this page.",
    persistenceKey: String = "local",
    menu: (@Composable (Song) -> Unit)? = null,
) {
    val persistence = remember { DesktopPersistence() }
    val isLocalMusic = persistenceKey == "local"
    var selectedTab by remember(persistenceKey) { mutableStateOf(0) }
    var searchQuery by remember(persistenceKey) { mutableStateOf("") }
    var view by remember(persistenceKey) {
        mutableStateOf(
            if (persistence.string("${persistenceKey}_view", "LIST") == "GRID") {
                DesktopLibraryView.GRID
            } else {
                DesktopLibraryView.LIST
            },
        )
    }
    var sort by remember(persistenceKey) {
        mutableStateOf(
            runCatching {
                DesktopLibrarySort.valueOf(persistence.string("${persistenceKey}_sort", "TITLE_ASC"))
            }.getOrDefault(DesktopLibrarySort.TITLE_ASC),
        )
    }
    var drillDown by remember(persistenceKey) { mutableStateOf<LocalGroup?>(null) }
    var createOfflinePlaylistOpen by remember { mutableStateOf(false) }
    var newOfflinePlaylistName by remember { mutableStateOf("") }
    val offlinePlaylists by DesktopOfflinePlaylists.playlists.collectAsState()
    val folderId = if (isLocalMusic) LOCAL_MUSIC_ID else LOCAL_DOWNLOADS_ID
    val downloadedCollections = remember(songs, isLocalMusic) {
        if (isLocalMusic) emptyList() else DesktopDownloadManager.collectionsAmong(songs)
    }

    val filteredSongs = remember(songs, sort, searchQuery) {
        songs.sortedForDesktopLibrary(sort).filter { song ->
            searchQuery.isBlank() || song.title.contains(searchQuery, true) || song.artist.contains(searchQuery, true) ||
                song.albumName.orEmpty().contains(searchQuery, true)
        }
    }
    val albums = remember(folderId, songs, downloadedCollections, searchQuery) {
        LocalGroups.albumsOf(folderId, songs, downloadedCollections).filter { it.matchesSearch(searchQuery) }
    }
    val artists = remember(folderId, songs, searchQuery) {
        LocalGroups.artistsOf(folderId, songs).filter { it.matchesSearch(searchQuery) }
    }
    val folders = remember(folderId, songs, searchQuery) {
        LocalGroups.foldersOf(folderId, songs).filter { it.matchesSearch(searchQuery) }
    }
    val offlinePlaylistGroups = remember(offlinePlaylists, searchQuery) {
        offlinePlaylists.map { it.toGroup() }.filter { it.matchesSearch(searchQuery) }
    }
    val tabs = remember(isLocalMusic) {
        if (isLocalMusic) {
            listOf("Songs", "Albums", "Artists", "Folders", "Playlists")
        } else {
            listOf("Songs", "Albums", "Artists", "Folders")
        }
    }
    DesktopPageScaffold(contentPadding) {
        Column(Modifier.fillMaxSize()) {
            Text(
                text = title,
                fontSize = 34.sp,
                lineHeight = 40.sp,
                fontWeight = FontWeight.Bold,
                color = Ink,
                modifier = Modifier.padding(
                    start = DesktopPageGutter,
                    end = DesktopPageGutter,
                    top = 32.dp,
                    bottom = 14.dp,
                ),
            )
            Row(
                modifier = Modifier.padding(horizontal = DesktopPageGutter),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DesktopSearchField(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    onSearch = {},
                    modifier = Modifier.weight(1f),
                    placeholder = DesktopStrings["d_search_your_music", "Search your music"],
                )
                Spacer(Modifier.width(10.dp))
                if (isLocalMusic && selectedTab == 4) {
                    TextButton(onClick = {
                        newOfflinePlaylistName = ""
                        createOfflinePlaylistOpen = true
                    }) {
                        Icon(BitChordIcons.Plus, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(DesktopStrings["new_playlist", "New playlist"])
                    }
                }
                TextButton(onClick = {
                    sort = when (sort) {
                        DesktopLibrarySort.TITLE_ASC -> DesktopLibrarySort.TITLE_DESC
                        DesktopLibrarySort.TITLE_DESC -> DesktopLibrarySort.DATE_ADDED
                        DesktopLibrarySort.DATE_ADDED -> DesktopLibrarySort.DATE_MODIFIED
                        DesktopLibrarySort.DATE_MODIFIED -> DesktopLibrarySort.TITLE_ASC
                    }
                    persistence.saveString("${persistenceKey}_sort", sort.name)
                }) {
                    Text(sort.label())
                }
                IconButton(onClick = {
                    view = if (view == DesktopLibraryView.LIST) DesktopLibraryView.GRID else DesktopLibraryView.LIST
                    persistence.saveString("${persistenceKey}_view", view.name)
                }) {
                    Icon(if (view == DesktopLibraryView.LIST) BitChordIcons.GridView else BitChordIcons.ListView, "Change view")
                }
            }
            Spacer(Modifier.height(10.dp))
            PrimaryTabRow(
                selectedTabIndex = selectedTab.coerceIn(0, tabs.lastIndex),
                containerColor = Color.Transparent,
                modifier = Modifier.padding(horizontal = DesktopPageGutter),
            ) {
                tabs.forEachIndexed { index, label ->
                    Tab(
                        selected = selectedTab == index,
                        onClick = {
                            selectedTab = index
                            drillDown = null
                        },
                        text = { Text(label) },
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            if (songs.isEmpty() && !(isLocalMusic && selectedTab == 4 && offlinePlaylistGroups.isNotEmpty())) {
                DesktopEmptyPage(emptyIcon, emptyTitle, emptyDescription)
            } else if (drillDown != null) {
                val activeGroup = drillDown!!
                val groupSongs = remember(activeGroup, selectedTab) {
                    if (selectedTab == 1) activeGroup.songs.sortedForAlbum() else activeGroup.songs
                }
                Row(
                    modifier = Modifier.padding(horizontal = DesktopPageGutter),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = { drillDown = null }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, DesktopStrings["back", "Back"]) }
                    Column(Modifier.weight(1f)) {
                        Text(activeGroup.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                        if (activeGroup.subtitle.isNotBlank()) {
                            Text(activeGroup.subtitle, color = DesktopSecondary, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    // The likes kept here can be handed to the account, once there is one.
                    if (isLocalMusic && selectedTab == 4 && activeGroup.browseId.endsWith(DesktopOfflinePlaylists.LIKED_ID) &&
                        DesktopYouTubeAuth.isSignedIn && DesktopDeviceLikesImporter.eligible(activeGroup.songs).isNotEmpty()
                    ) {
                        var importOpen by remember { mutableStateOf(false) }
                        TextButton(onClick = { importOpen = true }) {
                            Text(DesktopStrings["device_likes_import_action", "Import to YouTube Music"], color = DesktopAccent)
                        }
                        if (importOpen) DesktopDeviceLikesDialog(activeGroup.songs) { importOpen = false }
                    }
                    if (isLocalMusic && selectedTab == 4 && !activeGroup.browseId.endsWith(DesktopOfflinePlaylists.LIKED_ID)) {
                        IconButton(onClick = {
                            DesktopOfflinePlaylists.delete(activeGroup.browseId)
                            drillDown = null
                        }) {
                            Icon(Icons.Rounded.Delete, DesktopStrings["delete", "Delete"], tint = DesktopSecondary)
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                DesktopLibrarySongContent(
                    songs = groupSongs,
                    view = view,
                    onSongClick = onSongClick,
                    menu = menu,
                    offlineLikes = isLocalMusic,
                    offlinePlaylists = offlinePlaylists,
                )
            } else when (selectedTab) {
                0 -> DesktopLibrarySongContent(
                    songs = filteredSongs,
                    view = view,
                    onSongClick = onSongClick,
                    menu = menu,
                    offlineLikes = isLocalMusic,
                    offlinePlaylists = offlinePlaylists,
                )
                1 -> DesktopLibraryGroupingContent(albums, view, circleArtwork = false, onGroupClick = { drillDown = it })
                2 -> DesktopLibraryGroupingContent(artists, view, circleArtwork = true, onGroupClick = { drillDown = it })
                3 -> DesktopLibraryGroupingContent(folders, view, circleArtwork = false, onGroupClick = { drillDown = it })
                else -> DesktopLibraryGroupingContent(offlinePlaylistGroups, view, circleArtwork = false, onGroupClick = { drillDown = it })
            }
        }
    }
    if (createOfflinePlaylistOpen) {
        DesktopAlertDialog(
            onDismissRequest = { createOfflinePlaylistOpen = false },
            title = { Text(DesktopStrings["new_playlist", "New playlist"]) },
            text = {
                OutlinedTextField(
                    value = newOfflinePlaylistName,
                    onValueChange = { newOfflinePlaylistName = it },
                    singleLine = true,
                    label = { Text(DesktopStrings["playlist_name", "Playlist name"]) },
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(
                    enabled = newOfflinePlaylistName.isNotBlank(),
                    onClick = {
                        DesktopOfflinePlaylists.create(newOfflinePlaylistName)
                        createOfflinePlaylistOpen = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DesktopAccent, contentColor = InkInverse),
                ) {
                    Text(DesktopStrings["create", "Create"])
                }
            },
            dismissButton = {
                TextButton(onClick = { createOfflinePlaylistOpen = false }) {
                    Text(DesktopStrings["cancel", "Cancel"])
                }
            },
        )
    }
}

private fun DesktopLibrarySort.label(): String = when (this) {
    DesktopLibrarySort.TITLE_ASC -> "A–Z"
    DesktopLibrarySort.TITLE_DESC -> "Z–A"
    DesktopLibrarySort.DATE_ADDED -> "Added"
    DesktopLibrarySort.DATE_MODIFIED -> "Modified"
}

@Composable
private fun DesktopLibrarySongContent(
    songs: List<Song>,
    view: DesktopLibraryView,
    onSongClick: (Song) -> Unit,
    menu: (@Composable (Song) -> Unit)? = null,
    offlineLikes: Boolean = false,
    offlinePlaylists: List<OfflinePlaylist> = emptyList(),
) {
    val likedOfflineIds = remember(offlinePlaylists) {
        offlinePlaylists.firstOrNull { it.isLiked }?.songs?.mapTo(HashSet(), Song::videoId).orEmpty()
    }
    if (songs.isEmpty()) {
        DesktopEmptyPage(BitChordIcons.Search, "No matching music", "Try a different search.")
    } else if (view == DesktopLibraryView.GRID) {
        val hoverPad = 6.dp
        val coverCorner = 12.dp
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 150.dp + hoverPad * 2),
            modifier = Modifier.fillMaxSize(),
            contentPadding = pagePadding(
                start = (DesktopPageGutter - hoverPad).coerceAtLeast(0.dp),
                end = (DesktopPageGutter - hoverPad).coerceAtLeast(0.dp),
                bottom = 32.dp,
            ),
            horizontalArrangement = Arrangement.spacedBy(0.dp),
            verticalArrangement = Arrangement.spacedBy((14.dp - hoverPad * 2).coerceAtLeast(0.dp)),
        ) {
            gridItems(songs, key = Song::videoId) { song ->
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(coverCorner + hoverPad))
                        .clickable { onSongClick(song) }
                        .padding(hoverPad),
                ) {
                    DesktopArtwork(song.thumbnailUrl, Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(coverCorner)))
                    Spacer(Modifier.height(7.dp))
                    Text(song.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
                    Text(song.artist, color = DesktopSecondary, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    } else {
        val isCurrentRow = rememberPlayingRowMatcher(songs)
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = pagePadding(start = DesktopPageGutter, end = DesktopPageGutter, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            items(songs, key = Song::videoId) { song ->
                DesktopSongRow(
                    song,
                    isCurrent = isCurrentRow(song),
                    liked = offlineLikes && (song.videoId in likedOfflineIds || DesktopOfflinePlaylists.isLiked(song)),
                    onClick = onSongClick,
                    onToggleLike = if (offlineLikes) ({ DesktopOfflinePlaylists.toggleLike(it) }) else null,
                    downloaded = song.localPath != null,
                    menu = menu,
                )
            }
        }
    }
}

@Composable
private fun DesktopLibraryGroupingContent(
    groups: List<LocalGroup>,
    view: DesktopLibraryView,
    circleArtwork: Boolean = false,
    onGroupClick: (LocalGroup) -> Unit,
) {
    val coverCorner = 12.dp
    val artShape = if (circleArtwork) CircleShape else RoundedCornerShape(coverCorner)
    if (groups.isEmpty()) {
        DesktopEmptyPage(BitChordIcons.Search, "Nothing here yet", "Music will be grouped as it is added.")
    } else if (view == DesktopLibraryView.GRID) {
        val hoverPad = 6.dp
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 150.dp + hoverPad * 2),
            modifier = Modifier.fillMaxSize(),
            contentPadding = pagePadding(
                start = (DesktopPageGutter - hoverPad).coerceAtLeast(0.dp),
                end = (DesktopPageGutter - hoverPad).coerceAtLeast(0.dp),
                bottom = 32.dp,
            ),
            horizontalArrangement = Arrangement.spacedBy(0.dp),
            verticalArrangement = Arrangement.spacedBy((14.dp - hoverPad * 2).coerceAtLeast(0.dp)),
        ) {
            gridItems(groups, key = { it.browseId }) { group ->
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(coverCorner + hoverPad))
                        .clickable { onGroupClick(group) }
                        .padding(hoverPad),
                ) {
                    if (group.browseId == DesktopOfflinePlaylists.PREFIX + DesktopOfflinePlaylists.LIKED_ID) {
                        DesktopDeviceLikedCover(Modifier.fillMaxWidth().height(150.dp).clip(artShape))
                    } else {
                        DesktopArtwork(group.thumbnailUrl, Modifier.fillMaxWidth().height(150.dp).clip(artShape))
                    }
                    Spacer(Modifier.height(7.dp))
                    Text(group.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
                    Text(group.subtitle.ifBlank { "${group.songs.size} songs" }, color = DesktopSecondary, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    } else {
        val hoverPad = 8.dp
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = pagePadding(
                start = (DesktopPageGutter - hoverPad).coerceAtLeast(0.dp),
                end = (DesktopPageGutter - hoverPad).coerceAtLeast(0.dp),
                bottom = 32.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            items(groups, key = { it.browseId }) { group ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(coverCorner + hoverPad))
                        .clickable { onGroupClick(group) }
                        .padding(hoverPad),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (group.browseId == DesktopOfflinePlaylists.PREFIX + DesktopOfflinePlaylists.LIKED_ID) {
                        DesktopDeviceLikedCover(Modifier.size(54.dp).clip(artShape))
                    } else {
                        DesktopArtwork(group.thumbnailUrl, Modifier.size(54.dp).clip(artShape))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(group.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
                        Text(group.subtitle.ifBlank { "${group.songs.size} songs" }, color = DesktopSecondary, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Icon(BitChordIcons.Play, DesktopStrings["open", "Open"], tint = DesktopSecondary)
                }
            }
        }
    }
}

/**
 * Settings presented with the phone app's 10 categories, held to the width the old card had.
 */
@Composable
private fun DesktopSettingsScreen(
    category: DesktopSettingsCategory?,
    onCategoryChange: (DesktopSettingsCategory?) -> Unit,
    query: String,
    onQueryChange: (String) -> Unit,
    listState: LazyListState,
    autoplay: Boolean,
    onAutoplayChange: (Boolean) -> Unit,
    automix: Boolean,
    onAutomixChange: (Boolean) -> Unit,
    automixOnSkip: Boolean,
    onAutomixOnSkipChange: (Boolean) -> Unit,
    automixSkipAlbums: Boolean,
    onAutomixSkipAlbumsChange: (Boolean) -> Unit,
    automixAnalyzeAlbums: Boolean,
    onAutomixAnalyzeAlbumsChange: (Boolean) -> Unit,
    automixPerformance: AutomixPerformanceMode,
    onAutomixPerformanceChange: (AutomixPerformanceMode) -> Unit,
    /** Apple-style Automix phrase length in bars: 0 = adaptive, 8 or 16 = fixed. */
    automixPhraseBars: Int,
    onAutomixPhraseBarsChange: (Int) -> Unit,
    shuffle: Boolean,
    onShuffleChange: (Boolean) -> Unit,
    repeatMode: DesktopRepeatMode,
    onRepeatModeChange: (DesktopRepeatMode) -> Unit,
    playbackSpeed: Float,
    onPlaybackSpeedChange: (Float) -> Unit,
    crossfadeSeconds: Int,
    onCrossfadeSecondsChange: (Int) -> Unit,
    animatedCanvas: Boolean,
    onAnimatedCanvasChange: (Boolean) -> Unit,
    spotifyCanvasReady: Boolean,
    onOpenSpotifyCanvasSetup: () -> Unit,
    dontRepeatSuggestions: Boolean,
    onDontRepeatSuggestionsChange: (Boolean) -> Unit,
    filterNonMusicAudio: Boolean,
    onFilterNonMusicAudioChange: (Boolean) -> Unit,
    onChooseLocalMusicFolder: (onChosen: () -> Unit) -> Unit,
    onLocalMusicFolderChanged: () -> Unit,
    syncedLyrics: Boolean,
    onSyncedLyricsChange: (Boolean) -> Unit,
    lyricsBlur: Boolean,
    onLyricsBlurChange: (Boolean) -> Unit,
    /** The sources that will actually be asked, in the order they are asked. */
    enabledLyricsSources: List<String>,
    onOpenLyricsSources: () -> Unit,
    onOpenTranslationLanguage: () -> Unit,
    onOpenEqualizer: () -> Unit,
    /** Opens the output-device picker. */
    onOpenAudioOutput: () -> Unit,
    /** Opens the listening-together party. */
    onOpenListenTogether: () -> Unit,
    showNerdStats: Boolean,
    onShowNerdStatsChange: (Boolean) -> Unit,
    fullBleedArtwork: Boolean,
    onFullBleedArtworkChange: (Boolean) -> Unit,
    legacyMeshGradient: Boolean,
    onLegacyMeshGradientChange: (Boolean) -> Unit,
    trayIconEnabled: Boolean,
    closeToTray: Boolean,
    onCloseToTrayChange: (Boolean) -> Unit,
    onTrayIconChange: (Boolean) -> Unit,
    spatialAudio: Boolean,
    onSpatialAudioChange: (Boolean) -> Unit,
    dolbyAtmos: Boolean,
    onDolbyAtmosChange: (Boolean) -> Unit,
    skipSilence: Boolean,
    onSkipSilenceChange: (Boolean) -> Unit,
    outputPrecision: String,
    onOutputPrecisionChange: (String) -> Unit,
    outputSummary: String,
    downloadQuality: String,
    onDownloadQualityChange: (String) -> Unit,
    audioQuality: DesktopAudioQuality,
    onAudioQualityChange: (DesktopAudioQuality) -> Unit,
    sleepAfterTrack: Boolean,
    sleepRemainingMs: Long?,
    onSleepTimerCycle: () -> Unit,
    offlineMode: Boolean = false,
    onOfflineModeChange: (Boolean) -> Unit = {},
    sourceConfigs: List<DesktopSourceConfig>,
    sourceStatus: Map<String, String>,
    onSourceEnabledChange: (DesktopSourceConfig, Boolean) -> Unit,
    onSaveSource: (DesktopSourceConfig) -> Unit,
    onRemoveSource: (DesktopSourceConfig) -> Unit,
    onMoveSource: (DesktopSourceConfig, Int) -> Unit,
    onTestSource: (DesktopSourceConfig) -> Unit,
    onOpenIntegrations: () -> Unit,
    onOpenLicenses: () -> Unit,
    onOpenColorThemes: () -> Unit,
    onOpenReplay: () -> Unit,
    onConfigureWebDav: () -> Unit = {},
    onConfigureSmb: () -> Unit = {},
    onOpenFeedback: () -> Unit = {},
    onOpenKeyboardShortcuts: () -> Unit = {},
) {
    var editingSource by remember { mutableStateOf<DesktopSourceConfig?>(null) }
    val sourceProbeKey = sourceConfigs
        .filter { it.kind.needsServer && it.isComplete }
        .joinToString { "${it.id}@${it.baseUrl}" }
    LaunchedEffect(sourceProbeKey) {
        sourceConfigs
            .filter { it.kind.needsServer && it.isComplete }
            .forEach(onTestSource)
    }
    DesktopSettingsPageFrame {
        Column(Modifier.fillMaxSize()) {
            val settingsQuery = query
            val searching = settingsQuery.isNotBlank()
            fun shows(cat: DesktopSettingsCategory) = category == cat || (category == null && searching)
            // Read strictly first — every word has to land. Only when that finds nothing is the
            // query read again, one level looser at a time (typos forgiven, then any one word),
            // so a near miss never crowds out an exact answer.
            val trimmedQuery = settingsQuery.trim()
            var loosened by remember { mutableStateOf<Pair<String, SettingsQuery.Level>?>(null) }
            val level = loosened?.takeIf { searching && it.first == trimmedQuery }?.second
                ?: SettingsQuery.Level.STRICT
            val parsedQuery = remember(trimmedQuery, level) { SettingsQuery(trimmedQuery, level) }
            val resultCount = remember { mutableIntStateOf(0) }
            LaunchedEffect(trimmedQuery, level, searching, resultCount.intValue) {
                if (searching && resultCount.intValue == 0 && level != SettingsQuery.Level.ANY) {
                    // Rows report in as they are drawn: give them a moment before reading looser.
                    delay(150)
                    loosened = trimmedQuery to SettingsQuery.Level.entries[level.ordinal + 1]
                }
            }
            /** One category's items, told which page they are on so a search can say where a hit lives. */
            fun LazyListScope.settingsItem(cat: DesktopSettingsCategory, content: @Composable () -> Unit) {
                item {
                    CompositionLocalProvider(
                        LocalSettingsCategory provides SettingsCategoryContext(cat, onOpen = onCategoryChange.takeIf { category == null }),
                    ) { content() }
                }
            }

            CompositionLocalProvider(
                LocalSettingsQuery provides parsedQuery,
                LocalSettingsSearching provides searching,
                LocalSettingsTally provides resultCount,
            ) {
            val activeListState = if (category == null || searching) {
                listState
            } else {
                remember(category) { LazyListState() }
            }
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                state = activeListState,
                contentPadding = PaddingValues(top = 32.dp, bottom = 120.dp),
            ) {
                item(key = "settings-header") {
                    Box(Modifier.fillMaxWidth().padding(bottom = 20.dp)) {
                        if (category == null) {
                            Text(
                                DesktopStrings["settings", "Settings"],
                                fontSize = 34.sp,
                                lineHeight = 40.sp,
                                fontWeight = FontWeight.Bold,
                                color = Ink,
                            )
                        } else {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                DesktopBackButton(onClick = { onCategoryChange(null) })
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    category.title(),
                                    fontSize = 30.sp,
                                    lineHeight = 36.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Ink,
                                )
                            }
                        }
                    }
                }
                item(key = "settings-search") {
                    DesktopSearchField(
                        query = settingsQuery,
                        onQueryChange = onQueryChange,
                        onSearch = {},
                        placeholder = DesktopStrings["settings_search_hint", "Search settings"],
                        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                    )
                }
                if (searching && resultCount.intValue > 0) {
                    item(key = "settings-search-summary") {
                        SettingsSearchSummary(count = resultCount.intValue, approximate = level != SettingsQuery.Level.STRICT)
                    }
                }
                if (category == null && !searching) {
                    item {
                        SettingsGroup {
                            SettingsNavigationRow(
                                title = DesktopStrings["account_integrations", "Account & integrations"],
                                subtitle = DesktopStrings["d_discord_rich_presence_last_fm_and_listenbrainz", "Discord rich presence, Last.fm and ListenBrainz"],
                                icon = Icons.Rounded.Person,
                                onClick = onOpenIntegrations,
                            )
                            SettingsDivider(indent = 36.dp)
                            SettingsNavigationRow(
                                title = DesktopStrings["listen_together", "Listen together"],
                                subtitle = DesktopStrings["listen_together_create_subtitle", "Start a party and share the code."],
                                icon = Icons.Rounded.Groups,
                                onClick = onOpenListenTogether,
                            )
                        }
                    }
                    item {
                        // Only where the server takes feedback; with how many answers are unread.
                        val feedbackAvailable by DesktopFeedback.available.collectAsState()
                        if (feedbackAvailable) {
                            val feedback by DesktopFeedback.center.state.collectAsState()
                            SettingsGroup {
                                SettingsNavigationRow(
                                    title = DesktopStrings["feedback_row", "Feedback and bug reports"],
                                    subtitle = if (feedback.unread > 0) {
                                        DesktopStrings["feedback_row_unread", "%d new"].format(feedback.unread)
                                    } else {
                                        DesktopStrings["feedback_settings_footer", "Tell the developer about a bug or an idea."]
                                    },
                                    icon = Icons.Rounded.Feedback,
                                    onClick = onOpenFeedback,
                                )
                            }
                        }
                    }
                    item {
                        DesktopSettingsCategoryList(onOpen = onCategoryChange)
                    }
                }

                if (shows(DesktopSettingsCategory.AUDIO_QUALITY)) settingsItem(DesktopSettingsCategory.AUDIO_QUALITY) {
                    SettingsGroup(DesktopStrings["audio_quality", "Audio quality"]) {
                        val sourcesHeading = DesktopStrings["sources_order_header", "Sources · tried in this order"]
                        val visibleConfigs = sourceConfigs.inSourceOrder()
                            .filterNot { it.kind == DesktopSourceKind.MONOCHROME }
                        val userAddedIds = visibleConfigs
                            .filter(DesktopSourceConfig::isUserAdded)
                            .map(DesktopSourceConfig::id)
                        visibleConfigs.forEachIndexed { index, config ->
                            if (!settingsRowVisible(sourcesHeading, config.displayName)) return@forEachIndexed
                            DesktopSourceSettingsRow(
                                position = index + 1,
                                config = config,
                                status = sourceStatus[config.id],
                                skippedByQuality = config.enabled && !audioQuality.permits(config.kind),
                                onEdit = if (config.kind.needsServer) {
                                    { editingSource = config }
                                } else null,
                                onToggle = if (config.kind == DesktopSourceKind.YOUTUBE) {
                                    null
                                } else {
                                    { onSourceEnabledChange(config, it) }
                                },
                                onMoveUp = if (userAddedIds.indexOf(config.id) > 0) {
                                    { onMoveSource(config, -1) }
                                } else null,
                                onMoveDown = if (userAddedIds.indexOf(config.id) in 0 until userAddedIds.lastIndex) {
                                    { onMoveSource(config, 1) }
                                } else null,
                            )
                            if (config.kind == DesktopSourceKind.TIDAL && config.enabled) {
                                DesktopTidalInstancesSection()
                            }
                        }
                        SettingsRow(
                            BitChordIcons.Plus,
                            "Add a source",
                            DesktopSourceKind.ADDON.detail,
                        ) {
                            editingSource = DesktopSourceConfig(
                                id = UUID.randomUUID().toString(),
                                kind = DesktopSourceKind.ADDON,
                            )
                        }
                        if (settingsRowVisible(DesktopStrings["audio_quality", "Audio quality"])) {
                            Column(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    DesktopAudioQuality.entries.forEach { rung ->
                                        FilterChip(
                                            colors = desktopChipColors(),
                                            selected = audioQuality == rung,
                                            onClick = { onAudioQualityChange(rung) },
                                            label = { Text(rung.label) },
                                        )
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    audioQuality.detail,
                                    color = DesktopSecondary,
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        }
                        val atmosSource = remember(sourceConfigs) { DesktopSourceRegistry.mayServeDolbyAtmos(sourceConfigs) }
                        val dolbyAtmosSupported = DesktopCodecs.supportsDolbyAtmos
                        val dolbyAtmosSubtitle = when {
                            !dolbyAtmosSupported -> DesktopStrings["dolby_atmos_unavailable", "This device can't play Atmos, so these songs play in their usual version"]
                            !atmosSource -> DesktopStrings["dolby_atmos_no_source", "Requires an enabled Addon or Custom Module supporting Atmos."]
                            else -> "Prefer an add-on's immersive mix and decode E-AC-3 with FFmpeg"
                        }
                        val dolbyAtmosBadge = DesktopStrings["dolby_atmos_needs_source", "NEEDS SOURCE"]
                            .takeIf { dolbyAtmosSupported && !atmosSource && dolbyAtmos }
                        SettingsToggle(
                            DesktopStrings["dolby_atmos", "Dolby Atmos"],
                            dolbyAtmosSubtitle,
                            dolbyAtmos && dolbyAtmosSupported,
                            badge = dolbyAtmosBadge,
                            onCheckedChange = { if (dolbyAtmosSupported) onDolbyAtmosChange(it) },
                        )
                        val persistence = remember { DesktopPersistence() }
                        var directSource by remember { mutableStateOf(persistence.directSourceStream()) }
                        SettingsToggle(
                            "Direct source stream",
                            "Stream directly from third-party sources without proxying",
                            directSource,
                            {
                                directSource = it
                                persistence.saveDirectSourceStream(it)
                            },
                        )
                        var losslessStart by remember { mutableStateOf(persistence.losslessFromStart()) }
                        SettingsToggle(
                            "Lossless from start",
                            "Always wait for the lossless stream to settle before starting playback",
                            losslessStart,
                            {
                                losslessStart = it
                                persistence.saveLosslessFromStart(it)
                            },
                        )
                        var losslessDowngrade by remember { mutableStateOf(persistence.losslessDowngrade()) }
                        SettingsToggle(
                            "Lossless stall recovery",
                            "Automatically fall back to standard stream if lossless stalls",
                            losslessDowngrade,
                            {
                                losslessDowngrade = it
                                persistence.saveLosslessDowngrade(it)
                            },
                        )
                        SettingsToggle(
                            "Offline mode",
                            "Only play songs that are saved or cached locally",
                            offlineMode,
                            onCheckedChange = onOfflineModeChange,
                        )
                        var slackSeconds by remember { mutableStateOf(persistence.upgradeLengthSlackSeconds()) }
                        Column(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
                            Text("Length slack for track matching (${slackSeconds}s)", style = MaterialTheme.typography.bodyLarge)
                            Text("Permitted duration difference when substituting alternative sources", color = DesktopSecondary, style = MaterialTheme.typography.bodySmall)
                            DesktopBareSlider(
                                value = slackSeconds.toFloat(),
                                onValueChange = {
                                    slackSeconds = it.roundToInt()
                                    persistence.saveUpgradeLengthSlackSeconds(slackSeconds)
                                },
                                valueRange = 0f..15f,
                                steps = 14,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }

                if (shows(DesktopSettingsCategory.PLAYBACK)) settingsItem(DesktopSettingsCategory.PLAYBACK) {
                    SettingsGroup(DesktopStrings["playback", "Playback"]) {
                        if (!automix) {
                            if (settingsRowVisible(DesktopStrings["crossfade", "Crossfade"])) {
                                Column(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
                                    Text(DesktopStrings["crossfade", "Crossfade"], style = MaterialTheme.typography.bodyLarge)
                                    Text(
                                        if (crossfadeSeconds == 0) "Off" else "${crossfadeSeconds}s",
                                        color = DesktopSecondary,
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                    DesktopBareSlider(
                                        value = crossfadeSeconds.toFloat(),
                                        onValueChange = { onCrossfadeSecondsChange(it.toInt()) },
                                        valueRange = 0f..12f,
                                        steps = 11,
                                    )
                                }
                            }
                        }
                        SettingsToggle(
                            DesktopStrings["automix", "Automix [BETA]"],
                            if (automix) {
                                "Calculates timing and blends transitions from the tracks"
                            } else {
                                "Automatically calculates transition timing without a slider"
                            },
                            automix,
                            onAutomixChange,
                        )
                        SettingsToggle(
                            DesktopStrings["automix_on_skip", "Automix on skip"],
                            DesktopStrings[
                                "automix_on_skip_subtitle",
                                "When you skip ahead, mix into the next song over ~15s instead of cutting",
                            ],
                            automixOnSkip,
                            onAutomixOnSkipChange,
                        )
                        if (automix) {
                            SettingsToggle(
                                DesktopStrings["automix_skip_albums", "Don't mix within an album"],
                                DesktopStrings["automix_skip_albums_subtitle", "Album tracks play straight through; what follows still mixes"],
                                automixSkipAlbums,
                                onAutomixSkipAlbumsChange,
                            )
                            if (automixSkipAlbums) {
                                SettingsToggle(
                                    DesktopStrings["automix_analyze_albums", "Analyze within albums"],
                                    DesktopStrings["automix_analyze_albums_subtitle", "Keeps analyzing album tracks, so a mix is ready the moment you allow it"],
                                    automixAnalyzeAlbums,
                                    onAutomixAnalyzeAlbumsChange,
                                )
                            }
                            val phraseTitle = DesktopStrings["automix_phrase_length", "Automix phrase length"]
                            val phraseSubtitle =
                                DesktopStrings["automix_phrase_length_subtitle", "Blend over a fixed number of bars, beat-aligned"]
                            if (settingsRowVisible(phraseTitle, phraseSubtitle)) {
                                Column(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
                                    Text(phraseTitle, fontWeight = FontWeight.Medium)
                                    Text(
                                        phraseSubtitle,
                                        color = DesktopSecondary,
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                    Spacer(Modifier.height(10.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        listOf(0, 8, 16).forEach { bars ->
                                            FilterChip(
                                                colors = desktopChipColors(),
                                                selected = automixPhraseBars == bars,
                                                onClick = { onAutomixPhraseBarsChange(bars) },
                                                label = { Text(phraseBarsLabel(bars)) },
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        phraseBarsDetail(automixPhraseBars),
                                        color = DesktopSecondary,
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                }
                            }
                        }
                        if (automix) {
                            if (settingsRowVisible(DesktopStrings["automix_performance", "Automix performance"], DesktopStrings["automix_performance_subtitle", "Sets how much CPU background analysis may use"])) {
                                Column(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
                                    Text(DesktopStrings["automix_performance", "Automix performance"], fontWeight = FontWeight.Medium)
                                    Text(
                                        DesktopStrings["automix_performance_subtitle", "Sets how much CPU background analysis may use"],
                                        color = DesktopSecondary,
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                    Spacer(Modifier.height(10.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        AutomixPerformanceMode.entries.forEach { mode ->
                                            FilterChip(
                                                colors = desktopChipColors(),
                                                selected = automixPerformance == mode,
                                                onClick = { onAutomixPerformanceChange(mode) },
                                                label = { Text(mode.label()) },
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        automixPerformance.detail(),
                                        color = DesktopSecondary,
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                }
                            }
                        }
                        SettingsToggle(
                            DesktopStrings["autoplay", "Autoplay"],
                            DesktopStrings["d_keep_the_music_going_with_similar_songs", "Keep the music going with similar songs"],
                            autoplay,
                            onAutoplayChange,
                        )
                        SettingsToggle(
                            DesktopStrings["d_dont_repeat_songs_in_current_session", "Don’t repeat songs in current session"],
                            DesktopStrings["d_autoplay_wont_suggest_a_song_already_played_or_suggested", "AutoPlay won’t suggest a song already played or suggested this session"],
                            dontRepeatSuggestions,
                            onDontRepeatSuggestionsChange,
                        )
                        SettingsToggle(
                            DesktopStrings["skip_silence", "Skip silence"],
                            DesktopStrings["d_shorten_long_gaps_rather_than_playing_them_out", "Shorten long gaps rather than playing them out"],
                            skipSilence,
                            onSkipSilenceChange,
                        )
                        SettingsToggle(
                            DesktopStrings["shuffle", "Shuffle"],
                            DesktopStrings["d_mix_the_order_of_the_current_queue", "Mix the order of the current queue"],
                            shuffle,
                            onShuffleChange,
                        )
                        SettingsRow(
                            BitChordIcons.Repeat,
                            DesktopStrings["d_repeat", "Repeat"],
                            "${repeatMode.label()} · Tap to change",
                        ) { onRepeatModeChange(repeatMode.next()) }
                        SettingsRow(
                            Icons.Rounded.Tune,
                            DesktopStrings["d_playback_speed", "Playback speed"],
                            "${"%.2f".format(playbackSpeed)}×",
                        ) {
                            val next = when {
                                playbackSpeed < 0.76f -> 1.0f
                                playbackSpeed < 1.01f -> 1.25f
                                playbackSpeed < 1.26f -> 1.5f
                                playbackSpeed < 1.51f -> 2.0f
                                else -> 0.5f
                            }
                            onPlaybackSpeedChange(next)
                        }
                        SettingsRow(
                            Icons.Rounded.Bedtime,
                            "Sleep timer",
                            when {
                                sleepRemainingMs != null -> "${formatSleepTimer(sleepRemainingMs)} until playback pauses"
                                sleepAfterTrack -> "Pausing when this song ends"
                                else -> "Pause playback after a while"
                            },
                        ) { onSleepTimerCycle() }
                    }
                }

                if (shows(DesktopSettingsCategory.SOUND)) settingsItem(DesktopSettingsCategory.SOUND) {
                    SettingsGroup(DesktopStrings["settings_sound", "Sound"]) {
                        val eqOn by DesktopEqualizerSettings.enabled.collectAsState()
                        SettingsNavigationRow(
                            title = DesktopStrings["equalizer", "Equalizer"],
                            subtitle = if (eqOn) {
                                DesktopStrings["equalizer_subtitle", "Tone, seven bands and balance"]
                            } else {
                                DesktopStrings["d_off", "Off"]
                            },
                            icon = Icons.Rounded.Tune,
                            onClick = onOpenEqualizer,
                        )
                        SettingsToggle(
                            DesktopStrings["spatial_audio", "Spatial audio"],
                            DesktopStrings["spatial_audio_subtitle", "Widens stereo tracks for a more immersive feel"],
                            spatialAudio,
                            onSpatialAudioChange,
                        )
                    }
                }

                if (shows(DesktopSettingsCategory.OUTPUT)) settingsItem(DesktopSettingsCategory.OUTPUT) {
                    SettingsGroup(DesktopStrings["settings_output_dac", "Output and DAC"]) {
                        SettingsNavigationRow(
                            title = DesktopStrings["pipeline_output_device", "Output device"],
                            subtitle = DesktopAudioDevices.label(),
                            icon = Icons.Rounded.Headphones,
                            onClick = onOpenAudioOutput,
                        )
                        if (settingsRowVisible(DesktopStrings["d_output_precision", "Output precision"])) {
                            Column(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf("PCM_16" to "16-bit PCM", "FLOAT_32" to "32-bit float").forEach { (value, label) ->
                                        FilterChip(
                                            colors = desktopChipColors(),
                                            selected = outputPrecision == value,
                                            onClick = { onOutputPrecisionChange(value) },
                                            label = { Text(label) },
                                        )
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    "Playing at $outputSummary",
                                    color = DesktopSecondary,
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        }
                        if (settingsRowVisible("Audio pipeline", outputSummary)) {
                            Column(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
                                Text("Audio pipeline", style = MaterialTheme.typography.bodyLarge)
                                Text("Output: $outputSummary", color = DesktopSecondary, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }

                if (shows(DesktopSettingsCategory.APPEARANCE)) settingsItem(DesktopSettingsCategory.APPEARANCE) {
                    SettingsGroup(DesktopStrings["appearance", "Appearance"]) {
                        val themeMode by DesktopAppearanceSettings.themeMode.collectAsState()
                        val themeTitle = DesktopStrings["theme", "Theme"]
                        val themeLabel: (DesktopThemeMode) -> String = {
                            when (it) {
                                DesktopThemeMode.SYSTEM -> DesktopStrings["system", "System"]
                                DesktopThemeMode.LIGHT -> DesktopStrings["light", "Light"]
                                DesktopThemeMode.DARK -> DesktopStrings["dark", "Dark"]
                            }
                        }
                        val colorThemeId by DesktopAppearanceSettings.colorThemeId.collectAsState()
                        val customColorThemes by DesktopAppearanceSettings.customColorThemes.collectAsState()
                        val colorTheme = remember(colorThemeId, customColorThemes) {
                            ColorThemes.resolve(colorThemeId, customColorThemes)
                        }
                        val themeSummary = "${colorTheme.displayName()} · ${themeLabel(themeMode)}"
                        if (settingsRowVisible(themeTitle, themeSummary)) {
                            Column(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
                                // The colour themes open from the row; the mode stays one click away below it.
                                Row(
                                    Modifier.fillMaxWidth().desktopRowClickable(onClick = onOpenColorThemes),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(themeTitle, fontWeight = FontWeight.Medium)
                                        Text(themeSummary, color = DesktopSecondary, style = MaterialTheme.typography.bodySmall)
                                    }
                                    ThemeSwatch(
                                        colorTheme.palette(LocalDesktopDark.current),
                                        Modifier
                                            .size(width = 30.dp, height = 36.dp)
                                            .clip(RoundedCornerShape(7.dp))
                                            .border(0.5.dp, Ink.copy(alpha = 0.15f), RoundedCornerShape(7.dp)),
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Icon(
                                        BitChordIcons.ChevronRight,
                                        null,
                                        tint = DesktopSecondary.copy(alpha = 0.7f),
                                        modifier = Modifier.size(19.dp),
                                    )
                                }
                                Spacer(Modifier.height(10.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    DesktopThemeMode.entries.forEach { option ->
                                        FilterChip(
                                            colors = desktopChipColors(),
                                            selected = themeMode == option,
                                            onClick = { DesktopAppearanceSettings.setThemeMode(option) },
                                            label = { Text(themeLabel(option)) },
                                        )
                                    }
                                }
                            }
                        }
                        val selectedFont by DesktopAppearanceSettings.appFont.collectAsState()
                        val fontTitle = DesktopStrings["font", "Font"]
                        val fontSubtitle = selectedFont.label
                        if (settingsRowVisible(fontTitle, fontSubtitle)) {
                            Column(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
                                Text(fontTitle, fontWeight = FontWeight.Medium)
                                Text(fontSubtitle, color = DesktopSecondary, style = MaterialTheme.typography.bodySmall)
                                Spacer(Modifier.height(10.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    DesktopAppFont.entries.forEach { option ->
                                        FilterChip(
                                            colors = desktopChipColors(),
                                            selected = selectedFont == option,
                                            onClick = { DesktopAppearanceSettings.setAppFont(option) },
                                            label = { Text(option.label) },
                                        )
                                    }
                                }
                            }
                        }
                        if (DesktopWindowBackdrop.available) {
                            val ambientBackdrop by DesktopAppearanceSettings.ambientBackdrop.collectAsState()
                            SettingsToggle(
                                DesktopStrings["d_ambient_backdrop", "Ambient artwork glow"],
                                DesktopStrings[
                                    "d_ambient_backdrop_subtitle",
                                    "Diffuse current song artwork colors under the window glass",
                                ],
                                ambientBackdrop,
                                DesktopAppearanceSettings::setAmbientBackdrop,
                            )
                        }
                    }
                }

                if (shows(DesktopSettingsCategory.PLAYER)) settingsItem(DesktopSettingsCategory.PLAYER) {
                    SettingsGroup(DesktopStrings["settings_player", "Player"]) {
                        SettingsToggle(
                            DesktopStrings["full_screen_cover_art", "Full-screen cover art"],
                            DesktopStrings["full_screen_cover_art_subtitle", "Runs the cover to the edges of the player instead of a square sleeve"],
                            fullBleedArtwork,
                            onFullBleedArtworkChange,
                        )
                        SettingsToggle(
                            DesktopStrings["legacy_mesh_gradient", "Legacy mesh gradient"],
                            DesktopStrings["d_use_the_older_blob_backdrop_behind_the_player", "Use the older blob backdrop behind the player"],
                            legacyMeshGradient,
                            onLegacyMeshGradientChange,
                        )
                        SettingsToggle(
                            DesktopStrings["d_animated_canvas", "Animated canvas"],
                            DesktopStrings["d_show_motion_artwork_when_it_is_available", "Show motion artwork when it is available"],
                            animatedCanvas,
                            onAnimatedCanvasChange,
                        )
                        if (animatedCanvas) {
                            SettingsNavigationRow(
                                title = DesktopStrings["spotify_canvas_setup", "Spotify Canvas setup"],
                                subtitle = if (spotifyCanvasReady) {
                                    "Connected"
                                } else {
                                    "To use Spotify Canvas, provide your Spotify sp_dc cookie."
                                },
                                onClick = onOpenSpotifyCanvasSetup,
                            )
                        }
                        var prioritizeCanvas by remember { mutableStateOf(DesktopPersistence().prioritizeSpotifyCanvas()) }
                        SettingsToggle(
                            "Prioritize Spotify Canvas",
                            "Show looping video canvas over artist backdrops when available",
                            prioritizeCanvas,
                            {
                                prioritizeCanvas = it
                                DesktopPersistence().savePrioritizeSpotifyCanvas(it)
                            },
                        )

                        var autoHideCanvas by remember { mutableStateOf(DesktopPersistence().spotifyCanvasAutoHide()) }
                        SettingsToggle(
                            "Auto-hide Canvas on Pause",
                            "Hide canvas video and restore album artwork when playback is paused",
                            autoHideCanvas,
                            {
                                autoHideCanvas = it
                                DesktopPersistence().saveSpotifyCanvasAutoHide(it)
                            },
                        )
                        var signaturesEnabled by remember { mutableStateOf(DesktopPersistence().artistSignaturesEnabled()) }
                        var signaturesUrl by remember { mutableStateOf(DesktopPersistence().artistSignaturesApiEndpoint()) }
                        var editingSignaturesUrl by remember { mutableStateOf(false) }

                        SettingsToggle(
                            "Artist signatures",
                            if (signaturesUrl.isNotBlank()) "Handwritten signatures enabled ($signaturesUrl)" else "Show handwritten artist signatures from custom API",
                            signaturesEnabled,
                            {
                                signaturesEnabled = it
                                DesktopPersistence().saveArtistSignaturesEnabled(it)
                            },
                        )
                        if (signaturesEnabled) {
                            SettingsRow(
                                Icons.Rounded.Edit,
                                "Signatures API URL",
                                signaturesUrl.ifBlank { "Set custom artist-signature API endpoint" },
                            ) {
                                editingSignaturesUrl = true
                            }
                        }
                        if (editingSignaturesUrl) {
                            var draftUrl by remember { mutableStateOf(signaturesUrl) }
                            DesktopAlertDialog(
                                onDismissRequest = { editingSignaturesUrl = false },
                                title = { Text("Artist Signatures API") },
                                text = {
                                    Column {
                                        Text("Enter your custom artist-signature API URL:")
                                        Spacer(Modifier.height(8.dp))
                                        OutlinedTextField(
                                            value = draftUrl,
                                            onValueChange = { draftUrl = it },
                                            singleLine = true,
                                            placeholder = { Text("https://...") },
                                        )
                                    }
                                },
                                confirmButton = {
                                    TextButton(onClick = {
                                        signaturesUrl = draftUrl.trim()
                                        DesktopPersistence().saveArtistSignaturesApiEndpoint(draftUrl)
                                        editingSignaturesUrl = false
                                    }) { Text("Save") }
                                },
                                dismissButton = {
                                    TextButton(onClick = { editingSignaturesUrl = false }) { Text("Cancel") }
                                },
                            )
                        }
                        val hideVolumeBar by DesktopAppearanceSettings.hideVolumeBar.collectAsState()
                        SettingsToggle(
                            DesktopStrings["hide_volume_bar", "Hide volume bar"],
                            DesktopStrings["hide_volume_bar_subtitle", "Removes the volume slider from the main player"],
                            hideVolumeBar,
                            DesktopAppearanceSettings::setHideVolumeBar,
                        )
                        val showQueueHistory by DesktopAppearanceSettings.showQueueHistory.collectAsState()
                        SettingsToggle(
                            DesktopStrings["show_queue_history", "Show queue history"],
                            DesktopStrings["show_queue_history_subtitle", "Shows tracks already played above the current song in the queue"],
                            showQueueHistory,
                            DesktopAppearanceSettings::setShowQueueHistory,
                        )
                    }
                }

                if (shows(DesktopSettingsCategory.LYRICS)) settingsItem(DesktopSettingsCategory.LYRICS) {
                    SettingsGroup(DesktopStrings["settings_lyrics", "Lyrics"]) {
                        SettingsToggle(
                            DesktopStrings["synced_lyrics", "Synced lyrics"],
                            DesktopStrings["synced_lyrics_subtitle", "Lights up the words on the player as they're sung"],
                            syncedLyrics,
                            onSyncedLyricsChange,
                        )
                        if (syncedLyrics) {
                            val lyricAboveScrubber by DesktopAppearanceSettings.lyricAboveScrubber.collectAsState()
                            SettingsToggle(
                                DesktopStrings["lyric_above_scrubber", "Lyric above scrubber"],
                                DesktopStrings["lyric_above_scrubber_subtitle", "Shows the current synced lyric line above the playback bar"],
                                lyricAboveScrubber,
                                DesktopAppearanceSettings::setLyricAboveScrubber,
                            )
                            SettingsToggle(
                                DesktopStrings["d_blur_unfocused_lyrics", "Blur unfocused lyrics"],
                                DesktopStrings["d_keeps_the_spotlight_on_the_current_line", "Keeps the spotlight on the current line"],
                                lyricsBlur,
                                onLyricsBlurChange,
                            )
                            SettingsNavigationRow(
                                title = DesktopStrings["lyrics_sources", "Lyrics sources"],
                                subtitle = enabledLyricsSources
                                    .joinToString(", ")
                                    .ifEmpty { "None. Lyrics will not be fetched." },
                                onClick = onOpenLyricsSources,
                            )
                            val translationLanguage by DesktopTranslationSetting.language.collectAsState()
                            SettingsNavigationRow(
                                title = DesktopStrings["translation_language", "Translation language"],
                                subtitle = DesktopTranslationSetting.describe(translationLanguage),
                                onClick = onOpenTranslationLanguage,
                            )
                            var prioritizeSyllables by remember { mutableStateOf(DesktopPersistence().prioritizeSyllableSync()) }
                            SettingsToggle(
                                "Prioritize syllable-synced lyrics",
                                "Prefer word-by-word and karaoke timestamps over full-line timings",
                                prioritizeSyllables,
                                {
                                    prioritizeSyllables = it
                                    DesktopPersistence().savePrioritizeSyllableSync(it)
                                },
                            )
                        }
                    }
                }

                if (shows(DesktopSettingsCategory.EFFECTS_PERFORMANCE)) settingsItem(DesktopSettingsCategory.EFFECTS_PERFORMANCE) {
                    SettingsGroup(DesktopStrings["settings_effects_performance", "Effects and performance"]) {
                        val reduceAnimation by DesktopAppearanceSettings.reduceAnimation.collectAsState()
                        SettingsToggle(
                            DesktopStrings["reduce_animation", "Reduce animation"],
                            DesktopStrings["reduce_animation_subtitle", "Simpler transitions and motion across the app"],
                            reduceAnimation,
                            DesktopAppearanceSettings::setReduceAnimation,
                        )
                        val reduceDynamicBlur by DesktopAppearanceSettings.reduceDynamicBlur.collectAsState()
                        SettingsToggle(
                            DesktopStrings["reduce_dynamic_blur", "Reduce dynamic blur"],
                            DesktopStrings["reduce_dynamic_blur_subtitle", "Swaps frosted glass for solid fills across the app"],
                            reduceDynamicBlur,
                            DesktopAppearanceSettings::setReduceDynamicBlur,
                        )
                    }
                }

                if (shows(DesktopSettingsCategory.DOWNLOADS)) settingsItem(DesktopSettingsCategory.DOWNLOADS) {
                    SettingsGroup(DesktopStrings["downloads", "Downloads"]) {
                        var downloadFolderLabel by remember { mutableStateOf(DesktopDownloadManager.folderLabel()) }
                        var hasCustomDownloadFolder by remember { mutableStateOf(DesktopDownloadManager.customFolder() != null) }
                        var autoDownloadPlaylists by remember { mutableStateOf(DesktopPersistence().autoDownloadPlaylists()) }
                        if (settingsRowVisible(DesktopStrings["download_quality", "Download quality"])) {
                            Column(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
                                Text(DesktopStrings["download_quality", "Download quality"], fontWeight = FontWeight.Medium)
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf("STANDARD" to "Standard", "HIGH" to "High", "LOSSLESS" to "Lossless").forEach { (value, label) ->
                                        FilterChip(
                                            colors = desktopChipColors(),
                                            selected = downloadQuality == value,
                                            onClick = { onDownloadQualityChange(value) },
                                            label = { Text(label) },
                                        )
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    when (downloadQuality) {
                                        "LOSSLESS" -> "Lossless audio when available from add-on sources (~900 kbps)"
                                        "HIGH" -> "High quality AAC / Opus (~256 kbps)"
                                        else -> "Standard quality (~128 kbps)"
                                    },
                                    color = DesktopSecondary,
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        }
                        SettingsRow(
                            Icons.Rounded.Folder,
                            DesktopStrings["download_folder", "Download folder"],
                            downloadFolderLabel,
                        ) {
                            DesktopDownloadManager.chooseFolder()?.let { chosen ->
                                DesktopDownloadManager.setFolder(chosen)
                                downloadFolderLabel = DesktopDownloadManager.folderLabel()
                                hasCustomDownloadFolder = DesktopDownloadManager.customFolder() != null
                            }
                        }
                        if (hasCustomDownloadFolder) {
                            SettingsRow(
                                BitChordIcons.Download,
                                DesktopStrings["use_default_download_folder", "Use default download folder"],
                                "~/Music/BitChord",
                            ) {
                                DesktopDownloadManager.setFolder(null)
                                downloadFolderLabel = DesktopDownloadManager.folderLabel()
                                hasCustomDownloadFolder = false
                            }
                        }
                        SettingsToggle(
                            DesktopStrings["auto_download_playlists", "Auto-download playlists"],
                            DesktopStrings[
                                "auto_download_playlists_subtitle",
                                "Automatically download new songs added to playlists you have already downloaded",
                            ],
                            autoDownloadPlaylists,
                            { enabled ->
                                autoDownloadPlaylists = enabled
                                DesktopPersistence().saveAutoDownloadPlaylists(enabled)
                            },
                        )
                    }
                }

                if (shows(DesktopSettingsCategory.LOCAL_MUSIC)) settingsItem(DesktopSettingsCategory.LOCAL_MUSIC) {
                    SettingsGroup(DesktopStrings["local_music", "Local Music"]) {
                        var folderLabel by remember { mutableStateOf(DesktopLocalMusic.folderLabel()) }
                        SettingsRow(
                            Icons.Rounded.Folder,
                            "Local music folder",
                            folderLabel,
                        ) {
                            onChooseLocalMusicFolder { folderLabel = DesktopLocalMusic.folderLabel() }
                        }
                        if (DesktopLocalMusic.folder() != null) {
                            SettingsRow(
                                BitChordIcons.Library,
                                DesktopStrings["use_all_audio_folders", "Use all audio folders"],
                                DesktopStrings["use_all_audio_folders_subtitle", "Remove the folder limit and scan music across the device"],
                            ) {
                                DesktopLocalMusic.setFolder(null)
                                folderLabel = DesktopLocalMusic.folderLabel()
                                onLocalMusicFolderChanged()
                            }
                        }
                        SettingsToggle(
                            DesktopStrings["filter_non_music_audio", "Filter non-music audio"],
                            DesktopStrings[
                                "filter_non_music_audio_subtitle",
                                "Hides clips under 30 seconds, WAV files, voice notes, recordings and system sounds",
                            ],
                            filterNonMusicAudio,
                            onFilterNonMusicAudioChange,
                        )
                        val persistence = remember { DesktopPersistence() }
                        var webdavUrl by remember { mutableStateOf(persistence.webdavUrl()) }
                        var smbHost by remember { mutableStateOf(persistence.smbHost()) }
                        SettingsRow(
                            Icons.Rounded.Cloud,
                            "WebDAV music folder",
                            if (webdavUrl.isNotBlank()) "Connected to $webdavUrl" else "Configure remote WebDAV server",
                        ) {
                            onConfigureWebDav()
                        }
                        SettingsRow(
                            Icons.Rounded.Folder,
                            "SMB / Windows Share",
                            if (smbHost.isNotBlank()) "Connected to \\\\$smbHost\\${persistence.smbShare()}" else "Configure local network share",
                        ) {
                            onConfigureSmb()
                        }
                    }
                }

                if (shows(DesktopSettingsCategory.STORAGE)) settingsItem(DesktopSettingsCategory.STORAGE) {
                    SettingsGroup(DesktopStrings["storage", "Storage"]) {
                        var limitMb by remember { mutableStateOf(DesktopMediaCache.limitMb()) }
                        var cleared by remember { mutableStateOf<String?>(null) }
                        if (settingsRowVisible(DesktopStrings["song_cache_limit", "Song cache limit"])) {
                            Column(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
                                Text(DesktopStrings["song_cache_limit", "Song cache limit"], style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    if (limitMb > DesktopMediaCache.WARNING_MB) {
                                        "Keeps up to ${formatCacheSize(limitMb)} of downloaded audio on disk. " +
                                            "This can take a noticeable share of your free space."
                                    } else {
                                        "Keeps downloaded audio on disk for instant seeking and replays"
                                    },
                                    color = DesktopSecondary,
                                    style = MaterialTheme.typography.bodySmall,
                                )
                                DesktopBareSlider(
                                    value = limitMb.toFloat(),
                                    onValueChange = { limitMb = it.roundToInt() },
                                    onValueChangeFinished = { DesktopMediaCache.setLimitMb(limitMb) },
                                    valueRange = DesktopMediaCache.MIN_LIMIT_MB.toFloat()..
                                        DesktopMediaCache.MAX_LIMIT_MB.toFloat(),
                                    steps = 18,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                Text(formatCacheSize(limitMb), color = DesktopSecondary, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        var audioBytes by remember { mutableStateOf(DesktopMediaCache.sizeBytes()) }
                        SettingsClearRow(
                            title = DesktopStrings["clear_song_cache", "Clear song cache"],
                            subtitle = cleared ?: "${formatByteSize(audioBytes)} · " +
                                DesktopStrings["clear_song_cache_subtitle", "Frees space used by downloaded audio"],
                            confirmTitle = DesktopStrings["clear_song_cache_title", "Clear song cache?"],
                            warning = DesktopStrings["clear_song_cache_warning", "Cached songs will be downloaded again the next time they play."],
                        ) {
                            DesktopMediaCache.clear()
                            audioBytes = 0L
                            cleared = DesktopStrings["song_cache_cleared", "Song cache cleared"]
                        }
                        var cacheLevel by remember { mutableStateOf(DesktopPersistence().losslessCacheLevel()) }
                        if (settingsRowVisible("Lossless caching")) {
                            Column(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
                                Text("Lossless caching", style = MaterialTheme.typography.bodyLarge)
                                Spacer(Modifier.height(4.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    com.music.bitchord.data.settings.LosslessCacheLevel.entries.forEach { level ->
                                        FilterChip(
                                            colors = desktopChipColors(),
                                            selected = cacheLevel == level,
                                            onClick = {
                                                cacheLevel = level
                                                DesktopPersistence().saveLosslessCacheLevel(level)
                                            },
                                            label = { Text(level.name) },
                                        )
                                    }
                                }
                                Text("Select which tiers are saved to disk during playback", color = DesktopSecondary, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        var smartPreload by remember { mutableStateOf(DesktopPersistence().smartPreload()) }
                        SettingsToggle(
                            "Smart preload",
                            "Warm audio streams ahead of time for gapless playback",
                            smartPreload,
                            {
                                smartPreload = it
                                DesktopPersistence().saveSmartPreload(it)
                            },
                        )
                        var improveCached by remember { mutableStateOf(DesktopPersistence().improveCachedSongs()) }
                        SettingsToggle(
                            "Improve cached songs",
                            "Automatically upgrade previously cached songs when a higher tier is found",
                            improveCached,
                            {
                                improveCached = it
                                DesktopPersistence().saveImproveCachedSongs(it)
                            },
                        )
                        SettingsRow(
                            Icons.Rounded.Folder,
                            "Open cache folder",
                            DesktopMediaCache.directory.toString(),
                        ) {
                            DesktopMediaCache.openInExplorer()
                        }
                    }
                    SettingsGroup(DesktopStrings["cache_artwork_header", "Artwork and canvas"]) {
                        var imageBytes by remember { mutableStateOf(DesktopArtworkCache.diskBytes()) }
                        var imagesCleared by remember { mutableStateOf(false) }
                        SettingsClearRow(
                            title = DesktopStrings["clear_image_cache", "Clear image cache"],
                            subtitle = if (imagesCleared) "Image cache cleared" else "${formatByteSize(imageBytes)} · " +
                                DesktopStrings["clear_image_cache_subtitle", "Frees space used by album artwork"],
                            confirmTitle = DesktopStrings["clear_image_cache_title", "Clear image cache?"],
                            warning = DesktopStrings["clear_image_cache_warning", "Album artwork will be downloaded again the next time it is shown."],
                        ) {
                            DesktopArtworkCache.clear()
                            imageBytes = 0L
                            imagesCleared = true
                        }
                        var canvasCount by remember { mutableStateOf(DesktopCanvasClient.remembered()) }
                        var canvasCleared by remember { mutableStateOf(false) }
                        SettingsClearRow(
                            title = DesktopStrings["clear_canvas_cache", "Clear canvas clips"],
                            subtitle = if (canvasCleared) {
                                DesktopStrings["canvas_cache_cleared", "Canvas clips cleared"]
                            } else {
                                "$canvasCount looked up · " +
                                    DesktopStrings["clear_canvas_cache_subtitle", "Frees space used by looping cover videos"]
                            },
                            confirmTitle = DesktopStrings["clear_canvas_cache_title", "Clear canvas clips?"],
                            warning = DesktopStrings["clear_canvas_cache_warning", "The looping cover videos will be downloaded again the next time they play."],
                        ) {
                            DesktopCanvasClient.clear()
                            canvasCount = 0
                            canvasCleared = true
                        }
                    }
                    SettingsGroup(DesktopStrings["cache_matches_header", "Song matches"]) {
                        var matches by remember { mutableStateOf(com.music.bitchord.data.MatchCache.stats()) }
                        var matchesCleared by remember { mutableStateOf(false) }
                        SettingsClearRow(
                            title = DesktopStrings["clear_match_cache", "Forget song matches"],
                            subtitle = if (matchesCleared) {
                                DesktopStrings["match_cache_cleared", "Song matches cleared"]
                            } else {
                                "${formatByteSize(matches.second)} · " + DesktopStrings.format(
                                    "clear_match_cache_subtitle",
                                    matches.first,
                                    fallback = "%1\$d imported songs remembered, so they are not searched again",
                                )
                            },
                            confirmTitle = DesktopStrings["clear_match_cache_title", "Forget song matches?"],
                            warning = DesktopStrings["clear_match_cache_warning", "Imported songs will be searched for again the next time you import them."],
                        ) {
                            com.music.bitchord.data.MatchCache.clear()
                            matches = 0 to 0L
                            matchesCleared = true
                        }
                    }
                }

                if (shows(DesktopSettingsCategory.PRIVACY_DATA)) settingsItem(DesktopSettingsCategory.PRIVACY_DATA) {
                    SettingsGroup(DesktopStrings["settings_privacy_data", "Privacy and data"]) {
                        SettingsNavigationRow(
                            title = DesktopStrings["replay", "Replay"],
                            subtitle = DesktopStrings["replay_subtitle", "Your year and months in music, with stats and charts"],
                            icon = Icons.Rounded.BarChart,
                            onClick = onOpenReplay,
                        )
                        var backupStatus by remember { mutableStateOf<String?>(null) }
                        val coroutineScope = rememberCoroutineScope()

                        SettingsRow(
                            Icons.Rounded.Cloud,
                            DesktopStrings["export_data", "Export backup"],
                            backupStatus ?: DesktopStrings["export_data_desc", "Save listening history and settings to a BitChord backup file (.json)"],
                        ) {
                            coroutineScope.launch {
                                val file = DesktopBackup.promptExportFile()
                                if (file != null) {
                                    DesktopBackup.exportToFile(file).fold(
                                        onSuccess = { months -> backupStatus = "Exported $months months of listening" },
                                        onFailure = { backupStatus = "Export failed: ${it.message}" },
                                    )
                                }
                            }
                        }

                        SettingsRow(
                            Icons.Rounded.Folder,
                            DesktopStrings["import_data", "Restore backup"],
                            DesktopStrings["import_data_desc", "Restore listening history and settings from a BitChord backup file"],
                        ) {
                            coroutineScope.launch {
                                val file = DesktopBackup.promptImportFile()
                                if (file != null) {
                                    DesktopBackup.importFromFile(file).fold(
                                        onSuccess = { summary ->
                                            backupStatus = "Restored ${summary.months} months from ${summary.from}"
                                        },
                                        onFailure = { backupStatus = "Import failed: ${it.message}" },
                                    )
                                }
                            }
                        }
                        val lyricsPersistence = remember { DesktopPersistence() }
                        var lyricsInSearch by remember { mutableStateOf(lyricsPersistence.lyricsInSearch()) }
                        SettingsToggle(
                            DesktopStrings["d_lyrics_in_search", "Detect lyrics in searches"],
                            DesktopStrings[
                                "d_lyrics_in_search_subtitle",
                                "When a search reads like a line of a song, asks Genius which song it is and puts it first. Only the search is sent.",
                            ],
                            lyricsInSearch,
                            {
                                lyricsInSearch = it
                                lyricsPersistence.saveLyricsInSearch(it)
                            },
                        )
                        val telemetryLevel by DesktopPresence.telemetryLevel.collectAsState()
                        SettingsNavigationRow(
                            DesktopStrings["telemetry_diagnostics", "Anonymous telemetry and error reports"],
                            telemetryLevelLabel(telemetryLevel),
                            DesktopPresence::openPicker,
                        )
                    }
                }

                if (shows(DesktopSettingsCategory.WINDOW)) settingsItem(DesktopSettingsCategory.WINDOW) {
                    SettingsGroup(DesktopStrings["d_settings_window", "Window"]) {
                        if (DesktopPlatform.drawsOwnWindowFrame) {
                            val titleBar by DesktopTitleBarSetting.enabled.collectAsState()
                            SettingsToggle(
                                DesktopStrings["d_title_bar", "Title bar"],
                                DesktopStrings[
                                    "d_a_slim_bar_above_the_toolbar",
                                    "A slim bar above the toolbar with the window's own buttons. " +
                                        "Off, the window has no title bar at all.",
                                ],
                                titleBar,
                                DesktopTitleBarSetting::set,
                            )
                        }
                        if (DesktopWindowBackdrop.available) {
                            val backdropChoice by DesktopWindowBackdrop.selected.collectAsState()
                            val backdropActive by DesktopWindowBackdrop.active.collectAsState()
                            val materialTitle = DesktopStrings["d_window_material", "Window material"]
                            val materialSubtitle = DesktopStrings[
                                "d_window_material_subtitle",
                                "Sets the material for the sidebar and top bar",
                            ]
                            if (settingsRowVisible(materialTitle, materialSubtitle)) {
                                Column(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
                                    Text(materialTitle, fontWeight = FontWeight.Medium)
                                    Text(materialSubtitle, color = DesktopSecondary, style = MaterialTheme.typography.bodySmall)
                                    Spacer(Modifier.height(10.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        DesktopBackdrop.entries.forEach { option ->
                                            FilterChip(
                                                colors = desktopChipColors(),
                                                selected = backdropChoice == option,
                                                onClick = { DesktopWindowBackdrop.set(option) },
                                                label = { Text(option.label) },
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        when {
                                            backdropChoice != DesktopBackdrop.OFF && backdropActive == DesktopBackdrop.OFF ->
                                                if (DesktopPlatform.isMac) "Native vibrancy could not be attached"
                                                else "Needs Windows 11 version 22H2 or later"
                                            backdropChoice == DesktopBackdrop.MICA ->
                                                if (DesktopPlatform.isMac) "A subtle blur of your desktop wallpaper"
                                                else "A soft tint taken from your wallpaper"
                                            backdropChoice == DesktopBackdrop.ACRYLIC ->
                                                "A frosted blur of whatever is behind the window"
                                            else -> "Solid, as the rest of the app"
                                        },
                                        color = DesktopSecondary,
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                }
                            }
                            val appBackground by DesktopWindowBackdrop.appBackground.collectAsState()
                            SettingsToggle(
                                DesktopStrings["d_app_background", "App background"],
                                DesktopStrings[
                                    "d_app_background_subtitle",
                                    "Use the window material instead of a solid gray background",
                                ],
                                appBackground,
                                DesktopWindowBackdrop::setAppBackground,
                            )
                        }
                        SettingsToggle(
                            DesktopStrings["d_tray_icon", "Tray icon"],
                            DesktopStrings[
                                "d_show_bitchord_in_the_system_tray_with_playback_controls",
                                "Show BitChord in the system tray, with playback controls",
                            ],
                            trayIconEnabled,
                            onTrayIconChange,
                        )
                        SettingsToggle(
                            DesktopStrings["d_keep_playing_when_closed", "Keep running in background when closed"],
                            DesktopStrings[
                                "d_closing_the_window_leaves_bitchord_in_the_tray_instead_o",
                                "Closing the window leaves BitChord running in the background in the tray instead of quitting",
                            ],
                            closeToTray,
                        ) { enabled ->
                            if (enabled && !trayIconEnabled) {
                                onTrayIconChange(true)
                            }
                            onCloseToTrayChange(enabled)
                        }
                        SettingsNavigationRow(
                            DesktopStrings["keyboard_shortcuts", "Keyboard shortcuts"],
                            DesktopStrings["d_keyboard_shortcuts_subtitle", "View all desktop keyboard shortcuts (F1 or Ctrl+/)"],
                            onOpenKeyboardShortcuts,
                        )
                    }
                }

                if (shows(DesktopSettingsCategory.LANGUAGE)) settingsItem(DesktopSettingsCategory.LANGUAGE) {
                    SettingsGroup(DesktopStrings["language", "Language"]) {
                        var languageMenuOpen by remember { mutableStateOf(false) }
                        val chosen by DesktopStrings.language.collectAsState()
                        Box {
                            SettingsRow(
                                Icons.Rounded.Language,
                                DesktopStrings["app_language", "App language"],
                                DesktopStrings.languageLabel(),
                            ) { languageMenuOpen = true }
                            DesktopDropdownMenu(expanded = languageMenuOpen, onDismissRequest = { languageMenuOpen = false }) {
                                DesktopStrings.available.forEach { language ->
                                    val isChosen = language.tag == chosen
                                    DesktopDropdownMenuItem(
                                        text = { Text(language.label) },
                                        selected = isChosen,
                                        trailingIcon = if (isChosen) {
                                            { Icon(BitChordIcons.Check, contentDescription = null, tint = DesktopAccent, modifier = Modifier.size(15.dp)) }
                                        } else {
                                            null
                                        },
                                        onClick = {
                                            DesktopStrings.setLanguage(language.tag)
                                            languageMenuOpen = false
                                        },
                                    )
                                }
                            }
                        }
                    }
                }

                if (shows(DesktopSettingsCategory.ADVANCED)) settingsItem(DesktopSettingsCategory.ADVANCED) {
                    SettingsGroup(DesktopStrings["advanced_options", "Advanced options"]) {
                        SettingsToggle(
                            DesktopStrings["show_nerd_stats", "Show stats for nerds"],
                            DesktopStrings["show_nerd_stats_subtitle", "Codec, bitrate and sample rate on the player"],
                            showNerdStats,
                            onShowNerdStatsChange,
                        )
                    }
                }

                // Nothing even on the loosest reading: say so, and lay out the pages so the
                // setting can still be found by looking.
                if (searching && level == SettingsQuery.Level.ANY && resultCount.intValue == 0) {
                    item {
                        Text(
                            DesktopStrings.format("settings_search_empty", settingsQuery.trim(), fallback = "No settings match “%1\$s”"),
                            color = DesktopSecondary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                        )
                    }
                    item {
                        CompositionLocalProvider(
                            LocalSettingsQuery provides SettingsQuery(""),
                            LocalSettingsSearching provides false,
                        ) {
                            DesktopSettingsCategoryList(onOpen = onCategoryChange)
                        }
                    }
                }
                // A page ends by pointing at its neighbours, for when what was wanted isn't here.
                if (category != null) {
                    item { DesktopSettingsElsewhereCard(current = category, onOpen = onCategoryChange) }
                }
                item {
                    DesktopSettingsFooter(onLicenses = onOpenLicenses)
                }
            }
            }
        }
    }

    editingSource?.let { config ->
        DesktopSourceEditorDialog(
            config = config,
            configuredSources = sourceConfigs,
            isNew = sourceConfigs.none { it.id == config.id },
            status = sourceStatus[config.id],
            onDismiss = { editingSource = null },
            onSave = {
                onSaveSource(it)
                editingSource = null
            },
            onRemove = {
                onRemoveSource(config)
                editingSource = null
            },
            onTest = onTestSource,
        )
    }
}

/** The line at the foot of the settings sheet, as Android has it. */
@Composable
private fun DesktopSettingsFooter(onLicenses: () -> Unit) {
    val version = remember { DesktopUpdateChecker.currentVersion }
    val linkStyles = TextLinkStyles(
        style = SpanStyle(color = DesktopAccent, textDecoration = TextDecoration.Underline),
    )
    Text(
        text = buildAnnotatedString {
            append("bitchord $version  ")
            withLink(LinkAnnotation.Url("https://github.com/AnGorRoc/BitChord-X", linkStyles)) {
                append("GitHub")
            }
            append("  ")
            withLink(LinkAnnotation.Url("https://github.com/kushagrasinghx", linkStyles)) {
                append("Developer")
            }
            append("  ")
            withLink(LinkAnnotation.Url("https://discord.gg/pDdKfrdHY6", linkStyles)) {
                append("Discord")
            }
            append("  ")
            withLink(LinkAnnotation.Clickable("licenses", linkStyles) { onLicenses() }) {
                append("Licenses")
            }
            append("\n~YouTube Music Backend")
        },
        style = MaterialTheme.typography.labelSmall,
        color = DesktopSecondary,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(top = 24.dp, bottom = 8.dp),
    )
}

/** Everything this build is assembled from, and the terms each part came under. A page of Settings. */
@Composable
private fun DesktopLicensesPage(onDismiss: () -> Unit) {
    DesktopSettingsPageFrame {
        Text(
            DesktopStrings["d_third_party_licenses", "Third-party licenses"],
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(top = 20.dp, bottom = 4.dp),
        )
        Text(
            DesktopStrings["d_bitchord_is_free_software_and_so_is_everything_it_is_bui", "BitChord is free software, and so is everything it is built on."],
            color = DesktopSecondary,
            style = MaterialTheme.typography.bodySmall,
        )
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            DesktopLicenses.groups.forEach { group ->
                item(key = group.title) {
                    SettingsGroup(group.title) {
                        group.entries.forEach { entry ->
                            Column(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(entry.name, fontWeight = FontWeight.Medium)
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        entry.license,
                                        color = DesktopAccent,
                                        style = MaterialTheme.typography.labelMedium,
                                    )
                                }
                                if (entry.note.isNotBlank()) {
                                    Text(
                                        entry.note,
                                        color = DesktopSecondary,
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                }
                                Text(
                                    entry.url,
                                    color = DesktopSecondary.copy(alpha = 0.7f),
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        }
                    }
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(vertical = 18.dp),
            horizontalArrangement = Arrangement.End,
        ) {
            Button(
                onClick = onDismiss,
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(containerColor = DesktopAccent, contentColor = InkInverse),
            ) { Text(DesktopStrings["done", "Done"]) }
        }
    }
}

@Composable
private fun DesktopSourceSettingsRow(
    position: Int,
    config: DesktopSourceConfig,
    status: String?,
    skippedByQuality: Boolean = false,
    onEdit: (() -> Unit)?,
    onToggle: ((Boolean) -> Unit)?,
    onMoveUp: (() -> Unit)? = null,
    onMoveDown: (() -> Unit)? = null,
) {
    val enabledAlpha = if (config.enabled) 1f else 0.45f
    Row(
        Modifier
            .fillMaxWidth()
            .desktopRowClickable(enabled = onEdit != null) { onEdit?.invoke() }
            .padding(vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            "$position",
            color = DesktopSecondary,
            modifier = Modifier.width(20.dp).alpha(enabledAlpha),
        )
        Icon(
            when (config.kind) {
                DesktopSourceKind.ADDON -> Icons.Rounded.Extension
                DesktopSourceKind.CUSTOM_MODULE, DesktopSourceKind.MODULE -> Icons.Rounded.Extension
                DesktopSourceKind.TIDAL, DesktopSourceKind.MONOCHROME -> Icons.Rounded.GraphicEq
                DesktopSourceKind.JIOSAAVN -> Icons.Rounded.GraphicEq
                DesktopSourceKind.YOUTUBE -> Icons.Rounded.PlayCircle
            },
            contentDescription = null,
            tint = DesktopAccent,
            modifier = Modifier.size(21.dp).alpha(enabledAlpha),
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f).alpha(enabledAlpha)) {
            Text(config.displayName, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                when {
                    // The ceiling in force, not the switch, is why this one is being passed over —
                    // worth saying, or the row reads as enabled and silently unused.
                    skippedByQuality -> "Skipped at this audio quality"
                    status != null -> status
                    !config.isComplete -> "Setup required"
                    config.kind.needsServer -> "Checking…"
                    else -> config.kind.detail
                } + if (!config.allowDownloads) {
                    " · " + DesktopStrings["source_downloads_off", "Streaming only"]
                } else {
                    ""
                },
                color = if (skippedByQuality) DesktopAccent else DesktopSecondary,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        if (onMoveUp != null) {
            IconButton(onClick = onMoveUp, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Rounded.KeyboardArrowUp, "Move source earlier")
            }
        }
        if (onMoveDown != null) {
            IconButton(onClick = onMoveDown, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Rounded.KeyboardArrowDown, "Move source later")
            }
        }
        if (onToggle == null) {
            Text(DesktopStrings["always_on", "Always on"], color = DesktopSecondary, style = MaterialTheme.typography.bodySmall)
        } else {
            DesktopSettingsSwitch(checked = config.enabled, onCheckedChange = onToggle)
        }
    }
}

@Composable
private fun DesktopSourceEditorDialog(
    config: DesktopSourceConfig,
    configuredSources: List<DesktopSourceConfig>,
    isNew: Boolean,
    status: String?,
    onDismiss: () -> Unit,
    onSave: (DesktopSourceConfig) -> Unit,
    onRemove: () -> Unit,
    onTest: (DesktopSourceConfig) -> Unit,
) {
    var label by remember(config.id) { mutableStateOf(config.label) }
    var baseUrl by remember(config.id) { mutableStateOf(config.baseUrl) }
    var checking by remember(config.id) { mutableStateOf(false) }
    var message by remember(config.id) { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val candidate = config.copy(label = label.trim(), baseUrl = baseUrl.trim())

    /** Works out what is actually on the end of the URL before storing it. */
    fun identify(thenSave: Boolean) {
        if (candidate.baseUrl.isBlank() || checking) return
        checking = true
        message = null
        scope.launch {
            val outcome = DesktopSourceFormats.identify(candidate.baseUrl)
            checking = false
            outcome.fold(
                onSuccess = { detected ->
                    when (detected) {
                        is DesktopDetectedFormat.Addon -> {
                            val named = candidate.copy(
                                kind = DesktopSourceKind.ADDON,
                                baseUrl = detected.baseUrl,
                                label = candidate.label.ifBlank { detected.manifest.displayName },
                                allowDownloads = detected.manifest.downloadsAllowed,
                            )
                            val duplicate = configuredSources.duplicateOf(named.baseUrl, exceptId = named.id)
                            if (duplicate != null) {
                                message = "Already added as ${duplicate.displayName}"
                            } else {
                                message = "Addon · ${detected.manifest.displayName}"
                                if (thenSave) onSave(named)
                            }
                        }
                        is DesktopDetectedFormat.ModuleIndex -> {
                            val asIndex = candidate.copy(
                                kind = DesktopSourceKind.CUSTOM_MODULE,
                                baseUrl = detected.url.ifBlank { candidate.baseUrl },
                            )
                            message = "Module index · ${detected.moduleCount} modules"
                            if (thenSave) onSave(asIndex)
                        }
                        is DesktopDetectedFormat.Unsupported -> message = detected.reason
                    }
                },
                onFailure = { message = it.message ?: "Nothing answered at that address" },
            )
        }
    }

    DesktopAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isNew) "Add a source" else config.displayName) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = baseUrl,
                    onValueChange = {
                        baseUrl = it
                        message = null
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(DesktopStrings["d_addon_url", "Addon URL"]) },
                    placeholder = { Text("https://example.com/addon") },
                    singleLine = true,
                )
                Text(
                    DesktopStrings[
                        "d_an_addon_server",
                        "An addon server — BitChord asks it over plain HTTP and runs no code from it. " +
                            "A compatible module index also works and is stored as one.",
                    ],
                    color = DesktopSecondary,
                    style = MaterialTheme.typography.bodySmall,
                )
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(DesktopStrings["d_name_optional", "Name (optional)"]) },
                    placeholder = { Text(DesktopStrings["d_my_music_source", "My music source"]) },
                    singleLine = true,
                )
                (message ?: status)?.let {
                    Text(it, color = DesktopSecondary, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        dismissButton = {
            Row {
                if (!isNew) TextButton(onClick = onRemove) { Text(DesktopStrings["remove", "Remove"]) }
                TextButton(onClick = onDismiss) { Text(DesktopStrings["cancel", "Cancel"]) }
            }
        },
        confirmButton = {
            Row {
                TextButton(
                    onClick = {
                        onTest(candidate)
                        identify(thenSave = false)
                    },
                    enabled = candidate.baseUrl.isNotBlank() && !checking,
                ) {
                    Text(if (checking) "Checking…" else "Test")
                }
                TextButton(
                    onClick = { identify(thenSave = true) },
                    enabled = candidate.baseUrl.isNotBlank() && !checking,
                ) {
                    Text(DesktopStrings["save", "Save"])
                }
            }
        },
    )
}

private enum class DesktopCollectionSort(val label: String) {
    DEFAULT("Default order"),
    TITLE_ASC("Title (A to Z)"),
    TITLE_DESC("Title (Z to A)"),
    ARTIST("Artist"),
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DesktopCollectionPage(
    collection: DesktopCollection,
    onBack: () -> Unit = {},
    loadingMore: Boolean,
    onLoadMore: () -> Unit,
    /** The three edits only a playlist's owner is offered. */
    onRename: (() -> Unit)?,
    /** Opens the credited artist's page; null where the credit names no one that has one. */
    onOpenCredit: (() -> Unit)? = null,
    onDelete: (() -> Unit)?,
    /** Opens the drag-into-order sheet; only a playlist the account owns can be rearranged. */
    onReorder: (() -> Unit)?,
    /** Copies the release's own YouTube Music link; null for anything with no link to share. */
    onShare: (() -> Unit)?,
    onRemoveFromPlaylist: ((Song) -> Unit)?,
    isPinned: Boolean = false,
    onTogglePin: (() -> Unit)? = null,
    onExportToYouTube: (() -> Unit)? = null,
    likedIds: Set<String>,
    onPlaySongs: (List<Song>, Int) -> Unit,
    onShuffle: (List<Song>) -> Unit,
    onDownloadAll: (List<Song>) -> Unit,
    animatedCanvas: Boolean,
    onToggleLike: (Song) -> Unit,
    onDownload: (Song) -> Unit,
    onAddToPlaylist: (Song) -> Unit,
    downloadedIds: Set<String>,
    downloadInProgress: Set<String>,
    onShelfItemClick: (ShelfItem, String?) -> Unit,
    contentPadding: PaddingValues,
) {
    val songs = collection.songs
    val scope = rememberCoroutineScope()
    // The phone's "search this list": a filter over the rows already loaded.
    var searching by remember(collection.browseId) { mutableStateOf(false) }
    var listQuery by remember(collection.browseId) { mutableStateOf("") }
    var sortOrder by remember(collection.browseId) { mutableStateOf(DesktopCollectionSort.DEFAULT) }
    var sortOpen by remember(collection.browseId) { mutableStateOf(false) }
    val shownSongs = remember(songs, listQuery, sortOrder) {
        val needle = listQuery.trim()
        val filtered = songs.withIndex().filter { (_, song) ->
            needle.isBlank() || song.title.contains(needle, ignoreCase = true) ||
                song.artist.contains(needle, ignoreCase = true) ||
                song.albumName.orEmpty().contains(needle, ignoreCase = true)
        }
        when (sortOrder) {
            DesktopCollectionSort.DEFAULT -> filtered
            DesktopCollectionSort.TITLE_ASC -> filtered.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.value.title })
            DesktopCollectionSort.TITLE_DESC -> filtered.sortedWith(compareByDescending(String.CASE_INSENSITIVE_ORDER) { it.value.title })
            DesktopCollectionSort.ARTIST -> filtered.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.value.artist })
        }
    }
    var moreOpen by remember(collection.browseId) { mutableStateOf(false) }
    val subtitleParts = collection.subtitle
        .split(" • ", " · ", " | ")
        .map(String::trim)
        .filter(String::isNotBlank)
    val credit = subtitleParts.firstOrNull {
        it.lowercase() !in setOf("album", "single", "ep", "playlist", "artist") &&
            !it.matches(Regex("\\d{4}")) &&
            !it.matches(Regex("\\d{1,2}:\\d{2}(?::\\d{2})?")) &&
            !it.matches(Regex("[0-9,.]+\\s*(?:songs?|tracks?)", RegexOption.IGNORE_CASE))
    }.orEmpty()
    val typeLabel = when (collection.type) {
        BrowseType.ALBUM -> "Album"
        BrowseType.PLAYLIST -> "Playlist"
        BrowseType.ARTIST -> "Artist"
        BrowseType.OTHER -> "Collection"
    }
    val metadata = buildList {
        add(typeLabel)
        subtitleParts.firstOrNull { it.matches(Regex("\\d{4}")) }?.let(::add)
        if (songs.isNotEmpty()) add("${songs.size} ${if (songs.size == 1) "song" else "songs"}")
        val seconds = songs.sumOf { it.durationText.durationMillis() / 1_000L }
        if (seconds > 0) add(formatCollectionDuration(seconds))
    }.joinToString(" · ")
    val pageTint = LocalDesktopPageTint.current
    val primaryInk = pageTint?.primaryText ?: Ink
    val secondaryInk = pageTint?.secondaryText ?: DesktopSecondary
    val pillFill = pageTint?.pillFill ?: if (LocalDesktopDark.current) Color.White else Color.Black
    val pillInk = pageTint?.pillInk ?: if (LocalDesktopDark.current) Color.Black else Color.White
    val circleFill = pageTint?.quinary ?: Ink.copy(alpha = 0.06f)
    val circleBorder = pageTint?.quaternary ?: Ink.copy(alpha = 0.14f)

    DesktopPageScaffold(contentPadding) {
        val isCurrentRow = rememberPlayingRowMatcher(songs)
        LazyColumn(
            contentPadding = pagePadding(
                start = DesktopPageGutter,
                top = 12.dp,
                end = DesktopPageGutter,
                bottom = 32.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(0.dp),
        ) {
            item(key = "collection-back") {
                Box(Modifier.fillMaxWidth().padding(bottom = 18.dp)) {
                    DesktopBackButton(onClick = onBack)
                }
            }
            item(key = "collection-header") {
                Row(
                    Modifier.fillMaxWidth().padding(bottom = 36.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    val albumCanvas by produceState<DesktopCanvasArtwork?>(null, collection.title, animatedCanvas) {
                        value = if (!animatedCanvas) {
                            null
                        } else {
                            withContext(Dispatchers.IO) {
                                DesktopCanvasClient.lookupAlbum(
                                    collection.title,
                                    songs.firstOrNull()?.artist.orEmpty(),
                                )
                            }
                        }
                    }
                    val coverUrl = collection.thumbnailUrl ?: songs.firstOrNull()?.thumbnailUrl
                    val coverShape = RoundedCornerShape(10.dp)
                    Box(Modifier.size(270.dp)) {
                        // Apple's radiosity glow behind the 270dp artwork (`DetailHeader.tsx` line 70)
                        if (!coverUrl.isNullOrBlank()) {
                            DesktopArtwork(
                                coverUrl,
                                Modifier
                                    .matchParentSize()
                                    .graphicsLayer {
                                        scaleX = 0.88f
                                        scaleY = 0.88f
                                        translationY = 10f
                                        alpha = 0.34f
                                    }
                                    .blur(20.dp),
                            )
                        }
                        Box(
                            Modifier
                                .fillMaxSize()
                                .shadow(16.dp, coverShape, ambientColor = Color.Black.copy(alpha = 0.35f))
                                .clip(coverShape)
                                .desktopArtworkInnerStroke(coverShape),
                        ) {
                            DesktopArtwork(coverUrl, Modifier.fillMaxSize())
                            albumCanvas?.let {
                                DesktopCanvasView(it.url, Modifier.fillMaxSize(), fallbackUrl = it.fallbackUrl)
                            }
                        }
                    }
                    Spacer(Modifier.width(34.dp))
                    Column(
                        Modifier
                            .weight(1f)
                            .heightIn(min = 270.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(Modifier.padding(top = 34.dp)) {
                            Text(
                                collection.title,
                                fontSize = 26.sp,
                                lineHeight = 31.sp,
                                fontWeight = FontWeight.Bold,
                                color = primaryInk,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = if (collection.type == BrowseType.PLAYLIST && onRename != null) {
                                    Modifier.clip(RoundedCornerShape(8.dp)).clickable { onRename() }
                                } else {
                                    Modifier
                                },
                            )
                            if (credit.isNotBlank()) {
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    credit,
                                    modifier = if (onOpenCredit != null) {
                                        Modifier.clip(RoundedCornerShape(6.dp)).clickable { onOpenCredit() }
                                    } else {
                                        Modifier
                                    },
                                    color = primaryInk,
                                    fontSize = 26.sp,
                                    lineHeight = 31.sp,
                                    fontWeight = FontWeight.Normal,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (metadata.isNotBlank()) {
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    metadata,
                                    color = secondaryInk,
                                    fontSize = 12.sp,
                                    lineHeight = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                        // DetailHeader action row: [Shuffle 36dp circle] [Play 150dp+ pill] ... right actions [Search] [Sort] [More]
                        Row(
                            Modifier.fillMaxWidth().padding(top = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(circleFill)
                                    .border(0.75.dp, circleBorder, CircleShape)
                                    .clickable(enabled = songs.isNotEmpty()) { onShuffle(songs) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    AppleIcons.Shuffle,
                                    DesktopStrings["shuffle", "Shuffle"],
                                    tint = primaryInk,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            Row(
                                Modifier
                                    .height(36.dp)
                                    .widthIn(min = 150.dp)
                                    .clip(CircleShape)
                                    .background(pillFill)
                                    .clickable(enabled = songs.isNotEmpty()) {
                                        if (songs.isNotEmpty()) onPlaySongs(songs, 0)
                                    }
                                    .padding(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    AppleIcons.Play,
                                    contentDescription = null,
                                    tint = pillInk,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = DesktopStrings["play", "Play"],
                                    color = pillInk,
                                    fontSize = 15.sp,
                                    lineHeight = 20.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }

                            Spacer(Modifier.weight(1f))

                            Box(
                                Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(circleFill)
                                    .border(0.75.dp, circleBorder, CircleShape)
                                    .clickable {
                                        searching = !searching
                                        if (!searching) listQuery = ""
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    if (searching) Icons.Rounded.Close else AppleIcons.Search,
                                    if (searching) DesktopStrings["close_search", "Close search"] else DesktopStrings["search_this_list", "Search this list"],
                                    tint = primaryInk,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            if (collection.type == BrowseType.PLAYLIST) {
                                Box {
                                    Box(
                                        Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .background(circleFill)
                                            .border(0.75.dp, circleBorder, CircleShape)
                                            .clickable { sortOpen = true },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            Icons.AutoMirrored.Rounded.Sort,
                                            DesktopStrings["sort_playlist", "Sort playlist"],
                                            tint = primaryInk,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                    DesktopDropdownMenu(expanded = sortOpen, onDismissRequest = { sortOpen = false }) {
                                        DesktopCollectionSort.entries.forEach { option ->
                                            val isSelected = option == sortOrder
                                            DesktopDropdownMenuItem(
                                                text = { Text(option.label) },
                                                selected = isSelected,
                                                trailingIcon = if (isSelected) {
                                                    { Icon(BitChordIcons.Check, contentDescription = null, tint = DesktopAccent, modifier = Modifier.size(15.dp)) }
                                                } else {
                                                    null
                                                },
                                                onClick = {
                                                    sortOrder = option
                                                    sortOpen = false
                                                },
                                            )
                                        }
                                    }
                                }
                            }
                            Box {
                                Box(
                                    Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(circleFill)
                                        .border(0.75.dp, circleBorder, CircleShape)
                                        .clickable { moreOpen = true },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        Icons.Rounded.MoreHoriz,
                                        DesktopStrings["more", "More"],
                                        tint = primaryInk,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                DesktopDropdownMenu(expanded = moreOpen, onDismissRequest = { moreOpen = false }) {
                                    DesktopDropdownMenuItem(
                                        text = { Text(DesktopStrings["download_all", "Download all"]) },
                                        leadingIcon = { Icon(BitChordIcons.Download, null, tint = DesktopSecondary, modifier = Modifier.size(16.dp)) },
                                        onClick = {
                                            moreOpen = false
                                            onDownloadAll(songs)
                                        },
                                    )
                                    val coverUrl = collection.thumbnailUrl ?: songs.firstOrNull()?.thumbnailUrl
                                    if (!coverUrl.isNullOrBlank()) {
                                        DesktopDropdownMenuItem(
                                            text = { Text(DesktopStrings["save_artwork", "Save artwork"]) },
                                            leadingIcon = { Icon(Icons.Rounded.Palette, null, tint = DesktopSecondary, modifier = Modifier.size(16.dp)) },
                                            onClick = {
                                                moreOpen = false
                                                scope.launch {
                                                    ArtworkFileDownload.saveToFolder(
                                                        Song(
                                                            videoId = collection.browseId,
                                                            title = collection.title,
                                                            artist = credit,
                                                            thumbnailUrl = coverUrl,
                                                        ),
                                                    ).onSuccess { savedFile ->
                                                        DesktopPlayerHost.showMessage("Saved artwork to ${savedFile.parentFile?.name ?: "Pictures"}/${savedFile.name}")
                                                    }.onFailure { err ->
                                                        DesktopPlayerHost.showMessage(err.message ?: "Could not save artwork")
                                                    }
                                                }
                                            },
                                        )
                                    }
                                    onTogglePin?.let { togglePin ->
                                        DesktopDropdownMenuItem(
                                            text = {
                                                Text(
                                                    if (isPinned) {
                                                        DesktopStrings["unpin_playlist", "Unpin playlist"]
                                                    } else {
                                                        DesktopStrings["pin_playlist", "Pin playlist"]
                                                    },
                                                )
                                            },
                                            leadingIcon = { Icon(BitChordIcons.Pin, null, tint = DesktopSecondary, modifier = Modifier.size(16.dp)) },
                                            onClick = {
                                                moreOpen = false
                                                togglePin()
                                            },
                                        )
                                    }
                                    onExportToYouTube?.let { export ->
                                        DesktopDropdownMenuItem(
                                            text = { Text(DesktopStrings["export_to_youtube_music", "Export to YouTube Music"]) },
                                            leadingIcon = { Icon(Icons.Rounded.Cloud, null, tint = DesktopSecondary, modifier = Modifier.size(16.dp)) },
                                            onClick = {
                                                moreOpen = false
                                                export()
                                            },
                                        )
                                    }
                                    onShare?.let { share ->
                                        DesktopDropdownMenuItem(
                                            text = { Text(DesktopStrings["share", "Share"]) },
                                            leadingIcon = { Icon(Icons.Rounded.Share, null, tint = DesktopSecondary, modifier = Modifier.size(16.dp)) },
                                            onClick = {
                                                moreOpen = false
                                                share()
                                            },
                                        )
                                    }
                                    onRename?.let { rename ->
                                        DesktopDropdownMenuItem(
                                            text = { Text(DesktopStrings["rename", "Rename"]) },
                                            leadingIcon = { Icon(Icons.Rounded.Edit, null, tint = DesktopSecondary, modifier = Modifier.size(16.dp)) },
                                            onClick = {
                                                moreOpen = false
                                                rename()
                                            },
                                        )
                                    }
                                    onReorder?.let { reorder ->
                                        DesktopDropdownMenuItem(
                                            text = { Text(DesktopStrings["reorder_playlist", "Edit order"]) },
                                            leadingIcon = { Icon(Icons.Rounded.DragHandle, null, tint = DesktopSecondary, modifier = Modifier.size(16.dp)) },
                                            onClick = {
                                                moreOpen = false
                                                reorder()
                                            },
                                        )
                                    }
                                    onDelete?.let { delete ->
                                        DesktopDropdownMenuDivider()
                                        DesktopDropdownMenuItem(
                                            text = { Text(DesktopStrings["delete", "Delete"]) },
                                            leadingIcon = { Icon(Icons.Rounded.Delete, null, tint = Color(0xFFFF453A), modifier = Modifier.size(16.dp)) },
                                            contentColor = Color(0xFFFF453A),
                                            onClick = {
                                                moreOpen = false
                                                delete()
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            if (searching) {
                item(key = "collection-search") {
                    DesktopSearchField(
                        query = listQuery,
                        onQueryChange = { listQuery = it },
                        onSearch = {},
                        modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp),
                        placeholder = DesktopStrings["search_this_list", "Search this list"],
                    )
                }
            }
            if (collection.type != BrowseType.ALBUM && shownSongs.isNotEmpty()) {
                item(key = "collection-columns-header") {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .height(32.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "Song",
                            Modifier.weight(0.365f).padding(start = 7.dp),
                            color = secondaryInk,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            "Artist",
                            Modifier.weight(0.2525f).padding(end = 10.dp),
                            color = secondaryInk,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            "Album",
                            Modifier.weight(0.2525f).padding(end = 16.dp),
                            color = secondaryInk,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            "Time",
                            Modifier.weight(0.13f).padding(end = 18.dp),
                            color = secondaryInk,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.End,
                        )
                    }
                }
            }
            var hoveredRowIndex: Int? = null
            itemsIndexed(shownSongs, key = { _, (index, song) -> "${song.videoId}-$index" }) { position, (index, song) ->
                val prevSong = shownSongs.getOrNull(position - 1)?.value
                val prevCurrent = prevSong != null && isCurrentRow(prevSong)
                DesktopCollectionSongRow(
                    striped = position % 2 == 1,
                    song = song,
                    isCurrent = isCurrentRow(song),
                    prevRowActive = prevCurrent,
                    collectionType = collection.type,
                    liked = song.videoId in likedIds,
                    onClick = { _ -> onPlaySongs(songs, index) },
                    onToggleLike = onToggleLike,
                    onDownload = onDownload,
                    onAddToPlaylist = onAddToPlaylist,
                    downloaded = song.videoId in downloadedIds,
                    downloadInProgress = song.videoId in downloadInProgress,
                    number = index + 1,
                    onRemove = onRemoveFromPlaylist?.takeIf { song.setVideoId != null },
                )
            }
            if (songs.isNotEmpty()) {
                item(key = "collection-footer") {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .padding(top = 24.dp, bottom = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(metadata, color = secondaryInk, fontSize = 12.sp, lineHeight = 16.sp)
                        if (credit.isNotBlank()) {
                            Text(credit, color = secondaryInk, fontSize = 12.sp, lineHeight = 16.sp)
                        }
                    }
                }
            }
            if (collection.continuation != null) {
                // Reaching this row is what asks for the next page, the way the home feed pages.
                item(key = "collection-more") {
                    LaunchedEffect(songs.size) { onLoadMore() }
                    Box(
                        Modifier.fillMaxWidth().height(72.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (loadingMore) {
                            CircularProgressIndicator(
                                color = DesktopAccent,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }
            }
            collection.sections.forEachIndexed { index, shelf ->
                item(key = "collection-shelf-$index-${shelf.title}") {
                    Box(Modifier.padding(top = 18.dp)) {
                        DesktopShelf(shelf, onItemClick = onShelfItemClick)
                    }
                }
            }
        }
    }
}

/**
 * The width of a collection row's action cluster, fixed so the duration column lines up down the
 * table whichever rows can be removed.
 */
private fun collectionActionsWidth(hasRemove: Boolean): Dp =
    if (hasRemove) 136.dp else 102.dp

@Composable
private fun DesktopCollectionSongRow(
    song: Song,
    /** From the list's [rememberPlayingRowMatcher]; null falls back to the name rule. */
    isCurrent: Boolean? = null,
    prevRowActive: Boolean = false,
    collectionType: BrowseType,
    liked: Boolean,
    onClick: (Song) -> Unit,
    onToggleLike: ((Song) -> Unit)?,
    onDownload: ((Song) -> Unit)?,
    onAddToPlaylist: ((Song) -> Unit)?,
    downloaded: Boolean,
    downloadInProgress: Boolean,
    number: Int,
    /** Every other row is shaded, so a wide row can be followed across to its buttons. */
    striped: Boolean,
    /** Takes this row out of the playlist being read. */
    onRemove: ((Song) -> Unit)? = null,
) {
    val unresolved = song.isUnresolvedSpotify
    val openContextMenu = LocalDesktopContextMenu.current
    val isAlbum = collectionType == BrowseType.ALBUM
    val coverCorner = 5.dp
    val rowCorner = if (isAlbum) 6.dp else 12.dp
    val rowHeight = if (isAlbum) 46.dp else 54.dp
    val nowPlaying = isCurrent ?: song.isNowPlaying()
    val tint = LocalDesktopPageTint.current
    val primaryInk = tint?.primaryText ?: Ink
    val secondaryInk = tint?.secondaryText ?: DesktopSecondary
    val dividerColor = tint?.divider ?: DesktopDivider
    val hoverColor = tint?.trackHover ?: Ink.copy(alpha = 0.06f)

    val rowInteraction = remember { MutableInteractionSource() }
    val rowHovered by rowInteraction.collectIsHoveredAsState()

    Box(Modifier.fillMaxWidth().height(rowHeight)) {
        Row(
            Modifier
                .fillMaxSize()
                .alpha(if (song.isMatchMissing) 0.45f else 1f)
                .contextClick(if (unresolved) null else ({ openContextMenu(song) }))
                .clip(RoundedCornerShape(rowCorner))
                .background(
                    when {
                        nowPlaying -> primaryInk.copy(alpha = 0.12f)
                        rowHovered -> hoverColor
                        else -> Color.Transparent
                    },
                )
                .hoverable(rowInteraction)
                .clickable(enabled = !unresolved) { onClick(song) }
                .padding(end = if (isAlbum) 12.dp else 18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (isAlbum) {
                Box(Modifier.width(40.dp), contentAlignment = Alignment.Center) {
                    when {
                        song.isMatchPending -> CircularProgressIndicator(color = secondaryInk, strokeWidth = 1.5.dp, modifier = Modifier.size(12.dp))
                        rowHovered && !unresolved -> Icon(
                            AppleIcons.Play,
                            contentDescription = "Play ${song.title}",
                            tint = primaryInk,
                            modifier = Modifier.size(16.dp),
                        )
                        else -> Text(
                            number.toString(),
                            color = if (nowPlaying) DesktopKeyColor else secondaryInk,
                            textAlign = TextAlign.Center,
                            fontSize = 13.sp,
                            style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        song.title,
                        color = primaryInk,
                        fontSize = 13.sp,
                        lineHeight = 16.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        fontWeight = if (nowPlaying) FontWeight.SemiBold else FontWeight.Normal,
                    )
                    if (song.artist.isNotBlank()) {
                        Text(
                            song.artist,
                            color = secondaryInk,
                            fontSize = 12.sp,
                            lineHeight = 15.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            } else {
                // Playlist row: 40dp cover with hover play overlay, 36.5 / 25.25 / 25.25 / 13 column ratios (`TrackList.tsx` line 40)
                Row(
                    Modifier.weight(0.365f).padding(start = 7.dp, end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val artShape = RoundedCornerShape(coverCorner)
                    Box(
                        Modifier
                            .size(40.dp)
                            .clip(artShape)
                            .desktopArtworkInnerStroke(artShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        DesktopArtwork(song.thumbnailUrl, Modifier.fillMaxSize(), px = ROW_ART_PX)
                        if (rowHovered && !unresolved) {
                            Box(
                                Modifier.fillMaxSize().background(Color(0x66000000)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    AppleIcons.Play,
                                    contentDescription = "Play ${song.title}",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Text(
                        song.title,
                        color = primaryInk,
                        fontSize = 13.sp,
                        lineHeight = 16.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        fontWeight = if (nowPlaying) FontWeight.SemiBold else FontWeight.Normal,
                    )
                }
                Text(
                    song.artist,
                    Modifier.weight(0.2525f).padding(horizontal = 8.dp),
                    color = secondaryInk,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    song.albumName ?: "",
                    Modifier.weight(0.2525f).padding(horizontal = 8.dp),
                    color = secondaryInk,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            // Right time / hover menu slot (`TrackList.tsx` lines 190-202)
            Box(
                Modifier
                    .then(if (isAlbum) Modifier.width(84.dp) else Modifier.weight(0.13f))
                    .padding(end = 10.dp),
                contentAlignment = Alignment.CenterEnd,
            ) {
                if (rowHovered && !unresolved) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (onToggleLike != null) {
                            Box(
                                Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .clickable { onToggleLike(song) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    if (liked) AppleIcons.StarFilled else AppleIcons.Star,
                                    contentDescription = "Favorite",
                                    tint = if (liked) primaryInk else secondaryInk,
                                    modifier = Modifier.size(15.dp),
                                )
                            }
                        }
                        Box(
                            Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .clickable { openContextMenu(song) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                LucideIcons.MoreHorizontal,
                                contentDescription = "More",
                                tint = DesktopKeyColor,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                } else {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (liked) {
                            Icon(
                                AppleIcons.StarFilled,
                                contentDescription = null,
                                tint = primaryInk,
                                modifier = Modifier.size(11.dp),
                            )
                        }
                        Text(
                            song.durationText ?: "",
                            color = secondaryInk,
                            textAlign = TextAlign.End,
                            fontSize = 13.sp,
                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        )
                    }
                }
            }
        }
        if (!rowHovered && !nowPlaying && !prevRowActive) {
            Box(
                Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .height(0.5.dp)
                    .background(dividerColor),
            )
        }
    }
}


/** The track playing, for rows that want to say so. */
private val LocalNowPlaying = compositionLocalOf<Song?> { null }

/**
 * Opens the app's song menu where the pointer is, for the desktop's own rows.
 *
 * The pages the phone shares already hang right-click off this via their long-press call; a
 * desktop-only row has no such hook, so it reads this and calls it from a [contextClick]. The
 * pages that hold it provide it from the pointer host that plants the menu under the cursor.
 */
internal val LocalDesktopContextMenu = compositionLocalOf<(Song) -> Unit> { {} }
/** Whether this row is the track being played, for the now-playing highlight. */
@Composable
private fun Song.isNowPlaying(): Boolean = isSameTrackAs(LocalNowPlaying.current)

/** Which of [rows] is the track being played: the one that was played, not every namesake. */
@Composable
private fun rememberPlayingRowMatcher(rows: List<Song>): (Song) -> Boolean {
    val current = LocalNowPlaying.current
    return remember(rows, current) { playingRowMatcher(rows, current) }
}

/** The frosted pane the floating bars are made of. */
@Composable
internal fun Modifier.desktopBarGlass(
    shape: Shape,
    tintAlpha: Float = 0.55f,
    opaque: Color = DesktopBarGlass,
    borderAlpha: Float = if (LocalDesktopDark.current) 0.19f else 0.10f,
    borderColor: Color = if (LocalDesktopDark.current) Color(0x30EBEBF5) else Ink.copy(alpha = borderAlpha),
    showBorder: Boolean = true,
): Modifier = desktopFrosted(opaque, tintAlpha = tintAlpha)
    .then(if (showBorder) Modifier.border(0.75.dp, borderColor, shape) else Modifier)

/**
 * The mini player's own glass, to the letter: its tint, its fill and its edge. Every panel that opens from
 * it (menus, Connect, the account switcher, modals) is made of this, so they read as one family.
 */
@Composable
internal fun Modifier.desktopSidebarGlass(): Modifier =
    desktopFrosted(
        opaque = DesktopGlass,
        tintAlpha = if (LocalDesktopDark.current) 0.60f else 0.55f,
        blurRadius = 16.dp,
    )

@Composable
internal fun Modifier.desktopPlayerGlass(shape: Shape, showBorder: Boolean = true): Modifier {
    val fill = LocalDesktopTheme.current?.glass(0.6f)
        ?: com.music.bitchord.ui.theme.themed(Color(0x99262628), Color(0xCCF5F5F5))
    return desktopBarGlass(
        shape = shape,
        tintAlpha = 0.35f,
        opaque = fill,
        borderColor = if (LocalDesktopDark.current) Color(0x30EBEBF5) else Color(0x1F000000),
        showBorder = showBorder,
    )
}

/** Apple Music's 0.5dp inner stroke around album/track artwork. */
@Composable
internal fun Modifier.desktopArtworkInnerStroke(shape: Shape): Modifier =
    border(0.5.dp, Ink.copy(alpha = if (LocalDesktopDark.current) 0.25f else 0.10f), shape)

/** Whether the composition is inside the full player, whose panels need a backing under the glass. */
internal val LocalOverPlayer = androidx.compose.runtime.compositionLocalOf { false }

/** [desktopPlayerGlass] in the shape every floating panel has, for the places that only take a modifier recipe. */
internal val DesktopFloatingGlass: @Composable Modifier.() -> Modifier = {
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp)
    shadow(24.dp, shape)
        .clip(shape)
        .desktopPlayerGlass(shape, showBorder = false)
        .desktopPopupBorder(shape)
}

/** Air between a floating panel and what it hangs from or the window edge: the mini player's own margin. */
internal const val FLOATING_PANEL_GAP_PX = 20

/** The edge of a chrome pane that meets the page, and so has to dissolve into it. */
internal enum class DesktopChromeEdge { NONE, BOTTOM, END }

/**
 * The same pane for the window's own chrome — square-edged, and a shade denser, because the sidebar
 * and top bar carry far more text than a floating bar does.
 *
 * [edge] names the side the page is on. The pane's tint is dissolved across the last [fade] of it so
 * the two meet in a gradient rather than on a line.
 */
@Composable
internal fun Modifier.desktopChromeGlass(
    edge: DesktopChromeEdge = DesktopChromeEdge.NONE,
    fade: Float = 0.2f,
): Modifier = desktopFrosted(
    opaque = DesktopSurface.copy(alpha = 0.88f),
    tintAlpha = 0.46f,
    edge = edge,
    fade = fade,
)

/**
 * The window's own chrome — title bar, top bar, sidebar. Over Windows 11's Mica or Acrylic
 * ([DesktopWindowBackdrop]) it is a light dark tint and nothing else, so DWM's material shows
 * through; the in-app blur would paint the page's backdrop over it. Otherwise the in-app glass.
 *
 * No dissolve over the material: it would fade the tint out into bare material right where the
 * opaque page begins, a lighter stripe along the seam rather than a softer one.
 */
@Composable
internal fun Modifier.desktopWindowGlass(
    edge: DesktopChromeEdge = DesktopChromeEdge.NONE,
    fade: Float = 0.2f,
): Modifier {
    val backdrop by DesktopWindowBackdrop.active.collectAsState()
    val sheen = Ink
    return if (backdrop == DesktopBackdrop.OFF) {
        desktopChromeGlass(edge, fade)
    } else {
        val base = background(InkGround.copy(alpha = WINDOW_GLASS_TINT))
        if (DesktopPlatform.isMac && edge == DesktopChromeEdge.BOTTOM) {
            base.drawBehind {
                // Subtle liquid glass specular highlight along the top edge
                drawLine(
                    color = sheen.copy(alpha = 0.08f),
                    start = Offset(0f, 0f),
                    end = Offset(size.width, 0f),
                    strokeWidth = 1f,
                )
            }
        } else {
            base
        }
    }
}

/** Enough to keep white text readable over a bright wallpaper, little enough to let it through. */
private const val WINDOW_GLASS_TINT = 0.28f

/**
 * The separators in the window's chrome. Acrylic lets the wallpaper through bright, and the solid
 * dark divider cut across it as a black line; a faint white one reads as an edge in the glass
 * instead. Mica is dark enough for the usual one.
 */
@Composable
internal fun desktopChromeDivider(): Color {
    val backdrop by DesktopWindowBackdrop.active.collectAsState()
    return when {
        backdrop == DesktopBackdrop.ACRYLIC -> Ink.copy(alpha = 0.14f)
        DesktopPlatform.isMac && backdrop != DesktopBackdrop.OFF -> Ink.copy(alpha = 0.10f)
        else -> DesktopDivider
    }
}

@Composable
private fun Modifier.desktopFrosted(
    opaque: Color,
    tintAlpha: Float,
    edge: DesktopChromeEdge = DesktopChromeEdge.NONE,
    fade: Float = 0f,
    blurRadius: Dp = 30.dp,
): Modifier {
    val haze = LocalDesktopHaze.current
    val reduceDynamicBlur by DesktopAppearanceSettings.reduceDynamicBlur.collectAsState()
    if (haze == null || reduceDynamicBlur) {
        return this.background(edge.dissolve(opaque, fade) ?: SolidColor(opaque))
    }
    val dissolve = edge.dissolve(InkGround, fade)
    val surface = DesktopSurface
    return this.hazeEffect(state = haze) {
        // Spelled out rather than taken from a preset.
        blurEnabled = true
        backgroundColor = surface
        this.blurRadius = blurRadius
        // Dark enough that white text on the pane always wins, translucent enough that the
        // colour of what is behind it still comes through.
        tints = listOf(HazeTint(surface.copy(alpha = tintAlpha)))
        noiseFactor = 0.04f
        // Assigned either way: the scope belongs to the node and outlives the draw, so a pane that
        // stops dissolving — the leading stretch of the top bar, when the window grows back out of
        // compact — would otherwise keep the mask it was given in the other layout.
        mask = dissolve
    }
}

/** The gradient that takes [colour] to nothing across the pane's last [fade]. */
private fun DesktopChromeEdge.dissolve(colour: Color, fade: Float): Brush? {
    if (this == DesktopChromeEdge.NONE || fade <= 0f) return null
    val stops = arrayOf(
        0f to colour,
        (1f - fade).coerceIn(0f, 1f) to colour,
        1f to Color.Transparent,
    )
    return if (this == DesktopChromeEdge.BOTTOM) {
        Brush.verticalGradient(*stops)
    } else {
        Brush.horizontalGradient(*stops)
    }
}

private fun AutomixPerformanceMode.label(): String = when (this) {
    AutomixPerformanceMode.EFFICIENT -> "Efficient"
    AutomixPerformanceMode.BALANCED -> "Balanced"
    AutomixPerformanceMode.PERFORMANCE -> "Performance"
}

/** Android's description of each rung. */
private fun AutomixPerformanceMode.detail(): String = when (this) {
    AutomixPerformanceMode.EFFICIENT ->
        "1 thread · lowest heat and battery use · analysis may take longer"
    AutomixPerformanceMode.BALANCED ->
        "2 threads · recommended balance of speed, heat and battery"
    AutomixPerformanceMode.PERFORMANCE ->
        "4 threads · fastest analysis · higher heat and battery use"
}

/** Chip label for an Apple-style Automix phrase length, in bars; 0 is the adaptive default. */
private fun phraseBarsLabel(bars: Int): String = when (bars) {
    8 -> DesktopStrings["automix_phrase_8", "8 bars"]
    16 -> DesktopStrings["automix_phrase_16", "16 bars"]
    else -> DesktopStrings["automix_phrase_auto", "Auto"]
}

/** What the selected phrase length does, shown under the chips. */
private fun phraseBarsDetail(bars: Int): String = when (bars) {
    8 -> DesktopStrings[
        "automix_phrase_8_detail",
        "Mixes over exactly 8 bars, both edges on the beat grid",
    ]
    16 -> DesktopStrings[
        "automix_phrase_16_detail",
        "Mixes over exactly 16 bars, both edges on the beat grid",
    ]
    else -> DesktopStrings[
        "automix_phrase_auto_detail",
        "Chooses each transition's length from the two tracks",
    ]
}

/** Android's wording for the Automix line, so both players read alike. */
private fun TrackAnalysisState.label(): String = when (this) {
    TrackAnalysisState.ANALYSED -> "analysed"
    TrackAnalysisState.REFINING -> "analysed, refining…"
    TrackAnalysisState.ANALYSING -> "analysing…"
    TrackAnalysisState.WAITING -> "waiting"
    TrackAnalysisState.FAILED -> "failed"
}

@Composable
private fun DesktopShelf(
    shelf: HomeShelf,
    onItemClick: (ShelfItem, String?) -> Unit,
    gutter: Dp = DesktopPageGutter,
) {
    val hoverPadding = 7.dp
    Column {
        SectionTitle(shelf.title, shelf.subtitle, gutter)
        DesktopScrollableRow(gutter = (gutter - hoverPadding).coerceAtLeast(0.dp), spacing = 0.dp) {
            items(shelf.items, key = { it.videoId ?: it.browseId ?: it.title }) { item ->
                DesktopShelfCard(item, hoverPadding = hoverPadding) { onItemClick(it, shelf.title) }
            }
        }
    }
}

/**
 * A sideways row with the affordances a desktop needs to move it.
 *
 * A carousel longer than the window has no way to be scrolled with a mouse — the wheel belongs to
 * the page underneath — so this adds the three that work: dragging it, the pointer's horizontal
 * ticks while it is hovered, and a paging arrow at whichever end still has more.
 *
 * Shared rather than repeated: every shelf-shaped row in the app wants the same three.
 */
@Composable
internal fun DesktopScrollableRow(
    gutter: Dp = DesktopPageGutter,
    spacing: Dp = 14.dp,
    content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit,
) {
    val rowState = rememberLazyListState()
    DesktopShelfRowChrome.Wrap(rowState) {
        LazyRow(
            state = rowState,
            contentPadding = PaddingValues(horizontal = gutter),
            horizontalArrangement = Arrangement.spacedBy(spacing),
            content = content,
        )
    }
}

/**
 * What every sideways shelf is wrapped in on the desktop — the shared pages' rows too, through
 * [LocalShelfRowChrome]. A mouse cannot swipe a row, so it gets the arrows it pages with, a drag
 * to pull it by, and the horizontal wheel while the pointer is over it.
 */
internal object DesktopShelfRowChrome : ShelfRowChrome {
    @Composable
    override fun Wrap(state: LazyListState, row: @Composable () -> Unit) {
        val scope = rememberCoroutineScope()
        val interaction = remember { MutableInteractionSource() }
        val hovered by interaction.collectIsHoveredAsState()

        /** One screenful, less a sliver so the card at the edge stays in view. */
        fun page(forward: Boolean) {
            val viewport = state.layoutInfo.let { it.viewportEndOffset - it.viewportStartOffset }
            val distance = (viewport - SHELF_PAGE_OVERLAP_PX).coerceAtLeast(SHELF_PAGE_OVERLAP_PX)
            scope.launch { state.animateScrollBy(if (forward) distance.toFloat() else -distance.toFloat()) }
        }

        // Whichever row the pointer is in takes the horizontal ticks; the page underneath keeps the
        // wheel, as it does everywhere else.
        LaunchedEffect(hovered) {
            if (!hovered) return@LaunchedEffect
            DesktopHorizontalScroll.ticks.collect { tick -> state.scrollBy(tick * SHELF_WHEEL_STEP) }
        }

        Box(
            Modifier
                .fillMaxWidth()
                .hoverable(interaction)
                // A row can be taken hold of and pulled, which is the first thing anyone tries.
                .draggable(
                    state = rememberDraggableState { delta -> scope.launch { state.scrollBy(-delta) } },
                    orientation = Orientation.Horizontal,
                ),
        ) {
            row()
            DesktopShelfArrow(
                alignment = Alignment.CenterStart,
                icon = Icons.Rounded.ChevronLeft,
                description = DesktopStrings["d_scroll_left", "Scroll left"],
                visible = hovered && state.canScrollBackward,
                onClick = { page(forward = false) },
            )
            DesktopShelfArrow(
                alignment = Alignment.CenterEnd,
                icon = BitChordIcons.ChevronRight,
                description = DesktopStrings["d_scroll_right", "Scroll right"],
                visible = hovered && state.canScrollForward,
                onClick = { page(forward = true) },
            )
        }
    }
}

/** How much of the outgoing card stays visible after a paged scroll. */
internal const val SHELF_PAGE_OVERLAP_PX = 120

/** How far one notch of a horizontal scroll moves a shelf. */
internal const val SHELF_WHEEL_STEP = 90f

@Composable
internal fun BoxScope.DesktopShelfArrow(
    alignment: Alignment,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    visible: Boolean,
    onClick: () -> Unit,
) {
    val isDark = LocalDesktopDark.current
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.90f else 1f,
        animationSpec = tween(110),
        label = "desktopShelfArrowScale",
    )
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(250)),
        exit = fadeOut(tween(250)),
        modifier = Modifier.align(alignment).padding(horizontal = 6.dp),
    ) {
        Box(
            Modifier
                .width(28.dp)
                .height(52.dp)
                .graphicsLayer { scaleX = scale; scaleY = scale }
                .clip(RoundedCornerShape(percent = 50))
                .background(
                    when {
                        hovered -> if (isDark) Color(0xCC323236) else Color(0xE6FFFFFF)
                        else -> if (isDark) Color(0x99262628) else Color(0xB3F5F5F7)
                    },
                )
                .border(0.5.dp, Ink.copy(alpha = if (isDark) 0.14f else 0.08f), RoundedCornerShape(percent = 50))
                .hoverable(interaction)
                .clickable(interactionSource = interaction, indication = null, onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, description, tint = Ink, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun DesktopShelfCard(
    item: ShelfItem,
    hoverPadding: Dp = 7.dp,
    onClick: (ShelfItem) -> Unit,
) {
    val width = 188.dp
    val coverCorner = 7.dp
    val isArtist = item.browseId?.removePrefix("MPLA")?.startsWith("UC") == true
    val shape = if (isArtist) CircleShape else RoundedCornerShape(coverCorner)
    val hoverShape = RoundedCornerShape(coverCorner + hoverPadding)
    val cardInteraction = remember { MutableInteractionSource() }
    val cardHovered by cardInteraction.collectIsHoveredAsState()
    val scrimAlpha by animateFloatAsState(
        targetValue = if (cardHovered) 1f else 0f,
        animationSpec = tween(100),
        label = "desktopShelfScrim",
    )
    Column(
        Modifier
            .width(width + hoverPadding * 2)
            .clip(hoverShape)
            .hoverable(cardInteraction)
            .clickable { onClick(item) }
            .padding(hoverPadding),
        horizontalAlignment = if (isArtist) Alignment.CenterHorizontally else Alignment.Start,
    ) {
        Box(
            Modifier
                .size(width)
                .clip(shape)
                .background(DesktopGlass)
                .desktopArtworkInnerStroke(shape),
        ) {
            DesktopArtwork(item.thumbnailUrl, Modifier.fillMaxSize())
            if (scrimAlpha > 0.01f) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer { alpha = scrimAlpha }
                        .background(Color(0x4D333333)),
                ) {
                    if (!isArtist) {
                        val playInteraction = remember { MutableInteractionSource() }
                        val playHovered by playInteraction.collectIsHoveredAsState()
                        Box(
                            Modifier
                                .align(Alignment.BottomStart)
                                .padding(12.dp)
                                .size(30.dp)
                                .clip(CircleShape)
                                .hoverable(playInteraction)
                                .background(if (playHovered) Color(0xFFFA233B) else Color(0x99282828)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                AppleIcons.Play,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            item.title,
            fontWeight = FontWeight.Normal,
            fontSize = 12.sp,
            lineHeight = 15.sp,
            textDecoration = if (cardHovered) TextDecoration.Underline else TextDecoration.None,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = if (isArtist) TextAlign.Center else TextAlign.Start,
            modifier = if (isArtist) Modifier.fillMaxWidth() else Modifier,
        )
        Text(
            item.subtitle,
            color = DesktopSecondary,
            fontSize = 12.sp,
            lineHeight = 15.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = if (isArtist) TextAlign.Center else TextAlign.Start,
            modifier = if (isArtist) Modifier.fillMaxWidth() else Modifier,
        )
    }
}

@Composable
private fun DesktopSongRow(
    song: Song,
    /** From the list's [rememberPlayingRowMatcher]; null falls back to the name rule. */
    isCurrent: Boolean? = null,
    liked: Boolean,
    onClick: (Song) -> Unit,
    onToggleLike: ((Song) -> Unit)?,
    onDownload: ((Song) -> Unit)? = null,
    onAddToPlaylist: ((Song) -> Unit)? = null,
    downloaded: Boolean = false,
    downloadInProgress: Boolean = false,
    number: Int? = null,
    /** The row's own "…", when the page has a menu to give it. */
    menu: (@Composable (Song) -> Unit)? = null,
) {
    val openContextMenu = LocalDesktopContextMenu.current
    val coverCorner = 5.dp
    val rowCorner = 6.dp
    val nowPlaying = isCurrent ?: song.isNowPlaying()
    val rowInteraction = remember { MutableInteractionSource() }
    val rowHovered by rowInteraction.collectIsHoveredAsState()
    val tint = LocalDesktopPageTint.current
    val primaryInk = tint?.primaryText ?: Ink
    val secondaryInk = tint?.secondaryText ?: DesktopSecondary
    val dividerColor = tint?.divider ?: DesktopDivider
    val hoverColor = tint?.trackHover ?: Ink.copy(alpha = 0.06f)

    Column(Modifier.fillMaxWidth()) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(0.5.dp)
                .background(if (rowHovered || nowPlaying) Color.Transparent else dividerColor),
        )
        Row(
            Modifier
                .fillMaxWidth()
                .height(54.dp)
                .contextClick { openContextMenu(song) }
                .clip(RoundedCornerShape(rowCorner))
                .background(
                    when {
                        nowPlaying -> primaryInk.copy(alpha = 0.12f)
                        rowHovered -> hoverColor
                        else -> Color.Transparent
                    },
                )
                .hoverable(rowInteraction)
                .clickable { onClick(song) }
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (number != null) {
                Text(
                    "$number",
                    Modifier.width(28.dp),
                    color = if (nowPlaying) DesktopKeyColor else secondaryInk,
                    textAlign = TextAlign.Center,
                    fontSize = 13.sp,
                    style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                )
                Spacer(Modifier.width(12.dp))
            }
            val artShape = RoundedCornerShape(coverCorner)
            Box(
                Modifier
                    .size(40.dp)
                    .clip(artShape)
                    .desktopArtworkInnerStroke(artShape),
            ) {
                DesktopArtwork(
                    song.thumbnailUrl,
                    Modifier.fillMaxSize(),
                    px = ROW_ART_PX,
                )
                if (rowHovered) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(Color(0x66000000)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = AppleIcons.Play,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                } else if (nowPlaying) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(Color(0x66000000)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GraphicEq,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    song.title,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    fontSize = 13.sp,
                    lineHeight = 16.sp,
                    fontWeight = if (nowPlaying) FontWeight.SemiBold else FontWeight.Normal,
                    color = primaryInk,
                )
                if (song.artist.isNotBlank()) {
                    Text(
                        song.artist,
                        color = secondaryInk,
                        fontSize = 12.sp,
                        lineHeight = 15.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            song.sourceQualityBadge()?.let { quality ->
                SourceQualityBadge(
                    quality = quality,
                    color = secondaryInk,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(horizontal = 8.dp),
                )
            }
            if (rowHovered) {
                if (onToggleLike != null) {
                    IconButton(onClick = { onToggleLike(song) }, modifier = Modifier.size(30.dp)) {
                        Icon(
                            if (liked) BitChordIcons.StarFilled else BitChordIcons.Star,
                            "Favorite",
                            tint = if (liked) primaryInk else secondaryInk,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
                if (onDownload != null) {
                    if (downloadInProgress) {
                        IconButton(onClick = { onDownload(song) }, modifier = Modifier.size(30.dp)) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                color = DesktopKeyColor,
                                strokeWidth = 2.dp,
                            )
                        }
                    } else {
                        IconButton(onClick = { if (!downloaded) onDownload(song) }, modifier = Modifier.size(30.dp)) {
                            Icon(
                                imageVector = BitChordIcons.Download,
                                contentDescription = if (downloaded) "Downloaded" else "Download",
                                tint = if (downloaded) DesktopKeyColor else secondaryInk,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
                if (onAddToPlaylist != null) {
                    IconButton(onClick = { onAddToPlaylist(song) }, modifier = Modifier.size(30.dp)) {
                        Icon(
                            BitChordIcons.Plus,
                            DesktopStrings["add_to_playlist", "Add to playlist"],
                            tint = secondaryInk,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
                menu?.invoke(song)
            } else {
                song.durationText?.let { dur ->
                    Text(
                        dur,
                        color = secondaryInk,
                        fontSize = 13.sp,
                        lineHeight = 16.sp,
                        style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                        modifier = Modifier.padding(end = 10.dp),
                    )
                }
            }
        }
    }
}

/** A page's box, inset from the shell's chrome. */
@Composable
private fun DesktopPageScaffold(contentPadding: PaddingValues, content: @Composable () -> Unit) {
    val direction = LocalLayoutDirection.current
    Box(
        Modifier.fillMaxSize().padding(
            start = contentPadding.calculateStartPadding(direction),
            end = contentPadding.calculateEndPadding(direction),
            top = contentPadding.calculateTopPadding(),
        ),
    ) {
        CompositionLocalProvider(
            LocalDesktopBottomInset provides contentPadding.calculateBottomPadding(),
        ) {
            content()
        }
    }
}

/** A scrollable's own padding, plus room to clear whatever floats over the page. */
@Composable
private fun pagePadding(
    start: Dp = 0.dp,
    top: Dp = 0.dp,
    end: Dp = 0.dp,
    bottom: Dp = 0.dp,
): PaddingValues = PaddingValues(
    start = start,
    top = top,
    end = end,
    bottom = bottom + LocalDesktopBottomInset.current,
)

@Composable
private fun SectionTitle(
    title: String,
    subtitle: String = "",
    gutter: Dp = DesktopPageGutter,
    /** An action belonging to this heading, drawn at the far end of it. */
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(Modifier.fillMaxWidth().padding(horizontal = gutter), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            if (subtitle.isNotBlank()) Text(subtitle, color = DesktopSecondary, style = MaterialTheme.typography.bodyMedium)
        }
        trailing?.invoke()
    }
}

@Composable
private fun DesktopLoadingPage(label: String) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator(color = DesktopAccent)
            Spacer(Modifier.height(14.dp))
            Text(label, color = DesktopSecondary)
        }
    }
}

@Composable
private fun DesktopErrorPage(message: String, onRetry: () -> Unit) {
    DesktopEmptyPage(Icons.Rounded.Tune, "Something went wrong", message, onRetry, "Try again")
}

@Composable
private fun DesktopEmptyPage(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, message: String, onAction: (() -> Unit)? = null, actionLabel: String? = null) {
    Column(Modifier.fillMaxWidth().padding(56.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(icon, null, tint = DesktopAccent, modifier = Modifier.size(42.dp))
        Spacer(Modifier.height(14.dp))
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(6.dp))
        Text(message, color = DesktopSecondary, textAlign = TextAlign.Center)
        if (onAction != null && actionLabel != null) TextButton(onClick = onAction) { Text(actionLabel) }
    }
}

/** A titled block of settings rows styled as an inset rounded card, mirroring Android's grouped settings. */
@Composable
private fun SettingsGroup(title: String? = null, content: @Composable () -> Unit) {
    val query = LocalSettingsQuery.current
    val searching = LocalSettingsSearching.current
    val category = LocalSettingsCategory.current
    val wholeGroup = query.isEmpty || (title != null && query.matches(title))
    val matched = remember(query) { androidx.compose.runtime.mutableStateListOf<String>() }
    val visible = wholeGroup || matched.isNotEmpty()
    // Results say where they live — "Category › Group" — and a click there opens that page.
    val pageTitle = category?.category?.title()
    val heading = if (title != null && searching && category?.onOpen != null && !title.equals(pageTitle, ignoreCase = true)) {
        "$pageTitle › $title"
    } else {
        title
    }
    val headingClick = category?.takeIf { searching && title != null && it.onOpen != null }
    CompositionLocalProvider(LocalSettingsGroupTitle provides title.orEmpty()) {
        if (!visible) {
            // Still composed (and empty) so its rows can report in; nothing shows.
            Box(Modifier.height(0.dp).fillMaxWidth()) {
                CompositionLocalProvider(LocalSettingsMatches provides matched) { content() }
            }
            return@CompositionLocalProvider
        }
        Column(Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
            if (heading != null) {
                Text(
                    heading.uppercase(),
                    color = DesktopSecondary.copy(alpha = 0.80f),
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    letterSpacing = 1.3.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .then(
                            if (headingClick != null) {
                                Modifier.clip(RoundedCornerShape(6.dp)).clickable { headingClick.onOpen?.invoke(headingClick.category) }
                            } else {
                                Modifier
                            },
                        )
                        .padding(start = 16.dp, top = 8.dp, bottom = 8.dp, end = 6.dp),
                )
            }
            val groupShape = RoundedCornerShape(14.dp)
            val dark = LocalDesktopDark.current
            Box(
                Modifier
                    .fillMaxWidth()
                    .shadow(
                        elevation = if (dark) 10.dp else 4.dp,
                        shape = groupShape,
                        ambientColor = Color.Black.copy(alpha = if (dark) 0.22f else 0.08f),
                        spotColor = Color.Black.copy(alpha = if (dark) 0.22f else 0.08f),
                    )
                    .clip(groupShape)
                    .background(Ink.copy(alpha = if (dark) 0.055f else 0.04f))
                    .border(
                        width = 0.75.dp,
                        color = if (dark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.08f),
                        shape = groupShape,
                    )
                    .padding(horizontal = 16.dp, vertical = 2.dp),
            ) {
                Column(Modifier.fillMaxWidth()) {
                    CompositionLocalProvider(
                        LocalSettingsQuery provides if (wholeGroup) SettingsQuery("") else query,
                        LocalSettingsMatches provides matched,
                    ) {
                        content()
                    }
                }
            }
        }
    }
}

/** What the settings field is filtering on; empty when the field is. */
private val LocalSettingsQuery = compositionLocalOf { SettingsQuery("") }

/** Whether the field has anything typed, even where a group's own name has already settled its rows. */
private val LocalSettingsSearching = compositionLocalOf { false }

/** How many rows are on screen because of the search, kept by the rows as they are drawn. */
private val LocalSettingsTally = compositionLocalOf<androidx.compose.runtime.MutableIntState?> { null }

/** The page the rows being drawn belong to, and the way to open it. */
private class SettingsCategoryContext(
    val category: DesktopSettingsCategory,
    /** Null on the page itself, where a heading doesn't need to say which page it is on. */
    val onOpen: ((DesktopSettingsCategory) -> Unit)?,
)

private val LocalSettingsCategory = compositionLocalOf<SettingsCategoryContext?> { null }

/** The title of the group whose rows are being drawn, so a search can land on it too. */
private val LocalSettingsGroupTitle = compositionLocalOf { "" }

/** Where a row tells its group that it survived the filter, so an empty group can hide its name. */
private val LocalSettingsMatches = compositionLocalOf<MutableList<String>?> { null }

/**
 * Whether a row with this text belongs on screen, and registering it with its group when it does.
 * A row answers to its own title and subtitle, and to its group's and page's names. Rows call this
 * first and return early when it is false.
 */
@Composable
private fun settingsRowVisible(title: String, subtitle: String = ""): Boolean {
    val query = LocalSettingsQuery.current
    val searching = LocalSettingsSearching.current
    val groupTitle = LocalSettingsGroupTitle.current
    val categoryTitle = LocalSettingsCategory.current?.category?.title()
    val hit = query.isEmpty || query.matches(title, subtitle, groupTitle, categoryTitle)
    val matches = LocalSettingsMatches.current
    val tally = LocalSettingsTally.current
    DisposableEffect(hit, title, matches, searching, tally) {
        if (hit) {
            matches?.add(title)
            if (searching) tally?.let { it.intValue++ }
        }
        onDispose {
            if (hit) {
                matches?.remove(title)
                if (searching) tally?.let { it.intValue-- }
            }
        }
    }
    return hit
}

/**
 * The line under the search field while something is typed: how many settings answered, and — when
 * only the loose reading found any — that these are near misses rather than exact matches.
 */
@Composable
private fun SettingsSearchSummary(count: Int, approximate: Boolean) {
    val tint = if (approximate) MaterialTheme.colorScheme.tertiary else DesktopSecondary
    val text = if (approximate) {
        DesktopStrings.format(
            if (count == 1) "d_settings_search_approximate_one" else "d_settings_search_approximate_other",
            count,
            fallback = if (count == 1) "No exact match · %d similar setting" else "No exact match · %d similar settings",
        )
    } else {
        DesktopStrings.format(
            if (count == 1) "d_settings_search_results_one" else "d_settings_search_results_other",
            count,
            fallback = if (count == 1) "%d setting" else "%d settings",
        )
    }
    Row(Modifier.padding(start = 6.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(
            if (approximate) Icons.Rounded.AutoAwesome else Icons.Rounded.Search,
            null,
            tint = tint,
            modifier = Modifier.size(14.dp),
        )
        Spacer(Modifier.width(6.dp))
        Text(text, color = tint, style = MaterialTheme.typography.bodySmall)
    }
}

/**
 * The main page's list of pages, filed under their [DesktopSettingsCluster]: a glyph and a name
 * each, a line naming a few of the settings inside, and a chevron into it.
 */
@Composable
private fun DesktopSettingsCategoryList(onOpen: (DesktopSettingsCategory) -> Unit) {
    DesktopSettingsCategory.entries.groupBy { it.cluster }.forEach { (cluster, pages) ->
        SettingsGroup(cluster.title()) {
            pages.forEachIndexed { index, cat ->
                if (index > 0) SettingsDivider(indent = 36.dp)
                SettingsNavigationRow(
                    title = cat.title(),
                    subtitle = cat.preview.takeIf { it.isNotEmpty() }?.joinToString(" · "),
                    icon = cat.icon,
                    onClick = { onOpen(cat) },
                )
            }
        }
    }
}

/**
 * "Looking for something else?" at the foot of a page, then [current]'s three neighbours — each
 * just its glyph and name. A blue wash sets it apart from the settings above without raising its voice.
 */
@Composable
private fun DesktopSettingsElsewhereCard(current: DesktopSettingsCategory, onOpen: (DesktopSettingsCategory) -> Unit) {
    val page = MaterialTheme.colorScheme.background
    val wash = when (page) {
        Color.Black -> Color(0xFF081327)
        Color.White -> Color(0xFFE4EAF6)
        // Any other page: the same blue, laid lightly over that page's own card.
        else -> Color(0xFF4C6DB0)
            .copy(alpha = if (page.luminance() < 0.5f) 0.10f else 0.14f)
            .compositeOver(MaterialTheme.colorScheme.surfaceVariant)
    }
    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = 12.dp, bottom = 22.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(wash)
            .padding(top = 16.dp, bottom = 6.dp),
    ) {
        Text(
            DesktopStrings["d_settings_elsewhere_title", "Looking for something else?"],
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 6.dp),
        )
        current.neighbours.forEach { cat ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .desktopRowClickable(onClick = { onOpen(cat) })
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(cat.icon, null, tint = MaterialTheme.colorScheme.onBackground, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(14.dp))
                Text(
                    cat.title(),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Icon(BitChordIcons.ChevronRight, null, tint = DesktopSecondary.copy(alpha = 0.7f), modifier = Modifier.size(19.dp))
            }
        }
    }
}

@Composable
internal fun SettingsDivider(modifier: Modifier = Modifier, indent: Dp = 0.dp) {
    HorizontalDivider(
        modifier = modifier.padding(start = indent),
        thickness = 0.5.dp,
        color = Ink.copy(alpha = 0.09f),
    )
}

/** A settings row that opens something rather than toggling it. */
@Composable
private fun SettingsNavigationRow(
    title: String,
    subtitle: String? = null,
    icon: ImageVector? = null,
    onClick: () -> Unit,
) {
    if (!settingsRowVisible(title, subtitle ?: "")) return
    val hoverInteraction = remember { MutableInteractionSource() }
    val hovered by hoverInteraction.collectIsHoveredAsState()
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (hovered) Ink.copy(alpha = 0.04f) else Color.Transparent)
            .hoverable(hoverInteraction)
            .desktopRowClickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = if (icon != null) 12.dp else 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(
                icon,
                null,
                tint = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(12.dp))
            Text(
                title,
                fontSize = 15.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.Normal,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.width(12.dp))
                Text(
                    subtitle,
                    fontSize = 13.5.sp,
                    lineHeight = 18.sp,
                    color = DesktopSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 260.dp),
                )
            }
            Spacer(Modifier.width(6.dp))
        } else {
            Column(Modifier.weight(1f)) {
                Text(
                    title,
                    fontSize = 15.sp,
                    lineHeight = 20.sp,
                    fontWeight = FontWeight.Normal,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                if (!subtitle.isNullOrBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        subtitle,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        color = DesktopSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
        }
        Icon(
            BitChordIcons.ChevronRight,
            null,
            tint = DesktopSecondary.copy(alpha = 0.65f),
            modifier = Modifier.size(16.dp),
        )
    }
}

@Composable
private fun SettingsNavigationRow(title: String, subtitle: String, onClick: () -> Unit) {
    SettingsNavigationRow(title = title, subtitle = subtitle, icon = null, onClick = onClick)
}

/** A settings row whose control is a slider, with its value read out beside the title. */
/** Material's slider with the step ticks and end-stop dot taken off, as Android draws them. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DesktopBareSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    onValueChangeFinished: (() -> Unit)? = null,
) {
    val colors = SliderDefaults.colors(
        thumbColor = Ink,
        activeTrackColor = Ink,
        inactiveTrackColor = Ink.copy(alpha = 0.24f),
    )
    Slider(
        value = value,
        onValueChange = onValueChange,
        onValueChangeFinished = onValueChangeFinished,
        valueRange = valueRange,
        steps = steps,
        colors = colors,
        track = { state ->
            SliderDefaults.Track(
                sliderState = state,
                colors = colors,
                drawStopIndicator = null,
                drawTick = { _, _ -> },
            )
        },
        modifier = modifier,
    )
}

@Composable
private fun SettingsToggle(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) = SettingsToggle(
    title = title,
    subtitle = subtitle,
    checked = checked,
    badge = null,
    onCheckedChange = onCheckedChange,
)

@Composable
private fun SettingsToggle(
    title: String,
    subtitle: String,
    checked: Boolean,
    badge: String?,
    onCheckedChange: (Boolean) -> Unit,
) {
    if (!settingsRowVisible(title, subtitle)) return
    val hoverInteraction = remember { MutableInteractionSource() }
    val hovered by hoverInteraction.collectIsHoveredAsState()
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (hovered) Ink.copy(alpha = 0.04f) else Color.Transparent)
            .hoverable(hoverInteraction)
            .desktopRowClickable { onCheckedChange(!checked) }
            .padding(horizontal = 4.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    title,
                    fontSize = 15.sp,
                    lineHeight = 20.sp,
                    fontWeight = FontWeight.Normal,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                if (!badge.isNullOrBlank()) {
                    Spacer(Modifier.width(8.dp))
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(DesktopDestructive.copy(alpha = 0.20f))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    ) {
                        Text(
                            badge,
                            color = DesktopDestructive,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
            if (subtitle.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    subtitle,
                    color = DesktopSecondary,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    maxLines = 3,
                )
            }
        }
        Spacer(Modifier.width(18.dp))
        DesktopSettingsSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

/** A "clear" row that asks first: every clear on this page throws something away. */
@Composable
private fun SettingsClearRow(
    title: String,
    subtitle: String,
    confirmTitle: String,
    warning: String,
    onConfirm: () -> Unit,
) {
    var asking by remember { mutableStateOf(false) }
    SettingsRow(Icons.Rounded.DeleteSweep, title, subtitle) { asking = true }
    if (asking) {
        DesktopAlertDialog(
            onDismissRequest = { asking = false },
            title = { Text(confirmTitle) },
            text = { Text(warning, color = DesktopSecondary, textAlign = TextAlign.Center) },
            confirmButton = {
                TextButton(onClick = { asking = false; onConfirm() }) {
                    Text(title, color = DesktopAccent)
                }
            },
            dismissButton = {
                TextButton(onClick = { asking = false }) {
                    Text(DesktopStrings["cancel", "Cancel"], color = DesktopSecondary)
                }
            },
        )
    }
}

@Composable
private fun SettingsRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: (() -> Unit)? = null,
) {
    if (!settingsRowVisible(title, subtitle)) return
    Row(
        Modifier
            .fillMaxWidth()
            .desktopRowClickable(enabled = onClick != null) { onClick?.invoke() }
            .padding(vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            icon,
            null,
            tint = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                title,
                fontSize = 15.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.Normal,
                color = MaterialTheme.colorScheme.onBackground,
            )
            if (subtitle.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    subtitle,
                    color = DesktopSecondary,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    maxLines = 3,
                )
            }
        }
        if (onClick != null) {
            Spacer(Modifier.width(10.dp))
            Icon(
                BitChordIcons.ChevronRight,
                null,
                tint = DesktopSecondary.copy(alpha = 0.65f),
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
private fun DesktopActionButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Row(modifier.clip(CircleShape).background(DesktopAccent).clickable(onClick = onClick).padding(horizontal = 18.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = InkInverse, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(label, color = InkInverse, fontWeight = FontWeight.SemiBold)
    }
}

private fun SearchResult.key(): String = when (this) {
    is SearchResult.TopTrack -> "track:${song.videoId}"
    is SearchResult.Track -> "track:${song.videoId}"
    is SearchResult.Browse -> "browse:${item.browseId}"
}

private fun ShelfItem.toSong(): Song {
    val parts = subtitle.split(" • ", " · ", " | ").filter(String::isNotBlank)
    // Android's InnertubeParser uses the first non-type/non-tally segment.
    val artist = parts.firstOrNull {
        !it.matches(SHELF_DURATION) &&
            it.lowercase() !in SHELF_TYPE_WORDS &&
            !it.matches(SHELF_TALLY)
    } ?: "Unknown Artist"
    return Song(
        videoId = videoId.orEmpty(),
        title = title,
        artist = artist,
        thumbnailUrl = thumbnailUrl,
        durationText = parts.firstOrNull { it.matches(SHELF_DURATION) },
    )
}

private fun String.isUnknownArtist(): Boolean =
    trim().equals("unknown", ignoreCase = true) ||
        trim().equals("unknown artist", ignoreCase = true) ||
        trim().equals("unknown artist(s)", ignoreCase = true) ||
        isBlank()

private val SHELF_DURATION = Regex("""\d{1,2}:\d{2}(?::\d{2})?""")
private val SHELF_TALLY = Regex("[0-9,.]+\\s*(?:views?|likes?|songs?)", RegexOption.IGNORE_CASE)
private val SHELF_TYPE_WORDS = setOf("song", "video", "album", "ep", "single", "playlist", "mix")

private fun formatTime(ms: Long): String {
    val totalSeconds = (ms / 1_000L).coerceAtLeast(0L)
    return "%d:%02d".format(totalSeconds / 60, totalSeconds % 60)
}

private fun formatCollectionDuration(totalSeconds: Long): String {
    val minutes = totalSeconds / 60L
    return if (minutes < 60L) {
        "$minutes min"
    } else {
        "${minutes / 60L} hr ${minutes % 60L} min"
    }
}

private fun formatSleepTimer(ms: Long): String = formatTime(ms)
