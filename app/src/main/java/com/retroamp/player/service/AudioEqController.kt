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
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.tanh

/**
 * Pure in-process 5-band biquad IIR Equalizer wired directly into ExoPlayer's AudioSink.
 * Avoids Android's native android.media.audiofx.Equalizer, which can wedge/mute AudioFlinger
 * sessions on Samsung One UI (SoundAlive) devices.
 */
@OptIn(UnstableApi::class)
object AudioEqController {

    private val centerFreqsHz = doubleArrayOf(60.0, 230.0, 910.0, 3600.0, 14000.0)
    private const val MAX_GAIN_DB = 12.0
    private const val BAND_Q = 1.0

    @Volatile
    var eqEnabled: Boolean = false
        private set

    val bandLabels: List<String> = listOf("60", "230", "910", "3.6k", "14k")

    @Volatile
    var normalizedLevels: FloatArray = FloatArray(5) { 0f }
        private set

    val presets: Map<String, FloatArray> = linkedMapOf(
        "FLAT" to floatArrayOf(0f, 0f, 0f, 0f, 0f),
        "ROCK" to floatArrayOf(0.55f, 0.25f, -0.15f, 0.35f, 0.65f),
        "BASS" to floatArrayOf(0.85f, 0.55f, 0.05f, -0.10f, 0.0f),
        "CLUB" to floatArrayOf(0.35f, 0.50f, 0.30f, 0.20f, 0.15f),
        "TREBLE" to floatArrayOf(-0.15f, 0.0f, 0.25f, 0.60f, 0.85f),
        "VOCAL" to floatArrayOf(-0.20f, 0.15f, 0.55f, 0.45f, 0.10f)
    )

    val audioProcessor: EqualizerAudioProcessor = EqualizerAudioProcessor()

    @Synchronized
    fun setEnabled(enabled: Boolean) {
        eqEnabled = enabled
        audioProcessor.markDirty()
    }

    @Synchronized
    fun setBandNormalized(bandIndex: Int, value: Float) {
        if (bandIndex !in normalizedLevels.indices) return
        val copy = normalizedLevels.copyOf()
        copy[bandIndex] = value.coerceIn(-1f, 1f)
        normalizedLevels = copy
        audioProcessor.markDirty()
    }

    @Synchronized
    fun applyPreset(name: String): FloatArray {
        val template = presets[name] ?: presets.values.first()
        val copy = FloatArray(5) { i -> template.getOrElse(i) { 0f }.coerceIn(-1f, 1f) }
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

        @Volatile
        private var coeffsDirty = true

        // 5 bands x 5 coefficients (b0, b1, b2, a1, a2)
        private val b0 = DoubleArray(5) { 1.0 }
        private val b1 = DoubleArray(5) { 0.0 }
        private val b2 = DoubleArray(5) { 0.0 }
        private val a1 = DoubleArray(5) { 0.0 }
        private val a2 = DoubleArray(5) { 0.0 }

        // Direct Form II Transposed filter states: [channel][band]
        private var z1 = Array(8) { DoubleArray(5) }
        private var z2 = Array(8) { DoubleArray(5) }

        fun markDirty() {
            coeffsDirty = true
        }

        fun resetFilters() {
            for (ch in z1.indices) {
                z1[ch].fill(0.0)
                z2[ch].fill(0.0)
            }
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
            channels = inputAudioFormat.channelCount.coerceAtMost(8)
            coeffsDirty = true
            resetFilters()
            return inputAudioFormat
        }

        override fun onFlush() {
            resetFilters()
            AudioVisAnalyzer.reset()
            BassHapticEngine.reset()
        }

        override fun onReset() {
            resetFilters()
            AudioVisAnalyzer.reset()
            BassHapticEngine.reset()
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

            // Tap live PCM (16/24/32/Float) for real-time FFT / GPU visualizer & Harmonic Bass Haptics
            AudioVisAnalyzer.pushPcm(inputBuffer, channels, bps, isFloat)
            BassHapticEngine.pushPcm(inputBuffer, sampleRateHz, channels, bps, isFloat)

            val out = replaceOutputBuffer(remaining)
            val levels = normalizedLevels
            val active = eqEnabled && levels.any { abs(it) > 0.005f }

            if (!active) {
                out.put(inputBuffer)
                out.flip()
                return
            }

            if (coeffsDirty) {
                recomputeCoefficients(levels)
                coeffsDirty = false
            }

            val chCount = channels.coerceAtLeast(1)
            val maxBoost = levels.maxOrNull()?.coerceAtLeast(0f) ?: 0f
            val preGain = if (maxBoost > 0.1f) 1.0 / (1.0 + maxBoost * 0.45) else 1.0

            val limit = inputBuffer.limit()
            var pos = inputBuffer.position()
            var ch = 0

            while (pos + bps <= limit) {
                val rawNorm: Double = when {
                    isFloat -> inputBuffer.getFloat(pos).toDouble()
                    bps == 2 -> inputBuffer.getShort(pos).toDouble() / 32768.0
                    bps == 3 -> {
                        val b0 = inputBuffer.get(pos).toInt() and 0xFF
                        val b1 = inputBuffer.get(pos + 1).toInt() and 0xFF
                        val b2 = inputBuffer.get(pos + 2).toInt()
                        ((b2 shl 16) or (b1 shl 8) or b0).toDouble() / 8388608.0
                    }
                    else -> inputBuffer.getInt(pos).toDouble() / 2147483648.0
                }
                var x = rawNorm * preGain

                val cIdx = ch % chCount
                val chZ1 = z1[cIdx]
                val chZ2 = z2[cIdx]

                for (band in 0 until 5) {
                    val y = b0[band] * x + chZ1[band]
                    chZ1[band] = b1[band] * x - a1[band] * y + chZ2[band]
                    chZ2[band] = b2[band] * x - a2[band] * y
                    x = if (y.isFinite()) y else {
                        chZ1[band] = 0.0
                        chZ2[band] = 0.0
                        x
                    }
                }

                val shaped = if (abs(x) > 0.95) tanh(x) else x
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
        }

        private fun recomputeCoefficients(levels: FloatArray) {
            val fs = sampleRateHz.toDouble().coerceAtLeast(8000.0)
            val maxFreq = fs * 0.45

            for (i in 0 until 5) {
                val gainDb = levels[i].toDouble().coerceIn(-1.0, 1.0) * MAX_GAIN_DB
                if (abs(gainDb) < 0.05) {
                    b0[i] = 1.0
                    b1[i] = 0.0
                    b2[i] = 0.0
                    a1[i] = 0.0
                    a2[i] = 0.0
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

                b0[i] = rb0 / ra0
                b1[i] = rb1 / ra0
                b2[i] = rb2 / ra0
                a1[i] = ra1 / ra0
                a2[i] = ra2 / ra0
            }
        }
    }
}
