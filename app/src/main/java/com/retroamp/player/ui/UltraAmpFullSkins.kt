package com.retroamp.player.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.retroamp.player.R
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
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
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontFamily
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.retroamp.player.data.Track
import com.retroamp.player.service.AudioVisAnalyzer
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class FullSkinMode(val styleId: Int, val displayName: String, val shortLabel: String) {
    NONE(0, "Classic Ultra-Amp", "CLASSIC"),
    HOLO_CHROME_KITTY(1, "Holo Chrome Kitty", "HOLO KITTY"),
    HARLEQUIN_RIOT(2, "Harlequin Riot", "HARLEQUIN"),
    STRAWBERRY_DINER(3, "Strawberry Soda Hop", "SODA HOP"),
    CLASSIC_BOW_KITTY(4, "Classic Bow-Kitty", "BOW KITTY"),
    GOTHIC_PUNK_KITTY(5, "Gothic Punk-Kitty", "GOTH KITTY"),
    HELLO_KITTY_STUDIO(6, "Hello Kitty Studio", "H.KITTY"),
    KEROPPI_POND(7, "Keroppi Pond", "KEROPPI"),
    WARP_CORE_ENGINEERING(8, "USS Resonance Warp Core", "WARP CORE");

    companion object {
        val allPlayerStyles: List<FullSkinMode> = listOf(
            NONE,
            HOLO_CHROME_KITTY,
            HARLEQUIN_RIOT,
            STRAWBERRY_DINER,
            CLASSIC_BOW_KITTY,
            GOTHIC_PUNK_KITTY,
            HELLO_KITTY_STUDIO,
            KEROPPI_POND,
            WARP_CORE_ENGINEERING
        )

        fun fromStyleId(styleId: Int): FullSkinMode =
            allPlayerStyles.firstOrNull { it.styleId == styleId } ?: NONE
    }
}

private fun formatSkinTime(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return "%02d:%02d".format(mins, secs)
}

