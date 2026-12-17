package com.music.bitchord.desktop

import androidx.compose.runtime.CompositionLocalProvider
import com.music.bitchord.ui.player.PlayerPlatform
import com.music.bitchord.data.DebugLog
import com.music.bitchord.data.TrackLog
import com.music.bitchord.data.innertube.InnerTubeXResolver
import com.music.bitchord.data.innertube.StreamResolver
import com.music.bitchord.data.innertube.potoken.PoTokenGenerator
import com.music.bitchord.data.lyrics.LyricsTranslation
import com.music.bitchord.data.spotify.SpotifyLibrary
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import bitchord.desktopapp.generated.resources.Res
import bitchord.desktopapp.generated.resources.logo
import java.awt.Dimension
import java.awt.Graphics2D
import java.awt.Rectangle
import java.awt.RenderingHints
import java.awt.Toolkit
import java.awt.event.ComponentAdapter
import java.awt.event.ComponentEvent
import java.awt.image.BufferedImage
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.skia.Data
import org.jetbrains.skia.Surface
import org.jetbrains.skia.svg.SVGDOM

fun main() {
    // Ensure only one instance of BitChord runs at a time.
    // If an instance is already running, notify it to restore/focus its window and exit immediately.
    if (!DesktopSingleInstance.acquireOrNotify()) {
        return
    }

    // Before any WebView exists, so the sign-in window can start over with an empty jar.
    DesktopWebCookies.install()
    DesktopWindowVisibility.install()
    // The player is the phone's, from the shared UI module; this is what it reads underneath.
    PlayerPlatform.install(DesktopPlayerHost)
    com.music.bitchord.ui.AppUi.install(DesktopAppUiHost)
    // The data layer both apps share logs through here, and keeps translated
    // lyrics beside the rest of the desktop's cache.
    DebugLog.sink = DebugLog.Sink { level, tag, message, error ->
        DesktopTrackLog.log("$tag/$level: $message" + (error?.let { " (${it.message})" } ?: ""))
    }
    LyricsTranslation.cacheDir = DesktopMediaCache.directory.toFile()
    // The Spotify library both apps share, on the tokens the web player mints in JavaFX.
    SpotifyLibrary.auth = SpotifyLibrary.Auth {
        DesktopSpotifyToken.accessToken()?.let { SpotifyLibrary.Tokens(it, DesktopSpotifyToken.clientToken()) }
    }
    // Desktop follows its own language picker (zh-Hant / zh-Hans preserved).
    com.music.bitchord.data.innertube.Innertube.appLanguage = { DesktopStrings.resolvedTag() }
    // YouTube playback is the phone's StreamResolver over InnerTubeX, with BotGuard PoTokens
    // minted in JavaFX's WebView where the phone uses Android's.
    TrackLog.echo = { level, tag, message, error ->
        DesktopTrackLog.log("$tag/$level: $message" + (error?.let { " (${it.message})" } ?: ""))
    }
    StreamResolver.maxKbps = {
        DesktopStreamClient.ceiling.get() ?: DesktopSourceRegistry.ceiling(null).maxKbps
    }
    InnerTubeXResolver.init(
        filesDir = DesktopMediaCache.directory.toFile(),
        store = DesktopInnerTubeXStore,
        poTokenProvider = PoTokenGenerator(
            createMinter = { DesktopPoTokenWebView.getNewPoTokenGenerator() },
            available = { DesktopPoTokenWebView.available },
        ).asTokenProvider(),
    )
    // The public "apps open right now" count; see Presence.
    DesktopPresence.install()
    // Bug reports and ideas, and the developer's answers; see FeedbackCenter.
    DesktopFeedback.install()
    // Settled before the window opens, so a light theme does not flash dark first.
    com.music.bitchord.ui.theme.DesktopUiTheme.dark = when (DesktopAppearanceSettings.themeMode.value) {
        DesktopThemeMode.DARK -> true
        DesktopThemeMode.LIGHT -> false
        DesktopThemeMode.SYSTEM -> DesktopSystemTheme.isDark()
    }
    desktopMain()
    kotlin.system.exitProcess(0)
}

