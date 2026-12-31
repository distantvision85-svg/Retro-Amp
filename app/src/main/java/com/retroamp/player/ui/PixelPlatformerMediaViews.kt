package com.retroamp.player.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.Player
import androidx.media3.ui.PlayerView
import com.retroamp.player.data.PixelPlatformerPanelLogic
import com.retroamp.player.data.PixelVisMode
import com.retroamp.player.data.Track
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

// ============================================================================
// 06_vis_expanded: VISUALIZER_EXPANDED (Stone Frame + Mode Pills + Mini-Player)
// ============================================================================

@Composable
internal fun PixelVisualizerExpandedView(
    trackTitle: String,
    isPlaying: Boolean,
    progress: Float,
    visState: UnifiedVisualizerState,
    pal: PixelPalette,
    onSelectVisPreset: (Int) -> Unit,
    onPrevVisPreset: () -> Unit,
    onCycleVisPreset: () -> Unit,
    onEnterFullscreen: () -> Unit,
    onSeekFraction: (Float) -> Unit,
    onPrev: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        PixelStonePanelFrame(pal = pal, modifier = Modifier.fillMaxWidth().weight(1f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val safePreset = visState.presetIndex.coerceIn(0, VIS_PRESET_NAMES.lastIndex)
                val presetTitle = VIS_PRESET_NAMES[safePreset]
                Text(
                    text = presetTitle,
                    color = pal.frameHighlight,
                    fontFamily = PixelArcadeFont,
                    fontWeight = FontWeight.Black,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PixelRailChip("<", pal, onPrevVisPreset)
                    PixelRailChip(">", pal, onCycleVisPreset)
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(Brush.verticalGradient(listOf(pal.frameHighlight, pal.framePrimary)))
                            .border(1.8.dp, Color.White, RoundedCornerShape(4.dp))
                            .clickable { onEnterFullscreen() },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "⤢",
                            color = Color(0xFF3A1E04),
                            fontWeight = FontWeight.Black,
                            fontSize = 13.sp
                        )
                    }
                }
            }

            // Quick-select pills: 16-Bit BARS | WAVE | TUBES + cycle all 21 global presets
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                val quickPresets = listOf(
                    "BARS" to VIS_PRESET_16BIT_BARS,
                    "WAVE" to VIS_PRESET_16BIT_WAVE,
                    "PIPES" to VIS_PRESET_16BIT_PIPES
                )
                quickPresets.forEach { (lbl, presetId) ->
                    val active = visState.presetIndex == presetId
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(4.dp))
                            .background(
                                if (active) Brush.verticalGradient(listOf(pal.frameHighlight, pal.framePrimary))
                                else Brush.verticalGradient(listOf(Color(0xFF284A73), pal.panelBgDeep))
                            )
                            .border(1.5.dp, if (active) Color.White else pal.framePrimary, RoundedCornerShape(4.dp))
                            .clickable { onSelectVisPreset(presetId) }
                            .padding(vertical = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = lbl,
                            color = if (active) Color(0xFF3A1E04) else pal.textBright,
                            fontFamily = PixelArcadeFont,
                            fontWeight = FontWeight.Black,
                            fontSize = 9.sp
                        )
                    }
                }
            }

            // Unified Global Ultra-Amp Visualizer Engine (renders 16-Bit OR any of the 18 OpenGL presets!)
            UltraAmpGlVisualizer(
                isPlaying = isPlaying,
                visState = visState,
                enableClick = true,
                onTap = onCycleVisPreset,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(5.dp))
                    .background(pal.panelBgDeep)
            )
        }

        PixelMiniPlayerBar(
            trackTitle = trackTitle,
            isPlaying = isPlaying,
            progress = progress,
            pal = pal,
            onSeekFraction = onSeekFraction,
            onPrev = onPrev,
            onPlayPause = onPlayPause,
            onNext = onNext
        )
    }
}

// ============================================================================
// 07_vis_fullscreen: VISUALIZER_FULLSCREEN (Edge-to-Edge + Auto-Hiding HUD)
// ============================================================================

