package com.simplescan.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.max
import kotlin.math.roundToInt

/** Niveaux de réduction : taille du grand côté de chaque page (en pixels) et qualité JPEG. */
enum class OptimizeLevel(val longSidePx: Int, val jpegQuality: Int) {
    HIGH(2000, 80),
    BALANCED(1500, 70),
    COMPACT(1000, 60),
}

/**
 * Réduit le poids d'un PDF en recompressant chaque page en image JPEG.
 * Une nouvelle copie est écrite : le fichier d'origine n'est jamais modifié.
 * Tout se passe sur le téléphone.
 */
object PdfOptimizer {

    /** [onProgress] reçoit (page en cours, nombre total de pages). Retourne true si la copie est écrite. */
    fun optimize(
        context: Context,
        source: File,
        target: File,
        level: OptimizeLevel,
        onProgress: (Int, Int) -> Unit,
    ): Boolean = try {
        PDFBoxResourceLoader.init(context)
        PDDocument().use { document ->
            var written = 0
            ParcelFileDescriptor.open(source, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    val total = renderer.pageCount
                    for (index in 0 until total) {
                        onProgress(index + 1, total)
                        renderer.openPage(index).use { page ->
                            addPage(document, page, level)
                        }
                        written++
                    }
                }
            }
            if (written == 0) {
                false
            } else {
                document.save(target)
                true
            }
        }
    } catch (e: Exception) {
        false
    } catch (e: OutOfMemoryError) {
        false
    }

    /** Dessine la page en image, la compresse en JPEG et l'ajoute au nouveau document à la même taille. */
    private fun addPage(document: PDDocument, page: PdfRenderer.Page, level: OptimizeLevel) {
        val widthPt = page.width.toFloat()
        val heightPt = page.height.toFloat()
        val scale = level.longSidePx / max(widthPt, heightPt)
        val widthPx = (widthPt * scale).roundToInt().coerceAtLeast(1)
        val heightPx = (heightPt * scale).roundToInt().coerceAtLeast(1)

        val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        try {
            bitmap.eraseColor(Color.WHITE)
            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)

            val jpeg = ByteArrayOutputStream().also {
                bitmap.compress(Bitmap.CompressFormat.JPEG, level.jpegQuality, it)
            }.toByteArray()
            val image = JPEGFactory.createFromStream(document, ByteArrayInputStream(jpeg))

            val pdPage = PDPage(PDRectangle(widthPt, heightPt))
            document.addPage(pdPage)
            PDPageContentStream(document, pdPage).use { content ->
                content.drawImage(image, 0f, 0f, widthPt, heightPt)
            }
        } finally {
            bitmap.recycle()
        }
    }
}
