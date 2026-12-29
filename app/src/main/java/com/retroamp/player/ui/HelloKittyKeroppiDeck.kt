package com.retroamp.player.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.retroamp.player.data.Track
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

// ============================================================================
// HELLO KITTY x KEROPPI INTERACTIVE DECK (ULTRA-AMP)
// Every button & knob has a distinct physical silhouette and tactile spring
// animation, paired with a tap- & beat-reactive Hello Kitty + Keroppi stage.
// ============================================================================

private object HkkColors {
    val ShellTop = Color(0xFFFFF1F6)
    val ShellMid = Color(0xFFFCE4EC)
    val ShellBottom = Color(0xFFE3F9EC)
    val InkDark = Color(0xFF1F1228)
    val InkMuted = Color(0xFF5A4366)
    val CherryRed = Color(0xFFE11D48)
    val SakuraPink = Color(0xFFFF5C93)
    val BlossomSoft = Color(0xFFFFB8D2)
    val KeroppiGreen = Color(0xFF22C55E)
    val KeroppiLime = Color(0xFF4ADE80)
    val PondDeep = Color(0xFF0E2A24)
    val PondTeal = Color(0xFF0EA5A4)
    val StageTop = Color(0xFF1C102B)
    val StageMid = Color(0xFF152430)
    val StageBottom = Color(0xFF0D231E)
    val GoldSpark = Color(0xFFF59E0B)
    val LavenderBerry = Color(0xFF7C3AED)
    val PorcelainWhite = Color(0xFFFFFBFE)
}

private fun formatHkkTime(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return "%02d:%02d".format(mins, secs)
}

