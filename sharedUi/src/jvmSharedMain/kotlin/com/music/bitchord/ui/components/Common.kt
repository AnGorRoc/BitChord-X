package com.music.bitchord.ui.components

import androidx.compose.ui.graphics.luminance
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.indication
import com.music.bitchord.ui.theme.pageBackdrop
import androidx.compose.ui.layout.ContentScale
import com.music.bitchord.ui.LocalPullToRefreshEnabled
import com.music.bitchord.ui.AppUiHost
import com.music.bitchord.ui.AppUi
import com.music.bitchord.sharedui.resources.*
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import com.music.bitchord.data.model.LyricMatch
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import androidx.compose.foundation.Image
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import com.music.bitchord.ui.utils.detectSidewaysDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import com.music.bitchord.data.settings.SWIPE_ARM_FRACTION
import com.music.bitchord.data.settings.SWIPE_HOLD_DURATION_MS
import com.music.bitchord.data.settings.SongSwipeAction
import com.music.bitchord.data.settings.SongSwipeDirection
import com.music.bitchord.data.settings.holdRingProgress
import com.music.bitchord.data.settings.resolveSwipeAction
import com.music.bitchord.data.settings.rubberBandSwipeOffset
import com.music.bitchord.data.settings.updateSwipeArmedState
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import com.music.bitchord.ui.player.MESH_CYCLE_MILLIS
import com.music.bitchord.ui.player.MeshGradientBackground
import com.music.bitchord.ui.player.WelcomeMeshPalettes
import com.music.bitchord.ui.player.cyclingMeshPalette
import androidx.compose.foundation.clickable
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import kotlinx.coroutines.delay
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.LibraryAdd
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.ui.haptics.Haptic
import com.music.bitchord.ui.haptics.rememberHaptics
import kotlin.math.abs
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.music.bitchord.data.model.ROW_ART_PX
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.model.isMatchPending
import com.music.bitchord.data.model.isMatchMissing
import androidx.compose.ui.draw.alpha
import androidx.compose.material3.CircularProgressIndicator
import com.music.bitchord.data.model.artworkAt
import androidx.compose.foundation.border

/**
 * The left and right inset every page's content sits at — the artist page's
 * edge, which every other page now shares, so a track row, a card or a
 * heading starts at the same place whichever page it is on.
 */
val PAGE_GUTTER = 16.dp

/**
 * The inset the floating chrome sits at: the mini player, the tab bar and the
 * top bar's controls. The same as [PAGE_GUTTER], so the bars' edges line up
 * with the content scrolling beneath them rather than sitting just outside it.
 */
val BAR_GUTTER = PAGE_GUTTER

/** Where a divider under a track row starts: clear of the 52dp of artwork. */
val ROW_DIVIDER_INSET = PAGE_GUTTER + 68.dp

/**
 * A numbered row's track-number column, the number centred in it: room for
 * three digits. It sits between two page gutters — the row's own on the left,
 * a matching gap before the title on the right — so the number has the same
 * space either side of it, counted from the screen edge.
 */
val TRACK_NUMBER_WIDTH = 24.dp

/** Where a divider under a numbered row starts: at its title, past the number. */
val NUMBERED_ROW_DIVIDER_INSET = PAGE_GUTTER + TRACK_NUMBER_WIDTH + PAGE_GUTTER

/**
 * How wide the floating bars at the foot of the page — the tab bar and the mini
 * player above it — are ever allowed to get.
 *
 * Both are fixed rows of controls with a fixed amount to say, not content that
 * benefits from room, and a phone is the width they were spaced for. Run right
 * across a tablet the four tabs end up a hand apart with their labels marooned
 * in the middle of nothing, and the mini player puts its artwork and its buttons
 * at opposite ends of the screen with a lake of frosted glass between. Past this
 * they stop growing and centre themselves over the page instead.
 *
 * Set clear of the widest phone (448dp less the two [PAGE_GUTTER]s is 428dp), so
 * on a phone it does nothing and the bars still line up with the page's content.
 */
val FLOATING_BAR_MAX_WIDTH = 440.dp

/**
 * Width of a card in the compact carousels — home shelves, library shelves and
 * the artist page's releases alike.
 *
 * Sized so a phone-width row shows two cards whole with the edge of a third
 * showing: enough to say the row scrolls without a card being half a card.
 */
val SHELF_CARD_WIDTH = 150.dp

/**
 * A track's thumbnail box at [height]: square for a song, 16:9 at the same
 * height for a music video — its picture's own shape, as YouTube Music lists
 * one, rather than a still cropped into a square — unless the listener asked
 * for square, see [VideoThumbnails].
 */
fun Modifier.trackArtSize(height: Dp, isVideo: Boolean): Modifier =
    if (isVideo && !VideoThumbnails.square) size(width = height * (16f / 9f), height = height) else size(height)

/**
 * The "Square video thumbnails" setting, as every surface that sizes a music
 * video reads it. Compose state rather than a flow so a plain read anywhere in
 * composition follows it, [trackArtSize] and [VIDEO_CARD_WIDTH][com.music.bitchord.ui.screens.VIDEO_CARD_WIDTH]
 * included, without each caller collecting it.
 */
object VideoThumbnails {
    var square by mutableStateOf(false)
}

/** Share of the row a lead-shelf card takes, so the next one peeks in past it. */
private const val HERO_CARD_FRACTION = 0.70f

/**
 * How wide a lead-shelf card is ever allowed to get.
 *
 * The fraction alone is a phone measurement wearing a percent sign: 70% of a
 * tablet is a card the better part of a foot across, and a hero card is a
 * caption over some artwork rather than a canvas — blown up that far it stops
 * being the top of a feed and becomes a poster with a shelf hiding under it.
 *
 * Set just clear of what the widest phone asks for (0.70 of 448dp is 314dp), so
 * every phone keeps the width the fraction gives it and only a screen wider than
 * any phone is held back to it.
 */
private val HERO_CARD_MAX_WIDTH = 320.dp

/** A lead-shelf card's proportions: a touch taller than it is wide. */
const val HERO_CARD_RATIO = 0.92f

/**
 * How wide a lead-shelf card should be in a row [available] wide — the shared
 * answer for the real shelf and for the skeleton that stands in for it, which
 * have to agree to the pixel or the feed jumps when the data lands.
 *
 * Given the row's own width rather than the window's, so it is still right in
 * the narrower column a tablet leaves once the player has taken its pane.
 * Height follows from [HERO_CARD_RATIO], so the card keeps its shape at any
 * width.
 */
