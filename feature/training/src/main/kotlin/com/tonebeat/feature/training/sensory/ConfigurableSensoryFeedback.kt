package com.tonebeat.feature.training.sensory

import com.tonebeat.rhythm.sensory.SensoryFeedback

interface ConfigurableSensoryFeedback : SensoryFeedback {
    fun configure(hapticsEnabled: Boolean, soundEnabled: Boolean)
}
