package com.tonebeat.rhythm.visual

import com.tonebeat.rhythm.program.RepKind
import com.tonebeat.rhythm.program.TrainingProgram

/**
 * Visual-only single-axis falling block schedule aligned exactly to the timed
 * program. One block is emitted per rep: its bottom edge reaches the baseline
 * when the LIFT phase starts and its height is proportional to the lift
 * duration, so the block turns active on the line during the tighten phase
 * and is consumed by the start of RELEASE. Release phases have no block.
 * No score or input is attached; the engine remains the sole timing authority.
 */
data class FallingNote(
    val id: Int,
    val hitAtMs: Long,
    val durationMs: Long,
    val kind: RepKind,
)

object FallingNoteChart {
    fun generate(
        program: TrainingProgram,
        startedAtMs: Long,
    ): List<FallingNote> {
        val notes = ArrayList<FallingNote>(program.totalReps)
        var repStartMs = 0L
        program.reps.forEachIndexed { index, rep ->
            notes += FallingNote(
                id = index,
                hitAtMs = startedAtMs + repStartMs,
                durationMs = rep.liftMs,
                kind = rep.kind,
            )
            repStartMs += rep.durationMs
        }
        return notes
    }
}