@Composable
fun UltraAmpFullSkinPlayer(
    mode: FullSkinMode,
    tracks: List<Track>,
    indexedTracks: List<Pair<Int, Track>>,
    currentIndex: Int,
    selectedIndex: Int,
    activePlaylistName: String,
    isPlaying: Boolean,
    positionMs: Long,
    durationMs: Long,
    shuffleEnabled: Boolean,
    repeatOneEnabled: Boolean,
    volume: Float,
    onVolumeChange: (Float) -> Unit,
    eqEnabled: Boolean,
    eqPresetName: String,
    eqBandLabels: List<String>,
    eqBandLevels: List<Float>,
    showChat: Boolean,
    playlistListState: LazyListState,
    onSelectTrack: (Int) -> Unit,
    onPlayTrack: (Int) -> Unit,
    onPrev: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onSeek: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onToggleRepeat: () -> Unit,
    onToggleEqEnabled: () -> Unit,
    onCycleEqPreset: () -> Unit,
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
    onSelectSpeed: ((Float) -> Unit)? = null,
    onStop: (() -> Unit)? = null
) {
    val activeTrack = tracks.getOrNull(currentIndex)
    val safeDuration = durationMs.coerceAtLeast(1L)
    val progress = if (activeTrack?.isStream == true) 1f else (positionMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)

    // Shared live audio meter state (16 bands + left/right VU + phase)
    val liveBands = remember { mutableStateListOf<Float>().apply { repeat(16) { add(0.08f) } } }
    var vuLeft by remember { mutableFloatStateOf(0.12f) }
    var vuRight by remember { mutableFloatStateOf(0.12f) }
    var animPhase by remember { mutableFloatStateOf(0f) }

    @Suppress("DEPRECATION")
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(lifecycleOwner, isPlaying) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                val frame = AudioVisAnalyzer.latestFrame
                if (isPlaying) {
                    animPhase += 0.16f
                    var lSum = 0f
                    var rSum = 0f
                    for (i in 0 until 16) {
                        val raw = frame.bands.getOrElse(i) { 0.08f }.coerceIn(0.06f, 1f)
                        val smoothed = (liveBands[i] * 0.35f + raw * 0.65f).coerceIn(0.06f, 1f)
                        liveBands[i] = smoothed
                        if (i < 8) lSum += smoothed else rSum += smoothed
                    }
                    val targetL = ((lSum / 8f) * 1.35f).coerceIn(0.08f, 1f)
                    val targetR = ((rSum / 8f) * 1.45f).coerceIn(0.08f, 1f)
                    vuLeft = vuLeft * 0.45f + targetL * 0.55f
                    vuRight = vuRight * 0.45f + targetR * 0.55f
                } else {
                    animPhase += 0.03f
                    for (i in 0 until 16) {
                        liveBands[i] = (liveBands[i] * 0.78f).coerceAtLeast(0.06f)
                    }
                    vuLeft = (vuLeft * 0.80f).coerceAtLeast(0.06f)
                    vuRight = (vuRight * 0.80f).coerceAtLeast(0.06f)
                }
                delay(40L)
            }
        }
    }

    when (mode) {
        FullSkinMode.HOLO_CHROME_KITTY -> HoloChromeKittyPlayer(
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
            eqEnabled = eqEnabled,
            eqBandLabels = eqBandLabels,
            eqBandLevels = eqBandLevels,
            liveBands = liveBands,
            animPhase = animPhase,
            showChat = showChat,
            playlistListState = playlistListState,
            onSelectTrack = onSelectTrack,
            onPlayTrack = onPlayTrack,
            onPrev = onPrev,
            onPlayPause = onPlayPause,
            onNext = onNext,
            onSeek = { frac -> onSeek((frac * safeDuration).toLong()) },
            onToggleShuffle = onToggleShuffle,
            onToggleRepeat = onToggleRepeat,
            onToggleEqEnabled = onToggleEqEnabled,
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
        FullSkinMode.GOTHIC_PUNK_KITTY -> GothicPunkKittyPlayer(
            activeTrack = activeTrack,
            indexedTracks = indexedTracks,
            currentIndex = currentIndex,
            selectedIndex = selectedIndex,
            activePlaylistName = activePlaylistName,
            isPlaying = isPlaying,
            positionMs = positionMs,
            durationMs = durationMs,
            progress = progress,
            shuffleEnabled = shuffleEnabled,
            repeatOneEnabled = repeatOneEnabled,
            eqEnabled = eqEnabled,
            eqPresetName = eqPresetName,
            eqBandLabels = eqBandLabels,
            eqBandLevels = eqBandLevels,
            liveBands = liveBands,
            animPhase = animPhase,
            showChat = showChat,
            playlistListState = playlistListState,
            onSelectTrack = onSelectTrack,
            onPlayTrack = onPlayTrack,
            onPrev = onPrev,
            onPlayPause = onPlayPause,
            onNext = onNext,
            onSeek = { frac -> onSeek((frac * safeDuration).toLong()) },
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
        FullSkinMode.STRAWBERRY_DINER -> StrawberryDinerJukeboxPlayer(
            activeTrack = activeTrack,
            indexedTracks = indexedTracks,
            currentIndex = currentIndex,
            selectedIndex = selectedIndex,
            activePlaylistName = activePlaylistName,
            isPlaying = isPlaying,
            positionMs = positionMs,
            durationMs = durationMs,
            progress = progress,
            shuffleEnabled = shuffleEnabled,
            repeatOneEnabled = repeatOneEnabled,
            eqEnabled = eqEnabled,
            eqBandLabels = eqBandLabels,
            eqBandLevels = eqBandLevels,
            liveBands = liveBands,
            vuLeft = vuLeft,
            vuRight = vuRight,
            animPhase = animPhase,
            showChat = showChat,
            playlistListState = playlistListState,
            onSelectTrack = onSelectTrack,
            onPlayTrack = onPlayTrack,
            onPrev = onPrev,
            onPlayPause = onPlayPause,
            onNext = onNext,
            onSeek = { frac -> onSeek((frac * safeDuration).toLong()) },
            onToggleShuffle = onToggleShuffle,
            onToggleRepeat = onToggleRepeat,
            onToggleEqEnabled = onToggleEqEnabled,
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
        FullSkinMode.HARLEQUIN_RIOT -> HarlequinRiotPlayer(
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
            eqEnabled = eqEnabled,
            eqBandLevels = eqBandLevels,
            liveBands = liveBands,
            animPhase = animPhase,
            showChat = showChat,
            playlistListState = playlistListState,
            onSelectTrack = onSelectTrack,
            onPlayTrack = onPlayTrack,
            onPrev = onPrev,
            onPlayPause = onPlayPause,
            onNext = onNext,
            onSeek = { frac -> onSeek((frac * safeDuration).toLong()) },
            onToggleShuffle = onToggleShuffle,
            onToggleRepeat = onToggleRepeat,
            onToggleEqEnabled = onToggleEqEnabled,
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
        FullSkinMode.CLASSIC_BOW_KITTY -> ClassicBowKittyPlayer(
            activeTrack = activeTrack,
            volume = volume,
            onVolumeChange = onVolumeChange,
            indexedTracks = indexedTracks,
            currentIndex = currentIndex,
            selectedIndex = selectedIndex,
            isPlaying = isPlaying,
            positionMs = positionMs,
            durationMs = durationMs,
            progress = progress,
            shuffleEnabled = shuffleEnabled,
            repeatOneEnabled = repeatOneEnabled,
            eqEnabled = eqEnabled,
            eqBandLevels = eqBandLevels,
            liveBands = liveBands,
            animPhase = animPhase,
            showChat = showChat,
            playlistListState = playlistListState,
            onSelectTrack = onSelectTrack,
            onPlayTrack = onPlayTrack,
            onPrev = onPrev,
            onPlayPause = onPlayPause,
            onNext = onNext,
            onSeek = { frac -> onSeek((frac * safeDuration).toLong()) },
            onToggleShuffle = onToggleShuffle,
            onToggleRepeat = onToggleRepeat,
            onToggleEqEnabled = onToggleEqEnabled,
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
        FullSkinMode.HELLO_KITTY_STUDIO -> HelloKittyStudioDeck(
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
            showChat = showChat,
            playlistListState = playlistListState,
            onSelectTrack = onSelectTrack,
            onPlayTrack = onPlayTrack,
            onPrev = onPrev,
            onPlayPause = onPlayPause,
            onNext = onNext,
            onSeekMs = onSeek,
            onVolumeChange = onVolumeChange,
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
        FullSkinMode.KEROPPI_POND -> KeroppiStudioDeck(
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
            showChat = showChat,
            playlistListState = playlistListState,
            onSelectTrack = onSelectTrack,
            onPlayTrack = onPlayTrack,
            onPrev = onPrev,
            onPlayPause = onPlayPause,
            onNext = onNext,
            onSeekMs = onSeek,
            onVolumeChange = onVolumeChange,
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
        FullSkinMode.WARP_CORE_ENGINEERING -> WarpCoreEngineeringDeck(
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
            showChat = showChat,
            playlistListState = playlistListState,
            onSelectTrack = onSelectTrack,
            onPlayTrack = onPlayTrack,
            onPrev = onPrev,
            onPlayPause = onPlayPause,
            onStop = onStop,
            onNext = onNext,
            onSeekMs = onSeek,
            onVolumeChange = onVolumeChange,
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
        FullSkinMode.NONE -> Unit
    }
}

// ============================================================================
// SKIN 1: HOLOGRAPHIC CHROME KITTY (skinId = 63)
// ============================================================================
@Composable
private fun HoloChromeKittyPlayer(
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
    eqEnabled: Boolean,
    eqBandLabels: List<String>,
    eqBandLevels: List<Float>,
    liveBands: List<Float>,
    animPhase: Float,
    showChat: Boolean,
    playlistListState: LazyListState,
    onSelectTrack: (Int) -> Unit,
    onPlayTrack: (Int) -> Unit,
    onPrev: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onSeek: (Float) -> Unit,
    onToggleShuffle: () -> Unit,
    onToggleRepeat: () -> Unit,
    onToggleEqEnabled: () -> Unit,
    onEqBandChange: (Int, Float) -> Unit,
    onOpenFullscreenVis: () -> Unit,
    onOpenPrefs: () -> Unit,
    onToggleChat: () -> Unit,
    onAddFiles: () -> Unit,
    onOpenDeviceScanner: () -> Unit,
    onOpenUrlDialog: () -> Unit,
    onOpenPlaylistDialog: () -> Unit,
    onCloseApp: () -> Unit
) {
    val holoShellBrush = Brush.linearGradient(
        colors = listOf(
            Color(0xFFCDE6F5),
            Color(0xFFF3DCF0),
            Color(0xFFD0F2EC),
            Color(0xFFE7D9FA),
            Color(0xFFC4DCF2)
        )
    )
    val chromeRimBrush = Brush.linearGradient(
        colors = listOf(Color(0xFFFFFFFF), Color(0xFF9EB4C8), Color(0xFFF7E4F5), Color(0xFF7B90A6))
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF141824))
            .systemBarsPadding()
            .padding(6.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(26.dp))
                .background(holoShellBrush)
                .border(2.5.dp, chromeRimBrush, RoundedCornerShape(26.dp))
                .drawBehind {
                    // Sculpted metallic side bevel grooves
                    val grooveColor = Color(0x557086A0)
                    drawLine(grooveColor, Offset(10f, size.height * 0.25f), Offset(10f, size.height * 0.72f), strokeWidth = 3f)
                    drawLine(grooveColor, Offset(size.width - 10f, size.height * 0.25f), Offset(size.width - 10f, size.height * 0.72f), strokeWidth = 3f)
                }
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // HEADER: Cat Ears + Bow + ULTRA-AMP Chrome Crest
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                HoloPillIconButton("☰", active = false, onClick = onOpenPrefs)
                Box(
                    modifier = Modifier.weight(1f).padding(horizontal = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Canvas(modifier = Modifier.width(120.dp).height(20.dp)) {
                            drawCatEarsAndBow(
                                earFill = Color(0xFFE6EEF8),
                                earInner = Color(0xFFF6C8E8),
                                earStroke = Color(0xFF6B7D96),
                                bowFill = Color(0xFFEBDFF5),
                                bowStroke = Color(0xFF6A7D96)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    Brush.verticalGradient(listOf(Color(0xFFF9FBFF), Color(0xFFC5D2E2)))
                                )
                                .border(1.5.dp, Color(0xFF7B8FA8), RoundedCornerShape(14.dp))
                                .padding(horizontal = 16.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "ULTRA-AMP",
                                color = Color(0xFF425068),
                                fontFamily = FontFamily.SansSerif,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 13.sp,
                                letterSpacing = 1.6.sp
                            )
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    HoloPillIconButton("💬", active = showChat, onClick = onToggleChat)
                    HoloPillIconButton("✕", active = false, onClick = onCloseApp)
                }
            }

            // NOW PLAYING GLOSSY DARK PILL WITH MINI RAINBOW METERS
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF10131E))
                    .border(1.5.dp, chromeRimBrush, RoundedCornerShape(12.dp))
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                MiniRainbowMeter(liveBands.take(5), Modifier.width(26.dp).height(26.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "NOW PLAYING: ${activeTrack?.title?.uppercase() ?: "READY — ADD TRACKS"}",
                        color = Color(0xFFE8F7FF),
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        maxLines = 1,
                        modifier = Modifier.basicMarquee()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        val sub = activeTrack?.let {
                            val art = it.artist.ifBlank { "ULTRA-AMP" }
                            val kbps = if (it.bitrateKbps > 0) "${it.bitrateKbps}kbps" else "HI-FI"
                            "$art • $kbps"
                        } ?: "HOLO CHROME EDITION"
                        Text(
                            text = sub,
                            color = Color(0xFF9DE8FF),
                            fontFamily = FontFamily.Monospace,
                            fontSize = 8.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        val timeLbl = if (activeTrack?.isStream == true) "LIVE" else "${formatSkinTime(positionMs)} / ${formatSkinTime(durationMs)}"
                        Text(
                            text = timeLbl,
                            color = Color(0xFFFFA8E2),
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 8.sp
                        )
                    }
                }
                MiniRainbowMeter(liveBands.drop(10).take(5), Modifier.width(26.dp).height(26.dp))
            }

            // CENTERPIECE: CAT-EAR + BOW + WHISKER DOMED OVAL GLASS VISUALIZER
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(142.dp)
                    .clickable { onOpenFullscreenVis() },
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val ovalW = size.width * 0.78f
                    val ovalH = size.height * 0.76f
                    val left = (size.width - ovalW) / 2f
                    val top = size.height * 0.18f

                    // Chrome cat ears on oval visor
                    val leftEar = Path().apply {
                        moveTo(left + ovalW * 0.08f, top + ovalH * 0.25f)
                        lineTo(left + ovalW * 0.04f, top - 22f)
                        lineTo(left + ovalW * 0.28f, top + 6f)
                        close()
                    }
                    val rightEar = Path().apply {
                        moveTo(left + ovalW * 0.92f, top + ovalH * 0.25f)
                        lineTo(left + ovalW * 0.96f, top - 22f)
                        lineTo(left + ovalW * 0.72f, top + 6f)
                        close()
                    }
                    drawPath(leftEar, Color(0xFFEAF1FA))
                    drawPath(leftEar, Color(0xFF7B8FA8), style = Stroke(3.5f))
                    drawPath(rightEar, Color(0xFFEAF1FA))
                    drawPath(rightEar, Color(0xFF7B8FA8), style = Stroke(3.5f))

                    // Whiskers
                    val wy = top + ovalH * 0.56f
                    for (k in -1..1) {
                        val dy = k * 14f
                        drawLine(Color(0xFF7B8FA8), Offset(left - 24f, wy + dy - 3f), Offset(left + 6f, wy + dy * 0.5f), strokeWidth = 3.5f, cap = StrokeCap.Round)
                        drawLine(Color(0xFF7B8FA8), Offset(left + ovalW - 6f, wy + dy * 0.5f), Offset(left + ovalW + 24f, wy + dy - 3f), strokeWidth = 3.5f, cap = StrokeCap.Round)
                    }

                    // Outer chrome oval rim
                    drawOval(
                        brush = Brush.linearGradient(listOf(Color.White, Color(0xFFB3C7DC), Color(0xFFF6D4EE), Color(0xFF839AB2))),
                        topLeft = Offset(left - 6f, top - 6f),
                        size = Size(ovalW + 12f, ovalH + 12f)
                    )
                    // Deep glossy glass interior
                    drawOval(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0xFF1F2740), Color(0xFF0A0D18)),
                            center = Offset(size.width / 2f, top + ovalH * 0.45f),
                            radius = ovalW * 0.65f
                        ),
                        topLeft = Offset(left, top),
                        size = Size(ovalW, ovalH)
                    )

                    // Live dual holographic sine waveform inside glass
                    val midY = top + ovalH * 0.54f
                    val pts = 48
                    val wave1 = Path()
                    val wave2 = Path()
                    for (i in 0..pts) {
                        val t = i.toFloat() / pts.toFloat()
                        val x = left + 16f + t * (ovalW - 32f)
                        val env = sin(t * PI).toFloat()
                        val bandIdx = (t * 15f).toInt().coerceIn(0, 15)
                        val amp = (liveBands.getOrElse(bandIdx) { 0.1f } * 34f + 6f) * env
                        val y1 = midY + sin(t * 14f + animPhase) * amp
                        val y2 = midY + cos(t * 10f - animPhase * 1.2f) * (amp * 0.72f)
                        if (i == 0) {
                            wave1.moveTo(x, y1)
                            wave2.moveTo(x, y2)
                        } else {
                            wave1.lineTo(x, y1)
                            wave2.lineTo(x, y2)
                        }
                    }
                    drawPath(
                        wave1,
                        brush = Brush.horizontalGradient(listOf(Color(0xFF47F5FF), Color(0xFFFF8AE2), Color(0xFF93FFDD))),
                        style = Stroke(width = 4.5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                    drawPath(
                        wave2,
                        brush = Brush.horizontalGradient(listOf(Color(0xFFB388FF), Color(0xFF6EF7FF), Color(0xFFFF9BD6))),
                        style = Stroke(width = 2.6f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )

                    // Sparkle stars inside visor
                    val starColor = Color(0xCCFFFFFF)
                    val sx1 = left + ovalW * 0.25f
                    val sy1 = top + ovalH * 0.34f
                    val sx2 = left + ovalW * 0.74f
                    val sy2 = top + ovalH * 0.30f
                    drawSparkle(Offset(sx1, sy1), 7f, starColor)
                    drawSparkle(Offset(sx2, sy2), 6f, Color(0xCCFF9EEB))

                    // Glass specular highlight arc
                    drawArc(
                        color = Color(0x38FFFFFF),
                        startAngle = 200f,
                        sweepAngle = 140f,
                        useCenter = false,
                        topLeft = Offset(left + 12f, top + 6f),
                        size = Size(ovalW - 24f, ovalH * 0.45f),
                        style = Stroke(width = 5f, cap = StrokeCap.Round)
                    )

                    // Metallic bow centered on top edge of oval
                    drawMetallicBow(
                        center = Offset(size.width / 2f, top + 2f),
                        scale = 1.15f,
                        fill = Color(0xFFF3E6FA),
                        stroke = Color(0xFF6B7D96)
                    )
                }
            }

            // SEEKBAR
            SkinSeekBar(
                progress = progress,
                trackColor = Color(0xFF9AAEC4),
                fillBrush = Brush.horizontalGradient(listOf(Color(0xFF47E5FF), Color(0xFFFF85DB))),
                thumbColor = Color(0xFFFFFFFF),
                thumbBorder = Color(0xFF7B8FA8),
                onSeek = onSeek
            )

            // 5-BAND VERTICAL HOLO EQ SLIDERS
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(84.dp)
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val count = eqBandLevels.size.coerceAtMost(5)
                for (i in 0 until count) {
                    SkinVerticalSlider(
                        label = eqBandLabels.getOrElse(i) { "${i + 1}" },
                        value = eqBandLevels[i],
                        labelColor = Color(0xFF425068),
                        slotColor = Color(0xFF334056),
                        fillColor = if (eqEnabled) Color(0xFF56E2FF) else Color(0xFF8C9BB0),
                        knobColor = Color(0xFFF9ECFF),
                        knobBorder = Color(0xFF6D83A0),
                        onValueChange = { onEqBandChange(i, it) },
                        modifier = Modifier.weight(1f).fillMaxHeight()
                    )
                }
            }

            // TRANSPORT DECK: CHROME CIRCLES + CENTER PAW-PRINT PLAY ORB
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                HoloCircleButton("⇄", active = shuffleEnabled, onClick = onToggleShuffle)
                HoloCircleButton("⏮", active = false, onClick = onPrev)
                // Giant HD 3D Holographic Chrome Paw-Print Play/Pause Medallion
                Box(
                    modifier = Modifier
                        .size(66.dp)
                        .clip(CircleShape)
                        .clickable { onPlayPause() },
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.player_holo_paw_medallion),
                        contentDescription = if (isPlaying) "Pause" else "Play",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    if (isPlaying) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(Color(0x88141A2E)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("⏸", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
                        }
                    }
                }
                HoloCircleButton("⏭", active = false, onClick = onNext)
                HoloCircleButton("↻", active = repeatOneEnabled, onClick = onToggleRepeat)
            }

            // FROSTED GLASS PLAYLIST DECK
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xCC1B2030))
                    .border(1.5.dp, chromeRimBrush, RoundedCornerShape(16.dp))
                    .padding(8.dp)
            ) {
                SkinPlaylistRows(
                    indexedTracks = indexedTracks,
                    currentIndex = currentIndex,
                    selectedIndex = selectedIndex,
                    listState = playlistListState,
                    activeBg = Color(0x5575D6FF),
                    activeText = Color(0xFFFFFFFF),
                    normalText = Color(0xFFD5E3F5),
                    badgeBg = Color(0xFF7B61FF),
                    badgeText = Color(0xFFFFFFFF),
                    onSelectTrack = onSelectTrack,
                    onPlayTrack = onPlayTrack,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    SkinMiniActionChip("+ ADD", Color(0xFF2B354B), Color(0xFFEAF6FF), onAddFiles, Modifier.weight(1f))
                    SkinMiniActionChip("SCAN", Color(0xFF2B354B), Color(0xFFEAF6FF), onOpenDeviceScanner, Modifier.weight(1f))
                    SkinMiniActionChip("+ URL", Color(0xFF2B354B), Color(0xFFEAF6FF), onOpenUrlDialog, Modifier.weight(1f))
                    SkinMiniActionChip("LIST", Color(0xFF2B354B), Color(0xFFEAF6FF), onOpenPlaylistDialog, Modifier.weight(1f))
                    SkinMiniActionChip(if (eqEnabled) "EQ:ON" else "EQ:OFF", if (eqEnabled) Color(0xFF5D4BB8) else Color(0xFF2B354B), Color.White, onToggleEqEnabled, Modifier.weight(1f))
                }
            }
        }
    }
}

