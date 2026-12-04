package com.music.bitchord.ui.screens

import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Brightness4
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.music.bitchord.R
import com.music.bitchord.ui.components.IosSwitch
import com.music.bitchord.ui.icons.SfIcons
import com.music.bitchord.ui.theme.ColorTheme
import com.music.bitchord.ui.theme.LocalActiveColorTheme
import com.music.bitchord.ui.theme.PreviewColorTheme
import com.music.bitchord.ui.theme.cardSurface
import com.music.bitchord.ui.theme.drawPageWash
import com.music.bitchord.ui.theme.shiftHue
import kotlin.math.roundToInt

/** The screens a theme is tried on, each a sketch of the real one in the theme's colours. */
enum class ThemePreviewScreen(@param:StringRes val label: Int) {
    HOME(R.string.home),
    ALBUM(R.string.color_theme_preview_album),
    LIBRARY(R.string.library),
    SETTINGS(R.string.settings),
}

/** The size a sketch is drawn at before it is shrunk: a phone's screen, in the app's own units. */
private val SCREEN_WIDTH = 360.dp
private val SCREEN_HEIGHT = 760.dp

/**
 * A row of the app's screens drawn in [theme] — its [dark] half or its light
 * one — side by side and small, to scroll through. Every sketch is built
 * from the app's own rows, switches and cards, so what it shows is what the
 * theme will look like, not an impression of it. A tap on one opens the
 * screens full size.
 */