@Composable
fun HelloKittyKeroppiDeck(
    activeTrack: Track?,
    indexedTracks: List<Pair<Int, Track>>,
    currentIndex: Int,
    selectedIndex: Int,
    isPlaying: Boolean,
    positionMs: Long,
    durationMs: Long,
    progress: Float,
    shuffleEnabled: Boolean,
    repeatOneEnabled: Boolean,
    volume: Float,
    eqEnabled: Boolean,
    eqPresetName: String = "",
    eqBandLabels: List<String> = listOf("60Hz", "230Hz", "910Hz", "4kHz", "14kHz"),
    eqBandLevels: List<Float>,
    liveBands: List<Float>,
    animPhase: Float,
    activeLyric: String? = null,
    readyUpdateTag: String? = null,
    showToolsDock: Boolean = false,
    showChat: Boolean = false,
    communityEnabled: Boolean = true,
    inlineToolsDock: (@Composable () -> Unit)? = null,
    playlistListState: LazyListState,
    onToggleToolsDock: (() -> Unit)? = null,
    onInstallReadyUpdate: (() -> Unit)? = null,
    onSelectTrack: (Int) -> Unit,
    onPlayTrack: (Int) -> Unit,
    onToggleFavorite: ((Track) -> Unit)? = null,
    onPrev: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onSeekMs: (Long) -> Unit,
    onVolumeChange: (Float) -> Unit,
    onToggleMute: (() -> Unit)? = null,
    onToggleShuffle: () -> Unit,
    onToggleRepeat: () -> Unit,
    onToggleEqEnabled: () -> Unit,
    onCycleEqPreset: (() -> Unit)? = null,
    onEqBandChange: (Int, Float) -> Unit,
    onOpenFullscreenVis: () -> Unit,
    onOpenPrefs: () -> Unit,
    onToggleChat: () -> Unit,
    onAddFiles: () -> Unit,
    onOpenDeviceScanner: () -> Unit,
    onOpenUrlDialog: () -> Unit,
    onOpenPlaylistDialog: () -> Unit,
    onCloseApp: () -> Unit,
    playbackSpeed: Float = 1.0f,
    onSelectSpeed: ((Float) -> Unit)? = null
) {
    val safeDuration = durationMs.coerceAtLeast(1L)
    val bassEnergy = if (liveBands.size >= 4) {
        ((liveBands[0] + liveBands[1] + liveBands[2] + liveBands[3]) / 4f).coerceIn(0f, 1f)
    } else 0.1f
    val trebleEnergy = if (liveBands.size >= 16) {
        ((liveBands[12] + liveBands[13] + liveBands[14] + liveBands[15]) / 4f).coerceIn(0f, 1f)
    } else 0.1f

    // Interactive tactile states that animate the duo stage & feedback badge
    var activeDrawer by remember { mutableStateOf("NONE") } // NONE, EQ, QUEUE
    var keroppiHopTick by remember { mutableIntStateOf(0) }
    var kittyBowTick by remember { mutableIntStateOf(0) }
    var prevNudgeTick by remember { mutableIntStateOf(0) }
    var nextNudgeTick by remember { mutableIntStateOf(0) }
    var shuffleSpinCount by remember { mutableIntStateOf(0) }
    var repeatSpinCount by remember { mutableIntStateOf(0) }
    var lastActionLabel by remember { mutableStateOf("ULTRA-AMP READY") }
    var localSpeed by remember(playbackSpeed) { mutableFloatStateOf(playbackSpeed) }
    var savedPreMuteVol by remember { mutableFloatStateOf(0.8f) }

    // Transient spring impulse for Keroppi hop & Kitty bow shimmer
    var keroppiHopActive by remember { mutableStateOf(false) }
    LaunchedEffect(keroppiHopTick) {
        if (keroppiHopTick > 0) {
            keroppiHopActive = true
            delay(210L)
            keroppiHopActive = false
        }
    }

    var kittyBowShimmer by remember { mutableStateOf(false) }
    LaunchedEffect(kittyBowTick) {
        if (kittyBowTick > 0) {
            kittyBowShimmer = true
            delay(240L)
            kittyBowShimmer = false
        }
    }

    var prevNudgeActive by remember { mutableStateOf(false) }
    LaunchedEffect(prevNudgeTick) {
        if (prevNudgeTick > 0) {
            prevNudgeActive = true
            delay(150L)
            prevNudgeActive = false
        }
    }

    var nextNudgeActive by remember { mutableStateOf(false) }
    LaunchedEffect(nextNudgeTick) {
        if (nextNudgeTick > 0) {
            nextNudgeActive = true
            delay(150L)
            nextNudgeActive = false
        }
    }

    val keroppiHopOffset by animateFloatAsState(
        targetValue = if (keroppiHopActive) 1f else 0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "keroppiHop"
    )
    val kittyShimmerProgress by animateFloatAsState(
        targetValue = if (kittyBowShimmer) 1f else 0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "kittyShimmer"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(HkkColors.ShellTop, HkkColors.ShellMid, HkkColors.ShellBottom)
                )
            )
            .systemBarsPadding()
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(22.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFFFFF7FA), Color(0xFFFDF0F6), Color(0xFFECFDF5))
                    )
                )
                .border(2.5.dp, HkkColors.InkDark, RoundedCornerShape(22.dp))
                .padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // 1. HEADER BAR (ULTRA-AMP branding + animated bow/lily badges + utility pills)
            HkkHeaderBar(
                isPlaying = isPlaying,
                animPhase = animPhase,
                showChat = showChat,
                communityEnabled = communityEnabled,
                onOpenFullscreenVis = {
                    kittyBowTick++
                    lastActionLabel = "FULLSCREEN VIS"
                    onOpenFullscreenVis()
                },
                onToggleChat = {
                    keroppiHopTick++
                    lastActionLabel = "COMMUNITY"
                    onToggleChat()
                },
                onOpenPrefs = {
                    kittyBowTick++
                    lastActionLabel = "SETTINGS"
                    onOpenPrefs()
                },
                onCloseApp = onCloseApp
            )

            // 2. INTERACTIVE ANIMATED HELLO KITTY + KEROPPI STAGE
            HkkDuoStage(
                liveBands = liveBands,
                animPhase = animPhase,
                bassEnergy = bassEnergy,
                trebleEnergy = trebleEnergy,
                isPlaying = isPlaying,
                keroppiHop = keroppiHopOffset,
                kittyShimmer = kittyShimmerProgress,
                onTapStage = {
                    keroppiHopTick++
                    kittyBowTick++
                    lastActionLabel = if (isPlaying) "KEROPPI HOP ♪" else "HELLO KITTY × KEROPPI"
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(if (activeDrawer == "NONE") 1.15f else 0.62f)
            )

            // 3. NOW PLAYING CONSOLE & INTERACTIVE BOW SEEK BAR
            HkkNowPlayingConsole(
                activeTrack = activeTrack,
                positionMs = positionMs,
                safeDuration = safeDuration,
                progress = progress,
                isPlaying = isPlaying,
                activeLyric = activeLyric,
                speed = localSpeed,
                onSeekMs = { targetMs ->
                    kittyBowTick++
                    lastActionLabel = "SEEK ${formatHkkTime(targetMs)}"
                    onSeekMs(targetMs)
                }
            )

            // 4. DISTINCT DUAL ROTARY KNOBS (VOLUME DIAL + SPEED DIAL) + TWIN VU METER
            HkkRotaryKnobsRow(
                volume = volume,
                speed = localSpeed,
                bassEnergy = bassEnergy,
                trebleEnergy = trebleEnergy,
                statusLabel = lastActionLabel,
                onVolumeChange = { newVol ->
                    if (newVol > 0.01f) savedPreMuteVol = newVol
                    lastActionLabel = "VOL ${(newVol * 100).toInt()}%"
                    onVolumeChange(newVol)
                },
                onToggleMute = {
                    keroppiHopTick++
                    if (onToggleMute != null) {
                        onToggleMute()
                    } else {
                        if (volume > 0.01f) {
                            savedPreMuteVol = volume
                            onVolumeChange(0f)
                        } else {
                            onVolumeChange(savedPreMuteVol.coerceAtLeast(0.5f))
                        }
                    }
                    lastActionLabel = if (volume > 0.01f) "MUTED" else "UNMUTED"
                },
                onCycleSpeed = {
                    val steps = listOf(0.75f, 1.0f, 1.25f, 1.5f)
                    val curIdx = steps.indexOfFirst { abs(it - localSpeed) < 0.08f }.let { if (it < 0) 1 else it }
                    val nextSpd = steps[(curIdx + 1) % steps.size]
                    localSpeed = nextSpd
                    keroppiHopTick++
                    lastActionLabel = "SPEED ${nextSpd}x"
                    onSelectSpeed?.invoke(nextSpd)
                }
            )

            // 5. DISTINCT ANIMATED PRIMARY TRANSPORT (LILY-PAD PREV + BOW MEDALLION PLAY + LILY-PAD NEXT)
            HkkTransportDeck(
                isPlaying = isPlaying,
                bassEnergy = bassEnergy,
                prevNudge = prevNudgeActive,
                nextNudge = nextNudgeActive,
                onPrev = {
                    prevNudgeTick++
                    keroppiHopTick++
                    lastActionLabel = "PREV TRACK"
                    onPrev()
                },
                onPlayPause = {
                    kittyBowTick++
                    keroppiHopTick++
                    lastActionLabel = if (isPlaying) "PAUSED" else "PLAYING ♪"
                    onPlayPause()
                },
                onNext = {
                    nextNudgeTick++
                    keroppiHopTick++
                    lastActionLabel = "NEXT TRACK"
                    onNext()
                }
            )

            // 6. DISTINCT ANIMATED SECONDARY CONTROLS (SAKURA SHUFFLE, HOP REPEAT, CANDY EQ, RIBBON QUEUE)
            HkkSecondaryControls(
                shuffleEnabled = shuffleEnabled,
                repeatOneEnabled = repeatOneEnabled,
                shuffleSpinCount = shuffleSpinCount,
                repeatSpinCount = repeatSpinCount,
                eqDrawerOpen = activeDrawer == "EQ",
                queueDrawerOpen = activeDrawer == "QUEUE",
                trackCount = indexedTracks.size,
                onToggleShuffle = {
                    shuffleSpinCount++
                    kittyBowTick++
                    lastActionLabel = if (shuffleEnabled) "SHUFFLE OFF" else "SHUFFLE ON"
                    onToggleShuffle()
                },
                onToggleRepeat = {
                    repeatSpinCount++
                    keroppiHopTick++
                    lastActionLabel = if (repeatOneEnabled) "REPEAT OFF" else "REPEAT ONE"
                    onToggleRepeat()
                },
                onToggleEqDrawer = {
                    kittyBowTick++
                    activeDrawer = if (activeDrawer == "EQ") "NONE" else "EQ"
                    lastActionLabel = if (activeDrawer == "EQ") "EQ RACK OPEN" else "EQ CLOSED"
                },
                onToggleQueueDrawer = {
                    keroppiHopTick++
                    activeDrawer = if (activeDrawer == "QUEUE") "NONE" else "QUEUE"
                    lastActionLabel = if (activeDrawer == "QUEUE") "QUEUE OPEN" else "QUEUE CLOSED"
                }
            )

            // 7. ANIMATED EXPANDABLE DRAWERS (TACTILE 5-BAND EQ / POND & BOW QUEUE)
            AnimatedVisibility(
                visible = activeDrawer == "EQ",
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                HkkEqDrawer(
                    eqEnabled = eqEnabled,
                    eqPresetName = eqPresetName,
                    eqBandLabels = eqBandLabels,
                    eqBandLevels = eqBandLevels,
                    onToggleEqEnabled = {
                        kittyBowTick++
                        lastActionLabel = if (eqEnabled) "EQ BYPASSED" else "EQ ACTIVE"
                        onToggleEqEnabled()
                    },
                    onCycleEqPreset = {
                        keroppiHopTick++
                        lastActionLabel = "EQ PRESET"
                        onCycleEqPreset?.invoke()
                    },
                    onEqBandChange = { idx, lvl ->
                        lastActionLabel = "${eqBandLabels.getOrElse(idx) { "EQ" }} ${"%+.0f".format(lvl * 12f)}dB"
                        onEqBandChange(idx, lvl)
                    }
                )
            }

            AnimatedVisibility(
                visible = activeDrawer == "QUEUE",
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
                modifier = if (activeDrawer == "QUEUE") Modifier.weight(0.75f) else Modifier
            ) {
                HkkQueueDrawer(
                    indexedTracks = indexedTracks,
                    currentIndex = currentIndex,
                    selectedIndex = selectedIndex,
                    playlistListState = playlistListState,
                    onSelectTrack = onSelectTrack,
                    onPlayTrack = { idx ->
                        keroppiHopTick++
                        kittyBowTick++
                        onPlayTrack(idx)
                    },
                    onToggleFavorite = onToggleFavorite,
                    onAddFiles = onAddFiles,
                    onOpenDeviceScanner = onOpenDeviceScanner,
                    onOpenUrlDialog = onOpenUrlDialog,
                    onOpenPlaylistDialog = onOpenPlaylistDialog
                )
            }
        }
    }
}