// ============================================================================
// SKIN 2: GOTHIC PUNK-KITTY (skinId = 58)
// ============================================================================
@Composable
private fun GothicPunkKittyPlayer(
    activeTrack: Track?,
    indexedTracks: List<Pair<Int, Track>>,
    currentIndex: Int,
    selectedIndex: Int,
    activePlaylistName: String,
    isPlaying: Boolean,
    positionMs: Long,
    durationMs: Long,
    progress: Float,
    shuffleEnabled: Boolean,
    repeatOneEnabled: Boolean,
    eqEnabled: Boolean,
    eqPresetName: String,
    eqBandLabels: List<String>,
    eqBandLevels: List<Float>,
    liveBands: List<Float>,
    animPhase: Float,
    showChat: Boolean,
    playlistListState: LazyListState,
    onSelectTrack: (Int) -> Unit,
    onPlayTrack: (Int) -> Unit,
    onPrev: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onSeek: (Float) -> Unit,
    onToggleShuffle: () -> Unit,
    onToggleRepeat: () -> Unit,
    onToggleEqEnabled: () -> Unit,
    onCycleEqPreset: () -> Unit,
    onEqBandChange: (Int, Float) -> Unit,
    onOpenFullscreenVis: () -> Unit,
    onOpenPrefs: () -> Unit,
    onToggleChat: () -> Unit,
    onAddFiles: () -> Unit,
    onOpenDeviceScanner: () -> Unit,
    onOpenUrlDialog: () -> Unit,
    onOpenPlaylistDialog: () -> Unit,
    onCloseApp: () -> Unit
) {
    val gothBg = Brush.verticalGradient(listOf(Color(0xFF140B1F), Color(0xFF0E0816), Color(0xFF1A0D29)))
    val panelBg = Color(0xFF1D142B)
    val neonPink = Color(0xFFFF40A8)
    val neonViolet = Color(0xFFA855F7)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(gothBg)
            .systemBarsPadding()
            .padding(8.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // HEADER: Pierced Cat Ears + Hot-Pink Bow + ULTRA-AMP + Side VU Bars
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(panelBg)
                    .border(1.5.dp, Color(0xFF472B66), RoundedCornerShape(14.dp))
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                GothMiniVuBar(liveBands.take(4).average().toFloat(), neonViolet, neonPink)
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.player_goth_crest),
                        contentDescription = "Gothic Punk-Kitty Crest",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.width(116.dp).height(44.dp)
                    )
                    Text(
                        text = "ULTRA-AMP",
                        color = Color(0xFFFF88CA),
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 14.sp,
                        letterSpacing = 2.sp
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    GothMiniVuBar(liveBands.drop(12).take(4).average().toFloat(), neonPink, neonViolet)
                    SkinMiniActionChip("⚙", Color(0xFF2D1D42), Color(0xFFFF9BD6), onOpenPrefs, Modifier.width(30.dp))
                    SkinMiniActionChip("✕", Color(0xFF2D1D42), Color(0xFFD1B3FF), onCloseApp, Modifier.width(28.dp))
                }
            }

            // MAIN RIVETED TACTICAL HUD VISOR + WAVEFORM + CAT-HEAD SEEKBAR
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF120C1E))
                    .border(2.dp, Brush.linearGradient(listOf(neonViolet, neonPink, neonViolet)), RoundedCornerShape(14.dp))
                    .clickable { onOpenFullscreenVis() }
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "🐱 NOW PLAYING",
                    color = Color(0xFFFF79C6),
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.sp,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center
                )
                Text(
                    text = activeTrack?.title?.uppercase() ?: "GOTHIC PUNK-KITTY READY",
                    color = Color(0xFFFFFFFF),
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 13.sp,
                    maxLines = 1,
                    modifier = Modifier.fillMaxWidth().basicMarquee(),
                    textAlign = TextAlign.Center
                )
                Text(
                    text = activeTrack?.artist?.ifBlank { "ULTRA-AMP // NEKO-DRIVE ON" } ?: "TAP + ADD OR SCAN TO LOAD MUSIC",
                    color = Color(0xFFC5A8E8),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 9.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center
                )

                // Live Lavender-to-Magenta 3D Waveform Canvas
                Canvas(modifier = Modifier.fillMaxWidth().height(74.dp)) {
                    val midY = size.height / 2f
                    // Subtle cyber grid
                    for (g in 1..3) {
                        val gy = size.height * g / 4f
                        drawLine(Color(0x22A855F7), Offset(0f, gy), Offset(size.width, gy), strokeWidth = 1f)
                    }
                    val pts = 56
                    val p1 = Path()
                    val p2 = Path()
                    for (i in 0..pts) {
                        val t = i.toFloat() / pts.toFloat()
                        val x = t * size.width
                        val env = sin(t * PI).toFloat()
                        val b = liveBands.getOrElse((t * 15f).toInt().coerceIn(0, 15)) { 0.1f }
                        val amp = (b * (size.height * 0.42f) + 5f) * env
                        val y1 = midY + sin(t * 16f + animPhase * 1.15f) * amp
                        val y2 = midY - sin(t * 12f - animPhase * 0.9f) * (amp * 0.7f)
                        if (i == 0) {
                            p1.moveTo(x, y1)
                            p2.moveTo(x, y2)
                        } else {
                            p1.lineTo(x, y1)
                            p2.lineTo(x, y2)
                        }
                    }
                    drawPath(p1, Brush.horizontalGradient(listOf(neonViolet, neonPink, Color(0xFFFF88D1))), style = Stroke(4.5f, cap = StrokeCap.Round))
                    drawPath(p2, Brush.horizontalGradient(listOf(Color(0xFF7C3AED), Color(0xFFE879F9), neonPink)), style = Stroke(2.5f, cap = StrokeCap.Round))
                    drawSparkle(Offset(size.width * 0.22f, size.height * 0.24f), 6f, Color(0xCCFF8CE0))
                    drawSparkle(Offset(size.width * 0.78f, size.height * 0.26f), 6f, Color(0xCCB784FF))
                }

                // Time + Glowing Magenta Seekbar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = if (activeTrack?.isStream == true) "LIVE" else formatSkinTime(positionMs),
                        color = Color(0xFFDCC8F5),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 9.sp
                    )
                    Box(modifier = Modifier.weight(1f)) {
                        SkinSeekBar(
                            progress = progress,
                            trackColor = Color(0xFF33214A),
                            fillBrush = Brush.horizontalGradient(listOf(neonPink, neonViolet)),
                            thumbColor = neonPink,
                            thumbBorder = Color.White,
                            onSeek = onSeek
                        )
                    }
                    Text(
                        text = if (activeTrack?.isStream == true) "STREAM" else formatSkinTime(durationMs),
                        color = Color(0xFFDCC8F5),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 9.sp
                    )
                }
            }

            // TRANSPORT DECK: CAT-EARED GLOWING PINK-VIOLET PLAY ORB + TACTILE BUTTONS
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(panelBg)
                    .border(1.5.dp, Color(0xFF5A3380), RoundedCornerShape(14.dp))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                GothTransportButton("⇄", active = shuffleEnabled, onClick = onToggleShuffle)
                GothTransportButton("⏮", active = false, onClick = onPrev)
                // Glowing Cat-Eared Play Orb
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clickable { onPlayPause() },
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val r = size.minDimension * 0.40f
                        val c = Offset(size.width / 2f, size.height * 0.54f)
                        // Cat ears on orb
                        val lEar = Path().apply {
                            moveTo(c.x - r * 0.80f, c.y - r * 0.40f)
                            lineTo(c.x - r * 0.85f, c.y - r * 1.20f)
                            lineTo(c.x - r * 0.22f, c.y - r * 0.86f)
                            close()
                        }
                        val rEar = Path().apply {
                            moveTo(c.x + r * 0.80f, c.y - r * 0.40f)
                            lineTo(c.x + r * 0.85f, c.y - r * 1.20f)
                            lineTo(c.x + r * 0.22f, c.y - r * 0.86f)
                            close()
                        }
                        drawPath(lEar, Color(0xFF2B1840))
                        drawPath(lEar, neonPink, style = Stroke(3f))
                        drawPath(rEar, Color(0xFF2B1840))
                        drawPath(rEar, neonPink, style = Stroke(3f))
                        // Glowing orb body
                        drawCircle(
                            brush = Brush.radialGradient(listOf(Color(0xFF6B21A8), Color(0xFF231138))),
                            radius = r,
                            center = c
                        )
                        drawCircle(
                            brush = Brush.linearGradient(listOf(neonPink, neonViolet)),
                            radius = r,
                            center = c,
                            style = Stroke(4f)
                        )
                        // Tiny pink bow on top-right ear
                        drawMetallicBow(Offset(c.x + r * 0.55f, c.y - r * 0.82f), 0.55f, neonPink, Color.White)
                    }
                    Text(
                        text = if (isPlaying) "❚❚" else "▶",
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
                GothTransportButton("⏭", active = false, onClick = onNext)
                GothTransportButton("↻", active = repeatOneEnabled, onClick = onToggleRepeat)
            }

            // 5-BAND GOTH-PUNK EQ RACK
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(panelBg)
                    .border(1.5.dp, Color(0xFF472B66), RoundedCornerShape(14.dp))
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().height(72.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    val count = eqBandLevels.size.coerceAtMost(5)
                    for (i in 0 until count) {
                        SkinVerticalSlider(
                            label = eqBandLabels.getOrElse(i) { "${i + 1}" },
                            value = eqBandLevels[i],
                            labelColor = Color(0xFFD5B8F5),
                            slotColor = Color(0xFF0E0818),
                            fillColor = if (eqEnabled) neonPink else Color(0xFF57446E),
                            knobColor = Color(0xFFE9D5FF),
                            knobBorder = neonViolet,
                            onValueChange = { onEqBandChange(i, it) },
                            modifier = Modifier.weight(1f).fillMaxHeight()
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "● EQ PRESET: $eqPresetName",
                        color = Color(0xFFFF88CA),
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.sp,
                        modifier = Modifier.clickable { onCycleEqPreset() }
                    )
                    Text(
                        text = if (eqEnabled) "EQ: ON" else "EQ: OFF",
                        color = if (eqEnabled) Color(0xFFC084FC) else Color(0xFF7B6B8E),
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.sp,
                        modifier = Modifier.clickable { onToggleEqEnabled() }
                    )
                }
            }

            // UP NEXT QUEUE + BOTTOM ACTION STRIP
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(panelBg)
                    .border(1.5.dp, Color(0xFF472B66), RoundedCornerShape(14.dp))
                    .padding(8.dp)
            ) {
                Text(
                    text = "🎀 UP NEXT // $activePlaylistName (${indexedTracks.size})",
                    color = Color(0xFFFF88CA),
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.sp
                )
                Spacer(Modifier.height(4.dp))
                SkinPlaylistRows(
                    indexedTracks = indexedTracks,
                    currentIndex = currentIndex,
                    selectedIndex = selectedIndex,
                    listState = playlistListState,
                    activeBg = Color(0x55A855F7),
                    activeText = Color(0xFFFFFFFF),
                    normalText = Color(0xFFDCC8F5),
                    badgeBg = neonPink,
                    badgeText = Color.White,
                    onSelectTrack = onSelectTrack,
                    onPlayTrack = onPlayTrack,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    SkinMiniActionChip("+ ADD", Color(0xFF2D1D42), Color(0xFFFFB2DC), onAddFiles, Modifier.weight(1f))
                    SkinMiniActionChip("SCAN", Color(0xFF2D1D42), Color(0xFFFFB2DC), onOpenDeviceScanner, Modifier.weight(1f))
                    SkinMiniActionChip("+ URL", Color(0xFF2D1D42), Color(0xFFFFB2DC), onOpenUrlDialog, Modifier.weight(1f))
                    SkinMiniActionChip("LIST", Color(0xFF2D1D42), Color(0xFFFFB2DC), onOpenPlaylistDialog, Modifier.weight(1f))
                    SkinMiniActionChip("CHAT", if (showChat) Color(0xFF831843) else Color(0xFF2D1D42), Color.White, onToggleChat, Modifier.weight(1f))
                }
            }
        }
    }
}

