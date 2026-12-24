package com.retroamp.player.ui

import android.opengl.GLES20
import android.opengl.GLSurfaceView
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
 * Architecture:
 *  - Pass 1 (Feedback Warp + Procedural Audio Shader): Reads previous frame from FBO A,
 *    applies preset-specific per-pixel UV warping (zoom, swirl, fire turbulence, kaleidoscope,
 *    perspective horizon, vortex, rain drip) with smooth decay, and injects glowing audio-reactive
 *    waveforms, 64-band FFT spectrums, and true Left/Right stereo Lissajous curves into FBO B.
 *  - Smooth 1.4-second preset crossfade blends both warp fields and procedural shaders.
 *  - Pass 2 (Screen Composite): Applies 5-tap GPU bloom, beat-reactive RGB chromatic split,
 *    CRT vignette, and subtle scanlines to the final screen.
 */
class RetroAmpGlRenderer : GLSurfaceView.Renderer {

    @Volatile var isPlaying: Boolean = false
    @Volatile var presetIndex: Int = 0
    @Volatile var sensitivity: Float = 1.0f
    @Volatile var ecoFps: Boolean = false

    private var activePreset: Int = 0
    private var prevPreset: Int = 0
    private var blendProgress: Float = 1.0f

    private var viewWidth: Int = 1
    private var viewHeight: Int = 1
    private var fboWidth: Int = 512
    private var fboHeight: Int = 512

    private var feedbackProgram: Int = 0
    private var compositeProgram: Int = 0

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

    // Cached uniform/attribute locations — Pass 2 (Composite)
    private var cpPosLoc = -1
    private var cpUvLoc = -1
    private var cpSceneTexLoc = -1
    private var cpResLoc = -1
    private var cpAudioLoc = -1
    private var cpPresetLoc = -1
    private var cpTimeLoc = -1

    private var startTimeNs: Long = System.nanoTime()
    private var lastFrameNs: Long = System.nanoTime()
    private var animTimeSec: Float = 0f

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glClearColor(0f, 0f, 0f, 1f)
        GLES20.glDisable(GLES20.GL_DEPTH_TEST)
        GLES20.glDisable(GLES20.GL_BLEND)

