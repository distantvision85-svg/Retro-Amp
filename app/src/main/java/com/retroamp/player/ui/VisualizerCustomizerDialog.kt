package com.retroamp.player.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.retroamp.player.data.UltraAmpPrefs
import com.retroamp.player.data.VisCustomConfig
import com.retroamp.player.data.VisPresetProfile
import com.retroamp.player.service.AudioVisAnalyzer
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class CustomizerTab(val label: String) {
    SCENE("SCENE"),
    NEON("NEON"),
    COLOR("COLOR"),
    MOTION("MOTION"),
    FX("FX"),
    BEAT("BEAT")
}

@Composable
fun VisualizerCustomizerDialog(
    isPlaying: Boolean,
    visPresetIndex: Int,
    visSensitivity: Float,
    visEcoFps: Boolean,
    visBrightness: Float,
    visSpeed: Float,
    visTrails: Float,
    visColorMode: Int,
    visParticlesMode: Int,
    vis3dMode: Boolean,
    tilt3dSensitivity: Float,
    video3dCurve: Float,
    customConfig: VisCustomConfig,
    onSelectVisPreset: (Int) -> Unit,
    onSelectVisColorMode: (Int) -> Unit,
    onSelectVisParticlesMode: (Int) -> Unit,
    onToggleVis3dMode: () -> Unit,
    onUpdateCustomConfig: (VisCustomConfig) -> Unit,
    onDismiss: () -> Unit
) {
    val view = LocalView.current
    val clipboardManager = LocalClipboardManager.current
    var shareStatus by remember { mutableStateOf<String?>(null) }
    val safePreset = visPresetIndex.coerceIn(0, VIS_PRESET_NAMES.lastIndex)
    val profile = customConfig.profileFor(safePreset)
    val presetFxCount = profile.activeCustomCount()
    val customPresetsCount = customConfig.customizedPresetCount()
    val themeScapes = VisCustomConfig.themeScapesFor(safePreset)
    val themeSwatches = VisCustomConfig.themeScapeSwatchesFor(safePreset)
    val safeScape = profile.themeScape.coerceIn(0, themeScapes.lastIndex)
    val safeGlobalColor = visColorMode.coerceIn(0, UltraAmpPrefs.visColorModes.lastIndex)

    var selectedTab by remember { mutableStateOf(CustomizerTab.SCENE) }
    var isBypassHeld by remember { mutableStateOf(false) }

    // In-session Undo / Redo stack
    val undoStack = remember { mutableStateListOf<VisCustomConfig>() }
    val redoStack = remember { mutableStateListOf<VisCustomConfig>() }

    // Live FPS + Audio telemetry HUD
    var liveFps by remember { mutableIntStateOf(60) }
    var liveBass by remember { mutableStateOf(0f) }
    var liveMid by remember { mutableStateOf(0f) }
    var liveTreb by remember { mutableStateOf(0f) }
    var liveBeat by remember { mutableStateOf(0f) }
    @Suppress("DEPRECATION")
    val customizerLifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(customizerLifecycleOwner) {
        customizerLifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                liveFps = UltraAmpGlRenderer.latestFps
                val f = AudioVisAnalyzer.latestFrame
                liveBass = f.bass.coerceIn(0f, 1f)
                liveMid = f.mid.coerceIn(0f, 1f)
                liveTreb = f.treble.coerceIn(0f, 1f)
                liveBeat = f.beat.coerceIn(0f, 1f)
                delay(110L)
            }
        }
    }

    fun applyConfigWithUndo(next: VisCustomConfig, recordUndo: Boolean = true) {
        if (next == customConfig) return
        if (recordUndo) {
            if (undoStack.size >= 30) undoStack.removeAt(0)
            undoStack.add(customConfig)
            redoStack.clear()
        }
        onUpdateCustomConfig(next)
    }

    fun updateThisPreset(recordUndo: Boolean = true, transform: (VisPresetProfile) -> VisPresetProfile) {
        applyConfigWithUndo(customConfig.updateProfile(safePreset, transform), recordUndo)
    }

    val previewConfig = if (isBypassHeld) VisCustomConfig(performanceMode = customConfig.performanceMode) else customConfig
    val gpuLevel = profile.gpuLoadLevel(safePreset)
    val gpuLabel = when (gpuLevel) {
        2 -> "GPU:HI"
        1 -> "GPU:MD"
        else -> "GPU:LO"
    }
    val gpuColor = when (gpuLevel) {
        2 -> Color(0xFFFF7043)
        1 -> UltraAmpColors.TitleBarGold
        else -> UltraAmpColors.NeonGreen
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.96f)
                .fillMaxHeight(0.94f)
                .ultraAmpDialogSurface(UltraAmpColors.ChassisDark)
                .padding(if (UltraAmpColors.activeDialogCornerRadius >= 14.dp) 10.dp else 6.dp)
        ) {
            // Header bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(30.dp)
                    .ultraAmpDialogHeaderBar()
                    .background(UltraAmpColors.TitleBarActive)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "PRO VIS STUDIO" + if (presetFxCount > 0) " [$presetFxCount FX]" else "",
                    color = UltraAmpColors.TitleBarGold,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                UltraAmpButton(label = "DONE", onClick = onDismiss, fontSize = 9.sp)
            }

            Spacer(Modifier.height(5.dp))

            // Pinned LIVE OpenGL Preview Screen + Telemetry + A/B Hold-to-Compare
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(176.dp)
                    .background(UltraAmpColors.LcdBlack)
                    .ultraAmpBevel(recessed = true)
                    .padding(2.dp)
            ) {
                UltraAmpGlVisualizer(
                    isPlaying = isPlaying,
                    presetIndex = safePreset,
                    sensitivity = visSensitivity,
                    ecoFps = visEcoFps,
                    brightness = visBrightness,
                    speedScale = visSpeed,
                    trailLevel = visTrails,
                    colorMode = visColorMode,
                    particleMode = visParticlesMode,
                    vis3dMode = vis3dMode,
                    tilt3dSensitivity = tilt3dSensitivity,
                    curveDepth = video3dCurve,
                    customConfig = previewConfig,
                    enableClick = false,
                    modifier = Modifier.fillMaxSize()
                )
                // Top-left Preset + Theme-Scape badge
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(4.dp)
                        .background(Color(0xB8000000))
                        .padding(horizontal = 5.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = if (isBypassHeld) "A/B ORIGINAL: ${VIS_PRESET_NAMES[safePreset]}"
                        else "${VIS_PRESET_NAMES[safePreset]} • ${themeScapes[safeScape]}",
                        color = if (isBypassHeld) UltraAmpColors.TitleBarGold else UltraAmpColors.NeonGreen,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 8.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                // Top-right Live FPS + GPU Load + Audio micro-bars
                Column(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                        .background(Color(0xB8000000))
                        .padding(horizontal = 5.dp, vertical = 2.dp),
                    horizontalAlignment = Alignment.End
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(
                            text = "${liveFps}FPS",
                            color = if (liveFps >= 48) UltraAmpColors.NeonGreen else Color(0xFFFFB74D),
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 7.5.sp
                        )
                        Text(
                            text = gpuLabel,
                            color = gpuColor,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 7.5.sp
                        )
                    }
                    Row(
                        modifier = Modifier.padding(top = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        TelemetryMiniBar(liveBass, Color(0xFFFF4081))
                        TelemetryMiniBar(liveMid, Color(0xFF00E5FF))
                        TelemetryMiniBar(liveTreb, Color(0xFF69F0AE))
                        TelemetryMiniBar(liveBeat, Color(0xFFFFD740))
                    }
                }
                // Bottom-left Hold-to-Compare A/B Bypass pill
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(4.dp)
                        .background(if (isBypassHeld) UltraAmpColors.TitleBarActive else Color(0xB8000000))
                        .border(1.dp, if (isBypassHeld) UltraAmpColors.TitleBarGold else Color(0x668090B0))
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onPress = {
                                    isBypassHeld = true
                                    tryAwaitRelease()
                                    isBypassHeld = false
                                }
                            )
                        }
                        .padding(horizontal = 6.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = if (isBypassHeld) "SHOWING ORIG" else "HOLD: A/B ORIG",
                        color = if (isBypassHeld) UltraAmpColors.TitleBarGold else Color(0xFFD0D8F0),
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 7.5.sp
                    )
                }
                // Bottom-right Customized count
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(4.dp)
                        .background(Color(0xB8000000))
                        .padding(horizontal = 5.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "CUSTOM: $customPresetsCount/${VIS_PRESET_NAMES.size}",
                        color = UltraAmpColors.TitleBarGold,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 7.5.sp
                    )
                }
            }

            Spacer(Modifier.height(5.dp))

            // Quick Transport + Undo/Redo + Random/Reset
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                UltraAmpButton(
                    label = "◀",
                    onClick = { onSelectVisPreset((safePreset - 1 + VIS_PRESET_NAMES.size) % VIS_PRESET_NAMES.size) },
                    modifier = Modifier.weight(0.65f),
                    fontSize = 9.sp
                )
                UltraAmpButton(
                    label = "▶",
                    onClick = { onSelectVisPreset((safePreset + 1) % VIS_PRESET_NAMES.size) },
                    modifier = Modifier.weight(0.65f),
                    fontSize = 9.sp
                )
                UltraAmpButton(
                    label = "UNDO",
                    active = undoStack.isNotEmpty(),
                    onClick = {
                        if (undoStack.isNotEmpty()) {
                            val prev = undoStack.removeAt(undoStack.lastIndex)
                            redoStack.add(customConfig)
                            onUpdateCustomConfig(prev)
                        }
                    },
                    modifier = Modifier.weight(1f),
                    fontSize = 7.5.sp
                )
                UltraAmpButton(
                    label = "REDO",
                    active = redoStack.isNotEmpty(),
                    onClick = {
                        if (redoStack.isNotEmpty()) {
                            val next = redoStack.removeAt(redoStack.lastIndex)
                            undoStack.add(customConfig)
                            onUpdateCustomConfig(next)
                        }
                    },
                    modifier = Modifier.weight(1f),
                    fontSize = 7.5.sp
                )
                UltraAmpButton(
                    label = "RAND",
                    onClick = { updateThisPreset { VisPresetProfile.randomMix() } },
                    modifier = Modifier.weight(1f),
                    fontSize = 7.5.sp
                )
                UltraAmpButton(
                    label = "RESET",
                    onClick = { applyConfigWithUndo(customConfig.resetProfile(safePreset)) },
                    modifier = Modifier.weight(1f),
                    fontSize = 7.5.sp
                )
            }

            LaunchedEffect(shareStatus) {
                if (shareStatus != null) {
                    delay(2200L)
                    shareStatus = null
                }
            }

            // Preset Share Codes (Export / Import via Clipboard)
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 3.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                UltraAmpButton(
                    label = "COPY CODE",
                    onClick = {
                        val code = customConfig.toShareCode(safePreset)
                        clipboardManager.setText(AnnotatedString(code))
                        shareStatus = "COPIED ${VIS_PRESET_NAMES[safePreset]} CODE"
                    },
                    modifier = Modifier.weight(1f),
                    fontSize = 7.5.sp
                )
                UltraAmpButton(
                    label = "PASTE CODE",
                    onClick = {
                        val raw = clipboardManager.getText()?.text.orEmpty()
                        val imported = customConfig.importShareCode(raw, targetPresetIndex = safePreset)
                        if (imported != null) {
                            applyConfigWithUndo(imported.first)
                            shareStatus = "IMPORTED INTO ${VIS_PRESET_NAMES[safePreset]}"
                        } else {
                            shareStatus = "INVALID SHARE CODE"
                        }
                    },
                    modifier = Modifier.weight(1f),
                    fontSize = 7.5.sp
                )
                shareStatus?.let { statusText ->
                    Text(
                        text = statusText,
                        color = if (statusText.startsWith("INVALID")) Color(0xFFFF7043) else UltraAmpColors.NeonGreen,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 7.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1.4f).padding(start = 4.dp)
                    )
                }
            }

            Spacer(Modifier.height(4.dp))

            // Row 2: Performance Tier + Copy To All + Reset All
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val perfLabel = VisCustomConfig.performanceModeOptions[
                    customConfig.performanceMode.coerceIn(0, VisCustomConfig.performanceModeOptions.lastIndex)
                ]
                UltraAmpButton(
                    label = "FPS: $perfLabel",
                    active = customConfig.performanceMode != 0,
                    onClick = {
                        val nextPerf = (customConfig.performanceMode + 1) % VisCustomConfig.performanceModeOptions.size
                        applyConfigWithUndo(customConfig.copy(performanceMode = nextPerf))
                    },
                    modifier = Modifier.weight(1.35f),
                    fontSize = 7.5.sp
                )
                UltraAmpButton(
                    label = "COPY ALL",
                    onClick = { applyConfigWithUndo(customConfig.copyProfileToAll(safePreset, VIS_PRESET_NAMES.size)) },
                    modifier = Modifier.weight(1f),
                    fontSize = 7.5.sp
                )
                UltraAmpButton(
                    label = "RESET ALL",
                    onClick = { applyConfigWithUndo(VisCustomConfig(performanceMode = customConfig.performanceMode)) },
                    modifier = Modifier.weight(1f),
                    fontSize = 7.5.sp
                )
            }

            Spacer(Modifier.height(5.dp))

            // 6-Tab Segmented Workbench Strip (active dots per tab)
            val tabHasOverrides = mapOf(
                CustomizerTab.SCENE to (profile.themeScape != 0 || abs(profile.effectSize - 1f) > 0.04f || profile.effectDirection != 0 || abs(profile.speedMultiplier - 1f) > 0.04f),
                CustomizerTab.NEON to (profile.neonIntensity > 0.04f || profile.neonEdgeMode != 0 || profile.neonFlicker > 0.04f || profile.animatedFrameMode != 0 || abs(profile.brightnessScale - 1f) > 0.04f || abs(profile.saturationScale - 1f) > 0.04f),
                CustomizerTab.COLOR to (profile.colorModeOverride >= 0 || profile.colorTransform != 0 || profile.glowMode != 1 || profile.prismLensMode != 1),
                CustomizerTab.MOTION to (profile.symmetryMode != 0 || profile.spaceWarpMode != 1 || profile.trailMode != 2 || profile.motionFxMode != 0),
                CustomizerTab.FX to (profile.spectrumOverlay != 0 || profile.waveformOverlay != 0 || profile.energyOverlay != 1 || profile.particlePhysics != 0 || profile.simulationLayer != 0 || profile.patternOverlay != 0 || profile.retroDisplayMode != 0 || profile.filmFramingMode != 1),
                CustomizerTab.BEAT to (abs(profile.beatAmplitude - 1f) > 0.04f || (profile.beatMask and VisCustomConfig.BEAT_ALL) != VisCustomConfig.BEAT_ALL)
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                CustomizerTab.values().forEach { tab ->
                    val isSelected = selectedTab == tab
                    val hasFx = tabHasOverrides[tab] == true
                    UltraAmpButton(
                        label = if (hasFx) "${tab.label}•" else tab.label,
                        active = isSelected,
                        onClick = {
                            UltraAmpHaptics.tick(view)
                            selectedTab = tab
                        },
                        modifier = Modifier.weight(1f),
                        fontSize = 7.5.sp
                    )
                }
            }

            Spacer(Modifier.height(5.dp))

            // Active Tab Content (zero endless scrolling!)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                when (selectedTab) {
                    CustomizerTab.SCENE -> {
                        CustomizerCategoryHeader("SCENE & THEME-SCAPE (${VIS_PRESET_NAMES[safePreset]})")
                        UltraDropdownRow(
                            label = "BASE VISUALIZATION",
                            options = VIS_PRESET_NAMES,
                            selectedIndex = safePreset,
                            onSelect = onSelectVisPreset
                        )
                        Text(
                            text = "THEME-SCAPE WORLDS (TAP TO SWITCH)",
                            color = Color(0xFFB8C2DF),
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 8.sp,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            themeScapes.forEachIndexed { idx, name ->
                                val swatch = themeSwatches.getOrElse(idx) { 0xFF00E5FFL to 0xFFFF2AD4L }
                                VisualSwatchChip(
                                    label = name,
                                    startColor = Color(swatch.first),
                                    endColor = Color(swatch.second),
                                    selected = idx == safeScape,
                                    onClick = { updateThisPreset { it.copy(themeScape = idx) } }
                                )
                            }
                        }
                        UltraSliderRow(
                            label = "EFFECT SIZING (ZOOM)",
                            value = profile.effectSize,
                            valueRange = 0.45f..2.00f,
                            defaultValue = 1.0f,
                            valueText = "${String.format("%.2f", profile.effectSize)}x",
                            onValueChange = { v -> updateThisPreset(recordUndo = false) { it.copy(effectSize = v) } },
                            onResetDefault = { updateThisPreset { it.copy(effectSize = 1.0f) } }
                        )
                        UltraDropdownRow(
                            label = "DIRECTION / FLOW",
                            options = VisCustomConfig.effectDirectionOptions,
                            selectedIndex = profile.effectDirection,
                            onSelect = { idx -> updateThisPreset { it.copy(effectDirection = idx) } }
                        )
                        UltraSliderRow(
                            label = "ANIMATION SPEED",
                            value = profile.speedMultiplier,
                            valueRange = 0.35f..2.00f,
                            defaultValue = 1.0f,
                            valueText = "${(profile.speedMultiplier * 100f).roundToInt()}%",
                            onValueChange = { v -> updateThisPreset(recordUndo = false) { it.copy(speedMultiplier = v) } },
                            onResetDefault = { updateThisPreset { it.copy(speedMultiplier = 1.0f) } }
                        )
                    }

                    CustomizerTab.NEON -> {
                        CustomizerCategoryHeader("NEON ENGINE & ANIMATED FRAMES")
                        UltraSliderRow(
                            label = "NEON GLOW BOOST",
                            value = profile.neonIntensity,
                            valueRange = 0.0f..1.50f,
                            defaultValue = 0.0f,
                            valueText = "${(profile.neonIntensity * 100f).roundToInt()}%",
                            onValueChange = { v -> updateThisPreset(recordUndo = false) { it.copy(neonIntensity = v) } },
                            onResetDefault = { updateThisPreset { it.copy(neonIntensity = 0.0f) } }
                        )
                        UltraDropdownRow(
                            label = "NEON EDGE OUTLINE",
                            options = VisCustomConfig.neonEdgeOptions,
                            selectedIndex = profile.neonEdgeMode,
                            onSelect = { idx -> updateThisPreset { it.copy(neonEdgeMode = idx) } }
                        )
                        UltraSliderRow(
                            label = "NEON SIGN FLICKER",
                            value = profile.neonFlicker,
                            valueRange = 0.0f..1.00f,
                            defaultValue = 0.0f,
                            valueText = "${(profile.neonFlicker * 100f).roundToInt()}%",
                            onValueChange = { v -> updateThisPreset(recordUndo = false) { it.copy(neonFlicker = v) } },
                            onResetDefault = { updateThisPreset { it.copy(neonFlicker = 0.0f) } }
                        )
                        UltraDropdownRow(
                            label = "ANIMATED FRAME",
                            options = VisCustomConfig.animatedFrameOptions,
                            selectedIndex = profile.animatedFrameMode,
                            onSelect = { idx -> updateThisPreset { it.copy(animatedFrameMode = idx) } }
                        )
                        UltraSliderRow(
                            label = "BRIGHTNESS",
                            value = profile.brightnessScale,
                            valueRange = 0.45f..1.75f,
                            defaultValue = 1.0f,
                            valueText = "${(profile.brightnessScale * 100f).roundToInt()}%",
                            onValueChange = { v -> updateThisPreset(recordUndo = false) { it.copy(brightnessScale = v) } },
                            onResetDefault = { updateThisPreset { it.copy(brightnessScale = 1.0f) } }
                        )
                        UltraSliderRow(
                            label = "COLOR SATURATION",
                            value = profile.saturationScale,
                            valueRange = 0.40f..1.80f,
                            defaultValue = 1.0f,
                            valueText = "${(profile.saturationScale * 100f).roundToInt()}%",
                            onValueChange = { v -> updateThisPreset(recordUndo = false) { it.copy(saturationScale = v) } },
                            onResetDefault = { updateThisPreset { it.copy(saturationScale = 1.0f) } }
                        )
                    }

                    CustomizerTab.COLOR -> {
                        CustomizerCategoryHeader("PALETTES, COLOR FX & OPTICS")
                        Text(
                            text = "COLOR PALETTE OVERRIDE (PER-VISUALIZATION)",
                            color = Color(0xFFB8C2DF),
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 8.sp
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            VisualSwatchChip(
                                label = "GLOBAL (${UltraAmpPrefs.visColorModes[safeGlobalColor]})",
                                startColor = Color(0xFF455A64),
                                endColor = Color(0xFF90A4AE),
                                selected = profile.colorModeOverride < 0,
                                onClick = {
                                    updateThisPreset { it.copy(colorModeOverride = -1) }
                                    onSelectVisColorMode(safeGlobalColor)
                                }
                            )
                            UltraAmpPrefs.visColorModes.forEachIndexed { idx, name ->
                                val sw = VisCustomConfig.paletteSwatchColors.getOrElse(idx) { 0xFF00E5FFL to 0xFFFF2AD4L }
                                VisualSwatchChip(
                                    label = name,
                                    startColor = Color(sw.first),
                                    endColor = Color(sw.second),
                                    selected = profile.colorModeOverride == idx,
                                    onClick = { updateThisPreset { it.copy(colorModeOverride = idx) } }
                                )
                            }
                        }
                        UltraDropdownRow(
                            label = "COLOR FX",
                            options = VisCustomConfig.colorTransformOptions,
                            selectedIndex = profile.colorTransform,
                            onSelect = { idx -> updateThisPreset { it.copy(colorTransform = idx) } }
                        )
                        UltraDropdownRow(
                            label = "GLOW & BLOOM",
                            options = VisCustomConfig.glowModeOptions,
                            selectedIndex = profile.glowMode,
                            onSelect = { idx -> updateThisPreset { it.copy(glowMode = idx) } }
                        )
                        UltraDropdownRow(
                            label = "PRISM & LENS FX",
                            options = VisCustomConfig.prismLensOptions,
                            selectedIndex = profile.prismLensMode,
                            onSelect = { idx -> updateThisPreset { it.copy(prismLensMode = idx) } }
                        )
                    }

                    CustomizerTab.MOTION -> {
                        CustomizerCategoryHeader("GEOMETRY, WARPS & 3D TILT")
                        UltraDropdownRow(
                            label = "SYMMETRY / KALEID",
                            options = VisCustomConfig.symmetryOptions,
                            selectedIndex = profile.symmetryMode,
                            onSelect = { idx -> updateThisPreset { it.copy(symmetryMode = idx) } }
                        )
                        UltraDropdownRow(
                            label = "SPACE WARP / LENS",
                            options = VisCustomConfig.spaceWarpOptions,
                            selectedIndex = profile.spaceWarpMode,
                            onSelect = { idx -> updateThisPreset { it.copy(spaceWarpMode = idx) } }
                        )
                        UltraDropdownRow(
                            label = "FEEDBACK TRAILS",
                            options = VisCustomConfig.trailModeOptions,
                            selectedIndex = profile.trailMode,
                            onSelect = { idx -> updateThisPreset { it.copy(trailMode = idx) } }
                        )
                        UltraDropdownRow(
                            label = "BEAT ZOOM & SPIN",
                            options = VisCustomConfig.motionFxOptions,
                            selectedIndex = profile.motionFxMode,
                            onSelect = { idx -> updateThisPreset { it.copy(motionFxMode = idx) } }
                        )
                        UltraDropdownRow(
                            label = "3D CONCAVE TILT",
                            options = listOf("OFF", "ON (3D GYRO)"),
                            selectedIndex = if (vis3dMode) 1 else 0,
                            onSelect = { idx -> if ((idx == 1) != vis3dMode) onToggleVis3dMode() }
                        )
                    }

                    CustomizerTab.FX -> {
                        CustomizerCategoryHeader("AUDIO OVERLAYS, PHYSICS & RETRO")
                        UltraDropdownRow(
                            label = "SPECTRUM OVERLAY",
                            options = VisCustomConfig.spectrumOverlayOptions,
                            selectedIndex = profile.spectrumOverlay,
                            onSelect = { idx -> updateThisPreset { it.copy(spectrumOverlay = idx) } }
                        )
                        UltraDropdownRow(
                            label = "WAVEFORM / SCOPE",
                            options = VisCustomConfig.waveformOverlayOptions,
                            selectedIndex = profile.waveformOverlay,
                            onSelect = { idx -> updateThisPreset { it.copy(waveformOverlay = idx) } }
                        )
                        UltraDropdownRow(
                            label = "ENERGY & BEAMS",
                            options = VisCustomConfig.energyOverlayOptions,
                            selectedIndex = profile.energyOverlay,
                            onSelect = { idx -> updateThisPreset { it.copy(energyOverlay = idx) } }
                        )
                        UltraDropdownRow(
                            label = "PARTICLE DENSITY",
                            options = UltraAmpPrefs.visParticlesModes,
                            selectedIndex = visParticlesMode.coerceIn(0, UltraAmpPrefs.visParticlesModes.lastIndex),
                            onSelect = onSelectVisParticlesMode
                        )
                        UltraDropdownRow(
                            label = "PARTICLE PHYSICS",
                            options = VisCustomConfig.particlePhysicsOptions,
                            selectedIndex = profile.particlePhysics,
                            onSelect = { idx -> updateThisPreset { it.copy(particlePhysics = idx) } }
                        )
                        UltraDropdownRow(
                            label = "SIMULATION LAYER",
                            options = VisCustomConfig.simulationLayerOptions,
                            selectedIndex = profile.simulationLayer,
                            onSelect = { idx -> updateThisPreset { it.copy(simulationLayer = idx) } }
                        )
                        UltraDropdownRow(
                            label = "PATTERN OVERLAY",
                            options = VisCustomConfig.patternOverlayOptions,
                            selectedIndex = profile.patternOverlay,
                            onSelect = { idx -> updateThisPreset { it.copy(patternOverlay = idx) } }
                        )
                        UltraDropdownRow(
                            label = "RETRO DISPLAY",
                            options = VisCustomConfig.retroDisplayOptions,
                            selectedIndex = profile.retroDisplayMode,
                            onSelect = { idx -> updateThisPreset { it.copy(retroDisplayMode = idx) } }
                        )
                        UltraDropdownRow(
                            label = "FILM & FRAMING",
                            options = VisCustomConfig.filmFramingOptions,
                            selectedIndex = profile.filmFramingMode,
                            onSelect = { idx -> updateThisPreset { it.copy(filmFramingMode = idx) } }
                        )
                    }

                    CustomizerTab.BEAT -> {
                        CustomizerCategoryHeader("BEAT REACTION (${VIS_PRESET_NAMES[safePreset]})")
                        UltraSliderRow(
                            label = "BEAT AMPLITUDE",
                            value = profile.beatAmplitude,
                            valueRange = 0.0f..2.10f,
                            defaultValue = 1.0f,
                            valueText = "${(profile.beatAmplitude * 100f).roundToInt()}%",
                            onValueChange = { v -> updateThisPreset(recordUndo = false) { it.copy(beatAmplitude = v) } },
                            onResetDefault = { updateThisPreset { it.copy(beatAmplitude = 1.0f) } }
                        )
                        val previewBeatMask = profile.beatMask and VisCustomConfig.BEAT_ALL
                        VisCustomConfig.beatTargetOptions.chunked(3).forEach { rowTargets ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                rowTargets.forEach { (bit, lbl) ->
                                    UltraAmpButton(
                                        label = lbl,
                                        active = (previewBeatMask and bit) != 0,
                                        onClick = { applyConfigWithUndo(customConfig.toggleBeatTarget(safePreset, bit)) },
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
                            UltraAmpButton(
                                label = if (previewBeatMask == VisCustomConfig.BEAT_ALL) "ALL TARGETS OFF" else "ALL TARGETS ON",
                                onClick = {
                                    val nextMask = if (previewBeatMask == VisCustomConfig.BEAT_ALL) 0 else VisCustomConfig.BEAT_ALL
                                    applyConfigWithUndo(customConfig.setBeatMaskForPreset(safePreset, nextMask))
                                },
                                modifier = Modifier.weight(1f),
                                fontSize = 7.5.sp
                            )
                            UltraAmpButton(
                                label = "APPLY BEAT TO ALL",
                                onClick = {
                                    applyConfigWithUndo(customConfig.applyBeatMaskToAll(previewBeatMask, VIS_PRESET_NAMES.size))
                                },
                                modifier = Modifier.weight(1f),
                                fontSize = 7.5.sp
                            )
                        }
                    }
                }

                Spacer(Modifier.height(6.dp))
            }
        }
    }
}

