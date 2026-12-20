package com.tonebeat.rhythm.program

enum class StageId(val key: String) {
    SLOW("slow"),
    QUICK("quick"),
    LONG_HOLD("long_hold");

    companion object {
        fun fromKey(key: String?): StageId =
            entries.firstOrNull { it.key == key } ?: SLOW
    }
}

data class TrainingStage(
    val id: StageId,
    val reps: Int,
    val liftMs: Long,
    val releaseMs: Long,
) {
    init {
        require(reps > 0 && liftMs > 0 && releaseMs > 0)
    }

    val repDurationMs: Long
        get() = liftMs + releaseMs

    val durationMs: Long
        get() = repDurationMs * reps
}

data class TrainingProgram(
    val stages: List<TrainingStage>,
) {
    init {
        require(stages.isNotEmpty())
    }

    val totalReps: Int
        get() = stages.sumOf { it.reps }

    val totalDurationMs: Long
        get() = stages.sumOf { it.durationMs }

    val stageStartReps: List<Int> = buildList {
        var running = 0
        stages.forEach { stage ->
            add(running)
            running += stage.reps
        }
    }

    /** 1-based global rep; returns stage-index cursor for active or final rep. */
    fun cursorFor(globalRep: Int): RepCursor {
        val clamped = globalRep.coerceIn(1, totalReps)
        var remaining = clamped
        stages.forEachIndexed { index, stage ->
            if (remaining <= stage.reps) {
                return RepCursor(
                    stageIndex = index,
                    stage = stage,
                    repInStage = remaining,
                    globalRep = clamped,
                )
            }
            remaining -= stage.reps
        }
        val lastIndex = stages.lastIndex
        return RepCursor(lastIndex, stages[lastIndex], stages[lastIndex].reps, totalReps)
    }
}

data class RepCursor(
    val stageIndex: Int,
    val stage: TrainingStage,
    val repInStage: Int,
    val globalRep: Int,
)

object TrainingPrograms {
    /**
     * One-minute immersive program matching the three-stage reference:
     * 15 slow lifts (1.0s each), 25 quick pulses (0.8s each), 10 long holds
     * (2.3s each). Total 50 reps / 58 seconds.
     */
    val Default = TrainingProgram(
        stages = listOf(
            TrainingStage(StageId.SLOW, reps = 15, liftMs = 500, releaseMs = 500),
            TrainingStage(StageId.QUICK, reps = 25, liftMs = 300, releaseMs = 500),
            TrainingStage(StageId.LONG_HOLD, reps = 10, liftMs = 1_300, releaseMs = 1_000),
        ),
    )
}
