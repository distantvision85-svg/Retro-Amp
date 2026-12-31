package com.retroamp.player.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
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
 * Pond Garden — Concept-Art-Faithful Storybook Native Compose Deck (v2.56.0).
 * Outer bamboo frame wrapping cleanly outside the animated pond display, rope-swinging frog
 * splash on left/right edge taps, 3 distinct frogs (main outfit frog, daisy-kerchief left frog,
 * lotus-bud right frog), animated bobbing & dipping lily pads, swimming koi silhouette,
 * swaying background foliage, plush rounded sub-menus, and 100% PondGardenFont typography.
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

    // Multi-zone pond interaction & Rope Swing Splash states
    var mainFrogTapBoost by remember { mutableFloatStateOf(0f) }
    var leftMiniTapBoost by remember { mutableFloatStateOf(0f) }
    var rightMiniTapBoost by remember { mutableFloatStateOf(0f) }
    var tapRipplePos by remember { mutableStateOf<Offset?>(null) }
    var tapRipplePhase by remember { mutableFloatStateOf(1f) }
    var sparkleBurstPos by remember { mutableStateOf<Offset?>(null) }
    var sparkleBurstPhase by remember { mutableFloatStateOf(1f) }

    // Rope swing state: swingSide (-1 = left edge, +1 = right edge, 0 = idle), swingPhase (0f..1f)
    var swingSide by remember { mutableIntStateOf(0) }
    var swingTriggerId by remember { mutableIntStateOf(0) }
    var swingPhase by remember { mutableFloatStateOf(1f) }

    LaunchedEffect(mainFrogTapBoost) {
        if (mainFrogTapBoost > 0.01f) {
            kotlinx.coroutines.delay(240L)
            mainFrogTapBoost = 0f
        }
    }
    LaunchedEffect(leftMiniTapBoost) {
        if (leftMiniTapBoost > 0.01f) {
            kotlinx.coroutines.delay(220L)
            leftMiniTapBoost = 0f
        }
    }
    LaunchedEffect(rightMiniTapBoost) {
        if (rightMiniTapBoost > 0.01f) {
            kotlinx.coroutines.delay(220L)
            rightMiniTapBoost = 0f
        }
    }
    LaunchedEffect(tapRipplePos) {
        if (tapRipplePos != null) {
            tapRipplePhase = 0f
            while (tapRipplePhase < 1f) {
                tapRipplePhase = (tapRipplePhase + 0.048f).coerceAtMost(1f)
                kotlinx.coroutines.delay(20L)
            }
            tapRipplePos = null
        }
    }
    LaunchedEffect(sparkleBurstPos) {
        if (sparkleBurstPos != null) {
            sparkleBurstPhase = 0f
            while (sparkleBurstPhase < 1f) {
                sparkleBurstPhase = (sparkleBurstPhase + 0.055f).coerceAtMost(1f)
                kotlinx.coroutines.delay(22L)
            }
            sparkleBurstPos = null
        }
    }
    LaunchedEffect(swingTriggerId) {
        if (swingTriggerId > 0 && swingSide != 0) {
            swingPhase = 0f
            while (swingPhase < 1f) {
                swingPhase = (swingPhase + 0.018f).coerceAtMost(1f)
                kotlinx.coroutines.delay(22L)
            }
            swingSide = 0
        }
    }

    // Warm Sunlit Storybook Pond Garden Palette (WCAG AA/AAA verified on parchment)
    val shellFallbackTop = Color(0xFFE5EDD5)
    val shellFallbackBot = Color(0xFFD6E2C0)
    val parchmentTop = Color(0xFFFAF4E4)
    val parchmentBot = Color(0xFFEFE4C8)
    val woodBorder = Color(0xFF8B5A2B)
    val woodDark = Color(0xFF5A3617)
    val woodGroove = Color(0xFFCBB894)
    val leafPrimary = Color(0xFF2E6F3A)
    val leafBright = Color(0xFF58A855)
    val pondAqua = Color(0xFF238A8F)
    val lotusRose = Color(0xFFD94B6A)
    val inkPrimary = Color(0xFF2A1E14)
    val inkSecondary = Color(0xFF5A3E24)
    val creamText = Color(0xFFFFF8E7)

    var showQueueSheet by remember { mutableStateOf(false) }
    var lastNonZeroVolume by remember { mutableStateOf(volume.coerceAtLeast(0.5f)) }
    if (volume > 0.01f) lastNonZeroVolume = volume

    val safeDuration = durationMs.coerceAtLeast(1L)
    val bassEnergy = ((liveBands.getOrElse(0) { 0.08f } + liveBands.getOrElse(1) { 0.08f }) * 0.5f).coerceIn(0f, 1f)
    val breezeSpeed = if (isPlaying) 1.0f else 0.45f

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(shellFallbackTop, shellFallbackBot)))
    ) {
        // Layer 0A: Full-Bleed Botanical Parchment Shell with Gentle Breeze Breathing
        pondAssets.pondShellBg?.let { shellImg ->
            Image(
                bitmap = shellImg,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val swayX = sin(animPhase * 0.28f * breezeSpeed) * 9f
                        val swayY = cos(animPhase * 0.22f * breezeSpeed) * 5f
                        scaleX = 1.06f + sin(animPhase * 0.18f) * 0.012f
                        scaleY = 1.06f + cos(animPhase * 0.16f) * 0.012f
                        translationX = swayX
                        translationY = swayY
                    }
            )
        }

        // Layer 0B: Live Animated Background Foliage (Swaying Corner Fern Fronds, Sunbeams & Drifting Pollen)
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val wind = sin(animPhase * 0.55f * breezeSpeed) * (if (isPlaying) 6.5f else 3.2f)
            val wind2 = cos(animPhase * 0.42f * breezeSpeed + 0.9f) * (if (isPlaying) 5.5f else 2.8f)

            val beamAlpha = 0.07f + if (isPlaying) bassEnergy * 0.06f else 0.01f
            for (b in 0 until 2) {
                val bx = w * (0.62f + b * 0.16f) + sin(animPhase * 0.22f + b) * 18f
                val beamPath = Path().apply {
                    moveTo(bx, 0f)
                    lineTo(bx + w * 0.14f, 0f)
                    lineTo(bx - w * 0.26f, h * 0.52f)
                    lineTo(bx - w * 0.42f, h * 0.52f)
                    close()
                }
                drawPath(
                    path = beamPath,
                    brush = Brush.verticalGradient(
                        listOf(Color(0xFFFFF4C2).copy(alpha = beamAlpha), Color.Transparent),
                        startY = 0f,
                        endY = h * 0.52f
                    )
                )
            }

            drawAnimatedBotanicalFrond(Offset(-6f, h * 0.05f), w * 0.28f, 28f + wind, Color(0x554E8C4F), Color(0x663B6E3D), 5)
            drawAnimatedBotanicalFrond(Offset(w + 6f, h * 0.07f), w * 0.26f, 152f - wind2, Color(0x55569854), Color(0x663B6E3D), 5)
            drawAnimatedBotanicalFrond(Offset(-8f, h * 0.94f), w * 0.30f, -34f + wind2 * 0.9f, Color(0x554A8248), Color(0x6638643A), 5)
            drawAnimatedBotanicalFrond(Offset(w + 8f, h * 0.92f), w * 0.28f, -146f - wind * 0.9f, Color(0x55528F4E), Color(0x6638643A), 5)

            val moteAlpha = if (isPlaying) 0.55f else 0.28f
            for (m in 0 until 8) {
                val mx = ((w * (0.08f + m * 0.12f) + sin(animPhase * 0.35f + m * 1.3f) * 20f) % w + w) % w
                val my = ((h * (0.10f + (m * 0.13f) % 0.82f) - animPhase * (if (isPlaying) 7f else 3f) + m * 41f) % h + h) % h
                drawCircle(Color(0xFFFFF3B0).copy(alpha = moteAlpha), 2.2f + (m % 3) * 1.1f, Offset(mx, my))
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(horizontal = 11.dp, vertical = 5.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // 1. TOP HEADER BAR
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(42.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    KpHeaderIconButton(
                        active = showToolsDock,
                        woodPlate = pondAssets.btnWoodRound,
                        activeBg = leafPrimary,
                        woodBorder = woodBorder,
                        idleIcon = inkPrimary,
                        creamText = creamText,
                        onClick = { onToggleToolsDock?.invoke() ?: onOpenPrefs() }
                    ) { col ->
                        drawKpSparkleIcon(col)
                    }
                    if (!readyUpdateTag.isNullOrBlank() && onInstallReadyUpdate != null) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(lotusRose)
                                .border(1.2.dp, woodDark, RoundedCornerShape(12.dp))
                                .clickable { onInstallReadyUpdate() }
                                .padding(horizontal = 7.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = "UPD",
                                color = creamText,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = PondGardenFont
                            )
                        }
                    }
                }

                // Unclipped Carved Wood & Vine ULTRA-AMP Header Plaque
                Box(
                    modifier = Modifier
                        .height(42.dp)
                        .width(190.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            showQueueSheet = false
                            showVisOverlay = false
                        },
                    contentAlignment = Alignment.Center
                ) {
                    pondAssets.woodHeaderPlate?.let { wood ->
                        Image(
                            bitmap = wood,
                            contentDescription = null,
                            contentScale = ContentScale.FillBounds,
                            modifier = Modifier.fillMaxSize()
                        )
                    } ?: Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(16.dp))
                            .background(woodBorder)
                            .border(1.5.dp, woodDark, RoundedCornerShape(16.dp))
                    )
                    Text(
                        text = "ULTRA-AMP",
                        color = creamText,
                        fontFamily = PondGardenFont,
                        fontWeight = FontWeight.Black,
                        fontSize = 15.5.sp,
                        letterSpacing = 1.5.sp
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    KpHeaderIconButton(
                        active = false,
                        woodPlate = pondAssets.btnWoodRound,
                        activeBg = leafPrimary,
                        woodBorder = woodBorder,
                        idleIcon = inkPrimary,
                        creamText = creamText,
                        onClick = onOpenDeviceScanner
                    ) { col ->
                        drawKpSearchIcon(col)
                    }
                    if (communityEnabled) {
                        KpHeaderIconButton(
                            active = showChat,
                            woodPlate = pondAssets.btnWoodRound,
                            activeBg = lotusRose,
                            woodBorder = woodBorder,
                            idleIcon = inkPrimary,
                            creamText = creamText,
                            onClick = onToggleChat
                        ) { col ->
                            drawKpChatIcon(col)
                        }
                    }
                    KpHeaderIconButton(
                        active = false,
                        woodPlate = pondAssets.btnWoodRound,
                        activeBg = lotusRose,
                        woodBorder = woodBorder,
                        idleIcon = inkPrimary,
                        creamText = creamText,
                        onClick = onCloseApp
                    ) { col ->
                        drawKpCloseIcon(col)
                    }
                }
            }

            if (showToolsDock && inlineToolsDock != null) {
                inlineToolsDock()
            }

            // MAIN BODY: Enlarged Pond Deck View, Rounded Unified Visualizer Card, or Rounded Pond Queue Sheet
            if (showVisOverlay) {
                KpUnifiedVisualizerCard(
                    isPlaying = isPlaying,
                    visState = visState,
                    parchmentImg = pondAssets.pondPanelParchment,
                    bambooFrameImg = pondAssets.pondBambooFrame,
                    parchmentTop = parchmentTop,
                    parchmentBot = parchmentBot,
                    woodBorder = woodBorder,
                    woodDark = woodDark,
                    leafPrimary = leafPrimary,
                    pondAqua = pondAqua,
                    inkPrimary = inkPrimary,
                    creamText = creamText,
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
                    parchmentImg = pondAssets.pondPanelParchment,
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
                // 2. MAIN PARCHMENT & CARVED-WOOD DECK CARD
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(2.05f)
                        .clip(RoundedCornerShape(28.dp))
                        .background(Brush.verticalGradient(listOf(parchmentTop, parchmentBot)))
                        .border(2.2.dp, woodBorder, RoundedCornerShape(28.dp))
                ) {
                    pondAssets.pondPanelParchment?.let { pTex ->
                        Image(
                            bitmap = pTex,
                            contentDescription = null,
                            contentScale = ContentScale.FillBounds,
                            modifier = Modifier.matchParentSize()
                        )
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        // 2A. OUTER BAMBOO FRAME WRAPPING CLEANLY OUTSIDE THE ANIMATED POND DISPLAY
                        val miniFrogEmerge by animateFloatAsState(
                            targetValue = if (isPlaying) 1f else 0f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessLow
                            ),
                            label = "miniFrogEmerge"
                        )
                        val mainTapAnim by animateFloatAsState(
                            targetValue = mainFrogTapBoost,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessMedium
                            ),
                            label = "mainTapAnim"
                        )
                        val leftTapAnim by animateFloatAsState(
                            targetValue = leftMiniTapBoost,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessMedium
                            ),
                            label = "leftTapAnim"
                        )
                        val rightTapAnim by animateFloatAsState(
                            targetValue = rightMiniTapBoost,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessMedium
                            ),
                            label = "rightTapAnim"
                        )

                        // Outer container: Wider & taller Bamboo Frame wraps cleanly OUTSIDE the animated pond display!
                        BoxWithConstraints(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1.06f)
                        ) {
                            // Match measured inner opening of pond_bamboo_frame.webp (10.3% H, 13.0% V)
                            // with a 1.6% bleed tucked behind the inner rail edges so there is zero seam
                            val railInsetH = maxWidth * 0.086f
                            val railInsetV = maxHeight * 0.106f

                            // Inner Animated Pond Display seated cleanly INSIDE the bamboo rails
                            BoxWithConstraints(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = railInsetH, vertical = railInsetV)
                                    .clip(RoundedCornerShape(10.dp))
                                    .pointerInput(Unit) {
                                        detectTapGestures { offset ->
                                            val nx = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                            val ny = (offset.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                                            tapRipplePos = offset
                                            when {
                                                // Tapping LEFT edge launches Rope Swing Frog from top-left!
                                                nx < 0.16f -> {
                                                    swingSide = -1
                                                    swingTriggerId += 1
                                                }
                                                // Tapping RIGHT edge launches Rope Swing Frog from top-right!
                                                nx > 0.84f -> {
                                                    swingSide = 1
                                                    swingTriggerId += 1
                                                }
                                                // Center main frog zone
                                                nx in 0.32f..0.64f && ny in 0.36f..0.94f -> {
                                                    mainFrogTapBoost = 1f
                                                    sparkleBurstPos = offset
                                                }
                                                // Left chorus frog (Daisy) zone
                                                nx in 0.16f..0.34f && ny in 0.28f..0.78f -> {
                                                    leftMiniTapBoost = 1f
                                                    sparkleBurstPos = offset
                                                }
                                                // Right chorus frog (Lotus) zone
                                                nx in 0.62f..0.84f && ny in 0.22f..0.74f -> {
                                                    rightMiniTapBoost = 1f
                                                    sparkleBurstPos = offset
                                                }
                                                else -> {
                                                    mainFrogTapBoost = 0.45f
                                                }
                                            }
                                        }
                                    }
                            ) {
                                val innerW = maxWidth
                                val innerH = maxHeight

                                // Layer 1: Borderless Sunlit Pond Water & Cattails Backdrop
                                pondAssets.pondStageScene?.let { sceneImg ->
                                    Image(
                                        bitmap = sceneImg,
                                        contentDescription = null,
                                        contentScale = ContentScale.FillBounds,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } ?: Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(Brush.verticalGradient(listOf(Color(0xFF1F6E75), Color(0xFF103F46))))
                                )

                                // Layer 2: Swimming Koi Silhouette, Water Caustics, Floating Lotus Petals, Ripples & Rope Swing Splash (NO sound bars!)
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val w = size.width
                                    val h = size.height

                                    // 2.1 Gentle swimming golden koi silhouette gliding beneath the water surface
                                    val koiT = animPhase * (if (isPlaying) 0.32f else 0.14f)
                                    val koiX = w * (0.50f + 0.34f * sin(koiT))
                                    val koiY = h * (0.64f + 0.11f * sin(koiT * 2f))
                                    val koiDx = 0.34f * cos(koiT)
                                    val koiDy = 0.22f * cos(koiT * 2f)
                                    val koiAngleDeg = (kotlin.math.atan2(koiDy, koiDx) * 180.0 / PI).toFloat()
                                    withTransform({
                                        rotate(degrees = koiAngleDeg, pivot = Offset(koiX, koiY))
                                    }) {
                                        drawOval(
                                            color = Color(0x55FF8A4C),
                                            topLeft = Offset(koiX - 16f, koiY - 5.5f),
                                            size = Size(28f, 11f)
                                        )
                                        val tailWag = sin(animPhase * 4.5f) * 3.5f
                                        val tailPath = Path().apply {
                                            moveTo(koiX - 14f, koiY)
                                            lineTo(koiX - 24f, koiY - 6f + tailWag)
                                            lineTo(koiX - 24f, koiY + 6f + tailWag)
                                            close()
                                        }
                                        drawPath(tailPath, Color(0x4DFF9E5E))
                                    }

                                    // 2.2 Drifting sunlit water caustic shimmer ribbons
                                    val causticAlpha = if (isPlaying) 0.18f + bassEnergy * 0.08f else 0.10f
                                    for (c in 0 until 5) {
                                        val cx = w * (0.15f + c * 0.18f) + sin(animPhase * 0.55f + c * 1.4f) * 18f
                                        val cy = h * (0.40f + (c % 3) * 0.16f) + cos(animPhase * 0.40f + c) * 5f
                                        val rw = w * (0.13f + (c % 2) * 0.05f)
                                        drawOval(
                                            color = Color(0xFFFFF9D6).copy(alpha = causticAlpha),
                                            topLeft = Offset(cx - rw * 0.5f, cy - 3.5f),
                                            size = Size(rw, 6.5f)
                                        )
                                    }

                                    // 2.3 Drifting pink lotus petals gliding gently across the pond
                                    for (p in 0 until 4) {
                                        val progressP = ((animPhase * (if (isPlaying) 0.045f else 0.015f) + p * 0.27f) % 1f)
                                        val px = w * (0.06f + progressP * 0.88f)
                                        val py = h * (0.48f + (p % 3) * 0.14f) + sin(animPhase * 0.8f + p * 2f) * 6f
                                        withTransform({
                                            rotate(degrees = sin(animPhase * 0.7f + p) * 24f, pivot = Offset(px, py))
                                        }) {
                                            drawOval(
                                                color = Color(0xCCFFB3C6),
                                                topLeft = Offset(px - 6f, py - 3f),
                                                size = Size(12f, 6f)
                                            )
                                        }
                                    }

                                    // 2.4 Locked splash ripples + upward water droplets under left & right lily pads
                                    val leftSplash = Offset(w * 0.21f, h * 0.59f)
                                    val rightSplash = Offset(w * 0.75f, h * 0.51f)
                                    val leftActive = (miniFrogEmerge + leftTapAnim * 0.7f).coerceIn(0f, 1.4f)
                                    val rightActive = (miniFrogEmerge + rightTapAnim * 0.7f).coerceIn(0f, 1.4f)

                                    if (leftActive > 0.08f) {
                                        val r1 = (13f + abs(sin(animPhase * 1.2f)) * 16f + leftTapAnim * 12f) * leftActive.coerceAtMost(1f)
                                        drawOval(
                                            color = Color(0xDDE0F7FA).copy(alpha = 0.65f * leftActive.coerceAtMost(1f)),
                                            topLeft = Offset(leftSplash.x - r1, leftSplash.y - r1 * 0.38f),
                                            size = Size(r1 * 2f, r1 * 0.76f),
                                            style = Stroke(width = 2.0f)
                                        )
                                        val dropLift = abs(sin(animPhase * 1.45f)) * 14f + leftTapAnim * 18f
                                        for (d in -1..1 step 2) {
                                            drawCircle(
                                                Color(0xDDE0F7FA).copy(alpha = 0.75f * leftActive.coerceAtMost(1f)),
                                                radius = 2.6f,
                                                center = Offset(leftSplash.x + d * (14f + dropLift * 0.5f), leftSplash.y - 6f - dropLift)
                                            )
                                        }
                                    }
                                    if (rightActive > 0.08f) {
                                        val r2 = (13f + abs(sin(animPhase * 1.2f + 1.5f)) * 16f + rightTapAnim * 12f) * rightActive.coerceAtMost(1f)
                                        drawOval(
                                            color = Color(0xDDE0F7FA).copy(alpha = 0.65f * rightActive.coerceAtMost(1f)),
                                            topLeft = Offset(rightSplash.x - r2, rightSplash.y - r2 * 0.38f),
                                            size = Size(r2 * 2f, r2 * 0.76f),
                                            style = Stroke(width = 2.0f)
                                        )
                                        val dropLift = abs(sin(animPhase * 1.45f + 1.57f)) * 14f + rightTapAnim * 18f
                                        for (d in -1..1 step 2) {
                                            drawCircle(
                                                Color(0xDDE0F7FA).copy(alpha = 0.75f * rightActive.coerceAtMost(1f)),
                                                radius = 2.4f,
                                                center = Offset(rightSplash.x + d * (13f + dropLift * 0.5f), rightSplash.y - 6f - dropLift)
                                            )
                                        }
                                    }

                                    // 2.5 Beat-synced double ripple ring around foreground center lily pad
                                    if (isPlaying || mainTapAnim > 0.05f) {
                                        val centerPad = Offset(w * 0.46f, h * 0.80f)
                                        val rip1 = w * (0.19f + ((animPhase * 0.16f) % 0.14f)) + mainTapAnim * 14f
                                        val rip2 = w * (0.14f + (((animPhase * 0.16f) + 0.07f) % 0.14f)) + mainTapAnim * 8f
                                        drawOval(
                                            color = Color(0x88E6FFFA),
                                            topLeft = Offset(centerPad.x - rip1, centerPad.y - rip1 * 0.31f),
                                            size = Size(rip1 * 2f, rip1 * 0.62f),
                                            style = Stroke(width = 2.0f)
                                        )
                                        drawOval(
                                            color = Color(0x55FFF8DC),
                                            topLeft = Offset(centerPad.x - rip2, centerPad.y - rip2 * 0.31f),
                                            size = Size(rip2 * 2f, rip2 * 0.62f),
                                            style = Stroke(width = 1.4f)
                                        )
                                    }

                                    // 2.6 ROPE SWING LINE + BIG SPLASH WATER FAN (when edge is tapped!)
                                    if (swingSide != 0 && swingPhase < 1f) {
                                        val anchorX = if (swingSide < 0) w * 0.03f else w * 0.97f
                                        val anchor = Offset(anchorX, 0f)
                                        val ropeLen = h * 0.46f

                                        // Rope pendulum angle: swings out from edge toward center, then swings gently back after release
                                        val ropeT = (swingPhase / 0.56f).coerceIn(0f, 1f)
                                        val swingAng = if (swingPhase <= 0.56f) {
                                            // -62 deg -> +26 deg (mirrored for right side)
                                            val deg = -62f + ropeT * 88f
                                            (if (swingSide < 0) deg else -deg) * (PI / 180.0).toFloat()
                                        } else {
                                            val retT = ((swingPhase - 0.56f) / 0.44f).coerceIn(0f, 1f)
                                            val deg = 26f * cos(retT * PI.toFloat() * 1.5f) * (1f - retT * 0.5f)
                                            (if (swingSide < 0) deg else -deg) * (PI / 180.0).toFloat()
                                        }
                                        val ropeEnd = Offset(
                                            x = anchor.x + sin(swingAng) * ropeLen,
                                            y = anchor.y + cos(swingAng) * ropeLen
                                        )
                                        drawLine(
                                            color = Color(0xFF7A4B24),
                                            start = anchor,
                                            end = ropeEnd,
                                            strokeWidth = 4.2f,
                                            cap = StrokeCap.Round
                                        )
                                        drawLine(
                                            color = Color(0xFFD6AC72),
                                            start = anchor,
                                            end = ropeEnd,
                                            strokeWidth = 1.6f,
                                            cap = StrokeCap.Round
                                        )

                                        // Splash down impact at phase 0.78 -> 1.00!
                                        if (swingPhase >= 0.76f) {
                                            val spT = ((swingPhase - 0.76f) / 0.24f).coerceIn(0f, 1f)
                                            val splashX = if (swingSide < 0) w * 0.36f else w * 0.64f
                                            val splashY = h * 0.68f
                                            val spAlpha = (1f - spT).coerceIn(0f, 1f)

                                            // 3 wide expanding splash rings
                                            for (ring in 0 until 3) {
                                                val rLocal = (spT - ring * 0.14f).coerceIn(0f, 1f)
                                                if (rLocal > 0f) {
                                                    val rr = 12f + rLocal * (w * 0.24f)
                                                    drawOval(
                                                        color = Color(0xFFE0F7FA).copy(alpha = (1f - rLocal) * 0.9f),
                                                        topLeft = Offset(splashX - rr, splashY - rr * 0.40f),
                                                        size = Size(rr * 2f, rr * 0.80f),
                                                        style = Stroke(width = 3.0f - ring * 0.6f)
                                                    )
                                                }
                                            }
                                            // Towering fan of 9 glistening water droplets!
                                            for (d in -4..4) {
                                                val dx = d * (7f + spT * 14f)
                                                val dy = -(1f - abs(d) * 0.16f) * (36f * sin(spT * PI.toFloat()))
                                                drawCircle(
                                                    color = Color(0xFFF0FDFA).copy(alpha = spAlpha),
                                                    radius = 3.6f * (1f - spT * 0.35f),
                                                    center = Offset(splashX + dx, splashY + dy)
                                                )
                                            }
                                        }
                                    }

                                    // 2.7 Interactive 3-ring staggered fingertip water tap ripple
                                    tapRipplePos?.let { tap ->
                                        for (ring in 0 until 3) {
                                            val localP = (tapRipplePhase - ring * 0.14f).coerceIn(0f, 1f)
                                            if (localP > 0f && localP < 1f) {
                                                val r = 8f + localP * (w * 0.28f)
                                                val alpha = (1f - localP) * (0.85f - ring * 0.18f)
                                                drawOval(
                                                    color = Color(0xFFFFFBE6).copy(alpha = alpha.coerceIn(0f, 1f)),
                                                    topLeft = Offset(tap.x - r, tap.y - r * 0.48f),
                                                    size = Size(r * 2f, r * 0.96f),
                                                    style = Stroke(width = 2.4f - ring * 0.5f)
                                                )
                                            }
                                        }
                                    }

                                    // 2.8 Joyful sparkle burst when tapping any frog
                                    sparkleBurstPos?.let { sp ->
                                        if (sparkleBurstPhase < 1f) {
                                            val a = (1f - sparkleBurstPhase).coerceIn(0f, 1f)
                                            for (k in 0 until 6) {
                                                val ang = (k * PI / 3.0).toFloat() + sparkleBurstPhase * 0.6f
                                                val dist = 12f + sparkleBurstPhase * 42f
                                                val sx = sp.x + cos(ang) * dist
                                                val sy = sp.y + sin(ang) * dist - sparkleBurstPhase * 14f
                                                drawKpSparkleStar(
                                                    Offset(sx, sy),
                                                    4.8f * a + 1.5f,
                                                    if (k % 2 == 0) Color(0xFFFDE047).copy(alpha = a) else Color(0xFFFFB3C6).copy(alpha = a)
                                                )
                                            }
                                        }
                                    }

                                    // 2.9 Warm golden fireflies with soft glow halo reacting to bass
                                    val fireflyAlpha = if (isPlaying) 0.92f else 0.45f
                                    for (fIdx in 0 until 7) {
                                        val fx = w * (0.10f + fIdx * 0.135f) + sin(animPhase * 0.58f + fIdx * 1.1f) * 14f
                                        val fy = h * (0.16f + (fIdx % 3) * 0.15f) + cos(animPhase * 0.48f + fIdx) * 10f
                                        val pulse = 3.4f + bassEnergy * 2.8f + abs(sin(animPhase * 0.9f + fIdx)) * 1.2f
                                        drawCircle(
                                            color = Color(0xFFFDE047).copy(alpha = fireflyAlpha * 0.25f),
                                            radius = pulse * 2.4f,
                                            center = Offset(fx, fy)
                                        )
                                        drawKpSparkleStar(Offset(fx, fy), pulse, Color(0xFFFFF59D).copy(alpha = fireflyAlpha))
                                    }
                                }

                                // Layer 3: THREE ANIMATED BOBBING & DIPPING LILY PADS (synced with water & frog leaps!)
                                val padBobRate = if (isPlaying) 1.0f else 0.45f
                                val leftPadBob = sin(animPhase * 0.95f * padBobRate) * 3.5f + leftTapAnim * 5f
                                val rightPadBob = cos(animPhase * 0.90f * padBobRate + 1.2f) * 3.2f + rightTapAnim * 5f
                                val centerPadBob = sin(animPhase * 0.80f * padBobRate + 0.5f) * 4.0f + mainTapAnim * 6f

                                val leftWave = if (isPlaying) abs(sin(animPhase * 1.45f)) else 0f
                                val rightWave = if (isPlaying) abs(sin(animPhase * 1.45f + 1.57f)) else 0f
                                val leftHop = (leftWave * 13f) + (leftTapAnim * 24f)
                                val rightHop = (rightWave * 13f) + (rightTapAnim * 24f)
                                val beatWave = if (isPlaying) abs(sin(animPhase * 1.15f)) else 0f
                                val beatBounce = -beatWave * (7f + bassEnergy * 12f)
                                val tapJump = -mainTapAnim * 26f

                                pondAssets.lilyPadFloat?.let { padImg ->
                                    val leftPadW = (innerW * 0.26f).coerceIn(60.dp, 92.dp)
                                    val rightPadW = (innerW * 0.23f).coerceIn(54.dp, 82.dp)
                                    val centerPadW = (innerW * 0.46f).coerceIn(112.dp, 168.dp)

                                    // Left animated lily pad
                                    Image(
                                        bitmap = padImg,
                                        contentDescription = null,
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .size(width = leftPadW, height = leftPadW * 0.56f)
                                            .offset(
                                                x = (innerW * 0.21f) - (leftPadW * 0.5f),
                                                y = (innerH * 0.59f) - (leftPadW * 0.28f)
                                            )
                                            .graphicsLayer {
                                                translationY = leftPadBob
                                                rotationZ = sin(animPhase * 0.7f * padBobRate) * 3.2f
                                            }
                                    )
                                    // Right animated lily pad
                                    Image(
                                        bitmap = padImg,
                                        contentDescription = null,
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .size(width = rightPadW, height = rightPadW * 0.56f)
                                            .offset(
                                                x = (innerW * 0.76f) - (rightPadW * 0.5f),
                                                y = (innerH * 0.51f) - (rightPadW * 0.28f)
                                            )
                                            .graphicsLayer {
                                                translationY = rightPadBob
                                                scaleX = -1f
                                                rotationZ = -cos(animPhase * 0.68f * padBobRate) * 3.0f
                                            }
                                    )
                                    // Center foreground animated lily pad
                                    Image(
                                        bitmap = padImg,
                                        contentDescription = null,
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .size(width = centerPadW, height = centerPadW * 0.56f)
                                            .offset(
                                                x = (innerW * 0.46f) - (centerPadW * 0.5f),
                                                y = (innerH * 0.81f) - (centerPadW * 0.28f)
                                            )
                                            .graphicsLayer {
                                                translationY = centerPadBob
                                                rotationZ = sin(animPhase * 0.60f * padBobRate + 0.8f) * 2.4f
                                            }
                                    )
                                }

                                // Soft contact shadows on the lily pads (shrink & soften dynamically when frogs hop!)
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val w = size.width
                                    val h = size.height
                                    val shadowCol = Color(0xFF0E3524)

                                    val leftVis = (miniFrogEmerge + leftTapAnim).coerceIn(0f, 1f)
                                    if (leftVis > 0.1f) {
                                        val s = (1f - (leftHop / 48f)).coerceIn(0.45f, 1f)
                                        val rw = w * 0.085f * s
                                        val rh = rw * 0.34f
                                        drawOval(
                                            color = shadowCol.copy(alpha = 0.34f * leftVis * s),
                                            topLeft = Offset(w * 0.21f - rw, h * 0.58f + leftPadBob - rh),
                                            size = Size(rw * 2f, rh * 2f)
                                        )
                                    }
                                    val rightVis = (miniFrogEmerge + rightTapAnim).coerceIn(0f, 1f)
                                    if (rightVis > 0.1f) {
                                        val s = (1f - (rightHop / 48f)).coerceIn(0.45f, 1f)
                                        val rw = w * 0.075f * s
                                        val rh = rw * 0.34f
                                        drawOval(
                                            color = shadowCol.copy(alpha = 0.32f * rightVis * s),
                                            topLeft = Offset(w * 0.76f - rw, h * 0.50f + rightPadBob - rh),
                                            size = Size(rw * 2f, rh * 2f)
                                        )
                                    }
                                    val mainLift = abs(beatBounce + tapJump)
                                    val ms = (1f - (mainLift / 56f)).coerceIn(0.50f, 1f)
                                    val mrw = w * 0.145f * ms
                                    val mrh = mrw * 0.30f
                                    drawOval(
                                        color = shadowCol.copy(alpha = 0.38f * ms),
                                        topLeft = Offset(w * 0.46f - mrw, h * 0.81f + centerPadBob - mrh),
                                        size = Size(mrw * 2f, mrh * 2f)
                                    )
                                }

                                // Layer 4: TWO DISTINCT CHORUS FROGS (Left = Upgraded Daisy+Blue Bandana, Right = Lotus Bud+Red Stripe!)
                                val leftChorusImg = pondAssets.miniFrogDaisy ?: pondAssets.miniFrog
                                val rightChorusImg = pondAssets.miniFrog
                                val leftSize = (innerH * 0.31f).coerceIn(46.dp, 68.dp)
                                val rightSize = (innerH * 0.28f).coerceIn(42.dp, 62.dp)
                                val leftStretch = (leftWave * 0.09f) + (leftTapAnim * 0.15f)
                                val rightStretch = (rightWave * 0.09f) + (rightTapAnim * 0.15f)
                                val chorusIdleBreath = sin(animPhase * 0.65f) * 0.020f

                                leftChorusImg?.let { img ->
                                    Image(
                                        bitmap = img,
                                        contentDescription = "Daisy Pond Frog",
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .size(leftSize)
                                            .offset(
                                                x = (innerW * 0.21f) - (leftSize * 0.5f),
                                                y = (innerH * 0.59f) - (leftSize * 0.82f)
                                            )
                                            .graphicsLayer {
                                                val vis = (miniFrogEmerge + leftTapAnim).coerceIn(0f, 1f)
                                                alpha = (0.18f + vis * 0.82f).coerceIn(0f, 1f)
                                                translationY = leftPadBob + (1f - vis) * 34f - leftHop
                                                val base = 0.68f + vis * 0.32f
                                                scaleX = base * (1f - leftStretch * 0.60f + chorusIdleBreath)
                                                scaleY = base * (1f + leftStretch - chorusIdleBreath * 0.5f)
                                                rotationZ = if (isPlaying || leftTapAnim > 0.05f) sin(animPhase * 1.30f) * 8.5f - leftTapAnim * 10f else sin(animPhase * 0.45f) * 2.0f
                                            }
                                    )
                                }

                                rightChorusImg?.let { img ->
                                    Image(
                                        bitmap = img,
                                        contentDescription = "Lotus Pond Frog",
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .size(rightSize)
                                            .offset(
                                                x = (innerW * 0.76f) - (rightSize * 0.5f),
                                                y = (innerH * 0.51f) - (rightSize * 0.82f)
                                            )
                                            .graphicsLayer {
                                                val vis = (miniFrogEmerge + rightTapAnim).coerceIn(0f, 1f)
                                                alpha = (0.18f + vis * 0.82f).coerceIn(0f, 1f)
                                                translationY = rightPadBob + (1f - vis) * 34f - rightHop
                                                val base = 0.68f + vis * 0.32f
                                                scaleX = -(base * (1f - rightStretch * 0.60f + chorusIdleBreath))
                                                scaleY = base * (1f + rightStretch - chorusIdleBreath * 0.5f)
                                                rotationZ = if (isPlaying || rightTapAnim > 0.05f) -sin(animPhase * 1.30f + 1.2f) * 8.5f + rightTapAnim * 10f else -sin(animPhase * 0.45f + 1.0f) * 2.0f
                                            }
                                    )
                                }

                                // Layer 5: MAIN POND FROG MASCOT (Persistent Menu-Selected Outfit + Squash-and-Stretch)
                                val mainFrogImg = pondAssets.frogForOutfit(activeOutfitIdx)
                                if (mainFrogImg != null) {
                                    val mainSize = (innerH * 0.57f).coerceIn(84.dp, 142.dp)
                                    val idleBreath = sin(animPhase * 0.58f) * 0.022f
                                    val stretch = (beatWave * (0.045f + bassEnergy * 0.065f)) + (mainTapAnim * 0.14f)
                                    val swayDeg = if (isPlaying) sin(animPhase * 0.80f) * 4.8f else sin(animPhase * 0.38f) * 1.6f

                                    Image(
                                        bitmap = mainFrogImg,
                                        contentDescription = POND_OUTFIT_NAMES.getOrElse(activeOutfitIdx) { "Pond Frog" },
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .size(mainSize)
                                            .offset(
                                                x = (innerW * 0.46f) - (mainSize * 0.5f),
                                                y = (innerH * 0.85f) - (mainSize * 0.90f)
                                            )
                                            .graphicsLayer {
                                                scaleX = (1f - stretch * 0.55f) + idleBreath
                                                scaleY = (1f + stretch) - idleBreath * 0.5f
                                                translationY = centerPadBob + beatBounce + tapJump
                                                rotationZ = swayDeg
                                            }
                                    )
                                }

                                // Layer 6: ROPE-SWINGING FROG SPRITE (swings out on edge tap & dives into water!)
                                if (swingSide != 0 && swingPhase < 0.82f) {
                                    val swingerImg = pondAssets.frogSwinging ?: pondAssets.miniFrogDaisy
                                    if (swingerImg != null) {
                                        val swingerSize = (innerH * 0.27f).coerceIn(42.dp, 64.dp)
                                        val (normX, normY, rotDeg, fadeAlpha) = if (swingPhase <= 0.56f) {
                                            val ropeT = (swingPhase / 0.56f).coerceIn(0f, 1f)
                                            val deg = -62f + ropeT * 88f
                                            val rad = ((if (swingSide < 0) deg else -deg) * PI / 180.0).toFloat()
                                            val anchorNx = if (swingSide < 0) 0.03f else 0.97f
                                            val nx = anchorNx + sin(rad) * 0.42f
                                            val ny = cos(rad) * 0.46f
                                            val rot = if (swingSide < 0) -deg * 0.55f else deg * 0.55f
                                            Quad4(nx, ny, rot, 1f)
                                        } else {
                                            // Freefall parabolic dive into water!
                                            val diveT = ((swingPhase - 0.56f) / 0.26f).coerceIn(0f, 1f)
                                            val startNx = if (swingSide < 0) 0.22f else 0.78f
                                            val endNx = if (swingSide < 0) 0.36f else 0.64f
                                            val nx = startNx + (endNx - startNx) * diveT
                                            val ny = 0.41f - sin(diveT * PI.toFloat()) * 0.10f + diveT * 0.27f
                                            val rot = (if (swingSide < 0) 1f else -1f) * (15f + diveT * 45f)
                                            val alpha = if (diveT > 0.75f) ((1f - diveT) / 0.25f).coerceIn(0f, 1f) else 1f
                                            Quad4(nx, ny, rot, alpha)
                                        }
                                        Image(
                                            bitmap = swingerImg,
                                            contentDescription = "Rope Swinging Frog",
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier
                                                .size(swingerSize)
                                                .offset(
                                                    x = (innerW * normX) - (swingerSize * 0.5f),
                                                    y = (innerH * normY) - (swingerSize * 0.25f)
                                                )
                                                .graphicsLayer {
                                                    alpha = fadeAlpha
                                                    scaleX = if (swingSide < 0) 1f else -1f
                                                    rotationZ = rotDeg
                                                }
                                        )
                                    }
                                }

                                // Top-right Favorite Heart Toggle (inside pond viewport)
                                if (activeTrack != null && onToggleFavorite != null) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(6.dp)
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xD93A2312))
                                            .border(
                                                1.4.dp,
                                                if (activeTrack.isFavorite) lotusRose else Color(0xFFE7D4A8),
                                                CircleShape
                                            )
                                            .clickable { onToggleFavorite(activeTrack) },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Canvas(modifier = Modifier.size(14.dp)) {
                                            drawKpHeart(
                                                center = Offset(size.width / 2f, size.height / 2f),
                                                radius = size.minDimension * 0.44f,
                                                color = if (activeTrack.isFavorite) Color(0xFFFF6B8B) else creamText,
                                                filled = activeTrack.isFavorite
                                            )
                                        }
                                    }
                                }
                            }

                            // Outer Bamboo, Ivy & Lotus Frame drawn ON TOP wrapping cleanly around the animated pond!
                            pondAssets.pondBambooFrame?.let { frameImg ->
                                Image(
                                    bitmap = frameImg,
                                    contentDescription = null,
                                    contentScale = ContentScale.FillBounds,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(3.dp))

                        // 2B. COMPACT STORYBOOK NOW PLAYING HUD + CARVED WOOD & LOTUS SCRUB BAR
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(1.dp)
                        ) {
                            Text(
                                text = when {
                                    activeTrack == null -> "POND GARDEN • READY"
                                    isPlaying -> "NOW PLAYING"
                                    else -> "PAUSED"
                                },
                                color = inkSecondary,
                                fontFamily = PondGardenFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.sp,
                                letterSpacing = 1.4.sp
                            )
                            Text(
                                text = (activeTrack?.title ?: "ULTRA-AMP").uppercase(),
                                color = inkPrimary,
                                fontFamily = PondGardenFont,
                                fontWeight = FontWeight.Black,
                                fontSize = 15.5.sp,
                                maxLines = 1,
                                modifier = Modifier.basicMarquee()
                            )
                            val subtitleText = activeLyric?.takeIf { it.isNotBlank() }
                                ?: activeTrack?.let {
                                    val artist = it.artist.ifBlank { "ULTRA-AMP" }
                                    val extra = if (it.bitrateKbps > 0) "${it.bitrateKbps}KBPS" else "HI-FI"
                                    "$artist • $extra"
                                }
                                ?: "TAP POND EDGE FOR ROPE SWING • QUEUE BELOW"
                            Text(
                                text = subtitleText.uppercase(),
                                color = lotusRose,
                                fontFamily = PondGardenFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )

                            val latestDuration by rememberUpdatedState(safeDuration)
                            val latestOnSeek by rememberUpdatedState(onSeekMs)
                            val isStream = activeTrack?.isStream == true
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(22.dp)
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

                                    drawLine(woodGroove, Offset(padX, cy), Offset(size.width - padX, cy), 7.5f, StrokeCap.Round)
                                    drawLine(
                                        brush = Brush.horizontalGradient(listOf(pondAqua, leafPrimary, leafBright)),
                                        start = Offset(padX, cy),
                                        end = Offset(thumbX, cy),
                                        strokeWidth = 6.5f,
                                        cap = StrokeCap.Round
                                    )
                                    drawCircle(lotusRose.copy(alpha = 0.25f), 12.5f, Offset(thumbX, cy))
                                    drawKpLotusThumb(Offset(thumbX, cy), 8.0f, lotusRose, Color(0xFFFFE082), woodDark)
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
                                    fontFamily = PondGardenFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 9.5.sp
                                )
                                val remMs = (durationMs - positionMs).coerceAtLeast(0L)
                                Text(
                                    text = if (isStream) "STREAM" else "-${formatKpTime(remMs)}",
                                    color = inkSecondary,
                                    fontFamily = PondGardenFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 9.5.sp
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(2.dp))

                        // 2C. TACTILE CARVED-WOOD & EMERALD-JADE ILLUSTRATED TRANSPORT CONTROLS
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            KpTransportButton(38.dp, pondAssets.btnWoodRound, shuffleEnabled, false, leafPrimary, lotusRose, woodBorder, inkPrimary, creamText, onToggleShuffle) { drawKpShuffleIcon(it) }
                            KpTransportButton(44.dp, pondAssets.btnWoodRound, false, false, leafPrimary, lotusRose, woodBorder, inkPrimary, creamText, onPrev) { drawKpPrevIcon(it) }
                            KpTransportButton(56.dp, pondAssets.btnPlayLeaf, isPlaying, true, leafPrimary, lotusRose, woodBorder, inkPrimary, creamText, onPlayPause) {
                                if (isPlaying) drawKpPauseIcon(it) else drawKpPlayIcon(it)
                            }
                            KpTransportButton(44.dp, pondAssets.btnWoodRound, false, false, leafPrimary, lotusRose, woodBorder, inkPrimary, creamText, onNext) { drawKpNextIcon(it) }
                            KpTransportButton(38.dp, pondAssets.btnWoodRound, repeatOneEnabled, false, leafPrimary, lotusRose, woodBorder, inkPrimary, creamText, onToggleRepeat) { drawKpRepeatIcon(it, repeatOneEnabled) }
                        }

                        // 2D. CARVED-WOOD INTEGRATED VOLUME BAR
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
                                    .size(22.dp)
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
                                Canvas(modifier = Modifier.size(15.dp)) {
                                    drawKpSpeakerIcon(if (volume <= 0.01f) lotusRose else inkPrimary, volume <= 0.01f)
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(18.dp)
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
                                    drawLine(woodGroove, Offset(padX, cy), Offset(size.width - padX, cy), 5.2f, StrokeCap.Round)
                                    drawLine(Brush.horizontalGradient(listOf(pondAqua, leafPrimary)), Offset(padX, cy), Offset(tx, cy), 5.2f, StrokeCap.Round)
                                    drawCircle(creamText, 6.0f, Offset(tx, cy))
                                    drawCircle(woodBorder, 6.0f, Offset(tx, cy), style = Stroke(2.2f))
                                }
                            }

                            Text(
                                text = "${(volume * 100).toInt()}%",
                                color = inkPrimary,
                                fontFamily = PondGardenFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.5.sp,
                                modifier = Modifier.width(34.dp),
                                textAlign = TextAlign.End
                            )
                        }
                    }
                }

                // 3. COMPACT ROUNDED PARCHMENT & CARVED-WOOD 5-BAND EQUALIZER MODULE
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(134.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(Brush.verticalGradient(listOf(parchmentTop, parchmentBot)))
                        .border(2.dp, woodBorder, RoundedCornerShape(24.dp))
                ) {
                    pondAssets.pondPanelParchment?.let { pTex ->
                        Image(
                            bitmap = pTex,
                            contentDescription = null,
                            contentScale = ContentScale.FillBounds,
                            modifier = Modifier.matchParentSize()
                        )
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (eqEnabled) leafPrimary else Color(0xFFDFD2B5))
                                    .border(1.3.dp, woodDark, RoundedCornerShape(14.dp))
                                    .clickable { onToggleEqEnabled() }
                                    .padding(horizontal = 11.dp, vertical = 2.dp),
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
                                    color = if (eqEnabled) creamText else inkPrimary,
                                    fontFamily = PondGardenFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 9.5.sp,
                                    letterSpacing = 1.0.sp
                                )
                            }

                            if (onCycleEqPreset != null && eqPresetName.isNotBlank()) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(creamText)
                                        .border(1.2.dp, lotusRose, RoundedCornerShape(12.dp))
                                        .clickable { onCycleEqPreset() }
                                        .padding(horizontal = 8.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = eqPresetName.uppercase(),
                                        color = lotusRose,
                                        fontFamily = PondGardenFont,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 8.5.sp,
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(3.dp))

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
                                    .padding(top = 15.dp, bottom = 4.dp),
                                verticalArrangement = Arrangement.SpaceBetween,
                                horizontalAlignment = Alignment.End
                            ) {
                                Text("+12dB", color = inkSecondary, fontSize = 7.5.sp, fontWeight = FontWeight.Bold, fontFamily = PondGardenFont)
                                Text("0dB", color = inkSecondary, fontSize = 7.5.sp, fontWeight = FontWeight.Bold, fontFamily = PondGardenFont)
                                Text("-12dB", color = inkSecondary, fontSize = 7.5.sp, fontWeight = FontWeight.Bold, fontFamily = PondGardenFont)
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
                                        leafPrimary = leafPrimary,
                                        leafBright = leafBright,
                                        lotusRose = lotusRose,
                                        woodBorder = woodBorder,
                                        woodGroove = woodGroove,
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
                                    .padding(top = 15.dp, bottom = 4.dp),
                                verticalArrangement = Arrangement.SpaceBetween,
                                horizontalAlignment = Alignment.Start
                            ) {
                                Text("+12dB", color = inkSecondary, fontSize = 7.5.sp, fontWeight = FontWeight.Bold, fontFamily = PondGardenFont)
                                Text("0dB", color = inkSecondary, fontSize = 7.5.sp, fontWeight = FontWeight.Bold, fontFamily = PondGardenFont)
                                Text("-12dB", color = inkSecondary, fontSize = 7.5.sp, fontWeight = FontWeight.Bold, fontFamily = PondGardenFont)
                            }
                        }
                    }
                }
            }

            // 4. PLUSH ROUNDED CARVED-WOOD & PARCHMENT BOTTOM NAVIGATION BAR
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(Brush.verticalGradient(listOf(parchmentTop, parchmentBot)))
                    .border(2.dp, woodBorder, RoundedCornerShape(22.dp))
            ) {
                pondAssets.pondPanelParchment?.let { pTex ->
                    Image(
                        bitmap = pTex,
                        contentDescription = null,
                        contentScale = ContentScale.FillBounds,
                        modifier = Modifier.matchParentSize()
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 10.dp),
                    horizontalArrangement = Arrangement.SpaceAround,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    KpBottomNavItem(!showQueueSheet && !showVisOverlay, leafPrimary, woodDark, inkPrimary, creamText, null, {
                        showQueueSheet = false
                        showVisOverlay = false
                    }) { drawKpLilyNavIcon(it) }

                    KpBottomNavItem(showVisOverlay, leafPrimary, woodDark, inkPrimary, creamText, null, {
                        showVisOverlay = !showVisOverlay
                        if (showVisOverlay) showQueueSheet = false
                    }) { drawKpWaveNavIcon(it) }

                    KpBottomNavItem(showQueueSheet, leafPrimary, woodDark, inkPrimary, creamText, if (indexedTracks.isNotEmpty()) "${indexedTracks.size}" else null, {
                        showQueueSheet = !showQueueSheet
                        if (showQueueSheet) showVisOverlay = false
                    }) { drawKpQueueNavIcon(it) }

                    KpBottomNavItem(false, leafPrimary, woodDark, inkPrimary, creamText, null, onOpenPrefs) {
                        drawKpSlidersNavIcon(it)
                    }
                }
            }
        }
    }
}

