package com.music.bitchord.data.spotify

import android.content.Context
import android.content.SharedPreferences
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.model.isUnresolvedSpotify
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import com.music.bitchord.data.TrackLog
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class LocalPlaylist(
    val id: String,
    val title: String,
    val songs: List<Song>,
    /** The Spotify playlist this one mirrors, or null for a playlist made here. */
    val spotifyId: String? = null,
    /**
     * Source track ids parallel to [songs]; the matches a re-sync does not need
     * to look up again. Spotify's for a Spotify copy, Apple's (prefixed
     * [com.music.bitchord.data.apple.ApplePlaylistImporter.TRACK_ID_PREFIX]) for an Apple one.
     */
    val spotifyTrackIds: List<String> = emptyList(),
    /**
     * The Apple Music playlist this one was read from, as `{storefront}/{id}`, or
     * null. Its rows start out unmatched and are found when the page is opened;
     * it is never sent to the YouTube account.
     */
    val appleId: String? = null,
    /** When this copy was last read from its source, in epoch millis; 0 for never. */
    val refreshedAt: Long = 0L,
    /**
     * The cover the source playlist has on Apple Music or Spotify, shown in
     * place of the collage of its songs. Null for a playlist made here.
     */
    val coverUrl: String? = null,
) {
    val browseId: String get() = "local:playlist:$id"

    /** Where this copy can be read again from, or null for a playlist made here. */
    val source: PlaylistSource?
        get() = appleId?.let { PlaylistSource.Apple(it) } ?: spotifyId?.let { PlaylistSource.Spotify(it) }

    /**
     * The songs this playlist holds against the Spotify track each one matched,
     * for a re-sync to reuse. Empty when the two lists do not line up, as after
     * a partly unreadable save: pairing them anyway would attach tracks to the
     * wrong songs.
     */
    private val cachedMatches: Map<String, Song> by lazy {
        if (spotifyTrackIds.size == songs.size) spotifyTrackIds.zip(songs).toMap() else emptyMap()
    }

    fun matchedSongs(): Map<String, Song> = cachedMatches
}

/** The service a playlist copy was read from, and its id there. */
sealed interface PlaylistSource {
    val id: String
    fun matches(playlist: LocalPlaylist): Boolean

    /** [id] is `{storefront}/{playlist id}`. */
    data class Apple(override val id: String) : PlaylistSource {
        override fun matches(playlist: LocalPlaylist) = playlist.appleId == id
    }

    data class Spotify(override val id: String) : PlaylistSource {
        override fun matches(playlist: LocalPlaylist) = playlist.spotifyId == id
    }
}

object LocalPlaylistStore {
    private const val PREF_NAME = "bitchord_local_playlists"
    private const val KEY_PLAYLISTS = "playlists_json"

    private lateinit var prefs: SharedPreferences

    private val _playlists = MutableStateFlow<List<LocalPlaylist>>(emptyList())
    val playlists = _playlists.asStateFlow()

    fun init(context: Context) {
        prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        load()
    }

    private fun load() {
        if (!this::prefs.isInitialized) return
        val raw = prefs.getString(KEY_PLAYLISTS, null) ?: return
        runCatching {
            val list = mutableListOf<LocalPlaylist>()
            val jsonArray = JSONArray(raw)
            for (i in 0 until jsonArray.length()) {
                val obj = jsonArray.getJSONObject(i)
                val id = obj.getString("id")
                val title = obj.getString("title")
                val songsArray = obj.getJSONArray("songs")
                val songs = mutableListOf<Song>()
                for (j in 0 until songsArray.length()) {
                    val sObj = songsArray.getJSONObject(j)
                    val song = Song(
                        videoId = sObj.optString("videoId", ""),
                        title = sObj.optString("title", ""),
                        artist = sObj.optString("artist", ""),
                        thumbnailUrl = sObj.optString("thumbnailUrl").takeIf { it.isNotBlank() && it != "null" },
                        durationText = sObj.optString("durationText").takeIf { it.isNotBlank() && it != "null" },
                        artistId = sObj.optString("artistId").takeIf { it.isNotBlank() && it != "null" },
                        albumId = sObj.optString("albumId").takeIf { it.isNotBlank() && it != "null" },
                        albumName = sObj.optString("albumName").takeIf { it.isNotBlank() && it != "null" },
                        isVideo = sObj.optBoolean("isVideo", false),
                    )
                    songs.add(song)
                }
                val trackIds = obj.optJSONArray("spotifyTrackIds")?.let { ids ->
                    List(ids.length()) { ids.optString(it, "") }
                }.orEmpty()
                list.add(
                    LocalPlaylist(
                        id = id,
                        title = title,
                        songs = songs,
                        spotifyId = obj.optString("spotifyId", "").takeIf { it.isNotBlank() },
                        spotifyTrackIds = trackIds,
                        appleId = obj.optString("appleId", "").takeIf { it.isNotBlank() },
                        refreshedAt = obj.optLong("refreshedAt", 0L),
                        coverUrl = obj.optString("coverUrl").takeIf { it.isNotBlank() && it != "null" },
                    ),
                )
            }
            _playlists.value = list
        }
    }

