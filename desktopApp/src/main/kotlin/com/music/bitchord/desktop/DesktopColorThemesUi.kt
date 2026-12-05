package com.music.bitchord.desktop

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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.LibraryAdd
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.music.bitchord.ui.theme.ACCENT_CONTRAST
import com.music.bitchord.ui.theme.ColorTheme
import com.music.bitchord.ui.theme.ColorThemes
import com.music.bitchord.ui.theme.Ink
import com.music.bitchord.ui.theme.InkInverse
import com.music.bitchord.ui.theme.TEXT_CONTRAST
import com.music.bitchord.ui.theme.ThemeGroup
import com.music.bitchord.ui.theme.ThemePalette
import com.music.bitchord.ui.theme.contentOn
import com.music.bitchord.ui.theme.contrastIssues
import com.music.bitchord.ui.theme.contrastRatio
import com.music.bitchord.ui.theme.ensureContrast
import com.music.bitchord.ui.theme.fixContrast
import com.music.bitchord.ui.theme.gradientBetween
import com.music.bitchord.ui.theme.mirrored
import com.music.bitchord.ui.theme.paletteFromAccent
import java.awt.Toolkit
import java.awt.datatransfer.DataFlavor
import java.util.Locale
import kotlin.math.min

/** What a theme is called: the built-in ones in the app's language, the person's own as they named it. */
internal fun ColorTheme.displayName(): String = when {
    nameKey.isNotBlank() -> DesktopStrings[nameKey, name]
    name.isNotBlank() -> name
    else -> DesktopStrings["color_theme_untitled", "Untitled theme"]
}

private fun ThemeGroup.title(): String = DesktopStrings[titleKey, defaultTitle]

/** A name for a new theme of the person's own that none of theirs has yet. */
private fun nextCustomName(base: String?, existing: List<ColorTheme>): String {
    val taken = existing.map { it.name.lowercase() }.toSet()
    if (base != null) {
        val first = DesktopStrings.format("color_theme_copy_name", base, fallback = "%1\$s (mine)").take(ColorThemes.MAX_NAME_LENGTH)
        if (first.lowercase() !in taken) return first
    }
    var n = existing.size + 1
    while (true) {
        val candidate = DesktopStrings.format("color_theme_new_name", n, fallback = "My theme %1\$d")
        if (candidate.lowercase() !in taken) return candidate
        n++
    }
}

/**
 * Puts [theme] on in the look that was being looked at: [dark] sets Theme to Dark, otherwise
 * Light, so the app shows what the preview showed.
 */
internal fun applyDesktopColorTheme(theme: ColorTheme, dark: Boolean) {
    DesktopAppearanceSettings.setThemeMode(if (dark) DesktopThemeMode.DARK else DesktopThemeMode.LIGHT)
    DesktopAppearanceSettings.setColorTheme(theme.id)
}

/** Which theme the editor opens on, set by whoever opens it. */
internal object DesktopThemeEditorRequest {
    var sourceId by mutableStateOf(ColorThemes.DEFAULT_ID)
    var asCopy by mutableStateOf(true)

    /** Moves on each opening, so the editor starts over rather than keeping the last draft. */
    var session by mutableIntStateOf(0)

    fun open(sourceId: String, asCopy: Boolean) {
        this.sourceId = sourceId
        this.asCopy = asCopy
        session++
    }
}

/**
 * Holds Back while the editor has changes not yet saved, so it can ask first. The app's way back —
 * the sidebar's arrow, the mouse's back button, Alt+Left — checks [interceptBack] before leaving.
 */
internal object DesktopThemeEditorGuard {
    var dirty by mutableStateOf(false)
    var askingToLeave by mutableStateOf(false)

    fun interceptBack(): Boolean {
        if (!dirty) return false
        askingToLeave = true
        return true
    }
}

private fun readClipboardText(): String? = runCatching {
    Toolkit.getDefaultToolkit().systemClipboard.getData(DataFlavor.stringFlavor) as? String
}.getOrNull()

/** What the page's own large type and the Licenses page's heading look like. */
@Composable
private fun PageHeading(title: String, onBack: () -> Unit) {
    Row(Modifier.padding(top = 20.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        DesktopToolbarButton(onClick = onBack, size = 36.dp) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, DesktopStrings["back", "Back"], tint = Ink, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(8.dp))
        Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
    }
}

/** Light or dark, as two of the app's chips. */
@Composable
private fun LookChips(dark: Boolean, lightLabel: String, darkLabel: String, onDark: (Boolean) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(colors = desktopChipColors(), selected = !dark, onClick = { onDark(false) }, label = { Text(lightLabel) })
        FilterChip(colors = desktopChipColors(), selected = dark, onClick = { onDark(true) }, label = { Text(darkLabel) })
    }
}

