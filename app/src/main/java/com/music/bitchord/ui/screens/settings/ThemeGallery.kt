package com.music.bitchord.ui.screens

import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyHorizontalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.R
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.data.settings.ThemeMode
import com.music.bitchord.ui.easteregg.ViceEasterEgg
import com.music.bitchord.ui.icons.SfIcons
import com.music.bitchord.ui.theme.ColorTheme
import com.music.bitchord.ui.theme.ColorThemes
import com.music.bitchord.ui.theme.LocalActiveColorTheme
import com.music.bitchord.ui.theme.ThemeGroup
import com.music.bitchord.ui.theme.ThemePalette
import com.music.bitchord.ui.theme.activeColorTheme
import com.music.bitchord.ui.theme.DestructiveRed
import com.music.bitchord.ui.theme.drawPageWash
import kotlinx.coroutines.launch

/** What a theme is called: its own name, or the built-in one's in the app's language. */
@Composable
fun ColorTheme.displayName(): String = when {
    nameRes != 0 -> stringResource(nameRes)
    name.isNotBlank() -> name
    else -> stringResource(R.string.color_theme_untitled)
}

/** A name for a new theme of the person's own that none of theirs has yet. */
internal fun nextCustomName(context: Context, base: String?, existing: List<ColorTheme>): String {
    val taken = existing.map { it.name.lowercase() }.toSet()
    if (base != null) {
        val first = context.getString(R.string.color_theme_copy_name, base).take(ColorThemes.MAX_NAME_LENGTH)
        if (first.lowercase() !in taken) return first
    }
    var n = existing.size + 1
    while (true) {
        val candidate = context.getString(R.string.color_theme_new_name, n)
        if (candidate.lowercase() !in taken) return candidate
        n++
    }
}

/**
 * Puts [theme] on, in the look that was being looked at: [dark] sets Theme to
 * Dark, otherwise Light, so the app shows what the preview showed. The easter
 * egg goes on or off with it, since it is drawn over every other.
 */
internal fun applyColorTheme(context: Context, theme: ColorTheme, dark: Boolean) {
    AppSettings.setThemeMode(if (dark) ThemeMode.DARK else ThemeMode.LIGHT)
    if (theme.id == ColorThemes.VICE_ID) {
        ViceEasterEgg.turnOn(context)
        return
    }
    if (AppSettings.viceTheme.value) ViceEasterEgg.turnOff(context)
    AppSettings.setColorTheme(theme.id)
}

/**
 * Settings → Appearance → Theme: every colour theme, tried on before it is
 * put on.
 *
 * At the top, the theme being looked at is drawn on four of the app's screens
 * at once — Home, a release, Library and Settings — in its light look or its
 * dark one, whichever the switch above them shows (it starts on the look the
 * app is in). Tapping a theme below only shows it there; nothing changes
 * until Apply, so a dozen can be tried without the app flickering through
 * them. Below the screens, what can be done with the theme being looked at:
 * put it on, make a version of one's own from it, and — for one's own —
 * change, copy, share or delete it.
 *
 * The themes sit in two rows that scroll sideways, filed by kind; the chips
 * above them jump to a kind and follow along as the rows are scrolled. The
 * person's own come first, after a tile to make a new one and a tile to bring
 * one in from a code someone shared.
 */
