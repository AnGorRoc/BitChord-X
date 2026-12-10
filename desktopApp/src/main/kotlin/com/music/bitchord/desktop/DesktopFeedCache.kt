package com.music.bitchord.desktop

import com.music.bitchord.data.innertube.Innertube
import com.music.bitchord.data.model.HomeShelf
import com.music.bitchord.data.model.MoodGenre
import com.music.bitchord.data.model.MoodGenreSection
import com.music.bitchord.data.model.ShelfItem
import com.music.bitchord.data.model.ShelfLayout
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray

/**
 * What Home, Explore, the charts and the new releases showed last time, kept on disk so the next
 * launch draws them at once and asks again behind them — the phone's `FeedCache`, which lives in the
 * Android module and keeps its pages in SharedPreferences, so it cannot be used from here.
 *
 * One small file per page under `~/.cache/bitchord/feed`, written whole and moved into place so a
 * crash mid-write never leaves half a page. Home is kept per listener and per language, because
 * YouTube names its shelves in the language it is asked in and an account's Home is its own; one
 * older than [MAX_AGE_MS] is treated as absent. Reads are blocking: call them off the main thread.
 */
internal object DesktopFeedCache {

    /** A kept Home: what it showed, the token for more of it, and when it was read. */
    data class Home(val shelves: List<HomeShelf>, val continuation: String?, val savedAtMs: Long)

    /** Bumped whenever what is written changes shape; a file from another version is ignored. */
    const val SCHEMA = 1

    /** A feed older than this is not shown: stale-while-revalidate is for one a little behind. */
    const val MAX_AGE_MS = 7L * 24 * 60 * 60 * 1000

