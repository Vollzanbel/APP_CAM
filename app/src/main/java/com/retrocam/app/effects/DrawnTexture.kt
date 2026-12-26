package com.retrocam.app.effects

import android.graphics.Bitmap
import android.opengl.GLES30
import java.nio.Buffer
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** A picture on the graphics chip that can be drawn into and read again. Its first row is the top one. */
internal class DrawnTexture(val width: Int, val height: Int) {

    private val texture = IntArray(1)
    private val framebuffer = IntArray(1)

    val id: Int get() = texture[0]
    val isGone: Boolean get() = texture[0] == 0

    init {
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glGenTextures(1, texture, 0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, texture[0])
        smooth()
        GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D, 0, GLES30.GL_RGBA8, width, height, 0, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, null as Buffer?)
        GLES30.glGenFramebuffers(1, framebuffer, 0)
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, framebuffer[0])
        GLES30.glFramebufferTexture2D(GLES30.GL_FRAMEBUFFER, GLES30.GL_COLOR_ATTACHMENT0, GLES30.GL_TEXTURE_2D, texture[0], 0)
        val status = GLES30.glCheckFramebufferStatus(GLES30.GL_FRAMEBUFFER)
        check(status == GLES30.GL_FRAMEBUFFER_COMPLETE) { "Offscreen framebuffer incomplete: 0x${status.toString(16)}" }
    }

    /** Everything drawn from now on goes into this picture. */
    fun open() {
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, framebuffer[0])
        GLES30.glViewport(0, 0, width, height)
    }

    /** What is in this picture now. It has to be the open one. */
    fun read(): Bitmap {
        val pixels = ByteBuffer.allocateDirect(width * height * 4).order(ByteOrder.nativeOrder())
        GLES30.glPixelStorei(GLES30.GL_PACK_ALIGNMENT, 1)
        GLES30.glReadPixels(0, 0, width, height, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, pixels)
        pixels.rewind()
        return Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply { copyPixelsFromBuffer(pixels) }
    }

    fun bind(unit: Int) {
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0 + unit)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, texture[0])
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
    }

    fun delete() {
        GLES30.glDeleteFramebuffers(1, framebuffer, 0)
        GLES30.glDeleteTextures(1, texture, 0)
        texture[0] = 0
        framebuffer[0] = 0
    }

    companion object {
        fun unbind(unit: Int) {
            GLES30.glActiveTexture(GLES30.GL_TEXTURE0 + unit)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, 0)
            GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        }

        /** For the bound picture: soft when enlarged, and its edge goes on beyond the border. */
        fun smooth() {
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
        }
    }
}

/** The pictures between the steps of a look. The same few sizes come again and again, so they are kept for a while. */
internal class Canvases {

    private val kept = object : LinkedHashMap<Triple<String, Int, Int>, DrawnTexture>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Triple<String, Int, Int>, DrawnTexture>): Boolean {
            if (size <= MOST) return false
            eldest.value.delete()
            return true
        }
    }

    fun get(name: String, width: Int, height: Int): DrawnTexture {
        val key = Triple(name, width, height)
        return kept[key] ?: DrawnTexture(width, height).also { kept[key] = it }
    }

    fun release() {
        kept.values.forEach(DrawnTexture::delete)
        kept.clear()
    }

    private companion object {
        /** The most demanding look needs eight, and a recording may have another shape than the screen. */
        const val MOST = 20
    }
}
