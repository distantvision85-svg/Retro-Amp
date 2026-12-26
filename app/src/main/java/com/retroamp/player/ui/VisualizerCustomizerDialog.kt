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
    val activeFxCount = customConfig.activeCustomCount()
    val safePreset = visPresetIndex.coerceIn(0, VIS_PRESET_NAMES.lastIndex)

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
                    text = "VISUALIZER CUSTOMIZER" + if (activeFxCount > 0) " [$activeFxCount FX]" else "",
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
                    .height(172.dp)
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
                        text = "LIVE PREVIEW: ${VIS_PRESET_NAMES[safePreset]}",
                        color = RetroAmpColors.NeonGreen,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 8.sp
                    )
                }
            }

            Spacer(Modifier.height(5.dp))

            // Quick Preview Controls: Prev / Next / Randomize / Reset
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
                        onUpdateCustomConfig(VisCustomConfig.randomMix())
                    },
                    modifier = Modifier.weight(1f),
                    fontSize = 8.sp
                )
                RetroAmpButton(
                    label = "RESET",
                    onClick = {
                        onUpdateCustomConfig(VisCustomConfig())
                    },
                    modifier = Modifier.weight(1f),
                    fontSize = 8.sp
                )
            }

            Spacer(Modifier.height(6.dp))

            // Categorized Dropdown Menus
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                // 0. BEAT REACTION AMPLITUDE & PER-VISUALIZATION TARGETS
                CustomizerCategoryHeader("BEAT REACTION (${VIS_PRESET_NAMES[safePreset]})")
                val ampIndex = VisCustomConfig.beatAmplitudeOptions.indexOfFirst {
                    kotlin.math.abs(it.first - customConfig.beatAmplitude) < 0.08f
                }.coerceAtLeast(0)
                RetroDropdownRow(
                    label = "BEAT AMPLITUDE",
                    options = VisCustomConfig.beatAmplitudeOptions.map { it.second },
                    selectedIndex = ampIndex,
                    onSelect = { idx ->
                        onUpdateCustomConfig(
                            customConfig.copy(beatAmplitude = VisCustomConfig.beatAmplitudeOptions[idx].first)
                        )
                    }
                )
                val previewBeatMask = customConfig.beatMaskFor(safePreset)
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

                // CATEGORY 1: BASE THEME & COLOR
                CustomizerCategoryHeader("1. BASE THEME & COLOR")
                RetroDropdownRow(
                    label = "BASE THEME",
                    options = VIS_PRESET_NAMES,
                    selectedIndex = safePreset,
                    onSelect = onSelectVisPreset
                )
                RetroDropdownRow(
                    label = "COLOR PALETTE",
                    options = RetroAmpPrefs.visColorModes,
                    selectedIndex = visColorMode.coerceIn(0, RetroAmpPrefs.visColorModes.lastIndex),
                    onSelect = onSelectVisColorMode
                )
                RetroDropdownRow(
                    label = "COLOR FX",
                    options = VisCustomConfig.colorTransformOptions,
                    selectedIndex = customConfig.colorTransform,
                    onSelect = { onUpdateCustomConfig(customConfig.copy(colorTransform = it)) }
                )

                // CATEGORY 2: GEOMETRY & SPACE WARPS
                CustomizerCategoryHeader("2. GEOMETRY & SPACE WARPS")
                RetroDropdownRow(
                    label = "SYMMETRY / KALEID",
                    options = VisCustomConfig.symmetryOptions,
                    selectedIndex = customConfig.symmetryMode,
                    onSelect = { onUpdateCustomConfig(customConfig.copy(symmetryMode = it)) }
                )
                RetroDropdownRow(
                    label = "SPACE WARP / LENS",
                    options = VisCustomConfig.spaceWarpOptions,
                    selectedIndex = customConfig.spaceWarpMode,
                    onSelect = { onUpdateCustomConfig(customConfig.copy(spaceWarpMode = it)) }
                )
                RetroDropdownRow(
                    label = "FEEDBACK TRAILS",
                    options = VisCustomConfig.trailModeOptions,
                    selectedIndex = customConfig.trailMode,
                    onSelect = { onUpdateCustomConfig(customConfig.copy(trailMode = it)) }
                )
                RetroDropdownRow(
                    label = "BEAT ZOOM & SPIN",
                    options = VisCustomConfig.motionFxOptions,
                    selectedIndex = customConfig.motionFxMode,
                    onSelect = { onUpdateCustomConfig(customConfig.copy(motionFxMode = it)) }
                )

                // CATEGORY 3: AUDIO-REACTIVE OVERLAYS
                CustomizerCategoryHeader("3. AUDIO-REACTIVE OVERLAYS")
                RetroDropdownRow(
                    label = "SPECTRUM OVERLAY",
                    options = VisCustomConfig.spectrumOverlayOptions,
                    selectedIndex = customConfig.spectrumOverlay,
                    onSelect = { onUpdateCustomConfig(customConfig.copy(spectrumOverlay = it)) }
                )
                RetroDropdownRow(
                    label = "WAVEFORM / SCOPE",
                    options = VisCustomConfig.waveformOverlayOptions,
                    selectedIndex = customConfig.waveformOverlay,
                    onSelect = { onUpdateCustomConfig(customConfig.copy(waveformOverlay = it)) }
                )
                RetroDropdownRow(
                    label = "ENERGY & BEAMS",
                    options = VisCustomConfig.energyOverlayOptions,
                    selectedIndex = customConfig.energyOverlay,
                    onSelect = { onUpdateCustomConfig(customConfig.copy(energyOverlay = it)) }
                )

                // CATEGORY 4: PHYSICS & GENERATIVE LAYERS
                CustomizerCategoryHeader("4. PHYSICS & GENERATIVE LAYERS")
                RetroDropdownRow(
                    label = "PARTICLE DENSITY",
                    options = RetroAmpPrefs.visParticlesModes,
                    selectedIndex = visParticlesMode.coerceIn(0, RetroAmpPrefs.visParticlesModes.lastIndex),
                    onSelect = onSelectVisParticlesMode
                )
                RetroDropdownRow(
                    label = "PARTICLE PHYSICS",
                    options = VisCustomConfig.particlePhysicsOptions,
                    selectedIndex = customConfig.particlePhysics,
                    onSelect = { onUpdateCustomConfig(customConfig.copy(particlePhysics = it)) }
                )
                RetroDropdownRow(
                    label = "SIMULATION LAYER",
                    options = VisCustomConfig.simulationLayerOptions,
                    selectedIndex = customConfig.simulationLayer,
                    onSelect = { onUpdateCustomConfig(customConfig.copy(simulationLayer = it)) }
                )
                RetroDropdownRow(
                    label = "PATTERN OVERLAY",
                    options = VisCustomConfig.patternOverlayOptions,
                    selectedIndex = customConfig.patternOverlay,
                    onSelect = { onUpdateCustomConfig(customConfig.copy(patternOverlay = it)) }
                )

                // CATEGORY 5: OPTICAL & GLASS EFFECTS
                CustomizerCategoryHeader("5. OPTICAL & GLASS EFFECTS")
                RetroDropdownRow(
                    label = "GLOW & LIGHT",
                    options = VisCustomConfig.glowModeOptions,
                    selectedIndex = customConfig.glowMode,
                    onSelect = { onUpdateCustomConfig(customConfig.copy(glowMode = it)) }
                )
                RetroDropdownRow(
                    label = "PRISM & LENS FX",
                    options = VisCustomConfig.prismLensOptions,
                    selectedIndex = customConfig.prismLensMode,
                    onSelect = { onUpdateCustomConfig(customConfig.copy(prismLensMode = it)) }
                )
                RetroDropdownRow(
                    label = "3D CONCAVE TILT",
                    options = listOf("OFF", "ON (3D GYRO)"),
                    selectedIndex = if (vis3dMode) 1 else 0,
                    onSelect = { idx ->
                        if ((idx == 1) != vis3dMode) onToggleVis3dMode()
                    }
                )

                // CATEGORY 6: RETRO & POST-PROCESSING
                CustomizerCategoryHeader("6. RETRO & POST-PROCESSING")
                RetroDropdownRow(
                    label = "RETRO DISPLAY",
                    options = VisCustomConfig.retroDisplayOptions,
                    selectedIndex = customConfig.retroDisplayMode,
                    onSelect = { onUpdateCustomConfig(customConfig.copy(retroDisplayMode = it)) }
                )
                RetroDropdownRow(
                    label = "FILM & FRAMING",
                    options = VisCustomConfig.filmFramingOptions,
                    selectedIndex = customConfig.filmFramingMode,
                    onSelect = { onUpdateCustomConfig(customConfig.copy(filmFramingMode = it)) }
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
                    .width(138.dp)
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
                    fontSize = 9.sp,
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
