package com.yajana.odu.pdf

import android.graphics.Bitmap
import java.io.File
import odu.reflow.PageImage
import odu.reflow.StructureNode

internal object PdfNative {
    init {
        System.loadLibrary("pdfium")
        System.loadLibrary("pdfium_ext")
    }

    @JvmStatic external fun open(path: String): Long

    @JvmStatic external fun close(document: Long)

    @JvmStatic external fun pageCount(document: Long): Int

    @JvmStatic external fun structureLines(document: Long, page: Int): ArrayList<String>?

    @JvmStatic external fun objects(document: Long, page: Int): FloatArray?

    @JvmStatic external fun imagePixels(document: Long, page: Int, objectIndex: Int): IntArray?
}

internal data class NativePage(
    val structure: StructureNode?,
    val marks: List<MarkedBox>,
    val images: List<NativeImage>,
    val frames: List<MarkedBox>,
    val artifacts: List<MarkedBox> = emptyList(),
)

internal data class MarkedBox(
    val mcid: Int,
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
)

internal data class NativeImage(
    val image: PageImage,
    val bitmap: Bitmap,
)

internal object PdfFacts {
    fun read(file: File): List<NativePage> {
        val document = PdfNative.open(file.absolutePath)
        if (document == 0L) return emptyList()
        return try {
            val count = PdfNative.pageCount(document)
            List(count) { index -> readPage(document, index) }
        } finally {
            PdfNative.close(document)
        }
    }

    private fun readPage(document: Long, index: Int): NativePage {
        val structure = parseStructure(PdfNative.structureLines(document, index).orEmpty())
        val values = PdfNative.objects(document, index) ?: FloatArray(0)
        val marks = mutableListOf<MarkedBox>()
        val images = mutableListOf<NativeImage>()
        val frames = mutableListOf<MarkedBox>()
        val artifacts = mutableListOf<MarkedBox>()
        var cursor = 0
        var imageOrdinal = 0
        while (cursor + 7 < values.size) {
            val type = values[cursor].toInt()
            val mcid = values[cursor + 1].toInt()
            val left = values[cursor + 2]
            val bottom = values[cursor + 3]
            val right = values[cursor + 4]
            val top = values[cursor + 5]
            val objectIndex = values[cursor + 6].toInt()
            val artifact = values[cursor + 7] >= 0.5f
            if (type == 1) {
                marks += MarkedBox(mcid, left, top, right, bottom)
                if (artifact) artifacts += MarkedBox(mcid, left, top, right, bottom)
            } else if (type == 2) {
                frames += MarkedBox(mcid, left, top, right, bottom)
            } else if (type == 3 && objectIndex >= 0) {
                val pixels = PdfNative.imagePixels(document, index, objectIndex)
                val bitmap = pixels?.let(::bitmapFrom)
                if (bitmap != null) {
                    val key = "p$index-i$imageOrdinal"
                    images += NativeImage(PageImage(key, left, top, right, bottom), bitmap)
                    imageOrdinal += 1
                }
            }
            cursor += 8
        }
        return NativePage(structure, marks, images, frames, artifacts)
    }

    private fun bitmapFrom(pixels: IntArray): Bitmap? {
        if (pixels.size < 2) return null
        val width = pixels[0]
        val height = pixels[1]
        if (width <= 0 || height <= 0 || pixels.size < width * height + 2) return null
        val colors = pixels.copyOfRange(2, 2 + width * height)
        return Bitmap.createBitmap(colors, width, height, Bitmap.Config.ARGB_8888)
    }

    private fun parseStructure(lines: List<String>): StructureNode? {
        if (lines.isEmpty()) return null
        data class Raw(val id: Int, val parent: Int, val type: String, val mcids: List<Int>, val alt: String?)
        val rows = lines.mapNotNull { line ->
            val fields = line.split('\u001f')
            if (fields.size < 4) return@mapNotNull null
            Raw(
                id = fields[0].toIntOrNull() ?: return@mapNotNull null,
                parent = fields[1].toIntOrNull() ?: -1,
                type = fields[2].ifBlank { "Span" },
                mcids = fields[3].split(',').mapNotNull { it.toIntOrNull() },
                alt = fields.getOrNull(4)?.ifBlank { null },
            )
        }
        fun node(row: Raw): StructureNode {
            return StructureNode(
                type = row.type,
                alt = row.alt,
                mcids = row.mcids,
                children = rows.filter { it.parent == row.id }.map(::node),
            )
        }
        val roots = rows.filter { it.parent < 0 }.map(::node)
        return when (roots.size) {
            0 -> null
            1 -> roots.single()
            else -> StructureNode("Document", children = roots)
        }
    }
}
