package com.music.bitchord.data.sources

import android.security.NetworkSecurityPolicy
import com.music.bitchord.BuildConfig
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress

/**
 * Whether BitChord will send plain HTTP to [url]'s host, for the addresses a
 * person types in themselves: addons, WebDAV.
 *
 * The manifest allows cleartext, because Android's network-security config
 * can name hosts but not address ranges, and an addon on a home server at
 * 192.168.x.x is the case that matters. So the line is drawn here instead:
 *
 *  - dev builds: any host, as before;
 *  - prod builds: only this phone (localhost, 127.0.0.1) and private-network
 *    addresses (192.168/16, 10/8, 172.16/12, 100.64/10 as Tailscale uses, IPv6
 *    unique-local), and `.local` names. Never link-local, and never a public
 *    host, where plain HTTP would put the traffic, and any addon token with
 *    it, on the open internet.
 *
 * The platform's own answer is still asked too, so a stricter policy set later
 * in the manifest is honoured.
 */
internal fun cleartextPermitted(url: String): Boolean {
    val host = url.trim().toHttpUrlOrNull()?.host ?: return true
    val platform = runCatching { NetworkSecurityPolicy.getInstance().isCleartextTrafficPermitted(host) }
        .getOrDefault(true)
    if (!platform) return false
    return BuildConfig.FLAVOR == "dev" || isLocalNetworkHost(host)
}

/**
 * This phone, an address on the local network, or a `.local` (mDNS) name such
 * as `nas.local`, which only ever resolves on the local network. Never a
 * public host, and never link-local.
 */
internal fun isLocalNetworkHost(host: String): Boolean {
    val raw = host.trim().trimEnd('.')
    val h = raw.removePrefix("[").removeSuffix("]").lowercase()
    if (h.isEmpty()) return false
    if (h == "localhost" || h.endsWith(".localhost")) return true

    val ip = parseIpLiteral(h)
    if (ip == null) {
        return h.endsWith(".local") && h.length > ".local".length
    }
    if (ip.isLinkLocalAddress || ip.isAnyLocalAddress || ip.isMulticastAddress) return false
    if (ip.isLoopbackAddress || ip.isSiteLocalAddress) return true
    return when (ip) {
        is Inet4Address -> {
            val b = ip.address
            val b0 = b[0].toInt() and 0xFF
            val b1 = b[1].toInt() and 0xFF
            // 100.64.0.0/10 (CGNAT / Tailscale)
            b0 == 100 && (b1 and 0xC0) == 64
        }
        is Inet6Address -> {
            // fc00::/7 (unique-local)
            (ip.address[0].toInt() and 0xFE) == 0xFC
        }
        else -> false
    }
}

private fun parseIpLiteral(host: String): InetAddress? {
    // Only parse numeric IPv4 or colon-containing IPv6 literals to avoid DNS lookups.
    val isIpv4 = host.all { it in '0'..'9' || it == '.' } && host.count { it == '.' } == 3
    val isIpv6 = host.contains(':')
    if (!isIpv4 && !isIpv6) return null
    return runCatching { InetAddress.getByName(host) }.getOrNull()
}
