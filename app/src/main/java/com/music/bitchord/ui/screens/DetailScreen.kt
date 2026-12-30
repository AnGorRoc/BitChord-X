package com.music.bitchord.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.PickVisualMediaRequest
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Spring
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import coil3.request.CachePolicy
import com.music.bitchord.ui.components.touchTarget
import com.music.bitchord.ui.components.PullToRefresh
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import java.io.File
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import com.music.bitchord.data.artwork.CustomArtworkStore
import com.music.bitchord.ui.components.SquareImageCropperDialog
import com.music.bitchord.ui.components.FastScroller
import com.music.bitchord.ui.components.SectionIndexer

import com.music.bitchord.ui.components.trackArtSize
import com.music.bitchord.R

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import com.music.bitchord.ui.AppUi
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import com.music.bitchord.ui.components.liquidGlassRim
import com.music.bitchord.ui.components.continuous
import com.music.bitchord.ui.components.FadingText
import com.music.bitchord.ui.components.longPressMenuClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import com.music.bitchord.download.Downloads
import com.music.bitchord.data.model.LibraryState
import com.music.bitchord.data.settings.SongSwipeAction
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.border
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.compose.AsyncImagePainter
import coil3.request.ImageRequest
import coil3.request.crossfade
import coil3.request.transformations
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableFloatStateOf
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Album
import com.music.bitchord.data.LocalGroups
import com.music.bitchord.data.OfflinePlaylists
import com.music.bitchord.data.YtMusicRepository
import com.music.bitchord.data.matchesSearch
import com.music.bitchord.data.sortedForLibrary
import com.music.bitchord.data.useTrackTags
import com.music.bitchord.ui.components.CoverPlaceholder
import com.music.bitchord.data.canvas.AppleArtistArt
import com.music.bitchord.data.canvas.AppleAlbumArtRepository
import com.music.bitchord.data.canvas.AppleAlbumLogo
import com.music.bitchord.data.DebugLog as Log
import com.music.bitchord.data.canvas.AppleArtistArtRepository
import com.music.bitchord.data.canvas.appleCatalogue
import com.music.bitchord.data.canvas.ArtistSignature
import com.music.bitchord.data.canvas.ArtistSignatureRepository
import com.music.bitchord.data.canvas.InkRecolorTransformation
import com.music.bitchord.data.canvas.SignatureInkTransformation
import com.music.bitchord.data.canvas.keyColors
import com.music.bitchord.data.canvas.CanvasArtwork
import com.music.bitchord.data.canvas.CanvasSource
import com.music.bitchord.data.canvas.CanvasRepository
import com.music.bitchord.data.model.BrowseType
import com.music.bitchord.data.model.USER_PAGE_SUBTITLE
import com.music.bitchord.data.model.DetailPage
import com.music.bitchord.data.model.CARD_ART_PX
import com.music.bitchord.data.model.HEADER_ART_PX
import com.music.bitchord.data.model.ROW_ART_PX
import com.music.bitchord.data.model.HomeShelf
import com.music.bitchord.data.model.isArtistShelf
import com.music.bitchord.data.model.ShelfItem
import com.music.bitchord.data.settings.LocalMusicSort
import com.music.bitchord.data.settings.SongSort
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.model.SubscriptionState
import com.music.bitchord.data.model.UiState
import com.music.bitchord.data.model.artworkAt
import com.music.bitchord.data.model.durationMillis
import com.music.bitchord.data.model.playingRowMatcher
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.ui.components.DownloadedBadge
import com.music.bitchord.ui.components.ExplicitSongTitle
import com.music.bitchord.ui.components.LIBRARY_GRID_SPACING
import com.music.bitchord.ui.components.PrefetchArtworkAhead
import com.music.bitchord.ui.components.MessageState
import com.music.bitchord.ui.components.PAGE_GUTTER
import com.music.bitchord.ui.components.NUMBERED_ROW_DIVIDER_INSET
import com.music.bitchord.ui.components.RowMoreButton
import com.music.bitchord.ui.components.ROW_DIVIDER_INSET
import com.music.bitchord.ui.components.SHELF_CARD_WIDTH
import com.music.bitchord.ui.components.SongRow
import com.music.bitchord.ui.components.SearchPlayingBars
import com.music.bitchord.ui.components.libraryGrid
import com.music.bitchord.ui.components.lightweightLiquidGlass
import com.music.bitchord.ui.components.thumbnailBorder
import com.music.bitchord.ui.components.detailSkeleton
import com.music.bitchord.ui.components.topBarContentPadding
import com.music.bitchord.ui.components.trackColumnWidth
import com.music.bitchord.ui.haptics.Haptic
import com.music.bitchord.ui.haptics.rememberHaptics
import com.music.bitchord.ui.icons.BitChordIcons
import com.music.bitchord.ui.icons.SfIcons
import com.music.bitchord.ui.player.CanvasArtworkPlayer
import com.music.bitchord.ui.theme.ArtworkPalette
import com.music.bitchord.ui.theme.PageTheme
import com.music.bitchord.ui.theme.rememberArtworkPalette
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.layout
import com.music.bitchord.ui.graphics.ColorUtils
import com.music.bitchord.ui.graphics.FADE_CURVE_STOPS
import com.music.bitchord.ui.graphics.smootherStep
import kotlin.math.roundToInt
import java.util.Locale

/** The page's list under the tabs' pull-to-refresh, or bare where the page has none. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun DetailPull(
    state: PullToRefreshState?,
    refreshing: Boolean,
    onRefresh: (() -> Unit)?,
    content: @Composable () -> Unit,
) {
    if (state == null || onRefresh == null) {
        content()
    } else {
        PullToRefresh(refreshing = refreshing, onRefresh = onRefresh, state = state, content = content)
    }
}

private const val FULL_BLEED_MAX_HEIGHT = 0.62f
private const val FULL_BLEED_FADE_FRACTION = 0.42f

// Taller than the square sleeve, cropped at the sides.
private const val FULL_BLEED_HEIGHT_RATIO = 1.12f
private val FULL_BLEED_TITLE_OVERLAP = 44.dp

private const val MAX_ARTIST_SONGS = 20
private const val SONGS_PER_COLUMN = 4
private const val ARTIST_ROW_MAX_ITEMS = 5

/** The artist photo, very slightly taller than it is wide. */
private const val ARTIST_PHOTO_RATIO = 0.75f

/** The framed sleeve on a release page, as a fraction of the page width. */
private const val SLEEVE_FRACTION = 0.76f

/** ...and of its height, so a landscape window still shows the title under it. */
private const val SLEEVE_MAX_HEIGHT = 0.5f

private val SLEEVE_SHAPE = RoundedCornerShape(12.dp)
private val SLEEVE_SHADOW = 18.dp

/** Shuffle and Add to Library either side of the release page's Play pill. */
private val RELEASE_SIDE_BUTTON = 50.dp
private val RELEASE_ACTION_GAP = 14.dp

/** Past this the Play pill stops growing, so a tablet doesn't get a bar. */
private val RELEASE_ACTIONS_MAX_WIDTH = 420.dp
private val PILL_SHAPE = RoundedCornerShape(12.dp)

/**
 * Where the search field sits once it is open — directly under the header,
 * which is item zero. The one place that has to know, so that opening the
 * search can carry the page up to it.
 */
private const val SEARCH_ITEM_INDEX = 1

/** The inset the header text and the action pills share. */
private val HEADER_GUTTER = PAGE_GUTTER + 8.dp

/** The artist bio and everything below it: the page edge every page shares. */
private val ARTIST_CONTENT_GUTTER = PAGE_GUTTER

/**
 * How far past the foot of the artist photo the name is allowed to hang.
 *
 * Sat flush to the bottom of the picture it lands wherever the picture happens
 * to be busy, and on a photo with anything going on down there the name reads
 * as part of it rather than as a caption to it. Dropped clear, it sits on the
 * blurred colour instead, which has nothing in it to compete.
 */
private val HEADER_DROP = 44.dp

/** How far the artist name/logo and everything under it sit above the usual [HEADER_DROP]. */
private val ARTIST_HEADER_LIFT = 64.dp

/** The artist action row: a large Play flanked by two smaller glass circles. */
private val ARTIST_PLAY_BUTTON = 70.dp

/** A larger share of a smaller circle than the release headers' 0.44. */
private const val ARTIST_PLAY_ICON_SCALE = 0.56f
private val ARTIST_SIDE_BUTTON = 52.dp
private val ARTIST_ACTION_GAP = 24.dp

/** The title logo's widest share of the page, and tallest share of the photo. */
private const val ARTIST_LOGO_WIDTH = 0.82f

/** The signature closing the About section. */
private val ABOUT_LOGO_HEIGHT = 56.dp

/** A signature is drawn at this share of a title logo's size. */
private const val SIGNATURE_SCALE = 0.7f
private const val ARTIST_LOGO_MAX_HEIGHT = 0.30f

private const val LOGO_RETRIES = 2
private const val LOGO_RETRY_DELAY_MS = 800L

/** Vector signatures decode at this width so small files stay crisp laid out large. */
private const val SVG_DECODE_WIDTH = 1600

private val CREDIT_SEPARATOR = Regex(""",\s|\s&\s|\s(?:x|and|feat\.?|ft\.?|with)\s""", RegexOption.IGNORE_CASE)

/** Whether this reads as several artists credited together rather than one name. */
private fun String.looksLikeCredit() = CREDIT_SEPARATOR.containsMatchIn(this)

