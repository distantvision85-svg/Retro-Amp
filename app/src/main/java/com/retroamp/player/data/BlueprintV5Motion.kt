package com.retroamp.player.data

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.sin

/**
 * BLUEPRINT_V5 Motion & Signal Bus Architecture.
 *
 * Pure-Kotlin data contracts, normalized audio/interaction signal bus (`DeckSignalSnapshot`),
 * and shift-left budget validator (`BlueprintV5MotionContract`) aligned 1:1 with
 * `schemas/blueprint_v5.schema.json`.
 */

data class BlueprintV5KineticBinding(
    val property: String = "SCALE",
    val signal: String = "BASS",
    val curve: String = "SPRING_TIGHT",
    val minValue: Float = 0f,
    val maxValue: Float = 1f,
    val threshold: Float = 0f
) {
    fun evaluate(snapshot: DeckSignalSnapshot): Float {
        val raw = snapshot.valueOf(signal).coerceIn(0f, 1f)
        val gated = if (raw < threshold) 0f else if (threshold >= 0.999f) 1f else (raw - threshold) / (1f - threshold)
        val shaped = when (curve.uppercase()) {
            "EASE_OUT" -> 1f - (1f - gated) * (1f - gated)
            "SPRING_BOUNCY" -> {
                val base = 1f - (1f - gated) * (1f - gated)
                (base + sin(gated * PI.toFloat()) * 0.12f).coerceIn(0f, 1.15f)
            }
            "SPRING_TIGHT" -> gated * (2f - gated)
            "THRESHOLD_PULSE" -> if (gated > 0f) 1f else 0f
            else -> gated
        }
        return minValue + (maxValue - minValue) * shaped
    }

    fun toJson(): JSONObject = JSONObject().apply {
        put("property", property)
        put("signal", signal)
        put("curve", curve)
        put("minValue", minValue.toDouble())
        put("maxValue", maxValue.toDouble())
        put("threshold", threshold.toDouble())
    }

    companion object {
        fun fromJson(obj: JSONObject?): BlueprintV5KineticBinding? {
            if (obj == null) return null
            return BlueprintV5KineticBinding(
                property = obj.optString("property", "SCALE").trim().uppercase(),
                signal = obj.optString("signal", "BASS").trim().uppercase(),
                curve = obj.optString("curve", "SPRING_TIGHT").trim().uppercase(),
                minValue = obj.optDouble("minValue", 0.0).toFloat(),
                maxValue = obj.optDouble("maxValue", 1.0).toFloat(),
                threshold = obj.optDouble("threshold", 0.0).toFloat().coerceIn(0f, 1f)
            )
        }
    }
}

data class BlueprintV5ParticleEmitterSpec(
    val id: String,
    val preset: String = "SPARKS",
    val maxParticles: Int = 24,
    val spawnRate: Float = 6f,
    val gravity: Float = -0.25f,
    val burstSignal: String = "BEAT_IMPULSE",
    val burstCount: Int = 6,
    val colorHex: String = ""
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("preset", preset)
        put("maxParticles", maxParticles)
        put("spawnRate", spawnRate.toDouble())
        put("gravity", gravity.toDouble())
        put("burstSignal", burstSignal)
        put("burstCount", burstCount)
        if (colorHex.isNotBlank()) put("colorHex", colorHex)
    }

    companion object {
        fun fromJson(obj: JSONObject?): BlueprintV5ParticleEmitterSpec? {
            if (obj == null) return null
            return BlueprintV5ParticleEmitterSpec(
                id = obj.optString("id", "").trim(),
                preset = obj.optString("preset", "SPARKS").trim().uppercase(),
                maxParticles = obj.optInt("maxParticles", 24),
                spawnRate = obj.optDouble("spawnRate", 6.0).toFloat(),
                gravity = obj.optDouble("gravity", -0.25).toFloat(),
                burstSignal = obj.optString("burstSignal", "BEAT_IMPULSE").trim().uppercase(),
                burstCount = obj.optInt("burstCount", 6),
                colorHex = obj.optString("colorHex", "").trim()
            )
        }
    }
}

