package com.messenger.prime

import android.content.Context
import android.graphics.ColorMatrix
import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.opengl.GLES11Ext
import android.opengl.GLES20
import android.os.Handler
import android.os.Looper
import android.util.AttributeSet
import android.view.Surface
import android.view.TextureView
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGL10
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.egl.EGLContext
import javax.microedition.khronos.egl.EGLDisplay
import javax.microedition.khronos.egl.EGLSurface

/**
 * Hardware-accelerated OpenGL ES 2.0 video preview TextureView with real-time
 * ColorMatrix grading and exact 2D Canvas Matrix / crop mapping.
 *
 * Uses TextureView + dedicated EGL10 GLThread instead of GLSurfaceView so video
 * integrates seamlessly with View hierarchy Z-order, alpha fades, Hero clipping,
 * and BlurView capture without SurfaceView window hole-punching.
 */
class VideoPreviewGLView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : TextureView(context, attrs), TextureView.SurfaceTextureListener {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val stateLock = Any()

    private var glThread: GLThread? = null
    private var windowSurfaceTexture: SurfaceTexture? = null
    private var viewWidth = 1
    private var viewHeight = 1
    private var sourceWidth = 1
    private var sourceHeight = 1
    private val displayMatrix = Matrix()

    // 4x4 RGB+A linear transform + 4-element offset (normalized 0..1)
    private val colorMat4 = floatArrayOf(
        1f, 0f, 0f, 0f,
        0f, 1f, 0f, 0f,
        0f, 0f, 1f, 0f,
        0f, 0f, 0f, 1f
    )
    private val colorOffset = floatArrayOf(0f, 0f, 0f, 0f)

    @Volatile
    private var isPaused = false

    @Volatile
    private var hasValidFrame = false

    var onSurfaceReady: ((Surface) -> Unit)? = null
    var onSurfaceReleased: (() -> Unit)? = null

    init {
        isOpaque = true
        surfaceTextureListener = this
    }

    fun hasRenderedFrame(): Boolean = hasValidFrame

    fun setVideoDimensions(width: Int, height: Int) {
        if (width <= 0 || height <= 0) return
        synchronized(stateLock) {
            sourceWidth = width.coerceAtLeast(1)
            sourceHeight = height.coerceAtLeast(1)
        }
        requestRender()
    }

    fun setDisplayMatrix(matrix: Matrix) {
        synchronized(stateLock) {
            displayMatrix.set(matrix)
        }
        requestRender()
    }

    fun setColorMatrix(colorMatrix: ColorMatrix) {
        val a = colorMatrix.array
        synchronized(stateLock) {
            // GLSL mat4 is column-major
            colorMat4[0] = a[0];  colorMat4[4] = a[1];  colorMat4[8] = a[2];   colorMat4[12] = a[3]
            colorMat4[1] = a[5];  colorMat4[5] = a[6];  colorMat4[9] = a[7];   colorMat4[13] = a[8]
            colorMat4[2] = a[10]; colorMat4[6] = a[11]; colorMat4[10] = a[12]; colorMat4[14] = a[13]
            colorMat4[3] = a[15]; colorMat4[7] = a[16]; colorMat4[11] = a[17]; colorMat4[15] = a[18]

            colorOffset[0] = a[4] / 255f
            colorOffset[1] = a[9] / 255f
            colorOffset[2] = a[14] / 255f
            colorOffset[3] = a[19] / 255f
        }
        requestRender()
    }

    fun clearFrame() {
        hasValidFrame = false
        glThread?.requestClear()
    }

    fun requestRender() {
        glThread?.requestRender()
    }

    fun onPause() {
        isPaused = true
        glThread?.setPaused(true)
    }

    fun onResume() {
        isPaused = false
        val st = surfaceTexture
        if (glThread == null && isAvailable && st != null) {
            startGlThread(st, width.coerceAtLeast(1), height.coerceAtLeast(1))
        } else {
            glThread?.setPaused(false)
            glThread?.ensureSurfaceInitialized()
            glThread?.requestRender()
        }
    }

    fun releaseVideoSurface() {
        hasValidFrame = false
        val thread = glThread
        glThread = null
        thread?.shutdownAndWait(250L)
    }

