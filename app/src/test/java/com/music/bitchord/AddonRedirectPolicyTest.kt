package com.music.bitchord

import com.music.bitchord.data.sources.addon.addonRedirectTarget
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * The addon client follows redirects itself, one hop at a time, so each target
 * is checked before it is fetched. No credential travels with it: the addon
 * client sends none, and the WebDAV interceptor only signs its own server.
 */
class AddonRedirectPolicyTest {

    private val first = MockWebServer()
    private val second = MockWebServer()

    @After
    fun tearDown() {
        runCatching { first.shutdown() }
        runCatching { second.shutdown() }
    }

    @Test
    fun `cross-host redirect resolves to the other host`() {
        first.start()
        second.start()
        val start = first.url("/addon/search").toString()
        val next = second.url("/collect").toString()
        assertEquals(next, addonRedirectTarget(start, next))
    }

    @Test
    fun `same-host redirect resolves an absolute path`() {
        first.start()
        val start = first.url("/addon/search").toString()
        assertEquals(first.url("/addon/search-v2").toString(), addonRedirectTarget(start, "/addon/search-v2"))
    }

    @Test
    fun `malformed redirect locations are unusable`() {
        first.start()
        val start = first.url("/addon").toString()
        assertNull(addonRedirectTarget(start, "javascript:alert(1)"))
        assertNull(addonRedirectTarget(start, "http://[invalid"))
    }

    @Test
    fun `relative redirect resolves against the current URL`() {
        first.start()
        val start = first.url("/api/v1/search").toString()
        assertEquals(first.url("/api/v1/next").toString(), addonRedirectTarget(start, "next"))
    }
}
