package com.tonebeat.feature.training.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.tonebeat.feature.training.R
import com.tonebeat.feature.training.UpdatePhase
import com.tonebeat.feature.training.UpdateUiState

@Composable
fun UpdatePrompt(
    update: UpdateUiState,
    appVersionName: String,
    onDownload: () -> Unit,
    onDismiss: () -> Unit,
) {
    if (update.promptDismissed) return
    val context = LocalContext.current
    var showPermissionDialog by remember { mutableStateOf(false) }
    var showInstallError by remember { mutableStateOf(false) }

    when (update.phase) {
        UpdatePhase.AVAILABLE -> {
            val info = update.info ?: return
            AlertDialog(shape = RectangleShape, 
                onDismissRequest = onDismiss,
                title = {
                    Text(stringResource(R.string.update_available_title, info.tagName))
                },
                text = {
                    Column {
                        Text(
                            text = stringResource(R.string.update_current_version_format, appVersionName),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        val notes = info.notes.trim().take(4000)
                        if (notes.isNotEmpty()) {
                            Spacer(Modifier.height(8.dp))
                            MarkdownNotes(
                                markdown = notes,
                                modifier = Modifier
                                    .heightIn(max = 250.dp)
                                    .verticalScroll(rememberScrollState()),
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = stringResource(R.string.update_source_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                confirmButton = {
                    TextButton(shape = RectangleShape, onClick = onDownload) {
                        Text(stringResource(R.string.update_download))
                    }
                },
                dismissButton = {
                    TextButton(shape = RectangleShape, onClick = onDismiss) {
                        Text(stringResource(R.string.update_later))
                    }
                },
            )
        }

        UpdatePhase.DOWNLOADING -> {
            AlertDialog(shape = RectangleShape, 
                onDismissRequest = {},
                title = { Text(stringResource(R.string.update_downloading_title)) },
                text = {
                    Column {
                        LinearProgressIndicator(
                            progress = { update.progress.coerceIn(0, 100) / 100f },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "${update.progress}%",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                confirmButton = {},
            )
        }

        UpdatePhase.READY_TO_INSTALL -> {
            AlertDialog(shape = RectangleShape, 
                onDismissRequest = onDismiss,
                title = { Text(stringResource(R.string.update_ready_title)) },
                text = { Text(stringResource(R.string.update_ready_body)) },
                confirmButton = {
                    TextButton(shape = RectangleShape, 
                        onClick = {
                            when (installApk(context, update.apkFile)) {
                                ApkInstallOutcome.STARTED -> onDismiss()
                                ApkInstallOutcome.NEED_PERMISSION -> showPermissionDialog = true
                                ApkInstallOutcome.UNAVAILABLE -> showInstallError = true
                            }
                        },
                    ) {
                        Text(stringResource(R.string.update_install))
                    }
                },
                dismissButton = {
                    TextButton(shape = RectangleShape, onClick = onDismiss) {
                        Text(stringResource(R.string.update_later))
                    }
                },
            )
        }

        else -> Unit
    }

    if (showPermissionDialog) {
        AlertDialog(shape = RectangleShape, 
            onDismissRequest = { showPermissionDialog = false },
            title = { Text(stringResource(R.string.update_permission_title)) },
            text = { Text(stringResource(R.string.update_permission_body)) },
            confirmButton = {
                TextButton(shape = RectangleShape, 
                    onClick = {
                        showPermissionDialog = false
                        openUnknownSourcesSettings(context)
                    },
                ) {
                    Text(stringResource(R.string.update_open_settings))
                }
            },
            dismissButton = {
                TextButton(shape = RectangleShape, onClick = { showPermissionDialog = false }) {
                    Text(stringResource(R.string.update_cancel))
                }
            },
        )
    }

    if (showInstallError) {
        AlertDialog(shape = RectangleShape, 
            onDismissRequest = { showInstallError = false },
            title = { Text(stringResource(R.string.update_install_failed_title)) },
            text = { Text(stringResource(R.string.update_install_failed_body)) },
            confirmButton = {
                TextButton(shape = RectangleShape, onClick = { showInstallError = false }) {
                    Text(stringResource(R.string.update_ok))
                }
            },
        )
    }
}
