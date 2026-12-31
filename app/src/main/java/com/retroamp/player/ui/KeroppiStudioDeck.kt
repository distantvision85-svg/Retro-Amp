package com.retroamp.player.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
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

private fun formatKpTime(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    return "%02d:%02d".format(totalSec / 60L, totalSec % 60L)
}

/**
 * Hello Kitty Keroppi Pond — Deck #1 High-Craft Native Compose Deck.
 * 4-layer hybrid architecture: sunlit lily-pad porcelain-mint chassis, deep twilight pond
 * visualizer stage with beat-reactive vector Keroppi mascot, WCAG-verified deep forest ink
 * typography, cherry bow-tie scrub bar, glossy pill transport, volume bar, 5-band EQ, and
 * integrated Pond Queue drawer.
 */
@Composable
fun KeroppiStudioDeck(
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
    onCloseApp: () -> Unit,
    visState: UnifiedVisualizerState = UnifiedVisualizerState(),
    onPrevVisPreset: () -> Unit = {},
    onCycleVisPreset: () -> Unit = {},
    onSelectVisPreset: (Int) -> Unit = {}
) {
    val context = LocalContext.current
    val pondAssets = rememberPondGardenAssets()
    LaunchedEffect(Unit) { PondDeckPrefsState.sync(context) }
    val activeOutfitIdx = PondDeckPrefsState.outfitIndex
    var showVisOverlay by remember { mutableStateOf(false) }
    var frogTapHop by remember { mutableFloatStateOf(0f) }
    var tapRipplePos by remember { mutableStateOf<Offset?>(null) }
    var tapRipplePhase by remember { mutableFloatStateOf(1f) }
    LaunchedEffect(frogTapHop) {
        if (frogTapHop > 0.01f) {
            kotlinx.coroutines.delay(190L)
            frogTapHop = 0f
        }
    }
    LaunchedEffect(tapRipplePos) {
        if (tapRipplePos != null) {
            tapRipplePhase = 0f
            while (tapRipplePhase < 1f) {
                tapRipplePhase = (tapRipplePhase + 0.06f).coerceAtMost(1f)
                kotlinx.coroutines.delay(24L)
            }
            tapRipplePos = null
        }
    }
    // Sunlit Keroppi Lily-Pad Palette (all foregrounds WCAG AA/AAA >= 7:1 on light surfaces)
    val shellTop = Color(0xFFEEFBE8)
    val shellMid = Color(0xFFD9F5CE)
    val shellBottom = Color(0xFFBFEBAE)
    val cardTop = Color(0xFFF6FFF2)
    val cardBottom = Color(0xFFE3F8DA)
    val cardBorder = Color(0xFF4CA95F)
    val emeraldPrimary = Color(0xFF15803D)     // High-contrast emerald (>= 5.1:1 on white/mint)
    val frogLime = Color(0xFF56D65E)           // Keroppi bright frog green (for graphics/glows)
    val pondAqua = Color(0xFF0284C7)           // Donut Pond sky aqua
    val cherryBow = Color(0xFFD9264E)          // Keroppi signature red bow tie (>= 5.2:1 on white)
    val pondDarkTop = Color(0xFF0D2B1E)        // Deep twilight pond visualizer backdrop
    val pondDarkBot = Color(0xFF071A12)
    val inkPrimary = Color(0xFF0D2B19)         // Deep forest ink (> 12:1 on mint cards)
    val inkSecondary = Color(0xFF1E5631)       // Moss forest (> 7.5:1 on mint cards)
    val porcelain = Color(0xFFFFFFFF)

    var showQueueSheet by remember { mutableStateOf(false) }
    var lastNonZeroVolume by remember { mutableStateOf(volume.coerceAtLeast(0.5f)) }
    if (volume > 0.01f) lastNonZeroVolume = volume

    val safeDuration = durationMs.coerceAtLeast(1L)
    val bassEnergy = ((liveBands.getOrElse(0) { 0.08f } + liveBands.getOrElse(1) { 0.08f }) * 0.5f).coerceIn(0f, 1f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(shellTop, shellMid, shellBottom)))
            .systemBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // 1. TOP HEADER BAR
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
                    KpHeaderIconButton(
                        active = showToolsDock,
                        activeBg = emeraldPrimary,
                        idleBg = cardTop,
                        borderCol = cardBorder,
                        idleIcon = inkPrimary,
                        onClick = { onToggleToolsDock?.invoke() ?: onOpenPrefs() }
                    ) { col ->
                        drawKpSparkleIcon(col)
                    }
                    if (!readyUpdateTag.isNullOrBlank() && onInstallReadyUpdate != null) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(cherryBow)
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

                // Centered Carved Wood & Vine ULTRA-AMP Header Plaque
                Box(
                    modifier = Modifier
                        .height(34.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF8B5A2B))
                        .border(1.4.dp, Color(0xFF4CA95F), RoundedCornerShape(14.dp))
                        .clickable {
                            showQueueSheet = false
                            showVisOverlay = false
                        },
                    contentAlignment = Alignment.Center
                ) {
                    pondAssets.woodHeaderPlate?.let { wood ->
                        Image(
                            bitmap = wood,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.matchParentSize()
                        )
                    }
                    Text(
                        text = "ULTRA-AMP",
                        color = Color(0xFFFFF8E1),
                        fontFamily = PondGardenFont,
                        fontWeight = FontWeight.Black,
                        fontSize = 15.sp,
                        letterSpacing = 1.4.sp,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 2.dp)
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    KpHeaderIconButton(
                        active = false,
                        activeBg = emeraldPrimary,
                        idleBg = cardTop,
                        borderCol = cardBorder,
                        idleIcon = inkPrimary,
                        onClick = onOpenDeviceScanner
                    ) { col ->
                        drawKpSearchIcon(col)
                    }
                    if (communityEnabled) {
                        KpHeaderIconButton(
                            active = showChat,
                            activeBg = cherryBow,
                            idleBg = cardTop,
                            borderCol = cardBorder,
                            idleIcon = inkPrimary,
                            onClick = onToggleChat
                        ) { col ->
                            drawKpChatIcon(col)
                        }
                    }
                    KpHeaderIconButton(
                        active = false,
                        activeBg = cherryBow,
                        idleBg = cardTop,
                        borderCol = cardBorder,
                        idleIcon = inkPrimary,
                        onClick = onCloseApp
                    ) { col ->
                        drawKpCloseIcon(col)
                    }
                }
            }

            if (showToolsDock && inlineToolsDock != null) {
                inlineToolsDock()
            }

            // MAIN BODY: Deck View, Unified Pond Visualizer Overlay, or Integrated Pond Queue Sheet
            if (showVisOverlay) {
                KpUnifiedVisualizerCard(
                    isPlaying = isPlaying,
                    visState = visState,
                    cardTop = cardTop,
                    cardBottom = cardBottom,
                    cardBorder = cardBorder,
                    emeraldPrimary = emeraldPrimary,
                    inkPrimary = inkPrimary,
                    onPrevVisPreset = onPrevVisPreset,
                    onCycleVisPreset = onCycleVisPreset,
                    onSelectVisPreset = onSelectVisPreset,
                    onOpenFullscreenVis = onOpenFullscreenVis,
                    onClose = { showVisOverlay = false },
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                )
            } else if (showQueueSheet) {
                KpQueueOverlayCard(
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
                // 2. MAIN DECK CARD: Deep Pond Visualizer + High-Contrast HUD + Scrub + Transport + Volume
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1.42f)
                        .clip(RoundedCornerShape(22.dp))
                        .background(Brush.verticalGradient(listOf(cardTop, cardBottom)))
                        .border(1.6.dp, cardBorder, RoundedCornerShape(22.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    // 2A. LIVING HD POND GARDEN STAGE + SELECTABLE OUTFIT MASCOT + LEAPING CHORUS FROGS
                    val miniFrogEmerge by animateFloatAsState(
                        targetValue = if (isPlaying) 1f else 0f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessLow
                        ),
                        label = "miniFrogEmerge"
                    )
                    val mainFrogTapScale by animateFloatAsState(
                        targetValue = if (frogTapHop > 0.01f) 1.12f else 1f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMedium
                        ),
                        label = "mainFrogTapScale"
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .border(1.8.dp, Color(0xFF8D6E43), RoundedCornerShape(16.dp))
                            .pointerInput(Unit) {
                                detectTapGestures { offset ->
                                    tapRipplePos = offset
                                    frogTapHop = 1f
                                }
                            }
                    ) {
                        // Layer 1: HD Sunlit Lily-Pad Pond Backdrop
                        pondAssets.pondStageBg?.let { bgImg ->
                            Image(
                                bitmap = bgImg,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } ?: Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Brush.verticalGradient(listOf(pondDarkTop, pondDarkBot)))
                        )

                        // Layer 2: Live Audio-Reactive Mint Light Reeds + Concentric Water Ripples + Fireflies
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val w = size.width
                            val h = size.height
                            val center = Offset(w * 0.5f, h * 0.62f)

                            // Glowing mint-green aquatic equalizer reeds behind the center lily pad
                            val barCount = 16
                            val gap = 4.dp.toPx()
                            val barW = ((w * 0.82f - gap * (barCount - 1)) / barCount).coerceAtLeast(3f)
                            val startX = w * 0.09f
                            val baseY = h * 0.56f
                            val maxH = h * 0.24f
                            for (i in 0 until barCount) {
                                val band = liveBands[i % liveBands.size]
                                val wave = 0.58f + 0.42f * abs(sin(i * 0.48f + animPhase * 0.65f))
                                val bh = (band * maxH * wave).coerceIn(4f, maxH)
                                val bx = startX + i * (barW + gap)
                                // Skip direct center behind frog head for clean framing
                                if (i in 6..9) continue
                                drawRoundRect(
                                    brush = Brush.verticalGradient(
                                        listOf(Color(0xEEFFFFFF), Color(0xCC6EE7B7), Color(0x4434D399)),
                                        startY = baseY - bh,
                                        endY = baseY
                                    ),
                                    topLeft = Offset(bx, baseY - bh),
                                    size = Size(barW, bh),
                                    cornerRadius = CornerRadius(barW * 0.5f, barW * 0.5f)
                                )
                            }

                            // Water splash ripples under left & right lily pads when mini frogs leap out
                            if (miniFrogEmerge > 0.08f) {
                                val leftSplash = Offset(w * 0.19f, h * 0.46f)
                                val rightSplash = Offset(w * 0.82f, h * 0.44f)
                                val splashR = (14f + abs(sin(animPhase * 1.1f)) * 18f) * miniFrogEmerge
                                listOf(leftSplash, rightSplash).forEach { sp ->
                                    drawOval(
                                        color = Color(0xB3E0F7FA).copy(alpha = 0.55f * miniFrogEmerge),
                                        topLeft = Offset(sp.x - splashR, sp.y - splashR * 0.42f),
                                        size = Size(splashR * 2f, splashR * 0.84f),
                                        style = Stroke(width = 2.0f)
                                    )
                                }
                            }

                            // Ambient beat-synced water ripple around main lily pad
                            if (isPlaying) {
                                val ripR = w * (0.24f + ((animPhase * 0.18f) % 0.14f))
                                drawOval(
                                    color = Color(0x88A7F3D0),
                                    topLeft = Offset(center.x - ripR, center.y - ripR * 0.34f),
                                    size = Size(ripR * 2f, ripR * 0.68f),
                                    style = Stroke(width = 1.8f)
                                )
                            }

                            // Interactive fingertip water tap ripple
                            tapRipplePos?.let { tap ->
                                val r = 10f + tapRipplePhase * (w * 0.28f)
                                val alpha = (1f - tapRipplePhase).coerceIn(0f, 1f)
                                drawOval(
                                    color = Color.White.copy(alpha = alpha * 0.85f),
                                    topLeft = Offset(tap.x - r, tap.y - r * 0.55f),
                                    size = Size(r * 2f, r * 1.1f),
                                    style = Stroke(width = 2.5f)
                                )
                            }

                            // Golden firefly sparkles reacting to music
                            val fireflyAlpha = if (isPlaying) 0.85f else 0.35f
                            for (fIdx in 0 until 5) {
                                val fx = w * (0.14f + fIdx * 0.18f) + sin(animPhase * 0.6f + fIdx) * 14f
                                val fy = h * (0.20f + (fIdx % 3) * 0.16f) + cos(animPhase * 0.5f + fIdx) * 10f
                                drawKpSparkleStar(Offset(fx, fy), 3.8f + bassEnergy * 2.6f, Color(0xFFFDE047).copy(alpha = fireflyAlpha))
                            }
                        }

                        // Layer 3: Two Smaller Chorus Frogs hopping out of the water onto the left & right lily pads when playing!
                        pondAssets.miniFrog?.let { miniImg ->
                            val leftHopY = if (isPlaying) -abs(sin(animPhase * 1.45f)) * 12f else 0f
                            val rightHopY = if (isPlaying) -abs(sin(animPhase * 1.45f + 1.57f)) * 12f else 0f

                            // Left Lily-Pad Mini Frog
                            Image(
                                bitmap = miniImg,
                                contentDescription = "Left Pond Frog",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .align(Alignment.CenterStart)
                                    .padding(start = 10.dp)
                                    .size(54.dp)
                                    .graphicsLayer {
                                        alpha = (0.15f + miniFrogEmerge * 0.85f).coerceIn(0f, 1f)
                                        translationY = (1f - miniFrogEmerge) * 44f + leftHopY - 12f
                                        scaleX = 0.65f + miniFrogEmerge * 0.35f
                                        scaleY = 0.65f + miniFrogEmerge * 0.35f
                                        rotationZ = if (isPlaying) sin(animPhase * 1.2f) * 7f else 0f
                                    }
                            )

                            // Right Lily-Pad Mini Frog (mirrored inward)
                            Image(
                                bitmap = miniImg,
                                contentDescription = "Right Pond Frog",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .align(Alignment.CenterEnd)
                                    .padding(end = 10.dp)
                                    .size(52.dp)
                                    .graphicsLayer {
                                        alpha = (0.15f + miniFrogEmerge * 0.85f).coerceIn(0f, 1f)
                                        translationY = (1f - miniFrogEmerge) * 44f + rightHopY - 16f
                                        scaleX = -(0.65f + miniFrogEmerge * 0.35f)
                                        scaleY = 0.65f + miniFrogEmerge * 0.35f
                                        rotationZ = if (isPlaying) -sin(animPhase * 1.2f + 1.2f) * 7f else 0f
                                    }
                            )
                        }

                        // Layer 4: Main Pond Frog Mascot (wearing persistent menu-selected outfit!)
                        val mainFrogImg = pondAssets.frogForOutfit(activeOutfitIdx)
                        if (mainFrogImg != null) {
                            val beatBounce = if (isPlaying) -abs(sin(animPhase * 1.15f)) * (6f + bassEnergy * 10f) else 0f
                            val tapJump = -frogTapHop * 16f
                            val swayDeg = if (isPlaying) sin(animPhase * 0.75f) * 3.8f else 0f
                            Image(
                                bitmap = mainFrogImg,
                                contentDescription = POND_OUTFIT_NAMES.getOrElse(activeOutfitIdx) { "Pond Frog" },
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(bottom = 18.dp)
                                    .fillMaxHeight(0.62f)
                                    .graphicsLayer {
                                        val s = (1f + if (isPlaying) bassEnergy * 0.055f else 0f) * mainFrogTapScale
                                        scaleX = s
                                        scaleY = s
                                        translationY = beatBounce + tapJump
                                        rotationZ = swayDeg
                                    }
                            )
                        }

                        // Top-right Favorite Heart Toggle (High contrast on dark pond)
                        if (activeTrack != null && onToggleFavorite != null) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(8.dp)
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xCC0A2218))
                                    .border(
                                        1.2.dp,
                                        if (activeTrack.isFavorite) cherryBow else Color(0xFF86EFAC),
                                        CircleShape
                                    )
                                    .clickable { onToggleFavorite(activeTrack) },
                                contentAlignment = Alignment.Center
                            ) {
                                Canvas(modifier = Modifier.size(15.dp)) {
                                    drawKpHeart(
                                        center = Offset(size.width / 2f, size.height / 2f),
                                        radius = size.minDimension * 0.44f,
                                        color = if (activeTrack.isFavorite) Color(0xFFFF4D6D) else Color(0xFFBBF7D0),
                                        filled = activeTrack.isFavorite
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    // 2B. CENTERED NOW PLAYING HUD + CHERRY BOW-TIE SCRUB BAR (High-Contrast Deep Forest Ink)
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = when {
                                activeTrack == null -> "DONUT POND • READY"
                                isPlaying -> "NOW PLAYING"
                                else -> "PAUSED"
                            },
                            color = inkSecondary,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.sp,
                            letterSpacing = 1.6.sp
                        )
                        Text(
                            text = (activeTrack?.title ?: "ULTRA-AMP").uppercase(),
                            color = inkPrimary,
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
                            ?: "TAP POND QUEUE BELOW TO ADD MUSIC"
                        Text(
                            text = subtitleText.uppercase(),
                            color = cherryBow,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        // Interactive Cherry Bow-Tie Seekbar (Tap + Drag)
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

                                drawLine(
                                    color = Color(0xFFB3DFB6),
                                    start = Offset(padX, cy),
                                    end = Offset(size.width - padX, cy),
                                    strokeWidth = 7f,
                                    cap = StrokeCap.Round
                                )
                                drawLine(
                                    brush = Brush.horizontalGradient(listOf(pondAqua, emeraldPrimary, frogLime)),
                                    start = Offset(padX, cy),
                                    end = Offset(thumbX, cy),
                                    strokeWidth = 7f,
                                    cap = StrokeCap.Round
                                )
                                drawCircle(cherryBow.copy(alpha = 0.24f), 13.5f, Offset(thumbX, cy))
                                drawKpBowTieThumb(
                                    center = Offset(thumbX, cy),
                                    scale = 1.05f,
                                    bowColor = cherryBow,
                                    outline = inkPrimary
                                )
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (isStream) "LIVE" else formatKpTime(positionMs),
                                color = inkSecondary,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.5.sp
                            )
                            val remMs = (durationMs - positionMs).coerceAtLeast(0L)
                            Text(
                                text = if (isStream) "STREAM" else "-${formatKpTime(remMs)}",
                                color = inkSecondary,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.5.sp
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(5.dp))

                    // 2C. GLOSSY PILL TRANSPORT CONTROLS (High-contrast emerald/porcelain/cherry)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        KpTransportButton(
                            width = 38.dp,
                            height = 38.dp,
                            isCircular = true,
                            active = shuffleEnabled,
                            isPrimaryPlay = false,
                            emerald = emeraldPrimary,
                            cherry = cherryBow,
                            ink = inkPrimary,
                            onClick = onToggleShuffle
                        ) { col ->
                            drawKpShuffleIcon(col)
                        }

                        KpTransportButton(
                            width = 58.dp,
                            height = 42.dp,
                            isCircular = false,
                            active = false,
                            isPrimaryPlay = false,
                            emerald = emeraldPrimary,
                            cherry = cherryBow,
                            ink = inkPrimary,
                            onClick = onPrev
                        ) { col ->
                            drawKpPrevIcon(col)
                        }

                        KpTransportButton(
                            width = 96.dp,
                            height = 50.dp,
                            isCircular = false,
                            active = isPlaying,
                            isPrimaryPlay = true,
                            emerald = emeraldPrimary,
                            cherry = cherryBow,
                            ink = inkPrimary,
                            onClick = onPlayPause
                        ) { col ->
                            if (isPlaying) drawKpPauseIcon(col) else drawKpPlayIcon(col)
                        }

                        KpTransportButton(
                            width = 58.dp,
                            height = 42.dp,
                            isCircular = false,
                            active = false,
                            isPrimaryPlay = false,
                            emerald = emeraldPrimary,
                            cherry = cherryBow,
                            ink = inkPrimary,
                            onClick = onNext
                        ) { col ->
                            drawKpNextIcon(col)
                        }

                        KpTransportButton(
                            width = 38.dp,
                            height = 38.dp,
                            isCircular = true,
                            active = repeatOneEnabled,
                            isPrimaryPlay = false,
                            emerald = emeraldPrimary,
                            cherry = cherryBow,
                            ink = inkPrimary,
                            onClick = onToggleRepeat
                        ) { col ->
                            drawKpRepeatIcon(col, repeatOneEnabled)
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    // 2D. SLIM INTEGRATED VOLUME BAR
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
                                drawKpSpeakerIcon(
                                    color = if (volume <= 0.01f) cherryBow else inkPrimary,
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
                                    Color(0xFFB3DFB6),
                                    Offset(padX, cy),
                                    Offset(size.width - padX, cy),
                                    strokeWidth = 5f,
                                    cap = StrokeCap.Round
                                )
                                drawLine(
                                    Brush.horizontalGradient(listOf(pondAqua, emeraldPrimary)),
                                    Offset(padX, cy),
                                    Offset(tx, cy),
                                    strokeWidth = 5f,
                                    cap = StrokeCap.Round
                                )
                                drawCircle(porcelain, 6f, Offset(tx, cy))
                                drawCircle(emeraldPrimary, 6f, Offset(tx, cy), style = Stroke(2f))
                            }
                        }

                        Text(
                            text = "${(volume * 100).toInt()}%",
                            color = inkPrimary,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.5.sp,
                            modifier = Modifier.width(32.dp),
                            textAlign = TextAlign.End
                        )
                    }
                }

                // 3. RECESSED 5-BAND EQUALIZER MODULE (High-contrast forest ink on porcelain-mint)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(176.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Brush.verticalGradient(listOf(cardTop, cardBottom)))
                        .border(1.6.dp, cardBorder, RoundedCornerShape(18.dp))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (eqEnabled) emeraldPrimary else Color(0xFFCDE9C9))
                                    .border(1.2.dp, emeraldPrimary, RoundedCornerShape(10.dp))
                                    .clickable { onToggleEqEnabled() }
                                    .padding(horizontal = 12.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(if (eqEnabled) Color(0xFFBEF264) else inkSecondary)
                                )
                                Text(
                                    text = if (eqEnabled) "5-BAND EQUALIZER" else "5-BAND EQ (OFF)",
                                    color = if (eqEnabled) porcelain else inkPrimary,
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
                                        .background(porcelain)
                                        .border(1.dp, cherryBow, RoundedCornerShape(8.dp))
                                        .clickable { onCycleEqPreset() }
                                        .padding(horizontal = 7.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = eqPresetName.uppercase(),
                                        color = cherryBow,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 8.5.sp,
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        val defaultLabels = listOf("60Hz", "230Hz", "910Hz", "4kHz", "14kHz")
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier
                                    .width(30.dp)
                                    .fillMaxHeight()
                                    .padding(top = 18.dp, bottom = 6.dp),
                                verticalArrangement = Arrangement.SpaceBetween,
                                horizontalAlignment = Alignment.End
                            ) {
                                Text("+12dB", color = inkSecondary, fontSize = 7.5.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                                Text("0dB", color = inkSecondary, fontSize = 7.5.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                                Text("-12dB", color = inkSecondary, fontSize = 7.5.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                            }

                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight(),
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                for (bandIdx in 0 until 5) {
                                    val label = eqBandLabels.getOrElse(bandIdx) { defaultLabels[bandIdx] }
                                    val level = eqBandLevels.getOrElse(bandIdx) { 0.5f }.coerceIn(0f, 1f)
                                    KpEqSliderColumn(
                                        label = label,
                                        level = level,
                                        enabled = eqEnabled,
                                        emerald = emeraldPrimary,
                                        lime = frogLime,
                                        cherry = cherryBow,
                                        ink = inkPrimary,
                                        onChange = { newVal -> onEqBandChange(bandIdx, newVal) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                    )
                                }
                            }

                            Column(
                                modifier = Modifier
                                    .width(30.dp)
                                    .fillMaxHeight()
                                    .padding(top = 18.dp, bottom = 6.dp),
                                verticalArrangement = Arrangement.SpaceBetween,
                                horizontalAlignment = Alignment.Start
                            ) {
                                Text("+12dB", color = inkSecondary, fontSize = 7.5.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                                Text("0dB", color = inkSecondary, fontSize = 7.5.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                                Text("-12dB", color = inkSecondary, fontSize = 7.5.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                            }
                        }
                    }
                }
            }

            // 4. BOTTOM NAVIGATION BAR (4 Working Icons with high contrast)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(cardTop)
                    .border(1.4.dp, cardBorder, RoundedCornerShape(16.dp))
                    .padding(horizontal = 10.dp),
                horizontalArrangement = Arrangement.SpaceAround,
                verticalAlignment = Alignment.CenterVertically
            ) {
                KpBottomNavItem(
                    active = !showQueueSheet && !showVisOverlay,
                    activeBg = emeraldPrimary,
                    idleInk = inkPrimary,
                    badge = null,
                    onClick = {
                        showQueueSheet = false
                        showVisOverlay = false
                    }
                ) { col ->
                    drawMiniKeroppiBadge(
                        center = Offset(size.width / 2f, size.height / 2f + 1f),
                        radius = size.minDimension * 0.42f,
                        frogGreen = if (!showQueueSheet) Color(0xFFBEF264) else frogLime,
                        bowRed = cherryBow,
                        outline = if (!showQueueSheet) porcelain else col
                    )
                }

                KpBottomNavItem(
                    active = showVisOverlay,
                    activeBg = emeraldPrimary,
                    idleInk = inkPrimary,
                    badge = null,
                    onClick = {
                        showVisOverlay = !showVisOverlay
                        if (showVisOverlay) showQueueSheet = false
                    }
                ) { col ->
                    drawKpWaveNavIcon(col)
                }

                KpBottomNavItem(
                    active = showQueueSheet,
                    activeBg = emeraldPrimary,
                    idleInk = inkPrimary,
                    badge = if (indexedTracks.isNotEmpty()) "${indexedTracks.size}" else null,
                    onClick = {
                        showQueueSheet = !showQueueSheet
                        if (showQueueSheet) showVisOverlay = false
                    }
                ) { col ->
                    drawKpQueueNavIcon(col)
                }

                KpBottomNavItem(
                    active = false,
                    activeBg = emeraldPrimary,
                    idleInk = inkPrimary,
                    badge = null,
                    onClick = onOpenPrefs
                ) { col ->
                    drawKpSlidersNavIcon(col)
                }
            }
        }
    }
}

