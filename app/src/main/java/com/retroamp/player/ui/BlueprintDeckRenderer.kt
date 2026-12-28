package com.retroamp.player.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.waitForUpOrCancellation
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
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.retroamp.player.data.BlueprintSectionSpec
import com.retroamp.player.data.DeckBlueprintSpec
import com.retroamp.player.data.InstalledRemotePack
import com.retroamp.player.data.Track
import com.retroamp.player.data.toComposeColor
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private fun formatBpTime(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    return "%02d:%02d".format(totalSec / 60L, totalSec % 60L)
}

/**
 * BLUEPRINT_V1 Native Declarative Deck Renderer.
 * Every control, bezel, button, slider thumb, LED, VU meter, and display is rendered in real
 * responsive Jetpack Compose & vector Canvas code—crisp on every DPI and screen aspect ratio,
 * with zero raster cutting, zero static ghosts, and full Ultra-Amp feature parity.
 */
@Composable
fun BlueprintV1PlayerDeck(
    pack: InstalledRemotePack,
    blueprint: DeckBlueprintSpec,
    accentBitmap: ImageBitmap? = null,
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
    showToolsDock: Boolean,
    showChat: Boolean,
    communityEnabled: Boolean = true,
    inlineToolsDock: (@Composable () -> Unit)? = null,
    playlistListState: LazyListState,
    onToggleToolsDock: () -> Unit,
    onInstallReadyUpdate: () -> Unit,
    onSelectTrack: (Int) -> Unit,
    onPlayTrack: (Int) -> Unit,
    onToggleFavorite: (Track) -> Unit,
    onPrev: () -> Unit,
    onPlayPause: () -> Unit,
    onStop: () -> Unit,
    onNext: () -> Unit,
    onSeek: (Long) -> Unit,
    onVolumeChange: (Float) -> Unit,
    onToggleMute: () -> Unit,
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
    val pal = pack.spec.palette
    val shellTop = pal.shellTop.toComposeColor()
    val shellMid = pal.shellMid.toComposeColor()
    val shellBottom = pal.shellBottom.toComposeColor()
    val borderCol = pal.borderAccent.toComposeColor()
    val primary = pal.primaryAccent.toComposeColor()
    val secondary = pal.secondaryAccent.toComposeColor()
    val screenBg = pal.screenBg.toComposeColor()
    val textPrimary = pal.textPrimary.toComposeColor()
    val textSecondary = pal.textSecondary.toComposeColor()
    val isLight = pal.lightMode

    val safeDuration = durationMs.coerceAtLeast(1L)
    val bassEnergy = ((liveBands.getOrElse(0) { 0.08f } + liveBands.getOrElse(1) { 0.08f }) * 0.5f).coerceIn(0f, 1f)
    val chassisShape = RoundedCornerShape(blueprint.cornerRadiusDp.dp)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(shellTop, shellMid, shellBottom)))
            .systemBarsPadding()
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        // Procedural surface finish / BLUEPRINT_V2 texture overlay
        val resolvedTexture = when {
            blueprint.textureOverlay != "NONE" -> blueprint.textureOverlay
            blueprint.surfaceFinish == "BRUSHED_METAL" -> "BRUSHED_METAL"
            blueprint.surfaceFinish == "GLOSSY_ACRYLIC" -> "ACRYLIC_GLOSS"
            blueprint.surfaceFinish == "CRT_PLASTIC" -> "CRT_SCANLINES"
            else -> "NONE"
        }
        DeckSurfaceTextureOverlay(textureOverlay = resolvedTexture, isLight = isLight)
        if (accentBitmap != null) {
            Image(
                bitmap = accentBitmap,
                contentDescription = pack.spec.name,
                contentScale = ContentScale.Fit,
                alpha = (0.14f + 0.12f * blueprint.glowIntensity).coerceIn(0.10f, 0.30f),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 34.dp, end = 10.dp)
                    .size(72.dp)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .clip(chassisShape)
                .background(Brush.verticalGradient(listOf(shellTop, shellMid)))
                .border(2.dp, borderCol.copy(alpha = 0.72f), chassisShape)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Top Utility Bar (always crisp & consistent)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                    BpSystemPill("☰", screenBg, borderCol, Color.White, onOpenPrefs)
                    BpSystemPill(if (showToolsDock) "⚡" else "⚙", if (showToolsDock) primary else screenBg, borderCol, Color.White, onToggleToolsDock)
                    if (!readyUpdateTag.isNullOrBlank()) {
                        BpSystemPill("↑", primary, Color.White, Color.White, onInstallReadyUpdate)
                    }
                }
                Text(
                    text = pack.spec.shortLabel,
                    color = textSecondary,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.sp,
                    maxLines = 1
                )
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (communityEnabled) {
                        BpSystemPill("💬", if (showChat) primary else screenBg, borderCol, Color.White, onToggleChat)
                    }
                    BpSystemPill("✕", screenBg, borderCol, Color.White, onCloseApp)
                }
            }
            if (showToolsDock && inlineToolsDock != null) {
                inlineToolsDock()
            }

            // Declarative Sections rendered dynamically from blueprint.sections
            blueprint.sections.forEach { sec ->
                val secMod = if (sec.weight > 0f) Modifier.fillMaxWidth().weight(sec.weight) else Modifier.fillMaxWidth()
                when (sec.type) {
                    "HEADER_CREST" -> BpHeaderCrestSection(
                        title = sec.title.ifBlank { "ULTRA-AMP" },
                        topAccent = blueprint.topAccent,
                        ledCount = blueprint.ledStripCount,
                        ledStyle = blueprint.ledStyle,
                        activeTrack = activeTrack,
                        positionMs = positionMs,
                        durationMs = safeDuration,
                        isPlaying = isPlaying,
                        bassEnergy = bassEnergy,
                        animPhase = animPhase,
                        primary = primary,
                        secondary = secondary,
                        borderCol = borderCol,
                        shellTop = shellTop,
                        textPrimary = textPrimary,
                        textSecondary = textSecondary,
                        isLight = isLight
                    )

                    "DUAL_VU" -> BpDualVuSection(
                        vuLeft = vuLeft,
                        vuRight = vuRight,
                        screenBg = screenBg,
                        borderCol = borderCol,
                        primary = primary,
                        secondary = secondary,
                        isLight = isLight
                    )

                    "SCREEN" -> BpScreenSection(
                        modifier = secMod,
                        screenStyle = blueprint.screenStyle,
                        visStyle = blueprint.visStyle,
                        seekThumb = blueprint.seekThumb,
                        showInlineSeek = sec.showInlineSeek,
                        showFavButton = sec.showFavButton,
                        activeTrack = activeTrack,
                        positionMs = positionMs,
                        durationMs = safeDuration,
                        progress = progress,
                        isPlaying = isPlaying,
                        liveBands = liveBands,
                        animPhase = animPhase,
                        activeLyric = activeLyric,
                        screenBg = screenBg,
                        borderCol = borderCol,
                        primary = primary,
                        secondary = secondary,
                        onSeek = onSeek,
                        onToggleFavorite = onToggleFavorite,
                        onOpenFullscreenVis = onOpenFullscreenVis
                    )

                    "SEEK_BAR" -> BpHorizontalSlider(
                        value = progress,
                        thumbStyle = blueprint.seekThumb,
                        primary = primary,
                        secondary = secondary,
                        trackBg = screenBg.copy(alpha = 0.55f),
                        borderCol = borderCol,
                        leftLabel = if (activeTrack?.isStream == true) "LIVE" else formatBpTime(positionMs),
                        rightLabel = if (activeTrack?.isStream == true) "STREAM" else formatBpTime(safeDuration),
                        textSecondary = textSecondary,
                        onValueChange = { f -> onSeek((f * safeDuration).toLong()) }
                    )

                    "TRANSPORT" -> BpTransportSection(
                        buttons = sec.buttons.ifEmpty { listOf("SHUFFLE", "PREV", "PLAY", "NEXT", "REPEAT") },
                        material = blueprint.buttonMaterial,
                        playBadge = blueprint.playBadge,
                        isPlaying = isPlaying,
                        shuffleEnabled = shuffleEnabled,
                        repeatOneEnabled = repeatOneEnabled,
                        isFavorite = activeTrack?.isFavorite == true,
                        bassEnergy = bassEnergy,
                        shellTop = shellTop,
                        shellMid = shellMid,
                        borderCol = borderCol,
                        primary = primary,
                        secondary = secondary,
                        textPrimary = textPrimary,
                        isLight = isLight,
                        onToggleShuffle = onToggleShuffle,
                        onPrev = onPrev,
                        onPlayPause = onPlayPause,
                        onStop = onStop,
                        onNext = onNext,
                        onToggleRepeat = onToggleRepeat,
                        onToggleFav = { activeTrack?.let { onToggleFavorite(it) } }
                    )

                    "VOLUME_BAR" -> Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = if (volume <= 0.01f) "🔇" else "🔈",
                            fontSize = 13.sp,
                            modifier = Modifier.clickable { onToggleMute() }
                        )
                        Box(modifier = Modifier.weight(1f)) {
                            BpHorizontalSlider(
                                value = volume.coerceIn(0f, 1f),
                                thumbStyle = blueprint.volThumb,
                                primary = primary,
                                secondary = secondary,
                                trackBg = if (isLight) borderCol.copy(alpha = 0.25f) else screenBg.copy(alpha = 0.65f),
                                borderCol = borderCol,
                                leftLabel = null,
                                rightLabel = null,
                                textSecondary = textSecondary,
                                onValueChange = onVolumeChange
                            )
                        }
                        Text("🔊", fontSize = 13.sp, modifier = Modifier.clickable { onVolumeChange(1f) })
                    }

                    "EQ_BANK" -> BpEqBankSection(
                        title = sec.title.ifBlank { "${sec.bandCount}-BAND EQ" },
                        bandCount = sec.bandCount,
                        thumbStyle = blueprint.eqThumb,
                        eqEnabled = eqEnabled,
                        eqBandLevels = eqBandLevels,
                        shellTop = shellTop,
                        screenBg = screenBg,
                        borderCol = borderCol,
                        primary = primary,
                        secondary = secondary,
                        textPrimary = textPrimary,
                        textSecondary = textSecondary,
                        isLight = isLight,
                        onToggleEqEnabled = onToggleEqEnabled,
                        onEqBandChange = onEqBandChange
                    )

                    "QUEUE" -> BpQueueSection(
                        modifier = secMod,
                        title = sec.title.ifBlank { "QUEUE" },
                        indexedTracks = indexedTracks,
                        currentIndex = currentIndex,
                        selectedIndex = selectedIndex,
                        playlistListState = playlistListState,
                        shellTop = shellTop,
                        screenBg = screenBg,
                        borderCol = borderCol,
                        primary = primary,
                        textPrimary = textPrimary,
                        textSecondary = textSecondary,
                        isLight = isLight,
                        onSelectTrack = onSelectTrack,
                        onPlayTrack = onPlayTrack,
                        onToggleFavorite = onToggleFavorite,
                        onAddFiles = onAddFiles,
                        onOpenDeviceScanner = onOpenDeviceScanner,
                        onOpenUrlDialog = onOpenUrlDialog,
                        onOpenPlaylistDialog = onOpenPlaylistDialog
                    )
                }
            }
        }
    }
}

