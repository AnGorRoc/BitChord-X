package com.music.bitchord.desktop

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CropSquare
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import bitchord.desktopapp.generated.resources.Res
import bitchord.desktopapp.generated.resources.logo_mark
import com.music.bitchord.ui.icons.BitChordIcons
import com.music.bitchord.ui.theme.ColorTheme
import com.music.bitchord.ui.theme.DesktopThemeColors
import com.music.bitchord.ui.theme.Ink
import com.music.bitchord.ui.theme.LocalDesktopDark
import com.music.bitchord.ui.theme.LocalDesktopTheme
import org.jetbrains.compose.resources.painterResource
import kotlin.math.roundToInt

/** The PC's screens a colour theme is tried on. */
internal enum class DesktopThemePreviewScreen(val labelKey: String, val fallback: String) {
    HOME("color_theme_preview_home", "Home"),
    ALBUM("color_theme_preview_album", "Album"),
    SETTINGS("color_theme_preview_settings", "Settings"),
    ;

    val label: String get() = DesktopStrings[labelKey, fallback]
}

/** The size the window is drawn at before it is scaled down: a common laptop window. */
internal val PREVIEW_WINDOW_WIDTH = 1180.dp
internal val PREVIEW_WINDOW_HEIGHT = 740.dp

/**
 * [screen] in [theme]'s [dark] or light look, drawn as the whole window — sidebar, page and the
 * player's capsule — at [scale] of its size. Taps on it go to [onClick], not to the window inside.
 */
@Composable
internal fun DesktopThemePreviewWindow(
    theme: ColorTheme,
    dark: Boolean,
    screen: DesktopThemePreviewScreen,
    scale: Float,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    val shape = RoundedCornerShape((14 * scale).coerceAtLeast(6f).dp)
    Box(
        modifier
            .clip(shape)
            .border(1.dp, DesktopDivider, shape),
    ) {
        Box(Modifier.scaledLayout(scale, PREVIEW_WINDOW_WIDTH, PREVIEW_WINDOW_HEIGHT)) {
            DesktopPreviewColors(theme, dark) { PreviewWindow(screen) }
        }
        // Over the window, so its buttons never take the click.
        Box(
            Modifier
                .matchParentSize()
                .then(
                    if (onClick != null) {
                        Modifier.clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onClick,
                        )
                    } else {
                        Modifier.clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {},
                        )
                    },
                ),
        )
    }
}

