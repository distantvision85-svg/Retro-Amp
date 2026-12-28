package com.retroamp.player.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.retroamp.player.R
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.retroamp.player.data.Track
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private fun formatConceptTime(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return "%02d:%02d".format(mins, secs)
}

// ============================================================================
// CONCEPT PLAYER 4: HARLEQUIN RIOT (Obsidian-Violet Jester Punk)
// ============================================================================
@Composable
internal fun HarlequinRiotPlayer(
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
    eqEnabled: Boolean,
    eqBandLevels: List<Float>,
    liveBands: List<Float>,
    animPhase: Float,
    showChat: Boolean,
    playlistListState: LazyListState,
    onSelectTrack: (Int) -> Unit,
    onPlayTrack: (Int) -> Unit,
    onPrev: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onSeek: (Float) -> Unit,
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
    val pinkNeon = Color(0xFFFF3DA5)
    val violetNeon = Color(0xFFA252FF)
    val shellBg = Color(0xFF120D1A)
    val panelBg = Color(0xFF191224)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A0710))
            .systemBarsPadding()
            .padding(6.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(24.dp))
                .background(Brush.verticalGradient(listOf(Color(0xFF1A1226), shellBg, Color(0xFF0E0A16))))
                .border(1.5.dp, Brush.linearGradient(listOf(pinkNeon.copy(alpha = 0.7f), violetNeon.copy(alpha = 0.7f))), RoundedCornerShape(24.dp))
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // HEADER: Diamond Emblem + Jester-Skull Crest + Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF231834))
                        .border(1.dp, violetNeon.copy(alpha = 0.55f), CircleShape)
                        .clickable { onOpenPrefs() },
                    contentAlignment = Alignment.Center
                ) {
                    Text("❖", color = Color(0xFFD5A6FF), fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Canvas(modifier = Modifier.size(22.dp)) {
                        drawMiniJesterSkull(center, size.minDimension * 0.44f, pinkNeon, violetNeon)
                    }
                    Text(
                        text = "ULTRA-AMP",
                        color = Color(0xFFF6E8FF),
                        fontFamily = FontFamily.SansSerif,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 15.sp,
                        letterSpacing = 1.8.sp
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(if (showChat) pinkNeon.copy(alpha = 0.25f) else Color(0xFF231834))
                            .border(1.dp, if (showChat) pinkNeon else violetNeon.copy(alpha = 0.45f), CircleShape)
                            .clickable { onToggleChat() },
                        contentAlignment = Alignment.Center
                    ) {
                        Text("💬", fontSize = 12.sp)
                    }
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF231834))
                            .border(1.dp, pinkNeon.copy(alpha = 0.5f), CircleShape)
                            .clickable { onCloseApp() },
                        contentAlignment = Alignment.Center
                    ) {
                        Text("✕", color = Color(0xFFFF9BD0), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            // CHECKERBOARD VISUALIZER WINDOW WITH RADIAL RING SPECTRUM + JESTER MASCOT + BOTTOM BARS
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(176.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFF140E1E))
                    .border(1.5.dp, Brush.linearGradient(listOf(pinkNeon.copy(alpha = 0.55f), violetNeon.copy(alpha = 0.65f))), RoundedCornerShape(16.dp))
                    .clickable { onOpenFullscreenVis() }
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    // Subtle dark checkerboard backdrop
                    val cell = 24f
                    var y = 0f
                    var row = 0
                    while (y < size.height) {
                        var x = 0f
                        var col = 0
                        while (x < size.width) {
                            if ((row + col) % 2 == 0) {
                                drawRect(Color(0xFF1C1429), Offset(x, y), Size(cell, cell))
                            }
                            x += cell
                            col++
                        }
                        y += cell
                        row++
                    }

                    val cx = size.width / 2f
                    val cy = size.height * 0.43f
                    val baseR = size.minDimension * 0.28f

                    // Soft radial aura behind mascot
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(pinkNeon.copy(alpha = 0.34f), violetNeon.copy(alpha = 0.16f), Color.Transparent),
                            center = Offset(cx, cy),
                            radius = baseR * 2.1f
                        ),
                        radius = baseR * 2.1f,
                        center = Offset(cx, cy)
                    )

                    // Horizontal laser flare
                    drawLine(
                        brush = Brush.horizontalGradient(listOf(Color.Transparent, pinkNeon.copy(alpha = 0.65f), violetNeon.copy(alpha = 0.65f), Color.Transparent)),
                        start = Offset(size.width * 0.08f, cy),
                        end = Offset(size.width * 0.92f, cy),
                        strokeWidth = 2.5f
                    )

                    // Circular radial spectrum rays (48 rays)
                    val rayCount = 48
                    for (i in 0 until rayCount) {
                        val angle = (i.toFloat() / rayCount) * (2f * PI.toFloat()) + animPhase * 0.08f
                        val bandVal = liveBands[i % liveBands.size]
                        val rayLen = 8f + bandVal * (baseR * 0.72f)
                        val sx = cx + cos(angle) * (baseR * 0.96f)
                        val sy = cy + sin(angle) * (baseR * 0.96f)
                        val ex = cx + cos(angle) * (baseR * 0.96f + rayLen)
                        val ey = cy + sin(angle) * (baseR * 0.96f + rayLen)
                        val rayColor = if (i % 2 == 0) pinkNeon else violetNeon
                        drawLine(rayColor.copy(alpha = 0.9f), Offset(sx, sy), Offset(ex, ey), strokeWidth = 3.2f, cap = StrokeCap.Round)
                    }

                    // Glowing concentric rings
                    drawCircle(pinkNeon.copy(alpha = 0.8f), baseR * 0.94f, Offset(cx, cy), style = Stroke(2.2f))
                    drawCircle(Color(0xFF120B1C), baseR * 0.88f, Offset(cx, cy))

                    // Inner dark halo backing for HD Jester-Kitty mascot

                    // Bottom full-width neon pink-to-violet spectrum bars
                    val barCount = 32
                    val barW = size.width / barCount
                    val bottomY = size.height - 4f
                    val maxBarH = size.height * 0.28f
                    for (i in 0 until barCount) {
                        val b = liveBands[i % liveBands.size]
                        val sym = 0.65f + 0.35f * sin(i * 0.45f + animPhase * 0.5f)
                        val h = (b * maxBarH * sym).coerceIn(5f, maxBarH)
                        val bx = i * barW + 2f
                        drawRoundRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(pinkNeon, violetNeon, Color(0xFF4C228A)),
                                startY = bottomY - h,
                                endY = bottomY
                            ),
                            topLeft = Offset(bx, bottomY - h),
                            size = Size((barW - 4f).coerceAtLeast(2f), h),
                            cornerRadius = CornerRadius(3f, 3f)
                        )
                    }
                }
                Image(
                    painter = painterResource(id = R.drawable.player_harlequin_mascot),
                    contentDescription = "Harlequin Riot Mascot",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 18.dp)
                        .size(104.dp)
                )
            }

            // TRACK TITLE + ARTIST + GLOWING SKULL-BOW SEEKBAR
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = "NOW PLAYING",
                    color = Color(0xFF9E87BD),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 8.sp,
                    letterSpacing = 1.6.sp
                )
                Text(
                    text = (activeTrack?.title ?: "HARLEQUIN RIOT").uppercase(),
                    color = Color.White,
                    fontFamily = FontFamily.SansSerif,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 15.sp,
                    maxLines = 1,
                    modifier = Modifier.basicMarquee()
                )
                Text(
                    text = (activeTrack?.artist?.ifBlank { "ULTRA-AMP • HARLEQUIN EDITION" } ?: "ADD TRACKS TO PLAY").uppercase(),
                    color = Color(0xFFFF66A6),
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                // Seekbar with skull-bow thumb
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(24.dp)
                        .pointerInput(durationMs) {
                            detectTapGestures { pos ->
                                onSeek((pos.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f))
                            }
                        }
                        .pointerInput(durationMs) {
                            detectHorizontalDragGestures { change, _ ->
                                change.consume()
                                onSeek((change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f))
                            }
                        }
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val cy = size.height / 2f
                        val thumbX = (size.width * progress).coerceIn(12f, size.width - 12f)
                        drawLine(Color(0xFF2E2242), Offset(8f, cy), Offset(size.width - 8f, cy), strokeWidth = 6f, cap = StrokeCap.Round)
                        drawLine(
                            brush = Brush.horizontalGradient(listOf(violetNeon, pinkNeon)),
                            start = Offset(8f, cy),
                            end = Offset(thumbX, cy),
                            strokeWidth = 6f,
                            cap = StrokeCap.Round
                        )
                        drawCircle(pinkNeon.copy(alpha = 0.35f), 13f, Offset(thumbX, cy))
                        drawMiniJesterSkull(Offset(thumbX, cy), 9.5f, pinkNeon, violetNeon)
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(formatConceptTime(positionMs), color = Color(0xFFAE9AC7), fontFamily = FontFamily.Monospace, fontSize = 9.sp)
                    val rem = if (activeTrack?.isStream == true) "LIVE" else "-${formatConceptTime((durationMs - positionMs).coerceAtLeast(0L))}"
                    Text(rem, color = Color(0xFFAE9AC7), fontFamily = FontFamily.Monospace, fontSize = 9.sp)
                }
            }

            // TRANSPORT DECK: Pill Center PLAY/PAUSE + Neon-Rimmed Round Keys
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                HarlequinRoundKey("🔀", active = shuffleEnabled, onClick = onToggleShuffle)
                HarlequinRoundKey("⏮", active = false, onClick = onPrev)
                Box(
                    modifier = Modifier
                        .width(74.dp)
                        .height(42.dp)
                        .clip(RoundedCornerShape(21.dp))
                        .background(Brush.verticalGradient(listOf(Color(0xFF3E245E), Color(0xFF1D1030))))
                        .border(2.dp, Brush.linearGradient(listOf(pinkNeon, violetNeon)), RoundedCornerShape(21.dp))
                        .clickable { onPlayPause() },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (isPlaying) "⏸" else "▶",
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
                HarlequinRoundKey("⏭", active = false, onClick = onNext)
                HarlequinRoundKey("🔁", active = repeatOneEnabled, onClick = onToggleRepeat)
            }

            // 5-BAND FILIGREE EQUALIZER RACK
            val eqIndices = listOf(0, 2, 4, 6, 9)
            val eqLabels = listOf("60Hz", "230Hz", "910Hz", "4kHz", "14kHz")
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(panelBg)
                    .border(1.dp, violetNeon.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("5-BAND EQUALIZER", color = Color(0xFFD6B9F7), fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 8.5.sp)
                    Text(
                        text = if (eqEnabled) "EQ: ON" else "EQ: BYPASS",
                        color = if (eqEnabled) pinkNeon else Color(0xFF7B6A94),
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 8.5.sp,
                        modifier = Modifier.clickable { onToggleEqEnabled() }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth().height(72.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    eqIndices.forEachIndexed { i, bandIdx ->
                        val lvl = eqBandLevels.getOrElse(bandIdx) { 0f }
                        ConceptVerticalSlider(
                            label = eqLabels[i],
                            value = lvl,
                            trackBg = Color(0xFF281D3A),
                            fillTop = pinkNeon,
                            fillBottom = violetNeon,
                            thumbColor = Color(0xFFE6C8FF),
                            thumbBorder = pinkNeon,
                            labelColor = Color(0xFFBBA4D9),
                            pawThumb = false,
                            onValueChange = { onEqBandChange(bandIdx, it) },
                            modifier = Modifier.weight(1f).fillMaxHeight()
                        )
                    }
                }
            }

            // COMPACT DARK QUEUE + BOTTOM 4-TAB DOCK
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF140E1F))
                    .border(1.dp, violetNeon.copy(alpha = 0.3f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 8.dp, vertical = 5.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("QUEUE (${indexedTracks.size})", color = Color(0xFFCBB1EB), fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 8.5.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("+FILES", color = pinkNeon, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 8.5.sp, modifier = Modifier.clickable { onAddFiles() })
                        Text("SCAN", color = Color(0xFFCC99FF), fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 8.5.sp, modifier = Modifier.clickable { onOpenDeviceScanner() })
                        Text("URL", color = Color(0xFFCC99FF), fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 8.5.sp, modifier = Modifier.clickable { onOpenUrlDialog() })
                        Text("LISTS", color = Color(0xFFCC99FF), fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 8.5.sp, modifier = Modifier.clickable { onOpenPlaylistDialog() })
                    }
                }
                Spacer(Modifier.height(3.dp))
                LazyColumn(state = playlistListState, modifier = Modifier.fillMaxWidth().weight(1f)) {
                    items(indexedTracks, key = { it.second.sha256 + "_" + it.first }) { (idx, tr) ->
                        val isCur = idx == currentIndex
                        val isSel = idx == selectedIndex
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (isCur) pinkNeon.copy(alpha = 0.18f) else if (isSel) Color(0xFF231836) else Color.Transparent)
                                .clickable {
                                    onSelectTrack(idx)
                                    onPlayTrack(idx)
                                }
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "%02d.".format(idx + 1),
                                color = if (isCur) pinkNeon else Color(0xFF83709E),
                                fontFamily = FontFamily.Monospace,
                                fontSize = 9.sp,
                                modifier = Modifier.width(24.dp)
                            )
                            Text(
                                text = tr.title,
                                color = if (isCur) Color.White else Color(0xFFD7C7EB),
                                fontFamily = FontFamily.SansSerif,
                                fontWeight = if (isCur) FontWeight.Bold else FontWeight.Normal,
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = if (tr.isStream) "LIVE" else formatConceptTime(tr.durationMs),
                                color = if (isCur) pinkNeon else Color(0xFF8E7AA8),
                                fontFamily = FontFamily.Monospace,
                                fontSize = 8.5.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

// ============================================================================
// CONCEPT PLAYER 5: CLASSIC BOW-KITTY (Porcelain White & Pastel Pink Shell)
// ============================================================================
@Composable
internal fun ClassicBowKittyPlayer(
    activeTrack: Track?,
    volume: Float,
    onVolumeChange: (Float) -> Unit,
    indexedTracks: List<Pair<Int, Track>>,
    currentIndex: Int,
    selectedIndex: Int,
    isPlaying: Boolean,
    positionMs: Long,
    durationMs: Long,
    progress: Float,
    shuffleEnabled: Boolean,
    repeatOneEnabled: Boolean,
    eqEnabled: Boolean,
    eqBandLevels: List<Float>,
    liveBands: List<Float>,
    animPhase: Float,
    showChat: Boolean,
    playlistListState: LazyListState,
    onSelectTrack: (Int) -> Unit,
    onPlayTrack: (Int) -> Unit,
    onPrev: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onSeek: (Float) -> Unit,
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
    val pastelBg = Color(0xFFFFD8E6)
    val porcelain = Color(0xFFFFF7FA)
    val roseCrimson = Color(0xFFE93B6B)
    val hotPink = Color(0xFFFF5C93)
    val softBorder = Color(0xFFF3B8CC)
    val plumScreen = Color(0xFF3E182B)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(pastelBg)
            .systemBarsPadding()
            .padding(6.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(28.dp))
                .background(Brush.verticalGradient(listOf(porcelain, Color(0xFFFFEDF3), Color(0xFFFFDFE9))))
                .border(2.dp, Color.White, RoundedCornerShape(28.dp))
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // HEADER: Rounded Porcelain Cat Ears + Crimson Ribbon Bow + ULTRA-AMP Pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                BowKittyPillBtn("☰", active = false, onClick = onOpenPrefs)
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Canvas(modifier = Modifier.width(136.dp).height(20.dp)) {
                        drawBowKittyEarsAndRibbon(roseCrimson, Color(0xFFFFA8C5), Color(0xFFFFF8FA))
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(Brush.verticalGradient(listOf(Color.White, Color(0xFFFFE1EC))))
                            .border(1.5.dp, Color(0xFFF29AB8), RoundedCornerShape(14.dp))
                            .padding(horizontal = 16.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "ULTRA-AMP",
                            color = Color(0xFFD84577),
                            fontFamily = FontFamily.SansSerif,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 13.sp,
                            letterSpacing = 1.5.sp
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    BowKittyPillBtn("💬", active = showChat, onClick = onToggleChat)
                    BowKittyPillBtn("✕", active = false, onClick = onCloseApp)
                }
            }

            // HEART-DOT SPEAKER GRILLES FLANKING PASTEL STATUS LCD
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                HeartDotGrille(Modifier.width(46.dp).height(26.dp), roseCrimson)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFFFFEBF2))
                        .border(1.dp, softBorder, RoundedCornerShape(10.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    val idxLabel = if (currentIndex >= 0) "TRACK %02d".format(currentIndex + 1) else "READY"
                    Text(
                        text = "NOW PLAYING • $idxLabel",
                        color = Color(0xFF9E4466),
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 8.5.sp
                    )
                    val kbps = activeTrack?.let { if (it.bitrateKbps > 0) "${it.bitrateKbps}kbps" else "HI-FI" } ?: "STEREO"
                    val timeTxt = if (activeTrack?.isStream == true) "LIVE" else "[${formatConceptTime(positionMs)} / ${formatConceptTime(durationMs)}]"
                    Text(
                        text = "$timeTxt • $kbps",
                        color = Color(0xFFC25E82),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 8.sp,
                        maxLines = 1
                    )
                }
                HeartDotGrille(Modifier.width(46.dp).height(26.dp), roseCrimson)
            }

            // RECESSED GLOSSY PLUM CRT WAVEFORM WINDOW + DJ KITTY BADGE + HEART SEEKBAR
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Brush.verticalGradient(listOf(Color(0xFF4F2138), plumScreen, Color(0xFF280D1B))))
                    .border(2.5.dp, Color(0xFFFFC5D8), RoundedCornerShape(20.dp))
                    .clickable { onOpenFullscreenVis() }
                    .padding(10.dp)
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    // Glossy curved CRT top sheen
                    drawRoundRect(
                        brush = Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.22f), Color.Transparent)),
                        topLeft = Offset(0f, 0f),
                        size = Size(size.width, size.height * 0.38f),
                        cornerRadius = CornerRadius(18f, 18f)
                    )

                    // Mirrored radiant pink waveform bars
                    val barCount = 28
                    val midY = size.height * 0.44f
                    val stepX = size.width / (barCount + 2)
                    val maxAmp = size.height * 0.34f
                    for (i in 0 until barCount) {
                        val b = liveBands[i % liveBands.size]
                        val env = sin((i.toFloat() / (barCount - 1)) * PI.toFloat())
                        val h = (b * maxAmp * (0.35f + 0.65f * env)).coerceIn(3f, maxAmp)
                        val x = (i + 1) * stepX
                        drawLine(hotPink.copy(alpha = 0.35f), Offset(x, midY - h - 2f), Offset(x, midY + h + 2f), strokeWidth = 6f, cap = StrokeCap.Round)
                        drawLine(Color(0xFFFFB2CF), Offset(x, midY - h), Offset(x, midY + h), strokeWidth = 2.6f, cap = StrokeCap.Round)
                    }

                    // Twinkling sparkles
                    for (s in 0 until 6) {
                        val sx = size.width * (0.12f + s * 0.14f)
                        val sy = size.height * (0.20f + 0.35f * ((s * 37) % 10) / 10f) + sin(animPhase + s) * 3f
                        drawCircle(Color(0xFFFFD6E8), 2.5f, Offset(sx, sy))
                    }

                }
                // Top-right HD circular DJ-Kitty Mascot Badge
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFFFE5F0))
                        .border(2.dp, hotPink, CircleShape)
                        .padding(2.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.player_bow_dj_kitty),
                        contentDescription = "DJ Kitty",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                // Track title & Heart Seekbar anchored at bottom of CRT screen
                Column(
                    modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = (activeTrack?.title ?: "CHERRY POP").uppercase(),
                        color = Color.White,
                        fontFamily = FontFamily.SansSerif,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 12.sp,
                        maxLines = 1,
                        modifier = Modifier.basicMarquee()
                    )
                    Text(
                        text = (activeTrack?.artist?.ifBlank { "ULTRA-AMP MIX" } ?: "CLASSIC BOW-KITTY EDITION").uppercase(),
                        color = Color(0xFFFFB8D2),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 8.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(18.dp)
                            .pointerInput(durationMs) {
                                detectTapGestures { pos ->
                                    onSeek((pos.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f))
                                }
                            }
                            .pointerInput(durationMs) {
                                detectHorizontalDragGestures { change, _ ->
                                    change.consume()
                                    onSeek((change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f))
                                }
                            }
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val cy = size.height / 2f
                            val tx = (size.width * progress).coerceIn(10f, size.width - 10f)
                            drawLine(Color(0xFF6B314C), Offset(4f, cy), Offset(size.width - 4f, cy), strokeWidth = 4.5f, cap = StrokeCap.Round)
                            drawLine(Color(0xFFFF88B5), Offset(4f, cy), Offset(tx, cy), strokeWidth = 4.5f, cap = StrokeCap.Round)
                            drawHeartShape(Offset(tx, cy), 7.5f, Color(0xFFFF8AB8), Color.White)
                        }
                    }
                }
            }

            // SCULPTED PORCELAIN TRANSPORT KEYS + BOW-CROWNED CRIMSON PLAY MEDALLION
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                BowKittyTransportKey("🔀", "SHUF", active = shuffleEnabled, onClick = onToggleShuffle)
                BowKittyTransportKey("⏮", "PREV", active = false, onClick = onPrev)
                Box(
                    modifier = Modifier.size(62.dp).clickable { onPlayPause() },
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawCircle(
                            brush = Brush.radialGradient(listOf(Color(0xFFFF7BA6), roseCrimson, Color(0xFFC21F52))),
                            radius = size.minDimension * 0.42f,
                            center = Offset(size.width / 2f, size.height * 0.56f)
                        )
                        drawCircle(Color.White, size.minDimension * 0.42f, Offset(size.width / 2f, size.height * 0.56f), style = Stroke(2.5f))
                        // Top crimson ribbon bow
                        drawSmallBow(Offset(size.width / 2f, size.height * 0.16f), 1.15f, roseCrimson, Color(0xFFFFD1E1))
                    }
                    Text(
                        text = if (isPlaying) "⏸" else "▶",
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
                BowKittyTransportKey("⏭", "NEXT", active = false, onClick = onNext)
                BowKittyTransportKey("🔁", "REP", active = repeatOneEnabled, onClick = onToggleRepeat)
            }

            // RIBBON-BOW HORIZONTAL VOLUME SLIDER
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("🔈", fontSize = 11.sp)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(22.dp)
                        .pointerInput(Unit) {
                            detectTapGestures { pos ->
                                onVolumeChange((pos.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f))
                            }
                        }
                        .pointerInput(Unit) {
                            detectHorizontalDragGestures { change, _ ->
                                change.consume()
                                onVolumeChange((change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f))
                            }
                        }
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val cy = size.height / 2f
                        val vx = (size.width * volume.coerceIn(0f, 1f)).coerceIn(12f, size.width - 12f)
                        drawLine(Color(0xFFF3C4D5), Offset(6f, cy), Offset(size.width - 6f, cy), strokeWidth = 5f, cap = StrokeCap.Round)
                        drawLine(hotPink, Offset(6f, cy), Offset(vx, cy), strokeWidth = 5f, cap = StrokeCap.Round)
                        drawSmallBow(Offset(vx, cy), 0.9f, roseCrimson, Color.White)
                    }
                }
                Text("🔊", fontSize = 11.sp)
            }

            // MEOW-EQ 5-BAND CARD WITH CAT-PAW SLIDER THUMBS
            val eqIndices = listOf(0, 2, 4, 6, 9)
            val eqLabels = listOf("60Hz", "230Hz", "910Hz", "4kHz", "14kHz")
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFFFFF4F8))
                    .border(1.5.dp, softBorder, RoundedCornerShape(16.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("MEOW-EQ • 5-BAND", color = Color(0xFFC74A76), fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 8.5.sp)
                    Text(
                        text = if (eqEnabled) "ACTIVE" else "BYPASS",
                        color = if (eqEnabled) roseCrimson else Color(0xFFBC8A9C),
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 8.5.sp,
                        modifier = Modifier.clickable { onToggleEqEnabled() }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth().height(74.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    eqIndices.forEachIndexed { i, bandIdx ->
                        val lvl = eqBandLevels.getOrElse(bandIdx) { 0f }
                        ConceptVerticalSlider(
                            label = eqLabels[i],
                            value = lvl,
                            trackBg = Color(0xFFF6D5E1),
                            fillTop = hotPink,
                            fillBottom = Color(0xFFFFA8C8),
                            thumbColor = Color(0xFFFFE4EE),
                            thumbBorder = Color(0xFFE07A9E),
                            labelColor = Color(0xFFA65574),
                            pawThumb = true,
                            onValueChange = { onEqBandChange(bandIdx, it) },
                            modifier = Modifier.weight(1f).fillMaxHeight()
                        )
                    }
                }
            }

            // PASTEL PLAYLIST QUEUE
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFFFFF6F9))
                    .border(1.5.dp, softBorder, RoundedCornerShape(16.dp))
                    .padding(horizontal = 8.dp, vertical = 5.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("PLAYLIST QUEUE (${indexedTracks.size})", color = Color(0xFFC74A76), fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 8.5.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("+FILES", color = roseCrimson, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 8.5.sp, modifier = Modifier.clickable { onAddFiles() })
                        Text("SCAN", color = Color(0xFFB35779), fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 8.5.sp, modifier = Modifier.clickable { onOpenDeviceScanner() })
                        Text("URL", color = Color(0xFFB35779), fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 8.5.sp, modifier = Modifier.clickable { onOpenUrlDialog() })
                        Text("LISTS", color = Color(0xFFB35779), fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 8.5.sp, modifier = Modifier.clickable { onOpenPlaylistDialog() })
                    }
                }
                Spacer(Modifier.height(3.dp))
                LazyColumn(state = playlistListState, modifier = Modifier.fillMaxWidth().weight(1f)) {
                    items(indexedTracks, key = { it.second.sha256 + "_" + it.first }) { (idx, tr) ->
                        val isCur = idx == currentIndex
                        val isSel = idx == selectedIndex
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (isCur) Color(0xFFFFDCE8) else if (isSel) Color(0xFFFFECF2) else Color.Transparent)
                                .clickable {
                                    onSelectTrack(idx)
                                    onPlayTrack(idx)
                                }
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isCur) "🐾" else "%02d.".format(idx + 1),
                                color = Color(0xFFC74A76),
                                fontFamily = FontFamily.Monospace,
                                fontSize = 9.sp,
                                modifier = Modifier.width(24.dp)
                            )
                            Text(
                                text = tr.title,
                                color = if (isCur) Color(0xFF7A1D42) else Color(0xFF6B394D),
                                fontFamily = FontFamily.SansSerif,
                                fontWeight = if (isCur) FontWeight.Bold else FontWeight.Normal,
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (isCur) roseCrimson else Color(0xFFFFD8E6))
                                    .padding(horizontal = 5.dp, vertical = 1.dp)
                            ) {
                                Text(
                                    text = if (tr.isStream) "LIVE" else formatConceptTime(tr.durationMs),
                                    color = if (isCur) Color.White else Color(0xFFB24A72),
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 8.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// ============================================================================
// SHARED HD CONCEPT COMPONENTS & VECTOR HELPERS
// ============================================================================
@Composable
private fun HarlequinRoundKey(icon: String, active: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(if (active) Color(0xFF3E1D57) else Color(0xFF211632))
            .border(1.5.dp, if (active) Color(0xFFFF3DA5) else Color(0xFF7B4EC2), CircleShape)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(icon, color = if (active) Color(0xFFFF88CC) else Color(0xFFE6D5FF), fontSize = 14.sp)
    }
}

@Composable
private fun BowKittyPillBtn(label: String, active: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(30.dp)
            .clip(CircleShape)
            .background(if (active) Color(0xFFFFC5DA) else Color.White)
            .border(1.5.dp, Color(0xFFF2A5C0), CircleShape)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = Color(0xFFD64576), fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun BowKittyTransportKey(icon: String, sub: String, active: Boolean, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .width(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (active) Color(0xFFFFD4E3) else Color.White)
            .border(1.5.dp, if (active) Color(0xFFE93B6B) else Color(0xFFF3B8CC), RoundedCornerShape(12.dp))
            .clickable { onClick() }
            .padding(vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(icon, color = Color(0xFFD84577), fontSize = 13.sp)
        Text(sub, color = Color(0xFFB55C7C), fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 7.sp)
    }
}

@Composable
private fun HeartDotGrille(modifier: Modifier, heartColor: Color) {
    Canvas(modifier = modifier) {
        val rows = 3
        val cols = 5
        val dx = size.width / (cols + 1)
        val dy = size.height / (rows + 1)
        for (r in 0 until rows) {
            for (c in 0 until cols) {
                val alpha = 0.35f + 0.65f * ((r + c) % 3) / 2f
                drawCircle(heartColor.copy(alpha = alpha), 2.4f, Offset((c + 1) * dx, (r + 1) * dy))
            }
        }
    }
}

@Composable
private fun ConceptVerticalSlider(
    label: String,
    value: Float,
    trackBg: Color,
    fillTop: Color,
    fillBottom: Color,
    thumbColor: Color,
    thumbBorder: Color,
    labelColor: Color,
    pawThumb: Boolean,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .pointerInput(label) {
                    detectTapGestures { pos ->
                        val frac = 1f - (pos.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                        onValueChange((frac * 2f - 1f).coerceIn(-1f, 1f))
                    }
                }
                .pointerInput(label) {
                    detectVerticalDragGestures { change, _ ->
                        change.consume()
                        val frac = 1f - (change.position.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                        onValueChange((frac * 2f - 1f).coerceIn(-1f, 1f))
                    }
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cx = size.width / 2f
                val padY = 8f
                val trackH = (size.height - padY * 2f).coerceAtLeast(10f)
                val norm = ((value + 1f) / 2f).coerceIn(0f, 1f)
                val thumbY = padY + (1f - norm) * trackH

                drawLine(trackBg, Offset(cx, padY), Offset(cx, padY + trackH), strokeWidth = 5f, cap = StrokeCap.Round)
                drawLine(
                    brush = Brush.verticalGradient(listOf(fillTop, fillBottom), startY = thumbY, endY = padY + trackH),
                    start = Offset(cx, thumbY),
                    end = Offset(cx, padY + trackH),
                    strokeWidth = 5f,
                    cap = StrokeCap.Round
                )

                if (pawThumb) {
                    // Cat-paw slider thumb
                    drawCircle(thumbColor, 8.5f, Offset(cx, thumbY))
                    drawCircle(thumbBorder, 8.5f, Offset(cx, thumbY), style = Stroke(1.6f))
                    drawCircle(fillTop, 3.2f, Offset(cx, thumbY + 1.5f))
                    drawCircle(fillTop, 1.8f, Offset(cx - 3.8f, thumbY - 2.6f))
                    drawCircle(fillTop, 1.8f, Offset(cx, thumbY - 4.0f))
                    drawCircle(fillTop, 1.8f, Offset(cx + 3.8f, thumbY - 2.6f))
                } else {
                    drawRoundRect(
                        color = thumbColor,
                        topLeft = Offset(cx - 8f, thumbY - 4f),
                        size = Size(16f, 8f),
                        cornerRadius = CornerRadius(4f, 4f)
                    )
                    drawRoundRect(
                        color = thumbBorder,
                        topLeft = Offset(cx - 8f, thumbY - 4f),
                        size = Size(16f, 8f),
                        cornerRadius = CornerRadius(4f, 4f),
                        style = Stroke(1.6f)
                    )
                }
            }
        }
        Text(label, color = labelColor, fontFamily = FontFamily.Monospace, fontSize = 7.5.sp, textAlign = TextAlign.Center)
    }
}

private fun DrawScope.drawMiniJesterSkull(center: Offset, r: Float, pink: Color, violet: Color) {
    // Twin jester ear horns
    val leftHorn = Path().apply {
        moveTo(center.x - r * 0.5f, center.y - r * 0.3f)
        lineTo(center.x - r * 1.05f, center.y - r * 1.15f)
        lineTo(center.x - r * 0.05f, center.y - r * 0.7f)
        close()
    }
    val rightHorn = Path().apply {
        moveTo(center.x + r * 0.5f, center.y - r * 0.3f)
        lineTo(center.x + r * 1.05f, center.y - r * 1.15f)
        lineTo(center.x + r * 0.05f, center.y - r * 0.7f)
        close()
    }
    drawPath(leftHorn, pink)
    drawPath(rightHorn, violet)
    drawCircle(Color(0xFF1A1028), r * 0.85f, center)
    drawCircle(pink, r * 0.85f, center, style = Stroke(1.8f))
    drawCircle(Color.White, r * 0.58f, Offset(center.x, center.y + r * 0.1f))
    drawCircle(pink, r * 0.16f, Offset(center.x - r * 0.24f, center.y + r * 0.08f))
    drawCircle(violet, r * 0.16f, Offset(center.x + r * 0.24f, center.y + r * 0.08f))
}

private fun DrawScope.drawHarlequinMascot(center: Offset, r: Float, pink: Color, violet: Color) {
    // Jester hood ears
    val lEar = Path().apply {
        moveTo(center.x - r * 0.65f, center.y - r * 0.1f)
        lineTo(center.x - r * 0.95f, center.y - r * 0.95f)
        lineTo(center.x - r * 0.10f, center.y - r * 0.55f)
        close()
    }
    val rEar = Path().apply {
        moveTo(center.x + r * 0.65f, center.y - r * 0.1f)
        lineTo(center.x + r * 0.95f, center.y - r * 0.95f)
        lineTo(center.x + r * 0.10f, center.y - r * 0.55f)
        close()
    }
    drawPath(lEar, Color(0xFF261838))
    drawPath(lEar, pink, style = Stroke(2.2f))
    drawPath(rEar, Color(0xFF261838))
    drawPath(rEar, violet, style = Stroke(2.2f))
    // Center hood & face
    drawCircle(Color(0xFF211433), r * 0.72f, center)
    drawCircle(pink.copy(alpha = 0.85f), r * 0.72f, center, style = Stroke(2f))
    drawOval(Color(0xFFFFF6FF), Offset(center.x - r * 0.50f, center.y - r * 0.22f), Size(r * 1.0f, r * 0.74f))
    // Forehead pink skull crest
    drawCircle(pink, r * 0.18f, Offset(center.x, center.y - r * 0.44f))
    // Eyes (heterochromia pink & violet)
    drawCircle(pink, r * 0.12f, Offset(center.x - r * 0.22f, center.y + r * 0.08f))
    drawCircle(violet, r * 0.12f, Offset(center.x + r * 0.22f, center.y + r * 0.08f))
    // Playful smirk
    drawLine(Color(0xFF2B1438), Offset(center.x - r * 0.14f, center.y + r * 0.30f), Offset(center.x + r * 0.14f, center.y + r * 0.30f), strokeWidth = 2.5f, cap = StrokeCap.Round)
}

private fun DrawScope.drawBowKittyEarsAndRibbon(bowColor: Color, earInner: Color, earOuter: Color) {
    val cx = size.width / 2f
    val lEar = Path().apply {
        moveTo(cx - 56f, size.height)
        lineTo(cx - 44f, 1f)
        lineTo(cx - 22f, size.height)
        close()
    }
    val rEar = Path().apply {
        moveTo(cx + 56f, size.height)
        lineTo(cx + 44f, 1f)
        lineTo(cx + 22f, size.height)
        close()
    }
    drawPath(lEar, earOuter)
    drawPath(lEar, Color(0xFFF2A4BF), style = Stroke(2.2f))
    drawPath(rEar, earOuter)
    drawPath(rEar, Color(0xFFF2A4BF), style = Stroke(2.2f))
    drawCircle(earInner, 5.5f, Offset(cx - 41f, size.height * 0.65f))
    drawCircle(earInner, 5.5f, Offset(cx + 41f, size.height * 0.65f))
    drawSmallBow(Offset(cx, size.height * 0.52f), 1.05f, bowColor, Color(0xFFFFC2D6))
}

private fun DrawScope.drawSmallBow(center: Offset, scale: Float, fill: Color, stroke: Color) {
    val w = 13f * scale
    val h = 7f * scale
    val leftLoop = Path().apply {
        moveTo(center.x, center.y)
        lineTo(center.x - w, center.y - h)
        lineTo(center.x - w, center.y + h)
        close()
    }
    val rightLoop = Path().apply {
        moveTo(center.x, center.y)
        lineTo(center.x + w, center.y - h)
        lineTo(center.x + w, center.y + h)
        close()
    }
    drawPath(leftLoop, fill)
    drawPath(leftLoop, stroke, style = Stroke(1.5f))
    drawPath(rightLoop, fill)
    drawPath(rightLoop, stroke, style = Stroke(1.5f))
    drawCircle(fill, 4.2f * scale, center)
    drawCircle(stroke, 4.2f * scale, center, style = Stroke(1.4f))
}

private fun DrawScope.drawHeartShape(center: Offset, r: Float, fill: Color, stroke: Color) {
    val p = Path().apply {
        moveTo(center.x, center.y + r)
        cubicTo(center.x - r * 1.4f, center.y + r * 0.1f, center.x - r * 1.1f, center.y - r * 1.05f, center.x, center.y - r * 0.35f)
        cubicTo(center.x + r * 1.1f, center.y - r * 1.05f, center.x + r * 1.4f, center.y + r * 0.1f, center.x, center.y + r)
        close()
    }
    drawPath(p, fill)
    drawPath(p, stroke, style = Stroke(1.5f))
}
