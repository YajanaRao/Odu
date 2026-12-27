package com.yajana.odu

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import androidx.core.content.ContextCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class IconPreviewTest {
    @Test
    fun rendersMasksOnLightAndDark() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val icon = 216
        val gap = 28
        val caption = 36
        val columns = 3
        val rows = 3
        val cell = icon + gap
        val width = gap + columns * cell
        val height = gap + rows * (cell + caption)
        val sheet = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(sheet)
        canvas.drawColor(Color.parseColor("#E6E1D8"))
        val masks = listOf("Circle", "Squircle", "Rounded")
        val wallpapers = listOf(Color.parseColor("#F7F5F2"), Color.parseColor("#121416"), Color.parseColor("#D5D0C6"))
        val full = render(context, R.drawable.ic_launcher_foreground, R.drawable.ic_launcher_background, icon)
        val mono = render(context, R.drawable.ic_launcher_monochrome, null, icon)
        val label = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#18241C")
            textSize = 22f
            textAlign = Paint.Align.CENTER
        }
        for (row in 0 until rows) {
            for (column in 0 until columns) {
                val left = gap + column * cell
                val top = gap + row * (cell + caption)
                canvas.drawRect(
                    left.toFloat(),
                    top.toFloat(),
                    (left + icon).toFloat(),
                    (top + icon).toFloat(),
                    Paint().apply { color = wallpapers[row] },
                )
                val source = if (row == 2) mono else full
                canvas.drawBitmap(clip(source, masks[column]), left.toFloat(), top.toFloat(), null)
                val name = if (row == 2) "Themed ${masks[column]}" else masks[column]
                canvas.drawText(name, left + icon / 2f, top + icon + 26f, label)
            }
        }
        val file = File(context.filesDir, "icon-preview.png")
        file.outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
        assertTrue(file.length() > 4000)
    }

    private fun render(context: android.content.Context, foreground: Int, background: Int?, size: Int): Bitmap {
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        if (background != null) {
            val backdrop = ContextCompat.getDrawable(context, background)!!
            backdrop.setBounds(0, 0, size, size)
            backdrop.draw(canvas)
        }
        val art = ContextCompat.getDrawable(context, foreground)!!
        art.setBounds(0, 0, size, size)
        art.draw(canvas)
        return bitmap
    }

    private fun clip(source: Bitmap, mask: String): Bitmap {
        val result = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        canvas.drawPath(maskPath(mask, source.width.toFloat()), paint)
        paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
        canvas.drawBitmap(source, 0f, 0f, paint)
        return result
    }

    private fun maskPath(mask: String, size: Float): Path {
        val path = Path()
        when (mask) {
            "Circle" -> path.addCircle(size / 2f, size / 2f, size / 2f, Path.Direction.CW)
            "Squircle" -> path.addRoundRect(0f, 0f, size, size, size * 0.28f, size * 0.28f, Path.Direction.CW)
            else -> path.addRoundRect(0f, 0f, size, size, size * 0.18f, size * 0.18f, Path.Direction.CW)
        }
        return path
    }
}
