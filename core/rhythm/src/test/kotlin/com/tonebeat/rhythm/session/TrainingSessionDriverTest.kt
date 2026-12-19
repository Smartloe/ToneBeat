package com.tonebeat.rhythm.session

import com.google.common.truth.Truth.assertThat
import com.tonebeat.rhythm.model.TrainingEffect
import com.tonebeat.rhythm.model.TrainingPhase
import com.tonebeat.rhythm.model.TrainingPreset
import com.tonebeat.rhythm.time.MonotonicClock
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TrainingSessionDriverTest {

    @Test
    fun `virtual time completes a full session without any input`() = runTest {
        val clock = MonotonicClock { testScheduler.currentTime }
        val effects = mutableListOf<TrainingEffect>()
        val driver = TrainingSessionDriver(
            scope = this,
            clock = clock,
            newSessionId = { "session-1" },
            onEffects = { effects += it },
        )
        driver.start(TrainingPreset.Beginner)
        runCurrent()
        assertThat(driver.state.value.phase).isEqualTo(TrainingPhase.CONTRACT)

        advanceTimeBy(3_000)
        runCurrent()
        assertThat(driver.state.value.phase).isEqualTo(TrainingPhase.HOLD)

        advanceTimeBy(3_000)
        runCurrent()
        assertThat(driver.state.value.phase).isEqualTo(TrainingPhase.RELAX)

        advanceTimeBy(114_000)
        runCurrent()
        assertThat(driver.state.value.phase).isEqualTo(TrainingPhase.COMPLETE)
        assertThat(driver.state.value.repIndex).isEqualTo(10)
        assertThat(driver.state.value.completedAtMs).isEqualTo(120_000)

        val completed = effects.filterIsInstance<TrainingEffect.Completed>()
        assertThat(completed).hasSize(1)
        assertThat(completed.single().sessionId).isEqualTo("session-1")
        assertThat(completed.single().totalReps).isEqualTo(10)
        assertThat(completed.single().durationMs).isEqualTo(120_000)
        assertThat(effects.filterIsInstance<TrainingEffect.PhaseCue>()).hasSize(30)

        advanceTimeBy(500_000)
        runCurrent()
        assertThat(effects.filterIsInstance<TrainingEffect.Completed>()).hasSize(1)
        driver.close()
    }

    @Test
    fun `cancel stops all timers and emits no completion afterwards`() = runTest {
        val clock = MonotonicClock { testScheduler.currentTime }
        val effects = mutableListOf<TrainingEffect>()
        val driver = TrainingSessionDriver(
            scope = this,
            clock = clock,
            newSessionId = { "s1" },
            onEffects = { effects += it },
        )
        driver.start(TrainingPreset.Beginner)
        runCurrent()
        advanceTimeBy(4_000)
        runCurrent()
        assertThat(driver.state.value.phase).isEqualTo(TrainingPhase.HOLD)

        driver.cancelSession()
        runCurrent()
        assertThat(driver.state.value.phase).isEqualTo(TrainingPhase.IDLE)
        val effectCountAtCancel = effects.size

        advanceTimeBy(1_000_000)
        runCurrent()
        assertThat(driver.state.value.phase).isEqualTo(TrainingPhase.IDLE)
        assertThat(effects).hasSize(effectCountAtCancel)
        assertThat(effects.none { it is TrainingEffect.Completed }).isTrue()
        driver.close()
    }

    @Test
    fun `new session after cancel starts clean`() = runTest {
        val clock = MonotonicClock { testScheduler.currentTime }
        val effects = mutableListOf<TrainingEffect>()
        var id = 0
        val driver = TrainingSessionDriver(
            scope = this,
            clock = clock,
            newSessionId = { "session-${++id}" },
            onEffects = { effects += it },
        )
        driver.start(TrainingPreset.Beginner)
        runCurrent()
        advanceTimeBy(5_000)
        driver.cancelSession()
        runCurrent()
        val before = effects.size

        driver.start(TrainingPreset.Advanced)
        runCurrent()
        assertThat(driver.state.value.sessionId).isEqualTo("session-2")
        assertThat(driver.state.value.preset).isEqualTo(TrainingPreset.Advanced)
        assertThat(driver.state.value.phase).isEqualTo(TrainingPhase.CONTRACT)
        assertThat(effects).hasSize(before + 1)
        driver.close()
    }

    @Test
    fun `duplicate start while active is ignored and close leaves no running timer`() = runTest {
        val clock = MonotonicClock { testScheduler.currentTime }
        val effects = mutableListOf<TrainingEffect>()
        var id = 0
        val driver = TrainingSessionDriver(
            scope = this,
            clock = clock,
            newSessionId = { "session-${++id}" },
            onEffects = { effects += it },
        )
        driver.start(TrainingPreset.Beginner)
        runCurrent()
        driver.start(TrainingPreset.Advanced)
        runCurrent()
        assertThat(driver.state.value.sessionId).isEqualTo("session-1")
        assertThat(driver.state.value.preset).isEqualTo(TrainingPreset.Beginner)

        driver.close()
        runCurrent()
        val count = effects.size
        advanceTimeBy(1_000_000)
        runCurrent()
        assertThat(effects).hasSize(count)
    }
}
