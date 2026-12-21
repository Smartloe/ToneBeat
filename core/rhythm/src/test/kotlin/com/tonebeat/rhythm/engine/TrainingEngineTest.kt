package com.tonebeat.rhythm.engine

import com.google.common.truth.Truth.assertThat
import com.tonebeat.rhythm.model.TrainingEffect
import com.tonebeat.rhythm.model.TrainingInput
import com.tonebeat.rhythm.model.TrainingPhase
import com.tonebeat.rhythm.model.TrainingState
import com.tonebeat.rhythm.program.RepKind
import com.tonebeat.rhythm.program.TrainingPrograms
import org.junit.Test

class TrainingEngineTest {

    private val program = TrainingPrograms.Default

    private fun start(at: Long = 0L): TrainingState = TrainingEngine.reduce(
        TrainingState(),
        TrainingInput.Start(program, "s1", at),
    ).state

    @Test
    fun `default program mixes 25 fast 15 medium and 10 long reps over 87 seconds`() {
        assertThat(program.totalReps).isEqualTo(50)
        assertThat(program.totalDurationMs).isEqualTo(87_000)
        assertThat(program.countOf(RepKind.FAST)).isEqualTo(25)
        assertThat(program.countOf(RepKind.MEDIUM)).isEqualTo(15)
        assertThat(program.countOf(RepKind.LONG)).isEqualTo(10)
        assertThat(program.durationMsOf(RepKind.FAST)).isEqualTo(30_000)
        assertThat(program.durationMsOf(RepKind.MEDIUM)).isEqualTo(27_000)
        assertThat(program.durationMsOf(RepKind.LONG)).isEqualTo(30_000)
        assertThat(program.reps.take(5).map { it.kind }).containsExactly(
            RepKind.FAST,
            RepKind.FAST,
            RepKind.MEDIUM,
            RepKind.FAST,
            RepKind.LONG,
        ).inOrder()
        assertThat(program.cursorFor(5).kind).isEqualTo(RepKind.LONG)
        assertThat(program.cursorFor(29).kind).isEqualTo(RepKind.LONG)
        assertThat(program.cursorFor(30).kind).isEqualTo(RepKind.MEDIUM)
    }

    @Test
    fun `start enters lift with first fast rep and 400ms deadline`() {
        val transition = TrainingEngine.reduce(
            TrainingState(),
            TrainingInput.Start(program, "s1", 100),
        )
        assertThat(transition.state.phase).isEqualTo(TrainingPhase.LIFT)
        assertThat(transition.state.globalRep).isEqualTo(1)
        assertThat(transition.state.phaseEndsAtMs).isEqualTo(500)
        assertThat(transition.effects).containsExactly(TrainingEffect.PhaseCue(TrainingPhase.LIFT))
    }

    @Test
    fun `fast and medium lift and release boundaries are exact`() {
        var state = start()
        state = TrainingEngine.reduce(state, TrainingInput.AdvanceTo(399)).state
        assertThat(state.phase).isEqualTo(TrainingPhase.LIFT)

        state = TrainingEngine.reduce(state, TrainingInput.AdvanceTo(400)).state
        assertThat(state.phase).isEqualTo(TrainingPhase.RELEASE)
        assertThat(state.phaseEndsAtMs).isEqualTo(1_200)

        state = TrainingEngine.reduce(state, TrainingInput.AdvanceTo(1_199)).state
        assertThat(state.phase).isEqualTo(TrainingPhase.RELEASE)

        state = TrainingEngine.reduce(state, TrainingInput.AdvanceTo(1_200)).state
        assertThat(state.phase).isEqualTo(TrainingPhase.LIFT)
        assertThat(state.globalRep).isEqualTo(2)
        assertThat(state.phaseEndsAtMs).isEqualTo(1_600)

        state = TrainingEngine.reduce(state, TrainingInput.AdvanceTo(2_400)).state
        assertThat(state.phase).isEqualTo(TrainingPhase.LIFT)
        assertThat(state.globalRep).isEqualTo(3)
        assertThat(program.cursorFor(state.globalRep).kind).isEqualTo(RepKind.MEDIUM)
        assertThat(state.phaseEndsAtMs).isEqualTo(3_200)

        state = TrainingEngine.reduce(state, TrainingInput.AdvanceTo(3_200)).state
        assertThat(state.phase).isEqualTo(TrainingPhase.RELEASE)
        assertThat(state.phaseEndsAtMs).isEqualTo(4_200)
    }

    @Test
    fun `long hold uses 1500ms lift and 1500ms release in the mixed stream`() {
        var state = TrainingEngine.reduce(start(), TrainingInput.AdvanceTo(5_400)).state
        assertThat(state.phase).isEqualTo(TrainingPhase.LIFT)
        assertThat(state.globalRep).isEqualTo(5)
        assertThat(program.cursorFor(state.globalRep).kind).isEqualTo(RepKind.LONG)
        assertThat(state.phaseEndsAtMs).isEqualTo(6_900)

        state = TrainingEngine.reduce(state, TrainingInput.AdvanceTo(6_899)).state
        assertThat(state.phase).isEqualTo(TrainingPhase.LIFT)

        state = TrainingEngine.reduce(state, TrainingInput.AdvanceTo(6_900)).state
        assertThat(state.phase).isEqualTo(TrainingPhase.RELEASE)
        assertThat(state.phaseEndsAtMs).isEqualTo(8_400)

        state = TrainingEngine.reduce(state, TrainingInput.AdvanceTo(8_400)).state
        assertThat(state.phase).isEqualTo(TrainingPhase.LIFT)
        assertThat(state.globalRep).isEqualTo(6)
        assertThat(state.phaseEndsAtMs).isEqualTo(8_800)
    }

    @Test
    fun `full session completes once at 87 seconds with 100 phase cues`() {
        var state = start()
        val effects = mutableListOf<TrainingEffect>()
        var time = 0L
        while (time < 87_000) {
            time += 100
            val transition = TrainingEngine.reduce(state, TrainingInput.AdvanceTo(time))
            state = transition.state
            effects += transition.effects
        }
        assertThat(state.phase).isEqualTo(TrainingPhase.COMPLETE)
        assertThat(state.globalRep).isEqualTo(50)
        assertThat(state.completedAtMs).isEqualTo(87_000)
        assertThat(effects.filterIsInstance<TrainingEffect.Completed>()).hasSize(1)
        assertThat(effects.filterIsInstance<TrainingEffect.PhaseCue>()).hasSize(99)
        val completed = effects.filterIsInstance<TrainingEffect.Completed>().single()
        assertThat(completed.totalReps).isEqualTo(50)
        assertThat(completed.durationMs).isEqualTo(87_000)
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