fun heroCardWidth(available: Dp): Dp = minOf(available * HERO_CARD_FRACTION, HERO_CARD_MAX_WIDTH)

/** Share of the row a page of tracks takes, so the next page peeks in past it. */
private const val TRACK_COLUMN_FRACTION = 0.88f

/**
 * How wide a sideways-paging column of track rows is ever allowed to get.
 *
 * Same trap [HERO_CARD_MAX_WIDTH] answers, and worse for a list: a track row is
 * artwork, a title and a subtitle, none of which have any use for more room. At
 * 88% of a tablet the row's contents stay their own size and the space all lands
 * between the title and the overflow button, so four songs eat the width of the
 * screen and read as a page half-filled rather than a shelf.
 *
 * 400dp clears what the widest phone asks for (0.88 of 448dp is 394dp), so every
 * phone keeps the width the fraction gives it and only a tablet is held back —
 * to a column near a phone's own width, which is the size these rows were drawn
 * at, with the next page showing beside it.
 */
private val TRACK_COLUMN_MAX_WIDTH = 400.dp

/**
 * How wide a column of track rows should be in a row [available] wide — shared
 * by Home's Recents, an artist's Top songs, and the skeletons that stand in for
 * them, which have to agree to the pixel or the page jumps when the data lands.
 */
fun trackColumnWidth(available: Dp): Dp =
    minOf(available * TRACK_COLUMN_FRACTION, TRACK_COLUMN_MAX_WIDTH)

/** How many cards sit across a library grid row, and how wide each lands. */
data class LibraryGridSpec(val columns: Int, val cardWidth: Dp)

/**
 * The narrowest a library grid card is let get before another column gives way.
 *
 * Deliberately the same 140.dp minimum the Local Music and Downloads grids pass
 * to `GridCells.Adaptive`, so a cover on a "Show all" page is the same size as
 * the same cover on those pages rather than noticeably smaller.
 */
private val LIBRARY_GRID_MIN_CARD_WIDTH = 140.dp

/** Gap between cards in a library grid, in both directions. */
val LIBRARY_GRID_SPACING = 12.dp

private const val LIBRARY_GRID_MIN_COLUMNS = 2

/** Library shelves never grow past this many across, however wide the screen. */
private const val LIBRARY_GRID_MAX_COLUMNS = 5

/**
 * How a Library shelf's full "Show all" page lays out as a grid, in
 * [available] dp of row — see `LibraryGridPage`.
 *
 * Columns follow from [LIBRARY_GRID_MIN_CARD_WIDTH] — as many as fit — rather
 * than from a fixed count, so a phone settles on 2 and a tablet fills out
 * towards the 5-column ceiling. This is the same arithmetic `GridCells.Adaptive`
 * runs, at the same minimum, gutter and spacing the Local Music and Downloads
 * grids use, which is what keeps a card here the size of a card there. Every
 * width is already in dp, which is what
 * makes this "based on device width and dpi" rather than a raw pixel count: a
 * dp reads the same physical size on a 420ppi phone as on a 160ppi tablet, so
 * the column count tracks how much room there actually is rather than how
 * many pixels the panel happens to report.
 *
 * The shelf's own preview row on the Library page itself is unrelated — it
 * keeps the fixed [SHELF_CARD_WIDTH] every other shelf uses and a flat
 * five-card cap rather than a width-derived one, so a card is the same size
 * whether the row it's in scrolls or not. See `LibraryGridShelf`.
 */
fun libraryGrid(available: Dp): LibraryGridSpec {
    val raw = ((available + LIBRARY_GRID_SPACING) / (LIBRARY_GRID_MIN_CARD_WIDTH + LIBRARY_GRID_SPACING))
        .toInt()
    val columns = raw.coerceIn(LIBRARY_GRID_MIN_COLUMNS, LIBRARY_GRID_MAX_COLUMNS)
    val cardWidth = (available - LIBRARY_GRID_SPACING * (columns - 1)) / columns
    return LibraryGridSpec(columns, cardWidth)
}

