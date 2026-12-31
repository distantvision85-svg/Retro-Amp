package com.retroamp.player.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.retroamp.player.data.Track
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.sin

private fun formatWcTime(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    return "%02d:%02d".format(totalSec / 60L, totalSec % 60L)
}

private enum class WarpOverlayMode {
    NONE,
    AUDIO_COIL,
    QUEUE,
    VISUALIZER
}

/**
 * USS Resonance Warp Core — High-Craft Starfleet Main Engineering Deck.
 * 100% bespoke native Compose vector chassis modeled after the ULTRA-AMP // MK-IV
 * Audio Engine console: chamfered steel-blue bulkhead header, trapezoidal telemetry strip,
 * gold-and-steel LCARS containment frame with diagonal hazard chevron rails, animated 3D
 * plasma Warp Core reactor with magnetic constriction rings and live branching lightning,
 * mirrored 10-band segmented LED frequency analyzers (32Hz–Hz), bracketed track & Warp
 * scrub panel with interactive Warp playback speed selector, glowing sculpted transport
 * pills (PREV / PLAY-PAUSE / NEXT), 5-button engineering control row (SHUFFLE, REPEAT,
 * EQ PRESET, AUDIO COIL, STANDBY), angled sub-space footer bezel, and integrated Audio
 * Coil (Volume + 5-band EQ) and Sub-Space Queue overlays.
 */
@Composable
fun WarpCoreEngineeringDeck(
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
    eqPresetName: String = "FLAT",
    eqBandLabels: List<String> = listOf("60Hz", "230Hz", "910Hz", "4kHz", "14kHz"),
    eqBandLevels: List<Float>,
    liveBands: List<Float>,
    animPhase: Float,
    playbackSpeed: Float = 1.0f,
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
    onStop: (() -> Unit)? = null,
    onNext: () -> Unit,
    onSeekMs: (Long) -> Unit,
    onVolumeChange: (Float) -> Unit,
    onToggleMute: (() -> Unit)? = null,
    onToggleShuffle: () -> Unit,
    onToggleRepeat: () -> Unit,
    onToggleEqEnabled: () -> Unit,
    onCycleEqPreset: (() -> Unit)? = null,
    onEqBandChange: (Int, Float) -> Unit,
    onSelectSpeed: ((Float) -> Unit)? = null,
    onOpenFullscreenVis: () -> Unit,
    onOpenPrefs: () -> Unit,
    onToggleChat: () -> Unit,
    onAddFiles: () -> Unit,
    onOpenDeviceScanner: () -> Unit,
    onOpenUrlDialog: () -> Unit,
    onOpenPlaylistDialog: () -> Unit,
    onCloseApp: () -> Unit,
    visState: UnifiedVisualizerState = UnifiedVisualizerState(),
    onPrevVisPreset: () -> Unit = {},
    onCycleVisPreset: () -> Unit = {},
    onSelectVisPreset: (Int) -> Unit = {}
) {
    // Starfleet Main Engineering Palette (WCAG AA/AAA verified on obsidian dark surfaces)
    val hullVoid = Color(0xFF04070D)
    val hullMid = Color(0xFF08101B)
    val hullDeep = Color(0xFF050A12)
    val bulkheadTop = Color(0xFF1A314A)
    val bulkheadBot = Color(0xFF0F1E30)
    val steelPanel = Color(0xFF14263B)
    val steelRib = Color(0xFF2B4D6E)
    val panelDark = Color(0xFF0B1624)
    val warpCyan = Color(0xFF4AD2FF)
    val warpCyanBright = Color(0xFF8CE8FF)
    val warpWhite = Color(0xFFE6FAFF)
    val engGold = Color(0xFFE89E2C)
    val engGoldBright = Color(0xFFFFBC52)
    val engGoldDim = Color(0xFF8A5A14)
    val telemetrySlate = Color(0xFF96B5CE)
    val telemetryMuted = Color(0xFF6B8BA6)

    var overlayMode by remember { mutableStateOf(WarpOverlayMode.NONE) }
    var lastNonZeroVolume by remember { mutableStateOf(volume.coerceAtLeast(0.5f)) }
    if (volume > 0.01f) lastNonZeroVolume = volume

    val safeDuration = durationMs.coerceAtLeast(1L)
    val bassEnergy = ((liveBands.getOrElse(0) { 0.08f } + liveBands.getOrElse(1) { 0.08f }) * 0.5f).coerceIn(0f, 1f)
    val avgEnergy = remember(liveBands.size, animPhase) {
        if (liveBands.isEmpty()) 0.08f else (liveBands.sum() / liveBands.size).coerceIn(0f, 1f)
    }

    // Live engineering telemetry derived from audio & playback state
    val coreStabilityPct = if (!isPlaying) 100 else (100 - (bassEnergy * 5f).toInt()).coerceIn(94, 100)
    val resonanceLabel = when {
        !isPlaying -> "STANDBY"
        bassEnergy > 0.72f -> "OVERDRIVE"
        eqEnabled -> "HARMONIC"
        else -> "OPTIMAL"
    }
    val freqBins = remember { listOf("32 Hz", "64 Hz", "125 Hz", "250 Hz", "432 Hz", "500 Hz", "1.0 kHz", "2.0 kHz", "4.0 kHz", "8.0 kHz") }
    val audioFluxLabel = if (!isPlaying) {
        "432 Hz"
    } else {
        var maxIdx = 4
        var maxVal = 0f
        for (i in 0 until minOf(10, liveBands.size)) {
            if (liveBands[i] > maxVal) {
                maxVal = liveBands[i]
                maxIdx = i
            }
        }
        freqBins.getOrElse(maxIdx) { "432 Hz" }
    }
    val computedDb = remember(volume, eqEnabled, eqBandLevels) {
        val volDb = if (volume <= 0.01f) -40.0 else (20.0 * log10(volume.toDouble().coerceIn(0.01, 1.0)))
        val eqAvg = if (eqEnabled && eqBandLevels.isNotEmpty()) {
            eqBandLevels.map { it.toDouble() }.average() * 6.0
        } else {
            0.0
        }
        (volDb * 0.25 + eqAvg).coerceIn(-18.0, 12.0)
    }
    val dbGainLabel = if (computedDb >= 0.0) "+%.1f dB".format(computedDb) else "%.1f dB".format(computedDb)

    val bitrateLabel = remember(activeTrack) {
        val tr = activeTrack
        when {
            tr == null -> "BITRATE: 32-BIT LOSSLESS / 96KHZ"
            tr.isStream -> "STREAM: SUB-SPACE LIVE LINK"
            tr.bitrateKbps > 0 && tr.sampleRateKhz > 0 ->
                "BITRATE: ${tr.bitrateKbps} KBPS / ${tr.sampleRateKhz}KHZ"
            tr.bitrateKbps > 0 ->
                "BITRATE: ${tr.bitrateKbps} KBPS / 48KHZ"
            else -> "BITRATE: 32-BIT LOSSLESS / 96KHZ"
        }
    }

    val speedSteps = remember { listOf(0.75f, 1.0f, 1.25f, 1.5f) }
    val warpSpeedText = remember(playbackSpeed) {
        val rounded = "%.2f".format(playbackSpeed).trimEnd('0')
        val clean = if (rounded.endsWith(".")) "${rounded}0" else rounded
        "PLAYBACK SPEED: WARP $clean"
    }

    val wcAssets = rememberWarpCoreAssets()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(hullVoid, hullMid, hullDeep)))
            .systemBarsPadding()
    ) {
        wcAssets.hullBackdrop?.let { hullImg ->
            Image(
                bitmap = hullImg,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alpha = 0.88f,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x55060D17))
            )
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            // 1. TOP STARFLEET ENGINEERING BULKHEAD HEADER + TRAPEZOIDAL TELEMETRY STRIP
            WcEngineeringHeader(
                assets = wcAssets,
                isPlaying = isPlaying,
                bitrateLabel = bitrateLabel,
                showToolsDock = showToolsDock,
                visOpen = overlayMode == WarpOverlayMode.VISUALIZER,
                showChat = showChat,
                communityEnabled = communityEnabled,
                readyUpdateTag = readyUpdateTag,
                bulkheadTop = bulkheadTop,
                bulkheadBot = bulkheadBot,
                steelRib = steelRib,
                warpCyan = warpCyan,
                engGold = engGold,
                telemetrySlate = telemetrySlate,
                onBrandTap = { overlayMode = WarpOverlayMode.NONE },
                onToggleToolsDock = { onToggleToolsDock?.invoke() ?: onOpenPrefs() },
                onToggleVisualizer = {
                    overlayMode = if (overlayMode == WarpOverlayMode.VISUALIZER) {
                        WarpOverlayMode.NONE
                    } else {
                        if (warpVisModeForPreset(visState.presetIndex) == null) {
                            onSelectVisPreset(VIS_PRESET_WARP_PLASMA)
                        }
                        WarpOverlayMode.VISUALIZER
                    }
                },
                onInstallReadyUpdate = onInstallReadyUpdate,
                onOpenPrefs = onOpenPrefs,
                onOpenScanner = onOpenDeviceScanner,
                onToggleChat = onToggleChat,
                onCloseApp = onCloseApp
            )

            // Optional inline Tools Dock when toggled
            if (showToolsDock && inlineToolsDock != null) {
                inlineToolsDock()
            }

            // 2. MAIN WARP CORE CHAMBER (OR ACTIVE OVERLAY: AUDIO COIL / SUB-SPACE QUEUE)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                when (overlayMode) {
                    WarpOverlayMode.NONE -> {
                        WcWarpCoreChamber(
                            assets = wcAssets,
                            isPlaying = isPlaying,
                            liveBands = liveBands,
                            animPhase = animPhase,
                            bassEnergy = bassEnergy,
                            avgEnergy = avgEnergy,
                            coreStabilityPct = coreStabilityPct,
                            resonanceLabel = resonanceLabel,
                            audioFluxLabel = audioFluxLabel,
                            dbGainLabel = dbGainLabel,
                            warpCyan = warpCyan,
                            warpCyanBright = warpCyanBright,
                            warpWhite = warpWhite,
                            engGold = engGold,
                            engGoldBright = engGoldBright,
                            steelRib = steelRib,
                            telemetrySlate = telemetrySlate,
                            onTapCore = {
                                if (warpVisModeForPreset(visState.presetIndex) == null) {
                                    onSelectVisPreset(VIS_PRESET_WARP_PLASMA)
                                }
                                overlayMode = WarpOverlayMode.VISUALIZER
                            },
                            onTapSpectrum = { overlayMode = WarpOverlayMode.AUDIO_COIL },
                            onTapLeftChevron = { overlayMode = WarpOverlayMode.QUEUE },
                            onTapRightChevron = { overlayMode = WarpOverlayMode.AUDIO_COIL }
                        )
                    }
                    WarpOverlayMode.AUDIO_COIL -> {
                        WcAudioCoilOverlay(
                            assets = wcAssets,
                            volume = volume,
                            eqEnabled = eqEnabled,
                            eqPresetName = eqPresetName,
                            eqBandLabels = eqBandLabels,
                            eqBandLevels = eqBandLevels,
                            panelDark = panelDark,
                            steelPanel = steelPanel,
                            steelRib = steelRib,
                            warpCyan = warpCyan,
                            engGold = engGold,
                            telemetrySlate = telemetrySlate,
                            onVolumeChange = onVolumeChange,
                            onToggleMute = {
                                if (onToggleMute != null) {
                                    onToggleMute()
                                } else {
                                    if (volume > 0.01f) onVolumeChange(0f) else onVolumeChange(lastNonZeroVolume)
                                }
                            },
                            onToggleEqEnabled = onToggleEqEnabled,
                            onCycleEqPreset = { onCycleEqPreset?.invoke() ?: onToggleEqEnabled() },
                            onEqBandChange = onEqBandChange,
                            onFlatReset = {
                                for (i in 0 until minOf(5, eqBandLevels.size)) {
                                    onEqBandChange(i, 0f)
                                }
                            },
                            onClose = { overlayMode = WarpOverlayMode.NONE }
                        )
                    }
                    WarpOverlayMode.QUEUE -> {
                        WcSubSpaceQueueOverlay(
                            assets = wcAssets,
                            indexedTracks = indexedTracks,
                            currentIndex = currentIndex,
                            selectedIndex = selectedIndex,
                            isPlaying = isPlaying,
                            animPhase = animPhase,
                            playlistListState = playlistListState,
                            panelDark = panelDark,
                            steelPanel = steelPanel,
                            steelRib = steelRib,
                            warpCyan = warpCyan,
                            engGold = engGold,
                            telemetrySlate = telemetrySlate,
                            onSelectTrack = onSelectTrack,
                            onPlayTrack = onPlayTrack,
                            onToggleFavorite = onToggleFavorite,
                            onAddFiles = onAddFiles,
                            onOpenDeviceScanner = onOpenDeviceScanner,
                            onOpenUrlDialog = onOpenUrlDialog,
                            onOpenPlaylistDialog = onOpenPlaylistDialog,
                            onOpenPrefs = onOpenPrefs,
                            onClose = { overlayMode = WarpOverlayMode.NONE }
                        )
                    }
                    WarpOverlayMode.VISUALIZER -> {
                        WcVisualizerOverlay(
                            assets = wcAssets,
                            isPlaying = isPlaying,
                            visState = visState,
                            panelDark = panelDark,
                            warpCyan = warpCyan,
                            engGold = engGold,
                            engGoldBright = engGoldBright,
                            telemetrySlate = telemetrySlate,
                            onPrevVisPreset = onPrevVisPreset,
                            onCycleVisPreset = onCycleVisPreset,
                            onSelectVisPreset = onSelectVisPreset,
                            onOpenFullscreenVis = onOpenFullscreenVis,
                            onClose = { overlayMode = WarpOverlayMode.NONE }
                        )
                    }
                }
            }

            // 3. BRACKETED NOW-PLAYING TRACK & WARP SCRUB PANEL
            WcNowPlayingModule(
                assets = wcAssets,
                activeTrack = activeTrack,
                activeLyric = activeLyric,
                positionMs = positionMs,
                durationMs = safeDuration,
                progress = progress,
                warpSpeedText = warpSpeedText,
                panelDark = panelDark,
                steelRib = steelRib,
                warpCyan = warpCyan,
                warpCyanBright = warpCyanBright,
                engGold = engGold,
                engGoldBright = engGoldBright,
                telemetrySlate = telemetrySlate,
                onSeekFraction = { frac ->
                    if (activeTrack?.isStream != true) {
                        onSeekMs((frac.coerceIn(0f, 1f) * safeDuration).toLong())
                    }
                },
                onCycleSpeed = {
                    val nextIdx = (speedSteps.indexOfFirst { abs(it - playbackSpeed) < 0.05f } + 1) % speedSteps.size
                    onSelectSpeed?.invoke(speedSteps[nextIdx])
                },
                onTapTrackInfo = {
                    overlayMode = if (overlayMode == WarpOverlayMode.QUEUE) WarpOverlayMode.NONE else WarpOverlayMode.QUEUE
                }
            )

            // 4. PRIMARY TRANSPORT ROW (PREV // PLAY / PAUSE // NEXT)
            WcPrimaryTransportRow(
                assets = wcAssets,
                isPlaying = isPlaying,
                warpCyan = warpCyan,
                warpCyanBright = warpCyanBright,
                engGold = engGold,
                engGoldBright = engGoldBright,
                engGoldDim = engGoldDim,
                onPrev = onPrev,
                onPlayPause = onPlayPause,
                onNext = onNext
            )

            // 5. SECONDARY ENGINEERING CONTROL ROW (SHUFFLE, REPEAT, EQ PRESET, AUDIO COIL, STANDBY)
            WcSecondaryControlRow(
                assets = wcAssets,
                shuffleEnabled = shuffleEnabled,
                repeatOneEnabled = repeatOneEnabled,
                eqEnabled = eqEnabled,
                eqPresetName = eqPresetName,
                audioCoilOpen = overlayMode == WarpOverlayMode.AUDIO_COIL,
                isStandby = !isPlaying,
                warpCyan = warpCyan,
                engGold = engGold,
                engGoldBright = engGoldBright,
                engGoldDim = engGoldDim,
                onToggleShuffle = onToggleShuffle,
                onToggleRepeat = onToggleRepeat,
                onEqPresetClick = {
                    if (onCycleEqPreset != null) {
                        onCycleEqPreset()
                    } else {
                        onToggleEqEnabled()
                    }
                },
                onAudioCoilClick = {
                    overlayMode = if (overlayMode == WarpOverlayMode.AUDIO_COIL) {
                        WarpOverlayMode.NONE
                    } else {
                        WarpOverlayMode.AUDIO_COIL
                    }
                },
                onStandbyClick = {
                    if (onStop != null) {
                        onStop()
                    } else if (isPlaying) {
                        onPlayPause()
                    }
                }
            )

            // 6. BOTTOM ENGINEERING FOOTER BEZEL (TAPPABLE FOR SUB-SPACE QUEUE)
            WcBottomEngineeringBezel(
                trackCount = indexedTracks.size,
                queueOpen = overlayMode == WarpOverlayMode.QUEUE,
                bulkheadTop = bulkheadTop,
                bulkheadBot = bulkheadBot,
                steelRib = steelRib,
                warpCyan = warpCyan,
                engGold = engGold,
                telemetryMuted = telemetryMuted,
                onToggleQueue = {
                    overlayMode = if (overlayMode == WarpOverlayMode.QUEUE) {
                        WarpOverlayMode.NONE
                    } else {
                        WarpOverlayMode.QUEUE
                    }
                }
            )
        }
    }
}

