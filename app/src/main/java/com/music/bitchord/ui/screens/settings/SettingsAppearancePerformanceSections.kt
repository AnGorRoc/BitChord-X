package com.music.bitchord.ui.screens

import com.music.bitchord.ui.components.AlertAction
import com.music.bitchord.ui.components.FrostAlertDialog
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Brightness4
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
import androidx.compose.ui.platform.LocalContext
import com.music.bitchord.ui.easteregg.ViceEasterEgg
import com.music.bitchord.ui.lockscreen.LockScreenAccess
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.R
import com.music.bitchord.data.lyrics.translationLanguageName
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.data.settings.BarGlassStyle
import com.music.bitchord.data.settings.CanvasStyleMode
import com.music.bitchord.data.settings.PlayerTheme
import com.music.bitchord.data.settings.ThemeMode
import com.music.bitchord.ui.components.IosSwitch
import com.music.bitchord.ui.components.isGlassSupported
import com.music.bitchord.ui.icons.SfIcons
import com.music.bitchord.ui.performance.resolvePerformanceRefreshRate
import com.music.bitchord.ui.performance.supportedPerformanceRefreshRates
import com.music.bitchord.ui.player.fullBleedArtworkAvailable
import com.music.bitchord.ui.player.PlayerControlsPreview
import com.music.bitchord.ui.components.MiniPlayerControlsPreview
import java.util.Locale

@Composable
internal fun SettingsContentPreferencesSection(search: SettingsSearch) {
    val preferMusicOnly by AppSettings.preferMusicOnly.collectAsStateWithLifecycle()
    val filterMusicVideosInAutoplay by AppSettings.filterMusicVideosInAutoplay.collectAsStateWithLifecycle()
    val hideRecents by AppSettings.hideRecents.collectAsStateWithLifecycle()
    val hideHomeVideos by AppSettings.hideHomeVideos.collectAsStateWithLifecycle()
    val hideTopPicks by AppSettings.hideTopPicks.collectAsStateWithLifecycle()
    val hideHomeMoods by AppSettings.hideHomeMoods.collectAsStateWithLifecycle()

    SearchableSettingsGroup(search, header = stringResource(R.string.content_preferences)) {
        val preferMusicOnlyTitle = stringResource(R.string.prefer_music_only)
        row(preferMusicOnlyTitle, "video", "audio", "music video", "convert", "song") {
            SettingsRow(
                icon = SfIcons.Video,
                title = preferMusicOnlyTitle,
                subtitle = stringResource(R.string.prefer_music_only_subtitle),
                trailing = {
                    IosSwitch(
                        checked = preferMusicOnly,
                        onCheckedChange = AppSettings::setPreferMusicOnly,
                    )
                },
                onClick = { AppSettings.setPreferMusicOnly(!preferMusicOnly) },
            )
        }
        val filterMusicVideosTitle = stringResource(R.string.filter_music_videos_autoplay)
        row(filterMusicVideosTitle, "autoplay", "radio", "video", "music video", "suggestions") {
            SettingsRow(
                icon = SfIcons.FilterAlt,
                title = filterMusicVideosTitle,
                subtitle = stringResource(R.string.filter_music_videos_autoplay_subtitle),
                trailing = {
                    IosSwitch(
                        checked = filterMusicVideosInAutoplay,
                        onCheckedChange = AppSettings::setFilterMusicVideosInAutoplay,
                    )
                },
                onClick = { AppSettings.setFilterMusicVideosInAutoplay(!filterMusicVideosInAutoplay) },
            )
        }
        val hideRecentsTitle = stringResource(R.string.hide_recents)
        row(hideRecentsTitle, "recents", "recent", "history", "feed", "home") {
            SettingsRow(
                icon = SfIcons.VisibilityOff,
                title = hideRecentsTitle,
                trailing = {
                    IosSwitch(
                        checked = hideRecents,
                        onCheckedChange = AppSettings::setHideRecents,
                    )
                },
                onClick = { AppSettings.setHideRecents(!hideRecents) },
            )
        }
        val hideHomeVideosTitle = stringResource(R.string.hide_home_videos)
        row(hideHomeVideosTitle, "video", "music video", "feed", "home") {
            SettingsRow(
                icon = SfIcons.VisibilityOff,
                title = hideHomeVideosTitle,
                subtitle = stringResource(R.string.hide_home_videos_subtitle),
                trailing = {
                    IosSwitch(
                        checked = hideHomeVideos,
                        onCheckedChange = AppSettings::setHideHomeVideos,
                    )
                },
                onClick = { AppSettings.setHideHomeVideos(!hideHomeVideos) },
            )
        }
        val hideTopPicksTitle = stringResource(R.string.hide_top_picks)
        row(hideTopPicksTitle, "top picks", "recommendations", "feed", "home") {
            SettingsRow(
                icon = SfIcons.AutoAwesome,
                title = hideTopPicksTitle,
                trailing = {
                    IosSwitch(
                        checked = hideTopPicks,
                        onCheckedChange = AppSettings::setHideTopPicks,
                    )
                },
                onClick = { AppSettings.setHideTopPicks(!hideTopPicks) },
            )
        }
        val hideHomeMoodsTitle = stringResource(R.string.hide_home_moods)
        row(hideHomeMoodsTitle, "mood", "moods", "find your mood", "feed", "home") {
            SettingsRow(
                icon = SfIcons.Star,
                title = hideHomeMoodsTitle,
                trailing = {
                    IosSwitch(
                        checked = hideHomeMoods,
                        onCheckedChange = AppSettings::setHideHomeMoods,
                    )
                },
                onClick = { AppSettings.setHideHomeMoods(!hideHomeMoods) },
            )
        }
    }
}

