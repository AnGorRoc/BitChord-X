package com.music.bitchord.ui.screens

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Brightness4
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.music.bitchord.R
import com.music.bitchord.sharedui.resources.Res as SharedRes
import com.music.bitchord.sharedui.resources.featured_badge
import com.music.bitchord.sharedui.resources.ic_player_next
import com.music.bitchord.sharedui.resources.shelf_recents
import com.music.bitchord.ui.components.BAR_GUTTER
import com.music.bitchord.ui.components.IosSwitch
import com.music.bitchord.ui.components.LIBRARY_GRID_SPACING
import com.music.bitchord.ui.components.LocalPlayingBarsMotion
import com.music.bitchord.ui.components.NUMBERED_ROW_DIVIDER_INSET
import com.music.bitchord.ui.components.PAGE_GUTTER
import com.music.bitchord.ui.components.PILL_INSET
import com.music.bitchord.ui.components.SHELF_CARD_WIDTH
import com.music.bitchord.ui.components.SearchPlayingBars
import com.music.bitchord.ui.components.TRACK_NUMBER_WIDTH
import com.music.bitchord.ui.components.TopBarContentGap
import com.music.bitchord.ui.components.TopBarContentHeight
import com.music.bitchord.ui.components.trackColumnWidth
import com.music.bitchord.ui.icons.BitChordIcons
import com.music.bitchord.ui.icons.SfIcons
import com.music.bitchord.ui.theme.ArtworkKeyColors
import com.music.bitchord.ui.theme.ColorTheme
import com.music.bitchord.ui.theme.LocalActiveColorTheme
import com.music.bitchord.ui.theme.PreviewColorTheme
import com.music.bitchord.ui.theme.cardSurface
import com.music.bitchord.ui.theme.drawPageWash
import com.music.bitchord.ui.theme.hsl
import com.music.bitchord.ui.theme.rememberArtworkPalette
import com.music.bitchord.ui.theme.toHsl
import kotlin.math.roundToInt
import org.jetbrains.compose.resources.painterResource as composePainterResource
import org.jetbrains.compose.resources.stringResource as composeStringResource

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

/*
 * The screens below are the app's own, with everything but their looks taken
 * out: no view models, no loading, no taps, no artwork to fetch. Each piece
 * keeps the real one's name in its KDoc, and its sizes, shapes, type and
 * colour roles are copied from it — so when one of those changes, the copy
 * here has to follow.
 *
 * Where the real page chooses between a frosted and a glass surface, the copy
 * takes the solid one the app draws under "Reduce dynamic blur": there is no
 * page behind a sketch for frost or glass to bend.
 */

/** The phone's status bar: 9:41, signal and battery, in the page's ink. Not the app's, so only roughly. */
private val STATUS_BAR = 32.dp

/** [com.music.bitchord.ui.components.topBarContentPadding] on a phone with a [STATUS_BAR]. */
private val CONTENT_TOP = STATUS_BAR + TopBarContentHeight + TopBarContentGap

@Composable
private fun PreviewScreen(screen: ThemePreviewScreen) {
    val palette = LocalActiveColorTheme.current.palette
    // The playing bars hold still: four sketches redrawing every frame for a
    // glyph nobody is watching would be the cost the real list avoids too.
    CompositionLocalProvider(LocalPlayingBarsMotion provides false) {
        Box(
            Modifier
                .fillMaxSize()
                .drawBehind { drawPageWash(palette.background, palette.gradient) },
        ) {
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState(), enabled = false),
            ) {
                when (screen) {
                    ThemePreviewScreen.HOME -> PreviewHome()
                    ThemePreviewScreen.ALBUM -> PreviewRelease()
                    ThemePreviewScreen.LIBRARY -> PreviewLibrary()
                    ThemePreviewScreen.SETTINGS -> PreviewSettings()
                }
            }
            Column(Modifier.align(Alignment.TopCenter)) {
                PreviewStatusBar()
                PreviewTopBar(screen)
            }
            Column(Modifier.align(Alignment.BottomCenter)) {
                PreviewMiniPlayer()
                Spacer(Modifier.height(8.dp))
                PreviewTabBar(
                    selected = when (screen) {
                        ThemePreviewScreen.LIBRARY, ThemePreviewScreen.ALBUM -> 2
                        else -> 0
                    },
                )
                // MorphingBottomBar's resting gap: the gesture bar's floor and 2dp.
                Spacer(Modifier.height(17.dp))
            }
        }
    }
}

