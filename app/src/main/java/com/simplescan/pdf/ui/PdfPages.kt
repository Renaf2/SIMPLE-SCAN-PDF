package com.simplescan.pdf.ui

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.simplescan.pdf.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

/** Ouvre un PDF avec le moteur intégré à Android (aucune bibliothèque externe). */
private class PdfHolder(file: File) {
    private val pfd: ParcelFileDescriptor =
        ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    private val renderer = PdfRenderer(pfd)
    val pageCount: Int get() = renderer.pageCount
    val mutex = Mutex() // PdfRenderer ne gère qu'une page à la fois

    fun render(index: Int, widthPx: Int): Bitmap? = try {
        renderer.openPage(index).use { page ->
            val scale = widthPx.toFloat() / page.width
            val height = (page.height * scale).roundToInt().coerceAtLeast(1)
            val bitmap = Bitmap.createBitmap(widthPx, height, Bitmap.Config.ARGB_8888)
            bitmap.eraseColor(AndroidColor.WHITE)
            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            bitmap
        }
    } catch (e: Exception) {
        null // fichier fermé ou renommé pendant le rendu
    }

    fun close() {
        try {
            renderer.close()
            pfd.close()
        } catch (_: Exception) {
        }
    }
}

/** Affiche toutes les pages d'un PDF les unes sous les autres. */
@Composable
fun PdfPages(file: File, modifier: Modifier = Modifier) {
    val holder = remember(file.absolutePath) { PdfHolder(file) }
    DisposableEffect(holder) { onDispose { holder.close() } }

    BoxWithConstraints(modifier) {
        val widthPx = with(LocalDensity.current) { maxWidth.roundToPx() }
        LazyColumn(
            modifier = Modifier.background(MaterialTheme.colorScheme.surfaceVariant),
            contentPadding = PaddingValues(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items((0 until holder.pageCount).toList()) { index ->
                val bitmap by produceState<Bitmap?>(null, holder, index, widthPx) {
                    value = withContext(Dispatchers.IO) {
                        holder.mutex.withLock { holder.render(index, widthPx) }
                    }
                }
                val page = bitmap
                if (page != null) {
                    Image(
                        bitmap = page.asImageBitmap(),
                        contentDescription = stringResource(R.string.page_description, index + 1),
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .aspectRatio(0.707f)
                            .background(Color.White)
                    )
                }
            }
        }
    }
}
