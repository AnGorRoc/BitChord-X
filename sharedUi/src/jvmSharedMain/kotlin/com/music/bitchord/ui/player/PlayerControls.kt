package com.music.bitchord.ui.player

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.unit.isSpecified
import com.music.bitchord.data.model.ArtistCredit
import com.music.bitchord.data.model.CreditSegment
import com.music.bitchord.data.model.creditSegments
import com.music.bitchord.sharedui.resources.*
import androidx.compose.animation.core.tween
import com.music.bitchord.ui.components.touchTarget

import org.jetbrains.compose.resources.DrawableResource
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.Crossfade
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import kotlinx.coroutines.launch
import androidx.compose.animation.scaleOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.foundation.indication
import androidx.compose.foundation.layout.absolutePadding
import androidx.compose.material3.ripple
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.stateDescription
import coil3.compose.AsyncImage
import com.music.bitchord.data.model.ROW_ART_PX
import com.music.bitchord.data.model.artworkAt
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.draw.alpha
import kotlinx.coroutines.delay
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.CastConnected
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.Watch
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import org.jetbrains.compose.resources.stringResource
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.vectorResource
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.music.bitchord.ui.components.LINE_FADE
import com.music.bitchord.ui.components.touchBleed
import com.music.bitchord.ui.graphics.fadingEdges
import com.music.bitchord.ui.haptics.Haptic
import com.music.bitchord.ui.haptics.rememberHaptics
import com.music.bitchord.ui.icons.BitChordIcons
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.data.NerdStats
import com.music.bitchord.data.listentogether.PartyMember
import com.music.bitchord.data.settings.TrackAnalysisState
import com.music.bitchord.data.settings.AudioQuality
import com.music.bitchord.data.model.Song
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

/**
 * How long the shuffle glyph ignores further taps after one lands.
 *
 * Toggling shuffle replaces the upcoming stretch of the live queue. A second
 * tap while that command is crossing the session boundary could otherwise ask
 * to undo work that has not landed yet. One tap is all a toggle can usefully
 * mean in that window, so the rest are dropped rather than queued behind it.
 */
private const val SHUFFLE_TAP_WINDOW_MS = 400L
/**
 * The same gate for AutoPlay, held longer because its work is heavier: the
 * toggle crosses to the playback service, tears down the in-flight suggestion
 * load, and then either strips AutoPlay's tracks out of the queue or goes back
 * to the network for a fresh set of them.
 */
private const val AUTOPLAY_TAP_WINDOW_MS = 700L

/**
 * "Playing from …", "Played by …" or the radio station — what the player is
 * playing *out of*, in the words the caption uses.
 */
@Composable
internal fun playbackOriginText(song: Song, playedBy: String?): String =
    playedBy?.let {
        stringResource(Res.string.played_by, it)
    } ?: song.radioName?.let {
        stringResource(Res.string.playing_radio, it)
    } ?: stringResource(
        Res.string.playing_from,
        song.playbackSource ?: song.albumName ?: stringResource(Res.string.queue),
    )

/**
 * The small caption naming what the player is playing out of — see
 * [playbackOriginText]. Tappable, back to that place.
 */
@Composable
internal fun PlaybackOriginCaption(
    text: String,
    onClick: () -> Unit,
    textAlign: TextAlign,
    /** Inside the touch target, so it widens what a finger can hit. */
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val chrome = LocalPlayerChrome.current
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall.copy(
            shadow = Shadow(
                color = Color.Black.copy(alpha = 0.55f),
                offset = Offset(0f, 1f),
                blurRadius = 4f,
            ),
        ),
        color = Color.White.copy(alpha = if (chrome) CHROME_FULL_ALPHA else 1f),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        textAlign = textAlign,
        modifier = modifier
            .additiveChrome(chrome)
            .clickable(onClick = onClick)
            .padding(contentPadding),
    )
}

/** How far [PlayerScrubber] draws its times above the slot they are laid out in. */
internal val SCRUBBER_LABEL_LIFT = 9.dp

@Composable
private fun ScrubberTimestamps(
    shown: () -> Float,
    durationMs: Long,
    tint: Color,
) {
    val elapsedSeconds by remember(shown, durationMs) {
        derivedStateOf {
            if (durationMs <= 0L) 0L else ((shown().coerceIn(0f, 1f) * durationMs).toLong() / 1000L)
        }
    }
    val elapsedText = remember(elapsedSeconds) {
        formatTime(elapsedSeconds * 1000L)
    }
    val showTotalDuration by PlayerSettings.showTotalDuration.collectAsStateWithLifecycle()
    // The right-hand time: the track's whole length if asked for, otherwise what is left.
    val remainingText = remember(elapsedSeconds, durationMs, showTotalDuration) {
        val totalSeconds = durationMs / 1000L
        if (showTotalDuration && durationMs > 0L) {
            formatTime(totalSeconds * 1000L)
        } else {
            "-" + formatTime((totalSeconds - elapsedSeconds).coerceAtLeast(0L) * 1000L)
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth().additiveChrome(LocalPlayerChrome.current),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = elapsedText,
            style = MaterialTheme.typography.labelMedium,
            color = tint,
        )
        Text(
            text = remainingText,
            style = MaterialTheme.typography.labelMedium,
            color = tint,
        )
    }
}

/**
 * The seek bar, with elapsed and remaining either side under it and
 * [centerLabel] — the quality badge — between them.
 */
@Composable
internal fun PlayerScrubber(
    /**
     * Where the handle is, read in here so the playhead's tick recomposes the
     * bar and its two times rather than the player the bar sits in.
     */
    shown: () -> Float,
    durationMs: Long,
    /** A version switch's wait, drawn along the bar — see [ThinSlider.loading]. */
    loading: Boolean,
    /** An analysed Automix handoff, drawn as a travelling sheen. */
    mixing: Boolean,
    transitionWindow: ClosedFloatingPointRange<Float>?,
    bestPartFraction: Float? = null,
    onScrub: (Float) -> Unit,
    onScrubFinished: () -> Unit,
    centerLabel: @Composable BoxScope.() -> Unit = {},
) {
    val currentShown = shown()
    // Held as a State and read only inside the bar's draw: the blend republishes
    // every fade tick, and collecting it by value here would recompose the
    // scrubber and its labels thirty times a second for a change only the
    // canvas needs.
    val mixBlend = PlayerSettings.smartMixBlend.collectAsStateWithLifecycle()
    val reduceAnimation by PlayerSettings.reduceAnimation.collectAsStateWithLifecycle()
    // One clock for the bar and the "Mixing" label, so they breathe on the same beat.
    val mixPulse = rememberMixPulse({ mixBlend.value }, enabled = !reduceAnimation)
    Column(Modifier.fillMaxWidth()) {
        ThinSlider(
            value = currentShown,
            onValueChange = onScrub,
            onValueChangeFinished = onScrubFinished,
            loading = loading,
            mixing = mixing,
            mixPulse = mixPulse,
            transitionWindow = transitionWindow,
            bestPartFraction = bestPartFraction,
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                // The slider's touch target extends well past the drawn bar,
                // so pull the labels back up under it.
                .offset(y = -SCRUBBER_LABEL_LIFT),
        ) {
            ScrubberTimestamps(
                shown = shown,
                durationMs = durationMs,
                tint = chromeWhite(0.55f),
            )
            // Pinned to the box's own centre rather than squeezed into the gap
            // between the two timestamps: that gap's width changes by a digit's
            // worth every time a minute rolls over. Cross-faded with "Mixing"
            // for as long as a blend holds the bar.
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer { alpha = 1f - mixPulse.cover },
            ) {
                centerLabel()
            }
            val mixingShown by remember { derivedStateOf { mixPulse.cover > 0f } }
            if (mixingShown) {
                MixingLabel(mixPulse, Modifier.align(Alignment.Center))
            }
        }
    }
}

/**
 * The scrubber's place while a broadcast plays: a bar that is always full,
 * with a highlight running along it, and the on-air plate under it where the
 * times would be. Not draggable — there is nowhere in a live window to go.
 */
@Composable
internal fun LiveScrubber() {
    val reduceAnimation by PlayerSettings.reduceAnimation.collectAsStateWithLifecycle()
    val sweep by rememberInfiniteTransition(label = "liveSweep").animateFloat(
        initialValue = -0.3f,
        targetValue = 1.3f,
        animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing)),
        label = "liveSweepAt",
    )
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        androidx.compose.foundation.Canvas(
            Modifier
                .fillMaxWidth()
                .height(4.dp),
        ) {
            val radius = androidx.compose.ui.geometry.CornerRadius(size.height / 2, size.height / 2)
            drawRoundRect(color = com.music.bitchord.ui.screens.OnAirRed.copy(alpha = 0.85f), cornerRadius = radius)
            if (!reduceAnimation) {
                val center = size.width * sweep
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        0f to Color.Transparent,
                        0.5f to Color.White.copy(alpha = 0.7f),
                        1f to Color.Transparent,
                        startX = center - size.width * 0.15f,
                        endX = center + size.width * 0.15f,
                    ),
                    cornerRadius = radius,
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.additiveChrome(LocalPlayerChrome.current),
        ) {
            com.music.bitchord.ui.screens.LiveBadge()
            Text(
                text = stringResource(Res.string.live_broadcast),
                style = MaterialTheme.typography.labelMedium,
                color = chromeWhite(0.7f),
            )
        }
    }
}

/**
 * "Mixing", in the quality badge's place while an Automix blend runs, breathing on the same
 * beat as the bar above it. Its opacity is read in a graphics layer, so the pulse redraws the
 * label every frame without recomposing it. Plain text in the badge's own type, no icon and
 * no glow: over artwork, a white haze reads as grey fog rather than light.
 */
@Composable
private fun MixingLabel(pulse: MixPulse, modifier: Modifier = Modifier) {
    Text(
        text = stringResource(Res.string.mixing),
        modifier = modifier
            // Opens the mix view. Plain text that takes taps: no padding, no
            // ripple, so it lays out exactly as the label always did and
            // nothing around it moves when it appears.
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() },
            ) { MixViewRequest.open = true }
            .graphicsLayer {
                alpha = pulse.cover * pulse.alpha(1f, restShare = MIXING_LABEL_REST)
                // A buffer to fade through would cut the blend below off from the backdrop.
                compositingStrategy = CompositingStrategy.ModulateAlpha
            }
            .additiveChrome(LocalPlayerChrome.current),
        style = MaterialTheme.typography.labelMedium.copy(
            fontWeight = FontWeight.Medium,
            fontSize = (MaterialTheme.typography.labelMedium.fontSize.value + BADGE_SIZE_BUMP).sp,
        ),
        color = chromeWhite(0.85f),
        maxLines = 1,
    )
}

/** How far "Upgrading quality" fades between breaths, and how long each half takes. */
private const val UPGRADING_PULSE_LOW = 0.4f
private const val UPGRADING_PULSE_MS = 900

/** The label dips only to half between beats: text fading further stops reading as a word. */
private const val MIXING_LABEL_REST = 0.5f

/**
 * Sp over labelMedium for the quality badge and what stands in for it. Was a
 * whole point at SemiBold, which shouted next to the timestamps either side.
 */
private const val BADGE_SIZE_BUMP = 0.5f

/**
 * The quality badge between the timestamps — "Lossless", "Hi-Res", a loading
 * shimmer while a lossless source is still being looked for.
 */
@Composable
internal fun PlaybackQualityLabel(
    song: Song,
    isLoading: Boolean,
    modifier: Modifier = Modifier,
) {
    val wifiQuality by PlayerSettings.audioQualityWifi.collectAsStateWithLifecycle()
    val cellularQuality by PlayerSettings.audioQualityCellular.collectAsStateWithLifecycle()
    val metered by PlayerSettings.meteredConnection.collectAsStateWithLifecycle()
    val ceilingOverride by PlayerSettings.streamCeilingOverride.collectAsStateWithLifecycle()
    val nerdStats by NerdStats.current.collectAsStateWithLifecycle()
    // Whether this playback session is even asking for a lossless stream — the
    // same computation SourceResolver.requestForNow() makes, mirrored here so
    // "Loading lossless" only appears when a lossless fetch is actually in
    // flight, not on every buffering YouTube track. Override included: while
    // the watch caps the stream nothing lossless is being looked for.
    val chosenQuality = if (metered == true) cellularQuality else wifiQuality
    val effectiveQuality = ceilingOverride
        ?.takeIf { it.ordinal < chosenQuality.ordinal }
        ?: chosenQuality
    // Whether a module is still racing YouTube for this exact track — see
    // [NerdStats.racingLossless]. YouTube can win that race and already be
    // playing while the module lookup is still running detached, and the badge
    // should keep saying "loading" through that stretch rather than going
    // blank only to possibly say "loading" again a moment later.
    val racingLossless by NerdStats.racingLossless.collectAsStateWithLifecycle()
    LosslessOrStats(
        isLoading = isLoading,
        stillRacing = song.videoId in racingLossless,
        losslessRequested = effectiveQuality == AudioQuality.LOSSLESS,
        nerdStats = nerdStats,
        modifier = modifier,
    )
}

/**
 * The foot of the sleeve: stats for nerds while that setting is on.
 * With the setting off, nothing is drawn.
 */