// ============================================================================
// SKIN 3: RETRO STRAWBERRY DINER JUKEBOX (skinId = 62)
// ============================================================================
@Composable
private fun StrawberryDinerJukeboxPlayer(
    activeTrack: Track?,
    indexedTracks: List<Pair<Int, Track>>,
    currentIndex: Int,
    selectedIndex: Int,
    activePlaylistName: String,
    isPlaying: Boolean,
    positionMs: Long,
    durationMs: Long,
    progress: Float,
    shuffleEnabled: Boolean,
    repeatOneEnabled: Boolean,
    eqEnabled: Boolean,
    eqBandLabels: List<String>,
    eqBandLevels: List<Float>,
    liveBands: List<Float>,
    vuLeft: Float,
    vuRight: Float,
    animPhase: Float,
    showChat: Boolean,
    playlistListState: LazyListState,
    onSelectTrack: (Int) -> Unit,
    onPlayTrack: (Int) -> Unit,
    onPrev: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onSeek: (Float) -> Unit,
    onToggleShuffle: () -> Unit,
    onToggleRepeat: () -> Unit,
    onToggleEqEnabled: () -> Unit,
    onEqBandChange: (Int, Float) -> Unit,
    onOpenFullscreenVis: () -> Unit,
    onOpenPrefs: () -> Unit,
    onToggleChat: () -> Unit,
    onAddFiles: () -> Unit,
    onOpenDeviceScanner: () -> Unit,
    onOpenUrlDialog: () -> Unit,
    onOpenPlaylistDialog: () -> Unit,
    onCloseApp: () -> Unit
) {
    val cherryRed = Color(0xFFC62235)
    val deepCherry = Color(0xFF8E1423)
    val creamIvory = Color(0xFFF9F1E2)
    val chromeSilver = Color(0xFFD8DFE6)
    val chromeBorder = Color(0xFF8B96A4)
    val ginghamPink = Color(0xFFF6C2CE)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(cherryRed, deepCherry)))
            .systemBarsPadding()
            .padding(6.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(22.dp))
                .background(Brush.verticalGradient(listOf(Color(0xFFD62C3F), Color(0xFFB31B2D))))
                .border(2.5.dp, chromeSilver, RoundedCornerShape(22.dp))
                .drawBehind {
                    // Classic 1950s jukebox vertical chrome side ribs
                    drawLine(Color(0x88FFFFFF), Offset(10f, 16f), Offset(10f, size.height - 16f), strokeWidth = 4f)
                    drawLine(Color(0x88FFFFFF), Offset(size.width - 10f, 16f), Offset(size.width - 10f, size.height - 16f), strokeWidth = 4f)
                }
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            // HEADER: WINGED CHROME 50s EMBLEM + RED BOW + QUICK ACTIONS
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                SkinMiniActionChip("⚙", creamIvory, deepCherry, onOpenPrefs, Modifier.width(34.dp))
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.player_soda_milkshake),
                        contentDescription = "Strawberry Milkshake",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(34.dp)
                    )
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0xFF5D131D))
                                .border(2.dp, chromeSilver, RoundedCornerShape(14.dp))
                                .padding(horizontal = 14.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = "ULTRA-AMP",
                                color = Color(0xFFFFF3E0),
                                fontFamily = FontFamily.SansSerif,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 13.sp,
                                letterSpacing = 1.8.sp
                            )
                        }
                        Canvas(modifier = Modifier.width(44.dp).height(14.dp)) {
                            drawMetallicBow(Offset(size.width / 2f, size.height / 2f), 0.72f, Color(0xFFE53935), Color(0xFFFFCDD2))
                        }
                    }
                    Image(
                        painter = painterResource(id = R.drawable.player_soda_milkshake),
                        contentDescription = "Strawberry Milkshake",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(34.dp)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    SkinMiniActionChip("💬", if (showChat) Color(0xFFFFD1DC) else creamIvory, deepCherry, onToggleChat, Modifier.width(34.dp))
                    SkinMiniActionChip("✕", creamIvory, deepCherry, onCloseApp, Modifier.width(30.dp))
                }
            }

            // CREAM & CHROME NOW PLAYING MARQUEE + STRAWBERRY SEEKBAR
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(creamIvory)
                    .border(2.dp, chromeBorder, RoundedCornerShape(12.dp))
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = "NOW PLAYING: ${activeTrack?.title?.uppercase() ?: "STRAWBERRY SODA HOP"}",
                    color = Color(0xFF5A1620),
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 10.sp,
                    maxLines = 1,
                    modifier = Modifier.fillMaxWidth().basicMarquee(),
                    textAlign = TextAlign.Center
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = activeTrack?.artist?.ifBlank { "SODA HOP JUKEBOX" } ?: "TAP + ADD OR SCAN",
                        color = Color(0xFF8C3642),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 8.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = if (activeTrack?.isStream == true) "LIVE" else "${formatSkinTime(positionMs)} / ${formatSkinTime(durationMs)}",
                        color = deepCherry,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 8.sp
                    )
                }
                SkinSeekBar(
                    progress = progress,
                    trackColor = Color(0xFFE8C8CF),
                    fillBrush = Brush.horizontalGradient(listOf(Color(0xFFFF6B8B), cherryRed)),
                    thumbColor = Color(0xFFE53935),
                    thumbBorder = Color.White,
                    onSeek = onSeek
                )
            }

            // TWIN LIVE ANALOG HEART VU METERS (L & R) ON PINK GINGHAM PANEL
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(creamIvory)
                    .border(2.dp, chromeBorder, RoundedCornerShape(12.dp))
                    .drawBehind { drawGinghamBackground(ginghamPink, Color(0xFFFDF6EC), 16f) }
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AnalogHeartVuMeter(label = "L", level = vuLeft, modifier = Modifier.weight(1f).height(54.dp))
                AnalogHeartVuMeter(label = "R", level = vuRight, modifier = Modifier.weight(1f).height(54.dp))
            }

            // CURVED CHROME GLASS BUBBLE VISUALIZER
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(82.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(Brush.verticalGradient(listOf(Color(0xFF3E0B14), Color(0xFF1D0408))))
                    .border(3.dp, chromeSilver, RoundedCornerShape(22.dp))
                    .clickable { onOpenFullscreenVis() }
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val bars = 16
                    val gap = 6f
                    val barW = ((size.width - gap * (bars - 1)) / bars).coerceAtLeast(4f)
                    for (i in 0 until bars) {
                        val lvl = liveBands.getOrElse(i) { 0.1f }.coerceIn(0.10f, 1f)
                        val barH = size.height * lvl
                        val x = i * (barW + gap)
                        val y = size.height - barH
                        drawRoundRect(
                            brush = Brush.verticalGradient(listOf(Color(0xFFFFC1D3), Color(0xFFFF5C7A), Color(0xFFD81B3A))),
                            topLeft = Offset(x, y),
                            size = Size(barW, barH),
                            cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                        )
                    }
                    // Glossy bubble highlight
                    drawRoundRect(
                        color = Color(0x28FFFFFF),
                        topLeft = Offset(8f, 2f),
                        size = Size(size.width - 16f, size.height * 0.28f),
                        cornerRadius = CornerRadius(14f, 14f)
                    )
                    drawSparkle(Offset(size.width * 0.18f, size.height * 0.22f + sin(animPhase) * 3f), 5f, Color(0xCCFFD5E2))
                    drawSparkle(Offset(size.width * 0.82f, size.height * 0.24f + cos(animPhase) * 3f), 5f, Color(0xCCFFD5E2))
                }
            }

            // DINER TRANSPORT DECK: CREAM PUSH-BUTTONS + GLOSSY RED PLAY JEWEL
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                DinerPushButton("PREV", active = false, onClick = onPrev)
                DinerPushButton("SHUF", active = shuffleEnabled, onClick = onToggleShuffle)
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(Brush.radialGradient(listOf(Color(0xFFFF6B7D), cherryRed, deepCherry)))
                        .border(3.dp, chromeSilver, CircleShape)
                        .clickable { onPlayPause() },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (isPlaying) "❚❚" else "▶",
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
                DinerPushButton("NEXT", active = false, onClick = onNext)
                DinerPushButton("RPT", active = repeatOneEnabled, onClick = onToggleRepeat)
            }

            // GINGHAM 5-BAND EQ SLIDERS
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(68.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(creamIvory)
                    .border(2.dp, chromeBorder, RoundedCornerShape(12.dp))
                    .drawBehind { drawGinghamBackground(Color(0xFFFCE4EC), creamIvory, 14f) }
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                val count = eqBandLevels.size.coerceAtMost(5)
                for (i in 0 until count) {
                    SkinVerticalSlider(
                        label = eqBandLabels.getOrElse(i) { "${i + 1}" },
                        value = eqBandLevels[i],
                        labelColor = Color(0xFF5A1620),
                        slotColor = Color(0xFF42161E),
                        fillColor = if (eqEnabled) cherryRed else Color(0xFFA67B84),
                        knobColor = Color(0xFFE53935),
                        knobBorder = Color.White,
                        onValueChange = { onEqBandChange(i, it) },
                        modifier = Modifier.weight(1f).fillMaxHeight()
                    )
                }
            }

            // SODA HOP QUEUE + VINTAGE DINER BAR
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(creamIvory)
                    .border(2.dp, chromeBorder, RoundedCornerShape(12.dp))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFFF4B6C2))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "🍓 SODA HOP QUEUE • $activePlaylistName (${indexedTracks.size})",
                        color = Color(0xFF5A1620),
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 9.sp
                    )
                }
                SkinPlaylistRows(
                    indexedTracks = indexedTracks,
                    currentIndex = currentIndex,
                    selectedIndex = selectedIndex,
                    listState = playlistListState,
                    activeBg = Color(0xFFFFD6DF),
                    activeText = Color(0xFF8E1423),
                    normalText = Color(0xFF4A2028),
                    badgeBg = cherryRed,
                    badgeText = Color.White,
                    onSelectTrack = onSelectTrack,
                    onPlayTrack = onPlayTrack,
                    modifier = Modifier.weight(1f).padding(horizontal = 6.dp, vertical = 3.dp)
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFFEAD7C9))
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    SkinMiniActionChip("+ ADD", creamIvory, deepCherry, onAddFiles, Modifier.weight(1f))
                    SkinMiniActionChip("SCAN", creamIvory, deepCherry, onOpenDeviceScanner, Modifier.weight(1f))
                    SkinMiniActionChip("+ URL", creamIvory, deepCherry, onOpenUrlDialog, Modifier.weight(1f))
                    SkinMiniActionChip("LIST", creamIvory, deepCherry, onOpenPlaylistDialog, Modifier.weight(1f))
                    SkinMiniActionChip(if (eqEnabled) "EQ:ON" else "EQ:OFF", if (eqEnabled) cherryRed else creamIvory, if (eqEnabled) Color.White else deepCherry, onToggleEqEnabled, Modifier.weight(1f))
                }
            }
        }
    }
}

