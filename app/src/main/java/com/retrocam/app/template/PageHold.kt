package com.retrocam.app.template

import kotlin.math.max

/** What the fingers hold on a page. Dragging it gives new edits; nothing here snaps by itself. */
sealed interface PageHold {

    /** The frame of a photo with everything on its paper. */
    data class Frame(val slot: Int) : PageHold

    /** The photo behind its frame; [aspect] is the shape of the whole photo. */
    data class Content(val slot: Int, val aspect: Float) : PageHold

    data class Words(val index: Int) : PageHold

    data object Info : PageHold

    /** The line where two joined photos meet. */
    data object Seam : PageHold

    /** [edits] after the fingers went [dx] and [dy] in template units, spread by [sizeBy], and turned by [turnBy] degrees. */
    fun moved(template: PhotoTemplate, edits: TemplateEdits, dx: Float, dy: Float, sizeBy: Float = 1f, turnBy: Float = 0f): TemplateEdits {
        val page = TemplatePage.arrange(template, edits)
        return when (this) {
            is Frame -> page.slots.getOrNull(slot)?.let { place ->
                edits.with(slot, edits.of(slot).moved(place, page, dx, dy, sizeBy, turnBy)).onTop(slot)
            }
            is Content -> page.slots.getOrNull(slot)?.let { place ->
                val edit = edits.of(slot)
                // The fingers move over the page, the photo moves in its frame, which may be turned and resized.
                val (x, y) = TemplateGeometry.turn(dx, dy, -(place.rotation + edit.move.turn))
                val wider = aspect / place.aspect
                val shifted = edit.shifted(
                    dx = x / (place.width * edit.move.size),
                    dy = y / (place.height * edit.move.size),
                    zoomBy = sizeBy,
                    spareX = max(1f, wider),
                    spareY = max(1f, 1f / wider),
                )
                edits.with(slot, shifted)
            }
            // Words on the paper of a photo start from where the photo took them.
            is Words -> TemplatePage.words(page, edits.withText(index, TextEdit()))[index]?.let { words ->
                edits.withText(index, edits.text(index).moved(words, page, dx, dy, sizeBy, turnBy))
            }
            Info -> TemplatePage.info(page, edits.copy(info = edits.info.copy(move = PageMove())))?.let { info ->
                edits.copy(info = edits.info.moved(info, page, dx, dy, sizeBy, turnBy))
            }
            Seam -> template.seam?.let { seam ->
                edits.copy(seamShift = TemplateSeams.clampShift(template, edits.seamShift + if (seam.vertical) dx else dy))
            }
        } ?: edits
    }

    /** The tidy position close to the one in [edits], and the lines it was lined up with. */
    fun snapped(template: PhotoTemplate, edits: TemplateEdits): Snapped {
        val page = TemplatePage.arrange(template, edits)
        return when (this) {
            is Frame -> TemplateSnap.frame(page, edits, slot)
            is Content -> TemplateSnap.content(page, edits, slot)
            is Words -> TemplateSnap.words(page, edits, index)
            Info -> TemplateSnap.info(page, edits)
            Seam -> TemplateSnap.seam(template, edits)
        }
    }
}
