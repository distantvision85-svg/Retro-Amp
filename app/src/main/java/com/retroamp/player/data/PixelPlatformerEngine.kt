package com.retroamp.player.data

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

enum class PixelFlowerState {
    HIDDEN,
    EMERGING,
    CHOMPING,
    RETRACTING,
    STARTLED
}

enum class PixelDancerState {
    IDLE,
    DANCING,
    FLOURISH,
    SCRUB_RUN
}

enum class PixelBeatSyncMode(val label: String, val multiplier: Float) {
    LOW("LOW", 0.55f),
    NORMAL("NORMAL", 1.0f),
    TURBO("TURBO", 1.55f)
}

data class PixelPlatformerSettings(
    val uiSfxEnabled: Boolean = true,
    val uiSfxVolume: Float = 0.72f,
    val beatSyncMode: PixelBeatSyncMode = PixelBeatSyncMode.NORMAL,
    val autoFlowerPops: Boolean = true,
    val reducedMotion: Boolean = false
)

data class PixelCoinBlock(
    val index: Int,
    val centerXFrac: Float, // 0.325, 0.50, 0.675 (evenly spaced in 0..1 stage)
    val topYFrac: Float = 0.24f,
    var bumpTimerSec: Float = 0f,
    var flashAlpha: Float = 0f
) {
    /** 140ms upward recoil (0 -> -10px -> 0, ease-out-back) in logical stage pixels. */
    fun offsetYPx(maxBumpPx: Float = 10f): Float {
        if (bumpTimerSec <= 0f) return 0f
        val duration = 0.14f
        val t = (1f - (bumpTimerSec / duration).coerceIn(0f, 1f))
        // Smooth parabolic bounce upward and back
        val curve = sin(t * PI.toFloat())
        return -maxBumpPx * curve
    }
}

data class PixelFlyingCoin(
    var active: Boolean = false,
    var x: Float = 0f,      // logical 0..180
    var y: Float = 0f,      // logical 0..160
    var vx: Float = 0f,
    var vy: Float = 0f,
    var ageSec: Float = 0f,
    var maxAgeSec: Float = 0.42f
) {
    fun frameIndex(): Int = ((ageSec * 18f).toInt() % 4 + 4) % 4
}

data class PixelStageParticle(
    var active: Boolean = false,
    var x: Float = 0f,
    var y: Float = 0f,
    var vx: Float = 0f,
    var vy: Float = 0f,
    var life: Float = 0f,
    var maxLife: Float = 0.5f,
    var kind: Int = 0,      // 0 = gold sparkle, 1 = white cloud puff, 2 = music note, 3 = grass dust
    var colorArgb: Long = 0xFFFFE07DL
)

data class PixelFlowerTube(
    val isRight: Boolean,
    val centerXFrac: Float, // 0.165f (left) or 0.835f (right)
    val lipYFrac: Float,    // 0.60f (left) or 0.56f (right) inside stage
    var state: PixelFlowerState = PixelFlowerState.HIDDEN,
    var stateTimerSec: Float = 0f,
    var extension: Float = 0f, // 0f = hidden inside pipe, 1f = fully emerged above lip
    var jawOpen: Float = 0.2f
)

data class PixelCloud(
    var x: Float,           // logical 0..180
    val y: Float,           // logical 0..160
    val width: Float,
    val speed: Float,
    var squishTimerSec: Float = 0f
)

enum class PixelStageEvent {
    COIN_CHIME,
    TUBE_POP,
    FLOWER_CHOMP,
    DANCER_JUMP,
    CLOUD_PUFF,
    GRASS_HOP
}

/**
 * Pure-Kotlin 60fps interactive stage simulation for the 16-Bit Platformer deck.
 * Logical stage resolution: 180 x 160 pixels.
 * Pre-allocates coin & particle pools (max 48 particles) for zero GC churn.
 */
class PixelPlatformerStageEngine {
    companion object {
        const val STAGE_W = 180f
        const val STAGE_H = 160f
        const val MAX_PARTICLES = 48
        const val MAX_COINS = 16
        const val COIN_GRAVITY = 720f
        const val COIN_INIT_VY = -210f
    }

