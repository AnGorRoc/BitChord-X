package com.music.bitchord.desktop

import com.music.bitchord.ui.theme.Ink
import com.music.bitchord.ui.theme.InkInverse
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * A drop-in for Material's `AlertDialog`, drawn in the panel the Spotify import and every other desktop
 * dialog use: a centred title and message, then the actions at the right. A call site only changes its name.
 */
@Composable
internal fun DesktopAlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    dismissButton: (@Composable () -> Unit)? = null,
    title: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null,
) {
    DesktopDialogPanel(onDismiss = onDismissRequest, maxWidth = 400, popup = true) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (title != null) {
                CompositionLocalProvider(LocalContentColor provides Ink) {
                    ProvideTextStyle(MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)) { title() }
                }
            }
            if (text != null) {
                if (title != null) Spacer(Modifier.height(5.dp))
                CompositionLocalProvider(LocalContentColor provides DesktopSecondary) {
                    ProvideTextStyle(MaterialTheme.typography.bodySmall) { text() }
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            dismissButton?.invoke()
            confirmButton()
        }
    }
}

/**
 * A dialog's action in the phone's newer alert shape (its `AlertAction`): the main one is a full-width
 * pill filled with the accent, the others are plain text under it. Stacked, the main one first.
 * [destructive] turns the pill, or the text, red.
 */
@Composable
internal fun DesktopAlertAction(
    label: String,
    emphasised: Boolean,
    onClick: () -> Unit,
    destructive: Boolean = false,
) {
    Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp)) {
        if (emphasised) {
            Button(
                onClick = onClick,
                modifier = Modifier.fillMaxWidth().height(DESKTOP_ALERT_ACTION_HEIGHT),
                shape = RoundedCornerShape(percent = 50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (destructive) DesktopDestructive else DesktopAccent,
                    contentColor = if (destructive) Color.White else InkInverse,
                ),
            ) {
                Text(label, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold, fontSize = 14.sp))
            }
        } else {
            TextButton(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
                Text(
                    label,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (destructive) DesktopDestructive else Ink.copy(alpha = 0.60f),
                )
            }
        }
    }
}

private val DESKTOP_ALERT_ACTION_HEIGHT = 44.dp
