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
    "MANDALA",
    "CYBER GRID",
    "DNA HELIX",
    "VORTEX SPIRAL",
    "SOLAR FLARE",
    "LASER MATRIX",
    "XY LISSAJOUS",
    "NEON RAIN"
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

private class RainDrop(
    var col: Float,
    var y: Float,
    var speed: Float,
    var length: Float
)

@Composable
fun RetroAmpVisWindow(
    isPlaying: Boolean,
    presetIndex: Int,
    autoCycle: Boolean,
    sensitivity: Float,
    ecoFps: Boolean,
    onCyclePreset: () -> Unit,
    onToggleAutoCycle: () -> Unit,
    onOpenFullscreen: () -> Unit
) {
    val presetName = VIS_PRESET_NAMES.getOrElse(presetIndex) { "MILKDROP" }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(RetroAmpColors.ChassisDark)
            .retroAmpBevel(recessed = false)
            .padding(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Box(modifier = Modifier.weight(1f)) {
                RetroAmpTitleBar("VIS ${presetIndex + 1}/${VIS_PRESET_NAMES.size}: $presetName")
            }
            RetroAmpButton(label = "NEXT", onClick = onCyclePreset, fontSize = 9.sp)
            RetroAmpButton(label = "AUTO", onClick = onToggleAutoCycle, active = autoCycle, fontSize = 9.sp)
            RetroAmpButton(label = "FULL", onClick = onOpenFullscreen, fontSize = 9.sp)
        }

        Spacer(Modifier.height(4.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(176.dp)
                .background(Color.Black)
                .retroAmpBevel(recessed = true)
                .clickable { onCyclePreset() }
        ) {
            MilkdropCanvas(
                isPlaying = isPlaying,
                presetIndex = presetIndex,
                sensitivity = sensitivity,
                ecoFps = ecoFps,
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
    sensitivity: Float,
    ecoFps: Boolean,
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
                sensitivity = sensitivity,
                ecoFps = ecoFps,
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
                        text = "RETRO-AMP VIS (${presetIndex + 1}/${VIS_PRESET_NAMES.size}) // $presetName",
                        color = RetroAmpColors.TitleBarGold,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp
                    )
                    Text(
                        text = trackLabel,
                        color = RetroAmpColors.NeonGreen,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        maxLines = 1
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    RetroAmpButton(label = "AUTO", onClick = onToggleAutoCycle, active = autoCycle, fontSize = 9.sp)
                    RetroAmpButton(label = "EXIT", onClick = onDismiss, fontSize = 9.sp)
                }
            }
        }
    }
}

