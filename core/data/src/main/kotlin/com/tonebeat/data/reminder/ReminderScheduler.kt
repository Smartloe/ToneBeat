package com.tonebeat.data.reminder

import androidx.datastore.core.DataStore
import com.tonebeat.data.schema.SettingsV1
import com.tonebeat.data.settings.SettingsRepository
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlinx.coroutines.flow.first

sealed interface ReminderActionResult {
    data object Scheduled : ReminderActionResult

    data object Disabled : ReminderActionResult

    data object PermissionRequired : ReminderActionResult
}

/**
 * Coordinates the reminder preference with WorkManager. Work is only enqueued
 * when the preference is on and notification permission is actually granted.
 */
@Suppress("DEPRECATION")
class ReminderScheduler(
    private val settingsRepository: SettingsRepository,
    private val gateway: ReminderWorkGateway,
    private val hasNotificationPermission: () -> Boolean,
    private val now: () -> ZonedDateTime = { ZonedDateTime.now() },
    private val zoneId: () -> ZoneId = { ZoneId.systemDefault() },
) {
    /**
     * Call once when the app starts. An already enabled, permitted reminder is
     * left alone so its existing WorkManager schedule is not pushed forward.
     * A revoked permission is reflected by turning the toggle off.
     */
    suspend fun onAppStart() {
        val settings = settingsRepository.settings.first()
        if (!settings.reminderEnabled) {
            gateway.cancelDaily()
            return
        }
        if (!hasNotificationPermission()) {
            settingsRepository.setReminderEnabled(false)
            gateway.cancelDaily()
        }
    }

    suspend fun setEnabled(enabled: Boolean): ReminderActionResult {
        if (!enabled) {
            settingsRepository.setReminderEnabled(false)
            gateway.cancelDaily()
            return ReminderActionResult.Disabled
        }
        if (!hasNotificationPermission()) {
            settingsRepository.setReminderEnabled(false)
            gateway.cancelDaily()
            return ReminderActionResult.PermissionRequired
        }
        settingsRepository.setReminderEnabled(true)
        schedule(settingsRepository.settings.first().reminderMinuteOfDay)
        return ReminderActionResult.Scheduled
    }

    suspend fun setMinuteOfDay(minuteOfDay: Int): ReminderActionResult {
        settingsRepository.setReminderMinuteOfDay(minuteOfDay)
        val settings = settingsRepository.settings.first()
        if (!settings.reminderEnabled) return ReminderActionResult.Disabled
        if (!hasNotificationPermission()) {
            settingsRepository.setReminderEnabled(false)
            gateway.cancelDaily()
            return ReminderActionResult.PermissionRequired
        }
        schedule(settings.reminderMinuteOfDay)
        return ReminderActionResult.Scheduled
    }

    private fun schedule(minuteOfDay: Int) {
        val current = now().withZoneSameInstant(zoneId())
        val delay = ReminderPlanner.delayUntilNext(minuteOfDay, current)
        gateway.enqueueDaily(minuteOfDay, delay)
    }
}
