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
import androidx.media3.common.Player
import com.retroamp.player.data.Track
import com.retroamp.player.service.AudioVisAnalyzer
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class FullSkinMode(val styleId: Int, val displayName: String, val shortLabel: String) {
    NONE(0, "Classic Ultra-Amp", "CLASSIC"),
    KEROPPI_POND(7, "Keroppi Pond", "KEROPPI"),
    WARP_CORE_ENGINEERING(8, "USS Resonance Warp Core", "WARP CORE"),
    HELLO_KITTY_KEROPPI_DUO(9, "Hello Kitty & Keroppi", "HK & KEROPPI"),
    PIXEL_PLATFORMER_16BIT(10, "16-Bit Platformer", "16-BIT");

    companion object {
        val allPlayerStyles: List<FullSkinMode> = listOf(
            NONE,
            KEROPPI_POND,
            WARP_CORE_ENGINEERING,
            HELLO_KITTY_KEROPPI_DUO,
            PIXEL_PLATFORMER_16BIT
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
    onStop: (() -> Unit)? = null,
    onToggleFavorite: (Track) -> Unit = {},
    onSelectPlayerStyle: (Int) -> Unit = {},
    onMoveSelectedUp: () -> Unit = {},
    onMoveSelectedDown: () -> Unit = {},
    onDeleteSelected: () -> Unit = {},
    onOpenThemeEditor: () -> Unit = {},
    player: Player? = null,
    visState: UnifiedVisualizerState = UnifiedVisualizerState(),
    onPrevVisPreset: () -> Unit = {},
    onCycleVisPreset: () -> Unit = {},
    onSelectVisPreset: (Int) -> Unit = {}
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
            onCloseApp = onCloseApp,
            visState = visState,
            onPrevVisPreset = onPrevVisPreset,
            onCycleVisPreset = onCycleVisPreset,
            onSelectVisPreset = onSelectVisPreset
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
            onCloseApp = onCloseApp,
            visState = visState,
            onPrevVisPreset = onPrevVisPreset,
            onCycleVisPreset = onCycleVisPreset,
            onSelectVisPreset = onSelectVisPreset
        )
        FullSkinMode.HELLO_KITTY_KEROPPI_DUO -> HelloKittyKeroppiDeck(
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
            onCloseApp = onCloseApp,
            playbackSpeed = playbackSpeed,
            onSelectSpeed = onSelectSpeed
        )
        FullSkinMode.PIXEL_PLATFORMER_16BIT -> PixelPlatformerDeck(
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
            onAddFiles = onAddFiles,
            onOpenDeviceScanner = onOpenDeviceScanner,
            onOpenPlaylistDialog = onOpenPlaylistDialog,
            onToggleFavorite = onToggleFavorite,
            onSelectPlayerStyle = onSelectPlayerStyle,
            onMoveSelectedUp = onMoveSelectedUp,
            onMoveSelectedDown = onMoveSelectedDown,
            onDeleteSelected = onDeleteSelected,
            onOpenThemeEditor = onOpenThemeEditor,
            player = player,
            visState = visState,
            onPrevVisPreset = onPrevVisPreset,
            onCycleVisPreset = onCycleVisPreset,
            onSelectVisPreset = onSelectVisPreset
        )
        FullSkinMode.NONE -> Unit
    }
}
