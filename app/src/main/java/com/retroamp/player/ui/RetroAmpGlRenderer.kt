package com.retroamp.player.ui

import android.content.Context
import android.opengl.GLES20
import android.util.Log
import android.os.SystemClock
import android.opengl.GLSurfaceView
import com.retroamp.player.data.VisCustomConfig
import com.retroamp.player.service.AudioVisAnalyzer
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.max
import kotlin.math.min

/**
 * Pure OpenGL ES 2.0 Ping-Pong Framebuffer (FBO) GPU Visualizer Renderer for Retro-Amp.
 *
 * Tuned for high-definition crisp geometry, deep black contrast (zero white-out),
 * smooth hypnotic pacing, fine detail, and geometric Kaleidoscope & 12 distinct themes.
 */
class RetroAmpGlRenderer(private val context: Context) : GLSurfaceView.Renderer {

    @Volatile var isPlaying: Boolean = false
    @Volatile var presetIndex: Int = 0
    @Volatile var sensitivity: Float = 1.0f
    @Volatile var ecoFps: Boolean = false
    @Volatile var brightness: Float = 1.0f
    @Volatile var speedScale: Float = 1.0f
    @Volatile var trailLevel: Float = 1.0f
    @Volatile var colorMode: Int = 0
    @Volatile var particleMode: Int = 1 // 0=OFF, 1=MED (240), 2=MAX (420)
    @Volatile var vis3dMode: Boolean = false
    @Volatile var tiltX: Float = 0f
    @Volatile var tiltY: Float = 0f
    @Volatile var touchPanActive: Boolean = false
    @Volatile var touchBurstEnergy: Float = 0f
    @Volatile var paused: Boolean = false

    fun triggerTouchBurst(amount: Float = 0.85f) {
        touchBurstEnergy = maxOf(touchBurstEnergy, amount.coerceIn(0f, 1.2f))
    }
    @Volatile var curveDepth: Float = 1.0f
    @Volatile var customConfig: VisCustomConfig = VisCustomConfig()

    private var activePreset: Int = 0
    private var prevPreset: Int = 0
    private var blendProgress: Float = 1.0f

    private var viewWidth: Int = 1
    private var viewHeight: Int = 1
    private var fboWidth: Int = 720
    private var fboHeight: Int = 720

    private var feedbackProgram: Int = 0
    private var compositeProgram: Int = 0
    private var particleProgram: Int = 0

