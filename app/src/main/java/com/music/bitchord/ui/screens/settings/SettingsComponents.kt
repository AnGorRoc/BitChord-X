package com.music.bitchord.ui.screens

import android.content.Context
import android.content.Intent
import android.media.audiofx.AudioEffect
import android.os.Build
import android.widget.Toast
import androidx.annotation.StringRes
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.currentCompositeKeyHash
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import com.music.bitchord.R
import com.music.bitchord.data.model.Account
import com.music.bitchord.data.settings.AppFont
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.data.settings.AudioQuality
import com.music.bitchord.data.settings.AutomixPerformanceMode
import com.music.bitchord.data.settings.BitPerfectMode
import com.music.bitchord.data.settings.DownloadQuality
import com.music.bitchord.data.settings.LosslessCacheLevel
import com.music.bitchord.data.settings.PlayerTheme
import com.music.bitchord.data.settings.SongSwipeAction
import com.music.bitchord.data.settings.ThemeMode
import com.music.bitchord.playback.audio.bitperfect.BitPerfectOutput
import com.music.bitchord.ui.components.IosSwitch
import com.music.bitchord.ui.components.PillSegmentedControl
import com.music.bitchord.ui.components.thumbnailBorder
import com.music.bitchord.ui.icons.SfIcons
import com.music.bitchord.ui.components.SwipeActionColors
import java.util.Locale
import kotlin.math.abs

/**
 * Hands the device's own effect panel this app's audio session.
 *
 * Shared with [EqualizerScreen], which offers the same escape hatch a second
 * time next to the equaliser it might be an alternative to.
 */
internal fun openEqualizer(context: Context, sessionId: Int) {
    val intent = Intent(AudioEffect.ACTION_DISPLAY_AUDIO_EFFECT_CONTROL_PANEL).apply {
        putExtra(AudioEffect.EXTRA_AUDIO_SESSION, sessionId)
        putExtra(AudioEffect.EXTRA_PACKAGE_NAME, context.packageName)
        putExtra(AudioEffect.EXTRA_CONTENT_TYPE, AudioEffect.CONTENT_TYPE_MUSIC)
    }
    runCatching { context.startActivity(intent) }.onFailure {
        Toast.makeText(context, context.getString(R.string.no_equalizer), Toast.LENGTH_SHORT).show()
    }
}

/** "3 months of listening" — the unit a backup is actually measured in. */
internal fun Context.countOfMonths(months: Int): String = if (months == 0) {
    getString(R.string.no_listening_history)
} else {
    resources.getQuantityString(R.plurals.listening_month_count, months, months)
}

/** Above this, the cache limit slider's subtitle warns rather than reassures. */
internal const val CACHE_WARNING_MB = 3072

/** Each discrete step on the cache-limit slider: exactly 512 MB. */
internal const val CACHE_STEP_MB = 512

/**
 * Where the cache limit slider's "Unlimited" stop sits: one 512MB step past
 * [AppSettings.MAX_CACHE_LIMIT_BYTES], so the fixed sizes keep their positions.
 */
internal const val CACHE_UNLIMITED_STOP_MB = 10 * 1024 + 512

/** "512 MB", "2 GB", "2.5 GB" — whichever reads more naturally at that size. */
internal fun formatCacheSize(mb: Int): String {
    if (mb < 1024) return "$mb MB"
    val gb = mb / 1024f
    return if (gb == gb.toInt().toFloat()) "${gb.toInt()} GB" else "%.1f GB".format(Locale.ROOT, gb)
}

@Composable
internal fun AudioQuality.localizedLabel(): String = stringResource(
    when (this) {
        AudioQuality.LOW -> R.string.low
        AudioQuality.MEDIUM -> R.string.medium
        AudioQuality.HIGH -> R.string.high
        AudioQuality.LOSSLESS -> R.string.lossless
    },
)

@Composable
internal fun DownloadQuality.localizedLabel(): String = stringResource(
    when (this) {
        DownloadQuality.STANDARD -> R.string.standard
        DownloadQuality.HIGH -> R.string.high
        DownloadQuality.LOSSLESS -> R.string.lossless
    },
)

@Composable
internal fun ThemeMode.localizedLabel(): String = stringResource(
    when (this) {
        ThemeMode.SYSTEM -> R.string.system
        ThemeMode.LIGHT -> R.string.light
        ThemeMode.DARK -> R.string.dark
    },
)

