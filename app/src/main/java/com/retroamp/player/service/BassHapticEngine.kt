package com.retroamp.player.service

import android.content.Context
import android.media.AudioAttributes
import android.media.audiofx.HapticGenerator
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import java.nio.ByteBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Hi-Fi 70 Hz Dual-Band AGC Analog Haptic Engine.
 * - Extracts Sub-Bass Body (30..115 Hz Butterworth LPF) + Rhythmic Mid-Punch (115..350 Hz bandpass)
 *   directly from ExoPlayer's raw PCM stream every ~14 ms (~71 Hz).
 * - Applies rolling Auto-Gain Control (AGC) + fast-attack/smooth-release envelope shaping so
 *   both quiet and loud tracks span the full 0..255 tactile dynamic range.
 * - Streams seamless multi-point continuous waveforms via USAGE_ALARM (full-voltage rail that
 *   bypasses Silent/DND) in two true analog modes:
 *     0 = CONT   (Positive analog mirror: 0..255 proportional to live groove)
 *     1 = INVERT (Negative analog sidechain mirror: 255..0 proportional valleys on beats/bass)
 */
object BassHapticEngine {

    private class DelaySlot {
        @Volatile var ready: Boolean = false
        var fireAtMs: Long = 0L
        var env: Float = 0f
        var fullRms: Float = 0f
    }

    private const val RING_SIZE = 128
    private const val SLICE_MS = 14L
    private val ring = Array(RING_SIZE) { DelaySlot() }
    @Volatile private var writeIdx = 0
    @Volatile private var readIdx = 0

    @Volatile private var enabled: Boolean = false
    @Volatile private var intensity: Float = 0.85f
    @Volatile private var mode: Int = 0           // 0=CONT, 1=INVERT
    @Volatile private var delayMs: Int = 90       // 0..300 ms speaker/BT phase alignment
    @Volatile private var nativeDspEnabled: Boolean = false
    @Volatile private var isPlaying: Boolean = false
    @Volatile private var audioSessionId: Int = 0

    @Volatile private var vibrator: Vibrator? = null
    @Volatile private var hasAmpControl: Boolean = false
    @Volatile private var workerThread: Thread? = null
    @Volatile private var running: Boolean = false
    @Volatile private var nativeGenerator: HapticGenerator? = null

    private val lock = Any()

    // Dual-band 2nd-order Butterworth filters (115 Hz sub-bass + 350 Hz mid-punch) + 25 Hz DC blocker
    private var lastSampleRate = 0
    private var lp1B0 = 0.0; private var lp1B1 = 0.0; private var lp1B2 = 0.0; private var lp1A1 = 0.0; private var lp1A2 = 0.0
    private var lp1X1 = 0.0; private var lp1X2 = 0.0; private var lp1Y1 = 0.0; private var lp1Y2 = 0.0

    private var lp2B0 = 0.0; private var lp2B1 = 0.0; private var lp2B2 = 0.0; private var lp2A1 = 0.0; private var lp2A2 = 0.0
    private var lp2X1 = 0.0; private var lp2X2 = 0.0; private var lp2Y1 = 0.0; private var lp2Y2 = 0.0

    private var dcPrevX = 0.0
    private var dcPrevY = 0.0

    // Audio-thread accumulators + AGC & envelope follower state
    private var subAccumSq = 0.0
    private var punchAccumSq = 0.0
    private var fullAccumSq = 0.0
    private var accumCount = 0
    private var lastWindowMs = 0L
    private var prevPunchRms = 0f
    private var agcPeak = 0.14f
    private var smoothEnv = 0f

    fun isEnabled(): Boolean = enabled

    fun isThudSupported(): Boolean = false

