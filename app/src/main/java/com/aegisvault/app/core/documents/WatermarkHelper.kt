package com.aegisvault.app.core.documents

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate

object WatermarkHelper {
    /**
     * Produces a temporary watermarked JPEG copy in cacheDir/shared/
     * (without EXIF metadata) so identity documents can be shared safely.
     */
    fun createWatermarkedShareFile(
        context: Context,
        imageBytes: ByteArray,
        watermarkLabel: String
    ): File? {
        val source = BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.size) ?: return null
        val mutable = source.copy(Bitmap.Config.ARGB_8888, true)
        source.recycle()

        val canvas = Canvas(mutable)
        val textSize = (mutable.width.coerceAtLeast(mutable.height) * 0.042f).coerceIn(28f, 96f)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(120, 255, 60, 60)
            this.textSize = textSize
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }

        val fullLabel = "$watermarkLabel  •  ${LocalDate.now()}"
        canvas.save()
        canvas.rotate(-28f, mutable.width / 2f, mutable.height / 2f)

        val stepX = (textSize * 14f).coerceAtLeast(320f)
        val stepY = (textSize * 4.5f).coerceAtLeast(140f)
        var y = -mutable.height.toFloat()
        while (y < mutable.height * 2f) {
            var x = -mutable.width.toFloat()
            while (x < mutable.width * 2f) {
                canvas.drawText(fullLabel, x, y, paint)
                x += stepX
            }
            y += stepY
        }
        canvas.restore()

        val shareDir = File(context.cacheDir, "shared").apply { mkdirs() }
        val outFile = File(shareDir, "doc_watermarked_${System.currentTimeMillis()}.jpg")
        FileOutputStream(outFile).use { fos ->
            mutable.compress(Bitmap.CompressFormat.JPEG, 90, fos)
        }
        mutable.recycle()
        return outFile
    }
}
