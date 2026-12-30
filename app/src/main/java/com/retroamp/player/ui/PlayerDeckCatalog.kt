package com.retroamp.player.ui

import androidx.annotation.DrawableRes
import com.retroamp.player.R

/**
 * Scalable Player Deck Rollout Registry.
 *
 * Separating deck metadata, asset slots, and visual archetypes from Compose layout code
 * lets Ultra-Amp roll out dozens of HD concept players cleanly—either as bundled
 * drawable-nodpi WebP packs or via future on-demand remote JSON + WebP skin packs.
 */
enum class PlayerChassisStyle {
    CLASSIC_THEMED,
    HOLO_CHROME,
    OBSIDIAN_CHECKER,
    RETRO_DINER_ENAMEL,
    PORCELAIN_PASTEL,
    RIVETED_CYBER_GOTH
}

enum class PlayerVisStyle {
    CLASSIC_LCD,
    CAT_DOME_WAVEFORM,
    RADIAL_MASCOT_RING,
    ANALOG_VU_AND_CRT,
    PLUM_CRT_MIRROR,
    RIVETED_HUD_WAVE
}

enum class PlayerEqThumbStyle {
    CLASSIC_KNOB,
    PEARL_GEM,
    NEON_BAR,
    DINER_PILL,
    CAT_PAW,
    GOTH_RIVET
}

data class PlayerDeckSpec(
    val mode: FullSkinMode,
    val id: Int,
    val displayName: String,
    val shortLabel: String,
    val category: String,
    val chassisStyle: PlayerChassisStyle,
    val visStyle: PlayerVisStyle,
    val eqThumbStyle: PlayerEqThumbStyle,
    @DrawableRes val crestResId: Int? = null,
    @DrawableRes val mascotResId: Int? = null,
    @DrawableRes val playMedallionResId: Int? = null,
    @DrawableRes val accentLeftResId: Int? = null,
    @DrawableRes val accentRightResId: Int? = null,
    val remotePackSlug: String? = null
)

object PlayerDeckCatalog {
    val specs: List<PlayerDeckSpec> = listOf(
        PlayerDeckSpec(
            mode = FullSkinMode.NONE,
            id = 0,
            displayName = "Classic Ultra-Amp",
            shortLabel = "CLASSIC",
            category = "CORE",
            chassisStyle = PlayerChassisStyle.CLASSIC_THEMED,
            visStyle = PlayerVisStyle.CLASSIC_LCD,
            eqThumbStyle = PlayerEqThumbStyle.CLASSIC_KNOB
        ),
        PlayerDeckSpec(
            mode = FullSkinMode.KEROPPI_POND,
            id = 7,
            displayName = "Keroppi Pond",
            shortLabel = "KEROPPI",
            category = "KAWAII",
            chassisStyle = PlayerChassisStyle.PORCELAIN_PASTEL,
            visStyle = PlayerVisStyle.RADIAL_MASCOT_RING,
            eqThumbStyle = PlayerEqThumbStyle.NEON_BAR,
            remotePackSlug = "keroppi-pond-studio"
        ),
        PlayerDeckSpec(
            mode = FullSkinMode.WARP_CORE_ENGINEERING,
            id = 8,
            displayName = "USS Resonance Warp Core",
            shortLabel = "WARP CORE",
            category = "SCI-FI",
            chassisStyle = PlayerChassisStyle.RIVETED_CYBER_GOTH,
            visStyle = PlayerVisStyle.RIVETED_HUD_WAVE,
            eqThumbStyle = PlayerEqThumbStyle.NEON_BAR,
            remotePackSlug = "warp-core-engineering"
        ),
        PlayerDeckSpec(
            mode = FullSkinMode.HELLO_KITTY_KEROPPI_DUO,
            id = 9,
            displayName = "Hello Kitty & Keroppi",
            shortLabel = "HK & KEROPPI",
            category = "INTERACTIVE KAWAII",
            chassisStyle = PlayerChassisStyle.PORCELAIN_PASTEL,
            visStyle = PlayerVisStyle.RADIAL_MASCOT_RING,
            eqThumbStyle = PlayerEqThumbStyle.CAT_PAW
        ),
        PlayerDeckSpec(
            mode = FullSkinMode.PIXEL_PLATFORMER_16BIT,
            id = 10,
            displayName = "16-Bit Platformer",
            shortLabel = "16-BIT",
            category = "16-BIT ARCADE",
            chassisStyle = PlayerChassisStyle.RIVETED_CYBER_GOTH,
            visStyle = PlayerVisStyle.CLASSIC_LCD,
            eqThumbStyle = PlayerEqThumbStyle.NEON_BAR
        )
    )

    fun findById(id: Int): PlayerDeckSpec = specs.firstOrNull { it.id == id } ?: specs.first()
}
