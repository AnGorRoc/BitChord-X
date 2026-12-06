package com.music.bitchord.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.music.bitchord.R
import com.music.bitchord.data.listentogether.account.AccountDevice

/**
 * A dialog explaining that the party being joined is already active on one of the person's own devices,
 * offering a direct action to connect to it via Connect, and a cancel action.
 */
@Composable
fun OwnDevicePartyAlert(
    device: AccountDevice,
    onConnect: () -> Unit,
    onDismiss: () -> Unit,
) {
    FrostAlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(R.string.listen_together_own_device_dialog_title),
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Text(
                stringResource(R.string.listen_together_own_device_dialog_message, device.name),
                style = MaterialTheme.typography.bodyMedium,
            )
        },
        confirmButton = {
            AlertAction(stringResource(R.string.listen_together_connect_action), emphasised = true, onClick = onConnect)
        },
        dismissButton = {
            AlertAction(stringResource(R.string.cancel), emphasised = false, onClick = onDismiss)
        },
    )
}
