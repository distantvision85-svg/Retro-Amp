package com.retroamp.player.ui

import com.retroamp.player.data.PixelVisMode
import com.retroamp.player.data.VisCustomConfig
import com.retroamp.player.service.AudioVisAnalyzer

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.SystemClock
import android.view.Surface
import android.view.WindowManager
import android.opengl.GLSurfaceView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.delay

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
    "COSMIC NEBULA",
    "ACID TRIP",
    "OCEAN WAVES",
    "CLOUD ISLAND",
    "AURORA FJORD",
    "FRACTAL LOTUS",
    "16-BIT BARS",
    "16-BIT WAVE",
    "16-BIT PIPES",
    "WARP PLASMA",
    "WARP SPECTRUM",
    "WARP HARMONICS",
    "POND RIPPLES",
    "LILY BARS",
    "FIREFLY DRIFT"
)

const val VIS_PRESET_16BIT_BARS = 18
const val VIS_PRESET_16BIT_WAVE = 19
const val VIS_PRESET_16BIT_PIPES = 20

const val VIS_PRESET_WARP_PLASMA = 21
const val VIS_PRESET_WARP_SPECTRUM = 22
const val VIS_PRESET_WARP_HARMONICS = 23

enum class WarpVisMode { PLASMA, SPECTRUM, HARMONICS }

fun pixelVisModeForPreset(presetIndex: Int): PixelVisMode? = when (presetIndex) {
    VIS_PRESET_16BIT_BARS -> PixelVisMode.BARS
    VIS_PRESET_16BIT_WAVE -> PixelVisMode.WAVE
    VIS_PRESET_16BIT_PIPES -> PixelVisMode.TUBES
    else -> null
}

fun warpVisModeForPreset(presetIndex: Int): WarpVisMode? = when (presetIndex) {
    VIS_PRESET_WARP_PLASMA -> WarpVisMode.PLASMA
    VIS_PRESET_WARP_SPECTRUM -> WarpVisMode.SPECTRUM
    VIS_PRESET_WARP_HARMONICS -> WarpVisMode.HARMONICS
    else -> null
}

const val VIS_PRESET_POND_RIPPLES = 24
const val VIS_PRESET_LILY_BARS = 25
const val VIS_PRESET_FIREFLY_DRIFT = 26

enum class PondVisMode { RIPPLES, LILY_BARS, FIREFLIES }

fun pondVisModeForPreset(presetIndex: Int): PondVisMode? = when (presetIndex) {
    VIS_PRESET_POND_RIPPLES -> PondVisMode.RIPPLES
    VIS_PRESET_LILY_BARS -> PondVisMode.LILY_BARS
    VIS_PRESET_FIREFLY_DRIFT -> PondVisMode.FIREFLIES
    else -> null
}

/**
 * Single source of truth for global visualizer engine state shared across all
 * player decks, Fullscreen Visualizer, and Visualizer Customizer.
 */
data class UnifiedVisualizerState(
    val presetIndex: Int = 0,
    val sensitivity: Float = 1.0f,
    val ecoFps: Boolean = false,
    val brightness: Float = 1.0f,
    val speedScale: Float = 1.0f,
    val trailLevel: Float = 1.0f,
    val colorMode: Int = 0,
    val particleMode: Int = 1,
    val vis3dMode: Boolean = false,
    val tilt3dSensitivity: Float = 0.85f,
    val curveDepth: Float = 1.0f,
    val customConfig: VisCustomConfig = VisCustomConfig()
)

@Composable
fun UltraAmpGlVisualizer(
    isPlaying: Boolean,
    visState: UnifiedVisualizerState,
    enableClick: Boolean = true,
    onTap: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    UltraAmpGlVisualizer(
        isPlaying = isPlaying,
        presetIndex = visState.presetIndex,
        sensitivity = visState.sensitivity,
        ecoFps = visState.ecoFps,
        brightness = visState.brightness,
        speedScale = visState.speedScale,
        trailLevel = visState.trailLevel,
        colorMode = visState.colorMode,
        particleMode = visState.particleMode,
        vis3dMode = visState.vis3dMode,
        tilt3dSensitivity = visState.tilt3dSensitivity,
        curveDepth = visState.curveDepth,
        customConfig = visState.customConfig,
        enableClick = enableClick,
        onTap = onTap,
        modifier = modifier
    )
}

@Composable
fun UltraAmpVisWindow(
    isPlaying: Boolean,
    presetIndex: Int,
    autoCycle: Boolean,
    sensitivity: Float,
    ecoFps: Boolean,
    brightness: Float,
    speedScale: Float,
    trailLevel: Float,
    colorMode: Int,
    particleMode: Int = 1,
    vis3dMode: Boolean,
    tilt3dSensitivity: Float = 0.85f,
    curveDepth: Float = 1.0f,
    customConfig: VisCustomConfig = VisCustomConfig(),
    onToggleVis3dMode: () -> Unit,
    onPrevPreset: () -> Unit,
    onCyclePreset: () -> Unit,
    onToggleAutoCycle: () -> Unit,
    onOpenFullscreen: () -> Unit
) {
    val presetName = VIS_PRESET_NAMES.getOrElse(presetIndex) { "HYPER TUNNEL" }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(UltraAmpColors.ChassisDark)
            .ultraAmpBevel(recessed = false)
            .padding(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Box(modifier = Modifier.weight(1f)) {
                UltraAmpTitleBar("${presetIndex + 1}/${VIS_PRESET_NAMES.size} $presetName")
            }
            UltraAmpButton(label = "<", onClick = onPrevPreset, fontSize = 9.sp)
            UltraAmpButton(label = ">", onClick = onCyclePreset, fontSize = 9.sp)
            UltraAmpButton(label = "3D", onClick = onToggleVis3dMode, active = vis3dMode, fontSize = 9.sp)
            UltraAmpButton(label = "AUTO", onClick = onToggleAutoCycle, active = autoCycle, fontSize = 9.sp)
            UltraAmpButton(label = "FULL", onClick = onOpenFullscreen, fontSize = 9.sp)
        }

        Spacer(Modifier.height(4.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(186.dp)
                .background(Color.Black)
                .ultraAmpBevel(recessed = true)
                .clickable { onCyclePreset() }
        ) {
            UltraAmpGlVisualizer(
                isPlaying = isPlaying,
                presetIndex = presetIndex,
                sensitivity = sensitivity,
                ecoFps = ecoFps,
                brightness = brightness,
                speedScale = speedScale,
                trailLevel = trailLevel,
                colorMode = colorMode,
                particleMode = particleMode,
                vis3dMode = vis3dMode,
                tilt3dSensitivity = tilt3dSensitivity,
                curveDepth = curveDepth,
                customConfig = customConfig,
                onTap = onCyclePreset,
                modifier = Modifier.fillMaxSize()
            )
            Text(
                text = "GPU SHADER // TAP TO SWITCH",
                color = Color(0x8800FF41),
                fontFamily = UltraAmpColors.activeDeckFont,
                fontSize = 8.sp,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(4.dp)
            )
        }
    }
}

