package com.tonebeat.rhythm.visual

import com.tonebeat.rhythm.model.TrainingPhase
import com.tonebeat.rhythm.program.RepKind
import com.tonebeat.rhythm.program.TrainingProgram

/**
 * Visual-only single-lane falling note schedule aligned exactly to the timed
 * program. Every lift and release boundary produces a note on the centered
 * lane (long-hold lifts become elongated notes), so each slider reaching the
 * judgment line matches a phase cue. No score or input is attached; the
 * engine remains the sole timing authority.
 */
data class FallingNote(
    val id: Int,
    val lane: Int,
    val hitAtMs: Long,
    val holdMs: Long,
    val kind: RepKind,
    val phase: TrainingPhase,
)

object FallingNoteChart {
    const val LANE_COUNT = 1
    const val FALL_MS = 1_800L
    const val HIT_GLOW_MS = 240L

    fun generate(
        program: TrainingProgram,
        startedAtMs: Long,
    ): List<FallingNote> {
        val notes = ArrayList<FallingNote>(program.totalReps * 2)
        var nextNoteId = 0

        fun addNote(
            atMs: Long,
            phase: TrainingPhase,
            kind: RepKind,
            holdMs: Long,
        ) {
            notes += FallingNote(
                id = nextNoteId++,
                lane = 0,
                hitAtMs = startedAtMs + atMs,
                holdMs = holdMs,
                kind = kind,
                phase = phase,
            )
        }

        var repStartMs = 0L
        program.reps.forEach { rep ->
            addNote(
                atMs = repStartMs,
                phase = TrainingPhase.LIFT,
                kind = rep.kind,
                holdMs = if (rep.kind == RepKind.LONG) rep.liftMs else 0L,
            )
            addNote(
                atMs = repStartMs + rep.liftMs,
                phase = TrainingPhase.RELEASE,
                kind = rep.kind,
                holdMs = 0L,
            )
            repStartMs += rep.durationMs
        }
        return notes
    }
}
