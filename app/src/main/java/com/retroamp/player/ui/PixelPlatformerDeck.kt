package com.retroamp.player.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import android.content.Context
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.retroamp.player.data.PixelBeatSyncMode
import com.retroamp.player.data.PixelEqPreset
import com.retroamp.player.data.PixelFlowerTube
import com.retroamp.player.data.PixelLibraryFilter
import com.retroamp.player.data.PixelPlatformerPanelLogic
import com.retroamp.player.data.PixelPlatformerSettings
import com.retroamp.player.data.PixelPlatformerStageEngine
import com.retroamp.player.data.PixelStageEvent
import com.retroamp.player.data.PixelVisMode
import androidx.media3.common.Player
import com.retroamp.player.data.Track
import com.retroamp.player.service.PixelChiptuneSfx
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private enum class PixelDeckRoute {
    DECK,
    LIBRARY,
    PLAYLIST,
    FX_EQ,
    SETTINGS,
    VISUALIZER_EXPANDED,
    VISUALIZER_FULLSCREEN,
    VIDEO_EXPANDED,
    VIDEO_FULLSCREEN
}

internal data class PixelPalette(
    val panelBg: Color = Color(0xFF1B3554),
    val panelBgDeep: Color = Color(0xFF112238),
    val framePrimary: Color = Color(0xFFE5B749),
    val frameHighlight: Color = Color(0xFFFFE07D),
    val frameShadow: Color = Color(0xFF8E6334),
    val stageFrame: Color = Color(0xFFA68B6B),
    val stageFrameDark: Color = Color(0xFF6B553E),
    val accentActive: Color = Color(0xFFFFE07D),
    val accentToggleOn: Color = Color(0xFF47B84F),
    val accentDanger: Color = Color(0xFFD94646),
    val scrubberTrack: Color = Color(0xFF47B84F),
    val scrubberThumb: Color = Color(0xFFFFE07D),
    val textBright: Color = Color(0xFFF8FAFC)
)

internal fun formatPixelTime(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    return "%02d:%02d".format(totalSec / 60L, totalSec % 60L)
}

/**
 * 16-Bit Platformer Interactive Animated Player Deck ("16-Bit Platformer").
 *
 * Phase 1 (v2.45.0):
 * - Header: BPM downbeat badge (Tap-Tempo / Auto-BPM) + static "ULTRA-AMP" wordmark + Settings gear
 * - 180x160 pixel-grid 60fps interactive stage: 3 infinite coin blocks, pipe-lip-clipped chomping
 *   flower monsters (4-bar auto-schedule + tap pop/startle), 4-state dancing mascot, tappable clouds
 *   & grass, and frame-mounted VIS / VIDEO rail buttons
 * - Checkered grassy-turf scrubber with glowing golden orb thumb & SCRUB_RUN mascot trigger
 * - 5 beat-synced pixel-art transport sprites (Comet Shuffle, Blue Slime Prev, Boombox-Heart Play,
 *   Orange Slime Next, Emerald Crystal Repeat)
 * - 4-tab Bottom Navigation Dock (LIBRARY, PLAYLIST, FX/EQ, SETTINGS) with zero-interruption routing
 *   and native AudioTrack procedural 16-bit chiptune SFX.
 */
private const val PIXEL_PREFS_NAME = "ultra_amp_pixel_platformer_prefs"

private fun loadPixelSettings(context: Context): PixelPlatformerSettings {
    val prefs = context.getSharedPreferences(PIXEL_PREFS_NAME, Context.MODE_PRIVATE)
    val modeName = prefs.getString("beat_sync_mode", PixelBeatSyncMode.NORMAL.name)
    val mode = PixelBeatSyncMode.entries.firstOrNull { it.name == modeName } ?: PixelBeatSyncMode.NORMAL
    return PixelPlatformerSettings(
        uiSfxEnabled = prefs.getBoolean("ui_sfx_enabled", true),
        uiSfxVolume = prefs.getFloat("ui_sfx_volume", 0.72f).coerceIn(0f, 1f),
        beatSyncMode = mode,
        autoFlowerPops = prefs.getBoolean("auto_flower_pops", true),
        reducedMotion = prefs.getBoolean("reduced_motion", false)
    )
}

private fun savePixelSettings(context: Context, settings: PixelPlatformerSettings) {
    context.getSharedPreferences(PIXEL_PREFS_NAME, Context.MODE_PRIVATE).edit()
        .putBoolean("ui_sfx_enabled", settings.uiSfxEnabled)
        .putFloat("ui_sfx_volume", settings.uiSfxVolume.coerceIn(0f, 1f))
        .putString("beat_sync_mode", settings.beatSyncMode.name)
        .putBoolean("auto_flower_pops", settings.autoFlowerPops)
        .putBoolean("reduced_motion", settings.reducedMotion)
        .apply()
}