// ============================================================================
// 1. TOP ENGINEERING BULKHEAD HEADER & TRAPEZOIDAL TELEMETRY STRIP
// ============================================================================
@Composable
private fun WcEngineeringHeader(
    assets: WarpCoreAssetPack,
    isPlaying: Boolean,
    bitrateLabel: String,
    showToolsDock: Boolean,
    visOpen: Boolean,
    showChat: Boolean,
    communityEnabled: Boolean,
    readyUpdateTag: String?,
    bulkheadTop: Color,
    bulkheadBot: Color,
    steelRib: Color,
    warpCyan: Color,
    engGold: Color,
    telemetrySlate: Color,
    onBrandTap: () -> Unit,
    onToggleToolsDock: () -> Unit,
    onToggleVisualizer: () -> Unit,
    onInstallReadyUpdate: (() -> Unit)?,
    onOpenPrefs: () -> Unit,
    onOpenScanner: () -> Unit,
    onToggleChat: () -> Unit,
    onCloseApp: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        // Main Bulkhead Plate
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 2.dp, bottomEnd = 2.dp))
                .background(Brush.verticalGradient(listOf(bulkheadTop, bulkheadBot)))
                .border(1.dp, steelRib.copy(alpha = 0.7f), RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 2.dp, bottomEnd = 2.dp))
        ) {
            assets.panelConsolePlate?.let { plate ->
                Image(
                    bitmap = plate,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    alpha = 0.36f,
                    modifier = Modifier.matchParentSize()
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Text(
                    text = buildAnnotatedString {
                        withStyle(SpanStyle(color = engGold, fontWeight = FontWeight.Black)) {
                            append("ULTRA")
                        }
                        withStyle(SpanStyle(color = telemetrySlate, fontWeight = FontWeight.Bold)) {
                            append("-")
                        }
                        withStyle(SpanStyle(color = warpCyan, fontWeight = FontWeight.Black)) {
                            append("AMP")
                        }
                    },
                    fontFamily = WarpCoreFont,
                    fontSize = 21.sp,
                    letterSpacing = 2.2.sp,
                    maxLines = 1,
                    modifier = Modifier.clickable { onBrandTap() }
                )
            }
        }

        // Sub-Header Angled Trapezoidal Telemetry Strip + Compact System Controls
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(24.dp)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val notchHalf = w * 0.065f
                val cx = w * 0.5f

                // Left angled plate
                val leftPlate = Path().apply {
                    moveTo(0f, 0f)
                    lineTo(cx - notchHalf + 6f, 0f)
                    lineTo(cx - notchHalf - 10f, h)
                    lineTo(0f, h)
                    close()
                }
                drawPath(leftPlate, Brush.verticalGradient(listOf(Color(0xFF172B42), Color(0xFF0D1B2B))))
                drawLine(steelRib.copy(alpha = 0.7f), Offset(0f, 0.8f), Offset(cx - notchHalf + 6f, 0.8f), strokeWidth = 1.2f)
                drawLine(steelRib.copy(alpha = 0.5f), Offset(0f, h - 0.8f), Offset(cx - notchHalf - 10f, h - 0.8f), strokeWidth = 1.2f)
                drawLine(steelRib.copy(alpha = 0.8f), Offset(cx - notchHalf + 6f, 0.8f), Offset(cx - notchHalf - 10f, h - 0.8f), strokeWidth = 1.4f)

                // Right angled plate
                val rightPlate = Path().apply {
                    moveTo(cx + notchHalf - 6f, 0f)
                    lineTo(w, 0f)
                    lineTo(w, h)
                    lineTo(cx + notchHalf + 10f, h)
                    close()
                }
                drawPath(rightPlate, Brush.verticalGradient(listOf(Color(0xFF172B42), Color(0xFF0D1B2B))))
                drawLine(steelRib.copy(alpha = 0.7f), Offset(cx + notchHalf - 6f, 0.8f), Offset(w, 0.8f), strokeWidth = 1.2f)
                drawLine(steelRib.copy(alpha = 0.5f), Offset(cx + notchHalf + 10f, h - 0.8f), Offset(w, h - 0.8f), strokeWidth = 1.2f)
                drawLine(steelRib.copy(alpha = 0.8f), Offset(cx + notchHalf - 6f, 0.8f), Offset(cx + notchHalf + 10f, h - 0.8f), strokeWidth = 1.4f)

                // Center gold telemetry notch bar
                drawRoundRect(
                    color = engGold,
                    topLeft = Offset(cx - notchHalf * 0.65f, h * 0.38f),
                    size = Size(notchHalf * 1.3f, h * 0.26f),
                    cornerRadius = CornerRadius(2f, 2f)
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    WcMiniMicroChip(
                        label = if (showToolsDock) "DOCK" else "SYS",
                        active = showToolsDock,
                        accent = warpCyan,
                        onClick = onToggleToolsDock
                    )
                    WcMiniMicroChip(
                        label = "VIS",
                        active = visOpen,
                        accent = engGold,
                        onClick = onToggleVisualizer
                    )
                    if (!readyUpdateTag.isNullOrBlank() && onInstallReadyUpdate != null) {
                        WcMiniMicroChip(
                            label = "UPD",
                            active = true,
                            accent = engGold,
                            onClick = onInstallReadyUpdate
                        )
                    }
                    Text(
                        text = if (isPlaying) "SYSTEM: ACTIVE // FREQ MATRIX" else "SYSTEM: STANDBY // FREQ MATRIX",
                        color = telemetrySlate,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 7.2.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.clickable { onOpenPrefs() }
                    )
                }

                Spacer(modifier = Modifier.width(34.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        text = bitrateLabel,
                        color = telemetrySlate,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 7.0.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.End,
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onOpenScanner() }
                    )
                    if (communityEnabled) {
                        WcMiniMicroChip(
                            label = "COM",
                            active = showChat,
                            accent = warpCyan,
                            onClick = onToggleChat
                        )
                    }
                    WcMiniMicroChip(
                        label = "CFG",
                        active = false,
                        accent = engGold,
                        onClick = onOpenPrefs
                    )
                    WcMiniMicroChip(
                        label = "✕",
                        active = false,
                        accent = Color(0xFFFF6B6B),
                        onClick = onCloseApp
                    )
                }
            }
        }
    }
}

