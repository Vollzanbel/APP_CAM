package com.retrocam.app.template

/**
 * Which photos of a template are taken. The camera is live in [active]; a photo being taken again
 * ([retake]) stays until its replacement is there, so cancelling never loses anything.
 */
data class TemplateProgress(
    val slotCount: Int,
    val filled: Set<Int> = emptySet(),
    val retake: Int? = null,
) {
    val active: Int?
        get() = retake ?: (0 until slotCount).firstOrNull { it !in filled }

    val isComplete: Boolean
        get() = slotCount > 0 && active == null

    fun taken(slot: Int): TemplateProgress = copy(filled = filled + slot, retake = retake.takeIf { it != slot })

    /** Selects a finished photo to take again; empty slots are filled in order anyway. */
    fun retaking(slot: Int): TemplateProgress = if (slot in filled) copy(retake = slot) else this

    fun cancelRetake(): TemplateProgress = copy(retake = null)
}
