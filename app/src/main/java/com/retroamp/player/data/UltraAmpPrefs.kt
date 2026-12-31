package com.retroamp.player.data

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import java.io.File

object UltraAmpPrefs {

    private const val PREFS_NAME = "retro_amp_prefs"
    const val DEFAULT_CHAT_SERVER_URL = "https://apps-backend-659234514529.us-west1.run.app"

    val skinNames = listOf("CLASSIC", "MATRIX", "AMBER", "MIDNIGHT", "CRIMSON", "CUSTOM", "LIVE")
    val liveSkinEffects = listOf("OIL SLICK", "AURORA", "NEON PULSE", "PRISM FLOW", "CHROME", "LAVA EMBER")
    val liveSkinSpeedOptions = listOf(0.5f to "SLOW", 1.0f to "MED", 1.8f to "FAST")
    val speedOptions = listOf(0.75f, 1.0f, 1.25f, 1.5f)
    val cycleIntervalOptions = listOf(10, 15, 30)
    val visBrightnessOptions = listOf(0.75f to "DIM", 1.0f to "BAL", 1.32f to "VIVID")
    val visSpeedOptions = listOf(0.65f to "CHILL", 1.0f to "MED", 1.45f to "FAST")
    val visTrailOptions = listOf(0.84f to "CRISP", 1.0f to "MED", 1.08f to "LIQUID")
    val visColorModes = listOf(
        "RAINBOW", "BEAT", "CYBER", "FIRE", "PHOSPHOR",
        "VAPORWAVE", "ICE", "AMBER", "THERMAL", "SILVER"
    )
    val visParticlesModes = listOf("OFF", "MED", "MAX")
    val videoFitModes = listOf("FIT", "FILL", "STRETCH", "3D TILT")
    val tilt3dSensitivityOptions = listOf(0.55f to "LOW", 0.85f to "MED", 1.25f to "HIGH")
    val video3dCurveOptions = listOf(0.55f to "SUBTLE", 1.0f to "MED", 1.55f to "DEEP")
    val video3dFillModes = listOf("NORMAL", "STRETCH", "WIDE")
    val playlistSortModes = listOf("ORD", "A-Z", "ART", "TIME", "FAV")

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getSkinId(context: Context): Int =
        prefs(context).getInt("skin_id", 0).coerceIn(0, com.retroamp.player.ui.UltraAmpColors.MAX_SKIN_ID)
    fun setSkinId(context: Context, id: Int) {
        prefs(context).edit().putInt("skin_id", id.coerceIn(0, com.retroamp.player.ui.UltraAmpColors.MAX_SKIN_ID)).apply()
    }

    fun getPlayerStyleId(context: Context): Int =
        prefs(context).getInt("player_style_id", 0).coerceIn(0, 20)
    fun setPlayerStyleId(context: Context, id: Int) {
        prefs(context).edit().putInt("player_style_id", id.coerceIn(0, 20)).apply()
    }

    fun getActiveRemotePackSlug(context: Context): String =
        prefs(context).getString("active_remote_pack_slug", "")?.trim() ?: ""
    fun setActiveRemotePackSlug(context: Context, slug: String) {
        prefs(context).edit().putString("active_remote_pack_slug", slug.trim()).apply()
    }

    fun getPlaybackSpeed(context: Context): Float = prefs(context).getFloat("playback_speed", 1.0f).coerceIn(0.5f, 2.0f)
    fun setPlaybackSpeed(context: Context, speed: Float) {
        prefs(context).edit().putFloat("playback_speed", speed.coerceIn(0.5f, 2.0f)).apply()
    }