@Composable
fun ThemePreviewStrip(
    theme: ColorTheme,
    dark: Boolean,
    scale: Float,
    modifier: Modifier = Modifier,
) {
    var fullScreen by remember { mutableStateOf<ThemePreviewScreen?>(null) }
    val listState = rememberLazyListState()
    val openLabel = stringResource(R.string.color_theme_preview_open)
    LazyRow(
        state = listState,
        flingBehavior = rememberSnapFlingBehavior(listState),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(horizontal = GROUP_INSET),
        modifier = modifier,
    ) {
        items(ThemePreviewScreen.entries, key = { it.name }) { screen ->
            val label = stringResource(screen.label)
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                PhoneFrame(
                    scale = scale,
                    modifier = Modifier
                        .clickable(onClickLabel = openLabel) { fullScreen = screen }
                        .clearAndSetSemantics {
                            contentDescription = label
                            role = Role.Button
                        },
                ) {
                    PreviewColorTheme(theme, dark) { PreviewScreen(screen) }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
    fullScreen?.let { first ->
        ThemePreviewDialog(theme, dark, first) { fullScreen = null }
    }
}

/**
 * The screens larger, one at a time, swiped between: a closer look before
 * choosing. In the app's centred alert like every other one, the screen in
 * its card, as large as the card and the window allow.
 */
@Composable
private fun ThemePreviewDialog(
    theme: ColorTheme,
    dark: Boolean,
    first: ThemePreviewScreen,
    onDismiss: () -> Unit,
) {
    val pager = rememberPagerState(initialPage = first.ordinal) { ThemePreviewScreen.entries.size }
    val windowHeight = androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp.dp
    ThemeAlert(
        title = stringResource(ThemePreviewScreen.entries[pager.currentPage].label),
        onDismiss = onDismiss,
        body = {
            BoxWithConstraints(Modifier.fillMaxWidth().padding(top = 14.dp)) {
                // Room for the title, the dots and Close around the screen.
                val fit = minOf(maxWidth / SCREEN_WIDTH, (windowHeight - 280.dp) / SCREEN_HEIGHT)
                    .coerceIn(0.3f, 1f)
                HorizontalPager(state = pager, modifier = Modifier.fillMaxWidth()) { page ->
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        PhoneFrame(scale = fit) {
                            PreviewColorTheme(theme, dark) { PreviewScreen(ThemePreviewScreen.entries[page]) }
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            val ink = com.music.bitchord.ui.components.dialogInk()
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ThemePreviewScreen.entries.forEachIndexed { index, _ ->
                    Box(
                        Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(ink.copy(alpha = if (index == pager.currentPage) 0.9f else 0.25f)),
                    )
                }
            }
        },
    ) {
        ThemeAlertAction(label = stringResource(R.string.close), emphasised = true, onClick = onDismiss)
    }
}

/**
 * [content] laid out at a phone's full size and drawn at [scale], taking only
 * the room it is drawn in — so the sketch keeps the real proportions of
 * every row and margin rather than being squeezed into a small box.
 */
@Composable
private fun PhoneFrame(
    scale: Float,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape((36 * scale).coerceAtLeast(10f).dp)
    val ring = MaterialTheme.colorScheme.outline
    Box(
        modifier
            .clip(shape)
            .border(1.dp, ring, shape),
    ) {
        Box(Modifier.scaledLayout(scale, SCREEN_WIDTH, SCREEN_HEIGHT)) {
            content()
        }
    }
}

private fun Modifier.scaledLayout(scale: Float, width: Dp, height: Dp): Modifier = layout { measurable, _ ->
    val w = width.roundToPx()
    val h = height.roundToPx()
    val placeable = measurable.measure(Constraints.fixed(w, h))
    layout((w * scale).roundToInt(), (h * scale).roundToInt()) {
        placeable.placeWithLayer(0, 0) {
            scaleX = scale
            scaleY = scale
            transformOrigin = TransformOrigin(0f, 0f)
        }
    }
}

@Composable
private fun PreviewScreen(screen: ThemePreviewScreen) {
    val palette = LocalActiveColorTheme.current.palette
    Box(
        Modifier
            .fillMaxSize()
            .drawBehind { drawPageWash(palette.background, palette.gradient) },
    ) {
        Column(Modifier.fillMaxSize()) {
            PreviewStatusBar()
            when (screen) {
                ThemePreviewScreen.HOME -> PreviewHome()
                ThemePreviewScreen.ALBUM -> PreviewAlbum()
                ThemePreviewScreen.LIBRARY -> PreviewLibrary()
                ThemePreviewScreen.SETTINGS -> PreviewSettings()
            }
        }
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 14.dp, vertical = 16.dp),
        ) {
            if (screen != ThemePreviewScreen.SETTINGS) {
                PreviewMiniPlayer()
                Spacer(Modifier.height(8.dp))
            }
            PreviewTabBar(
                selected = when (screen) {
                    ThemePreviewScreen.HOME -> 0
                    ThemePreviewScreen.ALBUM, ThemePreviewScreen.LIBRARY -> 2
                    ThemePreviewScreen.SETTINGS -> -1
                },
            )
        }
    }
}

@Composable
private fun PreviewStatusBar() {
    val ink = MaterialTheme.colorScheme.onBackground
    Row(
        Modifier
            .fillMaxWidth()
            .height(36.dp)
            .padding(horizontal = 26.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("9:41", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.W700), color = ink)
        Spacer(Modifier.weight(1f))
        Box(Modifier.size(width = 16.dp, height = 9.dp).clip(RoundedCornerShape(2.dp)).background(ink))
        Spacer(Modifier.width(5.dp))
        Box(Modifier.size(width = 22.dp, height = 10.dp).clip(RoundedCornerShape(3.dp)).border(1.dp, ink, RoundedCornerShape(3.dp)).padding(2.dp)) {
            Box(Modifier.fillMaxSize().clip(RoundedCornerShape(1.dp)).background(ink))
        }
    }
}

/** A stand-in for a record's artwork: a wash of colours drawn from the theme's own. */
@Composable
private fun PreviewArt(seed: Int, size: Dp, corner: Dp = 8.dp) {
    val accent = MaterialTheme.colorScheme.primary
    val second = MaterialTheme.colorScheme.secondary
    val brush = remember(accent, second, seed) {
        val a = accent.shiftHue(seed * 47f)
        val b = second.shiftHue(seed * -31f)
        Brush.linearGradient(listOf(a, b))
    }
    Box(
        Modifier
            .size(size)
            .clip(RoundedCornerShape(corner))
            .background(brush),
    )
}

@Composable
private fun PreviewLargeTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.displayLarge,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 12.dp),
    )
}

