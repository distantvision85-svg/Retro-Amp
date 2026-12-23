package com.retroamp.player.service

import android.media.audiofx.Equalizer

object AudioEqController {
    private var equalizer: Equalizer? = null
    private var minLevel: Short = -1500
    private var maxLevel: Short = 1500

    var eqEnabled: Boolean = false
        private set

    var bandLabels: List<String> = listOf("60", "230", "910", "3.6k", "14k")
        private set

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

    @Synchronized
    fun attach(audioSessionId: Int) {
        if (audioSessionId <= 0) return
        release()
        try {
            val eq = Equalizer(0, audioSessionId)
            val range = eq.bandLevelRange
            minLevel = range[0]
            maxLevel = range[1]
            val count = eq.numberOfBands.toInt().coerceAtLeast(1)
            val labels = mutableListOf<String>()
            for (i in 0 until count) {
                val hz = eq.getCenterFreq(i.toShort()) / 1000
                labels.add(if (hz >= 1000) "${hz / 1000}k" else "$hz")
            }
            bandLabels = labels
            if (normalizedLevels.size != count) {
                normalizedLevels = FloatArray(count) { 0f }
            }
            eq.enabled = eqEnabled
            for (i in 0 until count) {
                eq.setBandLevel(i.toShort(), toMillibel(normalizedLevels[i]))
            }
            equalizer = eq
        } catch (_: Exception) {
            equalizer = null
        }
    }

    @Synchronized
    fun setEnabled(enabled: Boolean) {
        eqEnabled = enabled
        try {
            equalizer?.enabled = enabled
        } catch (_: Exception) {
        }
    }

    @Synchronized
    fun setBandNormalized(bandIndex: Int, value: Float) {
        if (bandIndex !in normalizedLevels.indices) return
        val clamped = value.coerceIn(-1f, 1f)
        normalizedLevels[bandIndex] = clamped
        try {
            equalizer?.setBandLevel(bandIndex.toShort(), toMillibel(clamped))
        } catch (_: Exception) {
        }
    }

    @Synchronized
    fun applyPreset(name: String): FloatArray {
        val template = presets[name] ?: presets.values.first()
        val count = normalizedLevels.size
        for (i in 0 until count) {
            val mappedIdx = ((i.toFloat() / (count - 1).coerceAtLeast(1)) * (template.size - 1)).toInt()
                .coerceIn(0, template.lastIndex)
            setBandNormalized(i, template[mappedIdx])
        }
        return normalizedLevels.copyOf()
    }

    @Synchronized
    fun release() {
        try {
            equalizer?.release()
        } catch (_: Exception) {
        }
        equalizer = null
    }

    private fun toMillibel(normalized: Float): Short {
        val mid = (minLevel + maxLevel) / 2f
        val halfSpan = (maxLevel - minLevel) / 2f
        return (mid + normalized * halfSpan).toInt()
            .coerceIn(minLevel.toInt(), maxLevel.toInt())
            .toShort()
    }
}