@Composable
private fun PreviewStatusBar() {
    val ink = MaterialTheme.colorScheme.onBackground
    Row(
        Modifier
            .fillMaxWidth()
            .height(STATUS_BAR)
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

/** [com.music.bitchord.ui.components.thumbnailBorder], ringed for the sketch's look rather than the system's. */
@Composable
private fun Modifier.previewThumbnailBorder(shape: Shape): Modifier {
    val dark = LocalActiveColorTheme.current.dark
    return border(1.dp, if (dark) Color.White.copy(alpha = 0.15f) else Color.Black.copy(alpha = 0.15f), shape)
}

/** Where a record's artwork would be: a sample sleeve, the same in every theme, as a real one would be. */
private fun Modifier.sampleCover(cover: SampleCover): Modifier =
    background(Brush.linearGradient(listOf(cover.from, cover.to)))

// ---- The bars -------------------------------------------------------------

/** The floating surfaces' fill and rim: [com.music.bitchord.ui.components.artworkPageSurface] under Reduce dynamic blur. */
@Composable
private fun Modifier.previewChrome(shape: Shape): Modifier =
    clip(shape)
        .background(MaterialTheme.colorScheme.surface)
        .border(0.5.dp, Color.White.copy(alpha = 0.10f), shape)

/**
 * FrostedTopBar as the app mounts it: floating circles over the page, the
 * BitChord mark at the start on Home, a back circle on pages pushed over a
 * tab, and the actions pill at the end — the account on a tab, ⋯ on a
 * release, nothing in Settings.
 */
@Composable
private fun PreviewTopBar(screen: ThemePreviewScreen) {
    val scheme = MaterialTheme.colorScheme
    Box(
        Modifier
            .fillMaxWidth()
            .height(TopBarContentHeight)
            .padding(horizontal = BAR_GUTTER),
    ) {
        when (screen) {
            ThemePreviewScreen.HOME -> PreviewLogo(
                Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 4.dp)
                    .size(30.dp),
            )
            ThemePreviewScreen.ALBUM, ThemePreviewScreen.SETTINGS -> Box(
                Modifier
                    .align(Alignment.CenterStart)
                    .size(TOP_CONTROL)
                    .previewChrome(CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(SfIcons.ArrowBack, null, tint = scheme.onSurface)
            }
            ThemePreviewScreen.LIBRARY -> Unit
        }
        if (screen != ThemePreviewScreen.SETTINGS) {
            Box(
                Modifier
                    .align(Alignment.CenterEnd)
                    .size(TOP_CONTROL)
                    .previewChrome(CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                if (screen == ThemePreviewScreen.ALBUM) {
                    Icon(SfIcons.MoreHoriz, null, tint = scheme.onSurface)
                } else {
                    // TopBarAccountButton with no photo to show: the person on a filled disc.
                    Box(
                        Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(scheme.surfaceVariant)
                            .previewThumbnailBorder(CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.Person, null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

/** FrostedTopBar's TOP_CONTROL_SIZE. */
private val TOP_CONTROL = 44.dp

/**
 * GlassLogo on frost: the mark cut out of the bar's surface and inked with
 * its hue, deep on a light page and pale on a dark one.
 */
@Composable
private fun PreviewLogo(modifier: Modifier) {
    val surface = MaterialTheme.colorScheme.surface
    val dark = LocalActiveColorTheme.current.dark
    val ink = remember(surface, dark) {
        val base = surface.toHsl()
        // LOGO_INK_LIFT and LOGO_INK_DEPTH, at LOGO_FROST_INK_ALPHA over the surface.
        val lightness = if (dark) base.l + (1f - base.l) * 0.75f else base.l * 0.3f
        hsl(base.h, base.s, lightness).copy(alpha = 0.7f).compositeOver(surface)
    }
    Icon(
        painter = painterResource(R.drawable.ic_logo),
        contentDescription = null,
        tint = ink,
        modifier = modifier,
    )
}

/**
 * MiniPlayer: the pill above the tab bar — the cover, the title and artist,
 * play and next — on the bar's own surface.
 */
@Composable
private fun PreviewMiniPlayer() {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(percent = 50)
    val track = SAMPLE_TRACKS[1]
    Box(
        Modifier
            .padding(horizontal = BAR_GUTTER)
            .previewChrome(shape),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .previewThumbnailBorder(RoundedCornerShape(8.dp))
                    .sampleCover(SAMPLE_RELEASES[0].cover),
            )
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = track,
                    style = MaterialTheme.typography.titleMedium,
                    color = scheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Clip,
                )
                Text(
                    text = SAMPLE_RELEASES[0].artist,
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Clip,
                )
            }
            // The two transport cells: a 40dp slot each, half the 8dp gap
            // between them on the side facing the other.
            Box(Modifier.size(44.dp, 40.dp), contentAlignment = Alignment.CenterStart) {
                Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Pause, null, tint = scheme.onBackground, modifier = Modifier.size(32.dp))
                }
            }
            Box(Modifier.size(44.dp, 40.dp), contentAlignment = Alignment.CenterEnd) {
                Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
                    Icon(
                        painter = composePainterResource(SharedRes.drawable.ic_player_next),
                        contentDescription = null,
                        tint = scheme.onBackground,
                        modifier = Modifier
                            .size(25.dp)
                            .graphicsLayer { scaleY = 0.85f },
                    )
                }
            }
        }
    }
}

/**
 * MorphingBottomBar at rest: the tabs' pill, with the selected one lifted on
 * a tint of the accent, and the search circle beside it.
 */
@Composable
private fun PreviewTabBar(selected: Int) {
    val scheme = MaterialTheme.colorScheme
    val pill = RoundedCornerShape(percent = 50)
    val content = scheme.onSurface
    val tabs = listOf(
        BitChordIcons.Home to R.string.home,
        BitChordIcons.TabExplore to R.string.explore,
        BitChordIcons.TabLibrary to R.string.library,
    )
    Row(
        Modifier
            .padding(horizontal = BAR_GUTTER)
            .fillMaxWidth()
            .height(BAR_HEIGHT),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .weight(1f)
                .fillMaxHeight()
                .previewChrome(pill)
                .padding(horizontal = PILL_INSET, vertical = 4.dp),
        ) {
            Row(
                Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                tabs.forEachIndexed { index, (icon, label) ->
                    val isSelected = index == selected
                    val tint = if (isSelected) scheme.primary else content.copy(alpha = 0.65f)
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .then(
                                if (isSelected) {
                                    Modifier.clip(pill).background(scheme.primary.copy(alpha = 0.14f))
                                } else Modifier,
                            ),
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = tint,
                            modifier = Modifier
                                .size(24.dp)
                                .graphicsLayer {
                                    val scale = if (isSelected) 1.08f else 1f
                                    scaleX = scale
                                    scaleY = scale
                                },
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = stringResource(label),
                            style = MaterialTheme.typography.labelSmall,
                            color = tint,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
        Spacer(Modifier.width(8.dp))
        Box(
            Modifier
                .size(BAR_HEIGHT)
                .previewChrome(CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(BitChordIcons.TabSearch, null, tint = content.copy(alpha = 0.75f), modifier = Modifier.size(25.dp))
        }
    }
}

/** MorphingBottomBar's bar height, which the search circle shares. */
private val BAR_HEIGHT = 58.dp

// ---- Shared rows and cards -----------------------------------------------

/** HomeScreen's SectionHeader, with Library's "Show all" when [showAll]. */
@Composable
private fun PreviewSectionHeader(title: String, subtitle: String = "", showAll: Boolean = false) {
    Row(
        modifier = Modifier
            .padding(horizontal = PAGE_GUTTER, vertical = 10.dp)
            .fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (showAll) {
            Text(
                text = stringResource(R.string.show_all),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = 12.dp, top = 4.dp, bottom = 4.dp),
            )
        }
    }
}

/** A row of cards that would scroll sideways: here it runs off the edge instead. */
@Composable
private fun PreviewShelfRow(spacing: Dp, content: @Composable () -> Unit) {
    Row(
        Modifier
            .horizontalScroll(rememberScrollState(), enabled = false)
            .padding(horizontal = PAGE_GUTTER),
        horizontalArrangement = Arrangement.spacedBy(spacing),
    ) {
        content()
    }
}

/** HomeScreen's ShelfCard: the square cover — a disc for an artist — and its two lines. */
@Composable
private fun PreviewShelfCard(release: SampleRelease, artist: Boolean = false) {
    val shape = if (artist) CircleShape else RoundedCornerShape(12.dp)
    Column(
        horizontalAlignment = if (artist) Alignment.CenterHorizontally else Alignment.Start,
        modifier = Modifier.width(SHELF_CARD_WIDTH),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(shape)
                .previewThumbnailBorder(shape)
                .sampleCover(release.cover),
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = if (artist) release.artist else release.title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = if (artist) TextAlign.Center else TextAlign.Start,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = if (artist) stringResource(R.string.artist).replaceFirstChar { it.titlecase() } else release.artist,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = if (artist) TextAlign.Center else TextAlign.Start,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = if (artist) Modifier.fillMaxWidth() else Modifier,
        )
    }
}

/** Common's RowMoreButton: the ⋮, its circle hanging [outset] into the gutter. */
@Composable
private fun PreviewMoreButton(tint: Color, modifier: Modifier = Modifier, outset: Dp = 14.dp) {
    Box(
        modifier
            .layout { measurable, constraints ->
                val placeable = measurable.measure(constraints)
                layout((placeable.width - outset.roundToPx()).coerceAtLeast(0), placeable.height) { placeable.place(0, 0) }
            }
            .size(36.dp),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Rounded.MoreVert, null, tint = tint, modifier = Modifier.size(20.dp))
    }
}

// ---- Home -----------------------------------------------------------------

/**
 * HomeScreen as the phone mounts it (no heading of its own: the bar's mark
 * is the page's): the featured billboard, Recents four to a column and a
 * shelf of cards.
 */
@Composable
private fun PreviewHome() {
    Spacer(Modifier.height(CONTENT_TOP))
    PreviewSpotlight(
        SAMPLE_RELEASES[2],
        Modifier.padding(start = PAGE_GUTTER, end = PAGE_GUTTER, bottom = 20.dp),
    )
    // RecentShelf
    Column(Modifier.padding(bottom = 26.dp)) {
        PreviewSectionHeader(composeStringResource(SharedRes.string.shelf_recents))
        val columnWidth = trackColumnWidth(SCREEN_WIDTH)
        PreviewShelfRow(spacing = 12.dp) {
            listOf(0..3, 4..7).forEach { range ->
                Column(Modifier.width(columnWidth)) {
                    range.forEach { index ->
                        val release = SAMPLE_RELEASES[index % SAMPLE_RELEASES.size]
                        PreviewCompactTrackRow(
                            title = SAMPLE_TRACKS[index % SAMPLE_TRACKS.size],
                            subtitle = release.artist,
                            cover = release.cover,
                            playing = index == 1,
                        )
                    }
                }
            }
        }
    }
    // Shelf
    Column(Modifier.padding(bottom = 26.dp)) {
        PreviewSectionHeader(stringResource(R.string.color_theme_sample_for_you))
        PreviewShelfRow(spacing = 14.dp) {
            SAMPLE_RELEASES.drop(3).forEach { PreviewShelfCard(it) }
        }
    }
}

/** HomeScreen's HeroBillboardSpotlight: the featured record, full width, its caption over a scrim. */
@Composable
private fun PreviewSpotlight(release: SampleRelease, modifier: Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .height(210.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
            .sampleCover(release.cover),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Black.copy(alpha = 0.35f), Color.Transparent, Color.Black.copy(alpha = 0.88f)),
                    ),
                ),
        )
        Row(
            Modifier
                .align(Alignment.TopStart)
                .padding(start = 16.dp, top = 16.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color.Black.copy(alpha = 0.55f))
                .padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = composeStringResource(SharedRes.string.featured_badge),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = Color.White,
            )
        }
        Row(
            Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(start = 18.dp, end = 18.dp, bottom = 16.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(Modifier.weight(1f).padding(end = 12.dp)) {
                Text(
                    text = release.title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = release.artist,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.8f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(
                Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color.White)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(Icons.Rounded.PlayArrow, null, tint = Color.Black, modifier = Modifier.size(18.dp))
                Text(
                    text = stringResource(R.string.play),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.Black,
                )
            }
        }
    }
}

