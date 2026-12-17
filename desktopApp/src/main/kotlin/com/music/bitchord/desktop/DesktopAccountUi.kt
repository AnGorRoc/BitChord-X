package com.music.bitchord.desktop

import com.music.bitchord.ui.theme.Ink
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowOutward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.ManageAccounts
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.music.bitchord.ui.icons.BitChordIcons
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The account button in the toolbar: the listener's photo, or a person glyph when there is nobody
 * signed in.
 */
@Composable
internal fun DesktopAccountButton(
    avatar: String?,
    onClick: (() -> Unit)? = null,
) {
    Box(
        modifier = Modifier
            .size(28.dp)
            .clip(CircleShape)
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onClick,
                    )
                } else {
                    Modifier
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (avatar != null) {
            DesktopArtwork(
                avatar,
                Modifier
                    .size(26.dp)
                    .clip(CircleShape),
                contentScale = ContentScale.Crop,
                px = 96,
            )
        } else {
            Box(
                Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(Ink.copy(alpha = 0.08f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Rounded.Person,
                    DesktopStrings["accounts", "Accounts"],
                    tint = Ink.copy(alpha = 0.80f),
                    modifier = Modifier.size(15.dp),
                )
            }
        }
    }
}

/**
 * The account switcher: every login this app holds, the channels under each, and the actions that
 * change the set.
 */
