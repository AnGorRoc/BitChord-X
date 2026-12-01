package com.music.bitchord

import com.music.bitchord.data.sources.AddonSecurity
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.IOException

/**
 * The guard judges the address a socket actually connected to, so a name that resolved to a
 * private address at connect time (DNS rebinding) is refused even after it passed the URL check.
 * MockWebServer listens on loopback, which stands in for any private address.
 */
class PrivateConnectionGuardTest {

    private val server = MockWebServer()
    private val other = MockWebServer()
    private val client = OkHttpClient.Builder()
        .addNetworkInterceptor(AddonSecurity.privateConnectionGuard())
        .build()

    @After
    fun tearDown() {
        runCatching { server.shutdown() }
        runCatching { other.shutdown() }
    }

    @Test
    fun `a private address without an allowed origin is refused`() {
        server.start()
        server.enqueue(MockResponse().setBody("secret"))
        val request = Request.Builder().url(server.url("/admin")).build()
        assertThrows(IOException::class.java) { client.newCall(request).execute().close() }
    }

    @Test
    fun `the allowed origin itself may be private`() {
        server.start()
        server.enqueue(MockResponse().setBody("ok"))
        val base = server.url("/").toString()
        val request = Request.Builder().url(server.url("/api"))
            .tag(AddonSecurity.AllowedOrigin::class.java, AddonSecurity.AllowedOrigin(base))
            .build()
        client.newCall(request).execute().use { assertEquals("ok", it.body.string()) }
    }

    @Test
    fun `another private origin is refused even with a tag`() {
        server.start()
        other.start()
        other.enqueue(MockResponse().setBody("router"))
        val request = Request.Builder().url(other.url("/"))
            .tag(AddonSecurity.AllowedOrigin::class.java, AddonSecurity.AllowedOrigin(server.url("/").toString()))
            .build()
        assertThrows(IOException::class.java) { client.newCall(request).execute().close() }
    }
}
