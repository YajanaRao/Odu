package com.yajana.odu.pdf

import android.content.Context
import android.os.ParcelFileDescriptor
import io.legere.pdfiumandroid.PdfiumCore
import java.io.File
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import odu.reflow.PageFrame
import odu.reflow.PageLink
import odu.reflow.PageText
import odu.reflow.TextRun

data class ExtractedPdf(
    val title: String?,
    val pages: List<PageText>,
    val images: List<Pair<String, android.graphics.Bitmap>> = emptyList(),
)

object PdfTexts {
    fun extract(context: Context, file: File, onPage: (Int, Int) -> Unit): ExtractedPdf {
        val extracted = readText(context, file, onPage)
        val facts = runCatching { PdfFacts.read(file) }.getOrDefault(emptyList())
        val images = mutableListOf<Pair<String, android.graphics.Bitmap>>()
        val pages = extracted.pages.map { page ->
            val native = facts.getOrNull(page.pageIndex)
            if (native == null) {
                page
            } else {
                val convertedImages = native.images.map { item ->
                    val box = topLeft(item.image.left, item.image.bottom, item.image.right, item.image.top, page)
                    images += item.image.key to item.bitmap
                    item.image.copy(left = box.left, top = box.top, right = box.right, bottom = box.bottom)
                }
                val marks = native.marks.map { mark ->
                    val box = topLeft(mark.left, mark.bottom, mark.right, mark.top, page)
                    mark.copy(left = box.left, top = box.top, right = box.right, bottom = box.bottom)
                }
                val artifacts = native.artifacts.map { mark ->
                    val box = topLeft(mark.left, mark.bottom, mark.right, mark.top, page)
                    mark.copy(left = box.left, top = box.top, right = box.right, bottom = box.bottom)
                }
                val frames = native.frames.map { frame ->
                    val box = topLeft(frame.left, frame.bottom, frame.right, frame.top, page)
                    PageFrame(box.left, box.top, box.right, box.bottom)
                }
                page.copy(
                    runs = page.runs.map { run ->
                        run.copy(
                            mcid = mcidFor(run, marks),
                            artifact = artifactFor(run, artifacts),
                        )
                    },
                    images = convertedImages,
                    structure = native.structure,
                    frames = frames,
                )
            }
        }
        return extracted.copy(pages = pages, images = images)
    }

    private fun readText(context: Context, file: File, onPage: (Int, Int) -> Unit): ExtractedPdf {
        val descriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
        try {
            PdfiumCore(context).newDocument(descriptor).use { document ->
                val title = document.getDocumentMeta().title?.takeIf { it.isNotBlank() }
                val pageCount = document.getPageCount()
                val pages = buildList {
                    for (index in 0 until pageCount) {
                        onPage(index, pageCount)
                        val pageText = document.openPage(index)?.use { page ->
                            page.openTextPage().use { textPage -> readPage(textPage, page, index) }
                        }
                        if (pageText != null) add(pageText)
                    }
                }
                return ExtractedPdf(title, pages)
            }
        } finally {
            runCatching { descriptor.close() }
        }
    }

