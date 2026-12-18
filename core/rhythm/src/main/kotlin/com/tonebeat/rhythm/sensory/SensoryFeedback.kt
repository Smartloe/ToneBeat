package com.tonebeat.rhythm.sensory

import com.tonebeat.rhythm.model.TrainingPhase

/**
 * Platform feedback port. Implementations must be safe to call from the main
 * thread, obey user settings, and never crash the session.
 */
interface SensoryFeedback {
    fun onPhaseCue(phase: TrainingPhase)

    fun onCompleted()

    /** Called when the training phase enters/leaves an active state. */
    fun onSessionActiveChanged(active: Boolean) = Unit
}
