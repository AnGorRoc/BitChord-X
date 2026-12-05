package com.music.bitchord.ui.screens

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.music.bitchord.ui.components.AlertAction
import com.music.bitchord.ui.components.AlertRule
import com.music.bitchord.ui.components.AlertScaffold
import com.music.bitchord.ui.components.dialogInk
import dev.chrisbanes.haze.HazeState

/**
 * The app's centred alert — the frosted card, centred title and text, and
 * stacked actions of [com.music.bitchord.ui.components.ConfirmationAlert] —
 * for the theme screens. In a window of its own, as
 * [com.music.bitchord.ui.components.InfoAlert] opens when asked to, so it
 * covers the bars above and below the page as every other alert does; the
 * page behind is blurred by the system where it can be, dimmed where not.
 *
 * [body] goes under the text, before the actions: what [content] adds is the
 * actions themselves, each an [AlertAction] after an [AlertRule].
 */
@Composable
internal fun ThemeAlert(
    title: String,
    onDismiss: () -> Unit,
    description: String? = null,
    body: (@Composable ColumnScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        // The scaffold draws its own scrim; the platform's would double it.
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
                    textAlign = TextAlign.Center,
                )
                if (description != null) {
                    Text(
                        text = description,
                        modifier = Modifier.padding(top = 4.dp),
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp, lineHeight = 17.sp),
                        color = dialogInk().copy(alpha = 0.70f),
                        textAlign = TextAlign.Center,
                    )
                }
                body?.invoke(this)
            }
            content()
        }
    }
}

/** One of [ThemeAlert]'s actions, with the air above it the shell puts between them. */
@Composable
internal fun ThemeAlertAction(
    label: String,
    emphasised: Boolean,
    onClick: () -> Unit,
    destructive: Boolean = false,
) {
    AlertRule()
    AlertAction(label = label, emphasised = emphasised, onClick = onClick, destructive = destructive)
}
