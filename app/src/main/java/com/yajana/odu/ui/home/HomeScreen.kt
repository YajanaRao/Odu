package com.yajana.odu.ui.home

import android.graphics.Bitmap
import android.text.format.DateUtils
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yajana.odu.R
import com.yajana.odu.data.DocumentRecord
import com.yajana.odu.data.ViewMode
import com.yajana.odu.pdf.PageImages
import com.yajana.odu.ui.reader.readingPercent
import com.yajana.odu.ui.theme.Literata
import com.yajana.odu.ui.theme.LocalShelfPalette
import com.yajana.odu.ui.theme.LogoTile
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun HomeScreen(viewModel: AppViewModel, onOpen: (String) -> Unit, onCheckForUpdates: () -> Unit) {
    val documents by viewModel.documents.collectAsStateWithLifecycle()
    val status by viewModel.status.collectAsStateWithLifecycle()
    val pendingRemoval by viewModel.removalPrompt.collectAsStateWithLifecycle()
    var url by rememberSaveable { mutableStateOf("") }
    var menuOpen by remember { mutableStateOf(false) }
    var cardMenuId by remember { mutableStateOf<String?>(null) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val pickPdf = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.openUri(uri)
    }
    val busy = status.busy != null
    val shelf = LocalShelfPalette.current
    val removedMessage = stringResource(R.string.removed_from_library)
    val undoLabel = stringResource(R.string.undo)

    LaunchedEffect(pendingRemoval?.id) {
        val pending = pendingRemoval ?: return@LaunchedEffect
        val result = snackbar.showSnackbar(
            message = removedMessage,
            actionLabel = undoLabel,
            duration = SnackbarDuration.Short,
        )
        when (result) {
            SnackbarResult.ActionPerformed -> viewModel.undoRemove()
            SnackbarResult.Dismissed -> viewModel.commitRemoval(pending.id)
        }
    }

    Scaffold(
        containerColor = shelf.background,
        snackbarHost = {
            SnackbarHost(snackbar) { data ->
                Row(
                    modifier = Modifier
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(shelf.onBackground)
                        .padding(horizontal = 16.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = data.visuals.message,
                        color = shelf.background,
                        fontSize = 14.sp,
                        modifier = Modifier.weight(1f),
                    )
                    val action = data.visuals.actionLabel
                    if (action != null) {
                        Text(
                            text = action,
                            color = Color(0xFFCFE0C9),
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp,
                            modifier = Modifier
                                .clickable { data.performAction() }
                                .padding(start = 12.dp, top = 4.dp, bottom = 4.dp),
                        )
                    }
                }
            }
        },
    ) { padding ->
        val hero = documents.firstOrNull()
        val rest = if (documents.size > 1) documents.drop(1) else emptyList()
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 30.dp),
        ) {
            item {
                LibraryHeader(
                    menuOpen = menuOpen,
                    onMenuOpen = { menuOpen = it },
                    onCheckForUpdates = onCheckForUpdates,
                )
            }
            if (hero != null) {
                item {
                    ContinueHero(
                        document = hero,
                        file = viewModel.documentFile(hero.id),
                        onOpen = { onOpen(hero.id) },
                    )
                }
            }
            item {
                ImportRow(
                    url = url,
                    onUrl = { url = it },
                    busy = busy,
                    onOpenLink = { viewModel.openUrl(url) },
                    onChoose = { pickPdf.launch(arrayOf("application/pdf")) },
                )
            }
            if (busy) {
                item {
                    Column(
                        modifier = Modifier.padding(top = 12.dp, start = 4.dp, end = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(status.busy.orEmpty(), style = MaterialTheme.typography.bodyMedium, color = shelf.muted)
                        val fraction = status.progress
                        if (fraction == null) {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = shelf.accent)
                        } else {
                            LinearProgressIndicator(
                                progress = { fraction },
                                modifier = Modifier.fillMaxWidth(),
                                color = shelf.accent,
                            )
                        }
                    }
                }
            }
            if (status.error != null) {
                item {
                    Column(modifier = Modifier.padding(top = 8.dp, start = 4.dp, end = 4.dp)) {
                        Text(status.error.orEmpty(), color = MaterialTheme.colorScheme.error)
                        TextButton(onClick = viewModel::dismissError) { Text(stringResource(R.string.dismiss)) }
                    }
                }
            }
            if (documents.isEmpty()) {
                item { EmptyLibrary() }
            } else {
                item {
                    ShelfHeader(count = documents.size)
                }
                items(rest.chunked(2).size) { rowIndex ->
                    val row = rest.chunked(2)[rowIndex]
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp)
                            .padding(bottom = 22.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        row.forEach { document ->
                            DocumentCell(
                                document = document,
                                file = viewModel.documentFile(document.id),
                                menuOpen = cardMenuId == document.id,
                                onMenuOpen = { open -> cardMenuId = if (open) document.id else null },
                                onOpen = { onOpen(document.id) },
                                onOpenMode = { mode ->
                                    cardMenuId = null
                                    scope.launch {
                                        viewModel.persistViewMode(document, mode)
                                        onOpen(document.id)
                                    }
                                },
                                onRemove = {
                                    cardMenuId = null
                                    viewModel.remove(document)
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun LibraryHeader(
    menuOpen: Boolean,
    onMenuOpen: (Boolean) -> Unit,
    onCheckForUpdates: () -> Unit,
) {
    val shelf = LocalShelfPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 4.dp, end = 4.dp, top = 14.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(LogoTile),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    painter = painterResource(R.drawable.ic_launcher_foreground),
                    contentDescription = null,
                    modifier = Modifier.size(34.dp),
                )
            }
            Text(
                text = stringResource(R.string.app_name),
                color = shelf.onBackground,
                fontSize = 24.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = (-0.48).sp,
            )
            Box(
                modifier = Modifier
                    .padding(start = 0.dp)
                    .width(1.dp)
                    .height(18.dp)
                    .background(shelf.line),
            )
            Text(
                text = stringResource(R.string.app_name_kannada),
                color = shelf.muted,
                fontFamily = FontFamily.Default,
                fontSize = 16.sp,
                lineHeight = 22.4.sp,
                modifier = Modifier.padding(start = 10.dp),
            )
        }
        Box {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clickable { onMenuOpen(true) },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(shelf.card)
                        .border(1.dp, shelf.line, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.more_options), tint = shelf.onBackground)
                }
            }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { onMenuOpen(false) }) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.check_for_updates)) },
                    onClick = {
                        onMenuOpen(false)
                        onCheckForUpdates()
                    },
                )
            }
        }
    }
}