data class BlueprintV5ShaderStageSpec(
    val id: String,
    val preset: String = "WARP_PLASMA_GL",
    val reactivitySignal: String = "BASS",
    val speed: Float = 1f,
    val turbulence: Float = 0.65f,
    val opacity: Float = 0.85f
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("preset", preset)
        put("reactivitySignal", reactivitySignal)
        put("speed", speed.toDouble())
        put("turbulence", turbulence.toDouble())
        put("opacity", opacity.toDouble())
    }

    companion object {
        fun fromJson(obj: JSONObject?): BlueprintV5ShaderStageSpec? {
            if (obj == null) return null
            return BlueprintV5ShaderStageSpec(
                id = obj.optString("id", "").trim(),
                preset = obj.optString("preset", "WARP_PLASMA_GL").trim().uppercase(),
                reactivitySignal = obj.optString("reactivitySignal", "BASS").trim().uppercase(),
                speed = obj.optDouble("speed", 1.0).toFloat(),
                turbulence = obj.optDouble("turbulence", 0.65).toFloat(),
                opacity = obj.optDouble("opacity", 0.85).toFloat()
            )
        }
    }
}

data class BlueprintV5ActorRigSpec(
    val id: String,
    val assetKey: String,
    val playMode: String = "STATE_DRIVEN",
    val bassBounce: Boolean = true,
    val idleBreath: Boolean = true,
    val beatTilt: Boolean = true,
    val tapJump: Boolean = true,
    val sparkleHalo: Boolean = true,
    val defaultState: String = "IDLE",
    val spriteColumns: Int = 1,
    val spriteRows: Int = 1,
    val frameCount: Int = 1,
    val fps: Float = 8f,
    val stateAssets: Map<String, String> = emptyMap()
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("assetKey", assetKey)
        put("playMode", playMode)
        put("bassBounce", bassBounce)
        put("idleBreath", idleBreath)
        put("beatTilt", beatTilt)
        put("tapJump", tapJump)
        put("sparkleHalo", sparkleHalo)
        put("defaultState", defaultState)
        if (spriteColumns > 1) put("spriteColumns", spriteColumns)
        if (spriteRows > 1) put("spriteRows", spriteRows)
        if (frameCount > 1) put("frameCount", frameCount)
        if (fps != 8f) put("fps", fps.toDouble())
        if (stateAssets.isNotEmpty()) {
            val sObj = JSONObject()
            stateAssets.forEach { (k, v) -> sObj.put(k, v) }
            put("stateAssets", sObj)
        }
    }

    companion object {
        fun fromJson(obj: JSONObject?): BlueprintV5ActorRigSpec? {
            if (obj == null) return null
            val stMap = linkedMapOf<String, String>()
            obj.optJSONObject("stateAssets")?.let { sObj ->
                val keys = sObj.keys()
                while (keys.hasNext()) {
                    val k = keys.next().trim().uppercase()
                    val v = sObj.optString(k, sObj.optString(k.lowercase(), "")).trim().lowercase()
                    if (k.isNotBlank() && v.isNotBlank()) stMap[k] = v
                }
            }
            val cols = obj.optInt("spriteColumns", 1).coerceIn(1, 32)
            val rows = obj.optInt("spriteRows", 1).coerceIn(1, 32)
            val maxFrames = (cols * rows).coerceAtLeast(1)
            val rawFrames = obj.optInt("frameCount", maxFrames)
            return BlueprintV5ActorRigSpec(
                id = obj.optString("id", "").trim(),
                assetKey = obj.optString("assetKey", "").trim(),
                playMode = obj.optString("playMode", "STATE_DRIVEN").trim().uppercase(),
                bassBounce = obj.optBoolean("bassBounce", true),
                idleBreath = obj.optBoolean("idleBreath", true),
                beatTilt = obj.optBoolean("beatTilt", true),
                tapJump = obj.optBoolean("tapJump", true),
                sparkleHalo = obj.optBoolean("sparkleHalo", true),
                defaultState = obj.optString("defaultState", "IDLE").trim().uppercase(),
                spriteColumns = cols,
                spriteRows = rows,
                frameCount = rawFrames.coerceIn(1, maxFrames),
                fps = obj.optDouble("fps", 8.0).toFloat().coerceIn(1f, 60f),
                stateAssets = stMap
            )
        }
    }
}