/** HomeScreen's CompactTrackRow: one of Recents' rows, with the playing bars over the cover that is playing. */
@Composable
private fun PreviewCompactTrackRow(title: String, subtitle: String, cover: SampleCover, playing: Boolean) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(48.dp)) {
            Box(
                Modifier
                    .matchParentSize()
                    .clip(RoundedCornerShape(7.dp))
                    .previewThumbnailBorder(RoundedCornerShape(7.dp))
                    .sampleCover(cover),
            )
            if (playing) SearchPlayingBars(Modifier.align(Alignment.Center))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        PreviewMoreButton(
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            outset = 0.dp,
            modifier = Modifier.padding(end = 5.dp),
        )
    }
}

// ---- A release ------------------------------------------------------------

/**
 * DetailScreen's album page: the framed sleeve, the title, credit and line of
 * facts, Shuffle · Play · Add, and the numbered running order.
 *
 * The page wears its record's colours, not the theme's, exactly as the real
 * one does: they come out of the sleeve through the same [rememberArtworkPalette],
 * light or dark as the theme is. What the theme still decides here is the
 * bars, the buttons' ink and the titles.
 */
@Composable
private fun PreviewRelease() {
    val release = SAMPLE_RELEASES[0]
    val palette = rememberArtworkPalette(
        imageUrl = null,
        keyColors = ArtworkKeyColors(background = release.cover.from, accent = release.cover.to),
    )
    val tracks = 10
    Column(
        Modifier
            .fillMaxWidth()
            .background(palette.background),
    ) {
        // ReleaseHeader, the framed sleeve.
        Column(
            Modifier
                .fillMaxWidth()
                .padding(top = CONTENT_TOP, bottom = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val sleeve = minOf(SCREEN_WIDTH * 0.76f, SCREEN_HEIGHT * 0.5f)
            Box(
                Modifier
                    .size(sleeve)
                    .shadow(18.dp, SLEEVE_SHAPE)
                    .background(palette.elevated)
                    .previewThumbnailBorder(SLEEVE_SHAPE)
                    .clip(SLEEVE_SHAPE)
                    .sampleCover(release.cover),
            )
            Spacer(Modifier.height(20.dp))
            Text(
                text = release.title,
                style = MaterialTheme.typography.headlineMedium,
                color = palette.onBackground,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = HEADER_GUTTER),
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = release.artist,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Normal, fontSize = 19.sp),
                color = palette.onBackgroundVariant,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = HEADER_GUTTER),
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = listOf(
                    stringResource(R.string.color_theme_preview_album),
                    "2026",
                    pluralStringResource(R.plurals.track_count_plural, tracks, tracks)
                        .split(' ').joinToString(" ") { word -> word.replaceFirstChar { it.titlecase() } },
                    "38 min",
                ).joinToString(" · "),
                style = MaterialTheme.typography.labelMedium,
                color = palette.onBackgroundVariant,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = HEADER_GUTTER),
            )
            Spacer(Modifier.height(18.dp))
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = HEADER_GUTTER),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PreviewCircleButton(BitChordIcons.Shuffle)
                // ActionPill, filled: Play in white whatever the palette.
                Row(
                    Modifier
                        .weight(1f)
                        .height(RELEASE_BUTTON)
                        .clip(CircleShape)
                        .background(Color.White)
                        .padding(horizontal = 24.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(BitChordIcons.Play, null, tint = Color.Black, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.play), style = MaterialTheme.typography.titleMedium, color = Color.Black, maxLines = 1)
                }
                PreviewCircleButton(BitChordIcons.Plus)
            }
        }
        // The running order: SongRow, numbered, as an album's rows are.
        SAMPLE_TRACKS.forEachIndexed { index, title ->
            PreviewNumberedSongRow(
                number = index + 1,
                title = title,
                artist = release.artist,
                duration = SAMPLE_DURATIONS[index % SAMPLE_DURATIONS.size],
                subtitleColor = palette.onBackgroundVariant,
                playing = index == 1,
            )
            if (index < SAMPLE_TRACKS.lastIndex) {
                HorizontalDivider(
                    modifier = Modifier.padding(start = NUMBERED_ROW_DIVIDER_INSET),
                    thickness = 0.5.dp,
                    color = palette.divider,
                )
            }
        }
        Spacer(Modifier.height(160.dp))
    }
}

