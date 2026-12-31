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
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

private fun formatKpTime(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    return "%02d:%02d".format(totalSec / 60L, totalSec % 60L)
}

/**
 * Pond Garden — Concept-Art-Faithful Storybook Native Compose Deck.
 * Full-surface illustrated botanical parchment shell, unclipped carved wood-and-vine header,
 * separate tied bamboo & lotus frame over borderless sunlit pond stage, normalized lily-pad
 * sprite anchors for main outfit frog + leaping chorus frogs, carved honey-wood & emerald-jade
 * tactile controls, full PondGardenFont (Fredoka Bold) typography, and cohesive Queue/EQ/Vis overlays.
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

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(shellFallbackTop, shellFallbackBot)))
    ) {
        // Layer 0: Full-Bleed Hand-Painted Botanical Parchment Shell Backdrop
        pondAssets.pondShellBg?.let { shellImg ->
            Image(
                bitmap = shellImg,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // 1. TOP HEADER BAR — Carved Wood Round Icon Buttons + Unclipped Wood & Vine ULTRA-AMP Sign
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp),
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
                                .clip(RoundedCornerShape(10.dp))
                                .background(lotusRose)
                                .border(1.2.dp, woodDark, RoundedCornerShape(10.dp))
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

                // Unclipped Carved Wood & Vine ULTRA-AMP Header Plaque (zero clipping so ivy & leaves overhang!)
                Box(
                    modifier = Modifier
                        .height(44.dp)
                        .width(194.dp)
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
                            .clip(RoundedCornerShape(14.dp))
                            .background(woodBorder)
                            .border(1.5.dp, woodDark, RoundedCornerShape(14.dp))
                    )
                    Text(
                        text = "ULTRA-AMP",
                        color = creamText,
                        fontFamily = PondGardenFont,
                        fontWeight = FontWeight.Black,
                        fontSize = 16.sp,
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

            // MAIN BODY: Deck View, Unified Pond Visualizer Overlay, or Integrated Pond Queue Sheet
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
                        .weight(1.44f)
                        .clip(RoundedCornerShape(22.dp))
                        .background(Brush.verticalGradient(listOf(parchmentTop, parchmentBot)))
                        .border(2.2.dp, woodBorder, RoundedCornerShape(22.dp))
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
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        // 2A. BAMBOO-FRAMED LIVING POND STAGE WITH LOCKED NORMALIZED LILY-PAD ANCHORS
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

                        BoxWithConstraints(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .pointerInput(Unit) {
                                    detectTapGestures { offset ->
                                        tapRipplePos = offset
                                        frogTapHop = 1f
                                    }
                                }
                        ) {
                            val stageW = maxWidth
                            val stageH = maxHeight

                            // Inner pond viewport inset cleanly inside the bamboo rails
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 10.dp, vertical = 9.dp)
                                    .clip(RoundedCornerShape(10.dp))
                            ) {
                                // Layer 1: Borderless Sunlit Pond Scene (FillBounds keeps all 3 lily pads anchored!)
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

                                // Layer 2: Audio-Reactive Mint-Gold EQ Reeds + Locked Lily-Pad Splash Ripples + Fireflies
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val w = size.width
                                    val h = size.height

                                    // Sunlit aquatic equalizer reeds along the far shoreline
                                    val barCount = 16
                                    val gap = 4.dp.toPx()
                                    val barW = ((w * 0.84f - gap * (barCount - 1)) / barCount).coerceAtLeast(3f)
                                    val startX = w * 0.08f
                                    val baseY = h * 0.42f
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

                                    // Locked water splash ripples directly under left (0.19, 0.56) & right (0.73, 0.47) lily pads
                                    if (miniFrogEmerge > 0.08f) {
                                        val leftSplash = Offset(w * 0.19f, h * 0.58f)
                                        val rightSplash = Offset(w * 0.73f, h * 0.49f)
                                        val splashR = (13f + abs(sin(animPhase * 1.1f)) * 16f) * miniFrogEmerge
                                        listOf(leftSplash, rightSplash).forEach { sp ->
                                            drawOval(
                                                color = Color(0xCCE0F7FA).copy(alpha = 0.62f * miniFrogEmerge),
                                                topLeft = Offset(sp.x - splashR, sp.y - splashR * 0.38f),
                                                size = Size(splashR * 2f, splashR * 0.76f),
                                                style = Stroke(width = 2.0f)
                                            )
                                        }
                                    }

                                    // Beat-synced ripple ring around foreground center lily pad (0.45, 0.78)
                                    if (isPlaying) {
                                        val centerPad = Offset(w * 0.45f, h * 0.78f)
                                        val ripR = w * (0.20f + ((animPhase * 0.16f) % 0.12f))
                                        drawOval(
                                            color = Color(0x88E6FFFA),
                                            topLeft = Offset(centerPad.x - ripR, centerPad.y - ripR * 0.32f),
                                            size = Size(ripR * 2f, ripR * 0.64f),
                                            style = Stroke(width = 1.8f)
                                        )
                                    }

                                    // Interactive fingertip water tap ripple
                                    tapRipplePos?.let { tap ->
                                        val r = 10f + tapRipplePhase * (w * 0.26f)
                                        val alpha = (1f - tapRipplePhase).coerceIn(0f, 1f)
                                        drawOval(
                                            color = Color(0xFFFFFBE6).copy(alpha = alpha * 0.85f),
                                            topLeft = Offset(tap.x - r, tap.y - r * 0.52f),
                                            size = Size(r * 2f, r * 1.04f),
                                            style = Stroke(width = 2.4f)
                                        )
                                    }

                                    // Warm golden firefly sparkles reacting to music
                                    val fireflyAlpha = if (isPlaying) 0.90f else 0.40f
                                    for (fIdx in 0 until 6) {
                                        val fx = w * (0.12f + fIdx * 0.15f) + sin(animPhase * 0.6f + fIdx) * 12f
                                        val fy = h * (0.18f + (fIdx % 3) * 0.15f) + cos(animPhase * 0.5f + fIdx) * 9f
                                        drawKpSparkleStar(
                                            Offset(fx, fy),
                                            3.6f + bassEnergy * 2.5f,
                                            Color(0xFFFDE047).copy(alpha = fireflyAlpha)
                                        )
                                    }
                                }

                                // Layer 3: Two Smaller Chorus Frogs locked to normalized left (0.19, 0.56) & right (0.73, 0.47) lily pads
                                pondAssets.miniFrog?.let { miniImg ->
                                    val leftSize = (stageH * 0.28f).coerceIn(36.dp, 54.dp)
                                    val rightSize = (stageH * 0.25f).coerceIn(32.dp, 48.dp)
                                    val leftHopY = if (isPlaying) -abs(sin(animPhase * 1.45f)) * 11f else 0f
                                    val rightHopY = if (isPlaying) -abs(sin(animPhase * 1.45f + 1.57f)) * 11f else 0f
                                    val innerW = stageW - 20.dp
                                    val innerH = stageH - 18.dp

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
                                                alpha = (0.12f + miniFrogEmerge * 0.88f).coerceIn(0f, 1f)
                                                translationY = (1f - miniFrogEmerge) * 38f + leftHopY
                                                scaleX = 0.62f + miniFrogEmerge * 0.38f
                                                scaleY = 0.62f + miniFrogEmerge * 0.38f
                                                rotationZ = if (isPlaying) sin(animPhase * 1.2f) * 7f else 0f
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
                                                alpha = (0.12f + miniFrogEmerge * 0.88f).coerceIn(0f, 1f)
                                                translationY = (1f - miniFrogEmerge) * 38f + rightHopY
                                                scaleX = -(0.62f + miniFrogEmerge * 0.38f)
                                                scaleY = 0.62f + miniFrogEmerge * 0.38f
                                                rotationZ = if (isPlaying) -sin(animPhase * 1.2f + 1.2f) * 7f else 0f
                                            }
                                    )
                                }

                                // Layer 4: Main Pond Frog Mascot locked to foreground center lily pad (0.45, 0.76)
                                val mainFrogImg = pondAssets.frogForOutfit(activeOutfitIdx)
                                if (mainFrogImg != null) {
                                    val mainSize = (stageH * 0.56f).coerceIn(72.dp, 124.dp)
                                    val innerW = stageW - 20.dp
                                    val innerH = stageH - 18.dp
                                    val beatBounce = if (isPlaying) -abs(sin(animPhase * 1.15f)) * (6f + bassEnergy * 10f) else 0f
                                    val tapJump = -frogTapHop * 16f
                                    val swayDeg = if (isPlaying) sin(animPhase * 0.75f) * 3.8f else 0f

                                    Image(
                                        bitmap = mainFrogImg,
                                        contentDescription = POND_OUTFIT_NAMES.getOrElse(activeOutfitIdx) { "Pond Frog" },
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .size(mainSize)
                                            .offset(
                                                x = (innerW * 0.45f) - (mainSize * 0.5f),
                                                y = (innerH * 0.84f) - (mainSize * 0.90f)
                                            )
                                            .graphicsLayer {
                                                val s = (1f + if (isPlaying) bassEnergy * 0.055f else 0f) * mainFrogTapScale
                                                scaleX = s
                                                scaleY = s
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
                                        .padding(top = 14.dp, end = 16.dp)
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

                        Spacer(modifier = Modifier.height(5.dp))

                        // 2B. STORYBOOK NOW PLAYING HUD + CARVED WOOD & LOTUS SCRUB BAR (100% PondGardenFont)
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp)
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
                                fontSize = 9.5.sp,
                                letterSpacing = 1.4.sp
                            )
                            Text(
                                text = (activeTrack?.title ?: "ULTRA-AMP").uppercase(),
                                color = inkPrimary,
                                fontFamily = PondGardenFont,
                                fontWeight = FontWeight.Black,
                                fontSize = 16.5.sp,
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
                                fontSize = 10.sp,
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

                                    // Carved wooden groove
                                    drawLine(
                                        color = woodGroove,
                                        start = Offset(padX, cy),
                                        end = Offset(size.width - padX, cy),
                                        strokeWidth = 8f,
                                        cap = StrokeCap.Round
                                    )
                                    // Sunlit pond-aqua to emerald leaf fill
                                    drawLine(
                                        brush = Brush.horizontalGradient(listOf(pondAqua, leafPrimary, leafBright)),
                                        start = Offset(padX, cy),
                                        end = Offset(thumbX, cy),
                                        strokeWidth = 7f,
                                        cap = StrokeCap.Round
                                    )
                                    // Lotus-rose blossom thumb with warm wood outline
                                    drawCircle(lotusRose.copy(alpha = 0.25f), 13.5f, Offset(thumbX, cy))
                                    drawKpLotusThumb(
                                        center = Offset(thumbX, cy),
                                        radius = 8.5f,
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
                                    fontSize = 10.sp
                                )
                                val remMs = (durationMs - positionMs).coerceAtLeast(0L)
                                Text(
                                    text = if (isStream) "STREAM" else "-${formatKpTime(remMs)}",
                                    color = inkSecondary,
                                    fontFamily = PondGardenFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        // 2C. TACTILE CARVED-WOOD & EMERALD-JADE ILLUSTRATED TRANSPORT CONTROLS
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            KpTransportButton(
                                size = 40.dp,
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
                                size = 48.dp,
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
                                size = 62.dp,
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
                                size = 48.dp,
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
                                size = 40.dp,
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

                        Spacer(modifier = Modifier.height(3.dp))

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
                                        color = if (volume <= 0.01f) lotusRose else inkPrimary,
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
                                        woodGroove,
                                        Offset(padX, cy),
                                        Offset(size.width - padX, cy),
                                        strokeWidth = 5.5f,
                                        cap = StrokeCap.Round
                                    )
                                    drawLine(
                                        Brush.horizontalGradient(listOf(pondAqua, leafPrimary)),
                                        Offset(padX, cy),
                                        Offset(tx, cy),
                                        strokeWidth = 5.5f,
                                        cap = StrokeCap.Round
                                    )
                                    drawCircle(creamText, 6.2f, Offset(tx, cy))
                                    drawCircle(woodBorder, 6.2f, Offset(tx, cy), style = Stroke(2.2f))
                                }
                            }

                            Text(
                                text = "${(volume * 100).toInt()}%",
                                color = inkPrimary,
                                fontFamily = PondGardenFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                modifier = Modifier.width(34.dp),
                                textAlign = TextAlign.End
                            )
                        }
                    }
                }

                // 3. WARM PARCHMENT & CARVED-WOOD 5-BAND EQUALIZER MODULE
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(172.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Brush.verticalGradient(listOf(parchmentTop, parchmentBot)))
                        .border(2.dp, woodBorder, RoundedCornerShape(18.dp))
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
                                    .background(if (eqEnabled) leafPrimary else Color(0xFFDFD2B5))
                                    .border(1.3.dp, woodDark, RoundedCornerShape(10.dp))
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
                                    color = if (eqEnabled) creamText else inkPrimary,
                                    fontFamily = PondGardenFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp,
                                    letterSpacing = 1.0.sp
                                )
                            }

                            if (onCycleEqPreset != null && eqPresetName.isNotBlank()) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(creamText)
                                        .border(1.2.dp, lotusRose, RoundedCornerShape(8.dp))
                                        .clickable { onCycleEqPreset() }
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = eqPresetName.uppercase(),
                                        color = lotusRose,
                                        fontFamily = PondGardenFont,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 9.sp,
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(5.dp))

                        val defaultLabels = listOf("60Hz", "230Hz", "910Hz", "4kHz", "14kHz")
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier
                                    .width(32.dp)
                                    .fillMaxHeight()
                                    .padding(top = 18.dp, bottom = 6.dp),
                                verticalArrangement = Arrangement.SpaceBetween,
                                horizontalAlignment = Alignment.End
                            ) {
                                Text("+12dB", color = inkSecondary, fontSize = 8.sp, fontWeight = FontWeight.Bold, fontFamily = PondGardenFont)
                                Text("0dB", color = inkSecondary, fontSize = 8.sp, fontWeight = FontWeight.Bold, fontFamily = PondGardenFont)
                                Text("-12dB", color = inkSecondary, fontSize = 8.sp, fontWeight = FontWeight.Bold, fontFamily = PondGardenFont)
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
                                    .width(32.dp)
                                    .fillMaxHeight()
                                    .padding(top = 18.dp, bottom = 6.dp),
                                verticalArrangement = Arrangement.SpaceBetween,
                                horizontalAlignment = Alignment.Start
                            ) {
                                Text("+12dB", color = inkSecondary, fontSize = 8.sp, fontWeight = FontWeight.Bold, fontFamily = PondGardenFont)
                                Text("0dB", color = inkSecondary, fontSize = 8.sp, fontWeight = FontWeight.Bold, fontFamily = PondGardenFont)
                                Text("-12dB", color = inkSecondary, fontSize = 8.sp, fontWeight = FontWeight.Bold, fontFamily = PondGardenFont)
                            }
                        }
                    }
                }
            }

            // 4. CARVED-WOOD & PARCHMENT BOTTOM NAVIGATION BAR
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Brush.verticalGradient(listOf(parchmentTop, parchmentBot)))
                    .border(2.dp, woodBorder, RoundedCornerShape(16.dp))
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

                val ticks = 8
                for (t in 0..ticks) {
                    val ty = trackTop + (trackH * t / ticks)
                    val isMajor = t == 0 || t == ticks / 2 || t == ticks
                    val tw = if (isMajor) 5.5f else 3.0f
                    val tickCol = if (isMajor) Color(0xFF7A4B24) else Color(0xFFB39B74)
                    drawLine(tickCol, Offset(cx - 8f - tw, ty), Offset(cx - 8f, ty), 1.3f)
                    drawLine(tickCol, Offset(cx + 8f, ty), Offset(cx + 8f + tw, ty), 1.3f)
                }

                // Carved recessed wood track groove
                drawRoundRect(
                    color = woodGroove,
                    topLeft = Offset(cx - 4.5f, trackTop),
                    size = Size(9f, trackH),
                    cornerRadius = CornerRadius(4.5f, 4.5f)
                )
                drawRoundRect(
                    color = woodBorder,
                    topLeft = Offset(cx - 4.5f, trackTop),
                    size = Size(9f, trackH),
                    cornerRadius = CornerRadius(4.5f, 4.5f),
                    style = Stroke(1.1f)
                )

                val fillH = (trackBottom - thumbY).coerceAtLeast(2f)
                val fillColors = if (enabled) {
                    listOf(leafBright, leafPrimary)
                } else {
                    listOf(Color(0xFFA09585), Color(0xFF7A7063))
                }
                drawRoundRect(
                    brush = Brush.verticalGradient(fillColors, startY = thumbY, endY = trackBottom),
                    topLeft = Offset(cx - 3.2f, thumbY),
                    size = Size(6.4f, fillH),
                    cornerRadius = CornerRadius(3.2f, 3.2f)
                )

                // Carved Honey-Wood Fader Cap with Lotus-Pink Center Notch
                val capW = 24f
                val capH = 12f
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
                    style = Stroke(1.7f)
                )
                drawLine(
                    color = if (enabled) lotusRose else Color(0xFF8A7D6D),
                    start = Offset(cx - capW * 0.26f, thumbY),
                    end = Offset(cx + capW * 0.26f, thumbY),
                    strokeWidth = 2.4f,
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
            // Subtle active glow ring on Shuffle / Repeat when enabled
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

        Canvas(modifier = Modifier.size(if (isPrimaryPlay) 24.dp else 18.dp)) {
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
            .size(36.dp)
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
        Canvas(modifier = Modifier.size(16.dp)) {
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
            .height(36.dp)
            .graphicsLayer {
                scaleX = navScale
                scaleY = navScale
            }
            .clip(RoundedCornerShape(12.dp))
            .background(if (active) activeBg else Color.Transparent)
            .then(
                if (active) Modifier.border(1.2.dp, woodDark, RoundedCornerShape(12.dp)) else Modifier
            )
            .clickable(interactionSource = interactionSource, indication = null) { onClick() }
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Canvas(modifier = Modifier.size(21.dp)) {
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
            .clip(RoundedCornerShape(20.dp))
            .background(Color(0xFFFAF4E4))
            .border(2.2.dp, woodBorder, RoundedCornerShape(20.dp))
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
                    verticalArrangement = Arrangement.spacedBy(5.dp)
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
                                .clip(RoundedCornerShape(12.dp))
                                .background(rowBg)
                                .border(
                                    1.2.dp,
                                    if (isCurrent) woodDark else Color(0xFFC5A87E),
                                    RoundedCornerShape(12.dp)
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
            .clip(RoundedCornerShape(9.dp))
            .background(bg)
            .border(1.1.dp, borderCol, RoundedCornerShape(9.dp))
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
            .clip(RoundedCornerShape(22.dp))
            .background(Brush.verticalGradient(listOf(parchmentTop, parchmentBot)))
            .border(2.2.dp, woodBorder, RoundedCornerShape(22.dp))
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

            // Quick-select Pond Garden Signature Presets (integrated into the 27-preset unified engine)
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
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (active) leafPrimary else Color(0xFFF6EFE0))
                            .border(1.4.dp, if (active) woodDark else woodBorder, RoundedCornerShape(10.dp))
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

            // Bamboo-Framed Live Unified Global Visualizer Engine
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 10.dp, vertical = 9.dp)
                        .clip(RoundedCornerShape(10.dp))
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
