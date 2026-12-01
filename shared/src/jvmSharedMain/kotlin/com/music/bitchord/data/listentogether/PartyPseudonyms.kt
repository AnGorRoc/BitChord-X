package com.music.bitchord.data.listentogether

import java.net.URI
import java.util.Locale
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * The ids a party server sees for this listener and this device, derived per server.
 *
 * A party join used to send the same values everywhere: a hash of the account and profile ids and
 * the install's own device id. Two servers comparing notes could tell they had the same person, and
 * one that knew an account id could confirm it. Each value is now an HMAC of what it stands for,
 * keyed by a secret that never leaves the device, over that server's canonical address. One server
 * still sees the same ids every time, which is all a rejoin or a ban needs; two servers see
 * unrelated ones.
 *
 * These are pseudonyms, not credentials. Every field is length-framed so the server address and the
 * subject cannot be shifted into one another.
 */
object PartyPseudonyms {
    private const val VERSION = "bitchord/party-pseudonym/v1"

    /** 32 hex characters, the width the party protocol already carries for these ids. */
    fun derive(secret: String, serverBase: String, subject: String): String {
        val message = field(VERSION) + field(canonicalServer(serverBase)) + field(subject)
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(secret.toByteArray(Charsets.UTF_8), "HmacSHA256"))
        return mac.doFinal(message.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
            .take(32)
    }

    private fun field(value: String): String = "${value.length}:$value"

    /** "HTTPS://Parties.Example:443/" and "https://parties.example" are one server. */
    internal fun canonicalServer(raw: String): String {
        val fallback = raw.trim().trimEnd('/').lowercase(Locale.ROOT)
        return runCatching {
            val uri = URI(raw.trim())
            val scheme = uri.scheme?.lowercase(Locale.ROOT) ?: return@runCatching fallback
            val host = uri.host?.lowercase(Locale.ROOT) ?: return@runCatching fallback
            val port = when {
                (scheme == "https" && uri.port == 443) || (scheme == "http" && uri.port == 80) -> -1
                else -> uri.port
            }
            buildString {
                append(scheme).append("://").append(host)
                if (port >= 0) append(':').append(port)
                append(uri.path.orEmpty().trimEnd('/'))
            }
        }.getOrDefault(fallback)
    }
}