    fun isNativeDspSupported(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            try {
                HapticGenerator.isAvailable()
            } catch (_: Throwable) {
                false
            }
        } else {
            false
        }
    }

    fun init(
        context: Context,
        initialEnabled: Boolean,
        initialIntensity: Float,
        initialMode: Int,
        initialDelayMs: Int,
        @Suppress("UNUSED_PARAMETER") initialResonance: Int = 0,
        @Suppress("UNUSED_PARAMETER") initialResonanceHz: Int = 28,
        @Suppress("UNUSED_PARAMETER") initialThudPunch: Boolean = false,
        initialNativeDsp: Boolean = false
    ) {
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
        mode = initialMode.coerceIn(0, 1)
        delayMs = initialDelayMs.coerceIn(0, 300)
        nativeDspEnabled = initialNativeDsp
        syncNativeDsp()
        updateWorkerState()
    }

    fun configure(
        enabled: Boolean,
        intensity: Float,
        mode: Int,
        delayMs: Int,
        @Suppress("UNUSED_PARAMETER") resonanceMode: Int = 0,
        @Suppress("UNUSED_PARAMETER") resonanceHz: Int = 28,
        @Suppress("UNUSED_PARAMETER") thudPunchEnabled: Boolean = false,
        nativeDspEnabled: Boolean = false
    ) {
        this.enabled = enabled
        this.intensity = intensity.coerceIn(0.4f, 1.5f)
        this.mode = mode.coerceIn(0, 1)
        this.delayMs = delayMs.coerceIn(0, 300)
        this.nativeDspEnabled = nativeDspEnabled
        if (!enabled) {
            reset()
            cancelNow()
        }
        syncNativeDsp()
        updateWorkerState()
    }

    fun attachAudioSession(sessionId: Int) {
        if (sessionId <= 0) return
        audioSessionId = sessionId
        syncNativeDsp()
    }

    fun setPlaying(playing: Boolean) {
        isPlaying = playing
        if (!playing) {
            reset()
            cancelNow()
        }
        syncNativeDsp()
        updateWorkerState()
    }

    fun reset() {
        for (slot in ring) slot.ready = false
        readIdx = writeIdx
        lp1X1 = 0.0; lp1X2 = 0.0; lp1Y1 = 0.0; lp1Y2 = 0.0
        lp2X1 = 0.0; lp2X2 = 0.0; lp2Y1 = 0.0; lp2Y2 = 0.0
        dcPrevX = 0.0; dcPrevY = 0.0
        subAccumSq = 0.0; punchAccumSq = 0.0; fullAccumSq = 0.0; accumCount = 0
        prevPunchRms = 0f
        smoothEnv = 0f
    }

    fun release() {
        isPlaying = false
        running = false
        synchronized(lock) {
            workerThread?.interrupt()
            workerThread = null
            releaseNativeDspLocked()
        }
        reset()
        cancelNow()
    }

    private fun syncNativeDsp() {
        synchronized(lock) {
            val wantNative = enabled && nativeDspEnabled && isPlaying && audioSessionId > 0 && isNativeDspSupported()
            if (wantNative && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (nativeGenerator == null) {
                    try {
                        nativeGenerator = HapticGenerator.create(audioSessionId)?.apply {
                            enabled = true
                        }
                    } catch (_: Throwable) {
                        nativeGenerator = null
                    }
                } else {
                    try {
                        nativeGenerator?.enabled = true
                    } catch (_: Throwable) {}
                }
            } else {
                releaseNativeDspLocked()
            }
        }
    }

    private fun releaseNativeDspLocked() {
        try {
            nativeGenerator?.enabled = false
            nativeGenerator?.release()
        } catch (_: Throwable) {}
        nativeGenerator = null
    }

    private fun updateFilterCoeffs(effectiveRateHz: Int) {
        if (effectiveRateHz == lastSampleRate || effectiveRateHz <= 1000) return
        lastSampleRate = effectiveRateHz
        val fs = effectiveRateHz.toDouble()

        // Band 1: 2nd-order Butterworth Low-Pass at 115 Hz (sub-bass body)
        run {
            val w0 = 2.0 * PI * 115.0 / fs
            val cosW0 = cos(w0)
            val alpha = sin(w0) / (2.0 * 0.70710678)
            val a0 = 1.0 + alpha
            lp1B0 = ((1.0 - cosW0) * 0.5) / a0
            lp1B1 = (1.0 - cosW0) / a0
            lp1B2 = ((1.0 - cosW0) * 0.5) / a0
            lp1A1 = (-2.0 * cosW0) / a0
            lp1A2 = (1.0 - alpha) / a0
        }

        // Band 2: 2nd-order Butterworth Low-Pass at 350 Hz (subtract Band 1 -> 115..350 Hz rhythmic punch)
        run {
            val w0 = 2.0 * PI * 350.0 / fs
            val cosW0 = cos(w0)
            val alpha = sin(w0) / (2.0 * 0.70710678)
            val a0 = 1.0 + alpha
            lp2B0 = ((1.0 - cosW0) * 0.5) / a0
            lp2B1 = (1.0 - cosW0) / a0
            lp2B2 = ((1.0 - cosW0) * 0.5) / a0
            lp2A1 = (-2.0 * cosW0) / a0
            lp2A2 = (1.0 - alpha) / a0
        }
    }

    /**
     * Called directly from EqualizerAudioProcessor.queueInput on the real-time audio thread.
     * Computes ~71 Hz dual-band AGC analog envelopes and enqueues them into the Sync Delay buffer.
     */
    fun pushPcm(buffer: ByteBuffer, sampleRateHz: Int, channels: Int, bytesPerSample: Int, isFloat: Boolean) {
        if (!enabled || !isPlaying || sampleRateHz <= 0) return
        if (nativeDspEnabled && nativeGenerator != null) return

        val chCount = channels.coerceAtLeast(1)
        val bps = bytesPerSample.coerceIn(2, 4)
        val frameBytes = chCount * bps
        val start = buffer.position()
        val limit = buffer.limit()
        if (limit - start < frameBytes) return

        val decimate = 4
        val effRate = (sampleRateHz / decimate).coerceAtLeast(2000)
        updateFilterCoeffs(effRate)

        var pos = start
        val stepBytes = frameBytes * decimate
        while (pos + frameBytes <= limit) {
            val l = readSampleNorm(buffer, pos, bps, isFloat)
            val r = if (chCount >= 2) readSampleNorm(buffer, pos + bps, bps, isFloat) else l
            val mono = ((l + r) * 0.5).toDouble()

            // 25 Hz DC blocker
            val dcOut = mono - dcPrevX + 0.985 * dcPrevY
            dcPrevX = mono
            dcPrevY = dcOut

            // Sub-bass body (30..115 Hz)
            val y1 = lp1B0 * dcOut + lp1B1 * lp1X1 + lp1B2 * lp1X2 - lp1A1 * lp1Y1 - lp1A2 * lp1Y2
            lp1X2 = lp1X1; lp1X1 = dcOut
            lp1Y2 = lp1Y1; lp1Y1 = y1

            // Rhythmic mid-punch (115..350 Hz = LPF350 - LPF115)
            val y2 = lp2B0 * dcOut + lp2B1 * lp2X1 + lp2B2 * lp2X2 - lp2A1 * lp2Y1 - lp2A2 * lp2Y2
            lp2X2 = lp2X1; lp2X1 = dcOut
            lp2Y2 = lp2Y1; lp2Y1 = y2
            val punch = y2 - y1

            subAccumSq += y1 * y1
            punchAccumSq += punch * punch
            fullAccumSq += mono * mono
            accumCount++

            pos += stepBytes
        }

        val now = System.currentTimeMillis()
        if (now - lastWindowMs < SLICE_MS || accumCount < 24) return
        lastWindowMs = now

        val invCount = 1.0 / accumCount.toDouble()
        val subRms = sqrt(subAccumSq * invCount).toFloat().coerceIn(0f, 1.5f)
        val punchRms = sqrt(punchAccumSq * invCount).toFloat().coerceIn(0f, 1.5f)
        val fullRms = sqrt(fullAccumSq * invCount).toFloat().coerceIn(0f, 1.5f)
        subAccumSq = 0.0
        punchAccumSq = 0.0
        fullAccumSq = 0.0
        accumCount = 0

        val punchFlux = (punchRms - prevPunchRms).coerceAtLeast(0f)
        prevPunchRms = punchRms

        // Dual-band groove energy: 65% sub-bass body + 35% mid-punch + crisp transient accent
        val combined = subRms * 0.65f + punchRms * 0.35f + punchFlux * 0.60f

        // Rolling Auto-Gain Control (~2.5s release, fast attack) so quiet & loud songs use full 0..255 range
        if (combined > agcPeak) {
            agcPeak = agcPeak * 0.78f + combined * 0.22f
        } else {
            agcPeak = (agcPeak * 0.994f).coerceAtLeast(0.06f)
        }

        val rawNorm = (combined / agcPeak).coerceIn(0f, 1.25f)
        // Fast-attack / smooth-release analog envelope follower
        val coeff = if (rawNorm > smoothEnv) 0.78f else 0.24f
        smoothEnv += (rawNorm - smoothEnv) * coeff
        val shaped = smoothEnv.coerceIn(0f, 1f).toDouble().pow(0.75).toFloat()

        val idx = writeIdx % RING_SIZE
        val slot = ring[idx]
        slot.fireAtMs = now + delayMs.toLong()
        slot.env = shaped
        slot.fullRms = fullRms
        slot.ready = true
        writeIdx = (writeIdx + 1) and 0x3FFFFFFF
    }

    private fun readSampleNorm(buf: ByteBuffer, offset: Int, bps: Int, isFloat: Boolean): Float {
        return when {
            isFloat && bps == 4 -> buf.getFloat(offset).coerceIn(-1f, 1f)
            bps == 2 -> (buf.getShort(offset).toFloat() / 32768f).coerceIn(-1f, 1f)
            bps == 3 -> {
                val b0 = buf.get(offset).toInt() and 0xFF
                val b1 = buf.get(offset + 1).toInt() and 0xFF
                val b2 = buf.get(offset + 2).toInt()
                val s24 = (b2 shl 16) or (b1 shl 8) or b0
                (s24.toFloat() / 8388608f).coerceIn(-1f, 1f)
            }
            bps == 4 -> (buf.getInt(offset).toFloat() / 2147483648f).coerceIn(-1f, 1f)
            else -> 0f
        }
    }

    private fun cancelNow() {
        try {
            vibrator?.cancel()
        } catch (_: Throwable) {}
    }

    private fun updateWorkerState() {
        val useCustom = enabled && isPlaying && (vibrator?.hasVibrator() == true) && !(nativeDspEnabled && nativeGenerator != null)
        synchronized(lock) {
            if (useCustom && !running) {
                running = true
                val t = Thread({ runLoop() }, "RetroAmp-HiFiHaptics").apply {
                    isDaemon = true
                    priority = Thread.NORM_PRIORITY + 1
                }
                workerThread = t
                t.start()
            } else if (!useCustom && running) {
                running = false
                workerThread?.interrupt()
                workerThread = null
                cancelNow()
            }
        }
    }

    private fun runLoop() {
        // Full-voltage USAGE_ALARM rail: bypasses Silent Mode & Do Not Disturb on Samsung One UI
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

        val maxBatch = 6
        val envBatch = FloatArray(maxBatch)
        var batchCount = 0
        var batchMaxFull = 0f
        var lastDispatchMs = 0L
        var lastAudioMs = 0L
        var motorActive = false

        while (running && enabled && isPlaying) {
            try {
                val vib = vibrator ?: break
                val now = System.currentTimeMillis()

                // Drain due ~14 ms slices from the Sync Delay ring buffer
                var guard = 0
                while (guard < RING_SIZE && batchCount < maxBatch) {
                    val slot = ring[readIdx % RING_SIZE]
                    if (!slot.ready) break
                    if (slot.fireAtMs > now) break
                    if (now - slot.fireAtMs <= 220L) {
                        envBatch[batchCount++] = slot.env
                        if (slot.fullRms > batchMaxFull) batchMaxFull = slot.fullRms
                    }
                    slot.ready = false
                    readIdx = (readIdx + 1) and 0x3FFFFFFF
                    guard++
                }

                // Dispatch a seamless 70 Hz multi-point waveform chunk every ~56 ms (4 slices)
                val readyToFlush = (batchCount >= 4) || (batchCount >= 2 && (now - lastDispatchMs) >= 48L)
                if (readyToFlush) {
                    if (batchMaxFull > 0.012f) {
                        lastAudioMs = now
                        val curMode = mode
                        val n = batchCount
                        // Leading 0L delay + N x 14ms analog slices + 450ms seamless trailing hold
                        val timings = LongArray(n + 2)
                        val amps = IntArray(n + 2)
                        timings[0] = 0L
                        amps[0] = 0

                        val maxAmp = when {
                            intensity <= 0.65f -> 190
                            intensity <= 1.00f -> 232
                            else -> 255
                        }
                        val floorAmp = when {
                            intensity <= 0.65f -> 18
                            intensity <= 1.00f -> 30
                            else -> 42
                        }
                        val invDepth = when {
                            intensity <= 0.65f -> 0.85f
                            intensity <= 1.00f -> 0.96f
                            else -> 1.00f
                        }

                        var lastAmp = 0
                        for (i in 0 until n) {
                            val e = envBatch[i].coerceIn(0f, 1f)
                            val a = if (!hasAmpControl) {
                                if (curMode == 1) {
                                    if (e > 0.65f) 0 else VibrationEffect.DEFAULT_AMPLITUDE
                                } else {
                                    if (e > 0.25f) VibrationEffect.DEFAULT_AMPLITUDE else 0
                                }
                            } else if (curMode == 1) {
                                // INVERT: Negative analog / sidechain mirror (255 -> proportional valleys -> 0 on heavy hits)
                                val inv = (1.0f - e * invDepth).coerceIn(0f, 1f)
                                if (inv < 0.14f) 0 else (inv * maxAmp.toFloat()).toInt().coerceIn(0, 255)
                            } else {
                                // CONT: Positive analog mirror (0 -> smooth floor -> 255 on peaks)
                                if (e < 0.04f) 0 else (floorAmp + (e * (maxAmp - floorAmp).toFloat()).toInt()).coerceIn(1, 255)
                            }
                            timings[i + 1] = SLICE_MS
                            amps[i + 1] = a
                            lastAmp = a
                        }
                        timings[n + 1] = 450L
                        amps[n + 1] = lastAmp

                        val effect = VibrationEffect.createWaveform(timings, amps, -1)
                        dispatchEffect(vib, effect, highPowerVibAttrs, legacyAlarmAttrs)
                        motorActive = true
                        lastDispatchMs = now
                    } else if (motorActive && (now - lastAudioMs) > 400L) {
                        cancelNow()
                        motorActive = false
                    }
                    batchCount = 0
                    batchMaxFull = 0f
                } else if (motorActive && lastAudioMs > 0L && (now - lastAudioMs) > 500L) {
                    cancelNow()
                    motorActive = false
                }

                Thread.sleep(7L)
            } catch (_: InterruptedException) {
                break
            } catch (_: Throwable) {
                try { Thread.sleep(25L) } catch (_: InterruptedException) { break }
            }
        }
        cancelNow()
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