// ============================================================================
// SHARED SCULPTED SKIN COMPONENTS & VECTOR HELPERS
// ============================================================================
@Composable
private fun HoloPillIconButton(label: String, active: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(CircleShape)
            .background(
                if (active) Brush.linearGradient(listOf(Color(0xFF66E4FF), Color(0xFFFF96E2)))
                else Brush.verticalGradient(listOf(Color(0xFFFFFFFF), Color(0xFFC2D0E0)))
            )
            .border(1.5.dp, Color(0xFF7D91AA), CircleShape)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = Color(0xFF334155),
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun HoloCircleButton(label: String, active: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(
                if (active) Brush.linearGradient(listOf(Color(0xFF7BE8FF), Color(0xFFFFA5E8)))
                else Brush.verticalGradient(listOf(Color(0xFFFFFFFF), Color(0xFFC4D3E4)))
            )
            .border(1.5.dp, Color(0xFF7C90AA), CircleShape)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(text = label, color = Color(0xFF334155), fontSize = 15.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun GothTransportButton(label: String, active: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(42.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (active) Color(0xFF6D28D9) else Color(0xFF281A3B))
            .border(1.5.dp, if (active) Color(0xFFFF52AF) else Color(0xFF6B4696), RoundedCornerShape(10.dp))
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(text = label, color = if (active) Color.White else Color(0xFFFF9BD6), fontSize = 15.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun DinerPushButton(label: String, active: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .height(34.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (active) Color(0xFFFFD1DC) else Color(0xFFF9F1E2))
            .border(1.5.dp, Color(0xFF9A8B84), RoundedCornerShape(8.dp))
            .clickable { onClick() }
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = Color(0xFF5A1620),
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 9.sp
        )
    }
}

@Composable
private fun SkinMiniActionChip(
    label: String,
    bg: Color,
    fg: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .height(26.dp)
            .clip(RoundedCornerShape(7.dp))
            .background(bg)
            .border(1.dp, fg.copy(alpha = 0.35f), RoundedCornerShape(7.dp))
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = fg,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 8.sp,
            maxLines = 1
        )
    }
}

@Composable
private fun MiniRainbowMeter(bands: List<Float>, modifier: Modifier = Modifier) {
    val colors = listOf(Color(0xFF47F5FF), Color(0xFF7B9CFF), Color(0xFFC084FC), Color(0xFFFF79C6), Color(0xFFFFD166))
    Canvas(modifier = modifier) {
        val count = 5
        val gap = 2f
        val barW = ((size.width - gap * (count - 1)) / count).coerceAtLeast(2f)
        for (i in 0 until count) {
            val lvl = bands.getOrElse(i) { 0.15f }.coerceIn(0.12f, 1f)
            val h = size.height * lvl
            drawRoundRect(
                color = colors[i % colors.size],
                topLeft = Offset(i * (barW + gap), size.height - h),
                size = Size(barW, h),
                cornerRadius = CornerRadius(2f, 2f)
            )
        }
    }
}

@Composable
private fun GothMiniVuBar(level: Float, c1: Color, c2: Color) {
    Canvas(modifier = Modifier.width(12.dp).height(34.dp)) {
        val segs = 6
        val segH = (size.height - (segs - 1) * 2f) / segs
        val lit = (level * segs).toInt().coerceIn(1, segs)
        for (i in 0 until segs) {
            val fromBottom = segs - 1 - i
            val col = if (fromBottom < lit) (if (fromBottom >= 4) c2 else c1) else Color(0xFF2D1E42)
            drawRoundRect(col, Offset(0f, i * (segH + 2f)), Size(size.width, segH), CornerRadius(2f, 2f))
        }
    }
}

@Composable
private fun AnalogHeartVuMeter(label: String, level: Float, modifier: Modifier = Modifier) {
    Canvas(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xFFFDF6E8))
            .border(2.dp, Color(0xFF99A5B4), RoundedCornerShape(8.dp))
    ) {
        val pivot = Offset(size.width / 2f, size.height * 0.90f)
        val radius = size.height * 0.72f
        // Arc scale
        drawArc(
            color = Color(0xFFCC8B96),
            startAngle = 210f,
            sweepAngle = 120f,
            useCenter = false,
            topLeft = Offset(pivot.x - radius, pivot.y - radius),
            size = Size(radius * 2f, radius * 2f),
            style = Stroke(width = 3f)
        )
        // Red peak zone on right
        drawArc(
            color = Color(0xFFD32F3F),
            startAngle = 300f,
            sweepAngle = 30f,
            useCenter = false,
            topLeft = Offset(pivot.x - radius, pivot.y - radius),
            size = Size(radius * 2f, radius * 2f),
            style = Stroke(width = 4.5f)
        )
        // Live swinging needle
        val angleDeg = 215f + level.coerceIn(0f, 1f) * 110f
        val rad = angleDeg * (PI / 180.0)
        val tip = Offset(
            pivot.x + (cos(rad) * radius * 0.96f).toFloat(),
            pivot.y + (sin(rad) * radius * 0.96f).toFloat()
        )
        drawLine(Color(0xFFC62235), pivot, tip, strokeWidth = 3.5f, cap = StrokeCap.Round)
        // Cute red heart pivot dot
        drawCircle(Color(0xFFE53935), 7f, pivot)
        drawCircle(Color(0xFFFFB2C2), 3f, Offset(pivot.x - 2f, pivot.y - 2f))
        // Subtle L/R indicator dots
        val dotX = if (label == "L") 14f else size.width - 14f
        drawCircle(Color(0xFFC62235), 4f, Offset(dotX, size.height - 10f))
    }
}

