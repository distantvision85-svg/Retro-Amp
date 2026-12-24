package com.retroamp.player.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.retroamp.player.service.AudioVisAnalyzer
import com.retroamp.player.service.VisFrame
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

val VIS_PRESET_NAMES = listOf(
    "MILKDROP",
    "PLASMA",
    "STARFIELD",
    "FIRE EQ",
    "MANDALA"
)

private data class TunnelRing(
    val wave: FloatArray,
    val hue: Float,
    val rotation: Float,
    val scale: Float,
    val alpha: Float
)

private class StarParticle(
    var x: Float,
    var y: Float,
    var z: Float,
    var hue: Float
)

@Composable
fun WinampVisWindow(
    isPlaying: Boolean,
    presetIndex: Int,
    autoCycle: Boolean,
    onCyclePreset: () -> Unit,
    onToggleAutoCycle: () -> Unit,
    onOpenFullscreen: () -> Unit
) {
    val presetName = VIS_PRESET_NAMES.getOrElse(presetIndex) { "MILKDROP" }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(WinampColors.ChassisDark)
            .winampBevel(recessed = false)
            .padding(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Box(modifier = Modifier.weight(1f)) {
                WinampTitleBar("VIS: $presetName")
            }
            WinampButton(label = "NEXT", onClick = onCyclePreset, fontSize = 9.sp)
            WinampButton(label = "AUTO", onClick = onToggleAutoCycle, active = autoCycle, fontSize = 9.sp)
            WinampButton(label = "FULL", onClick = onOpenFullscreen, fontSize = 9.sp)
        }

        Spacer(Modifier.height(4.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(176.dp)
                .background(Color.Black)
                .winampBevel(recessed = true)
                .clickable { onCyclePreset() }
        ) {
            MilkdropCanvas(
                isPlaying = isPlaying,
                presetIndex = presetIndex,
                modifier = Modifier.fillMaxSize()
            )
            Text(
                text = "TAP TO SWITCH PRESET",
                color = Color(0x6600FF41),
                fontFamily = FontFamily.Monospace,
                fontSize = 8.sp,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(4.dp)
            )
        }
    }
}

@Composable
fun FullscreenVisDialog(
    isPlaying: Boolean,
    trackLabel: String,
    presetIndex: Int,
    autoCycle: Boolean,
    onCyclePreset: () -> Unit,
    onToggleAutoCycle: () -> Unit,
    onDismiss: () -> Unit
) {
    val presetName = VIS_PRESET_NAMES.getOrElse(presetIndex) { "MILKDROP" }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .clickable { onCyclePreset() }
        ) {
            MilkdropCanvas(
                isPlaying = isPlaying,
                presetIndex = presetIndex,
                modifier = Modifier.fillMaxSize()
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .background(Color(0x88000000))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "RETRO-AMP VIS // $presetName",
                        color = WinampColors.TitleBarGold,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp
                    )
                    Text(
                        text = trackLabel,
                        color = WinampColors.NeonGreen,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        maxLines = 1
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    WinampButton(label = "AUTO", onClick = onToggleAutoCycle, active = autoCycle, fontSize = 9.sp)
                    WinampButton(label = "EXIT", onClick = onDismiss, fontSize = 9.sp)
                }
            }
        }
    }
}

