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
 * Real-time Sub-Bass & Beat Haptic Sync Engine.
 * Drives the phone's linear resonant actuator / vibration motor directly from
 * AudioVisAnalyzer's 60 Hz FFT sub-bass & beat envelope so the phone acts as a
 * tactile bass transducer when held or placed on resonant surfaces (wood, desks, tables).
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
        intensity = initialIntensity.coerceIn(0.4f, 1.4f)
        mode = initialMode.coerceIn(0, 2)
        updateWorkerState()
    }

    fun configure(enabled: Boolean, intensity: Float, mode: Int) {
        this.enabled = enabled
        this.intensity = intensity.coerceIn(0.4f, 1.4f)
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

        var smoothEnergy = 0f
        var silentFrames = 0

        while (running && enabled && isPlaying) {
            try {
                val vib = vibrator ?: break
                val frame = AudioVisAnalyzer.latestFrame
                val ageMs = System.currentTimeMillis() - frame.timestampMs

                if (ageMs in 0..240L && frame.spectrum64.size >= 6) {
                    // Sub-bass (lowest 6 log FFT bins ~ 20..120 Hz)
                    var subSum = 0f
                    for (i in 0 until 6) subSum += frame.spectrum64[i]
                    val subBass = (subSum / 6f).coerceIn(0f, 1f)
                    val bass = frame.bass.coerceIn(0f, 1f)
                    val mid = frame.mid.coerceIn(0f, 1f)
                    val beat = frame.beat.coerceIn(0f, 1f)

                    val curMode = mode
                    val rawEnergy: Float
                    val gate: Float
                    val baseDurMs: Long
                    when (curMode) {
                        0 -> { // KICK: crisp drum & drop thumps
                            rawEnergy = (beat * 0.78f + subBass * 0.36f).coerceIn(0f, 1.2f)
                            gate = 0.24f
                            baseDurMs = 26L
                        }
                        2 -> { // FULL: broad bass + low-mid surface conduction
                            rawEnergy = (subBass * 0.50f + bass * 0.36f + mid * 0.26f + beat * 0.36f).coerceIn(0f, 1.25f)
                            gate = 0.12f
                            baseDurMs = 38L
                        }
                        else -> { // 1 = SUB-BASS: continuous resonant sub-bass + kick punch
                            rawEnergy = (subBass * 0.64f + bass * 0.32f + beat * 0.44f).coerceIn(0f, 1.25f)
                            gate = 0.15f
                            baseDurMs = 36L
                        }
                    }

                    // Fast attack, controlled release so beats stay punchy and rolling bass sustains smoothly
                    smoothEnergy = if (rawEnergy >= smoothEnergy) {
                        smoothEnergy * 0.20f + rawEnergy * 0.80f
                    } else {
                        smoothEnergy * 0.62f + rawEnergy * 0.38f
                    }

                    if (smoothEnergy > gate) {
                        silentFrames = 0
                        val norm = ((smoothEnergy - gate) / (1.0f - gate).coerceAtLeast(0.2f)).coerceIn(0f, 1.2f)
                        val shaped = (norm.toDouble().pow(1.12).toFloat() * intensity).coerceIn(0f, 1f)
                        val durMs = baseDurMs + (beat * 12f).toLong()

                        if (hasAmpControl) {
                            val amp = (shaped * 255f).toInt().coerceIn(18, 255)
                            vibrateOneShot(vib, durMs, amp, mediaVibAttrs, legacyAudioAttrs)
                        } else if (shaped > 0.35f) {
                            vibrateOneShot(vib, durMs, VibrationEffect.DEFAULT_AMPLITUDE, mediaVibAttrs, legacyAudioAttrs)
                        }
                    } else {
                        silentFrames++
                        if (silentFrames == 2) {
                            cancelNow()
                        }
                    }
                } else {
                    smoothEnergy *= 0.5f
                    silentFrames++
                    if (silentFrames == 2) {
                        cancelNow()
                    }
                }

                Thread.sleep(28L)
            } catch (_: InterruptedException) {
                break
            } catch (_: Throwable) {
                try { Thread.sleep(60L) } catch (_: InterruptedException) { break }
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
        val effect = VibrationEffect.createOneShot(durationMs.coerceIn(16L, 65L), amplitude)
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