@Composable
internal fun SettingsAppearanceSection(
    search: SettingsSearch,
    onOpenChoice: (SettingsChoiceKind) -> Unit,
    onColorThemes: () -> Unit = {},
) {
    val theme by AppSettings.themeMode.collectAsStateWithLifecycle()
    // The theme's name rides on the row, so what is on is said before the page is opened.
    val colorTheme = com.music.bitchord.ui.theme.LocalActiveColorTheme.current.theme
    val appFont by AppSettings.appFont.collectAsStateWithLifecycle()
    val navLabels by AppSettings.showNavLabels.collectAsStateWithLifecycle()
    val collapseBarsOnScroll by AppSettings.collapseBarsOnScroll.collectAsStateWithLifecycle()
    val showExploreTab by AppSettings.showExploreTab.collectAsStateWithLifecycle()
    val tintWithPlaying by AppSettings.tintWithNowPlaying.collectAsStateWithLifecycle()
    val squareVideoThumbnails by AppSettings.squareVideoThumbnails.collectAsStateWithLifecycle()
    val fullBleedDetailArtwork by AppSettings.fullBleedDetailArtwork.collectAsStateWithLifecycle()
    val activePalette = com.music.bitchord.ui.theme.LocalActiveColorTheme.current.palette
    val themeHasGradient = activePalette.gradient != null

    SearchableSettingsGroup(search, header = stringResource(R.string.appearance)) {
        val themeTitle = stringResource(R.string.theme)
        row(
            themeTitle, "dark mode", "light mode", "colour", "color", "colours", "colors", "palette",
            "accent", "custom", "preset", "background",
        ) {
            // The whole row opens the theme gallery — the chevron at its right
            // edge says so — while the switch under it stays Light, Dark or System.
            SettingsRow(
                icon = Icons.Rounded.Brightness4,
                title = themeTitle,
                value = colorTheme.displayName(),
                onClick = onColorThemes,
            )
            SegmentedControl(
                options = ThemeMode.entries.map { it.localizedLabel() },
                selectedIndex = ThemeMode.entries.indexOf(theme),
                onSelect = { AppSettings.setThemeMode(ThemeMode.entries[it]) },
                modifier = Modifier.padding(start = ROW_INSET, end = ROW_INSET, bottom = 14.dp),
            )
        }
        val tintWithPlayingTitle = stringResource(R.string.tint_with_now_playing)
        row(tintWithPlayingTitle, "colour", "color", "tint", "artwork", "background", "now playing") {
            SettingsRow(
                icon = SfIcons.Appearance,
                title = tintWithPlayingTitle,
                subtitle = stringResource(
                    if (themeHasGradient) R.string.tint_overridden_by_gradient
                    else R.string.tint_with_now_playing_subtitle,
                ),
                enabled = !themeHasGradient,
                trailing = {
                    IosSwitch(
                        checked = tintWithPlaying && !themeHasGradient,
                        onCheckedChange = AppSettings::setTintWithNowPlaying,
                        enabled = !themeHasGradient,
                    )
                },
                onClick = { if (!themeHasGradient) AppSettings.setTintWithNowPlaying(!tintWithPlaying) },
            )
        }
        val fontTitle = stringResource(R.string.font)
        row(fontTitle, "typeface", "sf pro", "legacy") {
            SettingsRow(
                icon = SfIcons.Font,
                title = fontTitle,
                subtitle = appFont.description(),
                value = appFont.localizedLabel(),
                onClick = { onOpenChoice(SettingsChoiceKind.FONT) },
            )
        }
        val appIconTitle = stringResource(R.string.app_icon)
        row(appIconTitle, "icon", "launcher", "logo") {
            AppIconPicker(appIconTitle)
        }
        val navLabelsTitle = stringResource(R.string.show_nav_labels)
        row(navLabelsTitle, "navigation", "tabs", "bar", "labels", "icons") {
            SettingsRow(
                icon = SfIcons.Font,
                title = navLabelsTitle,
                subtitle = stringResource(R.string.show_nav_labels_subtitle),
                trailing = {
                    IosSwitch(
                        checked = navLabels,
                        onCheckedChange = AppSettings::setShowNavLabels,
                    )
                },
                onClick = { AppSettings.setShowNavLabels(!navLabels) },
            )
        }
        val collapseBarsTitle = stringResource(R.string.collapse_bars_on_scroll)
        row(collapseBarsTitle, "mini player", "navigation", "tabs", "bar", "scroll", "collapse", "animation") {
            SettingsRow(
                icon = SfIcons.Animation,
                title = collapseBarsTitle,
                subtitle = stringResource(R.string.collapse_bars_on_scroll_subtitle),
                trailing = {
                    IosSwitch(
                        checked = collapseBarsOnScroll,
                        onCheckedChange = AppSettings::setCollapseBarsOnScroll,
                    )
                },
                onClick = { AppSettings.setCollapseBarsOnScroll(!collapseBarsOnScroll) },
            )
        }
        val showExploreTitle = stringResource(R.string.show_explore_tab)
        row(showExploreTitle, "explore", "navigation", "tabs", "bar", "hide") {
            SettingsRow(
                icon = SfIcons.Apps,
                title = showExploreTitle,
                subtitle = stringResource(R.string.show_explore_tab_subtitle),
                trailing = {
                    IosSwitch(
                        checked = showExploreTab,
                        onCheckedChange = AppSettings::setShowExploreTab,
                    )
                },
                onClick = { AppSettings.setShowExploreTab(!showExploreTab) },
            )
        }
        val squareVideoThumbnailsTitle = stringResource(R.string.square_video_thumbnails)
        row(squareVideoThumbnailsTitle, "video", "thumbnail", "cover", "artwork", "player") {
            SettingsRow(
                icon = SfIcons.Apps,
                title = squareVideoThumbnailsTitle,
                subtitle = stringResource(R.string.square_video_thumbnails_subtitle),
                trailing = {
                    IosSwitch(
                        checked = squareVideoThumbnails,
                        onCheckedChange = AppSettings::setSquareVideoThumbnails,
                    )
                },
                onClick = { AppSettings.setSquareVideoThumbnails(!squareVideoThumbnails) },
            )
        }
        val fullScreenDetailCoverTitle = stringResource(R.string.full_screen_detail_cover)
        row(fullScreenDetailCoverTitle, "artwork", "album", "playlist", "detail", "cover", "full screen", "bleed") {
            SettingsRow(
                icon = SfIcons.Fullscreen,
                title = fullScreenDetailCoverTitle,
                subtitle = stringResource(R.string.full_screen_detail_cover_subtitle),
                trailing = {
                    IosSwitch(
                        checked = fullBleedDetailArtwork,
                        onCheckedChange = AppSettings::setFullBleedDetailArtwork,
                    )
                },
                onClick = { AppSettings.setFullBleedDetailArtwork(!fullBleedDetailArtwork) },
            )
        }
    }
}