    // Real-time GPU Particle Physics state (zero per-frame heap allocations)
    private val maxParticles = 420
    private val pX = FloatArray(maxParticles)
    private val pY = FloatArray(maxParticles)
    private val pVx = FloatArray(maxParticles)
    private val pVy = FloatArray(maxParticles)
    private val pLife = FloatArray(maxParticles)
    private val pMaxLife = FloatArray(maxParticles)
    private val pSize = FloatArray(maxParticles)
    private val pHue = FloatArray(maxParticles)
    private val pSeed = FloatArray(maxParticles)
    private val particleFloats = FloatArray(maxParticles * 6) // x, y, size, hue, alpha, twinkle
    private val particleBuffer: FloatBuffer = ByteBuffer.allocateDirect(maxParticles * 6 * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()
    private var particlesInitialized = false
    private var rngState: Int = 0x51A7F3C1

    private var ptPosLoc = -1
    private var ptSizeLoc = -1
    private var ptMetaLoc = -1
    private var ptColorModeLoc = -1
    private var ptBeatHueLoc = -1
    private var ptAudioLoc = -1

    // Ping-pong FBOs and their attached RGBA textures
    private val fboIds = IntArray(2)
    private val fboTexIds = IntArray(2)
    private var pingIdx = 0

    // 64x1 RGBA live audio texture: R=spectrum64, G=waveLeft, B=waveRight, A=waveMono
    private val audioTexId = IntArray(1)
    private val audioBytes = ByteArray(64 * 4)
    private val audioBuffer: ByteBuffer = ByteBuffer.allocateDirect(64 * 4).order(ByteOrder.nativeOrder())

    // Fullscreen quad (x, y, u, v)
    private val quadBuffer: FloatBuffer = ByteBuffer.allocateDirect(16 * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()
        .apply {
            put(
                floatArrayOf(
                    -1f, -1f, 0f, 0f,
                     1f, -1f, 1f, 0f,
                    -1f,  1f, 0f, 1f,
                     1f,  1f, 1f, 1f
                )
            )
            position(0)
        }

    // Cached uniform/attribute locations — Pass 1 (Feedback)
    private var fbPosLoc = -1
    private var fbUvLoc = -1
    private var fbPrevTexLoc = -1
    private var fbAudioTexLoc = -1
    private var fbTimeLoc = -1
    private var fbResLoc = -1
    private var fbAudioLoc = -1
    private var fbPresetLoc = -1
    private var fbPrevPresetLoc = -1
    private var fbBlendLoc = -1
    private var fbVisParamsLoc = -1
    private var fbTilt3dLoc = -1
    private var fbFxALoc = -1
    private var fbBeatFxLoc = -1
    private var fbSceneFxLoc = -1
    private var fbPerfLoc = -1

    // Cached uniform/attribute locations — Pass 2 (Composite)
    private var cpPosLoc = -1
    private var cpUvLoc = -1
    private var cpSceneTexLoc = -1
    private var cpAudioTexLoc = -1
    private var cpResLoc = -1
    private var cpAudioLoc = -1
    private var cpPresetLoc = -1
    private var cpTimeLoc = -1
    private var cpVisParamsLoc = -1
    private var cpTilt3dLoc = -1
    private var cpFx1Loc = -1
    private var cpFx2Loc = -1
    private var cpFx3Loc = -1
    private var cpSceneFxLoc = -1
    private var cpNeonFxLoc = -1
    private var cpFrameFxLoc = -1

    private var lastFrameNs: Long = System.nanoTime()
    private var animTimeSec: Float = 0f
    private var beatHue: Float = 0f
    private var lastBeatPulse: Float = 0f

    // Smooth parameter interpolation (zero snapping when dragging sliders)
    private var smoothBrt: Float = 1.0f
    private var smoothSize: Float = 1.0f
    private var smoothNeon: Float = 0.0f
    private var smoothFlicker: Float = 0.0f
    private var smoothSat: Float = 1.0f
    private var smoothSpeed: Float = 1.0f

    // Live FPS telemetry & adaptive FBO resolution scaling
    private var emaFrameMs: Float = 16.6f
    private var fpsAccumSec: Float = 0f
    private var fpsFrames: Int = 0
    private var currentFboCap: Int = 760
    private var adaptCooldownSec: Float = 0f

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        // Reset stale handles from any previous EGL context before reallocating
        if (feedbackProgram != 0) {
            try { GLES20.glDeleteProgram(feedbackProgram) } catch (e: Throwable) {
                Log.w(TAG, "Ignoring stale feedbackProgram delete: ${e.message}")
            }
            feedbackProgram = 0
        }
        if (compositeProgram != 0) {
            try { GLES20.glDeleteProgram(compositeProgram) } catch (e: Throwable) {
                Log.w(TAG, "Ignoring stale compositeProgram delete: ${e.message}")
            }
            compositeProgram = 0
        }
        if (particleProgram != 0) {
            try { GLES20.glDeleteProgram(particleProgram) } catch (e: Throwable) {
                Log.w(TAG, "Ignoring stale particleProgram delete: ${e.message}")
            }
            particleProgram = 0
        }
        if (audioTexId[0] != 0) {
            try { GLES20.glDeleteTextures(1, audioTexId, 0) } catch (e: Throwable) {
                Log.w(TAG, "Ignoring stale audio texture delete: ${e.message}")
            }
            audioTexId[0] = 0
        }
        fboIds[0] = 0
        fboIds[1] = 0
        fboTexIds[0] = 0
        fboTexIds[1] = 0

        GLES20.glClearColor(0f, 0f, 0f, 1f)
        GLES20.glDisable(GLES20.GL_DEPTH_TEST)
        GLES20.glDisable(GLES20.GL_BLEND)

        val vs = ShaderLoader.load(context, ShaderLoader.VERTEX_SHADER)
        val fbFs = ShaderLoader.load(context, ShaderLoader.FEEDBACK_FRAGMENT_SHADER)
        val compFs = ShaderLoader.load(context, ShaderLoader.COMPOSITE_FRAGMENT_SHADER)
        val pVs = ShaderLoader.load(context, ShaderLoader.PARTICLE_VERTEX_SHADER)
        val pFs = ShaderLoader.load(context, ShaderLoader.PARTICLE_FRAGMENT_SHADER)

        feedbackProgram = if (vs.isNotEmpty() && fbFs.isNotEmpty()) buildProgram(vs, fbFs) else 0
        compositeProgram = if (vs.isNotEmpty() && compFs.isNotEmpty()) buildProgram(vs, compFs) else 0
        particleProgram = if (pVs.isNotEmpty() && pFs.isNotEmpty()) buildProgram(pVs, pFs) else 0

        if (feedbackProgram != 0) {
            fbPosLoc = GLES20.glGetAttribLocation(feedbackProgram, "aPos")
            fbUvLoc = GLES20.glGetAttribLocation(feedbackProgram, "aUv")
            fbPrevTexLoc = GLES20.glGetUniformLocation(feedbackProgram, "uPrevTex")
            fbAudioTexLoc = GLES20.glGetUniformLocation(feedbackProgram, "uAudioTex")
            fbTimeLoc = GLES20.glGetUniformLocation(feedbackProgram, "uTime")
            fbResLoc = GLES20.glGetUniformLocation(feedbackProgram, "uRes")
            fbAudioLoc = GLES20.glGetUniformLocation(feedbackProgram, "uAudio")
            fbPresetLoc = GLES20.glGetUniformLocation(feedbackProgram, "uPreset")
            fbPrevPresetLoc = GLES20.glGetUniformLocation(feedbackProgram, "uPrevPreset")
            fbBlendLoc = GLES20.glGetUniformLocation(feedbackProgram, "uBlend")
            fbVisParamsLoc = GLES20.glGetUniformLocation(feedbackProgram, "uVisParams")
            fbTilt3dLoc = GLES20.glGetUniformLocation(feedbackProgram, "uTilt3d")
            fbFxALoc = GLES20.glGetUniformLocation(feedbackProgram, "uFxA")
            fbBeatFxLoc = GLES20.glGetUniformLocation(feedbackProgram, "uBeatFx")
            fbSceneFxLoc = GLES20.glGetUniformLocation(feedbackProgram, "uSceneFx")
            fbPerfLoc = GLES20.glGetUniformLocation(feedbackProgram, "uPerfQuality")
        }

        if (compositeProgram != 0) {
            cpPosLoc = GLES20.glGetAttribLocation(compositeProgram, "aPos")
            cpUvLoc = GLES20.glGetAttribLocation(compositeProgram, "aUv")
            cpSceneTexLoc = GLES20.glGetUniformLocation(compositeProgram, "uSceneTex")
            cpAudioTexLoc = GLES20.glGetUniformLocation(compositeProgram, "uAudioTex")
            cpResLoc = GLES20.glGetUniformLocation(compositeProgram, "uRes")
            cpAudioLoc = GLES20.glGetUniformLocation(compositeProgram, "uAudio")
            cpPresetLoc = GLES20.glGetUniformLocation(compositeProgram, "uPreset")
            cpTimeLoc = GLES20.glGetUniformLocation(compositeProgram, "uTime")
            cpVisParamsLoc = GLES20.glGetUniformLocation(compositeProgram, "uVisParams")
            cpTilt3dLoc = GLES20.glGetUniformLocation(compositeProgram, "uTilt3d")
            cpFx1Loc = GLES20.glGetUniformLocation(compositeProgram, "uFx1")
            cpFx2Loc = GLES20.glGetUniformLocation(compositeProgram, "uFx2")
            cpFx3Loc = GLES20.glGetUniformLocation(compositeProgram, "uFx3")
            cpSceneFxLoc = GLES20.glGetUniformLocation(compositeProgram, "uSceneFx")
            cpNeonFxLoc = GLES20.glGetUniformLocation(compositeProgram, "uNeonFx")
            cpFrameFxLoc = GLES20.glGetUniformLocation(compositeProgram, "uFrameFx")
        }

        if (particleProgram != 0) {
            ptPosLoc = GLES20.glGetAttribLocation(particleProgram, "aPos")
            ptSizeLoc = GLES20.glGetAttribLocation(particleProgram, "aSize")
            ptMetaLoc = GLES20.glGetAttribLocation(particleProgram, "aMeta")
            ptColorModeLoc = GLES20.glGetUniformLocation(particleProgram, "uColorMode")
            ptBeatHueLoc = GLES20.glGetUniformLocation(particleProgram, "uBeatHue")
            ptAudioLoc = GLES20.glGetUniformLocation(particleProgram, "uAudio")
        }

        if (!particlesInitialized) {
            initParticles()
            particlesInitialized = true
        }
        initAudioTexture()
        lastFrameNs = System.nanoTime()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        viewWidth = max(1, width)
        viewHeight = max(1, height)

        val targetCap = targetFboCapFor(customConfig.performanceMode, activePreset)
        currentFboCap = targetCap
        applyFboCap(targetCap)
    }

    override fun onDrawFrame(gl: GL10?) {
        if (paused || feedbackProgram == 0 || compositeProgram == 0 || fboIds[0] == 0) return

        val nowNs = System.nanoTime()
        val dtSec = ((nowNs - lastFrameNs) / 1_000_000_000.0f).coerceIn(0.001f, 0.1f)

        // Eco FPS throttle (~25 FPS) when enabled in PREFS
        if (ecoFps && dtSec < 0.036f) {
            try {
                Thread.sleep(((0.038f - dtSec) * 1000f).toLong().coerceIn(1L, 35L))
            } catch (_: InterruptedException) {
                Thread.currentThread().interrupt()
            }
        }
        val frameNowNs = System.nanoTime()
        val rawDtSec = ((frameNowNs - lastFrameNs) / 1_000_000_000.0f).coerceIn(0.001f, 0.5f)
        if (rawDtSec > 0.055f) {
            try {
                Thread.sleep(6L)
            } catch (_: InterruptedException) {
                Thread.currentThread().interrupt()
            }
        }
        val realDt = rawDtSec.coerceIn(0.001f, 0.08f)
        lastFrameNs = frameNowNs

        // Smooth 1.6s preset crossfade
        val targetPreset = presetIndex.coerceIn(0, VIS_PRESET_NAMES.lastIndex)
        if (targetPreset != activePreset) {
            prevPreset = activePreset
            activePreset = targetPreset
            blendProgress = 0.0f
        }
        if (blendProgress < 1.0f) {
            blendProgress = (blendProgress + realDt / 1.6f).coerceAtMost(1.0f)
        }

        val sens = sensitivity.coerceIn(0.4f, 2.0f)
        val frame = AudioVisAnalyzer.latestFrame
        val fresh = (isPlaying || AudioVisAnalyzer.micModeActive) && (SystemClock.elapsedRealtime() - frame.timestampMs < 350L)

        val bass: Float
        val mid: Float
        val treble: Float
        val beat: Float

        // Live FPS telemetry & adaptive FBO streamlining
        val frameMs = realDt * 1000f
        emaFrameMs = emaFrameMs * 0.90f + frameMs * 0.10f
        fpsAccumSec += realDt
        fpsFrames++
        if (fpsAccumSec >= 0.45f) {
            latestFps = (fpsFrames / fpsAccumSec).toInt().coerceIn(1, 120)
            fpsAccumSec = 0f
            fpsFrames = 0
        }

        val cfg = customConfig
        val profile = cfg.profileFor(activePreset)
        val perfMode = cfg.performanceMode.coerceIn(0, VisCustomConfig.performanceModeOptions.lastIndex)
        adaptCooldownSec = (adaptCooldownSec - realDt).coerceAtLeast(0f)
        val desiredCap = targetFboCapFor(perfMode, activePreset)
        val adaptiveCap = if (perfMode == 0) {
            when {
                emaFrameMs > 42.0f && currentFboCap > 320 -> 320
                emaFrameMs > 28.0f && currentFboCap > 420 -> 420
                emaFrameMs > 21.5f && currentFboCap > 520 -> 520
                emaFrameMs < 14.0f && currentFboCap < desiredCap -> desiredCap
                else -> currentFboCap.coerceAtMost(desiredCap)
            }
        } else {
            desiredCap
        }
        if (adaptiveCap != currentFboCap && adaptCooldownSec <= 0f && viewWidth > 1 && viewHeight > 1) {
            currentFboCap = adaptiveCap
            applyFboCap(adaptiveCap)
            adaptCooldownSec = 1.4f
        }
        val perfQuality = when (perfMode) {
            1 -> 0.0f
            2 -> 0.55f
            3 -> 1.0f
            else -> if (currentFboCap <= 560) 0.25f else 0.75f
        }

        // Smooth parameter lerping (~180ms glide) so sliders & theme changes never pop
        val lerpA = (realDt * 11f).coerceIn(0.08f, 1.0f)
        val targetBrt = (brightness.coerceIn(0.5f, 1.6f) * profile.brightnessScale.coerceIn(0.45f, 1.75f)).coerceIn(0.35f, 1.90f)
        val targetSize = profile.effectSize.coerceIn(0.45f, 2.0f)
        val targetSpeed = (speedScale.coerceIn(0.4f, 2.0f) * profile.speedMultiplier.coerceIn(0.35f, 2.0f)).coerceIn(0.20f, 3.0f)
        smoothBrt += (targetBrt - smoothBrt) * lerpA
        smoothSize += (targetSize - smoothSize) * lerpA
        smoothNeon += (profile.neonIntensity.coerceIn(0.0f, 1.50f) - smoothNeon) * lerpA
        smoothFlicker += (profile.neonFlicker.coerceIn(0.0f, 1.0f) - smoothFlicker) * lerpA
        smoothSat += (profile.saturationScale.coerceIn(0.40f, 1.80f) - smoothSat) * lerpA
        smoothSpeed += (targetSpeed - smoothSpeed) * lerpA

        val spd = smoothSpeed
        val brt = smoothBrt
        val trl = trailLevel.coerceIn(0.7f, 1.15f)
        val cMode = if (profile.colorModeOverride >= 0) profile.colorModeOverride.coerceIn(0, 9) else colorMode.coerceIn(0, 9)
        val effTrail = if (profile.trailMode != 2) profile.trailMultiplier() else trl
        val effSize = smoothSize
        val effDir = profile.effectDirection.coerceIn(0, VisCustomConfig.effectDirectionOptions.lastIndex)
        val effScape = profile.themeScape.coerceIn(0, 4)

        if (fresh) {
            bass = (frame.bass * sens).coerceIn(0f, 1.25f)
            mid = (frame.mid * sens).coerceIn(0f, 1.25f)
            treble = (frame.treble * sens).coerceIn(0f, 1.25f)
            beat = (frame.beat * sens).coerceIn(0f, 1.25f)
            uploadAudioTexture(frame.spectrum64, frame.waveLeft, frame.waveRight, frame.waveform, sens)
            // Musical pacing scaled by user SPEED preference + bass/beat energy
            animTimeSec += realDt * (0.44f + bass * 0.34f + beat * 0.26f) * spd
            if (beat > 0.36f && lastBeatPulse <= 0.36f) {
                beatHue = (beatHue + if (cMode == 1) 0.19f else 0.08f) % 1.0f
            }
            beatHue = (beatHue + realDt * (0.015f + mid * 0.06f + beat * 0.08f)) % 1.0f
            lastBeatPulse = beat
        } else {
            val t = animTimeSec
            bass = 0.16f + 0.06f * kotlin.math.sin(t * 1.1f)
            mid = 0.14f + 0.05f * kotlin.math.cos(t * 1.4f)
            treble = 0.12f + 0.04f * kotlin.math.sin(t * 1.7f)
            beat = 0.0f
            uploadIdleAudioTexture(t)
            animTimeSec += realDt * 0.24f * spd
            beatHue = (beatHue + realDt * 0.012f) % 1.0f
            lastBeatPulse = 0f
        }

        val readIdx = pingIdx
        val writeIdx = 1 - pingIdx

        // ============================================================
        // PASS 1: Crisp Feedback Warp + Geometric Audio Shader -> fbo[writeIdx]
        // ============================================================
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, fboIds[writeIdx])
        GLES20.glViewport(0, 0, fboWidth, fboHeight)
        GLES20.glUseProgram(feedbackProgram)

        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, fboTexIds[readIdx])
        GLES20.glUniform1i(fbPrevTexLoc, 0)

