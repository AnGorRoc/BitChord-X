package com.music.bitchord.playback

import com.music.bitchord.data.settings.AppSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn

/**
 * Automix por cola. El ajuste de Automix sigue siendo uno solo, pero entre dos
 * temas de un álbum no se mezcla: están pensados para sonar uno detrás del otro
 * tal cual. Lo que viene después del álbum (autoplay, lo agregado a la cola) y
 * cualquier otra cola (playlist, radio, búsqueda) siguen el ajuste. Desde la
 * cápsula de la cola se puede prender o apagar para la cola que suena; una cola
 * nueva vuelve a la regla de arriba.
 */
object QueueAutomix {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val albumQueue = MutableStateFlow(false)

    /** Si el tema que suena y el siguiente son los dos del álbum; lo actualiza el controlador del fundido. */
    private val albumPair = MutableStateFlow(true)

    /** Lo que eligió el usuario para esta cola desde el botón; null sigue la regla. */
    private val override = MutableStateFlow<Boolean?>(null)

    /** Si mezcla el paso que viene, para el reproductor que lo pinta. */
    val enabled: StateFlow<Boolean> =
        combine(AppSettings.smartFadeEnabled, albumQueue, albumPair, override) { setting, album, pair, chosen ->
            resolve(setting, album && pair, chosen)
        }.stateIn(scope, SharingStarted.Eagerly, false)

    init {
        // Cambiar el ajuste en Configuración vale más que lo elegido para la cola.
        AppSettings.smartFadeEnabled.drop(1).onEach { override.value = null }.launchIn(scope)
    }

    /** Lo mismo que [enabled], leído en el momento: el controlador del fundido no espera al flow. */
    fun isOn(): Boolean =
        resolve(AppSettings.smartFadeEnabled.value, albumQueue.value && albumPair.value, override.value)

    /** Una cola nueva reemplaza a la anterior: si es un álbum, sin Automix entre sus temas hasta que lo pidan. */
    fun startQueue(album: Boolean) {
        albumQueue.value = album
        albumPair.value = true
        override.value = null
    }

    /** El paso que viene: si va de un tema del álbum a otro del álbum. */
    fun setAlbumPair(withinAlbum: Boolean) {
        if (albumPair.value != withinAlbum) albumPair.value = withinAlbum
    }

    fun toggle() {
        override.value = !isOn()
    }

    private fun resolve(setting: Boolean, quiet: Boolean, chosen: Boolean?): Boolean =
        chosen ?: (setting && !quiet)
}
