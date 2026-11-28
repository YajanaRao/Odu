package com.yajana.odu

import android.graphics.Bitmap
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.yajana.odu.pdf.PdfTexts
import com.yajana.odu.ui.reader.ReflowPane
import com.yajana.odu.ui.theme.OduTheme
import com.yajana.odu.data.ReaderTheme
import java.io.File
import odu.reflow.BlockStyle
import odu.reflow.ReadingOrder
import odu.reflow.ReflowCheck
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ReflowPipelineTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun noSpaceGlyphsStayInOrder() {
        val text = reflow("no-spaces.pdf")
        val flat = text.replace(Regex("\\s+"), " ")
        assertTrue(flat, flat.contains("Who is writing, and what the thread is for."))
        assertTrue(flat, flat.contains("His name on the forum is phreakv6."))
        assertTrue(wordsPerBlock(text) >= 6)
    }

    @Test
    fun singleColumnKeepsTheSentence() {
        val text = reflow("single-column.pdf")
        assertTrue(text, text.contains("The quick brown fox jumps over the lazy dog."))
    }

    @Test
    fun twoColumnsReadLeftThenRight() {
        val text = reflow("two-column.pdf")
        val left = text.indexOf("Left column begins")
        val right = text.indexOf("Right column begins")
        assertTrue(text, left >= 0 && right > left)
        assertTrue(text, text.indexOf("Left column continues") < text.indexOf("Right column begins"))
    }

    @Test
    fun richDocumentKeepsImageLinkAndTable() {
        val extracted = extract("rich.pdf")
        val blocks = ReadingOrder.build(extracted.pages)
        val text = blocks.joinToString("\n") { it.text }
        assertTrue(text, text.contains("Read the note."))
        assertTrue(text, !text.contains("Sample Header"))
        assertTrue(ReflowCheck.conserves(extracted.pages, blocks))
        assertTrue(ReflowCheck.imagesMatch(extracted.pages, blocks))
        assertTrue(ReflowCheck.linksMatch(extracted.pages, blocks))
        assertTrue(blocks.any { it.style == BlockStyle.Image })
        assertTrue(blocks.any { it.links.any { link -> link.uri == "https://example.com/note" } })
        assertTrue(blocks.any { it.links.any { link -> link.targetPage == 1 } })
        checkGolden("rich.pdf", text)
    }

    @Test
    fun taggedHeadingPrecedesTheParagraph() {
        val extracted = extract("tagged.pdf")
        val blocks = ReadingOrder.build(extracted.pages)
        val text = blocks.joinToString("\n") { it.text }
        assertTrue(extracted.pages.first().structure?.usable() == true)
        assertTrue(text, text.indexOf("Tagged title") >= 0)
        assertTrue(text, text.indexOf("Tagged title") < text.indexOf("Tagged body"))
        assertEquals(BlockStyle.Heading, blocks.first { it.text.contains("Tagged title") }.style)
        checkGolden("tagged.pdf", text)
    }

    @Test
    fun corpusFilesProduceReadableText() {
        listOf(
            "verapdf/headings.pdf",
            "verapdf/table.pdf",
            "verapdf/links.pdf",
            "pdfjs/rotated.pdf",
            "pdfjs/issue6106.pdf",
        ).forEach { name ->
            val extracted = extract(name)
            val blocks = ReadingOrder.build(extracted.pages)
            val text = blocks.joinToString("\n") { block ->
                if (block.style == BlockStyle.Region) block.text else block.text
            }
            assertTrue(name, text.any { it.isLetter() })
            assertTrue(name, ReflowCheck.conserves(extracted.pages, blocks))
            assertTrue(name, ReflowCheck.imagesMatch(extracted.pages, blocks))
            assertTrue(name, ReflowCheck.linksMatch(extracted.pages, blocks))
            checkGolden(name, text)
        }
    }

    @Test
    fun chromiumBrokerNoteReadsInColumns() {
        assertBrokerNote("broker-chromium.pdf")
    }

    @Test
    fun writerBrokerNoteReadsInColumns() {
        assertBrokerNote("broker-writer.pdf")
    }

    @Test
    fun chromiumSpacingKeepsWordsIntact() {
        assertSpacing("spacing-chromium.pdf")
    }

    @Test
    fun writerSpacingKeepsWordsIntact() {
        assertSpacing("spacing-writer.pdf")
    }

    @Test
    fun chromiumNoSpaceSentenceStaysWhole() {
        val text = reflow("nospace-chromium.pdf").replace(Regex("\\s+"), " ")
        assertTrue(text, text.contains("Who is writing, and what the thread is for."))
        assertTrue(text, text.contains("His name on the forum is phreakv6."))
        assertFalse(text.contains("writin "))
    }

    @Test
    fun screenshotSpacingReflow() {
        saveReflowShot("spacing-chromium.pdf", "reflow-spacing.png")
    }

    private fun assertSpacing(name: String) {
        val extracted = extract(name)
        val blocks = ReadingOrder.build(extracted.pages)
        val text = blocks.joinToString("\n") { it.text }
        val flat = text.replace(Regex("\\s+"), " ")
        assertTrue("$name\n$text", flat.contains("OVERVIEW"))
        assertFalse("$name\n$text", flat.contains("O V"))
        assertTrue("$name\n$text", flat.contains("Times are in India Standard Time."))
        assertTrue("$name\n$text", flat.contains("Bharani Manoharan"))
        assertTrue("$name\n$text", flat.contains("phreakv6"))
        assertTrue("$name\n$text", flat.contains("The ages are the charts and screenshots."))
        assertTrue(blocks.none { block ->
            block.style == BlockStyle.Heading && block.text.count { it.isLetter() } < 3
        })
        assertTrue(name, ReflowCheck.conserves(extracted.pages, blocks))
        checkGolden(name, text)
    }

    @Test
    fun screenshotBrokerReflow() {
        saveReflowShot("broker-chromium.pdf", "reflow-broker.png")
    }

    private fun saveReflowShot(pdf: String, fileName: String) {
        val extracted = extract(pdf)
        val blocks = ReadingOrder.build(extracted.pages)
        compose.setContent {
            OduTheme(ReaderTheme.Light) {
                ReflowPane(
                    blocks = blocks,
                    initialIndex = 0,
                    fontScale = 1f,
                    onVisibleIndex = {},
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        val image = compose.onRoot().captureToImage()
        val bitmap = Bitmap.createBitmap(image.width, image.height, Bitmap.Config.ARGB_8888)
        image.asAndroidBitmap(bitmap)
        val file = File(outputDir(), fileName)
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        assertTrue(file.length() > 1000)
    }

    private fun assertBrokerNote(name: String) {
        val extracted = extract(name)
        val blocks = ReadingOrder.build(extracted.pages)
        val text = blocks.joinToString("\n") { it.text }
        val left = text.indexOf("shifted since last quarter")
        val power = text.indexOf("Pricing power held")
        val watch = text.indexOf("What to watch next quarter")
        val risk = text.indexOf("would slow the quarter")
        assertTrue("$name\n$text", left >= 0 && power > left && watch > power && risk > watch)
        assertTrue("$name\n$text", text.contains("Deal slippage is limited to two accounts."))
        assertTrue("$name\n$text", text.contains("The pace of hiring is steady."))
        assertTrue("$name\n$text", text.contains("Revenue") && text.contains("Bookings"))
        assertTrue(blocks.none { it.text.trim() == "•" })
        val words = text.split(Regex("\\s+")).count { it.isNotBlank() }
        val prose = blocks.count { it.style == BlockStyle.Body }.coerceAtLeast(1)
        assertTrue("$name fragmented\n$text", words / prose >= 6)
        assertTrue(name, ReflowCheck.conserves(extracted.pages, blocks))
        checkGolden(name, text)
    }

    @Test
    fun screenshotNoSpaceReflow() {
        val extracted = extract("no-spaces.pdf")
        val blocks = ReadingOrder.build(extracted.pages)
        compose.setContent {
            OduTheme(ReaderTheme.Light) {
                ReflowPane(
                    blocks = blocks,
                    initialIndex = 0,
                    fontScale = 1f,
                    onVisibleIndex = {},
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        val image = compose.onRoot().captureToImage()
        val bitmap = Bitmap.createBitmap(image.width, image.height, Bitmap.Config.ARGB_8888)
        image.asAndroidBitmap(bitmap)
        val file = File(outputDir(), "reflow-no-spaces.png")
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        assertTrue(file.length() > 1000)
    }

    private fun reflow(name: String): String {
        val extracted = extract(name)
        val blocks = ReadingOrder.build(extracted.pages)
        val text = blocks.joinToString("\n") { it.text }
        checkGolden(name, text)
        assertTrue(name, ReflowCheck.conserves(extracted.pages, blocks))
        return text
    }

    private fun checkGolden(name: String, text: String) {
        val actual = text.trim() + "\n"
        writeText(name, actual)
        val expected = golden(name)
        if (expected != null) assertEquals(name, expected, actual)
    }

    private fun extract(name: String) = PdfTexts.extract(app(), copyAsset(name)) { _, _ -> }

    private fun copyAsset(name: String): File {
        val destination = File(app().cacheDir, name.replace('/', '-'))
        test().assets.open("samples/$name").use { input ->
            destination.outputStream().use { input.copyTo(it) }
        }
        return destination
    }

    private fun writeText(name: String, text: String) {
        val file = File(outputDir(), name.substringAfterLast('/') + ".txt")
        file.writeText(text.trim() + "\n")
    }

    private fun golden(name: String): String? {
        val path = "samples/golden/${name.substringAfterLast('/')}.txt"
        return runCatching {
            test().assets.open(path).bufferedReader().use { it.readText() }
        }.getOrNull()
    }

    private fun wordsPerBlock(text: String): Int {
        val words = text.split(Regex("\\s+")).count { it.isNotBlank() }
        val blocks = text.lines().count { it.isNotBlank() }.coerceAtLeast(1)
        return words / blocks
    }

    private fun outputDir(): File = app().filesDir.apply { mkdirs() }

    private fun test() = InstrumentationRegistry.getInstrumentation().context

    private fun app() = InstrumentationRegistry.getInstrumentation().targetContext
}

private fun androidx.compose.ui.graphics.ImageBitmap.asAndroidBitmap(into: Bitmap) {
    val pixels = IntArray(width * height)
    readPixels(pixels)
    into.setPixels(pixels, 0, width, 0, 0, width, height)
}