@Composable
private fun SkinSeekBar(
    progress: Float,
    trackColor: Color,
    fillBrush: Brush,
    thumbColor: Color,
    thumbBorder: Color,
    onSeek: (Float) -> Unit
) {
    val latestOnSeek by rememberUpdatedState(onSeek)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(20.dp)
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    if (size.width > 0) latestOnSeek((offset.x / size.width).coerceIn(0f, 1f))
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    if (size.width > 0) latestOnSeek((change.position.x / size.width).coerceIn(0f, 1f))
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cy = size.height / 2f
            val h = 7f
            drawRoundRect(trackColor, Offset(0f, cy - h / 2f), Size(size.width, h), CornerRadius(h / 2f, h / 2f))
            val fillW = (size.width * progress.coerceIn(0f, 1f)).coerceAtLeast(h)
            drawRoundRect(fillBrush, Offset(0f, cy - h / 2f), Size(fillW, h), CornerRadius(h / 2f, h / 2f))
            val tx = (size.width * progress.coerceIn(0f, 1f)).coerceIn(8f, (size.width - 8f).coerceAtLeast(8f))
            drawCircle(thumbBorder, 9f, Offset(tx, cy))
            drawCircle(thumbColor, 6.5f, Offset(tx, cy))
        }
    }
}

