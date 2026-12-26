package com.retroamp.player.ui

import android.util.Log
import android.graphics.SurfaceTexture
import android.opengl.GLES11Ext
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.os.Handler
import android.os.Looper
import android.view.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.Player
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.util.concurrent.atomic.AtomicBoolean
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

/**
 * OpenGL ES 2.0 3D Concave Video Theater View.
 * Wraps live ExoPlayer video frames onto an IMAX-style curved concave cylindrical surface
 * with real-time 2.5D luminance depth parallax and guaranteed edge-to-edge coverage.
 */
@Composable
fun ConcaveVideoView(
    player: Player,
    videoAspect: Float,
    tiltX: Float,
    tiltY: Float,
    curveDepth: Float,
    fillMode: Int = 1,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    val currentPlayer = rememberUpdatedState(player)
    val renderer = remember {
        ConcaveVideoGlRenderer(
            onSurfaceCreatedOnMain = { surface ->
                currentPlayer.value.setVideoSurface(surface)
            },
            mainHandler = mainHandler
        )
    }

    val glView = remember {
        GLSurfaceView(context).apply {
            setEGLContextClientVersion(2)
            setRenderer(renderer)
            renderMode = GLSurfaceView.RENDERMODE_WHEN_DIRTY
            renderer.onRequestRender = { requestRender() }
        }
    }

    renderer.videoAspect = videoAspect
    renderer.tiltX = tiltX
    renderer.tiltY = tiltY
    renderer.curveDepth = curveDepth
    renderer.fillMode = fillMode
    LaunchedEffect(videoAspect, tiltX, tiltY, curveDepth, fillMode) {
        glView.requestRender()
    }

    @Suppress("DEPRECATION")
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(player, glView, lifecycleOwner) {
        renderer.attachExistingSurfaceIfReady { surface ->
            player.setVideoSurface(surface)
        }
        var isResumed = false
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    if (!isResumed) {
                        isResumed = true
                        glView.onResume()
                        glView.requestRender()
                    }
                }
                Lifecycle.Event.ON_PAUSE -> {
                    if (isResumed) {
                        isResumed = false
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
            renderer.detachAndRelease { surface ->
                player.clearVideoSurface(surface)
            }
        }
    }

    AndroidView(
        factory = { glView },
        modifier = modifier
    )
}