/**
 * Settings → Appearance → Theme: every colour theme, tried on before it is put on.
 *
 * At the top, the theme being looked at is drawn on three of the PC's screens at once — Home, an
 * album and Settings — in its light look or its dark one, whichever the chips beside the heading
 * show (they start on the look the app is in). Clicking a theme below only shows it there; nothing
 * changes until Apply, so a dozen can be tried without the window flickering through them. Apply
 * also puts the app in the look the screens were drawn in. A screen clicked opens larger.
 *
 * Below the screens, what can be done with the theme being looked at; below that, every theme,
 * filed by kind, the person's own first after a tile to make one and a tile to paste one in.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DesktopColorThemesPage(
    onEdit: (themeId: String, asCopy: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val custom by DesktopAppearanceSettings.customColorThemes.collectAsState()
    val themeId by DesktopAppearanceSettings.colorThemeId.collectAsState()
    val applied = remember(themeId, custom) { ColorThemes.resolve(themeId, custom) }
    val appDark = com.music.bitchord.ui.theme.DesktopUiTheme.dark

    var candidateId by remember { mutableStateOf(applied.id) }
    var lastApplied by remember { mutableStateOf(applied.id) }
    if (applied.id != lastApplied) {
        lastApplied = applied.id
        candidateId = applied.id
    }
    var previewDark by remember { mutableStateOf(appDark) }
    var deleting by remember { mutableStateOf<ColorTheme?>(null) }
    var enlarged by remember { mutableStateOf<DesktopThemePreviewScreen?>(null) }

    val all: List<ColorTheme> = remember(custom) { (custom + ColorThemes.presets).sortedBy { it.group.ordinal } }
    val candidate = all.firstOrNull { it.id == candidateId } ?: applied
    // In use only as previewed: the same theme in its other look can still be applied.
    val isApplied = candidate.id == applied.id && previewDark == appDark

    fun importFromClipboard() {
        val imported = readClipboardText()?.let(ColorThemes::fromShareCode)
        if (imported == null) {
            DesktopPlayerHost.showMessage(
                DesktopStrings["color_theme_import_none", "No theme code on the clipboard. Copy the code a theme was shared as, then try again."],
            )
            return
        }
        val name = imported.name.takeIf { n -> n.isNotBlank() && custom.none { it.name.equals(n, ignoreCase = true) } }
            ?: nextCustomName(imported.name.takeIf { it.isNotBlank() }, custom)
        val saved = imported.copy(name = name)
        DesktopAppearanceSettings.saveCustomColorTheme(saved)
        candidateId = saved.id
        DesktopPlayerHost.showMessage(DesktopStrings.format("color_theme_imported", name, fallback = "Added “%1\$s” to your themes"))
    }

    fun copyCode(theme: ColorTheme) {
        DesktopExternalLinks.copy(ColorThemes.shareCode(theme))
        DesktopPlayerHost.showMessage(
            DesktopStrings.format(
                "color_theme_code_copied",
                theme.displayName(),
                fallback = "Theme code copied. Paste it into BitChord on another phone or computer to add “%1\$s” there.",
            ),
        )
    }

    DesktopSettingsPageFrame(maxWidth = 1160.dp) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
            Box(Modifier.weight(1f)) { PageHeading(DesktopStrings["theme", "Theme"], onDismiss) }
            Row(Modifier.padding(bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    DesktopStrings["color_theme_preview_in", "Preview"].uppercase(),
                    color = DesktopSecondary,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.width(10.dp))
                LookChips(
                    dark = previewDark,
                    lightLabel = DesktopStrings["light", "Light"],
                    darkLabel = DesktopStrings["dark", "Dark"],
                    onDark = { previewDark = it },
                )
            }
        }
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(top = 14.dp, bottom = 28.dp),
        ) {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val gap = 14.dp
                val scale = ((maxWidth - gap * 2) / 3 / PREVIEW_WINDOW_WIDTH).coerceIn(0.18f, 0.4f)
                Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                    DesktopThemePreviewScreen.entries.forEach { screen ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            DesktopThemePreviewWindow(
                                theme = candidate,
                                dark = previewDark,
                                screen = screen,
                                scale = scale,
                                modifier = Modifier.desktopHoverLift(RoundedCornerShape(8.dp)),
                                onClick = { enlarged = screen },
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(screen.label, color = DesktopSecondary, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }

            ThemeActions(
                theme = candidate,
                applied = isApplied,
                onApply = { applyDesktopColorTheme(candidate, previewDark) },
                onCustomize = { onEdit(candidate.id, true) },
                onEdit = { onEdit(candidate.id, false) },
                onDuplicate = {
                    val copy = candidate.asCustom(nextCustomName(candidate.name, custom))
                    DesktopAppearanceSettings.saveCustomColorTheme(copy)
                    candidateId = copy.id
                },
                onCopyCode = { copyCode(candidate) },
                onDelete = { deleting = candidate },
            )

            Text(
                DesktopStrings[
                    "color_theme_note_modes",
                    "Every theme has a light look and a dark one. Applying a theme puts the app in the look you were previewing; the Light, Dark and System switch on the Appearance page changes it later.",
                ],
                color = DesktopSecondary,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = 4.dp, bottom = 8.dp),
            )

            // Every theme, by kind; the person's own first, after New and Paste code.
            val groups = remember(all) { listOf(ThemeGroup.CUSTOM) + all.map { it.group }.distinct().filter { it != ThemeGroup.CUSTOM } }
            groups.forEach { group ->
                Text(
                    group.title().uppercase(),
                    color = DesktopSecondary,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(start = 6.dp, top = 18.dp, bottom = 10.dp),
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (group == ThemeGroup.CUSTOM) {
                        ActionTile(Icons.Rounded.Add, DesktopStrings["color_theme_new", "New theme"]) { onEdit(candidate.id, true) }
                        ActionTile(Icons.Rounded.ContentPaste, DesktopStrings["color_theme_import", "Paste code"], ::importFromClipboard)
                    }
                    all.filter { it.group == group }.forEach { theme ->
                        ThemeTile(
                            theme = theme,
                            dark = previewDark,
                            selected = theme.id == candidate.id,
                            applied = theme.id == applied.id,
                            onClick = { candidateId = theme.id },
                        )
                    }
                }
            }
        }
    }

    enlarged?.let { first ->
        PreviewDialog(theme = candidate, dark = previewDark, first = first, onDismiss = { enlarged = null })
    }

    deleting?.let { theme ->
        DesktopAlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text(DesktopStrings.format("color_theme_delete_title", theme.displayName(), fallback = "Delete “%1\$s”?")) },
            text = {
                Text(
                    if (theme.id == applied.id) {
                        DesktopStrings["color_theme_delete_in_use", "This is the theme you are using; the app will go back to the original colours."]
                    } else {
                        DesktopStrings["color_theme_delete_body", "The theme will be removed from this computer. Anyone you shared it with keeps their copy."]
                    },
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    deleting = null
                    DesktopAppearanceSettings.deleteCustomColorTheme(theme.id)
                    if (candidateId == theme.id) candidateId = DesktopAppearanceSettings.colorThemeId.value
                }) {
                    Text(DesktopStrings["delete", "Delete"], color = DesktopDestructive)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleting = null }) { Text(DesktopStrings["cancel", "Cancel"], color = Ink) }
            },
        )
    }
}

/** The screens larger, one at a time, with arrows between them: a closer look before choosing. */
@Composable
private fun PreviewDialog(theme: ColorTheme, dark: Boolean, first: DesktopThemePreviewScreen, onDismiss: () -> Unit) {
    var index by remember { mutableIntStateOf(first.ordinal) }
    val screens = DesktopThemePreviewScreen.entries
    DesktopDialogPanel(onDismiss = onDismiss, maxWidth = 1000, popup = true) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(screens[index].label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = Ink)
            Spacer(Modifier.height(12.dp))
            BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                val scale = (maxWidth / PREVIEW_WINDOW_WIDTH).coerceIn(0.3f, 0.8f)
                DesktopThemePreviewWindow(theme = theme, dark = dark, screen = screens[index], scale = scale)
            }
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                DesktopToolbarButton(onClick = { index = (index + screens.size - 1) % screens.size }, size = 32.dp) {
                    Icon(Icons.Rounded.ChevronLeft, null, tint = Ink, modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.width(8.dp))
                screens.indices.forEach { i ->
                    Box(
                        Modifier
                            .padding(horizontal = 3.dp)
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(Ink.copy(alpha = if (i == index) 0.9f else 0.25f)),
                    )
                }
                Spacer(Modifier.width(8.dp))
                DesktopToolbarButton(onClick = { index = (index + 1) % screens.size }, size = 32.dp) {
                    Icon(Icons.Rounded.ChevronRight, null, tint = Ink, modifier = Modifier.size(20.dp))
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.End,
        ) {
            TextButton(onClick = onDismiss) { Text(DesktopStrings["close", "Close"], color = Ink) }
        }
    }
}

