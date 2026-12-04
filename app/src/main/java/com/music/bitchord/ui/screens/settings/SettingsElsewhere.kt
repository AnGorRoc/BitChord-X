package com.music.bitchord.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.music.bitchord.R
import com.music.bitchord.ui.theme.cardSurface
import com.music.bitchord.ui.theme.cardSurfaceOrNull

/**
 * The pages a person who opened this one may have meant instead: three
 * neighbours each, for when the setting they came for isn't here.
 */
internal val SettingsCategory.neighbours: List<SettingsCategory>
    get() = when (this) {
        SettingsCategory.AUDIO_QUALITY -> listOf(SettingsCategory.DOWNLOADS, SettingsCategory.OUTPUT, SettingsCategory.STORAGE)
        SettingsCategory.PLAYBACK -> listOf(SettingsCategory.SOUND, SettingsCategory.AUDIO_QUALITY, SettingsCategory.PLAYER)
        SettingsCategory.SOUND -> listOf(SettingsCategory.PLAYBACK, SettingsCategory.OUTPUT, SettingsCategory.AUDIO_QUALITY)
        SettingsCategory.OUTPUT -> listOf(SettingsCategory.SOUND, SettingsCategory.AUDIO_QUALITY, SettingsCategory.PLAYBACK)
        SettingsCategory.APPEARANCE -> listOf(SettingsCategory.PLAYER, SettingsCategory.EFFECTS_PERFORMANCE, SettingsCategory.LYRICS)
        SettingsCategory.PLAYER -> listOf(SettingsCategory.APPEARANCE, SettingsCategory.LYRICS, SettingsCategory.EFFECTS_PERFORMANCE)
        SettingsCategory.LYRICS -> listOf(SettingsCategory.PLAYER, SettingsCategory.LANGUAGE, SettingsCategory.APPEARANCE)
        SettingsCategory.EFFECTS_PERFORMANCE -> listOf(SettingsCategory.APPEARANCE, SettingsCategory.PLAYER, SettingsCategory.ADVANCED)
        SettingsCategory.CONTENT_PREFERENCES -> listOf(SettingsCategory.PLAYBACK, SettingsCategory.LOCAL_MUSIC, SettingsCategory.PRIVACY_DATA)
        SettingsCategory.DOWNLOADS -> listOf(SettingsCategory.STORAGE, SettingsCategory.AUDIO_QUALITY, SettingsCategory.LOCAL_MUSIC)
        SettingsCategory.LOCAL_MUSIC -> listOf(SettingsCategory.DOWNLOADS, SettingsCategory.STORAGE, SettingsCategory.CONTENT_PREFERENCES)
        SettingsCategory.STORAGE -> listOf(SettingsCategory.DOWNLOADS, SettingsCategory.PRIVACY_DATA, SettingsCategory.LOCAL_MUSIC)
        SettingsCategory.PRIVACY_DATA -> listOf(SettingsCategory.STORAGE, SettingsCategory.CONTENT_PREFERENCES, SettingsCategory.ADVANCED)
        SettingsCategory.LANGUAGE -> listOf(SettingsCategory.LYRICS, SettingsCategory.CONTENT_PREFERENCES, SettingsCategory.APPEARANCE)
        SettingsCategory.ADVANCED -> listOf(SettingsCategory.EFFECTS_PERFORMANCE, SettingsCategory.PRIVACY_DATA, SettingsCategory.STORAGE)
        SettingsCategory.ABOUT -> listOf(SettingsCategory.PRIVACY_DATA, SettingsCategory.ADVANCED, SettingsCategory.APPEARANCE)
    }


/**
 * "Looking for something else?" at the foot of a settings page, then
 * [current]'s three [neighbours] — the question first, since it says what the
 * card is for, then the pages, each just its glyph and name. A warm wash sets
 * it apart from the settings above without raising its voice.
 */
@Composable
internal fun SettingsElsewhereCard(current: SettingsCategory, onOpen: (SettingsCategory) -> Unit) {
    val page = MaterialTheme.colorScheme.background
    val plainPage = cardSurfaceOrNull() == null
    val wash = when {
        plainPage && page == Color.Black -> ElsewhereNight
        plainPage && page == Color.White -> ElsewhereDay
        // Any other page: the same warmth, laid lightly over that page's own card.
        else -> DustyCoral.copy(alpha = if (page.luminance() < 0.5f) 0.10f else 0.14f).compositeOver(cardSurface())
    }

    Spacer(Modifier.height(34.dp))
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = GROUP_INSET)
            .clip(GroupShape)
            .background(wash)
            .padding(top = 16.dp, bottom = 6.dp),
    ) {
        Text(
            text = stringResource(R.string.settings_elsewhere_title),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(start = ROW_INSET, end = ROW_INSET, bottom = 6.dp),
        )
        // Tighter than a settings row: one short list under its question,
        // not three more settings.
        current.neighbours.forEach { category ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpen(category) }
                    .padding(horizontal = ROW_INSET, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    category.icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(ICON_GAP))
                Text(
                    text = stringResource(category.title),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Chevron()
            }
        }
    }
    Spacer(Modifier.height(8.dp))
}

/**
 * The night wash, picked by hand: a coral-rose (hue 6°) greyed to 18%
 * saturation at 13% lightness — the logo's red turned toward orange and left
 * mostly grey. Relative luminance 0.0134 against the card grey's 0.0117
 * (#1C1C1E), so it sits at the same energy as the cards around it, only warm.
 */
private val ElsewhereNight = Color(0xFF271C1B)

/**
 * The day wash: the same coral (hue 10°) at 45% saturation, 95.5% lightness —
 * luminance 0.886 against the card's 0.891 (#F2F2F7).
 */
private val ElsewhereDay = Color(0xFFF9F0EE)

/** The wash's hue at full strength, for pages in a colour theme, where it is laid thinly over their card. */
private val DustyCoral = Color(0xFFD9958A)
