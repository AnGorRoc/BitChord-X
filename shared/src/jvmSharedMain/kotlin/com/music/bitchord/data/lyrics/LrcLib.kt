package com.music.bitchord.data.lyrics

import com.music.bitchord.data.Http
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request
import java.io.IOException
import kotlin.math.abs
import kotlin.random.Random

/**
 * Lyrics from LRCLIB — a free, key-less, community lyrics database.
 *
 * Two calls: an exact `get` keyed on artist + title + duration, and a fuzzy
 * `search` when that misses (YouTube Music titles carry "(From ...)" and
 * "| Official Video" noise that the exact endpoint won't match). Results are
 * line-synced `[mm:ss.xx]` LRC — LRCLIB has no word-level timing, so
 * highlighting is per line.
 */
object LrcLib {

    private const val BASE = "https://lrclib.net/api"

    /**
     * The app's version, for the User-Agent; each app sets it at start.
     *
     * LRCLIB gives every client name one shared allowance on top of each IP's
     * own (`"scope": "family"` on a 429). The upstream "BitChord" name, used
     * by every install of every build of it, runs that allowance dry and gets
     * a 429 on nearly every request; this fork goes by its own name, with a
     * version and a link, as LRCLIB asks.
     */
    @Volatile
    var clientVersion: String = "dev"

    private val agent get() = "BitChord-X $clientVersion (https://github.com/AnGorRoc/BitChord-X)"

    /** LRCLIB turned the request away (rate limit, overload) or was not reached: not the same as "no lyrics". */
    class Unavailable(message: String) : IOException(message)

    private val json = Json { ignoreUnknownKeys = true }

    /** Synced lyrics for a track, or null when nothing usable is published. */
    suspend fun lyrics(title: String, artist: String, durationMs: Long): List<LyricLine>? =
        withContext(Dispatchers.IO) {
            val cleanTitle = title.clean()
            val cleanArtist = artist.clean()
            val seconds = (durationMs / 1000).toInt()

            val exact = runCatching { exactMatch(cleanTitle, cleanArtist, seconds) }.getOrNull()
            val synced = exact ?: runCatching { bestSearchHit(cleanTitle, cleanArtist, seconds) }
                .getOrNull()
            synced?.let(::parseLrc)?.takeIf { it.isNotEmpty() }
        }

    /**
     * The words of a song's lyrics, unsynced, line breaks kept: what a typed
     * line is matched against. Null when LRCLIB has none; a failure when it
     * could not be asked, so that is not taken for "none".
     */
    suspend fun plainLyrics(title: String, artist: String): Result<String?> = withContext(Dispatchers.IO) {
        runCatching {
            // The whole credit first; LRCLIB files a collaboration under any
            // spelling of it, so the lead artist alone when that finds nothing.
            val lead = artist.split(LEAD_ARTIST_END).first().trim()
            listOf(artist, lead).distinct().firstNotNullOfOrNull { credit -> plainSearchHit(title, credit) }
        }
    }

