package com.retroamp.player.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import com.retroamp.player.data.BlueprintV5KineticBinding
import com.retroamp.player.data.BlueprintV5MotionRig
import com.retroamp.player.data.BlueprintV5ActorRigSpec
import com.retroamp.player.data.BlueprintV5ParticleEmitterSpec
import com.retroamp.player.data.BlueprintV5ShaderStageSpec
import com.retroamp.player.data.DeckSignalSnapshot
import com.retroamp.player.data.resolveV5ActorAssetKey
import com.retroamp.player.data.resolveV5ActorState
import com.retroamp.player.data.resolveV5SpriteFrameIndex
import com.retroamp.player.data.V5Particle
import com.retroamp.player.data.V5ParticleField
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

internal fun parseV5HexColor(hex: String, fallback: Color): Color {
    val clean = hex.trim().removePrefix("#")
    val parsed = when (clean.length) {
        6 -> clean.toLongOrNull(16)?.let { 0xFF000000L or it }
        8 -> clean.toLongOrNull(16)
        else -> null
    }
    return if (parsed != null) Color(parsed) else fallback
}

/**
 * Maintains a 60fps normalized [DeckSignalSnapshot] while audio is playing or
 * impulses are decaying, and suspends cleanly at low cadence when idle.
 */
@Composable
fun rememberV5SignalSnapshot(
    liveBands: List<Float>,
    isPlaying: Boolean,
    progress: Float,
    animPhase: Float,
    tapCounter: Int,
    motionRig: BlueprintV5MotionRig?
): DeckSignalSnapshot {
    var snapshot by remember { mutableStateOf(DeckSignalSnapshot()) }
    var lastConsumedTap by remember { mutableIntStateOf(tapCounter) }

    val latestBands by rememberUpdatedState(liveBands)
    val latestPlaying by rememberUpdatedState(isPlaying)
    val latestProgress by rememberUpdatedState(progress)
    val latestPhase by rememberUpdatedState(animPhase)
    val latestTap by rememberUpdatedState(tapCounter)
    val latestRig by rememberUpdatedState(motionRig ?: BlueprintV5MotionRig())

    LaunchedEffect(Unit) {
        while (true) {
            val tapTriggered = latestTap != lastConsumedTap
            if (tapTriggered) {
                lastConsumedTap = latestTap
            }
            val active = latestPlaying ||
                tapTriggered ||
                snapshot.tapImpulse > 0.02f ||
                snapshot.beatImpulse > 0.02f ||
                snapshot.rms > 0.02f

            if (active) {
                withFrameNanos {
                    val bands = latestBands
                    val fft = FloatArray(bands.size) { i -> bands[i] }
                    snapshot = DeckSignalSnapshot.stepFromAudio(
                        previous = snapshot,
                        fft = fft,
                        isPlaying = latestPlaying,
                        trackProgress = latestProgress,
                        tapTriggered = tapTriggered,
                        ambientPhase = latestPhase,
                        rig = latestRig
                    )
                }
            } else {
                if (snapshot.rms != 0f || snapshot.beatImpulse != 0f || snapshot.tapImpulse != 0f || snapshot.isPlaying) {
                    snapshot = DeckSignalSnapshot(
                        isPlaying = false,
                        trackProgress = latestProgress.coerceIn(0f, 1f),
                        ambientPhase = (latestPhase % 1f + 1f) % 1f
                    )
                }
                delay(120L)
            }
        }
    }
    return snapshot
}

/**
 * Applies BLUEPRINT_V5 declarative [BlueprintV5KineticBinding] entries via GPU-accelerated
 * [graphicsLayer] transforms with Compose spring/tween smoothing.
 */
