package odu.reflow

internal data class PlacedLine(
    val line: Line,
    val columnRight: Float,
)

internal fun orderPage(lines: List<Line>, pageWidth: Float): List<PlacedLine> {
    if (lines.isEmpty()) return emptyList()
    val gutter = detectGutter(lines, pageWidth)
    if (gutter == null) {
        val sorted = lines.sortedBy { it.top }
        val right = sorted.maxOf { it.right }
        return sorted.map { PlacedLine(it, right) }
    }
    val sorted = lines.sortedWith(compareBy({ it.top }, { it.left }))
    val placed = mutableListOf<PlacedLine>()
    var index = 0
    while (index < sorted.size) {
        val line = sorted[index]
        if (spansGutter(line, gutter)) {
            placed.add(PlacedLine(line, line.right))
            index += 1
            continue
        }
        val segment = mutableListOf<Line>()
        while (index < sorted.size && !spansGutter(sorted[index], gutter)) {
            segment.add(sorted[index])
            index += 1
        }
        val left = segment.filter { it.centerX < gutter }.sortedBy { it.top }
        val right = segment.filter { it.centerX >= gutter }.sortedBy { it.top }
        val leftEdge = left.maxOfOrNull { it.right } ?: gutter
        val rightEdge = right.maxOfOrNull { it.right } ?: gutter
        placed.addAll(left.map { PlacedLine(it, leftEdge) })
        placed.addAll(right.map { PlacedLine(it, rightEdge) })
    }
    return placed
}

internal fun detectGutter(lines: List<Line>, pageWidth: Float): Float? {
    if (lines.size < 4) return null
    val contentLeft = lines.minOf { it.left }
    val contentRight = lines.maxOf { it.right }
    val span = contentRight - contentLeft
    if (span < pageWidth * 0.45f) return null
    val narrow = lines.filter { it.width < span * 0.72f }
    if (narrow.size < 4) return null
    val bins = 48
    val coverage = IntArray(bins)
    for (line in narrow) {
        val start = (((line.left - contentLeft) / span) * bins).toInt().coerceIn(0, bins - 1)
        val end = (((line.right - contentLeft) / span) * bins).toInt().coerceIn(0, bins - 1)
        for (bin in start..end) coverage[bin] += 1
    }
    val from = (bins * 0.30f).toInt()
    val to = (bins * 0.70f).toInt()
    var bestBin = -1
    var best = Int.MAX_VALUE
    for (bin in from..to) {
        if (coverage[bin] < best) {
            best = coverage[bin]
            bestBin = bin
        }
    }
    if (bestBin < 0 || best > narrow.size * 0.12f) return null
    val gutter = contentLeft + (bestBin + 0.5f) / bins * span
    val leftCount = narrow.count { it.right < gutter + 4f }
    val rightCount = narrow.count { it.left > gutter - 4f }
    if (leftCount < 2 || rightCount < 2) return null
    return gutter
}

private fun spansGutter(line: Line, gutter: Float): Boolean {
    return line.left < gutter - 8f && line.right > gutter + 8f
}
