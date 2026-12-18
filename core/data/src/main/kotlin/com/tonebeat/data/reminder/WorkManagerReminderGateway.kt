package com.tonebeat.data.reminder

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

class WorkManagerReminderGateway(
    context: Context,
) : ReminderWorkGateway {
    private val workManager = WorkManager.getInstance(context.applicationContext)

    override fun enqueueDaily(minuteOfDay: Int, initialDelayMs: Long) {
        val request = PeriodicWorkRequestBuilder<DailyReminderWorker>(
            REMINDER_INTERVAL_HOURS,
            TimeUnit.HOURS,
            REMINDER_FLEX_HOURS,
            TimeUnit.HOURS,
        )
            .setInitialDelay(initialDelayMs.coerceAtLeast(0L), TimeUnit.MILLISECONDS)
            .addTag(REMINDER_WORK_TAG)
            .build()
        workManager.enqueueUniquePeriodicWork(
            REMINDER_WORK_NAME,
            ExistingPeriodicWorkPolicy.REPLACE,
            request,
        )
    }

    override fun cancelDaily() {
        workManager.cancelUniqueWork(REMINDER_WORK_NAME)
    }

    companion object {
        const val REMINDER_WORK_NAME = "tonebeat-daily-reminder"
        const val REMINDER_WORK_TAG = "reminder"
        const val REMINDER_INTERVAL_HOURS = 24L
        const val REMINDER_FLEX_HOURS = 1L
    }
}