@Composable
internal fun PixelVisualizerFullscreenView(
    bpm: Int,
    trackTitle: String,
    isPlaying: Boolean,
    progress: Float,
    liveBands: List<Float>,
    animPhase: Float,
    visMode: PixelVisMode,
    pal: PixelPalette,
    onCycleVisMode: () -> Unit,
    onExitFullscreen: () -> Unit,
    onSeekFraction: (Float) -> Unit,
    onPrev: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit
) {
    var hudVisible by remember { mutableStateOf(true) }
    var lastInteractionMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(hudVisible, isPlaying, lastInteractionMs) {
        if (hudVisible && isPlaying) {
            delay(3500L)
            val idleSec = (System.currentTimeMillis() - lastInteractionMs) / 1000f
            if (PixelPlatformerPanelLogic.shouldAutoHideHud(isPlaying, idleSec)) {
                hudVisible = false
            }
        }
    }

    fun bumpHud() {
        lastInteractionMs = System.currentTimeMillis()
        hudVisible = true
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A192F))
            .pointerInput(Unit) {
                detectTapGestures {
                    if (hudVisible) {
                        hudVisible = false
                    } else {
                        bumpHud()
                    }
                }
            }
    ) {
        PixelSpectrumStageCanvas(
            liveBands = liveBands,
            animPhase = animPhase,
            visMode = visMode,
            columnCount = 14,
            showStarbursts = true,
            showBgWavesInBars = false,
            pal = pal,
            modifier = Modifier.fillMaxSize()
        )

        // Top Auto-Hiding HUD Bar
        AnimatedVisibility(
            visible = hudVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .systemBarsPadding()
                .padding(horizontal = 8.dp, vertical = 6.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0xD9112238))
                    .border(2.dp, pal.framePrimary, RoundedCornerShape(6.dp))
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color(0xFF8B1D2C))
                        .border(1.5.dp, pal.frameHighlight, RoundedCornerShape(4.dp))
                        .padding(horizontal = 6.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "$bpm BPM",
                        color = pal.frameHighlight,
                        fontFamily = PixelArcadeFont,
                        fontWeight = FontWeight.Black,
                        fontSize = 10.sp
                    )
                }
                Text(
                    text = "ULTRA-AMP",
                    color = pal.frameHighlight,
                    fontFamily = PixelArcadeFont,
                    fontWeight = FontWeight.Black,
                    fontSize = 16.sp
                )
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                    PixelRailChip("MODE: ${visMode.label}", pal) {
                        bumpHud()
                        onCycleVisMode()
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(5.dp))
                            .background(Brush.verticalGradient(listOf(pal.frameHighlight, pal.framePrimary)))
                            .border(1.8.dp, Color.White, RoundedCornerShape(5.dp))
                            .clickable { onExitFullscreen() }
                            .padding(horizontal = 8.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = "EXIT",
                            color = Color(0xFF3A1E04),
                            fontFamily = PixelArcadeFont,
                            fontWeight = FontWeight.Black,
                            fontSize = 10.sp
                        )
                    }
                }
            }
        }

        // Bottom Auto-Hiding Mini-Player HUD Bar
        AnimatedVisibility(
            visible = hudVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .systemBarsPadding()
                .padding(horizontal = 8.dp, vertical = 8.dp)
        ) {
            PixelMiniPlayerBar(
                trackTitle = trackTitle,
                isPlaying = isPlaying,
                progress = progress,
                pal = pal,
                onSeekFraction = {
                    bumpHud()
                    onSeekFraction(it)
                },
                onPrev = {
                    bumpHud()
                    onPrev()
                },
                onPlayPause = {
                    bumpHud()
                    onPlayPause()
                },
                onNext = {
                    bumpHud()
                    onNext()
                }
            )
        }
    }
}

// ============================================================================
// 08_video_expanded: VIDEO_EXPANDED (Media3 + 16-Bit Concert Fallback + -10/+10)
// ============================================================================

@Composable
internal fun PixelVideoExpandedView(
    activeTrack: Track?,
    player: Player?,
    isPlaying: Boolean,
    positionMs: Long,
    durationMs: Long,
    progress: Float,
    bassEnergy: Float,
    animPhase: Float,
    pal: PixelPalette,
    onEnterFullscreen: () -> Unit,
    onSeekMs: (Long) -> Unit,
    onPrev: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    val safeDuration = durationMs.coerceAtLeast(1L)
    val trackTitle = activeTrack?.title?.uppercase()?.let { "$it (VIDEO)" } ?: "01 ARCADE GROOVE (VIDEO)"

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        PixelStonePanelFrame(pal = pal, modifier = Modifier.fillMaxWidth().weight(1f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "VIDEO",
                        color = pal.frameHighlight,
                        fontFamily = PixelArcadeFont,
                        fontWeight = FontWeight.Black,
                        fontSize = 16.sp
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(Brush.verticalGradient(listOf(pal.frameHighlight, pal.framePrimary)))
                            .border(1.5.dp, Color.White, RoundedCornerShape(4.dp))
                            .padding(horizontal = 5.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = "HD",
                            color = Color(0xFF3A1E04),
                            fontFamily = PixelArcadeFont,
                            fontWeight = FontWeight.Black,
                            fontSize = 10.sp
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Brush.verticalGradient(listOf(pal.frameHighlight, pal.framePrimary)))
                        .border(1.8.dp, Color.White, RoundedCornerShape(4.dp))
                        .clickable { onEnterFullscreen() },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "⤢",
                        color = Color(0xFF3A1E04),
                        fontWeight = FontWeight.Black,
                        fontSize = 14.sp
                    )
                }
            }

            PixelVideoViewportBox(
                activeTrack = activeTrack,
                player = player,
                isPlaying = isPlaying,
                bassEnergy = bassEnergy,
                animPhase = animPhase,
                pal = pal,
                onTapViewport = onPlayPause,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(5.dp))
                    .background(Color(0xFF0B1426))
            )
        }

        PixelTrackScrubberPanel(
            trackTitle = trackTitle,
            isFavorite = activeTrack?.isFavorite == true,
            positionMs = positionMs,
            durationMs = safeDuration,
            progress = progress,
            pal = pal,
            onSeekFraction = { frac, _ ->
                onSeekMs((frac.coerceIn(0f, 1f) * safeDuration).toLong())
            }
        )

        // 5-button Video Transport: BACK 10S | PREV | PLAY/PAUSE | NEXT | FWD 10S
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(pal.panelBg)
                .border(2.5.dp, pal.framePrimary, RoundedCornerShape(8.dp))
                .padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PixelVideoTransportButton("⏪", "BACK 10S", false, pal, Modifier.weight(1f)) {
                onSeekMs(PixelPlatformerPanelLogic.seekRelativeMs(positionMs, safeDuration, -10_000L))
            }
            PixelVideoTransportButton("⏮", "PREV", false, pal, Modifier.weight(1f), onPrev)
            PixelVideoTransportButton(
                symbol = if (isPlaying) "⏸" else "▶",
                label = if (isPlaying) "PAUSE" else "PLAY",
                isPrimary = true,
                pal = pal,
                modifier = Modifier.weight(1.25f),
                onClick = onPlayPause
            )
            PixelVideoTransportButton("⏭", "NEXT", false, pal, Modifier.weight(1f), onNext)
            PixelVideoTransportButton("⏩", "FWD 10S", false, pal, Modifier.weight(1f)) {
                onSeekMs(PixelPlatformerPanelLogic.seekRelativeMs(positionMs, safeDuration, 10_000L))
            }
        }
    }
}

