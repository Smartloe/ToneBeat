package com.tonebeat.data.reminder

import androidx.datastore.core.DataStoreFactory
import com.google.common.truth.Truth.assertThat
import com.tonebeat.data.schema.SettingsSerializer
import com.tonebeat.data.schema.settingsCorruptionHandler
import com.tonebeat.data.settings.SettingsRepository
import java.io.File
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ReminderTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    private val zone = ZoneId.of("Asia/Shanghai")
    private val tenAm = ZonedDateTime.of(2026, 12, 18, 10, 0, 0, 0, zone)

    @Test
    fun `delay planner picks later today, tomorrow, and next day on exact time`() {
        assertThat(ReminderPlanner.delayUntilNext(20 * 60, tenAm)).isEqualTo(10 * 3_600_000L)
        assertThat(ReminderPlanner.delayUntilNext(9 * 60, tenAm)).isEqualTo(23 * 3_600_000L)
        assertThat(ReminderPlanner.delayUntilNext(10 * 60, tenAm)).isEqualTo(24 * 3_600_000L)
        assertThat(ReminderPlanner.delayUntilNext(20 * 60, tenAm.plusMinutes(30)))
            .isEqualTo(9 * 3_600_000L + 30 * 60_000L)
        assertThat(ReminderPlanner.delayUntilNext(99_999, tenAm))
            .isEqualTo(ReminderPlanner.delayUntilNext(1439, tenAm))
    }

    private class FakeGateway : ReminderWorkGateway {
        val enqueued = mutableListOf<Pair<Int, Long>>()
        var cancelCount = 0
        override fun enqueueDaily(minuteOfDay: Int, initialDelayMs: Long) {
            enqueued += minuteOfDay to initialDelayMs
        }

        override fun cancelDaily() {
            cancelCount++
        }
    }

    private fun repository(): SettingsRepository = SettingsRepository(
        DataStoreFactory.create(
            serializer = SettingsSerializer,
            corruptionHandler = settingsCorruptionHandler(),
            scope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
            produceFile = { File(tempFolder.newFolder(), "settings.json") },
        ),
    )

    @Test
    fun `no permission never schedules and keeps toggle off`(): Unit = runBlocking {
        val repo = repository()
        val gateway = FakeGateway()
        val scheduler = ReminderScheduler(repo, gateway, { false }, { tenAm }, { zone })
        assertThat(scheduler.setEnabled(true)).isEqualTo(ReminderActionResult.PermissionRequired)
        assertThat(repo.settings.first().reminderEnabled).isFalse()
        assertThat(gateway.enqueued).isEmpty()
        assertThat(gateway.cancelCount).isGreaterThan(0)
    }

    @Test
    fun `enable schedules next occurrence and changing time reschedules`(): Unit = runBlocking {
        val repo = repository()
        val gateway = FakeGateway()
        val scheduler = ReminderScheduler(repo, gateway, { true }, { tenAm }, { zone })
        assertThat(scheduler.setEnabled(true)).isEqualTo(ReminderActionResult.Scheduled)
        assertThat(repo.settings.first().reminderEnabled).isTrue()
        assertThat(gateway.enqueued).containsExactly(1200 to 10 * 3_600_000L)

        assertThat(scheduler.setMinuteOfDay(21 * 60)).isEqualTo(ReminderActionResult.Scheduled)
        assertThat(repo.settings.first().reminderMinuteOfDay).isEqualTo(1260)
        assertThat(gateway.enqueued.last()).isEqualTo(1260 to 11 * 3_600_000L)
    }

    @Test
    fun `disable cancels work and disabling an already disabled reminder is harmless`(): Unit = runBlocking {
        val repo = repository()
        val gateway = FakeGateway()
        val scheduler = ReminderScheduler(repo, gateway, { true }, { tenAm }, { zone })
        scheduler.setEnabled(true)
        val enqueueCount = gateway.enqueued.size

        assertThat(scheduler.setEnabled(false)).isEqualTo(ReminderActionResult.Disabled)
        assertThat(repo.settings.first().reminderEnabled).isFalse()
        assertThat(gateway.cancelCount).isEqualTo(1)
        assertThat(gateway.enqueued).hasSize(enqueueCount)

        scheduler.setEnabled(false)
        assertThat(gateway.cancelCount).isEqualTo(2)
    }

    @Test
    fun `launch reconciliation keeps enabled schedule and turns off revoked permission`(): Unit = runBlocking {
        val repo = repository()
        val gateway = FakeGateway()
        var permitted = true
        val scheduler = ReminderScheduler(repo, gateway, { permitted }, { tenAm }, { zone })
        scheduler.setEnabled(true)
        val enqueueCount = gateway.enqueued.size

        scheduler.onAppStart()
        assertThat(gateway.enqueued).hasSize(enqueueCount)
        assertThat(repo.settings.first().reminderEnabled).isTrue()

        permitted = false
        scheduler.onAppStart()
        assertThat(repo.settings.first().reminderEnabled).isFalse()
        assertThat(gateway.cancelCount).isGreaterThan(0)
    }
}
