package com.music.bitchord.desktop

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class DesktopSystemThemeTest {

    @Test
    fun `the portal's colour scheme reads dark only when it asks for dark`() {
        assertEquals(true, DesktopSystemTheme.parsePortalColorScheme("(<<uint32 1>>,)"))
        assertEquals(false, DesktopSystemTheme.parsePortalColorScheme("(<<uint32 2>>,)"))
        // No preference is a light desktop.
        assertEquals(false, DesktopSystemTheme.parsePortalColorScheme("(<<uint32 0>>,)"))
        assertNull(DesktopSystemTheme.parsePortalColorScheme("Error: GDBus.Error:org.freedesktop.DBus.Error.ServiceUnknown"))
    }

    @Test
    fun `gnome's colour scheme reads dark only for prefer-dark`() {
        assertEquals(true, DesktopSystemTheme.parseGnomeColorScheme("'prefer-dark'\n"))
        assertEquals(false, DesktopSystemTheme.parseGnomeColorScheme("'default'\n"))
        assertEquals(false, DesktopSystemTheme.parseGnomeColorScheme("'prefer-light'"))
        assertNull(DesktopSystemTheme.parseGnomeColorScheme("No such key “color-scheme”"))
    }
}
