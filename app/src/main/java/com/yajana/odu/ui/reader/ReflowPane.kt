package com.yajana.odu.ui.reader

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import com.yajana.odu.data.LineSpacing
import com.yajana.odu.data.PageMargin
import com.yajana.odu.R
import com.yajana.odu.pdf.PageImages
import com.yajana.odu.ui.theme.Literata
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import odu.reflow.BlockStyle
import odu.reflow.ReadingBlock
import odu.reflow.TextLink

@Composable
fun ReflowPane(
    blocks: List<ReadingBlock>,
    initialIndex: Int,
    fontScale: Float,
    onVisibleIndex: (Int) -> Unit,
    pictures: Map<String, Bitmap> = emptyMap(),
    pageImages: PageImages? = null,
    jump: PageJump? = null,
    onJumpConsumed: (Long) -> Unit = {},
    onOpenImage: (String) -> Unit = {},
    onOpenUri: (String) -> Unit = {},
    onOpenPage: (Int) -> Unit = {},
    margin: PageMargin = PageMargin.Medium,
    spacing: LineSpacing = LineSpacing.Medium,
    modifier: Modifier = Modifier,
) {
    val start = initialIndex.coerceIn(0, (blocks.size - 1).coerceAtLeast(0))
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = start)
    LaunchedEffect(listState) {
        snapshotFlow { listState.firstVisibleItemIndex }
            .distinctUntilChanged()
            .drop(1)
            .collect(onVisibleIndex)
    }
    LaunchedEffect(Unit) {
        if (listState.firstVisibleItemIndex != start) listState.scrollToItem(start)
    }
    LaunchedEffect(jump?.id) {
        val request = jump ?: return@LaunchedEffect
        try {
            val index = blocks.indexOfFirst { it.pageIndex >= request.page }
            if (index >= 0) listState.scrollToItem(index)
        } finally {
            onJumpConsumed(request.id)
        }
    }
    val body = bodyStyle(fontScale, spacing)
    val side = pageMargin(margin)
    val column = with(LocalDensity.current) { (body.fontSize.toPx() * MeasureEm).toDp() } + side * 2
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxHeight()
                .widthIn(max = column),
            contentPadding = PaddingValues(start = side, end = side, top = 60.dp, bottom = 96.dp),
        ) {
            itemsIndexed(blocks, key = { index, _ -> index }) { index, block ->
                val previous = blocks.getOrNull(index - 1)
                val card = pageCardBlock(block)
                val previousCard = previous != null && pageCardBlock(previous)
                if (card && index > 0 && !previousCard) QuietDivider()
                when (block.style) {
                    BlockStyle.Image -> PictureBlock(block, pictures[block.imageKey], onOpenImage)
                    BlockStyle.Region -> RegionBlock(block, pageImages, onOpenPage)
                    else -> {
                        val heading = block.style == BlockStyle.Heading
                        val gap = gapEm(heading, previous?.style == BlockStyle.Heading)
                        val top = with(LocalDensity.current) { (body.fontSize.toPx() * gap).toDp() }
                        SelectionContainer {
                            Text(
                                text = linkedText(block, onOpenUri, onOpenPage),
                                style = if (heading) headingStyle(block.level, fontScale, spacing) else body,
                                modifier = Modifier.padding(top = if (index == 0) 0.dp else top),
                            )
                        }
                    }
                }
                if (card) QuietDivider()
            }
        }
    }
}

