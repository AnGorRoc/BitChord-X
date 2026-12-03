package com.music.bitchord.data

import com.music.bitchord.data.DebugLog as Log
import com.music.bitchord.data.model.HomeShelf
import com.music.bitchord.data.model.MoodGenre
import com.music.bitchord.data.model.normalizedArtistName
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.MonthDay
import kotlin.random.Random

/**
 * Explore's daily row: a handful of doors out of what the listener already
 * plays, each one something YouTube serves — a mood or genre category, an
 * artist's page, another country's chart — chosen by who the listener is and
 * when it is, never by a search this app writes.
 *
 * Every card is one of six kinds, each a different distance from home:
 *  - [Kind.MOMENT]: the mood category that fits the hour and the day (a
 *    Friday night is a party, a Sunday afternoon is calm, December is
 *    Christmas);
 *  - [Kind.HOME_GROUND]: a genre the listener plays a lot;
 *  - [Kind.NEXT_DOOR]: a genre one step from theirs (rock → blues, trap →
 *    reggaeton) that they haven't played yet;
 *  - [Kind.FANS_ALSO]: an artist YouTube's "Fans might also like" puts one or
 *    two steps from one of their top artists, that they have never played;
 *  - [Kind.NEW_TERRITORY]: a genre they have never played at all;
 *  - [Kind.AROUND_THE_WORLD]: what another country is playing this week,
 *    leaning toward countries whose scenes sit next to the listener's.
 *
 * The moment always has a card, and the listener's own ground one when there
 * is a taste to read; the rest of the row is drawn from the other kinds by how
 * often the listener has taken each one up before ([Feedback]), so a listener
 * who keeps opening the world's charts gets more of them and one who never
 * leaves home is still offered a way out. The draw is seeded by the date, so
 * the row holds for the day and changes the next.
 */
object DailyDiscovery {

    enum class Kind { MOMENT, HOME_GROUND, NEXT_DOOR, FANS_ALSO, NEW_TERRITORY, AROUND_THE_WORLD }

    /** When the row is built for: the section's heading names it. */
    enum class Moment {
        MONDAY, WEEKDAY_MORNING, WEEKDAY_AFTERNOON, EVENING, FRIDAY_NIGHT,
        WEEKEND, SUNDAY, LATE_NIGHT, HOLIDAYS,
    }

    sealed interface Target {
        data class Category(val category: MoodGenre) : Target
        data class Artist(val browseId: String, val name: String) : Target
        /** [shelves] are the chart page as [YtMusicRepository.charts] returned it. */
        data class Chart(val region: String, val shelves: List<HomeShelf>) : Target
    }

    data class Card(
        val kind: Kind,
        /** The category's or artist's name; for a chart, the country code. */
        val title: String,
        /** What the reason line names: the artist a [Kind.FANS_ALSO] card is next to. */
        val subject: String? = null,
        val artworkUrl: String? = null,
        /** YouTube's own colour for a category's button, as ARGB. */
        val color: Long? = null,
        val target: Target,
    )

    data class Row(val moment: Moment, val cards: List<Card>)

    private const val CARDS = 5

    @Volatile private var built: Pair<String, Row>? = null

    /** Today's row if it has been built, for a first paint without waiting. */
    fun today(now: LocalDateTime = LocalDateTime.now()): Row? =
        built?.takeIf { it.first == dayKey(now) }?.second

    /**
     * Today's row, built once a day (and again if the categories it was built
     * from were missing). [categories] is Explore's list as loaded; [region]
     * the listener's own chart country, never offered as another's.
     */
    suspend fun build(
        categories: List<MoodGenre>,
        region: String?,
        now: LocalDateTime = LocalDateTime.now(),
    ): Row {
        today(now)?.takeIf { it.cards.size >= 3 }?.let { return it }
        val taste = ListenerTaste.load()
        val row = compose(categories, taste, region, now, dayKey(now).hashCode(), Feedback.rates())
        if (categories.isEmpty()) return row
        Feedback.shown(row.cards.map { it.kind })
        built = dayKey(now) to row
        Log.d("BitChord", "daily: ${row.moment} ${row.cards.map { "${it.kind}:${it.title}" }}")
        return row
    }

    /** The listener opened a card: their next rows lean that way. */
    fun opened(kind: Kind) = Feedback.tapped(kind)