@Composable
private fun SkinVerticalSlider(
    label: String,
    value: Float,
    labelColor: Color,
    slotColor: Color,
    fillColor: Color,
    knobColor: Color,
    knobBorder: Color,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val latestOnChange by rememberUpdatedState(onValueChange)
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            color = labelColor,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 8.sp,
            maxLines = 1
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .width(34.dp)
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        if (size.height > 0) {
                            val norm = (1f - offset.y / size.height).coerceIn(0f, 1f)
                            latestOnChange(norm * 2f - 1f)
                        }
                    }
                }
                .pointerInput(Unit) {
                    detectVerticalDragGestures { change, _ ->
                        change.consume()
                        if (size.height > 0) {
                            val norm = (1f - change.position.y / size.height).coerceIn(0f, 1f)
                            latestOnChange(norm * 2f - 1f)
                        }
                    }
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cx = size.width / 2f
                val topPad = 8f
                val botPad = size.height - 8f
                val trackH = (botPad - topPad).coerceAtLeast(10f)
                drawRoundRect(slotColor, Offset(cx - 4f, topPad), Size(8f, trackH), CornerRadius(4f, 4f))
                val norm = ((value + 1f) / 2f).coerceIn(0f, 1f)
                val ky = botPad - norm * trackH
                drawRoundRect(fillColor, Offset(cx - 3f, ky), Size(6f, (botPad - ky).coerceAtLeast(2f)), CornerRadius(3f, 3f))
                drawCircle(knobBorder, 10f, Offset(cx, ky))
                drawCircle(knobColor, 7.5f, Offset(cx, ky))
            }
        }
    }
}

