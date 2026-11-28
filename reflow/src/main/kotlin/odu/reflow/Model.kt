package odu.reflow

/**
 * A word or short text run on a page.
 * Origin is the top-left of the page. X grows right, Y grows down. Units are PDF points.
 */
data class TextRun(
    val text: String,
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
    val fontSize: Float,
) {
    val width: Float get() = right - left
    val height: Float get() = (bottom - top).coerceAtLeast(fontSize * 0.6f)
    val centerX: Float get() = (left + right) / 2f
    val centerY: Float get() = (top + bottom) / 2f
}

data class PageText(
    val pageIndex: Int,
    val width: Float,
    val height: Float,
    val runs: List<TextRun>,
)

enum class BlockStyle {
    Body,
    Heading,
}

data class ReadingBlock(
    val text: String,
    val style: BlockStyle,
    val pageIndex: Int,
    val level: Int = 0,
)