/**
 * Album / artist / playlist page. Rendered inside the main content area
 * rather than as a sheet, so the tab bar and mini player stay visible.
 *
 * The page paints itself in the artwork's own colours — one solid tint behind
 * everything, secondary text in a lighter shade of the same hue, and an accent
 * taken off the sleeve for whatever is playing. See [rememberArtworkPalette]
 * for how those are derived and kept legible.
 *
 * A release is one layer: the list, sleeve and all, on a flat colour. An
 * artist page adds [PageBackground] under it — the photograph, dissolving into
 * the tint — since that picture runs edge to edge up under the bar. Nothing in
 * either is re-blurred while the page scrolls.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun DetailScreen(
    page: DetailPage,
    currentSong: Song?,
    isPlaying: Boolean,
    onSongClick: (List<Song>, Int) -> Unit,
    onSongLongPress: (Song) -> Unit,
    onSongSwipe: (Song) -> Unit,
    onSongSwipeAction: ((Song, SongSwipeAction) -> Unit)? = null,
    onSongHoldPlaylist: ((Song) -> Unit)? = null,
    /** A tap on a playlist's name: its edit sheet, in place of the logo menu an album's name opens. */
    onEditPlaylist: (() -> Unit)? = null,
    onShuffle: (List<Song>) -> Unit,
    onPlayAll: ((List<Song>) -> Unit)? = null,
    onSectionItemClick: (ShelfItem) -> Unit,
    onArtistClick: ((String, String) -> Unit)?,
    onAddSuggested: (Song) -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
    activeShelf: HomeShelf? = null,
    onActiveShelfChange: (HomeShelf?) -> Unit = {},
    /**
     * Holding one of the album cards on an artist page — the same menu the
     * shelves on every other tab open, so a release can be queued from
     * wherever it is seen rather than only from its own page.
     */
    onSectionItemLongPress: ((ShelfItem) -> Unit)? = null,
    /**
     * Whether the filter box is open under the header. Owned by the caller
     * because the control that opens it sits in the top bar, beside the sort
     * and overflow buttons, not on this page.
     */
    searching: Boolean = false,
    onSearchingChange: (Boolean) -> Unit = {},
    /**
     * Saves this release to the account's library, or takes it out —
     * [DetailPage.library] says which way round. Null hides the control
     * entirely, which is the answer for a guest and for the pages YouTube never
     * offers to save; there is nothing to show a signed-out user here that
     * wouldn't just be refused.
     */
    onToggleLibrary: (() -> Unit)? = null,
    /**
     * Subscribes to this artist's channel, or unsubscribes —
     * [DetailPage.subscription] says which way round. The artist page's answer
     * to [onToggleLibrary], and null in the same circumstances: a guest, or a
     * page whose header never offered the button.
     */
    onToggleSubscription: (() -> Unit)? = null,
    /** Library state of releases shown as cards on this page, by browse id. */
    releaseLibrary: Map<String, LibraryState> = emptyMap(),
    onLoadReleaseLibrary: ((String) -> Unit)? = null,
    /** Null where saving isn't offered — a guest. */
    onToggleReleaseLibrary: ((String) -> Unit)? = null,
    /**
     * How the track list is ordered — the release's own running order by
     * default, or alphabetical. Owned by the caller rather than this page
     * because the control for it lives in the top bar, alongside the account
     * photo, not in this header.
     */
    songSort: SongSort = SongSort.DEFAULT,
    /**
     * Set when this page is a device folder — Downloads, Local Music and the
     * like. The header is the same as any playlist's; under it, instead of one
     * running order, come the folder's Songs / Artists / Albums tabs. See
     * [LocalFolder].
     */
    folder: LocalFolder? = null,
    /**
     * Set while this playlist's songs are being rearranged: drawn in place of
     * the track list, over the same page colour, and handed the page's
     * [ArtworkPalette] so it reads as this page rather than a sheet over it.
     */
    reorder: (@Composable (ArtworkPalette) -> Unit)? = null,
    /**
     * Deletes this release/playlist if it belongs to the user or is stored on this device.
     * Null hides the delete button.
     */
    onDelete: (() -> Unit)? = null,
    /**
     * Reads this album, playlist or artist again — a pull at the top of the
     * page, the same as the tabs'. Null leaves the pull to the list.
     */
    onRefresh: (() -> Unit)? = null,
    /** Whether the reload [onRefresh] started is still running. */
    refreshing: Boolean = false,
    /**
     * This page's pull, hoisted like the tabs': the top bar draws the puck,
     * so it has to follow the same drag. Null leaves the pull to the list.
     */
    pullState: PullToRefreshState? = null,
) {
    val rawSongs = (page.songs as? UiState.Success)?.data.orEmpty()
    // A folder keeps its own sort — the one its top bar menu sets — rather
    // than the per-page one a release takes.
    val folderSort = folder?.sort
    // Offline, what can be played comes first and the rest follows, dimmed. It is a view of the list, so
    // the playlist's own order is back the moment the connection is.
    val offlinePlayable by com.music.bitchord.data.offline.OfflineLibrary.playable.collectAsStateWithLifecycle()
    val songs = remember(rawSongs, songSort, folderSort, offlinePlayable) {
        val ordered = if (folderSort != null) rawSongs.sortedForLibrary(folderSort) else rawSongs.sortedForDetail(songSort)
        com.music.bitchord.data.offline.OfflineLibrary.arranged(ordered, offlinePlayable)
    }
    // What a numbered row shows regardless of [songSort] — an album's track
    // numbers are the sleeve's own and must not relabel themselves to match
    // wherever a sort put the row. An album grouped off a device's files
    // numbers from its tags where they say, since a release with a track
    // missing must not renumber the rest.
    val originalTrackNumbers = remember(rawSongs) {
        val byTag = rawSongs.useTrackTags()
        rawSongs.withIndex().associate { (i, s) -> s.videoId to ((if (byTag) s.trackNumber else null) ?: (i + 1)) }
    }
    val isArtist = page.type == BrowseType.ARTIST
    // A person's page, reached from the credit of a playlist they made: their playlists, not a catalogue.
    val isUser = isArtist && page.subtitle == USER_PAGE_SUBTITLE
    // Whether the top release card's album is already saved isn't on the shelf
    // item; it is read off the album once, as soon as the card is known.
    val topReleaseId = if (isArtist) page.sections.topRelease()?.browseId else null
    LaunchedEffect(topReleaseId) { topReleaseId?.let { onLoadReleaseLibrary?.invoke(it) } }
    // Apple Music's hero photo and title logo for this artist, found by name and
    // confirmed by a shared title in both catalogues — so it waits for the
    // page's songs. Null until (and unless) it arrives; the YouTube header
    // stands in meanwhile.
    val appleArtVersion by AppleArtistArtRepository.updates.collectAsStateWithLifecycle()
    var appleArt by remember(page.browseId) {
        mutableStateOf(if (isArtist) AppleArtistArtRepository.cached(page.browseId) else null)
    }
    LaunchedEffect(page.browseId, appleArtVersion) {
        if (isArtist) {
            AppleArtistArtRepository.cached(page.browseId)?.let { appleArt = it }
        }
    }
    val songsLoading = page.songs is UiState.Loading
    LaunchedEffect(page.browseId, page.title, songsLoading) {
        if (isArtist) {
            val cached = AppleArtistArtRepository.cached(page.browseId)
            if (cached != null) {
                appleArt = cached
            } else if (!songsLoading || page.sections.isNotEmpty()) {
                appleArt = AppleArtistArtRepository.artFor(page.browseId, page.title) { page.appleCatalogue() } ?: appleArt
            }
        }
    }
    // Secondary provider: handwritten signature from the user's own
    // artist-signature API. Drawn only when Apple has no title logo.
    val signatureEnabled by AppSettings.signatureApiEnabled.collectAsStateWithLifecycle()
    val signatureBaseUrl by AppSettings.signatureApiUrl.collectAsStateWithLifecycle()
    val signatureUpdates by ArtistSignatureRepository.updates.collectAsStateWithLifecycle()
    var signature by remember(page.browseId) { mutableStateOf<ArtistSignature?>(null) }
    // Opened from a track, the title is the whole credit ("A, B & C") until the
    // page loads and swaps in the one artist's name. Searching a credit finds
    // nobody, so a title that reads as several artists waits for that swap; any
    // other name starts the moment the page opens.
    val nameSettled = !page.title.looksLikeCredit() || page.songs !is UiState.Loading
    LaunchedEffect(page.browseId, page.title, nameSettled, signatureEnabled, signatureBaseUrl, signatureUpdates) {
        if (!isArtist || !nameSettled) return@LaunchedEffect
        val base = ArtistSignatureRepository.effectiveBaseUrl(signatureEnabled, signatureBaseUrl)
        if (base == null) {
            signature = null
            return@LaunchedEffect
        }
        // Bounded retries with backoff: a sleeping self-hosted API needs
        // ~30-60s to wake (Render free tier), and a single miss here would
        // otherwise stand until the page is reopened. Genuine misses aren't
        // cached, so retrying is cheap. Covers roughly a full wake cycle.
        val backoff = listOf(0L, 5_000L, 15_000L, 30_000L)
        for (wait in backoff) {
            if (wait > 0) delay(wait)
            signature = ArtistSignatureRepository.cached(page.title, base)
                ?: ArtistSignatureRepository.signatureFor(page.title, base)
                ?: signature
            if (signature != null) return@LaunchedEffect
        }
    }
    // Optional full-bleed header for album and playlist detail pages (off by default).
    val fullBleedArtwork by AppSettings.fullBleedDetailArtwork.collectAsStateWithLifecycle()
    val artPalette = rememberArtworkPalette(
        imageUrl = appleArt?.heroUrl ?: page.thumbnailUrl,
        keyColors = appleArt?.keyColors(),
    )
    // A full-bleed sleeve dissolves straight into the page, so the page takes
    // the colour of the sleeve's own foot and the text follows it.
    // Only where the sleeve really bleeds: collages and custom covers stay
    // framed (see ReleaseHeader), and their page keeps its usual tint.
    val context = LocalPlatformContext.current
    val customArtUpdates by CustomArtworkStore.updates.collectAsStateWithLifecycle()
    val sleeveBleeds = remember(page.browseId, fullBleedArtwork, isArtist, customArtUpdates) {
        fullBleedArtwork && !isArtist &&
            page.browseId != OFFLINE_MUSIC_BROWSE_ID &&
            !page.browseId.startsWith("charts:trending") &&
            com.music.bitchord.data.spotify.LocalPlaylistStore.getPlaylist(page.browseId).let {
                it == null || it.coverUrl != null
            } &&
            !(OfflinePlaylists.isOfflinePlaylist(page.browseId) && !OfflinePlaylists.isLikedPage(page.browseId)) &&
            CustomArtworkStore.getCoverPath(context, page.browseId) == null
    }
    val sleeveFoot = rememberSleeveFootColor(
        url = page.thumbnailUrl.artworkAt(HEADER_ART_PX).takeIf { sleeveBleeds },
        visibleWidth = 1f / FULL_BLEED_HEIGHT_RATIO,
    )
    val palette = remember(artPalette, sleeveFoot) { sleeveFoot?.let(artPalette::onPage) ?: artPalette }

    // Narrowing the running order in place — the release equivalent of the
    // filter box on the Local Music tab, and the one thing a long track list
    // needs that scrolling can't give it. [searching] says whether it is open;
    // the text itself is the page's, and goes when the box does: a filter left
    // on an album that was closed and reopened would be a page that appears to
    // have lost most of its tracks.
    var query by rememberSaveable(page.browseId) { mutableStateOf("") }
    // Whether the field still owes the keyboard an appearance. Held here rather
    // than in the field, which is a row in a lazy list: scrolled out of sight it
    // is disposed, and a field that asks for focus every time it is composed
    // would throw the keyboard back up each time it scrolled into view.
    var focusSearch by remember(page.browseId) { mutableStateOf(false) }
    val closeSearch = { onSearchingChange(false) }
    // Back closes the search first — this handler is registered after the one
    // that pops the page, so it is the one that answers while it's enabled.
    BackHandler(enabled = searching) { closeSearch() }

    // Each surviving row still knows where it sat in the full running order, so
    // an album's track numbers stay the album's rather than becoming positions
    // in the filtered list.
    val matches = remember(songs, query) { songs.matching(query) }
    // What a tap plays: the filtered set of tracks currently standing in the
    // list. When no filter is active, matches contains the full running order
    // and plays the complete release/playlist from the tapped position.
    val queue = remember(matches) { matches.map { it.value } }
    val isCurrentRow = remember(queue, currentSong) { playingRowMatcher(queue, currentSong) }
    val suggested = remember(page.suggestedSongs, query) {
        page.suggestedSongs.matching(query).map { it.value }
    }
    val isSuggestedCurrent = remember(suggested, currentSong) { playingRowMatcher(suggested, currentSong) }

    // A device folder's tab and Downloads selection. The selection answers
    // Back before the search does: it is registered after it, so it is asked
    // first while it is on.
    val folderState = folder?.state
    val folderGroups = if (folder != null && folderState != null) {
        rememberLocalFolderGroups(page.browseId, folder, folderState.tab, rawSongs, query)
    } else {
        emptyList()
    }
    BackHandler(enabled = folderState?.selecting == true) { folderState?.clear() }

    // What marks a row as already downloaded, tinted from the sleeve like the
    // rest of the page. Null on any page that is itself a reading of this
    // device — the Downloads folder, one downloaded playlist — where every row
    // qualifies and the badge would be decoration rather than information.
    val downloadedTint = palette.accent.takeUnless { page.browseId.startsWith("local:") || page.browseId.startsWith("radio:") }

    // The star on a liked track, as Apple Music marks one in an album or a
    // playlist. Not in Liked Music itself, or its device and Spotify copies,
    // where every row is liked and the star would say nothing.
    val likedTint = palette.accent.takeUnless {
        page.browseId.removePrefix("VL") == "LM" ||
            OfflinePlaylists.isLikedPage(page.browseId) ||
            com.music.bitchord.data.spotify.isSpotifyLikedCopy(page.browseId) ||
            page.browseId.startsWith("radio:")
    }

    // Animated cover art on the header, the same feature the player has.
    // Albums only: a playlist's artwork is a collage and an artist page's is a
    // photograph, and neither is something a label publishes a canvas for.
    val canvasEnabled by AppSettings.animatedCanvas.collectAsStateWithLifecycle()
    val prioritizeSpotifyCanvas by AppSettings.effectivePrioritizeSpotifyCanvas.collectAsStateWithLifecycle()
    val disableSpotifyCanvas by AppSettings.disableSpotifyCanvas.collectAsStateWithLifecycle()
    // The credit line the header shows is the artist as far as the catalogue
    // services are concerned. A browse card's subtitle sometimes omits it, in
    // which case the tracks themselves know who it is.
    val credit = page.headerLines(songs.size).first.ifBlank { songs.firstOrNull()?.artist.orEmpty() }
    var canvas by remember(page.browseId) { mutableStateOf<CanvasArtwork?>(null) }
    LaunchedEffect(page.browseId, page.title, credit, canvasEnabled, prioritizeSpotifyCanvas, disableSpotifyCanvas) {
        // An artist's clip is set below, by the lookup that finds it.
        if (isArtist) return@LaunchedEffect
        if (!canvasEnabled || page.type != BrowseType.ALBUM) {
            canvas = null
            return@LaunchedEffect
        }
        // As on the player: the credit fills in once the tracks load, so this
        // can run twice. Keep a clip that is already playing if the second
        // pass comes back empty.
        canvas = CanvasRepository.canvasForAlbum(page.title, credit) ?: canvas
    }

    val customAlbumLogoPath = remember(page.browseId, page.title, credit, customArtUpdates) {
        CustomArtworkStore.getLogoPath(context, page.browseId, page.title, credit)
    }

    var appleAlbumLogo by remember(page.browseId) {
        mutableStateOf(AppleAlbumArtRepository.cached(page.title, credit))
    }
    LaunchedEffect(page.browseId, page.title, credit) {
        if (isArtist || page.type != BrowseType.ALBUM || credit.isBlank()) return@LaunchedEffect
        withContext(Dispatchers.IO) {
            val found = AppleAlbumArtRepository.logoFor(page.title, credit)
            if (found != null) {
                appleAlbumLogo = found
            }
        }
    }

    val effectiveAlbumLogo = remember(customAlbumLogoPath, appleAlbumLogo) {
        if (customAlbumLogoPath != null) {
            AppleAlbumLogo(url = "file://$customAlbumLogoPath", isTransparent = true)
        } else {
            appleAlbumLogo
        }
    }

    var artistLogo by remember(credit) {
        mutableStateOf(AppleAlbumArtRepository.cachedArtistLogo(credit))
    }
    LaunchedEffect(credit) {
        if (credit.isBlank()) return@LaunchedEffect
        withContext(Dispatchers.IO) {
            val found = AppleAlbumArtRepository.artistLogoFor(credit)
            if (found != null) {
                artistLogo = found
            }
        }
    }

    // An artist's clip comes with the same Apple lookup as its photograph.
    val artistVideo = appleArt?.videoUrl
    LaunchedEffect(artistVideo, canvasEnabled) {
        if (isArtist) canvas = artistVideo?.takeIf { canvasEnabled }?.let { CanvasArtwork(url = it) }
    }
    val visibleCanvas = canvas?.takeIf { !disableSpotifyCanvas || it.source != CanvasSource.SPOTIFY }

    // Opening the search carries the page up to it, so the field lands just
    // clear of the frosted bar with the tracks under it rather than at the foot
    // of a screen still filled with artwork. Done as an effect rather than in
    // the tap, so the row it scrolls to is already in the list by the time it
    // runs.
    val searchStop = with(LocalDensity.current) { topBarContentPadding().roundToPx() }
    LaunchedEffect(searching) {
        if (searching) {
            focusSearch = true
            listState.animateScrollToItem(SEARCH_ITEM_INDEX, -searchStop)
        } else {
            query = ""
        }
    }

    AnimatedContent(
        targetState = activeShelf,
        transitionSpec = {
            fadeIn(animationSpec = tween(220)) togetherWith fadeOut(animationSpec = tween(180))
        },
        label = "artist_shelf_transition",
        modifier = modifier.fillMaxSize(),
    ) { targetShelf ->
        if (targetShelf == null) {
            // An artist's photograph dissolves into [ArtworkPalette.wash]; a
            // release's sleeve sits framed on one flat colour with nothing to
            // dissolve, so it takes the same [ArtworkPalette.background] the
            // bars at either end of the screen are already fading into.
            val isLightSystem = MaterialTheme.colorScheme.background.luminance() >= 0.5f
            val harmonyBase = remember(palette.wash, isLightSystem) {
                val hsl = FloatArray(3)
                ColorUtils.colorToHSL(palette.wash.toArgb(), hsl)
                val tunedLightness = if (isLightSystem) hsl[2].coerceIn(0.68f, 0.82f) else hsl[2].coerceIn(0.10f, 0.20f)
                val tunedSaturation = hsl[1].coerceIn(0.12f, 0.38f)
                Color(ColorUtils.HSLToColor(floatArrayOf(hsl[0], tunedSaturation, tunedLightness)))
            }
            // A full-bleed sleeve's page is its foot's colour; see [onPage].
            val pageColor = if (isArtist) harmonyBase else palette.background
            // The app washes the rest of the screen in it too: see PageColorReport.
            val colorReport = com.music.bitchord.ui.theme.LocalPageColorReport.current
            val reportKey = remember { Any() }
            // Only when it changes: a page on its way out must not take the report back.
            androidx.compose.runtime.LaunchedEffect(colorReport, pageColor) { colorReport.report(reportKey, pageColor) }
            androidx.compose.runtime.DisposableEffect(colorReport) { onDispose { colorReport.clear(reportKey) } }
            // ...while the page's own controls and rows take the scheme its colour needs.
            PageTheme(dark = if (sleeveFoot != null && !isArtist) pageColor.luminance() < PAGE_DARK_LUMINANCE else null) {
            BoxWithConstraints(Modifier.fillMaxSize().background(pageColor)) {
                // Measured rather than read off the window. The player runs
                // full-screen at every window size, so this page's own width in
                // landscape is the *whole* window. Straight off that width, the ratio hands back
                // a picture taller than the window itself — the artwork and track list
                // end up scrolled out of sight beneath what reads as a blank page.
                // Capping against the window's own height is what keeps the ratio's
                // math honest once the width it's fed is no longer guaranteed to be
                // the narrow one it was written for.
                val artHeight = (maxWidth / ARTIST_PHOTO_RATIO).coerceAtMost(maxHeight * 0.65f)
                val sleeveSize = (maxWidth * SLEEVE_FRACTION).coerceAtMost(maxHeight * SLEEVE_MAX_HEIGHT)
                val fullBleedSleeve = fullBleedArtwork && maxWidth <= maxHeight * FULL_BLEED_MAX_HEIGHT
                // A folder's grid view: the same column count the Library's
                // "Show all" grids reach at this width.
                val gridColumns = libraryGrid(maxWidth - PAGE_GUTTER * 2).columns

                // The artist photo is drawn behind the list rather than in it, so
                // both need to agree on its height without being able to ask each
                // other — see [artHeight]. A release has no such layer: its sleeve
                // is an ordinary item at the top of the list.
                if (isArtist) {
                    PageBackground(
                        page = page,
                        palette = palette,
                        canvas = visibleCanvas,
                        artHeight = artHeight,
                        listState = listState,
                        heroUrl = appleArt?.heroUrl,
                        harmonyBase = harmonyBase,
                        modifier = Modifier.matchParentSize(),
                    )
                }

                // The tracks start after the header, the search field when it is
                // open, and an album's about section, which sits ahead of them.
                // A folder lays out its own items, so only a plain track list is
                // prefetched.
                val songsFirstItem = 1 + (if (searching) 1 else 0) +
                    (if (page.type == BrowseType.ALBUM && !page.description.isNullOrBlank()) 1 else 0)
                PrefetchArtworkAhead(
                    state = listState,
                    artwork = if (folder != null || isArtist) {
                        emptyList()
                    } else {
                        List(songsFirstItem) { null } + matches.map { entry ->
                            // The cover each row loads: an album's rows keep their own
                            // sleeve, the rest fall back to the page's.
                            val song = entry.value
                            val cover = if (page.type == BrowseType.ALBUM) song.thumbnailUrl else song.thumbnailUrl ?: page.thumbnailUrl
                            cover.artworkAt(ROW_ART_PX)
                        }
                    },
                )

                // A pull from the top reloads the page, as on the tabs. The pull
                // takes the drag, so a full-bleed sleeve doesn't stretch with it.
                if (reorder != null) {
                    reorder(palette)
                } else DetailPull(
                    state = pullState,
                    refreshing = refreshing,
                    onRefresh = onRefresh.takeIf { folder == null },
                ) { LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    // The artist photo runs edge-to-edge up under the glass bar;
                    // a release header clears the bar itself, see [ReleaseHeader].
                    contentPadding = PaddingValues(bottom = contentPadding.calculateBottomPadding()),
                ) {
            item(key = "header") {
                if (isArtist) {
                    ArtistHeader(page = page, palette = palette, artHeight = artHeight, appleArt = appleArt, signature = signature)
                } else {
                    ReleaseHeader(
                        onEditPlaylist = onEditPlaylist,
                        page = page,
                        palette = palette,
                        sleeveSize = sleeveSize,
                        fullBleed = fullBleedSleeve,
                        canvas = visibleCanvas,
                        albumLogo = effectiveAlbumLogo,
                        isCustomAlbumLogo = customAlbumLogoPath != null,
                        artistLogo = artistLogo,
                        songs = songs,
                        onPlay = { (onPlayAll ?: { onSongClick(it, 0) })(songs) },
                        onShuffle = { onShuffle(songs) },
                        // A folder's credit says where its tracks live, not who made them.
                        onArtistClick = onArtistClick?.takeIf { folder == null },
                        onToggleLibrary = onToggleLibrary,
                        onDownloadAll = folder?.onDownload?.let { download -> { download(songs) } },
                        onDelete = onDelete,
                    )
                }
            }

            if (searching) {
                item(key = "search") {
                    DetailSearchField(
                        query = query,
                        onQueryChange = { query = it },
                        onClose = closeSearch,
                        autoFocus = focusSearch,
                        onFocused = { focusSearch = false },
                        palette = palette,
                    )
                }
            }

            val description = page.description

            if (songs.isNotEmpty() && isArtist) {
                item(key = "actions") {
                    ActionRow(
                        onPlay = { (onPlayAll ?: { onSongClick(it, 0) })(songs) },
                        onShuffle = { onShuffle(songs) },
                        subscription = page.subscription?.takeIf { onToggleSubscription != null },
                        onToggleSubscription = onToggleSubscription,
                        bottomSpace = 22.dp,
                        playColor = appleArt?.keyColor?.let { Color(it) },
                    )
                }
            }

            // The first release on the shelves below, pulled out as a card of its own.
            val topRelease = if (isArtist) page.sections.topRelease() else null
            if (topRelease != null) {
                item(key = "top-release") {
                    TopReleaseCard(
                        item = topRelease,
                        palette = palette,
                        onClick = { onSectionItemClick(topRelease) },
                        onLongPress = onSectionItemLongPress?.let { { it(topRelease) } },
                        saved = topRelease.browseId?.let { releaseLibrary[it]?.saved },
                        onToggleSaved = onToggleReleaseLibrary?.let { toggle ->
                            topRelease.browseId?.let { id -> { toggle(id) } }
                        },
                    )
                }
            }

            // YouTube's own editorial blurb — an album or an artist only, per
            // [DetailPage.description]. A playlist never carries one, and the
            // section is skipped for it even on the rare response that does.
            //
            // On an artist page it closes the page, after the shelves, rather
            // than sitting between the action row and the songs.
            // The artist's counts close it, under the text, so a page whose blurb is
            // empty still gets the section for them.
            val hasStats = isArtist &&
                (page.subscriberCountText != null || page.monthlyListenerCount != null)
            // The header holds Apple's logo here, so the ink goes at the foot of the page instead.
            val aboutSignature = if (isArtist && appleArt?.logoUrl != null) signature else null
            val showAbout = (!description.isNullOrBlank() &&
                (page.type == BrowseType.ALBUM || isArtist)) || hasStats || aboutSignature != null
            fun LazyListScope.aboutItem() {
                if (!showAbout) return
                item(key = "about") {
                    ArtistAboutCard(
                        title = stringResource(if (isUser) R.string.about_user else if (isArtist) R.string.about_artist else R.string.about_album),
                        text = description?.takeIf { it.isNotBlank() },
                        stats = if (hasStats) {
                            {
                                ArtistStatsRow(
                                    subscriberCountText = page.subscriberCountText,
                                    monthlyListenerCount = page.monthlyListenerCount,
                                    palette = palette,
                                )
                            }
                        } else null,
                        footer = aboutSignature?.let { sig ->
                            {
                                AboutSignature(
                                    signature = sig,
                                    name = page.title,
                                    palette = palette,
                                    horizontalPadding = 0.dp,
                                )
                            }
                        },
                        palette = palette,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = ARTIST_CONTENT_GUTTER)
                            .padding(top = 28.dp, bottom = 28.dp),
                    )
                }
            }

            when (val state = page.songs) {
                is UiState.Loading -> detailSkeleton(isArtist)
                is UiState.Error -> item { MessageState(state.message) }
                is UiState.Success -> if (folder != null && folderState != null) {
                    localFolderItems(
                        folder = folder,
                        state = folderState,
                        songs = queue,
                        groups = folderGroups,
                        query = query,
                        columns = gridColumns,
                        palette = palette,
                        currentSong = currentSong,
                        isPlaying = isPlaying,
                        onSongClick = onSongClick,
                        onSongLongPress = onSongLongPress,
                        onSongSwipe = onSongSwipe,
                        onSongSwipeAction = onSongSwipeAction,
                        onSongHoldPlaylist = onSongHoldPlaylist,
                    )
                } else if (isArtist && !isUser) {
                    // An artist's full song list would bury the album shelves, so
                    // it pages sideways four at a time and stops at twenty.
                    item {
                        val top = remember(state.data) { state.data.take(MAX_ARTIST_SONGS) }
                        val isArtistCurrent = remember(top, currentSong) { playingRowMatcher(top, currentSong) }
                        val chunkedTop = remember(top) { top.chunked(SONGS_PER_COLUMN) }
                        SectionHeading(
                            title = stringResource(R.string.top_songs),
                            palette = palette,
                            horizontalPadding = ARTIST_CONTENT_GUTTER,
                        )
                        BoxWithConstraints {
                            val columnWidth = trackColumnWidth(maxWidth)
                            val topSongsState = rememberLazyListState()
                            LazyRow(
                                state = topSongsState,
                                contentPadding = PaddingValues(horizontal = ARTIST_CONTENT_GUTTER),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                flingBehavior = rememberSnapFlingBehavior(lazyListState = topSongsState),
                            ) {
                                items(
                                    items = chunkedTop,
                                    key = { column -> column.firstOrNull()?.videoId ?: "" },
                                ) { column ->
                                    val columnIndex = chunkedTop.indexOf(column)
                                    Column(Modifier.width(columnWidth)) {
                                        column.forEachIndexed { rowIndex, song ->
                                            val songIndex = columnIndex * SONGS_PER_COLUMN + rowIndex
                                            CompactSongRow(
                                                song = song,
                                                palette = palette,
                                                onClick = { onSongClick(top, songIndex) },
                                                onLongPress = { onSongLongPress(song) },
                                                downloadedTint = downloadedTint,
                                                isCurrent = isArtistCurrent(song),
                                                isPlaying = isArtistCurrent(song) && isPlaying,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    // Every row on an album carries the same sleeve, which is
                    // already the largest thing on the page — Apple Music
                    // numbers those rows instead, and so does this.
                    val numbered = page.type == BrowseType.ALBUM
                    if (matches.isEmpty() && state.data.isNotEmpty()) {
                        item(key = "no-matches") {
                            MessageState(stringResource(R.string.nothing_matches, query))
                        }
                    }
                    itemsIndexed(
                        items = matches,
                        key = { _, entry -> "${entry.index}_${entry.value.videoId}" },
                    ) { position, entry ->
                        val song = entry.value
                        val isCurrent = isCurrentRow(song)
                        SongRow(
                            song = if (numbered || song.thumbnailUrl != null) {
                                song
                            } else {
                                song.copy(thumbnailUrl = page.thumbnailUrl)
                            },
                            onClick = {
                                onSongClick(queue, position)
                            },
                            onLongPress = { onSongLongPress(song) },
                            onSwipeToQueue = { onSongSwipe(song) },
                            onSwipeAction = onSongSwipeAction?.let { handler ->
                                { action -> handler(song, action) }
                            },
                            onSwipeHoldPlaylist = onSongHoldPlaylist?.let { handler ->
                                { handler(song) }
                            },
                            rowBackground = Color.Transparent,
                            // The track's place on the release, not its place in
                            // what the filter — or a sort — left standing.
                            trackNumber = originalTrackNumbers[song.videoId].takeIf { numbered },
                            subtitleColor = palette.onBackgroundVariant,
                            downloadedTint = downloadedTint,
                            likedTint = likedTint,
                            isCurrent = isCurrent,
                            isPlaying = isCurrent && isPlaying,
                            activeTint = palette.accent,
                            searchPlayingStyle = true,
                        )
                        if (position < matches.lastIndex) {
                            HorizontalDivider(
                                modifier = Modifier.padding(
                                    start = if (numbered) NUMBERED_ROW_DIVIDER_INSET else ROW_DIVIDER_INSET,
                                ),
                                thickness = 0.5.dp,
                                color = palette.divider,
                            )
                        }
                    }
                }
            }

            // Tracks YouTube offers to round the playlist out, never folded
            // into the list above — see [DetailPage.suggestedSongs].
            if (suggested.isNotEmpty()) {
                item(key = "suggested-heading") {
                    SectionHeading(stringResource(R.string.suggested), palette)
                }
                itemsIndexed(
                    suggested,
                    key = { _, song -> "suggested-${song.videoId}" },
                ) { index, song ->
                    SuggestedSongRow(
                        song = song,
                        palette = palette,
                        onClick = { onSongClick(suggested, index) },
                        onLongPress = { onSongLongPress(song) },
                        onAdd = { onAddSuggested(song) },
                        onSwipeToQueue = { onSongSwipe(song) },
                        onSwipeAction = onSongSwipeAction?.let { handler ->
                            { action -> handler(song, action) }
                        },
                        onSwipeHoldPlaylist = onSongHoldPlaylist?.let { handler ->
                            { handler(song) }
                        },
                        downloadedTint = downloadedTint,
                        isCurrent = isSuggestedCurrent(song),
                        isPlaying = isSuggestedCurrent(song) && isPlaying,
                    )
                    if (index < suggested.lastIndex) {
                        HorizontalDivider(
                            modifier = Modifier.padding(start = ROW_DIVIDER_INSET),
                            thickness = 0.5.dp,
                            color = palette.divider,
                        )
                    }
                }
            }

            // Releases and carousels (other albums, similar artists, etc.).
            // Keyed so a section that reloads or reorders keeps its carousel's scroll
            // position instead of rebinding by slot; the index keeps a repeated title unique.
            itemsIndexed(page.sections, key = { index, shelf -> "section_${index}_${shelf.title}" }) { _, shelf ->
                val displayItems = remember(shelf.items, page.browseId) {
                    val filtered = if (!isArtist) shelf.items.filter { it.browseId != page.browseId } else shelf.items
                    if (filtered.size > ARTIST_ROW_MAX_ITEMS) filtered.take(ARTIST_ROW_MAX_ITEMS) else filtered
                }
                if (displayItems.isNotEmpty()) {
                    val canShowAll = shelf.items.size > ARTIST_ROW_MAX_ITEMS
                    val isArtistSection = remember(displayItems) { shelf.isArtistShelf() }
                    Column(Modifier.padding(top = 22.dp)) {
                        SectionHeading(
                            title = shelf.title,
                            palette = palette,
                            onShowAll = if (canShowAll) { { onActiveShelfChange(shelf) } } else null,
                            horizontalPadding = ARTIST_CONTENT_GUTTER,
                        )
                        val carouselState = rememberLazyListState()
                        LazyRow(
                            state = carouselState,
                            contentPadding = PaddingValues(horizontal = ARTIST_CONTENT_GUTTER),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            flingBehavior = rememberSnapFlingBehavior(lazyListState = carouselState),
                        ) {
                            // Keyed on the id plus the position: a shelf can repeat an
                            // item, and a duplicate key would crash the row.
                            items(
                                count = displayItems.size,
                                key = { i ->
                                    val it = displayItems[i]
                                    "${it.browseId ?: it.videoId ?: it.title}:$i"
                                },
                            ) { i ->
                                val item = displayItems[i]
                                SectionCard(
                                    item = item,
                                    palette = palette,
                                    onClick = { onSectionItemClick(item) },
                                    onLongPress = onSectionItemLongPress?.let { { it(item) } },
                                    isCircular = isArtistSection,
                                    modifier = Modifier.width(if (item.isVideo) VIDEO_CARD_WIDTH else SHELF_CARD_WIDTH),
                                )
                            }
                        }
                    }
                }
            }
            aboutItem()
        }
                }

                val isAlphabeticalSort = if (folderSort != null) {
                    (folderSort == LocalMusicSort.TITLE_ASC || folderSort == LocalMusicSort.TITLE_DESC) &&
                        (folderState == null || folderState.tab == LocalFolderTab.SONGS)
                } else {
                    !isArtist && (songSort == SongSort.TITLE_ASC || songSort == SongSort.TITLE_DESC)
                }
                if (isAlphabeticalSort && matches.size > 20) {
                    FastScroller(
                        listState = listState,
                        itemCount = matches.size,
                        sectionNameForIndex = { idx ->
                            if (idx in matches.indices) {
                                SectionIndexer.getSectionName(matches[idx].value.title)
                            } else ""
                        },
                        contentPadding = contentPadding,
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(bottom = contentPadding.calculateBottomPadding()),
                    )
                }

                if (folder != null && folderState != null && folderState.selecting) {
                    LocalFolderSelectionBar(
                        folder = folder,
                        state = folderState,
                        songs = songs,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = topBarContentPadding(), start = PAGE_GUTTER, end = PAGE_GUTTER),
                    )
                }

    }
            }
} else {
    ArtistShelfGridPage(
        shelf = targetShelf,
        palette = palette,
        onItemClick = onSectionItemClick,
        onItemLongPress = onSectionItemLongPress,
        contentPadding = contentPadding,
    )
}
}
}

/**
 * An album or playlist, laid out as Apple Music does: the sleeve framed in the
 * middle of the page, the title, credit and meta under it, then Shuffle, a
 * labelled Play pill and Add to Library across one row.
 *
 * One flat page colour behind all of it — the sleeve is a picture *on* the
 * page, not the page's top edge, so there is nothing to blend into and no
 * layer drawn behind the list. Search, sort and the overflow menu are the top
 * bar's, not this header's.
 */
@Composable
private fun ReleaseHeader(
    page: DetailPage,
    palette: ArtworkPalette,
    sleeveSize: Dp,
    fullBleed: Boolean = false,
    canvas: CanvasArtwork?,
    albumLogo: AppleAlbumLogo? = null,
    isCustomAlbumLogo: Boolean = false,
    artistLogo: AppleAlbumLogo? = null,
    songs: List<Song>,
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
    onArtistClick: ((String, String) -> Unit)?,
    onToggleLibrary: (() -> Unit)?,
    /** The Cached songs folder's: saves every track on it to Downloads. Null hides it. */
    onDownloadAll: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
    onEditPlaylist: (() -> Unit)? = null,
) {
    val (credit, meta) = page.headerLines(songs.size, songs.playtime())
    // Every row on a release carries the same credit — see [pageCredit] — so
    // the first one speaks for the whole page, the same source the rows'
    // own long-press "Open artist" already reads from.
    val artist = songs.firstOrNull()
    val isOfflineMusicPage = page.browseId == OFFLINE_MUSIC_BROWSE_ID
    // A playlist kept on this device, an imported one included, has no cover of its own: it gets
    // the same collage as the generated ones, and repeats what it has when it has fewer than four.
    val localStorePlaylist = remember(page.browseId) {
        com.music.bitchord.data.spotify.LocalPlaylistStore.getPlaylist(page.browseId)
    }
    val isLocalStorePlaylist = localStorePlaylist != null
    // A copy of an Apple Music / Spotify playlist shows that playlist's own cover.
    val hasSourceCover = localStorePlaylist?.coverUrl != null
    val isOfflinePlaylist = remember(page.browseId) {
        OfflinePlaylists.isOfflinePlaylist(page.browseId) && !OfflinePlaylists.isLikedPage(page.browseId)
    }
    val isPlaylist = page.type == BrowseType.PLAYLIST || isLocalStorePlaylist || isOfflinePlaylist
    val padsCollage = isOfflineMusicPage || (isLocalStorePlaylist && !hasSourceCover) || isOfflinePlaylist
    val top4Artworks = remember(page.songs, padsCollage) {
        val list = (page.songs as? UiState.Success)?.data.orEmpty()
        val distinct = list.mapNotNull { it.thumbnailUrl?.takeIf(String::isNotBlank) }.distinct().take(4)
        if (padsCollage && distinct.isNotEmpty() && distinct.size < 4) {
            val all = list.mapNotNull { it.thumbnailUrl?.takeIf(String::isNotBlank) }.take(4)
            if (all.size >= 4) all else List(4) { distinct[it % distinct.size] }
        } else {
            distinct
        }
    }
    val isGridCover = (
        padsCollage ||
            page.browseId.startsWith("charts:trending") ||
            (page.browseId.startsWith("topic:") && page.thumbnailUrl == null)
        ) && top4Artworks.size >= 4
    // A copy of Spotify's Liked Songs kept apart from the account's likes wears
    // the green liked cover rather than a collage of its songs.
    val greenLikedCover = com.music.bitchord.ui.AppUi.host.isGreenLikedCover(page.browseId)
    val deviceLikedCover = com.music.bitchord.ui.AppUi.host.isDeviceLikedCover(page.browseId)
    var artFailed by remember(page.thumbnailUrl) { mutableStateOf(false) }

    val context = LocalPlatformContext.current
    val scope = rememberCoroutineScope()
    val customArtUpdates by CustomArtworkStore.updates.collectAsStateWithLifecycle()
    val canEditCover = isPlaylist || page.type == BrowseType.ALBUM || isOfflineMusicPage
    val customCoverPath = remember(page.browseId, customArtUpdates) {
        if (canEditCover) CustomArtworkStore.getCoverPath(context, page.browseId) else null
    }

    var showCoverOverlay by remember { mutableStateOf(false) }
    var showAlbumLogoMenu by remember { mutableStateOf(false) }

    var cropperUri by remember { mutableStateOf<Uri?>(null) }
    val coverPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            cropperUri = uri
        }
    }

    val coverEditRequests by CustomArtworkStore.coverEditRequests.collectAsStateWithLifecycle(initialValue = null)
    LaunchedEffect(coverEditRequests) {
        if (coverEditRequests == page.browseId) {
            coverPicker.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        }
    }

    val albumLogoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                CustomArtworkStore.saveLogo(context, page.browseId, page.title, credit, uri)
            }
        }
    }

    cropperUri?.let { uri ->
        SquareImageCropperDialog(
            imageUri = uri,
            onDismiss = { cropperUri = null },
            onCropConfirmed = { cropped ->
                scope.launch {
                    CustomArtworkStore.saveCover(context, page.browseId, cropped)
                    cropperUri = null
                }
            },
        )
    }

    if (showAlbumLogoMenu) {
        com.music.bitchord.ui.components.FrostAlertDialog(
            onDismissRequest = { showAlbumLogoMenu = false },
            title = { Text(text = stringResource(R.string.title_logo)) },
            text = {
                Text(
                    text = stringResource(R.string.title_logo_description),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
            },
            confirmButton = {
                com.music.bitchord.ui.components.AlertAction(
                    if (isCustomAlbumLogo) stringResource(R.string.change_logo) else stringResource(R.string.select_logo),
                    emphasised = true,
                    onClick = {
                        showAlbumLogoMenu = false
                        albumLogoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                )
            },
            dismissButton = {
                Column {
                    if (isCustomAlbumLogo) {
                        com.music.bitchord.ui.components.AlertAction(
                            stringResource(R.string.restore_original_title),
                            emphasised = false,
                            onClick = {
                                showAlbumLogoMenu = false
                                scope.launch {
                                    CustomArtworkStore.removeLogo(context, page.browseId, page.title, credit)
                                }
                            },
                        )
                    }
                    com.music.bitchord.ui.components.AlertAction(
                        stringResource(R.string.cancel),
                        emphasised = false,
                        onClick = { showAlbumLogoMenu = false },
                    )
                }
            },
        )
    }

    val effectiveCoverModel = if (customCoverPath != null) {
        customCoverPath
    } else {
        page.thumbnailUrl.artworkAt(HEADER_ART_PX)
    }
    val bleed = fullBleed && effectiveCoverModel != null && !artFailed && !isGridCover && customCoverPath == null

    val coverBlur by animateDpAsState(
        targetValue = if (showCoverOverlay) 16.dp else 0.dp,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "coverBlur",
    )
    val scrimAlpha by animateFloatAsState(
        targetValue = if (showCoverOverlay) 0.35f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "coverScrim",
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            // Clear of the floating bar, which only a full-bleed sleeve runs under.
            .padding(top = if (bleed) 0.dp else topBarContentPadding(), bottom = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (bleed) {
            Box(
                Modifier
                    .fillMaxWidth()
                    // Laid out shorter than it draws, so the title rides up into
                    // the dissolve rather than starting under a band of page
                    // colour where the sleeve has already gone.
                    .layout { measurable, constraints ->
                        val placeable = measurable.measure(constraints)
                        val height = (placeable.height - FULL_BLEED_TITLE_OVERLAP.roundToPx()).coerceAtLeast(0)
                        layout(placeable.width, height) { placeable.place(0, 0) }
                    }
                    .aspectRatio(1f / FULL_BLEED_HEIGHT_RATIO)
                    .then(
                        if (canEditCover) {
                            Modifier.clickable {
                                showCoverOverlay = !showCoverOverlay
                            }
                        } else Modifier
                    ),
            ) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .then(if (coverBlur > 0.dp) Modifier.blur(coverBlur) else Modifier),
                ) {
                    // How much of the still the clip beside it has covered.
                    var canvasCover by remember(canvas) { mutableFloatStateOf(0f) }
                    AsyncImage(
                        model = effectiveCoverModel,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        onState = { artFailed = it is AsyncImagePainter.State.Error },
                        modifier = Modifier
                            .matchParentSize()
                            // The mask below erases part of what this layer drew,
                            // which it can only do in a buffer of its own.
                            .graphicsLayer {
                                compositingStrategy = CompositingStrategy.Offscreen
                                // Gives way to the clip as it covers the still, so the
                                // clip's own dissolve shows the page, not this still.
                                alpha = 1f - canvasCover
                            }
                            .drawWithContent {
                                drawContent()
                                // The player banner's dissolve, along smootherstep so
                                // neither end of it shows as a line.
                                drawRect(
                                    brush = Brush.verticalGradient(
                                        colorStops = Array(FADE_CURVE_STOPS + 1) { i ->
                                            val t = i / FADE_CURVE_STOPS.toFloat()
                                            t to Color.Black.copy(alpha = 1f - smootherStep(t))
                                        },
                                        startY = size.height * (1f - FULL_BLEED_FADE_FRACTION),
                                        endY = size.height,
                                    ),
                                    blendMode = BlendMode.DstIn,
                                )
                            }
                            .background(palette.elevated),
                    )
                    // Beside the still rather than inside its layer: a clip's
                    // TextureView takes no Compose mask, so it dissolves itself.
                    canvas?.let { clip ->
                        CanvasArtworkPlayer(
                            canvas = clip,
                            isPlaying = true,
                            bottomFade = FULL_BLEED_FADE_FRACTION,
                            onCoverChanged = { canvasCover = it },
                            modifier = Modifier.matchParentSize(),
                        )
                    }
                }
                if (scrimAlpha > 0.01f) {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(Color.Black.copy(alpha = scrimAlpha)),
                    )
                }
                androidx.compose.animation.AnimatedVisibility(
                    visible = showCoverOverlay,
                    enter = fadeIn(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) +
                        scaleIn(initialScale = 0.85f, animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow)),
                    exit = fadeOut(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) +
                        scaleOut(targetScale = 0.85f, animationSpec = spring(stiffness = Spring.StiffnessMediumLow)),
                    modifier = Modifier.align(Alignment.Center),
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .shadow(8.dp, RoundedCornerShape(26.dp))
                                .clip(RoundedCornerShape(26.dp))
                                .background(Color.Black.copy(alpha = 0.74f))
                                .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(26.dp))
                                .clickable {
                                    showCoverOverlay = false
                                    coverPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                }
                                .padding(horizontal = 20.dp, vertical = 13.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                            ) {
                                Icon(
                                    imageVector = SfIcons.Pencil,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(17.dp),
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.edit_cover),
                                    color = Color.White,
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }

                        if (customCoverPath != null) {
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = stringResource(R.string.restore_original_cover),
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    shadow = androidx.compose.ui.graphics.Shadow(
                                        color = Color.Black.copy(alpha = 0.85f),
                                        offset = Offset(0f, 2f),
                                        blurRadius = 6f,
                                    ),
                                ),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        showCoverOverlay = false
                                        scope.launch {
                                            CustomArtworkStore.removeCover(context, page.browseId)
                                        }
                                    }
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                        }
                    }
                }
            }
        } else Box(
            Modifier
                .size(sleeveSize)
                .shadow(SLEEVE_SHADOW, SLEEVE_SHAPE)
                .background(palette.elevated)
                .thumbnailBorder(SLEEVE_SHAPE)
                .clip(SLEEVE_SHAPE)
                .then(
                    if (canEditCover) {
                        Modifier.clickable {
                            showCoverOverlay = !showCoverOverlay
                        }
                    } else Modifier
                ),
        ) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .then(if (coverBlur > 0.dp) Modifier.blur(coverBlur) else Modifier),
            ) {
                if (customCoverPath != null) {
                    val coverRequest = remember(customCoverPath, customArtUpdates) {
                        ImageRequest.Builder(context)
                            .data(File(customCoverPath))
                            .memoryCacheKey("$customCoverPath-$customArtUpdates")
                            .diskCachePolicy(CachePolicy.DISABLED)
                            .build()
                    }
                    AsyncImage(
                        model = coverRequest,
                        contentDescription = page.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.matchParentSize(),
                    )
                } else if (deviceLikedCover) {
                    com.music.bitchord.ui.components.DeviceLikedCover(Modifier.matchParentSize())
                } else if (greenLikedCover) {
                    com.music.bitchord.ui.components.GreenLikedCover(
                        modifier = Modifier.matchParentSize(),
                        iconSize = 72.dp,
                    )
                } else if (isGridCover) {
                    Column(Modifier.matchParentSize()) {
                        Row(Modifier.weight(1f)) {
                            AsyncImage(
                                model = top4Artworks[0].artworkAt(HEADER_ART_PX / 2),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.weight(1f).fillMaxHeight(),
                            )
                            AsyncImage(
                                model = top4Artworks[1].artworkAt(HEADER_ART_PX / 2),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.weight(1f).fillMaxHeight(),
                            )
                        }
                        Row(Modifier.weight(1f)) {
                            AsyncImage(
                                model = top4Artworks[2].artworkAt(HEADER_ART_PX / 2),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.weight(1f).fillMaxHeight(),
                            )
                            AsyncImage(
                                model = top4Artworks[3].artworkAt(HEADER_ART_PX / 2),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.weight(1f).fillMaxHeight(),
                            )
                        }
                    }
                    if (isOfflineMusicPage) {
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .background(Color.Black.copy(alpha = 0.30f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CloudOff,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(56.dp),
                            )
                        }
                    }
                } else {
                    // A cover that isn't there, or wouldn't load — a device folder, a
                    // playlist with nothing on it yet, files with no picture — gets a
                    // placeholder sleeve rather than an empty square. Not shown while a
                    // real one is still on its way, so a loading cover doesn't flash
                    // a glyph first.
                    if (page.thumbnailUrl == null || artFailed) {
                        CoverPlaceholder(
                            icon = page.placeholderIcon(),
                            base = palette.elevated,
                            tint = palette.onBackgroundVariant,
                            modifier = Modifier.matchParentSize(),
                        )
                    }
                    AsyncImage(
                        model = effectiveCoverModel,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        onState = { artFailed = it is AsyncImagePainter.State.Error },
                        modifier = Modifier.matchParentSize(),
                    )
                }
                // Animated cover art, inside the same frame. Only when custom cover is not set.
                if (customCoverPath == null) {
                    canvas?.let { clip ->
                        CanvasArtworkPlayer(
                            canvas = clip,
                            isPlaying = true,
                            modifier = Modifier.matchParentSize(),
                        )
                    }
                }
            }

            if (scrimAlpha > 0.01f) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(Color.Black.copy(alpha = scrimAlpha)),
                )
            }

            androidx.compose.animation.AnimatedVisibility(
                visible = showCoverOverlay,
                enter = fadeIn(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) +
                    scaleIn(initialScale = 0.85f, animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow)),
                exit = fadeOut(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) +
                    scaleOut(targetScale = 0.85f, animationSpec = spring(stiffness = Spring.StiffnessMediumLow)),
                modifier = Modifier.align(Alignment.Center),
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .shadow(8.dp, RoundedCornerShape(26.dp))
                            .clip(RoundedCornerShape(26.dp))
                            .background(Color.Black.copy(alpha = 0.74f))
                            .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(26.dp))
                            .clickable {
                                showCoverOverlay = false
                                coverPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                            .padding(horizontal = 20.dp, vertical = 13.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            Icon(
                                imageVector = SfIcons.Pencil,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(17.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.edit_cover),
                                color = Color.White,
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }

                    if (customCoverPath != null) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = stringResource(R.string.restore_original_cover),
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                shadow = androidx.compose.ui.graphics.Shadow(
                                    color = Color.Black.copy(alpha = 0.85f),
                                    offset = Offset(0f, 2f),
                                    blurRadius = 6f,
                                ),
                            ),
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    showCoverOverlay = false
                                    scope.launch {
                                        CustomArtworkStore.removeCover(context, page.browseId)
                                    }
                                }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(20.dp))
        val canEditLogo = page.type == BrowseType.ALBUM || isPlaylist
        val titleClickModifier = if (isPlaylist && onEditPlaylist != null) {
            Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable { onEditPlaylist() }
        } else if (canEditLogo) {
            Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable { showAlbumLogoMenu = true }
        } else {
            Modifier
        }

        var logoShown by remember(albumLogo?.url) { mutableStateOf(false) }

        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = titleClickModifier,
            ) {
                if (albumLogo != null) {
                    val inkColor = palette.onBackground.toArgb()
                    val request = remember(albumLogo.url, albumLogo.recolorInk, inkColor) {
                        ImageRequest.Builder(context)
                            .data(albumLogo.url)
                            .size(coil3.size.Size.ORIGINAL)
                            .apply { if (albumLogo.recolorInk) transformations(InkRecolorTransformation(inkColor)) }
                            .build()
                    }
                    AsyncImage(
                        model = request,
                        contentDescription = page.title,
                        contentScale = ContentScale.Fit,
                        onState = { state ->
                            when (state) {
                                is AsyncImagePainter.State.Success -> logoShown = true
                                else -> Unit
                            }
                        },
                        modifier = Modifier
                            .padding(horizontal = HEADER_GUTTER)
                            .padding(bottom = 8.dp)
                            .heightIn(min = 40.dp, max = 76.dp)
                            .fillMaxWidth(0.85f),
                    )
                }
                if (!logoShown) {
                    Text(
                        text = page.title,
                        style = MaterialTheme.typography.headlineMedium,
                        color = palette.onBackground,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = HEADER_GUTTER),
                    )
                }
            }
        }

        if (credit.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            val artistClickModifier = Modifier
                .padding(horizontal = HEADER_GUTTER)
                .let { m ->
                    val id = artist?.artistId
                    val clickTarget = artist?.artist?.takeIf { it.isNotBlank() } ?: credit
                    if (id == null || onArtistClick == null) {
                        m
                    } else {
                        m.clip(RoundedCornerShape(6.dp))
                            .clickable { onArtistClick(id, clickTarget) }
                    }
                }

            if (logoShown) {
                // When title logo is displayed (Mono / Apple Music style):
                // Artist name is rendered below in elegant, letter-spaced uppercase text
                Text(
                    text = credit.uppercase(),
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.6.sp,
                        fontSize = 13.sp,
                    ),
                    color = palette.onBackgroundVariant,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = artistClickModifier,
                )
            } else {
                // Standard view: try artist logo from API, or fall back to title text
                var artistLogoShown by remember(artistLogo?.url) { mutableStateOf(false) }
                if (artistLogo != null) {
                    val isAlbum = page.type == BrowseType.ALBUM
                    val minHeight = if (isAlbum) 12.dp else 16.dp
                    val maxHeight = if (isAlbum) 18.dp else 24.dp
                    val maxWidthFraction = if (isAlbum) 0.35f else 0.50f
                    val aspect = artistLogo.aspect.coerceIn(1.5f, 6.5f)
                    val request = remember(artistLogo.url) {
                        ImageRequest.Builder(context)
                            .data(artistLogo.url)
                            .size(coil3.size.Size.ORIGINAL)
                            .build()
                    }
                    AsyncImage(
                        model = request,
                        contentDescription = credit,
                        contentScale = ContentScale.Fit,
                        onState = { state ->
                            if (state is AsyncImagePainter.State.Success) {
                                artistLogoShown = true
                            }
                        },
                        modifier = artistClickModifier
                            .heightIn(min = minHeight, max = maxHeight)
                            .fillMaxWidth(maxWidthFraction)
                            .aspectRatio(aspect, matchHeightConstraintsFirst = true)
                            .alpha(if (isAlbum) 0.88f else 0.95f),
                    )
                }
                if (!artistLogoShown) {
                    Text(
                        text = credit,
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Normal,
                            fontSize = 19.sp,
                        ),
                        color = palette.onBackgroundVariant,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = artistClickModifier,
                    )
                }
            }
        }
        if (meta.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = meta,
                style = MaterialTheme.typography.labelMedium,
                color = palette.onBackgroundVariant,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = HEADER_GUTTER),
            )
        }

        if (songs.isNotEmpty() || onDelete != null) {
            // Only where YouTube said the release can be saved and the caller
            // is willing to take the write — see [onToggleLibrary].
            val library = page.library?.takeIf { onToggleLibrary != null }
            Spacer(Modifier.height(18.dp))
            Row(
                modifier = Modifier
                    .widthIn(max = RELEASE_ACTIONS_MAX_WIDTH)
                    .fillMaxWidth()
                    .padding(horizontal = HEADER_GUTTER),
                horizontalArrangement = Arrangement.spacedBy(RELEASE_ACTION_GAP),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (page.browseId.startsWith("local:") || page.browseId.startsWith("radio:")) {
                    // Already on this device or dynamic radio — so there is no library
                    // to add it to. The leading pair is the same as on every other playlist,
                    // Shuffle then Play, so the page reads the same wherever it comes from; only
                    // what follows differs.
                    if (songs.isNotEmpty()) {
                        CircleIconButton(
                            icon = BitChordIcons.Shuffle,
                            contentDescription = stringResource(R.string.shuffle),
                            onClick = onShuffle,
                            haptic = Haptic.Resume,
                            size = RELEASE_SIDE_BUTTON,
                        )
                        ActionPill(
                            icon = BitChordIcons.Play,
                            label = stringResource(R.string.play),
                            onClick = onPlay,
                            filled = true,
                            size = RELEASE_SIDE_BUTTON,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (page.browseId.startsWith("radio:")) {
                        return@Row
                    }
                    if (songs.isNotEmpty()) {
                        // The slot a normal playlist keeps for add-to-library, so the row
                        // has the same shape here; it is already on this device, hence
                        // shown as the ticked, inactive state.
                        CircleIconButton(
                            icon = BitChordIcons.Check,
                            contentDescription = stringResource(R.string.add_to_library),
                            onClick = {},
                            size = RELEASE_SIDE_BUTTON,
                            enabled = false,
                        )
                    }
                    // The song cache's copies, saved to Downloads in one go —
                    // from disk, so it works offline. See [LocalFolder.onDownload].
                    onDownloadAll?.let {
                        CircleIconButton(
                            icon = Icons.Rounded.Download,
                            contentDescription = stringResource(R.string.download_all),
                            onClick = it,
                            size = RELEASE_SIDE_BUTTON,
                        )
                    }
                    return@Row
                }
                CircleIconButton(
                    icon = BitChordIcons.Shuffle,
                    contentDescription = stringResource(R.string.shuffle),
                    onClick = onShuffle,
                    haptic = Haptic.Resume,
                    size = RELEASE_SIDE_BUTTON,
                )
                ActionPill(
                    icon = BitChordIcons.Play,
                    label = stringResource(R.string.play),
                    onClick = onPlay,
                    filled = true,
                    size = RELEASE_SIDE_BUTTON,
                    modifier = Modifier.weight(1f),
                )
                if (library != null) {
                    CircleIconButton(
                        // A tick, not a filled-in plus: the pair reads as
                        // "not yet / done", which is what the state is.
                        icon = if (library.saved) BitChordIcons.Check else BitChordIcons.Plus,
                        contentDescription = if (library.saved) {
                            stringResource(R.string.remove_from_library)
                        } else {
                            stringResource(R.string.add_to_library)
                        },
                        onClick = { onToggleLibrary?.invoke() },
                        haptic = if (library.saved) Haptic.ToggleOff else Haptic.ToggleOn,
                        size = RELEASE_SIDE_BUTTON,
                    )
                } else {
                    // Shown but greyed out for a guest, rather than leaving a
                    // hole beside Play.
                    CircleIconButton(
                        icon = BitChordIcons.Plus,
                        contentDescription = stringResource(R.string.add_to_library),
                        onClick = {},
                        size = RELEASE_SIDE_BUTTON,
                        enabled = false,
                    )
                }
            }
        }
    }
}

