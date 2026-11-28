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
        val tagged = sorted.any { it.structure?.usable() == true }
        val blocks = if (!tagged) {
            positionBuild(sorted)
        } else {
            sorted.flatMap { page -> taggedPage(page) ?: positionPage(page) }
        }
        return assignLinks(sorted, blocks)
    }
}

private fun positionBuild(pages: List<PageText>): List<ReadingBlock> {
    val tables = pages.associate { it.pageIndex to findTables(it.runs) }
    val grouped = pages.map { page ->
        val consumed = tables.getValue(page.pageIndex).flatMap { it.runs }.toSet()
        val prose = page.runs.filter { it !in consumed }
        page to groupLines(prose, page.pageIndex, page.width)
    }
    val kept = dropMarginLines(grouped)
    val prose = buildParagraphs(kept.flatMap { (page, lines) -> orderPage(lines, page.width) })
    val extras = pages.flatMap { page ->
        tables.getValue(page.pageIndex).map { regionBlock(page.pageIndex, it) } +
            page.images.map { imageBlock(page.pageIndex, it) }
    }
    return (prose + extras).sortedWith(compareBy({ it.pageIndex }, { it.top }, { it.left }))
}

private fun positionPage(page: PageText): List<ReadingBlock> = positionBuild(listOf(page))

private fun regionBlock(pageIndex: Int, region: TableRegion): ReadingBlock {
    return ReadingBlock(
        text = tableText(region),
        style = BlockStyle.Region,
        pageIndex = pageIndex,
        left = region.left,
        top = region.top,
        right = region.right,
        bottom = region.bottom,
    )
}

private fun imageBlock(pageIndex: Int, image: PageImage): ReadingBlock {
    return ReadingBlock(
        text = "",
        style = BlockStyle.Image,
        pageIndex = pageIndex,
        imageKey = image.key,
        left = image.left,
        top = image.top,
        right = image.right,
        bottom = image.bottom,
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
