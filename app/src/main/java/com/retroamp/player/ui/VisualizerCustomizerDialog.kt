package com.retroamp.player.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.retroamp.player.data.RetroAmpPrefs
import com.retroamp.player.data.VisCustomConfig
import com.retroamp.player.data.VisPresetProfile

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
    val safePreset = visPresetIndex.coerceIn(0, VIS_PRESET_NAMES.lastIndex)
    val profile = customConfig.profileFor(safePreset)
    val presetFxCount = profile.activeCustomCount()
    val customPresetsCount = customConfig.customizedPresetCount()
    val themeScapes = VisCustomConfig.themeScapesFor(safePreset)
    val safeScape = profile.themeScape.coerceIn(0, themeScapes.lastIndex)
    val safeGlobalColor = visColorMode.coerceIn(0, RetroAmpPrefs.visColorModes.lastIndex)

    fun updateThisPreset(transform: (VisPresetProfile) -> VisPresetProfile) {
        onUpdateCustomConfig(customConfig.updateProfile(safePreset, transform))
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.96f)
                .fillMaxHeight(0.92f)
                .background(RetroAmpColors.ChassisDark)
                .retroAmpBevel(recessed = false)
                .padding(6.dp)
        ) {
            // Header bar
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
                    text = "VISUALIZER CUSTOMIZER" + if (presetFxCount > 0) " [$presetFxCount FX]" else "",
                    color = RetroAmpColors.TitleBarGold,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                RetroAmpButton(label = "DONE", onClick = onDismiss, fontSize = 9.sp)
            }

            Spacer(Modifier.height(6.dp))

            // Pinned LIVE OpenGL Preview Screen
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(170.dp)
                    .background(RetroAmpColors.LcdBlack)
                    .retroAmpBevel(recessed = true)
                    .padding(2.dp)
            ) {
                RetroAmpGlVisualizer(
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
                    customConfig = customConfig,
                    enableClick = false,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(4.dp)
                        .background(Color(0xAA000000))
                        .padding(horizontal = 5.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "${VIS_PRESET_NAMES[safePreset]} • ${themeScapes[safeScape]}",
                        color = RetroAmpColors.NeonGreen,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 8.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(4.dp)
                        .background(Color(0xAA000000))
                        .padding(horizontal = 5.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "CUSTOMIZED: $customPresetsCount/${VIS_PRESET_NAMES.size}",
                        color = RetroAmpColors.TitleBarGold,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 7.sp
                    )
                }
            }

            Spacer(Modifier.height(5.dp))

            // Row 1: Quick Preview Controls (Per-Preset)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RetroAmpButton(
                    label = "◀ THEME",
                    onClick = {
                        onSelectVisPreset((safePreset - 1 + VIS_PRESET_NAMES.size) % VIS_PRESET_NAMES.size)
                    },
                    modifier = Modifier.weight(1f),
                    fontSize = 8.sp
                )
                RetroAmpButton(
                    label = "THEME ▶",
                    onClick = {
                        onSelectVisPreset((safePreset + 1) % VIS_PRESET_NAMES.size)
                    },
                    modifier = Modifier.weight(1f),
                    fontSize = 8.sp
                )
                RetroAmpButton(
                    label = "RANDOM",
                    onClick = {
                        updateThisPreset { VisPresetProfile.randomMix() }
                    },
                    modifier = Modifier.weight(1f),
                    fontSize = 8.sp
                )
                RetroAmpButton(
                    label = "RESET",
                    onClick = {
                        onUpdateCustomConfig(customConfig.resetProfile(safePreset))
                    },
                    modifier = Modifier.weight(1f),
                    fontSize = 8.sp
                )
            }

            Spacer(Modifier.height(4.dp))

            // Row 2: Cross-Preset Copy / Reset All Controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RetroAmpButton(
                    label = "COPY TO ALL (${VIS_PRESET_NAMES.size})",
                    onClick = {
                        onUpdateCustomConfig(customConfig.copyProfileToAll(safePreset, VIS_PRESET_NAMES.size))
                    },
                    modifier = Modifier.weight(1.3f),
                    fontSize = 7.5.sp
                )
                RetroAmpButton(
                    label = "RESET ALL",
                    onClick = {
                        onUpdateCustomConfig(VisCustomConfig())
                    },
                    modifier = Modifier.weight(1f),
                    fontSize = 7.5.sp
                )
            }

            Spacer(Modifier.height(6.dp))

            // Categorized Per-Visualization Dropdown Menus
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                // 1. SCENE, THEME-SCAPE, BRIGHTNESS, SIZING & DIRECTION (PER-VISUALIZATION)
                CustomizerCategoryHeader("1. SCENE & THEME-SCAPE (${VIS_PRESET_NAMES[safePreset]})")
                RetroDropdownRow(
                    label = "BASE THEME",
                    options = VIS_PRESET_NAMES,
                    selectedIndex = safePreset,
                    onSelect = onSelectVisPreset
                )
                RetroDropdownRow(
                    label = "THEME-SCAPE (5)",
                    options = themeScapes,
                    selectedIndex = safeScape,
                    onSelect = { idx -> updateThisPreset { it.copy(themeScape = idx) } }
                )
                val brtIdx = VisCustomConfig.brightnessOptions.indexOfFirst {
                    kotlin.math.abs(it.first - profile.brightnessScale) < 0.08f
                }.coerceAtLeast(0)
                RetroDropdownRow(
                    label = "BRIGHTNESS",
                    options = VisCustomConfig.brightnessOptions.map { it.second },
                    selectedIndex = brtIdx,
                    onSelect = { idx ->
                        updateThisPreset { it.copy(brightnessScale = VisCustomConfig.brightnessOptions[idx].first) }
                    }
                )
                val szIdx = VisCustomConfig.effectSizeOptions.indexOfFirst {
                    kotlin.math.abs(it.first - profile.effectSize) < 0.08f
                }.coerceAtLeast(0)
                RetroDropdownRow(
                    label = "EFFECT SIZING",
                    options = VisCustomConfig.effectSizeOptions.map { it.second },
                    selectedIndex = szIdx,
                    onSelect = { idx ->
                        updateThisPreset { it.copy(effectSize = VisCustomConfig.effectSizeOptions[idx].first) }
                    }
                )
                RetroDropdownRow(
                    label = "DIRECTION / FLOW",
                    options = VisCustomConfig.effectDirectionOptions,
                    selectedIndex = profile.effectDirection,
                    onSelect = { idx -> updateThisPreset { it.copy(effectDirection = idx) } }
                )
                val paletteOptions = remember(safeGlobalColor) {
                    listOf("GLOBAL (${RetroAmpPrefs.visColorModes[safeGlobalColor]})") + RetroAmpPrefs.visColorModes
                }
                RetroDropdownRow(
                    label = "COLOR PALETTE",
                    options = paletteOptions,
                    selectedIndex = (profile.colorModeOverride + 1).coerceIn(0, paletteOptions.lastIndex),
                    onSelect = { idx ->
                        val override = idx - 1
                        updateThisPreset { it.copy(colorModeOverride = override) }
                        if (override >= 0) {
                            // Keep global callback available without overriding other presets
                        } else {
                            onSelectVisColorMode(safeGlobalColor)
                        }
                    }
                )
                RetroDropdownRow(
                    label = "COLOR FX",
                    options = VisCustomConfig.colorTransformOptions,
                    selectedIndex = profile.colorTransform,
                    onSelect = { idx -> updateThisPreset { it.copy(colorTransform = idx) } }
                )

                // 2. BEAT REACTION AMPLITUDE & PER-VISUALIZATION TARGETS
                CustomizerCategoryHeader("2. BEAT REACTION (${VIS_PRESET_NAMES[safePreset]})")
                val ampIndex = VisCustomConfig.beatAmplitudeOptions.indexOfFirst {
                    kotlin.math.abs(it.first - profile.beatAmplitude) < 0.08f
                }.coerceAtLeast(0)
                RetroDropdownRow(
                    label = "BEAT AMPLITUDE",
                    options = VisCustomConfig.beatAmplitudeOptions.map { it.second },
                    selectedIndex = ampIndex,
                    onSelect = { idx ->
                        updateThisPreset { it.copy(beatAmplitude = VisCustomConfig.beatAmplitudeOptions[idx].first) }
                    }
                )
                val previewBeatMask = profile.beatMask and VisCustomConfig.BEAT_ALL
                VisCustomConfig.beatTargetOptions.chunked(3).forEach { rowTargets ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        rowTargets.forEach { (bit, lbl) ->
                            RetroAmpButton(
                                label = lbl,
                                active = (previewBeatMask and bit) != 0,
                                onClick = {
                                    onUpdateCustomConfig(customConfig.toggleBeatTarget(safePreset, bit))
                                },
                                modifier = Modifier.weight(1f),
                                fontSize = 7.sp
                            )
                        }
                    }
                }

                // 3. GEOMETRY & SPACE WARPS
                CustomizerCategoryHeader("3. GEOMETRY & SPACE WARPS")
                RetroDropdownRow(
                    label = "SYMMETRY / KALEID",
                    options = VisCustomConfig.symmetryOptions,
                    selectedIndex = profile.symmetryMode,
                    onSelect = { idx -> updateThisPreset { it.copy(symmetryMode = idx) } }
                )
                RetroDropdownRow(
                    label = "SPACE WARP / LENS",
                    options = VisCustomConfig.spaceWarpOptions,
                    selectedIndex = profile.spaceWarpMode,
                    onSelect = { idx -> updateThisPreset { it.copy(spaceWarpMode = idx) } }
                )
                RetroDropdownRow(
                    label = "FEEDBACK TRAILS",
                    options = VisCustomConfig.trailModeOptions,
                    selectedIndex = profile.trailMode,
                    onSelect = { idx -> updateThisPreset { it.copy(trailMode = idx) } }
                )
                RetroDropdownRow(
                    label = "BEAT ZOOM & SPIN",
                    options = VisCustomConfig.motionFxOptions,
                    selectedIndex = profile.motionFxMode,
                    onSelect = { idx -> updateThisPreset { it.copy(motionFxMode = idx) } }
                )

                // 4. AUDIO-REACTIVE OVERLAYS
                CustomizerCategoryHeader("4. AUDIO-REACTIVE OVERLAYS")
                RetroDropdownRow(
                    label = "SPECTRUM OVERLAY",
                    options = VisCustomConfig.spectrumOverlayOptions,
                    selectedIndex = profile.spectrumOverlay,
                    onSelect = { idx -> updateThisPreset { it.copy(spectrumOverlay = idx) } }
                )
                RetroDropdownRow(
                    label = "WAVEFORM / SCOPE",
                    options = VisCustomConfig.waveformOverlayOptions,
                    selectedIndex = profile.waveformOverlay,
                    onSelect = { idx -> updateThisPreset { it.copy(waveformOverlay = idx) } }
                )
                RetroDropdownRow(
                    label = "ENERGY & BEAMS",
                    options = VisCustomConfig.energyOverlayOptions,
                    selectedIndex = profile.energyOverlay,
                    onSelect = { idx -> updateThisPreset { it.copy(energyOverlay = idx) } }
                )

                // 5. PHYSICS & GENERATIVE LAYERS
                CustomizerCategoryHeader("5. PHYSICS & GENERATIVE LAYERS")
                RetroDropdownRow(
                    label = "PARTICLE DENSITY",
                    options = RetroAmpPrefs.visParticlesModes,
                    selectedIndex = visParticlesMode.coerceIn(0, RetroAmpPrefs.visParticlesModes.lastIndex),
                    onSelect = onSelectVisParticlesMode
                )
                RetroDropdownRow(
                    label = "PARTICLE PHYSICS",
                    options = VisCustomConfig.particlePhysicsOptions,
                    selectedIndex = profile.particlePhysics,
                    onSelect = { idx -> updateThisPreset { it.copy(particlePhysics = idx) } }
                )
                RetroDropdownRow(
                    label = "SIMULATION LAYER",
                    options = VisCustomConfig.simulationLayerOptions,
                    selectedIndex = profile.simulationLayer,
                    onSelect = { idx -> updateThisPreset { it.copy(simulationLayer = idx) } }
                )
                RetroDropdownRow(
                    label = "PATTERN OVERLAY",
                    options = VisCustomConfig.patternOverlayOptions,
                    selectedIndex = profile.patternOverlay,
                    onSelect = { idx -> updateThisPreset { it.copy(patternOverlay = idx) } }
                )

                // 6. OPTICAL & GLASS EFFECTS
                CustomizerCategoryHeader("6. OPTICAL & GLASS EFFECTS")
                RetroDropdownRow(
                    label = "GLOW & LIGHT",
                    options = VisCustomConfig.glowModeOptions,
                    selectedIndex = profile.glowMode,
                    onSelect = { idx -> updateThisPreset { it.copy(glowMode = idx) } }
                )
                RetroDropdownRow(
                    label = "PRISM & LENS FX",
                    options = VisCustomConfig.prismLensOptions,
                    selectedIndex = profile.prismLensMode,
                    onSelect = { idx -> updateThisPreset { it.copy(prismLensMode = idx) } }
                )
                RetroDropdownRow(
                    label = "3D CONCAVE TILT",
                    options = listOf("OFF", "ON (3D GYRO)"),
                    selectedIndex = if (vis3dMode) 1 else 0,
                    onSelect = { idx ->
                        if ((idx == 1) != vis3dMode) onToggleVis3dMode()
                    }
                )

                // 7. RETRO & POST-PROCESSING
                CustomizerCategoryHeader("7. RETRO & POST-PROCESSING")
                RetroDropdownRow(
                    label = "RETRO DISPLAY",
                    options = VisCustomConfig.retroDisplayOptions,
                    selectedIndex = profile.retroDisplayMode,
                    onSelect = { idx -> updateThisPreset { it.copy(retroDisplayMode = idx) } }
                )
                RetroDropdownRow(
                    label = "FILM & FRAMING",
                    options = VisCustomConfig.filmFramingOptions,
                    selectedIndex = profile.filmFramingMode,
                    onSelect = { idx -> updateThisPreset { it.copy(filmFramingMode = idx) } }
                )

                Spacer(Modifier.height(6.dp))
            }
        }
    }
}

