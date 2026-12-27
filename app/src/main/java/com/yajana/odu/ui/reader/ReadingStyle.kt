package com.yajana.odu.ui.reader

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yajana.odu.data.LineSpacing
import com.yajana.odu.data.PageMargin
import kotlin.math.roundToInt

/** About 68 characters at a typical serif width of half an em, inside the 60–75 range. */
internal const val MeasureEm = 34f

internal const val HeadingScale = 1.32f
internal const val SubheadingScale = 1.12f
internal const val BodyGapEm = 0.75f
internal const val HeadingGapEm = 1.15f
internal const val AfterHeadingEm = 0.4f

internal fun lineHeightRatio(spacing: LineSpacing): Float = when (spacing) {
    LineSpacing.Tight -> 1.32f
    LineSpacing.Medium -> 1.45f
    LineSpacing.Loose -> 1.68f
}

fun pageMargin(margin: PageMargin): Dp = when (margin) {
    PageMargin.Narrow -> 12.dp
    PageMargin.Medium -> 20.dp
    PageMargin.Wide -> 36.dp
}

fun bodySize(scale: Float): TextUnit = (18f * scale).sp

fun headingSize(level: Int, scale: Float): TextUnit {
    val factor = if (level <= 1) HeadingScale else SubheadingScale
    return (18f * scale * factor).sp
}

fun readingPercent(index: Int, count: Int): Int {
    if (count <= 1) return if (count == 1) 100 else 0
    val fraction = index.coerceIn(0, count - 1) / (count - 1f)
    return (fraction * 100).roundToInt()
}

fun gapEm(heading: Boolean, followsHeading: Boolean): Float = when {
    heading -> HeadingGapEm
    followsHeading -> AfterHeadingEm
    else -> BodyGapEm
}
