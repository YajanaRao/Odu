package com.yajana.odu.ui.reader

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import odu.reflow.BlockStyle
import odu.reflow.ReadingBlock

@Composable
fun ReflowPane(
    blocks: List<ReadingBlock>,
    initialIndex: Int,
    fontScale: Float,
    onVisibleIndex: (Int) -> Unit,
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
    val body = bodyStyle(fontScale)
    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 22.dp, vertical = 12.dp),
    ) {
        itemsIndexed(blocks, key = { index, _ -> index }) { _, block ->
            val heading = block.style == BlockStyle.Heading
            SelectionContainer {
                Text(
                    text = block.text,
                    style = if (heading) headingStyle(block.level, fontScale) else body,
                    modifier = Modifier.padding(
                        top = if (heading) 18.dp else 10.dp,
                        bottom = 2.dp,
                    ),
                )
            }
        }
    }
}

@Composable
private fun bodyStyle(scale: Float): TextStyle {
    val size = 18f * scale
    return MaterialTheme.typography.bodyLarge.copy(
        fontFamily = FontFamily.Serif,
        fontSize = size.sp,
        lineHeight = (size * 1.5f).sp,
        color = MaterialTheme.colorScheme.onBackground,
    )
}

@Composable
private fun headingStyle(level: Int, scale: Float): TextStyle {
    val size = (if (level <= 1) 28f else 22f) * scale
    return MaterialTheme.typography.headlineSmall.copy(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.SemiBold,
        fontSize = size.sp,
        lineHeight = (size * 1.25f).sp,
        color = MaterialTheme.colorScheme.onBackground,
    )
}
