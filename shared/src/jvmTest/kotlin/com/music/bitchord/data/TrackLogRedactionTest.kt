package com.music.bitchord.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TrackLogRedactionTest {

    @Test
    fun `signed media URL parameters are redacted`() {
        val text = redactSensitive("https://rr1.googlevideo.com/a?itag=251&sig=SECRET&pot=TOKEN&expire=1")
        assertFalse(text.contains("SECRET"))
        assertFalse(text.contains("TOKEN"))
        assertTrue(text.contains("sig=<redacted>"))
    }

    @Test
    fun `authorization and addon proof headers are redacted`() {
        assertEquals(
            "Authorization: Bearer <redacted>",
            redactSensitive("Authorization: Bearer abc.def"),
        )
        assertEquals(
            "X-BitChord-Token: <redacted>",
            redactSensitive("X-BitChord-Token: durable-token"),
        )
    }

    @Test
    fun `ordinary diagnostics are untouched`() {
        assertEquals("resolve: 3 candidates", redactSensitive("resolve: 3 candidates"))
        assertEquals("a?monkey=1&mode=2", redactSensitive("a?monkey=1&mode=2"))
    }

    @Test
    fun `second signature, api keys, basic auth and cookies are redacted`() {
        val url = redactSensitive("https://rr1.googlevideo.com/a?lsig=LSIGSECRET&api_key=K1&access_token=T1")
        listOf("LSIGSECRET", "K1", "T1").forEach { assertFalse("$it leaked: $url", url.contains(it)) }
        assertEquals("Authorization: Basic <redacted>", redactSensitive("Authorization: Basic dXNlcjpwYXNz"))
        assertEquals("Cookie: <redacted>", redactSensitive("Cookie: SAPISID=abc; SID=def"))
    }

    @Test
    fun `stack traces recorded with an error are redacted too`() {
        val error = IllegalStateException("HTTP 403 for https://rr1.googlevideo.com/a?sig=TRACESECRET")
        val line = TrackLog.withTrace("stream failed", error)
        assertTrue(line.contains("IllegalStateException"))
        assertTrue(line.contains("sig=<redacted>"))
        assertFalse(line.contains("TRACESECRET"))
    }

    @Test
    fun `signed URL query parameters are redacted`() {
        val raw = "GET https://rr1---sn.googlevideo.com/videoplayback?expire=123&sig=SECRET_SIG&lsig=SECRET_LSIG&pot=SECRET_POT&itag=251"
        val safe = redactSensitive(raw)
        assertFalse(safe.contains("SECRET_SIG"))
        assertFalse(safe.contains("SECRET_LSIG"))
        assertFalse(safe.contains("SECRET_POT"))
        assertTrue(safe.contains("sig=<redacted>"))
        assertTrue(safe.contains("itag=251"))
    }

    @Test
    fun `authorization and cookie headers are redacted`() {
        val raw = "Authorization: Bearer super_secret_token\nCookie: sp_dc=my_cookie_value\nX-BitChord-Token: party_tok"
        val safe = redactSensitive(raw)
        assertFalse(safe.contains("super_secret_token"))
        assertFalse(safe.contains("my_cookie_value"))
        assertFalse(safe.contains("party_tok"))
        assertTrue(safe.contains("Authorization: Bearer <redacted>"))
        assertTrue(safe.contains("Cookie: <redacted>"))
        assertTrue(safe.contains("X-BitChord-Token: <redacted>"))
    }
}
