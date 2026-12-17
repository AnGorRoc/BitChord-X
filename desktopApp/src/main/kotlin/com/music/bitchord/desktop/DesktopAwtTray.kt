package com.music.bitchord.desktop

import java.awt.EventQueue
import java.awt.SystemTray
import java.awt.TrayIcon
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import javax.imageio.ImageIO
import javax.swing.SwingUtilities

/** The tray icon on the platforms that have no StatusNotifierItem. */
internal object DesktopAwtTray {

    private val lock = Any()
    private var icon: TrayIcon? = null
    private var image: BufferedImage? = null
    private var tooltip: String = APP_NAME

    /** Whether this platform has a tray AWT can reach. */
    fun isSupported(): Boolean = runCatching { SystemTray.isSupported() }.getOrDefault(false)

    /** The logo, rasterised. */
    fun setIcon(rendered: BufferedImage?) {
        if (rendered == null) return
        synchronized(lock) {
            image = rendered
            icon?.image = rendered
        }
    }

    fun start(onActivate: () -> Unit) {
        if (!isSupported()) return
        EventQueue.invokeLater {
            synchronized(lock) {
                if (icon != null) return@invokeLater
                val tray = runCatching { SystemTray.getSystemTray() }.getOrNull() ?: return@invokeLater
                val art = image ?: blank(tray.trayIconSize.width.coerceAtLeast(16))
                val useGlassPopup = DesktopPlatform.isWindows
                val created = TrayIcon(art, tooltip, if (useGlassPopup) null else DesktopTrayMenu.awtPopup()).apply {
                    isImageAutoSize = true
                    if (useGlassPopup) {
                        addMouseListener(object : MouseAdapter() {
                            override fun mouseReleased(e: MouseEvent) {
                                if (SwingUtilities.isRightMouseButton(e) || e.isPopupTrigger) {
                                    DesktopTrayPopup.toggle(e.xOnScreen, e.yOnScreen)
                                } else if (SwingUtilities.isLeftMouseButton(e)) {
                                    if (e.clickCount >= 2) {
                                        DesktopTrayPopup.hide()
                                        EventQueue.invokeLater(onActivate)
                                    } else {
                                        DesktopTrayPopup.toggle(e.xOnScreen, e.yOnScreen)
                                    }
                                }
                            }
                        })
                    } else {
                        // Non-Windows AWT fallback keeps the native popup menu.
                        addActionListener { EventQueue.invokeLater(onActivate) }
                    }
                }
                runCatching { tray.add(created) }
                    .onSuccess { icon = created }
                    .onFailure { DesktopTrackLog.log("tray unavailable: ${it.message}") }
            }
        }
    }

    /**
     * A balloon from the tray icon (a toast on Windows). Does nothing without a tray: the feedback
     * row in Settings still shows what is unread.
     */
    fun notify(title: String, text: String) {
        EventQueue.invokeLater {
            synchronized(lock) {
                runCatching { icon?.displayMessage(title, text.take(300), TrayIcon.MessageType.INFO) }
            }
        }
    }

    fun stop() {
        EventQueue.invokeLater {
            synchronized(lock) {
                val current = icon ?: return@invokeLater
                runCatching { SystemTray.getSystemTray().remove(current) }
                icon = null
            }
        }
    }

    /**
     * Re-labels the icon, and rebuilds the menu because one of its entries is Play or Pause
     * depending on this.
     */
    fun update(title: String?) {
        val text = title?.let { "$APP_NAME — $it" } ?: APP_NAME
        EventQueue.invokeLater {
            synchronized(lock) {
                tooltip = text
                val current = icon ?: return@invokeLater
                current.toolTip = text
                if (!DesktopPlatform.isWindows) {
                    current.popupMenu = DesktopTrayMenu.awtPopup()
                }
            }
        }
    }

    /** PNG bytes to an image AWT can hand the tray. */
    fun decode(png: ByteArray): BufferedImage? =
        runCatching { ImageIO.read(ByteArrayInputStream(png)) }.getOrNull()

    /** A placeholder while the logo is still being rasterised. */
    private fun blank(size: Int) = BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB)

    private const val APP_NAME = "BitChord"
}
