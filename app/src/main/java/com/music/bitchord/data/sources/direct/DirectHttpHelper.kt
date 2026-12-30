package com.music.bitchord.data.sources.direct

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.longOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.URLEncoder
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

internal data class DirectHttpResult(
    val status: Int,
    val body: String,
    val headers: Map<String, List<String>>,
) {
    fun header(name: String): String? =
        headers.entries.firstOrNull { it.key.equals(name, ignoreCase = true) }?.value?.firstOrNull()
}

internal object DirectHttp {
    val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    val json = Json {
        isLenient = true
        ignoreUnknownKeys = true
        explicitNulls = false
        coerceInputValues = true
    }

    fun get(url: String, headers: Map<String, String> = emptyMap()): DirectHttpResult {
        val builder = Request.Builder().url(url).get()
        headers.forEach { (k, v) -> builder.header(k, v) }
        return execute(builder.build())
    }

    fun post(
        url: String,
        body: ByteArray,
        contentType: String,
        headers: Map<String, String> = emptyMap(),
    ): DirectHttpResult {
        val reqBody = body.toRequestBody(contentType.toMediaType())
        val builder = Request.Builder().url(url).post(reqBody)
        headers.forEach { (k, v) -> builder.header(k, v) }
        return execute(builder.build())
    }

    private fun execute(request: Request): DirectHttpResult {
        client.newCall(request).execute().use { resp ->
            val text = resp.body?.string().orEmpty()
            return DirectHttpResult(
                status = resp.code,
                body = text,
                headers = resp.headers.toMultimap(),
            )
        }
    }

    fun md5Hex(input: String): String {
        val digest = MessageDigest.getInstance("MD5").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun urlEncode(value: String): String =
        URLEncoder.encode(value, "UTF-8").replace("+", "%20")

    fun parseObject(raw: String): JsonObject? =
        runCatching { json.parseToJsonElement(raw) as? JsonObject }.getOrNull()
}

internal fun JsonObject?.str(key: String): String? {
    val el = this?.get(key) ?: return null
    if (el is JsonNull) return null
    return (el as? JsonPrimitive)?.content?.takeIf { it != "null" }
}

internal fun JsonObject?.obj(key: String): JsonObject? = this?.get(key) as? JsonObject

internal fun JsonObject?.arr(key: String): JsonArray? = this?.get(key) as? JsonArray

internal fun JsonObject?.longVal(key: String): Long? = (this?.get(key) as? JsonPrimitive)?.longOrNull

internal fun JsonObject?.doubleVal(key: String): Double? = (this?.get(key) as? JsonPrimitive)?.doubleOrNull

internal fun JsonObject?.boolVal(key: String): Boolean? {
    val el = this?.get(key) as? JsonPrimitive ?: return null
    if (el.content.equals("null", ignoreCase = true)) return null
    return el.booleanOrNull ?: when (el.content.trim()) {
        "1" -> true
        "0" -> false
        else -> null
    }
}

internal fun JsonElement?.asObj(): JsonObject? = this as? JsonObject
