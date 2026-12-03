package com.music.bitchord.data

import com.music.bitchord.data.model.ArtistRef
import com.music.bitchord.data.model.MoodGenre
import com.music.bitchord.data.model.MoodGenreSection
import com.music.bitchord.data.model.normalizedArtistName
import com.music.bitchord.data.stats.ArtistFacts
import com.music.bitchord.data.stats.ListeningStats
import com.music.bitchord.data.stats.ReplayPeriod
import java.text.Normalizer
import java.util.Locale

/**
 * What the listener plays, by genre and by artist, read from what the app
 * already knows: the Replay's own charts and the account's YouTube history,
 * with each artist's genres from [ArtistFacts] (Last.fm tags held to a fixed
 * vocabulary). Nothing here guesses a genre from an artist's name; an artist
 * with no tags simply doesn't vote, and with Replay genres turned off the
 * genre side is empty and every caller falls back to YouTube's own order.
 *
 * Shared by Explore's category order and the daily discovery row, which both
 * need to know how YouTube's mood and genre categories line up with it.
 */
object ListenerTaste {

    data class Snapshot(
        /** Canonical genre ([canonicalGenre]) → share of the listener's top genre, 0..1. */
        val genres: Map<String, Double> = emptyMap(),
        /** Best first; those with a channel id carry it. */
        val artists: List<ArtistRef> = emptyList(),
        /** Every artist the listener has played, by [normalizedArtistName]. */
        val heardArtists: Set<String> = emptySet(),
    ) {
        val isEmpty: Boolean get() = genres.isEmpty() && artists.isEmpty()
    }

    private const val TTL_MS = 5 * 60 * 1000L

    @Volatile private var cached: Snapshot? = null
    @Volatile private var expiresAtMs = 0L

    /** The last snapshot, however old, so a screen can order by it at first paint. */
    fun stale(): Snapshot? = cached

    fun fresh(): Snapshot? = cached?.takeIf { System.currentTimeMillis() < expiresAtMs }

    suspend fun load(): Snapshot {
        fresh()?.let { return it }
        val snapshot = compute()
        cached = snapshot
        expiresAtMs = System.currentTimeMillis() + TTL_MS
        return snapshot
    }

    private suspend fun compute(): Snapshot {
        val genreWeight = HashMap<String, Double>()
        val artists = LinkedHashMap<String, ArtistRef>()
        val heard = HashSet<String>()

        fun vote(artist: String, weight: Double) {
            ArtistFacts.genresFor(artist).forEach { genre ->
                val key = canonicalGenre(genre)
                if (key.isNotEmpty()) genreWeight[key] = (genreWeight[key] ?: 0.0) + weight
            }
        }

        runCatching {
            val summary = ListeningStats.summary(ReplayPeriod.ALL_TIME)
            val top = summary.genres.firstOrNull()?.ms?.coerceAtLeast(1L)?.toDouble()
            summary.genres.take(20).forEach { genre ->
                val key = canonicalGenre(genre.title)
                if (key.isNotEmpty() && top != null) {
                    genreWeight[key] = (genreWeight[key] ?: 0.0) + 2.0 * genre.ms / top
                }
            }
            summary.artists.forEachIndexed { index, artist ->
                val key = normalizedArtistName(artist.title)
                if (key.isEmpty()) return@forEachIndexed
                heard += key
                if (index < TOP_ARTISTS) artists.putIfAbsent(key, ArtistRef(name = artist.title, browseId = artist.browseId))
            }
        }

        runCatching {
            val history = YtMusicRepository.recentHistory().getOrNull().orEmpty()
            history.take(HISTORY_ROWS).forEach { song ->
                val names = song.artists.map { it.name }.ifEmpty { listOf(song.artist) }
                names.forEach { name ->
                    val key = normalizedArtistName(name)
                    if (key.isEmpty()) return@forEach
                    heard += key
                    vote(name, 1.0 / HISTORY_ROWS * 4)
                }
                val lead = song.artists.firstOrNull { it.browseId != null }
                if (lead != null) {
                    val key = normalizedArtistName(lead.name)
                    if (key.isNotEmpty() && artists.size < TOP_ARTISTS * 2) artists.putIfAbsent(key, ArtistRef(lead.name, lead.browseId))
                }
            }
        }

        val max = genreWeight.values.maxOrNull()?.takeIf { it > 0 }
        val genres = if (max == null) emptyMap() else genreWeight.mapValues { it.value / max }
        return Snapshot(genres = genres, artists = artists.values.toList(), heardArtists = heard)
    }