@Composable
fun Modifier.applyV5KineticBindings(
    bindings: List<BlueprintV5KineticBinding>,
    snapshot: DeckSignalSnapshot
): Modifier {
    if (bindings.isEmpty()) return this

    val density = LocalDensity.current.density
    var scale = 1f
    var txDp = 0f
    var tyDp = 0f
    var rotDeg = 0f
    var alphaVal = 1f
    var elevDp = 0f

    bindings.forEachIndexed { idx, binding ->
        val target = binding.evaluate(snapshot)
        val animated by animateFloatAsState(
            targetValue = target,
            animationSpec = when (binding.curve.uppercase()) {
                "SPRING_BOUNCY" -> spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
                "SPRING_TIGHT" -> spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMedium
                )
                else -> tween(durationMillis = 75)
            },
            label = "v5_kinetic_${idx}_${binding.property}"
        )
        when (binding.property.uppercase()) {
            "SCALE" -> scale *= animated.coerceIn(0.4f, 1.8f)
            "TRANSLATE_X_DP" -> txDp += animated.coerceIn(-96f, 96f)
            "TRANSLATE_Y_DP" -> tyDp += animated.coerceIn(-96f, 96f)
            "ROTATE_DEG" -> rotDeg += animated.coerceIn(-45f, 45f)
            "GLOW_ALPHA" -> alphaVal = (alphaVal * animated.coerceIn(0.15f, 1f)).coerceIn(0.15f, 1f)
            "ELEVATION_DP" -> elevDp = (elevDp + animated.coerceIn(0f, 24f)).coerceIn(0f, 24f)
        }
    }

    return this.graphicsLayer {
        scaleX = scale
        scaleY = scale
        translationX = txDp * density
        translationY = tyDp * density
        rotationZ = rotDeg
        alpha = alphaVal
        if (elevDp > 0f) {
            shadowElevation = elevDp * density
        }
    }
}

/**
 * Live 60fps Compose Canvas renderer for BLUEPRINT_V5 `PARTICLE_EMITTER` leaf nodes.
 * Supports all 6 presets (`SPARKS`, `BUBBLES`, `PETALS`, `FIREFLIES`, `NOTES`, `PLASMA_ARCS`)
 * and pauses frame ticks automatically when idle and drained.
 */
@Composable
fun V5ParticleEmitterLeaf(
    spec: BlueprintV5ParticleEmitterSpec,
    snapshot: DeckSignalSnapshot,
    fallbackColor: Color,
    modifier: Modifier = Modifier
) {
    val field = remember(spec.id, spec.preset, spec.maxParticles) { V5ParticleField(spec) }
    var frameTick by remember { mutableLongStateOf(0L) }
    val latestSnapshot by rememberUpdatedState(snapshot)
    val baseColor = remember(spec.colorHex, fallbackColor) {
        parseV5HexColor(spec.colorHex, fallbackColor)
    }

    LaunchedEffect(field) {
        var lastNanos = 0L
        while (true) {
            val snap = latestSnapshot
            val needsTick = snap.isPlaying ||
                snap.tapImpulse > 0.04f ||
                snap.beatImpulse > 0.04f ||
                field.particles.isNotEmpty()
            if (needsTick) {
                withFrameNanos { now ->
                    val dtSec = if (lastNanos == 0L) 1f / 60f else ((now - lastNanos) / 1_000_000_000f).coerceIn(0.004f, 0.05f)
                    lastNanos = now
                    field.step(dtSec, snap)
                    frameTick = now
                }
            } else {
                lastNanos = 0L
                delay(120L)
            }
        }
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        // Read frameTick so Compose invalidates the Canvas on stepped frames
        if (frameTick < 0L) return@Canvas
        val w = size.width
        val h = size.height
        if (w <= 1f || h <= 1f) return@Canvas
        val energyBoost = 0.85f + snapshot.rms * 0.45f
        val preset = spec.preset.uppercase()

        for (p in field.particles) {
            drawV5Particle(p, preset, baseColor, w, h, energyBoost)
        }
    }
}

