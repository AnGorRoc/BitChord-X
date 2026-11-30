package com.music.bitchord.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TrackLogRedactionTest {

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
