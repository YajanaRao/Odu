package odu.reflow

internal object Dehyphen {
    fun counts(lines: List<Line>): Map<String, Int> {
        val counts = mutableMapOf<String, Int>()
        for (line in lines) {
            for (word in line.text.split(Regex("\\s+"))) {
                val token = word.trim { !it.isLetterOrDigit() && it != '-' }.lowercase()
                if (token.isEmpty()) continue
                counts[token] = (counts[token] ?: 0) + 1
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
        val joined = (broken + rest).lowercase()
        val hyphenated = "$broken-$rest".lowercase()
        val joinedCount = words[joined] ?: 0
        val hyphenCount = (words[hyphenated] ?: 0) + (words["$broken\u2010$rest".lowercase()] ?: 0)
        if (hyphenCount > joinedCount && hyphenCount > 0) return false
        return true
    }

    private fun lastToken(text: CharSequence): String {
        val raw = text.toString().trimEnd()
        val split = raw.lastIndexOf(' ')
        return if (split < 0) raw else raw.substring(split + 1)
    }
}
