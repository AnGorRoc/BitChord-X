package com.music.bitchord.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

/**
 * Whether the PC's pages are drawn dark or light, as the theme setting and the
 * system's own mode decide it. The app's root hands it to [LocalDesktopDark].
 */
object DesktopUiTheme {
    var dark by mutableStateOf(true)
}

/**
 * Whether what is being drawn is dark. The root provides [DesktopUiTheme.dark];
 * the player provides true whatever it says, since it is drawn over the
 * artwork, as on the phone — and so does everything opened from it.
 */
val LocalDesktopDark = compositionLocalOf { true }

/**
 * A colour theme's half for the mode on screen, worked out once into the roles the PC paints
 * with. Null in [LocalDesktopTheme] is the PC's own black and white — the Original theme, and
 * whatever is drawn over the artwork (the player and what opens from it), which keeps its look
 * whatever the theme.
 */
@Immutable
class DesktopThemeColors(val palette: ThemePalette) {
    val scheme: ColorScheme = palette.colorScheme()
    val background: Color = palette.background
    val surface: Color = scheme.surface
    val raised: Color = palette.opaqueCard
    val text: Color = palette.text
    val secondary: Color = palette.secondaryText
    val divider: Color = scheme.outline
    val accent: Color = palette.accent
    val onAccent: Color = contentOn(palette.accent)
    val gradient: List<Color>? = palette.gradient

    /** Text an accent of this theme is drawn as, where it has to read on the page and on cards. */
    val accentText: Color = ensureContrast(palette.accent, raised, TEXT_CONTRAST)

    /** A hint of the theme's card over the page, for the frosted surfaces. */
    fun glass(alpha: Float): Color = lerp(background, raised, 0.6f).copy(alpha = alpha)
}

/** The colour theme in force where this is drawn; null for the PC's own black and white. */
val LocalDesktopTheme = compositionLocalOf<DesktopThemeColors?> { null }

/** Text and icons on a page: white when dark, black when light — or the theme's text. */
val Ink: Color
    @Composable @ReadOnlyComposable get() = LocalDesktopTheme.current?.text
        ?: if (LocalDesktopDark.current) Color.White else Color.Black

/**
 * What sits on [Ink] or the accent when either is used as a fill, as on a chosen chip or a Play
 * button. Under a theme those fills are the accent, so this is what reads on it.
 */
val InkInverse: Color
    @Composable @ReadOnlyComposable get() = LocalDesktopTheme.current?.onAccent
        ?: if (LocalDesktopDark.current) Color.Black else Color.White

/**
 * The page's own ground for a veil laid over artwork or glass, so the ink above still reads:
 * black when dark, white when light — or the theme's page.
 */
val InkGround: Color
    @Composable @ReadOnlyComposable get() = LocalDesktopTheme.current?.background
        ?: if (LocalDesktopDark.current) Color.Black else Color.White

/** Picks [dark] or [light] for what is being drawn. */
@Composable
@ReadOnlyComposable
fun themed(dark: Color, light: Color): Color = if (LocalDesktopDark.current) dark else light
