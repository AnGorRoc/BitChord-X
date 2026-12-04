package com.music.bitchord.ui.theme

import android.util.Base64
import androidx.annotation.StringRes
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import com.music.bitchord.R
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * One mode's colours, by the five roles a person picks — page, cards, accent,
 * text and the quieter text beside it — and, for a washed page, its gradient.
 * Everything else the app paints with ([ColorScheme]'s outline, surface and
 * the rest) is worked out from these, so a palette is never half-made.
 *
 * The optional exact values are for the hand-tuned themes (the original
 * black-and-white, Vice, the editor-inspired ones) whose surfaces and
 * secondary hues are not what the derivation would pick.
 */
@Immutable
data class ThemePalette(
    val background: Color,
    val card: Color,
    val accent: Color,
    val text: Color,
    val secondaryText: Color,
    /** The page's wash, top of the window to its foot; null for a flat page. */
    val gradient: List<Color>? = null,
    val surface: Color? = null,
    val outline: Color? = null,
    val secondary: Color? = null,
    val tertiary: Color? = null,
) {
    /** Whether this reads as a night palette: text goes light on it, bars draw light glyphs. */
    val isDark: Boolean get() = background.luminance() < 0.5f

    /** The card as it actually shows over the page — a frosted card is part page. */
    val opaqueCard: Color get() = card.compositeOver(background)

    /** The colour at the foot of the page: the gradient's last stop, or the page itself. */
    val bottom: Color get() = gradient?.lastOrNull() ?: background

    fun colorScheme(): ColorScheme {
        val dark = isDark
        val cardSolid = opaqueCard
        val surface = surface ?: lerp(background, cardSolid, 0.5f)
        val outline = outline ?: lerp(cardSolid, text, if (dark) 0.12f else 0.1f)
        val secondary = secondary ?: accent.shiftHue(32f)
        val tertiary = tertiary ?: accent.shiftHue(-38f)
        val base = if (dark) darkColorScheme() else lightColorScheme()
        return base.copy(
            primary = accent,
            onPrimary = contentOn(accent),
            primaryContainer = lerp(cardSolid, accent, 0.28f),
            onPrimaryContainer = text,
            inversePrimary = accent,
            secondary = secondary,
            onSecondary = contentOn(secondary),
            secondaryContainer = lerp(cardSolid, secondary, 0.25f),
            onSecondaryContainer = text,
            tertiary = tertiary,
            onTertiary = contentOn(tertiary),
            tertiaryContainer = lerp(cardSolid, tertiary, 0.25f),
            onTertiaryContainer = text,
            background = background,
            onBackground = text,
            surface = surface,
            onSurface = text,
            surfaceVariant = cardSolid,
            onSurfaceVariant = secondaryText,
            surfaceTint = accent,
            inverseSurface = text,
            inverseOnSurface = background,
            outline = outline,
            outlineVariant = lerp(outline, background, 0.4f),
            surfaceBright = lerp(cardSolid, text, 0.08f),
            surfaceDim = lerp(background, Color.Black, 0.2f),
            surfaceContainerLowest = background,
            surfaceContainerLow = lerp(background, cardSolid, 0.5f),
            surfaceContainer = cardSolid,
            surfaceContainerHigh = lerp(cardSolid, text, 0.05f),
            surfaceContainerHighest = lerp(cardSolid, text, 0.09f),
        )
    }
}

/** How the gallery files a theme. [CUSTOM] is the person's own. */
enum class ThemeGroup(@param:StringRes val title: Int) {
    CUSTOM(R.string.color_theme_group_custom),
    CLASSIC(R.string.color_theme_group_classic),
    VIVID(R.string.color_theme_group_vivid),
    SOFT(R.string.color_theme_group_soft),
    RICH(R.string.color_theme_group_rich),
    GRADIENT(R.string.color_theme_group_gradient),
    EDITOR(R.string.color_theme_group_editor),
    ACCESSIBLE(R.string.color_theme_group_accessible),
}

/**
 * A colour theme: a palette for each half of the Theme setting, so choosing
 * one never fights Light, Dark or System — it says what each of them looks like.
 */
