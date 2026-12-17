package com.music.bitchord.desktop

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.draw.drawBehind
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.draw.drawWithContent
import com.music.bitchord.ui.icons.LucideIcons
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.MoveToInbox
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Sensors
import com.music.bitchord.ui.icons.AppleIcons
import com.music.bitchord.ui.icons.ApplePlayPauseMorphIcon
import com.music.bitchord.ui.icons.BitChordLogoMark
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.ComposePanel
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.music.bitchord.ui.icons.BitChordIcons
import kotlinx.coroutines.flow.MutableStateFlow
import java.awt.Dimension
import java.awt.EventQueue
import java.awt.GraphicsEnvironment
import java.awt.Point
import java.awt.event.WindowEvent
import java.awt.event.WindowFocusListener
import javax.swing.JDialog
import javax.swing.SwingUtilities

/**
 * Custom dark glass Windows system tray popup, matching BitChord-PC's `tray.html`:
 * blurred artwork glow, track metadata + animated EQ bars, 5-button transport row,
 * and quick actions (Like, Mute, Open BitChord, Settings, Quit).
 */
internal object DesktopTrayPopup {

    data class State(
        val hasTrack: Boolean = false,
        val playing: Boolean = false,
        val hasNext: Boolean = false,
        val shuffle: Boolean = false,
        val repeat: DesktopRepeatMode = DesktopRepeatMode.OFF,
        val muted: Boolean = false,
        val liked: Boolean = false,
        val windowVisible: Boolean = true,
        val title: String? = null,
        val artist: String? = null,
        val artworkUrl: String? = null,
    )

    data class Actions(
        val onPlayPause: () -> Unit = {},
        val onPrevious: () -> Unit = {},
        val onNext: () -> Unit = {},
        val onToggleShuffle: () -> Unit = {},
        val onCycleRepeat: () -> Unit = {},
        val onToggleLike: () -> Unit = {},
        val onAddToPlaylist: () -> Unit = {},
        val onStartRadio: () -> Unit = {},
        val onToggleMute: () -> Unit = {},
        val onMinimizeToTray: () -> Unit = {},
        val onOpenPlayer: () -> Unit = {},
        val onOpenSettings: () -> Unit = {},
        val onQuit: () -> Unit = {},
    )

    private val stateFlow = MutableStateFlow(State())
    internal val openFlow = MutableStateFlow(false)
    internal val fromBottomFlow = MutableStateFlow(true)
    @Volatile
    private var actions = Actions()
    private var dialog: JDialog? = null
    private var lastClosedAt = 0L

    internal const val CARD_WIDTH = 268
    internal const val CARD_HEIGHT = 333

    /** Space between the card and the taskbar edge; the card slides in through it. */
    internal const val EDGE_GAP = 16
    private const val POPUP_WIDTH = CARD_WIDTH
    private const val POPUP_HEIGHT = CARD_HEIGHT + EDGE_GAP
    private const val SIDE_GAP = 12
    internal const val TRAY_ART_PX = 128

    fun bind(newActions: Actions) {
        actions = newActions
    }

    fun publish(state: State) {
        stateFlow.value = state
    }

    fun toggle(screenX: Int, screenY: Int) {
        EventQueue.invokeLater {
            val current = dialog
            if (current != null && current.isVisible) {
                hide()
                return@invokeLater
            }
            // Avoid immediately re-opening if focus-loss just closed it on the same click.
            if (System.currentTimeMillis() - lastClosedAt < 180L) return@invokeLater
            showAt(screenX, screenY)
        }
    }

    fun hide() {
        EventQueue.invokeLater {
            val d = dialog ?: return@invokeLater
            openFlow.value = false
            if (d.isVisible) {
                d.isVisible = false
                lastClosedAt = System.currentTimeMillis()
            }
        }
    }

