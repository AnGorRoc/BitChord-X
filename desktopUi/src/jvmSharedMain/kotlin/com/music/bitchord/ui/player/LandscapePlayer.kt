package com.music.bitchord.ui.player

import com.music.bitchord.ui.theme.Ink
import com.music.bitchord.sharedui.resources.*

import androidx.compose.animation.Crossfade
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.draw.alpha
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.data.lyrics.LyricsSource
import com.music.bitchord.ui.LyricsProviderState
import kotlin.math.roundToInt
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.sp
import com.music.bitchord.ui.icons.AppleIcons
import com.music.bitchord.ui.icons.AppleVolumeIcon
import com.music.bitchord.ui.icons.LucideIcons
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.util.lerp
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.compose.AsyncImagePainter
import coil3.request.ImageRequest
import com.music.bitchord.ui.components.ExplicitBadge
import com.music.bitchord.ui.haptics.Haptic
import com.music.bitchord.ui.icons.BitChordIcons
import com.music.bitchord.ui.theme.stableStatusBarInsets
import com.music.bitchord.data.canvas.CanvasArtwork
import com.music.bitchord.data.model.LikeStatus
import com.music.bitchord.data.model.Song

/**
 * The widest the two columns are allowed to get between them, centred in
 * whatever is left over.
 *
 * Without a cap the lyric column simply takes every pixel past the artwork,
 * and on a wide window that is a column of text with a hand's width of empty
 * backdrop trailing off the right of every line. Lyrics are read down, not
 * across: past a certain measure the extra width is further for the eye to
 * travel back rather than more room for the words.
 */
private val LANDSCAPE_PLAYER_MAX_WIDTH = 1100.dp

/**
 * Below this height the landscape player tightens its right column — smaller
 * transport, shorter gaps — so a phone on its side fits the credits, the
 * scrubber, the transport and the volume bar between its status and
 * navigation bars without any of them falling off the bottom.
 */
private val LANDSCAPE_COMPACT_HEIGHT = 440.dp

/**
 * Side margin of the landscape player's sleeve column and credits on a
 * phone-height window, in place of [PLAYER_GUTTER].
 */
private val LANDSCAPE_GUTTER_COMPACT = 20.dp

/**
 * How the right column hands over between the player, the lyrics and the
 * queue. The left column never moves, so a crossfade is the whole transition —
 * the same page being turned, not a panel being opened.
 */
private const val LANDSCAPE_PANE_FADE_IN_MS = 220
private const val LANDSCAPE_PANE_FADE_IN_DELAY_MS = 90
private const val LANDSCAPE_PANE_FADE_OUT_MS = 140

/**
 * How long the desktop player takes to glide between its centered layout (no lyrics loaded)
 * and its split layout (lyrics or queue side-by-side).
 */
private const val DESKTOP_SPLIT_ANIMATION_MS = 400

/** Which of its three things the player's content column is showing. */
internal enum class PlayerPane { Main, Lyrics, Queue }

/** The landscape sleeve's corner radius, at rest. */
internal val LANDSCAPE_ART_CORNER = 10.dp

/** The landscape sleeve's shape at rest, for a caller with no docking to do. */
private val LandscapeArtShape = RoundedCornerShape(LANDSCAPE_ART_CORNER)

/** Room above the landscape columns for the sheet's drag handle. */
private val LANDSCAPE_HANDLE_STRIP = 24.dp

/**
 * How much of the desktop left column the transport and the toggle row take.
 *
 * The sleeve is sized to leave this much under it, so the controls sit close
 * beneath the cover instead of the sleeve being centred in the whole column and
 * shunting them down to its foot. Only the desktop window uses it; a
 * phone-height window keeps the sleeve filling the column above its row.
 */
private val LANDSCAPE_DESKTOP_CONTROLS_RESERVE = 300.dp

/**
 * The player in a landscape window — a tablet, or a phone on its side. See
 * [landscapePlayerAvailable].
 *
 * Two columns of equal width. The left one is the same in every state: the
 * sleeve, and under it the lyrics / output / queue row with the output name —
 * the controls for *which* of the three the right column shows. The right one
 * is that one thing: the credits and transport, the lyric sheet or the queue.
 * Nothing else is drawn twice and nothing moves between columns, so opening
 * the lyrics or the queue is only ever the right column's page being turned.
 *
 * Purely the arrangement. Every slot is built by [NowPlayingScreen], which is
 * where the state behind all of them lives — the same state the portrait
 * player reads, so rotating mid-song carries the open panel, the scrub and the
 * translation mode straight across.
 *
 * Held to [LANDSCAPE_PLAYER_MAX_WIDTH] and centred, inside the safe-drawing
 * insets: a phone on its side has its status bar, navigation bar and camera
 * cutout down the short edges, and the player's content keeps clear of all
 * three while its backdrop still runs underneath them.
 */