// ============================================================================
// 1. HEADER BAR
// ============================================================================
@Composable
private fun HkkHeaderBar(
    isPlaying: Boolean,
    animPhase: Float,
    showChat: Boolean,
    communityEnabled: Boolean,
    onOpenFullscreenVis: () -> Unit,
    onToggleChat: () -> Unit,
    onOpenPrefs: () -> Unit,
    onCloseApp: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(
                Brush.horizontalGradient(
                    listOf(Color(0xFFFFD6E7), Color(0xFFFFF5F8), Color(0xFFD1FAE5))
                )
            )
            .border(1.5.dp, HkkColors.InkDark, RoundedCornerShape(14.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.weight(1f)
        ) {
            // Animated Mini Hello Kitty Bow Emblem
            Canvas(modifier = Modifier.size(24.dp)) {
                val wobble = if (isPlaying) sin(animPhase * 2.2f) * 7f else 0f
                rotate(wobble) {
                    drawKittyBow(
                        center = Offset(size.width * 0.5f, size.height * 0.52f),
                        scale = size.minDimension * 0.042f,
                        bowColor = HkkColors.CherryRed,
                        inkColor = HkkColors.InkDark
                    )
                }
            }
            Column {
                Text(
                    text = "ULTRA-AMP",
                    color = HkkColors.InkDark,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 14.sp,
                    maxLines = 1
                )
                Text(
                    text = "HELLO KITTY × KEROPPI",
                    color = HkkColors.InkMuted,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 7.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            HkkSpringMiniPill("VIS", Color(0xFF10B981), Color.White, false, RoundedCornerShape(10.dp), onOpenFullscreenVis)
            if (communityEnabled) {
                HkkSpringMiniPill("COM", HkkColors.SakuraPink, Color.White, showChat, CircleShape, onToggleChat)
            }
            HkkSpringMiniPill("CFG", HkkColors.GoldSpark, HkkColors.InkDark, false, CutCornerShape(6.dp), onOpenPrefs)
            HkkSpringMiniPill("✕", HkkColors.CherryRed, Color.White, false, RoundedCornerShape(7.dp), onCloseApp)
        }
    }
}

@Composable
private fun HkkSpringMiniPill(
    label: String,
    bgColor: Color,
    textColor: Color,
    active: Boolean,
    shape: androidx.compose.ui.graphics.Shape,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.84f else if (active) 1.06f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "miniPillScale"
    )
    Box(
        modifier = Modifier
            .scale(scale)
            .clip(shape)
            .background(if (active) HkkColors.InkDark else bgColor)
            .border(1.5.dp, HkkColors.InkDark, shape)
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .padding(horizontal = 7.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (active) Color.White else textColor,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 8.5.sp
        )
    }
}

// ============================================================================
// 2. INTERACTIVE ANIMATED HELLO KITTY + KEROPPI DUO STAGE
// ============================================================================
@Composable
private fun HkkDuoStage(
    liveBands: List<Float>,
    animPhase: Float,
    bassEnergy: Float,
    trebleEnergy: Float,
    isPlaying: Boolean,
    keroppiHop: Float,
    kittyShimmer: Float,
    onTapStage: () -> Unit,
    modifier: Modifier = Modifier
) {
    val latestOnTap by rememberUpdatedState(onTapStage)
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(
                Brush.verticalGradient(
                    listOf(HkkColors.StageTop, HkkColors.StageMid, HkkColors.StageBottom)
                )
            )
            .border(2.dp, HkkColors.InkDark, RoundedCornerShape(18.dp))
            .pointerInput(Unit) {
                detectTapGestures(onTap = { latestOnTap() })
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // Twinkling pastel stars & floating sakura petals
            for (i in 0 until 14) {
                val seed = i * 1.37f
                val sx = ((sin(seed * 3.1f + animPhase * 0.12f) * 0.5f + 0.5f) * w)
                val sy = ((cos(seed * 2.3f) * 0.5f + 0.5f) * h * 0.62f)
                val alpha = (0.28f + 0.35f * abs(sin(animPhase * 1.1f + seed))).coerceIn(0.15f, 0.75f)
                val starCol = if (i % 2 == 0) HkkColors.BlossomSoft else Color(0xFF99F6E4)
                drawCircle(starCol.copy(alpha = alpha), radius = if (i % 3 == 0) 3.2f else 2f, center = Offset(sx, sy))
            }

            // Soft pond water plane at bottom 28%
            val pondTop = h * 0.72f
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFF0F3D34).copy(alpha = 0.72f), Color(0xFF071F1B)),
                    startY = pondTop,
                    endY = h
                ),
                topLeft = Offset(0f, pondTop),
                size = Size(w, h - pondTop)
            )

            // 24-bar rainbow-pastel stereo spectrum behind duo
            val barCount = 24
            val barGap = 4f
            val totalBarW = w - 24f
            val barW = ((totalBarW - (barCount - 1) * barGap) / barCount).coerceAtLeast(3f)
            val maxBarH = h * 0.48f
            for (i in 0 until barCount) {
                val bIdx = (i * 16 / barCount).coerceIn(0, (liveBands.size - 1).coerceAtLeast(0))
                val energy = liveBands.getOrElse(bIdx) { 0.08f }.coerceIn(0.06f, 1f)
                val barH = (energy * maxBarH).coerceAtLeast(6f)
                val bx = 12f + i * (barW + barGap)
                val frac = i.toFloat() / (barCount - 1).toFloat()
                val col = when {
                    frac < 0.33f -> HkkColors.SakuraPink
                    frac < 0.66f -> HkkColors.GoldSpark
                    else -> HkkColors.KeroppiLime
                }
                drawRoundRect(
                    color = col.copy(alpha = 0.36f + energy * 0.38f),
                    topLeft = Offset(bx, pondTop - barH),
                    size = Size(barW, barH),
                    cornerRadius = CornerRadius(barW * 0.5f, barW * 0.5f)
                )
            }

            // Twin glowing aura halos behind Hello Kitty (left) and Keroppi (right)
            val kittyCenter = Offset(w * 0.30f, h * 0.50f - (if (isPlaying) sin(animPhase * 2f) * 4f else 0f) - bassEnergy * 6f)
            val keroppiBaseY = h * 0.56f
            val keroppiBounceY = keroppiHop * (h * 0.14f) + (if (isPlaying) abs(sin(animPhase * 2.1f)) * (5f + bassEnergy * 8f) else 0f)
            val keroppiCenter = Offset(w * 0.70f, keroppiBaseY - keroppiBounceY)

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(HkkColors.SakuraPink.copy(alpha = 0.32f + kittyShimmer * 0.35f), Color.Transparent),
                    center = kittyCenter,
                    radius = h * 0.38f
                ),
                radius = h * 0.38f,
                center = kittyCenter
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(HkkColors.KeroppiLime.copy(alpha = 0.30f + keroppiHop * 0.35f), Color.Transparent),
                    center = keroppiCenter,
                    radius = h * 0.38f
                ),
                radius = h * 0.38f,
                center = keroppiCenter
            )

            // Keroppi's floating lily pad + expanding water ripples
            val padCenter = Offset(w * 0.70f, h * 0.79f)
            val rippleR = h * (0.19f + keroppiHop * 0.14f + (animPhase % 2f) * 0.03f)
            drawOval(
                color = Color(0xFF5EEAD4).copy(alpha = (0.45f - keroppiHop * 0.2f).coerceIn(0.12f, 0.55f)),
                topLeft = Offset(padCenter.x - rippleR * 1.45f, padCenter.y - rippleR * 0.36f),
                size = Size(rippleR * 2.9f, rippleR * 0.72f),
                style = Stroke(width = 2.2f)
            )
            drawLilyPad(center = padCenter, rx = (w * 0.17f).coerceAtMost(h * 0.34f), ry = h * 0.085f)

            // Hello Kitty's pink porcelain cushion plinth
            val cushionCenter = Offset(w * 0.30f, h * 0.79f)
            val cRx = (w * 0.16f).coerceAtMost(h * 0.32f)
            drawOval(
                brush = Brush.horizontalGradient(listOf(HkkColors.SakuraPink, HkkColors.BlossomSoft, HkkColors.SakuraPink)),
                topLeft = Offset(cushionCenter.x - cRx, cushionCenter.y - h * 0.07f),
                size = Size(cRx * 2f, h * 0.14f)
            )
            drawOval(
                color = HkkColors.InkDark,
                topLeft = Offset(cushionCenter.x - cRx, cushionCenter.y - h * 0.07f),
                size = Size(cRx * 2f, h * 0.14f),
                style = Stroke(2.2f)
            )

            // Draw Vector Hello Kitty (left) and Vector Keroppi (right)
            val headR = (minOf(w * 0.14f, h * 0.24f)).coerceIn(24f, 64f)
            val blinkNow = (animPhase % 9.5f) > 9.15f
            drawVectorHelloKitty(
                center = kittyCenter,
                r = headR,
                blink = blinkNow,
                bowTiltDeg = sin(animPhase * 2.4f) * 6f + kittyShimmer * 16f
            )
            drawVectorKeroppi(
                center = keroppiCenter,
                r = headR * 0.96f,
                blink = blinkNow,
                excited = keroppiHop > 0.2f || bassEnergy > 0.55f,
                eyeLookX = sin(animPhase * 1.1f) * (headR * 0.06f)
            )

            // Interactive sparkle burst when tapped or on strong treble
            if (kittyShimmer > 0.05f || keroppiHop > 0.05f || trebleEnergy > 0.65f) {
                val burstAlpha = maxOf(kittyShimmer, keroppiHop, trebleEnergy * 0.5f).coerceIn(0f, 1f)
                val sparkleY = h * 0.20f - (kittyShimmer + keroppiHop) * 14f
                drawCircle(HkkColors.GoldSpark.copy(alpha = burstAlpha), 5f, Offset(w * 0.50f, sparkleY))
                drawCircle(HkkColors.SakuraPink.copy(alpha = burstAlpha), 4f, Offset(w * 0.44f, sparkleY + 10f))
                drawCircle(HkkColors.KeroppiLime.copy(alpha = burstAlpha), 4f, Offset(w * 0.56f, sparkleY + 10f))
            }
        }

        // Corner status badge
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(7.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xBB160D24))
                .border(1.dp, HkkColors.BlossomSoft.copy(alpha = 0.65f), RoundedCornerShape(8.dp))
                .padding(horizontal = 7.dp, vertical = 2.dp)
        ) {
            Text(
                text = if (isPlaying) "LIVE DUO ♪" else "TAP DUO ♪",
                color = Color(0xFFFFE4F0),
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 7.5.sp
            )
        }
    }
}

