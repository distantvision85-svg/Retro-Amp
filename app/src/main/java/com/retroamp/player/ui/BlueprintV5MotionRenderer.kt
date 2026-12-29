package com.retroamp.player.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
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
import com.retroamp.player.data.BlueprintV5ParticleEmitterSpec
import com.retroamp.player.data.DeckSignalSnapshot
import com.retroamp.player.data.V5Particle
import com.retroamp.player.data.V5ParticleField
import kotlinx.coroutines.delay
import kotlin.math.PI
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
