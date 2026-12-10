package com.music.bitchord.ui.components

import androidx.compose.material3.Text
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import dev.chrisbanes.haze.HazeState

/**
 * A drop-in for Material's `AlertDialog`, drawn as the other dialogs are: the Spotify import's card and
 * ink instead of the stock Material surface. It keeps the same slots, so a call site only changes its name.
 *
 * It opens in a window of its own, so it sits above sheets and the full player, and its card is the plain
 * dialog fill rather than a blur of what is behind (Haze reads only its own window).
 */
@Composable
fun FrostAlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    dismissButton: (@Composable () -> Unit)? = null,
    title: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null,
) {
    AlertWindow(onDismissRequest) {
            CompositionLocalProvider(LocalContentColor provides dialogInk()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 22.dp, vertical = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    if (title != null) {
                        ProvideTextStyle(
                            MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold, fontSize = 20.sp),
                        ) { title() }
                    }
                    if (text != null) {
                        if (title != null) Spacer(Modifier.height(6.dp))
                        ProvideTextStyle(
                            MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp, lineHeight = 17.sp),
                        ) { text() }
                    }
                }
                // Stacked as every dialog's actions are: the main one, a pill,
                // on top, and the way out as plain text under it. Pass
                // [AlertAction]s.
                Column(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    confirmButton()
                    dismissButton?.invoke()
                }
            }
    }
}

/**
 * The window every dialog opens in: its own, so it sits above sheets and the
 * full player, with the page behind blurred (or dimmed where the system can't)
 * and the shared [AlertScaffold] card. [content] fills the card.
 */
@Composable
internal fun AlertWindow(onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        // The card draws its own scrim; the platform's would double it.
        SideEffect { window?.setDimAmount(0f) }
        AlertScaffold(hazeState = remember { HazeState() }, onDismiss = onDismiss, frosted = false, content = content)
    }
}

/**
 * A confirmation in the app's current alert style — centred title and explanation over stacked,
 * full-width actions, as [ConfirmationAlert] draws it — in a window of its own, so it opens above
 * sheets and the full player and needs no Haze state.
 */
@Composable
fun FrostConfirmDialog(
    title: String,
    description: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect { window?.setDimAmount(0f) }
        AlertScaffold(hazeState = remember { HazeState() }, onDismiss = onDismiss, frosted = false) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 19.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold, fontSize = 20.sp),
                    color = dialogInk(),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
                Text(
                    text = description,
                    modifier = Modifier.padding(top = 4.dp),
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp, lineHeight = 17.sp),
                    color = dialogInk().copy(alpha = 0.70f),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
            }
            AlertRule()
            AlertAction(label = confirmLabel, emphasised = true, onClick = onConfirm)
            AlertRule()
            AlertAction(label = stringResource(com.music.bitchord.R.string.cancel), emphasised = false, onClick = onDismiss)
        }
    }
}