@Composable
fun PixelPlatformerDeck(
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
    eqPresetName: String,
    eqBandLabels: List<String>,
    eqBandLevels: List<Float>,
    liveBands: List<Float>,
    animPhase: Float,
    playlistListState: LazyListState,
    onSelectTrack: (Int) -> Unit,
    onPlayTrack: (Int) -> Unit,
    onPrev: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onSeekMs: (Long) -> Unit,
    onVolumeChange: (Float) -> Unit,
    onToggleShuffle: () -> Unit,
    onToggleRepeat: () -> Unit,
    onToggleEqEnabled: () -> Unit,
    onCycleEqPreset: () -> Unit,
    onEqBandChange: (Int, Float) -> Unit,
    onOpenFullscreenVis: () -> Unit,
    onOpenPrefs: () -> Unit,
    onAddFiles: () -> Unit,
    onOpenDeviceScanner: () -> Unit,
    onOpenPlaylistDialog: () -> Unit,
    onToggleFavorite: (Track) -> Unit = {},
    onSelectPlayerStyle: (Int) -> Unit = {},
    onMoveSelectedUp: () -> Unit = {},
    onMoveSelectedDown: () -> Unit = {},
    onDeleteSelected: () -> Unit = {},
    onOpenThemeEditor: () -> Unit = {},
    player: Player? = null
) {
    // Lock crisp 16-bit SNES gold/navy/emerald palette so prior custom hues never bleed in
    val pal = remember { PixelPalette() }
    val assets = rememberPixelPlatformerAssets()

    val context = LocalContext.current
    var activeRoute by remember { mutableStateOf(PixelDeckRoute.DECK) }
    var settings by remember { mutableStateOf(loadPixelSettings(context)) }
    var compactVisMode by remember { mutableStateOf(PixelVisMode.BARS) }
    fun updateSettings(next: PixelPlatformerSettings) {
        settings = next
        savePixelSettings(context, next)
    }
    val engine = remember { PixelPlatformerStageEngine() }
    var frameTick by remember { mutableLongStateOf(0L) }

    val latestPlaying by rememberUpdatedState(isPlaying)
    val latestBands by rememberUpdatedState(liveBands)
    val latestSettings by rememberUpdatedState(settings)
    val safeDuration = durationMs.coerceAtLeast(1L)

    // 60fps stage simulation loop
    LaunchedEffect(Unit) {
        var lastNanos = 0L
        while (true) {
            withFrameNanos { now ->
                if (lastNanos != 0L) {
                    val dt = ((now - lastNanos) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                    val bass = ((latestBands.getOrElse(0) { 0.08f } + latestBands.getOrElse(1) { 0.08f }) * 0.5f)
                    engine.step(dt, latestPlaying, bass, latestSettings)
                    frameTick++
                }
                lastNanos = now
            }
        }
    }

    fun triggerSfx(ev: PixelStageEvent?) {
        if (!settings.uiSfxEnabled || ev == null) return
        val vol = settings.uiSfxVolume
        when (ev) {
            PixelStageEvent.COIN_CHIME -> PixelChiptuneSfx.playCoinChime(vol)
            PixelStageEvent.TUBE_POP -> PixelChiptuneSfx.playTubePop(vol)
            PixelStageEvent.FLOWER_CHOMP -> PixelChiptuneSfx.playFlowerChomp(vol)
            PixelStageEvent.DANCER_JUMP, PixelStageEvent.GRASS_HOP -> PixelChiptuneSfx.playDancerJump(vol)
            PixelStageEvent.CLOUD_PUFF -> PixelChiptuneSfx.playButtonClick(vol)
        }
    }

    fun clickSfx() {
        if (settings.uiSfxEnabled) PixelChiptuneSfx.playButtonClick(settings.uiSfxVolume)
    }

    fun toggleRoute(target: PixelDeckRoute) {
        clickSfx()
        activeRoute = if (activeRoute == target) PixelDeckRoute.DECK else target
    }

    if (activeRoute == PixelDeckRoute.VISUALIZER_FULLSCREEN) {
        PixelVisualizerFullscreenView(
            bpm = engine.bpm.toInt(),
            trackTitle = activeTrack?.title?.uppercase() ?: "01 ARCADE GROOVE",
            isPlaying = isPlaying,
            progress = progress,
            liveBands = liveBands,
            animPhase = animPhase,
            visMode = compactVisMode,
            pal = pal,
            onCycleVisMode = {
                clickSfx()
                compactVisMode = compactVisMode.next()
            },
            onExitFullscreen = {
                clickSfx()
                activeRoute = PixelDeckRoute.VISUALIZER_EXPANDED
            },
            onSeekFraction = { frac ->
                onSeekMs((frac.coerceIn(0f, 1f) * safeDuration).toLong())
            },
            onPrev = {
                clickSfx()
                if (positionMs > 3000L) onSeekMs(0L) else onPrev()
            },
            onPlayPause = {
                clickSfx()
                onPlayPause()
            },
            onNext = {
                clickSfx()
                onNext()
            }
        )
        return
    }

    if (activeRoute == PixelDeckRoute.VIDEO_FULLSCREEN) {
        PixelVideoFullscreenView(
            bpm = engine.bpm.toInt(),
            activeTrack = activeTrack,
            player = player,
            isPlaying = isPlaying,
            positionMs = positionMs,
            durationMs = safeDuration,
            progress = progress,
            volume = volume,
            bassEnergy = engine.bassEnergy,
            animPhase = animPhase,
            pal = pal,
            onSwitchToVisFullscreen = {
                clickSfx()
                activeRoute = PixelDeckRoute.VISUALIZER_FULLSCREEN
            },
            onExitFullscreen = {
                clickSfx()
                activeRoute = PixelDeckRoute.VIDEO_EXPANDED
            },
            onSeekMs = onSeekMs,
            onVolumeChange = onVolumeChange,
            onPrev = {
                clickSfx()
                if (positionMs > 3000L) onSeekMs(0L) else onPrev()
            },
            onPlayPause = {
                clickSfx()
                onPlayPause()
            },
            onNext = {
                clickSfx()
                onNext()
            }
        )
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(pal.panelBgDeep)
            .systemBarsPadding()
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        // 1. HEADER BAR: BPM badge | static "ULTRA-AMP" | Settings gear
        PixelHeaderBar(
            bpm = engine.bpm.toInt(),
            downbeatPulse = if (settings.reducedMotion) 0f else engine.downbeatPulse,
            pal = pal,
            assets = assets,
            onTapBpm = {
                clickSfx()
                engine.registerTapTempo(System.currentTimeMillis())
            },
            onTapTitle = {
                clickSfx()
                activeRoute = PixelDeckRoute.DECK
            },
            onTapGear = { toggleRoute(PixelDeckRoute.SETTINGS) }
        )

        // 2. MAIN CONTENT REGION (switches cleanly without interrupting playback)
        when (activeRoute) {
            PixelDeckRoute.DECK -> {
                // Interactive 180x160 60fps Pixel Stage inside Stone-and-Wood Riveted Frame + VIS / VIDEO rail
                PixelStageViewportCard(
                    engine = engine,
                    frameTick = frameTick,
                    pal = pal,
                    assets = assets,
                    onStageTap = { nx, ny -> triggerSfx(engine.handleStageTap(nx, ny)) },
                    onTapVis = {
                        clickSfx()
                        activeRoute = PixelDeckRoute.VISUALIZER_EXPANDED
                    },
                    onTapVideo = {
                        clickSfx()
                        activeRoute = PixelDeckRoute.VIDEO_EXPANDED
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                )

                // Track Info + Checkered Grassy Scrubber Panel
                PixelTrackScrubberPanel(
                    trackTitle = activeTrack?.title?.uppercase() ?: "01 ARCADE GROOVE",
                    isFavorite = activeTrack?.isFavorite == true,
                    positionMs = positionMs,
                    durationMs = safeDuration,
                    progress = progress,
                    pal = pal,
                    onSeekFraction = { frac, delta ->
                        engine.notifyScrubbing(delta)
                        onSeekMs((frac.coerceIn(0f, 1f) * safeDuration).toLong())
                    }
                )

                // Beat-Synced 5-Sprite Transport Control Deck
                PixelTransportControlDeck(
                    isPlaying = isPlaying,
                    shuffleEnabled = shuffleEnabled,
                    repeatOneEnabled = repeatOneEnabled,
                    beatPhase = engine.beatPhase,
                    bassEnergy = engine.bassEnergy,
                    reducedMotion = settings.reducedMotion,
                    pal = pal,
                    assets = assets,
                    onShuffle = {
                        clickSfx()
                        onToggleShuffle()
                    },
                    onPrev = {
                        clickSfx()
                        if (positionMs > 3000L) onSeekMs(0L) else onPrev()
                    },
                    onPlayPause = {
                        clickSfx()
                        onPlayPause()
                    },
                    onNext = {
                        clickSfx()
                        onNext()
                    },
                    onRepeat = {
                        clickSfx()
                        onToggleRepeat()
                    }
                )
            }

            PixelDeckRoute.LIBRARY -> {
                PixelEmbeddedLibraryPanel(
                    indexedTracks = indexedTracks,
                    currentIndex = currentIndex,
                    bpm = engine.bpm.toInt(),
                    playlistListState = playlistListState,
                    pal = pal,
                    onPlayTrack = { idx ->
                        clickSfx()
                        onSelectTrack(idx)
                        onPlayTrack(idx)
                    },
                    onToggleFavorite = { track ->
                        if (settings.uiSfxEnabled) PixelChiptuneSfx.playStarChime(settings.uiSfxVolume)
                        onToggleFavorite(track)
                    },
                    onAddAudio = {
                        clickSfx()
                        onAddFiles()
                    },
                    onScanDevice = {
                        clickSfx()
                        onOpenDeviceScanner()
                    },
                    modifier = Modifier.fillMaxWidth().weight(1f)
                )
            }

            PixelDeckRoute.PLAYLIST -> {
                PixelEmbeddedPlaylistPanel(
                    activeTrack = activeTrack,
                    indexedTracks = indexedTracks,
                    currentIndex = currentIndex,
                    shuffleEnabled = shuffleEnabled,
                    liveBands = liveBands,
                    pal = pal,
                    onShuffle = {
                        clickSfx()
                        onToggleShuffle()
                    },
                    onManagePlaylists = {
                        clickSfx()
                        onOpenPlaylistDialog()
                    },
                    onPlayTrack = { idx ->
                        clickSfx()
                        onSelectTrack(idx)
                        onPlayTrack(idx)
                    },
                    onMoveTrackUp = { idx ->
                        clickSfx()
                        onSelectTrack(idx)
                        onMoveSelectedUp()
                    },
                    onMoveTrackDown = { idx ->
                        clickSfx()
                        onSelectTrack(idx)
                        onMoveSelectedDown()
                    },
                    onRemoveTrack = { idx ->
                        clickSfx()
                        onSelectTrack(idx)
                        onDeleteSelected()
                    },
                    modifier = Modifier.fillMaxWidth().weight(1f)
                )
            }

            PixelDeckRoute.FX_EQ -> {
                PixelEmbeddedFxEqPanel(
                    liveBands = liveBands,
                    animPhase = animPhase,
                    visMode = compactVisMode,
                    eqEnabled = eqEnabled,
                    eqPresetName = eqPresetName,
                    eqBandLabels = eqBandLabels,
                    eqBandLevels = eqBandLevels,
                    pal = pal,
                    onCycleVisMode = {
                        clickSfx()
                        compactVisMode = compactVisMode.next()
                    },
                    onExpandVis = {
                        clickSfx()
                        activeRoute = PixelDeckRoute.VISUALIZER_EXPANDED
                    },
                    onToggleEq = {
                        clickSfx()
                        onToggleEqEnabled()
                    },
                    onApplyPixelPreset = { preset ->
                        clickSfx()
                        if (!eqEnabled) onToggleEqEnabled()
                        preset.bands.forEachIndexed { idx, lvl ->
                            onEqBandChange(idx, lvl)
                        }
                    },
                    onCycleHostPreset = {
                        clickSfx()
                        onCycleEqPreset()
                    },
                    onEqBandChange = onEqBandChange,
                    modifier = Modifier.fillMaxWidth().weight(1f)
                )
            }

            PixelDeckRoute.SETTINGS -> {
                PixelEmbeddedSettingsPanel(
                    settings = settings,
                    pal = pal,
                    onSettingsChange = { next ->
                        clickSfx()
                        updateSettings(next)
                    },
                    onPreviewSfxVolume = { vol ->
                        if (settings.uiSfxEnabled) PixelChiptuneSfx.playCoinChime(vol)
                    },
                    onCycleActiveTheme = { delta ->
                        clickSfx()
                        val ids = FullSkinMode.allPlayerStyles.map { it.styleId }
                        val nextId = PixelPlatformerPanelLogic.cycleStyleId(
                            FullSkinMode.PIXEL_PLATFORMER_16BIT.styleId,
                            ids,
                            delta
                        )
                        onSelectPlayerStyle(nextId)
                    },
                    onOpenThemeEditor = {
                        clickSfx()
                        onOpenThemeEditor()
                    },
                    onOpenHostPrefs = {
                        clickSfx()
                        onOpenPrefs()
                    },
                    modifier = Modifier.fillMaxWidth().weight(1f)
                )
            }

            PixelDeckRoute.VISUALIZER_EXPANDED -> {
                PixelVisualizerExpandedView(
                    trackTitle = activeTrack?.title?.uppercase() ?: "01 ARCADE GROOVE",
                    isPlaying = isPlaying,
                    progress = progress,
                    liveBands = liveBands,
                    animPhase = animPhase,
                    visMode = compactVisMode,
                    pal = pal,
                    onSelectVisMode = { mode ->
                        clickSfx()
                        compactVisMode = mode
                    },
                    onEnterFullscreen = {
                        clickSfx()
                        activeRoute = PixelDeckRoute.VISUALIZER_FULLSCREEN
                    },
                    onSeekFraction = { frac ->
                        onSeekMs((frac.coerceIn(0f, 1f) * safeDuration).toLong())
                    },
                    onPrev = {
                        clickSfx()
                        if (positionMs > 3000L) onSeekMs(0L) else onPrev()
                    },
                    onPlayPause = {
                        clickSfx()
                        onPlayPause()
                    },
                    onNext = {
                        clickSfx()
                        onNext()
                    },
                    modifier = Modifier.fillMaxWidth().weight(1f)
                )
            }

            PixelDeckRoute.VIDEO_EXPANDED -> {
                PixelVideoExpandedView(
                    activeTrack = activeTrack,
                    player = player,
                    isPlaying = isPlaying,
                    positionMs = positionMs,
                    durationMs = safeDuration,
                    progress = progress,
                    bassEnergy = engine.bassEnergy,
                    animPhase = animPhase,
                    pal = pal,
                    onEnterFullscreen = {
                        clickSfx()
                        activeRoute = PixelDeckRoute.VIDEO_FULLSCREEN
                    },
                    onSeekMs = onSeekMs,
                    onPrev = {
                        clickSfx()
                        if (positionMs > 3000L) onSeekMs(0L) else onPrev()
                    },
                    onPlayPause = {
                        clickSfx()
                        onPlayPause()
                    },
                    onNext = {
                        clickSfx()
                        onNext()
                    },
                    modifier = Modifier.fillMaxWidth().weight(1f)
                )
            }

            PixelDeckRoute.VISUALIZER_FULLSCREEN,
            PixelDeckRoute.VIDEO_FULLSCREEN -> Unit
        }

        // 3. BOTTOM 4-TAB NAVIGATION DOCK (LIBRARY | PLAYLIST | FX/EQ | SETTINGS)
        PixelBottomNavDock(
            activeRoute = activeRoute,
            pal = pal,
            assets = assets,
            onSelectRoute = ::toggleRoute
        )
    }
}

@Composable
private fun PixelHeaderBar(
    bpm: Int,
    downbeatPulse: Float,
    pal: PixelPalette,
    assets: PixelPlatformerAssetPack,
    onTapBpm: () -> Unit,
    onTapTitle: () -> Unit,
    onTapGear: () -> Unit
) {
    val pulseScale = 1f + downbeatPulse * 0.08f
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFF23446B), pal.panelBg)))
            .border(2.5.dp, pal.framePrimary, RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Left: Downbeat-pulsing BPM badge
        Box(
            modifier = Modifier
                .size(width = 56.dp, height = 38.dp)
                .graphicsLayer(scaleX = pulseScale, scaleY = pulseScale)
                .clip(RoundedCornerShape(5.dp))
                .background(Brush.verticalGradient(listOf(Color(0xFFB91C1C), Color(0xFF7F1D1D))))
                .border(2.dp, pal.frameHighlight, RoundedCornerShape(5.dp))
                .clickable { onTapBpm() },
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = bpm.toString(),
                    color = pal.frameHighlight,
                    fontFamily = PixelArcadeFont,
                    fontWeight = FontWeight.Black,
                    fontSize = 12.sp,
                    lineHeight = 13.sp
                )
                Text(
                    text = "BPM",
                    color = Color(0xFFFDE68A),
                    fontFamily = PixelArcadeFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 8.sp,
                    lineHeight = 9.sp
                )
            }
        }

        // Center: Static ULTRA-AMP wordmark with crisp 16-bit drop shadow
        Box(
            modifier = Modifier
                .weight(1f)
                .clickable { onTapTitle() },
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "ULTRA-AMP",
                color = Color(0xFF3A1E04),
                fontFamily = PixelArcadeFont,
                fontWeight = FontWeight.Black,
                fontSize = 21.sp,
                modifier = Modifier.graphicsLayer(translationX = 2f, translationY = 3f)
            )
            Text(
                text = "ULTRA-AMP",
                color = pal.frameHighlight,
                fontFamily = PixelArcadeFont,
                fontWeight = FontWeight.Black,
                fontSize = 21.sp
            )
        }

        // Right: Real Concept-Art Pixel Gear Button
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(pal.panelBgDeep)
                .border(2.dp, pal.framePrimary, RoundedCornerShape(5.dp))
                .clickable { onTapGear() },
            contentAlignment = Alignment.Center
        ) {
            val gearBmp = assets.iconGear
            if (gearBmp != null) {
                Image(
                    bitmap = gearBmp,
                    contentDescription = "Settings",
                    contentScale = ContentScale.Crop,
                    filterQuality = FilterQuality.None,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Text(text = "⚙", color = pal.frameHighlight, fontSize = 20.sp)
            }
        }
    }
}

