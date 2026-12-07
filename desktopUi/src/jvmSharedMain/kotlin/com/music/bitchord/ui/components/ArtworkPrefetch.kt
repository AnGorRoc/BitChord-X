package com.music.bitchord.ui.components

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.compose.LocalPlatformContext
import coil3.request.Disposable
import coil3.request.ImageRequest
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged

/** How many rows past the bottom of the viewport get their covers fetched ahead of the scroll. */
const val ARTWORK_PREFETCH_AHEAD = 8

/** How long a scroll must pause before the rows ahead of it are warmed. */
private const val PREFETCH_SETTLE_MS = 150L

private fun prefetchRequest(context: PlatformContext, url: String): ImageRequest =
    ImageRequest.Builder(context).data(url).artworkPriority(ArtworkPriority.PREFETCH).build()

/**
 * Predictively warms Coil's disk/memory cache with a collection of image URLs.
 *
 * Called during startup, tab transitions or when fresh shelves arrive so that
 * upcoming images are pre-downloaded and ready before their composables measure.
 * These are the lowest-priority loads: see [ArtworkPriority.PREFETCH].
 */
fun prefetchArtwork(context: PlatformContext, urls: Iterable<String?>) {
    val loader = SingletonImageLoader.get(context)
    val seen = mutableSetOf<String>()
    for (url in urls) {
        if (!url.isNullOrBlank() && seen.add(url)) {
            loader.enqueue(prefetchRequest(context, url))
        }
    }
}

/**
 * The prefetch requests of one scroll position. A newer position replaces
 * them, so a fling does not leave a trail of covers for rows it already passed.
 */
private class PrefetchBatch {
    private var pending = emptyList<Disposable>()

    fun replace(context: PlatformContext, urls: Sequence<String?>) {
        pending.forEach { it.dispose() }
        val loader = SingletonImageLoader.get(context)
        pending = urls
            .filterNotNull()
            .filter { it.isNotBlank() }
            .distinct()
            .map { loader.enqueue(prefetchRequest(context, it)) }
            .toList()
    }

    fun clear() {
        pending.forEach { it.dispose() }
        pending = emptyList()
    }
}

/**
 * Runs [urlsAt] for the position the scroll settles on and prefetches what it
 * returns, dropping the previous position's loads that have not finished.
 */
@Composable
private fun PrefetchOnSettle(
    state: LazyListState,
    key: Any?,
    urlsAt: (last: Int) -> Sequence<String?>,
) {
    val context = LocalPlatformContext.current
    val currentKey by rememberUpdatedState(key)
    val currentUrlsAt by rememberUpdatedState(urlsAt)
    LaunchedEffect(state) {
        val batch = PrefetchBatch()
        try {
            snapshotFlow { state.layoutInfo.visibleItemsInfo.lastOrNull()?.index to currentKey }
                .distinctUntilChanged()
                .collectLatest { (last, _) ->
                    if (last == null) return@collectLatest
                    // A fling passes through dozens of positions; only the one
                    // it stops at is worth warming.
                    delay(PREFETCH_SETTLE_MS)
                    batch.replace(context, currentUrlsAt(last))
                }
        } finally {
            batch.clear()
        }
    }
}

/**
 * Asks Coil for the covers of the rows just below [state]'s viewport, so the
 * ones the scroll reaches next are already cached when their row composes.
 *
 * The rows on screen are left to their own `AsyncImage`, so they still load
 * first; only the rows past them are fetched early, at the lowest priority and
 * only once the scroll pauses. [artwork] is indexed the way the lazy list is —
 * one entry per lazy item, null for an item with no cover — and each URL must
 * be the one its row loads, or Coil's cache misses it.
 */
@Composable
fun PrefetchArtworkAhead(
    state: LazyListState,
    artwork: List<String?>,
) {
    PrefetchOnSettle(state, artwork) { last ->
        (last + 1..minOf(last + ARTWORK_PREFETCH_AHEAD, artwork.lastIndex)).asSequence().map { artwork[it] }
    }
}

/**
 * Prefetches chunked/grouped artwork ahead of horizontal or vertical scrolling,
 * e.g. for multi-row columns where each lazy item holds a list of tracks.
 */
@Composable
fun PrefetchArtworkGroupsAhead(
    state: LazyListState,
    artworkGroups: List<List<String?>>,
    ahead: Int = ARTWORK_PREFETCH_AHEAD,
) {
    PrefetchOnSettle(state, artworkGroups) { last ->
        (last + 1..minOf(last + ahead, artworkGroups.lastIndex)).asSequence().flatMap { artworkGroups[it].asSequence() }
    }
}

/**
 * Prefetches the covers of vertical shelves/rows just below the viewport in a
 * vertical feed ([HomeScreen], [ExploreScreen]), ensuring that when the listener
 * scrolls down, upcoming shelves arrive with their initial artwork already cached.
 */
@Composable
fun PrefetchVerticalArtworkAhead(
    state: LazyListState,
    artworkByItem: List<List<String?>>,
    ahead: Int = 3,
) {
    PrefetchOnSettle(state, artworkByItem) { last ->
        (last + 1..minOf(last + ahead, artworkByItem.lastIndex)).asSequence().flatMap { artworkByItem[it].asSequence() }
    }
}