/** Glass, blur, blending and motion: what the app draws, and what that costs. */
@Composable
internal fun SettingsEffectsSection(search: SettingsSearch) {
    val reduceAnimation by AppSettings.reduceAnimation.collectAsStateWithLifecycle()
    val reduceDynamicBlur by AppSettings.reduceDynamicBlur.collectAsStateWithLifecycle()
    val disableBlendEffects by AppSettings.disableBlendEffects.collectAsStateWithLifecycle()
    val liquidGlass by AppSettings.liquidGlass.collectAsStateWithLifecycle()
    val glassPerformance by AppSettings.glassPerformance.collectAsStateWithLifecycle()
    val progressiveBlur by AppSettings.progressiveBlur.collectAsStateWithLifecycle()
    val liquidGlassSupported = isGlassSupported()
    // Reduce dynamic blur swaps every glass surface for a solid fill, so while
    // it is on Liquid Glass and its options change nothing: say so.
    val glassAvailable = liquidGlassSupported && !reduceDynamicBlur
    val barGlassStyle = AppSettings.resolveBarGlassStyle(liquidGlass, glassPerformance)

    SearchableSettingsGroup(search, header = stringResource(R.string.settings_effects_performance)) {
        val liquidGlassTitle = stringResource(R.string.bar_glass_style)
        row(liquidGlassTitle, "glass", "liquid glass", "blur", "performance", "refraction", "frosted") {
            SettingsRow(
                icon = SfIcons.AutoAwesome,
                title = liquidGlassTitle,
                subtitle = stringResource(
                    when {
                        !liquidGlassSupported -> R.string.liquid_glass_unavailable
                        reduceDynamicBlur -> R.string.liquid_glass_off_by_reduce_blur
                        else -> R.string.liquid_glass_subtitle
                    },
                ),
                enabled = glassAvailable,
            )
            if (glassAvailable) {
                SegmentedControl(
                    options = listOf(
                        stringResource(R.string.bar_glass_classic),
                        stringResource(R.string.bar_glass_frosted),
                        stringResource(R.string.liquid_glass),
                    ),
                    selectedIndex = BarGlassStyle.entries.indexOf(barGlassStyle),
                    onSelect = { AppSettings.setBarGlassStyle(BarGlassStyle.entries[it]) },
                    modifier = Modifier.padding(start = ROW_INSET, end = ROW_INSET, bottom = 14.dp),
                )
            }
        }
        val progressiveBlurTitle = stringResource(R.string.progressive_blur)
        row(
            progressiveBlurTitle, "blur", "status bar", "top",
            divided = false,
            visible = barGlassStyle != BarGlassStyle.CLASSIC && glassAvailable,
        ) {
            SettingsSubRow(
                title = progressiveBlurTitle,
                checked = progressiveBlur,
                onCheckedChange = AppSettings::setProgressiveBlur,
            )
        }
        val reduceDynamicBlurTitle = stringResource(R.string.reduce_dynamic_blur)
        row(reduceDynamicBlurTitle, "blur", "performance") {
            SettingsRow(
                icon = SfIcons.BlurOff,
                title = reduceDynamicBlurTitle,
                subtitle = stringResource(R.string.reduce_dynamic_blur_subtitle),
                trailing = {
                    IosSwitch(
                        checked = reduceDynamicBlur,
                        onCheckedChange = AppSettings::setReduceDynamicBlur,
                    )
                },
                onClick = { AppSettings.setReduceDynamicBlur(!reduceDynamicBlur) },
            )
        }
        val disableBlendEffectsTitle = stringResource(R.string.disable_blend_effects)
        row(disableBlendEffectsTitle, "blend", "blending", "colour", "color", "tint", "player", "menu") {
            SettingsRow(
                icon = SfIcons.Gradient,
                title = disableBlendEffectsTitle,
                subtitle = stringResource(R.string.disable_blend_effects_subtitle),
                trailing = {
                    IosSwitch(
                        checked = disableBlendEffects,
                        onCheckedChange = AppSettings::setDisableBlendEffects,
                    )
                },
                onClick = { AppSettings.setDisableBlendEffects(!disableBlendEffects) },
            )
        }
        val reduceAnimationTitle = stringResource(R.string.reduce_animation)
        row(reduceAnimationTitle, "motion") {
            SettingsRow(
                icon = SfIcons.MotionPhotosOff,
                title = reduceAnimationTitle,
                subtitle = stringResource(R.string.reduce_animation_subtitle),
                trailing = {
                    IosSwitch(
                        checked = reduceAnimation,
                        onCheckedChange = AppSettings::setReduceAnimation,
                    )
                },
                onClick = { AppSettings.setReduceAnimation(!reduceAnimation) },
            )
        }
    }
}

