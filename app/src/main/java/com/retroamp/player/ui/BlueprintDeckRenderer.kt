package com.retroamp.player.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.retroamp.player.data.DeckBlueprintSpec
import com.retroamp.player.data.InstalledRemotePack
import com.retroamp.player.data.Track
import com.retroamp.player.data.toComposeColor
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

private fun formatBpTime(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    return "%02d:%02d".format(totalSec / 60L, totalSec % 60L)
}

/**
 * BLUEPRINT_V2 High-Craft Procedural Hardware Deck Renderer.
 * Renders sculpted 3D bezels, riveted armor plates, classic Win95 chrome, backlit analog VU meters,
 * stereo LED peak strips, 8 concept-faithful live visualizers, crisp vector transport icons,
 * rotary output knobs, and graduated EQ fader banks—100% native Compose & Canvas with zero static ghosts.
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
    eqPresetName: String = "FLAT",
    playbackSpeed: Float = 1.0f,
    onCycleEqPreset: (() -> Unit)? = null,
    onSelectSpeed: ((Float) -> Unit)? = null,
    onOpenFullscreenVis: () -> Unit,
    onOpenPrefs: () -> Unit,
    onToggleChat: () -> Unit,
    onAddFiles: () -> Unit,
    onOpenDeviceScanner: () -> Unit,
    onOpenUrlDialog: () -> Unit,
    onOpenPlaylistDialog: () -> Unit,
    onCloseApp: () -> Unit
) {
    if (blueprint.chassisStyle == "WARP_CORE_ENGINEERING") {
        WarpCoreEngineeringDeck(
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
            eqPresetName = eqPresetName,
            eqBandLevels = eqBandLevels,
            liveBands = liveBands,
            animPhase = animPhase,
            playbackSpeed = playbackSpeed,
            activeLyric = activeLyric,
            readyUpdateTag = readyUpdateTag,
            showToolsDock = showToolsDock,
            showChat = showChat,
            communityEnabled = communityEnabled,
            inlineToolsDock = inlineToolsDock,
            playlistListState = playlistListState,
            onToggleToolsDock = onToggleToolsDock,
            onInstallReadyUpdate = onInstallReadyUpdate,
            onSelectTrack = onSelectTrack,
            onPlayTrack = onPlayTrack,
            onToggleFavorite = onToggleFavorite,
            onPrev = onPrev,
            onPlayPause = onPlayPause,
            onStop = onStop,
            onNext = onNext,
            onSeekMs = onSeek,
            onVolumeChange = onVolumeChange,
            onToggleMute = onToggleMute,
            onToggleShuffle = onToggleShuffle,
            onToggleRepeat = onToggleRepeat,
            onToggleEqEnabled = onToggleEqEnabled,
            onCycleEqPreset = onCycleEqPreset,
            onEqBandChange = onEqBandChange,
            onSelectSpeed = onSelectSpeed,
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
    if (blueprint.chassisStyle == "KEROPPI_POND") {
        KeroppiStudioDeck(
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
            activeLyric = activeLyric,
            readyUpdateTag = readyUpdateTag,
            showToolsDock = showToolsDock,
            showChat = showChat,
            communityEnabled = communityEnabled,
            inlineToolsDock = inlineToolsDock,
            playlistListState = playlistListState,
            onToggleToolsDock = onToggleToolsDock,
            onInstallReadyUpdate = onInstallReadyUpdate,
            onSelectTrack = onSelectTrack,
            onPlayTrack = onPlayTrack,
            onToggleFavorite = onToggleFavorite,
            onPrev = onPrev,
            onPlayPause = onPlayPause,
            onNext = onNext,
            onSeekMs = onSeek,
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
        return
    }
    if (blueprint.chassisStyle == "HELLO_KITTY_STUDIO") {
        HelloKittyStudioDeck(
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
            activeLyric = activeLyric,
            readyUpdateTag = readyUpdateTag,
            showToolsDock = showToolsDock,
            showChat = showChat,
            communityEnabled = communityEnabled,
            inlineToolsDock = inlineToolsDock,
            playlistListState = playlistListState,
            onToggleToolsDock = onToggleToolsDock,
            onInstallReadyUpdate = onInstallReadyUpdate,
            onSelectTrack = onSelectTrack,
            onPlayTrack = onPlayTrack,
            onToggleFavorite = onToggleFavorite,
            onPrev = onPrev,
            onPlayPause = onPlayPause,
            onNext = onNext,
            onSeekMs = onSeek,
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
        return
    }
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
    val isWin95 = blueprint.chassisStyle == "WIN95_CHROME"
    val chassisRadius = if (isWin95) 3.dp else blueprint.cornerRadiusDp.dp
    val chassisShape = RoundedCornerShape(chassisRadius)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(shellTop, shellMid, shellBottom)))
            .systemBarsPadding()
            .padding(horizontal = 8.dp, vertical = 5.dp)
    ) {
        // High-craft procedural surface texture & atmospheric motif
        val resolvedTexture = when {
            blueprint.textureOverlay != "NONE" -> blueprint.textureOverlay
            blueprint.surfaceFinish == "BRUSHED_METAL" -> "BRUSHED_METAL"
            blueprint.surfaceFinish == "GLOSSY_ACRYLIC" -> "ACRYLIC_GLOSS"
            blueprint.surfaceFinish == "CRT_PLASTIC" -> "CRT_SCANLINES"
            else -> "NONE"
        }
        DeckSurfaceTextureOverlay(
            textureOverlay = resolvedTexture,
            isLight = isLight,
            primary = primary,
            secondary = secondary,
            animPhase = animPhase
        )

        // Sculpted 3D Hardware Chassis Container
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(chassisShape)
                .background(Brush.verticalGradient(listOf(shellTop, shellMid, shellBottom)))
        ) {
            // Hardware chassis bevels, corner bolts, chrome rails, or Win95 outset frame
            BpChassisFrameOverlay(
                chassisStyle = blueprint.chassisStyle,
                cornerRadiusDp = if (isWin95) 3f else blueprint.cornerRadiusDp,
                borderCol = borderCol,
                primary = primary,
                secondary = secondary,
                isLight = isLight,
                glowIntensity = blueprint.glowIntensity
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = if (blueprint.chassisStyle == "INDUSTRIAL_RIVET" || blueprint.chassisStyle == "CHROME_OUTRUN") 13.dp else 10.dp, vertical = 7.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Top Utility Bar (always crisp & consistent)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                        BpSystemPill("☰", screenBg, borderCol, Color.White, isWin95, onOpenPrefs)
                        BpSystemPill(if (showToolsDock) "⚡" else "⚙", if (showToolsDock) primary else screenBg, borderCol, Color.White, isWin95, onToggleToolsDock)
                        if (!readyUpdateTag.isNullOrBlank()) {
                            BpSystemPill("↑", primary, Color.White, Color.White, isWin95, onInstallReadyUpdate)
                        }
                    }
                    Text(
                        text = pack.spec.shortLabel,
                        color = textSecondary,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.sp,
                        letterSpacing = 1.sp,
                        maxLines = 1
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (communityEnabled) {
                            BpSystemPill("💬", if (showChat) primary else screenBg, borderCol, Color.White, isWin95, onToggleChat)
                        }
                        BpSystemPill("✕", screenBg, borderCol, Color.White, isWin95, onCloseApp)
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
                            subtitle = blueprint.subtitle,
                            topAccent = blueprint.topAccent,
                            ledCount = blueprint.ledStripCount,
                            ledStyle = blueprint.ledStyle,
                            isPlaying = isPlaying,
                            bassEnergy = bassEnergy,
                            animPhase = animPhase,
                            primary = primary,
                            secondary = secondary,
                            borderCol = borderCol,
                            shellTop = shellTop,
                            screenBg = screenBg,
                            textPrimary = textPrimary,
                            textSecondary = textSecondary,
                            isLight = isLight
                        )

                        "LED_VU_STRIP" -> BpLedVuStripSection(
                            vuLeft = vuLeft,
                            vuRight = vuRight,
                            isPlaying = isPlaying,
                            eqEnabled = eqEnabled,
                            isStream = activeTrack?.isStream == true,
                            screenBg = screenBg,
                            borderCol = borderCol,
                            primary = primary,
                            secondary = secondary,
                            isWin95 = isWin95
                        )

                        "DUAL_VU" -> BpDualVuSection(
                            vuLeft = vuLeft,
                            vuRight = vuRight,
                            chassisStyle = blueprint.chassisStyle,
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
                            eqEnabled = eqEnabled,
                            shuffleEnabled = shuffleEnabled,
                            repeatOneEnabled = repeatOneEnabled,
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
                            buttons = sec.buttons.ifEmpty { listOf("SHUFFLE", "PREV", "PLAY", "STOP", "NEXT", "REPEAT") },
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

                        "VOLUME_BAR" -> BpVolumeSection(
                            volume = volume,
                            volumeStyle = blueprint.volumeStyle,
                            volThumb = blueprint.volThumb,
                            isLight = isLight,
                            primary = primary,
                            secondary = secondary,
                            screenBg = screenBg,
                            borderCol = borderCol,
                            textPrimary = textPrimary,
                            textSecondary = textSecondary,
                            onVolumeChange = onVolumeChange,
                            onToggleMute = onToggleMute
                        )

                        "EQ_BANK" -> BpEqBankSection(
                            title = sec.title.ifBlank { "${sec.bandCount}-BAND EQ" },
                            bandCount = sec.bandCount,
                            thumbStyle = blueprint.eqThumb,
                            chassisStyle = blueprint.chassisStyle,
                            eqEnabled = eqEnabled,
                            eqBandLevels = eqBandLevels,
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
                            chassisStyle = blueprint.chassisStyle,
                            indexedTracks = indexedTracks,
                            currentIndex = currentIndex,
                            selectedIndex = selectedIndex,
                            isPlaying = isPlaying,
                            animPhase = animPhase,
                            playlistListState = playlistListState,
                            screenBg = screenBg,
                            borderCol = borderCol,
                            primary = primary,
                            secondary = secondary,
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
}

@Composable
private fun BpChassisFrameOverlay(
    chassisStyle: String,
    cornerRadiusDp: Float,
    borderCol: Color,
    primary: Color,
    secondary: Color,
    isLight: Boolean,
    glowIntensity: Float
) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val r = cornerRadiusDp * density
        when (chassisStyle) {
            "WIN95_CHROME" -> {
                // Authentic Win95 3D outset window bevel
                val w = size.width
                val h = size.height
                drawLine(Color.White, Offset(0f, 1f), Offset(w, 1f), 2.5f)
                drawLine(Color.White, Offset(1f, 0f), Offset(1f, h), 2.5f)
                drawLine(Color(0xFFDFDFDF), Offset(2.5f, 3.5f), Offset(w - 2.5f, 3.5f), 1.5f)
                drawLine(Color(0xFF808080), Offset(2f, h - 3f), Offset(w - 2f, h - 3f), 2f)
                drawLine(Color(0xFF808080), Offset(w - 3f, 2f), Offset(w - 3f, h - 2f), 2f)
                drawLine(Color.Black, Offset(0f, h - 1f), Offset(w, h - 1f), 2f)
                drawLine(Color.Black, Offset(w - 1f, 0f), Offset(w - 1f, h), 2f)
            }
            "INDUSTRIAL_RIVET" -> {
                // Armored double bevel + corner hex bolts + side recessed ribs
                drawRoundRect(
                    color = borderCol.copy(alpha = 0.85f),
                    cornerRadius = CornerRadius(r, r),
                    style = Stroke(width = 3.5f)
                )
                drawRoundRect(
                    color = Color.Black.copy(alpha = 0.55f),
                    topLeft = Offset(4f, 4f),
                    size = Size(size.width - 8f, size.height - 8f),
                    cornerRadius = CornerRadius((r - 3f).coerceAtLeast(2f), (r - 3f).coerceAtLeast(2f)),
                    style = Stroke(width = 2f)
                )
                val inset = 11f * density
                val bolts = listOf(
                    Offset(inset, inset),
                    Offset(size.width - inset, inset),
                    Offset(inset, size.height - inset),
                    Offset(size.width - inset, size.height - inset)
                )
                bolts.forEach { b ->
                    drawCircle(Color(0xFF1A1E20), 4.5f * density, b)
                    drawCircle(borderCol.copy(alpha = 0.9f), 3.4f * density, b)
                    drawLine(Color(0xFF121517), Offset(b.x - 2f * density, b.y - 1f * density), Offset(b.x + 2f * density, b.y + 1f * density), 1.4f * density)
                }
            }
            "CHROME_OUTRUN" -> {
                // Brushed chrome vertical side rails + neon inner edge
                val railW = 6f * density
                drawRect(
                    brush = Brush.horizontalGradient(listOf(Color(0xFF454A5C), Color(0xFFDDE3F2), Color(0xFF5D647A))),
                    topLeft = Offset(0f, 0f),
                    size = Size(railW, size.height)
                )
                drawRect(
                    brush = Brush.horizontalGradient(listOf(Color(0xFF5D647A), Color(0xFFDDE3F2), Color(0xFF454A5C))),
                    topLeft = Offset(size.width - railW, 0f),
                    size = Size(railW, size.height)
                )
                drawRoundRect(
                    brush = Brush.verticalGradient(listOf(secondary.copy(alpha = 0.7f * glowIntensity), primary.copy(alpha = 0.7f * glowIntensity))),
                    topLeft = Offset(railW, 1.5f),
                    size = Size(size.width - railW * 2f, size.height - 3f),
                    cornerRadius = CornerRadius(r * 0.6f, r * 0.6f),
                    style = Stroke(width = 2f)
                )
            }
            "KAWAII_CLOUD", "CELESTIAL_NIGHT" -> {
                // Soft luminous double-bevel rim
                drawRoundRect(
                    brush = Brush.verticalGradient(listOf(Color.White.copy(alpha = if (isLight) 0.9f else 0.35f), borderCol.copy(alpha = 0.8f))),
                    cornerRadius = CornerRadius(r, r),
                    style = Stroke(width = 3.5f)
                )
                drawRoundRect(
                    color = primary.copy(alpha = 0.25f * glowIntensity),
                    topLeft = Offset(4f, 4f),
                    size = Size(size.width - 8f, size.height - 8f),
                    cornerRadius = CornerRadius((r - 3f).coerceAtLeast(4f), (r - 3f).coerceAtLeast(4f)),
                    style = Stroke(width = 1.8f)
                )
            }
            "WARM_CAFE" -> {
                // Espresso wood bevel + warm brass inner hairline
                drawRoundRect(
                    color = borderCol.copy(alpha = 0.85f),
                    cornerRadius = CornerRadius(r, r),
                    style = Stroke(width = 3.5f)
                )
                drawRoundRect(
                    color = secondary.copy(alpha = 0.35f),
                    topLeft = Offset(5f, 5f),
                    size = Size(size.width - 10f, size.height - 10f),
                    cornerRadius = CornerRadius((r - 4f).coerceAtLeast(4f), (r - 4f).coerceAtLeast(4f)),
                    style = Stroke(width = 1.2f)
                )
            }
            else -> {
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = if (isLight) 0.75f else 0.25f),
                            borderCol.copy(alpha = 0.78f),
                            Color.Black.copy(alpha = 0.35f)
                        )
                    ),
                    cornerRadius = CornerRadius(r, r),
                    style = Stroke(width = 3f)
                )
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
    isWin95: Boolean,
    onClick: () -> Unit
) {
    val view = LocalView.current
    val shape = if (isWin95) RoundedCornerShape(2.dp) else CircleShape
    Box(
        modifier = Modifier
            .size(26.dp)
            .clip(shape)
            .background(if (isWin95) Color(0xFFC0C0C0) else bg.copy(alpha = 0.82f))
            .border(1.dp, if (isWin95) Color(0xFF404040) else border.copy(alpha = 0.8f), shape)
            .clickable {
                UltraAmpHaptics.tap(view)
                onClick()
            },
        contentAlignment = Alignment.Center
    ) {
        Text(glyph, color = if (isWin95) Color.Black else fg, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun BpHeaderCrestSection(
    title: String,
    subtitle: String,
    topAccent: String,
    ledCount: Int,
    ledStyle: String,
    isPlaying: Boolean,
    bassEnergy: Float,
    animPhase: Float,
    primary: Color,
    secondary: Color,
    borderCol: Color,
    shellTop: Color,
    screenBg: Color,
    textPrimary: Color,
    textSecondary: Color,
    isLight: Boolean
) {
    if (topAccent == "WIN95_TITLEBAR") {
        // Classic Windows 95 gradient titlebar + menu strip
        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.horizontalGradient(listOf(Color(0xFF000080), Color(0xFF1084D0))))
                    .padding(horizontal = 6.dp, vertical = 3.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (title.endsWith(".EXE", ignoreCase = true)) title else "$title.EXE",
                    color = Color.White,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 11.sp,
                    letterSpacing = 0.8.sp
                )
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    listOf("_", "□", "×").forEach { btn ->
                        Box(
                            modifier = Modifier
                                .size(15.dp)
                                .background(Color(0xFFC0C0C0))
                                .border(1.dp, Color(0xFF404040)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(btn, color = Color.Black, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            Text(
                text = subtitle.ifBlank { "File   Play   View   Options   Equalizer   Help" },
                color = Color.Black,
                fontFamily = FontFamily.SansSerif,
                fontSize = 9.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }
        return
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            when (topAccent) {
                "KITTY_EARS_BOW" -> {
                    Canvas(modifier = Modifier.fillMaxWidth(0.76f).height(32.dp)) {
                        val earW = size.width * 0.16f
                        val earH = size.height * 0.88f
                        listOf(size.width * 0.12f, size.width * 0.88f).forEachIndexed { idx, cx ->
                            val sign = if (idx == 0) -1f else 1f
                            val outer = Path().apply {
                                moveTo(cx - earW * 0.55f, size.height)
                                quadraticBezierTo(cx + sign * earW * 0.12f, size.height - earH * 1.15f, cx + earW * 0.55f, size.height)
                                close()
                            }
                            drawPath(outer, Brush.verticalGradient(listOf(Color.White, shellTop)))
                            drawPath(outer, borderCol, style = Stroke(2.2f))
                            val inner = Path().apply {
                                moveTo(cx - earW * 0.30f, size.height * 0.92f)
                                quadraticBezierTo(cx + sign * earW * 0.08f, size.height - earH * 0.72f, cx + earW * 0.30f, size.height * 0.92f)
                                close()
                            }
                            drawPath(inner, Brush.verticalGradient(listOf(primary.copy(alpha = 0.65f), secondary.copy(alpha = 0.85f))))
                        }
                        drawVectorBow(Offset(size.width / 2f, size.height * 0.25f), size.height * 0.95f, primary, secondary)
                    }
                }
                "CLOUD_DREAM" -> {
                    Canvas(modifier = Modifier.fillMaxWidth(0.88f).height(28.dp)) {
                        drawVectorCloud(Offset(size.width * 0.10f, size.height * 0.55f), 26f, Color.White, borderCol)
                        drawVectorCloud(Offset(size.width * 0.90f, size.height * 0.55f), 26f, Color.White, borderCol)
                        drawVectorStar(Offset(size.width * 0.19f, size.height * 0.25f), 10f, secondary, Color.White)
                        drawVectorStar(Offset(size.width * 0.81f, size.height * 0.25f), 10f, primary, Color.White)
                    }
                }
                "CELESTIAL_MOON" -> {
                    Canvas(modifier = Modifier.fillMaxWidth(0.88f).height(28.dp)) {
                        drawVectorMoon(Offset(size.width * 0.10f, size.height * 0.5f), 18f, secondary)
                        drawVectorStar(Offset(size.width * 0.88f, size.height * 0.42f), 13f, secondary, Color.White)
                        drawVectorStar(Offset(size.width * 0.19f, size.height * 0.26f), 8f, primary, Color.White)
                    }
                }
                "RIVETED_PLATE" -> {
                    Canvas(modifier = Modifier.fillMaxWidth(0.92f).height(26.dp)) {
                        val pulse = 0.65f + 0.35f * sin(animPhase * 2.5f)
                        // Flanking glowing power status LEDs
                        listOf(10f, size.width - 10f).forEach { lx ->
                            drawCircle(primary.copy(alpha = 0.35f * pulse), 9f, Offset(lx, size.height / 2f))
                            drawCircle(primary, 4.2f, Offset(lx, size.height / 2f))
                        }
                    }
                }
                "RACK_EARS" -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        repeat(2) {
                            Canvas(modifier = Modifier.size(16.dp)) {
                                drawCircle(Color(0xFF1A1D22), size.minDimension * 0.48f, center)
                                drawCircle(borderCol, size.minDimension * 0.38f, center)
                                drawLine(Color(0xFF111318), Offset(center.x - 4f, center.y - 2f), Offset(center.x + 4f, center.y + 2f), 1.6f)
                            }
                        }
                    }
                }
                "VINTAGE_VENT" -> {
                    Canvas(modifier = Modifier.fillMaxWidth(0.92f).height(20.dp)) {
                        listOf(0.05f..0.24f, 0.76f..0.95f).forEach { rng ->
                            for (row in 0..2) {
                                val y = size.height * (0.25f + row * 0.25f)
                                drawLine(
                                    borderCol.copy(alpha = 0.55f),
                                    Offset(size.width * rng.start, y),
                                    Offset(size.width * rng.endInclusive, y),
                                    strokeWidth = 2.4f,
                                    cap = StrokeCap.Round
                                )
                            }
                        }
                    }
                }
            }

            // Sculpted Title Nameplate
            val plateShape = RoundedCornerShape(if (topAccent == "RIVETED_PLATE") 6.dp else 14.dp)
            Box(
                modifier = Modifier
                    .clip(plateShape)
                    .background(
                        when (topAccent) {
                            "CHROME_MARQUEE" -> Brush.verticalGradient(listOf(screenBg.copy(alpha = 0.9f), primary.copy(alpha = 0.25f), screenBg))
                            "RIVETED_PLATE" -> Brush.verticalGradient(listOf(Color(0xFF2D3130), Color(0xFF191C1B)))
                            else -> Brush.verticalGradient(
                                listOf(
                                    if (isLight) Color.White.copy(alpha = 0.92f) else screenBg.copy(alpha = 0.72f),
                                    if (isLight) shellTop.copy(alpha = 0.85f) else Color.Black.copy(alpha = 0.45f)
                                )
                            )
                        }
                    )
                    .border(1.6.dp, if (topAccent == "CHROME_MARQUEE") secondary.copy(alpha = 0.85f) else borderCol, plateShape)
                    .padding(horizontal = 16.dp, vertical = 3.5.dp)
            ) {
                Text(
                    text = title,
                    color = primary,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 13.sp,
                    letterSpacing = 1.6.sp
                )
            }
        }

        if (subtitle.isNotBlank()) {
            Text(
                text = subtitle,
                color = textSecondary,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.SemiBold,
                fontSize = 7.8.sp,
                letterSpacing = 0.9.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (ledCount > 0) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val count = ledCount.coerceAtMost(6)
                val lit = if (isPlaying) ((bassEnergy * count).toInt().coerceIn(1, count)) else 1
                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    repeat(count) { i ->
                        val on = i < lit
                        Text(
                            text = when (ledStyle) {
                                "HEARTS" -> "♥"
                                "STARS" -> "✦"
                                "BARS" -> "▪"
                                else -> "●"
                            },
                            color = if (on) primary else borderCol.copy(alpha = 0.30f),
                            fontSize = 8.5.sp
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    repeat(count) { i ->
                        val on = (count - 1 - i) < lit
                        Text(
                            text = when (ledStyle) {
                                "HEARTS" -> "♥"
                                "STARS" -> "✦"
                                "BARS" -> "▪"
                                else -> "●"
                            },
                            color = if (on) secondary else borderCol.copy(alpha = 0.30f),
                            fontSize = 8.5.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BpLedVuStripSection(
    vuLeft: Float,
    vuRight: Float,
    isPlaying: Boolean,
    eqEnabled: Boolean,
    isStream: Boolean,
    screenBg: Color,
    borderCol: Color,
    primary: Color,
    secondary: Color,
    isWin95: Boolean
) {
    val shape = RoundedCornerShape(if (isWin95) 2.dp else 7.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(34.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Dual L/R Segmented LED Peak Meter
        Box(
            modifier = Modifier
                .weight(1.45f)
                .fillMaxHeight()
                .clip(shape)
                .background(screenBg)
                .border(1.2.dp, borderCol.copy(alpha = 0.72f), shape)
                .padding(horizontal = 6.dp, vertical = 4.dp)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val segs = 16
                val labelW = 14f * density
                val availW = (size.width - labelW).coerceAtLeast(40f)
                val gap = 2.5f
                val sw = ((availW - gap * (segs - 1)) / segs).coerceAtLeast(2f)
                val rowH = size.height * 0.28f

                listOf(vuLeft to size.height * 0.08f, vuRight to size.height * 0.64f).forEach { (lvl, y) ->
                    val lit = if (isPlaying) (lvl.coerceIn(0f, 1f) * segs).toInt().coerceIn(1, segs) else 1
                    for (i in 0 until segs) {
                        val frac = i.toFloat() / segs
                        val baseCol = when {
                            frac >= 0.82f -> Color(0xFFFF3860)
                            frac >= 0.62f -> primary
                            else -> secondary
                        }
                        val col = if (i < lit) baseCol else baseCol.copy(alpha = 0.16f)
                        drawRoundRect(
                            color = col,
                            topLeft = Offset(labelW + i * (sw + gap), y),
                            size = Size(sw, rowH),
                            cornerRadius = CornerRadius(1.5f, 1.5f)
                        )
                    }
                }
            }
            Column(
                modifier = Modifier.align(Alignment.CenterStart).fillMaxHeight(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Text("L", color = secondary, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 7.5.sp)
                Text("R", color = primary, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 7.5.sp)
            }
        }

        // Live Audio Telemetry Box
        Column(
            modifier = Modifier
                .weight(0.95f)
                .fillMaxHeight()
                .clip(shape)
                .background(screenBg)
                .border(1.2.dp, borderCol.copy(alpha = 0.72f), shape)
                .padding(horizontal = 6.dp, vertical = 3.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = if (isStream) "LIVE STREAM" else "HI-FI • 44.1kHz",
                color = secondary,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 7.5.sp,
                maxLines = 1
            )
            Text(
                text = if (eqEnabled) "STEREO • EQ ON" else "STEREO • DIRECT",
                color = primary,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 7.sp,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun BpDualVuSection(
    vuLeft: Float,
    vuRight: Float,
    chassisStyle: String,
    screenBg: Color,
    borderCol: Color,
    primary: Color,
    secondary: Color,
    isLight: Boolean
) {
    val isWarmBacklit = chassisStyle == "WARM_CAFE" || isLight
    Row(
        modifier = Modifier.fillMaxWidth().height(66.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        listOf("CH-L" to vuLeft, "CH-R" to vuRight).forEach { (lbl, level) ->
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(9.dp))
                    .background(if (isWarmBacklit) Color(0xFFFFE5B4) else screenBg)
                    .border(2.dp, borderCol.copy(alpha = 0.85f), RoundedCornerShape(9.dp))
                    .padding(3.dp)
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    // Warm incandescent or studio backlit radial glow
                    if (isWarmBacklit) {
                        drawRect(
                            brush = Brush.radialGradient(
                                colors = listOf(Color(0xFFFFF7DC), Color(0xFFF4C983), Color(0xFFC98B4B)),
                                center = Offset(size.width * 0.5f, size.height * 0.85f),
                                radius = size.width * 0.75f
                            )
                        )
                    } else {
                        drawRect(
                            brush = Brush.radialGradient(
                                colors = listOf(primary.copy(alpha = 0.18f), screenBg),
                                center = Offset(size.width * 0.5f, size.height * 0.9f),
                                radius = size.width * 0.72f
                            )
                        )
                    }

                    val cx = size.width / 2f
                    val cy = size.height * 1.08f
                    val r = size.height * 0.88f
                    val scaleInk = if (isWarmBacklit) Color(0xFF3E2618) else secondary.copy(alpha = 0.85f)
                    val overloadCol = Color(0xFFD93829)

                    // Curved dB arc
                    drawArc(
                        color = scaleInk.copy(alpha = 0.65f),
                        startAngle = -142f,
                        sweepAngle = 76f,
                        useCenter = false,
                        topLeft = Offset(cx - r * 0.86f, cy - r * 0.86f),
                        size = Size(r * 1.72f, r * 1.72f),
                        style = Stroke(width = 2.2f)
                    )
                    // Red +0..+3 dB overload arc
                    drawArc(
                        color = overloadCol,
                        startAngle = -66f,
                        sweepAngle = 28f,
                        useCenter = false,
                        topLeft = Offset(cx - r * 0.86f, cy - r * 0.86f),
                        size = Size(r * 1.72f, r * 1.72f),
                        style = Stroke(width = 3.2f)
                    )

                    // Major and minor graduation ticks
                    for (t in 0..16) {
                        val frac = t / 16f
                        val ang = (-142f + frac * 104f) * (PI.toFloat() / 180f)
                        val isMajor = t % 2 == 0
                        val tickCol = if (frac > 0.73f) overloadCol else scaleInk
                        val innerFrac = if (isMajor) 0.74f else 0.81f
                        drawLine(
                            tickCol,
                            Offset(cx + cos(ang) * (r * innerFrac), cy + sin(ang) * (r * innerFrac)),
                            Offset(cx + cos(ang) * (r * 0.94f), cy + sin(ang) * (r * 0.94f)),
                            strokeWidth = if (isMajor) 2.2f else 1.2f
                        )
                    }

                    // Needle drop shadow + crisp damped needle
                    val needleAng = (-142f + level.coerceIn(0f, 1f) * 104f) * (PI.toFloat() / 180f)
                    val tipX = cx + cos(needleAng) * (r * 0.92f)
                    val tipY = cy + sin(needleAng) * (r * 0.92f)
                    drawLine(
                        color = Color.Black.copy(alpha = 0.28f),
                        start = Offset(cx + 2f, cy + 2f),
                        end = Offset(tipX + 2f, tipY + 2f),
                        strokeWidth = 3f,
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = if (isWarmBacklit) Color(0xFF2B180E) else primary,
                        start = Offset(cx, cy),
                        end = Offset(tipX, tipY),
                        strokeWidth = 2.4f,
                        cap = StrokeCap.Round
                    )
                    // Metallic pivot hub
                    drawCircle(if (isWarmBacklit) Color(0xFF3E2618) else borderCol, 7f, Offset(cx, cy - 2f))
                    drawCircle(secondary, 3.2f, Offset(cx, cy - 2f))

                    // Glass top-left specular sheen
                    drawRect(
                        brush = Brush.linearGradient(
                            colors = listOf(Color.White.copy(alpha = if (isWarmBacklit) 0.28f else 0.14f), Color.Transparent),
                            start = Offset(0f, 0f),
                            end = Offset(size.width * 0.65f, size.height * 0.55f)
                        )
                    )
                }
                Text(
                    text = "VU",
                    color = if (isWarmBacklit) Color(0xFF4A2B18) else secondary,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 8.sp,
                    modifier = Modifier.align(Alignment.Center).padding(top = 6.dp)
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .clip(RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp))
                        .background(if (isWarmBacklit) Color(0xFF3A2316) else Color.Black.copy(alpha = 0.65f))
                        .padding(horizontal = 8.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = lbl,
                        color = if (isWarmBacklit) Color(0xFFFFE5B4) else Color.White,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 7.5.sp
                    )
                }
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
    eqEnabled: Boolean,
    shuffleEnabled: Boolean,
    repeatOneEnabled: Boolean,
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
    val isWarmCard = screenStyle == "WARM_CARD"
    val isWin95Lcd = screenStyle == "WIN95_LCD"
    val isOctagon = screenStyle == "OCTAGON_CRT"
    val radius = when (screenStyle) {
        "CRT_GLASS" -> 18.dp
        "WIN95_LCD" -> 2.dp
        "OCTAGON_CRT" -> 14.dp
        else -> 11.dp
    }
    val cardBg = if (isWarmCard) Color(0xFFFDF5E6) else screenBg
    val titleCol = if (isWarmCard) Color(0xFF2B180E) else Color.White
    val artistCol = if (isWarmCard) Color(0xFF7D5338) else secondary.copy(alpha = 0.9f)

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(radius))
            .background(cardBg)
            .border(
                width = if (isOctagon) 3.dp else 2.2.dp,
                color = if (isWin95Lcd) Color(0xFF808080) else borderCol.copy(alpha = 0.85f),
                shape = RoundedCornerShape(radius)
            )
    ) {
        // Optional octagonal corner rivets or recessed inner glow
        if (isOctagon) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val inset = 9f * density
                listOf(
                    Offset(inset, inset),
                    Offset(size.width - inset, inset),
                    Offset(inset, size.height - inset),
                    Offset(size.width - inset, size.height - inset)
                ).forEach { pt ->
                    drawCircle(borderCol.copy(alpha = 0.7f), 2.8f * density, pt)
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Telemetry Strip inside Screen
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val statusText = when {
                    activeTrack?.isStream == true -> "● LIVE STREAM"
                    isPlaying -> "● PLAYING • 44.1 kHz"
                    else -> "❚❚ STANDBY"
                }
                Text(
                    text = statusText,
                    color = if (isWarmCard) primary else secondary,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 8.sp,
                    letterSpacing = 0.7.sp
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (isWin95Lcd) {
                        BpMiniBadge(if (isPlaying) "PLAY" else "STOP", primary, Color.Black)
                        if (eqEnabled) BpMiniBadge("EQ", secondary, Color.Black)
                        if (shuffleEnabled) BpMiniBadge("SHUF", primary, Color.Black)
                        if (repeatOneEnabled) BpMiniBadge("LOOP", secondary, Color.Black)
                    } else {
                        BpMiniBadge(
                            text = if (eqEnabled) "EQ ON" else "HI-RES",
                            bg = primary.copy(alpha = if (isWarmCard) 0.16f else 0.22f),
                            fg = if (isWarmCard) primary else Color.White
                        )
                    }
                }
            }

            // Live Concept-Faithful Visualizer Canvas (tap for fullscreen!)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(vertical = 3.dp)
                    .clickable { onOpenFullscreenVis() }
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    // Draw visualizer mode
                    when (visStyle) {
                        "SYNTHWAVE_GRID" -> drawSynthwaveGridVis(liveBands, animPhase, isPlaying, primary, secondary)
                        "OSCILLOSCOPE_RADAR" -> drawOscilloscopeRadarVis(liveBands, animPhase, isPlaying, primary, secondary)
                        "WIREFRAME_3D" -> drawWireframe3dVis(liveBands, animPhase, isPlaying, primary, secondary)
                        "LED_MATRIX" -> drawLedMatrixVis(liveBands, isPlaying, primary, secondary)
                        "MIRROR_WAVE" -> drawMirrorWaveVis(liveBands, animPhase, isPlaying, primary, secondary, isWarmCard)
                        "BARS" -> drawSpectrumBarsVis(liveBands, primary, secondary)
                        else -> drawDualWaveVis(liveBands, animPhase, isPlaying, primary, secondary)
                    }

                    // CRT / Studio glass sheen & scanlines
                    if (screenStyle == "CRT_GLASS" || screenStyle == "STUDIO_GLASS" || screenStyle == "OCTAGON_CRT") {
                        var sy = 0f
                        while (sy < size.height) {
                            drawLine(Color.Black.copy(alpha = 0.14f), Offset(0f, sy), Offset(size.width, sy), 1f)
                            sy += 4f
                        }
                        drawRoundRect(
                            brush = Brush.linearGradient(
                                colors = listOf(Color.White.copy(alpha = 0.15f), Color.Transparent),
                                start = Offset(0f, 0f),
                                end = Offset(size.width * 0.55f, size.height * 0.55f)
                            ),
                            size = Size(size.width, size.height * 0.48f),
                            cornerRadius = CornerRadius(14f, 14f)
                        )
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
                            .background(Color(0xAA000000))
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }

            // Track Title + Artist + Live Favorite Heart
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = activeTrack?.title ?: "ULTRA-AMP DECK READY",
                        color = titleCol,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 11.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = activeTrack?.artist?.takeIf { it.isNotBlank() } ?: "Tap +FILES or SCAN to load tracks",
                        color = artistCol,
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
                            .background(if (isFav) primary.copy(alpha = 0.28f) else (if (isWarmCard) borderCol.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.10f)))
                            .border(1.dp, if (isFav) primary else borderCol.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
                            .clickable { activeTrack?.let { onToggleFavorite(it) } },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(if (isFav) "♥" else "♡", color = if (isFav) primary else titleCol, fontSize = 13.sp)
                    }
                }
            }

            if (showInlineSeek) {
                Spacer(Modifier.height(3.dp))
                BpHorizontalSlider(
                    value = progress,
                    thumbStyle = seekThumb,
                    primary = primary,
                    secondary = secondary,
                    trackBg = if (isWarmCard) borderCol.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.16f),
                    borderCol = borderCol,
                    leftLabel = if (activeTrack?.isStream == true) "LIVE" else formatBpTime(positionMs),
                    rightLabel = if (activeTrack?.isStream == true) "STREAM" else formatBpTime(durationMs),
                    textSecondary = if (isWarmCard) artistCol else Color.White.copy(alpha = 0.82f),
                    onValueChange = { f -> onSeek((f * durationMs).toLong()) }
                )
            }
        }
    }
}

@Composable
private fun BpMiniBadge(text: String, bg: Color, fg: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(3.dp))
            .background(bg)
            .padding(horizontal = 4.dp, vertical = 1.dp)
    ) {
        Text(
            text = text,
            color = fg,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 7.sp
        )
    }
}

// --- 7 Concept-Faithful Live Visualizers ---

private fun DrawScope.drawSynthwaveGridVis(
    liveBands: List<Float>,
    animPhase: Float,
    isPlaying: Boolean,
    primary: Color,
    secondary: Color
) {
    val horizonY = size.height * 0.52f
    val cx = size.width * 0.5f
    // Glowing striped retro sunset orb
    val sunR = size.height * 0.30f
    drawCircle(
        brush = Brush.verticalGradient(listOf(Color(0xFFFFE066), primary, Color(0xFF9B1B78))),
        radius = sunR,
        center = Offset(cx, horizonY - sunR * 0.35f)
    )
    // Horizontal retro sun slice cutouts
    for (s in 0..3) {
        val sy = horizonY - sunR * (0.12f + s * 0.16f)
        drawLine(Color(0xFF140826), Offset(cx - sunR, sy), Offset(cx + sunR, sy), strokeWidth = 2.2f + s * 0.6f)
    }
    // Perspective vanishing-point laser grid below horizon
    val gridLines = 10
    for (i in -gridLines..gridLines) {
        val topX = cx + i * (size.width * 0.045f)
        val botX = cx + i * (size.width * 0.17f)
        drawLine(secondary.copy(alpha = 0.42f), Offset(topX, horizonY), Offset(botX, size.height), strokeWidth = 1.3f)
    }
    val scroll = if (isPlaying) (animPhase * 0.35f) % 1f else 0f
    for (r in 0..5) {
        val t = ((r + scroll) / 6f).coerceIn(0f, 1f)
        val gy = horizonY + (t * t) * (size.height - horizonY)
        drawLine(primary.copy(alpha = 0.25f + t * 0.45f), Offset(0f, gy), Offset(size.width, gy), strokeWidth = 1.4f)
    }
    // Mirrored horizon spectrum bars
    val count = 24
    val bw = size.width / count
    for (i in 0 until count) {
        val bandIdx = (abs(i - count / 2) * 15 / (count / 2)).coerceIn(0, 15)
        val b = liveBands.getOrElse(bandIdx) { 0.08f }
        val bh = (size.height * 0.42f * b).coerceAtLeast(3f)
        val x = i * bw + 1.5f
        drawRect(
            brush = Brush.verticalGradient(listOf(secondary, primary)),
            topLeft = Offset(x, horizonY - bh),
            size = Size((bw - 3f).coerceAtLeast(2f), bh)
        )
    }
}

private fun DrawScope.drawOscilloscopeRadarVis(
    liveBands: List<Float>,
    animPhase: Float,
    isPlaying: Boolean,
    primary: Color,
    secondary: Color
) {
    val cx = size.width / 2f
    val cy = size.height / 2f
    val maxR = minOf(size.width, size.height) * 0.46f
    // Concentric polar radar reticle + crosshairs
    for (ring in 1..3) {
        drawCircle(primary.copy(alpha = 0.18f), maxR * (ring / 3f), Offset(cx, cy), style = Stroke(1.2f))
    }
    drawLine(primary.copy(alpha = 0.16f), Offset(0f, cy), Offset(size.width, cy), 1f)
    drawLine(primary.copy(alpha = 0.16f), Offset(cx, 0f), Offset(cx, size.height), 1f)

    // Triple-pass glowing phosphor oscilloscope wave
    val p1 = Path()
    val p2 = Path()
    val steps = 56
    for (i in 0..steps) {
        val t = i.toFloat() / steps
        val x = t * size.width
        val b = liveBands.getOrElse((t * 15).toInt().coerceIn(0, 15)) { 0.12f }
        val env = sin(t * PI.toFloat())
        val amp = if (isPlaying) 0.46f else 0.14f
        val y1 = cy + sin(t * 20f + animPhase * 1.4f) * (size.height * amp * b * env)
        val y2 = cy + sin(t * 12f - animPhase * 0.9f) * (size.height * amp * 0.65f * b * env)
        if (i == 0) {
            p1.moveTo(x, y1); p2.moveTo(x, y2)
        } else {
            p1.lineTo(x, y1); p2.lineTo(x, y2)
        }
    }
    drawPath(p1, primary.copy(alpha = 0.28f), style = Stroke(10f, cap = StrokeCap.Round))
    drawPath(p1, primary, style = Stroke(2.8f, cap = StrokeCap.Round))
    drawPath(p2, secondary.copy(alpha = 0.7f), style = Stroke(1.8f, cap = StrokeCap.Round))
}

private fun DrawScope.drawWireframe3dVis(
    liveBands: List<Float>,
    animPhase: Float,
    isPlaying: Boolean,
    primary: Color,
    secondary: Color
) {
    val rows = 6
    val cols = 20
    val baseTop = size.height * 0.25f
    val baseBot = size.height * 0.88f
    for (r in 0 until rows) {
        val depth = r.toFloat() / (rows - 1)
        val yBase = baseTop + depth * (baseBot - baseTop)
        val margin = (1f - depth) * size.width * 0.14f
        val path = Path()
        for (c in 0..cols) {
            val u = c.toFloat() / cols
            val x = margin + u * (size.width - margin * 2f)
            val b = liveBands.getOrElse((u * 15).toInt().coerceIn(0, 15)) { 0.1f }
            val env = sin(u * PI.toFloat())
            val wave = sin(u * 12f + animPhase + r * 0.85f) * (if (isPlaying) 1f else 0.3f)
            val y = yBase - abs(wave) * b * env * size.height * 0.44f
            if (c == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        val col = if (r % 2 == 0) primary.copy(alpha = 0.45f + depth * 0.5f) else secondary.copy(alpha = 0.4f + depth * 0.45f)
        drawPath(path, col, style = Stroke(1.8f + depth * 1.1f))
    }
}

private fun DrawScope.drawLedMatrixVis(
    liveBands: List<Float>,
    isPlaying: Boolean,
    primary: Color,
    secondary: Color
) {
    val cols = 18
    val rows = 10
    val gapX = 3.5f
    val gapY = 2.5f
    val bw = ((size.width - gapX * (cols - 1)) / cols).coerceAtLeast(3f)
    val bh = ((size.height * 0.88f - gapY * (rows - 1)) / rows).coerceAtLeast(2.5f)
    for (c in 0 until cols) {
        val b = liveBands.getOrElse((c * 15 / cols).coerceIn(0, 15)) { 0.08f }
        val litRows = if (isPlaying) (b * rows).toInt().coerceIn(1, rows) else 1
        val x = c * (bw + gapX)
        for (r in 0 until rows) {
            val y = size.height * 0.90f - (r + 1) * (bh + gapY)
            val frac = r.toFloat() / rows
            val segCol = if (frac > 0.7f) primary else secondary
            if (r < litRows) {
                drawRoundRect(
                    color = segCol.copy(alpha = 0.85f + frac * 0.15f),
                    topLeft = Offset(x, y),
                    size = Size(bw, bh),
                    cornerRadius = CornerRadius(2f, 2f)
                )
            } else if (r == litRows) {
                // Bright floating peak cap
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.85f),
                    topLeft = Offset(x, y),
                    size = Size(bw, bh * 0.7f),
                    cornerRadius = CornerRadius(2f, 2f)
                )
            } else {
                drawRoundRect(
                    color = segCol.copy(alpha = 0.09f),
                    topLeft = Offset(x, y),
                    size = Size(bw, bh),
                    cornerRadius = CornerRadius(2f, 2f)
                )
            }
        }
    }
}

private fun DrawScope.drawMirrorWaveVis(
    liveBands: List<Float>,
    animPhase: Float,
    isPlaying: Boolean,
    primary: Color,
    secondary: Color,
    isLightBg: Boolean
) {
    val count = 32
    val cy = size.height * 0.5f
    val step = size.width / count
    val bw = (step * 0.55f).coerceAtLeast(2.5f)
    for (i in 0 until count) {
        val u = i.toFloat() / (count - 1)
        val env = sin(u * PI.toFloat())
        val b = liveBands.getOrElse((u * 15).toInt().coerceIn(0, 15)) { 0.12f }
        val shimmer = 0.75f + 0.25f * sin(animPhase * 2f + i * 0.5f)
        val halfH = (size.height * 0.44f * b * env * (if (isPlaying) shimmer else 0.35f)).coerceAtLeast(3f)
        val x = i * step + (step - bw) / 2f
        val col = if (i % 2 == 0) primary else secondary
        if (!isLightBg) {
            drawRoundRect(
                color = col.copy(alpha = 0.24f),
                topLeft = Offset(x - 1.5f, cy - halfH - 2f),
                size = Size(bw + 3f, halfH * 2f + 4f),
                cornerRadius = CornerRadius(4f, 4f)
            )
        }
        drawRoundRect(
            brush = Brush.verticalGradient(listOf(secondary, primary, secondary)),
            topLeft = Offset(x, cy - halfH),
            size = Size(bw, halfH * 2f),
            cornerRadius = CornerRadius(3f, 3f)
        )
    }
}

private fun DrawScope.drawSpectrumBarsVis(liveBands: List<Float>, primary: Color, secondary: Color) {
    val count = 18
    val gap = 3.5f
    val bw = ((size.width - gap * (count - 1)) / count).coerceAtLeast(3f)
    for (i in 0 until count) {
        val b = liveBands.getOrElse((i * 15 / count).coerceIn(0, 15)) { 0.08f }
        val bh = (size.height * 0.86f * b).coerceAtLeast(4f)
        val x = i * (bw + gap)
        drawRoundRect(
            brush = Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.85f), secondary, primary)),
            topLeft = Offset(x, size.height - bh),
            size = Size(bw, bh),
            cornerRadius = CornerRadius(3f, 3f)
        )
    }
}

private fun DrawScope.drawDualWaveVis(
    liveBands: List<Float>,
    animPhase: Float,
    isPlaying: Boolean,
    primary: Color,
    secondary: Color
) {
    val midY = size.height * 0.50f
    drawLine(secondary.copy(alpha = 0.14f), Offset(0f, midY), Offset(size.width, midY), 1f)
    val p1 = Path()
    val p2 = Path()
    val steps = 48
    for (i in 0..steps) {
        val t = i.toFloat() / steps
        val x = t * size.width
        val b = liveBands.getOrElse((t * 15).toInt().coerceIn(0, 15)) { 0.1f }
        val env = sin(t * PI.toFloat())
        val amp = if (isPlaying) 0.45f else 0.14f
        val y1 = midY + sin(t * 14f + animPhase) * (size.height * amp * b * env)
        val y2 = midY + cos(t * 10f - animPhase * 0.8f) * (size.height * amp * 0.72f * b * env)
        if (i == 0) {
            p1.moveTo(x, y1); p2.moveTo(x, y2)
        } else {
            p1.lineTo(x, y1); p2.lineTo(x, y2)
        }
    }
    drawPath(p1, primary.copy(alpha = 0.34f), style = Stroke(9f, cap = StrokeCap.Round))
    drawPath(p1, primary, style = Stroke(3f, cap = StrokeCap.Round))
    drawPath(p2, secondary, style = Stroke(2.2f, cap = StrokeCap.Round))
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
                .height(24.dp)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cy = size.height / 2f
                val pad = size.height * 0.48f
                val trackH = (size.height * 0.24f).coerceIn(5f, 11f)
                val tx = (pad + (size.width - pad * 2f) * value.coerceIn(0f, 1f)).coerceIn(pad, size.width - pad)

                // Recessed empty groove
                drawLine(trackBg, Offset(pad, cy), Offset(size.width - pad, cy), strokeWidth = trackH + 2.5f, cap = StrokeCap.Round)
                drawLine(borderCol.copy(alpha = 0.35f), Offset(pad, cy), Offset(size.width - pad, cy), strokeWidth = trackH, cap = StrokeCap.Round)
                // Active glowing fill
                drawLine(Brush.horizontalGradient(listOf(secondary, primary)), Offset(pad, cy), Offset(tx, cy), strokeWidth = trackH, cap = StrokeCap.Round)

                // Sculpted vector thumb
                val r = size.height * 0.42f
                when (thumbStyle) {
                    "HEART" -> drawVectorHeart(Offset(tx, cy), r * 1.95f, primary, Color.White)
                    "BOW" -> drawVectorBow(Offset(tx, cy), r * 2.1f, primary, secondary)
                    "PAW" -> drawVectorPaw(Offset(tx, cy), r * 1.95f, primary, Color.White)
                    "CLOUD" -> drawVectorCloud(Offset(tx, cy), r * 2.15f, Color.White, primary)
                    "STAR" -> drawVectorStar(Offset(tx, cy), r * 2.0f, secondary, Color.White)
                    "WIN95_SLIDER" -> {
                        val cw = r * 1.15f
                        val ch = r * 1.9f
                        drawRect(Color(0xFFC0C0C0), Offset(tx - cw / 2f, cy - ch / 2f), Size(cw, ch))
                        drawRect(Color(0xFF404040), Offset(tx - cw / 2f, cy - ch / 2f), Size(cw, ch), style = Stroke(1.6f))
                        drawLine(Color.White, Offset(tx - cw / 2f + 1f, cy - ch / 2f + 1f), Offset(tx + cw / 2f - 1f, cy - ch / 2f + 1f), 1.4f)
                    }
                    "DIAMOND" -> {
                        val p = Path().apply {
                            moveTo(tx, cy - r); lineTo(tx + r * 0.85f, cy); lineTo(tx, cy + r); lineTo(tx - r * 0.85f, cy); close()
                        }
                        drawPath(p, primary)
                        drawPath(p, Color.White.copy(alpha = 0.85f), style = Stroke(1.8f))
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
                Text(leftLabel.orEmpty(), color = textSecondary, fontFamily = FontFamily.Monospace, fontSize = 8.2.sp)
                Text(rightLabel.orEmpty(), color = textSecondary, fontFamily = FontFamily.Monospace, fontSize = 8.2.sp)
            }
        }
    }
}

@Composable
private fun BpVolumeSection(
    volume: Float,
    volumeStyle: String,
    volThumb: String,
    isLight: Boolean,
    primary: Color,
    secondary: Color,
    screenBg: Color,
    borderCol: Color,
    textPrimary: Color,
    textSecondary: Color,
    onVolumeChange: (Float) -> Unit,
    onToggleMute: () -> Unit
) {
    val latestVol by rememberUpdatedState(volume)
    val latestOnVol by rememberUpdatedState(onVolumeChange)

    if (volumeStyle == "ROTARY_KNOB") {
        // Machined Brushed-Aluminum Rotary Output Level Knob with 270-deg LED Ring
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(if (isLight) Color.White.copy(alpha = 0.65f) else screenBg.copy(alpha = 0.65f))
                .border(1.2.dp, borderCol.copy(alpha = 0.65f), RoundedCornerShape(10.dp))
                .padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("OUTPUT LEVEL", color = textSecondary, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 8.sp)
                Text(
                    text = if (volume <= 0.01f) "MUTED" else "${(volume * 100).toInt()}%",
                    color = primary,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 12.sp
                )
            }

            // Interactive Rotary Dial (drag left/right or up/down)
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .pointerInput(Unit) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            val delta = (dragAmount.x - dragAmount.y) / 140f
                            latestOnVol((latestVol + delta).coerceIn(0f, 1f))
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val outerR = size.minDimension * 0.48f
                    val knobR = size.minDimension * 0.34f
                    val ticks = 15
                    val litTicks = (volume.coerceIn(0f, 1f) * ticks).toInt()
                    for (t in 0..ticks) {
                        val frac = t.toFloat() / ticks
                        val ang = (135f + frac * 270f) * (PI.toFloat() / 180f)
                        val lit = t <= litTicks && volume > 0.01f
                        val col = if (lit) (if (frac > 0.8f) primary else secondary) else borderCol.copy(alpha = 0.35f)
                        drawLine(
                            col,
                            Offset(cx + cos(ang) * (outerR * 0.82f), cy + sin(ang) * (outerR * 0.82f)),
                            Offset(cx + cos(ang) * outerR, cy + sin(ang) * outerR),
                            strokeWidth = if (lit) 2.6f else 1.5f,
                            cap = StrokeCap.Round
                        )
                    }
                    // Machined metallic dial body
                    drawCircle(Color.Black.copy(alpha = 0.45f), knobR + 2f, Offset(cx, cy + 2f))
                    drawCircle(
                        brush = Brush.sweepGradient(listOf(Color(0xFF9EA8BC), Color(0xFFEFF4FF), Color(0xFF667085), Color(0xFFDCE4F2), Color(0xFF9EA8BC))),
                        radius = knobR,
                        center = Offset(cx, cy)
                    )
                    drawCircle(borderCol, knobR, Offset(cx, cy), style = Stroke(1.6f))
                    // Indicator notch
                    val notchAng = (135f + volume.coerceIn(0f, 1f) * 270f) * (PI.toFloat() / 180f)
                    drawLine(
                        primary,
                        Offset(cx + cos(notchAng) * (knobR * 0.3f), cy + sin(notchAng) * (knobR * 0.3f)),
                        Offset(cx + cos(notchAng) * (knobR * 0.82f), cy + sin(notchAng) * (knobR * 0.82f)),
                        strokeWidth = 3f,
                        cap = StrokeCap.Round
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = if (volume <= 0.01f) "UNMUTE" else "MUTE",
                    color = textSecondary,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 8.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(5.dp))
                        .border(1.dp, borderCol.copy(alpha = 0.55f), RoundedCornerShape(5.dp))
                        .clickable { onToggleMute() }
                        .padding(horizontal = 6.dp, vertical = 3.dp)
                )
                Text(
                    text = "MAX",
                    color = primary,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 8.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(5.dp))
                        .border(1.dp, primary.copy(alpha = 0.65f), RoundedCornerShape(5.dp))
                        .clickable { onVolumeChange(1f) }
                        .padding(horizontal = 6.dp, vertical = 3.dp)
                )
            }
        }
        return
    }

    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = if (volume <= 0.01f) "MUTE" else "VOL",
            color = if (volume <= 0.01f) primary else textSecondary,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 8.sp,
            modifier = Modifier.clickable { onToggleMute() }
        )
        Box(modifier = Modifier.weight(1f)) {
            BpHorizontalSlider(
                value = volume.coerceIn(0f, 1f),
                thumbStyle = volThumb,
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
        Text(
            text = "${(volume * 100).toInt()}%",
            color = textPrimary,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 8.sp,
            modifier = Modifier.clickable { onVolumeChange(1f) }
        )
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
        modifier = Modifier.fillMaxWidth().height(64.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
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
            val label = when (btnId) {
                "SHUFFLE" -> "SHUF"
                "PREV" -> "PREV"
                "PLAY" -> if (isPlaying) "PAUSE" else "PLAY"
                "STOP" -> "STOP"
                "NEXT" -> "NEXT"
                "REPEAT" -> "REP"
                "FAV" -> "FAV"
                else -> btnId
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
                btnId = btnId,
                label = label,
                isPlay = isPlay,
                isPlaying = isPlaying,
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
                modifier = Modifier.weight(if (isPlay) 1.38f else 1f).fillMaxHeight(),
                onClick = onClick
            )
        }
    }
}

@Composable
private fun BpTactileButton(
    btnId: String,
    label: String,
    isPlay: Boolean,
    isPlaying: Boolean,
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
    val isWin95 = material == "WIN95_BEVEL"
    val isIndustrial = material == "INDUSTRIAL_RIVET"
    val isKawaii = material == "KAWAII_GLOSS"
    val shape = when {
        isWin95 -> RoundedCornerShape(2.dp)
        isPlay && !isIndustrial -> CircleShape
        isKawaii -> RoundedCornerShape(14.dp)
        else -> RoundedCornerShape(8.dp)
    }

    val bgBrush = when {
        isWin95 -> Brush.verticalGradient(listOf(Color(0xFFD0D0D0), Color(0xFFB8B8B8)))
        isPlay -> Brush.verticalGradient(listOf(secondary, primary))
        isActive -> Brush.verticalGradient(listOf(primary.copy(alpha = 0.88f), primary))
        material == "WARM_WOOD" -> Brush.verticalGradient(listOf(Color(0xFF9E623D), Color(0xFF6B3E23)))
        material == "BRUSHED_ALUM" -> Brush.verticalGradient(listOf(Color(0xFF8C96AA), Color(0xFF474E5E)))
        isLight -> Brush.verticalGradient(listOf(Color.White, shellTop))
        else -> Brush.verticalGradient(listOf(shellTop, shellMid))
    }
    val fgCol = when {
        isWin95 -> if (isActive) Color(0xFF000080) else Color.Black
        isPlay || isActive || material == "WARM_WOOD" || material == "BRUSHED_ALUM" -> Color.White
        else -> textPrimary
    }

    Box(
        modifier = modifier
            .pointerInput(btnId) {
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
                .padding(vertical = if (isPlay) 2.dp else 5.dp)
                .graphicsLayer {
                    val s = if (isPressed) 0.92f else 1f + (if (isPlay && isActive) bassEnergy * 0.04f else 0f)
                    scaleX = s
                    scaleY = s
                    translationY = if (isPressed) 2.5f else 0f
                }
                .clip(shape)
                .background(bgBrush)
                .border(
                    width = if (isPlay || isActive) 2.dp else 1.4.dp,
                    color = if (isWin95) Color(0xFF404040) else if (isActive) Color.White.copy(alpha = 0.85f) else borderCol,
                    shape = shape
                ),
            contentAlignment = Alignment.Center
        ) {
            // Top 3D Specular Highlight / Win95 Bevel
            Canvas(modifier = Modifier.fillMaxSize()) {
                if (isWin95) {
                    val topCol = if (isPressed) Color(0xFF606060) else Color.White
                    val botCol = if (isPressed) Color.White else Color(0xFF606060)
                    drawLine(topCol, Offset(0f, 1.5f), Offset(size.width, 1.5f), 2f)
                    drawLine(topCol, Offset(1.5f, 0f), Offset(1.5f, size.height), 2f)
                    drawLine(botCol, Offset(0f, size.height - 1.5f), Offset(size.width, size.height - 1.5f), 2f)
                    drawLine(botCol, Offset(size.width - 1.5f, 0f), Offset(size.width - 1.5f, size.height), 2f)
                } else {
                    // Glossy/machined top specular highlight crescent
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(Color.White.copy(alpha = if (isKawaii || isPlay) 0.36f else 0.16f), Color.Transparent)
                        ),
                        size = Size(size.width, size.height * 0.46f)
                    )
                    if (isIndustrial && isActive) {
                        drawLine(primary, Offset(size.width * 0.2f, size.height - 4f), Offset(size.width * 0.8f, size.height - 4f), 3f, cap = StrokeCap.Round)
                    }
                }
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Canvas(modifier = Modifier.size(if (isPlay) 22.dp else 15.dp)) {
                    drawTransportVectorIcon(btnId = btnId, isPlaying = isPlaying, isFavorite = isActive, color = fgCol)
                }
                if (!isPlay) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = label,
                        color = fgCol.copy(alpha = 0.88f),
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 7.2.sp,
                        maxLines = 1
                    )
                }
            }
        }

        // Sculpted Play Button Crown Badges
        when (playBadge) {
            "BOW" -> Canvas(modifier = Modifier.align(Alignment.TopCenter).size(34.dp, 18.dp)) {
                drawVectorBow(Offset(size.width / 2f, size.height * 0.52f), size.height * 1.05f, primary, secondary)
            }
            "MOON" -> Canvas(modifier = Modifier.align(Alignment.TopEnd).size(18.dp)) {
                drawVectorMoon(Offset(size.width * 0.55f, size.height * 0.45f), size.minDimension * 0.85f, Color(0xFFFFE58A))
            }
            "CLOUD" -> Canvas(modifier = Modifier.align(Alignment.TopCenter).size(28.dp, 14.dp)) {
                drawVectorCloud(Offset(size.width / 2f, size.height * 0.6f), size.height * 1.15f, Color.White, primary)
            }
            "PAW" -> Canvas(modifier = Modifier.align(Alignment.TopCenter).size(20.dp, 16.dp)) {
                drawVectorPaw(Offset(size.width / 2f, size.height * 0.55f), size.height * 0.95f, primary, Color.White)
            }
        }
    }
}

private fun DrawScope.drawTransportVectorIcon(
    btnId: String,
    isPlaying: Boolean,
    isFavorite: Boolean,
    color: Color
) {
    val w = size.width
    val h = size.height
    val cx = w / 2f
    val cy = h / 2f
    when (btnId) {
        "PLAY" -> {
            if (isPlaying) {
                val barW = w * 0.24f
                val barH = h * 0.76f
                drawRoundRect(color, Offset(cx - barW * 1.35f, cy - barH / 2f), Size(barW, barH), CornerRadius(3f, 3f))
                drawRoundRect(color, Offset(cx + barW * 0.35f, cy - barH / 2f), Size(barW, barH), CornerRadius(3f, 3f))
            } else {
                val p = Path().apply {
                    moveTo(w * 0.24f, h * 0.14f)
                    lineTo(w * 0.86f, cy)
                    lineTo(w * 0.24f, h * 0.86f)
                    close()
                }
                drawPath(p, color)
            }
        }
        "STOP" -> {
            val s = minOf(w, h) * 0.64f
            drawRoundRect(color, Offset(cx - s / 2f, cy - s / 2f), Size(s, s), CornerRadius(2.5f, 2.5f))
        }
        "PREV" -> {
            val barW = w * 0.14f
            drawRect(color, Offset(w * 0.16f, h * 0.20f), Size(barW, h * 0.60f))
            val p = Path().apply {
                moveTo(w * 0.82f, h * 0.20f)
                lineTo(w * 0.34f, cy)
                lineTo(w * 0.82f, h * 0.80f)
                close()
            }
            drawPath(p, color)
        }
        "NEXT" -> {
            val barW = w * 0.14f
            drawRect(color, Offset(w * 0.70f, h * 0.20f), Size(barW, h * 0.60f))
            val p = Path().apply {
                moveTo(w * 0.18f, h * 0.20f)
                lineTo(w * 0.66f, cy)
                lineTo(w * 0.18f, h * 0.80f)
                close()
            }
            drawPath(p, color)
        }
        "SHUFFLE" -> {
            val sw = w * 0.11f
            drawLine(color, Offset(w * 0.16f, h * 0.28f), Offset(w * 0.82f, h * 0.72f), sw, StrokeCap.Round)
            drawLine(color, Offset(w * 0.16f, h * 0.72f), Offset(w * 0.82f, h * 0.28f), sw, StrokeCap.Round)
            // Small arrowheads
            drawLine(color, Offset(w * 0.68f, h * 0.22f), Offset(w * 0.84f, h * 0.28f), sw, StrokeCap.Round)
            drawLine(color, Offset(w * 0.68f, h * 0.78f), Offset(w * 0.84f, h * 0.72f), sw, StrokeCap.Round)
        }
        "REPEAT" -> {
            val sw = w * 0.11f
            val r = minOf(w, h) * 0.32f
            drawRoundRect(
                color = color,
                topLeft = Offset(cx - r, cy - r * 0.75f),
                size = Size(r * 2f, r * 1.5f),
                cornerRadius = CornerRadius(r * 0.45f, r * 0.45f),
                style = Stroke(width = sw, join = StrokeJoin.Round)
            )
            drawCircle(color, sw * 0.85f, Offset(cx + r * 0.55f, cy - r * 0.75f))
        }
        "FAV" -> drawVectorHeart(Offset(cx, cy), minOf(w, h) * 0.85f, if (isFavorite) color else Color.Transparent, color)
        else -> drawCircle(color, minOf(w, h) * 0.3f, Offset(cx, cy))
    }
}

@Composable
private fun BpEqBankSection(
    title: String,
    bandCount: Int,
    thumbStyle: String,
    chassisStyle: String,
    eqEnabled: Boolean,
    eqBandLevels: List<Float>,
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
    val isWin95 = chassisStyle == "WIN95_CHROME"
    val (indices, labels) = when (bandCount) {
        7 -> listOf(0, 1, 3, 5, 6, 8, 9) to listOf("31", "62", "250", "1k", "2k", "8k", "16k")
        10 -> listOf(0, 1, 2, 3, 4, 5, 6, 7, 8, 9) to listOf("31", "62", "125", "250", "500", "1k", "2k", "4k", "8k", "16k")
        else -> listOf(0, 2, 4, 6, 9) to listOf("60Hz", "230Hz", "910Hz", "4kHz", "14kHz")
    }
    val shape = RoundedCornerShape(if (isWin95) 2.dp else 12.dp)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (isWin95) Color(0xFFC0C0C0) else if (isLight) Color.White.copy(alpha = 0.76f) else screenBg.copy(alpha = 0.72f))
            .border(1.5.dp, if (isWin95) Color(0xFF808080) else borderCol.copy(alpha = 0.65f), shape)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(title, color = textPrimary, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.ExtraBold, fontSize = 9.sp)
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
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 8.5.sp,
                    modifier = Modifier.clickable { onToggleEqEnabled() }
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().height(106.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left dB scale column (+12 / 0 / -12)
            Column(
                modifier = Modifier.fillMaxHeight().padding(top = 6.dp, bottom = 18.dp, end = 2.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End
            ) {
                Text("+12", color = textSecondary.copy(alpha = 0.78f), fontFamily = FontFamily.Monospace, fontSize = 6.8.sp)
                Text("0dB", color = textSecondary.copy(alpha = 0.78f), fontFamily = FontFamily.Monospace, fontSize = 6.8.sp)
                Text("-12", color = textSecondary.copy(alpha = 0.78f), fontFamily = FontFamily.Monospace, fontSize = 6.8.sp)
            }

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
                            val pad = (size.height * 0.14f).coerceIn(8f, 20f)
                            val h = (size.height - pad * 2f).coerceAtLeast(10f)
                            val norm = ((lvl + 1f) / 2f).coerceIn(0f, 1f)
                            val ty = pad + (1f - norm) * h
                            val tw = (size.width * 0.14f).coerceIn(5f, 10f)

                            // Fine graduation scale ticks on both flanks of each fader
                            for (tick in 0..8) {
                                val gy = pad + (tick / 8f) * h
                                val isMid = tick == 4
                                val tickLen = if (isMid) tw * 1.45f else tw * 0.95f
                                val tickCol = if (isMid) primary.copy(alpha = 0.65f) else borderCol.copy(alpha = 0.35f)
                                drawLine(tickCol, Offset(cx - tw * 0.9f - tickLen, gy), Offset(cx - tw * 0.9f, gy), if (isMid) 1.6f else 1f)
                                drawLine(tickCol, Offset(cx + tw * 0.9f, gy), Offset(cx + tw * 0.9f + tickLen, gy), if (isMid) 1.6f else 1f)
                            }

                            // Recessed milled fader groove
                            drawLine(if (isLight) borderCol.copy(alpha = 0.25f) else Color.Black.copy(alpha = 0.75f), Offset(cx, pad), Offset(cx, pad + h), strokeWidth = tw + 3.5f, cap = StrokeCap.Round)
                            drawLine(borderCol.copy(alpha = 0.35f), Offset(cx, pad), Offset(cx, pad + h), strokeWidth = tw, cap = StrokeCap.Round)
                            // Active level glowing fill
                            drawLine(Brush.verticalGradient(listOf(primary, secondary)), Offset(cx, ty), Offset(cx, pad + h), strokeWidth = tw, cap = StrokeCap.Round)

                            // Sculpted 3D Vector EQ Thumb
                            val thumbSz = (size.width * 0.66f).coerceAtMost(size.height * 0.40f)
                            when (thumbStyle) {
                                "PAW" -> drawVectorPaw(Offset(cx, ty), thumbSz, primary, Color.White)
                                "CLOUD" -> drawVectorCloud(Offset(cx, ty), thumbSz * 1.1f, Color.White, primary)
                                "WIN95_SLIDER" -> {
                                    val cw = thumbSz * 0.92f
                                    val ch = thumbSz * 0.45f
                                    drawRect(Color(0xFFC0C0C0), Offset(cx - cw / 2f, ty - ch / 2f), Size(cw, ch))
                                    drawRect(Color(0xFF404040), Offset(cx - cw / 2f, ty - ch / 2f), Size(cw, ch), style = Stroke(1.6f))
                                    drawLine(Color.Black, Offset(cx - cw * 0.35f, ty), Offset(cx + cw * 0.35f, ty), 1.6f)
                                }
                                "NEON_CAP" -> {
                                    val cw = thumbSz * 0.92f
                                    val ch = thumbSz * 0.48f
                                    drawRoundRect(
                                        brush = Brush.verticalGradient(listOf(Color(0xFF3E4658), Color(0xFF1A1E28))),
                                        topLeft = Offset(cx - cw / 2f, ty - ch / 2f),
                                        size = Size(cw, ch),
                                        cornerRadius = CornerRadius(5f, 5f)
                                    )
                                    drawRoundRect(borderCol, Offset(cx - cw / 2f, ty - ch / 2f), Size(cw, ch), CornerRadius(5f, 5f), style = Stroke(1.4f))
                                    drawLine(primary, Offset(cx - cw * 0.38f, ty), Offset(cx + cw * 0.38f, ty), strokeWidth = 3.2f, cap = StrokeCap.Round)
                                }
                                "FADER_CAP" -> {
                                    val cw = thumbSz * 0.95f
                                    val ch = thumbSz * 0.50f
                                    drawRoundRect(
                                        brush = Brush.verticalGradient(listOf(Color(0xFFF0F4FC), Color(0xFF8A95AA))),
                                        topLeft = Offset(cx - cw / 2f, ty - ch / 2f),
                                        size = Size(cw, ch),
                                        cornerRadius = CornerRadius(5f, 5f)
                                    )
                                    drawLine(primary, Offset(cx - cw * 0.36f, ty), Offset(cx + cw * 0.36f, ty), strokeWidth = 3f, cap = StrokeCap.Round)
                                }
                                else -> {
                                    drawCircle(primary, thumbSz * 0.42f, Offset(cx, ty))
                                    drawCircle(Color.White, thumbSz * 0.20f, Offset(cx, ty))
                                }
                            }
                        }
                    }
                    Text(
                        text = labels.getOrElse(posIdx) { "" },
                        color = textSecondary,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 8.sp,
                        lineHeight = 10.sp,
                        maxLines = 1,
                        modifier = Modifier.padding(top = 2.dp, bottom = 2.dp)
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
    chassisStyle: String,
    indexedTracks: List<Pair<Int, Track>>,
    currentIndex: Int,
    selectedIndex: Int,
    isPlaying: Boolean,
    animPhase: Float,
    playlistListState: LazyListState,
    screenBg: Color,
    borderCol: Color,
    primary: Color,
    secondary: Color,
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
    val isWin95 = chassisStyle == "WIN95_CHROME"
    val isWarmCafe = chassisStyle == "WARM_CAFE"
    val shape = RoundedCornerShape(if (isWin95) 2.dp else 12.dp)
    val bg = when {
        isWin95 -> Color.White
        isWarmCafe -> Color(0xFFFDF5E6)
        isLight -> Color.White.copy(alpha = 0.82f)
        else -> screenBg.copy(alpha = 0.80f)
    }
    val rowTextPrimary = if (isWin95 || isWarmCafe) Color(0xFF1F1612) else textPrimary
    val rowTextSecondary = if (isWin95 || isWarmCafe) Color(0xFF6B5344) else textSecondary

    Column(
        modifier = modifier
            .clip(shape)
            .background(bg)
            .border(1.5.dp, if (isWin95) Color(0xFF808080) else borderCol.copy(alpha = 0.65f), shape)
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("$title (${indexedTracks.size})", color = rowTextSecondary, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.ExtraBold, fontSize = 8.5.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("+FILES", color = primary, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.ExtraBold, fontSize = 8.5.sp, modifier = Modifier.clickable { onAddFiles() })
                Text("SCAN", color = rowTextSecondary, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 8.5.sp, modifier = Modifier.clickable { onOpenDeviceScanner() })
                Text("URL", color = rowTextSecondary, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 8.5.sp, modifier = Modifier.clickable { onOpenUrlDialog() })
                Text("LISTS", color = rowTextSecondary, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 8.5.sp, modifier = Modifier.clickable { onOpenPlaylistDialog() })
            }
        }
        LazyColumn(state = playlistListState, modifier = Modifier.fillMaxWidth().weight(1f)) {
            items(indexedTracks, key = { it.second.sha256 + "_" + it.first }) { (idx, tr) ->
                val isCur = idx == currentIndex
                val isSel = idx == selectedIndex
                val rowBg = when {
                    isCur && isWin95 -> Color(0xFF000080)
                    isCur -> primary.copy(alpha = 0.22f)
                    isSel -> borderCol.copy(alpha = 0.14f)
                    else -> Color.Transparent
                }
                val activeFg = if (isCur && isWin95) Color.White else rowTextPrimary
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(if (isWin95) 0.dp else 6.dp))
                        .background(rowBg)
                        .clickable {
                            onSelectTrack(idx)
                            onPlayTrack(idx)
                        }
                        .padding(horizontal = 6.dp, vertical = 3.5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("%02d.".format(idx + 1), color = if (isCur) (if (isWin95) Color.White else primary) else rowTextSecondary, fontFamily = FontFamily.Monospace, fontSize = 9.sp, modifier = Modifier.width(24.dp))
                    Text(tr.title, color = activeFg, fontWeight = if (isCur) FontWeight.Bold else FontWeight.Normal, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    // Live mini animated waveform on active playing row (matching concept decks)
                    if (isCur && isPlaying) {
                        Canvas(modifier = Modifier.width(20.dp).height(11.dp).padding(end = 4.dp)) {
                            val bars = 4
                            val bw = size.width / (bars * 1.8f)
                            for (b in 0 until bars) {
                                val hFrac = 0.35f + 0.65f * abs(sin(animPhase * 3.5f + b * 1.4f))
                                val bh = size.height * hFrac
                                drawRoundRect(
                                    color = if (isWin95) Color(0xFF39FF14) else secondary,
                                    topLeft = Offset(b * bw * 1.8f, (size.height - bh) / 2f),
                                    size = Size(bw, bh),
                                    cornerRadius = CornerRadius(1.5f, 1.5f)
                                )
                            }
                        }
                    }
                    Text(
                        text = if (tr.isFavorite) "♥" else "♡",
                        color = if (tr.isFavorite) primary else rowTextSecondary.copy(alpha = 0.6f),
                        fontSize = 10.sp,
                        modifier = Modifier.padding(horizontal = 4.dp).clickable { onToggleFavorite(tr) }
                    )
                    Text(
                        text = if (tr.isStream) "LIVE" else formatBpTime(tr.durationMs),
                        color = if (isCur) (if (isWin95) Color.White else primary) else rowTextSecondary,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 8.5.sp
                    )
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
    if (fill != Color.Transparent) drawPath(path, fill)
    drawPath(path, highlight.copy(alpha = 0.8f), style = Stroke(1.8f))
    if (fill != Color.Transparent) {
        drawCircle(highlight.copy(alpha = 0.55f), sz * 0.10f, Offset(center.x - w * 0.36f, center.y - h * 0.22f))
    }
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
    drawCircle(bg, r, center)
    drawCircle(primary, r, center, style = Stroke(2.2f))
    drawOval(
        color = primary.copy(alpha = 0.82f),
        topLeft = Offset(center.x - r * 0.44f, center.y - r * 0.08f),
        size = Size(r * 0.88f, r * 0.62f)
    )
    listOf(
        Offset(-0.46f, -0.26f),
        Offset(-0.18f, -0.46f),
        Offset(0.18f, -0.46f),
        Offset(0.46f, -0.26f)
    ).forEach { (dx, dy) ->
        drawCircle(primary.copy(alpha = 0.85f), r * 0.17f, Offset(center.x + dx * r, center.y + dy * r))
    }
}

private fun DrawScope.drawVectorCloud(center: Offset, sz: Float, fill: Color, border: Color) {
    val r = sz * 0.28f
    drawCircle(fill, r * 1.05f, Offset(center.x, center.y - r * 0.18f))
    drawCircle(fill, r * 0.78f, Offset(center.x - r * 0.85f, center.y + r * 0.12f))
    drawCircle(fill, r * 0.78f, Offset(center.x + r * 0.85f, center.y + r * 0.12f))
    drawRoundRect(
        color = fill,
        topLeft = Offset(center.x - r * 1.45f, center.y - r * 0.05f),
        size = Size(r * 2.9f, r * 0.95f),
        cornerRadius = CornerRadius(r * 0.5f, r * 0.5f)
    )
    drawCircle(border.copy(alpha = 0.65f), r * 1.05f, Offset(center.x, center.y - r * 0.18f), style = Stroke(1.3f))
}

private fun DrawScope.drawVectorStar(center: Offset, sz: Float, fill: Color, highlight: Color) {
    val r = sz * 0.52f
    val p = Path().apply {
        moveTo(center.x, center.y - r)
        quadraticBezierTo(center.x, center.y, center.x + r, center.y)
        quadraticBezierTo(center.x, center.y, center.x, center.y + r)
        quadraticBezierTo(center.x, center.y, center.x - r, center.y)
        quadraticBezierTo(center.x, center.y, center.x, center.y - r)
        close()
    }
    drawPath(p, fill)
    drawPath(p, highlight.copy(alpha = 0.8f), style = Stroke(1.1f))
}

private fun DrawScope.drawVectorMoon(center: Offset, sz: Float, fill: Color) {
    val r = sz * 0.48f
    val p = Path().apply {
        moveTo(center.x + r * 0.15f, center.y - r * 0.92f)
        cubicTo(center.x - r * 0.95f, center.y - r * 0.65f, center.x - r * 0.95f, center.y + r * 0.65f, center.x + r * 0.15f, center.y + r * 0.92f)
        cubicTo(center.x - r * 0.35f, center.y + r * 0.45f, center.x - r * 0.35f, center.y - r * 0.45f, center.x + r * 0.15f, center.y - r * 0.92f)
        close()
    }
    drawPath(p, fill)
    drawPath(p, Color.White.copy(alpha = 0.7f), style = Stroke(1.2f))
}