private fun desktopMain() = application {
    val persistence = remember { DesktopPersistence() }
    val savedX = remember { persistence.int("window_x", -1) }
    val savedY = remember { persistence.int("window_y", -1) }
    val hasSavedPosition = savedX >= 0 && savedY >= 0
    // What the screen can show, so a size saved on a bigger monitor (or a scale that has since
    // changed) never opens a window whose bottom and right edges sit off the display.
    val workArea = remember { primaryWorkAreaDp() }
    val savedWidth = remember {
        (if (hasSavedPosition) persistence.int("window_width", MIN_WINDOW_WIDTH_DP.toInt()) else MIN_WINDOW_WIDTH_DP.toInt())
            .coerceAtLeast(MIN_WINDOW_WIDTH_DP.toInt())
            .coerceAtMost(workArea?.first?.coerceAtLeast(MIN_WINDOW_WIDTH_DP.toInt()) ?: Int.MAX_VALUE).dp
    }
    val savedHeight = remember {
        (if (hasSavedPosition) persistence.int("window_height", MIN_WINDOW_HEIGHT_DP.toInt()) else MIN_WINDOW_HEIGHT_DP.toInt())
            .coerceAtLeast(MIN_WINDOW_HEIGHT_DP.toInt())
            .coerceAtMost(workArea?.second?.coerceAtLeast(MIN_WINDOW_HEIGHT_DP.toInt()) ?: Int.MAX_VALUE).dp
    }
    val savedPlacement = remember {
        if (persistence.boolean("window_maximized", false)) {
            WindowPlacement.Maximized
        } else {
            WindowPlacement.Floating
        }
    }
    val initialPosition = remember {
        if (hasSavedPosition) {
            // Pulled back inside the work area when the size had to shrink or the monitor changed.
            val maxX = ((workArea?.first ?: Int.MAX_VALUE) - savedWidth.value.toInt()).coerceAtLeast(0)
            val maxY = ((workArea?.second ?: Int.MAX_VALUE) - savedHeight.value.toInt()).coerceAtLeast(0)
            WindowPosition(savedX.coerceAtMost(maxX).dp, savedY.coerceAtMost(maxY).dp)
        } else {
            WindowPosition(Alignment.Center)
        }
    }
    // Closing puts the window away rather than ending the process, while there is a tray icon to
    // bring it back from — see [DesktopWindowVisibility].
    val visible by DesktopWindowVisibility.visible.collectAsState()
    val state = rememberWindowState(
        placement = savedPlacement,
        position = initialPosition,
        size = DpSize(savedWidth, savedHeight),
    )
    LaunchedEffect(visible) {
        if (visible && state.isMinimized) {
            state.isMinimized = false
        }
    }
    // Hoisted so the player can fill the screen and the caption buttons can maximize — see
    // [DesktopWindowMode]. Fullscreen on Windows is a native borderless window that covers the
    // taskbar, so it needs no placement change here; only ordinary maximize does.
    val placement by DesktopWindowMode.placement.collectAsState()
    val fullScreen by DesktopWindowMode.fullScreen.collectAsState()
    val maximized by DesktopWindowMode.maximized.collectAsState()
    LaunchedEffect(maximized) {
        if (DesktopPlatform.isMac) {
            DesktopMacFrame.updateCornerRadius(maximized)
        }
    }
    Window(
        onCloseRequest = { if (DesktopWindowVisibility.onCloseRequest()) exitApplication() },
        visible = visible,
        title = "BitChord",
        icon = painterResource(Res.drawable.logo),
        state = state,
        // No system title bar on macOS, where the application draws its own instead — see
        // [DesktopWindowChrome]. Windows and Linux use the system's native window frame.
        undecorated = DesktopPlatform.drawsOwnWindowFrame,
        // For Mica and Acrylic behind the sidebar and top bar: only a transparent window lets
        // DWM's material show through the chrome. Fixed at creation, so it is on wherever the
        // material is possible and the chosen one can be switched live — see [DesktopWindowBackdrop].
        transparent = DesktopWindowBackdrop.available && DesktopPlatform.drawsOwnWindowFrame,
        resizable = true,
    ) {
        val composeWindow = window
        val openingSize = remember { state.size }
        fun applyWorkAreaMaximizedBounds() {
            if (!DesktopPlatform.drawsOwnWindowFrame || !DesktopPlatform.isWindows) return
            val config = composeWindow.graphicsConfiguration ?: return
            val screen = config.bounds
            val insets = Toolkit.getDefaultToolkit().getScreenInsets(config)
            composeWindow.maximizedBounds = Rectangle(
                screen.x + insets.left,
                screen.y + insets.top,
                screen.width - insets.left - insets.right,
                screen.height - insets.top - insets.bottom,
            )
        }
        LaunchedEffect(state) {
            snapshotFlow { state.placement }.collect { currentPlacement ->
                if (currentPlacement == WindowPlacement.Maximized) {
                    applyWorkAreaMaximizedBounds()
                }
                DesktopWindowMode.adopt(currentPlacement)
                persistence.saveBoolean("window_maximized", currentPlacement == WindowPlacement.Maximized)
            }
        }
        LaunchedEffect(placement, fullScreen) {
            if (DesktopPlatform.isWindows && DesktopPlatform.drawsOwnWindowFrame && DesktopWindowsFrame.available) {
                if (fullScreen) {
                    if (!DesktopWindowsFrame.setFullscreen(true)) {
                        state.placement = WindowPlacement.Fullscreen
                    }
                    return@LaunchedEffect
                } else if (DesktopWindowsFrame.isFullscreenActive) {
                    DesktopWindowsFrame.setFullscreen(false)
                }
            }
            if (placement == WindowPlacement.Maximized) {
                applyWorkAreaMaximizedBounds()
            }
            if (placement != WindowPlacement.Fullscreen || !DesktopPlatform.isWindows) {
                state.placement = placement
            }
        }
        LaunchedEffect(composeWindow) {
            runCatching {
                val icons = withContext(Dispatchers.IO) { buildSmoothWindowIcons() }
                if (icons.isNotEmpty()) composeWindow.iconImages = icons
            }
            applyWorkAreaMaximizedBounds()
            val componentListener = object : ComponentAdapter() {
                override fun componentResized(e: ComponentEvent) = saveBounds()
                override fun componentMoved(e: ComponentEvent) = saveBounds()
                private fun saveBounds() {
                    if (state.placement == WindowPlacement.Floating && !state.isMinimized) {
                        val transform = composeWindow.graphicsConfiguration.defaultTransform
                        val scaleX = transform.scaleX
                        val scaleY = transform.scaleY
                        val w = (composeWindow.width / scaleX).toInt()
                        val h = (composeWindow.height / scaleY).toInt()
                        val x = (composeWindow.x / scaleX).toInt()
                        val y = (composeWindow.y / scaleY).toInt()
                        if (w >= MIN_WINDOW_WIDTH_DP.toInt() && h >= MIN_WINDOW_HEIGHT_DP.toInt()) {
                            persistence.saveInt("window_width", w)
                            persistence.saveInt("window_height", h)
                        }
                        if (x >= 0 && y >= 0) {
                            persistence.saveInt("window_x", x)
                            persistence.saveInt("window_y", y)
                        }
                    }
                }
            }
            composeWindow.addComponentListener(componentListener)
            DesktopWindowVisibility.attachWindow(composeWindow)
            if (DesktopPlatform.isWindows && !DesktopPlatform.drawsOwnWindowFrame) {
                DesktopWindowsTheme.updateTitleBar(composeWindow)
            }
            // AWT's default is white, and it is what shows for the frame or two a moved or resized
            // window takes to repaint: a white band along its edges.
            // Not over a transparent window, whose clear background is what the material shows
            // through; DWM moves that window, so there is no band to hide.
            if (!DesktopWindowBackdrop.available || !DesktopPlatform.drawsOwnWindowFrame) {
                val edge = if (com.music.bitchord.ui.theme.DesktopUiTheme.dark) java.awt.Color.BLACK else java.awt.Color.WHITE
                composeWindow.background = edge
                composeWindow.contentPane.background = edge
            } else {
                composeWindow.background = java.awt.Color(0, 0, 0, 0)
                composeWindow.contentPane.background = java.awt.Color(0, 0, 0, 0)
                (composeWindow.contentPane as? javax.swing.JComponent)?.isOpaque = false
                composeWindow.rootPane.isOpaque = false
            }
            // AWT measures this in device pixels while Compose's window state is in dp. Keeping
            // the scale in the conversion makes the usable minimum consistent on every display.
            val transform = composeWindow.graphicsConfiguration.defaultTransform
            composeWindow.minimumSize = Dimension(
                (MIN_WINDOW_WIDTH_DP * transform.scaleX).roundToInt(),
                (MIN_WINDOW_HEIGHT_DP * transform.scaleY).roundToInt(),
            )
            // Setting AWT's minimum during the first composition can resize the native peer to
            // that minimum without updating Compose's state. Compose would then keep laying out a
            // 1220dp surface inside a 900dp window, cropping the right edge and putting its resize
            // boundary off-screen until a maximize/restore cycle synchronised the two. Re-assert
            // the requested opening size on the native peer so both layers start in agreement.
            composeWindow.size = Dimension(
                (openingSize.width.value * transform.scaleX).roundToInt(),
                (openingSize.height.value * transform.scaleY).roundToInt(),
            )
            if (DesktopPlatform.isWindows) {
                DesktopWindowsThumbar.attach(composeWindow)
            }
            if (DesktopPlatform.isWindows && DesktopPlatform.drawsOwnWindowFrame && DesktopWindowsFrame.install(composeWindow)) {
                DesktopWindowBackdrop.apply()
            } else if (DesktopPlatform.isMac && DesktopMacFrame.install(composeWindow)) {
                DesktopWindowBackdrop.apply()
            }
        }
        val actions = remember {
            DesktopWindowActions(
                minimize = {
                    if (DesktopPlatform.drawsOwnWindowFrame && DesktopWindowsFrame.minimize()) return@DesktopWindowActions
                    state.isMinimized = true
                },
                toggleMaximize = {
                    if (DesktopPlatform.drawsOwnWindowFrame && DesktopWindowsFrame.toggleMaximize()) return@DesktopWindowActions
                    // An undecorated AWT window otherwise maximizes to the monitor bounds on
                    // Windows when the native frame bridge is unavailable. Give AWT the
                    // monitor's usable work area before Compose switches the placement.
                    if (DesktopPlatform.drawsOwnWindowFrame && DesktopPlatform.isWindows && !DesktopWindowMode.maximized.value) {
                        val screen = composeWindow.graphicsConfiguration.bounds
                        val insets = Toolkit.getDefaultToolkit().getScreenInsets(
                            composeWindow.graphicsConfiguration,
                        )
                        composeWindow.maximizedBounds = Rectangle(
                            screen.x + insets.left,
                            screen.y + insets.top,
                            screen.width - insets.left - insets.right,
                            screen.height - insets.top - insets.bottom,
                        )
                    }
                    DesktopWindowMode.toggleMaximized()
                },
                // The same door the system's close button went through, so the tray keeps the
                // process alive exactly as it did before.
                close = { if (DesktopWindowVisibility.onCloseRequest()) exitApplication() },
            )
        }
        CompositionLocalProvider(
            LocalDesktopWindowActions provides actions,
            LocalDesktopWindowScope provides this,
            com.music.bitchord.ui.player.LocalFloatingPanelSurface provides DesktopFloatingGlass,
        ) {
            BitChordDesktopApp()
        }
    }
}