// ============================================================================
// 09_video_fullscreen: VIDEO_FULLSCREEN (Auto-Hiding HUD + VIS Switch + Volume)
// ============================================================================

@Composable
internal fun PixelVideoFullscreenView(
    bpm: Int,
    activeTrack: Track?,
    player: Player?,
    isPlaying: Boolean,
    positionMs: Long,
    durationMs: Long,
    progress: Float,
    volume: Float,
    bassEnergy: Float,
    animPhase: Float,
    pal: PixelPalette,
    onSwitchToVisFullscreen: () -> Unit,
    onExitFullscreen: () -> Unit,
    onSeekMs: (Long) -> Unit,
    onVolumeChange: (Float) -> Unit,
    onPrev: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit
) {
    val safeDuration = durationMs.coerceAtLeast(1L)
    var hudVisible by remember { mutableStateOf(true) }
    var lastInteractionMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(hudVisible, isPlaying, lastInteractionMs) {
        if (hudVisible && isPlaying) {
            delay(3500L)
            val idleSec = (System.currentTimeMillis() - lastInteractionMs) / 1000f
            if (PixelPlatformerPanelLogic.shouldAutoHideHud(isPlaying, idleSec)) {
                hudVisible = false
            }
        }
    }

    fun bumpHud() {
        lastInteractionMs = System.currentTimeMillis()
        hudVisible = true
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF070E1C))
            .pointerInput(Unit) {
                detectTapGestures {
                    if (hudVisible) hudVisible = false else bumpHud()
                }
            }
    ) {
        PixelVideoViewportBox(
            activeTrack = activeTrack,
            player = player,
            isPlaying = isPlaying,
            bassEnergy = bassEnergy,
            animPhase = animPhase,
            pal = pal,
            onTapViewport = {
                if (hudVisible) hudVisible = false else bumpHud()
            },
            showCenterPlayGlyph = !isPlaying && hudVisible,
            modifier = Modifier.fillMaxSize()
        )

        // Top Auto-Hiding HUD Bar: BPM | Track Title | VIS Quick-Switch | EXIT
        AnimatedVisibility(
            visible = hudVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .systemBarsPadding()
                .padding(horizontal = 8.dp, vertical = 6.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0xD9112238))
                    .border(2.dp, pal.framePrimary, RoundedCornerShape(6.dp))
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color(0xFF8B1D2C))
                        .border(1.5.dp, pal.frameHighlight, RoundedCornerShape(4.dp))
                        .padding(horizontal = 6.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "$bpm BPM",
                        color = pal.frameHighlight,
                        fontFamily = PixelArcadeFont,
                        fontWeight = FontWeight.Black,
                        fontSize = 10.sp
                    )
                }
                Text(
                    text = activeTrack?.title?.uppercase() ?: "01 ARCADE GROOVE",
                    color = pal.frameHighlight,
                    fontFamily = PixelArcadeFont,
                    fontWeight = FontWeight.Black,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).basicMarquee()
                )
                PixelRailChip("VIS", pal) { onSwitchToVisFullscreen() }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(5.dp))
                        .background(Brush.verticalGradient(listOf(pal.frameHighlight, pal.framePrimary)))
                        .border(1.8.dp, Color.White, RoundedCornerShape(5.dp))
                        .clickable { onExitFullscreen() }
                        .padding(horizontal = 9.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = "EXIT",
                        color = Color(0xFF3A1E04),
                        fontFamily = PixelArcadeFont,
                        fontWeight = FontWeight.Black,
                        fontSize = 10.sp
                    )
                }
            }
        }

        // Bottom Auto-Hiding HUD Bar: Grassy Scrubber + Transport + Volume Slider
        AnimatedVisibility(
            visible = hudVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .systemBarsPadding()
                .padding(horizontal = 8.dp, vertical = 8.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xD9112238))
                    .border(2.dp, pal.framePrimary, RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Grassy Scrubber
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(22.dp)
                        .pointerInput(safeDuration) {
                            detectTapGestures { pos ->
                                bumpHud()
                                val f = (pos.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                onSeekMs((f * safeDuration).toLong())
                            }
                        }
                        .pointerInput(safeDuration) {
                            detectHorizontalDragGestures { change, _ ->
                                bumpHud()
                                val f = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                onSeekMs((f * safeDuration).toLong())
                            }
                        }
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val barH = 9.dp.toPx()
                        val cy = size.height * 0.5f
                        drawRoundRect(
                            color = Color(0xFF0A1626),
                            topLeft = Offset(0f, cy - barH * 0.5f),
                            size = Size(size.width, barH),
                            cornerRadius = CornerRadius(4f, 4f)
                        )
                        val fillW = (size.width * progress.coerceIn(0f, 1f)).coerceAtLeast(0f)
                        if (fillW > 2f) {
                            drawRoundRect(
                                color = Color(0xFF47B84F),
                                topLeft = Offset(0f, cy - barH * 0.5f),
                                size = Size(fillW, barH * 0.55f),
                                cornerRadius = CornerRadius(4f, 4f)
                            )
                            drawRect(
                                color = Color(0xFF8E6334),
                                topLeft = Offset(0f, cy + barH * 0.05f),
                                size = Size(fillW, barH * 0.45f)
                            )
                        }
                        val orbX = fillW.coerceIn(8.dp.toPx(), (size.width - 8.dp.toPx()).coerceAtLeast(8.dp.toPx()))
                        drawCircle(pal.frameShadow, 8.dp.toPx(), Offset(orbX, cy))
                        drawCircle(pal.frameHighlight, 6.dp.toPx(), Offset(orbX, cy))
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(formatPixelTime(positionMs), color = pal.textBright, fontFamily = PixelArcadeFont, fontSize = 10.sp)
                    Text(formatPixelTime(safeDuration), color = pal.textBright, fontFamily = PixelArcadeFont, fontSize = 10.sp)
                }

                // 5-button transport + compact volume slider
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PixelVideoTransportButton("⏮", "PREV", false, pal, Modifier.weight(1f)) {
                        bumpHud(); onPrev()
                    }
                    PixelVideoTransportButton("⏪", "-10S", false, pal, Modifier.weight(1f)) {
                        bumpHud(); onSeekMs(PixelPlatformerPanelLogic.seekRelativeMs(positionMs, safeDuration, -10_000L))
                    }
                    PixelVideoTransportButton(
                        symbol = if (isPlaying) "⏸" else "▶",
                        label = if (isPlaying) "PAUSE" else "PLAY",
                        isPrimary = true,
                        pal = pal,
                        modifier = Modifier.weight(1.25f)
                    ) {
                        bumpHud(); onPlayPause()
                    }
                    PixelVideoTransportButton("⏩", "+10S", false, pal, Modifier.weight(1f)) {
                        bumpHud(); onSeekMs(PixelPlatformerPanelLogic.seekRelativeMs(positionMs, safeDuration, 10_000L))
                    }
                    PixelVideoTransportButton("⏭", "NEXT", false, pal, Modifier.weight(1f)) {
                        bumpHud(); onNext()
                    }
                }

                // Volume Slider Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("🔊", fontSize = 13.sp)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(20.dp)
                            .pointerInput(Unit) {
                                detectTapGestures { pos ->
                                    bumpHud()
                                    onVolumeChange((pos.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f))
                                }
                            }
                            .pointerInput(Unit) {
                                detectHorizontalDragGestures { change, _ ->
                                    bumpHud()
                                    onVolumeChange((change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f))
                                }
                            }
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val cy = size.height * 0.5f
                            drawLine(Color(0xFF334155), Offset(4f, cy), Offset(size.width - 4f, cy), 5f)
                            val vx = 4f + (size.width - 8f) * volume.coerceIn(0f, 1f)
                            drawLine(pal.framePrimary, Offset(4f, cy), Offset(vx, cy), 5f)
                            drawCircle(pal.frameShadow, 6.dp.toPx(), Offset(vx, cy))
                            drawCircle(pal.frameHighlight, 4.5.dp.toPx(), Offset(vx, cy))
                        }
                    }
                    Text(
                        text = "${(volume * 100f).roundToInt()}%",
                        color = pal.frameHighlight,
                        fontFamily = PixelArcadeFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp
                    )
                }
            }
        }
    }
}

