package odu.reflow

internal fun taggedPage(page: PageText): List<ReadingBlock>? {
    val root = page.structure ?: return null
    if (!root.usable()) return null
    val used = mutableSetOf<TextRun>()
    val blocks = mutableListOf<ReadingBlock>()
    val usedImages = mutableSetOf<String>()
    walk(root, page, used, usedImages, blocks)
    val leftover = page.runs.filter { it !in used && it.text.isNotBlank() && !it.artifact }
    if (leftover.isNotEmpty()) blocks += prose(page, leftover)
    page.images.filter { it.key !in usedImages }.forEach { image ->
        blocks += imageBlock(page.pageIndex, image)
    }
    return blocks
}

private fun walk(
    node: StructureNode,
    page: PageText,
    used: MutableSet<TextRun>,
    usedImages: MutableSet<String>,
    blocks: MutableList<ReadingBlock>,
) {
    val mcids = descendantMcids(node)
    when (node.type) {
        "Artifact", "artifact" -> take(page, mcids, used)
        "Table" -> blocks += tableBlocks(page, take(page, mcids, used))
        "Figure" -> figureFrom(page, take(page, mcids, used), node, usedImages)?.let { blocks += it }
        else -> {
            if (node.children.isEmpty()) {
                blocks += leaf(page, take(page, mcids, used), node.type)
            } else {
                node.children.forEach { walk(it, page, used, usedImages, blocks) }
            }
        }
    }
}

private fun descendantMcids(node: StructureNode): Set<Int> {
    val ids = node.mcids.toMutableSet()
    node.children.forEach { ids += descendantMcids(it) }
    return ids
}

private fun take(page: PageText, mcids: Set<Int>, used: MutableSet<TextRun>): List<TextRun> {
    val runs = page.runs.filter { it.mcid in mcids && it !in used && it.text.isNotBlank() }
    used += runs
    return runs
}

private fun leaf(page: PageText, runs: List<TextRun>, type: String): List<ReadingBlock> {
    if (runs.isEmpty()) return emptyList()
    if (isHeading(type)) {
        val level = type.removePrefix("H").toIntOrNull()?.coerceIn(1, 6) ?: 1
        return listOfNotNull(textBlock(page, runs, BlockStyle.Heading, level))
    }
    val pieces = arrange(runs, page.frames, emptyList()).filterIsInstance<FlowItem.Words>()
    if (pieces.size <= 1) return listOfNotNull(textBlock(page, runs, BlockStyle.Body, 0))
    val bodySize = bodyFontSize(pieces.flatMap { groupLines(it.runs, page.pageIndex, page.width) })
    return pieces.flatMap { paragraphsIn(it.runs, page, bodySize) }
}

private fun tableBlocks(page: PageText, runs: List<TextRun>): List<ReadingBlock> {
    if (runs.isEmpty()) return emptyList()
    val pieces = promoteGrids(arrange(runs, page.frames, emptyList()), page.pageIndex)
    val prose = pieces.filterIsInstance<FlowItem.Words>().any { item ->
        item.runs.joinToString(" ") { it.text.trim() }.length > 40
    }
    if (pieces.size >= 2 && prose) {
        val bodySize = bodyFontSize(pieces.filterIsInstance<FlowItem.Words>().flatMap { groupLines(it.runs, page.pageIndex, page.width) })
        return pieces.flatMap { item ->
            when (item) {
                is FlowItem.Fixed -> listOf(item.block)
                is FlowItem.Words -> paragraphsIn(item.runs, page, bodySize)
            }
        }
    }
    return listOfNotNull(regionFrom(page, runs))
}

private fun regionFrom(page: PageText, runs: List<TextRun>): ReadingBlock? {
    if (runs.isEmpty()) return null
    return ReadingBlock(
        text = textBlock(page, runs, BlockStyle.Region, 0)?.text.orEmpty(),
        style = BlockStyle.Region,
        pageIndex = page.pageIndex,
        left = runs.minOf { it.left },
        top = runs.minOf { it.top },
        right = runs.maxOf { it.right },
        bottom = runs.maxOf { it.bottom },
    )
}

private fun figureFrom(
    page: PageText,
    runs: List<TextRun>,
    node: StructureNode,
    usedImages: MutableSet<String>,
): ReadingBlock? {
    val image = page.images.firstOrNull { candidate ->
        candidate.key !in usedImages && runs.any { overlaps(it, candidate.left, candidate.top, candidate.right, candidate.bottom) }
    }
    if (image != null) usedImages += image.key
    if (image == null && runs.isEmpty()) return null
    val text = if (runs.isEmpty()) "" else textBlock(page, runs, BlockStyle.Body, 0)?.text.orEmpty()
    return ReadingBlock(
        text = text,
        style = if (image != null) BlockStyle.Image else BlockStyle.Body,
        pageIndex = page.pageIndex,
        imageKey = image?.key,
        alt = node.alt,
        left = image?.left ?: runs.minOf { it.left },
        top = image?.top ?: runs.minOf { it.top },
        right = image?.right ?: runs.maxOf { it.right },
        bottom = image?.bottom ?: runs.maxOf { it.bottom },
    )
}

private fun textBlock(page: PageText, runs: List<TextRun>, style: BlockStyle, level: Int): ReadingBlock? {
    val lines = groupLines(runs, page.pageIndex, page.width)
    val joined = joinLines(lines, Dehyphen.counts(lines))
    if (joined.text.isBlank()) return null
    return ReadingBlock(
        text = joined.text,
        style = style,
        pageIndex = page.pageIndex,
        level = level,
        left = runs.minOf { it.left },
        top = runs.minOf { it.top },
        right = runs.maxOf { it.right },
        bottom = runs.maxOf { it.bottom },
    )
}

private fun prose(page: PageText, runs: List<TextRun>): List<ReadingBlock> {
    val pieces = arrange(runs, page.frames, emptyList()).filterIsInstance<FlowItem.Words>()
    val bodySize = bodyFontSize(pieces.flatMap { groupLines(it.runs, page.pageIndex, page.width) })
    return pieces.flatMap { paragraphsIn(it.runs, page, bodySize) }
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

private fun overlaps(run: TextRun, left: Float, top: Float, right: Float, bottom: Float): Boolean {
    return minOf(run.right, right) - maxOf(run.left, left) > 0f &&
        minOf(run.bottom, bottom) - maxOf(run.top, top) > 0f
}

internal fun artifactRuns(page: PageText): Set<TextRun> {
    val marked = page.runs.filter { it.artifact }.toSet()
    val ids = artifactMcids(page.structure)
    if (ids.isEmpty()) return marked
    return marked + page.runs.filter { it.mcid in ids }
}

private fun artifactMcids(node: StructureNode?): Set<Int> {
    if (node == null) return emptySet()
    val ids = mutableSetOf<Int>()
    fun walk(current: StructureNode, underArtifact: Boolean) {
        val artifact = underArtifact || current.type.equals("Artifact", ignoreCase = true)
        if (artifact) ids += current.mcids
        current.children.forEach { walk(it, artifact) }
    }
    walk(node, false)
    return ids
}

private fun isHeading(type: String): Boolean = type == "H" || type.matches(Regex("H[1-6]"))