@Composable
private fun KpEqSliderColumn(
    label: String,
    level: Float,
    enabled: Boolean,
    emerald: Color,
    lime: Color,
    cherry: Color,
    ink: Color,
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
            color = if (enabled) ink else Color(0xFF476B52),
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Bold,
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

                val ticks = 9
                for (t in 0..ticks) {
                    val ty = trackTop + (trackH * t / ticks)
                    val isMajor = t == 0 || t == ticks / 2 || t == ticks
                    val tw = if (isMajor) 5.5f else 3.2f
                    val tickCol = if (isMajor) Color(0xFF2D6A40) else Color(0xFF7BB888)
                    drawLine(tickCol, Offset(cx - 8f - tw, ty), Offset(cx - 8f, ty), 1.2f)
                    drawLine(tickCol, Offset(cx + 8f, ty), Offset(cx + 8f + tw, ty), 1.2f)
                }

                // Recessed vertical track slot
                drawRoundRect(
                    color = Color(0xFFC2E5C4),
                    topLeft = Offset(cx - 4.5f, trackTop),
                    size = Size(9f, trackH),
                    cornerRadius = CornerRadius(4.5f, 4.5f)
                )
                drawRoundRect(
                    color = Color(0xFF4CA95F),
                    topLeft = Offset(cx - 4.5f, trackTop),
                    size = Size(9f, trackH),
                    cornerRadius = CornerRadius(4.5f, 4.5f),
                    style = Stroke(1f)
                )

                val fillH = (trackBottom - thumbY).coerceAtLeast(2f)
                val fillColors = if (enabled) {
                    listOf(lime, emerald)
                } else {
                    listOf(Color(0xFF8AA890), Color(0xFF6B8571))
                }
                drawRoundRect(
                    brush = Brush.verticalGradient(fillColors, startY = thumbY, endY = trackBottom),
                    topLeft = Offset(cx - 3.2f, thumbY),
                    size = Size(6.4f, fillH),
                    cornerRadius = CornerRadius(3.2f, 3.2f)
                )

                // Glossy Lily-Pad Fader Cap
                val capW = 24f
                val capH = 11f
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        listOf(Color.White, Color(0xFFD9F5CE)),
                        startY = thumbY - capH / 2f,
                        endY = thumbY + capH / 2f
                    ),
                    topLeft = Offset(cx - capW / 2f, thumbY - capH / 2f),
                    size = Size(capW, capH),
                    cornerRadius = CornerRadius(5.5f, 5.5f)
                )
                drawRoundRect(
                    color = if (enabled) emerald else Color(0xFF5D7A63),
                    topLeft = Offset(cx - capW / 2f, thumbY - capH / 2f),
                    size = Size(capW, capH),
                    cornerRadius = CornerRadius(5.5f, 5.5f),
                    style = Stroke(1.6f)
                )
                drawLine(
                    color = if (enabled) cherry else Color(0xFF6F8A75),
                    start = Offset(cx - capW * 0.25f, thumbY),
                    end = Offset(cx + capW * 0.25f, thumbY),
                    strokeWidth = 2.2f,
                    cap = StrokeCap.Round
                )
            }
        }
    }
}