@Composable
private fun BpSystemPill(
    glyph: String,
    bg: Color,
    border: Color,
    fg: Color,
    onClick: () -> Unit
) {
    val view = LocalView.current
    Box(
        modifier = Modifier
            .size(28.dp)
            .clip(CircleShape)
            .background(bg.copy(alpha = 0.78f))
            .border(1.dp, border.copy(alpha = 0.75f), CircleShape)
            .clickable {
                UltraAmpHaptics.tap(view)
                onClick()
            },
        contentAlignment = Alignment.Center
    ) {
        Text(glyph, color = fg, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun BpHeaderCrestSection(
    title: String,
    topAccent: String,
    ledCount: Int,
    ledStyle: String,
    activeTrack: Track?,
    positionMs: Long,
    durationMs: Long,
    isPlaying: Boolean,
    bassEnergy: Float,
    animPhase: Float,
    primary: Color,
    secondary: Color,
    borderCol: Color,
    shellTop: Color,
    textPrimary: Color,
    textSecondary: Color,
    isLight: Boolean
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            if (topAccent == "KITTY_EARS_BOW") {
                Canvas(modifier = Modifier.fillMaxWidth(0.74f).height(34.dp)) {
                    // Rounded left & right cat ears
                    val earW = size.width * 0.16f
                    val earH = size.height * 0.85f
                    listOf(size.width * 0.12f, size.width * 0.88f).forEachIndexed { idx, cx ->
                        val sign = if (idx == 0) -1f else 1f
                        val outer = Path().apply {
                            moveTo(cx - earW * 0.55f, size.height)
                            quadraticBezierTo(cx + sign * earW * 0.12f, size.height - earH * 1.15f, cx + earW * 0.55f, size.height)
                            close()
                        }
                        drawPath(outer, shellTop)
                        drawPath(outer, borderCol, style = Stroke(2.2f))
                        val inner = Path().apply {
                            moveTo(cx - earW * 0.30f, size.height * 0.92f)
                            quadraticBezierTo(cx + sign * earW * 0.08f, size.height - earH * 0.72f, cx + earW * 0.30f, size.height * 0.92f)
                            close()
                        }
                        drawPath(inner, secondary.copy(alpha = 0.75f))
                    }
                    // Center vector bow crest
                    drawVectorBow(Offset(size.width / 2f, size.height * 0.28f), size.height * 0.95f, primary, secondary)
                }
            } else if (topAccent == "RACK_EARS") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    repeat(2) {
                        Box(
                            modifier = Modifier
                                .size(14.dp)
                                .clip(CircleShape)
                                .background(borderCol.copy(alpha = 0.45f))
                                .border(1.5.dp, borderCol, CircleShape)
                        )
                    }
                }
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (isLight) Color.White.copy(alpha = 0.85f) else Color.Black.copy(alpha = 0.35f))
                    .border(1.5.dp, borderCol, RoundedCornerShape(14.dp))
                    .padding(horizontal = 16.dp, vertical = 4.dp)
            ) {
                Text(
                    text = title,
                    color = primary,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 13.sp,
                    letterSpacing = 1.5.sp
                )
            }
        }

        // LED Strip + Compact LCD Readout Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (ledCount > 0) {
                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    val lit = if (isPlaying) ((bassEnergy * ledCount).toInt().coerceIn(1, ledCount)) else 1
                    repeat(ledCount.coerceAtMost(5)) { i ->
                        val on = i < lit
                        Text(
                            text = if (ledStyle == "HEARTS") "♥" else "●",
                            color = if (on) primary else borderCol.copy(alpha = 0.35f),
                            fontSize = 9.sp
                        )
                    }
                }
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (isLight) Color.White.copy(alpha = 0.78f) else Color.Black.copy(alpha = 0.48f))
                    .border(1.dp, borderCol.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                val label = activeTrack?.let { "${it.title} • ${if (it.isStream) "LIVE" else formatBpTime(positionMs) + "/" + formatBpTime(durationMs)}" }
                    ?: "READY • LOAD TRACKS"
                Text(
                    text = label,
                    color = textPrimary,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.5.sp,
                    maxLines = 1,
                    modifier = Modifier.fillMaxWidth().basicMarquee()
                )
            }
            if (ledCount > 0) {
                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    val lit = if (isPlaying) ((bassEnergy * ledCount).toInt().coerceIn(1, ledCount)) else 1
                    repeat(ledCount.coerceAtMost(5)) { i ->
                        val on = (ledCount.coerceAtMost(5) - 1 - i) < lit
                        Text(
                            text = if (ledStyle == "HEARTS") "♥" else "●",
                            color = if (on) secondary else borderCol.copy(alpha = 0.35f),
                            fontSize = 9.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BpDualVuSection(
    vuLeft: Float,
    vuRight: Float,
    screenBg: Color,
    borderCol: Color,
    primary: Color,
    secondary: Color,
    isLight: Boolean
) {
    Row(
        modifier = Modifier.fillMaxWidth().height(56.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        listOf("VU-L" to vuLeft, "VU-R" to vuRight).forEach { (lbl, level) ->
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(8.dp))
                    .background(screenBg)
                    .border(1.5.dp, borderCol.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
                    .padding(4.dp)
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cx = size.width / 2f
                    val cy = size.height * 1.05f
                    val r = size.height * 0.88f
                    // Scale ticks
                    for (t in 0..10) {
                        val frac = t / 10f
                        val ang = (-142f + frac * 104f) * (PI.toFloat() / 180f)
                        val tickCol = if (frac > 0.75f) primary else secondary.copy(alpha = 0.7f)
                        drawLine(
                            tickCol,
                            Offset(cx + cos(ang) * (r * 0.80f), cy + sin(ang) * (r * 0.80f)),
                            Offset(cx + cos(ang) * r, cy + sin(ang) * r),
                            strokeWidth = if (t % 2 == 0) 2.2f else 1.2f
                        )
                    }
                    val needleAng = (-142f + level.coerceIn(0f, 1f) * 104f) * (PI.toFloat() / 180f)
                    drawLine(
                        color = primary,
                        start = Offset(cx, cy),
                        end = Offset(cx + cos(needleAng) * (r * 0.92f), cy + sin(needleAng) * (r * 0.92f)),
                        strokeWidth = 2.6f,
                        cap = StrokeCap.Round
                    )
                    drawCircle(secondary, 4f, Offset(cx, cy - 2f))
                }
                Text(
                    text = lbl,
                    color = secondary.copy(alpha = 0.85f),
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 8.sp,
                    modifier = Modifier.align(Alignment.TopStart).padding(2.dp)
                )
            }
        }
    }
}

@Composable
private fun BpScreenSection(
    modifier: Modifier,
    screenStyle: String,
    visStyle: String,
    seekThumb: String,
    showInlineSeek: Boolean,
    showFavButton: Boolean,
    activeTrack: Track?,
    positionMs: Long,
    durationMs: Long,
    progress: Float,
    isPlaying: Boolean,
    liveBands: List<Float>,
    animPhase: Float,
    activeLyric: String?,
    screenBg: Color,
    borderCol: Color,
    primary: Color,
    secondary: Color,
    onSeek: (Long) -> Unit,
    onToggleFavorite: (Track) -> Unit,
    onOpenFullscreenVis: () -> Unit
) {
    val radius = if (screenStyle == "CRT_GLASS") 18.dp else 10.dp
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(radius))
            .background(screenBg)
            .border(2.5.dp, borderCol.copy(alpha = 0.78f), RoundedCornerShape(radius))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Live Visualizer Canvas (tap for fullscreen!)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clickable { onOpenFullscreenVis() }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                // CRT Glass top sheen
                if (screenStyle == "CRT_GLASS") {
                    drawRoundRect(
                        brush = Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.12f), Color.Transparent)),
                        size = Size(size.width, size.height * 0.35f),
                        cornerRadius = CornerRadius(14f, 14f)
                    )
                }
                if (visStyle == "BARS") {
                    val count = 16
                    val gap = 4f
                    val bw = ((size.width - gap * (count - 1)) / count).coerceAtLeast(3f)
                    for (i in 0 until count) {
                        val b = liveBands.getOrElse(i) { 0.08f }
                        val bh = (size.height * 0.85f * b).coerceAtLeast(4f)
                        val x = i * (bw + gap)
                        drawRoundRect(
                            brush = Brush.verticalGradient(listOf(secondary, primary)),
                            topLeft = Offset(x, size.height - bh),
                            size = Size(bw, bh),
                            cornerRadius = CornerRadius(4f, 4f)
                        )
                    }
                } else {
                    val midY = size.height * 0.50f
                    val p1 = Path()
                    val p2 = Path()
                    val steps = 48
                    for (i in 0..steps) {
                        val t = i.toFloat() / steps
                        val x = t * size.width
                        val b = liveBands.getOrElse((t * 15).toInt().coerceIn(0, 15)) { 0.1f }
                        val env = sin(t * PI.toFloat())
                        val amp = if (isPlaying) 0.44f else 0.12f
                        val y1 = midY + sin(t * 14f + animPhase) * (size.height * amp * b * env)
                        val y2 = midY + cos(t * 10f - animPhase * 0.8f) * (size.height * amp * 0.72f * b * env)
                        if (i == 0) {
                            p1.moveTo(x, y1); p2.moveTo(x, y2)
                        } else {
                            p1.lineTo(x, y1); p2.lineTo(x, y2)
                        }
                    }
                    drawPath(p1, primary.copy(alpha = 0.35f), style = Stroke(8f, cap = StrokeCap.Round))
                    drawPath(p1, primary, style = Stroke(3f, cap = StrokeCap.Round))
                    drawPath(p2, secondary, style = Stroke(2.2f, cap = StrokeCap.Round))
                }
            }
            if (!activeLyric.isNullOrBlank()) {
                Text(
                    text = activeLyric,
                    color = Color.White,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0x99000000))
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }
        }

        // Track Title + Optional Live Favorite Heart Button
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = activeTrack?.title ?: "ULTRA-AMP BLUEPRINT",
                    color = Color.White,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = activeTrack?.artist?.takeIf { it.isNotBlank() } ?: "Tap +FILES or SCAN to play",
                    color = secondary.copy(alpha = 0.85f),
                    fontSize = 9.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (showFavButton) {
                val isFav = activeTrack?.isFavorite == true
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (isFav) primary.copy(alpha = 0.32f) else Color.White.copy(alpha = 0.10f))
                        .border(1.dp, if (isFav) primary else borderCol.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
                        .clickable { activeTrack?.let { onToggleFavorite(it) } },
                    contentAlignment = Alignment.Center
                ) {
                    Text(if (isFav) "♥" else "♡", color = if (isFav) primary else Color.White, fontSize = 13.sp)
                }
            }
        }

        if (showInlineSeek) {
            Spacer(Modifier.height(4.dp))
            BpHorizontalSlider(
                value = progress,
                thumbStyle = seekThumb,
                primary = primary,
                secondary = secondary,
                trackBg = Color.White.copy(alpha = 0.16f),
                borderCol = borderCol,
                leftLabel = if (activeTrack?.isStream == true) "LIVE" else formatBpTime(positionMs),
                rightLabel = if (activeTrack?.isStream == true) "STREAM" else formatBpTime(durationMs),
                textSecondary = Color.White.copy(alpha = 0.78f),
                onValueChange = { f -> onSeek((f * durationMs).toLong()) }
            )
        }
    }
}

