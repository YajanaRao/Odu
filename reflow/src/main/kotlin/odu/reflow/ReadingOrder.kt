package odu.reflow


object PositionReadingOrder : ReadingOrderSource {
    override fun build(pages: List<PageText>): List<ReadingBlock> = positionBuild(pages)
}

object TaggedReadingOrder : ReadingOrderSource {
    override fun build(pages: List<PageText>): List<ReadingBlock> {
        return pages.sortedBy { it.pageIndex }.flatMap { page -> taggedPage(page).orEmpty() }
    }
}

object ReadingOrder {
    fun build(pages: List<PageText>): List<ReadingBlock> {
        val sorted = pages.sortedBy { it.pageIndex }
        val dropped = droppedMarginRuns(sorted)
        val tagged = sorted.map { page -> reliableTaggedPage(page, dropped[page.pageIndex].orEmpty()) }
        val blocks = when {
            tagged.all { it == null } -> positionBuild(sorted)
            tagged.all { it != null } -> tagged.flatMap { it.orEmpty() }
            else -> {
                val geometric = positionBuild(sorted).groupBy { it.pageIndex }
                sorted.zip(tagged).flatMap { (page, blocks) ->
                    blocks ?: geometric[page.pageIndex].orEmpty()
                }
            }
        }
        val ordered = stampPages(sorted, replacePageCards(sorted, joinHyphenBreaks(blocks)))
        return joinContinuedParagraphs(sorted, assignLinks(sorted, ordered))
    }
}

internal fun reliableTaggedPage(page: PageText, dropped: Set<TextRun>): List<ReadingBlock>? {
    val skip = dropped + artifactRuns(page)
    val prepared = page.copy(runs = page.runs.filter { it !in skip })
    val blocks = taggedPage(prepared) ?: return null
    return if (tagsReliable(prepared, blocks)) blocks else null
}

internal fun tagsReliable(page: PageText, blocks: List<ReadingBlock>): Boolean {
    val meaningful = page.runs.filter { it.text.isNotBlank() }
    if (meaningful.isEmpty()) return true
    val marked = meaningful.count { it.mcid >= 0 }
    if (marked < meaningful.size * 0.6f) return false
    val text = blocks.filter { it.style == BlockStyle.Body || it.style == BlockStyle.Heading }
    val regions = arrange(meaningful, page.frames, emptyList()).filterIsInstance<FlowItem.Words>()
    val narrow = regions.count { it.bounds.right - it.bounds.left < page.width * 0.62f }
    val widest = text.maxOfOrNull { it.right - it.left } ?: 0f
    if (narrow >= 2 && widest > page.width * 0.72f) return false
    if (text.size < 4) return true
    var sideBySide = 0
    for (index in 1 until text.size) {
        val previous = text[index - 1]
        val next = text[index]
        val overlap = minOf(previous.bottom, next.bottom) - maxOf(previous.top, next.top)
        val apart = previous.right < next.left - 8f || next.right < previous.left - 8f
        if (overlap > 2f && apart) sideBySide += 1
    }
    if (sideBySide >= text.size * 0.3f) return false
    val short = text.count { block -> block.text.split(Regex("\\s+")).count { it.isNotBlank() } <= 3 }
    if (text.size >= 8 && short >= text.size * 0.7f) return false
    return true
}

private fun positionBuild(pages: List<PageText>): List<ReadingBlock> {
    val kept = dropMarginLines(pages.map { page -> page to readingLines(page) })
    val keptRuns = kept.associate { (page, lines) -> page.pageIndex to lines.flatMap { it.runs }.toSet() }
    return pages.flatMap { page -> blocksForPage(page, keptRuns[page.pageIndex].orEmpty()) }
}

private fun blocksForPage(page: PageText, kept: Set<TextRun>): List<ReadingBlock> {
    pageCard(page)?.let { return listOf(it) }
    val tables = findTables(page.runs)
    val tableRuns = tables.flatMap { it.runs }.toSet()
    val figures = findFigures(page, tableRuns)
    val figureRuns = figures.flatMap { it.runs }.toSet()
    val prose = page.runs.filter { it in kept && it !in tableRuns && it !in figureRuns && it.text.isNotBlank() && !it.artifact }
    val fixed = tables.map { regionBlock(page, it) } +
        figures.map { figureBlock(page, it) } +
        page.images.map { imageBlock(page, it) }
    val bodySize = bodyFontSize(readingLines(page))
    return promoteGrids(arrange(prose, page.frames, fixed), page.pageIndex).flatMap { item ->
        when (item) {
            is FlowItem.Fixed -> listOf(item.block)
            is FlowItem.Words -> paragraphsIn(item.runs, page, bodySize)
        }
    }
}