@Composable
internal fun SleeveNerdStats(
    song: Song,
    modifier: Modifier = Modifier,
) {
    val showNerdStats by PlayerSettings.showNerdStats.collectAsStateWithLifecycle()
    if (!showNerdStats) return
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier,
    ) {
        val nerdStats by NerdStats.current.collectAsStateWithLifecycle()
        val smartFadeOn by PlayerSettings.smartFadeEnabled.collectAsStateWithLifecycle()
        val smartAnalysis by PlayerSettings.smartAnalysis.collectAsStateWithLifecycle()
        val automixDetail by PlayerSettings.automixDetail.collectAsStateWithLifecycle()
        val cooling by PlayerSettings.automixCooling.collectAsStateWithLifecycle()
        // A party doesn't mix, and doesn't analyse for one either — see
        // [com.music.bitchord.playback.CrossfadeController]. So the two flows above
        // simply stop moving there, and the stats line has to say why rather than
        // leave their last values on screen as if they still described something.
        //
        // Read off the party rather than published as a third flow: it is the same
        // fact the controller and the analyzer each read for themselves, and a
        // mirror of it could only ever disagree.
        val inParty by remember {
            PlayerPlatform.host.party.map { it.inParty }.distinctUntilChanged()
        }.collectAsStateWithLifecycle(initialValue = PlayerPlatform.host.party.value.inParty)
        // A plain white line reads fine over the usual dark tile, but a light
        // stretch of an animated cover — sky, snow, a pale sleeve — washes it out
        // entirely. The shadow costs nothing on a dark background and is what
        // keeps it legible on a bright one.
        val nerdStyle = MaterialTheme.typography.labelSmall.copy(
            shadow = Shadow(
                color = Color.Black.copy(alpha = 0.55f),
                offset = Offset(0f, 1f),
                blurRadius = 4f,
            ),
        )
        val statsText = nerdStats?.describe()
            ?: if (song.videoId == "preview_bitchord_1") "FLAC · 24-bit / 96 kHz · 2840 kbps" else null
        statsText?.let { stats ->
            Text(
                text = stats,
                style = nerdStyle,
                color = Color.White.copy(alpha = 0.65f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
        // Only when Automix is actually switched on: otherwise this would
        // report on analysis nothing is going to use, which is noise rather
        // than a stat.
        if (smartFadeOn) {
            Text(
                // Both sides always named, even when they agree, so the line
                // reads the same way every time and the eye can find the half
                // it wants without re-parsing the sentence.
                text = when {
                    // Ahead of the video case because it is the broader one:
                    // in a party nothing is analysed for any song, video or
                    // not, so naming the video limitation there would describe
                    // a rule that is not the one in force.
                    inParty -> stringResource(Res.string.automix_stopped_in_party)
                    song.isVideoOrigin ->
                        stringResource(Res.string.automix_not_supported_video)
                    cooling && (
                        smartAnalysis.current == TrackAnalysisState.WAITING ||
                            smartAnalysis.next == TrackAnalysisState.WAITING
                        ) -> stringResource(Res.string.automix_waiting_cool)
                    // The detailed line once the controller has one: each song's
                    // grid, then the planned mix — the loops and what cleared them.
                    automixDetail != null -> automixDetail!!
                    else -> stringResource(
                        Res.string.automix_analysis_status,
                        smartAnalysis.current.localizedLabel(),
                        smartAnalysis.next.localizedLabel(),
                    )
                },
                style = nerdStyle,
                // Dimmer than the measured line above it: that one describes
                // the audio, this one describes the app, and the ranking
                // should show.
                color = Color.White.copy(alpha = 0.5f),
                // The detailed line runs long on a phone: a second line rather
                // than an ellipsis through the part that says what the mix is.
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/**
 * Previous, play/pause, next.
 *
 * [compact] is the landscape player on a phone, where the portrait player's
 * 100dp play target is a third of the window's height on its own.
 */
@Composable
internal fun TransportRow(
    isPlaying: Boolean,
    /** While the stream resolves and buffers, the play glyph would be a lie. */
    isLoading: Boolean,
    /**
     * Lit whenever back has something to do — a track to step to, or enough
     * elapsed to restart this one. Faded and inert, not removed, while a party
     * host holds the controls: the transport keeps its shape either way.
     */
    previousEnabled: Boolean,
    nextEnabled: Boolean,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    compact: Boolean = false,
    /**
     * How far the three targets reach above and below the row, read while
     * laying out. Positive into empty gaps around it; negative to hand back
     * height a tighter deck lays the row over its neighbours with, so a tap
     * on the seek bar or the volume bar never lands on a skip.
     */
    touchReach: () -> Dp = { 0.dp },
    /** False while a panel or the lyric picker covers the row: taps then skip the glyph motion. */
    animationsActive: Boolean = true,
    /** Forces a style instead of the setting's; the settings preview shows both. */
    classicOverride: Boolean? = null,
    /**
     * Settings preview only: each new value plays a tap on one button —
     * value % 3 is 0 for back, 1 for play/pause, 2 for next. Negative is none.
     */
    demoCue: Int = -1,
    /** Forces the layout instead of the setting's; the settings preview shows both. */
    spotifyOverride: Boolean? = null,
    /** Spotify layout only: the two modes either side of the skips. */
    shuffleEnabled: Boolean = false,
    repeatMode: Int = RepeatModes.OFF,
    onToggleShuffle: () -> Unit = {},
    onCycleRepeat: () -> Unit = {},
) {
    val spotifySetting by PlayerSettings.spotifyPlayerControls.collectAsStateWithLifecycle()
    val spotify = spotifyOverride ?: spotifySetting
    val playSize = if (compact) 58.dp else 74.dp
    val playTouch = if (compact) 76.dp else 92.dp
    val skipSize = if (compact) 44.dp else PLAYER_SKIP_ICON_SIZE
    val reduceAnimation by PlayerSettings.reduceAnimation.collectAsStateWithLifecycle()
    val classicSetting by PlayerSettings.classicPlayerControls.collectAsStateWithLifecycle()
    val classic = classicOverride ?: classicSetting
    val previousMotion = rememberPlayerSkipMotion(active = animationsActive, reduceMotion = reduceAnimation)
    val nextMotion = rememberPlayerSkipMotion(active = animationsActive, reduceMotion = reduceAnimation)
    val playPauseMotion = rememberExpandedPlayPauseMotion(
        isPlaying = isPlaying,
        active = animationsActive && !isLoading,
        reduceMotion = reduceAnimation,
    )
    val effectiveDemoCue = if (demoCue >= 0) demoCue else LocalPlayerControlsDemoCue.current
    fun cueFor(button: Int) = if (effectiveDemoCue >= 0 && effectiveDemoCue % 3 == button) effectiveDemoCue else -1
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        // Laid out as SpaceAround always was — the outer margins half a gap,
        // the glyphs where they have always been — but each button's cell takes
        // half the gap on either side of it, so the row has no dead space
        // between targets: a tap anywhere along it lands on the nearest button.
        // Every cell is also the row's full height, so the skips answer as tall
        // as the play button rather than just across their own glyph.
        val modeSlot = BOTTOM_ACTION_SIZE
        val gap = if (spotify) {
            ((maxWidth - PLAYER_SKIP_TOUCH_SIZE * 2 - playTouch - modeSlot * 2) / 5).coerceAtLeast(0.dp)
        } else {
            ((maxWidth - PLAYER_SKIP_TOUCH_SIZE * 2 - playTouch) / 3).coerceAtLeast(0.dp)
        }
        val skipCell = Modifier.width(PLAYER_SKIP_TOUCH_SIZE + gap).fillMaxHeight()
        Row(
            modifier = Modifier.fillMaxWidth().height(playTouch),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (spotify) {
                Box(Modifier.width(modeSlot + gap).fillMaxHeight(), contentAlignment = Alignment.Center) {
                    BottomGlyph(
                        icon = BitChordIcons.Shuffle,
                        contentDescription = stringResource(
                            if (shuffleEnabled) Res.string.shuffle_on else Res.string.shuffle_off,
                        ),
                        onClick = onToggleShuffle,
                        highlighted = shuffleEnabled,
                        haptic = if (shuffleEnabled) Haptic.ToggleOff else Haptic.ToggleOn,
                        tapWindowMs = SHUFFLE_TAP_WINDOW_MS,
                        vibrant = true,
                        tonal = true,
                    )
                }
            }
            TransportGlyph(
                icon = Res.drawable.ic_player_previous,
                contentDescription = stringResource(Res.string.widget_previous),
                size = skipSize,
                heightScale = PLAYER_SKIP_HEIGHT_SCALE,
                onClick = onPrevious,
                enabled = previousEnabled,
                haptic = Haptic.SkipPrevious,
                touchReach = touchReach,
                skipMotion = previousMotion.takeUnless { classic },
                skipPrevious = true,
                nudge = -1,
                cue = cueFor(0),
                modifier = skipCell,
            )
            val playCell = Modifier.width(playTouch + gap).fillMaxHeight()
            // While the stream resolves and buffers, the button stays where it
            // is and breathes rather than giving way to a spinner: the control
            // doesn't vanish from under the thumb, and nothing around it shifts.
            TransportGlyph(
                icon = if (isPlaying) Res.drawable.ic_player_pause else Res.drawable.ic_player_play,
                contentDescription = stringResource(if (isPlaying) Res.string.pause else Res.string.play),
                size = playSize,
                onClick = onPlayPause,
                haptic = if (isPlaying) Haptic.Pause else Haptic.Resume,
                touchReach = touchReach,
                breathing = isLoading,
                playPauseMotion = playPauseMotion.takeUnless { classic },
                cue = cueFor(1),
                modifier = playCell,
            )
            TransportGlyph(
                icon = Res.drawable.ic_player_next,
                contentDescription = stringResource(Res.string.widget_next),
                size = skipSize,
                heightScale = PLAYER_SKIP_HEIGHT_SCALE,
                onClick = onNext,
                enabled = nextEnabled,
                haptic = Haptic.SkipNext,
                touchReach = touchReach,
                skipMotion = nextMotion.takeUnless { classic },
                nudge = 1,
                cue = cueFor(2),
                modifier = skipCell,
            )
            if (spotify) {
                Box(Modifier.width(modeSlot + gap).fillMaxHeight(), contentAlignment = Alignment.Center) {
                    BottomGlyph(
                        icon = if (repeatMode == RepeatModes.ONE) null else BitChordIcons.Repeat,
                        label = if (repeatMode == RepeatModes.ONE) "1" else null,
                        contentDescription = when (repeatMode) {
                            RepeatModes.ONE -> stringResource(Res.string.repeat_one)
                            RepeatModes.ALL -> stringResource(Res.string.repeat_all)
                            else -> stringResource(Res.string.repeat_off)
                        },
                        onClick = onCycleRepeat,
                        highlighted = repeatMode != RepeatModes.OFF,
                        haptic = when (repeatMode) {
                            RepeatModes.OFF -> Haptic.ToggleOn
                            RepeatModes.ONE -> Haptic.ToggleOff
                            else -> Haptic.Select
                        },
                        vibrant = true,
                        tonal = true,
                    )
                }
            }
        }
    }
}

/**
 * The full player's transport in one style, playing itself on a loop — next,
 * play/pause, back, play/pause — so Settings can show the style before it is
 * picked. Real taps work too. White glyphs, so it sits on its own dark plate.
 */
@Composable
fun PlayerControlsPreview(
    classic: Boolean,
    modifier: Modifier = Modifier,
    /** Shuffle and repeat either side of the skips. */
    spotify: Boolean = false,
) {
    var playing by remember { mutableStateOf(true) }
    var cue by remember { mutableIntStateOf(-1) }
    LaunchedEffect(Unit) {
        val order = intArrayOf(2, 1, 0, 1)
        var step = 0
        while (true) {
            delay(PREVIEW_STEP_MS)
            // A fresh value every step, landing on the button the order names.
            val next = cue + 1 + ((order[step % order.size] - (cue + 1)).mod(3))
            cue = next
            step++
        }
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFF1C1C1E))
            .padding(horizontal = 8.dp),
    ) {
        TransportRow(
            isPlaying = playing,
            isLoading = false,
            previousEnabled = true,
            nextEnabled = true,
            onPrevious = {},
            onPlayPause = { playing = !playing },
            onNext = {},
            compact = true,
            classicOverride = classic,
            demoCue = cue,
            spotifyOverride = spotify,
            repeatMode = if (spotify) RepeatModes.ALL else RepeatModes.OFF,
            shuffleEnabled = spotify,
        )
    }
}

/** How long the settings preview waits between its pretend taps. */
private const val PREVIEW_STEP_MS = 1_300L

/** ThinSlider's fixed touch target at the volume bar's size: 10dp + 22dp. */
internal val VOLUME_ROW_HEIGHT = 32.dp

/** The volume bar between its two speaker glyphs. */
@Composable
internal fun VolumeRow(
    /**
     * Read inside the row, so the level's tween recomposes the row alone rather
     * than the whole player around it.
     */
    value: () -> Float,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
) {
    val chrome = LocalPlayerChrome.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            Icons.AutoMirrored.Rounded.VolumeDown,
            contentDescription = null,
            tint = if (chrome) VibrantChromeInk else chromeWhite(0.5f),
            modifier = Modifier.size(20.dp).vibrantChrome(chrome),
        )
        Spacer(Modifier.width(10.dp))
        ThinSlider(
            value = value(),
            onValueChange = onValueChange,
            onValueChangeFinished = onValueChangeFinished,
            idleHeight = 6.dp,
            activeHeight = 10.dp,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(10.dp))
        Icon(
            Icons.AutoMirrored.Rounded.VolumeUp,
            contentDescription = null,
            tint = if (chrome) VibrantChromeInk else chromeWhite(0.5f),
            modifier = Modifier.size(20.dp).vibrantChrome(chrome),
        )
    }
}

/**
 * Lyrics, the capsule, and the queue — the row both layouts end on.
 *
 * The capsule swaps: output and party normally, the three playback modes while
 * the queue is up, since that is when they are what you are about to reach for.
 * It stays centred between the two glyphs either way.
 */
@Composable
internal fun PlayerActionRow(
    lyricsOpen: Boolean,
    queueOpen: Boolean,
    shuffleEnabled: Boolean,
    repeatMode: Int,
    autoplayEnabled: Boolean,
    onToggleLyrics: () -> Unit,
    onToggleQueue: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleAutoplay: () -> Unit,
    onOpenOutput: () -> Unit,
    /** Opens [ConnectSheet] rather than settings directly. */
    onOpenListenTogetherMembers: () -> Unit,
    modernStyle: Boolean = false,
    queueRepeatBadgePresence: State<Float>? = null,
    queueAutoplayBadgePresence: State<Float>? = null,
) {
    val showPartyButton by PlayerSettings.showListenTogetherButton.collectAsStateWithLifecycle()
    val inParty = rememberPartyBadge().inParty
    // Just the output glyph in the middle.
    val compact = (modernStyle || !queueOpen) && !showPartyButton && !inParty
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        // Sized for the wider of the two capsules — the three-up one — whether
        // that or the output/party one is up, so the lyrics and queue glyphs
        // hold still as they swap. A lone output glyph is spaced as though the
        // two-up capsule held it — closer in, without crowding — and they part
        // again as the queue opens to make room.
        val edgeInset = ((maxWidth - BOTTOM_ACTION_SIZE * 2 - pillWidth(3)) / 4).coerceAtLeast(0.dp)
        val compactInset = ((maxWidth - BOTTOM_ACTION_SIZE * 2 - pillWidth(2)) / 4).coerceAtLeast(0.dp)
        val closeIn = compactInset - edgeInset
        // Held as State and read only in the glyphs' placement, so the slide
        // re-places two glyphs a frame rather than recomposing and remeasuring
        // the row — the capsule's own animation included — on every one.
        val compactness = animateFloatAsState(
            targetValue = if (compact) 1f else 0f,
            // In step with the capsule's own width change.
            animationSpec = tween(220),
            label = "actionRowCompact",
        )
        Box(
            modifier = Modifier.fillMaxWidth().padding(horizontal = edgeInset),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier
                    .align(Alignment.CenterStart)
                    .offset { IntOffset((closeIn.toPx() * compactness.value).roundToInt(), 0) },
            ) {
                BottomGlyph(
                    icon = BitChordIcons.LyricsQuote,
                    contentDescription = stringResource(if (lyricsOpen) Res.string.close_lyrics else Res.string.open_lyrics),
                    // Lyrics and the queue are two things to show in one place, so
                    // opening either closes the other; lit to say which is up.
                    onClick = onToggleLyrics,
                    highlighted = lyricsOpen,
                    vibrant = true,
                )
            }
            if (modernStyle) {
                OutputPartyPill(
                    onOutput = onOpenOutput,
                    onOpenMembers = onOpenListenTogetherMembers,
                    bare = true,
                )
            } else {
                AnimatedContent(
                    targetState = queueOpen,
                    transitionSpec = {
                        (fadeIn(tween(180, delayMillis = 140)) togetherWith fadeOut(tween(140)))
                            // Unclipped: the capsule's own rounded ends are what
                            // the eye follows through the width change, and the
                            // default clip cuts them square while it happens.
                            .using(SizeTransform(clip = false) { _, _ -> tween(220) })
                    },
                    label = "playerBottomPill",
                ) { showQueueModes ->
                    if (showQueueModes) {
                        // Spaced the same as the output/party capsule, so the two
                        // read as one control growing a segment.
                        Pill {
                            PillSegment(
                                icon = BitChordIcons.Shuffle,
                                contentDescription = stringResource(
                                    if (shuffleEnabled) Res.string.shuffle_on else Res.string.shuffle_off,
                                ),
                                onClick = onToggleShuffle,
                                highlighted = shuffleEnabled,
                                haptic = if (shuffleEnabled) Haptic.ToggleOff else Haptic.ToggleOn,
                                tapWindowMs = SHUFFLE_TAP_WINDOW_MS,
                            )
                            PillDivider()
                            PillSegment(
                                icon = if (repeatMode == RepeatModes.ONE) null else BitChordIcons.Repeat,
                                label = if (repeatMode == RepeatModes.ONE) "1" else null,
                                contentDescription = when (repeatMode) {
                                    RepeatModes.ONE -> stringResource(Res.string.repeat_one)
                                    RepeatModes.ALL -> stringResource(Res.string.repeat_all)
                                    else -> stringResource(Res.string.repeat_off)
                                },
                                onClick = onCycleRepeat,
                                highlighted = repeatMode != RepeatModes.OFF,
                                // Three states, so the buzz tracks the edges of the
                                // cycle: leaving off rises, returning to off falls,
                                // and the step between the two repeat modes is just
                                // a selection.
                                haptic = when (repeatMode) {
                                    RepeatModes.OFF -> Haptic.ToggleOn
                                    RepeatModes.ONE -> Haptic.ToggleOff
                                    else -> Haptic.Select
                                },
                            )
                            PillDivider()
                            PillSegment(
                                icon = BitChordIcons.Infinity,
                                contentDescription = stringResource(
                                    if (autoplayEnabled) Res.string.autoplay_on else Res.string.autoplay_off,
                                ),
                                onClick = onToggleAutoplay,
                                highlighted = autoplayEnabled,
                                haptic = if (autoplayEnabled) Haptic.ToggleOff else Haptic.ToggleOn,
                                tapWindowMs = AUTOPLAY_TAP_WINDOW_MS,
                            )
                        }
                    } else {
                        OutputPartyPill(
                            onOutput = onOpenOutput,
                            onOpenMembers = onOpenListenTogetherMembers,
                            bare = false,
                        )
                    }
                }
            }
            if (modernStyle && queueRepeatBadgePresence != null && queueAutoplayBadgePresence != null) {
                QueueGlyphWithBadges(
                    queueOpen = queueOpen,
                    repeatMode = repeatMode,
                    shuffleEnabled = shuffleEnabled,
                    autoplayEnabled = autoplayEnabled,
                    queueRepeatBadgePresence = queueRepeatBadgePresence,
                    queueAutoplayBadgePresence = queueAutoplayBadgePresence,
                    onToggleQueue = onToggleQueue,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .offset { IntOffset(-(closeIn.toPx() * compactness.value).roundToInt(), 0) },
                )
            } else {
                Box(
                    Modifier
                        .align(Alignment.CenterEnd)
                        .offset { IntOffset(-(closeIn.toPx() * compactness.value).roundToInt(), 0) },
                ) {
                    BottomGlyph(
                        icon = BitChordIcons.Queue,
                        contentDescription = stringResource(Res.string.up_next),
                        onClick = onToggleQueue,
                        highlighted = queueOpen,
                        haptic = if (queueOpen) Haptic.Tap else Haptic.Expand,
                        vibrant = true,
                    )
                }
            }
        }
    }
}