@Composable
private fun WcMiniMicroChip(
    label: String,
    active: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(3.dp))
            .background(if (active) accent.copy(alpha = 0.28f) else Color(0xFF0A1624))
            .border(0.8.dp, if (active) accent else accent.copy(alpha = 0.45f), RoundedCornerShape(3.dp))
            .clickable { onClick() }
            .padding(horizontal = 4.dp, vertical = 1.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (active) Color.White else accent,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 6.8.sp,
            maxLines = 1
        )
    }
}

// ============================================================================
// 2. MAIN WARP CORE CHAMBER: LCARS FRAME + TELEMETRY + 3D REACTOR + 10-BAND LEDS
// ============================================================================
@Composable
private fun WcWarpCoreChamber(
    assets: WarpCoreAssetPack,
    isPlaying: Boolean,
    liveBands: List<Float>,
    animPhase: Float,
    bassEnergy: Float,
    avgEnergy: Float,
    coreStabilityPct: Int,
    resonanceLabel: String,
    audioFluxLabel: String,
    dbGainLabel: String,
    warpCyan: Color,
    warpCyanBright: Color,
    warpWhite: Color,
    engGold: Color,
    engGoldBright: Color,
    steelRib: Color,
    telemetrySlate: Color,
    onTapCore: () -> Unit,
    onTapSpectrum: () -> Unit,
    onTapLeftChevron: () -> Unit,
    onTapRightChevron: () -> Unit
) {
    val freqLabels = remember { listOf("32", "64", "125", "250", "500", "1k", "2k", "4k", "8k", "Hz") }

    BoxWithConstraints(
        modifier = Modifier.fillMaxSize()
    ) {
        val chamberWidth = maxWidth
        // Layer 0: Photorealistic HD Warp Core Chamber Backdrop & Beat-Reactive Reactor Column
        assets.reactorChamberBg?.let { chamberImg ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 14.dp, vertical = 8.dp)
                    .clip(RoundedCornerShape(14.dp))
            ) {
                Image(
                    bitmap = chamberImg,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    alpha = 0.78f,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    Color(0xA606101B),
                                    Color(0x3306101B),
                                    Color(0xA606101B)
                                )
                            )
                        )
                )
            }
        }
        assets.reactorCoreColumn?.let { coreImg ->
            val coreScale = if (isPlaying) 1f + bassEnergy * 0.035f else 1f
            Image(
                bitmap = coreImg,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                alpha = if (isPlaying) (0.86f + bassEnergy * 0.14f).coerceIn(0.86f, 1f) else 0.76f,
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxWidth(0.32f)
                    .fillMaxHeight(0.88f)
                    .graphicsLayer {
                        scaleX = coreScale
                        scaleY = coreScale
                    }
            )
        }
        // Layer A: Outer Gold-and-Steel LCARS Containment Frame + Side Hazard Rails + Live Plasma Energy Pulse
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawLcarsContainmentFrame(
                engGold = engGold,
                steelRib = steelRib,
                warpCyan = warpCyan,
                pulse = if (isPlaying) 0.7f + bassEnergy * 0.3f else 0.45f
            )

            drawWarpCoreReactor(
                isPlaying = isPlaying,
                animPhase = animPhase,
                bassEnergy = bassEnergy,
                avgEnergy = avgEnergy,
                warpCyan = warpCyan,
                warpCyanBright = warpCyanBright,
                warpWhite = warpWhite,
                engGold = engGold,
                steelRib = steelRib
            )
        }

        // Layer B: Interactive Left & Right Glowing Cyan Chevron Hit Zones
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .size(width = 26.dp, height = 54.dp)
                .clickable { onTapLeftChevron() }
        )
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .size(width = 26.dp, height = 54.dp)
                .clickable { onTapRightChevron() }
        )

        // Layer C: Center Core Tap Target (opens Fullscreen Visualizer)
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth(0.32f)
                .fillMaxHeight(0.88f)
                .clickable { onTapCore() }
        )

        // Layer D: Left & Right Telemetry Readouts + Twin Mirrored 10-Band Segmented Analyzers
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 22.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // LEFT WING: CORE STABILITY / RESONANCE + LEFT MIRRORED 10-BAND ANALYZER
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(top = 6.dp, bottom = 10.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Column {
                        Text(
                            text = "CORE STABILITY:",
                            color = telemetrySlate,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Medium,
                            fontSize = 8.sp,
                            maxLines = 1
                        )
                        Text(
                            text = "$coreStabilityPct%",
                            color = warpCyanBright,
                            fontFamily = FontFamily.SansSerif,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 14.sp,
                            maxLines = 1
                        )
                    }
                    Column {
                        Text(
                            text = "RESONANCE:",
                            color = telemetrySlate,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Medium,
                            fontSize = 8.sp,
                            maxLines = 1
                        )
                        Text(
                            text = resonanceLabel,
                            color = if (resonanceLabel == "OVERDRIVE") engGoldBright else warpCyan,
                            fontFamily = FontFamily.SansSerif,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 12.5.sp,
                            maxLines = 1
                        )
                    }
                }

                // Left 10-Band Segmented LED Spectrum Analyzer (grows left, labels on right)
                WcMirroredSpectrumColumn(
                    freqLabels = freqLabels,
                    liveBands = liveBands,
                    isPlaying = isPlaying,
                    animPhase = animPhase,
                    isLeftSide = true,
                    warpCyan = warpCyan,
                    engGold = engGold,
                    telemetrySlate = telemetrySlate,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(top = 8.dp)
                        .clickable { onTapSpectrum() }
                )
            }

            // Center Spacer reserving room for the 3D Warp Core Reactor Column
            Spacer(modifier = Modifier.width(chamberWidth * 0.34f))

            // RIGHT WING: AUDIO FLUX / DB GAIN + RIGHT MIRRORED 10-BAND ANALYZER
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(top = 6.dp, bottom = 10.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End
            ) {
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "AUDIO FLUX:",
                            color = telemetrySlate,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Medium,
                            fontSize = 8.sp,
                            maxLines = 1
                        )
                        Text(
                            text = audioFluxLabel,
                            color = warpCyanBright,
                            fontFamily = FontFamily.SansSerif,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 14.sp,
                            maxLines = 1
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "DB GAIN:",
                            color = telemetrySlate,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Medium,
                            fontSize = 8.sp,
                            maxLines = 1
                        )
                        Text(
                            text = dbGainLabel,
                            color = warpCyan,
                            fontFamily = FontFamily.SansSerif,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 12.5.sp,
                            maxLines = 1
                        )
                    }
                }

                // Right 10-Band Segmented LED Spectrum Analyzer (labels on left, grows right)
                WcMirroredSpectrumColumn(
                    freqLabels = freqLabels,
                    liveBands = liveBands,
                    isPlaying = isPlaying,
                    animPhase = animPhase,
                    isLeftSide = false,
                    warpCyan = warpCyan,
                    engGold = engGold,
                    telemetrySlate = telemetrySlate,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(top = 8.dp)
                        .clickable { onTapSpectrum() }
                )
            }
        }
    }
}

