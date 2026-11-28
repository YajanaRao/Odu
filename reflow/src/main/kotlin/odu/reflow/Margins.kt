package odu.reflow

internal const val MARGIN_FRACTION = 0.07f

private enum class Zone { Header, Footer }

private data class MarginKey(val zone: Zone, val normalized: String)

private val pageNumber = Regex(
    """^(?:page\s+)?(?:\d+|[ivxlcdm]+)(?:\s*/\s*(?:\d+|[ivxlcdm]+))?$""",
    RegexOption.IGNORE_CASE,
)

internal fun dropMarginLines(pages: List<Pair<PageText, List<Line>>>): List<Pair<PageText, List<Line>>> {
    val repeated = repeatedKeys(pages)
    return pages.map { (page, lines) ->
        page to lines.filterNot { line -> shouldDrop(line, page.height, repeated) }
    }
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

private fun shouldDrop(line: Line, pageHeight: Float, repeated: Set<MarginKey>): Boolean {
    val zone = zoneOf(line, pageHeight) ?: return false
    if (MarginKey(zone, normalize(line.text)) in repeated) return true
    return isPageNumber(line.text)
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
    return text
        .lowercase()
        .replace(Regex("\\s+"), " ")
        .replace(Regex("\\d+"), "#")
        .trim()
}

internal fun isPageNumber(text: String): Boolean {
    val cleaned = text.trim().trim('-', '–', '—', '.', '·', '|', '(', ')').trim()
    if (cleaned.length > 16) return false
    return pageNumber.matches(cleaned)
}