    internal suspend fun compose(
        categories: List<MoodGenre>,
        taste: ListenerTaste.Snapshot,
        region: String?,
        now: LocalDateTime,
        seed: Int,
        rates: Map<Kind, Double>,
        fetchFansAlso: suspend (Random) -> Card? = { fansAlsoCard(taste, it) },
        fetchWorld: suspend (Random) -> Card? = { worldCard(taste, region, it) },
        artwork: suspend (List<Card>) -> List<Card> = { it.withArtwork() },
    ): Row = coroutineScope {
        // One generator per branch: the two lookups run side by side, and a
        // shared one would hand out its numbers in whichever order they ask.
        val random = Random(seed)
        val moment = momentOf(now)
        val genres = categories.filter { ListenerTaste.genresOfCategory(it.title) != null && !isMood(it) }
        val used = HashSet<String>()
        fun MoodGenre.free() = (browseId to params).toString() !in used
        fun take(card: Card?): Card? {
            val target = card?.target as? Target.Category ?: return card
            used += (target.category.browseId to target.category.params).toString()
            return card
        }

        // The two that cost requests are fetched only if drawn.
        val fansAlso = async(start = CoroutineStart.LAZY) {
            if (taste.artists.any { it.browseId != null }) fetchFansAlso(Random(seed + 1)) else null
        }
        val world = async(start = CoroutineStart.LAZY) { fetchWorld(Random(seed + 2)) }

        val cards = mutableListOf<Card>()
        take(momentCard(moment, categories, random))?.let(cards::add)
        take(homeGround(genres, taste, random) { it.free() })?.let(cards::add)

        // The rest of the row in the order drawn, each kind weighted by how
        // often the listener takes it up.
        val pool = Kind.entries.filter { it != Kind.MOMENT }.toMutableList()
        val order = buildList {
            while (pool.isNotEmpty()) {
                val kind = weightedPick(pool, random) { kind -> PRIOR.getValue(kind) * (rates[kind] ?: 0.5) }
                pool.remove(kind)
                add(kind)
            }
        }
        // Those that made the row start together rather than one after the other.
        order.take(CARDS - cards.size).forEach { kind ->
            if (kind == Kind.FANS_ALSO) fansAlso.start()
            if (kind == Kind.AROUND_THE_WORLD) world.start()
        }
        for (kind in order) {
            if (cards.size >= CARDS) break
            val card = when (kind) {
                Kind.HOME_GROUND -> homeGround(genres, taste, random) { it.free() }
                Kind.NEXT_DOOR -> nextDoor(genres, taste, random) { it.free() }
                Kind.NEW_TERRITORY -> newTerritory(genres, taste, random) { it.free() }
                Kind.FANS_ALSO -> fansAlso.await()
                Kind.AROUND_THE_WORLD -> world.await()
                Kind.MOMENT -> null
            }
            take(card)?.let(cards::add)
        }
        // A kind that came up empty (no taste yet, a failed request) leaves
        // room: fill it with somewhere the listener hasn't been.
        while (cards.size < CARDS) {
            take(newTerritory(genres, taste, random) { it.free() })?.let(cards::add) ?: break
        }
        fansAlso.cancel()
        world.cancel()
        Row(moment, artwork(cards))
    }

    /** How likely each kind is to be drawn before the listener has shown a preference. */
    private val PRIOR = mapOf(
        Kind.MOMENT to 1.0,
        Kind.HOME_GROUND to 0.6,
        Kind.NEXT_DOOR to 1.0,
        Kind.FANS_ALSO to 1.0,
        Kind.NEW_TERRITORY to 0.7,
        Kind.AROUND_THE_WORLD to 0.8,
    )

    // ---- The moment -----------------------------------------------------------