@Immutable
data class ColorTheme(
    val id: String,
    /** The person's name for their own theme; empty for a built-in one, which has [nameRes]. */
    val name: String,
    val dark: ThemePalette,
    val light: ThemePalette,
    val group: ThemeGroup,
    @param:StringRes val nameRes: Int = 0,
    /** Exact schemes for the hand-tuned themes, in place of [ThemePalette.colorScheme]. */
    private val fixedDark: ColorScheme? = null,
    private val fixedLight: ColorScheme? = null,
) {
    val isCustom: Boolean get() = group == ThemeGroup.CUSTOM

    fun palette(dark: Boolean): ThemePalette = if (dark) this.dark else light

    fun scheme(dark: Boolean): ColorScheme =
        (if (dark) fixedDark else fixedLight) ?: palette(dark).colorScheme()

    /** A copy the person can change: their own id, no fixed schemes. */
    fun asCustom(newName: String): ColorTheme = ColorTheme(
        id = ColorThemes.newCustomId(),
        name = newName,
        dark = dark.withResolvedExtras(),
        light = light.withResolvedExtras(),
        group = ThemeGroup.CUSTOM,
    )

    fun withPalette(dark: Boolean, palette: ThemePalette): ColorTheme =
        if (dark) copy(dark = palette) else copy(light = palette)
}

/** The theme in force and which half of it is showing, for what paints outside [androidx.compose.material3.MaterialTheme]. */
@Immutable
data class ActiveColorTheme(val theme: ColorTheme, val dark: Boolean) {
    val palette: ThemePalette get() = theme.palette(dark)
}

val LocalActiveColorTheme = staticCompositionLocalOf { ActiveColorTheme(ColorThemes.Default, dark = true) }

/** A palette whose exact surface and outline are kept once it becomes the person's to change. */
private fun ThemePalette.withResolvedExtras(): ThemePalette {
    val scheme = colorScheme()
    return copy(
        surface = surface ?: scheme.surface,
        outline = outline ?: scheme.outline,
    )
}

// ---- Colour maths ----

/** Hue (0–360), saturation and lightness (0–1). */
internal data class Hsl(val h: Float, val s: Float, val l: Float)

internal fun Color.toHsl(): Hsl {
    val r = red
    val g = green
    val b = blue
    val maxC = max(r, max(g, b))
    val minC = min(r, min(g, b))
    val l = (maxC + minC) / 2f
    if (maxC == minC) return Hsl(0f, 0f, l)
    val d = maxC - minC
    val s = if (l > 0.5f) d / (2f - maxC - minC) else d / (maxC + minC)
    val h = when (maxC) {
        r -> ((g - b) / d + (if (g < b) 6f else 0f))
        g -> ((b - r) / d + 2f)
        else -> ((r - g) / d + 4f)
    } * 60f
    return Hsl(h, s, l)
}

internal fun hsl(h: Float, s: Float, l: Float, alpha: Float = 1f): Color {
    val hue = ((h % 360f) + 360f) % 360f
    val sat = s.coerceIn(0f, 1f)
    val lig = l.coerceIn(0f, 1f)
    val c = (1f - abs(2f * lig - 1f)) * sat
    val x = c * (1f - abs((hue / 60f) % 2f - 1f))
    val m = lig - c / 2f
    val (r, g, b) = when {
        hue < 60f -> Triple(c, x, 0f)
        hue < 120f -> Triple(x, c, 0f)
        hue < 180f -> Triple(0f, c, x)
        hue < 240f -> Triple(0f, x, c)
        hue < 300f -> Triple(x, 0f, c)
        else -> Triple(c, 0f, x)
    }
    return Color(r + m, g + m, b + m, alpha)
}

internal fun Color.shiftHue(degrees: Float): Color {
    val c = toHsl()
    return hsl(c.h + degrees, c.s, c.l, alpha)
}

/** WCAG contrast ratio between two opaque colours, 1 to 21. */
fun contrastRatio(a: Color, b: Color): Float {
    val la = a.luminance()
    val lb = b.luminance()
    return (max(la, lb) + 0.05f) / (min(la, lb) + 0.05f)
}

/** White or near-black, whichever reads better on [color]. */
fun contentOn(color: Color): Color =
    if (contrastRatio(Color.White, color) >= contrastRatio(INK, color)) Color.White else INK

private val INK = Color(0xFF111114)

/**
 * [color] moved in lightness, keeping its hue, just far enough from [against]
 * to reach [ratio] — lighter on a dark ground, darker on a light one. Already
 * enough, it comes back as it was.
 */