/**
 * One track row, used by search, library and detail pages.
 *
 * Swiping it either way queues the track or plays it next, per
 * [AppSettings.swipeToPlayNext] — the row springs back rather than
 * dismissing, since nothing is being removed. Long-press opens the actions
 * menu.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun SongRow(
    song: Song,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongPress: (() -> Unit)? = null,
    /**
     * What the trailing ⋮ does, when it should differ from [onLongPress].
     *
     * Defaults to the long-press, since on most pages the two are the same
     * menu. Downloads is the exception: holding a row there starts a
     * multi-selection, and the ⋮ has to stay the actions sheet rather than
     * silently tick a checkbox.
     */
    onMore: (() -> Unit)? = null,
    onSwipeToQueue: (() -> Unit)? = null,
    onSwipeAction: ((SongSwipeAction) -> Unit)? = null,
    onSwipeHoldPlaylist: (() -> Unit)? = null,
    /**
     * What the row paints over the swipe reveal as it slides back.
     *
     * It has to be the colour of the page the row is *on*, not the theme's
     * background — an album page tinted from its sleeve would otherwise drag a
     * black band across itself on every swipe.
     */
    rowBackground: Color = com.music.bitchord.ui.theme.pageBackground(),
    /**
     * Drawn in place of the artwork, for lists where every row would otherwise
     * repeat the same cover — an album's own track listing.
     */
    trackNumber: Int? = null,
    /**
     * The artist line, and the track number when there is one.
     *
     * A page tinted from its artwork wants this brighter than the flat feeds
     * do: the usual dim grey is pitched against black, and against a mid-toned
     * wash it stops being legible as a second line and starts disappearing.
     */
    subtitleColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    /**
     * What the badge on an already-downloaded row is tinted, or null to leave
     * those rows unmarked.
     *
     * Null is for the Downloads page itself, where every row qualifies and the
     * badge would say nothing. The colour is a parameter for the same reason
     * [subtitleColor] is: a page tinted from its artwork draws its accent from
     * the sleeve, and the theme's primary against that wash is exactly the
     * kind of thing that reads as pasted on.
     */
    downloadedTint: Color? = MaterialTheme.colorScheme.primary,
    /** Whether this row is the current item in the player's queue. */
    isCurrent: Boolean = false,
    /** Distinguishes active playback from the same current item while paused. */
    isPlaying: Boolean = false,
    /** Accent supplied by artwork-tinted pages. */
    activeTint: Color = MaterialTheme.colorScheme.primary,
    /** Search results use artwork bars instead of the usual current-song icon. */
    searchPlayingStyle: Boolean = false,
    /**
     * Why search put this row first: the query is a line of its lyrics. Shown
     * as a third line, the lyric with the query's words picked out.
     */
    lyricMatch: LyricMatch? = null,
    /** True while a Downloads row belongs to the current multi-selection. */
    selected: Boolean = false,
    /**
     * Leads the artist line with the tier the row's source offered — Lossless,
     * Hi-Res Lossless, Dolby Atmos, High quality — for lists where rows from
     * different catalogues sit side by side: the Addons search.
     */
    showSourceQuality: Boolean = false,
    /**
     * A control of the page's own, drawn just ahead of the ⋮ — the Cached
     * songs folder's per-track download button. Null on every other list.
     */
    trailing: (@Composable () -> Unit)? = null,
) {
    // Offline, a song that is not saved on the phone is shown dimmed and is not something a tap, a swipe
    // or a menu can act on: it would only have to be skipped.
    val offlineBlocked = AppUi.host.unplayableOffline(song)
    val swipeActive = !offlineBlocked && (onSwipeAction != null || onSwipeToQueue != null || onSwipeHoldPlaylist != null)
    SwipeToQueueBox(
        onSwipeToQueue = onSwipeToQueue.takeUnless { offlineBlocked },
        onSwipeAction = onSwipeAction.takeUnless { offlineBlocked },
        onSwipeHoldPlaylist = onSwipeHoldPlaylist.takeUnless { offlineBlocked },
        modifier = modifier,
    ) {
        SongRowContent(
            song = song,
            onClick = if (offlineBlocked) ({}) else onClick,
            onLongPress = onLongPress.takeUnless { offlineBlocked },
            onMore = (onMore ?: onLongPress).takeUnless { offlineBlocked },
            dimmed = offlineBlocked,
            modifier = when {
                !swipeActive -> modifier
                // The page's own colour: painted as the page, so a gradient page keeps its gradient.
                rowBackground == com.music.bitchord.ui.theme.pageBackground() -> Modifier.pageBackdrop()
                rowBackground != Color.Transparent -> Modifier.background(rowBackground)
                else -> Modifier
            },
            trackNumber = trackNumber,
            subtitleColor = subtitleColor,
            downloadedTint = downloadedTint,
            isCurrent = isCurrent,
            isPlaying = isPlaying,
            activeTint = activeTint,
            searchPlayingStyle = searchPlayingStyle,
            lyricMatch = lyricMatch,
            selected = selected,
            showSourceQuality = showSourceQuality,
            trailing = trailing,
        )
    }
}

/**
 * The lyric a search query matched, under a result: a quote mark in the
 * accent, then the line, the query's words in full colour and weight and the
 * rest in the row's dim subtitle tone, all of it tinted with the logo's rose
 * and a slow wave passing over it ([lyricShimmer]). One line; the start is moved up to the
 * match (see [LyricMatch.focused]) so the ellipsis never eats it.
 */
@Composable
fun LyricMatchLine(
    match: LyricMatch,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    accent: Color = MaterialTheme.colorScheme.primary,
) {
    val shown = remember(match) { match.focused() }
    val emphasis = MaterialTheme.colorScheme.onBackground
    val text = remember(shown, color, emphasis) {
        buildAnnotatedString {
            append(shown.excerpt)
            addStyle(SpanStyle(color = color), 0, shown.excerpt.length)
            shown.highlights.forEach { range ->
                addStyle(
                    SpanStyle(color = emphasis, fontWeight = FontWeight.SemiBold),
                    range.first,
                    (range.last + 1).coerceAtMost(shown.excerpt.length),
                )
            }
        }
    }
    val description = stringResource(Res.string.lyric_match_description, match.excerpt)
    Row(
        modifier = modifier.semantics(mergeDescendants = true) { contentDescription = description }
            .lyricShimmer(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Rounded.FormatQuote,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * The app logo's reds, softened, over the content's glyphs only (SrcAtop on
 * an offscreen layer, so the background never lights up): the whole line
 * takes a light rose tint, and a slow wave of paler rose sweeps across it
 * again and again, like an assistant's "thinking" text. It says this row is
 * here for something special, the words the listener sang, without shouting.
 * On a light theme the logo's own deeper reds stand in, since pale rose
 * would vanish on white.
 */
@Composable
private fun Modifier.lyricShimmer(): Modifier {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val palette = if (dark) LyricShimmerOnDark else LyricShimmerOnLight
    val transition = rememberInfiniteTransition(label = "lyricShimmer")
    val progress = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = LYRIC_SHIMMER_SWEEP_MS, delayMillis = LYRIC_SHIMMER_PAUSE_MS, easing = LinearEasing),
        ),
        label = "lyricShimmerProgress",
    )
    return this
        .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .drawWithContent {
            drawContent()
            drawRect(color = palette.base, blendMode = BlendMode.SrcAtop)
            val band = size.width * 0.4f
            val center = -band + (size.width + band * 2) * progress.value
            drawRect(
                brush = Brush.linearGradient(
                    0f to Color.Transparent,
                    0.3f to palette.edge,
                    0.5f to palette.crest,
                    0.7f to palette.edge,
                    1f to Color.Transparent,
                    start = Offset(center - band, 0f),
                    end = Offset(center + band, size.height),
                ),
                blendMode = BlendMode.SrcAtop,
            )
        }
}

/** The lyric line's tint: [base] over all of it, [edge] and [crest] in the passing wave. */
private class LyricShimmerPalette(val base: Color, val edge: Color, val crest: Color)

// From the logo (ic_liquid_glass_foreground): crimson #E12542 to rose #DF5267,
// lightened for dark backgrounds and kept translucent so the text shows through.
private val LyricShimmerOnDark = LyricShimmerPalette(
    base = Color(0xFFF7CDD5).copy(alpha = 0.6f),
    edge = Color(0xFFF29AAA).copy(alpha = 0.6f),
    crest = Color(0xFFEE8597).copy(alpha = 0.8f),
)
private val LyricShimmerOnLight = LyricShimmerPalette(
    base = Color(0xFFE12542).copy(alpha = 0.18f),
    edge = Color(0xFFDF5267).copy(alpha = 0.45f),
    crest = Color(0xFFE12542).copy(alpha = 0.6f),
)

private const val LYRIC_SHIMMER_SWEEP_MS = 2_600
private const val LYRIC_SHIMMER_PAUSE_MS = 1_400