// ============================================================================
// SHARED VISUALIZER, VIDEO SURFACE & 16-BIT ARCADE CONCERT STAGE COMPONENTS
// ============================================================================

@Composable
private fun PixelMiniPlayerBar(
    trackTitle: String,
    isPlaying: Boolean,
    progress: Float,
    pal: PixelPalette,
    onSeekFraction: (Float) -> Unit,
    onPrev: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xE61B3554))
            .border(2.dp, pal.framePrimary, RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = trackTitle,
                color = pal.frameHighlight,
                fontFamily = PixelArcadeFont,
                fontWeight = FontWeight.Black,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.basicMarquee()
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(14.dp)
                    .pointerInput(Unit) {
                        detectTapGestures { pos ->
                            onSeekFraction((pos.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f))
                        }
                    }
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cy = size.height * 0.5f
                    drawRoundRect(Color(0xFF0E1D30), Offset(0f, cy - 3f), Size(size.width, 6f), CornerRadius(3f, 3f))
                    val fw = size.width * progress.coerceIn(0f, 1f)
                    drawRoundRect(pal.accentToggleOn, Offset(0f, cy - 3f), Size(fw, 6f), CornerRadius(3f, 3f))
                    drawCircle(pal.frameHighlight, 5.dp.toPx(), Offset(fw.coerceIn(5.dp.toPx(), (size.width - 5.dp.toPx()).coerceAtLeast(5.dp.toPx())), cy))
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            PixelMiniIconBtn("⏮", false, pal, onPrev)
            PixelMiniIconBtn(if (isPlaying) "⏸" else "▶", true, pal, onPlayPause)
            PixelMiniIconBtn("⏭", false, pal, onNext)
        }
    }
}

