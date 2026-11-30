package io.github.l2hyunwoo.graphics.week1

import android.content.res.AssetManager
import android.opengl.GLES30
import android.opengl.GLSurfaceView
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

class ShapeRenderer(
    private val assets: AssetManager,
    private val onInfo: (String) -> Unit,
) : GLSurfaceView.Renderer {
    private var program = 0
    private var scaleLocation = 0
    private var vao = 0

    override fun onSurfaceCreated(unused: GL10?, config: EGLConfig?) {
        val version = IntArray(2)
        GLES30.glGetIntegerv(GLES30.GL_MAJOR_VERSION, version, 0)
        GLES30.glGetIntegerv(GLES30.GL_MINOR_VERSION, version, 1)
        val info = "${GLES30.glGetString(GLES30.GL_VERSION)}\n${GLES30.glGetString(GLES30.GL_RENDERER)}"
        // "#version 320 es" shaders do not compile on ES 3.0/3.1 (for example, the Android Emulator).
        if (version[0] == 3 && version[1] < 2) {
            onInfo("$info\n\nOpenGL ES 3.2 is not supported on this device.")
            return
        }
        onInfo(info)

        program = Shaders.link(
            Shaders.compile(GLES30.GL_VERTEX_SHADER, assets.readText("shaders/basic.vert")),
            Shaders.compile(GLES30.GL_FRAGMENT_SHADER, assets.readText("shaders/basic.frag")),
        )
        scaleLocation = GLES30.glGetUniformLocation(program, "uScale")
        vao = Shapes.upload()
        GLES30.glClearColor(0.08f, 0.08f, 0.1f, 1f)
    }

    override fun onSurfaceChanged(unused: GL10?, width: Int, height: Int) {
        GLES30.glViewport(0, 0, width, height)
        // Shrink the longer axis so that one unit is the same number of pixels on x and y.
        val aspect = width.toFloat() / height
        GLES30.glUseProgram(program)
        if (aspect > 1f) {
            GLES30.glUniform2f(scaleLocation, 1f / aspect, 1f)
        } else {
            GLES30.glUniform2f(scaleLocation, 1f, aspect)
        }
    }

    override fun onDrawFrame(unused: GL10?) {
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT)
        if (program == 0) return
        GLES30.glUseProgram(program)
        GLES30.glBindVertexArray(vao)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, Shapes.TRIANGLE_FIRST, Shapes.TRIANGLE_COUNT)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLE_FAN, Shapes.CIRCLE_FIRST, Shapes.CIRCLE_COUNT)
    }
}

private fun AssetManager.readText(path: String) = open(path).bufferedReader().use { it.readText() }
