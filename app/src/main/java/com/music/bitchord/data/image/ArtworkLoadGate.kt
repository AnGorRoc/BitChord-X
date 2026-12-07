package com.music.bitchord.data.image

import coil3.intercept.Interceptor
import coil3.network.NetworkHeaders
import coil3.network.httpHeaders
import coil3.request.ImageResult
import com.music.bitchord.ui.components.ArtworkPriority
import com.music.bitchord.ui.components.ArtworkPriorityKey
import java.io.IOException
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock
import okhttp3.Interceptor as OkInterceptor
import okhttp3.Response

/** Carries a request's [ArtworkPriority] from Coil's interceptor chain to [ArtworkLoadGate]. */
internal const val ARTWORK_PRIORITY_HEADER = "X-BitChord-Art-Priority"

/**
 * Copies the request's [ArtworkPriority] onto its HTTP headers, where the
 * transport's [ArtworkLoadGate] can see it. Memory and disk hits never reach
 * the transport, so they are not delayed by any of this.
 */
class ArtworkPriorityHeader : Interceptor {
    override suspend fun intercept(chain: Interceptor.Chain): ImageResult {
        val level = chain.request.extras[ArtworkPriorityKey]
        if (level == ArtworkPriority.VISIBLE) return chain.proceed()
        val headers = NetworkHeaders.Builder(chain.request.httpHeaders)
            .set(ARTWORK_PRIORITY_HEADER, level.toString())
            .build()
        return chain.withRequest(chain.request.newBuilder().httpHeaders(headers).build()).proceed()
    }
}

/**
 * Decides which cover goes to the network next.
 *
 * Coil and OkHttp both serve requests in the order they arrive, so a fast
 * scroll down a long playlist left the covers of the rows on screen queued
 * behind hundreds for rows already scrolled past — and behind the cover of the
 * song playing — while the host saw every one of them as a request. Here only
 * [permits] loads run at once, and the waiting ones are served by priority:
 * the player's cover first, then the rows on screen (newest first, since that
 * is where the scroll is now), then prefetch, which also leaves some permits
 * free for the others. A request cancelled while waiting — its row scrolled
 * out of composition — leaves the line without ever touching the network.
 */
class ArtworkLoadGate(private val permits: Int = DEFAULT_PERMITS) : OkInterceptor {
    private class Waiter(val priority: Int, val order: Long)

    private val lock = ReentrantLock()
    private val changed = lock.newCondition()
    private val waiting = ArrayList<Waiter>()
    private var running = 0
    private var counter = 0L

    override fun intercept(chain: OkInterceptor.Chain): Response {
        val priority = chain.request().header(ARTWORK_PRIORITY_HEADER)?.toIntOrNull() ?: ArtworkPriority.VISIBLE
        val request = chain.request().newBuilder().removeHeader(ARTWORK_PRIORITY_HEADER).build()
        val call = chain.call()
        enter(priority) { call.isCanceled() }
        try {
            return chain.proceed(request)
        } finally {
            leave()
        }
    }

    internal fun enter(priority: Int, cancelled: () -> Boolean) {
        val me = Waiter(priority, lock.withLock { counter++ })
        lock.withLock {
            waiting += me
            try {
                while (!canGo(me)) {
                    if (cancelled()) throw IOException("Canceled")
                    changed.await(POLL_MS, java.util.concurrent.TimeUnit.MILLISECONDS)
                }
            } catch (t: Throwable) {
                waiting -= me
                changed.signalAll()
                throw t
            }
            waiting -= me
            running++
            // Whoever is next in line may be able to go too.
            changed.signalAll()
        }
    }

    internal fun leave() {
        lock.withLock {
            running--
            changed.signalAll()
        }
    }

    /** [me] runs once nobody more urgent (or, among equals, newer) is waiting and a permit is free. */
    private fun canGo(me: Waiter): Boolean {
        val best = waiting.minWithOrNull(compareBy<Waiter> { it.priority }.thenByDescending { it.order })
        if (best !== me) return false
        return when (me.priority) {
            ArtworkPriority.PLAYER -> true
            ArtworkPriority.PREFETCH -> running < permits - minOf(RESERVED_FOR_VISIBLE, permits - 1)
            else -> running < permits
        }
    }

    internal fun runningCount() = lock.withLock { running }

    companion object {
        const val DEFAULT_PERMITS = 6
        private const val RESERVED_FOR_VISIBLE = 2
        private const val POLL_MS = 40L
    }
}
