package com.gust4av033.appcopilotomoto.presentation.components

import android.content.Context
import android.opengl.GLES20 as GL
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

/** Single explicit preview, rendered on demand. Never opens GPS/audio or runs in travel. */
internal class Motorcycle3dView(
    context: Context,
    batches: List<Moto3dBatch>,
    colors: Map<String, FloatArray>,
    onError: () -> Unit
) : GLSurfaceView(context) {
    private val motor = BikeRenderer(batches, colors) { post { onError() } }
    init {
        setEGLContextClientVersion(2)
        setEGLConfigChooser(8, 8, 8, 8, 16, 0)
        setRenderer(motor)
        renderMode = RENDERMODE_WHEN_DIRTY
    }

    fun pose(angle: Float, zoom: Float) {
        queueEvent { motor.angle = angle; motor.zoom = zoom }
        requestRender()
    }

    private class BikeRenderer(
        private val batches: List<Moto3dBatch>,
        private val colors: Map<String, FloatArray>,
        private val onError: () -> Unit
    ) : GLSurfaceView.Renderer {
        var angle = 0f
        var zoom = 1f
        private var program = 0
        private var aspect = 1f
        private val projection = FloatArray(16)
        private val view = FloatArray(16)
        private val model = FloatArray(16)
        private val vp = FloatArray(16)
        private val mvp = FloatArray(16)
        private var aPosition = -1
        private var aNormal = -1
        private var uMvp = -1
        private var uModel = -1
        private var uColor = -1
        override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
            GL.glClearColor(.025f, .038f, .075f, 1f)
            GL.glEnable(GL.GL_DEPTH_TEST)
            try {
                program = link()
                aPosition = GL.glGetAttribLocation(program, "aPosition")
                aNormal = GL.glGetAttribLocation(program, "aNormal")
                uMvp = GL.glGetUniformLocation(program, "uMvp")
                uModel = GL.glGetUniformLocation(program, "uModel")
                uColor = GL.glGetUniformLocation(program, "uColor")
                check(aPosition >= 0 && aNormal >= 0 && uMvp >= 0 && uModel >= 0 && uColor >= 0)
            } catch (_: Exception) {
                program = 0
                onError()
            }
        }

        override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
            GL.glViewport(0, 0, width, height)
            aspect = width.coerceAtLeast(1).toFloat() / height.coerceAtLeast(1)
        }

        override fun onDrawFrame(gl: GL10?) {
            GL.glClear(GL.GL_COLOR_BUFFER_BIT or GL.GL_DEPTH_BUFFER_BIT)
            if (program == 0) return
            val halfHeight = 1.15f / zoom.coerceIn(.8f, 1.4f) * maxOf(1f, 1.25f / aspect)
            Matrix.orthoM(projection, 0, -halfHeight * aspect, halfHeight * aspect, -halfHeight, halfHeight, .1f, 20f)
            Matrix.setLookAtM(view, 0, 2.35f, -4f, 1.8f, 0f, 0f, .64f, 0f, 0f, 1f)
            Matrix.setRotateM(model, 0, angle, 0f, 0f, 1f)
            Matrix.multiplyMM(vp, 0, projection, 0, view, 0)
            Matrix.multiplyMM(mvp, 0, vp, 0, model, 0)
            GL.glUseProgram(program)
            GL.glUniformMatrix4fv(uMvp, 1, false, mvp, 0)
            GL.glUniformMatrix4fv(uModel, 1, false, model, 0)
            GL.glEnableVertexAttribArray(aPosition)
            GL.glEnableVertexAttribArray(aNormal)
            for (batch in batches) {
                GL.glUniform3fv(uColor, 1, colors[batch.name] ?: batch.color, 0)
                batch.vertices.position(0)
                GL.glVertexAttribPointer(aPosition, 3, GL.GL_SHORT, true, 12, batch.vertices)
                batch.vertices.position(6)
                GL.glVertexAttribPointer(aNormal, 3, GL.GL_SHORT, true, 12, batch.vertices)
                batch.indices.position(0)
                GL.glDrawElements(GL.GL_TRIANGLES, batch.indexCount, GL.GL_UNSIGNED_SHORT, batch.indices)
            }
            GL.glDisableVertexAttribArray(aPosition)
            GL.glDisableVertexAttribArray(aNormal)
        }

        private fun shader(type: Int, source: String): Int {
            val shader = GL.glCreateShader(type)
            GL.glShaderSource(shader, source)
            GL.glCompileShader(shader)
            val ok = IntArray(1)
            GL.glGetShaderiv(shader, GL.GL_COMPILE_STATUS, ok, 0)
            if (ok[0] == 0) { GL.glDeleteShader(shader); error("Shader") }
            return shader
        }

        private fun link(): Int {
            val vertex = shader(GL.GL_VERTEX_SHADER, """
                attribute vec3 aPosition;
                attribute vec3 aNormal;
                uniform mat4 uMvp;
                uniform mat4 uModel;
                varying vec3 normal;
                void main() {
                    gl_Position = uMvp * vec4(aPosition * 2.0, 1.0);
                    normal = mat3(uModel) * aNormal;
                }
            """.trimIndent())
            val fragment = shader(GL.GL_FRAGMENT_SHADER, """
                precision mediump float;
                uniform vec3 uColor;
                varying vec3 normal;
                void main() {
                    vec3 n = normalize(normal);
                    float key = max(dot(n, normalize(vec3(0.5,-0.8,1.0))),0.0);
                    float rim = max(dot(n, normalize(vec3(-0.5,0.7,0.7))),0.0);
                    vec3 linear = uColor * (0.38 + 0.65*key + 0.22*rim);
                    gl_FragColor = vec4(pow(clamp(linear,0.0,1.0),vec3(0.4545)),1.0);
                }
            """.trimIndent())
            val p = GL.glCreateProgram()
            GL.glAttachShader(p, vertex); GL.glAttachShader(p, fragment); GL.glLinkProgram(p)
            GL.glDeleteShader(vertex); GL.glDeleteShader(fragment)
            val ok = IntArray(1); GL.glGetProgramiv(p, GL.GL_LINK_STATUS, ok, 0)
            if (ok[0] == 0) { GL.glDeleteProgram(p); error("Link") }
            return p
        }
    }
}