    private const val TOP_ARTISTS = 15
    private const val HISTORY_ROWS = 60

    // ---- YouTube's categories ------------------------------------------------

    /**
     * How much of the listener's taste [category] covers, 0..1: the weight of
     * the best of its genres. 0 for a category the table doesn't know or the
     * listener plays nothing of.
     */
    fun weightOf(category: MoodGenre, taste: Snapshot): Double = weightOfTitle(category.title, taste.genres)

    /**
     * Explore's categories, flattened, with the ones the listener plays lifted
     * to the front, most played first.
     *
     * YouTube's own page is "Moods & moments" and "Genres", each alphabetical,
     * so it says nothing about taste and the lift is all the ordering there is.
     * When YouTube does lead with a section of its own for the account ("For
     * you"), that section is its recommendation and stays first, as it is.
     * Nothing is pushed down: a category the listener has never played keeps
     * its place in YouTube's list.
     */
    fun orderCategories(sections: List<MoodGenreSection>, taste: Snapshot): List<MoodGenre> {
        val all = sections.flatMap { it.items }.distinctBy { it.browseId to it.params }
        if (all.isEmpty()) return all
        val pinned = sections.firstOrNull()?.takeIf { isPersonalised(it, sections) }?.items.orEmpty()
            .distinctBy { it.browseId to it.params }
        val pinnedKeys = pinned.mapTo(HashSet()) { it.browseId to it.params }
        val rest = all.filterNot { (it.browseId to it.params) in pinnedKeys }
        if (taste.genres.isEmpty()) return pinned + rest
        val lifted = rest.map { it to weightOf(it, taste) }
            .filter { it.second >= LIFT_THRESHOLD }
            .sortedByDescending { it.second }
            .map { it.first }
        val liftedSet = lifted.toHashSet()
        return pinned + lifted + rest.filterNot { it in liftedSet }
    }

    /** A first section titled for the account, or one that repeats categories listed later, is YouTube's pick. */
    private fun isPersonalised(first: MoodGenreSection, sections: List<MoodGenreSection>): Boolean {
        if (sections.size < 2) return false
        val title = first.title.trim().lowercase(Locale.ROOT)
        if (title == "for you" || title == "para ti" || title == "para vos") return true
        val later = sections.drop(1).flatMapTo(HashSet()) { s -> s.items.map { it.browseId to it.params } }
        return first.items.any { (it.browseId to it.params) in later }
    }

    /** Below this share of the top genre a category isn't "what the listener plays". */
    private const val LIFT_THRESHOLD = 0.2

    internal fun weightOfTitle(title: String, genres: Map<String, Double>): Double {
        if (genres.isEmpty()) return 0.0
        val members = genresOfCategory(title) ?: return 0.0
        return members.maxOf { genres[it] ?: 0.0 }
    }

    /** The genres a YouTube category title stands for, in either language, or null if unknown. */
    fun genresOfCategory(title: String): Set<String>? = CATEGORY_GENRES[categoryKey(title)]

    /**
     * Categories one step from [genres] in [ADJACENT]: what a listener of them
     * is likely to take to without having played it yet. Weighted by how much
     * of the listener's taste leads there.
     */
    fun adjacentGenres(genres: Map<String, Double>): Map<String, Double> {
        val out = HashMap<String, Double>()
        genres.forEach { (genre, weight) ->
            ADJACENT[genre]?.forEach { next ->
                if (next !in genres) out[next] = (out[next] ?: 0.0) + weight
            }
        }
        return out
    }