/**
 * True edge-to-edge immersive fullscreen visualizer overlay.
 * Top info bar and Android system bars auto-fade after 3s; double-tap toggles them back.
 * Single tap switches to next preset; horizontal swipe steps prev/next preset.
 */
@Composable
fun FullscreenVisOverlay(
    isPlaying: Boolean,
    trackLabel: String,
    activeLyric: String? = null,
    presetIndex: Int,
    autoCycle: Boolean,
    sensitivity: Float,
    ecoFps: Boolean,
    brightness: Float,
    speedScale: Float,
    trailLevel: Float,
    colorMode: Int,
    particleMode: Int = 1,
    vis3dMode: Boolean,
    tilt3dSensitivity: Float = 0.85f,
    curveDepth: Float = 1.0f,
    customConfig: VisCustomConfig = VisCustomConfig(),
    onToggleVis3dMode: () -> Unit,
    onPrevPreset: () -> Unit,
    onCyclePreset: () -> Unit,
    onToggleAutoCycle: () -> Unit,
    onHudVisibilityChanged: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val presetName = VIS_PRESET_NAMES.getOrElse(presetIndex) { "HYPER TUNNEL" }
    var hudVisible by remember { mutableStateOf(true) }
    var hudTick by remember { mutableIntStateOf(0) }
    var isTouchPanning by remember { mutableStateOf(false) }
    var touchTiltX by remember { mutableFloatStateOf(0f) }
    var touchTiltY by remember { mutableFloatStateOf(0f) }
    val haptics = LocalHapticFeedback.current

    val currentOnPrev = rememberUpdatedState(onPrevPreset)
    val currentOnNext = rememberUpdatedState(onCyclePreset)
    val currentOnHudVis = rememberUpdatedState(onHudVisibilityChanged)

    LaunchedEffect(hudVisible) {
        currentOnHudVis.value(hudVisible)
    }

    // Auto-fade top info bar & system bars 3 seconds after opening or revealing
    LaunchedEffect(hudVisible, hudTick) {
        if (hudVisible) {
            delay(3000L)
            hudVisible = false
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            currentOnHudVis.value(true)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        UltraAmpGlVisualizer(
            isPlaying = isPlaying,
            presetIndex = presetIndex,
            sensitivity = sensitivity,
            ecoFps = ecoFps,
            brightness = brightness,
            speedScale = speedScale,
            trailLevel = trailLevel,
            colorMode = colorMode,
            particleMode = particleMode,
            vis3dMode = vis3dMode,
            tilt3dSensitivity = tilt3dSensitivity,
            curveDepth = curveDepth,
            customConfig = customConfig,
            touchOverrideActive = isTouchPanning,
            touchTiltX = touchTiltX,
            touchTiltY = touchTiltY,
            enableClick = false,
            modifier = Modifier.fillMaxSize()
        )

        // Transparent full-screen gesture catcher for tap, double-tap, and horizontal swipe
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures(
                        onTap = { currentOnNext.value() },
                        onDoubleTap = {
                            hudVisible = !hudVisible
                            hudTick++
                        }
                    )
                }
                .pointerInput(Unit) {
                    var dragAcc = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { dragAcc = 0f },
                        onHorizontalDrag = { _, dragAmount -> dragAcc += dragAmount },
                        onDragEnd = {
                            if (dragAcc > 70f) {
                                currentOnPrev.value()
                            } else if (dragAcc < -70f) {
                                currentOnNext.value()
                            }
                        }
                    )
                }
                .pointerInput(Unit) {
                    run {
                        detectDragGesturesAfterLongPress(
                            onDragStart = {
                                if (UltraAmpHaptics.enabled) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                touchTiltX = 0f
                                touchTiltY = 0f
                                isTouchPanning = true
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                val w = size.width.coerceAtLeast(1).toFloat()
                                val h = size.height.coerceAtLeast(1).toFloat()
                                touchTiltX = (touchTiltX - dragAmount.x / (w * 0.45f)).coerceIn(-1f, 1f)
                                touchTiltY = (touchTiltY + dragAmount.y / (h * 0.45f)).coerceIn(-1f, 1f)
                            },
                            onDragEnd = { isTouchPanning = false },
                            onDragCancel = { isTouchPanning = false }
                        )
                    }
                }
        )

        AnimatedVisibility(
            visible = hudVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(UltraAmpColors.ChassisDark.copy(alpha = 0.88f))
                    .statusBarsPadding()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "VIS (${presetIndex + 1}/${VIS_PRESET_NAMES.size}) // $presetName" + (UltraAmpColors.activeDeckName?.let { " • ${it.uppercase()}" } ?: ""),
                        color = UltraAmpColors.TitleBarGold,
                        fontFamily = UltraAmpColors.activeDeckFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp
                    )
                    Text(
                        text = "$trackLabel  •  SWIPE PRESET / HOLD+DRAG PAN",
                        color = UltraAmpColors.NeonGreen,
                        fontFamily = UltraAmpColors.activeDeckFont,
                        fontSize = 9.sp,
                        maxLines = 1
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    UltraAmpButton(label = "<", onClick = { hudTick++; onPrevPreset() }, fontSize = 9.sp)
                    UltraAmpButton(label = ">", onClick = { hudTick++; onCyclePreset() }, fontSize = 9.sp)
                    UltraAmpButton(label = "3D", onClick = { hudTick++; onToggleVis3dMode() }, active = vis3dMode, fontSize = 9.sp)
                    UltraAmpButton(label = "AUTO", onClick = { hudTick++; onToggleAutoCycle() }, active = autoCycle, fontSize = 9.sp)
                    UltraAmpButton(label = "EXIT", onClick = onDismiss, fontSize = 9.sp)
                }
            }
        }

        if (!activeLyric.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 16.dp, vertical = 18.dp)
                    .background(UltraAmpColors.ChassisDark.copy(alpha = 0.88f))
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text(
                    text = "♪ $activeLyric",
                    color = UltraAmpColors.NeonGreen,
                    fontFamily = UltraAmpColors.activeDeckFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    maxLines = 2
                )
            }
        }
    }
}

