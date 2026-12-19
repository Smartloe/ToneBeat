package com.tonebeat.feature.training.ui

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tonebeat.data.reminder.NotificationPermission
import com.tonebeat.feature.training.R
import com.tonebeat.feature.training.ReminderNotice
import com.tonebeat.feature.training.ToneBeatUiState
import com.tonebeat.feature.training.UpdateFailure
import com.tonebeat.feature.training.UpdatePhase
import com.tonebeat.feature.training.UpdateUiState
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    uiState: ToneBeatUiState,
    onHapticsEnabledChange: (Boolean) -> Unit,
    onSoundEnabledChange: (Boolean) -> Unit,
    onReminderEnabledChange: (Boolean) -> Unit,
    onReminderTimeChange: (Int) -> Unit,
    onCheckForUpdate: () -> Unit,
    onShowUpdatePrompt: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val settings = uiState.settings
    var showTimePicker by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { _ ->
        // The scheduler re-checks the real permission state. A denial yields
        // PermissionRequired and keeps the toggle off without nagging again.
        onReminderEnabledChange(true)
    }

    fun onReminderToggle(enabled: Boolean) {
        if (!enabled) {
            onReminderEnabledChange(false)
            return
        }
        val needsRuntimePermission = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
        if (needsRuntimePermission && !NotificationPermission.canPost(context)) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            onReminderEnabledChange(true)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 24.dp, end = 24.dp, top = 18.dp, bottom = 28.dp),
    ) {
        Text(
            text = stringResource(R.string.settings_title),
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        if (uiState.settingsWriteFailed) {
            Spacer(Modifier.height(12.dp))
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = stringResource(R.string.settings_update_failed),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(14.dp),
                )
            }
        }
        Spacer(Modifier.height(16.dp))

        SectionCard(title = stringResource(R.string.settings_sound_section)) {
            SettingSwitchRow(
                title = stringResource(R.string.settings_haptics_title),
                summary = stringResource(R.string.settings_haptics_summary),
                checked = settings.hapticsEnabled,
                onCheckedChange = onHapticsEnabledChange,
            )
            HorizontalDivider(
                modifier = Modifier.padding(vertical = 4.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
            )
            SettingSwitchRow(
                title = stringResource(R.string.settings_sound_title),
                summary = stringResource(R.string.settings_sound_summary),
                checked = settings.soundEnabled,
                onCheckedChange = onSoundEnabledChange,
            )
        }

        Spacer(Modifier.height(14.dp))
        SectionCard(title = stringResource(R.string.settings_reminder_section)) {
            SettingSwitchRow(
                title = stringResource(R.string.settings_reminder_title),
                summary = stringResource(R.string.settings_reminder_summary),
                checked = settings.reminderEnabled,
                onCheckedChange = ::onReminderToggle,
            )
            HorizontalDivider(
                modifier = Modifier.padding(vertical = 4.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.settings_reminder_time_label),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.settings_reminder_time_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TextButton(
                    onClick = { showTimePicker = true },
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)),
                ) {
                    Text(
                        text = formatMinuteOfDay(settings.reminderMinuteOfDay),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
            ReminderNoticeContent(
                notice = uiState.reminderNotice,
                onOpenSystemSettings = {
                    openNotificationSettings(context)
                },
            )
        }

        Spacer(Modifier.height(14.dp))
        SectionCard(title = stringResource(R.string.settings_update_section)) {
            UpdateSection(
                update = uiState.update,
                appVersionName = uiState.appVersionName,
                onCheckForUpdate = onCheckForUpdate,
                onShowUpdatePrompt = onShowUpdatePrompt,
            )
        }

        Spacer(Modifier.height(14.dp))
        SectionCard(title = stringResource(R.string.settings_about_section)) {
            Text(
                text = stringResource(R.string.settings_disclaimer),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = MaterialTheme.typography.bodyMedium.lineHeight * 1.15f,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = stringResource(R.string.settings_local_only),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = stringResource(R.string.settings_version_format, uiState.appVersionName),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
            )
        }
    }

    if (showTimePicker) {
        val pickerState = rememberTimePickerState(
            initialHour = settings.reminderMinuteOfDay / 60,
            initialMinute = settings.reminderMinuteOfDay % 60,
            is24Hour = true,
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text(stringResource(R.string.dialog_time_title)) },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    TimePicker(state = pickerState)
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showTimePicker = false
                        onReminderTimeChange(pickerState.hour * 60 + pickerState.minute)
                    },
                ) {
                    Text(stringResource(R.string.dialog_ok))
                }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) {
                    Text(stringResource(R.string.dialog_cancel))
                }
            },
        )
    }
}