@Composable
private fun PixelMiniIconBtn(
    symbol: String,
    highlighted: Boolean,
    pal: PixelPalette,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(RoundedCornerShape(5.dp))
            .background(
                if (highlighted) Brush.verticalGradient(listOf(pal.frameHighlight, pal.framePrimary))
                else Brush.verticalGradient(listOf(Color(0xFF284A73), pal.panelBgDeep))
            )
            .border(1.5.dp, if (highlighted) Color.White else pal.framePrimary, RoundedCornerShape(5.dp))
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = symbol,
            color = if (highlighted) Color(0xFF3A1E04) else pal.frameHighlight,
            fontSize = 13.sp,
            fontWeight = FontWeight.Black
        )
    }
}

@Composable
private fun PixelVideoTransportButton(
    symbol: String,
    label: String,
    isPrimary: Boolean,
    pal: PixelPalette,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .height(if (isPrimary) 54.dp else 48.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(
                if (isPrimary) Brush.verticalGradient(listOf(pal.frameHighlight, pal.framePrimary))
                else Brush.verticalGradient(listOf(Color(0xFF284A73), pal.panelBgDeep))
            )
            .border(
                width = if (isPrimary) 2.2.dp else 1.8.dp,
                color = if (isPrimary) Color.White else pal.framePrimary,
                shape = RoundedCornerShape(6.dp)
            )
            .clickable { onClick() },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = symbol,
            color = if (isPrimary) Color(0xFF3A1E04) else pal.frameHighlight,
            fontSize = if (isPrimary) 20.sp else 15.sp,
            fontWeight = FontWeight.Black
        )
        Text(
            text = label,
            color = if (isPrimary) Color(0xFF3A1E04) else pal.textBright,
            fontFamily = PixelArcadeFont,
            fontWeight = FontWeight.Black,
            fontSize = 8.sp,
            maxLines = 1
        )
    }
}

