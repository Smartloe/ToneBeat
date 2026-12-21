package com.tonebeat.rhythm.visual

import com.google.common.truth.Truth.assertThat
import com.tonebeat.rhythm.program.RepKind
import com.tonebeat.rhythm.program.TrainingPrograms
import org.junit.Test

class FallingNoteChartTest {

    @Test
    fun `chart emits one tighten block per rep aligned to lift start`() {
        val started = 5_000L
        val program = TrainingPrograms.Default
        val notes = FallingNoteChart.generate(program, started)
        assertThat(notes).hasSize(50)
        assertThat(notes.all { it.id in 0 until 50 }).isTrue()
        assertThat(notes.zipWithNext().all { (a, b) -> b.hitAtMs > a.hitAtMs }).isTrue()
        assertThat(notes.first().hitAtMs).isEqualTo(started)
        assertThat(notes.first().kind).isEqualTo(RepKind.FAST)
        assertThat(notes.first().durationMs).isEqualTo(400L)

        val lastRepStart = program.reps.dropLast(1).sumOf { it.durationMs }
        assertThat(notes.last().hitAtMs).isEqualTo(started + lastRepStart)
        assertThat(notes.all { it.hitAtMs in started..(started + program.totalDurationMs) }).isTrue()
        assertThat(notes.all { it.durationMs > 0L }).isTrue()
    }

    @Test
    fun `block durations and kinds reflect the mixed program`() {
        val program = TrainingPrograms.Default
        val notes = FallingNoteChart.generate(program, 0L)
        assertThat(notes.count { it.kind == RepKind.FAST }).isEqualTo(25)
        assertThat(notes.count { it.kind == RepKind.MEDIUM }).isEqualTo(15)
        assertThat(notes.count { it.kind == RepKind.LONG }).isEqualTo(10)
        notes.forEach { note ->
            val rep = program.reps[note.id]
            assertThat(rep.kind).isEqualTo(note.kind)
            assertThat(note.durationMs).isEqualTo(rep.liftMs)
        }
        assertThat(notes.filter { it.kind == RepKind.FAST }.all { it.durationMs == 400L }).isTrue()
        assertThat(notes.filter { it.kind == RepKind.MEDIUM }.all { it.durationMs == 800L }).isTrue()
        assertThat(notes.filter { it.kind == RepKind.LONG }.all { it.durationMs == 1_500L }).isTrue()

        val kinds = notes.map { it.kind }
        assertThat(kinds.take(5)).containsExactly(
            RepKind.FAST,
            RepKind.FAST,
            RepKind.MEDIUM,
            RepKind.FAST,
            RepKind.LONG,
        ).inOrder()
        assertThat(kinds.take(10).count { it == RepKind.FAST }).isEqualTo(5)
        assertThat(kinds.take(10).count { it == RepKind.MEDIUM }).isEqualTo(3)
        assertThat(kinds.take(10).count { it == RepKind.LONG }).isEqualTo(2)
        assertThat(kinds.takeLast(10).toSet())
            .containsExactly(RepKind.FAST, RepKind.MEDIUM, RepKind.LONG)
    }

    @Test
    fun `chart is deterministic`() {
        val a = FallingNoteChart.generate(TrainingPrograms.Default, 0L)
        val b = FallingNoteChart.generate(TrainingPrograms.Default, 0L)
        assertThat(a).isEqualTo(b)
    }
}
