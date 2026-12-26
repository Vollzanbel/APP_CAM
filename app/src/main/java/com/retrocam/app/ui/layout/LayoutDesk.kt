package com.retrocam.app.ui.layout

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.retrocam.app.template.PagePick
import com.retrocam.app.template.PhotoTemplate
import com.retrocam.app.template.TemplateEdits

/** The pages of the desk below a layout. */
enum class LayoutTab(val label: String) {
    LAYOUT("Susunan"),
    PHOTO("Foto"),
    WORDS("Tulisan"),
    INFO("Keterangan"),
    PAGE("Latar"),
}

/** What lies open on the desk of the layouts and what is chosen on the picture. */
@Stable
class LayoutDesk {
    var tab by mutableStateOf(LayoutTab.LAYOUT)
    private val fields = mutableStateMapOf<LayoutTab, String>()

    /** Number of the chosen photo and of the chosen words. */
    var photo by mutableIntStateOf(0)
        private set
    var words by mutableIntStateOf(0)
        private set

    /** Fingers move the frame of a photo instead of the photo in it. Null for what suits the layout best. */
    var framed by mutableStateOf<Boolean?>(null)

    /** Things fall into tidy places when they are close to one. */
    var snapping by mutableStateOf(true)

    /** The next photo that is touched changes places with the chosen one. */
    var swapping by mutableStateOf(false)

    /** The list of layouts lies over everything. */
    var listing by mutableStateOf(false)

    fun field(tab: LayoutTab): String? = fields[tab]

    fun choose(tab: LayoutTab, field: String) {
        fields[tab] = field
    }

    /** Opens the page of what was touched. */
    fun pick(pick: PagePick) {
        swapping = false
        when (pick) {
            is PagePick.Photo -> {
                photo = pick.slot
                tab = LayoutTab.PHOTO
            }
            is PagePick.Words -> {
                words = pick.index
                tab = LayoutTab.WORDS
            }
            PagePick.Info -> tab = LayoutTab.INFO
        }
    }

    /** Opens the value of the line between two joined photos. */
    fun showSeam() {
        tab = LayoutTab.LAYOUT
        choose(LayoutTab.LAYOUT, LayoutPages.SEAM_SHIFT)
    }

    /** What the open page is about, for the mark around it. */
    fun picked(page: PhotoTemplate, edits: TemplateEdits): PagePick? = when (tab) {
        LayoutTab.PHOTO -> PagePick.Photo(photo.coerceIn(page.slots.indices))
        LayoutTab.WORDS -> words.takeIf { it in page.texts.indices && !edits.text(it).hidden }?.let(PagePick::Words)
        LayoutTab.INFO -> PagePick.Info.takeIf { page.info != null }
        LayoutTab.LAYOUT, LayoutTab.PAGE -> null
    }

    /** For another layout or other photos. */
    fun reset() {
        tab = LayoutTab.LAYOUT
        photo = 0
        words = 0
        framed = null
        swapping = false
        listing = false
    }
}
