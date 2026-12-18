package com.tonebeat.rhythm.time

fun interface MonotonicClock {
    fun nowMs(): Long
}
