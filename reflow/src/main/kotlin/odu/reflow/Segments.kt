package odu.reflow

/**
 * Splits a page into reading regions before any line or paragraph is built.
 * A horizontal gap that crosses the whole region is a band. A vertical gap that
 * crosses the whole region is a column. Rules and filled boxes, when the page
 * has them, keep a callout or a sidebar from being read with the text beside it.
 */
internal sealed class FlowItem {
    abstract val bounds: Bounds

    data class Words(val runs: List<TextRun>) : FlowItem() {
        override val bounds: Bounds = boundsOfRuns(runs)
    }

    data class Fixed(val block: ReadingBlock) : FlowItem() {
        override val bounds: Bounds = Bounds(block.left, block.top, block.right, block.bottom)
    }
}

internal data class Bounds(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
)

private data class Gap(val horizontal: Boolean, val start: Float, val end: Float) {
    val size: Float get() = end - start
}

internal fun isBulletText(text: String): Boolean {
    val trimmed = text.trim()
    if (trimmed.isEmpty() || trimmed.length > 3) return false
    return trimmed.all { character -> character in BULLETS }
}

internal fun arrange(runs: List<TextRun>, frames: List<PageFrame>, fixed: List<ReadingBlock>): List<FlowItem> {
    if (runs.isEmpty() && fixed.isEmpty()) return emptyList()
    val (loose, boxed) = peelBoxes(runs, frames)
    val items = buildList {
        addAll(lineItems(loose))
        boxed.forEach { group ->
            val pieces = lineItems(group)
            val split = chooseGap(pieces, emptyList())?.horizontal == false
            if (split) addAll(pieces) else add(FlowItem.Words(group))
        }
        fixed.forEach { add(FlowItem.Fixed(it)) }
    }
    return divide(items, frames, 0)
}

private fun lineItems(runs: List<TextRun>): List<FlowItem> {
    if (runs.isEmpty()) return emptyList()
    return groupLines(runs, 0, 2000f).map { FlowItem.Words(it.runs) }
}

internal fun promoteGrids(items: List<FlowItem>, pageIndex: Int): List<FlowItem> {
    val promoted = mutableListOf<FlowItem>()
    var index = 0
    while (index < items.size) {
        if (items[index] !is FlowItem.Words || !metricColumn((items[index] as FlowItem.Words).runs)) {
            promoted += items[index]
            index += 1
            continue
        }
        val columns = mutableListOf<FlowItem.Words>()
        while (index < items.size && items[index] is FlowItem.Words && metricColumn((items[index] as FlowItem.Words).runs)) {
            columns += items[index] as FlowItem.Words
            index += 1
        }
        val sameShape = columns.map { rowsOf(it.runs).size }.distinct().size == 1
        if (columns.size >= 2 && sameShape) promoted += FlowItem.Fixed(gridBlock(columns, pageIndex))
        else promoted += columns
    }
    return promoted
}

private fun metricColumn(runs: List<TextRun>): Boolean {
    val rows = rowsOf(runs)
    return rows.size >= 3 && rows.all { row -> cellText(row).length <= 16 }
}

private fun gridBlock(columns: List<FlowItem.Words>, pageIndex: Int): ReadingBlock {
    val sorted = columns.map { rowsOf(it.runs) }
    val rowCount = sorted.minOf { it.size }
    val rows = (0 until rowCount).joinToString(" ") { row ->
        sorted.joinToString(" ") { column -> cellText(column[row]) }
    }
    val runs = columns.flatMap { it.runs }
    return ReadingBlock(
        text = rows,
        style = BlockStyle.Region,
        pageIndex = pageIndex,
        left = runs.minOf { it.left },
        top = runs.minOf { it.top },
        right = runs.maxOf { it.right },
        bottom = runs.maxOf { it.bottom },
    )
}

