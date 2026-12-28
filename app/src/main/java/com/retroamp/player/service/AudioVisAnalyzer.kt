package com.retroamp.player.service

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.SystemClock
import androidx.core.content.ContextCompat
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class VisFrame(
    val bands: FloatArray,      // 16 frequency bands in 0f..1f (for mini LCD)
    val waveform: FloatArray,   // 64 normalized mono PCM samples in -1f..1f
    val spectrum64: FloatArray, // 64 log-spaced FFT bins in 0f..1f (for GPU shaders)
    val waveLeft: FloatArray,   // 64 normalized Left-channel PCM samples in -1f..1f
    val waveRight: FloatArray,  // 64 normalized Right-channel PCM samples in -1f..1f
    val bass: Float,            // 0f..1f
    val mid: Float,             // 0f..1f
    val treble: Float,          // 0f..1f
    val beat: Float,            // 0f..1f transient beat spike
    val timestampMs: Long
)

/**
 * Lock-free real-time Stereo PCM & 1024-point FFT audio analyzer fed directly from
 * ExoPlayer's EqualizerAudioProcessor (post-EQ). Requires zero RECORD_AUDIO permissions
 * and works on all local audio, video audio, Archive.org, podcasts, and Internet Radio streams.
 */
object AudioVisAnalyzer {

    private const val FFT_SIZE = 1024
    private const val HALF_FFT = FFT_SIZE / 2
    private const val WAVE_OUT_SIZE = 64
    private const val SPEC_OUT_SIZE = 64
    private const val POOL_SIZE = 4

    @Volatile
    var micModeActive: Boolean = false
        private set

    @Volatile
    private var micThread: Thread? = null

    @Volatile
    private var activeRecorder: AudioRecord? = null

    @Volatile
    private var activeMicCancel: AtomicBoolean? = null

    private val dspLock = Any()

    @Volatile
    private var lastPlaybackPcmMs: Long = 0L

    /**
     * Starts optional live-room microphone visualization when RECORD_AUDIO is granted.
     * Automatically yields to internal playback PCM whenever a track is actively playing.
     */
    @SuppressLint("MissingPermission")
    @Synchronized
    fun startMicCapture(context: Context): Boolean {
        if (micModeActive) return true
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) return false

        val sampleRate = 44100
        val minBuf = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        if (minBuf <= 0) return false
        val bufBytes = maxOf(minBuf, FFT_SIZE * 2)

        val recorder = runCatching {
            AudioRecord(
                MediaRecorder.AudioSource.MIC,
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                bufBytes
            )
        }.getOrNull() ?: return false

        if (recorder.state != AudioRecord.STATE_INITIALIZED) {
            runCatching { recorder.release() }
            return false
        }

