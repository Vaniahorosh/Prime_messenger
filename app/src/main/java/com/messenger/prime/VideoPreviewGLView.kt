package com.messenger.prime

import android.content.Context
import android.graphics.ColorMatrix
import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.opengl.GLES11Ext
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.os.Handler
import android.os.Looper
import android.util.AttributeSet
import android.view.Surface
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

/**
 * Hardware-accelerated OpenGL ES 2.0 video preview surface with real-time
 * ColorMatrix grading and exact 2D Canvas Matrix / crop mapping.
 */
class VideoPreviewGLView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : GLSurfaceView(context, attrs) {

    private val renderer: VideoRenderer
    private val mainHandler = Handler(Looper.getMainLooper())
    private var isGlPaused = false

    var onSurfaceReady: ((Surface) -> Unit)? = null
    var onSurfaceReleased: (() -> Unit)? = null

    init {
        setEGLContextClientVersion(2)
        preserveEGLContextOnPause = true
        renderer = VideoRenderer()
        setRenderer(renderer)
        renderMode = RENDERMODE_WHEN_DIRTY
    }

    fun setVideoDimensions(width: Int, height: Int) {
        if (width <= 0 || height <= 0) return
        renderer.setSourceDimensions(width, height)
        requestRender()
    }

    fun setDisplayMatrix(matrix: Matrix) {
        renderer.setDisplayMatrix(matrix)
        requestRender()
    }

    fun setColorMatrix(colorMatrix: ColorMatrix) {
        renderer.setColorMatrix(colorMatrix)
        requestRender()
    }

    fun clearFrame() {
        renderer.clearFrameInternal()
        requestRender()
    }

    override fun onPause() {
        if (!isGlPaused) {
            isGlPaused = true
            super.onPause()
        }
    }

    override fun onResume() {
        if (isGlPaused) {
            isGlPaused = false
            super.onResume()
        }
        queueEvent {
            renderer.ensureSurfaceInitialized()
        }
    }

    fun releaseVideoSurface() {
        queueEvent {
            renderer.releaseInternal()
        }
    }

    override fun onDetachedFromWindow() {
        releaseVideoSurface()
        super.onDetachedFromWindow()
    }

    private inner class VideoRenderer : Renderer, SurfaceTexture.OnFrameAvailableListener {

        private var programId = 0
        private var oesTextureId = 0
        private var surfaceTexture: SurfaceTexture? = null
        private var videoSurface: Surface? = null

        private val stMatrix = FloatArray(16)
        private val lock = Any()

        @Volatile
        private var frameAvailable = false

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

        // Interleaved: X, Y (NDC), U, V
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

        fun setSourceDimensions(w: Int, h: Int) {
            synchronized(lock) {
                sourceWidth = w.coerceAtLeast(1)
                sourceHeight = h.coerceAtLeast(1)
            }
        }

        fun setDisplayMatrix(matrix: Matrix) {
            synchronized(lock) {
                displayMatrix.set(matrix)
            }
        }

        fun setColorMatrix(cm: ColorMatrix) {
            val a = cm.array
            synchronized(lock) {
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
        }

        override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
            programId = createProgram(vertexShaderCode, fragmentShaderCode)
            aPositionLoc = GLES20.glGetAttribLocation(programId, "aPosition")
            aTexCoordLoc = GLES20.glGetAttribLocation(programId, "aTexCoord")
            uStMatrixLoc = GLES20.glGetUniformLocation(programId, "uStMatrix")
            uTextureLoc = GLES20.glGetUniformLocation(programId, "uTexture")
            uColorMatLoc = GLES20.glGetUniformLocation(programId, "uColorMat")
            uColorOffsetLoc = GLES20.glGetUniformLocation(programId, "uColorOffset")

            val textures = IntArray(1)
            GLES20.glGenTextures(1, textures, 0)
            oesTextureId = textures[0]
            GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, oesTextureId)
            GLES20.glTexParameterf(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR.toFloat())
            GLES20.glTexParameterf(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR.toFloat())
            GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
            GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)

            android.opengl.Matrix.setIdentityM(stMatrix, 0)

            val st = SurfaceTexture(oesTextureId)
            st.setOnFrameAvailableListener(this)
            val s = Surface(st)
            surfaceTexture = st
            videoSurface = s

            mainHandler.post {
                onSurfaceReady?.invoke(s)
            }
        }

        override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
            synchronized(lock) {
                viewWidth = width.coerceAtLeast(1)
                viewHeight = height.coerceAtLeast(1)
            }
            GLES20.glViewport(0, 0, viewWidth, viewHeight)
        }

        override fun onDrawFrame(gl: GL10?) {
            val st = surfaceTexture ?: return
            if (frameAvailable) {
                try {
                    st.updateTexImage()
                    st.getTransformMatrix(stMatrix)
                } catch (_: Throwable) {}
                frameAvailable = false
            }

            GLES20.glClearColor(0.043f, 0.059f, 0.090f, 1.0f) // #0B0F17
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)

            val vw: Float
            val vh: Float
            val sw: Float
            val sh: Float
            val localMatrix = Matrix()
            val cMat = FloatArray(16)
            val cOff = FloatArray(4)

            synchronized(lock) {
                vw = viewWidth.toFloat()
                vh = viewHeight.toFloat()
                sw = sourceWidth.toFloat()
                sh = sourceHeight.toFloat()
                localMatrix.set(displayMatrix)
                System.arraycopy(colorMat4, 0, cMat, 0, 16)
                System.arraycopy(colorOffset, 0, cOff, 0, 4)
            }

            // Map 4 corners of source video through displayMatrix into view px, then NDC [-1, 1]
            // Order for GL_TRIANGLE_STRIP: Bottom-Left, Bottom-Right, Top-Left, Top-Right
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

        override fun onFrameAvailable(st: SurfaceTexture?) {
            frameAvailable = true
            requestRender()
        }

        fun clearFrameInternal() {
            frameAvailable = false
            android.opengl.Matrix.setIdentityM(stMatrix, 0)
        }

        fun ensureSurfaceInitialized() {
            if (surfaceTexture != null && videoSurface != null && oesTextureId != 0 && programId != 0) {
                return
            }
            onSurfaceCreated(null, null)
        }

        fun releaseInternal() {
            try { videoSurface?.release() } catch (_: Throwable) {}
            try { surfaceTexture?.release() } catch (_: Throwable) {}
            videoSurface = null
            surfaceTexture = null
            if (oesTextureId != 0) {
                try { GLES20.glDeleteTextures(1, intArrayOf(oesTextureId), 0) } catch (_: Throwable) {}
                oesTextureId = 0
            }
            if (programId != 0) {
                try { GLES20.glDeleteProgram(programId) } catch (_: Throwable) {}
                programId = 0
            }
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