@Composable
private fun PreviewShelfHeader(text: String) {
    Row(
        Modifier.padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground)
        Spacer(Modifier.width(2.dp))
        Icon(SfIcons.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun PreviewHome() {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) { PreviewLargeTitle(stringResource(R.string.home)) }
        Box(
            Modifier
                .padding(end = 20.dp)
                .size(34.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary),
            contentAlignment = Alignment.Center,
        ) {
            Text("A", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onPrimary)
        }
    }
    PreviewShelfHeader(stringResource(R.string.color_theme_sample_for_you))
    Row(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        SAMPLE_RELEASES.take(2).forEachIndexed { i, (title, artist) ->
            Column(Modifier.width(154.dp)) {
                PreviewArt(seed = i, size = 154.dp, corner = 10.dp)
                Spacer(Modifier.height(6.dp))
                Text(title, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onBackground, maxLines = 1)
                Text(artist, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
        }
    }
    PreviewShelfHeader(stringResource(R.string.color_theme_sample_recent))
    Row(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        SAMPLE_RELEASES.drop(2).take(3).forEachIndexed { i, (title, _) ->
            Column(Modifier.width(100.dp)) {
                PreviewArt(seed = i + 2, size = 100.dp)
                Spacer(Modifier.height(5.dp))
                Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onBackground, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun PreviewAlbum() {
    val scheme = MaterialTheme.colorScheme
    Row(Modifier.padding(horizontal = 14.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(SfIcons.ArrowBack, null, tint = scheme.primary, modifier = Modifier.size(24.dp))
        Spacer(Modifier.weight(1f))
        Icon(SfIcons.MoreHoriz, null, tint = scheme.primary, modifier = Modifier.size(24.dp))
    }
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(6.dp))
        PreviewArt(seed = 3, size = 210.dp, corner = 12.dp)
        Spacer(Modifier.height(14.dp))
        Text(SAMPLE_RELEASES[0].first, style = MaterialTheme.typography.titleLarge, color = scheme.onBackground)
        Text(SAMPLE_RELEASES[0].second, style = MaterialTheme.typography.titleMedium, color = scheme.primary)
        Text("Synthpop · 2026", style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
        Spacer(Modifier.height(14.dp))
        Row(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            PreviewButton(SfIcons.Play, stringResource(R.string.play), Modifier.weight(1f))
            PreviewButton(SfIcons.Shuffle, stringResource(R.string.shuffle), Modifier.weight(1f))
        }
    }
    Spacer(Modifier.height(10.dp))
    SAMPLE_TRACKS.forEachIndexed { i, track ->
        val playing = i == 1
        Row(
            Modifier
                .fillMaxWidth()
                .height(46.dp)
                .padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.width(26.dp)) {
                if (playing) {
                    PreviewEqualizerBars(scheme.primary)
                } else {
                    Text("${i + 1}", style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
                }
            }
            Text(
                track,
                style = MaterialTheme.typography.bodyLarge,
                color = if (playing) scheme.primary else scheme.onBackground,
                modifier = Modifier.weight(1f),
                maxLines = 1,
            )
            Icon(SfIcons.MoreHoriz, null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
        }
        HorizontalDivider(Modifier.padding(start = 46.dp), thickness = 0.5.dp, color = scheme.outline)
    }
}

@Composable
private fun PreviewEqualizerBars(color: Color) {
    Canvas(Modifier.size(14.dp)) {
        val bar = size.width / 5f
        listOf(0.55f, 1f, 0.7f).forEachIndexed { i, h ->
            drawRect(
                color,
                topLeft = androidx.compose.ui.geometry.Offset(i * bar * 2f, size.height * (1f - h)),
                size = androidx.compose.ui.geometry.Size(bar, size.height * h),
            )
        }
    }
}

@Composable
private fun PreviewButton(icon: ImageVector, label: String, modifier: Modifier) {
    Row(
        modifier
            .height(44.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(cardSurface()),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun PreviewLibrary() {
    val scheme = MaterialTheme.colorScheme
    PreviewLargeTitle(stringResource(R.string.library))
    Row(
        Modifier
            .padding(horizontal = 20.dp)
            .fillMaxWidth()
            .height(38.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(cardSurface())
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Search, null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(stringResource(R.string.search), style = MaterialTheme.typography.bodyLarge, color = scheme.onSurfaceVariant)
    }
    Spacer(Modifier.height(8.dp))
    listOf(
        SfIcons.PlaylistPlay to R.string.playlists,
        SfIcons.Artist to R.string.artists,
        SfIcons.Album to R.string.albums,
        SfIcons.MusicNote to R.string.songs,
        SfIcons.Downloaded to R.string.downloads,
    ).forEach { (icon, label) ->
        Row(
            Modifier
                .fillMaxWidth()
                .height(48.dp)
                .padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, null, tint = scheme.primary, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(14.dp))
            Text(stringResource(label), style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.W400), color = scheme.onBackground, modifier = Modifier.weight(1f))
            Chevron()
        }
        HorizontalDivider(Modifier.padding(start = 58.dp), thickness = 0.5.dp, color = scheme.outline)
    }
    PreviewShelfHeader(stringResource(R.string.color_theme_sample_added))
    Row(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        SAMPLE_RELEASES.drop(1).take(2).forEachIndexed { i, (title, artist) ->
            Column(Modifier.width(154.dp)) {
                PreviewArt(seed = i + 5, size = 154.dp, corner = 10.dp)
                Spacer(Modifier.height(6.dp))
                Text(title, style = MaterialTheme.typography.bodyMedium, color = scheme.onBackground, maxLines = 1)
                Text(artist, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant, maxLines = 1)
            }
        }
    }
}

@Composable
private fun PreviewSettings() {
    SettingsPageTitle(stringResource(R.string.settings))
    SettingsGroup(header = stringResource(R.string.appearance)) {
        SettingsRow(icon = Icons.Rounded.Brightness4, title = stringResource(R.string.theme), value = LocalActiveColorTheme.current.theme.displayName())
        SegmentedControl(
            options = listOf(stringResource(R.string.system), stringResource(R.string.light), stringResource(R.string.dark)),
            selectedIndex = if (LocalActiveColorTheme.current.dark) 2 else 1,
            onSelect = {},
            modifier = Modifier.padding(start = ROW_INSET, end = ROW_INSET, bottom = 14.dp),
        )
        RowDivider()
        SettingsRow(
            icon = SfIcons.AutoAwesome,
            title = stringResource(R.string.liquid_glass),
            trailing = { IosSwitch(checked = true, onCheckedChange = null) },
        )
        RowDivider()
        SettingsRow(
            icon = SfIcons.MotionPhotosOff,
            title = stringResource(R.string.reduce_animation),
            trailing = { IosSwitch(checked = false, onCheckedChange = null) },
        )
        RowDivider()
        SettingsRow(icon = SfIcons.Font, title = stringResource(R.string.font), value = "SF Pro")
    }
    SettingsGroup(
        header = stringResource(R.string.color_theme_sample_more),
        footer = stringResource(R.string.color_theme_sample_footer),
    ) {
        SettingsRow(icon = SfIcons.GraphicEq, title = stringResource(R.string.color_theme_sample_row), onClick = {})
    }
    Spacer(Modifier.height(16.dp))
    Box(
        Modifier
            .padding(horizontal = GROUP_INSET)
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.primary),
        contentAlignment = Alignment.Center,
    ) {
        Text(stringResource(R.string.apply), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onPrimary)
    }
}

@Composable
private fun PreviewMiniPlayer() {
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier
            .fillMaxWidth()
            .height(58.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(scheme.surfaceVariant)
            .padding(horizontal = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PreviewArt(seed = 1, size = 40.dp, corner = 7.dp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(SAMPLE_TRACKS[1], style = MaterialTheme.typography.bodyLarge, color = scheme.onBackground, maxLines = 1)
            Text(SAMPLE_RELEASES[0].second, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant, maxLines = 1)
        }
        Icon(SfIcons.Play, null, tint = scheme.onBackground, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(14.dp))
        Icon(SfIcons.PlayNext, null, tint = scheme.onBackground, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(6.dp))
    }
}

@Composable
private fun PreviewTabBar(selected: Int) {
    val scheme = MaterialTheme.colorScheme
    val tabs = listOf(
        SfIcons.PlayCircle to R.string.home,
        SfIcons.Apps to R.string.explore,
        SfIcons.LibraryMusic to R.string.library,
        null to R.string.search,
    )
    Row(
        Modifier
            .fillMaxWidth()
            .height(62.dp)
            .clip(RoundedCornerShape(31.dp))
            .background(scheme.surfaceVariant)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        tabs.forEachIndexed { i, (icon, label) ->
            val tint = if (i == selected) scheme.primary else scheme.onSurfaceVariant
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                if (icon != null) {
                    Icon(icon, null, tint = tint, modifier = Modifier.size(24.dp))
                } else {
                    Icon(Icons.Rounded.Search, null, tint = tint, modifier = Modifier.size(24.dp))
                }
                Text(stringResource(label), style = MaterialTheme.typography.labelSmall, color = tint, maxLines = 1)
            }
        }
    }
}

private val SAMPLE_RELEASES = listOf(
    "Neon Harbour" to "The Night Shift",
    "Paper Moons" to "Lio Vega",
    "Afterglow" to "Saltwater",
    "Low Tide" to "Marisol",
    "Static Bloom" to "Kites",
)

private val SAMPLE_TRACKS = listOf("Opening Lights", "Harbour Drive", "Satellite Hearts", "Slow Motion", "Last Ferry")