/** DetailScreen's SLEEVE_SHAPE, HEADER_GUTTER and RELEASE_SIDE_BUTTON. */
private val SLEEVE_SHAPE = RoundedCornerShape(12.dp)
private val HEADER_GUTTER = PAGE_GUTTER + 8.dp
private val RELEASE_BUTTON = 50.dp

/** DetailScreen's CircleIconButton: a light veil with a hairline edge either side of Play. */
@Composable
private fun PreviewCircleButton(icon: ImageVector) {
    Box(
        Modifier
            .size(RELEASE_BUTTON)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.07f), CircleShape)
            .border(1.dp, Color.White.copy(alpha = 0.10f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(RELEASE_BUTTON * 0.44f))
    }
}

/** Common's SongRow with a track number, in a release's search-style playing look. */
@Composable
private fun PreviewNumberedSongRow(
    number: Int,
    title: String,
    artist: String,
    duration: String,
    subtitleColor: Color,
    playing: Boolean,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = PAGE_GUTTER, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(TRACK_NUMBER_WIDTH).height(52.dp), contentAlignment = Alignment.Center) {
            if (playing) {
                SearchPlayingBars()
            } else {
                Text("$number", style = MaterialTheme.typography.bodyLarge, color = subtitleColor, maxLines = 1)
            }
        }
        Spacer(Modifier.width(PAGE_GUTTER))
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = artist,
                style = MaterialTheme.typography.bodyMedium,
                color = subtitleColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(duration, style = MaterialTheme.typography.labelMedium, color = subtitleColor)
        PreviewMoreButton(tint = subtitleColor)
    }
}