/** [CircleGlyph]'s icon: larger than it was inside its old disc, so it holds its own bare. */
private val GLYPH_ICON_SIZE = 25.dp

/**
 * The track menu and the like control beside the title: the glyph alone, in
 * white, on a round touch target with nothing drawn behind it. The liked state
 * is carried by the star's shape — see [BitChordIcons.StarFilled]; [active] is
 * kept for callers and no longer changes the look.
 */
@Composable
internal fun CircleGlyph(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    @Suppress("UNUSED_PARAMETER") active: Boolean = false,
    haptic: Haptic = Haptic.Tap,
    modifier: Modifier = Modifier,
    /** A hold, when the glyph has a second action — the star's "save to a playlist". */
    onLongClick: (() -> Unit)? = null,
) {
    val haptics = rememberHaptics()
    Box(
        modifier = modifier
            .touchTarget(38.dp) {
                combinedClickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onLongClick = onLongClick?.let { hold ->
                        {
                            haptics.play(Haptic.Expand)
                            hold()
                        }
                    },
                ) {
                    haptics.play(haptic)
                    onClick()
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Crossfade(
            targetState = icon,
            animationSpec = tween(durationMillis = 180),
            label = "playerMenuGlyph",
        ) { glyph ->
            Icon(
                imageVector = glyph,
                contentDescription = contentDescription,
                tint = Color.White,
                modifier = Modifier.size(GLYPH_ICON_SIZE),
            )
        }
    }
}

/**
 * Transport / bottom glyphs. The circular clip belongs on the touch target,
 * never on the [Icon] — clipping the icon itself shaves the corners off wide
 * glyphs like fast-forward and the queue list.
 */
@Composable
internal fun TransportGlyph(
    icon: DrawableResource,
    contentDescription: String,
    size: androidx.compose.ui.unit.Dp,
    onClick: () -> Unit,
    /** The button's whole cell — the glyph is centred in it, and all of it answers a tap. */
    modifier: Modifier,
    enabled: Boolean = true,
    haptic: Haptic = Haptic.Tap,
    /** Vertical squash of the glyph alone; its width and touch box are untouched. */
    heightScale: Float = 1f,
    /** See [TransportRow]'s touchReach. */
    touchReach: () -> Dp = { 0.dp },
    /**
     * Loading: the glyph stays and breathes — easing a little smaller and
     * dimmer and back — and takes no tap until the music is ready.
     */
    breathing: Boolean = false,
    /** Skips: the arrows run forward on a tap (upstream's conveyor) instead of the press-in. */
    skipMotion: PlayerSkipMotion? = null,
    skipPrevious: Boolean = false,
    /** Play button: play and pause cross-fade through a blur instead of swapping. */
    playPauseMotion: ExpandedPlayPauseMotion? = null,
    /**
     * Classic style only: which way a tap pushes the glyph, -1 for back, 1 for
     * forward, 0 for the play button, which only gives under the finger.
     */
    nudge: Int = 0,
    /** See [TransportRow]'s demoCue: each new non-negative value plays a tap. */
    cue: Int = -1,
) {
    val haptics = rememberHaptics()
    // Classic: a tap presses the glyph in and lets it spring back, and a skip
    // pushes it a little the way it is sending the music. The new glyphs bring
    // their own motion instead.
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val press = remember { Animatable(1f) }
    val push = remember { Animatable(0f) }
    val pushPx = with(LocalDensity.current) { TRANSPORT_PUSH.toPx() }
    val interactionSource = remember { MutableInteractionSource() }
    val reduceAnimation by PlayerSettings.reduceAnimation.collectAsStateWithLifecycle()
    fun tapMotion() {
        skipMotion?.onTap()
        playPauseMotion?.onTap()
        if (reduceAnimation || skipMotion != null || playPauseMotion != null) return
        scope.launch {
            press.snapTo(TRANSPORT_PRESS_SCALE)
            press.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = 500f))
        }
        if (nudge != 0) {
            scope.launch {
                push.animateTo(nudge * pushPx, tween(durationMillis = 90))
                push.animateTo(0f, spring(dampingRatio = 0.5f, stiffness = 400f))
            }
        }
    }
    LaunchedEffect(cue) {
        if (cue >= 0) {
            tapMotion()
            onClick()
        }
    }
    // Faded rather than hidden: the row keeps its shape at the ends of a queue.
    val alpha by animateFloatAsState(
        targetValue = if (enabled) 1f else 0.3f,
        label = "transportAlpha",
    )
    // 0 at rest, 1 at the bottom of a breath. Eased in and out of rather than
    // snapped, so the button settles back as the music starts. Under Reduce
    // animation it holds still, just dimmed, while it loads.
    val breathDepth by animateFloatAsState(
        targetValue = if (breathing) 1f else 0f,
        animationSpec = tween(durationMillis = 250),
        label = "transportBreathDepth",
    )
    // Kept running while the depth eases back out, so the last breath settles
    // to rest instead of jumping there.
    val breath = if ((breathing || breathDepth > 0f) && !reduceAnimation) {
        rememberInfiniteTransition(label = "transportBreath").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = BREATH_HALF_MS, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "transportBreathCycle",
        )
    } else {
        null
    }
    val tint = Color.White.copy(alpha = alpha)
    // No disc behind a tapped glyph (upstream draws one): the glyph's own motion is the feedback.
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .matchParentSize()
                .touchBleed(vertical = touchReach)
                .semantics { this.contentDescription = contentDescription }
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    enabled = enabled && !breathing,
                    role = Role.Button,
                ) {
                    haptics.play(haptic)
                    tapMotion()
                    onClick()
                },
        )
        // The click box above already speaks for the button; the glyph stays silent.
        val breathLayer = Modifier.clearAndSetSemantics {}.graphicsLayer {
            // Read here, in the draw phase, so each frame of the breath and
            // the press redraws the glyph without recomposing the row.
            val cycle = breath?.value
            // Still under Reduce animation: only dimmed, never resized.
            val breathScale = if (cycle == null) 1f else 1f - BREATH_SCALE_DROP * breathDepth * cycle
            scaleX = breathScale * press.value
            scaleY = breathScale * press.value
            translationX = push.value
            this.alpha = 1f - BREATH_ALPHA_DROP * breathDepth * (cycle ?: 1f)
        }
        if (skipMotion != null) {
            PlayerSkipGlyph(
                motion = skipMotion,
                contentDescription = "",
                tint = tint,
                previous = skipPrevious,
                modifier = breathLayer
                    .size(size)
                    .then(if (heightScale != 1f) Modifier.graphicsLayer { scaleY = heightScale } else Modifier),
            )
            return@Box
        }
        if (playPauseMotion != null) {
            ExpandedPlayPauseGlyph(
                motion = playPauseMotion,
                interactionSource = interactionSource,
                playPainter = painterResource(Res.drawable.ic_player_play),
                pausePainter = painterResource(Res.drawable.ic_player_pause),
                contentDescription = "",
                tint = tint,
                modifier = breathLayer.size(size),
            )
            return@Box
        }
        // Play and pause hand over rather than swap: the one going shrinks and
        // fades as the next grows in with a little overshoot.
        AnimatedContent(
            targetState = icon,
            transitionSpec = {
                if (reduceAnimation) {
                    fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                } else {
                    (scaleIn(initialScale = 0.4f, animationSpec = spring(dampingRatio = 0.55f, stiffness = 450f)) +
                        fadeIn(tween(140))) togetherWith
                        (scaleOut(targetScale = 0.4f, animationSpec = tween(140)) + fadeOut(tween(110)))
                }.using(SizeTransform(clip = false))
            },
            contentAlignment = Alignment.Center,
            label = "transportGlyph",
            modifier = breathLayer,
        ) { glyph ->
            Icon(
                painter = painterResource(glyph),
                contentDescription = null,
                tint = Color.White.copy(alpha = alpha),
                modifier = Modifier
                    .size(size)
                    .then(if (heightScale != 1f) Modifier.graphicsLayer { scaleY = heightScale } else Modifier),
            )
        }
    }
}