    internal fun momentOf(now: LocalDateTime): Moment {
        val day = MonthDay.from(now)
        if (day >= MonthDay.of(12, 15) || day <= MonthDay.of(1, 6)) return Moment.HOLIDAYS
        val hour = now.hour
        return when {
            hour < 5 -> Moment.LATE_NIGHT
            now.dayOfWeek == DayOfWeek.FRIDAY && hour >= 18 -> Moment.FRIDAY_NIGHT
            now.dayOfWeek == DayOfWeek.SATURDAY && hour >= 18 -> Moment.FRIDAY_NIGHT
            now.dayOfWeek == DayOfWeek.SUNDAY -> Moment.SUNDAY
            now.dayOfWeek == DayOfWeek.SATURDAY -> Moment.WEEKEND
            now.dayOfWeek == DayOfWeek.MONDAY && hour < 12 -> Moment.MONDAY
            hour >= 20 -> Moment.EVENING
            hour < 12 -> Moment.WEEKDAY_MORNING
            hour < 18 -> Moment.WEEKDAY_AFTERNOON
            else -> Moment.EVENING
        }
    }

    /** The mood categories that suit a moment, best first, by title in either language. */
    private val MOMENT_MOODS: Map<Moment, List<String>> = mapOf(
        Moment.MONDAY to listOf("Ejercicio", "Workout", "Energía", "Energize", "Concentración", "Focus"),
        Moment.WEEKDAY_MORNING to listOf("Concentración", "Focus", "Sentirse bien", "Para sentirse bien", "Feel good", "Transporte", "Desplazamientos cotidianos", "Commute"),
        Moment.WEEKDAY_AFTERNOON to listOf("Concentración", "Focus", "Energía", "Energize", "Sentirse bien", "Para sentirse bien", "Feel good"),
        Moment.EVENING to listOf("Calma", "Chill", "Romance", "Sentirse bien", "Para sentirse bien", "Feel good"),
        Moment.FRIDAY_NIGHT to listOf("Fiesta", "Party", "Energía", "Energize"),
        Moment.WEEKEND to listOf("Sentirse bien", "Para sentirse bien", "Feel good", "Fiesta", "Party", "Ejercicio", "Workout"),
        Moment.SUNDAY to listOf("Calma", "Chill", "Sentirse bien", "Para sentirse bien", "Feel good", "Romance"),
        Moment.LATE_NIGHT to listOf("Dormir", "Sleep", "Calma", "Chill", "Triste", "Sad"),
        Moment.HOLIDAYS to listOf("Navidad", "Christmas", "Fiesta", "Party", "Sentirse bien", "Feel good"),
    )

    private val MOOD_KEYS: Set<String> = MOMENT_MOODS.values.flatten().mapTo(HashSet(), ListenerTaste::categoryKey) +
        listOf("Gaming", "Romance", "Triste", "Sad", "Hanukkah", "Navidad", "Christmas").map(ListenerTaste::categoryKey)

    private fun isMood(category: MoodGenre): Boolean = ListenerTaste.categoryKey(category.title) in MOOD_KEYS

    private fun momentCard(moment: Moment, categories: List<MoodGenre>, random: Random): Card? {
        val wanted = MOMENT_MOODS.getValue(moment).map(ListenerTaste::categoryKey)
        val fitting = wanted.mapNotNull { key -> categories.firstOrNull { ListenerTaste.categoryKey(it.title) == key } }
            .distinctBy { it.browseId to it.params }
        // The first fits best; the others keep the same moment from being the same card every week.
        val pick = if (fitting.size > 1 && random.nextFloat() < 0.35f) fitting.drop(1).random(random) else fitting.firstOrNull()
        return pick?.let { categoryCard(Kind.MOMENT, it) }
    }

    // ---- Genres ---------------------------------------------------------------

    private fun homeGround(
        genres: List<MoodGenre>,
        taste: ListenerTaste.Snapshot,
        random: Random,
        free: (MoodGenre) -> Boolean,
    ): Card? {
        val weighted = genres.filter(free).map { it to ListenerTaste.weightOf(it, taste) }.filter { it.second >= 0.2 }
        if (weighted.isEmpty()) return null
        return categoryCard(Kind.HOME_GROUND, weightedPick(weighted, random) { it.second }.first)
    }

    private fun nextDoor(
        genres: List<MoodGenre>,
        taste: ListenerTaste.Snapshot,
        random: Random,
        free: (MoodGenre) -> Boolean,
    ): Card? {
        val near = ListenerTaste.adjacentGenres(taste.genres)
        if (near.isEmpty()) return null
        val weighted = genres.filter(free)
            .filter { ListenerTaste.weightOf(it, taste) < 0.2 }
            .map { category ->
                category to ListenerTaste.genresOfCategory(category.title).orEmpty().maxOf { near[it] ?: 0.0 }
            }
            .filter { it.second > 0 }
        if (weighted.isEmpty()) return null
        return categoryCard(Kind.NEXT_DOOR, weightedPick(weighted, random) { it.second }.first)
    }