@Composable
private fun PixelStageViewportCard(
    engine: PixelPlatformerStageEngine,
    frameTick: Long,
    pal: PixelPalette,
    assets: PixelPlatformerAssetPack,
    onStageTap: (Float, Float) -> Unit,
    onTapVis: () -> Unit,
    onTapVideo: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(pal.stageFrame)
            .border(2.dp, pal.stageFrameDark, RoundedCornerShape(8.dp))
    ) {
        // Live 60fps 16-bit SNES Asset-Backed Stage Canvas
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp, vertical = 10.dp)
                .clip(RoundedCornerShape(4.dp))
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        val nx = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                        val ny = (offset.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                        onStageTap(nx, ny)
                    }
                }
        ) {
            val _tick = frameTick // bind 60fps redraw
            drawPixelPlatformerStage(engine, assets)
        }

        // Authentic Concept-Art Carved Stone & Corner-Riveted Frame Overlay
        val frameBmp = assets.stageFrame
        if (frameBmp != null) {
            Image(
                bitmap = frameBmp,
                contentDescription = null,
                contentScale = ContentScale.FillBounds,
                filterQuality = FilterQuality.None,
                modifier = Modifier.fillMaxSize()
            )
        }

        // Frame-mounted bottom rail buttons: VIS (left) & VIDEO (right)
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            PixelRailChip(label = "▁▃▆ VIS", pal = pal, onClick = onTapVis)
            PixelRailChip(label = "🎬 VIDEO", pal = pal, onClick = onTapVideo)
        }
    }
}

@Composable
internal fun PixelRailChip(
    label: String,
    pal: PixelPalette,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(5.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFF284A73), pal.panelBgDeep)))
            .border(2.dp, pal.framePrimary, RoundedCornerShape(5.dp))
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = pal.frameHighlight,
            fontFamily = PixelArcadeFont,
            fontWeight = FontWeight.Black,
            fontSize = 10.sp
        )
    }
}

private fun DrawScope.drawPixelPlatformerStage(
    engine: PixelPlatformerStageEngine,
    assets: PixelPlatformerAssetPack
) {
    val w = size.width
    val h = size.height
    val sx = w / PixelPlatformerStageEngine.STAGE_W
    val sy = h / PixelPlatformerStageEngine.STAGE_H

    // LAYER 0: Clean Actor-Free HD 16-bit SNES Backdrop (Sky Sunbeams, Mountains, Bushes, Grass & Fossil Bricks)
    val bg = assets.stageBackdrop
    if (bg != null) {
        drawImage(
            image = bg,
            dstOffset = IntOffset.Zero,
            dstSize = IntSize(w.roundToInt().coerceAtLeast(1), h.roundToInt().coerceAtLeast(1)),
            filterQuality = FilterQuality.None
        )
    } else {
        drawRect(Brush.verticalGradient(listOf(Color(0xFF38A9F5), Color(0xFF9BE1FF))))
    }

    // LAYER 0.5: Drifting Tappable 16-Bit Clouds
    val cloudBmp = assets.propCloud
    engine.clouds.forEach { cloud ->
        val cx = cloud.x * sx
        val cy = cloud.y * sy
        val squish = (cloud.squishTimerSec / 0.25f).coerceIn(0f, 1f)
        val cw = (cloud.width * sx * (1f + squish * 0.22f)).roundToInt().coerceAtLeast(24)
        val ch = (cw * 0.58f * (1f - squish * 0.18f)).roundToInt().coerceAtLeast(14)
        if (cloudBmp != null) {
            drawImage(
                image = cloudBmp,
                dstOffset = IntOffset((cx - cw * 0.5f).roundToInt(), (cy - ch * 0.5f).roundToInt()),
                dstSize = IntSize(cw, ch),
                filterQuality = FilterQuality.None
            )
        } else {
            drawRoundRect(Color.White, Offset(cx - cw * 0.5f, cy - ch * 0.5f), Size(cw.toFloat(), ch.toFloat()), CornerRadius(6f, 6f))
        }
    }

    // LAYER 2: 3 Evenly Spaced Infinite Coin Blocks + Pooled Spinning Gold Coins
    val blockBmp = assets.propCoinBlock
    val coinBmp = assets.propCoin
    engine.coinBlocks.forEach { block ->
        val bx = block.centerXFrac * w
        val by = block.topYFrac * h + block.offsetYPx(10f) * sy
        val bw = (w * 0.148f).roundToInt().coerceAtLeast(26)
        val bh = bw
        if (blockBmp != null) {
            drawImage(
                image = blockBmp,
                dstOffset = IntOffset((bx - bw * 0.5f).roundToInt(), by.roundToInt()),
                dstSize = IntSize(bw, bh),
                filterQuality = FilterQuality.None
            )
            if (block.flashAlpha > 0.02f) {
                drawRect(
                    color = Color(0xFFFFFDE7).copy(alpha = (block.flashAlpha * 0.65f).coerceIn(0f, 0.7f)),
                    topLeft = Offset(bx - bw * 0.5f, by),
                    size = Size(bw.toFloat(), bh.toFloat())
                )
            }
        }
    }

    engine.coins.forEach { coin ->
        if (!coin.active) return@forEach
        val cx = coin.x * sx
        val cy = coin.y * sy
        val spinScale = when (coin.frameIndex()) {
            0 -> 1.0f
            1 -> 0.65f
            2 -> 0.35f
            else -> 0.65f
        }
        val spinW = (w * 0.088f * spinScale).roundToInt().coerceAtLeast(10)
        val spinH = (w * 0.112f).roundToInt().coerceAtLeast(18)
        if (coinBmp != null) {
            drawImage(
                image = coinBmp,
                dstOffset = IntOffset((cx - spinW * 0.5f).roundToInt(), (cy - spinH * 0.5f).roundToInt()),
                dstSize = IntSize(spinW, spinH),
                filterQuality = FilterQuality.None
            )
        }
    }

    // LAYER 3: Left & Right Green Tubes + Pipe-Lip-Clipped Chomping Flower Monsters
    drawFlowerAndTube(engine.leftTube, isRight = false, assets = assets)
    drawFlowerAndTube(engine.rightTube, isRight = true, assets = assets)

    // LAYER 4: Center 4-Frame Dancing Mascot
    drawPixelDancer(engine, assets, sx, sy)

    // LAYER 5: Pooled Pixel Sparkles, Dust Ripples & Floating Music Notes
    engine.particles.forEach { p ->
        if (!p.active) return@forEach
        val px = p.x * sx
        val py = p.y * sy
        val alpha = (p.life / p.maxLife.coerceAtLeast(0.05f)).coerceIn(0f, 1f)
        val sz = (3.2f * sx).coerceAtLeast(5f)
        val col = Color(p.colorArgb.toInt()).copy(alpha = alpha)
        if (p.kind == 2) {
            drawRect(Color(0xFF111827).copy(alpha = alpha), Offset(px - 1f, py - sz * 1.5f - 1f), Size(sz * 0.5f + 2f, sz * 1.6f + 2f))
            drawRect(col, Offset(px, py - sz * 1.5f), Size(sz * 0.45f, sz * 1.5f))
            drawCircle(col, sz * 0.55f, Offset(px - sz * 0.15f, py))
            drawRect(col, Offset(px, py - sz * 1.5f), Size(sz * 0.95f, sz * 0.42f))
        } else {
            drawRect(col, Offset(px - sz * 0.5f, py - sz * 0.5f), Size(sz, sz))
        }
    }
}

