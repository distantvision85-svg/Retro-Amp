package com.retroamp.player.data

import org.json.JSONObject
import java.util.Base64
import kotlin.math.abs
import kotlin.random.Random

/**
 * Independent per-visualization customization profile.
 * Every one of the 18 visualizations stores its own theme-scape (5 tailored worlds each),
 * brightness, saturation, neon engine settings, animated frame, effect sizing (shrink/zoom),
 * direction/flow pattern, speed multiplier, color palette override, beat reaction settings,
 * and all 15 modular FX layers.
 */
data class VisPresetProfile(
    val themeScape: Int = 0,          // 0..4 tailored world for this visualization
    val brightnessScale: Float = 1.0f,// 0.45..1.75 continuous brightness scale
    val saturationScale: Float = 1.0f,// 0.40..1.80 continuous color saturation/vibrance
    val effectSize: Float = 1.0f,     // 0.45..2.00 continuous shrink/zoom scale
    val effectDirection: Int = 0,     // 0=FORWARD, 1=REVERSE, 2=CLOCKWISE, 3=COUNTER-CW, 4=PING-PONG, 5=RADIAL OUT, 6=RADIAL IN
    val speedMultiplier: Float = 1.0f,// 0.35..2.00 per-preset animation speed multiplier
    val neonIntensity: Float = 0.0f,  // 0.00..1.50 dedicated neon tube glow boost
    val neonEdgeMode: Int = 0,        // 0=OFF, 1=SUBTLE RIM, 2=ELECTRIC OUTLINE, 3=HYPER CYBER
    val neonFlicker: Float = 0.0f,    // 0.00..1.00 vintage neon hum/flicker synced to audio
    val animatedFrameMode: Int = 0,   // 0=OFF, 1=NEON PULSE, 2=CYBER HUD, 3=EQ BORDER, 4=PLASMA RING, 5=CRT BEZEL, 6=PRISM SHIMMER
    val colorModeOverride: Int = -1,  // -1=GLOBAL PALETTE, 0..9=per-preset palette override
    val colorTransform: Int = 0,      // 0=OFF, 1=HUE DRIFT, 2=FREQ RGB, 3=SOLARIZE, 4=BEAT INVERT, 5=POSTERIZE 6, 6=HOLO FOIL
    val symmetryMode: Int = 0,        // 0=OFF, 1=H-MIRROR, 2=V-MIRROR, 3=QUAD MIRROR, 4=KALEID 6x, 5=KALEID 8x, 6=KALEID 12x
    val spaceWarpMode: Int = 1,       // 0=OFF, 1=PRESET WARP, 2=SPIRAL TWIST, 3=POLAR TUNNEL, 4=FISHEYE LENS, 5=LIQUID RIPPLE, 6=TILE 2x2, 7=TILE 3x3
    val trailMode: Int = 2,           // 0=OFF (CRISP), 1=SUBTLE, 2=MEDIUM, 3=LIQUID, 4=SLIT-SCAN
    val motionFxMode: Int = 0,        // 0=OFF, 1=BEAT ZOOM, 2=SLOW SPIN, 3=ZOOM + SPIN, 4=DOUBLE VISION
    val spectrumOverlay: Int = 0,     // 0=OFF, 1=BOTTOM BARS, 2=MIRROR BARS, 3=EQ RING, 4=SUNBURST RAYS
    val waveformOverlay: Int = 0,     // 0=OFF, 1=MONO SCOPE, 2=STEREO L/R, 3=LISSAJOUS XY
    val energyOverlay: Int = 1,       // 0=OFF, 1=SHOCKWAVE RING, 2=LASER BEAMS, 3=LIGHTNING ARCS, 4=BEAT STROBE
    val particlePhysics: Int = 0,     // 0=PRESET AUTO, 1=BEAT BURSTS, 2=VORTEX SWIRL, 3=WARP STREAKS, 4=GRAVITY RAIN, 5=RISING EMBERS
    val simulationLayer: Int = 0,     // 0=OFF, 1=CHLADNI PLATE, 2=CYMATIC WAVES, 3=FLUID MARBLE, 4=FERROFLUID, 5=TURING CORAL
    val patternOverlay: Int = 0,      // 0=OFF, 1=TOPO CONTOURS, 2=CAUSTICS WEB, 3=STAINED GLASS, 4=MOIRE LATTICE, 5=LED DOT GRID
    val glowMode: Int = 1,            // 0=OFF, 1=SOFT BLOOM, 2=HEAVY BLOOM, 3=GOD RAYS, 4=ZOOM BLUR
    val prismLensMode: Int = 1,       // 0=OFF, 1=RGB SPLIT, 2=SHATTER PRISM, 3=GRAVITY LENS, 4=RAIN ON GLASS
    val retroDisplayMode: Int = 0,    // 0=PRESET AUTO, 1=OFF, 2=CRT SCANLINES, 3=PHOSPHOR GRILLE, 4=VHS GLITCH, 5=PIXELATE 8-BIT, 6=ASCII GLYPHS, 7=HALFTONE DOTS, 8=NEON EDGES
    val filmFramingMode: Int = 1,     // 0=OFF, 1=VIGNETTE, 2=FILM GRAIN, 3=VIGNETTE + GRAIN
    val beatAmplitude: Float = 1.0f,  // 0.00..2.10 continuous beat reaction amplitude
    val beatMask: Int = VisCustomConfig.BEAT_ALL
) {
    fun trailMultiplier(): Float = when (trailMode) {
        0 -> 0.0f
        1 -> 0.80f
        2 -> 1.0f
        3 -> 1.08f
        4 -> 1.04f
        else -> 1.0f
    }

    /**
     * Estimates relative GPU fragment cost for live HUD feedback (0=LOW, 1=MED, 2=HIGH).
     */
    fun gpuLoadLevel(presetIndex: Int): Int {
        var score = if (presetIndex == 15) 3 else if (presetIndex in listOf(12, 14, 16, 17)) 2 else 1
        if (glowMode >= 2) score += 1
        if (prismLensMode >= 2) score += 1
        if (retroDisplayMode >= 6) score += 1
        if (simulationLayer != 0) score += 1
        if (neonEdgeMode >= 2) score += 1
        if (animatedFrameMode != 0) score += 0 // lightweight perimeter pass
        return when {
            score >= 5 -> 2
            score >= 3 -> 1
            else -> 0
        }
    }

    fun activeCustomCount(): Int {
        var count = 0
        if (themeScape != 0) count++
        if (abs(brightnessScale - 1.0f) > 0.04f) count++
        if (abs(saturationScale - 1.0f) > 0.04f) count++
        if (abs(effectSize - 1.0f) > 0.04f) count++
        if (effectDirection != 0) count++
        if (abs(speedMultiplier - 1.0f) > 0.04f) count++
        if (neonIntensity > 0.04f) count++
        if (neonEdgeMode != 0) count++
        if (neonFlicker > 0.04f) count++
        if (animatedFrameMode != 0) count++
        if (colorModeOverride >= 0) count++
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
        if (abs(beatAmplitude - 1.0f) > 0.04f) count++
        if ((beatMask and VisCustomConfig.BEAT_ALL) != VisCustomConfig.BEAT_ALL) count++
        return count
    }

    fun toJsonObject(): JSONObject = JSONObject().apply {
        put("ts", themeScape)
        put("br", brightnessScale.toDouble())
        put("sat", saturationScale.toDouble())
        put("sz", effectSize.toDouble())
        put("dr", effectDirection)
        put("spd", speedMultiplier.toDouble())
        put("ni", neonIntensity.toDouble())
        put("ne", neonEdgeMode)
        put("nf", neonFlicker.toDouble())
        put("af", animatedFrameMode)
        put("cm", colorModeOverride)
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
        put("ba", beatAmplitude.toDouble())
        put("bm", beatMask and VisCustomConfig.BEAT_ALL)
    }

    companion object {
        fun fromJsonObject(o: JSONObject, fallback: VisPresetProfile = VisPresetProfile()): VisPresetProfile =
            VisPresetProfile(
                themeScape = o.optInt("ts", fallback.themeScape).coerceIn(0, 4),
                brightnessScale = o.optDouble("br", fallback.brightnessScale.toDouble()).toFloat().coerceIn(0.45f, 1.75f),
                saturationScale = o.optDouble("sat", fallback.saturationScale.toDouble()).toFloat().coerceIn(0.40f, 1.80f),
                effectSize = o.optDouble("sz", fallback.effectSize.toDouble()).toFloat().coerceIn(0.45f, 2.0f),
                effectDirection = o.optInt("dr", fallback.effectDirection).coerceIn(0, VisCustomConfig.effectDirectionOptions.lastIndex),
                speedMultiplier = o.optDouble("spd", fallback.speedMultiplier.toDouble()).toFloat().coerceIn(0.35f, 2.0f),
                neonIntensity = o.optDouble("ni", fallback.neonIntensity.toDouble()).toFloat().coerceIn(0.0f, 1.50f),
                neonEdgeMode = o.optInt("ne", fallback.neonEdgeMode).coerceIn(0, VisCustomConfig.neonEdgeOptions.lastIndex),
                neonFlicker = o.optDouble("nf", fallback.neonFlicker.toDouble()).toFloat().coerceIn(0.0f, 1.0f),
                animatedFrameMode = o.optInt("af", fallback.animatedFrameMode).coerceIn(0, VisCustomConfig.animatedFrameOptions.lastIndex),
                colorModeOverride = o.optInt("cm", fallback.colorModeOverride).coerceIn(-1, 9),
                colorTransform = o.optInt("ct", fallback.colorTransform).coerceIn(0, VisCustomConfig.colorTransformOptions.lastIndex),
                symmetryMode = o.optInt("sym", fallback.symmetryMode).coerceIn(0, VisCustomConfig.symmetryOptions.lastIndex),
                spaceWarpMode = o.optInt("sw", fallback.spaceWarpMode).coerceIn(0, VisCustomConfig.spaceWarpOptions.lastIndex),
                trailMode = o.optInt("tr", fallback.trailMode).coerceIn(0, VisCustomConfig.trailModeOptions.lastIndex),
                motionFxMode = o.optInt("mf", fallback.motionFxMode).coerceIn(0, VisCustomConfig.motionFxOptions.lastIndex),
                spectrumOverlay = o.optInt("sp", fallback.spectrumOverlay).coerceIn(0, VisCustomConfig.spectrumOverlayOptions.lastIndex),
                waveformOverlay = o.optInt("wf", fallback.waveformOverlay).coerceIn(0, VisCustomConfig.waveformOverlayOptions.lastIndex),
                energyOverlay = o.optInt("en", fallback.energyOverlay).coerceIn(0, VisCustomConfig.energyOverlayOptions.lastIndex),
                particlePhysics = o.optInt("pp", fallback.particlePhysics).coerceIn(0, VisCustomConfig.particlePhysicsOptions.lastIndex),
                simulationLayer = o.optInt("sim", fallback.simulationLayer).coerceIn(0, VisCustomConfig.simulationLayerOptions.lastIndex),
                patternOverlay = o.optInt("pat", fallback.patternOverlay).coerceIn(0, VisCustomConfig.patternOverlayOptions.lastIndex),
                glowMode = o.optInt("gl", fallback.glowMode).coerceIn(0, VisCustomConfig.glowModeOptions.lastIndex),
                prismLensMode = o.optInt("pr", fallback.prismLensMode).coerceIn(0, VisCustomConfig.prismLensOptions.lastIndex),
                retroDisplayMode = o.optInt("ret", fallback.retroDisplayMode).coerceIn(0, VisCustomConfig.retroDisplayOptions.lastIndex),
                filmFramingMode = o.optInt("fm", fallback.filmFramingMode).coerceIn(0, VisCustomConfig.filmFramingOptions.lastIndex),
                beatAmplitude = o.optDouble("ba", fallback.beatAmplitude.toDouble()).toFloat().coerceIn(0.0f, 2.2f),
                beatMask = o.optInt("bm", fallback.beatMask) and VisCustomConfig.BEAT_ALL
            )

        fun randomMix(): VisPresetProfile = VisPresetProfile(
            themeScape = Random.nextInt(0, 5),
            brightnessScale = (0.85f + Random.nextFloat() * 0.50f),
            saturationScale = (0.90f + Random.nextFloat() * 0.55f),
            effectSize = (0.65f + Random.nextFloat() * 0.90f),
            effectDirection = Random.nextInt(0, VisCustomConfig.effectDirectionOptions.size),
            speedMultiplier = (0.75f + Random.nextFloat() * 0.65f),
            neonIntensity = if (Random.nextFloat() < 0.55f) (0.25f + Random.nextFloat() * 0.85f) else 0.0f,
            neonEdgeMode = if (Random.nextFloat() < 0.40f) Random.nextInt(1, VisCustomConfig.neonEdgeOptions.size) else 0,
            neonFlicker = if (Random.nextFloat() < 0.30f) (0.15f + Random.nextFloat() * 0.50f) else 0.0f,
            animatedFrameMode = if (Random.nextFloat() < 0.55f) Random.nextInt(1, VisCustomConfig.animatedFrameOptions.size) else 0,
            colorModeOverride = if (Random.nextFloat() < 0.35f) Random.nextInt(0, 10) else -1,
            colorTransform = if (Random.nextFloat() < 0.40f) Random.nextInt(1, VisCustomConfig.colorTransformOptions.size) else 0,
            symmetryMode = if (Random.nextFloat() < 0.40f) Random.nextInt(1, VisCustomConfig.symmetryOptions.size) else 0,
            spaceWarpMode = Random.nextInt(0, VisCustomConfig.spaceWarpOptions.size),
            trailMode = Random.nextInt(0, VisCustomConfig.trailModeOptions.size),
            motionFxMode = if (Random.nextFloat() < 0.45f) Random.nextInt(1, VisCustomConfig.motionFxOptions.size) else 0,
            spectrumOverlay = if (Random.nextFloat() < 0.50f) Random.nextInt(1, VisCustomConfig.spectrumOverlayOptions.size) else 0,
            waveformOverlay = if (Random.nextFloat() < 0.35f) Random.nextInt(1, VisCustomConfig.waveformOverlayOptions.size) else 0,
            energyOverlay = Random.nextInt(0, VisCustomConfig.energyOverlayOptions.size),
            particlePhysics = Random.nextInt(0, VisCustomConfig.particlePhysicsOptions.size),
            simulationLayer = if (Random.nextFloat() < 0.45f) Random.nextInt(1, VisCustomConfig.simulationLayerOptions.size) else 0,
            patternOverlay = if (Random.nextFloat() < 0.40f) Random.nextInt(1, VisCustomConfig.patternOverlayOptions.size) else 0,
            glowMode = Random.nextInt(1, VisCustomConfig.glowModeOptions.size),
            prismLensMode = Random.nextInt(0, VisCustomConfig.prismLensOptions.size),
            retroDisplayMode = if (Random.nextFloat() < 0.35f) Random.nextInt(2, VisCustomConfig.retroDisplayOptions.size) else 1,
            filmFramingMode = Random.nextInt(0, VisCustomConfig.filmFramingOptions.size)
        )
    }
}

