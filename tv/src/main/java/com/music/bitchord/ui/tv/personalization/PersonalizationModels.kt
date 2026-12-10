package com.music.bitchord.ui.tv.personalization


enum class AppThemeOption(
    val id: String,
    val title: String,
    val description: String,
) {
    DYNAMIC_ARTWORK(
        id = "dynamic_artwork",
        title = "Artwork",
        description = "Dark, softly tinted by the artwork of what's playing.",
    ),
    MIDNIGHT(
        id = "midnight",
        title = "Midnight",
        description = "A deep navy background.",
    ),
    PURE_BLACK(
        id = "pure_black",
        title = "Pure Black",
        description = "True black, for OLED screens.",
    );

    companion object {
        fun fromId(id: String?): AppThemeOption = when (id?.lowercase()) {
            "midnight" -> MIDNIGHT
            "pure_black", "oled" -> PURE_BLACK
            else -> DYNAMIC_ARTWORK
        }
    }
}
