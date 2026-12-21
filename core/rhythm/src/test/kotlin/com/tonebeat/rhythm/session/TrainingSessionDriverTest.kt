package com.tonebeat.rhythm.session

import com.google.common.truth.Truth.assertThat
import com.tonebeat.rhythm.model.TrainingEffect
import com.tonebeat.rhythm.model.TrainingPhase
import com.tonebeat.rhythm.program.TrainingPrograms
import com.tonebeat.rhythm.time.MonotonicClock
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TrainingSessionDriverTest {

    @Test
    fun `virtual time completes the 58 second program automatically`() = runTest {
        val clock = MonotonicClock { testScheduler.currentTime }
        val effects = mutableListOf<TrainingEffect>()
        val driver = TrainingSessionDriver(
            scope = this,
            clock = clock,
            newSessionId = { "session-1" },
            onEffects = { effects += it },
        )
        driver.start(TrainingPrograms.Default)
        runCurrent()
        assertThat(driver.state.value.phase).isEqualTo(TrainingPhase.LIFT)
        assertThat(driver.state.value.globalRep).isEqualTo(1)

        advanceTimeBy(300)
        runCurrent()
        assertThat(driver.state.value.phase).isEqualTo(TrainingPhase.RELEASE)

        advanceTimeBy(57_700)
        runCurrent()
        assertThat(driver.state.value.phase).isEqualTo(TrainingPhase.COMPLETE)
        assertThat(driver.state.value.globalRep).isEqualTo(50)
        assertThat(driver.state.value.completedAtMs).isEqualTo(58_000)

        val completed = effects.filterIsInstance<TrainingEffect.Completed>()
        assertThat(completed).hasSize(1)
        assertThat(completed.single().totalReps).isEqualTo(50)
        assertThat(completed.single().durationMs).isEqualTo(58_000)
        assertThat(effects.filterIsInstance<TrainingEffect.PhaseCue>()).hasSize(100)

        advanceTimeBy(500_000)
        runCurrent()
        assertThat(effects.filterIsInstance<TrainingEffect.Completed>()).hasSize(1)
        driver.close()
    }

    @Test
    fun `cancel stops timers and emits no completion or further cues`() = runTest {
        val clock = MonotonicClock { testScheduler.currentTime }
        val effects = mutableListOf<TrainingEffect>()
        val driver = TrainingSessionDriver(
            scope = this,
            clock = clock,
            newSessionId = { "s1" },
            onEffects = { effects += it },
        )
        driver.start(TrainingPrograms.Default)
        runCurrent()
        advanceTimeBy(1_200)
        runCurrent()
        assertThat(driver.state.value.phase).isEqualTo(TrainingPhase.RELEASE)
        assertThat(driver.state.value.globalRep).isEqualTo(2)

        driver.cancelSession()
        runCurrent()
        assertThat(driver.state.value.phase).isEqualTo(TrainingPhase.IDLE)
        val countAtCancel = effects.size

        advanceTimeBy(1_000_000)
        runCurrent()
        assertThat(driver.state.value.phase).isEqualTo(TrainingPhase.IDLE)
        assertThat(effects).hasSize(countAtCancel)
        assertThat(effects.none { it is TrainingEffect.Completed }).isTrue()
        driver.close()
    }

    @Test
    fun `new session after cancel starts clean and duplicate start is ignored`() = runTest {
        val clock = MonotonicClock { testScheduler.currentTime }
        val effects = mutableListOf<TrainingEffect>()
        var id = 0
        val driver = TrainingSessionDriver(
            scope = this,
            clock = clock,
            newSessionId = { "session-${++id}" },
            onEffects = { effects += it },
        )
        driver.start(TrainingPrograms.Default)
        runCurrent()
        driver.start(TrainingPrograms.Default)
        runCurrent()
        assertThat(driver.state.value.sessionId).isEqualTo("session-1")
        advanceTimeBy(2_000)
        driver.cancelSession()
        runCurrent()
        val before = effects.size

        driver.start(TrainingPrograms.Default)
        runCurrent()
        assertThat(driver.state.value.sessionId).isNotEqualTo("session-1")
        assertThat(driver.state.value.phase).isEqualTo(TrainingPhase.LIFT)
        assertThat(effects).hasSize(before + 1)
        driver.close()
    }
}
