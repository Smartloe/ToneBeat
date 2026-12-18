package com.tonebeat.data.reminder

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.tonebeat.data.AppDataStores
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first

class DailyReminderWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        return try {
            val settings = AppDataStores.get(applicationContext).settingsRepository.settings.first()
            if (!settings.reminderEnabled) return Result.success()
            ToneBeatNotifications.showReminder(applicationContext)
            Result.success()
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            // Reminder delivery must never crash or spin retries indefinitely.
            Result.success()
        }
    }
}