/** The colour each swipe action wears, on the row and in its settings. */
object SwipeActionColors {
    val PlayNext = Color(0xFF5856D6)
    val AddToQueue = Color(0xFFFF9500)
    val AddToPlaylist = Color(0xFFFF2D55)
}

/**
 * The icons a swiped row shows for each action. The app hands in the ones its
 * ⋮ song menu uses, so a swipe and the menu entry it stands for look alike;
 * these Material ones are only the fallback.
 */
@Immutable
data class SwipeActionIcons(
    val playNext: ImageVector,
    val addToQueue: ImageVector,
    val addToPlaylist: ImageVector,
)

val LocalSwipeActionIcons = staticCompositionLocalOf {
    SwipeActionIcons(
        playNext = Icons.AutoMirrored.Rounded.PlaylistPlay,
        addToQueue = Icons.AutoMirrored.Rounded.PlaylistAdd,
        addToPlaylist = Icons.Rounded.LibraryAdd,
    )
}

@Stable
data class SwipeSettings(
    val rightAction: SongSwipeAction,
    val leftAction: SongSwipeAction,
    val legacyPlayNext: Boolean,
)

val LocalSwipeSettings = compositionLocalOf<SwipeSettings?> { null }

@Composable
fun ProvideSwipeSettings(content: @Composable () -> Unit) {
    val rightAction by AppUi.host.swipeRightAction.collectAsStateWithLifecycle()
    val leftAction by AppUi.host.swipeLeftAction.collectAsStateWithLifecycle()
    val legacyPlayNext by AppUi.host.swipeToPlayNext.collectAsStateWithLifecycle()
    val settings = remember(rightAction, leftAction, legacyPlayNext) {
        SwipeSettings(rightAction, leftAction, legacyPlayNext)
    }
    CompositionLocalProvider(LocalSwipeSettings provides settings, content = content)
}

/**
 * Wraps content with an Apple Music-style directional horizontal swipe gesture:
 * - Rubber-band damping past [SWIPE_ARM_FRACTION] (`38%` of row width).
 * - Hysteresis disarm below `30%` so spring-back never double-ticks.
 * - Stationary hold past threshold (`1.2s` total, ring arc after `220ms`) to
 *   morph into Add to Playlist and invoke [onSwipeHoldPlaylist].
 * - Gap-clipped rounded capsule reveal so transparent album/playlist rows never
 *   bleed background color underneath the shifted row content.
 */
@Composable
fun SwipeToQueueBox(
    onSwipeToQueue: (() -> Unit)? = null,
    onSwipeAction: ((SongSwipeAction) -> Unit)? = null,
    onSwipeHoldPlaylist: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    if (onSwipeAction == null && onSwipeToQueue == null && onSwipeHoldPlaylist == null) {
        content()
        return
    }

    val haptics = rememberHaptics()
    val scope = rememberCoroutineScope()
    val localSettings = LocalSwipeSettings.current
    val rightAction: SongSwipeAction
    val leftAction: SongSwipeAction
    val legacyPlayNext: Boolean
    if (localSettings != null) {
        rightAction = localSettings.rightAction
        leftAction = localSettings.leftAction
        legacyPlayNext = localSettings.legacyPlayNext
    } else {
        val r by AppUi.host.swipeRightAction.collectAsStateWithLifecycle()
        val l by AppUi.host.swipeLeftAction.collectAsStateWithLifecycle()
        val p by AppUi.host.swipeToPlayNext.collectAsStateWithLifecycle()
        rightAction = r
        leftAction = l
        legacyPlayNext = p
    }

    var boxWidth by remember { mutableFloatStateOf(0f) }
    var rawDragPx by remember { mutableFloatStateOf(0f) }
    val animOffsetPx = remember { Animatable(0f) }
    var isDragging by remember { mutableStateOf(false) }
    var armed by remember { mutableStateOf(false) }
    var holdCommitted by remember { mutableStateOf(false) }
    var holdRingFraction by remember { mutableFloatStateOf(0f) }
    val iconPopScale = remember { Animatable(1f) }

    val currentOnSwipeToQueue by rememberUpdatedState(onSwipeToQueue)
    val currentOnSwipeAction by rememberUpdatedState(onSwipeAction)
    val currentOnSwipeHoldPlaylist by rememberUpdatedState(onSwipeHoldPlaylist)

    fun resolveForDirection(direction: SongSwipeDirection): SongSwipeAction = when {
        currentOnSwipeAction != null -> resolveSwipeAction(direction, rightAction, leftAction)
        currentOnSwipeToQueue != null -> if (legacyPlayNext) SongSwipeAction.PLAY_NEXT else SongSwipeAction.ADD_TO_QUEUE
        else -> SongSwipeAction.DISABLED
    }

    fun isDirectionEnabled(direction: SongSwipeDirection): Boolean =
        resolveForDirection(direction) != SongSwipeAction.DISABLED || currentOnSwipeHoldPlaylist != null

    LaunchedEffect(armed, isDragging) {
        if (armed && isDragging && currentOnSwipeHoldPlaylist != null) {
            val startNanos = withFrameNanos { it }
            while (isActive) {
                val nowNanos = withFrameNanos { it }
                val elapsedMs = (nowNanos - startNanos) / 1_000_000L
                holdRingFraction = holdRingProgress(elapsedMs)
                if (elapsedMs >= SWIPE_HOLD_DURATION_MS) {
                    holdCommitted = true
                    holdRingFraction = 1f
                    haptics.play(Haptic.Expand)
                    scope.launch {
                        iconPopScale.snapTo(1.28f)
                        iconPopScale.animateTo(
                            targetValue = 1f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessMedium,
                            ),
                        )
                    }
                    currentOnSwipeHoldPlaylist?.invoke()
                    scope.launch {
                        animOffsetPx.animateTo(
                            targetValue = 0f,
                            animationSpec = spring(dampingRatio = 0.78f, stiffness = 420f),
                        )
                    }
                    break
                }
            }
        } else {
            holdRingFraction = 0f
        }
    }

    val visualOffset = animOffsetPx.value
    val activeDirection = if (visualOffset >= 0f) SongSwipeDirection.START_TO_END else SongSwipeDirection.END_TO_START
    val activeAction = resolveForDirection(activeDirection)

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .onSizeChanged { boxWidth = it.width.toFloat() }
            .pointerInput(rightAction, leftAction, legacyPlayNext, onSwipeAction != null, onSwipeToQueue != null, onSwipeHoldPlaylist != null) {
                detectSidewaysDragGestures(
                    onDragStart = {
                        rawDragPx = animOffsetPx.value
                        isDragging = true
                        armed = false
                        holdCommitted = false
                        holdRingFraction = 0f
                    },
                    onHorizontalDrag = { change, dragAmount ->
                        if (!holdCommitted) {
                            change.consume()
                            rawDragPx += dragAmount
                            val dir = if (rawDragPx >= 0f) SongSwipeDirection.START_TO_END else SongSwipeDirection.END_TO_START
                            val enabled = isDirectionEnabled(dir)
                            val visual = rubberBandSwipeOffset(rawDragPx, boxWidth, enabled = enabled)
                            scope.launch { animOffsetPx.snapTo(visual) }
                            val nextArmed = updateSwipeArmedState(armed, visual, boxWidth, enabled = enabled)
                            if (!armed && nextArmed) {
                                armed = true
                                haptics.play(Haptic.Tick)
                                scope.launch {
                                    iconPopScale.snapTo(1.24f)
                                    iconPopScale.animateTo(
                                        targetValue = 1f,
                                        animationSpec = spring(
                                            dampingRatio = Spring.DampingRatioMediumBouncy,
                                            stiffness = Spring.StiffnessMedium,
                                        ),
                                    )
                                }
                            } else if (armed && !nextArmed) {
                                armed = false
                                holdRingFraction = 0f
                            }
                        }
                    },
                    onDragEnd = {
                        val wasArmed = armed
                        val wasHoldCommitted = holdCommitted
                        val endDirection = if (rawDragPx >= 0f) SongSwipeDirection.START_TO_END else SongSwipeDirection.END_TO_START
                        isDragging = false
                        armed = false
                        rawDragPx = 0f
                        holdRingFraction = 0f
                        if (wasArmed && !wasHoldCommitted) {
                            val resolved = resolveForDirection(endDirection)
                            if (resolved != SongSwipeAction.DISABLED) {
                                haptics.play(Haptic.Select)
                                if (currentOnSwipeAction != null) {
                                    currentOnSwipeAction?.invoke(resolved)
                                } else {
                                    currentOnSwipeToQueue?.invoke()
                                }
                            }
                        }
                        scope.launch {
                            animOffsetPx.animateTo(
                                targetValue = 0f,
                                animationSpec = spring(dampingRatio = 0.78f, stiffness = 420f),
                            )
                            holdCommitted = false
                        }
                    },
                    onDragCancel = {
                        isDragging = false
                        armed = false
                        rawDragPx = 0f
                        holdRingFraction = 0f
                        scope.launch {
                            animOffsetPx.animateTo(
                                targetValue = 0f,
                                animationSpec = spring(dampingRatio = 0.78f, stiffness = 420f),
                            )
                            holdCommitted = false
                        }
                    },
                )
            },
    ) {
        if (abs(visualOffset) > 1f) {
            QueueSwipeBackground(
                offset = visualOffset,
                boxWidth = boxWidth,
                action = activeAction,
                armed = armed,
                holdCommitted = holdCommitted,
                holdRingFraction = holdRingFraction,
                iconPopScale = iconPopScale.value,
            )
        }
        Box(
            modifier = Modifier.graphicsLayer {
                translationX = visualOffset
            },
        ) {
            content()
        }
    }
}