@Composable
private fun TelemetryMiniBar(level: Float, color: Color) {
    Box(
        modifier = Modifier
            .width(4.dp)
            .height(14.dp)
            .background(Color(0x44FFFFFF)),
        contentAlignment = Alignment.BottomCenter
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(level.coerceIn(0.08f, 1f))
                .background(color)
        )
    }
}

@Composable
private fun VisualSwatchChip(
    label: String,
    startColor: Color,
    endColor: Color,
    selected: Boolean,
    onClick: () -> Unit
) {
    val view = LocalView.current
    Column(
        modifier = Modifier
            .width(108.dp)
            .background(if (selected) UltraAmpColors.TitleBarActive else UltraAmpColors.ChassisMid)
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) UltraAmpColors.NeonGreen else Color(0xFF3A425C)
            )
            .clickable {
                UltraAmpHaptics.tick(view)
                onClick()
            }
            .padding(4.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .background(Brush.horizontalGradient(listOf(startColor, endColor)))
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = label,
            color = if (selected) UltraAmpColors.NeonGreen else Color(0xFFD8DEF0),
            fontFamily = FontFamily.Monospace,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            fontSize = 7.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun UltraSliderRow(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    defaultValue: Float,
    valueText: String,
    onValueChange: (Float) -> Unit,
    onResetDefault: () -> Unit
) {
    val isCustom = abs(value - defaultValue) > 0.04f
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(UltraAmpColors.ChassisMid)
            .ultraAmpBevel(recessed = false)
            .pointerInput(defaultValue) {
                detectTapGestures(onDoubleTap = { onResetDefault() })
            }
            .padding(horizontal = 6.dp, vertical = 3.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                color = Color(0xFFD0D6EA),
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 8.5.sp
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = valueText,
                    color = if (isCustom) UltraAmpColors.NeonGreen else Color(0xFF9AA2BE),
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 8.5.sp
                )
                if (isCustom) {
                    Text(
                        text = "↺",
                        color = UltraAmpColors.TitleBarGold,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        modifier = Modifier.clickable { onResetDefault() }
                    )
                }
            }
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            modifier = Modifier
                .fillMaxWidth()
                .height(24.dp),
            colors = SliderDefaults.colors(
                thumbColor = if (isCustom) UltraAmpColors.NeonGreen else UltraAmpColors.TitleBarGold,
                activeTrackColor = UltraAmpColors.NeonGreen,
                inactiveTrackColor = UltraAmpColors.LcdBlack
            )
        )
    }
}