@Composable
internal fun PlayerTheme.localizedLabel(): String = stringResource(
    when (this) {
        PlayerTheme.DEFAULT -> R.string.player_theme_default
        PlayerTheme.LEGACY -> R.string.player_theme_legacy
        PlayerTheme.SIMPLE -> R.string.player_theme_simple
    },
)

@Composable
internal fun PlayerTheme.description(): String = stringResource(
    when (this) {
        PlayerTheme.DEFAULT -> R.string.player_theme_default_subtitle
        PlayerTheme.LEGACY -> R.string.player_theme_legacy_subtitle
        PlayerTheme.SIMPLE -> R.string.player_theme_simple_subtitle
    },
)

@Composable
internal fun AppFont.localizedLabel(): String = stringResource(
    when (this) {
        AppFont.DEFAULT -> R.string.font_default
        AppFont.LEGACY -> R.string.font_legacy
    },
)

/** The typeface each [AppFont] sets, named under its label. */
@Composable
internal fun AppFont.description(): String = stringResource(
    when (this) {
        AppFont.DEFAULT -> R.string.font_default_subtitle
        AppFont.LEGACY -> R.string.font_legacy_subtitle
    },
)

@Composable
internal fun AutomixPerformanceMode.localizedLabel(): String = stringResource(
    when (this) {
        AutomixPerformanceMode.EFFICIENT -> R.string.automix_mode_efficient
        AutomixPerformanceMode.BALANCED -> R.string.automix_mode_balanced
        AutomixPerformanceMode.PERFORMANCE -> R.string.automix_mode_performance
    },
)

@Composable
internal fun LosslessCacheLevel.localizedLabel(): String = stringResource(
    when (this) {
        LosslessCacheLevel.OFF -> R.string.off
        LosslessCacheLevel.CD -> R.string.lossless_cache_cd
        LosslessCacheLevel.ALL -> R.string.lossless_cache_hires
    },
)

@Composable
internal fun LosslessCacheLevel.localizedDetail(): String = stringResource(
    when (this) {
        LosslessCacheLevel.OFF -> R.string.lossless_cache_off_detail
        LosslessCacheLevel.CD -> R.string.lossless_cache_cd_detail
        LosslessCacheLevel.ALL -> R.string.lossless_cache_hires_detail
    },
)

@Composable
internal fun BitPerfectMode.localizedLabel(): String = stringResource(
    when (this) {
        BitPerfectMode.OFF -> R.string.off
        BitPerfectMode.USB_ANDROID -> R.string.bit_perfect_mode_usb_android
        BitPerfectMode.DAP_EXCLUSIVE -> R.string.bit_perfect_mode_dap_exclusive
        BitPerfectMode.USB_DIRECT -> R.string.bit_perfect_mode_usb_direct
    },
)

/** Whether this phone can use [this] at all, independent of what is plugged in. */
internal val BitPerfectMode.isSupported: Boolean
    get() = when (this) {
        BitPerfectMode.OFF -> true
        BitPerfectMode.USB_ANDROID -> Build.VERSION.SDK_INT >= 34
        BitPerfectMode.DAP_EXCLUSIVE -> Build.VERSION.SDK_INT >= 27
        BitPerfectMode.USB_DIRECT -> true
    }

@Composable
internal fun BitPerfectMode.description(): String = stringResource(
    when {
        this == BitPerfectMode.USB_ANDROID && !isSupported -> R.string.bit_perfect_requires_android_14
        this == BitPerfectMode.DAP_EXCLUSIVE && !isSupported -> R.string.bit_perfect_requires_android_8_1
        this == BitPerfectMode.OFF -> R.string.bit_perfect_mode_off_subtitle
        this == BitPerfectMode.USB_ANDROID -> R.string.bit_perfect_mode_usb_android_subtitle
        this == BitPerfectMode.USB_DIRECT -> R.string.bit_perfect_mode_usb_direct_subtitle
        else -> R.string.bit_perfect_mode_dap_exclusive_subtitle
    },
)

/**
 * What the exclusive output is doing now, rather than what was asked of it:
 * a mode can be on while the playing track still goes through the mixer.
 */