// ============================================================================
// 3. NOW PLAYING CONSOLE & INTERACTIVE BOW SEEK BAR
// ============================================================================
@Composable
private fun HkkNowPlayingConsole(
    activeTrack: Track?,
    positionMs: Long,
    safeDuration: Long,
    progress: Float,
    isPlaying: Boolean,
    activeLyric: String?,
    speed: Float,
    onSeekMs: (Long) -> Unit
) {
    var dragging by remember { mutableStateOf(false) }
    var dragFrac by remember { mutableFloatStateOf(progress) }
    val shownProgress = if (dragging) dragFrac else progress.coerceIn(0f, 1f)
    val thumbScale by animateFloatAsState(
        targetValue = if (dragging) 1.32f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "seekThumbScale"
    )
    val latestDuration by rememberUpdatedState(safeDuration)
    val latestOnSeek by rememberUpdatedState(onSeekMs)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(HkkColors.InkDark)
            .border(1.5.dp, HkkColors.SakuraPink, RoundedCornerShape(14.dp))
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = (activeTrack?.title ?: "ULTRA-AMP").uppercase(),
                    color = Color.White,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = activeLyric?.takeIf { it.isNotBlank() }
                        ?: (activeTrack?.artist?.ifBlank { "ULTRA-AMP HI-FI" } ?: "HELLO KITTY × KEROPPI EDITION"),
                    color = Color(0xFFFFB8D2),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 8.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = if (isPlaying) "PLAYING" else "STANDBY",
                    color = HkkColors.KeroppiLime,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 8.sp
                )
                Text(
                    text = "${"%.2f".format(speed).trimEnd('0').trimEnd('.')}x",
                    color = HkkColors.GoldSpark,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 8.sp
                )
            }
        }

        // Interactive Ribbon-Ripple Seek Bar with Bow Thumb
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(24.dp)
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        val frac = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                        latestOnSeek((frac * latestDuration).toLong())
                    }
                }
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = { offset ->
                            dragging = true
                            dragFrac = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                        },
                        onDrag = { change, _ ->
                            change.consume()
                            dragFrac = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                        },
                        onDragEnd = {
                            dragging = false
                            latestOnSeek((dragFrac * latestDuration).toLong())
                        },
                        onDragCancel = { dragging = false }
                    )
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val trackY = size.height * 0.5f
                val trackH = 7.dp.toPx()
                val padX = 10.dp.toPx()
                val usableW = (size.width - padX * 2f).coerceAtLeast(1f)
                // Track groove
                drawRoundRect(
                    color = Color(0xFF332145),
                    topLeft = Offset(padX, trackY - trackH / 2f),
                    size = Size(usableW, trackH),
                    cornerRadius = CornerRadius(trackH / 2f, trackH / 2f)
                )
                // Active cherry-to-mint ribbon fill
                val fillW = (usableW * shownProgress).coerceAtLeast(trackH)
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        listOf(HkkColors.CherryRed, HkkColors.SakuraPink, HkkColors.KeroppiLime)
                    ),
                    topLeft = Offset(padX, trackY - trackH / 2f),
                    size = Size(fillW, trackH),
                    cornerRadius = CornerRadius(trackH / 2f, trackH / 2f)
                )
                // Animated Bow Thumb
                val thumbX = padX + usableW * shownProgress
                if (dragging) {
                    drawCircle(
                        color = HkkColors.SakuraPink.copy(alpha = 0.35f),
                        radius = 14.dp.toPx(),
                        center = Offset(thumbX, trackY)
                    )
                }
                drawKittyBow(
                    center = Offset(thumbX, trackY),
                    scale = 1.05f * thumbScale * (size.height * 0.042f),
                    bowColor = HkkColors.CherryRed,
                    inkColor = Color.White
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = formatHkkTime(if (dragging) (dragFrac * safeDuration).toLong() else positionMs),
                color = Color(0xFFA7F3D0),
                fontFamily = FontFamily.Monospace,
                fontSize = 8.sp
            )
            Text(
                text = formatHkkTime(safeDuration),
                color = Color(0xFFE2D4F0),
                fontFamily = FontFamily.Monospace,
                fontSize = 8.sp
            )
        }
    }
}

// ============================================================================
// 4. DISTINCT DUAL ROTARY KNOBS (VOLUME DIAL + SPEED DIAL) + LIVE VU METER
// ============================================================================
@Composable
private fun HkkRotaryKnobsRow(
    volume: Float,
    speed: Float,
    bassEnergy: Float,
    trebleEnergy: Float,
    statusLabel: String,
    onVolumeChange: (Float) -> Unit,
    onToggleMute: () -> Unit,
    onCycleSpeed: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(
                Brush.horizontalGradient(
                    listOf(Color(0xFFFFEAF2), Color(0xFFFFFBFD), Color(0xFFE6FCF0))
                )
            )
            .border(1.5.dp, HkkColors.InkDark, RoundedCornerShape(16.dp))
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        // Left: Distinct Interactive Volume Rotary Knob
        HkkVolumeKnob(
            volume = volume,
            onVolumeChange = onVolumeChange
        )

        // Center: Live Twin VU + Mute Pill + Live Action Feedback
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            // Live reaction badge
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(HkkColors.InkDark)
                    .padding(horizontal = 6.dp, vertical = 3.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = statusLabel,
                    color = HkkColors.KeroppiLime,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 8.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Twin L/R animated VU bars
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(14.dp)
            ) {
                val segs = 10
                val gap = 3f
                val segW = ((size.width - (segs - 1) * gap) / segs).coerceAtLeast(3f)
                val rowH = 5.dp.toPx()
                for (i in 0 until segs) {
                    val threshold = (i + 1).toFloat() / segs.toFloat()
                    val onL = bassEnergy >= threshold * 0.85f
                    val onR = trebleEnergy >= threshold * 0.85f
                    val colL = if (i < 6) HkkColors.SakuraPink else if (i < 8) HkkColors.GoldSpark else HkkColors.CherryRed
                    val colR = if (i < 6) HkkColors.KeroppiGreen else if (i < 8) HkkColors.PondTeal else HkkColors.GoldSpark
                    drawRoundRect(
                        color = if (onL) colL else Color(0xFFD8CCE2),
                        topLeft = Offset(i * (segW + gap), 0f),
                        size = Size(segW, rowH),
                        cornerRadius = CornerRadius(2f, 2f)
                    )
                    drawRoundRect(
                        color = if (onR) colR else Color(0xFFD8CCE2),
                        topLeft = Offset(i * (segW + gap), rowH + 3.dp.toPx()),
                        size = Size(segW, rowH),
                        cornerRadius = CornerRadius(2f, 2f)
                    )
                }
            }

            // Distinct animated MUTE toggle pill
            HkkSpringMiniPill(
                label = if (volume <= 0.01f) "UNMUTE" else "MUTE ${(volume * 100).toInt()}%",
                bgColor = if (volume <= 0.01f) HkkColors.CherryRed else Color(0xFFF3E8FF),
                textColor = if (volume <= 0.01f) Color.White else HkkColors.InkDark,
                active = volume <= 0.01f,
                shape = RoundedCornerShape(10.dp),
                onClick = onToggleMute
            )
        }

        // Right: Distinct Interactive Keroppi Speed / Pitch Rotary Dial
        HkkSpeedKnob(
            speed = speed,
            onCycleSpeed = onCycleSpeed
        )
    }
}

