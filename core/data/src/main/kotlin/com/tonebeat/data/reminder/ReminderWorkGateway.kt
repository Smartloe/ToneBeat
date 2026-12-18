package com.tonebeat.data.reminder

interface ReminderWorkGateway {
    fun enqueueDaily(minuteOfDay: Int, initialDelayMs: Long)

    fun cancelDaily()
}
