package com.tonebeat.rhythm.engine

import com.tonebeat.rhythm.model.TrainingEffect
import com.tonebeat.rhythm.model.TrainingInput
import com.tonebeat.rhythm.model.TrainingPhase
import com.tonebeat.rhythm.model.TrainingState
import com.tonebeat.rhythm.model.TrainingTransition
/**
 * Pure timed state machine. Phases advance only by elapsed monotonic time:
 * LIFT -> RELEASE -> next LIFT, across the program's three stages, ending in
 * COMPLETE after the final release. No touch input affects timing or results.
 */
object TrainingEngine {

    fun reduce(state: TrainingState, input: TrainingInput): TrainingTransition = when (input) {
        is TrainingInput.Start -> start(state, input)
        is TrainingInput.AdvanceTo -> advanceTo(state, input.atMs)
        TrainingInput.Cancel -> if (state.phase == TrainingPhase.IDLE) {
            TrainingTransition(state)
        } else {
            TrainingTransition(TrainingState())
        }
    }

    private fun start(state: TrainingState, input: TrainingInput.Start): TrainingTransition {
        if (state.phase != TrainingPhase.IDLE && state.phase != TrainingPhase.COMPLETE) {
            return TrainingTransition(state)
        }
        val cursor = input.program.cursorFor(1)
        val next = TrainingState(
            phase = TrainingPhase.LIFT,
            program = input.program,
            sessionId = input.sessionId,
            globalRep = 1,
            stageIndex = cursor.stageIndex,
            repInStage = cursor.repInStage,
            sessionStartedAtMs = input.atMs,
            phaseStartedAtMs = input.atMs,
            phaseEndsAtMs = input.atMs + cursor.stage.liftMs,
        )
        return TrainingTransition(next, listOf(TrainingEffect.PhaseCue(TrainingPhase.LIFT)))
    }

    private fun advanceTo(state: TrainingState, atMs: Long): TrainingTransition {
        if (!state.phase.isActive) return TrainingTransition(state)
        return advanceState(state, atMs)
    }

    private fun advanceState(initial: TrainingState, atMs: Long): TrainingTransition {
        var state = initial
        val effects = mutableListOf<TrainingEffect>()
        var phaseCues = 0
        var guard = 0
        while (state.phase.isActive && atMs >= state.phaseEndsAtMs && guard++ < 1_000) {
            val boundary = state.phaseEndsAtMs
            if (state.phase == TrainingPhase.LIFT) {
                val program = requireNotNull(state.program)
                val cursor = program.cursorFor(state.globalRep)
                state = state.copy(
                    phase = TrainingPhase.RELEASE,
                    phaseStartedAtMs = boundary,
                    phaseEndsAtMs = boundary + cursor.stage.releaseMs,
                )
                effects += TrainingEffect.PhaseCue(TrainingPhase.RELEASE)
                phaseCues++
            } else {
                val program = requireNotNull(state.program)
                if (state.globalRep >= program.totalReps) {
                    state = state.copy(
                        phase = TrainingPhase.COMPLETE,
                        phaseStartedAtMs = boundary,
                        phaseEndsAtMs = boundary,
                        completedAtMs = boundary,
                    )
                    effects += TrainingEffect.Completed(
                        sessionId = requireNotNull(state.sessionId),
                        totalReps = program.totalReps,
                        durationMs = boundary - state.sessionStartedAtMs,
                    )
                } else {
                    val nextRep = state.globalRep + 1
                    val cursor = program.cursorFor(nextRep)
                    state = state.copy(
                        phase = TrainingPhase.LIFT,
                        globalRep = nextRep,
                        stageIndex = cursor.stageIndex,
                        repInStage = cursor.repInStage,
                        phaseStartedAtMs = boundary,
                        phaseEndsAtMs = boundary + cursor.stage.liftMs,
                    )
                    effects += TrainingEffect.PhaseCue(TrainingPhase.LIFT)
                    phaseCues++
                }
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
