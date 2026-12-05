package com.music.bitchord

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class CredentialBackupPolicyTest {

    private fun rules(path: String): String = File("src/main/res/xml/$path").readText()

    /** Every credential or Keystore-bound store, and party session state. */
    private val excluded = listOf(
        "bitchord_auth.xml",
        "bitchord_auth_plain.xml",
        "bitchord_sources.xml",
        "bitchord_sources_plain.xml",
        "bitchord_listen_together.xml",
        "bitchord_party_secret.xml",
        "bitchord_party_secret_plain.xml",
    )

    @Test
    fun `credentials and party session state are excluded from backups`() {
        val backup = rules("backup_rules.xml")
        excluded.forEach { name -> assertTrue("$name missing from backup_rules", backup.contains(name)) }
    }

    @Test
    fun `legacy and current extraction rules exclude credentials and party state`() {
        val extraction = rules("data_extraction_rules.xml")
        excluded.forEach { name -> assertTrue("$name missing from data_extraction_rules", extraction.contains(name)) }
    }

    @Test
    fun `this phone's own listening history stays in backup`() {
        // Replay's Drive sync is opt-in, so for most listeners Android's backup
        // is what carries their history to a new phone. Only the peers' copies
        // and what was last uploaded are excluded: Drive gives those back.
        listOf("backup_rules.xml", "data_extraction_rules.xml").forEach { file ->
            assertFalse("own listening history must stay in $file", rules(file).contains("path=\"listening\""))
        }
    }

    @Test
    fun `settings stay in backup now that their credentials live in AuthStore`() {
        listOf("backup_rules.xml", "data_extraction_rules.xml").forEach { file ->
            assertFalse("bitchord_settings.xml must stay in $file", rules(file).contains("bitchord_settings.xml"))
        }
    }

    @Test
    fun `private download directories are excluded from backups`() {
        val dirs = listOf("downloads/", "offline-hls/", "download-artwork/")
        listOf("backup_rules.xml", "data_extraction_rules.xml").forEach { file ->
            val content = rules(file)
            dirs.forEach { dir ->
                assertTrue("$dir missing from $file", content.contains("path=\"$dir\""))
            }
        }
    }
}