/**
 * The theme being looked at: its name and kind, Apply or that it is in use, and what else can be
 * done with it — a built-in one made into one's own, one's own changed, copied, shared or deleted.
 */
@Composable
private fun ThemeActions(
    theme: ColorTheme,
    applied: Boolean,
    onApply: () -> Unit,
    onCustomize: () -> Unit,
    onEdit: () -> Unit,
    onDuplicate: () -> Unit,
    onCopyCode: () -> Unit,
    onDelete: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                theme.displayName(),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(theme.group.title(), color = DesktopSecondary, style = MaterialTheme.typography.bodyMedium)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (theme.isCustom) {
                ActionChip(Icons.Rounded.Edit, DesktopStrings["edit", "Edit"], onClick = onEdit)
                ActionChip(Icons.Rounded.LibraryAdd, DesktopStrings["color_theme_duplicate", "Duplicate"], onClick = onDuplicate)
                ActionChip(Icons.Rounded.ContentCopy, DesktopStrings["color_theme_copy_code", "Copy code"], onClick = onCopyCode)
                ActionChip(Icons.Rounded.Delete, DesktopStrings["delete", "Delete"], tint = DesktopDestructive, onClick = onDelete)
            } else {
                ActionChip(Icons.Rounded.Edit, DesktopStrings["color_theme_customize", "Customize"], onClick = onCustomize)
            }
            Spacer(Modifier.width(4.dp))
            if (applied) {
                Row(
                    Modifier
                        .heightIn(min = 38.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Ink.copy(alpha = 0.08f))
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.Check, null, tint = DesktopSecondary, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(DesktopStrings["color_theme_in_use", "In use"], color = DesktopSecondary, fontWeight = FontWeight.Medium)
                }
            } else {
                Button(
                    onClick = onApply,
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(containerColor = DesktopAccent, contentColor = InkInverse),
                ) { Text(DesktopStrings["apply", "Apply"]) }
            }
        }
    }
}

