package com.retroamp.player.data

import org.json.JSONObject
import kotlin.random.Random

/**
 * Modular mix-and-match OpenGL visualizer configuration.
 * Defaults preserve Retro-Amp's signature balanced look while allowing
 * every layer, warp, simulation, overlay, optical, and retro effect
 * to be mixed and matched independently.
 */
data class VisCustomConfig(
    val colorTransform: Int = 0,     // 0=OFF, 1=HUE DRIFT, 2=FREQ RGB, 3=SOLARIZE, 4=BEAT INVERT, 5=POSTERIZE 6, 6=HOLO FOIL
    val symmetryMode: Int = 0,       // 0=OFF, 1=H-MIRROR, 2=V-MIRROR, 3=QUAD MIRROR, 4=KALEID 6x, 5=KALEID 8x, 6=KALEID 12x
    val spaceWarpMode: Int = 1,      // 0=OFF, 1=PRESET WARP, 2=SPIRAL TWIST, 3=POLAR TUNNEL, 4=FISHEYE LENS, 5=LIQUID RIPPLE, 6=TILE 2x2, 7=TILE 3x3
    val trailMode: Int = 2,          // 0=OFF (CRISP), 1=SUBTLE, 2=MEDIUM, 3=LIQUID, 4=SLIT-SCAN
    val motionFxMode: Int = 0,       // 0=OFF, 1=BEAT ZOOM, 2=SLOW SPIN, 3=ZOOM + SPIN, 4=DOUBLE VISION
    val spectrumOverlay: Int = 0,    // 0=OFF, 1=BOTTOM BARS, 2=MIRROR BARS, 3=EQ RING, 4=SUNBURST RAYS
    val waveformOverlay: Int = 0,    // 0=OFF, 1=MONO SCOPE, 2=STEREO L/R, 3=LISSAJOUS XY
    val energyOverlay: Int = 1,      // 0=OFF, 1=SHOCKWAVE RING, 2=LASER BEAMS, 3=LIGHTNING ARCS, 4=BEAT STROBE
    val particlePhysics: Int = 0,    // 0=PRESET AUTO, 1=BEAT BURSTS, 2=VORTEX SWIRL, 3=WARP STREAKS, 4=GRAVITY RAIN, 5=RISING EMBERS
    val simulationLayer: Int = 0,    // 0=OFF, 1=CHLADNI PLATE, 2=CYMATIC WAVES, 3=FLUID MARBLE, 4=FERROFLUID, 5=TURING CORAL
    val patternOverlay: Int = 0,     // 0=OFF, 1=TOPO CONTOURS, 2=CAUSTICS WEB, 3=STAINED GLASS, 4=MOIRE LATTICE, 5=LED DOT GRID
    val glowMode: Int = 1,           // 0=OFF, 1=SOFT BLOOM, 2=HEAVY BLOOM, 3=GOD RAYS, 4=ZOOM BLUR
    val prismLensMode: Int = 1,      // 0=OFF, 1=RGB SPLIT, 2=SHATTER PRISM, 3=GRAVITY LENS, 4=RAIN ON GLASS
    val retroDisplayMode: Int = 0,   // 0=PRESET AUTO, 1=OFF, 2=CRT SCANLINES, 3=PHOSPHOR GRILLE, 4=VHS GLITCH, 5=PIXELATE 8-BIT, 6=ASCII GLYPHS, 7=HALFTONE DOTS, 8=NEON EDGES
    val filmFramingMode: Int = 1     // 0=OFF, 1=VIGNETTE, 2=FILM GRAIN, 3=VIGNETTE + GRAIN
) {
    fun trailMultiplier(): Float = when (trailMode) {
        0 -> 0.0f
        1 -> 0.80f
        2 -> 1.0f
        3 -> 1.08f
        4 -> 1.04f
        else -> 1.0f
    }

    fun activeCustomCount(): Int {
        var count = 0
        if (colorTransform != 0) count++
        if (symmetryMode != 0) count++
        if (spaceWarpMode != 1) count++
        if (trailMode != 2) count++
        if (motionFxMode != 0) count++
        if (spectrumOverlay != 0) count++
        if (waveformOverlay != 0) count++
        if (energyOverlay != 1) count++
        if (particlePhysics != 0) count++
        if (simulationLayer != 0) count++
        if (patternOverlay != 0) count++
        if (glowMode != 1) count++
        if (prismLensMode != 1) count++
        if (retroDisplayMode != 0) count++
        if (filmFramingMode != 1) count++
        return count
    }

    fun toJson(): String = JSONObject().apply {
        put("ct", colorTransform)
        put("sym", symmetryMode)
        put("sw", spaceWarpMode)
        put("tr", trailMode)
        put("mf", motionFxMode)
        put("sp", spectrumOverlay)
        put("wf", waveformOverlay)
        put("en", energyOverlay)
        put("pp", particlePhysics)
        put("sim", simulationLayer)
        put("pat", patternOverlay)
        put("gl", glowMode)
        put("pr", prismLensMode)
        put("ret", retroDisplayMode)
        put("fm", filmFramingMode)
    }.toString()

    companion object {
        val colorTransformOptions = listOf("OFF", "HUE DRIFT", "FREQ RGB", "SOLARIZE", "BEAT INVERT", "POSTERIZE 6", "HOLO FOIL")
        val symmetryOptions = listOf("OFF", "H-MIRROR", "V-MIRROR", "QUAD MIRROR", "KALEID 6x", "KALEID 8x", "KALEID 12x")
        val spaceWarpOptions = listOf("OFF", "PRESET WARP", "SPIRAL TWIST", "POLAR TUNNEL", "FISHEYE LENS", "LIQUID RIPPLE", "TILE 2x2", "TILE 3x3")
        val trailModeOptions = listOf("OFF (CRISP)", "SUBTLE", "MEDIUM", "LIQUID", "SLIT-SCAN")
        val motionFxOptions = listOf("OFF", "BEAT ZOOM", "SLOW SPIN", "ZOOM + SPIN", "DOUBLE VISION")
        val spectrumOverlayOptions = listOf("OFF", "BOTTOM BARS", "MIRROR BARS", "EQ RING", "SUNBURST RAYS")
        val waveformOverlayOptions = listOf("OFF", "MONO SCOPE", "STEREO L/R", "LISSAJOUS XY")
        val energyOverlayOptions = listOf("OFF", "SHOCKWAVE RING", "LASER BEAMS", "LIGHTNING ARCS", "BEAT STROBE")
        val particlePhysicsOptions = listOf("PRESET AUTO", "BEAT BURSTS", "VORTEX SWIRL", "WARP STREAKS", "GRAVITY RAIN", "RISING EMBERS")
        val simulationLayerOptions = listOf("OFF", "CHLADNI PLATE", "CYMATIC WAVES", "FLUID MARBLE", "FERROFLUID", "TURING CORAL")
        val patternOverlayOptions = listOf("OFF", "TOPO CONTOURS", "CAUSTICS WEB", "STAINED GLASS", "MOIRE LATTICE", "LED DOT GRID")
        val glowModeOptions = listOf("OFF", "SOFT BLOOM", "HEAVY BLOOM", "GOD RAYS", "ZOOM BLUR")
        val prismLensOptions = listOf("OFF", "RGB SPLIT", "SHATTER PRISM", "GRAVITY LENS", "RAIN ON GLASS")
        val retroDisplayOptions = listOf("PRESET AUTO", "OFF", "CRT SCANLINES", "PHOSPHOR GRILLE", "VHS GLITCH", "PIXELATE 8-BIT", "ASCII GLYPHS", "HALFTONE DOTS", "NEON EDGES")
        val filmFramingOptions = listOf("OFF", "VIGNETTE", "FILM GRAIN", "VIGNETTE + GRAIN")

        fun fromJson(raw: String?): VisCustomConfig {
            if (raw.isNullOrBlank()) return VisCustomConfig()
            return try {
                val o = JSONObject(raw)
                VisCustomConfig(
                    colorTransform = o.optInt("ct", 0).coerceIn(0, colorTransformOptions.lastIndex),
                    symmetryMode = o.optInt("sym", 0).coerceIn(0, symmetryOptions.lastIndex),
                    spaceWarpMode = o.optInt("sw", 1).coerceIn(0, spaceWarpOptions.lastIndex),
                    trailMode = o.optInt("tr", 2).coerceIn(0, trailModeOptions.lastIndex),
                    motionFxMode = o.optInt("mf", 0).coerceIn(0, motionFxOptions.lastIndex),
                    spectrumOverlay = o.optInt("sp", 0).coerceIn(0, spectrumOverlayOptions.lastIndex),
                    waveformOverlay = o.optInt("wf", 0).coerceIn(0, waveformOverlayOptions.lastIndex),
                    energyOverlay = o.optInt("en", 1).coerceIn(0, energyOverlayOptions.lastIndex),
                    particlePhysics = o.optInt("pp", 0).coerceIn(0, particlePhysicsOptions.lastIndex),
                    simulationLayer = o.optInt("sim", 0).coerceIn(0, simulationLayerOptions.lastIndex),
                    patternOverlay = o.optInt("pat", 0).coerceIn(0, patternOverlayOptions.lastIndex),
                    glowMode = o.optInt("gl", 1).coerceIn(0, glowModeOptions.lastIndex),
                    prismLensMode = o.optInt("pr", 1).coerceIn(0, prismLensOptions.lastIndex),
                    retroDisplayMode = o.optInt("ret", 0).coerceIn(0, retroDisplayOptions.lastIndex),
                    filmFramingMode = o.optInt("fm", 1).coerceIn(0, filmFramingOptions.lastIndex)
                )
            } catch (_: Exception) {
                VisCustomConfig()
            }
        }

        fun randomMix(): VisCustomConfig = VisCustomConfig(
            colorTransform = if (Random.nextFloat() < 0.45f) Random.nextInt(1, colorTransformOptions.size) else 0,
            symmetryMode = if (Random.nextFloat() < 0.45f) Random.nextInt(1, symmetryOptions.size) else 0,
            spaceWarpMode = Random.nextInt(0, spaceWarpOptions.size),
            trailMode = Random.nextInt(0, trailModeOptions.size),
            motionFxMode = if (Random.nextFloat() < 0.45f) Random.nextInt(1, motionFxOptions.size) else 0,
            spectrumOverlay = if (Random.nextFloat() < 0.55f) Random.nextInt(1, spectrumOverlayOptions.size) else 0,
            waveformOverlay = if (Random.nextFloat() < 0.40f) Random.nextInt(1, waveformOverlayOptions.size) else 0,
            energyOverlay = Random.nextInt(0, energyOverlayOptions.size),
            particlePhysics = Random.nextInt(0, particlePhysicsOptions.size),
            simulationLayer = if (Random.nextFloat() < 0.50f) Random.nextInt(1, simulationLayerOptions.size) else 0,
            patternOverlay = if (Random.nextFloat() < 0.45f) Random.nextInt(1, patternOverlayOptions.size) else 0,
            glowMode = Random.nextInt(1, glowModeOptions.size),
            prismLensMode = Random.nextInt(0, prismLensOptions.size),
            retroDisplayMode = if (Random.nextFloat() < 0.40f) Random.nextInt(2, retroDisplayOptions.size) else 1,
            filmFramingMode = Random.nextInt(0, filmFramingOptions.size)
        )
    }
}
