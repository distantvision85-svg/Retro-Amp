package com.retroamp.player.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.retroamp.player.data.BundledDeckLoader
import com.retroamp.player.data.InstalledRemotePack
import com.retroamp.player.data.RemotePlayerPackManager
import androidx.compose.ui.platform.LocalContext
import com.retroamp.player.data.CustomDeckLayoutConfig
import com.retroamp.player.data.CustomSpriteProfile
import com.retroamp.player.data.CustomSpriteStore
import com.retroamp.player.data.BlueprintV4Spec
import com.retroamp.player.data.DeckBlueprintSpec
import com.retroamp.player.data.DeckElementSlot
import com.retroamp.player.data.RemoteSkinLayout
import com.retroamp.player.data.SkinRect
import com.retroamp.player.data.Track
import com.retroamp.player.data.UltraAmpPrefs
import com.retroamp.player.data.toComposeColor
import com.retroamp.player.service.AudioVisAnalyzer
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private fun formatRemoteTime(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return "%02d:%02d".format(mins, secs)
}

/**
 * Universal Archetype-Driven + 1:1 HD Skin Backdrop Remote Player Deck Renderer.
 * Includes full Ultra-Amp feature parity (Pro 10-Band EQ/Preamp/Balance, Lyrics, Video,
 * Speed, Sleep Timer, Output Route/Auto-EQ, Vis Presets, Favorites, Stop, Mute, Sort, Update)
 * plus a 60fps Live Animation Engine (smiling/blinking/bouncing mascots, stereo VU meters,
 * floating sparkles/notes/hearts, and beat-reactive play halos).
 */