private fun replacePageCards(pages: List<PageText>, blocks: List<ReadingBlock>): List<ReadingBlock> {
    val byPage = blocks.groupBy { it.pageIndex }
    return pages.flatMap { page ->
        pageCard(page)?.let { listOf(it) } ?: byPage[page.pageIndex].orEmpty()
    }
}

private fun stampPages(pages: List<PageText>, blocks: List<ReadingBlock>): List<ReadingBlock> {
    val sizes = pages.associate { it.pageIndex to (it.width to it.height) }
    return blocks.map { block ->
        val size = sizes[block.pageIndex] ?: return@map block
        block.copy(pageWidth = size.first, pageHeight = size.second)
    }
}

internal fun paragraphsIn(runs: List<TextRun>, page: PageText, bodySize: Float): List<ReadingBlock> {
    if (runs.isEmpty()) return emptyList()
    val lines = attachBulletLines(groupLines(runs, page.pageIndex, page.width))
    if (lines.isEmpty()) return emptyList()
    val edge = lines.maxOf { it.right }
    val placed = lines.sortedBy { it.top }.map { PlacedLine(it, edge) }
    return buildParagraphs(placed, bodySize = bodySize)
}

private fun attachBulletLines(lines: List<Line>): List<Line> {
    val sorted = lines.sortedWith(compareBy({ it.top }, { it.left }))
    val merged = mutableListOf<Line>()
    var index = 0
    while (index < sorted.size) {
        val line = sorted[index]
        val next = sorted.getOrNull(index + 1)
        val close = next != null && next.top - line.bottom < line.fontSize * 1.4f && next.left + 2f >= line.left
        if (next != null && isBulletText(line.text) && close) {
            merged += Line(line.runs + next.runs, line.pageIndex)
            index += 2
        } else {
            merged += line
            index += 1
        }
    }
    return merged
}

private fun joinHyphenBreaks(blocks: List<ReadingBlock>): List<ReadingBlock> {
    if (blocks.size < 2) return blocks
    val words = mutableMapOf<String, Int>()
    for (block in blocks) {
        for (word in block.text.split(Regex("\\s+"))) {
            val token = word.trim { !it.isLetterOrDigit() && it != '-' }.lowercase()
            if (token.isEmpty()) continue
            words[token] = (words[token] ?: 0) + 1
            val stem = token.trimEnd('-', '\u00AD')
            if (stem.isNotEmpty() && stem != token) words[stem] = (words[stem] ?: 0) + 1
        }
    }
    val joined = mutableListOf<ReadingBlock>()
    for (block in blocks) {
        val previous = joined.lastOrNull()
        val hyphenJoin = previous != null && continuesHyphen(previous, block)
        if (hyphenJoin && Dehyphen.dropBreakHyphen(previous.text, block.text, words)) {
            val samePage = previous.pageIndex == block.pageIndex
            joined[joined.lastIndex] = previous.copy(
                text = stitch(previous.text, block.text, keepHyphen = false),
                left = minOf(previous.left, block.left),
                right = maxOf(previous.right, block.right),
                top = if (samePage) minOf(previous.top, block.top) else previous.top,
                bottom = if (samePage) maxOf(previous.bottom, block.bottom) else previous.bottom,
            )
        } else if (hyphenJoin && Dehyphen.keepBreakHyphen(previous.text, block.text, words)) {
            val samePage = previous.pageIndex == block.pageIndex
            joined[joined.lastIndex] = previous.copy(
                text = stitch(previous.text, block.text, keepHyphen = true),
                left = minOf(previous.left, block.left),
                right = maxOf(previous.right, block.right),
                top = if (samePage) minOf(previous.top, block.top) else previous.top,
                bottom = if (samePage) maxOf(previous.bottom, block.bottom) else previous.bottom,
            )
        } else {
            joined += block
        }
    }
    return joined
}

