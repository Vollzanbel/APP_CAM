package com.retrocam.app.effects

import android.content.res.AssetManager
import android.opengl.GLES11Ext
import android.opengl.GLES30
import java.nio.Buffer
import kotlin.math.roundToInt

/**
 * A tiny, very soft brightness map of the upright picture, which the shader compares with to make shapes
 * stand out. The same size for screen and photo, so both look alike. Belongs to one GL context.
 */
internal class SoftMap(private val assets: AssetManager, private val externalSource: Boolean) {

    private class Program(val id: Int) {
        val part = GLES30.glGetUniformLocation(id, "uImageUvRect")
        val matrix = GLES30.glGetUniformLocation(id, "uTexMatrix")
        val input = GLES30.glGetUniformLocation(id, "uInputTexture")
        val cell = GLES30.glGetUniformLocation(id, "uCell")
        val blur = GLES30.glGetUniformLocation(id, "uBlurStep")
    }

    private var reader: Program? = null
    private var blurrer: Program? = null
    private val textures = IntArray(2)
    private val framebuffers = IntArray(2)
    private var width = 0
    private var height = 0

    /** Reads [sourceTexture] again. Leaves the default framebuffer bound; set the viewport afterwards. */
    fun update(sourceTexture: Int, texMatrix: FloatArray, aspect: Float, vao: Int) {
        val read = reader ?: program(externalSource).also { reader = it }
        val blur = blurrer ?: (if (externalSource) program(false) else read).also { blurrer = it }
        prepare(aspect)
        GLES30.glViewport(0, 0, width, height)
        GLES30.glBindVertexArray(vao)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)

        use(read)
        GLES30.glUniformMatrix4fv(read.matrix, 1, false, texMatrix, 0)
        GLES30.glUniform2f(read.cell, 1f / width, 1f / height)
        GLES30.glUniform2f(read.blur, 0f, 0f)
        GLES30.glBindTexture(if (externalSource) GLES11Ext.GL_TEXTURE_EXTERNAL_OES else GLES30.GL_TEXTURE_2D, sourceTexture)
        draw(0)

        use(blur)
        GLES30.glUniform2f(blur.blur, 1f / width, 0f)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textures[0])
        draw(1)
        GLES30.glUniform2f(blur.blur, 0f, 1f / height)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textures[1])
        draw(0)

        GLES30.glBindVertexArray(0)
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
    }

    fun bind() {
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0 + UNIT)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textures[0])
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
    }

    fun release() {
        listOfNotNull(reader, blurrer).distinct().forEach { GLES30.glDeleteProgram(it.id) }
        reader = null
        blurrer = null
        drop()
    }

    private fun program(external: Boolean): Program {
        val vertex = ShaderLoader.loadAssetText(assets, "shaders/retro_pipeline.vert")
        val fragment = ShaderLoader.buildFragmentSource(ShaderLoader.loadAssetText(assets, "shaders/soft_map.frag"), external)
        return Program(ShaderLoader.compileProgram(vertex, fragment))
    }

    private fun use(program: Program) {
        GLES30.glUseProgram(program.id)
        GLES30.glUniform4f(program.part, 0f, 0f, 1f, 1f)
        GLES30.glUniform1i(program.input, 0)
    }

    private fun draw(into: Int) {
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, framebuffers[into])
        GLES30.glDrawArrays(GLES30.GL_TRIANGLE_STRIP, 0, 4)
    }

    private fun prepare(aspect: Float) {
        val safe = aspect.coerceIn(0.1f, 10f)
        val w = if (safe >= 1f) (SHORT_SIDE * safe).roundToInt() else SHORT_SIDE
        val h = if (safe >= 1f) SHORT_SIDE else (SHORT_SIDE / safe).roundToInt()
        if (w == width && h == height) return
        drop()
        width = w
        height = h
        GLES30.glGenTextures(2, textures, 0)
        GLES30.glGenFramebuffers(2, framebuffers, 0)
        for (i in 0..1) {
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textures[i])
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
            GLES30.glTexImage2D(
                GLES30.GL_TEXTURE_2D, 0, GLES30.GL_RGBA8, w, h, 0, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, null as Buffer?,
            )
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, framebuffers[i])
            GLES30.glFramebufferTexture2D(
                GLES30.GL_FRAMEBUFFER, GLES30.GL_COLOR_ATTACHMENT0, GLES30.GL_TEXTURE_2D, textures[i], 0,
            )
        }
    }

    private fun drop() {
        if (width == 0) return
        GLES30.glDeleteFramebuffers(2, framebuffers, 0)
        GLES30.glDeleteTextures(2, textures, 0)
        width = 0
        height = 0
    }

    companion object {
        const val UNIT = 2
        private const val SHORT_SIDE = 144
    }
}