@Composable
private fun HkkVolumeKnob(
    volume: Float,
    onVolumeChange: (Float) -> Unit
) {
    var turning by remember { mutableStateOf(false) }
    val latestVol by rememberUpdatedState(volume)
    val latestOnVol by rememberUpdatedState(onVolumeChange)

    val sweepAngle by animateFloatAsState(
        targetValue = -135f + volume.coerceIn(0f, 1f) * 270f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "volAngle"
    )
    val knobScale by animateFloatAsState(
        targetValue = if (turning) 1.09f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "volScale"
    )

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(66.dp)
                .scale(knobScale)
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = { turning = true },
                        onDragEnd = { turning = false },
                        onDragCancel = { turning = false },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            val delta = (-dragAmount.y + dragAmount.x * 0.6f) / 150f
                            latestOnVol((latestVol + delta).coerceIn(0f, 1f))
                        }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val c = Offset(size.width * 0.5f, size.height * 0.5f)
                val outerR = size.minDimension * 0.46f
                val innerR = size.minDimension * 0.34f

                // Outer glow while turning
                if (turning) {
                    drawCircle(HkkColors.SakuraPink.copy(alpha = 0.32f), outerR * 1.15f, c)
                }

                // 13 radial LED tick marks (-135° to +135°)
                val ticks = 13
                for (i in 0 until ticks) {
                    val frac = i.toFloat() / (ticks - 1).toFloat()
                    val deg = -135f + frac * 270f - 90f
                    val rad = deg * (PI / 180.0)
                    val lit = volume >= frac - 0.03f && volume > 0.01f
                    val tickCol = when {
                        !lit -> Color(0xFFD1C4DC)
                        frac < 0.6f -> HkkColors.SakuraPink
                        frac < 0.85f -> HkkColors.GoldSpark
                        else -> HkkColors.CherryRed
                    }
                    val p1 = Offset(c.x + (outerR * 0.90f * cos(rad)).toFloat(), c.y + (outerR * 0.90f * sin(rad)).toFloat())
                    val p2 = Offset(c.x + (outerR * 1.05f * cos(rad)).toFloat(), c.y + (outerR * 1.05f * sin(rad)).toFloat())
                    drawLine(tickCol, p1, p2, strokeWidth = if (lit) 3.2f else 2f, cap = StrokeCap.Round)
                }

                // Sculpted porcelain-cherry knob cap
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.White, Color(0xFFFFD6E7), Color(0xFFE89EB9)),
                        center = Offset(c.x - innerR * 0.25f, c.y - innerR * 0.25f),
                        radius = innerR * 1.4f
                    ),
                    radius = innerR,
                    center = c
                )
                drawCircle(HkkColors.InkDark, radius = innerR, center = c, style = Stroke(2.2f))

                // Rotating pointer indicator
                val pRad = (sweepAngle - 90f) * (PI / 180.0)
                val dotCenter = Offset(
                    c.x + (innerR * 0.62f * cos(pRad)).toFloat(),
                    c.y + (innerR * 0.62f * sin(pRad)).toFloat()
                )
                drawLine(HkkColors.CherryRed, c, dotCenter, strokeWidth = 2.6f, cap = StrokeCap.Round)
                drawCircle(HkkColors.CherryRed, radius = 4.2f, center = dotCenter)
                drawCircle(Color.White, radius = 1.6f, center = dotCenter)
            }
        }
        Text(
            text = "VOL KNOB",
            color = HkkColors.InkDark,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 7.5.sp
        )
    }
}

@Composable
private fun HkkSpeedKnob(
    speed: Float,
    onCycleSpeed: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val targetAngle = when {
        speed < 0.85f -> -90f
        speed < 1.12f -> -30f
        speed < 1.38f -> 30f
        else -> 90f
    }
    val dialAngle by animateFloatAsState(
        targetValue = targetAngle,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "speedAngle"
    )
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.90f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "speedScale"
    )

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(66.dp)
                .scale(scale)
                .clickable(interactionSource = interactionSource, indication = null, onClick = onCycleSpeed),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val c = Offset(size.width * 0.5f, size.height * 0.5f)
                val outerR = size.minDimension * 0.46f
                val innerR = size.minDimension * 0.34f

                // 4 Keroppi detent notches (-90°, -30°, +30°, +90°)
                val notches = listOf(-90f, -30f, 30f, 90f)
                notches.forEach { deg ->
                    val active = abs(deg - targetAngle) < 5f
                    val rad = (deg - 90f) * (PI / 180.0)
                    val pt = Offset(c.x + (outerR * 0.98f * cos(rad)).toFloat(), c.y + (outerR * 0.98f * sin(rad)).toFloat())
                    drawCircle(
                        color = if (active) HkkColors.KeroppiGreen else Color(0xFFBBD8C5),
                        radius = if (active) 4.4f else 2.8f,
                        center = pt
                    )
                }

                // Mint-candy Keroppi dial cap
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFFDCFCE7), HkkColors.KeroppiLime, Color(0xFF16A34A)),
                        center = Offset(c.x - innerR * 0.25f, c.y - innerR * 0.25f),
                        radius = innerR * 1.4f
                    ),
                    radius = innerR,
                    center = c
                )
                drawCircle(HkkColors.InkDark, radius = innerR, center = c, style = Stroke(2.2f))

                // Rotating notched pointer bar
                val rad = (dialAngle - 90f) * (PI / 180.0)
                val tip = Offset(c.x + (innerR * 0.72f * cos(rad)).toFloat(), c.y + (innerR * 0.72f * sin(rad)).toFloat())
                drawLine(HkkColors.InkDark, c, tip, strokeWidth = 3.5f, cap = StrokeCap.Round)
                drawCircle(Color.White, radius = 3.5f, center = c)
            }
        }
        Text(
            text = "PITCH ${"%.2f".format(speed).trimEnd('0').trimEnd('.')}x",
            color = HkkColors.InkDark,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 7.5.sp
        )
    }
}