@Composable
private fun PictureBlock(block: ReadingBlock, bitmap: Bitmap?, onOpenImage: (String) -> Unit) {
    val key = block.imageKey
    val alt = block.alt
    Column(Modifier.padding(vertical = 12.dp)) {
        if (bitmap != null && key != null) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = alt ?: "Figure",
                contentScale = ContentScale.FillWidth,
                modifier = Modifier
                    .fillMaxWidth(figureWidthFraction(block))
                    .clickable { onOpenImage(key) },
            )
        }
        if (!alt.isNullOrBlank()) {
            Text(alt, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun RegionBlock(block: ReadingBlock, pageImages: PageImages?, onOpenPage: (Int) -> Unit) {
    var bitmap by androidx.compose.runtime.remember(block.pageIndex, block.left, block.top, block.right, block.bottom) {
        mutableStateOf<Bitmap?>(null)
    }
    LaunchedEffect(block, pageImages) {
        val images = pageImages ?: return@LaunchedEffect
        bitmap = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            runCatching {
                images.renderCrop(block.pageIndex, block.left, block.top, block.right, block.bottom)
            }.getOrNull()
        }
    }
    val current = bitmap
    if (current != null) {
        Column(Modifier.padding(vertical = 12.dp)) {
            Image(
                bitmap = current.asImageBitmap(),
                contentDescription = block.text,
                contentScale = ContentScale.FillWidth,
                modifier = Modifier
                    .fillMaxWidth(figureWidthFraction(block))
                    .clip(RoundedCornerShape(4.dp))
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(4.dp))
                    .clickable { onOpenPage(block.pageIndex) },
            )
            Text(
                text = stringResource(R.string.kept_as_crop),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
    }
}

@Composable
private fun linkedText(
    block: ReadingBlock,
    onOpenUri: (String) -> Unit,
    onOpenPage: (Int) -> Unit,
) = buildAnnotatedString {
    if (block.links.isEmpty()) {
        append(block.text)
        return@buildAnnotatedString
    }
    val sorted = block.links.sortedBy { it.start }
    var cursor = 0
    for (link in sorted) {
        val start = link.start.coerceIn(0, block.text.length)
        val end = link.end.coerceIn(start, block.text.length)
        if (cursor < start) append(block.text.substring(cursor, start))
        if (start < end) {
            withLink(linkAnnotation(link, onOpenUri, onOpenPage)) {
                append(block.text.substring(start, end))
            }
        }
        cursor = end
    }
    if (cursor < block.text.length) append(block.text.substring(cursor))
}

private fun linkAnnotation(
    link: TextLink,
    onOpenUri: (String) -> Unit,
    onOpenPage: (Int) -> Unit,
): LinkAnnotation {
    return LinkAnnotation.Clickable(
        tag = link.uri ?: "page:${link.targetPage}",
        styles = TextLinkStyles(style = SpanStyle(textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline)),
    ) {
        val uri = link.uri
        val page = link.targetPage
        when {
            uri != null -> onOpenUri(uri)
            page != null -> onOpenPage(page)
        }
    }
}

@Composable
private fun bodyStyle(scale: Float, spacing: LineSpacing): TextStyle {
    val size = bodySize(scale)
    return MaterialTheme.typography.bodyLarge.copy(
        fontFamily = Literata,
        fontSize = size,
        lineHeight = size * lineHeightRatio(spacing),
        color = MaterialTheme.colorScheme.onBackground,
    )
}

@Composable
private fun headingStyle(level: Int, scale: Float, spacing: LineSpacing): TextStyle {
    val size = headingSize(level, scale)
    val title = level <= 1
    return MaterialTheme.typography.titleLarge.copy(
        fontFamily = Literata,
        fontWeight = FontWeight.SemiBold,
        fontSize = size,
        lineHeight = size * if (title) 1.22f else 1.3f,
        letterSpacing = if (title) (-0.012).em else 0.em,
        color = MaterialTheme.colorScheme.onBackground,
    )
}

@Composable
private fun QuietDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(vertical = 10.dp),
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
    )
}

internal fun figureWidthFraction(block: ReadingBlock): Float {
    val pageWidth = block.pageWidth
    val width = block.right - block.left
    if (pageWidth <= 1f || width <= 0f) return 1f
    return (width / pageWidth).coerceIn(0.08f, 1f)
}

internal fun pageCardBlock(block: ReadingBlock): Boolean {
    if (block.style != BlockStyle.Region) return false
    val pageWidth = block.pageWidth
    val pageHeight = block.pageHeight
    val width = block.right - block.left
    val height = block.bottom - block.top
    if (pageWidth > 1f && pageHeight > 1f) {
        return width >= pageWidth * 0.92f && height >= pageHeight * 0.92f
    }
    return block.left <= 1f && block.top <= 1f && width >= 200f && height >= 200f
}
