package com.music.bitchord.data.spotify

import com.music.bitchord.data.apple.ApplePlaylistImporter
import com.music.bitchord.data.settings.AppSettings

/**
 * Keeps playlists copied from Apple Music or Spotify in step with the original:
 * reads the source again and saves the copy in place (see
 * [LocalPlaylistStore.saveSourcePlaylist]), so songs added there show up here
 * and songs removed there go. Tracks already matched keep their song; new ones
 * arrive unmatched and are found when the playlist's page is open.
 *
 * Read again on its own once a day ([isStale]), or when asked from the
 * playlist's menu. Only reads: nothing is written to either service or to the
 * YouTube account.
 */
object PlaylistRefresher {

    /** How old a copy may get before it is read again on its own. */
    const val INTERVAL_MS = 24L * 60 * 60 * 1000

    /** Marks a Spotify row with no track id of its own (a local file), so it can't pass for one. */
    private const val NO_ID_PREFIX = "sx"

    fun canRefresh(playlist: LocalPlaylist): Boolean = playlist.source != null

    fun isStale(playlist: LocalPlaylist, now: Long = System.currentTimeMillis()): Boolean =
        canRefresh(playlist) && (playlist.refreshedAt <= 0L || now - playlist.refreshedAt >= INTERVAL_MS)

    /** Reads [playlist] again from where it came from. Throws when the source can't be read. */
    suspend fun refresh(playlist: LocalPlaylist): LocalPlaylist =
        when (val source = playlist.source) {
            is PlaylistSource.Apple -> ApplePlaylistImporter.refOf(playlist)
                ?.let { ApplePlaylistImporter.importToDevice(it) }
                ?: error("Bad Apple Music id ${source.id}")
            is PlaylistSource.Spotify -> importSpotify(source.id)
            null -> error("Not a copy of another playlist")
        }

    /**
     * Reads a Spotify playlist and keeps it on this device, rows still
     * unmatched; read again, it refreshes the earlier copy in place. Read off
     * the public page first; Liked Songs, and a private playlist the page
     * refuses, are read through the Spotify sign-in when there is one.
     */
    suspend fun importSpotify(spotifyId: String): LocalPlaylist {
        val signedIn = AppSettings.spotifySpdcToken.value.isNotBlank()
        val existingTitle = LocalPlaylistStore.playlists.value.firstOrNull { it.spotifyId == spotifyId }?.title
        var cover: String? = null
        val (title, tracks) = if (spotifyId == SpotifyLibrary.LIKED_ID) {
            (existingTitle ?: "Liked Songs") to SpotifyLibrary.tracks(spotifyId)
        } else {
            try {
                val embed = SpotifyImporter.fetchPlaylist(spotifyId)
                cover = embed.coverUrl
                embed.title to embed.tracks.map(::toTrack)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                if (!signedIn || existingTitle == null) throw e
                existingTitle to SpotifyLibrary.tracks(spotifyId)
            }
        }
        if (tracks.isEmpty()) error("Spotify playlist has no tracks")
        return LocalPlaylistStore.saveSourcePlaylist(
            source = PlaylistSource.Spotify(spotifyId),
            title = title,
            songs = tracks.map(ApplePlaylistImporter::pendingSong),
            trackIds = tracks.map { it.id },
            coverUrl = cover,
        )
    }

    internal fun toTrack(track: SpotifyImportTrack) = SpotifyTrack(
        id = track.id ?: (NO_ID_PREFIX + Integer.toHexString("${track.title}\u0001${track.artist}".hashCode())),
        title = track.title,
        artist = track.artist,
        album = null,
        durationMs = track.durationMs,
        imageUrl = null,
    )
}