@Composable
private fun CustomizerCategoryHeader(title: String) {
    Text(
        text = "▸ $title",
        color = UltraAmpColors.TitleBarGold,
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Bold,
        fontSize = 9.5.sp,
        modifier = Modifier.padding(top = 2.dp)
    )
}

@Composable
private fun UltraDropdownRow(
    label: String,
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit
) {
    val view = LocalView.current
    var expanded by remember { mutableStateOf(false) }
    val safeIdx = selectedIndex.coerceIn(0, options.lastIndex)
    val selectedText = options[safeIdx]
    val isActive = selectedText != "OFF" && selectedText != "OFF (CRISP)"

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(UltraAmpColors.ChassisMid)
            .ultraAmpBevel(recessed = false)
            .padding(horizontal = 6.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            color = UltraAmpColors.TextPrimary,
            fontFamily = UltraAmpColors.activeDeckFont,
            fontWeight = FontWeight.Bold,
            fontSize = 9.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(6.dp))
        Box {
            Row(
                modifier = Modifier
                    .width(146.dp)
                    .background(if (isActive) UltraAmpColors.TitleBarActive else UltraAmpColors.LcdBlack)
                    .ultraAmpBevel(recessed = true)
                    .clickable {
                        UltraAmpHaptics.tap(view)
                        expanded = true
                    }
                    .padding(horizontal = 6.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = selectedText,
                    color = if (isActive) UltraAmpColors.NeonGreen else UltraAmpColors.TextSecondary,
                    fontFamily = UltraAmpColors.activeDeckFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 8.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "▾",
                    color = UltraAmpColors.TitleBarGold,
                    fontFamily = UltraAmpColors.activeDeckFont,
                    fontSize = 10.sp
                )
            }

            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                modifier = Modifier
                    .background(UltraAmpColors.ChassisDark)
                    .border(1.5.dp, UltraAmpColors.BevelLight)
            ) {
                options.forEachIndexed { idx, opt ->
                    val isSel = idx == safeIdx
                    DropdownMenuItem(
                        modifier = Modifier.background(
                            if (isSel) UltraAmpColors.PlaylistActiveBg else UltraAmpColors.ChassisDark
                        ),
                        text = {
                            Text(
                                text = if (isSel) "● $opt" else "  $opt",
                                color = if (isSel) UltraAmpColors.PlaylistActiveText else UltraAmpColors.TextPrimary,
                                fontFamily = UltraAmpColors.activeDeckFont,
                                fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal,
                                fontSize = 10.sp
                            )
                        },
                        onClick = {
                            UltraAmpHaptics.tick(view)
                            expanded = false
                            onSelect(idx)
                        }
                    )
                }
            }
        }
    }
}