    private fun showAt(screenX: Int, screenY: Int) {
        val d = ensureDialog()
        val pos = computePosition(screenX, screenY, d.width, d.height)
        d.setLocation(pos.x, pos.y)
        openFlow.value = false
        d.isVisible = true
        openFlow.value = true
        d.toFront()
        d.requestFocus()
    }

    private fun ensureDialog(): JDialog {
        dialog?.let { return it }
        // Per-pixel transparency needs Swing-graphics rendering; without it the panel paints an
        // opaque white backing behind the rounded card.
        val previous = System.getProperty("compose.swing.render.on.graphics")
        System.setProperty("compose.swing.render.on.graphics", "true")
        val panel = ComposePanel().apply {
            isOpaque = false
            background = java.awt.Color(0, 0, 0, 0)
            setContent {
                val state by stateFlow.collectAsState()
                TrayPopupCard(state = state, actions = actions, onDismiss = ::hide)
            }
        }
        if (previous == null) System.clearProperty("compose.swing.render.on.graphics")
        else System.setProperty("compose.swing.render.on.graphics", previous)
        return JDialog().apply {
            isUndecorated = true
            rootPane.isOpaque = false
            (contentPane as? javax.swing.JComponent)?.isOpaque = false
            isAlwaysOnTop = true
            background = java.awt.Color(0, 0, 0, 0)
            rootPane.background = java.awt.Color(0, 0, 0, 0)
            contentPane = panel
            size = Dimension(POPUP_WIDTH, POPUP_HEIGHT)
            addWindowFocusListener(object : WindowFocusListener {
                override fun windowGainedFocus(e: WindowEvent?) {}
                override fun windowLostFocus(e: WindowEvent?) {
                    SwingUtilities.invokeLater { hide() }
                }
            })
        }.also { dialog = it }
    }

    private fun computePosition(anchorX: Int, anchorY: Int, width: Int, height: Int): Point {
        val ge = GraphicsEnvironment.getLocalGraphicsEnvironment()
        val config = ge.screenDevices
            .map { it.defaultConfiguration }
            .firstOrNull { it.bounds.contains(anchorX, anchorY) }
            ?: ge.defaultScreenDevice.defaultConfiguration
        val bounds = config.bounds
        val insets = java.awt.Toolkit.getDefaultToolkit().getScreenInsets(config)
        val left = bounds.x + insets.left
        val right = bounds.x + bounds.width - insets.right
        val top = bounds.y + insets.top
        val bottom = bounds.y + bounds.height - insets.bottom
        val taskbarOnTop = insets.top > 0 && anchorY < bounds.y + bounds.height / 2
        fromBottomFlow.value = !taskbarOnTop
        val x = (anchorX - width / 2).coerceIn(left + SIDE_GAP, (right - width - SIDE_GAP).coerceAtLeast(left + SIDE_GAP))
        // The window's edge sits exactly on the taskbar edge; the card floats EDGE_GAP clear of it.
        val y = if (taskbarOnTop) top else minOf(bottom, anchorY) - height
        return Point(x, y)
    }
}


private val TrayAccent = Color(0xFFFA586A)
private val TrayAccentHover = Color(0xFFFF6E7E)
private val TrayDanger = Color(0xFFFF6961)

