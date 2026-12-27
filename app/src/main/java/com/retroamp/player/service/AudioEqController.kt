package com.retroamp.player.service

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.tanh

/**
 * Pure in-process 10-band Winamp biquad IIR Equalizer + Preamp + L/R Balance wired directly
 * into ExoPlayer's AudioSink.
 * Features clickless ~18 ms per-sample parameter smoothing (biquad coeffs, preamp/headroom gain,
 * L/R balance, and wet/dry bypass crossfade) plus a C1-continuous soft-knee limiter.
 * Taps AudioVisAnalyzer post-EQ so visuals reflect live EQ.
 */
@OptIn(UnstableApi::class)
object AudioEqController {

    const val BAND_COUNT = 10
    private val centerFreqsHz = doubleArrayOf(
        60.0, 170.0, 310.0, 600.0, 1000.0, 3000.0, 6000.0, 12000.0, 14000.0, 16000.0
    )
    private const val MAX_GAIN_DB = 12.0
    private const val BAND_Q = 1.414

    @Volatile
    var lastLimiterHitMs: Long = 0L
        private set

    fun isLimiterActive(windowMs: Long = 350L): Boolean {
        val hit = lastLimiterHitMs
        return hit > 0L && (System.currentTimeMillis() - hit) <= windowMs
    }

    internal fun recordLimiterHit(nowMs: Long = System.currentTimeMillis()) {
        lastLimiterHitMs = nowMs
    }

    @Volatile
    var eqEnabled: Boolean = false
        private set

    val bandLabels: List<String> = listOf("60", "170", "310", "600", "1k", "3k", "6k", "12k", "14k", "16k")

    @Volatile
    var normalizedLevels: FloatArray = FloatArray(BAND_COUNT) { 0f }
        private set

    @Volatile
    var preampNormalized: Float = 0f
        private set

    @Volatile
    var stereoBalance: Float = 0f // -1f = full Left, 0f = Center, +1f = full Right
        private set