@Composable
internal fun PixelSpectrumStageCanvas(
    liveBands: List<Float>,
    animPhase: Float,
    visMode: PixelVisMode,
    columnCount: Int,
    showStarbursts: Boolean,
    showBgWavesInBars: Boolean,
    pal: PixelPalette,
    modifier: Modifier = Modifier
) {
    val peaks = remember(columnCount) { mutableStateListOf<Float>().apply { repeat(columnCount) { add(0.18f) } } }
    LaunchedEffect(liveBands.toList(), columnCount) {
        for (i in 0 until columnCount) {
            val srcIdx = ((i.toFloat() / columnCount) * 14f).toInt().coerceIn(0, 15)
            val v = liveBands.getOrElse(srcIdx) { 0.1f }.coerceIn(0.08f, 1f)
            if (v >= peaks[i]) peaks[i] = v else peaks[i] = (peaks[i] - 0.022f).coerceAtLeast(v)
        }
    }

    Canvas(modifier = modifier) {
        val grassH = 22.dp.toPx()
        val visH = (size.height - grassH).coerceAtLeast(40f)

        // Deep arcade night sky gradient + diagonal spotlight rays
        drawRect(
            brush = Brush.verticalGradient(listOf(Color(0xFF0A1628), Color(0xFF162C4A))),
            size = Size(size.width, visH)
        )
        if (showStarbursts) {
            val rayPath = Path().apply {
                moveTo(size.width * 0.15f, 0f)
                lineTo(size.width * 0.35f, 0f)
                lineTo(size.width * 0.72f, visH)
                lineTo(size.width * 0.42f, visH)
                close()
            }
            drawPath(rayPath, Color(0x14FFE07D))
        }

        // Twinkling pixel stars
        val starCoords = listOf(
            0.09f to 0.12f, 0.24f to 0.08f, 0.41f to 0.17f, 0.58f to 0.11f,
            0.73f to 0.07f, 0.88f to 0.19f, 0.16f to 0.28f, 0.67f to 0.25f
        )
        starCoords.forEachIndexed { idx, (sx, sy) ->
            val tw = 0.55f + 0.45f * sin(animPhase * 1.6f + idx)
            drawRect(
                color = Color(0xFFE0F2FE).copy(alpha = tw),
                topLeft = Offset(size.width * sx, visH * sy),
                size = Size(4f, 4f)
            )
        }

        // Optional dual cyan/magenta pixel wave backdrop in BARS mode (matches 06_vis_expanded)
        if (visMode == PixelVisMode.BARS && showBgWavesInBars) {
            val steps = 42
            val dx = size.width / steps
            for (s in 0 until steps) {
                val t = s.toFloat() / steps
                val b = liveBands.getOrElse((t * 12).toInt()) { 0.25f }
                val y1 = visH * 0.44f + sin(t * 13f + animPhase * 1.3f) * visH * 0.14f * (0.5f + b)
                val y2 = visH * 0.48f + cos(t * 10f - animPhase * 1.1f) * visH * 0.11f * (0.5f + b)
                drawRect(Color(0x9938BDF8), Offset(s * dx, y1), Size(dx * 0.9f, 4f))
                drawRect(Color(0x99F472B6), Offset(s * dx, y2), Size(dx * 0.9f, 4f))
            }
        }

        when (visMode) {
            PixelVisMode.BARS -> {
                val pitch = size.width / columnCount
                val bw = pitch * 0.72f
                val segCount = 24
                val segH = (visH * 0.86f) / segCount
                for (i in 0 until columnCount) {
                    val srcIdx = ((i.toFloat() / columnCount) * 14f).toInt().coerceIn(0, 15)
                    val lvl = liveBands.getOrElse(srcIdx) { 0.12f }.coerceIn(0.08f, 1f)
                    val segs = (lvl * segCount).roundToInt().coerceIn(1, segCount)
                    val x = i * pitch + (pitch - bw) * 0.5f
                    for (s in 0 until segs) {
                        val col = when {
                            s >= (segCount * 0.72f).toInt() -> Color(0xFFE843B8)
                            s >= (segCount * 0.36f).toInt() -> pal.frameHighlight
                            else -> pal.accentToggleOn
                        }
                        drawRect(
                            color = col,
                            topLeft = Offset(x, visH - (s + 1) * segH),
                            size = Size(bw, segH * 0.76f)
                        )
                    }
                    val peakSeg = (peaks[i] * segCount).roundToInt().coerceIn(segs, segCount)
                    val py = (visH - (peakSeg + 1) * segH).coerceAtLeast(4f)
                    drawRect(Color(0xFFFF55D8), Offset(x, py), Size(bw, segH * 0.7f))
                    if (showStarbursts && lvl > 0.65f) {
                        drawRect(pal.frameHighlight, Offset(x + bw * 0.5f - 2f, (py - 10f).coerceAtLeast(2f)), Size(4f, 4f))
                    }
                }
            }

            PixelVisMode.WAVE -> {
                val steps = 56
                val dx = size.width / steps
                for (s in 0 until steps) {
                    val t = s.toFloat() / steps
                    val b = liveBands.getOrElse((t * 14).toInt()) { 0.25f }
                    val y1 = visH * 0.45f + sin(t * 14f + animPhase * 1.5f) * visH * 0.30f * (0.4f + b)
                    val y2 = visH * 0.55f + cos(t * 10f - animPhase * 1.2f) * visH * 0.26f * (0.4f + b)
                    val y3 = visH * 0.50f + sin(t * 7f + animPhase * 0.9f) * visH * 0.20f * (0.4f + b)
                    drawRect(Color(0xFF38BDF8), Offset(s * dx, y1), Size(dx * 0.9f, 6f))
                    drawRect(Color(0xFFF472B6), Offset(s * dx, y2), Size(dx * 0.9f, 6f))
                    drawRect(pal.frameHighlight, Offset(s * dx, y3), Size(dx * 0.9f, 5f))
                }
            }

            PixelVisMode.TUBES -> {
                val pipes = 7
                val pitch = size.width / pipes
                val pw = pitch * 0.60f
                for (i in 0 until pipes) {
                    val lvl = liveBands.getOrElse(i * 2) { 0.16f }.coerceIn(0.16f, 1f)
                    val ph = (visH * 0.72f * lvl).coerceAtLeast(28f)
                    val x = i * pitch + (pitch - pw) * 0.5f
                    val y = visH - ph
                    // Popping pixel flower head on strong peaks
                    if (lvl > 0.52f) {
                        val fy = y - 16.dp.toPx() * ((lvl - 0.52f) / 0.48f).coerceIn(0.2f, 1f)
                        drawCircle(Color(0xFFE84393), pw * 0.34f, Offset(x + pw * 0.5f, fy))
                        drawCircle(Color.White, pw * 0.10f, Offset(x + pw * 0.36f, fy - 3f))
                    }
                    drawRect(Color(0xFF1F7A2E), Offset(x, y + 10f), Size(pw, ph - 10f))
                    drawRect(Color(0xFF47B84F), Offset(x + 4f, y + 10f), Size(pw * 0.52f, ph - 10f))
                    drawRect(Color(0xFF2FA33D), Offset(x - 4f, y), Size(pw + 8f, 12f))
                    drawRect(Color(0xFF86EFAC), Offset(x, y + 2f), Size(pw * 0.38f, 5f))
                }
            }
        }

        // Checkered emerald grass floor
        val tile = 10.dp.toPx()
        val cols = (size.width / tile).toInt() + 1
        for (c in 0 until cols) {
            val x = c * tile
            drawRect(if (c % 2 == 0) Color(0xFF56C94F) else Color(0xFF3CA33B), Offset(x, visH), Size(tile, grassH * 0.5f))
            drawRect(if (c % 2 == 0) Color(0xFF267D2C) else Color(0xFF1B5E20), Offset(x, visH + grassH * 0.5f), Size(tile, grassH * 0.5f))
        }
    }
}

