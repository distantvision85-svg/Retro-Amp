package com.retroamp.player.service

import java.nio.ByteBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.sin
import kotlin.math.sqrt

data class VisFrame(
    val bands: FloatArray,      // 16 frequency bands in 0f..1f
    val waveform: FloatArray,   // 64 normalized PCM samples in -1f..1f
    val bass: Float,            // 0f..1f
    val mid: Float,             // 0f..1f
    val treble: Float,          // 0f..1f
    val beat: Float,            // 0f..1f transient beat spike
    val timestampMs: Long
)

/**
 * Lock-free real-time PCM & 64-point FFT audio analyzer fed directly from ExoPlayer's
 * EqualizerAudioProcessor. Requires zero RECORD_AUDIO permissions and works on all
 * local audio, video audio, Archive.org, podcasts, and Internet Radio streams.
 */
object AudioVisAnalyzer {

    private const val FFT_SIZE = 64
    private const val HALF_FFT = FFT_SIZE / 2

    @Volatile
    var latestFrame: VisFrame = VisFrame(
        bands = FloatArray(16) { 0f },
        waveform = FloatArray(FFT_SIZE) { 0f },
        bass = 0f,
        mid = 0f,
        treble = 0f,
        beat = 0f,
        timestampMs = 0L
    )
        private set

    // Pre-allocated FFT working buffers (audio thread only)
    private val ring = FloatArray(FFT_SIZE)
    private var ringIdx = 0
    private val real = FloatArray(FFT_SIZE)
    private val imag = FloatArray(FFT_SIZE)
    private val window = FloatArray(FFT_SIZE) { i ->
        (0.5 * (1.0 - cos(2.0 * PI * i / (FFT_SIZE - 1)))).toFloat()
    }
    private val smoothBands = FloatArray(16)
    private var bassAvg = 0.12f
    private var lastComputeMs = 0L

    fun reset() {
        ring.fill(0f)
        ringIdx = 0
        smoothBands.fill(0f)
        bassAvg = 0.12f
        latestFrame = VisFrame(
            bands = FloatArray(16) { 0f },
            waveform = FloatArray(FFT_SIZE) { 0f },
            bass = 0f,
            mid = 0f,
            treble = 0f,
            beat = 0f,
            timestampMs = 0L
        )
    }

    /**
     * Reads mono-mixed PCM16 samples from [buffer] without mutating its position or limit.
     */
    fun pushPcm16(buffer: ByteBuffer, channels: Int) {
        val chCount = channels.coerceAtLeast(1)
        val frameBytes = chCount * 2
        val start = buffer.position()
        val limit = buffer.limit()
        val totalFrames = (limit - start) / frameBytes
        if (totalFrames <= 0) return

        // Stride so we sample ~64 evenly distributed points across the buffer (~15-30ms window)
        val stride = (totalFrames / FFT_SIZE).coerceAtLeast(1)
        var pos = start
        while (pos + frameBytes <= limit) {
            var sum = 0f
            for (c in 0 until chCount) {
                sum += buffer.getShort(pos + c * 2).toFloat() / 32768f
            }
            ring[ringIdx] = (sum / chCount).coerceIn(-1f, 1f)
            ringIdx = (ringIdx + 1) % FFT_SIZE
            pos += frameBytes * stride
        }

        val now = System.currentTimeMillis()
        if (now - lastComputeMs < 24L) return // ~40 Hz analysis cap
        lastComputeMs = now

        val waveOut = FloatArray(FFT_SIZE)
        for (i in 0 until FFT_SIZE) {
            val sample = ring[(ringIdx + i) % FFT_SIZE]
            waveOut[i] = sample
            real[i] = sample * window[i]
            imag[i] = 0f
        }

        fft64(real, imag)

        // Group 32 FFT bins into 16 visual bands with mild log scaling
        val outBands = FloatArray(16)
        for (b in 0 until 16) {
            val bin0 = b * 2
            val bin1 = (bin0 + 1).coerceAtMost(HALF_FFT - 1)
            val m0 = sqrt(real[bin0] * real[bin0] + imag[bin0] * imag[bin0])
            val m1 = sqrt(real[bin1] * real[bin1] + imag[bin1] * imag[bin1])
            val mag = (m0 + m1) * 0.5f
            val scaled = (ln(1.0 + mag * 4.2) / 2.6).toFloat().coerceIn(0f, 1f)
            val prev = smoothBands[b]
            val smoothed = if (scaled >= prev) {
                prev * 0.35f + scaled * 0.65f
            } else {
                (prev * 0.78f + scaled * 0.22f).coerceAtLeast(0f)
            }
            smoothBands[b] = smoothed
            outBands[b] = smoothed
        }

        val bass = (outBands[0] + outBands[1] + outBands[2]) / 3f
        val mid = (outBands[4] + outBands[5] + outBands[6] + outBands[7] + outBands[8]) / 5f
        val treble = (outBands[10] + outBands[11] + outBands[12] + outBands[13] + outBands[14] + outBands[15]) / 6f

        bassAvg = bassAvg * 0.92f + bass * 0.08f
        val beatRatio = if (bassAvg > 0.03f) bass / bassAvg else 0f
        val beat = ((beatRatio - 1.15f) * 1.8f).coerceIn(0f, 1f)

        latestFrame = VisFrame(
            bands = outBands,
            waveform = waveOut,
            bass = bass,
            mid = mid,
            treble = treble,
            beat = beat,
            timestampMs = now
        )
    }

    private fun fft64(re: FloatArray, im: FloatArray) {
        val n = FFT_SIZE
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while (j and bit != 0) {
                j = j xor bit
                bit = bit shr 1
            }
            j = j xor bit
            if (i < j) {
                val tr = re[i]; re[i] = re[j]; re[j] = tr
                val ti = im[i]; im[i] = im[j]; im[j] = ti
            }
        }
        var len = 2
        while (len <= n) {
            val ang = -2.0 * PI / len
            val wLenR = cos(ang).toFloat()
            val wLenI = sin(ang).toFloat()
            var i = 0
            while (i < n) {
                var wr = 1f
                var wi = 0f
                val half = len shr 1
                for (k in 0 until half) {
                    val uR = re[i + k]
                    val uI = im[i + k]
                    val vR = re[i + k + half] * wr - im[i + k + half] * wi
                    val vI = re[i + k + half] * wi + im[i + k + half] * wr
                    re[i + k] = uR + vR
                    im[i + k] = uI + vI
                    re[i + k + half] = uR - vR
                    im[i + k + half] = uI - vI
                    val nwr = wr * wLenR - wi * wLenI
                    wi = wr * wLenI + wi * wLenR
                    wr = nwr
                }
                i += len
            }
            len = len shl 1
        }
    }
}
