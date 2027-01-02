package com.music.bitchord.ui.player

import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.offset
import androidx.compose.ui.unit.constrain
import androidx.compose.ui.unit.Constraints
import com.music.bitchord.ui.graphics.FADE_CURVE_STOPS
import com.music.bitchord.ui.graphics.smootherStep
import com.music.bitchord.playback.PlaybackPosition
import com.music.bitchord.sharedui.resources.*

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.Animatable
import kotlinx.coroutines.launch
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.ui.draw.blur
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import com.music.bitchord.ui.utils.detectSidewaysDragGestures
import androidx.compose.foundation.gestures.verticalDrag
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.draw.alpha
import kotlinx.coroutines.delay
import androidx.compose.ui.input.pointer.PointerInputChange
import kotlin.math.abs
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.Snapshot
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.stringArrayResource
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.zIndex
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.util.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.compose.AsyncImagePainter
import com.music.bitchord.ui.components.ExplicitBadge
import com.music.bitchord.ui.components.VideoThumbnails
import com.music.bitchord.ui.components.menuAnchor
import com.music.bitchord.ui.theme.HideStatusBar
import com.music.bitchord.ui.theme.rememberScreenOrientation
import com.music.bitchord.ui.theme.StatusBarIcons
import com.music.bitchord.ui.theme.stableStatusBarInsets
import com.music.bitchord.ui.theme.rememberArtworkTopBandLuminance
import com.music.bitchord.ui.theme.topBandScrimAlpha
import com.music.bitchord.ui.LyricsProviderState
import com.music.bitchord.ui.haptics.Haptic
import com.music.bitchord.ui.haptics.rememberHaptics
import com.music.bitchord.ui.icons.BitChordIcons
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.data.canvas.CanvasArtwork
import com.music.bitchord.data.canvas.CanvasSource
import com.music.bitchord.data.lyrics.LyricLine
import com.music.bitchord.data.lyrics.LyricsSource
import com.music.bitchord.data.settings.LastPlayerScreen
import com.music.bitchord.data.settings.PlayerTheme
import com.music.bitchord.data.model.LikeStatus
import com.music.bitchord.data.model.PlaybackSourceType
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.model.QueueEntryIdentity
import com.music.bitchord.playback.BACK_RESTARTS_AFTER_MS
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.ExperimentalHazeApi
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.materials.ExperimentalHazeMaterialsApi
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToInt


/** Long enough for the post-upgrade rollback cue to be noticed without lingering. */
private const val REVERT_CUE_MS = 2_600L

/**
 * The spread [NowPlayingScreen] settled on the last time it was laid out.
 *
 * It follows from the window, so it is very nearly the same answer on every open
 * — and the player is torn down with its sheet, so without this the first frame
 * of each open would show the unspread gaps and then step to the real ones. Only
 * a head start: the frame after re-derives it either way. A plain var because
 * that is all it is, a cache of a measurement, not state anything observes.
 */
private var lastControlSpread: Dp = 0.dp

/**
 * Whether the full-bleed banner had settled the last time the player was open
 * — the same kind of head start as [lastControlSpread], for the same reason:
 * the player is torn down with its sheet, and without this every open would
 * start on the card and then grow it out into the banner it was a moment ago.
 */
private var lastHeroSettled = false

/** Draws as usual, and keeps what it drew in [layer] for a still taken later. */
private fun Modifier.recordBackdrop(layer: GraphicsLayer): Modifier = drawWithContent {
    layer.record { this@drawWithContent.drawContent() }
    drawLayer(layer)
}

/**
 * Apple Music's Now Playing, closely: artwork that shrinks when paused, a
 * hairline scrubber with elapsed / remaining either side, oversized transport
 * glyphs, a volume capsule flanked by speaker icons, and lyrics / AirPlay /
 * queue along the bottom.
 */
internal fun autoMixStaticSleeveShare(fullBleed: Boolean, settledShare: Float, revealing: Boolean): Float =
    if (!revealing) settledShare else if (fullBleed) 1f else 0f

