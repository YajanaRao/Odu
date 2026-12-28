package odu.preview

import java.awt.image.BufferedImage
import java.nio.file.Files
import java.nio.file.Path
import javax.imageio.ImageIO
import kotlin.math.max
import kotlin.math.roundToInt
import org.apache.pdfbox.Loader
import org.apache.pdfbox.rendering.ImageType
import org.apache.pdfbox.rendering.PDFRenderer
import odu.reflow.BlockStyle
import odu.reflow.ReadingBlock
import odu.reflow.ReadingOrder

fun main(args: Array<String>) {
    System.setProperty("java.awt.headless", "true")
    quietPdfBox()
    val options = parseArgs(args)
    val started = System.nanoTime()
    val pdf = resolvePdf(options.pdf)
    try {
        val output = Path.of(options.out).toAbsolutePath().normalize()
        Files.createDirectories(output)
        Loader.loadPDF(pdf.file.toFile()).use { document ->
            val pages = parsePageSelection(options.pages, document.numberOfPages)
            val extracted = PdfExtract.extract(pdf.file, pages)
            val blocks = ReadingOrder.build(extracted.pages)
            val renderer = PDFRenderer(document)
            val pageFiles = mutableListOf<Pair<Int, String>>()
            val rendered = mutableMapOf<Int, BufferedImage>()
            for (pageIndex in pages) {
                val image = renderer.renderImage(pageIndex, previewScale(extracted, pageIndex), ImageType.RGB)
                val name = "page-${pageIndex + 1}.png"
                ImageIO.write(image, "png", output.resolve(name).toFile())
                pageFiles += pageIndex to name
                rendered[pageIndex] = image
            }
            val regionFiles = mutableMapOf<Int, String>()
            val imageFiles = mutableMapOf<String, String>()
            blocks.forEachIndexed { index, block ->
                val pageImage = rendered[block.pageIndex] ?: return@forEachIndexed
                val page = extracted.pages.first { it.pageIndex == block.pageIndex }
                if (block.style == BlockStyle.Region) {
                    val name = "region-$index.png"
                    writeCrop(pageImage, page.width, page.height, block, output.resolve(name))
                    regionFiles[index] = name
                }
                val imageKey = block.imageKey
                if (block.style == BlockStyle.Image && imageKey != null) {
                    val name = "$imageKey.png"
                    writeCrop(pageImage, page.width, page.height, block, output.resolve(name))
                    imageFiles[imageKey] = name
                }
            }
            val title = extracted.title ?: pdf.file.fileName.toString()
            writePreviewHtml(output, title, blocks, pageFiles, regionFiles, imageFiles)
            Files.writeString(output.resolve("blocks.txt"), dumpBlocks(blocks))
            val elapsedMs = (System.nanoTime() - started) / 1_000_000
            println("Wrote ${output.resolve("index.html")}")
            println("Wrote ${output.resolve("blocks.txt")}")
            println("Pages ${pages.joinToString(",") { (it + 1).toString() }} · ${blocks.size} blocks · ${elapsedMs} ms")
        }
    } finally {
        if (pdf.temporary) Files.deleteIfExists(pdf.file)
    }
}

private data class Options(val pdf: String, val pages: String?, val out: String)

private fun parseArgs(args: Array<String>): Options {
    var pdf: String? = null
    var pages: String? = null
    var out = "build/reflow-preview"
    var index = 0
    while (index < args.size) {
        when (val arg = args[index]) {
            "--pdf" -> pdf = args.getOrNull(++index)
            "--pages" -> pages = args.getOrNull(++index)
            "--out" -> out = args.getOrNull(++index) ?: out
            else -> if (pdf == null) pdf = arg else error("Unexpected argument: $arg")
        }
        index += 1
    }
    return Options(pdf ?: error("Pass a PDF path or URL with --pdf"), pages, out)
}

private fun previewScale(extracted: ExtractedPdf, pageIndex: Int): Float {
    val page = extracted.pages.first { it.pageIndex == pageIndex }
    return max(390f / page.width.coerceAtLeast(1f), 0.5f)
}

private fun writeCrop(
    pageImage: BufferedImage,
    pageWidth: Float,
    pageHeight: Float,
    block: ReadingBlock,
    destination: Path,
) {
    val scaleX = pageImage.width / pageWidth.coerceAtLeast(1f)
    val scaleY = pageImage.height / pageHeight.coerceAtLeast(1f)
    val left = (block.left * scaleX).roundToInt().coerceIn(0, pageImage.width - 1)
    val top = (block.top * scaleY).roundToInt().coerceIn(0, pageImage.height - 1)
    val right = (block.right * scaleX).roundToInt().coerceIn(left + 1, pageImage.width)
    val bottom = (block.bottom * scaleY).roundToInt().coerceIn(top + 1, pageImage.height)
    val crop = pageImage.getSubimage(left, top, right - left, bottom - top)
    ImageIO.write(crop, "png", destination.toFile())
}

private fun quietPdfBox() {
    java.util.logging.Logger.getLogger("org.apache.pdfbox").level = java.util.logging.Level.WARNING
    java.util.logging.Logger.getLogger("org.apache.fontbox").level = java.util.logging.Level.WARNING
    java.util.logging.Logger.getLogger("org.apache.pdfbox.pdmodel.font").level = java.util.logging.Level.SEVERE
}
