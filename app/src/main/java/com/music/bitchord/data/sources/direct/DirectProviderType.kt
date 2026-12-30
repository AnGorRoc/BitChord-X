package com.music.bitchord.data.sources.direct

import com.music.bitchord.data.sources.addon.AddonQualityOption

/**
 * Direct music-service providers that BitChord can connect to natively without
 * running a local HTTP bridge server.
 */
enum class DirectProviderType(
    val id: String,
    val displayName: String,
    val qualityOptions: List<AddonQualityOption>,
) {
    DEEZER(
        id = "deezer",
        displayName = "Deezer",
        qualityOptions = listOf(
            AddonQualityOption("lossless", "Lossless (FLAC where available)"),
            AddonQualityOption("high", "High (MP3 320)"),
            AddonQualityOption("low", "Data saver (MP3 128)"),
        ),
    ),
    QOBUZ(
        id = "qobuz",
        displayName = "Qobuz",
        qualityOptions = listOf(
            AddonQualityOption("hires", "Hi-Res (24-bit FLAC)"),
            AddonQualityOption("lossless", "Lossless (CD 16-bit)"),
        ),
    ),
    TIDAL(
        id = "tidal",
        displayName = "Tidal",
        qualityOptions = listOf(
            AddonQualityOption("hires", "Hi-Res (24-bit FLAC)"),
            AddonQualityOption("lossless", "Lossless (CD FLAC)"),
            AddonQualityOption("high", "High (AAC 320)"),
            AddonQualityOption("low", "Data saver (AAC 96)"),
        ),
    ),
    ;

    companion object {
        fun fromId(raw: String?): DirectProviderType? =
            entries.firstOrNull { it.id.equals(raw?.trim(), ignoreCase = true) }
    }
}

data class DirectAccountInfo(
    val displayName: String? = null,
    val plan: String? = null,
    val country: String? = null,
    val qualitySummary: String? = null,
)
