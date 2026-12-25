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
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Harmonic Resonance Sub-Bass Haptic Engine.
 * - Dedicated time-domain 2nd-order Butterworth Low-Pass Filter (30..110 Hz) directly on raw PCM
 *   for millisecond-accurate kick & 808 sub-bass isolation (zero vocal/mid-range bleed).
 * - Live zero-crossing bass fundamental pitch tracker (38..110 Hz) for sub-harmonic PWM locking.
 * - Lock-free Sync Delay ring buffer (0..300 ms) to align motor onset with speaker/Bluetooth output.
 * - Full-voltage USAGE_ALARM harmonic decay envelopes (255 -> 205 -> 135) + tunable surface resonance.
 * - Optional Android 12+ native HapticGenerator DSP hook when supported by device firmware.
 */
object BassHapticEngine {

    private class DelaySlot {
        @Volatile var ready: Boolean = false
        var fireAtMs: Long = 0L
        var subRms: Float = 0f
        var fullRms: Float = 0f
        var kickFlux: Float = 0f
        var pitchHz: Float = 60f
        var isOnset: Boolean = false
    }

    private const val RING_SIZE = 64
    private val ring = Array(RING_SIZE) { DelaySlot() }
    @Volatile private var writeIdx = 0
    @Volatile private var readIdx = 0

    @Volatile private var enabled: Boolean = false
    @Volatile private var intensity: Float = 0.85f
    @Volatile private var mode: Int = 1           // 0=KICK, 1=SUB-BASS, 2=FULL
    @Volatile private var delayMs: Int = 90       // 0..300 ms speaker/BT phase alignment
    @Volatile private var resonanceMode: Int = 0  // 0=AUTO PITCH, 1=WOOD, 2=DESK, 3=TIGHT, 4=MANUAL
    @Volatile private var resonanceHz: Int = 28   // 15..75 Hz continuous live surface resonance sweep
    @Volatile private var thudPunchEnabled: Boolean = true
    @Volatile private var nativeDspEnabled: Boolean = false
    @Volatile private var isPlaying: Boolean = false
    @Volatile private var audioSessionId: Int = 0

    @Volatile private var vibrator: Vibrator? = null
    @Volatile private var hasAmpControl: Boolean = false
    @Volatile private var supportsThud: Boolean = false
    @Volatile private var supportsLowTick: Boolean = false
    @Volatile private var workerThread: Thread? = null
    @Volatile private var running: Boolean = false
    @Volatile private var nativeGenerator: HapticGenerator? = null

    private val lock = Any()

    // Time-domain 2nd-order Butterworth low-pass (110 Hz) + DC blocker (25 Hz) state (audio thread only)
    private var lastSampleRate = 0
    private var lpB0 = 0.0
    private var lpB1 = 0.0
    private var lpB2 = 0.0
    private var lpA1 = 0.0
    private var lpA2 = 0.0
    private var lpX1 = 0.0
    private var lpX2 = 0.0
    private var lpY1 = 0.0
    private var lpY2 = 0.0
    private var dcPrevX = 0.0
    private var dcPrevY = 0.0

    // Envelope & pitch tracking state (audio thread only)
    private var accumSq = 0.0
    private var fullAccumSq = 0.0
    private var accumCount = 0
    private var zeroCrossings = 0
    private var prevLpSample = 0.0
    private var envAvg = 0.08f
    private var prevRms = 0f
    private var lastWindowMs = 0L
    private var smoothPitchHz = 62f

    fun isEnabled(): Boolean = enabled

