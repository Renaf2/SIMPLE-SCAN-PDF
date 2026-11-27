package com.simplescan.pdf

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import com.google.android.gms.tasks.Task
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.roundToInt

/**
 * Lit le texte d'un PDF scanné (reconnaissance de caractères).
 * Le modèle est embarqué dans l'application : tout se passe sur le téléphone, sans connexion.
 * Le PDF lui-même n'est pas modifié.
 */
object TextExtractor {

    private const val OCR_WIDTH_PX = 2000

    /** [onProgress] reçoit (page en cours, nombre total de pages). */
    suspend fun extract(file: File, onProgress: (Int, Int) -> Unit): String =
        withContext(Dispatchers.Default) {
            val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            try {
                ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        val total = renderer.pageCount
                        val out = StringBuilder()
                        for (index in 0 until total) {
                            ensureActive()
                            onProgress(index + 1, total)
                            val bitmap = renderPage(renderer, index)
                            val text = try {
                                recognizer.process(InputImage.fromBitmap(bitmap, 0)).awaitResult().text
                            } finally {
                                bitmap.recycle()
                            }
                            if (text.isNotBlank()) {
                                if (out.isNotEmpty()) out.append("\n\n")
                                out.append(text.trim())
                            }
                        }
                        out.toString()
                    }
                }
            } finally {
                recognizer.close()
            }
        }

    private fun renderPage(renderer: PdfRenderer, index: Int): Bitmap =
        renderer.openPage(index).use { page ->
            val scale = OCR_WIDTH_PX.toFloat() / page.width
            val height = (page.height * scale).roundToInt().coerceAtLeast(1)
            val bitmap = Bitmap.createBitmap(OCR_WIDTH_PX, height, Bitmap.Config.ARGB_8888)
            bitmap.eraseColor(Color.WHITE)
            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            bitmap
        }
}

/** Attend le résultat d'une tâche Google Play Services sans bloquer le fil principal. */
private suspend fun <T> Task<T>.awaitResult(): T = suspendCancellableCoroutine { cont ->
    addOnSuccessListener { cont.resume(it) }
    addOnFailureListener { cont.resumeWithException(it) }
    addOnCanceledListener { cont.cancel() }
}
