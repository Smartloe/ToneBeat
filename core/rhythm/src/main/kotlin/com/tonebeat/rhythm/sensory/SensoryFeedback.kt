package com.tonebeat.rhythm.sensory

import com.tonebeat.rhythm.model.TrainingPhase

/**
 * Platform feedback port. Implementations must be safe to call from the main
 * thread, obey user settings, and never crash the session.
 */
interface SensoryFeedback {
    fun onPhaseCue(phase: TrainingPhase)

    fun onCompleted()
}