fun ensureContrast(color: Color, against: Color, ratio: Float): Color {
    if (contrastRatio(color, against) >= ratio) return color
    val c = color.toHsl()
    val lighten = against.luminance() < 0.5f
    var l = c.l
    repeat(60) {
        l = if (lighten) l + 0.02f else l - 0.02f
        val candidate = hsl(c.h, c.s, l, color.alpha)
        if (contrastRatio(candidate, against) >= ratio || l <= 0f || l >= 1f) return candidate
    }
    return if (lighten) Color.White else Color.Black
}

/** Text should reach 4.5:1 on what it sits on; an accent drawn as a control, 3:1. */
const val TEXT_CONTRAST = 4.5f
const val ACCENT_CONTRAST = 3f

/** The pairs in a palette that read poorly, worst first: what the editor flags. */
enum class ContrastIssue { TEXT, SECONDARY_TEXT, ACCENT }

fun ThemePalette.contrastIssues(): List<ContrastIssue> {
    val card = opaqueCard
    val pageLow = gradient?.let { stops -> stops.minByOrNull { contrastRatio(text, it) } } ?: background
    return buildList {
        if (min(contrastRatio(text, pageLow), contrastRatio(text, card)) < TEXT_CONTRAST) add(ContrastIssue.TEXT)
        if (contrastRatio(secondaryText, card) < 3f) add(ContrastIssue.SECONDARY_TEXT)
        if (min(contrastRatio(accent, background), contrastRatio(accent, card)) < ACCENT_CONTRAST) add(ContrastIssue.ACCENT)
    }
}

/**
 * Every flagged pair moved just far enough to read, the person's hues kept.
 * Each colour is moved against every ground it is drawn on at once — the page
 * (all of a gradient) and the cards — in whichever direction gets it there
 * soonest, so a mid-tone page doesn't send it the wrong way.
 */
fun ThemePalette.fixContrast(): ThemePalette {
    val card = opaqueCard
    val grounds = listOf(background, card) + gradient.orEmpty()
    return copy(
        text = readableOn(text, grounds, TEXT_CONTRAST + 0.1f),
        secondaryText = readableOn(secondaryText, listOf(card), 3.2f),
        accent = readableOn(accent, listOf(background, card), ACCENT_CONTRAST + 0.2f),
    )
}

/** The least lightness change to [color] that reads at [ratio] on every one of [grounds]. */
private fun readableOn(color: Color, grounds: List<Color>, ratio: Float): Color {
    fun worst(c: Color) = grounds.minOf { contrastRatio(c, it) }
    if (worst(color) >= ratio) return color
    val c = color.toHsl()
    var best = color
    var bestScore = worst(color)
    for (step in 1..50) {
        for (sign in listOf(-1f, 1f)) {
            val l = c.l + sign * step * 0.02f
            if (l < 0f || l > 1f) continue
            val candidate = hsl(c.h, c.s, l, color.alpha)
            val score = worst(candidate)
            if (score >= ratio) return candidate
            if (score > bestScore) {
                best = candidate
                bestScore = score
            }
        }
    }
    return best
}

/**
 * A whole palette from one colour: the page and cards take the accent's hue
 * by [tint] (0 grey, 1 strongly coloured), the text sits at reading contrast
 * on them, and the accent itself is nudged until it reads on the cards.
 * [deep] takes a dark page further into the night.
 */
fun paletteFromAccent(accent: Color, dark: Boolean, tint: Float = 0.35f, deep: Boolean = false): ThemePalette {
    val a = accent.toHsl()
    val hue = a.h
    val t = tint.coerceIn(0f, 1f)
    // A grey accent gives no hue to lean on; keep the page neutral.
    val chroma = if (a.s < 0.08f) 0f else 1f
    return if (dark) {
        val s = (0.08f + 0.42f * t) * chroma
        val background = hsl(hue, s, if (deep) 0.055f else 0.08f)
        val card = hsl(hue, s * 0.85f, if (deep) 0.11f else 0.14f)
        ThemePalette(
            background = background,
            card = card,
            accent = ensureContrast(accent, card, TEXT_CONTRAST),
            text = hsl(hue, 0.3f * t * chroma, 0.96f),
            secondaryText = hsl(hue, (0.1f + 0.2f * t) * chroma, 0.7f),
        )
    } else {
        val s = (0.1f + 0.5f * t) * chroma
        val background = hsl(hue, s, if (deep) 0.955f else 0.975f)
        val card = hsl(hue, s * 0.9f, if (deep) 0.915f else 0.935f)
        ThemePalette(
            background = background,
            card = card,
            accent = ensureContrast(accent, card, TEXT_CONTRAST),
            text = hsl(hue, 0.35f * t * chroma, 0.1f),
            secondaryText = hsl(hue, (0.1f + 0.15f * t) * chroma, 0.4f),
        )
    }
}

