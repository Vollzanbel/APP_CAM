package com.retrocam.app.effects

import android.content.res.AssetManager
import android.opengl.GLES11Ext
import android.opengl.GLES30

/** Takes the values of a shader by their names. */
internal interface ShaderValues {
    fun number(name: String, value: Float)
    fun whole(name: String, value: Int)
    fun pair(name: String, x: Float, y: Float)
    fun triple(name: String, x: Float, y: Float, z: Float)
    fun wholes(name: String, x: Int, y: Int, z: Int)

    /** A list of pairs, one after the other. */
    fun wholePairs(name: String, values: IntArray)

    /** A list of threes, one after the other. */
    fun triples(name: String, values: FloatArray)
}

/** A shader on the graphics chip, reading either the camera or an ordinary picture. Belongs to one GL context. */
internal class ShaderProgram(assets: AssetManager, fragment: String, camera: Boolean) : ShaderValues {

    private val id = ShaderLoader.compileProgram(
        ShaderLoader.loadAssetText(assets, "shaders/retro_pipeline.vert"),
        ShaderLoader.buildFragmentSource(ShaderLoader.loadAssetText(assets, "shaders/$fragment"), useExternalOes = camera),
    )
    private val kind = if (camera) GLES11Ext.GL_TEXTURE_EXTERNAL_OES else GLES30.GL_TEXTURE_2D
    private val places = HashMap<String, Int>()

    /** OpenGL passes over the values of a name that the shader does not use. */
    private fun place(name: String): Int = places.getOrPut(name) { GLES30.glGetUniformLocation(id, name) }

    /** Everything from now on goes to this shader, which reads [picture]. */
    fun use(picture: Int) {
        GLES30.glUseProgram(id)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(kind, picture)
        whole("uInputTexture", 0)
        part(WHOLE)
    }

    /** Draws only this part of the picture: left, top, width and height from 0 to 1. A window counts its rows from the bottom. */
    fun part(part: FloatArray, bottomUp: Boolean = false) {
        val (left, top, width, height) = part
        if (bottomUp) {
            GLES30.glUniform4f(place("uImageUvRect"), left, top + height, width, -height)
        } else {
            GLES30.glUniform4f(place("uImageUvRect"), left, top, width, height)
        }
    }

    fun matrix(values: FloatArray) = GLES30.glUniformMatrix4fv(place("uTexMatrix"), 1, false, values, 0)

    override fun number(name: String, value: Float) = GLES30.glUniform1f(place(name), value)

    override fun whole(name: String, value: Int) = GLES30.glUniform1i(place(name), value)

    override fun pair(name: String, x: Float, y: Float) = GLES30.glUniform2f(place(name), x, y)

    override fun triple(name: String, x: Float, y: Float, z: Float) = GLES30.glUniform3f(place(name), x, y, z)

    override fun wholes(name: String, x: Int, y: Int, z: Int) = GLES30.glUniform3i(place(name), x, y, z)

    override fun wholePairs(name: String, values: IntArray) = GLES30.glUniform2iv(place(name), values.size / 2, values, 0)

    override fun triples(name: String, values: FloatArray) = GLES30.glUniform3fv(place(name), values.size / 3, values, 0)

    fun delete() = GLES30.glDeleteProgram(id)

    companion object {
        val WHOLE = floatArrayOf(0f, 0f, 1f, 1f)
    }
}
