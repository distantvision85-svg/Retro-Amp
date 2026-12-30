package com.retroamp.player.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.retroamp.player.data.BlueprintV4LayoutNode
import com.retroamp.player.data.BlueprintV4LightingRig
import com.retroamp.player.data.BlueprintV4Spec
import com.retroamp.player.data.BlueprintV5ActorRigSpec
import com.retroamp.player.data.BlueprintV5ParticleEmitterSpec
import com.retroamp.player.data.BlueprintV5ShaderStageSpec
import com.retroamp.player.data.DeckSignalSnapshot
import com.retroamp.player.data.InstalledRemotePack
import com.retroamp.player.data.Track
import com.retroamp.player.data.toComposeColor
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.sin

private fun formatV4Time(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    return "%02d:%02d".format(totalSec / 60L, totalSec % 60L)
}

/**
 * BLUEPRINT_V4.1 Recursive Composable Hardware Deck Renderer.
 *
 * Features:
 * - True 3-pass physical material shaders, inner-well recesses & sculpted bezel geometry
 * - Composable containers: COLUMN, ROW, OVERLAY (Z-stack), SPLIT_STAGE (3-wing), OVERLAY_HOST
 * - 6 promoted variant-driven visualizers (WARP_PLASMA, MIRROR_LED_10, RADIAL_RING,
 *   CRT_WAVE, OSCILLOSCOPE, SPECTRUM_BARS) + optional beat-reactive transparent cutout slots
 * - Hardware leaves: BULKHEAD_HEADER, VISUALIZER_WELL, TELEMETRY_CLUSTER, NOW_PLAYING_CONSOLE,
 *   TRANSPORT_DECK, AUDIO_COIL_MATRIX, QUEUE_DRAWER, ENGINEERING_BEZEL, ROTARY_KNOB, ANALOG_VU
 * - Flagship bespoke chassis delegation + zero-dead-control unified action dispatcher
 */