@Composable
internal fun LandscapePlayerLayout(
    pane: PlayerPane,
    background: @Composable (Modifier) -> Unit,
    /** The sleeve; handed a modifier that already fixes its square size, and whether the Automix
     * aura should be clipped to the sleeve's rounded shape (desktop) rather than its square bounds. */
    artwork: @Composable (Modifier, glowRounded: Boolean) -> Unit,
    /** The row under the sleeve, emitted into its column. */
    actions: @Composable () -> Unit,
    /**
     * Where the sound is coming out, under the desktop controls. The desktop player has no
     * capsule row, so without this nothing on the page says the music is on another device.
     */
    outputCaption: @Composable () -> Unit = {},
    /**
     * Credits, scrubber, transport and volume. On a desktop window this sits
     * directly under the sleeve in the left column and is always visible, so
     * the right column is free for the lyric sheet; on a phone-height window it
     * is the right column's main pane instead, exactly as before.
     */
    controls: @Composable (compact: Boolean) -> Unit,
    /** The lyric sheet. [compact] is a phone-height window. */
    lyricsPane: @Composable (compact: Boolean) -> Unit,
    queuePane: @Composable () -> Unit,
    hasLyrics: Boolean = true,
    onToggleLyrics: (() -> Unit)? = null,
    onToggleQueue: (() -> Unit)? = null,
    onOpenConnect: (() -> Unit)? = null,
    volumeLevel: (() -> Float)? = null,
    onVolumeChange: ((Float) -> Unit)? = null,
    onVolumeChangeFinished: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.fillMaxSize()) {
        background(Modifier.fillMaxSize())

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                // The status bar counted whether or not it is showing, so the
                // layout holds still when the player hides it.
                .windowInsetsPadding(WindowInsets.safeDrawing.union(stableStatusBarInsets())),
            contentAlignment = Alignment.TopCenter,
        ) {
            val compact = maxHeight < LANDSCAPE_COMPACT_HEIGHT
            val gutter = if (compact) LANDSCAPE_GUTTER_COMPACT else PLAYER_GUTTER

            if (compact) {
                // A phone-height window keeps its traditional 2-column layout
                // where the controls live on the right column by default.
                val shown = pane
                Row(
                    modifier = Modifier
                        .widthIn(max = LANDSCAPE_PLAYER_MAX_WIDTH)
                        .fillMaxSize()
                        .padding(
                            top = LANDSCAPE_HANDLE_STRIP,
                            bottom = 8.dp,
                        ),
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .padding(horizontal = gutter),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Top,
                    ) {
                        BoxWithConstraints(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            contentAlignment = Alignment.Center,
                        ) {
                            artwork(Modifier.size(minOf(maxWidth, maxHeight)), false)
                        }
                        Spacer(Modifier.height(12.dp))
                        actions()
                    }

                    AnimatedContent(
                        targetState = shown,
                        transitionSpec = {
                            fadeIn(
                                tween(
                                    LANDSCAPE_PANE_FADE_IN_MS,
                                    delayMillis = LANDSCAPE_PANE_FADE_IN_DELAY_MS,
                                ),
                            ) togetherWith fadeOut(tween(LANDSCAPE_PANE_FADE_OUT_MS))
                        },
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        label = "landscapePane",
                    ) { paneShown ->
                        when (paneShown) {
                            PlayerPane.Main -> Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = gutter),
                                contentAlignment = Alignment.Center,
                            ) {
                                controls(compact)
                            }
                            PlayerPane.Lyrics -> Box(
                                Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = PLAYER_GUTTER),
                            ) {
                                lyricsPane(compact)
                            }
                            PlayerPane.Queue -> Box(
                                Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = PLAYER_GUTTER),
                            ) {
                                queuePane()
                            }
                        }
                    }
                }
            } else {
                // BitChord-PC FullScreenPlayer (`FullScreenPlayer.tsx` lines 780 & 889-1107):
                // Single centered `--art` column by default (`pane == PlayerPane.Main`), smoothly gliding
                // into the 2-column split ONLY when Lyrics (`pane == PlayerPane.Lyrics`) or Up Next (`pane == PlayerPane.Queue`) is toggled open.
                val showRightPane = pane == PlayerPane.Lyrics || pane == PlayerPane.Queue
                var lastRightPane by remember { mutableStateOf(PlayerPane.Lyrics) }
                if (showRightPane) lastRightPane = pane

                val splitProgress by animateFloatAsState(
                    targetValue = if (showRightPane) 1f else 0f,
                    animationSpec = tween(
                        durationMillis = DESKTOP_SPLIT_ANIMATION_MS,
                        easing = FastOutSlowInEasing,
                    ),
                    label = "desktopSplitProgress",
                )

                val windowW = maxWidth
                val windowH = maxHeight
                // `--art: min(32vw, calc(100dvh - 330px), 720px)` in `FullScreenPlayer.tsx` line 811
                val artSide = minOf(windowW * 0.32f, (windowH - 330.dp).coerceAtLeast(200.dp), 720.dp)
                val artToControlsGap = (windowH * 0.032f).coerceIn(20.dp, 32.dp)

                BoxWithConstraints(
                    modifier = Modifier
                        .widthIn(max = 1680.dp)
                        .fillMaxSize()
                        .padding(
                            horizontal = (windowW * 0.09f).coerceIn(24.dp, 160.dp),
                            vertical = 48.dp,
                        ),
                ) {
                    val totalWidth = maxWidth
                    val colWidth = totalWidth / 2
                    val centerOffset = totalWidth / 4
                    val playerOffsetX = centerOffset * (1f - splitProgress)
                    val resolvedArtSide = artSide.coerceAtMost(colWidth - 24.dp)
                    val morphState = LocalPlayerMorphState.current
                    var fullArtRect by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }

                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .width(colWidth)
                            .offset(x = playerOffsetX),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            modifier = Modifier.width(resolvedArtSide),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(resolvedArtSide)
                                    .onGloballyPositioned { coords ->
                                        fullArtRect = coords.boundsInWindow()
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                artwork(
                                    Modifier
                                        .size(resolvedArtSide)
                                        .graphicsLayer {
                                            val p = morphState.progress.coerceIn(0f, 1f)
                                            val from = morphState.pillArtworkRect
                                            val to = fullArtRect
                                            if (p < 0.999f && from != null) {
                                                if (to != null && to.width > 0f && to.height > 0f) {
                                                    translationX = (from.center.x - to.center.x) * (1f - p)
                                                    translationY = (from.center.y - to.center.y) * (1f - p)
                                                    scaleX = lerp(from.width / to.width, 1f, p)
                                                    scaleY = lerp(from.height / to.height, 1f, p)
                                                } else {
                                                    alpha = 0f
                                                }
                                            }
                                        },
                                    true,
                                )
                            }
                            Spacer(Modifier.height(artToControlsGap))
                            Box(Modifier.graphicsLayer { alpha = morphState.contentAlpha }) {
                                controls(false)
                            }
                            Spacer(Modifier.height(6.dp))
                            Box(Modifier.graphicsLayer { alpha = morphState.contentAlpha }) {
                                outputCaption()
                            }
                        }
                    }

                    if (splitProgress > 0f) {
                        val slideOffset = 28.dp * (1f - splitProgress)
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .width(colWidth)
                                .offset(x = colWidth + slideOffset)
                                .graphicsLayer {
                                    alpha = splitProgress.coerceIn(0f, 1f) * morphState.contentAlpha
                                },
                        ) {
                            AnimatedContent(
                                targetState = lastRightPane,
                                transitionSpec = {
                                    fadeIn(
                                        tween(
                                            LANDSCAPE_PANE_FADE_IN_MS,
                                            delayMillis = LANDSCAPE_PANE_FADE_IN_DELAY_MS,
                                        ),
                                    ) togetherWith fadeOut(tween(LANDSCAPE_PANE_FADE_OUT_MS))
                                },
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = PLAYER_GUTTER),
                                label = "landscapePane",
                            ) { paneShown ->
                                when (paneShown) {
                                    PlayerPane.Main,
                                    PlayerPane.Lyrics -> lyricsPane(false)
                                    PlayerPane.Queue -> queuePane()
                                }
                            }
                        }
                    }
                }

                // Bottom-left Lyrics corner toggle (`FullScreenPlayer.tsx` line 1050: `bottom-5 left-5 size-8`)
                val cornerAlpha = LocalPlayerMorphState.current.contentAlpha
                if (onToggleLyrics != null) {
                    val lyricsActive = pane == PlayerPane.Lyrics
                    FullScreenCornerChromeButton(
                        onClick = onToggleLyrics,
                        active = lyricsActive,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(start = 20.dp, bottom = 20.dp)
                            .graphicsLayer { alpha = cornerAlpha },
                    ) { tint ->
                        Icon(
                            imageVector = if (lyricsActive) AppleIcons.LyricsActive else AppleIcons.Lyrics,
                            contentDescription = stringResource(if (lyricsActive) Res.string.close_lyrics else Res.string.open_lyrics),
                            tint = tint,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }

                // Bottom-right Volume + Connect + Up Next corner chrome (`FullScreenPlayer.tsx` lines 1060-1107)
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 20.dp, bottom = 20.dp)
                        .graphicsLayer { alpha = cornerAlpha },
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (volumeLevel != null && onVolumeChange != null) {
                        FullScreenCornerVolumeControl(
                            volumeLevel = volumeLevel,
                            onVolumeChange = onVolumeChange,
                            onVolumeChangeFinished = onVolumeChangeFinished,
                        )
                    }
                    if (onOpenConnect != null) {
                        FullScreenCornerChromeButton(
                            onClick = onOpenConnect,
                            active = false,
                        ) { tint ->
                            Icon(
                                imageVector = LucideIcons.Smartphone,
                                contentDescription = "Devices",
                                tint = tint,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                    if (onToggleQueue != null) {
                        val queueActive = pane == PlayerPane.Queue
                        FullScreenCornerChromeButton(
                            onClick = onToggleQueue,
                            active = queueActive,
                        ) { tint ->
                            Icon(
                                imageVector = AppleIcons.UpNext,
                                contentDescription = stringResource(Res.string.queue),
                                tint = tint,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }

            // Top grabber (`FullScreenPlayer.tsx` line 847: `h-1 w-9 rounded-pill bg-white/30 hover:w-11 hover:bg-white/55`)
            val grabberInteraction = remember { MutableInteractionSource() }
            val grabberHovered by grabberInteraction.collectIsHoveredAsState()
            val grabberWidth by animateDpAsState(
                targetValue = if (grabberHovered) 44.dp else 36.dp,
                animationSpec = tween(150),
                label = "fsGrabberWidth",
            )
            Box(
                Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 10.dp)
                    .hoverable(grabberInteraction)
                    .width(grabberWidth)
                    .height(4.dp)
                    .clip(RoundedCornerShape(percent = 50))
                    .background(Color.White.copy(alpha = if (grabberHovered) 0.55f else 0.30f)),
            )
        }
    }
}

@Composable
private fun FullScreenCornerChromeButton(
    onClick: () -> Unit,
    active: Boolean,
    modifier: Modifier = Modifier,
    hoverSource: MutableInteractionSource? = null,
    content: @Composable (tint: Color) -> Unit,
) {
    val interaction = hoverSource ?: remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val pressInteraction = remember { MutableInteractionSource() }
    val pressed by pressInteraction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.90f else 1f,
        animationSpec = tween(100),
        label = "fsCornerScale",
    )
    val tint = when {
        active || hovered -> Color.White
        else -> Color.White.copy(alpha = 0.62f)
    }
    Box(
        modifier
            .size(32.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .background(
                when {
                    hovered -> Color.White.copy(alpha = 0.12f)
                    active -> Color.White.copy(alpha = 0.08f)
                    else -> Color.Transparent
                },
            )
            .hoverable(interaction)
            .clickable(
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
private fun FullScreenCornerVolumeControl(
    volumeLevel: () -> Float,
    onVolumeChange: (Float) -> Unit,
    onVolumeChangeFinished: (() -> Unit)?,
) {
    val speakerHover = remember { MutableInteractionSource() }
    val speakerHovered by speakerHover.collectIsHoveredAsState()
    val sliderHover = remember { MutableInteractionSource() }
    val sliderHovered by sliderHover.collectIsHoveredAsState()
    var open by remember { mutableStateOf(false) }
    var wheelTick by remember { mutableStateOf(0) }
    var lastNonZero by remember { mutableStateOf(0.8f) }
    val currentLevel = volumeLevel()
    if (currentLevel > 0.01f) lastNonZero = currentLevel
    val updatedLevel by rememberUpdatedState(currentLevel)
    val updatedOnChange by rememberUpdatedState(onVolumeChange)
    val updatedOnFinished by rememberUpdatedState(onVolumeChangeFinished)

    val engaged = speakerHovered || sliderHovered
    LaunchedEffect(open, engaged, wheelTick) {
        if (!open || engaged) return@LaunchedEffect
        delay(if (wheelTick > 0) 1_100L else 600L)
        if (!speakerHovered && !sliderHovered) {
            open = false
            wheelTick = 0
        }
    }

    val sliderAlpha by animateFloatAsState(
        targetValue = if (open) 1f else 0f,
        animationSpec = tween(150),
        label = "fsVolAlpha",
    )

    Row(
        modifier = Modifier
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Main)
                        if (event.type == PointerEventType.Scroll) {
                            val deltaY = event.changes.firstOrNull()?.scrollDelta?.y ?: 0f
                            if (deltaY != 0f) {
                                val step = if (deltaY < 0f) 0.05f else -0.05f
                                val next = (updatedLevel + step).coerceIn(0f, 1f)
                                if (next != updatedLevel) {
                                    open = true
                                    wheelTick++
                                    updatedOnChange(next)
                                    updatedOnFinished?.invoke()
                                    event.changes.forEach { it.consume() }
                                }
                            }
                        }
                    }
                }
            },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (sliderAlpha > 0.01f) {
            Box(
                Modifier
                    .width(96.dp)
                    .hoverable(sliderHover)
                    .graphicsLayer { alpha = sliderAlpha },
            ) {
                ThinSlider(
                    value = currentLevel,
                    onValueChange = onVolumeChange,
                    onValueChangeFinished = onVolumeChangeFinished,
                    idleHeight = 4.dp,
                    activeHeight = 8.dp,
                )
            }
        }
        FullScreenCornerChromeButton(
            onClick = {
                wheelTick = 0
                open = !open
            },
            active = open || currentLevel <= 0.001f,
            hoverSource = speakerHover,
        ) { tint ->
            AppleVolumeIcon(
                level = currentLevel,
                size = 18.dp,
                tint = tint,
            )
        }
    }
}

/** The aura only dips to two-thirds between beats: a bloom that vanished entirely read as a flicker. */
private const val GLOW_REST = 0.66f

/** The aura's peak opacity. Full-strength white over the backdrop read as a blown-out halo. */
private const val GLOW_PEAK = 0.5f

/** Aura radius as a multiple of the sleeve's shorter side, so it reaches past the corners. */
private const val GLOW_RADIUS = 0.95f

/**
 * The landscape player's sleeve: the still cover, and over it the looping
 * clip when there is one.
 *
 * Draws from the screen's own [request][PlayerArtwork.request] rather than a
 * request of its own, so it shares the portrait sleeve's bitmap, its retries
 * and its [loaded][PlayerArtwork.loaded] — rotating never reloads the cover.
 *
 * The clip keeps playing whichever pane is up. The portrait player stops it
 * because its sleeve shrinks to a thumbnail behind a panel; this one never
 * shrinks.
 */
@Composable
internal fun LandscapeArtwork(
    artRequest: ImageRequest,
    artLoaded: Boolean,
    onArtState: (AsyncImagePainter.State) -> Unit,
    canvas: CanvasArtwork?,
    canvasRendered: Boolean,
    isPlaying: Boolean,
    onCanvasRenderedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    /** Halts the clip for a transition — see [CanvasArtworkPlayer]'s own. */
    pausedForTransition: Boolean = false,
    /**
     * The sleeve's shape, asked for each frame: its corner rounds off into the
     * mini player's cover's as the player docks into it.
     */
    sleeveShape: () -> Shape = { LandscapeArtShape },
    /** How much of the sleeve's shadow is cast, 1 at rest. */
    shadowFraction: () -> Float = { 1f },
    /**
     * The colour of the aura that blooms around the sleeve while an Automix blend runs. Tint it
     * with the artwork's own palette where one is at hand; it defaults to a neutral light.
     */
    glowColor: Color = Ink,
    /**
     * Clip the Automix aura to the sleeve's rounded shape rather than its square bounds. The
     * desktop player sets this so the white bloom that pulses during a blend reads as a rounded
     * halo, not a square flash; the phone-landscape player leaves it off and is unchanged.
     */
    glowRounded: Boolean = false,
    overlay: @Composable BoxScope.() -> Unit = {},
) {
    val casts = artLoaded || canvasRendered
    // The same clock the scrubber and the "Mixing" label breathe on, so the aura pulses in step
    // with them: the beat on a phone, the desktop's slow breath where the sleeve is rounded (the
    // desktop window — see [PlayerScrubber]'s slowMixPulse). Held as a State and read only inside
    // the draw below: the blend republishes every fade tick, and collecting it by value here
    // would recompose the sleeve for a change only the canvas needs.
    val mixBlend = PlayerSettings.smartMixBlend.collectAsStateWithLifecycle()
    val reduceAnimation by PlayerSettings.reduceAnimation.collectAsStateWithLifecycle()
    val glowPulse = rememberMixPulse({ mixBlend.value }, enabled = !reduceAnimation, slow = glowRounded)
    Box(
        modifier = modifier
            // Behind the sleeve, bleeding past its edges: a soft bloom that fades in with the
            // blend and beats with it. Read in the draw, so the pulse repaints the aura every
            // frame without recomposing the sleeve.
            .drawBehind {
                val cover = glowPulse.cover
                if (cover <= 0f) return@drawBehind
                val alpha = cover * glowPulse.alpha(1f, restShare = GLOW_REST) * GLOW_PEAK
                if (alpha <= 0f) return@drawBehind
                val radius = size.minDimension * GLOW_RADIUS
                val brush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0.42f to Color.Transparent,
                        0.66f to glowColor.copy(alpha = alpha),
                        1f to Color.Transparent,
                    ),
                    center = center,
                    radius = radius,
                )
                if (glowRounded) {
                    val outline = sleeveShape().createOutline(size, layoutDirection, this)
                    clipPath(Path().apply { addOutline(outline) }) {
                        drawRect(brush = brush)
                    }
                } else {
                    drawRect(brush = brush)
                }
            },
    ) {
        // Electron's `FullScreenPlayer.tsx` line 914-917 ambient artwork glow:
        // blurred saturated copy shifted 8dp down behind the cover.
        if (artLoaded && canvas == null) {
            AsyncImage(
                model = artRequest,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                colorFilter = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(2f) }),
                modifier = Modifier
                    .fillMaxSize()
                    .offset(y = 8.dp)
                    .graphicsLayer {
                        scaleX = 0.96f
                        scaleY = 0.96f
                        alpha = 0.40f * shadowFraction()
                    }
                    .blur(20.dp, edgeTreatment = BlurredEdgeTreatment.Unbounded),
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                // What `.shadow` and then `.clip` laid down, asked for in the
                // layers' own blocks so a docking player can move them
                // without recomposing the sleeve.
                //
                // Only cast once there is a picture: on the flat placeholder
                // tile a shadow reads as a second, darker square.
                .graphicsLayer {
                    shadowElevation = if (casts) 24.dp.toPx() * shadowFraction() else 0f
                    shape = sleeveShape()
                    // As `.shadow` did: it clips only when it casts.
                    clip = casts
                }
                .graphicsLayer {
                    shape = sleeveShape()
                    clip = true
                }
                .background(Color.Black.copy(alpha = 0.18f))
                .border(0.5.dp, Color.White.copy(alpha = 0.14f), sleeveShape()),
            contentAlignment = Alignment.Center,
        ) {
            if (!artLoaded && !canvasRendered) {
                Icon(
                    imageVector = BitChordIcons.MusicNote,
                    contentDescription = null,
                    tint = Ink.copy(alpha = 0.35f),
                    modifier = Modifier.fillMaxSize(0.36f),
                )
            }
            AsyncImage(
                model = artRequest,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                onState = onArtState,
                // Not drawn under a clip that got there first — see the
                // portrait sleeve's note on TextureView stacking order.
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithContent { if (artLoaded || !canvasRendered) drawContent() },
            )
            canvas?.let { clip ->
                CanvasArtworkPlayer(
                    canvas = clip,
                    isPlaying = isPlaying,
                    pausedForTransition = pausedForTransition,
                    onRenderedChanged = onCanvasRenderedChange,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        overlay()
    }
}

/**
 * The landscape player's right column in its main state: where the session
 * came from, the credits, the current line, the scrubber, the transport and
 * the volume bar — the portrait half-player, less the row the left column
 * already has.
 *
 * Centred in the column rather than pinned to its foot: there is no artwork
 * above it here to hand the spare height to.
 */
@Composable
internal fun LandscapeMainPane(
    compact: Boolean,
    /** "Playing from …", or null where Settings hides it. */
    caption: String?,
    onOpenCaption: () -> Unit,
    credits: @Composable () -> Unit,
    /** The one-line lyric over the scrubber; null where synced lyrics are off. */
    lyricStrip: (@Composable () -> Unit)?,
    scrubber: @Composable () -> Unit,
    transport: @Composable () -> Unit,
    /** Null where Settings hides the volume bar. */
    volume: (@Composable () -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .widthIn(max = PLAYER_MAX_WIDTH)
            .fillMaxWidth(),
    ) {
        if (caption != null) {
            PlaybackOriginCaption(
                text = caption,
                onClick = onOpenCaption,
                textAlign = TextAlign.Start,
                contentPadding = PaddingValues(vertical = 2.dp),
            )
            Spacer(Modifier.height(if (compact) 4.dp else 8.dp))
        }
        credits()
        Spacer(Modifier.height(if (compact) 2.dp else 10.dp))
        lyricStrip?.invoke()
        scrubber()
        Spacer(Modifier.height(if (compact) 0.dp else 8.dp))
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            transport()
        }
        if (volume != null) {
            Spacer(Modifier.height(if (compact) 0.dp else 12.dp))
            volume()
        }
    }
}

