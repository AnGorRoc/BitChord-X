package com.music.bitchord.playback

import android.os.Looper
import androidx.media3.common.Player
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test
import java.lang.reflect.Proxy

/**
 * The session holds a [StableSessionPlayer], never the app's SessionPlayer, so
 * the service reaches its own player through [sessionTarget]. A plain cast of
 * the session's player was always null after the facade landed: shuffle,
 * mix-position and DAC-volume updates went nowhere, and replaying a history
 * row always fell back to a seek.
 */
class SessionTargetTest {

    private fun fakePlayer(): Player = Proxy.newProxyInstance(
        Player::class.java.classLoader,
        arrayOf(Player::class.java),
    ) { _, _, _ -> null } as Player

    /**
     * The JVM test stubs have no main looper and Looper has no public
     * constructor; an uninitialised instance is enough for SimpleBasePlayer,
     * which only hands it to stub Handlers here.
     */
    private fun stubLooper(): Looper {
        val unsafeField = Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe").apply { isAccessible = true }
        val unsafe = unsafeField.get(null)
        return unsafe.javaClass.getMethod("allocateInstance", Class::class.java).invoke(unsafe, Looper::class.java) as Looper
    }

    @Test
    fun `the facade is looked through to its current deck`() {
        val first = fakePlayer()
        val facade = StableSessionPlayer(first, stubLooper())
        assertSame(first, sessionTarget(facade))
    }

    @Test
    fun `a player that is not a facade is its own target`() {
        val plain = fakePlayer()
        assertSame(plain, sessionTarget(plain))
        assertNull(sessionTarget(null))
    }
}