/**
 * The filter box, shown under the header while the top bar's search button is on.
 *
 * Live rather than submit-on-enter, and for the same reason the Local Music
 * one is (see `LocalSearchField`): the list it narrows is already in memory, so
 * there is nothing for a submit action to wait for.
 *
 * Glass rather than a filled field — it is one of the header's controls that
 * happens to be typed into, and it sits close enough to the circles that a
 * Material text field beside them would read as a different app's furniture.
 */
@Composable
private fun DetailSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    onClose: () -> Unit,
    autoFocus: Boolean,
    onFocused: () -> Unit,
    palette: ArtworkPalette,
) {
    // Opened by a tap on a button, which is as clear a statement of intent as
    // the keyboard is going to get — so it comes up with the field rather than
    // making the tap land twice. Once only: see [autoFocus]'s owner.
    val focus = remember { FocusRequester() }
    LaunchedEffect(autoFocus) {
        if (autoFocus) {
            focus.requestFocus()
            onFocused()
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = HEADER_GUTTER)
            .padding(bottom = 10.dp)
            .height(46.dp)
            .clip(PILL_SHAPE)
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.6f))
            .border(0.5.dp, Color.White.copy(alpha = 0.10f), PILL_SHAPE)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = BitChordIcons.Search,
            contentDescription = null,
            tint = palette.onBackgroundVariant,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(10.dp))
        Box(Modifier.weight(1f)) {
            if (query.isEmpty()) {
                Text(
                    text = stringResource(R.string.search_this_list),
                    style = MaterialTheme.typography.bodyLarge,
                    color = palette.onBackgroundVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = palette.onBackground),
                cursorBrush = SolidColor(palette.accent),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focus),
            )
        }
        val clearPress = remember { MutableInteractionSource() }
        Box(
            modifier = Modifier
                // Clearing and closing are the same gesture: an empty filter
                // showing an unfiltered list is a row of furniture with nothing
                // left to do.
                .touchTarget(30.dp) {
                    clickable(interactionSource = clearPress, indication = null) {
                        if (query.isEmpty()) onClose() else onQueryChange("")
                    }
                }
                .clip(CircleShape)
                .indication(clearPress, LocalIndication.current),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = stringResource(
                    if (query.isEmpty()) R.string.close_search else R.string.clear_search,
                ),
                tint = palette.onBackgroundVariant,
                modifier = Modifier.size(17.dp),
            )
        }
    }
}

