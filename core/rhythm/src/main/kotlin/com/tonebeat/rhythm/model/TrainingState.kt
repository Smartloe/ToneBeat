package com.tonebeat.rhythm.model

import com.tonebeat.rhythm.program.TrainingProgram

enum class TrainingPhase {
    IDLE,
    LIFT,
    RELEASE,
    COMPLETE;

    val isActive: Boolean
        get() = this == LIFT || this == RELEASE
}

data class TrainingState(
    val phase: TrainingPhase = TrainingPhase.IDLE,
    val program: TrainingProgram? = null,
    val sessionId: String? = null,
    val globalRep: Int = 0,
    val stageIndex: Int = 0,
    val repInStage: Int = 0,
    val sessionStartedAtMs: Long = 0L,
    val phaseStartedAtMs: Long = 0L,
    val phaseEndsAtMs: Long = 0L,
    val completedAtMs: Long? = null,
) {
    val deadlineOrNull: Long?
        get() = if (phase.isActive) phaseEndsAtMs else null
}
