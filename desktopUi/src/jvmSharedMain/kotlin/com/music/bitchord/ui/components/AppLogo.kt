package com.music.bitchord.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.music.bitchord.ui.icons.BitChordLogoMark
import com.music.bitchord.ui.icons.BitChordWordmark
import com.music.bitchord.ui.icons.LocalArtistIconColor

/**
 * Desktop logo lockup matching BitChord-PC (`LogoMark.tsx` + `Sidebar.tsx`):
 * monochrome vector wave glyph + bold "BitChord" typography (no bitmap sampling of `app_logo.png`).
 */
@Composable
fun AppLogo(
    modifier: Modifier = Modifier,
    markOnly: Boolean = false,
    wordColor: Color = MaterialTheme.colorScheme.onBackground,
    contentDescription: String? = null,
) {
    val semModifier = if (contentDescription != null) {
        modifier.semantics { this.contentDescription = contentDescription }
    } else {
        modifier
    }
    val markColor = LocalArtistIconColor.current ?: wordColor
    if (markOnly) {
        BitChordLogoMark(width = 22.dp, tint = markColor, modifier = semModifier)
    } else {
        BitChordWordmark(wordColor = wordColor, markColor = markColor, markWidth = 22.dp, modifier = semModifier)
    }
}
