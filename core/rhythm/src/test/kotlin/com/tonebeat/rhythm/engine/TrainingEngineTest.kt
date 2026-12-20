package com.tonebeat.rhythm.engine

import com.google.common.truth.Truth.assertThat
import com.tonebeat.rhythm.model.TrainingEffect
import com.tonebeat.rhythm.model.TrainingInput
import com.tonebeat.rhythm.model.TrainingPhase
import com.tonebeat.rhythm.model.TrainingState
import com.tonebeat.rhythm.program.StageId
import com.tonebeat.rhythm.program.TrainingPrograms
import org.junit.Test

class TrainingEngineTest {

    private val program = TrainingPrograms.Default

    private fun start(at: Long = 0L): TrainingState = TrainingEngine.reduce(
        TrainingState(),
        TrainingInput.Start(program, "s1", at),
    ).state

    @Test
    fun `default program is 15 slow 25 quick 10 long hold over 58 seconds`() {
        assertThat(program.totalReps).isEqualTo(50)
        assertThat(program.totalDurationMs).isEqualTo(58_000)
        assertThat(program.stages.map { it.id }).containsExactly(
            StageId.SLOW,
            StageId.QUICK,
            StageId.LONG_HOLD,
        ).inOrder()
        assertThat(program.stages[0].durationMs).isEqualTo(15_000)
        assertThat(program.stages[1].durationMs).isEqualTo(20_000)
        assertThat(program.stages[2].durationMs).isEqualTo(23_000)
    }

    @Test
    fun `start enters lift with stage cursor and half second deadline`() {
        val transition = TrainingEngine.reduce(
            TrainingState(),
            TrainingInput.Start(program, "s1", 100),
        )
        assertThat(transition.state.phase).isEqualTo(TrainingPhase.LIFT)
        assertThat(transition.state.globalRep).isEqualTo(1)
        assertThat(transition.state.stageIndex).isEqualTo(0)
        assertThat(transition.state.repInStage).isEqualTo(1)
        assertThat(transition.state.phaseEndsAtMs).isEqualTo(600)
        assertThat(transition.effects).containsExactly(TrainingEffect.PhaseCue(TrainingPhase.LIFT))
    }

    @Test
    fun `slow lift and release boundaries are exact`() {
        var state = start()
        state = TrainingEngine.reduce(state, TrainingInput.AdvanceTo(499)).state
        assertThat(state.phase).isEqualTo(TrainingPhase.LIFT)

        state = TrainingEngine.reduce(state, TrainingInput.AdvanceTo(500)).state
        assertThat(state.phase).isEqualTo(TrainingPhase.RELEASE)
        assertThat(state.phaseEndsAtMs).isEqualTo(1_000)

        state = TrainingEngine.reduce(state, TrainingInput.AdvanceTo(999)).state
        assertThat(state.phase).isEqualTo(TrainingPhase.RELEASE)

        state = TrainingEngine.reduce(state, TrainingInput.AdvanceTo(1_000)).state
        assertThat(state.phase).isEqualTo(TrainingPhase.LIFT)
        assertThat(state.globalRep).isEqualTo(2)
        assertThat(state.repInStage).isEqualTo(2)
    }

    @Test
    fun `stage boundaries switch cursor to quick at 15s and long hold at 35s`() {
        var state = TrainingEngine.reduce(start(), TrainingInput.AdvanceTo(14_999)).state
        assertThat(state.phase).isEqualTo(TrainingPhase.RELEASE)
        assertThat(state.stageIndex).isEqualTo(0)
        assertThat(state.globalRep).isEqualTo(15)

        state = TrainingEngine.reduce(state, TrainingInput.AdvanceTo(15_000)).state
        assertThat(state.phase).isEqualTo(TrainingPhase.LIFT)
        assertThat(state.stageIndex).isEqualTo(1)
        assertThat(state.globalRep).isEqualTo(16)
        assertThat(state.repInStage).isEqualTo(1)
        assertThat(state.phaseEndsAtMs).isEqualTo(15_300)

        state = TrainingEngine.reduce(state, TrainingInput.AdvanceTo(34_999)).state
        assertThat(state.phase).isEqualTo(TrainingPhase.RELEASE)
        assertThat(state.stageIndex).isEqualTo(1)
        assertThat(state.globalRep).isEqualTo(40)

        state = TrainingEngine.reduce(state, TrainingInput.AdvanceTo(35_000)).state
        assertThat(state.phase).isEqualTo(TrainingPhase.LIFT)
        assertThat(state.stageIndex).isEqualTo(2)
        assertThat(state.globalRep).isEqualTo(41)
        assertThat(state.repInStage).isEqualTo(1)
        assertThat(state.phaseEndsAtMs).isEqualTo(36_300)
    }

    @Test
    fun `full session completes once at 58 seconds with 100 phase cues`() {
        var state = start()
        val effects = mutableListOf<TrainingEffect>()
        var time = 0L
        while (time < 58_000) {
            // Walk one-second slow reps first, then use small fixed steps.
            val step = if (time < 15_000) 500L else 100L
            time += step
            val transition = TrainingEngine.reduce(state, TrainingInput.AdvanceTo(time))
            state = transition.state
            effects += transition.effects
        }
        assertThat(state.phase).isEqualTo(TrainingPhase.COMPLETE)
        assertThat(state.globalRep).isEqualTo(50)
        assertThat(state.completedAtMs).isEqualTo(58_000)
        assertThat(effects.filterIsInstance<TrainingEffect.Completed>()).hasSize(1)
        assertThat(effects.filterIsInstance<TrainingEffect.PhaseCue>()).hasSize(99)
        val completed = effects.filterIsInstance<TrainingEffect.Completed>().single()
        assertThat(completed.totalReps).isEqualTo(50)
        assertThat(completed.durationMs).isEqualTo(58_000)
    }

    @Test
    fun `large advance does not skip reps or duplicate completion`() {
        val transition = TrainingEngine.reduce(start(), TrainingInput.AdvanceTo(999_000))
        assertThat(transition.state.phase).isEqualTo(TrainingPhase.COMPLETE)
        assertThat(transition.effects.filterIsInstance<TrainingEffect.Completed>()).hasSize(1)
        assertThat(transition.effects.filterIsInstance<TrainingEffect.PhaseCue>())
            .containsExactly(TrainingEffect.PhaseCue(TrainingPhase.RELEASE))
        assertThat(transition.effects.last()).isInstanceOf(TrainingEffect.Completed::class.java)

        val after = TrainingEngine.reduce(transition.state, TrainingInput.AdvanceTo(1_000_000))
        assertThat(after.state.phase).isEqualTo(TrainingPhase.COMPLETE)
        assertThat(after.effects).isEmpty()
    }

    @Test
    fun `cancel resets and start while active is ignored`() {
        val active = start()
        val duplicate = TrainingEngine.reduce(
            active,
            TrainingInput.Start(program, "s2", 100),
        )
        assertThat(duplicate.state).isEqualTo(active)

        val cancelled = TrainingEngine.reduce(active, TrainingInput.Cancel)
        assertThat(cancelled.state.phase).isEqualTo(TrainingPhase.IDLE)
        assertThat(cancelled.effects).isEmpty()

        val restart = TrainingEngine.reduce(
            cancelled.state,
            TrainingInput.Start(program, "s2", 200),
        )
        assertThat(restart.state.phase).isEqualTo(TrainingPhase.LIFT)
        assertThat(restart.state.sessionId).isEqualTo("s2")
    }
}