    val coinBlocks = listOf(
        PixelCoinBlock(index = 0, centerXFrac = 0.325f, topYFrac = 0.25f),
        PixelCoinBlock(index = 1, centerXFrac = 0.500f, topYFrac = 0.25f),
        PixelCoinBlock(index = 2, centerXFrac = 0.675f, topYFrac = 0.25f)
    )

    val leftTube = PixelFlowerTube(isRight = false, centerXFrac = 0.165f, lipYFrac = 0.62f)
    val rightTube = PixelFlowerTube(isRight = true, centerXFrac = 0.835f, lipYFrac = 0.58f)

    val clouds = listOf(
        PixelCloud(x = 34f, y = 22f, width = 34f, speed = 3.5f),
        PixelCloud(x = 138f, y = 18f, width = 38f, speed = 2.6f)
    )

    val coins = Array(MAX_COINS) { PixelFlyingCoin() }
    val particles = Array(MAX_PARTICLES) { PixelStageParticle() }

    // Hybrid Beat Clock
    var bpm: Float = 128f
        private set
    var isTapTempoActive: Boolean = false
        private set
    private val tapTimestampsMs = ArrayDeque<Long>()

    var beatPhase: Float = 0f
        private set
    var totalBeats: Int = 0
        private set
    var barIndex: Int = 0
        private set
    var isDownbeat: Boolean = false
        private set
    var downbeatPulse: Float = 0f
        private set
    var bassEnergy: Float = 0f
        private set

    // Center Dancing Mascot
    var dancerState: PixelDancerState = PixelDancerState.IDLE
        private set
    var dancerX: Float = STAGE_W * 0.5f
        private set
    var dancerTargetX: Float = STAGE_W * 0.5f
        private set
    var dancerJumpY: Float = 0f
        private set
    var dancerSpinDeg: Float = 0f
        private set
    var flourishTimerSec: Float = 0f
        private set
    var scrubRunTimerSec: Float = 0f
        private set
    var scrubDirection: Float = 1f
        private set
    var animTimeSec: Float = 0f
        private set

    private var lastAutoFlowerBar: Int = -1
    private var nextAutoFlowerRight: Boolean = false
    private var lastNoteBeat: Int = -1
    private var particleCursor: Int = 0
    private var coinCursor: Int = 0
    private var rngSeed: Int = 1337

    private fun nextRand(): Float {
        rngSeed = (rngSeed * 1103515245 + 12345) and 0x7fffffff
        return (rngSeed % 10000) / 10000f
    }

    fun registerTapTempo(nowMs: Long): Float {
        if (tapTimestampsMs.isNotEmpty() && nowMs - tapTimestampsMs.last() > 2200L) {
            tapTimestampsMs.clear()
        }
        tapTimestampsMs.addLast(nowMs)
        while (tapTimestampsMs.size > 5) tapTimestampsMs.removeFirst()
        if (tapTimestampsMs.size >= 2) {
            var sum = 0L
            for (i in 1 until tapTimestampsMs.size) {
                sum += (tapTimestampsMs[i] - tapTimestampsMs[i - 1])
            }
            val avgMs = sum.toFloat() / (tapTimestampsMs.size - 1)
            if (avgMs > 250f && avgMs < 1500f) {
                bpm = (60000f / avgMs).coerceIn(60f, 200f)
                isTapTempoActive = true
            }
        } else {
            // Single tap toggles back to auto 128 BPM if already in tap tempo
            if (isTapTempoActive) {
                isTapTempoActive = false
                bpm = 128f
            }
        }
        return bpm
    }

    fun notifyScrubbing(deltaFraction: Float) {
        scrubRunTimerSec = 0.25f
        if (abs(deltaFraction) > 0.0005f) {
            scrubDirection = if (deltaFraction >= 0f) 1f else -1f
        }
        dancerState = PixelDancerState.SCRUB_RUN
    }