@Composable
private fun ContinueHero(document: DocumentRecord, file: File, onOpen: () -> Unit) {
    val shelf = LocalShelfPalette.current
    val title = displayTitle(document.title)
    val whenOpened = DateUtils.getRelativeTimeSpanString(document.openedAt).toString()
    val percent = readingPercent(document.pageIndex, document.pageCount)
    val progressLine = if (document.pageCount > 0) {
        stringResource(R.string.library_progress, document.pageIndex + 1, document.pageCount)
    } else {
        stringResource(R.string.scan_pages_only)
    }
    val modeLine = if (document.pageCount > 0) {
        stringResource(if (document.viewMode == ViewMode.Page) R.string.original_page else R.string.reflow)
    } else {
        stringResource(R.string.no_text_layer)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp)
            .clip(RoundedCornerShape(28.dp))
            .background(shelf.hero)
            .clickable(onClick = onOpen)
            .padding(18.dp),
        horizontalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        DocumentCover(
            file = file,
            title = document.title,
            sourceLabel = document.sourceLabel,
            pageCount = document.pageCount,
            pageIndex = document.pageIndex,
            renderWidth = 220,
            hero = true,
            showProgress = false,
            modifier = Modifier
                .width(104.dp)
                .height(150.dp),
        )
        Column(modifier = Modifier.weight(1f).height(150.dp)) {
            Text(
                text = stringResource(R.string.continue_reading).uppercase(),
                color = shelf.onHero.copy(alpha = 0.72f),
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.15.sp,
            )
            Text(
                text = title,
                color = shelf.onHero,
                fontFamily = Literata,
                fontWeight = FontWeight.Medium,
                fontSize = 22.sp,
                lineHeight = 25.5.sp,
                letterSpacing = (-0.22).sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
            )
            Text(text = whenOpened, color = shelf.onHero.copy(alpha = 0.72f), fontSize = 13.sp, lineHeight = 17.5.sp)
            Spacer(Modifier.weight(1f))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ProgressRing(percent = percent, color = shelf.onHero)
                Column {
                    Text(progressLine, color = shelf.onHero.copy(alpha = 0.8f), fontSize = 12.5.sp, lineHeight = 16.9.sp)
                    Text(modeLine, color = shelf.onHero.copy(alpha = 0.8f), fontSize = 12.5.sp, lineHeight = 16.9.sp)
                }
                Spacer(Modifier.weight(1f))
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clickable(onClick = onOpen),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(shelf.onHero),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = shelf.hero)
                    }
                }
            }
        }
    }
}

