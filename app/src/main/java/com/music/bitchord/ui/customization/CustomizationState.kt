package com.music.bitchord.ui.customization

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.music.bitchord.data.settings.AppFont
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.data.settings.LastPlayerScreen
import com.music.bitchord.data.settings.PlayerTheme
import com.music.bitchord.data.settings.ThemeMode
import com.music.bitchord.ui.easteregg.ViceEasterEgg

enum class CustomizationSection {
    THEME,
    HOME_DETAIL,
    BARS_MINI,
    PLAYER,
    LYRICS_QUEUE,
    EFFECTS,
}

enum class CustomizationViewportMode {
    /** Modal sits over the app with upward rounded corners. */
    OVERLAY,

    /** App viewport lifts upward with bottom corners matching the physical screen radius. */
    LIFT,
}

enum class CustomizationDetent {
    MINIMIZED,
    COMPACT,
    MEDIUM,
    EXPANDED,
}

enum class CustomizationPreviewTarget {
    CURRENT,
    HOME,
    DETAIL,
    PLAYER_MAIN,
    PLAYER_LYRICS,
    PLAYER_QUEUE,
}

/**
 * Transactional snapshot of every visual preference managed by Personalization.
 * Captured when the user opens Personalization and restored verbatim if they
 * choose to discard their changes.
 */
