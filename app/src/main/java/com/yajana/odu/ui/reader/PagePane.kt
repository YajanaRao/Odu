package com.yajana.odu.ui.reader

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.yajana.odu.R
import com.yajana.odu.pdf.PageImages
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.isActive
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.withContext

@Composable
fun PagePane(
    images: PageImages,
    initialPage: Int,
    onVisiblePage: (Int) -> Unit,
    jump: PageJump? = null,
    onJumpConsumed: (Long) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val start = initialPage.coerceIn(0, (images.pageCount - 1).coerceAtLeast(0))
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = start)
    LaunchedEffect(listState) {
        snapshotFlow { listState.firstVisibleItemIndex }
            .distinctUntilChanged()
            .drop(1)
            .collect(onVisiblePage)
    }
    LaunchedEffect(Unit) {
        if (listState.firstVisibleItemIndex != start) listState.scrollToItem(start)
    }
    LaunchedEffect(jump?.id) {
        val request = jump ?: return@LaunchedEffect
        try {
            listState.scrollToItem(request.page.coerceIn(0, (images.pageCount - 1).coerceAtLeast(0)))
        } finally {
            onJumpConsumed(request.id)
        }
    }
    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentPadding = PaddingValues(top = 12.dp, bottom = 72.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(images.pageCount, key = { it }) { index ->
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
            ) {
                val widthPx = with(LocalDensity.current) { maxWidth.roundToPx() }.coerceIn(1, 1800)
                PdfPageImage(images, index, images.pageCount, widthPx)
            }
        }
    }
}

@Composable
private fun PdfPageImage(images: PageImages, index: Int, pageCount: Int, widthPx: Int) {
    var bitmap by remember(images, index, widthPx) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(images, index, widthPx) {
        val rendered = withContext(Dispatchers.Default) {
            runCatching { images.render(index, widthPx) }.getOrNull()
        }
        if (!isActive) {
            rendered?.recycle()
            return@LaunchedEffect
        }
        bitmap = rendered
    }
    DisposableEffect(images, index, widthPx) {
        onDispose { bitmap = null }
    }
    val current = bitmap
    if (current == null) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.77f)
                .background(MaterialTheme.colorScheme.surface),
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator()
        }
    } else {
        Image(
            bitmap = current.asImageBitmap(),
            contentDescription = stringResource(R.string.page_image, index + 1, pageCount),
            modifier = Modifier.fillMaxWidth(),
            contentScale = ContentScale.FillWidth,
        )
    }
}
