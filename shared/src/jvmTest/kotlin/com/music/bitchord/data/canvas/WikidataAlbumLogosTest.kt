package com.music.bitchord.data.canvas

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WikidataAlbumLogosTest {

    private fun entity(label: String, performer: String?, logo: String?) = JSONObject().apply {
        put("labels", JSONObject().put("en", JSONObject().put("value", label)))
        val claims = JSONObject()
        if (performer != null) claims.put("P175", snak(JSONObject().put("id", performer)))
        if (logo != null) claims.put("P154", snak(logo))
        put("claims", claims)
    }

    private fun snak(value: Any) = org.json.JSONArray().put(
        JSONObject().put("mainsnak", JSONObject().put("datavalue", JSONObject().put("value", value))),
    )

    private fun person(name: String) =
        JSONObject().put("labels", JSONObject().put("en", JSONObject().put("value", name)))

    private val entities = JSONObject()
        .put("Q1", entity("Dangerous Woman", "P_ARIANA", "Dangerous Woman - Logo.png"))
        .put("Q2", entity("Dangerous", "P_MJ", "Michael Jackson - Dangerous (logo).svg"))
        .put("Q3", entity("Thriller", "P_MJ", "Thrillerlog.png"))
        .put("Q4", entity("KG0516", "P_KAROL", "Kg0516karolg.png"))

    private val performers = JSONObject()
        .put("P_ARIANA", person("Ariana Grande"))
        .put("P_MJ", person("Michael Jackson"))
        .put("P_KAROL", person("Karol G"))

    private fun pick(album: String, artist: String) =
        WikidataAlbumLogos.pickLogoFile(listOf("Q1", "Q2", "Q3", "Q4"), entities, performers, album, artist)

    @Test
    fun exactTitleByTheCreditedArtistWins() {
        assertEquals("Michael Jackson - Dangerous (logo).svg", pick("Dangerous", "Michael Jackson"))
    }

    @Test
    fun editionSuffixAccentsAndCaseDoNotMatter() {
        assertEquals("Thrillerlog.png", pick("Thriller (25th Anniversary Edition)", "MICHAEL JACKSON"))
        assertEquals("Kg0516karolg.png", pick("KG0516", "KAROL G, Anuel AA"))
    }

    @Test
    fun anotherArtistsAlbumOrAPartialTitleIsRejected() {
        assertNull(pick("Dangerous", "Ariana Grande"))
        assertNull(pick("Dangerous Woman", "Michael Jackson"))
        assertNull(pick("Bad", "Michael Jackson"))
    }
}
