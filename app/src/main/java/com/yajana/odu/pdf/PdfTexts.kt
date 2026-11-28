package com.yajana.odu.pdf

import android.content.Context
import android.os.ParcelFileDescriptor
import io.legere.pdfiumandroid.PdfiumCore
import java.io.File
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import odu.reflow.PageText
import odu.reflow.TextRun

data class ExtractedPdf(
    val title: String?,
    val pages: List<PageText>,
)

object PdfTexts {
    fun extract(context: Context, file: File, onPage: (Int, Int) -> Unit): ExtractedPdf {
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
        var word: Word? = null

        fun flush() {
            val current = word ?: return
            if (current.text.isNotBlank()) runs.add(current.toRun())
            word = null
        }

        for (index in 0 until limit) {
            val character = raw[index]
            if (character == '\u0000' || character.isISOControl() || character.isWhitespace()) {
                flush()
                continue
            }
            val box = textPage.textPageGetCharBox(index) ?: continue
            val left = min(box.left, box.right) - originX
            val right = max(box.left, box.right) - originX
            val pdfTop = max(box.top, box.bottom)
            val pdfBottom = min(box.top, box.bottom)
            val top = originTop - pdfTop
            val bottom = originTop - pdfBottom
            if (right - left <= 0.05f || bottom - top <= 0.05f) continue
            val current = word
            val fontSize = if (current == null) fontSize(textPage, index, bottom - top) else current.fontSize
            if (current != null) {
                val gap = left - current.right
                val vertical = abs(((top + bottom) / 2f) - current.centerY)
                val sizeShift = abs(fontSize - current.fontSize)
                if (gap > fontSize * 0.34f || vertical > fontSize * 0.65f || sizeShift > 0.8f) {
                    flush()
                }
            }
            val target = word ?: Word(fontSize(textPage, index, bottom - top)).also { word = it }
            target.add(character, left, top, right, bottom)
        }
        flush()
        return PageText(pageIndex, pageWidth, pageHeight, runs)
    }

    private fun fontSize(textPage: io.legere.pdfiumandroid.PdfTextPage, index: Int, boxHeight: Float): Float {
        val measured = textPage.getFontSize(index)
        return if (measured > 0.5) measured.toFloat() else boxHeight * 1.2f
    }

    private class Word(val fontSize: Float) {
        val text = StringBuilder()
        var left = 0f
        var right = 0f
        var top = 0f
        var bottom = 0f

        val centerY: Float get() = (top + bottom) / 2f

        fun add(character: Char, charLeft: Float, charTop: Float, charRight: Float, charBottom: Float) {
            if (text.isEmpty()) {
                left = charLeft
                right = charRight
                top = charTop
                bottom = charBottom
            } else {
                left = min(left, charLeft)
                right = max(right, charRight)
                top = min(top, charTop)
                bottom = max(bottom, charBottom)
            }
            text.append(character)
        }

        fun toRun(): TextRun = TextRun(text.toString(), left, top, right, bottom, fontSize)
    }
}
