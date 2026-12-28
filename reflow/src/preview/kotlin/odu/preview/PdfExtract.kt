package odu.preview

import java.nio.file.Path
import kotlin.math.abs
import kotlin.math.max
import org.apache.pdfbox.Loader
import org.apache.pdfbox.cos.COSDictionary
import org.apache.pdfbox.cos.COSName
import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.PDPage
import org.apache.pdfbox.pdmodel.interactive.action.PDActionGoTo
import org.apache.pdfbox.pdmodel.interactive.action.PDActionURI
import org.apache.pdfbox.pdmodel.interactive.annotation.PDAnnotationLink
import org.apache.pdfbox.pdmodel.interactive.documentnavigation.destination.PDPageDestination
import org.apache.pdfbox.text.PDFTextStripper
import org.apache.pdfbox.text.TextPosition
import odu.reflow.PageLink
import odu.reflow.PageText
import odu.reflow.TextRun

data class ExtractedPdf(
    val title: String?,
    val pages: List<PageText>,
    val glyphs: List<GlyphStyle> = emptyList(),
)

data class GlyphStyle(
    val pageIndex: Int,
    val text: String,
    val fontSize: Float,
    val weight: Float,
    val italic: Boolean,
)

object PdfExtract {
    fun extract(file: Path, pages: List<Int>? = null): ExtractedPdf {
        Loader.loadPDF(file.toFile()).use { document ->
            val title = document.documentInformation?.title?.takeIf { it.isNotBlank() }
            val selected = pages ?: (0 until document.numberOfPages).toList()
            val extracted = selected.map { index -> readPage(document, index) }
            return ExtractedPdf(
                title = title,
                pages = extracted.map { it.page },
                glyphs = extracted.flatMap { it.glyphs },
            )
        }
    }
}

private data class PageRead(val page: PageText, val glyphs: List<GlyphStyle>)

private fun readPage(document: PDDocument, pageIndex: Int): PageRead {
    val page = document.getPage(pageIndex)
    val geometry = pageGeometry(page)
    val graphics = readGraphics(page, geometry, pageIndex)
    val glyphs = GlyphStripper(pageIndex, geometry).read(document, pageIndex)
    val runs = assignMcids(glyphs.runs, graphics.marks)
    val links = readLinks(document, page, geometry)
    val structure = structureForPage(document, page)
    return PageRead(
        page = PageText(
            pageIndex = pageIndex,
            width = geometry.width,
            height = geometry.height,
            runs = runs,
            images = graphics.images,
            links = links,
            structure = structure,
            frames = graphics.frames,
        ),
        glyphs = glyphs.styles,
    )
}

private data class GlyphRead(val runs: List<TextRun>, val styles: List<GlyphStyle>)

