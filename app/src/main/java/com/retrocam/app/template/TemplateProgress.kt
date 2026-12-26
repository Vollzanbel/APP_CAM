package com.retrocam.app.template

/** Which photos of a layout are there. The camera is live in [active]. */
data class TemplateProgress(
    val slotCount: Int,
    val filled: Set<Int> = emptySet(),
    /**
     * The place the user pointed at: an empty one is filled next, and a photo is taken again. The old photo
     * stays until its replacement is there, so changing one's mind never loses anything.
     */
    val aimed: Int? = null,
) {
    val active: Int?
        get() = aimed ?: (0 until slotCount).firstOrNull { it !in filled }

    val isComplete: Boolean
        get() = slotCount > 0 && active == null

    val retaking: Boolean
        get() = aimed != null && aimed in filled
}
