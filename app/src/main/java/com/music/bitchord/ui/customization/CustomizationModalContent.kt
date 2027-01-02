package com.music.bitchord.ui.customization

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Brightness4
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.R
import com.music.bitchord.data.settings.AppFont
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.data.settings.BarGlassStyle
import com.music.bitchord.data.settings.CanvasStyleMode
import com.music.bitchord.data.settings.PlayerTheme
import com.music.bitchord.data.settings.ThemeMode
import com.music.bitchord.ui.components.IosSwitch
import com.music.bitchord.ui.components.PillSegmentedControl
import com.music.bitchord.ui.components.isGlassSupported
import com.music.bitchord.ui.easteregg.ViceEasterEgg
import com.music.bitchord.ui.icons.SfIcons
import com.music.bitchord.ui.player.fullBleedArtworkAvailable
import com.music.bitchord.ui.screens.AppIconPicker
import com.music.bitchord.ui.screens.ThemeSwatch
import com.music.bitchord.ui.screens.displayName
import com.music.bitchord.ui.screens.localizedLabel
import com.music.bitchord.ui.theme.ColorTheme
import com.music.bitchord.ui.theme.ColorThemes
import com.music.bitchord.ui.theme.LocalActiveColorTheme
import com.music.bitchord.ui.theme.activeColorTheme
import com.music.bitchord.ui.theme.cardSurface
import com.music.bitchord.ui.theme.contentOn