@Composable
internal fun bitPerfectSubtitle(mode: BitPerfectMode, status: BitPerfectOutput.Status): String = when {
    mode == BitPerfectMode.OFF || !mode.isSupported -> mode.description()
    status.active && status.dacLimited -> stringResource(
        R.string.bit_perfect_status_dac_limited,
        status.deviceName.orEmpty(),
        "%.1f".format(status.sampleRateHz / 1000.0),
        status.outputBits,
    )
    status.active && !status.exact -> stringResource(
        R.string.bit_perfect_status_inexact,
        status.deviceName.orEmpty(),
    )
    status.active -> stringResource(
        R.string.bit_perfect_status_active,
        status.deviceName.orEmpty(),
        "%.1f".format(status.sampleRateHz / 1000.0),
        status.outputBits,
    )
    status.fallbackReason != null -> stringResource(R.string.bit_perfect_status_unavailable, status.fallbackReason)
    else -> stringResource(R.string.bit_perfect_status_waiting)
}

/** Who you're signed in as, straight from YouTube Music's account menu. */
@Composable
internal fun AccountCard(
    signedIn: Boolean,
    account: Account?,
    onSignIn: () -> Unit,
    onClick: (() -> Unit)? = null,
    /** Sits inside a [SettingsGroup] that already supplies the card, so draws none of its own. */
    grouped: Boolean = false,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (grouped) {
                    Modifier
                } else {
                    Modifier
                        .padding(horizontal = GROUP_INSET)
                        .clip(GroupShape)
                        .background(com.music.bitchord.ui.theme.cardSurface())
                },
            )
            .then(
                when {
                    signedIn && onClick != null -> Modifier.clickable(onClick = onClick)
                    !signedIn -> Modifier.clickable(onClick = onSignIn)
                    else -> Modifier
                },
            )
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (account?.thumbnailUrl != null) {
            val context = LocalContext.current
            val request = remember(account.thumbnailUrl) {
                ImageRequest.Builder(context)
                    .data(account.thumbnailUrl)
                    .memoryCachePolicy(CachePolicy.ENABLED)
                    .diskCachePolicy(CachePolicy.ENABLED)
                    .networkCachePolicy(CachePolicy.ENABLED)
                    .build()
            }
            AsyncImage(
                model = request,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(52.dp).clip(CircleShape).thumbnailBorder(CircleShape),
            )
        } else {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.outline),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    SfIcons.Person,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            val configuredName = com.music.bitchord.data.settings.AppSettings.userName.collectAsStateWithLifecycle().value.trim().takeIf { it.isNotBlank() }
            val resolvedName = configuredName
                ?: account?.name?.trim()?.takeIf { it.isNotBlank() }
                ?: stringResource(R.string.default_user_name)
            Text(
                text = resolvedName,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = account?.email?.takeIf { it.isNotBlank() }
                    ?: stringResource(
                        if (signedIn) R.string.youtube_music_account else R.string.tap_to_sign_in_google,
                    ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (!signedIn) {
            Spacer(Modifier.width(8.dp))
            Chevron()
        }
    }
}

/**
 * A setting the bit-perfect output bypasses, faded and closed to touch while
 * that output is ready. With the mode on but its DAC unplugged the setting
 * works, and looks it.
 */
@Composable
internal fun BypassedByBitPerfect(bypassed: Boolean, content: @Composable () -> Unit) {
    val alpha by animateFloatAsState(
        targetValue = if (bypassed) 0.38f else 1f,
        animationSpec = tween(240),
        label = "bypassed",
    )
    Column(
        Modifier
            .alpha(alpha)
            .then(
                if (bypassed) {
                    Modifier.pointerInput(Unit) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial).consume()
                            var sideways: Boolean? = null
                            var travel = Offset.Zero
                            do {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                event.changes.forEach { change ->
                                    when {
                                        change.changedToUpIgnoreConsumed() -> change.consume()
                                        change.positionChanged() -> {
                                            travel += change.positionChange()
                                            if (sideways == null && travel.getDistance() > viewConfiguration.touchSlop / 2) {
                                                sideways = abs(travel.x) > abs(travel.y)
                                            }
                                            if (sideways == true) change.consume()
                                        }
                                    }
                                }
                            } while (event.changes.any { it.pressed })
                        }
                    }
                } else {
                    Modifier
                },
            ),
    ) {
        content()
    }
}

// ---- Building blocks --------------------------------------------------------

internal val GroupShape = RoundedCornerShape(14.dp)
internal val GROUP_INSET = 16.dp
internal val ROW_INSET = 16.dp
internal val ICON_SIZE = 22.dp
internal val ICON_GAP = 14.dp

/** Where a row's text starts — dividers are inset to match, as on iOS. */
internal val TEXT_INSET = ROW_INSET + ICON_SIZE + ICON_GAP

