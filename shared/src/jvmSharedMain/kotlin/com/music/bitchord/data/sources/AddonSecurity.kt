package com.music.bitchord.data.sources

import okhttp3.Interceptor
import okhttp3.Response
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.net.Proxy
import java.net.URI
import java.util.Locale

/**
 * Security guards for untrusted addon servers, module indexes, manifests and media URLs.
 *
 * Enforces:
 *  - Scheme restriction (`http` and `https` only; never `file`, `smb`, `content`, `jar`, `data`).
 *  - Anti-SSRF protection blocking loopback, link-local, RFC 1918 private LAN, CGNAT, multicast
 *    and internal hostnames unless the URL shares the exact user-configured origin of the addon.
 *  - Redirect validation so a public addon URL cannot redirect (`301`/`302`/`307`/`308`) into
 *    the user's local network or localhost.
 *  - CRLF and forbidden header sanitization before headers reach OkHttp, Java HttpClient or FFmpeg.
 *  - Bounded payload reads so an adversarial server cannot trigger an `OutOfMemoryError`.
 */
object AddonSecurity {

    /** Maximum size for JSON responses (manifests, search results, stream descriptors, playlists). */
    const val MAX_JSON_BYTES = 8 * 1024 * 1024

    /** Maximum size for downloaded JavaScript module source files. */
    const val MAX_SCRIPT_BYTES = 4 * 1024 * 1024

    /** Maximum size for cover artwork images fetched from an addon or external source. */
    const val MAX_ARTWORK_BYTES = 20 * 1024 * 1024

    /** Maximum number of media segments allowed in an HLS or DASH manifest download. */
    const val MAX_MANIFEST_SEGMENTS = 4_000

    private val ALLOWED_SCHEMES = setOf("http", "https")

    private val INTERNAL_HOST_SUFFIXES = listOf(
        ".localhost",
        ".local",
        ".internal",
        ".home.arpa",
        ".lan",
        ".intranet",
        ".localdomain",
    )

    private val INTERNAL_HOSTS = setOf(
        "localhost",
        "broadcasthost",
        "ip6-localhost",
        "ip6-loopback",
        "0.0.0.0",
    )

    private val FORBIDDEN_HEADERS = setOf(
        "host",
        "connection",
        "transfer-encoding",
        "content-length",
        "upgrade",
        "proxy-authorization",
        "te",
        "trailer",
    )

    private val IPV4_DECIMAL_OCTET = Regex("""^(?:0|[1-9]\d{0,2})$""")
    private val NUMERIC_OR_HEX_LABEL = Regex("""^(?:0x[0-9a-fA-F]+|\d+)$""")

    private data class Origin(val scheme: String, val host: String, val port: Int)

    private fun parseOrigin(rawUrl: String?): Origin? {
        if (rawUrl.isNullOrBlank()) return null
        val uri = runCatching { URI(rawUrl.trim()) }.getOrNull() ?: return null
        val scheme = uri.scheme?.lowercase(Locale.ROOT)?.takeIf { it in ALLOWED_SCHEMES } ?: return null
        val host = normalizeHost(uri.host ?: return null).takeIf { it.isNotBlank() } ?: return null
        val port = if (uri.port > 0) uri.port else defaultPort(scheme)
        return Origin(scheme, host, port)
    }

    private fun defaultPort(scheme: String): Int = if (scheme == "https") 443 else 80

    private fun normalizeHost(host: String): String =
        host.trim().trimEnd('.').lowercase(Locale.ROOT)