    private fun readPage(
        textPage: io.legere.pdfiumandroid.PdfTextPage,
        page: io.legere.pdfiumandroid.PdfPage,
        pageIndex: Int,
    ): PageText {
        val media = page.getPageMediaBox()
        val minX = min(media.left, media.right)
        val maxX = max(media.left, media.right)
        val minY = min(media.top, media.bottom)
        val maxY = max(media.top, media.bottom)
        val mediaWidth = maxX - minX
        val mediaHeight = maxY - minY
        val pageWidth = if (mediaWidth > 1f) mediaWidth else page.getPageWidthPoint().toFloat()
        val pageHeight = if (mediaHeight > 1f) mediaHeight else page.getPageHeightPoint().toFloat()
        val originX = if (mediaWidth > 1f) minX else 0f
        val originTop = if (mediaHeight > 1f) maxY else pageHeight

        val count = textPage.textPageCountChars()
        val raw = if (count > 0) textPage.textPageGetText(0, count).orEmpty() else ""
        val limit = min(count, raw.length)
        val runs = mutableListOf<TextRun>()
        val geometry = PageGeometry(originX, originTop, pageWidth, pageHeight)
        var spaceBefore = false
        var previous: TextRun? = null
        for (index in 0 until limit) {
            val character = raw[index]
            if (character == '\u0000' || character == '\uFFFE' || character == '\uFEFF') continue
            if (character.isWhitespace() || character == '\u00A0') {
                spaceBefore = true
                continue
            }
            if (character.isISOControl()) continue
            val box = textPage.textPageGetCharBox(index) ?: continue
            val placed = topLeft(box.left, min(box.top, box.bottom), box.right, max(box.top, box.bottom), geometry)
            if (placed.right - placed.left <= 0.05f || placed.bottom - placed.top <= 0.05f) continue
            val size = fontSize(textPage, index, placed.bottom - placed.top)
            val prior = previous
            val rotation = glyphRotation(prior, placed, size)
            val run = TextRun(
                text = character.toString(),
                left = placed.left,
                top = placed.top,
                right = placed.right,
                bottom = placed.bottom,
                fontSize = size,
                spaceBefore = spaceBefore,
                rotation = rotation,
            )
            runs += run
            previous = run
            spaceBefore = false
        }
        val links = page.getPageLinks().mapNotNull { link ->
            val rect = link.bounds ?: return@mapNotNull null
            val placed = topLeft(rect.left, min(rect.top, rect.bottom), rect.right, max(rect.top, rect.bottom), geometry)
            PageLink(
                left = placed.left,
                top = placed.top,
                right = placed.right,
                bottom = placed.bottom,
                uri = link.uri?.takeIf { it.isNotBlank() },
                targetPage = link.destPageIdx?.takeIf { it >= 0 },
            )
        }
        return PageText(pageIndex, pageWidth, pageHeight, runs, links = links)
    }

    private fun glyphRotation(previous: TextRun?, placed: Box, fontSize: Float): Float {
        if (previous != null) {
            val dx = abs(((placed.left + placed.right) / 2f) - previous.centerX)
            val dy = abs(((placed.top + placed.bottom) / 2f) - previous.centerY)
            if (dy > dx * 1.2f && dx <= fontSize * 1.6f) return 90f
        }
        return 0f
    }

    private fun fontSize(textPage: io.legere.pdfiumandroid.PdfTextPage, index: Int, boxHeight: Float): Float {
        val visual = boxHeight.coerceAtLeast(0.5f) * 1.05f
        val measured = textPage.getFontSize(index).toFloat()
        return when {
            measured < 1f -> visual
            measured > visual * 3.5f || measured < visual * 0.35f -> visual
            else -> measured
        }
    }

    private fun mcidFor(run: TextRun, marks: List<MarkedBox>): Int {
        val centerX = run.centerX
        val centerY = run.centerY
        return marks
            .filter { mark ->
                centerX in mark.left..mark.right && centerY in mark.top..mark.bottom
            }
            .minByOrNull { (it.right - it.left) * (it.bottom - it.top) }
            ?.mcid
            ?: -1
    }

    private fun artifactFor(run: TextRun, artifacts: List<MarkedBox>): Boolean {
        val centerX = run.centerX
        val centerY = run.centerY
        return artifacts.any { mark ->
            centerX in mark.left..mark.right && centerY in mark.top..mark.bottom
        }
    }

    private fun topLeft(left: Float, bottom: Float, right: Float, top: Float, page: PageText): Box {
        return topLeft(left, bottom, right, top, PageGeometry(0f, page.height, page.width, page.height))
    }

    private fun topLeft(left: Float, bottom: Float, right: Float, top: Float, geometry: PageGeometry): Box {
        val minX = min(left, right) - geometry.originX
        val maxX = max(left, right) - geometry.originX
        val minY = min(top, bottom)
        val maxY = max(top, bottom)
        return Box(minX, geometry.originTop - maxY, maxX, geometry.originTop - minY)
    }

    private data class PageGeometry(val originX: Float, val originTop: Float, val width: Float, val height: Float)

    private data class Box(val left: Float, val top: Float, val right: Float, val bottom: Float)
}
