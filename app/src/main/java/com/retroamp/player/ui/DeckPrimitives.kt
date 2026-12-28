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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput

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
 * Procedural surface texture overlay for BLUEPRINT_V2 decks.
 * Adds tactile hardware grain, weave, wood, acrylic gloss, or CRT scanlines
 * without shipping large raster background bitmaps.
 */
@Composable
fun DeckSurfaceTextureOverlay(
    textureOverlay: String,
    isLight: Boolean,
    modifier: Modifier = Modifier
) {
    val mode = textureOverlay.trim().uppercase()
    if (mode.isBlank() || mode == "NONE") return
    Canvas(modifier = modifier.fillMaxSize()) {
        val tint = if (isLight) Color.Black else Color.White
        when (mode) {
            "BRUSHED_METAL" -> {
                val step = 5f
                var y = 0f
                var row = 0
                while (y < size.height) {
                    val alpha = if (row % 2 == 0) 0.04f else 0.015f
                    drawLine(tint.copy(alpha = alpha), Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                    y += step
                    row++
                }
            }
            "CARBON_WEAVE" -> {
                val step = 14f
                var x = -size.height
                while (x < size.width + size.height) {
                    drawLine(
                        tint.copy(alpha = 0.045f),
                        Offset(x, 0f),
                        Offset(x + size.height, size.height),
                        strokeWidth = 2f
                    )
                    drawLine(
                        tint.copy(alpha = 0.025f),
                        Offset(x + size.height, 0f),
                        Offset(x, size.height),
                        strokeWidth = 1.5f
                    )
                    x += step
                }
            }
            "WOOD_GRAIN" -> {
                val step = 11f
                var y = 0f
                var idx = 0
                while (y < size.height) {
                    val alpha = when (idx % 3) {
                        0 -> 0.055f
                        1 -> 0.025f
                        else -> 0.038f
                    }
                    drawLine(Color(0xFF3E2212).copy(alpha = alpha), Offset(0f, y), Offset(size.width, y + (idx % 5 - 2) * 1.4f), strokeWidth = 2.2f)
                    y += step
                    idx++
                }
            }
            "ACRYLIC_GLOSS" -> {
                drawLine(
                    Color.White.copy(alpha = if (isLight) 0.22f else 0.08f),
                    Offset(0f, size.height * 0.08f),
                    Offset(size.width, size.height * 0.02f),
                    strokeWidth = size.height * 0.14f
                )
            }
            "CRT_SCANLINES" -> {
                val step = 4f
                var y = 0f
                while (y < size.height) {
                    drawLine(Color.Black.copy(alpha = if (isLight) 0.04f else 0.11f), Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                    y += step
                }
            }
        }
    }
}
