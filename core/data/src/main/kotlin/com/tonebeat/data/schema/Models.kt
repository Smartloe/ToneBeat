package com.tonebeat.data.schema

import kotlinx.serialization.Serializable

const val SETTINGS_SCHEMA_VERSION = 1
const val STATS_SCHEMA_VERSION = 1

@Serializable
data class SettingsV1(
    val schemaVersion: Int = SETTINGS_SCHEMA_VERSION,
    val soundEnabled: Boolean = false,
    val hapticsEnabled: Boolean = true,
    val reminderEnabled: Boolean = false,
    val reminderMinuteOfDay: Int = 20 * 60,
    val presetId: String = "beginner",
) {
    val isSchemaTooNew: Boolean
        get() = schemaVersion > SETTINGS_SCHEMA_VERSION
}

@Serializable
data class DailyStatV1(
    val date: String,
    val sessions: Int = 0,
    val reps: Int = 0,
    val compliantReps: Int = 0,
    val durationMs: Long = 0L,
)

@Serializable
data class StatsV1(
    val schemaVersion: Int = STATS_SCHEMA_VERSION,
    val lastRecordedSessionId: String = "",
    val days: List<DailyStatV1> = emptyList(),
) {
    val isSchemaTooNew: Boolean
        get() = schemaVersion > STATS_SCHEMA_VERSION
}

class UnsupportedSchemaVersionException(
    val foundVersion: Int,
    val supportedVersion: Int,
) : IllegalStateException(
    "Unsupported schema version $foundVersion (supported: $supportedVersion)",
)

data class CompletedSessionRecord(
    val sessionId: String,
    val totalReps: Int,
    val compliantReps: Int,
    val durationMs: Long,
    val localDate: String,
)

data class DaySummary(
    val date: String,
    val sessions: Int,
    val reps: Int,
    val compliantReps: Int,
)

data class StatsSummary(
    val todaySessions: Int,
    val todayReps: Int,
    val todayCompliantReps: Int,
    val currentStreak: Int,
    val lastSevenDays: List<DaySummary>,
    val totalSessions: Int,
)