    /**
     * Changes the list and writes the result away as one step. Held so that two
     * writers — a sync on IO and an edit from the screen — cannot each read the
     * list, change their copy and have the later write undo the earlier one.
     */
    @Synchronized
    private fun mutate(change: (List<LocalPlaylist>) -> List<LocalPlaylist>) {
        val updated = change(_playlists.value)
        _playlists.value = updated
        persist(updated)
    }

    private fun newId() = "sp_local_" + UUID.randomUUID().toString().replace("-", "")

    fun savePlaylist(title: String, songs: List<Song>): LocalPlaylist {
        val playlist = LocalPlaylist(id = newId(), title = title, songs = songs)
        mutate { listOf(playlist) + it }
        return playlist
    }

    /** The playlist a heart lands in without an account: an ordinary device playlist with a fixed id. */
    const val LIKED_ID = "liked_on_device"

    /** The page id of the device's Liked list in the detail stack. */
    const val likedBrowseId = "local:playlist:$LIKED_ID"

    /** The videoIds hearted on this device. */
    fun likedVideoIds(playlists: List<LocalPlaylist>): Set<String> =
        playlists.firstOrNull { it.id == LIKED_ID }?.songs?.mapTo(HashSet()) { it.videoId }.orEmpty()

    /** Hearts or un-hearts [song] on this device; returns whether it is liked now. */
    fun toggleLike(song: Song, title: String): Boolean {
        var nowLiked = false
        mutate { list ->
            val existing = list.firstOrNull { it.id == LIKED_ID }
            val held = existing?.songs.orEmpty()
            nowLiked = held.none { it.videoId == song.videoId }
            val songs = if (nowLiked) listOf(song) + held else held.filterNot { it.videoId == song.videoId }
            when {
                existing == null -> if (nowLiked) listOf(LocalPlaylist(id = LIKED_ID, title = title, songs = songs)) + list else list
                songs.isEmpty() -> list.filterNot { it.id == LIKED_ID }
                else -> list.map { if (it.id == LIKED_ID) it.copy(songs = songs) else it }
            }
        }
        return nowLiked
    }

    fun findBySpotifyId(spotifyId: String): LocalPlaylist? =
        _playlists.value.firstOrNull { it.spotifyId == spotifyId }

    /**
     * Writes the copy of a Spotify playlist, replacing the one a previous sync
     * made so the playlist keeps its place and id in the library.
     */
    fun saveSpotifyPlaylist(
        spotifyId: String,
        title: String,
        songs: List<Song>,
        trackIds: List<String>,
        coverUrl: String? = null,
    ): LocalPlaylist {
        var saved: LocalPlaylist? = null
        mutate { current ->
            val existing = current.firstOrNull { it.spotifyId == spotifyId }
            val playlist = LocalPlaylist(
                id = existing?.id ?: newId(),
                title = title,
                songs = songs,
                spotifyId = spotifyId,
                spotifyTrackIds = trackIds,
                refreshedAt = System.currentTimeMillis(),
                coverUrl = coverUrl ?: existing?.coverUrl,
            )
            saved = playlist
            if (existing == null) listOf(playlist) + current
            else current.map { if (it.id == existing.id) playlist else it }
        }
        return saved!!
    }

    /**
     * Writes the copy of an Apple Music or Spotify playlist read from its
     * source, rows not yet matched included. Read again, it replaces the earlier
     * copy in place, and every track that copy had already found keeps its song
     * instead of being looked up again. A copy the user renamed keeps its name;
     * a track that failed to match gets another try.
     */
    fun saveSourcePlaylist(
        source: PlaylistSource,
        title: String,
        songs: List<Song>,
        trackIds: List<String>,
        coverUrl: String? = null,
    ): LocalPlaylist {
        var saved: LocalPlaylist? = null
        mutate { current ->
            val existing = current.firstOrNull { source.matches(it) }
            val known = existing?.matchedSongs().orEmpty()
            val playlist = LocalPlaylist(
                id = existing?.id ?: newId(),
                title = existing?.title ?: title,
                refreshedAt = System.currentTimeMillis(),
                songs = songs.mapIndexed { i, song ->
                    trackIds.getOrNull(i)?.let { known[it] }?.takeIf { !it.isUnresolvedSpotify } ?: song
                },
                spotifyTrackIds = trackIds,
                appleId = (source as? PlaylistSource.Apple)?.id,
                spotifyId = (source as? PlaylistSource.Spotify)?.id,
                // A source that stopped sending one keeps the cover it had.
                coverUrl = coverUrl ?: existing?.coverUrl,
            )
            saved = playlist
            if (existing == null) listOf(playlist) + current
            else current.map { if (it.id == existing.id) playlist else it }
        }
        return saved!!
    }