// ---- Library --------------------------------------------------------------

/**
 * LibraryScreen: the large heading, the device's folders as a list, then the
 * Playlists shelf — the account's own, closed by the tile that makes a new
 * one — and a shelf of artists.
 */
@Composable
private fun PreviewLibrary() {
    val scheme = MaterialTheme.colorScheme
    Spacer(Modifier.height(CONTENT_TOP))
    Text(
        text = stringResource(R.string.library),
        style = MaterialTheme.typography.displayLarge,
        color = scheme.onBackground,
        modifier = Modifier.padding(horizontal = PAGE_GUTTER, vertical = 8.dp),
    )
    // LibraryLinkList
    Column(Modifier.padding(top = 4.dp, bottom = 22.dp)) {
        val links = listOf(
            Icons.Rounded.Download to R.string.downloads,
            Icons.Rounded.Folder to R.string.local_music,
        )
        links.forEachIndexed { index, (icon, label) ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 54.dp)
                    .padding(horizontal = PAGE_GUTTER),
            ) {
                Icon(icon, null, tint = scheme.primary, modifier = Modifier.size(24.dp))
                Spacer(Modifier.width(16.dp))
                Text(
                    text = stringResource(label),
                    style = MaterialTheme.typography.bodyLarge,
                    color = scheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    BitChordIcons.ChevronRight,
                    null,
                    tint = scheme.onSurfaceVariant.copy(alpha = .6f),
                    modifier = Modifier.size(20.dp),
                )
            }
            if (index < links.lastIndex) {
                HorizontalDivider(
                    modifier = Modifier.padding(start = PAGE_GUTTER + 24.dp + 16.dp),
                    thickness = 0.5.dp,
                    color = scheme.outline,
                )
            }
        }
    }
    // PlaylistShelf: your playlists first, then the tile that makes one.
    Column(Modifier.padding(bottom = 26.dp)) {
        PreviewSectionHeader(stringResource(R.string.playlists), showAll = true)
        PreviewShelfRow(spacing = LIBRARY_GRID_SPACING) {
            SAMPLE_RELEASES.drop(1).take(2).forEach { PreviewShelfCard(it) }
            PreviewNewShelfCard()
        }
    }
    Column(Modifier.padding(bottom = 26.dp)) {
        PreviewSectionHeader(stringResource(R.string.artists))
        PreviewShelfRow(spacing = LIBRARY_GRID_SPACING) {
            SAMPLE_RELEASES.drop(3).forEach { PreviewShelfCard(it, artist = true) }
        }
    }
}