internal fun List<Song>.sortedForDetail(sort: SongSort): List<Song> = when (sort) {
    SongSort.DEFAULT -> this
    // Untagged rows go after the tagged ones, in the order they already had,
    // rather than interleaving at the head; a page with no tags at all is
    // left exactly as it came.
    SongSort.TRACK_NUMBER -> if (none { it.trackNumber != null }) {
        this
    } else {
        withIndex()
            .sortedWith(
                compareBy<IndexedValue<Song>> { (_, song) -> song.trackNumber ?: Int.MAX_VALUE }
                    .thenBy { (position, _) -> position },
            )
            .map { it.value }
    }
    SongSort.TITLE_ASC -> sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.title })
    SongSort.TITLE_DESC -> sortedWith(compareByDescending(String.CASE_INSENSITIVE_ORDER) { it.title })
    // A catalogue row carries no added date, so its place in the running
    // order stands in for one: a playlist is appended to as songs are added,
    // and reversed that puts the most recent addition on top. Rows that do
    // carry a MediaStore timestamp — device tracks, downloads — are dated
    // properly, with the position order left to break the ties.
    SongSort.DATE_ADDED_ASC -> withIndex()
        .sortedWith(
            compareBy<IndexedValue<Song>> { (_, song) ->
                song.localDateAddedSeconds ?: Long.MAX_VALUE
            }.thenBy { (position, _) -> position },
        )
        .map { it.value }
    SongSort.DATE_ADDED_DESC -> withIndex()
        .sortedWith(
            compareByDescending<IndexedValue<Song>> { (_, song) ->
                song.localDateAddedSeconds ?: Long.MIN_VALUE
            }.thenByDescending { (position, _) -> position },
        )
        .map { it.value }
}

