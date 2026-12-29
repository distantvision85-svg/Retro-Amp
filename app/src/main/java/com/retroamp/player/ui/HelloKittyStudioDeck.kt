package com.retroamp.player.ui

import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.retroamp.player.data.Track
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

private fun formatHkTime(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    return "%02d:%02d".format(totalSec / 60L, totalSec % 60L)
}

/**
 * Hello Kitty Studio — High-Craft Native Compose Player Deck.
 * 100% vector-rendered, zero static ghosts, every button, scrub bar, volume slider,
 * 5-band equalizer fader, queue drawer, and navigation icon wired directly to live playback.
 */
@Composable
fun HelloKittyStudioDeck(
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
    eqPresetName: String = "",
    eqBandLabels: List<String> = listOf("60Hz", "230Hz", "910Hz", "4kHz", "14kHz"),
    eqBandLevels: List<Float>,
    liveBands: List<Float>,
    animPhase: Float,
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
    onNext: () -> Unit,
    onSeekMs: (Long) -> Unit,
    onVolumeChange: (Float) -> Unit,
    onToggleMute: (() -> Unit)? = null,
    onToggleShuffle: () -> Unit,
    onToggleRepeat: () -> Unit,
    onToggleEqEnabled: () -> Unit,
    onCycleEqPreset: (() -> Unit)? = null,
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
    // High-contrast Velvet Berry & Iconic Hello Kitty Porcelain/Cherry Palette
    val chassisTop = Color(0xFF1A1021)
    val chassisMid = Color(0xFF130B1A)
    val chassisBottom = Color(0xFF0C0712)
    val cardBg = Color(0xFF1B1224)
    val cardBorder = Color(0xFF4B3059)
    val cherryRed = Color(0xFFFF295C)
    val sakuraPink = Color(0xFFFF66B2)
    val pastelViolet = Color(0xFFC084FC)
    val porcelain = Color(0xFFFFF8FA)
    val mutedRose = Color(0xFFB596B8)

    var showQueueSheet by remember { mutableStateOf(false) }
    var lastNonZeroVolume by remember { mutableStateOf(volume.coerceAtLeast(0.5f)) }
    if (volume > 0.01f) lastNonZeroVolume = volume

    val safeDuration = durationMs.coerceAtLeast(1L)
    val bassEnergy = ((liveBands.getOrElse(0) { 0.08f } + liveBands.getOrElse(1) { 0.08f }) * 0.5f).coerceIn(0f, 1f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(chassisTop, chassisMid, chassisBottom)))
            .systemBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // 1. TOP HEADER BAR (Sparkle/Tools, Vector Hello Kitty + ULTRA-AMP, Scan/Chat/Close)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(38.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    HkHeaderIconButton(
                        active = showToolsDock,
                        accent = sakuraPink,
                        onClick = { onToggleToolsDock?.invoke() ?: onOpenPrefs() }
                    ) { color ->
                        drawHkSparkleIcon(color)
                    }
                    if (!readyUpdateTag.isNullOrBlank() && onInstallReadyUpdate != null) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(cherryRed.copy(alpha = 0.25f))
                                .border(1.dp, cherryRed, RoundedCornerShape(10.dp))
                                .clickable { onInstallReadyUpdate() }
                                .padding(horizontal = 7.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = "UPD",
                                color = porcelain,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                }

                // Centered Hello Kitty Emblem + Glowing ULTRA-AMP Title
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    modifier = Modifier.clickable { showQueueSheet = false }
                ) {
                    Canvas(modifier = Modifier.size(26.dp)) {
                        drawMiniHelloKittyBadge(
                            center = Offset(size.width / 2f, size.height / 2f + 1f),
                            radius = size.minDimension * 0.40f,
                            bowColor = cherryRed,
                            outlineColor = sakuraPink
                        )
                    }
                    Text(
                        text = "ULTRA-AMP",
                        color = porcelain,
                        fontFamily = FontFamily.SansSerif,
                        fontWeight = FontWeight.Black,
                        fontSize = 17.sp,
                        letterSpacing = 1.6.sp
                    )
                }

                // Right quick actions: Device Scan (Search), Chat, Close
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    HkHeaderIconButton(
                        active = false,
                        accent = sakuraPink,
                        onClick = onOpenDeviceScanner
                    ) { color ->
                        drawHkSearchIcon(color)
                    }
                    if (communityEnabled) {
                        HkHeaderIconButton(
                            active = showChat,
                            accent = cherryRed,
                            onClick = onToggleChat
                        ) { color ->
                            drawHkChatIcon(color)
                        }
                    }
                    HkHeaderIconButton(
                        active = false,
                        accent = cherryRed,
                        onClick = onCloseApp
                    ) { color ->
                        drawHkCloseIcon(color)
                    }
                }
            }

            // Optional inline tools dock
            if (showToolsDock && inlineToolsDock != null) {
                inlineToolsDock()
            }

            // MAIN BODY: Either Deck View or Integrated Queue & Library Sheet
            if (showQueueSheet) {
                HkQueueOverlayCard(
                    indexedTracks = indexedTracks,
                    currentIndex = currentIndex,
                    selectedIndex = selectedIndex,
                    isPlaying = isPlaying,
                    animPhase = animPhase,
                    playlistListState = playlistListState,
                    onSelectTrack = onSelectTrack,
                    onPlayTrack = { idx ->
                        onPlayTrack(idx)
                        showQueueSheet = false
                    },
                    onToggleFavorite = onToggleFavorite,
                    onAddFiles = onAddFiles,
                    onOpenDeviceScanner = onOpenDeviceScanner,
                    onOpenUrlDialog = onOpenUrlDialog,
                    onOpenPlaylistDialog = onOpenPlaylistDialog,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                )
            } else {
                // 2. MAIN DECK CARD: Visualizer Stage + NOW PLAYING HUD + Bow Scrub Bar + Glossy Transport
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1.42f)
                        .clip(RoundedCornerShape(20.dp))
                        .background(Brush.verticalGradient(listOf(Color(0xFF1F1429), cardBg, Color(0xFF150D1D))))
                        .border(1.2.dp, cardBorder.copy(alpha = 0.85f), RoundedCornerShape(20.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    // 2A. CHECKERBOARD STAGE + RADIAL RING + VECTOR HELLO KITTY + 32-BAR SPECTRUM
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onOpenFullscreenVis() }
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            // Subtle dark berry checkerboard backdrop
                            val tile = 16.dp.toPx()
                            val cols = (size.width / tile).toInt() + 1
                            val rows = (size.height / tile).toInt() + 1
                            for (r in 0 until rows) {
                                for (c in 0 until cols) {
                                    val col = if ((r + c) % 2 == 0) Color(0xFF1D1326) else Color(0xFF160E1E)
                                    drawRect(col, Offset(c * tile, r * tile), Size(tile + 0.5f, tile + 0.5f))
                                }
                            }

                            // Soft vignette radial glow behind mascot
                            val center = Offset(size.width / 2f, size.height * 0.40f)
                            val baseRadius = (size.minDimension * 0.29f).coerceAtLeast(36f)
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        sakuraPink.copy(alpha = 0.28f + bassEnergy * 0.14f),
                                        pastelViolet.copy(alpha = 0.12f),
                                        Color.Transparent
                                    ),
                                    center = center,
                                    radius = baseRadius * 2.15f
                                ),
                                radius = baseRadius * 2.15f,
                                center = center
                            )

                            // Horizontal laser horizon accent lines flanking the radial ring
                            drawLine(
                                brush = Brush.horizontalGradient(listOf(Color.Transparent, sakuraPink.copy(alpha = 0.65f))),
                                start = Offset(10f, center.y),
                                end = Offset(center.x - baseRadius * 1.15f, center.y),
                                strokeWidth = 2.2f,
                                cap = StrokeCap.Round
                            )
                            drawLine(
                                brush = Brush.horizontalGradient(listOf(pastelViolet.copy(alpha = 0.65f), Color.Transparent)),
                                start = Offset(center.x + baseRadius * 1.15f, center.y),
                                end = Offset(size.width - 10f, center.y),
                                strokeWidth = 2.2f,
                                cap = StrokeCap.Round
                            )

                            // 48-ray radial audio-reactive spectrum ring
                            val rays = 48
                            for (i in 0 until rays) {
                                val angle = (i.toFloat() / rays) * 2.0 * PI - PI / 2.0
                                val band = liveBands[i % liveBands.size]
                                val pulse = 0.55f + 0.45f * sin(animPhase * 0.7f + i * 0.35f)
                                val rayLen = (baseRadius * 0.14f + band * baseRadius * 0.42f * pulse)
                                    .coerceIn(baseRadius * 0.08f, baseRadius * 0.55f)
                                val innerR = baseRadius * 0.96f
                                val sx = center.x + (cos(angle) * innerR).toFloat()
                                val sy = center.y + (sin(angle) * innerR).toFloat()
                                val ex = center.x + (cos(angle) * (innerR + rayLen)).toFloat()
                                val ey = center.y + (sin(angle) * (innerR + rayLen)).toFloat()
                                val rayColor = when (i % 3) {
                                    0 -> cherryRed
                                    1 -> sakuraPink
                                    else -> pastelViolet
                                }
                                drawLine(
                                    color = rayColor.copy(alpha = 0.92f),
                                    start = Offset(sx, sy),
                                    end = Offset(ex, ey),
                                    strokeWidth = 3.2f,
                                    cap = StrokeCap.Round
                                )
                            }

                            // Concentric neon bezel rings
                            drawCircle(
                                brush = Brush.sweepGradient(listOf(cherryRed, sakuraPink, pastelViolet, cherryRed), center),
                                radius = baseRadius * 0.92f,
                                center = center,
                                style = Stroke(width = 3.2f)
                            )
                            drawCircle(
                                color = Color(0xFF140B1C),
                                radius = baseRadius * 0.87f,
                                center = center
                            )
                            drawCircle(
                                color = sakuraPink.copy(alpha = 0.35f),
                                radius = baseRadius * 0.84f,
                                center = center,
                                style = Stroke(width = 1.2f)
                            )

                            // Floating pulsing sparkles inside the medallion
                            drawHkSparkleStar(
                                Offset(center.x - baseRadius * 0.58f, center.y - baseRadius * 0.46f),
                                5.5f + bassEnergy * 2.5f,
                                sakuraPink.copy(alpha = 0.85f)
                            )
                            drawHkSparkleStar(
                                Offset(center.x + baseRadius * 0.60f, center.y + baseRadius * 0.38f),
                                4.5f + bassEnergy * 2f,
                                pastelViolet.copy(alpha = 0.85f)
                            )
                            drawHkSparkleStar(
                                Offset(center.x - baseRadius * 0.56f, center.y + baseRadius * 0.42f),
                                3.8f,
                                porcelain.copy(alpha = 0.75f)
                            )

                            // Beat-reactive Vector Hello Kitty Mascot (100% crisp Canvas paths)
                            val bounceScale = 1f + if (isPlaying) bassEnergy * 0.065f else 0f
                            val bobY = if (isPlaying) sin(animPhase * 0.9f) * 2.5f else 0f
                            val isBlinking = (animPhase % 16f) > 15.4f
                            withTransform({
                                scale(bounceScale, bounceScale, pivot = center)
                                translate(top = bobY)
                            }) {
                                drawHelloKittyMascot(
                                    center = Offset(center.x, center.y + baseRadius * 0.06f),
                                    headRadius = baseRadius * 0.54f,
                                    bowColor = cherryRed,
                                    bowHighlight = Color(0xFFFF8AA8),
                                    outlineColor = Color(0xFF2B122B),
                                    isBlinking = isBlinking
                                )
                            }

                            // Bottom 32-bar full-width glowing vertical spectrum
                            val barCount = 32
                            val gap = 2.6f
                            val barW = ((size.width - gap * (barCount + 1)) / barCount).coerceAtLeast(2f)
                            val bottomY = size.height - 2f
                            val maxBarH = size.height * 0.25f
                            for (i in 0 until barCount) {
                                val band = liveBands[i % liveBands.size]
                                val wave = 0.62f + 0.38f * abs(sin(i * 0.42f + animPhase * 0.55f))
                                val h = (band * maxBarH * wave).coerceIn(5f, maxBarH)
                                val bx = gap + i * (barW + gap)
                                drawRoundRect(
                                    brush = Brush.verticalGradient(
                                        colors = listOf(cherryRed, sakuraPink, pastelViolet, Color(0xFF4A2078)),
                                        startY = bottomY - h,
                                        endY = bottomY
                                    ),
                                    topLeft = Offset(bx, bottomY - h),
                                    size = Size(barW, h),
                                    cornerRadius = CornerRadius(3f, 3f)
                                )
                            }
                        }

                        // Top-right Favorite Heart Toggle (interactive!)
                        if (activeTrack != null && onToggleFavorite != null) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(8.dp)
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xAA160C1F))
                                    .border(
                                        1.dp,
                                        if (activeTrack.isFavorite) cherryRed else cardBorder,
                                        CircleShape
                                    )
                                    .clickable { onToggleFavorite(activeTrack) },
                                contentAlignment = Alignment.Center
                            ) {
                                Canvas(modifier = Modifier.size(15.dp)) {
                                    drawHkHeart(
                                        center = Offset(size.width / 2f, size.height / 2f),
                                        radius = size.minDimension * 0.44f,
                                        color = if (activeTrack.isFavorite) cherryRed else mutedRose,
                                        filled = activeTrack.isFavorite
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    // 2B. CENTERED NOW PLAYING HUD + INTERACTIVE BOW SCRUB BAR
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = when {
                                activeTrack == null -> "HELLO KITTY STUDIO • READY"
                                isPlaying -> "NOW PLAYING"
                                else -> "PAUSED"
                            },
                            color = mutedRose,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 9.sp,
                            letterSpacing = 1.6.sp
                        )
                        Text(
                            text = (activeTrack?.title ?: "HELLO KITTY STUDIO").uppercase(),
                            color = porcelain,
                            fontFamily = FontFamily.SansSerif,
                            fontWeight = FontWeight.Black,
                            fontSize = 16.sp,
                            maxLines = 1,
                            modifier = Modifier.basicMarquee()
                        )
                        val subtitleText = activeLyric?.takeIf { it.isNotBlank() }
                            ?: activeTrack?.let {
                                val artist = it.artist.ifBlank { "ULTRA-AMP" }
                                val extra = if (it.bitrateKbps > 0) "${it.bitrateKbps}KBPS" else "HI-FI"
                                "$artist • $extra"
                            }
                            ?: "TAP QUEUE BELOW TO ADD MUSIC"
                        Text(
                            text = subtitleText.uppercase(),
                            color = sakuraPink,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        // Interactive Bow-Thumb Seekbar (Tap + Drag)
                        val latestDuration by rememberUpdatedState(safeDuration)
                        val latestOnSeek by rememberUpdatedState(onSeekMs)
                        val isStream = activeTrack?.isStream == true
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(26.dp)
                                .pointerInput(isStream) {
                                    if (!isStream) {
                                        detectTapGestures { pos ->
                                            val frac = (pos.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                            latestOnSeek((frac * latestDuration).toLong())
                                        }
                                    }
                                }
                                .pointerInput(isStream) {
                                    if (!isStream) {
                                        detectHorizontalDragGestures { change, _ ->
                                            change.consume()
                                            val frac = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                            latestOnSeek((frac * latestDuration).toLong())
                                        }
                                    }
                                }
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val cy = size.height / 2f
                                val padX = 12f
                                val trackW = (size.width - padX * 2f).coerceAtLeast(1f)
                                val thumbX = padX + trackW * progress.coerceIn(0f, 1f)

                                // Recessed track background
                                drawLine(
                                    color = Color(0xFF2E1E3E),
                                    start = Offset(padX, cy),
                                    end = Offset(size.width - padX, cy),
                                    strokeWidth = 6.5f,
                                    cap = StrokeCap.Round
                                )
                                // Glowing active progress fill
                                drawLine(
                                    brush = Brush.horizontalGradient(listOf(pastelViolet, sakuraPink, cherryRed)),
                                    start = Offset(padX, cy),
                                    end = Offset(thumbX, cy),
                                    strokeWidth = 6.5f,
                                    cap = StrokeCap.Round
                                )
                                // Soft halo + crisp Hello Kitty Bow Thumb
                                drawCircle(cherryRed.copy(alpha = 0.34f), 13.5f, Offset(thumbX, cy))
                                drawHkBowThumb(
                                    center = Offset(thumbX, cy),
                                    scale = 1.05f,
                                    bowColor = cherryRed,
                                    highlight = porcelain
                                )
                            }
                        }

                        // Elapsed & Remaining Timestamps
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (isStream) "LIVE" else formatHkTime(positionMs),
                                color = mutedRose,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 9.5.sp
                            )
                            val remMs = (durationMs - positionMs).coerceAtLeast(0L)
                            Text(
                                text = if (isStream) "STREAM" else "-${formatHkTime(remMs)}",
                                color = mutedRose,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 9.5.sp
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    // 2C. GLOSSY PILL TRANSPORT CONTROLS (Shuffle, Prev, Play/Pause, Next, Repeat)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        HkGlossyTransportButton(
                            width = 38.dp,
                            height = 38.dp,
                            isCircular = true,
                            active = shuffleEnabled,
                            primary = sakuraPink,
                            secondary = pastelViolet,
                            onClick = onToggleShuffle
                        ) { color ->
                            drawHkShuffleIcon(color)
                        }

                        HkGlossyTransportButton(
                            width = 58.dp,
                            height = 42.dp,
                            isCircular = false,
                            active = false,
                            primary = sakuraPink,
                            secondary = pastelViolet,
                            onClick = onPrev
                        ) { color ->
                            drawHkPrevIcon(color)
                        }

                        // Oversized Center Play / Pause Glossy Pill
                        HkGlossyTransportButton(
                            width = 96.dp,
                            height = 50.dp,
                            isCircular = false,
                            active = isPlaying,
                            isPrimaryPlay = true,
                            primary = cherryRed,
                            secondary = sakuraPink,
                            onClick = onPlayPause
                        ) { color ->
                            if (isPlaying) {
                                drawHkPauseIcon(color)
                            } else {
                                drawHkPlayIcon(color)
                            }
                        }

                        HkGlossyTransportButton(
                            width = 58.dp,
                            height = 42.dp,
                            isCircular = false,
                            active = false,
                            primary = sakuraPink,
                            secondary = pastelViolet,
                            onClick = onNext
                        ) { color ->
                            drawHkNextIcon(color)
                        }

                        HkGlossyTransportButton(
                            width = 38.dp,
                            height = 38.dp,
                            isCircular = true,
                            active = repeatOneEnabled,
                            primary = sakuraPink,
                            secondary = pastelViolet,
                            onClick = onToggleRepeat
                        ) { color ->
                            drawHkRepeatIcon(color, repeatOneEnabled)
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    // 2D. SLIM INTEGRATED VOLUME BAR (Mute toggle + draggable slider + %)
                    val latestVolChange by rememberUpdatedState(onVolumeChange)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .clickable {
                                    if (onToggleMute != null) {
                                        onToggleMute()
                                    } else {
                                        if (volume > 0.01f) onVolumeChange(0f) else onVolumeChange(lastNonZeroVolume)
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Canvas(modifier = Modifier.size(16.dp)) {
                                drawHkSpeakerIcon(
                                    color = if (volume <= 0.01f) mutedRose else sakuraPink,
                                    muted = volume <= 0.01f
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(20.dp)
                                .pointerInput(Unit) {
                                    detectTapGestures { pos ->
                                        latestVolChange((pos.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f))
                                    }
                                }
                                .pointerInput(Unit) {
                                    detectHorizontalDragGestures { change, _ ->
                                        change.consume()
                                        latestVolChange((change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f))
                                    }
                                }
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val cy = size.height / 2f
                                val padX = 7f
                                val trackW = (size.width - padX * 2f).coerceAtLeast(1f)
                                val tx = padX + trackW * volume.coerceIn(0f, 1f)
                                drawLine(
                                    Color(0xFF2D1D3D),
                                    Offset(padX, cy),
                                    Offset(size.width - padX, cy),
                                    strokeWidth = 4.5f,
                                    cap = StrokeCap.Round
                                )
                                drawLine(
                                    Brush.horizontalGradient(listOf(pastelViolet, sakuraPink)),
                                    Offset(padX, cy),
                                    Offset(tx, cy),
                                    strokeWidth = 4.5f,
                                    cap = StrokeCap.Round
                                )
                                drawCircle(porcelain, 5.5f, Offset(tx, cy))
                                drawCircle(cherryRed, 5.5f, Offset(tx, cy), style = Stroke(1.6f))
                            }
                        }

                        Text(
                            text = "${(volume * 100).toInt()}%",
                            color = mutedRose,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 9.sp,
                            modifier = Modifier.width(30.dp),
                            textAlign = TextAlign.End
                        )
                    }
                }

                // 3. RECESSED 5-BAND EQUALIZER MODULE (Matches concept layout with full interactivity)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(176.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Brush.verticalGradient(listOf(Color(0xFF1F1429), Color(0xFF150E1E))))
                        .border(1.2.dp, cardBorder.copy(alpha = 0.85f), RoundedCornerShape(18.dp))
                ) {
                    // Decorative subtle corner flourishes in Canvas
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val flourishColor = cardBorder.copy(alpha = 0.65f)
                        val m = 10.dp.toPx()
                        val s = 11.dp.toPx()
                        // Top-left & top-right corner brackets
                        drawLine(flourishColor, Offset(m, m), Offset(m + s, m), 1.6f, StrokeCap.Round)
                        drawLine(flourishColor, Offset(m, m), Offset(m, m + s), 1.6f, StrokeCap.Round)
                        drawLine(flourishColor, Offset(size.width - m, m), Offset(size.width - m - s, m), 1.6f, StrokeCap.Round)
                        drawLine(flourishColor, Offset(size.width - m, m), Offset(size.width - m, m + s), 1.6f, StrokeCap.Round)
                        // Bottom-left & bottom-right corner brackets
                        drawLine(flourishColor, Offset(m, size.height - m), Offset(m + s, size.height - m), 1.6f, StrokeCap.Round)
                        drawLine(flourishColor, Offset(m, size.height - m), Offset(m, size.height - m - s), 1.6f, StrokeCap.Round)
                        drawLine(flourishColor, Offset(size.width - m, size.height - m), Offset(size.width - m - s, size.height - m), 1.6f, StrokeCap.Round)
                        drawLine(flourishColor, Offset(size.width - m, size.height - m), Offset(size.width - m, size.height - m - s), 1.6f, StrokeCap.Round)
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        // Top Beveled EQ Header Pill (Tap to toggle EQ ON/OFF, optional preset button)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (eqEnabled) Color(0xFF2D1938) else Color(0xFF1D1326))
                                    .border(
                                        1.dp,
                                        if (eqEnabled) sakuraPink.copy(alpha = 0.85f) else cardBorder,
                                        RoundedCornerShape(10.dp)
                                    )
                                    .clickable { onToggleEqEnabled() }
                                    .padding(horizontal = 12.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(if (eqEnabled) cherryRed else Color(0xFF564463))
                                )
                                Text(
                                    text = if (eqEnabled) "5-BAND EQUALIZER" else "5-BAND EQ (OFF)",
                                    color = if (eqEnabled) porcelain else mutedRose,
                                    fontFamily = FontFamily.SansSerif,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp,
                                    letterSpacing = 1.1.sp
                                )
                            }

                            if (onCycleEqPreset != null && eqPresetName.isNotBlank()) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color(0xFF241630))
                                        .border(1.dp, cardBorder, RoundedCornerShape(8.dp))
                                        .clickable { onCycleEqPreset() }
                                        .padding(horizontal = 7.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = eqPresetName.uppercase(),
                                        color = sakuraPink,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 8.5.sp,
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        // 5 Illuminated Vertical Faders with +12dB / 0dB / -12dB Scale Labels
                        val defaultLabels = listOf("60Hz", "230Hz", "910Hz", "4kHz", "14kHz")
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Left dB scale column
                            Column(
                                modifier = Modifier
                                    .width(30.dp)
                                    .fillMaxHeight()
                                    .padding(top = 18.dp, bottom = 6.dp),
                                verticalArrangement = Arrangement.SpaceBetween,
                                horizontalAlignment = Alignment.End
                            ) {
                                Text("+12dB", color = mutedRose.copy(alpha = 0.78f), fontSize = 7.5.sp, fontFamily = FontFamily.Monospace)
                                Text("0dB", color = mutedRose.copy(alpha = 0.78f), fontSize = 7.5.sp, fontFamily = FontFamily.Monospace)
                                Text("-12dB", color = mutedRose.copy(alpha = 0.78f), fontSize = 7.5.sp, fontFamily = FontFamily.Monospace)
                            }

                            // 5 Interactive EQ Fader Columns
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight(),
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                for (bandIdx in 0 until 5) {
                                    val label = eqBandLabels.getOrElse(bandIdx) { defaultLabels[bandIdx] }
                                    val level = eqBandLevels.getOrElse(bandIdx) { 0.5f }.coerceIn(0f, 1f)
                                    HkEqSliderColumn(
                                        label = label,
                                        level = level,
                                        enabled = eqEnabled,
                                        cherryRed = cherryRed,
                                        sakuraPink = sakuraPink,
                                        pastelViolet = pastelViolet,
                                        onChange = { newVal -> onEqBandChange(bandIdx, newVal) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                    )
                                }
                            }

                            // Right dB scale column
                            Column(
                                modifier = Modifier
                                    .width(30.dp)
                                    .fillMaxHeight()
                                    .padding(top = 18.dp, bottom = 6.dp),
                                verticalArrangement = Arrangement.SpaceBetween,
                                horizontalAlignment = Alignment.Start
                            ) {
                                Text("+12dB", color = mutedRose.copy(alpha = 0.78f), fontSize = 7.5.sp, fontFamily = FontFamily.Monospace)
                                Text("0dB", color = mutedRose.copy(alpha = 0.78f), fontSize = 7.5.sp, fontFamily = FontFamily.Monospace)
                                Text("-12dB", color = mutedRose.copy(alpha = 0.78f), fontSize = 7.5.sp, fontFamily = FontFamily.Monospace)
                            }
                        }
                    }
                }
            }

            // 4. BOTTOM NAVIGATION BAR (4 Working Icons: Deck, Visualizer, Queue, Settings)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFF160E20))
                    .border(1.dp, cardBorder.copy(alpha = 0.75f), RoundedCornerShape(16.dp))
                    .padding(horizontal = 10.dp),
                horizontalArrangement = Arrangement.SpaceAround,
                verticalAlignment = Alignment.CenterVertically
            ) {
                HkBottomNavItem(
                    active = !showQueueSheet,
                    accent = sakuraPink,
                    badge = null,
                    onClick = { showQueueSheet = false }
                ) { color ->
                    drawMiniHelloKittyBadge(
                        center = Offset(size.width / 2f, size.height / 2f + 1f),
                        radius = size.minDimension * 0.42f,
                        bowColor = if (!showQueueSheet) cherryRed else color,
                        outlineColor = color
                    )
                }

                HkBottomNavItem(
                    active = false,
                    accent = sakuraPink,
                    badge = null,
                    onClick = onOpenFullscreenVis
                ) { color ->
                    drawHkWaveNavIcon(color)
                }

                HkBottomNavItem(
                    active = showQueueSheet,
                    accent = sakuraPink,
                    badge = if (indexedTracks.isNotEmpty()) "${indexedTracks.size}" else null,
                    onClick = { showQueueSheet = !showQueueSheet }
                ) { color ->
                    drawHkQueueNavIcon(color)
                }

                HkBottomNavItem(
                    active = false,
                    accent = sakuraPink,
                    badge = null,
                    onClick = onOpenPrefs
                ) { color ->
                    drawHkSlidersNavIcon(color)
                }
            }
        }
    }
}

