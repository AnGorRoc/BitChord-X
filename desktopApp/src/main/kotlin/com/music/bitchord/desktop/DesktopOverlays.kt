package com.music.bitchord.desktop

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector
import com.music.bitchord.ui.icons.BitChordIcons

/**
 * Which of the app's dialogs, sheets and full-page overlays are showing.
 *
 * One object rather than a score of loose booleans in the app composable. They were nineteen locals
 * that only ever appeared in pairs — a flag and the `if (flag) Dialog(...)` that reads it — and
 * collecting them names the thing they are collectively: what is on top of the page right now.
 */
@Stable
internal class DesktopOverlays {

    /** The signal-chain readout behind the player's quality badge. */
    var pipeline by mutableStateOf(false)

    /** Which device playback is sent to. */
    var audioOutput by mutableStateOf(false)

    /** The party this device is listening with. */
    var listenTogether by mutableStateOf(false)
    var lyricsSources by mutableStateOf(false)
    var songMenu by mutableStateOf(false)
    var downloadManager by mutableStateOf(false)
    var replay by mutableStateOf(false)
    var equalizerDialog by mutableStateOf(false)
    var playlistDialog by mutableStateOf(false)
    var rename by mutableStateOf(false)
    var delete by mutableStateOf(false)
    var reorder by mutableStateOf(false)
    var nowPlaying by mutableStateOf(false)

    /** The cheat sheet dialog listing desktop keyboard shortcuts. */
    var keyboardShortcuts by mutableStateOf(false)

    /**
     * Which page of Settings fills the page area, or none. A place like any other: it goes into
     * the back history, so back from a sub-page lands on Settings and back from Settings on
     * wherever it was opened from.
     */
    var settingsPage by mutableStateOf<DesktopSettingsPage?>(null)

    /**
     * Which category of Settings is currently drilled into, or null for the main settings page.
     */
    var settingsCategory by mutableStateOf<DesktopSettingsCategory?>(null)

    var lastfmLogin by mutableStateOf(false)
    var listenBrainzToken by mutableStateOf(false)
    var discordToken by mutableStateOf(false)
    var accounts by mutableStateOf(false)
    var signIn by mutableStateOf(false)

    /** The column beside the page with the lyrics or the queue in it, or none. */
    var sidePanel by mutableStateOf<DesktopSidePanel?>(null)

    /** Opens [panel] in the column, or puts the column away if [panel] is what it already shows. */
    fun toggleSidePanel(panel: DesktopSidePanel) {
        sidePanel = if (sidePanel == panel) null else panel
    }
}

/**
 * The families the pages are filed under on the main page, as on the phone: what you hear, what
 * you see, what is kept, and the app itself.
 */
internal enum class DesktopSettingsCluster(val titleKey: String, val defaultTitle: String) {
    LISTENING("d_settings_cluster_listening", "Listening"),
    LOOK("d_settings_cluster_look", "Look & player"),
    LIBRARY("d_settings_cluster_library", "Library & data"),
    SYSTEM("system", "System"),
    ;

    fun title(): String = DesktopStrings[titleKey, defaultTitle]
}

/**
 * The pages of Settings, in the order its main page lists them: the phone's map (see its
 * `SettingsCategory`), plus Window for what only a desktop window has. Account, Listen together
 * and Feedback stay on the main page itself.
 */
