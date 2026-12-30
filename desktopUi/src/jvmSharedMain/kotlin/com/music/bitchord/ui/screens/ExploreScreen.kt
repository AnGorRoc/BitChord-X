package com.music.bitchord.ui.screens

import com.music.bitchord.ui.components.rememberClickPop
import com.music.bitchord.ui.components.popIcon
import com.music.bitchord.ui.components.popClickable
import com.music.bitchord.sharedui.resources.*
import androidx.compose.foundation.shape.CircleShape
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Whatshot
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.music.bitchord.data.DailyDiscovery
import com.music.bitchord.data.ListenerTaste
import com.music.bitchord.data.YtMusicRepository
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import com.music.bitchord.ui.components.PrefetchVerticalArtworkAhead
import com.music.bitchord.ui.components.prefetchArtwork
import com.music.bitchord.data.model.HomeShelf
import com.music.bitchord.data.model.MoodGenre
import com.music.bitchord.data.model.MoodGenreSection
import com.music.bitchord.data.model.ShelfItem
import com.music.bitchord.data.model.DjSetCategory
import com.music.bitchord.data.model.LiveStation
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.model.UiState
import com.music.bitchord.ui.components.MessageState
import com.music.bitchord.ui.components.menuAnchor
import com.music.bitchord.ui.components.PAGE_GUTTER
import com.music.bitchord.ui.components.PullToRefresh
import com.music.bitchord.ui.components.ShimmerBox
import com.music.bitchord.ui.components.feedSkeleton
import java.util.Locale

internal fun localizeCategoryTitle(title: String, isSpanish: Boolean): String {
    val clean = title.trim()
    val lower = clean.lowercase()
    if (isSpanish) {
        return when (lower) {
            "latin rock", "spanish rock" -> "Rock en español"
            "latin hip-hop", "latin hip hop", "spanish hip-hop", "spanish hip hop" -> "Hip-hop en español"
            "mexican music" -> "Música mexicana"
            "latin pop" -> "Pop latino"
            "latin urban" -> "Urbano"
            "chill" -> "Calma"
            "sleep" -> "Dormir"
            "workout" -> "Ejercicio"
            "energize" -> "Energía"
            "party" -> "Fiesta"
            "feel good" -> "Para sentirse bien"
            "focus" -> "Concentración"
            "commute" -> "Desplazamientos cotidianos"
            "sad" -> "Triste"
            "dance & electronic", "dance and electronic" -> "Dance y electrónica"
            "argentinian rock" -> "Rock argentino"
            "indie & alternative", "indie and alternative" -> "Indie y alternativa"
            "r&b & soul", "r&b and soul" -> "R&B y soul"
            "soundtracks & musicals", "soundtracks and musicals" -> "Musicales y bandas sonoras"
            "folk & acoustic", "folk and acoustic" -> "Folk y acústica"
            "christian & gospel", "christian and gospel" -> "Cristiana y góspel"
            "country & americana", "country and americana" -> "Country y americana"
            "bollywood & indian", "bollywood and indian" -> "Bollywood e india"
            "arabic" -> "Árabe"
            "african" -> "Africana"
            "brazilian" -> "Brasileña"
            "brazilian funk" -> "Funk brasileño"
            "decades" -> "Décadas"
            "family" -> "Familia"
            "reggae & caribbean", "reggae and caribbean" -> "Reggae y caribe"
            "j-pop" -> "Pop japonés"
            else -> clean
        }
    } else {
        return when (lower) {
            "rock en español", "rock en espanol" -> "Latin Rock"
            "hip-hop en español", "hip-hop en espanol", "hip hop en español", "hip hop en espanol" -> "Latin Hip-Hop"
            "música mexicana", "musica mexicana" -> "Mexican Music"
            "pop latino" -> "Latin Pop"
            "urbano" -> "Latin Urban"
            "calma" -> "Chill"
            "dormir" -> "Sleep"
            "ejercicio" -> "Workout"
            "energía", "energia" -> "Energize"
            "fiesta" -> "Party"
            "para sentirse bien", "sentirse bien" -> "Feel Good"
            "concentración", "concentracion" -> "Focus"
            "desplazamientos cotidianos" -> "Commute"
            "triste" -> "Sad"
            "dance y electrónica", "dance y electronica" -> "Dance & Electronic"
            "rock argentino" -> "Argentinian Rock"
            "indie y alternativa" -> "Indie & Alternative"
            "r&b y soul" -> "R&B & Soul"
            "musicales y bandas sonoras" -> "Soundtracks & Musicals"
            "folk y tradicional", "folk y acústica", "folk y acustica" -> "Folk & Acoustic"
            "cristiana y góspel", "cristiana y gospel", "cristiana" -> "Christian & Gospel"
            "country y americana" -> "Country & Americana"
            "bollywood e india" -> "Bollywood & Indian"
            "árabe", "arabe" -> "Arabic"
            "africana" -> "African"
            "brasilera", "brasileña", "brasileño" -> "Brazilian"
            "funk brasileño", "funk brasileno" -> "Brazilian Funk"
            "décadas", "decadas" -> "Decades"
            "familia" -> "Family"
            "reggae y caribe" -> "Reggae & Caribbean"
            "pop japonés", "pop japones" -> "J-Pop"
            else -> clean
        }
    }
}

data class ChartCountry(
    val code: String,
    val name: String,
    val flag: String,
)

private fun defaultCountryCode(): String {
    val detected = YtMusicRepository.detectedRegion
    if (!detected.isNullOrBlank()) return detected
    return "AR"
}

private fun regionCountryName(code: String?): String {
    val effectiveCode = if (code.isNullOrBlank() || code.equals("AUTO", ignoreCase = true)) {
        defaultCountryCode()
    } else {
        code
    }
    if (effectiveCode.equals("GLOBAL", ignoreCase = true)) {
        return "Global"
    }
    val loc = Locale("", effectiveCode)
    return loc.getDisplayCountry(Locale.getDefault()).ifBlank { effectiveCode }
}

