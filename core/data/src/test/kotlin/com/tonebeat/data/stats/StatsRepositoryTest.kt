package com.tonebeat.data.stats

import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import com.google.common.truth.Truth.assertThat
import com.tonebeat.data.schema.CompletedSessionRecord
import com.tonebeat.data.schema.StatsSerializer
import com.tonebeat.data.schema.StatsV1
import com.tonebeat.data.schema.statsCorruptionHandler
import java.io.File
import java.io.IOException
import java.time.LocalDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class StatsRepositoryTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun newStore(
        file: File = File(tempFolder.newFolder(), "stats.json"),
    ): DataStore<StatsV1> = DataStoreFactory.create(
        serializer = StatsSerializer,
        corruptionHandler = statsCorruptionHandler(),
        scope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
        produceFile = { file },
    )

    private fun record(
        id: String,
        date: String,
        compliant: Int = 8,
    ) = CompletedSessionRecord(
        sessionId = id,
        totalReps = 10,
        compliantReps = compliant,
        durationMs = 120_000,
        localDate = date,
    )

    @Test
    fun `completed session increments once and duplicate id is ignored`(): Unit = runBlocking {
        val repository = StatsRepository(newStore()) { LocalDate.parse("2026-12-18") }
        assertThat(repository.recordCompleted(record("s1", "2026-12-18"))).isTrue()
        assertThat(repository.recordCompleted(record("s1", "2026-12-18", compliant = 10))).isFalse()
        assertThat(repository.recordCompleted(record("s2", "2026-12-18", compliant = 10))).isTrue()

        val day = repository.stats.first().days.single()
        assertThat(day.date).isEqualTo("2026-12-18")
        assertThat(day.sessions).isEqualTo(2)
        assertThat(day.reps).isEqualTo(20)
        assertThat(day.compliantReps).isEqualTo(18)
        assertThat(day.durationMs).isEqualTo(240_000)
    }

    @Test
    fun `failed write keeps state clean and retry does not double count`(): Unit = runBlocking {
        val delegate = newStore()
        var failNext = true
        val flaky = object : DataStore<StatsV1> by delegate {
            override suspend fun updateData(transform: suspend (t: StatsV1) -> StatsV1): StatsV1 {
                if (failNext) {
                    failNext = false
                    throw IOException("disk full")
                }
                return delegate.updateData(transform)
            }
        }
        val repository = StatsRepository(flaky) { LocalDate.parse("2026-12-18") }
        val failure = runCatching { repository.recordCompleted(record("s1", "2026-12-18")) }
        assertThat(failure.exceptionOrNull()).isInstanceOf(IOException::class.java)
        assertThat(delegate.data.first().days).isEmpty()

        assertThat(repository.recordCompleted(record("s1", "2026-12-18"))).isTrue()
        val day = repository.stats.first().days.single()
        assertThat(day.sessions).isEqualTo(1)
        assertThat(day.reps).isEqualTo(10)
    }

    @Test
    fun `records are grouped by local completion date and summary reflects streak`(): Unit = runBlocking {
        val store = newStore()
        val repository = StatsRepository(store) { LocalDate.parse("2026-12-19") }
        repository.recordCompleted(record("s1", "2026-12-18"))
        repository.recordCompleted(record("s2", "2026-12-19", compliant = 10))

        val stats = store.data.first()
        assertThat(stats.days.map { it.date }).containsExactly("2026-12-18", "2026-12-19").inOrder()
        val summary = stats.summarize(LocalDate.parse("2026-12-19"))
        assertThat(summary.todaySessions).isEqualTo(1)
        assertThat(summary.todayReps).isEqualTo(10)
        assertThat(summary.todayCompliantReps).isEqualTo(10)
        assertThat(summary.currentStreak).isEqualTo(2)
        assertThat(summary.lastSevenDays).hasSize(7)
        assertThat(summary.lastSevenDays.last().date).isEqualTo("2026-12-19")
        assertThat(summary.lastSevenDays.last().sessions).isEqualTo(1)
    }

    @Test
    fun `summarize handles today missing yesterday active, gap, and empty`() {
        val stats = StatsV1(
            days = listOf(
                com.tonebeat.data.schema.DailyStatV1("2026-12-18", sessions = 1),
                com.tonebeat.data.schema.DailyStatV1("2026-12-19", sessions = 1),
                com.tonebeat.data.schema.DailyStatV1("2026-12-20", sessions = 1),
            ),
        )
        val todayEmptyButYesterdayActive = stats.summarize(LocalDate.parse("2026-12-21"))
        assertThat(todayEmptyButYesterdayActive.currentStreak).isEqualTo(3)
        assertThat(todayEmptyButYesterdayActive.todaySessions).isEqualTo(0)

        val gap = stats.summarize(LocalDate.parse("2026-12-22"))
        assertThat(gap.currentStreak).isEqualTo(0)

        val empty = StatsV1().summarize(LocalDate.parse("2026-12-22"))
        assertThat(empty.currentStreak).isEqualTo(0)
        assertThat(empty.totalSessions).isEqualTo(0)
        assertThat(empty.lastSevenDays).hasSize(7)
    }

    @Test
    fun `records older than 365 days are pruned on new completion`(): Unit = runBlocking {
        val store = newStore()
        val repository = StatsRepository(store) { LocalDate.parse("2026-12-18") }
        repository.recordCompleted(record("old", "2025-12-18"))
        assertThat(store.data.first().days).hasSize(1)

        repository.recordCompleted(record("new", "2026-12-18"))
        val days = store.data.first().days
        assertThat(days.map { it.date }).containsExactly("2026-12-18")
    }

    @Test
    fun `corrupt stats file falls back to empty stats`(): Unit = runBlocking {
        val file = File(tempFolder.newFolder(), "stats.json")
        file.writeText("{not valid json")
        val repository = StatsRepository(newStore(file))
        assertThat(repository.stats.first().days).isEmpty()
    }

    @Test
    fun `future stats schema refuses writes`(): Unit = runBlocking {
        val file = File(tempFolder.newFolder(), "stats.json")
        file.writeText("""{"schemaVersion":99,"lastRecordedSessionId":"x","days":[]}""")
        val repository = StatsRepository(newStore(file))
        assertThat(repository.stats.first().schemaVersion).isEqualTo(99)
        val failure = runCatching { repository.recordCompleted(record("s1", "2026-12-18")) }
        assertThat(failure.exceptionOrNull())
            .isInstanceOf(com.tonebeat.data.schema.UnsupportedSchemaVersionException::class.java)
    }
}