@Composable
private fun SkinPlaylistRows(
    indexedTracks: List<Pair<Int, Track>>,
    currentIndex: Int,
    selectedIndex: Int,
    listState: LazyListState,
    activeBg: Color,
    activeText: Color,
    normalText: Color,
    badgeBg: Color,
    badgeText: Color,
    onSelectTrack: (Int) -> Unit,
    onPlayTrack: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    if (indexedTracks.isEmpty()) {
        Box(modifier = modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Text(
                text = "No tracks yet — tap + ADD, SCAN, or + URL below.",
                color = normalText.copy(alpha = 0.75f),
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp,
                textAlign = TextAlign.Center
            )
        }
    } else {
        LazyColumn(
            state = listState,
            modifier = modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            items(indexedTracks, key = { (idx, t) -> "${idx}_${t.sha256}" }) { (origIdx, track) ->
                val isCurrent = origIdx == currentIndex
                val isSelected = origIdx == selectedIndex
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(7.dp))
                        .background(if (isCurrent || isSelected) activeBg else Color.Transparent)
                        .clickable {
                            onSelectTrack(origIdx)
                            onPlayTrack(origIdx)
                        }
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "%02d".format(origIdx + 1),
                        color = if (isCurrent) activeText else normalText.copy(alpha = 0.7f),
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.sp
                    )
                    Text(
                        text = track.displayLabel,
                        color = if (isCurrent) activeText else normalText,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (isCurrent) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(badgeBg)
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        ) {
                            Text("PLAYING", color = badgeText, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 7.sp)
                        }
                    }
                    Text(
                        text = if (track.isStream) "LIVE" else formatSkinTime(track.durationMs),
                        color = if (isCurrent) activeText else normalText.copy(alpha = 0.75f),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 9.sp
                    )
                }
            }
        }
    }
}

private fun DrawScope.drawCatEarsAndBow(
    earFill: Color,
    earInner: Color,
    earStroke: Color,
    bowFill: Color,
    bowStroke: Color
) {
    val cx = size.width / 2f
    val lEar = Path().apply {
        moveTo(cx - 46f, size.height)
        lineTo(cx - 38f, 2f)
        lineTo(cx - 14f, size.height)
        close()
    }
    val rEar = Path().apply {
        moveTo(cx + 46f, size.height)
        lineTo(cx + 38f, 2f)
        lineTo(cx + 14f, size.height)
        close()
    }
    drawPath(lEar, earFill)
    drawPath(lEar, earStroke, style = Stroke(2.5f))
    drawPath(rEar, earFill)
    drawPath(rEar, earStroke, style = Stroke(2.5f))
    drawCircle(earInner, 5f, Offset(cx - 32f, size.height * 0.65f))
    drawCircle(earInner, 5f, Offset(cx + 32f, size.height * 0.65f))
    drawMetallicBow(Offset(cx, size.height * 0.58f), 0.9f, bowFill, bowStroke)
}

private fun DrawScope.drawMetallicBow(center: Offset, scale: Float, fill: Color, stroke: Color) {
    val w = 22f * scale
    val h = 11f * scale
    val leftWing = Path().apply {
        moveTo(center.x, center.y)
        lineTo(center.x - w, center.y - h)
        lineTo(center.x - w * 0.85f, center.y + h)
        close()
    }
    val rightWing = Path().apply {
        moveTo(center.x, center.y)
        lineTo(center.x + w, center.y - h)
        lineTo(center.x + w * 0.85f, center.y + h)
        close()
    }
    drawPath(leftWing, fill)
    drawPath(leftWing, stroke, style = Stroke(2f))
    drawPath(rightWing, fill)
    drawPath(rightWing, stroke, style = Stroke(2f))
    drawCircle(fill, 5.5f * scale, center)
    drawCircle(stroke, 5.5f * scale, center, style = Stroke(2f))
}

private fun DrawScope.drawSparkle(center: Offset, radius: Float, color: Color) {
    drawLine(color, Offset(center.x - radius, center.y), Offset(center.x + radius, center.y), strokeWidth = 2f, cap = StrokeCap.Round)
    drawLine(color, Offset(center.x, center.y - radius), Offset(center.x, center.y + radius), strokeWidth = 2f, cap = StrokeCap.Round)
}

private fun DrawScope.drawGinghamBackground(pink: Color, cream: Color, cell: Float) {
    drawRect(cream)
    var x = 0f
    var col = 0
    while (x < size.width) {
        if (col % 2 == 0) {
            drawRect(pink.copy(alpha = 0.42f), Offset(x, 0f), Size(cell, size.height))
        }
        x += cell
        col++
    }
    var y = 0f
    var row = 0
    while (y < size.height) {
        if (row % 2 == 0) {
            drawRect(pink.copy(alpha = 0.42f), Offset(0f, y), Size(size.width, cell))
        }
        y += cell
        row++
    }
}
