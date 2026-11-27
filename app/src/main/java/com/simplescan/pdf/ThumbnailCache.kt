package com.simplescan.pdf

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

/**
 * Aperçus (miniatures) de la première page des PDF, rendus avec le moteur d'Android.
 * Gardés en mémoire seulement : rien n'est écrit sur le disque.
 */
object ThumbnailCache {

    private val cache = object : LruCache<String, Bitmap>(
        (Runtime.getRuntime().maxMemory() / 16).toInt().coerceAtMost(24 * 1024 * 1024)
    ) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    // Deux rendus à la fois au maximum, pour que le défilement reste fluide
    private val gate = Semaphore(2)

    suspend fun get(file: File, widthPx: Int): Bitmap? {
        val key = "${file.absolutePath}|${file.lastModified()}|$widthPx"
        cache.get(key)?.let { return it }
        val bitmap = gate.withPermit { withContext(Dispatchers.IO) { render(file, widthPx) } }
            ?: return null
        cache.put(key, bitmap)
        return bitmap
    }

    private fun render(file: File, widthPx: Int): Bitmap? = try {
        ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
            PdfRenderer(pfd).use { renderer ->
                if (renderer.pageCount == 0) {
                    null
                } else {
                    renderer.openPage(0).use { page ->
                        val scale = widthPx.toFloat() / page.width
                        val height = (page.height * scale).roundToInt().coerceAtLeast(1)
                        val bitmap = Bitmap.createBitmap(widthPx, height, Bitmap.Config.ARGB_8888)
                        bitmap.eraseColor(Color.WHITE)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bitmap
                    }
                }
            }
        }
    } catch (e: Exception) {
        null
    } catch (e: OutOfMemoryError) {
        null
    }
}
