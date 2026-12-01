package com.music.bitchord.ui.screens

import java.text.Normalizer

/**
 * The matching behind the Settings search field, kept free of Compose so it
 * can be tested on its own.
 *
 * A query is read the way a person means it rather than as a literal string:
 *  - case, accents and punctuation don't count ("energia" finds "Energía",
 *    "wifi" finds "Wi-Fi");
 *  - filler words drop out ("cómo pongo el tema oscuro" is "tema oscuro");
 *  - each remaining word may stand for a concept ([SettingsConcepts]), so
 *    "batería" finds the performance switches and "auriculares" the DAC rows;
 *  - every word has to land somewhere in a row (its title, keywords, group or
 *    category), in any order.
 *
 * When that strict reading finds nothing the screen asks again, one [level]
 * looser at a time:
 *  - [Level.FUZZY]: every word still has to land, but may be a typo or two
 *    away from what it hits ("ecualisador", "bateira");
 *  - [Level.ANY]: any one word landing is enough.
 */
internal class SettingsQuery(raw: String, val level: Level = Level.STRICT) {
    enum class Level { STRICT, FUZZY, ANY }

    /** Typos are forgiven: anything past [Level.STRICT]. */
    val relaxed: Boolean get() = level != Level.STRICT

    /** The whole query, normalized: still matched as one phrase, as before. */
    val phrase: String = normalizeForSearch(raw).trim()

    /** The words that carry meaning, each with what it can stand for. */
    val terms: List<Term>

    init {
        // A concept named in several words ("pantalla completa", "sin conexion")
        // is one term, taken out before the rest is split into words.
        val (phrases, rest) = SettingsConcepts.extractPhrases(phrase)
        val words = rest.split(' ').filter { it.isNotEmpty() }
        val meaningful = words.filterNot { it in STOP_WORDS }.ifEmpty { if (phrases.isEmpty()) words else emptyList() }
        terms = (phrases + meaningful).distinct().map { Term(it, SettingsConcepts.expand(it, fuzzy = relaxed)) }
    }

    val isEmpty: Boolean get() = phrase.isEmpty()

    class Term(val word: String, val alternatives: List<String>)

    /** Whether a row described by [texts] answers to this query. */
    fun matches(vararg texts: String?): Boolean {
        if (isEmpty) return true
        val haystack = Haystack(texts)
        if (phrase.length >= 3 && haystack.text.contains(phrase)) return true
        return when (level) {
            Level.STRICT -> terms.all { haystack.hits(it, fuzzy = false) }
            Level.FUZZY -> terms.all { haystack.hits(it, fuzzy = true) }
            Level.ANY -> terms.any { haystack.hits(it, fuzzy = true) }
        }
    }

    /**
     * The spans of [text] this query would light up: words it typed, words a
     * concept led to, and — when relaxed — the near misses it forgave.
     */
    fun highlights(text: String): List<IntRange> {
        if (isEmpty || text.isEmpty()) return emptyList()
        val folded = foldChars(text)
        val ranges = mutableListOf<IntRange>()
        fun mark(needle: String) {
            if (needle.length < 2) return
            var from = 0
            while (true) {
                val at = folded.indexOf(needle, from)
                if (at < 0) break
                // Short needles only light up the start of a word: "eq" in
                // "Equalizer", not in the middle of "frequency".
                if (needle.length >= 3 || at == 0 || !folded[at - 1].isLetterOrDigit()) {
                    ranges += at until at + needle.length
                }
                from = at + 1
            }
        }
        if (phrase.length >= 2) mark(phrase)
        terms.forEach { term ->
            mark(term.word)
            term.alternatives.forEach(::mark)
            if (relaxed && term.word.length >= FUZZY_MIN_LENGTH) {
                WORD.findAll(folded).forEach { word ->
                    if (closeEnough(term.word, word.value)) ranges += word.range
                }
            }
        }
        return mergeRanges(ranges)
    }

    private class Haystack(texts: Array<out String?>) {
        val text: String = texts.filterNotNull().joinToString(" | ") { normalizeForSearch(it) }
        val words: List<String> by lazy { WORD.findAll(text).map { it.value }.toList() }

        fun hits(term: Term, fuzzy: Boolean): Boolean {
            if (contains(term.word)) return true
            if (term.alternatives.any(::contains)) return true
            return fuzzy && term.word.length >= FUZZY_MIN_LENGTH && words.any { closeEnough(term.word, it) }
        }

        /** Short needles must start a word, longer ones may sit anywhere. */
        private fun contains(needle: String): Boolean = when {
            needle.isEmpty() -> false
            needle.length >= 3 -> text.contains(needle)
            else -> words.any { it.startsWith(needle) }
        }
    }