/** The now-playing screen: how it looks, and what it shows around the music. */
@Composable
internal fun SettingsPlayerSection(
    search: SettingsSearch,
    windowWidth: Dp,
    onSpotifyCanvasAuth: () -> Unit,
    onEditSignatureApi: () -> Unit,
) {
    val fullBleedArtwork by AppSettings.fullBleedArtwork.collectAsStateWithLifecycle()
    val playerTheme by AppSettings.playerTheme.collectAsStateWithLifecycle()
    val animatedCanvas by AppSettings.animatedCanvas.collectAsStateWithLifecycle()
    val disableSpotifyCanvas by AppSettings.disableSpotifyCanvas.collectAsStateWithLifecycle()
    val prioritizeSpotifyCanvas by AppSettings.prioritizeSpotifyCanvas.collectAsStateWithLifecycle()
    val spotifyCanvasAutoHide by AppSettings.spotifyCanvasAutoHide.collectAsStateWithLifecycle()
    val canvasStyleMode = AppSettings.resolveCanvasStyleMode(
        animatedCanvas = animatedCanvas,
        disableSpotifyCanvas = disableSpotifyCanvas,
        prioritizeSpotifyCanvas = prioritizeSpotifyCanvas,
    )
    val canvasOverCellular by AppSettings.canvasOverCellular.collectAsStateWithLifecycle()
    val reduceDynamicBlur by AppSettings.reduceDynamicBlur.collectAsStateWithLifecycle()
    val reduceAnimation by AppSettings.reduceAnimation.collectAsStateWithLifecycle()
    val signatureApiEnabled by AppSettings.signatureApiEnabled.collectAsStateWithLifecycle()
    val signatureApiUrl by AppSettings.signatureApiUrl.collectAsStateWithLifecycle()
    val hideStatusBarInPlayer by AppSettings.hideStatusBarInPlayer.collectAsStateWithLifecycle()
    val hideVolumeBar by AppSettings.hideVolumeBar.collectAsStateWithLifecycle()
    val showQueueHistory by AppSettings.showQueueHistory.collectAsStateWithLifecycle()
    val showTotalDuration by AppSettings.showTotalDuration.collectAsStateWithLifecycle()
    val sleepTimerFadeOut by AppSettings.sleepTimerFadeOut.collectAsStateWithLifecycle()
    val classicPlayerControls by AppSettings.classicPlayerControls.collectAsStateWithLifecycle()
    val spotifyPlayerControls by AppSettings.spotifyPlayerControls.collectAsStateWithLifecycle()
    val modernPlayerStyle by AppSettings.modernPlayerStyle.collectAsStateWithLifecycle()
    val classicMiniPlayerControls by AppSettings.classicMiniPlayerControls.collectAsStateWithLifecycle()
    val hideSongStatus by AppSettings.hideSongStatus.collectAsStateWithLifecycle()

    SearchableSettingsGroup(search, header = stringResource(R.string.settings_player)) {
        val playerThemeTitle = stringResource(R.string.player_theme)
        row(playerThemeTitle, "background", "player", "mesh", "gradient", "legacy", "simple", "blur") {
            SettingsRow(
                icon = SfIcons.Gradient,
                title = playerThemeTitle,
                subtitle = if (playerTheme == PlayerTheme.SIMPLE && reduceDynamicBlur) {
                    stringResource(R.string.simple_theme_blur_reduced_note)
                } else {
                    playerTheme.description()
                },
            )
            SegmentedControl(
                options = PlayerTheme.entries.map { it.localizedLabel() },
                selectedIndex = PlayerTheme.entries.indexOf(playerTheme),
                onSelect = { AppSettings.setPlayerTheme(PlayerTheme.entries[it]) },
                modifier = Modifier.padding(start = ROW_INSET, end = ROW_INSET, bottom = 14.dp),
            )
        }
        val playerLayoutStyleTitle = stringResource(R.string.player_layout_style)
        row(playerLayoutStyleTitle, "player", "style", "layout", "bottom", "playing from", "shuffle", "repeat", "queue", "octva", "original") {
            SettingsRow(
                icon = SfIcons.Appearance,
                title = playerLayoutStyleTitle,
                subtitle = stringResource(R.string.player_layout_style_subtitle),
            )
            SegmentedControl(
                options = listOf(
                    stringResource(R.string.player_layout_style_modern),
                    stringResource(R.string.player_layout_style_original),
                ),
                selectedIndex = if (modernPlayerStyle) 0 else 1,
                onSelect = { AppSettings.setModernPlayerStyle(it == 0) },
                modifier = Modifier.padding(start = ROW_INSET, end = ROW_INSET, bottom = 14.dp),
            )
        }
        val controlsAnimationTitle = stringResource(R.string.player_controls_animation)
        row(controlsAnimationTitle, "animation", "play", "pause", "skip", "mini player", "classic") {
            SettingsRow(
                icon = SfIcons.Animation,
                title = controlsAnimationTitle,
                subtitle = stringResource(
                    if (reduceAnimation) R.string.controls_animation_reduced_note
                    else R.string.player_controls_animation_subtitle,
                ),
            )
            // One style per player, each with its own preview playing right under its choice.
            val styles = listOf(
                stringResource(R.string.player_controls_classic),
                stringResource(R.string.player_controls_new),
            )
            val inset = Modifier.padding(start = ROW_INSET, end = ROW_INSET)
            Text(
                text = stringResource(R.string.player_controls_full_player),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = inset.padding(bottom = 8.dp),
            )
            Text(
                text = stringResource(R.string.player_controls_animation_header),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = inset.padding(bottom = 6.dp),
            )
            SegmentedControl(
                options = styles,
                selectedIndex = if (classicPlayerControls) 0 else 1,
                onSelect = { AppSettings.setClassicPlayerControls(it == 0) },
                modifier = inset,
            )
            Text(
                text = stringResource(R.string.player_controls_style_header),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = inset.padding(top = 14.dp, bottom = 6.dp),
            )
            SegmentedControl(
                options = listOf(
                    stringResource(R.string.player_controls_layout_standard),
                    stringResource(R.string.player_controls_layout_spotify),
                ),
                selectedIndex = if (spotifyPlayerControls) 1 else 0,
                onSelect = { AppSettings.setSpotifyPlayerControls(it == 1) },
                modifier = inset,
            )
            PlayerControlsPreview(
                classic = classicPlayerControls,
                spotify = spotifyPlayerControls,
                modifier = inset.padding(top = 8.dp, bottom = 14.dp),
            )
            Text(
                text = stringResource(R.string.player_controls_mini_player),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = inset.padding(bottom = 8.dp),
            )
            Text(
                text = stringResource(R.string.player_controls_animation_header),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = inset.padding(bottom = 6.dp),
            )
            SegmentedControl(
                options = styles,
                selectedIndex = if (classicMiniPlayerControls) 0 else 1,
                onSelect = { AppSettings.setClassicMiniPlayerControls(it == 0) },
                modifier = inset,
            )
            MiniPlayerControlsPreview(
                classic = classicMiniPlayerControls,
                modifier = inset.padding(top = 8.dp, bottom = 14.dp),
            )
        }
        val fullScreenCoverArtTitle = stringResource(R.string.full_screen_cover_art)
        row(
            fullScreenCoverArtTitle, "artwork", "player",
            visible = fullBleedArtworkAvailable(windowWidth),
        ) {
            SettingsRow(
                    icon = SfIcons.Fullscreen,
                    title = fullScreenCoverArtTitle,
                    subtitle = stringResource(R.string.full_screen_cover_art_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = fullBleedArtwork,
                            onCheckedChange = AppSettings::setFullBleedArtwork,
                        )
                    },
                    onClick = { AppSettings.setFullBleedArtwork(!fullBleedArtwork) },
                )
            }
        val animatedCoverArtTitle = stringResource(R.string.animated_cover_art)
        row(animatedCoverArtTitle, "canvas", "video", "spotify", "apple") {
            SettingsRow(
                icon = SfIcons.Animation,
                title = animatedCoverArtTitle,
                subtitle = stringResource(R.string.animated_cover_art_subtitle),
            )
            SegmentedControl(
                options = listOf(
                    stringResource(R.string.off),
                    stringResource(R.string.canvas_mode_apple_only),
                    stringResource(R.string.canvas_mode_apple_first),
                    stringResource(R.string.canvas_mode_spotify_first),
                ),
                selectedIndex = CanvasStyleMode.entries.indexOf(canvasStyleMode),
                onSelect = { AppSettings.setCanvasStyleMode(CanvasStyleMode.entries[it]) },
                modifier = Modifier.padding(start = ROW_INSET, end = ROW_INSET, bottom = 12.dp),
            )
        }
        val spotifyCanvasActive = canvasStyleMode == CanvasStyleMode.APPLE_FIRST ||
            canvasStyleMode == CanvasStyleMode.SPOTIFY_FIRST
        val spotifyAutoHideTitle = stringResource(R.string.spotify_canvas_auto_hide)
        row(
            spotifyAutoHideTitle, "canvas", "spotify", "auto hide",
            divided = false,
            visible = spotifyCanvasActive,
        ) {
            SettingsSubRow(
                title = spotifyAutoHideTitle,
                subtitle = stringResource(R.string.spotify_canvas_auto_hide_subtitle),
                checked = spotifyCanvasAutoHide,
                onCheckedChange = AppSettings::setSpotifyCanvasAutoHide,
            )
        }
        val coverCellularTitle = stringResource(R.string.animated_cover_cellular)
        row(
            coverCellularTitle, "canvas", "cellular",
            divided = false,
            visible = canvasStyleMode != CanvasStyleMode.OFF,
        ) {
            SettingsSubRow(
                title = coverCellularTitle,
                checked = canvasOverCellular,
                onCheckedChange = AppSettings::setCanvasOverCellular,
            )
        }
        val spotifyCanvasTitle = stringResource(R.string.integrate_spotify_canvas)
        row(
            spotifyCanvasTitle, "spotify", "canvas",
            divided = false,
            visible = spotifyCanvasActive,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onSpotifyCanvasAuth)
                    .padding(start = ROW_INSET, end = ROW_INSET, top = 4.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = spotifyCanvasTitle,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Chevron()
            }
        }
        val artistSignaturesTitle = stringResource(R.string.artist_signatures)
        row(artistSignaturesTitle, "signature", "artist", "logo") {
            SettingsRow(
                icon = SfIcons.Draw,
                title = artistSignaturesTitle,
                subtitle = stringResource(R.string.artist_signatures_subtitle),
                trailing = {
                    IosSwitch(
                        checked = signatureApiEnabled,
                        onCheckedChange = AppSettings::setSignatureApiEnabled,
                    )
                },
                onClick = { AppSettings.setSignatureApiEnabled(!signatureApiEnabled) },
            )
        }
        val signatureUrlTitle = stringResource(R.string.artist_signatures_url)
        row(
            signatureUrlTitle, "signature", "api", "url",
            divided = false,
            visible = signatureApiEnabled,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onEditSignatureApi)
                    .padding(start = ROW_INSET, end = ROW_INSET, top = 4.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = signatureApiUrl.ifBlank {
                        stringResource(R.string.artist_signatures_unconfigured)
                    },
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Chevron()
            }
        }
        val hideStatusBarTitle = stringResource(R.string.hide_status_bar_in_player)
        row(hideStatusBarTitle, "status bar", "immersive", "fullscreen", "player") {
            SettingsRow(
                icon = SfIcons.WebAssetOff,
                title = hideStatusBarTitle,
                subtitle = stringResource(R.string.hide_status_bar_in_player_subtitle),
                trailing = {
                    IosSwitch(
                        checked = hideStatusBarInPlayer,
                        onCheckedChange = AppSettings::setHideStatusBarInPlayer,
                    )
                },
                onClick = { AppSettings.setHideStatusBarInPlayer(!hideStatusBarInPlayer) },
            )
        }
        val hideVolumeBarTitle = stringResource(R.string.hide_volume_bar)
        row(hideVolumeBarTitle, "volume", "player") {
            SettingsRow(
                icon = SfIcons.VolumeOff,
                title = hideVolumeBarTitle,
                subtitle = stringResource(R.string.hide_volume_bar_subtitle),
                trailing = {
                    IosSwitch(
                        checked = hideVolumeBar,
                        onCheckedChange = AppSettings::setHideVolumeBar,
                    )
                },
                onClick = { AppSettings.setHideVolumeBar(!hideVolumeBar) },
            )
        }
        val showQueueHistoryTitle = stringResource(R.string.show_queue_history)
        row(showQueueHistoryTitle, "player", "queue", "history", "previously played") {
            SettingsRow(
                icon = SfIcons.History,
                title = showQueueHistoryTitle,
                subtitle = stringResource(R.string.show_queue_history_subtitle),
                trailing = {
                    IosSwitch(
                        checked = showQueueHistory,
                        onCheckedChange = AppSettings::setShowQueueHistory,
                    )
                },
                onClick = { AppSettings.setShowQueueHistory(!showQueueHistory) },
            )
        }
        val showTotalDurationTitle = stringResource(R.string.show_total_duration)
        row(showTotalDurationTitle, "seek bar", "remaining time", "duration", "song length") {
            SettingsRow(
                icon = SfIcons.Clock,
                title = showTotalDurationTitle,
                subtitle = stringResource(R.string.show_total_duration_subtitle),
                trailing = {
                    IosSwitch(
                        checked = showTotalDuration,
                        onCheckedChange = AppSettings::setShowTotalDuration,
                    )
                },
                onClick = { AppSettings.setShowTotalDuration(!showTotalDuration) },
            )
        }
        val sleepTimerFadeOutTitle = stringResource(R.string.sleep_timer_fade_out)
        row(sleepTimerFadeOutTitle, "sleep", "timer", "fade") {
            SettingsRow(
                icon = SfIcons.SleepTimer,
                title = sleepTimerFadeOutTitle,
                subtitle = stringResource(R.string.sleep_timer_fade_out_hint),
                trailing = {
                    IosSwitch(
                        checked = sleepTimerFadeOut,
                        onCheckedChange = AppSettings::setSleepTimerFadeOut,
                    )
                },
                onClick = { AppSettings.setSleepTimerFadeOut(!sleepTimerFadeOut) },
            )
        }
        val hideSongStatusTitle = stringResource(R.string.hide_song_status)
        row(hideSongStatusTitle, "player", "playing from", "played by") {
            SettingsRow(
                icon = SfIcons.VisibilityOff,
                title = hideSongStatusTitle,
                subtitle = stringResource(R.string.hide_song_status_subtitle),
                trailing = {
                    IosSwitch(
                        checked = hideSongStatus,
                        onCheckedChange = AppSettings::setHideSongStatus,
                    )
                },
                onClick = { AppSettings.setHideSongStatus(!hideSongStatus) },
            )
        }
    }
}