private fun DrawScope.drawFlowerAndTube(
    tube: PixelFlowerTube,
    isRight: Boolean,
    assets: PixelPlatformerAssetPack
) {
    val w = size.width
    val h = size.height
    val tx = tube.centerXFrac * w
    val pipeW = (w * 0.175f).roundToInt().coerceAtLeast(28)
    val groundY = h * 0.685f
    val lipY = tube.lipYFrac * h
    val pipeH = (groundY - lipY).roundToInt().coerceAtLeast(24)

    // CRITICAL CLIP MASK: Flower emerges strictly ABOVE the pipe's top lip!
    if (tube.extension > 0.02f) {
        val flowerBmp = if (tube.jawOpen > 0.45f) assets.flowerOpen else assets.flowerClosed
        val fw = (w * 0.21f).roundToInt().coerceAtLeast(32)
        val fh = (fw * 1.05f).roundToInt()
        val flowerTopY = lipY - fh * tube.extension + fh * 0.12f

        clipRect(left = 0f, top = 0f, right = w, bottom = lipY + 2f) {
            if (flowerBmp != null) {
                if (isRight) {
                    scale(scaleX = -1f, scaleY = 1f, pivot = Offset(tx, flowerTopY + fh * 0.5f)) {
                        drawImage(
                            image = flowerBmp,
                            dstOffset = IntOffset((tx - fw * 0.5f).roundToInt(), flowerTopY.roundToInt()),
                            dstSize = IntSize(fw, fh),
                            filterQuality = FilterQuality.None
                        )
                    }
                } else {
                    drawImage(
                        image = flowerBmp,
                        dstOffset = IntOffset((tx - fw * 0.5f).roundToInt(), flowerTopY.roundToInt()),
                        dstSize = IntSize(fw, fh),
                        filterQuality = FilterQuality.None
                    )
                }
            }
        }
    }

    // Shaded Green Warp Pipe drawn cleanly in front
    val pipeBmp = assets.propPipe
    if (pipeBmp != null) {
        drawImage(
            image = pipeBmp,
            dstOffset = IntOffset((tx - pipeW * 0.5f).roundToInt(), lipY.roundToInt()),
            dstSize = IntSize(pipeW, pipeH),
            filterQuality = FilterQuality.None
        )
    }
}

private fun DrawScope.drawPixelDancer(
    engine: PixelPlatformerStageEngine,
    assets: PixelPlatformerAssetPack,
    sx: Float,
    sy: Float
) {
    val w = size.width
    val h = size.height
    val cx = engine.dancerX * sx
    val groundY = h * 0.695f
    val jumpPx = engine.dancerJumpY * sy
    val squash = 1f - engine.bassEnergy * 0.06f
    val stretch = 1f + engine.bassEnergy * 0.05f

    // Ground shadow
    val shadowW = w * 0.14f * (1f - (abs(jumpPx) / (h * 0.25f)).coerceIn(0f, 0.55f))
    drawOval(
        color = Color(0x44000000),
        topLeft = Offset(cx - shadowW * 0.5f, groundY - 4f),
        size = Size(shadowW, 9f)
    )

    val frames = assets.dancerFrames
    if (frames.isNotEmpty()) {
        val animStep = (engine.animTimeSec * 6f).toInt()
        val frameIdx = when (engine.dancerState) {
            com.retroamp.player.data.PixelDancerState.IDLE -> 0
            com.retroamp.player.data.PixelDancerState.FLOURISH -> (frames.size - 1).coerceAtLeast(0)
            com.retroamp.player.data.PixelDancerState.SCRUB_RUN -> if ((animStep % 2) == 0) 1 else 2
            com.retroamp.player.data.PixelDancerState.DANCING -> when (animStep % 4) {
                0 -> 0
                1 -> 1
                2 -> 2
                else -> 1
            }
        }.coerceIn(0, frames.lastIndex)

        val bmp = frames[frameIdx]
        val baseH = h * 0.295f
        val aspect = bmp.width.toFloat() / bmp.height.coerceAtLeast(1).toFloat()
        val dw = (baseH * aspect * stretch).roundToInt().coerceAtLeast(24)
        val dh = (baseH * squash).roundToInt().coerceAtLeast(24)
        val topY = (groundY - dh + jumpPx).roundToInt()

        val flipX = if (engine.dancerTargetX + 1f >= engine.dancerX) 1f else -1f
        rotate(degrees = engine.dancerSpinDeg, pivot = Offset(cx, topY + dh * 0.5f)) {
            scale(scaleX = flipX, scaleY = 1f, pivot = Offset(cx, topY + dh * 0.5f)) {
                drawImage(
                    image = bmp,
                    dstOffset = IntOffset((cx - dw * 0.5f).roundToInt(), topY),
                    dstSize = IntSize(dw, dh),
                    filterQuality = FilterQuality.None
                )
            }
        }
    }
}

@Composable
internal fun PixelTrackScrubberPanel(
    trackTitle: String,
    isFavorite: Boolean,
    positionMs: Long,
    durationMs: Long,
    progress: Float,
    pal: PixelPalette,
    onSeekFraction: (Float, Float) -> Unit
) {
    var lastFrac by remember { mutableFloatStateOf(progress) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFF23446B), pal.panelBg)))
            .border(2.5.dp, pal.framePrimary, RoundedCornerShape(8.dp))
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = trackTitle,
                color = pal.textBright,
                fontFamily = PixelArcadeFont,
                fontWeight = FontWeight.Black,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false).basicMarquee()
            )
            if (isFavorite) {
                Spacer(modifier = Modifier.width(6.dp))
                Text(text = "★", color = pal.frameHighlight, fontSize = 14.sp)
            }
        }

        // Checkered Grassy-Turf Progress Scrubber with Glowing Golden Orb
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(26.dp)
                .pointerInput(Unit) {
                    detectTapGestures { pos ->
                        val f = (pos.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                        onSeekFraction(f, f - lastFrac)
                        lastFrac = f
                    }
                }
                .pointerInput(Unit) {
                    detectHorizontalDragGestures { change, _ ->
                        val f = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                        onSeekFraction(f, f - lastFrac)
                        lastFrac = f
                    }
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val trackH = 11.dp.toPx()
                val cy = size.height * 0.5f
                val top = cy - trackH * 0.5f
                // Recessed navy track
                drawRoundRect(
                    color = pal.panelBgDeep,
                    topLeft = Offset(0f, top),
                    size = Size(size.width, trackH),
                    cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                )
                // Checkered grass + soil filled segment
                val fillW = (size.width * progress.coerceIn(0f, 1f)).coerceAtLeast(0f)
                if (fillW > 2f) {
                    clipRect(0f, top, fillW, top + trackH) {
                        val tile = 6.dp.toPx()
                        val cols = (fillW / tile).toInt() + 1
                        for (c in 0 until cols) {
                            val x = c * tile
                            drawRect(if (c % 2 == 0) Color(0xFF56C94F) else Color(0xFF3CA33B), Offset(x, top), Size(tile, trackH * 0.55f))
                            drawRect(if (c % 2 == 0) Color(0xFF9C6635) else Color(0xFF7A4B22), Offset(x, top + trackH * 0.55f), Size(tile, trackH * 0.45f))
                        }
                    }
                }
                // Glowing Golden Orb Thumb
                val orbR = 9.dp.toPx()
                val orbX = fillW.coerceIn(orbR, (size.width - orbR).coerceAtLeast(orbR))
                drawCircle(Color(0x44FFE07D), orbR * 1.4f, Offset(orbX, cy))
                drawCircle(pal.frameShadow, orbR, Offset(orbX, cy))
                drawCircle(pal.framePrimary, orbR * 0.85f, Offset(orbX, cy))
                drawCircle(pal.frameHighlight, orbR * 0.62f, Offset(orbX - 1.dp.toPx(), cy - 1.dp.toPx()))
                drawCircle(Color.White, orbR * 0.25f, Offset(orbX - 3.dp.toPx(), cy - 3.dp.toPx()))
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(formatPixelTime(positionMs), color = pal.textBright, fontFamily = PixelArcadeFont, fontSize = 11.sp)
            Text(formatPixelTime(durationMs), color = pal.textBright, fontFamily = PixelArcadeFont, fontSize = 11.sp)
        }
    }
}

