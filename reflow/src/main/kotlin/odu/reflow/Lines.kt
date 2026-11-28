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
    val fontSize: Float = representativeFont(runs)
    val width: Float get() = right - left
    val height: Float get() = (bottom - top).coerceAtLeast(fontSize)
    val centerX: Float get() = (left + right) / 2f
    val text: String = joinRuns(runs).text
}

internal data class Piece(
    val run: TextRun,
    val start: Int,
    val end: Int,
)

internal data class Joined(
    val text: String,
    val pieces: List<Piece>,
)

internal fun representativeFont(runs: List<TextRun>): Float {
    val samples = runs.flatMap { run -> List(run.text.length.coerceIn(1, 32)) { run.fontSize } }
    if (samples.isEmpty()) return 12f
    return samples.sorted()[samples.size / 2]
}

internal fun groupLines(runs: List<TextRun>, pageIndex: Int, pageWidth: Float): List<Line> {
    val usable = runs.filter { it.text.isNotBlank() }
    if (usable.isEmpty()) return emptyList()
    val heights = usable.map { it.height }.sorted()
    val tolerance = max(2f, heights[heights.size / 2] * 0.55f)
    val sorted = usable.sortedWith(compareBy({ it.bottom }, { it.left }))
    val clusters = mutableListOf<MutableList<TextRun>>()
    val baselines = mutableListOf<Float>()
    for (run in sorted) {
        var best = -1
        var bestDistance = Float.MAX_VALUE
        for (index in clusters.indices) {
            val distance = abs(run.bottom - baselines[index])
            if (distance <= tolerance && distance < bestDistance) {
                best = index
                bestDistance = distance
            }
        }
        if (best < 0) {
            clusters.add(mutableListOf(run))
            baselines.add(run.bottom)
        } else {
            clusters[best].add(run)
            baselines[best] = clusters[best].sumOf { it.bottom.toDouble() }.toFloat() / clusters[best].size
        }
    }
    return clusters
        .flatMap { splitColumnGaps(it, pageWidth) }
        .map { Line(it, pageIndex) }
        .sortedWith(compareBy({ it.top }, { it.left }))
}

internal fun splitColumnGaps(runs: List<TextRun>, pageWidth: Float): List<List<TextRun>> {
    val sorted = runs.sortedBy { it.left }
    if (sorted.size < 2) return listOf(sorted)
    val gaps = (1 until sorted.size).map { index -> sorted[index].left - sorted.subList(0, index).maxOf { it.right } }
    val wordGaps = gaps.filter { it >= 3f }
    val typical = (if (wordGaps.isNotEmpty()) wordGaps else gaps.filter { it > 0f })
        .sorted()
        .let { values -> if (values.isEmpty()) 0f else values[values.size / 2] }
    val groups = mutableListOf<MutableList<TextRun>>()
    var current = mutableListOf(sorted.first())
    for (index in 1 until sorted.size) {
        val run = sorted[index]
        val gap = run.left - current.maxOf { it.right }
        val leftChars = current.sumOf { it.text.length }
        val rightChars = sorted.subList(index, sorted.size).sumOf { it.text.length }
        val phrases = current.last().text.length >= 8 && run.text.length >= 8
        val outlier = if (typical < 14f) {
            gap >= max(typical * 2.6f, 18f)
        } else {
            gap >= 16f && phrases
        }
        if ((outlier || gap > pageWidth * 0.18f) && leftChars >= 8 && rightChars >= 8) {
            groups.add(current)
            current = mutableListOf(run)
        } else {
            current.add(run)
        }
    }
    groups.add(current)
    return groups
}

internal fun joinRuns(runs: List<TextRun>): Joined {
    val sorted = runs.sortedBy { it.left }
    val widths = sorted.map { it.width / it.text.length.coerceAtLeast(1) }.filter { it > 0.2f }.sorted()
    val medianChar = if (widths.isEmpty()) 6f else widths[widths.size / 2]
    val spaceAt = max(0.8f, medianChar * 0.32f)
    val builder = StringBuilder()
    val pieces = mutableListOf<Piece>()
    var previous: TextRun? = null
    for (run in sorted) {
        val piece = run.text.trim()
        if (piece.isEmpty()) continue
        val prior = previous
        if (prior != null && run.left - prior.right > spaceAt) builder.append(' ')
        val start = builder.length
        builder.append(piece)
        pieces += Piece(run, start, builder.length)
        previous = run
    }
    return Joined(builder.toString(), pieces)
}
