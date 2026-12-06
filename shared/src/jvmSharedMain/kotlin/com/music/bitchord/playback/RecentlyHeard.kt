package com.music.bitchord.playback

import com.music.bitchord.data.model.QueueTier
import com.music.bitchord.data.model.Song
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.io.File
import kotlin.random.Random

/**
 * What this device has actually heard in the last [WINDOW_MS], so that nothing
 * the app picks at random hands it back again.
 *
 * ## The one rule every random pick follows
 *
 * Shuffle, AutoPlay, a started radio, a Made for You station and every
 * "shuffle" button used to roll their dice on their own, and each one was fair
 * in isolation: a shuffled playlist could open on the song that ended ten
 * minutes ago, and AutoPlay could suggest the track the radio had just played.
 * Here the dice are loaded the same way everywhere:
 *
 *  - Where the app *chooses* what to add (AutoPlay, radio, stations) a song
 *    heard in the window is left out. It only comes back when there is
 *    literally nothing else to play, because silence is worse than a repeat.
 *  - Where the app only *orders* what the listener asked for (shuffling a
 *    playlist or an album) nothing is removed — the listener asked for those
 *    songs — but everything not heard recently plays first, and what was heard
 *    goes to the back, the longest-ago first.
 *
 * ## What it does not touch
 *
 * A loop. Repeat-all is the listener asking for the same songs again, so the
 * second and later cycles of a repeated queue are ordered as if this didn't
 * exist; otherwise every song would be "recent" and the order of the last cycle
 * would come straight back. Nor anything the listener chose by hand: the track
 * they tapped, and what they put in the queue themselves.
 *
 * ## What counts as heard
 *
 * Any song that made a sound, however briefly. A song skipped after two
 * seconds is the clearest thing a listener can say about it — not this — so
 * it is the last one that should come straight back; counting only songs
 * played through would let exactly the rejected ones return. The players call
 * [noteAudible] the moment a track starts sounding, and the listening sampler
 * behind [com.music.bitchord.data.stats.ListeningStats] does too, as a
 * backstop. A queue restored at start-up and never played is not heard.
 *
 * Matched on id and, so that the music video of a song counts as the song, on
 * its normalised title and any of its artists — the same reading
 * [QueueBuilder] uses to de-duplicate a station.
 */
object RecentlyHeard {

    /** How far back "recently" reaches. */
    const val WINDOW_MS: Long = 12L * 60 * 60 * 1000

    /**
     * Recent songs are ordered in bands of this width, oldest band first, and
     * stay shuffled inside a band. Sorting strictly by when each was heard
     * would replay the previous order exactly when the whole list was heard.
     */
    const val BAND_MS: Long = 3L * 60 * 60 * 1000

    @Serializable
    private data class Entry(
        val id: String,
        val title: String = "",
        val artist: String = "",
        val at: Long,
    )

    private val lock = Any()
    private val entries = LinkedHashMap<String, Entry>()
    private var file: File? = null
    /** The track last marked, so a pause and resume, or every sampler tick, is not a disk write. */
    private var audibleId: String? = null

    private val json = Json { ignoreUnknownKeys = true }
    private val writer = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val writeLock = Mutex()

    /** Overridable so tests can move time. */
    @Volatile
    var clock: () -> Long = { System.currentTimeMillis() }

    /** Loads what was heard before the process started; idempotent. */
    fun init(storage: File) {
        synchronized(lock) {
            if (file == storage) return
            file = storage
            val loaded = runCatching {
                if (storage.exists()) json.decodeFromString(ListSerializer(Entry.serializer()), storage.readText()) else emptyList()
            }.getOrDefault(emptyList())
            loaded.forEach { entry ->
                val previous = entries[entry.id]
                if (previous == null || previous.at < entry.at) entries[entry.id] = entry
            }
            prune(clock())
        }
    }

    /**
     * [song] has started sounding: it counts as heard from now, skipped or not.
     * Repeated calls for the track that is already sounding change nothing.
     */
    fun noteAudible(song: Song) {
        if (song.videoId.isBlank()) return
        val fresh = synchronized(lock) {
            if (song.videoId == audibleId) {
                false
            } else {
                audibleId = song.videoId
                true
            }
        }
        if (fresh) markHeard(song)
    }

