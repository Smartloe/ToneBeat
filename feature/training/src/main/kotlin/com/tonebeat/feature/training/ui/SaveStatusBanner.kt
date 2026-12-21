package com.tonebeat.feature.training.ui

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.tonebeat.feature.training.R
import com.tonebeat.feature.training.ToneBeatUiState

@Composable
fun SaveStatusBanner(
    uiState: ToneBeatUiState,
    onRetrySave: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (!uiState.saveFailed && !uiState.hasPendingSave) return
    val failed = uiState.saveFailed
    val shape = RectangleShape
    val container = if (failed) {
        MaterialTheme.colorScheme.errorContainer
    } else {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
    }
    val content = if (failed) {
        MaterialTheme.colorScheme.onErrorContainer
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(
        color = container,
        contentColor = content,
        shape = shape,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(
                    if (failed) R.string.save_failed_message else R.string.save_pending_message,
                ),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f),
            )
            if (failed) {
                Spacer(Modifier.width(4.dp))
                TextButton(shape = RectangleShape, onClick = onRetrySave) {
                    Text(stringResource(R.string.retry))
                }
            }
        }
    }
}