/** Draws [content] as the app would in [theme]'s [dark] or light look: the root's own providers. */
@Composable
internal fun DesktopPreviewColors(theme: ColorTheme, dark: Boolean, content: @Composable () -> Unit) {
    val colors = remember(theme, dark) { if (theme.isOriginal) null else DesktopThemeColors(theme.palette(dark)) }
    CompositionLocalProvider(
        LocalDesktopDark provides dark,
        LocalDesktopTheme provides colors,
    ) {
        MaterialTheme(colorScheme = desktopColorScheme(), typography = MaterialTheme.typography) {
            CompositionLocalProvider(LocalContentColor provides Ink) { content() }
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

/*
 * What follows is the window's own pieces with everything but their looks taken out: no state, no
 * loading, no taps, no artwork to fetch. Each keeps the real one's name in its KDoc and copies its
 * sizes, shapes, type and colour roles — so when one of those changes, the copy here follows it.
 *
 * Where the real piece chooses between frosted glass and a solid fill, the copy takes the solid
 * one the app draws under "Reduce dynamic blur": there is no page behind a sketch to blur.
 */

/** [DesktopFrame] with [DesktopPageBackdrop]'s plain page: sidebar, page, and the capsule over it. */
@Composable
private fun PreviewWindow(screen: DesktopThemePreviewScreen) {
    val gradient = LocalDesktopTheme.current?.gradient
    Box(
        Modifier
            .fillMaxSize()
            .background(DesktopBackground)
            .then(
                if (gradient != null && gradient.size >= 2) {
                    Modifier.background(Brush.verticalGradient(gradient))
                } else {
                    Modifier
                },
            ),
    ) {
        Row(Modifier.fillMaxSize()) {
            PreviewSidebar(
                selected = when (screen) {
                    DesktopThemePreviewScreen.HOME -> SidebarRow.HOME
                    DesktopThemePreviewScreen.ALBUM -> SidebarRow.LIBRARY
                    DesktopThemePreviewScreen.SETTINGS -> null
                },
            )
            Box(Modifier.weight(1f).fillMaxHeight()) {
                when (screen) {
                    DesktopThemePreviewScreen.HOME -> PreviewHome()
                    DesktopThemePreviewScreen.ALBUM -> PreviewAlbum()
                    DesktopThemePreviewScreen.SETTINGS -> PreviewSettings()
                }
                PreviewPlayerCapsule(Modifier.align(Alignment.BottomCenter))
            }
        }
        PreviewCaptionButtons(Modifier.align(Alignment.TopEnd))
    }
}

/** The window's minimise, maximise and close, as drawn when the app draws its own frame. */
@Composable
private fun PreviewCaptionButtons(modifier: Modifier) {
    Row(modifier.height(WINDOW_CAPTION_HEIGHT)) {
        listOf(Icons.Rounded.Remove, Icons.Rounded.CropSquare, Icons.Rounded.Close).forEach { icon ->
            Box(Modifier.width(46.dp).fillMaxHeight(), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = Ink.copy(alpha = 0.8f), modifier = Modifier.size(14.dp))
            }
        }
    }
}

private enum class SidebarRow { HOME, LIBRARY }

/** [DesktopSidebar]: the mark, the destinations, the playlists and the account at its foot. */
@Composable
private fun PreviewSidebar(selected: SidebarRow?) {
    val glass = DesktopSurface.copy(alpha = 0.88f)
    Box(
        Modifier
            .width(220.dp)
            .fillMaxHeight()
            .background(Brush.horizontalGradient(0f to glass, 0.93f to glass, 1f to Color.Transparent)),
    ) {
        Column(Modifier.fillMaxSize().padding(start = 12.dp, end = 12.dp, top = 14.dp, bottom = 12.dp)) {
            Row(
                Modifier.fillMaxWidth().padding(start = 8.dp, bottom = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Image(
                    painter = painterResource(Res.drawable.logo_mark),
                    contentDescription = null,
                    colorFilter = ColorFilter.tint(Ink),
                    modifier = Modifier.size(width = 28.dp, height = 18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    "BitChord",
                    color = Ink,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                )
                Box(Modifier.size(28.dp), contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.AutoMirrored.Rounded.ArrowBack,
                        null,
                        tint = DesktopSecondary.copy(alpha = 0.40f),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            PreviewSidebarItem(BitChordIcons.TabSearch, DesktopStrings["search", "Search"], false)
            PreviewSidebarItem(BitChordIcons.Home, DesktopStrings["home", "Home"], selected == SidebarRow.HOME)
            PreviewSidebarItem(BitChordIcons.TabExplore, DesktopStrings["explore", "Explore"], false)
            PreviewSidebarSection(DesktopStrings["library", "Library"])
            PreviewSidebarItem(BitChordIcons.TabLibrary, DesktopStrings["library", "Library"], selected == SidebarRow.LIBRARY)
            PreviewSidebarItem(BitChordIcons.Clock, "History", false)
            PreviewSidebarItem(BitChordIcons.Download, "Downloads", false)
            PreviewSidebarItem(BitChordIcons.Library, "Local Music", false)
            PreviewSidebarSection(DesktopStrings["playlists", "Playlists"])
            SAMPLE_PLAYLISTS.forEach { PreviewSidebarItem(Icons.AutoMirrored.Rounded.PlaylistPlay, it, false) }
            Spacer(Modifier.weight(1f))
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // DesktopAccountButton with no photo: the toolbar's wash, and a person.
                Box(
                    Modifier.size(36.dp).clip(CircleShape).background(Ink.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Person, null, tint = Ink, modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.width(6.dp))
                Text(
                    DesktopStrings["accounts", "Account"],
                    color = Ink,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                )
            }
        }
        Box(
            Modifier
                .align(Alignment.CenterEnd)
                .width(1.dp)
                .fillMaxHeight()
                .background(DesktopDivider),
        )
    }
}

/** [DesktopSidebarSection]. */
@Composable
private fun PreviewSidebarSection(title: String) {
    Text(
        title,
        modifier = Modifier.fillMaxWidth().padding(start = 9.dp, top = 18.dp, bottom = 6.dp),
        color = DesktopSecondary.copy(alpha = 0.80f),
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
    )
}

/** [DesktopSidebarItem]. */
@Composable
private fun PreviewSidebarItem(icon: ImageVector, label: String, selected: Boolean) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(7.dp))
            .background(if (selected) Ink.copy(alpha = 0.12f) else Color.Transparent)
            .padding(horizontal = 9.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = if (selected) DesktopAccent else DesktopSecondary, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(10.dp))
        Text(
            label,
            color = if (selected) Ink else DesktopSecondary,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** [DesktopPlayerCapsule] with a song on: transport, the song and its progress, and the panel buttons. */
@Composable
private fun PreviewPlayerCapsule(modifier: Modifier) {
    val shape = RoundedCornerShape(percent = 50)
    val secondary = Ink.copy(alpha = 0.70f)
    val release = SAMPLE_RELEASES[0]
    Box(modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 16.dp), contentAlignment = Alignment.BottomCenter) {
        Row(
            Modifier
                .widthIn(max = 660.dp)
                .fillMaxWidth()
                .height(52.dp)
                .clip(shape)
                // desktopPlayerGlass, solid.
                .background(com.music.bitchord.ui.theme.themed(Color(0x5216161C), Color(0x66F2F2F5)))
                .border(0.75.dp, Ink.copy(alpha = 0.10f), shape)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CapsuleIcon(BitChordIcons.Shuffle, secondary, 28.dp, 18.dp)
            Spacer(Modifier.width(2.dp))
            Row(horizontalArrangement = Arrangement.spacedBy((-4).dp), verticalAlignment = Alignment.CenterVertically) {
                CapsuleIcon(Icons.Rounded.FastRewind, Ink, 36.dp, 26.dp)
                CapsuleIcon(Icons.Rounded.Pause, Ink, 42.dp, 31.dp)
                CapsuleIcon(Icons.Rounded.FastForward, Ink, 36.dp, 26.dp)
            }
            Spacer(Modifier.width(2.dp))
            CapsuleIcon(BitChordIcons.Repeat, DesktopAccent, 28.dp, 18.dp)
            Spacer(Modifier.width(10.dp))
            Column(
                Modifier.weight(1f).fillMaxHeight().padding(horizontal = 4.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.Center,
            ) {
                Row(Modifier.fillMaxWidth().weight(1f, fill = false), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(32.dp).clip(RoundedCornerShape(6.dp)).sampleCover(release.cover))
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
                        Text(
                            SAMPLE_TRACKS[1],
                            color = Ink,
                            fontWeight = FontWeight.SemiBold,
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.5.sp),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            "${release.artist} — ${release.title}",
                            color = secondary,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.width(4.dp))
                    CapsuleIcon(Icons.Rounded.MoreHoriz, secondary, 26.dp, 17.dp)
                }
                Spacer(Modifier.height(3.dp))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(2.dp)
                        .clip(RoundedCornerShape(1.dp))
                        .background(Ink.copy(alpha = 0.16f)),
                ) {
                    Box(Modifier.fillMaxHeight().fillMaxWidth(0.38f).background(Ink))
                }
            }
            Spacer(Modifier.width(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(1.dp), verticalAlignment = Alignment.CenterVertically) {
                CapsuleIcon(BitChordIcons.LyricsQuote, secondary, 28.dp, 17.dp)
                CapsuleIcon(BitChordIcons.Queue, secondary, 28.dp, 17.dp)
            }
        }
    }
}

@Composable
private fun CapsuleIcon(icon: ImageVector, tint: Color, box: Dp, glyph: Dp) {
    Box(Modifier.size(box), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(glyph))
    }
}

/*
 * Home: the shared HomeScreen as the PC draws it — the greeting as its heading, Top Picks, then a
 * shelf of cards.
 */

@Composable
private fun PreviewHome() {
    Column(Modifier.fillMaxSize().padding(top = WINDOW_CAPTION_HEIGHT)) {
        // HomeGreetingLine.
        Text(
            text = DesktopStrings["greeting_evening", "Good evening"],
            style = MaterialTheme.typography.displayLarge.copy(
                fontSize = 30.sp,
                lineHeight = 36.sp,
                letterSpacing = androidx.compose.ui.unit.TextUnit.Unspecified,
            ),
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(start = PAGE_GUTTER_PREVIEW, end = PAGE_GUTTER_PREVIEW, top = 4.dp, bottom = 16.dp),
        )
        PreviewSectionHeader(DesktopStrings["top_picks_for_you", "Top Picks for You"])
        Row(
            Modifier.padding(horizontal = PAGE_GUTTER_PREVIEW).padding(bottom = 26.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            SAMPLE_PICKS.forEach { PreviewTopPickCard(it) }
        }
        PreviewSectionHeader(DesktopStrings["recently_played", "Recently played"])
        // A shelf runs on past the window's edge, as the real one does, rather than squeezing its last card.
        Row(
            Modifier
                .fillMaxWidth()
                .wrapContentWidth(Alignment.Start, unbounded = true)
                .padding(horizontal = PAGE_GUTTER_PREVIEW),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            SAMPLE_RELEASES.forEach { PreviewShelfCard(it) }
        }
    }
}

private val PAGE_GUTTER_PREVIEW = 16.dp

/** HomeScreen's SectionHeader. */
@Composable
private fun PreviewSectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onBackground,
        maxLines = 1,
        modifier = Modifier.padding(horizontal = PAGE_GUTTER_PREVIEW, vertical = 10.dp).fillMaxWidth(),
    )
}

private data class SamplePick(val eyebrow: String, val title: String, val subtitle: String, val cover: SampleCover)

/** TopPicksShelf's TopPickCard, for a station: its art, the mark, and the caption on it. */
@Composable
private fun PreviewTopPickCard(pick: SamplePick) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        Modifier
            .width(220.dp)
            .aspectRatio(0.75f)
            .clip(shape)
            .border(0.5.dp, Ink.copy(alpha = 0.10f), shape)
            .sampleCover(pick.cover),
    ) {
        Image(
            painter = painterResource(Res.drawable.logo_mark),
            contentDescription = null,
            colorFilter = ColorFilter.tint(Color.White),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 12.dp, end = 12.dp)
                .height(15.dp)
                .aspectRatio(730f / 484f),
        )
        Column(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 16.dp)) {
            Text(
                pick.eyebrow,
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp, lineHeight = 16.sp),
                color = Color.White.copy(alpha = 0.8f),
                maxLines = 1,
            )
            Text(
                pick.title,
                style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp, lineHeight = 21.sp, fontWeight = FontWeight.SemiBold),
                color = Color.White,
                maxLines = 2,
            )
            Text(
                pick.subtitle,
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp, lineHeight = 16.sp),
                color = Color.White.copy(alpha = 0.86f),
                maxLines = 2,
            )
        }
    }
}