@Composable
private fun HkEqSliderColumn(
    label: String,
    level: Float,
    enabled: Boolean,
    cherryRed: Color,
    sakuraPink: Color,
    pastelViolet: Color,
    onChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val latestOnChange by rememberUpdatedState(onChange)
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            color = if (enabled) Color(0xFFEBD6F0) else Color(0xFF8A7294),
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.SemiBold,
            fontSize = 9.5.sp,
            maxLines = 1
        )
        Spacer(modifier = Modifier.height(3.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .pointerInput(Unit) {
                    detectTapGestures { pos ->
                        val v = (1f - (pos.y / size.height.coerceAtLeast(1))).coerceIn(0f, 1f)
                        latestOnChange(v)
                    }
                }
                .pointerInput(Unit) {
                    detectVerticalDragGestures { change, _ ->
                        change.consume()
                        val v = (1f - (change.position.y / size.height.coerceAtLeast(1))).coerceIn(0f, 1f)
                        latestOnChange(v)
                    }
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cx = size.width / 2f
                val padY = 8f
                val trackTop = padY
                val trackBottom = size.height - padY
                val trackH = (trackBottom - trackTop).coerceAtLeast(1f)
                val thumbY = trackBottom - trackH * level.coerceIn(0f, 1f)

                // Graduated tick marks on both sides of the slider channel
                val ticks = 9
                for (t in 0..ticks) {
                    val ty = trackTop + (trackH * t / ticks)
                    val isMajor = t == 0 || t == ticks / 2 || t == ticks
                    val tw = if (isMajor) 5.5f else 3.2f
                    val tickCol = if (isMajor) Color(0xFF7B5E8E) else Color(0xFF4C355C)
                    drawLine(tickCol, Offset(cx - 8f - tw, ty), Offset(cx - 8f, ty), 1.1f)
                    drawLine(tickCol, Offset(cx + 8f, ty), Offset(cx + 8f + tw, ty), 1.1f)
                }

                // Recessed vertical track slot
                drawRoundRect(
                    color = Color(0xFF0E0815),
                    topLeft = Offset(cx - 4.5f, trackTop),
                    size = Size(9f, trackH),
                    cornerRadius = CornerRadius(4.5f, 4.5f)
                )
                drawRoundRect(
                    color = Color(0xFF3A264A),
                    topLeft = Offset(cx - 4.5f, trackTop),
                    size = Size(9f, trackH),
                    cornerRadius = CornerRadius(4.5f, 4.5f),
                    style = Stroke(1f)
                )

                // Illuminated vertical fill bar
                val fillH = (trackBottom - thumbY).coerceAtLeast(2f)
                val fillColors = if (enabled) {
                    listOf(cherryRed, sakuraPink, pastelViolet)
                } else {
                    listOf(Color(0xFF5A4866), Color(0xFF42344D))
                }
                drawRoundRect(
                    brush = Brush.verticalGradient(fillColors, startY = thumbY, endY = trackBottom),
                    topLeft = Offset(cx - 3.2f, thumbY),
                    size = Size(6.4f, fillH),
                    cornerRadius = CornerRadius(3.2f, 3.2f)
                )

                // Glossy horizontal fader cap
                val capW = 24f
                val capH = 11f
                if (enabled) {
                    drawRoundRect(
                        color = sakuraPink.copy(alpha = 0.30f),
                        topLeft = Offset(cx - capW / 2f - 2f, thumbY - capH / 2f - 2f),
                        size = Size(capW + 4f, capH + 4f),
                        cornerRadius = CornerRadius(6f, 6f)
                    )
                }
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        listOf(Color(0xFF4A3358), Color(0xFF21142B)),
                        startY = thumbY - capH / 2f,
                        endY = thumbY + capH / 2f
                    ),
                    topLeft = Offset(cx - capW / 2f, thumbY - capH / 2f),
                    size = Size(capW, capH),
                    cornerRadius = CornerRadius(5f, 5f)
                )
                drawRoundRect(
                    color = if (enabled) sakuraPink else Color(0xFF6B5678),
                    topLeft = Offset(cx - capW / 2f, thumbY - capH / 2f),
                    size = Size(capW, capH),
                    cornerRadius = CornerRadius(5f, 5f),
                    style = Stroke(1.3f)
                )
                // Glowing center indicator line on cap
                drawLine(
                    color = if (enabled) Color(0xFFFFD6E8) else Color(0xFF8C7899),
                    start = Offset(cx - capW * 0.28f, thumbY),
                    end = Offset(cx + capW * 0.28f, thumbY),
                    strokeWidth = 2f,
                    cap = StrokeCap.Round
                )
            }
        }
    }
}

