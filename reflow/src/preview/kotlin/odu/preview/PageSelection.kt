package odu.preview

fun parsePageSelection(spec: String?, pageCount: Int): List<Int> {
    if (pageCount <= 0) return emptyList()
    if (spec.isNullOrBlank()) return (0 until pageCount).toList()
    val selected = linkedSetOf<Int>()
    for (part in spec.split(',')) {
        val token = part.trim()
        if (token.isEmpty()) continue
        val bounds = token.split('-', limit = 2)
        val start = bounds[0].trim().toIntOrNull()
            ?: error("Invalid page selection '$spec'")
        val end = if (bounds.size == 1) start else bounds[1].trim().toIntOrNull()
            ?: error("Invalid page selection '$spec'")
        if (start < 1 || end < 1) error("Page numbers start at 1: '$spec'")
        val from = minOf(start, end)
        val to = maxOf(start, end)
        for (page in from..to) {
            if (page <= pageCount) selected += page - 1
        }
    }
    if (selected.isEmpty()) error("No pages in '$spec' fall inside 1..$pageCount")
    return selected.sorted()
}
