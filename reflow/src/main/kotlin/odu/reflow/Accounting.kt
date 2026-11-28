package odu.reflow

object ReflowCheck {
    fun conserves(pages: List<PageText>, blocks: List<ReadingBlock>): Boolean {
        val input = bag(pages.flatMap { it.runs }.joinToString("") { it.text })
        val removed = removedMarginCharacters(pages)
        val output = bag(blocks.joinToString("") { it.text })
        val expected = subtract(input, removed)
        return expected == output
    }

    fun imagesMatch(pages: List<PageText>, blocks: List<ReadingBlock>): Boolean {
        return pages.sumOf { it.images.size } == blocks.count { it.style == BlockStyle.Image }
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