@Composable
private fun BpHorizontalSlider(
    value: Float,
    thumbStyle: String,
    primary: Color,
    secondary: Color,
    trackBg: Color,
    borderCol: Color,
    leftLabel: String?,
    rightLabel: String?,
    textSecondary: Color,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        DeckHorizontalSliderBox(
            onValueFractionChange = onValueChange,
            modifier = Modifier
                .fillMaxWidth()
                .height(26.dp)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cy = size.height / 2f
                val pad = size.height * 0.48f
                val trackH = (size.height * 0.24f).coerceIn(5f, 12f)
                val tx = (pad + (size.width - pad * 2f) * value.coerceIn(0f, 1f)).coerceIn(pad, size.width - pad)

                // Recessed empty groove
                drawLine(trackBg, Offset(pad, cy), Offset(size.width - pad, cy), strokeWidth = trackH + 2f, cap = StrokeCap.Round)
                drawLine(borderCol.copy(alpha = 0.35f), Offset(pad, cy), Offset(size.width - pad, cy), strokeWidth = trackH, cap = StrokeCap.Round)
                // Active fill
                drawLine(Brush.horizontalGradient(listOf(secondary, primary)), Offset(pad, cy), Offset(tx, cy), strokeWidth = trackH, cap = StrokeCap.Round)

                // Vector thumb (razor sharp at every DPI!)
                val r = size.height * 0.42f
                when (thumbStyle) {
                    "HEART" -> drawVectorHeart(Offset(tx, cy), r * 1.95f, primary, Color.White)
                    "BOW" -> drawVectorBow(Offset(tx, cy), r * 2.1f, primary, secondary)
                    "PAW" -> drawVectorPaw(Offset(tx, cy), r * 1.95f, primary, Color.White)
                    "DIAMOND" -> {
                        val p = Path().apply {
                            moveTo(tx, cy - r); lineTo(tx + r * 0.85f, cy); lineTo(tx, cy + r); lineTo(tx - r * 0.85f, cy); close()
                        }
                        drawPath(p, primary)
                        drawPath(p, Color.White.copy(alpha = 0.85f), style = Stroke(2f))
                    }
                    else -> {
                        drawCircle(primary, r * 0.88f, Offset(tx, cy))
                        drawCircle(Color.White, r * 0.42f, Offset(tx, cy))
                    }
                }
            }
        }
        if (leftLabel != null || rightLabel != null) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(leftLabel.orEmpty(), color = textSecondary, fontFamily = FontFamily.Monospace, fontSize = 8.5.sp)
                Text(rightLabel.orEmpty(), color = textSecondary, fontFamily = FontFamily.Monospace, fontSize = 8.5.sp)
            }
        }
    }
}