@Composable
private fun ProgressRing(percent: Int, color: Color) {
    Box(modifier = Modifier.size(44.dp), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = 3.5.dp.toPx()
            val inset = stroke / 2f
            drawArc(
                color = color.copy(alpha = 0.22f),
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = Size(size.width - stroke, size.height - stroke),
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
            drawArc(
                color = color,
                startAngle = -90f,
                sweepAngle = 360f * (percent / 100f),
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = Size(size.width - stroke, size.height - stroke),
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
        }
        Text(
            text = "$percent%",
            color = color,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun ImportRow(
    url: String,
    onUrl: (String) -> Unit,
    busy: Boolean,
    onOpenLink: () -> Unit,
    onChoose: () -> Unit,
) {
    val shelf = LocalShelfPalette.current
    val linkLabel = stringResource(R.string.pdf_link)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .height(52.dp)
                .clip(RoundedCornerShape(26.dp))
                .background(shelf.card)
                .border(1.dp, shelf.line, RoundedCornerShape(26.dp))
                .padding(start = 16.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_link),
                contentDescription = null,
                tint = shelf.muted,
                modifier = Modifier.size(18.dp),
            )
            BasicTextField(
                value = url,
                onValueChange = onUrl,
                enabled = !busy,
                singleLine = true,
                textStyle = TextStyle(color = shelf.onBackground, fontSize = 15.sp),
                cursorBrush = SolidColor(shelf.accent),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = { if (url.isNotBlank() && !busy) onOpenLink() }),
                modifier = Modifier
                    .weight(1f)
                    .semantics { contentDescription = linkLabel },
                decorationBox = { inner ->
                    Box {
                        if (url.isEmpty()) {
                            Text(linkLabel, color = shelf.muted, fontSize = 15.sp)
                        }
                        inner()
                    }
                },
            )
            val enabled = !busy && url.isNotBlank()
            Box(
                modifier = Modifier
                    .height(40.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(shelf.accent.copy(alpha = if (enabled) 1f else 0.4f))
                    .clickable(enabled = enabled, onClick = onOpenLink)
                    .padding(horizontal = 14.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.open_link),
                    color = shelf.onAccent,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(shelf.tonal)
                .clickable(enabled = !busy, onClick = onChoose),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_folder_add),
                contentDescription = stringResource(R.string.choose_pdf),
                tint = shelf.onTonal,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun ShelfHeader(count: Int) {
    val shelf = LocalShelfPalette.current
    val countLabel = if (count == 1) {
        stringResource(R.string.document_count_one)
    } else {
        stringResource(R.string.document_count_many, count)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 4.dp, end = 4.dp, top = 24.dp, bottom = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.library),
            color = shelf.onBackground,
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = (-0.17).sp,
        )
        Text(text = countLabel, color = shelf.muted, fontSize = 13.sp)
    }
}

@Composable
private fun DocumentCell(
    document: DocumentRecord,
    file: File,
    menuOpen: Boolean,
    onMenuOpen: (Boolean) -> Unit,
    onOpen: () -> Unit,
    onOpenMode: (ViewMode) -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shelf = LocalShelfPalette.current
    val title = displayTitle(document.title)
    val whenOpened = DateUtils.getRelativeTimeSpanString(document.openedAt).toString()
    val meta = if (document.pageCount > 0) {
        "${readingPercent(document.pageIndex, document.pageCount)}% · $whenOpened"
    } else {
        "${stringResource(R.string.scan_only)} · $whenOpened"
    }
    Column(modifier = modifier) {
        Box {
            DocumentCover(
                file = file,
                title = document.title,
                sourceLabel = document.sourceLabel,
                pageCount = document.pageCount,
                pageIndex = document.pageIndex,
                renderWidth = 360,
                hero = false,
                showProgress = document.pageCount > 0,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f / 1.44f)
                    .clickable(onClick = onOpen),
            )
            Box(modifier = Modifier.align(Alignment.TopEnd).padding(2.dp)) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clickable { onMenuOpen(true) },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF161614).copy(alpha = if (menuOpen) 0.80f else 0.46f))
                            .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Filled.MoreVert,
                            contentDescription = stringResource(R.string.more_options),
                            tint = Color.White,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                DropdownMenu(
                    expanded = menuOpen,
                    onDismissRequest = { onMenuOpen(false) },
                    modifier = Modifier.defaultMinSize(minWidth = 208.dp),
                    shape = RoundedCornerShape(16.dp),
                    containerColor = shelf.card,
                ) {
                    Text(
                        text = title,
                        color = shelf.muted,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.open_in_reflow), fontSize = 14.5.sp) },
                        leadingIcon = {
                            Icon(painterResource(R.drawable.ic_reflow), contentDescription = null, tint = shelf.muted)
                        },
                        onClick = { onOpenMode(ViewMode.Reflow) },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.open_in_page_view), fontSize = 14.5.sp) },
                        leadingIcon = {
                            Icon(painterResource(R.drawable.ic_page), contentDescription = null, tint = shelf.muted)
                        },
                        onClick = { onOpenMode(ViewMode.Page) },
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp), color = shelf.line)
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.remove_from_library), fontSize = 14.5.sp) },
                        leadingIcon = {
                            Icon(
                                Icons.Filled.Delete,
                                contentDescription = stringResource(R.string.remove_document, title),
                                tint = shelf.muted,
                            )
                        },
                        onClick = onRemove,
                    )
                }
            }
        }
        Text(
            text = title,
            color = shelf.onBackground,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            lineHeight = 19.2.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .padding(start = 2.dp, end = 2.dp, top = 10.dp)
                .clickable(onClick = onOpen),
        )
        Text(
            text = meta,
            color = shelf.muted,
            fontSize = 12.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .padding(start = 2.dp, end = 2.dp, top = 3.dp)
                .clickable(onClick = onOpen),
        )
    }
}