        val cancelToken = AtomicBoolean(false)
        activeMicCancel = cancelToken
        activeRecorder = recorder
        micModeActive = true
        val worker = Thread({
            val raw = ByteArray(FFT_SIZE * 2)
            val byteBuf = ByteBuffer.wrap(raw).order(ByteOrder.LITTLE_ENDIAN)
            try {
                recorder.startRecording()
                while (!cancelToken.get() && micModeActive && !Thread.currentThread().isInterrupted) {
                    val readBytes = recorder.read(raw, 0, raw.size)
                    if (readBytes > 0) {
                        val now = SystemClock.elapsedRealtime()
                        // Yield to internal ExoPlayer audio when playback is active
                        if (now - lastPlaybackPcmMs > 250L) {
                            byteBuf.position(0)
                            byteBuf.limit(readBytes)
                            pushPcmInternal(byteBuf, 1, 2, isFloat = false, sampleRateHz = sampleRate, fromPlayback = false)
                        }
                    } else {
                        Thread.sleep(20L)
                    }
                }
            } catch (_: Throwable) {
                // Clean exit on stop or audio focus interruption
            } finally {
                if (micThread === Thread.currentThread()) {
                    micModeActive = false
                    micThread = null
                }
                if (activeMicCancel === cancelToken) activeMicCancel = null
                if (activeRecorder === recorder) activeRecorder = null
                runCatching { recorder.stop() }
                runCatching { recorder.release() }
            }
        }, "UltraAmp-MicVis").apply {
            isDaemon = true
            start()
        }
        micThread = worker
        return true
    }

    @Synchronized
    fun stopMicCapture() {
        micModeActive = false
        activeMicCancel?.set(true)
        activeMicCancel = null
        val rec = activeRecorder
        activeRecorder = null
        runCatching { rec?.stop() }
        val t = micThread
        micThread = null
        t?.interrupt()
    }

    @Volatile
    var latestFrame: VisFrame = emptyFrame()
        private set

    // Pre-allocated stereo ring & FFT working buffers (audio thread only)
    private val ringL = FloatArray(FFT_SIZE)
    private val ringR = FloatArray(FFT_SIZE)
    private var ringIdx = 0
    private val real = FloatArray(FFT_SIZE)
    private val imag = FloatArray(FFT_SIZE)
    private val window = FloatArray(FFT_SIZE) { i ->
        (0.5 * (1.0 - cos(2.0 * PI * i / (FFT_SIZE - 1)))).toFloat()
    }
    private val smoothSpec64 = FloatArray(SPEC_OUT_SIZE)
    private val binStart = IntArray(SPEC_OUT_SIZE)
    private val binEnd = IntArray(SPEC_OUT_SIZE)
    private var configuredSampleRate = 0
    private var bassAvg = 0.12f
    private var beatEnvelope = 0f
    private var lastComputeMs = 0L

    // 4-slot output ring pool to prevent UI/GL threads from reading a buffer being overwritten
    private val poolBands = Array(POOL_SIZE) { FloatArray(16) }
    private val poolWaveMono = Array(POOL_SIZE) { FloatArray(WAVE_OUT_SIZE) }
    private val poolWaveL = Array(POOL_SIZE) { FloatArray(WAVE_OUT_SIZE) }
    private val poolWaveR = Array(POOL_SIZE) { FloatArray(WAVE_OUT_SIZE) }
    private val poolSpec64 = Array(POOL_SIZE) { FloatArray(SPEC_OUT_SIZE) }
    private var writeSlot = 0

    init {
        configureBinsForSampleRate(44100)
    }

    private fun configureBinsForSampleRate(sampleRateHz: Int) {
        val sr = sampleRateHz.coerceIn(8000, 192000)
        if (sr == configuredSampleRate) return
        configuredSampleRate = sr
        val minHz = 28.0
        val maxHz = (sr * 0.48).coerceAtMost(16500.0).coerceAtLeast(minHz * 2.0)
        val ratio = maxHz / minHz
        val binHz = sr.toDouble() / FFT_SIZE.toDouble()
        for (i in 0 until SPEC_OUT_SIZE) {
            val t0 = i.toDouble() / SPEC_OUT_SIZE.toDouble()
            val t1 = (i + 1).toDouble() / SPEC_OUT_SIZE.toDouble()
            val f0 = minHz * ratio.pow(t0)
            val f1 = minHz * ratio.pow(t1)
            val b0 = (f0 / binHz).toInt().coerceIn(1, HALF_FFT - 1)
            val b1 = (f1 / binHz).toInt().coerceIn(b0, HALF_FFT - 1)
            binStart[i] = b0
            binEnd[i] = b1
        }
    }

    private fun emptyFrame(): VisFrame = VisFrame(
        bands = FloatArray(16) { 0f },
        waveform = FloatArray(WAVE_OUT_SIZE) { 0f },
        spectrum64 = FloatArray(SPEC_OUT_SIZE) { 0f },
        waveLeft = FloatArray(WAVE_OUT_SIZE) { 0f },
        waveRight = FloatArray(WAVE_OUT_SIZE) { 0f },
        bass = 0f,
        mid = 0f,
        treble = 0f,
        beat = 0f,
        timestampMs = 0L
    )

    fun reset() {
        synchronized(dspLock) {
            ringL.fill(0f)
            ringR.fill(0f)
            ringIdx = 0
            smoothSpec64.fill(0f)
            bassAvg = 0.12f
            beatEnvelope = 0f
            latestFrame = emptyFrame()
        }
    }

    /**
     * Reads stereo PCM16 samples from [buffer] without mutating its position or limit.
     */
    fun pushPcm16(buffer: ByteBuffer, channels: Int, sampleRateHz: Int = 44100) {
        pushPcm(buffer, channels, 2, isFloat = false, sampleRateHz = sampleRateHz)
    }

    /**
     * Reads PCM16, PCM24, PCM32, or PCM_FLOAT samples from [buffer] without mutating its position/limit.
     */
    fun pushPcm(
        buffer: ByteBuffer,
        channels: Int,
        bytesPerSample: Int,
        isFloat: Boolean,
        sampleRateHz: Int = 44100
    ) {
        pushPcmInternal(buffer, channels, bytesPerSample, isFloat, sampleRateHz, fromPlayback = true)
    }

    private fun pushPcmInternal(
        buffer: ByteBuffer,
        channels: Int,
        bytesPerSample: Int,
        isFloat: Boolean,
        sampleRateHz: Int,
        fromPlayback: Boolean
    ) {
        if (fromPlayback) {
            lastPlaybackPcmMs = SystemClock.elapsedRealtime()
        }
        synchronized(dspLock) {
            pushPcmLocked(buffer, channels, bytesPerSample, isFloat, sampleRateHz)
        }
    }

    private fun pushPcmLocked(
        buffer: ByteBuffer,
        channels: Int,
        bytesPerSample: Int,
        isFloat: Boolean,
        sampleRateHz: Int
    ) {
        val chCount = channels.coerceAtLeast(1)
        val bps = bytesPerSample.coerceIn(2, 4)
        val frameBytes = chCount * bps
        val start = buffer.position()
        val limit = buffer.limit()
        val totalFrames = (limit - start) / frameBytes
        if (totalFrames <= 0) return

        configureBinsForSampleRate(sampleRateHz)

        // Always ingest contiguous native-rate frames (taking the latest FFT_SIZE frames if buffer is larger)
        // so ringL/ringR never mix decimated and native sample rates in the same FFT window.
        val skipFrames = (totalFrames - FFT_SIZE).coerceAtLeast(0)
        var pos = start + skipFrames * frameBytes
        while (pos + frameBytes <= limit) {
            val l = readSampleNorm(buffer, pos, bps, isFloat)
            val r = if (chCount >= 2) readSampleNorm(buffer, pos + bps, bps, isFloat) else l
            ringL[ringIdx] = l
            ringR[ringIdx] = r
            ringIdx = (ringIdx + 1) % FFT_SIZE
            pos += frameBytes
        }

        val now = SystemClock.elapsedRealtime()
        if (now - lastComputeMs < 16L) return // ~60 Hz analysis cap
        lastComputeMs = now

        val slot = writeSlot
        writeSlot = (writeSlot + 1) % POOL_SIZE
        val waveMono = poolWaveMono[slot]
        val waveL = poolWaveL[slot]
        val waveR = poolWaveR[slot]

        for (i in 0 until FFT_SIZE) {
            val idx = (ringIdx + i) % FFT_SIZE
            val l = ringL[idx]
            val r = ringR[idx]
            val mono = (l + r) * 0.5f
            real[i] = mono * window[i]
            imag[i] = 0f
        }
        // Contiguous 128->64 (2x averaged) recent slice for clean, alias-free oscilloscope rendering
        val waveBase = FFT_SIZE - WAVE_OUT_SIZE * 2
        for (outIdx in 0 until WAVE_OUT_SIZE) {
            val idx0 = (ringIdx + waveBase + outIdx * 2) % FFT_SIZE
            val idx1 = (idx0 + 1) % FFT_SIZE
            val l = (ringL[idx0] + ringL[idx1]) * 0.5f
            val r = (ringR[idx0] + ringR[idx1]) * 0.5f
            waveL[outIdx] = l
            waveR[outIdx] = r
            waveMono[outIdx] = (l + r) * 0.5f
        }

        fft(real, imag)

        // Scale magnitudes by 256/1024 = 0.25f to keep visual response consistent with tuned log curve
        val magScale = 256f / FFT_SIZE.toFloat()
        val outSpec64 = poolSpec64[slot]
        for (i in 0 until SPEC_OUT_SIZE) {
            val b0 = binStart[i]
            val b1 = binEnd[i]
            var peak = 0f
            var sum = 0f
            val count = (b1 - b0 + 1).coerceAtLeast(1)
            for (k in b0..b1) {
                val mag = sqrt(real[k] * real[k] + imag[k] * imag[k]) * magScale
                sum += mag
                if (mag > peak) peak = mag
            }
            val freqBoost = 1.0f + (i.toFloat() / SPEC_OUT_SIZE.toFloat()) * 1.15f
            val combined = ((sum / count) * 0.55f + peak * 0.45f) * freqBoost
            val scaled = (ln(1.0 + combined * 2.2) / 3.2).toFloat().coerceIn(0f, 1f)
            val prev = smoothSpec64[i]
            val smoothed = if (scaled >= prev) {
                prev * 0.28f + scaled * 0.72f
            } else {
                (prev * 0.80f + scaled * 0.20f).coerceAtLeast(0f)
            }
            smoothSpec64[i] = smoothed
            outSpec64[i] = smoothed
        }

        val outBands = poolBands[slot]
        for (b in 0 until 16) {
            val base = b * 4
            outBands[b] = (outSpec64[base] + outSpec64[base + 1] + outSpec64[base + 2] + outSpec64[base + 3]) * 0.25f
        }

        var bassSum = 0f
        for (i in 0 until 12) bassSum += outSpec64[i]
        val bass = (bassSum / 12f).coerceIn(0f, 1f)

        var midSum = 0f
        for (i in 12 until 36) midSum += outSpec64[i]
        val mid = (midSum / 24f).coerceIn(0f, 1f)

        var trebleSum = 0f
        for (i in 36 until 64) trebleSum += outSpec64[i]
        val treble = (trebleSum / 28f).coerceIn(0f, 1f)

        bassAvg = bassAvg * 0.93f + bass * 0.07f
        val beatRatio = if (bassAvg > 0.025f) bass / bassAvg else 0f
        val instantBeat = ((beatRatio - 1.12f) * 2.0f).coerceIn(0f, 1f)
        beatEnvelope = if (instantBeat > beatEnvelope) {
            instantBeat
        } else {
            (beatEnvelope * 0.84f).coerceAtLeast(0f)
        }

        latestFrame = VisFrame(
            bands = outBands,
            waveform = waveMono,
            spectrum64 = outSpec64,
            waveLeft = waveL,
            waveRight = waveR,
            bass = bass,
            mid = mid,
            treble = treble,
            beat = beatEnvelope,
            timestampMs = now
        )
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

    private fun fft(re: FloatArray, im: FloatArray) {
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
