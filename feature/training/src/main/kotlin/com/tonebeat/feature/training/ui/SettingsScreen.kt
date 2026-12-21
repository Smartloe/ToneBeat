package com.tonebeat.feature.training.ui

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
            .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 28.dp),
    ) {
        Text(
            text = stringResource(R.string.settings_title),
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.onBackground,
        )
        if (uiState.settingsWriteFailed) {
            Spacer(Modifier.height(12.dp))
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                shape = RectangleShape,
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
                checked = settings.hapticsEnabled,
                onCheckedChange = onHapticsEnabledChange,
            )
            HorizontalDivider(
                modifier = Modifier.padding(start = 16.dp),
                color = MaterialTheme.colorScheme.outlineVariant,
            )
            SettingSwitchRow(
                title = stringResource(R.string.settings_sound_title),
                checked = settings.soundEnabled,
                onCheckedChange = onSoundEnabledChange,
            )
        }

        Spacer(Modifier.height(20.dp))
        SectionCard(title = stringResource(R.string.settings_reminder_section)) {
            SettingSwitchRow(
                title = stringResource(R.string.settings_reminder_title),
                checked = settings.reminderEnabled,
                onCheckedChange = ::onReminderToggle,
            )
            HorizontalDivider(
                modifier = Modifier.padding(start = 16.dp),
                color = MaterialTheme.colorScheme.outlineVariant,
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 8.dp, top = 2.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.settings_reminder_time_label),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                TextButton(shape = RectangleShape, onClick = { showTimePicker = true }) {
                    Text(
                        text = formatMinuteOfDay(settings.reminderMinuteOfDay),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            Text(
                text = stringResource(R.string.settings_reminder_time_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 10.dp),
            )
            ReminderNoticeContent(
                notice = uiState.reminderNotice,
                onOpenSystemSettings = {
                    openNotificationSettings(context)
                },
            )
        }

        Spacer(Modifier.height(20.dp))
        SectionCard(title = stringResource(R.string.settings_update_section)) {
            UpdateSection(
                update = uiState.update,
                appVersionName = uiState.appVersionName,
                onCheckForUpdate = onCheckForUpdate,
                onShowUpdatePrompt = onShowUpdatePrompt,
            )
        }

        Spacer(Modifier.height(20.dp))
        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
            Text(
                text = stringResource(R.string.settings_disclaimer),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.settings_local_only),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.settings_version_format, uiState.appVersionName),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    if (showTimePicker) {
        val pickerState = rememberTimePickerState(
            initialHour = settings.reminderMinuteOfDay / 60,
            initialMinute = settings.reminderMinuteOfDay % 60,
            is24Hour = true,
        )
        AlertDialog(shape = RectangleShape, 
            onDismissRequest = { showTimePicker = false },
            title = { Text(stringResource(R.string.dialog_time_title)) },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    TimePicker(state = pickerState)
                }
            },
            confirmButton = {
                TextButton(shape = RectangleShape, 
                    onClick = {
                        showTimePicker = false
                        onReminderTimeChange(pickerState.hour * 60 + pickerState.minute)
                    },
                ) {
                    Text(stringResource(R.string.dialog_ok))
                }
            },
            dismissButton = {
                TextButton(shape = RectangleShape, onClick = { showTimePicker = false }) {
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
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 16.dp, bottom = 6.dp),
        )
        Surface(
            shape = RectangleShape,
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(vertical = 4.dp)) {
                content()
            }
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = MaterialTheme.colorScheme.primary,
                checkedBorderColor = MaterialTheme.colorScheme.primary,
                uncheckedThumbColor = Color.White,
                uncheckedTrackColor = MaterialTheme.colorScheme.outlineVariant,
                uncheckedBorderColor = MaterialTheme.colorScheme.outlineVariant,
            ),
        )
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
        shape = RectangleShape,
        color = if (isPermission) MaterialTheme.colorScheme.errorContainer else Color.Transparent,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 8.dp),
    ) {
        Column(modifier = Modifier.padding(horizontal = if (isPermission) 14.dp else 0.dp, vertical = 8.dp)) {
            Text(
                text = stringResource(textRes),
                style = MaterialTheme.typography.bodySmall,
                color = color,
            )
            if (isPermission) {
                TextButton(shape = RectangleShape, 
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
    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
    val phase = update.phase
    val status = when (phase) {
        UpdatePhase.IDLE -> stringResource(
            R.string.settings_update_idle_format,
            appVersionName,
        )
        UpdatePhase.CHECKING -> stringResource(R.string.settings_update_checking)
        UpdatePhase.UP_TO_DATE -> stringResource(R.string.settings_update_up_to_date)
        UpdatePhase.AVAILABLE -> stringResource(
            R.string.settings_update_available_format,
            update.info?.tagName.orEmpty(),
        )
        UpdatePhase.DOWNLOADING -> stringResource(
            R.string.settings_update_downloading_format,
            update.progress,
        )
        UpdatePhase.READY_TO_INSTALL -> stringResource(R.string.settings_update_ready)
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
    val buttonText = stringResource(
        when {
            phase == UpdatePhase.AVAILABLE -> R.string.update_view
            phase == UpdatePhase.READY_TO_INSTALL -> R.string.update_install
            busy -> R.string.update_please_wait
            else -> R.string.update_check
        },
    )
    val buttonModifier = Modifier
        .fillMaxWidth()
        .height(48.dp)
    val buttonShape = RectangleShape
    if (canShowPrompt) {
        Button(
            onClick = onShowUpdatePrompt,
            enabled = !busy,
            modifier = buttonModifier,
            shape = buttonShape,
        ) {
            Text(buttonText, style = MaterialTheme.typography.titleMedium)
        }
    } else {
        TextButton(shape = RectangleShape, 
            onClick = onCheckForUpdate,
            enabled = !busy,
            modifier = buttonModifier,
        ) {
            Text(buttonText, style = MaterialTheme.typography.titleMedium)
        }
    }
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