/** HomeScreen's ShelfCard: the cover, then its title and subtitle. */
@Composable
private fun PreviewShelfCard(release: SampleRelease) {
    val shape = RoundedCornerShape(12.dp)
    Column(Modifier.width(150.dp)) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(shape)
                .border(0.5.dp, Ink.copy(alpha = 0.10f), shape)
                .sampleCover(release.cover),
        )
        Spacer(Modifier.height(10.dp))
        Text(
            release.title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            release.artist,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** [DesktopCollectionPage] for an album: its header and the first of its songs. */
@Composable
private fun PreviewAlbum() {
    val release = SAMPLE_RELEASES[2]
    Column(Modifier.fillMaxSize().padding(start = PAGE_GUTTER_PREVIEW, end = PAGE_GUTTER_PREVIEW, top = PAGE_GUTTER_PREVIEW + WINDOW_CAPTION_HEIGHT)) {
        Row(
            Modifier.fillMaxWidth().padding(bottom = 36.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(286.dp).clip(RoundedCornerShape(8.dp)).sampleCover(release.cover))
            Spacer(Modifier.width(30.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    "ALBUM",
                    color = DesktopSecondary,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.2.sp,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    release.title,
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                )
                Spacer(Modifier.height(6.dp))
                Text(release.artist, color = DesktopAccent, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                Spacer(Modifier.height(8.dp))
                Text("ALBUM • 2024 • 8 SONGS • 31 MIN", color = DesktopSecondary, style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(24.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    DesktopCircleButton(BitChordIcons.Shuffle, "", onClick = {})
                    DesktopPlayPill(label = "", onClick = {}, iconOnly = true)
                    DesktopCircleButton(BitChordIcons.Search, "", onClick = {})
                    DesktopCircleButton(Icons.Rounded.MoreHoriz, "", onClick = {})
                }
            }
        }
        SAMPLE_TRACKS.take(5).forEachIndexed { index, title ->
            PreviewSongRow(
                number = index + 1,
                title = title,
                subtitle = "${release.artist} · ${SAMPLE_DURATIONS[index]}",
                cover = release.cover,
                current = index == 1,
                liked = index == 1 || index == 3,
            )
        }
    }
}

/** [DesktopSongRow], numbered, with its favourite star. */
@Composable
private fun PreviewSongRow(number: Int, title: String, subtitle: String, cover: SampleCover, current: Boolean, liked: Boolean) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(DesktopGlass.copy(alpha = 0.38f))
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            "$number",
            Modifier.width(28.dp),
            color = DesktopSecondary,
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.labelSmall,
        )
        Spacer(Modifier.width(12.dp))
        Box(Modifier.size(52.dp).clip(RoundedCornerShape(8.dp)).sampleCover(cover))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                title,
                maxLines = 1,
                fontWeight = FontWeight.Medium,
                color = if (current) Ink else Ink.copy(alpha = 0.75f),
            )
            Text(subtitle, color = DesktopSecondary, style = MaterialTheme.typography.bodySmall, maxLines = 1)
        }
        Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
            Icon(
                if (liked) BitChordIcons.StarFilled else BitChordIcons.Star,
                null,
                tint = if (liked) DesktopAccent else DesktopSecondary,
            )
        }
    }
}