@Composable
private fun WcMirroredSpectrumColumn(
    freqLabels: List<String>,
    liveBands: List<Float>,
    isPlaying: Boolean,
    animPhase: Float,
    isLeftSide: Boolean,
    warpCyan: Color,
    engGold: Color,
    telemetrySlate: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.SpaceEvenly
    ) {
        for (i in freqLabels.indices) {
            // Map 10 rows to 16 liveBands with slight stereo variation between Left & Right
            val bandIdx = ((i * 15) / 9).coerceIn(0, 15)
            val raw = liveBands.getOrElse(bandIdx) { 0.1f }
            // Signature idle bell-curve silhouette when paused (matching sample image's iconic shape!)
            val idleProfile = when (i) {
                0 -> 0.14f
                1 -> 0.24f
                2 -> 0.36f
                3 -> 0.56f
                4 -> 0.72f
                5 -> 0.84f
                6 -> 0.92f
                7 -> 0.74f
                8 -> 0.68f
                else -> 0.80f
            }
            val stereoJitter = if (isLeftSide) {
                sin(animPhase * 0.9f + i * 0.7f) * 0.08f
            } else {
                cos(animPhase * 0.85f + i * 0.65f) * 0.08f
            }
            val level = if (isPlaying) {
                (raw * 0.85f + idleProfile * 0.22f + stereoJitter).coerceIn(0.10f, 1.0f)
            } else {
                (idleProfile * (0.94f + 0.06f * sin(animPhase * 0.5f + i * 0.5f))).coerceIn(0.10f, 0.95f)
            }
            // Exact color zones from sample image: 32–125 cyan, 250–2k amber gold, 4k–Hz cyan
            val barColor = if (i in 3..6) engGold else warpCyan

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (!isLeftSide) {
                    Text(
                        text = freqLabels[i],
                        color = telemetrySlate.copy(alpha = 0.85f),
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 7.5.sp,
                        maxLines = 1,
                        modifier = Modifier.width(22.dp),
                        textAlign = TextAlign.Start
                    )
                }

                Canvas(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    val w = size.width
                    val h = size.height
                    val midY = h * 0.5f
                    // Subtle horizontal engineering grid line
                    drawLine(
                        color = telemetrySlate.copy(alpha = 0.22f),
                        start = Offset(0f, h * 0.14f),
                        end = Offset(w, h * 0.14f),
                        strokeWidth = 0.8f
                    )
                    val totalSegs = 14
                    val activeSegs = (level * totalSegs).toInt().coerceIn(1, totalSegs)
                    val segPitch = w / totalSegs
                    val segW = (segPitch * 0.62f).coerceAtLeast(1.8f)
                    val segH = (h * 0.64f).coerceAtLeast(3.5f)
                    val topY = midY - segH * 0.42f

                    for (s in 0 until activeSegs) {
                        val x = if (isLeftSide) {
                            w - (s + 1) * segPitch + (segPitch - segW) * 0.5f
                        } else {
                            s * segPitch + (segPitch - segW) * 0.5f
                        }
                        val fade = (1f - (s.toFloat() / totalSegs) * 0.22f).coerceIn(0.65f, 1f)
                        drawRoundRect(
                            color = barColor.copy(alpha = fade),
                            topLeft = Offset(x, topY),
                            size = Size(segW, segH),
                            cornerRadius = CornerRadius(1.2f, 1.2f)
                        )
                    }
                }

                if (isLeftSide) {
                    Text(
                        text = freqLabels[i],
                        color = telemetrySlate.copy(alpha = 0.85f),
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 7.5.sp,
                        maxLines = 1,
                        modifier = Modifier.width(22.dp),
                        textAlign = TextAlign.End
                    )
                }
            }
        }
    }
}

private fun DrawScope.drawLcarsContainmentFrame(
    engGold: Color,
    steelRib: Color,
    warpCyan: Color,
    pulse: Float
) {
    val w = size.width
    val h = size.height
    val inset = 6.dp.toPx()
    val railW = 5.5.dp.toPx()
    val elbowR = 18.dp.toPx()

    // Subtle dark inner reactor backdrop vignette
    drawRoundRect(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFF0A1D30).copy(alpha = 0.55f), Color.Transparent),
            center = Offset(w * 0.5f, h * 0.5f),
            radius = maxOf(w, h) * 0.55f
        ),
        topLeft = Offset(inset, inset),
        size = Size(w - inset * 2f, h - inset * 2f),
        cornerRadius = CornerRadius(elbowR, elbowR)
    )

    // Top-Left Gold LCARS Elbow
    val tlGold = Path().apply {
        moveTo(inset, h * 0.22f)
        lineTo(inset, inset + elbowR)
        quadraticBezierTo(inset, inset, inset + elbowR, inset)
        lineTo(w * 0.16f, inset)
    }
    drawPath(tlGold, engGold.copy(alpha = 0.9f), style = Stroke(width = railW, cap = StrokeCap.Butt))
    // Top-Left Steel Accent Bar
    drawLine(steelRib, Offset(w * 0.18f, inset), Offset(w * 0.27f, inset), strokeWidth = railW)

    // Top-Right Gold LCARS Elbow
    val trGold = Path().apply {
        moveTo(w - inset, h * 0.22f)
        lineTo(w - inset, inset + elbowR)
        quadraticBezierTo(w - inset, inset, w - inset - elbowR, inset)
        lineTo(w * 0.84f, inset)
    }
    drawPath(trGold, engGold.copy(alpha = 0.9f), style = Stroke(width = railW, cap = StrokeCap.Butt))
    // Top-Right Steel Accent Bar
    drawLine(steelRib, Offset(w * 0.73f, inset), Offset(w * 0.82f, inset), strokeWidth = railW)

    // Bottom-Left Gold LCARS Elbow
    val blGold = Path().apply {
        moveTo(inset, h * 0.78f)
        lineTo(inset, h - inset - elbowR)
        quadraticBezierTo(inset, h - inset, inset + elbowR, h - inset)
        lineTo(w * 0.24f, h - inset)
    }
    drawPath(blGold, engGold.copy(alpha = 0.9f), style = Stroke(width = railW, cap = StrokeCap.Butt))

    // Bottom-Right Gold LCARS Elbow
    val brGold = Path().apply {
        moveTo(w - inset, h * 0.78f)
        lineTo(w - inset, h - inset - elbowR)
        quadraticBezierTo(w - inset, h - inset, w - inset - elbowR, h - inset)
        lineTo(w * 0.76f, h - inset)
    }
    drawPath(brGold, engGold.copy(alpha = 0.9f), style = Stroke(width = railW, cap = StrokeCap.Butt))

    // Left & Right Vertical Steel Mid Rails
    drawLine(steelRib.copy(alpha = 0.85f), Offset(inset, h * 0.25f), Offset(inset, h * 0.75f), strokeWidth = railW * 0.82f)
    drawLine(steelRib.copy(alpha = 0.85f), Offset(w - inset, h * 0.25f), Offset(w - inset, h * 0.75f), strokeWidth = railW * 0.82f)

    // Left & Right Diagonal Gold Hazard Chevrons flanking center cyan pointers
    val chevronW = 8.dp.toPx()
    val midY = h * 0.5f
    val gapFromCenter = 16.dp.toPx()
    for (side in listOf(-1, 1)) {
        val baseX = if (side == -1) inset + railW * 0.75f else w - inset - railW * 0.75f
        val innerX = if (side == -1) baseX + chevronW else baseX - chevronW

        // Top hazard stripes (5 diagonal bars)
        for (k in 0 until 5) {
            val y = midY - gapFromCenter - 8.dp.toPx() - k * 8.dp.toPx()
            drawLine(
                color = engGold.copy(alpha = 0.78f),
                start = Offset(baseX, y - 4.dp.toPx()),
                end = Offset(innerX, y + 2.dp.toPx()),
                strokeWidth = 3.dp.toPx()
            )
        }
        // Bottom hazard stripes (5 diagonal bars)
        for (k in 0 until 5) {
            val y = midY + gapFromCenter + 8.dp.toPx() + k * 8.dp.toPx()
            drawLine(
                color = engGold.copy(alpha = 0.78f),
                start = Offset(baseX, y + 4.dp.toPx()),
                end = Offset(innerX, y - 2.dp.toPx()),
                strokeWidth = 3.dp.toPx()
            )
        }

        // Glowing Inward-Pointing Cyan Triangle Indicator
        val triSize = 8.dp.toPx()
        val tipX = if (side == -1) baseX + triSize * 1.15f else baseX - triSize * 1.15f
        val triPath = Path().apply {
            moveTo(baseX, midY - triSize * 0.85f)
            lineTo(tipX, midY)
            lineTo(baseX, midY + triSize * 0.85f)
            close()
        }
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(warpCyan.copy(alpha = 0.45f * pulse), Color.Transparent),
                center = Offset((baseX + tipX) * 0.5f, midY),
                radius = triSize * 2.2f
            ),
            radius = triSize * 2.2f,
            center = Offset((baseX + tipX) * 0.5f, midY)
        )
        drawPath(triPath, warpCyan.copy(alpha = 0.95f))
    }

    // Subtle Inner Cyan Containment Perimeter Hairline
    val innerPad = inset + 7.dp.toPx()
    drawRoundRect(
        color = steelRib.copy(alpha = 0.35f),
        topLeft = Offset(innerPad, innerPad),
        size = Size(w - innerPad * 2f, h - innerPad * 2f),
        cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx()),
        style = Stroke(width = 1.dp.toPx())
    )
}