    val presets: Map<String, FloatArray> = linkedMapOf(
        "FLAT" to floatArrayOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f),
        "ROCK" to floatArrayOf(0.55f, 0.35f, 0.15f, -0.15f, -0.10f, 0.25f, 0.50f, 0.65f, 0.65f, 0.60f),
        "BASS" to floatArrayOf(0.85f, 0.70f, 0.45f, 0.15f, 0.0f, -0.10f, -0.10f, 0.0f, 0.0f, 0.0f),
        "CLUB" to floatArrayOf(0.25f, 0.40f, 0.50f, 0.35f, 0.25f, 0.20f, 0.15f, 0.10f, 0.10f, 0.05f),
        "TREBLE" to floatArrayOf(-0.20f, -0.10f, 0.0f, 0.05f, 0.15f, 0.35f, 0.55f, 0.75f, 0.85f, 0.85f),
        "VOCAL" to floatArrayOf(-0.25f, -0.15f, 0.10f, 0.45f, 0.60f, 0.50f, 0.30f, 0.10f, 0.0f, -0.10f),
        "POP" to floatArrayOf(-0.10f, 0.20f, 0.40f, 0.45f, 0.30f, -0.05f, -0.10f, -0.10f, 0.15f, 0.25f),
        "JAZZ" to floatArrayOf(0.30f, 0.20f, 0.05f, 0.15f, -0.10f, -0.10f, 0.15f, 0.30f, 0.40f, 0.45f),
        "CLASSICAL" to floatArrayOf(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, -0.05f, -0.15f, -0.25f, -0.20f, -0.30f)
    )

    val audioProcessor: EqualizerAudioProcessor = EqualizerAudioProcessor()

    @Synchronized
    fun setEnabled(enabled: Boolean) {
        eqEnabled = enabled
        audioProcessor.markDirty()
    }

    @Synchronized
    fun setBandNormalized(bandIndex: Int, value: Float) {
        if (bandIndex !in 0 until BAND_COUNT) return
        val copy = normalizedLevels.copyOf()
        copy[bandIndex] = value.coerceIn(-1f, 1f)
        normalizedLevels = copy
        audioProcessor.markDirty()
    }

    @Synchronized
    fun setAllBands(levels: FloatArray) {
        val copy = FloatArray(BAND_COUNT) { i -> levels.getOrElse(i) { 0f }.coerceIn(-1f, 1f) }
        normalizedLevels = copy
        audioProcessor.markDirty()
    }

    @Synchronized
    fun setPreampNormalized(value: Float) {
        preampNormalized = value.coerceIn(-1f, 1f)
        audioProcessor.markDirty()
    }

    @Synchronized
    fun setStereoBalance(value: Float) {
        stereoBalance = value.coerceIn(-1f, 1f)
        audioProcessor.markDirty()
    }

    @Synchronized
    fun applyPreset(name: String): FloatArray {
        val template = presets[name] ?: presets.values.first()
        val copy = FloatArray(BAND_COUNT) { i -> template.getOrElse(i) { 0f }.coerceIn(-1f, 1f) }
        normalizedLevels = copy
        audioProcessor.markDirty()
        return copy.copyOf()
    }

    @Synchronized
    fun release() {
        audioProcessor.resetFilters()
    }

    class EqualizerAudioProcessor : BaseAudioProcessor() {

        private var sampleRateHz = 44100
        private var channels = 2
        private var rawChannelCount = 2

        @Volatile
        private var coeffsDirty = true

        // Active smoothed coefficients (10 bands x 5 coeffs)
        private val b0 = DoubleArray(BAND_COUNT) { 1.0 }
        private val b1 = DoubleArray(BAND_COUNT) { 0.0 }
        private val b2 = DoubleArray(BAND_COUNT) { 0.0 }
        private val a1 = DoubleArray(BAND_COUNT) { 0.0 }
        private val a2 = DoubleArray(BAND_COUNT) { 0.0 }

        // Target coefficients for clickless per-sample ramping
        private val tb0 = DoubleArray(BAND_COUNT) { 1.0 }
        private val tb1 = DoubleArray(BAND_COUNT) { 0.0 }
        private val tb2 = DoubleArray(BAND_COUNT) { 0.0 }
        private val ta1 = DoubleArray(BAND_COUNT) { 0.0 }
        private val ta2 = DoubleArray(BAND_COUNT) { 0.0 }

        private var smoothPreGain = 1.0
        private var targetPreGain = 1.0
        private var smoothWetMix = 0.0
        private var targetWetMix = 0.0
        private var smoothBalL = 1.0
        private var targetBalL = 1.0
        private var smoothBalR = 1.0
        private var targetBalR = 1.0
        private var isRamping = false
        private var initializedCoeffs = false

        // Direct Form II Transposed filter states: [channel][band]
        private var z1 = Array(8) { DoubleArray(BAND_COUNT) }
        private var z2 = Array(8) { DoubleArray(BAND_COUNT) }

        fun markDirty() {
            coeffsDirty = true
        }

        fun resetFilters() {
            for (ch in z1.indices) {
                z1[ch].fill(0.0)
                z2[ch].fill(0.0)
            }
            initializedCoeffs = false
            coeffsDirty = true
        }

        private var inputEncoding = C.ENCODING_PCM_16BIT

        override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
            val supported = inputAudioFormat.encoding == C.ENCODING_PCM_16BIT ||
                inputAudioFormat.encoding == C.ENCODING_PCM_24BIT ||
                inputAudioFormat.encoding == C.ENCODING_PCM_32BIT ||
                inputAudioFormat.encoding == C.ENCODING_PCM_FLOAT
            if (!supported ||
                inputAudioFormat.sampleRate <= 0 ||
                inputAudioFormat.channelCount <= 0
            ) {
                return AudioProcessor.AudioFormat.NOT_SET
            }
            inputEncoding = inputAudioFormat.encoding
            sampleRateHz = inputAudioFormat.sampleRate
            rawChannelCount = inputAudioFormat.channelCount.coerceAtLeast(1)
            channels = rawChannelCount.coerceAtMost(8)
            resetFilters()
            return inputAudioFormat
        }

        override fun onFlush() {
            resetFilters()
            AudioVisAnalyzer.reset()
        }

        override fun onReset() {
            resetFilters()
            AudioVisAnalyzer.reset()
        }

        private fun softClip(x: Double): Double {
            val ax = abs(x)
            if (ax <= 0.85) return x
            recordLimiterHit()
            val knee = 0.85 + 0.15 * tanh((ax - 0.85) / 0.15)
            return if (x >= 0.0) knee else -knee
        }

        override fun queueInput(inputBuffer: ByteBuffer) {
            val remaining = inputBuffer.remaining()
            if (remaining <= 0) return

            val bps = when (inputEncoding) {
                C.ENCODING_PCM_24BIT -> 3
                C.ENCODING_PCM_32BIT, C.ENCODING_PCM_FLOAT -> 4
                else -> 2
            }
            val isFloat = inputEncoding == C.ENCODING_PCM_FLOAT

            val out = replaceOutputBuffer(remaining)
            val wasDirty = coeffsDirty
            if (wasDirty) {
                // Clear dirty flag BEFORE reading volatile params so concurrent UI slider moves are never lost
                coeffsDirty = false
            }
            val levels = normalizedLevels
            val preamp = preampNormalized
            val bal = stereoBalance
            val eqActive = eqEnabled && (levels.any { abs(it) > 0.005f } || abs(preamp) > 0.005f)
            val balanceActive = abs(bal) > 0.005f
            val needsProcessing = eqActive || balanceActive

            if (wasDirty) {
                recomputeTargetCoefficients(levels, eqActive, preamp, bal)
            }

            // Fast zero-copy passthrough when EQ & Balance are idle and ramped to unity
            if (!needsProcessing && !isRamping && smoothWetMix <= 0.0005 &&
                abs(smoothBalL - 1.0) < 0.0005 && abs(smoothBalR - 1.0) < 0.0005
            ) {
                out.put(inputBuffer)
                out.flip()
                AudioVisAnalyzer.pushPcm(out, channels, bps, isFloat, sampleRateHz)
                return
            }

            val chCount = rawChannelCount.coerceAtLeast(1)
            val rampAlpha = 1.0 - exp(-1.0 / (sampleRateHz.toDouble().coerceAtLeast(8000.0) * 0.018))

            val limit = inputBuffer.limit()
            var pos = inputBuffer.position()
            var ch = 0

            while (pos + bps <= limit) {
                if (ch == 0 && isRamping) {
                    var maxDiff = abs(targetPreGain - smoothPreGain)
                    smoothPreGain += (targetPreGain - smoothPreGain) * rampAlpha
                    val wetDiff = abs(targetWetMix - smoothWetMix)
                    if (wetDiff > maxDiff) maxDiff = wetDiff
                    smoothWetMix += (targetWetMix - smoothWetMix) * rampAlpha

                    val balLDiff = abs(targetBalL - smoothBalL)
                    if (balLDiff > maxDiff) maxDiff = balLDiff
                    smoothBalL += (targetBalL - smoothBalL) * rampAlpha

                    val balRDiff = abs(targetBalR - smoothBalR)
                    if (balRDiff > maxDiff) maxDiff = balRDiff
                    smoothBalR += (targetBalR - smoothBalR) * rampAlpha

                    for (band in 0 until BAND_COUNT) {
                        maxDiff = max(maxDiff, abs(tb0[band] - b0[band]))
                        maxDiff = max(maxDiff, abs(tb1[band] - b1[band]))
                        maxDiff = max(maxDiff, abs(tb2[band] - b2[band]))
                        maxDiff = max(maxDiff, abs(ta1[band] - a1[band]))
                        maxDiff = max(maxDiff, abs(ta2[band] - a2[band]))

                        b0[band] += (tb0[band] - b0[band]) * rampAlpha
                        b1[band] += (tb1[band] - b1[band]) * rampAlpha
                        b2[band] += (tb2[band] - b2[band]) * rampAlpha
                        a1[band] += (ta1[band] - a1[band]) * rampAlpha
                        a2[band] += (ta2[band] - a2[band]) * rampAlpha
                    }

                    if (maxDiff < 1e-6) {
                        smoothPreGain = targetPreGain
                        smoothWetMix = targetWetMix
                        smoothBalL = targetBalL
                        smoothBalR = targetBalR
                        for (band in 0 until BAND_COUNT) {
                            b0[band] = tb0[band]
                            b1[band] = tb1[band]
                            b2[band] = tb2[band]
                            a1[band] = ta1[band]
                            a2[band] = ta2[band]
                        }
                        isRamping = false
                        if (targetWetMix == 0.0) {
                            for (c in z1.indices) {
                                z1[c].fill(0.0)
                                z2[c].fill(0.0)
                            }
                        }
                    }
                }

                val rawNorm: Double = when {
                    isFloat -> inputBuffer.getFloat(pos).toDouble()
                    bps == 2 -> inputBuffer.getShort(pos).toDouble() / 32768.0
                    bps == 3 -> {
                        val b0Byte = inputBuffer.get(pos).toInt() and 0xFF
                        val b1Byte = inputBuffer.get(pos + 1).toInt() and 0xFF
                        val b2Byte = inputBuffer.get(pos + 2).toInt()
                        ((b2Byte shl 16) or (b1Byte shl 8) or b0Byte).toDouble() / 8388608.0
                    }
                    else -> inputBuffer.getInt(pos).toDouble() / 2147483648.0
                }

                val cIdx = ch % chCount
                var mixed = rawNorm
                val eqPathActive = smoothWetMix > 0.0005 || eqActive
                if (eqPathActive && cIdx < 8) {
                    var x = rawNorm * smoothPreGain
                    val chZ1 = z1[cIdx]
                    val chZ2 = z2[cIdx]

                    for (band in 0 until BAND_COUNT) {
                        val y = b0[band] * x + chZ1[band]
                        chZ1[band] = b1[band] * x - a1[band] * y + chZ2[band]
                        chZ2[band] = b2[band] * x - a2[band] * y
                        x = if (y.isFinite()) y else {
                            chZ1[band] = 0.0
                            chZ2[band] = 0.0
                            x
                        }
                    }
                    mixed = rawNorm + (x - rawNorm) * smoothWetMix
                }

                // Apply L/R stereo balance on stereo (or front L/R) channels
                if (chCount >= 2) {
                    if (cIdx == 0) mixed *= smoothBalL
                    else if (cIdx == 1) mixed *= smoothBalR
                }

                // Only soft-clip when EQ/preamp can boost above 0 dBFS; keep pure balance bit-transparent
                val shaped = if (eqPathActive) softClip(mixed) else mixed.coerceIn(-1.0, 1.0)

                when {
                    isFloat -> out.putFloat(shaped.toFloat().coerceIn(-1f, 1f))
                    bps == 2 -> out.putShort((shaped * 32767.0).toInt().coerceIn(-32768, 32767).toShort())
                    bps == 3 -> {
                        val s24 = (shaped * 8388607.0).toInt().coerceIn(-8388608, 8388607)
                        out.put((s24 and 0xFF).toByte())
                        out.put(((s24 shr 8) and 0xFF).toByte())
                        out.put(((s24 shr 16) and 0xFF).toByte())
                    }
                    else -> out.putInt((shaped * 2147483647.0).toLong().coerceIn(Int.MIN_VALUE.toLong(), Int.MAX_VALUE.toLong()).toInt())
                }

                pos += bps
                ch++
                if (ch >= chCount) ch = 0
            }

            inputBuffer.position(limit)
            out.flip()
            // Tap post-EQ output so the visualizer mirrors the exact audible sound
            AudioVisAnalyzer.pushPcm(out, channels, bps, isFloat, sampleRateHz)
        }

        private fun recomputeTargetCoefficients(
            levels: FloatArray,
            active: Boolean,
            preampNorm: Float,
            balance: Float
        ) {
            val fs = sampleRateHz.toDouble().coerceAtLeast(8000.0)
            val maxFreq = fs * 0.45

            var maxBoost = 0.0
            var boostSum = 0.0
            for (i in 0 until BAND_COUNT) {
                val lv = levels.getOrElse(i) { 0f }.toDouble().coerceIn(-1.0, 1.0)
                if (lv > 0.0) {
                    if (lv > maxBoost) maxBoost = lv
                    boostSum += lv
                }
                val gainDb = if (active) lv * MAX_GAIN_DB else 0.0
                if (abs(gainDb) < 0.05) {
                    tb0[i] = 1.0
                    tb1[i] = 0.0
                    tb2[i] = 0.0
                    ta1[i] = 0.0
                    ta2[i] = 0.0
                    continue
                }
                val f0 = centerFreqsHz[i].coerceIn(20.0, maxFreq)
                val amp = 10.0.pow(gainDb / 40.0)
                val w0 = 2.0 * PI * f0 / fs
                val cosW0 = cos(w0)
                val alpha = sin(w0) / (2.0 * BAND_Q)

                val rb0 = 1.0 + alpha * amp
                val rb1 = -2.0 * cosW0
                val rb2 = 1.0 - alpha * amp
                val ra0 = 1.0 + alpha / amp
                val ra1 = -2.0 * cosW0
                val ra2 = 1.0 - alpha / amp

                tb0[i] = rb0 / ra0
                tb1[i] = rb1 / ra0
                tb2[i] = rb2 / ra0
                ta1[i] = ra1 / ra0
                ta2[i] = ra2 / ra0
            }

            val autoHeadroom = if (active && maxBoost > 0.05) {
                1.0 / (1.0 + maxBoost * 0.45 + boostSum * 0.10)
            } else {
                1.0
            }
            val userPreampLin = if (active) 10.0.pow((preampNorm.toDouble().coerceIn(-1.0, 1.0) * 12.0) / 20.0) else 1.0
            targetPreGain = (autoHeadroom * userPreampLin).coerceIn(0.125, 3.0)
            targetWetMix = if (active) 1.0 else 0.0

            val b = balance.toDouble().coerceIn(-1.0, 1.0)
            targetBalL = if (b > 0.0) (1.0 - b) else 1.0
            targetBalR = if (b < 0.0) (1.0 + b) else 1.0

            if (!initializedCoeffs) {
                smoothPreGain = targetPreGain
                smoothWetMix = targetWetMix
                smoothBalL = targetBalL
                smoothBalR = targetBalR
                for (i in 0 until BAND_COUNT) {
                    b0[i] = tb0[i]
                    b1[i] = tb1[i]
                    b2[i] = tb2[i]
                    a1[i] = ta1[i]
                    a2[i] = ta2[i]
                }
                initializedCoeffs = true
                isRamping = false
            } else {
                isRamping = true
            }
        }
    }
}