// ============================================================================
// 5. DISTINCT ANIMATED PRIMARY TRANSPORT DECK
// ============================================================================
@Composable
private fun HkkTransportDeck(
    isPlaying: Boolean,
    bassEnergy: Float,
    prevNudge: Boolean,
    nextNudge: Boolean,
    onPrev: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit
) {
    val prevOffset by animateDpAsState(
        targetValue = if (prevNudge) (-6).dp else 0.dp,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "prevNudge"
    )
    val nextOffset by animateDpAsState(
        targetValue = if (nextNudge) 6.dp else 0.dp,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "nextNudge"
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // PREV: Distinct Keroppi Lily-Pad Leaf Key
        HkkLilyLeafKey(
            label = "◀◀ PREV",
            isRight = false,
            offsetX = prevOffset,
            onClick = onPrev,
            modifier = Modifier.weight(1f)
        )

        // PLAY / PAUSE: Distinct Hero Hello Kitty Bow Medallion
        HkkBowPlayMedallion(
            isPlaying = isPlaying,
            bassEnergy = bassEnergy,
            onClick = onPlayPause,
            modifier = Modifier.weight(1.45f)
        )

        // NEXT: Distinct Mirrored Keroppi Lily-Pad Leaf Key
        HkkLilyLeafKey(
            label = "NEXT ▶▶",
            isRight = true,
            offsetX = nextOffset,
            onClick = onNext,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun HkkLilyLeafKey(
    label: String,
    isRight: Boolean,
    offsetX: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.88f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "leafScale"
    )
    val shape = if (isRight) {
        RoundedCornerShape(topStart = 10.dp, bottomStart = 10.dp, topEnd = 24.dp, bottomEnd = 24.dp)
    } else {
        RoundedCornerShape(topStart = 24.dp, bottomStart = 24.dp, topEnd = 10.dp, bottomEnd = 10.dp)
    }

    Box(
        modifier = modifier
            .height(48.dp)
            .offset(x = offsetX)
            .scale(scale)
            .clip(shape)
            .background(
                Brush.verticalGradient(listOf(Color(0xFF86EFAC), HkkColors.KeroppiGreen, Color(0xFF15803D)))
            )
            .border(2.dp, HkkColors.InkDark, shape)
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = Color.White,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 10.sp
        )
    }
}

@Composable
private fun HkkBowPlayMedallion(
    isPlaying: Boolean,
    bassEnergy: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.88f else if (isPlaying) 1.03f + bassEnergy * 0.04f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "playScale"
    )
    val bowTilt by animateFloatAsState(
        targetValue = if (pressed) -14f else if (isPlaying) 6f else 0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "playBowTilt"
    )

    Box(
        modifier = modifier
            .height(54.dp)
            .scale(scale)
            .clip(RoundedCornerShape(27.dp))
            .background(
                Brush.verticalGradient(
                    if (isPlaying) listOf(Color(0xFFFF6BA3), HkkColors.CherryRed, Color(0xFF9F1239))
                    else listOf(Color(0xFFFF85B3), HkkColors.SakuraPink, Color(0xFFBE185D))
                )
            )
            .border(2.2.dp, HkkColors.InkDark, RoundedCornerShape(27.dp))
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Canvas(modifier = Modifier.size(22.dp)) {
                rotate(bowTilt) {
                    drawKittyBow(
                        center = Offset(size.width * 0.5f, size.height * 0.5f),
                        scale = size.minDimension * 0.042f,
                        bowColor = Color.White,
                        inkColor = HkkColors.InkDark
                    )
                }
            }
            Text(
                text = if (isPlaying) "PAUSE" else "PLAY",
                color = Color.White,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 13.sp
            )
        }
    }
}

