package com.music.bitchord.ui.screens

/**
 * What a word typed into the Settings search can mean, beyond itself.
 *
 * Each concept pairs the ways people ask for something ("batería", "lag",
 * "auriculares") with the words the settings that answer it actually carry —
 * in their titles, in the English keywords every row has, or in the name of
 * their group. A trigger ending in `*` takes any word that starts with it, so
 * "oscur*" covers "oscuro" and "oscura"; one without matches only itself.
 *
 * Written in the normalized form [normalizeForSearch] produces: lower case,
 * no accents. Spanish and English carry most of it, as the languages most of
 * the people using the app search in; the English keywords on every row keep
 * the targets meaningful whatever the app's language is.
 */
internal object SettingsConcepts {
    private class Concept(val triggers: List<String>, val targets: List<String>)

    private fun concept(triggers: String, targets: String) = Concept(
        triggers.split(',').map { it.trim() }.filter { it.isNotEmpty() },
        targets.split(',').map { it.trim() }.filter { it.isNotEmpty() },
    )

    private val CONCEPTS = listOf(
        // ---- Look ---------------------------------------------------------
        concept(
            "oscur*, noche, nocturn*, night, dark*, negro, black, claro, clara, light, blanco, white, amoled",
            "theme, tema, dark mode, light mode, apariencia, appearance",
        ),
        concept("modo, mode, modes, modos", "modo, mode"),
        concept(
            "color*, colour*, tint*, tono, tonos, matiz, palet*, acento, accent",
            "color, colour, tint, theme, tema, vice, neon",
        ),
        concept(
            "fuente, fuentes, tipograf*, typo*, font*, letra grande, texto, text",
            "font, fuente, typeface, labels, etiquetas",
        ),
        concept(
            "icono*, icon*, logo*, launcher, lanzador",
            "icon, icono, logo, launcher",
        ),
        concept(
            "barra*, bar, bars, navega*, navigat*, pestan*, tab, tabs, menu*, etiqueta*",
            "navigation, tabs, bar, barra, pestanas, labels, explore",
        ),
        concept(
            "pantalla completa, fullscreen, inmersiv*, immersive, estado, status, notch",
            "status bar, fullscreen, immersive, barra de estado",
        ),
        concept(
            "vidrio, cristal*, glass*, transparen*, liquid*, liquido, blur*, desenfo*, difumin*, borros*, frost*",
            "glass, cristal, blur, desenfoque, frosted, liquid",
        ),
        concept(
            "animac*, animat*, movimi*, motion, efecto*, effect*, transic*, transition*",
            "animation, animacion, motion, effects, efectos, transition, transicion",
        ),
        concept(
            "portada*, caratula*, cover*, artwork, arte, album art, imagen*, image*, foto*, miniatura*, thumbnail*",
            "cover, artwork, portada, thumbnail, canvas",
        ),
        concept(
            "canvas, video portada, animated, animada*, gif",
            "canvas, animated, animada, spotify",
        ),
        concept(
            "reproductor, player, pantalla de reproduccion, now playing, sonando",
            "player, reproductor, now playing",
        ),

        // ---- Performance & battery --------------------------------------
        concept(
            "bateri*, battery, energi*, energy, consumo, consum*, autonomia, ahorr*, eficien*, efficien*, calor, heat, caliente",
            "battery, performance, rendimiento, efficient, reduce, reducir, cpu, refresh rate",
        ),
        concept(
            "lento, lenta, lag*, trab*, tiron*, stutter*, fluid*, smooth*, rapid*, fast*, veloc*, speed*, rendim*, perform*, fps, hz, hercio*, 120, 90, 60",
            "performance, rendimiento, frame rate, refresh rate, hz, smooth, reduce, reducir, glass",
        ),

        concept(
            "ahorr*, save, saver, saving*, economi*, reduc*, menos",
            "save, saver, data saver, ahorro, efficient, eficiente, reduce, reducir",
        ),

        // ---- Listening ----------------------------------------------------
        concept(
            "calidad*, quality, bitrate, kbps, hifi, hi fi, hires, hi res, alta resolu*, resolucion, lossless, sin perdida*, flac, alac, cd, master*",
            "quality, calidad, lossless, flac, hi res, bitperfect, streaming quality",
        ),
        concept(
            "datos, data, megas, mb, gb, plan, movil*, mobile, celular*, cellular, 4g, 5g, lte, internet, red, redes, network, consumo de datos, tarifa",
            "mobile data, cellular, datos moviles, data saver, ahorro de datos, wi fi, wifi",
        ),
        concept(
            "wifi, wi fi, wlan, inalambric*",
            "wifi, wi fi",
        ),
        concept(
            "volum*, loud*, fuerte, alto, bajito, normaliz*, replaygain, lufs, nivel*, igual*",
            "volume, volumen, loudness, normalize, normalizacion",
        ),
        concept(
            "grave*, bass*, bajos, agudo*, treble, ecualiz*, equaliz*, eq, frecuencia*, frequenc*",
            "equalizer, ecualizador, eq, bass, treble",
        ),
        concept(
            "auricular*, cascos, audifono*, headphone*, headset*, earbud*, bluetooth, bt, parlante*, altavoz*, bocina*, speaker*",
            "headphone, output, salida, speaker, dac, usb, spatial, espacial",
        ),
        concept(
            "dac, usb, amplif*, amp, externo, external, bitperfect, bit perfect, exclusiv*, sample rate, muestreo, 24 bit, 32 bit, pcm",
            "dac, usb, bitperfect, exclusive, salida, output, sample rate, precision",
        ),
        concept(
            "envolvente, surround, 3d, espacial*, spatial*, atmos, dolby, 360, inmersivo",
            "spatial, espacial, surround, atmos, dolby",
        ),
        concept(
            "transic*, crossfade, fundido*, mezcl*, mix*, fade*, dj, gapless, sin pausa*, sin cortes, continu*, encadena*",
            "crossfade, fundido, automix, mezcla, mix, gapless, fade",
        ),
        concept(
            "silenci*, silence*, pausa*, huecos",
            "silence, silencio",
        ),
        concept(
            "repet*, repeat*, duplica*, otra vez",
            "repeat, repetir",
        ),
        concept(
            "dormir, sleep*, temporiz*, timer*, alarma, noche",
            "sleep, timer, temporizador, fade",
        ),
        concept(
            "notifica*, notification*, segundo plano, background, cerrar, close, recientes, matar, kill",
            "notification, background, close, cerrar",
        ),
        concept(
            "cola, queue*, siguiente, next, despues, desliz*, swipe*, gesto*, gesture*, arrastr*",
            "queue, cola, swipe, deslizar, play next, gesture",
        ),
        concept(
            "letra, letras, lyric*, karaoke, cantar, sing*, texto de la cancion, subtitul*",
            "lyrics, letras, synced, sincronizad, lrclib, musixmatch",
        ),
        concept(
            "tradu*, translat*, traductor",
            "translation, traduccion, translate, idioma",
        ),
        concept(
            "fuente de audio, servidor*, server*, origen, source*, addon*, complemento*, extension*, proveedor*, provider*",
            "source, fuentes, addon, direct",
        ),

        // ---- Library & data -------------------------------------------
        concept(
            "descarg*, download*, bajar, guardar, offline, sin conexion, conexion, avion, airplane",
            "download, descarga, offline, sin conexion",
        ),
        concept(
            "espacio, almacen*, storage, memoria, memory, cache*, cach, borrar, limpi*, clean*, clear*, liber*, disco, disk, pesa, ocupa",
            "storage, almacenamiento, cache, espacio, limit, limite, clear, borrar",
        ),
        concept(
            "privac*, privacy, rastre*, track*, telemetr*, anonim*, diagnost*, errores, crash*",
            "privacy, privacidad, telemetry, telemetria, diagnostics",
        ),
        concept(
            "copia*, backup*, respald*, export*, import*, restaur*, restore*, drive, google drive, migrar, migrat*, transfer*",
            "backup, copia, drive, export, import, exportar, importar",
        ),
        concept(
            "historial, history, recient*, recent*, escuchad*, played",
            "history, historial, recents, recientes, replay",
        ),
        concept(
            "resumen, wrapped, estadistica*, stats, anual, year*, replay",
            "replay, resumen, stats",
        ),
        concept(
            "inicio, home, feed, recomend*, recommend*, sugeren*, suggest*, para ti, mood*, animo, descubr*, discover*",
            "home, inicio, feed, recommendations, suggestions, top picks, mood",
        ),
        concept(
            "radio, autoplay, auto play, reproduccion automatica, mix",
            "autoplay, radio, suggestions",
        ),
        concept(
            "video*, clip*, mv, videoclip*",
            "video, music video",
        ),
        concept(
            "local*, archivo*, file*, carpeta*, folder*, mp3, propia*, propio*, sd, tarjeta",
            "local, folder, carpeta, files, archivos",
        ),

        // ---- Account, sharing, system ---------------------------------
        concept(
            "cuenta*, account*, login, sesion, session, sign in, iniciar sesion, google, youtube, perfil, profile, usuario, user*",
            "account, cuenta, sign in",
        ),
        concept(
            "scrobbl*, lastfm, last fm, listenbrainz",
            "scrobbling, last.fm, lastfm, listenbrainz",
        ),
        concept(
            "amigo*, friend*, fiesta*, party, parties, juntos, together, jam, compart*, share*, grupo*, group*, sala*, room*, conectar, conect*, remoto, remote",
            "listen together, escuchar juntos, party, jam, friends, devices, remote",
        ),
        concept(
            "reloj*, watch*, wear*, smartwatch*, galaxy",
            "watch, wear os",
        ),
        concept(
            "idioma*, language*, lengua*, locale, espanol, english, ingles, portugues",
            "language, idioma, locale",
        ),
        concept(
            "debug*, depura*, nerd*, tecnic*, technical, codec*, info, informacion, estadisticas tecnicas",
            "nerd, debug, codec, bitrate, datos tecnicos",
        ),
        concept(
            "avanzad*, advanced, experiment*, beta, oculto*, hidden",
            "advanced, avanzadas, beta",
        ),
        concept(
            "rapid*, quick*, acceso*, atajo*, shortcut*, fijar, pin*",
            "quick settings, acciones rapidas",
        ),
    )

