package odu.preview

import java.awt.geom.Point2D
import org.apache.pdfbox.contentstream.PDFGraphicsStreamEngine
import org.apache.pdfbox.cos.COSDictionary
import org.apache.pdfbox.cos.COSName
import org.apache.pdfbox.pdmodel.PDPage
import org.apache.pdfbox.pdmodel.graphics.image.PDImage
import odu.reflow.PageFrame
import odu.reflow.PageImage

internal data class MarkedBox(
    val mcid: Int,
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
)

internal data class PageGraphics(
    val images: List<PageImage>,
    val frames: List<PageFrame>,
    val marks: List<MarkedBox>,
)

internal fun readGraphics(page: PDPage, geometry: PageGeometry, pageIndex: Int): PageGraphics {
    val engine = GraphicsCollector(page, geometry, pageIndex)
    engine.processPage(page)
    return engine.result()
}

private class GraphicsCollector(
    page: PDPage,
    private val geometry: PageGeometry,
    private val pageIndex: Int,
) : PDFGraphicsStreamEngine(page) {
    private val images = mutableListOf<PageImage>()
    private val frames = mutableListOf<PageFrame>()
    private val marks = mutableListOf<MarkedBox>()
    private val pathXs = mutableListOf<Float>()
    private val pathYs = mutableListOf<Float>()
    private var current: Point2D? = null
    private var imageOrdinal = 0
    private val mcidStack = ArrayDeque<Int>()

    fun result() = PageGraphics(images, frames, marks)

    override fun beginMarkedContentSequence(tag: COSName?, properties: COSDictionary?) {
        mcidStack.addLast(mcidOf(properties) ?: mcidStack.lastOrNull() ?: -1)
        super.beginMarkedContentSequence(tag, properties)
    }

    override fun endMarkedContentSequence() {
        if (mcidStack.isNotEmpty()) mcidStack.removeLast()
        super.endMarkedContentSequence()
    }

    override fun appendRectangle(p0: Point2D, p1: Point2D, p2: Point2D, p3: Point2D) {
        addPoint(p0)
        addPoint(p1)
        addPoint(p2)
        addPoint(p3)
        current = p0
    }

    override fun drawImage(pdImage: PDImage) {
        val ctm = graphicsState.currentTransformationMatrix
        val corners = listOf(
            ctm.transformPoint(0f, 0f),
            ctm.transformPoint(1f, 0f),
            ctm.transformPoint(0f, 1f),
            ctm.transformPoint(1f, 1f),
        )
        val box = boundsOf(corners.map { it.x }, corners.map { it.y }) ?: return
        val key = "p$pageIndex-i$imageOrdinal"
        imageOrdinal += 1
        images += PageImage(key, box.left, box.top, box.right, box.bottom)
        rememberMark(box)
    }

    override fun clip(windingRule: Int) = Unit

    override fun moveTo(x: Float, y: Float) {
        current = Point2D.Float(x, y)
        addPoint(x, y)
    }

    override fun lineTo(x: Float, y: Float) {
        current = Point2D.Float(x, y)
        addPoint(x, y)
    }

    override fun curveTo(x1: Float, y1: Float, x2: Float, y2: Float, x3: Float, y3: Float) {
        addPoint(x1, y1)
        addPoint(x2, y2)
        addPoint(x3, y3)
        current = Point2D.Float(x3, y3)
    }

    override fun getCurrentPoint(): Point2D = current ?: Point2D.Float(0f, 0f)

    override fun closePath() {
        current?.let { addPoint(it) }
    }

    override fun endPath() {
        pathXs.clear()
        pathYs.clear()
    }

    override fun strokePath() = emitFrame()

    override fun fillPath(windingRule: Int) = emitFrame()

    override fun fillAndStrokePath(windingRule: Int) = emitFrame()

    override fun shadingFill(shadingName: COSName) = Unit

    private fun emitFrame() {
        val box = boundsOf(pathXs, pathYs)
        pathXs.clear()
        pathYs.clear()
        if (box == null) return
        val width = box.right - box.left
        val height = box.bottom - box.top
        if (width < 0.4f && height < 0.4f) return
        if (width >= geometry.width * 0.98f && height >= geometry.height * 0.98f) return
        frames += PageFrame(box.left, box.top, box.right, box.bottom)
        rememberMark(box)
    }

    private fun rememberMark(box: Box) {
        val mcid = mcidStack.lastOrNull() ?: return
        if (mcid < 0) return
        marks += MarkedBox(mcid, box.left, box.top, box.right, box.bottom)
    }

    private fun addPoint(point: Point2D) = addPoint(point.x.toFloat(), point.y.toFloat())

    private fun addPoint(x: Float, y: Float) {
        pathXs += x
        pathYs += y
    }

    private fun boundsOf(xs: List<Float>, ys: List<Float>): Box? {
        if (xs.isEmpty() || ys.isEmpty()) return null
        return topLeft(xs.min(), ys.min(), xs.max(), ys.max(), geometry)
    }
}

internal fun isArtifactTag(tag: COSName?): Boolean {
    return tag?.name.equals("Artifact", ignoreCase = true)
}

internal fun mcidOf(properties: COSDictionary?): Int? {
    if (properties == null) return null
    val value = properties.getDictionaryObject(COSName.MCID) ?: return null
    return (value as? org.apache.pdfbox.cos.COSInteger)?.intValue()
        ?: properties.getInt(COSName.MCID).takeIf { it >= 0 }
}
