package com.tonebeat.rhythm.game

import com.tonebeat.rhythm.model.TrainingPhase
import com.tonebeat.rhythm.model.TrainingPreset
import kotlin.random.Random

object RhythmChart {
    /**
     * Builds a four-lane chart aligned to the preset's 120 BPM beat grid
     * (one tile every 500 ms). The first tile reaches the judgement line after
     * a short lead-in and the last one expires before the session completes.
     * Lanes are random but never three identical lanes in a row.
     */
    fun generate(
        preset: TrainingPreset,
        startedAtMs: Long,
        seed: Long,
    ): List<RhythmTile> {
        val totalDuration = preset.totalDurationMs
        val firstHit = startedAtMs + RhythmRules.LEAD_IN_MS
        val lastHit = startedAtMs + totalDuration - RhythmRules.TAIL_GUARD_MS
        if (lastHit < firstHit) return emptyList()
        val count = ((lastHit - firstHit) / RhythmRules.BEAT_MS).toInt() + 1
        val random = Random(seed)
        var previousLane = -1
        var beforePreviousLane = -1
        val tiles = ArrayList<RhythmTile>(count)
        for (index in 0 until count) {
            val hitAt = firstHit + index * RhythmRules.BEAT_MS
            var lane = random.nextInt(RhythmRules.LANE_COUNT)
            if (lane == previousLane && lane == beforePreviousLane) {
                lane = (lane + 1 + random.nextInt(RhythmRules.LANE_COUNT - 1)) %
                    RhythmRules.LANE_COUNT
            }
            beforePreviousLane = previousLane
            previousLane = lane
            val localOffset = (hitAt - startedAtMs) % preset.cycleDurationMs
            val phase = when {
                localOffset < preset.contractMs -> TrainingPhase.CONTRACT
                localOffset < preset.contractMs + preset.holdMs -> TrainingPhase.HOLD
                else -> TrainingPhase.RELAX
            }
            tiles += RhythmTile(
                id = index,
                lane = lane,
                hitAtMs = hitAt,
                phase = phase,
            )
        }
        return tiles
    }
}

/**
 * Pure rhythm judgement. Timing is absolute monotonic milliseconds supplied by
 * the caller; no coroutines or Android dependencies. Missing tiles lowers the
 * combo but the session itself still completes and is recorded once by the
 * normal training flow. Extra taps on empty lanes are ignored.
 */
class RhythmGameEngine {
    private var state = RhythmGameState()
    private var missCursor = 0

    fun currentState(): RhythmGameState = state

    fun start(
        preset: TrainingPreset,
        startedAtMs: Long,
        seed: Long,
    ): RhythmGameState {
        missCursor = 0
        state = RhythmGameState(
            active = true,
            finished = false,
            startedAtMs = startedAtMs,
            tiles = RhythmChart.generate(preset, startedAtMs, seed),
        )
        return state
    }

    fun advanceTo(nowMs: Long): RhythmGameState {
        if (!state.active) return state
        val tiles = state.tiles
        var results: MutableMap<Int, TileResult>? = null
        var missCount = state.miss
        var combo = state.combo
        var lastJudgement = state.lastJudgement
        while (missCursor < tiles.size &&
            nowMs > tiles[missCursor].hitAtMs + RhythmRules.GOOD_WINDOW_MS
        ) {
            val tile = tiles[missCursor]
            missCursor++
            if (state.results[tile.id] == null) {
                val updated = results ?: LinkedHashMap(state.results).also { results = it }
                updated[tile.id] = TileResult.MISS
                missCount++
                combo = 0
                lastJudgement = JudgementEvent(
                    tileId = tile.id,
                    lane = tile.lane,
                    result = TileResult.MISS,
                    judgedAtMs = nowMs,
                )
            }
        }
        if (results != null) {
            state = state.copy(
                results = results,
                miss = missCount,
                combo = combo,
                lastJudgement = lastJudgement,
            )
        }
        return state
    }

    fun tap(lane: Int, nowMs: Long): RhythmGameState {
        if (lane !in 0 until RhythmRules.LANE_COUNT) return state
        advanceTo(nowMs)
        if (!state.active) return state
        val candidate = state.tiles.firstOrNull { tile ->
            tile.lane == lane &&
                state.results[tile.id] == null &&
                kotlin.math.abs(nowMs - tile.hitAtMs) <= RhythmRules.GOOD_WINDOW_MS
        } ?: return state
        val difference = kotlin.math.abs(nowMs - candidate.hitAtMs)
        val result = if (difference <= RhythmRules.PERFECT_WINDOW_MS) {
            TileResult.PERFECT
        } else {
            TileResult.GOOD
        }
        val gained = if (result == TileResult.PERFECT) {
            RhythmRules.SCORE_PERFECT
        } else {
            RhythmRules.SCORE_GOOD
        }
        val combo = state.combo + 1
        state = state.copy(
            results = state.results + (candidate.id to result),
            score = state.score + gained,
            combo = combo,
            maxCombo = maxOf(state.maxCombo, combo),
            perfect = state.perfect + if (result == TileResult.PERFECT) 1 else 0,
            good = state.good + if (result == TileResult.GOOD) 1 else 0,
            lastJudgement = JudgementEvent(
                tileId = candidate.id,
                lane = candidate.lane,
                result = result,
                judgedAtMs = nowMs,
            ),
        )
        return state
    }

    fun finish(nowMs: Long): RhythmGameState {
        if (state.finished) return state
        advanceTo(nowMs)
        state = state.copy(active = false, finished = true)
        return state
    }
}