    private fun newTerritory(
        genres: List<MoodGenre>,
        taste: ListenerTaste.Snapshot,
        random: Random,
        free: (MoodGenre) -> Boolean,
    ): Card? {
        val unplayed = genres.filter(free).filter { ListenerTaste.weightOf(it, taste) == 0.0 }
        return unplayed.randomOrNull(random)?.let { categoryCard(Kind.NEW_TERRITORY, it) }
    }

    private fun categoryCard(kind: Kind, category: MoodGenre) = Card(
        kind = kind,
        title = category.title,
        artworkUrl = category.thumbnailUrl,
        color = category.stripeColor,
        target = Target.Category(category),
    )

    // ---- Artists --------------------------------------------------------------

    /**
     * An artist YouTube lists under "Fans might also like" on one of the
     * listener's top artists' pages — or, half the time, on that artist's page
     * in turn, two steps out — whom the listener has never played.
     */
    private suspend fun fansAlsoCard(taste: ListenerTaste.Snapshot, random: Random): Card? {
        val seeds = taste.artists.filter { it.browseId != null }.take(8)
        val seed = weightedPick(seeds.withIndex().toList(), random) { (seeds.size - it.index).toDouble() }.value
        val first = relatedOf(seed.browseId!!)
        val unheard = { list: List<Pair<String, String>> ->
            list.filter { (name, id) -> normalizedArtistName(name) !in taste.heardArtists && id != seed.browseId }
        }
        val step = unheard(first).randomOrNull(random) ?: return null
        val pick = if (random.nextBoolean()) {
            unheard(relatedOf(step.second)).filter { it.second != step.second }.randomOrNull(random) ?: step
        } else step
        val page = YtMusicRepository.artistLanding(pick.second).getOrNull()
        return Card(
            kind = Kind.FANS_ALSO,
            title = page?.name ?: pick.first,
            subject = seed.name,
            artworkUrl = page?.thumbnailUrl,
            target = Target.Artist(pick.second, page?.name ?: pick.first),
        )
    }

    /** The page's related-artists shelf: the one whose every card is a channel. */
    private suspend fun relatedOf(browseId: String): List<Pair<String, String>> =
        YtMusicRepository.artistLanding(browseId).getOrNull()?.sections
            ?.firstOrNull { shelf -> shelf.items.isNotEmpty() && shelf.items.all { it.browseId?.startsWith("UC") == true } }
            ?.items.orEmpty()
            .filter { it.browseId != browseId }
            .map { it.title to it.browseId!! }

    // ---- The world ------------------------------------------------------------

    /**
     * Countries YouTube publishes a chart for (Explore's own list), and the genres whose listeners tend to find
     * something in each: a listener of afrobeats is more likely to be sent to
     * Nigeria, one of K-pop to Korea. Every country can still come up.
     */
    private val WORLD: Map<String, Set<String>> = mapOf(
        "BR" to setOf("latin", "bossa nova", "funk", "reggaeton"),
        "MX" to setOf("latin", "reggaeton", "pop"),
        "CO" to setOf("reggaeton", "latin", "salsa"),
        "AR" to setOf("trap", "reggaeton", "rock", "latin"),
        "ES" to setOf("latin", "pop", "reggaeton", "flamenco"),
        "US" to setOf("hip hop", "pop", "country", "randb"),
        "GB" to setOf("indie", "grime", "drill", "electronic", "britpop"),
        "FR" to setOf("rap", "hip hop", "electronic", "house"),
        "DE" to setOf("techno", "electronic", "rap", "metal"),
        "IT" to setOf("pop", "rap", "trap"),
        "SE" to setOf("pop", "electronic", "metal"),
        "JP" to setOf("j pop", "j rock", "synthpop"),
        "KR" to setOf("k pop", "randb"),
        "IN" to setOf("bollywood", "punjabi", "desi", "hindi"),
        "NG" to setOf("afrobeats", "afrobeat", "dancehall"),
        "ZA" to setOf("afrobeats", "house", "deep house"),
        "DO" to setOf("latin", "reggaeton", "dancehall"),
        "TR" to setOf("pop", "world"),
        "EG" to setOf("world"),
        "PH" to setOf("pop", "randb"),
        "NL" to setOf("house", "techno", "trance", "edm"),
    )