/**
 * The strip a swiped song row uncovers, in the queue's own look (see
 * `QueueSwipeRow`): a faint wash of the action's colour across exactly the
 * uncovered width, with the action's icon alone at the row's edge. The hold
 * ring and the icon's pop on arming ride on that icon.
 */
@Composable
private fun BoxScope.QueueSwipeBackground(
    offset: Float,
    boxWidth: Float,
    action: SongSwipeAction,
    armed: Boolean,
    holdCommitted: Boolean,
    holdRingFraction: Float,
    iconPopScale: Float,
) {
    // A direction with no action of its own can still only add to a playlist, by holding.
    val tint = when {
        holdCommitted -> SwipeActionColors.AddToPlaylist
        action == SongSwipeAction.PLAY_NEXT -> SwipeActionColors.PlayNext
        action == SongSwipeAction.ADD_TO_QUEUE -> SwipeActionColors.AddToQueue
        else -> SwipeActionColors.AddToPlaylist
    }
    val armPx = (boxWidth * SWIPE_ARM_FRACTION).coerceAtLeast(1f)
    val progress = (abs(offset) / armPx).coerceIn(0f, 1f)
    val isStartToEnd = offset > 0f

    Box(
        modifier = Modifier
            .matchParentSize()
            .drawWithContent {
                if (offset > 0f) {
                    clipRect(right = offset) { this@drawWithContent.drawContent() }
                } else if (offset < 0f) {
                    clipRect(left = size.width + offset) { this@drawWithContent.drawContent() }
                }
            }
            .background(tint.copy(alpha = if (armed || holdCommitted) 0.28f else 0.22f))
            .padding(horizontal = 20.dp),
        contentAlignment = if (isStartToEnd) Alignment.CenterStart else Alignment.CenterEnd,
    ) {
        QueueSwipeIcon(
            action = action,
            // White over the action's colour, like the icons on the ⋮ menu.
            tint = Color.White,
            holdCommitted = holdCommitted,
            holdRingFraction = holdRingFraction,
            scale = iconPopScale,
            alpha = progress,
        )
    }
}