/** [DesktopSettingsScreen]'s first page: its title and search, its groups of rows, and a switch. */
@Composable
private fun PreviewSettings() {
    Box(Modifier.fillMaxSize().padding(top = WINDOW_CAPTION_HEIGHT), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier
                .widthIn(max = DesktopSettingsPageWidth)
                .fillMaxWidth()
                .padding(horizontal = DesktopSettingsPageGutter),
        ) {
            Row(
                Modifier.fillMaxWidth().padding(top = 20.dp, bottom = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    DesktopStrings["settings", "Settings"],
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                )
                // DesktopSearchField, empty.
                val searchShape = RoundedCornerShape(percent = 50)
                Row(
                    Modifier
                        .padding(start = 24.dp)
                        .width(280.dp)
                        .height(36.dp)
                        .clip(searchShape)
                        .background(Ink.copy(alpha = 0.07f))
                        .border(1.dp, Ink.copy(alpha = 0.10f), searchShape)
                        .padding(horizontal = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(BitChordIcons.Search, null, tint = DesktopSecondary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(DesktopStrings["settings_search_hint", "Search settings"], color = DesktopSecondary, maxLines = 1)
                }
            }
            Column(Modifier.padding(top = 12.dp)) {
                PreviewSettingsGroup(null) {
                    PreviewNavigationRow(
                        Icons.Rounded.Person,
                        DesktopStrings["account_integrations", "Account & integrations"],
                        DesktopStrings["d_discord_rich_presence_last_fm_and_listenbrainz", "Discord rich presence, Last.fm and ListenBrainz"],
                    )
                    SettingsDivider(indent = 36.dp)
                    PreviewNavigationRow(
                        Icons.Rounded.Groups,
                        DesktopStrings["listen_together", "Listen together"],
                        DesktopStrings["listen_together_create_subtitle", "Start a party and share the code."],
                    )
                }
                PreviewSettingsGroup(null) {
                    DesktopSettingsCategory.entries.take(4).forEachIndexed { index, category ->
                        if (index > 0) SettingsDivider(indent = 36.dp)
                        PreviewNavigationRow(category.icon, category.title(), null)
                    }
                }
                PreviewSettingsGroup(DesktopStrings["appearance", "Appearance"]) {
                    Column(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
                        Text(DesktopStrings["theme", "Theme"], fontWeight = FontWeight.Medium)
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("system" to "System", "light" to "Light", "dark" to "Dark").forEachIndexed { index, (key, fallback) ->
                                FilterChip(
                                    colors = desktopChipColors(),
                                    selected = index == 0,
                                    onClick = {},
                                    label = { Text(DesktopStrings[key, fallback]) },
                                )
                            }
                        }
                    }
                    PreviewToggleRow(
                        DesktopStrings["reduce_animation", "Reduce animation"],
                        DesktopStrings["reduce_animation_subtitle", "Simpler transitions and motion across the app"],
                        checked = true,
                    )
                }
            }
        }
    }
}