@Composable
private fun ActionChip(icon: ImageVector, label: String, tint: Color = Ink, onClick: () -> Unit) {
    Row(
        Modifier
            .heightIn(min = 34.dp)
            .clip(RoundedCornerShape(50))
            .background(Ink.copy(alpha = 0.08f))
            .desktopHoverFill(corner = 17.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelLarge, color = tint)
    }
}

private val TILE_WIDTH = 96.dp
private val TILE_HEIGHT = 118.dp

@Composable
private fun ActionTile(icon: ImageVector, label: String, onClick: () -> Unit) {
    val ring = DesktopSecondary.copy(alpha = 0.6f)
    Column(
        Modifier
            .width(TILE_WIDTH)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(TILE_WIDTH, TILE_HEIGHT), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                drawRoundRect(
                    color = ring,
                    cornerRadius = CornerRadius(16.dp.toPx()),
                    style = Stroke(
                        width = 1.5.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(8.dp.toPx(), 6.dp.toPx())),
                    ),
                )
            }
            Icon(icon, null, tint = Ink, modifier = Modifier.size(26.dp))
        }
        Spacer(Modifier.height(6.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/**
 * A theme as a tile: a page in its colours with a card on it, lines of its text, a dot and a bar
 * of its accent. Ringed in the accent while it is the one looked at, ticked while it is on.
 */
@Composable
private fun ThemeTile(theme: ColorTheme, dark: Boolean, selected: Boolean, applied: Boolean, onClick: () -> Unit) {
    val palette = theme.palette(dark)
    val shape = RoundedCornerShape(16.dp)
    Column(
        Modifier
            .width(TILE_WIDTH)
            .clip(shape)
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .size(TILE_WIDTH, TILE_HEIGHT)
                .then(
                    if (selected) {
                        Modifier.border(2.5.dp, DesktopAccent, shape).padding(4.dp)
                    } else {
                        Modifier.border(1.dp, DesktopDivider, shape)
                    },
                )
                .clip(RoundedCornerShape(if (selected) 12.dp else 16.dp)),
        ) {
            ThemeSwatch(palette, Modifier.fillMaxSize())
            if (applied) {
                Box(
                    Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(palette.accent),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Check, null, tint = contentOn(palette.accent), modifier = Modifier.size(12.dp))
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            theme.displayName(),
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) Ink else DesktopSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private fun DrawScope.drawPageWash(background: Color, gradient: List<Color>?) {
    if (gradient != null && gradient.size >= 2) {
        drawRect(Brush.verticalGradient(gradient))
    } else {
        drawRect(background)
    }
}

/** The tile's picture of a palette; also the editor's swatch beside the name. */
@Composable
internal fun ThemeSwatch(palette: ThemePalette, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        drawPageWash(palette.background, palette.gradient)
        val w = size.width
        val h = size.height
        val unit = w / 12f
        drawRoundRect(palette.text, Offset(unit * 1.5f, h * 0.12f), Size(w * 0.42f, unit * 0.9f), CornerRadius(unit))
        drawCircle(palette.accent, radius = unit * 0.95f, center = Offset(w - unit * 2.2f, h * 0.12f + unit * 0.45f))
        val cardTop = h * 0.32f
        drawRoundRect(palette.card, Offset(unit, cardTop), Size(w - unit * 2f, h - cardTop - unit), CornerRadius(unit * 1.4f))
        drawRoundRect(palette.text, Offset(unit * 2f, cardTop + unit * 1.4f), Size(w * 0.5f, unit * 0.8f), CornerRadius(unit))
        drawRoundRect(palette.secondaryText, Offset(unit * 2f, cardTop + unit * 2.9f), Size(w * 0.34f, unit * 0.7f), CornerRadius(unit))
        drawRoundRect(palette.accent, Offset(unit * 2f, h - unit * 4.2f), Size(w - unit * 4f, unit * 1.8f), CornerRadius(unit * 0.9f))
    }
}

/* The editor. */

/** A colour the editor offers, and where it lives in a palette. */
private enum class ColorRole(val labelKey: String, val label: String, val hintKey: String, val hint: String) {
    BACKGROUND("color_role_background", "Page", "color_role_background_hint", "Behind everything"),
    CARD("color_role_card", "Cards", "color_role_card_hint", "Grouped rows, cards and menus"),
    ACCENT("color_role_accent", "Accent", "color_role_accent_hint", "Links, selected tabs, controls"),
    TEXT("color_role_text", "Text", "color_role_text_hint", "Titles and main text"),
    SECONDARY_TEXT("color_role_secondary_text", "Secondary text", "color_role_secondary_text_hint", "Artists, details, captions"),
    GRADIENT_BOTTOM("color_role_gradient_bottom", "Bottom of the page", "color_role_gradient_bottom_hint", "Where the gradient ends"),
    ;

    fun title(): String = DesktopStrings[labelKey, label]
    fun subtitle(): String = DesktopStrings[hintKey, hint]

    fun get(p: ThemePalette): Color = when (this) {
        BACKGROUND -> p.background
        CARD -> p.card
        ACCENT -> p.accent
        TEXT -> p.text
        SECONDARY_TEXT -> p.secondaryText
        GRADIENT_BOTTOM -> p.bottom
    }

    /**
     * [p] with this colour set to [color]. The page and the foot of a gradient are its first and
     * last stops, so the stops between keep their turn of hue; a frosted card stays as frosted.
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

    /** How well this colour reads against what it is drawn on, and what it should reach. */
    fun contrast(p: ThemePalette): Pair<Float, Float>? = when (this) {
        TEXT -> min(contrastRatio(p.text, p.background), contrastRatio(p.text, p.opaqueCard)) to TEXT_CONTRAST
        SECONDARY_TEXT -> contrastRatio(p.secondaryText, p.opaqueCard) to 3f
        ACCENT -> min(contrastRatio(p.accent, p.background), contrastRatio(p.accent, p.opaqueCard)) to ACCENT_CONTRAST
        else -> null
    }
}

private val WARNING = Color(0xFFFF9F0A)

private fun Color.hexRgb(): String = "#%06X".format(toArgb() and 0xFFFFFF)

/**
 * Making or changing a theme of one's own.
 *
 * The theme is drawn on one of the PC's screens beside the controls the whole time, and every
 * change shows there as it is made — a colour dragged across the picker moves across the screen
 * with it. Nothing reaches the rest of the app until Save, which keeps the theme and puts it on in
 * the look being edited; Back with changes unsaved asks whether to keep them.
 *
 * Five colours make a look — the page, the cards, the accent, the text and the quieter text — and
 * the page can be a gradient, with a colour for its foot. Any pair that reads poorly is marked with
 * its ratio, and Fix moves them just far enough to read. Shortcuts build a whole look from the
 * accent, or one look from the other.
 */
@Composable
internal fun DesktopColorThemeEditorPage(onDone: () -> Unit) {
    val custom by DesktopAppearanceSettings.customColorThemes.collectAsState()
    val appDark = com.music.bitchord.ui.theme.DesktopUiTheme.dark
    val session = DesktopThemeEditorRequest.session

    var original by remember(session) {
        val sourceId = DesktopThemeEditorRequest.sourceId
        val source = ColorThemes.preset(sourceId) ?: custom.firstOrNull { it.id == sourceId } ?: ColorThemes.Default
        val start = if (DesktopThemeEditorRequest.asCopy || !source.isCustom) {
            source.asCustom(nextCustomName(source.displayName(), custom))
        } else {
            source
        }
        mutableStateOf(start)
    }
    var draft by remember(session) { mutableStateOf(original) }
    var editingDark by remember(session) { mutableStateOf(appDark) }
    var openRole by remember(session) { mutableStateOf<ColorRole?>(null) }
    var screen by remember(session) { mutableStateOf(DesktopThemePreviewScreen.HOME) }
    val palette = draft.palette(editingDark)
    val dirty = draft != original

    DisposableEffect(Unit) {
        onDispose {
            DesktopThemeEditorGuard.dirty = false
            DesktopThemeEditorGuard.askingToLeave = false
        }
    }
    LaunchedEffect(dirty) { DesktopThemeEditorGuard.dirty = dirty }

    fun save() {
        val name = draft.name.trim().ifEmpty { nextCustomName(null, custom.filterNot { it.id == draft.id }) }
        val saved = draft.copy(name = name)
        DesktopAppearanceSettings.saveCustomColorTheme(saved)
        applyDesktopColorTheme(saved, editingDark)
        original = saved
        draft = saved
        DesktopThemeEditorGuard.dirty = false
        onDone()
    }

    fun update(p: ThemePalette) {
        draft = draft.withPalette(editingDark, p)
    }

    fun leave() {
        if (!DesktopThemeEditorGuard.interceptBack()) onDone()
    }

    DesktopSettingsPageFrame(maxWidth = 1160.dp) {
        // The way back, the name, and Save.
        Row(Modifier.fillMaxWidth().padding(top = 20.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            DesktopToolbarButton(onClick = ::leave, size = 36.dp) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, DesktopStrings["back", "Back"], tint = Ink, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(8.dp))
            val placeholder = DesktopStrings["color_theme_name_hint", "Theme name"]
            val fieldShape = RoundedCornerShape(12.dp)
            BasicTextField(
                value = draft.name,
                onValueChange = { draft = draft.copy(name = it.take(ColorThemes.MAX_NAME_LENGTH)) },
                singleLine = true,
                textStyle = MaterialTheme.typography.titleLarge.copy(color = Ink),
                cursorBrush = SolidColor(DesktopAccent),
                modifier = Modifier
                    .weight(1f)
                    .clip(fieldShape)
                    .background(Ink.copy(alpha = 0.07f))
                    .border(1.dp, Ink.copy(alpha = 0.10f), fieldShape)
                    .padding(horizontal = 14.dp, vertical = 9.dp),
                decorationBox = { inner ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f)) {
                            if (draft.name.isEmpty()) {
                                Text(placeholder, style = MaterialTheme.typography.titleLarge, color = DesktopSecondary)
                            }
                            inner()
                        }
                        Icon(Icons.Rounded.Edit, null, tint = DesktopSecondary, modifier = Modifier.size(16.dp))
                    }
                },
            )
            Spacer(Modifier.width(12.dp))
            Button(
                onClick = ::save,
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(containerColor = DesktopAccent, contentColor = InkInverse),
            ) { Text(DesktopStrings["save", "Save"]) }
        }

        Row(Modifier.weight(1f).fillMaxWidth()) {
            // The screen, as large as the column lets it be, with the screens to pick from under it.
            BoxWithConstraints(Modifier.weight(1f)) {
                val scale = (maxWidth / PREVIEW_WINDOW_WIDTH).coerceIn(0.25f, 0.75f)
                Column {
                    DesktopThemePreviewWindow(theme = draft, dark = editingDark, screen = screen, scale = scale)
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DesktopThemePreviewScreen.entries.forEach { option ->
                            FilterChip(
                                colors = desktopChipColors(),
                                selected = option == screen,
                                onClick = { screen = option },
                                label = { Text(option.label) },
                            )
                        }
                    }
                    Text(
                        DesktopStrings["color_theme_editor_footer", "Changes show in the previews as you make them. Save keeps the theme and puts it on."],
                        color = DesktopSecondary,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 12.dp),
                    )
                }
            }
            Spacer(Modifier.width(24.dp))
            Column(
                Modifier
                    .width(380.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 28.dp),
            ) {
                LookChips(
                    dark = editingDark,
                    lightLabel = DesktopStrings["color_theme_light_look", "Light look"],
                    darkLabel = DesktopStrings["color_theme_dark_look", "Dark look"],
                    onDark = { editingDark = it },
                )
                Spacer(Modifier.height(12.dp))
                val issues = palette.contrastIssues()
                AnimatedVisibility(visible = issues.isNotEmpty(), enter = expandVertically(), exit = shrinkVertically()) {
                    ContrastBanner(onFix = { update(palette.fixContrast()) })
                }

                EditorGroup(DesktopStrings["color_theme_colours", "Colours"]) {
                    ColorRole.entries.filter { it != ColorRole.GRADIENT_BOTTOM }.forEachIndexed { index, role ->
                        if (index > 0) SettingsDivider()
                        ColorRoleRow(
                            role = role,
                            palette = palette,
                            open = openRole == role,
                            onToggle = { openRole = if (openRole == role) null else role },
                            onChange = { update(role.set(palette, it)) },
                        )
                    }
                }

                EditorGroup(DesktopStrings["color_theme_page", "Page"]) {
                    val gradient = palette.gradient != null
                    Row(Modifier.padding(vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            colors = desktopChipColors(),
                            selected = !gradient,
                            onClick = { if (gradient) update(palette.copy(gradient = null, card = palette.opaqueCard)) },
                            label = { Text(DesktopStrings["color_theme_page_flat", "Solid"]) },
                        )
                        FilterChip(
                            colors = desktopChipColors(),
                            selected = gradient,
                            onClick = {
                                if (!gradient) {
                                    val foot = ensureContrast(palette.background.shiftHueBy(40f), palette.background, 1.25f)
                                    update(palette.copy(gradient = gradientBetween(palette.background, foot)))
                                }
                            },
                            label = { Text(DesktopStrings["color_theme_page_gradient", "Gradient"]) },
                        )
                    }
                    if (gradient) {
                        SettingsDivider()
                        ColorRoleRow(
                            role = ColorRole.GRADIENT_BOTTOM,
                            palette = palette,
                            open = openRole == ColorRole.GRADIENT_BOTTOM,
                            onToggle = { openRole = if (openRole == ColorRole.GRADIENT_BOTTOM) null else ColorRole.GRADIENT_BOTTOM },
                            onChange = { update(ColorRole.GRADIENT_BOTTOM.set(palette, it)) },
                        )
                    }
                }

                EditorGroup(DesktopStrings["color_theme_shortcuts", "Shortcuts"]) {
                    ShortcutRow(
                        Icons.Rounded.AutoAwesome,
                        DesktopStrings["color_theme_from_accent", "Build from the accent"],
                        DesktopStrings["color_theme_from_accent_subtitle", "A matching page, cards and text for the accent you picked"],
                    ) {
                        val built = paletteFromAccent(palette.accent, editingDark, tint = 0.45f)
                        update(built.copy(gradient = palette.gradient?.let { listOf(built.background) + it.drop(1) }))
                    }
                    SettingsDivider()
                    ShortcutRow(
                        Icons.Rounded.Brightness6,
                        if (editingDark) {
                            DesktopStrings["color_theme_make_light", "Make the light look from this one"]
                        } else {
                            DesktopStrings["color_theme_make_dark", "Make the dark look from this one"]
                        },
                        DesktopStrings["color_theme_mirror_subtitle", "Same colours, with light and dark turned over"],
                    ) {
                        draft = draft.withPalette(!editingDark, palette.mirrored())
                        editingDark = !editingDark
                    }
                    SettingsDivider()
                    ShortcutRow(
                        Icons.Rounded.Undo,
                        DesktopStrings["color_theme_undo_changes", "Undo all changes"],
                        null,
                        enabled = dirty,
                    ) { draft = original }
                }
            }
        }
    }

    if (DesktopThemeEditorGuard.askingToLeave) {
        DesktopAlertDialog(
            onDismissRequest = { DesktopThemeEditorGuard.askingToLeave = false },
            title = { Text(DesktopStrings["color_theme_unsaved_title", "Save your changes?"]) },
            text = { Text(DesktopStrings["color_theme_unsaved_body", "This theme has changes that haven't been saved."]) },
            confirmButton = {
                TextButton(onClick = {
                    DesktopThemeEditorGuard.askingToLeave = false
                    save()
                }) { Text(DesktopStrings["save", "Save"], color = Ink, fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { DesktopThemeEditorGuard.askingToLeave = false }) {
                        Text(DesktopStrings["cancel", "Cancel"], color = Ink)
                    }
                    TextButton(onClick = {
                        DesktopThemeEditorGuard.askingToLeave = false
                        DesktopThemeEditorGuard.dirty = false
                        draft = original
                        onDone()
                    }) { Text(DesktopStrings["color_theme_discard", "Discard"], color = DesktopDestructive) }
                }
            },
        )
    }
}