    override fun onDetachedFromWindow() {
        releaseVideoSurface()
        super.onDetachedFromWindow()
    }

    override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
        synchronized(stateLock) {
            windowSurfaceTexture = surface
            viewWidth = width.coerceAtLeast(1)
            viewHeight = height.coerceAtLeast(1)
        }
        startGlThread(surface, width, height)
    }

    override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) {
        synchronized(stateLock) {
            windowSurfaceTexture = surface
            viewWidth = width.coerceAtLeast(1)
            viewHeight = height.coerceAtLeast(1)
        }
        glThread?.onSizeChanged()
    }

    override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
        synchronized(stateLock) {
            if (windowSurfaceTexture === surface) {
                windowSurfaceTexture = null
            }
        }
        releaseVideoSurface()
        return true
    }

    override fun onSurfaceTextureUpdated(surface: SurfaceTexture) {
        // Rendered via GLThread -> windowSurfaceTexture
    }

    private fun startGlThread(surface: SurfaceTexture, width: Int, height: Int) {
        releaseVideoSurface()
        synchronized(stateLock) {
            windowSurfaceTexture = surface
            viewWidth = width.coerceAtLeast(1)
            viewHeight = height.coerceAtLeast(1)
        }
        val thread = GLThread(surface).apply {
            setPaused(isPaused)
            start()
        }
        glThread = thread
    }

    private inner class GLThread(
        private val targetWindowTexture: SurfaceTexture
    ) : Thread("PrimeVideoGLThread"), SurfaceTexture.OnFrameAvailableListener {

        private val lock = Object()
        private var shouldExit = false
        private var exited = false
        private var paused = false
        private var renderRequested = true
        private var frameAvailable = false
        private var clearRequested = false
        private var sizeChanged = true
        private var surfaceRecreateRequested = false

        private var egl: EGL10? = null
        private var eglDisplay: EGLDisplay = EGL10.EGL_NO_DISPLAY
        private var eglConfig: EGLConfig? = null
        private var eglContext: EGLContext = EGL10.EGL_NO_CONTEXT
        private var eglSurface: EGLSurface = EGL10.EGL_NO_SURFACE

        private var programId = 0
        private var oesTextureId = 0
        private var videoSurfaceTexture: SurfaceTexture? = null
        private var videoSurface: Surface? = null

        private val stMatrix = FloatArray(16)
        private val vertexData = FloatArray(16)
        private val vertexBuffer: FloatBuffer = ByteBuffer
            .allocateDirect(16 * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()

        private var aPositionLoc = -1
        private var aTexCoordLoc = -1
        private var uStMatrixLoc = -1
        private var uTextureLoc = -1
        private var uColorMatLoc = -1
        private var uColorOffsetLoc = -1

        private val vertexShaderCode = """
            attribute vec4 aPosition;
            attribute vec4 aTexCoord;
            uniform mat4 uStMatrix;
            varying vec2 vTexCoord;
            void main() {
                gl_Position = aPosition;
                vTexCoord = (uStMatrix * aTexCoord).xy;
            }
        """.trimIndent()

        private val fragmentShaderCode = """
            #extension GL_OES_EGL_image_external : require
            precision mediump float;
            varying vec2 vTexCoord;
            uniform samplerExternalOES uTexture;
            uniform mat4 uColorMat;
            uniform vec4 uColorOffset;
            void main() {
                vec4 c = texture2D(uTexture, vTexCoord);
                vec4 graded = uColorMat * c + uColorOffset;
                gl_FragColor = clamp(graded, 0.0, 1.0);
            }
        """.trimIndent()

        fun setPaused(pause: Boolean) {
            synchronized(lock) {
                paused = pause
                if (!pause) {
                    renderRequested = true
                    lock.notifyAll()
                }
            }
        }

        fun requestRender() {
            synchronized(lock) {
                renderRequested = true
                lock.notifyAll()
            }
        }

        fun requestClear() {
            synchronized(lock) {
                frameAvailable = false
                clearRequested = true
                renderRequested = true
                lock.notifyAll()
            }
        }

        fun onSizeChanged() {
            synchronized(lock) {
                sizeChanged = true
                renderRequested = true
                lock.notifyAll()
            }
        }

        fun ensureSurfaceInitialized() {
            synchronized(lock) {
                surfaceRecreateRequested = true
                renderRequested = true
                lock.notifyAll()
            }
        }

        fun shutdownAndWait(timeoutMs: Long) {
            synchronized(lock) {
                shouldExit = true
                lock.notifyAll()
                val deadline = System.currentTimeMillis() + timeoutMs
                while (!exited) {
                    val rem = deadline - System.currentTimeMillis()
                    if (rem <= 0L) break
                    try {
                        lock.wait(rem)
                    } catch (_: InterruptedException) {
                        break
                    }
                }
            }
        }

        override fun onFrameAvailable(st: SurfaceTexture?) {
            synchronized(lock) {
                frameAvailable = true
                renderRequested = true
                lock.notifyAll()
            }
        }

        override fun run() {
            try {
                if (!initEgl()) return
                initGlResources()

                while (true) {
                    var doDraw = false
                    var doClear = false
                    var doConsumeFrame = false
                    var doSizeUpdate = false
                    var doEnsureVideoSurface = false

                    synchronized(lock) {
                        while (true) {
                            if (shouldExit) break
                            if (!paused && (renderRequested || frameAvailable || clearRequested || sizeChanged)) {
                                doDraw = true
                                doClear = clearRequested
                                clearRequested = false
                                doConsumeFrame = frameAvailable
                                frameAvailable = false
                                doSizeUpdate = sizeChanged
                                sizeChanged = false
                                doEnsureVideoSurface = surfaceRecreateRequested
                                surfaceRecreateRequested = false
                                renderRequested = false
                                break
                            }
                            try {
                                lock.wait()
                            } catch (_: InterruptedException) {
                                if (shouldExit) break
                            }
                        }
                    }

                    if (shouldExit) break

                    if (doEnsureVideoSurface && (videoSurfaceTexture == null || videoSurface == null)) {
                        createVideoSurface()
                    }

                    if (doSizeUpdate) {
                        val w: Int
                        val h: Int
                        synchronized(stateLock) {
                            w = viewWidth
                            h = viewHeight
                        }
                        GLES20.glViewport(0, 0, w, h)
                    }

                    if (doClear) {
                        hasValidFrame = false
                        android.opengl.Matrix.setIdentityM(stMatrix, 0)
                    }

                    if (doConsumeFrame) {
                        val st = videoSurfaceTexture
                        if (st != null) {
                            try {
                                st.updateTexImage()
                                st.getTransformMatrix(stMatrix)
                                hasValidFrame = true
                            } catch (_: Throwable) {}
                        }
                    }

                    if (doDraw) {
                        drawFrame()
                        val eglInst = egl
                        if (eglInst != null && eglSurface !== EGL10.EGL_NO_SURFACE) {
                            eglInst.eglSwapBuffers(eglDisplay, eglSurface)
                        }
                    }
                }
            } catch (_: Throwable) {
            } finally {
                releaseGlAndEgl()
                synchronized(lock) {
                    exited = true
                    lock.notifyAll()
                }
            }
        }

        private fun initEgl(): Boolean {
            val eglInst = EGLContext.getEGL() as? EGL10 ?: return false
            egl = eglInst

            val display = eglInst.eglGetDisplay(EGL10.EGL_DEFAULT_DISPLAY)
            if (display === EGL10.EGL_NO_DISPLAY) return false
            val version = IntArray(2)
            if (!eglInst.eglInitialize(display, version)) return false
            eglDisplay = display

            val configSpec = intArrayOf(
                EGL10.EGL_RENDERABLE_TYPE, 4, // EGL_OPENGL_ES2_BIT
                EGL10.EGL_RED_SIZE, 8,
                EGL10.EGL_GREEN_SIZE, 8,
                EGL10.EGL_BLUE_SIZE, 8,
                EGL10.EGL_ALPHA_SIZE, 8,
                EGL10.EGL_NONE
            )
            val configs = arrayOfNulls<EGLConfig>(1)
            val numConfig = IntArray(1)
            if (!eglInst.eglChooseConfig(display, configSpec, configs, 1, numConfig) || numConfig[0] <= 0) {
                return false
            }
            val cfg = configs[0] ?: return false
            eglConfig = cfg

            val ctxAttribs = intArrayOf(0x3098, 2, EGL10.EGL_NONE) // EGL_CONTEXT_CLIENT_VERSION = 2
            val ctx = eglInst.eglCreateContext(display, cfg, EGL10.EGL_NO_CONTEXT, ctxAttribs)
            if (ctx == null || ctx === EGL10.EGL_NO_CONTEXT) return false
            eglContext = ctx

            val surf = eglInst.eglCreateWindowSurface(display, cfg, targetWindowTexture, null)
            if (surf == null || surf === EGL10.EGL_NO_SURFACE) return false
            eglSurface = surf

            if (!eglInst.eglMakeCurrent(display, surf, surf, ctx)) return false
            return true
        }

        private fun initGlResources() {
            programId = createProgram(vertexShaderCode, fragmentShaderCode)
            aPositionLoc = GLES20.glGetAttribLocation(programId, "aPosition")
            aTexCoordLoc = GLES20.glGetAttribLocation(programId, "aTexCoord")
            uStMatrixLoc = GLES20.glGetUniformLocation(programId, "uStMatrix")
            uTextureLoc = GLES20.glGetUniformLocation(programId, "uTexture")
            uColorMatLoc = GLES20.glGetUniformLocation(programId, "uColorMat")
            uColorOffsetLoc = GLES20.glGetUniformLocation(programId, "uColorOffset")

            android.opengl.Matrix.setIdentityM(stMatrix, 0)
            createVideoSurface()
        }

        private fun createVideoSurface() {
            if (oesTextureId == 0) {
                val textures = IntArray(1)
                GLES20.glGenTextures(1, textures, 0)
                oesTextureId = textures[0]
                GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, oesTextureId)
                GLES20.glTexParameterf(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR.toFloat())
                GLES20.glTexParameterf(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR.toFloat())
                GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
                GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
            }

            val st = SurfaceTexture(oesTextureId)
            st.setOnFrameAvailableListener(this)
            val s = Surface(st)
            videoSurfaceTexture = st
            videoSurface = s

            mainHandler.post {
                if (!shouldExit) {
                    onSurfaceReady?.invoke(s)
                }
            }
        }

        private fun drawFrame() {
            GLES20.glClearColor(0.043f, 0.059f, 0.090f, 1.0f) // #0B0F17
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)

            if (!hasValidFrame || programId == 0 || oesTextureId == 0) {
                return
            }

            val vw: Float
            val vh: Float
            val sw: Float
            val sh: Float
            val localMatrix = Matrix()
            val cMat = FloatArray(16)
            val cOff = FloatArray(4)

            synchronized(stateLock) {
                vw = viewWidth.toFloat()
                vh = viewHeight.toFloat()
                sw = sourceWidth.toFloat()
                sh = sourceHeight.toFloat()
                localMatrix.set(displayMatrix)
                System.arraycopy(colorMat4, 0, cMat, 0, 16)
                System.arraycopy(colorOffset, 0, cOff, 0, 4)
            }

            val pts = floatArrayOf(
                0f, sh,  // BL -> tex (0, 0)
                sw, sh,  // BR -> tex (1, 0)
                0f, 0f,  // TL -> tex (0, 1)
                sw, 0f   // TR -> tex (1, 1)
            )
            localMatrix.mapPoints(pts)

            // BL
            vertexData[0] = (pts[0] / vw) * 2f - 1f
            vertexData[1] = 1f - (pts[1] / vh) * 2f
            vertexData[2] = 0f
            vertexData[3] = 0f

            // BR
            vertexData[4] = (pts[2] / vw) * 2f - 1f
            vertexData[5] = 1f - (pts[3] / vh) * 2f
            vertexData[6] = 1f
            vertexData[7] = 0f

            // TL
            vertexData[8] = (pts[4] / vw) * 2f - 1f
            vertexData[9] = 1f - (pts[5] / vh) * 2f
            vertexData[10] = 0f
            vertexData[11] = 1f

            // TR
            vertexData[12] = (pts[6] / vw) * 2f - 1f
            vertexData[13] = 1f - (pts[7] / vh) * 2f
            vertexData[14] = 1f
            vertexData[15] = 1f

            vertexBuffer.position(0)
            vertexBuffer.put(vertexData)
            vertexBuffer.position(0)

            GLES20.glUseProgram(programId)

            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, oesTextureId)
            GLES20.glUniform1i(uTextureLoc, 0)
            GLES20.glUniformMatrix4fv(uStMatrixLoc, 1, false, stMatrix, 0)
            GLES20.glUniformMatrix4fv(uColorMatLoc, 1, false, cMat, 0)
            GLES20.glUniform4fv(uColorOffsetLoc, 1, cOff, 0)

            vertexBuffer.position(0)
            GLES20.glEnableVertexAttribArray(aPositionLoc)
            GLES20.glVertexAttribPointer(aPositionLoc, 2, GLES20.GL_FLOAT, false, 16, vertexBuffer)

            vertexBuffer.position(2)
            GLES20.glEnableVertexAttribArray(aTexCoordLoc)
            GLES20.glVertexAttribPointer(aTexCoordLoc, 2, GLES20.GL_FLOAT, false, 16, vertexBuffer)

            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)

            GLES20.glDisableVertexAttribArray(aPositionLoc)
            GLES20.glDisableVertexAttribArray(aTexCoordLoc)
        }

        private fun releaseGlAndEgl() {
            hasValidFrame = false
            try { videoSurface?.release() } catch (_: Throwable) {}
            try { videoSurfaceTexture?.release() } catch (_: Throwable) {}
            videoSurface = null
            videoSurfaceTexture = null

            val eglInst = egl
            if (eglInst != null && eglDisplay !== EGL10.EGL_NO_DISPLAY) {
                try {
                    if (eglSurface !== EGL10.EGL_NO_SURFACE && eglContext !== EGL10.EGL_NO_CONTEXT) {
                        eglInst.eglMakeCurrent(eglDisplay, eglSurface, eglSurface, eglContext)
                    }
                    if (oesTextureId != 0) {
                        GLES20.glDeleteTextures(1, intArrayOf(oesTextureId), 0)
                        oesTextureId = 0
                    }
                    if (programId != 0) {
                        GLES20.glDeleteProgram(programId)
                        programId = 0
                    }
                } catch (_: Throwable) {}

                try {
                    eglInst.eglMakeCurrent(
                        eglDisplay,
                        EGL10.EGL_NO_SURFACE,
                        EGL10.EGL_NO_SURFACE,
                        EGL10.EGL_NO_CONTEXT
                    )
                } catch (_: Throwable) {}

                if (eglSurface !== EGL10.EGL_NO_SURFACE) {
                    try { eglInst.eglDestroySurface(eglDisplay, eglSurface) } catch (_: Throwable) {}
                    eglSurface = EGL10.EGL_NO_SURFACE
                }
                if (eglContext !== EGL10.EGL_NO_CONTEXT) {
                    try { eglInst.eglDestroyContext(eglDisplay, eglContext) } catch (_: Throwable) {}
                    eglContext = EGL10.EGL_NO_CONTEXT
                }
                try { eglInst.eglTerminate(eglDisplay) } catch (_: Throwable) {}
                eglDisplay = EGL10.EGL_NO_DISPLAY
            }
            egl = null

            mainHandler.post {
                onSurfaceReleased?.invoke()
            }
        }

        private fun loadShader(type: Int, shaderCode: String): Int {
            val shader = GLES20.glCreateShader(type)
            GLES20.glShaderSource(shader, shaderCode)
            GLES20.glCompileShader(shader)
            return shader
        }

        private fun createProgram(vs: String, fs: String): Int {
            val vertexShader = loadShader(GLES20.GL_VERTEX_SHADER, vs)
            val fragmentShader = loadShader(GLES20.GL_FRAGMENT_SHADER, fs)
            val program = GLES20.glCreateProgram()
            GLES20.glAttachShader(program, vertexShader)
            GLES20.glAttachShader(program, fragmentShader)
            GLES20.glLinkProgram(program)
            return program
        }
    }
}