@Composable
fun MilkdropCanvas(
    isPlaying: Boolean,
    presetIndex: Int,
    sensitivity: Float = 1.0f,
    ecoFps: Boolean = false,
    modifier: Modifier = Modifier
) {
    var tick by remember { mutableIntStateOf(0) }
    var phase by remember { mutableFloatStateOf(0f) }
    var hueShift by remember { mutableFloatStateOf(120f) }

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
    val rainDrops = remember {
        List(44) { i ->
            RainDrop(
                col = (i + 0.5f) / 44f,
                y = Random.nextFloat(),
                speed = 0.012f + Random.nextFloat() * 0.025f,
                length = 0.08f + Random.nextFloat() * 0.16f
            )
        }
    }

    LaunchedEffect(isPlaying, presetIndex, sensitivity, ecoFps) {
        val frameDelayMs = if (ecoFps) 50L else 28L
        while (true) {
            val raw = AudioVisAnalyzer.latestFrame
            val bass = (raw.bass * sensitivity).coerceIn(0f, 1.5f)
            val mid = (raw.mid * sensitivity).coerceIn(0f, 1.5f)
            val treble = (raw.treble * sensitivity).coerceIn(0f, 1.5f)
            val beat = (raw.beat * sensitivity).coerceIn(0f, 1.5f)

            val speed = if (isPlaying) (0.045f + bass * 0.09f + beat * 0.08f) else 0.012f
            phase += speed
            hueShift = (hueShift + (if (isPlaying) 0.9f + treble * 2.8f else 0.25f)) % 360f

            val zoomStep = 1.045f + bass * 0.05f + beat * 0.04f
            val rotStep = 0.025f + mid * 0.04f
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
                        wave = raw.waveform.copyOf(),
                        hue = hueShift,
                        rotation = phase * 0.7f,
                        scale = 0.30f + bass * 0.16f,
                        alpha = if (isPlaying) 0.92f else 0.35f
                    )
                )
                if (tunnelRings.size > 22) tunnelRings.removeAt(0)
            }

            val zSpeed = if (isPlaying) (0.015f + bass * 0.055f + beat * 0.05f) else 0.005f
            for (s in stars) {
                s.z -= zSpeed
                if (s.z <= 0.03f) {
                    s.x = (Random.nextFloat() - 0.5f) * 2f
                    s.y = (Random.nextFloat() - 0.5f) * 2f
                    s.z = 1f
                    s.hue = (hueShift + Random.nextFloat() * 60f) % 360f
                }
            }

            val rainBoost = if (isPlaying) (1f + treble * 2.4f + beat * 1.4f) else 0.4f
            for (d in rainDrops) {
                d.y += d.speed * rainBoost
                if (d.y - d.length > 1.05f) {
                    d.y = -Random.nextFloat() * 0.2f
                    d.speed = 0.012f + Random.nextFloat() * 0.025f
                }
            }

            for (i in 0 until 16) {
                val lvl = (raw.bands[i] * sensitivity).coerceIn(0f, 1f)
                if (lvl >= peakCaps[i]) peakCaps[i] = lvl else peakCaps[i] = (peakCaps[i] - 0.025f).coerceAtLeast(lvl)
            }

            tick++
            delay(frameDelayMs)
        }
    }

    Canvas(modifier = modifier) {
        @Suppress("UNUSED_VARIABLE")
        val frameTick = tick
        val raw = AudioVisAnalyzer.latestFrame
        val frame = raw.copy(
            bass = (raw.bass * sensitivity).coerceIn(0f, 1.4f),
            mid = (raw.mid * sensitivity).coerceIn(0f, 1.4f),
            treble = (raw.treble * sensitivity).coerceIn(0f, 1.4f),
            beat = (raw.beat * sensitivity).coerceIn(0f, 1.4f)
        )

        drawRect(Color.Black)

        when (presetIndex % VIS_PRESET_NAMES.size) {
            0 -> drawMilkdropTunnel(frame, tunnelRings, phase, hueShift)
            1 -> drawPlasmaWave(frame, phase, hueShift)
            2 -> drawStarfieldWarp(frame, stars, phase, hueShift)
            3 -> drawFireSpectrum(frame, peakCaps, sensitivity)
            4 -> drawKaleidoscopeMandala(frame, tunnelRings, phase, hueShift)
            5 -> drawCyberGrid(frame, phase, hueShift)
            6 -> drawDnaHelix(frame, phase, hueShift)
            7 -> drawVortexSpiral(frame, phase, hueShift)
            8 -> drawSolarFlare(frame, phase, hueShift)
            9 -> drawLaserMatrix(frame, phase, hueShift)
            10 -> drawXyLissajous(frame, phase, hueShift)
            else -> drawNeonRain(frame, rainDrops, hueShift)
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

    if (frame.beat > 0.1f) {
        drawCircle(
            color = hsvColor(hueShift, 0.9f, 0.7f, (frame.beat * 0.18f).coerceAtMost(0.3f)),
            radius = baseRadius * (0.8f + frame.beat * 0.5f),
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

private fun DrawScope.drawPlasmaWave(frame: VisFrame, phase: Float, hueShift: Float) {
    val cy = size.height / 2f
    val count = frame.waveform.size
    val step = size.width / (count - 1).coerceAtLeast(1)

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

    val baseR = min(size.width, size.height) * (0.14f + frame.bass * 0.08f)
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

private fun DrawScope.drawFireSpectrum(frame: VisFrame, peakCaps: FloatArray, sensitivity: Float) {
    val barCount = 16
    val gap = 4f
    val barW = (size.width - gap * (barCount + 1)) / barCount
    val midY = size.height * 0.66f
    val topMaxH = midY - 12f
    val reflMaxH = size.height - midY - 6f

    for (i in 0 until barCount) {
        val lvl = (frame.bands[i] * sensitivity).coerceIn(0.03f, 1f)
        val x = gap + i * (barW + gap)
        val h = lvl * topMaxH
        val segH = 6f
        val segGap = 2f
        val segs = (h / (segH + segGap)).toInt().coerceAtLeast(1)
        for (s in 0 until segs) {
            val frac = s.toFloat() / (topMaxH / (segH + segGap)).coerceAtLeast(1f)
            val color = when {
                frac > 0.78f -> RetroAmpColors.RedPeak
                frac > 0.50f -> Color(0xFFFF9100)
                frac > 0.25f -> RetroAmpColors.AmberPeak
                else -> RetroAmpColors.NeonGreen
            }
            val top = midY - (s + 1) * (segH + segGap)
            drawRect(color = color, topLeft = Offset(x, top), size = Size(barW, segH))
        }
        val peakY = (midY - peakCaps[i] * topMaxH - 3f).coerceIn(4f, midY - 3f)
        drawRect(color = Color.White, topLeft = Offset(x, peakY), size = Size(barW, 3f))
        drawRect(
            color = RetroAmpColors.NeonGreen.copy(alpha = 0.22f),
            topLeft = Offset(x, midY + 3f),
            size = Size(barW, lvl * reflMaxH)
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

    for (p in 0 until petals) {
        val ang = (p.toFloat() / petals) * 2f * PI.toFloat() + phase
        val len = maxR * (0.3f + frame.treble * 0.45f + frame.beat * 0.18f)
        drawLine(
            color = hsvColor((hueShift + p * 45f) % 360f, 0.9f, 1f, 0.85f),
            start = Offset(cx, cy),
            end = Offset(cx + cos(ang) * len, cy + sin(ang) * len),
            strokeWidth = 2.5f,
            cap = StrokeCap.Round
        )
    }
}

private fun DrawScope.drawCyberGrid(frame: VisFrame, phase: Float, hueShift: Float) {
    val cx = size.width / 2f
    val horizonY = size.height * 0.46f
    val sunR = min(size.width, size.height) * (0.20f + frame.bass * 0.08f)

    // Synthwave retro sun
    drawCircle(
        color = hsvColor((hueShift + 300f) % 360f, 0.95f, 1f, 0.85f),
        radius = sunR,
        center = Offset(cx, horizonY - sunR * 0.25f)
    )
    // Horizontal scanline cutouts on sun
    for (s in 0 until 5) {
        val sy = horizonY - sunR * 0.1f - s * (sunR * 0.16f)
        drawLine(Color.Black, Offset(cx - sunR, sy), Offset(cx + sunR, sy), strokeWidth = 3f)
    }

    // Horizon skyline equalizer mountains
    val mountPath = Path()
    mountPath.moveTo(0f, horizonY)
    val pts = 16
    for (i in 0..pts) {
        val x = (i.toFloat() / pts) * size.width
        val b = frame.bands[i % 16]
        val y = horizonY - b * size.height * 0.22f
        mountPath.lineTo(x, y)
    }
    mountPath.lineTo(size.width, horizonY)
    drawPath(mountPath, color = hsvColor(180f, 0.9f, 1f, 0.9f), style = Stroke(width = 2.5f))

    // Perspective vertical grid lines
    val gridColor = hsvColor((hueShift + 290f) % 360f, 0.9f, 1f, 0.75f)
    for (i in -8..8) {
        val topX = cx + i * (size.width * 0.045f)
        val botX = cx + i * (size.width * 0.16f)
        drawLine(gridColor, Offset(topX, horizonY), Offset(botX, size.height), strokeWidth = 1.6f)
    }

    // Scrolling horizontal perspective lines
    val scroll = (phase * 0.35f) % 1f
    for (row in 0 until 10) {
        val t = ((row + scroll) / 10f)
        val y = horizonY + (t * t) * (size.height - horizonY)
        drawLine(gridColor.copy(alpha = 0.25f + t * 0.7f), Offset(0f, y), Offset(size.width, y), strokeWidth = 1.5f + t)
    }
}

private fun DrawScope.drawDnaHelix(frame: VisFrame, phase: Float, hueShift: Float) {
    val cy = size.height / 2f
    val amp = size.height * (0.28f + frame.bass * 0.12f)
    val steps = 42
    val dx = size.width / steps

    val strandA = Path()
    val strandB = Path()
    for (i in 0..steps) {
        val x = i * dx
        val t = phase * 1.4f + i * 0.24f
        val waveMod = frame.waveform[i % frame.waveform.size] * 18f
        val y1 = cy + sin(t) * amp + waveMod
        val y2 = cy + sin(t + PI.toFloat()) * amp - waveMod
        if (i == 0) {
            strandA.moveTo(x, y1)
            strandB.moveTo(x, y2)
        } else {
            strandA.lineTo(x, y1)
            strandB.lineTo(x, y2)
        }
        if (i % 3 == 0) {
            val rungColor = hsvColor((hueShift + i * 8f) % 360f, 0.85f, 1f, 0.65f)
            drawLine(rungColor, Offset(x, y1), Offset(x, y2), strokeWidth = 2f)
            drawCircle(Color.White, radius = 3.5f + frame.treble * 2f, center = Offset(x, y1))
            drawCircle(Color.White, radius = 3.5f + frame.treble * 2f, center = Offset(x, y2))
        }
    }
    drawPath(strandA, color = hsvColor(hueShift, 0.95f, 1f, 0.95f), style = Stroke(width = 3.5f))
    drawPath(strandB, color = hsvColor((hueShift + 180f) % 360f, 0.95f, 1f, 0.95f), style = Stroke(width = 3.5f))
}

private fun DrawScope.drawVortexSpiral(frame: VisFrame, phase: Float, hueShift: Float) {
    val cx = size.width / 2f
    val cy = size.height / 2f
    val maxR = min(size.width, size.height) * 0.48f
    val arms = 5

    for (arm in 0 until arms) {
        val path = Path()
        val armAngle = (arm.toFloat() / arms) * 2f * PI.toFloat()
        for (step in 0..55) {
            val frac = step / 55f
            val band = frame.bands[step % 16]
            val angle = armAngle + frac * 6.5f - phase * 1.4f
            val r = frac * maxR * (0.85f + band * 0.35f + frame.beat * 0.15f)
            val px = cx + cos(angle) * r
            val py = cy + sin(angle) * r
            if (step == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        drawPath(
            path = path,
            color = hsvColor((hueShift + arm * 68f) % 360f, 0.95f, 1f, 0.9f),
            style = Stroke(width = 2.6f + frame.bass * 1.8f, cap = StrokeCap.Round)
        )
    }
}

private fun DrawScope.drawSolarFlare(frame: VisFrame, phase: Float, hueShift: Float) {
    val cx = size.width / 2f
    val cy = size.height / 2f
    val coreR = min(size.width, size.height) * (0.16f + frame.bass * 0.10f)

    // Corona rays
    val rays = 48
    for (i in 0 until rays) {
        val ang = (i.toFloat() / rays) * 2f * PI.toFloat() + phase * 0.3f
        val b = frame.bands[i % 16]
        val flareLen = coreR + min(size.width, size.height) * (0.08f + b * 0.32f + frame.beat * 0.12f)
        val rayHue = (20f + b * 40f + hueShift * 0.15f) % 360f
        drawLine(
            color = hsvColor(rayHue, 0.95f, 1f, 0.85f),
            start = Offset(cx + cos(ang) * coreR, cy + sin(ang) * coreR),
            end = Offset(cx + cos(ang) * flareLen, cy + sin(ang) * flareLen),
            strokeWidth = 3.2f,
            cap = StrokeCap.Round
        )
    }
    drawCircle(
        color = hsvColor(45f, 0.9f, 1f, 0.95f),
        radius = coreR,
        center = Offset(cx, cy),
        style = Stroke(width = 4f)
    )
    drawCircle(
        color = Color(0x44FF6D00),
        radius = coreR * 0.92f,
        center = Offset(cx, cy)
    )
}

private fun DrawScope.drawLaserMatrix(frame: VisFrame, phase: Float, hueShift: Float) {
    val beams = 12
    for (i in 0 until beams) {
        val leftOrigin = i % 2 == 0
        val startX = if (leftOrigin) 0f else size.width
        val startY = 0f
        val sweep = sin(phase * (0.9f + i * 0.12f) + i) * 0.45f + 0.5f
        val endX = sweep * size.width
        val endY = size.height
        val energy = frame.bands[i % 16]
        val beamHue = (hueShift + i * 28f) % 360f
        drawLine(
            color = hsvColor(beamHue, 0.95f, 1f, (0.35f + energy * 0.65f).coerceIn(0.2f, 1f)),
            start = Offset(startX, startY),
            end = Offset(endX, endY),
            strokeWidth = 1.8f + energy * 4.5f
        )
    }
    // Bass floor flash bar
    if (frame.bass > 0.15f) {
        drawRect(
            color = hsvColor(hueShift, 0.9f, 1f, (frame.bass * 0.25f).coerceAtMost(0.4f)),
            topLeft = Offset(0f, size.height - 14f),
            size = Size(size.width, 14f)
        )
    }
}

private fun DrawScope.drawXyLissajous(frame: VisFrame, phase: Float, hueShift: Float) {
    val cx = size.width / 2f
    val cy = size.height / 2f
    val rx = size.width * 0.40f
    val ry = size.height * 0.40f
    val n = frame.waveform.size

    // Draw 3 glowing phase-shifted Lissajous loops
    for (layer in 0 until 3) {
        val path = Path()
        val a = 2f + layer
        val b = 3f + (layer % 2)
        val delta = phase * (1.1f + layer * 0.3f)
        for (i in 0..n) {
            val t = (i.toFloat() / n) * 2f * PI.toFloat()
            val w = frame.waveform[i % n]
            val x = cx + sin(a * t + delta) * rx * (0.65f + frame.bass * 0.25f) + w * rx * 0.25f
            val y = cy + sin(b * t) * ry * (0.65f + frame.mid * 0.25f) + frame.waveform[(i + 16) % n] * ry * 0.25f
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(
            path = path,
            color = hsvColor((hueShift + layer * 95f) % 360f, 0.95f, 1f, 0.9f - layer * 0.2f),
            style = Stroke(width = 3.0f - layer * 0.5f, cap = StrokeCap.Round)
        )
    }
}

private fun DrawScope.drawNeonRain(frame: VisFrame, drops: List<RainDrop>, hueShift: Float) {
    val baseHue = (120f + hueShift * 0.25f) % 360f
    for ((idx, d) in drops.withIndex()) {
        val x = d.col * size.width
        val yHead = d.y * size.height
        val yTail = (d.y - d.length * (1f + frame.bands[idx % 16])) * size.height
        drawLine(
            color = hsvColor(baseHue, 0.95f, 0.85f, 0.75f),
            start = Offset(x, yTail),
            end = Offset(x, yHead),
            strokeWidth = 2.6f,
            cap = StrokeCap.Round
        )
        drawCircle(
            color = Color.White,
            radius = 2.4f + frame.beat * 1.5f,
            center = Offset(x, yHead)
        )
    }
}

private fun hsvColor(hue: Float, sat: Float, value: Float, alpha: Float = 1f): Color {
    val h = ((hue % 360f) + 360f) % 360f
    return Color.hsv(h, sat.coerceIn(0f, 1f), value.coerceIn(0f, 1f), alpha.coerceIn(0f, 1f))
}
