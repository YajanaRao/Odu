package odu.reflow

internal const val MARGIN_FRACTION = 0.07f

private enum class Zone { Header, Footer }

private data class MarginKey(val zone: Zone, val normalized: String)

private val DIGITS = Regex("\\d+")
private val PAGE_NUMBER = Regex("\\d{1,4}")
private val ROMAN_NUMERAL = Regex("^m{0,4}(cm|cd|d?c{0,3})(xc|xl|l?x{0,3})(ix|iv|v?i{0,3})$")
private const val PAGE_NUMBER_TRIM = "-–—.·[](){}|"

internal fun dropMarginLines(pages: List<Pair<PageText, List<Line>>>): List<Pair<PageText, List<Line>>> {
    val repeated = repeatedKeys(pages)
    val numberBands = pageNumberBands(pages)
    return pages.map { (page, lines) ->
        page to lines.filterNot { line -> droppedMarginLine(line, page.height, repeated, numberBands) }
    }
}

internal fun droppedMarginRuns(pages: List<PageText>): Map<Int, Set<TextRun>> {
    val original = pages.map { page -> page to readingLines(page) }
    val kept = dropMarginLines(original).associate { (page, lines) ->
        page.pageIndex to lines.flatMap { it.runs }.toSet()
    }
    return original.associate { (page, lines) ->
        val keptRuns = kept[page.pageIndex].orEmpty()
        page.pageIndex to lines.flatMap { it.runs }.filter { it !in keptRuns }.toSet()
    }
}

internal fun removedFlowCharacters(pages: List<PageText>): Map<Char, Int> {
    val prose = pages.filter { classifyPage(it) == PageKind.Prose }
    val dropped = droppedMarginRuns(prose)
    val bag = mutableMapOf<Char, Int>()
    for (page in prose) {
        val removed = dropped[page.pageIndex].orEmpty().toMutableSet()
        if (reliableTaggedPage(page, removed) != null) removed += artifactRuns(page)
        removed.forEach { run -> addNonSpace(bag, run.text) }
    }
    return bag
}

private fun droppedMarginLine(
    line: Line,
    pageHeight: Float,
    repeated: Set<MarginKey>,
    numberBands: Set<Zone>,
): Boolean {
    val zone = zoneOf(line, pageHeight) ?: return false
    if (MarginKey(zone, normalize(line.text)) in repeated) return true
    return zone in numberBands && isLonePageNumber(line.text)
}

private fun repeatedKeys(pages: List<Pair<PageText, List<Line>>>): Set<MarginKey> {
    val pagesByKey = mutableMapOf<MarginKey, MutableSet<Int>>()
    for ((page, lines) in pages) {
        for (line in lines) {
            val zone = zoneOf(line, page.height) ?: continue
            val key = MarginKey(zone, normalize(line.text))
            if (key.normalized.isEmpty()) continue
            pagesByKey.getOrPut(key) { mutableSetOf() }.add(page.pageIndex)
        }
    }
    return pagesByKey.filterValues { it.size >= 2 }.keys
}

private fun pageNumberBands(pages: List<Pair<PageText, List<Line>>>): Set<Zone> {
    val pagesByZone = mutableMapOf<Zone, MutableSet<Int>>()
    for ((page, lines) in pages) {
        for (line in lines) {
            val zone = zoneOf(line, page.height) ?: continue
            if (!isLonePageNumber(line.text)) continue
            pagesByZone.getOrPut(zone) { mutableSetOf() }.add(page.pageIndex)
        }
    }
    return pagesByZone.filterValues { it.size >= 2 }.keys
}

private fun zoneOf(line: Line, pageHeight: Float): Zone? {
    if (pageHeight <= 0f) return null
    val headerCutoff = pageHeight * MARGIN_FRACTION
    val footerCutoff = pageHeight * (1f - MARGIN_FRACTION)
    if (line.bottom <= headerCutoff) return Zone.Header
    if (line.top >= footerCutoff) return Zone.Footer
    return null
}

internal fun normalize(text: String): String {
    return text.lowercase().replace(DIGITS, "#").replace(Regex("\\s+"), " ").trim()
}

internal fun isLonePageNumber(text: String): Boolean {
    val core = text.trim().trim { it in PAGE_NUMBER_TRIM }.trim()
    if (core.matches(PAGE_NUMBER)) return true
    return isRomanNumeral(core)
}

internal fun isRomanNumeral(text: String): Boolean {
    val value = text.lowercase()
    if (value.isEmpty() || value.length > 15) return false
    return ROMAN_NUMERAL.matches(value)
}

internal fun addNonSpace(bag: MutableMap<Char, Int>, text: String) {
    for (character in text) {
        if (!character.isWhitespace()) bag[character] = (bag[character] ?: 0) + 1
    }
}
