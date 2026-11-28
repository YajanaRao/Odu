package odu.reflow

object ReadingOrder {
    fun build(pages: List<PageText>): List<ReadingBlock> {
        val orderedPages = pages.sortedBy { it.pageIndex }
        val grouped = orderedPages.map { page ->
            page to groupLines(page.runs, page.pageIndex, page.width)
        }
        val kept = dropMarginLines(grouped)
        val placed = kept.flatMap { (page, lines) -> orderPage(lines, page.width) }
        return buildParagraphs(placed)
    }
}
