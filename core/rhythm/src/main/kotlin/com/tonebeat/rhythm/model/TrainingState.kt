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

enum class TrainingFeedback {
    NONE,
    TAP_TOO_SHORT,
    EARLY_RELEASE,
    RELEASED_ON_TIME,
}

data class RepOutcome(
    val repIndex: Int,
    val compliant: Boolean,
)

data class TrainingState(
    val phase: TrainingPhase = TrainingPhase.IDLE,
    val preset: TrainingPreset? = null,
    val sessionId: String? = null,
    val repIndex: Int = 0,
    val sessionStartedAtMs: Long = 0L,
    val phaseStartedAtMs: Long = 0L,
    val phaseEndsAtMs: Long = 0L,
    val completedAtMs: Long? = null,
    val pointerDown: Boolean = false,
    val downAtMs: Long? = null,
    val downDuringContract: Boolean = false,
    val holdSatisfied: Boolean = false,
    val releasedInRelax: Boolean = false,
    val feedback: TrainingFeedback = TrainingFeedback.NONE,
    val outcomes: List<RepOutcome> = emptyList(),
) {
    val compliantCount: Int
        get() = outcomes.count { it.compliant }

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

const val LONG_PRESS_THRESHOLD_MS = 350L