data class BlueprintV5MotionRig(
    val smoothingAttack: Float = 0.45f,
    val smoothingDecay: Float = 0.14f,
    val beatThreshold: Float = 0.58f,
    val reduceMotionFallback: Boolean = true,
    val emitters: List<BlueprintV5ParticleEmitterSpec> = emptyList(),
    val shaders: List<BlueprintV5ShaderStageSpec> = emptyList(),
    val actors: List<BlueprintV5ActorRigSpec> = emptyList()
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("smoothingAttack", smoothingAttack.toDouble())
        put("smoothingDecay", smoothingDecay.toDouble())
        put("beatThreshold", beatThreshold.toDouble())
        put("reduceMotionFallback", reduceMotionFallback)
        put("emitters", JSONArray().apply { emitters.forEach { put(it.toJson()) } })
        put("shaders", JSONArray().apply { shaders.forEach { put(it.toJson()) } })
        put("actors", JSONArray().apply { actors.forEach { put(it.toJson()) } })
    }

    companion object {
        fun fromJson(obj: JSONObject?): BlueprintV5MotionRig? {
            if (obj == null) return null
            val emitters = mutableListOf<BlueprintV5ParticleEmitterSpec>()
            obj.optJSONArray("emitters")?.let { arr ->
                for (i in 0 until arr.length()) {
                    BlueprintV5ParticleEmitterSpec.fromJson(arr.optJSONObject(i))?.let { emitters.add(it) }
                }
            }
            val shaders = mutableListOf<BlueprintV5ShaderStageSpec>()
            obj.optJSONArray("shaders")?.let { arr ->
                for (i in 0 until arr.length()) {
                    BlueprintV5ShaderStageSpec.fromJson(arr.optJSONObject(i))?.let { shaders.add(it) }
                }
            }
            val actors = mutableListOf<BlueprintV5ActorRigSpec>()
            obj.optJSONArray("actors")?.let { arr ->
                for (i in 0 until arr.length()) {
                    BlueprintV5ActorRigSpec.fromJson(arr.optJSONObject(i))?.let { actors.add(it) }
                }
            }
            return BlueprintV5MotionRig(
                smoothingAttack = obj.optDouble("smoothingAttack", 0.45).toFloat().coerceIn(0.05f, 1f),
                smoothingDecay = obj.optDouble("smoothingDecay", 0.14).toFloat().coerceIn(0.02f, 1f),
                beatThreshold = obj.optDouble("beatThreshold", 0.58).toFloat().coerceIn(0.1f, 0.95f),
                reduceMotionFallback = obj.optBoolean("reduceMotionFallback", true),
                emitters = emitters,
                shaders = shaders,
                actors = actors
            )
        }
    }
}

/**
 * Normalized 60fps modulation bus snapshot consumed by BLUEPRINT_V5 animated nodes.
 */
