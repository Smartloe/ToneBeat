package com.tonebeat.rhythm.program

enum class RepKind(val key: String) {
    FAST("fast"),
    MEDIUM("medium"),
    LONG("long");

    companion object {
        fun fromKey(key: String?): RepKind =
            entries.firstOrNull { it.key == key } ?: MEDIUM
    }
}

data class TrainingRep(
    val kind: RepKind,
    val liftMs: Long,
    val releaseMs: Long,
) {
    init {
        require(liftMs > 0 && releaseMs > 0)
    }

    val durationMs: Long
        get() = liftMs + releaseMs
}

data class TrainingProgram(
    val reps: List<TrainingRep>,
) {
    init {
        require(reps.isNotEmpty())
    }

    val totalReps: Int
        get() = reps.size

    val totalDurationMs: Long
        get() = reps.sumOf { it.durationMs }

    fun countOf(kind: RepKind): Int = reps.count { it.kind == kind }

    fun durationMsOf(kind: RepKind): Long =
        reps.filter { it.kind == kind }.sumOf { it.durationMs }

    /** 1-based global rep; returns the rep descriptor for active or final rep. */
    fun cursorFor(globalRep: Int): RepCursor {
        val clamped = globalRep.coerceIn(1, totalReps)
        return RepCursor(rep = reps[clamped - 1], globalRep = clamped)
    }
}

data class RepCursor(
    val rep: TrainingRep,
    val globalRep: Int,
) {
    val kind: RepKind
        get() = rep.kind
}

object TrainingPrograms {
    private val fastRep = TrainingRep(RepKind.FAST, liftMs = 400, releaseMs = 800)
    private val mediumRep = TrainingRep(RepKind.MEDIUM, liftMs = 800, releaseMs = 1_000)
    private val longRep = TrainingRep(RepKind.LONG, liftMs = 1_500, releaseMs = 1_500)

    // Five 10-rep cycles (17.4 s each) mixing all three slider types:
    // 25 fast (1.2 s), 15 medium (1.8 s), 10 long holds (3.0 s) = 50 reps / 87 s.
    private val cycleA = listOf(
        fastRep, fastRep, mediumRep, fastRep, longRep,
        fastRep, fastRep, mediumRep, longRep, mediumRep,
    )
    private val cycleB = listOf(
        fastRep, mediumRep, fastRep, longRep, fastRep,
        fastRep, mediumRep, fastRep, mediumRep, longRep,
    )

    /**
     * One-minute mixed-rhythm program: quick, medium and long-hold sliders
     * interleave throughout instead of running in separate blocks.
     */
    val Default = TrainingProgram(
        reps = cycleA + cycleB + cycleA + cycleB + cycleA,
    )
}