data class CustomizationSnapshot(
    val themeMode: ThemeMode,
    val colorThemeId: String,
    val viceTheme: Boolean,
    val tintWithNowPlaying: Boolean,
    val appFont: AppFont,
    val showNavLabels: Boolean,
    val collapseBarsOnScroll: Boolean,
    val showExploreTab: Boolean,
    val squareVideoThumbnails: Boolean,
    val fullBleedDetailArtwork: Boolean,
    val hideRecents: Boolean,
    val hideHomeVideos: Boolean,
    val hideTopPicks: Boolean,
    val hideHomeMoods: Boolean,
    val liquidGlass: Boolean,
    val glassPerformance: Boolean,
    val progressiveBlur: Boolean,
    val reduceDynamicBlur: Boolean,
    val disableBlendEffects: Boolean,
    val reduceAnimation: Boolean,
    val playerTheme: PlayerTheme,
    val modernPlayerStyle: Boolean,
    val classicPlayerControls: Boolean,
    val spotifyPlayerControls: Boolean,
    val classicMiniPlayerControls: Boolean,
    val fullBleedArtwork: Boolean,
    val animatedCanvas: Boolean,
    val disableSpotifyCanvas: Boolean,
    val prioritizeSpotifyCanvas: Boolean,
    val spotifyCanvasAutoHide: Boolean,
    val signatureApiEnabled: Boolean,
    val hideStatusBarInPlayer: Boolean,
    val hideVolumeBar: Boolean,
    val showQueueHistory: Boolean,
    val showTotalDuration: Boolean,
    val hideSongStatus: Boolean,
    val showListenTogetherButton: Boolean,
    val showBestPart: Boolean,
    val showNerdStats: Boolean,
    val syncedLyrics: Boolean,
    val lyricAboveScrubber: Boolean,
    val lyricsBlur: Boolean,
    val autoMixArtTransition: Boolean,
    val autoMixMiniPlayerTransition: Boolean,
    val lastPlayerScreen: LastPlayerScreen,
) {
    fun hasChanges(): Boolean = capture() != this

    fun restore(context: Context) {
        AppSettings.setThemeMode(themeMode)
        if (viceTheme != AppSettings.viceTheme.value) {
            if (viceTheme) ViceEasterEgg.turnOn(context) else ViceEasterEgg.turnOff(context)
        }
        AppSettings.setColorTheme(colorThemeId)
        AppSettings.setTintWithNowPlaying(tintWithNowPlaying)
        AppSettings.setAppFont(appFont)
        AppSettings.setShowNavLabels(showNavLabels)
        AppSettings.setCollapseBarsOnScroll(collapseBarsOnScroll)
        AppSettings.setShowExploreTab(showExploreTab)
        AppSettings.setSquareVideoThumbnails(squareVideoThumbnails)
        AppSettings.setFullBleedDetailArtwork(fullBleedDetailArtwork)
        AppSettings.setHideRecents(hideRecents)
        AppSettings.setHideHomeVideos(hideHomeVideos)
        AppSettings.setHideTopPicks(hideTopPicks)
        AppSettings.setHideHomeMoods(hideHomeMoods)
        AppSettings.setLiquidGlass(liquidGlass)
        AppSettings.setGlassPerformance(glassPerformance)
        AppSettings.setProgressiveBlur(progressiveBlur)
        AppSettings.setReduceDynamicBlur(reduceDynamicBlur)
        AppSettings.setDisableBlendEffects(disableBlendEffects)
        AppSettings.setReduceAnimation(reduceAnimation)
        AppSettings.setPlayerTheme(playerTheme)
        AppSettings.setModernPlayerStyle(modernPlayerStyle)
        AppSettings.setClassicPlayerControls(classicPlayerControls)
        AppSettings.setSpotifyPlayerControls(spotifyPlayerControls)
        AppSettings.setClassicMiniPlayerControls(classicMiniPlayerControls)
        AppSettings.setFullBleedArtwork(fullBleedArtwork)
        AppSettings.setAnimatedCanvas(animatedCanvas)
        AppSettings.setDisableSpotifyCanvas(disableSpotifyCanvas)
        AppSettings.setPrioritizeSpotifyCanvas(prioritizeSpotifyCanvas)
        AppSettings.setSpotifyCanvasAutoHide(spotifyCanvasAutoHide)
        AppSettings.setSignatureApiEnabled(signatureApiEnabled)
        AppSettings.setHideStatusBarInPlayer(hideStatusBarInPlayer)
        AppSettings.setHideVolumeBar(hideVolumeBar)
        AppSettings.setShowQueueHistory(showQueueHistory)
        AppSettings.setShowTotalDuration(showTotalDuration)
        AppSettings.setHideSongStatus(hideSongStatus)
        AppSettings.setShowListenTogetherButton(showListenTogetherButton)
        AppSettings.setShowBestPart(showBestPart)
        AppSettings.setShowNerdStats(showNerdStats)
        AppSettings.setSyncedLyrics(syncedLyrics)
        AppSettings.setLyricAboveScrubber(lyricAboveScrubber)
        AppSettings.setLyricsBlur(lyricsBlur)
        AppSettings.setAutoMixArtTransition(autoMixArtTransition)
        AppSettings.setAutoMixMiniPlayerTransition(autoMixMiniPlayerTransition)
        AppSettings.setLastPlayerScreen(lastPlayerScreen)
    }

    companion object {
        fun capture(): CustomizationSnapshot {
            val autoMixArt = AppSettings.autoMixArtwork.value
            return CustomizationSnapshot(
                themeMode = AppSettings.themeMode.value,
                colorThemeId = AppSettings.colorThemeId.value,
                viceTheme = AppSettings.viceTheme.value,
                tintWithNowPlaying = AppSettings.tintWithNowPlaying.value,
                appFont = AppSettings.appFont.value,
                showNavLabels = AppSettings.showNavLabels.value,
                collapseBarsOnScroll = AppSettings.collapseBarsOnScroll.value,
                showExploreTab = AppSettings.showExploreTab.value,
                squareVideoThumbnails = AppSettings.squareVideoThumbnails.value,
                fullBleedDetailArtwork = AppSettings.fullBleedDetailArtwork.value,
                hideRecents = AppSettings.hideRecents.value,
                hideHomeVideos = AppSettings.hideHomeVideos.value,
                hideTopPicks = AppSettings.hideTopPicks.value,
                hideHomeMoods = AppSettings.hideHomeMoods.value,
                liquidGlass = AppSettings.liquidGlass.value,
                glassPerformance = AppSettings.glassPerformance.value,
                progressiveBlur = AppSettings.progressiveBlur.value,
                reduceDynamicBlur = AppSettings.reduceDynamicBlur.value,
                disableBlendEffects = AppSettings.disableBlendEffects.value,
                reduceAnimation = AppSettings.reduceAnimation.value,
                playerTheme = AppSettings.playerTheme.value,
                modernPlayerStyle = AppSettings.modernPlayerStyle.value,
                classicPlayerControls = AppSettings.classicPlayerControls.value,
                spotifyPlayerControls = AppSettings.spotifyPlayerControls.value,
                classicMiniPlayerControls = AppSettings.classicMiniPlayerControls.value,
                fullBleedArtwork = AppSettings.fullBleedArtwork.value,
                animatedCanvas = AppSettings.animatedCanvas.value,
                disableSpotifyCanvas = AppSettings.disableSpotifyCanvas.value,
                prioritizeSpotifyCanvas = AppSettings.prioritizeSpotifyCanvas.value,
                spotifyCanvasAutoHide = AppSettings.spotifyCanvasAutoHide.value,
                signatureApiEnabled = AppSettings.signatureApiEnabled.value,
                hideStatusBarInPlayer = AppSettings.hideStatusBarInPlayer.value,
                hideVolumeBar = AppSettings.hideVolumeBar.value,
                showQueueHistory = AppSettings.showQueueHistory.value,
                showTotalDuration = AppSettings.showTotalDuration.value,
                hideSongStatus = AppSettings.hideSongStatus.value,
                showListenTogetherButton = AppSettings.showListenTogetherButton.value,
                showBestPart = AppSettings.showBestPart.value,
                showNerdStats = AppSettings.showNerdStats.value,
                syncedLyrics = AppSettings.syncedLyrics.value,
                lyricAboveScrubber = AppSettings.lyricAboveScrubber.value,
                lyricsBlur = AppSettings.lyricsBlur.value,
                autoMixArtTransition = autoMixArt.artTransition,
                autoMixMiniPlayerTransition = autoMixArt.miniPlayerTransition,
                lastPlayerScreen = AppSettings.lastPlayerScreen.value,
            )
        }
    }
}