@Composable
private fun PixelTransportControlDeck(
    isPlaying: Boolean,
    shuffleEnabled: Boolean,
    repeatOneEnabled: Boolean,
    beatPhase: Float,
    bassEnergy: Float,
    reducedMotion: Boolean,
    pal: PixelPalette,
    assets: PixelPlatformerAssetPack,
    onShuffle: () -> Unit,
    onPrev: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onRepeat: () -> Unit
) {
    val bouncePx = if (isPlaying && !reducedMotion) -abs(sin(beatPhase * PI.toFloat())) * 3.5f else 0f
    val playScale = if (isPlaying && !reducedMotion) 1f + bassEnergy * 0.055f else 1f

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFF23446B), pal.panelBg)))
            .border(2.5.dp, pal.framePrimary, RoundedCornerShape(8.dp))
            .padding(horizontal = 7.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        PixelAssetTransportButton(
            bitmap = assets.btnShuffle,
            label = "SHUFFLE",
            active = shuffleEnabled,
            isPrimary = false,
            bounceY = bouncePx,
            scale = 1f,
            showPauseOverlay = false,
            pal = pal,
            onClick = onShuffle,
            modifier = Modifier.weight(1f)
        )
        PixelAssetTransportButton(
            bitmap = assets.btnPrev,
            label = "PREV",
            active = false,
            isPrimary = false,
            bounceY = bouncePx,
            scale = 1f,
            showPauseOverlay = false,
            pal = pal,
            onClick = onPrev,
            modifier = Modifier.weight(1f)
        )
        PixelAssetTransportButton(
            bitmap = assets.btnPlay,
            label = if (isPlaying) "PAUSE" else "PLAY",
            active = true,
            isPrimary = true,
            bounceY = bouncePx * 0.8f,
            scale = playScale,
            showPauseOverlay = isPlaying,
            pal = pal,
            onClick = onPlayPause,
            modifier = Modifier.weight(1.28f)
        )
        PixelAssetTransportButton(
            bitmap = assets.btnNext,
            label = "NEXT",
            active = false,
            isPrimary = false,
            bounceY = bouncePx,
            scale = 1f,
            showPauseOverlay = false,
            pal = pal,
            onClick = onNext,
            modifier = Modifier.weight(1f)
        )
        PixelAssetTransportButton(
            bitmap = assets.btnRepeat,
            label = "REPEAT",
            active = repeatOneEnabled,
            isPrimary = false,
            bounceY = bouncePx,
            scale = 1f,
            showPauseOverlay = false,
            pal = pal,
            onClick = onRepeat,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun PixelAssetTransportButton(
    bitmap: androidx.compose.ui.graphics.ImageBitmap?,
    label: String,
    active: Boolean,
    isPrimary: Boolean,
    bounceY: Float,
    scale: Float,
    showPauseOverlay: Boolean,
    pal: PixelPalette,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.clickable { onClick() },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (isPrimary) 64.dp else 54.dp)
                .graphicsLayer(translationY = bounceY, scaleX = scale, scaleY = scale)
                .clip(RoundedCornerShape(6.dp))
                .background(if (active || isPrimary) pal.framePrimary else pal.panelBgDeep)
                .border(
                    width = if (isPrimary || active) 2.2.dp else 1.8.dp,
                    color = if (isPrimary || active) pal.frameHighlight else pal.framePrimary,
                    shape = RoundedCornerShape(6.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap,
                    contentDescription = label,
                    contentScale = ContentScale.Crop,
                    filterQuality = FilterQuality.None,
                    modifier = Modifier.fillMaxSize()
                )
            }
            if (showPauseOverlay) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(3.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(Color(0xCC112238))
                        .border(1.dp, pal.frameHighlight, RoundedCornerShape(3.dp))
                        .padding(horizontal = 4.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = "⏸",
                        color = pal.frameHighlight,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Black
                    )
                }
            }
        }
        Text(
            text = label,
            color = if (active || isPrimary) pal.frameHighlight else pal.textBright,
            fontFamily = PixelArcadeFont,
            fontWeight = FontWeight.Black,
            fontSize = 8.sp,
            maxLines = 1
        )
    }
}