/** HomeScreen's NewShelfCard: the plus on the page's card surface. */
@Composable
private fun PreviewNewShelfCard() {
    Column(Modifier.width(SHELF_CARD_WIDTH)) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(12.dp))
                .background(cardSurface()),
            contentAlignment = Alignment.Center,
        ) {
            Icon(BitChordIcons.Plus, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(34.dp))
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = stringResource(R.string.new_playlist),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = stringResource(R.string.saved_to_youtube_music),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

// ---- Settings -------------------------------------------------------------

/** The Appearance page, built from Settings' own title, groups, rows, switches and segmented control. */
@Composable
private fun PreviewSettings() {
    Spacer(Modifier.height(CONTENT_TOP))
    SettingsPageTitle(stringResource(R.string.appearance))
    SettingsGroup(header = stringResource(R.string.theme)) {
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
}

// ---- Sample content -------------------------------------------------------

/** A sample sleeve: two colours, as a record's cover might be. Content, so the same in every theme. */
private data class SampleCover(val from: Color, val to: Color)

private data class SampleRelease(val title: String, val artist: String, val cover: SampleCover)

private val SAMPLE_RELEASES = listOf(
    SampleRelease("Neon Harbour", "The Night Shift", SampleCover(Color(0xFF2B3A67), Color(0xFFE0607E))),
    SampleRelease("Paper Moons", "Lio Vega", SampleCover(Color(0xFFF2C14E), Color(0xFFF78154))),
    SampleRelease("Afterglow", "Saltwater", SampleCover(Color(0xFF1B998B), Color(0xFF2D3047))),
    SampleRelease("Low Tide", "Marisol", SampleCover(Color(0xFF5D737E), Color(0xFFC0FDFB))),
    SampleRelease("Static Bloom", "Kites", SampleCover(Color(0xFF8E3B46), Color(0xFFE1DD8F))),
    SampleRelease("Glass Rooms", "Orla", SampleCover(Color(0xFF3C1642), Color(0xFF086375))),
)

private val SAMPLE_TRACKS = listOf("Opening Lights", "Harbour Drive", "Satellite Hearts", "Slow Motion", "Last Ferry", "Blue Hour", "Undertow", "Northbound")

private val SAMPLE_DURATIONS = listOf("3:41", "4:05", "2:58", "3:22", "5:10", "3:47", "4:31", "3:09")
