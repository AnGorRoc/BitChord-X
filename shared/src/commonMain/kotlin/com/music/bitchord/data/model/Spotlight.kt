package com.music.bitchord.data.model

/**
 * The song for Home's spotlight billboard: the first one YouTube's own feed
 * recommends that the listener isn't hearing or hasn't just heard.
 *
 * YouTube already ranks the feed for the account, best first (Quick picks
 * leads it when signed in), so its order is the ranking here. An earlier
 * version scored every card by words in its shelf's title ("for you", "new",
 * "top"…) and by hard-coded years; in a Spanish interface "Selección rápida"
 * matched none of them, and the billboard went to whatever a title happened
 * to contain.
 *
 * Only filters are applied, never a re-order:
 *  - the current song, and history shelves (Recents, Listen again), which
 *    are what the listener has heard already;
 *  - shelves this app adds — borrowed from Explore ([HomeShelf.tail]) or
 *    built from local history ([HomeShelf.personal]) — which are not
 *    YouTube's recommendation for this account;
 *  - [avoid]: the cards of the shelf drawn right under the billboard, so the
 *    biggest picture on the page is never repeated a few pixels below it.
 */
fun selectSpotlightSong(
    shelves: List<HomeShelf>,
    currentSong: Song? = null,
    avoid: Set<String> = emptySet(),
): ShelfItem? {
    val history = shelves.filter { it.isHistory() }
    val heard = buildSet {
        currentSong?.videoId?.let(::add)
        addAll(avoid)
        history.forEach { shelf -> shelf.items.mapNotNullTo(this) { it.videoId } }
    }
    val feed = shelves.filterNot { it.isHistory() || it.tail || it.personal }

    return feed.firstNotNullOfOrNull { shelf ->
        shelf.items.firstOrNull { it.videoId != null && it.videoId !in heard }
    }
        // Nothing of YouTube's left: any unplayed track the page shows.
        ?: shelves.filterNot { it.isHistory() }
            .flatMap { it.items }
            .firstOrNull { it.videoId != null && it.videoId !in heard }
        // Last of all, the lead card of a card shelf, played or not.
        ?: shelves.firstOrNull { it.layout == ShelfLayout.CARDS && !it.isHistory() }
            ?.items?.firstOrNull()
}

private fun HomeShelf.isHistory(): Boolean {
    val title = title.lowercase()
    return HISTORY_WORDS.any { it in title }
}

private val HISTORY_WORDS = listOf("recent", "historial", "listen again", "volver a escuchar")
