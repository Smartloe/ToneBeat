package com.tonebeat.rhythm.engine

import com.google.common.truth.Truth.assertThat
import com.tonebeat.rhythm.model.TrainingEffect
import com.tonebeat.rhythm.model.TrainingInput
import com.tonebeat.rhythm.model.TrainingPhase
import com.tonebeat.rhythm.model.TrainingPreset
import com.tonebeat.rhythm.model.TrainingState
import com.tonebeat.rhythm.model.TrainingTransition
import org.junit.Test

class TrainingEngineTest {

    private val preset = TrainingPreset.Beginner

    private fun start(at: Long = 0L) = TrainingEngine.reduce(
        TrainingState(),
        TrainingInput.Start(preset, "s1", at),
    ).state

    private fun apply(state: TrainingState, input: TrainingInput): TrainingTransition =
        TrainingEngine.reduce(state, input)

    @Test
    fun `presets match product defaults`() {
        assertThat(preset.contractMs).isEqualTo(3_000)
        assertThat(preset.holdMs).isEqualTo(3_000)
        assertThat(preset.relaxMs).isEqualTo(6_000)
        assertThat(preset.reps).isEqualTo(10)

        val advanced = TrainingPreset.Advanced
        assertThat(advanced.contractMs).isEqualTo(4_000)
        assertThat(advanced.holdMs).isEqualTo(4_000)
        assertThat(advanced.relaxMs).isEqualTo(8_000)
        assertThat(advanced.reps).isEqualTo(10)
    }

    @Test
    fun `start enters contract and schedules first deadline`() {
        val transition = apply(TrainingState(), TrainingInput.Start(preset, "s1", 100))
        assertThat(transition.state.phase).isEqualTo(TrainingPhase.CONTRACT)
        assertThat(transition.state.repIndex).isEqualTo(1)
        assertThat(transition.state.phaseStartedAtMs).isEqualTo(100)
        assertThat(transition.state.phaseEndsAtMs).isEqualTo(3_100)
        assertThat(transition.effects).containsExactly(TrainingEffect.PhaseCue(TrainingPhase.CONTRACT))
    }

    @Test
    fun `phase boundaries are exact and do not fire one millisecond early`() {
        var state = start()
        state = apply(state, TrainingInput.AdvanceTo(2_999)).state
        assertThat(state.phase).isEqualTo(TrainingPhase.CONTRACT)

        state = apply(state, TrainingInput.AdvanceTo(3_000)).state
        assertThat(state.phase).isEqualTo(TrainingPhase.HOLD)
        assertThat(state.phaseEndsAtMs).isEqualTo(6_000)

        state = apply(state, TrainingInput.AdvanceTo(5_999)).state
        assertThat(state.phase).isEqualTo(TrainingPhase.HOLD)

        state = apply(state, TrainingInput.AdvanceTo(6_000)).state
        assertThat(state.phase).isEqualTo(TrainingPhase.RELAX)
        assertThat(state.phaseEndsAtMs).isEqualTo(12_000)

        state = apply(state, TrainingInput.AdvanceTo(11_999)).state
        assertThat(state.phase).isEqualTo(TrainingPhase.RELAX)

        val transition = apply(state, TrainingInput.AdvanceTo(12_000))
        assertThat(transition.state.phase).isEqualTo(TrainingPhase.CONTRACT)
        assertThat(transition.state.repIndex).isEqualTo(2)
        assertThat(transition.effects).containsExactly(TrainingEffect.PhaseCue(TrainingPhase.CONTRACT))
    }

