package com.music.bitchord.benchmark

import android.util.Log
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.cache.NoOpCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Test
import org.junit.runner.RunWith
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.File

/**
 * What opening the song cache costs as it fills, on this device.
 *
 * `AudioCache.init` opens a [SimpleCache] (its index database and a walk of the
 * directory) and then goes over every key. That work grows with the number of
 * cached songs, which is why it matters whether it runs ahead of the first frame.
 * This builds caches of increasing size out of small files — only the count of
 * entries matters to the open, not their bytes — and times the same steps.
 * Results go to logcat under `CacheOpenCost`.
 */
@UnstableApi
@RunWith(AndroidJUnit4::class)
class CacheOpenCostTest {
    @Test
    fun openCostByCacheSize() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val root = File(context.cacheDir, "cache_open_cost").apply { deleteRecursively(); mkdirs() }
        try {
            for (songs in listOf(0, 250, 1000, 3000)) {
                val dir = File(root, "n$songs").apply { mkdirs() }
                fill(context, dir, songs)
                val opens = ArrayList<Long>()
                val walks = ArrayList<Long>()
                repeat(6) { round ->
                    val t0 = System.nanoTime()
                    val db = StandaloneDatabaseProvider(context)
                    val cache = SimpleCache(dir, NoOpCacheEvictor(), db)
                    val t1 = System.nanoTime()
                    // The key walks AudioCache.init makes: every key listed, filtered, and its spans read.
                    val keys = cache.keys.toList()
                    keys.filter { it.endsWith("#alt") }
                    keys.forEach { cache.getCachedSpans(it) }
                    val t2 = System.nanoTime()
                    cache.release()
                    db.close()
                    // The first round also pays for class loading and a cold page cache.
                    if (round > 0) {
                        opens += (t1 - t0) / 1_000_000
                        walks += (t2 - t1) / 1_000_000
                    }
                }
                Log.i(TAG, "songs=$songs open_median_ms=${opens.sorted()[opens.size / 2]} " +
                    "walk_median_ms=${walks.sorted()[walks.size / 2]} open=$opens walk=$walks")
            }
        } finally {
            root.deleteRecursively()
        }
    }

    /** [songs] keys of three spans each, like a track fetched in chunks. */
    private fun fill(context: android.content.Context, dir: File, songs: Int) {
        val db = StandaloneDatabaseProvider(context)
        val cache = SimpleCache(dir, NoOpCacheEvictor(), db)
        for (i in 0 until songs) {
            val key = "track$i"
            for (span in 0 until 3) {
                val position = span * 1024L
                // A hole span is what reserves the range to write into.
                val hole = cache.startReadWrite(key, position, 1024L)
                val file = cache.startFile(key, position, 1024L)
                file.writeBytes(ByteArray(1024))
                cache.commitFile(file, 1024L)
                cache.releaseHoleSpan(hole)
            }
        }
        cache.release()
        db.close()
    }

    private companion object { const val TAG = "CacheOpenCost" }
}