@Composable
private fun EmptyLibrary() {
    val shelf = LocalShelfPalette.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 56.dp, start = 20.dp, end = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(shelf.tonal),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_file),
                contentDescription = null,
                tint = shelf.onTonal,
                modifier = Modifier.size(30.dp),
            )
        }
        Text(
            text = stringResource(R.string.library_empty_title),
            color = shelf.onBackground,
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(top = 16.dp, bottom = 6.dp),
        )
        Text(
            text = stringResource(R.string.recent_empty),
            color = shelf.muted,
            fontSize = 14.5.sp,
        )
    }
}

@Composable
private fun DocumentCover(
    file: File,
    title: String,
    sourceLabel: String,
    pageCount: Int,
    pageIndex: Int,
    renderWidth: Int,
    hero: Boolean,
    showProgress: Boolean,
    modifier: Modifier = Modifier,
) {
    var bitmap by remember(file.path) { mutableStateOf<Bitmap?>(null) }
    var missing by remember(file.path) { mutableStateOf(false) }
    LaunchedEffect(file.path) {
        if (!file.exists()) {
            missing = true
            return@LaunchedEffect
        }
        val rendered = withContext(Dispatchers.IO) {
            runCatching {
                PageImages(file).use { images -> images.render(0, renderWidth) }
            }.getOrNull()
        }
        bitmap = rendered?.copy(Bitmap.Config.ARGB_8888, false)
        rendered?.recycle()
        missing = rendered == null
    }
    val shape = if (hero) {
        RoundedCornerShape(topStart = 6.dp, topEnd = 10.dp, bottomEnd = 10.dp, bottomStart = 6.dp)
    } else {
        RoundedCornerShape(topStart = 6.dp, topEnd = 12.dp, bottomEnd = 12.dp, bottomStart = 6.dp)
    }
    val current = bitmap
    Box(
        modifier = modifier
            .shadow(if (hero) 10.dp else 6.dp, shape)
            .clip(shape)
            .background(if (current != null) Color.White else coverTone(title).first)
            .border(1.dp, Color.Black.copy(alpha = 0.06f), shape)
            .testTag(if (current != null) "cover-ready" else "cover-empty"),
    ) {
        if (current != null) {
            Image(
                bitmap = current.asImageBitmap(),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        } else if (missing && !file.exists()) {
            Column(
                modifier = Modifier.fillMaxSize().padding(bottom = 18.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(painterResource(R.drawable.ic_file), contentDescription = null, tint = Color(0xFF8A847A), modifier = Modifier.size(if (hero) 22.dp else 34.dp))
                Text(stringResource(R.string.no_cover), color = Color(0xFF8A847A), fontSize = 10.sp, modifier = Modifier.padding(top = 6.dp))
            }
        } else {
            TypographicCover(title = title, sourceLabel = sourceLabel, hero = hero)
        }
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .fillMaxHeight()
                .width(6.dp)
                .background(Brush.horizontalGradient(listOf(Color.Black.copy(alpha = 0.24f), Color.Transparent))),
        )
        if (pageCount == 0) {
            Text(
                text = stringResource(R.string.scan_only).uppercase(),
                color = Color(0xFFF7F5F2),
                fontSize = if (hero) 9.sp else 10.5.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.42.sp,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = if (hero) 10.dp else 12.dp, bottom = if (hero) 8.dp else 10.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color(0xFF1C1B19).copy(alpha = 0.82f))
                    .padding(horizontal = if (hero) 6.dp else 8.dp, vertical = if (hero) 3.dp else 4.dp),
            )
        } else if (showProgress) {
            val fraction = readingPercent(pageIndex, pageCount) / 100f
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(start = 10.dp, end = 10.dp, bottom = 10.dp)
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color.White.copy(alpha = 0.60f)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(fraction.coerceIn(0f, 1f))
                        .background(Color(0xFF1F3A4D)),
                )
            }
        }
    }
}

