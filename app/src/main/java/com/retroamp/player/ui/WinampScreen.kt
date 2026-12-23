package com.retroamp.player.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.Slider
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.SliderDefaults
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
    shuffleEnabled: Boolean,
    repeatEnabled: Boolean,
    showVideo: Boolean,
    isImporting: Boolean,
    pendingDeleteTrack: Track?,
    player: Player?,
    onSelectTrack: (Int) -> Unit,
    onPlayTrack: (Int) -> Unit,
    onPrev: () -> Unit,
    onPlay: () -> Unit,
    onPause: () -> Unit,
    onStop: () -> Unit,
    onNext: () -> Unit,
    onSeek: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onToggleRepeat: () -> Unit,
    onToggleVideo: () -> Unit,
    onAddFiles: () -> Unit,
    onDeleteSelected: () -> Unit,
    onConfirmDelete: (Track) -> Unit,
    onDismissDelete: () -> Unit
) {
    val activeTrack = tracks.getOrNull(currentIndex)
    var oscMode by remember { mutableStateOf(false) }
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
            WinampTitleBar("RETRO-AMP v1.0.4")
            Spacer(Modifier.height(4.dp))

            // LCD Row: Timer + Spectrum Analyzer on left, Marquee + Badges on right
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Recessed Black LCD + Spectrum Box
                Column(
                    modifier = Modifier
                        .width(142.dp)
                        .background(WinampColors.LcdBlack)
                        .winampBevel(recessed = true)
                        .clickable { oscMode = !oscMode }
                        .padding(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isPlaying) "▶" else "■",
                            color = if (isPlaying) WinampColors.NeonGreen else WinampColors.AmberPeak,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp
                        )
                        Text(
                            text = formatTime(displayPositionMs),
                            color = WinampColors.NeonGreen,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    SpectrumAnalyzer(
                        isPlaying = isPlaying,
                        oscilloscopeMode = oscMode,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(26.dp)
                    )
                }

                Spacer(Modifier.width(6.dp))

                // Right Display: Scrolling Marquee + Bitrate/Sample Rate Badges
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
                            activeTrack != null -> "${currentIndex + 1}. ${activeTrack.displayLabel} (${formatTime(activeTrack.durationMs)})   ***   "
                            else -> "RETRO-AMP OFFLINE PLAYER - TAP + ADD TO IMPORT AUDIO OR VIDEO   ***   "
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

                    Spacer(Modifier.height(5.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LcdBadge("${activeTrack?.bitrateKbps ?: 0}", "kbps")
                        LcdBadge("${activeTrack?.sampleRateKhz ?: 0}", "kHz")
                        Spacer(Modifier.weight(1f))
                        Text(
                            text = if (activeTrack?.isVideo == true) "VIDEO" else "STEREO",
                            color = if (activeTrack != null) WinampColors.NeonGreen else WinampColors.DimGreen,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp
                        )
                    }
                }
            }

            Spacer(Modifier.height(4.dp))

            // Seek Slider (smooth drag, seeks on release)
            val progress = if (isDraggingSeek) {
                dragFraction
            } else {
                (positionMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
            }
            Slider(
                value = progress,
                onValueChange = { frac ->
                    isDraggingSeek = true
                    dragFraction = frac.coerceIn(0f, 1f)
                },
                onValueChangeFinished = {
                    onSeek((dragFraction * safeDuration).toLong())
                    isDraggingSeek = false
                },
                colors = SliderDefaults.colors(
                    thumbColor = WinampColors.AmberPeak,
                    activeTrackColor = WinampColors.NeonGreen,
                    inactiveTrackColor = WinampColors.LcdBlack
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(28.dp)
            )

            Spacer(Modifier.height(4.dp))

            // Transport Controls + Toggles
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

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                WinampButton("SHUF", onToggleShuffle, Modifier.weight(1f), active = shuffleEnabled, fontSize = 11.sp)
                WinampButton("REP", onToggleRepeat, Modifier.weight(1f), active = repeatEnabled, fontSize = 11.sp)
                WinampButton("VID", onToggleVideo, Modifier.weight(1f), active = showVideo, fontSize = 11.sp)
            }
        }

        // ============================================================
        // WINDOW 2: COLLAPSIBLE VIDEO DECK (FOR MUSIC VIDEOS)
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
                        .height(190.dp)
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
        // WINDOW 3: CLASSIC WINAMP PLAYLIST EDITOR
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
                        text = "Playlist is empty.\nTap + ADD below to import audio or music videos from your phone.\nDuplicates are blocked automatically via SHA-256.",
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
                            val rowBg = when {
                                isSelected -> WinampColors.PlaylistActiveBg
                                else -> Color.Transparent
                            }
                            val textColor = when {
                                isCurrent -> WinampColors.PlaylistActiveText
                                else -> WinampColors.PlaylistText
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
                                    text = "${idx + 1}. ${if (track.isVideo) "[VID] " else ""}${track.displayLabel}",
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
                                    text = formatTime(track.durationMs),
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
            val totalMs = tracks.sumOf { it.durationMs }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                WinampButton(if (isImporting) "WAIT.." else "+ ADD", onAddFiles, active = isImporting, fontSize = 11.sp)
                WinampButton("- REM", onDeleteSelected, fontSize = 11.sp)
                Spacer(Modifier.weight(1f))
                Box(
                    modifier = Modifier
                        .background(WinampColors.LcdBlack)
                        .winampBevel(recessed = true)
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "${tracks.size} TRK / ${formatTime(totalMs)}",
                        color = WinampColors.NeonGreen,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp
                    )
                }
            }
        }
    }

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
                Text(
                    text = "Permanently remove \"${pendingDeleteTrack.displayLabel}\" from your playlist and phone storage?",
                    color = WinampColors.NeonGreen,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp
                )
            },
            confirmButton = {
                WinampButton(
                    label = "DELETE",
                    onClick = { onConfirmDelete(pendingDeleteTrack) },
                    active = true,
                    fontSize = 11.sp
                )
            },
            dismissButton = {
                WinampButton(
                    label = "CANCEL",
                    onClick = onDismissDelete,
                    fontSize = 11.sp
                )
            }
        )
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
