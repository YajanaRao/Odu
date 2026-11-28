package odu.reflow

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ReadingOrderTest {
    @Test
    fun readsLeftColumnBeforeRightColumn() {
        val page = page(
            0,
            run("Left one", 48f, 120f),
            run("Left two", 48f, 142f),
            run("Right one", 340f, 120f),
            run("Right two", 340f, 142f),
        )

        val text = ReadingOrder.build(listOf(page)).map { it.text }

        assertEquals(listOf("Left one Left two", "Right one Right two"), text)
    }

    @Test
    fun keepsASpanningTitleBeforeEitherColumn() {
        val title = run("Financial statements", 48f, 78f, fontSize = 22f, width = 460f)
        val page = page(
            0,
            title,
            run("Assets grew.", 48f, 140f, width = 180f),
            run("Cash was steady.", 48f, 162f, width = 190f),
            run("Debt fell.", 340f, 140f, width = 150f),
            run("Equity rose.", 340f, 162f, width = 160f),
        )

        val blocks = ReadingOrder.build(listOf(page))

        assertEquals("Financial statements", blocks.first().text)
        assertEquals(BlockStyle.Heading, blocks.first().style)
        assertEquals(1, blocks.first().level)
        assertEquals(listOf("Assets grew. Cash was steady.", "Debt fell. Equity rose."), blocks.drop(1).map { it.text })
    }

    @Test
    fun dropsHeadersAndFootersThatRepeat() {
        val pages = (0..2).map { index ->
            page(
                index,
                run("Annual Report 2024", 48f, 16f, width = 180f),
                run("Body paragraph $index stays.", 48f, 160f, width = 280f),
                run("Confidential", 48f, 790f, width = 110f),
                height = 840f,
            )
        }

        val blocks = ReadingOrder.build(pages)

        assertEquals(listOf("Body paragraph 0 stays.", "Body paragraph 1 stays.", "Body paragraph 2 stays."), blocks.map { it.text })
    }

    @Test
    fun keepsAOneOffMarginTitleAndDropsTheRepeatedHeader() {
        val cover = page(
            0,
            run("Annual Report 2024", 48f, 16f, width = 180f),
            run("Only on the cover", 48f, 36f, width = 160f),
            run("Opening paragraph.", 48f, 160f, width = 240f),
            height = 840f,
        )
        val next = page(
            1,
            run("Annual Report 2024", 48f, 16f, width = 180f),
            run("Second paragraph.", 48f, 160f, width = 240f),
            height = 840f,
        )

        val text = ReadingOrder.build(listOf(cover, next)).map { it.text }

        assertEquals(listOf("Only on the cover", "Opening paragraph.", "Second paragraph."), text)
    }

    @Test
    fun dropsPageNumbersInTheMargin() {
        val pages = listOf(1, 2, 3).map { number ->
            page(
                number - 1,
                run("Section $number text.", 48f, 160f, width = 260f),
                run(number.toString(), 280f, 800f, width = 16f),
                height = 840f,
            )
        }

        val blocks = ReadingOrder.build(pages)

        assertEquals(listOf("Section 1 text.", "Section 2 text.", "Section 3 text."), blocks.map { it.text })
        assertTrue(blocks.none { isPageNumber(it.text) })
    }

    @Test
    fun dropsDecoratedAndLabeledPageNumbers() {
        val pages = listOf(
            page(0, run("Alpha.", 48f, 160f, width = 200f), run("– 1 –", 260f, 800f, width = 40f), height = 840f),
            page(1, run("Beta.", 48f, 160f, width = 200f), run("Page 2", 250f, 800f, width = 50f), height = 840f),
            page(2, run("Gamma.", 48f, 160f, width = 200f), run("3 / 10", 250f, 800f, width = 48f), height = 840f),
        )

        assertEquals(listOf("Alpha.", "Beta.", "Gamma."), ReadingOrder.build(pages).map { it.text })
    }

    @Test
    fun marksHeadingsFromRelativeFontSize() {
        val page = page(
            0,
            run("Overview", 48f, 100f, fontSize = 22f, width = 120f),
            run("Revenue increased.", 48f, 150f, width = 220f),
            run("Costs were flat.", 48f, 172f, width = 210f),
            run("Notes", 48f, 220f, fontSize = 14f, width = 70f),
            run("See the annex.", 48f, 246f, width = 180f),
        )

        val blocks = ReadingOrder.build(listOf(page))

        assertEquals(BlockStyle.Heading, blocks[0].style)
        assertEquals(1, blocks[0].level)
        assertEquals("Overview", blocks[0].text)
        assertEquals("Revenue increased. Costs were flat.", blocks[1].text)
        assertEquals(BlockStyle.Heading, blocks[2].style)
        assertEquals(2, blocks[2].level)
        assertEquals("Notes", blocks[2].text)
        assertEquals("See the annex.", blocks[3].text)
    }

    @Test
    fun joinsAHyphenatedLineBreak() {
        val page = page(
            0,
            run("The commit-", 48f, 140f, width = 200f),
            run("tee met today.", 48f, 162f, width = 210f),
        )

        assertEquals("The committee met today.", ReadingOrder.build(listOf(page)).single().text)
    }

    @Test
    fun joinsAHyphenThatCrossesAPage() {
        val first = page(0, run("The commit-", 48f, 760f, width = 200f))
        val second = page(1, run("tee continued.", 48f, 140f, width = 210f))

        assertEquals("The committee continued.", ReadingOrder.build(listOf(first, second)).single().text)
    }

    @Test
    fun joinsASoftHyphenAcrossLines() {
        val page = page(
            0,
            run("twentieth\u00AD", 48f, 140f, width = 200f),
            run("century results.", 48f, 162f, width = 210f),
        )

        assertEquals("twentiethcentury results.", ReadingOrder.build(listOf(page)).single().text)
    }

    @Test
    fun keepsAHyphenWhenTheNextLineStartsUppercase() {
        val page = page(
            0,
            run("Pre-", 48f, 140f, width = 200f),
            run("Industrial growth.", 48f, 162f, width = 220f),
        )

        assertEquals("Pre- Industrial growth.", ReadingOrder.build(listOf(page)).single().text)
    }

    @Test
    fun joinsWordsOnTheSameLineAndSplitsParagraphsOnAShortLine() {
        val page = page(
            0,
            run("Hello", 48f, 140f, width = 48f),
            run("world", 106f, 140f, width = 52f),
            run("continues here.", 168f, 140f, width = 150f),
            run("Stop.", 48f, 162f, width = 40f),
            run("Next paragraph.", 48f, 200f, width = 180f),
        )

        val text = ReadingOrder.build(listOf(page)).map { it.text }

        assertEquals(listOf("Hello world continues here. Stop.", "Next paragraph."), text)
    }

    @Test
    fun readsARaggedSingleColumnFromTopToBottom() {
        val page = page(
            0,
            run("One complete line of text.", 40f, 100f, width = 280f),
            run("Two.", 40f, 122f, width = 40f),
            run("Three complete line of text.", 40f, 144f, width = 290f),
            run("Four.", 40f, 166f, width = 48f),
        )

        val text = ReadingOrder.build(listOf(page)).joinToString(" ") { it.text }

        assertEquals("One complete line of text. Two. Three complete line of text. Four.", text)
    }

    @Test
    fun returnsNothingForABlankPage() {
        assertEquals(emptyList(), ReadingOrder.build(listOf(PageText(0, 600f, 800f, emptyList()))))
    }
}

private fun page(
    index: Int,
    vararg runs: TextRun,
    height: Float = 800f,
    width: Float = 600f,
): PageText = PageText(index, width, height, runs.toList())

private fun run(
    text: String,
    left: Float,
    top: Float,
    fontSize: Float = 11f,
    width: Float = text.length * fontSize * 0.5f,
): TextRun {
    val lineHeight = fontSize * 1.15f
    return TextRun(text, left, top, left + width, top + lineHeight, fontSize)
}