@Composable
@OptIn(ExperimentalHazeApi::class, ExperimentalHazeMaterialsApi::class)
fun NowPlayingScreen(
    song: Song,
    /** Who selected this track in the active Listen Together session. */
    playedBy: String? = null,
    /**
     * The song [song] was converted from with "Convert to video", while that
     * converted video plays. Its sleeve stays the backdrop; only a video played
     * as a video from the start tints the backdrop with its own colours.
     */
    convertedFromAudio: Song? = null,
    isPlaying: Boolean,
    isLoading: Boolean,
    /**
     * The playhead, read only where it is drawn — never here. Passed as the
     * object rather than its value because a value read at this level is a
     * read in this function's own scope, and it ticks twice a second: the whole
     * player recomposed with it. See [PlaybackPosition].
     */
    position: PlaybackPosition,
    durationMs: Long,
    /** A version switch (video vs audio-only), triggered from the player's
     * menu, is fetching and measuring the target cut. */
    audioVersionSwitching: Boolean,
    /** The player has just swapped this item to a higher-quality source. */
    qualityUpgraded: Boolean,
    queue: List<Song>,
    queueIndex: Int,
    hasPrevious: Boolean,
    hasNext: Boolean,
    repeatMode: Int,
    shuffleEnabled: Boolean,
    autoplayEnabled: Boolean,
    signedIn: Boolean,
    /** True where a guest's like is kept on the device, so the star shows without an account. */
    localLikes: Boolean = false,
    accountName: String?,
    likeStatus: LikeStatus,
    onToggleLike: () -> Unit,
    /** A hold on the star: save the song to a playlist, in the app's playlist sheet. */
    onHoldLike: (() -> Unit)? = null,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    /** Whether back would restart this track rather than step to the last one, read live. */
    previousRestarts: () -> Boolean,
    /** The controller's current item, read at release so an auto-advance can't make one swipe two skips. */
    currentPlaybackSong: () -> Song?,
    /**
     * A control the host has taken away was reached for anyway.
     *
     * The buttons are gone while a party is locked, but a swipe has no button
     * to remove — so the gesture answers instead of silently doing nothing.
     */
    onBlockedControl: () -> Unit,
    onSeek: (Long) -> Unit,
    /**
     * Seek to a fraction of the track, for the scrubber.
     *
     * Separate from [onSeek] because the scrubber is the one caller that knows
     * *where along the bar* it wants to go rather than a time. Converting that
     * here would use this screen's cached duration, which lags a track change by
     * however long the session takes to report the new one — long enough to drop
     * the handle on a bar still scaled to the previous song and seek to the
     * wrong fraction of the current one. The conversion belongs wherever the
     * freshest duration is.
     */
    onSeekFraction: (Float) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleAutoplay: () -> Unit,
    queueAutoMixControl: (@Composable (Modifier) -> Unit)? = null,
    onJumpTo: (Int) -> Unit,
    onRemoveFromQueue: (Int) -> Unit,
    onMoveInQueue: (Int, Int) -> Unit,
    /**
     * A queue row started or stopped being dragged.
     *
     * Lets the caller tell a jam's party sync that a reorder is in progress, so
     * it can hold its publish until the row is dropped instead of sending one
     * for every neighbour the drag crosses. See [PartySync.beginQueueDrag].
     */
    onQueueDragActiveChange: (Boolean) -> Unit = {},
    onClearQueue: () -> Unit,
    /** Long-press on a queue row. */
    onQueueSongMenu: (Int, Song) -> Unit = { _, _ -> },
    /** Swipe a row into Next in queue; null leaves swipes remove-only. */
    onQueueSwipeToQueue: (suspend (Int, Song) -> Boolean)? = null,
    /** The "Removed · Undo" notice, drawn at the foot of the queue. */
    queueUndoNotice: @Composable (HazeState) -> Unit = {},
    onQueueBulkAction: suspend (List<Song>, QueueBulkAction) -> Boolean = { _, _ -> false },
    onQueueRemoveEntries: suspend (List<QueueEntryIdentity>) -> Unit = {},
    /** Null hides the sections' Add all to playlist buttons. */
    onQueueAddAllToPlaylist: ((List<Song>) -> Unit)? = null,
    onOpenMenu: () -> Unit,
    onOpenAlbum: (String) -> Unit,
    /**
     * Opens an artist's page. [browseId] is null for anyone but the lead credit:
     * a track carries a channel id for its main artist and nothing for the rest,
     * so the host resolves those by [name].
     */
    onOpenArtist: (browseId: String?, name: String) -> Unit,
    /** Return to the queue-level page named by the caption above the player. */
    onOpenPlaybackSource: () -> Unit,
    /**
     * Open Listen Together, from the party half of the output capsule.
     *
     * The player does not decide whether it has to get out of the way first:
     * the settings page it opens is drawn under the player sheet, and closing
     * the sheet is the caller's business.
     */
    onListenTogether: () -> Unit,
    lyrics: List<LyricLine>?,
    lyricsSource: LyricsSource?,
    lyricsProviderStates: Map<LyricsSource, LyricsProviderState>,
    onSelectLyricsProvider: (LyricsSource) -> Unit,
    lyricsUnavailable: Boolean,
    lyricsOffsetOpen: Boolean,
    onDismissLyricsOffset: () -> Unit,
    /** The width of the window the player is in — see [fullBleedArtworkAvailable]. */
    windowWidth: Dp,
    /**
     * The window's height, alongside [windowWidth] — needed for exactly one
     * thing: telling a portrait window apart from a landscape one, in
     * [landscapePlayerAvailable]. Width alone can't; a big tablet's portrait
     * width comfortably clears a phone's landscape width.
     */
    windowHeight: Dp,
    /**
     * Whether the host's ⋯ menu is up over the player. Like the player's own
     * drawers it pauses a canvas — see [overlayOpen]. Asked rather than
     * passed: as a value, every open and close of the menu re-ran all of this
     * screen, on the very frame the menu starts to grow.
     */
    menuOpen: () -> Boolean = { false },
    /**
     * Whether a full-screen Spotify Canvas is the player's picture. It keeps
     * playing under the host's ⋯ menu, so that menu blurs the player live
     * rather than a still of it.
     */
    onLiveCanvasChanged: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val haptics = rememberHaptics()

    // Remote tracks whose art lives inside the file resolve it here, once —
    // every surface below reads the same value rather than each triggering
    // its own extraction.
    val remoteArt = rememberRemoteArtworkUrl(song)
    // This is produced by the palette's existing 128 px decode and cache. It
    // samples the upper band rather than the whole sleeve because that is what
    // lies beneath the status bar when the player expands to full bleed.
    val artTopLuminance = rememberArtworkTopBandLuminance(remoteArt, ART_PX)
    val artworkStatusScrimAlpha = topBandScrimAlpha(artTopLuminance)

    // Media-player convention: the player always owns light status icons. The
    // top treatment below, rather than a window-flag flip per cover, provides
    // their contrast and stays visually stable through artwork transitions.
    StatusBarIcons(dark = false)
    // Composed only while the player is, so closing it brings the bar back.
    // The layout below reads [stableStatusBarInsets] and keeps its place.
    val hideStatusBar by PlayerSettings.hideStatusBar.collectAsStateWithLifecycle()
    HideStatusBar(hideStatusBar)

    // Kept local to the player: a modal player is not in the page's Haze
    // source tree, so it needs its own source for the same frosted material as
    // the bottom navigation pill.
    val playerHaze = remember { HazeState() }
    // The player's own popups up — the badge's card. See [PlayerPopups.open].
    val popupsOpen = remember { mutableIntStateOf(0) }
    // The queue list is the source the selection bar and undo notice frost.
    val queueHaze = remember { HazeState() }
    var showAudioPipeline by remember { mutableStateOf(false) }
    var showCast by remember { mutableStateOf(false) }
    var showAudioOutput by remember { mutableStateOf(false) }
    var showVideoQuality by remember { mutableStateOf(false) }
    var showLyricsProviders by remember { mutableStateOf(false) }
    var showListenTogetherMembers by remember { mutableStateOf(false) }
    // Gated on the Bluetooth permission the first time — see [rememberOutputPicker].
    val openAudioOutput = rememberOutputPicker {
        showListenTogetherMembers = false
        showAudioOutput = true
    }
    // Listening in a party whose host has taken the controls: the transport
    // keeps only play/pause, which from here moves this device alone.
    val controlsLocked = rememberControlsLocked()
    // Who's actually in the party is worth a look before the settings page —
    // see [ConnectSheet]. Only meaningful once there is a party
    // to show, so the pill and the caption fall back to [onListenTogether]
    // itself (create/join) when there isn't one.
    val openListenTogetherMembers: () -> Unit = { showListenTogetherMembers = true }

    val syncedLyricsEnabled by PlayerSettings.syncedLyrics.collectAsStateWithLifecycle()
    val lyricAboveScrubber by PlayerSettings.lyricAboveScrubber.collectAsStateWithLifecycle()
    // The one-line strip over the scrubber: synced lyrics on, and the strip itself not switched off.
    val lyricStripEnabled = syncedLyricsEnabled && lyricAboveScrubber
    val lyricsOffsetMs by PlayerSettings.lyricsOffsetMs.collectAsStateWithLifecycle()
    // A lambda, not a value: read by the lyric strip and panel in scopes of
    // their own, so a tick recomposes them and not the player around them.
    val lyricsPlayhead = rememberLyricPlayhead(position)
    val seekToLyric: (Long) -> Unit = { lineTimeMs ->
        onSeek(adjustedLyricsSeekTarget(lineTimeMs, lyricsOffsetMs))
    }
    val hideVolumeBar by PlayerSettings.hideVolumeBar.collectAsStateWithLifecycle()
    val disableBlendEffects by PlayerSettings.disableBlendEffects.collectAsStateWithLifecycle()
    val modernPlayerStyle by PlayerSettings.modernPlayerStyle.collectAsStateWithLifecycle()
    // The lyric slot above the scrubber: the tallest line it holds — titleMedium's
    // own line box — and the 4dp each of them is padded by above and below.
    val lyricSlotHeight = with(density) {
        MaterialTheme.typography.titleMedium.lineHeight.takeIf { it.isSpecified }?.toDp() ?: 24.dp
    } + 8.dp
    val hideSongStatus by PlayerSettings.hideSongStatus.collectAsStateWithLifecycle()

    // Animated cover art: the looping video some labels publish alongside a
    // release, laid over the sleeve. A miss is the normal answer — see
    // CanvasRepository, which is also where the "is this actually the right
    // track" check lives.
    val spotifyCanvasAutoHide by PlayerSettings.spotifyCanvasAutoHide.collectAsStateWithLifecycle()
    val fullBleedArt by PlayerSettings.fullBleedArtwork.collectAsStateWithLifecycle()
    val fullCanvasWindow = playerFillsWindow(windowWidth)
    val mixing by PlayerSettings.smartMixInProgress.collectAsStateWithLifecycle()
    AutoMixRevealClockEffect()
    val coverEntry = remember(song.videoId, song.queueEntryId, queue, queueIndex) {
        coverOccurrence(song, queue, queueIndex)
    }
    val videoMode = showsMusicVideo(song)
    var userCoverCrop by remember(song.videoId) { mutableStateOf<Boolean?>(null) }
    val squareVideo = videoMode && (userCoverCrop ?: VideoThumbnails.square)
    val sessionCanvas = rememberCanvasArtwork(song)?.takeUnless { videoMode }
        ?.nowPlayingRendition(fullCanvasWindow)
    val sideways = landscapePlayerAvailable(windowWidth, windowHeight)
    val artworkGate = autoMixArtworkGate()
    val canvasPair = rememberAutoMixCanvasPair(coverEntry, queue, isPlaying, sideways, fullCanvasWindow, fullBleedArt, artworkGate)
    val pair = canvasPair.visual?.takeIf { artworkGate.allows(it.generation) && it.contains(coverEntry) }
    val promotedCanvas = canvasPair.promoted?.takeIf { it.incoming == coverEntry && !videoMode }
    val retiringCanvas = pair?.retiringClip?.takeIf { pair.started }
    val canvasRetire = remember { Animatable(0f) }
    LaunchedEffect(retiringCanvas?.url) {
        canvasRetire.snapTo(0f)
        if (retiringCanvas != null) {
            canvasRetire.animateTo(1f, tween(700, easing = FastOutSlowInEasing))
        }
    }
    val canvasRetired by remember { derivedStateOf { canvasRetire.value >= 1f } }
    val canvasRetiring = retiringCanvas != null && !canvasRetired
    val retiringCanvasAlpha: () -> Float = { 1f - canvasRetire.value }
    val canvas = if (pair?.started == true) {
        pair.pinnedClip ?: retiringCanvas.takeIf { canvasRetiring }
    } else promotedCanvas?.incomingClip ?: sessionCanvas
    val staticCanvasMix = pair?.started == true && !pair.liveOutgoing
    val freezeOutgoingCanvas = pair?.liveOutgoing == true && pair.freezeOutgoing
    val incomingFullWindow = !sideways && fullCanvasWindow && pair?.incomingClip?.source == CanvasSource.SPOTIFY
    var videoRendered by remember(song.videoId) { mutableStateOf(false) }
    val videoAspectState = PlayerPlatform.host.musicVideoAspect.collectAsStateWithLifecycle()
    val screenOrientation = rememberScreenOrientation()
    var fullscreenRequested by remember { mutableStateOf(false) }
    LaunchedEffect(sideways) { if (!sideways) fullscreenRequested = false }
    val exitFullscreen = {
        fullscreenRequested = false
        screenOrientation.portrait()
    }
    // Every clip's known shape, by url, standby clips included: a clip warmed in
    // standby (or remounted on a skip back) has already had its one size report
    // by the time it becomes the current clip, and won't send another.
    val knownClipAspects = remember { mutableMapOf<String, Float>() }
    var canvasAspect by remember(canvas?.url) {
        mutableFloatStateOf(
            promotedCanvas?.incomingAspect ?: canvas?.url?.let { knownClipAspects[it] } ?: 0f,
        )
    }
    // Only the current clip writes the current clip's state. The outgoing clip
    // zeroes its aspect and cover as it unmounts — after the skip, when its
    // callbacks already point at the new track's state — which wiped the new
    // clip's scrim on a skip back.
    val reportClipAspect: (String, Boolean, Float) -> Unit = { url, standby, aspect ->
        if (aspect > 0f) knownClipAspects[url] = aspect
        if (!standby && url == canvas?.url) canvasAspect = aspect
    }
    val canvasRenderedState = remember(canvas?.url) { mutableStateOf(false) }
    var canvasRendered by canvasRenderedState
    RememberDisplayedAutoMixCanvas(canvasPair, coverEntry, canvas, canvasRendered)
    var canvasFrame by remember(canvas?.url) { mutableStateOf<ImageBitmap?>(null) }
    // A video converted from the song keeps the song's sleeve as its backdrop.
    val originalSleeve = rememberRemoteArtworkUrl(convertedFromAudio?.takeIf { videoMode })
    val meshArt = originalSleeve ?: remoteArt
    // A video played as one from the start: its stills reach the mesh as a
    // Canvas clip's frames do, eased so its colours drift with the video
    // instead of jumping a step per still.
    val videoTints = videoMode && originalSleeve == null
    val videoFrame = rememberEasedVideoFrame(song.videoId.takeIf { videoTints })
    val meshFrame = if (videoTints) videoFrame else canvasFrame
    // The video is a clip of its own to the mesh, so turning it off brings the
    // sleeve's colours back and turning it on again resumes the video's.
    val meshClipKey: Any? = if (videoTints) "video:${song.videoId}" else canvas?.url
    // Spotify's phone presentation starts with the full control deck over its
    // video. It leaves on a Canvas tap, or after the optional idle timeout.
    var spotifyCanvasControlsOpen by remember(canvas?.url) { mutableStateOf(true) }
    // Captured while the deck is fully laid out. SlidingPlayerDeck collapses
    // that deck's measured height, which makes the weighted region grow;
    // retaining both measurements across songs and clips keeps the layout
    // and credits destination stationary when clips resolve or switch.
    var spotifyCanvasDeckHeight by remember { mutableStateOf(0.dp) }
    var spotifyCanvasExpandedTopHeight by remember { mutableStateOf(0.dp) }
    // How much of the still artwork the clip is covering, reported by the clip
    // itself. Read from a draw scope rather than in composition: it moves every
    // frame of the fade, and the still art it governs is an AsyncImage whose
    // request is rebuilt on each pass and so would not be skipped.
    val canvasCover = remember(canvas?.url) { mutableFloatStateOf(0f) }
    // What the main player stands on — see [PlayerTheme].
    val playerTheme by PlayerSettings.playerTheme.collectAsStateWithLifecycle()
    // Both meshes follow a playing clip's colours. The blurred still cover has
    // nothing to re-tint, and each read is a GPU readback.
    val tintsOffClip = playerTheme != PlayerTheme.SIMPLE
    // How often those colours are re-read — see CanvasArtworkPlayer's
    // refreshFrameEveryMs.
    val meshRefreshMs = MESH_REFRESH_MS.takeIf { tintsOffClip }

    val scrub = rememberPlayerScrub(song.videoId, position, durationMs)
    // Read by the scrubber itself — see [PlayerScrubber.shown].
    val shown: () -> Float = { scrub.shown(position.positionMs, durationMs) }
    // Back restarts the track rather than stepping back once it is a few
    // seconds in. Derived, so this scope hears about the playhead once, when
    // it crosses that point, rather than on every tick.
    val pastRestartPoint by remember(position) {
        derivedStateOf { position.positionMs > BACK_RESTARTS_AFTER_MS }
    }
    // The queue lives inside the player, Apple-style, rather than in a sheet.
    // Read once when this expanded-player instance is created. Every change is
    // written below, so reopening the player (and a process restart) returns to
    // the same surface on phones and tablets without making this UI state a
    // continuously collected setting.
    val restoredPlayerScreen = remember { PlayerSettings.lastPlayerScreen.value }
    var queueOpen by remember {
        mutableStateOf(restoredPlayerScreen == LastPlayerScreen.QUEUE)
    }
    val queueSelection = remember { QueueSelectionState() }
    LaunchedEffect(queueOpen, controlsLocked) {
        if (!queueOpen || controlsLocked) queueSelection.clear()
    }
    var lyricsOpen by remember {
        mutableStateOf(restoredPlayerScreen == LastPlayerScreen.LYRICS)
    }
    val queueSlide = remember { mutableFloatStateOf(0f) }
    // Expensive, song-scoped preparation is deliberately staggered. The small
    // backdrop decode runs after the track hand-off has settled; lyrics and
    // queue are then composed offscreen on separate beats rather than all three
    // competing with the song change. Opening a panel early bypasses its wait.
    var playerPrewarmStage by remember(song.videoId) { mutableIntStateOf(0) }
    LaunchedEffect(song.videoId) {
        delay(600)
        playerPrewarmStage = 1 // 128px backdrop decode + CPU blur
        delay(650)
        playerPrewarmStage = 2 // lyrics layout
        delay(650)
        playerPrewarmStage = 3 // queue layout and initial scroll
    }
    // Whether the lyrics or queue list is actively mid-scroll. The player's own
    // swipe gestures — skip-by-drag and the dismiss band — are suppressed for
    // as long as either is true, so a scroll that grazes past a list's edge
    // can never be misread as a drag meant for the player underneath it. Reset
    // whenever the owning panel closes, since a list scrolled mid-transition
    // out never gets a matching "stopped scrolling" event of its own.
    var lyricsScrolling by remember { mutableStateOf(false) }
    var queueScrolling by remember { mutableStateOf(false) }
    LaunchedEffect(lyricsOpen) { if (!lyricsOpen) lyricsScrolling = false }
    LaunchedEffect(queueOpen) { if (!queueOpen) queueScrolling = false }
    val panelScrolling = lyricsScrolling || queueScrolling
    var lyricsControlsOpen by remember {
        mutableStateOf(restoredPlayerScreen == LastPlayerScreen.LYRICS)
    }
    var queueControlsOpen by remember { mutableStateOf(true) }
    LaunchedEffect(queueSelection.active) {
        // Leave it hidden on exit; the normal scroll-up reveal resumes then.
        if (queueSelection.active) queueControlsOpen = false
    }
    // Shared with Spotify's title placement below. The deck and credits must
    // read one clock: the weighted region changes size as this value moves, so
    // independently animating the title towards that moving target makes it
    // trail behind and overlap the deck on the way back in.
    val playerDeckReveal = remember { Animatable(1f) }
    val playerDeckSettledOpen by remember(playerDeckReveal) {
        derivedStateOf { playerDeckReveal.value >= 0.999f }
    }
    val externalPlayerScreen by PlayerSettings.lastPlayerScreen.collectAsStateWithLifecycle()
    LaunchedEffect(externalPlayerScreen) {
        when (externalPlayerScreen) {
            LastPlayerScreen.MAIN -> {
                if (lyricsOpen) lyricsOpen = false
                if (queueOpen) queueOpen = false
            }
            LastPlayerScreen.LYRICS -> {
                if (!lyricsOpen || queueOpen) {
                    lyricsControlsOpen = true
                    lyricsOpen = true
                    queueOpen = false
                }
            }
            LastPlayerScreen.QUEUE -> {
                if (!queueOpen || lyricsOpen) {
                    if (lyricsOpen) queueSlide.floatValue = 1f
                    lyricsOpen = false
                    queueOpen = true
                    queueControlsOpen = true
                }
            }
        }
    }
    LaunchedEffect(lyricsOpen, queueOpen) {
        PlayerSettings.setLastPlayerScreen(
            when {
                lyricsOpen -> LastPlayerScreen.LYRICS
                queueOpen -> LastPlayerScreen.QUEUE
                else -> LastPlayerScreen.MAIN
            },
        )
        // A fresh visit always starts with the half player present. Scrolling
        // the queue can then dismiss it without this effect firing again.
        if (queueOpen) queueControlsOpen = true
    }
    // Change the panel and its controls in the same snapshot. Driving the
    // controls from a LaunchedEffect left one composed frame where lyrics were
    // open but the half-player was not, so every trip into lyrics briefly
    // started an exit animation and reversed it on the following frame.
    val openLyrics: () -> Unit = {
        lyricsControlsOpen = true
        lyricsOpen = true
        queueOpen = false
    }
    val closeLyrics: () -> Unit = {
        lyricsControlsOpen = false
        lyricsOpen = false
    }
    val toggleLyrics: () -> Unit = {
        if (lyricsOpen) closeLyrics() else openLyrics()
    }
    val toggleQueue: () -> Unit = {
        val opening = !queueOpen
        if (opening && lyricsOpen) queueSlide.floatValue = 1f
        // With the queue rather than after it, for the reason [openLyrics]
        // gives: left to the effect above, it was a second recomposition of
        // the whole player on the sleeve's first frame of moving.
        if (opening) queueControlsOpen = true
        queueOpen = opening
        if (opening) closeLyrics()
    }
    val lyricsLoadingLines = stringArrayResource(Res.array.lyrics_loading_lines)
    val lyricsLoadingText = remember(song.videoId) { lyricsLoadingLines.random() }
    val lyricsTranslation = rememberLyricsTranslation(
        trackId = song.videoId,
        lyrics = lyrics,
        lyricsSource = lyricsSource,
        lyricsUnavailable = lyricsUnavailable,
        loadingText = lyricsLoadingText,
        haptics = haptics,
    )
    // The drawer holding the finished card, set the moment Share is confirmed.
    // Nothing is drawn here: the picture is a bitmap and a canvas, which is the
    // phone's to make, so the request is handed down and the sheet comes back
    // through [PlayerHost.LyricsShareSheet].
    var lyricsShare by remember { mutableStateOf<LyricsShareRequest?>(null) }
    // Whether anything is up over the player: a drawer, a popup, the ⋯ menu.
    // A canvas holds still under them, as it does for the lyrics and the
    // queue — each blurs a still of the player, and a clip playing on behind
    // it is decoding and compositing for nothing anyone can see.
    //
    // Derived, and read only where it is used: read here, opening any of them
    // re-ran this whole screen on the frame it starts to animate in.
    val currentMenuOpen by rememberUpdatedState(menuOpen)
    val currentLyricsOffsetOpen by rememberUpdatedState(lyricsOffsetOpen)
    val overlayOpen = remember {
        derivedStateOf {
            currentMenuOpen() || showAudioPipeline || showCast || showAudioOutput || showVideoQuality ||
                showLyricsProviders || showListenTogetherMembers || lyricsShare != null || currentLyricsOffsetOpen
        }
    }
    val backdropLayer = rememberGraphicsLayer()
    val shareScope = rememberCoroutineScope()
    val lyricsShareEnabled = lyricsShareAvailable
    val lyricPicker = rememberLyricsPicker(
        song = song,
        lines = lyrics,
        subLines = lyricsTranslation.subLines,
        artworkUrl = remoteArt,
        haptics = haptics,
        onCard = { request ->
            shareScope.launch {
                val backdrop = runCatching { backdropLayer.toImageBitmap() }.getOrNull()
                lyricsShare = request.copy(backdrop = backdrop)
            }
        },
    )
    LaunchedEffect(lyricsOpen) {
        if (!lyricsOpen) lyricPicker.cancel()
    }
    // Nothing here resets [lyricsOpen] on a track change, deliberately. The
    // panel is a place, not a property of the track: someone reading along who
    // skips — or who simply lets the queue run on — means to carry on reading,
    // so the words change underneath them and the panel stays. Closing it
    // dropped them back onto the artwork every few minutes with no gesture of
    // their own behind it.
    // A brief, non-modal confirmation that the three-dot menu now contains a
    // way back to the original YouTube rendition. The control keeps its usual
    // action — opening the menu — so the cue teaches rather than surprises.
    var showRevertCue by remember(song.videoId) { mutableStateOf(false) }
    LaunchedEffect(song.videoId, qualityUpgraded) {
        if (!qualityUpgraded) {
            showRevertCue = false
            return@LaunchedEffect
        }
        showRevertCue = true
        delay(REVERT_CUE_MS)
        showRevertCue = false
    }

    // Lyrics are meant to be read continuously, so hold off the device's normal
    // screen timeout — but only while the panel is actually up. Closing it hands
    // the screen back, and the system starts its own timeout from that moment
    // rather than from whenever the panel was opened.
    //
    // Keyed to [lyricsOpen] rather than written from a SideEffect on every
    // recomposition: this is a piece of state on the window, not a per-frame
    // value, and the panel now outlives a track change (see above), so there is
    // no longer a whole-player recomposition standing behind it as a backstop.
    KeepScreenOn(enabled = lyricsOpen)

    // Back out of full screen to the player, as its corner button does, rather
    // than past it to the mini player: with the phone lying flat no sensor
    // turns the screen back, so Home would be left sideways. First in this list
    // so anything opened over the video, such as its quality sheet, closes first.
    PlayerBackHandler(enabled = sideways && (videoMode || fullscreenRequested), onBack = exitFullscreen)

    // Back out of the lyrics panel to the player, and only from the player
    // itself out to the mini player.
    //
    // See [PlayerBackHandler] for why this needs more than a BackHandler.
    // Controls being visible must not insert an extra navigation level. Back
    // always leaves lyrics in one step, whether it starts over the lyrics list
    // or over the half-player at the bottom.
    PlayerBackHandler(enabled = lyricsOpen, onBack = closeLyrics)

    // Back out of the queue to the player.
    PlayerBackHandler(enabled = queueOpen) {
        if (queueSelection.active) queueSelection.clear() else queueOpen = false
    }

    // Registered ahead of the pipeline dialog's own handler below: the
    // pipeline is now only ever opened from the row at the bottom of this
    // drawer, so it is always the topmost of the two when both are up, and
    // back has to close it first rather than taking the drawer out from
    // under it.
    PlayerBackHandler(enabled = showAudioOutput) { showAudioOutput = false }

    PlayerBackHandler(enabled = showVideoQuality) { showVideoQuality = false }

    PlayerBackHandler(enabled = showLyricsProviders) { showLyricsProviders = false }

    PlayerBackHandler(enabled = showListenTogetherMembers) { showListenTogetherMembers = false }

    PlayerBackHandler(enabled = showAudioPipeline) { showAudioPipeline = false }

    PlayerBackHandler(enabled = showCast) { showCast = false }

    PlayerBackHandler(enabled = lyricsOffsetOpen, onBack = onDismissLyricsOffset)

    // Both of these sit ahead of [lyricsOpen]'s own handler — see the note on
    // the queue above — because both are drawn *over* the panel rather than
    // instead of it: back should take away whichever of them is up and leave the
    // lyrics underneath exactly where the reader left them.
    PlayerBackHandler(enabled = lyricsShare != null) { lyricsShare = null }

    // Backing out of a pick drops the pick, not the panel: somebody who changed
    // their mind lands on the same verses they started from rather than having
    // to open the whole panel again.
    PlayerBackHandler(enabled = lyricPicker.picking) { lyricPicker.cancel() }

    // 0 = full sleeve, 1 = queue. Everything that moves reads off this.
    //
    // Plain state driven by an animation rather than [animateFloatAsState],
    // because it has two drivers and only one of them is an animation: the
    // toggle at the foot of the player, which travels end to end, and a finger
    // dragging the sleeve upward, which sets it outright. An animation keyed on
    // [queueOpen] cannot be pushed around mid-flight by a drag — and a drag that
    // could only move the *target* would have nothing to show for itself until
    // it was released, then jump from wherever the animation had got to.
    //
    // Read only inside layout and draw lambdas and the thresholds below, never
    // as a value here — see [p].
    // Whether a finger is on the sleeve right now. Parks the settle below rather
    // than leaving the two to write the same value on alternate frames.
    var queueDragging by remember { mutableStateOf(false) }
    // Bumped when a drag hands the value back, so the settle runs again even
    // though [queueOpen] may not have moved: a swipe that gave up short of
    // [QUEUE_CARRY_FRACTION] has to fall back to 0 just as surely as one that
    // carried has to finish reaching 1.
    var queueReleased by remember { mutableIntStateOf(0) }
    LaunchedEffect(queueOpen, queueDragging, queueReleased) {
        if (queueDragging) return@LaunchedEffect
        val target = if (queueOpen) 1f else 0f
        val from = queueSlide.floatValue
        if (from == target) return@LaunchedEffect
        animate(
            initialValue = from,
            targetValue = target,
            animationSpec = tween(
                durationMillis = (QUEUE_TRAVEL_MS * abs(target - from)).roundToInt(),
                easing = FastOutSlowInEasing,
            ),
        ) { value, _ -> queueSlide.floatValue = value }
    }

    // Horizontal fling anywhere on the player skips tracks; the artwork
    // follows the finger so the gesture has something to hold on to.
    val swipeThreshold = with(density) { 72.dp.toPx() }
    // The title and artist slide with the swipe to the neighbour's, as Apple
    // Music's do, instead of an arrow hinting which way a release would skip.
    val infoScope = rememberCoroutineScope()
    val infoTransition = remember(infoScope) { SongInfoTransition(infoScope) }
    SideEffect { infoTransition.observe(song) }
    DisposableEffect(infoTransition) { onDispose { infoTransition.clear() } }
    // One carousel, one driver: every layer (cover, banner, video, canvas, backdrop, title)
    // is placed by the transition's own x, in the same pixels, so finger, settle and
    // cancel move all of them together at one speed.
    val carouselShift: () -> Float = { infoTransition.currentShiftPx(song) }

    // Signature Apple Music touch: the sleeve shrinks back while paused.
    val artScale by animateFloatAsState(
        targetValue = if (isPlaying) 1f else 0.92f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessLow,
        ),
        label = "artScale",
    )

    val volume = rememberPlayerVolume()
    // Present when you arrive, out of the way once you are actually reading.
    //
    // The panel opens with the player under it so the scrubber and transport
    // are there to be reached, and this is the other half of that bargain: left
    // alone for [LYRICS_CONTROLS_IDLE_MS] it stands down and gives the words the
    // whole screen. Scrolling up brings it back and restarts the wait, since
    // that write to [lyricsControlsOpen] re-keys this effect.
    //
    // Never while a finger is on the scrubber or the volume bar: those are the
    // two controls that are *being used* while nothing else on screen moves,
    // and timing out underneath them would take the thing away mid-gesture.
    LaunchedEffect(lyricsOpen, lyricsControlsOpen, scrub.scrubbing, volume.dragging) {
        if (lyricsOpen && lyricsControlsOpen && !scrub.scrubbing && !volume.dragging) {
            delay(LYRICS_CONTROLS_IDLE_MS)
            lyricsControlsOpen = false
        }
    }
    // How collapsed the sleeve is, whichever surface asked for it — one 420ms
    // ease for the queue and the lyrics both.
    val animatedCollapse = animateFloatAsState(
        targetValue = if (lyricsOpen || queueOpen) 1f else 0f,
        animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
        label = "sleeveCollapse",
    )
    // A queue tap/drag already owns a 420ms progress value. Reusing it avoids
    // driving this large layout from two independent animations on every frame.
    // Lyrics retain the ordinary collapse animation; switching queue -> lyrics
    // stays at one because its target never changed.
    //
    // A function rather than a value. It moves on every frame of a 420ms
    // collapse and of a finger dragging the queue, and read here as a value it
    // recomposed this whole function on each of those frames — the sleeve, the
    // credits, both panels and the controls, just to move a few of them. Layout
    // and draw lambdas call it where they place or paint; composition only asks
    // the thresholds below, each of which changes once per collapse.
    val p: () -> Float = {
        val queueOwnsCollapse = !lyricsOpen &&
            (queueOpen || queueDragging || queueSlide.floatValue > 0.001f)
        if (queueOwnsCollapse) queueSlide.floatValue else animatedCollapse.value
    }
    // With the lyrics or the queue up, the controls draw in toward the foot of
    // the screen: the gaps around the transport close to a fixed minimum and
    // the tall screen's spread goes, so the deck sits low and compact under the
    // panel instead of riding up into it. On the sleeve's own 420ms curve, so
    // the two arrive together, and read only where the gaps are laid out.
    val lyricsTighten = animateFloatAsState(
        targetValue = if (lyricsOpen || queueOpen) 1f else 0f,
        animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
        label = "lyricsTighten",
    )
    val collapseStarted by remember { derivedStateOf { p() > 0f } }
    val collapseAtRest by remember { derivedStateOf { p() == 0f } }
    val collapsePastSettling by remember { derivedStateOf { p() >= 0.01f } }
    val collapsePastHalf by remember { derivedStateOf { p() >= 0.5f } }
    val collapseAlmostDone by remember { derivedStateOf { p() >= 0.999f } }
    val collapseDone by remember { derivedStateOf { p() >= 1f } }
    val queueShowing by remember { derivedStateOf { queueSlide.floatValue > 0.01f } }

    // Whether the sleeve has finished getting out of the way, and how far the
    // panel that replaces it has faded up since.
    //
    // The lyric sheet and the queue list are the two most expensive things this
    // screen can compose — measuring every line of a song, or building a lazy
    // list with drag-reorder state per row — and both used to be composed on
    // the frame the panel was asked for, which is the frame the 420ms collapse
    // above starts on. That put the single heaviest composition of the whole
    // screen directly on top of the one animation the eye is following, and it
    // read as the open stuttering.
    //
    // Held back until [p] has actually arrived, the expensive frame lands while
    // nothing is moving, where a dropped frame costs nothing to look at, and
    // the panel then fades up on its own short curve. The open is a little
    // longer end to end and visibly smoother for it.
    //
    // Declared out here rather than beside either panel on purpose: an
    // [animateFloatAsState] created at the moment its target becomes true is
    // created *at* that target and has nothing left to animate. Living above
    // both panels, this one is already at 0 when they mount.
    //
    // Followed off the snapshot rather than handed a target in composition:
    // read here, [collapseDone] recomposed this whole screen on the first frame
    // of every close — a sleeve already moving, and the heaviest pass this
    // player has, landing on its second frame.
    val panelFade = remember {
        // Already up for a player opened onto a panel, as the animated value
        // this replaces started at its first target.
        Animatable(if (Snapshot.withoutReadObservation { collapseDone }) 1f else 0f)
    }
    LaunchedEffect(Unit) {
        snapshotFlow { collapseDone }.collectLatest { settled ->
            panelFade.animateTo(
                if (settled) 1f else 0f,
                tween(durationMillis = 200, easing = FastOutSlowInEasing),
            )
        }
    }
    // Full-bleed is a phone idiom. What the width has to rule out is a player
    // running a foot wider than the column of controls under it — edge to edge
    // meaning "a picture, and separately some controls" rather than "the
    // artwork *is* the player".
    val spotifyCanvasOnPhone = canvas?.source == CanvasSource.SPOTIFY &&
        playerFillsWindow(windowWidth)
    // Static cover art only expands to the full-bleed banner when the user's
    // full-bleed setting is enabled; a 9:16 Spotify Canvas never forces the
    // static square card to morph into a 3:4 banner while buffering.
    val staticHeroMode = !videoMode && fullBleedArt && playerFillsWindow(windowWidth)
    // Spotify Canvas is the player background on a phone, independent of the
    // still-art full-bleed preference. Other providers and static artwork keep
    // answering to that preference exactly as before.
    // A music video sits in the card's place at its own 16:9, never full bleed.
    val heroMode = !videoMode && (
        spotifyCanvasOnPhone || staticHeroMode
        )

    // Whether there's a still image to blow out — a placeholder tile is a card
    // or it is nothing, and going full-bleed with one would just tint the top
    // third of the screen.
    //
    // Keyed on the artwork rather than on the track, because that is what it
    // actually describes and because only Coil can set it back to true. Two
    // tracks off one album share a cover, so skipping between them leaves the
    // request below byte-identical: the painter keeps the Success it already
    // had and never re-emits, so the `onState` that is the sole writer here
    // never fires again. Keyed on the cover there is nothing to reset: the
    // bitmap really is still loaded, so the state stays true.
    val art = rememberPlayerArtwork(remoteArt)
    val autoMixCover = rememberAutoMixCover(coverEntry, art, artworkGate)
    val autoMixFrames = autoMixCover.framesFor(coverEntry, artworkGate)
    // The cover's own dissolve into the next one, driven here rather than by Coil's
    // crossfade: Coil skips that for anything served from the memory cache, which
    // the preloaded next cover always is, so the cover used to snap while the
    // backdrop faded. Starts the moment the new cover is on screen and runs for
    // [COVER_SWAP_MS], the backdrop's own duration. Not on the first cover shown.
    //
    // The old cover stays drawn underneath ([CoverSwap.under]) while the new one
    // fades in over it, so nothing in between shows the placeholder card.
    val swap = remember { CoverSwap() }
    // A cover a swipe has already carried in is on screen: it takes the place, it does not dissolve.
    if (swap.url != art.url) swap.onNewCover(art.url, instant = infoTransition.carries(song))
    // Sticky: once any cover has been shown the sleeve keeps its photo styling
    // (clip, shadow, no placeholder icon) through the next one's load, instead of
    // dropping to the small placeholder card and jumping back.
    var artShown by remember { mutableStateOf(false) }
    LaunchedEffect(art, art.loaded, art.failed) {
        if (art.failed) {
            swap.alpha = 1f
            return@LaunchedEffect
        }
        if (!art.loaded) return@LaunchedEffect
        artShown = true
        if (swap.alpha < 1f) {
            animate(
                initialValue = swap.alpha,
                targetValue = 1f,
                animationSpec = tween(COVER_SWAP_MS, easing = FastOutSlowInEasing),
            ) { value, _ -> swap.alpha = value }
        }
    }
    // The next track's cover, warmed while this one plays so the skip finds it.
    PreloadArtwork(rememberRemoteArtworkUrl(queue.getOrNull(queueIndex + 1)))
    PreloadArtwork(rememberRemoteArtworkUrl(queue.getOrNull(queueIndex - 1)))
    // And the blurred backdrop each of them will bring in, so it is already there when it slides in.
    PreloadArtworkMesh(rememberRemoteArtworkUrl(queue.getOrNull(queueIndex + 1)))
    PreloadArtworkMesh(rememberRemoteArtworkUrl(queue.getOrNull(queueIndex - 1)))
    // Sticky, unlike [PlayerArtwork.loaded]: the banner is the shape of the player rather
    // than a property of the track in it. Waiting on each new cover would
    // collapse the banner into a card and blow it back out on every skip —
    // twice the length of the whole screen's worth of movement for a change the
    // artwork itself already announces. The frame stays; the cover arrives in
    // it, fading in as Coil fades in everywhere else.
    //
    // Latched off the clip as well as the still art, for a cover that never
    // arrives at all and leaves the banner standing on the clip alone: the clip
    // gives its frame up and takes it back every time the app leaves the screen,
    // and a banner that answered only to that would collapse behind the user's
    // back and blow itself out again in front of them on the way in.
    //
    // Carried across opens too — see [lastHeroSettled]. Settling afresh on
    // every open would be the card visibly growing into the banner each time.
    var heroSettled by remember { mutableStateOf(lastHeroSettled) }
    // Listened for rather than keyed on. As keys, a clip's first frame — which
    // can land in the middle of the sleeve coming back out of a panel —
    // recomposed this whole screen to run a block that, every time after the
    // first, had nothing left to do.
    LaunchedEffect(art, canvasRenderedState) {
        if (heroSettled) return@LaunchedEffect
        snapshotFlow { art.loaded || canvasRenderedState.value }.first { it }
        heroSettled = true
        lastHeroSettled = true
    }
    // The clip that gets the banner, if any. Hoisted because the sleeve keys
    // its opacity on exactly what is mounted here: both are decided in the same
    // composition pass, so the still art is whole again in the very frame the
    // clip goes, rather than a frame later with no artwork anywhere.
    val heroClip = canvas?.takeIf { heroMode && !collapsePastHalf }
    val spotifyCanvasFullscreen = spotifyCanvasOnPhone &&
        heroClip?.source == CanvasSource.SPOTIFY
    val spotifyCanvasPresentation = spotifyCanvasFullscreen && canvasRendered
    // The clip's player, which outlives [heroClip] by the second half of a
    // collapse: mounted from the moment the player is asked back, and let go
    // of once the sleeve has settled into the header. Faded out by the half
    // either way (see its `presentationAlpha`), so nothing on screen tells
    // the two apart — but tearing a decoder and its TextureView down at the
    // half, and building them again there on the way back, blocked the main
    // thread in the middle of the one movement the eye was following. At rest
    // it costs a frame nobody is watching; on the way back it rides the
    // composition the tap already pays for.
    //
    // Everything it is handed is worked out for this clip rather than read off
    // [heroClip], which has gone by the time it is still lingering: re-read
    // off that, its last few frames would resize the view and rebuild its
    // fade for a picture nobody can see.
    val heroClipMounted = canvas?.takeIf {
        heroMode && (!(lyricsOpen || queueOpen) || !collapseDone)
    }
    val clipFullscreen = spotifyCanvasOnPhone &&
        heroClipMounted?.source == CanvasSource.SPOTIFY
    val clipPortrait = !clipFullscreen &&
        heroClipMounted != null && canvasAspect > 0f && canvasAspect < 1f

    // The setting defaults on, restoring the five-second stand-down, but the
    // listener can keep the deck open indefinitely from Spotify integration.
    // Pausing or interacting with a continuous control suspends the countdown;
    // it starts fresh once playback/interaction resumes.
    LaunchedEffect(
        spotifyCanvasPresentation,
        spotifyCanvasControlsOpen,
        spotifyCanvasAutoHide,
        isPlaying,
        scrub.scrubbing,
        volume.dragging,
        lyricsOpen,
        queueOpen,
        mixing,
    ) {
        if (!spotifyCanvasPresentation || !spotifyCanvasControlsOpen ||
            !spotifyCanvasAutoHide || !isPlaying || scrub.scrubbing || volume.dragging ||
            lyricsOpen || queueOpen || mixing
        ) return@LaunchedEffect
        // Nor behind a drawer, the ⋯ menu or the badge's card: those are the
        // listener at work too. Read here, off composition, and counted again
        // in full once the last one goes.
        snapshotFlow { overlayOpen.value || popupsOpen.intValue > 0 }.collectLatest { held ->
            if (held) return@collectLatest
            delay(SPOTIFY_CANVAS_CONTROLS_IDLE_MS)
            spotifyCanvasControlsOpen = false
        }
    }

    // Returning from a subview, or regaining the TextureView after backgrounding,
    // is a fresh visit, so show the deck again before any optional countdown.
    LaunchedEffect(spotifyCanvasPresentation, lyricsOpen, queueOpen) {
        if (spotifyCanvasPresentation && !lyricsOpen && !queueOpen) {
            spotifyCanvasControlsOpen = true
        }
    }
    // A transition can begin while Canvas is standing alone. Restore and pin
    // the compact deck so both the outgoing and incoming song are identified;
    // normal tap/idle collapsing resumes as soon as the mix finishes.
    LaunchedEffect(spotifyCanvasPresentation, mixing) {
        if (spotifyCanvasPresentation && mixing) spotifyCanvasControlsOpen = true
    }
    // Whether the banner is the presentation at all: full-bleed is on, and there
    // is something to blow out. The collapse is deliberately *not* part of this:
    // the sleeve goes from banner to thumbnail as one movement, rather than the
    // banner waiting on a threshold and then dissolving into a finished
    // thumbnail — see `sleeveRect` down in the layout.
    val heroT = animateFloatAsState(
        targetValue = if (
            // Latched first, so a clip coming and going isn't listened for
            // once the banner has settled — see [heroSettled].
            staticHeroMode && (heroSettled || art.loaded || (canvasRendered && !spotifyCanvasOnPhone))
        ) 1f else 0f,
        animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
        label = "heroCanvas",
    )
    val spotifyChromeAlpha by animateFloatAsState(
        targetValue = if (!spotifyCanvasPresentation || spotifyCanvasControlsOpen) 1f else 0f,
        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
        label = "spotifyCanvasChrome",
    )
    // How tall that banner is, worked out down in the layout where the sleeve's
    // own geometry is known. Zero until the first measure, which is fine: there
    // is nothing to show that early either.
    var heroHeight by remember { mutableStateOf(0.dp) }
    var playerBounds by remember { mutableStateOf(IntSize.Zero) }
    SideEffect { if (playerBounds.width > 0) infoTransition.viewport = playerBounds.width.toFloat() }
    // The bottom of a top-aligned, contained clip in the full-player view.
    // Use measured pixels and the decoded display aspect, never screen constants.
    fun canvasBottom(portrait: Boolean): Dp =
        if (portrait && playerBounds.width > 0 && playerBounds.height > 0) {
            val viewAspect = playerBounds.width.toFloat() / playerBounds.height
            val videoHeight = if (canvasAspect >= viewAspect) playerBounds.width / canvasAspect
                else playerBounds.height.toFloat()
            with(density) { videoHeight.toDp() }
        } else 0.dp
    // For the mounted clip — see [heroClipMounted].
    val clipBottom = canvasBottom(clipPortrait)
    // Match the old hero's fade height in physical pixels, not its much larger
    // percentage of a portrait video. The mask ends at the real video bottom.
    val clipFadeFraction = if (clipBottom > 0.dp) {
        (heroHeight.value * HERO_FADE_FRACTION / clipBottom.value).coerceIn(0f, 1f)
    } else 0f
    val statusBarTop = stableStatusBarInsets().asPaddingValues().calculateTopPadding()
    // What sits between the status bar and the artwork: the drag strip. Read
    // in three places — the strip itself,
    // the scrim drawn over it and the banner's own height — which all have to
    // agree or the artwork and the credits under it move.
    val topStrip = DISMISS_STRIP_HEIGHT

    // The band of the player a vertical drag belongs to rather than to whatever
    // is under it: from the top of the artwork to the bottom of the credits, in
    // root coordinates. Everything in between is one block — the full sleeve
    // with the title and artist beneath it — and a drag on it closes the player
    // downwards and opens the queue upwards.
    //
    // Read off the layout rather than recomputed, so it stays the block's own
    // shape whatever the screen: a height-bound sleeve on a tablet, a full-bleed
    // banner on a phone.
    //
    // Only ever the *expanded* block, though. Once a panel is up the band is not
    // this pair at all but the header, worked out from the state instead — see
    // the gesture below. The two edges do travel with the sleeve as it collapses,
    // which reads like the band could simply follow them the whole way, and that
    // is exactly what went wrong: the sleeve takes [QUEUE_TRAVEL_MS] to get
    // there, and for that whole half second the queue was already listed and
    // scrollable underneath a band still lying across it. A drag on a row came
    // out as the player closing.
    //
    // Bare numbers rather than a rect: the band runs the full width of the
    // player either way, and on a height-bound sleeve the bare backdrop down
    // each side of it should close the player too — it is part of the same
    // gesture, and a hole there would be a strip the finger mysteriously
    // slides off.
    //
    // Both start at zero, which is a band with no height and so no hole at all
    // until the first layout pass. There is nothing on screen to drag then
    // either.
    var dismissBandTop by remember { mutableFloatStateOf(0f) }
    var dismissBandBottom by remember { mutableFloatStateOf(0f) }
    // The suppressing Column's own coordinates, to put a pointer's local
    // position into the same space as the two edges above.
    var dismissBandSpace by remember { mutableStateOf<LayoutCoordinates?>(null) }

    // Where the caption above the credits leads: the party for a track someone
    // else queued, the queue itself for a queue-built session, and otherwise
    // back to the album or playlist the session was started from.
    val openPlaybackOrigin: () -> Unit = {
        if (playedBy != null) {
            onListenTogether()
        } else if (song.playbackSourceType == PlaybackSourceType.QUEUE) {
            queueOpen = true
            closeLyrics()
        } else {
            onOpenPlaybackSource()
        }
    }

    // Horizontal fling skips tracks. The portrait player hangs it on the whole
    // screen, the landscape one on the sleeve alone — the right column there is
    // full of horizontal sliders and a lyric list that should not be one stray
    // sideways drag away from changing the song.
    // Read through updated state: the gesture's coroutine outlives recompositions.
    val startInfoDrag by rememberUpdatedState {
        infoTransition.beginDrag(
            song = song,
            next = songInfoNeighbour(queue, queueIndex, next = true, available = hasNext && !controlsLocked),
            // Frozen for this gesture; back still decides restart-or-step on release.
            previous = songInfoNeighbour(queue, queueIndex, next = false, available = !controlsLocked && !previousRestarts()),
        )
    }
    val releaseInfoDrag by rememberUpdatedState { total: Float ->
        // The same two buzzes the transport glyphs give, so swiping the sleeve
        // and tapping skip feel like one gesture with two spellings.
        val crossed = total <= -swipeThreshold || total >= swipeThreshold
        when {
            // Still tracks the finger and still springs back, so the sleeve
            // does not feel dead — it just says why it did not move on.
            controlsLocked -> {
                infoTransition.cancelDrag()
                if (crossed) onBlockedControl()
            }
            total <= -swipeThreshold -> {
                haptics.play(Haptic.SkipNext)
                infoTransition.finishDrag(next = true, currentSong = currentPlaybackSong, canSlide = { true }, action = onNext)
            }
            total >= swipeThreshold -> {
                haptics.play(Haptic.SkipPrevious)
                infoTransition.finishDrag(
                    next = false, currentSong = currentPlaybackSong,
                    canSlide = { !previousRestarts() }, action = onPrevious,
                )
            }
            else -> infoTransition.cancelDrag()
        }
    }
    // Where the node carrying the swipe sits, to turn a press into the header's coordinates.
    var skipSwipeTop by remember { mutableFloatStateOf(0f) }
    // Whether a press at this height (root coordinates) may begin the skip swipe: everywhere
    // on the main player, only the song's own header once the lyrics or the queue is up.
    val skipStartsAtRootY: (Float) -> Boolean = { rootY ->
        val space = dismissBandSpace
        if ((!lyricsOpen && !queueOpen) || space == null || !space.isAttached) {
            true
        } else {
            rootY <= space.positionInRoot().y + with(density) { (ART_BOX_TOP_PAD + HEADER_HEIGHT).toPx() }
        }
    }
    val skipSwipeGesture = Modifier.onGloballyPositioned { skipSwipeTop = it.positionInRoot().y }.pointerInput(showAudioPipeline, showCast, panelScrolling, controlsLocked) {
        if (showAudioPipeline || showCast || panelScrolling) return@pointerInput
        var total = 0f
        var thresholdHapticPlayed = false
        // False while a swipe just accepted is still sliding to its track: that one owns the info.
        var acceptsDrag = false
        detectSidewaysDragGestures(
            // With the lyrics or the queue up, the text and the list own sideways drags: only the
            // song's own header (cover and title) still skips, so the two never fight over a drag.
            startsHere = { press -> skipStartsAtRootY(skipSwipeTop + press.y) },
            dominance = PLAYER_SIDEWAYS_DOMINANCE,
            onDragStart = {
                total = 0f
                thresholdHapticPlayed = false
                acceptsDrag = startInfoDrag()
            },
            onDragCancel = {
                if (!acceptsDrag) return@detectSidewaysDragGestures
                infoTransition.cancelDrag()
            },
            onDragEnd = {
                if (!acceptsDrag) return@detectSidewaysDragGestures
                releaseInfoDrag(total)
            },
            onHorizontalDrag = { change, delta ->
                // The whole move is the swipe's, drift down or up included: nothing above it,
                // the sheet least of all, may take the rest of this gesture for a dismiss.
                change.consume()
                if (!acceptsDrag) return@detectSidewaysDragGestures
                total += delta
                val crossed = abs(total) >= swipeThreshold
                if (crossed && !thresholdHapticPlayed) {
                    haptics.play(Haptic.Tick)
                    thresholdHapticPlayed = true
                } else if (!crossed && thresholdHapticPlayed) {
                    thresholdHapticPlayed = false
                }
                infoTransition.dragBy(total)
            },
        )
    }

    // The scrubber's two halves, shared by both layouts so a drop point is held
    // the same way in each — see [PlayerScrub.pendingSeek].
    val scrubControlsLocked = rememberUpdatedState(controlsLocked)
    val onScrub: (Float) -> Unit = { fraction ->
        if (!scrubControlsLocked.value) PlayerPlatform.host.onAutoMixScrubIntent()
        scrub.drag(fraction)
    }
    val onScrubFinished: () -> Unit = {
        // On release only. Ticking the whole way along the bar turns a scrub
        // into a rattle, and the beat that matters is the one that says where
        // the playhead landed.
        haptics.play(Haptic.Select)
        scrub.release(onSeekFraction)
    }
    val onVolumeChange: (Float) -> Unit = volume::drag
    val onVolumeChangeFinished: () -> Unit = volume::release

    val queuePlaybackControls: (@Composable () -> Unit)? = if (modernPlayerStyle) {
        {
            QueuePlaybackControls(
                shuffleEnabled = shuffleEnabled,
                repeatMode = repeatMode,
                autoplayEnabled = autoplayEnabled,
                onToggleShuffle = onToggleShuffle,
                onCycleRepeat = onCycleRepeat,
                onToggleAutoplay = onToggleAutoplay,
                autoMixControl = queueAutoMixControl,
            )
        }
    } else {
        null
    }

    val queueRepeatBadgePresence = rememberQueueRepeatBadgePresence(queueOpen, repeatMode, shuffleEnabled)
    val queueAutoplayBadgePresence = rememberQueueAutoplayBadgePresence(queueOpen, autoplayEnabled)

    // Lyrics, output and queue, with the output name under them — the row both
    // layouts end on, and the only thing in the landscape player's left column
    // besides the sleeve.
    val playerActions: @Composable () -> Unit = {
        if (modernPlayerStyle && !sideways) {
            PlayerBottomRow(
                song = song,
                playedBy = playedBy,
                lyricsOpen = lyricsOpen,
                queueOpen = queueOpen,
                repeatMode = repeatMode,
                shuffleEnabled = shuffleEnabled,
                autoplayEnabled = autoplayEnabled,
                queueRepeatBadgePresence = queueRepeatBadgePresence,
                queueAutoplayBadgePresence = queueAutoplayBadgePresence,
                onToggleLyrics = toggleLyrics,
                onToggleQueue = toggleQueue,
                onOpenOutput = openAudioOutput,
                onOpenListenTogetherMembers = openListenTogetherMembers,
                onOpenPlaybackOrigin = openPlaybackOrigin,
            )
        } else {
            PlayerActionRow(
                lyricsOpen = lyricsOpen,
                queueOpen = queueOpen,
                shuffleEnabled = shuffleEnabled,
                repeatMode = repeatMode,
                autoplayEnabled = autoplayEnabled,
                onToggleLyrics = toggleLyrics,
                onToggleQueue = toggleQueue,
                onToggleShuffle = onToggleShuffle,
                onCycleRepeat = onCycleRepeat,
                onToggleAutoplay = onToggleAutoplay,
                onOpenOutput = openAudioOutput,
                onOpenListenTogetherMembers = openListenTogetherMembers,
                modernStyle = modernPlayerStyle,
                queueRepeatBadgePresence = queueRepeatBadgePresence,
                queueAutoplayBadgePresence = queueAutoplayBadgePresence,
            )
            // Keep the current output caption visible in every state.
            Spacer(Modifier.height(14.dp))
            Box(
                modifier = Modifier.fillMaxWidth().heightIn(min = 26.dp),
                contentAlignment = Alignment.TopCenter,
            ) {
                OutputCaption(
                    accountName = accountName,
                    onOpenOutput = openAudioOutput,
                    onOpenMembers = openListenTogetherMembers,
                )
            }
        }
    }

    // The drawers and dialogs the player raises over itself. Mounted beside
    // whichever layout is on screen, by [FrostedPlayerFrame] — they are
    // overlays over the player, not part of any shape of it.
    val playerOverlays: @Composable () -> Unit = {
        NowPlayingOverlays(
            playerHaze = playerHaze,
            accountName = accountName,
            isPlaying = isPlaying,
            lyricsSource = lyricsSource,
            lyricsProviderStates = lyricsProviderStates,
            onSelectLyricsProvider = onSelectLyricsProvider,
            showVideoQuality = showVideoQuality,
            onDismissVideoQuality = { showVideoQuality = false },
            showAudioOutput = showAudioOutput,
            onDismissAudioOutput = { showAudioOutput = false },
            onOpenAudioPipeline = { showAudioPipeline = true },
            onOpenCast = { showCast = true },
            showLyricsProviders = showLyricsProviders,
            onDismissLyricsProviders = { showLyricsProviders = false },
            showAudioPipeline = showAudioPipeline,
            onDismissAudioPipeline = { showAudioPipeline = false },
            showCast = showCast,
            onDismissCast = { showCast = false },
            lyricsOffsetOpen = lyricsOffsetOpen,
            onDismissLyricsOffset = onDismissLyricsOffset,
            lyricsOffsetPreview = {
                LyricsOffsetPreview(
                    lines = lyricsTranslation.displayedLyrics,
                    trackKey = song.videoId,
                    playhead = lyricsPlayhead,
                    isPlaying = isPlaying && position.advancing,
                    lyricsUnavailable = lyricsUnavailable,
                    loadingText = lyricsLoadingText,
                )
            },
            lyricsShare = lyricsShare,
            onDismissLyricsShare = { lyricsShare = null },
        )
        // Kept in NowPlayingScreen (not NowPlayingSupport) so merging main's ConnectSheet stays isolated.
        if (showListenTogetherMembers) {
            ConnectSheet(
                hazeState = playerHaze,
                onDismiss = { showListenTogetherMembers = false },
                onOpenParty = {
                    showListenTogetherMembers = false
                    onListenTogether()
                },
                onStartParty = {
                    showListenTogetherMembers = false
                    PlayerPlatform.host.requestPartyAction(PartyAction.START)
                    onListenTogether()
                },
                onJoinParty = {
                    showListenTogetherMembers = false
                    PlayerPlatform.host.requestPartyAction(PartyAction.JOIN)
                    onListenTogether()
                },
                onOpenOutput = openAudioOutput,
            )
        }
    }

    // A landscape window — a tablet, or a phone on its side — takes an entirely
    // different shape from the portrait player below: two columns rather than
    // one, see [landscapePlayerAvailable] and [LandscapePlayerLayout].
    //
    // A separate branch rather than something woven into the layout below:
    // the portrait player's collapsing sleeve, hero banner and vertical drag
    // gesture exist to let one tall column be the player, the lyrics and the
    // queue in turn, and in landscape none of them has anything to do — the
    // sleeve never has to get out of anything's way.
    val landscape = sideways
    // Tablet-sized players use the full-cover blur in all three states, and so
    // does the phone under the simple theme — see the backdrop.
    val tabletArtworkBackdrop = tabletSizedPlayer(windowWidth)
    // Owned by the song-level player composition, not by any one screen state.
    // Opening lyrics/queue, and rotating into or out of landscape, therefore
    // reuse the same tiny pre-blurred bitmap instead of running a screen-sized
    // effect.
    val ambient = rememberAutoMixAmbient(coverEntry, remoteArt, artworkGate)
    val ambientBlurUrl = remoteArt ?: ambient.incoming?.resolvedUrl
    val blurSeed = ambient.incoming?.blur
    val blurSnapKey = rememberAmbientSnapKey(ambient.snapKey(blurSeed != null))
    val fullArtworkBlurImage = rememberFullArtworkBlurImage(
        imageUrl = ambientBlurUrl,
        artPx = ART_PX,
        seed = blurSeed,
        currentSelectionOnly = ambient.direct != null,
        prepare = playerTheme == PlayerTheme.SIMPLE || landscape || tabletArtworkBackdrop ||
            lyricsOpen || queueOpen || playerPrewarmStage >= 1,
    )
    val blurMix = ambient.mixFor(blurSeed != null)
    val currentFullArtworkBlurImage = rememberUpdatedState(
        blurSeed ?: (if (ambient.cancelled) cachedFullArtworkBlur(ambientBlurUrl) else null) ?: fullArtworkBlurImage,
    )
    val currentBlurMix = rememberUpdatedState(blurMix)
    val currentBlurSnapKey = rememberUpdatedState(blurSnapKey)
    val currentBlurIsOutgoing = rememberUpdatedState(coverEntry == blurMix?.outgoing)
    val directBlur = rememberUpdatedState(ambient.direct != null)
    val fullArtworkBlurContent = remember {
        movableContentOf<Modifier> { backdropModifier ->
            key(currentBlurSnapKey.value) {
                FullArtworkBlurBackdrop(
                    image = currentFullArtworkBlurImage.value,
                    modifier = backdropModifier,
                    mix = currentBlurMix.value,
                    currentIsOutgoing = currentBlurIsOutgoing.value,
                    immediate = directBlur.value,
                )
            }
        }
    }

    // Docking into the mini player — see [PlayerDock]. Both shapes of the
    // player take part: the portrait sleeve morphs into the cover (see the
    // sleeve), the landscape one is carried and scaled onto it (see
    // [landscapeDockPose]).
    val dock = LocalPlayerDock.current
    if (dock != null) {
        // Attached on first placement below rather than here: until then the
        // sheet's window may not have drawn anything, and the mini player's
        // cover is the only artwork on screen.
        DisposableEffect(dock) {
            onDispose { dock.attached = false }
        }
    }
    val dockFrame = remember { DockFrame() }
    // 1 with the player fully open, falling to 0 as the sheet reaches the mini
    // player. Held at 1 — the player exactly as it always was — with no dock,
    // no cover to dock into, or before the sheet's first placement has told
    // this where on screen it is.
    //
    // The sheet's fraction is read first and always, whatever comes of it: the
    // layout and draw blocks calling this are re-run only for the state they
    // read, and one that bailed out before reading it would never hear the
    // sheet move.
    val dockT: () -> Float = {
        if (dock == null) {
            1f
        } else {
            val open = dock.openFraction()
            if (dockFrame.anchor != null && dock.hasMiniArt()) open else 1f
        }
    }
    val docking: () -> Boolean = { dockT() < 1f }
    // The same, for composition: derived, so it recomposes the player twice a
    // trip — as the sheet leaves fully open and as it gets back — rather than
    // on each frame between.
    //
    // What it is for: a clip decoding behind the player while the artwork is
    // flying is work nobody can see — the player is fading out round it — and
    // it was costing frames of exactly the movement the eye is on. Paused for
    // the trip, as for the collapse into the lyrics or the queue; a paused
    // clip keeps its last frame, so nothing blinks.
    val dockMoving by remember { derivedStateOf { docking() } }
    // The rest of the player gets out of the way a little ahead of the artwork,
    // so the cover lands on the bar rather than on a ghost of the player.
    val dockFade: () -> Float = { ((dockT() - DOCK_FADE_LEAD) / (1f - DOCK_FADE_LEAD)).coerceIn(0f, 1f) }

    // The clip's own frame, standing in for it while the sleeve moves — so
    // opening, closing, and collapsing into the lyrics or the queue carry
    // the frame that was on screen rather than swapping to the still cover
    // and back. The clip already holds still for each of these; this is a copy
    // of that held frame, taken as it pauses (see [CanvasArtworkPlayer]'s
    // captureStill) and drawn by the sleeve, which is what actually moves.
    // Kept across the player closing, so the next open starts on it and the
    // clip is started from the same point, taking over unseen when it paints.
    //
    // Not for a full-screen Spotify Canvas: the sleeve is not where that is.
    //
    // Everything below is read where it is drawn, laid out or handed to the
    // clip's view, never here in composition: a still lands a few frames into
    // the movement, and reading it here would recompose this whole screen in
    // the middle of it.
    // The song's clip, not the banner's mounted player: that one is let go of
    // once the lyrics or the queue are up, and the header thumbnail they leave
    // is the still too.
    val stillClip = canvas?.takeIf { !clipFullscreen }
    val stillUrl = stillClip?.url
    fun still(): CanvasStill? = CanvasStills.current?.takeIf { it.url == stillUrl }
    // The moves the still is for. Not the drawers and popups, under which the
    // clip pauses but nothing moves.
    val stillMoving = collapseStarted || dockMoving || lyricsOpen || queueOpen || queueDragging
    // Whether the still is on screen in the clip's place: while it moves, and
    // until the clip has painted the same frame again.
    fun stillTakesOver(): Boolean = still() != null && CanvasStills.fresh &&
        (collapseStarted || dockMoving || lyricsOpen || queueOpen || queueDragging || !canvasRendered)
    // An AutoMix blend the finger is moving: docking the player or pulling the
    // queue up. The live clips pause under it, so the sleeve shows a still of
    // each instead, blending as the mix does, rather than flashing to one cover.
    val queueArtworkMoving by remember { derivedStateOf { queueSlide.floatValue > 0f } }
    val gestureArtwork = dockMoving || (!lyricsOpen && (queueDragging || queueOpen || queueArtworkMoving))
    val gesturePair = pair?.takeIf { it.usesGestureSleeve(gestureArtwork) }
    // The incoming clip's still, taken once it is ready and while the gesture holds.
    fun captureStandby(clip: CanvasArtwork): Boolean {
        val tracks = pair ?: return false
        return gestureArtwork && !collapseDone && tracks.incomingClip?.url == clip.url &&
            tracks.incomingReady && tracks.gestureIncoming == null
    }
    fun retainGestureStill(clip: CanvasArtwork, standby: Boolean, image: ImageBitmap?, position: Long) {
        val tracks = pair ?: return
        if (image == null || canvasPair.visual !== tracks) return
        val still = CanvasStill(clip.url, image, position)
        if (standby) {
            if (tracks.incomingClip?.url == clip.url && tracks.incomingReady) tracks.gestureIncoming = still
        } else if (tracks.pinnedClip?.url == clip.url) {
            tracks.gestureOutgoing = still
        }
    }
    // Promotion keeps the incoming decoder in place. If the gesture still holds,
    // its last frame becomes the ordinary current-clip still.
    SideEffect {
        val captured = promotedCanvas?.gestureIncoming ?: return@SideEffect
        if (gestureArtwork && captured.url == stillUrl) {
            CanvasStills.current = captured
            CanvasStills.fresh = true
        }
        promotedCanvas.gestureIncoming = null
    }
    // A static cover going out under an incoming clip, full bleed: drawn below
    // the hero clip, with the sleeve out of the way, so the clip's reveal shows.
    val staticHeroUnderlay = autoMixFrames?.takeIf { frames ->
        heroMode && heroHeight > 0.dp && pair?.liveIncoming == true && pair.pinnedClip == null &&
            frames.generation == pair.generation && !canvasRetiring && !stillMoving && !overlayOpen.value
    }?.base
    // Non-fullscreen animated artworks now match the hero banner height.
    fun stillBottomPx(): Float = 0f
    // The clip's dissolve, held at the banner's height in pixels — see [clipFadeFraction].
    fun stillFadeFraction(): Float {
        val bottom = stillBottomPx()
        if (bottom <= 0f) return HERO_FADE_FRACTION
        return (with(density) { heroHeight.toPx() } * HERO_FADE_FRACTION / bottom).coerceIn(0f, 1f)
    }
    // Where a clip starts, read once as it mounts — see each — from its still,
    // so the first frame it paints is the one already on screen.
    fun stillAtMount(): CanvasStill? = Snapshot.withoutReadObservation { still() }
    val onStillCaptured: (ImageBitmap?, Long) -> Unit = { image, position ->
        val url = stillClip?.url
        if (image != null && url != null) {
            CanvasStills.current = CanvasStill(url, image, position)
            CanvasStills.fresh = true
        } else {
            CanvasStills.current = null
        }
    }
    val onClipResumed: () -> Unit = { CanvasStills.fresh = false }
    // The sleeve, drawn over the faded player while it docks — see the sleeve.
    val sleeveLayer = rememberGraphicsLayer()

    // The player's own end of the docking, for whichever shape it takes: where
    // it sits on screen, the fade, and the artwork drawn over that fade.
    val dockHost: Modifier = Modifier
        .then(
            if (dock != null) {
                Modifier.onGloballyPositioned { coordinates ->
                    dockFrame.host = coordinates
                    // Where the player would be fully open, on screen: its
                    // position now, less the sheet's offset that placed it
                    // there. Constant for the life of the sheet, and that
                    // plus the offset of any later frame is where the
                    // player is in that frame.
                    //
                    // Measured once, and again only if the player's size
                    // changes: this is called on every frame the sheet
                    // moves, with the same answer each time. Measuring it
                    // each time also walked the artwork back and forth by a
                    // pixel, the sheet rounding its offset its own way.
                    if (dockFrame.anchor != null && dockFrame.anchorFor == coordinates.size) {
                        return@onGloballyPositioned
                    }
                    val offset = dock.offset() ?: return@onGloballyPositioned
                    dockFrame.anchorFor = coordinates.size
                    dockFrame.anchor = coordinates.positionOnScreen() - Offset(0f, offset.toInt().toFloat())
                    if (!dock.attached) dock.attached = true
                }
            } else {
                Modifier
            },
        )
        // Outside the fade below, so the artwork is the one thing on the
        // player that doesn't fade on its way to the bar. Drawn on top of
        // everything while it travels, as the one thing still moving.
        .drawWithContent {
            drawContent()
            if (docking()) {
                translate(dockFrame.portalLeft, dockFrame.portalTop) {
                    val portalScale = dockFrame.portalScale
                    scale(portalScale, portalScale, pivot = Offset.Zero) { drawLayer(sleeveLayer) }
                }
            }
        }
        // Never quite zero while docking. A layer at alpha 0 is skipped
        // outright, children and all — and the sleeve records itself for
        // the draw above from inside it, so for the last stretch of the
        // way home the cover went on being drawn from a stale recording,
        // bigger and higher than the bar's. One step of 255 is nothing to
        // look at and keeps the subtree drawing.
        .graphicsLayer { alpha = if (docking()) dockFade().coerceAtLeast(DOCK_FADE_FLOOR) else 1f }

    // The ⋯ menu's frost for the drawers and popups over the player — see
    // [FrostedPlayerFrame], which records the player for it and draws them
    // beside it. None under "reduce dynamic blur": the panels go opaque, and a
    // recording nothing reads is the cost that setting exists to remove.
    val reportLiveCanvas by rememberUpdatedState(onLiveCanvasChanged)
    LaunchedEffect(spotifyCanvasPresentation) { reportLiveCanvas(spotifyCanvasPresentation) }
    DisposableEffect(Unit) { onDispose { reportLiveCanvas(false) } }
    val reduceDynamicBlur by PlayerSettings.reduceDynamicBlur.collectAsStateWithLifecycle()
    val frostOff = reduceDynamicBlur
    val frost = if (frostOff) null else PlayerPlatform.host.rememberPlayerFrost()
    FrostedPlayerFrame(
        modifier = modifier,
        // Off where a music video is the backdrop: it can go bright under the
        // controls. On over a Canvas: the controls only show with its dim and
        // glass deck up, so the glyphs blend into the blurred, darkened clip.
        // And off everywhere with "Disable blend effects".
        chrome = !disableBlendEffects && !(landscape && videoMode),
        frost = frost,
        live = spotifyCanvasPresentation,
        hazeState = playerHaze,
        popupsOpen = popupsOpen,
        // Not the host's ⋯ menu: that takes its own still, of everything.
        overlayOpen = { overlayOpen.value && !currentMenuOpen() },
        overlays = playerOverlays,
    ) {
        if (landscape && videoMode) {
            Box(modifier = Modifier.fillMaxSize().then(dockHost)) {
                FullscreenVideoPlayer(
                    song = song,
                    isPlaying = isPlaying,
                    artRequest = art.request,
                    rendered = videoRendered,
                    onRenderedChanged = { videoRendered = it },
                    onExitFullscreen = exitFullscreen,
                    onOpenQuality = { showVideoQuality = true },
                    scrubber = {
                        IsolatedPlayerScrubber(
                            song = song,
                            isLoading = isLoading,
                            shown = shown,
                            durationMs = durationMs,
                            audioVersionSwitching = audioVersionSwitching,
                            mixing = mixing,
                            scrubbing = scrub.scrubbing,
                            onScrub = onScrub,
                            onScrubFinished = onScrubFinished,
                        )
                    },
                    transport = {
                        TransportRow(
                            isPlaying = isPlaying,
                            isLoading = isLoading || audioVersionSwitching,
                            previousEnabled = !controlsLocked && (hasPrevious || pastRestartPoint),
                            nextEnabled = !controlsLocked && hasNext,
                            onPrevious = onPrevious,
                            onPlayPause = onPlayPause,
                            onNext = onNext,
                            shuffleEnabled = shuffleEnabled,
                            repeatMode = repeatMode,
                            onToggleShuffle = onToggleShuffle,
                            onCycleRepeat = onCycleRepeat,
                            compact = true,
                        )
                    },
                )
            }
        } else if (landscape) {
            // Paused always wins outright over a scrub in progress — see
            // [ARTWORK_PAUSE_SHRINK_SCALE].
            val landscapeArtScale by animateFloatAsState(
                targetValue = when {
                    !isPlaying -> ARTWORK_PAUSE_SHRINK_SCALE
                    scrub.scrubbing -> ARTWORK_DRAG_SHRINK_SCALE
                    else -> ARTWORK_EXPANDED_SCALE
                },
                animationSpec = tween(durationMillis = ARTWORK_SCALE_DURATION_MS, easing = ArtworkScaleEasing),
                label = "landscapeArtworkScale",
            )
            val panelOpen = lyricsOpen || queueOpen

            // Where the sleeve is drawn this frame on its way to or from the mini
            // player's cover, or null when it can't be worked out.
            //
            // Unlike the portrait sleeve, this one keeps its layout and is carried:
            // it is square and so is the cover, so a move and a scale take it the
            // whole way, with nothing about the picture's crop to re-lay out. It
            // rides as much of the sheet's travel as it can without passing the
            // cover — the same share, for the same reason, as the portrait
            // sleeve's `dockRide`.
            fun landscapeDockPose(): LandscapeDockPose? {
                if (dock == null) return null
                val t = dockT()
                val mini = dock.miniArtOnScreen() ?: return null
                val anchor = dockFrame.anchor ?: return null
                val host = dockFrame.host?.takeIf { it.isAttached } ?: return null
                val sleeve = dockFrame.landscapeArt?.takeIf { it.isAttached } ?: return null
                val offset = (dock.offset() ?: return null).toInt().toFloat()
                val travel = dock.sheetTravel.takeIf { it > 0f } ?: return null
                if (sleeve.size.width <= 0) return null
                val open = Rect(
                    offset = anchor + host.localPositionOf(sleeve, Offset.Zero),
                    size = Size(sleeve.size.width.toFloat(), sleeve.size.height.toFloat()),
                )
                val ride = ((mini.top - open.top) / travel).coerceIn(0f, 1f)
                val rect = lerp(mini, open.translate(0f, offset * ride), t)
                // In the player's own pixels, where it sits this frame.
                return LandscapeDockPose(
                    left = rect.left - anchor.x,
                    top = rect.top - anchor.y - offset,
                    scale = rect.width / open.width,
                )
            }
            // The sleeve's corner as laid out, rounding off into the cover's as it
            // lands. Laid out at full size and drawn scaled, so asked for as the
            // radius that comes out right once it has been scaled.
            val landscapeArtShape: () -> Shape = {
                val t = dockT()
                if (dock == null || t >= 1f) {
                    dockFrame.cornerShape(LANDSCAPE_ART_CORNER)
                } else {
                    val scale = landscapeDockPose()?.scale?.takeIf { it > 0f } ?: 1f
                    dockFrame.cornerShape(lerp(dock.miniArtCorner(), LANDSCAPE_ART_CORNER, t) / scale)
                }
            }

            Box(modifier = Modifier.fillMaxSize().then(dockHost)) {
                LandscapePlayerLayout(
                    pane = when {
                        lyricsOpen -> PlayerPane.Lyrics
                        queueOpen -> PlayerPane.Queue
                        else -> PlayerPane.Main
                    },
                    background = { backgroundModifier ->
                        // The whole screen is the sheets' frost source: there is
                        // no full-bleed banner here to be it instead.
                        fullArtworkBlurContent(backgroundModifier.hazeSource(playerHaze))
                    },
                    artwork = { artworkModifier ->
                        LandscapeArtwork(
                            art = art,
                            autoMixFrames = autoMixFrames,
                            artLoaded = art.loaded,
                            canvas = canvas,
                            canvasPair = pair,
                            canvasRendered = canvasRendered,
                            isPlaying = isPlaying,
                            onCanvasRenderedChange = {
                                canvasRendered = it
                                pair?.reportOutgoing(it)
                            },
                            hideCanvas = staticCanvasMix,
                            hiddenCanvasAlpha = retiringCanvasAlpha,
                            freezeCanvas = freezeOutgoingCanvas,
                            transitionAlpha = { 1f },
                            transitionStill = { null },
                            transitionStillVisible = { false },
                            captureStill = stillMoving,
                            onStillCaptured = onStillCaptured,
                            onClipResumed = onClipResumed,
                            // A clip decoding behind a player on its way to the
                            // bar is work nobody sees — see [dockMoving].
                            pausedForTransition = dockMoving || overlayOpen.value,
                            sleeveShape = landscapeArtShape,
                            // Let go of on the way to the mini player, whose
                            // cover sits flat in its bar.
                            shadowFraction = dockT,
                            modifier = artworkModifier
                                .then(
                                    if (dock != null) {
                                        Modifier.onGloballyPositioned { dockFrame.landscapeArt = it }
                                    } else {
                                        Modifier
                                    },
                                )
                                // While it docks the sleeve is drawn by the player
                                // itself, over everything and outside the player's
                                // fade — see [dockHost] — at the place and size
                                // [landscapeDockPose] gives it.
                                .drawWithContent {
                                    val pose = if (docking()) landscapeDockPose() else null
                                    if (pose != null) {
                                        dockFrame.portalLeft = pose.left
                                        dockFrame.portalTop = pose.top
                                        dockFrame.portalScale = pose.scale
                                        sleeveLayer.record { this@drawWithContent.drawContent() }
                                    } else {
                                        if (docking()) {
                                            // Nowhere to fly to this frame: the
                                            // portal draws nothing rather than a
                                            // stale copy.
                                            dockFrame.portalScale = 0f
                                        }
                                        drawContent()
                                    }
                                }
                                .then(skipSwipeGesture)
                                .graphicsLayer {
                                    // The paused shrink and the swipe nudge are
                                    // let go of on the way, as the portrait
                                    // sleeve's are: the cover does neither.
                                    val t = dockT()
                                    val scale = if (t >= 1f) landscapeArtScale else 1f + (landscapeArtScale - 1f) * t
                                    scaleX = scale
                                    scaleY = scale
                                    val shift = carouselShift()
                                    translationX = if (t >= 1f) shift else shift * t
                                    // Nothing arrives beside this sleeve, so it gives way as it goes.
                                    alpha = (1f - abs(shift) / infoTransition.width.coerceAtLeast(1f)).coerceIn(0f, 1f)
                                }
                                // With a panel up the sleeve is the way back to
                                // the player, as the portrait thumbnail is.
                                .clickable(
                                    enabled = panelOpen,
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                ) {
                                    queueOpen = false
                                    closeLyrics()
                                },
                        ) {
                            // The stats belong to the player, not to the sleeve, so
                            // they leave it along with the rest of the player.
                            SleeveNerdStats(
                                song = song,
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(horizontal = 10.dp, vertical = 8.dp)
                                    // Faded with the player rather than flown with
                                    // the sleeve: the cover in the bar has none.
                                    .graphicsLayer { alpha = if (panelOpen) 0f else dockFade() },
                            )
                        }
                    },
                    actions = playerActions,
                    mainPane = { compact ->
                        LandscapeMainPane(
                            compact = compact,
                            caption = if (hideSongStatus) null else playbackOriginText(song, playedBy),
                            onOpenCaption = openPlaybackOrigin,
                            credits = {
                                LandscapeCredits(
                                    song = song,
                                    infoTransition = infoTransition,
                                    signedIn = signedIn,
                                    localLikes = localLikes,
                                    likeStatus = likeStatus,
                                    showRevertCue = showRevertCue,
                                    onToggleLike = onToggleLike,
                                    onOpenMenu = onOpenMenu,
                                    onOpenAlbum = onOpenAlbum,
                                    onOpenArtist = onOpenArtist,
                                    onHoldLike = onHoldLike,
                                )
                            },
                            lyricStrip = if (lyricStripEnabled) {
                                {
                                    CurrentLyricStrip(
                                        lines = lyricsTranslation.displayedLyrics,
                                        trackKey = song.videoId,
                                        playhead = lyricsPlayhead,
                                        isPlaying = isPlaying && position.advancing,
                                        durationMs = durationMs,
                                        lyricsUnavailable = lyricsUnavailable,
                                        loadingText = lyricsLoadingText,
                                        onClick = openLyrics,
                                    )
                                }
                            } else {
                                null
                            },
                            scrubber = {
                                IsolatedPlayerScrubber(
                                    song = song,
                                    isLoading = isLoading,
                                    shown = shown,
                                    durationMs = durationMs,
                                    audioVersionSwitching = audioVersionSwitching,
                                    mixing = mixing,
                                    scrubbing = scrub.scrubbing,
                                    onScrub = onScrub,
                                    onScrubFinished = onScrubFinished,
                                )
                            },
                            transport = {
                                TransportRow(
                                    isPlaying = isPlaying,
                                    isLoading = isLoading || audioVersionSwitching,
                                    previousEnabled = !controlsLocked &&
                                        (hasPrevious || pastRestartPoint),
                                    nextEnabled = !controlsLocked && hasNext,
                                    onPrevious = onPrevious,
                                    onPlayPause = onPlayPause,
                                    onNext = onNext,
                                    shuffleEnabled = shuffleEnabled,
                                    repeatMode = repeatMode,
                                    onToggleShuffle = onToggleShuffle,
                                    onCycleRepeat = onCycleRepeat,
                                    compact = compact,
                                )
                            },
                            volume = if (hideVolumeBar) {
                                null
                            } else {
                                {
                                    VolumeRow(
                                        value = { volume.level.value },
                                        onValueChange = onVolumeChange,
                                        onValueChangeFinished = onVolumeChangeFinished,
                                    )
                                }
                            },
                        )
                    },
                    lyricsPane = {
                        LandscapeLyricsPane(
                            hasLyrics = lyricsTranslation.displayedLyrics.isNotEmpty(),
                            placeholder = if (lyricsUnavailable) {
                                stringResource(Res.string.lyrics_not_available)
                            } else {
                                lyricsLoadingText
                            },
                            status = lyricsTranslation.status,
                            onStatusClick = { showLyricsProviders = true },
                            picking = lyricPicker.picking,
                            pickBar = {
                                LyricsPickBar(
                                    shareEnabled = lyricPicker.picks.isNotEmpty() &&
                                        !lyricPicker.overBudget,
                                    onCancel = lyricPicker.cancel,
                                    onShare = lyricPicker.share,
                                    hazeState = playerHaze,
                                )
                            },
                            romanizationToggle = {
                                RomanizationToggleButton(
                                    state = lyricsTranslation.romanizationState,
                                    showingRomanization = lyricsTranslation.showingRomanization,
                                    enabled = !lyrics.isNullOrEmpty(),
                                    onClick = lyricsTranslation.toggleRomanization,
                                )
                            },
                            translationToggle = {
                                TranslationToggleButton(
                                    state = lyricsTranslation.translationState,
                                    showingTranslation = lyricsTranslation.showingTranslation,
                                    enabled = !lyrics.isNullOrEmpty(),
                                    onClick = lyricsTranslation.toggleTranslation,
                                )
                            },
                        ) { panelModifier ->
                            LyricsTranslationMotion(
                                trigger = lyricsTranslation.transition,
                                reduceMotion = lyricsTranslation.reduceMotion,
                                modifier = panelModifier,
                            ) { particleProgress ->
                                // [controlsOpen] is a constant `true`: that flag
                                // exists because the portrait player hides its
                                // transport behind the lyrics and needs a tap to
                                // bring it back. Here there is nothing hidden for
                                // a tap to reveal, and leaving the reveal gesture
                                // armed would only eat taps meant for the lines.
                                LyricsPanel(
                                    lines = lyrics.orEmpty(),
                                    subLines = lyricsTranslation.subLines,
                                    trackKey = song.videoId,
                                    playhead = lyricsPlayhead,
                                    looking = !lyricsUnavailable,
                                    isPlaying = isPlaying && position.advancing,
                                    onSeekToLine = seekToLyric,
                                    controlsOpen = true,
                                    onRevealControls = {},
                                    onHideControls = {},
                                    translationProgress = particleProgress,
                                    canPick = lyricsShareEnabled,
                                    picking = lyricPicker.picking,
                                    picked = lyricPicker.picks,
                                    onPickLine = lyricPicker.pick,
                                    onTogglePick = lyricPicker.toggle,
                                    centerFocus = true,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                        }
                    },
                    queuePane = {
                        InlineQueue(
                            queue = queue,
                            currentIndex = queueIndex,
                            autoplayEnabled = autoplayEnabled,
                            controlsLocked = controlsLocked,
                            hazeState = queueHaze,
                            onJumpTo = onJumpTo,
                            onRemove = onRemoveFromQueue,
                            onMove = onMoveInQueue,
                            onClear = onClearQueue,
                            onSongMenu = onQueueSongMenu,
                            onSwipeToQueue = onQueueSwipeToQueue,
                            gesturesEnabled = queueOpen && !lyricsOpen,
                            undoNotice = queueUndoNotice,
                            selection = queueSelection,
                            onBulkAction = onQueueBulkAction,
                            onRemoveSelected = onQueueRemoveEntries,
                            onAddAllToPlaylist = onQueueAddAllToPlaylist,
                            onDragActiveChange = onQueueDragActiveChange,
                            modifier = Modifier.fillMaxSize(),
                            playbackControls = queuePlaybackControls,
                        )
                    },
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .onSizeChanged { playerBounds = it }
                    .then(dockHost)
                    .background(Color.Black),
            ) {
                // Three themes, one rule between them: a full-screen Spotify Canvas
                // is its own backdrop until a panel opens.
                //
                // Simple: the blurred still cover the lyrics and queue use, under the
                // main player as well — square or portrait clip, or still art. The
                // banner and the clip each feather their own bottom edge into it.
                // It is one image blurred once per song off the main thread, so
                // nothing here is re-blurred while the player opens, closes or
                // collapses, or while a clip plays over it.
                //
                // Legacy mesh is the whole backdrop on every page, so the lyrics and
                // queue panels must not crossfade the blurred artwork over it.
                //
                // Default: the artwork's own mesh under the main player, with the
                // blurred cover fading in over it for the lyrics and queue, which
                // have no sleeve for a mesh to carry on from.
                val spotifyCanvasFullyCovered by remember {
                    derivedStateOf { spotifyCanvasPresentation && canvasCover.floatValue >= 0.999f }
                }
                val canBlur = !reduceDynamicBlur && renderEffectBlurSupported

                // Whether a blur-based style is active (Simple theme, open subviews, or tablet mode)
                val isBlurStyleActive = (playerTheme == PlayerTheme.SIMPLE || lyricsOpen || queueOpen || tabletArtworkBackdrop) &&
                    !spotifyCanvasFullyCovered

                // Animate blur intensity between styles and subviews for a clean, continuous transition
                val targetBlurRadius = when {
                    !canBlur -> 0.dp
                    isBlurStyleActive -> 32.dp
                    else -> 0.dp
                }
                val animatedBlurRadius by animateDpAsState(
                    targetValue = targetBlurRadius,
                    animationSpec = tween(durationMillis = 400, easing = FastOutSlowInEasing),
                    label = "styleTransitionBlurRadius",
                )

                val artworkMeshBackdrop = !tabletArtworkBackdrop && playerTheme == PlayerTheme.DEFAULT
                val defaultMeshTargetAlpha = if (
                    artworkMeshBackdrop && !spotifyCanvasFullyCovered &&
                    !lyricsOpen && !queueOpen
                ) 1f else 0f

                val legacyMeshTargetAlpha = if (
                    !tabletArtworkBackdrop && !spotifyCanvasFullyCovered &&
                    playerTheme == PlayerTheme.LEGACY && !lyricsOpen && !queueOpen
                ) 1f else 0f

                val fullArtworkBlurTargetAlpha = if (
                    isBlurStyleActive && (tabletArtworkBackdrop || fullArtworkBlurImage != null)
                ) 1f else 0f

                val defaultMeshAlpha by animateFloatAsState(
                    targetValue = defaultMeshTargetAlpha,
                    animationSpec = tween(durationMillis = 400, easing = FastOutSlowInEasing),
                    label = "defaultMeshAlpha",
                )

                val legacyMeshAlpha by animateFloatAsState(
                    targetValue = legacyMeshTargetAlpha,
                    animationSpec = tween(durationMillis = 400, easing = FastOutSlowInEasing),
                    label = "legacyMeshAlpha",
                )

                val fullArtworkBackdropAlpha by animateFloatAsState(
                    targetValue = fullArtworkBlurTargetAlpha,
                    animationSpec = tween(durationMillis = 400, easing = FastOutSlowInEasing),
                    label = "fullArtworkBackdropCrossfade",
                )

                Box(Modifier.fillMaxSize().recordBackdrop(backdropLayer)) {
                    if (legacyMeshAlpha > 0.001f) {
                        // v1.5's backdrop, restored verbatim: no seam, because the blobs
                        // are not anchored to anything on screen — they fill the player and
                        // the artwork simply sits on top of them. Keyed on the track, so
                        // they drift when the player opens and on every skip, then rest.
                        LegacyMeshBackdrop(
                            imageUrl = meshArt,
                            canvasFrame = { meshFrame },
                            trackKey = song.videoId,
                            ambient = ambient,
                            entry = coverEntry,
                            canvasKey = meshClipKey,
                            modifier = Modifier
                                .graphicsLayer { alpha = legacyMeshAlpha }
                                .then(
                                    if (canBlur && animatedBlurRadius > 0.dp) {
                                        Modifier.blur(animatedBlurRadius)
                                    } else Modifier,
                                ),
                        )
                    }
                    if (defaultMeshAlpha > 0.001f) {
                        PlayerMeshBackdrop(
                            trackKey = song.videoId,
                            imageUrl = meshArt,
                            canvasFrame = { meshFrame },
                            seamTarget = {
                                if (staticHeroMode) heroHeight else 0.dp
                            },
                            alpha = { defaultMeshAlpha },
                            sharedProgress = { swap.alpha },
                            ambient = ambient,
                            entry = coverEntry,
                            canvasKey = meshClipKey,
                            snap = infoTransition.carries(song),
                            modifier = (
                                if (canBlur && animatedBlurRadius > 0.dp) {
                                    Modifier.blur(animatedBlurRadius)
                                } else Modifier
                                ).graphicsLayer {
                                    // Slides out with the swipe, the neighbour's riding in beside it.
                                    translationX = infoTransition.currentShift(song) * infoTransition.width
                                },
                        )
                        SwipeNeighbourBackdrop(
                            transition = infoTransition,
                            song = song,
                            seamTarget = { if (staticHeroMode) heroHeight else 0.dp },
                            modifier = if (canBlur && animatedBlurRadius > 0.dp) {
                                Modifier.blur(animatedBlurRadius)
                            } else Modifier,
                        )
                    }
                    if (fullArtworkBackdropAlpha > 0.001f) {
                        fullArtworkBlurContent(
                            Modifier.graphicsLayer { alpha = fullArtworkBackdropAlpha },
                        )
                    }
                }

                // Mount once, behind the controls. A known portrait aspect changes the
                // invisible view to full-player bounds before its first frame is shown.
                if (heroMode && heroHeight > 0.dp) {
                    val outgoingClip = heroClipMounted
                    val incomingClip = pair?.incomingClip?.takeIf { !collapsePastHalf && fullBleedArt }
                    if (staticHeroUnderlay != null && pair != null) {
                        DecodedCover(
                            staticHeroUnderlay,
                            Modifier
                                .align(Alignment.TopStart)
                                .fillMaxWidth()
                                .height(heroHeight)
                                .graphicsLayer { translationX = carouselShift() * (1f - p()) }
                                .graphicsLayer {
                                    alpha = outgoingArtworkTailAlpha(pair.standbyOpacity())
                                    compositingStrategy = CompositingStrategy.Offscreen
                                }
                                .artworkBottomFade({ 1f }, { HERO_FADE_FRACTION })
                                .hazeSource(playerHaze),
                        )
                    }
                    CanvasPresentationHost(outgoingClip, incomingClip) { clip, standby ->
                        val stillStart = remember(clip.url) { if (standby) null else stillAtMount() }
                        CanvasArtworkPlayer(
                            canvas = clip,
                            isPlaying = isPlaying,
                            pausedForTransition = lyricsOpen || queueOpen || queueDragging ||
                                collapseStarted || dockMoving || (overlayOpen.value && !clipFullscreen) ||
                                (standby && pair?.started != true) || (!standby && freezeOutgoingCanvas),
                            contentMode = CanvasContentMode.CROP,
                            alignPortraitTop = false,
                            onAspectRatioChanged = { reportClipAspect(clip.url, standby, it) },
                            portraitRevealBounds = playerBounds,
                            presentationAlpha = {
                                if (gesturePair != null || stillTakesOver()) 0f
                                else if (standby) (1f - 2f * p()).coerceIn(0f, 1f) * dockFade()
                                else if (staticCanvasMix) {
                                    (if (clip.url == retiringCanvas?.url) retiringCanvasAlpha() else 0f) *
                                        (1f - 2f * p()).coerceIn(0f, 1f) * dockFade()
                                }
                                else (1f - 2f * p()).coerceIn(0f, 1f) * dockFade()
                            },
                            resumeDelayMs = 0L,
                            startPositionMs = stillStart?.positionMs ?: 0L,
                            revealInstantly = standby || stillStart != null,
                            opaqueUnderCover = !standby && staticHeroMode && !clipFullscreen &&
                                (art.loaded || swap.under != null) && !collapseStarted && !dockMoving,
                            captureStill = if (standby) captureStandby(clip) else !staticCanvasMix && stillMoving &&
                                (!clipFullscreen || (gesturePair != null && gesturePair.gestureOutgoing == null)),
                            onStillCaptured = { image, position ->
                                if (standby || clipFullscreen) retainGestureStill(clip, standby, image, position)
                                else onStillCaptured(image, position)
                            },
                            onResumed = {
                                if (standby) pair?.gestureIncoming = null
                                else if (clipFullscreen) pair?.gestureOutgoing = null
                                else onClipResumed()
                            },
                            onRenderedChanged = {
                                if (standby) pair?.reportIncoming(it) else {
                                    canvasRendered = it
                                    pair?.reportOutgoing(it)
                                }
                            },
                            nowPlaying = true,
                            organicReveal = if (standby) pair?.standbyReveal(!stillMoving && !collapseStarted) else null,
                            frameCapturePx = if (!standby && tintsOffClip && !clipFullscreen && !tabletArtworkBackdrop) {
                                CANVAS_FRAME_CAPTURE_PX
                            } else {
                                0
                            },
                            onFrameCaptured = {
                                if (!standby && !clipFullscreen && !tabletArtworkBackdrop &&
                                    !lyricsOpen && !queueOpen && !queueDragging
                                ) canvasFrame = it
                            },
                            refreshFrameEveryMs = if (
                                standby || clipFullscreen || tabletArtworkBackdrop || lyricsOpen || queueOpen ||
                                queueDragging || dockMoving
                            ) {
                                null
                            } else {
                                meshRefreshMs
                            },
                            onCoverChanged = { if (!standby && clip.url == canvas?.url) canvasCover.floatValue = it },
                            bottomFade = if (clipFullscreen) 0f else HERO_FADE_FRACTION,
                            bottomFadeEndPx = null,
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .then(
                                    if (clipFullscreen) Modifier.fillMaxSize()
                                    else Modifier.fillMaxWidth().height(heroHeight),
                                )
                                .graphicsLayer { translationX = carouselShift() * (1f - p()) }
                                .hazeSource(playerHaze),
                        )
                    }
                    // The neighbour's cover as a banner, riding in as the current one leaves.
                    run {
                        SwipeNeighbourSleeve(
                            transition = infoTransition,
                            song = song,
                            start = { 0.dp },
                            top = { 0.dp },
                            size = { heroHeight },
                            fillWidth = true,
                            bottomFade = true,
                            shape = androidx.compose.ui.graphics.RectangleShape,
                            visibility = { (1f - p() * 2f).coerceIn(0f, 1f) },
                            modifier = Modifier.align(Alignment.TopStart),
                        )
                    }
                    val incomingHero = autoMixFrames?.incoming
                    if (gesturePair == null && incomingHero != null && pair?.liveOutgoing == true && !pair.liveIncoming && !collapsePastHalf) {
                        Box(
                            Modifier
                                .align(Alignment.TopStart)
                                .fillMaxWidth()
                                .height(heroHeight)
                                .graphicsLayer { alpha = (1f - 2f * p()).coerceIn(0f, 1f) * dockFade() },
                        ) {
                            AutoMixIncomingStill(incomingHero, pair::reveal, pair.generation)
                        }
                    }
                }

                // This transparent top gradient is always present while the modal
                // player owns the system bar. Its opacity follows the actual top-band
                // artwork, rather than changing the status-bar glyph colour per cover.
                // A subview replaces that hero with the blurred artwork backdrop, so it gets
                // only a modest floor rather than an opaque status-bar surface.
                val playerSubviewOpen = lyricsOpen || queueOpen || lyricsOffsetOpen ||
                    showAudioPipeline || showCast || showAudioOutput || showVideoQuality || showLyricsProviders ||
                    showListenTogetherMembers || lyricsShare != null
                val topGradientAlpha = if (playerSubviewOpen) {
                    maxOf(artworkStatusScrimAlpha, SUBVIEW_STATUS_SCRIM_MIN_ALPHA)
                } else {
                    artworkStatusScrimAlpha
                }

                val steps = 8
                val gradientColors = remember(topGradientAlpha) {
                    List(steps) { index ->
                        val progress = index / (steps - 1).toFloat()
                        val factor = (1f - progress).toDouble().pow(1.5).toFloat()
                        Color.Black.copy(alpha = topGradientAlpha * factor)
                    }
                }
                val topScrimBrush = remember(gradientColors) {
                    Brush.verticalGradient(gradientColors)
                }
                // Painted by the handle strip rather than laid out here — see there.

                if (clipPortrait && canvasAspect < PORTRAIT_SCRIM_MAX_ASPECT) {
                    // A clip tall enough to run on under the controls stays visible
                    // through them; a plain scrim protects text and touch targets
                    // without erasing the video. A 3:4 cover has stopped by then.
                    Box(
                        Modifier.matchParentSize()
                            .graphicsLayer {
                                alpha = canvasCover.floatValue * (1f - 2f * p()).coerceIn(0f, 1f) * dockFade()
                            }
                            .background(PortraitClipScrim),
                    )
                }

                // Spotify Canvas keeps its pixels sharp across the whole phone. Pure
                // glass blur belongs only under the temporary lower control deck,
                // above the video. Driven directly by [canvasCover] and [playerDeckReveal]
                // so the glass dissolves in smoothly without sliding when transitioning
                // from the static cover, and slides in exact lockstep with the deck
                // when the controls collapse or expand.
                val spotifyCanvasActive by remember {
                    derivedStateOf {
                        spotifyCanvasFullscreen && (canvasRendered || canvasCover.floatValue > 0.001f)
                    }
                }
                val spotifyDeckShowing by remember {
                    derivedStateOf { playerDeckReveal.value > 0.001f }
                }
                if (spotifyCanvasActive && spotifyDeckShowing) {
                    val reveal = playerDeckReveal.value.coerceIn(0f, 1f)
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .fillMaxHeight(0.56f)
                            .graphicsLayer {
                                alpha = (canvasCover.floatValue * reveal * dockFade()).coerceIn(0f, 1f)
                                translationY = (1f - reveal) * size.height
                            }
                            // No blur under the buttons over a full-bleed vertical clip:
                            // the deck is only a faint darkening, enough to keep white
                            // UI legible on a light frame and no more.
                            .background(
                                Brush.verticalGradient(
                                    0.00f to Color.Transparent,
                                    SPOTIFY_DECK_TOP_FADE_FRACTION to Color.Black.copy(alpha = 0.22f),
                                    1.00f to Color.Black.copy(alpha = 0.34f),
                                ),
                            ),
                    )
                    // While the control deck is up, the whole Canvas gets only a minimal
                    // dim, so white controls and text stay readable on a light clip.
                    Box(
                        Modifier.matchParentSize()
                            .graphicsLayer {
                                val reveal = playerDeckReveal.value.coerceIn(0f, 1f)
                                alpha = (0.10f * canvasCover.floatValue * reveal * dockFade()).coerceIn(0f, 0.10f)
                            }
                            .background(Color.Black),
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(stableStatusBarInsets())
                        .navigationBarsPadding()
                        // Observe unclaimed taps across the whole Canvas. Buttons and
                        // the compact metadata row consume their own taps first; empty
                        // video above or below them toggles the lower deck either way.
                        .toggleSpotifyCanvasControlsOnTap(
                            enabled = spotifyCanvasPresentation && !mixing,
                            onToggle = { spotifyCanvasControlsOpen = !spotifyCanvasControlsOpen },
                        )
                        .then(skipSwipeGesture),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    // The only strip that passes drags through to the sheet, so the
                    // player closes from the handle and the space around it — not from
                    // a stray downward swipe on the artwork or the controls.
                    //
                    // Drawn above the column under it, and the status-bar scrim with
                    // it: the full-bleed sleeve lives in that column and runs up behind
                    // both, and the handle, the caption and the scrim all belong on
                    // top of the artwork. The scrim reaches up past the strip's own
                    // top to the screen's, the band it always covered.
                    Box(
                        modifier = Modifier
                            .zIndex(1f)
                            .fillMaxWidth()
                            .height(topStrip)
                            .drawBehind {
                                // Translated rather than offset: the gradient is laid
                                // out from the canvas origin, not from the rect's.
                                val above = statusBarTop.toPx()
                                translate(top = -above) {
                                    drawRect(
                                        brush = topScrimBrush,
                                        size = Size(size.width, size.height + above),
                                    )
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (modernPlayerStyle) {
                            // Modern portrait style shows "Playing from" in the bottom
                            // PlayerBottomRow, so the top strip holds only the centered drag handle.
                            Box(
                                Modifier
                                    .align(Alignment.Center)
                                    .width(38.dp)
                                    .height(5.dp)
                                    .graphicsLayer { alpha = spotifyChromeAlpha }
                                    .shadow(2.dp, RoundedCornerShape(3.dp), clip = false)
                                    .clip(RoundedCornerShape(3.dp))
                                    .additiveChrome(LocalPlayerChrome.current)
                                    .background(chromeWhite(0.70f)),
                            )
                        } else {
                            // While the origin caption is present the handle belongs at
                            // the top of the strip. As lyrics or the queue replace the
                            // album-cover player, it glides into the now-empty strip's
                            // vertical centre alongside the caption's fade.
                            Box(
                                Modifier
                                    .align(Alignment.TopCenter)
                                    .offset {
                                        IntOffset(
                                            x = 0,
                                            y = lerp(
                                                6.dp,
                                                (topStrip - 5.dp).coerceAtLeast(0.dp) / 2,
                                                p(),
                                            ).roundToPx(),
                                        )
                                    }
                                    .width(38.dp)
                                    .height(5.dp)
                                    .graphicsLayer { alpha = spotifyChromeAlpha }
                                    .shadow(2.dp, RoundedCornerShape(3.dp), clip = false)
                                    .clip(RoundedCornerShape(3.dp))
                                    .additiveChrome(LocalPlayerChrome.current)
                                    .background(chromeWhite(0.70f)),
                            )
                            // [p] is the shared album-to-panel transition. Keeping this in
                            // composition until its final frame gives the caption a real
                            // fade on both entry and exit, but removes its click target
                            // entirely once lyrics or the queue owns the player.
                            if (!hideSongStatus) {
                                WhileShown({ !collapseAlmostDone }) {
                                    PlaybackOriginCaption(
                                        text = playbackOriginText(song, playedBy),
                                        onClick = openPlaybackOrigin,
                                        textAlign = TextAlign.Center,
                                        contentPadding = PaddingValues(start = PLAYER_GUTTER, end = PLAYER_GUTTER, bottom = 1.dp),
                                        modifier = Modifier
                                            .align(Alignment.BottomCenter)
                                            .graphicsLayer { alpha = (1f - p()) * spotifyChromeAlpha },
                                    )
                                }
                            }
                        }
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            // Swallow vertical drags before the sheet can read them as
                            // "dismiss me". Children that scroll consume first, so the
                            // lists are unaffected. This sits outside the side padding
                            // on purpose: inside it, the two gutters were left as bare
                            // sheet, and a swipe that strayed into one closed the whole
                            // player instead of scrolling the lyrics or the queue.
                            //
                            // With one hole in it, and where that hole is depends on
                            // which screen of the player is up:
                            //
                            //  * The main player — the artwork-and-credits block. Down is
                            //    left unconsumed for the sheet to dismiss with, so the
                            //    player closes from the picture as well as from the
                            //    handle; up is taken here and drags the queue in.
                            //  * The queue or the lyrics — the header those panels sit
                            //    below, and nothing else. Down closes the player, up does
                            //    nothing: there is no sleeve left to pull away from.
                            //
                            // The header is worked out from the state rather than read
                            // off the sleeve, which is the whole point of doing it here:
                            // the sleeve is still on its way for [QUEUE_TRAVEL_MS] after
                            // the queue opens, and a hole that waited for it spent that
                            // half second lying across a list the finger was already
                            // scrolling.
                            .onGloballyPositioned { dismissBandSpace = it }
                            .pointerInput(showAudioPipeline, showCast, panelScrolling) {
                                if (showAudioPipeline || showCast || panelScrolling) return@pointerInput
                                awaitEachGesture {
                                    // Unconsumed on purpose, as the blanket version was:
                                    // the collapsed sleeve's own clickable — the way back
                                    // out of the queue — has taken the press by the time
                                    // an ancestor sees it.
                                    val down = awaitFirstDown(requireUnconsumed = false)
                                    val space = dismissBandSpace
                                    val y = space?.localToRoot(down.position)?.y
                                        ?: down.position.y
                                    // A panel is up from the moment it is asked for to
                                    // the moment the sleeve has finished growing back —
                                    // never mind where the sleeve is in between.
                                    val panelUp = queueOpen || lyricsOpen ||
                                        queueSlide.floatValue > 0.01f
                                    val bandTop: Float
                                    val bandBottom: Float
                                    if (panelUp) {
                                        bandTop = space?.positionInRoot()?.y ?: 0f
                                        bandBottom = bandTop +
                                            (ART_BOX_TOP_PAD + HEADER_HEIGHT).toPx()
                                    } else {
                                        bandTop = dismissBandTop
                                        bandBottom = dismissBandBottom
                                    }
                                    if (y >= bandTop && y <= bandBottom) {
                                        if (!panelUp) {
                                            dragQueueIn(
                                                down = down,
                                                travel = bandBottom - bandTop -
                                                    HEADER_HEIGHT.toPx(),
                                                slide = queueSlide,
                                                onHold = { queueDragging = it },
                                                onSettle = { open ->
                                                    if (open != queueOpen) {
                                                        haptics.play(
                                                            if (open) Haptic.Expand else Haptic.Tap,
                                                        )
                                                        if (open) queueControlsOpen = true
                                                        queueOpen = open
                                                    }
                                                    queueReleased++
                                                },
                                            )
                                        }
                                        return@awaitEachGesture
                                    }
                                    // A down already taken means the sheet grabbed it
                                    // while "settling" after a scroll (see
                                    // guardSheetFromContentTouches), and the guard is
                                    // about to hand it back to the list under the
                                    // finger. Holding it here would strand that list
                                    // mid-handback, and the list would never scroll.
                                    if (down.isConsumed) return@awaitEachGesture
                                    // What detectVerticalDragGestures does, minus the
                                    // callbacks: cross the slop, then hold the gesture
                                    // to the end so nothing downstream of the first
                                    // event reaches the sheet either.
                                    //
                                    // The axis is the one rule of [PLAYER_SIDEWAYS_DOMINANCE]: a drag
                                    // that is more sideways than that belongs to the skip swipe above,
                                    // which takes it in the same event, so neither this nor the sheet
                                    // ever sees a vertical claim on a swipe that leans a little down.
                                    val slop = viewConfiguration.touchSlop
                                    var drag: PointerInputChange? = null
                                    while (drag == null) {
                                        val change = awaitPointerEvent().changes
                                            .firstOrNull { it.id == down.id } ?: return@awaitEachGesture
                                        if (!change.pressed || change.isConsumed) return@awaitEachGesture
                                        val moved = change.position - down.position
                                        if (abs(moved.x) < slop && abs(moved.y) < slop) continue
                                        val sideways = abs(moved.x) >= abs(moved.y) * PLAYER_SIDEWAYS_DOMINANCE
                                        if (sideways && skipStartsAtRootY(y)) return@awaitEachGesture
                                        if (abs(moved.y) < slop) continue
                                        change.consume()
                                        drag = change
                                    }
                                    verticalDrag(drag.id) { it.consume() }
                                }
                            }
                            .padding(horizontal = PLAYER_GUTTER),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                    // ---- Top and centre: artwork, then the credits ----
                    // Everything that changes between the artwork and the queue lives
                    // in this one weighted box, so the controls below it never move.
                    // Height the artwork block below turns out not to need, spent by the
                    // controls at the foot of the screen. Filled in from inside the box,
                    // where the sleeve's real size is known; see [lastControlSpread].
                    var controlSpread by remember { mutableStateOf(lastControlSpread) }
                    BoxWithConstraints(
                        modifier = Modifier
                            .weight(1f)
                            .widthIn(max = PLAYER_MAX_WIDTH)
                            .fillMaxWidth()
                            .padding(top = ART_BOX_TOP_PAD, bottom = 10.dp),
                    ) {
                        if (playerDeckSettledOpen && !lyricsOpen && !queueOpen &&
                            maxHeight != spotifyCanvasExpandedTopHeight
                        ) {
                            SideEffect { spotifyCanvasExpandedTopHeight = maxHeight }
                        }
                        // Use the settled expanded top height whenever the lower deck is
                        // collapsed or mid-slide so the artwork, title and hero banner
                        // never bounce or resize while the deck moves.
                        val effectiveMaxHeight = if (!playerDeckSettledOpen && spotifyCanvasExpandedTopHeight > 0.dp) {
                            spotifyCanvasExpandedTopHeight
                        } else {
                            maxHeight
                        }
                        // The height this box would have if the controls at the foot of
                        // the screen were at their natural size. They aren't: they are
                        // holding [controlSpread] of extra gap, which came out of here,
                        // so adding it back cancels the only thing down there that
                        // depends on what is decided up here.
                        //
                        // The sleeve and the slack below are both worked out from this
                        // rather than from the box as it actually stands, and that is
                        // what keeps the hand-off from creeping. Measured off the real
                        // height, granting the gaps 20dp came back as a box 20dp
                        // shorter and read as a *further* 20dp going spare — so any
                        // moment the controls were briefly shorter than usual (a track
                        // change, where the lyric strip drops back to its loading line,
                        // or coming back from the lyrics panel, where the strip is
                        // rebuilt from scratch) was pocketed for good. The gaps
                        // ratcheted open a little at a time and the sleeve paid for it.
                        val roomy = effectiveMaxHeight + controlSpread
                        // The sleeve is square, so it is bounded by whichever of the
                        // two axes runs out first: the player's width on a phone, or —
                        // on a tablet, where there is width to spare — the height left
                        // over once the credits row and the gap above it have had
                        // theirs. Sizing it off the width alone is what pushed the
                        // credits down across the scrubber on anything but a phone.
                        val wantArt = minOf(maxWidth, roomy - ART_TITLE_GAP - HEADER_HEIGHT)
                        // Held to what the box has actually got, for the single frame it
                        // takes the gaps below to catch up with a change in their own
                        // height: a sleeve a few dp under for one frame is a better
                        // failure than a credits row overhanging the lyric strip.
                        val fullArt = minOf(wantArt, effectiveMaxHeight - ART_TITLE_GAP - HEADER_HEIGHT)
                            .coerceAtLeast(THUMB_SIZE)
                        // What's left over once the sleeve, the gap and the credits have
                        // had theirs. A few dp on a phone; the better part of a
                        // centimetre on anything taller, and since the group is centred,
                        // half of it used to land between the credits and the lyric strip
                        // as one wide hole in the middle of the controls.
                        val slack = (roomy - wantArt - ART_TITLE_GAP - HEADER_HEIGHT)
                            .coerceAtLeast(0.dp)
                        // Handed to the two gaps around the transport row instead, which
                        // is where a tall screen should be doing its breathing.
                        //
                        // Assigned, not added to: [slack] is stated in terms the spread
                        // cannot move, so this is the whole answer in one step, and it
                        // gives the room back just as readily when the controls grow
                        // into it again.
                        //
                        // The settled spread is retained while either panel is up. It is
                        // part of the controls' footprint, not part of the artwork, and
                        // removing it only for lyrics made the half-player jump shorter
                        // at the exact moment the sleeve started collapsing.
                        //
                        // Granted in whole even pixels, and only when it actually moves.
                        // This is a measurement feeding the layout it was measured from,
                        // and [roomy] cancels that by adding the grant back — but only if
                        // this pass's [maxHeight] already reflects the grant about to be
                        // written, which needs the Column above to have re-measured the
                        // controls at that grant already. It doesn't always have: on some
                        // aspect ratios
                        // the cancellation lands a pass late, the grant overshoots, the
                        // next pass corrects past it the other way, and the two chase
                        // each other through the same handful of values forever instead
                        // of settling — a full-amplitude standing oscillation, not the
                        // single-pixel shiver this rounding alone was built to absorb.
                        // See [granted] below for the fix.
                        // Do not feed transitional artwork measurements back into the controls.
                        // The settled player's spread is retained throughout the return animation.
                        // Spotify's compact Canvas state removes the entire deck, making this
                        // weighted box much taller. That newly empty space is not control slack:
                        // recording it here inflated both transport gaps when a queue swipe
                        // brought the deck back. Only measure while the deck is actually present.
                        val controlDeckIsMeasured = playerDeckSettledOpen
                        // The panels asked about first, so a collapse on its way in
                        // — whose sleeve leaves rest on its first frame — isn't
                        // listened for here at all.
                        if (!lyricsOpen && !queueOpen && !queueDragging && collapseAtRest && controlDeckIsMeasured) {
                            val target = with(density) {
                                val half = slack
                                    .coerceAtMost(CONTROL_GAP_SPREAD_MAX * 2)
                                    .toPx()
                                    .div(2f)
                                    .roundToInt()
                                (half * 2).toDp()
                            }
                            // Stepped towards [target] rather than jumped there in one
                            // grant, so a late cancellation (see above) decays instead of
                            // standing: still one pass to settle when the cancellation
                            // does land on time, and a fast-converging approach rather
                            // than a full-amplitude swing on the passes where it doesn't.
                            val granted = with(density) {
                                val steppedPx = (controlSpread.toPx() +
                                    (target.toPx() - controlSpread.toPx()) * 0.4f)
                                    .roundToInt()
                                steppedPx.toDp()
                            }
                            if (granted != controlSpread) {
                                SideEffect {
                                    controlSpread = granted
                                    lastControlSpread = granted
                                }
                            }
                        }
                        // Artwork and the title row travel together as one block, so
                        // the pair sits centred while the queue is closed — in whatever
                        // the controls couldn't take, which on all but the tallest
                        // screens is nothing.
                        val groupTop = (effectiveMaxHeight - fullArt - ART_TITLE_GAP - HEADER_HEIGHT)
                            .coerceAtLeast(0.dp) / 2
                        // Functions of the collapse, called at placement and measure
                        // — see [p]. Composition never reads them.
                        fun artSize(): Dp = lerp(fullArt, THUMB_SIZE, p())
                        fun artTop(): Dp = lerp(groupTop, 0.dp, p())
                        // Expanded and height-bound, the sleeve is narrower than the
                        // player and has to be centred in it; collapsed, it belongs
                        // hard against the left edge with the credits beside it.
                        fun artStart(): Dp = lerp((maxWidth - fullArt) / 2, 0.dp, p())
                        fun regularTitleTop(): Dp = lerp(groupTop + fullArt + ART_TITLE_GAP + TITLE_EXTRA_DROP, 0.dp, p())
                        // Once Spotify's control deck has left, keep the only remaining
                        // player chrome against the bottom edge instead of stranding it
                        // where the artwork's title normally sits near mid-screen.
                        val spotifyTitleRange = if (spotifyCanvasPresentation) {
                            val expandedTopHeight = spotifyCanvasExpandedTopHeight
                                .takeIf { it > 0.dp }
                                ?: effectiveMaxHeight
                            val collapsedTitleTop = (
                                expandedTopHeight + spotifyCanvasDeckHeight - HEADER_HEIGHT
                            ).coerceAtLeast(0.dp)
                            collapsedTitleTop
                        } else {
                            null
                        }
                        fun currentTitleTop(): Dp = spotifyTitleRange?.let { collapsedTitleTop ->
                            // Read in the placement lambda below. This invalidates only
                            // placement, not composition or measurement, and keeps the
                            // credits on the deck's exact reveal frame.
                            lerp(collapsedTitleTop, regularTitleTop(), playerDeckReveal.value)
                        } ?: regularTitleTop()
                        // Collapsed, the thumbnail is a music video's own shape at
                        // the header's height, as every list shows one — see
                        // [trackArtSize] — and the credits start past it.
                        val thumbWidth = if (videoMode && !squareVideo) THUMB_SIZE * (16f / 9f) else THUMB_SIZE
                        fun titleStart(): Dp = lerp(0.dp, thumbWidth + 12.dp, p())

                        // How far down the *screen* the sleeve's bottom edge sits, which
                        // is where the full-bleed banner has to stop for the credits
                        // below it not to move when it appears. Everything between the
                        // screen's top and this box's own top is fixed padding, so it
                        // can simply be added back up rather than measured.
                        val bannerBottom = statusBarTop + topStrip + ART_BOX_TOP_PAD +
                            groupTop + fullArt + ART_TITLE_GAP + TITLE_EXTRA_DROP + HEADER_HEIGHT * 0.5f + 10.dp
                        // Frozen while lyrics are up. The controls now retain their full
                        // footprint across the transition, so this answer is identical
                        // on both sides; avoiding writes during the panel keeps the
                        // backdrop independent of its animation. The first pass is
                        // exempt so a player composed with lyrics already open still
                        // receives an anchor.
                        //
                        // Guarded, like the spread above: this runs on every pass, and a
                        // state write from inside a layout is a recomposition asked for
                        // from inside a layout. Writing the same answer back costs a
                        // comparison here and a whole frame if it is left to the snapshot
                        // to notice.
                        val bannerSettled = (!lyricsOpen && playerDeckSettledOpen) || heroHeight == 0.dp
                        if (bannerSettled && bannerBottom != heroHeight) {
                            SideEffect { heroHeight = bannerBottom }
                        }

                        // Where the sleeve is drawn, as a function of the collapse — see
                        // [p] — in this box's own pixels. Called at measure, placement
                        // and draw; composition never reads it.
                        //
                        // Three rects rather than two. The card is the square sleeve
                        // ([artStart], [artTop], [artSize]); the banner is the
                        // full-bleed artwork — the player's whole width, up behind the
                        // status bar, down to [heroHeight]; the thumbnail is the header.
                        // [heroT] carries the expanded sleeve from the card to the
                        // banner, and the collapse carries either one down to the
                        // thumbnail. One layer the whole way: opening the queue or the
                        // lyrics shrinks the full-bleed artwork itself into the header,
                        // instead of dissolving it over a second, card-sized copy that
                        // shrinks underneath.
                        //
                        // The banner is placed off this box's own edges: above it is
                        // fixed padding (see [bannerBottom]), and either side the
                        // gutter, which the two widths give back between them.
                        val bannerTopPx = with(density) {
                            -(statusBarTop.roundToPx() + topStrip.roundToPx() + ART_BOX_TOP_PAD.roundToPx())
                        }
                        val boxWidthPx = constraints.maxWidth
                        // The box's left edge in the player — the gutter, which the two
                        // widths give back between them.
                        val boxLeftPx = ((playerBounds.width - boxWidthPx) / 2f).roundToInt()
                        // The sleeve's rects are in left-to-right pixels, but
                        // [artStart] is an inset from the start edge, as the card's
                        // slot and the title row take it. Right to left, the card and
                        // the header thumbnail are measured in from the right.
                        val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
                        fun fromStart(start: Float, width: Float): Float =
                            if (rtl) boxWidthPx - start - width else start
                        // How far the expanded sleeve is the banner rather than the
                        // card. Zero until there is a banner to be, which is to say
                        // until [heroHeight] and the player's width have been measured.
                        fun bannerShare(): Float =
                            if (heroHeight > 0.dp && playerBounds.width > 0) heroT.value else 0f
                        // How much of the banner is on screen: its share, given up as
                        // the sleeve collapses — the same movement as the collapse
                        // rather than a fade chained after it.
                        fun bannerShown(): Float = bannerShare() * (1f - p())
                        // The card's paused shrink, let go of as it collapses.
                        // None for a music video: a video doesn't breathe.
                        fun cardScale(): Float = if (videoMode) 1f else artScale + (1f - artScale) * p()
                        fun cardRect(): Rect = with(density) {
                            val side = artSize().roundToPx().toFloat()
                            val square = Rect(
                                offset = Offset(
                                    fromStart(artStart().roundToPx().toFloat(), side),
                                    artTop().roundToPx().toFloat(),
                                ),
                                size = Size(side, side),
                            )
                            if (!videoMode || squareVideo) return@with square
                            // A music video's card is its picture box: the
                            // player's full width at the video's shape, centred
                            // on the square's slot — the frame the sleeve flies
                            // to and from the mini player, and morphs from into
                            // the 16:9 header thumbnail as the player collapses.
                            val height = boxWidthPx / videoAspectState.value.coerceIn(1f, 2.4f)
                            val video = Rect(
                                offset = Offset(0f, square.center.y - height / 2f),
                                size = Size(boxWidthPx.toFloat(), height),
                            )
                            val thumbW = thumbWidth.roundToPx().toFloat()
                            val thumbH = THUMB_SIZE.roundToPx().toFloat()
                            val thumb = Rect(Offset(fromStart(0f, thumbW), 0f), Size(thumbW, thumbH))
                            lerp(video, thumb, p())
                        }
                        fun sleeveRect(): Rect {
                            val card = cardRect()
                            val share = bannerShare()
                            if (share == 0f) return card
                            val banner = with(density) {
                                Rect(
                                    offset = Offset(-boxLeftPx.toFloat(), bannerTopPx.toFloat()),
                                    size = Size(
                                        playerBounds.width.toFloat(),
                                        heroHeight.roundToPx().toFloat(),
                                    ),
                                )
                            }
                            val thumbSide = with(density) { THUMB_SIZE.roundToPx().toFloat() }
                            val thumb = Rect(Offset(fromStart(0f, thumbSide), 0f), Size(thumbSide, thumbSide))
                            return lerp(card, lerp(banner, thumb, p()), share)
                        }
                        // The mini player's cover in this box's own pixels, this frame,
                        // or null when the player isn't docking. The box sits a fixed
                        // padding below the player's top (see [bannerBottom]), and the
                        // player wherever the sheet has put it this frame.
                        fun miniInBox(): Rect? {
                            if (dock == null || !docking()) return null
                            val mini = dock.miniArtOnScreen() ?: return null
                            val anchor = dockFrame.anchor ?: return null
                            val offset = dock.offset() ?: return null
                            dockFrame.offset = offset.toInt().toFloat()
                            return mini.translate(
                                -(anchor.x + boxLeftPx),
                                -(anchor.y + dockFrame.offset - bannerTopPx),
                            )
                        }
                        // How much of the sheet's own travel the artwork rides on its
                        // way between the player and the cover.
                        //
                        // Riding all of it — blending from the cover to where the sleeve
                        // sits on the moving sheet — sent the cover past its mark: that
                        // end of the blend is off the bottom of the screen as the sheet
                        // goes, and for the last stretch it dragged the artwork a good
                        // twenty pixels below the bar before it climbed back. Riding
                        // none of it leaves the artwork standing still under a finger
                        // dragging the player down. This much is the most it can ride and
                        // still never pass the cover — it lands tangentially, its speed
                        // run down to nothing exactly on the cover — and on the way it
                        // still follows the finger most of the way.
                        //
                        // Worked out off the sleeve, once a frame, and shared with the
                        // tile inside it so the two travel together.
                        fun dockRide(sleeve: Rect, mini: Rect): Float {
                            val travel = dock?.sheetTravel ?: return 0f
                            if (travel <= 0f) return 0f
                            // The cover's distance below where the sleeve sits with the
                            // sheet fully open, as a share of the sheet's travel.
                            return ((mini.top + dockFrame.offset - sleeve.top) / travel).coerceIn(0f, 1f)
                        }
                        // A rect of the sleeve's, carried as far towards the cover as
                        // the sheet has gone.
                        fun towardsDock(rect: Rect, mini: Rect?): Rect {
                            if (mini == null) return rect
                            val unridden = dockFrame.offset * (1f - dockFrame.ride)
                            return lerp(mini, rect.translate(0f, -unridden), dockT())
                        }
                        // The banner's dissolve, firmed up into the cover's hard edge as
                        // it docks.
                        fun sleeveShown(): Float = bannerShown() * dockT()
                        fun sleeveCorner(): Dp {
                            val corner = 6.dp * (1f - sleeveShown())
                            val t = dockT()
                            return if (dock == null || t >= 1f) corner else lerp(dock.miniArtCorner(), corner, t)
                        }

                        // The sleeve proper — card, banner and thumbnail in turn, see
                        // [sleeveRect]. Separate from the slot below, which keeps the
                        // card's place for the stats line and the gestures: a banner
                        // is not where the stats sit, nor where a drag should start.
                        Box(
                            modifier = Modifier
                                // Measured and placed at layout time rather than in
                                // composition, so the collapse costs a layout pass and
                                // not a recomposition per frame. Reports no height and
                                // only the box's width: the banner is wider than this
                                // box, and a child measured past its constraints gets
                                // re-centred on them. The width is so a right-to-left
                                // layout still places this at the box's left edge — a
                                // zero-wide node lands on its right, and the rect below,
                                // in left-to-right pixels, would start from there.
                                .layout { measurable, constraints ->
                                    // Stashed for the tile inside, which is measured
                                    // within this, and for the player's own draw.
                                    val mini = miniInBox()
                                    val open = sleeveRect()
                                    if (mini != null) dockFrame.ride = dockRide(open, mini)
                                    val rect = towardsDock(open, mini)
                                    dockFrame.miniInBox = mini
                                    dockFrame.sleeve = rect
                                    val placeable = measurable.measure(
                                        Constraints.fixed(rect.width.roundToInt(), rect.height.roundToInt()),
                                    )
                                    layout(constraints.maxWidth, 0) {
                                        val x = rect.left.roundToInt()
                                        val y = rect.top.roundToInt()
                                        dockFrame.portalLeft = (boxLeftPx + x).toFloat()
                                        dockFrame.portalScale = 1f
                                        dockFrame.portalTop = (y - bannerTopPx).toFloat()
                                        placeable.place(x, y)
                                    }
                                }
                                // While it docks the sleeve is drawn by the player
                                // itself, over everything and outside the player's
                                // fade, rather than here among the things fading
                                // around it. The same node, laid out right here: only
                                // where its pixels land changes.
                                .drawWithContent {
                                    if (docking()) {
                                        sleeveLayer.record { this@drawWithContent.drawContent() }
                                    } else {
                                        drawContent()
                                    }
                                }
                                .graphicsLayer {
                                    // The paused shrink and the swipe nudge belong to
                                    // the full card alone. A banner shrinking or sliding
                                    // would open bare backdrop down the screen's edges,
                                    // and the mini player's cover does neither.
                                    val share = bannerShare()
                                    val idle = cardScale()
                                    val t = dockT()
                                    val open = idle + (1f - idle) * share
                                    val scale = if (t >= 1f) open else 1f + (open - 1f) * t
                                    scaleX = scale
                                    scaleY = scale
                                    translationX = carouselShift() * (1f - p()) * t
                                }
                                // Haze must observe the drawable layer itself, the
                                // banner included — a source on the surrounding layout
                                // only captured its mesh backdrop.
                                .hazeSource(playerHaze)
                                .graphicsLayer {
                                    // Hands its opacity to a full-bleed clip as the clip
                                    // takes over, and takes it straight back if there
                                    // is no clip mounted to hand it to. The clip is gone
                                    // by the collapse's half, so the sleeve is whole
                                    // again by the time it unmounts.
                                    // Whole while the clip's still is standing in for it.
                                    alpha = (
                                        if (gesturePair != null || stillTakesOver()) 1f
                                        else if (staticHeroUnderlay != null) 0f
                                        else if (heroClip != null) 1f - canvasCover.floatValue
                                        else 1f
                                        ) *
                                        // A music video has no square sleeve: its
                                        // picture box stands in, still frame first.
                                        // The sleeve is only the collapsed header's
                                        // thumbnail, and what flies to the mini player.
                                        (if (!videoMode || docking()) 1f else (p() * 2f - 1f).coerceIn(0f, 1f))
                                }
                                .graphicsLayer {
                                    val shown = sleeveShown()
                                    // A drop shadow grounds a photo; on the flat
                                    // placeholder tile it has nothing to sit behind, so
                                    // it just reads as a second, darker square ringing
                                    // the first. Only cast it once there's actually art,
                                    // and only as a card: the banner has no edge to cast
                                    // one from, so it comes in over the second half of a
                                    // collapse, once the dissolve has all but gone. Let
                                    // go of on the way to the mini player, whose cover
                                    // sits flat in its bar.
                                    shadowElevation = if (artShown) {
                                        10.dp.toPx() * (1f - 2f * shown).coerceAtLeast(0f) * dockT()
                                    } else {
                                        0f
                                    }
                                    shape = dockFrame.cornerShape(sleeveCorner())
                                    // What `.shadow` did: it clips only when it casts.
                                    clip = artShown
                                }
                                .graphicsLayer {
                                    // Clipped a second time, as `.shadow` and then
                                    // `.clip` always did: a card's anti-aliased corners
                                    // come out as they did before the banner moved in.
                                    shape = dockFrame.cornerShape(sleeveCorner())
                                    clip = true
                                    // The mask below erases part of what this layer
                                    // drew, which it can only do in a buffer of its own.
                                    compositingStrategy = if (sleeveShown() > 0f) {
                                        CompositingStrategy.Offscreen
                                    } else {
                                        CompositingStrategy.Auto
                                    }
                                }
                                // The banner dissolves into the backdrop where the
                                // card's bottom edge would have been, and firms back
                                // up into that edge as it collapses.
                                .artworkBottomFade(::sleeveShown, ::stillFadeFraction),
                        ) {
                            // Empty state lives on this tile, not the AsyncImage: a
                            // background *and* a painter both trying to fill the same
                            // clipped shape is what read as two overlapping squares
                            // whenever there was nothing to paint. One layer, one square.
                            //
                            // Kept at the card's place and size however much of the
                            // banner the sleeve is standing in for: a placeholder is a
                            // card or it is nothing, and blown out to the banner it
                            // would only tint the top third of the screen. Under the
                            // cover, which hides it the moment there is one.
                            Box(
                                modifier = Modifier
                                    // As wide as the sleeve, for the same reason the
                                    // sleeve is as wide as its box: right to left.
                                    .layout { measurable, constraints ->
                                        val card = towardsDock(cardRect(), dockFrame.miniInBox)
                                        val sleeve = dockFrame.sleeve
                                        val placeable = measurable.measure(
                                            Constraints.fixed(card.width.roundToInt(), card.height.roundToInt()),
                                        )
                                        layout(constraints.maxWidth, 0) {
                                            placeable.place(
                                                (card.left - sleeve.left).roundToInt(),
                                                (card.top - sleeve.top).roundToInt(),
                                            )
                                        }
                                    }
                                    .graphicsLayer {
                                        // The card's own shrink and nudge, where the
                                        // sleeve around it is not taking them.
                                        val share = bannerShare()
                                        val idle = cardScale()
                                        val t = dockT()
                                        val scale = if (t >= 1f) {
                                            idle / (idle + (1f - idle) * share)
                                        } else {
                                            (1f + (idle - 1f) * t) / (1f + (idle + (1f - idle) * share - 1f) * t)
                                        }
                                        scaleX = scale
                                        scaleY = scale
                                        translationX = 0f
                                        // Its own corners only once it is smaller than
                                        // the sleeve; as the whole card it takes the
                                        // sleeve's clip, as it always did.
                                        shape = TileShape
                                        clip = share > 0f
                                    }
                                    // Only when there is no cover to wait for: while one is merely
                                    // loading, a dark card sat centred behind it until it arrived.
                                    .background(
                                        if (art.url == null || art.failed) Color.Black.copy(alpha = 0.18f) else Color.Transparent,
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (!artShown && !canvasRendered && (art.url == null || art.failed)) {
                                    Icon(
                                        imageVector = BitChordIcons.MusicNote,
                                        contentDescription = null,
                                        tint = Color.White.copy(alpha = 0.35f),
                                        modifier = Modifier
                                            .size(40.dp)
                                            .graphicsLayer {
                                                val scale = 1f - 0.5f * p()
                                                scaleX = scale
                                                scaleY = scale
                                            },
                                    )
                                }
                            }
                            if (gesturePair != null) {
                                AutoMixGestureCover(art, autoMixFrames, gesturePair) {
                                    gesturePair.gestureOutgoing?.image ?: still()?.takeIf { CanvasStills.fresh }?.image
                                }
                            } else if (autoMixFrames != null && still() == null) {
                                AutoMixPlayerCover(
                                    art = art,
                                    frames = autoMixFrames.baseUnderCanvas(pair),
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .drawWithContent {
                                            if ((art.loaded && (heroMode || canvasCover.floatValue < 0.999f)) || !canvasRendered) {
                                                drawContent()
                                            }
                                        },
                                )
                            } else {
                                // The cover going out, held under the incoming one for the
                                // length of the dissolve and skipped outright after it.
                                swap.under?.let { outgoing ->
                                    androidx.compose.foundation.Image(
                                        painter = outgoing,
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .graphicsLayer { alpha = if (swap.alpha < 1f) 1f else 0f }
                                            .drawWithContent { if (still() == null) drawContent() },
                                    )
                                }
                                AsyncImage(
                                    model = art.request,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    onState = { state ->
                                        art.onState(state)
                                        if (state is AsyncImagePainter.State.Success) swap.cur = state.painter
                                    },
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .graphicsLayer { alpha = swap.alpha }
                                        .drawWithContent {
                                            val frame = still()
                                            if (frame == null) {
                                                if (
                                                    (art.loaded && (heroMode || canvasCover.floatValue < 0.999f)) ||
                                                    !canvasRendered
                                                ) {
                                                    drawContent()
                                                }
                                            } else if (
                                                stillTakesOver() || !canvasRendered ||
                                                canvasCover.floatValue < 1f
                                            ) {
                                                drawCropped(frame.image)
                                            }
                                        },
                                )
                            }

                            if (!heroMode) {
                                // The standby keeps its slot while the queue moves; the
                                // outgoing decoder still goes at the usual cutoff.
                                CanvasPresentationHost(canvas.takeUnless { collapsePastHalf }, pair?.incomingClip) { clip, standby ->
                                    WhileShown({ !collapsePastHalf || (gestureArtwork && !collapseDone && pair?.incomingClip != null) }) {
                                        val stillStart = remember(clip.url) { if (standby) null else stillAtMount() }
                                        CanvasArtworkPlayer(
                                            canvas = clip,
                                            isPlaying = isPlaying,
                                            pausedForTransition = lyricsOpen || queueOpen || queueDragging ||
                                                collapseStarted || dockMoving || overlayOpen.value ||
                                                (standby && pair?.started != true) || (!standby && freezeOutgoingCanvas),
                                            presentationAlpha = {
                                                if (gesturePair != null || stillTakesOver()) 0f
                                                else if (standby) 1f
                                                else if (staticCanvasMix) {
                                                    if (clip.url == retiringCanvas?.url) retiringCanvasAlpha() else 0f
                                                }
                                                else 1f
                                            },
                                            startPositionMs = stillStart?.positionMs ?: 0L,
                                            revealInstantly = standby || stillStart != null,
                                            captureStill = if (standby) captureStandby(clip) else !staticCanvasMix && stillMoving,
                                            onStillCaptured = { image, position ->
                                                if (standby) retainGestureStill(clip, true, image, position)
                                                else onStillCaptured(image, position)
                                            },
                                            onResumed = { if (standby) pair?.gestureIncoming = null else onClipResumed() },
                                            onRenderedChanged = {
                                                if (standby) pair?.reportIncoming(it) else {
                                                    canvasRendered = it
                                                    pair?.reportOutgoing(it)
                                                }
                                            },
                                            onCoverChanged = { if (!standby && clip.url == canvas?.url) canvasCover.floatValue = it },
                                            nowPlaying = true,
                                            organicReveal = if (standby) pair?.standbyReveal(!stillMoving) else null,
                                            frameCapturePx = if (!standby && tintsOffClip && !tabletArtworkBackdrop) {
                                                CANVAS_FRAME_CAPTURE_PX
                                            } else {
                                                0
                                            },
                                            onFrameCaptured = {
                                                if (!standby && !tabletArtworkBackdrop && !lyricsOpen && !queueOpen) {
                                                    canvasFrame = it
                                                }
                                            },
                                            refreshFrameEveryMs = if (
                                                standby || tabletArtworkBackdrop || lyricsOpen || queueOpen || dockMoving
                                            ) null else meshRefreshMs,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    }
                                }
                                val incomingCard = autoMixFrames?.incoming
                                if (gesturePair == null && incomingCard != null && pair?.liveOutgoing == true && !pair.liveIncoming) {
                                    AutoMixIncomingStill(incomingCard, pair::reveal, pair.generation)
                                }
                            }
                        }

                        // The card's slot: where the sleeve sits as a card, whether or
                        // not it is being drawn as one. Holds the stats line and takes
                        // the gestures, both of which belong to the card's place even
                        // while the artwork runs full bleed around it.
                        Box(
                            modifier = Modifier
                                // The lambda overload deliberately: the Dp one reads
                                // its arguments at composition, so an animated offset
                                // recomposes and re-measures this Box once per frame.
                                // Read at placement instead, the same movement costs a
                                // placement pass.
                                .offset { IntOffset(artStart().roundToPx(), artTop().roundToPx()) }
                                // What `.size(artSize)` measured, asked at measure
                                // time instead of composition.
                                .layout { measurable, constraints ->
                                    val side = artSize().roundToPx()
                                    val placeable = measurable.measure(
                                        constraints.constrain(Constraints.fixed(side, side)),
                                    )
                                    layout(placeable.width, placeable.height) { placeable.placeRelative(0, 0) }
                                }
                                // Where the dismiss band starts. Read here, above the
                                // paused shrink below, so the band covers the sleeve's
                                // slot rather than the 86% of it that is drawn while
                                // paused — the ring of backdrop the shrink opens up is
                                // still the artwork as far as a finger is concerned, and
                                // a band that breathed with the shrink would hand it
                                // back and forth on every play and pause.
                                .onGloballyPositioned { dismissBandTop = it.boundsInRoot().top }
                                .graphicsLayer {
                                    // The paused shrink and the swipe nudge only make
                                    // sense on the full sleeve.
                                    val idle = cardScale()
                                    scaleX = idle
                                    scaleY = idle
                                    translationX = carouselShift() * (1f - p())
                                }
                                // Collapsed, the sleeve is the way back: tapping the
                                // thumbnail puts the queue or the lyrics away again.
                                .then(
                                    if (queueOpen || lyricsOpen) {
                                        Modifier.clickable {
                                            queueOpen = false
                                            closeLyrics()
                                        }
                                    } else {
                                        Modifier
                                    },
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            // Measured stats stay on the sleeve's bottom centre. They
                            // fade away with Spotify's lower control deck rather than
                            // following the compact credits to the bottom edge.
                            WhileShown({ !collapsePastHalf }) {
                                SleeveNerdStats(
                                    song = song,
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .padding(horizontal = 10.dp, vertical = 8.dp)
                                        .graphicsLayer {
                                            alpha = (1f - p() * 2f) * spotifyChromeAlpha
                                        },
                                )
                            }
                        }

                        // The neighbour's cover riding in beside the sleeve under a swipe.
                        if (!videoMode && !heroMode) {
                            SwipeNeighbourSleeve(
                                transition = infoTransition,
                                song = song,
                                    start = { artStart() },
                                top = { artTop() },
                                size = { artSize() },
                                scale = ::cardScale,
                                visibility = { (1f - p() * 2f).coerceIn(0f, 1f) },
                            )
                        } else if (videoMode && !squareVideo) {
                            // A music video travels at its own shape, across the player's width:
                            // the neighbour's picture rides in at that shape beside it.
                            val videoAspect by PlayerPlatform.host.musicVideoAspect
                                .collectAsStateWithLifecycle()
                            val aspect = videoAspect.coerceIn(1f, 2.4f)
                            SwipeNeighbourSleeve(
                                transition = infoTransition,
                                song = song,
                                    start = { 0.dp },
                                top = { artTop() + artSize() / 2 - with(density) { (boxWidthPx / aspect).toDp() } / 2 },
                                size = { with(density) { (boxWidthPx / aspect).toDp() } },
                                fillWidth = true,
                                shape = androidx.compose.ui.graphics.RectangleShape,
                                    visibility = { (1f - p() * 2f).coerceIn(0f, 1f) },
                            )
                        } else if (videoMode) {
                            SwipeNeighbourSleeve(
                                transition = infoTransition,
                                song = song,
                                    start = { artStart() },
                                top = { artTop() },
                                size = { artSize() },
                                visibility = { (1f - p() * 2f).coerceIn(0f, 1f) },
                            )
                        }

                        // The music video, across the player's whole width — the
                        // same gutters as everything under it — at its own shape,
                        // centred where the sleeve's square sits. Not the sleeve's
                        // width: that square is bounded by the screen's height, so
                        // on a phone it is narrower than the screen. Nor its paused
                        // shrink: a video doesn't breathe. Put away for the
                        // collapse into the lyrics or the queue, where the thumbnail
                        // is the still sleeve, and for the trip to the mini player,
                        // which takes the picture over.
                        if (videoMode) {
                            WhileShown({ !collapsePastHalf && !docking() }) {
                                val videoAspect by PlayerPlatform.host.musicVideoAspect
                                    .collectAsStateWithLifecycle()
                                val aspect = videoAspect.coerceIn(1f, 2.4f)
                                val cropProgress by animateFloatAsState(
                                    targetValue = if (squareVideo) 1f else 0f,
                                    animationSpec = spring(
                                        stiffness = Spring.StiffnessMediumLow,
                                        dampingRatio = Spring.DampingRatioLowBouncy,
                                    ),
                                    label = "videoCropProgress",
                                )
                                var hudShown by remember(song.videoId) { mutableStateOf(true) }
                                var hudTouches by remember { mutableIntStateOf(0) }
                                LaunchedEffect(hudShown, isPlaying, hudTouches) {
                                    if (hudShown && isPlaying) {
                                        delay(VIDEO_CONTROLS_IDLE_MS)
                                        hudShown = false
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .offset {
                                            val side = artSize().roundToPx()
                                            val normalHeight = (boxWidthPx / aspect).roundToInt()
                                            val normalCentre = (artTop() + artSize() / 2).roundToPx()
                                            val normalY = normalCentre - normalHeight / 2
                                            val normalX = 0

                                            val coverX = fromStart(artStart().roundToPx().toFloat(), side.toFloat()).roundToInt()
                                            val coverY = artTop().roundToPx()

                                            val currentX = lerp(normalX.toFloat(), coverX.toFloat(), cropProgress).roundToInt()
                                            val currentY = lerp(normalY.toFloat(), coverY.toFloat(), cropProgress).roundToInt()
                                            IntOffset(currentX, currentY)
                                        }
                                        .layout { measurable, _ ->
                                            val side = artSize().roundToPx()
                                            val normalHeight = (boxWidthPx / aspect).roundToInt()
                                            val currentWidth = lerp(boxWidthPx.toFloat(), side.toFloat(), cropProgress).roundToInt()
                                            val currentHeight = lerp(normalHeight.toFloat(), side.toFloat(), cropProgress).roundToInt()
                                            val placeable = measurable.measure(Constraints.fixed(currentWidth, currentHeight))
                                            layout(currentWidth, currentHeight) { placeable.placeRelative(0, 0) }
                                        }
                                        .graphicsLayer {
                                            alpha = (1f - p() * 2f).coerceIn(0f, 1f)
                                            translationX = carouselShift() * (1f - p())
                                        }
                                        .pointerInput(song.videoId) {
                                            detectVideoGestures(
                                                onTap = {
                                                    hudTouches++
                                                    hudShown = !hudShown
                                                },
                                                onDoubleTap = {
                                                    fullscreenRequested = true
                                                    screenOrientation.landscape()
                                                },
                                                onStretch = {
                                                    haptics.play(Haptic.Select)
                                                    userCoverCrop = true
                                                },
                                                onPinchIn = {
                                                    haptics.play(Haptic.Select)
                                                    userCoverCrop = false
                                                },
                                                onInteraction = {
                                                    hudTouches++
                                                },
                                            )
                                        },
                                ) {
                                    // Artwork with loading spinner under the picture until
                                    // its first frame lands.
                                    if (!videoRendered) {
                                        VideoLoadingBackdrop(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .clip(RoundedCornerShape(10.dp)),
                                            artRequest = art.request,
                                        )
                                    }
                                    MusicVideoSurface(
                                        videoId = song.videoId,
                                        fit = cropProgress < 0.5f,
                                        onRenderedChanged = { videoRendered = it },
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clip(RoundedCornerShape(10.dp)),
                                    )
                                    androidx.compose.animation.AnimatedVisibility(
                                        visible = hudShown,
                                        enter = fadeIn(tween(200)),
                                        exit = fadeOut(tween(300)),
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(8.dp)
                                            .pointerInput(Unit) {
                                                awaitPointerEventScope {
                                                    while (true) {
                                                        awaitPointerEvent(PointerEventPass.Initial)
                                                        hudTouches++
                                                    }
                                                }
                                            },
                                    ) {
                                        VideoCornerControls(
                                            fullscreen = false,
                                            onToggleFullscreen = {
                                                fullscreenRequested = true
                                                screenOrientation.landscape()
                                            },
                                            onOpenQuality = { showVideoQuality = true },
                                        )
                                    }
                                }
                            }
                        }

                        // ---- Title + menu ----
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                // Collapsed, this row shares the header with the sleeve
                                // rather than sitting under it, and the two are not the
                                // same height — centring the credits in the taller of
                                // the two boxes left them riding low against the
                                // artwork they belong to. Only as it collapses: opened
                                // out, the row is below the sleeve and owns its band.
                                // Read the animated value during placement. The Dp
                                // overload would recompose and remeasure this whole
                                // weighted player region on every animation frame.
                                .offset {
                                    IntOffset(
                                        x = 0,
                                        y = (
                                            currentTitleTop() -
                                                lerp(0.dp, (HEADER_HEIGHT - THUMB_SIZE) / 2, p())
                                        ).roundToPx(),
                                    )
                                }
                                // What `.padding(start = titleStart)` laid out, asked at
                                // measure time instead of composition.
                                .layout { measurable, constraints ->
                                    val start = titleStart().roundToPx()
                                    val placeable = measurable.measure(constraints.offset(horizontal = -start))
                                    layout(
                                        constraints.constrainWidth(placeable.width + start),
                                        constraints.constrainHeight(placeable.height),
                                    ) { placeable.placeRelative(start, 0) }
                                }
                                .height(HEADER_HEIGHT)
                                // Where the dismiss band ends — see its top on the
                                // artwork above. Taken from the row rather than added up
                                // from the sleeve so the gap between the two is inside
                                // the band as well: it is a gap in one block, not a seam
                                // between two, and a finger should not be able to find it.
                                .onGloballyPositioned { dismissBandBottom = it.boundsInRoot().bottom },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(
                                Modifier
                                    .weight(1f)
                                    // Scaling the already measured type is a draw-only
                                    // operation. Animating fontSize forced both marquee
                                    // texts through shaping and measurement every frame.
                                    .graphicsLayer {
                                        val scale = 1f - 0.2f * p()
                                        scaleX = scale
                                        scaleY = scale
                                        transformOrigin = TransformOrigin(0f, 0.5f)
                                    },
                            ) {
                                // Only while these credits are the screen. Collapsed into
                                // a header over the queue or the lyrics they are a label
                                // on a list, and a label that crawls pulls the eye off
                                // whatever is being read below it.
                                //
                                // Asked inside each sliding block's content, so the
                                // switch recomposes the two lines and not the box
                                // round the whole sleeve — and asked of the panels
                                // first, so a collapse a tap asked for stops the crawl
                                // with the tap, instead of a frame into the movement.
                                val scrolls = {
                                    !(lyricsOpen || queueOpen || queueDragging) && !collapsePastSettling
                                }
                                // Slides with a swipe to the neighbour's credits; any
                                // other change of song swaps them in place.
                                SlidingSongInfo(
                                    song = song,
                                    transition = infoTransition,
                                    // Round the marquee's edge masks, whose layers would
                                    // otherwise hide the backdrop from it. The title is in
                                    // it too and stays white: see [additiveChrome].
                                    modifier = Modifier.additiveChrome(LocalPlayerChrome.current),
                                ) { infoSong ->
                                    val song = infoSong
                                    // Each block staggers its artist only if its own title crawls.
                                    var titleOverflowing by remember { mutableStateOf(false) }
                                    val scrolling = scrolls()
                                    val artistColor = chromeWhite(0.55f)
                                    Column {
                                        MarqueeText(
                                            text = song.title,
                                            style = MaterialTheme.typography.titleLarge.copy(
                                                fontSize = 20.sp,
                                            ),
                                            color = Color.White,
                                            enabled = scrolling,
                                            // Before the title, in the artist line's
                                            // colour.
                                            leading = if (song.isExplicit == true) {
                                                { ExplicitBadge(color = artistColor) }
                                            } else {
                                                null
                                            },
                                            onOverflowChange = { titleOverflowing = it },
                                            // Only the tracks YouTube hands us a browse id for
                                            // lead anywhere; the rest stay plain text.
                                            modifier = Modifier.opensPage(song.albumId, onOpenAlbum),
                                        )
                                        ArtistCreditsMarquee(
                                            text = song.artist,
                                            credits = remember(song.artist, song.artists, song.artistId) {
                                                artistCredits(song.artist, song.artists, song.artistId)
                                            },
                                            style = MaterialTheme.typography.titleLarge.copy(
                                                fontWeight = FontWeight.W500,
                                                fontSize = 20.sp,
                                            ),
                                            color = artistColor,
                                            enabled = scrolling,
                                            // A title that's also scrolling gets to go first —
                                            // starting together reads as clutter, so the artist
                                            // waits a beat before it joins in.
                                            startDelayMillis = if (titleOverflowing) MARQUEE_ARTIST_STAGGER_MS else 0L,
                                            onOpenArtist = onOpenArtist,
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.width(10.dp))
                            // Beside the credits rather than down in the toggle row:
                            // liking is about *this song*, and the row below is about
                            // how the queue plays. Guests get nothing to tap, since
                            // there's no account to record it against — except on a
                            // local file or a finished download, whose star is the
                            // device's own Liked playlist and needs no account.
                            if (signedIn || localLikes || song.localUri != null) {
                                val liked = likeStatus == LikeStatus.LIKE
                                CircleGlyph(
                                    icon = if (liked) BitChordIcons.StarFilled else BitChordIcons.Star,
                                    contentDescription = stringResource(
                                        if (liked) Res.string.remove_from_liked else Res.string.like,
                                    ),
                                    onClick = onToggleLike,
                                    active = liked,
                                    haptic = if (liked) Haptic.ToggleOff else Haptic.ToggleOn,
                                    // A hold saves it to a playlist instead, in the
                                    // same sheet the rest of the app uses.
                                    onLongClick = onHoldLike,
                                )
                                Spacer(Modifier.width(8.dp))
                            }
                            // While the lyrics are up the menu glyph becomes the share
                            // entry: the same pick mode a long-press on a line opens,
                            // only on phones where a card can actually be made. While
                            // picking it is the way back out again — the bar below
                            // already holds Share.
                            // Only once the sleeve has fully collapsed: the moment it starts
                            // coming back the glyph is the menu again.
                            // And only while the half player under the lyrics is tucked
                            // away: with it up, the screen is the player again and the
                            // glyph is its menu. A pick in progress keeps its Close
                            // whichever way the controls are.
                            val lyricsShareGlyphVisible = lyricsOpen && collapseDone && lyricsShareEnabled &&
                                !lyrics.isNullOrEmpty() && (!lyricsControlsOpen || lyricPicker.picking)
                            CircleGlyph(
                                icon = when {
                                    showRevertCue -> Icons.AutoMirrored.Rounded.Undo
                                    lyricsShareGlyphVisible && lyricPicker.picking -> Icons.Rounded.Close
                                    lyricsShareGlyphVisible -> Icons.Rounded.IosShare
                                    else -> Icons.Rounded.MoreHoriz
                                },
                                contentDescription = stringResource(
                                    when {
                                        showRevertCue -> Res.string.more
                                        lyricsShareGlyphVisible && lyricPicker.picking -> Res.string.cancel
                                        lyricsShareGlyphVisible -> Res.string.share
                                        else -> Res.string.more
                                    },
                                ),
                                onClick = when {
                                    showRevertCue -> onOpenMenu
                                    lyricsShareGlyphVisible && lyricPicker.picking -> lyricPicker.cancel
                                    lyricsShareGlyphVisible -> lyricPicker.beginPicking
                                    else -> onOpenMenu
                                },
                                haptic = if (lyricsShareGlyphVisible && !showRevertCue) {
                                    Haptic.Select
                                } else {
                                    Haptic.Tap
                                },
                                modifier = Modifier.menuAnchor(),
                            )
                        }

                        // [lyricsOpen] asked first: a close has already hidden the
                        // panel, and doesn't then listen for the sleeve leaving the
                        // header — which is its first frame of moving.
                        val lyricsPanelVisible = lyricsOpen && collapseDone
                        if (lyricsPanelVisible || playerPrewarmStage >= 2) {
                                LyricsTranslationMotion(
                                    trigger = lyricsTranslation.transition,
                                    reduceMotion = lyricsTranslation.reduceMotion,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(top = HEADER_HEIGHT)
                                        // Keep the prepared list measured but completely
                                        // outside hit-testing/drawing until it is needed.
                                        .offset {
                                            if (lyricsPanelVisible) IntOffset.Zero else IntOffset(100_000, 0)
                                        }
                                        // Arrives after the sleeve has finished collapsing
                                        // into the header rather than during — see
                                        // [collapseDone]. Fading lyrics in over a sleeve
                                        // still mid-collapse doubled the same movement in
                                        // two places on screen at once, and composing them
                                        // there was what made the collapse stutter.
                                        .graphicsLayer { alpha = if (lyricsPanelVisible) panelFade.value else 0f },
                                ) { particleProgress ->
                                    LyricsPanel(
                                        lines = lyrics.orEmpty(),
                                        subLines = lyricsTranslation.subLines,
                                        trackKey = song.videoId,
                                        playhead = lyricsPlayhead,
                                        looking = !lyricsUnavailable,
                                        isPlaying = isPlaying && position.advancing,
                                        active = lyricsPanelVisible,
                                        onSeekToLine = seekToLyric,
                                        controlsOpen = lyricsControlsOpen,
                                        onRevealControls = { lyricsControlsOpen = true },
                                        onHideControls = { lyricsControlsOpen = false },
                                        translationProgress = particleProgress,
                                        onScrollingChange = { lyricsScrolling = it },
                                        canPick = lyricsShareEnabled,
                                        picking = lyricPicker.picking,
                                        picked = lyricPicker.picks,
                                        onPickLine = lyricPicker.pick,
                                        onTogglePick = lyricPicker.toggle,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }

                            // Floated over the foot of the lyrics rather than placed in
                            // the controls below them. In the controls it was a row of
                            // layout like any other, and the bottom block is measured at
                            // its natural height — so the button's 34dp came straight
                            // off the panel above it and the lyrics lost a line. Drawn
                            // here it costs the panel nothing and still reads as sitting
                            // on top of the half player, because that is where it is.
                            //
                            // Arrives and leaves on the controls' own fade: the panel is
                            // for reading, and a control parked over the words when
                            // nobody asked for the controls is one more thing between
                            // the reader and them.
                            val translateShown = lyricsPanelVisible && lyricsControlsOpen
                            val translateFade by animateFloatAsState(
                                targetValue = if (translateShown) 1f else 0f,
                                animationSpec = tween(if (translateShown) 220 else 160),
                                label = "translateFade",
                            )
                            if (translateFade > 0.01f && !lyricPicker.picking) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .graphicsLayer { alpha = translateFade },
                                ) {
                                    RomanizationToggleButton(
                                        state = lyricsTranslation.romanizationState,
                                        showingRomanization = lyricsTranslation.showingRomanization,
                                        enabled = translateShown && !lyrics.isNullOrEmpty(),
                                        onClick = lyricsTranslation.toggleRomanization,
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .graphicsLayer { alpha = translateFade },
                                ) {
                                    TranslationToggleButton(
                                        state = lyricsTranslation.translationState,
                                        showingTranslation = lyricsTranslation.showingTranslation,
                                        // Not tappable on the way out: a disc at 20%
                                        // opacity is on its way to gone, not a target.
                                        enabled = translateShown && !lyrics.isNullOrEmpty(),
                                        onClick = lyricsTranslation.toggleTranslation,
                                    )
                                }
                            }
                            // The bar arrives and leaves without a transition of its own:
                            // it is an instruction over the words, and one that has to
                            // be legible the instant it is on. Anything that animated
                            // would be over the reader's first pick anyway.
                            if (lyricPicker.picking) {
                                LyricsPickBar(
                                    shareEnabled = lyricPicker.picks.isNotEmpty() &&
                                        !lyricPicker.overBudget,
                                    onCancel = lyricPicker.cancel,
                                    onShare = lyricPicker.share,
                                    hazeState = playerHaze,
                                    modifier = Modifier.align(Alignment.BottomCenter),
                                )
                            }
                        }

                        // Toggles and the queue arrive after the sleeve has finished
                        // travelling, and leave before it starts coming back.
                        // Held back until the sleeve has settled, exactly as the lyric
                        // sheet above is — except while a finger is actually dragging
                        // the queue in. A drag is direct manipulation: the queue has to
                        // be under the finger the whole way for the gesture to mean
                        // anything, and the person doing it is setting the pace, so
                        // there is no animation of ours for the composition to trip up.
                        //
                        // Gone with [queueOpen], as the lyrics are with theirs, rather
                        // than a frame later when the sleeve first moves: listening
                        // for that frame was a recomposition on it.
                        val queuePanelVisible = !lyricsOpen &&
                            (queueDragging || (queueOpen && queueShowing && collapseDone))
                        if (queuePanelVisible || playerPrewarmStage >= 3) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(top = HEADER_HEIGHT)
                                    .offset {
                                        if (queuePanelVisible) IntOffset.Zero else IntOffset(100_000, 0)
                                    }
                                    .graphicsLayer {
                                        alpha = if (!queuePanelVisible) {
                                            0f
                                        } else if (queueDragging) {
                                            ((queueSlide.floatValue - 0.45f) / 0.55f).coerceIn(0f, 1f)
                                        } else {
                                            panelFade.value
                                        }
                                        translationY = if (queuePanelVisible) {
                                            (1f - queueSlide.floatValue) * 26.dp.toPx()
                                        } else {
                                            0f
                                        }
                                    },
                            ) {
                                InlineQueue(
                                    queue = queue,
                                    currentIndex = queueIndex,
                                    autoplayEnabled = autoplayEnabled,
                                    controlsLocked = controlsLocked,
                                    hazeState = queueHaze,
                                    onJumpTo = onJumpTo,
                                    onRemove = onRemoveFromQueue,
                                    onMove = onMoveInQueue,
                                    onClear = onClearQueue,
                                    onSongMenu = onQueueSongMenu,
                                    onScrollingChange = { queueScrolling = it },
                                    onSwipeToQueue = onQueueSwipeToQueue,
                                    gesturesEnabled = queuePanelVisible && queueOpen && !queueDragging,
                                    undoNotice = queueUndoNotice,
                                    selection = queueSelection,
                                    onBulkAction = onQueueBulkAction,
                                    onRemoveSelected = onQueueRemoveEntries,
                                    onAddAllToPlaylist = onQueueAddAllToPlaylist,
                                    onDragActiveChange = onQueueDragActiveChange,
                                    collapsePlayerOnScroll = true,
                                    onRevealPlayer = { if (!queueSelection.active) queueControlsOpen = true },
                                    onHidePlayer = { queueControlsOpen = false },
                                    modifier = Modifier.weight(1f),
                                    playbackControls = queuePlaybackControls,
                                )
                            }
                        }
                    }

                    // ---- Bottom: lyric strip, scrubber, transport, volume, toggles ----
                    // One block, measured at its natural height and pinned to the foot
                    // of the player. Whatever is left over above it is the artwork's,
                    // which is what keeps this row of controls in the same place on
                    // every screen instead of being shoved off the bottom of a tall one.
                    SlidingPlayerDeck(
                        // A pick owns the screen: the transport is hidden for as long
                        // as it is on, and a scroll that would reveal it is refused
                        // (see [LyricsPanel]'s bottom-half tap), so nothing brings the
                        // player back under somebody choosing lines.
                        visible = !lyricPicker.picking &&
                            (!lyricsOpen || lyricsControlsOpen) &&
                            (!queueOpen || queueControlsOpen) &&
                            (!spotifyCanvasPresentation || spotifyCanvasControlsOpen || mixing),
                        reveal = playerDeckReveal,
                        // Back to the main player from lyrics, queue, or a collapsed
                        // Spotify Canvas with the deck stood down: the sleeve is about
                        // to be shown, so the deck holds its full height from the first
                        // frame and fades up instead of resizing the artwork region.
                        fadeIn = { !lyricsOpen && !queueOpen && (p() > 0f || !spotifyCanvasPresentation) },
                    ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.onSizeChanged { size ->
                            if (playerDeckSettledOpen && !lyricsOpen && !queueOpen) {
                                val measuredHeight = with(density) { size.height.toDp() }
                                if (measuredHeight != spotifyCanvasDeckHeight) {
                                    spotifyCanvasDeckHeight = measuredHeight
                                }
                            }
                        },
                    ) {
                    Column(
                        modifier = Modifier
                            .widthIn(max = PLAYER_MAX_WIDTH)
                            .fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                    // Current lyric, one line, directly above the scrubber. It stays in
                    // the layout — and stays fully visible — whether or not the queue
                    // is open: dropping it would shorten this block and the controls
                    // under it would jump the moment the queue started sliding in, and
                    // fading it away behind the queue left this the one place in the
                    // player where the current line simply vanished.
                    //
                    // Switched off in Settings it goes entirely, rather than sitting
                    // there saying no lyrics were found: none were looked for. It is
                    // accompanied by a dedicated lyrics button in the bottom row. Its
                    // one-line slot remains, invisibly, so opening lyrics cannot grow
                    // the half-player merely to make room for the source label.
                    // One fixed slot for whichever line fills it. They were each
                    // left to their own height — the sung line a 20sp box, the
                    // loading, "not available", status and blank lines titleMedium's
                    // 24sp, taller again in Devanagari or Thai — so every track change
                    // (sung line → loading line) grew the deck and shrank the sleeve.
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(lyricSlotHeight),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                    if (!lyricsOpen && lyricStripEnabled) {
                        CurrentLyricStrip(
                            lines = lyricsTranslation.displayedLyrics,
                            trackKey = song.videoId,
                            playhead = lyricsPlayhead,
                            isPlaying = isPlaying && position.advancing,
                            durationMs = durationMs,
                            lyricsUnavailable = lyricsUnavailable,
                            loadingText = lyricsLoadingText,
                            // Still visible over the queue, so still a valid way in:
                            // opens the same full lyrics panel it always has, closing
                            // the queue behind it the same way the "Up next" glyph
                            // closes lyrics behind the queue.
                            onClick = openLyrics,
                        )
                    }
                    if (!lyricsOpen && !lyricStripEnabled) {
                        Text(
                            text = "\u00A0",
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            modifier = Modifier
                                .fillMaxWidth()
                                .offset(y = 6.dp)
                                .padding(vertical = 4.dp),
                        )
                    }
                    if (lyricsOpen) {
                        LyricsStatusWithChange(
                            status = lyricsTranslation.status,
                            onStatusClick = { showLyricsProviders = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .offset(y = 6.dp)
                                .padding(vertical = 4.dp),
                        )
                    }
                    }
                    // In the compact deck the scrubber gives up the empty height
                    // under its times, so it — and the status line above it —
                    // settles down onto the transport.
                    Box(Modifier.tightenedScrubber { lyricsTighten.value }) {
                    IsolatedPlayerScrubber(
                        song = song,
                        isLoading = isLoading,
                        shown = shown,
                        durationMs = durationMs,
                        audioVersionSwitching = audioVersionSwitching,
                        mixing = mixing,
                        scrubbing = scrub.scrubbing,
                        onScrub = onScrub,
                        onScrubFinished = onScrubFinished,
                    )
                    }

                    val transport: @Composable () -> Unit = {
                        TransportRow(
                            isPlaying = isPlaying,
                            isLoading = isLoading || audioVersionSwitching,
                            previousEnabled = !controlsLocked &&
                                (hasPrevious || pastRestartPoint),
                            nextEnabled = !controlsLocked && hasNext,
                            onPrevious = onPrevious,
                            onPlayPause = onPlayPause,
                            onNext = onNext,
                            shuffleEnabled = shuffleEnabled,
                            repeatMode = repeatMode,
                            onToggleShuffle = onToggleShuffle,
                            onCycleRepeat = onCycleRepeat,
                            // Out into the open gaps either side of the row; in the
                            // compact deck, back in to just the height it is laid
                            // out at, which is where the seek bar and volume bar
                            // begin — see [tightenedTransport].
                            touchReach = {
                                lerp(
                                    TRANSPORT_TOUCH_REACH,
                                    -TRANSPORT_TRIM_EACH_SIDE,
                                    lyricsTighten.value.coerceIn(0f, 1f),
                                )
                            },
                        )
                    }
                    if (!hideVolumeBar) {
                        // The transport rides midway between the two blocks it
                        // separates: the scrubber above it, and the volume bar and
                        // toggle row below, which sit close enough together to read
                        // as one. Both of its own gaps take half the spread, so on a
                        // tall screen it holds the centre rather than drifting up
                        // under the seek bar.
                        TighteningGap(8.dp + controlSpread / 2, LYRICS_GAP_ABOVE_TRANSPORT) { lyricsTighten.value }
                        Box(Modifier.tightenedTransport { lyricsTighten.value }) { transport() }
                        TighteningGap(12.dp + controlSpread / 2, LYRICS_GAP_BELOW_TRANSPORT) { lyricsTighten.value }
                        VolumeRow(
                            value = { volume.level.value },
                            onValueChange = onVolumeChange,
                            onValueChangeFinished = onVolumeChangeFinished,
                        )
                        // The volume slider already has 13dp below its drawn track.
                        // Balance that invisible inset with the caption gap below the icons.
                        Spacer(Modifier.height(6.dp))
                    } else {
                        // No volume bar: the transport centres itself in the whole run
                        // between the scrubber and the bottom row instead. The run is
                        // exactly as tall as with the bar, so the half-player's height
                        // never depends on the setting — only where the transport sits.
                        // The scrubber draws its times 9dp above their slot, which
                        // leaves that much more visible room above; half of it moves
                        // from the top gap to the bottom one.
                        val run = 8.dp + 12.dp + 6.dp + controlSpread + VOLUME_ROW_HEIGHT
                        val lift = SCRUBBER_LABEL_LIFT / 2
                        TighteningGap(run / 2 - lift, LYRICS_GAP_ABOVE_TRANSPORT) { lyricsTighten.value }
                        Box(Modifier.tightenedTransport { lyricsTighten.value }) { transport() }
                        TighteningGap(run / 2 + lift, LYRICS_GAP_BELOW_TRANSPORT) { lyricsTighten.value }
                    }

                    playerActions()
                    Spacer(Modifier.height(18.dp))
                    }
                    }
                    }
                    }
                }
            }
        }
    }
}

/**
 * A gap in the deck that closes from [normal] to [compact] as [tighten] goes
 * from 0 to 1 — see `lyricsTighten`. The amount is read while laying out, so
 * the 420ms it takes moves the deck without recomposing the player.
 */
@Composable
private fun TighteningGap(normal: Dp, compact: Dp, tighten: () -> Float) {
    Spacer(
        Modifier.layout { measurable, constraints ->
            val height = lerp(normal, compact.coerceAtMost(normal), tighten().coerceIn(0f, 1f))
                .roundToPx()
                .coerceAtLeast(0)
            val placeable = measurable.measure(Constraints.fixed(0, height))
            layout(constraints.constrainWidth(0), height) { placeable.place(0, 0) }
        },
    )
}

/** Scrubber to transport, with a panel up: just enough for the times to clear the buttons. */
private val LYRICS_GAP_ABOVE_TRANSPORT = 2.dp

/** Transport to the bottom row, with a panel up. */
private val LYRICS_GAP_BELOW_TRANSPORT = 4.dp

/**
 * The transport row, letting its touch target's spare height overlap its
 * neighbours as [tighten] goes to 1: the play button's target is 92dp tall
 * round a 74dp glyph, and the scrubber's slot has its times lifted 9dp out
 * of the bottom of it, so there is empty height on both sides that only the
 * compact deck gives up. Laid out shorter by that much and drawn centred in
 * what is left — the glyphs keep their size and their targets.
 */
/**
 * The bottom feather shared by the sleeve and a still drawn under the hero
 * clip: [shown] of the way to transparent over the last [fraction] of the
 * height, along smootherstep so neither end of the dissolve shows as a line.
 */
internal fun Modifier.artworkBottomFade(shown: () -> Float, fraction: () -> Float): Modifier = drawWithContent {
    drawContent()
    val share = shown()
    if (share > 0f) {
        drawRect(
            brush = Brush.verticalGradient(
                colorStops = Array(FADE_CURVE_STOPS + 1) { i ->
                    val t = i / FADE_CURVE_STOPS.toFloat()
                    t to Color.Black.copy(alpha = 1f - share * smootherStep(t))
                },
                startY = size.height * (1f - fraction()),
                endY = size.height,
            ),
            blendMode = BlendMode.DstIn,
        )
    }
}

private fun Modifier.tightenedTransport(tighten: () -> Float): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    val trimEach = (TRANSPORT_TRIM_EACH_SIDE.toPx() * tighten().coerceIn(0f, 1f)).roundToInt()
    val height = (placeable.height - trimEach * 2).coerceAtLeast(0)
    layout(placeable.width, height) { placeable.place(0, -trimEach) }
}

/** How much of the transport row's spare height each side gives up in the compact deck. */
private val TRANSPORT_TRIM_EACH_SIDE = 9.dp

/**
 * How far the transport's targets reach past the row, above and below, in the
 * full deck. Inside the smallest gap either side of it — 8dp to the scrubber,
 * 12dp to the volume bar — so it only ever takes empty space. It shrinks with
 * those gaps and turns into [TRANSPORT_TRIM_EACH_SIDE] inward as a panel opens.
 */
private val TRANSPORT_TOUCH_REACH = 8.dp

/**
 * The scrubber, laid out shorter at its foot as [tighten] goes to 1: its times
 * are drawn [SCRUBBER_LABEL_LIFT] up out of their slot, so the bottom of the
 * slot is empty, and the compact deck lets the transport have it. The deck is
 * pinned to the screen's foot, so this brings the scrubber and the line above
 * it down rather than the buttons up.
 */
private fun Modifier.tightenedScrubber(tighten: () -> Float): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    val trim = (SCRUBBER_TRIM.toPx() * tighten().coerceIn(0f, 1f)).roundToInt()
    layout(placeable.width, (placeable.height - trim).coerceAtLeast(0)) { placeable.place(0, 0) }
}

/** How much of the scrubber's empty foot the compact deck takes. */
private val SCRUBBER_TRIM = 18.dp
