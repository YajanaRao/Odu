package odu.reflow

import kotlin.math.abs

internal enum class PageKind {
    Prose,
    FullImage,
    SparseDisplay,
    Rotated,
}

internal fun classifyPage(page: PageText): PageKind {
    if (fullImagePage(page)) return PageKind.FullImage
    if (mostlyRotated(page)) return PageKind.Rotated
    if (sparseDisplayPage(page)) return PageKind.SparseDisplay
    return PageKind.Prose
}

internal fun pageCard(page: PageText): ReadingBlock? {
    if (classifyPage(page) == PageKind.Prose) return null
    val text = page.runs.filter { it.text.isNotBlank() }.joinToString("") { it.text }
    return ReadingBlock(
        text = text,
        style = BlockStyle.Region,
        pageIndex = page.pageIndex,
        left = 0f,
        top = 0f,
        right = page.width,
        bottom = page.height,
        pageWidth = page.width,
        pageHeight = page.height,
    )
}

internal fun isFullPageRegion(block: ReadingBlock, page: PageText): Boolean {
    if (block.style != BlockStyle.Region) return false
    if (page.width <= 1f || page.height <= 1f) return false
    val width = block.right - block.left
    val height = block.bottom - block.top
    return width >= page.width * 0.92f && height >= page.height * 0.92f
}

internal fun isPageCard(block: ReadingBlock): Boolean {
    if (block.style != BlockStyle.Region) return false
    val pageWidth = block.pageWidth
    val pageHeight = block.pageHeight
    if (pageWidth <= 1f || pageHeight <= 1f) {
        return block.left <= 1f && block.top <= 1f && block.right - block.left >= 200f && block.bottom - block.top >= 200f
    }
    return isFullPageRegion(block, PageText(block.pageIndex, pageWidth, pageHeight, emptyList()))
}

private fun fullImagePage(page: PageText): Boolean {
    if (page.images.isEmpty() || page.width <= 1f || page.height <= 1f) return false
    val pageArea = page.width * page.height
    val imageArea = page.images.sumOf { image ->
        val width = (image.right - image.left).coerceAtLeast(0f)
        val height = (image.bottom - image.top).coerceAtLeast(0f)
        (width * height).toDouble()
    }.toFloat()
    val letters = page.runs.sumOf { run -> run.text.count { it.isLetterOrDigit() } }
    return imageArea >= pageArea * 0.72f && letters < 40
}

private fun mostlyRotated(page: PageText): Boolean {
    val runs = page.runs.filter { run -> run.text.any { it.isLetterOrDigit() } }
    if (runs.size < 12) return false
    val marked = runs.count { abs(it.rotation) >= 45f }
    if (marked * 2 >= runs.size) return true
    val glyphs = runs.filter { it.text.length == 1 }
    if (glyphs.size < 12) return false
    var vertical = 0
    var horizontal = 0
    for (index in 1 until glyphs.size) {
        val previous = glyphs[index - 1]
        val next = glyphs[index]
        val dx = abs(next.centerX - previous.centerX)
        val dy = abs(next.centerY - previous.centerY)
        val limit = maxOf(previous.fontSize, next.fontSize, 4f) * 1.8f
        if (dy > dx * 1.15f && dx <= limit) vertical += 1
        if (dx > dy * 1.15f && dy <= limit) horizontal += 1
    }
    return vertical >= 12 && vertical > horizontal * 1.4f && vertical * 2 >= glyphs.size
}

private fun sparseDisplayPage(page: PageText): Boolean {
    val runs = page.runs.filter { it.text.isNotBlank() }
    if (runs.isEmpty() || page.width <= 1f || page.height <= 1f) return false
    val lines = groupLines(runs, page.pageIndex, page.width)
    if (lines.isEmpty() || lines.size > 8) return false
    val chars = lines.sumOf { it.text.count { character -> !character.isWhitespace() } }
    if (chars == 0 || chars > 220) return false
    val top = lines.minOf { it.top }
    val bottom = lines.maxOf { it.bottom }
    val coverage = (bottom - top) / page.height
    val body = bodyFontSize(lines)
    val display = lines.count { line -> displayLine(line, body) }
    val centered = lines.count { line -> abs(line.centerX - page.width / 2f) <= page.width * 0.2f }
    val inset = lines.all { it.left >= page.width * 0.18f }
    val proseLine = lines.any { line ->
        line.text.any { it.isLowerCase() } && (line.width >= page.width * 0.48f || line.left < page.width * 0.16f)
    }
    val proseLines = lines.count { line ->
        line.fontSize <= body * 1.15f && line.text.any { it.isLowerCase() } && line.text.length >= 24
    }
    if (proseLines >= 2) return false
    if (proseLine && display < 3) return false
    if (chars <= 40 && lines.size <= 3 && inset && coverage <= 0.45f) return true
    if (chars <= 120 && lines.size <= 4 && inset && centered * 2 >= lines.size && coverage <= 0.4f && display < 3) {
        return true
    }
    return display >= 3 && display * 2 >= lines.size && coverage <= 0.72f
}

private fun displayLine(line: Line, body: Float): Boolean {
    if (line.fontSize >= body * 1.25f) return true
    val letters = line.text.count { it.isLetter() }
    return letters >= 6 && line.text.length >= 8 && line.text == line.text.uppercase()
}