/**
 * What is typed into the field under the Settings title, how it is read (see
 * [SettingsQuery]), and how much of the screen has answered to it.
 */
internal class SettingsSearch(
    val query: SettingsQuery,
    /** Drawing one category's page rather than the main one: its top bar names it. */
    val inPage: Boolean = false,
) {
    constructor(text: String, inPage: Boolean = false) : this(SettingsQuery(text), inPage)

    /** Something has been typed: groups say where they live and light up what matched. */
    val active: Boolean get() = !query.isEmpty

    /**
     * Rows shown per group, keyed by the group's place in the composition so
     * a group drawn again on its own replaces its count rather than adding to it.
     */
    private val shown = HashMap<Int, Int>()

    val anyMatch: Boolean get() = shown.values.any { it > 0 }

    /** How many rows the search turned up, across every group drawn. */
    val resultCount: Int get() = shown.values.sum()

    fun matches(vararg keywords: String?): Boolean = query.matches(*keywords)

    fun record(group: Int, rows: Int) {
        shown[group] = rows
    }
}

/**
 * The category the groups being drawn belong to, so a search result can say
 * where it lives and take you there. Null outside any category.
 */
internal class SettingsCategoryContext(val category: SettingsCategory, val onOpen: (SettingsCategory) -> Unit)

internal val LocalSettingsCategory = staticCompositionLocalOf<SettingsCategoryContext?> { null }

/** The search the rows being drawn answered, for their titles to light up; null when not searching. */
internal val LocalSettingsHighlight = staticCompositionLocalOf<SettingsQuery?> { null }

/**
 * [text] with the parts the current search matched picked out in the accent
 * colour, or plain when nothing is being searched.
 */
@Composable
internal fun highlighted(text: String): AnnotatedString {
    val query = LocalSettingsHighlight.current ?: return AnnotatedString(text)
    val accent = MaterialTheme.colorScheme.primary
    return remember(text, query, accent) {
        val ranges = query.highlights(text)
        if (ranges.isEmpty()) {
            AnnotatedString(text)
        } else {
            buildAnnotatedString {
                append(text)
                val style = SpanStyle(
                    color = accent,
                    fontWeight = FontWeight.SemiBold,
                    background = accent.copy(alpha = 0.14f),
                )
                ranges.forEach { addStyle(style, it.first, (it.last + 1).coerceAtMost(text.length)) }
            }
        }
    }
}

/** Collects the rows of one group that survived the search. */
internal class SettingsGroupScope(
    private val search: SettingsSearch,
    private val header: String?,
    /** The name of the category the group sits in, which a search may also name. */
    private val category: String? = null,
) {
    class Entry(
        val divided: Boolean,
        val visible: Boolean,
        val content: @Composable () -> Unit,
    )

    val entries = mutableListOf<Entry>()

    fun row(
        vararg keywords: String?,
        divided: Boolean = true,
        visible: Boolean = true,
        content: @Composable () -> Unit,
    ) {
        if (search.matches(*keywords, header, category)) entries += Entry(divided, visible, content)
    }
}