    /**
     * Whether [url] is a safe HTTP(S) address to open on behalf of an addon or module.
     *
     * If [allowedBaseUrl] is supplied and [url] shares its exact `(scheme, host, port)` origin,
     * the address is permitted so a user's intentionally self-hosted local addon (or a unit test
     * server on `127.0.0.1`) can serve its own endpoints and streams without being able to pivot
     * to any other port or device on the local network.
     */
    fun isSafeExternalUrl(
        url: String,
        allowedBaseUrl: String? = null,
        resolveDns: Boolean = false,
    ): Boolean {
        val trimmed = url.trim()
        if (trimmed.isEmpty()) return false
        val uri = runCatching { URI(trimmed) }.getOrNull() ?: return false
        val scheme = uri.scheme?.lowercase(Locale.ROOT) ?: return false
        if (scheme !in ALLOWED_SCHEMES) return false
        if (!uri.rawUserInfo.isNullOrEmpty()) return false

        val rawHost = uri.host?.takeIf { it.isNotBlank() } ?: return false
        val host = normalizeHost(rawHost)

        // Reject doubled-origin concatenation bugs (e.g. https://cdn/path/https://cdn/file).
        val schemeEnd = trimmed.indexOf("://")
        if (schemeEnd >= 0) {
            val originEnd = trimmed.indexOf('/', schemeEnd + 3)
            if (originEnd >= 0 && trimmed.indexOf(trimmed.substring(0, originEnd), originEnd) >= 0) {
                return false
            }
        }

        val port = if (uri.port > 0) uri.port else defaultPort(scheme)
        val targetOrigin = Origin(scheme, host, port)
        val allowedOrigin = parseOrigin(allowedBaseUrl)
        if (allowedOrigin != null && targetOrigin == allowedOrigin) {
            return true
        }

        if (isInternalOrPrivateHost(host)) return false

        if (resolveDns) {
            val addresses = runCatching { InetAddress.getAllByName(rawHost) }.getOrNull()
                ?: return false
            if (addresses.isEmpty() || addresses.any(::isPrivateOrReservedInetAddress)) {
                return false
            }
        }
        return true
    }

    /** Throws [IOException] when [url] is not permitted by [isSafeExternalUrl]. */
    fun requireSafeExternalUrl(
        url: String,
        allowedBaseUrl: String? = null,
        resolveDns: Boolean = false,
    ) {
        if (!isSafeExternalUrl(url, allowedBaseUrl, resolveDns)) {
            throw IOException("Blocked unsafe or private network address")
        }
    }

    /**
     * Returns [artworkUrl] only when it is a safe `http(s)` URL (never `file:`, `smb:`, `jar:`,
     * `embedded:`, or a cross-origin private LAN address).
     */
    fun sanitizeArtworkUrl(artworkUrl: String?, allowedBaseUrl: String? = null): String? {
        val candidate = artworkUrl?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return candidate.takeIf { isSafeExternalUrl(it, allowedBaseUrl, resolveDns = false) }
    }

    /**
     * Checks whether [host] is syntactically a loopback, private, link-local, or internal address.
     */
    fun isInternalOrPrivateHost(rawHost: String): Boolean {
        val host = normalizeHost(rawHost)
        if (host.isEmpty()) return true
        if (host in INTERNAL_HOSTS) return true
        if (INTERNAL_HOST_SUFFIXES.any { host.endsWith(it) }) return true

        // IPv6 literal in brackets: [::1], [fe80::1], [::ffff:127.0.0.1]
        if (host.startsWith("[") && host.endsWith("]")) {
            val inner = host.substring(1, host.length - 1).substringBefore('%')
            val addr = parseIpv6Literal(inner) ?: return true
            return isPrivateOrReservedInetAddress(addr)
        }
        if (':' in host) {
            val addr = parseIpv6Literal(host.substringBefore('%')) ?: return true
            return isPrivateOrReservedInetAddress(addr)
        }

        // Check for numeric/hex/octal IPv4 encodings (e.g. 127.0.0.1, 0x7f000001, 2130706433, 0177.0.0.1).
        val labels = host.split('.')
        if (labels.all { NUMERIC_OR_HEX_LABEL.matches(it) }) {
            val ipv4 = parseStrictIpv4(labels) ?: return true
            return isPrivateOrReservedIpv4(ipv4)
        }

        return false
    }

    private fun parseStrictIpv4(labels: List<String>): ByteArray? {
        if (labels.size != 4) return null
        val bytes = ByteArray(4)
        for (i in 0..3) {
            val part = labels[i]
            if (!IPV4_DECIMAL_OCTET.matches(part)) return null
            val value = part.toIntOrNull() ?: return null
            if (value !in 0..255) return null
            bytes[i] = value.toByte()
        }
        return bytes
    }

    private fun parseIpv6Literal(literal: String): InetAddress? = runCatching {
        InetAddress.getByName("[$literal]")
    }.getOrNull()

    fun isPrivateOrReservedInetAddress(address: InetAddress): Boolean {
        if (
            address.isAnyLocalAddress ||
            address.isLoopbackAddress ||
            address.isLinkLocalAddress ||
            address.isSiteLocalAddress ||
            address.isMulticastAddress
        ) {
            return true
        }
        return when (address) {
            is Inet4Address -> isPrivateOrReservedIpv4(address.address)
            is Inet6Address -> isPrivateOrReservedIpv6(address.address)
            else -> true
        }
    }

