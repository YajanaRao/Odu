package com.yajana.odu.ui.home

import android.text.format.DateUtils
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yajana.odu.R
import com.yajana.odu.data.DocumentRecord

@Composable
fun HomeScreen(viewModel: AppViewModel, onOpen: (String) -> Unit) {
    val documents by viewModel.documents.collectAsStateWithLifecycle()
    val status by viewModel.status.collectAsStateWithLifecycle()
    var url by rememberSaveable { mutableStateOf("") }
    val pickPdf = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.openUri(uri)
    }
    val busy = status.busy != null

    Scaffold(
        topBar = { TopAppBar(title = { Text(stringResource(R.string.app_name)) }) },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "Reflow the words, or keep the original page.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.pdf_link)) },
                    singleLine = true,
                    enabled = !busy,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Uri,
                        imeAction = ImeAction.Go,
                    ),
                    keyboardActions = KeyboardActions(onGo = { viewModel.openUrl(url) }),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(onClick = { viewModel.openUrl(url) }, enabled = !busy && url.isNotBlank()) {
                        Text(stringResource(R.string.open_link))
                    }
                    OutlinedButton(onClick = { pickPdf.launch(arrayOf("application/pdf")) }, enabled = !busy) {
                        Text(stringResource(R.string.choose_pdf))
                    }
                }
                if (busy) {
                    Text(status.busy.orEmpty(), style = MaterialTheme.typography.bodyMedium)
                    val fraction = status.progress
                    if (fraction == null) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    } else {
                        LinearProgressIndicator(progress = { fraction }, modifier = Modifier.fillMaxWidth())
                    }
                }
                if (status.error != null) {
                    Text(status.error.orEmpty(), color = MaterialTheme.colorScheme.error)
                    TextButton(onClick = viewModel::dismissError) { Text("Dismiss") }
                }
                Text(stringResource(R.string.recent), style = MaterialTheme.typography.titleMedium)
            }
            if (documents.isEmpty()) {
                Text(
                    text = stringResource(R.string.recent_empty),
                    modifier = Modifier.padding(horizontal = 20.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                LazyColumn(modifier = Modifier.fillMaxWidth()) {
                    items(documents, key = { it.id }) { document ->
                        RecentRow(document, onOpen = { onOpen(document.id) }, onRemove = { viewModel.remove(document) })
                        HorizontalDivider()
                    }
                }
            }
        }
    }
}

@Composable
private fun RecentRow(document: DocumentRecord, onOpen: () -> Unit, onRemove: () -> Unit) {
    val whenOpened = DateUtils.getRelativeTimeSpanString(document.openedAt).toString()
    ListItem(
        onClick = onOpen,
        supportingContent = {
            Text(
                text = "${document.sourceLabel} · $whenOpened",
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        trailingContent = {
            IconButton(onClick = onRemove) {
                Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.remove))
            }
        },
    ) {
        Text(document.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