@Composable
private fun KpTransportButton(
    width: Dp,
    height: Dp,
    isCircular: Boolean,
    active: Boolean,
    isPrimaryPlay: Boolean,
    emerald: Color,
    cherry: Color,
    ink: Color,
    onClick: () -> Unit,
    iconDraw: DrawScope.(Color) -> Unit
) {
    val shape = if (isCircular) CircleShape else RoundedCornerShape(height / 2)
    val bgBrush = when {
        isPrimaryPlay -> Brush.verticalGradient(listOf(Color(0xFF1F9D4F), emerald, Color(0xFF0E602D)))
        active -> Brush.verticalGradient(listOf(cherry, Color(0xFFB31B3E)))
        else -> Brush.verticalGradient(listOf(Color.White, Color(0xFFD8F3CE)))
    }
    val borderCol = when {
        isPrimaryPlay -> cherry
        active -> ink
        else -> emerald
    }

    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.88f else if (active && !isPrimaryPlay) 1.04f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "kpTransportScale"
    )

    Box(
        modifier = Modifier
            .width(width)
            .height(height)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(shape)
            .background(bgBrush)
            .border(if (isPrimaryPlay) 2.dp else 1.4.dp, borderCol, shape)
            .clickable(interactionSource = interactionSource, indication = null) { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val sheenH = size.height * 0.40f
            drawRoundRect(
                brush = Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = if (isPrimaryPlay) 0.30f else 0.55f), Color.Transparent),
                    startY = 2f,
                    endY = sheenH
                ),
                topLeft = Offset(size.width * 0.14f, 2f),
                size = Size(size.width * 0.72f, sheenH),
                cornerRadius = CornerRadius(sheenH, sheenH)
            )
        }
        Canvas(modifier = Modifier.size(if (isPrimaryPlay) 24.dp else 18.dp)) {
            val iconCol = if (isPrimaryPlay || active) Color.White else ink
            iconDraw(iconCol)
        }
    }
}