@Composable
fun BlueprintV4PlayerDeck(
    pack: InstalledRemotePack,
    blueprintV4: BlueprintV4Spec,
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
    cutoutAssets: Map<String, ImageBitmap> = emptyMap(),
    playlistListState: LazyListState,
    onToggleToolsDock: () -> Unit,
    onInstallReadyUpdate: () -> Unit,
    onSelectTrack: (Int) -> Unit,
    onPlayTrack: (Int) -> Unit,
    onToggleFavorite: (Track) -> Unit,
    onPrev: () -> Unit,
    onPlayPause: () -> Unit,
    onStop: () -> Unit,
    onNext: () -> Unit,
    onSeek: (Long) -> Unit,
    onVolumeChange: (Float) -> Unit,
    onToggleMute: () -> Unit,
    onToggleShuffle: () -> Unit,
    onToggleRepeat: () -> Unit,
    onToggleEqEnabled: () -> Unit,
    onCycleEqPreset: () -> Unit,
    onEqBandChange: (Int, Float) -> Unit,
    onSelectSpeed: (Float) -> Unit,
    onOpenFullscreenVis: () -> Unit,
    onOpenProEq: () -> Unit = {},
    onOpenPrefs: () -> Unit,
    onToggleChat: () -> Unit,
    onAddFiles: () -> Unit,
    onOpenDeviceScanner: () -> Unit,
    onOpenUrlDialog: () -> Unit,
    onOpenPlaylistDialog: () -> Unit,
    onCloseApp: () -> Unit
) {
    // Delegate flagship custom-sculpted chassis when declared on a BLUEPRINT_V4 pack
    when (blueprintV4.chassisStyle) {
        "WARP_CORE_ENGINEERING" -> {
            WarpCoreEngineeringDeck(
                activeTrack = activeTrack,
                indexedTracks = indexedTracks,
                currentIndex = currentIndex,
                selectedIndex = selectedIndex,
                isPlaying = isPlaying,
                positionMs = positionMs,
                durationMs = durationMs,
                progress = progress,
                shuffleEnabled = shuffleEnabled,
                repeatOneEnabled = repeatOneEnabled,
                volume = volume,
                eqEnabled = eqEnabled,
                eqPresetName = eqPresetName,
                eqBandLabels = eqBandLabels,
                eqBandLevels = eqBandLevels,
                liveBands = liveBands,
                animPhase = animPhase,
                playbackSpeed = playbackSpeed,
                activeLyric = activeLyric,
                readyUpdateTag = readyUpdateTag,
                showToolsDock = showToolsDock,
                showChat = showChat,
                communityEnabled = communityEnabled,
                inlineToolsDock = inlineToolsDock,
                playlistListState = playlistListState,
                onToggleToolsDock = onToggleToolsDock,
                onInstallReadyUpdate = onInstallReadyUpdate,
                onSelectTrack = onSelectTrack,
                onPlayTrack = onPlayTrack,
                onToggleFavorite = onToggleFavorite,
                onPrev = onPrev,
                onPlayPause = onPlayPause,
                onStop = onStop,
                onNext = onNext,
                onSeekMs = onSeek,
                onVolumeChange = onVolumeChange,
                onToggleMute = onToggleMute,
                onToggleShuffle = onToggleShuffle,
                onToggleRepeat = onToggleRepeat,
                onToggleEqEnabled = onToggleEqEnabled,
                onCycleEqPreset = onCycleEqPreset,
                onEqBandChange = onEqBandChange,
                onSelectSpeed = onSelectSpeed,
                onOpenFullscreenVis = onOpenFullscreenVis,
                onOpenPrefs = onOpenPrefs,
                onToggleChat = onToggleChat,
                onAddFiles = onAddFiles,
                onOpenDeviceScanner = onOpenDeviceScanner,
                onOpenUrlDialog = onOpenUrlDialog,
                onOpenPlaylistDialog = onOpenPlaylistDialog,
                onCloseApp = onCloseApp
            )
            return
        }
        "KEROPPI_POND" -> {
            KeroppiStudioDeck(
                activeTrack = activeTrack,
                indexedTracks = indexedTracks,
                currentIndex = currentIndex,
                selectedIndex = selectedIndex,
                isPlaying = isPlaying,
                positionMs = positionMs,
                durationMs = durationMs,
                progress = progress,
                shuffleEnabled = shuffleEnabled,
                repeatOneEnabled = repeatOneEnabled,
                volume = volume,
                eqEnabled = eqEnabled,
                eqPresetName = eqPresetName,
                eqBandLabels = eqBandLabels,
                eqBandLevels = eqBandLevels,
                liveBands = liveBands,
                animPhase = animPhase,
                activeLyric = activeLyric,
                readyUpdateTag = readyUpdateTag,
                showToolsDock = showToolsDock,
                showChat = showChat,
                communityEnabled = communityEnabled,
                inlineToolsDock = inlineToolsDock,
                playlistListState = playlistListState,
                onToggleToolsDock = onToggleToolsDock,
                onInstallReadyUpdate = onInstallReadyUpdate,
                onSelectTrack = onSelectTrack,
                onPlayTrack = onPlayTrack,
                onToggleFavorite = onToggleFavorite,
                onPrev = onPrev,
                onPlayPause = onPlayPause,
                onNext = onNext,
                onSeekMs = onSeek,
                onVolumeChange = onVolumeChange,
                onToggleMute = onToggleMute,
                onToggleShuffle = onToggleShuffle,
                onToggleRepeat = onToggleRepeat,
                onToggleEqEnabled = onToggleEqEnabled,
                onCycleEqPreset = onCycleEqPreset,
                onEqBandChange = onEqBandChange,
                onOpenFullscreenVis = onOpenFullscreenVis,
                onOpenPrefs = onOpenPrefs,
                onToggleChat = onToggleChat,
                onAddFiles = onAddFiles,
                onOpenDeviceScanner = onOpenDeviceScanner,
                onOpenUrlDialog = onOpenUrlDialog,
                onOpenPlaylistDialog = onOpenPlaylistDialog,
                onCloseApp = onCloseApp
            )
            return
        }
    }

    // Declarative BLUEPRINT_V4.1 Recursive Engine
    val pal = pack.spec.palette
    val isLight = pal.lightMode
    val shellTop = pal.shellTop.toComposeColor()
    val shellMid = pal.shellMid.toComposeColor()
    val shellBottom = pal.shellBottom.toComposeColor()
    val borderCol = pal.borderAccent.toComposeColor()
    val primary = pal.primaryAccent.toComposeColor()
    val secondary = pal.secondaryAccent.toComposeColor()
    val screenBg = pal.screenBg.toComposeColor()
    val textPrimary = pal.textPrimary.toComposeColor()
    val textSecondary = pal.textSecondary.toComposeColor()
    // Dark-well luminous contrast colors when a light porcelain shell frames a dark recessed display
    val screenTextPrimary = if (isLight) Color(0xFFE8FFF1) else textPrimary
    val screenTextSecondary = if (isLight) Color(0xFFA7E8C2) else textSecondary
    val screenPrimary = if (isLight) Color(0xFF5EE896) else primary
    val screenSecondary = if (isLight) Color(0xFFFF6B8B) else secondary
    val screenBottom = if (isLight) screenBg.copy(alpha = 0.94f) else shellBottom

    var activeDrawer by remember(pack.spec.slug) { mutableStateOf(blueprintV4.defaultDrawer) }
    val safeDuration = durationMs.coerceAtLeast(1L)
    val bassEnergy = ((liveBands.getOrElse(0) { 0.08f } + liveBands.getOrElse(1) { 0.08f }) * 0.5f).coerceIn(0f, 1f)
    val avgEnergy = if (liveBands.isEmpty()) 0.08f else (liveBands.sum() / liveBands.size).coerceIn(0f, 1f)
    val vuLeft = ((liveBands.take(8).average().toFloat()) * 1.25f).coerceIn(0.06f, 1f)
    val vuRight = ((liveBands.drop(8).ifEmpty { liveBands }.average().toFloat()) * 1.25f).coerceIn(0.06f, 1f)
    val speedSteps = remember { listOf(0.75f, 1.0f, 1.25f, 1.5f) }

    val telemetryValues = remember(activeTrack, isPlaying, bassEnergy, volume, eqEnabled, eqBandLevels, playbackSpeed, animPhase) {
        val stability = if (!isPlaying) "100%" else "${(100 - (bassEnergy * 5f).toInt()).coerceIn(94, 100)}%"
        val resonance = when {
            !isPlaying -> "STANDBY"
            bassEnergy > 0.72f -> "OVERDRIVE"
            eqEnabled -> "HARMONIC"
            else -> "OPTIMAL"
        }
        val bins = listOf("32 Hz", "64 Hz", "125 Hz", "250 Hz", "432 Hz", "500 Hz", "1.0 kHz", "2.0 kHz", "4.0 kHz", "8.0 kHz")
        var peakIdx = 4
        var peakVal = 0f
        if (isPlaying) {
            for (i in 0 until minOf(10, liveBands.size)) {
                if (liveBands[i] > peakVal) {
                    peakVal = liveBands[i]
                    peakIdx = i
                }
            }
        }
        val flux = if (isPlaying) bins.getOrElse(peakIdx) { "432 Hz" } else "432 Hz"
        val volDb = if (volume <= 0.01f) -40.0 else 20.0 * log10(volume.toDouble().coerceIn(0.01, 1.0))
        val eqAvg = if (eqEnabled && eqBandLevels.isNotEmpty()) eqBandLevels.map { it.toDouble() }.average() * 6.0 else 0.0
        val gainDb = (volDb * 0.25 + eqAvg).coerceIn(-18.0, 12.0)
        val dbText = if (gainDb >= 0.0) "+%.1f dB".format(gainDb) else "%.1f dB".format(gainDb)
        val bitrate = when {
            activeTrack == null -> "32-BIT LOSSLESS / 96KHZ"
            activeTrack.isStream -> "SUB-SPACE LIVE STREAM"
            activeTrack.bitrateKbps > 0 && activeTrack.sampleRateKhz > 0 ->
                "${activeTrack.bitrateKbps} KBPS / ${activeTrack.sampleRateKhz}KHZ"
            else -> "32-BIT LOSSLESS / 96KHZ"
        }
        val spClean = "%.2f".format(playbackSpeed).trimEnd('0').let { if (it.endsWith(".")) "${it}0" else it }
        mapOf(
            "CORE_STABILITY" to stability,
            "RESONANCE" to resonance,
            "AUDIO_FLUX" to flux,
            "DB_GAIN" to dbText,
            "BITRATE" to bitrate,
            "WARP_SPEED" to "WARP $spClean"
        )
    }

    var tapPulseCounter by remember { mutableIntStateOf(0) }
    val signalSnapshot = rememberV5SignalSnapshot(
        liveBands = liveBands,
        isPlaying = isPlaying,
        progress = progress,
        animPhase = animPhase,
        tapCounter = tapPulseCounter,
        motionRig = blueprintV4.motionRig
    )

    fun dispatchAction(rawAction: String) {
        tapPulseCounter++
        val action = rawAction.trim().uppercase()
        when {
            action == "PLAY_PAUSE" -> onPlayPause()
            action == "PREV" -> onPrev()
            action == "NEXT" -> onNext()
            action == "STOP_STANDBY" -> onStop()
            action == "SHUFFLE" -> onToggleShuffle()
            action == "REPEAT" -> onToggleRepeat()
            action == "CYCLE_EQ_PRESET" -> onCycleEqPreset()
            action == "TOGGLE_EQ" -> onToggleEqEnabled()
            action == "TOGGLE_MUTE" -> onToggleMute()
            action == "CYCLE_SPEED" -> {
                val nextIdx = (speedSteps.indexOfFirst { abs(it - playbackSpeed) < 0.05f } + 1) % speedSteps.size
                onSelectSpeed(speedSteps[nextIdx])
            }
            action == "OPEN_FULLSCREEN_VIS" -> onOpenFullscreenVis()
            action == "OPEN_PRO_EQ" -> onOpenProEq()
            action == "OPEN_PREFS" -> onOpenPrefs()
            action == "OPEN_SCANNER" -> onOpenDeviceScanner()
            action == "TOGGLE_TOOLS_DOCK" -> onToggleToolsDock()
            action == "TOGGLE_CHAT" -> onToggleChat()
            action == "CLOSE_DRAWER" -> activeDrawer = ""
            action == "CLOSE_APP" -> onCloseApp()
            action.startsWith("OPEN_DRAWER:") -> {
                activeDrawer = action.substringAfter(":").trim()
            }
            action.startsWith("TOGGLE_DRAWER:") -> {
                val target = action.substringAfter(":").trim()
                activeDrawer = if (activeDrawer == target) "" else target
            }
        }
    }

    fun isControlActive(action: String): Boolean {
        val norm = action.trim().uppercase()
        return when {
            norm == "SHUFFLE" -> shuffleEnabled
            norm == "REPEAT" -> repeatOneEnabled
            norm == "CYCLE_EQ_PRESET" || norm == "TOGGLE_EQ" -> eqEnabled
            norm == "STOP_STANDBY" -> !isPlaying
            norm == "PLAY_PAUSE" -> isPlaying
            norm.startsWith("TOGGLE_DRAWER:") || norm.startsWith("OPEN_DRAWER:") -> {
                activeDrawer == norm.substringAfter(":").trim()
            }
            else -> false
        }
    }

    val renderCtx = V4RenderContext(
        pack = pack,
        blueprintV4 = blueprintV4,
        isLight = isLight,
        shellTop = shellTop,
        shellMid = shellMid,
        shellBottom = shellBottom,
        borderCol = borderCol,
        primary = primary,
        secondary = secondary,
        screenBg = screenBg,
        textPrimary = textPrimary,
        textSecondary = textSecondary,
        screenTextPrimary = screenTextPrimary,
        screenTextSecondary = screenTextSecondary,
        screenPrimary = screenPrimary,
        screenSecondary = screenSecondary,
        screenBottom = screenBottom,
        activeTrack = activeTrack,
        indexedTracks = indexedTracks,
        currentIndex = currentIndex,
        isPlaying = isPlaying,
        positionMs = positionMs,
        safeDuration = safeDuration,
        progress = progress,
        volume = volume,
        eqEnabled = eqEnabled,
        eqPresetName = eqPresetName,
        eqBandLabels = eqBandLabels,
        eqBandLevels = eqBandLevels,
        liveBands = liveBands,
        animPhase = animPhase,
        signalSnapshot = signalSnapshot,
        onTriggerTapPulse = { tapPulseCounter++ },
        bassEnergy = bassEnergy,
        avgEnergy = avgEnergy,
        vuLeft = vuLeft,
        vuRight = vuRight,
        activeLyric = activeLyric,
        readyUpdateTag = readyUpdateTag,
        showToolsDock = showToolsDock,
        showChat = showChat,
        communityEnabled = communityEnabled,
        inlineToolsDock = inlineToolsDock,
        cutoutAssets = cutoutAssets,
        playlistListState = playlistListState,
        activeDrawer = activeDrawer,
        telemetryValues = telemetryValues,
        onSetActiveDrawer = { activeDrawer = it },
        dispatchAction = ::dispatchAction,
        isControlActive = ::isControlActive,
        onToggleToolsDock = onToggleToolsDock,
        onInstallReadyUpdate = onInstallReadyUpdate,
        onSelectTrack = onSelectTrack,
        onPlayTrack = onPlayTrack,
        onToggleFavorite = onToggleFavorite,
        onSeek = onSeek,
        onVolumeChange = onVolumeChange,
        onToggleMute = onToggleMute,
        onToggleEqEnabled = onToggleEqEnabled,
        onCycleEqPreset = onCycleEqPreset,
        onEqBandChange = onEqBandChange,
        onOpenFullscreenVis = onOpenFullscreenVis,
        onOpenPrefs = onOpenPrefs,
        onToggleChat = onToggleChat,
        onAddFiles = onAddFiles,
        onOpenDeviceScanner = onOpenDeviceScanner,
        onOpenUrlDialog = onOpenUrlDialog,
        onOpenPlaylistDialog = onOpenPlaylistDialog,
        onCloseApp = onCloseApp
    )

    fun hasOverlayHost(n: BlueprintV4LayoutNode): Boolean =
        n.type == "OVERLAY_HOST" || n.children.any { hasOverlayHost(it) }
    val treeHasOverlayHost = remember(blueprintV4.root) { hasOverlayHost(blueprintV4.root) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(shellTop, shellMid, shellBottom)))
            .systemBarsPadding()
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        V4RenderNode(blueprintV4.root, renderCtx, Modifier.fillMaxSize())

        // Fallback modal sheet when a deck defines drawers without an inline OVERLAY_HOST
        val modalDrawer = if (!treeHasOverlayHost && activeDrawer.isNotBlank()) blueprintV4.drawers[activeDrawer] else null
        if (modalDrawer != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.68f))
                    .clickable { activeDrawer = "" }
                    .padding(10.dp),
                contentAlignment = Alignment.BottomCenter
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(0.68f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(shellMid)
                        .border(1.2.dp, primary.copy(alpha = 0.8f), RoundedCornerShape(14.dp))
                        .clickable(enabled = false) {}
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = modalDrawer.title.ifBlank { activeDrawer.replace("_", " ") },
                            color = primary,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 11.sp,
                            maxLines = 1
                        )
                        V4ActionChip("✕ CLOSE", true, secondary, isLight, shellTop) { activeDrawer = "" }
                    }
                    Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                        V4RenderNode(modalDrawer, renderCtx, Modifier.fillMaxSize())
                    }
                }
            }
        }
    }
}