    fun tapCoinBlock(index: Int): PixelStageEvent {
        val block = coinBlocks.getOrElse(index) { coinBlocks[0] }
        block.bumpTimerSec = 0.14f
        block.flashAlpha = 1f

        val cx = block.centerXFrac * STAGE_W
        val topY = block.topYFrac * STAGE_H - 4f
        val coin = coins[coinCursor % MAX_COINS]
        coinCursor++
        coin.active = true
        coin.x = cx
        coin.y = topY
        coin.vx = (nextRand() - 0.5f) * 26f
        coin.vy = COIN_INIT_VY
        coin.ageSec = 0f
        coin.maxAgeSec = 0.42f

        spawnSparkleBurst(cx, topY - 4f, count = 4, kind = 0, colorArgb = 0xFFFFE07DL)
        return PixelStageEvent.COIN_CHIME
    }

    fun tapTube(isRight: Boolean): PixelStageEvent {
        val tube = if (isRight) rightTube else leftTube
        return when (tube.state) {
            PixelFlowerState.HIDDEN, PixelFlowerState.RETRACTING -> {
                tube.state = PixelFlowerState.EMERGING
                tube.stateTimerSec = 0f
                PixelStageEvent.TUBE_POP
            }
            PixelFlowerState.EMERGING, PixelFlowerState.CHOMPING -> {
                tube.state = PixelFlowerState.STARTLED
                tube.stateTimerSec = 0f
                spawnSparkleBurst(tube.centerXFrac * STAGE_W, tube.lipYFrac * STAGE_H - 18f, 4, 0, 0xFFFF6BB5L)
                PixelStageEvent.FLOWER_CHOMP
            }
            PixelFlowerState.STARTLED -> PixelStageEvent.FLOWER_CHOMP
        }
    }

    fun tapDancer(): PixelStageEvent {
        dancerState = PixelDancerState.FLOURISH
        flourishTimerSec = 0.45f
        spawnMusicNoteBurst(dancerX, STAGE_H * 0.62f, count = 5)
        return PixelStageEvent.DANCER_JUMP
    }

    fun tapCloud(cloudIndex: Int): PixelStageEvent {
        val c = clouds.getOrElse(cloudIndex) { clouds[0] }
        c.squishTimerSec = 0.28f
        spawnSparkleBurst(c.x, c.y, count = 3, kind = 1, colorArgb = 0xFFFFFFFFL)
        return PixelStageEvent.CLOUD_PUFF
    }

    fun tapGrass(normX: Float): PixelStageEvent {
        val targetX = (normX.coerceIn(0.28f, 0.72f)) * STAGE_W
        dancerTargetX = targetX
        if (flourishTimerSec <= 0f) {
            flourishTimerSec = 0.24f
            dancerState = PixelDancerState.FLOURISH
        }
        spawnSparkleBurst(normX.coerceIn(0.05f, 0.95f) * STAGE_W, STAGE_H * 0.80f, count = 4, kind = 3, colorArgb = 0xFF9BE564L)
        return PixelStageEvent.GRASS_HOP
    }

    /**
     * Normalized (0..1, 0..1) stage touch dispatcher matching the exact concept-art hit zones.
     */
    fun handleStageTap(normX: Float, normY: Float): PixelStageEvent? {
        // 1. Coin blocks (y: 0.16..0.38)
        if (normY in 0.15f..0.40f) {
            for (b in coinBlocks) {
                if (abs(normX - b.centerXFrac) <= 0.085f) {
                    return tapCoinBlock(b.index)
                }
            }
        }
        // 2. Left & Right Tubes + Flowers
        if (normX <= 0.27f && normY in 0.34f..0.82f) {
            return tapTube(isRight = false)
        }
        if (normX >= 0.73f && normY in 0.30f..0.82f) {
            return tapTube(isRight = true)
        }
        // 3. Center Dancing Mascot
        if (normX in 0.34f..0.66f && normY in 0.42f..0.80f) {
            return tapDancer()
        }
        // 4. Drifting Clouds
        if (normY <= 0.30f) {
            val tapX = normX * STAGE_W
            clouds.forEachIndexed { idx, cloud ->
                if (abs(tapX - cloud.x) <= cloud.width * 0.75f) {
                    return tapCloud(idx)
                }
            }
        }
        // 5. Checkered Grass & Soil
        if (normY >= 0.76f) {
            return tapGrass(normX)
        }
        return null
    }

