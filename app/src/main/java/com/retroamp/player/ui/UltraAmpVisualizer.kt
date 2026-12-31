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
import androidx.compose.foundation.background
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
    "16-BIT PIPES"
)

const val VIS_PRESET_16BIT_BARS = 18
const val VIS_PRESET_16BIT_WAVE = 19
const val VIS_PRESET_16BIT_PIPES = 20

fun pixelVisModeForPreset(presetIndex: Int): PixelVisMode? = when (presetIndex) {
    VIS_PRESET_16BIT_BARS -> PixelVisMode.BARS
    VIS_PRESET_16BIT_WAVE -> PixelVisMode.WAVE
    VIS_PRESET_16BIT_PIPES -> PixelVisMode.TUBES
    else -> null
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
            visMode = pixelMode,
            sensitivity = sensitivity,
            speedScale = speedScale,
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
    visMode: PixelVisMode,
    sensitivity: Float,
    speedScale: Float,
    enableClick: Boolean,
    onTap: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bands = remember { mutableStateListOf<Float>().apply { repeat(16) { add(0.10f) } } }
    var phase by remember { mutableFloatStateOf(0f) }
    val pal = remember { PixelPalette() }

    LaunchedEffect(isPlaying, sensitivity, speedScale) {
        while (true) {
            val frame = AudioVisAnalyzer.latestFrame
            if (isPlaying) {
                phase += 0.14f * speedScale.coerceIn(0.4f, 2.2f)
                for (i in 0 until 16) {
                    val raw = frame.bands.getOrElse(i) { 0.12f } * sensitivity.coerceIn(0.5f, 2.0f)
                    val target = raw.coerceIn(0.08f, 1f)
                    bands[i] = bands[i] * 0.55f + target * 0.45f
                }
            } else {
                for (i in 0 until 16) {
                    bands[i] = (bands[i] * 0.88f).coerceAtLeast(0.08f)
                }
            }
            kotlinx.coroutines.delay(33L)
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