private class GlyphStripper(
    private val pageIndex: Int,
    private val geometry: PageGeometry,
) : PDFTextStripper() {
    private val runs = mutableListOf<TextRun>()
    private val styles = mutableListOf<GlyphStyle>()
    private var spaceBefore = false
    private var previous: TextRun? = null
    private val mcidStack = ArrayDeque<Int>()
    private val artifactStack = ArrayDeque<Boolean>()

    fun read(document: PDDocument, pageIndex: Int): GlyphRead {
        sortByPosition = false
        startPage = pageIndex + 1
        endPage = pageIndex + 1
        getText(document)
        return GlyphRead(runs, styles)
    }

    override fun beginMarkedContentSequence(tag: COSName?, properties: COSDictionary?) {
        val artifact = isArtifactTag(tag) || artifactStack.lastOrNull() == true
        artifactStack.addLast(artifact)
        val marked = mcidOf(properties)
        mcidStack.addLast(marked ?: if (artifact) -1 else mcidStack.lastOrNull() ?: -1)
        super.beginMarkedContentSequence(tag, properties)
    }

    override fun endMarkedContentSequence() {
        if (mcidStack.isNotEmpty()) mcidStack.removeLast()
        if (artifactStack.isNotEmpty()) artifactStack.removeLast()
        super.endMarkedContentSequence()
    }

    override fun processTextPosition(text: TextPosition) {
        val unicode = text.unicode.orEmpty()
        if (unicode.isEmpty()) return
        for (character in unicode) {
            take(character, text)
        }
    }

    private fun take(character: Char, text: TextPosition) {
        if (character == '\u0000' || character == '\uFFFE' || character == '\uFEFF') return
        if (character.isWhitespace() || character == '\u00A0') {
            spaceBefore = true
            return
        }
        if (character.isISOControl()) return
        val placed = glyphBox(text)
        if (placed.right - placed.left <= 0.05f || placed.bottom - placed.top <= 0.05f) return
        val size = fontSize(text.fontSizeInPt, placed.bottom - placed.top)
        val rotation = glyphRotation(previous, placed, size, text.rotation.toFloat())
        val run = TextRun(
            text = character.toString(),
            left = placed.left,
            top = placed.top,
            right = placed.right,
            bottom = placed.bottom,
            fontSize = size,
            mcid = mcidStack.lastOrNull() ?: -1,
            spaceBefore = spaceBefore,
            rotation = rotation,
            artifact = artifactStack.lastOrNull() == true,
        )
        runs += run
        previous = run
        spaceBefore = false
        val descriptor = text.font.fontDescriptor
        styles += GlyphStyle(
            pageIndex = pageIndex,
            text = character.toString(),
            fontSize = size,
            weight = descriptor?.fontWeight ?: 0f,
            italic = (descriptor?.italicAngle ?: 0f) != 0f || text.font.name.orEmpty().contains("Italic", ignoreCase = true),
        )
    }

    private fun glyphBox(text: TextPosition): Box {
        val left = text.xDirAdj
        val right = left + text.widthDirAdj
        val height = max(text.heightDir, text.fontSizeInPt * 0.6f).coerceAtLeast(0.5f)
        val baselineFromTop = text.yDirAdj
        val descent = height * 0.22f
        val pdfLeft = left + geometry.originX
        val pdfRight = right + geometry.originX
        val pdfTop = geometry.originTop - (baselineFromTop - height)
        val pdfBottom = geometry.originTop - (baselineFromTop + descent)
        return topLeft(pdfLeft, pdfBottom, pdfRight, pdfTop, geometry)
    }
}

private fun fontSize(measured: Float, boxHeight: Float): Float {
    val visual = boxHeight.coerceAtLeast(0.5f) * 1.05f
    return when {
        measured < 1f -> visual
        measured > visual * 3.5f || measured < visual * 0.35f -> visual
        else -> measured
    }
}

private fun glyphRotation(previous: TextRun?, placed: Box, fontSize: Float, declared: Float): Float {
    if (declared >= 45f) return declared
    if (previous != null) {
        val dx = abs(((placed.left + placed.right) / 2f) - previous.centerX)
        val dy = abs(((placed.top + placed.bottom) / 2f) - previous.centerY)
        if (dy > dx * 1.2f && dx <= fontSize * 1.6f) return 90f
    }
    return 0f
}

private fun assignMcids(runs: List<TextRun>, marks: List<MarkedBox>): List<TextRun> {
    if (marks.isEmpty()) return runs
    return runs.map { run ->
        if (run.mcid >= 0) run else run.copy(mcid = mcidFor(run, marks))
    }
}

private fun mcidFor(run: TextRun, marks: List<MarkedBox>): Int {
    val centerX = run.centerX
    val centerY = run.centerY
    return marks
        .filter { mark -> centerX in mark.left..mark.right && centerY in mark.top..mark.bottom }
        .minByOrNull { (it.right - it.left) * (it.bottom - it.top) }
        ?.mcid
        ?: -1
}

private fun readLinks(document: PDDocument, page: PDPage, geometry: PageGeometry): List<PageLink> {
    return page.annotations.mapNotNull { annotation ->
        val link = annotation as? PDAnnotationLink ?: return@mapNotNull null
        val rect = link.rectangle ?: return@mapNotNull null
        val placed = topLeft(rect.lowerLeftX, rect.lowerLeftY, rect.upperRightX, rect.upperRightY, geometry)
        val uri = (link.action as? PDActionURI)?.uri?.takeIf { it.isNotBlank() }
        val target = destinationPage(document, link)
        if (uri == null && target == null) return@mapNotNull null
        PageLink(placed.left, placed.top, placed.right, placed.bottom, uri, target)
    }
}

private fun destinationPage(document: PDDocument, link: PDAnnotationLink): Int? {
    val destination = link.destination ?: (link.action as? PDActionGoTo)?.destination ?: return null
    val pageDestination = destination as? PDPageDestination ?: return null
    val page = pageDestination.page
    val index = if (page != null) document.pages.indexOf(page) else pageDestination.pageNumber
    return index.takeIf { it >= 0 }
}
