package com.retroamp.player.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import kotlin.math.sin

/**
 * Shared, stale-closure-safe horizontal slider gesture container for seek, volume,
 * preamp, and stereo balance controls across all Ultra-Amp deck renderers.
 *
 * Emits normalized values in [0f, 1f].
 */
@Composable
fun DeckHorizontalSliderBox(
    onValueFractionChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val latestOnChange by rememberUpdatedState(onValueFractionChange)
    Box(
        modifier = modifier
            .pointerInput(Unit) {
                detectTapGestures { pos ->
                    val frac = (pos.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    latestOnChange(frac)
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    val frac = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    latestOnChange(frac)
                }
            },
        content = content
    )
}

/**
 * Shared, stale-closure-safe vertical EQ fader gesture container.
 * Auto-enables EQ once on tap or drag start (never rapid-toggling during drag)
 * and emits normalized band gain in [-1f, 1f].
 */
@Composable
fun DeckVerticalEqFaderBox(
    bandIndex: Int,
    eqEnabled: Boolean,
    onToggleEqEnabled: () -> Unit,
    onEqBandChange: (Int, Float) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val latestEqEnabled by rememberUpdatedState(eqEnabled)
    val latestOnToggleEq by rememberUpdatedState(onToggleEqEnabled)
    val latestOnBandChange by rememberUpdatedState(onEqBandChange)
    Box(
        modifier = modifier
            .pointerInput(bandIndex) {
                detectTapGestures { pos ->
                    val frac = 1f - (pos.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                    if (!latestEqEnabled) latestOnToggleEq()
                    latestOnBandChange(bandIndex, (frac * 2f - 1f).coerceIn(-1f, 1f))
                }
            }
            .pointerInput(bandIndex) {
                detectVerticalDragGestures(
                    onDragStart = {
                        if (!latestEqEnabled) latestOnToggleEq()
                    }
                ) { change, _ ->
                    change.consume()
                    val frac = 1f - (change.position.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                    latestOnBandChange(bandIndex, (frac * 2f - 1f).coerceIn(-1f, 1f))
                }
            },
        content = content
    )
}

/**
 * High-craft procedural surface texture & atmospheric motif overlay for BLUEPRINT_V2 decks.
 * Renders hardware grain, weave, wood, acrylic gloss, CRT scanlines, celestial starfields,
 * matrix phosphor columns, industrial energy conduits, or pastel clouds with zero raster files.
 */
@Composable
fun DeckSurfaceTextureOverlay(
    textureOverlay: String,
    isLight: Boolean,
    primary: Color = Color(0xFF00E5FF),
    secondary: Color = Color(0xFFFF78B4),
    animPhase: Float = 0f,
    modifier: Modifier = Modifier
) {
    val mode = textureOverlay.trim().uppercase()
    if (mode.isBlank() || mode == "NONE") return
    Canvas(modifier = modifier.fillMaxSize()) {
        val tint = if (isLight) Color.Black else Color.White
        when (mode) {
            "BRUSHED_METAL" -> {
                val step = 4.5f
                var y = 0f
                var row = 0
                while (y < size.height) {
                    val alpha = if (row % 3 == 0) 0.055f else if (row % 2 == 0) 0.025f else 0.012f
                    drawLine(tint.copy(alpha = alpha), Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                    y += step
                    row++
                }
                // Diagonal anodized metallic specular sheen
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.White.copy(alpha = if (isLight) 0.14f else 0.06f),
                            Color.Transparent
                        ),
                        start = Offset(0f, size.height * 0.12f),
                        end = Offset(size.width, size.height * 0.45f)
                    )
                )
            }
            "CARBON_WEAVE" -> {
                val step = 12f
                var x = -size.height
                while (x < size.width + size.height) {
                    drawLine(
                        tint.copy(alpha = 0.055f),
                        Offset(x, 0f),
                        Offset(x + size.height, size.height),
                        strokeWidth = 2.2f
                    )
                    drawLine(
                        tint.copy(alpha = 0.03f),
                        Offset(x + size.height, 0f),
                        Offset(x, size.height),
                        strokeWidth = 1.6f
                    )
                    x += step
                }
            }
            "WOOD_GRAIN" -> {
                val step = 10f
                var y = 0f
                var idx = 0
                while (y < size.height) {
                    val alpha = when (idx % 3) {
                        0 -> 0.075f
                        1 -> 0.035f
                        else -> 0.05f
                    }
                    val drift = sin(idx * 0.55f) * 3.5f
                    drawLine(
                        Color(0xFF2B160B).copy(alpha = alpha),
                        Offset(0f, y),
                        Offset(size.width, y + drift),
                        strokeWidth = 2.4f
                    )
                    y += step
                    idx++
                }
                // Warm edge vignette
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.Transparent, Color(0x44160A04)),
                        center = Offset(size.width * 0.5f, size.height * 0.45f),
                        radius = size.maxDimension * 0.78f
                    )
                )
            }
            "ACRYLIC_GLOSS" -> {
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = if (isLight) 0.34f else 0.11f),
                            Color.Transparent,
                            secondary.copy(alpha = if (isLight) 0.10f else 0.06f)
                        ),
                        start = Offset(0f, 0f),
                        end = Offset(size.width, size.height * 0.55f)
                    )
                )
                drawLine(
                    Color.White.copy(alpha = if (isLight) 0.28f else 0.09f),
                    Offset(0f, size.height * 0.07f),
                    Offset(size.width, size.height * 0.015f),
                    strokeWidth = size.height * 0.11f
                )
            }
            "CRT_SCANLINES" -> {
                val step = 4f
                var y = 0f
                while (y < size.height) {
                    drawLine(
                        Color.Black.copy(alpha = if (isLight) 0.045f else 0.13f),
                        Offset(0f, y),
                        Offset(size.width, y),
                        strokeWidth = 1.1f
                    )
                    y += step
                }
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.24f)),
                        center = Offset(size.width * 0.5f, size.height * 0.5f),
                        radius = size.maxDimension * 0.75f
                    )
                )
            }
            "STARFIELD" -> {
                // Celestial stars, 4-point sparkles, and delicate constellation lines
                val stars = listOf(
                    Triple(0.08f, 0.07f, 2.4f), Triple(0.18f, 0.13f, 1.5f), Triple(0.84f, 0.08f, 2.8f),
                    Triple(0.92f, 0.16f, 1.8f), Triple(0.06f, 0.28f, 1.6f), Triple(0.94f, 0.31f, 2.5f),
                    Triple(0.12f, 0.44f, 2.2f), Triple(0.89f, 0.47f, 1.5f), Triple(0.05f, 0.65f, 2.0f),
                    Triple(0.95f, 0.68f, 2.2f), Triple(0.14f, 0.85f, 1.7f), Triple(0.88f, 0.89f, 2.4f),
                    Triple(0.28f, 0.05f, 1.4f), Triple(0.72f, 0.05f, 1.8f), Triple(0.50f, 0.03f, 2.0f)
                )
                // Constellation whisper lines on left & right flanks
                val c1 = Offset(size.width * 0.08f, size.height * 0.07f)
                val c2 = Offset(size.width * 0.18f, size.height * 0.13f)
                val c3 = Offset(size.width * 0.06f, size.height * 0.28f)
                drawLine(Color.White.copy(alpha = 0.14f), c1, c2, strokeWidth = 1f)
                drawLine(Color.White.copy(alpha = 0.12f), c2, c3, strokeWidth = 1f)

                stars.forEachIndexed { i, (fx, fy, r) ->
                    val pulse = 0.55f + 0.45f * sin(animPhase * 1.4f + i * 1.3f)
                    val cx = size.width * fx
                    val cy = size.height * fy
                    val col = if (i % 3 == 0) secondary else Color.White
                    drawCircle(col.copy(alpha = 0.25f * pulse), r * 2.5f, Offset(cx, cy))
                    drawCircle(col.copy(alpha = 0.85f * pulse), r, Offset(cx, cy))
                    if (r >= 2.2f) {
                        val arm = r * 3.2f
                        drawLine(col.copy(alpha = 0.65f * pulse), Offset(cx - arm, cy), Offset(cx + arm, cy), 1.1f)
                        drawLine(col.copy(alpha = 0.65f * pulse), Offset(cx, cy - arm), Offset(cx, cy + arm), 1.1f)
                    }
                }
            }
            "MATRIX_RAIN" -> {
                // Subtle cascading phosphor code columns along chassis flanks
                val cols = 14
                for (c in 0 until cols) {
                    val fx = (c + 0.5f) / cols
                    val x = fx * size.width
                    val phase = (animPhase * 0.18f + c * 0.37f) % 1f
                    val headY = phase * size.height
                    for (seg in 0..7) {
                        val sy = headY - seg * 16f
                        if (sy in 0f..size.height) {
                            val a = ((1f - seg / 8f) * 0.18f).coerceAtLeast(0.02f)
                            drawRoundRect(
                                color = primary.copy(alpha = a),
                                topLeft = Offset(x - 2f, sy),
                                size = Size(4f, 9f),
                                cornerRadius = CornerRadius(1.5f, 1.5f)
                            )
                        }
                    }
                }
            }
            "INDUSTRIAL_CONDUITS" -> {
                // Brushed dark armor plate + glowing vertical energy conduits on left/right rails
                val railInset = 5.5f
                val pulse = 0.65f + 0.35f * sin(animPhase * 2.2f)
                listOf(railInset, size.width - railInset).forEach { rx ->
                    // Metal pipe casing
                    drawLine(Color(0xFF1A1D1E), Offset(rx, size.height * 0.08f), Offset(rx, size.height * 0.92f), strokeWidth = 7f, cap = StrokeCap.Round)
                    // Glowing energy core
                    drawLine(primary.copy(alpha = 0.35f * pulse), Offset(rx, size.height * 0.10f), Offset(rx, size.height * 0.90f), strokeWidth = 5f, cap = StrokeCap.Round)
                    drawLine(primary.copy(alpha = 0.85f * pulse), Offset(rx, size.height * 0.10f), Offset(rx, size.height * 0.90f), strokeWidth = 2f, cap = StrokeCap.Round)
                    // Pipe clamps
                    listOf(0.18f, 0.42f, 0.66f, 0.84f).forEach { fy ->
                        drawRoundRect(
                            color = Color(0xFF3E4347),
                            topLeft = Offset(rx - 5f, size.height * fy - 4f),
                            size = Size(10f, 8f),
                            cornerRadius = CornerRadius(2f, 2f)
                        )
                    }
                }
            }
            "PASTEL_CLOUDS" -> {
                // Soft dreamy pastel clouds in top & bottom corners + subtle sparkles
                val cloudCol = if (isLight) Color.White.copy(alpha = 0.55f) else secondary.copy(alpha = 0.14f)
                val centers = listOf(
                    Offset(size.width * 0.08f, size.height * 0.06f) to 28f,
                    Offset(size.width * 0.92f, size.height * 0.08f) to 32f,
                    Offset(size.width * 0.10f, size.height * 0.94f) to 34f,
                    Offset(size.width * 0.90f, size.height * 0.92f) to 30f
                )
                centers.forEach { (pt, r) ->
                    drawCircle(cloudCol, r, pt)
                    drawCircle(cloudCol, r * 0.72f, Offset(pt.x - r * 0.65f, pt.y + r * 0.18f))
                    drawCircle(cloudCol, r * 0.72f, Offset(pt.x + r * 0.65f, pt.y + r * 0.18f))
                }
                // Soft iridescent top wash
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            primary.copy(alpha = 0.08f),
                            Color.Transparent,
                            secondary.copy(alpha = 0.10f)
                        ),
                        start = Offset(0f, 0f),
                        end = Offset(size.width, size.height)
                    )
                )
            }
        }
    }
}