    fun isThudSupported(): Boolean = supportsThud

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
        initialResonance: Int,
        initialResonanceHz: Int,
        initialThudPunch: Boolean,
        initialNativeDsp: Boolean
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
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && vib != null) {
            supportsThud = try {
                vib.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_THUD)
            } catch (_: Throwable) {
                false
            }
            supportsLowTick = try {
                vib.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_LOW_TICK)
            } catch (_: Throwable) {
                false
            }
        } else {
            supportsThud = false
            supportsLowTick = false
        }
        enabled = initialEnabled
        intensity = initialIntensity.coerceIn(0.4f, 1.5f)
        mode = initialMode.coerceIn(0, 4)
        delayMs = initialDelayMs.coerceIn(0, 300)
        resonanceMode = initialResonance.coerceIn(0, 4)
        resonanceHz = initialResonanceHz.coerceIn(15, 75)
        thudPunchEnabled = initialThudPunch
        nativeDspEnabled = initialNativeDsp
        syncNativeDsp()
        updateWorkerState()
    }

    fun configure(
        enabled: Boolean,
        intensity: Float,
        mode: Int,
        delayMs: Int,
        resonanceMode: Int,
        resonanceHz: Int,
        thudPunchEnabled: Boolean,
        nativeDspEnabled: Boolean
    ) {
        this.enabled = enabled
        this.intensity = intensity.coerceIn(0.4f, 1.5f)
        this.mode = mode.coerceIn(0, 4)
        this.delayMs = delayMs.coerceIn(0, 300)
        this.resonanceMode = resonanceMode.coerceIn(0, 4)
        this.resonanceHz = resonanceHz.coerceIn(15, 75)
        this.thudPunchEnabled = thudPunchEnabled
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
        lpX1 = 0.0; lpX2 = 0.0; lpY1 = 0.0; lpY2 = 0.0
        dcPrevX = 0.0; dcPrevY = 0.0
        accumSq = 0.0; fullAccumSq = 0.0; accumCount = 0; zeroCrossings = 0; prevLpSample = 0.0
        prevRms = 0f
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
        // 2nd-order Butterworth Low-Pass at 105 Hz (Q = 0.7071) — isolates true kick & 808 sub-bass
        val fc = 105.0
        val w0 = 2.0 * PI * fc / effectiveRateHz.toDouble()
        val cosW0 = cos(w0)
        val sinW0 = sin(w0)
        val alpha = sinW0 / (2.0 * 0.70710678)
        val a0 = 1.0 + alpha
        lpB0 = ((1.0 - cosW0) * 0.5) / a0
        lpB1 = (1.0 - cosW0) / a0
        lpB2 = ((1.0 - cosW0) * 0.5) / a0
        lpA1 = (-2.0 * cosW0) / a0
        lpA2 = (1.0 - alpha) / a0
    }

    /**
     * Called directly from EqualizerAudioProcessor.queueInput on the real-time audio thread.
     * Performs 4x decimated 30..110 Hz Butterworth filtering, zero-crossing pitch tracking,
     * and enqueues timestamped beat/sub-bass frames into the Sync Delay ring buffer.
     */
    fun pushPcm(buffer: ByteBuffer, sampleRateHz: Int, channels: Int, bytesPerSample: Int, isFloat: Boolean) {
        if (!enabled || !isPlaying || sampleRateHz <= 0) return
        // If native Android HapticGenerator is active and attached, let hardware DSP handle it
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

            // Simple 25 Hz DC blocker
            val dcOut = mono - dcPrevX + 0.985 * dcPrevY
            dcPrevX = mono
            dcPrevY = dcOut

            // 2nd-order Butterworth 105 Hz low-pass filter
            val y = lpB0 * dcOut + lpB1 * lpX1 + lpB2 * lpX2 - lpA1 * lpY1 - lpA2 * lpY2
            lpX2 = lpX1; lpX1 = dcOut
            lpY2 = lpY1; lpY1 = y

            accumSq += y * y
            fullAccumSq += mono * mono
            accumCount++
            if (prevLpSample <= 0.0 && y > 0.0) {
                zeroCrossings++
            }
            prevLpSample = y

            pos += stepBytes
        }

        val now = System.currentTimeMillis()
        val elapsedMs = now - lastWindowMs
        if (elapsedMs < 14L || accumCount < 32) return
        lastWindowMs = now

        val rms = sqrt(accumSq / accumCount.toDouble()).toFloat().coerceIn(0f, 1.5f)
        val fullRmsVal = sqrt(fullAccumSq / accumCount.toDouble()).toFloat().coerceIn(0f, 1.5f)
        // Estimate fundamental bass pitch from positive zero crossings over the window
        if (rms > 0.045f && zeroCrossings > 0) {
            val windowSec = accumCount.toFloat() / effRate.toFloat()
            if (windowSec > 0.005f) {
                val estHz = (zeroCrossings.toFloat() / windowSec).coerceIn(38f, 110f)
                smoothPitchHz = smoothPitchHz * 0.72f + estHz * 0.28f
            }
        }
        accumSq = 0.0
        fullAccumSq = 0.0
        accumCount = 0
        zeroCrossings = 0

        // Normalize low-pass RMS into 0..1 sub-bass envelope and detect crisp kick onsets
        val subNorm = (rms * 2.6f).coerceIn(0f, 1.25f)
        val flux = (subNorm - prevRms).coerceAtLeast(0f)
        val ratio = if (envAvg > 0.03f) subNorm / envAvg else 0f
        envAvg = envAvg * 0.91f + subNorm * 0.09f
        prevRms = subNorm

        val isOnset = (ratio > 1.26f && flux > 0.065f && subNorm > 0.16f) || (flux > 0.16f && subNorm > 0.20f)

        val idx = writeIdx % RING_SIZE
        val slot = ring[idx]
        slot.fireAtMs = now + delayMs.toLong()
        slot.subRms = subNorm
        slot.fullRms = fullRmsVal
        slot.kickFlux = flux
        slot.pitchHz = smoothPitchHz
        slot.isOnset = isOnset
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
                val t = Thread({ runLoop() }, "RetroAmp-HarmonicBass").apply {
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

        var busyUntilMs = 0L
        var lastKickMs = 0L
        var continuousActive = false
        var lastAudioMs = 0L
        var lastContModMs = 0L
        var lastContAmp = 0

        while (running && enabled && isPlaying) {
            try {
                val vib = vibrator ?: break
                val now = System.currentTimeMillis()

                // Drain all due frames from the Sync Delay ring buffer, keeping the strongest onset/energy
                var gotFrame = false
                var bestSub = 0f
                var bestFull = 0f
                var bestFlux = 0f
                var bestPitch = 62f
                var anyOnset = false

                var guard = 0
                while (guard < RING_SIZE) {
                    val slot = ring[readIdx % RING_SIZE]
                    if (!slot.ready) break
                    if (slot.fireAtMs > now) break
                    // Drop frames older than 180 ms (stale after seek/pause)
                    if (now - slot.fireAtMs <= 180L) {
                        gotFrame = true
                        if (slot.subRms > bestSub) bestSub = slot.subRms
                        if (slot.fullRms > bestFull) bestFull = slot.fullRms
                        if (slot.kickFlux > bestFlux) bestFlux = slot.kickFlux
                        bestPitch = slot.pitchHz
                        if (slot.isOnset) anyOnset = true
                    }
                    slot.ready = false
                    readIdx = (readIdx + 1) and 0x3FFFFFFF
                    guard++
                }

                if (gotFrame) {
                    val curMode = mode
                    val fullAmp = if (hasAmpControl) 255 else VibrationEffect.DEFAULT_AMPLITUDE
                    val dutyScale = when {
                        intensity <= 0.65f -> 0.62f
                        intensity <= 1.00f -> 0.86f
                        else -> 1.00f
                    }

                    // Mode 3 = INVERT (Continuous full-power ringtone carrier + hard 0 beat-cut breaks)
                    // Mode 4 = CONT (Always-on modulated carrier that rides music energy & surges to 255 on beats)
                    if (curMode == 3 || curMode == 4) {
                        if (bestFull > 0.015f || bestSub > 0.05f) {
                            lastAudioMs = now
                            val hit = ((bestSub * 0.65f + bestFlux * 1.6f).coerceIn(0.30f, 1.0f))
                            if (curMode == 3) {
                                val carrierAmp = if (hasAmpControl) {
                                    when {
                                        intensity <= 0.65f -> 195
                                        intensity <= 1.00f -> 235
                                        else -> 255
                                    }
                                } else {
                                    VibrationEffect.DEFAULT_AMPLITUDE
                                }
                                if (anyOnset && (now - lastKickMs) >= 130L) {
                                    // Crisp active-braked dropout (55..95 ms silence) -> instant hardware-looped rebound to full power
                                    val cutMs = (55L + (hit * 40f).toLong()).coerceIn(55L, 95L)
                                    vibrateWaveformRepeat(
                                        vib,
                                        longArrayOf(cutMs, 600L, 600L),
                                        intArrayOf(0, carrierAmp, carrierAmp),
                                        1,
                                        highPowerVibAttrs,
                                        legacyAlarmAttrs
                                    )
                                    continuousActive = true
                                    lastKickMs = now
                                    busyUntilMs = now + cutMs + 15L
                                } else if (!continuousActive || (now >= busyUntilMs && lastContAmp != carrierAmp)) {
                                    vibrateWaveformRepeat(
                                        vib,
                                        longArrayOf(0L, 600L, 600L),
                                        intArrayOf(0, carrierAmp, carrierAmp),
                                        1,
                                        highPowerVibAttrs,
                                        legacyAlarmAttrs
                                    )
                                    continuousActive = true
                                    lastContAmp = carrierAmp
                                }
                            } else {
                                // CONT: Always-on energy-modulated carrier + 255 beat surges
                                val baseFloor = when {
                                    intensity <= 0.65f -> 115
                                    intensity <= 1.00f -> 155
                                    else -> 190
                                }
                                val modAmp = if (hasAmpControl) {
                                    (baseFloor + (bestSub * 85f).toInt()).coerceIn(baseFloor, 255)
                                } else {
                                    VibrationEffect.DEFAULT_AMPLITUDE
                                }
                                if (anyOnset && (now - lastKickMs) >= 130L) {
                                    val surgeMs = (85L + (hit * 45f).toLong()).coerceIn(85L, 130L)
                                    vibrateWaveformRepeat(
                                        vib,
                                        longArrayOf(0L, surgeMs, 600L, 600L),
                                        intArrayOf(0, fullAmp, modAmp, modAmp),
                                        2,
                                        highPowerVibAttrs,
                                        legacyAlarmAttrs
                                    )
                                    continuousActive = true
                                    lastKickMs = now
                                    lastContModMs = now
                                    lastContAmp = modAmp
                                    busyUntilMs = now + surgeMs
                                } else if (!continuousActive || (now >= busyUntilMs && (now - lastContModMs) >= 110L && abs(modAmp - lastContAmp) >= 14)) {
                                    vibrateWaveformRepeat(
                                        vib,
                                        longArrayOf(0L, 600L, 600L),
                                        intArrayOf(0, modAmp, modAmp),
                                        1,
                                        highPowerVibAttrs,
                                        legacyAlarmAttrs
                                    )
                                    continuousActive = true
                                    lastContModMs = now
                                    lastContAmp = modAmp
                                }
                            }
                        } else if (continuousActive && (now - lastAudioMs) > 450L) {
                            cancelNow()
                            continuousActive = false
                        }
                        Thread.sleep(8L)
                        continue
                    } else if (continuousActive) {
                        cancelNow()
                        continuousActive = false
                    }

                    // Harmonic PWM carrier period tuned to 1/2 sub-harmonic of live bass pitch, surface preset, or live 15..75 Hz sweep
                    val pwmPeriodMs = when (resonanceMode) {
                        1 -> 44L // WOOD: ~22.7 Hz deep hollow table resonance
                        2 -> 34L // DESK: ~29.4 Hz solid desk resonance
                        3 -> 24L // TIGHT: ~41.6 Hz tight glass/hand punch
                        4 -> (1000f / resonanceHz.coerceIn(15, 75).toFloat()).toLong().coerceIn(13L, 67L) // MANUAL 15..75 Hz sweep
                        else -> (2000f / bestPitch.coerceIn(38f, 105f)).toLong().coerceIn(18L, 56L) // AUTO PITCH
                    }

                    // Hard silence contrast: require >= 135 ms between kick slams so beats pop distinctly
                    if (anyOnset && (now - lastKickMs) >= 135L) {
                        val hit = ((bestSub * 0.65f + bestFlux * 1.6f).coerceIn(0.30f, 1.0f))
                        val scaled = (hit.toDouble().pow(0.55).toFloat() * dutyScale).coerceIn(0.45f, 1.0f)

                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && thudPunchEnabled && supportsThud) {
                            // Galaxy S24 / X-axis LRA hardware-calibrated PRIMITIVE_THUD composition with active braking
                            val gapMs = (pwmPeriodMs / 2L).toInt().coerceIn(8, 36)
                            val comp = VibrationEffect.startComposition()
                            val p1 = scaled.coerceIn(0.72f, 1.0f)
                            comp.addPrimitive(VibrationEffect.Composition.PRIMITIVE_THUD, p1, 0)
                            if (curMode == 0) {
                                // KICK: ultra-crisp percussive thud + optional sub-harmonic beater snap -> hard silence
                                if (supportsLowTick && hit > 0.58f) {
                                    comp.addPrimitive(
                                        VibrationEffect.Composition.PRIMITIVE_LOW_TICK,
                                        (p1 * 0.85f).coerceIn(0.50f, 1.0f),
                                        0
                                    )
                                }
                                dispatchEffect(vib, comp.compose(), highPowerVibAttrs, legacyAlarmAttrs)
                                busyUntilMs = now + 76L
                            } else if (curMode == 1) {
                                // SUB-BASS: dual resonant PRIMITIVE_THUD spaced to active resonance period
                                comp.addPrimitive(
                                    VibrationEffect.Composition.PRIMITIVE_THUD,
                                    (p1 * 0.72f).coerceIn(0.45f, 0.90f),
                                    gapMs
                                )
                                dispatchEffect(vib, comp.compose(), highPowerVibAttrs, legacyAlarmAttrs)
                                busyUntilMs = now + 68L + gapMs.toLong()
                            } else {
                                // FULL: triple resonant decay stack for maximum surface excitation
                                comp.addPrimitive(
                                    VibrationEffect.Composition.PRIMITIVE_THUD,
                                    (p1 * 0.84f).coerceIn(0.55f, 0.96f),
                                    gapMs
                                )
                                val tailPrim = if (supportsLowTick) {
                                    VibrationEffect.Composition.PRIMITIVE_LOW_TICK
                                } else {
                                    VibrationEffect.Composition.PRIMITIVE_THUD
                                }
                                comp.addPrimitive(tailPrim, (p1 * 0.54f).coerceIn(0.35f, 0.72f), gapMs)
                                dispatchEffect(vib, comp.compose(), highPowerVibAttrs, legacyAlarmAttrs)
                                busyUntilMs = now + 92L + (gapMs * 2L)
                            }
                        } else if (hasAmpControl) {
                            // Harmonic Decay Envelope: 100% impact slam -> resonant decaying ring-out!
                            val a1 = (scaled * 255f).toInt().coerceIn(150, 255)
                            val a2 = (a1 * 0.78f).toInt().coerceIn(110, 225)
                            val a3 = (a1 * 0.52f).toInt().coerceIn(70, 165)

                            val slamMs = when (curMode) {
                                0 -> (62L + (hit * 26f).toLong()) // KICK: crisp impact + short tail -> hard silence
                                2 -> (86L + (hit * 34f).toLong()) // FULL: heavy surface thump
                                else -> (78L + (hit * 32f).toLong()) // SUB-BASS: resonant thump + harmonic ring-out
                            }
                            if (curMode == 0) {
                                val timings = longArrayOf(0L, slamMs, 20L)
                                val amps = intArrayOf(0, a1, a3)
                                vibrateWaveform(vib, timings, amps, highPowerVibAttrs, legacyAlarmAttrs)
                                busyUntilMs = now + slamMs + 34L // enforce crisp silence gap after kick
                            } else {
                                val tail1 = (pwmPeriodMs * 0.75f).toLong().coerceIn(14L, 38L)
                                val tail2 = (pwmPeriodMs * 0.65f).toLong().coerceIn(12L, 32L)
                                val timings = longArrayOf(0L, slamMs, tail1, tail2)
                                val amps = intArrayOf(0, a1, a2, a3)
                                vibrateWaveform(vib, timings, amps, highPowerVibAttrs, legacyAlarmAttrs)
                                busyUntilMs = now + slamMs + tail1 + tail2 + 12L
                            }
                        } else {
                            val slamMs = (80L + (hit * 40f).toLong())
                            vibrateOneShot(vib, slamMs, fullAmp, highPowerVibAttrs, legacyAlarmAttrs)
                            busyUntilMs = now + slamMs + 18L
                        }
                        lastKickMs = now
                    } else if (now >= busyUntilMs && curMode != 0) {
                        // Sustained 808 / sub-bass drop between kicks: frequency-locked PWM carrier at full 255 amplitude
                        val gate = if (curMode == 2) 0.28f else 0.36f
                        if (bestSub > gate) {
                            val norm = ((bestSub - gate) / (1.0f - gate)).coerceIn(0f, 1f)
                            val duty = (norm.toDouble().pow(0.65).toFloat() * dutyScale).coerceIn(0.36f, 0.90f)
                            val maxOn = (pwmPeriodMs - 4L).coerceAtLeast(7L)
                            val onMs = (pwmPeriodMs * duty).toLong().coerceIn(7L, maxOn)
                            val offMs = (pwmPeriodMs - onMs).coerceAtLeast(4L)
                            if (pwmPeriodMs < 22L) {
                                // High-frequency sweep (46..75 Hz): batch 3 cycles to keep binder IPC smooth
                                val timings = longArrayOf(0L, onMs, offMs, onMs, offMs, onMs)
                                val amps = intArrayOf(0, fullAmp, 0, fullAmp, 0, fullAmp)
                                vibrateWaveform(vib, timings, amps, highPowerVibAttrs, legacyAlarmAttrs)
                                busyUntilMs = now + (onMs * 3L) + (offMs * 2L) - 4L
                            } else {
                                val timings = longArrayOf(0L, onMs, offMs, onMs)
                                val amps = intArrayOf(0, fullAmp, 0, fullAmp)
                                vibrateWaveform(vib, timings, amps, highPowerVibAttrs, legacyAlarmAttrs)
                                busyUntilMs = now + onMs + offMs + onMs - 4L
                            }
                        }
                    }
                }

                Thread.sleep(8L) // 125 Hz precision sync-delay drain loop
            } catch (_: InterruptedException) {
                break
            } catch (_: Throwable) {
                try { Thread.sleep(30L) } catch (_: InterruptedException) { break }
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
        val effect = VibrationEffect.createOneShot(durationMs.coerceIn(20L, 180L), amplitude)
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

    private fun vibrateWaveformRepeat(
        vib: Vibrator,
        timings: LongArray,
        amplitudes: IntArray,
        repeatIndex: Int,
        highPowerVibAttrs: VibrationAttributes?,
        legacyAlarmAttrs: AudioAttributes?
    ) {
        val effect = VibrationEffect.createWaveform(timings, amplitudes, repeatIndex)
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