/** How far a tap presses a transport glyph in. */
private const val TRANSPORT_PRESS_SCALE = 0.84f

/** Classic style: how far a skip's tap pushes its glyph the way it is going. */
private val TRANSPORT_PUSH = 7.dp

/** Half a breath of the loading play button: in, then out over the same again. */
private const val BREATH_HALF_MS = 650

/** How much smaller the play button is at the bottom of a breath. */
private const val BREATH_SCALE_DROP = 0.1f

/** How much dimmer it is there. */
private const val BREATH_ALPHA_DROP = 0.5f

/** The skip glyphs' width, and their touch box, beside the larger play button. */
internal val PLAYER_SKIP_ICON_SIZE = 53.dp
private val PLAYER_SKIP_TOUCH_SIZE = 53.dp

/**
 * The skip glyphs are drawn a little flatter than they are wide, so the pair
 * reads lower and longer next to the play button without losing any width.
 */
internal const val PLAYER_SKIP_HEIGHT_SCALE = 0.85f

private val BOTTOM_ACTION_SIZE = 44.dp

/** What the lyrics and queue glyphs are drawn at inside [BOTTOM_ACTION_SIZE]. */
private val BOTTOM_ICON_SIZE = 26.dp

/**
 * The lit lyrics/queue tile, measured off Apple Music's: the glyph fills about
 * three quarters of it, its corners about a fifth, and it is the tint at a
 * little over half strength so the artwork still colours it.
 */
private val BOTTOM_ACTIVE_TILE_SIZE = 35.dp
private val BOTTOM_ACTIVE_TILE_CORNER = 7.dp
private const val BOTTOM_ACTIVE_TILE_ALPHA = 0.62f

/**
 * One half of the output capsule — wider than it is tall, so the capsule reads
 * as a capsule rather than as two circles that have been pushed together.
 */
// The count reserve is kept on both halves, so entering a party never makes
// the capsule lopsided or shifts the queue control beside it.
private val PILL_SEGMENT_WIDTH = 64.dp

/**
 * Optical sizes, not equal ones.
 *
 * Headphones is a tall, narrow glyph and Person a taller, narrower one, so
 * drawn at the same nominal size the second reads as the bigger of the two.
 * These are the numbers at which they look like a matched pair. Every other
 * output glyph is fitted to the box Headphones fills at that size — 75% of it
 * tall, at most 85% wide — either in its own drawable or by
 * [PILL_OUTPUT_WIDE_SIZE] / [PILL_OUTPUT_TALL_SIZE] for the Material ones.
 */
private val PILL_OUTPUT_SIZE = 23.dp
private val PILL_PARTY_SIZE = 22.dp

/** Cast and Tv run 92% of their box wide; at 23dp they read bigger than the rest. */
private val PILL_OUTPUT_WIDE_SIZE = 21.dp

/** Watch is drawn the full height of its box. */
private val PILL_OUTPUT_TALL_SIZE = 17.dp

/**
 * The earphones are half again as wide as they are tall, so at 23dp the width
 * limit leaves them little over half their box tall, well short of the glyphs
 * either side. Past that limit on purpose: the pair is mostly air, and reads no
 * wider than its neighbours do.
 */
private val PILL_OUTPUT_BUDS_SIZE = 29.dp

/** What a segment's glyph is drawn at when it has no optical quirk to correct. */
private val PILL_ICON_SIZE = 24.dp

/** How wide a capsule of [segments] comes out, dividers included. */
private fun pillWidth(segments: Int): Dp =
    PILL_SEGMENT_WIDTH * segments + 1.dp * (segments - 1)

/**
 * A row of controls joined into one capsule.
 *
 * The join is a hairline rather than a gap, which is what makes several
 * controls read as a single object — the shape the player uses for a set of
 * choices that all answer the same question. There are two: where the sound is
 * going, and how the queue is played.
 */
@Composable
private fun Pill(
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier = modifier
            .height(BOTTOM_ACTION_SIZE)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.12f))
            .animateContentSize(
                animationSpec = spring(
                    dampingRatio = 0.82f,
                    stiffness = Spring.StiffnessMediumLow,
                ),
            ),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

@Composable
private fun PillDivider() {
    Box(
        Modifier
            .width(1.dp)
            .fillMaxHeight()
            .background(Color.White.copy(alpha = 0.20f)),
    )
}

/**
 * The two ends of "where is this playing": the output capsule.
 *
 * Both halves answer the same question and so belong to one control rather than
 * two glyphs that happen to sit side by side — the device the sound leaves by
 * (see [rememberOutputGlyph]), the party for which *people* it reaches.
 *
 * Video vs audio-only used to live here as a third segment; it now lives in
 * the player's own three-dot menu, beside Revert to original and Upgrade
 * quality — the same kind of choice, offered the same way. This capsule is
 * back to the two icons it always otherwise had, at their original spacing.
 */
@Composable
private fun OutputPartyPill(
    onOutput: () -> Unit,
    /** Who's in it, before the settings page — see [ConnectSheet]. */
    onOpenMembers: () -> Unit,
    bare: Boolean = false,
) {
    val badge = rememberPartyBadge()
    val settingShown by PlayerSettings.showListenTogetherButton.collectAsStateWithLifecycle()
    // Also whenever there is another of the person's devices to pick, whatever the setting says:
    // that is the reason to open it.
    val devices by PlayerPlatform.host.devices.collectAsStateWithLifecycle()
    val shown = settingShown || devices.others.any { it.connected }
    val openConnect = shown || badge.inParty
    val output = rememberOutputGlyph(useAirPlay = bare && openConnect)
    if (bare) {
        // In modern style, a single output glyph opens Connect when enabled,
        // or falls back to the direct Audio Output icon and sheet when disabled.
        Box(contentAlignment = Alignment.Center) {
            BottomGlyph(
                icon = output.icon,
                iconSize = output.size * (BOTTOM_ICON_SIZE / PILL_OUTPUT_SIZE),
                contentDescription = when {
                    badge.inParty -> stringResource(Res.string.listen_together_open_count, badge.members)
                    openConnect -> stringResource(Res.string.connect_title)
                    else -> stringResource(Res.string.audio_output)
                },
                onClick = if (openConnect) onOpenMembers else onOutput,
                highlighted = badge.inParty,
                vibrant = true,
            )
            if (badge.inParty) {
                Text(
                    text = badge.members.toString(),
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 4.dp, end = 2.dp),
                )
            }
        }
        return
    }
    // Party half hidden only outside a party: once in one, this is the way to
    // who's in it. Without it the output glyph stands alone, drawn like the
    // lyrics and queue glyphs either side rather than as half a capsule.
    if (!shown && !badge.inParty) {
        BottomGlyph(
            icon = output.icon,
            iconSize = output.size * (BOTTOM_ICON_SIZE / PILL_OUTPUT_SIZE),
            contentDescription = stringResource(Res.string.audio_output),
            onClick = onOutput,
            vibrant = true,
        )
        return
    }
    Pill {
        PillSegment(
            icon = output.icon,
            iconSize = output.size,
            contentDescription = stringResource(Res.string.audio_output),
            onClick = onOutput,
            vibrant = true,
        )
        PillDivider()
        PillSegment(
            // Person rather than Groups: the three-person glyph is drawn half
            // the height of Headphones and wider than the segment holding it,
            // so the two halves of the capsule never looked like a pair.
            icon = Icons.Rounded.Person,
            iconSize = PILL_PARTY_SIZE,
            // The count is here and nowhere else: spoken, it is the whole
            // point of the control; drawn, it would cost the capsule its
            // symmetry for something the caption below already implies.
            contentDescription = if (badge.inParty) {
                stringResource(Res.string.listen_together_open_count, badge.members)
            } else {
                stringResource(Res.string.listen_together_open)
            },
            // Already in a party, this opens who's in it rather than the
            // settings page directly; there is nothing to create or join once
            // there is a party, so [onParty] only ever fires beforehand.
            // Always the Connect sheet now: it holds the devices as well as the party.
            onClick = onOpenMembers,
            highlighted = badge.inParty,
            trailingLabel = badge.members.takeIf { badge.inParty }?.toString(),
            vibrant = true,
        )
    }
}

/**
 * What the output segment shows: the thing the music is coming out of, the way
 * Apple Music's AirPlay button does — the phone, buds, a speaker — rather than
 * headphones whatever is actually playing it.
 *
 * Off-device first: while casting or on the watch, the phone's own route is
 * not where anybody is listening.
 */
@Composable
private fun rememberOutputGlyph(useAirPlay: Boolean = false): OutputGlyph {
    val cast by PlayerPlatform.host.castState.collectAsStateWithLifecycle()
    val watch by PlayerPlatform.host.watchOutput.collectAsStateWithLifecycle()
    val active = rememberAudioOutputs().firstOrNull { it.isActive }
    return when {
        cast.connectedName != null -> OutputGlyph(Icons.Rounded.CastConnected, PILL_OUTPUT_WIDE_SIZE)
        watch.active -> OutputGlyph(Icons.Rounded.Watch, PILL_OUTPUT_TALL_SIZE)
        else -> when (active?.kind) {
            // No active row is the phone too — the caption under the pill
            // says "This phone" in the same case. AirPlay (modern) or Cast (original)
            // rather than a phone: on the phone itself the button's job is to send it elsewhere.
            null, AudioOutputKind.PHONE -> if (useAirPlay) {
                OutputGlyph(BitChordIcons.AirPlay, PILL_OUTPUT_AIRPLAY_SIZE)
            } else {
                OutputGlyph(Icons.Rounded.Cast, PILL_OUTPUT_WIDE_SIZE)
            }
            AudioOutputKind.BLUETOOTH -> when (active.form) {
                BluetoothForm.BUDS -> OutputGlyph(vectorResource(Res.drawable.ic_output_buds), PILL_OUTPUT_BUDS_SIZE)
                BluetoothForm.SPEAKER -> OutputGlyph(vectorResource(Res.drawable.ic_output_speaker))
                BluetoothForm.CAR -> OutputGlyph(Icons.Rounded.DirectionsCar)
                // Headphones doubles as the neutral "some audio device" glyph:
                // a device that won't say what it is gets that, not a guess.
                BluetoothForm.HEADPHONES, BluetoothForm.UNKNOWN -> OutputGlyph(Icons.Rounded.Headphones)
            }
            AudioOutputKind.WIRED, AudioOutputKind.USB -> OutputGlyph(Icons.Rounded.Headphones)
            AudioOutputKind.HDMI -> OutputGlyph(Icons.Rounded.Tv, PILL_OUTPUT_WIDE_SIZE)
            AudioOutputKind.OTHER -> OutputGlyph(vectorResource(Res.drawable.ic_output_speaker))
        }
    }
}

/** An output glyph and the size that makes it match the others — see [PILL_OUTPUT_SIZE]. */
private data class OutputGlyph(val icon: ImageVector, val size: Dp = PILL_OUTPUT_SIZE)

/**
 * One control inside a [Pill] — [BottomGlyph]'s twin, squared off.
 *
 * Same behaviour down to the tap window, and deliberately not the same
 * composable: a glyph's highlight is a circle sized to itself, and a segment's
 * has to fill its share of the capsule edge to edge or the join stops reading
 * as one.
 */
