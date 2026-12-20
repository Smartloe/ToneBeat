package com.tonebeat.rhythm.model

enum class TrainingModeId(val key: String) {
    FOLLOW("follow"),
    RHYTHM("rhythm");

    companion object {
        fun fromKey(key: String?): TrainingModeId =
            entries.firstOrNull { it.key == key } ?: FOLLOW
    }
}