@Composable
private fun BpTransportSection(
    buttons: List<String>,
    material: String,
    playBadge: String,
    isPlaying: Boolean,
    shuffleEnabled: Boolean,
    repeatOneEnabled: Boolean,
    isFavorite: Boolean,
    bassEnergy: Float,
    shellTop: Color,
    shellMid: Color,
    borderCol: Color,
    primary: Color,
    secondary: Color,
    textPrimary: Color,
    isLight: Boolean,
    onToggleShuffle: () -> Unit,
    onPrev: () -> Unit,
    onPlayPause: () -> Unit,
    onStop: () -> Unit,
    onNext: () -> Unit,
    onToggleRepeat: () -> Unit,
    onToggleFav: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().height(68.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        buttons.forEach { btnId ->
            val isPlay = btnId == "PLAY"
            val isActive = when (btnId) {
                "SHUFFLE" -> shuffleEnabled
                "REPEAT" -> repeatOneEnabled
                "PLAY" -> isPlaying
                "FAV" -> isFavorite
                else -> false
            }
            val (glyph, label) = when (btnId) {
                "SHUFFLE" -> "🔀" to "SHUF"
                "PREV" -> "⏮" to "PREV"
                "PLAY" -> (if (isPlaying) "⏸" else "▶") to (if (isPlaying) "PAUSE" else "PLAY")
                "STOP" -> "⏹" to "STOP"
                "NEXT" -> "⏭" to "NEXT"
                "REPEAT" -> "🔁" to "REP"
                "FAV" -> (if (isFavorite) "♥" else "♡") to "FAV"
                else -> "●" to btnId
            }
            val onClick: () -> Unit = when (btnId) {
                "SHUFFLE" -> onToggleShuffle
                "PREV" -> onPrev
                "PLAY" -> onPlayPause
                "STOP" -> onStop
                "NEXT" -> onNext
                "REPEAT" -> onToggleRepeat
                "FAV" -> onToggleFav
                else -> ({})
            }

            BpTactileButton(
                glyph = glyph,
                label = label,
                isPlay = isPlay,
                isActive = isActive,
                material = material,
                playBadge = if (isPlay) playBadge else "NONE",
                bassEnergy = bassEnergy,
                shellTop = shellTop,
                shellMid = shellMid,
                borderCol = borderCol,
                primary = primary,
                secondary = secondary,
                textPrimary = textPrimary,
                isLight = isLight,
                modifier = Modifier.weight(if (isPlay) 1.35f else 1f).fillMaxHeight(),
                onClick = onClick
            )
        }
    }
}