@Composable
internal inline fun SearchableSettingsGroup(
    search: SettingsSearch,
    header: String? = null,
    footer: String? = null,
    topSpacing: Dp? = null,
    content: @Composable SettingsGroupScope.() -> Unit,
) {
    val categoryContext = LocalSettingsCategory.current
    val categoryTitle = categoryContext?.let { stringResource(it.category.title) }
    val scope = SettingsGroupScope(search, header, categoryTitle)
    scope.content()
    val groupKey = currentCompositeKeyHash
    search.record(groupKey, scope.entries.count { it.visible })
    if (scope.entries.isEmpty()) return
    val inPageHeader = header != null && search.inPage
    // A search result names where it lives — "Category › Group" — and a tap
    // there opens that page, with everything around the match.
    val breadcrumb = search.active && !search.inPage && categoryTitle != null
    val shownHeader = when {
        inPageHeader -> null
        breadcrumb && header != null && !header.equals(categoryTitle, ignoreCase = true) -> "$categoryTitle › $header"
        breadcrumb -> categoryTitle
        else -> header
    }
    val resolvedTopSpacing = topSpacing ?: if (inPageHeader) 0.dp else 26.dp
    SettingsGroup(
        header = shownHeader,
        footer = footer,
        topSpacing = resolvedTopSpacing,
        onHeaderClick = if (breadcrumb) {
            { categoryContext.onOpen(categoryContext.category) }
        } else {
            null
        },
    ) {
        CompositionLocalProvider(LocalSettingsHighlight provides search.query.takeIf { search.active }) {
            scope.entries.forEachIndexed { index, entry ->
                val hasVisibleBefore = scope.entries.take(index).any { it.visible }
                AnimatedVisibility(
                    visible = entry.visible,
                    enter = fadeIn(tween(220)) + expandVertically(
                        spring(
                            dampingRatio = 0.82f,
                            stiffness = Spring.StiffnessMediumLow,
                        ),
                    ),
                    exit = fadeOut(tween(180)) + shrinkVertically(
                        spring(
                            dampingRatio = 0.82f,
                            stiffness = Spring.StiffnessMediumLow,
                        ),
                    ),
                ) {
                    Column {
                        when {
                            hasVisibleBefore && entry.divided -> RowDivider()
                            !hasVisibleBefore && !entry.divided -> Spacer(Modifier.height(10.dp))
                        }
                        CompositionLocalProvider(LocalSubRowStandalone provides entry.divided) {
                            entry.content()
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun SettingsPageTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.displayLarge,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 14.dp),
    )
}

/**
 * One inset card of rows, with an uppercase header above and an optional
 * plain-language [footer] below. Rows are separated by [RowDivider].
 */
@Composable
internal fun SettingsGroup(
    header: String? = null,
    footer: String? = null,
    /** Room above the card, where there is no [header] to provide it. */
    topSpacing: Dp = 26.dp,
    /** Makes the [header] a link: drawn in the accent colour with a chevron after it. */
    onHeaderClick: (() -> Unit)? = null,
    /** Optional trailing control aligned with [header] (for example, an info icon). */
    headerAction: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    if (header != null && onHeaderClick != null) {
        Row(
            modifier = Modifier
                .padding(start = GROUP_INSET, end = GROUP_INSET, top = 20.dp, bottom = 2.dp)
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onHeaderClick)
                .padding(start = 4.dp, end = 2.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = header.uppercase(Locale.ROOT),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            Icon(
                SfIcons.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(14.dp),
            )
        }
    } else if (header != null && headerAction != null) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = GROUP_INSET + 4.dp,
                    end = GROUP_INSET,
                    top = 22.dp,
                    bottom = 4.dp,
                ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = header.uppercase(Locale.ROOT),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            headerAction()
        }
    } else if (header != null) {
        Text(
            text = header.uppercase(Locale.ROOT),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(
                start = GROUP_INSET + 4.dp,
                end = GROUP_INSET,
                top = 26.dp,
                bottom = 8.dp,
            ),
        )
    } else {
        Spacer(Modifier.height(topSpacing))
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = GROUP_INSET)
            .clip(GroupShape)
            .background(com.music.bitchord.ui.theme.cardSurface())
            .animateContentSize(
                animationSpec = spring(
                    dampingRatio = 0.82f,
                    stiffness = Spring.StiffnessMediumLow,
                ),
            ),
    ) {
        content()
    }
    if (footer != null) {
        Text(
            text = footer,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(
                start = GROUP_INSET + 4.dp,
                end = GROUP_INSET + 4.dp,
                top = 8.dp,
            ),
        )
    }
}

@Composable
internal fun RowDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(start = TEXT_INSET),
        thickness = 0.5.dp,
        color = MaterialTheme.colorScheme.outline,
    )
}

@Composable
internal fun SettingsRow(
    icon: ImageVector? = null,
    title: String,
    subtitle: String? = null,
    subtitleContent: (@Composable () -> Unit)? = null,
    value: String? = null,
    badge: String? = null,
    enabled: Boolean = true,
    iconPainter: Painter? = null,
    iconContent: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    subtitleMaxLines: Int = 5,
) {
    val animatedAlpha by animateFloatAsState(
        targetValue = if (enabled) 1f else 0.45f,
        animationSpec = tween(240),
        label = "settingsRowAlpha",
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null && enabled) Modifier.clickable(onClick = onClick) else Modifier)
            .alpha(animatedAlpha)
            .heightIn(min = 52.dp)
            .padding(horizontal = ROW_INSET, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (iconContent != null) {
            iconContent()
        } else if (iconPainter != null) {
            Icon(
                painter = iconPainter,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.size(ICON_SIZE),
            )
        } else if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.size(ICON_SIZE),
            )
        }
        Spacer(Modifier.width(ICON_GAP))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = highlighted(title),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (badge != null) {
                    Spacer(Modifier.width(8.dp))
                    Badge(badge)
                }
            }
            if (subtitleContent != null) {
                subtitleContent()
            } else if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = subtitleMaxLines,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        if (trailing != null) {
            trailing()
        } else if (value != null || onClick != null) {
            if (value != null) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
                Spacer(Modifier.width(4.dp))
            }
            Chevron()
        }
    }
}

