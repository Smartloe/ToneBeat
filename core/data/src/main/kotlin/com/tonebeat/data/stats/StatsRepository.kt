package com.tonebeat.data.stats

import androidx.datastore.core.DataStore
import com.tonebeat.data.schema.CompletedSessionRecord
import com.tonebeat.data.schema.DailyStatV1
import com.tonebeat.data.schema.DaySummary
import com.tonebeat.data.schema.STATS_SCHEMA_VERSION
import com.tonebeat.data.schema.StatsSummary
import com.tonebeat.data.schema.StatsV1
import com.tonebeat.data.schema.UnsupportedSchemaVersionException
import java.io.IOException
import java.time.LocalDate
import java.time.format.DateTimeParseException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch

class StatsRepository(
    private val dataStore: DataStore<StatsV1>,
    private val today: () -> LocalDate = { LocalDate.now() },
) {
    val stats: Flow<StatsV1> = dataStore.data.catch { error ->
        if (error is IOException) emit(StatsV1()) else throw error
    }

    /**
     * Records one completed session exactly once per sessionId. Throws on I/O
     * failure so the caller can keep the pending session and retry safely.
     *
     * @return true when a new record was written, false when it was a duplicate.
     */
    suspend fun recordCompleted(record: CompletedSessionRecord): Boolean {
        var written = false
        dataStore.updateData { current ->
            if (current.isSchemaTooNew) {
                throw UnsupportedSchemaVersionException(current.schemaVersion, STATS_SCHEMA_VERSION)
            }
            if (current.lastRecordedSessionId == record.sessionId) {
                written = false
                return@updateData current
            }
            written = true
            val completionDate = runCatching { LocalDate.parse(record.localDate) }
                .getOrElse { today() }
            val cutoff = completionDate.minusDays(RETENTION_DAYS - 1)
            val parsedDays = current.days.mapNotNull { day ->
                val date = parseDate(day.date) ?: return@mapNotNull null
                if (date.isBefore(cutoff)) null else date to day
            }
            val existing = parsedDays.firstOrNull { it.first == completionDate }?.second
            val updatedDay = if (existing == null) {
                DailyStatV1(
                    date = completionDate.toString(),
                    sessions = 1,
                    reps = record.totalReps,
                    compliantReps = record.compliantReps,
                    durationMs = record.durationMs,
                )
            } else {
                existing.copy(
                    sessions = existing.sessions + 1,
                    reps = existing.reps + record.totalReps,
                    compliantReps = existing.compliantReps + record.compliantReps,
                    durationMs = existing.durationMs + record.durationMs,
                )
            }
            val newDays = (parsedDays.filterNot { it.first == completionDate } + (completionDate to updatedDay))
                .sortedBy { it.first }
                .map { (date, stat) -> stat.copy(date = date.toString()) }
            current.copy(
                schemaVersion = STATS_SCHEMA_VERSION,
                lastRecordedSessionId = record.sessionId,
                days = newDays,
            )
        }
        return written
    }

    private fun parseDate(raw: String): LocalDate? = try {
        LocalDate.parse(raw)
    } catch (_: DateTimeParseException) {
        null
    }

    companion object {
        const val RETENTION_DAYS = 365L
    }
}

fun StatsV1.summarize(today: LocalDate): StatsSummary {
    val validDays = days.mapNotNull { day ->
        val date = try {
            LocalDate.parse(day.date)
        } catch (_: DateTimeParseException) {
            return@mapNotNull null
        }
        date to day
    }.toMap()

    val activeDates = validDays.filterValues { it.sessions > 0 }.keys
    var cursor = when {
        today in activeDates -> today
        today.minusDays(1) in activeDates -> today.minusDays(1)
        else -> null
    }
    var streak = 0
    while (cursor != null && cursor in activeDates) {
        streak++
        cursor = cursor.minusDays(1)
    }

    val todayStat = validDays[today]
    val lastSeven = (6L downTo 0L).map { offset ->
        val date = today.minusDays(offset)
        val stat = validDays[date]
        DaySummary(
            date = date.toString(),
            sessions = stat?.sessions ?: 0,
            reps = stat?.reps ?: 0,
            compliantReps = stat?.compliantReps ?: 0,
        )
    }
    return StatsSummary(
        todaySessions = todayStat?.sessions ?: 0,
        todayReps = todayStat?.reps ?: 0,
        todayCompliantReps = todayStat?.compliantReps ?: 0,
        currentStreak = streak,
        lastSevenDays = lastSeven,
        totalSessions = days.sumOf { it.sessions },
    )
}