@Composable
private fun BpTactileButton(
    glyph: String,
    label: String,
    isPlay: Boolean,
    isActive: Boolean,
    material: String,
    playBadge: String,
    bassEnergy: Float,
    shellTop: Color,
    shellMid: Color,
    borderCol: Color,
    primary: Color,
    secondary: Color,
    textPrimary: Color,
    isLight: Boolean,
    modifier: Modifier,
    onClick: () -> Unit
) {
    val view = LocalView.current
    var isPressed by remember { mutableStateOf(false) }
    val latestClick by rememberUpdatedState(onClick)
    val shape = if (isPlay) CircleShape else RoundedCornerShape(if (material == "KAWAII_GLOSS") 14.dp else 8.dp)

    val bgBrush = when {
        isPlay -> Brush.verticalGradient(listOf(secondary, primary))
        isActive -> Brush.verticalGradient(listOf(primary.copy(alpha = 0.85f), primary))
        isLight -> Brush.verticalGradient(listOf(Color.White, shellTop))
        else -> Brush.verticalGradient(listOf(shellTop, shellMid))
    }
    val fgCol = if (isPlay || isActive) Color.White else textPrimary

    Box(
        modifier = modifier
            .pointerInput(label) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    isPressed = true
                    UltraAmpHaptics.tap(view)
                    val up = waitForUpOrCancellation()
                    isPressed = false
                    if (up != null) latestClick()
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(vertical = if (isPlay) 2.dp else 6.dp)
                .graphicsLayer {
                    val s = if (isPressed) 0.91f else 1f + (if (isPlay && isActive) bassEnergy * 0.04f else 0f)
                    scaleX = s
                    scaleY = s
                    translationY = if (isPressed) 3f else 0f
                }
                .clip(shape)
                .background(bgBrush)
                .border(if (isPlay || isActive) 2.dp else 1.5.dp, if (isActive) Color.White.copy(alpha = 0.8f) else borderCol, shape),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Text(glyph, color = fgCol, fontSize = if (isPlay) 20.sp else 13.sp, fontWeight = FontWeight.ExtraBold)
                if (!isPlay) {
                    Text(label, color = fgCol.copy(alpha = 0.85f), fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 7.5.sp)
                }
            }
        }
        // Optional live vector bow perched cleanly on top of the Play button!
        if (playBadge == "BOW") {
            Canvas(modifier = Modifier.align(Alignment.TopCenter).size(34.dp, 18.dp)) {
                drawVectorBow(Offset(size.width / 2f, size.height * 0.55f), size.height * 1.05f, primary, secondary)
            }
        }
    }
}

