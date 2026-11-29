package com.music.bitchord

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class CredentialBackupPolicyTest {

    private fun rules(path: String): String = File("src/main/res/xml/$path").readText()

    /** Every credential or Keystore-bound store, party session state, and listening history. */
    private val excluded = listOf(
        "bitchord_auth.xml",
        "bitchord_auth_plain.xml",
        "bitchord_sources.xml",
        "bitchord_sources_plain.xml",
        "bitchord_listen_together.xml",
        "bitchord_party_secret.xml",
        "bitchord_party_secret_plain.xml",
        "listening",
    )

    @Test
    fun `credentials, party session state, and listening history are excluded from backups`() {
        val backup = rules("backup_rules.xml")
        excluded.forEach { name -> assertTrue("$name missing from backup_rules", backup.contains(name)) }
    }

    @Test
    fun `legacy and current extraction rules exclude credentials and party state`() {
        val extraction = rules("data_extraction_rules.xml")
        excluded.forEach { name -> assertTrue("$name missing from data_extraction_rules", extraction.contains(name)) }
    }

    @Test
    fun `settings stay in backup now that their credentials live in AuthStore`() {
        listOf("backup_rules.xml", "data_extraction_rules.xml").forEach { file ->
            assertFalse("bitchord_settings.xml must stay in $file", rules(file).contains("bitchord_settings.xml"))
        }
    }
}