/** A heading and a rounded card of rows, as the Settings groups are drawn. */
@Composable
private fun EditorGroup(title: String, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(bottom = 18.dp)) {
        Text(
            title.uppercase(),
            color = DesktopSecondary,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = 6.dp, top = 8.dp, bottom = 8.dp),
        )
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(horizontal = 16.dp, vertical = 2.dp),
        ) { content() }
    }
}

@Composable
private fun ShortcutRow(icon: ImageVector, title: String, subtitle: String?, enabled: Boolean = true, onClick: () -> Unit) {
    val alpha = if (enabled) 1f else 0.4f
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = Ink.copy(alpha = alpha), modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = Ink.copy(alpha = alpha))
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = DesktopSecondary.copy(alpha = alpha))
            }
        }
    }
}

@Composable
private fun ContrastBanner(onFix: () -> Unit) {
    Row(
        Modifier
            .padding(bottom = 10.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(WARNING.copy(alpha = 0.16f))
            .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Warning, null, tint = WARNING, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Text(
            DesktopStrings["color_theme_low_contrast", "Some text or the accent may be hard to read on these colours."],
            style = MaterialTheme.typography.bodyMedium,
            color = Ink,
            modifier = Modifier.weight(1f),
        )
        TextButton(onClick = onFix) { Text(DesktopStrings["color_theme_fix", "Fix"], color = DesktopAccent, fontWeight = FontWeight.SemiBold) }
    }
}

/** One colour of the look: its swatch, name and value, and the picker under it while open. */
@Composable
private fun ColorRoleRow(role: ColorRole, palette: ThemePalette, open: Boolean, onToggle: () -> Unit, onChange: (Color) -> Unit) {
    val color = role.get(palette)
    val contrast = role.contrast(palette)
    val low = contrast != null && contrast.first < contrast.second
    val ratioText = contrast?.let { String.format(Locale.ROOT, "%.1f:1", it.first) }
    Column {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggle)
                .padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(if (color.alpha >= 1f) color else androidx.compose.ui.graphics.lerp(palette.background, color.copy(alpha = 1f), color.alpha))
                    .border(1.dp, DesktopSecondary.copy(alpha = 0.35f), CircleShape),
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(role.title(), style = MaterialTheme.typography.bodyLarge, color = Ink)
                Text(role.subtitle(), style = MaterialTheme.typography.bodySmall, color = DesktopSecondary, maxLines = 2)
            }
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(color.hexRgb(), style = MaterialTheme.typography.labelMedium, color = DesktopSecondary)
                if (ratioText != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (low) {
                            Icon(Icons.Rounded.Warning, null, tint = WARNING, modifier = Modifier.size(12.dp))
                            Spacer(Modifier.width(3.dp))
                        }
                        Text(ratioText, style = MaterialTheme.typography.labelSmall, color = if (low) WARNING else DesktopSecondary)
                    }
                }
            }
            Spacer(Modifier.width(6.dp))
            Icon(if (open) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null, tint = DesktopSecondary, modifier = Modifier.size(20.dp))
        }
        AnimatedVisibility(visible = open, enter = expandVertically(), exit = shrinkVertically()) {
            ColorPicker(
                color = color.copy(alpha = 1f),
                suggestions = suggestionsFor(role, palette),
                onColorChange = onChange,
                modifier = Modifier.padding(bottom = 14.dp),
            )
        }
    }
}

