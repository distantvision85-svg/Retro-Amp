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
import com.retroamp.player.data.InstalledRemotePack
import com.retroamp.player.data.RemotePlayerPackManager
import androidx.compose.ui.platform.LocalContext
import com.retroamp.player.data.CustomDeckLayoutConfig
import com.retroamp.player.data.CustomSpriteProfile
import com.retroamp.player.data.CustomSpriteStore
import com.retroamp.player.data.DeckBlueprintSpec
import com.retroamp.player.data.DeckElementSlot
import com.retroamp.player.data.RemoteSkinLayout
import com.retroamp.player.data.SkinRect
import com.retroamp.player.data.Track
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

    Box(modifier = Modifier.fillMaxSize()) {
        // BLUEPRINT_V1 NATIVE DECLARATIVE VECTOR DECK ENGINE (ZERO RASTER CUTTING)
        val loadedChassis = chassisBmp
        if (spec.archetype == "BLUEPRINT_V1") {
            BlueprintV1PlayerDeck(
                pack = pack,
                blueprint = spec.blueprint ?: DeckBlueprintSpec(),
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
                onOpenFullscreenVis = onOpenFullscreenVis,
                onOpenPrefs = onOpenPrefs,
                onToggleChat = onToggleChat,
                onAddFiles = onAddFiles,
                onOpenDeviceScanner = onOpenDeviceScanner,
                onOpenUrlDialog = onOpenUrlDialog,
                onOpenPlaylistDialog = onOpenPlaylistDialog,
                onCloseApp = onCloseApp
            )
        } else if (spec.archetype == "SKIN_1TO1" && loadedChassis != null) {
            Skin1to1PlayerDeck(
                pack = pack,
                chassisBmp = loadedChassis,
                nativeAssets = nativeAssets,
                layout = spec.layout ?: RemoteSkinLayout.defaultLayout(),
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
                customMascotProfile = customMascotProfile,
                customDeckConfig = customDeckConfig,
                showToolsDock = showToolsDock,
                showChat = showChat,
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
        } else {
            // ARCHETYPE DECK FALLBACK / WAVE 1-2 REMOTE PACKS
            val panelCardBg = if (pal.lightMode) Color(0xCCFFFFFF) else Color(0x33FFFFFF).copy(alpha = 0.07f)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(shellBottom)
                    .systemBarsPadding()
                    .padding(6.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(24.dp))
                        .background(Brush.verticalGradient(listOf(shellTop, shellMid, shellBottom)))
                        .border(2.dp, Brush.linearGradient(listOf(borderColor, primary, secondary)), RoundedCornerShape(24.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            RemotePillButton("☰", false, primary, textPrimary, panelCardBg, onOpenPrefs)
                            RemotePillButton("⚡", showToolsDock, primary, textPrimary, panelCardBg) { showToolsDock = !showToolsDock }
                        }
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            leftBmp?.let { bmp ->
                                Image(bmp, contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.size(30.dp))
                                Spacer(Modifier.width(4.dp))
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                crestBmp?.let { bmp ->
                                    Image(bmp, contentDescription = spec.name, contentScale = ContentScale.Fit, modifier = Modifier.height(34.dp))
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(screenBg.copy(alpha = 0.88f))
                                        .border(1.5.dp, borderColor, RoundedCornerShape(12.dp))
                                        .padding(horizontal = 14.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = "ULTRA-AMP • ${spec.shortLabel}",
                                        color = primary,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 11.sp,
                                        letterSpacing = 1.4.sp,
                                        maxLines = 1
                                    )
                                }
                            }
                            rightBmp?.let { bmp ->
                                Spacer(Modifier.width(4.dp))
                                Image(bmp, contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.size(30.dp))
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            RemotePillButton("💬", showChat, primary, textPrimary, panelCardBg, onToggleChat)
                            RemotePillButton("✕", false, primary, textPrimary, panelCardBg, onCloseApp)
                        }
                    }

                    // ARCHETYPE VISUALIZER WINDOW
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(166.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(screenBg)
                            .border(1.8.dp, Brush.linearGradient(listOf(primary, secondary)), RoundedCornerShape(18.dp))
                            .clickable { onOpenFullscreenVis() }
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            when (spec.archetype) {
                                "ANALOG_VU" -> {
                                    val halfW = size.width / 2f
                                    val gaugeY = size.height * 0.56f
                                    val gaugeR = minOf(halfW * 0.42f, size.height * 0.44f)
                                    listOf(halfW * 0.5f to vuLeft, halfW * 1.5f to vuRight).forEach { (cx, level) ->
                                        drawArc(
                                            color = borderColor.copy(alpha = 0.4f),
                                            startAngle = 200f,
                                            sweepAngle = 140f,
                                            useCenter = false,
                                            topLeft = Offset(cx - gaugeR, gaugeY - gaugeR),
                                            size = Size(gaugeR * 2f, gaugeR * 2f),
                                            style = Stroke(4f, cap = StrokeCap.Round)
                                        )
                                        val deg = 200f + level.coerceIn(0f, 1f) * 140f
                                        val rad = deg * (PI.toFloat() / 180f)
                                        drawLine(
                                            color = primary,
                                            start = Offset(cx, gaugeY),
                                            end = Offset(cx + cos(rad) * (gaugeR * 0.9f), gaugeY + sin(rad) * (gaugeR * 0.9f)),
                                            strokeWidth = 3.5f,
                                            cap = StrokeCap.Round
                                        )
                                        drawCircle(secondary, 5f, Offset(cx, gaugeY))
                                    }
                                    val barCount = 24
                                    val bw = size.width / barCount
                                    for (i in 0 until barCount) {
                                        val h = (liveBands[i % liveBands.size] * size.height * 0.28f).coerceAtLeast(4f)
                                        drawRoundRect(
                                            brush = Brush.verticalGradient(listOf(primary, secondary)),
                                            topLeft = Offset(i * bw + 2f, size.height - h - 4f),
                                            size = Size((bw - 4f).coerceAtLeast(2f), h),
                                            cornerRadius = CornerRadius(3f, 3f)
                                        )
                                    }
                                }
                                "RADIAL_MASCOT" -> {
                                    val cx = size.width / 2f
                                    val cy = size.height * 0.46f
                                    val baseR = size.minDimension * 0.28f
                                    val rays = 40
                                    for (i in 0 until rays) {
                                        val ang = (i.toFloat() / rays) * (2f * PI.toFloat()) + animPhase * 0.08f
                                        val len = 8f + liveBands[i % liveBands.size] * (baseR * 0.72f)
                                        val c = if (i % 2 == 0) primary else secondary
                                        drawLine(
                                            c,
                                            Offset(cx + cos(ang) * baseR, cy + sin(ang) * baseR),
                                            Offset(cx + cos(ang) * (baseR + len), cy + sin(ang) * (baseR + len)),
                                            strokeWidth = 3f,
                                            cap = StrokeCap.Round
                                        )
                                    }
                                    drawCircle(primary.copy(alpha = 0.7f), baseR, Offset(cx, cy), style = Stroke(2f))
                                }
                                else -> {
                                    val midY = size.height * 0.5f
                                    val path1 = Path()
                                    val path2 = Path()
                                    val steps = 48
                                    for (i in 0..steps) {
                                        val t = i.toFloat() / steps
                                        val x = t * size.width
                                        val b = liveBands[(t * 15).toInt().coerceIn(0, 15)]
                                        val env = sin(t * PI.toFloat())
                                        val y1 = midY + sin(t * 14f + animPhase) * (size.height * 0.36f * b * env)
                                        val y2 = midY + cos(t * 11f - animPhase * 0.8f) * (size.height * 0.30f * b * env)
                                        if (i == 0) {
                                            path1.moveTo(x, y1)
                                            path2.moveTo(x, y2)
                                        } else {
                                            path1.lineTo(x, y1)
                                            path2.lineTo(x, y2)
                                        }
                                    }
                                    drawPath(path1, primary.copy(alpha = 0.35f), style = Stroke(8f, cap = StrokeCap.Round))
                                    drawPath(path1, primary, style = Stroke(3f, cap = StrokeCap.Round))
                                    drawPath(path2, secondary, style = Stroke(2.5f, cap = StrokeCap.Round))
                                }
                            }
                        }
                        mascotBmp?.let { bmp ->
                            val bassBob = if (isPlaying) -((liveBands[0] + liveBands[1]) * 5f) else 0f
                            val tilt = if (isPlaying) sin(animPhase * 0.7f) * 4.5f else 0f
                            Image(
                                bitmap = bmp,
                                contentDescription = spec.name,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .size(96.dp)
                                    .graphicsLayer {
                                        translationY = bassBob
                                        rotationZ = tilt
                                    }
                            )
                        }
                        if (showLyricsOverlay && !activeLyric.isNullOrBlank()) {
                            Text(
                                text = activeLyric,
                                color = Color.White,
                                fontFamily = FontFamily.SansSerif,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 10.sp,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .padding(top = 4.dp, start = 8.dp, end = 8.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(0x99000000))
                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .fillMaxWidth()
                                .background(Brush.verticalGradient(listOf(Color.Transparent, screenBg.copy(alpha = 0.92f))))
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = (activeTrack?.title ?: spec.name).uppercase(),
                                color = Color.White,
                                fontFamily = FontFamily.SansSerif,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 12.sp,
                                maxLines = 1,
                                modifier = Modifier.basicMarquee()
                            )
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(
                                    text = activeTrack?.artist?.ifBlank { spec.category } ?: spec.description,
                                    color = secondary,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 8.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                val tStr = if (activeTrack?.isStream == true) "LIVE" else "${formatRemoteTime(positionMs)} / ${formatRemoteTime(durationMs)}"
                                Text(tStr, color = primary, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 8.5.sp)
                            }
                        }
                    }

                    // SEEKBAR
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(20.dp)
                            .pointerInput(durationMs) {
                                detectTapGestures { pos -> onSeek(((pos.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f) * safeDuration).toLong()) }
                            }
                            .pointerInput(durationMs) {
                                detectHorizontalDragGestures { change, _ ->
                                    change.consume()
                                    onSeek(((change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f) * safeDuration).toLong())
                                }
                            }
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val cy = size.height / 2f
                            val tx = (size.width * progress).coerceIn(10f, size.width - 10f)
                            drawLine(borderColor.copy(alpha = 0.3f), Offset(6f, cy), Offset(size.width - 6f, cy), strokeWidth = 5.5f, cap = StrokeCap.Round)
                            drawLine(Brush.horizontalGradient(listOf(secondary, primary)), Offset(6f, cy), Offset(tx, cy), strokeWidth = 5.5f, cap = StrokeCap.Round)
                            drawCircle(primary, 7.5f, Offset(tx, cy))
                            drawCircle(Color.White, 3.5f, Offset(tx, cy))
                        }
                    }

                    // TRANSPORT BAR
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        RemotePillButton("🔀", shuffleEnabled, primary, textPrimary, panelCardBg, onToggleShuffle)
                        RemotePillButton("⏮", false, primary, textPrimary, panelCardBg, onPrev)
                        Box(
                            modifier = Modifier
                                .size(62.dp)
                                .clip(CircleShape)
                                .background(if (medallionBmp == null) Brush.radialGradient(listOf(primary, secondary)) else Brush.radialGradient(listOf(Color.Transparent, Color.Transparent)))
                                .border(if (medallionBmp == null) 2.dp else 0.dp, Color.White, CircleShape)
                                .clickable { onPlayPause() },
                            contentAlignment = Alignment.Center
                        ) {
                            val med = medallionBmp
                            if (med != null) {
                                Image(med, contentDescription = if (isPlaying) "Pause" else "Play", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                if (isPlaying) {
                                    Box(
                                        modifier = Modifier.size(28.dp).clip(CircleShape).background(Color(0x88101422)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text("⏸", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
                                    }
                                }
                            } else {
                                Text(if (isPlaying) "⏸" else "▶", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                            }
                        }
                        RemotePillButton("⏭", false, primary, textPrimary, panelCardBg, onNext)
                        RemotePillButton("🔁", repeatOneEnabled, primary, textPrimary, panelCardBg, onToggleRepeat)
                    }

                    // 5-BAND EQUALIZER
                    val eqIndices = listOf(0, 2, 4, 6, 9)
                    val eqLabels = listOf("60Hz", "250Hz", "1kHz", "4kHz", "16kHz")
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(panelCardBg)
                            .border(1.dp, borderColor.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${spec.shortLabel} 5-BAND EQ", color = textSecondary, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 8.5.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("10-BAND PRO", color = secondary, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 8.5.sp, modifier = Modifier.clickable { showProEqModal = true })
                                Text(
                                    text = if (eqEnabled) "EQ: ON" else "EQ: BYPASS",
                                    color = if (eqEnabled) primary else textSecondary,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 8.5.sp,
                                    modifier = Modifier.clickable { onToggleEqEnabled() }
                                )
                            }
                        }
                        Row(modifier = Modifier.fillMaxWidth().height(68.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                            eqIndices.forEachIndexed { i, bandIdx ->
                                val lvl = eqBandLevels.getOrElse(bandIdx) { 0f }
                                Column(modifier = Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxWidth()
                                            .pointerInput(bandIdx) {
                                                detectTapGestures { pos ->
                                                    val frac = 1f - (pos.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                                                    onEqBandChange(bandIdx, (frac * 2f - 1f).coerceIn(-1f, 1f))
                                                }
                                            }
                                            .pointerInput(bandIdx) {
                                                detectVerticalDragGestures { change, _ ->
                                                    change.consume()
                                                    val frac = 1f - (change.position.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                                                    onEqBandChange(bandIdx, (frac * 2f - 1f).coerceIn(-1f, 1f))
                                                }
                                            }
                                    ) {
                                        Canvas(modifier = Modifier.fillMaxSize()) {
                                            val cx = size.width / 2f
                                            val pad = 7f
                                            val h = (size.height - pad * 2f).coerceAtLeast(10f)
                                            val norm = ((lvl + 1f) / 2f).coerceIn(0f, 1f)
                                            val ty = pad + (1f - norm) * h
                                            drawLine(borderColor.copy(alpha = 0.25f), Offset(cx, pad), Offset(cx, pad + h), strokeWidth = 4.5f, cap = StrokeCap.Round)
                                            drawLine(Brush.verticalGradient(listOf(primary, secondary)), Offset(cx, ty), Offset(cx, pad + h), strokeWidth = 4.5f, cap = StrokeCap.Round)
                                            drawCircle(primary, 6.5f, Offset(cx, ty))
                                            drawCircle(Color.White, 2.5f, Offset(cx, ty))
                                        }
                                    }
                                    Text(eqLabels[i], color = textSecondary, fontFamily = FontFamily.Monospace, fontSize = 7.5.sp, textAlign = TextAlign.Center)
                                }
                            }
                        }
                    }

                    // QUEUE
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(panelCardBg)
                            .border(1.dp, borderColor.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                            .padding(horizontal = 8.dp, vertical = 5.dp)
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("QUEUE (${indexedTracks.size})", color = textSecondary, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 8.5.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("+FILES", color = primary, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 8.5.sp, modifier = Modifier.clickable { onAddFiles() })
                                Text("SCAN", color = textSecondary, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 8.5.sp, modifier = Modifier.clickable { onOpenDeviceScanner() })
                                Text("URL", color = textSecondary, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 8.5.sp, modifier = Modifier.clickable { onOpenUrlDialog() })
                                Text("LISTS", color = textSecondary, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 8.5.sp, modifier = Modifier.clickable { onOpenPlaylistDialog() })
                            }
                        }
                        Spacer(Modifier.height(3.dp))
                        LazyColumn(state = playlistListState, modifier = Modifier.fillMaxWidth().weight(1f)) {
                            items(indexedTracks, key = { it.second.sha256 + "_" + it.first }) { (idx, tr) ->
                                val isCur = idx == currentIndex
                                val isSel = idx == selectedIndex
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(if (isCur) primary.copy(alpha = 0.22f) else if (isSel) borderColor.copy(alpha = 0.14f) else Color.Transparent)
                                        .clickable {
                                            onSelectTrack(idx)
                                            onPlayTrack(idx)
                                        }
                                        .padding(horizontal = 6.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("%02d.".format(idx + 1), color = if (isCur) primary else textSecondary, fontFamily = FontFamily.Monospace, fontSize = 9.sp, modifier = Modifier.width(24.dp))
                                    Text(tr.title, color = textPrimary, fontWeight = if (isCur) FontWeight.Bold else FontWeight.Normal, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                    Text(
                                        text = if (tr.isFavorite) "♥" else "♡",
                                        color = if (tr.isFavorite) primary else textSecondary.copy(alpha = 0.6f),
                                        fontSize = 10.sp,
                                        modifier = Modifier.padding(horizontal = 4.dp).clickable { onToggleFavorite(tr) }
                                    )
                                    Text(if (tr.isStream) "LIVE" else formatRemoteTime(tr.durationMs), color = if (isCur) primary else textSecondary, fontFamily = FontFamily.Monospace, fontSize = 8.5.sp)
                                }
                            }
                        }
                    }
                }
            }
        }

        // ULTRA-AMP FULL-FEATURE QUICK TOOLS DOCK (Available on EVERY 1:1 HD and Remote Deck)
        if (showToolsDock) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .systemBarsPadding()
                    .padding(top = 42.dp, start = 8.dp, end = 8.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xEE10121C))
                    .border(1.5.dp, Brush.horizontalGradient(listOf(primary, secondary)), RoundedCornerShape(14.dp))
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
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
                    val latestEqEnabled by rememberUpdatedState(eqEnabled)
                    val latestOnToggleEq by rememberUpdatedState(onToggleEqEnabled)
                    val latestOnEqBandChange by rememberUpdatedState(onEqBandChange)
                    val latestOnEqPreampChange by rememberUpdatedState(onEqPreampChange)
                    val latestOnStereoBalanceChange by rememberUpdatedState(onStereoBalanceChange)
                    Row(modifier = Modifier.fillMaxWidth().height(130.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                        for (i in 0 until 10) {
                            val lvl = eqBandLevels.getOrElse(i) { 0f }
                            val lbl = eqBandLabels.getOrElse(i) { "${i + 1}" }
                            Column(modifier = Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth()
                                        .pointerInput(i) {
                                            detectTapGestures { pos ->
                                                val frac = 1f - (pos.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                                                if (!latestEqEnabled) latestOnToggleEq()
                                                latestOnEqBandChange(i, (frac * 2f - 1f).coerceIn(-1f, 1f))
                                            }
                                        }
                                        .pointerInput(i) {
                                            detectVerticalDragGestures(
                                                onDragStart = {
                                                    if (!latestEqEnabled) latestOnToggleEq()
                                                }
                                            ) { change, _ ->
                                                change.consume()
                                                val frac = 1f - (change.position.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                                                latestOnEqBandChange(i, (frac * 2f - 1f).coerceIn(-1f, 1f))
                                            }
                                        }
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
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(22.dp)
                                    .pointerInput(Unit) {
                                        detectTapGestures { pos ->
                                            val frac = (pos.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                            latestOnEqPreampChange((frac * 2f - 1f).coerceIn(-1f, 1f))
                                        }
                                    }
                                    .pointerInput(Unit) {
                                        detectHorizontalDragGestures { change, _ ->
                                            change.consume()
                                            val frac = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                            latestOnEqPreampChange((frac * 2f - 1f).coerceIn(-1f, 1f))
                                        }
                                    }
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
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(22.dp)
                                    .pointerInput(Unit) {
                                        detectTapGestures { pos ->
                                            val frac = (pos.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                            latestOnStereoBalanceChange((frac * 2f - 1f).coerceIn(-1f, 1f))
                                        }
                                    }
                                    .pointerInput(Unit) {
                                        detectHorizontalDragGestures { change, _ ->
                                            change.consume()
                                            val frac = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                            latestOnStereoBalanceChange((frac * 2f - 1f).coerceIn(-1f, 1f))
                                        }
                                    }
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

/**
 * 1:1 Photorealistic HD Skin Renderer with Live Animated Mascots, Stereo VU Meters,
 * Floating FX Particles, Beat-Reactive Play Halo, and Full Ultra-Amp Controls.
 */
@Composable
private fun Skin1to1PlayerDeck(
    pack: InstalledRemotePack,
    chassisBmp: ImageBitmap,
    nativeAssets: Map<String, ImageBitmap> = emptyMap(),
    layout: RemoteSkinLayout,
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
    eqBandLevels: List<Float>,
    liveBands: List<Float>,
    vuLeft: Float,
    vuRight: Float,
    animPhase: Float,
    activeLyric: String?,
    readyUpdateTag: String?,
    customMascotProfile: CustomSpriteProfile? = null,
    customDeckConfig: CustomDeckLayoutConfig = CustomDeckLayoutConfig(deckSlug = ""),
    showToolsDock: Boolean,
    showChat: Boolean,
    playlistListState: LazyListState,
    onToggleToolsDock: () -> Unit,
    onInstallReadyUpdate: () -> Unit,
    onSelectTrack: (Int) -> Unit,
    onPlayTrack: (Int) -> Unit,
    onToggleFavorite: (Track) -> Unit,
    onPrev: () -> Unit,
    onPlayPause: () -> Unit,
    onStop: () -> Unit = {},
    onNext: () -> Unit,
    onSeek: (Long) -> Unit,
    onVolumeChange: (Float) -> Unit,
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
    val spec = pack.spec
    val pal = spec.palette
    val shellBottom = pal.shellBottom.toComposeColor()
    val borderColor = pal.borderAccent.toComposeColor()
    val primary = pal.primaryAccent.toComposeColor()
    val secondary = pal.secondaryAccent.toComposeColor()
    val screenBg = pal.screenBg.toComposeColor()
    val textPrimary = pal.textPrimary.toComposeColor()
    val textSecondary = pal.textSecondary.toComposeColor()
    val safeDuration = durationMs.coerceAtLeast(1L)

    val lcdBg = if (pal.lightMode) pal.shellTop.toComposeColor().copy(alpha = 0.94f) else screenBg.copy(alpha = 0.92f)
    val queueBg = if (pal.lightMode) pal.shellTop.toComposeColor().copy(alpha = 0.95f) else screenBg.copy(alpha = 0.93f)

    // Interactive mascot happy-burst counter (tapping mascot makes it wink, jump, and pop hearts/notes!)
    var mascotTapBurst by remember { mutableIntStateOf(0) }
    var mascotHappyTicks by remember { mutableIntStateOf(0) }
    LaunchedEffect(mascotTapBurst) {
        if (mascotTapBurst > 0) {
            mascotHappyTicks = 22
            while (mascotHappyTicks > 0) {
                delay(45L)
                mascotHappyTicks -= 1
            }
        }
    }

    val bassEnergy = ((liveBands.getOrElse(0) { 0.08f } + liveBands.getOrElse(1) { 0.08f }) * 0.5f).coerceIn(0f, 1f)

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(shellBottom)
            .systemBarsPadding()
    ) {
        val totalW: Dp = maxWidth
        val totalH: Dp = maxHeight

        fun Modifier.placeRect(r: SkinRect): Modifier = this
            .offset(x = totalW * r.x, y = totalH * r.y)
            .width(totalW * r.w)
            .height(totalH * r.h)

        // 1:1 FULL-BLEED HD CHASSIS ARTWORK
        Image(
            bitmap = chassisBmp,
            contentDescription = spec.name,
            contentScale = ContentScale.FillBounds,
            modifier = Modifier.fillMaxSize()
        )

        // TOP CORNER SYSTEM CONTROLS (Prefs / Ultra-Amp Tools Dock / Update Ready / Chat / Close)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(screenBg.copy(alpha = 0.58f))
                        .border(1.dp, borderColor.copy(alpha = 0.65f), CircleShape)
                        .clickable { onOpenPrefs() },
                    contentAlignment = Alignment.Center
                ) {
                    Text("☰", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(if (showToolsDock) primary.copy(alpha = 0.85f) else screenBg.copy(alpha = 0.58f))
                        .border(1.dp, if (showToolsDock) Color.White else borderColor.copy(alpha = 0.65f), CircleShape)
                        .clickable { onToggleToolsDock() },
                    contentAlignment = Alignment.Center
                ) {
                    Text("⚡", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                if (!readyUpdateTag.isNullOrBlank()) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(primary.copy(alpha = 0.92f))
                            .border(1.dp, Color.White, RoundedCornerShape(10.dp))
                            .clickable { onInstallReadyUpdate() }
                            .padding(horizontal = 6.dp, vertical = 3.dp)
                    ) {
                        Text("↑ $readyUpdateTag", color = Color.White, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.ExtraBold, fontSize = 8.sp)
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(if (showChat) primary.copy(alpha = 0.72f) else screenBg.copy(alpha = 0.58f))
                        .border(1.dp, borderColor.copy(alpha = 0.65f), CircleShape)
                        .clickable { onToggleChat() },
                    contentAlignment = Alignment.Center
                ) {
                    Text("💬", color = Color.White, fontSize = 11.sp)
                }
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(screenBg.copy(alpha = 0.58f))
                        .border(1.dp, borderColor.copy(alpha = 0.65f), CircleShape)
                        .clickable { onCloseApp() },
                    contentAlignment = Alignment.Center
                ) {
                    Text("✕", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        // LIVE STEREO VU METERS OVERLAY (Analog Needles OR LED Bars!)
        if (layout.vuStyle != "NONE") {
            layout.vuLeft?.let { r ->
                LiveVuMeterOverlay(
                    modifier = Modifier.placeRect(r),
                    level = vuLeft,
                    style = layout.vuStyle,
                    primary = primary,
                    secondary = secondary,
                    isPlaying = isPlaying
                )
            }
            layout.vuRight?.let { r ->
                LiveVuMeterOverlay(
                    modifier = Modifier.placeRect(r),
                    level = vuRight,
                    style = layout.vuStyle,
                    primary = secondary,
                    secondary = primary,
                    isPlaying = isPlaying
                )
            }
        }

        // LIVE TRACK LCD OVERLAY
        Column(
            modifier = Modifier
                .placeRect(layout.lcd)
                .clip(RoundedCornerShape(8.dp))
                .background(lcdBg)
                .border(1.dp, borderColor.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                .padding(horizontal = 8.dp, vertical = 2.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = (activeTrack?.title ?: spec.name).uppercase(),
                color = textPrimary,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 10.sp,
                maxLines = 1,
                modifier = Modifier.basicMarquee()
            )
            val timeStr = if (activeTrack?.isStream == true) "LIVE STREAM" else "${formatRemoteTime(positionMs)} / ${formatRemoteTime(durationMs)}"
            val artistStr = activeTrack?.artist?.takeIf { it.isNotBlank() } ?: spec.shortLabel
            Text(
                text = "$artistStr • $timeStr",
                color = textSecondary,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 8.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        // LIVE 60FPS AUDIO VISUALIZER WINDOW + FLOATING SPARKLES/HEARTS/NOTES + LIVE LYRICS
        Box(
            modifier = Modifier
                .placeRect(layout.vis)
                .clip(RoundedCornerShape(14.dp))
                .background(screenBg.copy(alpha = if (isPlaying) 0.56f else 0.18f))
                .clickable { onOpenFullscreenVis() }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                if (layout.visStyle == "BARS") {
                    val barCount = 24
                    val bw = size.width / barCount
                    for (i in 0 until barCount) {
                        val b = liveBands[i % liveBands.size]
                        val h = (b * size.height * 0.78f).coerceAtLeast(3f)
                        drawRoundRect(
                            brush = Brush.verticalGradient(listOf(primary, secondary)),
                            topLeft = Offset(i * bw + 1.5f, size.height - h - 4f),
                            size = Size((bw - 3f).coerceAtLeast(2f), h),
                            cornerRadius = CornerRadius(3f, 3f)
                        )
                    }
                } else {
                    val midY = size.height * 0.5f
                    val path1 = Path()
                    val path2 = Path()
                    val steps = 48
                    for (i in 0..steps) {
                        val t = i.toFloat() / steps
                        val x = t * size.width
                        val b = liveBands[(t * 15).toInt().coerceIn(0, 15)]
                        val env = sin(t * PI.toFloat())
                        val amp = if (isPlaying) 0.42f else 0.12f
                        val y1 = midY + sin(t * 14f + animPhase) * (size.height * amp * b * env)
                        val y2 = midY + cos(t * 10f - animPhase * 0.8f) * (size.height * (amp * 0.75f) * b * env)
                        if (i == 0) {
                            path1.moveTo(x, y1)
                            path2.moveTo(x, y2)
                        } else {
                            path1.lineTo(x, y1)
                            path2.lineTo(x, y2)
                        }
                    }
                    drawPath(path1, primary.copy(alpha = 0.35f), style = Stroke(8f, cap = StrokeCap.Round))
                    drawPath(path1, primary, style = Stroke(3f, cap = StrokeCap.Round))
                    drawPath(path2, secondary, style = Stroke(2.2f, cap = StrokeCap.Round))
                }

                // Floating beat-reactive sparkles / stars / hearts inside screen
                if (isPlaying && layout.fxStyle != "NONE") {
                    val pCount = 7
                    for (i in 0 until pCount) {
                        val seed = i * 1.73f
                        val fx = ((i + 0.5f) / pCount + sin(animPhase * 0.35f + seed) * 0.06f).coerceIn(0.05f, 0.95f) * size.width
                        val fy = (1f - ((animPhase * 0.08f + i * 0.19f) % 1f)) * size.height
                        val alpha = (0.35f + bassEnergy * 0.55f).coerceIn(0.2f, 0.95f)
                        val r = (2.5f + (i % 3) * 1.4f) * (0.8f + bassEnergy * 0.6f)
                        val col = if (i % 2 == 0) primary.copy(alpha = alpha) else secondary.copy(alpha = alpha)
                        drawLine(col, Offset(fx - r * 1.6f, fy), Offset(fx + r * 1.6f, fy), strokeWidth = 1.6f, cap = StrokeCap.Round)
                        drawLine(col, Offset(fx, fy - r * 1.6f), Offset(fx, fy + r * 1.6f), strokeWidth = 1.6f, cap = StrokeCap.Round)
                        drawCircle(Color.White.copy(alpha = alpha), r * 0.45f, Offset(fx, fy))
                    }
                }
            }

            if (!activeLyric.isNullOrBlank()) {
                Text(
                    text = activeLyric,
                    color = Color.White,
                    fontFamily = FontFamily.SansSerif,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 9.5.sp,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 3.dp, start = 6.dp, end = 6.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xA6000000))
                        .padding(horizontal = 7.dp, vertical = 1.5.dp)
                )
            }
        }

        // OPTIONAL CUSTOM LOGO BADGE OVERLAY (If customized or repositioned in Studio)
        val logoOv = customDeckConfig.elements[DeckElementSlot.LOGO_BADGE.id]
        if (logoOv != null && (logoOv.state1Path != null || logoOv.buttonStyle.name != "ORIGINAL")) {
            val logoRect = logoOv.customRect ?: CustomSpriteStore.defaultElementRect(layout, DeckElementSlot.LOGO_BADGE)
            InteractiveDeckButton(
                slot = DeckElementSlot.LOGO_BADGE,
                override = logoOv,
                primary = primary,
                secondary = secondary,
                isActive = false,
                isPlaying = isPlaying,
                bassEnergy = bassEnergy,
                modifier = Modifier.placeRect(logoRect),
                onClick = {}
            )
        }

        // LIVE INTERACTIVE ANIMATED MASCOT (User Custom 1:1 Sprite OR Built-in Animated Mascot, honors dragged position!)
        val mascotRect = customDeckConfig.elements[DeckElementSlot.MASCOT.id]?.customRect ?: layout.mascot
        if (mascotRect != null && (customMascotProfile != null || layout.mascotStyle != "NONE")) {
            val activeCustom = customMascotProfile?.takeIf { it.frames.any { f -> f.enabled } }
            if (activeCustom != null) {
                CustomSpriteLiveOverlay(
                    profile = activeCustom,
                    primary = primary,
                    secondary = secondary,
                    isPlaying = isPlaying,
                    bassEnergy = bassEnergy,
                    animPhase = animPhase,
                    happyTicks = mascotHappyTicks,
                    modifier = Modifier.placeRect(mascotRect),
                    onTap = { mascotTapBurst += 1 }
                )
            } else if (layout.mascotStyle != "NONE") {
                AnimatedKittyMascotOverlay(
                    modifier = Modifier.placeRect(mascotRect),
                    style = layout.mascotStyle,
                    primary = primary,
                    secondary = secondary,
                    isPlaying = isPlaying,
                    bassEnergy = bassEnergy,
                    animPhase = animPhase,
                    happyTicks = mascotHappyTicks,
                    onTap = { mascotTapBurst += 1 }
                )
            }
        }

        // INTERACTIVE SEEKBAR (Clean recessed track + 1:1 native aspect-preserved thumb)
        layout.seek?.let { seekRect ->
            Box(
                modifier = Modifier
                    .placeRect(seekRect)
                    .pointerInput(durationMs) {
                        detectTapGestures { pos ->
                            onSeek(((pos.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f) * safeDuration).toLong())
                        }
                    }
                    .pointerInput(durationMs) {
                        detectHorizontalDragGestures { change, _ ->
                            change.consume()
                            onSeek(((change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f) * safeDuration).toLong())
                        }
                    }
            ) {
                val seekThumb = nativeAssets["seek_thumb"]
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cy = size.height / 2f
                    val trackH = (size.height * 0.24f).coerceIn(5f, 16f)
                    val endPad = (size.height * 0.45f).coerceIn(8f, size.width * 0.12f)
                    val tx = (endPad + (size.width - endPad * 2f) * progress).coerceIn(endPad, size.width - endPad)
                    // Clean recessed empty groove
                    drawLine(
                        color = screenBg.copy(alpha = 0.62f),
                        start = Offset(endPad, cy),
                        end = Offset(size.width - endPad, cy),
                        strokeWidth = trackH + 3f,
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = borderColor.copy(alpha = 0.35f),
                        start = Offset(endPad, cy),
                        end = Offset(size.width - endPad, cy),
                        strokeWidth = trackH,
                        cap = StrokeCap.Round
                    )
                    // Active progress fill
                    drawLine(
                        brush = Brush.horizontalGradient(listOf(secondary, primary)),
                        start = Offset(endPad, cy),
                        end = Offset(tx, cy),
                        strokeWidth = trackH,
                        cap = StrokeCap.Round
                    )
                    if (seekThumb != null) {
                        val aspect = seekThumb.width.toFloat() / seekThumb.height.coerceAtLeast(1).toFloat()
                        val th = (size.height * 0.92f).coerceAtLeast(18f)
                        val tw = (th * aspect).coerceIn(th * 0.55f, size.width * 0.18f)
                        drawImage(
                            image = seekThumb,
                            dstOffset = IntOffset((tx - tw / 2f).toInt(), (cy - th / 2f).toInt()),
                            dstSize = IntSize(tw.toInt().coerceAtLeast(1), th.toInt().coerceAtLeast(1))
                        )
                    } else {
                        val r = (size.height * 0.36f).coerceIn(7f, 22f)
                        drawCircle(primary, r, Offset(tx, cy))
                        drawCircle(Color.White, r * 0.46f, Offset(tx, cy))
                    }
                }
            }
        }

        // INTERACTIVE TOUCH-REACTIVE TRANSPORT BUTTONS (State 1 <-> State 2 on Press + Custom Styles & Dragged Positions!)
        listOf(
            Triple(DeckElementSlot.SHUFFLE_BTN, shuffleEnabled, onToggleShuffle),
            Triple(DeckElementSlot.PREV_BTN, false, onPrev),
            Triple(DeckElementSlot.PLAY_BTN, isPlaying, onPlayPause),
            Triple(DeckElementSlot.NEXT_BTN, false, onNext),
            Triple(DeckElementSlot.REPEAT_BTN, repeatOneEnabled, onToggleRepeat)
        ).forEach { (slot, isActiveFlag, action) ->
            val elemOv = customDeckConfig.elements[slot.id]
            val btnRect = elemOv?.customRect ?: CustomSpriteStore.defaultElementRect(layout, slot)
            val nativeKey = when (slot) {
                DeckElementSlot.SHUFFLE_BTN -> "btn_shuffle"
                DeckElementSlot.PREV_BTN -> "btn_prev"
                DeckElementSlot.PLAY_BTN -> "btn_play"
                DeckElementSlot.NEXT_BTN -> "btn_next"
                DeckElementSlot.REPEAT_BTN -> "btn_repeat"
                else -> ""
            }
            InteractiveDeckButton(
                slot = slot,
                override = elemOv,
                primary = primary,
                secondary = secondary,
                isActive = isActiveFlag,
                isPlaying = isPlaying,
                bassEnergy = bassEnergy,
                modifier = Modifier.placeRect(btnRect),
                nativeButtonBmp = nativeAssets[nativeKey],
                nativePressedBmp = nativeAssets["${nativeKey}_pressed"],
                onClick = action
            )
        }

        // OPTIONAL DETECTED EXTRA CONCEPT BUTTONS (Favorite Heart / Stop)
        layout.btnFav?.let { favRect ->
            val elemOv = customDeckConfig.elements[DeckElementSlot.FAV_BTN.id]
            InteractiveDeckButton(
                slot = DeckElementSlot.FAV_BTN,
                override = elemOv,
                primary = primary,
                secondary = secondary,
                isActive = activeTrack?.isFavorite == true,
                isPlaying = isPlaying,
                bassEnergy = bassEnergy,
                modifier = Modifier.placeRect(elemOv?.customRect ?: favRect),
                nativeButtonBmp = nativeAssets["btn_fav"],
                nativePressedBmp = nativeAssets["btn_fav_pressed"],
                onClick = { activeTrack?.let { onToggleFavorite(it) } }
            )
        }
        layout.btnStop?.let { stopRect ->
            val elemOv = customDeckConfig.elements[DeckElementSlot.STOP_BTN.id]
            InteractiveDeckButton(
                slot = DeckElementSlot.STOP_BTN,
                override = elemOv,
                primary = primary,
                secondary = secondary,
                isActive = false,
                isPlaying = isPlaying,
                bassEnergy = bassEnergy,
                modifier = Modifier.placeRect(elemOv?.customRect ?: stopRect),
                nativeButtonBmp = nativeAssets["btn_stop"],
                nativePressedBmp = nativeAssets["btn_stop_pressed"],
                onClick = onStop
            )
        }

        // OPTIONAL VOLUME SLIDER (Clean recessed groove + 1:1 native aspect-preserved thumb)
        layout.volume?.let { volRect ->
            Box(
                modifier = Modifier
                    .placeRect(volRect)
                    .pointerInput(Unit) {
                        detectTapGestures { pos ->
                            onVolumeChange((pos.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f))
                        }
                    }
                    .pointerInput(Unit) {
                        detectHorizontalDragGestures { change, _ ->
                            change.consume()
                            onVolumeChange((change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f))
                        }
                    }
            ) {
                val volThumb = nativeAssets["vol_thumb"]
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cy = size.height / 2f
                    val trackH = (size.height * 0.24f).coerceIn(5f, 16f)
                    val endPad = (size.height * 0.48f).coerceIn(8f, size.width * 0.14f)
                    val tx = (endPad + (size.width - endPad * 2f) * volume.coerceIn(0f, 1f)).coerceIn(endPad, size.width - endPad)
                    // Recessed empty groove
                    drawLine(
                        color = if (pal.lightMode) borderColor.copy(alpha = 0.28f) else screenBg.copy(alpha = 0.65f),
                        start = Offset(endPad, cy),
                        end = Offset(size.width - endPad, cy),
                        strokeWidth = trackH + 3f,
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = borderColor.copy(alpha = 0.35f),
                        start = Offset(endPad, cy),
                        end = Offset(size.width - endPad, cy),
                        strokeWidth = trackH,
                        cap = StrokeCap.Round
                    )
                    // Active volume fill
                    drawLine(
                        brush = Brush.horizontalGradient(listOf(primary.copy(alpha = 0.85f), secondary)),
                        start = Offset(endPad, cy),
                        end = Offset(tx, cy),
                        strokeWidth = trackH,
                        cap = StrokeCap.Round
                    )
                    if (volThumb != null) {
                        val aspect = volThumb.width.toFloat() / volThumb.height.coerceAtLeast(1).toFloat()
                        val th = (size.height * 0.94f).coerceAtLeast(18f)
                        val tw = (th * aspect).coerceIn(th * 0.55f, size.width * 0.24f)
                        drawImage(
                            image = volThumb,
                            dstOffset = IntOffset((tx - tw / 2f).toInt(), (cy - th / 2f).toInt()),
                            dstSize = IntSize(tw.toInt().coerceAtLeast(1), th.toInt().coerceAtLeast(1))
                        )
                    } else {
                        val r = (size.height * 0.36f).coerceIn(7f, 22f)
                        drawCircle(primary, r, Offset(tx, cy))
                        drawCircle(Color.White, r * 0.46f, Offset(tx, cy))
                    }
                }
            }
        }

        // OPTIONAL MULTI-BAND LIVE EQ SLIDERS (Only rendered on decks that actually have an EQ panel!)
        layout.eq?.let { eqRect ->
            val eqIndices = when (layout.eqBandCount) {
                3 -> listOf(1, 5, 8)
                4 -> listOf(0, 3, 6, 9)
                6 -> listOf(0, 2, 4, 6, 8, 9)
                7 -> listOf(0, 1, 3, 5, 6, 8, 9)
                8 -> listOf(0, 1, 2, 4, 5, 7, 8, 9)
                10 -> listOf(0, 1, 2, 3, 4, 5, 6, 7, 8, 9)
                else -> listOf(0, 2, 4, 6, 9)
            }
            val latestSkinEqEnabled by rememberUpdatedState(eqEnabled)
            val latestSkinOnToggleEq by rememberUpdatedState(onToggleEqEnabled)
            val latestSkinOnEqBandChange by rememberUpdatedState(onEqBandChange)
            Row(
                modifier = Modifier.placeRect(eqRect),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                eqIndices.forEach { bandIdx ->
                    val lvl = eqBandLevels.getOrElse(bandIdx) { 0f }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .pointerInput(bandIdx) {
                                detectTapGestures { pos ->
                                    val frac = 1f - (pos.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                                    if (!latestSkinEqEnabled) latestSkinOnToggleEq()
                                    latestSkinOnEqBandChange(bandIdx, (frac * 2f - 1f).coerceIn(-1f, 1f))
                                }
                            }
                            .pointerInput(bandIdx) {
                                detectVerticalDragGestures(
                                    onDragStart = {
                                        if (!latestSkinEqEnabled) latestSkinOnToggleEq()
                                    }
                                ) { change, _ ->
                                    change.consume()
                                    val frac = 1f - (change.position.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                                    latestSkinOnEqBandChange(bandIdx, (frac * 2f - 1f).coerceIn(-1f, 1f))
                                }
                            }
                    ) {
                        val eqThumb = nativeAssets["eq_thumb"]
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val cx = size.width / 2f
                            val trackW = (size.width * 0.14f).coerceIn(5f, 14f)
                            val thumbW: Float
                            val thumbH: Float
                            if (eqThumb != null) {
                                val aspect = eqThumb.height.toFloat() / eqThumb.width.coerceAtLeast(1).toFloat()
                                val rawW = (size.width * 0.78f).coerceAtLeast(22f)
                                val rawH = rawW * aspect
                                val maxH = size.height * 0.44f
                                if (rawH > maxH) {
                                    thumbH = maxH.coerceAtLeast(18f)
                                    thumbW = (thumbH / aspect.coerceAtLeast(0.15f)).coerceAtMost(size.width * 0.92f)
                                } else {
                                    thumbW = rawW
                                    thumbH = rawH.coerceAtLeast(18f)
                                }
                            } else {
                                thumbW = (size.width * 0.42f).coerceIn(16f, 48f)
                                thumbH = thumbW
                            }
                            val pad = (thumbH * 0.52f).coerceIn(8f, size.height * 0.24f)
                            val h = (size.height - pad * 2f).coerceAtLeast(10f)
                            val norm = ((lvl + 1f) / 2f).coerceIn(0f, 1f)
                            val ty = pad + (1f - norm) * h
                            // Clean recessed empty vertical slot
                            drawLine(
                                color = if (pal.lightMode) borderColor.copy(alpha = 0.26f) else screenBg.copy(alpha = 0.72f),
                                start = Offset(cx, pad),
                                end = Offset(cx, pad + h),
                                strokeWidth = trackW + 3f,
                                cap = StrokeCap.Round
                            )
                            drawLine(
                                color = borderColor.copy(alpha = 0.35f),
                                start = Offset(cx, pad),
                                end = Offset(cx, pad + h),
                                strokeWidth = trackW,
                                cap = StrokeCap.Round
                            )
                            // Active level fill from bottom up to thumb
                            drawLine(
                                brush = Brush.verticalGradient(listOf(primary.copy(alpha = 0.90f), secondary.copy(alpha = 0.85f))),
                                start = Offset(cx, ty),
                                end = Offset(cx, pad + h),
                                strokeWidth = trackW,
                                cap = StrokeCap.Round
                            )
                            if (eqThumb != null) {
                                drawImage(
                                    image = eqThumb,
                                    dstOffset = IntOffset((cx - thumbW / 2f).toInt(), (ty - thumbH / 2f).toInt()),
                                    dstSize = IntSize(thumbW.toInt().coerceAtLeast(1), thumbH.toInt().coerceAtLeast(1))
                                )
                            } else {
                                val r = (thumbW * 0.42f).coerceIn(7f, 22f)
                                drawCircle(primary, r, Offset(cx, ty))
                                drawCircle(Color.White, r * 0.45f, Offset(cx, ty))
                            }
                        }
                    }
                }
            }
        }

        // LIVE SCROLLABLE PLAYLIST QUEUE OVERLAY
        layout.queue?.let { queueRect ->
        Column(
            modifier = Modifier
                .placeRect(queueRect)
                .clip(RoundedCornerShape(10.dp))
                .background(queueBg)
                .border(1.dp, borderColor.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                .padding(horizontal = 8.dp, vertical = 3.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "QUEUE (${indexedTracks.size})",
                    color = textSecondary,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 8.sp
                )
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text("+FILES", color = primary, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.ExtraBold, fontSize = 8.sp, modifier = Modifier.clickable { onAddFiles() })
                    Text("SCAN", color = textSecondary, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 8.sp, modifier = Modifier.clickable { onOpenDeviceScanner() })
                    Text("URL", color = textSecondary, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 8.sp, modifier = Modifier.clickable { onOpenUrlDialog() })
                    Text("LISTS", color = textSecondary, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 8.sp, modifier = Modifier.clickable { onOpenPlaylistDialog() })
                }
            }
            LazyColumn(
                state = playlistListState,
                modifier = Modifier.fillMaxWidth().weight(1f)
            ) {
                items(indexedTracks, key = { it.second.sha256 + "_" + it.first }) { (idx, tr) ->
                    val isCur = idx == currentIndex
                    val isSel = idx == selectedIndex
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(5.dp))
                            .background(if (isCur) primary.copy(alpha = 0.22f) else if (isSel) borderColor.copy(alpha = 0.14f) else Color.Transparent)
                            .clickable {
                                onSelectTrack(idx)
                                onPlayTrack(idx)
                            }
                            .padding(horizontal = 5.dp, vertical = 2.5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("%02d.".format(idx + 1), color = if (isCur) primary else textSecondary, fontFamily = FontFamily.Monospace, fontSize = 8.5.sp, modifier = Modifier.width(22.dp))
                        Text(tr.title, color = textPrimary, fontWeight = if (isCur) FontWeight.Bold else FontWeight.Normal, fontSize = 9.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        Text(
                            text = if (tr.isFavorite) "♥" else "♡",
                            color = if (tr.isFavorite) primary else textSecondary.copy(alpha = 0.6f),
                            fontSize = 9.5.sp,
                            modifier = Modifier.padding(horizontal = 4.dp).clickable { onToggleFavorite(tr) }
                        )
                        Text(if (tr.isStream) "LIVE" else formatRemoteTime(tr.durationMs), color = if (isCur) primary else textSecondary, fontFamily = FontFamily.Monospace, fontSize = 8.sp)
                    }
                }
            }
        }
        }
    }
}

/**
 * Live 60fps Audio-Reactive Animated Kitty / Character Companion Overlay:
 * - Bounces and gently tilts to the bass beat when playing
 * - Blinks naturally, smiles wide with glowing blush cheeks when playing, rests when paused
 * - Tap the mascot to make it jump, wink, and burst floating musical notes & hearts!
 */
@Composable
private fun AnimatedKittyMascotOverlay(
    modifier: Modifier,
    style: String,
    primary: Color,
    secondary: Color,
    isPlaying: Boolean,
    bassEnergy: Float,
    animPhase: Float,
    happyTicks: Int,
    onTap: () -> Unit
) {
    val isHappyBurst = happyTicks > 0
    val blinkCycle = (animPhase % 14f)
    val isBlinking = !isHappyBurst && (blinkCycle > 13.4f)
    val bobY = if (isHappyBurst) {
        -sin((happyTicks / 22f) * PI.toFloat()) * 10f
    } else if (isPlaying) {
        -(bassEnergy * 6f + sin(animPhase * 1.4f) * 2f)
    } else {
        sin(animPhase * 0.4f) * 1.2f
    }
    val tiltDeg = if (isHappyBurst) sin(happyTicks * 0.8f) * 10f else if (isPlaying) sin(animPhase * 0.85f) * 5.5f else 0f

    Box(
        modifier = modifier
            .graphicsLayer {
                translationY = bobY
                rotationZ = tiltDeg
            }
            .clickable { onTap() },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cx = w * 0.5f
            val cy = h * 0.56f
            val r = minOf(w, h) * 0.34f

            // Subtle audio-reactive aura halo
            if (isPlaying || isHappyBurst) {
                drawCircle(
                    color = primary.copy(alpha = (0.18f + bassEnergy * 0.25f).coerceIn(0.15f, 0.48f)),
                    radius = r * (1.28f + bassEnergy * 0.22f),
                    center = Offset(cx, cy)
                )
            }

            val faceFill = when (style) {
                "CYBER_CAT" -> Color(0xFF1A1D2E)
                "BUNNY" -> Color(0xFFFFF8FF)
                else -> Color(0xFFFFFBFD)
            }
            val outline = if (style == "CYBER_CAT") secondary else primary

            // Cat / Bunny ears
            val earPathL = Path().apply {
                if (style == "BUNNY") {
                    moveTo(cx - r * 0.55f, cy - r * 0.6f)
                    lineTo(cx - r * 0.65f, cy - r * 1.55f)
                    lineTo(cx - r * 0.15f, cy - r * 0.82f)
                } else {
                    moveTo(cx - r * 0.82f, cy - r * 0.35f)
                    lineTo(cx - r * 0.72f, cy - r * 1.18f)
                    lineTo(cx - r * 0.12f, cy - r * 0.78f)
                }
                close()
            }
            val earPathR = Path().apply {
                if (style == "BUNNY") {
                    moveTo(cx + r * 0.55f, cy - r * 0.6f)
                    lineTo(cx + r * 0.65f, cy - r * 1.55f)
                    lineTo(cx + r * 0.15f, cy - r * 0.82f)
                } else {
                    moveTo(cx + r * 0.82f, cy - r * 0.35f)
                    lineTo(cx + r * 0.72f, cy - r * 1.18f)
                    lineTo(cx + r * 0.12f, cy - r * 0.78f)
                }
                close()
            }
            drawPath(earPathL, faceFill)
            drawPath(earPathR, faceFill)
            drawPath(earPathL, outline, style = Stroke(2.2f))
            drawPath(earPathR, outline, style = Stroke(2.2f))

            // Head oval
            drawOval(
                color = faceFill,
                topLeft = Offset(cx - r * 1.05f, cy - r * 0.84f),
                size = Size(r * 2.1f, r * 1.68f)
            )
            drawOval(
                color = outline,
                topLeft = Offset(cx - r * 1.05f, cy - r * 0.84f),
                size = Size(r * 2.1f, r * 1.68f),
                style = Stroke(2.2f)
            )

            // Cute ribbon bow on right ear
            drawCircle(primary, r * 0.22f, Offset(cx + r * 0.45f, cy - r * 0.72f))
            drawCircle(primary, r * 0.22f, Offset(cx + r * 0.78f, cy - r * 0.58f))
            drawCircle(Color.White, r * 0.11f, Offset(cx + r * 0.61f, cy - r * 0.65f))

            // Rosy blushing cheeks (glow brighter on beat & happy burst)
            val cheekAlpha = if (isHappyBurst) 0.78f else if (isPlaying) (0.38f + bassEnergy * 0.35f) else 0.25f
            drawOval(primary.copy(alpha = cheekAlpha), Offset(cx - r * 0.76f, cy + r * 0.05f), Size(r * 0.36f, r * 0.22f))
            drawOval(primary.copy(alpha = cheekAlpha), Offset(cx + r * 0.40f, cy + r * 0.05f), Size(r * 0.36f, r * 0.22f))

            // Animated Eyes (Happy arcs / Wink / Blink / Sleepy / Bright)
            val eyeColor = if (style == "CYBER_CAT") secondary else Color(0xFF3A1C2E)
            val eyeY = cy - r * 0.10f
            val eyeXOff = r * 0.44f
            if (!isPlaying && !isHappyBurst) {
                // Sleepy resting curved eyes
                drawArc(eyeColor, 10f, 160f, false, Offset(cx - eyeXOff - r * 0.16f, eyeY - r * 0.08f), Size(r * 0.32f, r * 0.22f), style = Stroke(2.2f, cap = StrokeCap.Round))
                drawArc(eyeColor, 10f, 160f, false, Offset(cx + eyeXOff - r * 0.16f, eyeY - r * 0.08f), Size(r * 0.32f, r * 0.22f), style = Stroke(2.2f, cap = StrokeCap.Round))
            } else if (isHappyBurst) {
                // Joyful smiling "^ ^" eyes!
                drawArc(eyeColor, 195f, 150f, false, Offset(cx - eyeXOff - r * 0.18f, eyeY - r * 0.10f), Size(r * 0.36f, r * 0.26f), style = Stroke(2.6f, cap = StrokeCap.Round))
                drawArc(eyeColor, 195f, 150f, false, Offset(cx + eyeXOff - r * 0.18f, eyeY - r * 0.10f), Size(r * 0.36f, r * 0.26f), style = Stroke(2.6f, cap = StrokeCap.Round))
            } else if (isBlinking) {
                drawLine(eyeColor, Offset(cx - eyeXOff - r * 0.14f, eyeY), Offset(cx - eyeXOff + r * 0.14f, eyeY), strokeWidth = 2.4f, cap = StrokeCap.Round)
                drawLine(eyeColor, Offset(cx + eyeXOff - r * 0.14f, eyeY), Offset(cx + eyeXOff + r * 0.14f, eyeY), strokeWidth = 2.4f, cap = StrokeCap.Round)
            } else {
                drawCircle(eyeColor, r * 0.13f, Offset(cx - eyeXOff, eyeY))
                drawCircle(Color.White, r * 0.05f, Offset(cx - eyeXOff - r * 0.04f, eyeY - r * 0.04f))
                drawCircle(eyeColor, r * 0.13f, Offset(cx + eyeXOff, eyeY))
                drawCircle(Color.White, r * 0.05f, Offset(cx + eyeXOff - r * 0.04f, eyeY - r * 0.04f))
            }

            // Cute animated smiling mouth ("w" smile that opens wider on bass / tap!)
            val mouthY = cy + r * 0.20f
            val smileH = if (isHappyBurst) r * 0.28f else if (isPlaying) r * (0.14f + bassEnergy * 0.14f) else r * 0.09f
            drawArc(
                color = eyeColor,
                startAngle = 15f,
                sweepAngle = 150f,
                useCenter = false,
                topLeft = Offset(cx - r * 0.22f, mouthY - smileH * 0.4f),
                size = Size(r * 0.44f, smileH),
                style = Stroke(2.2f, cap = StrokeCap.Round)
            )
            // Tiny nose
            drawOval(primary, Offset(cx - r * 0.09f, cy + r * 0.04f), Size(r * 0.18f, r * 0.11f))

            // Whiskers
            val wCol = outline.copy(alpha = 0.7f)
            drawLine(wCol, Offset(cx - r * 1.18f, cy + r * 0.02f), Offset(cx - r * 0.86f, cy + r * 0.06f), 1.6f)
            drawLine(wCol, Offset(cx - r * 1.15f, cy + r * 0.22f), Offset(cx - r * 0.84f, cy + r * 0.18f), 1.6f)
            drawLine(wCol, Offset(cx + r * 0.86f, cy + r * 0.06f), Offset(cx + r * 1.18f, cy + r * 0.02f), 1.6f)
            drawLine(wCol, Offset(cx + r * 0.84f, cy + r * 0.18f), Offset(cx + r * 1.15f, cy + r * 0.22f), 1.6f)
        }

        // Floating musical note / heart pop on tap!
        if (isHappyBurst) {
            val lift = ((22 - happyTicks) / 22f) * 18f
            Text(
                text = if (happyTicks % 2 == 0) "♥ ♪" else "★ ♫",
                color = primary,
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .graphicsLayer {
                        translationY = -lift
                        alpha = (happyTicks / 22f).coerceIn(0f, 1f)
                    }
            )
        }
    }
}

/**
 * Live Audio-Reactive Stereo VU Meter Overlay (Analog Swinging Needle OR Segmented LED Bars).
 */
@Composable
private fun LiveVuMeterOverlay(
    modifier: Modifier,
    level: Float,
    style: String,
    primary: Color,
    secondary: Color,
    isPlaying: Boolean
) {
    Canvas(modifier = modifier) {
        val clamped = if (isPlaying) level.coerceIn(0.05f, 1f) else 0.04f
        if (style == "ANALOG") {
            val cx = size.width * 0.5f
            val cy = size.height * 0.82f
            val needleR = minOf(size.width * 0.42f, size.height * 0.68f)
            val deg = 205f + clamped * 130f
            val rad = deg * (PI.toFloat() / 180f)
            drawLine(
                color = primary,
                start = Offset(cx, cy),
                end = Offset(cx + cos(rad) * needleR, cy + sin(rad) * needleR),
                strokeWidth = 3.2f,
                cap = StrokeCap.Round
            )
            drawCircle(primary, 5f, Offset(cx, cy))
            drawCircle(Color.White, 2.2f, Offset(cx, cy))
        } else {
            // Segmented vertical LED bar meter
            val segs = 10
            val gap = 2.5f
            val segH = ((size.height - gap * (segs + 1)) / segs).coerceAtLeast(2f)
            val lit = (clamped * segs).toInt().coerceIn(0, segs)
            for (i in 0 until segs) {
                val y = size.height - gap - (i + 1) * segH - i * gap
                val isLit = i < lit
                val col = when {
                    !isLit -> Color(0x22000000)
                    i >= 8 -> Color(0xFFFF3B6B)
                    i >= 5 -> secondary
                    else -> primary
                }
                drawRoundRect(
                    color = col,
                    topLeft = Offset(2f, y),
                    size = Size((size.width - 4f).coerceAtLeast(2f), segH),
                    cornerRadius = CornerRadius(2f, 2f)
                )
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
