package com.tonebeat.rhythm.model

sealed interface TrainingInput {
    val atMs: Long

    data class Start(
        val preset: TrainingPreset,
        val sessionId: String,
        override val atMs: Long,
    ) : TrainingInput

    data class AdvanceTo(override val atMs: Long) : TrainingInput

    data class PointerDown(override val atMs: Long) : TrainingInput

    data class PointerUp(override val atMs: Long) : TrainingInput

    data class PointerCancel(override val atMs: Long) : TrainingInput

    data object Cancel : TrainingInput {
        override val atMs: Long = 0L
    }
}

sealed interface TrainingEffect {
    data class PhaseCue(val phase: TrainingPhase) : TrainingEffect

    data object TapTooShort : TrainingEffect

    data object EarlyRelease : TrainingEffect

    data class RepEvaluated(val repIndex: Int, val compliant: Boolean) : TrainingEffect

    data class Completed(
        val sessionId: String,
        val preset: TrainingPreset,
        val compliantReps: Int,
        val totalReps: Int,
        val durationMs: Long,
    ) : TrainingEffect
}

data class TrainingTransition(
    val state: TrainingState,
    val effects: List<TrainingEffect> = emptyList(),
)
