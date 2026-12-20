package com.tonebeat.rhythm.model

enum class PresetId(val key: String) {
    BEGINNER("beginner"),
    ADVANCED("advanced");

    companion object {
        fun fromKey(key: String?): PresetId =
            entries.firstOrNull { it.key == key } ?: BEGINNER
    }
}

data class TrainingPreset(
    val id: PresetId,
    val contractMs: Long,
    val holdMs: Long,
    val relaxMs: Long,
    val reps: Int,
) {
    init {
        require(contractMs > 0 && holdMs > 0 && relaxMs > 0 && reps > 0)
    }

    val cycleDurationMs: Long
        get() = contractMs + holdMs + relaxMs

    val totalDurationMs: Long
        get() = reps * cycleDurationMs

    companion object {
        val Beginner = TrainingPreset(
            id = PresetId.BEGINNER,
            contractMs = 3_000,
            holdMs = 3_000,
            relaxMs = 6_000,
            reps = 10,
        )
        val Advanced = TrainingPreset(
            id = PresetId.ADVANCED,
            contractMs = 4_000,
            holdMs = 4_000,
            relaxMs = 8_000,
            reps = 10,
        )

        fun byId(id: PresetId): TrainingPreset = when (id) {
            PresetId.BEGINNER -> Beginner
            PresetId.ADVANCED -> Advanced
        }

        val all: List<TrainingPreset> = listOf(Beginner, Advanced)
    }
}
