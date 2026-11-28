package odu.reflow

import kotlin.math.abs
import kotlin.math.min

internal fun buildParagraphs(lines: List<PlacedLine>): List<ReadingBlock> {
    if (lines.isEmpty()) return emptyList()
    val bodySize = bodyFontSize(lines.map { it.line })
    val groups = mutableListOf<MutableList<PlacedLine>>()
    for (placed in lines) {
        if (isHeading(placed.line, bodySize)) {
            groups.add(mutableListOf(placed))
            continue
        }
        val current = groups.lastOrNull()
        val previous = current?.lastOrNull()
        val currentIsHeading = current != null && current.size == 1 && isHeading(current.first().line, bodySize)
        if (current == null || previous == null || currentIsHeading || shouldBreak(previous, placed)) {
            groups.add(mutableListOf(placed))
        } else {
            current.add(placed)
        }
    }
    return groups.mapNotNull { group -> toBlock(group, bodySize) }
}

private fun toBlock(group: List<PlacedLine>, bodySize: Float): ReadingBlock? {
    val text = joinLineTexts(group.map { it.line })
    if (text.isBlank()) return null
    val heading = group.size == 1 && isHeading(group.first().line, bodySize)
    val level = when {
        !heading -> 0
        group.first().line.fontSize >= bodySize * 1.5f -> 1
        else -> 2
    }
    return ReadingBlock(
        text = text,
        style = if (heading) BlockStyle.Heading else BlockStyle.Body,
        pageIndex = group.first().line.pageIndex,
        level = level,
    )
}

private fun bodyFontSize(lines: List<Line>): Float {
    if (lines.isEmpty()) return 12f
    val buckets = lines.groupBy { (it.fontSize * 2f).toInt() }
    val dominant = buckets.maxBy { it.value.size }.value
    return dominant.map { it.fontSize }.average().toFloat()
}

private fun isHeading(line: Line, bodySize: Float): Boolean {
    return line.fontSize >= bodySize * 1.2f && line.text.length <= 80
}

private fun shouldBreak(previous: PlacedLine, next: PlacedLine): Boolean {
    val before = previous.line
    val after = next.line
    if (abs(before.fontSize - after.fontSize) > 0.8f) return true
    if (!overlapsHorizontally(before, after)) return true
    if (before.pageIndex != after.pageIndex) {
        return !endsWithBreakHyphen(before.text)
    }
    val gap = after.top - before.bottom
    if (gap < -before.fontSize * 0.25f) return true
    if (gap > before.fontSize * 1.05f) return true
    val short = before.right < previous.columnRight - before.fontSize * 2.4f
    if (short && !endsWithBreakHyphen(before.text)) return true
    return false
}

private fun overlapsHorizontally(first: Line, second: Line): Boolean {
    val overlap = min(first.right, second.right) - maxOf(first.left, second.left)
    val narrower = min(first.width, second.width).coerceAtLeast(1f)
    return overlap > narrower * 0.35f
}

private fun joinLineTexts(lines: List<Line>): String {
    val builder = StringBuilder()
    for (line in lines) {
        val piece = line.text.trim()
        if (piece.isEmpty()) continue
        if (builder.isEmpty()) {
            builder.append(piece)
            continue
        }
        if (endsWithBreakHyphen(builder) && piece.first().isLowerCase()) {
            builder.deleteAt(builder.lastIndex)
            if (builder.lastOrNull() == '\u00AD') builder.deleteAt(builder.lastIndex)
            builder.append(piece)
        } else {
            builder.append(' ')
            builder.append(piece)
        }
    }
    return builder.toString().replace('\u00AD', '-')
}

private fun endsWithBreakHyphen(text: CharSequence): Boolean {
    val last = text.lastOrNull() ?: return false
    return last == '-' || last == '\u00AD'
}