@Composable
private fun PixelVideoViewportBox(
    activeTrack: Track?,
    player: Player?,
    isPlaying: Boolean,
    bassEnergy: Float,
    animPhase: Float,
    pal: PixelPalette,
    onTapViewport: () -> Unit,
    showCenterPlayGlyph: Boolean = !isPlaying,
    modifier: Modifier = Modifier
) {
    val hasLiveVideo = activeTrack?.isVideo == true && player != null
    Box(
        modifier = modifier.clickable { onTapViewport() },
        contentAlignment = Alignment.Center
    ) {
        if (hasLiveVideo && player != null) {
            var playerViewRef by remember { mutableStateOf<PlayerView?>(null) }
            DisposableEffect(player) {
                onDispose {
                    playerViewRef?.player = null
                }
            }
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        useController = false
                        this.player = player
                        playerViewRef = this
                    }
                },
                update = { view ->
                    if (view.player !== player) view.player = player
                },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            // Animated 60fps 16-bit Pixel Arcade Concert Stage fallback (matches 08/09 concept art)
            PixelArcadeConcertCanvas(
                isPlaying = isPlaying,
                bassEnergy = bassEnergy,
                animPhase = animPhase,
                pal = pal,
                modifier = Modifier.fillMaxSize()
            )
        }

        if (showCenterPlayGlyph) {
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .clip(CircleShape)
                    .background(Color(0x99112238))
                    .border(2.5.dp, pal.frameHighlight, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "▶",
                    color = pal.frameHighlight,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Black
                )
            }
        }
    }
}

