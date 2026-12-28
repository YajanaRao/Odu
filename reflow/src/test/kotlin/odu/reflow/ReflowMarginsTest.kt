package odu.reflow

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ReflowMarginsTest {
    @Test
    fun dropsChangingRunningHeadsAfterDigitNormalization() {
        val pages = (12..14).map { number ->
            page(
                number - 12,
                run("Annual Report | $number", 48f, 16f, width = 180f),
                run("Holdings stayed diversified through the quarter.", 48f, 160f, width = 340f),
                height = 840f,
            )
        }

        val blocks = ReadingOrder.build(pages)
        val text = blocks.joinToString(" ") { it.text }

        assertEquals(
            listOf(
                "Holdings stayed diversified through the quarter.",
                "Holdings stayed diversified through the quarter.",
                "Holdings stayed diversified through the quarter.",
            ),
            blocks.map { it.text },
        )
        assertFalse(text.contains("Annual Report"))
        assertTrue(ReflowCheck.conserves(pages, blocks))
    }

    @Test
    fun dropsLoneRomanNumeralsInAConsistentFooterBand() {
        val numerals = listOf("iv", "v", "vi")
        val pages = numerals.mapIndexed { index, numeral ->
            page(
                index,
                run("The preface continues with the same argument.", 48f, 160f, width = 320f),
                run(numeral, 286f, 800f, width = 18f),
                height = 840f,
            )
        }

        val blocks = ReadingOrder.build(pages)

        assertEquals(
            listOf(
                "The preface continues with the same argument.",
                "The preface continues with the same argument.",
                "The preface continues with the same argument.",
            ),
            blocks.map { it.text },
        )
        assertTrue(ReflowCheck.conserves(pages, blocks))
    }

    @Test
    fun keepsInBodyNumbersWhenFooterPageNumbersAreStripped() {
        val pages = (1..3).map { number ->
            page(
                number - 1,
                run("There were 12 accounts in region $number.", 48f, 160f, width = 300f),
                run("Note 4 still belongs in the body.", 48f, 182f, width = 260f),
                run(number.toString(), 280f, 800f, width = 16f),
                height = 840f,
            )
        }

        val blocks = ReadingOrder.build(pages)
        val text = blocks.joinToString(" ") { it.text }

        assertTrue(text.contains("There were 12 accounts in region 1."), text)
        assertTrue(text.contains("Note 4 still belongs in the body."), text)
        assertFalse(blocks.any { it.text.trim() == "1" || it.text.trim() == "2" || it.text.trim() == "3" })
        assertTrue(ReflowCheck.conserves(pages, blocks))
    }

    @Test
    fun keepsAPageNumberThatAppearsOnOnlyOnePage() {
        val page = page(
            0,
            run("A single page still shows its number.", 48f, 160f, width = 280f),
            run("1", 280f, 800f, width = 16f),
            height = 840f,
        )

        val text = ReadingOrder.build(listOf(page)).joinToString(" ") { it.text }

        assertTrue(text.contains("A single page still shows its number."), text)
        assertTrue(text.contains("1"), text)
        assertTrue(ReflowCheck.conserves(listOf(page), ReadingOrder.build(listOf(page))))
    }

    @Test
    fun dropsRepeatedHeadersOnTaggedPages() {
        val pages = (0..2).map { index ->
            taggedPage(
                index,
                header = "Annual Report 2024",
                body = "Tagged body $index stays in the reading flow.",
            )
        }

        val blocks = ReadingOrder.build(pages)

        assertEquals(
            listOf(
                "Tagged body 0 stays in the reading flow.",
                "Tagged body 1 stays in the reading flow.",
                "Tagged body 2 stays in the reading flow.",
            ),
            blocks.map { it.text },
        )
        assertTrue(ReflowCheck.conserves(pages, blocks))
    }

    @Test
    fun skipsArtifactHeadersOnTaggedPages() {
        val pages = (0..1).map { index ->
            val header = run("Confidential draft", 48f, 16f, width = 150f).copy(mcid = 0)
            val body = run("The published chapter starts here.", 48f, 160f, width = 280f).copy(mcid = 1)
            page(index, header, body, height = 840f).copy(
                structure = StructureNode(
                    type = "Document",
                    children = listOf(
                        StructureNode("Artifact", mcids = listOf(0)),
                        StructureNode("P", mcids = listOf(1)),
                    ),
                ),
            )
        }

        val blocks = ReadingOrder.build(pages)
        val text = blocks.joinToString(" ") { it.text }

        assertFalse(text.contains("Confidential draft"), text)
        assertTrue(text.contains("The published chapter starts here."), text)
        assertTrue(ReflowCheck.conserves(pages, blocks))
    }

    @Test
    fun dropsNoMcidArtifactHeadersAndFooters() {
        val pages = (0..1).map { index ->
            val header = run("Carysil Limited", 400f, 51f, width = 120f).copy(artifact = true)
            val footer = run("Page ${index + 1} of 15", 260f, 782f, width = 80f).copy(artifact = true)
            val body = run("The published chapter starts here.", 48f, 160f, width = 280f).copy(mcid = 1)
            page(index, header, body, footer, height = 842f, width = 595f).copy(
                structure = StructureNode(
                    type = "Document",
                    children = listOf(
                        StructureNode("Artifact"),
                        StructureNode("P", mcids = listOf(1)),
                    ),
                ),
            )
        }

        val blocks = ReadingOrder.build(pages)
        val text = blocks.joinToString(" ") { it.text }

        assertFalse(text.contains("Carysil Limited"), text)
        assertFalse(text.contains("Page 1 of 15"), text)
        assertFalse(text.contains("Page 2 of 15"), text)
        assertTrue(text.contains("The published chapter starts here."), text)
        assertTrue(ReflowCheck.conserves(pages, blocks))
    }

    @Test
    fun dropsRepeatingA4HeadersJustOutsideTheOldSevenPercentBand() {
        val pages = (2..3).map { number ->
            page(
                number - 2,
                run("Carysil Limited", 400f, 50.7f, fontSize = 10f, width = 110f),
                run("November 05, 2026", 390f, 60.5f, fontSize = 10f, width = 120f),
                run("Body line $number stays in the reading flow.", 72f, 120f, width = 340f),
                run("Page $number of 15", 260f, 781.6f, fontSize = 12f, width = 80f),
                height = 841.92f,
                width = 595.2f,
            )
        }

        val blocks = ReadingOrder.build(pages)
        val text = blocks.joinToString(" ") { it.text }

        assertFalse(text.contains("Carysil Limited"), text)
        assertFalse(text.contains("November 05, 2026"), text)
        assertFalse(text.contains("Page 2 of 15"), text)
        assertFalse(text.contains("Page 3 of 15"), text)
        assertTrue(text.contains("Body line 2 stays in the reading flow."), text)
        assertTrue(text.contains("Body line 3 stays in the reading flow."), text)
        assertTrue(ReflowCheck.conserves(pages, blocks))
    }

    @Test
    fun keepsUniqueBodyLinesNearTheWidenedMarginBand() {
        val pages = listOf(
            page(
                0,
                run("Repeated running head", 48f, 52f, width = 160f),
                run("Opening remarks stay near the top.", 48f, 60f, width = 280f),
                run("Closing remarks stay near the bottom.", 48f, 768f, width = 300f),
                run("Repeated running foot", 48f, 790f, width = 150f),
                height = 842f,
                width = 595f,
            ),
            page(
                1,
                run("Repeated running head", 48f, 52f, width = 160f),
                run("Preface continues near the top.", 48f, 60f, width = 260f),
                run("Appendix notes stay near the bottom.", 48f, 768f, width = 300f),
                run("Repeated running foot", 48f, 790f, width = 150f),
                height = 842f,
                width = 595f,
            ),
        )

        val blocks = ReadingOrder.build(pages)
        val text = blocks.joinToString(" ") { it.text }

        assertFalse(text.contains("Repeated running head"), text)
        assertFalse(text.contains("Repeated running foot"), text)
        assertTrue(text.contains("Opening remarks stay near the top."), text)
        assertTrue(text.contains("Preface continues near the top."), text)
        assertTrue(text.contains("Closing remarks stay near the bottom."), text)
        assertTrue(text.contains("Appendix notes stay near the bottom."), text)
        assertTrue(ReflowCheck.conserves(pages, blocks))
    }

    @Test
    fun joinsAParagraphThatContinuesAcrossAPageBreak() {
        val first = page(
            0,
            run("The committee reviewed the annual", 48f, 740f, width = 500f),
            height = 840f,
        )
        val second = page(
            1,
            run("results and approved the budget.", 48f, 80f, width = 280f),
            height = 840f,
        )

        val blocks = ReadingOrder.build(listOf(first, second))

        assertEquals("The committee reviewed the annual results and approved the budget.", blocks.single().text)
        assertTrue(ReflowCheck.conserves(listOf(first, second), blocks))
    }

    @Test
    fun joinsACrossPageParagraphThatStartsWithALowercaseWord() {
        val first = page(
            0,
            run("Investors who ignore the margin of", 48f, 740f, width = 500f),
            height = 840f,
        )
        val second = page(
            1,
            run("safety eventually pay for that neglect.", 72f, 80f, width = 300f),
            height = 840f,
        )

        val blocks = ReadingOrder.build(listOf(first, second))

        assertEquals(
            "Investors who ignore the margin of safety eventually pay for that neglect.",
            blocks.single().text,
        )
        assertTrue(ReflowCheck.conserves(listOf(first, second), blocks))
    }

    @Test
    fun keepsAnIntentionalBreakWhenThePageEndsASentence() {
        val first = page(
            0,
            run("The committee approved the budget.", 48f, 740f, width = 500f),
            height = 840f,
        )
        val second = page(
            1,
            run("The next chapter opens with cash.", 48f, 80f, width = 280f),
            height = 840f,
        )

        val blocks = ReadingOrder.build(listOf(first, second))

        assertEquals(
            listOf("The committee approved the budget.", "The next chapter opens with cash."),
            blocks.map { it.text },
        )
        assertTrue(ReflowCheck.conserves(listOf(first, second), blocks))
    }

    @Test
    fun keepsAnIntentionalBreakWhenTheLastLineIsShort() {
        val first = page(
            0,
            run("A short close", 48f, 740f, width = 110f),
            height = 840f,
        )
        val second = page(
            1,
            run("A new paragraph starts on this page.", 48f, 80f, width = 280f),
            height = 840f,
        )

        val blocks = ReadingOrder.build(listOf(first, second))

        assertEquals(
            listOf("A short close", "A new paragraph starts on this page."),
            blocks.map { it.text },
        )
        assertTrue(ReflowCheck.conserves(listOf(first, second), blocks))
    }

    @Test
    fun joinsTheCarysilSentenceAfterTheFooterIsStripped() {
        val pages = listOf(
            page(
                0,
                run("Our surfaces business saw a softer demand to GBP5.8 million as against GBP7 million of last", 72f, 748f, width = 460f),
                run("Page 2 of 15", 260f, 782f, width = 80f),
                height = 842f,
                width = 595f,
            ).copy(images = listOf(PageImage("p0-i0", 500f, 800f, 540f, 830f))),
            page(
                1,
                run("year. In the US, the United Granite grew its revenue.", 72f, 92f, width = 400f),
                run("Page 3 of 15", 260f, 782f, width = 80f),
                height = 842f,
                width = 595f,
            ),
        )

        val blocks = ReadingOrder.build(pages)
        val text = blocks.joinToString(" ") { it.text }

        assertEquals(
            "Our surfaces business saw a softer demand to GBP5.8 million as against GBP7 million of last year. In the US, the United Granite grew its revenue.",
            blocks.single { it.style == BlockStyle.Body }.text,
        )
        assertFalse(text.contains("Page 2 of 15"), text)
        assertTrue(ReflowCheck.conserves(pages, blocks))
    }

    @Test
    fun joinsCrossPageLinesInsideParagraphBuilder() {
        val first = line("The long line fills the measure of this column", 0, 48f, 740f, 500f)
        val second = line("and the next page continues the same sentence.", 1, 48f, 80f, 340f)
        val blocks = buildParagraphs(
            listOf(PlacedLine(first, 548f), PlacedLine(second, 548f)),
        )

        assertEquals(
            "The long line fills the measure of this column and the next page continues the same sentence.",
            blocks.single().text,
        )
    }
}

private fun taggedPage(index: Int, header: String, body: String): PageText {
    val headerRun = run(header, 48f, 16f, width = 180f).copy(mcid = 0)
    val bodyRun = run(body, 48f, 160f, width = 320f).copy(mcid = 1)
    return page(index, headerRun, bodyRun, height = 840f).copy(
        structure = StructureNode(
            type = "Document",
            children = listOf(
                StructureNode("P", mcids = listOf(0)),
                StructureNode("P", mcids = listOf(1)),
            ),
        ),
    )
}

private fun line(text: String, pageIndex: Int, left: Float, top: Float, width: Float): Line {
    return Line(listOf(run(text, left, top, width = width)), pageIndex)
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