@Composable
private fun QueueSwipeIcon(
    action: SongSwipeAction,
    tint: Color,
    holdCommitted: Boolean,
    holdRingFraction: Float,
    scale: Float,
    alpha: Float,
) {
    val description = stringResource(
        when {
            holdCommitted -> Res.string.playlist_action
            action == SongSwipeAction.PLAY_NEXT -> Res.string.play_next
            action == SongSwipeAction.ADD_TO_QUEUE -> Res.string.queue
            else -> Res.string.playlist_action
        },
    )
    Box(
        modifier = Modifier
            .size(34.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                this.alpha = alpha
            },
        contentAlignment = Alignment.Center,
    ) {
        if (holdRingFraction > 0f && !holdCommitted) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokeWidth = 2.dp.toPx()
                drawArc(
                    color = tint.copy(alpha = 0.28f),
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    style = Stroke(width = strokeWidth),
                )
                drawArc(
                    color = tint,
                    startAngle = -90f,
                    sweepAngle = 360f * holdRingFraction,
                    useCenter = false,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                )
            }
        }
        val icons = LocalSwipeActionIcons.current
        Icon(
            imageVector = when {
                holdCommitted -> icons.addToPlaylist
                action == SongSwipeAction.PLAY_NEXT -> icons.playNext
                action == SongSwipeAction.ADD_TO_QUEUE -> icons.addToQueue
                else -> icons.addToPlaylist
            },
            contentDescription = description,
            tint = tint,
            modifier = Modifier.size(24.dp),
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SongRowContent(
    song: Song,
    onClick: () -> Unit,
    onLongPress: (() -> Unit)?,
    onMore: (() -> Unit)?,
    modifier: Modifier = Modifier,
    trackNumber: Int? = null,
    subtitleColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    downloadedTint: Color? = MaterialTheme.colorScheme.primary,
    isCurrent: Boolean = false,
    isPlaying: Boolean = false,
    activeTint: Color = MaterialTheme.colorScheme.primary,
    searchPlayingStyle: Boolean = false,
    lyricMatch: LyricMatch? = null,
    selected: Boolean = false,
    showSourceQuality: Boolean = false,
    trailing: (@Composable () -> Unit)? = null,
    /** Shown greyed out: not playable right now. */
    dimmed: Boolean = false,
) {
    val titleColor by animateColorAsState(
        targetValue = if (isCurrent && !searchPlayingStyle) activeTint else MaterialTheme.colorScheme.onBackground,
        label = "song row title",
    )
    val activeBackground by animateColorAsState(
        targetValue = if ((isCurrent && !searchPlayingStyle) || selected) activeTint.copy(alpha = 0.14f) else Color.Transparent,
        label = "song row background",
    )
    // A Spotify track still being matched to a YouTube Music song, or one that
    // has no match: shown, but not something a tap or a menu can act on.
    val matching = song.isMatchPending
    val unavailable = song.isMatchMissing
    val targetDimAlpha = if (dimmed) 0.38f else if (unavailable) 0.45f else 1f
    val dimAlpha by animateFloatAsState(
        targetValue = targetDimAlpha,
        animationSpec = tween(durationMillis = 400, easing = FastOutSlowInEasing),
        label = "songRowDim",
    )
    Row(
        modifier = modifier
            .fillMaxWidth()
            .alpha(dimAlpha)
            .background(activeBackground)
            .longPressMenuClickable(
                onClick = onClick,
                onLongClick = onLongPress,
                liftPadding = PaddingValues(horizontal = PAGE_GUTTER),
            )
            .contextClick(onMore ?: onLongPress)
            .padding(horizontal = PAGE_GUTTER, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (trackNumber != null) {
            // Centred between the screen edge and the title (see
            // [TRACK_NUMBER_WIDTH]). Same height as the artwork, so rows stay
            // level.
            Box(
                Modifier.width(TRACK_NUMBER_WIDTH).height(52.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (searchPlayingStyle && isCurrent && isPlaying) {
                    SearchPlayingBars()
                } else if (isCurrent) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.GraphicEq else Icons.Rounded.PlayArrow,
                        contentDescription = stringResource(Res.string.now_playing),
                        tint = activeTint,
                        modifier = Modifier.size(22.dp),
                    )
                } else {
                    Text(
                        text = "$trackNumber",
                        style = MaterialTheme.typography.bodyLarge,
                        color = subtitleColor,
                        maxLines = 1,
                    )
                }
            }
        } else {
            Box(Modifier.trackArtSize(52.dp, song.isVideo)) {
                AsyncImage(
                    model = com.music.bitchord.ui.player.rememberRemoteArtworkUrl(song)?.artworkAt(ROW_ART_PX),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .matchParentSize()
                        .clip(RoundedCornerShape(8.dp))
                        .thumbnailBorder(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                )
                if (searchPlayingStyle && isCurrent && isPlaying) {
                    SearchPlayingBars(Modifier.align(Alignment.Center))
                }
            }
        }
        // A number is followed by the page gutter again, so the gap from the
        // screen edge to the number and from the number to the title match,
        // whatever its digit count.
        Spacer(Modifier.width(if (trackNumber == null) 14.dp else PAGE_GUTTER))
        Column(Modifier.weight(1f)) {
            ExplicitSongTitle(
                song = song,
                style = MaterialTheme.typography.titleMedium,
                color = titleColor,
            )
            Spacer(Modifier.height(2.dp))
            val subtitle = listOfNotNull(
                song.artist.takeIf { it.isNotBlank() },
                song.downloadFormat,
            ).joinToString(" · ")
            val quality = if (showSourceQuality) song.sourceQualityBadge() else null
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (quality != null) {
                    SourceQualityBadge(
                        quality = quality,
                        color = subtitleColor,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                Text(
                    text = if (quality != null && subtitle.isNotEmpty()) " · $subtitle" else subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = subtitleColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (lyricMatch != null) {
                Spacer(Modifier.height(2.dp))
                LyricMatchLine(lyricMatch, color = subtitleColor, accent = activeTint)
            }
        }
        if (downloadedTint != null) {
            DownloadedBadge(song.videoId, downloadedTint)
        }
        if (selected) {
            Spacer(Modifier.width(8.dp))
            Icon(
                Icons.Rounded.CheckCircle,
                contentDescription = stringResource(Res.string.selected),
                tint = activeTint,
                modifier = Modifier.size(20.dp),
            )
        }
        if (isCurrent && trackNumber == null && !searchPlayingStyle) {
            Spacer(Modifier.width(8.dp))
            Icon(
                imageVector = if (isPlaying) Icons.Rounded.GraphicEq else Icons.Rounded.PlayArrow,
                contentDescription = stringResource(Res.string.now_playing),
                tint = activeTint,
                modifier = Modifier.size(20.dp),
            )
        }
        if (matching) {
            Spacer(Modifier.width(8.dp))
            CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                strokeWidth = 2.dp,
                color = subtitleColor,
            )
        } else {
            song.durationText?.let {
                Spacer(Modifier.width(8.dp))
                Text(
                    text = it,
                    style = MaterialTheme.typography.labelMedium,
                    color = subtitleColor,
                )
            }
        }
        if (trailing != null && !matching && !unavailable) {
            Spacer(Modifier.width(4.dp))
            trailing()
        }
        // Same sheet the long-press opens, for anyone who doesn't think to hold.
        if (onMore != null && !matching && !unavailable) {
            RowMoreButton(onClick = onMore, tint = subtitleColor)
        }
    }
}

/**
 * The ⋮ at the end of a row. Its circle is a touch target nobody sees, so it
 * hangs [ROW_MORE_OUTSET] into the page gutter: the dots end at the row's
 * content edge, mirroring the artwork on the left, rather than a whole
 * button's width short of it — and the row's text gets that width back.
 */
@Composable
fun RowMoreButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    iconSize: Dp = 20.dp,
    hangOutset: Dp = ROW_MORE_OUTSET,
) {
    val press = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .leftOutOfHeldPicture()
            .then(if (hangOutset > 0.dp) Modifier.hangIntoGutter(hangOutset) else Modifier)
            .touchTarget(36.dp) { clickable(interactionSource = press, indication = null, onClick = onClick) }
            .menuAnchor()
            .clip(CircleShape)
            .indication(press, LocalIndication.current),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            Icons.Rounded.MoreVert,
            contentDescription = stringResource(Res.string.more),
            tint = tint,
            modifier = Modifier.size(iconSize),
        )
    }
}

/** How far a row's [RowMoreButton] reaches past the content edge into the gutter. */
val ROW_MORE_OUTSET = 14.dp

/**
 * Lays a trailing control out [outset] narrower than it draws, so it overhangs
 * its row's end edge by that much: for buttons whose glyph is far smaller than
 * their touch target, which would otherwise sit visibly inset from the edge.
 */
fun Modifier.hangIntoGutter(outset: Dp): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    val width = (placeable.width - outset.roundToPx()).coerceAtLeast(0)
    layout(width, placeable.height) { placeable.place(0, 0) }
}