private class ConcaveVideoGlRenderer(
    private val onSurfaceCreatedOnMain: (Surface) -> Unit,
    private val mainHandler: Handler
) : GLSurfaceView.Renderer {

    @Volatile var videoAspect: Float = 16f / 9f
    @Volatile var tiltX: Float = 0f
    @Volatile var tiltY: Float = 0f
    @Volatile var curveDepth: Float = 1.0f
    @Volatile var fillMode: Int = 1
    @Volatile var onRequestRender: (() -> Unit)? = null

    private var viewWidth: Int = 1080
    private var viewHeight: Int = 1920

    private var program: Int = 0
    private var oesTexId: Int = 0
    private var surfaceTexture: SurfaceTexture? = null
    private var videoSurface: Surface? = null
    private val frameAvailable = AtomicBoolean(false)
    private val released = AtomicBoolean(false)

    private val stMatrix = FloatArray(16).apply { Matrix.setIdentityM(this, 0) }

    private var aPosLoc: Int = -1
    private var aUvLoc: Int = -1
    private var uVideoTexLoc: Int = -1
    private var uTexMatrixLoc: Int = -1
    private var uVideoAspectLoc: Int = -1
    private var uViewAspectLoc: Int = -1
    private var uTiltLoc: Int = -1
    private var uCurveDepthLoc: Int = -1
    private var uFillModeLoc: Int = -1

    private val quadBuffer: FloatBuffer = ByteBuffer.allocateDirect(4 * 4 * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()
        .apply {
            // x, y, u, v (triangle strip)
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

    fun attachExistingSurfaceIfReady(attach: (Surface) -> Unit) {
        released.set(false)
        val s = videoSurface
        if (s != null && s.isValid) {
            try { attach(s) } catch (e: Throwable) { Log.w("ConcaveVideoRenderer", "Ignoring GL cleanup error: ${e.message}") }
            onRequestRender?.invoke()
        }
    }

    fun detachAndRelease(clearOnPlayer: (Surface) -> Unit) {
        released.set(true)
        val s = videoSurface
        videoSurface = null
        val st = surfaceTexture
        surfaceTexture = null
        if (s != null) {
            try { clearOnPlayer(s) } catch (e: Throwable) { Log.w("ConcaveVideoRenderer", "Ignoring GL cleanup error: ${e.message}") }
            try { s.release() } catch (e: Throwable) { Log.w("ConcaveVideoRenderer", "Ignoring GL cleanup error: ${e.message}") }
        }
        if (st != null) {
            try { st.release() } catch (e: Throwable) { Log.w("ConcaveVideoRenderer", "Ignoring GL cleanup error: ${e.message}") }
        }
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        // Release any previous surface/texture resources on EGL context recreation
        videoSurface?.let { try { it.release() } catch (e: Throwable) { Log.w("ConcaveVideoRenderer", "Ignoring GL cleanup error: ${e.message}") } }
        videoSurface = null
        surfaceTexture?.let { try { it.release() } catch (e: Throwable) { Log.w("ConcaveVideoRenderer", "Ignoring GL cleanup error: ${e.message}") } }
        surfaceTexture = null
        if (oesTexId != 0) {
            try { GLES20.glDeleteTextures(1, intArrayOf(oesTexId), 0) } catch (e: Throwable) { Log.w("ConcaveVideoRenderer", "Ignoring GL cleanup error: ${e.message}") }
            oesTexId = 0
        }
        if (program != 0) {
            try { GLES20.glDeleteProgram(program) } catch (e: Throwable) { Log.w("ConcaveVideoRenderer", "Ignoring GL cleanup error: ${e.message}") }
            program = 0
        }
        GLES20.glClearColor(0f, 0f, 0f, 1f)
        program = buildProgram(VERTEX_SHADER, FRAGMENT_SHADER)
        if (program == 0) return

        aPosLoc = GLES20.glGetAttribLocation(program, "aPos")
        aUvLoc = GLES20.glGetAttribLocation(program, "aUv")
        uVideoTexLoc = GLES20.glGetUniformLocation(program, "uVideoTex")
        uTexMatrixLoc = GLES20.glGetUniformLocation(program, "uTexMatrix")
        uVideoAspectLoc = GLES20.glGetUniformLocation(program, "uVideoAspect")
        uViewAspectLoc = GLES20.glGetUniformLocation(program, "uViewAspect")
        uTiltLoc = GLES20.glGetUniformLocation(program, "uTilt")
        uCurveDepthLoc = GLES20.glGetUniformLocation(program, "uCurveDepth")
        uFillModeLoc = GLES20.glGetUniformLocation(program, "uFillMode")

        val texIds = IntArray(1)
        GLES20.glGenTextures(1, texIds, 0)
        oesTexId = texIds[0]
        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, oesTexId)
        GLES20.glTexParameteri(
            GLES11Ext.GL_TEXTURE_EXTERNAL_OES,
            GLES20.GL_TEXTURE_MIN_FILTER,
            GLES20.GL_LINEAR
        )
        GLES20.glTexParameteri(
            GLES11Ext.GL_TEXTURE_EXTERNAL_OES,
            GLES20.GL_TEXTURE_MAG_FILTER,
            GLES20.GL_LINEAR
        )
        GLES20.glTexParameteri(
            GLES11Ext.GL_TEXTURE_EXTERNAL_OES,
            GLES20.GL_TEXTURE_WRAP_S,
            GLES20.GL_CLAMP_TO_EDGE
        )
        GLES20.glTexParameteri(
            GLES11Ext.GL_TEXTURE_EXTERNAL_OES,
            GLES20.GL_TEXTURE_WRAP_T,
            GLES20.GL_CLAMP_TO_EDGE
        )

        val st = SurfaceTexture(oesTexId)
        st.setOnFrameAvailableListener {
            frameAvailable.set(true)
            onRequestRender?.invoke()
        }
        val surface = Surface(st)
        surfaceTexture = st
        videoSurface = surface

        if (!released.get()) {
            mainHandler.post {
                if (!released.get() && videoSurface === surface) {
                    onSurfaceCreatedOnMain(surface)
                }
            }
        }
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        viewWidth = width.coerceAtLeast(1)
        viewHeight = height.coerceAtLeast(1)
        GLES20.glViewport(0, 0, viewWidth, viewHeight)
    }

    override fun onDrawFrame(gl: GL10?) {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
        if (program == 0 || oesTexId == 0) return

        val st = surfaceTexture
        if (st != null && frameAvailable.compareAndSet(true, false)) {
            try {
                st.updateTexImage()
                st.getTransformMatrix(stMatrix)
            } catch (e: Throwable) { Log.w("ConcaveVideoRenderer", "Ignoring GL cleanup error: ${e.message}") }
        }

        GLES20.glUseProgram(program)

        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, oesTexId)
        GLES20.glUniform1i(uVideoTexLoc, 0)
        GLES20.glUniformMatrix4fv(uTexMatrixLoc, 1, false, stMatrix, 0)
        GLES20.glUniform1f(uVideoAspectLoc, videoAspect.coerceIn(0.4f, 3.0f))
        GLES20.glUniform1f(uViewAspectLoc, viewWidth.toFloat() / viewHeight.toFloat())
        GLES20.glUniform2f(uTiltLoc, tiltX.coerceIn(-1f, 1f), tiltY.coerceIn(-1f, 1f))
        GLES20.glUniform1f(uCurveDepthLoc, curveDepth.coerceIn(0.4f, 1.7f))
        GLES20.glUniform1f(uFillModeLoc, fillMode.coerceIn(0, 2).toFloat())

        quadBuffer.position(0)
        GLES20.glEnableVertexAttribArray(aPosLoc)
        GLES20.glVertexAttribPointer(aPosLoc, 2, GLES20.GL_FLOAT, false, 16, quadBuffer)

        quadBuffer.position(2)
        GLES20.glEnableVertexAttribArray(aUvLoc)
        GLES20.glVertexAttribPointer(aUvLoc, 2, GLES20.GL_FLOAT, false, 16, quadBuffer)

        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)

        GLES20.glDisableVertexAttribArray(aPosLoc)
        GLES20.glDisableVertexAttribArray(aUvLoc)
    }

    private fun compileShader(type: Int, src: String): Int {
        val shader = GLES20.glCreateShader(type)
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
        val linkStatus = IntArray(1)
        GLES20.glGetProgramiv(prog, GLES20.GL_LINK_STATUS, linkStatus, 0)
        GLES20.glDeleteShader(vs)
        GLES20.glDeleteShader(fs)
        if (linkStatus[0] == 0) {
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

        private const val FRAGMENT_SHADER = """
            #extension GL_OES_EGL_image_external : require
            precision mediump float;

            uniform samplerExternalOES uVideoTex;
            uniform mat4 uTexMatrix;
            uniform float uVideoAspect;
            uniform float uViewAspect;
            uniform vec2 uTilt;
            uniform float uCurveDepth;
            uniform float uFillMode;

            varying vec2 vUv;

            vec3 sampleVideo(vec2 uv) {
                vec2 clamped = clamp(uv, vec2(0.002), vec2(0.998));
                vec2 stUv = (uTexMatrix * vec4(clamped, 0.0, 1.0)).xy;
                return texture2D(uVideoTex, stUv).rgb;
            }

            float luma(vec3 c) {
                return dot(c, vec3(0.299, 0.587, 0.114));
            }

            void main() {
                vec2 ndc = vUv * 2.0 - 1.0;
                float curve = clamp(uCurveDepth, 0.4, 1.7);

                // 1. Concave cylindrical IMAX-style projection
                // Ray angle across the curved screen wrapping around the viewer
                float halfFovX = mix(0.32, 0.78, (curve - 0.4) / 1.3);
                float tanHalf = tan(halfFovX);
                float rayYaw = atan(ndc.x * tanHalf, 1.0);
                float normYaw = rayYaw / halfFovX; // [-1, 1] with true cylindrical curvature
                float cylCos = cos(rayYaw);

                // Detect landscape vs portrait viewport so 3D tilt has full panning & depth headroom in both orientations
                float isLand = step(1.1, uViewAspect);

                // Concave vertical pinch: center recedes slightly, edges wrap closer (always <= 1.0 -> zero top/bottom gap)
                // uFillMode: 0=NORMAL, 1=STRETCH (clears baked-in 2.35:1 bars), 2=WIDE (wider FOV)
                float vPinch = mix(1.0, cylCos, 0.52 * min(curve, 1.5));
                float vZoom = (uFillMode < 0.5) ? mix(0.94, 0.88, isLand) : ((uFillMode < 1.5) ? mix(0.72, 0.80, isLand) : mix(0.70, 0.76, isLand));
                float vShift = -uTilt.y * mix(0.042, 0.055, isLand) * min(curve, 1.4);
                float baseV = 0.5 + ndc.y * 0.5 * vPinch * vZoom + vShift;

                // Edge-to-edge horizontal pan across the concave arc (reserve 16% pan headroom in landscape)
                float hExpand = (uFillMode > 1.5) ? 1.35 : 1.0;
                float maxVis = mix(0.94, 0.84, isLand);
                float visibleFrac = clamp((uViewAspect / max(uVideoAspect, 0.25)) * hExpand, 0.16, maxVis);
                float maxPanU = max(0.0, (1.0 - visibleFrac) * 0.5);
                float centerU = 0.5 - uTilt.x * maxPanU;
                float baseU = centerU + normYaw * (visibleFrac * 0.5) * 0.985;
                vec2 baseUv = clamp(vec2(baseU, baseV), vec2(0.004), vec2(0.996));

                // 2. Smooth 5-tap 2.5D depth proxy (bright foreground pops forward, dark background recedes)
                vec2 dOff = vec2(0.012, 0.012);
                float d0 = luma(sampleVideo(baseUv));
                float d1 = luma(sampleVideo(baseUv + vec2(dOff.x, 0.0)));
                float d2 = luma(sampleVideo(baseUv - vec2(dOff.x, 0.0)));
                float d3 = luma(sampleVideo(baseUv + vec2(0.0, dOff.y)));
                float d4 = luma(sampleVideo(baseUv - vec2(0.0, dOff.y)));
                float smoothDepth = (d0 * 2.0 + d1 + d2 + d3 + d4) / 6.0;
                float relief = smoothDepth - 0.42;

                // Tilt-driven 2.5D relief parallax shift inside the curved video surface
                float pAmt = mix(0.014, 0.020, isLand) * curve;
                vec2 pUv = baseUv + vec2(uTilt.x * relief * pAmt, uTilt.y * relief * pAmt * 0.65);

                // 3. Subtle edge optical lens dispersion on outer curved wings
                float edgeMask = ndc.x * ndc.x;
                float disp = 0.0018 * curve * edgeMask * (0.4 + 0.6 * abs(uTilt.x));
                float r = sampleVideo(pUv + vec2(disp, 0.0)).r;
                float g = sampleVideo(pUv).g;
                float b = sampleVideo(pUv - vec2(disp, 0.0)).b;
                vec3 col = vec3(r, g, b);

                // 4. Concave theater depth cues: subtle wing shading + soft drifting ambient sheen
                float wingShade = 1.0 - (1.0 - cylCos) * 0.32 * min(curve, 1.5);
                col *= wingShade;

                float sheenPos = ndc.x + uTilt.x * 0.55;
                float sheen = exp(-sheenPos * sheenPos * 3.8) * 0.035 * min(curve, 1.4) * (0.35 + 0.65 * abs(uTilt.x));
                col += vec3(sheen * 0.85, sheen * 0.92, sheen);

                gl_FragColor = vec4(clamp(col, 0.0, 1.0), 1.0);
            }
        """
    }
}