    /** As [ArtistFacts] normalises a tag: "Hip-Hop" and "hip hop" are one genre, "R&B" is "randb". */
    fun canonicalGenre(raw: String): String = raw.trim().lowercase(Locale.ROOT)
        .replace('-', ' ')
        .replace("&", "and")
        .replace(Regex("[^a-z0-9 ]"), "")
        .replace(Regex("\\s+"), " ")
        .trim()

    internal fun categoryKey(title: String): String =
        Normalizer.normalize(title.trim().lowercase(Locale.ROOT), Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
            .replace('-', ' ')
            .replace(Regex("\\s+"), " ")

    private fun entry(vararg titles: String, genres: Set<String>) =
        titles.map { categoryKey(it) to genres }

    /**
     * YouTube Music's mood and genre categories, as it titles them in Spanish
     * and English, against the [ArtistFacts] vocabulary. A table of what the
     * names mean, not of what anyone should like.
     */
    private val CATEGORY_GENRES: Map<String, Set<String>> = listOf(
        // Moods & moments
        entry("Calma", "Chill", genres = setOf("chillout", "lo fi", "ambient", "downtempo", "acoustic")),
        entry("Concentración", "Focus", genres = setOf("lo fi", "ambient", "classical", "instrumental", "post rock")),
        entry("Dormir", "Sleep", genres = setOf("ambient", "classical", "instrumental")),
        entry("Ejercicio", "Workout", genres = setOf("edm", "trap", "phonk", "hip hop", "drum and bass")),
        entry("Energía", "Energize", genres = setOf("edm", "electronic", "house", "pop", "dance")),
        entry("Fiesta", "Party", genres = setOf("reggaeton", "house", "edm", "dancehall", "latin")),
        entry("Gaming", genres = setOf("phonk", "edm", "dubstep", "drum and bass", "metalcore")),
        entry("Romance", genres = setOf("randb", "soul", "singer songwriter")),
        entry("Sentirse bien", "Para sentirse bien", "Feel good", genres = setOf("pop", "funk", "disco", "motown")),
        entry("Transporte", "Desplazamientos cotidianos", "Commute", genres = setOf("pop", "indie pop", "indie")),
        entry("Triste", "Sad", genres = setOf("emo", "singer songwriter", "acoustic", "indie")),
        // Genres
        entry("Africana", "African", genres = setOf("afrobeats", "afrobeat")),
        entry("Árabe", "Arabic", genres = setOf("world")),
        entry("Bachata", genres = setOf("latin")),
        entry("Blues", genres = setOf("blues")),
        entry("Bollywood e India", "Bollywood & Indian", genres = setOf("bollywood", "punjabi", "desi", "bhangra", "hindi", "sufi", "ghazal")),
        entry("Brasileña", "Brasilera", "Brazilian", genres = setOf("bossa nova")),
        entry("Clásica", "Classical", genres = setOf("classical", "opera")),
        entry("Country", "Country & Americana", "Country y americana", genres = setOf("country", "bluegrass", "americana")),
        entry("Cristiana y góspel", "Christian & gospel", genres = setOf("gospel", "christian")),
        entry("Cumbia", genres = setOf("latin")),
        entry("Dance y electrónica", "Dance & electronic", genres = setOf("electronic", "house", "deep house", "techno", "trance", "dubstep", "drum and bass", "edm", "garage", "jungle")),
        entry("Folk y tradicional", "Folk y acústica", "Folk & acoustic", genres = setOf("folk", "acoustic", "singer songwriter")),
        entry("Hip-hop", genres = setOf("hip hop", "rap", "trap", "drill", "grime", "boom bap", "cloud rap", "conscious hip hop", "west coast rap", "east coast rap")),
        entry("Hiphop en español", "Hip-hop en español", genres = setOf("hip hop", "rap", "trap")),
        entry("Indie y alternativa", "Indie & alternative", genres = setOf("indie", "indie pop", "indie rock", "alternative", "alternative rock", "shoegaze", "dream pop", "post punk", "britpop", "new wave")),
        entry("Jazz", genres = setOf("jazz", "swing", "big band", "bossa nova")),
        entry("K-Pop", genres = setOf("k pop")),
        entry("Metal", genres = setOf("metal", "heavy metal", "doom metal", "black metal", "death metal", "thrash metal", "metalcore", "hardcore")),
        entry("Música mexicana", genres = setOf("latin")),
        entry("Musicales y bandas sonoras", "Soundtracks & musicals", genres = setOf("soundtrack")),
        entry("Pop", genres = setOf("pop", "synthpop", "art pop", "hyperpop", "c pop")),
        entry("Pop japonés", "J-Pop", genres = setOf("j pop", "j rock")),
        entry("Pop Latino", "Latin pop", genres = setOf("latin")),
        entry("R&B y soul", "R&B & soul", genres = setOf("randb", "soul", "funk", "motown")),
        entry("Reggae y caribeña", "Reggae y caribe", "Reggae & caribbean", genres = setOf("reggae", "dancehall", "ska")),
        entry("Rock", genres = setOf("rock", "hard rock", "progressive rock", "psychedelic", "garage rock", "grunge", "punk", "punk rock", "surf rock", "rockabilly")),
        entry("Rock argentino", "Argentinian rock", genres = setOf("rock", "alternative rock")),
        entry("Rock en español", "Latin rock", genres = setOf("rock", "alternative rock")),
        entry("Tropical", genres = setOf("latin", "salsa")),
        entry("Urbano", "Latin urban", genres = setOf("reggaeton", "trap", "latin")),
        entry("Vallenato", genres = setOf("latin")),
    ).flatten().toMap()

    /**
     * Genres that sit next to each other: one a listener of the first tends to
     * take to. Used only to suggest a step outside what is played, never to
     * order what YouTube already ordered.
     */
    private val ADJACENT: Map<String, List<String>> = mapOf(
        "rock" to listOf("blues", "indie rock", "hard rock", "alternative rock", "psychedelic"),
        "alternative rock" to listOf("indie rock", "shoegaze", "post punk", "grunge"),
        "indie" to listOf("dream pop", "indie pop", "folk", "shoegaze"),
        "indie rock" to listOf("post punk", "indie pop", "garage rock"),
        "pop" to listOf("synthpop", "indie pop", "k pop", "latin", "randb"),
        "hip hop" to listOf("randb", "soul", "jazz", "trap", "boom bap"),
        "rap" to listOf("randb", "trap", "drill", "grime"),
        "trap" to listOf("reggaeton", "phonk", "drill", "hip hop"),
        "reggaeton" to listOf("dancehall", "afrobeats", "trap", "latin"),
        "latin" to listOf("salsa", "bossa nova", "reggaeton", "afrobeats"),
        "randb" to listOf("soul", "funk", "hip hop", "afrobeats"),
        "soul" to listOf("funk", "jazz", "motown", "blues"),
        "electronic" to listOf("house", "techno", "downtempo", "ambient", "synthpop"),
        "house" to listOf("deep house", "techno", "disco", "garage"),
        "techno" to listOf("house", "industrial", "trance"),
        "edm" to listOf("house", "dubstep", "drum and bass", "trance"),
        "metal" to listOf("hard rock", "metalcore", "doom metal", "industrial"),
        "punk" to listOf("hardcore", "post punk", "emo", "garage rock"),
        "jazz" to listOf("soul", "blues", "bossa nova", "funk"),
        "blues" to listOf("soul", "rock", "jazz", "americana"),
        "folk" to listOf("americana", "singer songwriter", "bluegrass", "indie"),
        "classical" to listOf("soundtrack", "ambient", "instrumental", "jazz"),
        "lo fi" to listOf("jazz", "downtempo", "chillout", "ambient"),
        "k pop" to listOf("j pop", "pop", "randb"),
        "j pop" to listOf("k pop", "j rock", "synthpop"),
        "afrobeats" to listOf("dancehall", "reggaeton", "randb", "afrobeat"),
        "reggae" to listOf("dancehall", "ska", "afrobeat"),
        "country" to listOf("americana", "folk", "bluegrass"),
        "bollywood" to listOf("punjabi", "sufi", "bhangra"),
        "synthpop" to listOf("new wave", "dream pop", "electronic"),
        "emo" to listOf("punk", "indie rock", "post punk"),
        "soundtrack" to listOf("classical", "ambient", "instrumental"),
    )
}
