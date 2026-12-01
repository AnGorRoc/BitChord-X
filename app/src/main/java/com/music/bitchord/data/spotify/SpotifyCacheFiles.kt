package com.music.bitchord.data.spotify

import com.music.bitchord.data.TrackLog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.File
import java.net.URLEncoder
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * The bulky half of [SpotifyCache], one file per playlist plus one for the
 * match table, in place of what used to be keys in its preferences file.
 *
 * Preferences hold everything in memory for the life of the process, parse the
 * whole file the first time anything is read from it, and rewrite all of it on
 * every change — fine for a handful of settings, not for fifty playlists of
 * resolved songs. Here a playlist costs nothing until it is opened, and saving
 * one rewrites that one.
 *
 * Writes run in order on [lane], which [SpotifyCache] shares with its
 * preferences writer so the index they keep and these files change in the
 * order they were asked for. Each lands through a temporary file and a rename,
 * so a write cut short leaves the previous copy rather than half of a new one.
 */
internal class SpotifyCacheFiles(private val dir: File, lane: CoroutineDispatcher) {

    private val scope = CoroutineScope(SupervisorJob() + lane)

    fun read(name: String): String? =
        runCatching { File(dir, name).takeIf { it.isFile }?.readText() }
            .onFailure { TrackLog.w(TAG, "spotify cache: unreadable $name: ${it.message}") }
            .getOrNull()

    fun write(name: String, text: String) = queue("write $name") { writeNow(name, text) }

    fun delete(name: String) = queue("delete $name") { File(dir, name).delete() }

    fun clear() = queue("clear") { clearNow() }

    /** The names of the files held, for sweeping out ones nothing points at any more. */
    fun names(): List<String> = dir.list()?.filterNot { it.endsWith(TMP_SUFFIX) }.orEmpty()

    /** Synchronous, for the one-time move out of preferences that must land before anything reads. */
    fun writeNow(name: String, text: String) {
        dir.mkdirs()
        val tmp = File(dir, name + TMP_SUFFIX)
        tmp.writeText(text)
        Files.move(
            tmp.toPath(),
            File(dir, name).toPath(),
            StandardCopyOption.REPLACE_EXISTING,
            StandardCopyOption.ATOMIC_MOVE,
        )
    }

    fun clearNow() {
        dir.listFiles()?.forEach { it.delete() }
    }

    private fun queue(what: String, block: () -> Unit) {
        scope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                TrackLog.w(TAG, "spotify cache: $what failed: ${e.message}")
            }
        }
    }

    companion object {
        const val DIR_NAME = "spotify_cache"
        const val MATCHES = "track_matches.json"
        private const val PLAYLIST_PREFIX = "playlist_"
        private const val PLAYLIST_SUFFIX = ".json"
        private const val TMP_SUFFIX = ".tmp"
        private const val TAG = "BitChord"

        /** Encoded so any id makes one safe file name, and no two ids make the same one. */
        fun playlistFile(playlistId: String): String =
            PLAYLIST_PREFIX + URLEncoder.encode(playlistId, "UTF-8") + PLAYLIST_SUFFIX

        fun isPlaylistFile(name: String): Boolean =
            name.startsWith(PLAYLIST_PREFIX) && name.endsWith(PLAYLIST_SUFFIX)
    }
}
