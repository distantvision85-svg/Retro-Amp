package com.retroamp.player.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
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
import android.Manifest
import android.content.Intent
import android.net.Uri
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.retroamp.player.BuildConfig
import com.retroamp.player.data.AppUpdateChecker
import com.retroamp.player.data.ReleaseUpdateInfo
import com.retroamp.player.service.AudioVisAnalyzer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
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
import com.retroamp.player.data.VisCustomConfig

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
    hapticTouchEnabled: Boolean,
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
    visPresetIndex: Int,
    visColorMode: Int,
    visParticlesMode: Int,
    vis3dMode: Boolean,
    visCustomConfig: VisCustomConfig,
    copyLocalFiles: Boolean,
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
    onToggleHapticTouch: () -> Unit,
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
    onSelectVisPreset: (Int) -> Unit,
    onUpdateVisCustomConfig: (VisCustomConfig) -> Unit,
    onOpenVisCustomizer: () -> Unit,
    onToggleCopyLocalFiles: () -> Unit,
    onVerifyLibrary: () -> Unit,
    onResetEq: () -> Unit,
    onRequestBatteryUnrestricted: () -> Unit,
    onCloseApp: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var micVisActive by remember { mutableStateOf(AudioVisAnalyzer.micModeActive) }
    var micStatusNote by remember { mutableStateOf<String?>(null) }
    val micPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val started = AudioVisAnalyzer.startMicCapture(context)
            micVisActive = started
            micStatusNote = if (started) "LIVE ROOM MIC ACTIVE" else "MIC INIT FAILED"
        } else {
            micVisActive = false
            micStatusNote = "MIC PERMISSION DENIED"
        }
    }

    var isCheckingUpdate by remember { mutableStateOf(false) }
    var isDownloadingUpdate by remember { mutableStateOf(false) }
    var downloadPct by remember { mutableIntStateOf(0) }
    var updateInfo by remember { mutableStateOf<ReleaseUpdateInfo?>(null) }
    var autoUpdateEnabled by remember { mutableStateOf(RetroAmpPrefs.getAutoUpdateEnabled(context)) }
    val activeLibraryTheme = ThemeLibraryCatalog.findById(skinId)
    var themeLibraryExpanded by remember { mutableStateOf(activeLibraryTheme != null) }
    var selectedThemeCategory by remember {
        mutableStateOf(activeLibraryTheme?.category ?: ThemeLibraryCatalog.categories.first())
    }
    val cachedReadyUpdate = remember { AppUpdateChecker.findReadyCachedUpdate(context) }
    var updateStatus by remember {
        mutableStateOf(
            if (cachedReadyUpdate != null) {
                "READY TO INSTALL: ${cachedReadyUpdate.tagName} (DOWNLOADED)"
            } else {
                "INSTALLED: v${BuildConfig.VERSION_NAME}"
            }
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.86f)
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(vertical = 12.dp)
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
                    text = "ULTRA-AMP PREFERENCES (CTRL+P)",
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
                    .weight(1f)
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

                val totalThemes = ThemeLibraryCatalog.entries.size
                val totalPacks = ThemeLibraryCatalog.categories.size
                val libLabel = if (activeLibraryTheme != null) {
                    "THEME LIBRARY ($totalThemes) • #${activeLibraryTheme.conceptNumber} ${activeLibraryTheme.name}"
                } else if (themeLibraryExpanded) {
                    "HIDE THEME LIBRARY ($totalThemes THEMES)"
                } else {
                    "THEME LIBRARY ($totalThemes THEMES • $totalPacks PACKS)"
                }
                RetroAmpButton(
                    label = libLabel,
                    active = themeLibraryExpanded || activeLibraryTheme != null,
                    onClick = { themeLibraryExpanded = !themeLibraryExpanded },
                    modifier = Modifier.fillMaxWidth(),
                    fontSize = 9.sp
                )

                if (themeLibraryExpanded) {
                    val packThemes = ThemeLibraryCatalog.byCategory(selectedThemeCategory)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(RetroAmpColors.LcdBlack)
                            .retroAmpBevel(recessed = true)
                            .padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "PACK: $selectedThemeCategory (${packThemes.size} THEMES)",
                            color = RetroAmpColors.TitleBarGold,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.sp
                        )
                        ThemeLibraryCatalog.categories.chunked(5).forEach { catRow ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                catRow.forEach { cat ->
                                    RetroAmpButton(
                                        label = cat,
                                        active = selectedThemeCategory == cat,
                                        onClick = { selectedThemeCategory = cat },
                                        modifier = Modifier.weight(1f),
                                        fontSize = 7.sp
                                    )
                                }
                                if (catRow.size < 5) {
                                    repeat(5 - catRow.size) {
                                        Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                        packThemes.chunked(2).forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                pair.forEach { entry ->
                                    val isSelected = skinId == entry.id
                                    val cardBg = if (isSelected) RetroAmpColors.TitleBarActive else RetroAmpColors.ChassisMid
                                    val isCardLight = (0.299f * cardBg.red + 0.587f * cardBg.green + 0.114f * cardBg.blue) > 0.58f
                                    val cardTextColor = if (isSelected) {
                                        if (isCardLight) Color(0xFF141824) else RetroAmpColors.NeonGreen
                                    } else {
                                        if (isCardLight) Color(0xFF1A1E2E) else Color(0xFFE0E5F5)
                                    }
                                    Row(
                                        modifier = Modifier
                                            .weight(1f)
                                            .background(cardBg)
                                            .retroAmpBevel(recessed = isSelected)
                                            .clickable { onSelectSkin(entry.id) }
                                            .padding(horizontal = 6.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(9.dp)
                                                .clip(CircleShape)
                                                .background(entry.palette.chassisDark)
                                                .border(1.dp, entry.palette.neonGreen, CircleShape)
                                        )
                                        Box(
                                            modifier = Modifier
                                                .size(9.dp)
                                                .clip(CircleShape)
                                                .background(entry.palette.titleBarActive)
                                        )
                                        Box(
                                            modifier = Modifier
                                                .size(9.dp)
                                                .clip(CircleShape)
                                                .background(entry.palette.neonGreen)
                                        )
                                        Text(
                                            text = "${entry.conceptNumber}. ${entry.name}",
                                            color = cardTextColor,
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 8.sp,
                                            maxLines = 1
                                        )
                                    }
                                }
                                if (pair.size == 1) {
                                    Spacer(Modifier.weight(1f))
                                }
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

                // SECTION 2B: HAPTIC TOUCH FEEDBACK
                PrefsSectionLabel("HAPTIC TOUCH FEEDBACK")
                RetroAmpButton(
                    label = if (hapticTouchEnabled) "HAPTIC TOUCH FEEDBACK: ON" else "HAPTIC TOUCH FEEDBACK: OFF",
                    active = hapticTouchEnabled,
                    onClick = onToggleHapticTouch,
                    modifier = Modifier.fillMaxWidth(),
                    fontSize = 9.sp
                )
                Text(
                    text = "Crisp tactile click on deck buttons, sliders, EQ faders, and controls.",
                    color = if (hapticTouchEnabled) RetroAmpColors.NeonGreen else Color(0xFF9AA2BE),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 9.sp
                )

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
                val customFxCount = visCustomConfig.activeCustomCount()
                RetroAmpButton(
                    label = if (customFxCount > 0) "OPEN VISUALIZER CUSTOMIZER ($customFxCount FX ACTIVE)" else "OPEN VISUALIZER CUSTOMIZER (PREVIEW & FX)",
                    active = customFxCount > 0,
                    onClick = onOpenVisCustomizer,
                    modifier = Modifier.fillMaxWidth(),
                    fontSize = 9.sp
                )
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
                    Text("SENS:", color = Color(0xFFB7BED6), fontFamily = FontFamily.Monospace, fontSize = 10.sp)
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

                // Beat Reaction Amplitude
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = "BEAT REACTION AMPLITUDE:",
                        color = Color(0xFFB7BED6),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 9.sp
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        VisCustomConfig.beatAmplitudeOptions.forEach { (ampVal, lbl) ->
                            RetroAmpButton(
                                label = lbl,
                                active = kotlin.math.abs(visCustomConfig.beatAmplitude - ampVal) < 0.08f,
                                onClick = { onUpdateVisCustomConfig(visCustomConfig.copy(beatAmplitude = ampVal)) },
                                modifier = Modifier.weight(1f),
                                fontSize = 7.sp
                            )
                        }
                    }
                }

                // Per-Visualization Beat Reactive Effect Targets
                val safeBeatPreset = visPresetIndex.coerceIn(0, VIS_PRESET_NAMES.lastIndex)
                val currentBeatMask = visCustomConfig.beatMaskFor(safeBeatPreset)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(RetroAmpColors.LcdBlack)
                        .retroAmpBevel(recessed = true)
                        .padding(5.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        RetroAmpButton(
                            label = "◀",
                            onClick = {
                                onSelectVisPreset((safeBeatPreset - 1 + VIS_PRESET_NAMES.size) % VIS_PRESET_NAMES.size)
                            },
                            fontSize = 8.sp
                        )
                        Text(
                            text = "BEAT FX: ${VIS_PRESET_NAMES[safeBeatPreset]}",
                            color = RetroAmpColors.NeonGreen,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.sp,
                            modifier = Modifier.weight(1f)
                        )
                        RetroAmpButton(
                            label = "▶",
                            onClick = {
                                onSelectVisPreset((safeBeatPreset + 1) % VIS_PRESET_NAMES.size)
                            },
                            fontSize = 8.sp
                        )
                    }
                    VisCustomConfig.beatTargetOptions.chunked(3).forEach { rowTargets ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            rowTargets.forEach { (bit, lbl) ->
                                val on = (currentBeatMask and bit) != 0
                                RetroAmpButton(
                                    label = lbl,
                                    active = on,
                                    onClick = {
                                        onUpdateVisCustomConfig(visCustomConfig.toggleBeatTarget(safeBeatPreset, bit))
                                    },
                                    modifier = Modifier.weight(1f),
                                    fontSize = 7.sp
                                )
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        RetroAmpButton(
                            label = if (currentBeatMask == VisCustomConfig.BEAT_ALL) "ALL OFF" else "ALL ON",
                            onClick = {
                                val nextMask = if (currentBeatMask == VisCustomConfig.BEAT_ALL) 0 else VisCustomConfig.BEAT_ALL
                                onUpdateVisCustomConfig(visCustomConfig.setBeatMaskForPreset(safeBeatPreset, nextMask))
                            },
                            modifier = Modifier.weight(1f),
                            fontSize = 7.sp
                        )
                        RetroAmpButton(
                            label = "APPLY TO ALL ${VIS_PRESET_NAMES.size}",
                            onClick = {
                                onUpdateVisCustomConfig(
                                    visCustomConfig.applyBeatMaskToAll(currentBeatMask, VIS_PRESET_NAMES.size)
                                )
                            },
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

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text("COLOR PALETTE:", color = Color(0xFFB7BED6), fontFamily = FontFamily.Monospace, fontSize = 9.sp)
                    RetroAmpPrefs.visColorModes.chunked(5).forEachIndexed { rowIdx, rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            rowItems.forEachIndexed { colIdx, lbl ->
                                val idx = rowIdx * 5 + colIdx
                                RetroAmpButton(
                                    label = lbl,
                                    active = visColorMode == idx,
                                    onClick = { onSelectVisColorMode(idx) },
                                    modifier = Modifier.weight(1f),
                                    fontSize = 7.sp
                                )
                            }
                        }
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

                RetroAmpButton(
                    label = if (micVisActive) "LIVE ROOM MIC VIS: ON (REACTS WHEN IDLE)" else "LIVE ROOM MIC VIS: OFF (OPTIONAL)",
                    active = micVisActive,
                    onClick = {
                        if (micVisActive) {
                            AudioVisAnalyzer.stopMicCapture()
                            micVisActive = false
                            micStatusNote = "MIC VIS STOPPED"
                        } else {
                            val hasPerm = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.RECORD_AUDIO
                            ) == PackageManager.PERMISSION_GRANTED
                            if (hasPerm) {
                                val started = AudioVisAnalyzer.startMicCapture(context)
                                micVisActive = started
                                micStatusNote = if (started) "LIVE ROOM MIC ACTIVE" else "MIC INIT FAILED"
                            } else {
                                micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    fontSize = 8.5.sp
                )
                if (micStatusNote != null) {
                    Text(
                        text = micStatusNote!!,
                        color = if (micVisActive) RetroAmpColors.NeonGreen else RetroAmpColors.TitleBarGold,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 8.5.sp
                    )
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
                RetroAmpButton(
                    label = if (copyLocalFiles) "LOCAL IMPORT: COPY OFFLINE (DUPES STORAGE)" else "LOCAL IMPORT: DIRECT URI (ZERO COPY)",
                    active = !copyLocalFiles,
                    onClick = onToggleCopyLocalFiles,
                    modifier = Modifier.fillMaxWidth(),
                    fontSize = 9.sp
                )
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
                // SECTION 5: IN-APP GITHUB RELEASE UPDATER
                PrefsSectionLabel("APP UPDATES")
                RetroAmpButton(
                    label = if (autoUpdateEnabled) "AUTO-UPDATE IN BACKGROUND: ON" else "AUTO-UPDATE IN BACKGROUND: OFF",
                    active = autoUpdateEnabled,
                    onClick = {
                        autoUpdateEnabled = !autoUpdateEnabled
                        RetroAmpPrefs.setAutoUpdateEnabled(context, autoUpdateEnabled)
                    },
                    modifier = Modifier.fillMaxWidth(),
                    fontSize = 8.5.sp
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(RetroAmpColors.LcdBlack)
                        .retroAmpBevel(recessed = true)
                        .padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = updateStatus,
                        color = if (updateInfo != null) RetroAmpColors.TitleBarGold else RetroAmpColors.NeonGreen,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.5.sp
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        RetroAmpButton(
                            label = if (isCheckingUpdate) "CHECKING..." else "CHECK FOR UPDATES",
                            onClick = {
                                if (!isCheckingUpdate && !isDownloadingUpdate) {
                                    isCheckingUpdate = true
                                    updateStatus = "CHECKING GITHUB RELEASES..."
                                    scope.launch {
                                        val res = withContext(Dispatchers.IO) {
                                            AppUpdateChecker.checkLatestRelease(BuildConfig.VERSION_NAME)
                                        }
                                        isCheckingUpdate = false
                                        res.fold(
                                            onSuccess = { info ->
                                                updateInfo = info
                                                updateStatus = if (info != null) {
                                                    val mb = if (info.apkSizeBytes > 0L) {
                                                        " (%.1f MB)".format(info.apkSizeBytes / (1024f * 1024f))
                                                    } else ""
                                                    "NEW RELEASE: ${info.tagName}$mb"
                                                } else {
                                                    "UP TO DATE (v${BuildConfig.VERSION_NAME})"
                                                }
                                            },
                                            onFailure = { err ->
                                                updateStatus = "UPDATE CHECK FAILED: ${err.message ?: "OFFLINE"}"
                                            }
                                        )
                                    }
                                }
                            },
                            modifier = Modifier.weight(1f),
                            fontSize = 8.5.sp
                        )
                        val avail = updateInfo
                        if (avail == null && cachedReadyUpdate != null) {
                            RetroAmpButton(
                                label = "INSTALL ${cachedReadyUpdate.tagName}",
                                active = true,
                                onClick = {
                                    AppUpdateChecker.launchApkInstaller(context, cachedReadyUpdate.apkFile)
                                        .fold(
                                            onSuccess = {
                                                updateStatus = "LAUNCHED INSTALLER FOR ${cachedReadyUpdate.tagName}"
                                            },
                                            onFailure = { err ->
                                                updateStatus = "INSTALL FAILED: ${err.message ?: "ERROR"}"
                                            }
                                        )
                                },
                                modifier = Modifier.weight(1f),
                                fontSize = 8.5.sp
                            )
                        }
                        if (avail != null) {
                            RetroAmpButton(
                                label = if (isDownloadingUpdate) "DL ${downloadPct}%" else "INSTALL ${avail.tagName}",
                                active = true,
                                onClick = {
                                    if (!isDownloadingUpdate) {
                                        isDownloadingUpdate = true
                                        downloadPct = 0
                                        updateStatus = "DOWNLOADING ${avail.tagName}..."
                                        scope.launch {
                                            val dlRes = withContext(Dispatchers.IO) {
                                                AppUpdateChecker.downloadAndInstallApk(context, avail) { pct ->
                                                    downloadPct = pct
                                                }
                                            }
                                            isDownloadingUpdate = false
                                            dlRes.fold(
                                                onSuccess = {
                                                    updateStatus = "LAUNCHED INSTALLER FOR ${avail.tagName}"
                                                },
                                                onFailure = { err ->
                                                    updateStatus = "INSTALL FAILED: ${err.message ?: "ERROR"}"
                                                }
                                            )
                                        }
                                    }
                                },
                                modifier = Modifier.weight(1f),
                                fontSize = 8.5.sp
                            )
                        }
                    }
                }

                RetroAmpButton(
                    label = "PRIVACY POLICY",
                    onClick = {
                        try {
                            context.startActivity(
                                Intent(
                                    Intent.ACTION_VIEW,
                                    Uri.parse("https://github.com/distantvision85-svg/Retro-Amp/blob/main/PRIVACY_POLICY.md")
                                )
                            )
                        } catch (_: Exception) {}
                    },
                    modifier = Modifier.fillMaxWidth(),
                    fontSize = 9.sp
                )
                RetroAmpButton(
                    label = "SAVE STATE & CLOSE APP",
                    onClick = onCloseApp,
                    modifier = Modifier.fillMaxWidth(),
                    fontSize = 9.sp
                )
                Spacer(Modifier.height(24.dp))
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