data class DeckSignalSnapshot(
    val rms: Float = 0f,
    val subBass: Float = 0f,
    val bass: Float = 0f,
    val mid: Float = 0f,
    val treble: Float = 0f,
    val beatImpulse: Float = 0f,
    val isPlaying: Boolean = false,
    val trackProgress: Float = 0f,
    val tapImpulse: Float = 0f,
    val ambientPhase: Float = 0f
) {
    fun valueOf(signalName: String): Float = when (signalName.uppercase()) {
        "RMS" -> rms
        "SUB_BASS" -> subBass
        "BASS" -> bass
        "MID" -> mid
        "TREBLE" -> treble
        "BEAT_IMPULSE" -> beatImpulse
        "IS_PLAYING" -> if (isPlaying) 1f else 0f
        "TRACK_PROGRESS" -> trackProgress
        "TAP_IMPULSE" -> tapImpulse
        "AMBIENT_PHASE" -> ambientPhase
        else -> 0f
    }

    companion object {
        private fun smooth(prev: Float, target: Float, attack: Float, decay: Float): Float {
            val alpha = if (target >= prev) attack else decay
            return (prev + (target - prev) * alpha).coerceIn(0f, 1f)
        }

        private fun bandAvg(fft: FloatArray, startRatio: Float, endRatio: Float): Float {
            if (fft.isEmpty()) return 0f
            val n = fft.size
            val start = (startRatio * n).toInt().coerceIn(0, n - 1)
            val end = max(start + 1, (endRatio * n).toInt().coerceIn(1, n))
            var sum = 0f
            for (i in start until end) {
                sum += fft[i].coerceIn(0f, 1f)
            }
            return (sum / (end - start)).coerceIn(0f, 1f)
        }

        fun stepFromAudio(
            previous: DeckSignalSnapshot,
            fft: FloatArray,
            isPlaying: Boolean,
            trackProgress: Float,
            tapTriggered: Boolean,
            ambientPhase: Float,
            rig: BlueprintV5MotionRig = BlueprintV5MotionRig()
        ): DeckSignalSnapshot {
            val rawSub = if (isPlaying) bandAvg(fft, 0f, 0.08f) else 0f
            val rawBass = if (isPlaying) bandAvg(fft, 0.08f, 0.25f) else 0f
            val rawMid = if (isPlaying) bandAvg(fft, 0.25f, 0.60f) else 0f
            val rawTreble = if (isPlaying) bandAvg(fft, 0.60f, 1.0f) else 0f
            val rawRms = if (isPlaying) bandAvg(fft, 0f, 1.0f) else 0f

            val sub = smooth(previous.subBass, rawSub, rig.smoothingAttack, rig.smoothingDecay)
            val bass = smooth(previous.bass, rawBass, rig.smoothingAttack, rig.smoothingDecay)
            val mid = smooth(previous.mid, rawMid, rig.smoothingAttack, rig.smoothingDecay)
            val treble = smooth(previous.treble, rawTreble, rig.smoothingAttack, rig.smoothingDecay)
            val rms = smooth(previous.rms, rawRms, rig.smoothingAttack, rig.smoothingDecay)

            val beatEnergy = max(rawSub, rawBass)
            val nextBeat = if (isPlaying && beatEnergy >= rig.beatThreshold && previous.beatImpulse < 0.45f) {
                1f
            } else {
                (previous.beatImpulse * (1f - rig.smoothingDecay)).coerceIn(0f, 1f)
            }
            val nextTap = if (tapTriggered) 1f else (previous.tapImpulse * 0.85f).coerceIn(0f, 1f)

            return DeckSignalSnapshot(
                rms = rms,
                subBass = sub,
                bass = bass,
                mid = mid,
                treble = treble,
                beatImpulse = nextBeat,
                isPlaying = isPlaying,
                trackProgress = trackProgress.coerceIn(0f, 1f),
                tapImpulse = nextTap,
                ambientPhase = (ambientPhase % 1f + 1f) % 1f
            )
        }
    }
}

object BlueprintV5MotionContract {
    const val MAX_EMITTERS = 3
    const val MAX_TOTAL_PARTICLES = 96
    const val MAX_SHADERS = 2
    const val MAX_ACTORS = 3
    const val MAX_KINETIC_BINDINGS = 24

