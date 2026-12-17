package com.music.bitchord.desktop

import com.music.bitchord.ui.theme.Ink
import com.music.bitchord.ui.theme.LocalDesktopDark
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.unit.dp

/** What the overlay glass side panel is showing (`SidePanel.tsx`). */
internal enum class DesktopSidePanel { LYRICS, QUEUE }

private val SidePanelEasing = CubicBezierEasing(0.32f, 0.72f, 0f, 1f)

/**
 * BitChord-PC's overlay right-hand glass panel (`SidePanel.tsx`): `300dp` wide, overlaying the right
 * edge of the page with `glass-material shadow-glass` and a `0.5dp` inner left hairline.
 */
@Composable
internal fun DesktopSidePanelColumn(
    panel: DesktopSidePanel?,
    onClose: () -> Unit,
    content: @Composable (DesktopSidePanel) -> Unit,
) {
    var shown by remember { mutableStateOf(panel) }
    if (panel != null) shown = panel
    AnimatedVisibility(
        visible = panel != null,
        enter = slideInHorizontally(tween(SLIDE_MS, easing = SidePanelEasing)) { it } +
            fadeIn(tween(180)),
        exit = slideOutHorizontally(tween(SLIDE_MS, easing = SidePanelEasing)) { it } +
            fadeOut(tween(160)),
    ) {
        Box(
            Modifier
                .width(SIDE_PANEL_WIDTH)
                .fillMaxHeight()
                .shadow(24.dp)
                .desktopChromeGlass(),
        ) {
            val hasWindowControls = DesktopPlatform.drawsOwnWindowFrame && !DesktopPlatform.isMac
            val topClearance = if (hasWindowControls) 52.dp else 23.dp
            Crossfade(
                targetState = shown ?: return@Box,
                animationSpec = tween(CROSSFADE_MS),
                label = "sidePanel",
            ) { which ->
                Box(
                    Modifier
                        .fillMaxSize()
                        .padding(
                            start = if (which == DesktopSidePanel.LYRICS) 18.dp else 0.dp,
                            end = if (which == DesktopSidePanel.LYRICS) 18.dp else 0.dp,
                            top = topClearance,
                        ),
                ) {
                    content(which)
                }
            }
            Box(
                Modifier
                    .align(Alignment.CenterStart)
                    .width(0.5.dp)
                    .fillMaxHeight()
                    .background(Ink.copy(alpha = if (LocalDesktopDark.current) 0.18f else 0.08f)),
            )
        }
    }
}

internal val SIDE_PANEL_WIDTH = 300.dp
private const val SLIDE_MS = 280
private const val CROSSFADE_MS = 180
