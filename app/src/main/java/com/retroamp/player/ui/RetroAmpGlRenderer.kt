package com.retroamp.player.ui

import android.opengl.GLES20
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
class RetroAmpGlRenderer : GLSurfaceView.Renderer {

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

    private var lastFrameNs: Long = System.nanoTime()
    private var animTimeSec: Float = 0f
    private var beatHue: Float = 0f
    private var lastBeatPulse: Float = 0f

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        // Reset stale handles from any previous EGL context before reallocating
        if (feedbackProgram != 0) {
            try { GLES20.glDeleteProgram(feedbackProgram) } catch (_: Throwable) {}
            feedbackProgram = 0
        }
        if (compositeProgram != 0) {
            try { GLES20.glDeleteProgram(compositeProgram) } catch (_: Throwable) {}
            compositeProgram = 0
        }
        if (particleProgram != 0) {
            try { GLES20.glDeleteProgram(particleProgram) } catch (_: Throwable) {}
            particleProgram = 0
        }
        if (audioTexId[0] != 0) {
            try { GLES20.glDeleteTextures(1, audioTexId, 0) } catch (_: Throwable) {}
            audioTexId[0] = 0
        }
        fboIds[0] = 0
        fboIds[1] = 0
        fboTexIds[0] = 0
        fboTexIds[1] = 0

        GLES20.glClearColor(0f, 0f, 0f, 1f)
        GLES20.glDisable(GLES20.GL_DEPTH_TEST)
        GLES20.glDisable(GLES20.GL_BLEND)

        feedbackProgram = buildProgram(VERTEX_SHADER, FEEDBACK_FRAGMENT_SHADER)
        compositeProgram = buildProgram(VERTEX_SHADER, COMPOSITE_FRAGMENT_SHADER)
        particleProgram = buildProgram(PARTICLE_VERTEX_SHADER, PARTICLE_FRAGMENT_SHADER)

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

        // High-definition FBO cap (up to 1080px) for razor-sharp geometric lines & fine detail
        val maxDim = 1080f
        val scale = min(1f, maxDim / max(viewWidth, viewHeight).toFloat())
        fboWidth = max(256, (viewWidth * scale).toInt())
        fboHeight = max(256, (viewHeight * scale).toInt())