@Stable
class CustomizationController {
    var isOpen by mutableStateOf(false)
        private set

    /** True while a dedicated sub-screen like ThemeEditor is open from Personalization. */
    var pausedForSubscreen by mutableStateOf(false)
        private set

    var activeSection by mutableStateOf(CustomizationSection.THEME)
        private set

    var detent by mutableStateOf(CustomizationDetent.MEDIUM)
        private set

    var lastOpenDetent by mutableStateOf(CustomizationDetent.MEDIUM)
        private set

    var viewportMode by mutableStateOf(CustomizationViewportMode.OVERLAY)
        private set

    /** Approximate height from the bottom edge of the app to keep visible in LIFT mode. */
    var targetAnchorFromBottomDp by mutableFloatStateOf(140f)
        private set

    var previewTarget by mutableStateOf(CustomizationPreviewTarget.HOME)
        private set

    var showExitConfirmDialog by mutableStateOf(false)

    /** Allows previewing the collapsed inline bar state while tuning Bars & MiniPlayer. */
    var simulateCompactBars by mutableStateOf(false)

    /** Incremented when user changes a setting so hasUnsavedChanges recomposes reactively. */
    var changeRevision by mutableIntStateOf(0)
        private set

    /** Incremented to auto-run a brief animation demo on the live Player transport controls. */
    var playerControlsDemoTick by mutableIntStateOf(0)
        private set

    /** Incremented to auto-run a brief animation demo on the live MiniPlayer controls. */
    var miniPlayerDemoTick by mutableIntStateOf(0)
        private set

    fun triggerPlayerControlsDemo() {
        playerControlsDemoTick++
    }

    fun triggerMiniPlayerDemo() {
        miniPlayerDemoTick++
    }

    private var snapshot: CustomizationSnapshot? = null

    val isVisible: Boolean
        get() = isOpen && !pausedForSubscreen

    val hasUnsavedChanges: Boolean
        get() {
            // Read changeRevision so Compose observes mutations triggered from controls.
            @Suppress("UNUSED_VARIABLE")
            val rev = changeRevision
            return snapshot?.hasChanges() == true
        }

    fun notifyChanged() {
        changeRevision++
    }

    fun open(initialSection: CustomizationSection = CustomizationSection.THEME) {
        snapshot = CustomizationSnapshot.capture()
        changeRevision = 0
        showExitConfirmDialog = false
        pausedForSubscreen = false
        simulateCompactBars = false
        detent = CustomizationDetent.MEDIUM
        lastOpenDetent = CustomizationDetent.MEDIUM
        selectSection(initialSection)
        isOpen = true
    }