// ============================================================================
// 6. DISTINCT ANIMATED SECONDARY CONTROLS
// ============================================================================
@Composable
private fun HkkSecondaryControls(
    shuffleEnabled: Boolean,
    repeatOneEnabled: Boolean,
    shuffleSpinCount: Int,
    repeatSpinCount: Int,
    eqDrawerOpen: Boolean,
    queueDrawerOpen: Boolean,
    trackCount: Int,
    onToggleShuffle: () -> Unit,
    onToggleRepeat: () -> Unit,
    onToggleEqDrawer: () -> Unit,
    onToggleQueueDrawer: () -> Unit
) {
    val shuffleAngle by animateFloatAsState(
        targetValue = shuffleSpinCount * 180f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "shuffleSpin"
    )
    val repeatAngle by animateFloatAsState(
        targetValue = repeatSpinCount * 360f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "repeatSpin"
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // 1. SAKURA SHUFFLE (spinning blossom badge)
        HkkDistinctToggleButton(
            glyph = "✿",
            label = "SHUF",
            active = shuffleEnabled,
            activeBg = HkkColors.SakuraPink,
            idleBg = Color(0xFFFFE4EE),
            shape = RoundedCornerShape(18.dp),
            glyphRotation = shuffleAngle,
            onClick = onToggleShuffle,
            modifier = Modifier.weight(1f)
        )
        // 2. FROG-HOP REPEAT (360° spinning loop badge)
        HkkDistinctToggleButton(
            glyph = "↻",
            label = "LOOP",
            active = repeatOneEnabled,
            activeBg = HkkColors.PondTeal,
            idleBg = Color(0xFFCCFBF1),
            shape = CutCornerShape(10.dp),
            glyphRotation = repeatAngle,
            onClick = onToggleRepeat,
            modifier = Modifier.weight(1f)
        )
        // 3. CANDY-STRIPE EQ BUTTON
        HkkDistinctToggleButton(
            glyph = "≡",
            label = "EQ",
            active = eqDrawerOpen,
            activeBg = HkkColors.GoldSpark,
            idleBg = Color(0xFFFEF3C7),
            shape = RoundedCornerShape(10.dp),
            glyphRotation = 0f,
            onClick = onToggleEqDrawer,
            modifier = Modifier.weight(1f)
        )
        // 4. RIBBON QUEUE BUTTON
        HkkDistinctToggleButton(
            glyph = "♪",
            label = "Q($trackCount)",
            active = queueDrawerOpen,
            activeBg = HkkColors.LavenderBerry,
            idleBg = Color(0xFFEDE9FE),
            shape = RoundedCornerShape(topStart = 16.dp, bottomEnd = 16.dp, topEnd = 6.dp, bottomStart = 6.dp),
            glyphRotation = 0f,
            onClick = onToggleQueueDrawer,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun HkkDistinctToggleButton(
    glyph: String,
    label: String,
    active: Boolean,
    activeBg: Color,
    idleBg: Color,
    shape: androidx.compose.ui.graphics.Shape,
    glyphRotation: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.86f else if (active) 1.04f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "secBtnScale"
    )
    val liftY by animateDpAsState(
        targetValue = if (pressed) 2.dp else if (active) (-2).dp else 0.dp,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "secBtnLift"
    )

    Row(
        modifier = modifier
            .height(36.dp)
            .offset(y = liftY)
            .scale(scale)
            .clip(shape)
            .background(if (active) activeBg else idleBg)
            .border(1.6.dp, HkkColors.InkDark, shape)
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = glyph,
            color = if (active) Color.White else HkkColors.InkDark,
            fontSize = 11.sp,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.rotate(glyphRotation)
        )
        Spacer(Modifier.width(3.dp))
        Text(
            text = label,
            color = if (active) Color.White else HkkColors.InkDark,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 8.5.sp,
            maxLines = 1
        )
    }
}

// ============================================================================
// 7. ANIMATED 5-BAND TACTILE EQ DRAWER (DISTINCT COLORED THUMB CAPS)
// ============================================================================
@Composable
private fun HkkEqDrawer(
    eqEnabled: Boolean,
    eqPresetName: String,
    eqBandLabels: List<String>,
    eqBandLevels: List<Float>,
    onToggleEqEnabled: () -> Unit,
    onCycleEqPreset: () -> Unit,
    onEqBandChange: (Int, Float) -> Unit
) {
    val bandColors = listOf(
        HkkColors.CherryRed,
        HkkColors.SakuraPink,
        HkkColors.GoldSpark,
        HkkColors.KeroppiGreen,
        HkkColors.PondTeal
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(HkkColors.InkDark)
            .border(1.5.dp, HkkColors.GoldSpark, RoundedCornerShape(14.dp))
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "5-BAND TACTILE EQ • ${eqPresetName.ifBlank { "CUSTOM" }.uppercase()}",
                color = Color(0xFFFDE68A),
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 8.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                HkkSpringMiniPill(
                    label = if (eqEnabled) "EQ ON" else "EQ OFF",
                    bgColor = if (eqEnabled) HkkColors.KeroppiGreen else Color(0xFF475569),
                    textColor = Color.White,
                    active = false,
                    shape = RoundedCornerShape(8.dp),
                    onClick = onToggleEqEnabled
                )
                HkkSpringMiniPill(
                    label = "PRESET",
                    bgColor = HkkColors.SakuraPink,
                    textColor = Color.White,
                    active = false,
                    shape = RoundedCornerShape(8.dp),
                    onClick = onCycleEqPreset
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(92.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            val count = minOf(eqBandLabels.size, eqBandLevels.size, 5)
            for (i in 0 until count) {
                HkkVerticalEqFader(
                    label = eqBandLabels[i],
                    level = eqBandLevels[i],
                    accentColor = bandColors[i % bandColors.size],
                    onLevelChange = { onEqBandChange(i, it) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun HkkVerticalEqFader(
    label: String,
    level: Float,
    accentColor: Color,
    onLevelChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    var dragging by remember { mutableStateOf(false) }
    val latestOnChange by rememberUpdatedState(onLevelChange)
    val thumbScale by animateFloatAsState(
        targetValue = if (dragging) 1.30f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "eqThumbScale"
    )

    Column(
        modifier = modifier.fillMaxHeight(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "%+.0f".format(level * 12f),
            color = accentColor,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 7.5.sp
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        val frac = 1f - (offset.y / size.height.toFloat()).coerceIn(0f, 1f)
                        latestOnChange((frac * 2f - 1f).coerceIn(-1f, 1f))
                    }
                }
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = { dragging = true },
                        onDragEnd = { dragging = false },
                        onDragCancel = { dragging = false },
                        onDrag = { change, _ ->
                            change.consume()
                            val frac = 1f - (change.position.y / size.height.toFloat()).coerceIn(0f, 1f)
                            latestOnChange((frac * 2f - 1f).coerceIn(-1f, 1f))
                        }
                    )
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cx = size.width * 0.5f
                val padY = 8.dp.toPx()
                val usableH = (size.height - padY * 2f).coerceAtLeast(1f)
                val norm = ((level.coerceIn(-1f, 1f) + 1f) * 0.5f)
                val thumbY = padY + (1f - norm) * usableH

                // Rail
                drawLine(Color(0xFF3F2B56), Offset(cx, padY), Offset(cx, size.height - padY), strokeWidth = 4.dp.toPx(), cap = StrokeCap.Round)
                // Active fill from center
                drawLine(accentColor, Offset(cx, size.height * 0.5f), Offset(cx, thumbY), strokeWidth = 4.dp.toPx(), cap = StrokeCap.Round)
                // Animated thumb cap
                if (dragging) {
                    drawCircle(accentColor.copy(alpha = 0.35f), 11.dp.toPx(), Offset(cx, thumbY))
                }
                drawCircle(accentColor, 6.5.dp.toPx() * thumbScale, Offset(cx, thumbY))
                drawCircle(Color.White, 2.5.dp.toPx() * thumbScale, Offset(cx, thumbY))
            }
        }
        Text(
            text = label,
            color = Color(0xFFE2D4F0),
            fontFamily = FontFamily.Monospace,
            fontSize = 7.sp
        )
    }
}

// ============================================================================
// 8. QUEUE DRAWER
// ============================================================================
@Composable
private fun HkkQueueDrawer(
    indexedTracks: List<Pair<Int, Track>>,
    currentIndex: Int,
    selectedIndex: Int,
    playlistListState: LazyListState,
    onSelectTrack: (Int) -> Unit,
    onPlayTrack: (Int) -> Unit,
    onToggleFavorite: ((Track) -> Unit)?,
    onAddFiles: () -> Unit,
    onOpenDeviceScanner: () -> Unit,
    onOpenUrlDialog: () -> Unit,
    onOpenPlaylistDialog: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(14.dp))
            .background(HkkColors.InkDark)
            .border(1.5.dp, HkkColors.LavenderBerry, RoundedCornerShape(14.dp))
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            HkkSpringMiniPill("+FILES", HkkColors.SakuraPink, Color.White, false, RoundedCornerShape(8.dp), onAddFiles)
            HkkSpringMiniPill("SCAN", HkkColors.KeroppiGreen, Color.White, false, RoundedCornerShape(8.dp), onOpenDeviceScanner)
            HkkSpringMiniPill("URL", HkkColors.PondTeal, Color.White, false, RoundedCornerShape(8.dp), onOpenUrlDialog)
            HkkSpringMiniPill("LISTS", HkkColors.LavenderBerry, Color.White, false, RoundedCornerShape(8.dp), onOpenPlaylistDialog)
        }

        if (indexedTracks.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = "NO TRACKS LOADED • TAP +FILES OR SCAN",
                    color = Color(0xFFD8B4FE),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 8.5.sp
                )
            }
        } else {
            LazyColumn(
                state = playlistListState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(vertical = 2.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                itemsIndexed(indexedTracks, key = { pos, pair -> "${pair.first}_${pair.second.sha256}_$pos" }) { _, (origIdx, tr) ->
                    val isCur = origIdx == currentIndex
                    val isSel = origIdx == selectedIndex
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                when {
                                    isCur -> Color(0xFF4C1D4B)
                                    isSel -> Color(0xFF2B1C3D)
                                    else -> Color(0xFF170E24)
                                }
                            )
                            .clickable {
                                onSelectTrack(origIdx)
                                onPlayTrack(origIdx)
                            }
                            .padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "%02d".format(origIdx + 1),
                            color = if (isCur) HkkColors.KeroppiLime else Color(0xFFA78BFA),
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 8.5.sp
                        )
                        Text(
                            text = tr.title,
                            color = if (isCur) Color.White else Color(0xFFE9D5FF),
                            fontFamily = FontFamily.Monospace,
                            fontWeight = if (isCur) FontWeight.Bold else FontWeight.Normal,
                            fontSize = 9.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (onToggleFavorite != null) {
                            Text(
                                text = "♥",
                                color = HkkColors.SakuraPink,
                                fontSize = 10.sp,
                                modifier = Modifier.clickable { onToggleFavorite(tr) }
                            )
                        }
                    }
                }
            }
        }
    }
}

// ============================================================================
// CUSTOM VECTOR ART PRIMITIVES (HELLO KITTY, KEROPPI, SIGNATURE BOW, LILY PAD)
// ============================================================================
private fun DrawScope.drawKittyBow(
    center: Offset,
    scale: Float,
    bowColor: Color,
    inkColor: Color
) {
    val s = scale.coerceAtLeast(0.4f)
    val leftLoop = Path().apply {
        moveTo(center.x - 2f * s, center.y)
        quadraticBezierTo(center.x - 10f * s, center.y - 8f * s, center.x - 10f * s, center.y)
        quadraticBezierTo(center.x - 10f * s, center.y + 8f * s, center.x - 2f * s, center.y)
        close()
    }
    val rightLoop = Path().apply {
        moveTo(center.x + 2f * s, center.y)
        quadraticBezierTo(center.x + 10f * s, center.y - 8f * s, center.x + 10f * s, center.y)
        quadraticBezierTo(center.x + 10f * s, center.y + 8f * s, center.x + 2f * s, center.y)
        close()
    }
    drawPath(leftLoop, bowColor)
    drawPath(rightLoop, bowColor)
    drawPath(leftLoop, inkColor, style = Stroke(1.6f * s.coerceAtMost(1.8f)))
    drawPath(rightLoop, inkColor, style = Stroke(1.6f * s.coerceAtMost(1.8f)))
    drawCircle(bowColor, radius = 3.2f * s, center = center)
    drawCircle(inkColor, radius = 3.2f * s, center = center, style = Stroke(1.6f * s.coerceAtMost(1.8f)))
}

private fun DrawScope.drawLilyPad(center: Offset, rx: Float, ry: Float) {
    val padPath = Path().apply {
        moveTo(center.x, center.y)
        lineTo(center.x + rx * 0.72f, center.y - ry * 0.65f)
        quadraticBezierTo(center.x + rx * 1.1f, center.y, center.x + rx * 0.65f, center.y + ry * 0.85f)
        quadraticBezierTo(center.x, center.y + ry * 1.15f, center.x - rx * 0.85f, center.y + ry * 0.72f)
        quadraticBezierTo(center.x - rx * 1.12f, center.y, center.x - rx * 0.72f, center.y - ry * 0.78f)
        quadraticBezierTo(center.x, center.y - ry * 1.08f, center.x + rx * 0.45f, center.y - ry * 0.82f)
        close()
    }
    drawPath(
        path = padPath,
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFF4ADE80), Color(0xFF16A34A), Color(0xFF166534)),
            center = center,
            radius = rx * 1.1f
        )
    )
    drawPath(padPath, HkkColors.InkDark, style = Stroke(2.2f))
}