        initPingPongFbos(fboWidth, fboHeight)
    }

    override fun onDrawFrame(gl: GL10?) {
        if (feedbackProgram == 0 || compositeProgram == 0 || fboIds[0] == 0) return

        val nowNs = System.nanoTime()
        val dtSec = ((nowNs - lastFrameNs) / 1_000_000_000.0f).coerceIn(0.001f, 0.1f)

        // Eco FPS throttle (~25 FPS) when enabled in PREFS
        if (ecoFps && dtSec < 0.036f) {
            try {
                Thread.sleep(((0.038f - dtSec) * 1000f).toLong().coerceIn(1L, 35L))
            } catch (_: InterruptedException) {
            }
        }
        val frameNowNs = System.nanoTime()
        val realDt = ((frameNowNs - lastFrameNs) / 1_000_000_000.0f).coerceIn(0.001f, 0.08f)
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
        val fresh = isPlaying && (SystemClock.elapsedRealtime() - frame.timestampMs < 350L)

        val bass: Float
        val mid: Float
        val treble: Float
        val beat: Float

        val spd = speedScale.coerceIn(0.4f, 2.0f)
        val brt = brightness.coerceIn(0.5f, 1.6f)
        val trl = trailLevel.coerceIn(0.7f, 1.15f)
        val cMode = colorMode.coerceIn(0, 9)
        val cfg = customConfig
        val effTrail = if (cfg.trailMode != 2) cfg.trailMultiplier() else trl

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
        GLES20.glUniform4f(fbAudioLoc, bass, mid, treble, beat)
        GLES20.glUniform1f(fbPresetLoc, activePreset.toFloat())
        GLES20.glUniform1f(fbPrevPresetLoc, prevPreset.toFloat())
        GLES20.glUniform1f(fbBlendLoc, blendProgress)
        GLES20.glUniform4f(fbVisParamsLoc, brt, effTrail, cMode.toFloat(), beatHue)
        val is3dF = if (vis3dMode) 1.0f else 0.0f
        val tx = if (vis3dMode) tiltX.coerceIn(-1f, 1f) else 0f
        val ty = if (vis3dMode) tiltY.coerceIn(-1f, 1f) else 0f
        GLES20.glUniform4f(fbTilt3dLoc, tx, ty, is3dF, spd)
        val beatAmp = cfg.beatAmplitude.coerceIn(0.0f, 2.2f)
        val beatMask = cfg.beatMaskFor(activePreset)
        val baseBeatOn = (beatMask and VisCustomConfig.BEAT_BASE) != 0
        val colorBeatOn = (beatMask and VisCustomConfig.BEAT_COLOR) != 0
        val particleBeatOn = (beatMask and VisCustomConfig.BEAT_PARTICLES) != 0
        val effBaseBeat = if (baseBeatOn) (beat * beatAmp).coerceIn(0f, 2.2f) else 0f
        val effColorBeat = if (colorBeatOn) (beat * beatAmp).coerceIn(0f, 2.2f) else 0f
        val effParticleBeat = if (particleBeatOn) (beat * beatAmp).coerceIn(0f, 2.2f) else 0f
        val effParticleBass = if (particleBeatOn) (bass * (0.35f + 0.65f * beatAmp)).coerceIn(0f, 2.0f) else bass * 0.22f

        GLES20.glUniform4f(
            fbFxALoc,
            cfg.symmetryMode.toFloat(),
            cfg.spaceWarpMode.toFloat(),
            cfg.trailMode.toFloat(),
            cfg.simulationLayer.toFloat()
        )
        GLES20.glUniform4f(
            fbBeatFxLoc,
            beatAmp,
            beatMask.toFloat(),
            effBaseBeat,
            effColorBeat
        )

        drawQuad(fbPosLoc, fbUvLoc)

        // ============================================================
        // PASS 1B: GPU Point-Sprite Particle Physics -> fbo[writeIdx]
        // ============================================================
        val pMode = particleMode.coerceIn(0, 2)
        if (particleProgram != 0 && pMode > 0) {
            val activeCount = if (pMode == 2) maxParticles else 240
            stepAndDrawParticles(realDt, effParticleBass, mid, treble, effParticleBeat, tx, ty, vis3dMode, activePreset, spd, cMode, beatHue, activeCount)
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
            cfg.colorTransform.toFloat(),
            cfg.motionFxMode.toFloat(),
            cfg.spectrumOverlay.toFloat(),
            cfg.waveformOverlay.toFloat()
        )
        GLES20.glUniform4f(
            cpFx2Loc,
            cfg.energyOverlay.toFloat(),
            cfg.patternOverlay.toFloat(),
            cfg.glowMode.toFloat(),
            cfg.prismLensMode.toFloat()
        )
        GLES20.glUniform4f(
            cpFx3Loc,
            cfg.retroDisplayMode.toFloat(),
            cfg.filmFramingMode.toFloat(),
            beatAmp,
            beatMask.toFloat()
        )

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
        count: Int
    ) {
        val simDt = (dt * (0.70f + speedScale * 0.45f)).coerceIn(0.002f, 0.06f)
        val beatBurst = beat > 0.34f
        var burstsRemaining = if (beatBurst) (10 + (beat * 18f).toInt()).coerceAtMost(28) else 0
        val resScale = (min(fboWidth, fboHeight).toFloat() / 720f).coerceIn(0.55f, 1.6f)

        // Base gravity/drift force per preset or custom particle physics override
        val physOverride = customConfig.particlePhysics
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
            if (useSwirl) {
                val distSq = x * x + y * y + 0.04f
                val invD = 1f / kotlin.math.sqrt(distSq)
                val swirl = (0.34f + mid * 0.65f) * simDt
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
            GLES20.glDeleteProgram(prog)
            return 0
        }
        return prog
    }

    companion object {
        private const val VERTEX_SHADER = """
            attribute vec2 aPos;
            attribute vec2 aUv;
            varying vec2 vUv;
            void main() {
                vUv = aUv;
                gl_Position = vec4(aPos, 0.0, 1.0);
            }
        """

        private const val FEEDBACK_FRAGMENT_SHADER_PART1 = """
            #ifdef GL_FRAGMENT_PRECISION_HIGH
            precision highp float;
            #else
            precision mediump float;
            #endif

            varying vec2 vUv;
            uniform sampler2D uPrevTex;
            uniform sampler2D uAudioTex;
            uniform float uTime;
            uniform vec2 uRes;
            uniform vec4 uAudio; // x=bass, y=mid, z=treble, w=beat
            uniform float uPreset;
            uniform float uPrevPreset;
            uniform float uBlend;
            uniform vec4 uVisParams; // x=brightness, y=trailLevel, z=colorMode, w=beatHue
            uniform vec4 uTilt3d;    // x=tiltX, y=tiltY, z=is3dMode, w=speedScale
            uniform vec4 uFxA;       // x=symmetry, y=spaceWarp, z=trailMode, w=simulationLayer
            uniform vec4 uBeatFx;    // x=beatAmp, y=beatMask(0..63), z=effBaseBeat, w=effColorBeat

            const float PI = 3.14159265;
            const float TAU = 6.28318530;

            vec3 hsv2rgb(vec3 c) {
                vec4 K = vec4(1.0, 2.0 / 3.0, 1.0 / 3.0, 3.0);
                vec3 p = abs(fract(c.xxx + K.xyz) * 6.0 - K.www);
                return c.z * mix(K.xxx, clamp(p - K.xxx, 0.0, 1.0), c.y);
            }

            vec3 rgb2hsv(vec3 c) {
                vec4 K = vec4(0.0, -1.0 / 3.0, 2.0 / 3.0, -1.0);
                vec4 p = mix(vec4(c.bg, K.wz), vec4(c.gb, K.xy), step(c.b, c.g));
                vec4 q = mix(vec4(p.xyw, c.r), vec4(c.r, p.yzx), step(p.x, c.r));
                float d = q.x - min(q.w, q.y);
                float e = 0.0001;
                return vec3(abs(q.z + (q.w - q.y) / (6.0 * d + e)), d / (q.x + e), q.x);
            }

            // Smooth Reinhard soft shoulder to prevent whiteout while keeping vivid color
            vec3 softClip(vec3 c) {
                c = max(c, vec3(0.0));
                return c / (vec3(1.0) + c * 0.92);
            }

            vec3 applyColorMode(vec3 col, float mode, float beatHue, float beat, float treb) {
                col = max(col, vec3(0.0));
                float lum = dot(col, vec3(0.299, 0.587, 0.114));
                if (mode < 0.5) {
                    // 0: RAINBOW — signature palette + smooth music/beat hue drift
                    vec3 hsv = rgb2hsv(col);
                    hsv.x = fract(hsv.x + beatHue * 0.42 + treb * 0.04);
                    hsv.y = clamp(hsv.y * 1.04, 0.0, 1.0);
                    return hsv2rgb(hsv);
                } else if (mode < 1.5) {
                    // 1: BEAT SHIFT — energetic beat-triggered palette rotation
                    vec3 hsv = rgb2hsv(col);
                    hsv.x = fract(hsv.x + beatHue * 1.25 + clamp(beat, 0.0, 1.0) * 0.14);
                    hsv.y = clamp(hsv.y * 1.08, 0.0, 1.0);
                    return hsv2rgb(hsv);
                } else if (mode < 2.5) {
                    // 2: CYBER — neon cyan, electric violet, hot magenta
                    float phase = clamp(lum * 1.12 + clamp(beat, 0.0, 1.0) * 0.15, 0.0, 1.0);
                    vec3 cA = vec3(0.04, 0.85, 0.98);
                    vec3 cB = vec3(0.95, 0.14, 0.74);
                    vec3 cC = vec3(0.58, 0.92, 1.0);
                    vec3 pal = mix(cA, cB, smoothstep(0.08, 0.65, phase));
                    pal = mix(pal, cC, smoothstep(0.70, 1.0, phase));
                    return pal * lum * 1.08;
                } else if (mode < 3.5) {
                    // 3: FIRE — deep crimson, ember orange, solar gold
                    float phase = clamp(lum * 1.20 + clamp(beat, 0.0, 1.0) * 0.10, 0.0, 1.0);
                    vec3 cA = vec3(0.92, 0.10, 0.03);
                    vec3 cB = vec3(1.0, 0.48, 0.05);
                    vec3 cC = vec3(1.0, 0.90, 0.34);
                    vec3 pal = mix(cA, cB, smoothstep(0.05, 0.55, phase));
                    pal = mix(pal, cC, smoothstep(0.58, 0.98, phase));
                    return pal * lum * 1.08;
                } else if (mode < 4.5) {
                    // 4: PHOSPHOR — classic CRT emerald green & mint highlight
                    float phase = clamp(lum * 1.15, 0.0, 1.0);
                    vec3 pal = mix(vec3(0.0, 0.86, 0.28), vec3(0.52, 0.98, 0.74), smoothstep(0.45, 0.98, phase));
                    return pal * lum * 1.10;
                } else if (mode < 5.5) {
                    // 5: VAPORWAVE — sunset pink, soft lavender, mint teal
                    float phase = clamp(lum * 1.15 + clamp(beat, 0.0, 1.0) * 0.10, 0.0, 1.0);
                    vec3 pal = mix(vec3(0.08, 0.88, 0.80), vec3(0.98, 0.32, 0.70), smoothstep(0.15, 0.75, phase));
                    return pal * lum * 1.08;
                } else if (mode < 6.5) {
                    // 6: ARCTIC ICE — deep glacier blue to crystalline cyan
                    float phase = clamp(lum * 1.15, 0.0, 1.0);
                    vec3 pal = mix(vec3(0.06, 0.40, 0.95), vec3(0.68, 0.94, 1.0), smoothstep(0.20, 0.95, phase));
                    return pal * lum * 1.08;
                } else if (mode < 7.5) {
                    // 7: RETRO AMBER — classic monochrome amber CRT
                    float phase = clamp(lum * 1.15, 0.0, 1.0);
                    vec3 pal = mix(vec3(0.90, 0.42, 0.02), vec3(1.0, 0.82, 0.36), smoothstep(0.35, 0.98, phase));
                    return pal * lum * 1.10;
                } else if (mode < 8.5) {
                    // 8: THERMAL IR — indigo -> magenta -> orange -> gold
                    float phase = clamp(lum * 1.12 + clamp(beat, 0.0, 1.0) * 0.08, 0.0, 1.0);
                    vec3 pal = mix(vec3(0.18, 0.05, 0.62), vec3(0.92, 0.12, 0.46), smoothstep(0.05, 0.45, phase));
                    pal = mix(pal, vec3(1.0, 0.88, 0.24), smoothstep(0.45, 0.92, phase));
                    return pal * lum * 1.10;
                } else {
                    // 9: MONO SILVER — crisp high-contrast platinum monochrome
                    return vec3(lum * 1.04, lum * 1.06, lum * 1.10);
                }
            }

            vec2 applySymmetryCoord(vec2 p, float symMode) {
                if (symMode < 0.5) return p;
                if (symMode < 1.5) return vec2(abs(p.x), p.y);
                if (symMode < 2.5) return vec2(p.x, abs(p.y));
                if (symMode < 3.5) return abs(p);
                float folds = (symMode < 4.5) ? 6.0 : ((symMode < 5.5) ? 8.0 : 12.0);
                float r = length(p);
                float a = atan(p.y, p.x + 0.0001);
                float seg = 6.2831853 / folds;
                a = mod(a + 6.2831853, seg);
                a = abs(a - seg * 0.5);
                return vec2(cos(a), sin(a)) * r;
            }

            vec3 renderSimulationLayer(float simMode, vec2 p, float t, vec4 audio, vec2 tilt) {
                if (simMode < 0.5) return vec3(0.0);
                float bass = audio.x;
                float mid = audio.y;
                float treb = audio.z;
                float beat = audio.w;
                if (simMode < 1.5) {
                    float m = 2.0 + floor(bass * 4.0 + 0.5);
                    float n = 3.0 + floor(mid * 5.0 + 0.5) + 0.5 * sin(t * 0.6);
                    vec2 q = p * 1.45 + tilt * 0.25;
                    float ch = cos(m * 3.14159 * q.x) * cos(n * 3.14159 * q.y) - cos(n * 3.14159 * q.x) * cos(m * 3.14159 * q.y);
                    float line = exp(-abs(ch) * (10.0 - beat * 2.5));
                    vec3 c = hsv2rgb(vec3(fract(0.55 + mid * 0.35 + t * 0.04), 0.85, 0.92));
                    return c * line * (0.55 + beat * 0.30);
                } else if (simMode < 2.5) {
                    vec2 c1 = vec2(sin(t * 0.6) * 0.45, cos(t * 0.5) * 0.35) + tilt * 0.2;
                    vec2 c2 = vec2(cos(t * 0.7) * 0.48, -sin(t * 0.45) * 0.40);
                    vec2 c3 = vec2(0.0, 0.0);
                    float w1 = sin(length(p - c1) * (18.0 + bass * 10.0) - t * 6.0);
                    float w2 = sin(length(p - c2) * (22.0 + mid * 10.0) - t * 5.2);
                    float w3 = sin(length(p - c3) * (26.0 + treb * 12.0) - t * 7.5);
                    float sum = (w1 + w2 + w3) / 3.0;
                    float crest = pow(max(sum * 0.5 + 0.5, 0.0001), 4.0);
                    vec3 c = hsv2rgb(vec3(fract(0.52 + sum * 0.18 + t * 0.03), 0.88, 0.92));
                    return c * crest * (0.50 + bass * 0.35);
                } else if (simMode < 3.5) {
                    vec2 q = p * 2.1 + tilt * 0.45;
                    for (int i = 0; i < 3; i++) {
                        float fi = float(i) + 1.0;
                        q += vec2(sin(q.y * 1.9 + t * 0.8 * fi + bass * 2.0), cos(q.x * 1.9 - t * 0.7 * fi + mid * 2.0)) * 0.32;
                    }
                    float bands = 0.5 + 0.5 * sin(q.x * 3.0 + q.y * 2.4 + t);
                    vec3 c = hsv2rgb(vec3(fract(bands * 0.55 + t * 0.05 + beat * 0.1), 0.90, 0.88));
                    return c * smoothstep(0.30, 0.92, bands) * (0.48 + bass * 0.35);
                } else if (simMode < 4.5) {
                    float r = length(p);
                    float a = atan(p.y, p.x + 0.0001);
                    float spikes = sin(a * 12.0 + t * 1.8) * cos(r * 14.0 - t * 3.5 - bass * 5.0);
                    float h = spikes * (0.35 + bass * 0.55);
                    float rim = smoothstep(0.15, 0.85, abs(h));
                    float spec = pow(max(0.5 + 0.5 * sin(a * 6.0 + tilt.x * 4.0 + h * 5.0), 0.0001), 8.0);
                    vec3 metal = vec3(0.14, 0.18, 0.24) * rim + vec3(0.70, 0.84, 0.98) * spec * (0.48 + beat * 0.40);
                    return metal * exp(-r * 0.75);
                } else {
                    vec2 q = p * 5.5;
                    float f1 = sin(q.x + sin(q.y * 1.4 + t * 0.7) * 2.2) * cos(q.y + cos(q.x * 1.3 - t * 0.6) * 2.2);
                    float f2 = sin((q.x + q.y) * 0.9 - t * 0.9 + bass * 3.0);
                    float pat = smoothstep(-0.08, 0.08, f1 + f2 * 0.35);
                    float edge = exp(-abs(f1 + f2 * 0.35) * 14.0);
                    vec3 c = hsv2rgb(vec3(fract(0.82 + pat * 0.28 + t * 0.03), 0.88, 0.88));
                    return c * (edge * 0.65 + pat * 0.20) * (0.48 + mid * 0.38);
                }
            }

            float specAt(float x) {
                return texture2D(uAudioTex, vec2(clamp(x, 0.0, 1.0), 0.5)).r;
            }

            float waveLAt(float x) {
                return texture2D(uAudioTex, vec2(clamp(x, 0.0, 1.0), 0.5)).g * 2.0 - 1.0;
            }

            float waveRAt(float x) {
                return texture2D(uAudioTex, vec2(clamp(x, 0.0, 1.0), 0.5)).b * 2.0 - 1.0;
            }

            float waveAt(float x) {
                return texture2D(uAudioTex, vec2(clamp(x, 0.0, 1.0), 0.5)).a * 2.0 - 1.0;
            }

            vec2 rot2d(vec2 p, float a) {
                float c = cos(a);
                float s = sin(a);
                return vec2(p.x * c - p.y * s, p.x * s + p.y * c);
            }

            float hash21(vec2 p) {
                p = fract(p * vec2(123.34, 456.21));
                p += dot(p, p + 45.32);
                return fract(p.x * p.y);
            }

            float noise2d(vec2 p) {
                vec2 i = floor(p);
                vec2 f = fract(p);
                f = f * f * (3.0 - 2.0 * f);
                float a = hash21(i);
                float b = hash21(i + vec2(1.0, 0.0));
                float c = hash21(i + vec2(0.0, 1.0));
                float d = hash21(i + vec2(1.0, 1.0));
                return mix(mix(a, b, f.x), mix(c, d, f.x), f.y);
            }

            float fbmFog(vec2 p, float t) {
                float v = 0.0;
                float amp = 0.52;
                vec2 q = p;
                for (int i = 0; i < 3; i++) {
                    v += amp * noise2d(q + vec2(t * 0.22, -t * 0.14));
                    q = rot2d(q * 2.05, 0.45) + vec2(1.7, 2.3);
                    amp *= 0.5;
                }
                return v;
            }

            // Distance to continuous 2D line segment (eliminates dotted/broken laser or scope chains)
            float sdSegment(vec2 p, vec2 a, vec2 b) {
                vec2 pa = p - a;
                vec2 ba = b - a;
                float h = clamp(dot(pa, ba) / max(dot(ba, ba), 0.00001), 0.0, 1.0);
                return length(pa - ba * h);
            }

            // Signed distance to regular N-sided polygon of radius r
            float sdPolygon(vec2 p, float r, float sides) {
                float a = atan(p.y, p.x) + PI;
                float seg = TAU / sides;
                float d = cos(floor(0.5 + a / seg) * seg - a) * length(p);
                return d - r;
            }

            // Signed distance to a diamond / rhombus
            float sdDiamond(vec2 p, vec2 b) {
                vec2 q = abs(p);
                return (q.x / b.x + q.y / b.y - 1.0) * min(b.x, b.y) * 0.7;
            }

            // Crisp, controlled feedback warp UV & decay (.xy = uv, .z = decay)
            vec3 warpForPreset(float pid, vec2 uv, vec2 p, float t, vec4 a) {
                vec2 c = uv - 0.5;
                float r = length(p);

                if (pid < 0.5) {
                    // 0: HYPER TUNNEL — receding radial pull into vanishing point
                    float zoom = 0.980 - a.x * 0.008 - a.w * 0.005;
                    float twist = 0.004 * sin(t * 0.55) + a.y * 0.003;
                    vec2 w = rot2d(c * zoom, twist);
                    return vec3(w + 0.5, 0.78);
                } else if (pid < 1.5) {
                    // 1: LIQUID PLASMA — gentle organic curl drift
                    vec2 flow = vec2(sin(uv.y * 9.0 + t * 0.8), cos(uv.x * 9.0 - t * 0.7)) * 0.0022;
                    vec2 w = rot2d(c * 0.995, 0.002 * cos(t * 0.5)) + flow;
                    return vec3(w + 0.5, 0.74);
                } else if (pid < 2.5) {
                    // 2: WARP STARFIELD — spiraling hyperspace streak pull
                    float zoom = 0.976 - a.x * 0.008 - a.w * 0.006;
                    float slipTwist = 0.008 + 0.006 / (r + 0.35);
                    vec2 w = rot2d(c * zoom, slipTwist);
                    return vec3(w + 0.5, 0.78);
                } else if (pid < 3.5) {
                    // 3: INFERNO EQ — upward turbulent advection matching real rising flames
                    float turbX = sin(uv.y * 28.0 - t * 7.2 + uv.x * 16.0) * (0.0032 + a.x * 0.0022);
                    float riseY = 0.009 + a.x * 0.005;
                    return vec3(uv.x + turbX, uv.y - riseY, 0.54);
                } else if (pid < 4.5) {
                    // 4: KALEIDOSCOPE — crisp slow geometric rotation
                    float zoom = 0.992 - a.x * 0.004;
                    vec2 w = rot2d(c * zoom, 0.004 + a.z * 0.003);
                    return vec3(w + 0.5, 0.74);
                } else if (pid < 5.5) {
                    // 5: SYNTHWAVE GRID — crisp low-persistence CRT
                    return vec3(uv.x, uv.y - 0.001, 0.56);
                } else if (pid < 6.5) {
                    // 6: BIO HELIX — clean subtle phosphor halo
                    return vec3(c * 0.994 + 0.5, 0.72);
                } else if (pid < 7.5) {
                    // 7: VORTEX SPIRAL — smooth spiral pull
                    float zoom = 0.989 - a.x * 0.005;
                    float swirl = 0.008 + a.y * 0.005 + 0.003 / (r + 0.35);
                    vec2 w = rot2d(c * zoom, swirl);
                    return vec3(w + 0.5, 0.78);
                } else if (pid < 8.5) {
                    // 8: SOLAR CORONA — calm radial flare drift
                    float blast = 0.989 - a.x * 0.005 - a.w * 0.004;
                    return vec3(rot2d(c * blast, 0.002) + 0.5, 0.72);
                } else if (pid < 9.5) {
                    // 9: LASER MATRIX — clean crisp air persistence so beams stay razor sharp
                    return vec3(uv, 0.52);
                } else if (pid < 10.5) {
                    // 10: STEREO SCOPE — authentic crisp CRT phosphor persistence
                    return vec3(c * 0.997 + 0.5, 0.78);
                } else if (pid < 11.5) {
                    // 11: CYBER RAIN — crisp gentle downward rain trail
                    float drip = 0.0045 + a.z * 0.0025;
                    return vec3(uv.x, uv.y + drip, 0.76);
                } else if (pid < 12.5) {
                    // 12: COSMIC NEBULA — gentle gravitational swirl
                    float zoom = 0.993 - a.x * 0.004;
                    float swirl = 0.003 + a.y * 0.003 + 0.0015 / (r + 0.45);
                    return vec3(rot2d(c * zoom, swirl) + 0.5, 0.74);
                } else if (pid < 13.5) {
                    // 13: ACID TRIP — melting psychedelic liquid warp
                    vec2 melt = vec2(
                        sin(uv.y * 14.0 + t * 1.4 + a.x * 1.8),
                        cos(uv.x * 14.0 - t * 1.2 + a.y * 1.8)
                    ) * (0.0038 + a.w * 0.0028);
                    vec2 w = rot2d(c * (0.991 - a.x * 0.004), 0.006 * sin(t * 0.6)) + melt;
                    return vec3(w + 0.5, 0.76);
                } else if (pid < 14.5) {
                    // 14: OCEAN WAVES — low persistence so crests and foam stay razor crisp
                    float swellX = sin(uv.y * 14.0 - t * 1.5) * (0.0018 + a.x * 0.0015);
                    return vec3(uv.x + swellX, uv.y - 0.001, 0.40);
                } else if (pid < 15.5) {
                    // 15: CLOUD ISLAND — crisp 3D anime rotating island
                    return vec3(uv, 0.18);
                } else if (pid < 16.5) {
                    // 16: AURORA FJORD — gentle upward shimmering curtain lift
                    float shimmer = sin(uv.x * 14.0 + t * 1.0) * 0.0014;
                    return vec3(uv.x + shimmer, uv.y + 0.0025 + a.z * 0.0015, 0.58);
                } else {
                    // 17: FRACTAL LOTUS — breathing sacred-geometry expansion
                    float breathe = 0.992 - a.x * 0.005 - a.w * 0.003;
                    return vec3(rot2d(c * breathe, 0.004 * cos(t * 0.45)) + 0.5, 0.74);
                }
            }

            // === 15: ANIME 3D FLOATING CLOUD ISLAND HELPERS ===
            float ciCoastRad(vec2 xz) {
                float a = atan(xz.y, xz.x);
                return 1.18
                    + 0.14 * sin(a * 3.0 + 0.55)
                    + 0.085 * cos(a * 5.0 - 1.15)
                    + 0.042 * sin(a * 7.0 + 0.35);
            }

            float ciAngleDiff(float a, float b) {
                return abs(mod(a - b + PI, TAU) - PI);
            }

            vec2 ciWaterMask(vec2 xz, float r, float rad) {
                float lakeD = length(xz - vec2(-0.04, 0.12)) - 0.27;
                float lakeM = smoothstep(0.055, -0.025, lakeD);
                float a = atan(xz.y, xz.x);
                float meander = 0.11 * sin(r * 5.2 + 0.4);
                float d1 = ciAngleDiff(a + meander, 0.45);
                float d2 = ciAngleDiff(a - meander * 0.8, 2.55);
                float d3 = ciAngleDiff(a + meander * 0.9, -1.58);
                float minAng = min(d1, min(d2, d3));
                float arcDist = minAng * max(r, 0.18);
                float riverW = 0.065 + 0.025 * smoothstep(0.3, 1.1, r);
                float riverM = smoothstep(riverW + 0.025, riverW - 0.015, arcDist)
                             * smoothstep(0.16, 0.30, r)
                             * smoothstep(rad + 0.04, rad - 0.03, r);
                return vec2(max(lakeM, riverM), riverM);
            }

            vec4 ciTopSurface(vec2 xz, float r, float rad) {
                float rn = clamp(r / max(rad, 0.001), 0.0, 1.5);
                float edgeFade = smoothstep(1.04, 0.72, rn);

                float meadow = 0.10 + 0.075 * noise2d(xz * 2.4 + vec2(1.3, 2.7))
                             + 0.035 * noise2d(xz * 5.6 - vec2(0.8, 1.1));

                vec2 m1 = xz - vec2(-0.24, -0.34);
                float d1 = length(m1);
                float ridge1 = 0.09 * abs(sin(atan(m1.y, m1.x) * 4.0 + d1 * 5.0));
                float peak1 = 0.74 * exp(-d1 * d1 * 4.4) * (1.0 + ridge1);

                vec2 m2 = xz - vec2(0.42, -0.26);
                float d2 = length(m2);
                float peak2 = 0.48 * exp(-d2 * d2 * 6.2) * (1.0 + 0.08 * sin(atan(m2.y, m2.x) * 3.0));

                vec2 m3 = xz - vec2(0.48, 0.38);
                float peak3 = 0.24 * exp(-dot(m3, m3) * 7.0);

                float crag = 0.055 * noise2d(xz * 8.5) * smoothstep(0.18, 0.55, peak1 + peak2);
                float mtnH = (peak1 + peak2 + peak3 + crag) * edgeFade;

                float baseH = meadow * edgeFade + mtnH;

                vec2 wm = ciWaterMask(xz, r, rad);
                float waterMask = wm.x * smoothstep(0.30, 0.14, mtnH);
                float waterY = 0.085;
                baseH = mix(baseH, waterY, waterMask);

                float forestZone = smoothstep(0.09, 0.15, baseH)
                                 * smoothstep(0.37, 0.22, baseH)
                                 * smoothstep(0.92, 0.74, rn)
                                 * (1.0 - waterMask);
                float canopy = noise2d(xz * 10.5 + vec2(3.1, 1.7)) * 0.65
                             + noise2d(xz * 22.0 - vec2(2.4, 4.2)) * 0.35;
                float treeMask = smoothstep(0.46, 0.64, canopy) * forestZone;
                float treeBump = treeMask * (0.055 + 0.040 * noise2d(xz * 30.0));

                return vec4(baseH + treeBump, waterMask, treeMask, mtnH);
            }

            vec2 ciIslandMap(vec3 q, float t, float bass) {
                float r = length(q.xz);
                float rad = ciCoastRad(q.xz);
                float rn = r / max(rad, 0.001);

                vec4 surf = ciTopSurface(q.xz, r, rad);
                float topY = surf.x;

                float cone = pow(max(0.0, 1.0 - rn * rn), 0.76);
                float strata = 0.045 * sin(q.y * 16.0 + noise2d(q.xz * 4.5) * 3.0);
                float rockCrag = 0.11 * noise2d(q.xz * 3.8 + vec2(0.7, 2.1))
                               + 0.055 * noise2d(q.xz * 9.0);
                float botY = -1.16 * cone - 0.12 * exp(-r * r * 5.0) + (rockCrag + strata) * smoothstep(0.05, 0.4, rn);

                float dSide = (r - rad) * 0.78;
                float dTop = (q.y - topY) * 0.62;
                float dBot = (botY - q.y) * 0.65;
                float dIsland = max(dSide, max(dTop, dBot));

                vec3 sp = q - vec3(0.16, 0.24, 0.06);
                float dSpire = max(length(sp.xz) - (0.042 - clamp(sp.y, 0.0, 0.24) * 0.14), abs(sp.y - 0.11) - 0.13);

                vec2 res = vec2(dIsland, 0.0);
                if (dSpire < res.x) {
                    res = vec2(dSpire, 2.0);
                }

                for (int k = 0; k < 3; k++) {
                    float fk = float(k);
                    float ang = fk * 2.12 + t * (0.14 + fk * 0.03);
                    float orbitR = 1.56 + fk * 0.16;
                    float oy = -0.18 - fk * 0.16 + sin(t * 1.1 + fk * 2.3) * 0.07 + bass * 0.025;
                    vec3 rp = q - vec3(cos(ang) * orbitR, oy, sin(ang) * orbitR);
                    float sz = 0.14 - fk * 0.022;
                    vec3 sr = rp / vec3(1.15, 0.95, 1.0);
                    float dRock = (length(sr) - sz + 0.025 * sin(rp.x * 18.0) * cos(rp.z * 18.0)) * 0.85;
                    if (dRock < res.x) {
                        res = vec2(dRock, 1.0);
                    }
                }
                return res;
            }

            vec3 ciCalcNormal(vec3 q, float t, float bass) {
                vec2 e = vec2(0.012, -0.012);
                return normalize(
                    e.xyy * ciIslandMap(q + e.xyy, t, bass).x +
                    e.yyx * ciIslandMap(q + e.yyx, t, bass).x +
                    e.yxy * ciIslandMap(q + e.yxy, t, bass).x +
                    e.xxx * ciIslandMap(q + e.xxx, t, bass).x
                );
            }

            vec3 ciRenderCloudIsland(vec2 p, float t, float bass, float mid, float treb, float beat, vec4 tilt) {
                float camAng = t * 0.21 + tilt.x * 1.35;
                float camPitch = clamp(0.56 - tilt.y * 0.34, 0.24, 0.92);
                float camDist = 3.55 - bass * 0.10;
                float bob = sin(t * 0.85) * 0.042 + bass * 0.022;

                vec3 ro = vec3(
                    sin(camAng) * cos(camPitch),
                    sin(camPitch),
                    cos(camAng) * cos(camPitch)
                ) * camDist;
                vec3 ta = vec3(0.0, 0.04 + bob, 0.0);
                vec3 cw = normalize(ta - ro);
                vec3 cu = normalize(cross(cw, vec3(0.0, 1.0, 0.0)));
                vec3 cv = cross(cu, cw);
                vec3 rd = normalize(p.x * cu + p.y * cv + 1.48 * cw);

                // Warm golden-hour tropical sky dome (controlled brightness to prevent whiteout)
                vec3 sunDir = normalize(vec3(0.68, 0.44, -0.58));
                float skyH = clamp(rd.y * 0.88 + 0.26, 0.0, 1.0);
                vec3 zenithCol = vec3(0.05, 0.20, 0.56) + vec3(0.02, 0.04, 0.08) * mid;
                vec3 midSkyCol = vec3(0.16, 0.48, 0.82);
                vec3 horizCol = vec3(0.86, 0.62, 0.44);
                vec3 sky = mix(horizCol, midSkyCol, smoothstep(0.02, 0.42, skyH));
                sky = mix(sky, zenithCol, smoothstep(0.38, 0.96, skyH));

                // Sun disc + soft golden halo (exposure-clamped)
                float sunAmt = max(dot(rd, sunDir), 0.0);
                sky += vec3(0.95, 0.72, 0.42) * pow(sunAmt, 8.0) * 0.28;
                sky += vec3(1.0, 0.92, 0.74) * pow(sunAmt, 110.0) * 0.62;

                if (rd.y > 0.02) {
                    vec2 skyUv = rd.xz / (rd.y + 0.22);
                    float cirrus = fbmFog(skyUv * 1.2 + vec2(t * 0.04, 0.0), t * 0.12);
                    float cBand = smoothstep(0.54, 0.82, cirrus) * smoothstep(0.02, 0.25, rd.y) * smoothstep(0.88, 0.32, rd.y);
                    sky = mix(sky, vec3(0.92, 0.88, 0.84), cBand * 0.36);
                }

                // Surrounding sunlit turquoise-cobalt ocean & cumulus cloud ring below the island
                vec3 col = sky;
                if (rd.y < 0.08) {
                    float planeT = (-1.15 - ro.y) / min(rd.y, -0.025);
                    if (planeT > 0.0 && planeT < 35.0) {
                        vec3 cp = ro + rd * planeT;
                        vec2 cuv = cp.xz * 0.26 + vec2(t * 0.06, -t * 0.03);
                        float c1 = fbmFog(cuv, t * 0.15);
                        float c2 = fbmFog(cuv * 2.1 + vec2(3.7, -1.9), t * 0.20);
                        float puffs = clamp(c1 * 0.70 + c2 * 0.40, 0.0, 1.0);
                        float cloudShade = smoothstep(0.32, 0.80, puffs);
                        vec3 seaBase = mix(vec3(0.04, 0.24, 0.46), vec3(0.08, 0.44, 0.64), 0.5 + 0.5 * sin(cp.x * 2.2 - t * 1.1 + cp.z * 1.5));
                        vec3 cShadow = vec3(0.30, 0.40, 0.62);
                        vec3 cLit = vec3(0.88, 0.86, 0.84);
                        vec3 cGold = vec3(0.95, 0.76, 0.54) * pow(sunAmt, 4.0) * 0.30;
                        vec3 cloudCol = mix(cShadow, cLit, cloudShade) + cGold;
                        vec3 surfaceBelow = mix(seaBase, cloudCol, smoothstep(0.28, 0.62, puffs) * 0.78);
                        // Sun reflection shimmer on the water below
                        surfaceBelow += vec3(0.98, 0.82, 0.56) * pow(sunAmt, 14.0) * (0.35 + treb * 0.20);
                        float distFog = exp(-planeT * 0.065);
                        float horizonBlend = smoothstep(0.08, -0.09, rd.y);
                        col = mix(col, mix(horizCol * 0.90, surfaceBelow, distFog), horizonBlend * 0.92);
                    }
                }

                vec3 oc = ro - vec3(0.0, bob, 0.0);
                float bProj = dot(oc, rd);
                float cSphere = dot(oc, oc) - 2.35 * 2.35;
                float disc = bProj * bProj - cSphere;

                float hitT = 100.0;
                float hitId = -1.0;
                vec3 hitPos = vec3(0.0);

                if (disc > 0.0) {
                    float tStart = max(0.2, -bProj - sqrt(disc));
                    float tEnd = min(9.0, -bProj + sqrt(disc));
                    float tm = tStart;
                    for (int i = 0; i < 40; i++) {
                        vec3 pos = ro + rd * tm;
                        vec3 q = pos - vec3(0.0, bob, 0.0);
                        vec2 h = ciIslandMap(q, t, bass);
                        if (h.x < 0.008) {
                            hitT = tm;
                            hitId = h.y;
                            hitPos = q;
                            break;
                        }
                        tm += max(h.x * 0.78, 0.025);
                        if (tm > tEnd) break;
                    }
                }

                if (hitId >= 0.0) {
                    vec3 n = ciCalcNormal(hitPos, t, bass);
                    float ndl = dot(n, sunDir);
                    float cel = smoothstep(-0.08, 0.14, ndl) * 0.75 + smoothstep(0.45, 0.68, ndl) * 0.25;
                    float rim = pow(clamp(1.0 - max(dot(n, -rd), 0.0), 0.0, 1.0), 3.0);

                    vec3 matCol = vec3(0.42, 0.34, 0.30);
                    if (hitId < 0.5) {
                        float r = length(hitPos.xz);
                        float rad = ciCoastRad(hitPos.xz);
                        float rn = r / max(rad, 0.001);
                        vec4 surf = ciTopSurface(hitPos.xz, r, rad);
                        float waterMask = surf.y;
                        float treeMask = surf.z;
                        float mtnH = surf.w;

                        float strataBand = 0.5 + 0.5 * sin(hitPos.y * 22.0 + noise2d(hitPos.xz * 5.0) * 2.5);
                        vec3 cliffLit = mix(vec3(0.50, 0.38, 0.30), vec3(0.36, 0.28, 0.32), strataBand);
                        vec3 cliffDark = vec3(0.20, 0.17, 0.30);

                        float upMask = smoothstep(0.32, 0.64, n.y) * smoothstep(-0.02, 0.08, hitPos.y);
                        vec3 grassCol = mix(vec3(0.14, 0.56, 0.26), vec3(0.36, 0.74, 0.30), noise2d(hitPos.xz * 4.2));

                        // Warm sandy coastal rim around outer plateau edge
                        float sandMask = smoothstep(0.76, 0.96, rn) * smoothstep(0.22, 0.08, mtnH) * (1.0 - waterMask);
                        vec3 sandCol = vec3(0.84, 0.72, 0.48);

                        float sakura = smoothstep(0.62, 0.76, noise2d(hitPos.xz * 3.1 + vec2(5.2, -2.1)));
                        vec3 pineCol = mix(vec3(0.06, 0.38, 0.20), vec3(0.18, 0.58, 0.28), cel);
                        vec3 sakuraCol = mix(vec3(0.86, 0.46, 0.62), vec3(0.95, 0.72, 0.80), cel);
                        vec3 treeCol = mix(pineCol, sakuraCol, sakura * 0.60);

                        float rockSlope = smoothstep(0.24, 0.44, mtnH);
                        vec3 mtnRock = mix(vec3(0.30, 0.32, 0.42), vec3(0.46, 0.44, 0.52), strataBand);
                        float snowMask = smoothstep(0.44, 0.56, hitPos.y + n.y * 0.08);
                        vec3 snowCol = mix(vec3(0.68, 0.78, 0.90), vec3(0.90, 0.89, 0.87), cel);

                        vec3 topMat = mix(grassCol, sandCol, sandMask * 0.85);
                        topMat = mix(topMat, treeCol, treeMask);
                        topMat = mix(topMat, mtnRock, rockSlope * (1.0 - treeMask * 0.7));
                        topMat = mix(topMat, snowCol, snowMask);

                        if (waterMask > 0.05) {
                            float ripple = 0.5 + 0.5 * sin(r * 28.0 - t * 6.5 + noise2d(hitPos.xz * 12.0) * 3.0);
                            vec3 waterCol = mix(vec3(0.05, 0.46, 0.70), vec3(0.26, 0.80, 0.90), ripple * 0.55 + 0.30);
                            vec3 refl = reflect(rd, normalize(n + vec3(ripple * 0.06, 0.0, 0.0)));
                            float spec = pow(max(dot(refl, sunDir), 0.0), 32.0);
                            waterCol += vec3(0.98, 0.88, 0.72) * spec * (0.55 + treb * 0.25);
                            float bankFoam = smoothstep(0.15, 0.45, waterMask) * smoothstep(0.85, 0.45, waterMask);
                            waterCol = mix(waterCol, vec3(0.86, 0.94, 0.96), bankFoam * 0.40);
                            topMat = mix(topMat, waterCol, smoothstep(0.15, 0.55, waterMask));
                        }

                        vec3 cliffMat = mix(cliffDark, cliffLit, cel);
                        vec3 litTop = topMat * mix(vec3(0.45, 0.54, 0.76), vec3(0.96, 0.90, 0.82), cel);
                        matCol = mix(cliffMat, litTop, upMask);
                        matCol += vec3(0.95, 0.78, 0.54) * rim * 0.24 * smoothstep(-0.2, 0.5, ndl);
                        matCol += vec3(0.30, 0.42, 0.64) * smoothstep(0.0, -0.7, n.y) * 0.22;
                    } else if (hitId < 1.5) {
                        float moss = smoothstep(0.45, 0.72, n.y);
                        vec3 rock = mix(vec3(0.22, 0.18, 0.32), vec3(0.50, 0.38, 0.32), cel);
                        vec3 cap = mix(vec3(0.12, 0.48, 0.26), vec3(0.38, 0.76, 0.34), cel);
                        matCol = mix(rock, cap, moss) + vec3(0.95, 0.80, 0.58) * rim * 0.22;
                    } else {
                        matCol = vec3(0.42, 0.84, 0.94) * (0.78 + beat * 0.25 + bass * 0.18)
                               + vec3(0.92, 0.84, 0.64) * rim * 0.38;
                    }

                    float fogAmt = 1.0 - exp(-max(hitT - 2.2, 0.0) * 0.08);
                    col = mix(matCol, mix(midSkyCol, horizCol, 0.55), clamp(fogAmt, 0.0, 0.42));
                }

                for (int w = 0; w < 3; w++) {
                    float wfAng = (w == 0) ? 0.45 : ((w == 1) ? 2.55 : -1.58);
                    vec2 dir2 = vec2(cos(wfAng), sin(wfAng));
                    float radW = ciCoastRad(dir2);
                    vec3 wfTop = vec3(dir2.x * (radW + 0.02), 0.09 + bob, dir2.y * (radW + 0.02));
                    float denom = dot(rd.xz, dir2);
                    if (abs(denom) > 0.05) {
                        float tw = dot(wfTop.xz - ro.xz, dir2) / denom;
                        if (tw > 0.2 && tw < hitT + 0.08) {
                            vec3 wp = ro + rd * tw;
                            vec2 tang = vec2(-dir2.y, dir2.x);
                            float lateral = dot(wp.xz - wfTop.xz, tang);
                            float fallY = wfTop.y - wp.y;
                            if (fallY > -0.04 && fallY < 1.75) {
                                float wfWidth = 0.068 + fallY * 0.028 + 0.012 * sin(fallY * 14.0 - t * 9.0);
                                float wfEdge = smoothstep(wfWidth, wfWidth * 0.15, abs(lateral));
                                float wfFade = smoothstep(-0.04, 0.08, fallY) * smoothstep(1.75, 1.10, fallY);
                                float streak = 0.62 + 0.38 * sin(fallY * 26.0 - t * 14.0 + lateral * 42.0);
                                float sparkle = pow(0.5 + 0.5 * sin(fallY * 45.0 - t * 18.0 + float(w) * 2.0), 3.0);
                                vec3 wfCol = mix(vec3(0.36, 0.78, 0.92), vec3(0.88, 0.95, 0.98), streak * 0.70 + sparkle * 0.24);
                                float mistZone = smoothstep(0.85, 1.45, fallY) * smoothstep(1.75, 1.25, fallY);
                                float mistPuff = exp(-lateral * lateral * 14.0) * mistZone * (0.65 + 0.20 * sin(t * 2.5 + float(w)));
                                col = mix(col, wfCol, wfEdge * wfFade * (0.74 + treb * 0.14));
                                col += vec3(0.84, 0.90, 0.94) * 0.32 * mistPuff;
                            }
                        }
                    }
                }

                for (int b = 0; b < 7; b++) {
                    float fb = float(b);
                    float bAng = t * (0.34 + 0.04 * mod(fb, 3.0)) + fb * 0.92;
                    float bRad = 1.05 + 0.42 * sin(fb * 2.3) + 0.14 * sin(t * 0.6 + fb);
                    float bAlt = 0.58 + bob + 0.24 * cos(fb * 1.7 + t * 0.45);
                    vec3 bPos = vec3(cos(bAng) * bRad, bAlt, sin(bAng) * bRad);

                    vec3 toB = bPos - ro;
                    float tB = dot(toB, rd);
                    if (tB > 0.3 && tB < hitT) {
                        vec3 closest = ro + rd * tB;
                        vec3 diff = closest - bPos;
                        float bx = dot(diff, cu) * 18.0;
                        float by = dot(diff, cv) * 18.0;
                        float flap = sin(t * 8.5 + fb * 2.1) * 0.42;
                        float wingY = abs(bx) * 0.55 - bx * bx * (0.28 - flap * 0.45);
                        float birdDist = length(vec2(max(abs(bx) - 0.85, 0.0), (by - wingY) * 2.4));
                        float birdMask = smoothstep(0.22, 0.05, birdDist) * smoothstep(1.15, 0.25, abs(bx));
                        vec3 birdCol = mix(vec3(0.76, 0.84, 0.92), vec3(0.95, 0.92, 0.84), 0.5 + 0.5 * flap);
                        col = mix(col, birdCol, birdMask * 0.88);
                    }
                }

                return softClip(col);
            }
"""

        private const val FEEDBACK_FRAGMENT_SHADER_PART2 = """
            // Crisp, title-faithful procedural scenes (0..8) with live audio-reactive backgrounds
            vec3 renderPresetA(float pid, vec2 uv, vec2 p, float aspect, float t, vec4 a) {
                float r = length(p);
                float ang = atan(p.y, p.x);
                float angNorm = (ang + PI) / TAU;
                float bass = a.x;
                float mid = a.y;
                float treb = a.z;
                float beat = a.w;

                if (pid < 0.5) {
                    // 0 (#1): HYPER TUNNEL — true receding 3D perspective tunnel with ribbed depth walls & speed streaks
                    float rSafe = max(r, 0.045);
                    float z = 0.62 / rSafe;
                    float travel = t * (2.6 + bass * 1.4) + beat * 0.35;
                    float tunnelZ = z + travel;

                    // Distinct live atmospheric tunnel background (deep indigo to violet horizon glow)
                    vec3 bg = mix(
                        vec3(0.02, 0.015, 0.08),
                        vec3(0.06, 0.03, 0.16) + vec3(0.05, 0.02, 0.08) * bass,
                        exp(-r * 1.65)
                    );
                    vec3 col = bg;

                    // Perspective octagonal ribbed rings rushing past camera
                    float depthFog = smoothstep(0.06, 0.26, r) * smoothstep(2.4, 0.12, r);
                    float ringFrac = abs(fract(tunnelZ * 0.55) - 0.5);
                    float rib = exp(-ringFrac * 26.0);

                    // Longitudinal tunnel wall rails converging sharply to vanishing point
                    float wallAng = fract((ang + sin(t * 0.22) * 0.25) / TAU * 12.0 + tunnelZ * 0.018);
                    float rail = exp(-abs(wallAng - 0.5) * 32.0);

                    // Wall shading gives true cylindrical 3D depth
                    float wallShade = 0.35 + 0.65 * pow(clamp(sin(ang * 6.0 + t * 0.4) * 0.5 + 0.5, 0.0, 1.0), 1.5);
                    float sp = specAt(abs(angNorm * 2.0 - 1.0));
                    vec3 wallHue = hsv2rgb(vec3(fract(0.56 + tunnelZ * 0.04 - t * 0.05 + uVisParams.w * 0.3), 0.90, 0.85));
                    vec3 ribHue = hsv2rgb(vec3(fract(0.84 - tunnelZ * 0.03 + t * 0.04), 0.88, 0.92));

                    col += wallHue * rail * (0.42 + sp * 0.35) * depthFog * wallShade;
                    col += ribHue * rib * (0.68 + bass * 0.30 + beat * 0.22) * depthFog;

                    // Radial speed streaks rushing past the viewer
                    float sCell = floor(angNorm * 24.0);
                    float sH = hash21(vec2(sCell, 3.7));
                    float streakZ = fract(tunnelZ * (0.28 + sH * 0.24) + sH * 5.0);
                    float streakAng = exp(-abs(fract(angNorm * 24.0) - 0.5) * 42.0);
                    float streakMask = smoothstep(0.65, 0.95, streakZ) * smoothstep(0.08, 0.32, r);
                    col += mix(vec3(0.22, 0.90, 1.0), vec3(1.0, 0.36, 0.86), sH) * streakAng * streakMask * (0.55 + treb * 0.30);

                    // Clean dark-rimmed vanishing point focal ring (never whites out!)
                    float vpRing = exp(-abs(r - (0.095 + bass * 0.025)) * 75.0) * (0.65 + beat * 0.25);
                    col += vec3(0.32, 0.92, 1.0) * vpRing;
                    return softClip(col);
                } else if (pid < 1.5) {
                    // 1 (#2): LIQUID PLASMA — rich flowing organic plasma currents + neon isolines over deep twilight abyss
                    vec3 bg = mix(vec3(0.015, 0.025, 0.09), vec3(0.04, 0.10, 0.18), 0.5 + 0.5 * p.y + mid * 0.15);
                    vec2 q = p * (2.6 + bass * 0.45);
                    float v1 = sin(q.x * 1.4 + t * 0.85 + sin(q.y * 1.6 - t * 0.65));
                    float v2 = cos(q.y * 1.5 - t * 0.78 + cos(q.x * 1.3 + t * 0.58));
                    float v3 = sin(length(q) * 2.3 - t * 1.05 + mid * 1.8);
                    float field = (v1 + v2 + v3) * 0.5;
                    float iso = abs(fract(field * 2.6) - 0.5);
                    float line = exp(-iso * 24.0) * (0.58 + treb * 0.30);
                    float glow = smoothstep(0.15, 0.95, 0.5 + 0.5 * sin(field * 3.1));
                    vec3 c1 = hsv2rgb(vec3(fract(field * 0.24 + t * 0.045 + 0.54), 0.90, 0.82));
                    vec3 c2 = hsv2rgb(vec3(fract(field * 0.18 + t * 0.035 + 0.78), 0.86, 0.38));
                    vec3 col = bg + c2 * glow * (0.55 + bass * 0.22) + c1 * line;
                    return softClip(col);
                } else if (pid < 2.5) {
                    // 2 (#3): WARP STARFIELD — deep galactic nebula backdrop + 10-layer parallax warp stars & streaks
                    float dust = fbmFog(rot2d(p, t * 0.03) * 1.8, t * 0.12);
                    vec3 bg = mix(vec3(0.008, 0.012, 0.045), vec3(0.045, 0.025, 0.12), smoothstep(0.30, 0.85, dust));
                    bg += vec3(0.02, 0.06, 0.12) * exp(-abs(p.y + p.x * 0.35) * 2.4) * (0.65 + mid * 0.35);
                    vec3 acc = bg;

                    float logR = log(max(r, 0.025));
                    float sp = specAt(abs(angNorm * 2.0 - 1.0));
                    float slip1 = sin(ang * 5.0 - logR * 10.0 + t * (2.8 + bass * 1.1));
                    float slipRibbon = exp(-abs(slip1) * (12.0 + r * 10.0)) * smoothstep(0.06, 0.25, r) * smoothstep(1.55, 0.35, r);
                    vec3 slipCol = hsv2rgb(vec3(fract(0.56 + logR * 0.10 - t * 0.04), 0.86, 0.62));
                    acc += slipCol * slipRibbon * (0.36 + sp * 0.25);

                    for (int i = 0; i < 10; i++) {
                        float fi = float(i) + 1.0;
                        float sectors = 14.0 + fi * 2.0;
                        float shifted = angNorm * sectors + fi * 2.7;
                        float cellAng = floor(shifted);
                        float h = fract(sin(cellAng * 127.1 + fi * 311.7) * 43758.5453);
                        float h2 = fract(sin(cellAng * 269.5 + fi * 183.3) * 43758.5453);
                        float starR = fract(h + t * (0.22 + h2 * 0.20 + bass * 0.10));
                        float starA = ((cellAng - fi * 2.7) + 0.5) / sectors * TAU - PI + starR * 0.18;
                        vec2 radDir = vec2(cos(starA), sin(starA));
                        vec2 starPos = radDir * starR * 1.38;
                        vec2 rel = p - starPos;

                        float d = length(rel);
                        float sz = 0.005 + starR * 0.010;
                        float twinkle = 0.78 + 0.22 * sin(t * 7.0 + h2 * 28.0);
                        float fadeIn = smoothstep(0.03, 0.22, starR);
                        float pt = exp(-d / sz) * fadeIn * twinkle;

                        float along = dot(rel, radDir);
                        float perp = length(rel - radDir * along);
                        float streakLen = 0.045 + starR * (0.11 + bass * 0.12 + beat * 0.09);
                        float inStreak = smoothstep(-streakLen, 0.0, along) * smoothstep(0.012, -0.002, along);
                        float streak = exp(-perp / (0.0026 + starR * 0.0036)) * inStreak * fadeIn * (0.50 + beat * 0.35);

                        float starHue = fract(0.54 + h2 * 0.34 + t * 0.02);
                        vec3 sCol = hsv2rgb(vec3(starHue, mix(0.22, 0.74, h), 0.90));
                        acc += sCol * (pt * 0.90 + streak * 0.65);
                    }
                    float hudR = 0.11 + bass * 0.05 + sp * 0.03;
                    acc += vec3(0.20, 0.85, 0.98) * exp(-abs(r - hudR) * 115.0) * (0.48 + beat * 0.28);
                    return softClip(acc);
                } else if (pid < 3.5) {
                    // 3 (#4): INFERNO EQ — real layered turbulent flames rising organically from the bottom
                    float fx = uv.x;
                    float fy = uv.y;

                    // Warm dark charcoal-to-ember haze background pulsing gently with bass
                    vec3 bg = mix(
                        vec3(0.11, 0.025, 0.012) * (0.85 + bass * 0.45),
                        vec3(0.018, 0.010, 0.018),
                        smoothstep(0.0, 0.92, fy)
                    );

                    // Audio spectrum smoothly drives flame envelope height across X
                    float sp = specAt(clamp(fx, 0.0, 1.0));
                    float envCenter = 0.22 + sp * 0.56 + bass * 0.16;

                    // Multi-octave upward turbulent advection (real flickering tongues)
                    vec2 adv1 = vec2(fx * 5.8, fy * 4.2 - t * 3.1);
                    vec2 adv2 = vec2(fx * 11.5 + sin(fy * 6.0 - t * 4.5) * 0.45, fy * 7.8 - t * 5.2);
                    float n1 = fbmFog(adv1, t * 0.35);
                    float n2 = fbmFog(adv2, t * 0.55);
                    float sway = (n1 - 0.5) * 0.38 * smoothstep(0.0, 0.65, fy);

                    // Layered organic flame density shape
                    float flameCoreH = envCenter * (0.80 + 0.48 * n1 + 0.28 * n2);
                    float flameBody = clamp((flameCoreH - fy + sway * 0.30) / max(flameCoreH, 0.18), 0.0, 1.0);
                    float density = pow(flameBody, 1.15) * (0.72 + 0.55 * n2);

                    // Wispy upper flickering flame tongues
                    float tongueNoise = fbmFog(vec2(fx * 8.5 + sway, fy * 5.5 - t * 4.8), t * 0.4);
                    float tongues = smoothstep(0.32, 0.78, tongueNoise + (envCenter - fy) * 1.15)
                                  * smoothstep(envCenter + 0.26, envCenter - 0.08, fy)
                                  * smoothstep(0.02, 0.18, fy);
                    float fireTemp = clamp(density * 1.15 + tongues * 0.38, 0.0, 1.0);

                    // Authentic blackbody flame gradient: dark smoke/red -> deep crimson -> bright orange -> yellow-white hot core
                    vec3 smokeCol = vec3(0.14, 0.03, 0.02);
                    vec3 redCol = vec3(0.78, 0.09, 0.015);
                    vec3 orangeCol = vec3(0.98, 0.42, 0.03);
                    vec3 goldCol = vec3(1.0, 0.86, 0.28);
                    vec3 hotCoreCol = vec3(1.0, 0.96, 0.76);

                    vec3 fireCol = mix(smokeCol, redCol, smoothstep(0.08, 0.32, fireTemp));
                    fireCol = mix(fireCol, orangeCol, smoothstep(0.28, 0.58, fireTemp));
                    fireCol = mix(fireCol, goldCol, smoothstep(0.55, 0.82, fireTemp));
                    fireCol = mix(fireCol, hotCoreCol, smoothstep(0.80, 0.98, fireTemp) * smoothstep(0.38, 0.0, fy));

                    float alpha = smoothstep(0.06, 0.34, fireTemp);
                    vec3 col = mix(bg, fireCol, alpha);

                    // Soft dark smoke wisps rising above flame tips
                    float smokeMask = smoothstep(0.42, 0.82, n1) * smoothstep(envCenter - 0.06, envCenter + 0.20, fy) * smoothstep(0.98, envCenter + 0.16, fy);
                    col = mix(col, vec3(0.08, 0.045, 0.04), smokeMask * 0.42);

                    // Rising glowing embers / sparks
                    vec2 eGrid = vec2(fx * 22.0 + sin(t * 2.1 + fy * 8.0) * 0.35, fy * 16.0 - t * 3.8);
                    vec2 eId = floor(eGrid);
                    float eh = hash21(eId);
                    if (eh > 0.86) {
                        vec2 eLocal = fract(eGrid) - 0.5;
                        float ed = length(eLocal);
                        float emberMask = smoothstep(0.18, 0.03, ed) * smoothstep(0.95, 0.15, fy) * (0.45 + treb * 0.45);
                        col += vec3(1.0, 0.72, 0.20) * emberMask * 0.95;
                    }
                    return softClip(col);
                } else if (pid < 4.5) {
                    // 4 (#5): KALEIDOSCOPE — luminous jewel-toned royal-plum/teal backdrop + 8-fold mirror mandala
                    vec3 bg = mix(vec3(0.06, 0.018, 0.12), vec3(0.015, 0.06, 0.10), clamp(r * 0.72 + mid * 0.15, 0.0, 1.0));
                    float folds = 8.0;
                    float spinCenter = sin(t * 0.40) * 1.9;
                    float spinDelayed = sin((t - r * 0.62) * 0.40) * 1.9;
                    vec2 rp = rot2d(p, spinDelayed);
                    float kAng = mod(atan(rp.y, rp.x) + PI, TAU / folds);
                    kAng = abs(kAng - PI / folds);
                    vec2 kp = vec2(cos(kAng), sin(kAng)) * r;

                    float spAng = specAt(clamp(kAng * folds / PI, 0.0, 1.0));
                    float spRad = specAt(clamp(r * 1.05, 0.0, 1.0));
                    float wv = waveAt(clamp(kAng * folds / PI, 0.0, 1.0));
                    vec3 col = bg;

                    vec2 fp = kp * (1.85 + bass * 0.30);
                    float fracGlow = 0.0;
                    float fracFill = 0.0;
                    for (int i = 0; i < 3; i++) {
                        float fi = float(i);
                        fp = abs(fp) - vec2(0.30 + bass * 0.07 + fi * 0.04, 0.22 + mid * 0.06);
                        fp = rot2d(fp, spinCenter * 0.32 + fi * 0.55 + beat * 0.26);
                        fp *= 1.42;
                        float dEdge = abs(sdDiamond(fp, vec2(0.38 + spRad * 0.12, 0.26 + treb * 0.08)));
                        fracGlow += exp(-dEdge * (46.0 + fi * 16.0)) * (0.48 - fi * 0.10);
                        fracFill += smoothstep(0.03, -0.09, sdDiamond(fp, vec2(0.32, 0.22))) * (0.08 - fi * 0.018);
                    }
                    vec3 fractalCol = hsv2rgb(vec3(fract(r * 0.52 + t * 0.065 + kAng * 0.6 + spAng * 0.25), 0.90, 0.84));
                    col += fractalCol * (fracGlow + fracFill) * smoothstep(1.28, 0.12, r);

                    float rayLine = exp(-abs(kp.y) * (115.0 - spRad * 22.0)) * smoothstep(0.07, 0.20, r) * (0.46 + beat * 0.28);
                    col += hsv2rgb(vec3(fract(0.12 + t * 0.055 + r * 0.24), 0.84, 0.90)) * rayLine;

                    float waveMod = spAng * 0.10 + wv * 0.04 + 0.03 * cos(kAng * 8.0);
                    float r1 = 0.24 + bass * 0.05 + waveMod;
                    float r2 = 0.50 + mid * 0.06 + waveMod * 1.1;
                    float r3 = 0.74 + treb * 0.06 + waveMod;
                    col += vec3(0.22, 0.90, 0.96) * exp(-abs(r - r1) * 125.0) * (0.68 + beat * 0.22);
                    col += hsv2rgb(vec3(fract(t * 0.06 + 0.54), 0.88, 0.88)) * exp(-abs(r - r2) * 115.0) * 0.66;
                    col += hsv2rgb(vec3(fract(t * 0.06 + 0.84), 0.88, 0.84)) * exp(-abs(r - r3) * 105.0) * 0.58;
                    return softClip(col);
                } else if (pid < 5.5) {
                    // 5: SYNTHWAVE GRID — sunset twilight sky, twinkling stars, mountain silhouette, sliced sun & neon grid
                    float horizon = 0.50;
                    vec3 col;
                    if (uv.y < horizon) {
                        vec3 groundBg = mix(vec3(0.03, 0.012, 0.08), vec3(0.12, 0.025, 0.18), smoothstep(0.0, horizon, uv.y));
                        float depth = 0.26 / max(horizon - uv.y, 0.01);
                        float gx = (uv.x - 0.5) * depth * aspect;
                        float gz = depth + t * (1.45 + bass * 0.65);
                        float lx = abs(fract(gx * 0.9) - 0.5);
                        float lz = abs(fract(gz * 0.5) - 0.5);
                        float grid = max(exp(-lx * 46.0), exp(-lz * 40.0));
                        float fade = smoothstep(horizon, horizon - 0.16, uv.y);
                        vec3 gridCol = mix(vec3(0.0, 0.88, 0.98), vec3(0.95, 0.16, 0.72), clamp(uv.y * 1.9, 0.0, 1.0));
                        col = groundBg + gridCol * grid * fade * (0.72 + beat * 0.22);
                    } else {
                        float skyT = clamp((uv.y - horizon) / 0.50, 0.0, 1.0);
                        vec3 skyLow = vec3(0.42, 0.10, 0.30) + vec3(0.08, 0.02, 0.06) * bass;
                        vec3 skyMid = vec3(0.14, 0.04, 0.26);
                        vec3 skyTop = vec3(0.02, 0.015, 0.09);
                        col = mix(skyLow, skyMid, smoothstep(0.0, 0.52, skyT));
                        col = mix(col, skyTop, smoothstep(0.45, 1.0, skyT));

                        // Twinkling stars in upper twilight sky
                        vec2 sCell = floor(uv * 34.0);
                        float sh = hash21(sCell);
                        if (sh > 0.93 && skyT > 0.28) {
                            float sd = length(fract(uv * 34.0) - 0.5);
                            col += vec3(0.86, 0.90, 1.0) * exp(-sd * 16.0) * (0.55 + 0.45 * sin(t * 5.0 + sh * 40.0)) * skyT;
                        }

                        vec2 sp = vec2((uv.x - 0.5) * aspect, uv.y - (horizon + 0.17));
                        float sr = length(sp);
                        float sunR = 0.20 + bass * 0.02;
                        float sunMask = smoothstep(sunR + 0.005, sunR - 0.004, sr);
                        float slices = step(0.22, fract((uv.y - horizon) * 28.0 - t * 0.22)) + step(horizon + 0.23, uv.y);
                        vec3 sunCol = mix(vec3(0.95, 0.14, 0.48), vec3(1.0, 0.78, 0.18), clamp((uv.y - horizon) * 3.1, 0.0, 1.0));
                        col = mix(col, sunCol, sunMask * clamp(slices, 0.0, 1.0) * 0.92);
                        col += vec3(0.92, 0.18, 0.52) * exp(-sr * 8.0) * 0.22;
                    }
                    // Mountain silhouette fill + neon FFT wireframe edge
                    float mH = horizon + specAt(abs(uv.x * 2.0 - 1.0)) * 0.18 + 0.025 * abs(sin(uv.x * 14.0));
                    if (uv.y >= horizon && uv.y < mH) {
                        col = mix(col, vec3(0.035, 0.015, 0.09), 0.92);
                    }
                    float hLine = exp(-abs(uv.y - horizon) * 150.0) * 0.65;
                    float mLine = exp(-abs(uv.y - mH) * 125.0) * 0.85;
                    col += vec3(1.0, 0.18, 0.74) * hLine + vec3(0.12, 0.94, 0.86) * mLine;
                    return softClip(col);
                } else if (pid < 6.5) {
                    // 6: BIO HELIX — deep abyssal bioluminescent backdrop + drifting bokeh cells + 3D DNA double helix
                    vec3 bg = mix(vec3(0.012, 0.055, 0.095), vec3(0.015, 0.020, 0.075), clamp(abs(p.y) * 0.85, 0.0, 1.0));
                    bg += vec3(0.02, 0.08, 0.10) * exp(-abs(p.y) * 2.2) * (0.65 + bass * 0.35);
                    for (int i = 0; i < 6; i++) {
                        float fi = float(i);
                        vec2 bp = vec2(sin(t * 0.22 + fi * 1.9) * 1.15, cos(t * 0.18 + fi * 2.7) * 0.72);
                        float bd = length(p - bp);
                        bg += vec3(0.05, 0.24, 0.28) * exp(-bd * 7.5) * (0.45 + mid * 0.25);
                    }
                    float x = uv.x * TAU * 1.8 - t * 1.2;
                    float sp = specAt(uv.x);
                    float amp = 0.24 + bass * 0.09 + sp * 0.08;
                    float y1 = sin(x) * amp;
                    float y2 = -sin(x) * amp;
                    float z1 = cos(x);
                    float z2 = -cos(x);
                    float g1 = exp(-abs(p.y - y1) * (100.0 - z1 * 20.0)) * (0.60 + 0.38 * z1);
                    float g2 = exp(-abs(p.y - y2) * (100.0 - z2 * 20.0)) * (0.60 + 0.38 * z2);
                    float rungDist = abs(fract(uv.x * 18.0 - t * 0.18) - 0.5);
                    float rungLine = exp(-rungDist * 38.0);
                    float between = step(min(y1, y2), p.y) * step(p.y, max(y1, y2));
                    float rung = rungLine * between * (0.34 + sp * 0.52);
                    float node1 = rungLine * exp(-abs(p.y - y1) * 65.0) * 0.72;
                    float node2 = rungLine * exp(-abs(p.y - y2) * 65.0) * 0.72;
                    vec3 c1 = vec3(0.06, 0.90, 0.70);
                    vec3 c2 = vec3(0.95, 0.22, 0.70);
                    vec3 cR = hsv2rgb(vec3(fract(uv.x * 0.8 + t * 0.05), 0.78, 0.78));
                    return softClip(bg + c1 * (g1 + node1 * 0.5) + c2 * (g2 + node2 * 0.5) + cR * rung);
                } else if (pid < 7.5) {
                    // 7: VORTEX SPIRAL — deep cosmic whirlpool gradient + 6-arm volumetric logarithmic spiral
                    vec3 bg = mix(vec3(0.08, 0.02, 0.14), vec3(0.012, 0.015, 0.06), smoothstep(0.05, 1.3, r));
                    float arms = 6.0;
                    float sp = specAt(clamp(r * 0.85, 0.0, 1.0));
                    float spiralPhase = ang * arms + log(max(r, 0.02)) * 9.5 - t * (1.8 + bass * 0.55);
                    float armLine = exp(-abs(sin(spiralPhase * 0.5)) * 16.0) * smoothstep(1.30, 0.12, r) * smoothstep(0.04, 0.14, r) * (0.58 + sp * 0.38);
                    float ringDist = abs(fract(r * 5.0 - t * 0.35) - 0.5);
                    float ringLine = exp(-ringDist * 30.0) * smoothstep(0.08, 0.22, r) * (0.24 + mid * 0.30);
                    float coreRing = exp(-abs(r - (0.09 + bass * 0.025)) * 115.0) * (0.76 + beat * 0.25);
                    vec3 armCol = hsv2rgb(vec3(fract(angNorm + r * 0.45 - t * 0.06), 0.88, 0.84));
                    vec3 ringCol = hsv2rgb(vec3(fract(0.55 + r * 0.3 + t * 0.04), 0.84, 0.72));
                    return softClip(bg + armCol * armLine + ringCol * ringLine + vec3(0.95, 0.80, 0.40) * coreRing);
                } else {
                    // 8: SOLAR CORONA — eclipse sapphire-crimson twilight sky, stars, dark moon & sweeping coronal flares
                    vec3 bg = mix(vec3(0.10, 0.03, 0.06), vec3(0.015, 0.025, 0.085), smoothstep(0.25, 1.35, r));
                    vec2 sCell = floor(p * 26.0);
                    float sh = hash21(sCell);
                    if (sh > 0.94 && r > 0.34) {
                        float sd = length(fract(p * 26.0) - 0.5);
                        bg += vec3(0.85, 0.90, 1.0) * exp(-sd * 16.0) * (0.5 + 0.5 * sin(t * 4.5 + sh * 40.0));
                    }
                    float sp = specAt(abs(angNorm * 2.0 - 1.0));
                    float moonR = 0.24 + bass * 0.025;
                    float coronaR = moonR + 0.045 + sp * 0.22 + 0.025 * sin(ang * 9.0 + t * 1.4);
                    float rim = exp(-abs(r - moonR) * 105.0) * (0.85 + beat * 0.25);
                    float outerArc = exp(-abs(r - coronaR) * 78.0) * (0.62 + sp * 0.38);
                    float rays = pow(max(0.5 + 0.5 * sin(ang * 16.0 + t * 0.8 + sin(r * 9.0 - t)), 0.0001), 9.0) *
                        smoothstep(moonR, moonR + 0.05, r) * exp(-max(r - moonR, 0.0) * 4.4) * (0.42 + treb * 0.48);
                    float outsideMoon = smoothstep(moonR - 0.008, moonR + 0.006, r);
                    vec3 rimCol = vec3(1.0, 0.76, 0.24);
                    vec3 flareCol = mix(vec3(0.98, 0.34, 0.04), vec3(0.84, 0.08, 0.26), clamp((r - moonR) * 2.2, 0.0, 1.0));
                    return softClip((bg + rimCol * rim + flareCol * (outerArc + rays)) * outsideMoon);
                }
            }
"""

        private const val FEEDBACK_FRAGMENT_SHADER_PART3 = """
            // Crisp, title-faithful procedural scenes (9..17) with live audio-reactive backgrounds
            vec3 renderPresetB(float pid, vec2 uv, vec2 p, float aspect, float t, vec4 a) {
                float r = length(p);
                float ang = atan(p.y, p.x);
                float angNorm = (ang + PI) / TAU;
                float bass = a.x;
                float mid = a.y;
                float treb = a.z;
                float beat = a.w;

                if (pid < 9.5) {
                    // 9: LASER MATRIX — crisp, CONTINUOUS volumetric laser beams (no dots/breaks!) in dark club haze
                    float hazeY = clamp(uv.y, 0.0, 1.0);
                    vec3 clubBg = mix(
                        vec3(0.035, 0.025, 0.075) + vec3(0.025, 0.015, 0.045) * bass,
                        vec3(0.012, 0.010, 0.032),
                        hazeY
                    );
                    float driftHaze = fbmFog(vec2(p.x * 1.4 + t * 0.10, p.y * 2.0 - t * 0.08), t * 0.22);
                    clubBg += vec3(0.04, 0.06, 0.11) * driftHaze * (1.0 - hazeY) * (0.55 + mid * 0.35);
                    vec3 acc = clubBg;

                    // 6 crisp, continuous volumetric beams fanning smoothly from stage floor truss
                    for (int i = 0; i < 6; i++) {
                        float fi = float(i);
                        float originX = (fi / 5.0 - 0.5) * 1.42;
                        vec2 orig = vec2(originX, -0.78);
                        float sweep = sin(t * (0.68 + fi * 0.11) + fi * 1.02) * 0.72;
                        vec2 dir = normalize(vec2(sin(sweep), cos(sweep)));
                        vec2 rel = p - orig;
                        float proj = dot(rel, dir);
                        float perp = length(rel - dir * max(proj, 0.0));
                        float sp = specAt(fi / 6.0);

                        // Smooth continuous fade only right at the emitter & very far edge — zero mid-beam breaks!
                        float span = smoothstep(-0.02, 0.06, proj);
                        float core = exp(-perp * (155.0 - sp * 28.0)) * span;
                        float innerGlow = exp(-perp * 44.0) * span * 0.42;
                        float volCone = exp(-perp * (8.5 + max(proj, 0.0) * 1.2)) * span * (0.14 + bass * 0.09);
                        float emitterFlare = exp(-length(rel) * 18.0) * (0.45 + beat * 0.25);

                        vec3 bCol = hsv2rgb(vec3(fract(fi * 0.165 + t * 0.035 + uVisParams.w * 0.35), 0.92, 0.92));
                        acc += bCol * (core * (0.72 + sp * 0.30) + innerGlow + volCone) + mix(bCol, vec3(0.95), 0.35) * emitterFlare;
                    }

                    // 2 crisp continuous overhead truss cross-beams
                    for (int k = 0; k < 2; k++) {
                        float fk = float(k);
                        vec2 oTop = vec2((fk == 0.0) ? -0.95 : 0.95, 0.82);
                        float aim = (fk == 0.0 ? -0.65 : 0.65) + sin(t * 0.55 + fk * 2.1) * 0.32;
                        vec2 dTop = normalize(vec2(sin(aim), -cos(aim)));
                        vec2 relT = p - oTop;
                        float projT = dot(relT, dTop);
                        float perpT = length(relT - dTop * max(projT, 0.0));
                        float spanT = smoothstep(-0.02, 0.06, projT);
                        vec3 tCol = (k == 0) ? vec3(0.10, 0.90, 1.0) : vec3(0.96, 0.18, 0.72);
                        acc += tCol * (exp(-perpT * 135.0) * 0.58 + exp(-perpT * 26.0) * 0.16) * spanT * (0.75 + beat * 0.25);
                    }
                    return softClip(acc);
                } else if (pid < 10.5) {
                    // 10: STEREO SCOPE — warm vintage emerald CRT glass + continuous XY Lissajous segments
                    vec3 crtBg = mix(vec3(0.015, 0.055, 0.032), vec3(0.005, 0.018, 0.012), clamp(r * 0.85, 0.0, 1.0));
                    vec3 acc = crtBg;

                    float gx = exp(-abs(fract(p.x * 3.0 + 0.5) - 0.5) * 90.0);
                    float gy = exp(-abs(fract(p.y * 3.0 + 0.5) - 0.5) * 90.0);
                    float axis = max(exp(-abs(p.x) * 120.0), exp(-abs(p.y) * 120.0));
                    acc += vec3(0.0, 0.20, 0.10) * max(gx, gy) * 0.42 + vec3(0.0, 0.34, 0.16) * axis * 0.52;

                    // Continuous line-segment XY Lissajous beam (no dotted gaps!)
                    float minDist = 10.0;
                    vec2 prevPt = vec2(waveLAt(0.0), waveRAt(0.0)) * (0.64 + bass * 0.12);
                    for (int i = 1; i <= 28; i++) {
                        float u = float(i) / 28.0;
                        vec2 curPt = vec2(waveLAt(u), waveRAt(u)) * (0.64 + bass * 0.12);
                        float d = sdSegment(p, prevPt, curPt);
                        if (d < minDist) minDist = d;
                        prevPt = curPt;
                    }
                    float beam = exp(-minDist * 110.0) * (0.85 + beat * 0.22);
                    float core = exp(-minDist * 230.0) * 0.42;

                    float ly = waveLAt(uv.x) * 0.18 + 0.52;
                    float ry = waveRAt(uv.x) * 0.18 - 0.52;
                    float traces = (exp(-abs(p.y - ly) * 130.0) + exp(-abs(p.y - ry) * 130.0)) * 0.38;
                    vec3 phosphor = mix(vec3(0.05, 0.94, 0.40), vec3(0.14, 0.90, 0.98), treb * 0.65);
                    acc += phosphor * (beam + traces) + vec3(0.68, 0.98, 0.80) * core;
                    return softClip(acc);
                } else if (pid < 11.5) {
                    // 11: CYBER RAIN — nocturnal cyberpunk city-haze backdrop + crisp digital rain streams
                    vec3 bg = mix(vec3(0.015, 0.048, 0.072), vec3(0.008, 0.016, 0.036), smoothstep(0.0, 0.95, uv.y));
                    // Distant misty skyline silhouette glow
                    float bldg = step(uv.y, 0.12 + 0.18 * hash21(vec2(floor(uv.x * 18.0), 4.2)));
                    bg = mix(bg, vec3(0.010, 0.024, 0.042), bldg * 0.85);

                    float cols = 42.0;
                    float colId = floor(uv.x * cols);
                    float colFrac = fract(uv.x * cols);
                    float h = fract(sin(colId * 91.7 + 13.3) * 43758.5453);
                    float sp = specAt(colId / cols);
                    float fall = fract(h + t * (0.22 + h * 0.30 + bass * 0.12));
                    float headY = 1.0 - fall;
                    float dy = uv.y - headY;
                    float colMask = smoothstep(0.32, 0.08, abs(colFrac - 0.5));
                    float head = exp(-abs(dy) * 95.0) * colMask;
                    float trail = smoothstep(0.24 + sp * 0.20, 0.0, dy) * step(0.0, dy) * colMask;
                    float glyph = step(0.38, fract(sin(floor(uv.y * 56.0) * 19.1 + colId * 7.3 + floor(t * 5.0)) * 4375.5));
                    vec3 rainCol = mix(vec3(0.0, 0.88, 0.34), vec3(0.05, 0.78, 0.95), sp);
                    return softClip(bg + vec3(0.68, 0.98, 0.78) * head * (0.76 + beat * 0.20) + rainCol * trail * (0.20 + glyph * 0.50) * (0.48 + sp * 0.52));
                } else if (pid < 12.5) {
                    // 12: COSMIC NEBULA — deep galactic starfield, emission nebulae, quasar disk, twin jets & black hole
                    vec3 acc = mix(vec3(0.012, 0.008, 0.042), vec3(0.03, 0.015, 0.085), exp(-r * 1.15));

                    vec2 q = rot2d(p, t * 0.06) * 1.9;
                    float n1 = sin(q.x * 1.5 + t * 0.35 + sin(q.y * 1.7 - t * 0.28));
                    float n2 = cos(q.y * 1.8 - t * 0.30 + cos(q.x * 1.6 + t * 0.24));
                    float n3 = sin((q.x + q.y) * 2.4 + n1 * 1.4 - t * 0.42);
                    float cloud = clamp(0.5 + 0.5 * (n1 * 0.45 + n2 * 0.35 + n3 * 0.20), 0.0, 1.0);
                    float dustLane = smoothstep(0.30, 0.72, cloud);
                    float filament = exp(-abs(fract(cloud * 2.4 + mid * 0.30) - 0.5) * 16.0) * (0.38 + treb * 0.42);

                    vec3 nebDeep = mix(vec3(0.14, 0.02, 0.34), vec3(0.02, 0.22, 0.40), clamp(0.5 + 0.5 * n2, 0.0, 1.0));
                    vec3 nebGlow = mix(vec3(0.84, 0.14, 0.56), vec3(0.10, 0.82, 0.92), clamp(0.5 + 0.5 * n3, 0.0, 1.0));
                    acc += nebDeep * dustLane * (0.40 + mid * 0.26) + nebGlow * filament * 0.48;

                    vec2 dp = rot2d(p, 0.42 + sin(t * 0.18) * 0.14);
                    vec2 diskP = vec2(dp.x, dp.y * 3.1);
                    float diskR = length(diskP);
                    float diskAng = atan(diskP.y, diskP.x);
                    float sp = specAt(clamp((diskR - 0.14) * 1.15, 0.0, 1.0));
                    float swirlBands = 0.5 + 0.5 * sin(diskR * 28.0 - t * 2.2 + diskAng * 2.0);
                    float diskMask = smoothstep(0.15, 0.21, diskR) * smoothstep(0.95, 0.28, diskR);
                    float diskLine = exp(-abs(dp.y) * (24.0 - bass * 5.0)) * diskMask * (0.46 + sp * 0.52 + swirlBands * 0.26);
                    vec3 diskCol = mix(vec3(0.98, 0.64, 0.16), vec3(0.92, 0.16, 0.60), clamp((diskR - 0.18) * 1.4, 0.0, 1.0));
                    acc += diskCol * diskLine;

                    float jetCore = exp(-abs(dp.x) * (58.0 + abs(dp.y) * 28.0));
                    float jetLen = 0.45 + bass * 0.36 + beat * 0.22;
                    float jetMask = smoothstep(0.12, 0.20, abs(dp.y)) * smoothstep(jetLen + 0.25, 0.18, abs(dp.y));
                    acc += vec3(0.20, 0.84, 0.96) * jetCore * jetMask * (0.55 + beat * 0.38);

                    float shockR = fract(t * 0.15) * 1.25 + 0.16;
                    float shock = exp(-abs(r - shockR) * 85.0) * smoothstep(1.30, 0.35, shockR) * (0.36 + beat * 0.45);
                    acc += hsv2rgb(vec3(fract(0.54 + shockR * 0.35 + t * 0.04), 0.85, 0.86)) * shock;

                    for (int i = 0; i < 4; i++) {
                        float fi = float(i) + 1.0;
                        float sectors = 18.0 + fi * 4.0;
                        float shifted = angNorm * sectors + fi * 3.1;
                        float cellAng = floor(shifted);
                        float h = fract(sin(cellAng * 127.1 + fi * 311.7) * 43758.5453);
                        float h2 = fract(sin(cellAng * 269.5 + fi * 183.3) * 43758.5453);
                        float starR = 0.24 + h * 1.05;
                        float starA = ((cellAng - fi * 3.1) + 0.5) / sectors * TAU - PI;
                        vec2 starPos = vec2(cos(starA), sin(starA)) * starR;
                        float d = length(p - starPos);
                        float twinkle = 0.65 + 0.35 * sin(t * (5.0 + h2 * 6.0) + h * 30.0) + treb * 0.25;
                        acc += hsv2rgb(vec3(fract(0.55 + h2 * 0.42), 0.35, 0.90)) * exp(-d / (0.0045 + h2 * 0.005)) * twinkle * 0.72;
                    }

                    float ehR = 0.13 + bass * 0.022;
                    float outsideHole = smoothstep(ehR - 0.007, ehR + 0.006, r);
                    float photonRing = exp(-abs(r - ehR) * 120.0) * (0.82 + beat * 0.28);
                    acc = acc * outsideHole + vec3(0.98, 0.78, 0.36) * photonRing;
                    return softClip(acc);
                } else if (pid < 13.5) {
                    // 13: ACID TRIP — deep royal-violet velvet base + 6-fold domain-warped liquid tie-dye (zero whiteout)
                    vec2 q = rot2d(p, t * 0.18 + bass * 0.30);
                    float qAng = atan(q.y, q.x);
                    float qRad = length(q);
                    float seg = TAU / 6.0;
                    float mAng = abs(mod(qAng + PI, seg) - seg * 0.5);
                    vec2 kp = vec2(cos(mAng), sin(mAng)) * qRad;

                    vec2 w1 = vec2(sin(kp.y * 4.5 + t * 1.1 + bass * 1.8), cos(kp.x * 4.5 - t * 0.9 + mid * 1.6));
                    vec2 w2 = vec2(sin((kp.x + w1.x * 0.55) * 6.0 - t * 1.5), cos((kp.y + w1.y * 0.55) * 6.0 + t * 1.3));
                    float field = sin((kp.x + w2.x * 0.45) * 7.5 + t * 1.6)
                                + cos((kp.y + w2.y * 0.45) * 7.5 - t * 1.4)
                                + sin(qRad * 9.0 - t * 2.6 - bass * 2.8);
                    float n = fbmFog(kp * 2.8 + w2 * 0.7, t * 0.9);
                    float bands = 0.5 + 0.5 * sin(field * 2.6 + n * 5.0 + t * 1.8);
                    float contour = pow(1.0 - abs(fract(field * 0.75 + n * 1.4) * 2.0 - 1.0), 4.0);

                    float sp = specAt(fract(qRad * 0.65 + n * 0.3));
                    float hue = fract(field * 0.18 + n * 0.55 + t * 0.085 + beat * 0.10);
                    vec3 col = mix(vec3(0.06, 0.015, 0.12), hsv2rgb(vec3(hue, 0.92, 0.24 + bands * 0.44 + sp * 0.20)), 0.88);
                    col += hsv2rgb(vec3(fract(hue + 0.38), 0.90, 0.88)) * contour * (0.38 + bass * 0.32 + beat * 0.24);
                    float eye = exp(-abs(qRad - (0.28 + bass * 0.10 + 0.045 * sin(qAng * 6.0 + t * 3.0))) * 26.0);
                    col += hsv2rgb(vec3(fract(t * 0.14 + 0.5), 0.86, 0.90)) * eye * (0.58 + beat * 0.30);
                    return softClip(col);
                } else if (pid < 14.5) {
                    // 14: OCEAN WAVES — bigger dramatic layered swelling waves, whitecap foam, sky/moon & shimmer
                    float horizon = 0.18 + 0.02 * sin(t * 0.35);
                    vec3 col = vec3(0.0);

                    if (p.y > horizon) {
                        float skyT = clamp((p.y - horizon) / 0.95, 0.0, 1.0);
                        vec3 skyLow = vec3(0.06, 0.24, 0.42) + vec3(0.04, 0.10, 0.14) * mid;
                        vec3 skyHigh = vec3(0.01, 0.03, 0.12);
                        col = mix(skyLow, skyHigh, pow(skyT, 0.72));

                        vec2 moonPos = vec2(0.18, horizon + 0.36);
                        float md = length(p - moonPos);
                        float moonDisc = smoothstep(0.135, 0.120, md);
                        float moonHalo = exp(-md * 5.2) * (0.42 + bass * 0.20);
                        col += vec3(0.42, 0.72, 0.92) * moonHalo;
                        col = mix(col, vec3(0.88, 0.94, 0.98), moonDisc);

                        float cl = fbmFog(vec2(p.x * 1.4 + t * 0.07, p.y * 3.0), t * 0.24);
                        col += vec3(0.16, 0.34, 0.48) * smoothstep(0.50, 0.84, cl) * (1.0 - skyT) * 0.42;

                        vec2 sGrid = floor(p * 26.0);
                        float sh = hash21(sGrid);
                        if (sh > 0.93) {
                            float sd = length(fract(p * 26.0) - 0.5);
                            col += vec3(0.75, 0.90, 1.0) * exp(-sd * 15.0) * (0.55 + 0.45 * sin(t * 4.8 + sh * 40.0)) * skyT;
                        }
                    } else {
                        // Deep moonlit ocean base + horizon mist
                        float depth = clamp((horizon - p.y) / 1.18, 0.0, 1.0);
                        col = mix(vec3(0.04, 0.22, 0.38), vec3(0.008, 0.055, 0.14), pow(depth, 0.75));
                        // Specular moonlight reflection column across rippling water
                        float shimmer = exp(-abs(p.x - 0.18 + sin(p.y * 28.0 - t * 3.2) * 0.06) * (7.5 + depth * 5.5));
                        float sparkle = pow(max(0.0, sin(p.x * 26.0 + t * 4.2 + p.y * 38.0)), 6.0);
                        col += vec3(0.62, 0.86, 0.98) * shimmer * (0.28 + sparkle * 0.52 + treb * 0.18);
                        col = mix(col, vec3(0.09, 0.30, 0.46), exp(-depth * 18.0) * 0.55);
                    }

                    // 5 BIG dramatic audio-reactive swelling wave layers with troughs & whitecap foam!
                    for (int i = 0; i < 5; i++) {
                        float fi = float(i);
                        float layerT = fi / 4.0;
                        float baseY = 0.08 - fi * 0.22;
                        float freq = 2.1 + fi * 0.52;
                        float spd = (1.15 + fi * 0.36) * (mod(fi, 2.0) < 0.5 ? 1.0 : -1.0);
                        float sp = specAt(clamp(abs(p.x) * 0.45 + fi * 0.12, 0.0, 1.0));
                        float amp = (0.09 + fi * 0.030) * (1.0 + bass * 0.55 + sp * 0.35);

                        // Asymmetric rolling ocean swell shape (steep peaked crests, wide troughs)
                        float ph = p.x * freq + t * spd + fi * 2.15;
                        float swell = sin(ph) + 0.32 * sin(ph * 2.0 - 0.6) + 0.14 * cos(p.x * freq * 3.1 - t * spd * 1.3);
                        float waveY = baseY + swell * amp;

                        float below = smoothstep(waveY + 0.014, waveY - 0.014, p.y);
                        vec3 troughCol = mix(vec3(0.015, 0.12, 0.26), vec3(0.006, 0.04, 0.11), layerT);
                        vec3 crestTint = mix(vec3(0.06, 0.44, 0.62), vec3(0.08, 0.62, 0.78), (1.0 - layerT) * 0.5 + 0.35);
                        float faceGrad = clamp((p.y - (waveY - 0.30)) / 0.30, 0.0, 1.0);
                        vec3 waveCol = mix(troughCol, crestTint, pow(faceGrad, 1.6));

                        // Bright specular highlight shimmer on the sunlit slope
                        float moonSlope = exp(-abs(p.x - 0.18) * 3.8) * pow(faceGrad, 3.0);
                        waveCol += vec3(0.55, 0.84, 0.96) * moonSlope * (0.30 + beat * 0.18);

                        // Crisp breaking whitecap foam riding the peaks
                        float peakMask = smoothstep(0.15, 0.88, swell);
                        float foamNoise = 0.65 + 0.35 * noise2d(vec2(p.x * 12.0 - t * spd * 1.5, fi * 5.0));
                        float foamBand = exp(-abs(p.y - waveY) * (62.0 - fi * 7.0)) * peakMask * foamNoise;
                        float laceFoam = smoothstep(waveY - 0.08, waveY, p.y) * smoothstep(waveY + 0.01, waveY - 0.02, p.y) * peakMask * 0.38;

                        col = mix(col, waveCol, below * 0.96);
                        col += vec3(0.84, 0.94, 0.98) * (foamBand * (0.68 + beat * 0.22) + laceFoam);
                    }
                    return softClip(col);
                } else if (pid < 15.5) {
                    // 15: CLOUD ISLAND — 3D rotating anime floating island with sandy shore, peaks, lake, waterfalls & ocean sky
                    return ciRenderCloudIsland(p, t, bass, mid, treb, beat, uTilt3d);
                } else if (pid < 16.5) {
                    // 16: AURORA FJORD — authentic undulating emerald/cyan/violet-magenta aurora curtains over starry night fjord
                    float waterLine = -0.26;
                    float isWater = step(p.y, waterLine);
                    vec2 spPos = p;
                    if (isWater > 0.5) {
                        float distW = max(waterLine - p.y, 0.005);
                        spPos.y = waterLine + distW;
                        spPos.x += sin(distW * 55.0 - t * 3.8) * (0.012 + bass * 0.016);
                    }

                    // Deep starry arctic indigo-to-teal twilight sky
                    float skyT = clamp((spPos.y - waterLine) / 1.28, 0.0, 1.0);
                    vec3 col = mix(vec3(0.025, 0.075, 0.145), vec3(0.012, 0.018, 0.075), pow(skyT, 0.72));

                    // 4 flowing vertical aurora borealis curtains with crisp ray striations
                    for (int i = 0; i < 4; i++) {
                        float fi = float(i);
                        float flowX = spPos.x * (1.35 + fi * 0.42) + sin(t * (0.38 + fi * 0.11) + fi * 1.8) * 0.45;
                        float ribbonY = waterLine + 0.22 + fi * 0.13 + 0.14 * sin(flowX * 2.1 + t * 0.55) + 0.06 * cos(flowX * 4.3 - t * 0.42);
                        float heightAbove = spPos.y - ribbonY;

                        // Sharp luminous lower curtain edge fading smoothly upward into wispy violet rays
                        float verticalMask = smoothstep(-0.04, 0.06, heightAbove) * exp(-max(heightAbove, 0.0) * (2.8 - bass * 0.45));
                        float rayWave = sin(spPos.x * (14.0 + fi * 4.5) + sin(t * 0.7 + fi) * 3.0 + heightAbove * 2.2) * 0.5 + 0.5;
                        float curtainFold = pow(clamp(0.5 + 0.5 * sin(flowX * 3.2 + t * 0.65 + fi), 0.0, 1.0), 2.2);
                        float rays = (0.45 + 0.55 * pow(rayWave, 2.0)) * curtainFold;

                        float spEnergy = specAt(clamp((spPos.x + 1.2) * 0.42, 0.0, 1.0));
                        // Authentic aurora gradient: emerald green base -> cyan mid -> violet-magenta top
                        vec3 emerald = vec3(0.05, 0.90, 0.48);
                        vec3 cyan = vec3(0.08, 0.74, 0.92);
                        vec3 violet = vec3(0.74, 0.18, 0.88);
                        float hGrad = clamp(heightAbove * 2.0 + mid * 0.18, 0.0, 1.0);
                        vec3 aCol = mix(emerald, cyan, smoothstep(0.0, 0.48, hGrad));
                        aCol = mix(aCol, violet, smoothstep(0.45, 0.95, hGrad));

                        col += aCol * rays * verticalMask * (0.48 + spEnergy * 0.42 + beat * 0.18);
                    }

                    // Crisp layered fjord mountain ridge silhouettes
                    float mtnBack = waterLine + 0.08 + abs(sin(spPos.x * 1.9 + 0.5)) * 0.24 + abs(cos(spPos.x * 4.2 - 0.3)) * 0.08;
                    float mtnFront = waterLine + 0.02 + abs(sin(spPos.x * 2.8 - 1.1)) * 0.15 + noise2d(vec2(spPos.x * 7.5, 1.5)) * 0.03;
                    float inBack = smoothstep(mtnBack + 0.012, mtnBack - 0.008, spPos.y);
                    float inFront = smoothstep(mtnFront + 0.010, mtnFront - 0.008, spPos.y);
                    col = mix(col, vec3(0.022, 0.038, 0.075), inBack);
                    col = mix(col, vec3(0.010, 0.018, 0.042), inFront);

                    if (isWater > 0.5) {
                        col *= vec3(0.62, 0.76, 0.88);
                        col += vec3(0.10, 0.68, 0.58) * exp(-abs(p.y - waterLine) * 85.0) * (0.38 + bass * 0.26);
                    } else {
                        vec2 sCell = floor(spPos * 28.0);
                        float h = hash21(sCell);
                        if (h > 0.935 && inBack < 0.2 && inFront < 0.2) {
                            float d = length(fract(spPos * 28.0) - 0.5);
                            col += vec3(0.84, 0.94, 1.0) * exp(-d * 15.0) * (0.55 + 0.45 * sin(t * 5.8 + h * 50.0) + treb * 0.28);
                        }
                    }
                    return softClip(col);
                } else {
                    // 17: FRACTAL LOTUS — deep royal-indigo twilight backdrop + golden pollen bokeh + sacred lotus petals
                    vec3 bg = mix(vec3(0.06, 0.018, 0.12), vec3(0.015, 0.012, 0.055), smoothstep(0.05, 1.25, r));
                    for (int i = 0; i < 6; i++) {
                        float fi = float(i);
                        vec2 bp = vec2(sin(t * 0.24 + fi * 1.6) * 0.95, cos(t * 0.20 + fi * 2.3) * 0.65);
                        bg += vec3(0.28, 0.20, 0.06) * exp(-length(p - bp) * 9.0) * (0.4 + treb * 0.3);
                    }
                    vec3 col = bg;
                    float pulseR = 1.0 + bass * 0.12 + beat * 0.06;

                    for (int i = 0; i < 5; i++) {
                        float fi = float(i);
                        float petals = 6.0 + fi * 4.0;
                        float dir = mod(fi, 2.0) < 0.5 ? 1.0 : -1.0;
                        vec2 lp = rot2d(p, t * (0.14 + fi * 0.05) * dir + bass * 0.12 * dir);
                        float a = atan(lp.y, lp.x);
                        float rad = length(lp);

                        float sp = specAt(clamp(fi / 5.0 + abs(sin(a * petals * 0.5)) * 0.18, 0.0, 1.0));
                        float targetR = (0.17 + fi * 0.17) * pulseR * (0.82 + 0.22 * cos(a * petals) + sp * 0.15);
                        float petalGlow = exp(-abs(rad - targetR) * (44.0 - fi * 3.5));
                        float innerFill = smoothstep(targetR + 0.015, targetR - 0.06, rad) * 0.075;

                        float hue = fract(0.76 + fi * 0.14 + t * 0.05 + sin(a * petals * 0.5) * 0.06);
                        vec3 pCol = hsv2rgb(vec3(hue, 0.86, 0.90));
                        col += pCol * (petalGlow * (0.58 + beat * 0.28) + innerFill);
                    }

                    float core = exp(-r * 13.0) * (0.62 + bass * 0.30);
                    float ripple = exp(-abs(r - fract(t * 0.42) * 1.45) * 32.0) * (0.34 + beat * 0.36);
                    col += vec3(0.98, 0.82, 0.40) * core + hsv2rgb(vec3(fract(t * 0.12 + 0.52), 0.84, 0.88)) * ripple;
                    return softClip(col);
                }
            }

            vec3 renderPreset(float pid, vec2 uv, vec2 p, float aspect, float t, vec4 a) {
                if (pid < 8.5) {
                    return renderPresetA(pid, uv, p, aspect, t, a);
                }
                return renderPresetB(pid, uv, p, aspect, t, a);
            }

            void main() {
                float aspect = uRes.x / max(uRes.y, 1.0);
                vec2 p = (vUv - 0.5) * vec2(aspect, 1.0) * 2.0;
                vec2 uvWarp = vUv;

                if (uTilt3d.z > 0.5) {
                    float tx = uTilt3d.x;
                    float ty = uTilt3d.y;
                    float perspZ = clamp(1.0 + p.x * tx * 0.36 + p.y * ty * 0.36, 0.55, 1.75);
                    p = (p + vec2(tx * 0.38, ty * 0.34)) / perspZ;
                    uvWarp = clamp(vUv + vec2(tx, ty) * 0.014, vec2(0.002), vec2(0.998));
                }

                // Decode & strictly clamp per-preset beat reaction multipliers (prevents loud-drop whiteout)
                float beatAmp = clamp(uBeatFx.x, 0.0, 1.45);
                float bMask = uBeatFx.y;
                float bitBase = step(0.5, mod(floor(bMask + 0.01), 2.0));
                float bitColor = step(0.5, mod(floor(bMask * 0.5 + 0.01), 2.0));
                float bitMotion = step(0.5, mod(floor(bMask * 0.25 + 0.01), 2.0));
                float baseScale = mix(0.22, clamp(0.35 + 0.55 * beatAmp, 0.15, 1.15), bitBase);
                vec4 sceneAudio = vec4(
                    clamp(uAudio.x * baseScale, 0.0, 1.05),
                    clamp(uAudio.y * mix(0.35, 1.0, bitBase), 0.0, 1.0),
                    clamp(uAudio.z * mix(0.35, 1.0, bitBase), 0.0, 1.0),
                    clamp(uBeatFx.z, 0.0, 1.0)
                );
                float motBeat = clamp(uAudio.w * beatAmp * bitMotion, 0.0, 1.0);
                float motBass = clamp(uAudio.x * mix(0.20, clamp(0.35 + 0.55 * beatAmp, 0.15, 1.15), bitMotion), 0.0, 1.0);
                vec4 warpAudio = vec4(motBass, clamp(uAudio.y * mix(0.35, 1.0, bitMotion), 0.0, 1.0), clamp(uAudio.z * mix(0.35, 1.0, bitMotion), 0.0, 1.0), motBeat);

                vec2 pRender = p;
                vec2 uvRender = vUv;
                float swMode = uFxA.y;
                if (swMode > 1.5 && swMode < 2.5) {
                    float r = length(pRender);
                    float tw = (0.9 + motBass * 1.2) * exp(-r * 0.7) * sin(uTime * 0.8);
                    float cs = cos(tw), sn = sin(tw);
                    pRender = mat2(cs, -sn, sn, cs) * pRender;
                } else if (swMode >= 2.5 && swMode < 3.5) {
                    float r = max(length(pRender), 0.04);
                    float a = atan(pRender.y, pRender.x + 0.0001) / 3.14159;
                    pRender = vec2(a, fract(0.5 / r + uTime * 0.35) * 2.0 - 1.0);
                } else if (swMode >= 3.5 && swMode < 4.5) {
                    float r2 = dot(pRender, pRender);
                    pRender *= (1.0 + r2 * (0.35 + motBeat * 0.22));
                } else if (swMode >= 4.5 && swMode < 5.5) {
                    float d = length(pRender);
                    pRender += normalize(pRender + vec2(0.0001)) * sin(d * 16.0 - uTime * 5.0) * (0.04 + motBass * 0.05);
                } else if (swMode >= 5.5) {
                    float tiles = (swMode < 6.5) ? 2.0 : 3.0;
                    uvRender = abs(fract(vUv * tiles * 0.5) * 2.0 - 1.0);
                    pRender = (uvRender * 2.0 - 1.0) * vec2(aspect, 1.0);
                }
                pRender = applySymmetryCoord(pRender, uFxA.x);

                vec3 warp = vec3(uvWarp, 0.75);
                if (swMode > 0.5) {
                    vec3 wNew = warpForPreset(uPreset, uvWarp, pRender, uTime, warpAudio);
                    warp = wNew;
                    if (uBlend < 0.999) {
                        vec3 wOld = warpForPreset(uPrevPreset, vUv, pRender, uTime, warpAudio);
                        warp = mix(wOld, wNew, uBlend);
                    }
                }

                vec2 fUv = clamp(warp.xy, vec2(0.001), vec2(0.999));
                float trMode = uFxA.z;
                float effectiveDecay = (trMode < 0.5) ? 0.0 : clamp(warp.z * uVisParams.y, 0.30, 0.86);
                if (trMode > 3.5) {
                    fUv = vec2(fract(vUv.x - 0.010 - motBass * 0.012), vUv.y);
                    effectiveDecay = 0.86;
                }
                vec3 prevC = texture2D(uPrevTex, fUv).rgb;
                vec3 decayed = prevC * effectiveDecay;

                vec3 artNew = renderPreset(uPreset, uvRender, pRender, aspect, uTime, sceneAudio);
                vec3 art = artNew;
                if (uBlend < 0.999) {
                    vec3 artOld = renderPreset(uPrevPreset, uvRender, pRender, aspect, uTime, sceneAudio);
                    art = mix(artOld, artNew, uBlend);
                }

                if (uFxA.w > 0.5) {
                    vec3 simCol = renderSimulationLayer(uFxA.w, pRender, uTime, sceneAudio, uTilt3d.xy);
                    art = max(art, simCol) + min(art, simCol) * 0.25;
                }

                art = applyColorMode(art, uVisParams.z, uVisParams.w * bitColor, clamp(uBeatFx.w, 0.0, 1.0), sceneAudio.z * mix(0.25, 1.0, bitColor));

                // Soft anti-whiteout feedback blend (mathematically bounded, preserves vivid trails)
                vec3 outCol = mix(art, max(decayed, art), 0.72) + min(decayed, art) * 0.08;
                outCol = softClip(outCol);
                gl_FragColor = vec4(outCol, 1.0);
            }
        """

        private val FEEDBACK_FRAGMENT_SHADER: String by lazy {
            buildString(FEEDBACK_FRAGMENT_SHADER_PART1.length + FEEDBACK_FRAGMENT_SHADER_PART2.length + FEEDBACK_FRAGMENT_SHADER_PART3.length) {
                append(FEEDBACK_FRAGMENT_SHADER_PART1)
                append(FEEDBACK_FRAGMENT_SHADER_PART2)
                append(FEEDBACK_FRAGMENT_SHADER_PART3)
            }
        }

        private const val COMPOSITE_FRAGMENT_SHADER = """
            #ifdef GL_FRAGMENT_PRECISION_HIGH
            precision highp float;
            #else
            precision mediump float;
            #endif

            varying vec2 vUv;
            uniform sampler2D uSceneTex;
            uniform sampler2D uAudioTex;
            uniform vec2 uRes;
            uniform vec4 uAudio; // x=bass, y=mid, z=treble, w=beat
            uniform float uPreset;
            uniform float uTime;
            uniform vec4 uVisParams; // x=brightness, y=trailLevel, z=colorMode, w=beatHue
            uniform vec4 uTilt3d;    // x=tiltX, y=tiltY, z=is3dMode, w=speedScale
            uniform vec4 uFx1;       // x=colorTransform, y=motionFx, z=spectrumOverlay, w=waveformOverlay
            uniform vec4 uFx2;       // x=energyOverlay, y=patternOverlay, z=glowMode, w=prismLens
            uniform vec4 uFx3;       // x=retroDisplay, y=filmFraming, z=beatAmp, w=beatMask(0..63)

            float visLuma(vec3 c) {
                return dot(c, vec3(0.299, 0.587, 0.114));
            }

            float fxHash(vec2 p) {
                return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453);
            }

            vec3 fxHsv2Rgb(vec3 c) {
                vec4 K = vec4(1.0, 2.0 / 3.0, 1.0 / 3.0, 3.0);
                vec3 p = abs(fract(c.xxx + K.xyz) * 6.0 - K.www);
                return c.z * mix(K.xxx, clamp(p - K.xxx, 0.0, 1.0), c.y);
            }

            void main() {
                vec2 px = 1.0 / max(uRes, vec2(1.0));
                float beatAmp = uFx3.z;
                float bMask = uFx3.w;
                float bitColor = step(0.5, mod(floor(bMask * 0.5 + 0.01), 2.0));
                float bitMotion = step(0.5, mod(floor(bMask * 0.25 + 0.01), 2.0));
                float bitEnergy = step(0.5, mod(floor(bMask * 0.125 + 0.01), 2.0));
                float bitOverlay = step(0.5, mod(floor(bMask * 0.0625 + 0.01), 2.0));
                float rawBeat = uAudio.w;
                float beat = rawBeat * beatAmp * bitEnergy;
                float motBeat = rawBeat * beatAmp * bitMotion;
                float colBeat = rawBeat * beatAmp * bitColor;
                float ovBeat = rawBeat * beatAmp * bitOverlay;
                vec2 sampleUv = vUv;
                float wingShade = 1.0;
                float sheenAdd = 0.0;
                vec2 tiltDisp = vec2(0.0);

                // Same 3D Concave Cylindrical wrap + 2.5D depth parallax as 3D Video Theater
                if (uTilt3d.z > 0.5) {
                    vec2 ndc = vUv * 2.0 - 1.0;
                    float curve = clamp(uTilt3d.w, 0.4, 1.7);
                    float halfFovX = mix(0.32, 0.78, (curve - 0.4) / 1.3);
                    float rayYaw = atan(ndc.x * tan(halfFovX), 1.0);
                    float normYaw = rayYaw / halfFovX;
                    float cylCos = cos(rayYaw);

                    float vPinch = mix(1.0, cylCos, 0.50 * min(curve, 1.5));
                    vec2 baseUv = vec2(
                        0.5 + normYaw * 0.47 - uTilt3d.x * 0.045 * min(curve, 1.4),
                        0.5 + ndc.y * 0.47 * vPinch - uTilt3d.y * 0.045 * min(curve, 1.4)
                    );
                    baseUv = clamp(baseUv, vec2(0.004), vec2(0.996));

                    // Smooth 5-tap 2.5D luminance relief parallax
                    vec2 dOff = vec2(0.012, 0.012);
                    float d0 = visLuma(texture2D(uSceneTex, baseUv).rgb);
                    float d1 = visLuma(texture2D(uSceneTex, clamp(baseUv + vec2(dOff.x, 0.0), 0.002, 0.998)).rgb);
                    float d2 = visLuma(texture2D(uSceneTex, clamp(baseUv - vec2(dOff.x, 0.0), 0.002, 0.998)).rgb);
                    float d3 = visLuma(texture2D(uSceneTex, clamp(baseUv + vec2(0.0, dOff.y), 0.002, 0.998)).rgb);
                    float d4 = visLuma(texture2D(uSceneTex, clamp(baseUv - vec2(0.0, dOff.y), 0.002, 0.998)).rgb);
                    float relief = ((d0 * 2.0 + d1 + d2 + d3 + d4) / 6.0) - 0.35;

                    float pAmt = 0.018 * curve;
                    sampleUv = clamp(baseUv + vec2(uTilt3d.x * relief * pAmt, uTilt3d.y * relief * pAmt * 0.75), vec2(0.002), vec2(0.998));

                    float edgeMask = ndc.x * ndc.x;
                    float disp = 0.0022 * curve * edgeMask * (0.4 + 0.6 * abs(uTilt3d.x));
                    tiltDisp = vec2(disp, 0.0) + vec2(uTilt3d.x, uTilt3d.y) * 0.003;
                    wingShade = 1.0 - (1.0 - cylCos) * 0.28 * min(curve, 1.5);
                    float sheenPos = ndc.x + uTilt3d.x * 0.55;
                    sheenAdd = exp(-sheenPos * sheenPos * 3.8) * 0.03 * min(curve, 1.4) * (0.35 + 0.65 * abs(uTilt3d.x));
                }

                // Motion FX: Beat Zoom / Slow Spin / Zoom+Spin
                float motMode = uFx1.y;
                if (motMode > 0.5 && motMode < 3.5) {
                    vec2 mc = sampleUv - 0.5;
                    if (motMode < 1.5 || motMode > 2.5) {
                        float zm = 1.0 - (uAudio.x * 0.045 * bitMotion + motBeat * 0.075);
                        mc *= zm;
                    }
                    if (motMode >= 1.5) {
                        float ang = uTime * 0.22 + motBeat * 0.06;
                        float cs = cos(ang), sn = sin(ang);
                        mc = mat2(cs, -sn, sn, cs) * mc;
                    }
                    sampleUv = clamp(mc + 0.5, vec2(0.002), vec2(0.998));
                }

                // Retro Display pre-sample UV effects: VHS Glitch (4) & Pixelate 8-Bit (5)
                float retMode = uFx3.x;
                if (retMode > 3.5 && retMode < 4.5) {
                    float lineRand = fxHash(vec2(floor(sampleUv.y * 64.0), floor(uTime * 16.0)));
                    float tear = step(0.86 - motBeat * 0.14, lineRand) * (lineRand - 0.5) * 0.055;
                    sampleUv.x = fract(sampleUv.x + tear);
                } else if (retMode >= 4.5 && retMode < 5.5) {
                    vec2 pixGrid = vec2(84.0, 84.0 * (uRes.y / max(uRes.x, 1.0)));
                    sampleUv = (floor(sampleUv * pixGrid) + 0.5) / pixGrid;
                }

                // Prism & Lens UV warps: Shatter Prism (2), Gravity Lens (3), Rain on Glass (4)
                float prMode = uFx2.w;
                float shardEdge = 0.0;
                float dropSpec = 0.0;
                if (prMode > 1.5 && prMode < 2.5) {
                    // 2: SHATTER PRISM — crystalline Voronoi shards
                    vec2 sg = sampleUv * 7.0;
                    vec2 id = floor(sg);
                    vec2 f = fract(sg);
                    float md = 8.0;
                    vec2 bestOff = vec2(0.0);
                    for (int dy = -1; dy <= 1; dy++) {
                        for (int dx = -1; dx <= 1; dx++) {
                            vec2 nb = vec2(float(dx), float(dy));
                            vec2 pt = nb + vec2(fxHash(id + nb), fxHash(id + nb + 19.3)) * 0.8 + 0.1;
                            float d = length(pt - f);
                            if (d < md) { md = d; bestOff = pt - f; }
                        }
                    }
                    sampleUv = clamp(sampleUv + bestOff * (0.018 + beat * 0.025), vec2(0.002), vec2(0.998));
                    shardEdge = smoothstep(0.42, 0.55, md) * (0.25 + beat * 0.45);
                } else if (prMode >= 2.5 && prMode < 3.5) {
                    // 3: GRAVITY LENS — Einstein ring distortion
                    vec2 lCenter = vec2(0.5 + uTilt3d.x * 0.18, 0.5 + uTilt3d.y * 0.18);
                    vec2 lv = sampleUv - lCenter;
                    float ld = max(length(lv), 0.035);
                    float einstein = (0.012 + uAudio.x * 0.016) / (ld + 0.06);
                    sampleUv = clamp(sampleUv - normalize(lv) * einstein, vec2(0.002), vec2(0.998));
                    shardEdge = exp(-abs(ld - 0.16 - beat * 0.04) * 42.0) * 0.55;
                } else if (prMode >= 3.5) {
                    // 4: RAIN ON GLASS — sliding refractive droplets
                    vec2 rg = sampleUv * vec2(12.0, 7.0);
                    rg.y += uTime * 0.75 + uTilt3d.y * 1.5;
                    rg.x += uTilt3d.x * 1.2;
                    vec2 rid = floor(rg);
                    vec2 rf = fract(rg) - 0.5;
                    float seed = fxHash(rid);
                    vec2 dropPos = vec2((seed - 0.5) * 0.55, sin(uTime * 1.4 + seed * 6.28) * 0.25);
                    float dd = length(rf - dropPos);
                    float mask = smoothstep(0.24, 0.06, dd);
                    sampleUv = clamp(sampleUv + (rf - dropPos) * mask * 0.12, vec2(0.002), vec2(0.998));
                    dropSpec = smoothstep(0.10, 0.03, length(rf - dropPos - vec2(-0.06, 0.06))) * 0.55;
                }

                // Energy Overlay (1): Beat-driven radial shockwave ripple
                vec2 cOff = sampleUv - 0.5;
                float cDist = length(cOff);
                float enMode = uFx2.x;
                if (enMode > 0.5 && enMode < 1.5) {
                    float waveRing = exp(-abs(cDist - fract(uTime * 0.65) * 0.85) * 26.0) * beat * 0.0045;
                    sampleUv = clamp(sampleUv + normalize(cOff + vec2(0.0001)) * waveRing, vec2(0.001), vec2(0.999));
                }

                // Chromatic RGB Split (when prismLens == 1 or Shatter Prism / VHS)
                vec2 dir = vec2(0.0);
                if (prMode > 0.5 && prMode < 1.5) {
                    dir = cOff * (0.0015 + beat * 0.0055) + tiltDisp;
                } else if (prMode >= 1.5 && prMode < 2.5) {
                    dir = cOff * 0.004 + vec2(0.003, 0.0);
                } else if (retMode > 3.5 && retMode < 4.5) {
                    dir = vec2(0.005 + beat * 0.006, 0.0);
                } else {
                    dir = tiltDisp;
                }
                float r = texture2D(uSceneTex, clamp(sampleUv + dir, 0.0, 1.0)).r;
                float g = texture2D(uSceneTex, sampleUv).g;
                float b = texture2D(uSceneTex, clamp(sampleUv - dir, 0.0, 1.0)).b;
                vec3 base = vec3(r, g, b);

                // Double Vision (motionFx == 4)
                if (motMode > 3.5) {
                    vec2 dv = vec2(0.022 + beat * 0.018, 0.008 * sin(uTime * 2.0));
                    vec3 ghost = texture2D(uSceneTex, clamp(sampleUv + dv, 0.0, 1.0)).rgb;
                    base = mix(base, max(base, ghost), 0.55);
                }

                // Glow & Light Pass (uFx2.z): 0=OFF, 1=SOFT BLOOM, 2=HEAVY BLOOM, 3=GOD RAYS, 4=ZOOM BLUR
                float glMode = uFx2.z;
                vec3 col = base;
                if (glMode > 0.5 && glMode < 2.5) {
                    float spread = (glMode < 1.5) ? 2.2 : 4.2;
                    vec2 off = px * spread;
                    vec3 bloom = (
                        texture2D(uSceneTex, clamp(sampleUv + vec2(off.x, 0.0), 0.0, 1.0)).rgb +
                        texture2D(uSceneTex, clamp(sampleUv - vec2(off.x, 0.0), 0.0, 1.0)).rgb +
                        texture2D(uSceneTex, clamp(sampleUv + vec2(0.0, off.y), 0.0, 1.0)).rgb +
                        texture2D(uSceneTex, clamp(sampleUv - vec2(0.0, off.y), 0.0, 1.0)).rgb
                    ) * 0.25;
                    float thr = (glMode < 1.5) ? 0.58 : 0.42;
                    float gain = (glMode < 1.5) ? (0.20 + clamp(beat, 0.0, 1.0) * 0.10) : (0.38 + clamp(beat, 0.0, 1.0) * 0.16);
                    col = base + max(bloom - thr, 0.0) * gain;
                } else if (glMode >= 2.5 && glMode < 3.5) {
                    // 3: GOD RAYS — 6-tap radial light shafts
                    vec3 rays = vec3(0.0);
                    vec2 rayUv = sampleUv;
                    vec2 stepV = (sampleUv - 0.5) * 0.085;
                    float wSum = 0.0;
                    for (int i = 0; i < 6; i++) {
                        rayUv -= stepV;
                        float wt = 1.0 - float(i) * 0.14;
                        rays += max(texture2D(uSceneTex, clamp(rayUv, 0.0, 1.0)).rgb - 0.30, 0.0) * wt;
                        wSum += wt;
                    }
                    col = base + (rays / max(wSum, 1.0)) * (0.65 + beat * 0.40);
                } else if (glMode >= 3.5) {
                    // 4: ZOOM BLUR — 5-tap radial speed blur
                    vec3 acc = base;
                    vec2 stepV = (sampleUv - 0.5) * (0.03 + uAudio.x * 0.04);
                    for (int i = 1; i <= 4; i++) {
                        acc += texture2D(uSceneTex, clamp(sampleUv - stepV * float(i), 0.0, 1.0)).rgb;
                    }
                    col = acc * 0.20;
                }

                col = col * wingShade + vec3(sheenAdd * 0.85, sheenAdd * 0.92, sheenAdd);
                col += vec3(shardEdge * 0.7, shardEdge * 0.85, shardEdge) + vec3(dropSpec);

                // Audio-Reactive Overlays: Spectrum (uFx1.z)
                float spMode = uFx1.z;
                if (spMode > 0.5) {
                    vec3 spCol = fxHsv2Rgb(vec3(fract(vUv.x * 0.75 + uTime * 0.06 + uVisParams.w), 0.9, 1.0));
                    float ovScale = mix(0.45, clamp(0.60 + 0.40 * beatAmp, 0.35, 1.65), bitOverlay);
                    if (spMode < 1.5) {
                        // 1: BOTTOM BARS
                        float bx = floor(vUv.x * 32.0) / 32.0;
                        float amp = texture2D(uAudioTex, vec2(bx, 0.5)).r * 0.42 * ovScale;
                        float barGap = step(0.18, fract(vUv.x * 32.0));
                        float mask = step(vUv.y, amp) * barGap;
                        col = max(col, spCol * mask * 0.92);
                    } else if (spMode < 2.5) {
                        // 2: MIRROR BARS
                        float bx = floor(vUv.x * 32.0) / 32.0;
                        float amp = texture2D(uAudioTex, vec2(bx, 0.5)).r * 0.28;
                        float barGap = step(0.18, fract(vUv.x * 32.0));
                        float mask = step(abs(vUv.y - 0.5), amp) * barGap;
                        col = max(col, spCol * mask * 0.88);
                    } else if (spMode < 3.5) {
                        // 3: EQ RING
                        vec2 q = (vUv - 0.5) * vec2(uRes.x / max(uRes.y, 1.0), 1.0);
                        float ang = fract(atan(q.y, q.x + 0.0001) / 6.2831853 + 0.5);
                        float amp = texture2D(uAudioTex, vec2(ang, 0.5)).r * 0.22;
                        float ring = exp(-abs(length(q) - (0.26 + amp)) * 55.0);
                        col += fxHsv2Rgb(vec3(fract(ang + uTime * 0.1), 0.92, 1.0)) * ring * 0.95;
                    } else {
                        // 4: SUNBURST RAYS
                        vec2 q = (vUv - 0.5) * vec2(uRes.x / max(uRes.y, 1.0), 1.0);
                        float ang = fract(atan(q.y, q.x + 0.0001) / 6.2831853 + 0.5);
                        float seg = floor(ang * 36.0) / 36.0;
                        float amp = texture2D(uAudioTex, vec2(seg, 0.5)).r * 0.48;
                        float spoke = smoothstep(0.35, 0.08, abs(fract(ang * 36.0) - 0.5));
                        float ray = step(length(q), 0.12 + amp) * step(0.10, length(q)) * spoke;
                        col += fxHsv2Rgb(vec3(fract(seg + uTime * 0.08), 0.92, 1.0)) * ray * 0.85;
                    }
                }

                // Waveform / Scope Overlay (uFx1.w): 1=MONO, 2=STEREO L/R, 3=LISSAJOUS XY
                float wfMode = uFx1.w;
                if (wfMode > 0.5) {
                    if (wfMode < 1.5) {
                        float wm = (texture2D(uAudioTex, vec2(vUv.x, 0.5)).a - 0.5) * 0.55;
                        float glow = exp(-abs(vUv.y - 0.5 - wm) * 70.0);
                        col += vec3(0.25, 1.0, 0.55) * glow * (0.85 + ovBeat * 0.40);
                    } else if (wfMode < 2.5) {
                        vec4 au = texture2D(uAudioTex, vec2(vUv.x, 0.5));
                        float wl = (au.g - 0.5) * 0.42;
                        float wr = (au.b - 0.5) * 0.42;
                        float gl = exp(-abs(vUv.y - 0.62 - wl) * 75.0);
                        float gr = exp(-abs(vUv.y - 0.38 - wr) * 75.0);
                        col += vec3(0.15, 0.95, 1.0) * gl * 0.90 + vec3(1.0, 0.25, 0.82) * gr * 0.90;
                    } else {
                        // 3: LISSAJOUS XY phase constellation
                        float acc = 0.0;
                        vec2 q = (vUv - 0.5) * vec2(uRes.x / max(uRes.y, 1.0), 1.0);
                        for (int i = 0; i < 16; i++) {
                            vec4 au = texture2D(uAudioTex, vec2(float(i) / 16.0, 0.5));
                            vec2 pt = vec2(au.g - 0.5, au.b - 0.5) * 0.75;
                            acc += exp(-length(q - pt) * 48.0);
                        }
                        col += vec3(0.30, 1.0, 0.68) * min(acc, 1.6) * 0.72;
                    }
                }

                // Energy & Beams Overlay (uFx2.x): 2=LASER BEAMS, 3=LIGHTNING ARCS, 4=BEAT STROBE
                if (enMode > 1.5 && enMode < 2.5) {
                    vec2 q = vUv - vec2(0.5, 0.0);
                    float a = atan(q.y, q.x + 0.0001);
                    float beam = 0.0;
                    for (int i = 0; i < 4; i++) {
                        float fi = float(i);
                        float target = 0.65 + fi * 0.52 + sin(uTime * (1.2 + fi * 0.35) + uAudio.x * 2.0) * 0.38;
                        beam += exp(-abs(a - target) * (44.0 - beat * 14.0));
                    }
                    col += fxHsv2Rgb(vec3(fract(uTime * 0.12 + uVisParams.w), 0.95, 1.0)) * beam * (0.45 + beat * 0.45);
                } else if (enMode >= 2.5 && enMode < 3.5) {
                    float boltY = 0.5 + (sin(vUv.x * 22.0 + uTime * 14.0) * 0.08 + sin(vUv.x * 58.0 - uTime * 23.0) * 0.04) * (0.4 + uAudio.z * 1.4);
                    float arc = exp(-abs(vUv.y - boltY) * (58.0 - beat * 18.0));
                    col += vec3(0.55, 0.82, 1.0) * arc * (0.65 + uAudio.z * 0.55);
                } else if (enMode >= 3.5) {
                    float sb = clamp(beat, 0.0, 1.0);
                    col += vec3(sb * sb * 0.14);
                }

                // Pattern Overlay (uFx2.y): 1=TOPO CONTOURS, 2=CAUSTICS, 3=STAINED GLASS, 4=MOIRE, 5=LED DOT GRID
                float patMode = uFx2.y;
                if (patMode > 0.5) {
                    if (patMode < 1.5) {
                        float lum = visLuma(col);
                        float contour = exp(-abs(fract(lum * 8.0 + uTime * 0.15) - 0.5) * 28.0);
                        col = mix(col * 0.45, col + vec3(0.2, 0.95, 0.85) * contour, 0.78);
                    } else if (patMode < 2.5) {
                        vec2 q = vUv * 7.5;
                        float c1 = sin(q.x + sin(q.y + uTime * 1.3) * 1.6);
                        float c2 = cos(q.y + cos(q.x - uTime * 1.1) * 1.6);
                        float web = pow(max(1.0 - abs(c1 + c2) * 0.5, 0.0001), 5.0);
                        col += vec3(0.28, 0.85, 1.0) * web * (0.35 + uAudio.z * 0.45);
                    } else if (patMode < 3.5) {
                        vec2 g = vUv * 9.0;
                        vec2 id = floor(g);
                        vec2 f = fract(g);
                        float md1 = 8.0, md2 = 8.0;
                        for (int dy = -1; dy <= 1; dy++) {
                            for (int dx = -1; dx <= 1; dx++) {
                                vec2 nb = vec2(float(dx), float(dy));
                                vec2 pt = nb + vec2(fxHash(id + nb), fxHash(id + nb + 7.1)) * 0.8 + 0.1;
                                float d = length(pt - f);
                                if (d < md1) { md2 = md1; md1 = d; } else if (d < md2) { md2 = d; }
                            }
                        }
                        float lead = smoothstep(0.04, 0.09, md2 - md1);
                        col *= (0.20 + 0.85 * lead);
                    } else if (patMode < 4.5) {
                        vec2 q = (vUv - 0.5) * 26.0;
                        float a1 = uTime * 0.25, a2 = -uTime * 0.21 + uAudio.x * 0.4;
                        vec2 r1 = mat2(cos(a1), -sin(a1), sin(a1), cos(a1)) * q;
                        vec2 r2 = mat2(cos(a2), -sin(a2), sin(a2), cos(a2)) * q;
                        float m = (sin(r1.x) * sin(r1.y) + sin(r2.x) * sin(r2.y)) * 0.5;
                        col += vec3(0.18, 0.72, 1.0) * smoothstep(0.55, 0.95, abs(m)) * 0.38;
                    } else {
                        vec2 led = fract(vUv * vec2(48.0, 48.0 * (uRes.y / max(uRes.x, 1.0)))) - 0.5;
                        float dotMask = smoothstep(0.44, 0.18, length(led));
                        col *= (0.28 + 0.88 * dotMask);
                    }
                }

                // Color Transform (uFx1.x): 1=HUE DRIFT, 2=FREQ RGB, 3=SOLARIZE, 4=BEAT INVERT, 5=POSTERIZE 6, 6=HOLO FOIL
                float ctMode = uFx1.x;
                if (ctMode > 0.5) {
                    if (ctMode < 1.5) {
                        vec3 shifted = fxHsv2Rgb(vec3(fract(visLuma(col) + uTime * 0.18), 0.85, max(col.r, max(col.g, col.b))));
                        col = mix(col, shifted, 0.55);
                    } else if (ctMode < 2.5) {
                        col *= vec3(0.75 + uAudio.x * 0.75, 0.75 + uAudio.y * 0.75, 0.75 + uAudio.z * 0.75);
                    } else if (ctMode < 3.5) {
                        col = abs(col * 2.0 - 1.0);
                    } else if (ctMode < 4.5) {
                        if (colBeat > 0.48) col = 1.0 - col;
                    } else if (ctMode < 5.5) {
                        col = floor(col * 6.0 + 0.5) / 6.0;
                    } else {
                        float angle = vUv.x * 1.4 + vUv.y * 0.9 + uTilt3d.x * 1.8 + uTilt3d.y * 1.2 + uTime * 0.15;
                        vec3 holo = fxHsv2Rgb(vec3(fract(angle), 0.75, 1.0));
                        col = mix(col, col * holo * 1.35 + holo * 0.08, 0.52);
                    }
                }

                // Retro Display Post Pass (uFx3.x): 0=PRESET AUTO, 1=OFF, 2=CRT, 3=PHOSPHOR, 4=VHS, 5=PIXEL, 6=ASCII, 7=HALFTONE, 8=NEON EDGES
                if (retMode < 0.5) {
                    if (abs(uPreset - 5.0) < 0.5 || abs(uPreset - 10.0) < 0.5 || abs(uPreset - 11.0) < 0.5) {
                        col *= (0.93 + 0.07 * sin(vUv.y * uRes.y * 1.4));
                    }
                } else if (retMode > 1.5 && retMode < 2.5) {
                    col *= (0.82 + 0.18 * sin(vUv.y * uRes.y * 1.6));
                } else if (retMode >= 2.5 && retMode < 3.5) {
                    float scan = 0.85 + 0.15 * sin(vUv.y * uRes.y * 1.6);
                    float triad = mod(floor(vUv.x * uRes.x), 3.0);
                    vec3 grille = (triad < 0.5) ? vec3(1.15, 0.82, 0.82) : ((triad < 1.5) ? vec3(0.82, 1.15, 0.82) : vec3(0.82, 0.82, 1.15));
                    col *= scan * grille;
                } else if (retMode >= 5.5 && retMode < 6.5) {
                    // 6: ASCII GLYPHS — crisp procedural density glyphs
                    vec2 cells = vec2(44.0, 44.0 * (uRes.y / max(uRes.x, 1.0)));
                    vec2 cellUv = (floor(vUv * cells) + 0.5) / cells;
                    vec3 cSamp = texture2D(uSceneTex, cellUv).rgb;
                    float lum = visLuma(cSamp);
                    vec2 lf = abs(fract(vUv * cells) - 0.5);
                    float glyph = (lum < 0.18) ? 0.0 :
                        ((lum < 0.36) ? step(max(lf.x, lf.y), 0.14) :
                        ((lum < 0.56) ? max(step(lf.x, 0.12) * step(lf.y, 0.36), step(lf.y, 0.12) * step(lf.x, 0.36)) :
                        ((lum < 0.78) ? step(abs(max(lf.x, lf.y) - 0.28), 0.10) : step(max(lf.x, lf.y), 0.38))));
                    col = mix(cSamp * 0.12, max(cSamp, vec3(0.1, 0.95, 0.35) * lum) * 1.25, glyph);
                } else if (retMode >= 6.5 && retMode < 7.5) {
                    // 7: HALFTONE DOTS
                    vec2 hc = vec2(52.0, 52.0 * (uRes.y / max(uRes.x, 1.0)));
                    vec2 hf = fract(vUv * hc) - 0.5;
                    float lum = visLuma(col);
                    float dotM = smoothstep(lum * 0.52 + 0.06, lum * 0.52 - 0.04, length(hf));
                    col *= (0.18 + 0.95 * dotM);
                } else if (retMode >= 7.5) {
                    // 8: NEON EDGES — Sobel outline
                    vec3 cL = texture2D(uSceneTex, clamp(sampleUv - vec2(px.x * 2.0, 0.0), 0.0, 1.0)).rgb;
                    vec3 cR = texture2D(uSceneTex, clamp(sampleUv + vec2(px.x * 2.0, 0.0), 0.0, 1.0)).rgb;
                    vec3 cD = texture2D(uSceneTex, clamp(sampleUv - vec2(0.0, px.y * 2.0), 0.0, 1.0)).rgb;
                    vec3 cU = texture2D(uSceneTex, clamp(sampleUv + vec2(0.0, px.y * 2.0), 0.0, 1.0)).rgb;
                    float edge = length(cR - cL) + length(cU - cD);
                    col = col * 0.18 + normalize(col + vec3(0.05)) * edge * 2.1;
                }

                // Film & Framing (uFx3.y): 0=OFF, 1=VIGNETTE, 2=FILM GRAIN, 3=VIGNETTE+GRAIN
                float fmMode = uFx3.y;
                if (fmMode > 0.5 && fmMode < 1.5 || fmMode > 2.5) {
                    float vig = 1.0 - dot(vUv - 0.5, vUv - 0.5) * 0.36;
                    col *= clamp(vig, 0.70, 1.0);
                }
                if (fmMode >= 1.5) {
                    float grain = (fxHash(vUv * uRes + fract(uTime) * 100.0) - 0.5) * 0.09;
                    col += vec3(grain);
                }

                // Anti-whiteout exposure control + smooth Reinhard soft shoulder tone-mapping
                col = max(col, vec3(0.0));
                float expGain = clamp(uVisParams.x, 0.55, 1.25) * 0.98;
                col *= expGain;
                col = col / (vec3(1.0) + col * 0.85);
                col = clamp(col, 0.0, 1.0);
                col = pow(max(col, vec3(0.0001)), vec3(1.06));

                gl_FragColor = vec4(col, 1.0);
            }
        """

        private const val PARTICLE_VERTEX_SHADER = """
            attribute vec2 aPos;
            attribute float aSize;
            attribute vec3 aMeta; // x=hue, y=alpha, z=twinkle
            varying vec3 vMeta;
            void main() {
                vMeta = aMeta;
                gl_Position = vec4(aPos, 0.0, 1.0);
                gl_PointSize = aSize;
            }
        """

        private const val PARTICLE_FRAGMENT_SHADER = """
            precision mediump float;
            varying vec3 vMeta; // x=hue, y=alpha, z=twinkle
            uniform float uColorMode;
            uniform float uBeatHue;
            uniform vec4 uAudio; // x=bass, y=mid, z=treble, w=beat

            vec3 hsv2rgbPt(vec3 c) {
                vec4 K = vec4(1.0, 2.0 / 3.0, 1.0 / 3.0, 3.0);
                vec3 p = abs(fract(c.xxx + K.xyz) * 6.0 - K.www);
                return c.z * mix(K.xxx, clamp(p - K.xxx, 0.0, 1.0), c.y);
            }

            void main() {
                vec2 d = gl_PointCoord - vec2(0.5);
                float r = length(d) * 2.0;
                if (r > 1.0) discard;

                // Soft glowing plasma orb + hot core + subtle treble star-cross sparkle
                float aura = pow(1.0 - r, 2.1);
                float core = exp(-r * r * 9.5);
                float crossSpark = (exp(-abs(d.x) * 18.0) + exp(-abs(d.y) * 18.0)) * (1.0 - r) * 0.25 * uAudio.z;
                float intensity = (aura * 0.65 + core * 0.95 + crossSpark) * vMeta.z;

                vec3 col;
                if (uColorMode < 0.5) {
                    col = hsv2rgbPt(vec3(fract(vMeta.x + uBeatHue * 0.45), 0.78, 1.0));
                } else if (uColorMode < 1.5) {
                    col = hsv2rgbPt(vec3(fract(vMeta.x + uBeatHue * 1.35 + uAudio.w * 0.14), 0.85, 1.0));
                } else if (uColorMode < 2.5) {
                    col = mix(vec3(0.08, 0.92, 1.0), vec3(1.0, 0.18, 0.82), fract(vMeta.x * 2.0));
                } else if (uColorMode < 3.5) {
                    col = mix(vec3(1.0, 0.32, 0.04), vec3(1.0, 0.92, 0.35), fract(vMeta.x * 2.0));
                } else if (uColorMode < 4.5) {
                    col = mix(vec3(0.05, 0.92, 0.36), vec3(0.62, 1.0, 0.80), fract(vMeta.x * 2.0));
                } else if (uColorMode < 5.5) {
                    col = mix(vec3(0.10, 0.92, 0.84), vec3(1.0, 0.35, 0.74), fract(vMeta.x * 2.0));
                } else if (uColorMode < 6.5) {
                    col = mix(vec3(0.12, 0.54, 1.0), vec3(0.82, 0.97, 1.0), fract(vMeta.x * 2.0));
                } else if (uColorMode < 7.5) {
                    col = mix(vec3(0.95, 0.48, 0.04), vec3(1.0, 0.88, 0.45), fract(vMeta.x * 2.0));
                } else if (uColorMode < 8.5) {
                    col = mix(vec3(0.95, 0.14, 0.50), vec3(1.0, 0.94, 0.28), fract(vMeta.x * 2.0));
                } else {
                    col = vec3(0.88, 0.91, 0.96);
                }

                // Subtle bright center highlight (clamped to prevent additive whiteout)
                col = mix(col, vec3(1.0), core * 0.32);
                vec3 pOut = clamp(col * clamp(intensity, 0.0, 0.92), 0.0, 0.85);
                gl_FragColor = vec4(pOut, clamp(vMeta.y * (1.0 - r * r) * 0.82, 0.0, 1.0));
            }
        """
    }
}