@Composable
private fun PixelBottomNavDock(
    activeRoute: PixelDeckRoute,
    pal: PixelPalette,
    assets: PixelPlatformerAssetPack,
    onSelectRoute: (PixelDeckRoute) -> Unit
) {
    val tabs = listOf(
        Triple(PixelDeckRoute.LIBRARY, assets.dockLibrary, "LIBRARY"),
        Triple(PixelDeckRoute.PLAYLIST, assets.dockPlaylist, "PLAYLIST"),
        Triple(PixelDeckRoute.FX_EQ, assets.dockFxEq, "FX/EQ"),
        Triple(PixelDeckRoute.SETTINGS, assets.dockSettings, "SETTINGS")
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        tabs.forEach { (route, iconBmp, label) ->
            val selected = activeRoute == route
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(58.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(
                        if (selected) Brush.verticalGradient(listOf(pal.frameHighlight, pal.framePrimary))
                        else Brush.verticalGradient(listOf(Color(0xFF284A73), pal.panelBg))
                    )
                    .border(
                        width = 2.dp,
                        color = if (selected) Color.White else pal.framePrimary,
                        shape = RoundedCornerShape(6.dp)
                    )
                    .clickable { onSelectRoute(route) },
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    if (iconBmp != null) {
                        Image(
                            bitmap = iconBmp,
                            contentDescription = label,
                            contentScale = ContentScale.Fit,
                            filterQuality = FilterQuality.None,
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(4.dp))
                        )
                    }
                    Text(
                        text = label,
                        color = if (selected) Color(0xFF3A1E04) else pal.frameHighlight,
                        fontFamily = PixelArcadeFont,
                        fontWeight = FontWeight.Black,
                        fontSize = 8.sp,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

// ============================================================================
// EMBEDDED 16-BIT MENU PANELS (PHASE 2 — FULL-FIDELITY 02..05 CONCEPT ART)
// ============================================================================

@Composable
internal fun PixelStonePanelFrame(
    pal: PixelPalette,
    modifier: Modifier = Modifier,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(pal.stageFrame)
            .border(2.dp, pal.stageFrameDark, RoundedCornerShape(8.dp))
            .padding(5.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(5.dp))
                .background(pal.panelBg)
                .border(2.dp, pal.frameShadow, RoundedCornerShape(5.dp))
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            content = content
        )
    }
}

@Composable
private fun PixelEmbeddedLibraryPanel(
    indexedTracks: List<Pair<Int, Track>>,
    currentIndex: Int,
    bpm: Int,
    playlistListState: LazyListState,
    pal: PixelPalette,
    onPlayTrack: (Int) -> Unit,
    onToggleFavorite: (Track) -> Unit,
    onAddAudio: () -> Unit,
    onScanDevice: () -> Unit,
    modifier: Modifier = Modifier
) {
    var activeFilter by remember { mutableStateOf(PixelLibraryFilter.ALL) }
    var burstTrackHash by remember { mutableStateOf<String?>(null) }
    var burstProgress by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(burstTrackHash) {
        if (burstTrackHash != null) {
            val start = System.nanoTime()
            while (true) {
                var done = false
                withFrameNanos { now ->
                    val elapsed = (now - start) / 1_000_000_000f
                    burstProgress = (elapsed / 0.36f).coerceIn(0f, 1f)
                    if (elapsed >= 0.36f) done = true
                }
                if (done) break
            }
            burstTrackHash = null
            burstProgress = 0f
        }
    }

    val filtered = remember(indexedTracks, activeFilter) {
        PixelPlatformerPanelLogic.filterTracks(indexedTracks, activeFilter)
    }

    PixelStonePanelFrame(pal = pal, modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "LIBRARY",
                color = pal.frameHighlight,
                fontFamily = PixelArcadeFont,
                fontWeight = FontWeight.Black,
                fontSize = 17.sp
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                PixelRailChip("SCAN", pal, onScanDevice)
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(5.dp))
                        .background(Brush.verticalGradient(listOf(pal.frameHighlight, pal.framePrimary)))
                        .border(2.dp, Color.White, RoundedCornerShape(5.dp))
                        .clickable { onAddAudio() }
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = "+ ADD AUDIO",
                        color = Color(0xFF3A1E04),
                        fontFamily = PixelArcadeFont,
                        fontWeight = FontWeight.Black,
                        fontSize = 11.sp
                    )
                }
            }
        }

        // ALL | FAVORITES | LOCAL segmented filter bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            PixelLibraryFilter.entries.forEach { filter ->
                val selected = activeFilter == filter
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(34.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(
                            if (selected) Brush.verticalGradient(listOf(pal.frameHighlight, pal.framePrimary))
                            else Brush.verticalGradient(listOf(Color(0xFF284A73), pal.panelBgDeep))
                        )
                        .border(
                            width = 2.dp,
                            color = if (selected) Color.White else pal.framePrimary.copy(alpha = 0.7f),
                            shape = RoundedCornerShape(5.dp)
                        )
                        .clickable { activeFilter = filter },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = filter.label,
                        color = if (selected) Color(0xFF3A1E04) else pal.textBright,
                        fontFamily = PixelArcadeFont,
                        fontWeight = FontWeight.Black,
                        fontSize = 11.sp
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxWidth().weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (activeFilter == PixelLibraryFilter.FAVORITES) {
                        "NO FAVORITES YET\nTAP ★ ON ANY TRACK TO STAR IT"
                    } else {
                        "NO TRACKS LOADED\nTAP + ADD AUDIO OR SCAN"
                    },
                    color = pal.frameHighlight.copy(alpha = 0.85f),
                    fontFamily = PixelArcadeFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center
                )
            }
        } else {
            LazyColumn(
                state = playlistListState,
                verticalArrangement = Arrangement.spacedBy(7.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(filtered, key = { "${it.first}_${it.second.sha256}" }) { (idx, track) ->
                    val active = idx == currentIndex
                    val showBurst = burstTrackHash == track.sha256 && burstProgress > 0f
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(6.dp))
                            .background(
                                if (active) Brush.verticalGradient(listOf(pal.frameHighlight, pal.framePrimary))
                                else Brush.verticalGradient(listOf(Color(0xFF213F63), pal.panelBgDeep))
                            )
                            .border(
                                width = 2.dp,
                                color = if (active) Color.White else pal.framePrimary,
                                shape = RoundedCornerShape(6.dp)
                            )
                            .clickable { onPlayTrack(idx) }
                            .padding(horizontal = 9.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "♫",
                            color = if (active) Color(0xFF422204) else pal.frameHighlight,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Black
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "%02d %s".format(idx + 1, track.title.uppercase()),
                                color = if (active) Color(0xFF2B1603) else pal.textBright,
                                fontFamily = PixelArcadeFont,
                                fontWeight = FontWeight.Black,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(if (active) Color(0xFF8E6334) else pal.panelBg)
                                        .border(1.dp, pal.frameHighlight.copy(alpha = 0.7f), RoundedCornerShape(3.dp))
                                        .padding(horizontal = 4.dp, vertical = 1.dp)
                                ) {
                                    Text(
                                        text = if (track.isStream) "LIVE" else "$bpm BPM",
                                        color = pal.frameHighlight,
                                        fontFamily = PixelArcadeFont,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 9.sp
                                    )
                                }
                                Text(
                                    text = "◷ ${formatPixelTime(track.durationMs)}",
                                    color = if (active) Color(0xFF422204) else Color(0xFFCBD5E1),
                                    fontFamily = PixelArcadeFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp
                                )
                            }
                        }

                        // Interactive Gold Star Favorite button with 6-pixel sparkle burst
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(5.dp))
                                .background(
                                    if (track.isFavorite) Brush.verticalGradient(listOf(pal.frameHighlight, pal.framePrimary))
                                    else Brush.verticalGradient(listOf(Color(0xFF1F3B5C), pal.panelBgDeep))
                                )
                                .border(
                                    width = 1.8.dp,
                                    color = if (track.isFavorite) Color.White else pal.framePrimary.copy(alpha = 0.65f),
                                    shape = RoundedCornerShape(5.dp)
                                )
                                .clickable {
                                    if (!track.isFavorite) burstTrackHash = track.sha256
                                    onToggleFavorite(track)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (showBurst) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val cx = size.width * 0.5f
                                    val cy = size.height * 0.5f
                                    val r = (size.minDimension * 0.44f) * burstProgress
                                    val alpha = (1f - burstProgress).coerceIn(0f, 1f)
                                    for (k in 0 until 6) {
                                        val ang = (k * 60.0) * PI / 180.0
                                        val px = cx + (cos(ang) * r).toFloat()
                                        val py = cy + (sin(ang) * r).toFloat()
                                        drawRect(
                                            color = Color(0xFFFFF7B2).copy(alpha = alpha),
                                            topLeft = Offset(px - 2f, py - 2f),
                                            size = Size(4f, 4f)
                                        )
                                    }
                                }
                            }
                            Text(
                                text = if (track.isFavorite) "★" else "☆",
                                color = if (track.isFavorite) Color(0xFF422204) else Color(0xFF94A3B8),
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Black
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PixelEmbeddedPlaylistPanel(
    activeTrack: Track?,
    indexedTracks: List<Pair<Int, Track>>,
    currentIndex: Int,
    shuffleEnabled: Boolean,
    liveBands: List<Float>,
    pal: PixelPalette,
    onShuffle: () -> Unit,
    onManagePlaylists: () -> Unit,
    onPlayTrack: (Int) -> Unit,
    onMoveTrackUp: (Int) -> Unit,
    onMoveTrackDown: (Int) -> Unit,
    onRemoveTrack: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    PixelStonePanelFrame(pal = pal, modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "PLAYLIST",
                color = pal.frameHighlight,
                fontFamily = PixelArcadeFont,
                fontWeight = FontWeight.Black,
                fontSize = 17.sp
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(5.dp))
                        .background(
                            if (shuffleEnabled) Brush.verticalGradient(listOf(pal.frameHighlight, pal.framePrimary))
                            else Brush.verticalGradient(listOf(Color(0xFF284A73), pal.panelBgDeep))
                        )
                        .border(1.8.dp, if (shuffleEnabled) Color.White else pal.framePrimary, RoundedCornerShape(5.dp))
                        .clickable { onShuffle() }
                        .padding(horizontal = 9.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = "SHUFFLE",
                        color = if (shuffleEnabled) Color(0xFF3A1E04) else pal.frameHighlight,
                        fontFamily = PixelArcadeFont,
                        fontWeight = FontWeight.Black,
                        fontSize = 10.sp
                    )
                }
                PixelRailChip("LISTS", pal, onManagePlaylists)
            }
        }

        // NOW PLAYING gold glowing card + live 7-bar animated emerald pixel mini-EQ
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(6.dp))
                .background(Brush.verticalGradient(listOf(pal.frameHighlight, pal.framePrimary)))
                .border(2.dp, Color.White, RoundedCornerShape(6.dp))
                .padding(horizontal = 10.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "NOW PLAYING",
                    color = Color(0xFF422204),
                    fontFamily = PixelArcadeFont,
                    fontWeight = FontWeight.Black,
                    fontSize = 11.sp
                )
                Canvas(modifier = Modifier.width(64.dp).height(18.dp)) {
                    val bars = 7
                    val step = size.width / bars
                    val bw = step * 0.68f
                    for (i in 0 until bars) {
                        val lvl = liveBands.getOrElse(i * 2) { 0.25f }.coerceIn(0.15f, 1f)
                        val bh = size.height * lvl
                        drawRect(
                            color = Color(0xFF14532D),
                            topLeft = Offset(i * step + 1f, size.height - bh + 1f),
                            size = Size(bw, bh)
                        )
                        drawRect(
                            color = Color(0xFF4ADE80),
                            topLeft = Offset(i * step, size.height - bh),
                            size = Size(bw, bh)
                        )
                    }
                }
            }
            Text(
                text = if (activeTrack != null) {
                    "%02d %s - %s".format(
                        (currentIndex + 1).coerceAtLeast(1),
                        activeTrack.title.uppercase(),
                        formatPixelTime(activeTrack.durationMs)
                    )
                } else {
                    "NO TRACK LOADED"
                },
                color = Color(0xFF2B1603),
                fontFamily = PixelArcadeFont,
                fontWeight = FontWeight.Black,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        // —✦ UP NEXT ✦— decorative banner
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(4.dp))
                .background(pal.panelBgDeep)
                .border(1.5.dp, pal.framePrimary.copy(alpha = 0.8f), RoundedCornerShape(4.dp))
                .padding(vertical = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "—✦ UP NEXT ✦—",
                color = pal.frameHighlight,
                fontFamily = PixelArcadeFont,
                fontWeight = FontWeight.Black,
                fontSize = 11.sp
            )
        }

        // Reorderable UP NEXT rows with ▲/▼ handles + beveled crimson X remove button
        val upNext = remember(indexedTracks, currentIndex) {
            indexedTracks.filter { it.first != currentIndex }
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
            items(upNext, key = { "${it.first}_${it.second.sha256}" }) { (idx, track) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(6.dp))
                        .background(pal.panelBgDeep)
                        .border(1.8.dp, pal.framePrimary, RoundedCornerShape(6.dp))
                        .clickable { onPlayTrack(idx) }
                        .padding(horizontal = 8.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(1.dp)
                    ) {
                        Text(
                            text = "▲",
                            color = pal.frameHighlight,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Black,
                            modifier = Modifier
                                .clip(RoundedCornerShape(3.dp))
                                .clickable { onMoveTrackUp(idx) }
                                .padding(horizontal = 4.dp, vertical = 1.dp)
                        )
                        Text(
                            text = "▼",
                            color = pal.frameHighlight.copy(alpha = 0.85f),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Black,
                            modifier = Modifier
                                .clip(RoundedCornerShape(3.dp))
                                .clickable { onMoveTrackDown(idx) }
                                .padding(horizontal = 4.dp, vertical = 1.dp)
                        )
                    }
                    Text(
                        text = "%02d %s".format(idx + 1, track.title.uppercase()),
                        color = pal.textBright,
                        fontFamily = PixelArcadeFont,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = formatPixelTime(track.durationMs),
                        color = Color(0xFF94A3B8),
                        fontFamily = PixelArcadeFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp
                    )
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(Brush.verticalGradient(listOf(Color(0xFFEF4444), pal.accentDanger)))
                            .border(1.5.dp, Color(0xFFFCA5A5), RoundedCornerShape(4.dp))
                            .clickable { onRemoveTrack(idx) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "✕",
                            color = Color.White,
                            fontWeight = FontWeight.Black,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PixelEmbeddedFxEqPanel(
    liveBands: List<Float>,
    animPhase: Float,
    visMode: PixelVisMode,
    eqEnabled: Boolean,
    eqPresetName: String,
    eqBandLabels: List<String>,
    eqBandLevels: List<Float>,
    pal: PixelPalette,
    onCycleVisMode: () -> Unit,
    onExpandVis: () -> Unit,
    onToggleEq: () -> Unit,
    onApplyPixelPreset: (PixelEqPreset) -> Unit,
    onCycleHostPreset: () -> Unit,
    onEqBandChange: (Int, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val peaks = remember { mutableStateListOf<Float>().apply { repeat(12) { add(0.15f) } } }
    LaunchedEffect(liveBands.toList()) {
        for (i in 0 until 12) {
            val v = liveBands.getOrElse(i) { 0.1f }.coerceIn(0.08f, 1f)
            if (v >= peaks[i]) peaks[i] = v else peaks[i] = (peaks[i] - 0.025f).coerceAtLeast(v)
        }
    }
    val matchedPreset = remember(eqBandLevels) {
        PixelPlatformerPanelLogic.detectMatchingEqPreset(eqBandLevels)
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // TOP: Stone-and-wood riveted VISUALIZER frame (matching 04_fxeq)
        PixelStonePanelFrame(pal = pal, modifier = Modifier.fillMaxWidth().height(178.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "VISUALIZER",
                    color = pal.frameHighlight,
                    fontFamily = PixelArcadeFont,
                    fontWeight = FontWeight.Black,
                    fontSize = 15.sp
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PixelRailChip("MODE: ${visMode.label}", pal, onCycleVisMode)
                    PixelRailChip("⤢", pal, onExpandVis)
                }
            }
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(5.dp))
                    .background(pal.panelBgDeep)
                    .clickable { onExpandVis() }
            ) {
                val grassH = 16.dp.toPx()
                val visH = (size.height - grassH).coerceAtLeast(24f)

                val stars = listOf(0.12f to 0.18f, 0.34f to 0.10f, 0.62f to 0.22f, 0.84f to 0.14f, 0.50f to 0.30f)
                stars.forEach { (sx, sy) ->
                    drawRect(Color(0xFFE0F2FE), Offset(size.width * sx, visH * sy), Size(3f, 3f))
                }

                when (visMode) {
                    PixelVisMode.BARS -> {
                        val cols = 12
                        val pitch = size.width / cols
                        val bw = pitch * 0.72f
                        val segCount = 14
                        val segH = visH / (segCount + 1)
                        for (i in 0 until cols) {
                            val lvl = liveBands.getOrElse(i) { 0.12f }.coerceIn(0.08f, 1f)
                            val segs = (lvl * segCount).roundToInt().coerceIn(1, segCount)
                            val x = i * pitch + (pitch - bw) * 0.5f
                            for (s in 0 until segs) {
                                val col = when {
                                    s >= 10 -> Color(0xFFE843B8)
                                    s >= 5 -> pal.frameHighlight
                                    else -> pal.accentToggleOn
                                }
                                drawRect(
                                    color = col,
                                    topLeft = Offset(x, visH - (s + 1) * segH),
                                    size = Size(bw, segH * 0.76f)
                                )
                            }
                            val peakSeg = (peaks[i] * segCount).roundToInt().coerceIn(segs, segCount)
                            drawRect(
                                color = Color(0xFFFF55D8),
                                topLeft = Offset(x, (visH - (peakSeg + 1) * segH).coerceAtLeast(2f)),
                                size = Size(bw, segH * 0.68f)
                            )
                        }
                    }

                    PixelVisMode.WAVE -> {
                        val steps = 36
                        val dx = size.width / steps
                        for (s in 0 until steps) {
                            val t = s.toFloat() / steps
                            val band = liveBands.getOrElse((t * 11).toInt()) { 0.25f }
                            val y1 = visH * 0.52f + sin(t * 12f + animPhase * 1.4f) * visH * 0.34f * (0.4f + band)
                            val y2 = visH * 0.52f + cos(t * 9f - animPhase * 1.1f) * visH * 0.28f * (0.35f + band)
                            drawRect(Color(0xFF38BDF8), Offset(s * dx, y1), Size(dx * 0.85f, 5f))
                            drawRect(Color(0xFFF472B6), Offset(s * dx, y2), Size(dx * 0.85f, 5f))
                        }
                    }

                    PixelVisMode.TUBES -> {
                        val pipes = 6
                        val pitch = size.width / pipes
                        val pw = pitch * 0.62f
                        for (i in 0 until pipes) {
                            val lvl = liveBands.getOrElse(i * 2) { 0.15f }.coerceIn(0.15f, 1f)
                            val ph = (visH * 0.82f * lvl).coerceAtLeast(18f)
                            val x = i * pitch + (pitch - pw) * 0.5f
                            val y = visH - ph
                            drawRect(Color(0xFF1F7A2E), Offset(x, y + 8f), Size(pw, ph - 8f))
                            drawRect(Color(0xFF47B84F), Offset(x + 3f, y + 8f), Size(pw * 0.55f, ph - 8f))
                            drawRect(Color(0xFF2FA33D), Offset(x - 3f, y), Size(pw + 6f, 9f))
                            drawRect(Color(0xFF86EFAC), Offset(x, y + 2f), Size(pw * 0.4f, 4f))
                        }
                    }
                }

                // Checkered emerald grass strip at bottom of visualizer
                val tile = 8.dp.toPx()
                val cols = (size.width / tile).toInt() + 1
                for (c in 0 until cols) {
                    val x = c * tile
                    drawRect(if (c % 2 == 0) Color(0xFF56C94F) else Color(0xFF3CA33B), Offset(x, visH), Size(tile, grassH * 0.5f))
                    drawRect(if (c % 2 == 0) Color(0xFF267D2C) else Color(0xFF1B5E20), Offset(x, visH + grassH * 0.5f), Size(tile, grassH * 0.5f))
                }
            }
        }

        // BOTTOM: Riveted Navy 5-BAND EQ panel (matching 04_fxeq)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(8.dp))
                .background(pal.panelBg)
                .border(2.5.dp, pal.framePrimary, RoundedCornerShape(8.dp))
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "5-BAND EQ",
                    color = pal.frameHighlight,
                    fontFamily = PixelArcadeFont,
                    fontWeight = FontWeight.Black,
                    fontSize = 15.sp
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PixelRailChip(if (eqEnabled) "EQ: ON" else "EQ: OFF", pal, onToggleEq)
                    PixelRailChip(eqPresetName.uppercase().take(8), pal, onCycleHostPreset)
                }
            }

            // 5 Vertical Golden-Orb Faders with dual-side tick marks
            Row(
                modifier = Modifier.fillMaxWidth().weight(1f),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                val labels = listOf("60", "230", "910", "3.6K", "14K")
                for (i in 0 until 5) {
                    val lvl = eqBandLevels.getOrElse(i) { 0f }.coerceIn(-1f, 1f)
                    Column(
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        DeckVerticalEqFaderBox(
                            bandIndex = i,
                            eqEnabled = eqEnabled,
                            onToggleEqEnabled = onToggleEq,
                            onEqBandChange = onEqBandChange,
                            modifier = Modifier.weight(1f).fillMaxWidth()
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val cx = size.width * 0.5f
                                val pad = 12.dp.toPx()
                                val th = (size.height - pad * 2f).coerceAtLeast(16f)
                                val ty = pad + (1f - (lvl + 1f) * 0.5f) * th

                                for (t in 0..8) {
                                    val y = pad + (t / 8f) * th
                                    val tw = if (t == 4) 7.dp.toPx() else 4.dp.toPx()
                                    drawLine(Color(0xFF64748B), Offset(cx - 12.dp.toPx(), y), Offset(cx - 12.dp.toPx() + tw, y), 1.5f)
                                    drawLine(Color(0xFF64748B), Offset(cx + 12.dp.toPx() - tw, y), Offset(cx + 12.dp.toPx(), y), 1.5f)
                                }
                                drawRoundRect(
                                    color = pal.panelBgDeep,
                                    topLeft = Offset(cx - 3.5.dp.toPx(), pad),
                                    size = Size(7.dp.toPx(), th),
                                    cornerRadius = CornerRadius(3.5.dp.toPx(), 3.5.dp.toPx())
                                )
                                drawCircle(pal.frameShadow, 11.dp.toPx(), Offset(cx, ty))
                                drawCircle(pal.framePrimary, 9.5.dp.toPx(), Offset(cx, ty))
                                drawCircle(pal.frameHighlight, 7.dp.toPx(), Offset(cx - 1.dp.toPx(), ty - 1.dp.toPx()))
                                drawCircle(Color.White, 2.5.dp.toPx(), Offset(cx - 3.dp.toPx(), ty - 3.dp.toPx()))
                            }
                        }
                        Text(
                            text = eqBandLabels.getOrElse(i) { labels[i] },
                            color = pal.textBright,
                            fontFamily = PixelArcadeFont,
                            fontWeight = FontWeight.Black,
                            fontSize = 11.sp
                        )
                    }
                }
            }

            // 4-Button Preset Bar: FLAT | BASS | CHIP | VOCAL
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                PixelEqPreset.entries.forEach { preset ->
                    val active = matchedPreset == preset
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(34.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(
                                if (active) Brush.verticalGradient(listOf(pal.frameHighlight, pal.framePrimary))
                                else Brush.verticalGradient(listOf(Color(0xFF284A73), pal.panelBgDeep))
                            )
                            .border(
                                width = 2.dp,
                                color = if (active) Color.White else pal.framePrimary,
                                shape = RoundedCornerShape(5.dp)
                            )
                            .clickable { onApplyPixelPreset(preset) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = preset.label,
                            color = if (active) Color(0xFF3A1E04) else pal.frameHighlight,
                            fontFamily = PixelArcadeFont,
                            fontWeight = FontWeight.Black,
                            fontSize = 11.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PixelEmbeddedSettingsPanel(
    settings: PixelPlatformerSettings,
    pal: PixelPalette,
    onSettingsChange: (PixelPlatformerSettings) -> Unit,
    onPreviewSfxVolume: (Float) -> Unit,
    onCycleActiveTheme: (Int) -> Unit,
    onOpenThemeEditor: () -> Unit,
    onOpenHostPrefs: () -> Unit,
    modifier: Modifier = Modifier
) {
    PixelStonePanelFrame(pal = pal, modifier = modifier) {
        Text(
            text = "—< SETTINGS >—",
            color = pal.frameHighlight,
            fontFamily = PixelArcadeFont,
            fontWeight = FontWeight.Black,
            fontSize = 17.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )

        // Row 1: ACTIVE THEME live bidirectional carousel (ONLY place theme title appears!)
        PixelSettingRow("🎨 ACTIVE THEME", pal) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PixelCarouselArrow("<", pal) { onCycleActiveTheme(-1) }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(pal.panelBg)
                        .border(1.5.dp, pal.framePrimary, RoundedCornerShape(4.dp))
                        .clickable { onOpenHostPrefs() }
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "16-BIT PLATFORMER",
                        color = pal.frameHighlight,
                        fontFamily = PixelArcadeFont,
                        fontWeight = FontWeight.Black,
                        fontSize = 9.sp,
                        maxLines = 1
                    )
                }
                PixelCarouselArrow(">", pal) { onCycleActiveTheme(+1) }
            }
        }

        // Row 2: UI SOUND FX toggle + interactive 7-bar step meter & golden orb volume slider
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(6.dp))
                .background(pal.panelBgDeep)
                .border(1.5.dp, pal.framePrimary.copy(alpha = 0.7f), RoundedCornerShape(6.dp))
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "🔊 UI SOUND FX",
                    color = pal.frameHighlight,
                    fontFamily = PixelArcadeFont,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 11.sp
                )
                PixelTogglePill(settings.uiSfxEnabled, pal) {
                    onSettingsChange(settings.copy(uiSfxEnabled = !settings.uiSfxEnabled))
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(28.dp)
                    .pointerInput(settings) {
                        detectTapGestures { pos ->
                            val v = (pos.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                            onSettingsChange(settings.copy(uiSfxVolume = v))
                            onPreviewSfxVolume(v)
                        }
                    }
                    .pointerInput(settings) {
                        detectHorizontalDragGestures(
                            onDragEnd = { onPreviewSfxVolume(settings.uiSfxVolume) }
                        ) { change, _ ->
                            val v = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                            onSettingsChange(settings.copy(uiSfxVolume = v))
                        }
                    }
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val bars = 7
                    val step = size.width / bars
                    val bw = step * 0.65f
                    val activeBars = (settings.uiSfxVolume * bars).roundToInt()
                    for (i in 0 until bars) {
                        val hFrac = 0.25f + (i / (bars - 1f)) * 0.65f
                        val bh = size.height * 0.58f * hFrac
                        val filled = settings.uiSfxEnabled && i < activeBars
                        drawRect(
                            color = if (filled) pal.frameHighlight else Color(0xFF334155),
                            topLeft = Offset(i * step + (step - bw) * 0.5f, size.height * 0.60f - bh),
                            size = Size(bw, bh)
                        )
                    }
                    val trackY = size.height * 0.80f
                    drawLine(Color(0xFF334155), Offset(6f, trackY), Offset(size.width - 6f, trackY), 4f)
                    val orbX = 6f + (size.width - 12f) * settings.uiSfxVolume
                    drawLine(pal.framePrimary, Offset(6f, trackY), Offset(orbX, trackY), 4f)
                    drawCircle(pal.frameShadow, 6.dp.toPx(), Offset(orbX, trackY))
                    drawCircle(pal.frameHighlight, 4.5.dp.toPx(), Offset(orbX, trackY))
                }
            }
        }

        // Row 3: BEAT-SYNC (LOW | NORMAL | TURBO)
        PixelSettingRow("⏱ BEAT-SYNC", pal) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                PixelBeatSyncMode.entries.forEach { m ->
                    val active = settings.beatSyncMode == m
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(
                                if (active) Brush.verticalGradient(listOf(pal.frameHighlight, pal.framePrimary))
                                else Brush.verticalGradient(listOf(Color(0xFF284A73), pal.panelBg))
                            )
                            .border(1.5.dp, if (active) Color.White else pal.framePrimary, RoundedCornerShape(4.dp))
                            .clickable { onSettingsChange(settings.copy(beatSyncMode = m)) }
                            .padding(horizontal = 7.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = m.label,
                            color = if (active) Color(0xFF2B1603) else pal.textBright,
                            fontFamily = PixelArcadeFont,
                            fontWeight = FontWeight.Black,
                            fontSize = 9.sp
                        )
                    }
                }
            }
        }

        // Row 4: AUTO FLOWER POPS
        PixelSettingRow("🌺 AUTO FLOWER POPS", pal) {
            PixelTogglePill(settings.autoFlowerPops, pal) {
                onSettingsChange(settings.copy(autoFlowerPops = !settings.autoFlowerPops))
            }
        }

        // Row 5: REDUCED MOTION
        PixelSettingRow("⏩ REDUCED MOTION", pal) {
            PixelTogglePill(settings.reducedMotion, pal) {
                onSettingsChange(settings.copy(reducedMotion = !settings.reducedMotion))
            }
        }

        Spacer(modifier = Modifier.weight(1f))

        // Bottom CTA: OPEN THEME EDITOR (launches built-in Theme Paint Editor!)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(Brush.verticalGradient(listOf(pal.frameHighlight, pal.framePrimary)))
                .border(2.dp, Color.White, RoundedCornerShape(6.dp))
                .clickable { onOpenThemeEditor() },
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "🎨 OPEN THEME EDITOR",
                color = Color(0xFF3A1E04),
                fontFamily = PixelArcadeFont,
                fontWeight = FontWeight.Black,
                fontSize = 13.sp
            )
        }
    }
}

