package com.tonebeat.rhythm.visual

import com.google.common.truth.Truth.assertThat
import com.tonebeat.rhythm.model.TrainingPhase
import com.tonebeat.rhythm.program.StageId
import com.tonebeat.rhythm.program.TrainingPrograms
import org.junit.Test

class FallingNoteChartTest {

    @Test
    fun `chart aligns all full-fall notes to program lift and release times`() {
        val started = 5_000L
        val notes = FallingNoteChart.generate(TrainingPrograms.Default, started)
        val program = TrainingPrograms.Default
        assertThat(notes).hasSize(96)
        assertThat(notes.first().hitAtMs).isEqualTo(started + FallingNoteChart.FALL_MS + 200L)
        assertThat(notes.last().hitAtMs).isEqualTo(started + 57_000L)
        assertThat(notes.all { it.lane == 0 }).isTrue()
        assertThat(notes.zipWithNext().all { (a, b) -> b.hitAtMs >= a.hitAtMs }).isTrue()
        assertThat(notes.all { it.hitAtMs - started >= FallingNoteChart.FALL_MS }).isTrue()
        assertThat(notes.all { it.hitAtMs <= started + program.totalDurationMs }).isTrue()

        val holds = notes.filter { it.holdMs > 0L }
        assertThat(holds).hasSize(10)
        assertThat(holds.all { it.stageId == StageId.LONG_HOLD }).isTrue()
        assertThat(holds.all { it.phase == TrainingPhase.LIFT && it.holdMs == 1_300L }).isTrue()
    }

    @Test
    fun `chart is deterministic and stays on the single centered lane`() {
        val a = FallingNoteChart.generate(TrainingPrograms.Default, 0L)
        val b = FallingNoteChart.generate(TrainingPrograms.Default, 0L)
        assertThat(a).isEqualTo(b)
        assertThat(a.all { it.lane == 0 }).isTrue()
        assertThat(FallingNoteChart.LANE_COUNT).isEqualTo(1)
    }

    @Test
    fun `stage boundaries match program phase changes`() {
        val notes = FallingNoteChart.generate(TrainingPrograms.Default, 0L)
        val firstQuick = notes.first { it.hitAtMs >= 15_000L }
        assertThat(firstQuick.stageId).isEqualTo(StageId.QUICK)
        assertThat(firstQuick.phase).isEqualTo(TrainingPhase.LIFT)
        assertThat(firstQuick.hitAtMs).isEqualTo(15_000L)
        val firstHold = notes.first { it.stageId == StageId.LONG_HOLD }
        assertThat(firstHold.hitAtMs).isEqualTo(35_000L)
        assertThat(firstHold.holdMs).isEqualTo(1_300L)
    }
}