@Composable
private fun PillSegment(
    contentDescription: String,
    onClick: () -> Unit,
    icon: ImageVector? = null,
    iconSize: Dp = PILL_ICON_SIZE,
    label: String? = null,
    trailingLabel: String? = null,
    highlighted: Boolean = false,
    haptic: Haptic = Haptic.Tap,
    loading: Boolean = false,
    /** See [BottomGlyph], where the same window means the same thing. */
    tapWindowMs: Long = 0L,
    /** Per-segment override — see [OutputPartyPill]'s three-up capsule. */
    width: Dp = PILL_SEGMENT_WIDTH,
    /** See [BottomGlyph], where the same flag means the same thing. */
    vibrant: Boolean = false,
) {
    val haptics = rememberHaptics()
    val lastTap = remember { mutableLongStateOf(-tapWindowMs) }
    val chrome = LocalPlayerChrome.current && !highlighted
    Box(
        modifier = Modifier
            .width(width)
            .height(BOTTOM_ACTION_SIZE)
            // Round the highlight and both fades, not inside them — see [CircleGlyph].
            .additiveChrome(chrome && !vibrant)
            .background(if (highlighted) Color.White.copy(alpha = 0.14f) else Color.Transparent)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                enabled = !loading,
            ) {
                val now = uptimeMillis()
                if (now - lastTap.longValue >= tapWindowMs) {
                    lastTap.longValue = now
                    haptics.play(haptic)
                    onClick()
                }
            }
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
    ) {
        val tint = if (vibrant && chrome) {
            VibrantChromeInk
        } else {
            when {
                !highlighted -> chromeWhite(0.75f)
                chrome -> Color.White.copy(alpha = CHROME_FULL_ALPHA)
                else -> Color.White
            }
        }
        Crossfade(
            targetState = loading,
            modifier = Modifier.vibrantChrome(chrome && vibrant),
            animationSpec = tween(durationMillis = 200),
            label = "pillSegmentLoading",
        ) { isLoading ->
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(17.dp),
                    color = Color.White,
                    strokeWidth = 2.dp,
                )
            } else if (icon != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // The size travels with the icon, so the outgoing glyph
                    // fades at its own size rather than the incoming one's.
                    Crossfade(
                        targetState = icon to iconSize,
                        animationSpec = tween(durationMillis = 200),
                        label = "pillSegmentIcon",
                    ) { (currentIcon, currentSize) ->
                        Icon(
                            imageVector = currentIcon,
                            contentDescription = null,
                            tint = tint,
                            modifier = Modifier.size(currentSize),
                        )
                    }
                    if (trailingLabel != null) {
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = trailingLabel,
                            color = tint,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            } else if (label != null) {
                Text(
                    text = label,
                    color = tint,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

/**
 * The line under the transport: normally the output, and the party's name
 * whenever there is one.
 *
 * A party overrides the output rather than sitting beside it because the two
 * are not the same kind of fact. "Kushagra's Phone" answers which speaker in
 * this room; once there are four devices playing the same song, the room is no
 * longer what the listener is checking. The tap follows the label — whichever
 * one is on screen is the thing it opens.
 */
@Composable
internal fun OutputCaption(
    accountName: String?,
    onOpenOutput: () -> Unit,
    /** Who's in it, before the settings page — see [ConnectSheet]. */
    onOpenMembers: () -> Unit,
) {
    val badge = rememberPartyBadge()
    // The sound is coming out of another of the person's devices: that, before anything else, is
    // what the line under the controls has to say, and it opens Connect to change it.
    val devices by PlayerPlatform.host.devices.collectAsStateWithLifecycle()
    val remoteName = devices.controlled?.name
    val cast by PlayerPlatform.host.castState.collectAsStateWithLifecycle()
    val watch by PlayerPlatform.host.watchOutput.collectAsStateWithLifecycle()
    val outputName = rememberAudioOutputName(accountName)
    val outputFormat by PlayerPlatform.host.outputFormat.collectAsStateWithLifecycle()
    // The shine means one thing: the DAC has this track to itself, bit-perfect
    // or at the most the DAC can take. Anything weaker — a hi-res stream on a
    // float-capable route — still passes through Android's mixer, which may
    // resample it, so it no longer earns the same mark.
    // The host's first name, exactly as the output line already shortens the
    // account's — "Kushagra's Jam" alongside "Kushagra's Phone".
    val jamName = partyTitle(badge.hostFirstName)

    // In a party the party is where the music is, even when this person's sound comes out of
    // another of their devices: that device is named in the Connect sheet the line opens.
    val captionText = when {
        badge.inParty -> jamName
        remoteName != null -> stringResource(Res.string.connect_playing_on, remoteName)
        cast.connectedName != null -> stringResource(Res.string.connect_playing_on, cast.connectedName!!)
        watch.active -> watch.name?.takeIf(String::isNotBlank) ?: stringResource(Res.string.watch_output)
        else -> outputName
    }

    if (captionText == null) return

    val captionModifier = Modifier
        .fillMaxWidth(0.65f)
        .additiveChrome(LocalPlayerChrome.current)
        .clickable { if (remoteName != null || badge.inParty) onOpenMembers() else onOpenOutput() }
    if (remoteName == null && !badge.inParty && (outputFormat.bitPerfect || outputFormat.dacLimited)) {
        ShimmerText(
            text = captionText,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 11.sp,
                lineHeight = 15.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
            ),
            modifier = captionModifier,
        )
    } else {
        Text(
            text = captionText,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 11.sp,
                lineHeight = 15.sp,
            ),
            color = chromeWhite(0.55f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = captionModifier,
        )
    }
}

/** The three fields of a party the player draws — see [OutputPartyPill]. */
private data class PartyBadge(
    val inParty: Boolean,
    val members: Int,
    val hostFirstName: String?,
)

private fun PartyUi.badge(): PartyBadge = PartyBadge(
    inParty = inParty,
    members = members.size,
    hostFirstName = hostFirstName(),
)

/** The host's first name, as the party is called after it. */
internal fun PartyUi.hostFirstName(): String? =
    members.firstOrNull(PartyMember::isHost)
        ?.displayName
        ?.trim()
        ?.split(Regex("\\s+"))
        ?.firstOrNull()
        ?.takeIf { it.isNotBlank() }

/**
 * The party's name, "Kushagra's Party": the line under the controls and the Connect sheet's
 * "Playing on" card both say where the music is in these same words, for the host and the guests.
 */
@Composable
internal fun partyTitle(hostFirstName: String?): String =
    hostFirstName?.let { stringResource(Res.string.listen_together_jam, it) }
        ?: stringResource(Res.string.listen_together_jam_unnamed)

/**
 * Whether the host has taken control of the party this device is listening in.
 *
 * Same `distinctUntilChanged` treatment as [rememberPartyBadge], and for the
 * same reason: this answer changes about twice a party, while the state it is
 * read from is replaced every few seconds.
 *
 * @see ListenTogether.State.controlsLocked
 */
@Composable
internal fun rememberControlsLocked(): Boolean {
    val locked = remember {
        PlayerPlatform.host.party.map { it.controlsLocked }.distinctUntilChanged()
    }
    return locked
        .collectAsStateWithLifecycle(initialValue = PlayerPlatform.host.party.value.controlsLocked)
        .value
}

/**
 * [PartyBadge] as it changes, and only when it actually does.
 *
 * `distinctUntilChanged` is the point of this: the party's own state is
 * replaced on every heartbeat and every position report, none of which move any
 * of these three fields.
 */
@Composable
private fun rememberPartyBadge(): PartyBadge {
    val badges = remember {
        PlayerPlatform.host.party.map { it.badge() }.distinctUntilChanged()
    }
    return badges
        .collectAsStateWithLifecycle(initialValue = PlayerPlatform.host.party.value.badge())
        .value
}

@Composable
internal fun BottomGlyph(
    icon: ImageVector?,
    contentDescription: String,
    onClick: () -> Unit,
    highlighted: Boolean = false,
    haptic: Haptic = Haptic.Tap,
    label: String? = null,
    iconSize: Dp = BOTTOM_ICON_SIZE,
    /**
     * Shortest gap between taps that both reach [onClick]. A tap inside the
     * window of the last one is dropped whole — haptic included, so a swallowed
     * tap doesn't buzz as though something happened. The default lets every tap
     * through: only the glyphs whose work is too heavy to repeat at finger speed
     * ask for a window.
     */
    tapWindowMs: Long = 0L,
    /** Dodged rather than added, for the bottom row's glyphs — see [vibrantChrome]. */
    vibrant: Boolean = false,
    /**
     * No tile between its states: the glyph itself changes, to a lighter shade of the
     * backdrop's own tone when on and a dimmer one when off.
     */
    tonal: Boolean = false,
    /** Optional accessibility state description (e.g. active queue modes). */
    statusDescription: String? = null,
    /** True when the parent already owns the shared blend/offscreen layer. */
    blendInParent: Boolean = false,
) {
    val haptics = rememberHaptics()
    // Read only from the click handler, never during composition, so writing it
    // costs no recomposition. Starts a full window in the past so the first tap
    // is never the one that gets swallowed.
    val lastTap = remember { mutableLongStateOf(-tapWindowMs) }
    val tileColor = chromeWhite(BOTTOM_ACTIVE_TILE_ALPHA)
    val tileChrome = LocalPlayerChrome.current
    // A tonal glyph answers a tap with one small ring spreading out from it and fading.
    val wave = remember { Animatable(1f) }
    val waveScope = androidx.compose.runtime.rememberCoroutineScope()
    Box(
        modifier = Modifier
            .size(BOTTOM_ACTION_SIZE)
            .then(
                if (tonal) {
                    Modifier.drawBehind {
                        val p = wave.value
                        if (p < 1f) {
                            val ease = 1f - (1f - p) * (1f - p)
                            // A soft ring: a radial gradient that is clear inside, brightest on a
                            // band near the rim and fading out past it, rather than a hard line.
                            val radius = size.minDimension * (0.3f + 0.5f * ease)
                            val peak = 0.42f * (1f - p)
                            drawCircle(
                                brush = androidx.compose.ui.graphics.Brush.radialGradient(
                                    colorStops = arrayOf(
                                        0f to Color.Transparent,
                                        0.45f to Color.Transparent,
                                        0.78f to Color.White.copy(alpha = peak),
                                        1f to Color.Transparent,
                                    ),
                                    center = center,
                                    radius = radius,
                                ),
                                radius = radius,
                            )
                        }
                    }
                } else {
                    Modifier
                },
            )
            // Lit, Apple's way: a rounded tile with the glyph cut out of it, the
            // artwork showing through. The glyph is drawn first and the tile over
            // it with SrcOut, which keeps the tile only where the glyph is not.
            // Offscreen only while lit, so an unlit glyph costs no extra layer.
            // The blend's own layer serves as that offscreen when it is on.
            .then(
                if (highlighted && !tonal) {
                    (
                        if (tileChrome) {
                            Modifier.additiveChrome(true)
                        } else {
                            Modifier.graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                        }
                    )
                        .drawWithContent {
                            drawContent()
                            val side = BOTTOM_ACTIVE_TILE_SIZE.toPx()
                            val corner = BOTTOM_ACTIVE_TILE_CORNER.toPx()
                            drawRoundRect(
                                color = tileColor,
                                topLeft = Offset((size.width - side) / 2f, (size.height - side) / 2f),
                                size = Size(side, side),
                                cornerRadius = CornerRadius(corner, corner),
                                blendMode = BlendMode.SrcOut,
                            )
                        }
                } else {
                    Modifier
                },
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) {
                val now = uptimeMillis()
                if (now - lastTap.longValue >= tapWindowMs) {
                    lastTap.longValue = now
                    haptics.play(haptic)
                    if (tonal) {
                        waveScope.launch {
                            wave.snapTo(0f)
                            wave.animateTo(1f, tween(420, easing = LinearOutSlowInEasing))
                        }
                    }
                    onClick()
                }
            }
            .semantics {
                this.contentDescription = contentDescription
                if (statusDescription != null) this.stateDescription = statusDescription
            },
        contentAlignment = Alignment.Center,
    ) {
        // Not while lit: the tile's cut-out needs the glyph drawn plainly in the
        // layer above, which is blended as a whole.
        val chrome = LocalPlayerChrome.current && (!highlighted || tonal)
        val tint = when {
            // Plain white at two strengths, never dodged: against a video or a canvas the dodge
            // drops away to almost nothing, and the backdrop's tone shows through the alpha anyway.
            tonal -> if (highlighted) Color.White.copy(alpha = 0.96f) else Color.White.copy(alpha = 0.4f)
            vibrant && chrome -> VibrantChromeInk
            else -> if (highlighted) Color.White else chromeWhite(0.75f)
        }
        val glyphChrome = when {
            tonal || blendInParent -> Modifier
            vibrant -> Modifier.vibrantChrome(chrome)
            else -> Modifier.additiveChrome(chrome)
        }
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(iconSize).then(glyphChrome),
            )
        } else if (label != null) {
            Text(
                text = label,
                color = tint,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                modifier = glyphChrome,
            )
        }
    }
}

/** A credit that links somewhere, when [browseId] is known. */
internal fun Modifier.opensPage(browseId: String?, onOpen: (String) -> Unit): Modifier =
    if (browseId == null) {
        this
    } else {
        clip(LinkPressShape).clickable { onOpen(browseId) }
    }

/**
 * The press shape of anything in the player that links somewhere.
 *
 * Shared with [opensPage] so a credited name inside the artist line and a whole
 * title row above it answer a finger the same way, rather than one drawing a
 * rounded ripple and the other a square one.
 */
private val LinkPressShape = RoundedCornerShape(6.dp)

/** How fast the title/artist marquee crawls — unhurried, not a ticker. */
private const val MARQUEE_DP_PER_SEC = 26f

/** Clear air between the tail of the line and the copy chasing it round. */
private val MARQUEE_GAP = 48.dp

/** How long a line sits back at its start before the next pass — the "5 seconds" rest. */
private const val MARQUEE_REST_MS = 5_000L

/** Artist's head start is ceded to the title when both are scrolling, so they don't start as one block. */
internal const val MARQUEE_ARTIST_STAGGER_MS = 3_000L

/**
 * A single line of text that scrolls in place, only when it is too long for
 * [modifier]'s width to show in full.
 *
 * Idle text never animates — the scroll only kicks in once measurement proves
 * an ellipsis would otherwise be needed. When it does, the line is drawn twice
 * with [MARQUEE_GAP] between the copies and the pair is crawled leftwards by
 * exactly one copy-plus-gap: the trailing copy chases the leading one in from
 * the right and lands precisely where it started, so the offset reset at the
 * end of the pass falls under a copy already in position and cannot be seen.
 * The line therefore only ever travels one way — right to left, round and back
 * to its resting place — rather than bouncing back the way it came.
 *
 * A pass is: wait [startDelayMillis] (used to stagger the artist line behind
 * the title), crawl one full loop, then rest [MARQUEE_REST_MS] at the start
 * before going again. [onOverflowChange] reports whether this line is scrolling
 * at all, so a sibling line can decide whether it needs to stagger behind it.
 *
 * A line too long for its width fades out at its end rather than stopping at
 * a hard edge, as Apple's does, and once it is crawling at its start too — see
 * [marqueeFade]. [leading] and [trailing] sit either side of the line,
 * outside the crawl — the explicit badge goes before the title.
 *
 * With [enabled] false the line holds still at its start — no copies, no
 * animation, nothing left running off screen — and only fades at its end.
 */
