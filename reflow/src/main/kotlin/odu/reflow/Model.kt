package odu.reflow

/**
 * A glyph or short text run.
 * Origin is the top-left of the page. X grows right, Y grows down. Units are PDF points.
 * [mcid] is the marked-content id from a tagged PDF, or -1 when the page has no tag for this run.
 */
data class TextRun(
    val text: String,
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
    val fontSize: Float,
    val mcid: Int = -1,
    /** A space character already present in the PDF text, including one PDFium generated. */
    val spaceBefore: Boolean = false,
    /** Clockwise-independent rotation in degrees. 0 is upright Latin text. */
    val rotation: Float = 0f,
    /** True when the run sits inside a PDF Artifact marked-content sequence. */
    val artifact: Boolean = false,
) {
    val width: Float get() = right - left
    val height: Float get() = (bottom - top).coerceAtLeast(fontSize * 0.6f)
    val centerX: Float get() = (left + right) / 2f
    val centerY: Float get() = (top + bottom) / 2f
}

data class PageImage(
    val key: String,
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
)

data class PageLink(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
    val uri: String? = null,
    val targetPage: Int? = null,
)

/** A rule, border, or filled box from the page, in the same coordinates as text. */
data class PageFrame(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
)

data class StructureNode(
    val type: String,
    val alt: String? = null,
    val mcids: List<Int> = emptyList(),
    val children: List<StructureNode> = emptyList(),
) {
    fun usable(): Boolean {
        val types = mutableSetOf<String>()
        fun walk(node: StructureNode) {
            types += node.type
            node.children.forEach(::walk)
        }
        walk(this)
        return types.any { it in StructureTypes.meaningful }
    }
}

object StructureTypes {
    val meaningful = setOf(
        "P", "H", "H1", "H2", "H3", "H4", "H5", "H6",
        "L", "LI", "Table", "TR", "TD", "TH", "Figure", "Caption", "Link", "Title",
    )
}

data class PageText(
    val pageIndex: Int,
    val width: Float,
    val height: Float,
    val runs: List<TextRun>,
    val images: List<PageImage> = emptyList(),
    val links: List<PageLink> = emptyList(),
    val structure: StructureNode? = null,
    val frames: List<PageFrame> = emptyList(),
)

enum class BlockStyle {
    Body,
    Heading,
    Image,
    Region,
}

data class TextLink(
    val start: Int,
    val end: Int,
    val uri: String? = null,
    val targetPage: Int? = null,
)

data class ReadingBlock(
    val text: String,
    val style: BlockStyle,
    val pageIndex: Int,
    val level: Int = 0,
    val links: List<TextLink> = emptyList(),
    val imageKey: String? = null,
    val alt: String? = null,
    val left: Float = 0f,
    val top: Float = 0f,
    val right: Float = 0f,
    val bottom: Float = 0f,
    val pageWidth: Float = 0f,
    val pageHeight: Float = 0f,
)

fun interface ReadingOrderSource {
    fun build(pages: List<PageText>): List<ReadingBlock>
}
