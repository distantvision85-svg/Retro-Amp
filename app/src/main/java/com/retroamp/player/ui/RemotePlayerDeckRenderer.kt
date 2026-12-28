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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.retroamp.player.data.InstalledRemotePack
import com.retroamp.player.data.RemotePlayerPackManager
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
 * Renders any downloaded RemotePlayerPackSpec + cached WebP assets with live audio reactivity
 * gated on Lifecycle.State.STARTED to prevent background ANRs.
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
    eqBandLevels: List<Float>,
    showChat: Boolean,
    playlistListState: LazyListState,
    onSelectTrack: (Int) -> Unit,
    onPlayTrack: (Int) -> Unit,
    onPrev: () -> Unit,
    onPlayPause: () -> Unit,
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

    LaunchedEffect(spec.slug, pack.localAssets) {
        chassisBmp = RemotePlayerPackManager.decodePackBitmap(pack.localAssets["chassis"])
        crestBmp = RemotePlayerPackManager.decodePackBitmap(pack.localAssets["crest"])
        mascotBmp = RemotePlayerPackManager.decodePackBitmap(pack.localAssets["mascot"])
        medallionBmp = RemotePlayerPackManager.decodePackBitmap(pack.localAssets["play_medallion"])
        leftBmp = RemotePlayerPackManager.decodePackBitmap(pack.localAssets["accent_left"])
        rightBmp = RemotePlayerPackManager.decodePackBitmap(pack.localAssets["accent_right"])
    }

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

    // 1:1 HD SKIN BACKDROP + INTERACTIVE OVERLAY MODE
    val loadedChassis = chassisBmp
    if (spec.archetype == "SKIN_1TO1" && loadedChassis != null) {
        Skin1to1PlayerDeck(
            pack = pack,
            chassisBmp = loadedChassis,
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
            animPhase = animPhase,
            showChat = showChat,
            playlistListState = playlistListState,
            onSelectTrack = onSelectTrack,
            onPlayTrack = onPlayTrack,
            onPrev = onPrev,
            onPlayPause = onPlayPause,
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
        return
    }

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
            // HEADER WITH OPTIONAL REMOTE CREST / LEFT-RIGHT ACCENTS
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                RemotePillButton("☰", false, primary, textPrimary, panelCardBg, onOpenPrefs)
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
                    Image(
                        bitmap = bmp,
                        contentDescription = spec.name,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(96.dp)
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
                    Text(
                        text = if (eqEnabled) "EQ: ON" else "EQ: BYPASS",
                        color = if (eqEnabled) primary else textSecondary,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 8.5.sp,
                        modifier = Modifier.clickable { onToggleEqEnabled() }
                    )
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
                            Text(if (tr.isStream) "LIVE" else formatRemoteTime(tr.durationMs), color = if (isCur) primary else textSecondary, fontFamily = FontFamily.Monospace, fontSize = 8.5.sp)
                        }
                    }
                }
            }
        }
    }
}

/**
 * 1:1 Photorealistic HD Skin Renderer:
 * Displays the cropped full-bleed HD chassis WebP and maps pixel-exact interactive overlays
 * (live track LCD, 60fps audio visualizer, scrubbable seekbar, sculpted transport hit-zones,
 * live 5-band EQ sliders, optional volume slider, and real scrollable playlist queue).
 */