@Composable
private fun SectionCard(
    title: String,
    content: @Composable () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(MaterialTheme.colorScheme.secondary),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Spacer(Modifier.height(6.dp))
            content()
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    summary: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = summary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun ReminderNoticeContent(
    notice: ReminderNotice,
    onOpenSystemSettings: () -> Unit,
) {
    val (textRes, color) = when (notice) {
        ReminderNotice.NONE -> return
        ReminderNotice.PERMISSION_REQUIRED ->
            R.string.settings_reminder_permission_needed to MaterialTheme.colorScheme.onErrorContainer

        ReminderNotice.SCHEDULED ->
            R.string.settings_reminder_scheduled to MaterialTheme.colorScheme.onSurfaceVariant

        ReminderNotice.DISABLED ->
            R.string.settings_reminder_disabled to MaterialTheme.colorScheme.onSurfaceVariant

        ReminderNotice.UPDATE_FAILED ->
            R.string.settings_update_failed to MaterialTheme.colorScheme.error
    }
    val isPermission = notice == ReminderNotice.PERMISSION_REQUIRED
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (isPermission) MaterialTheme.colorScheme.errorContainer else Color.Transparent,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
    ) {
        Column(modifier = Modifier.padding(horizontal = if (isPermission) 14.dp else 0.dp, vertical = 8.dp)) {
            Text(
                text = stringResource(textRes),
                style = MaterialTheme.typography.bodySmall,
                color = color,
            )
            if (isPermission) {
                TextButton(
                    onClick = onOpenSystemSettings,
                    modifier = Modifier.padding(top = 0.dp),
                ) {
                    Text(stringResource(R.string.settings_open_system_settings))
                }
            }
        }
    }
}

@Composable
private fun UpdateSection(
    update: UpdateUiState,
    appVersionName: String,
    onCheckForUpdate: () -> Unit,
    onShowUpdatePrompt: () -> Unit,
) {
    val phase = update.phase
    val status = when (phase) {
        UpdatePhase.IDLE -> stringResource(R.string.settings_update_idle)
        UpdatePhase.CHECKING -> stringResource(R.string.settings_update_checking)
        UpdatePhase.UP_TO_DATE -> stringResource(
            R.string.settings_update_up_to_date_format,
            appVersionName,
        )
        UpdatePhase.AVAILABLE -> stringResource(
            R.string.settings_update_available_format,
            update.info?.tagName.orEmpty(),
        )
        UpdatePhase.DOWNLOADING -> stringResource(
            R.string.settings_update_downloading_format,
            update.progress,
        )
        UpdatePhase.READY_TO_INSTALL -> stringResource(
            R.string.settings_update_ready_format,
            update.info?.tagName.orEmpty(),
        )
        UpdatePhase.FAILED -> stringResource(
            if (update.failure == UpdateFailure.DOWNLOAD_FAILED) {
                R.string.settings_update_download_failed
            } else {
                R.string.settings_update_check_failed
            },
        )
    }
    Text(
        text = status,
        style = MaterialTheme.typography.bodyMedium,
        color = if (phase == UpdatePhase.FAILED) {
            MaterialTheme.colorScheme.error
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
    )
    if (phase == UpdatePhase.DOWNLOADING) {
        Spacer(Modifier.height(10.dp))
        LinearProgressIndicator(
            progress = { update.progress.coerceIn(0, 100) / 100f },
            modifier = Modifier.fillMaxWidth(),
        )
    }
    Spacer(Modifier.height(12.dp))
    val canShowPrompt = phase == UpdatePhase.AVAILABLE || phase == UpdatePhase.READY_TO_INSTALL
    val busy = phase == UpdatePhase.CHECKING || phase == UpdatePhase.DOWNLOADING
    OutlinedButton(
        onClick = {
            if (canShowPrompt) onShowUpdatePrompt() else onCheckForUpdate()
        },
        enabled = !busy,
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp),
        shape = RoundedCornerShape(16.dp),
    ) {
        Text(
            text = stringResource(
                when {
                    phase == UpdatePhase.AVAILABLE -> R.string.update_view
                    phase == UpdatePhase.READY_TO_INSTALL -> R.string.update_install
                    busy -> R.string.update_please_wait
                    else -> R.string.update_check
                },
            ),
        )
    }
}

private fun formatMinuteOfDay(minuteOfDay: Int): String {
    val safe = minuteOfDay.coerceIn(0, 24 * 60 - 1)
    return String.format(Locale.getDefault(), "%02d:%02d", safe / 60, safe % 60)
}

private fun openNotificationSettings(context: android.content.Context) {
    runCatching {
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}
