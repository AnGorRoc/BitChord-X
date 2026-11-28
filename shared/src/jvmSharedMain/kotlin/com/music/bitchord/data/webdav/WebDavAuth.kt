package com.music.bitchord.data.webdav

import java.net.URI
import java.util.Locale

/**
 * In-memory credentials for [com.music.bitchord.data.Http]'s interceptor.
 *
 * Held outside SharedPreferences so the network layer never touches prefs:
 * [com.music.bitchord.data.settings.AppSettings] publishes here on init and
 * on every WebDAV edit.
 */
object WebDavAuth {
    @Volatile var scheme: String? = null
    @Volatile var host: String? = null
    @Volatile var port: Int = -1
    @Volatile var authHeader: String? = null

    /** [host] and [header] as WebDavConfig derives them from the saved server. */
    fun update(host: String?, header: String?) {
        this.scheme = null
        this.host = host
        this.port = -1
        authHeader = header
    }

    /** Updates the full server origin (`scheme`, `host`, `port`) and Basic auth header. */
    fun updateOrigin(scheme: String?, host: String?, port: Int, header: String?) {
        this.scheme = scheme?.lowercase(Locale.ROOT)
        this.host = host
        this.port = port
        authHeader = header
    }

    fun shouldAuthorize(requestHost: String): Boolean {
        val expected = host ?: return false
        val header = authHeader ?: return false
        if (header.isBlank()) return false
        return requestHost.equals(expected, ignoreCase = true)
    }

    /**
     * Verifies scheme, host and port before attaching the WebDAV Basic auth header,
     * preventing protocol-downgrade (`https` -> `http`) or cross-port credential leakage.
     */
    fun shouldAuthorize(requestScheme: String, requestHost: String, requestPort: Int = -1): Boolean {
        if (!shouldAuthorize(requestHost)) return false
        val expectedScheme = scheme
        val normalizedReqScheme = requestScheme.lowercase(Locale.ROOT)
        if (expectedScheme != null) {
            // Never allow an https-configured WebDAV credential to be sent over plain http.
            if (expectedScheme == "https" && normalizedReqScheme != "https") return false
            if (expectedScheme != normalizedReqScheme) return false
        }
        if (port > 0 && requestPort > 0 && port != requestPort) return false
        return true
    }

    fun shouldAuthorizeUrl(url: String): Boolean {
        val uri = runCatching { URI(url.trim()) }.getOrNull() ?: return false
        val reqScheme = uri.scheme?.lowercase(Locale.ROOT) ?: return false
        val reqHost = uri.host ?: return false
        val reqPort = if (uri.port > 0) uri.port else if (reqScheme == "https") 443 else 80
        return shouldAuthorize(reqScheme, reqHost, reqPort)
    }
}