/**
 * Title, artist, like and the three-dot menu, for the landscape player.
 *
 * Marquee rather than a plain ellipsis, matching the portrait player: a tablet
 * is wider, not infinitely wide, and a long title truncated on the one surface
 * with room to scroll it would be the odd one out.
 */
@Composable
internal fun LandscapeCredits(
    song: Song,
    signedIn: Boolean,
    likeStatus: LikeStatus,
    /** The menu glyph is briefly the undo arrow after a quality upgrade. */
    showRevertCue: Boolean,
    onToggleLike: () -> Unit,
    onOpenMenu: () -> Unit,
    onOpenAlbum: (String) -> Unit,
    /** Null browse id for anyone but the lead credit — see [NowPlayingScreen]. */
    onOpenArtist: (browseId: String?, name: String) -> Unit,
    modifier: Modifier = Modifier,
    /** Reports where the "…" button is, in window coordinates; see [NowPlayingScreen]. */
    onMenuAnchor: ((Rect) -> Unit)? = null,
    /** A hold on the star: save the song to a playlist. */
    onHoldLike: (() -> Unit)? = null,
) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Crossfade(
            targetState = Triple(song.title, song.artist, song.albumName),
            animationSpec = tween(durationMillis = 300),
            modifier = Modifier.weight(1f),
            label = "landscapeCredits",
        ) {
            Column {
                var titleOverflowing by remember { mutableStateOf(false) }
                MarqueeText(
                    text = song.title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 17.sp,
                        lineHeight = 22.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = Color.White,
                    onOverflowChange = { titleOverflowing = it },
                    leading = if (song.isExplicit == true) {
                        { ExplicitBadge(Color.White.copy(alpha = 0.75f)) }
                    } else {
                        null
                    },
                    onClick = song.albumId?.let { id -> { onOpenAlbum(id) } },
                    modifier = Modifier,
                )
                Spacer(Modifier.height(2.dp))
                val alb = song.albumName?.takeIf { it.isNotBlank() }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ArtistCreditsMarquee(
                        text = song.artist,
                        credits = remember(song.artist, song.artists, song.artistId) {
                            artistCredits(song.artist, song.artists, song.artistId)
                        },
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontSize = 15.sp,
                            lineHeight = 20.sp,
                            fontWeight = FontWeight.Normal,
                        ),
                        color = Color.White.copy(alpha = 0.60f),
                        startDelayMillis = if (titleOverflowing) MARQUEE_ARTIST_STAGGER_MS else 0L,
                        onOpenArtist = onOpenArtist,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (alb != null) {
                        Text(
                            text = " · ",
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontSize = 15.sp,
                                lineHeight = 20.sp,
                                fontWeight = FontWeight.Normal,
                            ),
                            color = Color.White.copy(alpha = 0.60f),
                            maxLines = 1,
                        )
                        val albInteraction = remember { MutableInteractionSource() }
                        val albHovered by albInteraction.collectIsHoveredAsState()
                        val albumId = song.albumId
                        Text(
                            text = alb,
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontSize = 15.sp,
                                lineHeight = 20.sp,
                                fontWeight = FontWeight.Normal,
                                textDecoration = if (albHovered && albumId != null) {
                                    androidx.compose.ui.text.style.TextDecoration.Underline
                                } else {
                                    androidx.compose.ui.text.style.TextDecoration.None
                                },
                            ),
                            color = if (albHovered && albumId != null) {
                                Color.White.copy(alpha = 0.85f)
                            } else {
                                Color.White.copy(alpha = 0.60f)
                            },
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .hoverable(albInteraction)
                                .then(
                                    if (albumId != null) {
                                        Modifier.clickable(
                                            interactionSource = albInteraction,
                                            indication = null,
                                            onClick = { onOpenAlbum(albumId) },
                                        )
                                    } else {
                                        Modifier
                                    },
                                ),
                        )
                    }
                }
            }
        }
        Spacer(Modifier.width(12.dp))
        // `actionPillStyle` in `FullScreenPlayer.tsx` line 791: `size-8 rounded-full bg-quinary hover:bg-quaternary`
        if (signedIn && song.localUri == null) {
            val liked = likeStatus == LikeStatus.LIKE
            val likeHover = remember { MutableInteractionSource() }
            val isLikeHovered by likeHover.collectIsHoveredAsState()
            Box(
                Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = if (isLikeHovered) 0.18f else 0.10f))
                    .hoverable(likeHover)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onToggleLike,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (liked) AppleIcons.StarFilled else AppleIcons.Star,
                    contentDescription = stringResource(
                        if (liked) Res.string.remove_from_liked else Res.string.like,
                    ),
                    tint = Color.White,
                    modifier = Modifier.size(18.dp),
                )
            }
            Spacer(Modifier.width(8.dp))
        }
        Box(
            if (onMenuAnchor != null) {
                Modifier.onGloballyPositioned { onMenuAnchor(it.boundsInWindow()) }
            } else {
                Modifier
            },
        ) {
            val menuHover = remember { MutableInteractionSource() }
            val isMenuHovered by menuHover.collectIsHoveredAsState()
            Box(
                Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = if (isMenuHovered) 0.18f else 0.10f))
                    .hoverable(menuHover)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onOpenMenu,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (showRevertCue) Icons.AutoMirrored.Rounded.Undo else LucideIcons.MoreHorizontal,
                    contentDescription = stringResource(Res.string.more),
                    tint = Color.White,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