        feedbackProgram = buildProgram(VERTEX_SHADER, FEEDBACK_FRAGMENT_SHADER)
        compositeProgram = buildProgram(VERTEX_SHADER, COMPOSITE_FRAGMENT_SHADER)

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
        }

        if (compositeProgram != 0) {
            cpPosLoc = GLES20.glGetAttribLocation(compositeProgram, "aPos")
            cpUvLoc = GLES20.glGetAttribLocation(compositeProgram, "aUv")
            cpSceneTexLoc = GLES20.glGetUniformLocation(compositeProgram, "uSceneTex")
            cpResLoc = GLES20.glGetUniformLocation(compositeProgram, "uRes")
            cpAudioLoc = GLES20.glGetUniformLocation(compositeProgram, "uAudio")
            cpPresetLoc = GLES20.glGetUniformLocation(compositeProgram, "uPreset")
            cpTimeLoc = GLES20.glGetUniformLocation(compositeProgram, "uTime")
        }

        initAudioTexture()
        startTimeNs = System.nanoTime()
        lastFrameNs = startTimeNs
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        viewWidth = max(1, width)
        viewHeight = max(1, height)

        // Cap internal FBO resolution at 640px max dimension for razor-sharp 60 FPS on any phone
        val maxDim = 640f
        val scale = min(1f, maxDim / max(viewWidth, viewHeight).toFloat())
        fboWidth = max(128, (viewWidth * scale).toInt())
        fboHeight = max(128, (viewHeight * scale).toInt())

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
        val realDt = ((frameNowNs - lastFrameNs) / 1_000_000_000.0f).coerceIn(0.001f, 0.1f)
        lastFrameNs = frameNowNs

        // Handle smooth 1.4s preset crossfade
        val targetPreset = presetIndex.coerceIn(0, VIS_PRESET_NAMES.lastIndex)
        if (targetPreset != activePreset) {
            prevPreset = activePreset
            activePreset = targetPreset
            blendProgress = 0.0f
        }
        if (blendProgress < 1.0f) {
            blendProgress = (blendProgress + realDt / 1.4f).coerceAtMost(1.0f)
        }

        // Read live audio frame (or smooth ambient pulse when paused)
        val sens = sensitivity.coerceIn(0.4f, 2.2f)
        val frame = AudioVisAnalyzer.latestFrame
        val fresh = isPlaying && (System.currentTimeMillis() - frame.timestampMs < 350L)

        val bass: Float
        val mid: Float
        val treble: Float
        val beat: Float

        if (fresh) {
            bass = (frame.bass * sens).coerceIn(0f, 1.5f)
            mid = (frame.mid * sens).coerceIn(0f, 1.5f)
            treble = (frame.treble * sens).coerceIn(0f, 1.5f)
            beat = (frame.beat * sens).coerceIn(0f, 1.5f)
            uploadAudioTexture(frame.spectrum64, frame.waveLeft, frame.waveRight, frame.waveform, sens)
            animTimeSec += realDt * (1.0f + bass * 0.45f)
        } else {
            // Subtle living idle animation when paused
            val t = animTimeSec
            bass = 0.18f + 0.08f * kotlin.math.sin(t * 1.4f)
            mid = 0.14f + 0.06f * kotlin.math.cos(t * 1.9f)
            treble = 0.12f + 0.05f * kotlin.math.sin(t * 2.3f)
            beat = 0.0f
            uploadIdleAudioTexture(t)
            animTimeSec += realDt * 0.45f
        }

        val readIdx = pingIdx
        val writeIdx = 1 - pingIdx

        // ============================================================
        // PASS 1: Feedback Warp + Procedural Audio Shader -> fbo[writeIdx]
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

        drawQuad(fbPosLoc, fbUvLoc)

        // ============================================================
        // PASS 2: Bloom + Chromatic Split + Vignette Composite -> Screen
        // ============================================================
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
        GLES20.glViewport(0, 0, viewWidth, viewHeight)
        GLES20.glUseProgram(compositeProgram)

        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, fboTexIds[writeIdx])
        GLES20.glUniform1i(cpSceneTexLoc, 0)

        GLES20.glUniform2f(cpResLoc, fboWidth.toFloat(), fboHeight.toFloat())
        GLES20.glUniform4f(cpAudioLoc, bass, mid, treble, beat)
        GLES20.glUniform1f(cpPresetLoc, activePreset.toFloat())
        GLES20.glUniform1f(cpTimeLoc, animTimeSec)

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
            val l = (waveL.getOrElse(i) { 0f } * sens * 0.5f + 0.5f).coerceIn(0f, 1f)
            val r = (waveR.getOrElse(i) { 0f } * sens * 0.5f + 0.5f).coerceIn(0f, 1f)
            val m = (waveM.getOrElse(i) { 0f } * sens * 0.5f + 0.5f).coerceIn(0f, 1f)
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
            val s = (0.14f + 0.12f * kotlin.math.sin(t * 2.2f + f * 9f) * kotlin.math.cos(t * 1.1f - f * 4f))
                .coerceIn(0.03f, 0.45f)
            val l = (0.5f + 0.22f * kotlin.math.sin(t * 2.8f + f * 6.283f)).coerceIn(0f, 1f)
            val r = (0.5f + 0.22f * kotlin.math.cos(t * 2.4f + f * 6.283f * 1.5f)).coerceIn(0f, 1f)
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
        if (vs == 0 || fs == 0) return 0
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

        private const val FEEDBACK_FRAGMENT_SHADER = """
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

            const float PI = 3.14159265;
            const float TAU = 6.28318530;

            vec3 hsv2rgb(vec3 c) {
                vec4 K = vec4(1.0, 2.0 / 3.0, 1.0 / 3.0, 3.0);
                vec3 p = abs(fract(c.xxx + K.xyz) * 6.0 - K.www);
                return c.z * mix(K.xxx, clamp(p - K.xxx, 0.0, 1.0), c.y);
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

            // Compute preset-specific feedback warp UV & decay (returned in .xy = uv, .z = decay)
            vec3 warpForPreset(float pid, vec2 uv, vec2 p, float aspect, float t, vec4 a) {
                vec2 c = uv - 0.5;
                float r = length(p);
                float ang = atan(p.y, p.x);

                if (pid < 0.5) {
                    // 0: HYPER TUNNEL — infinite zoom + gentle beat swirl + liquid ripple
                    float zoom = 0.962 - a.x * 0.028 - a.w * 0.018;
                    float twist = 0.022 * sin(t * 0.65) + a.y * 0.018 + 0.012 * sin(r * 6.0 - t * 2.4);
                    vec2 w = rot2d(c * zoom, twist);
                    w += 0.004 * vec2(sin(uv.y * 14.0 + t * 2.1), cos(uv.x * 14.0 - t * 1.8));
                    return vec3(w + 0.5, 0.945);
                } else if (pid < 1.5) {
                    // 1: LIQUID PLASMA — domain-warped fluid drift
                    vec2 flow = vec2(
                        sin(uv.y * 8.0 + t * 1.4 + a.x * 2.0),
                        cos(uv.x * 8.0 - t * 1.2 + a.y * 2.0)
                    ) * (0.008 + a.x * 0.008);
                    vec2 w = rot2d(c * 0.985, 0.008 * cos(t * 0.5)) + flow;
                    return vec3(w + 0.5, 0.92);
                } else if (pid < 2.5) {
                    // 2: WARP STARFIELD — radial hyper-zoom streak trails
                    float zoom = 0.925 - a.x * 0.035 - a.w * 0.03;
                    vec2 w = rot2d(c * zoom, 0.006 * sin(t * 0.4));
                    return vec3(w + 0.5, 0.93);
                } else if (pid < 3.5) {
                    // 3: INFERNO EQ — upward rising heat-turbulence fire distortion
                    float turbX = sin(uv.y * 22.0 - t * 6.5) * (0.0045 + a.x * 0.005);
                    float riseY = 0.014 + a.x * 0.012 + a.w * 0.008;
                    vec2 w = vec2(uv.x + turbX, uv.y - riseY);
                    return vec3(w, 0.915);
                } else if (pid < 4.5) {
                    // 4: KALEIDOSCOPE — rotating outward mirror pull
                    float zoom = 0.968 - a.x * 0.02;
                    vec2 w = rot2d(c * zoom, 0.025 + a.z * 0.02);
                    return vec3(w + 0.5, 0.94);
                } else if (pid < 5.5) {
                    // 5: SYNTHWAVE GRID — subtle CRT vertical phosphor persistence
                    vec2 w = vec2(uv.x, uv.y - 0.003);
                    return vec3(w, 0.84);
                } else if (pid < 6.5) {
                    // 6: BIO HELIX — gentle outward shimmer + horizontal trail
                    vec2 w = c * (0.975 - a.x * 0.015) + vec2(0.004 * sin(t), 0.0);
                    return vec3(w + 0.5, 0.91);
                } else if (pid < 7.5) {
                    // 7: VORTEX SPIRAL — strong logarithmic inward/outward spiral twist
                    float zoom = 0.965 - a.x * 0.025;
                    float swirl = 0.045 + a.y * 0.035 + 0.03 / (r + 0.25);
                    vec2 w = rot2d(c * zoom, swirl * 0.45);
                    return vec3(w + 0.5, 0.945);
                } else if (pid < 8.5) {
                    // 8: SOLAR CORONA — radial plasma blast outward
                    float blast = 0.955 - a.x * 0.03 - a.w * 0.025;
                    vec2 turb = vec2(cos(ang * 5.0 + t * 2.0), sin(ang * 5.0 - t * 2.0)) * 0.004;
                    vec2 w = c * blast + turb;
                    return vec3(w + 0.5, 0.935);
                } else if (pid < 9.5) {
                    // 9: LASER MATRIX — slow hazy zoom for volumetric club fog
                    vec2 w = c * 0.985;
                    return vec3(w + 0.5, 0.89);
                } else if (pid < 10.5) {
                    // 10: STEREO SCOPE — authentic CRT phosphor persistence decay
                    vec2 w = c * 0.992;
                    return vec3(w + 0.5, 0.90);
                } else {
                    // 11: CYBER RAIN — downward wet-glass drip trail
                    float drip = 0.012 + a.z * 0.010;
                    vec2 w = vec2(uv.x, uv.y + drip);
                    return vec3(w, 0.905);
                }
            }

            // Compute live audio-reactive procedural art for a given preset ID
            vec3 renderPreset(float pid, vec2 uv, vec2 p, float aspect, float t, vec4 a) {
                float r = length(p);
                float ang = atan(p.y, p.x);
                float angNorm = (ang + PI) / TAU;
                float bass = a.x;
                float mid = a.y;
                float treb = a.z;
                float beat = a.w;

                if (pid < 0.5) {
                    // 0: HYPER TUNNEL — audio-modulated circular ribbon + beat shockwave ring
                    float wVal = waveAt(angNorm);
                    float sp = specAt(abs(angNorm * 2.0 - 1.0));
                    float targetR = 0.30 + bass * 0.14 + wVal * 0.13 + sp * 0.10;
                    float d = abs(r - targetR);
                    float glow = exp(-d * 34.0) * (0.75 + beat * 0.6);
                    // Secondary inner harmonic ribbon
                    float targetR2 = 0.16 + mid * 0.10 + waveAt(fract(angNorm + 0.25)) * 0.08;
                    float glow2 = exp(-abs(r - targetR2) * 42.0) * 0.65;
                    vec3 col1 = hsv2rgb(vec3(fract(t * 0.08 + angNorm * 0.5 + bass * 0.2), 0.88, 1.0));
                    vec3 col2 = hsv2rgb(vec3(fract(t * 0.08 + 0.45 - angNorm * 0.3), 0.82, 1.0));
                    // Beat shockwave pulse
                    float shockR = fract(t * 0.6) * 1.1;
                    float shock = exp(-abs(r - shockR) * 28.0) * beat * 0.45;
                    return col1 * glow + col2 * glow2 + vec3(0.85, 0.95, 1.0) * shock;
                } else if (pid < 1.5) {
                    // 1: LIQUID PLASMA — domain-warped sine interference + glowing wave crest
                    vec2 q = p * (2.6 + bass * 1.2);
                    float v1 = sin(q.x + t * 1.3 + sin(q.y * 1.4 - t));
                    float v2 = cos(q.y * 1.3 - t * 1.1 + cos(q.x * 1.2 + t * 0.8));
                    float v3 = sin(length(q) * 2.2 - t * 2.0 + bass * 3.0);
                    float pl = (v1 + v2 + v3) / 3.0;
                    float ridge = exp(-abs(pl) * 7.5) * (0.55 + mid * 0.7);
                    vec3 col = hsv2rgb(vec3(fract(pl * 0.35 + t * 0.09 + treb * 0.2), 0.9, 1.0));
                    // Live stereo wave ribbon across center
                    float wy = waveAt(uv.x) * (0.28 + bass * 0.22);
                    float wGlow = exp(-abs(p.y - wy) * 32.0) * 0.85;
                    vec3 wCol = hsv2rgb(vec3(fract(uv.x * 0.6 + t * 0.15), 0.6, 1.0));
                    return col * ridge * 0.55 + wCol * wGlow;
                } else if (pid < 2.5) {
                    // 2: WARP STARFIELD — procedural GPU star layers + glowing nebula core
                    vec3 acc = vec3(0.0);
                    for (int i = 0; i < 6; i++) {
                        float fi = float(i) + 1.0;
                        float speed = t * (0.45 + bass * 0.35) + fi * 1.37;
                        float cellAng = floor((angNorm * 18.0 + fi * 3.1));
                        float h = fract(sin(cellAng * 127.1 + fi * 311.7) * 43758.5453);
                        float starR = fract(h + speed * 0.35);
                        float starA = (cellAng + 0.5) / 18.0 * TAU - PI;
                        vec2 starPos = vec2(cos(starA), sin(starA)) * starR * 1.25;
                        float d = length(p - starPos);
                        float sz = 0.012 + starR * 0.025 * (1.0 + beat * 0.7);
                        float b = exp(-d / sz) * smoothstep(0.02, 0.25, starR);
                        vec3 sCol = hsv2rgb(vec3(fract(h + t * 0.06), 0.65, 1.0));
                        acc += sCol * b * 0.75;
                    }
                    // Pulsing nebula core
                    float core = exp(-r * (4.5 - bass * 1.8)) * (0.25 + beat * 0.45);
                    vec3 nebCol = hsv2rgb(vec3(fract(t * 0.05 + 0.6), 0.85, 1.0));
                    return acc + nebCol * core;
                } else if (pid < 3.5) {
                    // 3: INFERNO EQ — 64-band live spectrum fire emitter along bottom edge
                    float sp = specAt(uv.x);
                    float wv = abs(waveAt(uv.x)) * 0.18;
                    float flameH = (0.08 + sp * 0.72 + wv) * (0.85 + beat * 0.3);
                    float dy = uv.y - flameH;
                    float core = smoothstep(0.06, -0.04, dy) * smoothstep(0.0, 0.14, uv.y);
                    float crest = exp(-abs(dy) * 26.0) * (0.55 + sp * 0.8);
                    // Incandescent fire palette: white-yellow base -> orange -> crimson -> violet tips
                    vec3 fireCol = mix(
                        vec3(1.0, 0.96, 0.65),
                        mix(vec3(1.0, 0.35, 0.02), vec3(0.75, 0.05, 0.35), clamp(uv.y * 1.4, 0.0, 1.0)),
                        clamp(uv.y * 1.8, 0.0, 1.0)
                    );
                    return fireCol * (core * 0.35 + crest * 0.95);
                } else if (pid < 4.5) {
                    // 4: KALEIDOSCOPE — 8-fold radial symmetry + audio petals
                    float folds = 8.0;
                    float kAng = mod(ang + PI, TAU / folds);
                    kAng = abs(kAng - PI / folds);
                    vec2 kp = vec2(cos(kAng), sin(kAng)) * r;
                    float sp = specAt(clamp(r * 1.2, 0.0, 1.0));
                    float wv = waveAt(clamp(kAng * folds / PI, 0.0, 1.0));
                    float petal = sin(kp.x * 10.0 - t * 2.5 + bass * 4.0) * cos(kp.y * 10.0 + t * 2.0);
                    float d1 = abs(r - (0.24 + sp * 0.32 + wv * 0.12));
                    float d2 = abs(petal) * 0.25;
                    float g1 = exp(-d1 * 32.0);
                    float g2 = exp(-d2 * 18.0) * smoothstep(0.95, 0.15, r) * (0.35 + mid * 0.6);
                    vec3 c1 = hsv2rgb(vec3(fract(t * 0.07 + r * 0.7), 0.92, 1.0));
                    vec3 c2 = hsv2rgb(vec3(fract(t * 0.07 + 0.5 - kAng), 0.85, 1.0));
                    return c1 * g1 + c2 * g2 * 0.55;
                } else if (pid < 5.5) {
                    // 5: SYNTHWAVE GRID — perspective neon grid + glowing audio sun
                    vec3 col = vec3(0.0);
                    float horizon = 0.52;
                    if (uv.y < horizon) {
                        // Ground perspective grid
                        float depth = 0.28 / max(horizon - uv.y, 0.012);
                        float gx = (uv.x - 0.5) * depth * aspect;
                        float gz = depth + t * (2.6 + bass * 1.8);
                        float lx = abs(fract(gx * 0.85) - 0.5);
                        float lz = abs(fract(gz * 0.45) - 0.5);
                        float grid = max(smoothstep(0.06, 0.0, lx), smoothstep(0.07, 0.0, lz));
                        float fade = smoothstep(horizon, horizon - 0.22, uv.y);
                        vec3 gridCol = mix(vec3(0.0, 0.95, 1.0), vec3(1.0, 0.12, 0.72), clamp(uv.y * 1.6, 0.0, 1.0));
                        col += gridCol * grid * fade * (0.75 + beat * 0.45);
                    } else {
                        // Sky + synthwave sun with horizontal slice bars
                        vec2 sp = vec2((uv.x - 0.5) * aspect, uv.y - (horizon + 0.16));
                        float sr = length(sp);
                        float sunR = 0.21 + bass * 0.04;
                        float sunMask = smoothstep(sunR + 0.012, sunR - 0.008, sr);
                        float slices = step(0.18, fract((uv.y - horizon) * 24.0 - t * 0.4)) + step(horizon + 0.22, uv.y);
                        vec3 sunCol = mix(vec3(1.0, 0.15, 0.55), vec3(1.0, 0.92, 0.22), clamp((uv.y - horizon) * 3.0, 0.0, 1.0));
                        col += sunCol * sunMask * clamp(slices, 0.0, 1.0);
                        // Sun halo
                        col += vec3(1.0, 0.2, 0.65) * exp(-sr * 5.0) * (0.35 + bass * 0.4);
                    }
                    // Horizon audio mountain skyline
                    float mH = horizon + specAt(abs(uv.x * 2.0 - 1.0)) * 0.24;
                    float mGlow = exp(-abs(uv.y - mH) * 55.0);
                    col += vec3(0.1, 1.0, 0.85) * mGlow * (0.9 + treb * 0.5);
                    return col;
                } else if (pid < 6.5) {
                    // 6: BIO HELIX — twin 3D intertwined DNA strands + glowing base-pair rungs
                    float x = uv.x * 6.28318 * 1.8 - t * 2.2;
                    float sp = specAt(uv.x);
                    float amp = 0.22 + bass * 0.14 + sp * 0.12;
                    float y1 = sin(x) * amp;
                    float y2 = -sin(x) * amp;
                    float z1 = cos(x);
                    float z2 = -cos(x);
                    float g1 = exp(-abs(p.y - y1) * (34.0 - z1 * 8.0)) * (0.65 + 0.35 * z1);
                    float g2 = exp(-abs(p.y - y2) * (34.0 - z2 * 8.0)) * (0.65 + 0.35 * z2);
                    // Vertical glowing base-pair rungs
                    float rungMask = smoothstep(0.14, 0.0, abs(fract(uv.x * 16.0 - t * 0.35) - 0.5));
                    float between = step(min(y1, y2), p.y) * step(p.y, max(y1, y2));
                    float rung = rungMask * between * (0.35 + sp * 0.85);
                    vec3 c1 = vec3(0.05, 1.0, 0.72);
                    vec3 c2 = vec3(1.0, 0.18, 0.78);
                    vec3 cR = hsv2rgb(vec3(fract(uv.x + t * 0.1), 0.75, 1.0));
                    return c1 * g1 + c2 * g2 + cR * rung * 0.65;
                } else if (pid < 7.5) {
                    // 7: VORTEX SPIRAL — spinning logarithmic galaxy arms + spectrum shimmer
                    float arms = 5.0;
                    float sp = specAt(clamp(r * 0.9, 0.0, 1.0));
                    float spiral = sin(ang * arms + log(max(r, 0.015)) * 7.5 - t * (3.2 + bass * 1.5));
                    float armGlow = exp(-abs(spiral) * 6.5) * smoothstep(1.25, 0.05, r) * (0.55 + sp * 0.8);
                    float core = exp(-r * 6.5) * (0.6 + beat * 0.8);
                    vec3 col = hsv2rgb(vec3(fract(angNorm + r * 0.6 - t * 0.12), 0.9, 1.0));
                    return col * armGlow + vec3(1.0, 0.95, 0.85) * core;
                } else if (pid < 8.5) {
                    // 8: SOLAR CORONA — turbulent plasma sun + radial coronal ejections
                    float sp = specAt(abs(angNorm * 2.0 - 1.0));
                    float noise = sin(ang * 7.0 + t * 2.4) * 0.04 + cos(ang * 13.0 - t * 3.1) * 0.025;
                    float coronaR = 0.24 + bass * 0.10 + sp * 0.28 + noise;
                    float ring = exp(-abs(r - coronaR) * 24.0) * (0.85 + beat * 0.6);
                    float rays = pow(max(0.5 + 0.5 * sin(ang * 12.0 + t * 1.8), 0.0001), 4.0) *
                        exp(-max(r - coronaR, 0.0) * 4.5) * (0.4 + treb * 0.8);
                    float disk = smoothstep(0.24 + bass * 0.04, 0.14, r);
                    vec3 sunCore = vec3(1.0, 0.96, 0.78);
                    vec3 flareCol = mix(vec3(1.0, 0.45, 0.04), vec3(1.0, 0.1, 0.32), clamp(r * 1.4, 0.0, 1.0));
                    return sunCore * disk * 0.85 + flareCol * (ring + rays * 0.65);
                } else if (pid < 9.5) {
                    // 9: LASER MATRIX — sweeping volumetric club laser beams
                    vec3 acc = vec3(0.0);
                    for (int i = 0; i < 6; i++) {
                        float fi = float(i);
                        float originX = (fi / 5.0 - 0.5) * 1.4;
                        vec2 orig = vec2(originX, -0.62);
                        float sweep = sin(t * (1.2 + fi * 0.23) + fi * 1.1) * 0.95 + (bass - 0.3) * 0.4;
                        vec2 dir = normalize(vec2(sin(sweep), cos(sweep)));
                        vec2 rel = p - orig;
                        float proj = dot(rel, dir);
                        float perp = length(rel - dir * max(proj, 0.0));
                        float sp = specAt(fi / 6.0);
                        float beam = exp(-perp * (42.0 - sp * 16.0)) * smoothstep(-0.05, 0.2, proj) * (0.45 + sp * 0.9 + beat * 0.4);
                        vec3 bCol = hsv2rgb(vec3(fract(fi * 0.16 + t * 0.06), 0.92, 1.0));
                        acc += bCol * beam * 0.55;
                    }
                    return acc;
                } else if (pid < 10.5) {
                    // 10: STEREO SCOPE — true Left vs. Right XY Lissajous CRT oscilloscope
                    vec3 acc = vec3(0.0);
                    float minDist = 10.0;
                    for (int i = 0; i < 24; i++) {
                        float u = float(i) / 23.0;
                        vec2 pt = vec2(waveLAt(u), waveRAt(u)) * (0.62 + bass * 0.18);
                        float d = length(p - pt);
                        if (d < minDist) minDist = d;
                    }
                    float dotGlow = exp(-minDist * 38.0) * (1.1 + beat * 0.5);
                    // Horizontal stereo traces in subtle CRT cyan/green
                    float ly = waveLAt(uv.x) * 0.35 + 0.18;
                    float ry = waveRAt(uv.x) * 0.35 - 0.18;
                    float tGlow = (exp(-abs(p.y - ly) * 48.0) + exp(-abs(p.y - ry) * 48.0)) * 0.32;
                    vec3 phosphor = mix(vec3(0.0, 1.0, 0.38), vec3(0.15, 0.95, 1.0), treb);
                    acc += phosphor * (dotGlow + tGlow) + vec3(0.85, 1.0, 0.92) * exp(-minDist * 80.0) * 0.7;
                    return acc;
                } else {
                    // 11: CYBER RAIN — cascading neon digital rain modulated by FFT
                    float cols = 32.0;
                    float colId = floor(uv.x * cols);
                    float colFrac = fract(uv.x * cols);
                    float h = fract(sin(colId * 91.7 + 13.3) * 43758.5453);
                    float sp = specAt(colId / cols);
                    float fall = fract(h + t * (0.45 + h * 0.75 + bass * 0.35));
                    float headY = 1.0 - fall;
                    float dy = uv.y - headY;
                    float head = exp(-abs(dy) * 34.0) * smoothstep(0.45, 0.12, abs(colFrac - 0.5));
                    float trail = smoothstep(0.28 + sp * 0.3, 0.0, dy) * step(0.0, dy) * smoothstep(0.42, 0.15, abs(colFrac - 0.5));
                    // Digital glyph flicker
                    float glyph = step(0.35, fract(sin(floor(uv.y * 42.0) * 19.1 + colId * 7.3 + floor(t * 9.0)) * 4375.5));
                    vec3 rainCol = mix(vec3(0.0, 1.0, 0.35), vec3(0.0, 0.85, 1.0), sp);
                    return vec3(0.88, 1.0, 0.92) * head * (0.85 + beat * 0.5) + rainCol * trail * (0.35 + glyph * 0.45) * (0.55 + sp);
                }
            }

            void main() {
                float aspect = uRes.x / max(uRes.y, 1.0);
                vec2 p = (vUv - 0.5) * vec2(aspect, 1.0) * 2.0;

                // Blend warp fields smoothly during preset crossfade
                vec3 wNew = warpForPreset(uPreset, vUv, p, aspect, uTime, uAudio);
                vec3 warp = wNew;
                if (uBlend < 0.999) {
                    vec3 wOld = warpForPreset(uPrevPreset, vUv, p, aspect, uTime, uAudio);
                    warp = mix(wOld, wNew, uBlend);
                }

                // Soft 3-tap feedback blur sample for organic liquid glow
                vec2 px = 1.0 / max(uRes, vec2(1.0));
                vec2 fUv = clamp(warp.xy, vec2(0.002), vec2(0.998));
                vec3 prevC = texture2D(uPrevTex, fUv).rgb * 0.62
                           + texture2D(uPrevTex, clamp(fUv + vec2(px.x, px.y), vec2(0.002), vec2(0.998))).rgb * 0.19
                           + texture2D(uPrevTex, clamp(fUv - vec2(px.x, px.y), vec2(0.002), vec2(0.998))).rgb * 0.19;

                // Apply feedback decay & subtle hue rotation on beat
                vec3 decayed = prevC * warp.z;

                // Inject live procedural audio art (crossfaded during preset switches)
                vec3 artNew = renderPreset(uPreset, vUv, p, aspect, uTime, uAudio);
                vec3 art = artNew;
                if (uBlend < 0.999) {
                    vec3 artOld = renderPreset(uPrevPreset, vUv, p, aspect, uTime, uAudio);
                    art = mix(artOld, artNew, uBlend);
                }

                // Soft additive screen-like blend so highlights glow without hard clipping
                vec3 outCol = decayed + art * (1.0 - decayed * 0.35);
                outCol = clamp(outCol, 0.0, 1.0);
                gl_FragColor = vec4(outCol, 1.0);
            }
        """

        private const val COMPOSITE_FRAGMENT_SHADER = """
            #ifdef GL_FRAGMENT_PRECISION_HIGH
            precision highp float;
            #else
            precision mediump float;
            #endif

            varying vec2 vUv;
            uniform sampler2D uSceneTex;
            uniform vec2 uRes;
            uniform vec4 uAudio; // x=bass, y=mid, z=treble, w=beat
            uniform float uPreset;
            uniform float uTime;

            void main() {
                vec2 px = 1.0 / max(uRes, vec2(1.0));
                float beat = uAudio.w;
                float bass = uAudio.x;

                // Subtle beat-driven RGB chromatic aberration radiating from center
                vec2 dir = (vUv - 0.5) * (0.003 + beat * 0.009);
                float r = texture2D(uSceneTex, clamp(vUv + dir, 0.0, 1.0)).r;
                float g = texture2D(uSceneTex, vUv).g;
                float b = texture2D(uSceneTex, clamp(vUv - dir, 0.0, 1.0)).b;
                vec3 base = vec3(r, g, b);

                // 5-tap GPU bloom halo
                vec2 off = px * (2.6 + bass * 1.4);
                vec3 bloom = (
                    texture2D(uSceneTex, clamp(vUv + vec2(off.x, 0.0), 0.0, 1.0)).rgb +
                    texture2D(uSceneTex, clamp(vUv - vec2(off.x, 0.0), 0.0, 1.0)).rgb +
                    texture2D(uSceneTex, clamp(vUv + vec2(0.0, off.y), 0.0, 1.0)).rgb +
                    texture2D(uSceneTex, clamp(vUv - vec2(0.0, off.y), 0.0, 1.0)).rgb
                ) * 0.25;

                vec3 col = base + max(bloom - 0.18, 0.0) * (0.55 + beat * 0.35);

                // Subtle CRT scanline shimmer on Synthwave Grid (5), Stereo Scope (10), Cyber Rain (11)
                if (abs(uPreset - 5.0) < 0.5 || abs(uPreset - 10.0) < 0.5 || abs(uPreset - 11.0) < 0.5) {
                    float scan = 0.92 + 0.08 * sin(vUv.y * uRes.y * 1.5);
                    col *= scan;
                }

                // Gentle cinematic vignette
                float vig = 1.0 - dot(vUv - 0.5, vUv - 0.5) * 0.42;
                col *= clamp(vig, 0.65, 1.0);

                // Mild contrast & saturation punch
                col = pow(max(clamp(col, 0.0, 1.0), vec3(0.0001)), vec3(0.94));
                gl_FragColor = vec4(col, 1.0);
            }
        """
    }
}