@Composable
private fun BpEqBankSection(
    title: String,
    bandCount: Int,
    thumbStyle: String,
    eqEnabled: Boolean,
    eqBandLevels: List<Float>,
    shellTop: Color,
    screenBg: Color,
    borderCol: Color,
    primary: Color,
    secondary: Color,
    textPrimary: Color,
    textSecondary: Color,
    isLight: Boolean,
    onToggleEqEnabled: () -> Unit,
    onEqBandChange: (Int, Float) -> Unit
) {
    val (indices, labels) = when (bandCount) {
        7 -> listOf(0, 1, 3, 5, 6, 8, 9) to listOf("31", "62", "250", "1k", "2k", "8k", "16k")
        10 -> listOf(0, 1, 2, 3, 4, 5, 6, 7, 8, 9) to listOf("31", "62", "125", "250", "500", "1k", "2k", "4k", "8k", "16k")
        else -> listOf(0, 2, 4, 6, 9) to listOf("60Hz", "230Hz", "910Hz", "4kHz", "14kHz")
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (isLight) Color.White.copy(alpha = 0.72f) else screenBg.copy(alpha = 0.68f))
            .border(1.5.dp, borderCol.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(title, color = textPrimary, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.ExtraBold, fontSize = 9.5.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "FLAT",
                    color = textSecondary,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 8.sp,
                    modifier = Modifier.clickable {
                        indices.forEach { bIdx -> onEqBandChange(bIdx, 0f) }
                    }
                )
                Text(
                    text = if (eqEnabled) "EQ: ON" else "EQ: OFF",
                    color = if (eqEnabled) primary else textSecondary,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 8.5.sp,
                    modifier = Modifier.clickable { onToggleEqEnabled() }
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().height(92.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            indices.forEachIndexed { posIdx, bandIdx ->
                val lvl = eqBandLevels.getOrElse(bandIdx) { 0f }
                Column(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    DeckVerticalEqFaderBox(
                        bandIndex = bandIdx,
                        eqEnabled = eqEnabled,
                        onToggleEqEnabled = onToggleEqEnabled,
                        onEqBandChange = onEqBandChange,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val cx = size.width / 2f
                            val pad = (size.height * 0.16f).coerceIn(10f, 24f)
                            val h = (size.height - pad * 2f).coerceAtLeast(10f)
                            val norm = ((lvl + 1f) / 2f).coerceIn(0f, 1f)
                            val ty = pad + (1f - norm) * h
                            val tw = (size.width * 0.14f).coerceIn(5f, 11f)

                            // Recessed empty vertical slot + 0dB center reference tick
                            val midY = pad + h * 0.5f
                            drawLine(borderCol.copy(alpha = 0.45f), Offset(cx - tw * 1.45f, midY), Offset(cx + tw * 1.45f, midY), strokeWidth = 1.6f)
                            drawLine(if (isLight) borderCol.copy(alpha = 0.25f) else Color.Black.copy(alpha = 0.65f), Offset(cx, pad), Offset(cx, pad + h), strokeWidth = tw + 3f, cap = StrokeCap.Round)
                            drawLine(borderCol.copy(alpha = 0.38f), Offset(cx, pad), Offset(cx, pad + h), strokeWidth = tw, cap = StrokeCap.Round)
                            // Active level fill
                            drawLine(Brush.verticalGradient(listOf(primary, secondary)), Offset(cx, ty), Offset(cx, pad + h), strokeWidth = tw, cap = StrokeCap.Round)

                            // Vector EQ Thumb
                            val thumbSz = (size.width * 0.66f).coerceAtMost(size.height * 0.42f)
                            when (thumbStyle) {
                                "PAW" -> drawVectorPaw(Offset(cx, ty), thumbSz, primary, Color.White)
                                "FADER_CAP" -> {
                                    val cw = thumbSz * 0.95f
                                    val ch = thumbSz * 0.52f
                                    drawRoundRect(
                                        brush = Brush.verticalGradient(listOf(Color(0xFFE2E8F5), Color(0xFF7B859A))),
                                        topLeft = Offset(cx - cw / 2f, ty - ch / 2f),
                                        size = Size(cw, ch),
                                        cornerRadius = CornerRadius(6f, 6f)
                                    )
                                    drawLine(primary, Offset(cx - cw * 0.36f, ty), Offset(cx + cw * 0.36f, ty), strokeWidth = 3f, cap = StrokeCap.Round)
                                }
                                else -> {
                                    drawCircle(primary, thumbSz * 0.44f, Offset(cx, ty))
                                    drawCircle(Color.White, thumbSz * 0.20f, Offset(cx, ty))
                                }
                            }
                        }
                    }
                    Text(
                        text = labels.getOrElse(posIdx) { "" },
                        color = textSecondary,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 8.sp,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun BpQueueSection(
    modifier: Modifier,
    title: String,
    indexedTracks: List<Pair<Int, Track>>,
    currentIndex: Int,
    selectedIndex: Int,
    playlistListState: LazyListState,
    shellTop: Color,
    screenBg: Color,
    borderCol: Color,
    primary: Color,
    textPrimary: Color,
    textSecondary: Color,
    isLight: Boolean,
    onSelectTrack: (Int) -> Unit,
    onPlayTrack: (Int) -> Unit,
    onToggleFavorite: (Track) -> Unit,
    onAddFiles: () -> Unit,
    onOpenDeviceScanner: () -> Unit,
    onOpenUrlDialog: () -> Unit,
    onOpenPlaylistDialog: () -> Unit
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (isLight) Color.White.copy(alpha = 0.80f) else screenBg.copy(alpha = 0.78f))
            .border(1.5.dp, borderCol.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("$title (${indexedTracks.size})", color = textSecondary, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 8.5.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("+FILES", color = primary, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.ExtraBold, fontSize = 8.5.sp, modifier = Modifier.clickable { onAddFiles() })
                Text("SCAN", color = textSecondary, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 8.5.sp, modifier = Modifier.clickable { onOpenDeviceScanner() })
                Text("URL", color = textSecondary, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 8.5.sp, modifier = Modifier.clickable { onOpenUrlDialog() })
                Text("LISTS", color = textSecondary, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 8.5.sp, modifier = Modifier.clickable { onOpenPlaylistDialog() })
            }
        }
        LazyColumn(state = playlistListState, modifier = Modifier.fillMaxWidth().weight(1f)) {
            items(indexedTracks, key = { it.second.sha256 + "_" + it.first }) { (idx, tr) ->
                val isCur = idx == currentIndex
                val isSel = idx == selectedIndex
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (isCur) primary.copy(alpha = 0.22f) else if (isSel) borderCol.copy(alpha = 0.14f) else Color.Transparent)
                        .clickable {
                            onSelectTrack(idx)
                            onPlayTrack(idx)
                        }
                        .padding(horizontal = 6.dp, vertical = 3.5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("%02d.".format(idx + 1), color = if (isCur) primary else textSecondary, fontFamily = FontFamily.Monospace, fontSize = 9.sp, modifier = Modifier.width(24.dp))
                    Text(tr.title, color = textPrimary, fontWeight = if (isCur) FontWeight.Bold else FontWeight.Normal, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    Text(
                        text = if (tr.isFavorite) "♥" else "♡",
                        color = if (tr.isFavorite) primary else textSecondary.copy(alpha = 0.6f),
                        fontSize = 10.sp,
                        modifier = Modifier.padding(horizontal = 5.dp).clickable { onToggleFavorite(tr) }
                    )
                    Text(if (tr.isStream) "LIVE" else formatBpTime(tr.durationMs), color = if (isCur) primary else textSecondary, fontFamily = FontFamily.Monospace, fontSize = 8.5.sp)
                }
            }
        }
    }
}

// --- Native Resolution-Independent Vector Primitives ---

private fun DrawScope.drawVectorHeart(center: Offset, sz: Float, fill: Color, highlight: Color) {
    val w = sz * 0.52f
    val h = sz * 0.48f
    val path = Path().apply {
        moveTo(center.x, center.y + h)
        cubicTo(center.x - w * 1.4f, center.y + h * 0.1f, center.x - w * 0.9f, center.y - h * 1.15f, center.x, center.y - h * 0.28f)
        cubicTo(center.x + w * 0.9f, center.y - h * 1.15f, center.x + w * 1.4f, center.y + h * 0.1f, center.x, center.y + h)
        close()
    }
    drawPath(path, fill)
    drawPath(path, highlight.copy(alpha = 0.75f), style = Stroke(1.8f))
    drawCircle(highlight.copy(alpha = 0.55f), sz * 0.10f, Offset(center.x - w * 0.36f, center.y - h * 0.22f))
}

private fun DrawScope.drawVectorBow(center: Offset, sz: Float, primary: Color, secondary: Color) {
    val w = sz * 0.78f
    val h = sz * 0.42f
    val leftLoop = Path().apply {
        moveTo(center.x, center.y)
        cubicTo(center.x - w * 0.55f, center.y - h * 1.1f, center.x - w * 1.15f, center.y - h * 0.7f, center.x - w * 0.95f, center.y)
        cubicTo(center.x - w * 1.15f, center.y + h * 0.7f, center.x - w * 0.55f, center.y + h * 1.1f, center.x, center.y)
        close()
    }
    val rightLoop = Path().apply {
        moveTo(center.x, center.y)
        cubicTo(center.x + w * 0.55f, center.y - h * 1.1f, center.x + w * 1.15f, center.y - h * 0.7f, center.x + w * 0.95f, center.y)
        cubicTo(center.x + w * 1.15f, center.y + h * 0.7f, center.x + w * 0.55f, center.y + h * 1.1f, center.x, center.y)
        close()
    }
    drawPath(leftLoop, Brush.verticalGradient(listOf(secondary, primary)))
    drawPath(rightLoop, Brush.verticalGradient(listOf(secondary, primary)))
    drawPath(leftLoop, Color.White.copy(alpha = 0.65f), style = Stroke(1.4f))
    drawPath(rightLoop, Color.White.copy(alpha = 0.65f), style = Stroke(1.4f))
    drawCircle(primary, sz * 0.22f, center)
    drawCircle(Color.White.copy(alpha = 0.8f), sz * 0.22f, center, style = Stroke(1.4f))
}

private fun DrawScope.drawVectorPaw(center: Offset, sz: Float, primary: Color, bg: Color) {
    val r = sz * 0.48f
    // Outer soft white cushion + pink border
    drawCircle(bg, r, center)
    drawCircle(primary, r, center, style = Stroke(2.2f))
    // Main palm pad
    drawOval(
        color = primary.copy(alpha = 0.82f),
        topLeft = Offset(center.x - r * 0.44f, center.y - r * 0.08f),
        size = Size(r * 0.88f, r * 0.62f)
    )
    // 4 cute toe beans
    val toes = listOf(
        Offset(-0.46f, -0.26f),
        Offset(-0.18f, -0.46f),
        Offset(0.18f, -0.46f),
        Offset(0.46f, -0.26f)
    )
    toes.forEach { (dx, dy) ->
        drawCircle(primary.copy(alpha = 0.85f), r * 0.17f, Offset(center.x + dx * r, center.y + dy * r))
    }
}