internal fun readingLines(page: PageText): List<Line> {
    val consumed = findTables(page.runs).flatMap { it.runs }.toSet()
    val prose = page.runs.filter { it !in consumed && it.text.isNotBlank() }
    return arrange(prose, page.frames, emptyList())
        .filterIsInstance<FlowItem.Words>()
        .flatMap { groupLines(it.runs, page.pageIndex, page.width) }
}

private fun divide(items: List<FlowItem>, frames: List<PageFrame>, depth: Int): List<FlowItem> {
    if (items.isEmpty()) return emptyList()
    if (items.size == 1 || depth > 12) return collapse(items)
    val gap = chooseGap(items, frames) ?: return collapse(items)
    val (first, second) = partition(items, gap)
    if (first.isEmpty() || second.isEmpty() || first.size + second.size != items.size) return collapse(items)
    return divide(first, frames, depth + 1) + divide(second, frames, depth + 1)
}

private fun chooseGap(items: List<FlowItem>, frames: List<PageFrame>): Gap? {
    val boxes = gapBoxes(items)
    if (boxes.size < 2) return null
    val horizontal = widestEmpty(boxes, horizontal = true)?.takeIf { it.size >= HORIZONTAL_GAP }
    val vertical = widestEmpty(boxes, horizontal = false)?.takeIf { verticalOk(boxes, it, frames) }
    return vertical ?: horizontal
}

private fun widestEmpty(boxes: List<Bounds>, horizontal: Boolean): Gap? {
    val edges = boxes.flatMap { box ->
        if (horizontal) listOf(box.top, box.bottom) else listOf(box.left, box.right)
    }.distinct().sorted()
    var open: Float? = null
    var best: Gap? = null
    for (index in 0 until edges.size - 1) {
        val start = edges[index]
        val end = edges[index + 1]
        val mid = (start + end) / 2f
        val blocked = boxes.any { box ->
            if (horizontal) box.top < mid && box.bottom > mid else box.left < mid && box.right > mid
        }
        if (!blocked) {
            if (open == null) open = start
        } else if (open != null) {
            val gap = Gap(horizontal, open, start)
            if (best == null || gap.size > best.size) best = gap
            open = null
        }
    }
    if (open != null) {
        val gap = Gap(horizontal, open, edges.last())
        if (best == null || gap.size > best.size) best = gap
    }
    return best
}

private fun verticalOk(boxes: List<Bounds>, gap: Gap, frames: List<PageFrame>): Boolean {
    val ruled = frames.any { frame ->
        val width = frame.right - frame.left
        val height = frame.bottom - frame.top
        width < 3f && height > 20f && frame.left < gap.end + 1f && frame.right > gap.start - 1f
    }
    val minimum = if (ruled) 6f else COLUMN_GAP
    if (gap.size < minimum) return false
    val left = boxes.filter { it.right <= gap.start + 1f }
    val right = boxes.filter { it.left >= gap.end - 1f }
    if (left.isEmpty() || right.isEmpty()) return false
    val leftHeight = span(left)
    val rightHeight = span(right)
    if (leftHeight < 18f && rightHeight < 18f && gap.size < 22f) return false
    if (leftHeight < 16f && rightHeight > leftHeight * 2.5f && gap.size < 28f) return false
    if (rightHeight < 16f && leftHeight > rightHeight * 2.5f && gap.size < 28f) return false
    return true
}

private fun partition(items: List<FlowItem>, gap: Gap): Pair<List<FlowItem>, List<FlowItem>> {
    val before = mutableListOf<FlowItem>()
    val after = mutableListOf<FlowItem>()
    val middle = (gap.start + gap.end) / 2f
    for (item in items) {
        when (item) {
            is FlowItem.Fixed -> if (center(item.bounds, gap.horizontal) <= middle) before += item else after += item
            is FlowItem.Words -> {
                val (first, second) = item.runs.partition { run ->
                    val value = if (gap.horizontal) run.centerY else run.centerX
                    value <= middle
                }
                if (first.isNotEmpty()) before += FlowItem.Words(first)
                if (second.isNotEmpty()) after += FlowItem.Words(second)
            }
        }
    }
    return before to after
}

