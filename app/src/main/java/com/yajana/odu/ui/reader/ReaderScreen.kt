package com.yajana.odu.ui.reader

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.yajana.odu.R
import com.yajana.odu.data.ViewMode
import com.yajana.odu.ui.theme.LocalReaderPalette
import com.yajana.odu.ui.theme.OduReaderTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderScreen(documentId: String, onBack: () -> Unit) {
    val viewModel: ReaderViewModel = viewModel(factory = ReaderViewModel.factory(documentId))
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var zoomed by remember { mutableStateOf<String?>(null) }
    var pendingUri by remember { mutableStateOf<String?>(null) }
    var chromeVisible by rememberSaveable { mutableStateOf(false) }
    var showSheet by rememberSaveable { mutableStateOf(false) }
    var seeking by remember { mutableStateOf(false) }
    val showLabel = stringResource(R.string.show_controls)
    val hideLabel = stringResource(R.string.hide_controls)
    val scroll = remember(chromeVisible, seeking) {
        readingScroll(chromeVisible && !seeking) { chromeVisible = false }
    }
    LaunchedEffect(pendingUri) {
        val uri = pendingUri ?: return@LaunchedEffect
        pendingUri = null
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(uri))) }
    }
    ImmersiveReader()

    OduReaderTheme(state.theme) {
    val blocks = state.blocks.orEmpty()
    val progressIndex = if (state.mode == ViewMode.Page || blocks.isEmpty()) state.pageIndex else state.blockIndex
    val progressCount = if (state.mode == ViewMode.Page || blocks.isEmpty()) state.pageCount else blocks.size
    val percent = readingPercent(progressIndex, progressCount)
    val title = state.title.ifBlank { stringResource(R.string.app_name) }
    val showChrome = chromeVisible || (state.error != null && state.pageCount == 0)
    val showTop = showChrome || showSheet
    val showBottom = showChrome && !showSheet && state.pageCount > 0
    val reader = LocalReaderPalette.current
    val barFade by animateFloatAsState(if (showBottom) 1f else 0f, tween(200), label = "barFade")

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .nestedScroll(scroll)
            .centerTap(enabled = !showSheet) { chromeVisible = !chromeVisible }
            .readingActions(if (showChrome) hideLabel else showLabel) { chromeVisible = !chromeVisible },
    ) {
        val showLocation = !showChrome && !showSheet && state.pageCount > 0 && state.error == null &&
            (state.mode == ViewMode.Page || !state.blocks.isNullOrEmpty())
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = if (showLocation) 48.dp else 0.dp),
        ) {
            ReaderBody(
                state = state,
                viewModel = viewModel,
                onOpenImage = { zoomed = it },
                onOpenUri = { pendingUri = it },
            )
        }
        if (showLocation) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(96.dp)
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Transparent,
                            0.55f to reader.canvas,
                            1f to reader.canvas,
                        ),
                    ),
            )
            ReadingLocation(
                pageIndex = state.pageIndex,
                pageCount = state.pageCount,
                percent = percent,
                mode = state.mode,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
        if (showBottom || barFade > 0f) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(150.dp)
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Transparent,
                            0.45f to reader.canvas.copy(alpha = barFade),
                            1f to reader.canvas.copy(alpha = barFade),
                        ),
                    ),
            )
        }
        Box(modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth()) {
            ChromeVisibility(visible = showTop, edge = ChromeEdge.Top) {
                ReaderTopBar(title = title, onBack = onBack)
            }
        }
        Box(modifier = Modifier.align(Alignment.BottomCenter)) {
            ChromeVisibility(visible = showBottom, edge = ChromeEdge.Bottom) {
                ReaderBottomBar(
                    pageIndex = state.pageIndex,
                    pageCount = state.pageCount,
                    percent = percent,
                    onSeek = { page ->
                        seeking = true
                        viewModel.focusPage(page)
                    },
                    onSeekFinished = { seeking = false },
                    onTextSettings = { showSheet = true },
                )
            }
        }
    }

    if (showSheet) {
        ModalBottomSheet(
            onDismissRequest = { showSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = reader.sheet,
            scrimColor = Color.Black.copy(alpha = 0.32f),
            shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
            dragHandle = {
                BottomSheetDefaults.DragHandle(width = 32.dp, height = 4.dp, color = reader.muted.copy(alpha = 0.4f))
            },
            modifier = Modifier.padding(horizontal = 8.dp),
        ) {
            AaSheet(
                mode = state.mode,
                fontScale = state.fontScale,
                theme = state.theme,
                margin = state.margin,
                spacing = state.lineSpacing,
                onMode = viewModel::setMode,
                onFont = viewModel::setFontScale,
                onTheme = viewModel::setTheme,
                onMargin = viewModel::setMargin,
                onSpacing = viewModel::setLineSpacing,
            )
        }
    }
    }

    val zoomBitmap = zoomed?.let { viewModel.pictures[it] }
    if (zoomBitmap != null) {
        BasicAlertDialog(onDismissRequest = { zoomed = null }) {
            Image(
                bitmap = zoomBitmap.asImageBitmap(),
                contentDescription = stringResource(R.string.enlarged_figure),
                modifier = Modifier.fillMaxWidth().clickable { zoomed = null },
            )
        }
    }
}

@Composable
private fun ReaderBody(
    state: ReaderUiState,
    viewModel: ReaderViewModel,
    onOpenImage: (String) -> Unit,
    onOpenUri: (String) -> Unit,
) {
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
                    jump = viewModel.pageJump,
                    onJumpConsumed = viewModel::consumePageJump,
                    modifier = Modifier.fillMaxSize(),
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
                jump = viewModel.pageJump,
                onJumpConsumed = viewModel::consumePageJump,
                onOpenImage = onOpenImage,
                onOpenUri = onOpenUri,
                onOpenPage = viewModel::focusPage,
                margin = state.margin,
                spacing = state.lineSpacing,
                modifier = Modifier.fillMaxSize(),
            )
        }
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