/**
 * The landscape player's right column with the lyrics open: the sheet, and
 * under it the romanize / source / translate bar.
 *
 * The bar is where the portrait player's status line and its two floating
 * toggles went. There the line sits over the scrubber and the toggles float
 * over the foot of the words; here there is no scrubber beside the lyrics, and
 * the bar gives all three a place of their own that costs the sheet no lines.
 */
@Composable
internal fun LandscapeLyricsPane(
    hasLyrics: Boolean,
    /** Shown in place of the sheet while there are no lines to draw. */
    placeholder: String,
    status: String,
    onStatusClick: () -> Unit,
    /** Whether lines are being picked, which is what the bar stands in for. */
    picking: Boolean = false,
    /** The pick bar itself, drawn in place of the row below. */
    pickBar: @Composable () -> Unit = {},
    romanizationToggle: @Composable () -> Unit,
    translationToggle: @Composable () -> Unit,
    /**
     * Whether the romanize / source / translate bar sits under the sheet. A
     * desktop window folds it into the hover toolbar and shows the sheet
     * alone; every other caller keeps it.
     */
    showBar: Boolean = true,
    /** True in the side panel: shows the hover toolbar inside a floating `liquid-glass` pill. */
    floatingPill: Boolean = false,
    /** Shows Electron's hover-only toolbar at the top of the lyrics pane when [!showBar]. */
    hoverToolbar: Boolean = true,
    currentLyricsSource: LyricsSource? = null,
    lyricsProviderStates: Map<LyricsSource, LyricsProviderState> = emptyMap(),
    onSelectLyricsProvider: ((LyricsSource) -> Unit)? = null,
    modifier: Modifier = Modifier,
    panel: @Composable (Modifier) -> Unit,
) {
    val paneInteraction = remember { MutableInteractionSource() }
    val paneHovered by paneInteraction.collectIsHoveredAsState()
    var providerMenuOpen by remember { mutableStateOf(false) }
    val toolbarVisible = paneHovered || providerMenuOpen
    val toolbarAlpha by animateFloatAsState(
        targetValue = if (toolbarVisible) 1f else 0f,
        animationSpec = tween(200),
        label = "lyricsHoverToolbarAlpha",
    )
    val toolbarScale by animateFloatAsState(
        targetValue = if (toolbarVisible) 1f else 0.98f,
        animationSpec = tween(200),
        label = "lyricsHoverToolbarScale",
    )
    val isDarkTint = LocalPlayerTint.current == Ink
    val pillFill = if (isDarkTint) Color(0xCC242428) else Color(0xDDF4F4F7)
    val pillBorder = LocalPlayerTint.current.copy(alpha = if (isDarkTint) 0.18f else 0.10f)

    val openProviderChooser = {
        if (onSelectLyricsProvider != null) {
            providerMenuOpen = !providerMenuOpen
        } else {
            onStatusClick()
        }
    }

    Column(modifier = modifier.fillMaxSize().hoverable(paneInteraction)) {
        if (!showBar && hoverToolbar && !floatingPill && !picking) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 4.dp)
                    .graphicsLayer { alpha = toolbarAlpha },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box {
                    LyricsProviderPillButton(
                        status = status,
                        onClick = openProviderChooser,
                        enabled = toolbarAlpha > 0.05f || providerMenuOpen,
                    )
                    if (providerMenuOpen && onSelectLyricsProvider != null) {
                        LyricsProviderDropdown(
                            currentSource = currentLyricsSource,
                            states = lyricsProviderStates,
                            onSelect = { source ->
                                providerMenuOpen = false
                                onSelectLyricsProvider(source)
                            },
                            onOpenSettings = {
                                providerMenuOpen = false
                                PlayerPlatform.host.openSettings()
                            },
                            onDismiss = { providerMenuOpen = false },
                        )
                    }
                }
                LyricsSettingsPillButton(
                    enabled = toolbarAlpha > 0.05f,
                    onClick = { PlayerPlatform.host.openSettings() },
                )
            }
        }
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            if (hasLyrics) {
                panel(Modifier.fillMaxSize())
            } else {
                // Held at a fixed line rather than through
                // [LyricsUnavailableLine] or [LyricsLoadingLine]: those fade
                // out after a few seconds, which here would leave the whole
                // column blank for as long as the track keeps playing.
                Text(
                    text = placeholder,
                    style = MaterialTheme.typography.titleMedium,
                    color = LocalPlayerTint.current.copy(alpha = 0.6f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.align(Alignment.Center),
                )
            }

            if (!showBar && hoverToolbar && floatingPill && !picking && toolbarAlpha > 0.01f) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 6.dp, start = 8.dp, end = 8.dp)
                        .graphicsLayer {
                            alpha = toolbarAlpha
                            scaleX = toolbarScale
                            scaleY = toolbarScale
                        },
                ) {
                    Row(
                        modifier = Modifier
                            .shadow(10.dp, CircleShape, clip = false)
                            .clip(CircleShape)
                            .background(pillFill, CircleShape)
                            .border(0.5.dp, pillBorder, CircleShape)
                            .padding(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Box {
                            LyricsProviderPillButton(
                                status = status,
                                onClick = openProviderChooser,
                                enabled = toolbarAlpha > 0.05f || providerMenuOpen,
                            )
                            if (providerMenuOpen && onSelectLyricsProvider != null) {
                                LyricsProviderDropdown(
                                    currentSource = currentLyricsSource,
                                    states = lyricsProviderStates,
                                    onSelect = { source ->
                                        providerMenuOpen = false
                                        onSelectLyricsProvider(source)
                                    },
                                    onOpenSettings = {
                                        providerMenuOpen = false
                                        PlayerPlatform.host.openSettings()
                                    },
                                    onDismiss = { providerMenuOpen = false },
                                )
                            }
                        }
                        LyricsSettingsPillButton(
                            enabled = toolbarAlpha > 0.05f,
                            onClick = { PlayerPlatform.host.openSettings() },
                        )
                    }
                }
            }

            if (!showBar && hoverToolbar && hasLyrics && !picking && toolbarAlpha > 0.01f) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 16.dp)
                        .graphicsLayer {
                            alpha = toolbarAlpha
                            scaleX = toolbarScale
                            scaleY = toolbarScale
                        },
                ) {
                    Row(
                        modifier = Modifier
                            .shadow(12.dp, CircleShape, clip = false)
                            .clip(CircleShape)
                            .background(pillFill, CircleShape)
                            .border(0.5.dp, pillBorder, CircleShape)
                            .padding(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        romanizationToggle()
                        translationToggle()
                    }
                }
            }
        }
        // While a pick is open the row below gives way to the bar: the two
        // toggles in it would redraw the very lines the pick is indexing, and
        // the status line is the one thing the bar's own Cancel and Share sit
        // where.
        if (picking) {
            Box(Modifier.fillMaxWidth()) { pickBar() }
        } else if (showBar) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Fixed slots either side whether or not the toggles are drawn, so
            // the status line stays centred as lyrics arrive.
            Box(Modifier.size(34.dp)) { if (hasLyrics) romanizationToggle() }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                LyricsStatusWithChange(
                    status = status,
                    onStatusClick = onStatusClick,
                )
            }
            Box(Modifier.size(34.dp)) { if (hasLyrics) translationToggle() }
        }
        }
    }
}

