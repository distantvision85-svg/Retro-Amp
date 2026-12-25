package com.retroamp.player.service

import android.content.Context
import android.media.AudioAttributes
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import kotlin.math.pow

/**
 * Real-time Beat-Locked Sub-Bass Haptic Sync Engine.
 * Samples AudioVisAnalyzer at 60 Hz for sub-bass spectral flux & beat onsets,
 * firing uninterrupted full-excursion vibration slams (55..110 ms, up to 255 amplitude)
 * so the LRA/ERM motor reaches peak resonant power on every kick and bass drop
 * without being choked by rapid re-triggers.
 */
object BassHapticEngine {

    @Volatile private var enabled: Boolean = false
    @Volatile private var intensity: Float = 0.85f
    @Volatile private var mode: Int = 1 // 0=KICK, 1=SUB-BASS, 2=FULL
    @Volatile private var isPlaying: Boolean = false

    @Volatile private var vibrator: Vibrator? = null
    @Volatile private var hasAmpControl: Boolean = false
    @Volatile private var workerThread: Thread? = null
    @Volatile private var running: Boolean = false

    private val lock = Any()

    fun init(context: Context, initialEnabled: Boolean, initialIntensity: Float, initialMode: Int) {
        val appCtx = context.applicationContext
        val vib = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = appCtx.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vm?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            appCtx.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
        vibrator = vib
        hasAmpControl = vib?.hasAmplitudeControl() == true
        enabled = initialEnabled
        intensity = initialIntensity.coerceIn(0.4f, 1.5f)
        mode = initialMode.coerceIn(0, 2)
        updateWorkerState()
    }

    fun configure(enabled: Boolean, intensity: Float, mode: Int) {
        this.enabled = enabled
        this.intensity = intensity.coerceIn(0.4f, 1.5f)
        this.mode = mode.coerceIn(0, 2)
        if (!enabled) {
            cancelNow()
        }
        updateWorkerState()
    }

    fun setPlaying(playing: Boolean) {
        isPlaying = playing
        if (!playing) {
            cancelNow()
        }
        updateWorkerState()
    }

    fun release() {
        isPlaying = false
        running = false
        synchronized(lock) {
            workerThread?.interrupt()
            workerThread = null
        }
        cancelNow()
    }

    private fun cancelNow() {
        try {
            vibrator?.cancel()
        } catch (_: Throwable) {}
    }

    private fun updateWorkerState() {
        val shouldRun = enabled && isPlaying && (vibrator?.hasVibrator() == true)
        synchronized(lock) {
            if (shouldRun && !running) {
                running = true
                val t = Thread({ runLoop() }, "RetroAmp-BassHaptic").apply {
                    isDaemon = true
                    priority = Thread.NORM_PRIORITY + 1
                }
                workerThread = t
                t.start()
            } else if (!shouldRun && running) {
                running = false
                workerThread?.interrupt()
                workerThread = null
                cancelNow()
            }
        }
    }

