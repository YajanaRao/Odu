package odu.preview

import kotlin.math.max
import kotlin.math.min
import org.apache.pdfbox.pdmodel.PDPage
import org.apache.pdfbox.pdmodel.common.PDRectangle

internal data class PageGeometry(
    val originX: Float,
    val originTop: Float,
    val width: Float,
    val height: Float,
)

internal data class Box(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
)

internal fun pageGeometry(page: PDPage): PageGeometry {
    val media = page.mediaBox ?: PDRectangle.LETTER
    val minX = min(media.lowerLeftX, media.upperRightX)
    val maxX = max(media.lowerLeftX, media.upperRightX)
    val minY = min(media.lowerLeftY, media.upperRightY)
    val maxY = max(media.lowerLeftY, media.upperRightY)
    val mediaWidth = maxX - minX
    val mediaHeight = maxY - minY
    val width = if (mediaWidth > 1f) mediaWidth else page.cropBox.width
    val height = if (mediaHeight > 1f) mediaHeight else page.cropBox.height
    val originX = if (mediaWidth > 1f) minX else 0f
    val originTop = if (mediaHeight > 1f) maxY else height
    return PageGeometry(originX, originTop, width, height)
}

internal fun topLeft(left: Float, bottom: Float, right: Float, top: Float, geometry: PageGeometry): Box {
    val minX = min(left, right) - geometry.originX
    val maxX = max(left, right) - geometry.originX
    val minY = min(top, bottom)
    val maxY = max(top, bottom)
    return Box(minX, geometry.originTop - maxY, maxX, geometry.originTop - minY)
}