@Composable
fun RemotePlayerDeckPlayer(
    pack: InstalledRemotePack,
    tracks: List<Track>,
    indexedTracks: List<Pair<Int, Track>>,
    currentIndex: Int,
    selectedIndex: Int,
    isPlaying: Boolean,
    positionMs: Long,
    durationMs: Long,
    shuffleEnabled: Boolean,
    repeatOneEnabled: Boolean,
    volume: Float,
    eqEnabled: Boolean,
    eqPresetName: String = "FLAT",
    eqBandLabels: List<String> = listOf("31", "62", "125", "250", "500", "1k", "2k", "4k", "8k", "16k"),
    eqBandLevels: List<Float>,
    eqPreamp: Float = 0f,
    stereoBalance: Float = 0f,
    playbackSpeed: Float = 1f,
    sleepTimerMinutesRemaining: Int = 0,
    activeOutputRouteLabel: String = "SPK",
    autoOutputEqEnabled: Boolean = true,
    activeLyric: String? = null,
    readyUpdateTag: String? = null,
    showChat: Boolean,
    playlistListState: LazyListState,
    onSelectTrack: (Int) -> Unit,
    onPlayTrack: (Int) -> Unit,
    onPrev: () -> Unit,
    onPlayPause: () -> Unit,
    onStop: () -> Unit = {},
    onNext: () -> Unit,
    onSeek: (Long) -> Unit,
    onVolumeChange: (Float) -> Unit,
    onToggleMute: () -> Unit = {},
    onToggleShuffle: () -> Unit,
    onToggleRepeat: () -> Unit,
    onToggleEqEnabled: () -> Unit,
    onCycleEqPreset: () -> Unit = {},
    onResetEq: () -> Unit = {},
    onEqBandChange: (Int, Float) -> Unit,
    onEqPreampChange: (Float) -> Unit = {},
    onStereoBalanceChange: (Float) -> Unit = {},
    onSelectSpeed: (Float) -> Unit = {},
    onSetSleepTimer: (Int) -> Unit = {},
    onToggleAutoOutputEq: () -> Unit = {},
    onCycleVisPreset: () -> Unit = {},
    onOpenFullscreenVis: () -> Unit,
    onOpenFullscreenVideo: () -> Unit = {},
    onCyclePlaylistSort: () -> Unit = {},
    onToggleFavorite: (Track) -> Unit = {},
    onInstallReadyUpdate: () -> Unit = {},
    onOpenPrefs: () -> Unit,
    onToggleChat: () -> Unit,
    onAddFiles: () -> Unit,
    onOpenDeviceScanner: () -> Unit,
    onOpenUrlDialog: () -> Unit,
    onOpenPlaylistDialog: () -> Unit,
    onCloseApp: () -> Unit
) {
    val spec = pack.spec
    val pal = spec.palette
    val shellTop = pal.shellTop.toComposeColor()
    val shellMid = pal.shellMid.toComposeColor()
    val shellBottom = pal.shellBottom.toComposeColor()
    val borderColor = pal.borderAccent.toComposeColor()
    val primary = pal.primaryAccent.toComposeColor()
    val secondary = pal.secondaryAccent.toComposeColor()
    val screenBg = pal.screenBg.toComposeColor()
    val textPrimary = pal.textPrimary.toComposeColor()
    val textSecondary = pal.textSecondary.toComposeColor()

    val activeTrack = tracks.getOrNull(currentIndex)
    val safeDuration = durationMs.coerceAtLeast(1L)
    val progress = if (activeTrack?.isStream == true) 1f else (positionMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)

    // Load cached WebP asset bitmaps asynchronously on Dispatchers.IO
    var chassisBmp by remember(spec.slug) { mutableStateOf<ImageBitmap?>(null) }
    var crestBmp by remember(spec.slug) { mutableStateOf<ImageBitmap?>(null) }
    var mascotBmp by remember(spec.slug) { mutableStateOf<ImageBitmap?>(null) }
    var medallionBmp by remember(spec.slug) { mutableStateOf<ImageBitmap?>(null) }
    var leftBmp by remember(spec.slug) { mutableStateOf<ImageBitmap?>(null) }
    var rightBmp by remember(spec.slug) { mutableStateOf<ImageBitmap?>(null) }
    var nativeAssets by remember(spec.slug) { mutableStateOf<Map<String, ImageBitmap>>(emptyMap()) }

    LaunchedEffect(spec.slug, pack.localAssets) {
        chassisBmp = RemotePlayerPackManager.decodePackBitmap(pack.localAssets["chassis"])
        crestBmp = RemotePlayerPackManager.decodePackBitmap(pack.localAssets["crest"])
        mascotBmp = RemotePlayerPackManager.decodePackBitmap(pack.localAssets["mascot"])
        medallionBmp = RemotePlayerPackManager.decodePackBitmap(pack.localAssets["play_medallion"])
        leftBmp = RemotePlayerPackManager.decodePackBitmap(pack.localAssets["accent_left"])
        rightBmp = RemotePlayerPackManager.decodePackBitmap(pack.localAssets["accent_right"])
        val componentKeys = listOf(
            "btn_shuffle", "btn_prev", "btn_play", "btn_next", "btn_repeat", "btn_fav", "btn_stop",
            "btn_shuffle_pressed", "btn_prev_pressed", "btn_play_pressed", "btn_next_pressed", "btn_repeat_pressed",
            "btn_fav_pressed", "btn_stop_pressed",
            "eq_thumb", "seek_thumb", "vol_thumb"
        )
        val loaded = mutableMapOf<String, ImageBitmap>()
        componentKeys.forEach { k ->
            RemotePlayerPackManager.decodePackBitmap(pack.localAssets[k])?.let { loaded[k] = it }
        }
        nativeAssets = loaded
    }

    val liveBands = remember { mutableStateListOf<Float>().apply { repeat(16) { add(0.08f) } } }
    var vuLeft by remember { mutableFloatStateOf(0.12f) }
    var vuRight by remember { mutableFloatStateOf(0.12f) }
    var animPhase by remember { mutableFloatStateOf(0f) }

    // Ultra-Amp Full-Feature Dock + Pro EQ Modal + Lyrics + Sprite Creator state
    val context = LocalContext.current
    var showToolsDock by remember { mutableStateOf(false) }
    var showProEqModal by remember { mutableStateOf(false) }
    var showLyricsOverlay by remember { mutableStateOf(true) }
    var showSpriteCreator by remember { mutableStateOf(false) }
    var customMascotProfile by remember(spec.slug) {
        mutableStateOf(CustomSpriteStore.loadProfile(context, spec.slug, "mascot"))
    }
    var customDeckConfig by remember(spec.slug) {
        mutableStateOf(CustomSpriteStore.loadDeckConfig(context, spec.slug))
    }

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
                        val sm = (liveBands[i] * 0.35f + raw * 0.65f).coerceIn(0.06f, 1f)
                        liveBands[i] = sm
                        if (i < 8) lSum += sm else rSum += sm
                    }
                    vuLeft = vuLeft * 0.45f + ((lSum / 8f) * 1.35f).coerceIn(0.08f, 1f) * 0.55f
                    vuRight = vuRight * 0.45f + ((rSum / 8f) * 1.45f).coerceIn(0.08f, 1f) * 0.55f
                } else {
                    animPhase += 0.03f
                    for (i in 0 until 16) liveBands[i] = (liveBands[i] * 0.78f).coerceAtLeast(0.06f)
                    vuLeft = (vuLeft * 0.80f).coerceAtLeast(0.06f)
                    vuRight = (vuRight * 0.80f).coerceAtLeast(0.06f)
                }
                delay(40L)
            }
        }
    }

    val sharedToolsDock: @Composable () -> Unit = {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0xDD10121C))
                .border(1.dp, Brush.horizontalGradient(listOf(primary, secondary)), RoundedCornerShape(10.dp))
                .padding(horizontal = 6.dp, vertical = 4.dp)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            DockChip("🎛 PRO EQ", eqEnabled, primary) { showProEqModal = true }
            DockChip("🎨 STUDIO", customMascotProfile != null || customDeckConfig.elements.isNotEmpty(), secondary) {
                showToolsDock = false
                showSpriteCreator = true
            }
            DockChip("🎬 VIDEO", false, secondary) { onOpenFullscreenVideo() }
            DockChip("✨ VIS", false, primary) { onCycleVisPreset() }
            DockChip("🎤 LYRICS", showLyricsOverlay, secondary) { showLyricsOverlay = !showLyricsOverlay }
            val speedSteps = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
            DockChip("⚡ ${"%.2g".format(playbackSpeed)}x", playbackSpeed != 1f, primary) {
                val nextIdx = (speedSteps.indexOfFirst { kotlin.math.abs(it - playbackSpeed) < 0.05f } + 1) % speedSteps.size
                onSelectSpeed(speedSteps[nextIdx])
            }
            val sleepSteps = listOf(0, 15, 30, 45, 60)
            val sleepLbl = if (sleepTimerMinutesRemaining > 0) "🌙 ${sleepTimerMinutesRemaining}m" else "🌙 SLEEP"
            DockChip(sleepLbl, sleepTimerMinutesRemaining > 0, secondary) {
                val cur = sleepSteps.indexOfFirst { it >= sleepTimerMinutesRemaining }
                val next = sleepSteps[(cur + 1) % sleepSteps.size]
                onSetSleepTimer(next)
            }
            DockChip("🎧 $activeOutputRouteLabel", autoOutputEqEnabled, primary) { onToggleAutoOutputEq() }
            DockChip("⏹ STOP", false, secondary) { onStop() }
            DockChip("🔇 MUTE", volume <= 0.01f, primary) { onToggleMute() }
            DockChip("⇅ SORT", false, secondary) { onCyclePlaylistSort() }
            DockChip("✕", false, Color(0xFFFF6B8B)) { showToolsDock = false }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (spec.archetype == "BLUEPRINT_V4" || spec.blueprintV4 != null) {
            val v4Spec = spec.blueprintV4 ?: BlueprintV4Spec(
                chassisStyle = spec.blueprint?.chassisStyle ?: "DECLARATIVE_V4"
            )
            BlueprintV4PlayerDeck(
                pack = pack,
                blueprintV4 = v4Spec,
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
                activeLyric = if (showLyricsOverlay) activeLyric else null,
                readyUpdateTag = readyUpdateTag,
                showToolsDock = showToolsDock,
                showChat = showChat,
                communityEnabled = UltraAmpPrefs.getCommunityEnabled(context),
                inlineToolsDock = null,
                cutoutAssets = remember(spec.slug, mascotBmp, crestBmp, nativeAssets) {
                    buildMap {
                        putAll(BundledDeckLoader.loadBundledCutoutAssets(context, spec.slug))
                        mascotBmp?.let { put("mascot", it) }
                        crestBmp?.let { put("crest", it) }
                        putAll(nativeAssets)
                    }
                },
                playlistListState = playlistListState,
                onToggleToolsDock = { showToolsDock = !showToolsDock },
                onInstallReadyUpdate = onInstallReadyUpdate,
                onSelectTrack = onSelectTrack,
                onPlayTrack = onPlayTrack,
                onToggleFavorite = onToggleFavorite,
                onPrev = onPrev,
                onPlayPause = onPlayPause,
                onStop = onStop,
                onNext = onNext,
                onSeek = onSeek,
                onVolumeChange = onVolumeChange,
                onToggleMute = onToggleMute,
                onToggleShuffle = onToggleShuffle,
                onToggleRepeat = onToggleRepeat,
                onToggleEqEnabled = onToggleEqEnabled,
                onCycleEqPreset = onCycleEqPreset,
                onEqBandChange = onEqBandChange,
                onSelectSpeed = onSelectSpeed,
                onOpenFullscreenVis = onOpenFullscreenVis,
                onOpenProEq = { showProEqModal = true },
                onOpenPrefs = onOpenPrefs,
                onToggleChat = onToggleChat,
                onAddFiles = onAddFiles,
                onOpenDeviceScanner = onOpenDeviceScanner,
                onOpenUrlDialog = onOpenUrlDialog,
                onOpenPlaylistDialog = onOpenPlaylistDialog,
                onCloseApp = onCloseApp
            )
        } else {
        // NATIVE DECLARATIVE VECTOR DECK ENGINE (BLUEPRINT_V1 / BLUEPRINT_V2)
        val bpSpec = spec.blueprint ?: DeckBlueprintSpec()
        BlueprintV1PlayerDeck(
            pack = pack,
            blueprint = bpSpec,
            accentBitmap = null,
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
            eqBandLevels = eqBandLevels,
            liveBands = liveBands,
            vuLeft = vuLeft,
            vuRight = vuRight,
            animPhase = animPhase,
            activeLyric = if (showLyricsOverlay) activeLyric else null,
            readyUpdateTag = readyUpdateTag,
            showToolsDock = showToolsDock,
            showChat = showChat,
            communityEnabled = UltraAmpPrefs.getCommunityEnabled(context),
            inlineToolsDock = {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xDD10121C))
                        .border(1.dp, Brush.horizontalGradient(listOf(primary, secondary)), RoundedCornerShape(10.dp))
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    DockChip("🎛 PRO EQ", eqEnabled, primary) { showProEqModal = true }
                    DockChip("🎨 STUDIO", customMascotProfile != null || customDeckConfig.elements.isNotEmpty(), secondary) {
                        showToolsDock = false
                        showSpriteCreator = true
                    }
                    DockChip("🎬 VIDEO", false, secondary) { onOpenFullscreenVideo() }
                    DockChip("✨ VIS", false, primary) { onCycleVisPreset() }
                    DockChip("🎤 LYRICS", showLyricsOverlay, secondary) { showLyricsOverlay = !showLyricsOverlay }
                    val speedSteps = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
                    DockChip("⚡ ${"%.2g".format(playbackSpeed)}x", playbackSpeed != 1f, primary) {
                        val nextIdx = (speedSteps.indexOfFirst { kotlin.math.abs(it - playbackSpeed) < 0.05f } + 1) % speedSteps.size
                        onSelectSpeed(speedSteps[nextIdx])
                    }
                    val sleepSteps = listOf(0, 15, 30, 45, 60)
                    val sleepLbl = if (sleepTimerMinutesRemaining > 0) "🌙 ${sleepTimerMinutesRemaining}m" else "🌙 SLEEP"
                    DockChip(sleepLbl, sleepTimerMinutesRemaining > 0, secondary) {
                        val cur = sleepSteps.indexOfFirst { it >= sleepTimerMinutesRemaining }
                        val next = sleepSteps[(cur + 1) % sleepSteps.size]
                        onSetSleepTimer(next)
                    }
                    DockChip("🎧 $activeOutputRouteLabel", autoOutputEqEnabled, primary) { onToggleAutoOutputEq() }
                    DockChip("⏹ STOP", false, secondary) { onStop() }
                    DockChip("🔇 MUTE", volume <= 0.01f, primary) { onToggleMute() }
                    DockChip("⇅ SORT", false, secondary) { onCyclePlaylistSort() }
                    DockChip("✕", false, Color(0xFFFF6B8B)) { showToolsDock = false }
                }
            },
            playlistListState = playlistListState,
            onToggleToolsDock = { showToolsDock = !showToolsDock },
            onInstallReadyUpdate = onInstallReadyUpdate,
            onSelectTrack = onSelectTrack,
            onPlayTrack = onPlayTrack,
            onToggleFavorite = onToggleFavorite,
            onPrev = onPrev,
            onPlayPause = onPlayPause,
            onStop = onStop,
            onNext = onNext,
            onSeek = onSeek,
            onVolumeChange = onVolumeChange,
            onToggleMute = onToggleMute,
            onToggleShuffle = onToggleShuffle,
            onToggleRepeat = onToggleRepeat,
            onToggleEqEnabled = onToggleEqEnabled,
            onEqBandChange = onEqBandChange,
            eqPresetName = eqPresetName,
            playbackSpeed = playbackSpeed,
            onCycleEqPreset = onCycleEqPreset,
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
        }

        // DECK & SPRITE STUDIO MODAL (Tap-to-Edit Player, Hold-Drag Reposition, State 1/2 Buttons & 1:1 Sprites)
        if (showSpriteCreator) {
            SpriteCreatorDialog(
                deckSlug = spec.slug,
                deckTitle = spec.name,
                chassisBmp = chassisBmp,
                layout = spec.layout ?: RemoteSkinLayout.defaultLayout(),
                primary = primary,
                secondary = secondary,
                initialProfile = customMascotProfile,
                initialDeckConfig = customDeckConfig,
                onDismiss = { showSpriteCreator = false },
                onSaved = { savedSprite, savedDeck ->
                    customMascotProfile = savedSprite
                    customDeckConfig = savedDeck
                    showSpriteCreator = false
                },
                onResetDeck = {
                    customMascotProfile = null
                    customDeckConfig = CustomDeckLayoutConfig(deckSlug = spec.slug)
                    showSpriteCreator = false
                }
            )
        }

        // PRO 10-BAND EQ + PREAMP + STEREO BALANCE OVERLAY MODAL
        if (showProEqModal) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xCC07080F))
                    .systemBarsPadding()
                    .clickable { showProEqModal = false }
                    .padding(14.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color(0xFF141624))
                        .border(1.5.dp, Brush.linearGradient(listOf(primary, secondary)), RoundedCornerShape(18.dp))
                        .clickable(enabled = false) {}
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("ULTRA-AMP 10-BAND PRO EQ", color = primary, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            DockChip(if (eqEnabled) "ON" else "BYPASS", eqEnabled, primary) { onToggleEqEnabled() }
                            DockChip("PRESET: $eqPresetName", true, secondary) { onCycleEqPreset() }
                            DockChip("RESET", false, Color.LightGray) { onResetEq() }
                            DockChip("✕", false, Color(0xFFFF6B8B)) { showProEqModal = false }
                        }
                    }

                    // 10-band vertical faders
                    Row(modifier = Modifier.fillMaxWidth().height(130.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                        for (i in 0 until 10) {
                            val lvl = eqBandLevels.getOrElse(i) { 0f }
                            val lbl = eqBandLabels.getOrElse(i) { "${i + 1}" }
                            Column(modifier = Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                                DeckVerticalEqFaderBox(
                                    bandIndex = i,
                                    eqEnabled = eqEnabled,
                                    onToggleEqEnabled = onToggleEqEnabled,
                                    onEqBandChange = onEqBandChange,
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth()
                                ) {
                                    Canvas(modifier = Modifier.fillMaxSize()) {
                                        val cx = size.width / 2f
                                        val pad = 8f
                                        val h = (size.height - pad * 2f).coerceAtLeast(10f)
                                        val norm = ((lvl + 1f) / 2f).coerceIn(0f, 1f)
                                        val ty = pad + (1f - norm) * h
                                        drawLine(Color(0x33FFFFFF), Offset(cx, pad), Offset(cx, pad + h), strokeWidth = 4f, cap = StrokeCap.Round)
                                        drawLine(Brush.verticalGradient(listOf(primary, secondary)), Offset(cx, ty), Offset(cx, pad + h), strokeWidth = 4f, cap = StrokeCap.Round)
                                        drawCircle(primary, 6f, Offset(cx, ty))
                                        drawCircle(Color.White, 2.5f, Offset(cx, ty))
                                    }
                                }
                                Text(lbl, color = Color(0xFFB8C0D9), fontFamily = FontFamily.Monospace, fontSize = 7.sp, maxLines = 1)
                            }
                        }
                    }

                    // Preamp & Stereo Balance sliders
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("PREAMP: ${"%+.0f".format(eqPreamp * 12f)} dB", color = secondary, fontFamily = FontFamily.Monospace, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                            DeckHorizontalSliderBox(
                                onValueFractionChange = { frac -> onEqPreampChange((frac * 2f - 1f).coerceIn(-1f, 1f)) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(22.dp)
                            ) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val cy = size.height / 2f
                                    val tx = size.width * ((eqPreamp + 1f) / 2f).coerceIn(0f, 1f)
                                    drawLine(Color(0x33FFFFFF), Offset(4f, cy), Offset(size.width - 4f, cy), strokeWidth = 4f, cap = StrokeCap.Round)
                                    drawLine(primary, Offset(4f, cy), Offset(tx, cy), strokeWidth = 4f, cap = StrokeCap.Round)
                                    drawCircle(Color.White, 6f, Offset(tx, cy))
                                }
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            val balStr = when {
                                stereoBalance < -0.05f -> "L ${(-stereoBalance * 100).toInt()}%"
                                stereoBalance > 0.05f -> "R ${(stereoBalance * 100).toInt()}%"
                                else -> "CENTER"
                            }
                            Text("BALANCE: $balStr", color = secondary, fontFamily = FontFamily.Monospace, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                            DeckHorizontalSliderBox(
                                onValueFractionChange = { frac -> onStereoBalanceChange((frac * 2f - 1f).coerceIn(-1f, 1f)) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(22.dp)
                            ) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val cy = size.height / 2f
                                    val tx = size.width * ((stereoBalance + 1f) / 2f).coerceIn(0f, 1f)
                                    drawLine(Color(0x33FFFFFF), Offset(4f, cy), Offset(size.width - 4f, cy), strokeWidth = 4f, cap = StrokeCap.Round)
                                    drawLine(secondary, Offset(size.width / 2f, cy), Offset(tx, cy), strokeWidth = 4f, cap = StrokeCap.Round)
                                    drawCircle(Color.White, 6f, Offset(tx, cy))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DockChip(
    label: String,
    active: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (active) accent.copy(alpha = 0.28f) else Color(0x22FFFFFF))
            .border(1.dp, if (active) accent else Color(0x44FFFFFF), RoundedCornerShape(10.dp))
            .clickable { onClick() }
            .padding(horizontal = 8.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (active) Color.White else Color(0xFFDCE2F2),
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 8.5.sp,
            maxLines = 1
        )
    }
}

@Composable
private fun RemotePillButton(
    label: String,
    active: Boolean,
    accent: Color,
    textColor: Color,
    bg: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(if (active) accent.copy(alpha = 0.28f) else bg)
            .border(1.5.dp, if (active) accent else accent.copy(alpha = 0.45f), CircleShape)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = if (active) accent else textColor, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    }
}
