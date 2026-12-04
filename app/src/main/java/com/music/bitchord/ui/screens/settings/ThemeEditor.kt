package com.music.bitchord.ui.screens

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.R
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.ui.icons.SfIcons
import com.music.bitchord.ui.theme.ACCENT_CONTRAST
import com.music.bitchord.ui.theme.ColorTheme
import com.music.bitchord.ui.theme.ColorThemes
import com.music.bitchord.ui.theme.LocalActiveColorTheme
import com.music.bitchord.ui.theme.TEXT_CONTRAST
import com.music.bitchord.ui.theme.ThemePalette
import com.music.bitchord.ui.theme.contrastIssues
import com.music.bitchord.ui.theme.contrastRatio
import com.music.bitchord.ui.theme.fixContrast
import com.music.bitchord.ui.theme.gradientBetween
import com.music.bitchord.ui.theme.mirrored
import com.music.bitchord.ui.theme.paletteFromAccent
import com.music.bitchord.ui.theme.shiftHue
import java.util.Locale
import kotlin.math.min

/**
 * The editor's unsaved changes, as the app's one Back sees them: while there
 * are any, Back (the gesture, the key, the bar's arrow) asks before leaving
 * rather than dropping them. See [com.music.bitchord.MainActivity]'s goBack.
 */
object ThemeEditorExitGuard {
    var dirty by mutableStateOf(false)
    var askingToLeave by mutableStateOf(false)

    /** True when Back was held up to ask first; the editor then shows the question. */
    fun interceptBack(): Boolean {
        if (!dirty) return false
        askingToLeave = true
        return true
    }
}

/** A colour the editor offers, and where it lives in a palette. */
private enum class ColorRole(@param:StringRes val label: Int, @param:StringRes val hint: Int) {
    BACKGROUND(R.string.color_role_background, R.string.color_role_background_hint),
    CARD(R.string.color_role_card, R.string.color_role_card_hint),
    ACCENT(R.string.color_role_accent, R.string.color_role_accent_hint),
    TEXT(R.string.color_role_text, R.string.color_role_text_hint),
    SECONDARY_TEXT(R.string.color_role_secondary_text, R.string.color_role_secondary_text_hint),
    GRADIENT_BOTTOM(R.string.color_role_gradient_bottom, R.string.color_role_gradient_bottom_hint),
    ;

    fun get(p: ThemePalette): Color = when (this) {
        BACKGROUND -> p.background
        CARD -> p.card
        ACCENT -> p.accent
        TEXT -> p.text
        SECONDARY_TEXT -> p.secondaryText
        GRADIENT_BOTTOM -> p.bottom
    }

    /**
     * [p] with this colour set to [color]. The page and the foot of a
     * gradient are its first and last stops, so the stops between keep their
     * turn of hue; a frosted card stays as frosted as it was.
     */
    fun set(p: ThemePalette, color: Color): ThemePalette {
        val solid = color.copy(alpha = 1f)
        return when (this) {
            BACKGROUND -> p.copy(
                background = solid,
                gradient = p.gradient?.let { listOf(solid) + it.drop(1) },
                surface = null,
                outline = null,
            )
            CARD -> p.copy(card = solid.copy(alpha = p.card.alpha), surface = null, outline = null)
            ACCENT -> p.copy(accent = solid, secondary = null, tertiary = null)
            TEXT -> p.copy(text = solid, outline = null)
            SECONDARY_TEXT -> p.copy(secondaryText = solid)
            GRADIENT_BOTTOM -> p.copy(gradient = (p.gradient ?: listOf(p.background, p.background)).dropLast(1) + solid)
        }
    }

    /** How well this colour reads, against what it is drawn on; null where that is no question. */
    fun contrast(p: ThemePalette): Pair<Float, Float>? = when (this) {
        TEXT -> min(contrastRatio(p.text, p.background), contrastRatio(p.text, p.opaqueCard)) to TEXT_CONTRAST
        SECONDARY_TEXT -> contrastRatio(p.secondaryText, p.opaqueCard) to 3f
        ACCENT -> min(contrastRatio(p.accent, p.background), contrastRatio(p.accent, p.opaqueCard)) to ACCENT_CONTRAST
        else -> null
    }
}