/**
 * The gap a decorative loop leaves after each of its frames before asking for
 * the next: 25ms lands the next frame on the vsync a thirtieth of a second on,
 * at 60, 90 and 120Hz alike.
 *
 * Every frame of anything inside the page is a frame of the whole page — the
 * glass bars sample it live, so they record it again and re-run their blur —
 * and asked for on every vsync, a 14dp glyph alone kept a 120Hz phone
 * redrawing the screen without pause until it ran hot and throttled. Nothing
 * that only decorates needs more than thirty.
 */
const val MOTION_FRAME_GAP_MS = 25L

/**
 * Whether the playing bars may move. Off while the row they sit in isn't
 * really being looked at — Now Playing pulled up over the page, the app in
 * the background, or the page on its way out — when they would go on
 * redrawing a page nobody can see. They hold where they are and carry on
 * from there when the page is back.
 */
val LocalPlayingBarsMotion = compositionLocalOf { true }

/** Each bar's lowest point; all three peak at full height. */
private val PLAYING_BAR_MINIMUMS = floatArrayOf(0.38f, 0.78f, 0.52f)

/**
 * Bar [index]'s height at [ms]: up from [minimum] to full and back down over
 * its own period, then the same again in reverse, so the three drift in and
 * out of step rather than marching.
 */
private fun playingBarHeight(index: Int, minimum: Float, ms: Long): Float {
    val duration = 520 + index * 130
    val peak = 260 + index * 50
    var t = (ms % (2L * duration)).toInt()
    if (t > duration) t = 2 * duration - t
    return if (t <= peak) {
        minimum + (1f - minimum) * t / peak
    } else {
        1f - (1f - minimum) * (t - peak) / (duration - peak)
    }
}

@Composable
fun SearchPlayingBars(modifier: Modifier = Modifier) {
    // Time in motion rather than an animation per bar: read only in the draw
    // below, so a frame of it redraws this canvas and never recomposes or
    // re-lays out the row it sits in.
    val elapsedNanos = remember { mutableLongStateOf(0L) }
    val running = LocalPlayingBarsMotion.current
    LaunchedEffect(running) {
        if (!running) return@LaunchedEffect
        var last = Long.MIN_VALUE
        while (true) {
            withFrameNanos { now ->
                if (last != Long.MIN_VALUE) elapsedNanos.longValue += now - last
                last = now
            }
            delay(MOTION_FRAME_GAP_MS)
        }
    }
    // The plate is a fixed square so only the bars move, never the box around them.
    Box(
        modifier = modifier
            .size(24.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(Color.Black.copy(alpha = 0.52f)),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(width = 13.dp, height = 14.dp)) {
            val barWidth = 3.dp.toPx()
            val step = barWidth + 2.dp.toPx()
            val corner = CornerRadius(minOf(2.dp.toPx(), barWidth / 2f))
            val ms = elapsedNanos.longValue / 1_000_000L
            PLAYING_BAR_MINIMUMS.forEachIndexed { index, minimum ->
                val height = size.height * playingBarHeight(index, minimum, ms)
                drawRoundRect(
                    color = Color.White,
                    topLeft = Offset(index * step, size.height - height),
                    size = Size(barWidth, height),
                    cornerRadius = corner,
                )
            }
        }
    }
}

/**
 * The mark on a row whose track is already on disk.
 *
 * Sized under the row's "more" glyph on purpose: this is a statement about the
 * track, not something to press, and a status mark that matches an affordance
 * in weight invites a tap that does nothing.
 *
 * Reads the downloads the app keeps in memory ([AppUiHost.downloadedIds]) rather than touching the filesystem — a list cannot
 * afford a file check per row, and the map is kept honest by the disk check
 * every real read of a download goes through. The cost of that trade is a row
 * that can claim a file a file manager has since deleted, until something asks
 * for it and the record is pruned.
 */
@Composable
fun DownloadedBadge(videoId: String, tint: Color, modifier: Modifier = Modifier) {
    if (videoId !in AppUi.host.downloadedIds()) return
    Spacer(Modifier.width(8.dp))
    Icon(
        Icons.Rounded.DownloadDone,
        contentDescription = stringResource(Res.string.downloaded),
        tint = tint,
        modifier = modifier.size(16.dp),
    )
}

