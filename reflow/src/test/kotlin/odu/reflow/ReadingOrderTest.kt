package odu.reflow

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.assertFalse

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
    fun dropsPageNumbersThatChangeEachPage() {
        val pages = listOf(1, 2, 3).map { number ->
            page(
                number - 1,
                run("Section $number text.", 48f, 160f, width = 260f),
                run(number.toString(), 280f, 800f, width = 16f),
                height = 840f,
            )
        }

        val blocks = ReadingOrder.build(pages)
        val text = blocks.joinToString(" ") { it.text }

        assertEquals(listOf("Section 1 text.", "Section 2 text.", "Section 3 text."), blocks.map { it.text })
        assertTrue(text.contains("Section 1 text."))
        assertTrue(ReflowCheck.conserves(pages, blocks))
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
    fun keepsWideWordSpacingInsideOneLine() {
        val page = page(
            0,
            run("Who", 48f, 140f, width = 36f),
            run("is", 100f, 140f, width = 16f),
            run("writing,", 132f, 140f, width = 70f),
            run("and", 220f, 140f, width = 32f),
            run("what", 268f, 140f, width = 40f),
            run("the", 324f, 140f, width = 28f),
            run("thread", 368f, 140f, width = 52f),
            run("is", 436f, 140f, width = 16f),
            run("for.", 468f, 140f, width = 28f),
        )

        assertEquals(
            "Who is writing, and what the thread is for.",
            ReadingOrder.build(listOf(page)).joinToString(" ") { it.text },
        )
    }

    @Test
    fun doesNotJoinAHyphenAcrossColumns() {
        val page = page(
            0,
            run("The commit-", 40f, 140f, width = 180f),
            run("tee starts the right column.", 320f, 140f, width = 200f),
        )

        val text = ReadingOrder.build(listOf(page)).map { it.text }

        assertEquals(listOf("The commit-", "tee starts the right column."), text)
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

    @Test
    fun keepsKerningAndTrackingInsideWords() {
        val kerned = glyphs("Bharani", 48f, 100f, 12f, extra = 0.4f)
        val tracked = glyphs("OVERVIEW", 48f, 140f, 20f, extra = 20f * 0.22f).mapIndexed { index, run ->
            run.copy(fontSize = 20f, spaceBefore = index > 0)
        }
        val spaced = glyphs("Manoharan", 200f, 100f, 12f, extra = 0.4f).mapIndexed { index, run ->
            if (index == 0) run.copy(spaceBefore = true) else run
        }
        val page = page(0, *(kerned + spaced + tracked).toTypedArray())
        val blocks = ReadingOrder.build(listOf(page))
        val text = blocks.joinToString(" ") { it.text }

        assertTrue(text.contains("Bharani Manoharan"), text)
        assertTrue(text.contains("OVERVIEW"), text)
        assertFalse(text.contains("O V"), text)
        assertFalse(text.contains("Bha ra"), text)
        assertEquals(BlockStyle.Heading, blocks.first { it.text.contains("OVERVIEW") }.style)
    }

    @Test
    fun keepsTheWordSpaceInATrackedHeading() {
        val key = glyphs("KEY", 40f, 80f, 18f, extra = 3f).mapIndexed { index, run ->
            run.copy(spaceBefore = index > 0)
        }
        val findings = glyphs("FINDINGS", key.last().right + 14f, 80f, 18f, extra = 3f).mapIndexed { index, run ->
            run.copy(spaceBefore = true)
        }
        val text = ReadingOrder.build(listOf(page(0, *(key + findings).toTypedArray()))).joinToString(" ") { it.text }

        assertEquals("KEY FINDINGS", text)
    }

    @Test
    fun keepsAMiddotOnItsLine() {
        val broker = glyphs("Broker", 40f, 90f, 14f, extra = 0.3f)
        val note = glyphs("note", broker.last().right + 6f, 90f, 14f, extra = 0.3f).mapIndexed { index, run ->
            if (index == 0) run.copy(spaceBefore = true) else run
        }
        val dotLeft = note.last().right + 5f
        val dot = TextRun("·", dotLeft, 96f, dotLeft + 4f, 102f, 14f, spaceBefore = true)
        val march = glyphs("March", dot.right + 6f, 90f, 14f, extra = 0.3f).mapIndexed { index, run ->
            if (index == 0) run.copy(spaceBefore = true) else run
        }
        val text = ReadingOrder.build(listOf(page(0, *(broker + note + listOf(dot) + march).toTypedArray())))
            .joinToString(" ") { it.text }

        assertEquals("Broker note · March", text)
    }

    @Test
    fun doesNotPromoteALoneGlyphToAHeading() {
        val word = glyphs("writing", 48f, 160f, 12f, extra = 0.3f).toMutableList()
        val gee = word.removeAt(word.lastIndex)
        word += gee.copy(bottom = gee.bottom + 5f)
        val page = page(
            0,
            run("The thread", 48f, 80f, fontSize = 22f, width = 140f),
            *word.toTypedArray(),
        )
        val blocks = ReadingOrder.build(listOf(page))
        val body = blocks.filter { it.style == BlockStyle.Body }.joinToString(" ") { it.text }

        assertTrue(body.contains("writing"), body)
        assertFalse(blocks.any { it.style == BlockStyle.Heading && it.text.trim() == "g" })
    }

    @Test
    fun reflowsSingleColumnProseThatHasNoSpaceGlyphs() {
        val page = forumPage()
        val blocks = ReadingOrder.build(listOf(page))
        val body = blocks.filter { it.style == BlockStyle.Body }.joinToString(" ") { it.text }

        assertEquals(BlockStyle.Heading, blocks.first().style)
        assertFalse(blocks.drop(1).any { it.style == BlockStyle.Heading })
        assertTrue(body.contains("Who is writing, and what the thread is for."))
        assertTrue(body.contains("His name on the forum is phreakv6."))
        assertTrue(body.contains("Bharani Manoharan."))
        assertTrue(body.contains("December 31, 2024."))
        assertTrue(body.contains("more than eight years"))
        val words = body.split(Regex("\\s+")).count { it.isNotBlank() }
        val paragraphs = blocks.count { it.style == BlockStyle.Body }.coerceAtLeast(1)
        assertTrue(words / paragraphs >= 8, body)
        assertTrue(ReflowCheck.conserves(listOf(page), blocks))
    }

    @Test
    fun keepsAHyphenWhenTheDocumentUsesTheHyphenatedWord() {
        val page = page(
            0,
            run("A well-known result.", 48f, 100f, width = 280f),
            run("The well-", 48f, 140f, width = 200f),
            run("known author.", 48f, 162f, width = 210f),
        )

        val text = ReadingOrder.build(listOf(page)).joinToString(" ") { it.text }

        assertTrue(text.contains("well-known"))
        assertFalse(text.contains("well- known"))
        assertFalse(text.contains("wellknown"))
    }

    @Test
    fun keepsHyphensOnCompoundWordsBrokenAcrossLines() {
        val page = page(
            0,
            run("This conference call may contain forward-", 48f, 140f, width = 360f),
            run("looking statements about the company.", 48f, 162f, width = 340f),
            run("Press star then zero on your touch-", 48f, 200f, width = 340f),
            run("tone phone to ask a question.", 48f, 222f, width = 300f),
            run("A well-known result still keeps its hyphen.", 48f, 260f, width = 340f),
        )

        val text = ReadingOrder.build(listOf(page)).joinToString(" ") { it.text }

        assertTrue(text.contains("forward-looking"), text)
        assertTrue(text.contains("touch-tone"), text)
        assertFalse(text.contains("forwardlooking"), text)
        assertFalse(text.contains("touchtone"), text)
        assertFalse(text.contains("forward- looking"), text)
        assertFalse(text.contains("touch- tone"), text)
    }

    @Test
    fun stillJoinsAMidWordLineBreakHyphen() {
        val page = page(
            0,
            run("The commit-", 48f, 140f, width = 200f),
            run("tee met today after the transcript.", 48f, 162f, width = 280f),
            run("Please read the transcript.", 48f, 200f, width = 220f),
        )

        val text = ReadingOrder.build(listOf(page)).joinToString(" ") { it.text }

        assertTrue(text.contains("committee met today"), text)
        assertFalse(text.contains("commit-tee"), text)
        assertFalse(text.contains("commit- tee"), text)
    }

    @Test
    fun rendersAGridAsARegionAndKeepsItsWords() {
        val cells = listOf("A", "B", "C", "D", "E", "F", "G", "H", "I")
        val runs = cells.mapIndexed { index, label ->
            val column = index % 3
            val row = index / 3
            run(label, 40f + column * 40f, 100f + row * 18f, width = 16f)
        }
        val page = page(0, *runs.toTypedArray())
        val blocks = ReadingOrder.build(listOf(page))

        assertEquals(1, blocks.size)
        assertEquals(BlockStyle.Region, blocks.single().style)
        cells.forEach { assertTrue(blocks.single().text.contains(it)) }
        assertTrue(ReflowCheck.conserves(listOf(page), blocks))
    }

    @Test
    fun placesAnImageAndKeepsALink() {
        val page = page(0, run("Read the note.", 48f, 140f, width = 220f)).copy(
            images = listOf(PageImage("p0-i0", 48f, 40f, 120f, 100f)),
            links = listOf(PageLink(48f, 140f, 120f, 156f, uri = "https://example.com")),
        )
        val blocks = ReadingOrder.build(listOf(page))

        assertEquals(BlockStyle.Image, blocks.first().style)
        assertEquals("p0-i0", blocks.first().imageKey)
        assertTrue(blocks.any { it.links.any { link -> link.uri == "https://example.com" } })
        assertTrue(ReflowCheck.imagesMatch(listOf(page), blocks))
        assertTrue(ReflowCheck.linksMatch(listOf(page), blocks))
    }

    @Test
    fun followsTagsWhenTheyDisagreeWithVerticalPosition() {
        val title = run("Tagged title", 48f, 200f, fontSize = 12f, width = 140f).copy(mcid = 0)
        val body = run("Tagged body comes first in the file.", 48f, 80f, width = 280f).copy(mcid = 1)
        val page = page(0, title, body).copy(
            structure = StructureNode(
                type = "Document",
                children = listOf(
                    StructureNode("H1", mcids = listOf(0)),
                    StructureNode("P", mcids = listOf(1)),
                ),
            ),
        )

        val blocks = ReadingOrder.build(listOf(page))

        assertEquals("Tagged title", blocks.first().text)
        assertEquals(BlockStyle.Heading, blocks.first().style)
        assertEquals("Tagged body comes first in the file.", blocks[1].text)
    }

    @Test
    fun readsABrokerNoteColumnByColumn() {
        val page = brokerNote()
        val blocks = ReadingOrder.build(listOf(page))
        val text = blocks.joinToString("\n") { it.text }

        val left = text.indexOf("Discretionary programs remain under review, and the demand picture has not materially shifted since last quarter.")
        val callout = text.indexOf("Pricing power held in the core book.")
        val right = text.indexOf("What to watch next quarter: Whether North America growth persists.")
        val sidebar = text.indexOf("A pause in North America would slow the quarter.")
        assertTrue(left >= 0 && callout > left && right > callout && sidebar > right, text)
        assertTrue(text.contains("Deal slippage is limited to two accounts."), text)
        assertTrue(text.contains("The pace of hiring is steady."), text)
        assertFalse(blocks.any { it.text.trim() == "•" || it.text.trim() == "-" })
        val words = text.split(Regex("\\s+")).count { it.isNotBlank() }
        val prose = blocks.count { it.style == BlockStyle.Body }.coerceAtLeast(1)
        assertTrue(words / prose >= 6, "fragmented:\n$text")
        val table = blocks.first { it.text.contains("Revenue") }
        assertEquals(BlockStyle.Region, table.style)
        assertTrue(table.text.contains("12.4") && table.text.contains("Bookings"))
        assertTrue(ReflowCheck.conserves(listOf(page), blocks))
    }

    @Test
    fun fallsBackWhenTagsReadAcrossColumns() {
        val left = listOf(
            run("Left column starts here and continues.", 40f, 100f, width = 200f).copy(mcid = 0),
            run("Left column finishes the thought.", 40f, 122f, width = 190f).copy(mcid = 1),
        )
        val right = listOf(
            run("Right column starts here instead.", 320f, 100f, width = 200f).copy(mcid = 2),
            run("Right column finishes afterwards.", 320f, 122f, width = 200f).copy(mcid = 3),
        )
        val page = page(0, *(left + right).toTypedArray()).copy(
            structure = StructureNode(
                type = "Document",
                children = listOf(0, 2, 1, 3).map { id -> StructureNode("P", mcids = listOf(id)) },
            ),
        )

        val text = ReadingOrder.build(listOf(page)).joinToString(" ") { it.text }

        assertTrue(text.indexOf("Left column starts") < text.indexOf("Right column starts"), text)
        assertTrue(text.indexOf("Left column finishes") < text.indexOf("Right column starts"), text)
    }
}

private fun brokerNote(): PageText {
    val runs = mutableListOf<TextRun>()
    runs += run("TCS company update", 36f, 28f, fontSize = 18f, width = 240f)
    runs += run("Broker note", 36f, 54f, fontSize = 9f, width = 80f)
    listOf(
        "Discretionary programs remain" to 96f,
        "under review, and the demand" to 112f,
        "picture has not materially" to 128f,
        "shifted since last quarter." to 144f,
    ).forEach { (line, top) -> runs += run(line, 36f, top, width = 210f) }
    runs += run("•", 44f, 188f, width = 10f)
    runs += run("Pricing power held in the core book.", 60f, 188f, width = 180f)
    runs += run("•", 44f, 208f, width = 10f)
    runs += run("Deal slippage is limited to two accounts.", 60f, 208f, width = 190f)
    listOf(
        "What to watch next quarter:" to 98f,
        "Whether North America growth" to 114f,
        "persists. Demand without" to 130f,
        "near-term value scrutiny." to 146f,
        "The pace of hiring is steady." to 200f,
        "Backlog covers two quarters." to 216f,
    ).forEach { (line, top) -> runs += run(line, 280f, top, width = 190f) }
    runs += run("Key risk", 500f, 98f, fontSize = 13f, width = 70f)
    runs += run("A pause in North America", 500f, 120f, fontSize = 10f, width = 90f)
    runs += run("would slow the quarter.", 500f, 136f, fontSize = 10f, width = 90f)
    listOf(
        Triple("Revenue", "12.4", "+8%"),
        Triple("Margin", "24.1", "+1pt"),
        Triple("Bookings", "9.8", "-3%"),
    ).forEachIndexed { row, (name, value, change) ->
        val top = 280f + row * 16f
        runs += run(name, 40f, top, width = 70f)
        runs += run(value, 150f, top, width = 36f)
        runs += run(change, 230f, top, width = 36f)
    }
    return page(0, *runs.toTypedArray(), width = 612f, height = 792f).copy(
        frames = listOf(
            PageFrame(32f, 176f, 250f, 236f),
            PageFrame(268f, 90f, 270f, 250f),
        ),
    )
}

private fun forumPage(): PageText {
    val runs = mutableListOf<TextRun>()
    runs += word("The thread", 48f, 72f, 22f)
    var y = 120f
    listOf(
        listOf("Who", "is", "writing,", "and", "what", "the", "thread", "is", "for."),
        listOf("His", "name", "on", "the", "forum", "is", "phreakv6."),
        listOf("Bharani", "Manoharan.", "He", "opened", "this", "thread", "on", "December", "31,", "2024."),
        listOf("He", "had", "already", "been", "active", "on", "ValuePickr", "for", "more", "than", "eight", "years."),
    ).forEach { line ->
        var x = 48f
        line.forEachIndexed { index, token ->
            val jitter = if (index % 2 == 0) -1.2f else 1.1f
            val placed = word(token, x, y + jitter, 11f)
            runs += placed
            x = placed.right + 3.2f
        }
        y += 20f
    }
    return PageText(0, 600f, 800f, runs)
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

private fun word(text: String, left: Float, top: Float, fontSize: Float): TextRun {
    val width = text.length * fontSize * 0.5f
    return TextRun(text, left, top, left + width, top + fontSize * 1.15f, fontSize)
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
