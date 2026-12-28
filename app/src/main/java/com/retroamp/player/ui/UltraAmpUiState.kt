package com.retroamp.player.ui

import com.retroamp.player.data.InstalledRemotePack
import com.retroamp.player.data.Track
import com.retroamp.player.data.VisCustomConfig

/**
 * Structured, immutable UI state groups designed to replace loose parameter
 * drilling across MainActivity, UltraAmpScreen, PrefsDialog, and deck renderers.
 */
data class PlaybackUiState(
    val tracks: List<Track> = emptyList(),
    val currentIndex: Int = -1,
    val selectedIndex: Int = -1,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val playbackSpeed: Float = 1.0f,
    val shuffleEnabled: Boolean = false,
    val repeatOneEnabled: Boolean = false,
    val volume: Float = 1.0f
) {
    val activeTrack: Track? get() = tracks.getOrNull(currentIndex)
    val safeDurationMs: Long get() = durationMs.coerceAtLeast(1L)
    val progressFraction: Float get() = (positionMs.toFloat() / safeDurationMs.toFloat()).coerceIn(0f, 1f)
}

data class EqUiState(
    val enabled: Boolean = false,
    val presetIndex: Int = 0,
    val bandLevels: List<Float> = List(10) { 0f },
    val preamp: Float = 0f,
    val stereoBalance: Float = 0f
)

data class VisUiState(
    val presetIndex: Int = 0,
    val autoCycle: Boolean = false,
    val cycleSeconds: Int = 20,
    val sensitivity: Float = 1.0f,
    val ecoFps: Boolean = false,
    val brightness: Float = 1.0f,
    val speed: Float = 1.0f,
    val trails: Float = 0.85f,
    val colorMode: Int = 0,
    val particlesMode: Int = 1,
    val is3dMode: Boolean = false,
    val customConfig: VisCustomConfig = VisCustomConfig()
)

data class DeckThemeUiState(
    val skinId: Int = 0,
    val playerStyleId: Int = 0,
    val activeRemotePackSlug: String = "",
    val activeRemotePack: InstalledRemotePack? = null,
    val customPrimaryHue: Float = 215f,
    val customAccentHue: Float = 135f,
    val customSaturation: Float = 0.85f,
    val liveSkinEffect: Int = 0,
    val liveSkinSpeed: Float = 1.0f
) {
    val isClassicDeck: Boolean get() = activeRemotePack == null && playerStyleId == 0
    val activeDeckKindLabel: String
        get() = when {
            activeRemotePack?.spec?.archetype?.startsWith("BLUEPRINT") == true -> "BLUEPRINT"
            activeRemotePack != null -> "REMOTE 1:1"
            playerStyleId != 0 -> "BUILT-IN CONCEPT"
            else -> "CLASSIC"
        }
}

data class CommunityUiState(
    val enabled: Boolean = true,
    val panelOpen: Boolean = false
)