@Composable
private fun PixelCarouselArrow(
    symbol: String,
    pal: PixelPalette,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(26.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFF284A73), pal.panelBg)))
            .border(1.5.dp, pal.framePrimary, RoundedCornerShape(4.dp))
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = symbol,
            color = pal.frameHighlight,
            fontFamily = PixelArcadeFont,
            fontWeight = FontWeight.Black,
            fontSize = 12.sp
        )
    }
}

@Composable
private fun PixelSettingRow(
    label: String,
    pal: PixelPalette,
    trailing: @Composable () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .background(pal.panelBgDeep)
            .border(1.5.dp, pal.framePrimary.copy(alpha = 0.7f), RoundedCornerShape(6.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = pal.frameHighlight,
            fontFamily = PixelArcadeFont,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 11.sp
        )
        trailing()
    }
}

@Composable
private fun PixelTogglePill(
    enabled: Boolean,
    pal: PixelPalette,
    onToggle: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(5.dp))
            .background(if (enabled) pal.accentToggleOn else Color(0xFF283B52))
            .border(1.8.dp, if (enabled) Color(0xFFA7F3D0) else pal.framePrimary, RoundedCornerShape(5.dp))
            .clickable { onToggle() }
            .padding(horizontal = 12.dp, vertical = 4.dp)
    ) {
        Text(
            text = if (enabled) "ON" else "OFF",
            color = Color.White,
            fontFamily = PixelArcadeFont,
            fontWeight = FontWeight.Black,
            fontSize = 10.sp
        )
    }
}
