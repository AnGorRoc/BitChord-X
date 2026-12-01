package com.music.bitchord.data.listentogether

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class PartyPseudonymsTest {
    @Test
    fun oneServerSeesTheSameIdHoweverItsAddressIsWritten() {
        val first = PartyPseudonyms.derive("secret", "https://parties.example", "user:a:profile")
        val second = PartyPseudonyms.derive("secret", "HTTPS://Parties.Example:443/", "user:a:profile")
        assertEquals(first, second)
    }

    @Test
    fun twoServersCannotMatchUpTheSameListener() {
        val a = PartyPseudonyms.derive("secret", "https://a.example", "user:a:profile")
        val b = PartyPseudonyms.derive("secret", "https://b.example", "user:a:profile")
        assertNotEquals(a, b)
    }

    @Test
    fun differentAccountsStayApartOnOneServer() {
        val a = PartyPseudonyms.derive("secret", "https://a.example", "user:a:profile")
        val b = PartyPseudonyms.derive("secret", "https://a.example", "user:b:profile")
        assertNotEquals(a, b)
    }

    @Test
    fun anotherDevicesSecretGivesAnotherId() {
        val a = PartyPseudonyms.derive("one", "https://a.example", "device:install")
        val b = PartyPseudonyms.derive("two", "https://a.example", "device:install")
        assertNotEquals(a, b)
    }

    @Test
    fun theServerAndSubjectCannotBeShiftedIntoEachOther() {
        val a = PartyPseudonyms.derive("secret", "https://a.example/x", "y")
        val b = PartyPseudonyms.derive("secret", "https://a.example", "/xy")
        assertNotEquals(a, b)
    }

    @Test
    fun theIdFitsTheThirtyTwoCharacterWireField() {
        val value = PartyPseudonyms.derive("secret", "https://a.example", "device:install")
        assertEquals(32, value.length)
        assert(value.all { it in "0123456789abcdef" })
    }
}
