package com.retroamp.player.ui

import android.opengl.GLSurfaceView
import androidx.compose.foundation.background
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

val VIS_PRESET_NAMES = listOf(
    "HYPER TUNNEL",
    "LIQUID PLASMA",
    "WARP STARFIELD",
    "INFERNO EQ",
    "KALEIDOSCOPE",
    "SYNTHWAVE GRID",
    "BIO HELIX",
    "VORTEX SPIRAL",
    "SOLAR CORONA",
    "LASER MATRIX",
    "STEREO SCOPE",
    "CYBER RAIN",
    "COSMIC NEBULA"
)

@Composable
fun RetroAmpVisWindow(
    isPlaying: Boolean,
    presetIndex: Int,
    autoCycle: Boolean,
    sensitivity: Float,
    ecoFps: Boolean,
    brightness: Float,
    speedScale: Float,
    trailLevel: Float,
    colorMode: Int,
    onCyclePreset: () -> Unit,
    onToggleAutoCycle: () -> Unit,
    onOpenFullscreen: () -> Unit
) {
    val presetName = VIS_PRESET_NAMES.getOrElse(presetIndex) { "HYPER TUNNEL" }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(RetroAmpColors.ChassisDark)
            .retroAmpBevel(recessed = false)
            .padding(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Box(modifier = Modifier.weight(1f)) {
                RetroAmpTitleBar("VIS ${presetIndex + 1}/${VIS_PRESET_NAMES.size}: $presetName")
            }
            RetroAmpButton(label = "NEXT", onClick = onCyclePreset, fontSize = 9.sp)
            RetroAmpButton(label = "AUTO", onClick = onToggleAutoCycle, active = autoCycle, fontSize = 9.sp)
            RetroAmpButton(label = "FULL", onClick = onOpenFullscreen, fontSize = 9.sp)
        }

        Spacer(Modifier.height(4.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(186.dp)
                .background(Color.Black)
                .retroAmpBevel(recessed = true)
                .clickable { onCyclePreset() }
        ) {
            RetroAmpGlVisualizer(
                isPlaying = isPlaying,
                presetIndex = presetIndex,
                sensitivity = sensitivity,
                ecoFps = ecoFps,
                brightness = brightness,
                speedScale = speedScale,
                trailLevel = trailLevel,
                colorMode = colorMode,
                onTap = onCyclePreset,
                modifier = Modifier.fillMaxSize()
            )
            Text(
                text = "GPU SHADER // TAP TO SWITCH",
                color = Color(0x8800FF41),
                fontFamily = FontFamily.Monospace,
                fontSize = 8.sp,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(4.dp)
            )
        }
    }
}

@Composable
fun FullscreenVisDialog(
    isPlaying: Boolean,
    trackLabel: String,
    presetIndex: Int,
    autoCycle: Boolean,
    sensitivity: Float,
    ecoFps: Boolean,
    brightness: Float,
    speedScale: Float,
    trailLevel: Float,
    colorMode: Int,
    onCyclePreset: () -> Unit,
    onToggleAutoCycle: () -> Unit,
    onDismiss: () -> Unit
) {
    val presetName = VIS_PRESET_NAMES.getOrElse(presetIndex) { "HYPER TUNNEL" }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .clickable { onCyclePreset() }
        ) {
            RetroAmpGlVisualizer(
                isPlaying = isPlaying,
                presetIndex = presetIndex,
                sensitivity = sensitivity,
                ecoFps = ecoFps,
                brightness = brightness,
                speedScale = speedScale,
                trailLevel = trailLevel,
                colorMode = colorMode,
                onTap = onCyclePreset,
                modifier = Modifier.fillMaxSize()
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .background(Color(0x99000000))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "RETRO-AMP VIS (${presetIndex + 1}/${VIS_PRESET_NAMES.size}) // $presetName",
                        color = RetroAmpColors.TitleBarGold,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp
                    )
                    Text(
                        text = trackLabel,
                        color = RetroAmpColors.NeonGreen,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        maxLines = 1
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    RetroAmpButton(label = "AUTO", onClick = onToggleAutoCycle, active = autoCycle, fontSize = 9.sp)
                    RetroAmpButton(label = "EXIT", onClick = onDismiss, fontSize = 9.sp)
                }
            }
        }
    }
}

@Composable
fun RetroAmpGlVisualizer(
    isPlaying: Boolean,
    presetIndex: Int,
    sensitivity: Float = 1.0f,
    ecoFps: Boolean = false,
    brightness: Float = 1.0f,
    speedScale: Float = 1.0f,
    trailLevel: Float = 1.0f,
    colorMode: Int = 0,
    onTap: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val currentOnTap = rememberUpdatedState(onTap)
    val renderer = remember { RetroAmpGlRenderer() }
    val glView = remember {
        GLSurfaceView(context).apply {
            setEGLContextClientVersion(2)
            preserveEGLContextOnPause = true
            setRenderer(renderer)
            renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
            setOnClickListener { currentOnTap.value() }
        }
    }

    renderer.isPlaying = isPlaying
    renderer.presetIndex = presetIndex
    renderer.sensitivity = sensitivity
    renderer.ecoFps = ecoFps
    renderer.brightness = brightness
    renderer.speedScale = speedScale
    renderer.trailLevel = trailLevel
    renderer.colorMode = colorMode

    DisposableEffect(glView) {
        glView.onResume()
        onDispose {
            glView.onPause()
        }
    }

    AndroidView(
        factory = { glView },
        modifier = modifier
    )
}