private fun DrawScope.drawV5Particle(
    p: V5Particle,
    preset: String,
    baseColor: Color,
    w: Float,
    h: Float,
    energyBoost: Float
) {
    val px = p.x * w
    val py = p.y * h
    val alpha = (p.life.coerceIn(0f, 1f) * 0.9f).coerceIn(0f, 1f)
    val radius = (p.size * 5.5f * energyBoost).coerceIn(1.5f, 14f)

    when (preset) {
        "BUBBLES" -> {
            drawCircle(
                color = baseColor.copy(alpha = alpha * 0.25f),
                radius = radius,
                center = Offset(px, py)
            )
            drawCircle(
                color = baseColor.copy(alpha = alpha * 0.85f),
                radius = radius,
                center = Offset(px, py),
                style = Stroke(width = 1.4f)
            )
            drawCircle(
                color = Color.White.copy(alpha = alpha * 0.7f),
                radius = (radius * 0.26f).coerceAtLeast(1f),
                center = Offset(px - radius * 0.32f, py - radius * 0.32f)
            )
        }
        "PETALS" -> {
            val deg = (p.phase * 180f + p.life * 90f) % 360f
            rotate(degrees = deg, pivot = Offset(px, py)) {
                drawOval(
                    color = baseColor.copy(alpha = alpha * 0.8f),
                    topLeft = Offset(px - radius, py - radius * 0.55f),
                    size = Size(radius * 2f, radius * 1.1f)
                )
            }
        }
        "FIREFLIES" -> {
            val pulse = 0.65f + 0.35f * sin(p.phase * 2f * PI.toFloat() + p.life * 8f)
            val haloR = radius * 2.4f * pulse
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        baseColor.copy(alpha = alpha * 0.85f),
                        baseColor.copy(alpha = alpha * 0.2f),
                        Color.Transparent
                    ),
                    center = Offset(px, py),
                    radius = haloR.coerceAtLeast(2f)
                ),
                radius = haloR,
                center = Offset(px, py)
            )
            drawCircle(
                color = Color.White.copy(alpha = alpha * 0.9f),
                radius = (radius * 0.45f).coerceAtLeast(1.2f),
                center = Offset(px, py)
            )
        }
        "NOTES" -> {
            val noteR = (radius * 0.65f).coerceIn(2.5f, 7f)
            drawOval(
                color = baseColor.copy(alpha = alpha),
                topLeft = Offset(px - noteR, py - noteR * 0.7f),
                size = Size(noteR * 2f, noteR * 1.4f)
            )
            val stemX = px + noteR * 0.85f
            val stemTop = py - noteR * 2.8f
            drawLine(
                color = baseColor.copy(alpha = alpha),
                start = Offset(stemX, py),
                end = Offset(stemX, stemTop),
                strokeWidth = 1.8f,
                cap = StrokeCap.Round
            )
            drawLine(
                color = baseColor.copy(alpha = alpha),
                start = Offset(stemX, stemTop),
                end = Offset(stemX + noteR * 1.1f, stemTop + noteR * 0.8f),
                strokeWidth = 1.8f,
                cap = StrokeCap.Round
            )
        }
        "PLASMA_ARCS" -> {
            val tailX = px - p.vx * w * 0.045f
            val tailY = py - p.vy * h * 0.045f
            val midX = (px + tailX) * 0.5f + sin(p.phase * 12f) * radius
            val midY = (py + tailY) * 0.5f - sin(p.phase * 9f) * radius
            val path = Path().apply {
                moveTo(tailX, tailY)
                lineTo(midX, midY)
                lineTo(px, py)
            }
            drawPath(
                path = path,
                color = baseColor.copy(alpha = alpha * 0.95f),
                style = Stroke(width = 2.2f, cap = StrokeCap.Round)
            )
            drawCircle(
                color = Color.White.copy(alpha = alpha * 0.85f),
                radius = (radius * 0.35f).coerceAtLeast(1.2f),
                center = Offset(px, py)
            )
        }
        else -> {
            // SPARKS
            val tailX = px - p.vx * w * 0.04f
            val tailY = py - p.vy * h * 0.04f
            drawLine(
                color = baseColor.copy(alpha = alpha),
                start = Offset(tailX, tailY),
                end = Offset(px, py),
                strokeWidth = (radius * 0.45f).coerceIn(1.2f, 3.5f),
                cap = StrokeCap.Round
            )
            drawCircle(
                color = Color.White.copy(alpha = alpha * 0.85f),
                radius = (radius * 0.32f).coerceAtLeast(1f),
                center = Offset(px, py)
            )
        }
    }
}

/**
 * Procedural audio-reactive backdrop renderer for BLUEPRINT_V5 `SHADER_STAGE` leaf nodes.
 * Supports all 6 presets (`WARP_PLASMA_GL`, `LIQUID_AURORA_GL`, `NEON_GRID_GL`,
 * `POND_RIPPLE_GL`, `CRT_PHOSPHOR_GL`, `STARFIELD_DRIFT_GL`) cleanly across API 26–36.
 */