@Composable
internal fun MarqueeText(
    text: String,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    startDelayMillis: Long = 0L,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    onOverflowChange: (Boolean) -> Unit = {},
) {
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        if (leading != null) {
            leading()
            Spacer(Modifier.width(6.dp))
        }
        BoxWithConstraints(Modifier.weight(1f, fill = false).clipToBounds()) {
            val maxWidthPx = constraints.maxWidth
            val layout = remember(text, style, maxWidthPx) {
                textMeasurer.measure(text = text, style = style, maxLines = 1, softWrap = false)
            }
            val overflowing = layout.size.width > maxWidthPx
            val crawls = enabled && overflowing
            LaunchedEffect(crawls) { onOverflowChange(crawls) }

            // One whole copy plus the gap behind it: that is the distance at
            // which the second copy is sitting exactly where the first was.
            val travelPx = if (crawls) {
                layout.size.width + with(density) { MARQUEE_GAP.roundToPx() }
            } else {
                0
            }

            val offsetX = remember { Animatable(0f) }
            LaunchedEffect(text, travelPx, startDelayMillis) {
                offsetX.snapTo(0f)
                if (travelPx <= 0) return@LaunchedEffect
                val pxPerMs = with(density) { MARQUEE_DP_PER_SEC.dp.toPx() } / 1000f
                val scrollMs = (travelPx / pxPerMs).roundToInt().coerceAtLeast(400)
                delay(startDelayMillis)
                while (true) {
                    offsetX.animateTo(-travelPx.toFloat(), tween(scrollMs, easing = LinearEasing))
                    // Invisible: the trailing copy has arrived at the leading
                    // one's starting mark, so the line is already back where
                    // this puts it.
                    offsetX.snapTo(0f)
                    delay(MARQUEE_REST_MS)
                }
            }

            Row(
                // Measured unbounded so the copies actually lay out at their
                // full width, wider than the clipped box around them — bounded,
                // the text is truncated during its own measurement and sliding
                // it sideways just moves an already-cut string.
                modifier = Modifier
                    .marqueeFade(overflowing, travelPx) { offsetX.value }
                    .wrapContentWidth(align = Alignment.Start, unbounded = true)
                    .offset { IntOffset(offsetX.value.roundToInt(), 0) },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MarqueeLine(text = text, style = style, color = color)
                if (crawls) {
                    Spacer(Modifier.width(MARQUEE_GAP))
                    MarqueeLine(text = text, style = style, color = color)
                }
            }
        }
        if (trailing != null) {
            Spacer(Modifier.width(6.dp))
            trailing()
        }
    }
}

/**
 * A marquee line's fades, where it [overflows] its box: out at its end always,
 * and at its start while it is away from its resting place — in over the first
 * fade's width of a pass of [travelPx] and back out over the last, by when the
 * copy chasing it has arrived where it started. [offset] is read as it draws.
 */
private fun Modifier.marqueeFade(overflows: Boolean, travelPx: Int, offset: () -> Float): Modifier =
    if (!overflows) {
        this
    } else {
        composed {
            val fadePx = with(LocalDensity.current) { LINE_FADE.toPx() }
            fadingEdges(
                LINE_FADE,
                start = {
                    val moved = -offset()
                    minOf(moved, travelPx - moved) / fadePx
                },
                end = { 1f },
            )
        }
    }

/** One copy of a marquee's line, laid out at its full width rather than clipped. */
@Composable
private fun MarqueeLine(text: String, style: TextStyle, color: Color) {
    Text(
        text = text,
        style = style,
        color = color,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Clip,
    )
}

/**
 * The artist line: [MarqueeText] again, with every credited name in it tappable.
 *
 * ## Why not a scrolling row of links
 *
 * It was tried, and it is the obvious thing to reach for. It cannot be made to
 * work: a scroll state has to mutate to move the text, and every mutation
 * cancels whatever the finger was doing. With the crawl advancing the row every
 * frame, a tap that landed was a tap on whatever name the crawl had moved a name
 * into the finger's place — tapping "Blacha 2115" opened "Bedoes 2115". The
 * crawl also ran a scroll mutation per frame, which is what stopped a drag from
 * ever holding the row still.
 *
 * [MarqueeText] has neither problem, because it never scrolls anything. It
 * measures the string, draws it twice, and slides the pair with an
 * `Animatable` — no scroll state, no pointer interaction, and a tap lands on the
 * name that is under it. So this is that component, unchanged in every respect
 * that can be seen: same measurement, same clip, same two copies with the same
 * gap, same travel, same pace, same rest, same stagger, same ellipsis-free
 * clipping.
 *
 * The only difference is inside the copies, where the single line of text is now
 * the stretches [creditSegments] cut it into. The stretches are laid out back to
 * back with no gap of their own, so the line measures and draws the same; only
 * the stretches that are credited carry a tap target, and a credit with no
 * channel behind it carries none.
 */
@Composable
internal fun ArtistCreditsMarquee(
    /** The credit line as the source spelled it — this is what gets drawn. */
    text: String,
    credits: List<ArtistCredit>,
    style: TextStyle,
    color: Color,
    onOpenArtist: (browseId: String?, name: String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    startDelayMillis: Long = 0L,
) {
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    val segments = remember(text, credits) { creditSegments(text, credits) }

    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        BoxWithConstraints(Modifier.weight(1f, fill = false).clipToBounds()) {
            val maxWidthPx = constraints.maxWidth
            // Measured as one string, exactly as the single-line version measured
            // it, so the line starts crawling at the same moment and travels the
            // same distance.
            val layout = remember(text, style, maxWidthPx) {
                textMeasurer.measure(text = text, style = style, maxLines = 1, softWrap = false)
            }
            val overflowing = layout.size.width > maxWidthPx
            val crawls = enabled && overflowing
            val travelPx = if (crawls) {
                layout.size.width + with(density) { MARQUEE_GAP.roundToPx() }
            } else {
                0
            }

            val offsetX = remember { Animatable(0f) }
            LaunchedEffect(text, travelPx, startDelayMillis) {
                offsetX.snapTo(0f)
                if (travelPx <= 0) return@LaunchedEffect
                val pxPerMs = with(density) { MARQUEE_DP_PER_SEC.dp.toPx() } / 1000f
                val scrollMs = (travelPx / pxPerMs).roundToInt().coerceAtLeast(400)
                delay(startDelayMillis)
                while (true) {
                    offsetX.animateTo(-travelPx.toFloat(), tween(scrollMs, easing = LinearEasing))
                    // Invisible, for the reason the single-line version's is: the
                    // trailing copy has arrived where the leading one started.
                    offsetX.snapTo(0f)
                    delay(MARQUEE_REST_MS)
                }
            }

            Row(
                modifier = Modifier
                    .marqueeFade(overflowing, travelPx) { offsetX.value }
                    .wrapContentWidth(align = Alignment.Start, unbounded = true)
                    .offset { IntOffset(offsetX.value.roundToInt(), 0) },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CreditLine(segments = segments, style = style, color = color, onOpenArtist = onOpenArtist)
                if (crawls) {
                    Spacer(Modifier.width(MARQUEE_GAP))
                    CreditLine(segments = segments, style = style, color = color, onOpenArtist = onOpenArtist)
                }
            }
        }
    }
}

/**
 * One copy of the credit line: its stretches laid end to end, each credited one
 * tappable.
 *
 * No padding and no gap around a name, because any air of the project's own
 * would be air the single-line version never had — a name's tap target is its
 * glyphs, which is what the title above it does too.
 */
@Composable
private fun CreditLine(
    segments: List<CreditSegment>,
    style: TextStyle,
    color: Color,
    onOpenArtist: (browseId: String?, name: String) -> Unit,
) {
    segments.forEach { segment ->
        val credit = segment.credit
        Text(
            text = segment.text,
            style = style,
            color = color,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Clip,
            modifier = if (credit == null) {
                Modifier
            } else {
                Modifier
                    // The same shape a whole linked row presses with, so a name
                    // answers a finger the way the title above it does.
                    .clip(LinkPressShape)
                    // Tappable even with no channel behind it. YouTube links the
                    // credited artists inconsistently — the same album leaves
                    // one name linked and another not — so a name without an id
                    // is a name the reader still expects to be able to open, and
                    // the host resolves it by asking for that exact name and
                    // opening only what answers to it exactly.
                    .clickable { onOpenArtist(credit.browseId, credit.name) }
            },
        )
    }
}

/**
 * Measure a child wider than its slot by [gutter] on each side and place it back
 * over that margin, still reporting the original width to the parent.
 *
 * The lists are the only things in the player you can scroll, and the side
 * padding left a strip of bare sheet down each edge. A finger that drifted into
 * one scrolled nothing and closed the player instead. Matching content padding
 * puts every row back exactly where it was drawn, so this is invisible.
 */
internal fun Modifier.bleedHorizontally(gutter: Dp): Modifier = layout { measurable, constraints ->
    val extra = gutter.roundToPx() * 2
    val widened = if (constraints.hasBoundedWidth) {
        constraints.copy(
            minWidth = constraints.minWidth + extra,
            maxWidth = constraints.maxWidth + extra,
        )
    } else {
        constraints
    }
    val placeable = measurable.measure(widened)
    val width = (placeable.width - extra).coerceAtLeast(0)
    layout(width, placeable.height) {
        placeable.place(-(placeable.width - width) / 2, 0)
    }
}

private fun formatTime(ms: Long): String {
    if (ms <= 0) return "0:00"
    val minutes = TimeUnit.MILLISECONDS.toMinutes(ms)
    val seconds = TimeUnit.MILLISECONDS.toSeconds(ms) % 60
    return "%d:%02d".format(Locale.ROOT, minutes, seconds)
}

/**
 * The gap between the two timestamps under the seek bar: just the "Lossless"
 * badge when one applies, and nothing otherwise. The stats line that used to
 * fall back to lives inside the sleeve now (see the bottom-centre overlay on
 * the artwork Box above), so there is no tap here to swap it in — the two say
 * the same thing at different resolutions, both read off the stream being
 * decoded rather than off what a source offered to send.
 */
@Composable
private fun LosslessOrStats(
    isLoading: Boolean,
    stillRacing: Boolean,
    losslessRequested: Boolean,
    nerdStats: NerdStats.Snapshot?,
    modifier: Modifier = Modifier,
) {
    // A tap on the badge opens a compact card of what is playing, as Apple
    // Music does on its Lossless badge: where it comes from, the codec, the
    // bitrate, the depth and the rate. Nothing to show before it is measured.
    var infoOpen by remember { mutableStateOf(false) }
    val haptics = rememberHaptics()
    Box(
        modifier = modifier.then(
            if (nerdStats != null) {
                Modifier.clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) {
                    haptics.play(Haptic.Tap)
                    infoOpen = true
                }
            } else {
                Modifier
            },
        ),
        contentAlignment = Alignment.Center,
    ) {
        LosslessBadge(isLoading, stillRacing, losslessRequested, nerdStats)
        if (infoOpen && nerdStats != null) {
            Popup(
                popupPositionProvider = remember { AboveAnchor() },
                onDismissRequest = { infoOpen = false },
                properties = PopupProperties(focusable = true),
            ) {
                BadgeInfoCard(nerdStats, onClose = { infoOpen = false })
            }
        }
    }
}

/** Places a popup centred over its anchor, just above it, kept inside the window. */
private class AboveAnchor : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        val gap = 12
        val x = (anchorBounds.center.x - popupContentSize.width / 2)
            .coerceIn(0, (windowSize.width - popupContentSize.width).coerceAtLeast(0))
        val above = anchorBounds.top - popupContentSize.height - gap
        val y = if (above >= 0) above else anchorBounds.bottom + gap
        return IntOffset(x, y)
    }
}

/**
 * What the badge stands for, spelled out: the source (and whether it is the
 * listener's own file or the cache), the codec, depth, rate, bitrate and
 * channels — the stats-for-nerds line, compacted, for whoever asks.
 */