/**
 * The other half of a theme from this one: the same hues with the lightness
 * of page, cards and text turned over, and the accent nudged to read there.
 */
fun ThemePalette.mirrored(): ThemePalette {
    fun flip(c: Color, target: Float): Color {
        val h = c.toHsl()
        return hsl(h.h, h.s, target, c.alpha)
    }
    val toDark = !isDark
    val background = flip(background, if (toDark) 0.08f else 0.975f)
    val card = if (card.alpha < 1f) {
        if (toDark) Color.White.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.55f)
    } else {
        flip(card, if (toDark) 0.14f else 0.935f)
    }
    val solidCard = card.compositeOver(background)
    return ThemePalette(
        background = background,
        card = card,
        accent = ensureContrast(accent, solidCard, TEXT_CONTRAST),
        text = flip(text, if (toDark) 0.96f else 0.1f),
        secondaryText = flip(secondaryText, if (toDark) 0.7f else 0.4f),
        gradient = gradient?.mapIndexed { i, stop ->
            if (i == 0) {
                background
            } else {
                val h = stop.toHsl()
                hsl(h.h, h.s, if (toDark) (1f - h.l).coerceIn(0.05f, 0.3f) else (1f - h.l).coerceIn(0.85f, 0.97f))
            }
        },
    )
}

/** A gradient of [stops] colours from [top] to [bottom], through a turn of hue between them. */
fun gradientBetween(top: Color, bottom: Color, stops: Int = 4): List<Color> =
    List(stops) { i -> lerp(top, bottom, i / (stops - 1f)) }

// ---- The themes ----

object ColorThemes {
    const val DEFAULT_ID = "default"
    const val VICE_ID = "vice"
    private const val CUSTOM_PREFIX = "custom-"

    fun newCustomId(): String = CUSTOM_PREFIX + UUID.randomUUID().toString().take(8)

    private fun c(hex: Long) = Color(hex)

    private fun generated(
        id: String,
        @StringRes name: Int,
        group: ThemeGroup,
        accent: Long,
        tint: Float,
        deep: Boolean = false,
        lightAccent: Long? = null,
    ) = ColorTheme(
        id = id,
        name = "",
        nameRes = name,
        group = group,
        dark = paletteFromAccent(c(accent), dark = true, tint = tint, deep = deep),
        light = paletteFromAccent(c(lightAccent ?: accent), dark = false, tint = tint, deep = deep),
    )

    private fun gradientTheme(
        id: String,
        @StringRes name: Int,
        dark: List<Long>,
        darkAccent: Long,
        darkText: Long,
        darkSecondary: Long,
        light: List<Long>,
        lightAccent: Long,
        lightText: Long,
        lightSecondary: Long,
    ): ColorTheme {
        val darkStops = dark.map(::c)
        val lightStops = light.map(::c)
        return ColorTheme(
            id = id,
            name = "",
            nameRes = name,
            group = ThemeGroup.GRADIENT,
            dark = ThemePalette(
                background = darkStops.first(),
                card = Color.White.copy(alpha = 0.08f),
                accent = c(darkAccent),
                text = c(darkText),
                secondaryText = c(darkSecondary),
                gradient = darkStops,
                surface = lerp(darkStops.first(), Color.White, 0.06f),
                outline = lerp(darkStops.first(), Color.White, 0.16f),
            ),
            light = ThemePalette(
                background = lightStops.first(),
                card = Color.White.copy(alpha = 0.55f),
                accent = c(lightAccent),
                text = c(lightText),
                secondaryText = c(lightSecondary),
                gradient = lightStops,
                surface = lerp(lightStops.first(), Color.White, 0.6f),
                outline = lerp(lightStops.first(), Color.Black, 0.1f),
            ),
        )
    }