@Composable
internal fun CustomizationSectionContent(
    controller: CustomizationController,
    windowWidth: Dp,
    onOpenThemeEditor: (themeId: String, asCopy: Boolean) -> Unit,
    onOpenSpotifyCanvasAuth: () -> Unit,
    onEditSignatureApi: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scrollState = rememberScrollState()
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(scrollState)
            .animateContentSize()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        when (controller.activeSection) {
            CustomizationSection.THEME -> ThemeCustomizationTab(
                controller = controller,
                onOpenThemeEditor = onOpenThemeEditor,
            )
            CustomizationSection.HOME_DETAIL -> HomeAndDetailCustomizationTab(
                controller = controller,
                onEditSignatureApi = onEditSignatureApi,
            )
            CustomizationSection.BARS_MINI -> BarsAndMiniCustomizationTab(
                controller = controller,
            )
            CustomizationSection.PLAYER -> PlayerCustomizationTab(
                controller = controller,
                windowWidth = windowWidth,
                onOpenSpotifyCanvasAuth = onOpenSpotifyCanvasAuth,
            )
            CustomizationSection.LYRICS_QUEUE -> LyricsAndQueueCustomizationTab(
                controller = controller,
            )
            CustomizationSection.EFFECTS -> EffectsCustomizationTab(
                controller = controller,
            )
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun ThemeCustomizationTab(
    controller: CustomizationController,
    onOpenThemeEditor: (themeId: String, asCopy: Boolean) -> Unit,
) {
    val context = LocalContext.current
    val themeMode by AppSettings.themeMode.collectAsStateWithLifecycle()
    val colorThemeId by AppSettings.colorThemeId.collectAsStateWithLifecycle()
    val customThemes by AppSettings.customColorThemes.collectAsStateWithLifecycle()
    val viceOn by AppSettings.viceTheme.collectAsStateWithLifecycle()
    val viceUnlocked by AppSettings.viceUnlocked.collectAsStateWithLifecycle()
    val tintWithPlaying by AppSettings.tintWithNowPlaying.collectAsStateWithLifecycle()
    val appFont by AppSettings.appFont.collectAsStateWithLifecycle()

    val activeTheme = activeColorTheme(viceOn && viceUnlocked, colorThemeId, customThemes)
    val dark = LocalActiveColorTheme.current.dark
    val themeHasGradient = LocalActiveColorTheme.current.palette.gradient != null

    val allThemes: List<ColorTheme> = remember(customThemes, viceUnlocked) {
        (customThemes + ColorThemes.presets + listOfNotNull(ColorThemes.Vice.takeIf { viceUnlocked }))
            .sortedBy { it.group.ordinal }
    }

    CustomizationCard(title = stringResource(R.string.theme)) {
        PillSegmentedControl(
            options = ThemeMode.entries.map { it.localizedLabel() },
            selectedIndex = ThemeMode.entries.indexOf(themeMode),
            onSelect = {
                AppSettings.setThemeMode(ThemeMode.entries[it])
                controller.focusSetting(CustomizationViewportMode.OVERLAY, CustomizationPreviewTarget.HOME)
            },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
        )

        LazyRow(
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(allThemes, key = { it.id }) { theme ->
                val selected = theme.id == activeTheme.id
                LiveThemeChip(
                    theme = theme,
                    dark = dark,
                    selected = selected,
                    onClick = {
                        if (theme.id == ColorThemes.VICE_ID) {
                            ViceEasterEgg.turnOn(context)
                        } else {
                            if (AppSettings.viceTheme.value) ViceEasterEgg.turnOff(context)
                            AppSettings.setColorTheme(theme.id)
                        }
                        controller.focusSetting(CustomizationViewportMode.OVERLAY, CustomizationPreviewTarget.HOME)
                    },
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ActionPillButton(
                icon = Icons.Rounded.Palette,
                label = stringResource(R.string.personalization_open_theme_editor),
                onClick = {
                    onOpenThemeEditor(activeTheme.id, !activeTheme.isCustom)
                },
                modifier = Modifier.weight(1f),
            )
        }
    }

    CustomizationCard {
        CustomizationToggleRow(
            icon = SfIcons.Appearance,
            title = stringResource(R.string.tint_with_now_playing),
            subtitle = stringResource(
                if (themeHasGradient) R.string.tint_overridden_by_gradient
                else R.string.tint_with_now_playing_subtitle,
            ),
            checked = tintWithPlaying && !themeHasGradient,
            enabled = !themeHasGradient,
            onCheckedChange = {
                AppSettings.setTintWithNowPlaying(it)
                controller.focusSetting(CustomizationViewportMode.OVERLAY, CustomizationPreviewTarget.HOME)
            },
        )
        CardDivider()
        CustomizationSegmentedRow(
            icon = SfIcons.Font,
            title = stringResource(R.string.font),
            options = listOf(
                stringResource(R.string.font_default),
                stringResource(R.string.font_legacy),
            ),
            selectedIndex = AppFont.entries.indexOf(appFont),
            onSelect = {
                AppSettings.setAppFont(AppFont.entries[it])
                controller.focusSetting(CustomizationViewportMode.OVERLAY, CustomizationPreviewTarget.HOME)
            },
        )
    }

    CustomizationCard {
        AppIconPicker(stringResource(R.string.app_icon))
    }
}

@Composable
private fun HomeAndDetailCustomizationTab(
    controller: CustomizationController,
    onEditSignatureApi: () -> Unit,
) {
    val hideRecents by AppSettings.hideRecents.collectAsStateWithLifecycle()
    val hideTopPicks by AppSettings.hideTopPicks.collectAsStateWithLifecycle()
    val hideHomeMoods by AppSettings.hideHomeMoods.collectAsStateWithLifecycle()
    val hideHomeVideos by AppSettings.hideHomeVideos.collectAsStateWithLifecycle()
    val squareVideoThumbnails by AppSettings.squareVideoThumbnails.collectAsStateWithLifecycle()
    val fullBleedDetailArtwork by AppSettings.fullBleedDetailArtwork.collectAsStateWithLifecycle()
    val signatureApiEnabled by AppSettings.signatureApiEnabled.collectAsStateWithLifecycle()

    CustomizationCard(title = stringResource(R.string.personalization_home_sections)) {
        CustomizationToggleRow(
            icon = SfIcons.VisibilityOff,
            title = stringResource(R.string.hide_recents),
            checked = hideRecents,
            onCheckedChange = {
                AppSettings.setHideRecents(it)
                controller.focusSetting(CustomizationViewportMode.OVERLAY, CustomizationPreviewTarget.HOME)
            },
        )
        CardDivider()
        CustomizationToggleRow(
            icon = SfIcons.AutoAwesome,
            title = stringResource(R.string.hide_top_picks),
            checked = hideTopPicks,
            onCheckedChange = {
                AppSettings.setHideTopPicks(it)
                controller.focusSetting(CustomizationViewportMode.OVERLAY, CustomizationPreviewTarget.HOME)
            },
        )
        CardDivider()
        CustomizationToggleRow(
            icon = SfIcons.Star,
            title = stringResource(R.string.hide_home_moods),
            checked = hideHomeMoods,
            onCheckedChange = {
                AppSettings.setHideHomeMoods(it)
                controller.focusSetting(CustomizationViewportMode.OVERLAY, CustomizationPreviewTarget.HOME)
            },
        )
        CardDivider()
        CustomizationToggleRow(
            icon = SfIcons.VisibilityOff,
            title = stringResource(R.string.hide_home_videos),
            subtitle = stringResource(R.string.hide_home_videos_subtitle),
            checked = hideHomeVideos,
            onCheckedChange = {
                AppSettings.setHideHomeVideos(it)
                controller.focusSetting(CustomizationViewportMode.OVERLAY, CustomizationPreviewTarget.HOME)
            },
        )
        CardDivider()
        CustomizationToggleRow(
            icon = SfIcons.Apps,
            title = stringResource(R.string.square_video_thumbnails),
            subtitle = stringResource(
                if (hideHomeVideos) R.string.square_video_hidden_by_home_videos
                else R.string.square_video_thumbnails_subtitle,
            ),
            checked = squareVideoThumbnails,
            onCheckedChange = {
                AppSettings.setSquareVideoThumbnails(it)
                controller.focusSetting(CustomizationViewportMode.OVERLAY, CustomizationPreviewTarget.HOME)
            },
        )
        // Live aspect-ratio visual preview so the change is immediately obvious even when no video is in view.
        val thumbPreviewWidth by animateDpAsState(
            targetValue = if (squareVideoThumbnails) 42.dp else 74.dp,
            animationSpec = tween(220),
            label = "squareVideoPreviewWidth",
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 46.dp, end = 14.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(width = thumbPreviewWidth, height = 42.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.22f))
                    .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f), RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = SfIcons.Video,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
            }
            Text(
                text = if (squareVideoThumbnails) "1:1" else "16:9",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    CustomizationCard(title = stringResource(R.string.personalization_detail_pages)) {
        CustomizationToggleRow(
            icon = SfIcons.Fullscreen,
            title = stringResource(R.string.full_screen_detail_cover),
            subtitle = stringResource(R.string.personalization_detail_cover_hint),
            checked = fullBleedDetailArtwork,
            onCheckedChange = {
                AppSettings.setFullBleedDetailArtwork(it)
                controller.focusSetting(CustomizationViewportMode.OVERLAY, CustomizationPreviewTarget.DETAIL)
            },
        )
        CardDivider()
        CustomizationToggleRow(
            icon = SfIcons.Draw,
            title = stringResource(R.string.artist_signatures),
            subtitle = stringResource(R.string.artist_signatures_subtitle),
            checked = signatureApiEnabled,
            onCheckedChange = {
                AppSettings.setSignatureApiEnabled(it)
                controller.focusSetting(CustomizationViewportMode.OVERLAY, CustomizationPreviewTarget.DETAIL)
            },
        )
        AnimatedVisibility(visible = signatureApiEnabled) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            ) {
                ActionPillButton(
                    icon = Icons.Rounded.Tune,
                    label = stringResource(R.string.artist_signatures_url),
                    onClick = onEditSignatureApi,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun BarsAndMiniCustomizationTab(
    controller: CustomizationController,
) {
    val showNavLabels by AppSettings.showNavLabels.collectAsStateWithLifecycle()
    val showExploreTab by AppSettings.showExploreTab.collectAsStateWithLifecycle()
    val collapseBarsOnScroll by AppSettings.collapseBarsOnScroll.collectAsStateWithLifecycle()
    val classicMiniControls by AppSettings.classicMiniPlayerControls.collectAsStateWithLifecycle()
    val smartFade by AppSettings.smartFadeEnabled.collectAsStateWithLifecycle()
    val autoMixArt by AppSettings.autoMixArtwork.collectAsStateWithLifecycle()
    val reduceAnimation by AppSettings.reduceAnimation.collectAsStateWithLifecycle()

    CustomizationCard(title = stringResource(R.string.personalization_tab_bars)) {
        CustomizationToggleRow(
            icon = SfIcons.Font,
            title = stringResource(R.string.show_nav_labels),
            subtitle = stringResource(R.string.show_nav_labels_subtitle),
            checked = showNavLabels,
            onCheckedChange = {
                AppSettings.setShowNavLabels(it)
                controller.focusSetting(CustomizationViewportMode.LIFT, CustomizationPreviewTarget.HOME, 110f)
            },
        )
        CardDivider()
        CustomizationToggleRow(
            icon = SfIcons.Apps,
            title = stringResource(R.string.show_explore_tab),
            subtitle = stringResource(R.string.show_explore_tab_subtitle),
            checked = showExploreTab,
            onCheckedChange = {
                AppSettings.setShowExploreTab(it)
                controller.focusSetting(CustomizationViewportMode.LIFT, CustomizationPreviewTarget.HOME, 110f)
            },
        )
        CardDivider()
        CustomizationToggleRow(
            icon = SfIcons.Animation,
            title = stringResource(R.string.collapse_bars_on_scroll),
            subtitle = stringResource(R.string.collapse_bars_on_scroll_subtitle),
            checked = collapseBarsOnScroll,
            onCheckedChange = {
                AppSettings.setCollapseBarsOnScroll(it)
                if (!it) controller.simulateCompactBars = false
                controller.focusSetting(CustomizationViewportMode.LIFT, CustomizationPreviewTarget.HOME, 172f)
            },
        )
        AnimatedVisibility(visible = collapseBarsOnScroll) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            ) {
                ActionPillButton(
                    icon = SfIcons.Animation,
                    label = stringResource(
                        if (controller.simulateCompactBars) R.string.personalization_preview_expanded_bar
                        else R.string.personalization_preview_compact_bar,
                    ),
                    onClick = {
                        controller.simulateCompactBars = !controller.simulateCompactBars
                        controller.focusSetting(CustomizationViewportMode.LIFT, CustomizationPreviewTarget.HOME, 172f)
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }

    CustomizationCard(title = stringResource(R.string.player_controls_mini_player)) {
        CustomizationSegmentedRow(
            icon = SfIcons.Animation,
            title = stringResource(R.string.player_controls_animation_header),
            subtitle = if (reduceAnimation) stringResource(R.string.controls_animation_reduced_note) else null,
            options = listOf(
                stringResource(R.string.player_controls_classic),
                stringResource(R.string.player_controls_new),
            ),
            selectedIndex = if (classicMiniControls) 0 else 1,
            onSelect = {
                AppSettings.setClassicMiniPlayerControls(it == 0)
                controller.triggerMiniPlayerDemo()
                controller.focusSetting(CustomizationViewportMode.LIFT, CustomizationPreviewTarget.HOME, 172f)
            },
        )
        if (smartFade) {
            CardDivider()
            CustomizationToggleRow(
                icon = SfIcons.AutoAwesome,
                title = stringResource(R.string.automix_mini_art_transition),
                subtitle = stringResource(R.string.automix_mini_art_transition_subtitle),
                checked = autoMixArt.miniPlayerTransition,
                onCheckedChange = {
                    AppSettings.setAutoMixMiniPlayerTransition(it)
                    controller.focusSetting(CustomizationViewportMode.LIFT, CustomizationPreviewTarget.HOME, 172f)
                },
            )
        }
    }
}

@Composable
private fun PlayerCustomizationTab(
    controller: CustomizationController,
    windowWidth: Dp,
    onOpenSpotifyCanvasAuth: () -> Unit,
) {
    val playerTheme by AppSettings.playerTheme.collectAsStateWithLifecycle()
    val fullBleedArtwork by AppSettings.fullBleedArtwork.collectAsStateWithLifecycle()
    val animatedCanvas by AppSettings.animatedCanvas.collectAsStateWithLifecycle()
    val disableSpotifyCanvas by AppSettings.disableSpotifyCanvas.collectAsStateWithLifecycle()
    val prioritizeSpotifyCanvas by AppSettings.prioritizeSpotifyCanvas.collectAsStateWithLifecycle()
    val spotifyCanvasAutoHide by AppSettings.spotifyCanvasAutoHide.collectAsStateWithLifecycle()
    val canvasMode = AppSettings.resolveCanvasStyleMode(animatedCanvas, disableSpotifyCanvas, prioritizeSpotifyCanvas)
    val spotifyActive = canvasMode == CanvasStyleMode.APPLE_FIRST || canvasMode == CanvasStyleMode.SPOTIFY_FIRST
    val hideStatusBar by AppSettings.hideStatusBarInPlayer.collectAsStateWithLifecycle()
    val modernPlayerStyle by AppSettings.modernPlayerStyle.collectAsStateWithLifecycle()
    val classicControls by AppSettings.classicPlayerControls.collectAsStateWithLifecycle()
    val spotifyControls by AppSettings.spotifyPlayerControls.collectAsStateWithLifecycle()
    val hideSongStatus by AppSettings.hideSongStatus.collectAsStateWithLifecycle()
    val showTotalDuration by AppSettings.showTotalDuration.collectAsStateWithLifecycle()
    val showBestPart by AppSettings.showBestPart.collectAsStateWithLifecycle()
    val hideVolumeBar by AppSettings.hideVolumeBar.collectAsStateWithLifecycle()
    val showPartyButton by AppSettings.showListenTogetherButton.collectAsStateWithLifecycle()
    val showNerdStats by AppSettings.showNerdStats.collectAsStateWithLifecycle()
    val syncedLyrics by AppSettings.syncedLyrics.collectAsStateWithLifecycle()
    val lyricAboveScrubber by AppSettings.lyricAboveScrubber.collectAsStateWithLifecycle()
    val reduceDynamicBlur by AppSettings.reduceDynamicBlur.collectAsStateWithLifecycle()
    val reduceAnimation by AppSettings.reduceAnimation.collectAsStateWithLifecycle()
    val smartFade by AppSettings.smartFadeEnabled.collectAsStateWithLifecycle()
    val autoMixArt by AppSettings.autoMixArtwork.collectAsStateWithLifecycle()

    // Upper / background section -> OVERLAY
    CustomizationCard(title = stringResource(R.string.personalization_player_backdrop_cover)) {
        CustomizationSegmentedRow(
            icon = SfIcons.Gradient,
            title = stringResource(R.string.player_theme),
            subtitle = if (playerTheme == PlayerTheme.SIMPLE && reduceDynamicBlur) {
                stringResource(R.string.simple_theme_blur_reduced_note)
            } else {
                null
            },
            options = PlayerTheme.entries.map { it.localizedLabel() },
            selectedIndex = PlayerTheme.entries.indexOf(playerTheme),
            onSelect = {
                AppSettings.setPlayerTheme(PlayerTheme.entries[it])
                controller.focusSetting(CustomizationViewportMode.OVERLAY, CustomizationPreviewTarget.PLAYER_MAIN)
            },
        )
        if (fullBleedArtworkAvailable(windowWidth)) {
            CardDivider()
            CustomizationToggleRow(
                icon = SfIcons.Fullscreen,
                title = stringResource(R.string.full_screen_cover_art),
                subtitle = stringResource(R.string.full_screen_cover_art_subtitle),
                checked = fullBleedArtwork,
                onCheckedChange = {
                    AppSettings.setFullBleedArtwork(it)
                    controller.focusSetting(CustomizationViewportMode.OVERLAY, CustomizationPreviewTarget.PLAYER_MAIN)
                },
            )
        }
        CardDivider()
        CustomizationSegmentedRow(
            icon = SfIcons.Animation,
            title = stringResource(R.string.animated_cover_art),
            options = listOf(
                stringResource(R.string.off),
                stringResource(R.string.canvas_mode_apple_only),
                stringResource(R.string.canvas_mode_apple_first),
                stringResource(R.string.canvas_mode_spotify_first),
            ),
            selectedIndex = CanvasStyleMode.entries.indexOf(canvasMode),
            onSelect = {
                AppSettings.setCanvasStyleMode(CanvasStyleMode.entries[it])
                controller.focusSetting(CustomizationViewportMode.OVERLAY, CustomizationPreviewTarget.PLAYER_MAIN)
            },
        )
        AnimatedVisibility(visible = spotifyActive) {
            Column {
                CustomizationToggleRow(
                    icon = SfIcons.Clock,
                    title = stringResource(R.string.spotify_canvas_auto_hide),
                    subtitle = stringResource(R.string.spotify_canvas_auto_hide_subtitle),
                    checked = spotifyCanvasAutoHide,
                    onCheckedChange = {
                        AppSettings.setSpotifyCanvasAutoHide(it)
                        controller.focusSetting(CustomizationViewportMode.LIFT, CustomizationPreviewTarget.PLAYER_MAIN, 220f)
                    },
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    ActionPillButton(
                        icon = Icons.Rounded.Tune,
                        label = stringResource(R.string.integrate_spotify_canvas),
                        onClick = onOpenSpotifyCanvasAuth,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
        if (smartFade) {
            CardDivider()
            CustomizationToggleRow(
                icon = SfIcons.AutoAwesome,
                title = stringResource(R.string.automix_art_transition),
                subtitle = stringResource(R.string.automix_art_transition_subtitle),
                checked = autoMixArt.artTransition,
                onCheckedChange = {
                    AppSettings.setAutoMixArtTransition(it)
                    controller.focusSetting(CustomizationViewportMode.OVERLAY, CustomizationPreviewTarget.PLAYER_MAIN)
                },
            )
        }
        CardDivider()
        CustomizationToggleRow(
            icon = SfIcons.WebAssetOff,
            title = stringResource(R.string.hide_status_bar_in_player),
            subtitle = stringResource(R.string.hide_status_bar_in_player_subtitle),
            checked = hideStatusBar,
            onCheckedChange = {
                AppSettings.setHideStatusBarInPlayer(it)
                controller.focusSetting(CustomizationViewportMode.OVERLAY, CustomizationPreviewTarget.PLAYER_MAIN)
            },
        )
    }

    // Lower section -> LIFT (pushes app viewport up with inverted corners)
    CustomizationCard(title = stringResource(R.string.personalization_player_controls_bottom)) {
        CustomizationSegmentedRow(
            icon = SfIcons.Appearance,
            title = stringResource(R.string.player_layout_style),
            options = listOf(
                stringResource(R.string.player_layout_style_modern),
                stringResource(R.string.player_layout_style_original),
            ),
            selectedIndex = if (modernPlayerStyle) 0 else 1,
            onSelect = {
                AppSettings.setModernPlayerStyle(it == 0)
                controller.focusSetting(CustomizationViewportMode.LIFT, CustomizationPreviewTarget.PLAYER_MAIN, 220f)
            },
        )
        CardDivider()
        CustomizationSegmentedRow(
            icon = SfIcons.Animation,
            title = stringResource(R.string.player_controls_animation_header),
            subtitle = if (reduceAnimation) stringResource(R.string.controls_animation_reduced_note) else null,
            options = listOf(
                stringResource(R.string.player_controls_classic),
                stringResource(R.string.player_controls_new),
            ),
            selectedIndex = if (classicControls) 0 else 1,
            onSelect = {
                AppSettings.setClassicPlayerControls(it == 0)
                controller.triggerPlayerControlsDemo()
                controller.focusSetting(CustomizationViewportMode.LIFT, CustomizationPreviewTarget.PLAYER_MAIN, 260f)
            },
        )
        CardDivider()
        CustomizationSegmentedRow(
            icon = SfIcons.PlayCircle,
            title = stringResource(R.string.player_controls_style_header),
            options = listOf(
                stringResource(R.string.player_controls_layout_standard),
                stringResource(R.string.player_controls_layout_spotify),
            ),
            selectedIndex = if (spotifyControls) 1 else 0,
            onSelect = {
                AppSettings.setSpotifyPlayerControls(it == 1)
                controller.triggerPlayerControlsDemo()
                controller.focusSetting(CustomizationViewportMode.LIFT, CustomizationPreviewTarget.PLAYER_MAIN, 260f)
            },
        )
        CardDivider()
        CustomizationToggleRow(
            icon = SfIcons.VisibilityOff,
            title = stringResource(R.string.hide_song_status),
            subtitle = stringResource(R.string.hide_song_status_subtitle),
            checked = hideSongStatus,
            onCheckedChange = {
                AppSettings.setHideSongStatus(it)
                val mode = if (modernPlayerStyle) CustomizationViewportMode.LIFT else CustomizationViewportMode.OVERLAY
                controller.focusSetting(mode, CustomizationPreviewTarget.PLAYER_MAIN, 140f)
            },
        )
        CardDivider()
        CustomizationToggleRow(
            icon = SfIcons.Clock,
            title = stringResource(R.string.show_total_duration),
            subtitle = stringResource(R.string.show_total_duration_subtitle),
            checked = showTotalDuration,
            onCheckedChange = {
                AppSettings.setShowTotalDuration(it)
                controller.focusSetting(CustomizationViewportMode.LIFT, CustomizationPreviewTarget.PLAYER_MAIN, 300f)
            },
        )
        CardDivider()
        CustomizationToggleRow(
            icon = SfIcons.MusicNote,
            title = stringResource(R.string.show_best_part),
            subtitle = stringResource(R.string.show_best_part_subtitle),
            checked = showBestPart,
            onCheckedChange = {
                AppSettings.setShowBestPart(it)
                controller.focusSetting(CustomizationViewportMode.LIFT, CustomizationPreviewTarget.PLAYER_MAIN, 300f)
            },
        )
        if (syncedLyrics) {
            CardDivider()
            CustomizationToggleRow(
                icon = SfIcons.Draw,
                title = stringResource(R.string.lyric_above_scrubber),
                subtitle = stringResource(R.string.lyric_above_scrubber_subtitle),
                checked = lyricAboveScrubber,
                onCheckedChange = {
                    AppSettings.setLyricAboveScrubber(it)
                    controller.focusSetting(CustomizationViewportMode.LIFT, CustomizationPreviewTarget.PLAYER_MAIN, 320f)
                },
            )
        }
        CardDivider()
        CustomizationToggleRow(
            icon = SfIcons.VolumeOff,
            title = stringResource(R.string.hide_volume_bar),
            subtitle = stringResource(R.string.hide_volume_bar_subtitle),
            checked = hideVolumeBar,
            onCheckedChange = {
                AppSettings.setHideVolumeBar(it)
                controller.focusSetting(CustomizationViewportMode.LIFT, CustomizationPreviewTarget.PLAYER_MAIN, 200f)
            },
        )
        CardDivider()
        CustomizationToggleRow(
            icon = SfIcons.Groups,
            title = stringResource(R.string.show_listen_together_button),
            subtitle = stringResource(
                if (modernPlayerStyle) R.string.connect_button_modern_subtitle
                else R.string.show_listen_together_button_subtitle,
            ),
            checked = showPartyButton,
            onCheckedChange = {
                AppSettings.setShowListenTogetherButton(it)
                controller.focusSetting(CustomizationViewportMode.LIFT, CustomizationPreviewTarget.PLAYER_MAIN, 140f)
            },
        )
        CardDivider()
        CustomizationToggleRow(
            icon = SfIcons.BarChart,
            title = stringResource(R.string.show_nerd_stats),
            subtitle = stringResource(R.string.show_nerd_stats_subtitle),
            checked = showNerdStats,
            onCheckedChange = {
                AppSettings.setShowNerdStats(it)
                controller.focusSetting(CustomizationViewportMode.OVERLAY, CustomizationPreviewTarget.PLAYER_MAIN)
            },
        )
    }
}

@Composable
private fun LyricsAndQueueCustomizationTab(
    controller: CustomizationController,
) {
    val syncedLyrics by AppSettings.syncedLyrics.collectAsStateWithLifecycle()
    val lyricsBlur by AppSettings.lyricsBlur.collectAsStateWithLifecycle()
    val lyricAboveScrubber by AppSettings.lyricAboveScrubber.collectAsStateWithLifecycle()
    val showQueueHistory by AppSettings.showQueueHistory.collectAsStateWithLifecycle()
    val reduceDynamicBlur by AppSettings.reduceDynamicBlur.collectAsStateWithLifecycle()

    CustomizationCard(title = stringResource(R.string.settings_lyrics)) {
        CustomizationToggleRow(
            icon = SfIcons.Notes,
            title = stringResource(R.string.synced_lyrics),
            subtitle = stringResource(R.string.synced_lyrics_subtitle),
            checked = syncedLyrics,
            onCheckedChange = {
                AppSettings.setSyncedLyrics(it)
                controller.focusSetting(CustomizationViewportMode.OVERLAY, CustomizationPreviewTarget.PLAYER_LYRICS)
            },
        )
        AnimatedVisibility(visible = syncedLyrics) {
            Column {
                CardDivider()
                CustomizationToggleRow(
                    icon = SfIcons.BlurOn,
                    title = stringResource(R.string.blur_unfocused_lyrics),
                    subtitle = stringResource(
                        if (reduceDynamicBlur) R.string.lyrics_blur_off_by_reduce_blur
                        else R.string.blur_unfocused_lyrics_subtitle,
                    ),
                    checked = lyricsBlur && !reduceDynamicBlur,
                    enabled = !reduceDynamicBlur,
                    onCheckedChange = {
                        AppSettings.setLyricsBlur(it)
                        controller.focusSetting(CustomizationViewportMode.OVERLAY, CustomizationPreviewTarget.PLAYER_LYRICS)
                    },
                )
                CardDivider()
                CustomizationToggleRow(
                    icon = SfIcons.Draw,
                    title = stringResource(R.string.lyric_above_scrubber),
                    subtitle = stringResource(R.string.lyric_above_scrubber_subtitle),
                    checked = lyricAboveScrubber,
                    onCheckedChange = {
                        AppSettings.setLyricAboveScrubber(it)
                        controller.focusSetting(CustomizationViewportMode.LIFT, CustomizationPreviewTarget.PLAYER_MAIN, 320f)
                    },
                )
            }
        }
    }

    CustomizationCard(title = stringResource(R.string.personalization_queue_section)) {
        CustomizationToggleRow(
            icon = SfIcons.History,
            title = stringResource(R.string.show_queue_history),
            subtitle = stringResource(R.string.show_queue_history_subtitle),
            checked = showQueueHistory,
            onCheckedChange = {
                AppSettings.setShowQueueHistory(it)
                controller.focusSetting(CustomizationViewportMode.OVERLAY, CustomizationPreviewTarget.PLAYER_QUEUE)
            },
        )
    }
}

@Composable
private fun EffectsCustomizationTab(
    controller: CustomizationController,
) {
    val liquidGlass by AppSettings.liquidGlass.collectAsStateWithLifecycle()
    val glassPerformance by AppSettings.glassPerformance.collectAsStateWithLifecycle()
    val progressiveBlur by AppSettings.progressiveBlur.collectAsStateWithLifecycle()
    val reduceDynamicBlur by AppSettings.reduceDynamicBlur.collectAsStateWithLifecycle()
    val disableBlendEffects by AppSettings.disableBlendEffects.collectAsStateWithLifecycle()
    val reduceAnimation by AppSettings.reduceAnimation.collectAsStateWithLifecycle()

    val glassSupported = isGlassSupported()
    val glassAvailable = glassSupported && !reduceDynamicBlur
    val barGlassStyle = AppSettings.resolveBarGlassStyle(liquidGlass, glassPerformance)

    CustomizationCard(title = stringResource(R.string.personalization_tab_effects)) {
        CustomizationSegmentedRow(
            icon = SfIcons.AutoAwesome,
            title = stringResource(R.string.bar_glass_style),
            subtitle = stringResource(
                when {
                    !glassSupported -> R.string.liquid_glass_unavailable
                    reduceDynamicBlur -> R.string.liquid_glass_off_by_reduce_blur
                    else -> R.string.liquid_glass_subtitle
                },
            ),
            options = listOf(
                stringResource(R.string.bar_glass_classic),
                stringResource(R.string.bar_glass_frosted),
                stringResource(R.string.liquid_glass),
            ),
            selectedIndex = BarGlassStyle.entries.indexOf(barGlassStyle),
            enabled = glassAvailable,
            onSelect = {
                AppSettings.setBarGlassStyle(BarGlassStyle.entries[it])
                controller.focusSetting(CustomizationViewportMode.LIFT, CustomizationPreviewTarget.HOME, 148f)
            },
        )
        AnimatedVisibility(visible = glassAvailable && barGlassStyle != BarGlassStyle.CLASSIC) {
            Column {
                CardDivider()
                CustomizationToggleRow(
                    icon = SfIcons.BlurOn,
                    title = stringResource(R.string.progressive_blur),
                    checked = progressiveBlur,
                    onCheckedChange = {
                        AppSettings.setProgressiveBlur(it)
                        controller.focusSetting(CustomizationViewportMode.OVERLAY, CustomizationPreviewTarget.HOME)
                    },
                )
            }
        }
        CardDivider()
        CustomizationToggleRow(
            icon = SfIcons.BlurOff,
            title = stringResource(R.string.reduce_dynamic_blur),
            subtitle = stringResource(R.string.reduce_dynamic_blur_subtitle),
            checked = reduceDynamicBlur,
            onCheckedChange = {
                AppSettings.setReduceDynamicBlur(it)
                controller.focusSetting(CustomizationViewportMode.LIFT, CustomizationPreviewTarget.HOME, 148f)
            },
        )
        CardDivider()
        CustomizationToggleRow(
            icon = SfIcons.Gradient,
            title = stringResource(R.string.disable_blend_effects),
            subtitle = stringResource(R.string.disable_blend_effects_subtitle),
            checked = disableBlendEffects,
            onCheckedChange = {
                AppSettings.setDisableBlendEffects(it)
                controller.focusSetting(CustomizationViewportMode.LIFT, CustomizationPreviewTarget.PLAYER_MAIN, 240f)
            },
        )
        CardDivider()
        CustomizationToggleRow(
            icon = SfIcons.MotionPhotosOff,
            title = stringResource(R.string.reduce_animation),
            subtitle = stringResource(R.string.reduce_animation_subtitle),
            checked = reduceAnimation,
            onCheckedChange = {
                AppSettings.setReduceAnimation(it)
                controller.focusSetting(CustomizationViewportMode.OVERLAY, CustomizationPreviewTarget.PLAYER_MAIN)
            },
        )
    }
}

@Composable
private fun LiveThemeChip(
    theme: ColorTheme,
    dark: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val palette = theme.palette(dark)
    val shape = RoundedCornerShape(14.dp)
    val ring = MaterialTheme.colorScheme.primary
    val hairline = MaterialTheme.colorScheme.outline
    Column(
        modifier = Modifier
            .width(74.dp)
            .clip(shape)
            .clickable(role = Role.RadioButton, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(74.dp, 88.dp)
                .then(
                    if (selected) Modifier.border(2.5.dp, ring, shape).padding(3.dp)
                    else Modifier.border(1.dp, hairline, shape),
                )
                .clip(RoundedCornerShape(if (selected) 11.dp else 14.dp)),
        ) {
            ThemeSwatch(palette, Modifier.fillMaxWidth().height(88.dp))
            if (selected) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(5.dp)
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(palette.accent),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = contentOn(palette.accent),
                        modifier = Modifier.size(12.dp),
                    )
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = theme.displayName(),
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun CustomizationCard(
    title: String? = null,
    content: @Composable () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        if (!title.isNullOrBlank()) {
            Text(
                text = title.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 6.dp, bottom = 6.dp),
            )
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(cardSurface()),
        ) {
            content()
        }
    }
}

@Composable
private fun CustomizationToggleRow(
    icon: ImageVector,
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    subtitle: String? = null,
    enabled: Boolean = true,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .alpha(if (enabled) 1f else 0.45f)
            .heightIn(min = 52.dp)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onBackground,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.width(10.dp))
        IosSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
        )
    }
}

@Composable
private fun CustomizationSegmentedRow(
    icon: ImageVector,
    title: String,
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    subtitle: String? = null,
    enabled: Boolean = true,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.45f)
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        if (enabled) {
            Spacer(Modifier.height(8.dp))
            PillSegmentedControl(
                options = options,
                selectedIndex = selectedIndex.coerceIn(0, (options.size - 1).coerceAtLeast(0)),
                onSelect = onSelect,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun ActionPillButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .heightIn(min = 38.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun CardDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(start = 46.dp),
        thickness = 0.5.dp,
        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
    )
}