@Composable
fun V5ShaderStageLeaf(
    spec: BlueprintV5ShaderStageSpec,
    snapshot: DeckSignalSnapshot,
    screenBg: Color,
    primary: Color,
    secondary: Color,
    modifier: Modifier = Modifier
) {
    val signalEnergy = snapshot.valueOf(spec.reactivitySignal).coerceIn(0f, 1f)
    val phase = snapshot.ambientPhase * spec.speed.coerceIn(0.05f, 4f) * 2f * PI.toFloat()
    val alpha = spec.opacity.coerceIn(0.05f, 1f)
    val turb = spec.turbulence.coerceIn(0f, 2f)

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        if (w <= 1f || h <= 1f) return@Canvas

        drawRect(color = screenBg.copy(alpha = alpha))

        when (spec.preset.uppercase()) {
            "LIQUID_AURORA_GL" -> {
                for (band in 0 until 4) {
                    val yBase = h * (0.22f + band * 0.19f)
                    val amp = h * (0.06f + signalEnergy * 0.10f * turb)
                    val path = Path().apply {
                        moveTo(0f, h)
                        for (s in 0..18) {
                            val fx = s / 18f
                            val y = yBase + sin(fx * 5f + phase + band * 1.1f) * amp
                            lineTo(fx * w, y)
                        }
                        lineTo(w, h)
                        close()
                    }
                    val col = if (band % 2 == 0) primary else secondary
                    drawPath(path = path, color = col.copy(alpha = alpha * (0.14f + signalEnergy * 0.12f)))
                }
            }
            "NEON_GRID_GL" -> {
                val horizonY = h * 0.42f
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(secondary.copy(alpha = alpha * 0.28f), screenBg.copy(alpha = alpha)),
                        startY = 0f,
                        endY = horizonY
                    ),
                    size = Size(w, horizonY)
                )
                val gridLines = 8
                for (i in 1..gridLines) {
                    val t = ((i / gridLines.toFloat()) + (snapshot.ambientPhase * spec.speed) % 1f) % 1f
                    val y = horizonY + (h - horizonY) * (t * t)
                    drawLine(
                        color = primary.copy(alpha = alpha * (0.22f + signalEnergy * 0.45f) * t),
                        start = Offset(0f, y),
                        end = Offset(w, y),
                        strokeWidth = 1.4f
                    )
                }
                for (c in -4..4) {
                    val topX = w * 0.5f + c * (w * 0.06f)
                    val botX = w * 0.5f + c * (w * 0.24f)
                    drawLine(
                        color = secondary.copy(alpha = alpha * 0.35f),
                        start = Offset(topX, horizonY),
                        end = Offset(botX, h),
                        strokeWidth = 1.2f
                    )
                }
            }
            "POND_RIPPLE_GL" -> {
                val cx = w * 0.5f
                val cy = h * 0.52f
                val maxR = kotlin.math.max(w, h) * 0.62f
                for (ring in 0 until 5) {
                    val t = ((ring / 5f) + (snapshot.ambientPhase * spec.speed * 0.6f)) % 1f
                    val r = (t * maxR) * (0.85f + signalEnergy * 0.25f)
                    drawCircle(
                        color = primary.copy(alpha = alpha * (1f - t) * (0.35f + signalEnergy * 0.45f)),
                        radius = r.coerceAtLeast(2f),
                        center = Offset(cx, cy),
                        style = Stroke(width = 2.2f)
                    )
                }
            }
            "CRT_PHOSPHOR_GL" -> {
                val glowR = kotlin.math.max(w, h) * (0.45f + signalEnergy * 0.25f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(primary.copy(alpha = alpha * 0.28f), Color.Transparent),
                        center = Offset(w * 0.5f, h * 0.5f),
                        radius = glowR.coerceAtLeast(4f)
                    ),
                    radius = glowR,
                    center = Offset(w * 0.5f, h * 0.5f)
                )
                var y = 0f
                while (y < h) {
                    drawLine(
                        color = Color.Black.copy(alpha = 0.24f),
                        start = Offset(0f, y),
                        end = Offset(w, y),
                        strokeWidth = 1.2f
                    )
                    y += 5f
                }
            }
            "STARFIELD_DRIFT_GL" -> {
                for (i in 0 until 32) {
                    val fx = ((i * 0.37f + snapshot.ambientPhase * spec.speed * (0.15f + (i % 4) * 0.08f)) % 1f)
                    val fy = ((i * 0.61f) % 1f)
                    val twinkle = 0.45f + 0.55f * sin(phase + i * 0.9f)
                    val r = (1.2f + (i % 3) * 0.9f + signalEnergy * 1.4f)
                    drawCircle(
                        color = (if (i % 3 == 0) secondary else primary).copy(alpha = alpha * twinkle * 0.85f),
                        radius = r,
                        center = Offset(fx * w, fy * h)
                    )
                }
            }
            else -> {
                // WARP_PLASMA_GL
                val cx = w * 0.5f + cos(phase * 0.5f) * w * 0.08f * turb
                val cy = h * 0.5f + sin(phase * 0.7f) * h * 0.08f * turb
                val coreR = kotlin.math.min(w, h) * (0.36f + signalEnergy * 0.28f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            primary.copy(alpha = alpha * (0.55f + signalEnergy * 0.35f)),
                            secondary.copy(alpha = alpha * 0.26f),
                            Color.Transparent
                        ),
                        center = Offset(cx, cy),
                        radius = coreR.coerceAtLeast(4f)
                    ),
                    radius = coreR,
                    center = Offset(cx, cy)
                )
            }
        }
    }
}