    /** The app as it has always looked: black and white, nothing else. */
    val Default = ColorTheme(
        id = DEFAULT_ID,
        name = "",
        nameRes = R.string.color_theme_default,
        group = ThemeGroup.CLASSIC,
        dark = ThemePalette(
            background = Color.Black,
            card = c(0xFF1C1C1E),
            accent = Color.White,
            text = Color.White,
            secondaryText = c(0xFF8E8E93),
            surface = c(0xFF0D0D0F),
            outline = c(0xFF2C2C2E),
        ),
        light = ThemePalette(
            background = Color.White,
            card = c(0xFFF2F2F7),
            accent = Color.Black,
            text = Color.Black,
            secondaryText = c(0xFF6E6E73),
            surface = c(0xFFF7F7F9),
            outline = c(0xFFE5E5EA),
        ),
        fixedDark = DarkColors,
        fixedLight = LightColors,
    )

    /** The easter egg, as a theme: only listed once it has been found. */
    val Vice = ColorTheme(
        id = VICE_ID,
        name = "",
        nameRes = R.string.color_theme_vice,
        group = ThemeGroup.GRADIENT,
        dark = ThemePalette(
            background = ViceBackground,
            card = ViceCard,
            accent = c(0xFFFF5DB8),
            text = Color.White,
            secondaryText = c(0xFFCDB8F0),
            gradient = ViceGradient,
            surface = c(0xFF1C0F3D),
            outline = c(0xFF3D2470),
            secondary = c(0xFF35E0F0),
            tertiary = c(0xFFFF9A5A),
        ),
        light = ThemePalette(
            background = ViceDayBackground,
            card = ViceDayCard,
            accent = c(0xFFD6287F),
            text = c(0xFF2A1050),
            secondaryText = c(0xFF6B4F8C),
            gradient = ViceDayGradient,
            surface = c(0xFFF7F0FF),
            outline = c(0xFFD9C6EE),
            secondary = c(0xFF0E8FA3),
            tertiary = c(0xFFE0703A),
        ),
        fixedDark = ViceColors,
        fixedLight = ViceDayColors,
    )

    private fun handmade(
        id: String,
        @StringRes name: Int,
        group: ThemeGroup,
        dark: ThemePalette,
        light: ThemePalette,
    ) = ColorTheme(id = id, name = "", nameRes = name, group = group, dark = dark, light = light)

