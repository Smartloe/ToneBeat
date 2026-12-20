package com.tonebeat.rhythm.game

import com.tonebeat.rhythm.model.TrainingPhase

object RhythmRules {
    const val LANE_COUNT = 4
    const val BEAT_MS = 500L
    const val LEAD_IN_MS = 2_000L
    const val TAIL_GUARD_MS = 500L
    const val FALL_MS = 1_800L
    const val PERFECT_WINDOW_MS = 100L
    const val GOOD_WINDOW_MS = 200L
    const val SCORE_PERFECT = 100
    const val SCORE_GOOD = 60
}

data class RhythmTile(
    val id: Int,
    val lane: Int,
    val hitAtMs: Long,
    val phase: TrainingPhase,
)

enum class TileResult {
    PERFECT,
    GOOD,
    MISS,
}

data class JudgementEvent(
    val tileId: Int,
    val lane: Int,
    val result: TileResult,
    val judgedAtMs: Long,
)

data class RhythmGameState(
    val active: Boolean = false,
    val finished: Boolean = false,
    val startedAtMs: Long = 0L,
    val tiles: List<RhythmTile> = emptyList(),
    val results: Map<Int, TileResult> = emptyMap(),
    val score: Int = 0,
    val combo: Int = 0,
    val maxCombo: Int = 0,
    val perfect: Int = 0,
    val good: Int = 0,
    val miss: Int = 0,
    val lastJudgement: JudgementEvent? = null,
)