/**
 * Pull-to-refresh for the tab feeds, with the usual circular puck suppressed.
 *
 * The feeds sit under a frosted bar that already occupies the top 96dp, so a
 * puck drawn here would be blurred out by the glass it lands behind. The bar
 * draws its own puck instead, sliding out from under its bottom edge — which
 * is why [state] is hoisted: the bar lives beside this content, not inside it,
 * and has to follow the same drag.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PullToRefresh(
    refreshing: Boolean,
    onRefresh: () -> Unit,
    state: PullToRefreshState,
    modifier: Modifier = Modifier,
    /** The page itself stretches a little under the pull, and eases back once let go. */
    stretch: Boolean = false,
    content: @Composable () -> Unit,
) {
    if (!LocalPullToRefreshEnabled.current) {
        Box(modifier.fillMaxSize()) { content() }
        return
    }
    PullToRefreshBox(
        isRefreshing = refreshing,
        onRefresh = onRefresh,
        state = state,
        modifier = modifier.fillMaxSize(),
        indicator = {},
    ) {
        if (stretch) {
            // The list's own overscroll would stretch the page a second time under
            // a pull that is already stretching it: none while pulled.
            val pulled by remember(state) { derivedStateOf { state.distanceFraction > 0f } }
            val overscroll = androidx.compose.foundation.LocalOverscrollFactory.current
            // The page stretches down from its top under the pull and eases back once
            // let go, refresh or not: it never slides past the top and comes back.
            // Material holds its pull at the threshold for the whole refresh and only
            // lets it go after, so from the moment the refresh starts until the pull
            // is gone again the page follows this instead of the pull.
            val release = remember { Animatable(0f) }
            var released by remember { mutableStateOf(false) }
            LaunchedEffect(refreshing) {
                if (!refreshing) return@LaunchedEffect
                released = true
                release.snapTo(state.distanceFraction.coerceIn(0f, 1f))
                release.animateTo(0f, spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow))
            }
            LaunchedEffect(state, refreshing) {
                if (refreshing) return@LaunchedEffect
                androidx.compose.runtime.snapshotFlow { state.distanceFraction }.collect { if (it == 0f) released = false }
            }
            Box(
                Modifier.graphicsLayer {
                    val f = if (released) release.value else state.distanceFraction.coerceIn(0f, 1f)
                    scaleY = 1f + f * PULL_STRETCH
                    transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 0f)
                },
            ) {
                CompositionLocalProvider(
                    androidx.compose.foundation.LocalOverscrollFactory provides if (pulled || refreshing) null else overscroll,
                    content = content,
                )
            }
        } else {
            content()
        }
    }
}

/** How much a [PullToRefresh] page with `stretch` grows at the refresh threshold, as a fraction of its height. */
private const val PULL_STRETCH = 0.05f

/**
 * The prompt atop Home while signed out: a card in the welcome pages' living
 * mesh, so the one thing Home asks of a signed-out listener looks like an
 * invitation from the app rather than a settings row that wandered in.
 *
 * Drawn white-on-colour in either theme, like Replay and the welcome — the
 * mesh is the card, and white type is what sits on colour.
 */
@Composable
fun SignInBanner(
    onSignIn: () -> Unit,
    modifier: Modifier = Modifier,
    /**
     * Whether the mesh may move. Off, it finishes the fade it is in and rests:
     * a blurred layer re-drawn every frame is not something to leave running
     * under a scroll, or under the player where nobody sees it.
     */
    motion: Boolean = true,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.98f else 1f, spring(stiffness = 900f), label = "signInScale")
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = PAGE_GUTTER, vertical = 8.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(22.dp))
            .clickable(interactionSource = interaction, indication = null, onClick = onSignIn),
    ) {
        // A card is a few hundred dp the reader is looking straight at, which
        // is the case the mesh lets keep moving — see its `continuous` note.
        MeshGradientBackground(
            palette = cyclingMeshPalette(WelcomeMeshPalettes, running = motion),
            modifier = Modifier.matchParentSize(),
            continuous = true,
            paused = !motion,
            driftMillis = 6_000,
            blurRadius = 36.dp,
            colorFadeMillis = MESH_CYCLE_MILLIS,
        )
        Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 18.dp)) {
            Text(
                text = stringResource(Res.string.sign_in_youtube_music),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.W800,
                color = Color.White,
            )
            Spacer(Modifier.height(16.dp))
            Row(
                Modifier
                    .clip(CircleShape)
                    .background(Color.White)
                    .padding(start = 16.dp, end = 20.dp, top = 10.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Image(
                    painter = painterResource(Res.drawable.ic_google_g),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(Res.string.sign_in_with_google),
                    style = MaterialTheme.typography.titleMedium,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.W700,
                    color = Color.Black,
                )
            }
        }
    }
}

@Composable
fun MessageState(
    message: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    secondaryActionLabel: String? = null,
    onSecondaryAction: (() -> Unit)? = null,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = PAGE_GUTTER + 6.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (actionLabel != null && onAction != null) {
                Button(onClick = onAction) { Text(actionLabel) }
            }
            if (secondaryActionLabel != null && onSecondaryAction != null) {
                OutlinedButton(onClick = onSecondaryAction) { Text(secondaryActionLabel) }
            }
        }
    }
}

/**
 * The narrow, pill-shaped text field this app uses instead of Material's
 * `OutlinedTextField` — the same box the alerts and the search bar are built
 * from.
 *
 * Flat `surfaceVariant`, an 11dp radius, no outline and no floating label. A
 * stock `OutlinedTextField` dropped onto one of these pages reads as a widget
 * borrowed from another app: it is the only thing on the screen wearing a
 * border, and its label reserves a band of empty space above every row it sits
 * in whether or not there is a label to put there.
 */
@Composable
fun PillTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isPassword: Boolean = false,
    /**
     * What the box is filled with.
     *
     * The default is the fill the alerts want, since their frosted card is
     * `surface` and this sits on top of it. A field dropped into a settings
     * card has to be told otherwise: those cards are *already* `surfaceVariant`
     * (see `SettingsGroup`), and a field the colour of the card it is in is a
     * field nobody can see.
     */
    container: Color = MaterialTheme.colorScheme.surfaceVariant,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(40.dp)
            .background(container, RoundedCornerShape(11.dp))
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        if (value.isEmpty()) {
            Text(
                text = placeholder,
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            enabled = enabled,
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyMedium.copy(
                fontSize = 15.sp,
                color = MaterialTheme.colorScheme.onBackground,
            ),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            visualTransformation = if (isPassword) PasswordVisualTransformation() else VisualTransformation.None,
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** Four tiles of artwork in a 2x2 grid, as many as the box it fills can hold. */
@Composable
fun ArtworkGrid(
    tiles: List<String>,
    modifier: Modifier = Modifier,
    artPx: Int = com.music.bitchord.data.model.CARD_ART_PX / 2,
) {
    Column(modifier) {
        for (row in 0..1) {
            Row(Modifier.weight(1f)) {
                for (col in 0..1) {
                    val index = row * 2 + col
                    val tile = tiles.getOrNull(index) ?: tiles.firstOrNull()
                    if (tile != null) {
                        AsyncImage(
                            model = tile.artworkAt(artPx),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                        )
                    }
                }
            }
        }
    }
}
