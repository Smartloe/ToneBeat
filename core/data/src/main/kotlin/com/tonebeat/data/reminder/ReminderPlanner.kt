package com.tonebeat.data.reminder

import java.time.Duration
import java.time.LocalTime
import java.time.ZonedDateTime

object ReminderPlanner {
    const val MINUTES_PER_DAY = 24 * 60

    /**
     * Delay from [now] to the next occurrence of [minuteOfDay] in the same
     * zone. If the time is now or already passed, the next day is used.
     */
    fun delayUntilNext(minuteOfDay: Int, now: ZonedDateTime): Long {
        val minute = minuteOfDay.coerceIn(0, MINUTES_PER_DAY - 1)
        val time = LocalTime.of(minute / 60, minute % 60)
        var target = now.with(time)
        if (!target.isAfter(now)) {
            target = now.plusDays(1).with(time)
        }
        return Duration.between(now, target).toMillis().coerceAtLeast(0L)
    }
}