    /** Every built-in theme but Vice, in the order the gallery lists them. */
    val presets: List<ColorTheme> = listOf(
        Default,
        generated("graphite", R.string.color_theme_graphite, ThemeGroup.CLASSIC, 0xFFA9B6C6, tint = 0.06f),
        handmade(
            "paper", R.string.color_theme_paper, ThemeGroup.CLASSIC,
            dark = ThemePalette(
                background = c(0xFF1C1A17), card = c(0xFF2A2723), accent = c(0xFFE8B86B),
                text = c(0xFFF3EEE6), secondaryText = c(0xFFA39C90),
            ),
            light = ThemePalette(
                background = c(0xFFFBF8F1), card = c(0xFFF0EADD), accent = c(0xFF94600F),
                text = c(0xFF2B2620), secondaryText = c(0xFF746B5E),
            ),
        ),
        generated("slate", R.string.color_theme_slate, ThemeGroup.CLASSIC, 0xFF7FA2C9, tint = 0.22f),

        generated("ocean", R.string.color_theme_ocean, ThemeGroup.VIVID, 0xFF3D8BFF, tint = 0.45f),
        generated("forest", R.string.color_theme_forest, ThemeGroup.VIVID, 0xFF3FBF6A, tint = 0.4f),
        generated("sunset", R.string.color_theme_sunset, ThemeGroup.VIVID, 0xFFFF7A45, tint = 0.4f),
        generated("cherry", R.string.color_theme_cherry, ThemeGroup.VIVID, 0xFFFF3B5C, tint = 0.4f),
        generated("grape", R.string.color_theme_grape, ThemeGroup.VIVID, 0xFF9B5CFF, tint = 0.45f),
        generated("lagoon", R.string.color_theme_lagoon, ThemeGroup.VIVID, 0xFF14C8C0, tint = 0.45f),
        generated("honey", R.string.color_theme_honey, ThemeGroup.VIVID, 0xFFFFB020, tint = 0.35f),
        generated("lime", R.string.color_theme_lime, ThemeGroup.VIVID, 0xFFA3E635, tint = 0.3f),

        generated("lavender", R.string.color_theme_lavender, ThemeGroup.SOFT, 0xFFB79CFF, tint = 0.6f),
        generated("rose", R.string.color_theme_rose, ThemeGroup.SOFT, 0xFFFF8FB1, tint = 0.6f),
        generated("sage", R.string.color_theme_sage, ThemeGroup.SOFT, 0xFF8FBF9F, tint = 0.5f),
        generated("sky", R.string.color_theme_sky, ThemeGroup.SOFT, 0xFF7CC4FF, tint = 0.55f),
        generated("peach", R.string.color_theme_peach, ThemeGroup.SOFT, 0xFFFFAB85, tint = 0.55f),
        generated("sand", R.string.color_theme_sand, ThemeGroup.SOFT, 0xFFD9B98C, tint = 0.5f),

        generated("midnight", R.string.color_theme_midnight, ThemeGroup.RICH, 0xFF5C7CFF, tint = 0.75f, deep = true),
        generated("plum", R.string.color_theme_plum, ThemeGroup.RICH, 0xFFC266D9, tint = 0.7f, deep = true),
        generated("espresso", R.string.color_theme_espresso, ThemeGroup.RICH, 0xFFD29A63, tint = 0.55f, deep = true),
        generated("emerald", R.string.color_theme_emerald, ThemeGroup.RICH, 0xFF2ECC8F, tint = 0.7f, deep = true),
        generated("wine", R.string.color_theme_wine, ThemeGroup.RICH, 0xFFE0506E, tint = 0.7f, deep = true),

        gradientTheme(
            "aurora", R.string.color_theme_aurora,
            dark = listOf(0xFF0A1630, 0xFF0C3A4A, 0xFF0F4A3C, 0xFF26305E, 0xFF3B1D52),
            darkAccent = 0xFF5EF2C2, darkText = 0xFFFFFFFF, darkSecondary = 0xFFB9D3E0,
            light = listOf(0xFFE3F7F4, 0xFFDDF3E6, 0xFFE6E9FB, 0xFFEFE3F8),
            lightAccent = 0xFF0B7A60, lightText = 0xFF10283A, lightSecondary = 0xFF4D6475,
        ),
        gradientTheme(
            "dusk", R.string.color_theme_dusk,
            dark = listOf(0xFF141631, 0xFF2C1B4A, 0xFF4E1F55, 0xFF7A2C4E, 0xFF9C4A3A),
            darkAccent = 0xFFFFB86B, darkText = 0xFFFFFFFF, darkSecondary = 0xFFE3C9D9,
            light = listOf(0xFFDCE3FA, 0xFFE9DAF6, 0xFFF9D9E2, 0xFFFCE7D6),
            lightAccent = 0xFFB23E2A, lightText = 0xFF2B1A3A, lightSecondary = 0xFF6E5878,
        ),
        gradientTheme(
            "tide", R.string.color_theme_tide,
            dark = listOf(0xFF04131F, 0xFF072B45, 0xFF0B3F63, 0xFF0F5478),
            darkAccent = 0xFF4FD1FF, darkText = 0xFFFFFFFF, darkSecondary = 0xFFAFCCE0,
            light = listOf(0xFFF0FAFF, 0xFFE0F2FC, 0xFFCFE7F8),
            lightAccent = 0xFF0A659A, lightText = 0xFF07263A, lightSecondary = 0xFF4B6B80,
        ),
        gradientTheme(
            "ember", R.string.color_theme_ember,
            dark = listOf(0xFF120808, 0xFF2A0E0A, 0xFF4A1A0E, 0xFF6E2A10),
            darkAccent = 0xFFFF8A3D, darkText = 0xFFFFF3EA, darkSecondary = 0xFFD8B5A3,
            light = listOf(0xFFFFF7F0, 0xFFFFE9D8, 0xFFFFDAC4),
            lightAccent = 0xFFB23A0A, lightText = 0xFF3A1608, lightSecondary = 0xFF80513C,
        ),

        handmade(
            "polar", R.string.color_theme_polar, ThemeGroup.EDITOR,
            dark = ThemePalette(
                background = c(0xFF2E3440), card = c(0xFF3B4252), accent = c(0xFF88C0D0),
                text = c(0xFFECEFF4), secondaryText = c(0xFFA7B0C0), surface = c(0xFF343A47),
                secondary = c(0xFF81A1C1), tertiary = c(0xFFB48EAD),
            ),
            light = ThemePalette(
                background = c(0xFFECEFF4), card = c(0xFFE0E5EE), accent = c(0xFF4C6E9A),
                text = c(0xFF2E3440), secondaryText = c(0xFF4C566A),
                secondary = c(0xFF5E81AC), tertiary = c(0xFF8E6A88),
            ),
        ),
        handmade(
            "twilight", R.string.color_theme_twilight, ThemeGroup.EDITOR,
            dark = ThemePalette(
                background = c(0xFF282A36), card = c(0xFF343746), accent = c(0xFFBD93F9),
                text = c(0xFFF8F8F2), secondaryText = c(0xFFA3A9C9),
                secondary = c(0xFF8BE9FD), tertiary = c(0xFFFF79C6),
            ),
            light = ThemePalette(
                background = c(0xFFF8F8F2), card = c(0xFFECECE3), accent = c(0xFF7444D0),
                text = c(0xFF282A36), secondaryText = c(0xFF5A5F7A),
                secondary = c(0xFF1F8AA6), tertiary = c(0xFFC2367F),
            ),
        ),
        handmade(
            "solar", R.string.color_theme_solar, ThemeGroup.EDITOR,
            dark = ThemePalette(
                background = c(0xFF002B36), card = c(0xFF073642), accent = c(0xFF4AA3E0),
                text = c(0xFFEEE8D5), secondaryText = c(0xFF93A1A1),
                secondary = c(0xFF2AA198), tertiary = c(0xFFB58900),
            ),
            light = ThemePalette(
                background = c(0xFFFDF6E3), card = c(0xFFEEE8D5), accent = c(0xFF1F6FA8),
                text = c(0xFF073642), secondaryText = c(0xFF586E75),
                secondary = c(0xFF2AA198), tertiary = c(0xFF9A7400),
            ),
        ),
        handmade(
            "retro", R.string.color_theme_retro, ThemeGroup.EDITOR,
            dark = ThemePalette(
                background = c(0xFF282828), card = c(0xFF3C3836), accent = c(0xFFFABD2F),
                text = c(0xFFEBDBB2), secondaryText = c(0xFFA89984),
                secondary = c(0xFF8EC07C), tertiary = c(0xFFFB4934),
            ),
            light = ThemePalette(
                background = c(0xFFFBF1C7), card = c(0xFFF2E5BC), accent = c(0xFFAF3A03),
                text = c(0xFF3C3836), secondaryText = c(0xFF6F6359),
                secondary = c(0xFF427B58), tertiary = c(0xFF9D0006),
            ),
        ),
        handmade(
            "mocha", R.string.color_theme_mocha, ThemeGroup.EDITOR,
            dark = ThemePalette(
                background = c(0xFF1E1E2E), card = c(0xFF313244), accent = c(0xFFCBA6F7),
                text = c(0xFFCDD6F4), secondaryText = c(0xFFA6ADC8),
                secondary = c(0xFF89B4FA), tertiary = c(0xFFF5C2E7),
            ),
            light = ThemePalette(
                background = c(0xFFEFF1F5), card = c(0xFFE2E5EC), accent = c(0xFF7B2FE0),
                text = c(0xFF4C4F69), secondaryText = c(0xFF62647A),
                secondary = c(0xFF1E66F5), tertiary = c(0xFFC0408F),
            ),
        ),

        handmade(
            "contrast", R.string.color_theme_contrast, ThemeGroup.ACCESSIBLE,
            dark = ThemePalette(
                background = Color.Black, card = c(0xFF161616), accent = c(0xFFFFD60A),
                text = Color.White, secondaryText = c(0xFFD6D6D6), outline = c(0xFF707070),
                secondary = c(0xFF64D2FF), tertiary = c(0xFFFF9F0A),
            ),
            light = ThemePalette(
                background = Color.White, card = c(0xFFEFEFEF), accent = c(0xFF0037C8),
                text = Color.Black, secondaryText = c(0xFF2E2E2E), outline = c(0xFF8A8A8A),
                secondary = c(0xFF00607A), tertiary = c(0xFFA34500),
            ),
        ),
    )