@Composable
private fun LyricsProviderPillButton(
    status: String,
    onClick: () -> Unit,
    enabled: Boolean,
) {
    val label = remember(status) {
        val clean = status.trim()
        when {
            clean.isEmpty() -> "Lyrics"
            clean.startsWith("Lyrics by ", ignoreCase = true) -> clean.removePrefix("Lyrics by ").trim()
            clean.startsWith("Letra de ", ignoreCase = true) -> clean.removePrefix("Letra de ").trim()
            clean.startsWith("Lyrics: ", ignoreCase = true) -> clean.removePrefix("Lyrics: ").trim()
            else -> clean
        }.ifEmpty { "Lyrics" }
    }
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val tint = if (hovered) LocalPlayerTint.current else LocalPlayerTint.current.copy(alpha = 0.68f)
    val bgAlpha by animateFloatAsState(
        targetValue = if (hovered && enabled) 0.14f else 0f,
        animationSpec = tween(150),
        label = "providerPillHover",
    )
    Row(
        modifier = Modifier
            .height(28.dp)
            .clip(CircleShape)
            .background(LocalPlayerTint.current.copy(alpha = bgAlpha))
            .hoverable(interaction)
            .then(if (enabled) Modifier.pointerHoverIcon(PointerIcon.Hand) else Modifier)
            .clickable(
                enabled = enabled,
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Icon(
            imageVector = Icons.Rounded.KeyboardArrowDown,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(14.dp),
        )
    }
}

@Composable
private fun LyricsSettingsPillButton(
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val tint = if (hovered) LocalPlayerTint.current else LocalPlayerTint.current.copy(alpha = 0.68f)
    val bgAlpha by animateFloatAsState(
        targetValue = if (hovered && enabled) 0.14f else 0f,
        animationSpec = tween(150),
        label = "lyricsSettingsHover",
    )
    Box(
        modifier = Modifier
            .size(28.dp)
            .clip(CircleShape)
            .background(LocalPlayerTint.current.copy(alpha = bgAlpha))
            .hoverable(interaction)
            .then(if (enabled) Modifier.pointerHoverIcon(PointerIcon.Hand) else Modifier)
            .clickable(
                enabled = enabled,
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Rounded.Tune,
            contentDescription = "Settings",
            tint = tint,
            modifier = Modifier.size(16.dp),
        )
    }
}

@Composable
private fun LyricsProviderDropdown(
    currentSource: LyricsSource?,
    states: Map<LyricsSource, LyricsProviderState>,
    onSelect: (LyricsSource) -> Unit,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit,
) {
    val savedOrder by PlayerSettings.lyricsSourceOrder.collectAsStateWithLifecycle()
    val sources = remember(savedOrder) { LyricsSource.ordered(savedOrder) }
    val dark = LocalPlayerTint.current == Ink
    val menuFill = if (dark) Color(0xEB262628) else Color(0xEBF5F5F7)
    val menuBorder = if (dark) Color(0x30EBEBF5) else Color(0x4A3C3C43)
    val menuPrimary = if (dark) Color.White else Color(0xFF1C1C1E)
    val menuSecondary = if (dark) Color(0x99EBEBF5) else Color(0x993C3C43)
    val menuHover = if (dark) Color(0x1AFFFFFF) else Color(0x0F000000)
    val shape = RoundedCornerShape(16.dp)
    val positionProvider = remember {
        object : PopupPositionProvider {
            override fun calculatePosition(
                anchorBounds: IntRect,
                windowSize: IntSize,
                layoutDirection: LayoutDirection,
                popupContentSize: IntSize,
            ): IntOffset {
                val margin = 12
                val x = anchorBounds.left.coerceIn(margin, (windowSize.width - popupContentSize.width - margin).coerceAtLeast(margin))
                val belowY = anchorBounds.bottom + 6
                val y = if (belowY + popupContentSize.height <= windowSize.height - margin) {
                    belowY
                } else {
                    (anchorBounds.top - popupContentSize.height - 6).coerceAtLeast(margin)
                }
                return IntOffset(x, y)
            }
        }
    }
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }
    var lastInsidePressMs by remember { mutableStateOf(0L) }
    val latestOnDismiss by rememberUpdatedState(onDismiss)
    androidx.compose.runtime.DisposableEffect(Unit) {
        val listener = java.awt.event.AWTEventListener { event ->
            val me = event as? java.awt.event.MouseEvent ?: return@AWTEventListener
            if (me.id != java.awt.event.MouseEvent.MOUSE_PRESSED) return@AWTEventListener
            val w = javax.swing.SwingUtilities.getWindowAncestor(me.component) ?: me.component as? java.awt.Window
            if (w != null && w.isFocusableWindow) {
                javax.swing.SwingUtilities.invokeLater {
                    if (System.currentTimeMillis() - lastInsidePressMs > 120L) {
                        latestOnDismiss()
                    }
                }
            }
        }
        java.awt.Toolkit.getDefaultToolkit().addAWTEventListener(listener, java.awt.AWTEvent.MOUSE_EVENT_MASK)
        onDispose {
            java.awt.Toolkit.getDefaultToolkit().removeAWTEventListener(listener)
        }
    }
    val scale by animateFloatAsState(
        targetValue = if (entered) 1f else 0.92f,
        animationSpec = tween(150),
        label = "providerDropdownScale",
    )
    val alpha by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = tween(130),
        label = "providerDropdownAlpha",
    )

    Popup(
        popupPositionProvider = positionProvider,
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = false),
    ) {
        Column(
            Modifier
                .width(224.dp)
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            if (event.type == PointerEventType.Press) {
                                lastInsidePressMs = System.currentTimeMillis()
                            }
                        }
                    }
                }
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    this.alpha = alpha
                    transformOrigin = TransformOrigin(0f, 0f)
                }
                .shadow(20.dp, shape)
                .clip(shape)
                .background(menuFill, shape)
                .border(0.5.dp, menuBorder, shape)
                .padding(6.dp),
        ) {
            Text(
                text = "Providers",
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = menuSecondary,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            )
            HorizontalDivider(
                modifier = Modifier.padding(vertical = 2.dp),
                thickness = 0.5.dp,
                color = menuBorder,
            )
            sources.forEach { source ->
                val state = states[source] ?: LyricsProviderState.NOT_FETCHED
                val selected = source == currentSource
                val enabled = !selected && state != LyricsProviderState.NOT_FOUND
                val rowInteraction = remember { MutableInteractionSource() }
                val rowHovered by rowInteraction.collectIsHoveredAsState()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (rowHovered && enabled) menuHover else Color.Transparent)
                        .hoverable(rowInteraction)
                        .then(if (enabled) Modifier.pointerHoverIcon(PointerIcon.Hand) else Modifier)
                        .clickable(
                            enabled = enabled,
                            interactionSource = rowInteraction,
                            indication = null,
                            onClick = { onSelect(source) },
                        )
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(Modifier.size(14.dp), contentAlignment = Alignment.Center) {
                        if (selected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = menuPrimary,
                                modifier = Modifier.size(13.dp),
                            )
                        }
                    }
                    Text(
                        text = source.label,
                        fontSize = 13.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (state == LyricsProviderState.NOT_FOUND) menuSecondary else menuPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Box(Modifier.size(14.dp), contentAlignment = Alignment.Center) {
                        when {
                            state == LyricsProviderState.FETCHING -> CircularProgressIndicator(
                                modifier = Modifier.requiredSize(12.dp),
                                strokeWidth = 1.5.dp,
                                color = menuSecondary,
                            )
                            state == LyricsProviderState.FOUND -> Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = menuSecondary,
                                modifier = Modifier.size(13.dp),
                            )
                            state == LyricsProviderState.NOT_FOUND -> Icon(
                                imageVector = Icons.Rounded.Remove,
                                contentDescription = null,
                                tint = menuSecondary.copy(alpha = 0.7f),
                                modifier = Modifier.size(13.dp),
                            )
                        }
                    }
                }
            }
            HorizontalDivider(
                modifier = Modifier.padding(vertical = 2.dp),
                thickness = 0.5.dp,
                color = menuBorder,
            )
            val settingsInteraction = remember { MutableInteractionSource() }
            val settingsHovered by settingsInteraction.collectIsHoveredAsState()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (settingsHovered) menuHover else Color.Transparent)
                    .hoverable(settingsInteraction)
                    .pointerHoverIcon(PointerIcon.Hand)
                    .clickable(
                        interactionSource = settingsInteraction,
                        indication = null,
                        onClick = onOpenSettings,
                    )
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Lyric Settings…",
                    fontSize = 13.sp,
                    color = menuPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