    private fun spawnSparkleBurst(x: Float, y: Float, count: Int, kind: Int, colorArgb: Long) {
        for (i in 0 until count) {
            val p = particles[particleCursor % MAX_PARTICLES]
            particleCursor++
            val ang = (i.toFloat() / max(1, count)) * (2f * PI.toFloat()) + nextRand() * 0.6f
            val spd = 22f + nextRand() * 34f
            p.active = true
            p.x = x
            p.y = y
            p.vx = cos(ang) * spd
            p.vy = sin(ang) * spd - 14f
            p.life = 0.42f + nextRand() * 0.18f
            p.maxLife = p.life
            p.kind = kind
            p.colorArgb = colorArgb
        }
    }

    private fun spawnMusicNoteBurst(x: Float, y: Float, count: Int) {
        val noteColors = longArrayOf(0xFFFF6BB5L, 0xFF38BDF8L, 0xFFFFE07DL, 0xFF47B84FL, 0xFFA855F7L)
        for (i in 0 until count) {
            val p = particles[particleCursor % MAX_PARTICLES]
            particleCursor++
            p.active = true
            p.x = x + (nextRand() - 0.5f) * 28f
            p.y = y - nextRand() * 10f
            p.vx = (nextRand() - 0.5f) * 18f
            p.vy = -(24f + nextRand() * 20f)
            p.life = 0.75f + nextRand() * 0.25f
            p.maxLife = p.life
            p.kind = 2
            p.colorArgb = noteColors[i % noteColors.size]
        }
    }