    /** Shelves kept per page: the first screens are what a launch needs, not every page scrolled to. */
    const val MAX_SHELVES = 40

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val writer = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))

    /** Replaceable so a test can keep its files out of the real cache. */
    internal var directory: Path? = null

    internal var clock: () -> Long = System::currentTimeMillis

    private fun dir(): Path =
        (directory ?: DesktopMediaCache.directory.resolveSibling("feed")).also {
            runCatching { Files.createDirectories(it) }
        }

    private fun language(): String = runCatching { Innertube.currentLanguage }.getOrDefault("en")

    private fun fileFor(kind: String, key: String): Path =
        dir().resolve("${kind}_${key.replace(Regex("[^A-Za-z0-9_-]"), "_")}_${language()}.json")

    // ---- Home ---------------------------------------------------------------------------------

    fun home(identity: String): Home? = read(fileFor("home", identity)) { obj ->
        Home(
            shelves = shelvesFrom(obj),
            continuation = obj["continuation"]?.jsonPrimitive?.contentOrNull,
            savedAtMs = obj["savedAt"]?.jsonPrimitive?.longOrNull ?: 0L,
        ).takeIf { it.shelves.isNotEmpty() && clock() - it.savedAtMs <= MAX_AGE_MS }
    }

    fun saveHome(identity: String, shelves: List<HomeShelf>, continuation: String?) {
        val kept = shelves.take(MAX_SHELVES)
        if (kept.isEmpty()) return
        write(fileFor("home", identity)) {
            continuation?.let { put("continuation", it) }
            putJsonArray("shelves") { kept.forEach { add(it.toJson()) } }
        }
    }

    // ---- Charts and new releases --------------------------------------------------------------

    fun shelves(name: String): List<HomeShelf>? = read(fileFor("shelves", name)) { obj ->
        shelvesFrom(obj).takeIf { it.isNotEmpty() && clock() - (obj["savedAt"]?.jsonPrimitive?.longOrNull ?: 0L) <= MAX_AGE_MS }
    }

    fun saveShelves(name: String, shelves: List<HomeShelf>) {
        val kept = shelves.take(MAX_SHELVES)
        if (kept.isEmpty()) return
        write(fileFor("shelves", name)) { putJsonArray("shelves") { kept.forEach { add(it.toJson()) } } }
    }

    // ---- Explore ------------------------------------------------------------------------------

    fun explore(): List<MoodGenreSection>? = read(fileFor("explore", "sections")) { obj ->
        obj["sections"]?.jsonArray?.mapNotNull { el ->
            el.takeIf { it !is JsonNull }?.let { runCatching { sectionFrom(it.jsonObject) }.getOrNull() }
        }?.takeIf { it.isNotEmpty() }
    }

    fun saveExplore(sections: List<MoodGenreSection>) {
        if (sections.isEmpty()) return
        write(fileFor("explore", "sections")) {
            putJsonArray("sections") { sections.forEach { add(it.toJson()) } }
        }
    }

    // ---- Files --------------------------------------------------------------------------------

    private fun <T> read(file: Path, parse: (JsonObject) -> T?): T? = runCatching {
        if (!Files.isRegularFile(file)) return null
        val obj = json.parseToJsonElement(Files.readString(file)).jsonObject
        if (obj["schema"]?.jsonPrimitive?.int != SCHEMA) return null
        parse(obj)
    }.getOrNull()

    private fun write(file: Path, body: kotlinx.serialization.json.JsonObjectBuilder.() -> Unit) {
        val savedAt = clock()
        writer.launch {
            runCatching {
                val text = buildJsonObject {
                    put("schema", SCHEMA)
                    put("savedAt", savedAt)
                    body()
                }.toString()
                val tmp = file.resolveSibling(file.fileName.toString() + ".tmp")
                Files.writeString(tmp, text)
                Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING)
            }
        }
    }

    /** Blocks until every write queued so far is on disk; for tests. */
    internal fun awaitWrites() {
        kotlinx.coroutines.runBlocking { writer.launch { }.join() }
    }

    // ---- Shapes -------------------------------------------------------------------------------

    private fun shelvesFrom(obj: JsonObject): List<HomeShelf> =
        obj["shelves"]?.jsonArray?.mapNotNull { el ->
            el.takeIf { it !is JsonNull }?.let { runCatching { shelfFrom(it.jsonObject) }.getOrNull() }
        }.orEmpty()

    private fun ShelfItem.toJson(): JsonObject = buildJsonObject {
        put("title", title)
        put("subtitle", subtitle)
        thumbnailUrl?.let { put("thumbnailUrl", it) }
        videoId?.let { put("videoId", it) }
        browseId?.let { put("browseId", it) }
        put("isVideo", isVideo)
    }

    private fun itemFrom(obj: JsonObject) = ShelfItem(
        title = obj["title"]?.jsonPrimitive?.contentOrNull.orEmpty(),
        subtitle = obj["subtitle"]?.jsonPrimitive?.contentOrNull.orEmpty(),
        thumbnailUrl = obj["thumbnailUrl"]?.jsonPrimitive?.contentOrNull,
        videoId = obj["videoId"]?.jsonPrimitive?.contentOrNull,
        browseId = obj["browseId"]?.jsonPrimitive?.contentOrNull,
        isVideo = obj["isVideo"]?.jsonPrimitive?.booleanOrNull ?: false,
    )

    private fun HomeShelf.toJson(): JsonObject = buildJsonObject {
        put("title", title)
        put("subtitle", subtitle)
        moreBrowseId?.let { put("moreBrowseId", it) }
        moreParams?.let { put("moreParams", it) }
        put("layout", layout.name)
        if (tail) put("tail", true)
        put("items", buildJsonArray { items.forEach { add(it.toJson()) } })
    }

    private fun shelfFrom(obj: JsonObject) = HomeShelf(
        title = obj["title"]?.jsonPrimitive?.contentOrNull.orEmpty(),
        subtitle = obj["subtitle"]?.jsonPrimitive?.contentOrNull.orEmpty(),
        moreBrowseId = obj["moreBrowseId"]?.jsonPrimitive?.contentOrNull,
        moreParams = obj["moreParams"]?.jsonPrimitive?.contentOrNull,
        layout = runCatching { ShelfLayout.valueOf(obj["layout"]?.jsonPrimitive?.contentOrNull.orEmpty()) }
            .getOrDefault(ShelfLayout.CARDS),
        tail = obj["tail"]?.jsonPrimitive?.booleanOrNull ?: false,
        items = obj["items"]?.jsonArray?.mapNotNull { el ->
            el.takeIf { it !is JsonNull }?.let { runCatching { itemFrom(it.jsonObject) }.getOrNull() }
        }.orEmpty(),
    )

    private fun MoodGenreSection.toJson(): JsonObject = buildJsonObject {
        put("title", title)
        put(
            "items",
            buildJsonArray {
                items.forEach { genre ->
                    add(
                        buildJsonObject {
                            put("title", genre.title)
                            put("browseId", genre.browseId)
                            genre.params?.let { put("params", it) }
                            genre.thumbnailUrl?.let { put("thumbnailUrl", it) }
                            genre.stripeColor?.let { put("stripeColor", it) }
                        },
                    )
                }
            },
        )
    }

    private fun sectionFrom(obj: JsonObject) = MoodGenreSection(
        title = obj["title"]?.jsonPrimitive?.contentOrNull.orEmpty(),
        items = obj["items"]?.jsonArray?.mapNotNull { el ->
            el.takeIf { it !is JsonNull }?.let {
                runCatching {
                    val g = it.jsonObject
                    MoodGenre(
                        title = g["title"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                        browseId = g["browseId"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                        params = g["params"]?.jsonPrimitive?.contentOrNull,
                        thumbnailUrl = g["thumbnailUrl"]?.jsonPrimitive?.contentOrNull,
                        stripeColor = g["stripeColor"]?.jsonPrimitive?.longOrNull,
                    )
                }.getOrNull()
            }
        }.orEmpty(),
    )
}
