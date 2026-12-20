package com.tonebeat.rhythm.game

import com.google.common.truth.Truth.assertThat
import com.tonebeat.rhythm.model.TrainingPhase
import com.tonebeat.rhythm.model.TrainingPreset
import org.junit.Test

class RhythmGameEngineTest {

    private val preset = TrainingPreset.Beginner

    @Test
    fun `chart uses four lanes on a 500ms beat grid with playable lead-in and tail`() {
        val started = 10_000L
        val tiles = RhythmChart.generate(preset, started, seed = 42L)
        assertThat(tiles).hasSize(236)
        assertThat(tiles.first().hitAtMs).isEqualTo(started + RhythmRules.LEAD_IN_MS)
        assertThat(tiles.last().hitAtMs).isEqualTo(started + preset.totalDurationMs - RhythmRules.TAIL_GUARD_MS)
        assertThat(tiles.all { it.lane in 0 until RhythmRules.LANE_COUNT }).isTrue()
        tiles.zipWithNext().forEach { (a, b) ->
            assertThat(b.hitAtMs - a.hitAtMs).isEqualTo(RhythmRules.BEAT_MS)
        }
        val noTriple = tiles.windowed(3).none { it[0].lane == it[1].lane && it[1].lane == it[2].lane }
        assertThat(noTriple).isTrue()
        assertThat(RhythmChart.generate(preset, started, 42L)).isEqualTo(tiles)
    }

    @Test
    fun `chart phases follow preset boundaries including exact edge`() {
        val tiles = RhythmChart.generate(preset, 0L, seed = 1L)
        fun phaseAt(offset: Long) = tiles.first { it.hitAtMs == offset }.phase
        assertThat(phaseAt(2_000)).isEqualTo(TrainingPhase.CONTRACT)
        assertThat(phaseAt(3_000)).isEqualTo(TrainingPhase.HOLD)
        assertThat(phaseAt(6_000)).isEqualTo(TrainingPhase.RELAX)
        assertThat(phaseAt(12_000)).isEqualTo(TrainingPhase.CONTRACT)
    }

    @Test
    fun `advanced preset has 316 tiles over 160 seconds`() {
        val tiles = RhythmChart.generate(TrainingPreset.Advanced, 0L, seed = 5L)
        assertThat(tiles).hasSize(316)
        assertThat(tiles.last().hitAtMs)
            .isEqualTo(TrainingPreset.Advanced.totalDurationMs - RhythmRules.TAIL_GUARD_MS)
    }

    @Test
    fun `perfect and good windows are inclusive boundaries`() {
        val perfect = RhythmGameEngine().apply { start(preset, 0L, 7L) }
        val first = perfect.currentState().tiles.first()
        val hit = perfect.tap(first.lane, first.hitAtMs + RhythmRules.PERFECT_WINDOW_MS)
        assertThat(hit.perfect).isEqualTo(1)
        assertThat(hit.score).isEqualTo(RhythmRules.SCORE_PERFECT)
        assertThat(hit.combo).isEqualTo(1)

        val good = RhythmGameEngine().apply { start(preset, 0L, 7L) }
        val second = good.currentState().tiles.first()
        val goodHit = good.tap(second.lane, second.hitAtMs - RhythmRules.GOOD_WINDOW_MS)
        assertThat(goodHit.good).isEqualTo(1)
        assertThat(goodHit.score).isEqualTo(RhythmRules.SCORE_GOOD)

        val tooEarly = RhythmGameEngine().apply { start(preset, 0L, 7L) }
        val t = tooEarly.currentState().tiles.first()
        val ignored = tooEarly.tap(t.lane, t.hitAtMs - RhythmRules.GOOD_WINDOW_MS - 1)
        assertThat(ignored.score).isEqualTo(0)
        assertThat(ignored.results).isEmpty()
    }

    @Test
    fun `missing a tile resets combo once and extra taps are ignored`() {
        val engine = RhythmGameEngine()
        engine.start(preset, 0L, 9L)
        val tiles = engine.currentState().tiles
        engine.tap(tiles[0].lane, tiles[0].hitAtMs)
        engine.tap(tiles[1].lane, tiles[1].hitAtMs)
        assertThat(engine.currentState().combo).isEqualTo(2)
        assertThat(engine.currentState().maxCombo).isEqualTo(2)

        val afterMiss = engine.advanceTo(tiles[2].hitAtMs + RhythmRules.GOOD_WINDOW_MS + 1)
        assertThat(afterMiss.miss).isEqualTo(1)
        assertThat(afterMiss.combo).isEqualTo(0)
        assertThat(afterMiss.maxCombo).isEqualTo(2)
        assertThat(afterMiss.lastJudgement?.result).isEqualTo(TileResult.MISS)

        val repeated = engine.advanceTo(tiles[2].hitAtMs + RhythmRules.GOOD_WINDOW_MS + 1)
        assertThat(repeated.miss).isEqualTo(1)

        val wrongLane = (tiles[3].lane + 1) % RhythmRules.LANE_COUNT
        val ignored = engine.tap(wrongLane, tiles[3].hitAtMs)
        assertThat(ignored.score).isEqualTo(afterMiss.score)

        val late = engine.tap(tiles[2].lane, tiles[2].hitAtMs + RhythmRules.GOOD_WINDOW_MS + 5)
        assertThat(late.score).isEqualTo(afterMiss.score)
    }

    @Test
    fun `finishing accounts for every tile and emitting finish is idempotent`() {
        val engine = RhythmGameEngine()
        engine.start(preset, 0L, 3L)
        val total = engine.currentState().tiles.size
        val finished = engine.finish(preset.totalDurationMs)
        assertThat(finished.finished).isTrue()
        assertThat(finished.active).isFalse()
        assertThat(finished.miss).isEqualTo(total)
        assertThat(finished.perfect + finished.good + finished.miss).isEqualTo(total)
        val again = engine.finish(preset.totalDurationMs + 5_000)
        assertThat(again).isEqualTo(finished)
    }
}
