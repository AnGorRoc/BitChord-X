package com.music.bitchord.data

import com.music.bitchord.data.model.LikeStatus
import com.music.bitchord.data.model.QueueTier
import com.music.bitchord.data.model.Song
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Ratings changed during this app session, shared by the UI and playback service.
 *
 * The library remains the source for ratings that were already known at load time;
 * these overrides win over it so a notification tap and a player-screen tap paint
 * the same result immediately.
 */
object LikeState {
    private val _overrides = MutableStateFlow<Map<String, LikeStatus>>(emptyMap())
    val overrides: StateFlow<Map<String, LikeStatus>> = _overrides.asStateFlow()

    fun set(videoId: String, status: LikeStatus) {
        _overrides.value += (videoId to status)
    }

    /**
     * Records a rating read off a track's own menu, but only when the menu
     * actually states one. A missing like button or an absent rating (null)
     * must never overwrite what this session already knows — kept null
     * rather than INDIFFERENT so the two stay distinct — and an explicit
     * override already made this session always wins.
     */
    fun rememberStated(videoId: String, stated: LikeStatus?) {
        if (stated != null && stated != LikeStatus.INDIFFERENT && videoId !in _overrides.value) {
            set(videoId, stated)
        }
    }

    /** Seeds only ratings not already changed explicitly during this session. */
    fun seedLiked(videoIds: Set<String>) {
        if (videoIds.isEmpty()) return
        val next = _overrides.value.toMutableMap()
        videoIds.forEach { next.putIfAbsent(it, LikeStatus.LIKE) }
        if (next != _overrides.value) _overrides.value = next
    }

    /**
     * The id whose rating stands for [videoId] — the track playing — in the
     * player, the notification and the like button.
     *
     * Usually [videoId] itself. But a music video in Liked Music plays as its
     * song when music-only mode, the player's audio switch or YouTube's own
     * watch queue swaps it, and the song has an id of its own that was never
     * liked: the star went empty on a track that came straight out of Likes.
     * When the playing id has no rating and another version of it (see
     * [YtMusicRepository.versionsOf]) has one, that id is the one to show and
     * to change.
     *
     * [isRated] is whether an id has a rating at all; the default reads this
     * session's map, the UI passes its own (library plus session).
     */
    fun ratedIdOf(videoId: String, isRated: (String) -> Boolean = { it in _overrides.value }): String {
        if (isRated(videoId)) return videoId
        return YtMusicRepository.versionsOf(videoId).firstOrNull(isRated) ?: videoId
    }

    /**
     * Played out of Liked Music itself, so liked whatever id it plays under —
     * the backstop for a version swap nothing recorded. Only the list's own
     * tracks: AutoPlay's, appended when it runs out, carry the same source.
     */
    fun fromLikedMusic(song: Song): Boolean =
        song.queueTier == QueueTier.CONTEXT && song.playbackSourceId?.removePrefix("VL") == "LM"

    fun clear() {
        _overrides.value = emptyMap()
    }
}