private class V4RenderContext(
    val pack: InstalledRemotePack,
    val blueprintV4: BlueprintV4Spec,
    val isLight: Boolean,
    val shellTop: Color,
    val shellMid: Color,
    val shellBottom: Color,
    val borderCol: Color,
    val primary: Color,
    val secondary: Color,
    val screenBg: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val screenTextPrimary: Color,
    val screenTextSecondary: Color,
    val screenPrimary: Color,
    val screenSecondary: Color,
    val screenBottom: Color,
    val activeTrack: Track?,
    val indexedTracks: List<Pair<Int, Track>>,
    val currentIndex: Int,
    val isPlaying: Boolean,
    val positionMs: Long,
    val safeDuration: Long,
    val progress: Float,
    val volume: Float,
    val eqEnabled: Boolean,
    val eqPresetName: String,
    val eqBandLabels: List<String>,
    val eqBandLevels: List<Float>,
    val liveBands: List<Float>,
    val animPhase: Float,
    val signalSnapshot: DeckSignalSnapshot,
    val onTriggerTapPulse: () -> Unit,
    val bassEnergy: Float,
    val avgEnergy: Float,
    val vuLeft: Float,
    val vuRight: Float,
    val activeLyric: String?,
    val readyUpdateTag: String?,
    val showToolsDock: Boolean,
    val showChat: Boolean,
    val communityEnabled: Boolean,
    val inlineToolsDock: (@Composable () -> Unit)?,
    val cutoutAssets: Map<String, ImageBitmap>,
    val playlistListState: LazyListState,
    val activeDrawer: String,
    val telemetryValues: Map<String, String>,
    val onSetActiveDrawer: (String) -> Unit,
    val dispatchAction: (String) -> Unit,
    val isControlActive: (String) -> Boolean,
    val onToggleToolsDock: () -> Unit,
    val onInstallReadyUpdate: () -> Unit,
    val onSelectTrack: (Int) -> Unit,
    val onPlayTrack: (Int) -> Unit,
    val onToggleFavorite: (Track) -> Unit,
    val onSeek: (Long) -> Unit,
    val onVolumeChange: (Float) -> Unit,
    val onToggleMute: () -> Unit,
    val onToggleEqEnabled: () -> Unit,
    val onCycleEqPreset: () -> Unit,
    val onEqBandChange: (Int, Float) -> Unit,
    val onOpenFullscreenVis: () -> Unit,
    val onOpenPrefs: () -> Unit,
    val onToggleChat: () -> Unit,
    val onAddFiles: () -> Unit,
    val onOpenDeviceScanner: () -> Unit,
    val onOpenUrlDialog: () -> Unit,
    val onOpenPlaylistDialog: () -> Unit,
    val onCloseApp: () -> Unit
)

private fun parseV4OverlayAlignment(variant: String): Alignment = when (variant.uppercase()) {
    "TOP_START" -> Alignment.TopStart
    "TOP_END" -> Alignment.TopEnd
    "TOP_CENTER" -> Alignment.TopCenter
    "BOTTOM_START" -> Alignment.BottomStart
    "BOTTOM_END" -> Alignment.BottomEnd
    "BOTTOM_CENTER" -> Alignment.BottomCenter
    else -> Alignment.Center
}