private fun DrawScope.drawWarpCoreReactor(
    isPlaying: Boolean,
    animPhase: Float,
    bassEnergy: Float,
    avgEnergy: Float,
    warpCyan: Color,
    warpCyanBright: Color,
    warpWhite: Color,
    engGold: Color,
    steelRib: Color
) {
    val w = size.width
    val h = size.height
    val cx = w * 0.5f
    val coreHalfW = (w * 0.135f).coerceIn(28.dp.toPx(), 54.dp.toPx())
    val capHalfW = coreHalfW * 1.38f
    val topCapY = h * 0.105f
    val botCapY = h * 0.895f
    val tubeTopY = topCapY + h * 0.055f
    val tubeBotY = botCapY - h * 0.055f
    val tubeH = (tubeBotY - tubeTopY).coerceAtLeast(20f)
    val energyPulse = if (isPlaying) (0.72f + bassEnergy * 0.45f).coerceIn(0.6f, 1.25f) else 0.55f

    // 1. Ambient Radial Reactor Glow Behind Tube
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                warpCyan.copy(alpha = 0.30f * energyPulse),
                warpCyan.copy(alpha = 0.10f * energyPulse),
                Color.Transparent
            ),
            center = Offset(cx, h * 0.5f),
            radius = coreHalfW * 3.1f
        ),
        radius = coreHalfW * 3.1f,
        center = Offset(cx, h * 0.5f)
    )

    // 2. Orbital Containment Arcs at Top & Bottom Caps
    val arcR = capHalfW * 1.25f
    drawArc(
        color = steelRib.copy(alpha = 0.55f),
        startAngle = 195f,
        sweepAngle = 150f,
        useCenter = false,
        topLeft = Offset(cx - arcR, topCapY - arcR * 0.32f),
        size = Size(arcR * 2f, arcR * 0.72f),
        style = Stroke(width = 1.6.dp.toPx())
    )
    drawArc(
        color = steelRib.copy(alpha = 0.55f),
        startAngle = 15f,
        sweepAngle = 150f,
        useCenter = false,
        topLeft = Offset(cx - arcR, botCapY - arcR * 0.40f),
        size = Size(arcR * 2f, arcR * 0.72f),
        style = Stroke(width = 1.6.dp.toPx())
    )

    // 3. Translucent Glass Containment Cylinder
    drawRect(
        brush = Brush.horizontalGradient(
            colors = listOf(
                warpCyan.copy(alpha = 0.32f),
                Color(0xFF0A2A46).copy(alpha = 0.65f),
                warpCyan.copy(alpha = 0.25f),
                Color(0xFF0A2A46).copy(alpha = 0.65f),
                warpCyan.copy(alpha = 0.32f)
            ),
            startX = cx - coreHalfW,
            endX = cx + coreHalfW
        ),
        topLeft = Offset(cx - coreHalfW, tubeTopY),
        size = Size(coreHalfW * 2f, tubeH)
    )

    // 4. Vertical Inner Plasma Column
    val beamHalfW = coreHalfW * (0.34f + bassEnergy * 0.18f)
    drawRect(
        brush = Brush.horizontalGradient(
            colors = listOf(
                Color.Transparent,
                warpCyan.copy(alpha = 0.55f * energyPulse),
                warpWhite.copy(alpha = 0.85f * energyPulse),
                warpCyan.copy(alpha = 0.55f * energyPulse),
                Color.Transparent
            ),
            startX = cx - beamHalfW,
            endX = cx + beamHalfW
        ),
        topLeft = Offset(cx - beamHalfW, tubeTopY),
        size = Size(beamHalfW * 2f, tubeH)
    )

    // 5. Central Matter/Antimatter Reaction Focal Core Glow
    val focalY = tubeTopY + tubeH * (0.48f + 0.04f * sin(animPhase * 0.8f))
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                warpWhite.copy(alpha = 0.95f * energyPulse.coerceAtMost(1f)),
                warpCyanBright.copy(alpha = 0.72f * energyPulse.coerceAtMost(1f)),
                warpCyan.copy(alpha = 0.25f),
                Color.Transparent
            ),
            center = Offset(cx, focalY),
            radius = coreHalfW * (1.05f + bassEnergy * 0.35f)
        ),
        radius = coreHalfW * (1.05f + bassEnergy * 0.35f),
        center = Offset(cx, focalY)
    )

    // 6. Live Branching Plasma Lightning Arcs Inside Cylinder
    val segments = 16
    val stepY = tubeH / segments
    for (bolt in 0 until 2) {
        val boltPath = Path()
        val phaseShift = if (bolt == 0) animPhase * 2.1f else -animPhase * 1.6f + 1.9f
        val amp = coreHalfW * (if (bolt == 0) 0.36f else 0.52f) * (if (isPlaying) (0.65f + avgEnergy * 0.55f) else 0.45f)
        for (s in 0..segments) {
            val frac = s.toFloat() / segments
            val y = tubeTopY + s * stepY
            val env = sin(frac * PI).toFloat()
            val jitter = sin(phaseShift + s * 1.9f) * 0.65f + cos(phaseShift * 1.4f + s * 3.1f) * 0.35f
            val x = cx + jitter * amp * env
            if (s == 0) boltPath.moveTo(x, y) else boltPath.lineTo(x, y)
        }
        drawPath(
            path = boltPath,
            color = warpCyanBright.copy(alpha = if (bolt == 0) 0.75f else 0.42f),
            style = Stroke(width = if (bolt == 0) 4.dp.toPx() else 2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        if (bolt == 0) {
            drawPath(
                path = boltPath,
                color = warpWhite.copy(alpha = 0.95f),
                style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }
    }

    // 7. Six Glowing Horizontal Magnetic Constriction Rings (Pulse vertically with Warp phase)
    val ringCount = 6
    val ringH = coreHalfW * 0.36f
    for (r in 0 until ringCount) {
        val baseFrac = (r + 0.5f) / ringCount
        val waveGlow = (0.55f + 0.45f * sin(animPhase * 1.2f - r * 0.95f)).coerceIn(0.35f, 1f)
        val ry = tubeTopY + baseFrac * tubeH
        drawOval(
            color = warpCyanBright.copy(alpha = 0.65f * waveGlow),
            topLeft = Offset(cx - coreHalfW * 0.98f, ry - ringH * 0.5f),
            size = Size(coreHalfW * 1.96f, ringH),
            style = Stroke(width = 2.0.dp.toPx())
        )
        drawOval(
            color = warpWhite.copy(alpha = 0.38f * waveGlow),
            topLeft = Offset(cx - coreHalfW * 0.92f, ry - ringH * 0.44f),
            size = Size(coreHalfW * 1.84f, ringH * 0.88f),
            style = Stroke(width = 0.9.dp.toPx())
        )
    }

    // 8. Glass Cylinder Vertical Specular Edge Highlights
    drawLine(
        color = warpCyanBright.copy(alpha = 0.85f),
        start = Offset(cx - coreHalfW, tubeTopY),
        end = Offset(cx - coreHalfW, tubeBotY),
        strokeWidth = 2.0.dp.toPx()
    )
    drawLine(
        color = warpCyanBright.copy(alpha = 0.85f),
        start = Offset(cx + coreHalfW, tubeTopY),
        end = Offset(cx + coreHalfW, tubeBotY),
        strokeWidth = 2.0.dp.toPx()
    )
    drawLine(
        color = warpWhite.copy(alpha = 0.30f),
        start = Offset(cx - coreHalfW * 0.78f, tubeTopY + 8f),
        end = Offset(cx - coreHalfW * 0.78f, tubeBotY - 8f),
        strokeWidth = 2.6.dp.toPx()
    )

    // 9. Top & Bottom 3D Metallic Containment Caps with Amber Indicator Vents
    drawContainmentCap(
        cx = cx,
        cy = topCapY,
        capHalfW = capHalfW,
        capH = h * 0.11f,
        isTop = true,
        warpCyan = warpCyan,
        engGold = engGold,
        steelRib = steelRib
    )
    drawContainmentCap(
        cx = cx,
        cy = botCapY,
        capHalfW = capHalfW,
        capH = h * 0.11f,
        isTop = false,
        warpCyan = warpCyan,
        engGold = engGold,
        steelRib = steelRib
    )
}

private fun DrawScope.drawContainmentCap(
    cx: Float,
    cy: Float,
    capHalfW: Float,
    capH: Float,
    isTop: Boolean,
    warpCyan: Color,
    engGold: Color,
    steelRib: Color
) {
    val outerW = capHalfW * 2.15f
    val innerW = capHalfW * 1.72f
    val ringH = capH * 0.62f

    // Outer metallic ring base
    drawOval(
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFF284A6B), Color(0xFF0E1F33)),
            startY = cy - ringH,
            endY = cy + ringH
        ),
        topLeft = Offset(cx - outerW * 0.5f, cy - ringH * 0.55f),
        size = Size(outerW, ringH * 1.1f)
    )
    drawOval(
        color = warpCyan.copy(alpha = 0.85f),
        topLeft = Offset(cx - outerW * 0.5f, cy - ringH * 0.55f),
        size = Size(outerW, ringH * 1.1f),
        style = Stroke(width = 1.8.dp.toPx())
    )

    // Inner collar ring
    val collarY = if (isTop) cy + ringH * 0.25f else cy - ringH * 0.25f
    drawOval(
        color = Color(0xFF102236),
        topLeft = Offset(cx - innerW * 0.5f, collarY - ringH * 0.36f),
        size = Size(innerW, ringH * 0.72f)
    )
    drawOval(
        color = steelRib.copy(alpha = 0.9f),
        topLeft = Offset(cx - innerW * 0.5f, collarY - ringH * 0.36f),
        size = Size(innerW, ringH * 0.72f),
        style = Stroke(width = 1.4.dp.toPx())
    )

    // 3 Amber Indicator Vents (Left dash, Center triangle ▼/▲, Right dash)
    val ventY = if (isTop) cy + ringH * 0.22f else cy - ringH * 0.22f
    val dashW = capHalfW * 0.22f
    val dashH = 3.2.dp.toPx()
    drawRoundRect(
        color = engGold,
        topLeft = Offset(cx - capHalfW * 0.65f, ventY - dashH * 0.5f),
        size = Size(dashW, dashH),
        cornerRadius = CornerRadius(1.5f, 1.5f)
    )
    drawRoundRect(
        color = engGold,
        topLeft = Offset(cx + capHalfW * 0.65f - dashW, ventY - dashH * 0.5f),
        size = Size(dashW, dashH),
        cornerRadius = CornerRadius(1.5f, 1.5f)
    )
    val triR = 4.2.dp.toPx()
    val tri = Path().apply {
        if (isTop) {
            moveTo(cx - triR, ventY - triR * 0.6f)
            lineTo(cx + triR, ventY - triR * 0.6f)
            lineTo(cx, ventY + triR * 0.85f)
        } else {
            moveTo(cx - triR, ventY + triR * 0.6f)
            lineTo(cx + triR, ventY + triR * 0.6f)
            lineTo(cx, ventY - triR * 0.85f)
        }
        close()
    }
    drawPath(tri, engGold)
}