    val VALID_SIGNALS = setOf(
        "RMS", "SUB_BASS", "BASS", "MID", "TREBLE",
        "BEAT_IMPULSE", "IS_PLAYING", "TRACK_PROGRESS", "TAP_IMPULSE", "AMBIENT_PHASE"
    )
    val VALID_CURVES = setOf(
        "LINEAR", "EASE_OUT", "SPRING_BOUNCY", "SPRING_TIGHT", "THRESHOLD_PULSE"
    )
    val VALID_PROPERTIES = setOf(
        "SCALE", "TRANSLATE_Y_DP", "TRANSLATE_X_DP", "ROTATE_DEG", "GLOW_ALPHA", "ELEVATION_DP"
    )
    val VALID_PARTICLE_PRESETS = setOf(
        "SPARKS", "BUBBLES", "PETALS", "FIREFLIES", "NOTES", "PLASMA_ARCS"
    )
    val VALID_SHADER_PRESETS = setOf(
        "WARP_PLASMA_GL", "LIQUID_AURORA_GL", "NEON_GRID_GL",
        "POND_RIPPLE_GL", "CRT_PHOSPHOR_GL", "STARFIELD_DRIFT_GL"
    )
    val VALID_ACTOR_MODES = setOf("LOOP", "PING_PONG", "BEAT_REACTIVE", "STATE_DRIVEN")
    val VALID_ACTOR_STATES = setOf("IDLE", "BEAT", "HAPPY", "BLINK", "PAUSED", "TAP")

    fun validate(rig: BlueprintV5MotionRig, bindings: List<BlueprintV5KineticBinding> = emptyList()): List<String> {
        val errors = mutableListOf<String>()

        if (rig.emitters.size > MAX_EMITTERS) {
            errors.add("Emitter count ${rig.emitters.size} exceeds max $MAX_EMITTERS")
        }
        val emitterIds = mutableSetOf<String>()
        var totalParticles = 0
        for (em in rig.emitters) {
            if (em.id.isBlank()) errors.add("Emitter missing id")
            else if (!emitterIds.add(em.id)) errors.add("Duplicate emitter id '${em.id}'")
            if (em.preset.uppercase() !in VALID_PARTICLE_PRESETS) {
                errors.add("Emitter '${em.id}' unknown preset '${em.preset}'")
            }
            if (em.maxParticles !in 1..64) {
                errors.add("Emitter '${em.id}' maxParticles ${em.maxParticles} out of 1..64")
            }
            totalParticles += max(0, em.maxParticles)
        }
        if (totalParticles > MAX_TOTAL_PARTICLES) {
            errors.add("Total particles $totalParticles exceeds max $MAX_TOTAL_PARTICLES")
        }

        if (rig.shaders.size > MAX_SHADERS) {
            errors.add("Shader stage count ${rig.shaders.size} exceeds max $MAX_SHADERS")
        }
        val shaderIds = mutableSetOf<String>()
        for (sh in rig.shaders) {
            if (sh.id.isBlank()) errors.add("Shader stage missing id")
            else if (!shaderIds.add(sh.id)) errors.add("Duplicate shader id '${sh.id}'")
            if (sh.preset.uppercase() !in VALID_SHADER_PRESETS) {
                errors.add("Shader '${sh.id}' unknown preset '${sh.preset}'")
            }
            if (sh.reactivitySignal.uppercase() !in VALID_SIGNALS) {
                errors.add("Shader '${sh.id}' unknown reactivitySignal '${sh.reactivitySignal}'")
            }
        }

        if (rig.actors.size > MAX_ACTORS) {
            errors.add("Actor rig count ${rig.actors.size} exceeds max $MAX_ACTORS")
        }
        val actorIds = mutableSetOf<String>()
        for (ac in rig.actors) {
            if (ac.id.isBlank()) errors.add("Actor rig missing id")
            else if (!actorIds.add(ac.id)) errors.add("Duplicate actor id '${ac.id}'")
            if (ac.assetKey.isBlank()) errors.add("Actor '${ac.id}' missing assetKey")
            if (ac.playMode.uppercase() !in VALID_ACTOR_MODES) {
                errors.add("Actor '${ac.id}' unknown playMode '${ac.playMode}'")
            }
            if (ac.defaultState.uppercase() !in VALID_ACTOR_STATES) {
                errors.add("Actor '${ac.id}' unknown defaultState '${ac.defaultState}'")
            }
        }

        if (bindings.size > MAX_KINETIC_BINDINGS) {
            errors.add("Kinetic binding count ${bindings.size} exceeds max $MAX_KINETIC_BINDINGS")
        }
        for (b in bindings) {
            if (b.property.uppercase() !in VALID_PROPERTIES) {
                errors.add("Unknown kinetic property '${b.property}'")
            }
            if (b.signal.uppercase() !in VALID_SIGNALS) {
                errors.add("Unknown kinetic signal '${b.signal}'")
            }
            if (b.curve.uppercase() !in VALID_CURVES) {
                errors.add("Unknown kinetic curve '${b.curve}'")
            }
        }
        return errors
    }
}