    fun step(
        dtSec: Float,
        isPlaying: Boolean,
        liveBassEnergy: Float,
        settings: PixelPlatformerSettings
    ) {
        val dt = dtSec.coerceIn(0.001f, 0.08f)
        animTimeSec += dt
        val motionScale = if (settings.reducedMotion) 0.35f else settings.beatSyncMode.multiplier
        bassEnergy = (bassEnergy * 0.55f + liveBassEnergy.coerceIn(0f, 1f) * 0.45f).coerceIn(0f, 1f)

        // Advance Hybrid Beat Clock
        isDownbeat = false
        if (isPlaying) {
            val beatsPerSec = (bpm / 60f) * (if (settings.reducedMotion) 0.8f else 1f)
            val prevPhase = beatPhase
            beatPhase += dt * beatsPerSec
            if (beatPhase >= 1f) {
                beatPhase -= 1f
                totalBeats++
                barIndex = totalBeats / 4
                if (totalBeats % 4 == 0) {
                    isDownbeat = true
                    downbeatPulse = 1f
                }
                // Spawn rising pixel music notes every 2 beats
                if (!settings.reducedMotion && totalBeats % 2 == 0 && totalBeats != lastNoteBeat) {
                    lastNoteBeat = totalBeats
                    spawnMusicNoteBurst(dancerX, STAGE_H * 0.56f, count = 2)
                }
                // Auto-schedule alternating Left/Right flower pops every 4 bars
                if (settings.autoFlowerPops && barIndex > 0 && barIndex % 4 == 0 && barIndex != lastAutoFlowerBar) {
                    lastAutoFlowerBar = barIndex
                    val tube = if (nextAutoFlowerRight) rightTube else leftTube
                    nextAutoFlowerRight = !nextAutoFlowerRight
                    if (tube.state == PixelFlowerState.HIDDEN) {
                        tube.state = PixelFlowerState.EMERGING
                        tube.stateTimerSec = 0f
                    }
                }
            } else if (prevPhase > beatPhase) {
                isDownbeat = true
            }
        } else {
            beatPhase = (beatPhase + dt * 0.35f) % 1f
        }
        downbeatPulse = max(0f, downbeatPulse - dt * 4.5f)

        // Drift clouds
        for (c in clouds) {
            if (!settings.reducedMotion) {
                c.x += c.speed * dt * (if (isPlaying) 1f else 0.4f)
                if (c.x > STAGE_W + c.width) c.x = -c.width
            }
            if (c.squishTimerSec > 0f) c.squishTimerSec = max(0f, c.squishTimerSec - dt)
        }

        // Update coin blocks
        for (b in coinBlocks) {
            if (b.bumpTimerSec > 0f) b.bumpTimerSec = max(0f, b.bumpTimerSec - dt)
            if (b.flashAlpha > 0f) b.flashAlpha = max(0f, b.flashAlpha - dt * 5.5f)
        }

        // Update flying coins
        for (coin in coins) {
            if (!coin.active) continue
            coin.ageSec += dt
            coin.x += coin.vx * dt
            coin.vy += COIN_GRAVITY * dt
            coin.y += coin.vy * dt
            if (coin.ageSec >= coin.maxAgeSec) {
                coin.active = false
                spawnSparkleBurst(coin.x, coin.y, count = 4, kind = 0, colorArgb = 0xFFFFE07DL)
            }
        }

        // Update both Flower Tube state machines
        val beatDurationSec = 60f / bpm.coerceIn(60f, 200f)
        stepFlowerTube(leftTube, dt, beatDurationSec)
        stepFlowerTube(rightTube, dt, beatDurationSec)

        // Update Center Dancing Mascot
        dancerX += (dancerTargetX - dancerX) * min(1f, dt * 6f)
        if (flourishTimerSec > 0f) {
            flourishTimerSec = max(0f, flourishTimerSec - dt)
            val norm = 1f - (flourishTimerSec / 0.45f).coerceIn(0f, 1f)
            dancerJumpY = -20f * sin(norm * PI.toFloat())
            dancerSpinDeg = if (settings.reducedMotion) 0f else norm * 360f
            dancerState = PixelDancerState.FLOURISH
        } else if (scrubRunTimerSec > 0f) {
            scrubRunTimerSec = max(0f, scrubRunTimerSec - dt)
            dancerJumpY = -abs(sin(animTimeSec * 18f)) * 4f
            dancerSpinDeg = 0f
            dancerState = PixelDancerState.SCRUB_RUN
        } else {
            dancerSpinDeg = 0f
            if (isPlaying) {
                dancerState = PixelDancerState.DANCING
                dancerJumpY = -abs(sin(beatPhase * PI.toFloat())) * (4.5f + bassEnergy * 5.5f) * motionScale
            } else {
                dancerState = PixelDancerState.IDLE
                dancerJumpY = 0f
            }
        }

        // Update pooled particles
        for (p in particles) {
            if (!p.active) continue
            p.life -= dt
            if (p.life <= 0f) {
                p.active = false
                continue
            }
            p.x += p.vx * dt
            p.y += p.vy * dt
            if (p.kind == 0 || p.kind == 3) {
                p.vy += 120f * dt
            }
        }
    }