/** The primary screen's usable size (taskbar excluded) in the same units the window state uses. */
private fun primaryWorkAreaDp(): Pair<Int, Int>? = runCatching {
    val config = java.awt.GraphicsEnvironment.getLocalGraphicsEnvironment().defaultScreenDevice.defaultConfiguration
    val insets = Toolkit.getDefaultToolkit().getScreenInsets(config)
    val bounds = config.bounds
    // AWT reports pixels; the window state is in dp.
    val scale = config.defaultTransform
    ((bounds.width - insets.left - insets.right) / scale.scaleX).toInt() to
        ((bounds.height - insets.top - insets.bottom) / scale.scaleY).toInt()
}.getOrNull()

private const val MIN_WINDOW_WIDTH_DP = 900.0
private const val MIN_WINDOW_HEIGHT_DP = 600.0

/**
 * Renders `logo.svg` at high resolution via Skia SVGDOM and progressively downscales with
 * bicubic anti-aliasing into every standard Windows taskbar / Alt-Tab icon size so edges never
 * look jagged on 100%-200% DPI displays.
 */
private suspend fun buildSmoothWindowIcons(): List<BufferedImage> {
    val bytes = Res.readBytes("drawable/logo.svg")
    val dom = SVGDOM(Data.makeFromBytes(bytes))
    val baseSize = 512
    val surface = Surface.makeRasterN32Premul(baseSize, baseSize)
    try {
        val canvas = surface.canvas
        val rootSize = dom.root?.let { it.width.value to it.height.value }
        if (rootSize != null && rootSize.first > 0f && rootSize.second > 0f) {
            canvas.scale(baseSize / rootSize.first, baseSize / rootSize.second)
        } else {
            dom.setContainerSize(baseSize.toFloat(), baseSize.toFloat())
        }
        dom.render(canvas)
        val snapshot = surface.makeImageSnapshot()
        val pixels = IntArray(baseSize * baseSize)
        val bitmap = org.jetbrains.skia.Bitmap()
        bitmap.allocN32Pixels(baseSize, baseSize)
        snapshot.readPixels(bitmap, 0, 0)
        val rawBytes = bitmap.readPixels() ?: return emptyList()
        for (i in pixels.indices) {
            val o = i * 4
            val b = rawBytes[o].toInt() and 0xFF
            val g = rawBytes[o + 1].toInt() and 0xFF
            val r = rawBytes[o + 2].toInt() and 0xFF
            val a = rawBytes[o + 3].toInt() and 0xFF
            pixels[i] = (a shl 24) or (r shl 16) or (g shl 8) or b
        }
        val master = BufferedImage(baseSize, baseSize, BufferedImage.TYPE_INT_ARGB)
        master.setRGB(0, 0, baseSize, baseSize, pixels, 0, baseSize)
        return listOf(16, 20, 24, 32, 40, 48, 64, 128, 256).map { target ->
            progressiveDownscale(master, target)
        }
    } finally {
        surface.close()
    }
}

private fun progressiveDownscale(src: BufferedImage, targetSize: Int): BufferedImage {
    var cur = src
    while (cur.width / 2 >= targetSize) {
        val nextSize = (cur.width / 2).coerceAtLeast(targetSize)
        val next = BufferedImage(nextSize, nextSize, BufferedImage.TYPE_INT_ARGB)
        val g: Graphics2D = next.createGraphics()
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC)
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY)
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        g.drawImage(cur, 0, 0, nextSize, nextSize, null)
        g.dispose()
        cur = next
    }
    if (cur.width == targetSize) return cur
    val out = BufferedImage(targetSize, targetSize, BufferedImage.TYPE_INT_ARGB)
    val g: Graphics2D = out.createGraphics()
    g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC)
    g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY)
    g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
    g.drawImage(cur, 0, 0, targetSize, targetSize, null)
    g.dispose()
    return out
}