@Composable
private fun V4RenderNode(
    node: BlueprintV4LayoutNode,
    ctx: V4RenderContext,
    modifier: Modifier = Modifier
) {
    val kineticModifier = modifier.applyV5KineticBindings(node.motion, ctx.signalSnapshot)
    with(ctx) {
    val modifier = kineticModifier
    when (node.type) {
        "COLUMN" -> {
            Column(
                modifier = modifier,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                node.children.forEach { child ->
                    val childMod = if (child.weight > 0f) {
                        Modifier.fillMaxWidth().weight(child.weight)
                    } else {
                        Modifier.fillMaxWidth()
                    }
                    V4RenderNode(child, ctx, childMod)
                }
            }
        }
        "ROW" -> {
            Row(
                modifier = modifier,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                node.children.forEach { child ->
                    val childMod = if (child.weight > 0f) {
                        Modifier.weight(child.weight)
                    } else {
                        Modifier
                    }
                    V4RenderNode(child, ctx, childMod)
                }
            }
        }
        "OVERLAY" -> {
            Box(modifier = modifier) {
                node.children.forEach { child ->
                    val align = parseV4OverlayAlignment(child.variant)
                    V4RenderNode(child, ctx, Modifier.align(align))
                }
            }
        }
        "OVERLAY_HOST" -> {
            Box(modifier = modifier) {
                val drawerNode = if (activeDrawer.isNotBlank()) blueprintV4.drawers[activeDrawer] else null
                if (drawerNode != null) {
                    V4RenderNode(drawerNode, ctx, Modifier.fillMaxSize())
                } else if (node.children.isNotEmpty()) {
                    V4RenderNode(node.children.first(), ctx, Modifier.fillMaxSize())
                }
            }
        }
        "ANCHORED_STAGE" -> {
            val stageBase = cutoutAssets[node.baseAssetKey] ?: cutoutAssets[node.cutoutAssetKey]
            Box(
                modifier = modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                val stageMod = if (node.aspectRatio > 0f) {
                    Modifier.fillMaxWidth().aspectRatio(node.aspectRatio)
                } else {
                    Modifier.fillMaxSize()
                }
                BoxWithConstraints(modifier = stageMod) {
                    val stageW = maxWidth
                    val stageH = maxHeight
                    if (stageBase != null) {
                        Image(
                            bitmap = stageBase,
                            contentDescription = node.title.ifBlank { node.id },
                            contentScale = ContentScale.FillBounds,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    node.children.forEach { child ->
                        val rect = child.anchorRect
                        if (rect != null && rect.isValid()) {
                            val isInteractive = child.type == "TRANSPORT_DECK" || child.type == "ROTARY_KNOB"
                            val minTouch = if (isInteractive) 44.dp else 8.dp
                            val childW = maxOf(stageW * rect.w, minTouch).coerceAtMost(stageW)
                            val childH = maxOf(stageH * rect.h, minTouch).coerceAtMost(stageH)
                            val childX = (stageW * rect.x).coerceIn(0.dp, (stageW - childW).coerceAtLeast(0.dp))
                            val childY = (stageH * rect.y).coerceIn(0.dp, (stageH - childH).coerceAtLeast(0.dp))
                            V4RenderNode(
                                node = child,
                                ctx = ctx,
                                modifier = Modifier
                                    .offset(x = childX, y = childY)
                                    .width(childW)
                                    .height(childH)
                            )
                        } else {
                            V4RenderNode(child, ctx, Modifier.fillMaxSize())
                        }
                    }
                }
            }
        }
        "SPLIT_STAGE" -> {
            V4MaterialSurface(
                lighting = blueprintV4.lighting,
                isLight = isLight,
                surfaceTop = screenBg,
                surfaceBottom = screenBottom,
                accent = screenPrimary,
                secondary = screenSecondary,
                border = borderCol,
                energy = bassEnergy,
                animPhase = animPhase,
                modifier = modifier
            ) {
                if (node.children.size >= 3) {
                    // True 3-wing weighted hardware stage (Left Wing / Center Hero / Right Wing)
                    Row(
                        modifier = Modifier.fillMaxSize().padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val left = node.children[0]
                        val center = node.children[1]
                        val right = node.children[2]
                        V4RenderNode(left, ctx, Modifier.weight(left.weight.takeIf { it > 0f } ?: 1f).fillMaxHeight())
                        V4RenderNode(center, ctx, Modifier.weight(center.weight.takeIf { it > 0f } ?: 1.3f).fillMaxHeight())
                        V4RenderNode(right, ctx, Modifier.weight(right.weight.takeIf { it > 0f } ?: 1f).fillMaxHeight())
                    }
                } else {
                    // Built-in 3-zone telemetry + promoted variant visualizer well
                    Column(
                        modifier = Modifier.fillMaxSize().padding(10.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        if (node.telemetryKeys.isNotEmpty()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                node.telemetryKeys.take(4).forEach { tk ->
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            text = tk.replace("_", " "),
                                            color = screenTextSecondary,
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 7.sp,
                                            maxLines = 1
                                        )
                                        Text(
                                            text = telemetryValues[tk] ?: "--",
                                            color = screenPrimary,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 11.sp,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                        V4VisualizerCanvas(
                            variant = node.variant,
                            isPlaying = isPlaying,
                            liveBands = liveBands,
                            animPhase = animPhase,
                            bassEnergy = bassEnergy,
                            avgEnergy = avgEnergy,
                            primary = screenPrimary,
                            secondary = screenSecondary,
                            borderCol = borderCol,
                            cutoutBitmap = cutoutAssets[node.cutoutAssetKey],
                            beatReactive = node.beatReactive,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .clickable { onOpenFullscreenVis() }
                        )
                    }
                }
            }
        }
        "VISUALIZER_WELL" -> {
            V4MaterialSurface(
                lighting = blueprintV4.lighting,
                isLight = isLight,
                surfaceTop = screenBg,
                surfaceBottom = screenBottom,
                accent = screenPrimary,
                secondary = screenSecondary,
                border = borderCol,
                energy = bassEnergy,
                animPhase = animPhase,
                modifier = modifier
            ) {
                V4VisualizerCanvas(
                    variant = node.variant,
                    isPlaying = isPlaying,
                    liveBands = liveBands,
                    animPhase = animPhase,
                    bassEnergy = bassEnergy,
                    avgEnergy = avgEnergy,
                    primary = screenPrimary,
                    secondary = screenSecondary,
                    borderCol = borderCol,
                    cutoutBitmap = cutoutAssets[node.cutoutAssetKey],
                    beatReactive = node.beatReactive,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(6.dp)
                        .clickable { onOpenFullscreenVis() }
                )
            }
        }
        "ROTARY_KNOB" -> {
            V4RotaryKnobLeaf(
                title = node.title.ifBlank { "GAIN" },
                value = volume,
                primary = screenPrimary,
                secondary = screenSecondary,
                borderCol = borderCol,
                textSecondary = screenTextSecondary,
                onValueChange = onVolumeChange,
                baseBitmap = cutoutAssets[node.baseAssetKey],
                capBitmap = cutoutAssets[node.capAssetKey],
                modifier = modifier
            )
        }
        "ANALOG_VU" -> {
            V4AnalogVuLeaf(
                vuLeft = vuLeft,
                vuRight = vuRight,
                screenBg = screenBg,
                primary = screenPrimary,
                secondary = screenSecondary,
                borderCol = borderCol,
                textSecondary = screenTextSecondary,
                stacked = node.variant == "STACKED",
                faceplateBitmap = cutoutAssets[node.baseAssetKey],
                modifier = modifier
            )
        }
        "BULKHEAD_HEADER" -> {
            V4MaterialSurface(
                lighting = blueprintV4.lighting,
                isLight = isLight,
                surfaceTop = shellTop,
                surfaceBottom = shellMid,
                accent = primary,
                secondary = secondary,
                border = borderCol,
                energy = bassEnergy,
                animPhase = animPhase,
                modifier = modifier
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = node.title.ifBlank { pack.spec.name.uppercase() },
                            color = primary,
                            fontWeight = FontWeight.Black,
                            fontSize = 16.sp,
                            letterSpacing = 1.sp,
                            maxLines = 1,
                            modifier = Modifier.clickable { onSetActiveDrawer("") }
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (!readyUpdateTag.isNullOrBlank()) {
                                V4ActionChip("UPD", true, secondary, isLight, shellTop) { onInstallReadyUpdate() }
                            }
                            if (communityEnabled) {
                                V4ActionChip("COM", showChat, primary, isLight, shellTop) { onToggleChat() }
                            }
                            V4ActionChip("CFG", false, secondary, isLight, shellTop) { onOpenPrefs() }
                            V4ActionChip("✕", false, Color(0xFFFF6B6B), isLight, shellTop) { onCloseApp() }
                        }
                    }
                    if (node.subtitle.isNotBlank() || node.telemetryKeys.isNotEmpty()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = node.subtitle.ifBlank { if (isPlaying) "SYSTEM: ACTIVE" else "SYSTEM: STANDBY" },
                                color = textSecondary,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 7.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            node.telemetryKeys.firstOrNull()?.let { tk ->
                                Text(
                                    text = telemetryValues[tk] ?: "",
                                    color = secondary,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 7.5.sp,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                    if (showToolsDock && inlineToolsDock != null) {
                        inlineToolsDock()
                    }
                }
            }
        }
        "TELEMETRY_CLUSTER" -> {
            if (node.variant == "STACKED") {
                Column(
                    modifier = modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    node.telemetryKeys.forEach { tk ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(tk.replace("_", " "), color = screenTextSecondary, fontFamily = FontFamily.Monospace, fontSize = 6.8.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(telemetryValues[tk] ?: "--", color = screenPrimary, fontWeight = FontWeight.ExtraBold, fontSize = 10.sp, maxLines = 1)
                        }
                    }
                }
            } else {
                Row(
                    modifier = modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    node.telemetryKeys.forEach { tk ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(tk.replace("_", " "), color = screenTextSecondary, fontFamily = FontFamily.Monospace, fontSize = 7.5.sp, maxLines = 1)
                            Text(telemetryValues[tk] ?: "--", color = screenPrimary, fontWeight = FontWeight.Bold, fontSize = 11.sp, maxLines = 1)
                        }
                    }
                }
            }
        }
        "NOW_PLAYING_CONSOLE" -> {
            V4MaterialSurface(
                lighting = blueprintV4.lighting,
                isLight = isLight,
                surfaceTop = screenBg,
                surfaceBottom = screenBottom,
                accent = screenPrimary,
                secondary = screenSecondary,
                border = borderCol,
                energy = bassEnergy,
                animPhase = animPhase,
                modifier = modifier
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = activeTrack?.title?.uppercase() ?: pack.spec.name.uppercase(),
                        color = screenPrimary,
                        fontWeight = FontWeight.Black,
                        fontSize = 14.sp,
                        maxLines = 1,
                        modifier = Modifier.fillMaxWidth().basicMarquee(),
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = activeLyric?.uppercase()
                            ?: activeTrack?.artist?.takeIf { it.isNotBlank() }?.uppercase()
                            ?: "READY // LOAD TRACKS",
                        color = screenSecondary,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.5.sp,
                        maxLines = 1,
                        modifier = Modifier.fillMaxWidth().basicMarquee(),
                        textAlign = TextAlign.Center
                    )
                    DeckHorizontalSliderBox(
                        onValueFractionChange = { frac ->
                            if (activeTrack?.isStream != true) {
                                onSeek((frac.coerceIn(0f, 1f) * safeDuration).toLong())
                            }
                        },
                        modifier = Modifier.fillMaxWidth().height(18.dp)
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val barH = 7.dp.toPx()
                            val topY = (size.height - barH) * 0.5f
                            val thumbX = (size.width * progress.coerceIn(0f, 1f)).coerceIn(4f, size.width - 4f)
                            drawRoundRect(Color(0xFF07101A), Offset(0f, topY), Size(size.width, barH), CornerRadius(4f, 4f))
                            drawRoundRect(
                                brush = Brush.horizontalGradient(listOf(screenPrimary, screenSecondary)),
                                topLeft = Offset(0f, topY),
                                size = Size(thumbX, barH),
                                cornerRadius = CornerRadius(4f, 4f)
                            )
                            drawRoundRect(screenSecondary, Offset(thumbX - 2.dp.toPx(), topY - 3.dp.toPx()), Size(4.dp.toPx(), barH + 6.dp.toPx()), CornerRadius(2f, 2f))
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(formatV4Time(positionMs), color = screenTextSecondary, fontFamily = FontFamily.Monospace, fontSize = 8.5.sp)
                        Text(
                            text = "PLAYBACK SPEED: ${telemetryValues["WARP_SPEED"] ?: "WARP 1.0"}",
                            color = screenTextSecondary,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 8.5.sp,
                            modifier = Modifier.clickable { dispatchAction("CYCLE_SPEED") }
                        )
                        Text(
                            text = if (activeTrack?.isStream == true) "LIVE" else formatV4Time(safeDuration),
                            color = screenTextSecondary,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 8.5.sp
                        )
                    }
                }
            }
        }
        "TRANSPORT_DECK" -> {
            Row(
                modifier = modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                node.controls.forEach { ctrl ->
                    val active = isControlActive(ctrl.action)
                    val rim = when {
                        ctrl.accentRole == "HERO" -> primary
                        active -> primary
                        else -> borderCol
                    }
                    Column(
                        modifier = Modifier.weight(ctrl.weight),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        val btnBitmap = (if (active && ctrl.activeAssetKey.isNotBlank()) cutoutAssets[ctrl.activeAssetKey] else null)
                            ?: cutoutAssets[ctrl.idleAssetKey]
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(if (node.variant == "PRIMARY_PILLS") 48.dp else 44.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(
                                    if (btnBitmap != null) Color.Transparent
                                    else if (active || ctrl.accentRole == "HERO") rim.copy(alpha = 0.22f)
                                    else shellMid
                                )
                                .border(
                                    width = if (btnBitmap != null && !active) 0.dp else 1.4.dp,
                                    color = if (btnBitmap != null && !active) Color.Transparent else rim,
                                    shape = RoundedCornerShape(18.dp)
                                )
                                .clickable { dispatchAction(ctrl.action) }
                                .padding(horizontal = if (btnBitmap != null) 2.dp else 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (btnBitmap != null) {
                                Image(
                                    bitmap = btnBitmap,
                                    contentDescription = ctrl.label,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Text(
                                    text = ctrl.label,
                                    color = if (active || ctrl.accentRole == "HERO") textPrimary else secondary,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = if (node.variant == "PRIMARY_PILLS") 11.sp else 9.5.sp,
                                    maxLines = 1
                                )
                            }
                        }
                        if (ctrl.subLabel.isNotBlank()) {
                            Text(
                                text = ctrl.subLabel,
                                color = rim.copy(alpha = 0.85f),
                                fontFamily = FontFamily.Monospace,
                                fontSize = 7.sp,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
        "AUDIO_COIL_MATRIX" -> {
            V4MaterialSurface(
                lighting = blueprintV4.lighting,
                isLight = isLight,
                surfaceTop = screenBg,
                surfaceBottom = screenBottom,
                accent = screenPrimary,
                secondary = screenSecondary,
                border = screenPrimary,
                energy = bassEnergy,
                animPhase = animPhase,
                modifier = modifier
            ) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = node.title.ifBlank { "AUDIO COIL // EQ MATRIX" },
                            color = screenPrimary,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 9.5.sp
                        )
                        V4ActionChip("CLOSE ✕", true, screenPrimary) { onSetActiveDrawer("") }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("OUTPUT: ${(volume * 100).toInt()}%", color = screenTextSecondary, fontFamily = FontFamily.Monospace, fontSize = 8.5.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            V4ActionChip(if (volume <= 0.01f) "UNMUTE" else "MUTE", volume <= 0.01f, screenSecondary) { onToggleMute() }
                            V4ActionChip(if (eqEnabled) "EQ: ON" else "EQ: OFF", eqEnabled, screenPrimary) { onToggleEqEnabled() }
                            V4ActionChip(eqPresetName.take(6).uppercase(), false, screenSecondary) { onCycleEqPreset() }
                        }
                    }
                    DeckHorizontalSliderBox(
                        onValueFractionChange = onVolumeChange,
                        modifier = Modifier.fillMaxWidth().height(20.dp)
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val bh = 7.dp.toPx()
                            val ty = (size.height - bh) * 0.5f
                            drawRoundRect(Color(0xFF06101B), Offset(0f, ty), Size(size.width, bh), CornerRadius(4f, 4f))
                            drawRoundRect(Brush.horizontalGradient(listOf(primary, secondary)), Offset(0f, ty), Size(size.width * volume.coerceIn(0f, 1f), bh), CornerRadius(4f, 4f))
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        for (i in 0 until minOf(5, eqBandLevels.size.coerceAtLeast(5))) {
                            val lvl = eqBandLevels.getOrElse(i) { 0f }.coerceIn(-1f, 1f)
                            Column(
                                modifier = Modifier.weight(1f).fillMaxHeight(),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text("%+.0f".format(lvl * 12f), color = screenPrimary, fontFamily = FontFamily.Monospace, fontSize = 8.sp)
                                DeckVerticalEqFaderBox(
                                    bandIndex = i,
                                    eqEnabled = eqEnabled,
                                    onToggleEqEnabled = onToggleEqEnabled,
                                    onEqBandChange = onEqBandChange,
                                    modifier = Modifier.weight(1f).fillMaxWidth()
                                ) {
                                    Canvas(modifier = Modifier.fillMaxSize()) {
                                        val cx = size.width * 0.5f
                                        val pad = 8.dp.toPx()
                                        val trackH = (size.height - pad * 2f).coerceAtLeast(10f)
                                        val midY = pad + trackH * 0.5f
                                        val thumbY = pad + (1f - (lvl + 1f) * 0.5f) * trackH
                                        drawLine(borderCol.copy(alpha = 0.4f), Offset(cx, pad), Offset(cx, pad + trackH), 5.dp.toPx(), StrokeCap.Round)
                                        drawLine(if (eqEnabled) primary else textSecondary, Offset(cx, midY), Offset(cx, thumbY), 4.dp.toPx(), StrokeCap.Round)
                                        drawRoundRect(secondary, Offset(cx - 9.dp.toPx(), thumbY - 4.dp.toPx()), Size(18.dp.toPx(), 8.dp.toPx()), CornerRadius(3f, 3f))
                                    }
                                }
                                Text(eqBandLabels.getOrElse(i) { "${i + 1}" }, color = screenTextSecondary, fontFamily = FontFamily.Monospace, fontSize = 8.sp)
                            }
                        }
                    }
                }
            }
        }
        "QUEUE_DRAWER" -> {
            V4MaterialSurface(
                lighting = blueprintV4.lighting,
                isLight = isLight,
                surfaceTop = screenBg,
                surfaceBottom = screenBottom,
                accent = screenSecondary,
                secondary = screenPrimary,
                border = borderCol,
                energy = bassEnergy,
                animPhase = animPhase,
                modifier = modifier
            ) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("${node.title.ifBlank { "QUEUE" }} (${indexedTracks.size})", color = screenPrimary, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.ExtraBold, fontSize = 9.5.sp)
                        V4ActionChip("CLOSE ✕", true, screenPrimary) { onSetActiveDrawer("") }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        V4ActionChip("+FILES", false, screenPrimary) { onAddFiles() }
                        V4ActionChip("SCAN", false, screenPrimary) { onOpenDeviceScanner() }
                        V4ActionChip("URL", false, screenSecondary) { onOpenUrlDialog() }
                        V4ActionChip("LISTS", false, screenSecondary) { onOpenPlaylistDialog() }
                    }
                    LazyColumn(
                        state = playlistListState,
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items(indexedTracks, key = { (idx, tr) -> "${idx}_${tr.sha256}_${tr.title}" }) { (idx, track) ->
                            val isCur = idx == currentIndex
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (isCur) screenPrimary.copy(alpha = 0.22f) else screenBg.copy(alpha = 0.78f))
                                    .border(1.dp, if (isCur) screenPrimary else borderCol.copy(alpha = 0.45f), RoundedCornerShape(6.dp))
                                    .clickable {
                                        onSelectTrack(idx)
                                        onPlayTrack(idx)
                                    }
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text("%02d".format(idx + 1), color = screenSecondary, fontFamily = FontFamily.Monospace, fontSize = 9.sp)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(track.title, color = screenTextPrimary, fontWeight = FontWeight.Bold, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    if (track.artist.isNotBlank()) {
                                        Text(track.artist, color = screenTextSecondary, fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                                Text(
                                    text = if (track.isFavorite) "★" else "☆",
                                    color = if (track.isFavorite) screenSecondary else screenTextSecondary,
                                    fontSize = 12.sp,
                                    modifier = Modifier.clickable { onToggleFavorite(track) }
                                )
                            }
                        }
                    }
                }
            }
        }
        "ENGINEERING_BEZEL" -> {
            val targetDrawer = node.drawerId.ifBlank { "QUEUE" }
            val open = activeDrawer == targetDrawer
            Box(
                modifier = modifier
                    .fillMaxWidth()
                    .height(24.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(shellMid)
                    .border(1.dp, if (open) primary else borderCol.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
                    .clickable { dispatchAction("TOGGLE_DRAWER:$targetDrawer") },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (open) "▼ RETURN TO STAGE" else "${node.title.ifBlank { "HARDWARE INTERFACE" }} [${indexedTracks.size}]",
                    color = if (open) primary else textSecondary,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 7.5.sp,
                    maxLines = 1
                )
            }
        }
        "PARTICLE_EMITTER" -> {
            val emitterSpec = blueprintV4.motionRig?.emitters?.firstOrNull {
                node.emitterId.isNotBlank() && it.id == node.emitterId
            } ?: blueprintV4.motionRig?.emitters?.firstOrNull()
                ?: BlueprintV5ParticleEmitterSpec(id = node.id.ifBlank { "default_emitter" })
            V5ParticleEmitterLeaf(
                spec = emitterSpec,
                snapshot = signalSnapshot,
                fallbackColor = primary,
                modifier = modifier
            )
        }
        "SHADER_STAGE" -> {
            val shaderSpec = blueprintV4.motionRig?.shaders?.firstOrNull {
                node.shaderId.isNotBlank() && it.id == node.shaderId
            } ?: blueprintV4.motionRig?.shaders?.firstOrNull()
                ?: BlueprintV5ShaderStageSpec(id = node.id.ifBlank { "default_shader" })
            V5ShaderStageLeaf(
                spec = shaderSpec,
                snapshot = signalSnapshot,
                screenBg = screenBg,
                primary = screenPrimary,
                secondary = screenSecondary,
                modifier = modifier
            )
        }
        "ACTOR_RIG" -> {
            val actorSpec = blueprintV4.motionRig?.actors?.firstOrNull {
                node.actorId.isNotBlank() && it.id == node.actorId
            } ?: blueprintV4.motionRig?.actors?.firstOrNull()
                ?: BlueprintV5ActorRigSpec(
                    id = node.id.ifBlank { "default_actor" },
                    assetKey = node.cutoutAssetKey.ifBlank { "mascot" }
                )
            V5ActorRigLeaf(
                spec = actorSpec,
                snapshot = signalSnapshot,
                cutoutAssets = cutoutAssets,
                accentColor = primary,
                onTapActor = onTriggerTapPulse,
                modifier = modifier
            )
        }
    }
    }
}

// ============================================================================
// PROMOTED V4.1 VARIANT VISUALIZER ENGINE + BEAT-REACTIVE CUTOUT SLOT
// ============================================================================
@Composable
private fun V4VisualizerCanvas(
    variant: String,
    isPlaying: Boolean,
    liveBands: List<Float>,
    animPhase: Float,
    bassEnergy: Float,
    avgEnergy: Float,
    primary: Color,
    secondary: Color,
    borderCol: Color,
    cutoutBitmap: ImageBitmap?,
    beatReactive: Boolean,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            when (variant.uppercase()) {
                "WARP_PLASMA" -> drawV4WarpPlasma(isPlaying, animPhase, bassEnergy, avgEnergy, primary, secondary)
                "MIRROR_LED_10" -> drawV4MirrorLed10(isPlaying, liveBands, animPhase, primary, secondary)
                "RADIAL_RING" -> drawV4RadialRing(liveBands, animPhase, bassEnergy, primary, secondary)
                "CRT_WAVE" -> drawV4CrtWave(liveBands, animPhase, primary, secondary)
                "OSCILLOSCOPE" -> drawV4Oscilloscope(liveBands, animPhase, primary, secondary, borderCol)
                else -> drawV4SpectrumBars(liveBands, primary, secondary)
            }
        }
        if (cutoutBitmap != null) {
            val scale = if (beatReactive && isPlaying) 1f + bassEnergy * 0.14f else 1f
            Image(
                bitmap = cutoutBitmap,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize(0.58f)
                    .graphicsLayer(scaleX = scale, scaleY = scale)
            )
        }
    }
}

private fun DrawScope.drawV4WarpPlasma(
    isPlaying: Boolean,
    animPhase: Float,
    bassEnergy: Float,
    avgEnergy: Float,
    primary: Color,
    secondary: Color
) {
    val cx = size.width * 0.5f
    val coreHalfW = (size.width * 0.16f).coerceIn(22.dp.toPx(), 48.dp.toPx())
    val tubeTop = size.height * 0.10f
    val tubeBot = size.height * 0.90f
    val tubeH = (tubeBot - tubeTop).coerceAtLeast(20f)
    val pulse = if (isPlaying) 0.72f + bassEnergy * 0.45f else 0.55f

    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(primary.copy(alpha = 0.34f * pulse), Color.Transparent),
            center = Offset(cx, size.height * 0.5f),
            radius = coreHalfW * 2.8f
        ),
        radius = coreHalfW * 2.8f,
        center = Offset(cx, size.height * 0.5f)
    )
    drawRect(
        brush = Brush.horizontalGradient(
            colors = listOf(primary.copy(alpha = 0.28f), Color(0xFF0A243A).copy(alpha = 0.65f), primary.copy(alpha = 0.28f)),
            startX = cx - coreHalfW,
            endX = cx + coreHalfW
        ),
        topLeft = Offset(cx - coreHalfW, tubeTop),
        size = Size(coreHalfW * 2f, tubeH)
    )
    // Branching plasma bolt
    val bolt = Path()
    val segs = 14
    for (s in 0..segs) {
        val frac = s.toFloat() / segs
        val y = tubeTop + frac * tubeH
        val env = sin(frac * PI).toFloat()
        val jitter = sin(animPhase * 2f + s * 1.8f) * coreHalfW * (0.42f + avgEnergy * 0.3f) * env
        if (s == 0) bolt.moveTo(cx + jitter, y) else bolt.lineTo(cx + jitter, y)
    }
    drawPath(bolt, primary.copy(alpha = 0.85f), style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawPath(bolt, Color.White.copy(alpha = 0.92f), style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))

    // 5 magnetic constriction ellipses
    for (r in 0 until 5) {
        val ry = tubeTop + ((r + 0.5f) / 5f) * tubeH
        val glow = (0.5f + 0.5f * sin(animPhase * 1.2f - r * 0.9f)).coerceIn(0.35f, 1f)
        drawOval(
            color = primary.copy(alpha = 0.7f * glow),
            topLeft = Offset(cx - coreHalfW, ry - coreHalfW * 0.16f),
            size = Size(coreHalfW * 2f, coreHalfW * 0.32f),
            style = Stroke(width = 1.6.dp.toPx())
        )
    }
    // Top & bottom containment collars
    drawOval(secondary.copy(alpha = 0.85f), Offset(cx - coreHalfW * 1.25f, tubeTop - 6.dp.toPx()), Size(coreHalfW * 2.5f, 12.dp.toPx()), style = Stroke(2.dp.toPx()))
    drawOval(secondary.copy(alpha = 0.85f), Offset(cx - coreHalfW * 1.25f, tubeBot - 6.dp.toPx()), Size(coreHalfW * 2.5f, 12.dp.toPx()), style = Stroke(2.dp.toPx()))
}

private fun DrawScope.drawV4MirrorLed10(
    isPlaying: Boolean,
    liveBands: List<Float>,
    animPhase: Float,
    primary: Color,
    secondary: Color
) {
    val rows = 10
    val rowH = size.height / rows
    val midX = size.width * 0.5f
    val halfW = midX - 10.dp.toPx()
    val segs = 12
    val segPitch = halfW / segs
    val segW = (segPitch * 0.62f).coerceAtLeast(2f)
    for (r in 0 until rows) {
        val bIdx = ((r * 15) / 9).coerceIn(0, 15)
        val raw = liveBands.getOrElse(bIdx) { 0.12f }
        val level = if (isPlaying) raw.coerceIn(0.12f, 1f) else (0.25f + 0.55f * sin(r * 0.35f + 0.4f)).coerceIn(0.15f, 0.85f)
        val activeL = (level * segs).toInt().coerceIn(1, segs)
        val activeR = ((level + sin(animPhase + r) * 0.08f).coerceIn(0.1f, 1f) * segs).toInt().coerceIn(1, segs)
        val col = if (r in 3..6) secondary else primary
        val topY = r * rowH + rowH * 0.2f
        val barH = (rowH * 0.58f).coerceAtLeast(3f)
        for (s in 0 until activeL) {
            drawRoundRect(col, Offset(midX - 6.dp.toPx() - (s + 1) * segPitch, topY), Size(segW, barH), CornerRadius(1.5f, 1.5f))
        }
        for (s in 0 until activeR) {
            drawRoundRect(col, Offset(midX + 6.dp.toPx() + s * segPitch, topY), Size(segW, barH), CornerRadius(1.5f, 1.5f))
        }
    }
}

private fun DrawScope.drawV4RadialRing(
    liveBands: List<Float>,
    animPhase: Float,
    bassEnergy: Float,
    primary: Color,
    secondary: Color
) {
    val cx = size.width * 0.5f
    val cy = size.height * 0.5f
    val baseR = size.minDimension * 0.24f
    val maxRay = size.minDimension * 0.22f
    val rays = 36
    drawCircle(primary.copy(alpha = 0.22f + bassEnergy * 0.25f), baseR * (1.1f + bassEnergy * 0.2f), Offset(cx, cy))
    for (i in 0 until rays) {
        val ang = (i.toFloat() / rays) * (2.0 * PI) + animPhase * 0.25
        val lvl = liveBands.getOrElse(i % liveBands.size.coerceAtLeast(1)) { 0.12f }.coerceIn(0.1f, 1f)
        val r1 = baseR
        val r2 = baseR + maxRay * lvl
        val col = if (i % 2 == 0) primary else secondary
        drawLine(
            color = col,
            start = Offset(cx + (cos(ang) * r1).toFloat(), cy + (sin(ang) * r1).toFloat()),
            end = Offset(cx + (cos(ang) * r2).toFloat(), cy + (sin(ang) * r2).toFloat()),
            strokeWidth = 2.6.dp.toPx(),
            cap = StrokeCap.Round
        )
    }
}

private fun DrawScope.drawV4CrtWave(
    liveBands: List<Float>,
    animPhase: Float,
    primary: Color,
    secondary: Color
) {
    val midY = size.height * 0.5f
    val amp = size.height * 0.36f
    val pts = 40
    val p1 = Path()
    val p2 = Path()
    for (i in 0..pts) {
        val frac = i.toFloat() / pts
        val x = frac * size.width
        val lvl = liveBands.getOrElse((frac * 15).toInt().coerceIn(0, 15)) { 0.12f }
        val y1 = midY + sin(frac * 4.0 * PI + animPhase * 1.4).toFloat() * amp * lvl
        val y2 = midY + cos(frac * 3.0 * PI - animPhase * 1.1).toFloat() * amp * 0.7f * lvl
        if (i == 0) {
            p1.moveTo(x, y1)
            p2.moveTo(x, y2)
        } else {
            p1.lineTo(x, y1)
            p2.lineTo(x, y2)
        }
    }
    drawPath(p1, primary, style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round))
    drawPath(p2, secondary.copy(alpha = 0.8f), style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round))
}

