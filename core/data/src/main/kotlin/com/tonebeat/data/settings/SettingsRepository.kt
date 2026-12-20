package com.tonebeat.data.settings

import androidx.datastore.core.DataStore
import com.tonebeat.data.schema.SettingsV1
import com.tonebeat.data.schema.UnsupportedSchemaVersionException
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

class SettingsRepository(
    private val dataStore: DataStore<SettingsV1>,
) {
    val settings: Flow<SettingsV1> = dataStore.data
        .catch { error ->
            if (error is IOException) emit(SettingsV1()) else throw error
        }
        .map { it.normalized() }

    suspend fun setSoundEnabled(enabled: Boolean) {
        update { it.copy(soundEnabled = enabled) }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        update { it.copy(hapticsEnabled = enabled) }
    }

    suspend fun setReminderEnabled(enabled: Boolean) {
        update { it.copy(reminderEnabled = enabled) }
    }

    suspend fun setReminderMinuteOfDay(minuteOfDay: Int) {
        update { it.copy(reminderMinuteOfDay = minuteOfDay.coerceIn(0, MINUTES_PER_DAY - 1)) }
    }

    suspend fun setPresetId(presetId: String) {
        update { it.copy(presetId = presetId) }
    }

    suspend fun setTrainingMode(mode: String) {
        update { it.copy(trainingMode = mode) }
    }

    private suspend fun update(transform: (SettingsV1) -> SettingsV1) {
        dataStore.updateData { current ->
            if (current.isSchemaTooNew) {
                throw UnsupportedSchemaVersionException(current.schemaVersion, SettingsV1().schemaVersion)
            }
            transform(current).copy(schemaVersion = SettingsV1().schemaVersion).normalized()
        }
    }

    private fun SettingsV1.normalized(): SettingsV1 = copy(
        reminderMinuteOfDay = reminderMinuteOfDay.coerceIn(0, MINUTES_PER_DAY - 1),
        presetId = when (presetId) {
            "beginner", "advanced" -> presetId
            else -> "beginner"
        },
        trainingMode = when (trainingMode) {
            "follow", "rhythm" -> trainingMode
            else -> "follow"
        },
    )

    companion object {
        const val MINUTES_PER_DAY = 24 * 60
    }
}
