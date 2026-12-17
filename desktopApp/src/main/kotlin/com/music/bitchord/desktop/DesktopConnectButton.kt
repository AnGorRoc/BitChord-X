package com.music.bitchord.desktop

import com.music.bitchord.ui.theme.Ink
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.music.bitchord.ui.player.ConnectPopover
import com.music.bitchord.ui.player.PartyAction
import com.music.bitchord.ui.player.PlayerPlatform

/**
 * Connect, from the top bar: the person's other devices and the party, one click from any page.
 *
 * On a phone Connect rises from the player because the player is where the sound is. A computer has
 * room to keep it in the bar permanently and to say, right there, where the sound is going: lit with
 * the device's name while another device is the speaker, lit with the people count in a party, plain
 * otherwise. The panel hangs under the button and closes on a click anywhere else.
 */
@Composable
internal fun DesktopConnectButton(modifier: Modifier = Modifier) {
    val host = PlayerPlatform.host
    val account by host.devices.collectAsState()
    val party by host.party.collectAsState()
    var open by remember { mutableStateOf(false) }
    var lastOutsideDismissMs by remember { mutableStateOf(0L) }

    val remote = account.controlled?.name
    val partyElsewhere = party.inParty && !party.ownsPlayer
    val lit = remote != null || party.inParty
    val label = when {
        remote != null -> remote
        party.inParty -> DesktopStrings.format("d_connect_party_people", party.members.size, fallback = "${party.members.size} in party")
        else -> null
    }
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val tint = when {
        lit -> DesktopKeyColor
        open || hovered -> Ink
        else -> Ink.copy(alpha = 0.65f)
    }

    Box(modifier) {
        Row(
            Modifier
                .height(28.dp)
                .clip(RoundedCornerShape(if (label != null) 50 else 22))
                .background(
                    when {
                        lit -> DesktopKeyColor.copy(alpha = 0.14f)
                        open -> Ink.copy(alpha = 0.10f)
                        else -> Color.Transparent
                    },
                )
                .focusProperties { canFocus = false }
                .clickable(
                    interactionSource = interaction,
                    indication = null,
                ) {
                    if (open) {
                        open = false
                    } else if (System.currentTimeMillis() - lastOutsideDismissMs > 200L) {
                        open = true
                    }
                }
                .padding(horizontal = if (label != null) 9.dp else 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(
                Icons.Rounded.Devices,
                DesktopStrings["d_connect", "Connect"],
                tint = tint,
                modifier = Modifier.size(18.dp),
            )
            if (label != null) {
                Text(
                    label,
                    color = tint,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 110.dp),
                )
            }
        }
        if (open) {
            val positionProvider = remember { UnderAnchor(gap = 16.dp) }
            var entered by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) { entered = true }
            val scale by animateFloatAsState(
                targetValue = if (entered) 1f else 0.84f,
                animationSpec = spring(dampingRatio = 0.78f, stiffness = 440f),
                label = "connectScale",
            )
            val alpha by animateFloatAsState(
                targetValue = if (entered) 1f else 0f,
                animationSpec = tween(150),
                label = "connectAlpha",
            )
            Popup(
                popupPositionProvider = positionProvider,
                onDismissRequest = { open = false },
                properties = PopupProperties(focusable = false),
            ) {
                PopupOutsideClickDismiss {
                    lastOutsideDismissMs = System.currentTimeMillis()
                    open = false
                }
                Box(
                    Modifier
                        .trackPopupInsidePress()
                        .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        this.alpha = alpha
                        transformOrigin = positionProvider.origin
                    },
                ) {
                    ConnectPopover(
                        onOpenParty = { open = false; DesktopPlayerHost.openListenTogether() },
                        onStartParty = {
                            open = false
                            DesktopPlayerHost.requestPartyAction(PartyAction.START)
                            DesktopPlayerHost.openListenTogether()
                        },
                        onJoinParty = {
                            open = false
                            DesktopPlayerHost.requestPartyAction(PartyAction.JOIN)
                            DesktopPlayerHost.openListenTogether()
                        },
                    )
                }
            }
        }
    }
}

/** Under the button, right edges aligned, kept inside the window. */
private class UnderAnchor(private val gap: Dp) : PopupPositionProvider {
    var origin by mutableStateOf(TransformOrigin(1f, 0f))

    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        val g = FLOATING_PANEL_GAP_PX
        val x = (anchorBounds.right - popupContentSize.width).coerceIn(8, (windowSize.width - popupContentSize.width - 8).coerceAtLeast(8))
        // Below the button when it fits (the bar at the top), above it otherwise (the bar at the bottom).
        val below = anchorBounds.bottom + g
        val placeAbove = below + popupContentSize.height + 8 > windowSize.height
        val y = if (!placeAbove) {
            below
        } else {
            // Keep a generous 28px clearance above the MiniPlayer pill.
            (anchorBounds.top - BAR_OVERHANG_PX - 28 - popupContentSize.height).coerceAtLeast(8)
        }
        val originX = ((anchorBounds.center.x - x).toFloat() / popupContentSize.width.coerceAtLeast(1)).coerceIn(0f, 1f)
        val originY = if (placeAbove) 1f else 0f
        origin = TransformOrigin(originX, originY)
        return IntOffset(x, y)
    }
}


/** How far the player bar extends above the Connect button inside it, in pixels. */
private const val BAR_OVERHANG_PX = 14
