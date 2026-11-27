package com.simplescan.pdf.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.simplescan.pdf.OptimizeLevel
import com.simplescan.pdf.R

/** Boîte de confirmation : un titre, un message, un bouton d'action et « Annuler ». */
@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(confirmLabel) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/** Après le scan du recto : scanner le verso, ou terminer avec le recto seul. */
@Composable
fun IdRectoDoneDialog(
    onScanBack: () -> Unit,
    onRectoOnly: () -> Unit,
    onCancel: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(stringResource(R.string.id_recto_done_title)) },
        text = { Text(stringResource(R.string.id_recto_done_message)) },
        confirmButton = {
            TextButton(onClick = onScanBack) { Text(stringResource(R.string.id_scan_back)) }
        },
        dismissButton = {
            TextButton(onClick = onRectoOnly) { Text(stringResource(R.string.id_recto_only)) }
        },
    )
}

/** Dernière étape : texte de filigrane facultatif, puis création du PDF. */
@Composable
fun IdOptionsDialog(
    onCreate: (String) -> Unit,
    onCancel: () -> Unit,
) {
    var watermark by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(stringResource(R.string.id_options_title)) },
        text = {
            Column {
                OutlinedTextField(
                    value = watermark,
                    onValueChange = { watermark = it.take(60) },
                    label = { Text(stringResource(R.string.id_watermark_label)) },
                    placeholder = { Text(stringResource(R.string.id_watermark_hint)) },
                    singleLine = true,
                )
                Text(
                    stringResource(R.string.id_watermark_help),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 12.dp),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onCreate(watermark) }) { Text(stringResource(R.string.id_create)) }
        },
        dismissButton = {
            TextButton(onClick = onCancel) { Text(stringResource(R.string.cancel)) }
        },
    )
}

/** Choix du niveau de réduction de la taille d'un PDF. */
@Composable
fun OptimizeDialog(
    currentSize: String,
    onStart: (OptimizeLevel) -> Unit,
    onCancel: () -> Unit,
) {
    var level by remember { mutableStateOf(OptimizeLevel.BALANCED) }
    val options = listOf(
        Triple(OptimizeLevel.HIGH, R.string.optimize_high, R.string.optimize_high_desc),
        Triple(OptimizeLevel.BALANCED, R.string.optimize_balanced, R.string.optimize_balanced_desc),
        Triple(OptimizeLevel.COMPACT, R.string.optimize_compact, R.string.optimize_compact_desc),
    )
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(stringResource(R.string.optimize_title)) },
        text = {
            Column {
                Text(
                    stringResource(R.string.optimize_current, currentSize),
                    style = MaterialTheme.typography.bodyMedium,
                )
                options.forEach { (value, label, description) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .selectable(
                                selected = level == value,
                                onClick = { level = value },
                                role = Role.RadioButton,
                            )
                            .padding(top = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = level == value, onClick = null)
                        Column(Modifier.padding(start = 12.dp)) {
                            Text(stringResource(label), style = MaterialTheme.typography.bodyLarge)
                            Text(
                                stringResource(description),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                Text(
                    stringResource(R.string.optimize_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 16.dp),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onStart(level) }) { Text(stringResource(R.string.optimize_start)) }
        },
        dismissButton = {
            TextButton(onClick = onCancel) { Text(stringResource(R.string.cancel)) }
        },
    )
}

/** Boîte d'attente qu'on ne peut pas fermer, pendant une opération courte. */
@Composable
fun BusyDialog(text: String) {
    AlertDialog(
        onDismissRequest = {},
        confirmButton = {},
        text = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(modifier = Modifier.size(32.dp))
                Spacer(Modifier.width(16.dp))
                Text(text)
            }
        },
    )
}