    fun isPrivateOrReservedIpv4(bytes: ByteArray): Boolean {
        if (bytes.size != 4) return true
        val b0 = bytes[0].toInt() and 0xFF
        val b1 = bytes[1].toInt() and 0xFF
        val b2 = bytes[2].toInt() and 0xFF

        return when {
            b0 == 0 -> true // 0.0.0.0/8
            b0 == 10 -> true // 10.0.0.0/8 (RFC 1918)
            b0 == 100 && (b1 in 64..127) -> true // 100.64.0.0/10 (CGNAT RFC 6598)
            b0 == 127 -> true // 127.0.0.0/8 (Loopback)
            b0 == 169 && b1 == 254 -> true // 169.254.0.0/16 (Link-local / Cloud Metadata)
            b0 == 172 && (b1 in 16..31) -> true // 172.16.0.0/12 (RFC 1918)
            b0 == 192 && b1 == 0 && (b2 == 0 || b2 == 2) -> true // 192.0.0.0/24, 192.0.2.0/24
            b0 == 192 && b1 == 168 -> true // 192.168.0.0/16 (RFC 1918)
            b0 == 198 && (b1 in 18..19) -> true // 198.18.0.0/15 (Benchmarking)
            b0 == 198 && b1 == 51 && b2 == 100 -> true // 198.51.100.0/24 (TEST-NET-2)
            b0 == 203 && b1 == 0 && b2 == 113 -> true // 203.0.113.0/24 (TEST-NET-3)
            b0 >= 224 -> true // 224.0.0.0/4 (Multicast) & 240.0.0.0/4 (Reserved / Broadcast)
            else -> false
        }
    }

    private fun isPrivateOrReservedIpv6(bytes: ByteArray): Boolean {
        if (bytes.size != 16) return true
        val b0 = bytes[0].toInt() and 0xFF
        val b1 = bytes[1].toInt() and 0xFF

        // Unspecified (::) or Loopback (::1)
        if ((0 until 15).all { bytes[it].toInt() == 0 }) {
            val last = bytes[15].toInt() and 0xFF
            if (last == 0 || last == 1) return true
        }
        // Unique Local IPv6 (fc00::/7)
        if ((b0 and 0xFE) == 0xFC) return true
        // Link-Local (fe80::/10) or Site-Local (fec0::/10)
        if (b0 == 0xFE && ((b1 and 0xC0) == 0x80 || (b1 and 0xC0) == 0xC0)) return true
        // Multicast (ff00::/8)
        if (b0 == 0xFF) return true

        // IPv4-mapped (::ffff:0:0/96) or IPv4-compatible (::/96)
        val first10Zero = (0 until 10).all { bytes[it].toInt() == 0 }
        if (first10Zero) {
            val isMapped = (bytes[10].toInt() and 0xFF) == 0xFF && (bytes[11].toInt() and 0xFF) == 0xFF
            val isCompat = bytes[10].toInt() == 0 && bytes[11].toInt() == 0
            if (isMapped || isCompat) {
                return isPrivateOrReservedIpv4(bytes.copyOfRange(12, 16))
            }
        }
        // NAT64 well-known prefix (64:ff9b::/96)
        if (
            b0 == 0x00 && b1 == 0x64 &&
            (bytes[2].toInt() and 0xFF) == 0xFF && (bytes[3].toInt() and 0xFF) == 0x9B
        ) {
            return isPrivateOrReservedIpv4(bytes.copyOfRange(12, 16))
        }
        // 6to4 (2002::/16) embeds IPv4 in bytes 2..5
        if (b0 == 0x20 && b1 == 0x02) {
            return isPrivateOrReservedIpv4(bytes.copyOfRange(2, 6))
        }
        // Teredo (2001:0000::/32) embeds XORed IPv4 in bytes 12..15
        if (b0 == 0x20 && b1 == 0x01 && bytes[2].toInt() == 0 && bytes[3].toInt() == 0) {
            val ipv4 = ByteArray(4) { i -> (bytes[12 + i].toInt() xor 0xFF).toByte() }
            return isPrivateOrReservedIpv4(ipv4)
        }
        return false
    }