@Composable
private fun HkGlossyTransportButton(
    width: Dp,
    height: Dp,
    isCircular: Boolean,
    active: Boolean,
    isPrimaryPlay: Boolean = false,
    primary: Color,
    secondary: Color,
    onClick: () -> Unit,
    iconDraw: DrawScope.(Color) -> Unit
) {
    val shape = if (isCircular) CircleShape else RoundedCornerShape(height / 2)
    val borderBrush = if (active || isPrimaryPlay) {
        Brush.horizontalGradient(listOf(primary, secondary, primary))
    } else {
        Brush.horizontalGradient(listOf(Color(0xFF6E4B82), Color(0xFF9E62A8), Color(0xFF6E4B82)))
    }
    val bgBrush = if (isPrimaryPlay) {
        Brush.verticalGradient(
            listOf(
                Color(0xFF3E2248),
                Color(0xFF1D0F26),
                Color(0xFF2A1436)
            )
        )
    } else {
        Brush.verticalGradient(
            listOf(
                Color(0xFF2E1E3A),
                Color(0xFF170E20),
                Color(0xFF22142E)
            )
        )
    }

    Box(
        modifier = Modifier
            .width(width)
            .height(height)
            .clip(shape)
            .background(bgBrush)
            .border(if (isPrimaryPlay || active) 1.8.dp else 1.2.dp, borderBrush, shape)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        // Specular top glass sheen
        Canvas(modifier = Modifier.fillMaxSize()) {
            val sheenH = size.height * 0.42f
            drawRoundRect(
                brush = Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = if (isPrimaryPlay) 0.24f else 0.14f), Color.Transparent),
                    startY = 2f,
                    endY = sheenH
                ),
                topLeft = Offset(size.width * 0.14f, 2f),
                size = Size(size.width * 0.72f, sheenH),
                cornerRadius = CornerRadius(sheenH, sheenH)
            )
        }
        Canvas(modifier = Modifier.size(if (isPrimaryPlay) 24.dp else 18.dp)) {
            val iconCol = when {
                isPrimaryPlay -> Color(0xFFFFF8FA)
                active -> primary
                else -> Color(0xFFFF7CB8)
            }
            iconDraw(iconCol)
        }
    }
}