    /** Every trigger of more than one word, longest first so it wins over its parts. */
    private val PHRASE_TRIGGERS: List<String> by lazy {
        CONCEPTS.flatMap { it.triggers }
            .filter { ' ' in it && !it.endsWith('*') }
            .distinct()
            .sortedByDescending { it.length }
    }

    /**
     * The multi-word triggers [phrase] contains, as whole words, and what is
     * left of it once they are taken out.
     */
    fun extractPhrases(phrase: String): Pair<List<String>, String> {
        var rest = " $phrase "
        val found = mutableListOf<String>()
        for (trigger in PHRASE_TRIGGERS) {
            val padded = " $trigger "
            if (rest.contains(padded)) {
                found += trigger
                rest = rest.replace(padded, " ")
            }
        }
        return found to rest.trim()
    }

    /**
     * The words [word] could stand for, or none. With [fuzzy], a trigger a
     * typo or two away still counts.
     */
    fun expand(word: String, fuzzy: Boolean = false): List<String> {
        if (word.isEmpty()) return emptyList()
        val out = LinkedHashSet<String>()
        for (concept in CONCEPTS) {
            if (concept.triggers.any { triggers(it, word, fuzzy) }) out += concept.targets
        }
        out.remove(word)
        return out.toList()
    }

    private fun triggers(trigger: String, word: String, fuzzy: Boolean): Boolean {
        val prefix = trigger.endsWith('*')
        val stem = trigger.trimEnd('*')
        if (stem.isEmpty()) return false
        if (prefix) {
            if (word.startsWith(stem)) return true
            // Still being typed: "bate" is on its way to "bateria".
            if (word.length >= 4 && stem.startsWith(word)) return true
            if (fuzzy && stem.length >= SettingsQuery.FUZZY_MIN_LENGTH) {
                return SettingsQuery.closeEnough(word, stem) ||
                    (word.length > stem.length && SettingsQuery.closeEnough(word.substring(0, stem.length), stem))
            }
            return false
        }
        if (word == stem) return true
        return fuzzy && word.length >= SettingsQuery.FUZZY_MIN_LENGTH &&
            stem.length >= SettingsQuery.FUZZY_MIN_LENGTH && !stem.contains(' ') &&
            SettingsQuery.editDistance(word, stem, 1) <= 1
    }
}