/**
 * Modular mix-and-match OpenGL visualizer configuration with independent
 * per-visualization profiles (18 presets x 5 tailored theme-scapes = 90 worlds)
 * and adaptive GPU performance tiering.
 */
data class VisCustomConfig(
    val colorTransform: Int = 0,
    val symmetryMode: Int = 0,
    val spaceWarpMode: Int = 1,
    val trailMode: Int = 2,
    val motionFxMode: Int = 0,
    val spectrumOverlay: Int = 0,
    val waveformOverlay: Int = 0,
    val energyOverlay: Int = 1,
    val particlePhysics: Int = 0,
    val simulationLayer: Int = 0,
    val patternOverlay: Int = 0,
    val glowMode: Int = 1,
    val prismLensMode: Int = 1,
    val retroDisplayMode: Int = 0,
    val filmFramingMode: Int = 1,
    val beatAmplitude: Float = 1.0f,
    val beatTargetsByPreset: Map<Int, Int> = emptyMap(),
    val profilesByPreset: Map<Int, VisPresetProfile> = emptyMap(),
    val performanceMode: Int = 0 // 0=AUTO ADAPTIVE, 1=FAST (60 FPS), 2=BALANCED, 3=ULTRA HD
) {
    fun defaultProfile(): VisPresetProfile = VisPresetProfile(
        colorTransform = colorTransform,
        symmetryMode = symmetryMode,
        spaceWarpMode = spaceWarpMode,
        trailMode = trailMode,
        motionFxMode = motionFxMode,
        spectrumOverlay = spectrumOverlay,
        waveformOverlay = waveformOverlay,
        energyOverlay = energyOverlay,
        particlePhysics = particlePhysics,
        simulationLayer = simulationLayer,
        patternOverlay = patternOverlay,
        glowMode = glowMode,
        prismLensMode = prismLensMode,
        retroDisplayMode = retroDisplayMode,
        filmFramingMode = filmFramingMode,
        beatAmplitude = beatAmplitude,
        beatMask = BEAT_ALL
    )

    fun profileFor(presetIndex: Int): VisPresetProfile {
        val existing = profilesByPreset[presetIndex]
        if (existing != null) return existing
        val legacyMask = (beatTargetsByPreset[presetIndex] ?: BEAT_ALL) and BEAT_ALL
        return defaultProfile().copy(beatMask = legacyMask)
    }

    fun updateProfile(presetIndex: Int, transform: (VisPresetProfile) -> VisPresetProfile): VisCustomConfig {
        val updatedProfile = transform(profileFor(presetIndex))
        val nextProfiles = profilesByPreset.toMutableMap()
        if (updatedProfile == defaultProfile()) {
            nextProfiles.remove(presetIndex)
        } else {
            nextProfiles[presetIndex] = updatedProfile
        }
        val nextMasks = beatTargetsByPreset.toMutableMap()
        val cleanMask = updatedProfile.beatMask and BEAT_ALL
        if (cleanMask == BEAT_ALL) nextMasks.remove(presetIndex) else nextMasks[presetIndex] = cleanMask
        return copy(
            profilesByPreset = nextProfiles,
            beatTargetsByPreset = nextMasks
        )
    }

    /**
     * Encodes the customization profile for [presetIndex] into a compact,
     * clipboard-safe Base64URL share code prefixed with [SHARE_CODE_PREFIX].
     */
    fun toShareCode(presetIndex: Int): String {
        val safePreset = presetIndex.coerceIn(0, 17)
        val payload = JSONObject().apply {
            put("v", 2)
            put("p", safePreset)
            put("cfg", profileFor(safePreset).toJsonObject())
        }.toString()
        val encoded = Base64.getUrlEncoder().withoutPadding()
            .encodeToString(payload.toByteArray(Charsets.UTF_8))
        return "$SHARE_CODE_PREFIX$encoded"
    }

    /**
     * Decodes a [SHARE_CODE_PREFIX] share code and applies it to [targetPresetIndex]
     * (or the encoded preset index if null). Returns Pair(updatedConfig, appliedPresetIndex)
     * or null if the code is invalid.
     */
    fun importShareCode(code: String, targetPresetIndex: Int? = null): Pair<VisCustomConfig, Int>? {
        val trimmed = code.trim()
        if (!trimmed.startsWith(SHARE_CODE_PREFIX, ignoreCase = true)) return null
        val encoded = trimmed.substring(SHARE_CODE_PREFIX.length).trim()
        if (encoded.isEmpty()) return null
        return runCatching {
            val rawJson = String(Base64.getUrlDecoder().decode(encoded), Charsets.UTF_8)
            val obj = JSONObject(rawJson)
            val cfgObj = obj.optJSONObject("cfg") ?: return null
            val presetIdx = (targetPresetIndex ?: obj.optInt("p", 0)).coerceIn(0, 17)
            val importedProfile = VisPresetProfile.fromJsonObject(cfgObj, defaultProfile())
            val next = updateProfile(presetIdx) { importedProfile }
            next to presetIdx
        }.getOrNull()
    }

    fun resetProfile(presetIndex: Int): VisCustomConfig {
        val nextProfiles = profilesByPreset.toMutableMap().apply { remove(presetIndex) }
        val nextMasks = beatTargetsByPreset.toMutableMap().apply { remove(presetIndex) }
        return copy(
            profilesByPreset = nextProfiles,
            beatTargetsByPreset = nextMasks
        )
    }

    fun copyProfileToAll(sourcePresetIndex: Int, presetCount: Int): VisCustomConfig {
        val src = profileFor(sourcePresetIndex)
        val nextProfiles = LinkedHashMap<Int, VisPresetProfile>(presetCount)
        val nextMasks = LinkedHashMap<Int, Int>(presetCount)
        val cleanMask = src.beatMask and BEAT_ALL
        for (i in 0 until presetCount) {
            nextProfiles[i] = src
            if (cleanMask != BEAT_ALL) nextMasks[i] = cleanMask
        }
        return copy(
            profilesByPreset = nextProfiles,
            beatTargetsByPreset = nextMasks
        )
    }

    fun customizedPresetCount(): Int =
        profilesByPreset.values.count { it.activeCustomCount() > 0 }

    fun beatMaskFor(presetIndex: Int): Int =
        (profilesByPreset[presetIndex]?.beatMask ?: beatTargetsByPreset[presetIndex] ?: BEAT_ALL) and BEAT_ALL

    fun isBeatEnabled(presetIndex: Int, bit: Int): Boolean =
        (beatMaskFor(presetIndex) and bit) != 0

    fun toggleBeatTarget(presetIndex: Int, bit: Int): VisCustomConfig {
        val next = beatMaskFor(presetIndex) xor bit
        return setBeatMaskForPreset(presetIndex, next)
    }

    fun setBeatMaskForPreset(presetIndex: Int, mask: Int): VisCustomConfig {
        val clean = mask and BEAT_ALL
        return updateProfile(presetIndex) { it.copy(beatMask = clean) }
    }

    fun applyBeatMaskToAll(mask: Int, presetCount: Int): VisCustomConfig {
        val clean = mask and BEAT_ALL
        val nextProfiles = profilesByPreset.toMutableMap()
        val nextMasks = LinkedHashMap<Int, Int>(presetCount)
        for (i in 0 until presetCount) {
            if (clean != BEAT_ALL) nextMasks[i] = clean
            val existing = nextProfiles[i]
            if (existing != null) {
                nextProfiles[i] = existing.copy(beatMask = clean)
            }
        }
        return copy(
            profilesByPreset = nextProfiles,
            beatTargetsByPreset = if (clean == BEAT_ALL) emptyMap() else nextMasks
        )
    }

    fun trailMultiplier(): Float = defaultProfile().trailMultiplier()

    fun activeCustomCount(): Int {
        val baseCount = defaultProfile().activeCustomCount()
        val presetSum = profilesByPreset.values.sumOf { it.activeCustomCount() }
        val legacyMasksOnly = beatTargetsByPreset.keys.count { it !in profilesByPreset }
        return baseCount + presetSum + legacyMasksOnly
    }

    fun activeCustomCountFor(presetIndex: Int): Int = profileFor(presetIndex).activeCustomCount()

    fun toJson(): String = JSONObject().apply {
        put("v", 3)
        put("perf", performanceMode)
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
        put("ba", beatAmplitude.toDouble())
        if (beatTargetsByPreset.isNotEmpty()) {
            val bmObj = JSONObject()
            beatTargetsByPreset.forEach { (k, v) -> bmObj.put(k.toString(), v and BEAT_ALL) }
            put("bm", bmObj)
        }
        if (profilesByPreset.isNotEmpty()) {
            val profObj = JSONObject()
            profilesByPreset.forEach { (k, profile) -> profObj.put(k.toString(), profile.toJsonObject()) }
            put("pp_map", profObj)
        }
    }.toString()

    companion object {
        const val SHARE_CODE_PREFIX = "RAMP2:"

        val performanceModeOptions = listOf(
            "AUTO ADAPT",
            "FAST 60FPS",
            "BALANCED",
            "ULTRA HD"
        )

        val neonEdgeOptions = listOf(
            "OFF",
            "SUBTLE RIM",
            "ELECTRIC OUTLINE",
            "HYPER CYBER"
        )

        val animatedFrameOptions = listOf(
            "OFF",
            "NEON PULSE",
            "CYBER HUD",
            "EQ BORDER",
            "PLASMA RING",
            "CRT BEZEL",
            "PRISM SHIMMER"
        )

        val brightnessOptions = listOf(
            0.55f to "DIM (55%)",
            0.80f to "SOFT (80%)",
            1.00f to "NORMAL (100%)",
            1.25f to "BRIGHT (125%)",
            1.55f to "VIVID (155%)"
        )

        val effectSizeOptions = listOf(
            0.55f to "WIDE / SHRINK",
            0.75f to "PULL BACK",
            1.00f to "1:1 NORMAL",
            1.35f to "ZOOM IN",
            1.80f to "MACRO ZOOM"
        )

        val effectDirectionOptions = listOf(
            "FORWARD",
            "REVERSE",
            "CLOCKWISE",
            "COUNTER-CW",
            "PING-PONG",
            "RADIAL OUT",
            "RADIAL IN"
        )

        /**
         * Visual accent swatch pairs (start ARGB, end ARGB) for the 10 global Color Palettes.
         */
        val paletteSwatchColors: List<Pair<Long, Long>> = listOf(
            0xFF00E5FFL to 0xFFFF2AD4L, // 0: Rainbow
            0xFF00FF9CL to 0xFFFFD600L, // 1: Beat Shift
            0xFFFF5500L to 0xFFFFD000L, // 2: Solar Fire
            0xFF00D4FFL to 0xFF0055FFL, // 3: Ocean Ice
            0xFF00FF66L to 0xFF008844L, // 4: Matrix Green
            0xFFFF2A85L to 0xFF6B00FFL, // 5: Synthwave
            0xFFFF9A00L to 0xFFFF1E6BL, // 6: Sunset Gold
            0xFF9B4DFFL to 0xFF00F0FFL, // 7: Ultraviolet
            0xFF00FFB8L to 0xFFFF00A8L, // 8: Hyper Cyber
            0xFFE0E8FFL to 0xFF7080A0L  // 9: Monochrome Chrome
        )

        /**
         * 5 curated Theme-Scapes per visualization (18 presets x 5 = 90 tailored worlds).
         */
        val themeScapesByPreset: List<List<String>> = listOf(
            listOf("CYBER NEON", "HYPERDRIVE BLUE", "CRIMSON CORE", "GOLDEN WARP", "QUANTUM MATRIX"),
            listOf("ABYSSAL NEON", "MOLTEN MAGMA", "TOXIC MERCURY", "PEARL OPAL", "ROYAL AMETHYST"),
            listOf("DEEP GALAXY", "BLUE HYPERJUMP", "CRIMSON DRIFT", "EMERALD SECTOR", "GOLDEN QUASAR"),
            listOf("SOLAR BLAZE", "BLUE PLASMA FIRE", "EMERALD WILDFIRE", "VIOLET HELLFIRE", "WHITE FORGE"),
            listOf("JEWEL MANDALA", "ROYAL GOLD", "CYBER PRISM", "EMERALD LOTUS", "ROSE QUARTZ"),
            listOf("MIAMI SUNSET", "CYBER TOKYO", "GOLDEN OUTRUN", "MIDNIGHT ARCTIC", "CRIMSON HORIZON"),
            listOf("ABYSSAL TEAL", "CRIMSON PULSE", "GOLDEN GENOME", "ULTRAVIOLET LAB", "EMERALD SPORE"),
            listOf("COSMIC VORTEX", "SOLAR MAELSTROM", "ARCTIC CYCLONE", "VENOM SWIRL", "NEON SINGULARITY"),
            listOf("TOTAL ECLIPSE", "BLUE GIANT", "BLOOD MOON", "EMERALD FLARE", "BINARY GOLD"),
            listOf("ARENA RAINBOW", "CLUB CYAN-PINK", "CRIMSON TACTICAL", "ACID GREEN", "GOLD STROBE"),
            listOf("EMERALD CRT", "AMBER PHOSPHOR", "ICE BLUE LAB", "MAGENTA VECTOR", "WHITE STUDIO"),
            listOf("MATRIX GREEN", "NEON CYAN CITY", "CRIMSON BREACH", "AMBER TERMINAL", "VIOLET SYNTH"),
            listOf("ORION QUASAR", "CARINA GOLD", "HORSEHEAD CRIMSON", "EMERALD PULSAR", "DEEP VOID ICE"),
            listOf("VELVET TIE-DYE", "ELECTRIC LIME", "SUNBURST PSYCH", "ARCTIC LIQUID", "INFRARED DREAM"),
            listOf("MOONLIT TIDE", "GOLDEN SUNSET", "TROPICAL LAGOON", "STORMY PACIFIC", "BIOLUMINESCENT"),
            listOf("TROPICAL LAGOON", "SAKURA SHRINE", "VOLCANIC CALDERA", "GLACIER CITADEL", "GOLDEN SUNSET"),
            listOf("ARCTIC EMERALD", "VIOLET STORM", "CRIMSON CORONA", "SOLAR GOLD", "GLACIAL CYAN"),
            listOf("ROYAL ORCHID", "GOLDEN TEMPLE", "JADE SANCTUARY", "CRYSTAL ICE", "CRIMSON BLOOM"),
            // 18: 16-BIT BARS
            listOf("ARCADE GOLD", "CASTLE NIGHT", "CLOUD KINGDOM", "LAVA BOSS", "STARLIGHT"),
            // 19: 16-BIT WAVE
            listOf("SKY OCEAN", "SUNSET STAGE", "EMERALD HILL", "NEON ARCADE", "ROYAL PALACE"),
            // 20: 16-BIT PIPES
            listOf("WARP GARDEN", "UNDERGROUND", "GOLD TREASURY", "ICE CAVERN", "FIRE FORTRESS"),
            // 21: WARP PLASMA
            listOf("PLASMA CYAN", "RED ALERT", "LCARS GOLD", "SUBSPACE VIOLET", "TACHYON EMERALD"),
            // 22: WARP SPECTRUM
            listOf("ENGINEERING CYAN", "AMBER TELEMETRY", "TACTICAL CRIMSON", "QUANTUM TEAL", "WHITE CORE"),
            // 23: WARP HARMONICS
            listOf("SUBSPACE BLUE", "SOLAR FLARE", "ION VIOLET", "DEFLECTOR GOLD", "EMERALD MATRIX"),
            // 24: POND RIPPLES
            listOf("SUNLIT POND", "FIREFLY DUSK", "LOTUS BLOOM", "RAINY MIST", "MOONLIGHT"),
            // 25: LILY BARS
            listOf("EMERALD REEDS", "CHERRY LOTUS", "MORNING DEW", "AMBER SUNSET", "TWILIGHT JADE"),
            // 26: FIREFLY DRIFT
            listOf("GOLDEN FIREFLIES", "STARLIT LAGOON", "SAKURA DRIFT", "EMERALD GLADE", "MISTY LANTERN")
        )

        /**
         * Curated 5-world accent gradient swatches for visual Theme-Scape chips.
         */
        val themeScapeSwatchesByPreset: List<List<Pair<Long, Long>>> = listOf(
            // 0: HYPER TUNNEL
            listOf(0xFF00E5FFL to 0xFFFF2AD4L, 0xFF0088FFL to 0xFF66F0FFL, 0xFFFF1E40L to 0xFFFF7A00L, 0xFFFFC400L to 0xFFFF6E00L, 0xFF00FF88L to 0xFF00C2FFL),
            // 1: LIQUID PLASMA
            listOf(0xFF00D4FFL to 0xFF7B2FFFL, 0xFFFF3D00L to 0xFFFFC107L, 0xFF00FF6AL to 0xFF00B8D4L, 0xFFE0F7FAL to 0xFFF8BBD0L, 0xFF9C27B0L to 0xFF3F51B5L),
            // 2: WARP STARFIELD
            listOf(0xFF2B4C9BL to 0xFF00E5FFL, 0xFF0066FFL to 0xFF80F0FFL, 0xFFB71C1CL to 0xFFFF5252L, 0xFF00796BL to 0xFF64FFDAL, 0xFFFF8F00L to 0xFFFFE57FL),
            // 3: INFERNO EQ
            listOf(0xFFFF3D00L to 0xFFFFD600L, 0xFF0080FFL to 0xFF66FFFFL, 0xFF00C853L to 0xFFB9F6CAL, 0xFF8E24AAL to 0xFFFF4081L, 0xFFCFD8DCL to 0xFFFFFFFFL),
            // 4: KALEIDOSCOPE
            listOf(0xFF8E24AAL to 0xFF00E5FFL, 0xFFFFB300L to 0xFFFFE082L, 0xFF00E5FFL to 0xFFFF00A8L, 0xFF00C853L to 0xFF1DE9B6L, 0xFFF06292L to 0xFFF8BBD0L),
            // 5: SYNTHWAVE GRID
            listOf(0xFFFF1E8AL to 0xFFFFB800L, 0xFF00F5C4L to 0xFFFF1E8AL, 0xFFFF6D00L to 0xFFFFEA00L, 0xFF00D4FFL to 0xFF448AFFL, 0xFFD50000L to 0xFFFF5252L),
            // 6: BIO HELIX
            listOf(0xFF00E5B0L to 0xFFFF2A85L, 0xFFFF1744L to 0xFFFF8A80L, 0xFFFFB300L to 0xFFFFF176L, 0xFF7C4DFFL to 0xFF00E5FFL, 0xFF00E676L to 0xFF69F0AEL),
            // 7: VORTEX SPIRAL
            listOf(0xFF6A1B9AL to 0xFF00E5FFL, 0xFFFF6D00L to 0xFFFFD600L, 0xFF0288D1L to 0xFF80DEEAL, 0xFF00C853L to 0xFFAEEA00L, 0xFFFF00A8L to 0xFF00F0FFL),
            // 8: SOLAR CORONA
            listOf(0xFFFF6D00L to 0xFFFFD54FL, 0xFF0091EAL to 0xFF80D8FFL, 0xFFB71C1CL to 0xFFFF5252L, 0xFF00C853L to 0xFF64FFDAL, 0xFFFFAB00L to 0xFFFFF59DL),
            // 9: LASER MATRIX
            listOf(0xFF00E5FFL to 0xFFFF2AD4L, 0xFF00F0FFL to 0xFFFF1E8AL, 0xFFFF1744L to 0xFFFF6E40L, 0xFF76FF03L to 0xFF00E676L, 0xFFFFD600L to 0xFFFFAB00L),
            // 10: STEREO SCOPE
            listOf(0xFF00E676L to 0xFF69F0AEL, 0xFFFF9100L to 0xFFFFD180L, 0xFF00B0FFL to 0xFF80D8FFL, 0xFFFF00A8L to 0xFFFF80ABL, 0xFFB0BEC5L to 0xFFFFFFFFL),
            // 11: CYBER RAIN
            listOf(0xFF00E676L to 0xFF00C853L, 0xFF00E5FFL to 0xFF2979FFL, 0xFFFF1744L to 0xFFD50000L, 0xFFFF9100L to 0xFFFFD600L, 0xFFAA00FFL to 0xFF00E5FFL),
            // 12: COSMIC NEBULA
            listOf(0xFF7C4DFFL to 0xFF00E5FFL, 0xFFFF8F00L to 0xFF40C4FFL, 0xFFD50032L to 0xFFFF6D00L, 0xFF00E676L to 0xFF18FFFFL, 0xFF1E88E5L to 0xFFB3E5FCL),
            // 13: ACID TRIP
            listOf(0xFF8E24AAL to 0xFFFF00A8L, 0xFF76FF03L to 0xFF00E5FFL, 0xFFFF6D00L to 0xFFFFEA00L, 0xFF00E5FFL to 0xFFE0F7FAL, 0xFFFF1744L to 0xFFFF9100L),
            // 14: OCEAN WAVES
            listOf(0xFF0D47A1L to 0xFF80DEEAL, 0xFFD84315L to 0xFFFFCA28L, 0xFF00838FL to 0xFF4DD0E1L, 0xFF37474FL to 0xFF90A4AEL, 0xFF006064L to 0xFF18FFFFL),
            // 15: CLOUD ISLAND
            listOf(0xFF00B8D4L to 0xFF66BB6AL, 0xFFAD1457L to 0xFFF48FB1L, 0xFF4E1111L to 0xFFFF6D00L, 0xFF0277BDL to 0xFFB3E5FCL, 0xFF6A1B9AL to 0xFFFF9800L),
            // 16: AURORA FJORD
            listOf(0xFF00E676L to 0xFF7C4DFFL, 0xFF7C4DFFL to 0xFFFF4081L, 0xFFFF1744L to 0xFFFF8A65L, 0xFFFFD600L to 0xFF00E676L, 0xFF00E5FFL to 0xFF448AFFL),
            // 17: FRACTAL LOTUS
            listOf(0xFFAB47BCL to 0xFFFFCA28L, 0xFFFF8F00L to 0xFFFFF59DL, 0xFF00BFA5L to 0xFF69F0AEL, 0xFF29B6F6L to 0xFFE1F5FEL, 0xFFC62828L to 0xFFFF8A80L),
            // 18: 16-BIT BARS
            listOf(0xFFFFD84DL to 0xFF39C854L, 0xFF9C27B0L to 0xFF00E5FFL, 0xFF42A5F5L to 0xFFFFE082L, 0xFFFF3D00L to 0xFFFFAB00L, 0xFF536DFEL to 0xFFFFD84DL),
            // 19: 16-BIT WAVE
            listOf(0xFF29B6F6L to 0xFF00E676L, 0xFFFF7043L to 0xFFFFD54FL, 0xFF00C853L to 0xFF69F0AEL, 0xFFFF2AD4L to 0xFF00E5FFL, 0xFF7E57C2L to 0xFFFFCA28L),
            // 20: 16-BIT PIPES
            listOf(0xFF2ECC40L to 0xFFFFD84DL, 0xFF26A69AL to 0xFF80CBC4L, 0xFFFFB300L to 0xFFFFE57FL, 0xFF00B0FFL to 0xFFB3E5FCL, 0xFFD84315L to 0xFFFF6E40L),
            // 21: WARP PLASMA
            listOf(0xFF00D8FFL to 0xFFE5A93BL, 0xFFFF2A4BL to 0xFFFF9100L, 0xFFE5A93BL to 0xFFFFE082L, 0xFF9D4EDDL to 0xFF00E5FFL, 0xFF00E676L to 0xFF00D8FFL),
            // 22: WARP SPECTRUM
            listOf(0xFF00D8FFL to 0xFFE5A93BL, 0xFFFFB300L to 0xFFFF6D00L, 0xFFFF1744L to 0xFFFF8A80L, 0xFF00BFA5L to 0xFF64FFDAL, 0xFFE0F7FAL to 0xFF00D8FFL),
            // 23: WARP HARMONICS
            listOf(0xFF00B0FFL to 0xFF00E5FFL, 0xFFFF6D00L to 0xFFFFD600L, 0xFF7C4DFFL to 0xFFFF4081L, 0xFFE5A93BL to 0xFF00D8FFL, 0xFF00E676L to 0xFF69F0AEL),
            // 24: POND RIPPLES
            listOf(0xFF38BDF8L to 0xFF4ADE80L, 0xFFFDE047L to 0xFF38BDF8L, 0xFFFB7185L to 0xFF4ADE80L, 0xFF67E8F9L to 0xFF94A3B8L, 0xFF60A5FAL to 0xFFE0F2FEL),
            // 25: LILY BARS
            listOf(0xFF4ADE80L to 0xFF86EFACL, 0xFFFB7185L to 0xFFFDE047L, 0xFF38BDF8L to 0xFFA7F3D0L, 0xFFFBBF24L to 0xFFFB7185L, 0xFF2DD4BFL to 0xFF34D399L),
            // 26: FIREFLY DRIFT
            listOf(0xFFFDE047L to 0xFF4ADE80L, 0xFF38BDF8L to 0xFFFDE047L, 0xFFF472B6L to 0xFFFDE047L, 0xFF4ADE80L to 0xFFA7F3D0L, 0xFFFBBF24L to 0xFF67E8F9L)
        )

        fun themeScapesFor(presetIndex: Int): List<String> =
            themeScapesByPreset[presetIndex.coerceIn(0, themeScapesByPreset.lastIndex)]

        fun themeScapeSwatchesFor(presetIndex: Int): List<Pair<Long, Long>> =
            themeScapeSwatchesByPreset[presetIndex.coerceIn(0, themeScapeSwatchesByPreset.lastIndex)]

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

        const val BEAT_BASE = 1 shl 0      // Base visualization geometry & simulations
        const val BEAT_COLOR = 1 shl 1     // Color shifts, hue drift, beat invert, holo
        const val BEAT_MOTION = 1 shl 2    // Beat zoom, spin, warp & VHS tear kicks
        const val BEAT_ENERGY = 1 shl 3    // Shockwaves, lasers, lightning, strobe & bloom
        const val BEAT_OVERLAY = 1 shl 4   // Spectrum bars/rings & oscilloscope boost
        const val BEAT_PARTICLES = 1 shl 5 // Particle bursts, velocity & spark flashes
        const val BEAT_ALL = 0x3F

        val beatAmplitudeOptions = listOf(
            0.0f to "OFF",
            0.55f to "SUBTLE",
            1.0f to "MED",
            1.50f to "PUNCHY",
            2.10f to "MAX"
        )

        val beatTargetOptions = listOf(
            BEAT_BASE to "BASE SCENE",
            BEAT_COLOR to "COLOR & HUE",
            BEAT_MOTION to "MOTION & WARP",
            BEAT_ENERGY to "ENERGY & GLOW",
            BEAT_OVERLAY to "AUDIO OVERLAYS",
            BEAT_PARTICLES to "PARTICLES"
        )

        fun fromJson(raw: String?): VisCustomConfig {
            if (raw.isNullOrBlank()) return VisCustomConfig()
            return try {
                val o = JSONObject(raw)
                val baseConfig = VisCustomConfig(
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
                    filmFramingMode = o.optInt("fm", 1).coerceIn(0, filmFramingOptions.lastIndex),
                    beatAmplitude = o.optDouble("ba", 1.0).toFloat().coerceIn(0.0f, 2.2f),
                    performanceMode = o.optInt("perf", 0).coerceIn(0, performanceModeOptions.lastIndex),
                    beatTargetsByPreset = buildMap {
                        val bm = o.optJSONObject("bm")
                        if (bm != null) {
                            val keys = bm.keys()
                            while (keys.hasNext()) {
                                val k = keys.next()
                                val idx = k.toIntOrNull()
                                if (idx != null && idx >= 0) {
                                    val mask = bm.optInt(k, BEAT_ALL) and BEAT_ALL
                                    if (mask != BEAT_ALL) put(idx, mask)
                                }
                            }
                        }
                    }
                )
                val fallbackProfile = baseConfig.defaultProfile()
                val loadedProfiles = buildMap {
                    val profObj = o.optJSONObject("pp_map")
                    if (profObj != null) {
                        val keys = profObj.keys()
                        while (keys.hasNext()) {
                            val k = keys.next()
                            val idx = k.toIntOrNull()
                            val item = profObj.optJSONObject(k)
                            if (idx != null && idx >= 0 && item != null) {
                                put(idx, VisPresetProfile.fromJsonObject(item, fallbackProfile))
                            }
                        }
                    }
                }
                baseConfig.copy(profilesByPreset = loadedProfiles)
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
