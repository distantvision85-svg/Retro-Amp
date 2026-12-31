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
 * Pond Garden — Concept-Art-Faithful Storybook Native Compose Deck (v2.55.0).
 * Animated swaying botanical foliage backdrop, enlarged hero bamboo-framed pond stage,
 * multi-zone frog & water tap interactions with squash-and-stretch physics, drifting lotus
 * petals and sunlit water caustics, plush rounded sub-menu frames, carved honey-wood &
 * emerald-jade tactile controls, and 100% PondGardenFont (Fredoka Bold) typography.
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

    // Rich multi-zone pond interaction states
    var mainFrogTapBoost by remember { mutableFloatStateOf(0f) }
    var leftMiniTapBoost by remember { mutableFloatStateOf(0f) }
    var rightMiniTapBoost by remember { mutableFloatStateOf(0f) }
    var tapRipplePos by remember { mutableStateOf<Offset?>(null) }
    var tapRipplePhase by remember { mutableFloatStateOf(1f) }
    var sparkleBurstPos by remember { mutableStateOf<Offset?>(null) }
    var sparkleBurstPhase by remember { mutableFloatStateOf(1f) }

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

            // Soft shifting golden sunbeam shafts from upper-right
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

            // Swaying watercolor foliage sprigs tucked around the 4 outer corners
            drawAnimatedBotanicalFrond(
                anchor = Offset(-6f, h * 0.05f),
                length = w * 0.28f,
                baseAngleDeg = 28f + wind,
                leafColor = Color(0x554E8C4F),
                stemColor = Color(0x663B6E3D),
                leafPairs = 5
            )
            drawAnimatedBotanicalFrond(
                anchor = Offset(w + 6f, h * 0.07f),
                length = w * 0.26f,
                baseAngleDeg = 152f - wind2,
                leafColor = Color(0x55569854),
                stemColor = Color(0x663B6E3D),
                leafPairs = 5
            )
            drawAnimatedBotanicalFrond(
                anchor = Offset(-8f, h * 0.94f),
                length = w * 0.30f,
                baseAngleDeg = -34f + wind2 * 0.9f,
                leafColor = Color(0x554A8248),
                stemColor = Color(0x6638643A),
                leafPairs = 5
            )
            drawAnimatedBotanicalFrond(
                anchor = Offset(w + 8f, h * 0.92f),
                length = w * 0.28f,
                baseAngleDeg = -146f - wind * 0.9f,
                leafColor = Color(0x55528F4E),
                stemColor = Color(0x6638643A),
                leafPairs = 5
            )

            // Gentle drifting sunlit pollen / botanical motes around edges
            val moteAlpha = if (isPlaying) 0.55f else 0.28f
            for (m in 0 until 8) {
                val mx = ((w * (0.08f + m * 0.12f) + sin(animPhase * 0.35f + m * 1.3f) * 20f) % w + w) % w
                val my = ((h * (0.10f + (m * 0.13f) % 0.82f) - animPhase * (if (isPlaying) 7f else 3f) + m * 41f) % h + h) % h
                val mr = 2.2f + (m % 3) * 1.1f
                drawCircle(Color(0xFFFFF3B0).copy(alpha = moteAlpha), mr, Offset(mx, my))
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(horizontal = 11.dp, vertical = 5.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // 1. TOP HEADER BAR — Carved Wood Round Icon Buttons + Unclipped Wood & Vine ULTRA-AMP Sign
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
                // 2. MAIN PARCHMENT & CARVED-WOOD DECK CARD (Enlarged Hero Display + Plush 28dp Corners)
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
                            .padding(horizontal = 9.dp, vertical = 7.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        // 2A. ENLARGED BAMBOO-FRAMED LIVING POND STAGE + MULTI-ZONE INTERACTIVE FROGS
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

                        BoxWithConstraints(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .pointerInput(Unit) {
                                    detectTapGestures { offset ->
                                        val nx = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                        val ny = (offset.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                                        tapRipplePos = offset
                                        when {
                                            // Center main frog zone
                                            nx in 0.30f..0.64f && ny in 0.36f..0.92f -> {
                                                mainFrogTapBoost = 1f
                                                sparkleBurstPos = offset
                                            }
                                            // Left chorus frog / lily pad zone
                                            nx < 0.32f && ny in 0.28f..0.76f -> {
                                                leftMiniTapBoost = 1f
                                                sparkleBurstPos = offset
                                            }
                                            // Right chorus frog / lily pad zone
                                            nx > 0.60f && ny in 0.22f..0.72f -> {
                                                rightMiniTapBoost = 1f
                                                sparkleBurstPos = offset
                                            }
                                            else -> {
                                                // Water tap gently excites main frog too
                                                mainFrogTapBoost = 0.45f
                                            }
                                        }
                                    }
                                }
                        ) {
                            val stageW = maxWidth
                            val stageH = maxHeight
                            val innerW = stageW - 18.dp
                            val innerH = stageH - 16.dp

                            // Inner pond viewport inset cleanly inside the bamboo rails
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 9.dp, vertical = 8.dp)
                                    .clip(RoundedCornerShape(14.dp))
                            ) {
                                // Layer 1: Borderless Sunlit Pond Scene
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

                                // Layer 2: Sunlit Water Caustics, EQ Reeds, Floating Lotus Petals, Multi-Ring Ripples, Splash Arcs & Fireflies
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val w = size.width
                                    val h = size.height

                                    // 2.1 Drifting sunlit water caustic shimmer ribbons
                                    val causticAlpha = if (isPlaying) 0.16f + bassEnergy * 0.08f else 0.09f
                                    for (c in 0 until 4) {
                                        val cx = w * (0.20f + c * 0.20f) + sin(animPhase * 0.55f + c * 1.4f) * 18f
                                        val cy = h * (0.44f + (c % 2) * 0.18f) + cos(animPhase * 0.40f + c) * 5f
                                        val rw = w * (0.14f + (c % 2) * 0.05f)
                                        drawOval(
                                            color = Color(0xFFFFF9D6).copy(alpha = causticAlpha),
                                            topLeft = Offset(cx - rw * 0.5f, cy - 4f),
                                            size = Size(rw, 7f)
                                        )
                                    }

                                    // 2.2 Sunlit aquatic equalizer reeds along the far shoreline
                                    val barCount = 16
                                    val gap = 4.dp.toPx()
                                    val barW = ((w * 0.84f - gap * (barCount - 1)) / barCount).coerceAtLeast(3f)
                                    val startX = w * 0.08f
                                    val baseY = h * 0.41f
                                    val maxH = h * 0.22f
                                    for (i in 0 until barCount) {
                                        val band = liveBands[i % liveBands.size]
                                        val wave = 0.58f + 0.42f * abs(sin(i * 0.48f + animPhase * 0.65f))
                                        val bh = (band * maxH * wave).coerceIn(4f, maxH)
                                        val bx = startX + i * (barW + gap)
                                        if (i in 6..9) continue
                                        drawRoundRect(
                                            brush = Brush.verticalGradient(
                                                listOf(Color(0xF0FFF8DC), Color(0xCC7BE495), Color(0x3334D399)),
                                                startY = baseY - bh,
                                                endY = baseY
                                            ),
                                            topLeft = Offset(bx, baseY - bh),
                                            size = Size(barW, bh),
                                            cornerRadius = CornerRadius(barW * 0.5f, barW * 0.5f)
                                        )
                                    }

                                    // 2.3 Drifting pink lotus petals gliding gently across the pond
                                    for (p in 0 until 4) {
                                        val progressP = ((animPhase * (if (isPlaying) 0.045f else 0.015f) + p * 0.27f) % 1f)
                                        val px = w * (0.06f + progressP * 0.88f)
                                        val py = h * (0.50f + (p % 3) * 0.14f) + sin(animPhase * 0.8f + p * 2f) * 6f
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

                                    // 2.4 Locked splash ripples + upward water droplets under left & right chorus lily pads
                                    val leftSplash = Offset(w * 0.19f, h * 0.58f)
                                    val rightSplash = Offset(w * 0.73f, h * 0.49f)
                                    val leftActive = (miniFrogEmerge + leftTapAnim * 0.7f).coerceIn(0f, 1.4f)
                                    val rightActive = (miniFrogEmerge + rightTapAnim * 0.7f).coerceIn(0f, 1.4f)

                                    if (leftActive > 0.08f) {
                                        val r1 = (12f + abs(sin(animPhase * 1.2f)) * 16f + leftTapAnim * 12f) * leftActive.coerceAtMost(1f)
                                        drawOval(
                                            color = Color(0xDDE0F7FA).copy(alpha = 0.65f * leftActive.coerceAtMost(1f)),
                                            topLeft = Offset(leftSplash.x - r1, leftSplash.y - r1 * 0.38f),
                                            size = Size(r1 * 2f, r1 * 0.76f),
                                            style = Stroke(width = 2.0f)
                                        )
                                        // Arcing splash droplets when emerging or tapped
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
                                        val r2 = (12f + abs(sin(animPhase * 1.2f + 1.5f)) * 16f + rightTapAnim * 12f) * rightActive.coerceAtMost(1f)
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
                                        val centerPad = Offset(w * 0.45f, h * 0.79f)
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

                                    // 2.6 Interactive 3-ring staggered fingertip water tap ripple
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

                                    // 2.7 Joyful sparkle burst when tapping any frog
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

                                    // 2.8 Warm golden fireflies with soft glow halo reacting to bass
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

                                // Layer 3: Two Smaller Chorus Frogs with Squash-and-Stretch Hop Physics + Individual Tap Jump
                                pondAssets.miniFrog?.let { miniImg ->
                                    val leftSize = (stageH * 0.27f).coerceIn(38.dp, 58.dp)
                                    val rightSize = (stageH * 0.24f).coerceIn(34.dp, 52.dp)
                                    val leftWave = if (isPlaying) abs(sin(animPhase * 1.45f)) else 0f
                                    val rightWave = if (isPlaying) abs(sin(animPhase * 1.45f + 1.57f)) else 0f
                                    val leftHop = (leftWave * 12f) + (leftTapAnim * 24f)
                                    val rightHop = (rightWave * 12f) + (rightTapAnim * 24f)
                                    val leftStretch = (leftWave * 0.08f) + (leftTapAnim * 0.14f)
                                    val rightStretch = (rightWave * 0.08f) + (rightTapAnim * 0.14f)

                                    // Left Lily-Pad Chorus Frog
                                    Image(
                                        bitmap = miniImg,
                                        contentDescription = "Left Pond Frog",
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .size(leftSize)
                                            .offset(
                                                x = (innerW * 0.19f) - (leftSize * 0.5f),
                                                y = (innerH * 0.55f) - (leftSize * 0.78f)
                                            )
                                            .graphicsLayer {
                                                val vis = (miniFrogEmerge + leftTapAnim).coerceIn(0f, 1f)
                                                alpha = (0.14f + vis * 0.86f).coerceIn(0f, 1f)
                                                translationY = (1f - vis) * 40f - leftHop
                                                val base = 0.64f + vis * 0.36f
                                                scaleX = base * (1f - leftStretch * 0.65f)
                                                scaleY = base * (1f + leftStretch)
                                                rotationZ = if (isPlaying || leftTapAnim > 0.05f) sin(animPhase * 1.25f) * 8f - leftTapAnim * 10f else 0f
                                            }
                                    )

                                    // Right Lily-Pad Chorus Frog (mirrored inward)
                                    Image(
                                        bitmap = miniImg,
                                        contentDescription = "Right Pond Frog",
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .size(rightSize)
                                            .offset(
                                                x = (innerW * 0.73f) - (rightSize * 0.5f),
                                                y = (innerH * 0.46f) - (rightSize * 0.78f)
                                            )
                                            .graphicsLayer {
                                                val vis = (miniFrogEmerge + rightTapAnim).coerceIn(0f, 1f)
                                                alpha = (0.14f + vis * 0.86f).coerceIn(0f, 1f)
                                                translationY = (1f - vis) * 40f - rightHop
                                                val base = 0.64f + vis * 0.36f
                                                scaleX = -(base * (1f - rightStretch * 0.65f))
                                                scaleY = base * (1f + rightStretch)
                                                rotationZ = if (isPlaying || rightTapAnim > 0.05f) -sin(animPhase * 1.25f + 1.2f) * 8f + rightTapAnim * 10f else 0f
                                            }
                                    )
                                }

                                // Layer 4: Main Pond Frog Mascot with Squash-and-Stretch Physics + Gentle Idle Breathing
                                val mainFrogImg = pondAssets.frogForOutfit(activeOutfitIdx)
                                if (mainFrogImg != null) {
                                    val mainSize = (stageH * 0.56f).coerceIn(80.dp, 138.dp)
                                    val beatWave = if (isPlaying) abs(sin(animPhase * 1.15f)) else 0f
                                    val idleBreath = sin(animPhase * 0.55f) * 0.018f
                                    val beatBounce = -beatWave * (6f + bassEnergy * 11f)
                                    val tapJump = -mainTapAnim * 26f
                                    val stretch = (beatWave * (0.04f + bassEnergy * 0.06f)) + (mainTapAnim * 0.14f)
                                    val swayDeg = if (isPlaying) sin(animPhase * 0.75f) * 4.2f else sin(animPhase * 0.35f) * 1.2f

                                    Image(
                                        bitmap = mainFrogImg,
                                        contentDescription = POND_OUTFIT_NAMES.getOrElse(activeOutfitIdx) { "Pond Frog" },
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .size(mainSize)
                                            .offset(
                                                x = (innerW * 0.45f) - (mainSize * 0.5f),
                                                y = (innerH * 0.85f) - (mainSize * 0.90f)
                                            )
                                            .graphicsLayer {
                                                scaleX = (1f - stretch * 0.55f) + idleBreath
                                                scaleY = (1f + stretch) - idleBreath * 0.5f
                                                translationY = beatBounce + tapJump
                                                rotationZ = swayDeg
                                            }
                                    )
                                }
                            }

                            // Layer 5: Separate Uncropped Tied Bamboo, Ivy & Corner Lotus Frame Overlay
                            pondAssets.pondBambooFrame?.let { frameImg ->
                                Image(
                                    bitmap = frameImg,
                                    contentDescription = null,
                                    contentScale = ContentScale.FillBounds,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }

                            // Top-right Favorite Heart Toggle (inside frame corner)
                            if (activeTrack != null && onToggleFavorite != null) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(top = 13.dp, end = 15.dp)
                                        .size(30.dp)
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
                                    Canvas(modifier = Modifier.size(15.dp)) {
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
                                ?: "TAP POND QUEUE BELOW TO ADD MUSIC"
                            Text(
                                text = subtitleText.uppercase(),
                                color = lotusRose,
                                fontFamily = PondGardenFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )

                            // Interactive Carved-Wood & Lotus-Dewdrop Seekbar (Tap + Drag)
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

                                    drawLine(
                                        color = woodGroove,
                                        start = Offset(padX, cy),
                                        end = Offset(size.width - padX, cy),
                                        strokeWidth = 7.5f,
                                        cap = StrokeCap.Round
                                    )
                                    drawLine(
                                        brush = Brush.horizontalGradient(listOf(pondAqua, leafPrimary, leafBright)),
                                        start = Offset(padX, cy),
                                        end = Offset(thumbX, cy),
                                        strokeWidth = 6.5f,
                                        cap = StrokeCap.Round
                                    )
                                    drawCircle(lotusRose.copy(alpha = 0.25f), 12.5f, Offset(thumbX, cy))
                                    drawKpLotusThumb(
                                        center = Offset(thumbX, cy),
                                        radius = 8.0f,
                                        petalColor = lotusRose,
                                        centerGold = Color(0xFFFFE082),
                                        outline = woodDark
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
                            KpTransportButton(
                                size = 38.dp,
                                plateImg = pondAssets.btnWoodRound,
                                active = shuffleEnabled,
                                isPrimaryPlay = false,
                                leafPrimary = leafPrimary,
                                lotusRose = lotusRose,
                                woodBorder = woodBorder,
                                ink = inkPrimary,
                                creamText = creamText,
                                onClick = onToggleShuffle
                            ) { col ->
                                drawKpShuffleIcon(col)
                            }

                            KpTransportButton(
                                size = 44.dp,
                                plateImg = pondAssets.btnWoodRound,
                                active = false,
                                isPrimaryPlay = false,
                                leafPrimary = leafPrimary,
                                lotusRose = lotusRose,
                                woodBorder = woodBorder,
                                ink = inkPrimary,
                                creamText = creamText,
                                onClick = onPrev
                            ) { col ->
                                drawKpPrevIcon(col)
                            }

                            KpTransportButton(
                                size = 56.dp,
                                plateImg = pondAssets.btnPlayLeaf,
                                active = isPlaying,
                                isPrimaryPlay = true,
                                leafPrimary = leafPrimary,
                                lotusRose = lotusRose,
                                woodBorder = woodBorder,
                                ink = inkPrimary,
                                creamText = creamText,
                                onClick = onPlayPause
                            ) { col ->
                                if (isPlaying) drawKpPauseIcon(col) else drawKpPlayIcon(col)
                            }

                            KpTransportButton(
                                size = 44.dp,
                                plateImg = pondAssets.btnWoodRound,
                                active = false,
                                isPrimaryPlay = false,
                                leafPrimary = leafPrimary,
                                lotusRose = lotusRose,
                                woodBorder = woodBorder,
                                ink = inkPrimary,
                                creamText = creamText,
                                onClick = onNext
                            ) { col ->
                                drawKpNextIcon(col)
                            }

                            KpTransportButton(
                                size = 38.dp,
                                plateImg = pondAssets.btnWoodRound,
                                active = repeatOneEnabled,
                                isPrimaryPlay = false,
                                leafPrimary = leafPrimary,
                                lotusRose = lotusRose,
                                woodBorder = woodBorder,
                                ink = inkPrimary,
                                creamText = creamText,
                                onClick = onToggleRepeat
                            ) { col ->
                                drawKpRepeatIcon(col, repeatOneEnabled)
                            }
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
                                    drawKpSpeakerIcon(
                                        color = if (volume <= 0.01f) lotusRose else inkPrimary,
                                        muted = volume <= 0.01f
                                    )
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
                                    drawLine(
                                        woodGroove,
                                        Offset(padX, cy),
                                        Offset(size.width - padX, cy),
                                        strokeWidth = 5.2f,
                                        cap = StrokeCap.Round
                                    )
                                    drawLine(
                                        Brush.horizontalGradient(listOf(pondAqua, leafPrimary)),
                                        Offset(padX, cy),
                                        Offset(tx, cy),
                                        strokeWidth = 5.2f,
                                        cap = StrokeCap.Round
                                    )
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
                    KpBottomNavItem(
                        active = !showQueueSheet && !showVisOverlay,
                        activeBg = leafPrimary,
                        woodDark = woodDark,
                        idleInk = inkPrimary,
                        creamText = creamText,
                        badge = null,
                        onClick = {
                            showQueueSheet = false
                            showVisOverlay = false
                        }
                    ) { col ->
                        drawKpLilyNavIcon(col)
                    }

                    KpBottomNavItem(
                        active = showVisOverlay,
                        activeBg = leafPrimary,
                        woodDark = woodDark,
                        idleInk = inkPrimary,
                        creamText = creamText,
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
                        activeBg = leafPrimary,
                        woodDark = woodDark,
                        idleInk = inkPrimary,
                        creamText = creamText,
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
                        activeBg = leafPrimary,
                        woodDark = woodDark,
                        idleInk = inkPrimary,
                        creamText = creamText,
                        badge = null,
                        onClick = onOpenPrefs
                    ) { col ->
                        drawKpSlidersNavIcon(col)
                    }
                }
            }
        }
    }
}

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
        drawLine(
            color = stemColor,
            start = anchor,
            end = end,
            strokeWidth = 2.6f,
            cap = StrokeCap.Round
        )
        for (i in 1..leafPairs) {
            val t = i.toFloat() / (leafPairs + 0.5f)
            val lx = anchor.x + length * t
            val leafLen = (length * 0.24f) * (1.15f - t * 0.45f)
            val leafW = leafLen * 0.42f
            for (side in -1..1 step 2) {
                withTransform({
                    rotate(degrees = side * 42f, pivot = Offset(lx, anchor.y))
                }) {
                    drawOval(
                        color = leafColor,
                        topLeft = Offset(lx, anchor.y - leafW * 0.5f),
                        size = Size(leafLen, leafW)
                    )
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
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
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

                drawRoundRect(
                    color = woodGroove,
                    topLeft = Offset(cx - 4.2f, trackTop),
                    size = Size(8.4f, trackH),
                    cornerRadius = CornerRadius(4.2f, 4.2f)
                )
                drawRoundRect(
                    color = woodBorder,
                    topLeft = Offset(cx - 4.2f, trackTop),
                    size = Size(8.4f, trackH),
                    cornerRadius = CornerRadius(4.2f, 4.2f),
                    style = Stroke(1.0f)
                )

                val fillH = (trackBottom - thumbY).coerceAtLeast(2f)
                val fillColors = if (enabled) {
                    listOf(leafBright, leafPrimary)
                } else {
                    listOf(Color(0xFFA09585), Color(0xFF7A7063))
                }
                drawRoundRect(
                    brush = Brush.verticalGradient(fillColors, startY = thumbY, endY = trackBottom),
                    topLeft = Offset(cx - 3.0f, thumbY),
                    size = Size(6.0f, fillH),
                    cornerRadius = CornerRadius(3.0f, 3.0f)
                )

                val capW = 22f
                val capH = 11f
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        listOf(Color(0xFFFDF3DC), Color(0xFFD6AC72)),
                        startY = thumbY - capH / 2f,
                        endY = thumbY + capH / 2f
                    ),
                    topLeft = Offset(cx - capW / 2f, thumbY - capH / 2f),
                    size = Size(capW, capH),
                    cornerRadius = CornerRadius(5.5f, 5.5f)
                )
                drawRoundRect(
                    color = if (enabled) woodBorder else Color(0xFF7A7063),
                    topLeft = Offset(cx - capW / 2f, thumbY - capH / 2f),
                    size = Size(capW, capH),
                    cornerRadius = CornerRadius(5.5f, 5.5f),
                    style = Stroke(1.6f)
                )
                drawLine(
                    color = if (enabled) lotusRose else Color(0xFF8A7D6D),
                    start = Offset(cx - capW * 0.26f, thumbY),
                    end = Offset(cx + capW * 0.26f, thumbY),
                    strokeWidth = 2.2f,
                    cap = StrokeCap.Round
                )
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
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "kpTransportScale"
    )

    Box(
        modifier = Modifier
            .size(size)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clickable(interactionSource = interactionSource, indication = null) { onClick() },
        contentAlignment = Alignment.Center
    ) {
        if (plateImg != null) {
            Image(
                bitmap = plateImg,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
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
            val iconCol = when {
                isPrimaryPlay -> creamText
                active -> Color(0xFF8C1D3A)
                else -> ink
            }
            iconDraw(iconCol)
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
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clickable(interactionSource = interactionSource, indication = null) { onClick() },
        contentAlignment = Alignment.Center
    ) {
        if (woodPlate != null) {
            Image(
                bitmap = woodPlate,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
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
            .graphicsLayer {
                scaleX = navScale
                scaleY = navScale
            }
            .clip(RoundedCornerShape(16.dp))
            .background(if (active) activeBg else Color.Transparent)
            .then(
                if (active) Modifier.border(1.2.dp, woodDark, RoundedCornerShape(16.dp)) else Modifier
            )
            .clickable(interactionSource = interactionSource, indication = null) { onClick() }
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Canvas(modifier = Modifier.size(20.dp)) {
                iconDraw(if (active) creamText else idleInk)
            }
            if (!badge.isNullOrBlank()) {
                Text(
                    text = badge,
                    color = if (active) creamText else idleInk,
                    fontFamily = PondGardenFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp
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
        parchmentImg?.let { pTex ->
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
                    fontFamily = PondGardenFont,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 12.sp
                )
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    KpMiniActionPill("+FILES", leafPrimary, woodDark, onAddFiles)
                    KpMiniActionPill("SCAN", leafPrimary, woodDark, onOpenDeviceScanner)
                    KpMiniActionPill("URL", Color(0xFF238A8F), woodDark, onOpenUrlDialog)
                    KpMiniActionPill("LISTS", lotusRose, woodDark, onOpenPlaylistDialog)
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
                        fontFamily = PondGardenFont,
                        fontSize = 12.5.sp,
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
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(indexedTracks, key = { (idx, tr) -> "${idx}_${tr.sha256}_${tr.title}" }) { (idx, track) ->
                        val isCurrent = idx == currentIndex
                        val isSelected = idx == selectedIndex
                        val rowBg = when {
                            isCurrent -> leafPrimary
                            isSelected -> Color(0xFFE7D8B6)
                            else -> Color(0xFFF4ECDA)
                        }
                        val rowFg = if (isCurrent) creamText else ink
                        val rowSub = if (isCurrent) Color(0xFFE2F5D8) else inkSec

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(rowBg)
                                .border(
                                    1.3.dp,
                                    if (isCurrent) woodDark else Color(0xFFC5A87E),
                                    RoundedCornerShape(16.dp)
                                )
                                .clickable {
                                    onSelectTrack(idx)
                                    onPlayTrack(idx)
                                }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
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
                                    fontFamily = PondGardenFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.5.sp
                                )
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = track.title,
                                    color = rowFg,
                                    fontFamily = PondGardenFont,
                                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.SemiBold,
                                    fontSize = 12.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (track.artist.isNotBlank()) {
                                    Text(
                                        text = track.artist,
                                        color = rowSub,
                                        fontFamily = PondGardenFont,
                                        fontSize = 10.5.sp,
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
                                            color = if (track.isFavorite) Color(0xFFFF6B8B) else rowSub,
                                            filled = track.isFavorite
                                        )
                                    }
                                }
                            }

                            Text(
                                text = if (track.isStream) "LIVE" else formatKpTime(track.durationMs),
                                color = rowSub,
                                fontFamily = PondGardenFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp
                            )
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
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .border(1.1.dp, borderCol, RoundedCornerShape(12.dp))
            .clickable(interactionSource = interactionSource, indication = null) { onClick() }
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Text(
            text = label,
            color = Color(0xFFFFF8E7),
            fontFamily = PondGardenFont,
            fontWeight = FontWeight.Bold,
            fontSize = 9.5.sp
        )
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
        listOf(
            "RIPPLES" to VIS_PRESET_POND_RIPPLES,
            "LILY BARS" to VIS_PRESET_LILY_BARS,
            "FIREFLIES" to VIS_PRESET_FIREFLY_DRIFT
        )
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(28.dp))
            .background(Brush.verticalGradient(listOf(parchmentTop, parchmentBot)))
            .border(2.2.dp, woodBorder, RoundedCornerShape(28.dp))
    ) {
        parchmentImg?.let { pTex ->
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
                .padding(11.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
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
                    KpMiniActionPill("<", leafPrimary, woodDark, onPrevVisPreset)
                    Text(
                        text = "${safePreset + 1}/${VIS_PRESET_NAMES.size} $presetName",
                        color = inkPrimary,
                        fontFamily = PondGardenFont,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 11.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    KpMiniActionPill(">", leafPrimary, woodDark, onCycleVisPreset)
                }
                Spacer(modifier = Modifier.width(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    KpMiniActionPill("FULL", pondAqua, woodDark, onOpenFullscreenVis)
                    KpMiniActionPill("POND ✕", woodBorder, woodDark, onClose)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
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
                        Text(
                            text = label,
                            color = if (active) creamText else inkPrimary,
                            fontFamily = PondGardenFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.5.sp,
                            maxLines = 1
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 9.dp, vertical = 8.dp)
                        .clip(RoundedCornerShape(14.dp))
                ) {
                    UltraAmpGlVisualizer(
                        isPlaying = isPlaying,
                        visState = visState,
                        enableClick = true,
                        onTap = onCycleVisPreset,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                bambooFrameImg?.let { frameImg ->
                    Image(
                        bitmap = frameImg,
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

private fun DrawScope.drawKpLotusThumb(
    center: Offset,
    radius: Float,
    petalColor: Color,
    centerGold: Color,
    outline: Color
) {
    val leftPetal = Path().apply {
        moveTo(center.x, center.y + radius * 0.65f)
        cubicTo(
            center.x - radius * 1.25f, center.y + radius * 0.45f,
            center.x - radius * 1.20f, center.y - radius * 0.65f,
            center.x - radius * 0.25f, center.y - radius * 0.55f
        )
        close()
    }
    val rightPetal = Path().apply {
        moveTo(center.x, center.y + radius * 0.65f)
        cubicTo(
            center.x + radius * 1.25f, center.y + radius * 0.45f,
            center.x + radius * 1.20f, center.y - radius * 0.65f,
            center.x + radius * 0.25f, center.y - radius * 0.55f
        )
        close()
    }
    val centerPetal = Path().apply {
        moveTo(center.x, center.y - radius * 1.05f)
        cubicTo(
            center.x + radius * 0.72f, center.y - radius * 0.25f,
            center.x + radius * 0.65f, center.y + radius * 0.60f,
            center.x, center.y + radius * 0.75f
        )
        cubicTo(
            center.x - radius * 0.65f, center.y + radius * 0.60f,
            center.x - radius * 0.72f, center.y - radius * 0.25f,
            center.x, center.y - radius * 1.05f
        )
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
    drawArc(
        color = color,
        startAngle = 22f,
        sweepAngle = 316f,
        useCenter = true,
        topLeft = Offset(c.x - r, c.y - r * 0.78f),
        size = Size(r * 2f, r * 1.56f),
        style = Stroke(2.2f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
    drawCircle(color, r * 0.22f, Offset(c.x - r * 0.15f, c.y - r * 0.10f))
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
