package odu.reflow

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

internal const val UNWRAP_FACTOR = 0.40f

internal fun buildParagraphs(
    lines: List<PlacedLine>,
    links: List<PageLink> = emptyList(),
    bodySize: Float? = null,
): List<ReadingBlock> {
    if (lines.isEmpty()) return emptyList()
    val bodySize = bodySize ?: bodyFontSize(lines.map { it.line })
    val medianWidth = median(lines.map { it.line.width })
    val words = Dehyphen.counts(lines.map { it.line })
    val groups = mutableListOf<MutableList<PlacedLine>>()
    for (placed in lines) {
        if (isHeading(placed.line, bodySize, placed.columnRight)) {
            val current = groups.lastOrNull()
            if (current != null && canMergeHeading(current, placed, bodySize)) {
                current.add(placed)
            } else {
                groups.add(mutableListOf(placed))
            }
            continue
        }
        val current = groups.lastOrNull()
        val previous = current?.lastOrNull()
        val currentIsHeading = current != null && current.all { isHeading(it.line, bodySize, it.columnRight) }
        val bulletLead = previous != null && isBulletText(previous.line.text)
        if (current == null || previous == null || currentIsHeading || (!bulletLead && shouldBreak(previous, placed, medianWidth))) {
            groups.add(mutableListOf(placed))
        } else {
            current.add(placed)
        }
    }
    return groups.mapNotNull { toBlock(it, bodySize, words, links) }
}

private fun toBlock(
    group: List<PlacedLine>,
    bodySize: Float,
    words: Map<String, Int>,
    links: List<PageLink>,
): ReadingBlock? {
    val joined = joinLines(group.map { it.line }, words)
    if (joined.text.isBlank()) return null
    val heading = group.isNotEmpty() && group.all { isHeading(it.line, bodySize, it.columnRight) }
    val level = when {
        !heading -> 0
        group.first().line.fontSize >= bodySize * 1.5f -> 1
        else -> 2
    }
    return ReadingBlock(
        text = joined.text,
        style = if (heading) BlockStyle.Heading else BlockStyle.Body,
        pageIndex = group.first().line.pageIndex,
        level = level,
        links = linksFor(joined, links),
        left = group.minOf { it.line.left },
        top = group.minOf { it.line.top },
        right = group.maxOf { it.line.right },
        bottom = group.maxOf { it.line.bottom },
    )
}

internal fun bodyFontSize(lines: List<Line>): Float {
    val samples = lines.flatMap { line -> List(line.text.length.coerceIn(1, 80)) { line.fontSize } }
    if (samples.isEmpty()) return 12f
    return samples.sorted()[samples.size / 2]
}

private fun isHeading(line: Line, bodySize: Float, columnRight: Float): Boolean {
    val letters = line.text.count { it.isLetter() }
    if (letters < 3) return false
    val short = line.right < columnRight - line.fontSize * 2f || line.text.length <= 80
    return line.fontSize >= bodySize * 1.2f && line.text.length <= 80 && short
}

private fun canMergeHeading(group: List<PlacedLine>, next: PlacedLine, bodySize: Float): Boolean {
    if (group.isEmpty() || group.any { !isHeading(it.line, bodySize, it.columnRight) }) return false
    val previous = group.last()
    if (previous.line.pageIndex != next.line.pageIndex) return false
    if (abs(previous.line.fontSize - next.line.fontSize) > 0.8f) return false
    val gap = next.line.top - previous.line.bottom
    if (gap > previous.line.fontSize * 0.85f) return false
    if (gap < -previous.line.fontSize * 0.45f) return false
    return overlapsHorizontally(previous.line, next.line) || abs(previous.line.left - next.line.left) <= previous.line.fontSize
}

private fun shouldBreak(previous: PlacedLine, next: PlacedLine, medianWidth: Float): Boolean {
    val before = previous.line
    val after = next.line
    if (abs(before.fontSize - after.fontSize) > 0.8f) return true
    if (!overlapsHorizontally(before, after)) return true
    if (before.pageIndex != after.pageIndex) return !endsWithBreakHyphen(before.text)
    val gap = after.top - before.bottom
    if (gap < -before.fontSize * 0.25f) return true
    if (gap > before.fontSize * 1.05f) return true
    val unwrapWidth = medianWidth * UNWRAP_FACTOR
    val short = before.width < unwrapWidth && before.right < previous.columnRight - before.fontSize * 2.4f
    if (short && !endsWithBreakHyphen(before.text)) return true
    return false
}

private fun overlapsHorizontally(first: Line, second: Line): Boolean {
    val overlap = min(first.right, second.right) - maxOf(first.left, second.left)
    val narrower = min(first.width, second.width).coerceAtLeast(1f)
    return overlap > narrower * 0.35f
}

internal fun joinLines(lines: List<Line>, words: Map<String, Int>): Joined {
    val builder = StringBuilder()
    val pieces = mutableListOf<Piece>()
    for (line in lines) {
        val joined = joinRuns(line.runs)
        if (joined.text.isEmpty()) continue
        if (builder.isNotEmpty()) {
            if (endsWithBreakHyphen(builder) && Dehyphen.dropBreakHyphen(builder, joined.text, words)) {
                builder.deleteAt(builder.lastIndex)
                if (builder.lastOrNull() == '\u00AD') builder.deleteAt(builder.lastIndex)
            } else {
                builder.append(' ')
            }
        }
        val shift = builder.length
        builder.append(joined.text)
        joined.pieces.forEach { piece ->
            pieces += piece.copy(start = piece.start + shift, end = piece.end + shift)
        }
    }
    return Joined(builder.toString().replace('\u00AD', '-'), pieces)
}

private fun linksFor(joined: Joined, links: List<PageLink>): List<TextLink> {
    if (links.isEmpty()) return emptyList()
    return buildList {
        for (link in links) {
            val covered = joined.pieces.filter { overlaps(it.run, link) }
            if (covered.isEmpty()) continue
            add(
                TextLink(
                    start = covered.minOf { it.start },
                    end = covered.maxOf { it.end },
                    uri = link.uri,
                    targetPage = link.targetPage,
                ),
            )
        }
    }
}

private fun overlaps(run: TextRun, link: PageLink): Boolean {
    val horizontal = min(run.right, link.right) - max(run.left, link.left)
    val vertical = min(run.bottom, link.bottom) - max(run.top, link.top)
    return horizontal > 0f && vertical > 0f
}

private fun endsWithBreakHyphen(text: CharSequence): Boolean {
    val last = text.lastOrNull() ?: return false
    return last == '-' || last == '\u00AD'
}

private fun median(values: List<Float>): Float {
    if (values.isEmpty()) return 1f
    val sorted = values.sorted()
    return sorted[sorted.size / 2]
}
