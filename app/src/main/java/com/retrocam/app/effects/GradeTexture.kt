package com.retrocam.app.effects

import android.opengl.GLES30
import com.retrocam.app.recipe.FinalRecipe
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** A colour table on the graphics chip. Belongs to the thread and GL context that filled it. */
internal class GradeTexture {
    private var id = 0
    private var colours: FinalRecipe? = null

    var steps = 0
        private set

    fun holds(wanted: FinalRecipe): Boolean = steps > 0 && colours == wanted

    /** [values] as made by [GradeColours.bake]. */
    fun fill(from: FinalRecipe, values: FloatArray, size: Int) {
        val buffer = ByteBuffer.allocateDirect(values.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        buffer.put(values)
        buffer.position(0)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0 + UNIT)
        if (id == 0) {
            val ids = IntArray(1)
            GLES30.glGenTextures(1, ids, 0)
            id = ids[0]
            GLES30.glBindTexture(GLES30.GL_TEXTURE_3D, id)
            for (filter in intArrayOf(GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_TEXTURE_MAG_FILTER)) {
                GLES30.glTexParameteri(GLES30.GL_TEXTURE_3D, filter, GLES30.GL_LINEAR)
            }
            for (wrap in intArrayOf(GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_TEXTURE_WRAP_R)) {
                GLES30.glTexParameteri(GLES30.GL_TEXTURE_3D, wrap, GLES30.GL_CLAMP_TO_EDGE)
            }
        } else {
            GLES30.glBindTexture(GLES30.GL_TEXTURE_3D, id)
        }
        GLES30.glPixelStorei(GLES30.GL_UNPACK_ALIGNMENT, 4)
        GLES30.glTexImage3D(
            GLES30.GL_TEXTURE_3D, 0, GLES30.GL_RGBA16F, size, size, size, 0, GLES30.GL_RGBA, GLES30.GL_FLOAT, buffer,
        )
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        colours = from
        steps = size
    }

    fun bind() {
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0 + UNIT)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_3D, id)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
    }

    fun release() {
        if (id != 0) GLES30.glDeleteTextures(1, intArrayOf(id), 0)
        id = 0
        steps = 0
        colours = null
    }

    companion object {
        const val UNIT = 1
    }
}
