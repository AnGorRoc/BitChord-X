package com.music.bitchord.ui.screens

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.R
import com.music.bitchord.data.model.Account
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.data.settings.LosslessDataNotice
import com.music.bitchord.ui.components.MessageState
import com.music.bitchord.ui.components.SearchField
import com.music.bitchord.ui.icons.SfIcons
import com.music.bitchord.wear.WatchInstaller

/**
 * Grouped settings, in the shape phones have taught people to expect: inset
 * cards of rows, a leading glyph per row, the current value on the right, and a
 * plain-language footer under any group whose effect isn't obvious from its
 * title. Anything with more than two choices opens a sheet rather than pushing
 * a row of chips into the layout.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    /** The window's width, for the gates that depend on it. */
    windowWidth: Dp,
    signedIn: Boolean,
    account: Account?,
    onAccountScrobbling: () -> Unit,
    onEqualizer: () -> Unit,
    onOpenReplay: () -> Unit,
    /** Opens [DriveBackupScreen], under Backup and Restore. */
    onDriveBackup: () -> Unit = {},
    onLyricsSources: () -> Unit,
    onTranslationLanguage: () -> Unit,
    onSources: () -> Unit,
    onListenTogether: () -> Unit,
    onWearOs: () -> Unit,
    onSpotifyCanvasAuth: () -> Unit,
    onAppLanguage: () -> Unit,
    onEditSignatureApi: () -> Unit,
    /** Asks before a DAC with no settable volume may play at full scale. */
    onConfirmFixedVolume: () -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    /**
     * The category this page is, or null for the main page — which lists the
     * categories rather than their rows, until something is typed into its
     * search field.
     */
    section: SettingsCategory? = null,
    /** Opens one category as a page of its own. */
    onOpenSection: (SettingsCategory) -> Unit = {},
    /** Opens a choice with more options than its row can show, as a page. */
    onOpenChoice: (SettingsChoiceKind) -> Unit = {},
    /** Opens the person's feedback: their reports and the developer's answers. */
    onFeedback: () -> Unit = {},
    /** Opens Appearance's theme gallery. */
    onColorThemes: () -> Unit = {},
    /** Opens the live interactive Personalization studio over the app. */
    onPersonalization: () -> Unit = {},
) {
    val context = LocalContext.current
    var searchQuery by rememberSaveable { mutableStateOf("") }
    val openCellularQuality by LosslessDataNotice.openCellularQuality.collectAsStateWithLifecycle()
    LaunchedEffect(openCellularQuality) {
        if (openCellularQuality) {
            onOpenChoice(SettingsChoiceKind.AUDIO_QUALITY_CELLULAR)
            LosslessDataNotice.cellularQualityHandled()
        }
    }

    val version = remember(context) {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull() ?: "1.0"
    }

    val searching = section == null && searchQuery.isNotBlank()
    // Read strictly first — every word has to land. Only when that finds
    // nothing is the query read again, one level looser at a time (typos
    // forgiven, then any one word), so a near miss never crowds out an exact
    // answer. Remembered as the query it was loosened for.
    var loosened by remember { mutableStateOf<Pair<String, SettingsQuery.Level>?>(null) }
    val level = loosened?.takeIf { searching && it.first == searchQuery }?.second ?: SettingsQuery.Level.STRICT
    val relaxed = level != SettingsQuery.Level.STRICT
    val query = remember(searchQuery, searching, level) {
        SettingsQuery(if (searching) searchQuery else "", level)
    }
    val search = SettingsSearch(query, inPage = section != null)
    var resultCount by remember { mutableIntStateOf(0) }
    fun shows(category: SettingsCategory) = section == category || searching
    val watchAvailable = remember { WatchInstaller.available(context) }
    val userName by AppSettings.userName.collectAsStateWithLifecycle()
    val defaultUserLabel = stringResource(R.string.default_user_name)
    val resolvedUserName = remember(userName, account?.name, defaultUserLabel) {
        userName.trim().takeIf { it.isNotBlank() }
            ?: account?.name?.trim()?.takeIf { it.isNotBlank() }
            ?: defaultUserLabel
    }

    val scrollState = rememberSaveable(saver = ScrollState.Saver) { ScrollState(0) }
    var isFirstSearchComposition by remember { mutableStateOf(true) }
    LaunchedEffect(searchQuery) {
        if (isFirstSearchComposition) {
            isFirstSearchComposition = false
        } else {
            isFirstSearchComposition = false
            scrollState.scrollTo(0)
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(scrollState)
            .padding(contentPadding),
    ) {
        // About is its own page, with BitChord X itself as its heading.
        if (section == SettingsCategory.ABOUT) {
            SettingsAboutPage(version)
            SettingsElsewhereCard(current = SettingsCategory.ABOUT, onOpen = onOpenSection)
            return@Column
        }
        SettingsPageTitle(stringResource(section?.title ?: R.string.settings))
        if (section == null) {
            SearchField(
                query = searchQuery,
                onQueryChange = { searchQuery = it },
                onSubmit = {},
                placeholder = stringResource(R.string.settings_search_hint),
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 4.dp),
            )

            if (searching && resultCount > 0) {
                SettingsSearchSummary(count = resultCount, approximate = relaxed)
            }

            if (!searching) {
                SettingsQuickSettingsGroup(onOpenSection = onOpenSection, onColorThemes = onColorThemes)
            }

            SearchableSettingsGroup(search) {
                val personalizationTitle = stringResource(R.string.personalization)
                row(
                    personalizationTitle,
                    "personalization", "personalizacion", "customize", "theme", "style",
                    "appearance", "player", "glass", "colors", "colours", "layout", "preview",
                ) {
                    SettingsRow(
                        icon = SfIcons.Appearance,
                        title = personalizationTitle,
                        subtitle = stringResource(R.string.personalization_subtitle),
                        onClick = onPersonalization,
                    )
                }
            }

            SettingsAccountAndPartyGroup(
                search = search,
                signedIn = signedIn,
                account = account,
                onAccountScrobbling = onAccountScrobbling,
                onOpenReplay = onOpenReplay,
                onListenTogether = onListenTogether,
            )

            if (!searching) {
                SettingsCategoryList(onOpen = onOpenSection)
                if (watchAvailable) {
                    SettingsGroup {
                        WearOsSettingsRow(onClick = onWearOs)
                    }
                }
            }
        }

        SettingsCategory.entries.forEach { category ->
            if (category == SettingsCategory.ABOUT || !shows(category)) return@forEach
            CompositionLocalProvider(
                LocalSettingsCategory provides SettingsCategoryContext(category, onOpenSection),
            ) {
                when (category) {
                    SettingsCategory.AUDIO_QUALITY -> SettingsAudioQualityGroup(
                        search = search,
                        onSources = onSources,
                        onOpenChoice = onOpenChoice,
                    )
                    SettingsCategory.PLAYBACK -> SettingsPlaybackSection(search = search, onOpenChoice = onOpenChoice)
                    SettingsCategory.SOUND -> SettingsSoundSection(search = search, onEqualizer = onEqualizer)
                    SettingsCategory.OUTPUT -> SettingsOutputSection(
                        search = search,
                        onOpenChoice = onOpenChoice,
                        onConfirmFixedVolume = onConfirmFixedVolume,
                    )
                    SettingsCategory.APPEARANCE -> SettingsAppearanceSection(
                        search = search,
                        onOpenChoice = onOpenChoice,
                        onColorThemes = onColorThemes,
                    )
                    SettingsCategory.PLAYER -> SettingsPlayerSection(
                        search = search,
                        windowWidth = windowWidth,
                        onSpotifyCanvasAuth = onSpotifyCanvasAuth,
                        onEditSignatureApi = onEditSignatureApi,
                    )
                    SettingsCategory.LOCK_SCREEN -> SettingsLockScreenSection(search = search)
                    SettingsCategory.LYRICS -> SettingsLyricsSection(
                        search = search,
                        onLyricsSources = onLyricsSources,
                        onTranslationLanguage = onTranslationLanguage,
                    )
                    SettingsCategory.EFFECTS_PERFORMANCE -> {
                        SettingsEffectsSection(search = search)
                        SettingsPerformanceSection(search = search)
                    }
                    SettingsCategory.CONTENT_PREFERENCES -> SettingsContentPreferencesSection(search = search)
                    SettingsCategory.DOWNLOADS -> SettingsDownloadsSection(search = search, onOpenChoice = onOpenChoice)
                    SettingsCategory.LOCAL_MUSIC -> SettingsLocalMusicSection(search = search)
                    SettingsCategory.STORAGE -> SettingsStorageSection(search = search, onOpenChoice = onOpenChoice)
                    SettingsCategory.PRIVACY_DATA -> SettingsYourDataSection(
                        search = search,
                        onOpenReplay = onOpenReplay,
                        onDriveBackup = onDriveBackup,
                    )
                    SettingsCategory.LANGUAGE -> SettingsLanguageSection(search = search, onAppLanguage = onAppLanguage)
                    SettingsCategory.ADVANCED -> SettingsAdvancedSection(search = search)
                    SettingsCategory.ABOUT -> Unit
                }
            }
        }

        // A category page ends by pointing at its neighbours, for when what
        // was wanted turned out not to be here.
        if (section != null) {
            SettingsElsewhereCard(current = section, onOpen = onOpenSection)
        }

        // These live on the Listen Together page and the watch row; here only
        // so a search still finds them.
        if (searching) {
            SettingsListenTogetherDeviceSection(search = search)
        }
        if (searching && watchAvailable) {
            SearchableSettingsGroup(search) {
                row(stringResource(R.string.wear_os_section), "watch", "wear os", "galaxy watch", "pixel watch", "install") {
                    WearOsSettingsRow(onClick = onWearOs)
                }
            }
        }

        // Nothing even on the loose reading: say so, and lay out the
        // categories so the setting can still be found by looking.
        if (searching && level == SettingsQuery.Level.ANY && !search.anyMatch) {
            MessageState(stringResource(R.string.settings_search_empty, searchQuery))
            SettingsCategoryList(onOpen = onOpenSection)
        }

        // Settled once every group has been drawn and counted: fall back to
        // the loose reading when the strict one found nothing, and keep the
        // count under the field current.
        SideEffect {
            if (searching && !search.anyMatch && level != SettingsQuery.Level.ANY) {
                loosened = searchQuery to SettingsQuery.Level.entries[level.ordinal + 1]
            }
            if (resultCount != search.resultCount) resultCount = search.resultCount
        }

        if (section == null && searchQuery.isBlank()) {
            FeedbackSettingsGroup(accountName = resolvedUserName, onClick = onFeedback)
            SettingsAboutRow(version = version, onClick = { onOpenSection(SettingsCategory.ABOUT) })
            Spacer(Modifier.height(8.dp))
        }
    }
}