@Composable
private fun HkHeaderIconButton(
    active: Boolean,
    accent: Color,
    onClick: () -> Unit,
    iconDraw: DrawScope.(Color) -> Unit
) {
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(CircleShape)
            .background(if (active) accent.copy(alpha = 0.22f) else Color(0xFF1E1328))
            .border(1.dp, if (active) accent else Color(0xFF473056), CircleShape)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(16.dp)) {
            iconDraw(if (active) accent else Color(0xFFD8B8E0))
        }
    }
}

@Composable
private fun HkBottomNavItem(
    active: Boolean,
    accent: Color,
    badge: String?,
    onClick: () -> Unit,
    iconDraw: DrawScope.(Color) -> Unit
) {
    Box(
        modifier = Modifier
            .height(36.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (active) accent.copy(alpha = 0.16f) else Color.Transparent)
            .clickable { onClick() }
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Canvas(modifier = Modifier.size(21.dp)) {
                iconDraw(if (active) accent else Color(0xFF9A7FA8))
            }
            if (!badge.isNullOrBlank()) {
                Text(
                    text = badge,
                    color = if (active) Color(0xFFFFF8FA) else Color(0xFFB596B8),
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.sp
                )
            }
        }
    }
}

@Composable
private fun HkQueueOverlayCard(
    indexedTracks: List<Pair<Int, Track>>,
    currentIndex: Int,
    selectedIndex: Int,
    isPlaying: Boolean,
    animPhase: Float,
    playlistListState: LazyListState,
    onSelectTrack: (Int) -> Unit,
    onPlayTrack: (Int) -> Unit,
    onToggleFavorite: ((Track) -> Unit)?,
    onAddFiles: () -> Unit,
    onOpenDeviceScanner: () -> Unit,
    onOpenUrlDialog: () -> Unit,
    onOpenPlaylistDialog: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cherryRed = Color(0xFFFF295C)
    val sakuraPink = Color(0xFFFF66B2)
    val porcelain = Color(0xFFFFF8FA)
    val mutedRose = Color(0xFFB596B8)

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(Color(0xFF191022))
            .border(1.2.dp, Color(0xFF4B3059), RoundedCornerShape(20.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "KITTY QUEUE (${indexedTracks.size})",
                color = porcelain,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 11.sp
            )
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                HkMiniActionPill("+FILES", sakuraPink, onAddFiles)
                HkMiniActionPill("SCAN", sakuraPink, onOpenDeviceScanner)
                HkMiniActionPill("URL", sakuraPink, onOpenUrlDialog)
                HkMiniActionPill("LISTS", cherryRed, onOpenPlaylistDialog)
            }
        }

        if (indexedTracks.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "No tracks loaded yet.\nTap +FILES, SCAN, or URL above to add music.",
                    color = mutedRose,
                    fontSize = 12.sp,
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
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                when {
                                    isCurrent -> cherryRed.copy(alpha = 0.22f)
                                    isSelected -> sakuraPink.copy(alpha = 0.12f)
                                    else -> Color(0xFF21162E)
                                }
                            )
                            .border(
                                1.dp,
                                if (isCurrent) sakuraPink.copy(alpha = 0.7f) else Color.Transparent,
                                RoundedCornerShape(10.dp)
                            )
                            .clickable {
                                onSelectTrack(idx)
                                onPlayTrack(idx)
                            }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (isCurrent && isPlaying) {
                            Canvas(modifier = Modifier.size(14.dp)) {
                                for (b in 0 until 3) {
                                    val h = (0.3f + 0.7f * abs(sin(animPhase * 1.1f + b * 1.4f))) * size.height
                                    drawRoundRect(
                                        color = cherryRed,
                                        topLeft = Offset(b * 5f, size.height - h),
                                        size = Size(3.2f, h),
                                        cornerRadius = CornerRadius(1.5f, 1.5f)
                                    )
                                }
                            }
                        } else {
                            Text(
                                text = "%02d".format(idx + 1),
                                color = if (isCurrent) sakuraPink else mutedRose,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = track.title,
                                color = porcelain,
                                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (track.artist.isNotBlank()) {
                                Text(
                                    text = track.artist,
                                    color = mutedRose,
                                    fontSize = 10.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        if (onToggleFavorite != null) {
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .clickable { onToggleFavorite(track) },
                                contentAlignment = Alignment.Center
                            ) {
                                Canvas(modifier = Modifier.size(13.dp)) {
                                    drawHkHeart(
                                        center = Offset(size.width / 2f, size.height / 2f),
                                        radius = size.minDimension * 0.44f,
                                        color = if (track.isFavorite) cherryRed else mutedRose,
                                        filled = track.isFavorite
                                    )
                                }
                            }
                        }

                        Text(
                            text = if (track.isStream) "LIVE" else formatHkTime(track.durationMs),
                            color = mutedRose,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HkMiniActionPill(label: String, accent: Color, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(accent.copy(alpha = 0.16f))
            .border(1.dp, accent.copy(alpha = 0.65f), RoundedCornerShape(8.dp))
            .clickable { onClick() }
            .padding(horizontal = 7.dp, vertical = 3.dp)
    ) {
        Text(
            text = label,
            color = Color(0xFFFFF8FA),
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 9.sp
        )
    }
}

// ============================================================================
// CUSTOM VECTOR ART PRIMITIVES (Hello Kitty Mascot, Signature Bow, Crisp Icons)
// ============================================================================

private fun DrawScope.drawHelloKittyMascot(
    center: Offset,
    headRadius: Float,
    bowColor: Color,
    bowHighlight: Color,
    outlineColor: Color,
    isBlinking: Boolean
) {
    val headW = headRadius * 2.18f
    val headH = headRadius * 1.66f
    val headTopLeft = Offset(center.x - headW / 2f, center.y - headH / 2f)

    // Left & Right pointed cat ears
    val leftEar = Path().apply {
        moveTo(center.x - headW * 0.42f, center.y - headH * 0.18f)
        quadraticBezierTo(
            center.x - headW * 0.46f,
            center.y - headH * 0.78f,
            center.x - headW * 0.34f,
            center.y - headH * 0.76f
        )
        quadraticBezierTo(
            center.x - headW * 0.16f,
            center.y - headH * 0.72f,
            center.x - headW * 0.11f,
            center.y - headH * 0.44f
        )
        close()
    }
    val rightEar = Path().apply {
        moveTo(center.x + headW * 0.42f, center.y - headH * 0.18f)
        quadraticBezierTo(
            center.x + headW * 0.46f,
            center.y - headH * 0.78f,
            center.x + headW * 0.34f,
            center.y - headH * 0.76f
        )
        quadraticBezierTo(
            center.x + headW * 0.16f,
            center.y - headH * 0.72f,
            center.x + headW * 0.11f,
            center.y - headH * 0.44f
        )
        close()
    }

    val porcelain = Color(0xFFFFF9FB)
    drawPath(leftEar, porcelain)
    drawPath(leftEar, outlineColor, style = Stroke(headRadius * 0.085f, join = StrokeJoin.Round))
    drawPath(rightEar, porcelain)
    drawPath(rightEar, outlineColor, style = Stroke(headRadius * 0.085f, join = StrokeJoin.Round))

    // Soft pastel inner ear triangles
    val innerLeftEar = Path().apply {
        moveTo(center.x - headW * 0.35f, center.y - headH * 0.32f)
        lineTo(center.x - headW * 0.33f, center.y - headH * 0.62f)
        lineTo(center.x - headW * 0.19f, center.y - headH * 0.44f)
        close()
    }
    drawPath(innerLeftEar, Color(0xFFFFC1DA))

    // Oval porcelain white face
    drawOval(porcelain, topLeft = headTopLeft, size = Size(headW, headH))
    drawOval(
        color = outlineColor,
        topLeft = headTopLeft,
        size = Size(headW, headH),
        style = Stroke(width = headRadius * 0.085f)
    )

    // Rosy blush cheeks
    drawOval(
        color = Color(0xFFFF85B8).copy(alpha = 0.48f),
        topLeft = Offset(center.x - headW * 0.35f, center.y + headH * 0.08f),
        size = Size(headW * 0.14f, headH * 0.11f)
    )
    drawOval(
        color = Color(0xFFFF85B8).copy(alpha = 0.48f),
        topLeft = Offset(center.x + headW * 0.21f, center.y + headH * 0.08f),
        size = Size(headW * 0.14f, headH * 0.11f)
    )

    // Eyes (expressive ovals or cute blink arcs)
    val eyeY = center.y + headH * 0.01f
    val eyeOffsetX = headW * 0.22f
    if (isBlinking) {
        val eyeStroke = Stroke(width = headRadius * 0.07f, cap = StrokeCap.Round)
        drawLine(outlineColor, Offset(center.x - eyeOffsetX - 5f, eyeY), Offset(center.x - eyeOffsetX + 5f, eyeY), eyeStroke.width, StrokeCap.Round)
        drawLine(outlineColor, Offset(center.x + eyeOffsetX - 5f, eyeY), Offset(center.x + eyeOffsetX + 5f, eyeY), eyeStroke.width, StrokeCap.Round)
    } else {
        val ew = headRadius * 0.17f
        val eh = headRadius * 0.24f
        drawOval(outlineColor, Offset(center.x - eyeOffsetX - ew / 2f, eyeY - eh / 2f), Size(ew, eh))
        drawOval(outlineColor, Offset(center.x + eyeOffsetX - ew / 2f, eyeY - eh / 2f), Size(ew, eh))
        // Tiny white specular eye catchlights
        drawCircle(Color.White, ew * 0.22f, Offset(center.x - eyeOffsetX - ew * 0.14f, eyeY - eh * 0.20f))
        drawCircle(Color.White, ew * 0.22f, Offset(center.x + eyeOffsetX - ew * 0.14f, eyeY - eh * 0.20f))
    }

    // Golden-yellow oval nose
    val nw = headRadius * 0.24f
    val nh = headRadius * 0.16f
    val noseCenter = Offset(center.x, center.y + headH * 0.14f)
    drawOval(Color(0xFFFFD147), Offset(noseCenter.x - nw / 2f, noseCenter.y - nh / 2f), Size(nw, nh))
    drawOval(outlineColor, Offset(noseCenter.x - nw / 2f, noseCenter.y - nh / 2f), Size(nw, nh), style = Stroke(headRadius * 0.055f))

    // 6 Crisp Whiskers (3 left, 3 right)
    val whiskStroke = headRadius * 0.068f
    val leftAngles = listOf(-0.16f, 0.02f, 0.20f)
    for (i in 0 until 3) {
        val wy = center.y + (i - 1) * headH * 0.13f + headH * 0.06f
        val slope = leftAngles[i] * headRadius
        drawLine(
            outlineColor,
            Offset(center.x - headW * 0.43f, wy),
            Offset(center.x - headW * 0.62f, wy + slope),
            whiskStroke,
            StrokeCap.Round
        )
        drawLine(
            outlineColor,
            Offset(center.x + headW * 0.43f, wy),
            Offset(center.x + headW * 0.62f, wy + slope),
            whiskStroke,
            StrokeCap.Round
        )
    }

    // Signature Ruby-Red Double-Loop Bow on her left ear (viewer's right)
    val bowCenter = Offset(center.x + headW * 0.24f, center.y - headH * 0.41f)
    withTransform({
        rotate(degrees = 24f, pivot = bowCenter)
    }) {
        val bw = headRadius * 0.56f
        val bh = headRadius * 0.36f
        // Left loop
        drawOval(
            brush = Brush.radialGradient(listOf(bowHighlight, bowColor), Offset(bowCenter.x - bw * 0.42f, bowCenter.y - bh * 0.15f), bw),
            topLeft = Offset(bowCenter.x - bw * 0.92f, bowCenter.y - bh * 0.54f),
            size = Size(bw * 0.88f, bh * 1.08f)
        )
        drawOval(
            outlineColor,
            topLeft = Offset(bowCenter.x - bw * 0.92f, bowCenter.y - bh * 0.54f),
            size = Size(bw * 0.88f, bh * 1.08f),
            style = Stroke(headRadius * 0.065f)
        )
        // Right loop
        drawOval(
            brush = Brush.radialGradient(listOf(bowHighlight, bowColor), Offset(bowCenter.x + bw * 0.42f, bowCenter.y - bh * 0.15f), bw),
            topLeft = Offset(bowCenter.x + bw * 0.04f, bowCenter.y - bh * 0.54f),
            size = Size(bw * 0.88f, bh * 1.08f)
        )
        drawOval(
            outlineColor,
            topLeft = Offset(bowCenter.x + bw * 0.04f, bowCenter.y - bh * 0.54f),
            size = Size(bw * 0.88f, bh * 1.08f),
            style = Stroke(headRadius * 0.065f)
        )
        // Inner pleats
        drawCircle(bowHighlight.copy(alpha = 0.55f), bh * 0.18f, Offset(bowCenter.x - bw * 0.34f, bowCenter.y))
        drawCircle(bowHighlight.copy(alpha = 0.55f), bh * 0.18f, Offset(bowCenter.x + bw * 0.34f, bowCenter.y))
        // Center bow knot
        drawCircle(bowColor, bh * 0.34f, bowCenter)
        drawCircle(outlineColor, bh * 0.34f, bowCenter, style = Stroke(headRadius * 0.065f))
    }
}

private fun DrawScope.drawMiniHelloKittyBadge(
    center: Offset,
    radius: Float,
    bowColor: Color,
    outlineColor: Color
) {
    val w = radius * 2.1f
    val h = radius * 1.6f
    // Tiny ears
    val earL = Path().apply {
        moveTo(center.x - w * 0.40f, center.y - h * 0.15f)
        lineTo(center.x - w * 0.36f, center.y - h * 0.72f)
        lineTo(center.x - w * 0.12f, center.y - h * 0.42f)
        close()
    }
    val earR = Path().apply {
        moveTo(center.x + w * 0.40f, center.y - h * 0.15f)
        lineTo(center.x + w * 0.36f, center.y - h * 0.72f)
        lineTo(center.x + w * 0.12f, center.y - h * 0.42f)
        close()
    }
    drawPath(earL, Color(0xFFFFF8FA))
    drawPath(earR, Color(0xFFFFF8FA))
    drawOval(Color(0xFFFFF8FA), Offset(center.x - w / 2f, center.y - h / 2f), Size(w, h))
    drawOval(outlineColor, Offset(center.x - w / 2f, center.y - h / 2f), Size(w, h), style = Stroke(1.3f))
    // Eyes & yellow nose
    drawCircle(Color(0xFF281028), radius * 0.14f, Offset(center.x - w * 0.21f, center.y + h * 0.02f))
    drawCircle(Color(0xFF281028), radius * 0.14f, Offset(center.x + w * 0.21f, center.y + h * 0.02f))
    drawOval(Color(0xFFFFD147), Offset(center.x - radius * 0.16f, center.y + h * 0.11f), Size(radius * 0.32f, radius * 0.20f))
    // Tiny bow on ear
    val bc = Offset(center.x + w * 0.24f, center.y - h * 0.40f)
    drawCircle(bowColor, radius * 0.25f, Offset(bc.x - radius * 0.20f, bc.y - radius * 0.05f))
    drawCircle(bowColor, radius * 0.25f, Offset(bc.x + radius * 0.20f, bc.y + radius * 0.08f))
    drawCircle(Color(0xFFFF9EC0), radius * 0.14f, bc)
}

private fun DrawScope.drawHkBowThumb(center: Offset, scale: Float, bowColor: Color, highlight: Color) {
    val bw = 8.5f * scale
    val bh = 6.2f * scale
    drawOval(bowColor, Offset(center.x - bw * 1.1f, center.y - bh * 0.7f), Size(bw, bh * 1.4f))
    drawOval(bowColor, Offset(center.x + bw * 0.1f, center.y - bh * 0.7f), Size(bw, bh * 1.4f))
    drawOval(highlight, Offset(center.x - bw * 1.1f, center.y - bh * 0.7f), Size(bw, bh * 1.4f), style = Stroke(1.2f))
    drawOval(highlight, Offset(center.x + bw * 0.1f, center.y - bh * 0.7f), Size(bw, bh * 1.4f), style = Stroke(1.2f))
    drawCircle(bowColor, bh * 0.46f, center)
    drawCircle(highlight, bh * 0.46f, center, style = Stroke(1.3f))
}

private fun DrawScope.drawHkHeart(center: Offset, radius: Float, color: Color, filled: Boolean) {
    val p = Path().apply {
        moveTo(center.x, center.y + radius * 0.85f)
        cubicTo(
            center.x - radius * 1.35f, center.y + radius * 0.10f,
            center.x - radius * 1.15f, center.y - radius * 0.95f,
            center.x, center.y - radius * 0.28f
        )
        cubicTo(
            center.x + radius * 1.15f, center.y - radius * 0.95f,
            center.x + radius * 1.35f, center.y + radius * 0.10f,
            center.x, center.y + radius * 0.85f
        )
        close()
    }
    if (filled) drawPath(p, color) else drawPath(p, color, style = Stroke(1.8f, join = StrokeJoin.Round))
}

private fun DrawScope.drawHkSparkleStar(center: Offset, r: Float, color: Color) {
    val p = Path().apply {
        moveTo(center.x, center.y - r)
        quadraticBezierTo(center.x, center.y, center.x + r, center.y)
        quadraticBezierTo(center.x, center.y, center.x, center.y + r)
        quadraticBezierTo(center.x, center.y, center.x - r, center.y)
        quadraticBezierTo(center.x, center.y, center.x, center.y - r)
        close()
    }
    drawPath(p, color)
}

private fun DrawScope.drawHkSparkleIcon(color: Color) {
    drawHkSparkleStar(Offset(size.width * 0.5f, size.height * 0.5f), size.minDimension * 0.42f, color)
}

private fun DrawScope.drawHkSearchIcon(color: Color) {
    val r = size.minDimension * 0.28f
    val c = Offset(size.width * 0.44f, size.height * 0.44f)
    drawCircle(color, r, c, style = Stroke(2.2f))
    drawLine(color, Offset(c.x + r * 0.72f, c.y + r * 0.72f), Offset(size.width * 0.85f, size.height * 0.85f), 2.4f, StrokeCap.Round)
}

private fun DrawScope.drawHkChatIcon(color: Color) {
    val w = size.width * 0.76f
    val h = size.height * 0.58f
    drawRoundRect(color, Offset(size.width * 0.12f, size.height * 0.16f), Size(w, h), CornerRadius(4f, 4f), style = Stroke(2f))
    val tail = Path().apply {
        moveTo(size.width * 0.30f, size.height * 0.74f)
        lineTo(size.width * 0.22f, size.height * 0.88f)
        lineTo(size.width * 0.46f, size.height * 0.74f)
    }
    drawPath(tail, color, style = Stroke(2f, join = StrokeJoin.Round))
}

private fun DrawScope.drawHkCloseIcon(color: Color) {
    val p = size.minDimension * 0.24f
    drawLine(color, Offset(p, p), Offset(size.width - p, size.height - p), 2.2f, StrokeCap.Round)
    drawLine(color, Offset(size.width - p, p), Offset(p, size.height - p), 2.2f, StrokeCap.Round)
}

private fun DrawScope.drawHkPlayIcon(color: Color) {
    val p = Path().apply {
        moveTo(size.width * 0.28f, size.height * 0.14f)
        lineTo(size.width * 0.86f, size.height * 0.50f)
        lineTo(size.width * 0.28f, size.height * 0.86f)
        close()
    }
    drawPath(p, color)
}

private fun DrawScope.drawHkPauseIcon(color: Color) {
    val barW = size.width * 0.22f
    val barH = size.height * 0.68f
    val top = size.height * 0.16f
    drawRoundRect(color, Offset(size.width * 0.22f, top), Size(barW, barH), CornerRadius(3f, 3f))
    drawRoundRect(color, Offset(size.width * 0.56f, top), Size(barW, barH), CornerRadius(3f, 3f))
}

private fun DrawScope.drawHkPrevIcon(color: Color) {
    val p1 = Path().apply {
        moveTo(size.width * 0.50f, size.height * 0.20f)
        lineTo(size.width * 0.12f, size.height * 0.50f)
        lineTo(size.width * 0.50f, size.height * 0.80f)
        close()
    }
    val p2 = Path().apply {
        moveTo(size.width * 0.88f, size.height * 0.20f)
        lineTo(size.width * 0.50f, size.height * 0.50f)
        lineTo(size.width * 0.88f, size.height * 0.80f)
        close()
    }
    drawPath(p1, color)
    drawPath(p2, color)
}

private fun DrawScope.drawHkNextIcon(color: Color) {
    val p1 = Path().apply {
        moveTo(size.width * 0.12f, size.height * 0.20f)
        lineTo(size.width * 0.50f, size.height * 0.50f)
        lineTo(size.width * 0.12f, size.height * 0.80f)
        close()
    }
    val p2 = Path().apply {
        moveTo(size.width * 0.50f, size.height * 0.20f)
        lineTo(size.width * 0.88f, size.height * 0.50f)
        lineTo(size.width * 0.50f, size.height * 0.80f)
        close()
    }
    drawPath(p1, color)
    drawPath(p2, color)
}

private fun DrawScope.drawHkShuffleIcon(color: Color) {
    val sw = 2.1f
    drawLine(color, Offset(size.width * 0.15f, size.height * 0.28f), Offset(size.width * 0.82f, size.height * 0.72f), sw, StrokeCap.Round)
    drawLine(color, Offset(size.width * 0.15f, size.height * 0.72f), Offset(size.width * 0.82f, size.height * 0.28f), sw, StrokeCap.Round)
    // Tiny arrowheads
    drawLine(color, Offset(size.width * 0.68f, size.height * 0.20f), Offset(size.width * 0.84f, size.height * 0.28f), sw, StrokeCap.Round)
    drawLine(color, Offset(size.width * 0.68f, size.height * 0.80f), Offset(size.width * 0.84f, size.height * 0.72f), sw, StrokeCap.Round)
}

private fun DrawScope.drawHkRepeatIcon(color: Color, repeatOne: Boolean) {
    val sw = 2.1f
    drawRoundRect(
        color = color,
        topLeft = Offset(size.width * 0.16f, size.height * 0.24f),
        size = Size(size.width * 0.68f, size.height * 0.52f),
        cornerRadius = CornerRadius(5f, 5f),
        style = Stroke(sw)
    )
    if (repeatOne) {
        drawCircle(color, size.minDimension * 0.12f, Offset(size.width * 0.5f, size.height * 0.5f))
    }
}

private fun DrawScope.drawHkSpeakerIcon(color: Color, muted: Boolean) {
    val p = Path().apply {
        moveTo(size.width * 0.12f, size.height * 0.36f)
        lineTo(size.width * 0.34f, size.height * 0.36f)
        lineTo(size.width * 0.58f, size.height * 0.16f)
        lineTo(size.width * 0.58f, size.height * 0.84f)
        lineTo(size.width * 0.34f, size.height * 0.64f)
        lineTo(size.width * 0.12f, size.height * 0.64f)
        close()
    }
    drawPath(p, color)
    if (muted) {
        drawLine(color, Offset(size.width * 0.68f, size.height * 0.32f), Offset(size.width * 0.92f, size.height * 0.68f), 2f, StrokeCap.Round)
        drawLine(color, Offset(size.width * 0.92f, size.height * 0.32f), Offset(size.width * 0.68f, size.height * 0.68f), 2f, StrokeCap.Round)
    } else {
        drawLine(color, Offset(size.width * 0.72f, size.height * 0.34f), Offset(size.width * 0.72f, size.height * 0.66f), 2f, StrokeCap.Round)
        drawLine(color, Offset(size.width * 0.86f, size.height * 0.22f), Offset(size.width * 0.86f, size.height * 0.78f), 2f, StrokeCap.Round)
    }
}

private fun DrawScope.drawHkWaveNavIcon(color: Color) {
    val heights = listOf(0.30f, 0.75f, 0.48f, 0.90f, 0.42f)
    val step = size.width / (heights.size + 1)
    for (i in heights.indices) {
        val x = step * (i + 1)
        val h = size.height * heights[i]
        drawLine(color, Offset(x, (size.height - h) / 2f), Offset(x, (size.height + h) / 2f), 2.4f, StrokeCap.Round)
    }
}

private fun DrawScope.drawHkQueueNavIcon(color: Color) {
    val sw = 2.2f
    drawLine(color, Offset(size.width * 0.14f, size.height * 0.26f), Offset(size.width * 0.84f, size.height * 0.26f), sw, StrokeCap.Round)
    drawLine(color, Offset(size.width * 0.14f, size.height * 0.50f), Offset(size.width * 0.84f, size.height * 0.50f), sw, StrokeCap.Round)
    drawLine(color, Offset(size.width * 0.14f, size.height * 0.74f), Offset(size.width * 0.62f, size.height * 0.74f), sw, StrokeCap.Round)
}

private fun DrawScope.drawHkSlidersNavIcon(color: Color) {
    val xs = listOf(0.24f, 0.50f, 0.76f)
    val ys = listOf(0.36f, 0.66f, 0.44f)
    for (i in xs.indices) {
        val x = size.width * xs[i]
        drawLine(color, Offset(x, size.height * 0.14f), Offset(x, size.height * 0.86f), 2f, StrokeCap.Round)
        drawCircle(color, 3.2f, Offset(x, size.height * ys[i]))
    }
}