    private fun plainSearchHit(title: String, artist: String): String? =
        run {
            val url = "$BASE/search".toHttpUrl().newBuilder()
                .addQueryParameter("track_name", title.clean())
                .addQueryParameter("artist_name", artist.clean())
                .build()
            val hits = get(url.toString())?.let { json.parseToJsonElement(it) as? JsonArray }
                ?: return@run null
            hits.asSequence().mapNotNull { it as? JsonObject }.firstNotNullOfOrNull { hit ->
                hit["plainLyrics"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
                    ?: hit["syncedLyrics"]?.jsonPrimitive?.contentOrNull
                        ?.lines()?.joinToString("\n") { it.replace(LINE_STAMP, "").trim() }
                        ?.takeIf { it.isNotBlank() }
            }
        }

    private val LINE_STAMP = Regex("""^\[[^\]]*]""")
    private val LEAD_ARTIST_END = Regex("""\s*(?:,|&|•|\bfeat\.?|\bft\.?|\bx\b)\s*""", RegexOption.IGNORE_CASE)

    private fun exactMatch(title: String, artist: String, seconds: Int): String? {
        val url = "$BASE/get".toHttpUrl().newBuilder()
            .addQueryParameter("track_name", title)
            .addQueryParameter("artist_name", artist)
            .addQueryParameter("duration", seconds.toString())
            .build()
        val body = get(url.toString()) ?: return null
        return (json.parseToJsonElement(body) as? JsonObject)
            ?.get("syncedLyrics")?.jsonPrimitive?.contentOrNull
    }

    /**
     * Fuzzy fallback. Prefers whichever hit is closest in length to what we're
     * actually playing — same song, different edit, would drift otherwise.
     */
    private fun bestSearchHit(title: String, artist: String, seconds: Int): String? {
        val url = "$BASE/search".toHttpUrl().newBuilder()
            .addQueryParameter("track_name", title)
            .addQueryParameter("artist_name", artist)
            .build()
        val body = get(url.toString()) ?: return null
        val hits = json.parseToJsonElement(body) as? JsonArray ?: return null
        return hits.mapNotNull { it as? JsonObject }
            .filter { it["syncedLyrics"]?.jsonPrimitive?.contentOrNull?.isNotBlank() == true }
            .minByOrNull {
                val d = it["duration"]?.jsonPrimitive?.doubleOrNull ?: 0.0
                abs(d - seconds)
            }
            ?.get("syncedLyrics")?.jsonPrimitive?.contentOrNull
    }

    /**
     * The body, or null for a miss (404 and the like). A 429 or 503 is waited
     * out once, as long as its `Retry-After` says (capped, with the jitter
     * LRCLIB asks for); a second one is [Unavailable].
     */
    private fun get(url: String): String? {
        repeat(2) { attempt ->
            val request = Request.Builder().url(url).header("User-Agent", agent).build()
            val waitSeconds = Http.client.newCall(request).execute().use { response ->
                if (response.isSuccessful) return response.body.string()
                if (response.code != 429 && response.code != 503) return null
                response.header("Retry-After")?.toLongOrNull()?.coerceIn(1L, MAX_RETRY_WAIT_S) ?: 1L
            }
            if (attempt == 0) Thread.sleep((waitSeconds * 1000 * (1.0 + Random.nextDouble(0.3))).toLong())
        }
        throw Unavailable("LRCLIB is turning requests away")
    }

    private const val MAX_RETRY_WAIT_S = 3L

    /**
     * `[mm:ss.xx] words`. Metadata tags carry no timestamp and fall out on
     * their own. A stamp with no words marks an instrumental break; those are
     * kept, but only where the silence is long enough to be worth showing —
     * otherwise the line would blink out between two sung phrases. A stamp
     * with nothing after it closes the final line, so it always survives.
     */
    fun parseLrc(lrc: String): List<LyricLine> {
        // `[bg:…]` rows carry no line stamp of their own; each rides on the
        // stamped row above it, see [lrcRows].
        val all = lrcRows(lrc) { STAMP.containsMatchIn(it) }.asSequence().flatMap { row ->
            val line = row.line
            // `[00:12.00][00:45.00]Chorus` is one line sung at each stamp: the
            // compressed form many LRC files use for a repeated chorus.
            // Some writers put a space between the stamps; only words end the run.
            val stamps = generateSequence(STAMP.find(line)) { previous ->
                STAMP.find(line, previous.range.last + 1)?.takeIf {
                    line.substring(previous.range.last + 1, it.range.first).isBlank()
                }
            }.toList()
            if (stamps.isEmpty()) return@flatMap emptySequence()
            val body = line.substring(stamps.last().range.last + 1)
            // Detect the RTL marker that was written by [toEnhancedLrc].
            val (text, alignment) = stripAlignmentMarker(body)
            val sung = stamps.map { match ->
                val (minutes, seconds, fraction) = match.destructured
                // Two digits mean centiseconds, three mean milliseconds.
                val fractionMs = when (fraction.length) {
                    2 -> fraction.toLong() * 10
                    3 -> fraction.toLong()
                    else -> 0L
                }
                LyricLine(
                    timeMs = minutes.toLong() * 60_000 + seconds.toLong() * 1_000 + fractionMs,
                    // Stripped rather than rebuilt from the runs below: the spacing
                    // and punctuation between two words belong to the line, and
                    // re-joining the words with single spaces would quietly rewrite
                    // a line that never had them.
                    text = text.replace(WORD_STAMP, "").trim(),
                    words = parseWordRuns(text),
                    alignment = alignment,
                )
            }
            if (row.backgrounds.isEmpty()) return@flatMap sung.asSequence()
            val backed = sung.map { it.withBackgroundRows(row.backgrounds) }
            // A timed backing vocal belongs to one singing of a repeated line,
            // the last one to start before it; untimed, it goes under each.
            val backing = backed.first().background
            val owner = if (backing?.isWordSynced == true) {
                backed.indexOfLast { it.timeMs <= backing.timeMs }.coerceAtLeast(0)
            } else {
                -1
            }
            backed.mapIndexed { index, lyric ->
                if (owner < 0 || index == owner) lyric else sung[index]
            }.asSequence()
        }.sortedBy { it.timeMs }.toList()

        val kept = all.filterIndexed { index, line ->
            if (!line.isGap) return@filterIndexed true
            // A trailing stamp closes off the last line — that's the outro.
            val next = all.getOrNull(index + 1) ?: return@filterIndexed true
            next.timeMs - line.timeMs >= MIN_GAP_MS
        }

        // Nothing stands for the intro — LRC files start at the first sung
        // word — so give the run-up its own break when it's long enough.
        val first = kept.firstOrNull() ?: return kept
        return if (!first.isGap && first.timeMs >= MIN_GAP_MS) {
            listOf(LyricLine(0L, "")) + kept
        } else {
            kept
        }
    }

    /**
     * Strip the alignment marker written by [toEnhancedLrc] and return the
     * clean body along with the recovered alignment.
     *
     * The marker is `<R>` — a word-stamp-looking token that never appears in
     * genuine A2 output (word stamps use `<mm:ss.xx>`, not bare `<R>`). It sits
     * at the very start of the body, before the first real stamp.
     */
    private fun stripAlignmentMarker(body: String): Pair<String, LyricAlignment> {
        if (body.startsWith(ALIGNMENT_MARKER)) {
            return body.substringAfter(ALIGNMENT_MARKER) to LyricAlignment.End
        }
        return body to LyricAlignment.Start
    }

    private const val ALIGNMENT_MARKER = "<R>"

    /**
     * YouTube Music titles are noisy — "(From "Raees")", "| Official Video",
     * "(Lyrical)" — and LRCLIB matches on the plain song name.
     */
    private fun String.clean(): String = this
        .replace(NOISE, " ")
        .substringBefore(" | ")
        .replace(Regex("\\s+"), " ")
        .trim()
        .ifBlank { this }

    /**
     * The `<mm:ss.xx>` runs of an "enhanced" A2 line, as words.
     *
     * Each run ends where the next one starts, which is why a line written by
     * [toEnhancedLrc] closes with a bare stamp: that last one names no word, it
     * just states where the previous one stopped. A run with no text is
     * therefore a terminator rather than a word, here and in the files other
     * A2 writers produce.
     *
     * Empty for a plain line, which is what keeps [LyricLine.isWordSynced]
     * honest — a line-synced source stays line-synced through this.
     */
    private fun parseWordRuns(body: String): List<LyricWord> {
        val marks = WORD_STAMP.findAll(body).toList()
        if (marks.isEmpty()) return emptyList()
        val runs = marks.mapIndexed { index, mark ->
            val until = marks.getOrNull(index + 1)?.range?.first ?: body.length
            msOf(mark) to body.substring(mark.range.last + 1, until)
        }
        // The next run's stamp is this one's end — including when that run is
        // the closing terminator, which is the only thing that gives the last
        // word of a line an end at all. A run with no space after it is one
        // syllable of a word that carries on, which is how [toEnhancedLrc]
        // writes a word whose syllables were timed apart.
        return wordsFromRuns(
            runs.mapIndexed { index, (startMs, text) ->
                TimedRun(startMs, runs.getOrNull(index + 1)?.first ?: startMs, EnhancedLrc.decodeEntities(text))
            }.withoutClosingStamps(),
        )
    }

    /**
     * The body of a `[bg:…]` row as the backing line it is: its own words and
     * stamps where it has them, else its text at [leadMs], the stamp of the
     * line it answers. Null when it carries no words.
     */
    internal fun backgroundLine(body: String, leadMs: Long): LyricLine? {
        val text = EnhancedLrc.decodeEntities(body.replace(WORD_STAMP, "")).trim()
        if (text.isEmpty()) return null
        val words = parseWordRuns(body)
        return LyricLine(timeMs = words.firstOrNull()?.startMs ?: leadMs, text = text, words = words)
    }

    private fun msOf(mark: MatchResult): Long {
        val (minutes, seconds, fraction) = mark.destructured
        val fractionMs = when (fraction.length) {
            2 -> fraction.toLong() * 10
            3 -> fraction.toLong()
            else -> 0L
        }
        return minutes.toLong() * 60_000 + seconds.toLong() * 1_000 + fractionMs
    }

    private val STAMP = Regex("""\[(\d{1,2}):(\d{2})[.:](\d{2,3})]""")
    private val WORD_STAMP = Regex("""<(\d{1,3}):(\d{2})[.:](\d{2,3})>""")
    private val NOISE = Regex(
        """\((?:from|feat\.?|official|lyrical|video|audio|remix)[^)]*\)|\[[^]]*]|""" +
            """\b(?:official (?:video|audio|music video)|lyrical|full song|4k video)\b""",
        RegexOption.IGNORE_CASE,
    )
}