@Composable
private fun TypographicCover(title: String, sourceLabel: String, hero: Boolean) {
    val (background, foreground) = coverTone(title)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(background)
            .padding(
                start = if (hero) 10.dp else 11.dp,
                end = if (hero) 10.dp else 11.dp,
                top = if (hero) 12.dp else 14.dp,
                bottom = if (hero) 10.dp else 24.dp,
            ),
    ) {
        Text(
            text = coverTitle(title),
            color = foreground,
            fontSize = if (hero) 12.5.sp else 18.sp,
            fontWeight = FontWeight.Medium,
            lineHeight = if (hero) 14.3.sp else 20.9.sp,
            letterSpacing = (-0.01).sp * if (hero) 12.5f else 18f,
            maxLines = 6,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(end = if (hero) 0.dp else 32.dp),
        )
        Box(
            modifier = Modifier
                .padding(vertical = 5.dp)
                .fillMaxWidth()
                .height(1.dp)
                .background(foreground.copy(alpha = 0.5f)),
        )
        Spacer(Modifier.weight(1f))
        Text(
            text = sourceLabel.ifBlank { "PDF" }.uppercase(),
            color = foreground.copy(alpha = 0.75f),
            fontSize = if (hero) 7.5.sp else 9.sp,
            letterSpacing = 0.7.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private fun coverTone(title: String): Pair<Color, Color> {
    val tones = listOf(
        Color(0xFF1F3A4D) to Color(0xFFF3EFE6),
        Color(0xFFE6E0D6) to Color(0xFF1F3A4D),
        Color(0xFFC4B49A) to Color(0xFF1C1B19),
        Color(0xFFF7F5F2) to Color(0xFF1F3A4D),
        Color(0xFF2F4434) to Color(0xFFF1F4EC),
    )
    val index = (title.hashCode().and(Int.MAX_VALUE)) % tones.size
    return tones[index]
}
