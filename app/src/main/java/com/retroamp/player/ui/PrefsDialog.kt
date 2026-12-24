package com.retroamp.player.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.retroamp.player.data.RetroAmpPrefs

@Composable
fun PrefsDialog(
    skinId: Int,
    playbackSpeed: Float,
    sleepTimerMinutesRemaining: Int,
    keepScreenAwake: Boolean,
    resumeLastTrack: Boolean,
    visCycleSeconds: Int,
    visSensitivity: Float,
    visEcoFps: Boolean,
    visBrightness: Float,
    visSpeed: Float,
    visTrails: Float,
    visColorMode: Int,
    offlineStorageMb: String,
    batteryUnrestricted: Boolean,
    totalLibraryTracks: Int,
    onSelectSkin: (Int) -> Unit,
    onSelectSpeed: (Float) -> Unit,
    onSetSleepTimer: (Int) -> Unit,
    onToggleKeepAwake: () -> Unit,
    onToggleResumeLast: () -> Unit,
    onSelectVisCycleSeconds: (Int) -> Unit,
    onSelectVisSensitivity: (Float) -> Unit,
    onToggleVisEcoFps: () -> Unit,
    onSelectVisBrightness: (Float) -> Unit,
    onSelectVisSpeed: (Float) -> Unit,
    onSelectVisTrails: (Float) -> Unit,
    onSelectVisColorMode: (Int) -> Unit,
    onVerifyLibrary: () -> Unit,
    onResetEq: () -> Unit,
    onRequestBatteryUnrestricted: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .background(RetroAmpColors.ChassisMid)
                .retroAmpBevel(recessed = false)
                .padding(6.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(26.dp)
                    .background(RetroAmpColors.TitleBarActive)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "RETRO-AMP PREFERENCES (CTRL+P)",
                    color = RetroAmpColors.TitleBarGold,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp
                )
                RetroAmpButton(label = "X", onClick = onDismiss, fontSize = 10.sp)
            }

            Spacer(Modifier.height(6.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .background(RetroAmpColors.ChassisDark)
                    .retroAmpBevel(recessed = true)
                    .padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // SECTION 1: SKINS
                PrefsSectionLabel("COLOR SKIN")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    RetroAmpPrefs.skinNames.forEachIndexed { idx, name ->
                        RetroAmpButton(
                            label = name,
                            active = skinId == idx,
                            onClick = { onSelectSkin(idx) },
                            modifier = Modifier.weight(1f),
                            fontSize = 8.sp
                        )
                    }
                }

                // SECTION 2: PLAYBACK
                PrefsSectionLabel("PLAYBACK & SLEEP TIMER")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text("SPEED:", color = Color(0xFFB7BED6), fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                    RetroAmpPrefs.speedOptions.forEach { sp ->
                        val label = if (sp == 1.0f) "1.0x" else "${sp}x"
                        RetroAmpButton(
                            label = label,
                            active = kotlin.math.abs(playbackSpeed - sp) < 0.02f,
                            onClick = { onSelectSpeed(sp) },
                            modifier = Modifier.weight(1f),
                            fontSize = 9.sp
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val sleepLbl = if (sleepTimerMinutesRemaining > 0) "SLEEP (${sleepTimerMinutesRemaining}m):" else "SLEEP:"
                    Text(sleepLbl, color = Color(0xFFB7BED6), fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                    listOf(0 to "OFF", 15 to "15m", 30 to "30m", 60 to "60m").forEach { (mins, lbl) ->
                        val isAct = (mins == 0 && sleepTimerMinutesRemaining == 0) ||
                            (mins > 0 && sleepTimerMinutesRemaining > 0 && sleepTimerMinutesRemaining <= mins && sleepTimerMinutesRemaining > mins - 15)
                        RetroAmpButton(
                            label = lbl,
                            active = isAct,
                            onClick = { onSetSleepTimer(mins) },
                            modifier = Modifier.weight(1f),
                            fontSize = 9.sp
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    RetroAmpButton(
                        label = if (keepScreenAwake) "KEEP AWAKE: ON" else "KEEP AWAKE: OFF",
                        active = keepScreenAwake,
                        onClick = onToggleKeepAwake,
                        modifier = Modifier.weight(1f),
                        fontSize = 9.sp
                    )
                    RetroAmpButton(
                        label = if (resumeLastTrack) "AUTO-RESUME: ON" else "AUTO-RESUME: OFF",
                        active = resumeLastTrack,
                        onClick = onToggleResumeLast,
                        modifier = Modifier.weight(1f),
                        fontSize = 9.sp
                    )
                }

                RetroAmpButton(
                    label = if (batteryUnrestricted) "BACKGROUND PLAY: UNRESTRICTED ✓" else "ALLOW BACKGROUND PLAY (BATTERY)",
                    active = batteryUnrestricted,
                    onClick = onRequestBatteryUnrestricted,
                    modifier = Modifier.fillMaxWidth(),
                    fontSize = 9.sp
                )

                // SECTION 3: VISUALIZER
                PrefsSectionLabel("VISUALIZER ENGINE (${VIS_PRESET_NAMES.size} PRESETS)")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text("AUTO:", color = Color(0xFFB7BED6), fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                    RetroAmpPrefs.cycleIntervalOptions.forEach { sec ->
                        RetroAmpButton(
                            label = "${sec}s",
                            active = visCycleSeconds == sec,
                            onClick = { onSelectVisCycleSeconds(sec) },
                            modifier = Modifier.weight(1f),
                            fontSize = 9.sp
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text("BEAT:", color = Color(0xFFB7BED6), fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                    listOf(0.7f to "LOW", 1.0f to "MED", 1.45f to "HIGH").forEach { (sens, lbl) ->
                        RetroAmpButton(
                            label = lbl,
                            active = kotlin.math.abs(visSensitivity - sens) < 0.05f,
                            onClick = { onSelectVisSensitivity(sens) },
                            modifier = Modifier.weight(1f),
                            fontSize = 9.sp
                        )
                    }
                    RetroAmpButton(
                        label = if (visEcoFps) "ECO FPS" else "SMOOTH",
                        active = !visEcoFps,
                        onClick = onToggleVisEcoFps,
                        modifier = Modifier.weight(1f),
                        fontSize = 9.sp
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text("BRIGHT:", color = Color(0xFFB7BED6), fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                    RetroAmpPrefs.visBrightnessOptions.forEach { (valF, lbl) ->
                        RetroAmpButton(
                            label = lbl,
                            active = kotlin.math.abs(visBrightness - valF) < 0.05f,
                            onClick = { onSelectVisBrightness(valF) },
                            modifier = Modifier.weight(1f),
                            fontSize = 9.sp
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text("SPEED:", color = Color(0xFFB7BED6), fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                    RetroAmpPrefs.visSpeedOptions.forEach { (valF, lbl) ->
                        RetroAmpButton(
                            label = lbl,
                            active = kotlin.math.abs(visSpeed - valF) < 0.05f,
                            onClick = { onSelectVisSpeed(valF) },
                            modifier = Modifier.weight(1f),
                            fontSize = 9.sp
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text("TRAILS:", color = Color(0xFFB7BED6), fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                    RetroAmpPrefs.visTrailOptions.forEach { (valF, lbl) ->
                        RetroAmpButton(
                            label = lbl,
                            active = kotlin.math.abs(visTrails - valF) < 0.03f,
                            onClick = { onSelectVisTrails(valF) },
                            modifier = Modifier.weight(1f),
                            fontSize = 9.sp
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text("COLOR:", color = Color(0xFFB7BED6), fontFamily = FontFamily.Monospace, fontSize = 9.sp)
                    RetroAmpPrefs.visColorModes.forEachIndexed { idx, lbl ->
                        RetroAmpButton(
                            label = lbl,
                            active = visColorMode == idx,
                            onClick = { onSelectVisColorMode(idx) },
                            modifier = Modifier.weight(1f),
                            fontSize = 7.sp
                        )
                    }
                }

                // SECTION 4: LIBRARY & STORAGE
                PrefsSectionLabel("LIBRARY & STORAGE")
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(RetroAmpColors.LcdBlack)
                        .retroAmpBevel(recessed = true)
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "OFFLINE MEDIA: $offlineStorageMb MB",
                        color = RetroAmpColors.NeonGreen,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp
                    )
                    Text(
                        text = "$totalLibraryTracks TRACKS",
                        color = RetroAmpColors.TitleBarGold,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    RetroAmpButton(
                        label = "VERIFY LIBRARY",
                        onClick = onVerifyLibrary,
                        modifier = Modifier.weight(1f),
                        fontSize = 9.sp
                    )
                    RetroAmpButton(
                        label = "RESET EQ FLAT",
                        onClick = onResetEq,
                        modifier = Modifier.weight(1f),
                        fontSize = 9.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun PrefsSectionLabel(text: String) {
    Text(
        text = "=== $text ===",
        color = RetroAmpColors.TitleBarGold,
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Bold,
        fontSize = 10.sp
    )
}
