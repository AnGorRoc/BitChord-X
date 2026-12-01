package com.music.bitchord

import com.music.bitchord.data.Http
import com.music.bitchord.data.webdav.WebDavAuth
import okhttp3.Request
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Addon, module and stream-probe requests go through [Http.transportClient], which never attaches
 * the saved WebDAV credential, even to a host that matches the WebDAV server. [Http.client] still
 * signs its own server.
 */
class SourceTransportAuthTest {

    @Test
    fun `the source transport never carries the WebDAV credential`() {
        val server = MockWebServer().apply { start() }
        WebDavAuth.update(server.url("/").host, "Basic dXNlcjpwYXNz")
        try {
            server.enqueue(MockResponse().setBody("{}"))
            Http.transportClient
                .newCall(Request.Builder().url(server.url("/manifest.json")).build())
                .execute()
                .use { assertEquals(200, it.code) }
            assertNull(
                "a source endpoint must not receive the saved WebDAV Authorization header",
                server.takeRequest().getHeader("Authorization"),
            )

            server.enqueue(MockResponse().setBody("{}"))
            Http.client
                .newCall(Request.Builder().url(server.url("/webdav")).build())
                .execute()
                .use { assertEquals(200, it.code) }
            assertEquals(
                "the WebDAV client still authenticates its own server",
                "Basic dXNlcjpwYXNz",
                server.takeRequest().getHeader("Authorization"),
            )
        } finally {
            WebDavAuth.update(null, null)
            server.shutdown()
        }
    }
}
