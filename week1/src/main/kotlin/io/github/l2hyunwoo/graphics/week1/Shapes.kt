package io.github.l2hyunwoo.graphics.week1

import android.opengl.GLES30
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** One vertex buffer for both shapes. Each vertex is x, y, r, g, b (interleaved). */
object Shapes {
    private const val FLOATS_PER_VERTEX = 5
    private const val STRIDE = FLOATS_PER_VERTEX * Float.SIZE_BYTES
    private const val CIRCLE_SEGMENTS = 64
    private const val RADIUS = 0.45f

    const val TRIANGLE_FIRST = 0
    const val TRIANGLE_COUNT = 3
    const val CIRCLE_FIRST = TRIANGLE_COUNT

    // Center + one vertex per segment + the first rim vertex again to close the fan.
    const val CIRCLE_COUNT = 1 + CIRCLE_SEGMENTS + 1

    private val triangle = floatArrayOf(
        // x, y (top half)       r, g, b
        0.0f, 0.95f,             1f, 0f, 0f,
        -0.5f, 0.15f,            0f, 1f, 0f,
        0.5f, 0.15f,             0f, 0f, 1f,
    )

    private fun circle(cx: Float, cy: Float): FloatArray {
        val out = FloatArray(CIRCLE_COUNT * FLOATS_PER_VERTEX)
        // Center vertex is white, so the color fades from white to the rim color.
        floatArrayOf(cx, cy, 1f, 1f, 1f).copyInto(out)
        for (i in 0..CIRCLE_SEGMENTS) {
            val t = i.toFloat() / CIRCLE_SEGMENTS
            val angle = 2f * PI.toFloat() * t
            val base = (1 + i) * FLOATS_PER_VERTEX
            out[base] = cx + RADIUS * cos(angle)
            out[base + 1] = cy + RADIUS * sin(angle)
            // Rim color: cycle through hues with three phase-shifted cosines.
            out[base + 2] = 0.5f + 0.5f * cos(angle)
            out[base + 3] = 0.5f + 0.5f * cos(angle - 2.094f)
            out[base + 4] = 0.5f + 0.5f * cos(angle + 2.094f)
        }
        return out
    }

    /** Uploads the vertices to the GPU and returns a VAO that records the attribute layout. */
    fun upload(): Int {
        val data = triangle + circle(0f, -0.55f)
        val buffer = ByteBuffer.allocateDirect(data.size * Float.SIZE_BYTES)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .put(data)
            .position(0)

        val ids = IntArray(2)
        GLES30.glGenVertexArrays(1, ids, 0)
        GLES30.glGenBuffers(1, ids, 1)
        GLES30.glBindVertexArray(ids[0])
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, ids[1])
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, data.size * Float.SIZE_BYTES, buffer, GLES30.GL_STATIC_DRAW)

        // location 0 = aPosition (2 floats, offset 0)
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 2, GLES30.GL_FLOAT, false, STRIDE, 0)
        // location 1 = aColor (3 floats, offset 2 floats)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 3, GLES30.GL_FLOAT, false, STRIDE, 2 * Float.SIZE_BYTES)

        GLES30.glBindVertexArray(0)
        return ids[0]
    }
}