@Composable
fun MilkdropCanvas(
    isPlaying: Boolean,
    presetIndex: Int,
    modifier: Modifier = Modifier
) {
    var tick by remember { mutableIntStateOf(0) }
    var phase by remember { mutableFloatStateOf(0f) }
    var hueShift by remember { mutableFloatStateOf(120f) }

    // MilkDrop feedback ring history (simulates warp/zoom/decay frame feedback)
    val tunnelRings = remember { mutableStateListOf<TunnelRing>() }
    val peakCaps = remember { FloatArray(16) { 0f } }
    val stars = remember {
        List(85) {
            StarParticle(
                x = (Random.nextFloat() - 0.5f) * 2f,
                y = (Random.nextFloat() - 0.5f) * 2f,
                z = Random.nextFloat().coerceIn(0.08f, 1f),
                hue = Random.nextFloat() * 360f
            )
        }
    }

    LaunchedEffect(isPlaying, presetIndex) {
        while (true) {
            val frame = AudioVisAnalyzer.latestFrame
            val speed = if (isPlaying) (0.045f + frame.bass * 0.09f + frame.beat * 0.08f) else 0.012f
            phase += speed
            hueShift = (hueShift + (if (isPlaying) 0.9f + frame.treble * 2.8f else 0.25f)) % 360f

            // Update MilkDrop / Mandala feedback rings
            val zoomStep = 1.045f + frame.bass * 0.05f + frame.beat * 0.04f
            val rotStep = 0.025f + frame.mid * 0.04f
            for (i in tunnelRings.indices) {
                val r = tunnelRings[i]
                tunnelRings[i] = r.copy(
                    scale = r.scale * zoomStep,
                    rotation = r.rotation + rotStep,
                    alpha = r.alpha * 0.91f
                )
            }
            tunnelRings.removeAll { it.alpha < 0.04f || it.scale > 4.2f }
            if (tick % 2 == 0) {
                tunnelRings.add(
                    TunnelRing(
                        wave = frame.waveform.copyOf(),
                        hue = hueShift,
                        rotation = phase * 0.7f,
                        scale = 0.30f + frame.bass * 0.18f,
                        alpha = if (isPlaying) 0.92f else 0.35f
                    )
                )
                if (tunnelRings.size > 22) tunnelRings.removeAt(0)
            }

            // Update 3D Starfield warp
            val zSpeed = if (isPlaying) (0.015f + frame.bass * 0.055f + frame.beat * 0.05f) else 0.005f
            for (s in stars) {
                s.z -= zSpeed
                if (s.z <= 0.03f) {
                    s.x = (Random.nextFloat() - 0.5f) * 2f
                    s.y = (Random.nextFloat() - 0.5f) * 2f
                    s.z = 1f
                    s.hue = (hueShift + Random.nextFloat() * 60f) % 360f
                }
            }

            // Update Fire EQ peak caps
            for (i in 0 until 16) {
                val lvl = frame.bands[i]
                if (lvl >= peakCaps[i]) peakCaps[i] = lvl else peakCaps[i] = (peakCaps[i] - 0.025f).coerceAtLeast(lvl)
            }

            tick++
            delay(28L) // ~36 FPS smooth & battery-friendly
        }
    }

    Canvas(modifier = modifier) {
        // Touch tick so Compose invalidates every frame
        @Suppress("UNUSED_VARIABLE")
        val frameTick = tick
        val frame = AudioVisAnalyzer.latestFrame

        drawRect(Color.Black)

        when (presetIndex % VIS_PRESET_NAMES.size) {
            0 -> drawMilkdropTunnel(frame, tunnelRings, phase, hueShift)
            1 -> drawPlasmaWave(frame, phase, hueShift)
            2 -> drawStarfieldWarp(frame, stars, phase, hueShift)
            3 -> drawFireSpectrum(frame, peakCaps)
            else -> drawKaleidoscopeMandala(frame, tunnelRings, phase, hueShift)
        }
    }
}