/**
 * The rows a typed query leaves standing, each still carrying its place in the
 * full list — see the track numbers on an album, which are the release's own
 * and not positions in whatever the filter left.
 */
internal fun List<Song>.matching(query: String): List<IndexedValue<Song>> {
    val all = withIndex().toList()
    if (query.isBlank()) return all
    return all.filter { (_, song) -> song.matchesSearch(query) }
}

/**
 * An artist: their name across the foot of the photo [PageBackground] is
 * drawing behind this.
 *
 * The photograph itself is not here — it is pinned behind the list while this
 * scrolls over it. What this item holds in its place is a spacer of exactly
 * the picture's height, which is what keeps the two in step: the list
 * reserves the room, the background fills it.
 */
@Composable
private fun ArtistHeader(
    page: DetailPage,
    palette: ArtworkPalette,
    artHeight: Dp,
    appleArt: AppleArtistArt?,
    signature: ArtistSignature?,
) {
    Box(Modifier.fillMaxWidth()) {
        Spacer(Modifier.fillMaxWidth().height(artHeight + HEADER_DROP - ARTIST_HEADER_LIFT))
        val logoUrl = appleArt?.logoUrl
        // Secondary provider: drawn only when Apple has no title logo.
        val signatureUrl = signature?.imageUrl.takeIf { logoUrl == null }
        val imageUrl = logoUrl ?: signatureUrl
        // Signature vectors are dark ink on transparency — over a dark artist
        // photo they vanish, so they are tinted white like the web UI's
        // inverted plate. Scanned photos (jpeg/png) keep their own pixels:
        // tinting an opaque light scan would flatten it into a white blob.
        val tint = if (logoUrl == null && signature?.format == "svg") {
            ColorFilter.tint(Color.White)
        } else {
            null
        }
        // Whether the logo has actually been drawn. Until it has — a first fetch
        // of an Apple logo is a few hundred KB the CDN may still be resizing — the
        // name stands in for it, so the header is never left with nothing in it.
        var logoShown by remember(imageUrl) { mutableStateOf(false) }
        if (imageUrl != null) {
            val context = LocalPlatformContext.current
            var attempt by remember(imageUrl) { mutableIntStateOf(0) }
            var failed by remember(imageUrl) { mutableStateOf(false) }
            val isSignatureSvg = logoUrl == null && signature?.format == "svg"
            // Scanned paper (jpeg/png) goes through the ink transformation
            // (white paper to transparency, strokes to white); vectors are
            // tinted at draw time instead.
            val isSignatureScan = logoUrl == null && signature != null && !isSignatureSvg
            val aspect = (if (logoUrl != null) appleArt.logoAspect else signature?.aspect)
                ?.coerceIn(0.4f, 6f) ?: 1f
            // Remembered, and at the size the URL already names: nothing about the
            // load waits on layout to decide how big to decode, and a recomposition
            // can't hand Coil a new request that cancels the one in flight.
            // Vectors decode small (Charlie Puth's is 213px) and would upscale
            // ~3x into a blur, so SVGs render large; rasters keep ORIGINAL
            // since decoding past their pixels only spends memory.
            val request = remember(imageUrl, attempt) {
                ImageRequest.Builder(context).data(imageUrl).apply {
                    if (isSignatureSvg) {
                        size(SVG_DECODE_WIDTH, (SVG_DECODE_WIDTH / aspect).roundToInt())
                    } else {
                        size(coil3.size.Size.ORIGINAL)
                    }
                    if (isSignatureScan) transformations(SignatureInkTransformation)
                }.build()
            }
            // A dropped fetch gets two more tries before the name is left in place.
            LaunchedEffect(failed) {
                if (failed && attempt < LOGO_RETRIES) {
                    delay(LOGO_RETRY_DELAY_MS)
                    failed = false
                    attempt++
                }
            }
            // Apple's own title logo stands in for the name, laid over its photo.
            // Capped in height as well as width: a logo set on two or three
            // lines is nearly square, and by width alone it would swallow the
            // photograph it is meant to sit on. A signature is a panoramic ink
            // strip and reads best smaller than a title logo.
            val isSignature = logoUrl == null && signature != null
            val sizeFactor = if (isSignature) SIGNATURE_SCALE else 1f
            val maxLogoHeight = artHeight * ARTIST_LOGO_MAX_HEIGHT * sizeFactor
            Column(
                modifier = Modifier.align(Alignment.BottomCenter),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
            AsyncImage(
                model = request,
                contentDescription = page.title,
                contentScale = ContentScale.Fit,
                colorFilter = tint,
                onState = { state ->
                    when (state) {
                        is AsyncImagePainter.State.Success -> logoShown = true
                        is AsyncImagePainter.State.Error -> {
                            val cause = state.result.throwable.let { "${it.javaClass.simpleName}: ${it.message}" }
                            Log.d("ArtistHeader", "image load failed: $imageUrl attempt $attempt cause=$cause")
                            failed = true
                        }
                        else -> Unit
                    }
                },
                modifier = Modifier
                    .padding(top = 14.dp, bottom = if (isSignature) 6.dp else 20.dp)
                    // Sized from the incoming width in layout rather than through a
                    // BoxWithConstraints, which would subcompose the image.
                    .layout { measurable, constraints ->
                        val widest = constraints.maxWidth * ARTIST_LOGO_WIDTH * sizeFactor
                        val height = minOf(widest / aspect, maxLogoHeight.toPx()).roundToInt()
                        val width = (height * aspect).roundToInt()
                        val placeable = measurable.measure(Constraints.fixed(width, height))
                        layout(width, height) { placeable.place(0, 0) }
                    },
            )
            if (isSignature && logoShown) {
                SignedByCaption(
                    name = page.title,
                    palette = palette,
                    modifier = Modifier.padding(horizontal = HEADER_GUTTER).padding(bottom = 20.dp),
                )
            }
            }
        }
        if (!logoShown) Text(
            text = page.title,
            style = MaterialTheme.typography.displayLarge,
            color = palette.onBackground,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                // Bottom is half the top inset — the stats pills (or, absent
                // those, the action row) sit closer under the name than the
                // name sits under the artwork.
                .padding(start = HEADER_GUTTER, end = HEADER_GUTTER, top = 14.dp, bottom = 7.dp),
        )
    }
}

