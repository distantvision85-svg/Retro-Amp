package com.retroamp.player.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.retroamp.player.data.BlueprintV4ControlBinding
import com.retroamp.player.data.BlueprintV4LayoutNode
import com.retroamp.player.data.BlueprintV4LightingRig
import com.retroamp.player.data.BlueprintV4Spec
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
 * BLUEPRINT_V4 Recursive Composable Hardware Deck Renderer.
 *
 * Executes any declarative BlueprintV4Spec layout tree natively in Compose with:
 * - 3-pass material & directional lighting surfaces (BlueprintV4LightingRig)
 * - Flagship bespoke chassis delegation when chassisStyle names a custom engine
 * - Composable containers (COLUMN, ROW, SPLIT_STAGE, OVERLAY_HOST)
 * - Promoted reusable hardware modules (BULKHEAD_HEADER, VISUALIZER_WELL,
 *   TELEMETRY_CLUSTER, NOW_PLAYING_CONSOLE, TRANSPORT_DECK, AUDIO_COIL_MATRIX,
 *   QUEUE_DRAWER, ENGINEERING_BEZEL)
 * - Zero-dead-control unified action dispatcher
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
        "HELLO_KITTY_STUDIO" -> {
            HelloKittyStudioDeck(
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

    // Declarative BLUEPRINT_V4 Recursive Engine
    val pal = pack.spec.palette
    val shellTop = pal.shellTop.toComposeColor()
    val shellMid = pal.shellMid.toComposeColor()
    val shellBottom = pal.shellBottom.toComposeColor()
    val borderCol = pal.borderAccent.toComposeColor()
    val primary = pal.primaryAccent.toComposeColor()
    val secondary = pal.secondaryAccent.toComposeColor()
    val screenBg = pal.screenBg.toComposeColor()
    val textPrimary = pal.textPrimary.toComposeColor()
    val textSecondary = pal.textSecondary.toComposeColor()

    var activeDrawer by remember(pack.spec.slug) { mutableStateOf(blueprintV4.defaultDrawer) }
    val safeDuration = durationMs.coerceAtLeast(1L)
    val bassEnergy = ((liveBands.getOrElse(0) { 0.08f } + liveBands.getOrElse(1) { 0.08f }) * 0.5f).coerceIn(0f, 1f)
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

    fun dispatchAction(rawAction: String) {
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

    @Composable
    fun RenderNode(node: BlueprintV4LayoutNode, modifier: Modifier = Modifier) {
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
                        RenderNode(child, childMod)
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
                        RenderNode(child, childMod)
                    }
                }
            }
            "OVERLAY_HOST" -> {
                Box(modifier = modifier) {
                    val drawerNode = if (activeDrawer.isNotBlank()) blueprintV4.drawers[activeDrawer] else null
                    if (drawerNode != null) {
                        RenderNode(drawerNode, Modifier.fillMaxSize())
                    } else if (node.children.isNotEmpty()) {
                        RenderNode(node.children.first(), Modifier.fillMaxSize())
                    }
                }
            }
            "BULKHEAD_HEADER" -> {
                V4MaterialSurface(
                    lighting = blueprintV4.lighting,
                    surfaceTop = shellTop,
                    surfaceBottom = shellMid,
                    accent = primary,
                    border = borderCol,
                    energy = bassEnergy,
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
                                modifier = Modifier.clickable { activeDrawer = "" }
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                V4ActionChip(if (showToolsDock) "DOCK" else "SYS", showToolsDock, primary) { onToggleToolsDock() }
                                if (!readyUpdateTag.isNullOrBlank()) {
                                    V4ActionChip("UPD", true, secondary) { onInstallReadyUpdate() }
                                }
                                if (communityEnabled) {
                                    V4ActionChip("COM", showChat, primary) { onToggleChat() }
                                }
                                V4ActionChip("CFG", false, secondary) { onOpenPrefs() }
                                V4ActionChip("✕", false, Color(0xFFFF6B6B)) { onCloseApp() }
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
            "SPLIT_STAGE", "VISUALIZER_WELL" -> {
                V4MaterialSurface(
                    lighting = blueprintV4.lighting,
                    surfaceTop = screenBg,
                    surfaceBottom = shellBottom,
                    accent = primary,
                    border = borderCol,
                    energy = bassEnergy,
                    modifier = modifier
                ) {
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
                                            color = textSecondary,
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 7.sp,
                                            maxLines = 1
                                        )
                                        Text(
                                            text = telemetryValues[tk] ?: "--",
                                            color = primary,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 11.sp,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .clickable { onOpenFullscreenVis() }
                        ) {
                            val w = size.width
                            val h = size.height
                            val count = 16
                            val barPitch = w / count
                            val barW = (barPitch * 0.62f).coerceAtLeast(3f)
                            for (i in 0 until count) {
                                val lvl = liveBands.getOrElse(i) { 0.1f }.coerceIn(0.08f, 1f)
                                val bh = h * 0.85f * lvl
                                val col = if (i in 4..11) secondary else primary
                                drawRoundRect(
                                    color = col.copy(alpha = 0.88f),
                                    topLeft = Offset(i * barPitch + (barPitch - barW) * 0.5f, h - bh),
                                    size = Size(barW, bh),
                                    cornerRadius = CornerRadius(3f, 3f)
                                )
                            }
                        }
                    }
                }
            }
            "TELEMETRY_CLUSTER" -> {
                Row(
                    modifier = modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    node.telemetryKeys.forEach { tk ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(tk.replace("_", " "), color = textSecondary, fontFamily = FontFamily.Monospace, fontSize = 7.5.sp)
                            Text(telemetryValues[tk] ?: "--", color = primary, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                        }
                    }
                }
            }
            "NOW_PLAYING_CONSOLE" -> {
                V4MaterialSurface(
                    lighting = blueprintV4.lighting,
                    surfaceTop = screenBg,
                    surfaceBottom = shellMid,
                    accent = primary,
                    border = borderCol,
                    energy = bassEnergy,
                    modifier = modifier
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = activeTrack?.title?.uppercase() ?: pack.spec.name.uppercase(),
                            color = primary,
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
                            color = secondary,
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
                                    brush = Brush.horizontalGradient(listOf(primary, secondary)),
                                    topLeft = Offset(0f, topY),
                                    size = Size(thumbX, barH),
                                    cornerRadius = CornerRadius(4f, 4f)
                                )
                                drawRoundRect(secondary, Offset(thumbX - 2.dp.toPx(), topY - 3.dp.toPx()), Size(4.dp.toPx(), barH + 6.dp.toPx()), CornerRadius(2f, 2f))
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(formatV4Time(positionMs), color = textSecondary, fontFamily = FontFamily.Monospace, fontSize = 8.5.sp)
                            Text(
                                text = "PLAYBACK SPEED: ${telemetryValues["WARP_SPEED"] ?: "WARP 1.0"}",
                                color = textSecondary,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 8.5.sp,
                                modifier = Modifier.clickable { dispatchAction("CYCLE_SPEED") }
                            )
                            Text(
                                text = if (activeTrack?.isStream == true) "LIVE" else formatV4Time(safeDuration),
                                color = textSecondary,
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
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(if (node.variant == "PRIMARY_PILLS") 36.dp else 28.dp)
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(if (active || ctrl.accentRole == "HERO") rim.copy(alpha = 0.22f) else shellMid)
                                    .border(1.4.dp, rim, RoundedCornerShape(18.dp))
                                    .clickable { dispatchAction(ctrl.action) }
                                    .padding(horizontal = 4.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = ctrl.label,
                                    color = if (active || ctrl.accentRole == "HERO") textPrimary else secondary,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = if (node.variant == "PRIMARY_PILLS") 11.sp else 8.sp,
                                    maxLines = 1
                                )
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
                    surfaceTop = screenBg,
                    surfaceBottom = shellBottom,
                    accent = primary,
                    border = primary,
                    energy = bassEnergy,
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
                                color = primary,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 9.5.sp
                            )
                            V4ActionChip("CLOSE ✕", true, primary) { activeDrawer = "" }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("OUTPUT: ${(volume * 100).toInt()}%", color = textSecondary, fontFamily = FontFamily.Monospace, fontSize = 8.5.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                V4ActionChip(if (volume <= 0.01f) "UNMUTE" else "MUTE", volume <= 0.01f, secondary) { onToggleMute() }
                                V4ActionChip(if (eqEnabled) "EQ: ON" else "EQ: OFF", eqEnabled, primary) { onToggleEqEnabled() }
                                V4ActionChip(eqPresetName.take(6).uppercase(), false, secondary) { onCycleEqPreset() }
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
                                    Text("%+.0f".format(lvl * 12f), color = primary, fontFamily = FontFamily.Monospace, fontSize = 8.sp)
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
                                    Text(eqBandLabels.getOrElse(i) { "${i + 1}" }, color = textSecondary, fontFamily = FontFamily.Monospace, fontSize = 8.sp)
                                }
                            }
                        }
                    }
                }
            }
            "QUEUE_DRAWER" -> {
                V4MaterialSurface(
                    lighting = blueprintV4.lighting,
                    surfaceTop = screenBg,
                    surfaceBottom = shellBottom,
                    accent = secondary,
                    border = borderCol,
                    energy = bassEnergy,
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
                            Text("${node.title.ifBlank { "QUEUE" }} (${indexedTracks.size})", color = primary, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.ExtraBold, fontSize = 9.5.sp)
                            V4ActionChip("CLOSE ✕", true, primary) { activeDrawer = "" }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            V4ActionChip("+FILES", false, primary) { onAddFiles() }
                            V4ActionChip("SCAN", false, primary) { onOpenDeviceScanner() }
                            V4ActionChip("URL", false, secondary) { onOpenUrlDialog() }
                            V4ActionChip("LISTS", false, secondary) { onOpenPlaylistDialog() }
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
                                        .background(if (isCur) primary.copy(alpha = 0.22f) else shellMid.copy(alpha = 0.65f))
                                        .border(1.dp, if (isCur) primary else borderCol.copy(alpha = 0.35f), RoundedCornerShape(6.dp))
                                        .clickable {
                                            onSelectTrack(idx)
                                            onPlayTrack(idx)
                                        }
                                        .padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text("%02d".format(idx + 1), color = secondary, fontFamily = FontFamily.Monospace, fontSize = 9.sp)
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(track.title, color = textPrimary, fontWeight = FontWeight.Bold, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        if (track.artist.isNotBlank()) {
                                            Text(track.artist, color = textSecondary, fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                    Text(
                                        text = if (track.isFavorite) "★" else "☆",
                                        color = if (track.isFavorite) secondary else textSecondary,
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
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(shellTop, shellMid, shellBottom)))
            .systemBarsPadding()
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        RenderNode(blueprintV4.root, Modifier.fillMaxSize())
    }
}

/**
 * 3-Pass Material & Directional Lighting Surface driven by BlueprintV4LightingRig.
 */
@Composable
private fun V4MaterialSurface(
    lighting: BlueprintV4LightingRig,
    surfaceTop: Color,
    surfaceBottom: Color,
    accent: Color,
    border: Color,
    energy: Float,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val radius = when (lighting.bezelProfile) {
        "ROUNDED_PORCELAIN" -> 18.dp
        "CIRCULAR_PLINTH" -> 22.dp
        "CHAMFERED_BULKHEAD", "TWIN_RACK" -> 8.dp
        else -> 12.dp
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
        // Directional specular rim pass
        if (lighting.specularStrength > 0.05f) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val rad = lighting.keyLightDeg * (PI / 180.0)
                val sx = (size.width * (0.5 + 0.5 * cos(rad))).toFloat()
                val sy = (size.height * (0.5 + 0.5 * sin(rad))).toFloat()
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = lighting.specularStrength * 0.12f),
                            accent.copy(alpha = bloomAlpha * 0.10f),
                            Color.Transparent
                        ),
                        center = Offset(sx, sy),
                        radius = maxOf(size.width, size.height) * 0.75f
                    )
                )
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
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(if (active) accent.copy(alpha = 0.28f) else Color(0xFF0A1420))
            .border(0.9.dp, if (active) accent else accent.copy(alpha = 0.5f), RoundedCornerShape(4.dp))
            .clickable { onClick() }
            .padding(horizontal = 5.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (active) Color.White else accent,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 7.2.sp,
            maxLines = 1
        )
    }
}
