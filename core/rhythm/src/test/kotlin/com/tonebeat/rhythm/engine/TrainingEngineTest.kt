package com.tonebeat.rhythm.engine

import com.google.common.truth.Truth.assertThat
import com.tonebeat.rhythm.model.TrainingEffect
import com.tonebeat.rhythm.model.TrainingFeedback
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

    private fun driveCompliantRep(
        state: TrainingState,
        cycleStart: Long,
    ): TrainingTransition {
        var current = state
        var effects = emptyList<TrainingEffect>()
        fun apply(input: TrainingInput) {
            val t = TrainingEngine.reduce(current, input)
            current = t.state
            effects = effects + t.effects
        }
        apply(TrainingInput.PointerDown(cycleStart + 200))
        apply(TrainingInput.AdvanceTo(cycleStart + 3_000))
        apply(TrainingInput.AdvanceTo(cycleStart + 6_000))
        apply(TrainingInput.PointerUp(cycleStart + 6_500))
        apply(TrainingInput.AdvanceTo(cycleStart + 12_000))
        return TrainingTransition(current, effects)
    }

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
        val transition = TrainingEngine.reduce(
            TrainingState(),
            TrainingInput.Start(preset, "s1", 100),
        )
        assertThat(transition.state.phase).isEqualTo(TrainingPhase.CONTRACT)
        assertThat(transition.state.repIndex).isEqualTo(1)
        assertThat(transition.state.phaseEndsAtMs).isEqualTo(3_100)
        assertThat(transition.effects).containsExactly(TrainingEffect.PhaseCue(TrainingPhase.CONTRACT))
    }

    @Test
    fun `phase boundaries are exact and do not fire one millisecond early`() {
        var state = start()
        state = TrainingEngine.reduce(state, TrainingInput.AdvanceTo(2_999)).state
        assertThat(state.phase).isEqualTo(TrainingPhase.CONTRACT)

        state = TrainingEngine.reduce(state, TrainingInput.AdvanceTo(3_000)).state
        assertThat(state.phase).isEqualTo(TrainingPhase.HOLD)

        state = TrainingEngine.reduce(state, TrainingInput.AdvanceTo(5_999)).state
        assertThat(state.phase).isEqualTo(TrainingPhase.HOLD)

        state = TrainingEngine.reduce(state, TrainingInput.AdvanceTo(6_000)).state
        assertThat(state.phase).isEqualTo(TrainingPhase.RELAX)

        state = TrainingEngine.reduce(state, TrainingInput.AdvanceTo(11_999)).state
        assertThat(state.phase).isEqualTo(TrainingPhase.RELAX)

        val transition = TrainingEngine.reduce(state, TrainingInput.AdvanceTo(12_000))
        assertThat(transition.state.phase).isEqualTo(TrainingPhase.CONTRACT)
        assertThat(transition.state.repIndex).isEqualTo(2)
        assertThat(transition.state.outcomes).containsExactly(
            com.tonebeat.rhythm.model.RepOutcome(1, false),
        )
    }

    @Test
    fun `full compliant session completes after ten reps with duration`() {
        var state = start()
        val effects = mutableListOf<TrainingEffect>()
        repeat(10) { index ->
            val result = driveCompliantRep(state, index * 12_000L)
            state = result.state
            effects += result.effects
        }

        assertThat(state.phase).isEqualTo(TrainingPhase.COMPLETE)
        assertThat(state.outcomes).hasSize(10)
        assertThat(state.outcomes.all { it.compliant }).isTrue()
        assertThat(state.compliantCount).isEqualTo(10)

        val completed = effects.filterIsInstance<TrainingEffect.Completed>()
        assertThat(completed).hasSize(1)
        assertThat(completed.single().compliantReps).isEqualTo(10)
        assertThat(completed.single().totalReps).isEqualTo(10)
        assertThat(completed.single().durationMs).isEqualTo(120_000)

        val afterExtraAdvance = TrainingEngine.reduce(state, TrainingInput.AdvanceTo(500_000))
        assertThat(afterExtraAdvance.state.phase).isEqualTo(TrainingPhase.COMPLETE)
        assertThat(afterExtraAdvance.effects).isEmpty()
    }

    @Test
    fun `advance across multiple phases does not skip reps or burst cues`() {
        val transition = TrainingEngine.reduce(start(), TrainingInput.AdvanceTo(12_500))
        assertThat(transition.state.phase).isEqualTo(TrainingPhase.CONTRACT)
        assertThat(transition.state.repIndex).isEqualTo(2)
        assertThat(transition.state.outcomes).hasSize(1)
        assertThat(transition.effects.filterIsInstance<TrainingEffect.PhaseCue>())
            .containsExactly(TrainingEffect.PhaseCue(TrainingPhase.CONTRACT))
        assertThat(transition.effects.filterIsInstance<TrainingEffect.RepEvaluated>())
            .containsExactly(TrainingEffect.RepEvaluated(1, false))
    }

    @Test
    fun `advance far past the end completes only once`() {
        val transition = TrainingEngine.reduce(start(), TrainingInput.AdvanceTo(999_000))
        assertThat(transition.state.phase).isEqualTo(TrainingPhase.COMPLETE)
        assertThat(transition.state.outcomes).hasSize(10)
        assertThat(transition.effects.filterIsInstance<TrainingEffect.Completed>()).hasSize(1)
        assertThat(transition.effects.filterIsInstance<TrainingEffect.PhaseCue>())
            .containsExactly(TrainingEffect.PhaseCue(TrainingPhase.RELAX))
        assertThat(transition.effects.last()).isInstanceOf(TrainingEffect.Completed::class.java)
    }

    @Test
    fun `tap under 350 ms is rejected and does not count`() {
        var state = start()
        state = TrainingEngine.reduce(state, TrainingInput.PointerDown(500)).state
        val transition = TrainingEngine.reduce(state, TrainingInput.PointerUp(849))
        assertThat(transition.state.feedback).isEqualTo(TrainingFeedback.TAP_TOO_SHORT)
        assertThat(transition.effects).contains(TrainingEffect.TapTooShort)
        assertThat(transition.state.downDuringContract).isFalse()

        val finished = TrainingEngine.reduce(transition.state, TrainingInput.AdvanceTo(12_000)).state
        assertThat(finished.outcomes.single().compliant).isFalse()
    }

    @Test
    fun `350 ms press is not classified as a tap`() {
        var state = start()
        state = TrainingEngine.reduce(state, TrainingInput.PointerDown(500)).state
        val transition = TrainingEngine.reduce(state, TrainingInput.PointerUp(850))
        assertThat(transition.state.feedback).isEqualTo(TrainingFeedback.EARLY_RELEASE)
        assertThat(transition.effects).contains(TrainingEffect.EarlyRelease)
        assertThat(transition.effects).doesNotContain(TrainingEffect.TapTooShort)
    }

    @Test
    fun `releasing during hold never counts even if pressed again`() {
        var state = start()
        state = TrainingEngine.reduce(state, TrainingInput.PointerDown(500)).state
        state = TrainingEngine.reduce(state, TrainingInput.AdvanceTo(3_000)).state
        val released = TrainingEngine.reduce(state, TrainingInput.PointerUp(4_000))
        assertThat(released.effects).contains(TrainingEffect.EarlyRelease)
        assertThat(released.state.feedback).isEqualTo(TrainingFeedback.EARLY_RELEASE)

        // Pressing again inside Hold must not restore the broken attempt.
        state = TrainingEngine.reduce(released.state, TrainingInput.PointerDown(4_500)).state
        state = TrainingEngine.reduce(state, TrainingInput.AdvanceTo(6_000)).state
        assertThat(state.phase).isEqualTo(TrainingPhase.RELAX)
        assertThat(state.holdSatisfied).isFalse()
        state = TrainingEngine.reduce(state, TrainingInput.PointerUp(6_500)).state
        state = TrainingEngine.reduce(state, TrainingInput.AdvanceTo(12_000)).state
        assertThat(state.outcomes.single().compliant).isFalse()
    }

    @Test
    fun `release during relax marks the rep compliant`() {
        var state = start()
        state = TrainingEngine.reduce(state, TrainingInput.PointerDown(500)).state
        state = TrainingEngine.reduce(state, TrainingInput.AdvanceTo(6_000)).state
        assertThat(state.holdSatisfied).isTrue()
        val released = TrainingEngine.reduce(state, TrainingInput.PointerUp(6_500))
        assertThat(released.state.releasedInRelax).isTrue()
        assertThat(released.state.feedback).isEqualTo(TrainingFeedback.RELEASED_ON_TIME)

        state = TrainingEngine.reduce(released.state, TrainingInput.AdvanceTo(12_000)).state
        assertThat(state.outcomes.single().compliant).isTrue()
    }

    @Test
    fun `holding through relax does not count and requires a fresh press next rep`() {
        var state = start()
        state = TrainingEngine.reduce(state, TrainingInput.PointerDown(500)).state
        state = TrainingEngine.reduce(state, TrainingInput.AdvanceTo(12_000)).state
        assertThat(state.outcomes.single().compliant).isFalse()
        assertThat(state.phase).isEqualTo(TrainingPhase.CONTRACT)
        assertThat(state.pointerDown).isTrue()
        assertThat(state.downDuringContract).isFalse()

        // Still held from the previous rep: new Down events are ignored, and a
        // release inside the new Contract cannot retroactively qualify.
        state = TrainingEngine.reduce(state, TrainingInput.PointerDown(12_100)).state
        assertThat(state.downDuringContract).isFalse()
        state = TrainingEngine.reduce(state, TrainingInput.PointerUp(12_500)).state
        assertThat(state.downDuringContract).isFalse()
        state = TrainingEngine.reduce(state, TrainingInput.AdvanceTo(24_000)).state
        assertThat(state.outcomes[1].compliant).isFalse()
    }

    @Test
    fun `system pointer cancel in relax is not a valid release`() {
        var state = start()
        state = TrainingEngine.reduce(state, TrainingInput.PointerDown(500)).state
        state = TrainingEngine.reduce(state, TrainingInput.AdvanceTo(6_000)).state
        val cancelled = TrainingEngine.reduce(state, TrainingInput.PointerCancel(6_500))
        assertThat(cancelled.state.pointerDown).isFalse()
        assertThat(cancelled.state.releasedInRelax).isFalse()
        assertThat(cancelled.effects).contains(TrainingEffect.EarlyRelease)

        state = TrainingEngine.reduce(cancelled.state, TrainingInput.AdvanceTo(12_000)).state
        assertThat(state.outcomes.single().compliant).isFalse()
    }

    @Test
    fun `no press or pressing only during hold does not count`() {
        var state = start()
        state = TrainingEngine.reduce(state, TrainingInput.AdvanceTo(3_000)).state
        state = TrainingEngine.reduce(state, TrainingInput.PointerDown(4_000)).state
        state = TrainingEngine.reduce(state, TrainingInput.AdvanceTo(6_000)).state
        assertThat(state.holdSatisfied).isFalse()
        state = TrainingEngine.reduce(state, TrainingInput.PointerUp(7_000)).state
        state = TrainingEngine.reduce(state, TrainingInput.AdvanceTo(12_000)).state
        assertThat(state.outcomes.single().compliant).isFalse()
    }

    @Test
    fun `second pointer down is ignored while primary is held`() {
        var state = start()
        state = TrainingEngine.reduce(state, TrainingInput.PointerDown(500)).state
        val second = TrainingEngine.reduce(state, TrainingInput.PointerDown(800))
        assertThat(second.state.downAtMs).isEqualTo(500)
        assertThat(second.effects).isEmpty()
    }

    @Test
    fun `events exactly on a boundary are applied after the phase transition`() {
        var state = start()
        state = TrainingEngine.reduce(state, TrainingInput.PointerDown(2_500)).state
        // At 3_000 the Contract has ended; the still-held pointer was pressed
        // during Contract so Hold still qualifies.
        state = TrainingEngine.reduce(state, TrainingInput.AdvanceTo(3_000)).state
        assertThat(state.phase).isEqualTo(TrainingPhase.HOLD)
        assertThat(state.downDuringContract).isTrue()

        val boundaryUp = TrainingEngine.reduce(state, TrainingInput.PointerUp(3_000))
        assertThat(boundaryUp.state.phase).isEqualTo(TrainingPhase.HOLD)
        assertThat(boundaryUp.state.feedback).isEqualTo(TrainingFeedback.EARLY_RELEASE)
    }

    @Test
    fun `start while active is ignored and cancel never completes`() {
        val active = start()
        val duplicate = TrainingEngine.reduce(
            active,
            TrainingInput.Start(TrainingPreset.Advanced, "s2", 1_000),
        )
        assertThat(duplicate.state).isEqualTo(active)
        assertThat(duplicate.effects).isEmpty()

        val cancelled = TrainingEngine.reduce(active, TrainingInput.Cancel)
        assertThat(cancelled.state.phase).isEqualTo(TrainingPhase.IDLE)
        assertThat(cancelled.state.sessionId).isNull()
        assertThat(cancelled.effects).isEmpty()

        val restarted = TrainingEngine.reduce(
            cancelled.state,
            TrainingInput.Start(TrainingPreset.Advanced, "s2", 2_000),
        )
        assertThat(restarted.state.phase).isEqualTo(TrainingPhase.CONTRACT)
        assertThat(restarted.state.preset).isEqualTo(TrainingPreset.Advanced)
    }

    @Test
    fun `new session can start from complete`() {
        val complete = TrainingEngine.reduce(start(), TrainingInput.AdvanceTo(200_000)).state
        assertThat(complete.phase).isEqualTo(TrainingPhase.COMPLETE)
        val next = TrainingEngine.reduce(
            complete,
            TrainingInput.Start(TrainingPreset.Advanced, "s2", 201_000),
        ).state
        assertThat(next.phase).isEqualTo(TrainingPhase.CONTRACT)
        assertThat(next.sessionId).isEqualTo("s2")
        assertThat(next.outcomes).isEmpty()
        assertThat(next.repIndex).isEqualTo(1)
    }
}