/**
 * Everything on an artist page that is colour rather than words: the photo,
 * with its foot dissolved into the solid [ArtworkPalette.wash] the page is
 * painted in. A release page has no such layer — its sleeve is framed.
 *
 * A layer of its own so the list can be scrolled over it rather than carry it.
 * It follows the scroll instead of being scrolled: the list owns the gesture
 * and reserves the room, and the picture is offset to follow whatever the list
 * did with item zero. Read in a placement block, so a scroll moves it without
 * recomposing anything.
 *
 * The join used to be hidden by a live blur laid across it, re-run on every
 * frame of every scroll. A blurred copy of the sleeve does the same job here
 * drawn once: nothing about it changes as the page moves, so it is rasterised
 * on the first frame and only composited after that.
 */
@Composable
private fun PageBackground(
    page: DetailPage,
    palette: ArtworkPalette,
    canvas: CanvasArtwork?,
    artHeight: Dp,
    listState: LazyListState,
    heroUrl: String? = null,
    harmonyBase: Color = Color.Unspecified,
    modifier: Modifier = Modifier,
) {
    val art = heroUrl ?: page.thumbnailUrl.artworkAt(HEADER_ART_PX)
    var videoCover by remember(canvas?.url) { mutableFloatStateOf(0f) }

    Box(modifier.clipToBounds()) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(artHeight)
                .offset { IntOffset(0, listState.headerTop(artHeight.toPx()).roundToInt()) }
                .clipToBounds(),
        ) {
            AsyncImage(
                model = ImageRequest.Builder(LocalPlatformContext.current)
                    .data(art)
                    .crossfade(true)
                    .crossfade(400)
                    .build(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .matchParentSize()
                    .background(palette.elevated)
                    .graphicsLayer {
                        alpha = if (videoCover >= 1f) 0f else 1f
                    },
            )

            // Above the still art but below the scrim, so the scrim that
            // settles the header into the page still sits over it.
            canvas?.let { clip ->
                CanvasArtworkPlayer(
                    canvas = clip,
                    isPlaying = true,
                    onCoverChanged = { videoCover = it },
                    modifier = Modifier.matchParentSize(),
                )
            }

            // Ends on the page colour with a smooth harmonic curve starting at 0.68f,
            // preserving artist face/body clarity and avoiding harsh or milky tints.
            val activeBrush = remember(harmonyBase) {
                Brush.verticalGradient(
                    0.68f to Color.Transparent,
                    0.78f to harmonyBase.copy(alpha = 0.25f),
                    0.88f to harmonyBase.copy(alpha = 0.65f),
                    0.96f to harmonyBase.copy(alpha = 0.92f),
                    1.00f to harmonyBase,
                )
            }
            Box(
                Modifier
                    .matchParentSize()
                    .background(activeBrush),
            )
        }
    }
}
/**
 * Where the top of the artwork currently is.
 *
 * The list is the one being scrolled; the background only has to agree with it.
 * While the header is item zero and on screen, how far it has been scrolled off
 * the top is exactly the offset the picture behind it needs. Once it isn't,
 * there is nothing to agree with, and the picture parks two artwork-heights up
 * — far enough that no part of it comes back down.
 */
private fun LazyListState.headerTop(artHeightPx: Float): Float =
    if (firstVisibleItemIndex == 0) -firstVisibleItemScrollOffset.toFloat() else -artHeightPx * 2f

/**
 * Shuffle • Play • Star — the artist page's action row, as Apple Music lays
 * it out: a large Play circle with a small glass circle either side.
 *
 * The star is the page's existing subscribe toggle. Where the page offers none
 * (a guest) it stays, greyed out and untappable, so Play keeps the middle.
 */
@Composable
private fun ActionRow(
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
    bottomSpace: Dp = 22.dp,
    /** The artist header's subscribe state, or null where it isn't offered. */
    subscription: SubscriptionState? = null,
    onToggleSubscription: (() -> Unit)? = null,
    /** Apple's fill for the Play circle; null leaves it white. */
    playColor: Color? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = HEADER_GUTTER),
        horizontalArrangement = Arrangement.spacedBy(ARTIST_ACTION_GAP, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CircleIconButton(
            icon = BitChordIcons.Shuffle,
            contentDescription = stringResource(R.string.shuffle),
            onClick = onShuffle,
            haptic = Haptic.Resume,
            size = ARTIST_SIDE_BUTTON,
        )

        PlayCircle(
            onClick = onPlay,
            size = ARTIST_PLAY_BUTTON,
            iconScale = ARTIST_PLAY_ICON_SCALE,
            containerColor = playColor ?: Color.White,
        )

        if (subscription != null) {
            CircleIconButton(
                icon = if (subscription.subscribed) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                contentDescription = stringResource(
                    if (subscription.subscribed) R.string.unsubscribe else R.string.subscribe,
                ),
                onClick = { onToggleSubscription?.invoke() },
                haptic = if (subscription.subscribed) Haptic.ToggleOff else Haptic.ToggleOn,
                size = ARTIST_SIDE_BUTTON,
            )
        } else {
            CircleIconButton(
                icon = Icons.Rounded.StarBorder,
                contentDescription = stringResource(R.string.subscribe),
                onClick = {},
                size = ARTIST_SIDE_BUTTON,
                enabled = false,
            )
        }
    }
    Spacer(Modifier.height(bottomSpace))
}

/**
 * A labelled pill in the release page's action row. [filled] is Play: white
 * with black content, so the primary action survives every palette, filling
 * whatever width the row leaves it. Otherwise it wears the light veil and glass
 * rim of the circles beside it — Shuffle, on a page with no Add to sit opposite.
 */
@Composable
private fun ActionPill(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    filled: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 50.dp,
) {
    // Resume rather than a flat tap: both start a queue, and the rising pair
    // says so.
    val haptics = rememberHaptics()
    val content = if (filled) Color.Black else MaterialTheme.colorScheme.onSurface
    Row(
        modifier = modifier
            .height(size)
            .clip(CircleShape)
            .then(
                if (filled) {
                    Modifier.background(Color.White)
                } else {
                    Modifier
                        .background(Color.White.copy(alpha = LIGHT_FILL_ALPHA), CircleShape)
                        .liquidGlassRim(CircleShape)
                        .border(1.dp, Color.White.copy(alpha = TOP_RELEASE_EDGE_ALPHA), CircleShape)
                },
            )
            .clickable {
                haptics.play(Haptic.Resume)
                onClick()
            }
            .padding(horizontal = 24.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = content,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            color = content,
            maxLines = 1,
        )
    }
}

/**
 * The artist page's Play: a filled circle with the triangle punched out of it,
 * so the page shows through, as Apple's does.
 */
@Composable
private fun PlayCircle(
    onClick: () -> Unit,
    size: Dp,
    iconScale: Float,
    containerColor: Color,
) {
    val haptics = rememberHaptics()
    val description = stringResource(R.string.play)
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .clickable {
                haptics.play(Haptic.Resume)
                onClick()
            }
            // Offscreen so the clear below cuts the circle drawn under it,
            // not whatever the page has behind.
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawCircle(containerColor)
                val box = this.size.minDimension * iconScale
                val unit = box / 24f
                val origin = Offset((this.size.width - box) / 2f, (this.size.height - box) / 2f)
                val triangle = androidx.compose.ui.graphics.Path().apply {
                    moveTo(origin.x + 6.8f * unit, origin.y + 4.8f * unit)
                    lineTo(origin.x + 19.2f * unit, origin.y + 12f * unit)
                    lineTo(origin.x + 6.8f * unit, origin.y + 19.2f * unit)
                    close()
                }
                drawPath(triangle, Color.Black, blendMode = BlendMode.Clear)
                // The same round-joined pen the icon is drawn with.
                drawPath(
                    triangle,
                    Color.Black,
                    style = androidx.compose.ui.graphics.drawscope.Stroke(
                        width = 2f * unit,
                        cap = androidx.compose.ui.graphics.StrokeCap.Round,
                        join = androidx.compose.ui.graphics.StrokeJoin.Round,
                    ),
                    blendMode = BlendMode.Clear,
                )
            }
            .semantics { contentDescription = description },
    )
}

