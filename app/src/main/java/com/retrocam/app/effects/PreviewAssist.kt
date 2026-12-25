package com.retrocam.app.effects

/** Help for the photographer drawn over the live picture. It never ends up in a photo. */
data class PreviewAssist(
    /** Stripes over everything at least this bright (0 to 1); null for none. */
    val zebra: Float? = null,
    /** Colours the edges that are sharp. */
    val peaking: Boolean = false,
    /** Shows brightness as coloured zones. */
    val falseColour: Boolean = false,
    /** Enlarges the picture around [centerX] and [centerY], to judge the focus. */
    val magnify: Float = 1f,
    val centerX: Float = 0.5f,
    val centerY: Float = 0.5f,
) {
    val flags: Int get() = (if (zebra != null) 1 else 0) or (if (peaking) 2 else 0) or (if (falseColour) 4 else 0)

    /** Left, top, width and height of the part of the picture to show. */
    fun part(): FloatArray {
        val size = 1f / magnify.coerceIn(1f, 8f)
        return floatArrayOf((centerX - size / 2f).coerceIn(0f, 1f - size), (centerY - size / 2f).coerceIn(0f, 1f - size), size, size)
    }

    companion object {
        val OFF = PreviewAssist()
    }
}
