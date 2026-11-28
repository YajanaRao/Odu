package com.yajana.odu.ui.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.yajana.odu.R
import com.yajana.odu.data.ReaderTheme
import com.yajana.odu.data.ViewMode
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderScreen(documentId: String, onBack: () -> Unit) {
    val viewModel: ReaderViewModel = viewModel(factory = ReaderViewModel.factory(documentId))
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var zoomed by remember { mutableStateOf<String?>(null) }
    var pendingUri by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(pendingUri) {
        val uri = pendingUri ?: return@LaunchedEffect
        pendingUri = null
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(uri))) }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(state.title.ifBlank { stringResource(R.string.app_name) }, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (state.pageCount > 0) {
                            Text(
                                text = stringResource(R.string.page_of, state.pageIndex + 1, state.pageCount),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
                actions = {
                    ReadingMenu(
                        fontScale = state.fontScale,
                        theme = state.theme,
                        onFont = viewModel::setFontScale,
                        onTheme = viewModel::setTheme,
                    )
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            if (state.pageCount > 0) {
                ModeToggle(state.mode, viewModel::setMode)
            }
            when {
                state.error != null && state.pageCount == 0 -> Message(state.error.orEmpty())
                state.pageCount == 0 -> Message(stringResource(R.string.preparing), spinner = true)
                state.mode == ViewMode.Page -> {
                    val images = viewModel.pages
                    if (images == null) {
                        Message(stringResource(R.string.preparing), spinner = true)
                    } else {
                        PagePane(
                            images = images,
                            initialPage = state.pageIndex,
                            onVisiblePage = viewModel::onPageVisible,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                state.blocks == null -> {
                    val label = if (state.extractTotal > 0) {
                        stringResource(R.string.reading_text, state.extractPage, state.extractTotal)
                    } else {
                        stringResource(R.string.preparing)
                    }
                    Message(label, spinner = true)
                }
                state.blocks?.isEmpty() == true -> {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(stringResource(R.string.no_text), textAlign = TextAlign.Center)
                        Button(onClick = { viewModel.setMode(ViewMode.Page) }) {
                            Text(stringResource(R.string.show_pages))
                        }
                    }
                }
                else -> {
                    ReflowPane(
                        blocks = state.blocks.orEmpty(),
                        initialIndex = state.blockIndex,
                        fontScale = state.fontScale,
                        onVisibleIndex = viewModel::onReflowVisible,
                        pictures = viewModel.pictures,
                        pageImages = viewModel.pages,
                        jumpToPage = viewModel.jumpToPage,
                        onOpenImage = { zoomed = it },
                        onOpenUri = { pendingUri = it },
                        onOpenPage = viewModel::focusPage,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
    val zoomBitmap = zoomed?.let { viewModel.pictures[it] }
    if (zoomBitmap != null) {
        BasicAlertDialog(onDismissRequest = { zoomed = null }) {
            Image(
                bitmap = zoomBitmap.asImageBitmap(),
                contentDescription = "Enlarged figure",
                modifier = Modifier.fillMaxWidth().clickable { zoomed = null },
            )
        }
    }
}

@Composable
private fun ReadingMenu(
    fontScale: Float,
    theme: ReaderTheme,
    onFont: (Float) -> Unit,
    onTheme: (ReaderTheme) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    IconButton(onClick = { open = true }) {
        Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.reading_options))
    }
    DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = { onFont(fontScale - 0.1f) }, enabled = fontScale > 0.86f) {
                Text(stringResource(R.string.smaller_text))
            }
            Text("${(fontScale * 100).roundToInt()}%", style = MaterialTheme.typography.labelLarge)
            TextButton(onClick = { onFont(fontScale + 0.1f) }, enabled = fontScale < 1.69f) {
                Text(stringResource(R.string.larger_text))
            }
        }
        HorizontalDivider()
        ThemeRow(stringResource(R.string.theme_system), theme == ReaderTheme.System) { onTheme(ReaderTheme.System) }
        ThemeRow(stringResource(R.string.theme_light), theme == ReaderTheme.Light) { onTheme(ReaderTheme.Light) }
        ThemeRow(stringResource(R.string.theme_dark), theme == ReaderTheme.Dark) { onTheme(ReaderTheme.Dark) }
        ThemeRow(stringResource(R.string.theme_sepia), theme == ReaderTheme.Sepia) { onTheme(ReaderTheme.Sepia) }
    }
}

@Composable
private fun ThemeRow(label: String, selected: Boolean, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(label) },
        onClick = onClick,
        trailingIcon = if (selected) {
            { Icon(Icons.Filled.Check, contentDescription = null) }
        } else {
            null
        },
    )
}

@Composable
private fun ModeToggle(mode: ViewMode, onChange: (ViewMode) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(4.dp),
    ) {
        ModeChip(stringResource(R.string.reflow), mode == ViewMode.Reflow, Modifier.weight(1f)) {
            onChange(ViewMode.Reflow)
        }
        ModeChip(stringResource(R.string.original_page), mode == ViewMode.Page, Modifier.weight(1f)) {
            onChange(ViewMode.Page)
        }
    }
}

@Composable
private fun ModeChip(label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val background = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
    val content = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
    TextButton(onClick = onClick, modifier = modifier.clip(RoundedCornerShape(8.dp)).background(background)) {
        Text(label, color = content)
    }
}

@Composable
private fun Message(text: String, spinner: Boolean = false) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
            if (spinner) CircularProgressIndicator()
            Text(text, modifier = Modifier.padding(horizontal = 32.dp), textAlign = TextAlign.Center)
        }
    }
}