private fun DrawScope.drawMilkdropTunnel(
    frame: VisFrame,
    rings: List<TunnelRing>,
    phase: Float,
    hueShift: Float
) {
    val cx = size.width / 2f
    val cy = size.height / 2f
    val baseRadius = min(size.width, size.height) * 0.42f

    // Subtle beat flash glow in background
    if (frame.beat > 0.1f) {
        drawCircle(
            color = hsvColor(hueShift, 0.9f, 0.7f, frame.beat * 0.18f),
            radius = baseRadius * (0.8f + frame.beat * 0.7f),
            center = Offset(cx, cy)
        )
    }

    for (ring in rings) {
        val path = Path()
        val pts = ring.wave.size
        for (i in 0..pts) {
            val idx = i % pts
            val angle = (idx.toFloat() / pts) * (2f * PI.toFloat()) + ring.rotation
            val waveAmp = ring.wave[idx] * baseRadius * 0.28f * ring.scale
            val r = baseRadius * ring.scale + waveAmp
            val px = cx + cos(angle) * r
            val py = cy + sin(angle) * r
            if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        drawPath(
            path = path,
            color = hsvColor(ring.hue, 0.95f, 1f, ring.alpha),
            style = Stroke(width = 2.2f + ring.alpha * 1.8f, cap = StrokeCap.Round)
        )
    }

    // Crisp neon oscilloscope line across center
    val wavePath = Path()
    val step = size.width / (frame.waveform.size - 1).coerceAtLeast(1)
    for (i in frame.waveform.indices) {
        val x = i * step
        val y = cy + frame.waveform[i] * size.height * 0.32f + sin(phase + i * 0.2f) * 3f
        if (i == 0) wavePath.moveTo(x, y) else wavePath.lineTo(x, y)
    }
    drawPath(
        path = wavePath,
        color = hsvColor((hueShift + 140f) % 360f, 0.7f, 1f, 0.9f),
        style = Stroke(width = 2.5f)
    )
}

private fun DrawScope.drawPlasmaWave(
    frame: VisFrame,
    phase: Float,
    hueShift: Float
) {
    val cy = size.height / 2f
    val count = frame.waveform.size
    val step = size.width / (count - 1).coerceAtLeast(1)

    // 5 layered chromatic ribbons with echo phase offsets
    for (layer in 0 until 5) {
        val path = Path()
        val layerHue = (hueShift + layer * 48f) % 360f
        val layerAlpha = 0.88f - layer * 0.14f
        val yOffset = (layer - 2) * (6f + frame.mid * 18f)
        for (i in 0 until count) {
            val x = i * step
            val w = frame.waveform[i]
            val harmonic = sin(phase * (1.2f + layer * 0.25f) + i * 0.18f) * (10f + frame.bass * 36f)
            val y = cy + yOffset + w * size.height * (0.34f - layer * 0.03f) + harmonic
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(
            path = path,
            color = hsvColor(layerHue, 0.95f, 1f, layerAlpha),
            style = Stroke(width = 3.6f - layer * 0.45f, cap = StrokeCap.Round)
        )
    }
}

private fun DrawScope.drawStarfieldWarp(
    frame: VisFrame,
    stars: List<StarParticle>,
    phase: Float,
    hueShift: Float
) {
    val cx = size.width / 2f
    val cy = size.height / 2f
    val fov = min(size.width, size.height) * 0.55f

    for (s in stars) {
        val sx = cx + (s.x / s.z) * fov
        val sy = cy + (s.y / s.z) * fov
        val prevZ = (s.z + 0.06f + frame.bass * 0.08f).coerceAtMost(1.2f)
        val px = cx + (s.x / prevZ) * fov
        val py = cy + (s.y / prevZ) * fov
        val bright = (1f - s.z).coerceIn(0.15f, 1f)
        drawLine(
            color = hsvColor(s.hue, 0.65f, 1f, bright),
            start = Offset(px, py),
            end = Offset(sx, sy),
            strokeWidth = 1.2f + bright * 2.4f
        )
    }

    // Center reactive radial spectrum burst
    val baseR = min(size.width, size.height) * (0.14f + frame.bass * 0.1f)
    for (i in 0 until 32) {
        val band = frame.bands[i % 16]
        val angle = (i / 32f) * 2f * PI.toFloat() + phase * 0.5f
        val r1 = baseR
        val r2 = baseR + band * min(size.width, size.height) * 0.30f
        drawLine(
            color = hsvColor((hueShift + i * 11f) % 360f, 0.95f, 1f, 0.95f),
            start = Offset(cx + cos(angle) * r1, cy + sin(angle) * r1),
            end = Offset(cx + cos(angle) * r2, cy + sin(angle) * r2),
            strokeWidth = 3f,
            cap = StrokeCap.Round
        )
    }
}

private fun DrawScope.drawFireSpectrum(
    frame: VisFrame,
    peakCaps: FloatArray
) {
    val barCount = 16
    val gap = 4f
    val barW = (size.width - gap * (barCount + 1)) / barCount
    val midY = size.height * 0.66f
    val topMaxH = midY - 12f
    val reflMaxH = size.height - midY - 6f

    for (i in 0 until barCount) {
        val lvl = frame.bands[i].coerceIn(0.03f, 1f)
        val x = gap + i * (barW + gap)
        val h = lvl * topMaxH

        // Segmented retro flame bars
        val segH = 6f
        val segGap = 2f
        val segs = (h / (segH + segGap)).toInt().coerceAtLeast(1)
        for (s in 0 until segs) {
            val frac = s.toFloat() / (topMaxH / (segH + segGap)).coerceAtLeast(1f)
            val color = when {
                frac > 0.78f -> WinampColors.RedPeak
                frac > 0.50f -> Color(0xFFFF9100)
                frac > 0.25f -> WinampColors.AmberPeak
                else -> WinampColors.NeonGreen
            }
            val top = midY - (s + 1) * (segH + segGap)
            drawRect(color = color, topLeft = Offset(x, top), size = Size(barW, segH))
        }

        // Peak-hold cap
        val peakY = (midY - peakCaps[i] * topMaxH - 3f).coerceIn(4f, midY - 3f)
        drawRect(color = Color.White, topLeft = Offset(x, peakY), size = Size(barW, 3f))

        // Dim mirror reflection below horizon
        val reflH = lvl * reflMaxH
        drawRect(
            color = WinampColors.NeonGreen.copy(alpha = 0.22f),
            topLeft = Offset(x, midY + 3f),
            size = Size(barW, reflH)
        )
    }
}

private fun DrawScope.drawKaleidoscopeMandala(
    frame: VisFrame,
    rings: List<TunnelRing>,
    phase: Float,
    hueShift: Float
) {
    val cx = size.width / 2f
    val cy = size.height / 2f
    val maxR = min(size.width, size.height) * 0.46f
    val petals = 8

    for (ring in rings.takeLast(10)) {
        val r = maxR * ring.scale.coerceAtMost(1.25f) * 0.85f
        val path = Path()
        val steps = 64
        for (i in 0..steps) {
            val t = (i.toFloat() / steps) * 2f * PI.toFloat()
            val bandVal = frame.bands[i % 16]
            val mod = 0.65f + 0.35f * cos(petals * t + ring.rotation * 2f) + bandVal * 0.25f
            val px = cx + cos(t + ring.rotation) * r * mod
            val py = cy + sin(t + ring.rotation) * r * mod
            if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        drawPath(
            path = path,
            color = hsvColor((ring.hue + 60f) % 360f, 0.95f, 1f, ring.alpha * 0.85f),
            style = Stroke(width = 2.4f)
        )
    }

    // Rotating geometric spokes pulsing with treble
    for (p in 0 until petals) {
        val ang = (p.toFloat() / petals) * 2f * PI.toFloat() + phase
        val len = maxR * (0.3f + frame.treble * 0.55f + frame.beat * 0.2f)
        drawLine(
            color = hsvColor((hueShift + p * 45f) % 360f, 0.9f, 1f, 0.85f),
            start = Offset(cx, cy),
            end = Offset(cx + cos(ang) * len, cy + sin(ang) * len),
            strokeWidth = 2.5f,
            cap = StrokeCap.Round
        )
    }
}

private fun hsvColor(hue: Float, sat: Float, value: Float, alpha: Float = 1f): Color {
    val h = ((hue % 360f) + 360f) % 360f
    return Color.hsv(h, sat.coerceIn(0f, 1f), value.coerceIn(0f, 1f), alpha.coerceIn(0f, 1f))
}