@Composable
private fun BadgeInfoCard(stats: NerdStats.Snapshot, onClose: () -> Unit) {
    val name = stats.sourceName
    val source = when {
        name == NerdStats.LOCAL_SOURCE -> stringResource(Res.string.badge_info_your_copy)
        name.isNullOrBlank() || name == "Unknown" || name.startsWith("YouTube", ignoreCase = true) -> null
        else -> name
    }?.let { if (stats.fromCache) "$it · ${stringResource(Res.string.from_cache)}" else it }
    val rows = buildList {
        source?.let { add(stringResource(Res.string.badge_info_source) to it) }
        (codecLabel(stats.mimeType)?.let { codec -> stats.container?.let { "$codec ($it)" } ?: codec })
            ?.let { add(stringResource(Res.string.badge_info_format) to it) }
        stats.bitDepth?.takeIf { it > 1 }?.let { add(stringResource(Res.string.badge_info_bit_depth) to stringResource(Res.string.bit_depth, it)) }
        stats.sampleRateHz?.let {
            add(
                stringResource(Res.string.badge_info_sample_rate) to
                    (NerdStats.megahertzLabel(it) ?: "%.1f kHz".format(Locale.ROOT, it / 1000f).replace(".0 kHz", " kHz")),
            )
        }
        (stats.bitrateKbps ?: stats.pcmDataRateKbps)?.let { add(stringResource(Res.string.badge_info_bitrate) to "$it kbps") }
        stats.channels?.let {
            add(
                stringResource(Res.string.badge_info_channels) to when (it) {
                    1 -> stringResource(Res.string.mono)
                    2 -> stringResource(Res.string.stereo)
                    else -> stringResource(Res.string.channel_count, it)
                },
            )
        }
    }
    Column(
        modifier = Modifier
            .widthIn(min = 200.dp, max = 300.dp)
            .shadow(16.dp, RoundedCornerShape(18.dp))
            .playerPopupSurface(RoundedCornerShape(18.dp))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClose)
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        rows.forEach { (label, value) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.55f),
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(16.dp))
                Text(
                    text = value,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                    color = Color.White,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun LosslessBadge(
    isLoading: Boolean,
    stillRacing: Boolean,
    losslessRequested: Boolean,
    nerdStats: NerdStats.Snapshot?,
    modifier: Modifier = Modifier,
) {
    // A file on the phone is described by what it is — "24-bit · 96 kHz" —
    // since "Hi-Res" would be a claim about a file nobody vouched for.
    val fromDevice = nerdStats?.sourceName == NerdStats.LOCAL_SOURCE
    val deviceQuality = if (fromDevice) nerdStats.qualityLine() else null
    // Who is serving a lossy stream (or, out of the cache, who first did);
    // YouTube is omitted on Android so only other providers (JioSaavn, addons)
    // are announced under the bar.
    val lossySource = nerdStats?.sourceName
        ?.takeUnless {
            it.isBlank() ||
                it == NerdStats.LOCAL_SOURCE ||
                it == "Unknown" ||
                it.startsWith("YouTube", ignoreCase = true)
        }
    when {
        // Still resolving — either the player itself is buffering, or a
        // module is still racing YouTube for this track in the background
        // (see [NerdStats.racingLossless]) even though YouTube already won
        // and is audible. Either way nothing measured yet to confirm with,
        // so this is a statement of intent, not a result — no shimmer, so
        // it never reads as "confirmed" before it is.
        // [stillRacing] on its own, not gated on the lossless preference: a
        // module outranks YouTube on the strength of the source order alone,
        // so the lookup runs — and can come back lossless — with that switch
        // off. Gating this on it left the badge blank through the wait and
        // then jumped straight to "Hi-Res Lossless".
        // The [isLoading] half is gated on `nerdStats == null` rather than
        // `nerdStats?.isLossless != true`: `isLoading` is just
        // `STATE_BUFFERING`, which a seek trips for a track whose quality
        // question was already settled — swallowing back into cache still
        // rebuffers. Gating on `!= true` read that rebuffer as "resolving"
        // again and flashed "Upgrading Quality" over a track already known
        // to be, say, Hi-Quality with no lossless copy anywhere. Once
        // [nerdStats] exists there is something measured to show instead, so
        // only a genuinely unmeasured track — or a real race via
        // [stillRacing] — earns this label.
        (stillRacing && nerdStats?.isLossless != true) ||
            (isLoading && losslessRequested && nerdStats == null) -> LosslessLabel(
            text = stringResource(Res.string.upgrading_quality),
            iconPainter = painterResource(Res.drawable.ic_lossless),
            // Breathes for as long as the search runs: a wait, not a result,
            // and the one badge state that is still going to change.
            pulsing = true,
            animated = false,
            modifier = modifier,
        )
        deviceQuality != null -> LosslessLabel(
            text = deviceQuality,
            iconPainter = painterResource(Res.drawable.ic_lossless),
            animated = nerdStats?.isLossless == true,
            modifier = modifier,
        )
        nerdStats?.isLossless == true -> LosslessLabel(
            // Same line Tidal, Qobuz and Apple Music draw it at — see
            // [NerdStats.Snapshot.isHiRes].
            // The industry's own words in every language, as Apple Music
            // shows them: 24-bit is Hi-Res, 16-bit is Lossless. Only when the
            // depth is unknown does the sample rate decide. DSD reads as 1-bit
            // and is hi-res by any measure.
            text = if (nerdStats.bitDepth?.let { it > 16 || it == 1 } ?: nerdStats.isHiRes) "Hi-Res Lossless" else "Lossless",
            iconPainter = painterResource(Res.drawable.ic_lossless),
            // Shimmer is reserved for the thing that was asked for and
            // confirmed. It is what makes the badge read as an achievement
            // rather than a label, which only one of these two is.
            animated = true,
            modifier = modifier,
        )
        nerdStats?.isDolbyAtmos == true -> LosslessLabel(
            text = "Dolby Atmos",
            animated = true,
            iconPainter = painterResource(Res.drawable.ic_dolby_atmos),
            modifier = modifier,
        )
        // Lossy: say who is serving it — YouTube, JioSaavn, an addon — with the
        // same glyph, without the shimmer lossless earns.
        lossySource != null -> LosslessLabel(
            text = lossySource,
            animated = false,
            iconPainter = painterResource(Res.drawable.ic_lossless),
            modifier = modifier,
        )
        // Below that, no badge: "Medium Quality" and "Data Saver" are gone.
        // The space under the bar is kept for what is worth announcing.
        else -> {}
    }
}

/** A quality glyph ahead of the status label. */
@Composable
private fun LosslessLabel(
    text: String,
    animated: Boolean,
    iconPainter: Painter,
    modifier: Modifier = Modifier,
    /** Fades the whole label in and out, for a state that is still in progress. */
    pulsing: Boolean = false,
    /** Unspecified draws [iconPainter] at its own size. */
    iconSize: Dp = Dp.Unspecified,
) {
    // Only while asked for, and not at all under "Reduce animation": the
    // label then just holds still, which says "waiting" well enough.
    val reduceAnimation by PlayerSettings.reduceAnimation.collectAsStateWithLifecycle()
    val pulse = if (pulsing && !reduceAnimation) {
        rememberInfiniteTransition(label = "upgradingPulse").animateFloat(
            initialValue = 1f,
            targetValue = UPGRADING_PULSE_LOW,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = UPGRADING_PULSE_MS, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "upgradingPulseAlpha",
        )
    } else {
        null
    }
    Row(
        // Read in the layer, so a frame of the pulse is a redraw of this one
        // label — no recomposition, no relayout. ModulateAlpha fades each draw
        // call in place rather than through an offscreen buffer: the glyph and
        // the word never overlap, so there is nothing a buffer would fix.
        modifier = modifier
            .graphicsLayer {
                alpha = pulse?.value ?: 1f
                compositingStrategy = CompositingStrategy.ModulateAlpha
            }
            .additiveChrome(LocalPlayerChrome.current),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val tint = chromeWhite(if (animated) 0.7f else 0.45f)
        // At the drawable's own size — the wave is wide, the double-D
        // nearly square, and one box squashed one of them.
        Icon(
            painter = iconPainter,
            contentDescription = null,
            tint = tint,
            modifier = if (iconSize.isSpecified) Modifier.size(iconSize) else Modifier,
        )
        Spacer(Modifier.width(4.dp))
        if (animated) {
            ShimmerText(text = text)
        } else {
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Medium,
                    fontSize = (MaterialTheme.typography.labelMedium.fontSize.value + BADGE_SIZE_BUMP).sp,
                ),
                color = chromeWhite(0.45f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * "Lossless", with a highlight band sweeping left to right across it every
 * three seconds — confirmed, not just claimed, so it's worth the shine.
 *
 * The band's width is measured off the text itself via [onSizeChanged]
 * rather than assumed, so the sweep always clears the word fully at both
 * ends instead of being sized for whatever length happened to be typical.
 *
 * [style] and [baseAlpha] default to the quality badge's own look; the output
 * caption under the transport passes its own so the same sweep can run across
 * a differently-sized, centred line without the badge's styling leaking in.
 */
@Composable
private fun ShimmerText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.labelMedium.copy(
        fontWeight = FontWeight.Medium,
        fontSize = (MaterialTheme.typography.labelMedium.fontSize.value + BADGE_SIZE_BUMP).sp,
    ),
    baseAlpha: Float = 0.55f,
) {
    val transition = rememberInfiniteTransition(label = "lossless-shimmer")
    val progress = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "lossless-shimmer-progress",
    )
    val tint = Color.White.copy(alpha = if (LocalPlayerChrome.current) CHROME_FULL_ALPHA else 1f)
    val baseColor = chromeWhite(baseAlpha)
    // The glyphs are laid out and drawn once, in the plain tint, and the moving
    // band is painted over them in the draw phase with SrcIn — which keeps the
    // glyphs' coverage and takes the gradient's colour, the same pixels a
    // brush in the text style draws. As a brush the band was part of the
    // style, so every frame of the sweep recomposed the text for the whole
    // length of a lossless track.
    Text(
        text = text,
        style = style,
        color = tint,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                val width = size.width
                val band = width * 0.6f
                val center = -band + progress.value * (width + 2 * band)
                drawRect(
                    brush = Brush.linearGradient(
                        colorStops = arrayOf(0f to baseColor, 0.5f to tint, 1f to baseColor),
                        start = Offset(center - band, 0f),
                        end = Offset(center + band, 0f),
                    ),
                    blendMode = BlendMode.SrcIn,
                )
            },
    )
}

/**
 * "FLAC · 24-bit · 96.0 kHz · 4608 kbps · Stereo" — whichever of those the
 * player has actually reported. A figure it hasn't is dropped rather than
 * filled in, so a short line means little was known, never that something was
 * invented.
 *
 * Bitrate is stated for a lossless stream too, and is the rate its samples
 * decode to — 1411 for 16-bit/44.1kHz, 4608 for 24-bit/96kHz. It is the same
 * figure Tidal, Qobuz and Apple Music print next to a lossless track, and the
 * one a listener can carry from track to track; a FLAC's compressed rate
 * cannot, because it says more about how compressible that recording was than
 * about the copy being played.
 */
@Composable
private fun NerdStats.Snapshot.describe(): String? {
    val parts = buildList {
        // Read back off disk rather than streamed: worth saying, since the
        // badge under the seek bar names who first served it.
        if (fromCache) add(stringResource(Res.string.from_cache))
        codecLabel(mimeType)?.let(::add)
        bitDepth?.let { add(stringResource(Res.string.bit_depth, it)) }
        sampleRateHz?.let { add(NerdStats.megahertzLabel(it) ?: "%.1f kHz".format(Locale.ROOT, it / 1000f)) }
        bitrateKbps?.let { add("$it kbps") }
        channels?.let {
            add(
                when (it) {
                    1 -> stringResource(Res.string.mono)
                    2 -> stringResource(Res.string.stereo)
                    else -> stringResource(Res.string.channel_count, it)
                },
            )
        }
    }
    return parts.joinToString(" · ").takeIf { it.isNotEmpty() }
}

/**
 * A file's own quality for the badge under the seek bar: "24-bit · 96 kHz"
 * when it is lossless, "MP3 · 320 kbps" when it is not, null while the
 * decoder has not said.
 */
@Composable
private fun NerdStats.Snapshot.qualityLine(): String? {
    val parts = if (isLossless) {
        listOfNotNull(
            bitDepth?.takeIf { it > 1 }?.let { stringResource(Res.string.bit_depth, it) } ?: container,
            sampleRateHz?.let { NerdStats.megahertzLabel(it) ?: "%.1f kHz".format(Locale.ROOT, it / 1000f).replace(".0 kHz", " kHz") },
        )
    } else {
        listOfNotNull(codecLabel(mimeType), bitrateKbps?.let { "$it kbps" })
    }
    return parts.joinToString(" · ").takeIf { it.isNotEmpty() }
}

/** The codec under its usual name rather than its MIME type. */
private fun codecLabel(mimeType: String?): String? = when {
    mimeType == null -> null
    mimeType.endsWith("opus") -> "Opus"
    mimeType.endsWith("mp4a-latm") -> "AAC"
    mimeType.endsWith("vorbis") -> "Vorbis"
    mimeType.endsWith("mpeg") -> "MP3"
    mimeType.endsWith("flac") -> "FLAC"
    mimeType.endsWith("alac") -> "ALAC"
    else -> mimeType.substringAfter('/').uppercase(Locale.ROOT)
}

/** Wording for the stats line; see [TrackAnalysisState]. */
@Composable
private fun TrackAnalysisState.localizedLabel(): String = when (this) {
    TrackAnalysisState.ANALYSED -> stringResource(Res.string.analysis_complete)
    TrackAnalysisState.REFINING -> stringResource(Res.string.analysis_refining)
    TrackAnalysisState.ANALYSING -> stringResource(Res.string.analysis_in_progress)
    TrackAnalysisState.WAITING -> stringResource(Res.string.waiting)
    TrackAnalysisState.FAILED -> stringResource(Res.string.failed)
}

/** AirPlay icon size inside the output glyph calculation, matching Octva. */
private val PILL_OUTPUT_AIRPLAY_SIZE = 19.5.dp

@Composable
internal fun rememberQueueRepeatBadgePresence(
    queueOpen: Boolean,
    repeatMode: Int,
    shuffleEnabled: Boolean,
): State<Float> {
    val showBadge = !queueOpen && (shuffleEnabled || repeatMode == RepeatModes.ALL || repeatMode == RepeatModes.ONE)
    return rememberQueueBadgePresence(showBadge, "queueRepeatBadge")
}

/** The AutoPlay mark in the queue glyph's lower corner, while AutoPlay is on. */
@Composable
internal fun rememberQueueAutoplayBadgePresence(queueOpen: Boolean, autoplayEnabled: Boolean): State<Float> =
    rememberQueueBadgePresence(!queueOpen && autoplayEnabled, "queueAutoplayBadge")

@Composable
private fun rememberQueueBadgePresence(showBadge: Boolean, label: String): State<Float> {
    val reduceAnimation by PlayerSettings.reduceAnimation.collectAsStateWithLifecycle()
    val target = if (showBadge) 1f else 0f
    if (reduceAnimation) return rememberUpdatedState(target)
    return animateFloatAsState(
        targetValue = target,
        animationSpec = tween(180, easing = FastOutSlowInEasing),
        label = label,
    )
}

@Composable
private fun QueueGlyphWithBadges(
    queueOpen: Boolean,
    repeatMode: Int,
    shuffleEnabled: Boolean,
    autoplayEnabled: Boolean,
    queueRepeatBadgePresence: State<Float>,
    queueAutoplayBadgePresence: State<Float>,
    onToggleQueue: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val (badgeIcon, badgeStatus) = when {
        repeatMode == RepeatModes.ONE -> BitChordIcons.QueueRepeatOne to Res.string.repeat_one
        shuffleEnabled -> BitChordIcons.QueueShuffle to Res.string.shuffle_on
        repeatMode == RepeatModes.ALL -> BitChordIcons.QueueRepeat to Res.string.repeat_all
        else -> null to null
    }
    val anyBadge = badgeIcon != null || autoplayEnabled
    val blendInParent = anyBadge && !queueOpen && LocalPlayerChrome.current
    val status = listOfNotNull(
        badgeStatus?.let { stringResource(it) },
        if (autoplayEnabled) stringResource(Res.string.autoplay_on) else null,
    ).joinToString(", ").takeIf { it.isNotEmpty() && !queueOpen }
    Box(
        modifier
            .then(if (badgeIcon != null) Modifier.queueRepeatDisc(queueRepeatBadgePresence) else Modifier)
            .then(if (autoplayEnabled) Modifier.queueRepeatDisc(queueAutoplayBadgePresence, bottom = true) else Modifier)
            .then(
                when {
                    blendInParent -> Modifier.vibrantChrome(true)
                    anyBadge && !queueOpen -> Modifier.graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                    else -> Modifier
                },
            ),
    ) {
        BottomGlyph(
            icon = BitChordIcons.Queue,
            contentDescription = stringResource(Res.string.up_next),
            onClick = onToggleQueue,
            highlighted = queueOpen,
            haptic = if (queueOpen) Haptic.Tap else Haptic.Expand,
            vibrant = true,
            statusDescription = status,
            blendInParent = blendInParent,
        )
        if (badgeIcon != null) {
            QueueRepeatBadge(badgeIcon, queueRepeatBadgePresence, blendInParent, Modifier.matchParentSize())
        }
        if (autoplayEnabled) {
            QueueRepeatBadge(
                BitChordIcons.Infinity,
                queueAutoplayBadgePresence,
                blendInParent,
                Modifier.matchParentSize(),
                bottom = true,
            )
        }
    }
}

@Composable
private fun QueueRepeatBadge(
    icon: ImageVector,
    presence: State<Float>,
    chrome: Boolean,
    modifier: Modifier,
    bottom: Boolean = false,
) {
    val ink = if (chrome) VibrantChromeInk else chromeWhite(0.95f)
    Box(
        modifier = modifier.queueRepeatDisc(presence, cutout = true, bottom = bottom)
            .absolutePadding(
                top = if (bottom) 0.dp else QueueRepeatBadgeInset,
                bottom = if (bottom) QueueRepeatBadgeInset else 0.dp,
                right = QueueRepeatBadgeInset,
            ),
        contentAlignment = if (bottom) AbsoluteAlignment.BottomRight else AbsoluteAlignment.TopRight,
    ) {
        Box(
            modifier = Modifier.size(QueueRepeatBadgeSize)
                .graphicsLayer {
                    val shown = presence.value
                    alpha = shown
                    val s = queueRepeatBadgeScale(shown)
                    scaleX = s
                    scaleY = s
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = ink, modifier = Modifier.size(13.dp))
        }
    }
}

private val QueueRepeatBadgeInset = 4.dp
private val QueueRepeatBadgeSize = 17.dp
private fun queueRepeatBadgeScale(shown: Float) = 0.8f + 0.2f * shown

private fun Modifier.queueRepeatDisc(
    presence: State<Float>,
    cutout: Boolean = false,
    bottom: Boolean = false,
): Modifier = drawWithCache {
    val radius = QueueRepeatBadgeSize.roundToPx() / 2f
    val inset = QueueRepeatBadgeInset.roundToPx()
    val center = Offset(size.width - inset - radius, if (bottom) size.height - inset - radius else inset + radius)
    val brush = if (cutout) {
        Brush.radialGradient(
            colorStops = arrayOf(0f to Color.Black, 0.78f to Color.Black, 1f to Color.Transparent),
            center = center,
            radius = radius,
        )
    } else {
        Brush.radialGradient(
            colorStops = arrayOf(
                0f to Color.White.copy(alpha = 0.16f),
                0.78f to Color.White.copy(alpha = 0.12f),
                1f to Color.Transparent,
            ),
            center = center,
            radius = radius,
        )
    }
    val blendMode = if (cutout) BlendMode.DstOut else BlendMode.SrcOver
    onDrawBehind {
        val shown = presence.value
        if (shown > 0f) {
            scale(queueRepeatBadgeScale(shown), pivot = center) {
                drawCircle(brush, radius, center, alpha = shown, blendMode = blendMode)
            }
        }
    }
}

/** The queue's playback modes; the caller keeps this above the list viewport. */
@Composable
internal fun QueuePlaybackControls(
    shuffleEnabled: Boolean,
    repeatMode: Int,
    autoplayEnabled: Boolean,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleAutoplay: () -> Unit,
    autoMixControl: (@Composable (Modifier) -> Unit)?,
) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            QueuePlaybackPill(
                icon = BitChordIcons.QueueShuffle,
                label = stringResource(Res.string.queue_shuffle),
                state = stringResource(if (shuffleEnabled) Res.string.shuffle_on else Res.string.shuffle_off),
                active = shuffleEnabled,
                haptic = if (shuffleEnabled) Haptic.ToggleOff else Haptic.ToggleOn,
                onClick = onToggleShuffle,
                modifier = Modifier.weight(1f),
                tapWindowMs = SHUFFLE_TAP_WINDOW_MS,
            )
            QueuePlaybackPill(
                icon = if (repeatMode == RepeatModes.ONE) BitChordIcons.QueueRepeatOne else BitChordIcons.QueueRepeat,
                label = stringResource(Res.string.queue_repeat),
                state = when (repeatMode) {
                    RepeatModes.ONE -> stringResource(Res.string.repeat_one)
                    RepeatModes.ALL -> stringResource(Res.string.repeat_all)
                    else -> stringResource(Res.string.repeat_off)
                },
                active = repeatMode != RepeatModes.OFF,
                haptic = when (repeatMode) {
                    RepeatModes.OFF -> Haptic.ToggleOn
                    RepeatModes.ONE -> Haptic.ToggleOff
                    else -> Haptic.Select
                },
                onClick = onCycleRepeat,
                modifier = Modifier.weight(1f),
            )
            QueuePlaybackPill(
                icon = BitChordIcons.Infinity,
                label = stringResource(Res.string.autoplay),
                state = stringResource(if (autoplayEnabled) Res.string.autoplay_on else Res.string.autoplay_off),
                active = autoplayEnabled,
                haptic = if (autoplayEnabled) Haptic.ToggleOff else Haptic.ToggleOn,
                onClick = onToggleAutoplay,
                modifier = Modifier.weight(1f),
                tapWindowMs = AUTOPLAY_TAP_WINDOW_MS,
            )
            autoMixControl?.invoke(Modifier.weight(1f))
        }
    }
}