private fun DrawScope.drawVectorHelloKitty(
    center: Offset,
    r: Float,
    blink: Boolean,
    bowTiltDeg: Float
) {
    val ink = HkkColors.InkDark
    val strokeW = (r * 0.065f).coerceIn(2f, 3.6f)

    // Left & right pointed ears
    val leftEar = Path().apply {
        moveTo(center.x - r * 0.85f, center.y - r * 0.25f)
        quadraticBezierTo(center.x - r * 0.92f, center.y - r * 1.05f, center.x - r * 0.30f, center.y - r * 0.75f)
        close()
    }
    val rightEar = Path().apply {
        moveTo(center.x + r * 0.85f, center.y - r * 0.25f)
        quadraticBezierTo(center.x + r * 0.92f, center.y - r * 1.05f, center.x + r * 0.30f, center.y - r * 0.75f)
        close()
    }
    drawPath(leftEar, Color.White)
    drawPath(rightEar, Color.White)
    drawPath(leftEar, ink, style = Stroke(strokeW))
    drawPath(rightEar, ink, style = Stroke(strokeW))

    // Oval porcelain head
    drawOval(
        color = Color.White,
        topLeft = Offset(center.x - r * 1.05f, center.y - r * 0.80f),
        size = Size(r * 2.10f, r * 1.62f)
    )
    drawOval(
        color = ink,
        topLeft = Offset(center.x - r * 1.05f, center.y - r * 0.80f),
        size = Size(r * 2.10f, r * 1.62f),
        style = Stroke(strokeW)
    )

    // Eyes (blink or glossy oval)
    val eyeY = center.y + r * 0.06f
    val eyeDx = r * 0.44f
    if (blink) {
        drawLine(ink, Offset(center.x - eyeDx - r * 0.10f, eyeY), Offset(center.x - eyeDx + r * 0.10f, eyeY), strokeW, StrokeCap.Round)
        drawLine(ink, Offset(center.x + eyeDx - r * 0.10f, eyeY), Offset(center.x + eyeDx + r * 0.10f, eyeY), strokeW, StrokeCap.Round)
    } else {
        drawOval(ink, Offset(center.x - eyeDx - r * 0.08f, eyeY - r * 0.11f), Size(r * 0.16f, r * 0.22f))
        drawOval(ink, Offset(center.x + eyeDx - r * 0.08f, eyeY - r * 0.11f), Size(r * 0.16f, r * 0.22f))
    }

    // Golden oval nose
    drawOval(HkkColors.GoldSpark, Offset(center.x - r * 0.11f, center.y + r * 0.20f), Size(r * 0.22f, r * 0.14f))
    drawOval(ink, Offset(center.x - r * 0.11f, center.y + r * 0.20f), Size(r * 0.22f, r * 0.14f), style = Stroke(strokeW * 0.65f))

    // 6 crisp whiskers
    val wOffsets = listOf(-0.08f, 0.10f, 0.28f)
    wOffsets.forEach { dy ->
        drawLine(ink, Offset(center.x - r * 0.85f, center.y + r * dy), Offset(center.x - r * 1.28f, center.y + r * (dy - 0.05f)), strokeW * 0.8f, StrokeCap.Round)
        drawLine(ink, Offset(center.x + r * 0.85f, center.y + r * dy), Offset(center.x + r * 1.28f, center.y + r * (dy - 0.05f)), strokeW * 0.8f, StrokeCap.Round)
    }

    // Signature animated Cherry-Red Bow on right ear
    val bowCenter = Offset(center.x + r * 0.56f, center.y - r * 0.58f)
    rotate(degrees = 18f + bowTiltDeg, pivot = bowCenter) {
        drawKittyBow(center = bowCenter, scale = r * 0.048f, bowColor = HkkColors.CherryRed, inkColor = ink)
    }
}

private fun DrawScope.drawVectorKeroppi(
    center: Offset,
    r: Float,
    blink: Boolean,
    excited: Boolean,
    eyeLookX: Float
) {
    val ink = HkkColors.InkDark
    val strokeW = (r * 0.065f).coerceIn(2f, 3.6f)

    // Keroppi lime-green head
    drawOval(
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFF86EFAC), Color(0xFF4ADE80), Color(0xFF22C55E)),
            startY = center.y - r * 0.7f,
            endY = center.y + r * 0.85f
        ),
        topLeft = Offset(center.x - r * 1.02f, center.y - r * 0.58f),
        size = Size(r * 2.04f, r * 1.42f)
    )
    drawOval(
        color = ink,
        topLeft = Offset(center.x - r * 1.02f, center.y - r * 0.58f),
        size = Size(r * 2.04f, r * 1.42f),
        style = Stroke(strokeW)
    )

    // Iconic huge overlapping white frog eyes
    val eyeR = r * 0.44f
    val leftEyeC = Offset(center.x - r * 0.40f, center.y - r * 0.48f)
    val rightEyeC = Offset(center.x + r * 0.40f, center.y - r * 0.48f)
    drawCircle(Color.White, eyeR, leftEyeC)
    drawCircle(Color.White, eyeR, rightEyeC)
    drawCircle(ink, eyeR, leftEyeC, style = Stroke(strokeW))
    drawCircle(ink, eyeR, rightEyeC, style = Stroke(strokeW))

    if (blink) {
        drawLine(ink, Offset(leftEyeC.x - eyeR * 0.45f, leftEyeC.y), Offset(leftEyeC.x + eyeR * 0.45f, leftEyeC.y), strokeW, StrokeCap.Round)
        drawLine(ink, Offset(rightEyeC.x - eyeR * 0.45f, rightEyeC.y), Offset(rightEyeC.x + eyeR * 0.45f, rightEyeC.y), strokeW, StrokeCap.Round)
    } else {
        val pupilR = eyeR * (if (excited) 0.40f else 0.34f)
        val pL = Offset(leftEyeC.x + eyeLookX, leftEyeC.y + eyeR * 0.06f)
        val pR = Offset(rightEyeC.x + eyeLookX, rightEyeC.y + eyeR * 0.06f)
        drawCircle(ink, pupilR, pL)
        drawCircle(ink, pupilR, pR)
        drawCircle(Color.White, pupilR * 0.32f, Offset(pL.x - pupilR * 0.28f, pL.y - pupilR * 0.28f))
        drawCircle(Color.White, pupilR * 0.32f, Offset(pR.x - pupilR * 0.28f, pR.y - pupilR * 0.28f))
    }

    // Rosy pink cheeks
    drawOval(HkkColors.SakuraPink.copy(alpha = 0.65f), Offset(center.x - r * 0.84f, center.y + r * 0.06f), Size(r * 0.34f, r * 0.22f))
    drawOval(HkkColors.SakuraPink.copy(alpha = 0.65f), Offset(center.x + r * 0.50f, center.y + r * 0.06f), Size(r * 0.34f, r * 0.22f))

    // Signature Keroppi V-smile (opens cheerfully when excited/hopping)
    val smilePath = Path().apply {
        moveTo(center.x - r * 0.46f, center.y + r * 0.22f)
        lineTo(center.x, center.y + r * (if (excited) 0.48f else 0.36f))
        lineTo(center.x + r * 0.46f, center.y + r * 0.22f)
    }
    drawPath(smilePath, ink, style = Stroke(strokeW * 0.95f, cap = StrokeCap.Round))

    // Red-and-white Keroppi bowtie collar
    drawKittyBow(
        center = Offset(center.x, center.y + r * 0.88f),
        scale = r * 0.036f,
        bowColor = HkkColors.CherryRed,
        inkColor = ink
    )
}