    /** Records [song] as heard at [at]. */
    fun markHeard(song: Song, at: Long = clock()) {
        if (song.videoId.isBlank()) return
        synchronized(lock) {
            entries.remove(song.videoId)
            entries[song.videoId] = Entry(song.videoId, song.title, song.artist, at)
            prune(at)
        }
        persist()
    }

    /** Forgets everything; for tests and for a wiped profile. */
    fun clear() {
        synchronized(lock) {
            entries.clear()
            audibleId = null
        }
        persist()
    }

    /** An immutable reading of the window as it stands at [now]. */
    fun view(now: Long = clock()): Recent {
        val live = synchronized(lock) { entries.values.filter { now - it.at in 0 until WINDOW_MS } }
        if (live.isEmpty()) return Recent.EMPTY
        val byId = HashMap<String, Long>(live.size)
        val byKey = HashMap<String, Long>(live.size * 2)
        live.forEach { entry ->
            byId[entry.id] = maxOf(byId[entry.id] ?: 0L, entry.at)
            recordingKeys(entry.title, entry.artist).forEach { key ->
                byKey[key] = maxOf(byKey[key] ?: 0L, entry.at)
            }
        }
        return Recent(now, byId, byKey)
    }

    private fun prune(now: Long) {
        val iterator = entries.values.iterator()
        while (iterator.hasNext()) {
            if (now - iterator.next().at >= WINDOW_MS) iterator.remove()
        }
    }

    private fun persist() {
        val target = synchronized(lock) { file } ?: return
        writer.launch {
            writeLock.withLock {
                val snapshot = synchronized(lock) { entries.values.toList() }
                runCatching {
                    target.parentFile?.mkdirs()
                    val temp = File(target.parentFile, target.name + ".tmp")
                    temp.writeText(json.encodeToString(ListSerializer(Entry.serializer()), snapshot))
                    if (!temp.renameTo(target)) {
                        target.delete()
                        temp.renameTo(target)
                    }
                }
            }
        }
    }

    /** Title-plus-artist keys a recording can be recognised by under another id. */
    internal fun recordingKeys(title: String, artist: String): List<String> {
        val name = QueueBuilder.normalisedTitle(title)
        if (name.isEmpty()) return emptyList()
        return QueueBuilder.artistSet(artist).map { "$name\u0000$it" }
    }

