package com.music.bitchord.data.lyrics

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive

/**
 * Per-song synced lyrics offset storage helpers.
 *
 * Offsets are keyed by track `videoId` and clamped to [MIN_OFFSET_MS]..[MAX_OFFSET_MS].
 * Zero offsets are omitted when storing so unadjusted songs take no space.
 */
object LyricsOffsets {
    const val MIN_OFFSET_MS = -5_000
    const val MAX_OFFSET_MS = 5_000

    private val json = Json { ignoreUnknownKeys = true }

    fun offsetFor(offsets: Map<String, Int>, videoId: String?): Int {
        val key = videoId?.takeIf { it.isNotBlank() } ?: return 0
        return (offsets[key] ?: 0).coerceIn(MIN_OFFSET_MS, MAX_OFFSET_MS)
    }

    fun updated(
        offsets: Map<String, Int>,
        videoId: String?,
        offsetMs: Int,
        minMs: Int = MIN_OFFSET_MS,
        maxMs: Int = MAX_OFFSET_MS,
    ): Map<String, Int> {
        val key = videoId?.takeIf { it.isNotBlank() } ?: return offsets
        val clamped = offsetMs.coerceIn(minMs, maxMs)
        return if (clamped == 0) {
            if (key in offsets) offsets - key else offsets
        } else {
            if (offsets[key] == clamped) offsets else offsets + (key to clamped)
        }
    }

    fun decode(raw: String?): Map<String, Int> {
        if (raw.isNullOrBlank()) return emptyMap()
        val obj = runCatching { json.parseToJsonElement(raw) as? JsonObject }.getOrNull()
            ?: return emptyMap()
        if (obj.isEmpty()) return emptyMap()
        val result = LinkedHashMap<String, Int>(obj.size)
        for ((key, element) in obj) {
            if (key.isBlank()) continue
            val value = runCatching { element.jsonPrimitive.intOrNull }.getOrNull() ?: continue
            val clamped = value.coerceIn(MIN_OFFSET_MS, MAX_OFFSET_MS)
            if (clamped != 0) {
                result[key] = clamped
            }
        }
        return result
    }

    fun encode(offsets: Map<String, Int>): String {
        if (offsets.isEmpty()) return ""
        val obj = buildJsonObject {
            for ((key, value) in offsets) {
                if (key.isBlank()) continue
                val clamped = value.coerceIn(MIN_OFFSET_MS, MAX_OFFSET_MS)
                if (clamped != 0) {
                    put(key, JsonPrimitive(clamped))
                }
            }
        }
        return if (obj.isEmpty()) "" else obj.toString()
    }
}