    private fun runLoop() {
        val mediaVibAttrs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            VibrationAttributes.Builder()
                .setUsage(VibrationAttributes.USAGE_MEDIA)
                .build()
        } else {
            null
        }
        @Suppress("DEPRECATION")
        val legacyAudioAttrs = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build()
        } else {
            null
        }

        var subAvg = 0.14f
        var prevSub = 0f
        var prevBeat = 0f
        var busyUntilMs = 0L
        var lastBeatSlamMs = 0L

        while (running && enabled && isPlaying) {
            try {
                val vib = vibrator ?: break
                val now = System.currentTimeMillis()
                val frame = AudioVisAnalyzer.latestFrame
                val ageMs = now - frame.timestampMs

                if (ageMs in 0..240L && frame.spectrum64.size >= 8) {
                    // Sub-bass energy (lowest 6 FFT bins ~ 20..120 Hz)
                    var subSum = 0f
                    for (i in 0 until 6) subSum += frame.spectrum64[i]
                    val subBass = (subSum / 6f).coerceIn(0f, 1f)
                    val bass = frame.bass.coerceIn(0f, 1f)
                    val mid = frame.mid.coerceIn(0f, 1f)
                    val beat = frame.beat.coerceIn(0f, 1f)

                    // Positive spectral flux detects crisp kick drum & bass-drop onsets
                    val subFlux = (subBass - prevSub).coerceAtLeast(0f)
                    val beatRising = (beat - prevBeat) > 0.06f && beat > 0.22f
                    val subRatio = if (subAvg > 0.03f) subBass / subAvg else 0f
                    subAvg = subAvg * 0.90f + subBass * 0.10f
                    prevSub = subBass
                    prevBeat = beat

                    val isBeatOnset = (beatRising || (subRatio > 1.16f && subFlux > 0.045f && subBass > 0.20f))
                    val minBeatGapMs = 115L // supports up to ~260 BPM double-kicks without smearing beats
                    val curMode = mode
                    // Boost intensity curve so LOW=0.72, MED=1.02, MAX=1.40 (full 255 hardware slam!)
                    val powerScale = when {
                        intensity <= 0.65f -> 0.72f
                        intensity <= 1.00f -> 1.02f
                        else -> 1.40f
                    }

                    if (isBeatOnset && (now - lastBeatSlamMs) >= minBeatGapMs) {
                        // HARD BEAT-LOCKED SLAM: uninterrupted pulse so motor hits full peak excursion
                        val hitStrength = ((subBass * 0.55f + beat * 0.65f + subFlux * 1.4f).coerceIn(0.25f, 1.0f))
                        val boosted = (hitStrength.toDouble().pow(0.55).toFloat() * powerScale).coerceIn(0.35f, 1.0f)
                        val amp = (boosted * 255f).toInt().coerceIn(110, 255)
                        val slamMs = when (curMode) {
                            0 -> (58L + (hitStrength * 26f).toLong()) // KICK: tight 58..84 ms punch
                            2 -> (72L + (hitStrength * 34f).toLong()) // FULL: heavy 72..106 ms thump
                            else -> (66L + (hitStrength * 32f).toLong()) // SUB-BASS: resonant 66..98 ms slam
                        }

                        if (curMode == 1 && hitStrength > 0.55f && hasAmpControl) {
                            // Two-stage sub-bass punch + resonant tail waveform for table/desk conduction
                            val tailAmp = (amp * 0.68f).toInt().coerceIn(70, 220)
                            vibrateWaveform(
                                vib,
                                longArrayOf(0L, slamMs, 26L),
                                intArrayOf(0, amp, tailAmp),
                                mediaVibAttrs,
                                legacyAudioAttrs
                            )
                            busyUntilMs = now + slamMs + 22L
                        } else {
                            vibrateOneShot(
                                vib,
                                slamMs,
                                if (hasAmpControl) amp else VibrationEffect.DEFAULT_AMPLITUDE,
                                mediaVibAttrs,
                                legacyAudioAttrs
                            )
                            busyUntilMs = now + slamMs - 4L
                        }
                        lastBeatSlamMs = now
                    } else if (now >= busyUntilMs && curMode != 0) {
                        // Between beats (SUB-BASS & FULL modes): sustain deep 808 / bass rumble when holding heavy
                        val sustainEnergy = if (curMode == 2) {
                            (subBass * 0.55f + bass * 0.35f + mid * 0.25f)
                        } else {
                            (subBass * 0.72f + bass * 0.35f)
                        }
                        val gate = if (curMode == 2) 0.28f else 0.34f
                        if (sustainEnergy > gate) {
                            val norm = ((sustainEnergy - gate) / (1.0f - gate)).coerceIn(0f, 1f)
                            val boosted = (norm.toDouble().pow(0.65).toFloat() * powerScale * 0.85f).coerceIn(0.25f, 0.96f)
                            val amp = (boosted * 255f).toInt().coerceIn(85, 245)
                            val holdMs = 52L
                            vibrateOneShot(
                                vib,
                                holdMs,
                                if (hasAmpControl) amp else VibrationEffect.DEFAULT_AMPLITUDE,
                                mediaVibAttrs,
                                legacyAudioAttrs
                            )
                            busyUntilMs = now + holdMs - 4L
                        }
                    }
                } else {
                    prevSub = 0f
                    prevBeat = 0f
                    if (now >= busyUntilMs) {
                        cancelNow()
                    }
                }

                Thread.sleep(16L) // 60 Hz beat-onset detection
            } catch (_: InterruptedException) {
                break
            } catch (_: Throwable) {
                try { Thread.sleep(40L) } catch (_: InterruptedException) { break }
            }
        }
        cancelNow()
    }

    private fun vibrateOneShot(
        vib: Vibrator,
        durationMs: Long,
        amplitude: Int,
        mediaVibAttrs: VibrationAttributes?,
        legacyAudioAttrs: AudioAttributes?
    ) {
        val effect = VibrationEffect.createOneShot(durationMs.coerceIn(24L, 120L), amplitude)
        dispatchEffect(vib, effect, mediaVibAttrs, legacyAudioAttrs)
    }

    private fun vibrateWaveform(
        vib: Vibrator,
        timings: LongArray,
        amplitudes: IntArray,
        mediaVibAttrs: VibrationAttributes?,
        legacyAudioAttrs: AudioAttributes?
    ) {
        val effect = VibrationEffect.createWaveform(timings, amplitudes, -1)
        dispatchEffect(vib, effect, mediaVibAttrs, legacyAudioAttrs)
    }

    private fun dispatchEffect(
        vib: Vibrator,
        effect: VibrationEffect,
        mediaVibAttrs: VibrationAttributes?,
        legacyAudioAttrs: AudioAttributes?
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && mediaVibAttrs != null) {
            vib.vibrate(effect, mediaVibAttrs)
        } else if (legacyAudioAttrs != null) {
            @Suppress("DEPRECATION")
            vib.vibrate(effect, legacyAudioAttrs)
        } else {
            vib.vibrate(effect)
        }
    }
}