@Composable
internal fun SettingsLyricsSection(
    search: SettingsSearch,
    onLyricsSources: () -> Unit,
    onTranslationLanguage: () -> Unit,
) {
    val syncedLyrics by AppSettings.syncedLyrics.collectAsStateWithLifecycle()
    val lyricAboveScrubber by AppSettings.lyricAboveScrubber.collectAsStateWithLifecycle()
    val lyricsBlur by AppSettings.lyricsBlur.collectAsStateWithLifecycle()
    val reduceDynamicBlur by AppSettings.reduceDynamicBlur.collectAsStateWithLifecycle()
    val lyricsSources by AppSettings.lyricsSources.collectAsStateWithLifecycle()
    val translationLanguage by AppSettings.translationLanguage.collectAsStateWithLifecycle()

    SearchableSettingsGroup(search, header = stringResource(R.string.settings_lyrics)) {
        val syncedLyricsTitle = stringResource(R.string.synced_lyrics)
        row(syncedLyricsTitle, "lyrics", "translation", "lrclib", "musixmatch") {
            SettingsRow(
                icon = SfIcons.Notes,
                title = syncedLyricsTitle,
                subtitle = stringResource(R.string.synced_lyrics_subtitle),
                trailing = {
                    IosSwitch(
                        checked = syncedLyrics,
                        onCheckedChange = AppSettings::setSyncedLyrics,
                    )
                },
                onClick = { AppSettings.setSyncedLyrics(!syncedLyrics) },
            )
        }
        val lyricAboveScrubberTitle = stringResource(R.string.lyric_above_scrubber)
        row(
            lyricAboveScrubberTitle, "lyrics", "scrubber", "timeline", "strip",
            visible = syncedLyrics,
        ) {
            SettingsRow(
                icon = SfIcons.Draw,
                title = lyricAboveScrubberTitle,
                subtitle = stringResource(R.string.lyric_above_scrubber_subtitle),
                trailing = {
                    IosSwitch(
                        checked = lyricAboveScrubber,
                        onCheckedChange = AppSettings::setLyricAboveScrubber,
                    )
                },
                onClick = { AppSettings.setLyricAboveScrubber(!lyricAboveScrubber) },
            )
        }
        val lyricsBlurTitle = stringResource(R.string.blur_unfocused_lyrics)
        row(
            lyricsBlurTitle, "lyrics", "blur",
            visible = syncedLyrics,
        ) {
            SettingsRow(
                icon = SfIcons.BlurOn,
                title = lyricsBlurTitle,
                subtitle = stringResource(
                    if (reduceDynamicBlur) R.string.lyrics_blur_off_by_reduce_blur
                    else R.string.blur_unfocused_lyrics_subtitle,
                ),
                enabled = !reduceDynamicBlur,
                trailing = {
                    IosSwitch(
                        checked = lyricsBlur && !reduceDynamicBlur,
                        onCheckedChange = AppSettings::setLyricsBlur,
                        enabled = !reduceDynamicBlur,
                    )
                },
                onClick = { if (!reduceDynamicBlur) AppSettings.setLyricsBlur(!lyricsBlur) },
            )
        }
        val lyricsSourcesTitle = stringResource(R.string.lyrics_sources)
        row(
            lyricsSourcesTitle, "lyrics", "lrclib", "musixmatch",
            visible = syncedLyrics,
        ) {
            SettingsRow(
                icon = SfIcons.Language,
                title = lyricsSourcesTitle,
                subtitle = lyricsSources
                    .sortedBy { it.ordinal }
                    .joinToString(", ") { it.label }
                    .ifEmpty { stringResource(R.string.no_lyrics_sources_enabled) },
                trailing = { Chevron() },
                onClick = onLyricsSources,
            )
        }
        val translationLanguageTitle = stringResource(R.string.translation_language)
        row(
            translationLanguageTitle, "lyrics", "translate",
            visible = syncedLyrics,
        ) {
            SettingsRow(
                icon = SfIcons.Translate,
                title = translationLanguageTitle,
                subtitle = if (translationLanguage.isBlank()) {
                    stringResource(R.string.translation_language_subtitle)
                } else {
                    translationLanguageName(
                        translationLanguage,
                        AppCompatDelegate.getApplicationLocales().get(0) ?: Locale.getDefault(),
                    )
                },
                trailing = { Chevron() },
                onClick = onTranslationLanguage,
            )
        }
    }
}

