package com.retrocam.app.ui.layout

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.retrocam.app.template.OwnLayout
import com.retrocam.app.template.OwnLayouts
import com.retrocam.app.template.PhotoTemplate
import com.retrocam.app.template.TemplateEdits
import com.retrocam.app.template.TemplateGroup
import java.util.UUID

/**
 * The layouts the user made. The camera and the gallery share one shelf; every change of it goes to [onSave].
 * A layout that takes the place of another one gets a new id, so an id always stands for one and the same page.
 */
@Stable
class OwnLayoutShelf(start: List<PhotoTemplate> = emptyList(), private val onSave: (List<PhotoTemplate>) -> Unit = {}) {

    var layouts: List<PhotoTemplate> by mutableStateOf(start)
        private set

    fun has(layout: PhotoTemplate): Boolean = layouts.any { it.id == layout.id }

    /** What to call a page made of [template]. One of the user's own keeps its name and is replaced. */
    fun suggestedName(template: PhotoTemplate): String =
        if (template.group == TemplateGroup.OWN) template.displayName
        else OwnLayouts.names.free(layouts, template.displayName.take(OwnLayouts.NAME_LENGTH - MINE.length).trimEnd() + MINE)

    /** Keeps the [template] with all [edits] as a layout of its own. */
    fun keep(template: PhotoTemplate, edits: TemplateEdits, name: String): OwnLayout {
        val called = OwnLayouts.names.tidy(name).ifEmpty { OwnLayouts.names.next(layouts) }
        return OwnLayouts.from(template, edits, called, id = "own_" + UUID.randomUUID()).also { change(OwnLayouts.names.with(layouts, it.template)) }
    }

    fun rename(layout: PhotoTemplate, name: String) = change(OwnLayouts.names.renamed(layouts, layout, name))

    fun remove(layout: PhotoTemplate) = change(layouts.filter { it.id != layout.id })

    private fun change(next: List<PhotoTemplate>) {
        if (next == layouts) return
        layouts = next
        onSave(next)
    }

    private companion object {
        const val MINE = " saya"
    }
}