@Composable
private fun Skin1to1PlayerDeck(
    pack: InstalledRemotePack,
    chassisBmp: ImageBitmap,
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
    animPhase: Float,
    showChat: Boolean,
    playlistListState: LazyListState,
    onSelectTrack: (Int) -> Unit,
    onPlayTrack: (Int) -> Unit,
    onPrev: () -> Unit,
    onPlayPause: () -> Unit,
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

        // SUBTLE CORNER SYSTEM CONTROLS (Prefs / Chat / Close)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(screenBg.copy(alpha = 0.52f))
                    .border(1.dp, borderColor.copy(alpha = 0.55f), CircleShape)
                    .clickable { onOpenPrefs() },
                contentAlignment = Alignment.Center
            ) {
                Text("☰", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(if (showChat) primary.copy(alpha = 0.72f) else screenBg.copy(alpha = 0.52f))
                        .border(1.dp, borderColor.copy(alpha = 0.55f), CircleShape)
                        .clickable { onToggleChat() },
                    contentAlignment = Alignment.Center
                ) {
                    Text("💬", color = Color.White, fontSize = 11.sp)
                }
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(screenBg.copy(alpha = 0.52f))
                        .border(1.dp, borderColor.copy(alpha = 0.55f), CircleShape)
                        .clickable { onCloseApp() },
                    contentAlignment = Alignment.Center
                ) {
                    Text("✕", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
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

        // LIVE 60FPS AUDIO VISUALIZER WINDOW (Tapping opens fullscreen GL visualizer)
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
            }
        }

        // INTERACTIVE SEEKBAR OVERLAY
        Box(
            modifier = Modifier
                .placeRect(layout.seek)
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
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cy = size.height / 2f
                val tx = (size.width * progress).coerceIn(8f, size.width - 8f)
                drawLine(screenBg.copy(alpha = 0.55f), Offset(4f, cy), Offset(size.width - 4f, cy), strokeWidth = 5f, cap = StrokeCap.Round)
                drawLine(Brush.horizontalGradient(listOf(secondary, primary)), Offset(4f, cy), Offset(tx, cy), strokeWidth = 5f, cap = StrokeCap.Round)
                drawCircle(primary, 6.5f, Offset(tx, cy))
                drawCircle(Color.White, 3f, Offset(tx, cy))
            }
        }

        // SCULPTED TRANSPORT HIT-ZONES
        if (layout.controlStyle == "GAMEBOY") {
            // Left D-Pad = Prev / Next, Center Select/Start = Shuffle / Repeat, Right A = Play/Pause, B = Next
            Row(
                modifier = Modifier.placeRect(layout.transport),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.weight(0.18f).fillMaxHeight().clickable { onPrev() })
                Box(modifier = Modifier.weight(0.18f).fillMaxHeight().clickable { onNext() })
                Box(
                    modifier = Modifier
                        .weight(0.14f)
                        .fillMaxHeight()
                        .clickable { onToggleShuffle() },
                    contentAlignment = Alignment.BottomCenter
                ) {
                    if (shuffleEnabled) {
                        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(primary))
                    }
                }
                Box(
                    modifier = Modifier
                        .weight(0.14f)
                        .fillMaxHeight()
                        .clickable { onToggleRepeat() },
                    contentAlignment = Alignment.BottomCenter
                ) {
                    if (repeatOneEnabled) {
                        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(secondary))
                    }
                }
                Box(
                    modifier = Modifier
                        .weight(0.20f)
                        .fillMaxHeight()
                        .clickable { onPlayPause() },
                    contentAlignment = Alignment.Center
                ) {
                    if (isPlaying) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(Color(0x66000000))
                                .border(1.5.dp, Color.White, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("⏸", color = Color.White, fontSize = 11.sp)
                        }
                    }
                }
                Box(modifier = Modifier.weight(0.16f).fillMaxHeight().clickable { onNext() })
            }
        } else {
            // Standard 5-zone horizontal transport: Shuffle | Prev | PLAY/PAUSE | Next | Repeat
            Row(
                modifier = Modifier.placeRect(layout.transport),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .weight(0.18f)
                        .fillMaxHeight()
                        .clickable { onToggleShuffle() },
                    contentAlignment = Alignment.TopEnd
                ) {
                    if (shuffleEnabled) {
                        Box(modifier = Modifier.padding(4.dp).size(8.dp).clip(CircleShape).background(primary).border(1.dp, Color.White, CircleShape))
                    }
                }
                Box(modifier = Modifier.weight(0.19f).fillMaxHeight().clickable { onPrev() })
                Box(
                    modifier = Modifier
                        .weight(0.26f)
                        .fillMaxHeight()
                        .clickable { onPlayPause() },
                    contentAlignment = Alignment.Center
                ) {
                    if (isPlaying) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(Color(0x77000000))
                                .border(1.5.dp, primary, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("⏸", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
                        }
                    }
                }
                Box(modifier = Modifier.weight(0.19f).fillMaxHeight().clickable { onNext() })
                Box(
                    modifier = Modifier
                        .weight(0.18f)
                        .fillMaxHeight()
                        .clickable { onToggleRepeat() },
                    contentAlignment = Alignment.TopEnd
                ) {
                    if (repeatOneEnabled) {
                        Box(modifier = Modifier.padding(4.dp).size(8.dp).clip(CircleShape).background(secondary).border(1.dp, Color.White, CircleShape))
                    }
                }
            }
        }

        // OPTIONAL VOLUME SLIDER OVERLAY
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
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cy = size.height / 2f
                    val tx = (size.width * volume.coerceIn(0f, 1f)).coerceIn(6f, size.width - 6f)
                    drawLine(primary.copy(alpha = 0.7f), Offset(4f, cy), Offset(tx, cy), strokeWidth = 4f, cap = StrokeCap.Round)
                    drawCircle(Color.White, 5f, Offset(tx, cy))
                }
            }
        }

        // 5-BAND LIVE EQ SLIDERS OVERLAY
        val eqIndices = listOf(0, 2, 4, 6, 9)
        Row(
            modifier = Modifier.placeRect(layout.eq),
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
                                if (!eqEnabled) onToggleEqEnabled()
                                onEqBandChange(bandIdx, (frac * 2f - 1f).coerceIn(-1f, 1f))
                            }
                        }
                        .pointerInput(bandIdx) {
                            detectVerticalDragGestures { change, _ ->
                                change.consume()
                                val frac = 1f - (change.position.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                                if (!eqEnabled) onToggleEqEnabled()
                                onEqBandChange(bandIdx, (frac * 2f - 1f).coerceIn(-1f, 1f))
                            }
                        }
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val cx = size.width / 2f
                        val pad = 8f
                        val h = (size.height - pad * 2f).coerceAtLeast(10f)
                        val norm = ((lvl + 1f) / 2f).coerceIn(0f, 1f)
                        val ty = pad + (1f - norm) * h
                        drawLine(
                            brush = Brush.verticalGradient(listOf(primary.copy(alpha = 0.85f), secondary.copy(alpha = 0.85f))),
                            start = Offset(cx, ty),
                            end = Offset(cx, pad + h),
                            strokeWidth = 4.5f,
                            cap = StrokeCap.Round
                        )
                        drawCircle(primary, 6.5f, Offset(cx, ty))
                        drawCircle(Color.White, 2.8f, Offset(cx, ty))
                    }
                }
            }
        }

        // LIVE SCROLLABLE PLAYLIST QUEUE OVERLAY
        Column(
            modifier = Modifier
                .placeRect(layout.queue)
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
                        Text(if (tr.isStream) "LIVE" else formatRemoteTime(tr.durationMs), color = if (isCur) primary else textSecondary, fontFamily = FontFamily.Monospace, fontSize = 8.sp)
                    }
                }
            }
        }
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