@Composable
internal fun SettingsPerformanceSection(
    search: SettingsSearch,
    topSpacing: Dp = 20.dp,
) {
    val context = LocalContext.current
    val highPerformanceMode by AppSettings.highPerformanceMode.collectAsStateWithLifecycle()
    val performanceRefreshRate by AppSettings.performanceRefreshRate.collectAsStateWithLifecycle()
    val currentDisplay = LocalView.current.display
    val supportedRefreshRates = remember(currentDisplay) {
        currentDisplay.supportedPerformanceRefreshRates()
    }
    val selectedPerformanceRefreshRate = remember(currentDisplay, performanceRefreshRate) {
        currentDisplay.resolvePerformanceRefreshRate(performanceRefreshRate)
    }

    LaunchedEffect(selectedPerformanceRefreshRate, performanceRefreshRate) {
        if (selectedPerformanceRefreshRate != performanceRefreshRate) {
            AppSettings.setPerformanceRefreshRate(selectedPerformanceRefreshRate)
        }
    }

    var showPerformanceWarning by remember { mutableStateOf(false) }
    var showPerformanceConfirmation by remember { mutableStateOf(false) }
    val batterySettingsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) {
        showPerformanceConfirmation = true
    }

    SearchableSettingsGroup(
        search,
        header = stringResource(R.string.performance),
        topSpacing = topSpacing,
    ) {
        val highPerformanceModeTitle = stringResource(R.string.high_performance_mode)
        row(highPerformanceModeTitle, "frame rate", "refresh rate", "hz", "battery", "smooth") {
            SettingsRow(
                icon = SfIcons.Performance,
                title = highPerformanceModeTitle,
                subtitle = if (highPerformanceMode) {
                    stringResource(R.string.high_performance_active, selectedPerformanceRefreshRate)
                } else {
                    stringResource(R.string.high_performance_subtitle)
                },
                trailing = {
                    IosSwitch(
                        checked = highPerformanceMode,
                        onCheckedChange = { enabled ->
                            if (enabled) {
                                showPerformanceWarning = true
                            } else {
                                AppSettings.setHighPerformanceMode(false)
                            }
                        },
                    )
                },
                onClick = {
                    if (highPerformanceMode) {
                        AppSettings.setHighPerformanceMode(false)
                    } else {
                        showPerformanceWarning = true
                    }
                },
            )
        }
        val refreshRateTitle = stringResource(R.string.refresh_rate)
        row(
            refreshRateTitle, "hz", "frame rate",
            visible = highPerformanceMode,
        ) {
            SettingsRow(
                icon = SfIcons.FrameRate,
                title = refreshRateTitle,
            )
            SegmentedControl(
                options = supportedRefreshRates.map { "$it Hz" },
                selectedIndex = supportedRefreshRates.indexOf(selectedPerformanceRefreshRate),
                onSelect = { index ->
                    AppSettings.setPerformanceRefreshRate(supportedRefreshRates[index])
                },
                modifier = Modifier.padding(
                    start = TEXT_INSET,
                    end = ROW_INSET,
                    bottom = 14.dp,
                ),
            )
        }
    }

    if (showPerformanceWarning) {
        FrostAlertDialog(
            onDismissRequest = { showPerformanceWarning = false },
            title = { Text(stringResource(R.string.high_performance_before_enabling)) },
            text = { Text(stringResource(R.string.high_performance_battery_warning)) },
            confirmButton = {
                AlertAction(stringResource(R.string.open_battery_settings), emphasised = true, onClick = {
                    showPerformanceWarning = false
                    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                        data = Uri.fromParts("package", context.packageName, null)
                    }
                    val settingsIntent = intent.takeIf {
                        it.resolveActivity(context.packageManager) != null
                    } ?: Intent(Settings.ACTION_SETTINGS)
                    batterySettingsLauncher.launch(settingsIntent)
                })
            },
            dismissButton = {
                AlertAction(stringResource(R.string.cancel), emphasised = false, onClick = { showPerformanceWarning = false })
            },
        )
    }

    if (showPerformanceConfirmation) {
        FrostAlertDialog(
            onDismissRequest = { showPerformanceConfirmation = false },
            title = { Text(stringResource(R.string.enable_high_performance_title)) },
            text = { Text(stringResource(R.string.enable_high_performance_confirmation)) },
            confirmButton = {
                AlertAction(stringResource(R.string.enable), emphasised = true, onClick = {
                    showPerformanceConfirmation = false
                    AppSettings.setHighPerformanceMode(true)
                })
            },
            dismissButton = {
                AlertAction(stringResource(R.string.not_yet), emphasised = false, onClick = { showPerformanceConfirmation = false })
            },
        )
    }
}

