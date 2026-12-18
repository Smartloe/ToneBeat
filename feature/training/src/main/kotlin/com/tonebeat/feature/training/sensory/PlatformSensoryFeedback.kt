package com.tonebeat.feature.training.sensory

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.SoundPool
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.tonebeat.feature.training.R
import com.tonebeat.rhythm.model.PresetId
import com.tonebeat.rhythm.model.TrainingPhase
import com.tonebeat.rhythm.model.TrainingPreset
import java.util.concurrent.ConcurrentHashMap

/**
 * Android implementation of phase cues. Vibrations use the touch usage so
 * they follow system haptic/silent policy instead of forcing through alarms.
 * Sounds use sonification usage and are off by default.
 *
 * Strength constants live here so device tuning never spills into the engine.
 */
class PlatformSensoryFeedback(
    context: Context,
) : ConfigurableSensoryFeedback {
    private val appContext = context.applicationContext
    private val vibrator: Vibrator? = resolveVibrator(appContext)

    @Volatile
    private var hapticsEnabled: Boolean = true

    @Volatile
    private var soundEnabled: Boolean = false

    @Volatile
    private var sessionActive: Boolean = false

    private var musicPlayer: MediaPlayer? = null
    private var musicResId: Int = 0

    @Volatile
    private var currentPresetId: PresetId = PresetId.BEGINNER

    private val audioAttributes: AudioAttributes = AudioAttributes.Builder()
        // Media usage keeps cues and music audible when system touch sounds are
        // off; volume follows the phone's media volume. DND still applies.
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
        .build()

    private val loadedSamples = ConcurrentHashMap<Int, Int>()
    private val soundPool: SoundPool = SoundPool.Builder()
        .setMaxStreams(2)
        .setAudioAttributes(audioAttributes)
        .build()

    init {
        soundPool.setOnLoadCompleteListener { _, sampleId, status ->
            if (status == 0) loadedSamples[sampleId] = sampleId
        }
    }

    private val contractSound = load(R.raw.cue_contract)
    private val holdSound = load(R.raw.cue_hold)
    private val relaxSound = load(R.raw.cue_relax)
    private val completeSound = load(R.raw.cue_complete)

    override fun configure(hapticsEnabled: Boolean, soundEnabled: Boolean) {
        this.hapticsEnabled = hapticsEnabled
        this.soundEnabled = soundEnabled
        if (!soundEnabled) stopMusic() else startMusicIfAllowed()
    }

    override fun onSessionActiveChanged(active: Boolean, preset: TrainingPreset?) {
        if (preset != null) currentPresetId = preset.id
        sessionActive = active
        if (active) startMusicIfAllowed() else stopMusic()
    }

    override fun previewSound() {
        playSample(contractSound)
    }

    private fun startMusicIfAllowed() {
        if (!soundEnabled || !sessionActive) return
        val desired = when (currentPresetId) {
            PresetId.ADVANCED -> R.raw.music_advanced
            PresetId.BEGINNER -> R.raw.music_beginner
        }
        var player = musicPlayer
        if (player != null && musicResId != desired) {
            stopMusic()
            player.release()
            musicPlayer = null
            player = null
        }
        val activePlayer = player ?: runCatching {
            MediaPlayer.create(appContext, desired, audioAttributes, 0)
        }.getOrNull()?.also { created ->
            created.isLooping = true
            created.setVolume(MUSIC_VOLUME, MUSIC_VOLUME)
            musicResId = desired
            musicPlayer = created
        }
        if (activePlayer == null) return
        runCatching {
            if (!activePlayer.isPlaying) {
                activePlayer.seekTo(0)
                activePlayer.start()
            }
        }
    }

    private fun stopMusic() {
        musicPlayer?.let { player ->
            runCatching {
                if (player.isPlaying) {
                    player.pause()
                    player.seekTo(0)
                }
            }
        }
    }

    override fun onPhaseCue(phase: TrainingPhase) {
        when (phase) {
            TrainingPhase.CONTRACT -> {
                vibrate(oneShot(32L, AMP_CONTRACT))
                play(contractSound)
            }

            TrainingPhase.HOLD -> {
                vibrate(
                    waveform(
                        longArrayOf(0L, 26L, 64L, 26L),
                        intArrayOf(0, AMP_HOLD, 0, AMP_HOLD),
                    ),
                )
                play(holdSound)
            }

            TrainingPhase.RELAX -> {
                vibrate(oneShot(60L, AMP_RELAX))
                play(relaxSound)
            }

            else -> Unit
        }
    }

    override fun onCompleted() {
        vibrate(
            waveform(
                longArrayOf(0L, 36L, 72L, 36L, 72L, 96L),
                intArrayOf(0, AMP_COMPLETE_1, 0, AMP_COMPLETE_2, 0, AMP_COMPLETE_3),
            ),
        )
        play(completeSound)
    }

    fun release() {
        stopMusic()
        musicPlayer?.release()
        musicPlayer = null
        soundPool.release()
        loadedSamples.clear()
    }

    private fun load(resId: Int): Int = soundPool.load(appContext, resId, 1)

    private fun play(sampleId: Int) {
        if (!soundEnabled) return
        playSample(sampleId)
    }

    private fun playSample(sampleId: Int) {
        if (!loadedSamples.containsKey(sampleId)) return
        runCatching {
            soundPool.play(sampleId, SOUND_VOLUME, SOUND_VOLUME, 1, 0, 1f)
        }
    }

    private fun vibrate(effect: VibrationEffect) {
        val device = vibrator ?: return
        if (!hapticsEnabled) return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                device.vibrate(
                    effect,
                    VibrationAttributes.createForUsage(VibrationAttributes.USAGE_TOUCH),
                )
            } else {
                device.vibrate(effect)
            }
        }
    }

    private fun oneShot(durationMs: Long, amplitude: Int): VibrationEffect =
        if (hasAmplitudeControl()) {
            VibrationEffect.createOneShot(durationMs, amplitude)
        } else {
            VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE)
        }

    private fun waveform(timings: LongArray, amplitudes: IntArray): VibrationEffect =
        if (hasAmplitudeControl()) {
            VibrationEffect.createWaveform(timings, amplitudes, -1)
        } else {
            VibrationEffect.createWaveform(timings, -1)
        }

    private fun hasAmplitudeControl(): Boolean =
        runCatching { vibrator?.hasAmplitudeControl() == true }.getOrDefault(false)

    companion object {
        private const val SOUND_VOLUME = 0.7f
        private const val MUSIC_VOLUME = 0.55f
        private const val AMP_CONTRACT = 130
        private const val AMP_HOLD = 110
        private const val AMP_RELAX = 80
        private const val AMP_COMPLETE_1 = 100
        private const val AMP_COMPLETE_2 = 130
        private const val AMP_COMPLETE_3 = 155

        private fun resolveVibrator(context: Context): Vibrator? =
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    val manager = context.getSystemService(VibratorManager::class.java)
                    manager?.defaultVibrator
                } else {
                    @Suppress("DEPRECATION")
                    context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                }
            }.getOrNull()
    }
}
