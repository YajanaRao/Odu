package com.yajana.odu.ui.update

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yajana.odu.R

@Composable
fun UpdateHost(viewModel: UpdateViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        viewModel.onInstallPermissionReturned()
    }
    LaunchedEffect(viewModel) {
        viewModel.checkOnLaunch()
        viewModel.openSettings.collect { intent ->
            openInstallSettings(intent, permission::launch, viewModel::onInstallPermissionReturned)
        }
    }
    val message = state.message
    val offer = state.offer
    when {
        message != null -> UpdateMessageDialog(message, viewModel::dismissMessage)
        state.checking -> CheckingForUpdateDialog(viewModel::dismissChecking)
        offer != null -> UpdateOfferDialog(
            offer = offer,
            downloading = state.downloading,
            progress = state.progress,
            onInstall = viewModel::installOffer,
            onDismiss = viewModel::dismissOffer,
        )
    }
}

private fun openInstallSettings(intent: Intent, launch: (Intent) -> Unit, onUnavailable: () -> Unit) {
    val opened = runCatching { launch(intent) }.isSuccess
    if (!opened) onUnavailable()
}

@Composable
private fun UpdateOfferDialog(
    offer: UpdateOffer,
    downloading: Boolean,
    progress: Float?,
    onInstall: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = { if (!downloading) onDismiss() },
        title = { Text(stringResource(R.string.update_available)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.update_version, offer.versionName))
                if (offer.notes.isNotBlank()) {
                    Text(
                        text = offer.notes,
                        modifier = Modifier
                            .heightIn(max = 240.dp)
                            .verticalScroll(rememberScrollState()),
                    )
                }
                if (downloading) {
                    Text(stringResource(R.string.update_downloading))
                    if (progress == null) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    } else {
                        LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onInstall, enabled = !downloading) {
                Text(stringResource(R.string.update_install))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !downloading) {
                Text(stringResource(R.string.update_later))
            }
        },
    )
}

@Composable
private fun CheckingForUpdateDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.check_for_updates)) },
        text = { LinearProgressIndicator(modifier = Modifier.fillMaxWidth()) },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.dismiss)) }
        },
    )
}

@Composable
private fun UpdateMessageDialog(message: String, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        text = { Text(message) },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.dismiss)) }
        },
    )
}