/**
 * Small circular icon-only button — Shuffle and its partner either side of
 * Play, on both the release and the artist page. A light veil with a hairline
 * edge, Apple's look for these, rather than the dark glass.
 */
@Composable
private fun CircleIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    haptic: Haptic = Haptic.Tap,
    size: Dp = 50.dp,
    /**
     * False greys the button out and stops it taking taps, for an action the
     * page offers but this user can't take — a guest's Add or Subscribe.
     * Dimmed rather than dropped, so the row keeps its shape.
     */
    enabled: Boolean = true,
) {
    val haptics = rememberHaptics()
    Box(
        modifier = Modifier
            .size(size)
            .alpha(if (enabled) 1f else DISABLED_ACTION_ALPHA)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = LIGHT_FILL_ALPHA), CircleShape)
            // The glass rim the floating bars wear, with Liquid Glass on. Rim
            // only: over the page's flat tint a blurred fill would look the same.
            .liquidGlassRim(CircleShape)
            .border(1.dp, Color.White.copy(alpha = TOP_RELEASE_EDGE_ALPHA), CircleShape)
            .clickable(enabled = enabled) {
                haptics.play(haptic)
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(size * 0.44f),
        )
    }
}

/** "1.2M subscribers" and "3.4M monthly listeners", off the artist header. */
@Composable
private fun ArtistStatsRow(
    subscriberCountText: String?,
    monthlyListenerCount: String?,
    palette: ArtworkPalette,
    modifier: Modifier = Modifier,
) {
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // YouTube's own count text already reads "1.2M subscribers" in full,
        // so only the number is kept and the label re-said in the app's own
        // words — the one way to fit both stats on one line on a narrow
        // screen without either wrapping into two.
        subscriberCountText?.let {
            StatChip(
                icon = Icons.Rounded.Person,
                text = stringResource(R.string.subscribers, it.substringBefore(' ')),
                palette = palette,
            )
        }
        monthlyListenerCount?.let {
            StatChip(
                icon = Icons.Rounded.GraphicEq,
                text = stringResource(R.string.monthly_listeners, it.substringBefore(' ')),
                palette = palette,
            )
        }
    }
}

@Composable
private fun StatChip(icon: ImageVector, text: String, palette: ArtworkPalette) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .lightweightLiquidGlass(
                shape = CircleShape,
                fallbackColor = palette.onBackground.copy(alpha = 0.08f),
            )
            .border(0.5.dp, palette.onBackground.copy(alpha = 0.14f), CircleShape)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = palette.accent,
            modifier = Modifier.size(15.dp),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Medium,
            color = palette.onBackground,
        )
    }
}

/**
 * YouTube's own editorial note for a release or an artist, collapsed to a
 * few lines with a tap to read the rest — the same "About" block Apple
 * Music and YouTube Music itself show under the header.
 *
 * Whether there's anything to expand is only knowable once the text has
 * been laid out at the collapsed line count, so the "More" toggle is held
 * back until that measurement says the clipped text actually lost
 * something — otherwise a two-line bio would show a toggle with nothing
 * behind it to reveal.
 */
/** "Signed by **Name**" — the artist's name in bold, whatever order the language puts it in. */
@Composable
private fun SignedByCaption(
    name: String,
    palette: ArtworkPalette,
    modifier: Modifier = Modifier,
    textAlign: TextAlign = TextAlign.Center,
) {
    val signed = stringResource(R.string.signed_by, name)
    val nameAt = signed.indexOf(name)
    Text(
        text = buildAnnotatedString {
            append(signed)
            if (nameAt >= 0) {
                addStyle(SpanStyle(fontWeight = FontWeight.Bold), nameAt, nameAt + name.length)
            }
        },
        style = MaterialTheme.typography.bodyMedium,
        color = palette.onBackground.copy(alpha = 0.8f),
        textAlign = textAlign,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier,
    )
}

/**
 * The handwritten signature with its signed-by line, closing the About section of an artist whose
 * header already carries Apple's title logo.
 */
@Composable
private fun AboutSignature(
    signature: ArtistSignature,
    name: String,
    palette: ArtworkPalette,
    horizontalPadding: Dp,
) {
    val context = LocalPlatformContext.current
    val isSvg = signature.format == "svg"
    val aspect = signature.aspect.coerceIn(0.4f, 6f)
    val request = remember(signature.imageUrl) {
        ImageRequest.Builder(context).data(signature.imageUrl).apply {
            if (isSvg) {
                size(SVG_DECODE_WIDTH, (SVG_DECODE_WIDTH / aspect).roundToInt())
            } else {
                size(coil3.size.Size.ORIGINAL)
                transformations(SignatureInkTransformation)
            }
        }.build()
    }
    var loaded by remember(signature.imageUrl) { mutableStateOf(false) }
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = horizontalPadding),
        horizontalAlignment = Alignment.Start,
    ) {
        AsyncImage(
            model = request,
            contentDescription = name,
            contentScale = ContentScale.Fit,
            colorFilter = if (isSvg) ColorFilter.tint(Color.White) else null,
            onState = { if (it is AsyncImagePainter.State.Success) loaded = true },
            modifier = Modifier
                .padding(top = 20.dp, bottom = 6.dp)
                .height(ABOUT_LOGO_HEIGHT)
                .aspectRatio(aspect),
        )
        if (loaded) SignedByCaption(name = name, palette = palette, textAlign = TextAlign.Start)
    }
}

/**
 * The artist page's "About the artist" section enclosed within a clean card at the bottom of the page.
 */
@Composable
private fun ArtistAboutCard(
    title: String,
    text: String?,
    stats: (@Composable () -> Unit)?,
    footer: (@Composable () -> Unit)?,
    palette: ArtworkPalette,
    modifier: Modifier = Modifier,
) {
    val shape = remember { RoundedCornerShape(20.dp).continuous() }
    var expanded by remember(text) { mutableStateOf(false) }
    var clipped by remember(text) { mutableStateOf(false) }
    // YouTube ends the blurb with "From Wikipedia (https://…) under Creative Commons…". That line is
    // a credit, not part of the text: it comes off the body and goes below it as a link.
    val credit = remember(text) { text?.let(::splitWikipediaCredit) }
    val body = credit?.first ?: text
    val uriHandler = androidx.compose.ui.platform.LocalUriHandler.current

    Column(
        modifier = modifier
            .clip(shape)
            .background(Color.White.copy(alpha = LIGHT_FILL_ALPHA), shape)
            .border(1.dp, Color.White.copy(alpha = TOP_RELEASE_EDGE_ALPHA), shape)
            .padding(20.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = palette.onBackground,
        )

        if (stats != null) {
            Spacer(Modifier.height(14.dp))
            stats()
        }

        if (body != null) {
            Spacer(Modifier.height(if (stats != null) 14.dp else 12.dp))
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.onBackgroundVariant,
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
                    text = stringResource(if (expanded) R.string.less else R.string.more),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    modifier = Modifier
                        .clickable { expanded = !expanded }
                        .padding(vertical = 4.dp),
                )
            }
            if (credit?.second != null) {
                Spacer(Modifier.height(8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { runCatching { uriHandler.openUri(credit.second!!) } }
                        .padding(vertical = 4.dp),
                ) {
                    Text(
                        text = stringResource(R.string.about_from_wikipedia),
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.onBackgroundVariant,
                    )
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                        contentDescription = null,
                        tint = palette.onBackgroundVariant,
                        modifier = Modifier.size(12.dp),
                    )
                }
            }
        }

        footer?.invoke()
    }
}

/**
 * Splits a trailing "From Wikipedia (url) under Creative Commons …" credit off a blurb: the text
 * without it, and the article's address, when the credit states one. Null when there is no credit.
 */
private fun splitWikipediaCredit(text: String): Pair<String, String?>? {
    val at = Regex("""(?is)\s*\(?\s*(from|source:?|via)\s+wikipedia""").find(text) ?: return null
    val body = text.substring(0, at.range.first).trim()
    if (body.isEmpty()) return null
    val url = Regex("""https?://[^\s)]*wikipedia\.org[^\s)]*""").find(text, at.range.first)?.value
    return body to url
}

@Composable
private fun SectionHeading(
    title: String,
    palette: ArtworkPalette,
    onShowAll: (() -> Unit)? = null,
    horizontalPadding: Dp = PAGE_GUTTER,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = horizontalPadding,
                end = horizontalPadding,
                top = 10.dp,
                bottom = 8.dp,
            ),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium,
            color = palette.onBackground,
            modifier = Modifier.weight(1f, fill = false),
        )
        if (onShowAll != null) {
            Text(
                text = stringResource(R.string.show_all),
                style = MaterialTheme.typography.titleSmall,
                color = palette.accent,
                modifier = Modifier
                    .clickable(onClick = onShowAll)
                    .padding(start = 12.dp, top = 4.dp, bottom = 4.dp),
            )
        }
    }
}

/** Compact row used inside the artist song grid; no swipe, to keep the
 *  horizontal pager's gestures unambiguous. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CompactSongRow(
    song: Song,
    palette: ArtworkPalette,
    onClick: () -> Unit,
    onLongPress: () -> Unit,
    downloadedTint: Color? = null,
    isCurrent: Boolean = false,
    isPlaying: Boolean = false,
) {
    val offlineBlocked = AppUi.host.unplayableOffline(song)
    val dimAlpha by animateFloatAsState(
        targetValue = if (offlineBlocked) 0.38f else 1f,
        animationSpec = tween(durationMillis = 400, easing = FastOutSlowInEasing),
        label = "compactSongDim",
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (offlineBlocked) {
                    Modifier
                } else {
                    Modifier.longPressMenuClickable(onClick = onClick, onLongClick = onLongPress)
                },
            )
            .alpha(dimAlpha)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.trackArtSize(48.dp, song.isVideo)) {
            AsyncImage(
                model = song.artworkAt(ROW_ART_PX),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .matchParentSize()
                    .clip(RoundedCornerShape(7.dp))
                    .thumbnailBorder(RoundedCornerShape(7.dp))
                    .background(palette.elevated),
            )
            if (isCurrent && isPlaying) SearchPlayingBars(Modifier.align(Alignment.Center))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            ExplicitSongTitle(
                song = song,
                style = MaterialTheme.typography.titleMedium,
                color = if (isCurrent) palette.accent else palette.onBackground,
            )
            Text(
                // The artist's page bills each row by its plays, not by the artist.
                text = song.plays ?: song.artist,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.onBackgroundVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (downloadedTint != null) {
            DownloadedBadge(song.videoId, downloadedTint)
        }
        RowMoreButton(
            onClick = onLongPress,
            tint = palette.onBackgroundVariant,
            hangOutset = 0.dp,
            modifier = Modifier.padding(end = 5.dp),
        )
    }
}

/**
 * A row under "Suggested" — a track YouTube offers to round the playlist
 * out but that was never added. [onAdd] is the point of the row, so it gets
 * the trailing spot a track already on the playlist spends on "more"; the
 * long-press sheet is still one gesture away for anything else.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SuggestedSongRow(
    song: Song,
    palette: ArtworkPalette,
    onClick: () -> Unit,
    onLongPress: () -> Unit,
    onAdd: () -> Unit,
    onSwipeToQueue: (() -> Unit)? = null,
    onSwipeAction: ((SongSwipeAction) -> Unit)? = null,
    onSwipeHoldPlaylist: (() -> Unit)? = null,
    downloadedTint: Color? = null,
    isCurrent: Boolean = false,
    isPlaying: Boolean = false,
) {
    val offlineBlocked = AppUi.host.unplayableOffline(song)
    val dimAlpha by animateFloatAsState(
        targetValue = if (offlineBlocked) 0.38f else 1f,
        animationSpec = tween(durationMillis = 400, easing = FastOutSlowInEasing),
        label = "suggestedSongDim",
    )
    com.music.bitchord.ui.components.SwipeToQueueBox(
        onSwipeToQueue = onSwipeToQueue.takeUnless { offlineBlocked },
        onSwipeAction = onSwipeAction.takeUnless { offlineBlocked },
        onSwipeHoldPlaylist = onSwipeHoldPlaylist.takeUnless { offlineBlocked },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (offlineBlocked) {
                        Modifier
                    } else {
                        Modifier.longPressMenuClickable(
                            onClick = onClick,
                            onLongClick = onLongPress,
                            liftPadding = PaddingValues(horizontal = PAGE_GUTTER),
                        )
                    },
                )
                .alpha(dimAlpha)
                .padding(horizontal = PAGE_GUTTER, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.trackArtSize(52.dp, song.isVideo)) {
                AsyncImage(
                    model = song.artworkAt(ROW_ART_PX),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .matchParentSize()
                        .clip(RoundedCornerShape(8.dp))
                        .thumbnailBorder(RoundedCornerShape(8.dp))
                        .background(palette.elevated),
                )
                if (isCurrent && isPlaying) SearchPlayingBars(Modifier.align(Alignment.Center))
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                ExplicitSongTitle(
                    song = song,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (isCurrent) palette.accent else palette.onBackground,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = song.artist,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.onBackgroundVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (downloadedTint != null) {
                DownloadedBadge(song.videoId, downloadedTint)
            }
            Spacer(Modifier.width(8.dp))
            val addPress = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .touchTarget(36.dp) { clickable(interactionSource = addPress, indication = null, onClick = onAdd) }
                    .clip(CircleShape)
                    .background(palette.accent.copy(alpha = 0.16f))
                    .indication(addPress, LocalIndication.current),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Rounded.Add,
                    contentDescription = stringResource(R.string.add_to_playlist),
                    tint = palette.accent,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

/**
 * The newest release on an artist's shelves — an album, or a single or EP that
 * came out after it. Playlists, videos and related artists share these shelves
 * and are skipped: only an `MPRE…` browse id is a release.
 *
 * Newest by the year in the card's subtitle, which is all a shelf item says
 * about when. Ties and releases with no year keep YouTube's own order, which
 * lists albums first.
 */
private fun List<HomeShelf>.topRelease(): ShelfItem? =
    asSequence()
        .flatMap { it.items.asSequence() }
        .filter { it.browseId?.startsWith("MPRE") == true }
        .withIndex()
        .maxWithOrNull(
            compareBy<IndexedValue<ShelfItem>> { it.value.releaseYear() ?: 0 }
                .thenByDescending { it.index },
        )?.value