    private suspend fun worldCard(taste: ListenerTaste.Snapshot, region: String?, random: Random): Card? {
        val own = region?.uppercase()
        val near = taste.genres + ListenerTaste.adjacentGenres(taste.genres).mapValues { it.value * 0.6 }
        val countries = WORLD.filterKeys { it != own }.map { (code, scene) ->
            code to 0.3 + scene.sumOf { near[it] ?: 0.0 }
        }
        val code = weightedPick(countries, random) { it.second }.first
        val shelves = YtMusicRepository.charts(code).getOrNull()?.takeIf { it.isNotEmpty() } ?: return null
        val cover = shelves.firstNotNullOfOrNull { shelf -> shelf.items.firstOrNull { it.videoId != null }?.thumbnailUrl }
        return Card(
            kind = Kind.AROUND_THE_WORLD,
            title = code,
            artworkUrl = cover,
            target = Target.Chart(code, shelves),
        )
    }

    // ---- Artwork --------------------------------------------------------------

    /** A category card borrows the first cover from its playlists, as Explore's grid does. */
    private suspend fun List<Card>.withArtwork(): List<Card> = coroutineScope {
        map { card ->
            async {
                val category = (card.target as? Target.Category)?.category
                if (card.artworkUrl != null || category == null) card
                else card.copy(
                    artworkUrl = YtMusicRepository.moodGenreArtwork(category.browseId, category.params).getOrNull(),
                )
            }
        }.map { it.await() }
    }

    // ---- Helpers --------------------------------------------------------------

    private fun <T> weightedPick(items: List<T>, random: Random, weight: (T) -> Double): T {
        val weights = items.map { weight(it).coerceAtLeast(0.0) }
        val total = weights.sum()
        if (total <= 0.0) return items.random(random)
        var roll = random.nextDouble() * total
        items.forEachIndexed { index, item ->
            roll -= weights[index]
            if (roll <= 0) return item
        }
        return items.last()
    }

    private fun dayKey(now: LocalDateTime): String = LocalDate.from(now).toString()

    // ---- What the listener takes up -------------------------------------------

    /**
     * How often each kind of card was shown and how often opened, kept on this
     * device. A kind's rate is the share of its showings that were opened,
     * smoothed so that a few days say little and nothing is ever ruled out.
     */
    internal object Feedback {
        @Serializable
        data class Stored(val shown: Map<String, Int> = emptyMap(), val opened: Map<String, Int> = emptyMap())

        private val json = Json { ignoreUnknownKeys = true }
        private var file: File? = null
        @Volatile private var state = Stored()

        fun init(dir: File) {
            dir.mkdirs()
            val f = File(dir, "daily_discovery.json")
            file = f
            state = runCatching { json.decodeFromString(Stored.serializer(), f.readText()) }.getOrDefault(Stored())
        }

        fun rates(): Map<Kind, Double> = Kind.entries.associateWith { kind ->
            val shown = state.shown[kind.name] ?: 0
            val opened = state.opened[kind.name] ?: 0
            // A prior of one opening in four showings: a kind starts at 0.25-ish
            // and moves with the listener, never reaching 0.
            (opened + 1.0) / (shown + 4.0) * 2
        }

        @Synchronized
        fun shown(kinds: List<Kind>) {
            val shown = state.shown.toMutableMap()
            kinds.forEach { shown[it.name] = (shown[it.name] ?: 0) + 1 }
            state = state.copy(shown = shown)
            save()
        }

        @Synchronized
        fun tapped(kind: Kind) {
            val opened = state.opened.toMutableMap()
            opened[kind.name] = (opened[kind.name] ?: 0) + 1
            state = state.copy(opened = opened)
            save()
        }

        private fun save() {
            val f = file ?: return
            runCatching { f.writeText(json.encodeToString(Stored.serializer(), state)) }
        }
    }

    /** Where the record of what the listener takes up is kept. */
    fun init(dir: File) = Feedback.init(dir)
}
