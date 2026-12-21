package com.tonebeat.rhythm.visual

import com.google.common.truth.Truth.assertThat
import com.tonebeat.rhythm.model.TrainingPhase
import com.tonebeat.rhythm.program.RepKind
import com.tonebeat.rhythm.program.TrainingPrograms
import org.junit.Test

class FallingNoteChartTest {

    @Test
    fun `chart covers every lift and release note across the whole program`() {
        val started = 5_000L
        val program = TrainingPrograms.Default
        val notes = FallingNoteChart.generate(program, started)
        assertThat(notes).hasSize(100)
        assertThat(notes.all { it.lane == 0 }).isTrue()
        assertThat(notes.zipWithNext().all { (a, b) -> b.hitAtMs >= a.hitAtMs }).isTrue()
        assertThat(notes.first().hitAtMs).isEqualTo(started)
        assertThat(notes.first().phase).isEqualTo(TrainingPhase.LIFT)
        assertThat(notes.first().kind).isEqualTo(RepKind.FAST)
        assertThat(notes[1].hitAtMs).isEqualTo(started + 400L)
        assertThat(notes[1].phase).isEqualTo(TrainingPhase.RELEASE)
        assertThat(notes.last().hitAtMs).isEqualTo(started + program.totalDurationMs - 1_000L)
        assertThat(notes.all { it.hitAtMs in started..(started + program.totalDurationMs) }).isTrue()

        val lifts = notes.filter { it.phase == TrainingPhase.LIFT }
        val releases = notes.filter { it.phase == TrainingPhase.RELEASE }
        assertThat(lifts).hasSize(50)
        assertThat(releases).hasSize(50)
        assertThat(notes.count { it.kind == RepKind.FAST }).isEqualTo(50)
        assertThat(notes.count { it.kind == RepKind.MEDIUM }).isEqualTo(30)
        assertThat(notes.count { it.kind == RepKind.LONG }).isEqualTo(20)
    }

    @Test
    fun `long holds produce elongated notes and all three kinds are mixed in`() {
        val program = TrainingPrograms.Default
        val notes = FallingNoteChart.generate(program, 0L)
        val holds = notes.filter { it.holdMs > 0L }
        assertThat(holds).hasSize(10)
        assertThat(holds.all { it.kind == RepKind.LONG }).isTrue()
        assertThat(holds.all { it.phase == TrainingPhase.LIFT && it.holdMs == 1_500L }).isTrue()

        val liftKinds = notes.filter { it.phase == TrainingPhase.LIFT }.map { it.kind }
        assertThat(liftKinds.take(5)).containsExactly(
            RepKind.FAST,
            RepKind.FAST,
            RepKind.MEDIUM,
            RepKind.FAST,
            RepKind.LONG,
        ).inOrder()
        assertThat(liftKinds.take(10).count { it == RepKind.FAST }).isEqualTo(5)
        assertThat(liftKinds.take(10).count { it == RepKind.MEDIUM }).isEqualTo(3)
        assertThat(liftKinds.take(10).count { it == RepKind.LONG }).isEqualTo(2)
        // Each kind keeps appearing through the final cycle instead of one block.
        assertThat(liftKinds.takeLast(10).toSet())
            .containsExactly(RepKind.FAST, RepKind.MEDIUM, RepKind.LONG)
    }

    @Test
    fun `chart is deterministic on the single centered lane`() {
        val a = FallingNoteChart.generate(TrainingPrograms.Default, 0L)
        val b = FallingNoteChart.generate(TrainingPrograms.Default, 0L)
        assertThat(a).isEqualTo(b)
        assertThat(a.all { it.lane == 0 }).isTrue()
        assertThat(FallingNoteChart.LANE_COUNT).isEqualTo(1)
    }
}