@Composable
fun UltraAmpGlVisualizer(
    isPlaying: Boolean,
    presetIndex: Int,
    sensitivity: Float = 1.0f,
    ecoFps: Boolean = false,
    brightness: Float = 1.0f,
    speedScale: Float = 1.0f,
    trailLevel: Float = 1.0f,
    colorMode: Int = 0,
    particleMode: Int = 1,
    vis3dMode: Boolean = false,
    tilt3dSensitivity: Float = 0.85f,
    curveDepth: Float = 1.0f,
    customConfig: VisCustomConfig = VisCustomConfig(),
    touchOverrideActive: Boolean = false,
    touchTiltX: Float = 0f,
    touchTiltY: Float = 0f,
    enableClick: Boolean = true,
    onTap: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val pixelMode = pixelVisModeForPreset(presetIndex)
    if (pixelMode != null) {
        UltraAmpPixelLiveVisualizer(
            isPlaying = isPlaying,
            presetIndex = presetIndex,
            visMode = pixelMode,
            sensitivity = sensitivity,
            ecoFps = ecoFps,
            brightness = brightness,
            speedScale = speedScale,
            trailLevel = trailLevel,
            customConfig = customConfig,
            enableClick = enableClick,
            onTap = onTap,
            modifier = modifier
        )
        return
    }
    val warpMode = warpVisModeForPreset(presetIndex)
    if (warpMode != null) {
        UltraAmpWarpCoreLiveVisualizer(
            isPlaying = isPlaying,
            presetIndex = presetIndex,
            warpMode = warpMode,
            sensitivity = sensitivity,
            ecoFps = ecoFps,
            brightness = brightness,
            speedScale = speedScale,
            trailLevel = trailLevel,
            customConfig = customConfig,
            enableClick = enableClick,
            onTap = onTap,
            modifier = modifier
        )
        return
    }
    val pondMode = pondVisModeForPreset(presetIndex)
    if (pondMode != null) {
        UltraAmpPondLiveVisualizer(
            isPlaying = isPlaying,
            presetIndex = presetIndex,
            pondMode = pondMode,
            sensitivity = sensitivity,
            ecoFps = ecoFps,
            brightness = brightness,
            speedScale = speedScale,
            trailLevel = trailLevel,
            customConfig = customConfig,
            enableClick = enableClick,
            onTap = onTap,
            modifier = modifier
        )
        return
    }

    val context = LocalContext.current
    val currentOnTap = rememberUpdatedState(onTap)
    val renderer = remember(context.applicationContext) { UltraAmpGlRenderer(context.applicationContext) }
    val glView = remember {
        GLSurfaceView(context).apply {
            setEGLContextClientVersion(2)
            preserveEGLContextOnPause = false
            setRenderer(renderer)
            renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
            if (enableClick) {
                setOnClickListener {
                    renderer.triggerTouchBurst(0.90f)
                    currentOnTap.value()
                }
            }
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
    renderer.customConfig = customConfig
    renderer.particleMode = particleMode
    renderer.vis3dMode = vis3dMode
    renderer.curveDepth = curveDepth
    renderer.touchPanActive = touchOverrideActive
    if (touchOverrideActive) {
        renderer.tiltX = touchTiltX
        renderer.tiltY = touchTiltY
    } else if (!vis3dMode) {
        renderer.tiltX = 0f
        renderer.tiltY = 0f
    }

    val currentTiltSens = rememberUpdatedState(tilt3dSensitivity)
    val currentTouchActive = rememberUpdatedState(touchOverrideActive)
    val currentTouchX = rememberUpdatedState(touchTiltX)
    val currentTouchY = rememberUpdatedState(touchTiltY)

    @Suppress("DEPRECATION")
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(vis3dMode, renderer, lifecycleOwner) {
        if (!vis3dMode) {
            renderer.tiltX = 0f
            renderer.tiltY = 0f
            onDispose { }
        } else {
            val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
            val rotSensor = sm?.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)
                ?: sm?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
            val accelSensor = if (rotSensor == null) sm?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) else null
            val activeSensor = rotSensor ?: accelSensor
            val rotMatrix = FloatArray(9)
            var sx = 0f
            var sy = 0f
            var cachedDisplayRot = Surface.ROTATION_0
            var lastRotCheckMs = 0L

            fun readDisplayRotation(): Int {
                val now = SystemClock.elapsedRealtime()
                if (now - lastRotCheckMs < 500L) return cachedDisplayRot
                lastRotCheckMs = now
                cachedDisplayRot = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    try {
                        context.display?.rotation ?: Surface.ROTATION_0
                    } catch (_: Throwable) {
                        @Suppress("DEPRECATION")
                        (context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager)?.defaultDisplay?.rotation ?: Surface.ROTATION_0
                    }
                } else {
                    @Suppress("DEPRECATION")
                    (context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager)?.defaultDisplay?.rotation ?: Surface.ROTATION_0
                }
                return cachedDisplayRot
            }

            fun applyDeadzoneAndScale(raw: Float, fullSpan: Float): Float {
                val dz = 0.05f
                val absV = kotlin.math.abs(raw)
                if (absV <= dz) return 0f
                val mag = ((absV - dz) / (fullSpan - dz).coerceAtLeast(0.15f)).coerceIn(0f, 1f)
                return if (raw >= 0f) mag else -mag
            }

            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    val sens = currentTiltSens.value.coerceIn(0.4f, 1.6f)
                    val fullSpan = (0.65f / sens).coerceIn(0.35f, 0.95f)
                    val gx: Float
                    val gy: Float
                    if (event.sensor.type == Sensor.TYPE_ACCELEROMETER) {
                        gx = (event.values[0] / 9.81f).coerceIn(-1f, 1f)
                        gy = (event.values[1] / 9.81f).coerceIn(-1f, 1f)
                    } else {
                        SensorManager.getRotationMatrixFromVector(rotMatrix, event.values)
                        gx = rotMatrix[6].coerceIn(-1f, 1f)
                        gy = rotMatrix[7].coerceIn(-1f, 1f)
                    }
                    val displayRot = readDisplayRotation()
                    val screenGx: Float
                    val screenGy: Float
                    val pitchRest: Float
                    when (displayRot) {
                        Surface.ROTATION_90 -> {
                            screenGx = -gy
                            screenGy = gx
                            pitchRest = 0.55f
                        }
                        Surface.ROTATION_270 -> {
                            screenGx = gy
                            screenGy = -gx
                            pitchRest = 0.55f
                        }
                        Surface.ROTATION_180 -> {
                            screenGx = -gx
                            screenGy = -gy
                            pitchRest = 0.65f
                        }
                        else -> {
                            screenGx = gx
                            screenGy = gy
                            pitchRest = 0.65f
                        }
                    }
                    val rawX = screenGx.coerceIn(-1f, 1f)
                    val rawY = (screenGy - pitchRest).coerceIn(-1f, 1f)
                    val rx = applyDeadzoneAndScale(rawX, fullSpan)
                    val ry = applyDeadzoneAndScale(rawY, fullSpan)
                    if (currentTouchActive.value) {
                        sx = currentTouchX.value
                        sy = currentTouchY.value
                        renderer.tiltX = sx
                        renderer.tiltY = sy
                    } else {
                        sx += (rx - sx) * 0.08f
                        sy += (ry - sy) * 0.08f
                        renderer.tiltX = sx
                        renderer.tiltY = sy
                    }
                }

                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
            }

            var isRegistered = false
            val observer = LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_RESUME -> {
                        if (!isRegistered && sm != null && activeSensor != null) {
                            isRegistered = true
                            sm.registerListener(listener, activeSensor, SensorManager.SENSOR_DELAY_GAME)
                        }
                    }
                    Lifecycle.Event.ON_PAUSE -> {
                        if (isRegistered) {
                            isRegistered = false
                            sm?.unregisterListener(listener)
                        }
                    }
                    else -> {}
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose {
                lifecycleOwner.lifecycle.removeObserver(observer)
                if (isRegistered) {
                    isRegistered = false
                    sm?.unregisterListener(listener)
                }
                renderer.tiltX = 0f
                renderer.tiltY = 0f
            }
        }
    }

    DisposableEffect(glView, lifecycleOwner) {
        var isResumed = false
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    if (!isResumed) {
                        isResumed = true
                        renderer.paused = false
                        glView.onResume()
                    }
                }
                Lifecycle.Event.ON_PAUSE -> {
                    if (isResumed) {
                        isResumed = false
                        renderer.paused = true
                        glView.onPause()
                    }
                }
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            if (isResumed) {
                isResumed = false
                glView.onPause()
            }
        }
    }

    AndroidView(
        factory = { glView },
        modifier = modifier
    )
}

