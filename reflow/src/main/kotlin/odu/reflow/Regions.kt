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
