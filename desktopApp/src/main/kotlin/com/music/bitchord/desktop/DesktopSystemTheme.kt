package com.music.bitchord.desktop

import com.sun.jna.platform.win32.Advapi32Util
import com.sun.jna.platform.win32.WinReg
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Whether the operating system is set to dark mode, for the theme setting's
 * "System". Read again every few seconds while the app is open, so switching
 * Windows, macOS or the Linux desktop between light and dark carries over
 * without a restart.
 */
internal object DesktopSystemTheme {

    /** How often the system's mode is read again. */
    const val POLL_MS = 2_000L

    private const val PERSONALIZE = "Software\\Microsoft\\Windows\\CurrentVersion\\Themes\\Personalize"

    /**
     * True when the system asks apps to be dark. On Windows and macOS, dark too where it cannot be
     * told, as before. On Linux, light unless the desktop says dark: a desktop with no preference is
     * a light one, as every GTK and Qt app reads it.
     */
    fun isDark(): Boolean = when {
        DesktopPlatform.isWindows -> windowsIsDark()
        DesktopPlatform.isMac -> macIsDark()
        else -> linuxIsDark()
    }

    private fun windowsIsDark(): Boolean = runCatching {
        // 0 means apps are dark; the value is missing on systems that predate the choice.
        if (!Advapi32Util.registryValueExists(WinReg.HKEY_CURRENT_USER, PERSONALIZE, "AppsUseLightTheme")) return true
        Advapi32Util.registryGetIntValue(WinReg.HKEY_CURRENT_USER, PERSONALIZE, "AppsUseLightTheme") == 0
    }.getOrDefault(true)

    private fun macIsDark(): Boolean = runCatching {
        // Only set, to "Dark", while dark mode is on.
        output("defaults", "read", "-g", "AppleInterfaceStyle").orEmpty().trim().equals("Dark", ignoreCase = true)
    }.getOrDefault(true)

    /**
     * The freedesktop portal first, which GNOME, KDE and most current desktops answer; then GNOME's
     * own settings; then the GTK theme's name and KDE's colour scheme, for desktops with neither.
     */
    private fun linuxIsDark(): Boolean {
        portalColorScheme()?.let { return it }
        gnomeColorScheme()?.let { return it }
        return linuxThemeNamesDark()
    }

    /**
     * `org.freedesktop.appearance color-scheme`: 1 prefer dark, 2 prefer light, 0 no preference.
     * Null when there is no portal to ask, so the next source gets its turn.
     */
    private fun portalColorScheme(): Boolean? {
        val reply = output(
            "gdbus", "call", "--session",
            "--dest", "org.freedesktop.portal.Desktop",
            "--object-path", "/org/freedesktop/portal/desktop",
            "--method", "org.freedesktop.portal.Settings.Read",
            "org.freedesktop.appearance", "color-scheme",
        ) ?: return null
        return parsePortalColorScheme(reply)
    }

    /** `gsettings get org.gnome.desktop.interface color-scheme`: 'prefer-dark', 'default' or 'prefer-light'. */
    private fun gnomeColorScheme(): Boolean? {
        val reply = output("gsettings", "get", "org.gnome.desktop.interface", "color-scheme") ?: return null
        return parseGnomeColorScheme(reply)
    }

    private fun linuxThemeNamesDark(): Boolean {
        // GTK_THEME=Adwaita:dark, or a theme named for its dark variant.
        System.getenv("GTK_THEME")?.let { if (it.contains("dark", ignoreCase = true)) return true }
        output("gsettings", "get", "org.gnome.desktop.interface", "gtk-theme")
            ?.let { if (it.contains("dark", ignoreCase = true)) return true }
        val kdeGlobals = System.getenv("XDG_CONFIG_HOME")?.let { File(it, "kdeglobals") }
            ?: File(System.getProperty("user.home"), ".config/kdeglobals")
        return runCatching {
            kdeGlobals.isFile && kdeGlobals.useLines { lines ->
                lines.any { it.startsWith("ColorScheme=") && it.contains("dark", ignoreCase = true) }
            }
        }.getOrDefault(false)
    }

    /** The portal's reply, such as `(<<uint32 1>>,)`; null when it holds no number. */
    internal fun parsePortalColorScheme(reply: String): Boolean? =
        when (Regex("""uint32\s+(\d+)""").find(reply)?.groupValues?.get(1)) {
            "1" -> true
            "0", "2" -> false
            else -> null
        }

    /** gsettings' reply, such as `'prefer-dark'`; null for anything else. */
    internal fun parseGnomeColorScheme(reply: String): Boolean? = when (reply.trim().trim('\'')) {
        "prefer-dark" -> true
        "default", "prefer-light" -> false
        else -> null
    }

    /**
     * A command's output, or null when it is missing, fails or takes over two seconds. Waits before
     * reading: these answers are a line long and cannot fill the pipe.
     */
    private fun output(vararg command: String): String? = runCatching {
        val process = ProcessBuilder(*command).redirectErrorStream(true).start()
        if (!process.waitFor(2, TimeUnit.SECONDS)) {
            process.destroyForcibly()
            return null
        }
        if (process.exitValue() != 0) return null
        process.inputStream.bufferedReader().readText()
    }.getOrNull()
}
