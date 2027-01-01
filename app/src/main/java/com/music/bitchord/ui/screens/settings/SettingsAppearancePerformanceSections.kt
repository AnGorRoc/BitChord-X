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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.music.bitchord.ui.easteregg.ViceEasterEgg
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.R
import com.music.bitchord.data.lyrics.translationLanguageName
import com.music.bitchord.data.settings.AppSettings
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
    val viceUnlocked by AppSettings.viceUnlocked.collectAsStateWithLifecycle()
    val viceTheme by AppSettings.viceTheme.collectAsStateWithLifecycle()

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
        // The easter egg: only here once it has been found on Home's logo.
        // One switch for both halves of it, the colours and the icon.
        val context = LocalContext.current
        val viceTitle = stringResource(R.string.app_icon_vice)
        val setVice: (Boolean) -> Unit = { on ->
            if (on) ViceEasterEgg.turnOn(context) else ViceEasterEgg.turnOff(context)
        }
        row(
            viceTitle, "vice", "neon", "theme", "colour", "color", "icon",
            visible = viceUnlocked,
        ) {
            SettingsRow(
                icon = SfIcons.AutoAwesome,
                title = viceTitle,
                subtitle = stringResource(R.string.vice_switch_subtitle),
                trailing = { IosSwitch(checked = viceTheme, onCheckedChange = setVice) },
                onClick = { setVice(!viceTheme) },
            )
        }
        val tintWithPlayingTitle = stringResource(R.string.tint_with_now_playing)
        row(tintWithPlayingTitle, "colour", "color", "tint", "artwork", "background", "now playing") {
            SettingsRow(
                icon = SfIcons.Appearance,
                title = tintWithPlayingTitle,
                subtitle = stringResource(R.string.tint_with_now_playing_subtitle),
                trailing = {
                    IosSwitch(
                        checked = tintWithPlaying,
                        onCheckedChange = AppSettings::setTintWithNowPlaying,
                    )
                },
                onClick = { AppSettings.setTintWithNowPlaying(!tintWithPlaying) },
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
    // it is on Liquid Glass and its two options change nothing: say so, rather
    // than leave three switches that look live and do nothing.
    val glassAvailable = liquidGlassSupported && !reduceDynamicBlur

    SearchableSettingsGroup(search, header = stringResource(R.string.settings_effects_performance)) {
        val liquidGlassTitle = stringResource(R.string.liquid_glass)
        row(liquidGlassTitle, "glass", "blur") {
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
                trailing = {
                    IosSwitch(
                        checked = liquidGlass && glassAvailable,
                        onCheckedChange = AppSettings::setLiquidGlass,
                        enabled = glassAvailable,
                    )
                },
                onClick = { if (glassAvailable) AppSettings.setLiquidGlass(!liquidGlass) },
            )
        }
        val glassPerformanceTitle = stringResource(R.string.glass_performance)
        row(
            glassPerformanceTitle, "glass", "performance", "refraction", "frosted", "lag",
            divided = false,
            visible = liquidGlass && glassAvailable,
        ) {
            SettingsSubRow(
                title = glassPerformanceTitle,
                checked = glassPerformance,
                onCheckedChange = AppSettings::setGlassPerformance,
            )
        }
        val progressiveBlurTitle = stringResource(R.string.progressive_blur)
        row(
            progressiveBlurTitle, "blur", "status bar", "top",
            divided = false,
            visible = liquidGlass && glassAvailable,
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
    val canvasOverCellular by AppSettings.canvasOverCellular.collectAsStateWithLifecycle()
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
                subtitle = playerTheme.description(),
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
                subtitle = stringResource(R.string.player_controls_animation_subtitle),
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
        row(animatedCoverArtTitle, "canvas", "video", "spotify") {
            SettingsRow(
                icon = SfIcons.Animation,
                title = animatedCoverArtTitle,
                subtitle = stringResource(R.string.animated_cover_art_subtitle),
                trailing = {
                    IosSwitch(
                        checked = animatedCanvas,
                        onCheckedChange = AppSettings::setAnimatedCanvas,
                    )
                },
                onClick = { AppSettings.setAnimatedCanvas(!animatedCanvas) },
            )
        }
        val coverCellularTitle = stringResource(R.string.animated_cover_cellular)
        row(
            coverCellularTitle, "canvas", "cellular",
            divided = false,
            visible = animatedCanvas,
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
            visible = animatedCanvas,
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
                subtitle = stringResource(R.string.blur_unfocused_lyrics_subtitle),
                trailing = {
                    IosSwitch(
                        checked = lyricsBlur,
                        onCheckedChange = AppSettings::setLyricsBlur,
                    )
                },
                onClick = { AppSettings.setLyricsBlur(!lyricsBlur) },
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
