package com.retroamp.player.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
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
    customPrimaryHue: Float,
    customAccentHue: Float,
    customSaturation: Float,
    liveSkinEffect: Int,
    liveSkinSpeed: Float,
    videoFitMode: Int,
    tilt3dSensitivity: Float,
    video3dCurve: Float,
    video3dFillMode: Int,
    allow3dAutoRotate: Boolean,
    bassHapticEnabled: Boolean,
    bassHapticIntensity: Float,
    bassHapticMode: Int,
    bassHapticDelayMs: Int,
    bassHapticResonance: Int,
    bassHapticResonanceHz: Int,
    bassHapticThudPunch: Boolean,
    bassHapticThudAvailable: Boolean,
    bassHapticNativeDsp: Boolean,
    bassHapticNativeAvailable: Boolean,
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
    visParticlesMode: Int,
    vis3dMode: Boolean,
    offlineStorageMb: String,
    batteryUnrestricted: Boolean,
    totalLibraryTracks: Int,
    onSelectSkin: (Int) -> Unit,
    onChangeCustomPrimaryHue: (Float) -> Unit,
    onChangeCustomAccentHue: (Float) -> Unit,
    onChangeCustomSaturation: (Float) -> Unit,
    onSelectLiveSkinEffect: (Int) -> Unit,
    onSelectLiveSkinSpeed: (Float) -> Unit,
    onSelectVideoFitMode: (Int) -> Unit,
    onSelectTilt3dSensitivity: (Float) -> Unit,
    onSelectVideo3dCurve: (Float) -> Unit,
    onSelectVideo3dFillMode: (Int) -> Unit,
    onToggleAllow3dAutoRotate: () -> Unit,
    onToggleBassHaptic: () -> Unit,
    onSelectBassHapticIntensity: (Float) -> Unit,
    onSelectBassHapticMode: (Int) -> Unit,
    onChangeBassHapticDelayMs: (Int) -> Unit,
    onSelectBassHapticResonance: (Int) -> Unit,
    onChangeBassHapticResonanceHz: (Int) -> Unit,
    onToggleBassHapticThudPunch: () -> Unit,
    onToggleBassHapticNativeDsp: () -> Unit,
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
    onSelectVisParticlesMode: (Int) -> Unit,
    onToggleVis3dMode: () -> Unit,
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
                    .retroAmpLiveTitleBackground()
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
                // SECTION 1: SKINS (PRESETS + CUSTOM COLOR STUDIO + LIVE FX)
                PrefsSectionLabel("COLOR SKIN")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    RetroAmpPrefs.skinNames.take(5).forEachIndexed { idx, name ->
                        RetroAmpButton(
                            label = name,
                            active = skinId == idx,
                            onClick = { onSelectSkin(idx) },
                            modifier = Modifier.weight(1f),
                            fontSize = 8.sp
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    RetroAmpButton(
                        label = "CUSTOM COLOR",
                        active = skinId == RetroAmpColors.SKIN_CUSTOM,
                        onClick = { onSelectSkin(RetroAmpColors.SKIN_CUSTOM) },
                        modifier = Modifier.weight(1f),
                        fontSize = 9.sp
                    )
                    RetroAmpButton(
                        label = "LIVE SKIN FX",
                        active = skinId == RetroAmpColors.SKIN_LIVE,
                        onClick = { onSelectSkin(RetroAmpColors.SKIN_LIVE) },
                        modifier = Modifier.weight(1f),
                        fontSize = 9.sp
                    )
                }

                if (skinId == RetroAmpColors.SKIN_CUSTOM) {
                    val quickHues = listOf(0f, 28f, 52f, 130f, 185f, 215f, 268f, 322f)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(RetroAmpColors.LcdBlack)
                            .retroAmpBevel(recessed = true)
                            .padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        // Live preview bar
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(RetroAmpColors.TitleBarActive)
                                .padding(horizontal = 6.dp, vertical = 3.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "CUSTOM SKIN PREVIEW",
                                color = RetroAmpColors.TitleBarGold,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.sp
                            )
                            Text(
                                text = "03:42 320kbps",
                                color = RetroAmpColors.NeonGreen,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.sp
                            )
                        }

                        // Primary / Chassis Hue
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "CHASSIS HUE (${customPrimaryHue.toInt()}°)",
                                color = Color(0xFFB7BED6),
                                fontFamily = FontFamily.Monospace,
                                fontSize = 9.sp
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                quickHues.forEach { h ->
                                    val c = RetroAmpColors.hsvColor(h, 0.85f, 0.85f)
                                    Box(
                                        modifier = Modifier
                                            .size(16.dp)
                                            .clip(CircleShape)
                                            .background(c)
                                            .border(
                                                width = if (kotlin.math.abs(customPrimaryHue - h) < 12f) 2.dp else 1.dp,
                                                color = if (kotlin.math.abs(customPrimaryHue - h) < 12f) Color.White else Color(0xFF444A60),
                                                shape = CircleShape
                                            )
                                            .clickable { onChangeCustomPrimaryHue(h) }
                                    )
                                }
                            }
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(0f, 60f, 120f, 180f, 240f, 300f, 360f).map {
                                            RetroAmpColors.hsvColor(it, 0.9f, 0.9f)
                                        }
                                    )
                                )
                        )
                        Slider(
                            value = customPrimaryHue,
                            onValueChange = onChangeCustomPrimaryHue,
                            valueRange = 0f..360f,
                            modifier = Modifier.fillMaxWidth().height(26.dp),
                            colors = SliderDefaults.colors(
                                thumbColor = RetroAmpColors.hsvColor(customPrimaryHue, 0.9f, 1f),
                                activeTrackColor = RetroAmpColors.hsvColor(customPrimaryHue, 0.85f, 0.75f),
                                inactiveTrackColor = RetroAmpColors.ChassisMid
                            )
                        )

                        // Accent / Neon Hue
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "ACCENT / LED (${customAccentHue.toInt()}°)",
                                color = Color(0xFFB7BED6),
                                fontFamily = FontFamily.Monospace,
                                fontSize = 9.sp
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                quickHues.forEach { h ->
                                    val c = RetroAmpColors.hsvColor(h, 0.95f, 1.0f)
                                    Box(
                                        modifier = Modifier
                                            .size(16.dp)
                                            .clip(CircleShape)
                                            .background(c)
                                            .border(
                                                width = if (kotlin.math.abs(customAccentHue - h) < 12f) 2.dp else 1.dp,
                                                color = if (kotlin.math.abs(customAccentHue - h) < 12f) Color.White else Color(0xFF444A60),
                                                shape = CircleShape
                                            )
                                            .clickable { onChangeCustomAccentHue(h) }
                                    )
                                }
                            }
                        }
                        Slider(
                            value = customAccentHue,
                            onValueChange = onChangeCustomAccentHue,
                            valueRange = 0f..360f,
                            modifier = Modifier.fillMaxWidth().height(26.dp),
                            colors = SliderDefaults.colors(
                                thumbColor = RetroAmpColors.hsvColor(customAccentHue, 0.95f, 1f),
                                activeTrackColor = RetroAmpColors.hsvColor(customAccentHue, 0.95f, 0.9f),
                                inactiveTrackColor = RetroAmpColors.ChassisMid
                            )
                        )

                        // Saturation / Vividness
                        Text(
                            text = "VIVIDNESS (${(customSaturation * 100).toInt()}%)",
                            color = Color(0xFFB7BED6),
                            fontFamily = FontFamily.Monospace,
                            fontSize = 9.sp
                        )
                        Slider(
                            value = customSaturation,
                            onValueChange = onChangeCustomSaturation,
                            valueRange = 0.2f..1.0f,
                            modifier = Modifier.fillMaxWidth().height(26.dp),
                            colors = SliderDefaults.colors(
                                thumbColor = RetroAmpColors.NeonGreen,
                                activeTrackColor = RetroAmpColors.NeonGreen,
                                inactiveTrackColor = RetroAmpColors.ChassisMid
                            )
                        )
                    }
                }

                if (skinId == RetroAmpColors.SKIN_LIVE) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(RetroAmpColors.LcdBlack)
                            .retroAmpBevel(recessed = true)
                            .padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(22.dp)
                                .retroAmpLiveTitleBackground()
                                .padding(horizontal = 6.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Text(
                                text = "LIVE EFFECT: ${RetroAmpPrefs.liveSkinEffects.getOrElse(liveSkinEffect) { "OIL SLICK" }}",
                                color = RetroAmpColors.TitleBarGold,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.sp
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            RetroAmpPrefs.liveSkinEffects.take(3).forEachIndexed { idx, name ->
                                RetroAmpButton(
                                    label = name,
                                    active = liveSkinEffect == idx,
                                    onClick = { onSelectLiveSkinEffect(idx) },
                                    modifier = Modifier.weight(1f),
                                    fontSize = 8.sp
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            RetroAmpPrefs.liveSkinEffects.drop(3).forEachIndexed { offset, name ->
                                val idx = offset + 3
                                RetroAmpButton(
                                    label = name,
                                    active = liveSkinEffect == idx,
                                    onClick = { onSelectLiveSkinEffect(idx) },
                                    modifier = Modifier.weight(1f),
                                    fontSize = 8.sp
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text("FLOW SPEED:", color = Color(0xFFB7BED6), fontFamily = FontFamily.Monospace, fontSize = 9.sp)
                            RetroAmpPrefs.liveSkinSpeedOptions.forEach { (spd, lbl) ->
                                RetroAmpButton(
                                    label = lbl,
                                    active = kotlin.math.abs(liveSkinSpeed - spd) < 0.1f,
                                    onClick = { onSelectLiveSkinSpeed(spd) },
                                    modifier = Modifier.weight(1f),
                                    fontSize = 8.sp
                                )
                            }
                        }
                    }
                }

                // SECTION 2: VIDEO FIT & 3D PORTRAIT TILT
                PrefsSectionLabel("FULLSCREEN VIDEO FIT")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    RetroAmpPrefs.videoFitModes.forEachIndexed { idx, label ->
                        RetroAmpButton(
                            label = label,
                            active = videoFitMode == idx,
                            onClick = { onSelectVideoFitMode(idx) },
                            modifier = Modifier.weight(1f),
                            fontSize = 8.sp
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "3D TILT SENS:",
                        color = Color(0xFFB7BED6),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 9.sp
                    )
                    RetroAmpPrefs.tilt3dSensitivityOptions.forEach { (value, label) ->
                        RetroAmpButton(
                            label = label,
                            active = kotlin.math.abs(tilt3dSensitivity - value) < 0.05f,
                            onClick = { onSelectTilt3dSensitivity(value) },
                            modifier = Modifier.weight(1f),
                            fontSize = 8.sp
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "3D CURVE/DEPTH:",
                        color = Color(0xFFB7BED6),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 9.sp
                    )
                    RetroAmpPrefs.video3dCurveOptions.forEach { (value, label) ->
                        RetroAmpButton(
                            label = label,
                            active = kotlin.math.abs(video3dCurve - value) < 0.05f,
                            onClick = { onSelectVideo3dCurve(value) },
                            modifier = Modifier.weight(1f),
                            fontSize = 8.sp
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "3D SCREEN FILL:",
                        color = Color(0xFFB7BED6),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 9.sp
                    )
                    RetroAmpPrefs.video3dFillModes.forEachIndexed { idx, label ->
                        RetroAmpButton(
                            label = label,
                            active = video3dFillMode == idx,
                            onClick = { onSelectVideo3dFillMode(idx) },
                            modifier = Modifier.weight(1f),
                            fontSize = 8.sp
                        )
                    }
                }
                RetroAmpButton(
                    label = if (allow3dAutoRotate) "3D AUTO-ROTATE: ON" else "3D AUTO-ROTATE: OFF (LOCKED)",
                    active = allow3dAutoRotate,
                    onClick = onToggleAllow3dAutoRotate,
                    modifier = Modifier.fillMaxWidth(),
                    fontSize = 9.sp
                )
                if (videoFitMode == 3) {
                    Text(
                        text = "3D TILT: Concave theater wrap + 2.5D depth parallax (applies to 3D Video & 3D Visualizer).",
                        color = RetroAmpColors.NeonGreen,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 9.sp
                    )
                }

                // SECTION 2B: BASS VIBRATION SYNC (SURFACE-CONDUCTED HAPTIC BASS)
                PrefsSectionLabel("BASS VIBRATION SYNC")
                RetroAmpButton(
                    label = if (bassHapticEnabled) "HAPTIC BASS SYNC: ON" else "HAPTIC BASS SYNC: OFF",
                    active = bassHapticEnabled,
                    onClick = onToggleBassHaptic,
                    modifier = Modifier.fillMaxWidth(),
                    fontSize = 9.sp
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "STRENGTH:",
                        color = Color(0xFFB7BED6),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 9.sp
                    )
                    RetroAmpPrefs.bassHapticIntensityOptions.forEach { (value, label) ->
                        RetroAmpButton(
                            label = label,
                            active = kotlin.math.abs(bassHapticIntensity - value) < 0.05f,
                            onClick = { onSelectBassHapticIntensity(value) },
                            modifier = Modifier.weight(1f),
                            fontSize = 8.sp
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = "PROFILE:",
                        color = Color(0xFFB7BED6),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 8.sp
                    )
                    RetroAmpPrefs.bassHapticModes.forEachIndexed { idx, label ->
                        RetroAmpButton(
                            label = label,
                            active = bassHapticMode == idx,
                            onClick = { onSelectBassHapticMode(idx) },
                            modifier = Modifier.weight(1f),
                            fontSize = 7.sp
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = "RESONANCE:",
                        color = Color(0xFFB7BED6),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 8.sp
                    )
                    RetroAmpPrefs.bassHapticResonanceOptions.forEachIndexed { idx, label ->
                        RetroAmpButton(
                            label = label,
                            active = bassHapticResonance == idx,
                            onClick = { onSelectBassHapticResonance(idx) },
                            modifier = Modifier.weight(1f),
                            fontSize = 7.sp
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val hzLabel = if (bassHapticResonance == 0) {
                        "SWEEP: AUTO"
                    } else {
                        "SWEEP: ${bassHapticResonanceHz}Hz"
                    }
                    Text(
                        text = hzLabel,
                        color = Color(0xFFB7BED6),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 9.sp
                    )
                    Slider(
                        value = bassHapticResonanceHz.toFloat(),
                        onValueChange = { onChangeBassHapticResonanceHz(it.toInt().coerceIn(15, 75)) },
                        valueRange = 15f..75f,
                        modifier = Modifier.weight(1f).height(26.dp),
                        colors = SliderDefaults.colors(
                            thumbColor = RetroAmpColors.NeonGreen,
                            activeTrackColor = RetroAmpColors.NeonGreen,
                            inactiveTrackColor = RetroAmpColors.ChassisMid
                        )
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "SYNC DELAY: ${bassHapticDelayMs}ms",
                        color = Color(0xFFB7BED6),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 9.sp
                    )
                    Slider(
                        value = bassHapticDelayMs.toFloat(),
                        onValueChange = { onChangeBassHapticDelayMs(((it / 10f).toInt() * 10).coerceIn(0, 300)) },
                        valueRange = 0f..300f,
                        modifier = Modifier.weight(1f).height(26.dp),
                        colors = SliderDefaults.colors(
                            thumbColor = RetroAmpColors.NeonGreen,
                            activeTrackColor = RetroAmpColors.NeonGreen,
                            inactiveTrackColor = RetroAmpColors.ChassisMid
                        )
                    )
                }
                if (bassHapticThudAvailable) {
                    RetroAmpButton(
                        label = if (bassHapticThudPunch) "LRA THUD PUNCH (PRIMITIVE_THUD): ON" else "LRA THUD PUNCH (PRIMITIVE_THUD): OFF",
                        active = bassHapticThudPunch,
                        onClick = onToggleBassHapticThudPunch,
                        modifier = Modifier.fillMaxWidth(),
                        fontSize = 9.sp
                    )
                }
                if (bassHapticNativeAvailable) {
                    RetroAmpButton(
                        label = if (bassHapticNativeDsp) "NATIVE MIXER DSP: ON" else "NATIVE MIXER DSP: OFF",
                        active = bassHapticNativeDsp,
                        onClick = onToggleBassHapticNativeDsp,
                        modifier = Modifier.fillMaxWidth(),
                        fontSize = 9.sp
                    )
                }
                if (bassHapticEnabled) {
                    Text(
                        text = "RINGTONE-RAIL HAPTICS: Try INVERT (full-power continuous + beat-cut breaks) or CONT (always-on surge). Adjust Sync Delay for speaker/BT.",
                        color = RetroAmpColors.NeonGreen,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 9.sp
                    )
                }

                // SECTION 3: PLAYBACK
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
                RetroAmpButton(
                    label = if (vis3dMode) "3D GYRO PERSPECTIVE: ON" else "3D GYRO PERSPECTIVE: OFF",
                    active = vis3dMode,
                    onClick = onToggleVis3dMode,
                    modifier = Modifier.fillMaxWidth(),
                    fontSize = 9.sp
                )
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

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text("PARTICLES:", color = Color(0xFFB7BED6), fontFamily = FontFamily.Monospace, fontSize = 9.sp)
                    RetroAmpPrefs.visParticlesModes.forEachIndexed { idx, lbl ->
                        RetroAmpButton(
                            label = lbl,
                            active = visParticlesMode == idx,
                            onClick = { onSelectVisParticlesMode(idx) },
                            modifier = Modifier.weight(1f),
                            fontSize = 8.sp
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
