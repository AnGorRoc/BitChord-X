package com.music.bitchord

import com.music.bitchord.ui.screens.SettingsQuery
import com.music.bitchord.ui.screens.normalizeForSearch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The Settings search reads what a person means: accents, filler words,
 * concepts and — when nothing else answers — typos. Each row below is passed
 * the way the screens pass it: its localized title first, then its keywords,
 * then its group and category.
 */
class SettingsSearchMatcherTest {
    private val theme = arrayOf("Tema", "dark mode", "light mode", "Apariencia", "Apariencia")
    private val reduceAnimation = arrayOf("Reducir animaciones", "motion", "Efectos y rendimiento")
    private val highPerformance = arrayOf(
        "Modo de alto rendimiento", "frame rate", "refresh rate", "hz", "battery", "smooth", "Rendimiento",
    )
    private val equalizer = arrayOf("Ecualizador", "eq", "bass", "treble", "Sonido")
    private val bitPerfect = arrayOf("Salida bit-perfect", "usb", "dac", "exclusive", "hi-res", "bitperfect", "Salida y DAC")
    private val wifiQuality = arrayOf("Con Wi-Fi", "wi-fi", "streaming quality", "Calidad de audio")
    private val syncedLyrics = arrayOf("Letras sincronizadas", "lyrics", "translation", "lrclib", "musixmatch", "Letras")
    private val clearCache = arrayOf("Borrar caché de canciones", "Almacenamiento")
    private val offline = arrayOf("Modo sin conexión", "local", "downloads", "Calidad de audio")

    private fun strict(query: String, row: Array<String>) = SettingsQuery(query).matches(*row)
    private fun relaxed(query: String, row: Array<String>) =
        SettingsQuery(query, SettingsQuery.Level.FUZZY).matches(*row)
    private fun any(query: String, row: Array<String>) =
        SettingsQuery(query, SettingsQuery.Level.ANY).matches(*row)

    @Test
    fun `the old literal match still works`() {
        assertTrue(strict("Ecualizador", equalizer))
        assertTrue(strict("ecua", equalizer))
        assertFalse(strict("ecualizador", theme))
    }

    @Test
    fun `accents and case don't count`() {
        assertTrue(strict("cache", clearCache))
        assertTrue(strict("CACHÉ", clearCache))
        assertTrue(strict("conexion", offline))
        assertTrue(strict("wifi", wifiQuality))
    }

    @Test
    fun `words may come in any order, around filler`() {
        assertTrue(strict("cómo pongo el modo oscuro", theme))
        assertTrue(strict("rendimiento alto", highPerformance))
        assertTrue(strict("borrar la caché", clearCache))
    }

    @Test
    fun `every meaningful word has to land`() {
        assertFalse(strict("tema ecualizador", theme))
        assertFalse(strict("tema ecualizador", equalizer))
    }

    @Test
    fun `a concept finds the settings that answer it`() {
        assertTrue(strict("oscuro", theme))
        assertTrue(strict("batería", highPerformance))
        assertTrue(strict("lag", reduceAnimation))
        assertTrue(strict("graves", equalizer))
        assertTrue(strict("auriculares", bitPerfect))
        assertTrue(strict("karaoke", syncedLyrics))
        assertTrue(strict("liberar espacio", clearCache))
        assertTrue(strict("avión", offline))
        assertTrue(strict("hifi", bitPerfect))
        val dataSaver = arrayOf("Data saver", "cellular", "mobile data", "save", "streaming quality", "Audio quality")
        assertTrue(strict("cómo ahorro datos", dataSaver))
    }

    @Test
    fun `a concept still being typed already counts`() {
        assertTrue(strict("bate", highPerformance))
    }

    @Test
    fun `concepts don't leak into unrelated rows`() {
        assertFalse(strict("oscuro", equalizer))
        assertFalse(strict("graves", theme))
        assertFalse(strict("karaoke", clearCache))
    }

    @Test
    fun `typos only count once the strict reading has nothing`() {
        assertFalse(strict("ecualisador", equalizer))
        assertTrue(relaxed("ecualisador", equalizer))
        assertTrue(relaxed("bateira", highPerformance))
        assertTrue(relaxed("sincronisadas", syncedLyrics))
        assertFalse(relaxed("ecualisador", theme))
    }

    @Test
    fun `the loosest reading takes any one word`() {
        assertFalse(relaxed("tema ecualizador", theme))
        assertTrue(any("tema ecualizador", theme))
        assertTrue(any("tema ecualizador", equalizer))
    }

    @Test
    fun `a typo still has to agree with the other words`() {
        assertTrue(relaxed("equaliser bas", equalizer))
        assertFalse(relaxed("equaliser bas", arrayOf("Show tab labels", "navigation", "tabs", "bar", "labels", "icons")))
    }

    @Test
    fun `short words only start a word`() {
        assertTrue(strict("eq", equalizer))
        assertFalse(strict("eq", arrayOf("Frecuencia de actualización", "frequency")))
    }

    @Test
    fun `the highlight covers what was typed and what it meant`() {
        val text = "Reducir animaciones"
        assertEquals(listOf(0..6), SettingsQuery("reduc").highlights(text))
        assertEquals(listOf(8..16), SettingsQuery("animacion").highlights(text))
        // "oscuro" stands for the theme: the title "Tema" lights up.
        assertEquals(listOf(0..3), SettingsQuery("oscuro").highlights("Tema"))
        // Accents keep their place; "borrar" is what clearing a cache is called.
        assertEquals(listOf(0..5, 7..11), SettingsQuery("cache").highlights("Borrar caché de canciones"))
    }

    @Test
    fun `normalizing closes up words and drops the rest`() {
        assertEquals("wifi lastfm hola mundo", normalizeForSearch("Wi-Fi  Last.fm — ¡Hola, MUNDO!"))
    }
}
