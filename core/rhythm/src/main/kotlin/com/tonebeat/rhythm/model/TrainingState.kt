package com.tonebeat.rhythm.model

enum class TrainingPhase {
    IDLE,
    CONTRACT,
    HOLD,
    RELAX,
    COMPLETE;

    val isActive: Boolean
        get() = this == CONTRACT || this == HOLD || this == RELAX
}

data class TrainingState(
    val phase: TrainingPhase = TrainingPhase.IDLE,
    val preset: TrainingPreset? = null,
    val sessionId: String? = null,
    val repIndex: Int = 0,
    val sessionStartedAtMs: Long = 0L,
    val phaseStartedAtMs: Long = 0L,
    val phaseEndsAtMs: Long = 0L,
    val completedAtMs: Long? = null,
) {
    val phaseDurationMs: Long
        get() = when (phase) {
            TrainingPhase.CONTRACT -> preset?.contractMs ?: 0L
            TrainingPhase.HOLD -> preset?.holdMs ?: 0L
            TrainingPhase.RELAX -> preset?.relaxMs ?: 0L
            else -> 0L
        }

    val deadlineOrNull: Long?
        get() = if (phase.isActive) phaseEndsAtMs else null
}
