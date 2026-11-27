package com.simplescan.pdf

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.text.format.Formatter
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.content.FileProvider
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult
import com.simplescan.pdf.ui.BusyDialog
import com.simplescan.pdf.ui.ConfirmDialog
import com.simplescan.pdf.ui.DocumentScreen
import com.simplescan.pdf.ui.HomeScreen
import com.simplescan.pdf.ui.IdOptionsDialog
import com.simplescan.pdf.ui.IdRectoDoneDialog
import com.simplescan.pdf.ui.OcrDialog
import com.simplescan.pdf.ui.OcrState
import com.simplescan.pdf.ui.OptimizeDialog
import com.simplescan.pdf.ui.ScanTheme
import com.simplescan.pdf.ui.TAB_DOCUMENTS
import com.simplescan.pdf.ui.TAB_IDS
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.DateFormat
import java.util.Date

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ScanTheme { App() }
        }
    }
}

/** Étapes de la fenêtre affichée pendant le scan d'une carte d'identité. */
private enum class IdDialog { AFTER_RECTO, OPTIONS }

private const val ID_FOLDER = "ids"

@Composable
private fun App() {
    val context = LocalContext.current
    val activity = context as Activity
    val docStore = remember { DocumentStore(context.applicationContext, "scans") }
    val idStore = remember { DocumentStore(context.applicationContext, ID_FOLDER) }
    val scope = rememberCoroutineScope()

    var docs by remember { mutableStateOf(docStore.list()) }
    var ids by remember { mutableStateOf(idStore.list()) }
    var tab by rememberSaveable { mutableStateOf(TAB_DOCUMENTS) }
    var openedPath by rememberSaveable { mutableStateOf<String?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    var sort by rememberSaveable { mutableStateOf(SortOrder.NEWEST) }

    // Chemins des documents cochés, dans l'ordre où ils ont été cochés
    val selection = remember { mutableStateListOf<String>() }
    var confirmDelete by remember { mutableStateOf(false) }
    var confirmMerge by remember { mutableStateOf(false) }
    var busyText by remember { mutableStateOf<String?>(null) }
    var ocr by remember { mutableStateOf<OcrState?>(null) }
    var ocrJob by remember { mutableStateOf<Job?>(null) }
    var optimizeDoc by remember { mutableStateOf<ScanDoc?>(null) }

    // Scan d'une carte d'identité : 1 = recto en cours, 2 = verso en cours
    var idSide by remember { mutableStateOf(0) }
    var idRecto by remember { mutableStateOf<File?>(null) }
    var idVerso by remember { mutableStateOf<File?>(null) }
    var idDialog by remember { mutableStateOf<IdDialog?>(null) }

    val currentList = if (tab == TAB_DOCUMENTS) docs else ids
    val opened = (docs + ids).firstOrNull { it.file.absolutePath == openedPath }
    val visibleDocs = remember(currentList, query, sort) { currentList.filteredAndSorted(query, sort) }

    fun storeFor(file: File): DocumentStore =
        if (file.parentFile?.name == ID_FOLDER) idStore else docStore

    fun refresh() {
        docs = docStore.list()
        ids = idStore.list()
        val existing = (docs + ids).map { it.file.absolutePath }.toSet()
        selection.removeAll { it !in existing }
    }

    fun toast(resId: Int) = Toast.makeText(context, resId, Toast.LENGTH_LONG).show()

    fun toggle(doc: ScanDoc) {
        val path = doc.file.absolutePath
        if (!selection.remove(path)) selection.add(path)
    }

    fun selectedFiles(): List<File> = selection.map { File(it) }.filter { it.exists() }

    // Résultat du scanner : on copie le PDF dans l'espace privé de l'application, puis on l'affiche
    val scanLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val pdf = GmsDocumentScanningResult.fromActivityResultIntent(result.data)?.pdf
            if (pdf != null) {
                scope.launch {
                    val imported = withContext(Dispatchers.IO) {
                        runCatching { docStore.import(pdf.uri) }.getOrNull()
                    }
                    refresh()
                    if (imported != null) openedPath = imported.absolutePath
                }
            }
        }
    }

    // « Enregistrer sous… » : la personne choisit elle-même où placer la copie
    var pendingExport by remember { mutableStateOf<File?>(null) }
    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        val file = pendingExport
        pendingExport = null
        if (uri != null && file != null) {
            scope.launch {
                val ok = withContext(Dispatchers.IO) { docStore.exportTo(file, uri) }
                toast(if (ok) R.string.saved else R.string.save_failed)
            }
        }
    }

    fun startScan() {
        val options = GmsDocumentScannerOptions.Builder()
            .setGalleryImportAllowed(true)
            .setPageLimit(100)
            .setResultFormats(GmsDocumentScannerOptions.RESULT_FORMAT_PDF)
            .setScannerMode(GmsDocumentScannerOptions.SCANNER_MODE_FULL)
            .build()
        GmsDocumentScanning.getClient(options)
            .getStartScanIntent(activity)
            .addOnSuccessListener { sender ->
                scanLauncher.launch(IntentSenderRequest.Builder(sender).build())
            }
            .addOnFailureListener { toast(R.string.scan_unavailable) }
    }

    // ---- Carte d'identité : recto, puis verso, réunis sur une page A4 ----

    /** Supprime les images temporaires du scan et remet le parcours à zéro. */
    fun clearIdFlow() {
        File(context.cacheDir, "id_recto.jpg").delete()
        File(context.cacheDir, "id_verso.jpg").delete()
        idRecto = null
        idVerso = null
        idSide = 0
        idDialog = null
    }

    val idLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        val side = idSide
        val image = if (result.resultCode == Activity.RESULT_OK) {
            GmsDocumentScanningResult.fromActivityResultIntent(result.data)
                ?.pages?.firstOrNull()?.imageUri
        } else {
            null
        }

        // Verso annulé ou raté : on laisse le choix (réessayer ou recto seul). Recto raté : on arrête.
        fun giveUp() {
            if (side == 2 && idRecto != null) idDialog = IdDialog.AFTER_RECTO else clearIdFlow()
        }

        if (image == null) {
            giveUp()
        } else {
            scope.launch {
                val saved = withContext(Dispatchers.IO) {
                    runCatching {
                        val target = File(
                            context.cacheDir,
                            if (side == 1) "id_recto.jpg" else "id_verso.jpg"
                        )
                        val input = context.contentResolver.openInputStream(image)
                            ?: error("Image illisible")
                        input.use { src -> target.outputStream().use { dst -> src.copyTo(dst) } }
                        target
                    }.getOrNull()
                }
                when {
                    saved == null -> {
                        toast(R.string.id_scan_failed)
                        giveUp()
                    }

                    side == 1 -> {
                        idRecto = saved
                        idDialog = IdDialog.AFTER_RECTO
                    }

                    else -> {
                        idVerso = saved
                        idDialog = IdDialog.OPTIONS
                    }
                }
            }
        }
    }

    fun launchIdScan(side: Int) {
        idSide = side
        idDialog = null
        val options = GmsDocumentScannerOptions.Builder()
            .setGalleryImportAllowed(true)
            .setPageLimit(1)
            .setResultFormats(GmsDocumentScannerOptions.RESULT_FORMAT_JPEG)
            .setScannerMode(GmsDocumentScannerOptions.SCANNER_MODE_FULL)
            .build()
        GmsDocumentScanning.getClient(options)
            .getStartScanIntent(activity)
            .addOnSuccessListener { sender ->
                idLauncher.launch(IntentSenderRequest.Builder(sender).build())
            }
            .addOnFailureListener {
                toast(R.string.scan_unavailable)
                clearIdFlow()
            }
    }

    fun startIdFlow() {
        clearIdFlow()
        launchIdScan(1)
    }

    fun createIdPdf(watermarkText: String) {
        val sides = listOfNotNull(idRecto, idVerso)
        val watermark = watermarkText.trim().let {
            if (it.isEmpty()) "" else "$it – ${DateFormat.getDateInstance(DateFormat.SHORT).format(Date())}"
        }
        idDialog = null
        busyText = context.getString(R.string.id_creating)
        scope.launch {
            val pdf = withContext(Dispatchers.IO) {
                val target = idStore.newFile(context.getString(R.string.id_name, idStore.stamp()))
                if (IdCardPdf.build(sides, watermark, target)) target else {
                    target.delete()
                    null
                }
            }
            busyText = null
            clearIdFlow()
            refresh()
            if (pdf != null) openedPath = pdf.absolutePath else toast(R.string.id_failed)
        }
    }

    // ---- Lecture du texte et fusion ----

    fun startOcr(doc: ScanDoc) {
        ocrJob?.cancel()
        ocr = OcrState.Running(doc.name, 0, doc.pages)
        ocrJob = scope.launch {
            val text = try {
                TextExtractor.extract(doc.file) { page, total ->
                    if (ocr is OcrState.Running) ocr = OcrState.Running(doc.name, page, total)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }
            ocr = if (text == null) OcrState.Failed(doc.name) else OcrState.Done(doc.name, text)
        }
    }

    fun optimize(doc: ScanDoc, level: OptimizeLevel) {
        optimizeDoc = null
        val sizeBefore = doc.file.length()
        busyText = context.getString(R.string.optimizing)
        scope.launch {
            val store = storeFor(doc.file)
            val copy = withContext(Dispatchers.IO) {
                val target = store.newFile(context.getString(R.string.optimized_name, doc.name))
                val ok = PdfOptimizer.optimize(context.applicationContext, doc.file, target, level) { page, total ->
                    busyText = context.getString(R.string.optimizing_page, page, total)
                }
                // On ne garde la copie que si elle est vraiment plus légère
                if (ok && target.length() < sizeBefore * 0.95) {
                    target
                } else {
                    target.delete()
                    null
                }
            }
            busyText = null
            refresh()
            if (copy != null) {
                Toast.makeText(
                    context,
                    context.getString(
                        R.string.optimize_done,
                        Formatter.formatShortFileSize(context, sizeBefore),
                        Formatter.formatShortFileSize(context, copy.length()),
                    ),
                    Toast.LENGTH_LONG,
                ).show()
                openedPath = copy.absolutePath
            } else {
                toast(R.string.optimize_no_gain)
            }
        }
    }

    fun mergeSelected() {
        val files = selectedFiles()
        busyText = context.getString(R.string.merging)
        scope.launch {
            val merged = withContext(Dispatchers.IO) { docStore.merge(files) }
            busyText = null
            refresh()
            if (merged != null) {
                selection.clear()
                openedPath = merged.absolutePath
            } else {
                toast(R.string.merge_failed)
            }
        }
    }

    fun deleteSelected() {
        selectedFiles().forEach { storeFor(it).delete(it) }
        selection.clear()
        refresh()
    }

    BackHandler(enabled = opened != null) { openedPath = null }
    BackHandler(enabled = opened == null && selection.isNotEmpty()) { selection.clear() }

    if (opened == null) {
        HomeScreen(
            docs = visibleDocs,
            totalCount = currentList.size,
            tab = tab,
            onTabChange = {
                tab = it
                query = ""
                selection.clear()
            },
            query = query,
            onQueryChange = { query = it },
            sort = sort,
            onSortChange = { sort = it },
            selection = selection,
            onToggleSelect = ::toggle,
            onClearSelection = { selection.clear() },
            onShareSelected = { sharePdfs(context, selectedFiles()) },
            onMergeSelected = { confirmMerge = true },
            onDeleteSelected = { confirmDelete = true },
            onScan = ::startScan,
            onScanId = ::startIdFlow,
            onOpen = { openedPath = it.file.absolutePath },
        )
    } else {
        DocumentScreen(
            doc = opened,
            onBack = { openedPath = null },
            onShare = { sharePdfs(context, listOf(opened.file)) },
            onExtractText = { startOcr(opened) },
            onOptimize = { optimizeDoc = opened },
            onSaveAs = {
                pendingExport = opened.file
                exportLauncher.launch(opened.file.name)
            },
            onRename = { newName ->
                val renamed = storeFor(opened.file).rename(opened.file, newName)
                if (renamed != null) openedPath = renamed.absolutePath
                refresh()
            },
            onDelete = {
                storeFor(opened.file).delete(opened.file)
                openedPath = null
                refresh()
            },
        )
    }

    if (confirmDelete) {
        val count = selection.size
        ConfirmDialog(
            title = context.resources.getQuantityString(R.plurals.delete_selected_title, count, count),
            message = stringResource(R.string.delete_selected_message),
            confirmLabel = stringResource(R.string.delete),
            onConfirm = {
                confirmDelete = false
                deleteSelected()
            },
            onDismiss = { confirmDelete = false },
        )
    }

    if (confirmMerge) {
        ConfirmDialog(
            title = stringResource(R.string.merge_title),
            message = stringResource(R.string.merge_message, selection.size),
            confirmLabel = stringResource(R.string.merge),
            onConfirm = {
                confirmMerge = false
                mergeSelected()
            },
            onDismiss = { confirmMerge = false },
        )
    }

    when (idDialog) {
        IdDialog.AFTER_RECTO -> IdRectoDoneDialog(
            onScanBack = { launchIdScan(2) },
            onRectoOnly = {
                idVerso = null
                idDialog = IdDialog.OPTIONS
            },
            onCancel = { clearIdFlow() },
        )

        IdDialog.OPTIONS -> IdOptionsDialog(
            onCreate = { createIdPdf(it) },
            onCancel = { clearIdFlow() },
        )

        null -> Unit
    }

    optimizeDoc?.let { doc ->
        OptimizeDialog(
            currentSize = Formatter.formatShortFileSize(context, doc.size),
            onStart = { level -> optimize(doc, level) },
            onCancel = { optimizeDoc = null },
        )
    }

    busyText?.let { BusyDialog(it) }

    ocr?.let { state ->
        OcrDialog(
            state = state,
            onCopy = { text ->
                copyText(context, text)
                toast(R.string.text_copied)
            },
            onShare = { text -> shareText(context, text) },
            onDismiss = {
                ocrJob?.cancel()
                ocr = null
            },
        )
    }
}

/** Ouvre la feuille de partage Android avec un accès temporaire en lecture aux PDF. */
private fun sharePdfs(context: Context, files: List<File>) {
    if (files.isEmpty()) return
    val uris = ArrayList(
        files.map { FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", it) }
    )
    val send = if (uris.size == 1) {
        Intent(Intent.ACTION_SEND).apply {
            putExtra(Intent.EXTRA_STREAM, uris[0])
        }
    } else {
        Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
        }
    }
    send.type = "application/pdf"
    send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    context.startActivity(Intent.createChooser(send, null))
}

private fun copyText(context: Context, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText("", text))
}

private fun shareText(context: Context, text: String) {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(send, null))
}