@Composable
private fun UltraAmpPixelLiveVisualizer(
    isPlaying: Boolean,
    presetIndex: Int,
    visMode: PixelVisMode,
    sensitivity: Float,
    ecoFps: Boolean,
    brightness: Float,
    speedScale: Float,
    trailLevel: Float,
    customConfig: VisCustomConfig,
    enableClick: Boolean,
    onTap: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bands = remember { mutableStateListOf<Float>().apply { repeat(16) { add(0.10f) } } }
    var phase by remember { mutableFloatStateOf(0f) }
    val profile = customConfig.profileFor(presetIndex)
    val swatches = VisCustomConfig.themeScapeSwatchesFor(presetIndex)
    val scapeIdx = profile.themeScape.coerceIn(0, swatches.lastIndex)
    val (swatchPrimary, swatchSecondary) = swatches[scapeIdx]
    val pal = remember(scapeIdx, swatchPrimary, swatchSecondary) {
        if (scapeIdx == 0) {
            PixelPalette()
        } else {
            PixelPalette(
                framePrimary = Color(swatchPrimary),
                frameHighlight = Color(swatchPrimary),
                accentActive = Color(swatchPrimary),
                accentToggleOn = Color(swatchSecondary),
                scrubberTrack = Color(swatchSecondary),
                scrubberThumb = Color(swatchPrimary)
            )
        }
    }
    val smoothKeep = (0.35f + trailLevel.coerceIn(0f, 1.5f) * 0.30f).coerceIn(0.35f, 0.84f)
    val frameDelayMs = if (ecoFps) 50L else 33L

    LaunchedEffect(isPlaying, sensitivity, speedScale, brightness, smoothKeep, frameDelayMs) {
        while (true) {
            val frame = AudioVisAnalyzer.latestFrame
            if (isPlaying) {
                phase += 0.14f * speedScale.coerceIn(0.4f, 2.2f)
                val gain = sensitivity.coerceIn(0.5f, 2.0f) * brightness.coerceIn(0.6f, 1.4f)
                for (i in 0 until 16) {
                    val raw = frame.bands.getOrElse(i) { 0.12f } * gain
                    val target = raw.coerceIn(0.08f, 1f)
                    bands[i] = bands[i] * smoothKeep + target * (1f - smoothKeep)
                }
            } else {
                for (i in 0 until 16) {
                    bands[i] = (bands[i] * 0.88f).coerceAtLeast(0.08f)
                }
            }
            kotlinx.coroutines.delay(frameDelayMs)
        }
    }

    PixelSpectrumStageCanvas(
        liveBands = bands,
        animPhase = phase,
        visMode = visMode,
        columnCount = 14,
        showStarbursts = true,
        showBgWavesInBars = visMode == PixelVisMode.BARS,
        pal = pal,
        modifier = if (enableClick) modifier.clickable { onTap() } else modifier
    )
}