    private fun stepFlowerTube(tube: PixelFlowerTube, dt: Float, beatDurationSec: Float) {
        tube.stateTimerSec += dt
        when (tube.state) {
            PixelFlowerState.HIDDEN -> {
                tube.extension = 0f
                tube.jawOpen = 0.1f
            }
            PixelFlowerState.EMERGING -> {
                val dur = 0.32f
                tube.extension = (tube.stateTimerSec / dur).coerceIn(0f, 1f)
                tube.jawOpen = 0.35f + 0.35f * tube.extension
                if (tube.stateTimerSec >= dur) {
                    tube.state = PixelFlowerState.CHOMPING
                    tube.stateTimerSec = 0f
                }
            }
            PixelFlowerState.CHOMPING -> {
                tube.extension = 1f
                // Open/snap jaws locked to half-beats for 4 beats
                tube.jawOpen = 0.15f + 0.85f * abs(sin(beatPhase * 2f * PI.toFloat()))
                if (tube.stateTimerSec >= beatDurationSec * 4f) {
                    tube.state = PixelFlowerState.RETRACTING
                    tube.stateTimerSec = 0f
                }
            }
            PixelFlowerState.STARTLED -> {
                // 200ms double-chomp then retract immediately
                tube.extension = 1f - (tube.stateTimerSec / 0.20f).coerceIn(0f, 0.25f)
                tube.jawOpen = 0.1f + 0.9f * abs(sin(tube.stateTimerSec * 28f))
                if (tube.stateTimerSec >= 0.20f) {
                    tube.state = PixelFlowerState.RETRACTING
                    tube.stateTimerSec = 0f
                }
            }
            PixelFlowerState.RETRACTING -> {
                val dur = 0.32f
                tube.extension = (1f - (tube.stateTimerSec / dur)).coerceIn(0f, 1f)
                tube.jawOpen = 0.15f
                if (tube.stateTimerSec >= dur) {
                    tube.state = PixelFlowerState.HIDDEN
                    tube.stateTimerSec = 0f
                    tube.extension = 0f
                }
            }
        }
    }

    fun activeParticleCount(): Int = particles.count { it.active }
    fun activeCoinCount(): Int = coins.count { it.active }
}

enum class PixelLibraryFilter(val label: String) {
    ALL("ALL"),
    FAVORITES("FAVORITES"),
    LOCAL("LOCAL")
}

enum class PixelVisMode(val label: String) {
    BARS("BARS"),
    WAVE("WAVE"),
    TUBES("TUBES");

    fun next(): PixelVisMode = when (this) {
        BARS -> WAVE
        WAVE -> TUBES
        TUBES -> BARS
    }
}

enum class PixelEqPreset(val label: String, val bands: List<Float>) {
    FLAT("FLAT", listOf(0.0f, 0.0f, 0.0f, 0.0f, 0.0f)),
    BASS("BASS", listOf(0.75f, 0.45f, 0.0f, -0.10f, 0.15f)),
    CHIP("CHIP", listOf(0.35f, -0.25f, 0.20f, 0.65f, 0.45f)),
    VOCAL("VOCAL", listOf(-0.20f, 0.10f, 0.55f, 0.45f, -0.10f))
}

object PixelPlatformerPanelLogic {
    fun filterTracks(
        indexedTracks: List<Pair<Int, Track>>,
        filter: PixelLibraryFilter
    ): List<Pair<Int, Track>> = when (filter) {
        PixelLibraryFilter.ALL -> indexedTracks
        PixelLibraryFilter.FAVORITES -> indexedTracks.filter { it.second.isFavorite }
        PixelLibraryFilter.LOCAL -> indexedTracks.filter { !it.second.isStream }
    }

    fun detectMatchingEqPreset(levels: List<Float>, tolerance: Float = 0.08f): PixelEqPreset? {
        if (levels.size < 5) return null
        return PixelEqPreset.entries.firstOrNull { preset ->
            preset.bands.indices.all { i ->
                abs(levels[i] - preset.bands[i]) <= tolerance
            }
        }
    }

    fun cycleStyleId(currentId: Int, availableIds: List<Int>, delta: Int): Int {
        if (availableIds.isEmpty()) return currentId
        val idx = availableIds.indexOf(currentId).let { if (it < 0) 0 else it }
        val nextIdx = ((idx + delta) % availableIds.size + availableIds.size) % availableIds.size
        return availableIds[nextIdx]
    }

    fun seekRelativeMs(positionMs: Long, durationMs: Long, deltaMs: Long): Long {
        val safeMax = durationMs.coerceAtLeast(0L)
        return (positionMs + deltaMs).coerceIn(0L, safeMax)
    }

    fun shouldAutoHideHud(isPlaying: Boolean, idleSeconds: Float, timeoutSeconds: Float = 3.5f): Boolean =
        isPlaying && idleSeconds >= timeoutSeconds
}
