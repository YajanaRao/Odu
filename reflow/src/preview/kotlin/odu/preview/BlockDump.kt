package odu.preview

import odu.reflow.BlockStyle
import odu.reflow.ReadingBlock

fun dumpBlocks(blocks: List<ReadingBlock>): String {
    if (blocks.isEmpty()) return "(no blocks)\n"
    val out = StringBuilder()
    var currentPage = Int.MIN_VALUE
    for (block in blocks) {
        if (block.pageIndex != currentPage) {
            if (out.isNotEmpty()) out.append('\n')
            currentPage = block.pageIndex
            out.append("page ").append(currentPage + 1).append('\n')
        }
        out.append(label(block)).append('\n')
        val text = block.text.trim()
        if (text.isNotEmpty()) {
            for (line in text.lines()) {
                out.append("  ").append(line).append('\n')
            }
        } else if (block.style == BlockStyle.Image) {
            out.append("  ").append(block.imageKey ?: "image").append('\n')
        }
    }
    return out.toString()
}

fun goldenText(blocks: List<ReadingBlock>): String = dumpBlocks(blocks)

private fun label(block: ReadingBlock): String {
    return when (block.style) {
        BlockStyle.Heading -> "heading ${block.level.coerceAtLeast(1)}"
        BlockStyle.Body -> "body"
        BlockStyle.Image -> "image"
        BlockStyle.Region -> "region"
    }
}