@Composable
private fun UltraAmpWarpCoreLiveVisualizer(
    isPlaying: Boolean,
    presetIndex: Int,
    warpMode: WarpVisMode,
    sensitivity: Float,
    ecoFps: Boolean,
    brightness: Float,
    speedScale: Float,
    trailLevel: Float,
    customConfig: VisCustomConfig,
    enableClick: Boolean,
    onTap: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bands = remember { mutableStateListOf<Float>().apply { repeat(16) { add(0.12f) } } }
    val peaks = remember { mutableStateListOf<Float>().apply { repeat(16) { add(0.14f) } } }
    var phase by remember { mutableFloatStateOf(0f) }
    var bassEnergy by remember { mutableFloatStateOf(0.15f) }

    val profile = customConfig.profileFor(presetIndex)
    val swatches = VisCustomConfig.themeScapeSwatchesFor(presetIndex)
    val scapeIdx = profile.themeScape.coerceIn(0, swatches.lastIndex)
    val (primaryHex, secondaryHex) = swatches[scapeIdx]
    val primaryCol = remember(primaryHex) { Color(primaryHex) }
    val secondaryCol = remember(secondaryHex) { Color(secondaryHex) }
    val brightScale = brightness.coerceIn(0.6f, 1.4f)
    val smoothKeep = (0.38f + trailLevel.coerceIn(0f, 1.5f) * 0.30f).coerceIn(0.38f, 0.86f)
    val frameDelayMs = if (ecoFps) 50L else 33L

    LaunchedEffect(isPlaying, sensitivity, speedScale, brightScale, smoothKeep, frameDelayMs) {
        while (true) {
            val frame = AudioVisAnalyzer.latestFrame
            if (isPlaying) {
                phase += 0.11f * speedScale.coerceIn(0.4f, 2.2f)
                val gain = sensitivity.coerceIn(0.5f, 2.0f) * brightScale
                var bassSum = 0f
                for (i in 0 until 16) {
                    val raw = (frame.bands.getOrElse(i) { 0.12f } * gain).coerceIn(0.06f, 1f)
                    bands[i] = bands[i] * smoothKeep + raw * (1f - smoothKeep)
                    peaks[i] = maxOf(bands[i], (peaks[i] - 0.015f).coerceAtLeast(0.08f))
                    if (i < 4) bassSum += bands[i]
                }
                bassEnergy = bassEnergy * 0.65f + (bassSum / 4f) * 0.35f
            } else {
                phase += 0.025f
                bassEnergy = (bassEnergy * 0.92f).coerceAtLeast(0.10f)
                for (i in 0 until 16) {
                    bands[i] = (bands[i] * 0.90f).coerceAtLeast(0.08f)
                    peaks[i] = (peaks[i] * 0.92f).coerceAtLeast(0.10f)
                }
            }
            kotlinx.coroutines.delay(frameDelayMs)
        }
    }

    Canvas(
        modifier = (if (enableClick) modifier.clickable { onTap() } else modifier)
            .background(Brush.verticalGradient(listOf(Color(0xFF040B14), Color(0xFF091829), Color(0xFF040A12))))
    ) {
        val w = size.width
        val h = size.height
        val cx = w * 0.5f
        val cy = h * 0.5f

        // Engineering telemetry reticle grid
        val gridCol = primaryCol.copy(alpha = 0.11f)
        val step = (w / 10f).coerceAtLeast(24f)
        var gx = step
        while (gx < w) {
            drawLine(gridCol, Offset(gx, 0f), Offset(gx, h), strokeWidth = 1f)
            gx += step
        }
        var gy = step
        while (gy < h) {
            drawLine(gridCol, Offset(0f, gy), Offset(w, gy), strokeWidth = 1f)
            gy += step
        }

        when (warpMode) {
            WarpVisMode.PLASMA -> {
                // Radial plasma ambient glow
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(
                            primaryCol.copy(alpha = (0.34f + bassEnergy * 0.30f).coerceIn(0f, 0.8f)),
                            primaryCol.copy(alpha = 0.08f),
                            Color.Transparent
                        ),
                        center = Offset(cx, cy),
                        radius = minOf(w, h) * (0.48f + bassEnergy * 0.16f)
                    ),
                    radius = minOf(w, h) * 0.65f,
                    center = Offset(cx, cy)
                )

                // Central vertical plasma containment tube
                val tubeW = (w * 0.16f).coerceIn(32f, 96f)
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        listOf(
                            primaryCol.copy(alpha = 0.25f),
                            Color.White.copy(alpha = (0.70f + bassEnergy * 0.25f).coerceIn(0f, 1f)),
                            primaryCol.copy(alpha = 0.25f)
                        ),
                        startX = cx - tubeW * 0.5f,
                        endX = cx + tubeW * 0.5f
                    ),
                    topLeft = Offset(cx - tubeW * 0.5f, h * 0.06f),
                    size = Size(tubeW, h * 0.88f),
                    cornerRadius = CornerRadius(tubeW * 0.35f, tubeW * 0.35f)
                )

                // 9 magnetic containment rings with traveling energy pulses
                val ringCount = 9
                for (r in 0 until ringCount) {
                    val frac = (r + 0.5f) / ringCount
                    val ry = h * (0.09f + frac * 0.82f)
                    val band = bands[r % 16]
                    val pulse = 0.5f + 0.5f * sin(phase * 1.8f - r * 0.65f)
                    val ringW = tubeW * (1.35f + band * 0.45f)
                    val ringH = (h * 0.022f).coerceIn(6f, 14f)
                    drawRoundRect(
                        color = secondaryCol.copy(alpha = 0.72f),
                        topLeft = Offset(cx - ringW * 0.5f, ry - ringH * 0.5f),
                        size = Size(ringW, ringH),
                        cornerRadius = CornerRadius(ringH * 0.5f, ringH * 0.5f),
                        style = Stroke(width = 2.4f)
                    )
                    // Plasma surge pulse between rings
                    drawLine(
                        color = primaryCol.copy(alpha = (0.35f + pulse * 0.55f).coerceIn(0f, 1f)),
                        start = Offset(cx - ringW * 0.42f, ry),
                        end = Offset(cx + ringW * 0.42f, ry),
                        strokeWidth = 2.5f + band * 3.5f,
                        cap = StrokeCap.Round
                    )
                }

                // Expanding shockwave rings from center on beat energy
                for (k in 0..2) {
                    val t = ((phase * 0.35f + k / 3f) % 1f)
                    val rad = minOf(w, h) * (0.12f + t * 0.42f)
                    drawCircle(
                        color = (if (k % 2 == 0) primaryCol else secondaryCol).copy(alpha = (1f - t) * (0.28f + bassEnergy * 0.45f)),
                        radius = rad,
                        center = Offset(cx, cy),
                        style = Stroke(width = 2.2f)
                    )
                }
            }

            WarpVisMode.SPECTRUM -> {
                // Mirrored twin-wing LCARS engineering frequency matrix
                val cols = 10
                val halfW = (w - 36f) * 0.5f
                val gap = 4f
                val barW = ((halfW - gap * (cols + 1)) / cols).coerceAtLeast(4f)
                val segs = 14
                val usableH = h * 0.78f
                val baseY = h * 0.89f
                val segGap = 3f
                val segH = ((usableH - segGap * segs) / segs).coerceAtLeast(3f)

                // Center containment spine
                drawLine(
                    color = secondaryCol.copy(alpha = 0.75f),
                    start = Offset(cx, h * 0.08f),
                    end = Offset(cx, h * 0.92f),
                    strokeWidth = 3f
                )

                for (c in 0 until cols) {
                    val lvl = bands[(c * 15) / (cols - 1)].coerceIn(0.05f, 1f)
                    val pk = peaks[(c * 15) / (cols - 1)].coerceIn(0.05f, 1f)
                    val litSegs = (lvl * segs).toInt().coerceIn(1, segs)
                    val peakSeg = (pk * segs).toInt().coerceIn(0, segs - 1)

                    // Mirror left and right from center spine
                    val leftX = cx - 10f - (c + 1) * (barW + gap)
                    val rightX = cx + 10f + c * (barW + gap)

                    for (sg in 0 until segs) {
                        val sy = baseY - (sg + 1) * (segH + segGap)
                        val isLit = sg < litSegs
                        val isPeak = sg == peakSeg
                        val segColor = when {
                            isPeak -> Color.White
                            sg >= segs - 3 -> secondaryCol
                            else -> primaryCol
                        }
                        val alpha = when {
                            isPeak -> 0.95f
                            isLit -> 0.88f
                            else -> 0.12f
                        }
                        drawRoundRect(
                            color = segColor.copy(alpha = alpha),
                            topLeft = Offset(leftX, sy),
                            size = Size(barW, segH),
                            cornerRadius = CornerRadius(2f, 2f)
                        )
                        drawRoundRect(
                            color = segColor.copy(alpha = alpha),
                            topLeft = Offset(rightX, sy),
                            size = Size(barW, segH),
                            cornerRadius = CornerRadius(2f, 2f)
                        )
                    }
                }
            }

            WarpVisMode.HARMONICS -> {
                // Subspace harmonic Lissajous rings + dual oscilloscope traces
                val baseR = minOf(w, h) * 0.28f
                for (ring in 0..2) {
                    val ringPath = Path()
                    val steps = 72
                    val freqA = 2 + ring
                    val freqB = 3 + ring
                    for (i in 0..steps) {
                        val ang = (i.toFloat() / steps) * (2f * PI.toFloat())
                        val bIdx = (i * 15 / steps).coerceIn(0, 15)
                        val mod = 1f + bands[bIdx] * 0.35f * sin(ang * freqA + phase * (1.2f + ring * 0.3f))
                        val rx = cx + cos(ang) * baseR * (0.62f + ring * 0.24f) * mod
                        val ry = cy + sin(ang) * baseR * (0.62f + ring * 0.24f) * (1f + bassEnergy * 0.18f * cos(ang * freqB - phase))
                        if (i == 0) ringPath.moveTo(rx, ry) else ringPath.lineTo(rx, ry)
                    }
                    ringPath.close()
                    drawPath(
                        path = ringPath,
                        color = (if (ring % 2 == 0) primaryCol else secondaryCol).copy(alpha = 0.72f - ring * 0.14f),
                        style = Stroke(width = 2.6f)
                    )
                }

                // Dual live phase waveforms across center
                for (waveIdx in 0..1) {
                    val wavePath = Path()
                    val pts = 64
                    val amp = h * (0.16f + bassEnergy * 0.18f) * (if (waveIdx == 0) 1f else -0.7f)
                    for (i in 0..pts) {
                        val frac = i.toFloat() / pts
                        val x = frac * w
                        val bVal = bands[(frac * 15).toInt().coerceIn(0, 15)]
                        val y = cy + sin(frac * 4f * PI.toFloat() + phase * (1.6f + waveIdx * 0.5f)) * amp * (0.35f + bVal)
                        if (i == 0) wavePath.moveTo(x, y) else wavePath.lineTo(x, y)
                    }
                    drawPath(
                        path = wavePath,
                        color = if (waveIdx == 0) primaryCol else secondaryCol,
                        style = Stroke(width = if (waveIdx == 0) 3.4f else 2.2f, cap = StrokeCap.Round)
                    )
                }
            }
        }
    }
}