/** Uses the queue treatment without taking ownership of the platform setting. */
@Composable
fun QueueAutoMixPill(checked: Boolean, enabled: Boolean, onToggle: () -> Unit, modifier: Modifier) {
    QueuePlaybackPill(
        icon = BitChordIcons.QueueAutoMix,
        label = stringResource(Res.string.queue_automix),
        state = stringResource(if (checked) Res.string.queue_automix_on else Res.string.queue_automix_off),
        active = checked,
        haptic = if (checked) Haptic.ToggleOff else Haptic.ToggleOn,
        onClick = onToggle,
        modifier = modifier,
        enabled = enabled,
    )
}

@Composable
private fun QueuePlaybackPill(
    icon: ImageVector,
    label: String,
    state: String,
    active: Boolean,
    haptic: Haptic,
    onClick: () -> Unit,
    modifier: Modifier,
    tapWindowMs: Long = 0L,
    enabled: Boolean = true,
) {
    val fill by animateColorAsState(Color.White.copy(alpha = if (active) 0.76f else 0.14f), label = "queuePillFill")
    val ink by animateColorAsState(if (active) Color.Black.copy(alpha = 0.9f) else Color.White, label = "queuePillInk")
    val haptics = rememberHaptics()
    val lastTap = remember { mutableLongStateOf(-tapWindowMs) }
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .height(48.dp)
            .alpha(if (enabled) 1f else 0.38f)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = Role.Button,
            ) {
                val now = uptimeMillis()
                if (now - lastTap.longValue >= tapWindowMs) {
                    lastTap.longValue = now
                    haptics.play(haptic)
                    onClick()
                }
            }
            .semantics {
                contentDescription = label
                stateDescription = state
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier.fillMaxWidth()
                .height(36.dp)
                .clip(CircleShape)
                .background(fill)
                .indication(interaction, ripple(bounded = false, color = ink)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = ink, modifier = Modifier.size(24.dp))
        }
    }
}

/**
 * Floating bottom row for portrait NowPlayingScreen in modern style:
 * Shows the "Playing from [Origin]" thumbnail + title on the left,
 * and clean bare action glyphs (Lyrics, Audio Output, Party, Queue with mode badges)
 * on the right.
 */
@Composable
internal fun PlayerBottomRow(
    song: Song,
    playedBy: String?,
    lyricsOpen: Boolean,
    queueOpen: Boolean,
    repeatMode: Int,
    shuffleEnabled: Boolean,
    autoplayEnabled: Boolean,
    queueRepeatBadgePresence: State<Float>,
    queueAutoplayBadgePresence: State<Float>,
    onToggleLyrics: () -> Unit,
    onToggleQueue: () -> Unit,
    onOpenOutput: () -> Unit,
    onOpenListenTogetherMembers: () -> Unit,
    onOpenPlaybackOrigin: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = rememberHaptics()
    val badge = rememberPartyBadge()
    val hideSongStatus by PlayerSettings.hideSongStatus.collectAsStateWithLifecycle()
    val showPartyButton by PlayerSettings.showListenTogetherButton.collectAsStateWithLifecycle()
    val devices by PlayerPlatform.host.devices.collectAsStateWithLifecycle()
    val openConnect = showPartyButton || badge.inParty || devices.others.any { it.connected }
    val output = rememberOutputGlyph(useAirPlay = openConnect)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (hideSongStatus) {
            Spacer(Modifier.weight(1f))
        } else {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {
                            haptics.play(Haptic.Select)
                            onOpenPlaybackOrigin()
                        },
                    ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
            val artUrl = rememberRemoteArtworkUrl(song)?.artworkAt(ROW_ART_PX)
            AsyncImage(
                model = artUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.White.copy(alpha = 0.12f)),
            )

            Spacer(Modifier.width(10.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = stringResource(Res.string.playing_from, "").trim().trimEnd(':'),
                    style = TextStyle(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Normal,
                        color = Color.White.copy(alpha = 0.60f),
                    ),
                    maxLines = 1,
                )
                val originName = song.albumName?.takeIf { it.isNotBlank() }
                    ?: song.playbackSource?.takeIf { it.isNotBlank() }
                    ?: playbackOriginText(song, playedBy).takeIf { it.isNotBlank() }
                    ?: song.title
                Text(
                    text = originName,
                    style = TextStyle(
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        }

        Spacer(Modifier.width(10.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BottomGlyph(
                icon = BitChordIcons.LyricsQuote,
                contentDescription = stringResource(if (lyricsOpen) Res.string.close_lyrics else Res.string.open_lyrics),
                onClick = onToggleLyrics,
                highlighted = lyricsOpen,
                vibrant = true,
            )
            Box(contentAlignment = Alignment.Center) {
                BottomGlyph(
                    icon = output.icon,
                    contentDescription = when {
                        badge.inParty -> stringResource(Res.string.listen_together_open_count, badge.members)
                        openConnect -> stringResource(Res.string.connect_title)
                        else -> stringResource(Res.string.audio_output)
                    },
                    onClick = if (openConnect) onOpenListenTogetherMembers else onOpenOutput,
                    highlighted = badge.inParty,
                    iconSize = output.size * (BOTTOM_ICON_SIZE / PILL_OUTPUT_SIZE),
                    vibrant = true,
                )
                if (badge.inParty) {
                    Text(
                        text = badge.members.toString(),
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 4.dp, end = 2.dp),
                    )
                }
            }
            QueueGlyphWithBadges(
                queueOpen = queueOpen,
                repeatMode = repeatMode,
                shuffleEnabled = shuffleEnabled,
                autoplayEnabled = autoplayEnabled,
                queueRepeatBadgePresence = queueRepeatBadgePresence,
                queueAutoplayBadgePresence = queueAutoplayBadgePresence,
                onToggleQueue = onToggleQueue,
            )
        }
    }
}

/** Optional live demo cue for Personalization preview animations on the real transport controls. */
val LocalPlayerControlsDemoCue = androidx.compose.runtime.compositionLocalOf { -1 }