    private val presetsById: Map<String, ColorTheme> = (presets + Vice).associateBy { it.id }

    fun preset(id: String): ColorTheme? = presetsById[id]

    /** The theme [id] names, among the built-ins and [custom]; Default when it is gone. */
    fun resolve(id: String, custom: List<ColorTheme>): ColorTheme =
        presetsById[id] ?: custom.firstOrNull { it.id == id } ?: Default

    // ---- Saving and sharing ----

    private fun Color.hex(): String = "#%08X".format(toArgb())

    private fun parseColor(value: String): Color {
        val hex = value.removePrefix("#")
        val argb = when (hex.length) {
            6 -> 0xFF000000 or hex.toLong(16)
            8 -> hex.toLong(16)
            else -> error("bad colour $value")
        }
        return Color(argb.toInt())
    }

    private fun ThemePalette.toJson(): JSONObject = JSONObject().apply {
        put("background", background.hex())
        put("card", card.hex())
        put("accent", accent.hex())
        put("text", text.hex())
        put("secondaryText", secondaryText.hex())
        gradient?.let { stops -> put("gradient", JSONArray(stops.map { it.hex() })) }
        surface?.let { put("surface", it.hex()) }
        outline?.let { put("outline", it.hex()) }
        secondary?.let { put("secondary", it.hex()) }
        tertiary?.let { put("tertiary", it.hex()) }
    }