private val RELEASE_YEAR = Regex("""\b(19|20)\d{2}\b""")

private fun ShelfItem.releaseYear(): Int? =
    RELEASE_YEAR.find(subtitle)?.value?.toIntOrNull()

/** "Recent Single" and "Recent EP" where the card says so, otherwise "Recent Album". */
@androidx.annotation.StringRes
private fun ShelfItem.recentLabel(): Int {
    val kind = subtitle.lowercase()
    return when {
        kind.contains("single") -> R.string.recent_single
        Regex("""\bep\b""").containsMatchIn(kind) -> R.string.recent_ep
        else -> R.string.recent_album
    }
}

/**
 * The artist page's top-release card: sleeve, what it is and when, and its
 * title, in a squircle panel the width of the page.
 *
 * Proportioned off Apple Music's: a 24pt continuous corner, a 96pt sleeve 12pt
 * in from the edge, the text 12pt after it, and a 32pt add button 19pt in
 * from the end. The panel and its button are a light veil with a light
 * hairline, as Apple's containers read slightly white against the page.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TopReleaseCard(
    item: ShelfItem,
    palette: ArtworkPalette,
    onClick: () -> Unit,
    onLongPress: (() -> Unit)?,
    /** Whether the album is in the library; null while that is still being read. */
    saved: Boolean?,
    /** Null hides the button. */
    onToggleSaved: (() -> Unit)?,
) {
    val shape = remember { RoundedCornerShape(TOP_RELEASE_CORNER).continuous() }
    // Concentric with the panel: its corner less the inset the sleeve sits at.
    val coverShape = remember { RoundedCornerShape(TOP_RELEASE_CORNER - TOP_RELEASE_INSET).continuous() }
    val haptics = rememberHaptics()
    val hasButton = onToggleSaved != null && saved != null
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = ARTIST_CONTENT_GUTTER)
            .padding(bottom = 22.dp)
            // A light veil rather than the dark glass: Apple's containers read
            // slightly white against the page, and a dark panel reads as a hole.
            .clip(shape)
            .background(Color.White.copy(alpha = LIGHT_FILL_ALPHA), shape)
            .border(1.dp, Color.White.copy(alpha = TOP_RELEASE_EDGE_ALPHA), shape)
            .clip(shape)
            .longPressMenuClickable(onClick = onClick, onLongClick = onLongPress)
            .padding(
                start = TOP_RELEASE_INSET,
                top = TOP_RELEASE_INSET,
                bottom = TOP_RELEASE_INSET,
                end = if (hasButton) 19.dp else TOP_RELEASE_INSET,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AsyncImage(
            model = item.thumbnailUrl.artworkAt(CARD_ART_PX),
            contentDescription = null,
            modifier = Modifier
                .size(96.dp)
                .clip(coverShape)
                .border(1.dp, Color.White.copy(alpha = TOP_RELEASE_COVER_EDGE_ALPHA), coverShape)
                .background(palette.elevated),
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            // The lines either side of the title in the player's secondary
            // treatment, the artist line's: the page's own colour, partly
            // transparent.
            val secondary = palette.onBackground.copy(alpha = TOP_RELEASE_SECONDARY_ALPHA)
            Text(
                text = item.subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = secondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            // Faded out at the end of its last line, as the player's title is,
            // and set a little tighter than the scale for when it takes two.
            FadingText(
                text = item.title,
                style = MaterialTheme.typography.titleLarge.copy(
                    lineHeight = TOP_RELEASE_TITLE_LINE_HEIGHT,
                    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
                ),
                color = palette.onBackground,
                maxLines = 2,
            )
            Text(
                text = stringResource(item.recentLabel()),
                style = MaterialTheme.typography.bodyMedium,
                color = secondary,
                maxLines = 1,
            )
        }
        if (onToggleSaved != null && saved != null) {
            Spacer(Modifier.width(10.dp))
            val savePress = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .touchTarget(32.dp) {
                        clickable(interactionSource = savePress, indication = null) {
                            haptics.play(if (saved) Haptic.ToggleOff else Haptic.ToggleOn)
                            onToggleSaved()
                        }
                    }
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = LIGHT_FILL_ALPHA), CircleShape)
                    .border(1.dp, Color.White.copy(alpha = TOP_RELEASE_EDGE_ALPHA), CircleShape)
                    .indication(savePress, LocalIndication.current),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (saved) Icons.Rounded.Check else Icons.Rounded.Add,
                    contentDescription = stringResource(
                        if (saved) R.string.remove_from_library else R.string.add_to_library,
                    ),
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(17.dp),
                )
            }
        }
    }
}

/** The top-release panel's continuous corner, and the inset its sleeve sits at. */
private val TOP_RELEASE_CORNER = 24.dp
private val TOP_RELEASE_INSET = 12.dp

/** The panel's secondary lines, at the player's artist line's strength. */
private const val TOP_RELEASE_SECONDARY_ALPHA = 0.55f

/** The panel's title on two lines: a little under titleLarge's natural 24sp. */
private val TOP_RELEASE_TITLE_LINE_HEIGHT = 22.sp

/** The white veil under Apple-style containers and their buttons. */
private const val LIGHT_FILL_ALPHA = 0.07f
/** A side button this user can't use — a guest's Add or Subscribe. */
private const val DISABLED_ACTION_ALPHA = 0.38f

/** Brighter than the default 0.15 hairlines, as on Apple Music's own card. */
private const val TOP_RELEASE_EDGE_ALPHA = 0.10f
private const val TOP_RELEASE_COVER_EDGE_ALPHA = 0.215f

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SectionCard(
    item: ShelfItem,
    palette: ArtworkPalette,
    onClick: () -> Unit,
    modifier: Modifier = Modifier.width(SHELF_CARD_WIDTH),
    isCircular: Boolean = false,
    onLongPress: (() -> Unit)? = null,
) {
    // An artist's Videos shelf: widescreen, as on the web player.
    if (item.isVideo) {
        VideoShelfCard(
            item = item,
            onClick = onClick,
            onLongPress = onLongPress,
            modifier = modifier,
            titleColor = palette.onBackground,
            subtitleColor = palette.onBackgroundVariant,
            placeholderColor = palette.elevated,
        )
        return
    }
    val shape = if (isCircular) CircleShape else RoundedCornerShape(10.dp)
    Column(
        horizontalAlignment = if (isCircular) Alignment.CenterHorizontally else Alignment.Start,
        modifier = modifier
            .longPressMenuClickable(onClick = onClick, onLongClick = onLongPress),
    ) {
        AsyncImage(
            model = item.thumbnailUrl.artworkAt(CARD_ART_PX),
            contentDescription = null,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(shape)
                .thumbnailBorder(shape)
                .background(palette.elevated, shape),
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = item.title,
            style = MaterialTheme.typography.titleMedium,
            color = palette.onBackground,
            textAlign = if (isCircular) TextAlign.Center else TextAlign.Start,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            text = item.subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.onBackgroundVariant,
            textAlign = if (isCircular) TextAlign.Center else TextAlign.Start,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun ArtistShelfGridPage(
    shelf: HomeShelf,
    palette: ArtworkPalette,
    onItemClick: (ShelfItem) -> Unit,
    onItemLongPress: ((ShelfItem) -> Unit)?,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val gridState = rememberLazyGridState()
    val isArtistSection = remember(shelf.items) { shelf.isArtistShelf() }
    BoxWithConstraints(modifier.fillMaxSize().background(palette.background)) {
        val grid = libraryGrid(maxWidth - PAGE_GUTTER * 2)
        LazyVerticalGrid(
            columns = GridCells.Fixed(grid.columns),
            state = gridState,
            contentPadding = PaddingValues(
                top = topBarContentPadding(),
                bottom = contentPadding.calculateBottomPadding() + 16.dp,
            ),
            horizontalArrangement = Arrangement.spacedBy(LIBRARY_GRID_SPACING),
            verticalArrangement = Arrangement.spacedBy(20.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = PAGE_GUTTER),
        ) {
            items(shelf.items, key = { it.browseId ?: it.videoId ?: it.title }) { item ->
                SectionCard(
                    item = item,
                    palette = palette,
                    onClick = { onItemClick(item) },
                    onLongPress = onItemLongPress?.let { { it(item) } },
                    isCircular = isArtistSection,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

/**
 * Splits the one subtitle a browse row hands over — "Album • Travis Scott •
 * 2023", or sometimes just "Travis Scott" — into the credit line and the
 * metadata line the header shows separately.
 *
 * Everything is optional, because every caller supplies a different amount of
 * it: the player knows an album's artist but not its year, search knows both,
 * and a home card frequently knows neither.
 */
@Composable
private fun DetailPage.headerLines(trackCount: Int, playtime: String? = null): Pair<String, String> {
    val parts = subtitle.split("•", "·").map { it.trim() }.filter { it.isNotEmpty() }
    val year = parts.lastOrNull { it.length == 4 && it.all(Char::isDigit) }
    val kind = parts.firstOrNull { it.lowercase(Locale.ROOT) in KIND_WORDS }
    val localizedSingle = pluralStringResource(R.plurals.track_count_plural, 1, 1)
        .replace(Regex("""[\d\s,.]+"""), "").lowercase(Locale.ROOT)
    val localizedPlural = pluralStringResource(R.plurals.track_count_plural, 2, 2)
        .replace(Regex("""[\d\s,.]+"""), "").lowercase(Locale.ROOT)
    // Liked songs is nobody's playlist: YouTube bills it to "Auto playlist", which is no credit.
    val noCredit = browseId == YtMusicRepository.LIKED_MUSIC || browseId == "LM" ||
        OfflinePlaylists.isLikedPage(browseId)
    val credit = parts.map { it.replace(PLAY_COUNT_REGEX, "").trim() }.filter { part ->
        if (part.isEmpty() || noCredit || part == year || part == kind) return@filter false
        val noun = TRACK_COUNT_REGEX.matchEntire(part)?.groupValues?.get(1)?.trim()?.lowercase(Locale.ROOT)
        noun == null || (
            noun !in TRACK_COUNT_WORDS &&
                noun != localizedSingle &&
                noun != localizedPlural
            )
    }.joinToString(", ")
    // Title case, "Playlist · 2022 · 10 Tracks · 38 min" — except the
    // playtime, whose "min" and "1h 25m" are units, not words.
    // An artist grouped out of a device folder is a plain track list, not an
    // artist page, but it is still billed as the artist it is.
    // A device directory plays like a playlist, but it is billed as a folder.
    val localKind = when {
        browseId.startsWith("radio:") -> "Radio"
        LocalGroups.isArtist(browseId) -> stringResource(R.string.artist)
        LocalGroups.isDirectory(browseId) -> stringResource(R.string.folder)
        else -> null
    }
    val meta = listOfNotNull(
        (kind ?: localKind ?: type.localizedLabel())?.capitalizeWords(),
        year,
        trackCount.takeIf { it > 0 }?.let {
            pluralStringResource(R.plurals.track_count_plural, it, it).capitalizeWords()
        },
        playtime,
    ).joinToString(" · ")
    return credit to meta
}

/** The glyph on a release page's placeholder sleeve: what kind of thing has no cover. */
private fun DetailPage.placeholderIcon(): ImageVector = deviceFolderIcon(browseId) ?: when {
    browseId.startsWith("radio:") -> SfIcons.Radio
    LocalGroups.isArtist(browseId) -> Icons.Rounded.Person
    OfflinePlaylists.isLikedPage(browseId) -> Icons.Rounded.Favorite
    LocalGroups.isDirectory(browseId) -> Icons.Rounded.Folder
    type == BrowseType.ALBUM -> Icons.Rounded.Album
    type == BrowseType.PLAYLIST -> Icons.AutoMirrored.Rounded.QueueMusic
    else -> BitChordIcons.MusicNote
}

/** "10 tracks" → "10 Tracks", "playlist" → "Playlist". */
private fun String.capitalizeWords(): String =
    split(' ').joinToString(" ") { word ->
        word.replaceFirstChar { it.titlecase(Locale.getDefault()) }
    }

/** Subtitle words that name what a page *is* rather than who made it. */
private val KIND_WORDS = setOf(
    "album", "single", "ep", "playlist", "artist", "podcast", "episode", "song", "video", "radio",
)

// "1.2M views", "12K reproducciones", "3,4 mil escuchas": a play tally is no part of anyone's name.
private val PLAY_COUNT_REGEX = Regex(
    """\s*\d[\d.,]*\s*(?:[kmbKMB]|mil|mill[oó]n(?:es)?|mio|mln|tsd)?\s*(?:views?|plays?|listens?|listeners?|streams?|visualizaciones|reproducciones|escuchas|oyentes|visualiza[cç][õo]es|reprodu[cç][õo]es|ouvintes|vues|[ée]coutes|auditeurs|aufrufe|wiedergaben|h[öo]rer|visualizzazioni|riproduzioni|ascoltatori).*$""",
    RegexOption.IGNORE_CASE,
)
private val TRACK_COUNT_REGEX = Regex("""^\d[\d,.]*\+?\s*([^\d\s].*)$""")
private val TRACK_COUNT_WORDS = setOf(
    "song", "songs",
    "track", "tracks",
    "video", "videos", "vídeo", "vídeos",
    "episode", "episodes", "episodio", "episodios",
    "canción", "cancion", "canciones",
    "pista", "pistas",
    "tema", "temas",
    "música", "musica", "músicas", "musicas",
    "faixa", "faixas",
    "titre", "titres", "chanson", "chansons",
    "titel", "lied", "lieder",
    "brano", "brani", "canzone", "canzoni",
    "item", "items", "elemento", "elementos",
)

@Composable
private fun BrowseType.localizedLabel(): String? = when (this) {
        BrowseType.ALBUM -> stringResource(R.string.album)
        BrowseType.PLAYLIST -> stringResource(R.string.playlist)
        BrowseType.ARTIST -> stringResource(R.string.artist)
        BrowseType.OTHER -> null
    }

/**
 * How long the page plays for — "41 min", "1h 25m" — summed over the rows
 * on it, or null when none of them carry a duration. A playlist still filling
 * in counts up with it, so the figure is never ahead of the list it sits over.
 */
@Composable
private fun List<Song>.playtime(): String? {
    val minutes = sumOf { it.durationMillis() } / 60_000
    return when {
        minutes <= 0 -> null
        minutes < 60 -> stringResource(R.string.minutes_short, minutes.toInt())
        else -> stringResource(R.string.hours_minutes_short, (minutes / 60).toInt(), (minutes % 60).toInt())
    }
}
