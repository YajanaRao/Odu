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
    val fonts = usable.map { it.fontSize }.sorted()
    val tolerance = max(3f, fonts[fonts.size / 2] * 0.6f)
    val sorted = usable.sortedWith(compareBy({ lineAnchor(it) }, { it.left }))
    val clusters = mutableListOf<MutableList<TextRun>>()
    val baselines = mutableListOf<Float>()
    for (run in sorted) {
        var best = -1
        var bestDistance = Float.MAX_VALUE
        val anchor = lineAnchor(run)
        for (index in clusters.indices) {
            val distance = abs(anchor - baselines[index])
            if (distance <= tolerance && distance < bestDistance) {
                best = index
                bestDistance = distance
            }
        }
        if (best < 0) {
            clusters.add(mutableListOf(run))
            baselines.add(anchor)
        } else {
            clusters[best].add(run)
            baselines[best] = clusters[best].map { lineAnchor(it) }.average().toFloat()
        }
    }
    return absorbPunctuation(clusters)
        .flatMap { splitColumnGaps(it, pageWidth) }
        .map { Line(it, pageIndex) }
        .sortedWith(compareBy({ it.top }, { it.left }))
}

private fun absorbPunctuation(clusters: List<MutableList<TextRun>>): List<MutableList<TextRun>> {
    val prose = mutableListOf<MutableList<TextRun>>()
    val marks = mutableListOf<MutableList<TextRun>>()
    for (cluster in clusters) {
        if (cluster.any { run -> run.text.any { it.isLetterOrDigit() } }) prose += cluster else marks += cluster
    }
    for (mark in marks) {
        val host = prose.filter { closeEnough(it, mark) }.minByOrNull { verticalDistance(it, mark) }
        if (host != null) host += mark else prose += mark
    }
    return prose
}

private fun closeEnough(host: List<TextRun>, mark: List<TextRun>): Boolean {
    val font = representativeFont(host)
    if (verticalDistance(host, mark) > font * 0.8f) return false
    val left = host.minOf { it.left } - font
    val right = host.maxOf { it.right } + font
    return mark.any { it.centerX in left..right }
}

private fun verticalDistance(host: List<TextRun>, mark: List<TextRun>): Float {
    val hostAnchor = host.map { lineAnchor(it) }.average()
    val markAnchor = mark.map { lineAnchor(it) }.average()
    return abs(hostAnchor - markAnchor).toFloat()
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

internal fun lineAnchor(run: TextRun): Float = (run.top + run.bottom) / 2f

internal fun joinRuns(runs: List<TextRun>): Joined {
    val sorted = runs.sortedBy { it.left }
    val inferred = assembleRuns(sorted, inferGaps = true, honorMarks = true)
    if (!mostlyLetterFragments(inferred.text)) return inferred
    val em = sorted.map { it.fontSize }.sorted().let { fonts -> if (fonts.isEmpty()) 12f else fonts[fonts.size / 2] }
    val gaps = buildList {
        var previous: TextRun? = null
        for (run in sorted) {
            val prior = previous
            if (prior != null) add(run.left - prior.right)
            previous = run
        }
    }
    if (!uniformlyTracked(sorted, gaps, trackingCeiling(gaps, em))) return inferred
    return assembleRuns(sorted, inferGaps = true, honorMarks = false)
}

private fun assembleRuns(sorted: List<TextRun>, inferGaps: Boolean, honorMarks: Boolean): Joined {
    val em = sorted.map { it.fontSize }.sorted().let { fonts -> if (fonts.isEmpty()) 12f else fonts[fonts.size / 2] }
    val gaps = buildList {
        var previous: TextRun? = null
        for (run in sorted) {
            val prior = previous
            if (prior != null) add(run.left - prior.right)
            previous = run
        }
    }
    val trackingLimit = trackingCeiling(gaps, em)
    val wordLimit = wordThreshold(gaps, em)
    val trackedLine = uniformlyTracked(sorted, gaps, trackingLimit)
    val builder = StringBuilder()
    val pieces = mutableListOf<Piece>()
    var previous: TextRun? = null
    for (run in sorted) {
        val piece = run.text.trim()
        if (piece.isEmpty()) continue
        val prior = previous
        val gap = if (prior == null) 0f else run.left - prior.right
        val tracking = trackedLine && prior != null && gap <= trackingLimit
        val marked = honorMarks && run.spaceBefore && !tracking
        if (prior != null && (marked || (inferGaps && gap > wordLimit))) {
            builder.append(' ')
        }
        val start = builder.length
        builder.append(piece)
        pieces += Piece(run, start, builder.length)
        previous = run
    }
    return Joined(builder.toString(), pieces)
}

private fun uniformlyTracked(runs: List<TextRun>, gaps: List<Float>, trackingLimit: Float): Boolean {
    val letters = runs.filter { run -> run.text.any { it.isLetter() } }
    if (letters.size < 4) return false
    if (letters.any { abs(it.rotation) >= 30f }) return false
    if (letters.count { it.text.length == 1 } * 4 < letters.size * 3) return false
    val positive = gaps.filter { it >= 0f }
    if (positive.size < 3) return false
    val trackingGaps = positive.filter { it <= trackingLimit }
    if (trackingGaps.size * 5 < positive.size * 4) return false
    val median = trackingGaps.sorted()[trackingGaps.size / 2]
    return trackingGaps.all { abs(it - median) <= max(median * 0.65f, 1.4f) }
}

private fun trackingCeiling(gaps: List<Float>, em: Float): Float {
    val tracked = gaps.filter { it in 0f..(em * 0.22f) }.sorted()
    val median = if (tracked.isEmpty()) 0f else tracked[tracked.size / 2]
    return max(em * 0.12f, if (median > 0f) median * 1.6f else em * 0.12f)
}

private fun wordThreshold(gaps: List<Float>, em: Float): Float {
    val letterGaps = gaps.filter { it in 0f..(em * 0.2f) }
    val medianLetter = letterGaps.sorted().let { values -> if (values.isEmpty()) 0f else values[values.size / 2] }
    return max(em * 0.27f, if (medianLetter > 0f) medianLetter * 2.2f else em * 0.27f)
}

private fun mostlyLetterFragments(text: String): Boolean {
    val tokens = text.split(' ').filter { token -> token.any { it.isLetter() } }
    if (tokens.size < 3) return false
    val letters = tokens.map { token -> token.count { it.isLetter() } }
    val singles = letters.count { it == 1 }
    val short = letters.count { it <= 2 }
    val average = letters.sum().toFloat() / letters.size
    if (tokens.size < 5) return singles * 2 >= tokens.size && average <= 4f
    return short * 10 >= tokens.size * 7 && average <= 2.4f
}
