package odu.reflow

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ReflowFixesTest {
    @Test
    fun repairsFourTokenLetterFragmentsInATrackedName() {
        val name = tracked("BENJAMIN", 48f, 80f, 18f, extra = 2.6f, markSpaces = true)
            .toMutableList()
        val graham = tracked("GRAHAM", name.last().right + 12f, 80f, 18f, extra = 2.6f, markSpaces = true)
        val body = glyphs("The investor reads the whole page.", 48f, 140f, 12f, extra = 0.3f)
        val broken = name.mapIndexed { index, run ->
            if (index == 6 || index == 7) run.copy(spaceBefore = true) else run
        }
        val page = page(0, *(broken + graham + body).toTypedArray())
        val text = ReadingOrder.build(listOf(page)).joinToString(" ") { it.text }

        assertTrue(text.contains("BENJAMIN GRAHAM"), text)
        assertFalse(text.contains("BENJAM I N"), text)
        assertFalse(text.contains("B E N J"), text)
    }

    @Test
    fun keepsLetterSpacedUppercaseLinesAsWords() {
        val line = tracked("A BOOK OF PRACTICAL COUNSEL", 40f, 90f, 15f, extra = 2.8f, markSpaces = true)
        val body = glyphs("Graham writes for the defensive investor.", 40f, 150f, 12f, extra = 0.3f)
        val text = ReadingOrder.build(listOf(page(0, *(line + body).toTypedArray()))).joinToString(" ") { it.text }

        assertTrue(text.contains("A BOOK OF PRACTICAL COUNSEL"), text)
        assertFalse(text.contains("A B O O K"), text)
        assertFalse(text.contains("P R A"), text)
    }

    @Test
    fun mergesStackedDisplayHeadingsOnTheSamePage() {
        val page = page(
            0,
            run("THE", 48f, 80f, fontSize = 28f, width = 70f),
            run("INTELLIGENT", 48f, 112f, fontSize = 28f, width = 210f),
            run("INVESTOR", 48f, 144f, fontSize = 28f, width = 170f),
            run("A defensive investor wants safety of principal.", 48f, 210f, width = 320f),
            run("The speculative buyer wants a quick profit.", 48f, 232f, width = 300f),
            run("Those two aims produce different portfolios.", 48f, 254f, width = 310f),
        )

        val blocks = ReadingOrder.build(listOf(page))

        assertEquals(BlockStyle.Heading, blocks.first().style)
        assertEquals("THE INTELLIGENT INVESTOR", blocks.first().text)
        assertEquals(1, blocks.count { it.style == BlockStyle.Heading })
        assertTrue(blocks.any { it.text.contains("defensive investor") })
    }

    @Test
    fun classifiesCoverTitleDedicationRotatedAndProsePages() {
        val cover = PageText(
            pageIndex = 0,
            width = 382f,
            height = 576f,
            runs = emptyList(),
            images = listOf(PageImage("p0-i0", 0f, 0f, 382f, 576f)),
        )
        val title = page(
            1,
            run("THE", 54f, 50f, fontSize = 64f, width = 80f),
            run("INTELLIGENT", 54f, 120f, fontSize = 64f, width = 250f),
            run("INVESTOR", 54f, 190f, fontSize = 64f, width = 200f),
            run("A BOOK OF PRACTICAL COUNSEL", 70f, 270f, fontSize = 15f, width = 240f),
            width = 382f,
            height = 576f,
        )
        val dedication = page(
            2,
            run("To E.M.G.", 162f, 150f, fontSize = 10f, width = 50f),
            width = 382f,
            height = 576f,
        )
        val rotated = rotatedTable(3)
        val prose = page(
            4,
            run("The intelligent investor buys shares of stock.", 48f, 120f, width = 300f),
            run("He treats market prices as offers, not advice.", 48f, 142f, width = 310f),
            run("A margin of safety belongs in every purchase.", 48f, 164f, width = 305f),
            run("That habit matters more than a forecast.", 48f, 186f, width = 290f),
        )

        assertEquals(PageKind.FullImage, classifyPage(cover))
        assertEquals(PageKind.SparseDisplay, classifyPage(title))
        assertEquals(PageKind.SparseDisplay, classifyPage(dedication))
        assertEquals(PageKind.Rotated, classifyPage(rotated))
        assertEquals(PageKind.Prose, classifyPage(prose))

        val blocks = ReadingOrder.build(listOf(cover, title, dedication, rotated, prose))
        assertEquals(BlockStyle.Region, blocks[0].style)
        assertEquals(BlockStyle.Region, blocks[1].style)
        assertEquals(BlockStyle.Region, blocks[2].style)
        assertEquals(BlockStyle.Region, blocks[3].style)
        assertTrue(blocks.drop(4).any { it.style == BlockStyle.Body })
        assertTrue(blocks.take(4).all { it.right - it.left >= 350f && it.bottom - it.top >= 500f })
        assertTrue(ReflowCheck.conserves(listOf(cover, title, dedication, rotated, prose), blocks))
        assertTrue(ReflowCheck.imagesMatch(listOf(cover, title, dedication, rotated, prose), blocks))
    }

    @Test
    fun clustersAVectorChartWithLabelsAndKeepsAFootnoteRule() {
        val proseAbove = listOf(
            run("Turnover rose through the late nineteen nineties.", 40f, 80f, width = 300f),
            run("Figure 1-1 shows how quickly shares changed hands.", 40f, 102f, width = 310f),
        )
        val caption = run("FIGURE 1-1 Stocks on Speed", 48f, 140f, fontSize = 10f, width = 180f)
        val bars = listOf(
            PageFrame(60f, 170f, 78f, 280f),
            PageFrame(96f, 190f, 114f, 280f),
            PageFrame(132f, 210f, 150f, 280f),
            PageFrame(168f, 230f, 186f, 280f),
            PageFrame(48f, 168f, 210f, 282f),
        )
        val labels = listOf(
            run("Amazon", 58f, 286f, fontSize = 8f, width = 36f).copy(rotation = 45f),
            run("eTrade", 94f, 286f, fontSize = 8f, width = 34f).copy(rotation = 45f),
            run("0", 40f, 268f, fontSize = 8f, width = 8f),
            run("25", 36f, 172f, fontSize = 8f, width = 14f),
        )
        val proseBelow = listOf(
            run("Online trading made the market feel like a game.", 40f, 340f, width = 310f),
            run("Holding periods collapsed for the hottest names.", 40f, 362f, width = 305f),
        )
        val footnote = run("4 Source: Sanford Bernstein research, January 2000.", 40f, 740f, fontSize = 9f, width = 280f)
        val chartPage = page(0, *(proseAbove + caption + labels + proseBelow + footnote).toTypedArray(), height = 800f)
            .copy(frames = bars + PageFrame(40f, 720f, 328f, 721.2f))

        val chartBlocks = ReadingOrder.build(listOf(chartPage))
        val figure = chartBlocks.first { it.style == BlockStyle.Region }
        val prose = chartBlocks.filter { it.style == BlockStyle.Body }.joinToString(" ") { it.text }

        assertTrue(figure.text.contains("FIGURE") || figure.text.contains("Amazon"), figure.text)
        assertTrue(prose.contains("Turnover rose"), prose)
        assertTrue(prose.contains("Online trading"), prose)
        assertTrue(prose.contains("Source: Sanford Bernstein"), prose)
        assertTrue(chartBlocks.none { it.style == BlockStyle.Region && it.top > 700f })

        val ruleOnly = page(
            1,
            run("A footnote sits under a plain rule.", 40f, 120f, width = 260f),
            run("The body continues above that note.", 40f, 98f, width = 250f),
            run("1 See the appendix for the source.", 40f, 740f, fontSize = 9f, width = 220f),
            height = 800f,
        ).copy(frames = listOf(PageFrame(40f, 720f, 328f, 721.2f)))
        val ruleBlocks = ReadingOrder.build(listOf(ruleOnly))

        assertTrue(ruleBlocks.none { it.style == BlockStyle.Region })
        assertTrue(ruleBlocks.joinToString(" ") { it.text }.contains("footnote sits"))
        assertTrue(ReflowCheck.conserves(listOf(chartPage), chartBlocks))
    }
}