/**
 * Normalized 2D particle state (0f..1f viewport space) for BLUEPRINT_V5 emitters.
 */
data class V5Particle(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var life: Float,
    var size: Float,
    var phase: Float
)

/**
 * Pure-Kotlin deterministic particle field simulation for BLUEPRINT_V5 `PARTICLE_EMITTER` nodes.
 * Caps active count strictly at `spec.maxParticles.coerceIn(1, 64)` and drains cleanly when idle.
 */
class V5ParticleField(
    val spec: BlueprintV5ParticleEmitterSpec,
    initialSeed: Long = 0x5EED1234L
) {
    private val mutableParticles = mutableListOf<V5Particle>()
    val particles: List<V5Particle> get() = mutableParticles

    private var seed: Long = initialSeed xor spec.id.hashCode().toLong()
    private var spawnAccumulator: Float = 0f
    private var burstCooldown: Float = 0f

    private fun nextFloat(): Float {
        seed = (seed * 6364136223846793005L + 1442695040888963407L)
        val bits = ((seed ushr 40) and 0xFFFFFFL).toInt()
        return bits / 16777216f
    }

    private fun spawnOne(isBurst: Boolean) {
        val cap = spec.maxParticles.coerceIn(1, 64)
        if (mutableParticles.size >= cap) return
        val preset = spec.preset.uppercase()
        val x = if (isBurst) 0.5f + (nextFloat() - 0.5f) * 0.35f else nextFloat()
        val y = when {
            isBurst -> 0.5f + (nextFloat() - 0.5f) * 0.25f
            spec.gravity < 0f -> 0.85f + nextFloat() * 0.15f
            else -> nextFloat() * 0.25f
        }
        val speedMul = if (isBurst) 1.85f else 1.0f
        val vx = (nextFloat() - 0.5f) * (if (preset == "PETALS") 0.28f else 0.36f) * speedMul
        val vy = when {
            isBurst -> (nextFloat() - 0.65f) * 0.55f * speedMul
            spec.gravity < 0f -> -(0.12f + nextFloat() * 0.24f)
            else -> 0.08f + nextFloat() * 0.18f
        }
        mutableParticles.add(
            V5Particle(
                x = x.coerceIn(0f, 1f),
                y = y.coerceIn(0f, 1f),
                vx = vx,
                vy = vy,
                life = 0.75f + nextFloat() * 0.25f,
                size = 0.65f + nextFloat() * 0.85f,
                phase = nextFloat()
            )
        )
    }

    fun step(dtSec: Float, snapshot: DeckSignalSnapshot) {
        val dt = dtSec.coerceIn(0.001f, 0.1f)
        val cap = spec.maxParticles.coerceIn(1, 64)

        // Advance & prune existing particles
        var i = mutableParticles.size - 1
        while (i >= 0) {
            val p = mutableParticles[i]
            p.vy += spec.gravity * dt
            p.x += p.vx * dt
            p.y += p.vy * dt
            p.life -= dt * (if (snapshot.isPlaying) 0.68f else 1.25f)
            if (p.life <= 0f || p.x < -0.15f || p.x > 1.15f || p.y < -0.15f || p.y > 1.15f) {
                mutableParticles.removeAt(i)
            }
            i--
        }

        burstCooldown = max(0f, burstCooldown - dt)

        // Burst trigger on beat / tap / audio energy
        val burstVal = snapshot.valueOf(spec.burstSignal)
        if (burstVal >= 0.75f && burstCooldown <= 0f && spec.burstCount > 0) {
            val toSpawn = spec.burstCount.coerceIn(0, 24)
            repeat(toSpawn) { spawnOne(isBurst = true) }
            burstCooldown = 0.18f
        }

        // Ambient spawn only when playing or recently tapped
        if (snapshot.isPlaying || snapshot.tapImpulse > 0.05f) {
            spawnAccumulator += spec.spawnRate.coerceIn(0.1f, 30f) * dt
            while (spawnAccumulator >= 1f && mutableParticles.size < cap) {
                spawnAccumulator -= 1f
                spawnOne(isBurst = false)
            }
            if (spawnAccumulator > 4f) spawnAccumulator = 4f
        } else {
            spawnAccumulator = 0f
        }
    }
}

