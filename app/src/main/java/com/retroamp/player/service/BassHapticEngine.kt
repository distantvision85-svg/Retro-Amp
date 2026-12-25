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
 * Full-Power PWM (Pulse Width Modulation) Beat-Locked Sub-Bass Haptic Engine.
 * Uses Android's USAGE_ALARM haptic channel (full ringtone/alarm motor voltage, bypassing
 * throttled Media Vibration caps on One UI / Android 13+) and drives EVERY active pulse at
 * maximum 255 amplitude while modulating pulse width (duty cycle) to match the exact bass
 * heaviness and beat rhythm for strong surface-conducted bass.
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
        // USAGE_ALARM delivers 100% full ringtone/alarm hardware voltage (bypasses Media haptic throttling)
        val highPowerVibAttrs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            VibrationAttributes.Builder()
                .setUsage(VibrationAttributes.USAGE_ALARM)
                .build()
        } else {
            null
        }
        @Suppress("DEPRECATION")
        val legacyAlarmAttrs = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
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
                    var subSum = 0f
                    for (i in 0 until 6) subSum += frame.spectrum64[i]
                    val subBass = (subSum / 6f).coerceIn(0f, 1f)
                    val bass = frame.bass.coerceIn(0f, 1f)
                    val mid = frame.mid.coerceIn(0f, 1f)
                    val beat = frame.beat.coerceIn(0f, 1f)

                    val subFlux = (subBass - prevSub).coerceAtLeast(0f)
                    val beatRising = (beat - prevBeat) > 0.055f && beat > 0.20f
                    val subRatio = if (subAvg > 0.03f) subBass / subAvg else 0f
                    subAvg = subAvg * 0.90f + subBass * 0.10f
                    prevSub = subBass
                    prevBeat = beat

                    val isBeatOnset = (beatRising || (subRatio > 1.15f && subFlux > 0.04f && subBass > 0.18f))
                    val minBeatGapMs = 135L
                    val curMode = mode
                    val fullAmp = if (hasAmpControl) 255 else VibrationEffect.DEFAULT_AMPLITUDE

                    // Intensity maps directly to PWM duty cycle (LOW=0.58, MED=0.82, MAX=1.00 full solid slam)
                    val dutyScale = when {
                        intensity <= 0.65f -> 0.58f
                        intensity <= 1.00f -> 0.82f
                        else -> 1.00f
                    }

                    if (isBeatOnset && (now - lastBeatSlamMs) >= minBeatGapMs) {
                        // FULL-POWER PWM BEAT SLAM (all ON pulses at 255 ringtone/alarm strength!)
                        val hit = ((subBass * 0.55f + beat * 0.65f + subFlux * 1.4f).coerceIn(0.25f, 1.0f))
                        val duty = (hit.toDouble().pow(0.55).toFloat() * dutyScale).coerceIn(0.42f, 1.0f)

                        if (duty >= 0.88f) {
                            // MAX / heavy drop: solid ringtone-class slam (105..155 ms continuous @ 255!)
                            val slamMs = when (curMode) {
                                0 -> (95L + (hit * 35f).toLong())   // KICK: 95..130 ms hard slam
                                2 -> (115L + (hit * 45f).toLong())  // FULL: 115..160 ms heavy slam
                                else -> (110L + (hit * 45f).toLong()) // SUB-BASS: 110..155 ms resonant slam
                            }
                            vibrateOneShot(vib, slamMs, fullAmp, highPowerVibAttrs, legacyAlarmAttrs)
                            busyUntilMs = now + slamMs - 6L
                        } else {
                            // PWM 3-pulse burst at 255 amplitude: duty cycle controls perceived punch & bass warmth
                            val periodMs = 34L
                            val onMs = (periodMs * duty).toLong().coerceIn(14L, 30L)
                            val offMs = (periodMs - onMs).coerceIn(4L, 20L)
                            val leadOnMs = (onMs + 18L).coerceAtMost(48L)
                            val timings = longArrayOf(0L, leadOnMs, offMs, onMs, offMs, onMs)
                            val amps = intArrayOf(0, fullAmp, 0, fullAmp, 0, fullAmp)
                            val totalMs = leadOnMs + offMs + onMs + offMs + onMs
                            vibrateWaveform(vib, timings, amps, highPowerVibAttrs, legacyAlarmAttrs)
                            busyUntilMs = now + totalMs - 6L
                        }
                        lastBeatSlamMs = now
                    } else if (now >= busyUntilMs && curMode != 0) {
                        // Between beats (SUB-BASS & FULL): PWM rolling sub-bass wave at full 255 amplitude
                        val sustainEnergy = if (curMode == 2) {
                            (subBass * 0.52f + bass * 0.36f + mid * 0.25f)
                        } else {
                            (subBass * 0.72f + bass * 0.35f)
                        }
                        val gate = if (curMode == 2) 0.24f else 0.30f
                        if (sustainEnergy > gate) {
                            val norm = ((sustainEnergy - gate) / (1.0f - gate)).coerceIn(0f, 1f)
                            val duty = (norm.toDouble().pow(0.65).toFloat() * dutyScale).coerceIn(0.32f, 0.92f)
                            val periodMs = 38L
                            val onMs = (periodMs * duty).toLong().coerceIn(12L, 34L)
                            val offMs = (periodMs - onMs).coerceIn(4L, 26L)
                            // 2-cycle PWM sub-bass carrier (~76 ms) keeps motor resonant on wood/table surfaces
                            val timings = longArrayOf(0L, onMs, offMs, onMs)
                            val amps = intArrayOf(0, fullAmp, 0, fullAmp)
                            val totalMs = onMs + offMs + onMs
                            vibrateWaveform(vib, timings, amps, highPowerVibAttrs, legacyAlarmAttrs)
                            busyUntilMs = now + totalMs - 6L
                        }
                    }
                } else {
                    prevSub = 0f
                    prevBeat = 0f
                    if (now >= busyUntilMs) {
                        cancelNow()
                    }
                }

                Thread.sleep(16L)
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
        highPowerVibAttrs: VibrationAttributes?,
        legacyAlarmAttrs: AudioAttributes?
    ) {
        val effect = VibrationEffect.createOneShot(durationMs.coerceIn(24L, 180L), amplitude)
        dispatchEffect(vib, effect, highPowerVibAttrs, legacyAlarmAttrs)
    }

    private fun vibrateWaveform(
        vib: Vibrator,
        timings: LongArray,
        amplitudes: IntArray,
        highPowerVibAttrs: VibrationAttributes?,
        legacyAlarmAttrs: AudioAttributes?
    ) {
        val effect = VibrationEffect.createWaveform(timings, amplitudes, -1)
        dispatchEffect(vib, effect, highPowerVibAttrs, legacyAlarmAttrs)
    }

    private fun dispatchEffect(
        vib: Vibrator,
        effect: VibrationEffect,
        highPowerVibAttrs: VibrationAttributes?,
        legacyAlarmAttrs: AudioAttributes?
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && highPowerVibAttrs != null) {
            vib.vibrate(effect, highPowerVibAttrs)
        } else if (legacyAlarmAttrs != null) {
            @Suppress("DEPRECATION")
            vib.vibrate(effect, legacyAlarmAttrs)
        } else {
            vib.vibrate(effect)
        }
    }
}
