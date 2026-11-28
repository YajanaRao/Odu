package odu.reflow

import kotlin.math.abs
import kotlin.math.max

internal data class Line(
    val runs: List<TextRun>,
    val pageIndex: Int,
) {
    val top: Float = runs.minOf { it.top }
    val bottom: Float = runs.maxOf { it.bottom }
    val left: Float = runs.minOf { it.left }
    val right: Float = runs.maxOf { it.right }
    val fontSize: Float = runs.maxOf { it.fontSize }
    val width: Float get() = right - left
    val height: Float get() = (bottom - top).coerceAtLeast(fontSize)
    val centerX: Float get() = (left + right) / 2f
    val text: String = joinRuns(runs)
}

internal fun groupLines(runs: List<TextRun>, pageIndex: Int, pageWidth: Float): List<Line> {
    val sorted = runs
        .filter { it.text.isNotBlank() }
        .sortedWith(compareBy({ it.centerY }, { it.left }))
    val lines = mutableListOf<MutableList<TextRun>>()
    for (run in sorted) {
        val gapLimit = max(pageWidth * 0.06f, run.fontSize * 2.2f)
        val match = lines
            .mapIndexedNotNull { index, candidate ->
                val mid = candidate.sumOf { it.centerY.toDouble() }.toFloat() / candidate.size
                val height = max(candidate.maxOf { it.height }, run.height)
                if (abs(run.centerY - mid) > height * 0.45f) return@mapIndexedNotNull null
                val right = candidate.maxOf { it.right }
                val gap = run.left - right
                if (gap > gapLimit || gap < -run.fontSize) return@mapIndexedNotNull null
                index to gap
            }
            .minByOrNull { it.second }
            ?.first
        if (match == null) {
            lines.add(mutableListOf(run))
        } else {
            lines[match].add(run)
        }
    }
    return lines
        .map { Line(it.sortedBy { run -> run.left }, pageIndex) }
        .sortedWith(compareBy({ it.top }, { it.left }))
}

internal fun joinRuns(runs: List<TextRun>): String {
    val sorted = runs.sortedBy { it.left }
    val builder = StringBuilder()
    var previous: TextRun? = null
    for (run in sorted) {
        val piece = run.text.trim()
        if (piece.isEmpty()) continue
        val prior = previous
        if (prior != null) {
            val gap = run.left - prior.right
            if (gap > prior.fontSize * 0.18f) builder.append(' ')
        }
        builder.append(piece)
        previous = run
    }
    return builder.toString()
}