    companion object {
        private val WORD = Regex("[\\p{L}\\p{N}]+")

        /** Below this, a typo can't be told from a different word. */
        const val FUZZY_MIN_LENGTH = 4

        /**
         * Words that say how something is asked rather than what: articles,
         * prepositions and the verbs every setting shares, in the languages
         * the app speaks most.
         */
        private val STOP_WORDS = setOf(
            // es
            "el", "la", "los", "las", "un", "una", "unos", "unas", "de", "del", "al", "a", "y", "o", "e",
            "en", "con", "sin", "para", "por", "que", "como", "mi", "mis", "me", "se", "lo", "le", "su",
            "quiero", "puedo", "donde", "esta", "este", "es", "hay", "mas", "muy",
            "activar", "desactivar", "habilitar", "deshabilitar", "encender", "apagar", "poner",
            "cambiar", "configurar", "ajuste", "ajustes", "opcion", "opciones", "pongo", "cambio",
            // en
            "the", "an", "of", "to", "in", "on", "off", "for", "and", "or", "my", "how", "do", "i",
            "is", "it", "can", "where", "change", "enable", "disable", "turn", "set", "setting",
            "settings", "option", "options", "make",
            // pt / fr / it / de, the commonest
            "do", "da", "dos", "das", "um", "uma", "le", "les", "des", "du", "il", "di", "der", "die",
            "das", "und", "mit",
        )

        /**
         * Whether [typed] is a slip of the keyboard away from [word], or from
         * its beginning — the field is searched as it is typed.
         */
        fun closeEnough(typed: String, word: String): Boolean {
            if (typed.length < FUZZY_MIN_LENGTH || word.length < 3) return false
            val budget = if (typed.length >= 7) 2 else 1
            if (kotlin.math.abs(word.length - typed.length) > budget && word.length < typed.length) return false
            // Compare against the stretch of the word a finished typo would cover.
            val target = if (word.length > typed.length + budget) word.substring(0, typed.length) else word
            return editDistance(typed, target, budget) <= budget
        }

        /** Optimal string alignment distance, given up on past [limit]. */
        fun editDistance(a: String, b: String, limit: Int = Int.MAX_VALUE): Int {
            if (a == b) return 0
            if (kotlin.math.abs(a.length - b.length) > limit) return limit + 1
            var prevPrev = IntArray(b.length + 1)
            var prev = IntArray(b.length + 1) { it }
            var current = IntArray(b.length + 1)
            for (i in 1..a.length) {
                current[0] = i
                var rowMin = current[0]
                for (j in 1..b.length) {
                    val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                    var value = minOf(prev[j] + 1, current[j - 1] + 1, prev[j - 1] + cost)
                    if (i > 1 && j > 1 && a[i - 1] == b[j - 2] && a[i - 2] == b[j - 1]) {
                        value = minOf(value, prevPrev[j - 2] + 1)
                    }
                    current[j] = value
                    if (value < rowMin) rowMin = value
                }
                if (rowMin > limit) return limit + 1
                val spare = prevPrev
                prevPrev = prev
                prev = current
                current = spare
            }
            return prev[b.length]
        }

        fun mergeRanges(ranges: List<IntRange>): List<IntRange> {
            if (ranges.isEmpty()) return ranges
            val sorted = ranges.sortedBy { it.first }
            val merged = mutableListOf(sorted.first())
            for (range in sorted.drop(1)) {
                val last = merged.last()
                if (range.first <= last.last + 1) {
                    merged[merged.lastIndex] = last.first..maxOf(last.last, range.last)
                } else {
                    merged += range
                }
            }
            return merged
        }
    }
}

/**
 * Lower case, accents dropped, anything that isn't a letter or digit turned
 * into a space — except inside a word, where "wi-fi" and "last.fm" close up.
 */
internal fun normalizeForSearch(text: String): String {
    val stripped = Normalizer.normalize(text, Normalizer.Form.NFD)
        .replace(COMBINING_MARKS, "")
        .lowercase()
    val out = StringBuilder(stripped.length)
    for ((index, char) in stripped.withIndex()) {
        when {
            char.isLetterOrDigit() -> out.append(char)
            (char == '-' || char == '.' || char == '\'') &&
                index > 0 && index < stripped.lastIndex &&
                stripped[index - 1].isLetterOrDigit() && stripped[index + 1].isLetterOrDigit() -> Unit
            out.isNotEmpty() && out.last() != ' ' -> out.append(' ')
        }
    }
    return out.toString().trimEnd()
}

/**
 * [text] folded one character at a time — lower case, accent dropped — so a
 * position in the result is the same position in [text]. Used to place the
 * highlight; unlike [normalizeForSearch] it keeps punctuation where it was.
 */
internal fun foldChars(text: String): String {
    val out = StringBuilder(text.length)
    for (char in text) {
        val base = Normalizer.normalize(char.toString(), Normalizer.Form.NFD)
            .replace(COMBINING_MARKS, "")
            .lowercase()
        out.append(base.firstOrNull() ?: char)
    }
    return out.toString()
}

private val COMBINING_MARKS = Regex("\\p{Mn}+")