private fun rotatedTable(index: Int): PageText {
    val runs = mutableListOf<TextRun>()
    val word = "WHOLESALE"
    word.forEachIndexed { column, _ ->
        word.forEachIndexed { row, character ->
            val left = 80f + column * 14f
            val top = 80f + row * 10f
            runs += TextRun(
                text = character.toString(),
                left = left,
                top = top,
                right = left + 9f,
                bottom = top + 5f,
                fontSize = 8f,
                rotation = 90f,
            )
        }
    }
    return PageText(index, 382f, 576f, runs)
}

private fun tracked(
    text: String,
    left: Float,
    top: Float,
    fontSize: Float,
    extra: Float,
    markSpaces: Boolean,
): List<TextRun> {
    val runs = mutableListOf<TextRun>()
    var cursor = left
    var pendingSpace = false
    text.forEach { character ->
        if (character == ' ') {
            pendingSpace = true
            cursor += fontSize * 0.45f
            return@forEach
        }
        val width = fontSize * 0.5f
        runs += TextRun(
            text = character.toString(),
            left = cursor,
            top = top,
            right = cursor + width,
            bottom = top + fontSize,
            fontSize = fontSize,
            spaceBefore = markSpaces && (runs.isNotEmpty() || pendingSpace),
        )
        cursor += width + extra
        pendingSpace = false
    }
    return runs
}

private fun glyphs(word: String, left: Float, top: Float, fontSize: Float, extra: Float): List<TextRun> {
    var cursor = left
    return word.map { character ->
        val width = fontSize * 0.5f
        val run = TextRun(character.toString(), cursor, top, cursor + width, top + fontSize, fontSize)
        cursor += width + extra
        run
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