    /**
     * Strips any header containing CR, LF or NUL characters (preventing CRLF header injection in
     * FFmpeg and HTTP clients) and drops connection-level headers a module has no business setting.
     */
    fun sanitizeHeaders(headers: Map<String, String>): Map<String, String> {
        if (headers.isEmpty()) return emptyMap()
        val clean = LinkedHashMap<String, String>(headers.size)
        for ((rawName, rawValue) in headers) {
            val name = rawName.trim()
            val value = rawValue.trim()
            if (name.isEmpty()) continue
            if (name.any { it == '\r' || it == '\n' || it == '\u0000' || it.isWhitespace() || it == ':' }) continue
            if (value.any { it == '\r' || it == '\n' || it == '\u0000' }) continue
            if (name.lowercase(Locale.ROOT) in FORBIDDEN_HEADERS) continue
            clean[name] = value
        }
        return clean
    }

    /**
     * OkHttp network interceptor that blocks redirects (`301`/`302`/`303`/`307`/`308`) pointing
     * to private/loopback/link-local addresses or non-HTTP(S) schemes.
     */
    fun publicRedirectInterceptor(allowedBaseUrl: () -> String? = { null }): Interceptor = Interceptor { chain ->
        val request = chain.request()
        val response = chain.proceed(request)
        if (response.code in REDIRECT_CODES) {
            val location = response.header("Location")?.trim()
            if (!location.isNullOrEmpty()) {
                val target = request.url.resolve(location)?.toString()
                val allowed = allowedBaseUrl() ?: request.url.toString()
                if (target == null || !isSafeExternalUrl(target, allowed, resolveDns = true)) {
                    response.close()
                    throw IOException("Blocked redirect to unsafe or private address")
                }
            }
        }
        response
    }

    /**
     * The one origin a request may reach on a private address, carried as an OkHttp request tag
     * (which follows the request through redirects). See [privateConnectionGuard].
     */
    class AllowedOrigin(val baseUrl: String)

    /**
     * OkHttp network interceptor that refuses a connection that landed on a private, loopback or
     * reserved address unless the request is for its tagged [AllowedOrigin].
     *
     * [isSafeExternalUrl] resolves a name before the request, and OkHttp resolves it again to
     * connect. A name whose DNS answers a public address the first time and a private one the
     * second (DNS rebinding) passed the first check and reached the LAN anyway. This looks at the
     * address the socket actually connected to, on every hop. Only direct connections are judged:
     * through a proxy the socket address is the proxy's, which says nothing about the target.
     */
    fun privateConnectionGuard(): Interceptor = Interceptor { chain ->
        val request = chain.request()
        val route = chain.connection()?.route()
        val address = route?.takeIf { it.proxy.type() == Proxy.Type.DIRECT }?.socketAddress?.address
        if (address != null && isPrivateOrReservedInetAddress(address)) {
            val allowed = request.tag(AllowedOrigin::class.java)?.baseUrl
            val target = parseOrigin(request.url.toString())
            if (allowed == null || target == null || target != parseOrigin(allowed)) {
                throw IOException("Blocked a connection to a private network address")
            }
        }
        chain.proceed(request)
    }

    /**
     * Reads an OkHttp response body as UTF-8 text, aborting if the payload exceeds [maxBytes]
     * so an unbounded response cannot exhaust heap memory.
     */
    fun readBoundedText(response: Response, maxBytes: Int = MAX_JSON_BYTES): String {
        val body = response.body
        val declared = body.contentLength()
        if (declared > maxBytes) {
            throw IOException("Response too large (${declared}B > ${maxBytes}B)")
        }
        val source = body.source()
        source.request(maxBytes.toLong() + 1L)
        if (source.buffer.size > maxBytes) {
            throw IOException("Response exceeds maximum allowed size (${maxBytes}B)")
        }
        return body.string()
    }

    /**
     * Reads an [InputStream] into a [ByteArray], aborting if the stream exceeds [maxBytes].
     */
    fun readBoundedBytes(input: InputStream, maxBytes: Int): ByteArray {
        val out = ByteArrayOutputStream(minOf(maxBytes, 64 * 1024))
        val buffer = ByteArray(16 * 1024)
        var total = 0
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            if (read == 0) continue
            total += read
            if (total > maxBytes) {
                throw IOException("Stream exceeds maximum allowed size (${maxBytes}B)")
            }
            out.write(buffer, 0, read)
        }
        return out.toByteArray()
    }

    private val REDIRECT_CODES = setOf(301, 302, 303, 307, 308)
}