private fun gapBoxes(items: List<FlowItem>): List<Bounds> {
    return items.flatMap { item ->
        when (item) {
            is FlowItem.Words -> item.runs.map { Bounds(it.left, it.top, it.right, it.bottom) }
            is FlowItem.Fixed -> listOf(item.bounds)
        }
    }.filter { it.right > it.left && it.bottom > it.top }
}

private fun center(bounds: Bounds, horizontal: Boolean): Float {
    return if (horizontal) (bounds.top + bounds.bottom) / 2f else (bounds.left + bounds.right) / 2f
}

private fun collapse(items: List<FlowItem>): List<FlowItem> {
    val words = items.filterIsInstance<FlowItem.Words>().flatMap { it.runs }
    val fixed = items.filterIsInstance<FlowItem.Fixed>()
    val pieces = buildList {
        if (words.isNotEmpty()) add(FlowItem.Words(words))
        addAll(fixed)
    }
    return pieces.sortedWith(compareBy({ it.bounds.top }, { it.bounds.left }))
}

private fun peelBoxes(runs: List<TextRun>, frames: List<PageFrame>): Pair<List<TextRun>, List<List<TextRun>>> {
    val boxes = frames.map { Bounds(it.left, it.top, it.right, it.bottom) }
        .filter { it.width > 24f && it.height > 18f && minOf(it.width, it.height) > 8f }
        .sortedBy { it.width * it.height }
    val groups = mutableListOf<List<TextRun>>()
    var remaining = runs.filter { it.text.isNotBlank() }
    for (box in boxes) {
        val inset = Bounds(box.left + 1.5f, box.top + 1.5f, box.right - 1.5f, box.bottom - 1.5f)
        if (inset.right <= inset.left || inset.bottom <= inset.top) continue
        val inside = remaining.filter { run ->
            run.centerX in inset.left..inset.right && run.centerY in inset.top..inset.bottom
        }
        val columnInside = chooseGap(inside.map { FlowItem.Words(listOf(it)) }, emptyList())?.horizontal == false
        if (inside.size >= 2 && inside.size < remaining.size && !columnInside) {
            groups += inside
            val taken = inside.toSet()
            remaining = remaining.filter { it !in taken }
        }
    }
    return remaining to groups
}

private fun boundsOfRuns(runs: List<TextRun>): Bounds {
    return Bounds(
        runs.minOf { it.left },
        runs.minOf { it.top },
        runs.maxOf { it.right },
        runs.maxOf { it.bottom },
    )
}

private fun rowsOf(runs: List<TextRun>): List<List<TextRun>> {
    val rows = mutableListOf<MutableList<TextRun>>()
    for (run in runs.sortedBy { it.top }) {
        val row = rows.lastOrNull()
        val band = row?.firstOrNull()
        if (row != null && band != null && kotlin.math.abs(run.top - band.top) <= maxOf(run.height, band.height, 4f) * 0.7f) {
            row += run
        } else {
            rows += mutableListOf(run)
        }
    }
    return rows
}

private fun cellText(runs: List<TextRun>): String {
    val sorted = runs.sortedBy { it.left }
    val builder = StringBuilder()
    var previous: TextRun? = null
    for (run in sorted) {
        val prior = previous
        if (prior != null && run.left - prior.right > prior.fontSize * 0.34f) builder.append(' ')
        builder.append(run.text.trim())
        previous = run
    }
    return builder.toString()
}

private fun span(boxes: List<Bounds>): Float {
    return boxes.maxOf { it.bottom } - boxes.minOf { it.top }
}

private val Bounds.width: Float get() = right - left
private val Bounds.height: Float get() = bottom - top

private const val HORIZONTAL_GAP = 14f
private const val COLUMN_GAP = 7f
private const val BULLETS = "•●○◦▪▫▸►–—*-\u2022\u00B7\u25E6\u2043"