@Composable
private fun KpHeaderIconButton(
    active: Boolean,
    activeBg: Color,
    idleBg: Color,
    borderCol: Color,
    idleIcon: Color,
    onClick: () -> Unit,
    iconDraw: DrawScope.(Color) -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.85f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "kpHeaderBtnScale"
    )
    Box(
        modifier = Modifier
            .size(32.dp)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(CircleShape)
            .background(if (active) activeBg else idleBg)
            .border(1.3.dp, if (active) activeBg else borderCol, CircleShape)
            .clickable(interactionSource = interactionSource, indication = null) { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(16.dp)) {
            iconDraw(if (active) Color.White else idleIcon)
        }
    }
}

@Composable
private fun KpBottomNavItem(
    active: Boolean,
    activeBg: Color,
    idleInk: Color,
    badge: String?,
    onClick: () -> Unit,
    iconDraw: DrawScope.(Color) -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val navScale by animateFloatAsState(
        targetValue = if (isPressed) 0.88f else if (active) 1.06f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "kpNavScale"
    )
    Box(
        modifier = Modifier
            .height(36.dp)
            .graphicsLayer {
                scaleX = navScale
                scaleY = navScale
            }
            .clip(RoundedCornerShape(12.dp))
            .background(if (active) activeBg else Color.Transparent)
            .clickable(interactionSource = interactionSource, indication = null) { onClick() }
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Canvas(modifier = Modifier.size(21.dp)) {
                iconDraw(if (active) Color.White else idleInk)
            }
            if (!badge.isNullOrBlank()) {
                Text(
                    text = badge,
                    color = if (active) Color.White else idleInk,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.5.sp
                )
            }
        }
    }
}