// ============================================================================
// 3. BRACKETED NOW-PLAYING TRACK & WARP SCRUB PANEL
// ============================================================================
@Composable
private fun WcNowPlayingModule(
    assets: WarpCoreAssetPack,
    activeTrack: Track?,
    activeLyric: String?,
    positionMs: Long,
    durationMs: Long,
    progress: Float,
    warpSpeedText: String,
    panelDark: Color,
    steelRib: Color,
    warpCyan: Color,
    warpCyanBright: Color,
    engGold: Color,
    engGoldBright: Color,
    telemetrySlate: Color,
    onSeekFraction: (Float) -> Unit,
    onCycleSpeed: () -> Unit,
    onTapTrackInfo: () -> Unit
) {
    val latestSeek by rememberUpdatedState(onSeekFraction)

    val titleText = activeTrack?.title?.takeIf { it.isNotBlank() }?.uppercase() ?: "WARP CORE RESONANCE"
    val artistText = activeTrack?.artist?.takeIf { it.isNotBlank() && it != "Unknown Artist" }?.uppercase()
        ?: "DEEP SPACE FREQUENCY LABS"
    val sectorText = activeLyric?.takeIf { it.isNotBlank() }?.uppercase()
        ?: activeTrack?.album?.takeIf { it.isNotBlank() }?.uppercase()
        ?: "CHRONOS DRIVE // SECTOR 001"

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp)
    ) {
        // Outer Gold LCARS Brackets + Vertical Grille Vent Ticks
        Canvas(modifier = Modifier.matchParentSize()) {
            val w = size.width
            val h = size.height
            val railW = 4.5.dp.toPx()
            val bracketW = 14.dp.toPx()
            val r = 10.dp.toPx()

            // Left top & bottom gold brackets
            val leftTop = Path().apply {
                moveTo(2f, h * 0.28f)
                lineTo(2f, r)
                quadraticBezierTo(2f, 2f, r, 2f)
                lineTo(bracketW, 2f)
            }
            val leftBot = Path().apply {
                moveTo(2f, h * 0.72f)
                lineTo(2f, h - r)
                quadraticBezierTo(2f, h - 2f, r, h - 2f)
                lineTo(bracketW, h - 2f)
            }
            drawPath(leftTop, engGold, style = Stroke(width = railW))
            drawPath(leftBot, engGold, style = Stroke(width = railW))

            // Right top & bottom gold brackets
            val rightTop = Path().apply {
                moveTo(w - 2f, h * 0.28f)
                lineTo(w - 2f, r)
                quadraticBezierTo(w - 2f, 2f, w - r, 2f)
                lineTo(w - bracketW, 2f)
            }
            val rightBot = Path().apply {
                moveTo(w - 2f, h * 0.72f)
                lineTo(w - 2f, h - r)
                quadraticBezierTo(w - 2f, h - 2f, w - r, h - 2f)
                lineTo(w - bracketW, h - 2f)
            }
            drawPath(rightTop, engGold, style = Stroke(width = railW))
            drawPath(rightBot, engGold, style = Stroke(width = railW))

            // Vertical grille vent ticks on left & right mid-edges
            val tickCount = 9
            val startY = h * 0.30f
            val endY = h * 0.70f
            val pitch = (endY - startY) / (tickCount - 1)
            for (t in 0 until tickCount) {
                val ty = startY + t * pitch
                drawLine(steelRib.copy(alpha = 0.75f), Offset(0f, ty), Offset(7.dp.toPx(), ty), strokeWidth = 1.6.dp.toPx())
                drawLine(steelRib.copy(alpha = 0.75f), Offset(w - 7.dp.toPx(), ty), Offset(w, ty), strokeWidth = 1.6.dp.toPx())
            }
        }

        // Recessed Telemetry Display Card with HD Titanium Plate
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 4.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Brush.verticalGradient(listOf(Color(0xFF102236), panelDark)))
                .border(1.1.dp, steelRib.copy(alpha = 0.75f), RoundedCornerShape(10.dp))
        ) {
            assets.panelConsolePlate?.let { plate ->
                Image(
                    bitmap = plate,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    alpha = 0.34f,
                    modifier = Modifier.matchParentSize()
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
            // Track Title (Warp Cyan)
            Text(
                text = titleText,
                color = warpCyanBright,
                fontFamily = WarpCoreFont,
                fontWeight = FontWeight.Black,
                fontSize = 15.5.sp,
                letterSpacing = 0.9.sp,
                maxLines = 1,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onTapTrackInfo() }
                    .basicMarquee()
            )
            // Artist (Engineering Gold)
            Text(
                text = artistText,
                color = engGoldBright,
                fontFamily = WarpCoreFont,
                fontWeight = FontWeight.Bold,
                fontSize = 10.5.sp,
                letterSpacing = 0.6.sp,
                maxLines = 1,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onTapTrackInfo() }
                    .basicMarquee()
            )
            // Album / Sector / Active Lyric (Telemetry Slate)
            Text(
                text = sectorText,
                color = telemetrySlate,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Medium,
                fontSize = 8.5.sp,
                letterSpacing = 0.5.sp,
                maxLines = 1,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .basicMarquee()
            )

            Spacer(modifier = Modifier.height(2.dp))

            // Interactive Cyan-to-Gold Warp Scrub Bar
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(18.dp)
                    .pointerInput(Unit) {
                        detectTapGestures { offset ->
                            val frac = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                            latestSeek(frac)
                        }
                    }
                    .pointerInput(Unit) {
                        detectHorizontalDragGestures { change, _ ->
                            change.consume()
                            val frac = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                            latestSeek(frac)
                        }
                    }
            ) {
                val w = size.width
                val h = size.height
                val barH = 7.dp.toPx()
                val topY = (h - barH) * 0.5f
                val frac = progress.coerceIn(0f, 1f)
                val thumbX = (w * frac).coerceIn(4.dp.toPx(), w - 4.dp.toPx())

                // Recessed track well
                drawRoundRect(
                    color = Color(0xFF07111C),
                    topLeft = Offset(0f, topY),
                    size = Size(w, barH),
                    cornerRadius = CornerRadius(barH * 0.5f, barH * 0.5f)
                )
                drawRoundRect(
                    color = steelRib.copy(alpha = 0.7f),
                    topLeft = Offset(0f, topY),
                    size = Size(w, barH),
                    cornerRadius = CornerRadius(barH * 0.5f, barH * 0.5f),
                    style = Stroke(width = 1.dp.toPx())
                )

                // Cyan-to-Gold glowing progress fill
                if (thumbX > 2f) {
                    drawRoundRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(warpCyan, warpCyanBright, engGoldBright),
                            startX = 0f,
                            endX = thumbX
                        ),
                        topLeft = Offset(1.dp.toPx(), topY + 1.dp.toPx()),
                        size = Size((thumbX - 1.dp.toPx()).coerceAtLeast(2f), barH - 2.dp.toPx()),
                        cornerRadius = CornerRadius(barH * 0.4f, barH * 0.4f)
                    )
                }

                // Subtle calibration tick marks along bar
                val ticks = 8
                for (t in 1 until ticks) {
                    val tx = w * (t.toFloat() / ticks)
                    drawLine(
                        color = Color(0xFF040910).copy(alpha = 0.75f),
                        start = Offset(tx, topY + 1f),
                        end = Offset(tx, topY + barH - 1f),
                        strokeWidth = 1.2.dp.toPx()
                    )
                }

                // Vertical Gold Playhead Marker with Amber Glow
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(engGoldBright.copy(alpha = 0.65f), Color.Transparent),
                        center = Offset(thumbX, h * 0.5f),
                        radius = 10.dp.toPx()
                    ),
                    radius = 10.dp.toPx(),
                    center = Offset(thumbX, h * 0.5f)
                )
                drawRoundRect(
                    color = engGoldBright,
                    topLeft = Offset(thumbX - 2.2.dp.toPx(), topY - 4.dp.toPx()),
                    size = Size(4.4.dp.toPx(), barH + 8.dp.toPx()),
                    cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                )
            }

            // Bottom Row: Elapsed Time // PLAYBACK SPEED: WARP X.X // Duration
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = formatWcTime(positionMs),
                    color = telemetrySlate,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 9.sp
                )
                Text(
                    text = warpSpeedText,
                    color = telemetrySlate.copy(alpha = 0.92f),
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 8.5.sp,
                    letterSpacing = 0.4.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .clickable { onCycleSpeed() }
                        .padding(horizontal = 6.dp, vertical = 1.dp)
                )
                Text(
                    text = if (activeTrack?.isStream == true) "LIVE" else formatWcTime(durationMs),
                    color = telemetrySlate,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 9.sp
                )
            }
            }
        }
    }
}

// ============================================================================
// 4. PRIMARY TRANSPORT ROW (01-PREV // 02-PLAY // 03-NEXT)
// ============================================================================
@Composable
private fun WcPrimaryTransportRow(
    assets: WarpCoreAssetPack,
    isPlaying: Boolean,
    warpCyan: Color,
    warpCyanBright: Color,
    engGold: Color,
    engGoldBright: Color,
    engGoldDim: Color,
    onPrev: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 01-PREV (Amber Gold Pill)
        WcTransportPill(
            keyTexture = assets.btnKeyGold,
            label = "PREV",
            subLabel = "01-PREV",
            borderCol = engGoldBright,
            fillTop = Color(0xFF33230F),
            fillBot = Color(0xFF1A1107),
            textCol = engGoldBright,
            modifier = Modifier.weight(0.92f),
            leadingIcon = {
                Canvas(modifier = Modifier.size(16.dp, 12.dp)) {
                    drawDoubleChevron(left = true, color = engGoldBright)
                }
            },
            onClick = onPrev
        )

        // 02-PLAY / PAUSE (Hero Warp Cyan Pill)
        WcTransportPill(
            keyTexture = assets.btnKeyCyan,
            label = if (isPlaying) "PAUSE" else "PLAY / PAUSE",
            subLabel = "02-PLAY",
            borderCol = warpCyanBright,
            fillTop = if (isPlaying) Color(0xFF144260) else Color(0xFF0E2F47),
            fillBot = Color(0xFF071A29),
            textCol = warpCyanBright,
            modifier = Modifier.weight(1.38f),
            leadingIcon = {
                Canvas(modifier = Modifier.size(18.dp, 13.dp)) {
                    drawPlayPauseGlyph(color = warpCyanBright)
                }
            },
            onClick = onPlayPause
        )

        // 03-NEXT (Amber Gold Pill)
        WcTransportPill(
            keyTexture = assets.btnKeyGold,
            label = "NEXT",
            subLabel = "03-NEXT",
            borderCol = engGoldBright,
            fillTop = Color(0xFF33230F),
            fillBot = Color(0xFF1A1107),
            textCol = engGoldBright,
            modifier = Modifier.weight(0.92f),
            trailingIcon = {
                Canvas(modifier = Modifier.size(16.dp, 12.dp)) {
                    drawDoubleChevron(left = false, color = engGoldBright)
                }
            },
            onClick = onNext
        )
    }
}

@Composable
private fun WcTransportPill(
    keyTexture: androidx.compose.ui.graphics.ImageBitmap? = null,
    label: String,
    subLabel: String,
    borderCol: Color,
    fillTop: Color,
    fillBot: Color,
    textCol: Color,
    modifier: Modifier = Modifier,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Brush.verticalGradient(listOf(fillTop, fillBot)))
                .border(1.6.dp, borderCol, RoundedCornerShape(12.dp))
                .clickable { onClick() },
            contentAlignment = Alignment.Center
        ) {
            keyTexture?.let { tex ->
                Image(
                    bitmap = tex,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    alpha = 0.72f,
                    modifier = Modifier.matchParentSize()
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(Color(0x40050C15))
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier.padding(horizontal = 8.dp)
            ) {
                leadingIcon?.invoke()
                Text(
                    text = label,
                    color = textCol,
                    fontFamily = WarpCoreFont,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 11.5.sp,
                    letterSpacing = 0.6.sp,
                    maxLines = 1
                )
                trailingIcon?.invoke()
            }
        }
        Text(
            text = subLabel,
            color = borderCol.copy(alpha = 0.85f),
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 7.5.sp,
            maxLines = 1
        )
    }
}

private fun DrawScope.drawDoubleChevron(left: Boolean, color: Color) {
    val w = size.width
    val h = size.height
    val midY = h * 0.5f
    val p1 = Path()
    val p2 = Path()
    if (left) {
        p1.moveTo(w * 0.48f, 1f)
        p1.lineTo(1f, midY)
        p1.lineTo(w * 0.48f, h - 1f)
        p1.close()
        p2.moveTo(w - 1f, 1f)
        p2.lineTo(w * 0.50f, midY)
        p2.lineTo(w - 1f, h - 1f)
        p2.close()
    } else {
        p1.moveTo(1f, 1f)
        p1.lineTo(w * 0.50f, midY)
        p1.lineTo(1f, h - 1f)
        p1.close()
        p2.moveTo(w * 0.52f, 1f)
        p2.lineTo(w - 1f, midY)
        p2.lineTo(w * 0.52f, h - 1f)
        p2.close()
    }
    drawPath(p1, color)
    drawPath(p2, color)
}

