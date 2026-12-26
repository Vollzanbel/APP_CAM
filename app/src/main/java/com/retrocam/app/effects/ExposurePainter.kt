package com.retrocam.app.effects

import android.content.res.AssetManager
import android.opengl.GLES30
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Lays exposures over each other before they get their look, because a film sees all of its light before it is developed.
 * Belongs to one GL context.
 */
internal class ExposurePainter(private val assets: AssetManager) {

    private val sheet = WholeSheet()
    private var forCamera: ShaderProgram? = null
    private var forPictures: ShaderProgram? = null

    /**
     * Draws a [picture] over [below], where [before] exposures are already; the first one is only copied. [matrix] leads
     * from the upright, cropped picture to the texture, and [camera] tells whether that belongs to the live camera.
     */
    fun lay(picture: Int, matrix: FloatArray, into: DrawnTexture, below: DrawnTexture? = null, before: Int = 0, mix: ExposureMix = ExposureMix.EVEN, camera: Boolean = false) {
        val program = if (camera) {
            forCamera ?: ShaderProgram(assets, SHADER, camera = true).also { forCamera = it }
        } else {
            forPictures ?: ShaderProgram(assets, SHADER, camera = false).also { forPictures = it }
        }
        into.open()
        program.use(picture)
        program.matrix(matrix)
        // Samplers of different kinds may never share a unit, also when nothing is read from them.
        program.whole("uEarlier", EARLIER)
        program.number("uShare", if (below == null) 0f else ExposureMix.share(before))
        program.whole("uMix", mix.ordinal)
        // What is drawn into must not be in reach of the shader, and the last round may have left it there.
        if (below == null) DrawnTexture.unbind(EARLIER) else below.bind(EARLIER)
        sheet.fill()
    }

    fun release() {
        listOfNotNull(forCamera, forPictures).forEach(ShaderProgram::delete)
        sheet.release()
    }

    private companion object {
        const val SHADER = "exposures.frag"

        /** Place on the graphics chip; the looks never use this one. */
        const val EARLIER = 5
    }
}

/** Two triangles over everything that is drawn into: place, and part of the picture. Belongs to one GL context. */
internal class WholeSheet {

    private val vertexArray = IntArray(1)
    private val vertexBuffer = IntArray(1)

    init {
        val corners = floatArrayOf(
            -1f, -1f, 0f, 0f,
            1f, -1f, 1f, 0f,
            -1f, 1f, 0f, 1f,
            1f, 1f, 1f, 1f,
        )
        val buffer = ByteBuffer.allocateDirect(corners.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
            put(corners)
            position(0)
        }
        GLES30.glGenVertexArrays(1, vertexArray, 0)
        GLES30.glGenBuffers(1, vertexBuffer, 0)
        GLES30.glBindVertexArray(vertexArray[0])
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vertexBuffer[0])
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, corners.size * 4, buffer, GLES30.GL_STATIC_DRAW)
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 2, GLES30.GL_FLOAT, false, 16, 0)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 2, GLES30.GL_FLOAT, false, 16, 8)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)
        GLES30.glBindVertexArray(0)
    }

    fun fill() {
        GLES30.glBindVertexArray(vertexArray[0])
        GLES30.glDrawArrays(GLES30.GL_TRIANGLE_STRIP, 0, 4)
        GLES30.glBindVertexArray(0)
    }

    fun release() {
        GLES30.glDeleteBuffers(1, vertexBuffer, 0)
        GLES30.glDeleteVertexArrays(1, vertexArray, 0)
    }
}