private data class Quad4(val a: Float, val b: Float, val c: Float, val d: Float)

private fun DrawScope.drawAnimatedBotanicalFrond(
    anchor: Offset,
    length: Float,
    baseAngleDeg: Float,
    leafColor: Color,
    stemColor: Color,
    leafPairs: Int
) {
    withTransform({
        rotate(degrees = baseAngleDeg, pivot = anchor)
    }) {
        val end = Offset(anchor.x + length, anchor.y)
        drawLine(stemColor, anchor, end, 2.6f, StrokeCap.Round)
        for (i in 1..leafPairs) {
            val t = i.toFloat() / (leafPairs + 0.5f)
            val lx = anchor.x + length * t
            val leafLen = (length * 0.24f) * (1.15f - t * 0.45f)
            val leafW = leafLen * 0.42f
            for (side in -1..1 step 2) {
                withTransform({
                    rotate(degrees = side * 42f, pivot = Offset(lx, anchor.y))
                }) {
                    drawOval(leafColor, Offset(lx, anchor.y - leafW * 0.5f), Size(leafLen, leafW))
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
    leafPrimary: Color,
    leafBright: Color,
    lotusRose: Color,
    woodBorder: Color,
    woodGroove: Color,
    ink: Color,
    onChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val latestOnChange by rememberUpdatedState(onChange)
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            color = if (enabled) ink else Color(0xFF7B6B56),
            fontFamily = PondGardenFont,
            fontWeight = FontWeight.Bold,
            fontSize = 9.sp,
            maxLines = 1
        )
        Spacer(modifier = Modifier.height(2.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .pointerInput(Unit) {
                    detectTapGestures { pos ->
                        latestOnChange((1f - (pos.y / size.height.coerceAtLeast(1))).coerceIn(0f, 1f))
                    }
                }
                .pointerInput(Unit) {
                    detectVerticalDragGestures { change, _ ->
                        change.consume()
                        latestOnChange((1f - (change.position.y / size.height.coerceAtLeast(1))).coerceIn(0f, 1f))
                    }
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cx = size.width / 2f
                val padY = 7f
                val trackTop = padY
                val trackBottom = size.height - padY
                val trackH = (trackBottom - trackTop).coerceAtLeast(1f)
                val thumbY = trackBottom - trackH * level.coerceIn(0f, 1f)

                val ticks = 6
                for (t in 0..ticks) {
                    val ty = trackTop + (trackH * t / ticks)
                    val isMajor = t == 0 || t == ticks / 2 || t == ticks
                    val tw = if (isMajor) 5.0f else 2.8f
                    val tickCol = if (isMajor) Color(0xFF7A4B24) else Color(0xFFB39B74)
                    drawLine(tickCol, Offset(cx - 8f - tw, ty), Offset(cx - 8f, ty), 1.2f)
                    drawLine(tickCol, Offset(cx + 8f, ty), Offset(cx + 8f + tw, ty), 1.2f)
                }

                drawRoundRect(woodGroove, Offset(cx - 4.2f, trackTop), Size(8.4f, trackH), CornerRadius(4.2f, 4.2f))
                drawRoundRect(woodBorder, Offset(cx - 4.2f, trackTop), Size(8.4f, trackH), CornerRadius(4.2f, 4.2f), style = Stroke(1.0f))

                val fillH = (trackBottom - thumbY).coerceAtLeast(2f)
                val fillColors = if (enabled) listOf(leafBright, leafPrimary) else listOf(Color(0xFFA09585), Color(0xFF7A7063))
                drawRoundRect(Brush.verticalGradient(fillColors, startY = thumbY, endY = trackBottom), Offset(cx - 3.0f, thumbY), Size(6.0f, fillH), CornerRadius(3.0f, 3.0f))

                val capW = 22f
                val capH = 11f
                drawRoundRect(
                    Brush.verticalGradient(listOf(Color(0xFFFDF3DC), Color(0xFFD6AC72)), startY = thumbY - capH / 2f, endY = thumbY + capH / 2f),
                    Offset(cx - capW / 2f, thumbY - capH / 2f),
                    Size(capW, capH),
                    CornerRadius(5.5f, 5.5f)
                )
                drawRoundRect(if (enabled) woodBorder else Color(0xFF7A7063), Offset(cx - capW / 2f, thumbY - capH / 2f), Size(capW, capH), CornerRadius(5.5f, 5.5f), style = Stroke(1.6f))
                drawLine(if (enabled) lotusRose else Color(0xFF8A7D6D), Offset(cx - capW * 0.26f, thumbY), Offset(cx + capW * 0.26f, thumbY), 2.2f, StrokeCap.Round)
            }
        }
    }
}

@Composable
private fun KpTransportButton(
    size: Dp,
    plateImg: ImageBitmap?,
    active: Boolean,
    isPrimaryPlay: Boolean,
    leafPrimary: Color,
    lotusRose: Color,
    woodBorder: Color,
    ink: Color,
    creamText: Color,
    onClick: () -> Unit,
    iconDraw: DrawScope.(Color) -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.87f else if (active && !isPrimaryPlay) 1.06f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "kpTransportScale"
    )
    Box(
        modifier = Modifier
            .size(size)
            .graphicsLayer { scaleX = pressScale; scaleY = pressScale }
            .clickable(interactionSource = interactionSource, indication = null) { onClick() },
        contentAlignment = Alignment.Center
    ) {
        if (plateImg != null) {
            Image(bitmap = plateImg, contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
            if (active && !isPrimaryPlay) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .padding(3.dp)
                        .clip(CircleShape)
                        .background(lotusRose.copy(alpha = 0.24f))
                        .border(2.dp, lotusRose, CircleShape)
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .background(if (isPrimaryPlay) leafPrimary else if (active) lotusRose else Color(0xFFE5CFA0))
                    .border(2.dp, woodBorder, CircleShape)
            )
        }
        Canvas(modifier = Modifier.size(if (isPrimaryPlay) 22.dp else 17.dp)) {
            iconDraw(when { isPrimaryPlay -> creamText; active -> Color(0xFF8C1D3A); else -> ink })
        }
    }
}

@Composable
private fun KpHeaderIconButton(
    active: Boolean,
    woodPlate: ImageBitmap?,
    activeBg: Color,
    woodBorder: Color,
    idleIcon: Color,
    creamText: Color,
    onClick: () -> Unit,
    iconDraw: DrawScope.(Color) -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.85f else if (active) 1.06f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "kpHeaderBtnScale"
    )
    Box(
        modifier = Modifier
            .size(34.dp)
            .graphicsLayer { scaleX = pressScale; scaleY = pressScale }
            .clickable(interactionSource = interactionSource, indication = null) { onClick() },
        contentAlignment = Alignment.Center
    ) {
        if (woodPlate != null) {
            Image(bitmap = woodPlate, contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
            if (active) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .padding(3.dp)
                        .clip(CircleShape)
                        .background(activeBg.copy(alpha = 0.72f))
                        .border(1.5.dp, creamText, CircleShape)
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .background(if (active) activeBg else Color(0xFFE7D3A8))
                    .border(1.4.dp, woodBorder, CircleShape)
            )
        }
        Canvas(modifier = Modifier.size(15.dp)) {
            iconDraw(if (active) creamText else idleIcon)
        }
    }
}

@Composable
private fun KpBottomNavItem(
    active: Boolean,
    activeBg: Color,
    woodDark: Color,
    idleInk: Color,
    creamText: Color,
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
            .height(34.dp)
            .graphicsLayer { scaleX = navScale; scaleY = navScale }
            .clip(RoundedCornerShape(16.dp))
            .background(if (active) activeBg else Color.Transparent)
            .then(if (active) Modifier.border(1.2.dp, woodDark, RoundedCornerShape(16.dp)) else Modifier)
            .clickable(interactionSource = interactionSource, indication = null) { onClick() }
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Canvas(modifier = Modifier.size(20.dp)) { iconDraw(if (active) creamText else idleInk) }
            if (!badge.isNullOrBlank()) {
                Text(badge, color = if (active) creamText else idleInk, fontFamily = PondGardenFont, fontWeight = FontWeight.Bold, fontSize = 10.sp)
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
    parchmentImg: ImageBitmap?,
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
    val leafPrimary = Color(0xFF2E6F3A)
    val lotusRose = Color(0xFFD94B6A)
    val woodBorder = Color(0xFF8B5A2B)
    val woodDark = Color(0xFF5A3617)
    val ink = Color(0xFF2A1E14)
    val inkSec = Color(0xFF5A3E24)
    val creamText = Color(0xFFFFF8E7)

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(28.dp))
            .background(Color(0xFFFAF4E4))
            .border(2.2.dp, woodBorder, RoundedCornerShape(28.dp))
    ) {
        parchmentImg?.let { Image(it, null, contentScale = ContentScale.FillBounds, modifier = Modifier.matchParentSize()) }
        Column(modifier = Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("POND QUEUE (${indexedTracks.size})", color = ink, fontFamily = PondGardenFont, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    KpMiniActionPill("+FILES", leafPrimary, woodDark, onAddFiles)
                    KpMiniActionPill("SCAN", leafPrimary, woodDark, onOpenDeviceScanner)
                    KpMiniActionPill("URL", Color(0xFF238A8F), woodDark, onOpenUrlDialog)
                    KpMiniActionPill("LISTS", lotusRose, woodDark, onOpenPlaylistDialog)
                }
            }

            if (indexedTracks.isEmpty()) {
                Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                    Text(
                        text = "No tracks loaded yet.\nTap +FILES, SCAN, or URL above to add music.",
                        color = inkSec,
                        fontFamily = PondGardenFont,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                LazyColumn(state = playlistListState, modifier = Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(indexedTracks, key = { (idx, tr) -> "${idx}_${tr.sha256}_${tr.title}" }) { (idx, track) ->
                        val isCurrent = idx == currentIndex
                        val isSelected = idx == selectedIndex
                        val rowBg = when { isCurrent -> leafPrimary; isSelected -> Color(0xFFE7D8B6); else -> Color(0xFFF4ECDA) }
                        val rowFg = if (isCurrent) creamText else ink
                        val rowSub = if (isCurrent) Color(0xFFE2F5D8) else inkSec

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(rowBg)
                                .border(1.3.dp, if (isCurrent) woodDark else Color(0xFFC5A87E), RoundedCornerShape(16.dp))
                                .clickable { onSelectTrack(idx); onPlayTrack(idx) }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (isCurrent && isPlaying) {
                                Canvas(modifier = Modifier.size(14.dp)) {
                                    for (b in 0 until 3) {
                                        val h = (0.3f + 0.7f * abs(sin(animPhase * 1.1f + b * 1.4f))) * size.height
                                        drawRoundRect(Color(0xFFBEF264), Offset(b * 5f, size.height - h), Size(3.2f, h), CornerRadius(1.5f, 1.5f))
                                    }
                                }
                            } else {
                                Text("%02d".format(idx + 1), color = rowSub, fontFamily = PondGardenFont, fontWeight = FontWeight.Bold, fontSize = 10.5.sp)
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(track.title, color = rowFg, fontFamily = PondGardenFont, fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.SemiBold, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (track.artist.isNotBlank()) {
                                    Text(track.artist, color = rowSub, fontFamily = PondGardenFont, fontSize = 10.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            if (onToggleFavorite != null) {
                                Box(modifier = Modifier.size(24.dp).clickable { onToggleFavorite(track) }, contentAlignment = Alignment.Center) {
                                    Canvas(modifier = Modifier.size(13.dp)) {
                                        drawKpHeart(Offset(size.width / 2f, size.height / 2f), size.minDimension * 0.44f, if (track.isFavorite) Color(0xFFFF6B8B) else rowSub, track.isFavorite)
                                    }
                                }
                            }
                            Text(if (track.isStream) "LIVE" else formatKpTime(track.durationMs), color = rowSub, fontFamily = PondGardenFont, fontWeight = FontWeight.Bold, fontSize = 10.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun KpMiniActionPill(label: String, bg: Color, borderCol: Color, onClick: () -> Unit) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.90f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "kpPillScale"
    )
    Box(
        modifier = Modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .border(1.1.dp, borderCol, RoundedCornerShape(12.dp))
            .clickable(interactionSource = interactionSource, indication = null) { onClick() }
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Text(label, color = Color(0xFFFFF8E7), fontFamily = PondGardenFont, fontWeight = FontWeight.Bold, fontSize = 9.5.sp)
    }
}

@Composable
private fun KpUnifiedVisualizerCard(
    isPlaying: Boolean,
    visState: UnifiedVisualizerState,
    parchmentImg: ImageBitmap?,
    bambooFrameImg: ImageBitmap?,
    parchmentTop: Color,
    parchmentBot: Color,
    woodBorder: Color,
    woodDark: Color,
    leafPrimary: Color,
    pondAqua: Color,
    inkPrimary: Color,
    creamText: Color,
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
        listOf("RIPPLES" to VIS_PRESET_POND_RIPPLES, "LILY BARS" to VIS_PRESET_LILY_BARS, "FIREFLIES" to VIS_PRESET_FIREFLY_DRIFT)
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(28.dp))
            .background(Brush.verticalGradient(listOf(parchmentTop, parchmentBot)))
            .border(2.2.dp, woodBorder, RoundedCornerShape(28.dp))
    ) {
        parchmentImg?.let { Image(it, null, contentScale = ContentScale.FillBounds, modifier = Modifier.matchParentSize()) }
        Column(modifier = Modifier.fillMaxSize().padding(11.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.weight(1f)) {
                    KpMiniActionPill("<", leafPrimary, woodDark, onPrevVisPreset)
                    Text("${safePreset + 1}/${VIS_PRESET_NAMES.size} $presetName", color = inkPrimary, fontFamily = PondGardenFont, fontWeight = FontWeight.ExtraBold, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    KpMiniActionPill(">", leafPrimary, woodDark, onCycleVisPreset)
                }
                Spacer(modifier = Modifier.width(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    KpMiniActionPill("FULL", pondAqua, woodDark, onOpenFullscreenVis)
                    KpMiniActionPill("POND ✕", woodBorder, woodDark, onClose)
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                pondPresets.forEach { (label, presetId) ->
                    val active = safePreset == presetId
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(30.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (active) leafPrimary else Color(0xFFF6EFE0))
                            .border(1.4.dp, if (active) woodDark else woodBorder, RoundedCornerShape(14.dp))
                            .clickable { onSelectVisPreset(presetId) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(label, color = if (active) creamText else inkPrimary, fontFamily = PondGardenFont, fontWeight = FontWeight.Bold, fontSize = 9.5.sp, maxLines = 1)
                    }
                }
            }

            Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                bambooFrameImg?.let { Image(it, null, contentScale = ContentScale.FillBounds, modifier = Modifier.fillMaxSize()) }
                Box(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 14.dp).clip(RoundedCornerShape(14.dp))) {
                    UltraAmpGlVisualizer(isPlaying = isPlaying, visState = visState, enableClick = true, onTap = onCycleVisPreset, modifier = Modifier.fillMaxSize())
                }
            }
        }
    }
}

// ============================================================================
// POND GARDEN BOTANICAL ICON PRIMITIVES
// ============================================================================

private fun DrawScope.drawKpLotusThumb(center: Offset, radius: Float, petalColor: Color, centerGold: Color, outline: Color) {
    val leftPetal = Path().apply {
        moveTo(center.x, center.y + radius * 0.65f)
        cubicTo(center.x - radius * 1.25f, center.y + radius * 0.45f, center.x - radius * 1.20f, center.y - radius * 0.65f, center.x - radius * 0.25f, center.y - radius * 0.55f)
        close()
    }
    val rightPetal = Path().apply {
        moveTo(center.x, center.y + radius * 0.65f)
        cubicTo(center.x + radius * 1.25f, center.y + radius * 0.45f, center.x + radius * 1.20f, center.y - radius * 0.65f, center.x + radius * 0.25f, center.y - radius * 0.55f)
        close()
    }
    val centerPetal = Path().apply {
        moveTo(center.x, center.y - radius * 1.05f)
        cubicTo(center.x + radius * 0.72f, center.y - radius * 0.25f, center.x + radius * 0.65f, center.y + radius * 0.60f, center.x, center.y + radius * 0.75f)
        cubicTo(center.x - radius * 0.65f, center.y + radius * 0.60f, center.x - radius * 0.72f, center.y - radius * 0.25f, center.x, center.y - radius * 1.05f)
        close()
    }
    drawPath(leftPetal, petalColor)
    drawPath(rightPetal, petalColor)
    drawPath(leftPetal, outline, style = Stroke(1.3f, join = StrokeJoin.Round))
    drawPath(rightPetal, outline, style = Stroke(1.3f, join = StrokeJoin.Round))
    drawPath(centerPetal, petalColor)
    drawPath(centerPetal, outline, style = Stroke(1.4f, join = StrokeJoin.Round))
    drawCircle(centerGold, radius * 0.26f, Offset(center.x, center.y + radius * 0.10f))
}

private fun DrawScope.drawKpLilyNavIcon(color: Color) {
    val c = Offset(size.width * 0.5f, size.height * 0.54f)
    val r = size.minDimension * 0.42f
    drawArc(color, 22f, 316f, true, Offset(c.x - r, c.y - r * 0.78f), Size(r * 2f, r * 1.56f), style = Stroke(2.2f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawCircle(color, r * 0.22f, Offset(c.x - r * 0.15f, c.y - r * 0.10f))
}

private fun DrawScope.drawKpHeart(center: Offset, radius: Float, color: Color, filled: Boolean) {
    val p = Path().apply {
        moveTo(center.x, center.y + radius * 0.85f)
        cubicTo(center.x - radius * 1.35f, center.y + radius * 0.10f, center.x - radius * 1.15f, center.y - radius * 0.95f, center.x, center.y - radius * 0.28f)
        cubicTo(center.x + radius * 1.15f, center.y - radius * 0.95f, center.x + radius * 1.35f, center.y + radius * 0.10f, center.x, center.y + radius * 0.85f)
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
    drawRoundRect(color, Offset(size.width * 0.12f, size.height * 0.16f), Size(size.width * 0.76f, size.height * 0.58f), CornerRadius(4f, 4f), style = Stroke(2f))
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
    val p1 = Path().apply { moveTo(size.width * 0.50f, size.height * 0.20f); lineTo(size.width * 0.12f, size.height * 0.50f); lineTo(size.width * 0.50f, size.height * 0.80f); close() }
    val p2 = Path().apply { moveTo(size.width * 0.88f, size.height * 0.20f); lineTo(size.width * 0.50f, size.height * 0.50f); lineTo(size.width * 0.88f, size.height * 0.80f); close() }
    drawPath(p1, color); drawPath(p2, color)
}

private fun DrawScope.drawKpNextIcon(color: Color) {
    val p1 = Path().apply { moveTo(size.width * 0.12f, size.height * 0.20f); lineTo(size.width * 0.50f, size.height * 0.50f); lineTo(size.width * 0.12f, size.height * 0.80f); close() }
    val p2 = Path().apply { moveTo(size.width * 0.50f, size.height * 0.20f); lineTo(size.width * 0.88f, size.height * 0.50f); lineTo(size.width * 0.50f, size.height * 0.80f); close() }
    drawPath(p1, color); drawPath(p2, color)
}

private fun DrawScope.drawKpShuffleIcon(color: Color) {
    val sw = 2.1f
    drawLine(color, Offset(size.width * 0.15f, size.height * 0.28f), Offset(size.width * 0.82f, size.height * 0.72f), sw, StrokeCap.Round)
    drawLine(color, Offset(size.width * 0.15f, size.height * 0.72f), Offset(size.width * 0.82f, size.height * 0.28f), sw, StrokeCap.Round)
    drawLine(color, Offset(size.width * 0.68f, size.height * 0.20f), Offset(size.width * 0.84f, size.height * 0.28f), sw, StrokeCap.Round)
    drawLine(color, Offset(size.width * 0.68f, size.height * 0.80f), Offset(size.width * 0.84f, size.height * 0.72f), sw, StrokeCap.Round)
}

private fun DrawScope.drawKpRepeatIcon(color: Color, repeatOne: Boolean) {
    drawRoundRect(color, Offset(size.width * 0.16f, size.height * 0.24f), Size(size.width * 0.68f, size.height * 0.52f), CornerRadius(5f, 5f), style = Stroke(2.1f))
    if (repeatOne) drawCircle(color, size.minDimension * 0.12f, Offset(size.width * 0.5f, size.height * 0.5f))
}

private fun DrawScope.drawKpSpeakerIcon(color: Color, muted: Boolean) {
    val p = Path().apply {
        moveTo(size.width * 0.12f, size.height * 0.36f); lineTo(size.width * 0.34f, size.height * 0.36f)
        lineTo(size.width * 0.58f, size.height * 0.16f); lineTo(size.width * 0.58f, size.height * 0.84f)
        lineTo(size.width * 0.34f, size.height * 0.64f); lineTo(size.width * 0.12f, size.height * 0.64f); close()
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
