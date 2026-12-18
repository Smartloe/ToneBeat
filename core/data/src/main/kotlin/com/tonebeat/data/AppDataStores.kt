package com.tonebeat.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import com.tonebeat.data.reminder.ReminderScheduler
import com.tonebeat.data.reminder.WorkManagerReminderGateway
import com.tonebeat.data.schema.SettingsV1
import com.tonebeat.data.schema.StatsV1
import com.tonebeat.data.schema.settingsCorruptionHandler
import com.tonebeat.data.schema.statsCorruptionHandler
import com.tonebeat.data.settings.SettingsRepository
import com.tonebeat.data.stats.StatsRepository
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * Process-wide owner of the two typed DataStore files. Both files are private
 * app storage; cloud backup is disabled in the manifest.
 */
class AppDataStores private constructor(context: Context) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val dataDir = File(appContext.filesDir, "tonebeat").apply { mkdirs() }

    val settingsStore: DataStore<SettingsV1> = DataStoreFactory.create(
        serializer = com.tonebeat.data.schema.SettingsSerializer,
        corruptionHandler = settingsCorruptionHandler(),
        scope = scope,
        produceFile = { File(dataDir, "settings.json") },
    )

    val statsStore: DataStore<StatsV1> = DataStoreFactory.create(
        serializer = com.tonebeat.data.schema.StatsSerializer,
        corruptionHandler = statsCorruptionHandler(),
        scope = scope,
        produceFile = { File(dataDir, "stats.json") },
    )

    val settingsRepository = SettingsRepository(settingsStore)
    val statsRepository = StatsRepository(statsStore)
    val reminderGateway: WorkManagerReminderGateway = WorkManagerReminderGateway(appContext)
    val reminderScheduler = ReminderScheduler(
        settingsRepository = settingsRepository,
        gateway = reminderGateway,
        hasNotificationPermission = { com.tonebeat.data.reminder.NotificationPermission.canPost(appContext) },
    )

    companion object {
        @Volatile
        private var instance: AppDataStores? = null

        fun get(context: Context): AppDataStores =
            instance ?: synchronized(this) {
                instance ?: AppDataStores(context).also { instance = it }
            }
    }
}