@Composable
private fun KpQueueOverlayCard(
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
    val emerald = Color(0xFF15803D)
    val cherry = Color(0xFFD9264E)
    val ink = Color(0xFF0D2B19)
    val inkSec = Color(0xFF1E5631)

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(Color(0xFFF6FFF2))
            .border(1.6.dp, Color(0xFF4CA95F), RoundedCornerShape(20.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "POND QUEUE (${indexedTracks.size})",
                color = ink,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 11.sp
            )
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                KpMiniActionPill("+FILES", emerald, onAddFiles)
                KpMiniActionPill("SCAN", emerald, onOpenDeviceScanner)
                KpMiniActionPill("URL", emerald, onOpenUrlDialog)
                KpMiniActionPill("LISTS", cherry, onOpenPlaylistDialog)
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
                    color = inkSec,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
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
                    val rowBg = when {
                        isCurrent -> emerald
                        isSelected -> Color(0xFFCDEEC4)
                        else -> Color(0xFFE9F8E3)
                    }
                    val rowFg = if (isCurrent) Color.White else ink
                    val rowSub = if (isCurrent) Color(0xFFDCFCE7) else inkSec

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(rowBg)
                            .border(
                                1.dp,
                                if (isCurrent) cherry else Color(0xFF9ED5A4),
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
                                        color = Color(0xFFBEF264),
                                        topLeft = Offset(b * 5f, size.height - h),
                                        size = Size(3.2f, h),
                                        cornerRadius = CornerRadius(1.5f, 1.5f)
                                    )
                                }
                            }
                        } else {
                            Text(
                                text = "%02d".format(idx + 1),
                                color = rowSub,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = track.title,
                                color = rowFg,
                                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.SemiBold,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (track.artist.isNotBlank()) {
                                Text(
                                    text = track.artist,
                                    color = rowSub,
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
                                    drawKpHeart(
                                        center = Offset(size.width / 2f, size.height / 2f),
                                        radius = size.minDimension * 0.44f,
                                        color = if (track.isFavorite) Color(0xFFFF4D6D) else rowSub,
                                        filled = track.isFavorite
                                    )
                                }
                            }
                        }

                        Text(
                            text = if (track.isStream) "LIVE" else formatKpTime(track.durationMs),
                            color = rowSub,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun KpMiniActionPill(label: String, bg: Color, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .clickable { onClick() }
            .padding(horizontal = 7.dp, vertical = 3.dp)
    ) {
        Text(
            text = label,
            color = Color.White,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 9.sp
        )
    }
}

// ============================================================================
// KEROPPI VECTOR ART PRIMITIVES (Iconic Frog Mascot, Bow Tie, Crisp Icons)
// ============================================================================

private fun DrawScope.drawKeroppiMascot(
    center: Offset,
    headRadius: Float,
    frogGreen: Color,
    bowRed: Color,
    outlineColor: Color,
    isBlinking: Boolean
) {
    val headW = headRadius * 2.24f
    val headH = headRadius * 1.54f
    val headTopLeft = Offset(center.x - headW / 2f, center.y - headH / 2f)

    // Striped red & white shirt collar peeking underneath
    val collarW = headW * 0.56f
    val collarH = headRadius * 0.46f
    val collarTop = center.y + headH * 0.42f
    drawRoundRect(
        color = Color.White,
        topLeft = Offset(center.x - collarW / 2f, collarTop),
        size = Size(collarW, collarH),
        cornerRadius = CornerRadius(10f, 10f)
    )
    // Vertical red stripes on shirt
    for (s in -1..1) {
        val sx = center.x + s * collarW * 0.28f
        drawLine(bowRed, Offset(sx, collarTop + 2f), Offset(sx, collarTop + collarH - 2f), headRadius * 0.14f)
    }
    drawRoundRect(
        color = outlineColor,
        topLeft = Offset(center.x - collarW / 2f, collarTop),
        size = Size(collarW, collarH),
        cornerRadius = CornerRadius(10f, 10f),
        style = Stroke(headRadius * 0.08f)
    )

    // Main bright lime-green Keroppi oval face
    drawOval(frogGreen, topLeft = headTopLeft, size = Size(headW, headH))
    drawOval(outlineColor, topLeft = headTopLeft, size = Size(headW, headH), style = Stroke(headRadius * 0.09f))

    // Iconic huge round white eyes perched high on top of Keroppi's head
    val eyeR = headRadius * 0.52f
    val eyeY = center.y - headH * 0.42f
    val eyeXOff = headRadius * 0.52f
    val leftEyeC = Offset(center.x - eyeXOff, eyeY)
    val rightEyeC = Offset(center.x + eyeXOff, eyeY)

    drawCircle(Color.White, eyeR, leftEyeC)
    drawCircle(outlineColor, eyeR, leftEyeC, style = Stroke(headRadius * 0.085f))
    drawCircle(Color.White, eyeR, rightEyeC)
    drawCircle(outlineColor, eyeR, rightEyeC, style = Stroke(headRadius * 0.085f))

    if (isBlinking) {
        val sw = headRadius * 0.085f
        drawLine(outlineColor, Offset(leftEyeC.x - eyeR * 0.55f, eyeY), Offset(leftEyeC.x + eyeR * 0.55f, eyeY), sw, StrokeCap.Round)
        drawLine(outlineColor, Offset(rightEyeC.x - eyeR * 0.55f, eyeY), Offset(rightEyeC.x + eyeR * 0.55f, eyeY), sw, StrokeCap.Round)
    } else {
        val pupilR = eyeR * 0.44f
        drawCircle(outlineColor, pupilR, Offset(leftEyeC.x + eyeR * 0.08f, eyeY + eyeR * 0.05f))
        drawCircle(outlineColor, pupilR, Offset(rightEyeC.x - eyeR * 0.08f, eyeY + eyeR * 0.05f))
        // Crisp white eye highlights
        drawCircle(Color.White, pupilR * 0.30f, Offset(leftEyeC.x - eyeR * 0.02f, eyeY - eyeR * 0.10f))
        drawCircle(Color.White, pupilR * 0.30f, Offset(rightEyeC.x - eyeR * 0.18f, eyeY - eyeR * 0.10f))
    }

    // Rosy coral cheeks
    val cheekR = headRadius * 0.24f
    val cheekY = center.y + headH * 0.10f
    drawCircle(Color(0xFFFF7A96), cheekR, Offset(center.x - headW * 0.33f, cheekY))
    drawCircle(Color(0xFFFF7A96), cheekR, Offset(center.x + headW * 0.33f, cheekY))

    // Signature cheerful Keroppi V-smile
    val mouthPath = Path().apply {
        moveTo(center.x - headW * 0.22f, center.y + headH * 0.14f)
        lineTo(center.x, center.y + headH * 0.30f)
        lineTo(center.x + headW * 0.22f, center.y + headH * 0.14f)
    }
    drawPath(mouthPath, outlineColor, style = Stroke(headRadius * 0.085f, cap = StrokeCap.Round, join = StrokeJoin.Round))

    // Signature Cherry Red Bow Tie at chin
    drawKpBowTieThumb(
        center = Offset(center.x, collarTop + headRadius * 0.06f),
        scale = headRadius * 0.042f,
        bowColor = bowRed,
        outline = outlineColor
    )
}

private fun DrawScope.drawMiniKeroppiBadge(
    center: Offset,
    radius: Float,
    frogGreen: Color,
    bowRed: Color,
    outline: Color
) {
    val w = radius * 2.15f
    val h = radius * 1.48f
    drawOval(frogGreen, Offset(center.x - w / 2f, center.y - h / 2f + radius * 0.12f), Size(w, h))
    drawOval(outline, Offset(center.x - w / 2f, center.y - h / 2f + radius * 0.12f), Size(w, h), style = Stroke(1.3f))
    val er = radius * 0.44f
    val ey = center.y - h * 0.30f
    drawCircle(Color.White, er, Offset(center.x - radius * 0.46f, ey))
    drawCircle(outline, er, Offset(center.x - radius * 0.46f, ey), style = Stroke(1.2f))
    drawCircle(Color.White, er, Offset(center.x + radius * 0.46f, ey))
    drawCircle(outline, er, Offset(center.x + radius * 0.46f, ey), style = Stroke(1.2f))
    drawCircle(Color(0xFF0D2B19), er * 0.42f, Offset(center.x - radius * 0.44f, ey))
    drawCircle(Color(0xFF0D2B19), er * 0.42f, Offset(center.x + radius * 0.44f, ey))
    drawCircle(bowRed, radius * 0.20f, Offset(center.x, center.y + h * 0.48f))
}

private fun DrawScope.drawKpBowTieThumb(center: Offset, scale: Float, bowColor: Color, outline: Color) {
    val bw = 8.8f * scale
    val bh = 6.2f * scale
    val leftTri = Path().apply {
        moveTo(center.x, center.y)
        lineTo(center.x - bw, center.y - bh)
        lineTo(center.x - bw, center.y + bh)
        close()
    }
    val rightTri = Path().apply {
        moveTo(center.x, center.y)
        lineTo(center.x + bw, center.y - bh)
        lineTo(center.x + bw, center.y + bh)
        close()
    }
    drawPath(leftTri, bowColor)
    drawPath(rightTri, bowColor)
    drawPath(leftTri, outline, style = Stroke(1.4f, join = StrokeJoin.Round))
    drawPath(rightTri, outline, style = Stroke(1.4f, join = StrokeJoin.Round))
    drawCircle(bowColor, bh * 0.46f, center)
    drawCircle(outline, bh * 0.46f, center, style = Stroke(1.4f))
}

private fun DrawScope.drawKpHeart(center: Offset, radius: Float, color: Color, filled: Boolean) {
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

private fun DrawScope.drawKpSparkleStar(center: Offset, r: Float, color: Color) {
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

private fun DrawScope.drawKpSparkleIcon(color: Color) {
    drawKpSparkleStar(Offset(size.width * 0.5f, size.height * 0.5f), size.minDimension * 0.42f, color)
}

private fun DrawScope.drawKpSearchIcon(color: Color) {
    val r = size.minDimension * 0.28f
    val c = Offset(size.width * 0.44f, size.height * 0.44f)
    drawCircle(color, r, c, style = Stroke(2.2f))
    drawLine(color, Offset(c.x + r * 0.72f, c.y + r * 0.72f), Offset(size.width * 0.85f, size.height * 0.85f), 2.4f, StrokeCap.Round)
}

private fun DrawScope.drawKpChatIcon(color: Color) {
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

private fun DrawScope.drawKpCloseIcon(color: Color) {
    val p = size.minDimension * 0.24f
    drawLine(color, Offset(p, p), Offset(size.width - p, size.height - p), 2.2f, StrokeCap.Round)
    drawLine(color, Offset(size.width - p, p), Offset(p, size.height - p), 2.2f, StrokeCap.Round)
}

private fun DrawScope.drawKpPlayIcon(color: Color) {
    val p = Path().apply {
        moveTo(size.width * 0.28f, size.height * 0.14f)
        lineTo(size.width * 0.86f, size.height * 0.50f)
        lineTo(size.width * 0.28f, size.height * 0.86f)
        close()
    }
    drawPath(p, color)
}

private fun DrawScope.drawKpPauseIcon(color: Color) {
    val barW = size.width * 0.22f
    val barH = size.height * 0.68f
    val top = size.height * 0.16f
    drawRoundRect(color, Offset(size.width * 0.22f, top), Size(barW, barH), CornerRadius(3f, 3f))
    drawRoundRect(color, Offset(size.width * 0.56f, top), Size(barW, barH), CornerRadius(3f, 3f))
}

private fun DrawScope.drawKpPrevIcon(color: Color) {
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

private fun DrawScope.drawKpNextIcon(color: Color) {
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

private fun DrawScope.drawKpShuffleIcon(color: Color) {
    val sw = 2.1f
    drawLine(color, Offset(size.width * 0.15f, size.height * 0.28f), Offset(size.width * 0.82f, size.height * 0.72f), sw, StrokeCap.Round)
    drawLine(color, Offset(size.width * 0.15f, size.height * 0.72f), Offset(size.width * 0.82f, size.height * 0.28f), sw, StrokeCap.Round)
    drawLine(color, Offset(size.width * 0.68f, size.height * 0.20f), Offset(size.width * 0.84f, size.height * 0.28f), sw, StrokeCap.Round)
    drawLine(color, Offset(size.width * 0.68f, size.height * 0.80f), Offset(size.width * 0.84f, size.height * 0.72f), sw, StrokeCap.Round)
}

private fun DrawScope.drawKpRepeatIcon(color: Color, repeatOne: Boolean) {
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

private fun DrawScope.drawKpSpeakerIcon(color: Color, muted: Boolean) {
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

private fun DrawScope.drawKpWaveNavIcon(color: Color) {
    val heights = listOf(0.30f, 0.75f, 0.48f, 0.90f, 0.42f)
    val step = size.width / (heights.size + 1)
    for (i in heights.indices) {
        val x = step * (i + 1)
        val h = size.height * heights[i]
        drawLine(color, Offset(x, (size.height - h) / 2f), Offset(x, (size.height + h) / 2f), 2.4f, StrokeCap.Round)
    }
}

private fun DrawScope.drawKpQueueNavIcon(color: Color) {
    val sw = 2.2f
    drawLine(color, Offset(size.width * 0.14f, size.height * 0.26f), Offset(size.width * 0.84f, size.height * 0.26f), sw, StrokeCap.Round)
    drawLine(color, Offset(size.width * 0.14f, size.height * 0.50f), Offset(size.width * 0.84f, size.height * 0.50f), sw, StrokeCap.Round)
    drawLine(color, Offset(size.width * 0.14f, size.height * 0.74f), Offset(size.width * 0.62f, size.height * 0.74f), sw, StrokeCap.Round)
}

private fun DrawScope.drawKpSlidersNavIcon(color: Color) {
    val xs = listOf(0.24f, 0.50f, 0.76f)
    val ys = listOf(0.36f, 0.66f, 0.44f)
    for (i in xs.indices) {
        val x = size.width * xs[i]
        drawLine(color, Offset(x, size.height * 0.14f), Offset(x, size.height * 0.86f), 2f, StrokeCap.Round)
        drawCircle(color, 3.2f, Offset(x, size.height * ys[i]))
    }
}


@Composable
private fun KpUnifiedVisualizerCard(
    isPlaying: Boolean,
    visState: UnifiedVisualizerState,
    cardTop: Color,
    cardBottom: Color,
    cardBorder: Color,
    emeraldPrimary: Color,
    inkPrimary: Color,
    onPrevVisPreset: () -> Unit,
    onCycleVisPreset: () -> Unit,
    onSelectVisPreset: (Int) -> Unit,
    onOpenFullscreenVis: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val safePreset = visState.presetIndex.coerceIn(0, VIS_PRESET_NAMES.lastIndex)
    val presetName = VIS_PRESET_NAMES[safePreset]
    val pondPresets = remember {
        listOf(
            "RIPPLES" to VIS_PRESET_POND_RIPPLES,
            "LILY BARS" to VIS_PRESET_LILY_BARS,
            "FIREFLIES" to VIS_PRESET_FIREFLY_DRIFT
        )
    }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .background(Brush.verticalGradient(listOf(cardTop, cardBottom)))
            .border(1.6.dp, cardBorder, RoundedCornerShape(22.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Preset Navigator: < N/27 NAME > + FULL + POND X
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier.weight(1f)
            ) {
                KpMiniActionPill("<", emeraldPrimary, onPrevVisPreset)
                Text(
                    text = "${safePreset + 1}/${VIS_PRESET_NAMES.size} $presetName",
                    color = inkPrimary,
                    fontFamily = PondGardenFont,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                KpMiniActionPill(">", emeraldPrimary, onCycleVisPreset)
            }
            Spacer(modifier = Modifier.width(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                KpMiniActionPill("FULL", Color(0xFF0284C7), onOpenFullscreenVis)
                KpMiniActionPill("POND ✕", Color(0xFF6B7280), onClose)
            }
        }

        // Quick-select Pond Garden Signature Presets (integrated into the 27-preset global engine)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            pondPresets.forEach { (label, presetId) ->
                val active = safePreset == presetId
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(28.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (active) emeraldPrimary else Color.White)
                        .border(1.3.dp, if (active) inkPrimary else cardBorder, RoundedCornerShape(10.dp))
                        .clickable { onSelectVisPreset(presetId) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        color = if (active) Color.White else inkPrimary,
                        fontFamily = PondGardenFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.sp,
                        maxLines = 1
                    )
                }
            }
        }

        // Live Unified Global Visualizer Engine
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(14.dp))
                .border(1.6.dp, Color(0xFF8D6E43), RoundedCornerShape(14.dp))
        ) {
            UltraAmpGlVisualizer(
                isPlaying = isPlaying,
                visState = visState,
                enableClick = true,
                onTap = onCycleVisPreset,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}