/**
 * Whether the [SettingsSubRow] being drawn is a row of its own, under a
 * divider or at the top of its card, rather than hanging off the row above.
 * Set per row by [SearchableSettingsGroup], which knows which rows are divided.
 */
internal val LocalSubRowStandalone = staticCompositionLocalOf { false }

@Composable
internal fun SettingsSubRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    badge: String? = null,
    subtitle: String? = null,
    enabled: Boolean = true,
) {
    val animatedAlpha by animateFloatAsState(
        targetValue = if (enabled) 1f else 0.45f,
        animationSpec = tween(240),
        label = "settingsSubRowAlpha",
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .alpha(animatedAlpha)
            .padding(
                start = ROW_INSET,
                end = ROW_INSET,
                top = if (LocalSubRowStandalone.current) 10.dp else 0.dp,
                bottom = 10.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = highlighted(title),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (badge != null) {
                    Spacer(Modifier.width(8.dp))
                    Badge(badge)
                }
            }
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 5,
                )
            }
        }
        IosSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
        )
    }
}

/** Marks the connection whose ceiling is actually in force right now. */
@Composable
internal fun Badge(text: String) {
    Text(
        text = text.uppercase(Locale.ROOT),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .clip(RoundedCornerShape(5.dp))
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f))
            .padding(horizontal = 6.dp, vertical = 2.dp),
    )
}

internal fun SongSwipeAction.next(): SongSwipeAction = when (this) {
    SongSwipeAction.PLAY_NEXT -> SongSwipeAction.ADD_TO_QUEUE
    SongSwipeAction.ADD_TO_QUEUE -> SongSwipeAction.DISABLED
    SongSwipeAction.DISABLED -> SongSwipeAction.PLAY_NEXT
}

@Composable
internal fun SongSwipeAction.label(): String = when (this) {
    SongSwipeAction.PLAY_NEXT -> stringResource(R.string.play_next)
    SongSwipeAction.ADD_TO_QUEUE -> stringResource(R.string.add_to_queue)
    SongSwipeAction.DISABLED -> stringResource(R.string.swipe_action_disabled)
}

/** The colour a swiped row washes itself in for [this] action. */
@Composable
internal fun SongSwipeAction.accent(): Color = when (this) {
    SongSwipeAction.PLAY_NEXT -> SwipeActionColors.PlayNext
    SongSwipeAction.ADD_TO_QUEUE -> SwipeActionColors.AddToQueue
    SongSwipeAction.DISABLED -> MaterialTheme.colorScheme.onSurfaceVariant
}

/** The ⋮ menu's icon for [this] action, the one a swiped row reveals; null when it does nothing. */
internal fun SongSwipeAction.menuIcon(): ImageVector? = when (this) {
    SongSwipeAction.PLAY_NEXT -> SfIcons.PlayNext
    SongSwipeAction.ADD_TO_QUEUE -> SfIcons.PlayLast
    SongSwipeAction.DISABLED -> null
}

/**
 * A settings row's leading icon drawn the way a swiped song row shows it: the
 * action's icon in its colour, on a faint wash of the same colour. Laid out in
 * the usual icon slot, so the row's text stays aligned with its neighbours.
 */
