package odu.reflow

object ReflowCheck {
    fun conserves(pages: List<PageText>, blocks: List<ReadingBlock>): Boolean {
        val input = bag(pages.flatMap { it.runs }.joinToString("") { it.text })
        val cardPages = pages.filter { classifyPage(it) != PageKind.Prose }.map { it.pageIndex }.toSet()
        val removed = removedMarginCharacters(pages.filter { it.pageIndex !in cardPages })
        val output = bag(blocks.joinToString("") { it.text })
        val expected = subtract(input, removed)
        return expected == output
    }

    fun imagesMatch(pages: List<PageText>, blocks: List<ReadingBlock>): Boolean {
        for (page in pages) {
            val pageBlocks = blocks.filter { it.pageIndex == page.pageIndex }
            if (pageBlocks.size == 1 && isFullPageRegion(pageBlocks.single(), page)) continue
            if (page.images.size != pageBlocks.count { it.style == BlockStyle.Image }) return false
        }
        return true
    }

    fun linksMatch(pages: List<PageText>, blocks: List<ReadingBlock>): Boolean {
        return pages.sumOf { it.links.size } == blocks.sumOf { it.links.size }
    }

    private fun bag(text: String): Map<Char, Int> {
        val counts = mutableMapOf<Char, Int>()
        addNonSpace(counts, text)
        return counts
    }

    private fun subtract(input: Map<Char, Int>, removed: Map<Char, Int>): Map<Char, Int> {
        val result = input.toMutableMap()
        for ((character, count) in removed) {
            val left = (result[character] ?: 0) - count
            if (left > 0) result[character] = left else result.remove(character)
        }
        return result
    }
}