/** [SettingsGroup]: its heading, and the rows on a rounded card. */
@Composable
private fun PreviewSettingsGroup(title: String?, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(bottom = 22.dp)) {
        if (title != null) {
            Text(
                title.uppercase(),
                color = DesktopSecondary,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(start = 6.dp, top = 8.dp, bottom = 8.dp),
            )
        }
        Box(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(horizontal = 16.dp, vertical = 2.dp),
        ) {
            Column(Modifier.fillMaxWidth()) { content() }
        }
    }
}

/** [SettingsNavigationRow]. */
@Composable
private fun PreviewNavigationRow(icon: ImageVector, title: String, subtitle: String?) {
    Row(Modifier.fillMaxWidth().padding(vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.onBackground, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onBackground)
            if (!subtitle.isNullOrBlank()) {
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = DesktopSecondary, maxLines = 2)
            }
        }
        Spacer(Modifier.width(10.dp))
        Icon(BitChordIcons.ChevronRight, null, tint = DesktopSecondary.copy(alpha = 0.7f), modifier = Modifier.size(19.dp))
    }
}

/** [SettingsToggle]. */
@Composable
private fun PreviewToggleRow(title: String, subtitle: String, checked: Boolean) {
    Row(Modifier.fillMaxWidth().padding(vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onBackground)
            Text(subtitle, color = DesktopSecondary, style = MaterialTheme.typography.bodyMedium, maxLines = 3)
        }
        Spacer(Modifier.width(18.dp))
        Switch(checked = checked, onCheckedChange = null, colors = desktopSwitchColors())
    }
}