@Composable
fun ColorThemeGalleryPage(
    contentPadding: PaddingValues,
    /** Opens the editor on a theme: [asCopy] makes a new theme of the person's own from it. */
    onEdit: (themeId: String, asCopy: Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val custom by AppSettings.customColorThemes.collectAsStateWithLifecycle()
    val themeId by AppSettings.colorThemeId.collectAsStateWithLifecycle()
    val viceOn by AppSettings.viceTheme.collectAsStateWithLifecycle()
    val viceUnlocked by AppSettings.viceUnlocked.collectAsStateWithLifecycle()
    val tintWithPlaying by AppSettings.tintWithNowPlaying.collectAsStateWithLifecycle()
    val applied = activeColorTheme(viceOn && viceUnlocked, themeId, custom)
    val appDark = LocalActiveColorTheme.current.dark

    var candidateId by rememberSaveable { mutableStateOf(applied.id) }
    // A theme put on from elsewhere (saved in the editor, Vice from Home's
    // logo) becomes the one looked at; a rotation, which changes nothing, doesn't.
    var lastApplied by rememberSaveable { mutableStateOf(applied.id) }
    if (applied.id != lastApplied) {
        lastApplied = applied.id
        candidateId = applied.id
    }
    var previewDark by rememberSaveable { mutableStateOf(appDark) }
    var deleting by remember { mutableStateOf<ColorTheme?>(null) }

    // The person's own first, then the built-ins by kind; Vice, once found,
    // at the end of the gradients.
    val all: List<ColorTheme> = remember(custom, viceUnlocked) {
        (custom + ColorThemes.presets + listOfNotNull(ColorThemes.Vice.takeIf { viceUnlocked }))
            .sortedBy { it.group.ordinal }
    }
    val candidate = all.firstOrNull { it.id == candidateId } ?: applied
    // In use only as previewed: the same theme in its other look can still be applied.
    val isApplied = candidate.id == applied.id && previewDark == appDark

    fun importFromClipboard() {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        val text = clipboard?.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString()
        val imported = text?.let(ColorThemes::fromShareCode)
        if (imported == null) {
            Toast.makeText(context, R.string.color_theme_import_none, Toast.LENGTH_LONG).show()
            return
        }
        val name = imported.name.takeIf { n -> n.isNotBlank() && custom.none { it.name.equals(n, ignoreCase = true) } }
            ?: nextCustomName(context, imported.name.takeIf { it.isNotBlank() }, custom)
        val saved = imported.copy(name = name)
        AppSettings.saveCustomColorTheme(saved)
        candidateId = saved.id
        Toast.makeText(context, context.getString(R.string.color_theme_imported, name), Toast.LENGTH_SHORT).show()
    }

    fun share(theme: ColorTheme, name: String) {
        val code = ColorThemes.shareCode(theme)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, context.getString(R.string.color_theme_share_text, name, code))
        }
        context.startActivity(Intent.createChooser(send, context.getString(R.string.color_theme_share)))
    }

    BoxWithConstraints(modifier.fillMaxSize()) {
        val wide = maxWidth >= 600.dp
        val previewScale = if (wide) 0.42f else 0.3f
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(contentPadding),
        ) {
            SettingsPageTitle(stringResource(R.string.theme))

            // Which look the screens are drawn in.
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(start = GROUP_INSET + 4.dp, end = GROUP_INSET, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.color_theme_preview_in).uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                SegmentedControl(
                    options = listOf(stringResource(R.string.light), stringResource(R.string.dark)),
                    selectedIndex = if (previewDark) 1 else 0,
                    onSelect = { previewDark = it == 1 },
                    modifier = Modifier.width(180.dp),
                )
            }

            ThemePreviewStrip(theme = candidate, dark = previewDark, scale = previewScale)

            ThemeActions(
                theme = candidate,
                applied = isApplied,
                onApply = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    applyColorTheme(context, candidate, previewDark)
                },
                onCustomize = { onEdit(candidate.id, true) },
                onEdit = { onEdit(candidate.id, false) },
                onDuplicate = {
                    val copy = candidate.asCustom(nextCustomName(context, candidate.name, custom))
                    AppSettings.saveCustomColorTheme(copy)
                    candidateId = copy.id
                },
                onShare = { name -> share(candidate, name) },
                onDelete = { deleting = candidate },
            )

            ThemeChooser(
                themes = all,
                selectedId = candidate.id,
                appliedId = applied.id,
                dark = previewDark,
                onSelect = { theme ->
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    candidateId = theme.id
                },
                onNew = {
                    onEdit(candidate.id, true)
                },
                onImport = ::importFromClipboard,
            )

            // What else decides what is seen, said where the choice is made.
            val notes = buildList {
                add(stringResource(R.string.color_theme_note_modes))
                if (viceOn && viceUnlocked && candidate.id != ColorThemes.VICE_ID) {
                    add(stringResource(R.string.color_theme_note_vice))
                }
                if (tintWithPlaying && candidate.palette(previewDark).gradient == null) {
                    add(stringResource(R.string.color_theme_note_tint))
                }
            }
            notes.forEach { note ->
                Text(
                    text = note,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = GROUP_INSET + 4.dp, end = GROUP_INSET + 4.dp, top = 10.dp),
                )
            }
            if (tintWithPlaying && candidate.palette(previewDark).gradient == null) {
                TextButton(
                    onClick = { AppSettings.setTintWithNowPlaying(false) },
                    modifier = Modifier.padding(start = GROUP_INSET - 4.dp),
                ) {
                    Text(stringResource(R.string.color_theme_turn_off_tint), color = MaterialTheme.colorScheme.primary)
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    deleting?.let { theme ->
        val name = theme.displayName()
        ThemeAlert(
            title = stringResource(R.string.color_theme_delete_title, name),
            description = stringResource(
                if (theme.id == applied.id) R.string.color_theme_delete_in_use else R.string.color_theme_delete_body,
            ),
            onDismiss = { deleting = null },
        ) {
            ThemeAlertAction(
                label = stringResource(R.string.delete),
                emphasised = true,
                destructive = true,
                onClick = {
                    deleting = null
                    AppSettings.deleteCustomColorTheme(theme.id)
                    if (candidateId == theme.id) candidateId = AppSettings.colorThemeId.value
                },
            )
            ThemeAlertAction(label = stringResource(R.string.cancel), emphasised = false, onClick = { deleting = null })
        }
    }
}

/**
 * The theme being looked at: its name, whether it is the one on, Apply, and
 * what else can be done with it — a built-in one can be made into one's own,
 * one's own changed, copied, shared or deleted.
 */
@Composable
private fun ThemeActions(
    theme: ColorTheme,
    applied: Boolean,
    onApply: () -> Unit,
    onCustomize: () -> Unit,
    onEdit: () -> Unit,
    onDuplicate: () -> Unit,
    onShare: (String) -> Unit,
    onDelete: () -> Unit,
) {
    val name = theme.displayName()
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = GROUP_INSET + 4.dp, end = GROUP_INSET, top = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = name,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = stringResource(theme.group.title),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.width(12.dp))
        AnimatedContent(
            targetState = applied,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "themeApply",
        ) { on ->
            if (on) {
                Row(
                    Modifier
                        .heightIn(min = 40.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(com.music.bitchord.ui.theme.cardSurface())
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(SfIcons.Check, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        stringResource(R.string.color_theme_in_use),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                Box(
                    Modifier
                        .heightIn(min = 40.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(MaterialTheme.colorScheme.primary)
                        .clickable(role = Role.Button, onClick = onApply)
                        .padding(horizontal = 22.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        stringResource(R.string.apply),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                }
            }
        }
    }
    Row(
        Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = GROUP_INSET, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        when {
            theme.isCustom -> {
                ActionChip(SfIcons.Pencil, stringResource(R.string.edit), onClick = onEdit)
                ActionChip(SfIcons.ContentCopy, stringResource(R.string.color_theme_duplicate), onClick = onDuplicate)
                ActionChip(SfIcons.Share, stringResource(R.string.share), onClick = { onShare(name) })
                ActionChip(SfIcons.Trash, stringResource(R.string.delete), tint = DestructiveRed, onClick = onDelete)
            }
            theme.id != ColorThemes.VICE_ID ->
                ActionChip(SfIcons.Pencil, stringResource(R.string.color_theme_customize), onClick = onCustomize)
            else -> Unit
        }
    }
}

@Composable
private fun ActionChip(
    icon: ImageVector,
    label: String,
    tint: Color = MaterialTheme.colorScheme.onBackground,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .heightIn(min = 36.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(com.music.bitchord.ui.theme.cardSurface())
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = tint)
    }
}

/** A tile that is not a theme: making a new one, or bringing one in. */
private sealed interface ChooserItem {
    data object New : ChooserItem
    data object Import : ChooserItem
    data class Theme(val theme: ColorTheme) : ChooserItem
}

private val TILE_WIDTH = 84.dp
private val TILE_HEIGHT = 104.dp

@Composable
private fun ThemeChooser(
    themes: List<ColorTheme>,
    selectedId: String,
    appliedId: String,
    dark: Boolean,
    onSelect: (ColorTheme) -> Unit,
    onNew: () -> Unit,
    onImport: () -> Unit,
) {
    val items: List<ChooserItem> = remember(themes) {
        listOf(ChooserItem.New, ChooserItem.Import) + themes.map { ChooserItem.Theme(it) }
    }
    val groupOf: (Int) -> ThemeGroup = { index ->
        (items.getOrNull(index) as? ChooserItem.Theme)?.theme?.group ?: ThemeGroup.CUSTOM
    }
    val groups = remember(items) {
        items.indices.map(groupOf).distinct()
    }
    val firstIndex = remember(items) {
        groups.associateWith { g -> items.indices.first { groupOf(it) == g } }
    }
    val gridState = rememberLazyGridState(
        // Opened on the theme in use, not at the start of the rows.
        initialFirstVisibleItemIndex = items.indexOfFirst { it is ChooserItem.Theme && it.theme.id == selectedId }
            .let { if (it < 0) 0 else (it - it % 2 - 2).coerceAtLeast(0) },
    )
    val scope = rememberCoroutineScope()
    val density = androidx.compose.ui.platform.LocalDensity.current
    val currentGroup by remember(items) {
        // The kind of the leftmost column still mostly in view. Two rows, so
        // a column is two items.
        derivedStateOf {
            val half = with(density) { (TILE_WIDTH / 2).roundToPx() }
            val skip = if (gridState.firstVisibleItemScrollOffset > half) 2 else 0
            groupOf(gridState.firstVisibleItemIndex + skip)
        }
    }

    // The kinds, as links into the rows below.
    Row(
        Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = GROUP_INSET, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        groups.forEach { group ->
            val on = group == currentGroup
            Box(
                Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (on) MaterialTheme.colorScheme.onBackground else com.music.bitchord.ui.theme.cardSurface())
                    .clickable(role = Role.Tab) {
                        scope.launch { gridState.animateScrollToItem(firstIndex.getValue(group)) }
                    }
                    .semantics { selected = on }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            ) {
                Text(
                    stringResource(group.title),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (on) MaterialTheme.colorScheme.background else MaterialTheme.colorScheme.onBackground,
                )
            }
        }
    }
    LazyHorizontalGrid(
        rows = GridCells.Fixed(2),
        state = gridState,
        contentPadding = PaddingValues(horizontal = GROUP_INSET, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height((TILE_HEIGHT + 22.dp) * 2 + 10.dp + 16.dp),
    ) {
        itemsIndexed(items, key = { _, item ->
            when (item) {
                ChooserItem.New -> "new"
                ChooserItem.Import -> "import"
                is ChooserItem.Theme -> item.theme.id
            }
        }) { _, item ->
            when (item) {
                ChooserItem.New -> ActionTile(SfIcons.Add, stringResource(R.string.color_theme_new), onNew)
                ChooserItem.Import -> ActionTile(SfIcons.FileDownload, stringResource(R.string.color_theme_import), onImport)
                is ChooserItem.Theme -> ThemeTile(
                    theme = item.theme,
                    dark = dark,
                    selected = item.theme.id == selectedId,
                    applied = item.theme.id == appliedId,
                    onClick = { onSelect(item.theme) },
                )
            }
        }
    }
}

@Composable
private fun ActionTile(icon: ImageVector, label: String, onClick: () -> Unit) {
    val ring = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
    Column(
        Modifier
            .width(TILE_WIDTH)
            .clip(RoundedCornerShape(16.dp))
            .clickable(role = Role.Button, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.size(TILE_WIDTH, TILE_HEIGHT),
            contentAlignment = Alignment.Center,
        ) {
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
            Icon(icon, null, tint = MaterialTheme.colorScheme.onBackground, modifier = Modifier.size(26.dp))
        }
        Spacer(Modifier.height(4.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * A theme as a tile: a page in its colours with a card on it, lines of its
 * text, a dot and a bar of its accent — enough to tell themes apart at a
 * glance. Ringed in the accent while it is the one being looked at, and
 * ticked while it is the one on.
 */
@Composable
private fun ThemeTile(
    theme: ColorTheme,
    dark: Boolean,
    selected: Boolean,
    applied: Boolean,
    onClick: () -> Unit,
) {
    val name = theme.displayName()
    val inUse = stringResource(R.string.color_theme_in_use)
    val isSelected = selected
    val palette = theme.palette(dark)
    val ring = MaterialTheme.colorScheme.primary
    val hairline = MaterialTheme.colorScheme.outline
    val shape = RoundedCornerShape(16.dp)
    Column(
        Modifier
            .width(TILE_WIDTH)
            .clip(RoundedCornerShape(16.dp))
            .clickable(role = Role.RadioButton, onClick = onClick)
            .semantics {
                this.selected = isSelected
                contentDescription = if (applied) "$name, $inUse" else name
            },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .size(TILE_WIDTH, TILE_HEIGHT)
                .then(
                    if (selected) {
                        Modifier.border(2.5.dp, ring, shape).padding(4.dp)
                    } else {
                        Modifier.border(1.dp, hairline, shape)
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
                    Icon(
                        SfIcons.Check,
                        null,
                        tint = com.music.bitchord.ui.theme.contentOn(palette.accent),
                        modifier = Modifier.size(12.dp),
                    )
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            name,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** The tile's picture of a palette. Also the editor's header swatch. */
@Composable
internal fun ThemeSwatch(palette: ThemePalette, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        drawPageWash(palette.background, palette.gradient)
        val w = size.width
        val h = size.height
        val unit = w / 12f
        // A title, and the accent's dot beside it.
        drawRoundRect(palette.text, Offset(unit * 1.5f, h * 0.12f), Size(w * 0.42f, unit * 0.9f), CornerRadius(unit))
        drawCircle(palette.accent, radius = unit * 0.95f, center = Offset(w - unit * 2.2f, h * 0.12f + unit * 0.45f))
        // A card, with two lines of text and a bar of the accent.
        val cardTop = h * 0.32f
        drawRoundRect(
            palette.card,
            Offset(unit, cardTop),
            Size(w - unit * 2f, h - cardTop - unit),
            CornerRadius(unit * 1.4f),
        )
        drawRoundRect(palette.text, Offset(unit * 2f, cardTop + unit * 1.4f), Size(w * 0.5f, unit * 0.8f), CornerRadius(unit))
        drawRoundRect(palette.secondaryText, Offset(unit * 2f, cardTop + unit * 2.9f), Size(w * 0.34f, unit * 0.7f), CornerRadius(unit))
        drawRoundRect(
            palette.accent,
            Offset(unit * 2f, h - unit * 4.2f),
            Size(w - unit * 4f, unit * 1.8f),
            CornerRadius(unit * 0.9f),
        )
    }
}