@Composable
private fun CustomizerCategoryHeader(title: String) {
    Text(
        text = "▸ $title",
        color = RetroAmpColors.TitleBarGold,
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Bold,
        fontSize = 10.sp,
        modifier = Modifier.padding(top = 4.dp)
    )
}

@Composable
private fun RetroDropdownRow(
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
            .background(RetroAmpColors.ChassisMid)
            .retroAmpBevel(recessed = false)
            .padding(horizontal = 6.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            color = Color(0xFFD0D6EA),
            fontFamily = FontFamily.Monospace,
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
                    .background(if (isActive) RetroAmpColors.TitleBarActive else RetroAmpColors.LcdBlack)
                    .retroAmpBevel(recessed = true)
                    .clickable {
                        RetroAmpHaptics.tap(view)
                        expanded = true
                    }
                    .padding(horizontal = 6.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = selectedText,
                    color = if (isActive) RetroAmpColors.NeonGreen else Color(0xFF9AA2BE),
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 8.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "▾",
                    color = RetroAmpColors.TitleBarGold,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp
                )
            }

            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                modifier = Modifier.background(RetroAmpColors.ChassisDark)
            ) {
                options.forEachIndexed { idx, opt ->
                    val isSel = idx == safeIdx
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = if (isSel) "● $opt" else "  $opt",
                                color = if (isSel) RetroAmpColors.NeonGreen else Color(0xFFE0E5F5),
                                fontFamily = FontFamily.Monospace,
                                fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal,
                                fontSize = 10.sp
                            )
                        },
                        onClick = {
                            RetroAmpHaptics.tick(view)
                            expanded = false
                            onSelect(idx)
                        }
                    )
                }
            }
        }
    }
}
