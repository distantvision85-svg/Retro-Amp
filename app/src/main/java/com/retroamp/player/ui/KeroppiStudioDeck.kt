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
import androidx.compose.ui.draw.drawWithContent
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

    // Middle frog random cute tap reaction state (0=Spin-Dance Sparkles, 1=Musical Croak, 2=Tongue Fly Catch, 3=Sunbeam Petal Shower)
    var mainDiveTriggerId by remember { mutableIntStateOf(0) }
    var mainDivePhase by remember { mutableFloatStateOf(1f) }
    var mainTapReactionIdx by remember { mutableIntStateOf(0) }

    // Right side frog fishing catch state (0f..1f)
    var fishCatchTriggerId by remember { mutableIntStateOf(0) }
    var fishCatchPhase by remember { mutableFloatStateOf(1f) }

    // Interactive jumping fish state
    var fishJumpTriggerId by remember { mutableIntStateOf(0) }
    var fishJumpPhase by remember { mutableFloatStateOf(1f) }
    var fishJumpStartNx by remember { mutableFloatStateOf(0.38f) }

    // Interactive pond flower bloom state (0 = left lotus, 1 = right lotus, 2 = foreground lotus)
    var flowerBurstIdx by remember { mutableIntStateOf(-1) }
    var flowerBurstTriggerId by remember { mutableIntStateOf(0) }
    var flowerBurstPhase by remember { mutableFloatStateOf(1f) }

    // Frog tongue shooting out to catch buzzing fly particles
    var tongueFrogIdx by remember { mutableIntStateOf(-1) } // 0=left, 1=center, 2=right
    var tongueTargetNx by remember { mutableFloatStateOf(0.5f) }
    var tongueTargetNy by remember { mutableFloatStateOf(0.36f) }
    var tonguePhase by remember { mutableFloatStateOf(1f) }
    var tongueTriggerId by remember { mutableIntStateOf(0) }

    // Swap lower module between 5-Band Insect EQ and inline Pond Playlist
    var lowerCardShowsPlaylist by remember { mutableStateOf(false) }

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
    LaunchedEffect(mainDiveTriggerId) {
        if (mainDiveTriggerId > 0) {
            mainDivePhase = 0f
            while (mainDivePhase < 1f) {
                mainDivePhase = (mainDivePhase + 0.020f).coerceAtMost(1f)
                kotlinx.coroutines.delay(22L)
            }
        }
    }
    LaunchedEffect(fishCatchTriggerId) {
        if (fishCatchTriggerId > 0) {
            fishCatchPhase = 0f
            while (fishCatchPhase < 1f) {
                fishCatchPhase = (fishCatchPhase + 0.022f).coerceAtMost(1f)
                kotlinx.coroutines.delay(22L)
            }
        }
    }
    LaunchedEffect(fishJumpTriggerId) {
        if (fishJumpTriggerId > 0) {
            fishJumpPhase = 0f
            while (fishJumpPhase < 1f) {
                fishJumpPhase = (fishJumpPhase + 0.026f).coerceAtMost(1f)
                kotlinx.coroutines.delay(20L)
            }
        }
    }
    LaunchedEffect(flowerBurstTriggerId) {
        if (flowerBurstTriggerId > 0) {
            flowerBurstPhase = 0f
            while (flowerBurstPhase < 1f) {
                flowerBurstPhase = (flowerBurstPhase + 0.028f).coerceAtMost(1f)
                kotlinx.coroutines.delay(20L)
            }
            flowerBurstIdx = -1
        }
    }
    LaunchedEffect(tongueTriggerId) {
        if (tongueTriggerId > 0) {
            tonguePhase = 0f
            while (tonguePhase < 1f) {
                tonguePhase = (tonguePhase + 0.075f).coerceAtMost(1f)
                kotlinx.coroutines.delay(18L)
            }
            tongueFrogIdx = -1
        }
    }
    // Periodic lively frog tongue zap at drifting fly particles
    LaunchedEffect(isPlaying) {
        var tick = 0
        while (true) {
            kotlinx.coroutines.delay(if (isPlaying) 2800L else 5200L)
            if (mainDivePhase >= 1f && tonguePhase >= 1f) {
                val fIdx = tick % 3
                tongueFrogIdx = fIdx
                tongueTargetNx = when (fIdx) {
                    0 -> 0.29f + ((tick * 17) % 10) * 0.012f
                    2 -> 0.65f - ((tick * 13) % 10) * 0.012f
                    else -> 0.42f + ((tick * 19) % 12) * 0.014f
                }
                tongueTargetNy = 0.26f + ((tick * 11) % 8) * 0.022f
                tongueTriggerId += 1
                tick += 1
            }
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
                        woodPlate = pondAssets.btnWoodRect,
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
                        woodPlate = pondAssets.btnWoodRect,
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
                            woodPlate = pondAssets.btnWoodRect,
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
                        woodPlate = pondAssets.btnWoodRect,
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
                    bambooFrameImg = pondAssets.pondWillowFrame,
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
                        .kpWovenBranchFrame(28.dp, pondAssets.frameCornerVine, 52.dp, tier = 2)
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

                        // Outer container: Expanded Deeper Pond framed by Weeping Willow (top/sides) & Mossy Mushroom Log (bottom)!
                        BoxWithConstraints(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1.42f)
                        ) {
                            val outerW = maxWidth
                            val outerH = maxHeight

                            // Inner Animated Pond Display expanded wide & deep into the illuminated underwater zone
                            BoxWithConstraints(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(start = 5.dp, end = 5.dp, top = 4.dp, bottom = 14.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .pointerInput(Unit) {
                                        detectTapGestures { offset ->
                                            val nx = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                            val ny = (offset.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                                            tapRipplePos = offset
                                            when {
                                                // Interactive Pond Flowers (3 lotus blooms)
                                                (nx in 0.06f..0.22f && ny in 0.52f..0.68f) -> {
                                                    flowerBurstIdx = 0
                                                    flowerBurstTriggerId += 1
                                                    sparkleBurstPos = offset
                                                }
                                                (nx in 0.78f..0.95f && ny in 0.44f..0.60f) -> {
                                                    flowerBurstIdx = 1
                                                    flowerBurstTriggerId += 1
                                                    sparkleBurstPos = offset
                                                }
                                                (nx in 0.58f..0.76f && ny in 0.60f..0.77f) -> {
                                                    flowerBurstIdx = 2
                                                    flowerBurstTriggerId += 1
                                                    sparkleBurstPos = offset
                                                }
                                                // Deep underwater zone -> make a fish jump out of the water!
                                                ny > 0.77f -> {
                                                    fishJumpStartNx = nx.coerceIn(0.18f, 0.82f)
                                                    fishJumpTriggerId += 1
                                                    sparkleBurstPos = offset
                                                }
                                                // Left edge -> Rope Swing Frog from top-left!
                                                nx < 0.14f -> {
                                                    swingSide = -1
                                                    swingTriggerId += 1
                                                }
                                                // Right edge -> Rope Swing Frog from top-right!
                                                nx > 0.86f -> {
                                                    swingSide = 1
                                                    swingTriggerId += 1
                                                }
                                                // Middle Main Frog -> Cycles randomly through 4 cute non-backflip reactions!
                                                nx in 0.34f..0.58f && ny in 0.28f..0.66f -> {
                                                    val nextReaction = (mainTapReactionIdx + kotlin.random.Random.nextInt(1, 4)) % 4
                                                    mainTapReactionIdx = nextReaction
                                                    mainFrogTapBoost = 1f
                                                    mainDiveTriggerId += 1
                                                    if (nextReaction == 2) {
                                                        tongueFrogIdx = 1
                                                        tongueTargetNx = (0.28f + kotlin.random.Random.nextFloat() * 0.44f)
                                                        tongueTargetNy = (0.20f + kotlin.random.Random.nextFloat() * 0.22f)
                                                        tongueTriggerId += 1
                                                    }
                                                    sparkleBurstPos = offset
                                                }
                                                // Right Fishing Frog -> Yanks fishing rod & catches a fish!
                                                nx in 0.62f..0.86f && ny in 0.22f..0.56f -> {
                                                    rightMiniTapBoost = 1f
                                                    fishCatchTriggerId += 1
                                                    sparkleBurstPos = offset
                                                }
                                                // Left Chorus Frog (Daisy) -> Happy hop + shoots tongue at a fly!
                                                nx in 0.14f..0.34f && ny in 0.24f..0.56f -> {
                                                    leftMiniTapBoost = 1f
                                                    tongueFrogIdx = 0
                                                    tongueTargetNx = (nx + 0.14f).coerceIn(0.25f, 0.75f)
                                                    tongueTargetNy = (ny - 0.08f).coerceIn(0.16f, 0.45f)
                                                    tongueTriggerId += 1
                                                    sparkleBurstPos = offset
                                                }
                                                // Tapping upper pond shoots nearest frog's tongue out to catch a fly there!
                                                else -> {
                                                    tongueFrogIdx = when {
                                                        nx < 0.35f -> 0
                                                        nx > 0.65f -> 2
                                                        else -> 1
                                                    }
                                                    tongueTargetNx = nx
                                                    tongueTargetNy = ny
                                                    tongueTriggerId += 1
                                                    sparkleBurstPos = offset
                                                }
                                            }
                                        }
                                    }
                            ) {
                                val innerW = maxWidth
                                val innerH = maxHeight

                                // Layer 1: Expanded Pond Backdrop (Upper sunlit pond + Deep Underwater Reef below!)
                                Box(modifier = Modifier.fillMaxSize()) {
                                    pondAssets.pondStageScene?.let { sceneImg ->
                                        Image(
                                            bitmap = sceneImg,
                                            contentDescription = null,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .fillMaxHeight(0.76f)
                                                .align(Alignment.TopCenter)
                                        )
                                    }
                                    // Seamless Hand-Painted Underwater Riverbed (mossy pebbles, seagrass & dappled light)
                                    pondAssets.pondUnderwaterBed?.let { uwImg ->
                                        Image(
                                            bitmap = uwImg,
                                            contentDescription = null,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .fillMaxHeight(0.44f)
                                                .align(Alignment.BottomCenter)
                                        )
                                    } ?: Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .fillMaxHeight(0.42f)
                                            .align(Alignment.BottomCenter)
                                            .background(
                                                Brush.verticalGradient(
                                                    listOf(Color.Transparent, Color(0xD8134E57), Color(0xFF072329))
                                                )
                                            )
                                    )
                                }

                                // Layer 2: Penetrating Underwater Light Shafts, Illuminated Fish, Jumping Fish,
                                //          Caustics, Drifting Petals, Buzzing Flies, Fishing Line & Splash FX!
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val w = size.width
                                    val h = size.height

                                    // 2.1 Volumetric Sunbeams penetrating down through the water into the deep zone!
                                    val shaftBaseAlpha = if (isPlaying) 0.22f + bassEnergy * 0.10f else 0.14f
                                    for (s in 0 until 4) {
                                        val topX = w * (0.18f + s * 0.21f) + sin(animPhase * 0.35f + s) * 14f
                                        val botX = topX - w * 0.10f + sin(animPhase * 0.45f + s * 1.3f) * 10f
                                        val shaftW = w * (0.08f + (s % 2) * 0.03f)
                                        val shaftPath = Path().apply {
                                            moveTo(topX, h * 0.04f)
                                            lineTo(topX + shaftW, h * 0.04f)
                                            lineTo(botX + shaftW * 1.7f, h * 0.96f)
                                            lineTo(botX - shaftW * 0.3f, h * 0.96f)
                                            close()
                                        }
                                        drawPath(
                                            path = shaftPath,
                                            brush = Brush.verticalGradient(
                                                listOf(
                                                    Color(0xFFFFF8C9).copy(alpha = shaftBaseAlpha * 0.7f),
                                                    Color(0xFF99F6E4).copy(alpha = shaftBaseAlpha),
                                                    Color(0xFF2DD4BF).copy(alpha = shaftBaseAlpha * 0.55f),
                                                    Color.Transparent
                                                ),
                                                startY = h * 0.04f,
                                                endY = h * 0.96f
                                            )
                                        )
                                    }

                                    // 2.2 Three Illuminated Underwater Pond Fish gliding in the sunlit depths!
                                    val fishSpeed = if (isPlaying) 0.36f else 0.18f
                                    val fishConfigs = listOf(
                                        Triple(0.84f, Color(0xFFFF8C42), Color(0xFFFFD166)), // Golden Koi
                                        Triple(0.90f, Color(0xFFFF5E78), Color(0xFFFFB5A7)), // Ruby Goldfish
                                        Triple(0.79f, Color(0xFF5EEAD4), Color(0xFFE0F2FE))  // Jade Minnow
                                    )
                                    fishConfigs.forEachIndexed { idx, (baseY, bodyCol, finCol) ->
                                        val t = animPhase * fishSpeed * (1f + idx * 0.18f) + idx * 2.1f
                                        val fx = w * (0.50f + (0.36f - idx * 0.03f) * sin(t))
                                        val fy = h * baseY + sin(t * 2.1f) * 8f
                                        val vx = cos(t)
                                        val vy = 0.25f * cos(t * 2.1f)
                                        val ang = (kotlin.math.atan2(vy, vx) * 180.0 / PI).toFloat()
                                        // Soft sunlit glow halo around illuminated fish
                                        drawCircle(
                                            color = finCol.copy(alpha = 0.22f),
                                            radius = 22f,
                                            center = Offset(fx, fy)
                                        )
                                        drawKpPondFish(
                                            center = Offset(fx, fy),
                                            scale = if (idx == 0) 1.15f else 0.92f,
                                            angleDeg = ang,
                                            tailWag = sin(animPhase * 6.5f + idx * 2f) * 4.5f,
                                            bodyColor = bodyCol,
                                            finColor = finCol
                                        )
                                    }

                                    // Rising underwater oxygen bubbles in the deep zone
                                    for (b in 0 until 6) {
                                        val bp = ((animPhase * 0.16f + b * 0.17f) % 1f)
                                        val bx = w * (0.14f + b * 0.14f) + sin(animPhase * 1.4f + b) * 5f
                                        val by = h * (0.96f - bp * 0.30f)
                                        drawCircle(
                                            color = Color(0x99CCFBF1).copy(alpha = (1f - bp) * 0.75f),
                                            radius = 2.2f + (b % 3) * 0.9f,
                                            center = Offset(bx, by),
                                            style = Stroke(width = 1.2f)
                                        )
                                    }

                                    // 2.3 Beat-Matched Fluidic Waterline + Underwater Refraction + High-Impact Spectrographic Ripple Wave!
                                    val waterlineY = h * 0.675f
                                    val hopPulse = if (isPlaying) abs(sin(animPhase * 1.35f)) else 0f
                                    val hopDip = (1f - hopPulse) * (if (isPlaying) 1f else 0.15f)
                                    val beatKick = if (isPlaying) (bassEnergy * 1.45f).coerceIn(0f, 1f) else 0f

                                    // Fluidic underwater undulating caustic waves synced to bass beat
                                    for (row in 0 until 5) {
                                        val ry = waterlineY + (h * 0.055f) * (row + 1)
                                        val uPath = Path()
                                        val segs = 32
                                        for (i in 0..segs) {
                                            val t = i.toFloat() / segs
                                            val x = w * t
                                            val bIdx = ((t * 15f).toInt()).coerceIn(0, 15)
                                            val bEnergy = if (isPlaying) liveBands.getOrElse(bIdx) { 0.08f }.coerceIn(0f, 1f) else 0.03f
                                            val wave = sin(t * PI.toFloat() * (4f + row * 0.7f) + animPhase * (1.35f + row * 0.25f) + row) * (4.2f + beatKick * 7.2f + bEnergy * 4.5f) +
                                                cos(t * PI.toFloat() * 7f - animPhase * 1.05f) * (2.0f + beatKick * 2.2f)
                                            if (i == 0) uPath.moveTo(x, ry + wave) else uPath.lineTo(x, ry + wave)
                                        }
                                        drawPath(
                                            path = uPath,
                                            color = Color(0xFF99F6E4).copy(alpha = (0.18f - row * 0.022f).coerceAtLeast(0.05f) + beatKick * 0.12f),
                                            style = Stroke(width = (2.8f - row * 0.28f) + beatKick * 1.0f, cap = StrokeCap.Round)
                                        )
                                    }

                                    // 6 Beat-Driven Concentric Water Ripples radiating outward from center lily pad!
                                    val padOrigin = Offset(w * 0.46f, h * 0.60f)
                                    val rippleStrength = if (isPlaying) (0.55f + beatKick * 0.45f) else 0.22f
                                    for (rIdx in 0 until 6) {
                                        val rt = ((animPhase * (if (isPlaying) (0.58f + beatKick * 0.18f) else 0.18f) + rIdx / 6f) % 1f)
                                        val rx = w * (0.10f + rt * (0.42f + beatKick * 0.08f))
                                        val ry = rx * 0.26f
                                        val rAlpha = ((1f - rt) * rippleStrength * (0.72f + hopDip * 0.28f + beatKick * 0.20f)).coerceIn(0f, 0.92f)
                                        drawOval(
                                            color = (if (rIdx % 2 == 0) Color(0xFFE0F7FA) else Color(0xFFFEF08A)).copy(alpha = rAlpha),
                                            topLeft = Offset(padOrigin.x - rx, padOrigin.y - ry),
                                            size = Size(rx * 2f, ry * 2f),
                                            style = Stroke(width = (2.6f + beatKick * 1.8f) * (1f - rt * 0.55f))
                                        )
                                    }

                                    // High-Impact Beat-Matched Horizontal Spectrographic Wave + Mirrored Underwater Reflection!
                                    val specSegs = 60
                                    val specPath = Path()
                                    val specGlowPath = Path()
                                    val specMirrorPath = Path()
                                    val specFillPath = Path()
                                    for (i in 0..specSegs) {
                                        val t = i.toFloat() / specSegs
                                        val x = w * t
                                        val distFromFrog = abs(t - 0.46f)
                                        val fIdx = t * 15f
                                        val idx0 = fIdx.toInt().coerceIn(0, 15)
                                        val idx1 = (idx0 + 1).coerceIn(0, 15)
                                        val frac = fIdx - idx0
                                        val bandVal = if (isPlaying) {
                                            val v0 = liveBands.getOrElse(idx0) { 0.08f }.coerceIn(0f, 1f)
                                            val v1 = liveBands.getOrElse(idx1) { 0.08f }.coerceIn(0f, 1f)
                                            (v0 + (v1 - v0) * frac)
                                        } else 0.04f
                                        val travelWave = sin(distFromFrog * 22f - animPhase * 4.6f) * (1f - distFromFrog * 0.52f).coerceAtLeast(0.32f)
                                        val beatPulseWave = cos(distFromFrog * 12f - animPhase * 2.8f) * beatKick
                                        val fluidSwell = sin(t * PI.toFloat() * 5.5f + animPhase * 1.7f) * (3.0f + beatKick * 3.5f)
                                        val specCrest = -(bandVal * (14f + beatKick * 14f))
                                        val rippleDisp = (bandVal * (18f + beatKick * 18f) + hopDip * (5.5f + beatKick * 4f)) * travelWave + beatPulseWave * 6.5f
                                        val amp = (specCrest * 0.42f + rippleDisp + fluidSwell).coerceIn(-34f, 34f)
                                        val y = waterlineY + amp
                                        val my = waterlineY - amp * 0.48f + 5f
                                        if (i == 0) {
                                            specPath.moveTo(x, y)
                                            specGlowPath.moveTo(x, y)
                                            specMirrorPath.moveTo(x, my)
                                            specFillPath.moveTo(x, waterlineY + 26f)
                                            specFillPath.lineTo(x, y)
                                        } else {
                                            specPath.lineTo(x, y)
                                            specGlowPath.lineTo(x, y)
                                            specMirrorPath.lineTo(x, my)
                                            specFillPath.lineTo(x, y)
                                        }
                                        if (isPlaying && i % 4 == 0 && bandVal > 0.32f) {
                                            drawCircle(
                                                color = Color(0xFFFEF08A).copy(alpha = (bandVal * 0.78f).coerceIn(0f, 0.85f)),
                                                radius = 1.6f + bandVal * 2.2f,
                                                center = Offset(x, y - 2.5f)
                                            )
                                        }
                                    }
                                    specFillPath.lineTo(w, waterlineY + 26f)
                                    specFillPath.close()
                                    drawPath(
                                        path = specFillPath,
                                        brush = Brush.verticalGradient(
                                            listOf(Color(0x6E5EEAD4), Color(0x282DD4BF), Color.Transparent),
                                            startY = waterlineY - 22f,
                                            endY = waterlineY + 28f
                                        )
                                    )
                                    drawPath(
                                        path = specMirrorPath,
                                        color = Color(0xFF5EEAD4).copy(alpha = 0.28f + beatKick * 0.24f),
                                        style = Stroke(width = 2.0f + beatKick * 1.2f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                                    )
                                    drawPath(
                                        path = specGlowPath,
                                        brush = Brush.horizontalGradient(
                                            listOf(Color(0x882DD4BF), Color(0xCCFEF08A), Color(0x882DD4BF))
                                        ),
                                        style = Stroke(width = 6.5f + beatKick * 4.2f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                                    )
                                    drawPath(
                                        path = specPath,
                                        brush = Brush.horizontalGradient(
                                            listOf(Color(0xFF99F6E4), Color(0xFFFFFBEB), Color(0xFFFEF08A), Color(0xFFFFFBEB), Color(0xFF99F6E4))
                                        ),
                                        style = Stroke(width = 2.4f + beatKick * 1.0f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                                    )

                                    // 2.35 Floating Hand-Inked Music Notes rising gently from the pond frogs when playing!
                                    if (isPlaying) {
                                        val noteOrigins = listOf(0.21f, 0.44f, 0.50f, 0.74f, 0.36f, 0.62f)
                                        for (nIdx in noteOrigins.indices) {
                                            val np = ((animPhase * 0.26f + nIdx * 0.173f) % 1f)
                                            val nx = w * noteOrigins[nIdx] + sin(np * PI.toFloat() * 3.2f + nIdx * 1.4f) * (10f + beatKick * 6f)
                                            val ny = h * (0.44f - np * 0.36f)
                                            val nAlpha = when {
                                                np < 0.15f -> np / 0.15f
                                                np > 0.72f -> (1f - np) / 0.28f
                                                else -> 1f
                                            }.coerceIn(0f, 1f) * (0.72f + beatKick * 0.25f)
                                            val nScale = (0.75f + np * 0.35f) * (1f + beatKick * 0.18f)
                                            val nColor = if (nIdx % 2 == 0) Color(0xFFFEF08A) else Color(0xFFCCFBF1)
                                            drawKpMusicNote(
                                                center = Offset(nx, ny),
                                                scale = nScale,
                                                isDouble = nIdx % 2 == 1,
                                                color = nColor.copy(alpha = nAlpha),
                                                outline = Color(0xFF2B1B0E).copy(alpha = nAlpha * 0.75f)
                                            )
                                        }
                                    }

                                    // 2.4 Interactive Jumping Fish Leap Arc & Splash (when underwater zone is tapped!)
                                    if (fishJumpPhase < 1f) {
                                        val jt = fishJumpPhase
                                        val startX = w * fishJumpStartNx
                                        val endX = w * (if (fishJumpStartNx < 0.5f) fishJumpStartNx + 0.22f else fishJumpStartNx - 0.22f)
                                        val curX = startX + (endX - startX) * jt
                                        val curY = h * 0.80f - sin(jt * PI.toFloat()) * (h * 0.44f)
                                        val slopeX = endX - startX
                                        val slopeY = -cos(jt * PI.toFloat()) * (h * 0.44f) * PI.toFloat()
                                        val jumpAng = (kotlin.math.atan2(slopeY, slopeX) * 180.0 / PI).toFloat()
                                        drawKpPondFish(
                                            center = Offset(curX, curY),
                                            scale = 1.25f,
                                            angleDeg = jumpAng,
                                            tailWag = sin(jt * 28f) * 5f,
                                            bodyColor = Color(0xFFFF9F1C),
                                            finColor = Color(0xFFFFF3B0)
                                        )
                                        // Takeoff & landing splash droplets
                                        if (jt < 0.28f || jt > 0.72f) {
                                            val sX = if (jt < 0.5f) startX else endX
                                            val localS = if (jt < 0.5f) jt / 0.28f else (jt - 0.72f) / 0.28f
                                            val rr = 10f + localS * 32f
                                            drawOval(
                                                color = Color(0xFFE0F7FA).copy(alpha = (1f - localS) * 0.85f),
                                                topLeft = Offset(sX - rr, h * 0.78f - rr * 0.35f),
                                                size = Size(rr * 2f, rr * 0.70f),
                                                style = Stroke(width = 2.4f)
                                            )
                                            for (d in -3..3) {
                                                drawCircle(
                                                    color = Color(0xFFF0FDFA).copy(alpha = (1f - localS)),
                                                    radius = 3.0f,
                                                    center = Offset(sX + d * (6f + localS * 10f), h * 0.78f - sin(localS * PI.toFloat()) * 26f)
                                                )
                                            }
                                        }
                                    }

                                    // 2.5 Middle Frog Random Cute Tap Reaction FX (Sparkle Twirl / Musical Croak / Tongue Pop / Sunbeam Petals!)
                                    if (mainDivePhase < 1f) {
                                        val fxX = w * 0.46f
                                        val fxY = h * 0.48f
                                        val rt = mainDivePhase
                                        val fade = (1f - rt).coerceIn(0f, 1f)
                                        when (mainTapReactionIdx) {
                                            0 -> { // Spin-Dance Burst with Golden Sparkles & Music Notes
                                                for (sp in 0 until 8) {
                                                    val ang = sp * (PI.toFloat() / 4f) + rt * 2.2f
                                                    val dist = (14f + rt * 66f)
                                                    val sx = fxX + cos(ang) * dist
                                                    val sy = fxY + sin(ang) * dist * 0.85f - rt * 18f
                                                    val spSize = (5.8f - rt * 2.6f).coerceAtLeast(1.8f)
                                                    drawKpSparkleStar(Offset(sx, sy), spSize, Color(0xFFFEF08A).copy(alpha = fade))
                                                    if (sp % 2 == 0) {
                                                        drawKpMusicNote(
                                                            center = Offset(fxX + cos(ang + 0.35f) * (dist * 0.82f), fxY + sin(ang + 0.35f) * (dist * 0.65f) - rt * 26f),
                                                            scale = 0.85f + rt * 0.25f,
                                                            isDouble = sp % 4 == 0,
                                                            color = Color(0xFFCCFBF1).copy(alpha = fade),
                                                            outline = Color(0xFF2B1B0E).copy(alpha = fade * 0.7f)
                                                        )
                                                    }
                                                }
                                            }
                                            1 -> { // Big Musical Croak with Expanding Sound-Wave Rings & Notes
                                                for (ring in 0 until 3) {
                                                    val rL = (rt - ring * 0.16f).coerceIn(0f, 1f)
                                                    if (rL > 0f) {
                                                        val rad = 16f + rL * (w * 0.30f)
                                                        drawCircle(
                                                            color = (if (ring % 2 == 0) Color(0xFFFEF08A) else Color(0xFF5EEAD4)).copy(alpha = (1f - rL) * 0.88f),
                                                            radius = rad,
                                                            center = Offset(fxX, fxY - 6f),
                                                            style = Stroke(width = 4.2f - ring * 0.9f)
                                                        )
                                                    }
                                                }
                                                for (n in 0 until 4) {
                                                    val na = -2.4f + n * 0.56f
                                                    val nr = 24f + rt * 64f
                                                    drawKpMusicNote(
                                                        center = Offset(fxX + cos(na) * nr, fxY - 12f + sin(na) * nr * 0.8f),
                                                        scale = 0.95f + sin(rt * PI.toFloat()) * 0.3f,
                                                        isDouble = n % 2 == 1,
                                                        color = Color(0xFFFEF08A).copy(alpha = fade),
                                                        outline = Color(0xFF2B1B0E).copy(alpha = fade * 0.75f)
                                                    )
                                                }
                                            }
                                            2 -> { // Tongue Fly Catch Celebration Pop
                                                if (rt in 0.25f..0.85f) {
                                                    val pt = ((rt - 0.25f) / 0.60f).coerceIn(0f, 1f)
                                                    val pAlpha = (1f - pt).coerceIn(0f, 1f)
                                                    drawCircle(
                                                        color = Color(0xFFFBCFE8).copy(alpha = pAlpha * 0.75f),
                                                        radius = 8f + pt * 28f,
                                                        center = Offset(w * tongueTargetNx, h * tongueTargetNy),
                                                        style = Stroke(width = 2.6f)
                                                    )
                                                    drawKpSparkleStar(Offset(w * tongueTargetNx, h * tongueTargetNy), 6.2f * pAlpha + 1.5f, Color(0xFFFEF08A).copy(alpha = pAlpha))
                                                }
                                            }
                                            else -> { // Sunbeam Spotlight & Fluttering Lotus Petal / Leaf Confetti Shower
                                                val beamAlpha = sin(rt * PI.toFloat()) * 0.36f
                                                val beamPath = Path().apply {
                                                    moveTo(fxX - 18f, 0f)
                                                    lineTo(fxX + 18f, 0f)
                                                    lineTo(fxX + 74f, h * 0.66f)
                                                    lineTo(fxX - 74f, h * 0.66f)
                                                    close()
                                                }
                                                drawPath(
                                                    path = beamPath,
                                                    brush = Brush.verticalGradient(
                                                        listOf(Color(0xFFFEF08A).copy(alpha = beamAlpha), Color(0xFFFEF08A).copy(alpha = beamAlpha * 0.35f), Color.Transparent),
                                                        startY = 0f,
                                                        endY = h * 0.68f
                                                    )
                                                )
                                                for (p in 0 until 10) {
                                                    val px = fxX + sin(p * 1.9f + rt * 4.5f) * (24f + (p % 4) * 14f)
                                                    val py = h * (0.04f + rt * (0.48f + (p % 3) * 0.12f))
                                                    val pRot = (rt * 320f + p * 45f) * (if (p % 2 == 0) 1f else -1f)
                                                    val pCol = if (p % 3 == 0) Color(0xFF86EFAC) else if (p % 3 == 1) Color(0xFFF9A8D4) else Color(0xFFFEF08A)
                                                    withTransform({ rotate(degrees = pRot, pivot = Offset(px, py)) }) {
                                                        drawOval(pCol.copy(alpha = fade * 0.92f), Offset(px - 6.5f, py - 3.2f), Size(13f, 6.4f))
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    // 2.6 Right Frog's Bamboo Fishing Rod, Bobbing Line & Catch Animation (strictly tied to right frog presence!)
                                    val isFluteJamming = isPlaying && fishCatchPhase >= 1f && rightTapAnim < 0.15f && pondAssets.bandLotusFluteFrames.isNotEmpty()
                                    val fisherVis = if (isFluteJamming) 0f else (miniFrogEmerge + rightTapAnim + (if (fishCatchPhase < 1f) 1f else 0f)).coerceIn(0f, 1f)
                                    if (fisherVis > 0.12f) {
                                        val submergeOffset = (1f - fisherVis) * 26f
                                        val rodBase = Offset(w * 0.74f, h * 0.38f + submergeOffset)
                                        val yankDeg = if (fishCatchPhase < 1f) sin(fishCatchPhase * PI.toFloat()) * 42f else 0f
                                        val rodTip = Offset(
                                            x = rodBase.x - w * 0.13f + yankDeg * 0.9f,
                                            y = rodBase.y - h * 0.11f - yankDeg * 1.1f
                                        )
                                        drawLine(Color(0xFF7A4B24).copy(alpha = fisherVis), rodBase, rodTip, strokeWidth = 3.2f, cap = StrokeCap.Round)
                                        drawLine(Color(0xFFD6AC72).copy(alpha = fisherVis), rodBase, rodTip, strokeWidth = 1.2f, cap = StrokeCap.Round)
                                        val bobberY = h * 0.60f + sin(animPhase * 2.4f) * 3.5f - (if (fishCatchPhase < 1f) sin(fishCatchPhase * PI.toFloat()) * (h * 0.28f) else 0f)
                                        val bobberX = rodTip.x - w * 0.03f
                                        drawLine(Color(0xBBF8FAFC).copy(alpha = fisherVis), rodTip, Offset(bobberX, bobberY), strokeWidth = 1.3f)
                                        drawCircle(Color(0xFFEF4444).copy(alpha = fisherVis), 4.5f, Offset(bobberX, bobberY - 2f))
                                        drawCircle(Color(0xFFFFFFFF).copy(alpha = fisherVis), 4.5f, Offset(bobberX, bobberY + 2f))
                                        drawCircle(Color(0xFF451A03).copy(alpha = fisherVis), 4.8f, Offset(bobberX, bobberY), style = Stroke(1.1f))
                                        if (fishCatchPhase < 1f) {
                                            val catchY = bobberY + 12f
                                            drawKpPondFish(
                                                center = Offset(bobberX, catchY),
                                                scale = 1.05f,
                                                angleDeg = -85f + sin(fishCatchPhase * 26f) * 20f,
                                                tailWag = sin(fishCatchPhase * 34f) * 5f,
                                                bodyColor = Color(0xFF38BDF8),
                                                finColor = Color(0xFFFDE047)
                                            )
                                            val spR = 10f + fishCatchPhase * 28f
                                            drawOval(
                                                color = Color(0xFFE0F7FA).copy(alpha = (1f - fishCatchPhase) * 0.85f),
                                                topLeft = Offset(bobberX - spR, h * 0.61f - spR * 0.35f),
                                                size = Size(spR * 2f, spR * 0.70f),
                                                style = Stroke(2.2f)
                                            )
                                        }
                                    }

                                    // 2.7 Animated & Interactive Pond Lotus Flowers (3 blooms!)
                                    val flowers = listOf(
                                        Triple(Offset(w * 0.14f, h * 0.61f), 19f, Color(0xFFFF8FAB)),
                                        Triple(Offset(w * 0.86f, h * 0.52f), 17f, Color(0xFFFFB3C6)),
                                        Triple(Offset(w * 0.67f, h * 0.69f), 22f, Color(0xFFFF758F))
                                    )
                                    flowers.forEachIndexed { fIdx, (pos, baseR, col) ->
                                        val swayX = sin(animPhase * 0.9f + fIdx * 1.7f) * 3.5f
                                        val swayY = cos(animPhase * 0.85f + fIdx) * 2.5f
                                        val burst = if (flowerBurstIdx == fIdx && flowerBurstPhase < 1f) sin(flowerBurstPhase * PI.toFloat()) else 0f
                                        val curPos = Offset(pos.x + swayX, pos.y + swayY)
                                        drawKpPondFlower(
                                            center = curPos,
                                            radius = baseR * (1f + sin(animPhase * 1.1f + fIdx) * 0.06f + burst * 0.42f),
                                            petalColor = col,
                                            rotationDeg = sin(animPhase * 0.6f + fIdx) * 8f + burst * 75f
                                        )
                                        if (flowerBurstIdx == fIdx && flowerBurstPhase < 1f) {
                                            val pA = (1f - flowerBurstPhase).coerceIn(0f, 1f)
                                            for (k in 0 until 8) {
                                                val ang = (k * PI / 4.0).toFloat() + flowerBurstPhase * 1.2f
                                                val dist = 14f + flowerBurstPhase * 46f
                                                drawCircle(
                                                    color = (if (k % 2 == 0) Color(0xFFFFE066) else Color(0xFFFFB3C6)).copy(alpha = pA),
                                                    radius = 3.8f * pA + 1.2f,
                                                    center = Offset(curPos.x + cos(ang) * dist, curPos.y + sin(ang) * dist - flowerBurstPhase * 16f)
                                                )
                                            }
                                        }
                                    }

                                    // 2.8 Buzzing Golden-Winged Fly Particles + Frog Tongue Catch!
                                    for (fl in 0 until 4) {
                                        val fx = w * (0.24f + fl * 0.17f) + sin(animPhase * (1.8f + fl * 0.35f) + fl * 1.9f) * 26f
                                        val fy = h * (0.22f + (fl % 2) * 0.14f) + cos(animPhase * (2.3f + fl * 0.25f) + fl) * 14f
                                        val wingFlap = sin(animPhase * 22f + fl * 3f) * 3.5f
                                        // Translucent fluttering fly wings
                                        drawOval(Color(0xBBFFFBEB), Offset(fx - 6f, fy - 5f + wingFlap * 0.4f), Size(5f, 3.2f))
                                        drawOval(Color(0xBBFFFBEB), Offset(fx + 1f, fy - 5f - wingFlap * 0.4f), Size(5f, 3.2f))
                                        drawCircle(Color(0xFF1E293B), 2.5f, Offset(fx, fy))
                                        drawCircle(Color(0xFFFDE047), 1.3f, Offset(fx + 1.5f, fy + 0.5f))
                                    }
                                    if (tongueFrogIdx >= 0 && tonguePhase < 1f) {
                                        val mouthPos = when (tongueFrogIdx) {
                                            0 -> Offset(w * 0.21f, h * 0.47f)
                                            2 -> Offset(w * 0.76f, h * 0.40f)
                                            else -> Offset(w * 0.46f, h * 0.57f)
                                        }
                                        val targetPos = Offset(w * tongueTargetNx, h * tongueTargetNy)
                                        val ext = sin(tonguePhase * PI.toFloat()).coerceIn(0f, 1f)
                                        val tip = Offset(
                                            mouthPos.x + (targetPos.x - mouthPos.x) * ext,
                                            mouthPos.y + (targetPos.y - mouthPos.y) * ext
                                        )
                                        drawLine(Color(0xFFFF5C8A), mouthPos, tip, strokeWidth = 4.2f, cap = StrokeCap.Round)
                                        drawCircle(Color(0xFFFF85A1), 4.8f, tip)
                                        if (tonguePhase in 0.40f..0.68f) {
                                            drawKpSparkleStar(targetPos, 7.5f, Color(0xFFFDE047))
                                        }
                                    }

                                    // 2.9 Side-Jumping Frog Splash Water Fan (when left or right edge is tapped!)
                                    if (swingSide != 0 && swingPhase >= 0.66f && swingPhase < 1f) {
                                        val spT = ((swingPhase - 0.66f) / 0.34f).coerceIn(0f, 1f)
                                        val splashX = if (swingSide < 0) w * 0.34f else w * 0.66f
                                        val splashY = h * 0.64f
                                        val spAlpha = (1f - spT).coerceIn(0f, 1f)
                                        for (ring in 0 until 3) {
                                            val rLocal = (spT - ring * 0.13f).coerceIn(0f, 1f)
                                            if (rLocal > 0f) {
                                                val rr = 12f + rLocal * (w * 0.25f)
                                                drawOval(
                                                    color = Color(0xFFE0F7FA).copy(alpha = (1f - rLocal) * 0.92f),
                                                    topLeft = Offset(splashX - rr, splashY - rr * 0.38f),
                                                    size = Size(rr * 2f, rr * 0.76f),
                                                    style = Stroke(width = 3.0f - ring * 0.6f)
                                                )
                                            }
                                        }
                                        for (d in -4..4) {
                                            val dx = d * (7f + spT * 15f)
                                            val dy = -(1f - abs(d) * 0.15f) * (38f * sin(spT * PI.toFloat()))
                                            drawCircle(
                                                color = Color(0xFFF0FDFA).copy(alpha = spAlpha),
                                                radius = 3.6f * (1f - spT * 0.35f),
                                                center = Offset(splashX + dx, splashY + dy)
                                            )
                                        }
                                    }

                                    // 2.10 Fingertip Water Tap Ripples, Sparkles & Warm Fireflies
                                    tapRipplePos?.let { tap ->
                                        for (ring in 0 until 3) {
                                            val localP = (tapRipplePhase - ring * 0.14f).coerceIn(0f, 1f)
                                            if (localP > 0f && localP < 1f) {
                                                val r = 8f + localP * (w * 0.26f)
                                                val alpha = (1f - localP) * (0.85f - ring * 0.18f)
                                                drawOval(
                                                    color = Color(0xFFFFFBE6).copy(alpha = alpha.coerceIn(0f, 1f)),
                                                    topLeft = Offset(tap.x - r, tap.y - r * 0.46f),
                                                    size = Size(r * 2f, r * 0.92f),
                                                    style = Stroke(width = 2.2f - ring * 0.4f)
                                                )
                                            }
                                        }
                                    }
                                    sparkleBurstPos?.let { sp ->
                                        if (sparkleBurstPhase < 1f) {
                                            val a = (1f - sparkleBurstPhase).coerceIn(0f, 1f)
                                            for (k in 0 until 6) {
                                                val ang = (k * PI / 3.0).toFloat() + sparkleBurstPhase * 0.6f
                                                val dist = 12f + sparkleBurstPhase * 42f
                                                drawKpSparkleStar(
                                                    Offset(sp.x + cos(ang) * dist, sp.y + sin(ang) * dist - sparkleBurstPhase * 14f),
                                                    4.8f * a + 1.5f,
                                                    if (k % 2 == 0) Color(0xFFFDE047).copy(alpha = a) else Color(0xFFFFB3C6).copy(alpha = a)
                                                )
                                            }
                                        }
                                    }
                                    val fireflyAlpha = if (isPlaying) 0.92f else 0.48f
                                    for (fIdx in 0 until 6) {
                                        val fx = w * (0.12f + fIdx * 0.15f) + sin(animPhase * 0.58f + fIdx * 1.1f) * 14f
                                        val fy = h * (0.14f + (fIdx % 3) * 0.12f) + cos(animPhase * 0.48f + fIdx) * 10f
                                        val pulse = 3.2f + bassEnergy * 2.6f + abs(sin(animPhase * 0.9f + fIdx)) * 1.2f
                                        drawCircle(Color(0xFFFDE047).copy(alpha = fireflyAlpha * 0.25f), pulse * 2.4f, Offset(fx, fy))
                                        drawKpSparkleStar(Offset(fx, fy), pulse, Color(0xFFFFF59D).copy(alpha = fireflyAlpha))
                                    }
                                }

                                // Layer 3: THREE ANIMATED BOBBING LILY PADS (positioned above the deep underwater zone!)
                                val padBobRate = if (isPlaying) 1.0f else 0.45f
                                val leftPadBob = sin(animPhase * 0.95f * padBobRate) * 3.5f + leftTapAnim * 5f
                                val rightPadBob = cos(animPhase * 0.90f * padBobRate + 1.2f) * 3.2f + rightTapAnim * 5f
                                val mainLandingDip = if (isPlaying) (1f - abs(sin(animPhase * 1.35f))) * (3.5f + bassEnergy * 4.5f) else 0f
                                val centerPadBob = sin(animPhase * 0.80f * padBobRate + 0.5f) * 3.0f + mainLandingDip + mainTapAnim * 6f

                                val leftWave = if (isPlaying) abs(sin(animPhase * 1.45f)) else 0f
                                val rightWave = if (isPlaying) abs(sin(animPhase * 1.45f + 1.57f)) else 0f
                                val leftHop = (leftWave * 13f) + (leftTapAnim * 24f)
                                val rightHop = (rightWave * 13f) + (rightTapAnim * 24f)
                                val beatWave = if (isPlaying) abs(sin(animPhase * 1.15f)) else 0f
                                val beatBounce = -beatWave * (7f + bassEnergy * 12f)
                                val tapJump = -mainTapAnim * 14f

                                pondAssets.lilyPadFloat?.let { padImg ->
                                    val leftPadW = (innerW * 0.24f).coerceIn(58.dp, 88.dp)
                                    val rightPadW = (innerW * 0.22f).coerceIn(52.dp, 80.dp)
                                    val centerPadW = (innerW * 0.34f).coerceIn(84.dp, 128.dp)

                                    Image(
                                        bitmap = padImg,
                                        contentDescription = null,
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .size(width = leftPadW, height = leftPadW * 0.56f)
                                            .offset(x = (innerW * 0.21f) - (leftPadW * 0.5f), y = (innerH * 0.51f) - (leftPadW * 0.28f))
                                            .graphicsLayer {
                                                translationY = leftPadBob
                                                rotationZ = sin(animPhase * 0.7f * padBobRate) * 3.2f
                                            }
                                    )
                                    Image(
                                        bitmap = padImg,
                                        contentDescription = null,
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .size(width = rightPadW, height = rightPadW * 0.56f)
                                            .offset(x = (innerW * 0.76f) - (rightPadW * 0.5f), y = (innerH * 0.44f) - (rightPadW * 0.28f))
                                            .graphicsLayer {
                                                translationY = rightPadBob
                                                scaleX = -1f
                                                rotationZ = -cos(animPhase * 0.68f * padBobRate) * 3.0f
                                            }
                                    )
                                    Image(
                                        bitmap = padImg,
                                        contentDescription = null,
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .size(width = centerPadW, height = centerPadW * 0.56f)
                                            .offset(x = (innerW * 0.46f) - (centerPadW * 0.5f), y = (innerH * 0.60f) - (centerPadW * 0.28f))
                                            .graphicsLayer {
                                                translationY = centerPadBob
                                                rotationZ = sin(animPhase * 0.60f * padBobRate + 0.8f) * 2.4f
                                            }
                                    )
                                }

                                // Soft contact shadows under all 3 frogs
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val w = size.width
                                    val h = size.height
                                    val shadowCol = Color(0xFF0E3524)
                                    val leftVis = (miniFrogEmerge + leftTapAnim).coerceIn(0f, 1f)
                                    if (leftVis > 0.1f) {
                                        val s = (1f - (leftHop / 48f)).coerceIn(0.45f, 1f)
                                        val rw = w * 0.082f * s
                                        val rh = rw * 0.34f
                                        drawOval(shadowCol.copy(alpha = 0.34f * leftVis * s), Offset(w * 0.21f - rw, h * 0.50f + leftPadBob - rh), Size(rw * 2f, rh * 2f))
                                    }
                                    val rightVis = (miniFrogEmerge + rightTapAnim).coerceIn(0f, 1f)
                                    if (rightVis > 0.1f) {
                                        val s = (1f - (rightHop / 48f)).coerceIn(0.45f, 1f)
                                        val rw = w * 0.075f * s
                                        val rh = rw * 0.34f
                                        drawOval(shadowCol.copy(alpha = 0.32f * rightVis * s), Offset(w * 0.76f - rw, h * 0.43f + rightPadBob - rh), Size(rw * 2f, rh * 2f))
                                    }
                                    if (mainDivePhase >= 1f || mainDivePhase < 0.30f || mainDivePhase > 0.78f) {
                                        val ms = (1f - (abs(beatBounce) / 56f)).coerceIn(0.50f, 1f)
                                        val mrw = w * 0.105f * ms
                                        val mrh = mrw * 0.30f
                                        drawOval(shadowCol.copy(alpha = 0.36f * ms), Offset(w * 0.46f - mrw, h * 0.60f + centerPadBob - mrh), Size(mrw * 2f, mrh * 2f))
                                    }
                                }

                                // Layer 4: POND BAND SIDE FROGS (Left = Banjo Daisy Frog, Right = Bamboo Flute Lotus Frog!)
                                val leftBandPlaying = isPlaying && leftTapAnim < 0.15f && pondAssets.bandDaisyBanjoFrames.isNotEmpty()
                                val rightBandPlaying = isPlaying && fishCatchPhase >= 1f && rightTapAnim < 0.15f && pondAssets.bandLotusFluteFrames.isNotEmpty()
                                val bandBeatIdx = (((animPhase * 1.15f) / (PI.toFloat() * 0.5f)).toInt().and(3))

                                val leftFrameIdx = if (leftBandPlaying) {
                                    bandBeatIdx
                                } else {
                                    kpJumpSequenceFrame(phaseRad = animPhase * 1.45f, isActive = isPlaying, tapBoost = leftTapAnim)
                                }
                                val rightFrameIdx = when {
                                    fishCatchPhase < 1f -> when {
                                        fishCatchPhase < 0.30f -> 1
                                        fishCatchPhase < 0.72f -> 2
                                        else -> 3
                                    }
                                    rightBandPlaying -> (bandBeatIdx + 1).and(3)
                                    else -> kpJumpSequenceFrame(phaseRad = animPhase * 1.45f + 1.57f, isActive = isPlaying, tapBoost = rightTapAnim)
                                }
                                val leftChorusImg = if (leftBandPlaying) {
                                    pondAssets.frameAt(pondAssets.bandDaisyBanjoFrames, leftFrameIdx, pondAssets.miniFrogDaisy)
                                } else {
                                    pondAssets.frameAt(pondAssets.miniFrogDaisyFrames, leftFrameIdx, pondAssets.miniFrogDaisy ?: pondAssets.miniFrog)
                                }
                                val rightChorusImg = if (rightBandPlaying) {
                                    pondAssets.frameAt(pondAssets.bandLotusFluteFrames, rightFrameIdx, pondAssets.miniFrog)
                                } else {
                                    pondAssets.frameAt(pondAssets.miniFrogFrames, rightFrameIdx, pondAssets.miniFrog)
                                }
                                val leftSize = (innerH * 0.30f).coerceIn(50.dp, 74.dp)
                                val rightSize = (innerH * 0.28f).coerceIn(46.dp, 68.dp)
                                val leftStretch = if (leftBandPlaying) (bassEnergy * 0.04f) else ((leftWave * 0.055f) + (leftTapAnim * 0.08f))
                                val rightStretch = if (rightBandPlaying) (bassEnergy * 0.04f) else ((rightWave * 0.055f) + (rightTapAnim * 0.08f))
                                val chorusIdleBreath = sin(animPhase * 0.65f) * 0.020f

                                leftChorusImg?.let { img ->
                                    val banjoGrooveY = if (leftBandPlaying) abs(sin(animPhase * 2.30f)) * (4.5f + bassEnergy * 4.5f) else leftHop
                                    Image(
                                        bitmap = img,
                                        contentDescription = "Daisy Pond Banjo Frog",
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .size(leftSize)
                                            .offset(x = (innerW * 0.21f) - (leftSize * 0.5f), y = (innerH * 0.51f) - (leftSize * 0.86f))
                                            .graphicsLayer {
                                                val vis = (miniFrogEmerge + leftTapAnim).coerceIn(0f, 1f)
                                                alpha = if (vis <= 0.03f) 0f else vis
                                                translationY = leftPadBob + (1f - vis) * 28f - banjoGrooveY
                                                val base = 0.72f + vis * 0.28f
                                                scaleX = base * (1f - leftStretch * 0.40f + chorusIdleBreath)
                                                scaleY = base * (1f + leftStretch - chorusIdleBreath * 0.4f)
                                                rotationZ = if (leftBandPlaying) sin(animPhase * 1.15f) * 5.2f else if (isPlaying || leftTapAnim > 0.05f) sin(animPhase * 1.30f) * 6.5f - leftTapAnim * 8f else sin(animPhase * 0.45f) * 1.8f
                                            }
                                    )
                                }

                                rightChorusImg?.let { img ->
                                    val fishYankTilt = if (fishCatchPhase < 1f) sin(fishCatchPhase * PI.toFloat()) * 14f else 0f
                                    val fluteGrooveY = if (rightBandPlaying) abs(sin(animPhase * 2.30f + 0.9f)) * (4.0f + bassEnergy * 4.0f) else rightHop
                                    Image(
                                        bitmap = img,
                                        contentDescription = "Lotus Pond Flute Frog",
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .size(rightSize)
                                            .offset(x = (innerW * 0.76f) - (rightSize * 0.5f), y = (innerH * 0.44f) - (rightSize * 0.86f))
                                            .graphicsLayer {
                                                val vis = (miniFrogEmerge + rightTapAnim).coerceIn(0f, 1f)
                                                alpha = if (vis <= 0.03f) 0f else vis
                                                translationY = rightPadBob + (1f - vis) * 26f - fluteGrooveY
                                                val base = 0.72f + vis * 0.28f
                                                val flipX = if (rightBandPlaying) 1f else -1f
                                                scaleX = flipX * (base * (1f - rightStretch * 0.40f + chorusIdleBreath))
                                                scaleY = base * (1f + rightStretch - chorusIdleBreath * 0.4f)
                                                rotationZ = fishYankTilt + (if (rightBandPlaying) sin(animPhase * 1.15f + 0.8f) * 5.5f else if (isPlaying || rightTapAnim > 0.05f) -sin(animPhase * 1.30f + 1.2f) * 6f else -sin(animPhase * 0.45f + 1.0f) * 1.8f)
                                            }
                                    )
                                }

                                // Layer 5: MAIN POND FROG MASCOT — 4-Frame Beat-Choreographed Dancer (keeps Jump/Dive on taps!)
                                val mainJumpFrames = pondAssets.frogFramesForOutfit(activeOutfitIdx)
                                val mainDanceFrames = pondAssets.frogDanceFramesForOutfit(activeOutfitIdx)
                                val mainIsDancing = isPlaying && mainDivePhase >= 1f && mainTapAnim < 0.15f && mainDanceFrames.isNotEmpty()
                                val mainFrogImg = if (mainDivePhase < 1f) {
                                    when (mainTapReactionIdx) {
                                        0 -> pondAssets.frameAt(mainDanceFrames, (mainDivePhase * 8f).toInt().and(3), pondAssets.frogForOutfit(activeOutfitIdx))
                                        1 -> pondAssets.frameAt(mainJumpFrames, if (mainDivePhase in 0.16f..0.72f) 3 else 0, pondAssets.frogForOutfit(activeOutfitIdx))
                                        2 -> pondAssets.frameAt(mainJumpFrames, if (mainDivePhase in 0.15f..0.60f) 2 else 0, pondAssets.frogForOutfit(activeOutfitIdx))
                                        else -> pondAssets.frameAt(mainDanceFrames, if (mainDivePhase in 0.20f..0.80f) 3 else 1, pondAssets.frogForOutfit(activeOutfitIdx))
                                    }
                                } else if (mainIsDancing) {
                                    // 4-step choreography: 0=Left-Step -> 1=Center Dip -> 2=Right-Step -> 3=Arms-Up Flourish
                                    val danceIdx = (((animPhase * 1.15f) / (PI.toFloat() * 0.5f)).toInt().and(3))
                                    pondAssets.frameAt(mainDanceFrames, danceIdx, pondAssets.frogForOutfit(activeOutfitIdx))
                                } else {
                                    val jumpIdx = kpJumpSequenceFrame(phaseRad = animPhase * 1.35f, isActive = isPlaying, tapBoost = mainTapAnim)
                                    pondAssets.frameAt(mainJumpFrames, jumpIdx, pondAssets.frogForOutfit(activeOutfitIdx))
                                }
                                if (mainFrogImg != null) {
                                    val mainSize = (innerH * 0.39f).coerceIn(64.dp, 102.dp)
                                    val idleBreath = sin(animPhase * 0.62f) * 0.022f
                                    val danceBounce = if (mainIsDancing) abs(sin(animPhase * 2.30f)) else if (isPlaying) abs(sin(animPhase * 1.35f)) else 0f
                                    val stretch = danceBounce * (if (mainIsDancing) (0.035f + bassEnergy * 0.050f) else (0.045f + bassEnergy * 0.055f))
                                    val swayDeg = if (mainIsDancing) sin(animPhase * 1.15f) * 6.8f else if (isPlaying) sin(animPhase * 1.35f) * 6.5f else sin(animPhase * 0.40f) * 1.6f
                                    val danceShiftX = if (mainIsDancing) sin(animPhase * 1.15f) * 11.5f else if (isPlaying) sin(animPhase * 0.68f) * 8.0f else 0f
                                    val liftPx = if (mainIsDancing) (danceBounce * (7.5f + bassEnergy * 11f)) else (danceBounce * (16f + bassEnergy * 18f))

                                    val (reactTy, reactRot, reactScaleX, reactScaleY) = if (mainDivePhase >= 1f) {
                                        Quad4(0f, 0f, 1f, 1f)
                                    } else {
                                        val t = mainDivePhase
                                        val wave = sin(t * PI.toFloat())
                                        when (mainTapReactionIdx) {
                                            0 -> Quad4(-wave * 34f, sin(t * PI.toFloat() * 4f) * 14f, 1f + wave * 0.08f, 1f + wave * 0.08f) // Spin-Dance Twirl (no flip!)
                                            1 -> Quad4(-sin(t * PI.toFloat() * 2f).coerceAtLeast(0f) * 10f, sin(t * PI.toFloat() * 6f) * 3f, 1f + wave * 0.24f, 1f - wave * 0.05f + sin(t * PI.toFloat() * 2f) * 0.12f) // Musical Croak Cheek-Puff
                                            2 -> Quad4(-wave * 24f, sin(t * PI.toFloat()) * -8f, 1f - wave * 0.05f, 1f + wave * 0.10f) // Tongue Fly Catch Hop
                                            else -> Quad4(-wave * 22f, sin(t * PI.toFloat() * 3f) * 10f, 1f + wave * 0.09f, 1f + wave * 0.09f) // Sunbeam Celebration
                                        }
                                    }

                                    Image(
                                        bitmap = mainFrogImg,
                                        contentDescription = POND_OUTFIT_NAMES.getOrElse(activeOutfitIdx) { "Pond Frog" },
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .size(mainSize)
                                            .offset(x = (innerW * 0.46f) - (mainSize * 0.5f), y = (innerH * 0.62f) - (mainSize * 0.90f))
                                            .graphicsLayer {
                                                alpha = 1f
                                                scaleX = ((1f - stretch * 0.38f) + idleBreath) * reactScaleX
                                                scaleY = ((1f + stretch) - idleBreath * 0.32f) * reactScaleY
                                                translationX = danceShiftX
                                                translationY = centerPadBob - liftPx + tapJump + reactTy
                                                rotationZ = swayDeg + reactRot
                                            }
                                    )
                                }

                                // Layer 6: SIDE-JUMPING FROG with dedicated 4-frame leap -> fly -> tuck -> splash-dive sequence!
                                if (swingSide != 0 && swingPhase < 0.72f) {
                                    val jumpT = (swingPhase / 0.72f).coerceIn(0f, 1f)
                                    val jumperFrameIdx = when {
                                        jumpT < 0.22f -> 0 // Takeoff spring from side reeds
                                        jumpT < 0.50f -> 1 // Stretched mid-air horizontal leap
                                        jumpT < 0.74f -> 2 // Joyful mid-air cannonball somersault
                                        else -> 3          // Head-first splash entry dive
                                    }
                                    val jumperImg = pondAssets.frameAt(
                                        pondAssets.frogSwingingFrames,
                                        jumperFrameIdx,
                                        pondAssets.frogSwinging ?: pondAssets.miniFrogDaisy
                                    )
                                    if (jumperImg != null) {
                                        val jumperSize = (innerH * 0.26f).coerceIn(44.dp, 64.dp)
                                        val startNx = if (swingSide < 0) -0.04f else 1.04f
                                        val endNx = if (swingSide < 0) 0.34f else 0.66f
                                        val normX = startNx + (endNx - startNx) * jumpT
                                        // High joyful parabolic leap from the side reeds straight into the water!
                                        val arcLift = sin(jumpT * PI.toFloat()) * 0.34f
                                        val normY = 0.42f + jumpT * 0.22f - arcLift
                                        val dirSign = if (swingSide < 0) 1f else -1f
                                        val rotDeg = when (jumperFrameIdx) {
                                            0 -> dirSign * -6f
                                            1 -> dirSign * ((jumpT - 0.36f) * 28f)
                                            2 -> dirSign * (((jumpT - 0.50f) / 0.24f) * 360f)
                                            else -> dirSign * 8f
                                        }
                                        val fadeAlpha = when {
                                            jumpT < 0.10f -> (jumpT / 0.10f).coerceIn(0f, 1f)
                                            jumpT > 0.84f -> ((1f - jumpT) / 0.16f).coerceIn(0f, 1f)
                                            else -> 1f
                                        }
                                        Image(
                                            bitmap = jumperImg,
                                            contentDescription = "Side Jumping Frog",
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier
                                                .size(jumperSize)
                                                .offset(x = (innerW * normX) - (jumperSize * 0.5f), y = (innerH * normY) - (jumperSize * 0.5f))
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
                                            .padding(8.dp)
                                            .size(26.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xD93A2312))
                                            .border(
                                                1.3.dp,
                                                if (activeTrack.isFavorite) lotusRose else Color(0xFFE7D4A8),
                                                CircleShape
                                            )
                                            .clickable { onToggleFavorite(activeTrack) },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Canvas(modifier = Modifier.size(13.dp)) {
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

                            // Delicate Non-Obstructing Weeping Willow Edge Trim (top & outer sides only!)
                            pondAssets.pondWillowFrame?.let { willowImg ->
                                Image(
                                    bitmap = willowImg,
                                    contentDescription = null,
                                    contentScale = ContentScale.FillBounds,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .fillMaxHeight(0.90f)
                                        .align(Alignment.TopCenter)
                                        .graphicsLayer {
                                            translationX = sin(animPhase * 0.45f * breezeSpeed) * 1.8f
                                        }
                                )
                            }

                            // Sleek Moss-Covered Log with Minimal Mushrooms along the bottom rim!
                            pondAssets.pondMossLog?.let { logImg ->
                                Image(
                                    bitmap = logImg,
                                    contentDescription = "Mossy Pond Log",
                                    contentScale = ContentScale.FillWidth,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height((outerH * 0.16f).coerceIn(36.dp, 54.dp))
                                        .align(Alignment.BottomCenter)
                                        .offset(y = 3.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(1.dp))

                        // 2B. FRAMED CARVED-WOOD TRACK INFO DISPLAY + HOPPING FROG PATH SCRUB BAR
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            val subtitleText = activeLyric?.takeIf { it.isNotBlank() }
                                ?: activeTrack?.let {
                                    val artist = it.artist.ifBlank { "ULTRA-AMP" }
                                    val extra = if (it.bitrateKbps > 0) "${it.bitrateKbps}KBPS" else "HI-FI"
                                    "${if (isPlaying) "NOW PLAYING" else "PAUSED"} • $artist • $extra"
                                }
                                ?: "TAP FROGS, FLOWERS & FISH TO PLAY"
                            // Framed carved-wood & sage readout display with inner bevel shadow & beat-reactive leaf pips
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(Color(0xFFD7DEC6), Color(0xFFF3EFE0), Color(0xFFE7DEC4))
                                        )
                                    )
                                    .border(1.8.dp, woodDark, RoundedCornerShape(11.dp))
                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    // Left live beat-reactive leaf level pips
                                    Canvas(modifier = Modifier.size(width = 10.dp, height = 16.dp)) {
                                        for (b in 0 until 3) {
                                            val lv = if (isPlaying) (0.25f + 0.75f * abs(sin(animPhase * 2.2f + b * 1.1f))) else 0.25f
                                            val bh = size.height * lv
                                            drawLine(leafPrimary, Offset(b * 3.8f + 1.5f, size.height), Offset(b * 3.8f + 1.5f, size.height - bh), 2.4f, StrokeCap.Round)
                                        }
                                    }
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(
                                            text = (activeTrack?.title ?: "ULTRA-AMP").uppercase(),
                                            color = inkPrimary,
                                            fontFamily = PondGardenFont,
                                            fontWeight = FontWeight.Black,
                                            fontSize = 13.sp,
                                            maxLines = 1,
                                            modifier = Modifier.basicMarquee()
                                        )
                                        Text(
                                            text = subtitleText.uppercase(),
                                            color = if (isPlaying) leafPrimary else lotusRose,
                                            fontFamily = PondGardenFont,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 8.2.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    // Right live beat-reactive leaf level pips
                                    Canvas(modifier = Modifier.size(width = 10.dp, height = 16.dp)) {
                                        for (b in 0 until 3) {
                                            val lv = if (isPlaying) (0.25f + 0.75f * abs(cos(animPhase * 2.2f + b * 1.3f))) else 0.25f
                                            val bh = size.height * lv
                                            drawLine(leafPrimary, Offset(b * 3.8f + 1.5f, size.height), Offset(b * 3.8f + 1.5f, size.height - bh), 2.4f, StrokeCap.Round)
                                        }
                                    }
                                }
                            }

                            val latestDuration by rememberUpdatedState(safeDuration)
                            val latestOnSeek by rememberUpdatedState(onSeekMs)
                            val isStream = activeTrack?.isStream == true
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = if (isStream) "LIVE" else formatKpTime(positionMs),
                                    color = inkSecondary,
                                    fontFamily = PondGardenFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 8.5.sp
                                )
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(24.dp)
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
                                        val cy = size.height * 0.62f
                                        val padX = 11f
                                        val trackW = (size.width - padX * 2f).coerceAtLeast(1f)
                                        val thumbX = padX + trackW * progress.coerceIn(0f, 1f)

                                        // Mossy stepping-stone pond path
                                        drawLine(woodGroove, Offset(padX, cy), Offset(size.width - padX, cy), 5.5f, StrokeCap.Round)
                                        val stoneCount = 12
                                        for (st in 0..stoneCount) {
                                            val sx = padX + trackW * (st.toFloat() / stoneCount)
                                            val passed = sx <= thumbX
                                            drawOval(
                                                color = if (passed) leafBright else Color(0xFFD8C7A4),
                                                topLeft = Offset(sx - 4.2f, cy - 2.6f),
                                                size = Size(8.4f, 5.2f)
                                            )
                                        }
                                        drawLine(
                                            brush = Brush.horizontalGradient(listOf(pondAqua, leafPrimary, leafBright)),
                                            start = Offset(padX, cy),
                                            end = Offset(thumbX, cy),
                                            strokeWidth = 3.2f,
                                            cap = StrokeCap.Round
                                        )
                                        // Little green frog hopping along the path!
                                        val hopLift = if (isPlaying) abs(sin(animPhase * 2.8f)) * 5.2f else 0f
                                        drawKpHoppingFrogThumb(Offset(thumbX, cy - 4.5f - hopLift), hopLift)
                                    }
                                }
                                val remMs = (durationMs - positionMs).coerceAtLeast(0L)
                                Text(
                                    text = if (isStream) "STRM" else "-${formatKpTime(remMs)}",
                                    color = inkSecondary,
                                    fontFamily = PondGardenFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 8.5.sp
                                )
                            }
                        }

                        // 2C. HAND-PAINTED CARVED-WOOD & EMERALD-JADE RECTANGULAR POND TRANSPORT KEYS
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            KpTransportButton(48.dp, 33.dp, pondAssets.btnWoodRect, shuffleEnabled, false, leafPrimary, lotusRose, woodBorder, inkPrimary, creamText, onToggleShuffle) {
                                drawKpPondButterflyIcon(it, shuffleEnabled)
                            }
                            KpTransportButton(54.dp, 35.dp, pondAssets.btnWoodRect, false, false, leafPrimary, lotusRose, woodBorder, inkPrimary, creamText, onPrev) {
                                drawKpPondTurtleIcon(it, pointingRight = false)
                            }
                            KpTransportButton(76.dp, 39.dp, pondAssets.btnPlayRect, isPlaying, true, leafPrimary, lotusRose, woodBorder, inkPrimary, creamText, onPlayPause) {
                                if (isPlaying) drawKpPauseIcon(it) else drawKpPlayIcon(it)
                            }
                            KpTransportButton(54.dp, 35.dp, pondAssets.btnWoodRect, false, false, leafPrimary, lotusRose, woodBorder, inkPrimary, creamText, onNext) {
                                drawKpPondTurtleIcon(it, pointingRight = true)
                            }
                            KpTransportButton(48.dp, 33.dp, pondAssets.btnWoodRect, repeatOneEnabled, false, leafPrimary, lotusRose, woodBorder, inkPrimary, creamText, onToggleRepeat) {
                                drawKpPondSnailIcon(it, repeatOneEnabled)
                            }
                        }

                        // 2D. COMPACT DRAGONFLY VOLUME SLIDER
                        val latestVolChange by rememberUpdatedState(onVolumeChange)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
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
                                Canvas(modifier = Modifier.size(14.dp)) {
                                    drawKpSpeakerIcon(if (volume <= 0.01f) lotusRose else inkPrimary, volume <= 0.01f)
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(22.dp)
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
                                    val padX = 10f
                                    val trackW = (size.width - padX * 2f).coerceAtLeast(1f)
                                    val tx = padX + trackW * volume.coerceIn(0f, 1f)
                                    drawLine(woodGroove, Offset(padX, cy), Offset(size.width - padX, cy), 4.6f, StrokeCap.Round)
                                    drawLine(Brush.horizontalGradient(listOf(pondAqua, leafPrimary)), Offset(padX, cy), Offset(tx, cy), 4.6f, StrokeCap.Round)
                                    // Iridescent Dragonfly volume knob!
                                    val wingFlap = sin(animPhase * 16f) * 2.2f
                                    drawKpDragonflyThumb(Offset(tx, cy), wingFlap)
                                }
                            }

                            Text(
                                text = "${(volume * 100).toInt()}%",
                                color = inkPrimary,
                                fontFamily = PondGardenFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.sp,
                                modifier = Modifier.width(32.dp),
                                textAlign = TextAlign.End
                            )
                        }
                    }
                }

                // 3. SWAPPABLE INSECT 5-BAND EQUALIZER <-> INLINE POND PLAYLIST MODULE
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(118.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(Brush.verticalGradient(listOf(parchmentTop, parchmentBot)))
                        .kpWovenBranchFrame(24.dp, pondAssets.frameCornerVine, 38.dp, tier = 1)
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
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (!lowerCardShowsPlaylist) {
                                    Row(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(if (eqEnabled) leafPrimary else Color(0xFFDFD2B5))
                                            .border(1.2.dp, woodDark, RoundedCornerShape(14.dp))
                                            .clickable { onToggleEqEnabled() }
                                            .padding(horizontal = 9.dp, vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(6.dp)
                                                .clip(CircleShape)
                                                .background(if (eqEnabled) Color(0xFFBEF264) else inkSecondary)
                                        )
                                        Text(
                                            text = if (eqEnabled) "5-BAND EQ" else "EQ (OFF)",
                                            color = if (eqEnabled) creamText else inkPrimary,
                                            fontFamily = PondGardenFont,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 9.sp,
                                            letterSpacing = 0.8.sp
                                        )
                                    }
                                    if (onCycleEqPreset != null && eqPresetName.isNotBlank()) {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(creamText)
                                                .border(1.1.dp, lotusRose, RoundedCornerShape(12.dp))
                                                .clickable { onCycleEqPreset() }
                                                .padding(horizontal = 7.dp, vertical = 2.dp)
                                        ) {
                                            Text(
                                                text = eqPresetName.uppercase(),
                                                color = lotusRose,
                                                fontFamily = PondGardenFont,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 8.sp,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                } else {
                                    Text(
                                        text = "POND PLAYLIST (${indexedTracks.size})",
                                        color = inkPrimary,
                                        fontFamily = PondGardenFont,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 9.5.sp,
                                        letterSpacing = 0.8.sp
                                    )
                                }
                            }

                            // Swap button: toggles lower panel between 5-Band Insect EQ and Playlist!
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (lowerCardShowsPlaylist) leafPrimary else Color(0xFFE7D3A8))
                                    .border(1.2.dp, woodDark, RoundedCornerShape(12.dp))
                                    .clickable { lowerCardShowsPlaylist = !lowerCardShowsPlaylist }
                                    .padding(horizontal = 9.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = if (lowerCardShowsPlaylist) "⇄ EQ" else "⇄ PLAYLIST",
                                    color = if (lowerCardShowsPlaylist) creamText else inkPrimary,
                                    fontFamily = PondGardenFont,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 8.5.sp
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(2.dp))

                        if (lowerCardShowsPlaylist) {
                            if (indexedTracks.isEmpty()) {
                                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "NO TRACKS IN QUEUE — TAP + TO ADD",
                                        color = inkSecondary,
                                        fontFamily = PondGardenFont,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 9.5.sp
                                    )
                                }
                            } else {
                                LazyColumn(
                                    state = playlistListState,
                                    modifier = Modifier.fillMaxSize(),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    items(indexedTracks, key = { it.first }) { (idx, track) ->
                                        val isCur = idx == currentIndex
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(if (isCur) leafPrimary.copy(alpha = 0.22f) else Color.Transparent)
                                                .border(
                                                    width = if (isCur) 1.dp else 0.dp,
                                                    color = if (isCur) leafPrimary else Color.Transparent,
                                                    shape = RoundedCornerShape(10.dp)
                                                )
                                                .clickable {
                                                    onSelectTrack(idx)
                                                    onPlayTrack(idx)
                                                }
                                                .padding(horizontal = 8.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = "${idx + 1}. ${track.title}",
                                                color = if (isCur) leafPrimary else inkPrimary,
                                                fontFamily = PondGardenFont,
                                                fontWeight = if (isCur) FontWeight.ExtraBold else FontWeight.SemiBold,
                                                fontSize = 9.5.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Text(
                                                text = if (track.isStream) "LIVE" else formatKpTime(track.durationMs),
                                                color = inkSecondary,
                                                fontFamily = PondGardenFont,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 8.5.sp
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            val defaultLabels = listOf("60Hz", "230Hz", "910Hz", "4kHz", "14kHz")
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier
                                        .width(28.dp)
                                        .fillMaxHeight()
                                        .padding(top = 13.dp, bottom = 3.dp),
                                    verticalArrangement = Arrangement.SpaceBetween,
                                    horizontalAlignment = Alignment.End
                                ) {
                                    Text("+12dB", color = inkSecondary, fontSize = 7.sp, fontWeight = FontWeight.Bold, fontFamily = PondGardenFont)
                                    Text("0dB", color = inkSecondary, fontSize = 7.sp, fontWeight = FontWeight.Bold, fontFamily = PondGardenFont)
                                    Text("-12dB", color = inkSecondary, fontSize = 7.sp, fontWeight = FontWeight.Bold, fontFamily = PondGardenFont)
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
                                            bandIndex = bandIdx,
                                            animPhase = animPhase,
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
                                        .width(28.dp)
                                        .fillMaxHeight()
                                        .padding(top = 13.dp, bottom = 3.dp),
                                    verticalArrangement = Arrangement.SpaceBetween,
                                    horizontalAlignment = Alignment.Start
                                ) {
                                    Text("+12dB", color = inkSecondary, fontSize = 7.sp, fontWeight = FontWeight.Bold, fontFamily = PondGardenFont)
                                    Text("0dB", color = inkSecondary, fontSize = 7.sp, fontWeight = FontWeight.Bold, fontFamily = PondGardenFont)
                                    Text("-12dB", color = inkSecondary, fontSize = 7.sp, fontWeight = FontWeight.Bold, fontFamily = PondGardenFont)
                                }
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
                    .kpWovenBranchFrame(22.dp, pondAssets.frameCornerVine, 26.dp, tier = 0)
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
    bandIndex: Int,
    animPhase: Float,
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
                val padY = 16f
                val trackTop = padY
                val trackBottom = size.height - 9f
                val trackH = (trackBottom - trackTop).coerceAtLeast(1f)
                val thumbY = trackBottom - trackH * level.coerceIn(0f, 1f)

                // Subtle carved guide groove behind the growing plant
                drawLine(
                    color = woodGroove.copy(alpha = 0.65f),
                    start = Offset(cx, trackTop),
                    end = Offset(cx, trackBottom),
                    strokeWidth = 3.2f,
                    cap = StrokeCap.Round
                )
                val ticks = 4
                for (t in 0..ticks) {
                    val ty = trackTop + (trackH * t / ticks)
                    val isMajor = t == 0 || t == ticks / 2 || t == ticks
                    val tw = if (isMajor) 4.5f else 2.5f
                    val tickCol = if (isMajor) Color(0xFF7A4B24).copy(alpha = 0.65f) else Color(0xFFB39B74).copy(alpha = 0.5f)
                    drawLine(tickCol, Offset(cx - 10f - tw, ty), Offset(cx - 10f, ty), 1.1f)
                    drawLine(tickCol, Offset(cx + 10f, ty), Offset(cx + 10f + tw, ty), 1.1f)
                }

                // Improved Organic Botanical Growing Stem with tapered stalk, veined alternating leaves & curling tendrils!
                val lvl = level.coerceIn(0f, 1f)
                val stemDark = if (enabled) Color(0xFF1F5E38) else Color(0xFF63765E)
                val stemCol = if (enabled) leafPrimary else Color(0xFF7A8F73)
                val stemHi = if (enabled) leafBright else Color(0xFF9EB397)
                val outlineCol = Color(0xFF2B1B0E)
                val sway = sin(animPhase * 1.45f + bandIndex * 1.25f) * (2.2f * lvl)
                val stemH = (trackBottom - thumbY).coerceAtLeast(0f)

                if (stemH > 2f) {
                    val segs = 12
                    var prevPt = Offset(cx, trackBottom)
                    for (s in 1..segs) {
                        val f = s.toFloat() / segs
                        val curveX = cx + sin(f * PI.toFloat() * 1.15f + bandIndex) * (1.8f * lvl) + sway * f
                        val curPt = Offset(curveX, trackBottom - stemH * f)
                        val sw = (4.8f - f * 2.1f).coerceAtLeast(2.2f)
                        drawLine(outlineCol.copy(alpha = 0.72f), prevPt, curPt, strokeWidth = sw + 1.5f, cap = StrokeCap.Round)
                        drawLine(stemCol, prevPt, curPt, strokeWidth = sw, cap = StrokeCap.Round)
                        drawLine(stemHi.copy(alpha = 0.55f), Offset(prevPt.x - 0.6f, prevPt.y), Offset(curPt.x - 0.6f, curPt.y), strokeWidth = sw * 0.35f, cap = StrokeCap.Round)
                        prevPt = curPt
                    }
                }

                val leafCount = (stemH / 13f).toInt().coerceIn(0, 6)
                for (li in 1..leafCount) {
                    val frac = (li.toFloat() / (leafCount + 0.85f)).coerceIn(0.12f, 0.86f)
                    val ly = trackBottom - stemH * frac
                    val lx = cx + sin(frac * PI.toFloat() * 1.15f + bandIndex) * (1.8f * lvl) + sway * frac
                    val side = if ((li + bandIndex) % 2 == 0) 1f else -1f
                    val growScale = ((stemH - (trackBottom - ly)) / 18f).coerceIn(0.45f, 1f)
                    val leafLen = (10.5f + lvl * 5.2f) * (1.08f - frac * 0.28f) * growScale
                    val leafW = leafLen * 0.48f
                    val angle = side * (34f + frac * 10f + sin(animPhase * 1.3f + li) * 3.5f)
                    withTransform({
                        rotate(degrees = angle, pivot = Offset(lx, ly))
                    }) {
                        val leafPath = Path().apply {
                            moveTo(lx, ly)
                            quadraticTo(lx + side * leafLen * 0.45f, ly - leafW, lx + side * leafLen, ly - leafW * 0.12f)
                            quadraticTo(lx + side * leafLen * 0.45f, ly + leafW * 0.85f, lx, ly)
                            close()
                        }
                        drawPath(leafPath, if (li % 2 == 0) stemHi else stemCol)
                        drawPath(leafPath, outlineCol.copy(alpha = 0.78f), style = Stroke(0.95f))
                        drawLine(
                            stemDark.copy(alpha = 0.65f),
                            Offset(lx + side * 1.5f, ly),
                            Offset(lx + side * leafLen * 0.78f, ly - leafW * 0.08f),
                            strokeWidth = 0.85f,
                            cap = StrokeCap.Round
                        )
                    }
                    if (lvl > 0.42f && li == 2) {
                        val tx = lx - side * 1.5f
                        val tendril = Path().apply {
                            moveTo(tx, ly)
                            quadraticTo(tx - side * 7f, ly - 5f, tx - side * 5.5f, ly - 9.5f)
                            quadraticTo(tx - side * 3.5f, ly - 11f, tx - side * 3.2f, ly - 8.2f)
                        }
                        drawPath(tendril, stemCol.copy(alpha = 0.85f), style = Stroke(1.15f, cap = StrokeCap.Round))
                    }
                }

                // Grounded mossy earthen root mound at the base of each flower stem
                drawOval(Color(0xFF5C3818), Offset(cx - 9.5f, trackBottom - 2.5f), Size(19f, 6.5f))
                drawOval(stemDark.copy(alpha = 0.90f), Offset(cx - 7.5f, trackBottom - 3.8f), Size(15f, 4.6f))
                drawOval(stemHi.copy(alpha = 0.65f), Offset(cx - 4.5f, trackBottom - 3.4f), Size(7f, 2.4f))

                // Top EQ Slider Thumb: Varied Smooth-Blooming Flower (0% closed bud at bottom -> 100% full bloom at top!)
                val tipX = cx + sin(PI.toFloat() * 1.15f + bandIndex) * (1.8f * lvl) + sway
                drawKpBloomingFlowerThumb(
                    center = Offset(tipX, thumbY),
                    flowerKind = bandIndex,
                    bloom = lvl,
                    animPhase = animPhase,
                    enabled = enabled
                )
            }
        }
    }
}

@Composable
private fun KpTransportButton(
    width: Dp,
    height: Dp,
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
        targetValue = if (isPressed) 0.90f else if (active && !isPrimaryPlay) 1.04f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "kpTransportScale"
    )
    val keyShape = RoundedCornerShape(if (isPrimaryPlay) 12.dp else 10.dp)

    Box(
        modifier = Modifier
            .size(width = width, height = height)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
                translationY = if (isPressed) 2f else 0f
            }
            .clickable(interactionSource = interactionSource, indication = null) { onClick() },
        contentAlignment = Alignment.Center
    ) {
        if (plateImg != null) {
            Image(
                bitmap = plateImg,
                contentDescription = null,
                contentScale = ContentScale.FillBounds,
                modifier = Modifier.fillMaxSize()
            )
            if (active && !isPrimaryPlay) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .padding(3.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(lotusRose.copy(alpha = 0.24f))
                        .border(1.4.dp, lotusRose, RoundedCornerShape(7.dp))
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(keyShape)
                    .background(if (isPrimaryPlay) leafPrimary else Color(0xFFDFC18A))
                    .border(1.8.dp, woodBorder, keyShape)
            )
        }
        // Glowing dewdrop active pip on top-right when Shuffle/Repeat/Playing is active
        if (active) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 4.dp, end = 5.dp)
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(if (isPrimaryPlay) Color(0xFFFEF08A) else lotusRose)
            )
        }
        Canvas(modifier = Modifier.size(if (isPrimaryPlay) 22.dp else 19.dp)) {
            iconDraw(when { isPrimaryPlay -> creamText; active -> Color(0xFF7A1432); else -> ink })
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
    val tileShape = RoundedCornerShape(9.dp)
    Box(
        modifier = Modifier
            .size(width = 36.dp, height = 32.dp)
            .graphicsLayer { scaleX = pressScale; scaleY = pressScale }
            .clickable(interactionSource = interactionSource, indication = null) { onClick() },
        contentAlignment = Alignment.Center
    ) {
        if (woodPlate != null) {
            Image(
                bitmap = woodPlate,
                contentDescription = null,
                contentScale = ContentScale.FillBounds,
                modifier = Modifier.fillMaxSize()
            )
            if (active) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .padding(3.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(activeBg.copy(alpha = 0.76f))
                        .border(1.2.dp, creamText, RoundedCornerShape(6.dp))
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(tileShape)
                    .background(if (active) activeBg else Color(0xFFE7D3A8))
                    .border(1.4.dp, woodBorder, tileShape)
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
            .kpWovenBranchFrame(28.dp)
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
            .kpWovenBranchFrame(28.dp)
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

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(18.dp))
                    .kpWovenBranchFrame(18.dp)
            ) {
                UltraAmpGlVisualizer(
                    isPlaying = isPlaying,
                    visState = visState,
                    enableClick = true,
                    onTap = onCycleVisPreset,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(3.dp)
                        .clip(RoundedCornerShape(15.dp))
                )
                // Delicate outer willow edge trim (non-obstructing)
                bambooFrameImg?.let {
                    Image(
                        bitmap = it,
                        contentDescription = null,
                        contentScale = ContentScale.FillBounds,
                        modifier = Modifier.fillMaxSize()
                    )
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
    // Glowing Pond Ripple & Firefly Sparkle (Visualizer)
    val cx = size.width / 2f
    val cy = size.height * 0.56f
    drawOval(color, Offset(cx - size.width * 0.44f, cy - size.height * 0.22f), Size(size.width * 0.88f, size.height * 0.44f), style = Stroke(2.0f))
    drawOval(color.copy(alpha = 0.75f), Offset(cx - size.width * 0.24f, cy - size.height * 0.12f), Size(size.width * 0.48f, size.height * 0.24f), style = Stroke(1.6f))
    drawCircle(color, 2.8f, Offset(cx, size.height * 0.22f))
    drawLine(color, Offset(cx, size.height * 0.06f), Offset(cx, size.height * 0.38f), 1.4f, StrokeCap.Round)
    drawLine(color, Offset(cx - size.width * 0.16f, size.height * 0.22f), Offset(cx + size.width * 0.16f, size.height * 0.22f), 1.4f, StrokeCap.Round)
}

private fun DrawScope.drawKpQueueNavIcon(color: Color) {
    // Rolled Mossy Storybook Scroll (Queue / Playlist)
    drawRoundRect(color, Offset(size.width * 0.14f, size.height * 0.14f), Size(size.width * 0.72f, size.height * 0.72f), CornerRadius(4f, 4f), style = Stroke(2.0f))
    drawLine(color, Offset(size.width * 0.28f, size.height * 0.36f), Offset(size.width * 0.72f, size.height * 0.36f), 2.0f, StrokeCap.Round)
    drawLine(color, Offset(size.width * 0.28f, size.height * 0.54f), Offset(size.width * 0.72f, size.height * 0.54f), 2.0f, StrokeCap.Round)
    drawLine(color, Offset(size.width * 0.28f, size.height * 0.72f), Offset(size.width * 0.56f, size.height * 0.72f), 2.0f, StrokeCap.Round)
}

private fun DrawScope.drawKpSlidersNavIcon(color: Color) {
    // Carved Botanical Acorn Gear (Settings)
    val cx = size.width / 2f
    val cy = size.height / 2f
    val r = size.minDimension * 0.28f
    drawCircle(color, r, Offset(cx, cy), style = Stroke(2.2f))
    drawCircle(color, r * 0.40f, Offset(cx, cy))
    for (k in 0 until 6) {
        val ang = (k * PI / 3.0).toFloat()
        drawLine(
            color,
            Offset(cx + cos(ang) * (r + 1.2f), cy + sin(ang) * (r + 1.2f)),
            Offset(cx + cos(ang) * (r + 4.4f), cy + sin(ang) * (r + 4.4f)),
            2.4f,
            StrokeCap.Round
        )
    }
}


// =========================================================================
// POND GARDEN CRITTER, INSECT, FLOWER & FISH CANVAS HELPERS (v2.58.0)
// =========================================================================

private fun DrawScope.drawKpPondFish(
    center: Offset,
    scale: Float,
    angleDeg: Float,
    tailWag: Float,
    bodyColor: Color,
    finColor: Color
) {
    withTransform({
        rotate(degrees = angleDeg, pivot = center)
    }) {
        val bw = 24f * scale
        val bh = 10.5f * scale
        // Flowing tail fin
        val tail = Path().apply {
            moveTo(center.x - bw * 0.45f, center.y)
            lineTo(center.x - bw * 0.92f, center.y - bh * 0.65f + tailWag)
            lineTo(center.x - bw * 0.72f, center.y + tailWag * 0.3f)
            lineTo(center.x - bw * 0.92f, center.y + bh * 0.65f + tailWag)
            close()
        }
        drawPath(tail, finColor.copy(alpha = 0.88f))
        // Side fins
        drawOval(finColor.copy(alpha = 0.75f), Offset(center.x - 2f * scale, center.y - bh * 0.82f), Size(7f * scale, 4f * scale))
        drawOval(finColor.copy(alpha = 0.75f), Offset(center.x - 2f * scale, center.y + bh * 0.42f), Size(7f * scale, 4f * scale))
        // Streamlined body
        drawOval(bodyColor, Offset(center.x - bw * 0.5f, center.y - bh * 0.5f), Size(bw, bh))
        drawOval(finColor.copy(alpha = 0.45f), Offset(center.x - bw * 0.25f, center.y - bh * 0.35f), Size(bw * 0.55f, bh * 0.42f))
        // Bright eye
        drawCircle(Color(0xFF1E293B), 1.9f * scale, Offset(center.x + bw * 0.28f, center.y - bh * 0.12f))
        drawCircle(Color.White, 0.8f * scale, Offset(center.x + bw * 0.31f, center.y - bh * 0.16f))
    }
}

private fun DrawScope.drawKpPondFlower(
    center: Offset,
    radius: Float,
    petalColor: Color,
    rotationDeg: Float
) {
    withTransform({
        rotate(degrees = rotationDeg, pivot = center)
    }) {
        // Tiny green pad base
        drawCircle(Color(0xAA2E6F3A), radius * 1.05f, center)
        // Outer petals (6)
        for (i in 0 until 6) {
            val ang = i * 60f
            withTransform({ rotate(degrees = ang, pivot = center) }) {
                drawOval(
                    color = petalColor,
                    topLeft = Offset(center.x - radius * 0.28f, center.y - radius * 0.96f),
                    size = Size(radius * 0.56f, radius * 0.96f)
                )
            }
        }
        // Inner bright petals (6 offset)
        for (i in 0 until 6) {
            val ang = i * 60f + 30f
            withTransform({ rotate(degrees = ang, pivot = center) }) {
                drawOval(
                    color = Color(0xFFFFD6E0),
                    topLeft = Offset(center.x - radius * 0.20f, center.y - radius * 0.68f),
                    size = Size(radius * 0.40f, radius * 0.68f)
                )
            }
        }
        drawCircle(Color(0xFFFDE047), radius * 0.26f, center)
        drawCircle(Color(0xFFF59E0B), radius * 0.12f, center)
    }
}

private fun DrawScope.drawKpHoppingFrogThumb(center: Offset, hopLift: Float) {
    val ink = Color(0xFF2B1B0E)
    withTransform({ scale(scaleX = 1.75f, scaleY = 1.75f, pivot = center) }) {
        // Water ripple & soft shadow on path below frog
        drawOval(Color(0x552A1E14), Offset(center.x - 8.5f, center.y + 6.0f + hopLift * 0.45f), Size(17f, 4.4f))
        // Back legs with storybook ink outline
        drawOval(Color(0xFF2E7D32), Offset(center.x - 11.2f, center.y - 0.5f), Size(7.2f, 7.6f))
        drawOval(ink, Offset(center.x - 11.2f, center.y - 0.5f), Size(7.2f, 7.6f), style = Stroke(1.0f))
        drawOval(Color(0xFF2E7D32), Offset(center.x + 4.0f, center.y - 0.5f), Size(7.2f, 7.6f))
        drawOval(ink, Offset(center.x + 4.0f, center.y - 0.5f), Size(7.2f, 7.6f), style = Stroke(1.0f))
        // Chubby green frog body + cream belly + ink outline
        drawOval(Color(0xFF56B85B), Offset(center.x - 9.2f, center.y - 6.8f), Size(18.4f, 14.2f))
        drawOval(Color(0xFFDCEFD8), Offset(center.x - 5.5f, center.y - 1.5f), Size(11f, 7.8f))
        drawOval(ink, Offset(center.x - 9.2f, center.y - 6.8f), Size(18.4f, 14.2f), style = Stroke(1.15f))
        // Expressive bulging eyes with ink outline & highlights
        for (sx in listOf(-5.0f, 5.0f)) {
            drawCircle(Color(0xFF56B85B), 4.2f, Offset(center.x + sx, center.y - 7.0f))
            drawCircle(ink, 4.2f, Offset(center.x + sx, center.y - 7.0f), style = Stroke(0.95f))
            drawCircle(Color.White, 2.8f, Offset(center.x + sx, center.y - 7.0f))
            drawCircle(ink, 1.5f, Offset(center.x + sx + 0.5f, center.y - 7.0f))
            drawCircle(Color.White, 0.7f, Offset(center.x + sx + 1.0f, center.y - 7.6f))
        }
    }
}

private fun DrawScope.drawKpDragonflyThumb(center: Offset, wingFlap: Float) {
    val ink = Color(0xFF1F2937)
    val wingCol = Color(0xDD93E2FE)
    val wingEdge = Color(0xFF0369A1)
    withTransform({ rotate(degrees = -18f + wingFlap, pivot = center) }) {
        drawOval(wingCol, Offset(center.x - 16f, center.y - 8.2f), Size(14.5f, 5.6f))
        drawOval(wingEdge, Offset(center.x - 16f, center.y - 8.2f), Size(14.5f, 5.6f), style = Stroke(1.1f))
    }
    withTransform({ rotate(degrees = 18f - wingFlap, pivot = center) }) {
        drawOval(wingCol, Offset(center.x + 1.5f, center.y - 8.2f), Size(14.5f, 5.6f))
        drawOval(wingEdge, Offset(center.x + 1.5f, center.y - 8.2f), Size(14.5f, 5.6f), style = Stroke(1.1f))
    }
    withTransform({ rotate(degrees = 14f - wingFlap * 0.7f, pivot = center) }) {
        drawOval(wingCol, Offset(center.x - 13.5f, center.y + 1.8f), Size(12f, 4.8f))
        drawOval(wingEdge, Offset(center.x - 13.5f, center.y + 1.8f), Size(12f, 4.8f), style = Stroke(1.0f))
    }
    withTransform({ rotate(degrees = -14f + wingFlap * 0.7f, pivot = center) }) {
        drawOval(wingCol, Offset(center.x + 1.5f, center.y + 1.8f), Size(12f, 4.8f))
        drawOval(wingEdge, Offset(center.x + 1.5f, center.y + 1.8f), Size(12f, 4.8f), style = Stroke(1.0f))
    }
    drawLine(ink, Offset(center.x, center.y - 6.5f), Offset(center.x, center.y + 10.5f), 4.6f, StrokeCap.Round)
    drawLine(Color(0xFF0D9488), Offset(center.x, center.y - 6.0f), Offset(center.x, center.y + 10.0f), 2.8f, StrokeCap.Round)
    drawCircle(Color(0xFF14B8A6), 3.8f, Offset(center.x, center.y - 4.0f))
    drawCircle(ink, 3.8f, Offset(center.x, center.y - 4.0f), style = Stroke(1.0f))
    drawCircle(Color(0xFFFDE047), 1.5f, Offset(center.x - 1.9f, center.y - 5.2f))
    drawCircle(Color(0xFFFDE047), 1.5f, Offset(center.x + 1.9f, center.y - 5.2f))
}

private fun DrawScope.drawKpInsectThumb(
    center: Offset,
    insectKind: Int,
    wingFlap: Float,
    enabled: Boolean
) {
    val a = if (enabled) 1f else 0.52f
    val ink = Color(0xFF2B1B0E).copy(alpha = a)
    when (insectKind % 5) {
        0 -> { // Band 1: Storybook Buzzing Fly
            drawOval(Color(0xE6E0F2FE).copy(alpha = a), Offset(center.x - 14.5f, center.y - 7.5f + wingFlap * 0.5f), Size(12.5f, 7.0f))
            drawOval(ink, Offset(center.x - 14.5f, center.y - 7.5f + wingFlap * 0.5f), Size(12.5f, 7.0f), style = Stroke(1.0f))
            drawOval(Color(0xE6E0F2FE).copy(alpha = a), Offset(center.x + 2.0f, center.y - 7.5f - wingFlap * 0.5f), Size(12.5f, 7.0f))
            drawOval(ink, Offset(center.x + 2.0f, center.y - 7.5f - wingFlap * 0.5f), Size(12.5f, 7.0f), style = Stroke(1.0f))
            drawOval(Color(0xFF334155).copy(alpha = a), Offset(center.x - 6.8f, center.y - 7.5f), Size(13.6f, 15.0f))
            drawOval(ink, Offset(center.x - 6.8f, center.y - 7.5f), Size(13.6f, 15.0f), style = Stroke(1.2f))
            drawCircle(Color(0xFFEF4444).copy(alpha = a), 2.7f, Offset(center.x - 3.0f, center.y - 5.8f))
            drawCircle(Color(0xFFEF4444).copy(alpha = a), 2.7f, Offset(center.x + 3.0f, center.y - 5.8f))
        }
        1 -> { // Band 2: Storybook Bumblebee
            drawOval(Color(0xE6E0F2FE).copy(alpha = a), Offset(center.x - 14.5f, center.y - 6.5f + wingFlap * 0.5f), Size(11.5f, 6.8f))
            drawOval(ink, Offset(center.x - 14.5f, center.y - 6.5f + wingFlap * 0.5f), Size(11.5f, 6.8f), style = Stroke(1.0f))
            drawOval(Color(0xE6E0F2FE).copy(alpha = a), Offset(center.x + 3.0f, center.y - 6.5f - wingFlap * 0.5f), Size(11.5f, 6.8f))
            drawOval(ink, Offset(center.x + 3.0f, center.y - 6.5f - wingFlap * 0.5f), Size(11.5f, 6.8f), style = Stroke(1.0f))
            drawOval(Color(0xFFFACC15).copy(alpha = a), Offset(center.x - 7.8f, center.y - 8.2f), Size(15.6f, 16.4f))
            drawLine(ink, Offset(center.x - 6.8f, center.y - 2.0f), Offset(center.x + 6.8f, center.y - 2.0f), 2.8f)
            drawLine(ink, Offset(center.x - 6.0f, center.y + 3.4f), Offset(center.x + 6.0f, center.y + 3.4f), 2.8f)
            drawOval(ink, Offset(center.x - 7.8f, center.y - 8.2f), Size(15.6f, 16.4f), style = Stroke(1.2f))
            drawCircle(ink, 3.2f, Offset(center.x, center.y - 8.0f))
        }
        2 -> { // Band 3: Storybook Ladybug
            drawCircle(Color(0xFFDC2626).copy(alpha = a), 9.4f, center)
            drawCircle(ink, 9.4f, center, style = Stroke(1.3f))
            drawCircle(ink, 4.4f, Offset(center.x, center.y - 7.8f))
            drawLine(ink, Offset(center.x, center.y - 4.5f), Offset(center.x, center.y + 9.2f), 1.8f)
            drawCircle(ink, 2.1f, Offset(center.x - 4.2f, center.y - 1.2f))
            drawCircle(ink, 2.1f, Offset(center.x + 4.2f, center.y - 1.2f))
            drawCircle(ink, 2.0f, Offset(center.x - 3.4f, center.y + 4.2f))
            drawCircle(ink, 2.0f, Offset(center.x + 3.4f, center.y + 4.2f))
        }
        3 -> { // Band 4: Storybook Dragonfly
            drawKpDragonflyThumb(center, wingFlap)
        }
        else -> { // Band 5: Storybook Glowing Firefly
            drawOval(Color(0xE6FEF9C3).copy(alpha = a), Offset(center.x - 13.8f, center.y - 7.0f + wingFlap * 0.5f), Size(11.2f, 6.2f))
            drawOval(ink, Offset(center.x - 13.8f, center.y - 7.0f + wingFlap * 0.5f), Size(11.2f, 6.2f), style = Stroke(1.0f))
            drawOval(Color(0xE6FEF9C3).copy(alpha = a), Offset(center.x + 2.6f, center.y - 7.0f - wingFlap * 0.5f), Size(11.2f, 6.2f))
            drawOval(ink, Offset(center.x + 2.6f, center.y - 7.0f - wingFlap * 0.5f), Size(11.2f, 6.2f), style = Stroke(1.0f))
            drawOval(Color(0xFF4A3321).copy(alpha = a), Offset(center.x - 6.2f, center.y - 8.0f), Size(12.4f, 16.0f))
            drawOval(ink, Offset(center.x - 6.2f, center.y - 8.0f), Size(12.4f, 16.0f), style = Stroke(1.2f))
            drawCircle(Color(0xFFFDE047).copy(alpha = a * 0.50f), 9.8f, Offset(center.x, center.y + 5.6f))
            drawCircle(Color(0xFFFEF08A).copy(alpha = a), 4.6f, Offset(center.x, center.y + 5.0f))
        }
    }
}

private fun DrawScope.drawKpPondButterflyIcon(color: Color, active: Boolean) {
    val cx = size.width / 2f
    val cy = size.height / 2f
    val wingCol = if (active) Color(0xFFD94B6A) else color
    drawOval(wingCol, Offset(cx - size.width * 0.42f, cy - size.height * 0.36f), Size(size.width * 0.38f, size.height * 0.34f))
    drawOval(wingCol, Offset(cx + size.width * 0.04f, cy - size.height * 0.36f), Size(size.width * 0.38f, size.height * 0.34f))
    drawOval(wingCol.copy(alpha = 0.85f), Offset(cx - size.width * 0.34f, cy + size.height * 0.02f), Size(size.width * 0.30f, size.height * 0.30f))
    drawOval(wingCol.copy(alpha = 0.85f), Offset(cx + size.width * 0.04f, cy + size.height * 0.02f), Size(size.width * 0.30f, size.height * 0.30f))
    drawLine(Color(0xFF2A1E14), Offset(cx, cy - size.height * 0.32f), Offset(cx, cy + size.height * 0.32f), 2.2f, StrokeCap.Round)
}

private fun DrawScope.drawKpPondTurtleIcon(color: Color, pointingRight: Boolean) {
    val cx = size.width / 2f
    val cy = size.height / 2f
    val dir = if (pointingRight) 1f else -1f
    // Rounded turtle shell
    drawOval(color, Offset(cx - size.width * 0.30f, cy - size.height * 0.24f), Size(size.width * 0.60f, size.height * 0.48f))
    // Head pointing in playback direction
    drawCircle(color, size.minDimension * 0.16f, Offset(cx + dir * size.width * 0.34f, cy - size.height * 0.04f))
    // Tiny legs
    drawCircle(color, size.minDimension * 0.09f, Offset(cx - size.width * 0.16f, cy + size.height * 0.26f))
    drawCircle(color, size.minDimension * 0.09f, Offset(cx + size.width * 0.16f, cy + size.height * 0.26f))
    // Crisp directional chevron on shell so Prev/Next is unmistakable
    val chev = Path().apply {
        moveTo(cx - dir * size.width * 0.08f, cy - size.height * 0.12f)
        lineTo(cx + dir * size.width * 0.10f, cy)
        lineTo(cx - dir * size.width * 0.08f, cy + size.height * 0.12f)
    }
    drawPath(chev, Color(0xFFFFF8E7), style = Stroke(width = 2.0f, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

private fun DrawScope.drawKpPondSnailIcon(color: Color, active: Boolean) {
    val cx = size.width / 2f
    val cy = size.height / 2f
    val c = if (active) Color(0xFFD94B6A) else color
    // Snail foot
    drawLine(c, Offset(cx - size.width * 0.36f, cy + size.height * 0.28f), Offset(cx + size.width * 0.34f, cy + size.height * 0.28f), 3.0f, StrokeCap.Round)
    // Spiral repeat shell
    drawCircle(c, size.minDimension * 0.28f, Offset(cx - size.width * 0.04f, cy), style = Stroke(width = 2.2f))
    drawCircle(c, size.minDimension * 0.12f, Offset(cx - size.width * 0.04f, cy), style = Stroke(width = 1.6f))
    // Antennae
    drawLine(c, Offset(cx + size.width * 0.24f, cy + size.height * 0.22f), Offset(cx + size.width * 0.34f, cy - size.height * 0.12f), 1.6f, StrokeCap.Round)
}


private fun Modifier.kpWovenBranchFrame(
    cornerRadius: Dp,
    cornerVine: ImageBitmap? = null,
    cornerVineSize: Dp = 40.dp,
    tier: Int = 1
): Modifier = this.drawWithContent {
    drawContent()
    val r = cornerRadius.toPx()
    val cr = CornerRadius(r, r)
    val darkBark = Color(0xFF3E220C)
    val midBark = Color(0xFF7B4D25)
    val warmBark = Color(0xFFA6733E)
    val lightTwig = Color(0xFFD2A466)
    val mossCol = Color(0xFF5A8F44)

    val outerStroke = when (tier) {
        2 -> 8.8f
        1 -> 7.4f
        else -> 6.0f
    }

    // 1. Soft inner recessed parchment drop shadow & warm edge bevel
    val bevelInset = outerStroke * 0.58f
    drawRoundRect(
        color = Color(0x2E2B180A),
        topLeft = Offset(bevelInset, bevelInset),
        size = Size((size.width - bevelInset * 2f).coerceAtLeast(1f), (size.height - bevelInset * 2f).coerceAtLeast(1f)),
        cornerRadius = CornerRadius((r - bevelInset).coerceAtLeast(4f), (r - bevelInset).coerceAtLeast(4f)),
        style = Stroke(width = 4.2f)
    )
    drawRoundRect(
        color = Color(0x44FFF8E7),
        topLeft = Offset(bevelInset + 1.8f, bevelInset + 1.8f),
        size = Size((size.width - (bevelInset + 1.8f) * 2f).coerceAtLeast(1f), (size.height - (bevelInset + 1.8f) * 2f).coerceAtLeast(1f)),
        cornerRadius = CornerRadius((r - bevelInset - 1.8f).coerceAtLeast(4f), (r - bevelInset - 1.8f).coerceAtLeast(4f)),
        style = Stroke(width = 1.4f)
    )

    // 2. Layered wooden bark base ring
    drawRoundRect(color = darkBark, cornerRadius = cr, style = Stroke(width = outerStroke))
    drawRoundRect(color = midBark, cornerRadius = cr, style = Stroke(width = outerStroke * 0.62f))
    drawRoundRect(color = warmBark.copy(alpha = 0.72f), cornerRadius = cr, style = Stroke(width = outerStroke * 0.28f))

    // 3. Multi-strand intertwined twig braid along top & bottom rails
    val steps = 28
    val inset = r * 0.60f
    val spanX = (size.width - inset * 2f).coerceAtLeast(1f)
    val braidAmp = if (tier == 2) 2.9f else if (tier == 1) 2.4f else 1.8f
    for (edge in 0..1) {
        val yBase = if (edge == 0) 2.6f else size.height - 2.6f
        val pathA = Path()
        val pathB = Path()
        val pathC = Path()
        for (i in 0..steps) {
            val t = i.toFloat() / steps
            val x = inset + spanX * t
            val w1 = sin(t * PI.toFloat() * 9f + edge * 1.3f) * braidAmp
            val w2 = sin(t * PI.toFloat() * 9f + edge * 1.3f + 2.1f) * braidAmp
            if (i == 0) {
                pathA.moveTo(x, yBase + w1)
                pathB.moveTo(x, yBase - w1)
                pathC.moveTo(x, yBase + w2 * 0.7f)
            } else {
                pathA.lineTo(x, yBase + w1)
                pathB.lineTo(x, yBase - w1)
                pathC.lineTo(x, yBase + w2 * 0.7f)
            }
        }
        drawPath(pathB, darkBark, style = Stroke(width = 2.0f, cap = StrokeCap.Round))
        drawPath(pathC, warmBark, style = Stroke(width = 1.8f, cap = StrokeCap.Round))
        drawPath(pathA, lightTwig, style = Stroke(width = 1.5f, cap = StrokeCap.Round))
    }

    // 4. Multi-strand intertwined twig braid along left & right vertical rails
    val spanY = (size.height - inset * 2f).coerceAtLeast(1f)
    val vSteps = (spanY / 14f).toInt().coerceIn(6, 26)
    for (edge in 0..1) {
        val xBase = if (edge == 0) 2.6f else size.width - 2.6f
        val pathA = Path()
        val pathB = Path()
        for (i in 0..vSteps) {
            val t = i.toFloat() / vSteps
            val y = inset + spanY * t
            val w1 = sin(t * PI.toFloat() * (vSteps * 0.55f) + edge) * braidAmp
            if (i == 0) {
                pathA.moveTo(xBase + w1, y)
                pathB.moveTo(xBase - w1, y)
            } else {
                pathA.lineTo(xBase + w1, y)
                pathB.lineTo(xBase - w1, y)
            }
        }
        drawPath(pathB, darkBark, style = Stroke(width = 1.8f, cap = StrokeCap.Round))
        drawPath(pathA, lightTwig, style = Stroke(width = 1.5f, cap = StrokeCap.Round))
    }

    // 5. Hand-Painted Watercolor Braided Corner Vine Ornaments mirrored cleanly onto all 4 corners!
    if (cornerVine != null) {
        val cPx = cornerVineSize.toPx().coerceAtMost(size.minDimension * 0.46f).toInt().coerceAtLeast(16)
        val cSize = androidx.compose.ui.unit.IntSize(cPx, cPx)
        val padOut = -3
        // Top-Left (original)
        drawImage(image = cornerVine, dstOffset = androidx.compose.ui.unit.IntOffset(padOut, padOut), dstSize = cSize)
        // Top-Right (mirror X)
        withTransform({ scale(scaleX = -1f, scaleY = 1f, pivot = Offset(size.width * 0.5f, size.height * 0.5f)) }) {
            drawImage(image = cornerVine, dstOffset = androidx.compose.ui.unit.IntOffset(padOut, padOut), dstSize = cSize)
        }
        // Bottom-Left (mirror Y)
        withTransform({ scale(scaleX = 1f, scaleY = -1f, pivot = Offset(size.width * 0.5f, size.height * 0.5f)) }) {
            drawImage(image = cornerVine, dstOffset = androidx.compose.ui.unit.IntOffset(padOut, padOut), dstSize = cSize)
        }
        // Bottom-Right (mirror X & Y)
        withTransform({ scale(scaleX = -1f, scaleY = -1f, pivot = Offset(size.width * 0.5f, size.height * 0.5f)) }) {
            drawImage(image = cornerVine, dstOffset = androidx.compose.ui.unit.IntOffset(padOut, padOut), dstSize = cSize)
        }
    } else {
        // Fallback subtle mossy corner leaf sprigs when cornerVine isn't passed
        val corners = listOf(
            Pair(Offset(r * 0.55f, 3.5f), -22f),
            Pair(Offset(size.width - r * 0.55f, 3.5f), 22f),
            Pair(Offset(r * 0.55f, size.height - 3.5f), 22f),
            Pair(Offset(size.width - r * 0.55f, size.height - 3.5f), -22f)
        )
        corners.forEach { (pt, deg) ->
            withTransform({ rotate(degrees = deg, pivot = pt) }) {
                drawOval(mossCol, Offset(pt.x - 6.2f, pt.y - 2.6f), Size(12.4f, 5.2f))
                drawOval(Color(0xFF2E5C28), Offset(pt.x - 6.2f, pt.y - 2.6f), Size(12.4f, 5.2f), style = Stroke(0.9f))
            }
        }
    }
}

private fun kpJumpSequenceFrame(phaseRad: Float, isActive: Boolean, tapBoost: Float = 0f): Int {
    if (tapBoost > 0.55f) return 2
    if (tapBoost > 0.15f) return 1
    if (!isActive) return 0
    val piF = PI.toFloat()
    val u = (((phaseRad % piF) + piF) % piF) / piF
    return when {
        u < 0.16f -> 0
        u < 0.45f -> 1
        u < 0.78f -> 2
        else -> 3
    }
}


private fun DrawScope.drawKpMusicNote(
    center: Offset,
    scale: Float,
    isDouble: Boolean,
    color: Color,
    outline: Color
) {
    val rx = 4.2f * scale
    val ry = 3.0f * scale
    val stemH = 12.5f * scale
    if (!isDouble) {
        val head = Offset(center.x, center.y)
        drawOval(outline, Offset(head.x - rx - 0.8f, head.y - ry - 0.8f), Size((rx + 0.8f) * 2f, (ry + 0.8f) * 2f))
        drawOval(color, Offset(head.x - rx, head.y - ry), Size(rx * 2f, ry * 2f))
        val stemTop = Offset(head.x + rx * 0.82f, head.y - stemH)
        drawLine(outline, Offset(head.x + rx * 0.82f, head.y), stemTop, strokeWidth = 2.6f * scale, cap = StrokeCap.Round)
        drawLine(color, Offset(head.x + rx * 0.82f, head.y), stemTop, strokeWidth = 1.5f * scale, cap = StrokeCap.Round)
        val flag = Path().apply {
            moveTo(stemTop.x, stemTop.y)
            quadraticTo(stemTop.x + 6.5f * scale, stemTop.y + 3.2f * scale, stemTop.x + 4.8f * scale, stemTop.y + 7.2f * scale)
        }
        drawPath(flag, outline, style = Stroke(width = 2.6f * scale, cap = StrokeCap.Round))
        drawPath(flag, color, style = Stroke(width = 1.5f * scale, cap = StrokeCap.Round))
    } else {
        val h1 = Offset(center.x - 4.2f * scale, center.y + 1.2f * scale)
        val h2 = Offset(center.x + 4.6f * scale, center.y - 1.2f * scale)
        val t1 = Offset(h1.x + rx * 0.78f, h1.y - stemH * 0.92f)
        val t2 = Offset(h2.x + rx * 0.78f, h2.y - stemH * 0.92f)
        for (hp in listOf(h1, h2)) {
            drawOval(outline, Offset(hp.x - rx * 0.92f - 0.7f, hp.y - ry * 0.92f - 0.7f), Size((rx * 0.92f + 0.7f) * 2f, (ry * 0.92f + 0.7f) * 2f))
            drawOval(color, Offset(hp.x - rx * 0.92f, hp.y - ry * 0.92f), Size(rx * 1.84f, ry * 1.84f))
        }
        drawLine(outline, Offset(h1.x + rx * 0.78f, h1.y), t1, strokeWidth = 2.4f * scale, cap = StrokeCap.Round)
        drawLine(outline, Offset(h2.x + rx * 0.78f, h2.y), t2, strokeWidth = 2.4f * scale, cap = StrokeCap.Round)
        drawLine(outline, t1, t2, strokeWidth = 3.2f * scale, cap = StrokeCap.Round)
        drawLine(color, Offset(h1.x + rx * 0.78f, h1.y), t1, strokeWidth = 1.4f * scale, cap = StrokeCap.Round)
        drawLine(color, Offset(h2.x + rx * 0.78f, h2.y), t2, strokeWidth = 1.4f * scale, cap = StrokeCap.Round)
        drawLine(color, t1, t2, strokeWidth = 2.0f * scale, cap = StrokeCap.Round)
    }
}

private fun DrawScope.drawKpBloomingFlowerThumb(
    center: Offset,
    flowerKind: Int,
    bloom: Float,
    animPhase: Float,
    enabled: Boolean
) {
    val b = bloom.coerceIn(0f, 1f)
    val openT = (b * b * (3f - 2f * b)).coerceIn(0f, 1f)
    val petalT = ((b - 0.06f) / 0.94f).coerceIn(0f, 1f)
    val innerT = ((b - 0.25f) / 0.75f).coerceIn(0f, 1f)
    val centerT = ((b - 0.35f) / 0.65f).coerceIn(0f, 1f)
    val ink = Color(0xFF2B1B0E)
    val sepalCol = if (enabled) Color(0xFF3E8E52) else Color(0xFF7D9177)
    val sepalDark = if (enabled) Color(0xFF255C33) else Color(0xFF5D6D58)
    val gentleSpin = sin(animPhase * 1.1f + flowerKind * 1.3f) * 3.5f * openT

    if (enabled && b > 0.72f) {
        val haloAlpha = ((b - 0.72f) / 0.28f).coerceIn(0f, 1f) * 0.32f
        drawCircle(
            brush = Brush.radialGradient(
                listOf(Color(0xFFFEF08A).copy(alpha = haloAlpha), Color.Transparent),
                center = center,
                radius = 30f * b
            ),
            radius = 30f * b,
            center = center
        )
    }

    val (outerColor, innerColor, coreColor, petalCount, pointed) = when (flowerKind % 5) {
        0 -> KpFlowerSpec(
            outer = if (enabled) Color(0xFFEC4899) else Color(0xFFB58C9F),
            inner = if (enabled) Color(0xFFFBCFE8) else Color(0xFFD5BEC9),
            core = if (enabled) Color(0xFFFACC15) else Color(0xFFCBBF86),
            petals = 8,
            pointed = true
        )
        1 -> KpFlowerSpec(
            outer = if (enabled) Color(0xFFF59E0B) else Color(0xFFB9A179),
            inner = if (enabled) Color(0xFFFDE047) else Color(0xFFD1C596),
            core = if (enabled) Color(0xFF5C3A21) else Color(0xFF6B5D51),
            petals = 10,
            pointed = true
        )
        2 -> KpFlowerSpec(
            outer = if (enabled) Color(0xFFDC2626) else Color(0xFFB27B7B),
            inner = if (enabled) Color(0xFFFCA5A5) else Color(0xFFD0AEAE),
            core = if (enabled) Color(0xFF3B1F14) else Color(0xFF5C4E48),
            petals = 5,
            pointed = false
        )
        3 -> KpFlowerSpec(
            outer = if (enabled) Color(0xFF0284C7) else Color(0xFF7B9EB2),
            inner = if (enabled) Color(0xFF7DD3FC) else Color(0xFFB0C8D6),
            core = if (enabled) Color(0xFFFDE047) else Color(0xFFCFC896),
            petals = 5,
            pointed = false
        )
        else -> KpFlowerSpec(
            outer = if (enabled) Color(0xFF7C3AED) else Color(0xFF9784B3),
            inner = if (enabled) Color(0xFFC4B5FD) else Color(0xFFC0B6D1),
            core = if (enabled) Color(0xFFFBBF24) else Color(0xFFC7B684),
            petals = 6,
            pointed = true
        )
    }

    if (petalT > 0.01f) {
        val fullRadius = 21.5f
        val petalLen = 5.5f + petalT * (fullRadius - 5.5f)
        val petalW = if (pointed) petalLen * 0.44f else petalLen * 0.68f
        for (i in 0 until petalCount) {
            val targetDeg = (i * (360f / petalCount)) - 90f + gentleSpin
            val budDeg = -90f + ((i - (petalCount - 1) / 2f) * 8f)
            val ang = budDeg + (targetDeg - budDeg) * openT
            withTransform({
                rotate(degrees = ang, pivot = center)
            }) {
                val pPath = Path().apply {
                    moveTo(center.x, center.y)
                    if (pointed) {
                        quadraticTo(center.x + petalLen * 0.48f, center.y - petalW, center.x + petalLen, center.y)
                        quadraticTo(center.x + petalLen * 0.48f, center.y + petalW, center.x, center.y)
                    } else {
                        cubicTo(
                            center.x + petalLen * 0.35f, center.y - petalW * 1.05f,
                            center.x + petalLen * 1.05f, center.y - petalW * 0.65f,
                            center.x + petalLen, center.y
                        )
                        cubicTo(
                            center.x + petalLen * 1.05f, center.y + petalW * 0.65f,
                            center.x + petalLen * 0.35f, center.y + petalW * 1.05f,
                            center.x, center.y
                        )
                    }
                    close()
                }
                drawPath(pPath, outerColor)
                drawPath(pPath, ink.copy(alpha = 0.72f), style = Stroke(0.9f))
            }
        }
        if (innerT > 0.02f) {
            val inLen = 4.2f + innerT * 10.8f
            val inW = inLen * (if (pointed) 0.42f else 0.62f)
            val step = 360f / petalCount
            for (i in 0 until petalCount) {
                val targetDeg = (i * step) + step * 0.5f - 90f + gentleSpin
                val budDeg = -90f + ((i - (petalCount - 1) / 2f) * 6f)
                val ang = budDeg + (targetDeg - budDeg) * openT
                withTransform({
                    rotate(degrees = ang, pivot = center)
                }) {
                    val ip = Path().apply {
                        moveTo(center.x, center.y)
                        quadraticTo(center.x + inLen * 0.5f, center.y - inW, center.x + inLen, center.y)
                        quadraticTo(center.x + inLen * 0.5f, center.y + inW, center.x, center.y)
                        close()
                    }
                    drawPath(ip, innerColor)
                    drawPath(ip, ink.copy(alpha = 0.50f), style = Stroke(0.7f))
                }
            }
        }
    }

    if (centerT > 0.01f) {
        val coreR = (2.8f + centerT * 5.6f) * (if (flowerKind % 5 == 1) 1.25f else 1.0f)
        drawCircle(ink.copy(alpha = 0.75f), coreR + 0.7f, center)
        drawCircle(coreColor, coreR, center)
        if (centerT > 0.45f) {
            val dotCol = if (flowerKind % 5 == 1 || flowerKind % 5 == 2) Color(0xFFFEF08A) else Color(0xFFFFFBEB)
            for (d in 0 until 4) {
                val da = d * (PI.toFloat() / 2f) + 0.4f
                drawCircle(dotCol.copy(alpha = 0.85f), 0.75f, Offset(center.x + cos(da) * coreR * 0.48f, center.y + sin(da) * coreR * 0.48f))
            }
        }
    }

    val calyxAlpha = (1f - openT * 0.78f).coerceIn(0.22f, 1f)
    val budTopY = center.y - (13.8f * (1f - openT * 0.55f))
    val sepalSpread = 12f + openT * 62f
    for (s in -1..1) {
        withTransform({
            rotate(degrees = s * sepalSpread, pivot = Offset(center.x, center.y + 5.8f))
        }) {
            val sepPath = Path().apply {
                moveTo(center.x, center.y + 6.4f)
                quadraticTo(center.x - 6.4f, center.y - 2.0f, center.x, budTopY)
                quadraticTo(center.x + 6.4f, center.y - 2.0f, center.x, center.y + 6.4f)
                close()
            }
            drawPath(sepPath, (if (s == 0) sepalCol else sepalDark).copy(alpha = calyxAlpha))
            drawPath(sepPath, ink.copy(alpha = calyxAlpha * 0.75f), style = Stroke(0.85f))
        }
    }
    if (b < 0.28f) {
        val peekAlpha = ((b / 0.28f) * 0.85f + 0.15f).coerceIn(0f, 1f)
        drawCircle(outerColor.copy(alpha = peekAlpha), 3.0f + b * 4.2f, Offset(center.x, budTopY + 2.6f))
    }
}

private data class KpFlowerSpec(
    val outer: Color,
    val inner: Color,
    val core: Color,
    val petals: Int,
    val pointed: Boolean
)