internal enum class DesktopSettingsCategory(
    val titleKey: String,
    val defaultTitle: String,
    val cluster: DesktopSettingsCluster,
) {
    AUDIO_QUALITY("audio_quality", "Audio quality", DesktopSettingsCluster.LISTENING),
    PLAYBACK("playback", "Playback", DesktopSettingsCluster.LISTENING),
    SOUND("settings_sound", "Sound", DesktopSettingsCluster.LISTENING),
    OUTPUT("settings_output_dac", "Output and DAC", DesktopSettingsCluster.LISTENING),
    APPEARANCE("appearance", "Appearance", DesktopSettingsCluster.LOOK),
    PLAYER("settings_player", "Player", DesktopSettingsCluster.LOOK),
    LYRICS("settings_lyrics", "Lyrics", DesktopSettingsCluster.LOOK),
    EFFECTS_PERFORMANCE("settings_effects_performance", "Effects and performance", DesktopSettingsCluster.LOOK),
    DOWNLOADS("downloads", "Downloads", DesktopSettingsCluster.LIBRARY),
    LOCAL_MUSIC("local_music", "Local Music", DesktopSettingsCluster.LIBRARY),
    STORAGE("storage", "Storage", DesktopSettingsCluster.LIBRARY),
    PRIVACY_DATA("settings_privacy_data", "Privacy and data", DesktopSettingsCluster.LIBRARY),
    WINDOW("d_settings_window", "Window", DesktopSettingsCluster.SYSTEM),
    LANGUAGE("language", "Language", DesktopSettingsCluster.SYSTEM),
    ADVANCED("advanced_options", "Advanced options", DesktopSettingsCluster.SYSTEM),
    ;

    /** A few of the settings inside, named under the page so the list says what it holds. */
    val preview: List<String>
        get() = when (this) {
            AUDIO_QUALITY -> listOf(
                DesktopStrings["on_wifi", "On Wi-Fi"],
                DesktopStrings["data_saver", "Data-Saver"],
                DesktopStrings["offline_mode", "Offline mode"],
            )
            PLAYBACK -> listOf(
                DesktopStrings["crossfade", "Crossfade"],
                DesktopStrings["automix", "Automix"],
                DesktopStrings["skip_silence", "Skip silence"],
            )
            SOUND -> listOf(
                DesktopStrings["equalizer", "Equalizer"],
                DesktopStrings["spatial_audio", "Spatial audio"],
            )
            OUTPUT -> listOf(
                DesktopStrings["bit_perfect_output", "Bit-perfect output"],
                DesktopStrings["output_precision", "Output precision"],
            )
            APPEARANCE -> listOf(DesktopStrings["theme", "Theme"], DesktopStrings["font", "Font"])
            PLAYER -> listOf(
                DesktopStrings["animated_cover_art", "Animated cover art"],
                DesktopStrings["show_nerd_stats", "Show stats for nerds"],
            )
            LYRICS -> listOf(
                DesktopStrings["synced_lyrics", "Synced lyrics"],
                DesktopStrings["lyrics_sources", "Lyrics sources"],
                DesktopStrings["translation_language", "Translation language"],
            )
            EFFECTS_PERFORMANCE -> listOf(
                DesktopStrings["liquid_glass", "Liquid Glass"],
                DesktopStrings["reduce_animation", "Reduce animation"],
            )
            DOWNLOADS -> listOf(DesktopStrings["download_quality", "Download quality"])
            LOCAL_MUSIC -> listOf(
                DesktopStrings["local_music_folder", "Local music folder"],
                DesktopStrings["filter_non_music_audio", "Filter non-music audio"],
            )
            STORAGE -> listOf(DesktopStrings["song_cache_limit", "Song cache limit"])
            PRIVACY_DATA -> listOf(DesktopStrings["export_data", "Export data"], DesktopStrings["replay", "Replay"])
            WINDOW -> listOf(
                DesktopStrings["d_title_bar", "Title bar"],
                DesktopStrings["d_tray_icon", "Tray icon"],
                DesktopStrings["keyboard_shortcuts", "Keyboard shortcuts"],
            )
            LANGUAGE -> listOf(DesktopStrings["app_language", "App language"])
            ADVANCED -> listOf(DesktopStrings["show_nerd_stats", "Show stats for nerds"])
        }.map { it.replace(Regex("""\s*[\[(][^\])]*[\])]"""), "").trim() }

    /** The pages a person who opened this one may have meant instead. */
    val neighbours: List<DesktopSettingsCategory>
        get() = when (this) {
            AUDIO_QUALITY -> listOf(DOWNLOADS, OUTPUT, STORAGE)
            PLAYBACK -> listOf(SOUND, AUDIO_QUALITY, PLAYER)
            SOUND -> listOf(PLAYBACK, OUTPUT, AUDIO_QUALITY)
            OUTPUT -> listOf(SOUND, AUDIO_QUALITY, PLAYBACK)
            APPEARANCE -> listOf(PLAYER, EFFECTS_PERFORMANCE, WINDOW)
            PLAYER -> listOf(APPEARANCE, LYRICS, EFFECTS_PERFORMANCE)
            LYRICS -> listOf(PLAYER, LANGUAGE, APPEARANCE)
            EFFECTS_PERFORMANCE -> listOf(APPEARANCE, WINDOW, ADVANCED)
            DOWNLOADS -> listOf(STORAGE, AUDIO_QUALITY, LOCAL_MUSIC)
            LOCAL_MUSIC -> listOf(DOWNLOADS, STORAGE, PLAYBACK)
            STORAGE -> listOf(DOWNLOADS, PRIVACY_DATA, LOCAL_MUSIC)
            PRIVACY_DATA -> listOf(STORAGE, WINDOW, ADVANCED)
            WINDOW -> listOf(APPEARANCE, EFFECTS_PERFORMANCE, ADVANCED)
            LANGUAGE -> listOf(LYRICS, APPEARANCE, WINDOW)
            ADVANCED -> listOf(EFFECTS_PERFORMANCE, PRIVACY_DATA, STORAGE)
        }

    fun title(): String = DesktopStrings[titleKey, defaultTitle]

    val icon: ImageVector
        get() = when (this) {
            AUDIO_QUALITY -> Icons.Rounded.GraphicEq
            APPEARANCE -> Icons.Rounded.Palette
            EFFECTS_PERFORMANCE -> BitChordIcons.Performance
            WINDOW -> Icons.Rounded.DesktopWindows
            PLAYER -> Icons.Rounded.PlayCircle
            LYRICS -> Icons.Rounded.Subtitles
            PLAYBACK -> BitChordIcons.Play
            SOUND -> Icons.Rounded.Tune
            OUTPUT -> Icons.Rounded.Headphones
            DOWNLOADS -> BitChordIcons.Download
            STORAGE -> Icons.Rounded.Storage
            LOCAL_MUSIC -> BitChordIcons.Library
            PRIVACY_DATA -> Icons.Rounded.BarChart
            LANGUAGE -> Icons.Rounded.Language
            ADVANCED -> Icons.Rounded.Code
        }
}

/**
 * Settings and the pages its rows lead to. Only the screens are here; the short prompts behind them
 * — a sign-in, a token, a source's address — stay cards over the page, as Android's alerts do.
 */
internal enum class DesktopSettingsPage {
    MAIN,
    EQUALIZER,
    AUDIO_OUTPUT,
    LISTEN_TOGETHER,
    LYRICS_SOURCES,
    TRANSLATION_LANGUAGE,
    SPOTIFY_CANVAS,
    INTEGRATIONS,
    LICENSES,
    /** Bug reports and ideas, and the developer's answers. */
    FEEDBACK,
    /** Appearance → Theme: every colour theme, tried on before it is put on. */
    COLOR_THEMES,
    /** Making or changing a theme of one's own; which one is [DesktopThemeEditorRequest]'s. */
    COLOR_THEME_EDITOR,
}