@Composable
internal fun DesktopAccountSelector(
    accounts: List<DesktopGoogleAccount>,
    activeAccountId: String?,
    activeProfileId: String?,
    busy: Boolean,
    onSelect: (DesktopGoogleAccount, DesktopYouTubeProfile) -> Unit,
    onAddAccount: () -> Unit,
    onRemoveAccount: (DesktopGoogleAccount) -> Unit,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit,
) {
    var managing by remember { mutableStateOf(false) }
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }
    val openProgress by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
        label = "accountMenuEnter",
    )
    var cardBounds by remember { mutableStateOf<Rect?>(null) }
    Box(
        Modifier
            .fillMaxSize()
            .dismissOnOutsidePress(
                cardBoundsInWindow = { cardBounds },
                onDismiss = onDismiss,
            ),
    ) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val compact = maxWidth < 980.dp
            val shape = RoundedCornerShape(16.dp)
            Column(
                Modifier
                    .align(if (compact) Alignment.TopEnd else Alignment.BottomStart)
                    .padding(
                        top = if (compact) 56.dp else 24.dp,
                        bottom = if (compact) 24.dp else 68.dp,
                        start = if (compact) 16.dp else 12.dp,
                        end = if (compact) 16.dp else 24.dp,
                    )
                    .onGloballyPositioned { cardBounds = it.boundsInWindow() }
                    .then(
                        if (compact) {
                            Modifier.widthIn(min = 220.dp, max = 300.dp)
                        } else {
                            Modifier.width(236.dp)
                        },
                    )
                    .graphicsLayer {
                        val s = 0.90f + 0.10f * openProgress
                        scaleX = s
                        scaleY = s
                        alpha = openProgress
                        transformOrigin = if (compact) TransformOrigin(1f, 0f) else TransformOrigin(0f, 1f)
                    }
                    .shadow(20.dp, shape, ambientColor = Color.Black.copy(alpha = 0.35f), spotColor = Color.Black.copy(alpha = 0.35f))
                    .clip(shape)
                    .desktopPlayerGlass(shape, showBorder = false)
                    .desktopPopupBorder(shape)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    )
                    .padding(6.dp),
            ) {
                if (busy) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Spacer(Modifier.weight(1f))
                        CircularProgressIndicator(color = DesktopAccent, modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                    }
                }
                LazyColumn(Modifier.heightIn(max = 420.dp)) {
                    if (accounts.isEmpty()) {
                        item {
                            Text(
                                DesktopStrings[
                                    "d_nobody_is_signed_in",
                                    "Nobody is signed in. Your library, playlists and history need a " +
                                        "YouTube Music account.",
                                ],
                                fontSize = 12.sp,
                                lineHeight = 16.sp,
                                color = DesktopSecondary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            )
                        }
                    }
                    accounts.forEach { account ->
                        item(key = "header-${account.accountId}") {
                            Text(
                                account.email.ifBlank { account.name.ifBlank { "Account" } },
                                fontSize = 11.5.sp,
                                lineHeight = 15.sp,
                                fontWeight = FontWeight.Medium,
                                color = DesktopSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(start = 10.dp, end = 10.dp, top = 6.dp, bottom = 3.dp),
                            )
                        }
                        items(account.profiles.size, key = { "p-${account.accountId}-$it" }) { index ->
                            val profile = account.profiles[index]
                            DesktopProfileRow(
                                profile = profile,
                                selected = account.accountId == activeAccountId &&
                                    profile.profileId == activeProfileId,
                                managing = managing,
                                onClick = { onSelect(account, profile); onDismiss() },
                                onRemove = { onRemoveAccount(account) },
                            )
                        }
                    }
                    item {
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                            thickness = 0.5.dp,
                            color = DesktopCardEdge,
                        )
                    }
                    item {
                        DesktopSelectorAction(
                            label = DesktopStrings["add_account", "Add Account"],
                            trailingIcon = Icons.Rounded.ArrowOutward,
                            onClick = onAddAccount,
                        )
                    }
                    if (accounts.size > 1) {
                        item {
                            DesktopSelectorAction(
                                label = DesktopStrings["manage_accounts", "Manage accounts"],
                                trailingIcon = Icons.Rounded.ManageAccounts,
                            ) {
                                managing = !managing
                            }
                        }
                    } else if (accounts.size == 1) {
                        item {
                            DesktopSelectorAction(
                                label = DesktopStrings["d_disconnect_from_bitchord", "Disconnect from BitChord"],
                                destructive = true,
                                onClick = { onRemoveAccount(accounts.first()); onDismiss() },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DesktopProfileRow(
    profile: DesktopYouTubeProfile,
    selected: Boolean,
    managing: Boolean,
    onClick: () -> Unit,
    onRemove: () -> Unit,
) {
    val hoverInteraction = remember { MutableInteractionSource() }
    val hovered by hoverInteraction.collectIsHoveredAsState()
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 32.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (hovered) Ink.copy(alpha = 0.08f) else Color.Transparent)
            .hoverable(hoverInteraction)
            .clickable(onClick = if (managing) onRemove else onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (selected) {
            Icon(
                BitChordIcons.Check,
                DesktopStrings["selected", "Selected"],
                tint = Ink,
                modifier = Modifier.size(14.dp),
            )
        } else {
            Spacer(Modifier.size(14.dp))
        }
        Spacer(Modifier.width(8.dp))
        if (profile.avatar != null) {
            DesktopArtwork(
                profile.avatar,
                Modifier.size(20.dp).clip(CircleShape),
                contentScale = ContentScale.Crop,
                px = 96,
            )
        } else {
            Box(
                Modifier.size(20.dp).clip(CircleShape).background(Ink.copy(alpha = 0.10f)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    profile.name.take(1).uppercase(),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = DesktopSecondary,
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Text(
            profile.name,
            fontSize = 13.sp,
            lineHeight = 16.sp,
            color = Ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        when {
            managing -> Text(
                DesktopStrings["sign_out", "Sign out"],
                color = DesktopDestructive,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
            )
            profile.isBrandAccount -> Text(
                "Brand",
                color = DesktopSecondary,
                fontSize = 11.sp,
            )
        }
    }
}

@Composable
private fun DesktopSelectorAction(
    label: String,
    trailingIcon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    destructive: Boolean = false,
    onClick: () -> Unit,
) {
    val hoverInteraction = remember { MutableInteractionSource() }
    val hovered by hoverInteraction.collectIsHoveredAsState()
    val tint = if (destructive) DesktopDestructive else Ink
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 32.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (hovered) Ink.copy(alpha = 0.08f) else Color.Transparent)
            .hoverable(hoverInteraction)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            fontSize = 13.sp,
            lineHeight = 16.sp,
            color = tint,
            modifier = Modifier.weight(1f),
        )
        if (trailingIcon != null) {
            Spacer(Modifier.width(8.dp))
            Icon(
                trailingIcon,
                null,
                tint = DesktopSecondary,
                modifier = Modifier.size(13.dp),
            )
        }
    }
}

/** What [DesktopSignInDialog]'s `busy` holds while the in-app sign-in window is open. */
internal const val WEB_SIGN_IN = "Google"

/** Signing in: Google's own page in a BitChord window, a browser to take the session from, or the cookie by hand. */
@Composable
internal fun DesktopSignInDialog(
    /** Whether the in-app sign-in window can be shown; see [DesktopWebSignIn]. */
    webSignIn: Boolean,
    onWebSignIn: () -> Unit,
    onImport: (DesktopBrowserCookies.Profile) -> Unit,
    onPaste: (String) -> Unit,
    busy: String?,
    error: String?,
    onDismiss: () -> Unit,
) {
    var profiles by remember { mutableStateOf<List<DesktopBrowserCookies.Profile>?>(null) }
    var pasting by remember { mutableStateOf(false) }
    var pasted by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        profiles = withContext(Dispatchers.IO) {
            DesktopBrowserCookies.profiles().filterNot {
                DesktopPlatform.isWindows && it.family == DesktopBrowserCookies.Family.CHROMIUM
            }
        }
    }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .fillMaxSize()
                .background(DesktopScrim)
                // Swallows clicks without dismissing: leaving now would cancel a sign-in that is
                // still open, so only the close button does that.
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                ),
        )
        val shape = RoundedCornerShape(20.dp)
        Column(
            Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .clip(shape)
                .desktopPlayerGlass(shape)
                .padding(bottom = 8.dp),
        ) {
            Row(
                Modifier.fillMaxWidth().padding(start = 22.dp, end = 10.dp, top = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    DesktopStrings["sign_in_youtube_music", "Sign in to YouTube Music"],
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = Ink,
                    modifier = Modifier.weight(1f).padding(top = 10.dp),
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, DesktopStrings["close", "Close"], tint = DesktopSecondary)
                }
            }
            Text(
                if (webSignIn) {
                    "Sign in with Google in a BitChord window. It closes by itself once you are signed in."
                } else {
                    DesktopStrings[
                        "d_google_signs_in_inside_a_browser",
                        "Google signs in inside a browser and hands back a session. Pick a browser " +
                            "here that is already signed in and BitChord will use its session.",
                    ]
                },
                style = MaterialTheme.typography.bodySmall,
                color = DesktopSecondary,
                modifier = Modifier.padding(start = 22.dp, end = 22.dp, top = 6.dp, bottom = 10.dp),
            )
            error?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodySmall,
                    color = DesktopAccent,
                    modifier = Modifier.padding(horizontal = 22.dp).padding(bottom = 8.dp),
                )
            }
            when {
                pasting -> {
                    Text(
                        DesktopStrings["d_paste_the_cookie_header_for_music_youtube_com", "Paste the Cookie header for music.youtube.com."],
                        style = MaterialTheme.typography.bodySmall,
                        color = DesktopSecondary,
                        modifier = Modifier.padding(horizontal = 22.dp),
                    )
                    BasicTextField(
                        value = pasted,
                        onValueChange = { pasted = it },
                        singleLine = false,
                        textStyle = MaterialTheme.typography.bodySmall.copy(color = Ink),
                        cursorBrush = SolidColor(DesktopAccent),
                        modifier = Modifier
                            .padding(horizontal = 22.dp, vertical = 10.dp)
                            .fillMaxWidth()
                            .heightIn(min = 84.dp, max = 160.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Ink.copy(alpha = 0.08f))
                            .padding(12.dp),
                    )
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        TextButton(onClick = { pasting = false }) { Text(DesktopStrings["back", "Back"], color = DesktopSecondary) }
                        TextButton(
                            onClick = { onPaste(pasted.trim()) },
                            enabled = pasted.isNotBlank() && busy == null,
                        ) {
                            Text(DesktopStrings["sign_in", "Sign in"], color = DesktopAccent)
                        }
                    }
                }
                profiles == null -> Row(
                    Modifier.fillMaxWidth().padding(22.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator(color = DesktopAccent, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(12.dp))
                    Text(DesktopStrings["d_looking_for_browsers", "Looking for browsers…"], color = DesktopSecondary)
                }
                else -> LazyColumn(Modifier.heightIn(max = 320.dp)) {
                    val found = profiles.orEmpty()
                    if (webSignIn) {
                        item(key = "web-sign-in") {
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 62.dp)
                                    .clickable(enabled = busy == null) { onWebSignIn() }
                                    .padding(horizontal = 22.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(DesktopStrings["d_account_sign_in_google", "Sign in with Google"], color = Ink)
                                    Text(
                                        if (busy == WEB_SIGN_IN) {
                                            "Finish in the sign-in window"
                                        } else {
                                            "Opens Google's sign-in page in a BitChord window"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = DesktopSecondary,
                                    )
                                }
                                if (busy == WEB_SIGN_IN) {
                                    CircularProgressIndicator(color = DesktopAccent, modifier = Modifier.size(14.dp))
                                }
                            }
                        }
                    }
                    if (found.isEmpty() && !webSignIn) {
                        item {
                            Text(
                                DesktopStrings["d_no_browser_profile_was_found_on_this_machine", "No browser profile was found on this machine."],
                                style = MaterialTheme.typography.bodySmall,
                                color = DesktopSecondary,
                                modifier = Modifier.padding(horizontal = 22.dp, vertical = 8.dp),
                            )
                        }
                    }
                    items(found.size, key = { found[it].database.toString() }) { index ->
                        val profile = found[index]
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .clickable(enabled = busy == null) { onImport(profile) }
                                .padding(horizontal = 22.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(profile.label, color = Ink, modifier = Modifier.weight(1f))
                            if (busy == profile.label) {
                                CircularProgressIndicator(color = DesktopAccent, modifier = Modifier.size(14.dp))
                            }
                        }
                    }
                    item {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .clickable { pasting = true }
                                .padding(horizontal = 22.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                Icons.Rounded.ContentPaste,
                                null,
                                tint = Ink.copy(alpha = 0.85f),
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(14.dp))
                            Text(DesktopStrings["d_paste_a_cookie_instead", "Paste a cookie instead"], color = Ink)
                        }
                    }
                }
            }
        }
    }
}