    private fun JSONObject.toPalette(): ThemePalette {
        fun opt(key: String) = optString(key).takeIf { it.isNotEmpty() }?.let(::parseColor)
        return ThemePalette(
            background = parseColor(getString("background")),
            card = parseColor(getString("card")),
            accent = parseColor(getString("accent")),
            text = parseColor(getString("text")),
            secondaryText = parseColor(getString("secondaryText")),
            gradient = optJSONArray("gradient")
                ?.let { array -> List(array.length()) { parseColor(array.getString(it)) } }
                ?.takeIf { it.size >= 2 },
            surface = opt("surface"),
            outline = opt("outline"),
            secondary = opt("secondary"),
            tertiary = opt("tertiary"),
        )
    }

    private fun ColorTheme.toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("dark", dark.toJson())
        put("light", light.toJson())
    }

    private fun JSONObject.toTheme(): ColorTheme = ColorTheme(
        id = optString("id").takeIf { it.startsWith(CUSTOM_PREFIX) } ?: newCustomId(),
        name = optString("name").trim().take(MAX_NAME_LENGTH),
        dark = getJSONObject("dark").toPalette(),
        light = getJSONObject("light").toPalette(),
        group = ThemeGroup.CUSTOM,
    )

    fun encodeCustom(themes: List<ColorTheme>): String =
        JSONArray(themes.map { it.toJson() }).toString()

    /** The saved themes; a damaged entry is dropped rather than losing the rest. */
    fun decodeCustom(json: String?): List<ColorTheme> {
        if (json.isNullOrBlank()) return emptyList()
        val array = runCatching { JSONArray(json) }.getOrNull() ?: return emptyList()
        return List(array.length()) { i -> runCatching { array.getJSONObject(i).toTheme() }.getOrNull() }
            .filterNotNull()
    }

    private const val SHARE_PREFIX = "bitchord-theme:"
    const val MAX_NAME_LENGTH = 32

    /** A line of text that carries [theme] to another phone: pasted into its gallery, it imports. */
    fun shareCode(theme: ColorTheme): String {
        val json = theme.toJson().apply { remove("id") }.toString()
        return SHARE_PREFIX + Base64.encodeToString(
            json.toByteArray(Charsets.UTF_8),
            Base64.NO_WRAP or Base64.URL_SAFE,
        )
    }

    /** The theme in a [shareCode], found anywhere in [text]; null when there is none. */
    fun fromShareCode(text: String): ColorTheme? {
        val start = text.indexOf(SHARE_PREFIX).takeIf { it >= 0 } ?: return null
        val payload = text.substring(start + SHARE_PREFIX.length).takeWhile { !it.isWhitespace() }
        return runCatching {
            val json = String(Base64.decode(payload, Base64.URL_SAFE or Base64.NO_WRAP), Charsets.UTF_8)
            JSONObject(json).apply { remove("id") }.toTheme()
        }.getOrNull()
    }
}

/** The theme to draw the app in: Vice while the easter egg is on, otherwise the one [id] names. */
fun activeColorTheme(vice: Boolean, id: String, custom: List<ColorTheme>): ColorTheme =
    if (vice) ColorThemes.Vice else ColorThemes.resolve(id, custom)
