package com.music.bitchord.playback

import com.music.bitchord.data.settings.AppSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

/**
 * Automix por cola. El ajuste de Automix sigue siendo uno solo, pero con
 * [AppSettings.automixSkipAlbums] prendido entre dos temas de un álbum no se
 * mezcla: están pensados para sonar uno detrás del otro tal cual. Lo que viene
 * después del álbum (autoplay, lo agregado a la cola) y cualquier otra cola
 * (playlist, radio, búsqueda) siguen el ajuste.
 */
object QueueAutomix {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val albumQueue = MutableStateFlow(false)

    /** Si el tema que suena y el siguiente son los dos del álbum; lo actualiza el controlador del fundido. */
    private val albumPair = MutableStateFlow(true)

    /** Si mezcla el paso que viene, para el reproductor que lo pinta. */
    val enabled: StateFlow<Boolean> =
        combine(AppSettings.smartFadeEnabled, AppSettings.automixSkipAlbums, albumQueue, albumPair) { setting, skipAlbums, album, pair ->
            resolve(setting, skipAlbums && album && pair)
        }.stateIn(scope, SharingStarted.Eagerly, false)

    /** Lo mismo que [enabled], leído en el momento: el controlador del fundido no espera al flow. */
    fun isOn(): Boolean = resolve(
        AppSettings.smartFadeEnabled.value,
        AppSettings.automixSkipAlbums.value && albumQueue.value && albumPair.value,
    )

    /** Una cola nueva reemplaza a la anterior: si es un álbum, sin Automix entre sus temas. */
    fun startQueue(album: Boolean) {
        albumQueue.value = album
        albumPair.value = true
    }

    /** El paso que viene: si va de un tema del álbum a otro del álbum. */
    fun setAlbumPair(withinAlbum: Boolean) {
        if (albumPair.value != withinAlbum) albumPair.value = withinAlbum
    }

    private fun resolve(setting: Boolean, quiet: Boolean): Boolean = setting && !quiet
}