private val ThemeSaver: Saver<ColorTheme, String> = Saver(
    save = { ColorThemes.encodeCustom(listOf(it)) },
    restore = { ColorThemes.decodeCustom(it).firstOrNull() },
)

/**
 * Making or changing a theme of one's own.
 *
 * The theme is drawn on the app's screens at the top the whole time, and
 * every change shows there as it is made — a colour dragged across the picker
 * moves across the screens with it. Nothing reaches the rest of the app until
 * Save, which keeps the theme and puts it on; Back with changes unsaved asks
 * whether to keep them.
 *
 * Each theme has a light look and a dark one, and the switch under the
 * screens says which is being changed (it starts on the one the app is in).
 * Five colours make a look — the page, the cards, the accent, the text and
 * the quieter text — and the page can be a gradient, with a colour for its
 * foot. Tapping a colour opens a picker under it; any pair that reads poorly
 * is marked with its ratio, and one tap moves them just far enough to read.
 * Shortcuts build a whole look from the accent, or one look from the other.
 *
 * [sourceId] is the theme to start from; [asCopy] starts a new theme of the
 * person's own from it rather than changing it.
 */
@Composable
fun ColorThemeEditorPage(
    sourceId: String,
    asCopy: Boolean,
    contentPadding: PaddingValues,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val focus = LocalFocusManager.current
    val custom by AppSettings.customColorThemes.collectAsStateWithLifecycle()
    val appDark = LocalActiveColorTheme.current.dark

    var original by rememberSaveable(stateSaver = ThemeSaver) {
        val source = ColorThemes.preset(sourceId) ?: custom.firstOrNull { it.id == sourceId } ?: ColorThemes.Default
        val start = if (asCopy || !source.isCustom) {
            val base = if (source.isCustom) source.name else source.nameRes.takeIf { it != 0 }?.let(context::getString)
            source.asCustom(nextCustomName(context, base, custom))
        } else {
            source
        }
        mutableStateOf(start)
    }
    var draft by rememberSaveable(stateSaver = ThemeSaver) { mutableStateOf(original) }
    var editingDark by rememberSaveable { mutableStateOf(appDark) }
    var openRole by rememberSaveable { mutableStateOf<String?>(null) }
    val palette = draft.palette(editingDark)
    val dirty = draft != original

    DisposableEffect(Unit) {
        onDispose {
            ThemeEditorExitGuard.dirty = false
            ThemeEditorExitGuard.askingToLeave = false
        }
    }
    LaunchedEffect(dirty) { ThemeEditorExitGuard.dirty = dirty }
    BackHandler(enabled = dirty) { ThemeEditorExitGuard.askingToLeave = true }

    fun save() {
        val name = draft.name.trim().ifEmpty { nextCustomName(context, null, custom.filterNot { it.id == draft.id }) }
        val saved = draft.copy(name = name)
        AppSettings.saveCustomColorTheme(saved)
        applyColorTheme(context, saved, editingDark)
        original = saved
        draft = saved
        ThemeEditorExitGuard.dirty = false
        onDone()
    }

    fun update(p: ThemePalette) {
        draft = draft.withPalette(editingDark, p)
    }

    Column(
        modifier
            .fillMaxSize()
            .padding(top = contentPadding.calculateTopPadding()),
    ) {
        // The name, and Save.
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = GROUP_INSET, end = GROUP_INSET, top = 4.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val placeholder = stringResource(R.string.color_theme_name_hint)
            BasicTextField(
                value = draft.name,
                onValueChange = { draft = draft.copy(name = it.take(ColorThemes.MAX_NAME_LENGTH)) },
                singleLine = true,
                textStyle = MaterialTheme.typography.titleLarge.copy(color = MaterialTheme.colorScheme.onBackground),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(com.music.bitchord.ui.theme.cardSurface())
                    .padding(horizontal = 14.dp, vertical = 10.dp)
                    .semantics { contentDescription = placeholder },
                decorationBox = { inner ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f)) {
                            if (draft.name.isEmpty()) {
                                Text(placeholder, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            inner()
                        }
                        Icon(SfIcons.Pencil, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                    }
                },
            )
            Spacer(Modifier.width(10.dp))
            Box(
                Modifier
                    .heightIn(min = 44.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(MaterialTheme.colorScheme.primary)
                    .clickable(role = Role.Button, onClick = ::save)
                    .padding(horizontal = 20.dp, vertical = 11.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(stringResource(R.string.save), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onPrimary)
            }
        }

        ThemePreviewStrip(theme = draft, dark = editingDark, scale = 0.27f)

        SegmentedControl(
            options = listOf(stringResource(R.string.color_theme_light_look), stringResource(R.string.color_theme_dark_look)),
            selectedIndex = if (editingDark) 1 else 0,
            onSelect = { editingDark = it == 1 },
            modifier = Modifier.padding(start = GROUP_INSET, end = GROUP_INSET, top = 10.dp),
        )

        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(bottom = contentPadding.calculateBottomPadding()),
        ) {
            val issues = palette.contrastIssues()
            AnimatedVisibility(visible = issues.isNotEmpty(), enter = expandVertically(), exit = shrinkVertically()) {
                ContrastBanner(onFix = { update(palette.fixContrast()) })
            }

            SettingsGroup(header = stringResource(R.string.color_theme_colours)) {
                val roles = ColorRole.entries.filter { it != ColorRole.GRADIENT_BOTTOM }
                roles.forEachIndexed { index, role ->
                    if (index > 0) RowDivider()
                    ColorRoleRow(
                        role = role,
                        palette = palette,
                        open = openRole == role.name,
                        onToggle = { openRole = if (openRole == role.name) null else role.name },
                        onChange = { update(role.set(palette, it)) },
                    )
                }
            }

            SettingsGroup(header = stringResource(R.string.color_theme_page)) {
                val gradient = palette.gradient != null
                SegmentedControl(
                    options = listOf(stringResource(R.string.color_theme_page_flat), stringResource(R.string.color_theme_page_gradient)),
                    selectedIndex = if (gradient) 1 else 0,
                    onSelect = { pick ->
                        if (pick == 1 && !gradient) {
                            val foot = palette.background.shiftHue(40f).let {
                                com.music.bitchord.ui.theme.ensureContrast(it, palette.background, 1.25f)
                            }
                            update(palette.copy(gradient = gradientBetween(palette.background, foot)))
                        } else if (pick == 0 && gradient) {
                            update(palette.copy(gradient = null, card = palette.opaqueCard))
                        }
                    },
                    modifier = Modifier.padding(ROW_INSET),
                )
                if (gradient) {
                    RowDivider()
                    ColorRoleRow(
                        role = ColorRole.GRADIENT_BOTTOM,
                        palette = palette,
                        open = openRole == ColorRole.GRADIENT_BOTTOM.name,
                        onToggle = {
                            openRole = if (openRole == ColorRole.GRADIENT_BOTTOM.name) null else ColorRole.GRADIENT_BOTTOM.name
                        },
                        onChange = { update(ColorRole.GRADIENT_BOTTOM.set(palette, it)) },
                    )
                }
            }

            SettingsGroup(
                header = stringResource(R.string.color_theme_shortcuts),
                footer = stringResource(R.string.color_theme_editor_footer),
            ) {
                SettingsRow(
                    icon = SfIcons.AutoAwesome,
                    title = stringResource(R.string.color_theme_from_accent),
                    subtitle = stringResource(R.string.color_theme_from_accent_subtitle),
                    onClick = {
                        val built = paletteFromAccent(palette.accent, editingDark, tint = 0.45f)
                        update(built.copy(gradient = palette.gradient?.let { listOf(built.background) + it.drop(1) }))
                    },
                )
                RowDivider()
                SettingsRow(
                    icon = SfIcons.Brightness,
                    title = stringResource(
                        if (editingDark) R.string.color_theme_make_light else R.string.color_theme_make_dark,
                    ),
                    subtitle = stringResource(R.string.color_theme_mirror_subtitle),
                    onClick = {
                        draft = draft.withPalette(!editingDark, palette.mirrored())
                        editingDark = !editingDark
                    },
                )
                RowDivider()
                SettingsRow(
                    icon = SfIcons.Revert,
                    title = stringResource(R.string.color_theme_undo_changes),
                    enabled = dirty,
                    onClick = { draft = original },
                )
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (ThemeEditorExitGuard.askingToLeave) {
        ThemeAlert(
            title = stringResource(R.string.color_theme_unsaved_title),
            description = stringResource(R.string.color_theme_unsaved_body),
            onDismiss = { ThemeEditorExitGuard.askingToLeave = false },
        ) {
            ThemeAlertAction(
                label = stringResource(R.string.save),
                emphasised = true,
                onClick = {
                    ThemeEditorExitGuard.askingToLeave = false
                    save()
                },
            )
            ThemeAlertAction(
                label = stringResource(R.string.color_theme_discard),
                emphasised = false,
                destructive = true,
                onClick = {
                    ThemeEditorExitGuard.askingToLeave = false
                    ThemeEditorExitGuard.dirty = false
                    draft = original
                    onDone()
                },
            )
            ThemeAlertAction(
                label = stringResource(R.string.cancel),
                emphasised = false,
                onClick = { ThemeEditorExitGuard.askingToLeave = false },
            )
        }
    }
}

@Composable
private fun ContrastBanner(onFix: () -> Unit) {
    Row(
        Modifier
            .padding(start = GROUP_INSET, end = GROUP_INSET, top = 14.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(WARNING.copy(alpha = 0.16f))
            .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(SfIcons.Warning, null, tint = WARNING, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Text(
            stringResource(R.string.color_theme_low_contrast),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.weight(1f),
        )
        TextButton(onClick = onFix) {
            Text(stringResource(R.string.color_theme_fix), color = MaterialTheme.colorScheme.primary)
        }
    }
}

private val WARNING = Color(0xFFFF9F0A)

private fun Color.hexRgb(): String = "#%06X".format(toArgb() and 0xFFFFFF)

/** One colour of the look: its swatch, name and value, and the picker under it while open. */
@Composable
private fun ColorRoleRow(
    role: ColorRole,
    palette: ThemePalette,
    open: Boolean,
    onToggle: () -> Unit,
    onChange: (Color) -> Unit,
) {
    val color = role.get(palette)
    val label = stringResource(role.label)
    val contrast = role.contrast(palette)
    val low = contrast != null && contrast.first < contrast.second
    val ratioText = contrast?.let { String.format(Locale.ROOT, "%.1f:1", it.first) }
    val lowLabel = stringResource(R.string.color_theme_low_contrast_short)
    Column {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button, onClick = onToggle)
                .heightIn(min = 56.dp)
                .padding(horizontal = ROW_INSET, vertical = 10.dp)
                .semantics {
                    stateDescription = listOfNotNull(color.hexRgb(), ratioText, lowLabel.takeIf { low }).joinToString(", ")
                },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Swatch(color, palette.background, Modifier.size(ICON_SIZE + 6.dp))
            Spacer(Modifier.width(ICON_GAP - 4.dp))
            Column(Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onBackground)
                Text(
                    stringResource(role.hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                )
            }
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(color.hexRgb(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (ratioText != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (low) {
                            Icon(SfIcons.Warning, null, tint = WARNING, modifier = Modifier.size(12.dp))
                            Spacer(Modifier.width(3.dp))
                        }
                        Text(
                            ratioText,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (low) WARNING else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            Spacer(Modifier.width(6.dp))
            Icon(
                if (open) SfIcons.ExpandLess else SfIcons.ExpandMore,
                null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
        AnimatedVisibility(visible = open, enter = expandVertically(), exit = shrinkVertically()) {
            ColorPicker(
                color = color.copy(alpha = 1f),
                suggestions = suggestionsFor(role, palette),
                onColorChange = onChange,
                modifier = Modifier.padding(start = ROW_INSET, end = ROW_INSET, bottom = 14.dp),
            )
        }
    }
}

/** A colour's swatch: ringed so a colour like the page around it still shows its edge. */
@Composable
private fun Swatch(color: Color, ground: Color, modifier: Modifier = Modifier) {
    Box(
        modifier
            .clip(CircleShape)
            .background(color.compositeOverSafe(ground))
            .border(1.dp, MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f), CircleShape),
    )
}

private fun Color.compositeOverSafe(ground: Color): Color =
    if (alpha >= 1f) this else androidx.compose.ui.graphics.lerp(ground, copy(alpha = 1f), alpha)

/**
 * Colours worth a single tap for [role]: the look's own others, the accent's
 * neighbours, and for the page and the text the plain ends of the scale.
 */
private fun suggestionsFor(role: ColorRole, p: ThemePalette): List<Color> {
    val accent = p.accent
    val own = listOf(p.background, p.opaqueCard, p.accent, p.text, p.secondaryText)
    val neighbours = listOf(-60f, -30f, 30f, 60f, 150f, 180f).map { accent.shiftHue(it) }
    val ends = when (role) {
        ColorRole.BACKGROUND, ColorRole.CARD, ColorRole.GRADIENT_BOTTOM ->
            listOf(Color.Black, Color(0xFF121212), Color(0xFF1C1C1E), Color(0xFFF2F2F7), Color.White)
        ColorRole.TEXT, ColorRole.SECONDARY_TEXT ->
            listOf(Color.White, Color(0xFFEDEDED), Color(0xFF8E8E93), Color(0xFF3A3A3C), Color.Black)
        ColorRole.ACCENT -> listOf(
            Color(0xFFFF453A), Color(0xFFFF9F0A), Color(0xFFFFD60A), Color(0xFF30D158),
            Color(0xFF64D2FF), Color(0xFF0A84FF), Color(0xFFBF5AF2), Color(0xFFFF375F),
        )
    }
    return (ends + neighbours + own).map { it.copy(alpha = 1f) }.distinct()
}

/**
 * A colour picker: saturation and brightness on a square, hue on a bar
 * beneath it, a field for a #RRGGBB value, and a row of suggestions. Drags
 * report as they go, so the screens above follow the finger.
 */
@Composable
private fun ColorPicker(
    color: Color,
    suggestions: List<Color>,
    onColorChange: (Color) -> Unit,
    modifier: Modifier = Modifier,
) {
    // Held as hue, saturation and value rather than read back from the colour
    // each time: a grey has no hue, and dragging through one must not lose it.
    var lastSent by remember { mutableStateOf<Color?>(null) }
    val hsv = remember { FloatArray(3).also { android.graphics.Color.colorToHSV(color.toArgb(), it) } }
    var hue by remember { mutableFloatStateOf(hsv[0]) }
    var sat by remember { mutableFloatStateOf(hsv[1]) }
    var value by remember { mutableFloatStateOf(hsv[2]) }
    if (color != lastSent) {
        // Changed from outside (a suggestion, the field, Fix): take it up.
        val now = FloatArray(3).also { android.graphics.Color.colorToHSV(color.toArgb(), it) }
        if (now[1] > 0.01f) hue = now[0]
        sat = now[1]
        value = now[2]
        lastSent = color
    }
    fun send() {
        val c = Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, sat, value)))
        lastSent = c
        onColorChange(c)
    }
    val pureHue = Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, 1f, 1f)))
    val pickerLabel = stringResource(R.string.color_theme_picker)

    Column(modifier) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(150.dp)
                .clip(RoundedCornerShape(12.dp))
                .semantics { contentDescription = pickerLabel }
                .pointerInput(Unit) {
                    fun at(p: Offset) {
                        sat = (p.x / size.width).coerceIn(0f, 1f)
                        value = 1f - (p.y / size.height).coerceIn(0f, 1f)
                        send()
                    }
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        at(down.position)
                        drag(down.id) { change ->
                            change.consume()
                            at(change.position)
                        }
                    }
                },
        ) {
            Canvas(Modifier.fillMaxSize()) {
                drawRect(Brush.horizontalGradient(listOf(Color.White, pureHue)))
                drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black)))
                val center = Offset(sat * size.width, (1f - value) * size.height)
                drawCircle(Color.White, radius = 11.dp.toPx(), center = center, style = Stroke(3.dp.toPx()))
                drawCircle(Color.Black.copy(alpha = 0.35f), radius = 13.dp.toPx(), center = center, style = Stroke(1.dp.toPx()))
            }
        }
        Spacer(Modifier.height(12.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(26.dp)
                .clip(RoundedCornerShape(13.dp))
                .pointerInput(Unit) {
                    fun at(p: Offset) {
                        hue = (p.x / size.width).coerceIn(0f, 1f) * 359.9f
                        if (sat < 0.05f) sat = 0.6f
                        if (value < 0.05f) value = 0.6f
                        send()
                    }
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        at(down.position)
                        drag(down.id) { change ->
                            change.consume()
                            at(change.position)
                        }
                    }
                },
        ) {
            Canvas(Modifier.fillMaxSize()) {
                drawRect(Brush.horizontalGradient(HUES))
                val x = hue / 360f * size.width
                drawCircle(Color.White, radius = size.height / 2f - 2.dp.toPx(), center = Offset(x.coerceIn(size.height / 2f, size.width - size.height / 2f), size.height / 2f), style = Stroke(3.dp.toPx()))
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            HexField(color = color, onColor = { onColorChange(it) })
            Spacer(Modifier.width(10.dp))
            Row(
                Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                suggestions.forEach { s ->
                    Box(
                        Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(s)
                            .border(
                                if (s == color) 2.5.dp else 1.dp,
                                if (s == color) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                                CircleShape,
                            )
                            .clickable(role = Role.Button) { onColorChange(s) }
                            .semantics { contentDescription = s.hexRgb() },
                    )
                }
            }
        }
    }
}