/** Colours worth a single click: the look's own others, the accent's neighbours, and the plain ends. */
private fun suggestionsFor(role: ColorRole, p: ThemePalette): List<Color> {
    val own = listOf(p.background, p.opaqueCard, p.accent, p.text, p.secondaryText)
    val neighbours = listOf(-60f, -30f, 30f, 60f, 150f, 180f).map { p.accent.shiftHueBy(it) }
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

/** [this] turned [degrees] round the colour wheel, through java.awt's HSB, which the PC has to hand. */
private fun Color.shiftHueBy(degrees: Float): Color {
    val hsb = toHsb()
    return hsbColor(((hsb[0] + degrees / 360f) % 1f + 1f) % 1f, hsb[1], hsb[2])
}

private fun Color.toHsb(): FloatArray {
    val argb = toArgb()
    return java.awt.Color.RGBtoHSB((argb shr 16) and 0xFF, (argb shr 8) and 0xFF, argb and 0xFF, null)
}

private fun hsbColor(h: Float, s: Float, b: Float): Color = Color(0xFF000000.toInt() or (java.awt.Color.HSBtoRGB(h, s, b) and 0xFFFFFF))

/**
 * A colour picker: saturation and brightness on a square, hue on a bar beneath it, a field for a
 * #RRGGBB value, and a row of suggestions. Drags report as they go, so the screen follows the pointer.
 */
@Composable
private fun ColorPicker(color: Color, suggestions: List<Color>, onColorChange: (Color) -> Unit, modifier: Modifier = Modifier) {
    // Held as hue, saturation and value rather than read back from the colour each time: a grey
    // has no hue, and dragging through one must not lose it.
    var lastSent by remember { mutableStateOf<Color?>(null) }
    val start = remember { color.toHsb() }
    var hue by remember { mutableFloatStateOf(start[0]) }
    var sat by remember { mutableFloatStateOf(start[1]) }
    var value by remember { mutableFloatStateOf(start[2]) }
    if (color != lastSent) {
        val now = color.toHsb()
        if (now[1] > 0.01f) hue = now[0]
        sat = now[1]
        value = now[2]
        lastSent = color
    }
    fun send() {
        val c = hsbColor(hue, sat, value)
        lastSent = c
        onColorChange(c)
    }
    val pureHue = hsbColor(hue, 1f, 1f)
    Column(modifier) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(150.dp)
                .clip(RoundedCornerShape(12.dp))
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
                drawCircle(Color.White, radius = 9.dp.toPx(), center = center, style = Stroke(2.5.dp.toPx()))
                drawCircle(Color.Black.copy(alpha = 0.35f), radius = 11.dp.toPx(), center = center, style = Stroke(1.dp.toPx()))
            }
        }
        Spacer(Modifier.height(10.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(20.dp)
                .clip(RoundedCornerShape(10.dp))
                .pointerInput(Unit) {
                    fun at(p: Offset) {
                        hue = (p.x / size.width).coerceIn(0f, 0.9999f)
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
                val r = size.height / 2f
                val x = (hue * size.width).coerceIn(r, size.width - r)
                drawCircle(Color.White, radius = r - 2.dp.toPx(), center = Offset(x, r), style = Stroke(2.5.dp.toPx()))
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            HexField(color = color, onColor = onColorChange)
            Spacer(Modifier.width(10.dp))
            FlowRowOfSwatches(suggestions, color, onColorChange, Modifier.weight(1f))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FlowRowOfSwatches(suggestions: List<Color>, color: Color, onColorChange: (Color) -> Unit, modifier: Modifier) {
    FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        suggestions.forEach { s ->
            Box(
                Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(s)
                    .border(
                        if (s == color) 2.dp else 1.dp,
                        if (s == color) DesktopAccent else DesktopSecondary.copy(alpha = 0.35f),
                        CircleShape,
                    )
                    .clickable { onColorChange(s) },
            )
        }
    }
}

private val HUES = listOf(0f, 1f / 6, 2f / 6, 3f / 6, 4f / 6, 5f / 6, 0.9999f).map { hsbColor(it, 1f, 1f) }

/** #RRGGBB, typed: taken up as soon as it is a whole colour, left alone until then. */
@Composable
private fun HexField(color: Color, onColor: (Color) -> Unit) {
    var text by remember { mutableStateOf(color.hexRgb()) }
    LaunchedEffect(color) { if (parseHex(text) != color) text = color.hexRgb() }
    val shape = RoundedCornerShape(10.dp)
    BasicTextField(
        value = text,
        onValueChange = { raw ->
            val cleaned = "#" + raw.uppercase(Locale.ROOT).filter { it in "0123456789ABCDEF" }.take(6)
            text = cleaned
            parseHex(cleaned)?.let(onColor)
        },
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyMedium.copy(color = Ink),
        cursorBrush = SolidColor(DesktopAccent),
        modifier = Modifier
            .width(92.dp)
            .clip(shape)
            .background(Ink.copy(alpha = 0.07f))
            .border(1.dp, Ink.copy(alpha = 0.10f), shape)
            .padding(horizontal = 10.dp, vertical = 7.dp),
    )
}

private fun parseHex(text: String): Color? {
    val hex = text.removePrefix("#")
    if (hex.length != 6) return null
    return hex.toLongOrNull(16)?.let { Color((0xFF000000 or it).toInt()) }
}
