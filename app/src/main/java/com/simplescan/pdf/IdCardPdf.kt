package com.simplescan.pdf

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.media.ExifInterface
import java.io.File
import kotlin.math.max

/**
 * Compose une copie de carte d'identité : le recto et le verso sur une seule page A4,
 * avec un filigrane facultatif. Tout se passe sur le téléphone.
 */
object IdCardPdf {

    private const val PAGE_W = 595 // A4 en points (72 dpi)
    private const val PAGE_H = 842
    private const val CARD_W = 360f // un peu plus grand que la taille réelle, pour rester lisible
    private const val GAP = 48f
    private const val MAX_SIDE_PX = 1600

    /** [sides] : fichiers image (recto, puis verso si présent). Retourne true si le PDF est écrit. */
    fun build(sides: List<File>, watermark: String, target: File): Boolean {
        val bitmaps = sides.mapNotNull { load(it) }
        if (bitmaps.isEmpty()) return false

        val doc = PdfDocument()
        return try {
            val page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, 1).create())
            val canvas = page.canvas
            canvas.drawColor(Color.WHITE)

            val heights = bitmaps.map { CARD_W * it.height / it.width }
            val total = heights.sum() + GAP * (bitmaps.size - 1)
            val left = (PAGE_W - CARD_W) / 2f
            var top = ((PAGE_H - total) / 2f).coerceAtLeast(40f)

            val imagePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 0.8f
                color = Color.rgb(170, 170, 170)
            }

            bitmaps.forEachIndexed { index, bitmap ->
                val rect = RectF(left, top, left + CARD_W, top + heights[index])
                canvas.drawBitmap(bitmap, null, rect, imagePaint)
                canvas.drawRect(rect, borderPaint)
                if (watermark.isNotBlank()) drawWatermark(canvas, rect, watermark)
                top += heights[index] + GAP
            }

            doc.finishPage(page)
            target.outputStream().use { doc.writeTo(it) }
            true
        } catch (e: Exception) {
            false
        } catch (e: OutOfMemoryError) {
            false
        } finally {
            doc.close()
            bitmaps.forEach { it.recycle() }
        }
    }

    /** Texte gris semi-transparent répété en diagonale sur la carte. */
    private fun drawWatermark(canvas: Canvas, rect: RectF, text: String) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(120, 90, 90, 90)
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
        }
        val unit = "$text      "
        val unitWidth = paint.measureText(unit)
        val rowStep = 34f
        val reach = rect.width()

        val saved = canvas.save()
        canvas.clipRect(rect)
        canvas.rotate(-25f, rect.centerX(), rect.centerY())
        var row = 0
        var y = rect.centerY() - reach
        while (y < rect.centerY() + reach) {
            var x = rect.centerX() - reach - (if (row % 2 == 0) 0f else unitWidth / 2f)
            while (x < rect.centerX() + reach) {
                canvas.drawText(unit, x, y, paint)
                x += unitWidth
            }
            y += rowStep
            row++
        }
        canvas.restoreToCount(saved)
    }

    /** Charge l'image (réduite si trop grande), redressée et en format paysage. */
    private fun load(file: File): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MAX_SIDE_PX) sample *= 2
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        val decoded = BitmapFactory.decodeFile(file.absolutePath, options) ?: return null

        val exifDegrees = rotationFromExif(file)
        var bitmap = if (exifDegrees != 0f) rotate(decoded, exifDegrees) else decoded
        if (bitmap.height > bitmap.width) bitmap = rotate(bitmap, 90f)
        return bitmap
    }

    private fun rotate(source: Bitmap, degrees: Float): Bitmap {
        val matrix = Matrix().apply { postRotate(degrees) }
        val rotated = Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
        if (rotated !== source) source.recycle()
        return rotated
    }

    private fun rotationFromExif(file: File): Float = try {
        val orientation = ExifInterface(file.absolutePath)
            .getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
    } catch (e: Exception) {
        0f
    }
}
