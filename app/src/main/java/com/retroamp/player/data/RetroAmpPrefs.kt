package com.retroamp.player.data

import android.content.Context
import java.io.File

object RetroAmpPrefs {

    private const val PREFS_NAME = "retro_amp_prefs"

    val skinNames = listOf("CLASSIC", "MATRIX", "AMBER", "MIDNIGHT", "CRIMSON")
    val speedOptions = listOf(0.75f, 1.0f, 1.25f, 1.5f)
    val cycleIntervalOptions = listOf(10, 15, 30)

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getSkinId(context: Context): Int = prefs(context).getInt("skin_id", 0).coerceIn(0, skinNames.lastIndex)
    fun setSkinId(context: Context, id: Int) {
        prefs(context).edit().putInt("skin_id", id.coerceIn(0, skinNames.lastIndex)).apply()
    }

    fun getPlaybackSpeed(context: Context): Float = prefs(context).getFloat("playback_speed", 1.0f).coerceIn(0.5f, 2.0f)
    fun setPlaybackSpeed(context: Context, speed: Float) {
        prefs(context).edit().putFloat("playback_speed", speed.coerceIn(0.5f, 2.0f)).apply()
    }

    fun getKeepScreenAwake(context: Context): Boolean = prefs(context).getBoolean("keep_screen_awake", true)
    fun setKeepScreenAwake(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean("keep_screen_awake", value).apply()
    }

    fun getResumeLastTrack(context: Context): Boolean = prefs(context).getBoolean("resume_last_track", true)
    fun setResumeLastTrack(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean("resume_last_track", value).apply()
    }

    fun getLastTrackHash(context: Context): String = prefs(context).getString("last_track_hash", "") ?: ""
    fun getLastPositionMs(context: Context): Long = prefs(context).getLong("last_position_ms", 0L).coerceAtLeast(0L)
    fun saveLastPlayback(context: Context, sha256: String, posMs: Long) {
        prefs(context).edit()
            .putString("last_track_hash", sha256)
            .putLong("last_position_ms", posMs.coerceAtLeast(0L))
            .apply()
    }

    fun getVisPresetIndex(context: Context): Int = prefs(context).getInt("vis_preset_index", 0).coerceAtLeast(0)
    fun setVisPresetIndex(context: Context, idx: Int) {
        prefs(context).edit().putInt("vis_preset_index", idx.coerceAtLeast(0)).apply()
    }

    fun getVisAutoCycle(context: Context): Boolean = prefs(context).getBoolean("vis_auto_cycle", false)
    fun setVisAutoCycle(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean("vis_auto_cycle", enabled).apply()
    }

    fun getVisCycleSeconds(context: Context): Int = prefs(context).getInt("vis_cycle_seconds", 15).coerceIn(5, 120)
    fun setVisCycleSeconds(context: Context, sec: Int) {
        prefs(context).edit().putInt("vis_cycle_seconds", sec.coerceIn(5, 120)).apply()
    }

    fun getVisSensitivity(context: Context): Float = prefs(context).getFloat("vis_sensitivity", 1.0f).coerceIn(0.5f, 2.0f)
    fun setVisSensitivity(context: Context, sens: Float) {
        prefs(context).edit().putFloat("vis_sensitivity", sens.coerceIn(0.5f, 2.0f)).apply()
    }

    fun getVisEcoFps(context: Context): Boolean = prefs(context).getBoolean("vis_eco_fps", false)
    fun setVisEcoFps(context: Context, eco: Boolean) {
        prefs(context).edit().putBoolean("vis_eco_fps", eco).apply()
    }

    fun getEqEnabled(context: Context): Boolean = prefs(context).getBoolean("eq_enabled", false)
    fun getEqPresetIndex(context: Context): Int = prefs(context).getInt("eq_preset_index", 0).coerceAtLeast(0)
    fun getEqBands(context: Context): FloatArray {
        val raw = prefs(context).getString("eq_bands", null) ?: return FloatArray(5) { 0f }
        val parts = raw.split(",")
        return FloatArray(5) { i -> parts.getOrNull(i)?.toFloatOrNull()?.coerceIn(-1f, 1f) ?: 0f }
    }

    fun saveEqState(context: Context, enabled: Boolean, presetIndex: Int, bands: List<Float>) {
        prefs(context).edit()
            .putBoolean("eq_enabled", enabled)
            .putInt("eq_preset_index", presetIndex)
            .putString("eq_bands", bands.joinToString(","))
            .apply()
    }

    fun computeOfflineStorageBytes(context: Context): Long {
        val mediaDir = File(context.filesDir, "media")
        if (!mediaDir.exists()) return 0L
        return mediaDir.listFiles()?.sumOf { if (it.isFile) it.length() else 0L } ?: 0L
    }
}