@Composable
private fun UltraAmpPondLiveVisualizer(
    isPlaying: Boolean,
    presetIndex: Int,
    pondMode: PondVisMode,
    sensitivity: Float,
    ecoFps: Boolean,
    brightness: Float,
    speedScale: Float,
    trailLevel: Float,
    customConfig: VisCustomConfig,
    enableClick: Boolean,
    onTap: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bands = remember { mutableStateListOf<Float>().apply { repeat(16) { add(0.10f) } } }
    var phase by remember { mutableFloatStateOf(0f) }
    var bassEnergy by remember { mutableFloatStateOf(0.14f) }

    val profile = customConfig.profileFor(presetIndex)
    val swatches = VisCustomConfig.themeScapeSwatchesFor(presetIndex)
    val scapeIdx = profile.themeScape.coerceIn(0, swatches.lastIndex)
    val (primaryHex, secondaryHex) = swatches[scapeIdx]
    val primaryCol = remember(primaryHex) { Color(primaryHex) }
    val secondaryCol = remember(secondaryHex) { Color(secondaryHex) }
    val brightScale = brightness.coerceIn(0.6f, 1.4f)
    val smoothKeep = (0.42f + trailLevel.coerceIn(0f, 1.5f) * 0.28f).coerceIn(0.42f, 0.86f)
    val frameDelayMs = if (ecoFps) 50L else 33L

    LaunchedEffect(isPlaying, sensitivity, speedScale, brightScale, smoothKeep, frameDelayMs) {
        while (true) {
            val frame = AudioVisAnalyzer.latestFrame
            if (isPlaying) {
                phase += 0.09f * speedScale.coerceIn(0.4f, 2.2f)
                val gain = sensitivity.coerceIn(0.5f, 2.0f) * brightScale
                var bassSum = 0f
                for (i in 0 until 16) {
                    val raw = (frame.bands.getOrElse(i) { 0.12f } * gain).coerceIn(0.06f, 1f)
                    bands[i] = bands[i] * smoothKeep + raw * (1f - smoothKeep)
                    if (i < 4) bassSum += bands[i]
                }
                bassEnergy = bassEnergy * 0.68f + (bassSum / 4f) * 0.32f
            } else {
                phase += 0.02f
                bassEnergy = (bassEnergy * 0.92f).coerceAtLeast(0.08f)
                for (i in 0 until 16) {
                    bands[i] = (bands[i] * 0.90f).coerceAtLeast(0.06f)
                }
            }
            kotlinx.coroutines.delay(frameDelayMs)
        }
    }

    Canvas(
        modifier = (if (enableClick) modifier.clickable { onTap() } else modifier)
            .background(Brush.verticalGradient(listOf(Color(0xFF0A2A2E), Color(0xFF0F3D3E), Color(0xFF071D22))))
    ) {
        val w = size.width
        val h = size.height
        val cx = w * 0.5f
        val cy = h * 0.52f

        // Soft sunlit caustic rays across pond water
        drawCircle(
            brush = Brush.radialGradient(
                listOf(
                    primaryCol.copy(alpha = (0.24f + bassEnergy * 0.22f).coerceIn(0f, 0.7f)),
                    secondaryCol.copy(alpha = 0.08f),
                    Color.Transparent
                ),
                center = Offset(cx, cy),
                radius = minOf(w, h) * 0.68f
            ),
            radius = minOf(w, h) * 0.72f,
            center = Offset(cx, cy)
        )

        when (pondMode) {
            PondVisMode.RIPPLES -> {
                // Bioluminescent Lotus Mandala + Orbiting Luminous Koi + Multi-Source Water Ripples
                val sources = listOf(
                    Offset(cx, cy),
                    Offset(w * 0.22f, h * 0.34f),
                    Offset(w * 0.78f, h * 0.66f)
                )
                // Soft underwater caustics shimmer
                for (c in 0 until 6) {
                    val caX = w * (0.12f + c * 0.15f) + sin(phase * 0.5f + c * 1.3f) * 24f
                    val caY = h * (0.20f + (c % 3) * 0.28f) + cos(phase * 0.4f + c) * 14f
                    drawCircle(
                        brush = Brush.radialGradient(
                            listOf(primaryCol.copy(alpha = 0.14f + bassEnergy * 0.10f), Color.Transparent),
                            center = Offset(caX, caY),
                            radius = minOf(w, h) * 0.22f
                        ),
                        radius = minOf(w, h) * 0.22f,
                        center = Offset(caX, caY)
                    )
                }
                // Two glowing koi silhouettes gliding in figure-8 orbits around the lotus mandala
                for (k in 0 until 2) {
                    val kt = phase * (0.55f + k * 0.15f) + k * 3.14f
                    val kx = cx + cos(kt) * w * 0.30f
                    val ky = cy + sin(kt * 2f) * h * 0.16f
                    val kCol = if (k == 0) Color(0xFFFFB703) else Color(0xFFFF8FAB)
                    drawCircle(kCol.copy(alpha = 0.22f), 20f + bassEnergy * 10f, Offset(kx, ky))
                    drawOval(kCol.copy(alpha = 0.85f), Offset(kx - 11f, ky - 4.5f), Size(22f, 9f))
                }
                // Concentric luminous water ripples
                sources.forEachIndexed { sIdx, pt ->
                    val rings = if (sIdx == 0) 7 else 4
                    for (r in 0 until rings) {
                        val t = ((phase * (0.28f + sIdx * 0.06f) + r.toFloat() / rings) % 1f)
                        val band = bands[(sIdx * 4 + r) % 16]
                        val maxRad = minOf(w, h) * (if (sIdx == 0) 0.56f else 0.30f)
                        val rad = 12f + t * maxRad * (0.85f + band * 0.40f)
                        val alpha = ((1f - t) * (0.38f + band * 0.55f)).coerceIn(0f, 0.94f)
                        drawOval(
                            color = (if (r % 2 == 0) primaryCol else secondaryCol).copy(alpha = alpha),
                            topLeft = Offset(pt.x - rad, pt.y - rad * 0.58f),
                            size = Size(rad * 2f, rad * 1.16f),
                            style = Stroke(width = 1.8f + (1f - t) * 2.8f)
                        )
                    }
                }
                // Audio-reactive blooming lotus mandala in the center!
                val petals = 12
                val lotusR = minOf(w, h) * (0.14f + bassEnergy * 0.10f)
                for (p in 0 until petals) {
                    val band = bands[p % 16]
                    val ang = (p * (2.0 * kotlin.math.PI / petals)).toFloat() + phase * 0.25f
                    val pLen = lotusR * (0.75f + band * 0.65f)
                    val tip = Offset(cx + cos(ang) * pLen, cy + sin(ang) * pLen)
                    val mid = Offset(cx + cos(ang) * pLen * 0.55f, cy + sin(ang) * pLen * 0.55f)
                    drawLine(
                        color = (if (p % 2 == 0) secondaryCol else Color(0xFFFFB3C6)).copy(alpha = 0.78f),
                        start = Offset(cx, cy),
                        end = tip,
                        strokeWidth = 4.5f + band * 4f,
                        cap = StrokeCap.Round
                    )
                    drawCircle(Color.White.copy(alpha = 0.7f), 2.5f + band * 2.5f, mid)
                }
                drawCircle(Color(0xFFFDE047), 7f + bassEnergy * 6f, Offset(cx, cy))
                drawCircle(Color.White, 3.5f + bassEnergy * 2.5f, Offset(cx, cy))
            }

            PondVisMode.LILY_BARS -> {
                // Enchanted Pond Cattail & Reed Spectrum + Aurora Horizon + Wavy Water Reflections
                val horizonY = h * 0.63f
                // Soft aurora pond mist rising behind the reeds
                drawRect(
                    brush = Brush.verticalGradient(
                        listOf(Color.Transparent, secondaryCol.copy(alpha = 0.22f + bassEnergy * 0.16f), primaryCol.copy(alpha = 0.18f)),
                        startY = h * 0.10f,
                        endY = horizonY
                    ),
                    topLeft = Offset(0f, h * 0.10f),
                    size = Size(w, horizonY - h * 0.10f)
                )
                drawLine(
                    color = Color(0x99CCFBF1),
                    start = Offset(0f, horizonY),
                    end = Offset(w, horizonY),
                    strokeWidth = 1.8f
                )
                val cols = 16
                val gap = 6f
                val barW = ((w - gap * (cols + 1)) / cols).coerceAtLeast(4f)
                val maxUp = h * 0.50f
                val maxDown = h * 0.28f
                for (i in 0 until cols) {
                    val lvl = bands[i].coerceIn(0.08f, 1f)
                    val upH = lvl * maxUp
                    val dnH = lvl * maxDown
                    val bx = gap + i * (barW + gap)
                    val reedCx = bx + barW * 0.5f
                    val sway = sin(phase * 1.4f + i * 0.55f) * (5f * lvl)
                    // Graceful glowing reed stalk
                    drawLine(
                        brush = Brush.verticalGradient(
                            listOf(Color(0xFFFEF08A), secondaryCol, primaryCol),
                            startY = horizonY - upH,
                            endY = horizonY
                        ),
                        start = Offset(reedCx, horizonY),
                        end = Offset(reedCx + sway, horizonY - upH),
                        strokeWidth = barW * 0.55f,
                        cap = StrokeCap.Round
                    )
                    // Glowing cattail / dewdrop crown at top of each reed
                    drawCircle(
                        color = Color(0xFFFDE047).copy(alpha = 0.35f + lvl * 0.45f),
                        radius = barW * (0.65f + lvl * 0.45f),
                        center = Offset(reedCx + sway, horizonY - upH)
                    )
                    drawCircle(
                        color = Color.White,
                        radius = barW * 0.28f,
                        center = Offset(reedCx + sway, horizonY - upH)
                    )
                    // Floating lily pad oval at the waterline
                    drawOval(
                        color = primaryCol.copy(alpha = 0.55f),
                        topLeft = Offset(reedCx - barW * 0.72f, horizonY - 2.5f),
                        size = Size(barW * 1.44f, 5.2f)
                    )
                    // Shimmering wavy water reflection below
                    for (seg in 0 until 4) {
                        val frac = seg / 4f
                        val ry = horizonY + 5f + dnH * frac
                        val rxShift = sin(phase * 3.2f + i + seg * 1.1f) * (3f + seg * 1.4f)
                        drawLine(
                            color = primaryCol.copy(alpha = (0.48f - frac * 0.38f).coerceAtLeast(0.05f)),
                            start = Offset(reedCx - barW * 0.45f + rxShift, ry),
                            end = Offset(reedCx + barW * 0.45f + rxShift, ry),
                            strokeWidth = 2.6f,
                            cap = StrokeCap.Round
                        )
                    }
                }
            }

            PondVisMode.FIREFLIES -> {
                // Enchanted Bioluminescent Firefly Swarm with Motion Trails & Harmonic Constellation Arcs
                val count = 28
                val positions = ArrayList<Offset>(count)
                for (i in 0 until count) {
                    val band = bands[i % 16]
                    val speed = 0.52f + (i % 5) * 0.14f
                    val px = w * (0.07f + 0.86f * (0.5f + 0.5f * sin(phase * speed + i * 1.37f)))
                    val py = h * (0.10f + 0.80f * (0.5f + 0.5f * cos(phase * (speed * 0.82f) + i * 0.91f)))
                    val prevPx = w * (0.07f + 0.86f * (0.5f + 0.5f * sin((phase - 0.16f) * speed + i * 1.37f)))
                    val prevPy = h * (0.10f + 0.80f * (0.5f + 0.5f * cos((phase - 0.16f) * (speed * 0.82f) + i * 0.91f)))
                    positions.add(Offset(px, py))

                    val col = when (i % 3) {
                        0 -> Color(0xFFFDE047)
                        1 -> secondaryCol
                        else -> primaryCol
                    }
                    // Luminous flight trail
                    drawLine(
                        brush = Brush.linearGradient(listOf(Color.Transparent, col.copy(alpha = 0.55f)), Offset(prevPx, prevPy), Offset(px, py)),
                        start = Offset(prevPx, prevPy),
                        end = Offset(px, py),
                        strokeWidth = 2.4f + band * 2.2f,
                        cap = StrokeCap.Round
                    )
                    val glowR = (10f + band * 24f + bassEnergy * 12f).coerceIn(10f, 48f)
                    drawCircle(
                        brush = Brush.radialGradient(
                            listOf(
                                Color.White.copy(alpha = (0.82f + band * 0.18f).coerceIn(0f, 1f)),
                                col.copy(alpha = (0.48f + band * 0.40f).coerceIn(0f, 0.92f)),
                                Color.Transparent
                            ),
                            center = Offset(px, py),
                            radius = glowR
                        ),
                        radius = glowR,
                        center = Offset(px, py)
                    )
                    drawCircle(Color.White, 2.2f + band * 2.5f, Offset(px, py))
                }
                // Harmonic constellation arcs connecting nearby fireflies on bass hits
                val linkDist = minOf(w, h) * (0.20f + bassEnergy * 0.12f)
                val linkDistSq = linkDist * linkDist
                for (i in 0 until count) {
                    val a = positions[i]
                    for (j in i + 1 until count) {
                        val b = positions[j]
                        val dx = a.x - b.x
                        val dy = a.y - b.y
                        val dSq = dx * dx + dy * dy
                        if (dSq < linkDistSq) {
                            val alpha = ((1f - dSq / linkDistSq) * (0.22f + bassEnergy * 0.45f)).coerceIn(0f, 0.65f)
                            drawLine(Color(0xFFFEF08A).copy(alpha = alpha), a, b, strokeWidth = 1.2f)
                        }
                    }
                }
            }
        }
    }
}
