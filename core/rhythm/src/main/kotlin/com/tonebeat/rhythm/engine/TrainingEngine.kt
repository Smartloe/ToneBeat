package com.tonebeat.rhythm.engine

import com.tonebeat.rhythm.model.TrainingEffect
import com.tonebeat.rhythm.model.TrainingInput
import com.tonebeat.rhythm.model.TrainingPhase
import com.tonebeat.rhythm.model.TrainingState
import com.tonebeat.rhythm.model.TrainingTransition

/**
 * Pure cadence state machine. Phases advance only by time: contract -> hold ->
 * relax, repeated for the preset's reps. No touch input is involved because
 * holding a screen says nothing about muscle contraction.
 */
object TrainingEngine {

    fun reduce(
        state: TrainingState,
        input: TrainingInput,
    ): TrainingTransition = when (input) {
        is TrainingInput.Start -> start(state, input)
        is TrainingInput.AdvanceTo -> advanceTo(state, input.atMs)
        TrainingInput.Cancel -> if (state.phase == TrainingPhase.IDLE) {
            TrainingTransition(state)
        } else {
            TrainingTransition(TrainingState())
        }
    }

    private fun start(
        state: TrainingState,
        input: TrainingInput.Start,
    ): TrainingTransition {
        if (state.phase != TrainingPhase.IDLE && state.phase != TrainingPhase.COMPLETE) {
            return TrainingTransition(state)
        }
        val preset = input.preset
        val next = TrainingState(
            phase = TrainingPhase.CONTRACT,
            preset = preset,
            sessionId = input.sessionId,
            repIndex = 1,
            sessionStartedAtMs = input.atMs,
            phaseStartedAtMs = input.atMs,
            phaseEndsAtMs = input.atMs + preset.contractMs,
        )
        return TrainingTransition(next, listOf(TrainingEffect.PhaseCue(TrainingPhase.CONTRACT)))
    }

    private fun advanceTo(state: TrainingState, atMs: Long): TrainingTransition {
        if (!state.phase.isActive) return TrainingTransition(state)
        return advanceState(state, atMs)
    }

    /**
     * Walks every elapsed phase boundary in order, never skipping reps or
     * duplicating completion. If several boundaries pass in one wake-up, only
     * the final phase cue is emitted (in its original position) so a delayed
     * main thread cannot cause a burst of haptics/sounds.
     */
    private fun advanceState(initial: TrainingState, atMs: Long): TrainingTransition {
        var state = initial
        val effects = mutableListOf<TrainingEffect>()
        var phaseCues = 0
        var guard = 0
        while (state.phase.isActive && atMs >= state.phaseEndsAtMs && guard++ < 1_000) {
            val boundary = state.phaseEndsAtMs
            val preset = requireNotNull(state.preset)
            when (state.phase) {
                TrainingPhase.CONTRACT -> {
                    state = state.copy(
                        phase = TrainingPhase.HOLD,
                        phaseStartedAtMs = boundary,
                        phaseEndsAtMs = boundary + preset.holdMs,
                    )
                    effects += TrainingEffect.PhaseCue(TrainingPhase.HOLD)
                    phaseCues++
                }

                TrainingPhase.HOLD -> {
                    state = state.copy(
                        phase = TrainingPhase.RELAX,
                        phaseStartedAtMs = boundary,
                        phaseEndsAtMs = boundary + preset.relaxMs,
                    )
                    effects += TrainingEffect.PhaseCue(TrainingPhase.RELAX)
                    phaseCues++
                }

                TrainingPhase.RELAX -> {
                    if (state.repIndex >= preset.reps) {
                        state = state.copy(
                            phase = TrainingPhase.COMPLETE,
                            phaseStartedAtMs = boundary,
                            phaseEndsAtMs = boundary,
                            completedAtMs = boundary,
                        )
                        effects += TrainingEffect.Completed(
                            sessionId = requireNotNull(state.sessionId),
                            preset = preset,
                            totalReps = preset.reps,
                            durationMs = boundary - state.sessionStartedAtMs,
                        )
                    } else {
                        state = state.copy(
                            phase = TrainingPhase.CONTRACT,
                            repIndex = state.repIndex + 1,
                            phaseStartedAtMs = boundary,
                            phaseEndsAtMs = boundary + preset.contractMs,
                        )
                        effects += TrainingEffect.PhaseCue(TrainingPhase.CONTRACT)
                        phaseCues++
                    }
                }

                else -> Unit
            }
        }
        val normalized = if (phaseCues > 1) {
            var seenCues = 0
            effects.filterNot { effect ->
                effect is TrainingEffect.PhaseCue && ++seenCues < phaseCues
            }
        } else {
            effects
        }
        return TrainingTransition(state, normalized)
    }
}