private fun DrawScope.drawV4Oscilloscope(
    liveBands: List<Float>,
    animPhase: Float,
    primary: Color,
    secondary: Color,
    borderCol: Color
) {
    val cx = size.width * 0.5f
    val cy = size.height * 0.5f
    val r = size.minDimension * 0.42f
    drawCircle(borderCol.copy(alpha = 0.35f), r, Offset(cx, cy), style = Stroke(1.dp.toPx()))
    drawCircle(borderCol.copy(alpha = 0.25f), r * 0.5f, Offset(cx, cy), style = Stroke(1.dp.toPx()))
    drawLine(borderCol.copy(alpha = 0.25f), Offset(cx - r, cy), Offset(cx + r, cy), 1.dp.toPx())
    drawLine(borderCol.copy(alpha = 0.25f), Offset(cx, cy - r), Offset(cx, cy + r), 1.dp.toPx())

    val path = Path()
    val steps = 64
    val e0 = liveBands.getOrElse(1) { 0.3f }.coerceIn(0.2f, 1f)
    val e1 = liveBands.getOrElse(5) { 0.3f }.coerceIn(0.2f, 1f)
    for (s in 0..steps) {
        val t = (s.toFloat() / steps) * (2.0 * PI)
        val x = cx + (sin(t * 2.0 + animPhase) * r * 0.85f * e0).toFloat()
        val y = cy + (sin(t * 3.0 + animPhase * 0.7) * r * 0.85f * e1).toFloat()
        if (s == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    drawPath(path, primary, style = Stroke(2.dp.toPx()))
    drawCircle(secondary, 3.dp.toPx(), Offset(cx, cy))
}

private fun DrawScope.drawV4SpectrumBars(
    liveBands: List<Float>,
    primary: Color,
    secondary: Color
) {
    val count = 16
    val barPitch = size.width / count
    val barW = (barPitch * 0.62f).coerceAtLeast(3f)
    for (i in 0 until count) {
        val lvl = liveBands.getOrElse(i) { 0.1f }.coerceIn(0.08f, 1f)
        val bh = size.height * 0.85f * lvl
        val col = if (i in 4..11) secondary else primary
        drawRoundRect(
            color = col.copy(alpha = 0.88f),
            topLeft = Offset(i * barPitch + (barPitch - barW) * 0.5f, size.height - bh),
            size = Size(barW, bh),
            cornerRadius = CornerRadius(3f, 3f)
        )
    }
}

// ============================================================================
// PROMOTED V4.1 HARDWARE LEAVES: ROTARY KNOB & TWIN ANALOG VU METERS
// ============================================================================
@Composable
private fun V4RotaryKnobLeaf(
    title: String,
    value: Float,
    primary: Color,
    secondary: Color,
    borderCol: Color,
    textSecondary: Color,
    onValueChange: (Float) -> Unit,
    baseBitmap: ImageBitmap? = null,
    capBitmap: ImageBitmap? = null,
    modifier: Modifier = Modifier
) {
    val latestVal by rememberUpdatedState(value)
    val latestChange by rememberUpdatedState(onValueChange)
    val dragMod = Modifier
        .size(52.dp)
        .pointerInput(Unit) {
            detectDragGestures { change, dragAmount ->
                change.consume()
                val delta = (-dragAmount.y + dragAmount.x) * 0.0045f
                latestChange((latestVal + delta).coerceIn(0f, 1f))
            }
        }
    Column(
        modifier = modifier.padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        if (baseBitmap != null || capBitmap != null) {
            Box(modifier = dragMod, contentAlignment = Alignment.Center) {
                if (baseBitmap != null) {
                    Image(
                        bitmap = baseBitmap,
                        contentDescription = "$title base",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val r = size.minDimension * 0.46f
                        val c = Offset(size.width * 0.5f, size.height * 0.5f)
                        drawArc(
                            color = primary,
                            startAngle = 135f,
                            sweepAngle = 270f * value.coerceIn(0f, 1f),
                            useCenter = false,
                            topLeft = Offset(c.x - r, c.y - r),
                            size = Size(r * 2f, r * 2f),
                            style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }
                }
                if (capBitmap != null) {
                    val rotDeg = -135f + 270f * value.coerceIn(0f, 1f)
                    Image(
                        bitmap = capBitmap,
                        contentDescription = "$title knob",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize(0.84f)
                            .graphicsLayer { rotationZ = rotDeg }
                    )
                }
            }
        } else {
        Canvas(modifier = dragMod) {
            val r = size.minDimension * 0.44f
            val c = Offset(size.width * 0.5f, size.height * 0.5f)
            // 270-degree calibrated arc
            drawArc(
                color = borderCol.copy(alpha = 0.35f),
                startAngle = 135f,
                sweepAngle = 270f,
                useCenter = false,
                topLeft = Offset(c.x - r, c.y - r),
                size = Size(r * 2f, r * 2f),
                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
            )
            drawArc(
                color = primary,
                startAngle = 135f,
                sweepAngle = 270f * value.coerceIn(0f, 1f),
                useCenter = false,
                topLeft = Offset(c.x - r, c.y - r),
                size = Size(r * 2f, r * 2f),
                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
            )
            // Metallic dial face
            drawCircle(
                brush = Brush.radialGradient(listOf(Color(0xFF2B3D52), Color(0xFF0D1724)), c, r * 0.8f),
                radius = r * 0.76f,
                center = c
            )
            val angleDeg = 135.0 + 270.0 * value.coerceIn(0f, 1f)
            val rad = angleDeg * (PI / 180.0)
            drawLine(
                color = secondary,
                start = c,
                end = Offset(c.x + (cos(rad) * r * 0.65f).toFloat(), c.y + (sin(rad) * r * 0.65f).toFloat()),
                strokeWidth = 2.6.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
        }
        Text(
            text = "$title ${(value * 100).toInt()}%",
            color = textSecondary,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 7.5.sp,
            maxLines = 1
        )
    }
}

@Composable
private fun V4AnalogVuMeterCard(
    label: String,
    level: Float,
    screenBg: Color,
    primary: Color,
    secondary: Color,
    borderCol: Color,
    textSecondary: Color,
    faceplateBitmap: ImageBitmap? = null,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(screenBg)
            .border(1.dp, borderCol.copy(alpha = 0.65f), RoundedCornerShape(8.dp))
            .padding(if (faceplateBitmap != null) 0.dp else 4.dp)
    ) {
        if (faceplateBitmap != null) {
            Image(
                bitmap = faceplateBitmap,
                contentDescription = "$label faceplate",
                contentScale = ContentScale.FillBounds,
                modifier = Modifier.fillMaxSize()
            )
        }
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width * 0.5f
            val pivotY = size.height * 0.94f
            val r = minOf(size.width * 0.44f, size.height * 0.78f)
            drawArc(
                color = primary.copy(alpha = 0.6f),
                startAngle = 205f,
                sweepAngle = 95f,
                useCenter = false,
                topLeft = Offset(cx - r, pivotY - r),
                size = Size(r * 2f, r * 2f),
                style = Stroke(2.dp.toPx())
            )
            drawArc(
                color = Color(0xFFFF4D4D),
                startAngle = 300f,
                sweepAngle = 35f,
                useCenter = false,
                topLeft = Offset(cx - r, pivotY - r),
                size = Size(r * 2f, r * 2f),
                style = Stroke(2.4.dp.toPx())
            )
            val needleDeg = 205.0 + 130.0 * level.coerceIn(0f, 1f)
            val rad = needleDeg * (PI / 180.0)
            drawLine(
                color = secondary,
                start = Offset(cx, pivotY),
                end = Offset(cx + (cos(rad) * r * 0.92f).toFloat(), pivotY + (sin(rad) * r * 0.92f).toFloat()),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawCircle(secondary, 3.dp.toPx(), Offset(cx, pivotY))
        }
        Text(
            text = label,
            color = textSecondary,
            fontFamily = FontFamily.Monospace,
            fontSize = 7.sp,
            modifier = Modifier.align(Alignment.TopStart).padding(2.dp)
        )
    }
}

@Composable
private fun V4AnalogVuLeaf(
    vuLeft: Float,
    vuRight: Float,
    screenBg: Color,
    primary: Color,
    secondary: Color,
    borderCol: Color,
    textSecondary: Color,
    stacked: Boolean = false,
    faceplateBitmap: ImageBitmap? = null,
    modifier: Modifier = Modifier
) {
    if (stacked) {
        Column(
            modifier = modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            V4AnalogVuMeterCard("VU L", vuLeft, screenBg, primary, secondary, borderCol, textSecondary, faceplateBitmap, Modifier.fillMaxWidth().weight(1f))
            V4AnalogVuMeterCard("VU R", vuRight, screenBg, primary, secondary, borderCol, textSecondary, faceplateBitmap, Modifier.fillMaxWidth().weight(1f))
        }
    } else {
        Row(
            modifier = modifier.fillMaxWidth().height(56.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            V4AnalogVuMeterCard("VU L", vuLeft, screenBg, primary, secondary, borderCol, textSecondary, faceplateBitmap, Modifier.weight(1f).fillMaxHeight())
            V4AnalogVuMeterCard("VU R", vuRight, screenBg, primary, secondary, borderCol, textSecondary, faceplateBitmap, Modifier.weight(1f).fillMaxHeight())
        }
    }
}

// ============================================================================
// 3-PASS MATERIAL SHADER, RECESSED WELL & SCULPTED BEZEL GEOMETRY SURFACE
// ============================================================================
@Composable
private fun V4MaterialSurface(
    lighting: BlueprintV4LightingRig,
    isLight: Boolean,
    surfaceTop: Color,
    surfaceBottom: Color,
    accent: Color,
    secondary: Color,
    border: Color,
    energy: Float,
    animPhase: Float,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val radius = when (lighting.bezelProfile) {
        "ROUNDED_PORCELAIN" -> 18.dp
        "CIRCULAR_PLINTH" -> 22.dp
        "CHAMFERED_BULKHEAD", "TWIN_RACK" -> 8.dp
        else -> 12.dp
    }
    val textureMode = when (lighting.material) {
        "OBSIDIAN_STEEL", "BRUSHED_ALUMINUM" -> "BRUSHED_METAL"
        "ANODIZED_TITANIUM" -> "CARBON_WEAVE"
        "WALNUT_BRASS" -> "WOOD_GRAIN"
        "PORCELAIN_GLOSS", "CYBER_ACRYLIC", "BAKED_ENAMEL" -> "ACRYLIC_GLOSS"
        else -> "NONE"
    }
    val bloomAlpha = if (lighting.audioReactiveGlow) {
        (0.18f + lighting.ambientBloom * 0.35f * energy).coerceIn(0.1f, 0.75f)
    } else {
        (lighting.ambientBloom * 0.3f).coerceIn(0.1f, 0.6f)
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(radius))
            .background(Brush.verticalGradient(listOf(surfaceTop, surfaceBottom)))
            .border(1.2.dp, border.copy(alpha = (0.55f + bloomAlpha * 0.45f).coerceIn(0.4f, 1f)), RoundedCornerShape(radius))
    ) {
        // Pass 1: Procedural Material Surface Grain (matchParentSize prevents fillMaxSize() from expanding unbounded Column children)
        if (textureMode != "NONE") {
            Box(modifier = Modifier.matchParentSize()) {
                DeckSurfaceTextureOverlay(
                    textureOverlay = textureMode,
                    isLight = isLight,
                    primary = accent,
                    secondary = secondary,
                    animPhase = animPhase
                )
            }
        }
        // Pass 2 + Pass 3: Directional Specular, Recessed Inner Well Depth, & Sculpted Bezel Trim
        Canvas(modifier = Modifier.matchParentSize()) {
            val w = size.width
            val h = size.height
            // Pass 2A: Inner Recessed Well Shadow
            if (lighting.recessDepth > 0.05f) {
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color.Black.copy(alpha = lighting.recessDepth * 0.28f), Color.Transparent),
                        startY = 0f,
                        endY = (h * 0.22f).coerceAtLeast(8f)
                    )
                )
            }
            // Pass 2B: Directional Specular Highlight
            if (lighting.specularStrength > 0.05f) {
                val rad = lighting.keyLightDeg * (PI / 180.0)
                val sx = (w * (0.5 + 0.5 * cos(rad))).toFloat()
                val sy = (h * (0.5 + 0.5 * sin(rad))).toFloat()
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = lighting.specularStrength * 0.12f),
                            accent.copy(alpha = bloomAlpha * 0.10f),
                            Color.Transparent
                        ),
                        center = Offset(sx, sy),
                        radius = maxOf(w, h) * 0.75f
                    )
                )
            }
            // Pass 3: Sculpted Bezel Profile Geometry
            when (lighting.bezelProfile) {
                "LCARS_ELBOW" -> {
                    val bw = 3.2.dp.toPx()
                    val r = 10.dp.toPx()
                    val arm = 18.dp.toPx()
                    val tl = Path().apply {
                        moveTo(2f, arm)
                        lineTo(2f, r)
                        quadraticBezierTo(2f, 2f, r, 2f)
                        lineTo(arm, 2f)
                    }
                    val tr = Path().apply {
                        moveTo(w - 2f, arm)
                        lineTo(w - 2f, r)
                        quadraticBezierTo(w - 2f, 2f, w - r, 2f)
                        lineTo(w - arm, 2f)
                    }
                    drawPath(tl, secondary.copy(alpha = 0.85f), style = Stroke(bw))
                    drawPath(tr, secondary.copy(alpha = 0.85f), style = Stroke(bw))
                }
                "CHAMFERED_BULKHEAD" -> {
                    val c = 10.dp.toPx()
                    drawLine(accent.copy(alpha = 0.65f), Offset(0f, c), Offset(c, 0f), 2.dp.toPx())
                    drawLine(accent.copy(alpha = 0.65f), Offset(w - c, 0f), Offset(w, c), 2.dp.toPx())
                    drawLine(accent.copy(alpha = 0.65f), Offset(0f, h - c), Offset(c, h), 2.dp.toPx())
                    drawLine(accent.copy(alpha = 0.65f), Offset(w - c, h), Offset(w, h - c), 2.dp.toPx())
                }
                "RIVETED_INDUSTRIAL" -> {
                    val pad = 7.dp.toPx()
                    val rr = 2.6.dp.toPx()
                    listOf(Offset(pad, pad), Offset(w - pad, pad), Offset(pad, h - pad), Offset(w - pad, h - pad)).forEach { pt ->
                        drawCircle(border.copy(alpha = 0.85f), rr, pt)
                        drawCircle(Color.Black.copy(alpha = 0.5f), rr * 0.45f, pt)
                    }
                }
                "TWIN_RACK" -> {
                    val slotW = 3.dp.toPx()
                    val slotH = 12.dp.toPx()
                    drawRoundRect(border.copy(alpha = 0.6f), Offset(3.dp.toPx(), h * 0.5f - slotH * 0.5f), Size(slotW, slotH), CornerRadius(1.5f, 1.5f))
                    drawRoundRect(border.copy(alpha = 0.6f), Offset(w - 6.dp.toPx(), h * 0.5f - slotH * 0.5f), Size(slotW, slotH), CornerRadius(1.5f, 1.5f))
                }
                "ROUNDED_PORCELAIN" -> {
                    val inset = 3.dp.toPx()
                    drawLine(
                        color = Color.White.copy(alpha = if (isLight) 0.68f else 0.24f),
                        start = Offset(inset + 14.dp.toPx(), inset),
                        end = Offset(w - inset - 14.dp.toPx(), inset),
                        strokeWidth = 2.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = secondary.copy(alpha = 0.42f),
                        start = Offset(inset + 22.dp.toPx(), h - inset),
                        end = Offset(w - inset - 22.dp.toPx(), h - inset),
                        strokeWidth = 1.6.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }
        }
        content()
    }
}

@Composable
private fun V4ActionChip(
    label: String,
    active: Boolean,
    accent: Color,
    isLight: Boolean = false,
    lightSurface: Color = Color(0xFFEEFBE8),
    onClick: () -> Unit
) {
    val bg = when {
        active && isLight -> accent
        active -> accent.copy(alpha = 0.28f)
        isLight -> lightSurface
        else -> Color(0xFF0A1420)
    }
    val fg = when {
        active -> Color.White
        else -> accent
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(bg)
            .border(0.9.dp, if (active) accent else accent.copy(alpha = 0.65f), RoundedCornerShape(4.dp))
            .clickable { onClick() }
            .padding(horizontal = 5.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = fg,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 7.2.sp,
            maxLines = 1
        )
    }
}