private fun DrawScope.drawPlayPauseGlyph(color: Color) {
    val w = size.width
    val h = size.height
    val play = Path().apply {
        moveTo(1f, 1f)
        lineTo(w * 0.50f, h * 0.5f)
        lineTo(1f, h - 1f)
        close()
    }
    drawPath(play, color)
    drawRoundRect(color, topLeft = Offset(w * 0.58f, 1.5f), size = Size(w * 0.14f, h - 3f), cornerRadius = CornerRadius(1.5f, 1.5f))
    drawRoundRect(color, topLeft = Offset(w * 0.80f, 1.5f), size = Size(w * 0.14f, h - 3f), cornerRadius = CornerRadius(1.5f, 1.5f))
}

// ============================================================================
// 5. SECONDARY ENGINEERING CONTROL ROW (5 UNIFORM GOLD-RIMMED PILLS)
// ============================================================================
@Composable
private fun WcSecondaryControlRow(
    assets: WarpCoreAssetPack,
    shuffleEnabled: Boolean,
    repeatOneEnabled: Boolean,
    eqEnabled: Boolean,
    eqPresetName: String,
    audioCoilOpen: Boolean,
    isStandby: Boolean,
    warpCyan: Color,
    engGold: Color,
    engGoldBright: Color,
    engGoldDim: Color,
    onToggleShuffle: () -> Unit,
    onToggleRepeat: () -> Unit,
    onEqPresetClick: () -> Unit,
    onAudioCoilClick: () -> Unit,
    onStandbyClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        WcSecondaryPill(
            assets = assets,
            label = "SHUFFLE",
            subLabel = "RND",
            active = shuffleEnabled,
            warpCyan = warpCyan,
            engGold = engGold,
            engGoldBright = engGoldBright,
            modifier = Modifier.weight(1f),
            onClick = onToggleShuffle
        )
        WcSecondaryPill(
            assets = assets,
            label = "REPEAT",
            subLabel = "LOOP",
            active = repeatOneEnabled,
            warpCyan = warpCyan,
            engGold = engGold,
            engGoldBright = engGoldBright,
            modifier = Modifier.weight(1f),
            onClick = onToggleRepeat
        )
        WcSecondaryPill(
            assets = assets,
            label = "EQ PRESET",
            subLabel = if (eqEnabled) eqPresetName.take(6).uppercase() else "OFF",
            active = eqEnabled,
            warpCyan = warpCyan,
            engGold = engGold,
            engGoldBright = engGoldBright,
            modifier = Modifier.weight(1f),
            onClick = onEqPresetClick
        )
        WcSecondaryPill(
            assets = assets,
            label = "AUDIO COIL",
            subLabel = if (audioCoilOpen) "OPEN" else "MATRIX",
            active = audioCoilOpen,
            warpCyan = warpCyan,
            engGold = engGold,
            engGoldBright = engGoldBright,
            modifier = Modifier.weight(1f),
            onClick = onAudioCoilClick
        )
        WcSecondaryPill(
            assets = assets,
            label = "STANDBY",
            subLabel = if (isStandby) "IDLE" else "STOP",
            active = isStandby,
            warpCyan = warpCyan,
            engGold = engGold,
            engGoldBright = engGoldBright,
            modifier = Modifier.weight(1f),
            onClick = onStandbyClick
        )
    }
}

@Composable
private fun WcSecondaryPill(
    assets: WarpCoreAssetPack,
    label: String,
    subLabel: String,
    active: Boolean,
    warpCyan: Color,
    engGold: Color,
    engGoldBright: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val rim = if (active) warpCyan else engGold
    val fillTop = if (active) Color(0xFF103147) else Color(0xFF281C0D)
    val fillBot = if (active) Color(0xFF071826) else Color(0xFF140D05)
    val fg = if (active) Color(0xFFE0F8FF) else engGoldBright
    val keyTex = if (active) assets.btnKeyCyan else assets.btnKeyGold

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(30.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Brush.verticalGradient(listOf(fillTop, fillBot)))
                .border(1.3.dp, rim, RoundedCornerShape(10.dp))
                .clickable { onClick() },
            contentAlignment = Alignment.Center
        ) {
            keyTex?.let { tex ->
                Image(
                    bitmap = tex,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    alpha = 0.60f,
                    modifier = Modifier.matchParentSize()
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(Color(0x45050C15))
                )
            }
            Text(
                text = label,
                color = fg,
                fontFamily = WarpCoreFont,
                fontWeight = FontWeight.Bold,
                fontSize = 8.0.sp,
                maxLines = 1,
                overflow = TextOverflow.Clip
            )
        }
        Text(
            text = subLabel,
            color = (if (active) warpCyan else engGold).copy(alpha = 0.85f),
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.SemiBold,
            fontSize = 7.0.sp,
            maxLines = 1
        )
    }
}

// ============================================================================
// 6. BOTTOM ENGINEERING FOOTER BEZEL (ANGLED TRAPEZOID + HAZARD STRIPES)
// ============================================================================
@Composable
private fun WcBottomEngineeringBezel(
    trackCount: Int,
    queueOpen: Boolean,
    bulkheadTop: Color,
    bulkheadBot: Color,
    steelRib: Color,
    warpCyan: Color,
    engGold: Color,
    telemetryMuted: Color,
    onToggleQueue: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(24.dp)
            .clickable { onToggleQueue() },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val slant = 16.dp.toPx()

            // Base steel strip
            drawRect(
                brush = Brush.verticalGradient(listOf(bulkheadBot, Color(0xFF07111C))),
                topLeft = Offset(0f, h * 0.45f),
                size = Size(w, h * 0.55f)
            )

            // Center raised trapezoidal plate
            val trap = Path().apply {
                moveTo(w * 0.14f, h)
                lineTo(w * 0.14f + slant, 2f)
                lineTo(w * 0.86f - slant, 2f)
                lineTo(w * 0.86f, h)
                close()
            }
            drawPath(trap, Brush.verticalGradient(listOf(bulkheadTop, bulkheadBot)))
            drawPath(
                trap,
                if (queueOpen) warpCyan else steelRib.copy(alpha = 0.85f),
                style = Stroke(width = 1.2.dp.toPx())
            )

            // Left & Right Gold Diagonal Hazard Stripes
            for (k in 0 until 2) {
                val lx = 14.dp.toPx() + k * 10.dp.toPx()
                drawLine(engGold, Offset(lx, h * 0.18f), Offset(lx + 6.dp.toPx(), h * 0.58f), strokeWidth = 3.2.dp.toPx())
                val rx = w - 14.dp.toPx() - k * 10.dp.toPx()
                drawLine(engGold, Offset(rx, h * 0.18f), Offset(rx - 6.dp.toPx(), h * 0.58f), strokeWidth = 3.2.dp.toPx())
            }
        }

        Text(
            text = if (queueOpen) {
                "▼ RETURN TO WARP CORE // QUEUE ($trackCount)"
            } else {
                "ENGINEERING SOUND INTERFACE // SUB-SPACE HARMONICS [$trackCount]"
            },
            color = if (queueOpen) warpCyan else telemetryMuted,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 7.4.sp,
            letterSpacing = 0.4.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 36.dp)
        )
    }
}

// ============================================================================
// OVERLAY A: AUDIO COIL (MASTER GAIN / VOLUME + 5-BAND INTERACTIVE EQ MATRIX)
// ============================================================================
@Composable
private fun WcAudioCoilOverlay(
    assets: WarpCoreAssetPack,
    volume: Float,
    eqEnabled: Boolean,
    eqPresetName: String,
    eqBandLabels: List<String>,
    eqBandLevels: List<Float>,
    panelDark: Color,
    steelPanel: Color,
    steelRib: Color,
    warpCyan: Color,
    engGold: Color,
    telemetrySlate: Color,
    onVolumeChange: (Float) -> Unit,
    onToggleMute: () -> Unit,
    onToggleEqEnabled: () -> Unit,
    onCycleEqPreset: () -> Unit,
    onEqBandChange: (Int, Float) -> Unit,
    onFlatReset: () -> Unit,
    onClose: () -> Unit
) {
    val latestVol by rememberUpdatedState(onVolumeChange)
    val bandCount = minOf(5, eqBandLevels.size.coerceAtLeast(5))

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 6.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFF0E1E30), panelDark)))
            .border(1.4.dp, warpCyan.copy(alpha = 0.75f), RoundedCornerShape(12.dp))
    ) {
        assets.panelConsolePlate?.let { plate ->
            Image(
                bitmap = plate,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alpha = 0.22f,
                modifier = Modifier.matchParentSize()
            )
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
        // Header Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "AUDIO COIL // GAIN & FREQUENCY MATRIX",
                    color = warpCyan,
                    fontFamily = WarpCoreFont,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 10.sp
                )
                Text(
                    text = "PRESET: ${eqPresetName.uppercase()} • EQ ${if (eqEnabled) "ENGAGED" else "BYPASSED"}",
                    color = engGold,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 8.sp
                )
            }
            WcOverlayActionPill("CORE ✕", warpCyan, onClose)
        }

        // Master Audio Coil Volume Bar
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(steelPanel.copy(alpha = 0.65f))
                .border(1.dp, steelRib.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "MASTER COIL OUTPUT: ${(volume * 100).toInt()}%",
                    color = telemetrySlate,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.sp
                )
                WcOverlayActionPill(
                    label = if (volume <= 0.01f) "UNMUTE" else "MUTE",
                    accent = if (volume <= 0.01f) Color(0xFFFF6B6B) else engGold,
                    onClick = onToggleMute
                )
            }
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(22.dp)
                    .pointerInput(Unit) {
                        detectTapGestures { offset ->
                            latestVol((offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f))
                        }
                    }
                    .pointerInput(Unit) {
                        detectHorizontalDragGestures { change, _ ->
                            change.consume()
                            latestVol((change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f))
                        }
                    }
            ) {
                val w = size.width
                val h = size.height
                val barH = 8.dp.toPx()
                val topY = (h - barH) * 0.5f
                val fillW = (w * volume.coerceIn(0f, 1f)).coerceAtLeast(2f)

                drawRoundRect(
                    color = Color(0xFF06101B),
                    topLeft = Offset(0f, topY),
                    size = Size(w, barH),
                    cornerRadius = CornerRadius(barH * 0.5f, barH * 0.5f)
                )
                drawRoundRect(
                    brush = Brush.horizontalGradient(listOf(warpCyan, engGold)),
                    topLeft = Offset(0f, topY),
                    size = Size(fillW, barH),
                    cornerRadius = CornerRadius(barH * 0.5f, barH * 0.5f)
                )
                drawRoundRect(
                    color = Color.White,
                    topLeft = Offset((fillW - 3.dp.toPx()).coerceIn(0f, w - 6.dp.toPx()), topY - 4.dp.toPx()),
                    size = Size(6.dp.toPx(), barH + 8.dp.toPx()),
                    cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                )
            }
        }

        // EQ Controls Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            WcOverlayActionPill(if (eqEnabled) "EQ: ON" else "EQ: OFF", if (eqEnabled) warpCyan else telemetrySlate, onToggleEqEnabled)
            WcOverlayActionPill("PRESET", engGold, onCycleEqPreset)
            WcOverlayActionPill("FLAT", telemetrySlate, onFlatReset)
        }

        // 5-Band Vertical Interactive EQ Faders
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFF07111D))
                .border(1.dp, steelRib.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                .padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            for (i in 0 until bandCount) {
                val lvl = eqBandLevels.getOrElse(i) { 0f }.coerceIn(-1f, 1f)
                val label = eqBandLabels.getOrElse(i) { listOf("60Hz", "230Hz", "910Hz", "4kHz", "14kHz")[i] }
                val latestEq by rememberUpdatedState(onEqBandChange)

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "%+.0f".format(lvl * 12f),
                        color = if (eqEnabled) warpCyan else telemetrySlate,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 8.sp
                    )
                    Canvas(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .pointerInput(i) {
                                detectTapGestures { offset ->
                                    val norm = 1f - (offset.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                                    latestEq(i, (norm * 2f - 1f).coerceIn(-1f, 1f))
                                }
                            }
                            .pointerInput(i) {
                                detectVerticalDragGestures { change, _ ->
                                    change.consume()
                                    val norm = 1f - (change.position.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                                    latestEq(i, (norm * 2f - 1f).coerceIn(-1f, 1f))
                                }
                            }
                    ) {
                        val cx = size.width * 0.5f
                        val pad = 8.dp.toPx()
                        val trackH = (size.height - pad * 2f).coerceAtLeast(10f)
                        val midY = pad + trackH * 0.5f
                        val norm = (lvl + 1f) * 0.5f
                        val thumbY = pad + (1f - norm) * trackH

                        // 0dB center reference tick
                        drawLine(
                            color = steelRib.copy(alpha = 0.7f),
                            start = Offset(cx - 12.dp.toPx(), midY),
                            end = Offset(cx + 12.dp.toPx(), midY),
                            strokeWidth = 1.2.dp.toPx()
                        )
                        // Recessed fader slot
                        drawLine(
                            color = Color(0xFF132538),
                            start = Offset(cx, pad),
                            end = Offset(cx, pad + trackH),
                            strokeWidth = 6.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                        // Active fill from center 0dB to thumb
                        drawLine(
                            color = if (eqEnabled) (if (lvl >= 0f) warpCyan else engGold) else telemetrySlate.copy(alpha = 0.4f),
                            start = Offset(cx, midY),
                            end = Offset(cx, thumbY),
                            strokeWidth = 4.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                        // Sculpted fader cap
                        drawRoundRect(
                            color = if (eqEnabled) engGold else steelRib,
                            topLeft = Offset(cx - 10.dp.toPx(), thumbY - 4.5.dp.toPx()),
                            size = Size(20.dp.toPx(), 9.dp.toPx()),
                            cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                        )
                    }
                    Text(
                        text = label,
                        color = telemetrySlate,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 8.sp,
                        maxLines = 1
                    )
                }
            }
        }
        }
    }
}