    fun getShuffleEnabled(context: Context): Boolean = prefs(context).getBoolean("shuffle_enabled", false)
    fun setShuffleEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean("shuffle_enabled", enabled).apply()
    }

    fun getRepeatOne(context: Context): Boolean = prefs(context).getBoolean("repeat_one", false)
    fun setRepeatOne(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean("repeat_one", enabled).apply()
    }

    fun getKeepScreenAwake(context: Context): Boolean = prefs(context).getBoolean("keep_screen_awake", true)
    fun setKeepScreenAwake(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean("keep_screen_awake", value).apply()
    }

    fun getResumeLastTrack(context: Context): Boolean = prefs(context).getBoolean("resume_last_track", true)
    fun setResumeLastTrack(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean("resume_last_track", value).apply()
    }

    fun getCommunityEnabled(context: Context): Boolean =
        prefs(context).getBoolean("community_enabled", true)

    fun setCommunityEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean("community_enabled", enabled).apply()
    }

    fun getAutoUpdateEnabled(context: Context): Boolean =
        prefs(context).getBoolean("auto_update_enabled", true)

    fun setAutoUpdateEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean("auto_update_enabled", enabled).apply()
    }

    fun getLastUpdateCheckMs(context: Context): Long =
        prefs(context).getLong("last_update_check_ms", 0L).coerceAtLeast(0L)

    fun setLastUpdateCheckMs(context: Context, timestampMs: Long) {
        prefs(context).edit().putLong("last_update_check_ms", timestampMs).apply()
    }

    fun getCopyLocalFiles(context: Context): Boolean = prefs(context).getBoolean("copy_local_files", false)
    fun setCopyLocalFiles(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean("copy_local_files", value).apply()
    }

    fun getPlaylistSortMode(context: Context): Int =
        prefs(context).getInt("playlist_sort_mode", 0).coerceIn(0, playlistSortModes.lastIndex)

    fun setPlaylistSortMode(context: Context, mode: Int) {
        prefs(context).edit().putInt("playlist_sort_mode", mode.coerceIn(0, playlistSortModes.lastIndex)).apply()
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

    fun getPondOutfitIndex(context: Context): Int = prefs(context).getInt("pond_outfit_index", 0).coerceIn(0, 3)
    fun setPondOutfitIndex(context: Context, idx: Int) {
        prefs(context).edit().putInt("pond_outfit_index", idx.coerceIn(0, 3)).apply()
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

    fun getVisBrightness(context: Context): Float = prefs(context).getFloat("vis_brightness", 1.0f).coerceIn(0.5f, 1.6f)
    fun setVisBrightness(context: Context, value: Float) {
        prefs(context).edit().putFloat("vis_brightness", value.coerceIn(0.5f, 1.6f)).apply()
    }

    fun getVisSpeed(context: Context): Float = prefs(context).getFloat("vis_speed", 1.0f).coerceIn(0.4f, 2.0f)
    fun setVisSpeed(context: Context, value: Float) {
        prefs(context).edit().putFloat("vis_speed", value.coerceIn(0.4f, 2.0f)).apply()
    }

    fun getVisTrails(context: Context): Float = prefs(context).getFloat("vis_trails", 1.0f).coerceIn(0.7f, 1.15f)
    fun setVisTrails(context: Context, value: Float) {
        prefs(context).edit().putFloat("vis_trails", value.coerceIn(0.7f, 1.15f)).apply()
    }

    fun getVisColorMode(context: Context): Int = prefs(context).getInt("vis_color_mode", 0).coerceIn(0, visColorModes.lastIndex)
    fun setVisColorMode(context: Context, mode: Int) {
        prefs(context).edit().putInt("vis_color_mode", mode.coerceIn(0, visColorModes.lastIndex)).apply()
    }

    fun getVisParticlesMode(context: Context): Int = prefs(context).getInt("vis_particles_mode", 1).coerceIn(0, visParticlesModes.lastIndex)
    fun setVisParticlesMode(context: Context, mode: Int) {
        prefs(context).edit().putInt("vis_particles_mode", mode.coerceIn(0, visParticlesModes.lastIndex)).apply()
    }

    fun getEqEnabled(context: Context): Boolean = prefs(context).getBoolean("eq_enabled", false)
    fun getEqPresetIndex(context: Context): Int = prefs(context).getInt("eq_preset_index", 0).coerceAtLeast(0)
    fun getEqBands(context: Context): FloatArray {
        val raw = prefs(context).getString("eq_bands_10", null)
        if (raw != null) {
            val parts = raw.split(",")
            return FloatArray(10) { i -> parts.getOrNull(i)?.toFloatOrNull()?.coerceIn(-1f, 1f) ?: 0f }
        }
        // Migrate legacy 5-band EQ if present
        val legacy = prefs(context).getString("eq_bands", null) ?: return FloatArray(10) { 0f }
        val p = legacy.split(",").map { it.toFloatOrNull()?.coerceIn(-1f, 1f) ?: 0f }
        val b0 = p.getOrElse(0) { 0f }
        val b1 = p.getOrElse(1) { 0f }
        val b2 = p.getOrElse(2) { 0f }
        val b3 = p.getOrElse(3) { 0f }
        val b4 = p.getOrElse(4) { 0f }
        return floatArrayOf(b0, (b0 + b1) * 0.5f, b1, (b1 + b2) * 0.5f, b2, b3, (b3 + b4) * 0.5f, b4, b4, b4)
    }

    fun getEqPreamp(context: Context): Float = prefs(context).getFloat("eq_preamp", 0f).coerceIn(-1f, 1f)
    fun setEqPreamp(context: Context, value: Float) {
        prefs(context).edit().putFloat("eq_preamp", value.coerceIn(-1f, 1f)).apply()
    }

    fun getEqBalance(context: Context): Float = prefs(context).getFloat("eq_balance", 0f).coerceIn(-1f, 1f)
    fun setEqBalance(context: Context, value: Float) {
        prefs(context).edit().putFloat("eq_balance", value.coerceIn(-1f, 1f)).apply()
    }

    fun saveEqState(context: Context, enabled: Boolean, presetIndex: Int, bands: List<Float>) {
        prefs(context).edit()
            .putBoolean("eq_enabled", enabled)
            .putInt("eq_preset_index", presetIndex)
            .putString("eq_bands_10", bands.joinToString(","))
            .apply()
    }

    fun getCustomEqBands(context: Context): FloatArray {
        val raw = prefs(context).getString("eq_custom_bands_10", null) ?: return FloatArray(10) { 0f }
        val parts = raw.split(",")
        return FloatArray(10) { i -> parts.getOrNull(i)?.toFloatOrNull()?.coerceIn(-1f, 1f) ?: 0f }
    }

    enum class AudioOutputRoute(val key: String, val label: String) {
        SPEAKER("speaker", "SPK"),
        BLUETOOTH("bluetooth", "BT"),
        WIRED("wired", "AUX")
    }

    fun detectAudioOutputRoute(context: Context): AudioOutputRoute {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            ?: return AudioOutputRoute.SPEAKER
        val outputs = am.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        var hasWired = false
        for (dev in outputs) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                (dev.type == AudioDeviceInfo.TYPE_BLE_HEADSET || dev.type == AudioDeviceInfo.TYPE_BLE_SPEAKER)
            ) {
                return AudioOutputRoute.BLUETOOTH
            }
            when (dev.type) {
                AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
                AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> return AudioOutputRoute.BLUETOOTH
                AudioDeviceInfo.TYPE_WIRED_HEADSET,
                AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
                AudioDeviceInfo.TYPE_USB_HEADSET,
                AudioDeviceInfo.TYPE_USB_DEVICE,
                AudioDeviceInfo.TYPE_AUX_LINE -> hasWired = true
            }
        }
        return if (hasWired) AudioOutputRoute.WIRED else AudioOutputRoute.SPEAKER
    }

    fun getAutoOutputEqEnabled(context: Context): Boolean =
        prefs(context).getBoolean("eq_auto_output_route", true)

    fun setAutoOutputEqEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean("eq_auto_output_route", enabled).apply()
    }

    fun hasEqProfileForRoute(context: Context, route: AudioOutputRoute): Boolean =
        prefs(context).contains("eq_route_bands_${route.key}")

    fun getEqBandsForRoute(context: Context, route: AudioOutputRoute): FloatArray {
        val raw = prefs(context).getString("eq_route_bands_${route.key}", null)
            ?: return getEqBands(context)
        val parts = raw.split(",")
        return FloatArray(10) { i -> parts.getOrNull(i)?.toFloatOrNull()?.coerceIn(-1f, 1f) ?: 0f }
    }

    fun getEqPresetForRoute(context: Context, route: AudioOutputRoute): Int =
        prefs(context).getInt("eq_route_preset_${route.key}", getEqPresetIndex(context)).coerceAtLeast(0)

    fun saveEqStateForRoute(
        context: Context,
        route: AudioOutputRoute,
        presetIndex: Int,
        bands: List<Float>
    ) {
        prefs(context).edit()
            .putInt("eq_route_preset_${route.key}", presetIndex)
            .putString("eq_route_bands_${route.key}", bands.joinToString(","))
            .apply()
    }

    fun saveCustomEqBands(context: Context, bands: List<Float>) {
        prefs(context).edit().putString("eq_custom_bands_10", bands.joinToString(",")).apply()
    }

    fun computeOfflineStorageBytes(context: Context): Long {
        val mediaDir = File(context.filesDir, "media")
        if (!mediaDir.exists()) return 0L
        return mediaDir.listFiles()?.sumOf { if (it.isFile) it.length() else 0L } ?: 0L
    }

    fun getChatClientId(context: Context): String {
        val existing = prefs(context).getString("chat_client_id", null)
        if (!existing.isNullOrBlank() && existing.length >= 12) return existing
        val chars = "abcdefghijklmnopqrstuvwxyz0123456789"
        val rnd = java.security.SecureRandom()
        val generated = "ra_" + (1..16).map { chars[rnd.nextInt(chars.length)] }.joinToString("")
        prefs(context).edit().putString("chat_client_id", generated).apply()
        return generated
    }

    fun getChatHandle(context: Context): String {
        val saved = prefs(context).getString("chat_handle", null)?.trim()
        if (!saved.isNullOrBlank() && saved.length >= 2) return saved
        val id = getChatClientId(context)
        return "Listener-${id.takeLast(4).uppercase()}"
    }

    fun setChatHandle(context: Context, handle: String) {
        val clean = handle.trim().take(24)
        if (clean.length >= 2) {
            prefs(context).edit().putString("chat_handle", clean).apply()
        }
    }

    fun getChatRoom(context: Context): String =
        prefs(context).getString("chat_room", "#lounge")?.takeIf { it.isNotBlank() } ?: "#lounge"

    fun setChatRoom(context: Context, room: String) {
        if (room.isNotBlank()) {
            prefs(context).edit().putString("chat_room", room.trim()).apply()
        }
    }

    fun getChatServerUrl(context: Context): String =
        prefs(context).getString("chat_server_url", DEFAULT_CHAT_SERVER_URL)
            ?.trim()?.ifBlank { DEFAULT_CHAT_SERVER_URL } ?: DEFAULT_CHAT_SERVER_URL

    fun setChatServerUrl(context: Context, url: String) {
        val clean = url.trim().trimEnd('/').ifBlank { DEFAULT_CHAT_SERVER_URL }
        prefs(context).edit().putString("chat_server_url", clean).apply()
    }

    fun getChatSessionToken(context: Context): String {
        val raw = prefs(context).getString("chat_session_token", "") ?: ""
        val plain = UltraAmpChatCrypto.unprotectSecret(raw)
        if (raw.isNotBlank() && plain == raw) {
            val wrapped = UltraAmpChatCrypto.protectSecret(plain)
            if (wrapped != raw) {
                prefs(context).edit().putString("chat_session_token", wrapped).apply()
            }
        }
        return plain
    }

    fun setChatSessionToken(context: Context, token: String) {
        val protected = UltraAmpChatCrypto.protectSecret(token.trim())
        prefs(context).edit().putString("chat_session_token", protected).apply()
    }

    fun getChatEcPublicKey(context: Context): String =
        prefs(context).getString("chat_ec_public_key", "") ?: ""

    fun getChatEcPrivateKey(context: Context): String {
        val raw = prefs(context).getString("chat_ec_private_key", "") ?: ""
        val plain = UltraAmpChatCrypto.unprotectSecret(raw)
        // Transparently migrate legacy plaintext private key into AndroidKeyStore-wrapped format
        if (raw.isNotBlank() && plain == raw) {
            val wrapped = UltraAmpChatCrypto.protectSecret(plain)
            if (wrapped != raw) {
                prefs(context).edit().putString("chat_ec_private_key", wrapped).apply()
            }
        }
        return plain
    }

    fun saveChatEcKeyPair(context: Context, publicKeyB64: String, privateKeyB64: String) {
        val wrappedPriv = UltraAmpChatCrypto.protectSecret(privateKeyB64)
        prefs(context).edit()
            .putString("chat_ec_public_key", publicKeyB64)
            .putString("chat_ec_private_key", wrappedPriv)
            .apply()
    }

    fun getKnownPeerPublicKey(context: Context, dmRoom: String): String {
        val p = prefs(context)
        val shaKey = "chat_tofu_sha_${UltraAmpChatCrypto.sha256Hex(dmRoom).take(32)}"
        val modern = p.getString(shaKey, "") ?: ""
        if (modern.isNotBlank()) return modern
        // Migrate legacy 32-bit hashCode key if present
        val legacyKey = "chat_tofu_pk_${dmRoom.hashCode()}"
        val legacy = p.getString(legacyKey, "") ?: ""
        if (legacy.isNotBlank()) {
            p.edit().putString(shaKey, legacy).remove(legacyKey).apply()
        }
        return legacy
    }

    fun setKnownPeerPublicKey(context: Context, dmRoom: String, pubKey: String) {
        if (pubKey.isNotBlank()) {
            val shaKey = "chat_tofu_sha_${UltraAmpChatCrypto.sha256Hex(dmRoom).take(32)}"
            prefs(context).edit().putString(shaKey, pubKey).apply()
        }
    }

    fun getChatRoomPassphrase(context: Context, roomCode: String): String {
        val key = "chat_room_key_${roomCode.trim().lowercase()}"
        val raw = prefs(context).getString(key, "") ?: ""
        val plain = UltraAmpChatCrypto.unprotectSecret(raw)
        if (raw.isNotBlank() && plain == raw) {
            val wrapped = UltraAmpChatCrypto.protectSecret(plain)
            if (wrapped != raw) {
                prefs(context).edit().putString(key, wrapped).apply()
            }
        }
        return plain
    }

    fun setChatRoomPassphrase(context: Context, roomCode: String, passphrase: String) {
        val key = "chat_room_key_${roomCode.trim().lowercase()}"
        val clean = passphrase.trim()
        val editor = prefs(context).edit()
        if (clean.isBlank()) editor.remove(key) else editor.putString(key, UltraAmpChatCrypto.protectSecret(clean))
        editor.apply()
    }

    fun getMutedChatUsers(context: Context): Set<String> =
        HashSet(prefs(context).getStringSet("chat_muted_users", emptySet()) ?: emptySet())

    fun toggleMutedChatUser(context: Context, userId: String): Set<String> {
        val updated = getMutedChatUsers(context).toMutableSet()
        if (!updated.add(userId)) {
            updated.remove(userId)
        }
        prefs(context).edit().putStringSet("chat_muted_users", HashSet(updated)).apply()
        return updated
    }

    fun getCustomPrimaryHue(context: Context): Float =
        prefs(context).getFloat("custom_primary_hue", 215f).coerceIn(0f, 360f)

    fun setCustomPrimaryHue(context: Context, hue: Float) {
        prefs(context).edit().putFloat("custom_primary_hue", hue.coerceIn(0f, 360f)).apply()
    }

    fun getCustomAccentHue(context: Context): Float =
        prefs(context).getFloat("custom_accent_hue", 135f).coerceIn(0f, 360f)

    fun setCustomAccentHue(context: Context, hue: Float) {
        prefs(context).edit().putFloat("custom_accent_hue", hue.coerceIn(0f, 360f)).apply()
    }

    fun getCustomSaturation(context: Context): Float =
        prefs(context).getFloat("custom_saturation", 0.85f).coerceIn(0.2f, 1.0f)

    fun setCustomSaturation(context: Context, sat: Float) {
        prefs(context).edit().putFloat("custom_saturation", sat.coerceIn(0.2f, 1.0f)).apply()
    }

    fun getLiveSkinEffect(context: Context): Int =
        prefs(context).getInt("live_skin_effect", 0).coerceIn(0, liveSkinEffects.lastIndex)

    fun setLiveSkinEffect(context: Context, effect: Int) {
        prefs(context).edit().putInt("live_skin_effect", effect.coerceIn(0, liveSkinEffects.lastIndex)).apply()
    }

    fun getLiveSkinSpeed(context: Context): Float =
        prefs(context).getFloat("live_skin_speed", 1.0f).coerceIn(0.25f, 2.5f)

    fun setLiveSkinSpeed(context: Context, speed: Float) {
        prefs(context).edit().putFloat("live_skin_speed", speed.coerceIn(0.25f, 2.5f)).apply()
    }

    fun getVideoFitMode(context: Context): Int =
        prefs(context).getInt("video_fit_mode", 0).coerceIn(0, videoFitModes.lastIndex)

    fun setVideoFitMode(context: Context, mode: Int) {
        prefs(context).edit().putInt("video_fit_mode", mode.coerceIn(0, videoFitModes.lastIndex)).apply()
    }

    fun getVis3dMode(context: Context): Boolean =
        prefs(context).getBoolean("vis_3d_mode", false)

    fun setVis3dMode(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean("vis_3d_mode", enabled).apply()
    }

    fun getTilt3dSensitivity(context: Context): Float =
        prefs(context).getFloat("tilt_3d_sensitivity", 0.85f).coerceIn(0.4f, 1.6f)

    fun setTilt3dSensitivity(context: Context, sensitivity: Float) {
        prefs(context).edit().putFloat("tilt_3d_sensitivity", sensitivity.coerceIn(0.4f, 1.6f)).apply()
    }

    fun getVideo3dCurve(context: Context): Float =
        prefs(context).getFloat("video_3d_curve", 1.0f).coerceIn(0.4f, 1.7f)

    fun setVideo3dCurve(context: Context, curve: Float) {
        prefs(context).edit().putFloat("video_3d_curve", curve.coerceIn(0.4f, 1.7f)).apply()
    }

    fun getVideo3dFillMode(context: Context): Int =
        prefs(context).getInt("video_3d_fill_mode", 1).coerceIn(0, video3dFillModes.lastIndex)

    fun setVideo3dFillMode(context: Context, mode: Int) {
        prefs(context).edit().putInt("video_3d_fill_mode", mode.coerceIn(0, video3dFillModes.lastIndex)).apply()
    }

    fun getAllow3dAutoRotate(context: Context): Boolean =
        prefs(context).getBoolean("allow_3d_auto_rotate", true)

    fun setAllow3dAutoRotate(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean("allow_3d_auto_rotate", enabled).apply()
    }

    fun getVisCustomConfig(context: Context): VisCustomConfig =
        VisCustomConfig.fromJson(prefs(context).getString("vis_custom_config_json", null))

    fun setVisCustomConfig(context: Context, config: VisCustomConfig) {
        prefs(context).edit().putString("vis_custom_config_json", config.toJson()).apply()
    }

    fun getHapticTouchEnabled(context: Context): Boolean =
        prefs(context).getBoolean("haptic_touch_enabled", true)

    fun setHapticTouchEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean("haptic_touch_enabled", enabled).apply()
    }

    data class SavedCloseState(
        val hasSavedState: Boolean = false,
        val wasPlaying: Boolean = false,
        val activePlaylistId: Long? = null,
        val selectedIndex: Int = -1,
        val showEq: Boolean = false,
        val showVis: Boolean = false,
        val showVideo: Boolean = false,
        val showChat: Boolean = false,
        val fullscreenVis: Boolean = false,
        val fullscreenVideo: Boolean = false,
        val volume: Float = 1f
    )

    fun saveFullAppStateSync(
        context: Context,
        trackHash: String,
        positionMs: Long,
        wasPlaying: Boolean,
        activePlaylistId: Long?,
        selectedIndex: Int,
        showEq: Boolean,
        showVis: Boolean,
        showVideo: Boolean,
        showChat: Boolean,
        fullscreenVis: Boolean,
        fullscreenVideo: Boolean,
        shuffleEnabled: Boolean,
        repeatOneEnabled: Boolean,
        volume: Float,
        visPresetIndex: Int,
        visCustomConfig: VisCustomConfig
    ) {
        val editor = prefs(context).edit()
        if (trackHash.isNotBlank()) {
            editor.putString("last_track_hash", trackHash)
            editor.putLong("last_position_ms", positionMs.coerceAtLeast(0L))
        }
        editor
            .putBoolean("has_saved_close_state", true)
            .putBoolean("saved_was_playing", wasPlaying)
            .putLong("saved_playlist_id", activePlaylistId ?: -1L)
            .putInt("saved_selected_index", selectedIndex)
            .putBoolean("saved_show_eq", showEq)
            .putBoolean("saved_show_vis", showVis)
            .putBoolean("saved_show_video", showVideo)
            .putBoolean("saved_show_chat", showChat)
            .putBoolean("saved_fullscreen_vis", fullscreenVis)
            .putBoolean("saved_fullscreen_video", fullscreenVideo)
            .putBoolean("shuffle_enabled", shuffleEnabled)
            .putBoolean("repeat_one", repeatOneEnabled)
            .putFloat("saved_volume", volume.coerceIn(0f, 1f))
            .putInt("vis_preset_index", visPresetIndex.coerceAtLeast(0))
            .putString("vis_custom_config_json", visCustomConfig.toJson())
            .commit()
    }

    fun getSavedCloseState(context: Context): SavedCloseState {
        val p = prefs(context)
        if (!p.getBoolean("has_saved_close_state", false)) return SavedCloseState()
        val plId = p.getLong("saved_playlist_id", -1L).takeIf { it > 0L }
        return SavedCloseState(
            hasSavedState = true,
            wasPlaying = p.getBoolean("saved_was_playing", false),
            activePlaylistId = plId,
            selectedIndex = p.getInt("saved_selected_index", -1),
            showEq = p.getBoolean("saved_show_eq", false),
            showVis = p.getBoolean("saved_show_vis", false),
            showVideo = p.getBoolean("saved_show_video", false),
            showChat = p.getBoolean("saved_show_chat", false),
            fullscreenVis = p.getBoolean("saved_fullscreen_vis", false),
            fullscreenVideo = p.getBoolean("saved_fullscreen_video", false),
            volume = p.getFloat("saved_volume", 1f).coerceIn(0f, 1f)
        )
    }

    fun clearSavedWasPlaying(context: Context) {
        prefs(context).edit().putBoolean("saved_was_playing", false).apply()
    }

    fun getChatModerationEnabled(context: Context): Boolean =
        prefs(context).getBoolean("chat_moderation_enabled", true)

    fun setChatModerationEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean("chat_moderation_enabled", enabled).apply()
    }

    fun getChatInviteOnlyMode(context: Context): Boolean =
        prefs(context).getBoolean("chat_invite_only_mode", false)

    fun setChatInviteOnlyMode(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean("chat_invite_only_mode", enabled).apply()
    }

    fun getReportedMessageIds(context: Context): Set<String> =
        prefs(context).getStringSet("chat_reported_msg_ids", emptySet())?.toSet() ?: emptySet()

    fun addReportedMessageId(context: Context, msgId: Long) {
        if (msgId <= 0L) return
        val updated = getReportedMessageIds(context).toMutableSet()
        updated.add(msgId.toString())
        prefs(context).edit().putStringSet("chat_reported_msg_ids", updated).apply()
    }

    fun recordModerationReport(
        context: Context,
        targetHandle: String,
        targetId: String,
        room: String,
        reason: String,
        excerpt: String
    ) {
        val existing = prefs(context).getString("chat_moderation_reports_log", "") ?: ""
        val entry = "${System.currentTimeMillis()}|$room|$targetHandle($targetId)|$reason|${excerpt.take(120)}"
        val combined = (listOf(entry) + existing.lines().filter { it.isNotBlank() }).take(50).joinToString("\n")
        prefs(context).edit().putString("chat_moderation_reports_log", combined).apply()
    }
}