private val HUES = listOf(0f, 60f, 120f, 180f, 240f, 300f, 360f).map {
    Color(android.graphics.Color.HSVToColor(floatArrayOf(it % 360f, 1f, 1f)))
}

/** #RRGGBB, typed: taken up as soon as it is a whole colour, left alone until then. */
@Composable
private fun HexField(color: Color, onColor: (Color) -> Unit) {
    val focus = LocalFocusManager.current
    var text by remember { mutableStateOf(color.hexRgb()) }
    var editing by remember { mutableStateOf(false) }
    LaunchedEffect(color) { if (!editing || parseHex(text) != color) text = color.hexRgb() }
    BasicTextField(
        value = text,
        onValueChange = { raw ->
            editing = true
            val cleaned = "#" + raw.uppercase(Locale.ROOT).filter { it in "0123456789ABCDEF" }.take(6)
            text = cleaned
            parseHex(cleaned)?.let(onColor)
        },
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onBackground),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Characters,
            keyboardType = KeyboardType.Ascii,
            imeAction = ImeAction.Done,
            autoCorrectEnabled = false,
        ),
        keyboardActions = KeyboardActions(onDone = {
            editing = false
            text = color.hexRgb()
            focus.clearFocus()
        }),
        modifier = Modifier
            .width(104.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.background.copy(alpha = 0.6f))
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
    )
}

private fun parseHex(text: String): Color? {
    val hex = text.removePrefix("#")
    if (hex.length != 6) return null
    return hex.toLongOrNull(16)?.let { Color((0xFF000000 or it).toInt()) }
}