private val REAL_CHART_COUNTRIES by lazy {
    val supportedCodes = listOf(
        "AR", "BO", "BR", "CA", "CL", "CO", "CR", "CZ", "DK", "DO",
        "EC", "EG", "ES", "FI", "FR", "GB", "DE", "GT", "HN", "HU",
        "ID", "IE", "IL", "IN", "IT", "JP", "KE", "MX", "NL", "NI",
        "NG", "NO", "NZ", "PA", "PE", "PH", "PL", "PT", "RO", "RU",
        "SA", "SE", "TR", "UA", "AE", "US", "UY", "VE", "ZA", "KR"
    )
    val list = mutableListOf(
        ChartCountry("AUTO", "Automático (IP)", "IP"),
        ChartCountry("GLOBAL", "Global", "GL"),
    )
    val currentLocale = Locale.getDefault()
    val detected = YtMusicRepository.detectedRegion
    val allCodes = if (detected != null && detected !in supportedCodes) {
        listOf(detected) + supportedCodes
    } else {
        supportedCodes
    }
    val countries = allCodes.map { code ->
        val loc = Locale("", code)
        val name = loc.getDisplayCountry(currentLocale).ifBlank { loc.displayCountry }
        ChartCountry(code, name, code)
    }.sortedBy { it.name }
    list.addAll(countries)
    list
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExploreScreen(
    state: UiState<List<MoodGenreSection>>,
    listState: LazyListState,
    onCategoryClick: (MoodGenre) -> Unit,
    onRetry: () -> Unit,
    refreshing: Boolean,
    onRefresh: () -> Unit,
    pullState: PullToRefreshState,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    /** The big "Explore" heading; the desktop's pages carry none. */
    showTitle: Boolean = true,
    chartsState: UiState<List<HomeShelf>> = UiState.Loading,
    newReleasesState: UiState<List<HomeShelf>> = UiState.Loading,
    chartsRegion: String? = null,
    onRegionChange: (String?) -> Unit = {},
    onRefreshCharts: () -> Unit = {},
    onSongClick: ((ShelfItem, List<ShelfItem>) -> Unit)? = null,
    onSongOptionsClick: ((ShelfItem) -> Unit)? = null,
    onSongSwipe: ((ShelfItem) -> Unit)? = null,
    onSongSwipeAction: ((ShelfItem, com.music.bitchord.data.settings.SongSwipeAction) -> Unit)? = null,
    onSongHoldPlaylist: ((ShelfItem) -> Unit)? = null,
    onItemClick: ((ShelfItem) -> Unit)? = null,
    onPlayAll: ((List<ShelfItem>) -> Unit)? = null,
    onShufflePlay: ((List<ShelfItem>) -> Unit)? = null,
    onAddToQueue: ((List<ShelfItem>) -> Unit)? = null,
    onOpenTrendingPlaylist: ((regionCode: String?, regionName: String, allSongs: List<ShelfItem>, videoShelf: HomeShelf?, artistShelf: HomeShelf?) -> Unit)? = null,
    /** Broadcasts for the live section; the section is left out when [onBroadcastClick] is null. */
    liveState: UiState<List<Song>> = UiState.Loading,
    liveStation: LiveStation = LiveStation.MIX,
    onLiveStationChange: (LiveStation) -> Unit = {},
    onBroadcastClick: ((Song) -> Unit)? = null,
    onRetryLive: () -> Unit = {},
    /** Continuous DJ sets & enganchados; left out when [onDjSetClick] is null. */
    djSetsState: UiState<List<Song>> = UiState.Loading,
    djSetCategory: DjSetCategory = DjSetCategory.FEATURED,
    onDjSetCategoryChange: (DjSetCategory) -> Unit = {},
    onDjSetClick: ((Song) -> Unit)? = null,
    onRetryDjSets: () -> Unit = {},
) {
    var showChartOptionsModal by remember { mutableStateOf(false) }

    val chartShelves = (chartsState as? UiState.Success)?.data.orEmpty()
    val topSongsShelf = remember(chartShelves) {
        chartShelves.firstOrNull { shelf ->
            shelf.items.any { it.videoId != null }
        }
    }
    val allTopSongs = remember(topSongsShelf, chartShelves) {
        val fromShelf = topSongsShelf?.items?.filter { it.videoId != null }
        if (!fromShelf.isNullOrEmpty()) {
            fromShelf
        } else {
            chartShelves.flatMap { it.items }.filter { it.videoId != null }.distinctBy { it.videoId }
        }
    }
    val previewTopSongs = remember(allTopSongs) { allTopSongs.take(6) }
    val topVideosShelf = remember(chartShelves, topSongsShelf) {
        chartShelves.firstOrNull { it !== topSongsShelf && (it.items.any { item -> item.isVideo } || it.title.contains("video", ignoreCase = true)) }
    }
    val topArtistsShelf = remember(chartShelves, topSongsShelf, topVideosShelf) {
        chartShelves.firstOrNull { it !== topSongsShelf && it !== topVideosShelf && it.items.any { item -> item.videoId == null } }
    }

    val newReleasesShelves = (newReleasesState as? UiState.Success)?.data.orEmpty()
    val freshReleases = remember(newReleasesShelves) {
        val allItems = newReleasesShelves.flatMap { it.items }.distinctBy { it.browseId ?: it.videoId ?: it.title }
        if (allItems.isNotEmpty()) allItems else newReleasesShelves.firstOrNull()?.items.orEmpty()
    }

    // Modal Sheet de Opciones de Tendencias y Selección de País
    if (showChartOptionsModal) {
        ModalBottomSheet(
            onDismissRequest = { showChartOptionsModal = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surface,
            dragHandle = { BottomSheetDefaults.DragHandle() },
        ) {
            ChartOptionsModalContent(
                currentRegion = chartsRegion,
                hasSongs = allTopSongs.isNotEmpty(),
                onSelectRegion = { code ->
                    onRegionChange(code)
                    showChartOptionsModal = false
                },
                onPlayAll = {
                    showChartOptionsModal = false
                    onPlayAll?.invoke(allTopSongs)
                },
                onShuffle = {
                    showChartOptionsModal = false
                    onShufflePlay?.invoke(allTopSongs)
                },
                onAddToQueue = {
                    showChartOptionsModal = false
                    onAddToQueue?.invoke(allTopSongs)
                },
                onRefresh = {
                    showChartOptionsModal = false
                    onRefreshCharts()
                },
            )
        }
    }

    PullToRefresh(
        refreshing = refreshing,
        onRefresh = onRefresh,
        state = pullState,
        modifier = modifier,
    ) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val columns = moodColumns(maxWidth)
            val successSections = (state as? UiState.Success)?.data
            val taste by produceState(initialValue = remember { ListenerTaste.stale() ?: ListenerTaste.Snapshot() }) {
                val loaded = withContext(Dispatchers.IO) { ListenerTaste.load() }
                if (loaded != value) value = loaded
            }

            val isSpanish = remember { com.music.bitchord.data.innertube.Innertube.currentLocaleTag.startsWith("es") }

            // YouTube's own order, with the categories the listener plays lifted to
            // the front — see ListenerTaste.orderCategories. Nothing is pushed down.
            val allMoods = remember(successSections, taste, isSpanish) {
                ListenerTaste.orderCategories(successSections.orEmpty(), taste).map { item ->
                    val localized = localizeCategoryTitle(item.title, isSpanish)
                    if (localized != item.title) item.copy(title = localized) else item
                }
            }
            val isWideScreen = maxWidth >= 720.dp
            val gridRows = remember(allMoods, columns) { allMoods.chunked(columns) }
            val gridColors = remember(allMoods, columns) { buildGridColors(allMoods, columns) }

            val moodPairs = remember(allMoods) { allMoods.chunked(2) }
            // Today's discovery row — see DailyDiscovery. Built off the categories
            // already on screen, once a day; the last one paints straight away.
            val dailyRow by produceState(DailyDiscovery.today(), successSections, chartsRegion) {
                val categories = successSections?.flatMap { it.items }?.distinctBy { it.browseId to it.params }.orEmpty()
                if (categories.isEmpty()) return@produceState
                val region = chartsRegion?.takeUnless { it.equals("AUTO", true) || it.equals("GLOBAL", true) }
                    ?: defaultCountryCode()
                withContext(Dispatchers.IO) { runCatching { DailyDiscovery.build(categories, region) }.getOrNull() }
                    ?.let { value = it }
            }
            val openDailyCard: (DailyDiscovery.Card) -> Unit = { card ->
                DailyDiscovery.opened(card.kind)
                when (val target = card.target) {
                    is DailyDiscovery.Target.Category -> {
                        val category = target.category
                        val title = localizeCategoryTitle(category.title, isSpanish)
                        onCategoryClick(if (title != category.title) category.copy(title = title) else category)
                    }
                    is DailyDiscovery.Target.Artist ->
                        onItemClick?.invoke(ShelfItem(target.name, "", card.artworkUrl, videoId = null, browseId = target.browseId))
                    is DailyDiscovery.Target.Chart -> {
                        val shelves = target.shelves
                        val songsShelf = shelves.firstOrNull { shelf -> shelf.items.any { it.videoId != null } }
                        val songs = songsShelf?.items?.filter { it.videoId != null }.orEmpty()
                            .ifEmpty { shelves.flatMap { it.items }.filter { it.videoId != null }.distinctBy { it.videoId } }
                        val videos = shelves.firstOrNull { it !== songsShelf && (it.items.any { item -> item.isVideo } || it.title.contains("video", ignoreCase = true)) }
                        val artists = shelves.firstOrNull { it !== songsShelf && it !== videos && it.items.any { item -> item.videoId == null } }
                        val open = onOpenTrendingPlaylist
                        if (open != null) open(target.region, regionCountryName(target.region), songs, videos, artists)
                        else if (songs.isNotEmpty()) onPlayAll?.invoke(songs)
                    }
                }
            }

            if (successSections != null) {
                val rowArtwork = remember(allMoods, columns) {
                    allMoods.chunked(columns).map { row -> row.mapNotNull { it.thumbnailUrl } }
                }
                PrefetchVerticalArtworkAhead(
                    state = listState,
                    artworkByItem = rowArtwork,
                    ahead = 4,
                )
                val context = LocalPlatformContext.current
                LaunchedEffect(rowArtwork) {
                    if (rowArtwork.isNotEmpty()) {
                        prefetchArtwork(context, rowArtwork.take(4).flatten())
                    }
                }
            }
            LazyColumn(
                state = listState,
                contentPadding = contentPadding,
                modifier = Modifier.fillMaxSize(),
            ) {
                if (showTitle) {
                    item {
                        Text(
                            text = "New",
                            style = MaterialTheme.typography.displaySmall.copy(
                                fontSize = 34.sp,
                                lineHeight = 40.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.padding(
                                start = PAGE_GUTTER,
                                end = PAGE_GUTTER,
                                top = 32.dp,
                                bottom = 0.dp,
                            ),
                        )
                    }
                }

                // ---- SECCIÓN 1: TENDENCIAS DEL MOMENTO ----
                item(key = "charts-header") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = PAGE_GUTTER, end = PAGE_GUTTER, top = 36.dp, bottom = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column {
                            Text(
                                text = stringResource(Res.string.trending_now),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontSize = 17.sp,
                                    lineHeight = 22.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            Text(
                                text = stringResource(Res.string.trending_subtitle, regionCountryName(chartsRegion)),
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 12.sp,
                                    lineHeight = 15.sp,
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        IconButton(onClick = { showChartOptionsModal = true }) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = stringResource(Res.string.trending_options),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                when (chartsState) {
                    UiState.Loading -> item(key = "charts-loading") {
                        if (isWideScreen) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = PAGE_GUTTER, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(24.dp),
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    repeat(3) {
                                        ShimmerBox(
                                            Modifier.fillMaxWidth().height(56.dp),
                                            RoundedCornerShape(12.dp),
                                        )
                                    }
                                }
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    repeat(3) {
                                        ShimmerBox(
                                            Modifier.fillMaxWidth().height(56.dp),
                                            RoundedCornerShape(12.dp),
                                        )
                                    }
                                }
                            }
                        } else {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = PAGE_GUTTER, vertical = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                repeat(5) {
                                    ShimmerBox(
                                        Modifier
                                            .fillMaxWidth()
                                            .height(56.dp),
                                        RoundedCornerShape(12.dp),
                                    )
                                }
                            }
                        }
                    }
                    is UiState.Error -> item(key = "charts-error") {
                        MessageState(
                            message = chartsState.message,
                            actionLabel = stringResource(Res.string.retry),
                            onAction = onRefreshCharts,
                        )
                    }
                    is UiState.Success -> {
                        if (allTopSongs.isEmpty()) {
                            item(key = "charts-empty") {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = PAGE_GUTTER, vertical = 20.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = stringResource(Res.string.nothing_to_explore),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        } else {
                            val hasMore = allTopSongs.size > (if (isWideScreen) 6 else 5)
                            item(key = "charts-preview-container") {
                                Box(
                                    modifier = if (hasMore) {
                                        Modifier
                                            .fillMaxWidth()
                                            .height(if (isWideScreen) 215.dp else 365.5.dp)
                                            .clip(RectangleShape)
                                    } else {
                                        Modifier.fillMaxWidth()
                                    },
                                ) {
                                    if (isWideScreen && previewTopSongs.size > 1) {
                                        val half = (previewTopSongs.size + 1) / 2
                                        val leftCol = previewTopSongs.take(half)
                                        val rightCol = previewTopSongs.drop(half)
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = (PAGE_GUTTER - TRENDING_WIDE_HOVER_PADDING).coerceAtLeast(0.dp)),
                                            horizontalArrangement = Arrangement.spacedBy(0.dp),
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                leftCol.forEachIndexed { index, item ->
                                                    TopTrendingRow(
                                                        rank = index + 1,
                                                        item = item,
                                                        onClick = { onSongClick?.invoke(item, allTopSongs) },
                                                        onOptionsClick = { onSongOptionsClick?.invoke(item) },
                                                        onSwipeToQueue = onSongSwipe?.let { handler -> { handler(item) } },
                                                        onSwipeAction = onSongSwipeAction?.let { handler ->
                                                            { action -> handler(item, action) }
                                                        },
                                                        onSwipeHoldPlaylist = onSongHoldPlaylist?.let { handler ->
                                                            { handler(item) }
                                                        },
                                                        horizontalPadding = TRENDING_WIDE_HOVER_PADDING,
                                                    )
                                                    if (index < leftCol.lastIndex) {
                                                        HorizontalDivider(
                                                            modifier = Modifier.padding(
                                                                start = 48.dp + TRENDING_WIDE_HOVER_PADDING,
                                                                end = TRENDING_WIDE_HOVER_PADDING,
                                                            ),
                                                            thickness = 0.5.dp,
                                                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f),
                                                        )
                                                    }
                                                }
                                            }
                                            Column(modifier = Modifier.weight(1f)) {
                                                rightCol.forEachIndexed { index, item ->
                                                    TopTrendingRow(
                                                        rank = half + index + 1,
                                                        item = item,
                                                        onClick = { onSongClick?.invoke(item, allTopSongs) },
                                                        onOptionsClick = { onSongOptionsClick?.invoke(item) },
                                                        onSwipeToQueue = onSongSwipe?.let { handler -> { handler(item) } },
                                                        onSwipeAction = onSongSwipeAction?.let { handler ->
                                                            { action -> handler(item, action) }
                                                        },
                                                        onSwipeHoldPlaylist = onSongHoldPlaylist?.let { handler ->
                                                            { handler(item) }
                                                        },
                                                        horizontalPadding = TRENDING_WIDE_HOVER_PADDING,
                                                    )
                                                    if (index < rightCol.lastIndex) {
                                                        HorizontalDivider(
                                                            modifier = Modifier.padding(
                                                                start = 48.dp + TRENDING_WIDE_HOVER_PADDING,
                                                                end = TRENDING_WIDE_HOVER_PADDING,
                                                            ),
                                                            thickness = 0.5.dp,
                                                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f),
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    } else {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .wrapContentHeight(align = Alignment.Top, unbounded = true),
                                        ) {
                                            previewTopSongs.forEachIndexed { index, item ->
                                                TopTrendingRow(
                                                    rank = index + 1,
                                                    item = item,
                                                    onClick = { onSongClick?.invoke(item, allTopSongs) },
                                                    onOptionsClick = { onSongOptionsClick?.invoke(item) },
                                                    onSwipeToQueue = onSongSwipe?.let { handler -> { handler(item) } },
                                                    onSwipeAction = onSongSwipeAction?.let { handler ->
                                                        { action -> handler(item, action) }
                                                    },
                                                    onSwipeHoldPlaylist = onSongHoldPlaylist?.let { handler ->
                                                        { handler(item) }
                                                    },
                                                    horizontalPadding = TRENDING_NARROW_HOVER_PADDING,
                                                    modifier = Modifier.padding(
                                                        horizontal = (PAGE_GUTTER - TRENDING_NARROW_HOVER_PADDING).coerceAtLeast(0.dp),
                                                    ),
                                                )
                                                if (index < previewTopSongs.lastIndex) {
                                                    HorizontalDivider(
                                                        modifier = Modifier.padding(start = 68.dp, end = PAGE_GUTTER),
                                                        thickness = 0.5.dp,
                                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f),
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    if (hasMore) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(48.dp)
                                                .align(Alignment.BottomCenter)
                                                .background(
                                                    Brush.verticalGradient(
                                                        0.0f to Color.Transparent,
                                                        0.32f to Color.Transparent,
                                                        0.70f to MaterialTheme.colorScheme.background.copy(alpha = 0.70f),
                                                        1.0f to MaterialTheme.colorScheme.background,
                                                    ),
                                                ),
                                        )
                                    }
                                }
                            }

                            // Botón simple indicando que hay más abajo
                            if (hasMore) {
                                item(key = "view-more-trending") {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = PAGE_GUTTER, vertical = 6.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .clickable {
                                                val effectiveCode = chartsRegion ?: defaultCountryCode()
                                                onOpenTrendingPlaylist?.invoke(
                                                    chartsRegion,
                                                    regionCountryName(effectiveCode),
                                                    allTopSongs,
                                                    topVideosShelf,
                                                    topArtistsShelf,
                                                )
                                            }
                                            .padding(vertical = 10.dp, horizontal = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center,
                                    ) {
                                        Text(
                                            text = stringResource(Res.string.show_all),
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // ---- SECCIÓN 2: NUEVOS LANZAMIENTOS (NEW RELEASES) ----
                if (freshReleases.isNotEmpty()) {
                    item(key = "new-releases-header") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(
                                    start = PAGE_GUTTER,
                                    end = PAGE_GUTTER,
                                    top = 20.dp,
                                    bottom = (8.dp - NEW_RELEASE_HOVER_PADDING).coerceAtLeast(0.dp),
                                ),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.NewReleases,
                                    contentDescription = null,
                                    tint = Color(0xFF38BDF8),
                                    modifier = Modifier.size(20.dp),
                                )
                                Text(
                                    text = stringResource(Res.string.new_releases_title),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onBackground,
                                )
                            }
                            Text(
                                text = stringResource(Res.string.new_releases_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    item(key = "new-releases-row") {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = (PAGE_GUTTER - NEW_RELEASE_HOVER_PADDING).coerceAtLeast(0.dp)),
                            horizontalArrangement = Arrangement.spacedBy(0.dp),
                        ) {
                            items(freshReleases.take(12), key = { it.browseId ?: it.title }) { item ->
                                NewReleaseCard(
                                    item = item,
                                    onClick = { onItemClick?.invoke(item) },
                                )
                            }
                        }
                    }
                }

                // ---- EN VIVO: emisoras 24/7, con su propio estilo de estudio ----
                if (onBroadcastClick != null) {
                    liveSection(
                        state = liveState,
                        station = liveStation,
                        onStationChange = onLiveStationChange,
                        onBroadcastClick = onBroadcastClick,
                        onRetry = onRetryLive,
                    )
                }

                // ---- ENGANCHADOS Y DJ SETS: sesiones continuas de larga duracion ----
                if (onDjSetClick != null) {
                    djSetsSection(
                        state = djSetsState,
                        category = djSetCategory,
                        onCategoryChange = onDjSetCategoryChange,
                        onSetClick = onDjSetClick,
                        onRetry = onRetryDjSets,
                    )
                }

                // ---- Para descubrir hoy: puertas fuera de lo de siempre (DailyDiscovery) ----
                dailyRow?.takeIf { it.cards.isNotEmpty() }?.let { row ->
                    item(key = "daily-theme-header") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(
                                    start = PAGE_GUTTER,
                                    end = PAGE_GUTTER,
                                    top = 36.dp,
                                    bottom = 14.dp,
                                ),
                        ) {
                            Text(
                                text = stringResource(Res.string.daily_discovery_title),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontSize = 17.sp,
                                    lineHeight = 22.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            Text(
                                text = stringResource(dailyMomentText(row.moment)),
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 12.sp,
                                    lineHeight = 15.sp,
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    item(key = "daily-theme-carousel") {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = PAGE_GUTTER),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(row.cards, key = { "${it.kind}:${it.title}" }) { card ->
                                DailyDiscoveryCard(
                                    card = card,
                                    title = dailyCardTitle(card, isSpanish),
                                    onClick = { openDailyCard(card) },
                                )
                            }
                        }
                    }
                }

                // ---- SECCIÓN 4: EXPLORAR TODO (BENTO GLASS ASIMÉTRICO CON ILUMINACIÓN VOLUMÉTRICA) ----
                item(key = "browse-all-header") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                start = PAGE_GUTTER,
                                end = PAGE_GUTTER,
                                top = 36.dp,
                                bottom = 14.dp,
                            ),
                    ) {
                        Text(
                            text = stringResource(Res.string.browse_all_title),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 17.sp,
                                lineHeight = 22.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = stringResource(Res.string.browse_all_subtitle),
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 12.sp,
                                lineHeight = 15.sp,
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                when (state) {
                    UiState.Loading -> item { ExploreSkeletonRows(columns) }
                    is UiState.Error -> item {
                        MessageState(
                            state.message,
                            actionLabel = stringResource(Res.string.retry),
                            onAction = onRetry,
                        )
                    }
                    is UiState.Success -> {
                        itemsIndexed(
                            gridRows,
                            key = { index, row -> "explore_grid_row_${index}_${row.firstOrNull()?.browseId}" },
                        ) { rowIndex, row ->
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = PAGE_GUTTER)
                                    .padding(bottom = 10.dp),
                            ) {
                                row.forEachIndexed { colIndex, item ->
                                    val colorIndex = rowIndex * columns + colIndex
                                    val color = gridColors.getOrElse(colorIndex) {
                                        BENTO_PALETTE[(item.title.hashCode() and 0x7FFFFFFF) % BENTO_PALETTE.size]
                                    }
                                    BentoGlassCard(
                                        item = item,
                                        cardColor = color,
                                        isWide = false,
                                        onClick = { onCategoryClick(item) },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                if (row.size < columns) {
                                    repeat(columns - row.size) {
                                        Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Half of the 24.dp gap between wide-screen Trending columns. */
private val TRENDING_WIDE_HOVER_PADDING = 12.dp

/** Matches the 10.dp vertical inset around the 46.dp cover inside the 66.dp row. */
private val TRENDING_NARROW_HOVER_PADDING = 10.dp

private val TRENDING_COVER_CORNER = 8.dp
private val TRENDING_VERTICAL_INSET = 10.dp

@Composable
private fun TopTrendingRow(
    rank: Int,
    item: ShelfItem,
    onClick: () -> Unit,
    onOptionsClick: (() -> Unit)? = null,
    onSwipeToQueue: (() -> Unit)? = null,
    onSwipeAction: ((com.music.bitchord.data.settings.SongSwipeAction) -> Unit)? = null,
    onSwipeHoldPlaylist: (() -> Unit)? = null,
    horizontalPadding: Dp = 0.dp,
    modifier: Modifier = Modifier,
) {
    val rankColor = when (rank) {
        1 -> Color(0xFFFFB800)
        2 -> Color(0xFFCBD5E1)
        3 -> Color(0xFFF97316)
        else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
    }

    com.music.bitchord.ui.components.SwipeToQueueBox(
        onSwipeToQueue = onSwipeToQueue,
        onSwipeAction = onSwipeAction,
        onSwipeHoldPlaylist = onSwipeHoldPlaylist,
    ) {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .requiredHeight(66.dp)
                .clip(RoundedCornerShape(TRENDING_COVER_CORNER + TRENDING_VERTICAL_INSET))
                .clickable(onClick = onClick)
                .padding(horizontal = horizontalPadding),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Numeración sin fondo y más chica
            Text(
                text = "$rank",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = rankColor,
                textAlign = TextAlign.Center,
                modifier = Modifier.width(26.dp),
            )

            Spacer(Modifier.width(10.dp))

            // Cover
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
            ) {
                item.thumbnailUrl?.let { url ->
                    AsyncImage(
                        model = url,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }

            Spacer(Modifier.width(12.dp))

            // Title and artist
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (item.subtitle.isNotBlank()) {
                    Text(
                        text = item.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            // Botón de 3 puntos que abre el modal estándar de track
            IconButton(
                onClick = { onOptionsClick?.invoke() },
                modifier = Modifier.size(36.dp).menuAnchor(),
            ) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = stringResource(Res.string.more),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

/** Half of the 14.dp gap between New Release cards. */
private val NEW_RELEASE_HOVER_PADDING = 7.dp
private val NEW_RELEASE_COVER_CORNER = 14.dp

@Composable
private fun NewReleaseCard(
    item: ShelfItem,
    onClick: () -> Unit,
) {
    val coverShape = RoundedCornerShape(NEW_RELEASE_COVER_CORNER)
    val hoverShape = RoundedCornerShape(NEW_RELEASE_COVER_CORNER + NEW_RELEASE_HOVER_PADDING)
    Column(
        modifier = Modifier
            .width(152.dp + NEW_RELEASE_HOVER_PADDING * 2)
            .clip(hoverShape)
            .clickable(onClick = onClick)
            .padding(NEW_RELEASE_HOVER_PADDING),
    ) {
        Box(
            modifier = Modifier
                .size(152.dp)
                .clip(coverShape)
                .background(MaterialTheme.colorScheme.surfaceVariant),
        ) {
            item.thumbnailUrl?.let { art ->
                AsyncImage(
                    model = art,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = item.title,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = item.subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** The heading's line under "Discover today", by the moment the row was built for. */
private fun dailyMomentText(moment: DailyDiscovery.Moment): StringResource = when (moment) {
    DailyDiscovery.Moment.MONDAY -> Res.string.daily_moment_monday
    DailyDiscovery.Moment.WEEKDAY_MORNING -> Res.string.daily_moment_weekday_morning
    DailyDiscovery.Moment.WEEKDAY_AFTERNOON -> Res.string.daily_moment_weekday_afternoon
    DailyDiscovery.Moment.EVENING -> Res.string.daily_moment_evening
    DailyDiscovery.Moment.FRIDAY_NIGHT -> Res.string.daily_moment_friday_night
    DailyDiscovery.Moment.WEEKEND -> Res.string.daily_moment_weekend
    DailyDiscovery.Moment.SUNDAY -> Res.string.daily_moment_sunday
    DailyDiscovery.Moment.LATE_NIGHT -> Res.string.daily_moment_late_night
    DailyDiscovery.Moment.HOLIDAYS -> Res.string.daily_moment_holidays
}

private fun dailyCardTitle(card: DailyDiscovery.Card, isSpanish: Boolean): String = when (card.target) {
    is DailyDiscovery.Target.Chart -> regionCountryName(card.title)
    is DailyDiscovery.Target.Category -> localizeCategoryTitle(card.title, isSpanish)
    is DailyDiscovery.Target.Artist -> card.title
}

/** Why the card is on the row, in a few words. */
@Composable
private fun dailyReason(card: DailyDiscovery.Card): String = when (card.kind) {
    DailyDiscovery.Kind.MOMENT -> stringResource(Res.string.daily_reason_moment)
    DailyDiscovery.Kind.HOME_GROUND -> stringResource(Res.string.daily_reason_home_ground)
    DailyDiscovery.Kind.NEXT_DOOR -> stringResource(Res.string.daily_reason_next_door)
    DailyDiscovery.Kind.FANS_ALSO -> stringResource(Res.string.daily_reason_fans_also, card.subject.orEmpty())
    DailyDiscovery.Kind.NEW_TERRITORY -> stringResource(Res.string.daily_reason_new_territory)
    DailyDiscovery.Kind.AROUND_THE_WORLD -> stringResource(Res.string.daily_reason_around_the_world)
}

/** A card's colour when YouTube gives its category none: one per kind of door. */
private fun dailyKindColor(kind: DailyDiscovery.Kind): Color = when (kind) {
    DailyDiscovery.Kind.MOMENT -> Color(0xFF7928CA)
    DailyDiscovery.Kind.HOME_GROUND -> Color(0xFF2563EB)
    DailyDiscovery.Kind.NEXT_DOOR -> Color(0xFF059669)
    DailyDiscovery.Kind.FANS_ALSO -> Color(0xFFD97706)
    DailyDiscovery.Kind.NEW_TERRITORY -> Color(0xFFDB2777)
    DailyDiscovery.Kind.AROUND_THE_WORLD -> Color(0xFF0284C7)
}

// The tilted sleeve's lowest-left corner reaches about 62dp left of its centre;
// with these sizes it stops just short of where the text column ends.
private val DAILY_CARD_WIDTH = 236.dp
private val DAILY_CARD_HEIGHT = 112.dp
private val DAILY_COVER_SIZE = 96.dp
private val DAILY_ARTIST_SIZE = 76.dp
private const val DAILY_TEXT_FRACTION = 0.56f

@Composable
fun DailyDiscoveryCard(
    card: DailyDiscovery.Card,
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // The wash comes out of the cover itself once it has been read; until then
    // (and for a card with no cover) the card's own colour stands in.
    val coverColor = com.music.bitchord.ui.theme.rememberArtworkCardColor(card.artworkUrl)
    val color by androidx.compose.animation.animateColorAsState(
        targetValue = coverColor ?: card.color?.let { Color(it.toInt()) } ?: dailyKindColor(card.kind),
        animationSpec = androidx.compose.animation.core.tween(durationMillis = 260),
        label = "dailyCardColor",
    )
    Box(
        modifier = modifier
            .width(DAILY_CARD_WIDTH)
            .height(DAILY_CARD_HEIGHT)
            .clip(RoundedCornerShape(16.dp))
            .drawWithCache {
                // Measured off the card rather than in fixed pixels, so the colour
                // runs the same way at every density: strong under the text, still
                // there where the cover starts, gone only in the corner behind it.
                val brush = Brush.linearGradient(
                    0f to color.copy(alpha = 0.92f),
                    0.55f to color.copy(alpha = 0.62f),
                    1f to Color(0xFF0F1218),
                    start = Offset.Zero,
                    end = Offset(size.width, size.height),
                )
                onDrawBehind { drawRect(brush) }
            }
            .border(
                BorderStroke(0.75.dp, Color.White.copy(alpha = 0.16f)),
                RoundedCornerShape(16.dp),
            )
            .clickable(onClick = onClick),
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxHeight()
                .fillMaxWidth(DAILY_TEXT_FRACTION)
                .padding(start = 14.dp, top = 12.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = dailyReason(card),
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.78f),
                fontWeight = FontWeight.Medium,
                // "If you like …" carries a whole name and almost never fits one line.
                maxLines = 2,
                softWrap = true,
                overflow = TextOverflow.Ellipsis,
            )
        }

        card.artworkUrl?.let { url ->
            // An artist is a face, so a circle; anything else is a sleeve, tilted.
            val artist = card.kind == DailyDiscovery.Kind.FANS_ALSO
            val shape = if (artist) CircleShape else RoundedCornerShape(8.dp)
            Box(
                modifier = Modifier
                    .align(if (artist) Alignment.CenterEnd else Alignment.BottomEnd)
                    .then(
                        if (artist) Modifier.padding(end = 12.dp)
                        else Modifier.offset(x = 12.dp, y = 10.dp).rotate(22f),
                    )
                    .size(if (artist) DAILY_ARTIST_SIZE else DAILY_COVER_SIZE)
                    .shadow(elevation = 8.dp, shape = shape)
                    .clip(shape)
                    .background(Color.Black.copy(alpha = 0.35f)),
            ) {
                AsyncImage(
                    model = url,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

@Composable
private fun ChartOptionsModalContent(
    currentRegion: String?,
    hasSongs: Boolean,
    onSelectRegion: (String?) -> Unit,
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit,
    onAddToQueue: () -> Unit,
    onRefresh: () -> Unit,
) {
    val autoLabel = stringResource(Res.string.region_auto)
    val globalLabel = stringResource(Res.string.region_global)
    var searchQuery by remember { mutableStateOf("") }
    val filteredCountries = remember(searchQuery, autoLabel, globalLabel) {
        if (searchQuery.isBlank()) REAL_CHART_COUNTRIES
        else REAL_CHART_COUNTRIES.filter {
            it.name.contains(searchQuery, ignoreCase = true) ||
                it.code.contains(searchQuery, ignoreCase = true) ||
                (it.code == "GLOBAL" && (
                    "mundial".contains(searchQuery, ignoreCase = true) ||
                    "mundo".contains(searchQuery, ignoreCase = true) ||
                    "worldwide".contains(searchQuery, ignoreCase = true) ||
                    globalLabel.contains(searchQuery, ignoreCase = true)
                )) ||
                (it.code == "AUTO" && (
                    "automático".contains(searchQuery, ignoreCase = true) ||
                    "automatic".contains(searchQuery, ignoreCase = true) ||
                    "ip".contains(searchQuery, ignoreCase = true) ||
                    autoLabel.contains(searchQuery, ignoreCase = true)
                ))
        }
    }
    val effectiveCode = currentRegion ?: defaultCountryCode()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 24.dp),
    ) {
        // Header
        Text(
            text = stringResource(Res.string.trending_options),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
        )

        if (hasSongs) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onPlayAll)
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = stringResource(Res.string.play_all_top),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onShuffle)
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Shuffle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = stringResource(Res.string.shuffle_play),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onAddToQueue)
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.PlaylistAdd,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = stringResource(Res.string.add_to_queue),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onRefresh)
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Refresh,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = stringResource(Res.string.refresh_trending),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
            )
        }

        HorizontalDivider(
            modifier = Modifier.padding(vertical = 10.dp),
            thickness = 0.5.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
        )

        // Buscador de País
        Text(
            text = stringResource(Res.string.change_trending_region),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 6.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
                BasicTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier.weight(1f),
                    decorationBox = { innerTextField ->
                        if (searchQuery.isEmpty()) {
                            Text(
                                text = stringResource(Res.string.search_country_hint),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                            )
                        }
                        innerTextField()
                    },
                )
                if (searchQuery.isNotEmpty()) {
                    IconButton(
                        onClick = { searchQuery = "" },
                        modifier = Modifier.size(20.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(Res.string.clear),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        // Lista de Países
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 280.dp),
        ) {
            items(filteredCountries, key = { it.code }) { country ->
                val isSelected = when {
                    country.code == "AUTO" -> currentRegion == null || currentRegion.equals("AUTO", ignoreCase = true)
                    country.code == "GLOBAL" -> currentRegion.equals("GLOBAL", ignoreCase = true)
                    else -> effectiveCode.equals(country.code, ignoreCase = true) &&
                        currentRegion != null &&
                        !currentRegion.equals("GLOBAL", ignoreCase = true) &&
                        !currentRegion.equals("AUTO", ignoreCase = true)
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            val selectedCode = if (country.code == "AUTO") null else country.code
                            onSelectRegion(selectedCode)
                        }
                        .padding(horizontal = 20.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                        ) {
                            Text(
                                text = country.flag,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                        val displayName = when (country.code) {
                            "AUTO" -> autoLabel
                            "GLOBAL" -> globalLabel
                            else -> country.name
                        }
                        Text(
                            text = displayName,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }
}

private fun buildGridColors(items: List<MoodGenre>, columns: Int): List<Color> {
    val result = ArrayList<Color>(items.size)
    val colorIndices = ArrayList<Int>(items.size)
    for (i in items.indices) {
        val rowIndex = i / columns
        val colIndex = i % columns
        val conflictIndices = mutableSetOf<Int>()
        if (colIndex > 0 && i - 1 < colorIndices.size) {
            conflictIndices.add(colorIndices[i - 1])
        }
        if (rowIndex > 0 && i - columns >= 0 && i - columns < colorIndices.size) {
            conflictIndices.add(colorIndices[i - columns])
        }
        val (color, index) = assignRowColor(items[i], rowIndex, colIndex, conflictIndices)
        result.add(color)
        colorIndices.add(index)
    }
    return result
}

private fun formatBentoTitle(rawTitle: String): String {
    val title = rawTitle.trim()
    if (title.contains('\n')) return title

    // Si contiene '&', la bajada de línea se produce justo antes del '&' para que baje el '&'
    if (title.contains('&')) {
        if (title.contains(" & ")) {
            return title.replaceFirst(" & ", "\n& ")
        }
        val andRegex = Regex("""(\S+)\s*&\s*(\S+)""")
        if (andRegex.containsMatchIn(title)) {
            return title.replaceFirst(Regex("""\s*&\s*"""), "\n& ")
        }
    }

    // En todos los que tengan dos palabras siempre hacer bajada de línea
    val words = title.split(Regex("""\s+"""))
    if (words.size == 2) {
        return "${words[0]}\n${words[1]}"
    }

    return title
}

@Composable
fun BentoGlassCard(
    item: MoodGenre,
    cardColor: Color = remember(item.title) { BENTO_PALETTE[(item.title.hashCode() and 0x7FFFFFFF) % BENTO_PALETTE.size] },
    isWide: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pop = rememberClickPop()
    Box(
        modifier = modifier
            .popClickable(pop, onClick = onClick)
            .height(92.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        cardColor.copy(alpha = 0.88f),
                        cardColor.copy(alpha = 0.52f),
                        Color(0xFF0F1218),
                    ),
                    start = Offset(0f, 0f),
                    end = Offset(360f, 180f),
                ),
            )
            .border(
                BorderStroke(0.75.dp, Color.White.copy(alpha = 0.14f)),
                RoundedCornerShape(16.dp),
            ),
    ) {
        // Portada nítida en el sector derecho sin velos opacos que tapen la imagen
        item.thumbnailUrl?.let { artwork ->
            AsyncImage(
                model = artwork,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(if (isWide) 0.44f else 0.46f)
                    .align(Alignment.CenterEnd)
                    .popIcon(pop),
            )
        }

        // Título limpio alineado abajo a la izquierda sin romper palabras ni recortar texto
        val formattedTitle = remember(item.title) { formatBentoTitle(item.title) }
        val words = remember(formattedTitle) { formattedTitle.trim().split(Regex("[\\s\u00A0]+")) }
        val longestWordLength = remember(words) { words.maxOfOrNull { it.length } ?: 0 }

        val baseFontSize = remember(formattedTitle, longestWordLength) {
            when {
                longestWordLength >= 14 || formattedTitle.length >= 24 -> 11.5.sp
                longestWordLength >= 11 || formattedTitle.length >= 18 -> 12.5.sp
                longestWordLength >= 8 || formattedTitle.length >= 13 -> 13.5.sp
                else -> 15.sp
            }
        }
        val baseLineHeight = remember(baseFontSize) { (baseFontSize.value * 1.25f).sp }

        var currentFontSize by remember(baseFontSize) { mutableStateOf(baseFontSize) }
        var currentLineHeight by remember(baseLineHeight) { mutableStateOf(baseLineHeight) }

        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxHeight()
                .fillMaxWidth(if (item.thumbnailUrl != null) (if (isWide) 0.68f else 0.64f) else 1f)
                .padding(start = 12.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
            verticalArrangement = Arrangement.Bottom,
        ) {
            Text(
                text = formattedTitle,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = currentFontSize,
                    lineHeight = currentLineHeight,
                    shadow = Shadow(
                        color = Color.Black.copy(alpha = 0.85f),
                        offset = Offset(0f, 1f),
                        blurRadius = 3f,
                    ),
                    hyphens = Hyphens.None,
                    lineBreak = LineBreak.Heading,
                ),
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 3,
                softWrap = true,
                overflow = TextOverflow.Ellipsis,
                onTextLayout = { textLayoutResult ->
                    if (textLayoutResult.hasVisualOverflow && currentFontSize.value > 10f) {
                        currentFontSize = (currentFontSize.value - 1f).sp
                        currentLineHeight = (currentFontSize.value * 1.22f).sp
                    }
                },
            )
        }
    }
}

private val BENTO_PALETTE = listOf(
    Color(0xFFE11D48), // 0: Rose
    Color(0xFFEA580C), // 1: Tangerine
    Color(0xFFD97706), // 2: Amber
    Color(0xFF16A34A), // 3: Green
    Color(0xFF0D9488), // 4: Teal
    Color(0xFF0284C7), // 5: Sky Ocean
    Color(0xFF2563EB), // 6: Royal Blue
    Color(0xFF4F46E5), // 7: Indigo
    Color(0xFF7C3AED), // 8: Violet
    Color(0xFF9333EA), // 9: Purple
    Color(0xFFBE185D), // 10: Magenta
    Color(0xFFDC2626), // 11: Crimson
    Color(0xFF007A5A), // 12: Emerald
    Color(0xFF059669), // 13: Mint
    Color(0xFFC2410C), // 14: Terracotta
    Color(0xFFB45309), // 15: Bronze
    Color(0xFF1D4ED8), // 16: Cobalt
    Color(0xFF6B21A8), // 17: Deep Purple
)

private fun preferredColorIndex(title: String): Int {
    val lower = title.lowercase()
    return when {
        lower.contains("energ") || lower.contains("work") || lower.contains("gym") || lower.contains("entren") -> 0
        lower.contains("chill") || lower.contains("relax") || lower.contains("sleep") || lower.contains("dormir") -> 4
        lower.contains("party") || lower.contains("fiest") || lower.contains("dance") || lower.contains("electr") -> 8
        lower.contains("rock") || lower.contains("metal") || lower.contains("punk") -> 11
        lower.contains("pop") || lower.contains("hit") || lower.contains("exito") -> 10
        lower.contains("hip") || lower.contains("urban") || lower.contains("rap") || lower.contains("trap") || lower.contains("reggaet") -> 2
        lower.contains("focus") || lower.contains("concentr") || lower.contains("estudi") || lower.contains("acoust") || lower.contains("indie") -> 12
        lower.contains("r&b") || lower.contains("soul") || lower.contains("groove") -> 17
        lower.contains("jazz") || lower.contains("blues") || lower.contains("clasic") -> 6
        lower.contains("latin") || lower.contains("cumbia") || lower.contains("salsa") -> 14
        else -> -1
    }
}

private fun assignRowColor(
    item: MoodGenre,
    rowIndex: Int,
    colIndex: Int,
    conflictIndices: Set<Int>,
): Pair<Color, Int> {
    val paletteSize = BENTO_PALETTE.size
    val pref = preferredColorIndex(item.title)
    var candidate = if (pref >= 0) pref else ((rowIndex * 7 + colIndex * 9 + item.title.hashCode().let { (it and 0x7FFFFFFF) % paletteSize }) % paletteSize)

    var attempts = 0
    while (attempts < paletteSize) {
        val isConflicting = conflictIndices.any { conflict ->
            val diff = kotlin.math.abs(candidate - conflict)
            val cyclicDiff = kotlin.math.min(diff, paletteSize - diff)
            cyclicDiff < 3
        }
        if (!isConflicting) break
        candidate = (candidate + 5) % paletteSize
        attempts++
    }
    return BENTO_PALETTE[candidate] to candidate
}

/** Gap between mood cards, in both directions. */
private val MOOD_SPACING = 12.dp

const val MOOD_CARD_ASPECT = 1.72f

private val MOOD_MIN_CARD_WIDTH = 220.dp

private const val MOOD_MAX_COLUMNS = 6

private fun moodColumns(available: Dp): Int {
    val row = available - PAGE_GUTTER * 2
    return ((row + MOOD_SPACING) / (MOOD_MIN_CARD_WIDTH + MOOD_SPACING)).toInt().coerceIn(2, MOOD_MAX_COLUMNS)
}

@Composable
private fun ExploreSkeletonRows(columns: Int) {
    Column(Modifier.padding(horizontal = PAGE_GUTTER)) {
        repeat(5) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(bottom = 10.dp),
            ) {
                repeat(columns) {
                    ShimmerBox(
                        Modifier
                            .weight(1f)
                            .height(92.dp),
                        RoundedCornerShape(16.dp),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoodGenrePlaylistsScreen(
    title: String,
    state: UiState<List<HomeShelf>>,
    listState: LazyListState,
    onItemClick: (ShelfItem) -> Unit,
    onRetry: () -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        state = listState,
        contentPadding = contentPadding,
        modifier = modifier.fillMaxSize(),
    ) {
        item {
            Text(
                text = title,
                style = MaterialTheme.typography.displayLarge,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = PAGE_GUTTER, vertical = 8.dp),
            )
        }
        when (state) {
            UiState.Loading -> feedSkeleton()
            is UiState.Error -> item {
                MessageState(state.message, actionLabel = stringResource(Res.string.retry), onAction = onRetry)
            }
            is UiState.Success -> itemsIndexed(state.data, key = { _, shelf -> shelf.title }) { index, shelf ->
                Shelf(shelf = shelf, onItemClick = onItemClick)
            }
        }
    }
}
