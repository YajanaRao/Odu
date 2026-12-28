package odu.preview

import org.apache.pdfbox.cos.COSInteger
import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.PDPage
import org.apache.pdfbox.pdmodel.documentinterchange.logicalstructure.PDMarkedContentReference
import org.apache.pdfbox.pdmodel.documentinterchange.logicalstructure.PDObjectReference
import org.apache.pdfbox.pdmodel.documentinterchange.logicalstructure.PDStructureElement
import org.apache.pdfbox.pdmodel.documentinterchange.logicalstructure.PDStructureNode
import odu.reflow.StructureNode

internal fun structureForPage(document: PDDocument, page: PDPage): StructureNode? {
    val root = document.documentCatalog.structureTreeRoot ?: return null
    val children = root.kids.orEmpty().mapNotNull { kid -> convertKid(kid, page, inheritedPage = null) }
    return when (children.size) {
        0 -> null
        1 -> children.single()
        else -> StructureNode("Document", children = children)
    }
}

private fun convertKid(kid: Any?, page: PDPage, inheritedPage: PDPage?): StructureNode? {
    return when (kid) {
        is PDStructureElement -> convertElement(kid, page, inheritedPage)
        else -> null
    }
}

private fun convertElement(element: PDStructureElement, page: PDPage, inheritedPage: PDPage?): StructureNode? {
    val elementPage = element.page ?: inheritedPage
    val mcids = mutableListOf<Int>()
    val children = mutableListOf<StructureNode>()
    var onPage = samePage(elementPage, page)
    for (kid in element.kids.orEmpty()) {
        when (kid) {
            is Int -> if (onPage || samePage(elementPage, page)) mcids += kid
            is COSInteger -> if (onPage || samePage(elementPage, page)) mcids += kid.intValue()
            is PDMarkedContentReference -> {
                val markPage = kid.page ?: elementPage
                if (samePage(markPage, page) && kid.mcid >= 0) {
                    mcids += kid.mcid
                    onPage = true
                }
            }
            is PDStructureElement -> convertElement(kid, page, elementPage)?.let {
                children += it
                onPage = true
            }
            is PDObjectReference -> {
                val objectPage = kid.page ?: elementPage
                if (samePage(objectPage, page)) onPage = true
            }
            is PDStructureNode -> Unit
        }
    }
    if (!onPage && children.isEmpty() && mcids.isEmpty()) return null
    val type = mappedType(element)
    val alt = element.alternateDescription?.takeIf { it.isNotBlank() }
    return StructureNode(type, alt, mcids.distinct(), children)
}

private fun mappedType(element: PDStructureElement): String {
    val raw = element.structureType?.ifBlank { null } ?: "Span"
    val mapped = runCatching { element.standardStructureType }.getOrNull()
    return mapped?.ifBlank { null } ?: raw
}

private fun samePage(candidate: PDPage?, page: PDPage): Boolean {
    if (candidate == null) return false
    if (candidate === page) return true
    return candidate.cosObject == page.cosObject
}
