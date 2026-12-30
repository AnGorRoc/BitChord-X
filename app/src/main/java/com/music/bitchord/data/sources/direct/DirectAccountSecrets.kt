package com.music.bitchord.data.sources.direct

import android.content.Context
import android.content.SharedPreferences
import com.music.bitchord.auth.EncryptedPrefs

/**
 * Encrypted credential storage for direct account providers (Deezer ARL,
 * Qobuz user token, Tidal refresh token), keyed by [SourceConfig.id].
 */
object DirectAccountSecrets {
    private var prefs: SharedPreferences? = null

    fun init(context: Context) {
        if (prefs == null) {
            prefs = EncryptedPrefs.open(
                context,
                "bitchord_direct_accounts",
                "bitchord_direct_accounts_plain",
            )
        }
    }

    fun put(configId: String, secret: String) {
        val cleaned = secret.trim()
        prefs?.edit()?.apply {
            if (cleaned.isEmpty()) remove(keyFor(configId)) else putString(keyFor(configId), cleaned)
            apply()
        }
    }

    fun get(configId: String): String? =
        prefs?.getString(keyFor(configId), null)?.trim()?.takeIf { it.isNotEmpty() }

    fun has(configId: String): Boolean = get(configId) != null

    fun remove(configId: String) {
        prefs?.edit()?.remove(keyFor(configId))?.apply()
    }

    private fun keyFor(configId: String): String = "secret_$configId"
}