        GLES20.glActiveTexture(GLES20.GL_TEXTURE1)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, audioTexId[0])
        GLES20.glUniform1i(fbAudioTexLoc, 1)

        GLES20.glUniform1f(fbTimeLoc, animTimeSec)
        GLES20.glUniform2f(fbResLoc, fboWidth.toFloat(), fboHeight.toFloat())
        GLES20.glUniform4f(fbAudioLoc, bass, mid, treble, (beat + touchBurstEnergy * 0.72f).coerceIn(0f, 1.35f))
        GLES20.glUniform1f(fbPresetLoc, activePreset.toFloat())
        GLES20.glUniform1f(fbPrevPresetLoc, prevPreset.toFloat())
        GLES20.glUniform1f(fbBlendLoc, blendProgress)
        GLES20.glUniform4f(fbVisParamsLoc, brt, effTrail, cMode.toFloat(), beatHue)
        val activeBurst = touchBurstEnergy
        if (activeBurst > 0.001f) {
            touchBurstEnergy = (activeBurst - realDt * 2.4f).coerceAtLeast(0f)
        }
        val effectiveBeat = (beat + activeBurst * 0.72f).coerceIn(0f, 1.35f)
        val is3dF = if (vis3dMode || touchPanActive) 1.0f else 0.0f
        val tx = if (vis3dMode || touchPanActive) tiltX.coerceIn(-1f, 1f) else 0f
        val ty = if (vis3dMode || touchPanActive) tiltY.coerceIn(-1f, 1f) else 0f
        GLES20.glUniform4f(fbTilt3dLoc, tx, ty, is3dF, spd)
        val beatAmp = profile.beatAmplitude.coerceIn(0.0f, 2.2f)
        val beatMask = profile.beatMask and VisCustomConfig.BEAT_ALL
        val baseBeatOn = (beatMask and VisCustomConfig.BEAT_BASE) != 0
        val colorBeatOn = (beatMask and VisCustomConfig.BEAT_COLOR) != 0
        val particleBeatOn = (beatMask and VisCustomConfig.BEAT_PARTICLES) != 0
        val effBaseBeat = if (baseBeatOn) (effectiveBeat * beatAmp).coerceIn(0f, 2.2f) else 0f
        val effColorBeat = if (colorBeatOn) (effectiveBeat * beatAmp).coerceIn(0f, 2.2f) else 0f
        val effParticleBeat = if (particleBeatOn) (effectiveBeat * beatAmp).coerceIn(0f, 2.2f) else 0f
        val effParticleBass = if (particleBeatOn) (bass * (0.35f + 0.65f * beatAmp)).coerceIn(0f, 2.0f) else bass * 0.22f

        GLES20.glUniform4f(
            fbFxALoc,
            profile.symmetryMode.toFloat(),
            profile.spaceWarpMode.toFloat(),
            profile.trailMode.toFloat(),
            profile.simulationLayer.toFloat()
        )
        GLES20.glUniform4f(
            fbBeatFxLoc,
            beatAmp,
            beatMask.toFloat(),
            effBaseBeat,
            effColorBeat
        )
        if (fbSceneFxLoc >= 0) {
            GLES20.glUniform4f(
                fbSceneFxLoc,
                effSize,
                effDir.toFloat(),
                effScape.toFloat(),
                profile.brightnessScale.coerceIn(0.45f, 1.75f)
            )
        }
        if (fbPerfLoc >= 0) {
            GLES20.glUniform1f(fbPerfLoc, perfQuality)
        }

        drawQuad(fbPosLoc, fbUvLoc)

        // ============================================================
        // PASS 1B: GPU Point-Sprite Particle Physics -> fbo[writeIdx]
        // ============================================================
        val pMode = particleMode.coerceIn(0, 2)
        if (particleProgram != 0 && pMode > 0) {
            val baseCount = if (pMode == 2) maxParticles else 240
            val activeCount = when {
                perfMode == 1 || currentFboCap <= 540 -> min(baseCount, 140)
                perfMode == 2 || perfMode == 0 -> min(baseCount, 240)
                else -> baseCount
            }
            stepAndDrawParticles(realDt, effParticleBass, mid, treble, effParticleBeat, tx, ty, vis3dMode, activePreset, spd, cMode, beatHue, activeCount, profile.particlePhysics, effDir)
        }

        // ============================================================
        // PASS 2: Filmic Contrast + Subtle Highlight Bloom -> Screen
        // ============================================================
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
        GLES20.glViewport(0, 0, viewWidth, viewHeight)
        GLES20.glUseProgram(compositeProgram)

        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, fboTexIds[writeIdx])
        GLES20.glUniform1i(cpSceneTexLoc, 0)

        GLES20.glActiveTexture(GLES20.GL_TEXTURE1)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, audioTexId[0])
        GLES20.glUniform1i(cpAudioTexLoc, 1)

        GLES20.glUniform2f(cpResLoc, fboWidth.toFloat(), fboHeight.toFloat())
        GLES20.glUniform4f(cpAudioLoc, bass, mid, treble, beat)
        GLES20.glUniform1f(cpPresetLoc, activePreset.toFloat())
        GLES20.glUniform1f(cpTimeLoc, animTimeSec)
        GLES20.glUniform4f(cpVisParamsLoc, brt, effTrail, cMode.toFloat(), beatHue)
        GLES20.glUniform4f(cpTilt3dLoc, tx, ty, is3dF, curveDepth.coerceIn(0.4f, 1.7f))
        GLES20.glUniform4f(
            cpFx1Loc,
            profile.colorTransform.toFloat(),
            profile.motionFxMode.toFloat(),
            profile.spectrumOverlay.toFloat(),
            profile.waveformOverlay.toFloat()
        )
        GLES20.glUniform4f(
            cpFx2Loc,
            profile.energyOverlay.toFloat(),
            profile.patternOverlay.toFloat(),
            profile.glowMode.toFloat(),
            profile.prismLensMode.toFloat()
        )
        GLES20.glUniform4f(
            cpFx3Loc,
            profile.retroDisplayMode.toFloat(),
            profile.filmFramingMode.toFloat(),
            beatAmp,
            beatMask.toFloat()
        )
        if (cpSceneFxLoc >= 0) {
            GLES20.glUniform4f(
                cpSceneFxLoc,
                effSize,
                effDir.toFloat(),
                effScape.toFloat(),
                profile.brightnessScale.coerceIn(0.45f, 1.75f)
            )
        }
        if (cpNeonFxLoc >= 0) {
            GLES20.glUniform4f(
                cpNeonFxLoc,
                smoothNeon,
                profile.neonEdgeMode.toFloat(),
                smoothFlicker,
                smoothSat
            )
        }
        if (cpFrameFxLoc >= 0) {
            GLES20.glUniform4f(
                cpFrameFxLoc,
                profile.animatedFrameMode.toFloat(),
                perfQuality,
                beatAmp,
                0.0f
            )
        }

        drawQuad(cpPosLoc, cpUvLoc)

        pingIdx = writeIdx
    }

    private fun drawQuad(posLoc: Int, uvLoc: Int) {
        quadBuffer.position(0)
        GLES20.glEnableVertexAttribArray(posLoc)
        GLES20.glVertexAttribPointer(posLoc, 2, GLES20.GL_FLOAT, false, 16, quadBuffer)

        quadBuffer.position(2)
        GLES20.glEnableVertexAttribArray(uvLoc)
        GLES20.glVertexAttribPointer(uvLoc, 2, GLES20.GL_FLOAT, false, 16, quadBuffer)

        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)

        GLES20.glDisableVertexAttribArray(posLoc)
        GLES20.glDisableVertexAttribArray(uvLoc)
    }

    private fun nextRand01(): Float {
        var x = rngState
        x = x xor (x shl 13)
        x = x xor (x ushr 17)
        x = x xor (x shl 5)
        rngState = x
        return ((x and 0x7FFFFFFF).toFloat() / 2147483647f)
    }

    private fun initParticles() {
        for (i in 0 until maxParticles) {
            respawnParticle(i, preset = 0, burst = false)
            pLife[i] = nextRand01() * pMaxLife[i]
        }
    }

    private fun respawnParticle(i: Int, preset: Int, burst: Boolean) {
        val r1 = nextRand01()
        val r2 = nextRand01()
        val r3 = nextRand01()
        val r4 = nextRand01()
        pMaxLife[i] = 1.1f + r3 * 2.4f
        pLife[i] = 0f
        pSize[i] = 2.6f + r4 * 5.8f
        pHue[i] = when (preset) {
            3 -> 0.02f + r1 * 0.13f       // INFERNO EQ: ember orange/gold
            14 -> 0.50f + r1 * 0.14f      // OCEAN WAVES: bioluminescent cyan/aqua
            15 -> 0.08f + r1 * 0.52f      // CLOUD ISLAND: warm gold & sky cyan fireflies
            16 -> 0.42f + r1 * 0.34f      // AURORA FJORD: emerald/cyan/violet northern lights
            17 -> 0.72f + r1 * 0.25f      // FRACTAL LOTUS: orchid/magenta/gold
            else -> r1
        }
        pSeed[i] = r2 * 6.2831853f

        if (burst) {
            val ang = r1 * 6.2831853f
            val speed = 0.45f + r2 * 0.95f
            pX[i] = kotlin.math.cos(ang) * (0.04f + r3 * 0.10f)
            pY[i] = kotlin.math.sin(ang) * (0.04f + r3 * 0.10f)
            pVx[i] = kotlin.math.cos(ang) * speed
            pVy[i] = kotlin.math.sin(ang) * speed
            pSize[i] *= 1.25f
        } else {
            when (preset) {
                3 -> { // INFERNO EQ: embers rising from bottom
                    pX[i] = (r1 * 2f - 1f) * 1.05f
                    pY[i] = -1.05f + r2 * 0.25f
                    pVx[i] = (r3 - 0.5f) * 0.22f
                    pVy[i] = 0.28f + r4 * 0.55f
                }
                11, 16 -> { // CYBER RAIN / AURORA FJORD: falling neon drops / arctic stardust
                    pX[i] = (r1 * 2f - 1f) * 1.08f
                    pY[i] = 1.05f - r2 * 0.3f
                    pVx[i] = (r3 - 0.5f) * 0.12f
                    pVy[i] = -(0.22f + r4 * 0.48f)
                }
                14 -> { // OCEAN WAVES: sea spray & bioluminescent motes drifting across horizon
                    pX[i] = (r1 * 2f - 1f) * 1.08f
                    pY[i] = -0.95f + r2 * 1.05f
                    pVx[i] = 0.18f + r3 * 0.30f
                    pVy[i] = (r4 - 0.35f) * 0.20f
                }
                else -> {
                    pX[i] = (r1 * 2f - 1f) * 1.05f
                    pY[i] = (r2 * 2f - 1f) * 1.05f
                    val ang = r3 * 6.2831853f
                    val spd = 0.08f + r4 * 0.26f
                    pVx[i] = kotlin.math.cos(ang) * spd
                    pVy[i] = kotlin.math.sin(ang) * spd
                }
            }
        }
    }

    private fun stepAndDrawParticles(
        dt: Float,
        bass: Float,
        mid: Float,
        treble: Float,
        beat: Float,
        tx: Float,
        ty: Float,
        is3d: Boolean,
        preset: Int,
        speedScale: Float,
        cMode: Int,
        bHue: Float,
        count: Int,
        physOverride: Int,
        effectDirection: Int
    ) {
        val simDt = (dt * (0.70f + speedScale * 0.45f)).coerceIn(0.002f, 0.06f)
        val beatBurst = beat > 0.34f
        var burstsRemaining = if (beatBurst) (10 + (beat * 18f).toInt()).coerceAtMost(28) else 0
        val resScale = (min(fboWidth, fboHeight).toFloat() / 720f).coerceIn(0.55f, 1.6f)

        // Base gravity/drift force per preset or custom particle physics override
        val baseGx: Float
        val baseGy: Float
        when (physOverride) {
            4 -> { baseGx = 0f; baseGy = -0.95f }          // GRAVITY RAIN
            5 -> { baseGx = 0f; baseGy = 0.78f }           // RISING EMBERS
            1, 2, 3 -> { baseGx = 0f; baseGy = 0f }
            else -> when (preset) {
                3 -> { baseGx = 0f; baseGy = 0.58f }       // INFERNO: rising heat draft
                11 -> { baseGx = 0f; baseGy = -0.75f }     // CYBER RAIN: downward rain
                14 -> { baseGx = 0.22f; baseGy = -0.10f }  // OCEAN WAVES: sea breeze
                15 -> { baseGx = -0.14f; baseGy = 0.16f }  // CLOUD ISLAND: floating sky fireflies
                16 -> { baseGx = 0.06f; baseGy = -0.16f }  // AURORA FJORD: arctic snowfall
                else -> { baseGx = 0f; baseGy = 0f }
            }
        }
        val gx = if (is3d) baseGx * 0.4f - tx * 1.35f else baseGx
        val gy = if (is3d) baseGy * 0.4f - ty * 1.35f else baseGy
        val drag = (1.0f - simDt * 1.35f).coerceIn(0.75f, 0.995f)
        val curlStrength = 0.38f + mid * 0.85f
        val time = animTimeSec

        var outIdx = 0
        for (i in 0 until count) {
            pLife[i] += simDt
            if (pLife[i] >= pMaxLife[i] || kotlin.math.abs(pX[i]) > 1.25f || kotlin.math.abs(pY[i]) > 1.25f) {
                val doBurst = burstsRemaining > 0
                if (doBurst) burstsRemaining--
                respawnParticle(i, preset, doBurst)
            } else if (burstsRemaining > 0 && pLife[i] > pMaxLife[i] * 0.65f) {
                burstsRemaining--
                respawnParticle(i, preset, true)
            }

            var x = pX[i]
            var y = pY[i]
            var vx = pVx[i]
            var vy = pVy[i]

            // Smooth curl-noise turbulence + orbital swirl on vortex/nebula/lotus presets
            val curlX = kotlin.math.sin(y * 3.4f + time * 1.1f + pSeed[i]) * curlStrength
            val curlY = kotlin.math.cos(x * 3.4f - time * 1.0f + pSeed[i]) * curlStrength
            vx += (gx + curlX) * simDt
            vy += (gy + curlY) * simDt

            val useSwirl = physOverride == 2 || (physOverride == 0 && (preset == 0 || preset == 2 || preset == 7 || preset == 12 || preset == 13 || preset == 17))
            val useWarp = physOverride == 3
            val useHeavyBurst = physOverride == 1
            if (effectDirection == 2 || effectDirection == 3) {
                val distSq = x * x + y * y + 0.04f
                val invD = 1f / kotlin.math.sqrt(distSq)
                val dirSign = if (effectDirection == 2) -1f else 1f
                val spin = (0.48f + mid * 0.60f) * simDt * dirSign
                vx += (-y * invD) * spin
                vy += (x * invD) * spin
            } else if (effectDirection == 5 || effectDirection == 6) {
                val distSq = x * x + y * y + 0.04f
                val invD = 1f / kotlin.math.sqrt(distSq)
                val radialSign = if (effectDirection == 5) 1f else -1f
                val radForce = (0.44f + bass * 0.55f) * simDt * radialSign
                vx += (x * invD) * radForce
                vy += (y * invD) * radForce
            }
            if (useSwirl) {
                val distSq = x * x + y * y + 0.04f
                val invD = 1f / kotlin.math.sqrt(distSq)
                val dirSign = if (effectDirection == 1 || effectDirection == 2) -1f else 1f
                val swirl = (0.34f + mid * 0.65f) * simDt * dirSign
                vx += (-y * invD) * swirl
                vy += (x * invD) * swirl
                if (beatBurst) {
                    val push = (0.35f + beat * 0.65f) * simDt * 2.5f
                    vx += (x * invD) * push
                    vy += (y * invD) * push
                }
            } else if (useWarp) {
                val distSq = x * x + y * y + 0.03f
                val invD = 1f / kotlin.math.sqrt(distSq)
                val accel = (0.85f + treble * 1.1f + beat * 1.4f) * simDt
                vx += (x * invD) * accel
                vy += (y * invD) * accel
            } else if (beatBurst || useHeavyBurst) {
                val distSq = x * x + y * y + 0.06f
                val invD = 1f / kotlin.math.sqrt(distSq)
                val push = (0.22f + beat * 0.45f) * simDt * 2.0f
                vx += (x * invD) * push
                vy += (y * invD) * push
            }

            vx *= drag
            vy *= drag
            x += vx * simDt
            y += vy * simDt

            pX[i] = x
            pY[i] = y
            pVx[i] = vx
            pVy[i] = vy

            val lifeNorm = (pLife[i] / pMaxLife[i]).coerceIn(0f, 1f)
            val fadeIn = (lifeNorm * 5.0f).coerceIn(0f, 1f)
            val fadeOut = ((1.0f - lifeNorm) * 2.2f).coerceIn(0f, 1f)
            val alpha = fadeIn * fadeOut * (0.42f + bass * 0.32f + beat * 0.24f)
            val twinkle = 0.65f + 0.35f * kotlin.math.sin(time * 7.5f + pSeed[i] * 3.0f) + treble * 0.55f
            val ptSize = pSize[i] * resScale * (0.85f + bass * 0.55f + beat * 0.35f)

            particleFloats[outIdx++] = x
            particleFloats[outIdx++] = y
            particleFloats[outIdx++] = ptSize.coerceIn(2.0f, 24.0f)
            particleFloats[outIdx++] = pHue[i]
            particleFloats[outIdx++] = alpha.coerceIn(0f, 0.95f)
            particleFloats[outIdx++] = twinkle.coerceIn(0.4f, 1.8f)
        }

        particleBuffer.position(0)
        particleBuffer.put(particleFloats, 0, count * 6)
        particleBuffer.position(0)

        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE)
        GLES20.glUseProgram(particleProgram)

        GLES20.glUniform1f(ptColorModeLoc, cMode.toFloat())
        GLES20.glUniform1f(ptBeatHueLoc, bHue)
        GLES20.glUniform4f(ptAudioLoc, bass, mid, treble, beat)

        val stride = 6 * 4
        particleBuffer.position(0)
        GLES20.glEnableVertexAttribArray(ptPosLoc)
        GLES20.glVertexAttribPointer(ptPosLoc, 2, GLES20.GL_FLOAT, false, stride, particleBuffer)

        particleBuffer.position(2)
        GLES20.glEnableVertexAttribArray(ptSizeLoc)
        GLES20.glVertexAttribPointer(ptSizeLoc, 1, GLES20.GL_FLOAT, false, stride, particleBuffer)

        particleBuffer.position(3)
        GLES20.glEnableVertexAttribArray(ptMetaLoc)
        GLES20.glVertexAttribPointer(ptMetaLoc, 3, GLES20.GL_FLOAT, false, stride, particleBuffer)

        GLES20.glDrawArrays(GLES20.GL_POINTS, 0, count)

        GLES20.glDisableVertexAttribArray(ptPosLoc)
        GLES20.glDisableVertexAttribArray(ptSizeLoc)
        GLES20.glDisableVertexAttribArray(ptMetaLoc)
        GLES20.glDisable(GLES20.GL_BLEND)
    }

    private fun initAudioTexture() {
        GLES20.glGenTextures(1, audioTexId, 0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, audioTexId[0])
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        audioBuffer.position(0)
        GLES20.glTexImage2D(
            GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, 64, 1, 0,
            GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, audioBuffer
        )
    }

    private fun uploadAudioTexture(
        spec: FloatArray,
        waveL: FloatArray,
        waveR: FloatArray,
        waveM: FloatArray,
        sens: Float
    ) {
        for (i in 0 until 64) {
            val s = (spec.getOrElse(i) { 0f } * sens).coerceIn(0f, 1f)
            val l = (waveL.getOrElse(i) { 0f } * sens * 0.48f + 0.5f).coerceIn(0f, 1f)
            val r = (waveR.getOrElse(i) { 0f } * sens * 0.48f + 0.5f).coerceIn(0f, 1f)
            val m = (waveM.getOrElse(i) { 0f } * sens * 0.48f + 0.5f).coerceIn(0f, 1f)
            val base = i * 4
            audioBytes[base] = (s * 255f).toInt().toByte()
            audioBytes[base + 1] = (l * 255f).toInt().toByte()
            audioBytes[base + 2] = (r * 255f).toInt().toByte()
            audioBytes[base + 3] = (m * 255f).toInt().toByte()
        }
        audioBuffer.position(0)
        audioBuffer.put(audioBytes)
        audioBuffer.position(0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, audioTexId[0])
        GLES20.glTexSubImage2D(
            GLES20.GL_TEXTURE_2D, 0, 0, 0, 64, 1,
            GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, audioBuffer
        )
    }

    private fun uploadIdleAudioTexture(t: Float) {
        for (i in 0 until 64) {
            val f = i / 63f
            val s = (0.14f + 0.10f * kotlin.math.sin(t * 2.0f + f * 8f) * kotlin.math.cos(t * 1.1f - f * 4f))
                .coerceIn(0.03f, 0.40f)
            val l = (0.5f + 0.22f * kotlin.math.sin(t * 2.4f + f * 6.283f)).coerceIn(0f, 1f)
            val r = (0.5f + 0.22f * kotlin.math.cos(t * 2.1f + f * 6.283f * 1.5f)).coerceIn(0f, 1f)
            val m = (l + r) * 0.5f
            val base = i * 4
            audioBytes[base] = (s * 255f).toInt().toByte()
            audioBytes[base + 1] = (l * 255f).toInt().toByte()
            audioBytes[base + 2] = (r * 255f).toInt().toByte()
            audioBytes[base + 3] = (m * 255f).toInt().toByte()
        }
        audioBuffer.position(0)
        audioBuffer.put(audioBytes)
        audioBuffer.position(0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, audioTexId[0])
        GLES20.glTexSubImage2D(
            GLES20.GL_TEXTURE_2D, 0, 0, 0, 64, 1,
            GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, audioBuffer
        )
    }

    private fun initPingPongFbos(w: Int, h: Int) {
        if (fboIds[0] != 0) {
            GLES20.glDeleteFramebuffers(2, fboIds, 0)
            GLES20.glDeleteTextures(2, fboTexIds, 0)
        }
        GLES20.glGenFramebuffers(2, fboIds, 0)
        GLES20.glGenTextures(2, fboTexIds, 0)

        for (i in 0 until 2) {
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, fboTexIds[i])
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
            GLES20.glTexImage2D(
                GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, w, h, 0,
                GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, null
            )

            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, fboIds[i])
            GLES20.glFramebufferTexture2D(
                GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0,
                GLES20.GL_TEXTURE_2D, fboTexIds[i], 0
            )
            GLES20.glClearColor(0f, 0f, 0f, 1f)
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
        }
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
        pingIdx = 0
    }

    private fun compileShader(type: Int, src: String): Int {
        val shader = GLES20.glCreateShader(type)
        if (shader == 0) return 0
        GLES20.glShaderSource(shader, src)
        GLES20.glCompileShader(shader)
        val status = IntArray(1)
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, status, 0)
        if (status[0] == 0) {
            Log.e(TAG, "Shader compile error: ${GLES20.glGetShaderInfoLog(shader)}")
            GLES20.glDeleteShader(shader)
            return 0
        }
        return shader
    }

    private fun buildProgram(vsSrc: String, fsSrc: String): Int {
        val vs = compileShader(GLES20.GL_VERTEX_SHADER, vsSrc)
        val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, fsSrc)
        if (vs == 0 || fs == 0) {
            if (vs != 0) GLES20.glDeleteShader(vs)
            if (fs != 0) GLES20.glDeleteShader(fs)
            return 0
        }
        val prog = GLES20.glCreateProgram()
        GLES20.glAttachShader(prog, vs)
        GLES20.glAttachShader(prog, fs)
        GLES20.glLinkProgram(prog)
        val status = IntArray(1)
        GLES20.glGetProgramiv(prog, GLES20.GL_LINK_STATUS, status, 0)
        GLES20.glDeleteShader(vs)
        GLES20.glDeleteShader(fs)
        if (status[0] == 0) {
            Log.e(TAG, "Program link error: ${GLES20.glGetProgramInfoLog(prog)}")
            GLES20.glDeleteProgram(prog)
            return 0
        }
        return prog
    }

    private fun targetFboCapFor(perfMode: Int, preset: Int): Int = when (perfMode) {
        1 -> 540
        2 -> 720
        3 -> 1080
        else -> if (preset == 15) 600 else 720
    }

    private fun applyFboCap(maxDimPx: Int) {
        val scale = min(1f, maxDimPx.toFloat() / max(viewWidth, viewHeight).toFloat())
        val nextW = max(256, (viewWidth * scale).toInt())
        val nextH = max(256, (viewHeight * scale).toInt())
        if (nextW != fboWidth || nextH != fboHeight || fboIds[0] == 0) {
            fboWidth = nextW
            fboHeight = nextH
            initPingPongFbos(fboWidth, fboHeight)
        }
    }

    companion object {
        private const val TAG = "RetroAmpGlRenderer"
        @Volatile var latestFps: Int = 60
    }
}
