package com.tonebeat.rhythm.model

sealed interface TrainingInput {
    val atMs: Long

    data class Start(
        val preset: TrainingPreset,
        val sessionId: String,
        override val atMs: Long,
    ) : TrainingInput

    data class AdvanceTo(override val atMs: Long) : TrainingInput

    data object Cancel : TrainingInput {
        override val atMs: Long = 0L
    }
}

sealed interface TrainingEffect {
    data class PhaseCue(val phase: TrainingPhase) : TrainingEffect

    data class Completed(
        val sessionId: String,
        val preset: TrainingPreset,
        val totalReps: Int,
        val durationMs: Long,
    ) : TrainingEffect
}

data class TrainingTransition(
    val state: TrainingState,
    val effects: List<TrainingEffect> = emptyList(),
)
