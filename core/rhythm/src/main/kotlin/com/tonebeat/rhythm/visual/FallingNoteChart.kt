package com.tonebeat.rhythm.visual

import com.tonebeat.rhythm.model.TrainingPhase
import com.tonebeat.rhythm.program.StageId
import com.tonebeat.rhythm.program.TrainingProgram
import com.tonebeat.rhythm.program.TrainingStage
import kotlin.random.Random

/**
 * Visual-only falling note schedule aligned exactly to the timed program.
 * Every lift and release boundary produces a note (long-hold lifts become
 * elongated notes). No score or input is attached; the engine remains the
 * sole timing authority. Notes too close to the session start are skipped so
 * every visible note has a full fall from the top of the track.
 */
data class FallingNote(
    val id: Int,
    val lane: Int,
    val hitAtMs: Long,
    val holdMs: Long,
    val stageId: StageId,
    val phase: TrainingPhase,
)

object FallingNoteChart {
    const val LANE_COUNT = 4
    const val FALL_MS = 1_800L
    const val HIT_GLOW_MS = 240L

    fun generate(
        program: TrainingProgram,
        startedAtMs: Long,
        seed: Long,
    ): List<FallingNote> {
        val random = Random(seed)
        val notes = ArrayList<FallingNote>()
        var nextNoteId = 0
        var previousLane = -1
        var beforePreviousLane = -1

        fun addNote(
            relativeMs: Long,
            phase: TrainingPhase,
            stage: TrainingStage,
            holdMs: Long,
        ) {
            if (relativeMs < FALL_MS) return
            var lane = random.nextInt(LANE_COUNT)
            if (lane == previousLane && lane == beforePreviousLane) {
                lane = (lane + 1 + random.nextInt(LANE_COUNT - 1)) % LANE_COUNT
            }
            beforePreviousLane = previousLane
            previousLane = lane
            notes += FallingNote(
                id = nextNoteId++,
                lane = lane,
                hitAtMs = startedAtMs + relativeMs,
                holdMs = holdMs,
                stageId = stage.id,
                phase = phase,
            )
        }

        var stageStartMs = 0L
        program.stages.forEach { stage ->
            for (rep in 0 until stage.reps) {
                val liftStart = stageStartMs + rep * stage.repDurationMs
                addNote(
                    relativeMs = liftStart,
                    phase = TrainingPhase.LIFT,
                    stage = stage,
                    holdMs = if (stage.id == StageId.LONG_HOLD) stage.liftMs else 0L,
                )
                addNote(
                    relativeMs = liftStart + stage.liftMs,
                    phase = TrainingPhase.RELEASE,
                    stage = stage,
                    holdMs = 0L,
                )
            }
            stageStartMs += stage.durationMs
        }
        return notes
    }
}