    /**
     * The window frozen at one moment, so a single shuffle or batch is decided
     * against one consistent picture.
     */
    class Recent internal constructor(
        private val now: Long,
        private val byId: Map<String, Long>,
        private val byKey: Map<String, Long>,
    ) {
        val isEmpty: Boolean get() = byId.isEmpty()

        /** When [song] was last heard inside the window, or null. */
        fun heardAt(song: Song): Long? {
            if (byId.isEmpty()) return null
            byId[song.videoId]?.let { return it }
            var latest: Long? = null
            for (key in recordingKeys(song.title, song.artist)) {
                val at = byKey[key] ?: continue
                if (latest == null || at > latest) latest = at
            }
            return latest
        }

        fun wasHeard(song: Song): Boolean = heardAt(song) != null

        /**
         * 0 for a song not heard in the window. Otherwise 1 + its band,
         * counting from the band heard longest ago, so a smaller rank plays
         * sooner.
         */
        fun rank(song: Song): Int {
            val at = heardAt(song) ?: return 0
            val age = (now - at).coerceIn(0L, WINDOW_MS - 1)
            val bands = ((WINDOW_MS + BAND_MS - 1) / BAND_MS).toInt()
            val fromOldest = ((WINDOW_MS - 1 - age) / BAND_MS).toInt().coerceIn(0, bands - 1)
            return 1 + fromOldest
        }

        /**
         * [items], already in a random order, with the songs not heard
         * recently kept in that order at the front and the recent ones moved
         * behind them, the longest-ago band first. Nothing is dropped.
         */
        fun <T> deprioritize(items: List<T>, songOf: (T) -> Song): List<T> {
            if (byId.isEmpty() || items.size < 2) return items
            val ranks = IntArray(items.size) { rank(songOf(items[it])) }
            if (ranks.all { it == 0 }) return items
            return items.indices.sortedBy { ranks[it] }.map { items[it] }
        }

        /** Index-based [deprioritize] for orders that are permutations of a list. */
        fun deprioritizeIndices(order: List<Int>, songAt: (Int) -> Song?): List<Int> {
            if (byId.isEmpty() || order.size < 2) return order
            val ranks = IntArray(order.size) { pos -> songAt(order[pos])?.let(::rank) ?: 0 }
            if (ranks.all { it == 0 }) return order
            return order.indices.sortedBy { ranks[it] }.map { order[it] }
        }

        /** [items] shuffled, then [deprioritize]d. */
        fun <T> shuffled(items: List<T>, random: Random = Random.Default, songOf: (T) -> Song): List<T> =
            deprioritize(items.shuffled(random), songOf)

        /** Only what was not heard recently. */
        fun <T> fresh(items: List<T>, songOf: (T) -> Song): List<T> =
            if (byId.isEmpty()) items else items.filter { !wasHeard(songOf(it)) }

        /**
         * Candidates for something the app adds on its own: the fresh ones, or
         * — only when every one of them was heard recently — all of them, the
         * longest-ago first, so playback never stops for want of a new song.
         */
        fun <T> freshOrFallback(items: List<T>, songOf: (T) -> Song): List<T> {
            if (byId.isEmpty()) return items
            val fresh = fresh(items, songOf)
            return fresh.ifEmpty { deprioritize(items, songOf) }
        }

        /**
         * Where a shuffled start should begin: a random song not heard
         * recently, or the one heard longest ago when all of them were.
         */
        fun <T> pickLead(items: List<T>, random: Random = Random.Default, songOf: (T) -> Song): Int {
            if (items.isEmpty()) return -1
            if (byId.isEmpty()) return items.indices.random(random)
            val ranks = IntArray(items.size) { rank(songOf(items[it])) }
            val best = ranks.min()
            return items.indices.filter { ranks[it] == best }.random(random)
        }

        companion object {
            val EMPTY = Recent(0L, emptyMap(), emptyMap())
        }
    }
}

/**
 * [QueueBuilder.extend] over the candidates not heard in the last hours (see
 * [RecentlyHeard]). Only when none of them is left — and [allowHeard] says the
 * caller has no better station to ask — does it fall back to what was heard,
 * the longest-ago first, so AutoPlay never runs dry.
 */
fun extendWithoutRecent(
    existing: List<Song>,
    candidates: List<Song>,
    limit: Int,
    preferVideos: Boolean = false,
    allowVideoFallback: Boolean = true,
    allowHeard: Boolean = true,
    recent: RecentlyHeard.Recent = RecentlyHeard.view(),
): List<Song> {
    val fresh = recent.fresh(candidates) { it }
    val picked = QueueBuilder.extend(existing, fresh, limit, preferVideos, allowVideoFallback)
    if (picked.isNotEmpty() || !allowHeard || fresh.size == candidates.size) return picked
    val heard = recent.deprioritize(candidates.filter(recent::wasHeard)) { it }
    return QueueBuilder.extend(existing, heard, limit, preferVideos, allowVideoFallback)
}

/**
 * Positions in [queue] after [currentIndex] holding an AutoPlay copy of the
 * song now playing — the same recording, the music video included — that
 * should go now it has been heard. AutoPlay picked them before the song was
 * heard by some other way: queued by hand with "Play next", say, while the
 * station already had it waiting. Only AutoPlay's own rows: what the listener
 * queued or the album they started is theirs to hear twice.
 *
 * [keepNext] spares the row right after the current one, for when the player
 * is already blending into it. Returned highest first, so removing them one by
 * one never shifts a position still to be removed.
 */
fun upcomingAutoplayCopies(queue: List<Song>, currentIndex: Int, keepNext: Boolean = false): List<Int> {
    val playing = queue.getOrNull(currentIndex) ?: return emptyList()
    val from = currentIndex + if (keepNext) 2 else 1
    return (queue.lastIndex downTo from).filter { at ->
        queue[at].queueTier == QueueTier.AUTOPLAY &&
            QueueBuilder.isSameRecording(queue[at], playing)
    }
}
