package com.tonebeat.rhythm.sensory

/**
 * Platform feedback port. Implementations must be safe to call from the main
 * thread, obey user settings, and never crash the session.
 */
interface SensoryFeedback {
    fun onPhaseCue(phase: com.tonebeat.rhythm.model.TrainingPhase)

    fun onTapTooShort()

    fun onEarlyRelease()

    fun onRepEvaluated(compliant: Boolean)

    fun onCompleted()
}
