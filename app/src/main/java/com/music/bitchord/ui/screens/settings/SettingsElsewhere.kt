package com.music.bitchord.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.music.bitchord.R
import com.music.bitchord.ui.icons.SfIcons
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
 * "Looking for something else?" at the foot of a settings page: [current]'s
 * three [neighbours], each a tap away. Set apart from the cards above it by a
 * wash of the logo's red, kept as quiet as the grey around it.
 */
@Composable
internal fun SettingsElsewhereCard(current: SettingsCategory, onOpen: (SettingsCategory) -> Unit) {
    val page = MaterialTheme.colorScheme.background
    val dark = page.luminance() < 0.5f
    val plainPage = cardSurfaceOrNull() == null
    val wash = when {
        plainPage && page == Color.Black -> ElsewhereNight
        plainPage && page == Color.White -> ElsewhereDay
        // Any other page: the same film of red, laid over that page's own card.
        else -> LogoRed.copy(alpha = if (dark) 0.14f else 0.075f).compositeOver(cardSurface())
    }
    val glyph = if (dark) LogoRedLight else LogoRed

    Spacer(Modifier.height(34.dp))
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = GROUP_INSET)
            .clip(GroupShape)
            .background(wash),
    ) {
        Row(
            modifier = Modifier.padding(start = ROW_INSET, end = ROW_INSET, top = 16.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                SfIcons.Question,
                contentDescription = null,
                tint = glyph,
                modifier = Modifier.size(ICON_SIZE),
            )
            Spacer(Modifier.width(ICON_GAP))
            Column {
                Text(
                    text = stringResource(R.string.settings_elsewhere_title),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = stringResource(R.string.settings_elsewhere_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        current.neighbours.forEach { category ->
            HorizontalDivider(
                modifier = Modifier.padding(start = TEXT_INSET),
                thickness = 0.5.dp,
                color = glyph.copy(alpha = if (dark) 0.22f else 0.16f),
            )
            val preview = category.preview.map { stringResource(it).withoutTag() }
            SettingsRow(
                title = stringResource(category.title),
                subtitle = preview.takeIf { it.isNotEmpty() }?.joinToString(" · "),
                subtitleMaxLines = 1,
                iconContent = {
                    Icon(
                        category.icon,
                        contentDescription = null,
                        tint = glyph,
                        modifier = Modifier.size(ICON_SIZE),
                    )
                },
                onClick = { onOpen(category) },
            )
        }
    }
    Spacer(Modifier.height(8.dp))
}

/** The logo's deep stop, #FA233B: the warm, orange-leaning end of its red. */
private val LogoRed = Color(0xFFFA233B)

/** The logo's light stop, #FB5C74, for glyphs on the night wash where the deep red sinks. */
private val LogoRedLight = Color(0xFFFB5C74)

/**
 * The night wash, worked out by hand rather than left to an alpha: [LogoRed]
 * at 16% over a step below the card grey (#121214), which lands at a relative
 * luminance of 0.0142 against the card's 0.0117 (#1C1C1E). Matched outright
 * the red read as dried blood; this hair above it reads as the same grey seen
 * through red glass. Solid, so nothing behind it shows through.
 */
private val ElsewhereNight = Color(0xFF37151A)

/**
 * The day wash: [LogoRed] at 7.5% over white, luminance 0.889 against the
 * card's 0.891 (#F2F2F7) — as far from the page as a card is, only warm.
 */
private val ElsewhereDay = Color(0xFFFFEEF0)
