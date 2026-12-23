package com.retroamp.player.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.Player
import androidx.media3.ui.PlayerView
import com.retroamp.player.data.Track
import kotlinx.coroutines.delay
import kotlin.math.sin
import kotlin.random.Random

@Composable
fun WinampScreen(
    tracks: List<Track>,
    currentIndex: Int,
    selectedIndex: Int,
    isPlaying: Boolean,
    positionMs: Long,
    durationMs: Long,
    volume: Float,
    shuffleEnabled: Boolean,
    repeatEnabled: Boolean,
    showVideo: Boolean,
    showEq: Boolean,
    eqEnabled: Boolean,
    eqPresetName: String,
    eqBandLabels: List<String>,
    eqBandLevels: List<Float>,
    isImporting: Boolean,
    pendingDeleteTrack: Track?,
    showUrlDialog: Boolean,
    player: Player?,
    onSelectTrack: (Int) -> Unit,
    onPlayTrack: (Int) -> Unit,
    onPrev: () -> Unit,
    onPlay: () -> Unit,
    onPause: () -> Unit,
    onStop: () -> Unit,
    onNext: () -> Unit,
    onSeek: (Long) -> Unit,
    onVolumeChange: (Float) -> Unit,
    onToggleShuffle: () -> Unit,
    onToggleRepeat: () -> Unit,
    onToggleVideo: () -> Unit,
    onToggleEqWindow: () -> Unit,
    onToggleEqEnabled: () -> Unit,
    onCycleEqPreset: () -> Unit,
    onEqBandChange: (Int, Float) -> Unit,
    onAddFiles: () -> Unit,
    onOpenUrlDialog: () -> Unit,
    onDismissUrlDialog: () -> Unit,
    onDownloadUrl: (String, String) -> Unit,
    onAddRadioStream: (String, String) -> Unit,
    onDeleteSelected: () -> Unit,
    onConfirmDelete: (Track) -> Unit,
    onDismissDelete: () -> Unit
) {
    val activeTrack = tracks.getOrNull(currentIndex)
    var oscMode by remember { mutableStateOf(false) }
    var showRemainingTime by remember { mutableStateOf(false) }
    var isDraggingSeek by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }

    val safeDuration = durationMs.coerceAtLeast(1L)
    val displayPositionMs = if (isDraggingSeek) (dragFraction * safeDuration).toLong() else positionMs

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(WinampColors.BgOuter)
            .systemBarsPadding()
            .padding(6.dp)
    ) {
        // ============================================================
        // WINDOW 1: CLASSIC WINAMP MAIN DECK
        // ============================================================
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(WinampColors.ChassisDark)
                .winampBevel(recessed = false)
                .padding(4.dp)
        ) {
            WinampTitleBar("RETRO-AMP v1.1.0")
            Spacer(Modifier.height(4.dp))

            // LCD Row: Timer + Spectrum Analyzer on left, Marquee + Badges + Volume on right
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Recessed Black LCD + Spectrum Box
                Column(
                    modifier = Modifier
                        .width(146.dp)
                        .background(WinampColors.LcdBlack)
                        .winampBevel(recessed = true)
                        .padding(6.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showRemainingTime = !showRemainingTime },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isPlaying) "▶" else "■",
                            color = if (isPlaying) WinampColors.NeonGreen else WinampColors.AmberPeak,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp
                        )
                        val timeString = if (activeTrack?.isStream == true) {
                            "LIVE"
                        } else if (showRemainingTime && durationMs > 0L) {
                            "-${formatTime((durationMs - displayPositionMs).coerceAtLeast(0L))}"
                        } else {
                            formatTime(displayPositionMs)
                        }
                        Text(
                            text = timeString,
                            color = WinampColors.NeonGreen,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 19.sp
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    SpectrumAnalyzer(
                        isPlaying = isPlaying,
                        oscilloscopeMode = oscMode,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(26.dp)
                            .clickable { oscMode = !oscMode }
                    )
                }

                Spacer(Modifier.width(6.dp))

                // Right Display: Scrolling Marquee + Badges + Classic Volume Bar
                Column(modifier = Modifier.weight(1f)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(WinampColors.LcdBlack)
                            .winampBevel(recessed = true)
                            .padding(horizontal = 6.dp, vertical = 5.dp)
                    ) {
                        val marqueeText = when {
                            isImporting -> "IMPORTING & HASHING MEDIA (SHA-256)... PLEASE WAIT   ***   "
                            activeTrack != null -> {
                                val tag = when {
                                    activeTrack.isStream -> "LIVE RADIO"
                                    else -> formatTime(activeTrack.durationMs)
                                }
                                "${currentIndex + 1}. ${activeTrack.displayLabel} ($tag)   ***   "
                            }
                            else -> "RETRO-AMP OFFLINE PLAYER - TAP + ADD OR + URL TO LOAD MEDIA   ***   "
                        }
                        Text(
                            text = marqueeText,
                            color = WinampColors.NeonGreen,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp,
                            maxLines = 1,
                            modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE)
                        )
                    }

                    Spacer(Modifier.height(4.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LcdBadge("${activeTrack?.bitrateKbps ?: 0}", "kbps")
                        LcdBadge("${activeTrack?.sampleRateKhz ?: 0}", "kHz")
                        Spacer(Modifier.weight(1f))
                        val modeBadge = when {
                            activeTrack?.isStream == true -> "RADIO"
                            activeTrack?.isVideo == true -> "VIDEO"
                            else -> "STEREO"
                        }
                        Text(
                            text = modeBadge,
                            color = if (activeTrack != null) WinampColors.NeonGreen else WinampColors.DimGreen,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp
                        )
                    }

                    Spacer(Modifier.height(5.dp))

                    // Classic Winamp Green-Yellow-Red Volume Bar
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "VOL",
                            color = Color(0xFFB7BED6),
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.sp
                        )
                        Spacer(Modifier.width(4.dp))
                        WinampVolumeBar(
                            volume = volume,
                            onVolumeChange = onVolumeChange,
                            modifier = Modifier
                                .weight(1f)
                                .height(16.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(6.dp))

            // Custom Classic Winamp Rectangular Beveled Seek Bar
            val progress = if (isDraggingSeek) {
                dragFraction
            } else {
                (positionMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
            }
            WinampSeekBar(
                progress = progress,
                enabled = activeTrack?.isStream != true,
                onDrag = { frac ->
                    isDraggingSeek = true
                    dragFraction = frac
                },
                onCommit = { frac ->
                    onSeek((frac * safeDuration).toLong())
                    isDraggingSeek = false
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(20.dp)
            )

            Spacer(Modifier.height(5.dp))

            // Transport Controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                WinampButton("|<", onPrev, Modifier.weight(1f))
                WinampButton("▶", onPlay, Modifier.weight(1f), active = isPlaying)
                WinampButton("||", onPause, Modifier.weight(1f))
                WinampButton("■", onStop, Modifier.weight(1f))
                WinampButton(">|", onNext, Modifier.weight(1f))
                WinampButton("⏏", onAddFiles, Modifier.weight(1f))
            }

            Spacer(Modifier.height(4.dp))

            // Mode Toggles (SHUF, REP, EQ, VID)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                WinampButton("SHUF", onToggleShuffle, Modifier.weight(1f), active = shuffleEnabled, fontSize = 10.sp)
                WinampButton("REP", onToggleRepeat, Modifier.weight(1f), active = repeatEnabled, fontSize = 10.sp)
                WinampButton("EQ", onToggleEqWindow, Modifier.weight(1f), active = showEq, fontSize = 10.sp)
                WinampButton("VID", onToggleVideo, Modifier.weight(1f), active = showVideo, fontSize = 10.sp)
            }
        }

        // ============================================================
        // WINDOW 2: COLLAPSIBLE CLASSIC WINAMP GRAPHIC EQUALIZER (EQ)
        // ============================================================
        if (showEq) {
            Spacer(Modifier.height(6.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(WinampColors.ChassisDark)
                    .winampBevel(recessed = false)
                    .padding(4.dp)
            ) {
                WinampTitleBar("RETRO-AMP EQUALIZER")
                Spacer(Modifier.height(4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    WinampButton("ON", onToggleEqEnabled, active = eqEnabled, fontSize = 10.sp)
                    WinampButton("PRESET: $eqPresetName", onCycleEqPreset, fontSize = 10.sp)
                    Spacer(Modifier.width(4.dp))
                    EqCurvePreview(
                        levels = eqBandLevels,
                        enabled = eqEnabled,
                        modifier = Modifier
                            .weight(1f)
                            .height(24.dp)
                            .background(WinampColors.LcdBlack)
                            .winampBevel(recessed = true)
                    )
                }

                Spacer(Modifier.height(6.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(92.dp)
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    eqBandLabels.forEachIndexed { idx, label ->
                        val level = eqBandLevels.getOrElse(idx) { 0f }
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.weight(1f)
                        ) {
                            WinampVerticalSlider(
                                value = level,
                                onValueChange = { v -> onEqBandChange(idx, v) },
                                modifier = Modifier
                                    .width(26.dp)
                                    .weight(1f)
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = label,
                                color = if (eqEnabled) WinampColors.NeonGreen else WinampColors.DimGreen,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 9.sp,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        // ============================================================
        // WINDOW 3: COLLAPSIBLE VIDEO DECK (FOR MUSIC VIDEOS)
        // ============================================================
        if (showVideo) {
            Spacer(Modifier.height(6.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(WinampColors.ChassisDark)
                    .winampBevel(recessed = false)
                    .padding(4.dp)
            ) {
                WinampTitleBar("RETRO-AMP VIDEO")
                Spacer(Modifier.height(4.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(185.dp)
                        .background(WinampColors.LcdBlack)
                        .winampBevel(recessed = true),
                    contentAlignment = Alignment.Center
                ) {
                    if (player != null) {
                        var playerViewRef by remember { mutableStateOf<PlayerView?>(null) }
                        DisposableEffect(player) {
                            onDispose {
                                playerViewRef?.player = null
                            }
                        }
                        AndroidView(
                            factory = { ctx ->
                                PlayerView(ctx).apply {
                                    useController = false
                                    this.player = player
                                    playerViewRef = this
                                }
                            },
                            update = { view ->
                                if (view.player !== player) {
                                    view.player = player
                                }
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Text(
                            text = "NO VIDEO ACTIVE",
                            color = WinampColors.DimGreen,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(6.dp))

        // ============================================================
        // WINDOW 4: CLASSIC WINAMP PLAYLIST EDITOR
        // ============================================================
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .background(WinampColors.ChassisDark)
                .winampBevel(recessed = false)
                .padding(4.dp)
        ) {
            WinampTitleBar("RETRO-AMP PLAYLIST")
            Spacer(Modifier.height(4.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .background(WinampColors.LcdBlack)
                    .winampBevel(recessed = true)
                    .padding(4.dp)
            ) {
                if (tracks.isEmpty()) {
                    Text(
                        text = "Playlist is empty.\nTap + ADD for local phone files, or + URL for direct audio links & Internet Radio.\nDuplicates are blocked automatically via SHA-256.",
                        color = WinampColors.DimGreen,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(12.dp)
                    )
                } else {
                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                        itemsIndexed(tracks, key = { _, t -> t.sha256 }) { idx, track ->
                            val isCurrent = idx == currentIndex
                            val isSelected = idx == selectedIndex
                            val rowBg = if (isSelected) WinampColors.PlaylistActiveBg else Color.Transparent
                            val textColor = if (isCurrent) WinampColors.PlaylistActiveText else WinampColors.PlaylistText
                            val prefix = when {
                                track.isStream -> "[RADIO] "
                                track.isVideo -> "[VID] "
                                else -> ""
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(rowBg)
                                    .clickable {
                                        if (isSelected) {
                                            onPlayTrack(idx)
                                        } else {
                                            onSelectTrack(idx)
                                        }
                                    }
                                    .padding(horizontal = 6.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${idx + 1}. $prefix${track.displayLabel}",
                                    color = textColor,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = if (track.isStream) "LIVE" else formatTime(track.durationMs),
                                    color = textColor,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(4.dp))

            // Bottom Playlist Utility Bar
            val totalMs = tracks.filterNot { it.isStream }.sumOf { it.durationMs }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                WinampButton(if (isImporting) "WAIT.." else "+ ADD", onAddFiles, active = isImporting, fontSize = 10.sp)
                WinampButton("+ URL", onOpenUrlDialog, active = showUrlDialog, fontSize = 10.sp)
                WinampButton("- REM", onDeleteSelected, fontSize = 10.sp)
                Spacer(Modifier.weight(1f))
                Box(
                    modifier = Modifier
                        .background(WinampColors.LcdBlack)
                        .winampBevel(recessed = true)
                        .padding(horizontal = 5.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "${tracks.size} TRK / ${formatTime(totalMs)}",
                        color = WinampColors.NeonGreen,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp
                    )
                }
            }
        }
    }

    // Delete Confirmation Dialog
    if (pendingDeleteTrack != null) {
        AlertDialog(
            onDismissRequest = onDismissDelete,
            containerColor = WinampColors.ChassisDark,
            title = {
                Text(
                    text = "DELETE TRACK?",
                    color = WinampColors.TitleBarGold,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
            },
            text = {
                val scope = if (pendingDeleteTrack.isStream) "your playlist" else "your playlist and phone storage"
                Text(
                    text = "Remove \"${pendingDeleteTrack.displayLabel}\" from $scope?",
                    color = WinampColors.NeonGreen,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp
                )
            },
            confirmButton = {
                WinampButton("DELETE", { onConfirmDelete(pendingDeleteTrack) }, active = true, fontSize = 11.sp)
            },
            dismissButton = {
                WinampButton("CANCEL", onDismissDelete, fontSize = 11.sp)
            }
        )
    }

    // + URL Direct Download & Internet Radio Dialog
    if (showUrlDialog) {
        var urlInput by remember { mutableStateOf("") }
        var nameInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = onDismissUrlDialog,
            containerColor = WinampColors.ChassisDark,
            title = {
                Text(
                    text = "OPEN URL / INTERNET RADIO",
                    color = WinampColors.TitleBarGold,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Paste a direct .mp3/.opus/.mp4 file link to save offline, or an Internet Radio stream URL:",
                        color = Color(0xFFD0D6EA),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp
                    )
                    OutlinedTextField(
                        value = urlInput,
                        onValueChange = { urlInput = it },
                        singleLine = true,
                        label = { Text("https://...", fontFamily = FontFamily.Monospace, fontSize = 11.sp) },
                        textStyle = TextStyle(color = WinampColors.NeonGreen, fontFamily = FontFamily.Monospace, fontSize = 12.sp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = WinampColors.NeonGreen,
                            unfocusedBorderColor = WinampColors.BevelLight,
                            focusedLabelColor = WinampColors.NeonGreen,
                            unfocusedLabelColor = Color(0xFF9AA2BE),
                            focusedContainerColor = WinampColors.LcdBlack,
                            unfocusedContainerColor = WinampColors.LcdBlack
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        singleLine = true,
                        label = { Text("Title / Station (optional)", fontFamily = FontFamily.Monospace, fontSize = 11.sp) },
                        textStyle = TextStyle(color = WinampColors.NeonGreen, fontFamily = FontFamily.Monospace, fontSize = 12.sp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = WinampColors.NeonGreen,
                            unfocusedBorderColor = WinampColors.BevelLight,
                            focusedLabelColor = WinampColors.NeonGreen,
                            unfocusedLabelColor = Color(0xFF9AA2BE),
                            focusedContainerColor = WinampColors.LcdBlack,
                            unfocusedContainerColor = WinampColors.LcdBlack
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    WinampButton(
                        label = "SAMPLE: SOMAFM GROOVE SALAD",
                        onClick = {
                            urlInput = "https://ice1.somafm.com/groovesalad-128-mp3"
                            nameInput = "SomaFM Groove Salad"
                        },
                        fontSize = 10.sp,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    WinampButton(
                        label = "SAVE FILE",
                        onClick = {
                            if (urlInput.isNotBlank()) onDownloadUrl(urlInput, nameInput)
                        },
                        active = true,
                        fontSize = 10.sp
                    )
                    WinampButton(
                        label = "ADD RADIO",
                        onClick = {
                            if (urlInput.isNotBlank()) onAddRadioStream(urlInput, nameInput)
                        },
                        fontSize = 10.sp
                    )
                }
            },
            dismissButton = {
                WinampButton("CANCEL", onDismissUrlDialog, fontSize = 10.sp)
            }
        )
    }
}

@Composable
private fun WinampSeekBar(
    progress: Float,
    enabled: Boolean,
    onDrag: (Float) -> Unit,
    onCommit: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    var latestFrac by remember { mutableFloatStateOf(progress) }
    val clamped = progress.coerceIn(0f, 1f)

    Box(
        modifier = modifier
            .background(WinampColors.LcdBlack)
            .winampBevel(recessed = true)
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectTapGestures { offset ->
                    val frac = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    latestFrac = frac
                    onCommit(frac)
                }
            }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        val frac = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                        latestFrac = frac
                        onDrag(frac)
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        val frac = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                        latestFrac = frac
                        onDrag(frac)
                    },
                    onDragEnd = { onCommit(latestFrac) },
                    onDragCancel = { onCommit(latestFrac) }
                )
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val grooveY = size.height / 2f
            drawLine(WinampColors.DimGreen, Offset(4f, grooveY), Offset(size.width - 4f, grooveY), strokeWidth = 3f)
            val fillEnd = 4f + (size.width - 8f) * clamped
            drawLine(WinampColors.NeonGreen, Offset(4f, grooveY), Offset(fillEnd, grooveY), strokeWidth = 3f)

            val thumbW = 28f
            val thumbH = size.height - 4f
            val thumbX = (clamped * (size.width - thumbW - 4f) + 2f).coerceIn(2f, size.width - thumbW - 2f)
            val thumbY = 2f

            // Classic rectangular beveled Winamp metal thumb
            drawRect(WinampColors.ButtonFace, Offset(thumbX, thumbY), Size(thumbW, thumbH))
            drawLine(WinampColors.BevelLight, Offset(thumbX, thumbY), Offset(thumbX + thumbW, thumbY), 2f)
            drawLine(WinampColors.BevelLight, Offset(thumbX, thumbY), Offset(thumbX, thumbY + thumbH), 2f)
            drawLine(WinampColors.BevelDark, Offset(thumbX, thumbY + thumbH), Offset(thumbX + thumbW, thumbY + thumbH), 2f)
            drawLine(WinampColors.BevelDark, Offset(thumbX + thumbW, thumbY), Offset(thumbX + thumbW, thumbY + thumbH), 2f)
            // Center grip notch
            drawLine(WinampColors.AmberPeak, Offset(thumbX + thumbW / 2f, thumbY + 4f), Offset(thumbX + thumbW / 2f, thumbY + thumbH - 4f), 2f)
        }
    }
}

@Composable
private fun WinampVolumeBar(
    volume: Float,
    onVolumeChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val clamped = volume.coerceIn(0f, 1f)
    Box(
        modifier = modifier
            .background(WinampColors.LcdBlack)
            .winampBevel(recessed = true)
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val frac = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    onVolumeChange(frac)
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    val frac = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    onVolumeChange(frac)
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val fillColor = when {
                clamped > 0.80f -> WinampColors.RedPeak
                clamped > 0.50f -> WinampColors.AmberPeak
                else -> WinampColors.NeonGreen
            }
            val fillW = (size.width - 4f) * clamped
            drawRect(fillColor, Offset(2f, 3f), Size(fillW, size.height - 6f))

            val thumbW = 14f
            val thumbX = (clamped * (size.width - thumbW - 2f) + 1f).coerceIn(1f, size.width - thumbW - 1f)
            drawRect(WinampColors.ButtonFace, Offset(thumbX, 1f), Size(thumbW, size.height - 2f))
            drawLine(WinampColors.BevelLight, Offset(thumbX, 1f), Offset(thumbX + thumbW, 1f), 1.5f)
            drawLine(WinampColors.BevelDark, Offset(thumbX, size.height - 1f), Offset(thumbX + thumbW, size.height - 1f), 1.5f)
        }
    }
}

@Composable
private fun WinampVerticalSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val norm = ((value + 1f) / 2f).coerceIn(0f, 1f)
    Box(
        modifier = modifier
            .background(WinampColors.LcdBlack)
            .winampBevel(recessed = true)
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val frac = 1f - (offset.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                    onValueChange(frac * 2f - 1f)
                }
            }
            .pointerInput(Unit) {
                detectVerticalDragGestures { change, _ ->
                    change.consume()
                    val frac = 1f - (change.position.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                    onValueChange(frac * 2f - 1f)
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val midX = size.width / 2f
            val barColor = when {
                norm > 0.78f -> WinampColors.RedPeak
                norm > 0.52f -> WinampColors.AmberPeak
                else -> WinampColors.NeonGreen
            }
            val fillTop = size.height * (1f - norm)
            drawLine(WinampColors.DimGreen, Offset(midX, 4f), Offset(midX, size.height - 4f), strokeWidth = 4f)
            drawLine(barColor, Offset(midX, fillTop), Offset(midX, size.height - 4f), strokeWidth = 4f)

            val thumbH = 14f
            val thumbY = ((1f - norm) * (size.height - thumbH - 2f) + 1f).coerceIn(1f, size.height - thumbH - 1f)
            drawRect(WinampColors.ButtonFace, Offset(2f, thumbY), Size(size.width - 4f, thumbH))
            drawLine(WinampColors.BevelLight, Offset(2f, thumbY), Offset(size.width - 2f, thumbY), 1.5f)
            drawLine(WinampColors.BevelDark, Offset(2f, thumbY + thumbH), Offset(size.width - 2f, thumbY + thumbH), 1.5f)
        }
    }
}

@Composable
private fun EqCurvePreview(
    levels: List<Float>,
    enabled: Boolean,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val midY = size.height / 2f
        drawLine(WinampColors.DimGreen, Offset(2f, midY), Offset(size.width - 2f, midY), strokeWidth = 1f)
        if (levels.size >= 2) {
            val path = Path()
            val step = (size.width - 8f) / (levels.size - 1)
            levels.forEachIndexed { i, lvl ->
                val x = 4f + i * step
                val y = midY - (lvl.coerceIn(-1f, 1f) * (size.height * 0.40f))
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(
                path = path,
                color = if (enabled) WinampColors.NeonGreen else WinampColors.DimGreen,
                style = Stroke(width = 2f)
            )
        }
    }
}

@Composable
private fun WinampTitleBar(title: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(WinampColors.TitleBarActive)
            .padding(horizontal = 6.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = "═══ $title ═══",
            color = WinampColors.TitleBarGold,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 10.sp
        )
        Text(
            text = "■",
            color = WinampColors.BevelLight,
            fontSize = 9.sp
        )
    }
}

@Composable
private fun LcdBadge(value: String, unit: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .background(WinampColors.LcdBlack)
                .winampBevel(recessed = true)
                .padding(horizontal = 4.dp, vertical = 1.dp)
        ) {
            Text(
                text = value,
                color = WinampColors.NeonGreen,
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp
            )
        }
        Spacer(Modifier.width(2.dp))
        Text(
            text = unit,
            color = Color(0xFFB7BED6),
            fontFamily = FontFamily.Monospace,
            fontSize = 9.sp
        )
    }
}

@Composable
private fun SpectrumAnalyzer(
    isPlaying: Boolean,
    oscilloscopeMode: Boolean,
    modifier: Modifier = Modifier
) {
    val barCount = 16
    val bars = remember { mutableStateListOf<Float>().apply { repeat(barCount) { add(0.08f) } } }
    val peaks = remember { mutableStateListOf<Float>().apply { repeat(barCount) { add(0.08f) } } }
    var phase by remember { mutableStateOf(0f) }

    LaunchedEffect(isPlaying) {
        while (true) {
            if (isPlaying) {
                phase += 0.45f
                for (i in 0 until barCount) {
                    val target = (0.18f + Random.nextFloat() * 0.82f) * (1f - i * 0.02f)
                    bars[i] = (bars[i] * 0.45f + target * 0.55f).coerceIn(0.08f, 1f)
                    if (bars[i] >= peaks[i]) {
                        peaks[i] = bars[i]
                    } else {
                        peaks[i] = (peaks[i] - 0.04f).coerceAtLeast(bars[i])
                    }
                }
            } else {
                for (i in 0 until barCount) {
                    bars[i] = (bars[i] * 0.7f).coerceAtLeast(0.05f)
                    peaks[i] = (peaks[i] * 0.85f).coerceAtLeast(0.05f)
                }
            }
            delay(70L)
        }
    }

    Canvas(modifier = modifier) {
        if (oscilloscopeMode) {
            val midY = size.height / 2f
            val step = size.width / 24f
            var prev = Offset(0f, midY)
            for (i in 1..24) {
                val amp = if (isPlaying) (size.height * 0.42f) else 1f
                val y = midY + sin(phase + i * 0.7f) * amp * (0.6f + 0.4f * sin(phase * 0.5f + i))
                val next = Offset(i * step, y)
                drawLine(WinampColors.NeonGreen, prev, next, strokeWidth = 2f)
                prev = next
            }
        } else {
            val gap = 2f
            val barWidth = (size.width - gap * (barCount - 1)) / barCount
            for (i in 0 until barCount) {
                val level = bars[i]
                val barHeight = size.height * level
                val left = i * (barWidth + gap)
                val top = size.height - barHeight
                val barColor = when {
                    level > 0.82f -> WinampColors.RedPeak
                    level > 0.55f -> WinampColors.AmberPeak
                    else -> WinampColors.NeonGreen
                }
                drawRect(
                    color = barColor,
                    topLeft = Offset(left, top),
                    size = Size(barWidth, barHeight)
                )
                val peakY = (size.height - size.height * peaks[i]).coerceIn(0f, size.height - 2f)
                drawRect(
                    color = Color.White,
                    topLeft = Offset(left, peakY),
                    size = Size(barWidth, 2f)
                )
            }
        }
    }
}

private fun formatTime(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return "%02d:%02d".format(mins, secs)
}