/** 1:1 port of BitChord-PC's `tray.html` card (268 px wide, 16 px radius, 1 px hairline). */
@Composable
private fun TrayPopupCard(
    state: DesktopTrayPopup.State,
    actions: DesktopTrayPopup.Actions,
    onDismiss: () -> Unit,
) {
    val cardShape = RoundedCornerShape(16.dp)
    val open by DesktopTrayPopup.openFlow.collectAsState()
    val fromBottom by DesktopTrayPopup.fromBottomFlow.collectAsState()
    val progress = remember { Animatable(0f) }
    LaunchedEffect(open) {
        if (open) {
            progress.animateTo(1f, tween(300, easing = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)))
        } else {
            progress.snapTo(0f)
        }
    }
    val travel = with(androidx.compose.ui.platform.LocalDensity.current) { 28.dp.toPx() }
    Box(
        Modifier
            .fillMaxSize()
            .padding(
                top = if (fromBottom) 0.dp else DesktopTrayPopup.EDGE_GAP.dp,
                bottom = if (fromBottom) DesktopTrayPopup.EDGE_GAP.dp else 0.dp,
            ),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val p = progress.value
                    alpha = (p * 1.8f).coerceIn(0f, 1f)
                    translationY = (1f - p) * travel * (if (fromBottom) 1f else -1f)
                    val s = 0.97f + 0.03f * p
                    scaleX = s
                    scaleY = s
                    transformOrigin = TransformOrigin(0.5f, if (fromBottom) 1f else 0f)
                }
                .clip(cardShape)
                .background(Color(0xFF18181C))
                .border(
                    1.dp,
                    Brush.verticalGradient(
                        0f to Color.White.copy(alpha = 0.22f),
                        0.12f to Color.White.copy(alpha = 0.14f),
                        1f to Color.White.copy(alpha = 0.14f),
                    ),
                    cardShape,
                ),
        ) {
            // Artwork glow: confined to the top 112 dp, masked to fade out, never a white wash.
            if (!state.artworkUrl.isNullOrBlank()) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(112.dp)
                        .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                        .drawWithContent {
                            drawContent()
                            drawRect(
                                Brush.verticalGradient(
                                    0f to Color.Black.copy(alpha = 0.85f),
                                    1f to Color.Transparent,
                                ),
                                blendMode = BlendMode.DstIn,
                            )
                        },
                ) {
                    DesktopArtwork(
                        url = state.artworkUrl,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = 1.25f
                                scaleY = 1.25f
                                alpha = 0.42f
                                colorFilter = ColorFilter.colorMatrix(
                                    ColorMatrix().apply {
                                        setToSaturation(1.75f)
                                        timesAssign(ColorMatrix().apply { setToScale(0.75f, 0.75f, 0.75f, 1f) })
                                    },
                                )
                            }
                            .blur(26.dp),
                        px = DesktopTrayPopup.TRAY_ART_PX,
                    )
                }
            }
            // The surface only ever darkens towards the bottom.
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Transparent,
                            0.45f to Color.Transparent,
                            1f to Color.Black.copy(alpha = 0.10f),
                        ),
                    ),
            )

            Column(Modifier.fillMaxWidth()) {
                // Header: 12 / 12 / 8 padding, 42 art, 10 gap
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val artShape = RoundedCornerShape(8.dp)
                    Box(
                        Modifier
                            .size(42.dp)
                            .clip(artShape)
                            .background(Color.White.copy(alpha = 0.08f))
                            .border(0.5.dp, Color.White.copy(alpha = 0.18f), artShape)
                            .clickable(enabled = state.hasTrack) {
                                onDismiss()
                                actions.onOpenPlayer()
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (!state.artworkUrl.isNullOrBlank()) {
                            DesktopArtwork(state.artworkUrl, Modifier.fillMaxSize(), px = DesktopTrayPopup.TRAY_ART_PX)
                        } else {
                            BitChordLogoMark(width = 18.dp, tint = Color.White.copy(alpha = 0.55f))
                        }
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = state.title ?: "BitChord",
                            color = Color.White.copy(alpha = 0.94f),
                            fontSize = 13.5.sp,
                            lineHeight = 18.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = (-0.135).sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.clickable(enabled = state.hasTrack) {
                                onDismiss()
                                actions.onOpenPlayer()
                            },
                        )
                        Text(
                            text = state.artist ?: "Nothing playing",
                            color = Color.White.copy(alpha = 0.62f),
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 1.dp),
                        )
                    }
                    if (state.hasTrack) {
                        Spacer(Modifier.width(10.dp))
                        TrayEqBars(playing = state.playing)
                    }
                }

                // Transport: 4 / 14 / 10 padding, 30 dp buttons, 36 dp play
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TrayTransportIconButton(AppleIcons.Shuffle, "Shuffle", state.shuffle, state.hasTrack, actions.onToggleShuffle)
                    TrayTransportIconButton(AppleIcons.Backward, "Previous", false, state.hasTrack, actions.onPrevious)
                    TrayPlayButton(state.playing, state.hasTrack, actions.onPlayPause)
                    TrayTransportIconButton(AppleIcons.Forward, "Next", false, state.hasNext, actions.onNext)
                    TrayTransportIconButton(
                        if (state.repeat == DesktopRepeatMode.ONE) AppleIcons.RepeatOne else AppleIcons.Repeat,
                        "Repeat",
                        state.repeat != DesktopRepeatMode.OFF,
                        state.hasTrack,
                        actions.onCycleRepeat,
                    )
                }

                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp)
                        .height(1.dp)
                        .background(Color.White.copy(alpha = 0.09f)),
                )

                // Menu: 5 / 6 / 6 padding, 1 dp gaps
                Column(
                    Modifier.fillMaxWidth().padding(start = 6.dp, end = 6.dp, top = 5.dp, bottom = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(1.dp),
                ) {
                    TrayMenuRow(
                        icon = if (state.liked) AppleIcons.StarFilled else AppleIcons.Star,
                        label = if (state.liked) "Unlike" else "Like",
                        enabled = state.hasTrack,
                        accentIcon = state.liked,
                        glow = state.liked,
                        onClick = actions.onToggleLike,
                    )
                    TrayMenuRow(
                        icon = LucideIcons.TrayPlaylistAdd,
                        label = DesktopStrings["add_to_playlist", "Add to Playlist"],
                        enabled = state.hasTrack,
                        trailingChevron = true,
                        onClick = {
                            onDismiss()
                            actions.onAddToPlaylist()
                        },
                    )
                    TrayMenuRow(
                        icon = LucideIcons.TrayRadio,
                        label = DesktopStrings["start_radio", "Start Radio"],
                        enabled = state.hasTrack,
                        onClick = {
                            onDismiss()
                            actions.onStartRadio()
                        },
                    )
                    TrayMenuRow(
                        icon = if (state.muted) LucideIcons.TrayMuted else LucideIcons.TrayVolume,
                        label = if (state.muted) "Unmute" else "Mute",
                        badge = if (state.muted) "Muted" else null,
                        badgeAccent = state.muted,
                        onClick = actions.onToggleMute,
                    )
                    if (state.windowVisible) {
                        TrayMenuRow(
                            icon = LucideIcons.TrayMinimize,
                            label = DesktopStrings["minimize_to_tray", "Minimize to Tray"],
                            onClick = {
                                onDismiss()
                                actions.onMinimizeToTray()
                            },
                        )
                    } else {
                        TrayMenuRow(
                            icon = LucideIcons.TrayOpen,
                            label = DesktopStrings["widget_open_bitchord", "Open BitChord"],
                            onClick = {
                                onDismiss()
                                actions.onOpenPlayer()
                            },
                        )
                    }
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 4.dp)
                            .height(1.dp)
                            .background(Color.White.copy(alpha = 0.09f)),
                    )
                    TrayMenuRow(
                        icon = LucideIcons.TrayPower,
                        label = DesktopStrings["d_quit_bitchord", "Quit BitChord"],
                        danger = true,
                        onClick = {
                            onDismiss()
                            actions.onQuit()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun TrayEqBars(playing: Boolean) {
    val transition = rememberInfiniteTransition(label = "trayEq")
    val b1 by transition.animateFloat(
        0.38f, 1f, infiniteRepeatable(tween(520, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "b1",
    )
    val b2 by transition.animateFloat(
        0.78f, 0.28f, infiniteRepeatable(tween(650, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "b2",
    )
    val b3 by transition.animateFloat(
        0.52f, 0.95f, infiniteRepeatable(tween(780, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "b3",
    )
    val heights = if (playing) listOf(b1, b2, b3) else listOf(0.38f, 0.74f, 0.50f)
    Row(
        Modifier.height(14.dp).padding(end = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        heights.forEach { frac ->
            Box(
                Modifier
                    .width(3.dp)
                    .fillMaxHeight(frac)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = if (playing) 0.92f else 0.42f * 0.92f)),
            )
        }
    }
}

@Composable
private fun TrayTransportIconButton(
    icon: ImageVector,
    contentDescription: String,
    active: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val hot = hovered && enabled
    val bg = when {
        active && hot -> TrayAccent.copy(alpha = 0.22f)
        active -> TrayAccent.copy(alpha = 0.14f)
        hot -> Color.White.copy(alpha = 0.10f)
        else -> Color.Transparent
    }
    val tint = when {
        active && hot -> TrayAccentHover
        active -> TrayAccent
        hot -> Color.White.copy(alpha = 0.96f)
        else -> Color.White.copy(alpha = 0.72f)
    }
    Box(
        Modifier
            .size(30.dp)
            .alpha(if (enabled) 1f else 0.32f)
            .clip(CircleShape)
            .background(bg)
            .hoverable(interaction)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription, tint = tint, modifier = Modifier.size(24.dp))
    }
}

@Composable
private fun TrayPlayButton(
    playing: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    Box(
        Modifier
            .size(36.dp)
            .alpha(if (enabled) 1f else 0.35f)
            .clip(CircleShape)
            .background(if (hovered && enabled) Color.White.copy(alpha = 0.10f) else Color.Transparent)
            .hoverable(interaction)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        ApplePlayPauseMorphIcon(
            playing = playing,
            size = 28.dp,
            tint = Color.White.copy(alpha = if (hovered && enabled) 1f else 0.94f),
        )
    }
}

@Composable
private fun TrayMenuRow(
    icon: ImageVector,
    label: String,
    badge: String? = null,
    badgeAccent: Boolean = false,
    trailingChevron: Boolean = false,
    enabled: Boolean = true,
    accentIcon: Boolean = false,
    glow: Boolean = false,
    danger: Boolean = false,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val pressed by interaction.collectIsPressedAsState()
    val hot = hovered && enabled
    val bg = when {
        danger && hot -> Color(0x29FF453A)
        hot && pressed -> Color.White.copy(alpha = 0.14f)
        hot -> Color.White.copy(alpha = 0.10f)
        else -> Color.Transparent
    }
    val textColor = when {
        danger && hot -> TrayDanger
        hot -> Color.White
        else -> Color.White.copy(alpha = 0.90f)
    }
    val iconColor = when {
        danger && hot -> TrayDanger
        accentIcon && hot -> TrayAccentHover
        accentIcon -> TrayAccent
        hot -> Color.White.copy(alpha = 0.96f)
        else -> Color.White.copy(alpha = 0.72f)
    }
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 32.dp)
            .alpha(if (enabled) 1f else 0.35f)
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .hoverable(interaction)
            .clickable(interactionSource = interaction, indication = null, enabled = enabled, onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = iconColor,
            modifier = Modifier.size(15.dp).let {
                if (glow) it.drawBehind {
                    drawCircle(TrayAccent.copy(alpha = 0.28f), radius = size.minDimension * 0.62f)
                } else it
            },
        )
        Spacer(Modifier.width(9.dp))
        Text(
            label,
            color = textColor,
            fontSize = 13.sp,
            lineHeight = 18.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (badge != null) {
            Text(
                badge,
                color = if (badgeAccent) TrayAccent else Color.White.copy(alpha = 0.50f),
                fontSize = 11.sp,
                lineHeight = 14.sp,
                fontWeight = FontWeight.SemiBold,
            )
        } else if (trailingChevron) {
            Icon(
                LucideIcons.TrayChevronRight,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.42f),
                modifier = Modifier.size(14.dp),
            )
        }
    }
}

