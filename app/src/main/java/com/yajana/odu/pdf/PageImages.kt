package com.yajana.odu.pdf

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import java.io.File
import java.util.concurrent.Executors

class PageImages(file: File) : AutoCloseable {
    private val executor = Executors.newSingleThreadExecutor()
    private val descriptor: ParcelFileDescriptor
    private val renderer: PdfRenderer
    val pageCount: Int

    init {
        val opened = executor.submit<Pair<ParcelFileDescriptor, PdfRenderer>> {
            val openedDescriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
            openedDescriptor to PdfRenderer(openedDescriptor)
        }.get()
        descriptor = opened.first
        renderer = opened.second
        pageCount = renderer.pageCount
    }

    fun render(index: Int, widthPx: Int): Bitmap {
        return executor.submit<Bitmap> {
            renderer.openPage(index).use { page ->
                val heightPx = (widthPx.toFloat() / page.width * page.height).toInt().coerceAtLeast(1)
                val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
                bitmap.eraseColor(Color.WHITE)
                page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                bitmap
            }
        }.get()
    }

    override fun close() {
        executor.submit {
            runCatching { renderer.close() }
            runCatching { descriptor.close() }
        }.get()
        executor.shutdown()
    }
}
