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
    @Volatile var vis3dMode: Boolean = false
    @Volatile var tiltX: Float = 0f
    @Volatile var tiltY: Float = 0f

    private var activePreset: Int = 0
    private var prevPreset: Int = 0
    private var blendProgress: Float = 1.0f

    private var viewWidth: Int = 1
    private var viewHeight: Int = 1
    private var fboWidth: Int = 720
    private var fboHeight: Int = 720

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
    private var fbVisParamsLoc = -1
    private var fbTilt3dLoc = -1

    // Cached uniform/attribute locations — Pass 2 (Composite)
    private var cpPosLoc = -1
    private var cpUvLoc = -1
    private var cpSceneTexLoc = -1
    private var cpResLoc = -1
    private var cpAudioLoc = -1
    private var cpPresetLoc = -1
    private var cpTimeLoc = -1
    private var cpVisParamsLoc = -1
    private var cpTilt3dLoc = -1

    private var lastFrameNs: Long = System.nanoTime()
    private var animTimeSec: Float = 0f
    private var beatHue: Float = 0f
    private var lastBeatPulse: Float = 0f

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
            fbVisParamsLoc = GLES20.glGetUniformLocation(feedbackProgram, "uVisParams")
            fbTilt3dLoc = GLES20.glGetUniformLocation(feedbackProgram, "uTilt3d")
        }

        if (compositeProgram != 0) {
            cpPosLoc = GLES20.glGetAttribLocation(compositeProgram, "aPos")
            cpUvLoc = GLES20.glGetAttribLocation(compositeProgram, "aUv")
            cpSceneTexLoc = GLES20.glGetUniformLocation(compositeProgram, "uSceneTex")
            cpResLoc = GLES20.glGetUniformLocation(compositeProgram, "uRes")
            cpAudioLoc = GLES20.glGetUniformLocation(compositeProgram, "uAudio")
            cpPresetLoc = GLES20.glGetUniformLocation(compositeProgram, "uPreset")
            cpTimeLoc = GLES20.glGetUniformLocation(compositeProgram, "uTime")
            cpVisParamsLoc = GLES20.glGetUniformLocation(compositeProgram, "uVisParams")
            cpTilt3dLoc = GLES20.glGetUniformLocation(compositeProgram, "uTilt3d")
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
        val fresh = isPlaying && (System.currentTimeMillis() - frame.timestampMs < 350L)

        val bass: Float
        val mid: Float
        val treble: Float
        val beat: Float

        val spd = speedScale.coerceIn(0.4f, 2.0f)
        val brt = brightness.coerceIn(0.5f, 1.6f)
        val trl = trailLevel.coerceIn(0.7f, 1.15f)
        val cMode = colorMode.coerceIn(0, 4)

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
        GLES20.glUniform4f(fbVisParamsLoc, brt, trl, cMode.toFloat(), beatHue)
        val is3dF = if (vis3dMode) 1.0f else 0.0f
        val tx = if (vis3dMode) tiltX.coerceIn(-1f, 1f) else 0f
        val ty = if (vis3dMode) tiltY.coerceIn(-1f, 1f) else 0f
        GLES20.glUniform4f(fbTilt3dLoc, tx, ty, is3dF, spd)

        drawQuad(fbPosLoc, fbUvLoc)

        // ============================================================
        // PASS 2: Filmic Contrast + Subtle Highlight Bloom -> Screen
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
        GLES20.glUniform4f(cpVisParamsLoc, brt, trl, cMode.toFloat(), beatHue)
        GLES20.glUniform4f(cpTilt3dLoc, tx, ty, is3dF, spd)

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
            uniform vec4 uVisParams; // x=brightness, y=trailLevel, z=colorMode, w=beatHue
            uniform vec4 uTilt3d;    // x=tiltX, y=tiltY, z=is3dMode, w=speedScale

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

            vec3 applyColorMode(vec3 col, float mode, float beatHue, float beat, float treb) {
                float lum = dot(col, vec3(0.299, 0.587, 0.114));
                if (mode < 0.5) {
                    // 0: RAINBOW — signature palette + smooth music/beat hue drift
                    vec3 hsv = rgb2hsv(col);
                    hsv.x = fract(hsv.x + beatHue * 0.45 + treb * 0.05);
                    hsv.y = clamp(hsv.y * 1.06, 0.0, 1.0);
                    return hsv2rgb(hsv);
                } else if (mode < 1.5) {
                    // 1: BEAT SHIFT — energetic beat-triggered palette rotation
                    vec3 hsv = rgb2hsv(col);
                    hsv.x = fract(hsv.x + beatHue * 1.35 + beat * 0.14);
                    hsv.y = clamp(hsv.y * 1.12, 0.0, 1.0);
                    return hsv2rgb(hsv);
                } else if (mode < 2.5) {
                    // 2: CYBER — neon cyan, electric violet, hot magenta
                    float phase = clamp(lum * 1.15 + beat * 0.18, 0.0, 1.0);
                    vec3 cA = vec3(0.04, 0.88, 1.0);
                    vec3 cB = vec3(0.98, 0.14, 0.78);
                    vec3 cC = vec3(0.65, 0.96, 1.0);
                    vec3 pal = mix(cA, cB, smoothstep(0.08, 0.65, phase));
                    pal = mix(pal, cC, smoothstep(0.68, 1.0, phase));
                    return pal * lum * 1.22;
                } else if (mode < 3.5) {
                    // 3: FIRE — deep crimson, ember orange, solar gold
                    float phase = clamp(lum * 1.25 + beat * 0.12, 0.0, 1.0);
                    vec3 cA = vec3(0.95, 0.10, 0.04);
                    vec3 cB = vec3(1.0, 0.52, 0.05);
                    vec3 cC = vec3(1.0, 0.94, 0.38);
                    vec3 pal = mix(cA, cB, smoothstep(0.05, 0.55, phase));
                    pal = mix(pal, cC, smoothstep(0.55, 0.98, phase));
                    return pal * lum * 1.22;
                } else {
                    // 4: PHOSPHOR — classic CRT emerald green & mint highlight
                    float phase = clamp(lum * 1.2, 0.0, 1.0);
                    vec3 pal = mix(vec3(0.0, 0.88, 0.30), vec3(0.58, 1.0, 0.78), smoothstep(0.45, 0.98, phase));
                    return pal * lum * 1.25;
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

            // Crisp, slow, controlled feedback warp UV & decay (.xy = uv, .z = decay)
            vec3 warpForPreset(float pid, vec2 uv, vec2 p, float t, vec4 a) {
                vec2 c = uv - 0.5;
                float r = length(p);

                if (pid < 0.5) {
                    // 0 (#1): HYPER TUNNEL — dance-floor fog machine + beams with preference-reactive energy waves
                    vec3 col = vec3(0.0);
                    float sp = specAt(abs(angNorm * 2.0 - 1.0));
                    float wv = waveAt(angNorm);
                    float prefBrt = uVisParams.x;
                    float prefTrl = uVisParams.y;
                    float prefSpd = uTilt3d.w;
                    float prefHue = uVisParams.w;

                    // Dance-floor fog machine: layered drifting mist rolling through the tunnel
                    float fog1 = fbmFog(p * 2.2 + vec2(0.0, -t * 0.35), t * 0.9);
                    float fog2 = fbmFog(p * 3.8 - vec2(t * 0.25, t * 0.18), t * 1.2);
                    float fogDensity = clamp((fog1 * 0.65 + fog2 * 0.45) * (0.65 + bass * 0.55), 0.0, 1.0);
                    float floorMist = smoothstep(0.65, -0.85, p.y) * 0.65 + 0.35;

                    // 4 receding sharp octagonal rings
                    for (int i = 0; i < 4; i++) {
                        float fi = float(i);
                        float depth = fract(fi * 0.25 + t * 0.38);
                        float ringR = depth * 1.15 + 0.06;
                        vec2 rp = rot2d(p, t * 0.35 + fi * 0.4);
                        float polyD = abs(sdPolygon(rp, ringR, 8.0));
                        float edge = exp(-polyD * 110.0) * smoothstep(0.05, 0.3, depth) * smoothstep(1.18, 0.75, ringR);
                        vec3 rCol = hsv2rgb(vec3(fract(t * 0.06 + fi * 0.22 + depth * 0.3 + prefHue * 0.25), 0.90, 0.80));
                        col += rCol * edge;
                    }

                    // 8 radial laser beams slicing through the dance-floor fog + energy waves around each beam
                    float beamPhase = (ang + t * 0.35) * 4.0;
                    float spoke = abs(sin(beamPhase));
                    float beamCore = exp(-spoke * (26.0 + r * 36.0)) * smoothstep(0.06, 0.24, r);
                    // Volumetric fog scatter halo around the beams
                    float beamFog = exp(-spoke * (5.5 + r * 6.0)) * fogDensity * floorMist * smoothstep(0.05, 0.30, r) * (0.55 + bass * 0.45);
                    // Preference-reactive helical energy waves rippling around each beam
                    float waveFreq = 10.0 + prefSpd * 8.0 + prefTrl * 4.0;
                    float waveAmp = 0.045 + 0.035 * prefBrt + sp * 0.04;
                    float energyWaveOffset = sin(r * waveFreq - t * (3.2 + prefSpd * 2.2) + beamPhase * 2.0) * waveAmp;
                    float energyWave = exp(-abs(spoke - abs(energyWaveOffset)) * (44.0 + r * 28.0)) * smoothstep(0.10, 0.32, r) * (0.65 + beat * 0.45);

                    vec3 beamCol = hsv2rgb(vec3(fract(0.54 + prefHue * 0.65 + r * 0.18), 0.88, 0.95));
                    vec3 waveCol = hsv2rgb(vec3(fract(0.84 + prefHue * 0.85 - r * 0.22 + t * 0.08), 0.95, 1.0));
                    vec3 fogTint = mix(beamCol, waveCol, fog2) * 0.42;
                    col += beamCol * beamCore * 0.72 + fogTint * beamFog + waveCol * energyWave * 0.78;
                    // Subtle ambient dance-floor fog floor glow
                    col += fogTint * fogDensity * floorMist * 0.18;

                    // Sharp live audio ring
                    float waveR = 0.27 + bass * 0.12 + wv * 0.11 + sp * 0.07;
                    float waveLine = exp(-abs(r - waveR) * 120.0) * (0.85 + beat * 0.35);
                    vec3 wCol = hsv2rgb(vec3(fract(t * 0.09 + angNorm * 0.5), 0.85, 0.95));
                    col += wCol * waveLine;
                    return col;
                } else if (pid < 1.5) {
                    // 1 (#2): LIQUID PLASMA — pure crisp neon topographic isolines (horizontal spectrogram removed)
                    vec2 q = p * (2.8 + bass * 0.6);
                    float v1 = sin(q.x * 1.4 + t * 0.9 + sin(q.y * 1.6 - t * 0.7));
                    float v2 = cos(q.y * 1.5 - t * 0.8 + cos(q.x * 1.3 + t * 0.6));
                    float v3 = sin(length(q) * 2.4 - t * 1.1 + mid * 2.2);
                    float field = (v1 + v2 + v3) * 0.5;
                    float iso = abs(fract(field * 2.8) - 0.5);
                    float line = exp(-iso * 26.0) * (0.72 + treb * 0.38);
                    vec3 c1 = hsv2rgb(vec3(fract(field * 0.25 + t * 0.05 + 0.55), 0.92, 0.86));
                    vec3 fill = hsv2rgb(vec3(fract(field * 0.18 + t * 0.04 + 0.68), 0.95, 0.16));
                    return fill + c1 * line;
                } else if (pid < 2.5) {
                    // 2 (#3): WARP STARFIELD — 10-layer starfield + spiraling outward slip-stream warp tunnel
                    vec3 acc = vec3(0.0);

                    // Spiraling slip-stream tunnel waves radiating outward from center
                    float logR = log(max(r, 0.025));
                    float sp = specAt(abs(angNorm * 2.0 - 1.0));
                    float slip1 = sin(ang * 5.0 - logR * 10.5 + t * (3.2 + bass * 1.4));
                    float slip2 = sin(ang * 3.0 - logR * 6.5 + t * (2.1 + mid * 1.1) + 1.4);
                    float slipRibbon1 = exp(-abs(slip1) * (10.0 + r * 12.0)) * smoothstep(0.05, 0.24, r) * smoothstep(1.55, 0.35, r);
                    float slipRibbon2 = exp(-abs(slip2) * (12.0 + r * 10.0)) * smoothstep(0.06, 0.28, r) * smoothstep(1.55, 0.40, r);
                    // Outward-rushing slip-stream depth pulses
                    float pulseWave = 0.5 + 0.5 * sin(logR * 14.0 - t * (4.5 + bass * 2.0));
                    vec3 slipCol1 = hsv2rgb(vec3(fract(0.55 + logR * 0.12 - t * 0.05), 0.90, 0.78));
                    vec3 slipCol2 = hsv2rgb(vec3(fract(0.78 + angNorm * 0.25 + t * 0.04), 0.88, 0.65));
                    acc += slipCol1 * slipRibbon1 * (0.48 + pulseWave * 0.38 + sp * 0.35);
                    acc += slipCol2 * slipRibbon2 * (0.34 + beat * 0.30);

                    // Subtle deep-space tunnel glow
                    float nebMask = clamp(0.5 + 0.5 * slip1 * slip2, 0.0, 1.0);
                    vec3 nebCol = hsv2rgb(vec3(fract(0.62 + nebMask * 0.18 + t * 0.025), 0.82, 0.10 + mid * 0.08));
                    acc += nebCol * nebMask * smoothstep(1.35, 0.10, r);

                    // 10 crisp depth layers of bright stars with hyper-warp streaks
                    for (int i = 0; i < 10; i++) {
                        float fi = float(i) + 1.0;
                        float sectors = 14.0 + fi * 2.0;
                        float shifted = angNorm * sectors + fi * 2.7;
                        float cellAng = floor(shifted);
                        float h = fract(sin(cellAng * 127.1 + fi * 311.7) * 43758.5453);
                        float h2 = fract(sin(cellAng * 269.5 + fi * 183.3) * 43758.5453);
                        float starR = fract(h + t * (0.22 + h2 * 0.22 + bass * 0.14 + beat * 0.08));
                        // Slight helical slip-stream curve as stars rush outward
                        float starA = ((cellAng - fi * 2.7) + 0.5) / sectors * TAU - PI + starR * 0.32;
                        vec2 radDir = vec2(cos(starA), sin(starA));
                        vec2 starPos = radDir * starR * 1.38;
                        vec2 rel = p - starPos;

                        float d = length(rel);
                        float sz = 0.0055 + starR * 0.011;
                        float twinkle = 0.78 + 0.22 * sin(t * 7.5 + h2 * 28.0);
                        float fadeIn = smoothstep(0.03, 0.22, starR);
                        float pt = exp(-d / sz) * fadeIn * twinkle;

                        float along = dot(rel, radDir);
                        float perp = length(rel - radDir * along);
                        float streakLen = 0.04 + starR * (0.10 + bass * 0.15 + beat * 0.12);
                        float inStreak = smoothstep(-streakLen, 0.0, along) * smoothstep(0.012, -0.002, along);
                        float streak = exp(-perp / (0.0028 + starR * 0.004)) * inStreak * fadeIn * (0.58 + beat * 0.45);

                        float starHue = fract(0.54 + h2 * 0.36 + t * 0.02);
                        float starSat = mix(0.22, 0.78, h);
                        vec3 sCol = hsv2rgb(vec3(starHue, starSat, 0.96));
                        acc += sCol * (pt * 1.15 + streak * 0.80);
                    }

                    // Crisp central slip-stream core portal
                    float hudR = 0.13 + bass * 0.07 + sp * 0.04;
                    float hud = exp(-abs(r - hudR) * 125.0) * (0.55 + beat * 0.45);
                    acc += vec3(0.22, 0.92, 1.0) * hud;
                    return acc;
                } else if (pid < 3.5) {
                    // 3 (#4): INFERNO EQ — high dynamic range flames snapping back to bottom with live flame flicker
                    float cols = 32.0;
                    float colId = floor(uv.x * cols);
                    float colFrac = fract(uv.x * cols);
                    float sp = specAt((colId + 0.5) / cols);
                    // High-contrast dynamic curve: drops nearly to 0 on quiet beats, shoots high on peaks
                    float flicker = 0.82 + 0.18 * sin(t * 15.0 + colId * 2.3) * cos(t * 9.5 - uv.y * 12.0);
                    float barH = (0.02 + pow(clamp(sp, 0.0, 1.0), 1.45) * 0.86) * flicker;
                    // Organic flame sway narrows toward the tip
                    float sway = sin(uv.y * 16.0 - t * 9.0 + colId * 1.7) * 0.09 * smoothstep(0.0, barH + 0.05, uv.y);
                    float flameX = colFrac + sway;
                    float taper = mix(0.10, 0.38, clamp(uv.y / max(barH, 0.05), 0.0, 1.0));
                    float inFlameX = smoothstep(taper, taper + 0.10, flameX) * smoothstep(1.0 - taper, 1.0 - taper - 0.10, flameX);
                    float seg = 0.72 + 0.28 * smoothstep(0.10, 0.24, fract(uv.y * 38.0 - t * 2.2));
                    float bodyMask = smoothstep(barH + 0.03, barH - 0.04, uv.y) * inFlameX * seg;

                    // Hot licking flame tongues & flickering crest
                    float tongueNoise = noise2d(vec2(uv.x * 16.0, uv.y * 9.0 - t * 6.5));
                    float tongueH = barH + 0.14 * sp * tongueNoise;
                    float tongue = smoothstep(tongueH + 0.02, barH - 0.02, uv.y) * step(barH * 0.55, uv.y) * inFlameX * (0.55 + 0.45 * tongueNoise);
                    float cap = exp(-abs(uv.y - barH) * 90.0) * inFlameX * smoothstep(0.03, 0.12, sp);

                    // Rising glowing embers snapping off the flame tips
                    float emberSeed = hash21(vec2(colId, floor(t * 4.5 + colId * 0.37)));
                    float emberY = barH + fract(t * 1.4 + emberSeed) * 0.28 * sp;
                    float ember = exp(-length(vec2((colFrac - 0.5) * 0.5, (uv.y - emberY) * 6.0)) * 22.0) * smoothstep(0.25, 0.65, sp) * 0.9;

                    // Authentic fire temperature gradient: deep crimson -> bright orange -> yellow-white core
                    float hNorm = clamp(uv.y / max(barH + 0.08, 0.12), 0.0, 1.0);
                    vec3 fireCol = mix(
                        vec3(0.95, 0.08, 0.02),
                        mix(vec3(1.0, 0.48, 0.03), vec3(1.0, 0.94, 0.38), hNorm),
                        smoothstep(0.05, 0.78, hNorm)
                    );
                    return fireCol * (bodyMask * 0.80 + tongue * 0.55 + cap * 0.95) + vec3(1.0, 0.86, 0.35) * ember;
                } else if (pid < 4.5) {
                    // 4 (#5): KALEIDOSCOPE — spiraling spin-lag rays, all rings spectrogram-reactive, dynamic IFS fractal
                    float folds = 8.0;
                    // Reversing spin with radial lag/delay: outer rays trail behind when spin direction changes
                    float spinCenter = sin(t * 0.42) * 2.1;
                    float spinDelayed = sin((t - r * 0.68) * 0.42) * 2.1;
                    vec2 rp = rot2d(p, spinDelayed);
                    float kAng = mod(atan(rp.y, rp.x) + PI, TAU / folds);
                    kAng = abs(kAng - PI / folds);
                    vec2 kp = vec2(cos(kAng), sin(kAng)) * r;

                    float spAng = specAt(clamp(kAng * folds / PI, 0.0, 1.0));
                    float spRad = specAt(clamp(r * 1.05, 0.0, 1.0));
                    float wv = waveAt(clamp(kAng * folds / PI, 0.0, 1.0));
                    vec3 col = vec3(0.0);

                    // 1. Dynamic 3-iteration IFS recursive fractal inside each kaleidoscope wedge
                    vec2 fp = kp * (1.85 + bass * 0.35);
                    float fracGlow = 0.0;
                    float fracFill = 0.0;
                    for (int i = 0; i < 3; i++) {
                        float fi = float(i);
                        fp = abs(fp) - vec2(0.30 + bass * 0.08 + fi * 0.04, 0.22 + mid * 0.07);
                        fp = rot2d(fp, spinCenter * 0.35 + fi * 0.55 + beat * 0.32);
                        fp *= 1.42;
                        float dEdge = abs(sdDiamond(fp, vec2(0.38 + spRad * 0.14, 0.26 + treb * 0.10)));
                        fracGlow += exp(-dEdge * (46.0 + fi * 16.0)) * (0.58 - fi * 0.12);
                        fracFill += smoothstep(0.03, -0.09, sdDiamond(fp, vec2(0.32, 0.22))) * (0.10 - fi * 0.02);
                    }
                    vec3 fractalCol = hsv2rgb(vec3(fract(r * 0.52 + t * 0.07 + kAng * 0.6 + spAng * 0.25), 0.94, 0.88));
                    col += fractalCol * (fracGlow + fracFill) * smoothstep(1.28, 0.12, r);

                    // 2. Spiraling outward rays that bend & whip with spin-reversal lag
                    float rayLine = exp(-abs(kp.y) * (115.0 - spRad * 25.0)) * smoothstep(0.07, 0.20, r) * (0.55 + beat * 0.35);
                    float raySub = exp(-abs(sin(kAng * 4.0 + r * 6.0 - t * 1.4)) * 34.0) * smoothstep(0.14, 0.35, r) * 0.28;
                    vec3 rayCol = hsv2rgb(vec3(fract(0.12 + t * 0.06 + r * 0.25), 0.85, 0.96));
                    col += rayCol * (rayLine + raySub);

                    // 3. Center spectrogram star + ALL 3 concentric rings with matching live spectrogram modulation
                    float waveMod = spAng * 0.11 + wv * 0.045 + 0.035 * cos(kAng * 8.0);
                    float r0 = 0.14 + bass * 0.04 + waveMod * 0.95;
                    float r1 = 0.32 + bass * 0.07 + waveMod * 1.05;
                    float r2 = 0.54 + mid * 0.08 + waveMod * 1.15;
                    float r3 = 0.76 + treb * 0.07 + waveMod * 1.00;

                    float ring0 = exp(-abs(r - r0) * 140.0) * (0.90 + beat * 0.35);
                    float ring1 = exp(-abs(r - r1) * 125.0) * (0.82 + beat * 0.28);
                    float ring2 = exp(-abs(r - r2) * 115.0) * (0.76 + mid * 0.30);
                    float ring3 = exp(-abs(r - r3) * 105.0) * (0.68 + treb * 0.30);

                    col += vec3(0.25, 0.96, 1.0) * ring0;
                    col += hsv2rgb(vec3(fract(t * 0.06 + 0.54), 0.92, 0.94)) * ring1;
                    col += hsv2rgb(vec3(fract(t * 0.06 + 0.82), 0.92, 0.90)) * ring2;
                    col += hsv2rgb(vec3(fract(t * 0.06 + 0.16), 0.90, 0.84)) * ring3;
                    return col;
                } else if (pid < 5.5) {
                    // 5: SYNTHWAVE GRID — crisp low-persistence CRT
                    return vec3(uv.x, uv.y - 0.001, 0.68);
                } else if (pid < 6.5) {
                    // 6: BIO HELIX — clean subtle phosphor halo
                    vec2 w = c * 0.993;
                    return vec3(w + 0.5, 0.82);
                } else if (pid < 7.5) {
                    // 7: VORTEX SPIRAL — graceful slow spiral pull
                    float zoom = 0.990 - a.x * 0.006;
                    float swirl = 0.009 + a.y * 0.006 + 0.004 / (r + 0.35);
                    vec2 w = rot2d(c * zoom, swirl);
                    return vec3(w + 0.5, 0.855);
                } else if (pid < 8.5) {
                    // 8: SOLAR CORONA — calm radial flare drift
                    float blast = 0.989 - a.x * 0.006 - a.w * 0.005;
                    vec2 w = rot2d(c * blast, 0.003);
                    return vec3(w + 0.5, 0.84);
                } else if (pid < 9.5) {
                    // 9: LASER MATRIX — clean dark club air persistence
                    return vec3(c * 0.995 + 0.5, 0.78);
                } else if (pid < 10.5) {
                    // 10: STEREO SCOPE — authentic crisp CRT phosphor persistence
                    return vec3(c * 0.997 + 0.5, 0.84);
                } else if (pid < 11.5) {
                    // 11: CYBER RAIN — crisp gentle downward rain trail
                    float drip = 0.005 + a.z * 0.003;
                    return vec3(uv.x, uv.y + drip, 0.82);
                } else {
                    // 12: COSMIC NEBULA — gentle gravitational swirl around the quasar core
                    float zoom = 0.992 - a.x * 0.005 - a.w * 0.003;
                    float swirl = 0.004 + a.y * 0.004 + 0.002 / (r + 0.45);
                    vec2 w = rot2d(c * zoom, swirl);
                    return vec3(w + 0.5, 0.845);
                }
            }

            // Crisp, high-definition geometric & procedural art for all 12 themes
            vec3 renderPreset(float pid, vec2 uv, vec2 p, float aspect, float t, vec4 a) {
                float r = length(p);
                float ang = atan(p.y, p.x);
                float angNorm = (ang + PI) / TAU;
                float bass = a.x;
                float mid = a.y;
                float treb = a.z;
                float beat = a.w;

                if (pid < 0.5) {
                    // 0: HYPER TUNNEL — crisp octagonal wireframe tunnel + live radial waveform
                    vec3 col = vec3(0.0);
                    float sp = specAt(abs(angNorm * 2.0 - 1.0));
                    float wv = waveAt(angNorm);
                    // 4 receding sharp octagonal rings
                    for (int i = 0; i < 4; i++) {
                        float fi = float(i);
                        float depth = fract(fi * 0.25 + t * 0.38);
                        float ringR = depth * 1.15 + 0.06;
                        vec2 rp = rot2d(p, t * 0.35 + fi * 0.4);
                        float polyD = abs(sdPolygon(rp, ringR, 8.0));
                        float edge = exp(-polyD * 115.0) * smoothstep(0.05, 0.3, depth) * smoothstep(1.18, 0.75, ringR);
                        vec3 rCol = hsv2rgb(vec3(fract(t * 0.06 + fi * 0.22 + depth * 0.3), 0.90, 0.82));
                        col += rCol * edge;
                    }
                    // Fine radial tunnel ribs (8 spokes)
                    float spoke = abs(sin((ang + t * 0.35) * 4.0));
                    float ribLine = exp(-spoke * (24.0 + r * 38.0)) * smoothstep(0.08, 0.25, r) * 0.35;
                    col += vec3(0.15, 0.75, 1.0) * ribLine;
                    // Sharp live audio ring
                    float waveR = 0.28 + bass * 0.12 + wv * 0.11 + sp * 0.07;
                    float waveLine = exp(-abs(r - waveR) * 120.0) * (0.85 + beat * 0.35);
                    vec3 wCol = hsv2rgb(vec3(fract(t * 0.09 + angNorm * 0.5), 0.85, 0.95));
                    col += wCol * waveLine;
                    return col;
                } else if (pid < 1.5) {
                    // 1: LIQUID PLASMA — crisp neon topographic isolines on deep obsidian
                    vec2 q = p * (2.8 + bass * 0.6);
                    float v1 = sin(q.x * 1.4 + t * 0.9 + sin(q.y * 1.6 - t * 0.7));
                    float v2 = cos(q.y * 1.5 - t * 0.8 + cos(q.x * 1.3 + t * 0.6));
                    float v3 = sin(length(q) * 2.4 - t * 1.1 + mid * 2.2);
                    float field = (v1 + v2 + v3) * 0.5;
                    // Razor-sharp topographic contour lines
                    float iso = abs(fract(field * 2.8) - 0.5);
                    float line = exp(-iso * 26.0) * (0.65 + treb * 0.35);
                    vec3 c1 = hsv2rgb(vec3(fract(field * 0.25 + t * 0.05 + 0.55), 0.92, 0.82));
                    // Subtle deep indigo ambient fill so dark valleys stay rich
                    vec3 fill = hsv2rgb(vec3(fract(field * 0.18 + t * 0.04 + 0.68), 0.95, 0.14));
                    // Crisp horizontal oscilloscope thread
                    float wy = waveAt(uv.x) * (0.24 + bass * 0.16);
                    float wLine = exp(-abs(p.y - wy) * 130.0) * 0.85;
                    return fill + c1 * line + vec3(0.25, 1.0, 0.85) * wLine;
                } else if (pid < 2.5) {
                    // 2: WARP STARFIELD — rich multi-layer starfield, beat warp streaks & deep-space nebula
                    vec3 acc = vec3(0.0);
                    // Subtle deep-space cosmic nebula so dark space feels rich and reactive
                    float neb1 = sin(p.x * 2.6 + t * 0.25 + sin(p.y * 2.2 - t * 0.18));
                    float neb2 = cos(p.y * 3.1 - t * 0.22 + cos(p.x * 2.4 + t * 0.15));
                    float nebMask = clamp(0.5 + 0.5 * neb1 * neb2, 0.0, 1.0);
                    vec3 nebCol = hsv2rgb(vec3(fract(0.62 + nebMask * 0.18 + t * 0.025), 0.82, 0.11 + mid * 0.10));
                    acc += nebCol * nebMask * smoothstep(1.35, 0.12, r);

                    // 10 crisp depth layers of bright stars with corrected sector-angle math
                    for (int i = 0; i < 10; i++) {
                        float fi = float(i) + 1.0;
                        float sectors = 14.0 + fi * 2.0;
                        float shifted = angNorm * sectors + fi * 2.7;
                        float cellAng = floor(shifted);
                        float h = fract(sin(cellAng * 127.1 + fi * 311.7) * 43758.5453);
                        float h2 = fract(sin(cellAng * 269.5 + fi * 183.3) * 43758.5453);
                        float starR = fract(h + t * (0.20 + h2 * 0.22 + bass * 0.14 + beat * 0.08));
                        float starA = ((cellAng - fi * 2.7) + 0.5) / sectors * TAU - PI;
                        vec2 radDir = vec2(cos(starA), sin(starA));
                        vec2 starPos = radDir * starR * 1.38;
                        vec2 rel = p - starPos;

                        // Crisp pinpoint core + twinkle
                        float d = length(rel);
                        float sz = 0.0055 + starR * 0.011;
                        float twinkle = 0.78 + 0.22 * sin(t * 7.5 + h2 * 28.0);
                        float fadeIn = smoothstep(0.03, 0.22, starR);
                        float pt = exp(-d / sz) * fadeIn * twinkle;

                        // Beat-reactive radial hyper-warp streak trailing inward behind each star
                        float along = dot(rel, radDir);
                        float perp = length(rel - radDir * along);
                        float streakLen = 0.035 + starR * (0.09 + bass * 0.14 + beat * 0.12);
                        float inStreak = smoothstep(-streakLen, 0.0, along) * smoothstep(0.012, -0.002, along);
                        float streak = exp(-perp / (0.0028 + starR * 0.004)) * inStreak * fadeIn * (0.55 + beat * 0.45);

                        // Rich starlight temperatures (ice blue, crisp white, cyan, warm gold)
                        float starHue = fract(0.54 + h2 * 0.36 + t * 0.02);
                        float starSat = mix(0.22, 0.78, h);
                        vec3 sCol = hsv2rgb(vec3(starHue, starSat, 0.96));
                        acc += sCol * (pt * 1.15 + streak * 0.78);
                    }

                    // Crisp central audio-reactive warp portal ring + 6 HUD ticks
                    float sp = specAt(abs(angNorm * 2.0 - 1.0));
                    float hudR = 0.15 + bass * 0.08 + sp * 0.04;
                    float hud = exp(-abs(r - hudR) * 125.0) * (0.48 + beat * 0.45);
                    float ticks = exp(-abs(sin((ang + t * 0.4) * 3.0)) * 55.0) *
                        smoothstep(hudR - 0.02, hudR + 0.01, r) * smoothstep(hudR + 0.08, hudR + 0.02, r) * 0.55;
                    acc += vec3(0.20, 0.90, 1.0) * (hud + ticks);
                    return acc;
                } else if (pid < 3.5) {
                    // 3: INFERNO EQ — crisp 32-column segmented spectrum + sharp rising embers/flames
                    float cols = 32.0;
                    float colId = floor(uv.x * cols);
                    float colFrac = fract(uv.x * cols);
                    float sp = specAt((colId + 0.5) / cols);
                    float barH = 0.06 + sp * 0.62;
                    // Crisp gap between bars & horizontal LED segments
                    float inBarX = smoothstep(0.12, 0.18, colFrac) * smoothstep(0.88, 0.82, colFrac);
                    float seg = smoothstep(0.12, 0.22, fract(uv.y * 42.0));
                    float barBody = step(uv.y, barH) * inBarX * seg;
                    // Sharp glowing crest cap at top of each bar
                    float cap = exp(-abs(uv.y - barH) * 95.0) * inBarX;
                    // Fine licking flame wisps above the bar tips
                    float wispWave = sin(uv.x * 48.0 + t * 4.0) * cos(uv.y * 18.0 - t * 3.2);
                    float wispH = barH + 0.16 * sp * (0.5 + 0.5 * wispWave);
                    float wisp = exp(-abs(uv.y - wispH) * 65.0) * smoothstep(0.0, 0.25, sp) * 0.55;
                    // Deep rich fire palette: crimson -> ember orange -> gold tip (never washed white)
                    vec3 fireCol = mix(
                        vec3(0.95, 0.14, 0.04),
                        mix(vec3(1.0, 0.55, 0.05), vec3(1.0, 0.88, 0.25), clamp(uv.y * 1.4, 0.0, 1.0)),
                        clamp(uv.y * 1.6, 0.0, 1.0)
                    );
                    return fireCol * (barBody * 0.68 + cap * 0.95 + wisp);
                } else if (pid < 4.5) {
                    // 4: KALEIDOSCOPE — razor-sharp 8-fold stained-glass geometric mandala
                    float folds = 8.0;
                    vec2 rp = rot2d(p, t * 0.18);
                    float kAng = mod(atan(rp.y, rp.x) + PI, TAU / folds);
                    kAng = abs(kAng - PI / folds);
                    vec2 kp = vec2(cos(kAng), sin(kAng)) * r;

                    float sp = specAt(clamp(r * 1.1, 0.0, 1.0));
                    float wv = waveAt(clamp(kAng * folds / PI, 0.0, 1.0));
                    vec3 col = vec3(0.0);

                    // 1. Sharp nested geometric polygons (hexagon + rotated octagon)
                    float hexD = abs(sdPolygon(rot2d(p, -t * 0.25), 0.24 + bass * 0.09, 6.0));
                    float octD = abs(sdPolygon(rot2d(p, t * 0.20), 0.48 + mid * 0.11, 8.0));
                    float outerD = abs(sdPolygon(rot2d(p, -t * 0.12), 0.74 + treb * 0.08, 12.0));
                    col += hsv2rgb(vec3(fract(t * 0.05 + 0.52), 0.92, 0.92)) * exp(-hexD * 135.0);
                    col += hsv2rgb(vec3(fract(t * 0.05 + 0.82), 0.92, 0.88)) * exp(-octD * 125.0);
                    col += hsv2rgb(vec3(fract(t * 0.05 + 0.15), 0.90, 0.80)) * exp(-outerD * 115.0);

                    // 2. Crisp repeating mirrored diamond lattice inside each wedge
                    vec2 cell = fract(kp * 3.8 - vec2(t * 0.25, 0.0)) - 0.5;
                    float diaD = abs(sdDiamond(cell, vec2(0.32 + sp * 0.14, 0.22 + mid * 0.10)));
                    float diaEdge = exp(-diaD * 75.0) * smoothstep(1.15, 0.18, r);
                    // Subtle dark jewel tint inside diamonds
                    float diaFill = smoothstep(0.02, -0.08, sdDiamond(cell, vec2(0.30, 0.20))) * 0.18;
                    vec3 jewelCol = hsv2rgb(vec3(fract(r * 0.55 + t * 0.06 + kAng * 0.4), 0.95, 0.85));
                    col += jewelCol * (diaEdge * 0.85 + diaFill);

                    // 3. Sharp radial mirror spokes + inner audio star
                    float spokeLine = exp(-abs(kp.y) * 140.0) * smoothstep(0.08, 0.22, r) * 0.45;
                    float starR = 0.15 + sp * 0.14 + wv * 0.05 + 0.05 * cos(kAng * 8.0);
                    float starEdge = exp(-abs(r - starR) * 145.0) * (0.85 + beat * 0.3);
                    col += vec3(0.95, 0.82, 0.35) * spokeLine + vec3(0.25, 0.95, 1.0) * starEdge;
                    return col;
                } else if (pid < 5.5) {
                    // 5: SYNTHWAVE GRID — ultra-crisp neon horizon, sliced sun & FFT wireframe peaks
                    vec3 col = vec3(0.02, 0.01, 0.06);
                    float horizon = 0.50;
                    if (uv.y < horizon) {
                        float depth = 0.26 / max(horizon - uv.y, 0.01);
                        float gx = (uv.x - 0.5) * depth * aspect;
                        float gz = depth + t * (1.4 + bass * 0.7);
                        float lx = abs(fract(gx * 0.9) - 0.5);
                        float lz = abs(fract(gz * 0.5) - 0.5);
                        float gridX = exp(-lx * 48.0);
                        float gridZ = exp(-lz * 42.0);
                        float grid = max(gridX, gridZ);
                        float fade = smoothstep(horizon, horizon - 0.18, uv.y);
                        vec3 gridCol = mix(vec3(0.0, 0.90, 1.0), vec3(0.95, 0.12, 0.68), clamp(uv.y * 1.8, 0.0, 1.0));
                        col += gridCol * grid * fade * (0.78 + beat * 0.25);
                    } else {
                        vec2 sp = vec2((uv.x - 0.5) * aspect, uv.y - (horizon + 0.17));
                        float sr = length(sp);
                        float sunR = 0.20 + bass * 0.025;
                        float sunMask = smoothstep(sunR + 0.005, sunR - 0.004, sr);
                        float slices = step(0.22, fract((uv.y - horizon) * 28.0 - t * 0.25)) + step(horizon + 0.23, uv.y);
                        vec3 sunCol = mix(vec3(0.95, 0.12, 0.48), vec3(1.0, 0.82, 0.18), clamp((uv.y - horizon) * 3.1, 0.0, 1.0));
                        col += sunCol * sunMask * clamp(slices, 0.0, 1.0) * 0.88;
                        col += vec3(0.95, 0.18, 0.55) * exp(-sr * 8.5) * 0.28;
                    }
                    // Crisp horizon laser line & FFT mountain wireframe
                    float hLine = exp(-abs(uv.y - horizon) * 160.0) * 0.75;
                    float mH = horizon + specAt(abs(uv.x * 2.0 - 1.0)) * 0.20;
                    float mLine = exp(-abs(uv.y - mH) * 130.0) * 0.92;
                    col += vec3(1.0, 0.15, 0.75) * hLine + vec3(0.10, 0.98, 0.85) * mLine;
                    return col;
                } else if (pid < 6.5) {
                    // 6: BIO HELIX — crisp 3D double helix with sharp nucleotide rungs & node beads
                    float x = uv.x * TAU * 1.8 - t * 1.2;
                    float sp = specAt(uv.x);
                    float amp = 0.24 + bass * 0.10 + sp * 0.09;
                    float y1 = sin(x) * amp;
                    float y2 = -sin(x) * amp;
                    float z1 = cos(x);
                    float z2 = -cos(x);
                    float g1 = exp(-abs(p.y - y1) * (105.0 - z1 * 22.0)) * (0.62 + 0.38 * z1);
                    float g2 = exp(-abs(p.y - y2) * (105.0 - z2 * 22.0)) * (0.62 + 0.38 * z2);
                    // Crisp thin base-pair rungs
                    float rungDist = abs(fract(uv.x * 18.0 - t * 0.18) - 0.5);
                    float rungLine = exp(-rungDist * 38.0);
                    float between = step(min(y1, y2), p.y) * step(p.y, max(y1, y2));
                    float rung = rungLine * between * (0.35 + sp * 0.60);
                    // Crisp glowing node beads where rungs meet strands
                    float node1 = rungLine * exp(-abs(p.y - y1) * 65.0) * 0.85;
                    float node2 = rungLine * exp(-abs(p.y - y2) * 65.0) * 0.85;
                    vec3 c1 = vec3(0.05, 0.95, 0.72);
                    vec3 c2 = vec3(0.98, 0.20, 0.72);
                    vec3 cR = hsv2rgb(vec3(fract(uv.x * 0.8 + t * 0.05), 0.78, 0.82));
                    return c1 * (g1 + node1 * 0.6) + c2 * (g2 + node2 * 0.6) + cR * rung;
                } else if (pid < 7.5) {
                    // 7: VORTEX SPIRAL — crisp thin 6-arm logarithmic galaxy lattice on deep obsidian
                    float arms = 6.0;
                    float sp = specAt(clamp(r * 0.85, 0.0, 1.0));
                    float spiralPhase = ang * arms + log(max(r, 0.02)) * 9.5 - t * (1.8 + bass * 0.6);
                    float armDist = abs(sin(spiralPhase * 0.5));
                    float armLine = exp(-armDist * 18.0) * smoothstep(1.25, 0.12, r) * smoothstep(0.04, 0.14, r) * (0.65 + sp * 0.45);
                    // Concentric fine geometric ring ticks
                    float ringDist = abs(fract(r * 5.0 - t * 0.35) - 0.5);
                    float ringLine = exp(-ringDist * 32.0) * smoothstep(0.08, 0.22, r) * (0.28 + mid * 0.35);
                    // Small crisp dark-edged vortex core
                    float coreRing = exp(-abs(r - (0.09 + bass * 0.03)) * 120.0) * (0.85 + beat * 0.35);
                    vec3 armCol = hsv2rgb(vec3(fract(angNorm + r * 0.45 - t * 0.06), 0.90, 0.86));
                    vec3 ringCol = hsv2rgb(vec3(fract(0.55 + r * 0.3 + t * 0.04), 0.85, 0.75));
                    return armCol * armLine + ringCol * ringLine + vec3(0.95, 0.85, 0.45) * coreRing;
                } else if (pid < 8.5) {
                    // 8: SOLAR CORONA — crisp dark eclipsing disk + razor-sharp golden/crimson coronal arcs
                    float sp = specAt(abs(angNorm * 2.0 - 1.0));
                    float moonR = 0.24 + bass * 0.03;
                    float coronaR = moonR + 0.04 + sp * 0.26 + 0.025 * sin(ang * 9.0 + t * 1.4);
                    // Crisp fiery rim around dark eclipse disk
                    float rim = exp(-abs(r - moonR) * 110.0) * (0.95 + beat * 0.35);
                    // Sharp audio-reactive outer coronal filaments
                    float outerArc = exp(-abs(r - coronaR) * 85.0) * (0.75 + sp * 0.45);
                    float rays = pow(max(0.5 + 0.5 * sin(ang * 18.0 + t * 0.9 + sin(r * 10.0 - t)), 0.0001), 10.0) *
                        smoothstep(moonR, moonR + 0.05, r) * exp(-max(r - moonR, 0.0) * 4.8) * (0.45 + treb * 0.65);
                    // Jet-black eclipsing moon interior so center NEVER blows out to white
                    float outsideMoon = smoothstep(moonR - 0.008, moonR + 0.006, r);
                    vec3 rimCol = vec3(1.0, 0.78, 0.22);
                    vec3 flareCol = mix(vec3(1.0, 0.35, 0.04), vec3(0.88, 0.08, 0.28), clamp((r - moonR) * 2.2, 0.0, 1.0));
                    return (rimCol * rim + flareCol * (outerArc + rays)) * outsideMoon;
                } else if (pid < 9.5) {
                    // 9: LASER MATRIX — razor-thin crisp club laser beams with geometric nodes
                    vec3 acc = vec3(0.0);
                    for (int i = 0; i < 6; i++) {
                        float fi = float(i);
                        float originX = (fi / 5.0 - 0.5) * 1.35;
                        vec2 orig = vec2(originX, -0.68);
                        float sweep = sin(t * (0.75 + fi * 0.14) + fi * 1.05) * 0.85;
                        vec2 dir = normalize(vec2(sin(sweep), cos(sweep)));
                        vec2 rel = p - orig;
                        float proj = dot(rel, dir);
                        float perp = length(rel - dir * max(proj, 0.0));
                        float sp = specAt(fi / 6.0);
                        // Razor-thin beam core + volumetric dance-floor fog scatter + preference-reactive energy waves
                        float fogM = fbmFog(p * 2.5 + vec2(fi * 0.7, -t * 0.35), t);
                        float beam = exp(-perp * (145.0 - sp * 35.0)) * smoothstep(-0.02, 0.12, proj) * (0.58 + sp * 0.55 + beat * 0.25);
                        float fogGlow = exp(-perp * 11.0) * fogM * smoothstep(-0.02, 0.18, proj) * (0.32 + bass * 0.30);
                        float eWaveOff = sin(proj * (12.0 + uTilt3d.w * 7.0) - t * (3.5 + uTilt3d.w * 2.0) + fi) * (0.025 + uVisParams.x * 0.018);
                        float eWave = exp(-abs(perp - abs(eWaveOff)) * 95.0) * smoothstep(0.05, 0.20, proj) * (0.48 + sp * 0.45);
                        vec3 bCol = hsv2rgb(vec3(fract(fi * 0.16 + t * 0.04 + uVisParams.w * 0.4), 0.94, 0.92));
                        acc += bCol * (beam + fogGlow + eWave * 0.75);
                    }
                    // Subtle horizontal scanner bar
                    float scanY = sin(t * 0.9) * 0.45;
                    float scanLine = exp(-abs(p.y - scanY) * 140.0) * (0.28 + mid * 0.35);
                    acc += vec3(0.15, 0.95, 1.0) * scanLine;
                    return acc;
                } else if (pid < 10.5) {
                    // 10: STEREO SCOPE — crisp hairline XY Lissajous CRT oscilloscope + faint graticule
                    vec3 acc = vec3(0.0);
                    // Faint authentic oscilloscope graticule grid
                    float gx = exp(-abs(fract(p.x * 3.0 + 0.5) - 0.5) * 90.0);
                    float gy = exp(-abs(fract(p.y * 3.0 + 0.5) - 0.5) * 90.0);
                    float axis = max(exp(-abs(p.x) * 120.0), exp(-abs(p.y) * 120.0));
                    acc += vec3(0.0, 0.22, 0.10) * max(gx, gy) * 0.45 + vec3(0.0, 0.38, 0.18) * axis * 0.55;

                    // Crisp XY Lissajous beam sampled across 32 stereo pairs
                    float minDist = 10.0;
                    for (int i = 0; i < 32; i++) {
                        float u = float(i) / 31.0;
                        vec2 pt = vec2(waveLAt(u), waveRAt(u)) * (0.68 + bass * 0.14);
                        float d = length(p - pt);
                        if (d < minDist) minDist = d;
                    }
                    float beam = exp(-minDist * 115.0) * (0.95 + beat * 0.3);
                    float core = exp(-minDist * 220.0) * 0.55;
                    // Thin L/R horizontal traces top/bottom
                    float ly = waveLAt(uv.x) * 0.22 + 0.48;
                    float ry = waveRAt(uv.x) * 0.22 - 0.48;
                    float traces = (exp(-abs(p.y - ly) * 135.0) + exp(-abs(p.y - ry) * 135.0)) * 0.42;
                    vec3 phosphor = mix(vec3(0.0, 0.98, 0.38), vec3(0.10, 0.92, 1.0), treb * 0.7);
                    acc += phosphor * (beam + traces) + vec3(0.75, 1.0, 0.85) * core;
                    return acc;
                } else if (pid < 11.5) {
                    // 11: CYBER RAIN — crisp thin digital rain streams with glowing emerald heads
                    float cols = 42.0;
                    float colId = floor(uv.x * cols);
                    float colFrac = fract(uv.x * cols);
                    float h = fract(sin(colId * 91.7 + 13.3) * 43758.5453);
                    float sp = specAt(colId / cols);
                    float fall = fract(h + t * (0.22 + h * 0.32 + bass * 0.14));
                    float headY = 1.0 - fall;
                    float dy = uv.y - headY;
                    float colMask = smoothstep(0.32, 0.08, abs(colFrac - 0.5));
                    float head = exp(-abs(dy) * 95.0) * colMask;
                    float trail = smoothstep(0.24 + sp * 0.22, 0.0, dy) * step(0.0, dy) * colMask;
                    float glyph = step(0.38, fract(sin(floor(uv.y * 56.0) * 19.1 + colId * 7.3 + floor(t * 5.0)) * 4375.5));
                    vec3 rainCol = mix(vec3(0.0, 0.92, 0.32), vec3(0.0, 0.78, 0.98), sp);
                    return vec3(0.72, 1.0, 0.82) * head * (0.85 + beat * 0.25) + rainCol * trail * (0.22 + glyph * 0.55) * (0.50 + sp * 0.65);
                } else {
                    // 12: COSMIC NEBULA — reactive emission nebulae, quasar accretion disk, twin jets & supernova ring
                    vec3 acc = vec3(0.0);

                    // 1. Multi-octave domain-warped emission nebula clouds + crisp ionized gas filaments
                    vec2 q = rot2d(p, t * 0.06) * 1.9;
                    float n1 = sin(q.x * 1.5 + t * 0.35 + sin(q.y * 1.7 - t * 0.28));
                    float n2 = cos(q.y * 1.8 - t * 0.30 + cos(q.x * 1.6 + t * 0.24));
                    float n3 = sin((q.x + q.y) * 2.4 + n1 * 1.4 - t * 0.42);
                    float cloud = clamp(0.5 + 0.5 * (n1 * 0.45 + n2 * 0.35 + n3 * 0.20), 0.0, 1.0);
                    float dustLane = smoothstep(0.30, 0.72, cloud);
                    float filament = exp(-abs(fract(cloud * 2.4 + mid * 0.35) - 0.5) * 16.0) * (0.45 + treb * 0.55);

                    vec3 nebDeep = mix(vec3(0.14, 0.02, 0.34), vec3(0.02, 0.24, 0.42), clamp(0.5 + 0.5 * n2, 0.0, 1.0));
                    vec3 nebGlow = mix(vec3(0.88, 0.14, 0.58), vec3(0.10, 0.86, 0.95), clamp(0.5 + 0.5 * n3, 0.0, 1.0));
                    acc += nebDeep * dustLane * (0.42 + mid * 0.32) + nebGlow * filament * 0.58;

                    // 2. Tilted quasar accretion disk & twin relativistic jets reacting to bass/spectrum
                    vec2 dp = rot2d(p, 0.42 + sin(t * 0.18) * 0.14);
                    vec2 diskP = vec2(dp.x, dp.y * 3.1);
                    float diskR = length(diskP);
                    float diskAng = atan(diskP.y, diskP.x);
                    float sp = specAt(clamp((diskR - 0.14) * 1.15, 0.0, 1.0));
                    float swirlBands = 0.5 + 0.5 * sin(diskR * 28.0 - t * 2.2 + diskAng * 2.0);
                    float diskMask = smoothstep(0.15, 0.21, diskR) * smoothstep(0.95, 0.28, diskR);
                    float diskLine = exp(-abs(dp.y) * (24.0 - bass * 6.0)) * diskMask * (0.52 + sp * 0.65 + swirlBands * 0.32);
                    vec3 diskCol = mix(vec3(1.0, 0.68, 0.18), vec3(0.95, 0.16, 0.62), clamp((diskR - 0.18) * 1.4, 0.0, 1.0));
                    acc += diskCol * diskLine;

                    // Twin relativistic quasar jets perpendicular to the disk
                    float jetCore = exp(-abs(dp.x) * (58.0 + abs(dp.y) * 28.0));
                    float jetLen = 0.45 + bass * 0.42 + beat * 0.30;
                    float jetMask = smoothstep(0.12, 0.20, abs(dp.y)) * smoothstep(jetLen + 0.25, 0.18, abs(dp.y));
                    acc += vec3(0.22, 0.88, 1.0) * jetCore * jetMask * (0.65 + beat * 0.55);

                    // 3. Expanding supernova shockwave ring pulsing on beats
                    float shockR = fract(t * 0.15) * 1.25 + 0.16;
                    float shock = exp(-abs(r - shockR) * 85.0) * smoothstep(1.30, 0.35, shockR) * (0.42 + beat * 0.65);
                    vec3 shockCol = hsv2rgb(vec3(fract(0.54 + shockR * 0.35 + t * 0.04), 0.85, 0.92));
                    acc += shockCol * shock;

                    // 4. Crisp background star cluster & twinkling pulsars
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
                        float twinkle = 0.65 + 0.35 * sin(t * (5.0 + h2 * 6.0) + h * 30.0) + treb * 0.35;
                        float pt = exp(-d / (0.0045 + h2 * 0.005)) * twinkle;
                        vec3 sCol = hsv2rgb(vec3(fract(0.55 + h2 * 0.42), 0.35, 0.95));
                        acc += sCol * pt * 0.85;
                    }

                    // 5. Jet-black event horizon + razor-sharp photon ring (prevents center white-out)
                    float ehR = 0.13 + bass * 0.025;
                    float outsideHole = smoothstep(ehR - 0.007, ehR + 0.006, r);
                    float photonRing = exp(-abs(r - ehR) * 120.0) * (0.95 + beat * 0.45);
                    acc = acc * outsideHole + vec3(1.0, 0.82, 0.38) * photonRing;
                    return acc;
                }
            }

            void main() {
                float aspect = uRes.x / max(uRes.y, 1.0);
                vec2 p = (vUv - 0.5) * vec2(aspect, 1.0) * 2.0;
                vec2 uvWarp = vUv;

                // True 3D perspective camera tilt when 3D Mode is enabled
                if (uTilt3d.z > 0.5) {
                    float tx = uTilt3d.x;
                    float ty = uTilt3d.y;
                    float perspZ = clamp(1.0 + p.x * tx * 0.36 + p.y * ty * 0.36, 0.55, 1.75);
                    p = (p + vec2(tx * 0.38, ty * 0.34)) / perspZ;
                    uvWarp = clamp(vUv + vec2(tx, ty) * 0.014, vec2(0.002), vec2(0.998));
                }

                // Blend warp fields smoothly during preset crossfade
                vec3 wNew = warpForPreset(uPreset, uvWarp, p, uTime, uAudio);
                vec3 warp = wNew;
                if (uBlend < 0.999) {
                    vec3 wOld = warpForPreset(uPrevPreset, vUv, p, uTime, uAudio);
                    warp = mix(wOld, wNew, uBlend);
                }

                // Single crisp bilinear feedback lookup (no cumulative multi-frame blur)
                vec2 fUv = clamp(warp.xy, vec2(0.001), vec2(0.999));
                vec3 prevC = texture2D(uPrevTex, fUv).rgb;
                float effectiveDecay = clamp(warp.z * uVisParams.y, 0.50, 0.935);
                vec3 decayed = prevC * effectiveDecay;

                // Render live geometric/procedural art
                vec3 artNew = renderPreset(uPreset, vUv, p, aspect, uTime, uAudio);
                vec3 art = artNew;
                if (uBlend < 0.999) {
                    vec3 artOld = renderPreset(uPrevPreset, vUv, p, aspect, uTime, uAudio);
                    art = mix(artOld, artNew, uBlend);
                }

                // Apply live musical color mode & beat-driven hue shift
                art = applyColorMode(art, uVisParams.z, uVisParams.w, uAudio.w, uAudio.z);

                // Contrast-preserving blend: prevents 60fps white-out while keeping vivid neon glow
                vec3 outCol = max(decayed, art) + min(decayed, art) * 0.20;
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
            uniform vec4 uVisParams; // x=brightness, y=trailLevel, z=colorMode, w=beatHue
            uniform vec4 uTilt3d;    // x=tiltX, y=tiltY, z=is3dMode, w=speedScale

            void main() {
                vec2 px = 1.0 / max(uRes, vec2(1.0));
                float beat = uAudio.w;

                // Subtle beat-driven + 3D-tilt RGB chromatic depth split
                vec2 tiltOff = uTilt3d.z > 0.5 ? vec2(uTilt3d.x, uTilt3d.y) * 0.0045 : vec2(0.0);
                vec2 dir = (vUv - 0.5) * (0.001 + beat * 0.0035) + tiltOff;
                float r = texture2D(uSceneTex, clamp(vUv + dir, 0.0, 1.0)).r;
                float g = texture2D(uSceneTex, vUv).g;
                float b = texture2D(uSceneTex, clamp(vUv - dir, 0.0, 1.0)).b;
                vec3 base = vec3(r, g, b);

                // Refined highlight-only 4-tap bloom (never floods dark regions or washes to white)
                vec2 off = px * 2.2;
                vec3 bloom = (
                    texture2D(uSceneTex, clamp(vUv + vec2(off.x, 0.0), 0.0, 1.0)).rgb +
                    texture2D(uSceneTex, clamp(vUv - vec2(off.x, 0.0), 0.0, 1.0)).rgb +
                    texture2D(uSceneTex, clamp(vUv + vec2(0.0, off.y), 0.0, 1.0)).rgb +
                    texture2D(uSceneTex, clamp(vUv - vec2(0.0, off.y), 0.0, 1.0)).rgb
                ) * 0.25;

                vec3 col = base + max(bloom - 0.54, 0.0) * (0.28 + beat * 0.14);

                // Subtle CRT scanline texture on Synthwave Grid (5), Stereo Scope (10), Cyber Rain (11)
                if (abs(uPreset - 5.0) < 0.5 || abs(uPreset - 10.0) < 0.5 || abs(uPreset - 11.0) < 0.5) {
                    float scan = 0.93 + 0.07 * sin(vUv.y * uRes.y * 1.4);
                    col *= scan;
                }

                // Soft vignette + user BRIGHTNESS preference + rich filmic contrast curve
                float vig = 1.0 - dot(vUv - 0.5, vUv - 0.5) * 0.36;
                col *= clamp(vig, 0.70, 1.0) * uVisParams.x;
                col = col / (col + vec3(0.30)) * 1.30;
                col = pow(max(clamp(col, 0.0, 1.0), vec3(0.0001)), vec3(1.10));

                gl_FragColor = vec4(col, 1.0);
            }
        """
    }
}
