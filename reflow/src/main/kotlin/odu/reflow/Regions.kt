package odu.reflow

internal data class TableRegion(
    val runs: List<TextRun>,
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
)

internal fun findTables(runs: List<TextRun>): List<TableRegion> {
    val usable = runs.filter { it.text.isNotBlank() }
    if (usable.size < 9) return emptyList()
    val heights = usable.map { it.height }.sorted()
    val tolerance = kotlin.math.max(2f, heights[heights.size / 2] * 0.55f)
    val rows = mutableListOf<MutableList<TextRun>>()
    val baselines = mutableListOf<Float>()
    for (run in usable.sortedBy { it.bottom }) {
        val index = baselines.indexOfFirst { kotlin.math.abs(it - run.bottom) <= tolerance }
        if (index < 0) {
            rows.add(mutableListOf(run))
            baselines.add(run.bottom)
        } else {
            rows[index].add(run)
        }
    }
    val tabular = rows.map { row ->
        row.sortBy { it.left }
        row.size >= 3 && row.all { it.text.length <= 8 }
    }
    val regions = mutableListOf<TableRegion>()
    var start = 0
    while (start < rows.size) {
        if (!tabular[start]) {
            start += 1
            continue
        }
        var end = start
        while (end + 1 < rows.size && tabular[end + 1] && aligned(rows[start], rows[end + 1])) end += 1
        if (end - start + 1 >= 3) {
            val cells = rows.subList(start, end + 1).flatten()
            regions += TableRegion(
                runs = cells,
                left = cells.minOf { it.left },
                top = cells.minOf { it.top },
                right = cells.maxOf { it.right },
                bottom = cells.maxOf { it.bottom },
            )
        }
        start = end + 1
    }
    return regions
}

private fun aligned(reference: List<TextRun>, other: List<TextRun>): Boolean {
    if (reference.size != other.size) return false
    return reference.zip(other).all { (left, right) -> kotlin.math.abs(left.left - right.left) <= 8f }
}

internal fun tableText(region: TableRegion): String {
    val rows = region.runs.groupBy { (it.top / 4f).toInt() }.toSortedMap()
    return rows.values.joinToString(" ") { row ->
        row.sortedBy { it.left }.joinToString(" ") { it.text.trim() }
    }
}

internal data class FigureRegion(
    val runs: List<TextRun>,
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
)

internal fun findFigures(page: PageText, consumed: Set<TextRun> = emptySet()): List<FigureRegion> {
    val frames = page.frames.filter { frame ->
        val width = frame.right - frame.left
        val height = frame.bottom - frame.top
        width > 0.4f || height > 0.4f
    }
    if (frames.size < 3) return emptyList()
    val drawings = frames.filterNot { isolatedRule(it, frames) }
    if (drawings.size < 3) return emptyList()
    val clusters = clusterFrames(drawings)
    val available = page.runs.filter { it !in consumed && it.text.isNotBlank() }
    return clusters.mapNotNull { cluster -> figureFrom(cluster, available, page) }
}

internal fun figureText(region: FigureRegion): String {
    return region.runs.sortedWith(compareBy({ it.top }, { it.left })).joinToString(" ") { it.text.trim() }
}

private fun isolatedRule(frame: PageFrame, frames: List<PageFrame>): Boolean {
    if (!thinRule(frame)) return false
    return frames.none { other -> other !== frame && !thinRule(other) && near(frame, other, 16f) }
}

private fun thinRule(frame: PageFrame): Boolean {
    val width = frame.right - frame.left
    val height = frame.bottom - frame.top
    return (height <= 2.8f && width >= 18f) || (width <= 2.8f && height >= 18f)
}

private fun clusterFrames(frames: List<PageFrame>): List<List<PageFrame>> {
    val parent = IntArray(frames.size) { it }
    fun find(index: Int): Int {
        var current = index
        while (parent[current] != current) {
            parent[current] = parent[parent[current]]
            current = parent[current]
        }
        return current
    }
    fun union(left: Int, right: Int) {
        val a = find(left)
        val b = find(right)
        if (a != b) parent[b] = a
    }
    for (i in frames.indices) {
        for (j in i + 1 until frames.size) {
            if (near(frames[i], frames[j], 18f)) union(i, j)
        }
    }
    return frames.indices.groupBy { find(it) }.values.map { indexes -> indexes.map { frames[it] } }
}

private fun figureFrom(cluster: List<PageFrame>, runs: List<TextRun>, page: PageText): FigureRegion? {
    if (cluster.size < 3) return null
    var left = cluster.minOf { it.left }
    var top = cluster.minOf { it.top }
    var right = cluster.maxOf { it.right }
    var bottom = cluster.maxOf { it.bottom }
    val width = right - left
    val height = bottom - top
    if (width < 36f || height < 28f) return null
    val labels = runs.filter { run -> figureLabel(run, left, top, right, bottom) }
    val caption = captionRuns(runs, left, top, right, bottom, page)
    val kept = (labels + caption).distinct()
    if (kept.isEmpty() && cluster.size < 6) return null
    if (kept.isNotEmpty()) {
        left = minOf(left, kept.minOf { it.left })
        top = minOf(top, kept.minOf { it.top })
        right = maxOf(right, kept.maxOf { it.right })
        bottom = maxOf(bottom, kept.maxOf { it.bottom })
    }
    val pad = 4f
    return FigureRegion(
        runs = kept,
        left = (left - pad).coerceAtLeast(0f),
        top = (top - pad).coerceAtLeast(0f),
        right = (right + pad).coerceAtMost(page.width),
        bottom = (bottom + pad).coerceAtMost(page.height),
    )
}

private fun figureLabel(run: TextRun, left: Float, top: Float, right: Float, bottom: Float): Boolean {
    val pad = 22f
    val inside = run.centerX in (left - pad)..(right + pad) && run.centerY in (top - pad)..(bottom + pad)
    if (!inside) return false
    val rotated = kotlin.math.abs(run.rotation) >= 30f
    val short = run.text.trim().length <= 28
    val overlaps = run.right > left && run.left < right && run.bottom > top && run.top < bottom
    return rotated || overlaps || short
}

private fun captionRuns(
    runs: List<TextRun>,
    left: Float,
    top: Float,
    right: Float,
    bottom: Float,
    page: PageText,
): List<TextRun> {
    val lines = groupLines(runs, page.pageIndex, page.width)
    return lines.filter { line ->
        captionLine(line.text) && (
            (line.bottom <= top + 8f && top - line.bottom <= 28f) ||
                (line.top >= bottom - 8f && line.top - bottom <= 28f)
            ) && line.right > left - 12f && line.left < right + 12f
    }.flatMap { it.runs }
}

private fun captionLine(text: String): Boolean {
    val trimmed = text.trim()
    return CAPTION.containsMatchIn(trimmed)
}

private fun near(first: PageFrame, second: PageFrame, gap: Float): Boolean {
    val horizontal = minOf(first.right, second.right) - maxOf(first.left, second.left)
    val vertical = minOf(first.bottom, second.bottom) - maxOf(first.top, second.top)
    if (horizontal >= -gap && vertical >= -gap) return true
    return false
}

private val CAPTION = Regex("""\b(FIGURE|TABLE|CHART|FIG\.?)\b""", RegexOption.IGNORE_CASE)