    @Test
    fun `phases advance automatically through ten reps without input`() {
        var state = start()
        val effects = mutableListOf<TrainingEffect>()
        repeat(10) { index ->
            val cycleStart = index * 12_000L
            state = apply(state, TrainingInput.AdvanceTo(cycleStart + 3_000)).also {
                effects += it.effects
            }.state
            assertThat(state.phase).isEqualTo(TrainingPhase.HOLD)

            state = apply(state, TrainingInput.AdvanceTo(cycleStart + 6_000)).also {
                effects += it.effects
            }.state
            assertThat(state.phase).isEqualTo(TrainingPhase.RELAX)

            state = apply(state, TrainingInput.AdvanceTo(cycleStart + 12_000)).also {
                effects += it.effects
            }.state
            if (index < 9) {
                assertThat(state.phase).isEqualTo(TrainingPhase.CONTRACT)
                assertThat(state.repIndex).isEqualTo(index + 2)
            }
        }

        assertThat(state.phase).isEqualTo(TrainingPhase.COMPLETE)
        assertThat(state.repIndex).isEqualTo(10)
        assertThat(state.completedAtMs).isEqualTo(120_000)
        // 10 x (hold + relax) + 9 x next contract; the initial contract cue is
        // emitted by Start(), outside this loop.
        assertThat(effects.filterIsInstance<TrainingEffect.PhaseCue>()).hasSize(29)
        val completed = effects.filterIsInstance<TrainingEffect.Completed>()
        assertThat(completed).hasSize(1)
        assertThat(completed.single().sessionId).isEqualTo("s1")
        assertThat(completed.single().totalReps).isEqualTo(10)
        assertThat(completed.single().durationMs).isEqualTo(120_000)

        val after = apply(state, TrainingInput.AdvanceTo(500_000))
        assertThat(after.state.phase).isEqualTo(TrainingPhase.COMPLETE)
        assertThat(after.effects).isEmpty()
    }

    @Test
    fun `advance across multiple phases does not skip reps or burst cues`() {
        val transition = apply(start(), TrainingInput.AdvanceTo(12_500))
        assertThat(transition.state.phase).isEqualTo(TrainingPhase.CONTRACT)
        assertThat(transition.state.repIndex).isEqualTo(2)
        assertThat(transition.effects)
            .containsExactly(TrainingEffect.PhaseCue(TrainingPhase.CONTRACT))
    }

    @Test
    fun `advance far past the end completes once with cue before completion`() {
        val transition = apply(start(), TrainingInput.AdvanceTo(999_000))
        assertThat(transition.state.phase).isEqualTo(TrainingPhase.COMPLETE)
        assertThat(transition.effects.filterIsInstance<TrainingEffect.Completed>()).hasSize(1)
        assertThat(transition.effects.filterIsInstance<TrainingEffect.PhaseCue>())
            .containsExactly(TrainingEffect.PhaseCue(TrainingPhase.RELAX))
        assertThat(transition.effects.last()).isInstanceOf(TrainingEffect.Completed::class.java)
    }

    @Test
    fun `start while active is ignored and cancel never completes`() {
        val active = start()
        val duplicate = apply(active, TrainingInput.Start(TrainingPreset.Advanced, "s2", 1_000))
        assertThat(duplicate.state).isEqualTo(active)
        assertThat(duplicate.effects).isEmpty()

        val cancelled = apply(active, TrainingInput.Cancel)
        assertThat(cancelled.state.phase).isEqualTo(TrainingPhase.IDLE)
        assertThat(cancelled.state.sessionId).isNull()
        assertThat(cancelled.effects).isEmpty()

        val restarted = apply(
            cancelled.state,
            TrainingInput.Start(TrainingPreset.Advanced, "s2", 2_000),
        )
        assertThat(restarted.state.phase).isEqualTo(TrainingPhase.CONTRACT)
        assertThat(restarted.state.preset).isEqualTo(TrainingPreset.Advanced)
    }

    @Test
    fun `cancel while idle is a no-op and new session can start from complete`() {
        val idle = TrainingState()
        assertThat(apply(idle, TrainingInput.Cancel).state).isEqualTo(idle)

        val complete = apply(start(), TrainingInput.AdvanceTo(200_000)).state
        assertThat(complete.phase).isEqualTo(TrainingPhase.COMPLETE)
        val next = apply(
            complete,
            TrainingInput.Start(TrainingPreset.Advanced, "s2", 201_000),
        ).state
        assertThat(next.phase).isEqualTo(TrainingPhase.CONTRACT)
        assertThat(next.sessionId).isEqualTo("s2")
        assertThat(next.repIndex).isEqualTo(1)
        assertThat(next.completedAtMs).isNull()
    }
}