@Composable
private fun PixelArcadeConcertCanvas(
    isPlaying: Boolean,
    bassEnergy: Float,
    animPhase: Float,
    pal: PixelPalette,
    modifier: Modifier = Modifier
) {
    val assets = rememberPixelPlatformerAssets()
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val concertBmp = assets.concertStageBg
        if (concertBmp != null) {
            drawImage(
                image = concertBmp,
                dstOffset = IntOffset.Zero,
                dstSize = IntSize(w.roundToInt().coerceAtLeast(1), h.roundToInt().coerceAtLeast(1)),
                filterQuality = FilterQuality.None
            )
            // Live animated beat-sweeping spotlights over HD 16-bit concert artwork
            val spotColors = listOf(Color(0x3338BDF8), Color(0x33F472B6), Color(0x33FFE07D))
            spotColors.forEachIndexed { idx, col ->
                val originX = w * (0.28f + idx * 0.22f)
                val sway = if (isPlaying) sin(animPhase * 1.2f + idx * 1.5f) * w * 0.10f else 0f
                val beam = Path().apply {
                    moveTo(originX, h * 0.08f)
                    lineTo(originX - w * 0.12f + sway, h * 0.82f)
                    lineTo(originX + w * 0.12f + sway, h * 0.82f)
                    close()
                }
                drawPath(beam, col)
            }
            if (isPlaying && bassEnergy > 0.35f) {
                drawRect(Color(0x18FFE07D).copy(alpha = (bassEnergy * 0.22f).coerceIn(0f, 0.22f)))
            }
            return@Canvas
        }
        val beatBounce = if (isPlaying) (bassEnergy * 10f).coerceIn(0f, 12f) else 0f

        // Night cityscape sky + crescent moon
        drawRect(Brush.verticalGradient(listOf(Color(0xFF0B132B), Color(0xFF1C2541))))
        drawCircle(Color(0xFFFFE07D), 12.dp.toPx(), Offset(w * 0.86f, h * 0.16f))
        drawCircle(Color(0xFF0F1833), 10.dp.toPx(), Offset(w * 0.84f, h * 0.14f))

        // City skyline buildings with neon cyan/magenta accents
        val buildings = listOf(
            Triple(0.02f, 0.14f, 0.42f),
            Triple(0.14f, 0.12f, 0.56f),
            Triple(0.76f, 0.12f, 0.52f),
            Triple(0.86f, 0.13f, 0.40f)
        )
        buildings.forEachIndexed { idx, (bx, bw, bh) ->
            val top = h * (1f - bh)
            drawRect(Color(0xFF1E293B), Offset(w * bx, top), Size(w * bw, h * bh))
            drawRect(
                color = if (idx % 2 == 0) Color(0xFF38BDF8) else Color(0xFFF472B6),
                topLeft = Offset(w * bx + 4f, top + 6f),
                size = Size(w * bw - 8f, 4f)
            )
        }

        // Concert Stage Truss
        val trussTop = h * 0.22f
        val stageY = h * 0.72f
        drawRect(Color(0xFF475569), Offset(w * 0.20f, trussTop), Size(w * 0.60f, 10f))
        drawRect(Color(0xFF334155), Offset(w * 0.20f, trussTop), Size(10f, stageY - trussTop))
        drawRect(Color(0xFF334155), Offset(w * 0.80f - 10f, trussTop), Size(10f, stageY - trussTop))

        // Sweeping colorful concert spotlights
        val spotColors = listOf(Color(0x4438BDF8), Color(0x44F472B6), Color(0x44A855F7), Color(0x44FFE07D))
        spotColors.forEachIndexed { idx, col ->
            val originX = w * (0.28f + idx * 0.15f)
            val sway = if (isPlaying) sin(animPhase * 1.1f + idx * 1.4f) * w * 0.08f else 0f
            val beam = Path().apply {
                moveTo(originX, trussTop + 10f)
                lineTo(originX - w * 0.10f + sway, stageY)
                lineTo(originX + w * 0.10f + sway, stageY)
                close()
            }
            drawPath(beam, col)
        }

        // Speaker Stacks (Left & Right) thumping on bass
        val spkPulse = beatBounce * 0.35f
        for (sx in listOf(w * 0.14f, w * 0.78f)) {
            drawRect(Color(0xFF1F2937), Offset(sx, stageY - 56f), Size(w * 0.08f, 56f))
            drawCircle(Color(0xFF374151), 9f + spkPulse, Offset(sx + w * 0.04f, stageY - 40f))
            drawCircle(Color(0xFF374151), 10f + spkPulse, Offset(sx + w * 0.04f, stageY - 16f))
        }

        // Stage Deck
        drawRect(Color(0xFF3B2F4A), Offset(w * 0.12f, stageY), Size(w * 0.76f, h * 0.10f))
        drawRect(Color(0xFF6366F1), Offset(w * 0.12f, stageY), Size(w * 0.76f, 4f))

        // 3 Pixel Band Members (Guitarist, Drummer, Vocalist) bouncing to the beat
        val bandPositions = listOf(0.36f to Color(0xFFEF4444), 0.50f to Color(0xFF38BDF8), 0.64f to pal.frameHighlight)
        bandPositions.forEachIndexed { idx, (px, outfit) ->
            val hop = if (isPlaying) kotlin.math.abs(sin(animPhase * 2.2f + idx)) * (6f + beatBounce * 0.5f) else 0f
            val bx = w * px
            val by = stageY - hop
            drawRect(outfit, Offset(bx - 10f, by - 30f), Size(20f, 22f))
            drawRect(Color(0xFFFFD8B1), Offset(bx - 8f, by - 44f), Size(16f, 14f))
            drawRect(Color(0xFF1E293B), Offset(bx - 9f, by - 8f), Size(7f, 8f))
            drawRect(Color(0xFF1E293B), Offset(bx + 2f, by - 8f), Size(7f, 8f))
        }

        // Cheering Crowd Silhouettes at bottom
        val crowdCount = 14
        val crowdStep = w / crowdCount
        for (c in 0 until crowdCount) {
            val sway = if (isPlaying) sin(animPhase * 2.4f + c * 0.9f) * 5f else 0f
            val cx = c * crowdStep + crowdStep * 0.5f
            val cy = h * 0.90f - sway
            drawCircle(Color(0xFF0F172A), crowdStep * 0.34f, Offset(cx, cy - 10f))
            drawRect(Color(0xFF0F172A), Offset(cx - crowdStep * 0.42f, cy - 4f), Size(crowdStep * 0.84f, h * 0.20f))
        }
    }
}