private fun continuesHyphen(previous: ReadingBlock, next: ReadingBlock): Boolean {
    if (previous.style != BlockStyle.Body || next.style != BlockStyle.Body) return false
    if (!endsWithBreakHyphen(previous.text) || !sharesColumn(previous, next)) return false
    if (previous.pageIndex == next.pageIndex) {
        val gap = next.top - previous.bottom
        return gap < 40f && next.top + 8f >= previous.top
    }
    return next.pageIndex == previous.pageIndex + 1
}

private fun sharesColumn(previous: ReadingBlock, next: ReadingBlock): Boolean {
    val overlap = minOf(previous.right, next.right) - maxOf(previous.left, next.left)
    val narrower = minOf(previous.right - previous.left, next.right - next.left).coerceAtLeast(1f)
    return overlap > narrower * 0.35f
}

private fun endsWithBreakHyphen(text: String): Boolean {
    val last = text.trimEnd().lastOrNull() ?: return false
    return last == '-' || last == '\u00AD'
}

private fun stitch(previous: String, next: String, keepHyphen: Boolean): String {
    val base = previous.trimEnd()
    if (keepHyphen) {
        val kept = if (base.endsWith('\u00AD')) base.dropLast(1) + "-" else base
        return kept + next.trimStart()
    }
    val trimmed = if (base.endsWith('\u00AD')) base.dropLast(1) else base.dropLast(1)
    return trimmed + next.trimStart()
}

private fun regionBlock(page: PageText, region: TableRegion): ReadingBlock {
    return ReadingBlock(
        text = tableText(region),
        style = BlockStyle.Region,
        pageIndex = page.pageIndex,
        left = region.left,
        top = region.top,
        right = region.right,
        bottom = region.bottom,
        pageWidth = page.width,
        pageHeight = page.height,
    )
}

private fun figureBlock(page: PageText, region: FigureRegion): ReadingBlock {
    return ReadingBlock(
        text = figureText(region),
        style = BlockStyle.Region,
        pageIndex = page.pageIndex,
        left = region.left,
        top = region.top,
        right = region.right,
        bottom = region.bottom,
        pageWidth = page.width,
        pageHeight = page.height,
    )
}

private fun imageBlock(page: PageText, image: PageImage): ReadingBlock {
    return ReadingBlock(
        text = "",
        style = BlockStyle.Image,
        pageIndex = page.pageIndex,
        imageKey = image.key,
        left = image.left,
        top = image.top,
        right = image.right,
        bottom = image.bottom,
        pageWidth = page.width,
        pageHeight = page.height,
    )
}

private fun assignLinks(pages: List<PageText>, blocks: List<ReadingBlock>): List<ReadingBlock> {
    val extras = blocks.map { mutableListOf<TextLink>() }
    for (page in pages) {
        val indexes = blocks.indices.filter { blocks[it].pageIndex == page.pageIndex && blocks[it].style != BlockStyle.Image }
        if (indexes.isEmpty()) continue
        for (link in page.links) {
            val host = indexes.maxBy { overlap(blocks[it], link) }.let { candidate ->
                if (overlap(blocks[candidate], link) > 0f) candidate
                else indexes.minBy { verticalDistance(blocks[it], link) }
            }
            val block = blocks[host]
            val end = if (overlap(block, link) > 0f) block.text.length else 0
            extras[host] += TextLink(0, end, link.uri, link.targetPage)
        }
    }
    return blocks.mapIndexed { index, block ->
        if (extras[index].isEmpty()) block else block.copy(links = block.links + extras[index])
    }
}

private fun overlap(block: ReadingBlock, link: PageLink): Float {
    val horizontal = minOf(block.right, link.right) - maxOf(block.left, link.left)
    val vertical = minOf(block.bottom, link.bottom) - maxOf(block.top, link.top)
    if (horizontal <= 0f || vertical <= 0f) return 0f
    return horizontal * vertical
}

private fun verticalDistance(block: ReadingBlock, link: PageLink): Float {
    val linkMid = (link.top + link.bottom) / 2f
    val blockMid = (block.top + block.bottom) / 2f
    return abs(linkMid - blockMid)
}

private fun abs(value: Float) = if (value < 0f) -value else value
