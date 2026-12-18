package com.tonebeat.rhythm.engine

import com.tonebeat.rhythm.model.LONG_PRESS_THRESHOLD_MS
import com.tonebeat.rhythm.model.RepOutcome
import com.tonebeat.rhythm.model.TrainingEffect
import com.tonebeat.rhythm.model.TrainingFeedback
import com.tonebeat.rhythm.model.TrainingInput
import com.tonebeat.rhythm.model.TrainingPhase
import com.tonebeat.rhythm.model.TrainingPreset
import com.tonebeat.rhythm.model.TrainingState
import com.tonebeat.rhythm.model.TrainingTransition

object TrainingEngine {

    fun reduce(
        state: TrainingState,
        input: TrainingInput,
    ): TrainingTransition = when (input) {
        is TrainingInput.Start -> start(state, input)
        is TrainingInput.AdvanceTo -> advanceTo(state, input.atMs)
        is TrainingInput.PointerDown -> pointerDown(state, input.atMs)
        is TrainingInput.PointerUp -> pointerUp(state, input.atMs, cancelled = false)
        is TrainingInput.PointerCancel -> pointerUp(state, input.atMs, cancelled = true)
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
     * Advances through every elapsed phase boundary without skipping reps or
     * duplicating completion. When several boundaries elapse in one call, only
     * the final phase cue is emitted, so a stalled main thread cannot produce a
     * burst of haptics/sounds.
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
                        feedback = TrainingFeedback.NONE,
                    )
                    effects += TrainingEffect.PhaseCue(TrainingPhase.HOLD)
                    phaseCues++
                }

                TrainingPhase.HOLD -> {
                    val holdSatisfied = state.pointerDown && state.downDuringContract
                    state = state.copy(
                        phase = TrainingPhase.RELAX,
                        phaseStartedAtMs = boundary,
                        phaseEndsAtMs = boundary + preset.relaxMs,
                        holdSatisfied = holdSatisfied,
                        feedback = TrainingFeedback.NONE,
                    )
                    effects += TrainingEffect.PhaseCue(TrainingPhase.RELAX)
                    phaseCues++
                }

                TrainingPhase.RELAX -> {
                    val compliant = state.holdSatisfied && state.releasedInRelax
                    val outcome = RepOutcome(state.repIndex, compliant)
                    state = state.copy(outcomes = state.outcomes + outcome)
                    effects += TrainingEffect.RepEvaluated(state.repIndex, compliant)
                    if (state.repIndex >= preset.reps) {
                        val completedAt = boundary
                        state = state.copy(
                            phase = TrainingPhase.COMPLETE,
                            phaseStartedAtMs = completedAt,
                            phaseEndsAtMs = completedAt,
                            completedAtMs = completedAt,
                            pointerDown = false,
                            downAtMs = null,
                            downDuringContract = false,
                            feedback = TrainingFeedback.NONE,
                        )
                        effects += TrainingEffect.Completed(
                            sessionId = requireNotNull(state.sessionId),
                            preset = preset,
                            compliantReps = state.outcomes.count { it.compliant },
                            totalReps = preset.reps,
                            durationMs = completedAt - state.sessionStartedAtMs,
                        )
                    } else {
                        state = state.copy(
                            phase = TrainingPhase.CONTRACT,
                            repIndex = state.repIndex + 1,
                            phaseStartedAtMs = boundary,
                            phaseEndsAtMs = boundary + preset.contractMs,
                            downDuringContract = false,
                            holdSatisfied = false,
                            releasedInRelax = false,
                            feedback = TrainingFeedback.NONE,
                        )
                        effects += TrainingEffect.PhaseCue(TrainingPhase.CONTRACT)
                        phaseCues++
                    }
                }

                else -> Unit
            }
        }
        val normalized = if (phaseCues > 1) {
            // Keep only the final phase cue, in its original position, so a
            // jump straight past completion never fires a phase cue after the
            // completion effect.
            var seenCues = 0
            effects.filterNot { effect ->
                effect is TrainingEffect.PhaseCue && ++seenCues < phaseCues
            }
        } else {
            effects
        }
        return TrainingTransition(state, normalized)
    }

    private fun pointerDown(state: TrainingState, atMs: Long): TrainingTransition {
        val advanced = advanceState(state, atMs)
        val current = advanced.state
        if (!current.phase.isActive || current.pointerDown) {
            return TrainingTransition(current, collapseCues(advanced.effects))
        }
        val inContract = current.phase == TrainingPhase.CONTRACT
        val next = current.copy(
            pointerDown = true,
            downAtMs = atMs,
            downDuringContract = inContract,
            holdSatisfied = if (inContract) false else current.holdSatisfied,
            feedback = TrainingFeedback.NONE,
        )
        return TrainingTransition(next, collapseCues(advanced.effects))
    }

    private fun pointerUp(
        state: TrainingState,
        atMs: Long,
        cancelled: Boolean,
    ): TrainingTransition {
        val advanced = advanceState(state, atMs)
        val current = advanced.state
        if (!current.phase.isActive || !current.pointerDown) {
            return TrainingTransition(current, collapseCues(advanced.effects))
        }
        val downAt = current.downAtMs ?: atMs
        val heldMs = (atMs - downAt).coerceAtLeast(0L)
        val isTap = heldMs < LONG_PRESS_THRESHOLD_MS
        val effects = advanced.effects.toMutableList()
        var feedback = TrainingFeedback.NONE
        var next = current.copy(
            pointerDown = false,
            downAtMs = null,
            downDuringContract = false,
        )

        when {
            isTap -> {
                if (!cancelled) {
                    feedback = TrainingFeedback.TAP_TOO_SHORT
                    effects += TrainingEffect.TapTooShort
                }
            }

            current.phase == TrainingPhase.RELAX -> {
                if (current.holdSatisfied && !cancelled) {
                    next = next.copy(releasedInRelax = true)
                    feedback = TrainingFeedback.RELEASED_ON_TIME
                } else if (current.holdSatisfied && cancelled) {
                    feedback = TrainingFeedback.EARLY_RELEASE
                    effects += TrainingEffect.EarlyRelease
                }
            }

            current.phase == TrainingPhase.HOLD && current.downDuringContract && !cancelled -> {
                feedback = TrainingFeedback.EARLY_RELEASE
                effects += TrainingEffect.EarlyRelease
            }

            current.phase == TrainingPhase.CONTRACT && current.downDuringContract && !cancelled -> {
                feedback = TrainingFeedback.EARLY_RELEASE
                effects += TrainingEffect.EarlyRelease
            }
        }
        next = next.copy(feedback = if (feedback == TrainingFeedback.NONE) current.feedback else feedback)
        return TrainingTransition(next, collapseCues(effects))
    }

    private fun collapseCues(effects: List<TrainingEffect>): List<TrainingEffect> {
        val cues = effects.filterIsInstance<TrainingEffect.PhaseCue>()
        if (cues.size <= 1) return effects
        return effects.filterNot { it is TrainingEffect.PhaseCue } + cues.last()
    }
}