/**
 * Pure-Kotlin state machine resolver for BLUEPRINT_V5 `ACTOR_RIG` nodes,
 * aligned with `SpriteStateTag` (`PAUSED`, `TAP`, `BEAT`, `HAPPY`, `BLINK`, `IDLE`).
 */
fun resolveV5ActorState(
    spec: BlueprintV5ActorRigSpec,
    snapshot: DeckSignalSnapshot,
    blinkCycle: Float = 0f
): String {
    if (snapshot.tapImpulse >= 0.25f) return "TAP"
    if (!snapshot.isPlaying) return "PAUSED"
    val mode = spec.playMode.uppercase()
    if (mode == "BEAT_REACTIVE" || mode == "STATE_DRIVEN") {
        if (snapshot.beatImpulse >= 0.55f || snapshot.subBass >= 0.72f) return "BEAT"
        if (snapshot.rms >= 0.65f) return "HAPPY"
    }
    val normBlink = (blinkCycle % 1f + 1f) % 1f
    if (normBlink >= 0.94f) return "BLINK"
    return spec.defaultState.ifBlank { "IDLE" }.uppercase()
}

/**
 * Resolves the active lowercase asset key for an `ACTOR_RIG`, preferring a
 * state-specific sprite in `stateAssets` (e.g. `BEAT`, `TAP`, `BLINK`) before
 * falling back to `spec.assetKey`.
 */
fun resolveV5ActorAssetKey(spec: BlueprintV5ActorRigSpec, state: String): String {
    val stateKey = spec.stateAssets[state.trim().uppercase()]?.trim()?.lowercase()
    return if (!stateKey.isNullOrBlank()) stateKey else spec.assetKey.trim().lowercase()
}

/**
 * Pure-Kotlin frame index resolver for multi-frame sprite-sheet `ACTOR_RIG` assets.
 * Supports `LOOP`, `PING_PONG`, `BEAT_REACTIVE`, and `STATE_DRIVEN` play modes.
 */
fun resolveV5SpriteFrameIndex(
    spec: BlueprintV5ActorRigSpec,
    snapshot: DeckSignalSnapshot,
    ambientPhase: Float = snapshot.ambientPhase
): Int {
    val gridCap = (spec.spriteColumns.coerceAtLeast(1) * spec.spriteRows.coerceAtLeast(1)).coerceAtLeast(1)
    val total = spec.frameCount.coerceIn(1, gridCap)
    if (total <= 1 || !snapshot.isPlaying) return 0
    val safePhase = if (ambientPhase.isFinite()) ambientPhase else 0f
    return when (spec.playMode.uppercase()) {
        "PING_PONG" -> {
            val cycle = (total - 1) * 2
            val step = ((safePhase * spec.fps).toInt() % cycle + cycle) % cycle
            if (step < total) step else cycle - step
        }
        "BEAT_REACTIVE" -> {
            val energy = (snapshot.beatImpulse * 0.65f + snapshot.bass * 0.35f).coerceIn(0f, 1f)
            (energy * (total - 1)).toInt().coerceIn(0, total - 1)
        }
        else -> {
            val raw = (safePhase * spec.fps).toInt()
            ((raw % total) + total) % total
        }
    }
}