@Composable
internal fun SwipeActionTile(icon: ImageVector, accent: Color) {
    Box(Modifier.size(ICON_SIZE), contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .requiredSize(30.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(accent.copy(alpha = 0.22f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
internal fun SwipeActionPill(action: SongSwipeAction, label: String) {
    val accent = action.accent()
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(accent.copy(alpha = 0.16f))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        action.menuIcon()?.let {
            Icon(it, contentDescription = null, tint = accent, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(5.dp))
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = accent,
        )
    }
}

@Composable
internal fun Chevron() {
    Icon(
        SfIcons.ChevronRight,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
        modifier = Modifier.size(20.dp),
    )
}

/** A continuous setting: label and current value on one line, track beneath. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SliderRow(
    icon: ImageVector,
    title: String,
    value: String,
    sliderValue: Float,
    onSliderValue: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    subtitle: String? = null,
    enabled: Boolean = true,
) {
    val animatedAlpha by animateFloatAsState(
        targetValue = if (enabled) 1f else 0.38f,
        animationSpec = tween(240),
        label = "sliderRowAlpha",
    )
    val colors = SliderDefaults.colors(
        thumbColor = MaterialTheme.colorScheme.primary,
        activeTrackColor = MaterialTheme.colorScheme.primary,
        inactiveTrackColor = MaterialTheme.colorScheme.outline,
    )
    Column(
        Modifier
            .alpha(animatedAlpha)
            .padding(start = ROW_INSET, end = ROW_INSET, top = 12.dp, bottom = 4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.size(ICON_SIZE),
            )
            Spacer(Modifier.width(ICON_GAP))
            Column(Modifier.weight(1f)) {
                Text(
                    text = highlighted(title),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Slider(
            value = sliderValue,
            onValueChange = onSliderValue,
            valueRange = valueRange,
            steps = steps,
            colors = colors,
            enabled = enabled,
            track = { state ->
                SliderDefaults.Track(
                    sliderState = state,
                    colors = colors,
                    enabled = enabled,
                    drawStopIndicator = null,
                    drawTick = { _, _ -> },
                )
            },
            modifier = Modifier.padding(start = ICON_SIZE + ICON_GAP),
        )
    }
}

/** Sign out: centered, accent-coloured, no glyph — the shape of a real one. */
@Composable
internal fun DestructiveRow(
    label: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 15.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

/**
 * Sliding pill selector, for the handful of settings with two or three states —
 * and the Search tab's source switcher. See [PillSegmentedControl].
 */
@Composable
internal fun SegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    disabled: Set<Int> = emptySet(),
) {
    val animatedAlpha by animateFloatAsState(
        targetValue = if (enabled) 1f else 0.45f,
        animationSpec = tween(240),
        label = "segmentedControlAlpha",
    )
    PillSegmentedControl(options, selectedIndex, onSelect, modifier.alpha(animatedAlpha), enabled, disabled)
}

/**
 * The families the categories are filed under on the main page, so fifteen
 * rows read as four short lists: what you hear, what you see, what is kept,
 * and the app itself.
 */
enum class SettingsCluster(@param:StringRes val title: Int) {
    LISTENING(R.string.settings_cluster_listening),
    LOOK(R.string.settings_cluster_look),
    LIBRARY(R.string.settings_cluster_library),
    SYSTEM(R.string.system),
}

/**
 * The groups of Settings that are pages of their own, in the order the main
 * page lists them — and the order a search shows its results in. Account,
 * Listen Together and quick settings aren't here: they stay on the main page.
 */
enum class SettingsCategory(@param:StringRes val title: Int, val cluster: SettingsCluster?) {
    AUDIO_QUALITY(R.string.audio_quality, SettingsCluster.LISTENING),
    PLAYBACK(R.string.playback, SettingsCluster.LISTENING),
    SOUND(R.string.settings_sound, SettingsCluster.LISTENING),
    OUTPUT(R.string.settings_output_dac, SettingsCluster.LISTENING),
    APPEARANCE(R.string.appearance, SettingsCluster.LOOK),
    PLAYER(R.string.settings_player, SettingsCluster.LOOK),
    LOCK_SCREEN(R.string.lock_screen, SettingsCluster.LOOK),
    LYRICS(R.string.settings_lyrics, SettingsCluster.LOOK),
    EFFECTS_PERFORMANCE(R.string.settings_effects_performance, SettingsCluster.LOOK),
    CONTENT_PREFERENCES(R.string.content_preferences, SettingsCluster.LIBRARY),
    DOWNLOADS(R.string.downloads, SettingsCluster.LIBRARY),
    LOCAL_MUSIC(R.string.local_music, SettingsCluster.LIBRARY),
    STORAGE(R.string.storage, SettingsCluster.LIBRARY),
    PRIVACY_DATA(R.string.settings_privacy_data, SettingsCluster.LIBRARY),
    LANGUAGE(R.string.language, SettingsCluster.SYSTEM),
    ADVANCED(R.string.advanced_options, SettingsCluster.SYSTEM),

    /** Not one of the listed categories: its own card at the foot of the main page. */
    ABOUT(R.string.about_app, null),
    ;

    val icon: ImageVector
        get() = when (this) {
            AUDIO_QUALITY -> SfIcons.GraphicEq
            APPEARANCE -> SfIcons.Appearance
            EFFECTS_PERFORMANCE -> SfIcons.Performance
            PLAYER -> SfIcons.PlayCircle
            LOCK_SCREEN -> SfIcons.Lock
            LYRICS -> SfIcons.Notes
            PLAYBACK -> SfIcons.PlaylistPlay
            SOUND -> SfIcons.Tune
            OUTPUT -> SfIcons.Usb
            CONTENT_PREFERENCES -> SfIcons.Video
            DOWNLOADS -> SfIcons.Download
            STORAGE -> SfIcons.Storage
            LOCAL_MUSIC -> SfIcons.LibraryMusic
            PRIVACY_DATA -> SfIcons.YourData
            LANGUAGE -> SfIcons.Language
            ADVANCED -> SfIcons.Advanced
            ABOUT -> SfIcons.Info
        }

    /**
     * A few of the settings inside, named under the category so the list
     * says what each page holds before it is opened. Their own titles, so
     * they read the same here as on the page.
     */
    val preview: List<Int>
        get() = when (this) {
            AUDIO_QUALITY -> listOf(R.string.on_wifi, R.string.data_saver, R.string.offline_mode)
            PLAYBACK -> listOf(R.string.crossfade, R.string.automix, R.string.skip_silence)
            SOUND -> listOf(R.string.equalizer, R.string.loudness_normalization, R.string.spatial_audio)
            OUTPUT -> listOf(R.string.bit_perfect_output, R.string.prefer_usb_dac, R.string.output_precision)
            APPEARANCE -> listOf(R.string.theme, R.string.font, R.string.app_icon)
            PLAYER -> listOf(R.string.player_theme, R.string.animated_cover_art, R.string.artist_signatures)
            LOCK_SCREEN -> listOf(R.string.lock_screen_player, R.string.lock_screen_clock, R.string.lock_screen_animated_artwork)
            LYRICS -> listOf(R.string.synced_lyrics, R.string.lyrics_sources, R.string.translation_language)
            EFFECTS_PERFORMANCE -> listOf(R.string.liquid_glass, R.string.reduce_animation, R.string.high_performance_mode)
            CONTENT_PREFERENCES -> listOf(R.string.prefer_music_only, R.string.hide_recents, R.string.hide_top_picks)
            DOWNLOADS -> listOf(R.string.download_quality, R.string.download_wifi_only, R.string.download_liked_songs)
            LOCAL_MUSIC -> listOf(R.string.local_music_folder, R.string.filter_non_music_audio)
            STORAGE -> listOf(R.string.song_cache_limit, R.string.lossless_cache, R.string.clear_image_cache)
            PRIVACY_DATA -> listOf(R.string.drive_backup_title, R.string.export_data, R.string.replay)
            LANGUAGE -> listOf(R.string.app_language)
            ADVANCED -> listOf(R.string.smart_version_alignment, R.string.show_best_part, R.string.show_nerd_stats)
            ABOUT -> emptyList()
        }
}

/** The settings whose options are a page of their own — see [SettingsChoicePage]. */
enum class SettingsChoiceKind(@param:StringRes val title: Int) {
    AUDIO_QUALITY_WIFI(R.string.on_wifi),
    AUDIO_QUALITY_CELLULAR(R.string.on_mobile_data),
    DOWNLOAD_QUALITY(R.string.download_quality),
    AUTOMIX_PERFORMANCE(R.string.automix_performance),
    BIT_PERFECT(R.string.bit_perfect_output),
    LOSSLESS_CACHE(R.string.lossless_cache),
    FONT(R.string.font),
}

/**
 * The line under the search field while something is typed: how many
 * settings answered, and — when only the loose reading found any — that these
 * are near misses rather than exact matches.
 */
@Composable
internal fun SettingsSearchSummary(count: Int, approximate: Boolean) {
    val tint = if (approximate) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier = Modifier.padding(start = GROUP_INSET + 4.dp, end = GROUP_INSET, top = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            if (approximate) SfIcons.AutoAwesome else Icons.Rounded.Search,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(14.dp),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = LocalContext.current.resources.getQuantityString(
                if (approximate) R.plurals.settings_search_approximate else R.plurals.settings_search_results,
                count,
                count,
            ),
            style = MaterialTheme.typography.labelMedium,
            color = tint,
        )
    }
}