/* Sample content: covers as fixed two-colour washes, so nothing has to be fetched. */

internal data class SampleCover(val from: Color, val to: Color)

private data class SampleRelease(val title: String, val artist: String, val cover: SampleCover)

private fun Modifier.sampleCover(cover: SampleCover): Modifier =
    background(Brush.linearGradient(listOf(cover.from, cover.to)))

private val SAMPLE_RELEASES = listOf(
    SampleRelease("Neon Harbour", "The Night Shift", SampleCover(Color(0xFF2B3A67), Color(0xFFE0607E))),
    SampleRelease("Paper Moons", "Lio Vega", SampleCover(Color(0xFFF2C14E), Color(0xFFF78154))),
    SampleRelease("Afterglow", "Saltwater", SampleCover(Color(0xFF1B998B), Color(0xFF2D3047))),
    SampleRelease("Low Tide", "Marisol", SampleCover(Color(0xFF5D737E), Color(0xFFC0FDFB))),
    SampleRelease("Static Bloom", "Kites", SampleCover(Color(0xFF8E3B46), Color(0xFFE1DD8F))),
    SampleRelease("Glass Rooms", "Orla", SampleCover(Color(0xFF3C1642), Color(0xFF086375))),
)

private val SAMPLE_PICKS = listOf(
    SamplePick("Station", "Your Station", "Songs you love, and more like them", SampleCover(Color(0xFFE0607E), Color(0xFF5B2A86))),
    SamplePick("Discovery", "Discovery Station", "New to you, picked from what you play", SampleCover(Color(0xFF3A1C71), Color(0xFF2B86C5))),
    SamplePick("Feel Good", "Feel-good mix", "Bright songs for an easy evening", SampleCover(Color(0xFFF78154), Color(0xFFF2C14E))),
)

private val SAMPLE_PLAYLISTS = listOf("Late drives", "Sunday morning", "Focus")

private val SAMPLE_TRACKS = listOf("Opening Lights", "Harbour Drive", "Satellite Hearts", "Slow Motion", "Last Ferry", "Blue Hour")

private val SAMPLE_DURATIONS = listOf("3:41", "4:05", "2:58", "3:22", "5:10", "3:47")