/**
 * State-driven animated actor / mascot renderer for BLUEPRINT_V5 `ACTOR_RIG` leaf nodes.
 * Bridges `CustomSpriteStore`-style motion flags (`bassBounce`, `idleBreath`, `beatTilt`,
 * `tapJump`, `sparkleHalo`) with Compose spring physics and tap-to-jump interactivity.
 */
@Composable
fun V5ActorRigLeaf(
    spec: BlueprintV5ActorRigSpec,
    snapshot: DeckSignalSnapshot,
    cutoutAssets: Map<String, ImageBitmap>,
    accentColor: Color,
    onTapActor: () -> Unit,
    modifier: Modifier = Modifier
) {
    val state = resolveV5ActorState(spec, snapshot, snapshot.ambientPhase)
    val breath = if (spec.idleBreath) sin(snapshot.ambientPhase * 2f * PI.toFloat()) * 0.035f else 0f
    val targetScale = 1f + breath +
        (if (spec.bassBounce) snapshot.subBass * 0.10f else 0f) +
        (if (state == "BEAT") 0.05f else 0f)
    val targetOffsetY = (if (spec.tapJump && state == "TAP") -14f else 0f) +
        (if (spec.bassBounce && state == "BEAT") -5f else 0f)
    val targetTilt = if (spec.beatTilt) {
        when (state) {
            "BEAT" -> sin(snapshot.ambientPhase * 4f * PI.toFloat()) * 7f
            "TAP" -> -6f
            else -> 0f
        }
    } else 0f

    val animScale by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "v5_actor_scale_${spec.id}"
    )
    val animOffsetY by animateFloatAsState(
        targetValue = targetOffsetY,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "v5_actor_y_${spec.id}"
    )
    val animTilt by animateFloatAsState(
        targetValue = targetTilt,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "v5_actor_tilt_${spec.id}"
    )
    val density = LocalDensity.current.density
    val interactionSource = remember { MutableInteractionSource() }
    val activeKey = resolveV5ActorAssetKey(spec, state)
    val bitmap = cutoutAssets[activeKey] ?: cutoutAssets[spec.assetKey.lowercase()]

    Box(
        modifier = modifier
            .size(84.dp)
            .clickable(interactionSource = interactionSource, indication = null) { onTapActor() }
            .graphicsLayer {
                scaleX = animScale
                scaleY = animScale
                translationY = animOffsetY * density
                rotationZ = animTilt
            },
        contentAlignment = Alignment.Center
    ) {
        if (spec.sparkleHalo) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val r = kotlin.math.min(size.width, size.height) * (0.34f + snapshot.rms * 0.14f)
                if (r > 2f) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                accentColor.copy(alpha = 0.22f + snapshot.beatImpulse * 0.28f),
                                Color.Transparent
                            ),
                            center = center,
                            radius = r
                        ),
                        radius = r,
                        center = center
                    )
                }
            }
        }
        if (bitmap != null) {
            val isSpriteSheet = spec.spriteColumns > 1 || spec.spriteRows > 1 || spec.frameCount > 1
            if (isSpriteSheet) {
                val frameIdx = resolveV5SpriteFrameIndex(spec, snapshot, snapshot.ambientPhase)
                val cols = spec.spriteColumns.coerceAtLeast(1)
                val rows = spec.spriteRows.coerceAtLeast(1)
                val col = frameIdx % cols
                val row = (frameIdx / cols).coerceAtMost(rows - 1)
                val cellW = (bitmap.width / cols).coerceAtLeast(1)
                val cellH = (bitmap.height / rows).coerceAtLeast(1)
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val dstW = size.width.toInt().coerceAtLeast(1)
                    val dstH = size.height.toInt().coerceAtLeast(1)
                    drawImage(
                        image = bitmap,
                        srcOffset = IntOffset(col * cellW, row * cellH),
                        srcSize = IntSize(cellW, cellH),
                        dstOffset = IntOffset.Zero,
                        dstSize = IntSize(dstW, dstH)
                    )
                }
            } else {
                Image(
                    bitmap = bitmap,
                    contentDescription = spec.id,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            }
        } else {
            // Fallback emblem pulse when external WebP cutout is not yet bundled
            Canvas(modifier = Modifier.fillMaxSize()) {
                val r = kotlin.math.min(size.width, size.height) * 0.22f
                if (r > 2f) {
                    drawCircle(
                        color = accentColor.copy(alpha = 0.35f + snapshot.rms * 0.35f),
                        radius = r,
                        center = center,
                        style = Stroke(width = 2.5f)
                    )
                }
            }
        }
    }
}
