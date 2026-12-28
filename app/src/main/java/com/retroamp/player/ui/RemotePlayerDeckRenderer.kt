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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.retroamp.player.data.InstalledRemotePack
import com.retroamp.player.data.RemotePlayerPackManager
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
 * Universal Archetype-Driven Remote HD Player Deck Renderer.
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
    var crestBmp by remember(spec.slug) { mutableStateOf<ImageBitmap?>(null) }
    var mascotBmp by remember(spec.slug) { mutableStateOf<ImageBitmap?>(null) }
    var medallionBmp by remember(spec.slug) { mutableStateOf<ImageBitmap?>(null) }
    var leftBmp by remember(spec.slug) { mutableStateOf<ImageBitmap?>(null) }
    var rightBmp by remember(spec.slug) { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(spec.slug, pack.localAssets) {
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
                            // Twin analog VU gauges on top + amber spectrum on bottom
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
                            // Bottom spectrum bars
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
                            // Dual glowing neon spline waveforms (CHROME_DOME / NEON_HUD / PASTEL_CRT)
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
                // Track overlay at bottom of screen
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

            // TRANSPORT BAR (Uses HD Play Medallion WebP if present!)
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
