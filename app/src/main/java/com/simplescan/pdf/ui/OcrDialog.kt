package com.simplescan.pdf.ui

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.simplescan.pdf.R

/** État de la lecture du texte d'un document. */
sealed interface OcrState {
    val title: String

    data class Running(override val title: String, val page: Int, val total: Int) : OcrState
    data class Done(override val title: String, val text: String) : OcrState
    data class Failed(override val title: String) : OcrState
}

@Composable
fun OcrDialog(
    state: OcrState,
    onCopy: (String) -> Unit,
    onShare: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val title = stringResource(R.string.ocr_title, state.title)

    when (state) {
        is OcrState.Running -> AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(title) },
            text = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(modifier = Modifier.size(32.dp))
                    Spacer(Modifier.width(16.dp))
                    Text(
                        if (state.page == 0) {
                            stringResource(R.string.ocr_starting)
                        } else {
                            stringResource(R.string.ocr_running, state.page, state.total)
                        }
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
            },
        )

        is OcrState.Failed -> AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(title) },
            text = { Text(stringResource(R.string.ocr_failed)) },
            confirmButton = {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) }
            },
        )

        is OcrState.Done -> if (state.text.isBlank()) {
            AlertDialog(
                onDismissRequest = onDismiss,
                title = { Text(title) },
                text = { Text(stringResource(R.string.ocr_empty)) },
                confirmButton = {
                    TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) }
                },
            )
        } else {
            AlertDialog(
                onDismissRequest = onDismiss,
                title = { Text(title) },
                text = {
                    SelectionContainer {
                        Text(
                            state.text,
                            modifier = Modifier
                                .heightIn(max = 360.dp)
                                .verticalScroll(rememberScrollState()),
                        )
                    }
                },
                confirmButton = {
                    Row {
                        TextButton(onClick = { onShare(state.text) }) {
                            Text(stringResource(R.string.share))
                        }
                        TextButton(onClick = { onCopy(state.text) }) {
                            Text(stringResource(R.string.copy))
                        }
                    }
                },
                dismissButton = {
                    TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) }
                },
            )
        }
    }
}