@Composable
internal fun SettingsLockScreenSection(search: SettingsSearch) {
    val lockScreenPlayer by AppSettings.lockScreenPlayer.collectAsStateWithLifecycle()
    val lockScreenWhenPaused by AppSettings.lockScreenWhenPaused.collectAsStateWithLifecycle()
    val lockScreenLargeClock by AppSettings.lockScreenLargeClock.collectAsStateWithLifecycle()
    val lockScreenAnimatedArtwork by AppSettings.lockScreenAnimatedArtwork.collectAsStateWithLifecycle()
    val lockScreenTallArtwork by AppSettings.lockScreenTallArtwork.collectAsStateWithLifecycle()
    val lockScreenQuickActions by AppSettings.lockScreenQuickActions.collectAsStateWithLifecycle()
    val lockScreenKeepAwake by AppSettings.lockScreenKeepAwake.collectAsStateWithLifecycle()

    SearchableSettingsGroup(
        search,
        header = stringResource(R.string.lock_screen),
        footer = stringResource(R.string.lock_screen_footer),
    ) {
        val lockScreenPlayerTitle = stringResource(R.string.lock_screen_player)
        row(lockScreenPlayerTitle, "lock screen", "lockscreen", "keyguard", "player") {
            val context = LocalContext.current
            // Read again on every return to the app: the switch it needs is
            // turned on in the system's settings, not here.
            var lockAccess by remember { mutableStateOf(LockScreenAccess.granted(context)) }
            // Turning it on without the access sends the user to the system's page for
            // it, and the switch only goes on once they come back with it granted: back
            // without it (or by accident) leaves it off. Saveable, since that page can
            // outlive this activity's configuration.
            var enableOnReturn by rememberSaveable { mutableStateOf(false) }
            androidx.lifecycle.compose.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                lockAccess = LockScreenAccess.granted(context)
                if (enableOnReturn) {
                    enableOnReturn = false
                    if (lockAccess) AppSettings.setLockScreenPlayer(true)
                }
            }
            val setLockScreenPlayer: (Boolean) -> Unit = { on ->
                when {
                    !on -> AppSettings.setLockScreenPlayer(false)
                    lockAccess -> AppSettings.setLockScreenPlayer(true)
                    else -> {
                        // One switch at a time (MIUI has two after the overlay): each
                        // tap opens the next one still off.
                        enableOnReturn = true
                        LockScreenAccess.openNextMissing(context)
                    }
                }
            }
            SettingsRow(
                icon = SfIcons.Lock,
                title = lockScreenPlayerTitle,
                subtitle = stringResource(R.string.lock_screen_player_subtitle),
                trailing = {
                    IosSwitch(
                        checked = lockScreenPlayer,
                        onCheckedChange = setLockScreenPlayer,
                    )
                },
                onClick = { setLockScreenPlayer(!lockScreenPlayer) },
            )
            if (lockScreenPlayer && !lockAccess) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { LockScreenAccess.openNextMissing(context) }
                        .padding(start = ROW_INSET, end = ROW_INSET, top = 4.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.lock_screen_player_permission),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = stringResource(R.string.lock_screen_player_permission_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Chevron()
                }
            }
        }
        val lockScreenWhenPausedTitle = stringResource(R.string.lock_screen_when_paused)
        row(lockScreenWhenPausedTitle, "paused", "lock screen") {
            SettingsRow(
                icon = SfIcons.PlayCircle,
                title = lockScreenWhenPausedTitle,
                subtitle = stringResource(R.string.lock_screen_when_paused_subtitle),
                trailing = {
                    IosSwitch(
                        checked = lockScreenWhenPaused,
                        onCheckedChange = AppSettings::setLockScreenWhenPaused,
                        enabled = lockScreenPlayer,
                    )
                },
                onClick = { if (lockScreenPlayer) AppSettings.setLockScreenWhenPaused(!lockScreenWhenPaused) },
            )
        }
        val lockScreenClockTitle = stringResource(R.string.lock_screen_clock)
        row(lockScreenClockTitle, "clock", "time", "lock screen") {
            SettingsRow(
                icon = SfIcons.Clock,
                title = lockScreenClockTitle,
                subtitle = stringResource(R.string.lock_screen_clock_subtitle),
            )
            SegmentedControl(
                options = listOf(
                    stringResource(R.string.lock_screen_clock_large),
                    stringResource(R.string.lock_screen_clock_compact),
                ),
                selectedIndex = if (lockScreenLargeClock) 0 else 1,
                onSelect = { AppSettings.setLockScreenLargeClock(it == 0) },
                enabled = lockScreenPlayer,
                modifier = Modifier.padding(start = ROW_INSET, end = ROW_INSET, bottom = 14.dp),
            )
        }
        val lockScreenAnimatedArtworkTitle = stringResource(R.string.lock_screen_animated_artwork)
        row(lockScreenAnimatedArtworkTitle, "canvas", "animated", "video", "lock screen") {
            SettingsRow(
                icon = SfIcons.Animation,
                title = lockScreenAnimatedArtworkTitle,
                subtitle = stringResource(R.string.lock_screen_animated_artwork_subtitle),
                trailing = {
                    IosSwitch(
                        checked = lockScreenAnimatedArtwork,
                        onCheckedChange = AppSettings::setLockScreenAnimatedArtwork,
                        enabled = lockScreenPlayer,
                    )
                },
                onClick = { if (lockScreenPlayer) AppSettings.setLockScreenAnimatedArtwork(!lockScreenAnimatedArtwork) },
            )
        }
        val lockScreenTallArtworkTitle = stringResource(R.string.lock_screen_tall_artwork)
        row(lockScreenTallArtworkTitle, "artwork", "portrait", "cover", "lock screen") {
            SettingsRow(
                icon = SfIcons.Fullscreen,
                title = lockScreenTallArtworkTitle,
                subtitle = stringResource(R.string.lock_screen_tall_artwork_subtitle),
                trailing = {
                    IosSwitch(
                        checked = lockScreenTallArtwork,
                        onCheckedChange = AppSettings::setLockScreenTallArtwork,
                        enabled = lockScreenPlayer,
                    )
                },
                onClick = { if (lockScreenPlayer) AppSettings.setLockScreenTallArtwork(!lockScreenTallArtwork) },
            )
        }
        val lockScreenQuickActionsTitle = stringResource(R.string.lock_screen_quick_actions)
        row(lockScreenQuickActionsTitle, "flashlight", "torch", "camera", "lock screen") {
            SettingsRow(
                icon = SfIcons.SmartButton,
                title = lockScreenQuickActionsTitle,
                subtitle = stringResource(R.string.lock_screen_quick_actions_subtitle),
                trailing = {
                    IosSwitch(
                        checked = lockScreenQuickActions,
                        onCheckedChange = AppSettings::setLockScreenQuickActions,
                        enabled = lockScreenPlayer,
                    )
                },
                onClick = { if (lockScreenPlayer) AppSettings.setLockScreenQuickActions(!lockScreenQuickActions) },
            )
        }
        val lockScreenKeepAwakeTitle = stringResource(R.string.lock_screen_keep_awake)
        row(lockScreenKeepAwakeTitle, "awake", "screen on", "timeout", "lock screen") {
            SettingsRow(
                icon = SfIcons.Brightness,
                title = lockScreenKeepAwakeTitle,
                subtitle = stringResource(R.string.lock_screen_keep_awake_subtitle),
                trailing = {
                    IosSwitch(
                        checked = lockScreenKeepAwake,
                        onCheckedChange = AppSettings::setLockScreenKeepAwake,
                        enabled = lockScreenPlayer,
                    )
                },
                onClick = { if (lockScreenPlayer) AppSettings.setLockScreenKeepAwake(!lockScreenKeepAwake) },
            )
        }
    }
}
