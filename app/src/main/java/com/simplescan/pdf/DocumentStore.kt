package com.simplescan.pdf

import android.content.Context
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.multipdf.PDFMergerUtility
import java.io.File
import java.text.Normalizer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Un document scanné, stocké dans le dossier privé de l'application. */
data class ScanDoc(
    val file: File,
    val name: String,
    val modified: Long,
    val pages: Int,
    val size: Long,
)

enum class SortOrder { NEWEST, OLDEST, NAME }

/** Filtre par nom (sans tenir compte des accents ni des majuscules) puis trie. */
fun List<ScanDoc>.filteredAndSorted(query: String, sort: SortOrder): List<ScanDoc> {
    val q = query.trim().fold()
    val filtered = if (q.isEmpty()) this else filter { it.name.fold().contains(q) }
    return when (sort) {
        SortOrder.NEWEST -> filtered.sortedByDescending { it.modified }
        SortOrder.OLDEST -> filtered.sortedBy { it.modified }
        SortOrder.NAME -> filtered.sortedBy { it.name.lowercase() }
    }
}

private fun String.fold(): String =
    Normalizer.normalize(this, Normalizer.Form.NFD)
        .replace(Regex("\\p{Mn}+"), "")
        .lowercase()

/**
 * Gère les PDF directement dans le stockage privé de l'application
 * (aucune base de données, aucune permission, aucun accès réseau).
 */
class DocumentStore(private val context: Context, private val folder: String = "scans") {

    private val dir: File
        get() = File(context.filesDir, folder).apply { mkdirs() }

    /** Crée un nom de fichier libre dans ce dossier (ajoute « (2) », « (3) »… si besoin). */
    fun newFile(baseName: String): File = uniqueFile(baseName)

    fun list(): List<ScanDoc> =
        dir.listFiles { f -> f.isFile && f.extension.equals("pdf", ignoreCase = true) }
            .orEmpty()
            .sortedByDescending { it.lastModified() }
            .map { ScanDoc(it, it.nameWithoutExtension, it.lastModified(), pageCount(it), it.length()) }

    /** Copie le PDF produit par le scanner dans le stockage de l'application. */
    fun import(source: Uri): File {
        val target = uniqueFile(context.getString(R.string.default_name, stamp()))
        val input = context.contentResolver.openInputStream(source)
            ?: error("Impossible de lire le document scanné")
        input.use { src -> target.outputStream().use { dst -> src.copyTo(dst) } }
        return target
    }

    /**
     * Réunit plusieurs PDF en un seul, dans l'ordre donné. Les originaux sont conservés.
     * Retourne le nouveau fichier, ou null en cas d'échec.
     */
    fun merge(files: List<File>): File? {
        if (files.size < 2) return null
        val target = uniqueFile(context.getString(R.string.merged_name, stamp()))
        return try {
            PDFBoxResourceLoader.init(context)
            val merger = PDFMergerUtility()
            files.forEach { merger.addSource(it) }
            merger.destinationFileName = target.absolutePath
            merger.mergeDocuments(MemoryUsageSetting.setupMixed(32L * 1024 * 1024))
            target
        } catch (e: Exception) {
            target.delete()
            null
        } catch (e: OutOfMemoryError) {
            target.delete()
            null
        }
    }

    /** Renomme un document. Retourne le nouveau fichier, ou null si le nom est invalide. */
    fun rename(file: File, newName: String): File? {
        val clean = sanitize(newName)
        if (clean.isEmpty()) return null
        if (clean == file.nameWithoutExtension) return file
        val target = uniqueFile(clean)
        return if (file.renameTo(target)) target else null
    }

    fun delete(file: File): Boolean = file.delete()

    /** Exporte une copie du PDF vers l'emplacement choisi par la personne (sélecteur Android). */
    fun exportTo(file: File, destination: Uri): Boolean = try {
        val out = context.contentResolver.openOutputStream(destination) ?: return false
        out.use { dst -> file.inputStream().use { it.copyTo(dst) } }
        true
    } catch (e: Exception) {
        false
    }

    fun stamp(): String =
        SimpleDateFormat("yyyy-MM-dd HH-mm-ss", Locale.getDefault()).format(Date())

    private fun uniqueFile(baseName: String): File {
        var candidate = File(dir, "$baseName.pdf")
        var n = 2
        while (candidate.exists()) {
            candidate = File(dir, "$baseName ($n).pdf")
            n++
        }
        return candidate
    }

    private fun sanitize(name: String): String =
        name.replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .removeSuffix(".pdf")
            .trim()
            .take(100)

    private fun pageCount(file: File): Int = try {
        ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
            PdfRenderer(pfd).use { it.pageCount }
        }
    } catch (e: Exception) {
        0
    }
}