    fun pauseForSubscreen() {
        if (isOpen) pausedForSubscreen = true
    }

    fun resumeFromSubscreen() {
        if (isOpen) {
            pausedForSubscreen = false
            changeRevision++
        }
    }

    fun selectSection(section: CustomizationSection) {
        activeSection = section
        if (section != CustomizationSection.BARS_MINI) {
            simulateCompactBars = false
        }
        when (section) {
            CustomizationSection.THEME -> {
                previewTarget = CustomizationPreviewTarget.HOME
                viewportMode = CustomizationViewportMode.OVERLAY
                targetAnchorFromBottomDp = 120f
            }
            CustomizationSection.HOME_DETAIL -> {
                previewTarget = CustomizationPreviewTarget.HOME
                viewportMode = CustomizationViewportMode.OVERLAY
                targetAnchorFromBottomDp = 120f
            }
            CustomizationSection.BARS_MINI -> {
                previewTarget = CustomizationPreviewTarget.HOME
                viewportMode = CustomizationViewportMode.LIFT
                targetAnchorFromBottomDp = 172f
            }
            CustomizationSection.PLAYER -> {
                previewTarget = CustomizationPreviewTarget.PLAYER_MAIN
                viewportMode = CustomizationViewportMode.OVERLAY
                targetAnchorFromBottomDp = 240f
                AppSettings.setLastPlayerScreen(LastPlayerScreen.MAIN)
            }
            CustomizationSection.LYRICS_QUEUE -> {
                previewTarget = CustomizationPreviewTarget.PLAYER_LYRICS
                viewportMode = CustomizationViewportMode.OVERLAY
                targetAnchorFromBottomDp = 160f
                AppSettings.setLastPlayerScreen(LastPlayerScreen.LYRICS)
            }
            CustomizationSection.EFFECTS -> {
                previewTarget = CustomizationPreviewTarget.HOME
                viewportMode = CustomizationViewportMode.LIFT
                targetAnchorFromBottomDp = 148f
            }
        }
    }

    fun focusSetting(
        mode: CustomizationViewportMode,
        target: CustomizationPreviewTarget? = null,
        anchorFromBottomDp: Float = 160f,
    ) {
        viewportMode = mode
        targetAnchorFromBottomDp = anchorFromBottomDp
        if (target != null) {
            previewTarget = target
            when (target) {
                CustomizationPreviewTarget.PLAYER_MAIN -> AppSettings.setLastPlayerScreen(LastPlayerScreen.MAIN)
                CustomizationPreviewTarget.PLAYER_LYRICS -> AppSettings.setLastPlayerScreen(LastPlayerScreen.LYRICS)
                CustomizationPreviewTarget.PLAYER_QUEUE -> AppSettings.setLastPlayerScreen(LastPlayerScreen.QUEUE)
                else -> Unit
            }
        }
        notifyChanged()
    }

    fun updateDetent(next: CustomizationDetent) {
        if (next != CustomizationDetent.MINIMIZED) {
            lastOpenDetent = next
        }
        detent = next
    }

    fun minimize() {
        if (detent != CustomizationDetent.MINIMIZED) {
            lastOpenDetent = detent
            detent = CustomizationDetent.MINIMIZED
        }
    }

    fun restoreFromMinimized() {
        detent = lastOpenDetent
    }

    fun requestClose(): Boolean {
        if (!isOpen) return false
        if (hasUnsavedChanges) {
            showExitConfirmDialog = true
            return false
        }
        finishClose()
        return true
    }

    fun confirmSaveAndClose() {
        showExitConfirmDialog = false
        finishClose()
    }

    fun discardAndClose(context: Context) {
        showExitConfirmDialog = false
        snapshot?.restore(context)
        finishClose()
    }

    private fun finishClose() {
        isOpen = false
        pausedForSubscreen = false
        simulateCompactBars = false
        snapshot = null
        changeRevision = 0
    }
}

@Composable
fun rememberCustomizationController(): CustomizationController = remember { CustomizationController() }
