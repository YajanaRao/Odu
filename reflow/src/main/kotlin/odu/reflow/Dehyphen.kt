package odu.reflow

internal object Dehyphen {
    fun counts(lines: List<Line>): Map<String, Int> {
        val counts = mutableMapOf<String, Int>()
        for (line in lines) {
            for (word in line.text.split(Regex("\\s+"))) {
                val token = word.trim { !it.isLetterOrDigit() && it != '-' }.lowercase()
                if (token.isEmpty()) continue
                counts[token] = (counts[token] ?: 0) + 1
                val stem = token.trimEnd('-', '\u00AD')
                if (stem.isNotEmpty() && stem != token) {
                    counts[stem] = (counts[stem] ?: 0) + 1
                }
            }
        }
        return counts
    }

    fun dropBreakHyphen(accumulated: CharSequence, next: String, words: Map<String, Int>): Boolean {
        val following = next.trim()
        val first = following.firstOrNull() ?: return false
        if (!first.isLowerCase()) return false
        val broken = lastToken(accumulated).trimEnd('-', '\u00AD')
        val rest = following.takeWhile { it.isLetter() }
        if (broken.isEmpty() || rest.isEmpty()) return true
        val soft = accumulated.trimEnd().endsWith('\u00AD')
        if (!soft && keepCompound(broken, rest, words)) return false
        val joinedCount = words[(broken + rest).lowercase()] ?: 0
        val hyphenCount = hyphenatedCount(broken, rest, words)
        if (!soft && hyphenCount > joinedCount && hyphenCount > 0) return false
        return true
    }

    fun keepBreakHyphen(accumulated: CharSequence, next: String, words: Map<String, Int>): Boolean {
        val following = next.trim()
        val first = following.firstOrNull() ?: return false
        if (!first.isLowerCase()) return false
        if (accumulated.trimEnd().endsWith('\u00AD')) return false
        val broken = lastToken(accumulated).trimEnd('-', '\u00AD')
        val rest = following.takeWhile { it.isLetter() }
        if (broken.isEmpty() || rest.isEmpty()) return false
        return keepCompound(broken, rest, words)
    }

    private fun keepCompound(broken: String, rest: String, words: Map<String, Int>): Boolean {
        val hyphenCount = hyphenatedCount(broken, rest, words)
        val joinedCount = words[(broken + rest).lowercase()] ?: 0
        if (hyphenCount > joinedCount && hyphenCount > 0) return true
        if (joinedCount > 0) return false
        if (broken.length < 4 || rest.length < 4) return false
        return (words[broken.lowercase()] ?: 0) > 0 && (words[rest.lowercase()] ?: 0) > 0
    }

    private fun hyphenatedCount(broken: String, rest: String, words: Map<String, Int>): Int {
        return (words["$broken-$rest".lowercase()] ?: 0) + (words["$broken\u2010$rest".lowercase()] ?: 0)
    }

    private fun lastToken(text: CharSequence): String {
        val raw = text.toString().trimEnd()
        val split = raw.lastIndexOf(' ')
        return if (split < 0) raw else raw.substring(split + 1)
    }
}
