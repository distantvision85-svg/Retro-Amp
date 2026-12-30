package com.retroamp.player.service

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.sin

/**
 * Lightweight procedural 16-bit chiptune SFX synthesizer using native Android AudioTrack.
 * Generates zero-asset retro square/triangle wave chimes gated by UI SFX settings.
 */
object PixelChiptuneSfx {
    private const val SAMPLE_RATE = 22050
    private val executor = Executors.newSingleThreadExecutor()

    fun playCoinChime(volume: Float) {
        // Classic 2-note retro coin chime (B5 -> E6)
        playTones(
            notes = listOf(987.77 to 70, 1318.51 to 180),
            volume = volume,
            squareWave = true
        )
    }

    fun playTubePop(volume: Float) {
        // Rising pitch sweep pop
        playSweep(startHz = 210.0, endHz = 620.0, durationMs = 110, volume = volume)
    }

    fun playFlowerChomp(volume: Float) {
        // Quick downward snap
        playSweep(startHz = 520.0, endHz = 160.0, durationMs = 95, volume = volume)
    }

    fun playDancerJump(volume: Float) {
        // Upward arcade jump chirp
        playSweep(startHz = 320.0, endHz = 920.0, durationMs = 140, volume = volume)
    }

    fun playStarChime(volume: Float) {
        // 3-note retro star chime (G5 -> B5 -> D6)
        playTones(
            notes = listOf(783.99 to 65, 987.77 to 65, 1174.66 to 150),
            volume = volume,
            squareWave = true
        )
    }

    fun playButtonClick(volume: Float) {
        playTones(
            notes = listOf(660.0 to 32),
            volume = volume * 0.65f,
            squareWave = false
        )
    }

    private fun playTones(notes: List<Pair<Double, Int>>, volume: Float, squareWave: Boolean) {
        val gain = volume.coerceIn(0f, 1f)
        if (gain <= 0.01f) return
        executor.execute {
            try {
                val totalSamples = notes.sumOf { (SAMPLE_RATE * it.second) / 1000 }
                if (totalSamples <= 0) return@execute
                val pcm = ShortArray(totalSamples)
                var cursor = 0
                for ((freq, durMs) in notes) {
                    val count = (SAMPLE_RATE * durMs) / 1000
                    for (i in 0 until count) {
                        val t = i.toDouble() / SAMPLE_RATE
                        val env = (1.0 - (i.toDouble() / count)) * gain * 0.45
                        val s = sin(2.0 * PI * freq * t)
                        val wave = if (squareWave) (if (s >= 0.0) 1.0 else -1.0) else s
                        pcm[cursor++] = (wave * env * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                    }
                }
                emitPcm(pcm)
            } catch (_: Throwable) {
                // Ignore audio hardware/emulator restrictions gracefully
            }
        }
    }

    private fun playSweep(startHz: Double, endHz: Double, durationMs: Int, volume: Float) {
        val gain = volume.coerceIn(0f, 1f)
        if (gain <= 0.01f) return
        executor.execute {
            try {
                val count = (SAMPLE_RATE * durationMs) / 1000
                if (count <= 0) return@execute
                val pcm = ShortArray(count)
                var phase = 0.0
                for (i in 0 until count) {
                    val frac = i.toDouble() / count
                    val freq = startHz + (endHz - startHz) * frac
                    phase += 2.0 * PI * freq / SAMPLE_RATE
                    val env = (1.0 - frac * 0.75) * gain * 0.42
                    val wave = if (sin(phase) >= 0.0) 1.0 else -1.0
                    pcm[i] = (wave * env * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                }
                emitPcm(pcm)
            } catch (_: Throwable) {
                // Ignore audio hardware/emulator restrictions gracefully
            }
        }
    }

    private fun emitPcm(pcm: ShortArray) {
        val byteLen = pcm.size * 2
        val minBuf = AudioTrack.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(byteLen)
        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(minBuf)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()
        try {
            track.write(pcm, 0, pcm.size)
            track.play()
            val sleepMs = ((pcm.size.toLong() * 1000L) / SAMPLE_RATE).coerceIn(25L, 450L) + 15L
            Thread.sleep(sleepMs)
        } finally {
            try {
                track.stop()
            } catch (_: Throwable) {
            }
            track.release()
        }
    }
}
