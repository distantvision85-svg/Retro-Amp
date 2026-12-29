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
            mode = FullSkinMode.HOLO_CHROME_KITTY,
            id = 1,
            displayName = "Holo Chrome Kitty",
            shortLabel = "HOLO KITTY",
            category = "Y2K CHROME",
            chassisStyle = PlayerChassisStyle.HOLO_CHROME,
            visStyle = PlayerVisStyle.CAT_DOME_WAVEFORM,
            eqThumbStyle = PlayerEqThumbStyle.PEARL_GEM,
            playMedallionResId = R.drawable.player_holo_paw_medallion,
            remotePackSlug = "holo-chrome-kitty"
        ),
        PlayerDeckSpec(
            mode = FullSkinMode.HARLEQUIN_RIOT,
            id = 2,
            displayName = "Harlequin Riot",
            shortLabel = "HARLEQUIN",
            category = "GOTH PUNK",
            chassisStyle = PlayerChassisStyle.OBSIDIAN_CHECKER,
            visStyle = PlayerVisStyle.RADIAL_MASCOT_RING,
            eqThumbStyle = PlayerEqThumbStyle.NEON_BAR,
            mascotResId = R.drawable.player_harlequin_mascot,
            remotePackSlug = "harlequin-riot"
        ),
        PlayerDeckSpec(
            mode = FullSkinMode.STRAWBERRY_DINER,
            id = 3,
            displayName = "Strawberry Soda Hop",
            shortLabel = "SODA HOP",
            category = "RETRO 50S",
            chassisStyle = PlayerChassisStyle.RETRO_DINER_ENAMEL,
            visStyle = PlayerVisStyle.ANALOG_VU_AND_CRT,
            eqThumbStyle = PlayerEqThumbStyle.DINER_PILL,
            accentLeftResId = R.drawable.player_soda_milkshake,
            accentRightResId = R.drawable.player_soda_milkshake,
            remotePackSlug = "strawberry-soda-hop"
        ),
        PlayerDeckSpec(
            mode = FullSkinMode.CLASSIC_BOW_KITTY,
            id = 4,
            displayName = "Classic Bow-Kitty",
            shortLabel = "BOW KITTY",
            category = "KAWAII",
            chassisStyle = PlayerChassisStyle.PORCELAIN_PASTEL,
            visStyle = PlayerVisStyle.PLUM_CRT_MIRROR,
            eqThumbStyle = PlayerEqThumbStyle.CAT_PAW,
            mascotResId = R.drawable.player_bow_dj_kitty,
            remotePackSlug = "classic-bow-kitty"
        ),
        PlayerDeckSpec(
            mode = FullSkinMode.GOTHIC_PUNK_KITTY,
            id = 5,
            displayName = "Gothic Punk-Kitty",
            shortLabel = "GOTH KITTY",
            category = "GOTH PUNK",
            chassisStyle = PlayerChassisStyle.RIVETED_CYBER_GOTH,
            visStyle = PlayerVisStyle.RIVETED_HUD_WAVE,
            eqThumbStyle = PlayerEqThumbStyle.GOTH_RIVET,
            crestResId = R.drawable.player_goth_crest,
            remotePackSlug = "gothic-punk-kitty"
        ),
        PlayerDeckSpec(
            mode = FullSkinMode.HELLO_KITTY_STUDIO,
            id = 6,
            displayName = "Hello Kitty Studio",
            shortLabel = "H.KITTY",
            category = "KAWAII",
            chassisStyle = PlayerChassisStyle.OBSIDIAN_CHECKER,
            visStyle = PlayerVisStyle.RADIAL_MASCOT_RING,
            eqThumbStyle = PlayerEqThumbStyle.NEON_BAR,
            remotePackSlug = "hello-kitty-studio"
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
        )
    )

    fun findById(id: Int): PlayerDeckSpec = specs.firstOrNull { it.id == id } ?: specs.first()
}
