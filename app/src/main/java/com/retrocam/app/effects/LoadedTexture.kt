package com.retrocam.app.effects

import android.graphics.Bitmap
import android.opengl.GLES30
import android.opengl.GLUtils

/** A picture that was brought onto the graphics chip. Its first row is the top one. */
internal class LoadedTexture(picture: Bitmap) {

    private val texture = IntArray(1)

    val id: Int get() = texture[0]
    val width: Int = picture.width
    val height: Int = picture.height

    init {
        GLES30.glPixelStorei(GLES30.GL_UNPACK_ALIGNMENT, 1)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glGenTextures(1, texture, 0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, texture[0])
        DrawnTexture.smooth()
        GLUtils.texImage2D(GLES30.GL_TEXTURE_2D, 0, picture, 0)
    }

    fun delete() {
        GLES30.glDeleteTextures(1, texture, 0)
        texture[0] = 0
    }
}
