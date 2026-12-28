package odu.preview

import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import odu.reflow.ReadingOrder

class GoldenReflowTest {
    @Test
    fun singleColumn() = assertGolden("single-column.pdf")

    @Test
    fun twoColumn() = assertGolden("two-column.pdf")

    @Test
    fun noSpaces() = assertGolden("no-spaces.pdf")

    @Test
    fun taggedHeading() = assertGolden("tagged.pdf")

    @Test
    fun richDocument() = assertGolden("rich.pdf")

    @Test
    fun brokerNote() = assertGolden("broker-chromium.pdf")

    @Test
    fun veraPdfHeadings() = assertGolden("verapdf-headings.pdf")

    @Test
    fun rotatedPage() = assertGolden("rotated.pdf")

    @Test
    fun carysilTranscriptPages() = assertGolden("carysil-pages-1-4.pdf")

    private fun assertGolden(name: String) {
        val pdf = resourcePath("pdfs/$name")
        val extracted = PdfExtract.extract(pdf)
        val blocks = ReadingOrder.build(extracted.pages)
        val actual = goldenText(blocks)
        val golden = goldenPath(name)
        if (updateGoldens()) {
            Files.createDirectories(golden.parent)
            Files.writeString(golden, actual)
        }
        assertTrue(Files.isRegularFile(golden), "Missing golden for $name. Re-run with UPDATE_GOLDENS=1.")
        val expected = Files.readString(golden).replace("\r\n", "\n")
        if (expected != actual) {
            throw AssertionError(lineDiff(name, expected, actual))
        }
        assertEquals(expected, actual)
    }
}

private fun updateGoldens(): Boolean {
    return System.getenv("UPDATE_GOLDENS") == "1" || System.getProperty("updateGoldens") == "1"
}

private fun resourcePath(path: String): Path {
    val url = checkNotNull(GoldenReflowTest::class.java.classLoader.getResource(path)) { "Missing $path" }
    return Path.of(url.toURI())
}

private fun goldenPath(pdfName: String): Path {
    val fileName = pdfName.substringAfterLast('/').removeSuffix(".pdf") + ".txt"
    val checkedIn = Path.of("src/test/resources/golden", fileName)
    if (Files.isRegularFile(checkedIn) || updateGoldens()) return checkedIn
    val fromClasspath = GoldenReflowTest::class.java.classLoader.getResource("golden/$fileName")
    return if (fromClasspath != null) Path.of(fromClasspath.toURI()) else checkedIn
}

internal fun lineDiff(name: String, expected: String, actual: String): String {
    val left = expected.replace("\r\n", "\n").trimEnd().lines()
    val right = actual.replace("\r\n", "\n").trimEnd().lines()
    val out = StringBuilder()
    out.append("Golden mismatch for ").append(name).append('\n')
    val limit = maxOf(left.size, right.size)
    var shown = 0
    for (index in 0 until limit) {
        val a = left.getOrNull(index)
        val b = right.getOrNull(index)
        if (a == b) continue
        out.append("@@ line ").append(index + 1).append('\n')
        if (a != null) out.append("- ").append(a).append('\n')
        if (b != null) out.append("+ ").append(b).append('\n')
        shown += 1
        if (shown >= 80) {
            out.append("... more differences omitted\n")
            break
        }
    }
    return out.toString()
}