    /**
     * Swaps the row for source track [trackId] for [song], once its YouTube
     * Music version is found. Looked up by track id, not position, so a row the
     * user removed meanwhile can't send the song to its neighbour.
     */
    fun replaceTrack(id: String, trackId: String, song: Song) {
        val cleanId = id.removePrefix("local:playlist:")
        mutate { list ->
            list.map { playlist ->
                if (playlist.id != cleanId && playlist.id != id) return@map playlist
                // Every row for it: a playlist can hold the same track twice.
                val indices = playlist.spotifyTrackIds.indices
                    .filter { playlist.spotifyTrackIds[it] == trackId && it in playlist.songs.indices }
                if (indices.isEmpty()) return@map playlist
                playlist.copy(songs = playlist.songs.toMutableList().also { rows -> indices.forEach { rows[it] = song } })
            }
        }
    }

    fun deletePlaylist(id: String) {
        val cleanId = id.removePrefix("local:playlist:")
        val gone = _playlists.value.filter { it.id == id || it.browseId == id || it.id == cleanId }
        mutate { list -> list.filterNot { it.id == id || it.browseId == id || it.id == cleanId } }
        // What was exported from it is no longer anyone's to carry on from.
        gone.forEach { YouTubeExportLedger.remove(it.id) }
    }

    fun renamePlaylist(id: String, newTitle: String) {
        val cleanId = id.removePrefix("local:playlist:").removePrefix("VL")
        mutate { list ->
            list.map {
                if (it.id == cleanId || it.id == id || it.browseId == id) it.copy(title = newTitle) else it
            }
        }
    }

    fun addSongs(id: String, songsToAdd: List<Song>): Int {
        val cleanId = id.removePrefix("local:playlist:").removePrefix("VL")
        var addedCount = 0
        mutate { list -> list.map { playlist ->
            if (playlist.id == cleanId || playlist.id == id || playlist.browseId == id) {
                val existingIds = playlist.songs.mapTo(HashSet()) { it.videoId }
                val toAdd = songsToAdd.filter { it.videoId !in existingIds }
                addedCount = toAdd.size
                if (toAdd.isNotEmpty()) {
                    playlist.copy(songs = playlist.songs + toAdd)
                } else playlist
            } else playlist
        } }
        return addedCount
    }

    fun removeSong(id: String, videoId: String) {
        val cleanId = id.removePrefix("local:playlist:").removePrefix("VL")
        mutate { list -> list.map { playlist ->
            if (playlist.id == cleanId || playlist.id == id || playlist.browseId == id) {
                val idx = playlist.songs.indexOfFirst { it.videoId == videoId }
                if (idx >= 0) {
                    val newSongs = playlist.songs.toMutableList().apply { removeAt(idx) }
                    val newTrackIds = if (idx < playlist.spotifyTrackIds.size) {
                        playlist.spotifyTrackIds.toMutableList().apply { removeAt(idx) }
                    } else playlist.spotifyTrackIds
                    playlist.copy(songs = newSongs, spotifyTrackIds = newTrackIds)
                } else playlist
            } else playlist
        } }
    }

    fun getPlaylist(id: String): LocalPlaylist? {
        val cleanId = id.removePrefix("local:playlist:").removePrefix("VL")
        return _playlists.value.firstOrNull { it.id == cleanId || it.id == id || it.browseId == id }
    }

    private val persistScope = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))

    private fun persist(list: List<LocalPlaylist>) {
        if (!this::prefs.isInitialized) return
        persistScope.launch {
            runCatching {
                val jsonArray = JSONArray()
                for (playlist in list) {
                    val pObj = JSONObject()
                    pObj.put("id", playlist.id)
                    pObj.put("title", playlist.title)
                    val songsArray = JSONArray()
                    for (song in playlist.songs) {
                        val sObj = JSONObject()
                        sObj.put("videoId", song.videoId)
                        sObj.put("title", song.title)
                        sObj.put("artist", song.artist)
                        sObj.put("thumbnailUrl", song.thumbnailUrl)
                        sObj.put("durationText", song.durationText)
                        sObj.put("artistId", song.artistId)
                        sObj.put("albumId", song.albumId)
                        sObj.put("albumName", song.albumName)
                        sObj.put("isVideo", song.isVideo)
                        songsArray.put(sObj)
                    }
                    pObj.put("songs", songsArray)
                    playlist.spotifyId?.let { pObj.put("spotifyId", it) }
                    playlist.appleId?.let { pObj.put("appleId", it) }
                    if (playlist.refreshedAt > 0L) pObj.put("refreshedAt", playlist.refreshedAt)
                    playlist.coverUrl?.let { pObj.put("coverUrl", it) }
                    pObj.put("spotifyTrackIds", JSONArray(playlist.spotifyTrackIds))
                    jsonArray.put(pObj)
                }
                prefs.edit().putString(KEY_PLAYLISTS, jsonArray.toString()).apply()
            }.onFailure {
                TrackLog.w("LocalPlaylistStore", "Failed to persist playlists: ${it.message}")
            }
        }
    }
}