// ============================================================================
// OVERLAY B: SUB-SPACE TRACK QUEUE & LIBRARY DRAWER
// ============================================================================
@Composable
private fun WcSubSpaceQueueOverlay(
    assets: WarpCoreAssetPack,
    indexedTracks: List<Pair<Int, Track>>,
    currentIndex: Int,
    selectedIndex: Int,
    isPlaying: Boolean,
    animPhase: Float,
    playlistListState: LazyListState,
    panelDark: Color,
    steelPanel: Color,
    steelRib: Color,
    warpCyan: Color,
    engGold: Color,
    telemetrySlate: Color,
    onSelectTrack: (Int) -> Unit,
    onPlayTrack: (Int) -> Unit,
    onToggleFavorite: ((Track) -> Unit)?,
    onAddFiles: () -> Unit,
    onOpenDeviceScanner: () -> Unit,
    onOpenUrlDialog: () -> Unit,
    onOpenPlaylistDialog: () -> Unit,
    onOpenPrefs: () -> Unit,
    onClose: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 6.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFF0E1E30), panelDark)))
            .border(1.4.dp, engGold.copy(alpha = 0.8f), RoundedCornerShape(12.dp))
    ) {
        assets.panelConsolePlate?.let { plate ->
            Image(
                bitmap = plate,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alpha = 0.22f,
                modifier = Modifier.matchParentSize()
            )
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "SUB-SPACE QUEUE (${indexedTracks.size})",
                color = warpCyan,
                fontFamily = WarpCoreFont,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 10.sp
            )
            WcOverlayActionPill("CORE ✕", warpCyan, onClose)
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            WcOverlayActionPill("+FILES", warpCyan, onAddFiles)
            WcOverlayActionPill("SCAN", warpCyan, onOpenDeviceScanner)
            WcOverlayActionPill("URL", engGold, onOpenUrlDialog)
            WcOverlayActionPill("LISTS", engGold, onOpenPlaylistDialog)
            WcOverlayActionPill("PREFS", telemetrySlate, onOpenPrefs)
        }

        if (indexedTracks.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "NO SUB-SPACE TRACKS LOADED.\nTAP +FILES, SCAN, OR URL TO ENGAGE.",
                    color = telemetrySlate,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    textAlign = TextAlign.Center
                )
            }
        } else {
            LazyColumn(
                state = playlistListState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                items(indexedTracks, key = { (idx, tr) -> "${idx}_${tr.sha256}_${tr.title}" }) { (idx, track) ->
                    val isCurrent = idx == currentIndex
                    val isSelected = idx == selectedIndex
                    val rowBg = when {
                        isCurrent -> Color(0xFF133652)
                        isSelected -> steelPanel
                        else -> Color(0xFF0A1624)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(rowBg)
                            .border(
                                1.dp,
                                if (isCurrent) warpCyan else steelRib.copy(alpha = 0.45f),
                                RoundedCornerShape(8.dp)
                            )
                            .clickable {
                                onSelectTrack(idx)
                                onPlayTrack(idx)
                            }
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (isCurrent && isPlaying) {
                            Canvas(modifier = Modifier.size(14.dp)) {
                                for (b in 0 until 3) {
                                    val bh = (0.3f + 0.7f * abs(sin(animPhase * 1.15f + b * 1.3f))) * size.height
                                    drawRoundRect(
                                        color = warpCyan,
                                        topLeft = Offset(b * 5f, size.height - bh),
                                        size = Size(3.2f, bh),
                                        cornerRadius = CornerRadius(1.5f, 1.5f)
                                    )
                                }
                            }
                        } else {
                            Text(
                                text = "%02d".format(idx + 1),
                                color = engGold,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.5.sp
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = track.title,
                                color = if (isCurrent) Color.White else Color(0xFFE2F1FF),
                                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.SemiBold,
                                fontSize = 11.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (track.artist.isNotBlank()) {
                                Text(
                                    text = track.artist,
                                    color = if (isCurrent) engGold else telemetrySlate,
                                    fontSize = 9.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        if (onToggleFavorite != null) {
                            Text(
                                text = if (track.isFavorite) "★" else "☆",
                                color = if (track.isFavorite) engGold else telemetrySlate,
                                fontSize = 13.sp,
                                modifier = Modifier
                                    .clickable { onToggleFavorite(track) }
                                    .padding(horizontal = 4.dp)
                            )
                        }

                        Text(
                            text = if (track.isStream) "LIVE" else formatWcTime(track.durationMs),
                            color = telemetrySlate,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 9.sp
                        )
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun WcOverlayActionPill(
    label: String,
    accent: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(accent.copy(alpha = 0.16f))
            .border(1.dp, accent.copy(alpha = 0.8f), RoundedCornerShape(6.dp))
            .clickable { onClick() }
            .padding(horizontal = 8.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = Color.White,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 8.5.sp,
            maxLines = 1
        )
    }
}


// ============================================================================
// OVERLAY C: UNIFIED WARP CORE VISUALIZER BAY (ALL 24 PRESETS + 3 WARP THEMED)
// ============================================================================
@Composable
private fun WcVisualizerOverlay(
    assets: WarpCoreAssetPack,
    isPlaying: Boolean,
    visState: UnifiedVisualizerState,
    panelDark: Color,
    warpCyan: Color,
    engGold: Color,
    engGoldBright: Color,
    telemetrySlate: Color,
    onPrevVisPreset: () -> Unit,
    onCycleVisPreset: () -> Unit,
    onSelectVisPreset: (Int) -> Unit,
    onOpenFullscreenVis: () -> Unit,
    onClose: () -> Unit
) {
    val safePreset = visState.presetIndex.coerceIn(0, VIS_PRESET_NAMES.lastIndex)
    val presetName = VIS_PRESET_NAMES[safePreset]
    val warpPresets = remember {
        listOf(
            "PLASMA" to VIS_PRESET_WARP_PLASMA,
            "SPECTRUM" to VIS_PRESET_WARP_SPECTRUM,
            "HARMONICS" to VIS_PRESET_WARP_HARMONICS
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 6.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFF0E1E30), panelDark)))
            .border(1.4.dp, warpCyan.copy(alpha = 0.85f), RoundedCornerShape(12.dp))
    ) {
        assets.panelConsolePlate?.let { plate ->
            Image(
                bitmap = plate,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alpha = 0.24f,
                modifier = Modifier.matchParentSize()
            )
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Top Bar: < PRESET (N/24) > + FULL + CORE X
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    WcOverlayActionPill("<", warpCyan, onPrevVisPreset)
                    Text(
                        text = "${safePreset + 1}/${VIS_PRESET_NAMES.size} $presetName",
                        color = warpCyan,
                        fontFamily = WarpCoreFont,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    WcOverlayActionPill(">", warpCyan, onCycleVisPreset)
                }
                Spacer(modifier = Modifier.width(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    WcOverlayActionPill("FULL", engGoldBright, onOpenFullscreenVis)
                    WcOverlayActionPill("CORE ✕", telemetrySlate, onClose)
                }
            }

            // Quick-select pills for Warp Core's 3 signature presets (all integrated into the 24-preset system)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                warpPresets.forEach { (label, presetId) ->
                    val active = safePreset == presetId
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(26.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (active) Color(0xFF123C58) else Color(0xFF1A140B))
                            .border(1.2.dp, if (active) warpCyan else engGold.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
                            .clickable { onSelectVisPreset(presetId) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            color = if (active) Color(0xFFE6FAFF) else engGoldBright,
                            fontFamily = WarpCoreFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 8.5.sp,
                            maxLines = 1
                        )
                    }
                }
            }

            // Unified Global Ultra-Amp Visualizer Engine
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .border(1.dp, warpCyan.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
            ) {
                UltraAmpGlVisualizer(
                    isPlaying = isPlaying,
                    visState = visState,
                    enableClick = true,
                    onTap = onCycleVisPreset,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}
