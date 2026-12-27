package com.retrocam.app.ui.layout

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.structuralEqualityPolicy
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import com.retrocam.app.recipe.OwnCombo
import com.retrocam.app.recipe.RecipeCatalog
import com.retrocam.app.template.KeptLayout
import com.retrocam.app.template.LayoutWork
import com.retrocam.app.template.OwnLayout
import com.retrocam.app.template.PhotoCredit
import com.retrocam.app.template.PhotoFacts
import com.retrocam.app.template.PhotoPalette
import com.retrocam.app.template.PhotoTemplate
import com.retrocam.app.template.TemplateEdits
import com.retrocam.app.template.TemplateGroup
import com.retrocam.app.template.TemplatePage
import com.retrocam.app.template.TemplateProgress
import com.retrocam.app.ui.kit.Steps

/** One photo on a layout: a picture for the screen and what is known about the full photo. */
@Immutable
class LayoutPhoto(
    val facts: PhotoFacts,
    val picture: ImageBitmap,
    /** Colour numbers of a very small copy, to find the main colours. */
    val sample: IntArray = IntArray(0),
) {
    val aspect: Float get() = picture.width.toFloat() / picture.height

    /** Taken for this layout, so it lies nowhere else. */
    val own: Boolean get() = facts.source.startsWith("file:")
}

/** The layout being filled, with every change to it step by step. Empty until a layout is chosen. */
@Stable
class LayoutBench(clock: () -> Long = { System.nanoTime() / 1_000_000 }) {

    private val steps = Steps<LayoutWork<LayoutPhoto>?>(null, clock)

    val work: LayoutWork<LayoutPhoto>? get() = steps.now
    val template: PhotoTemplate? get() = work?.template
    val edits: TemplateEdits get() = work?.edits ?: TemplateEdits()
    val canUndo: Boolean get() = steps.canUndo

    /** The page as it is drawn. */
    val page: PhotoTemplate? by derivedStateOf { work?.let { TemplatePage.arrange(it.template, it.edits) } }

    // Compared by content: a finger that moves something must not work out the colours of the photos again.
    val photos: Map<Int, LayoutPhoto> by derivedStateOf(structuralEqualityPolicy()) { work?.shown.orEmpty() }
    val pictures: Map<Int, ImageBitmap> by derivedStateOf(structuralEqualityPolicy()) { photos.mapValues { it.value.picture } }

    /** The main colours of all photos together. */
    val palette: List<Int> by derivedStateOf(structuralEqualityPolicy()) {
        val pixels = photos.values.flatMap { it.sample.asIterable() }
        if (pixels.isEmpty()) emptyList() else PhotoPalette.of(pixels.toIntArray())
    }

    private var aimed by mutableStateOf<Int?>(null)
    val progress: TemplateProgress by derivedStateOf(structuralEqualityPolicy()) { TemplateProgress(template?.slots?.size ?: 0, photos.keys, aimed) }

    /** Addresses of all photos that can still come back. */
    val used: Set<String> get() = steps.all.flatMap { it?.photos?.values.orEmpty() }.map { it.facts.source }.toSet()

    /** Puts something else on the bench; what was there before is gone. */
    fun start(work: LayoutWork<LayoutPhoto>?) {
        aimed = null
        steps.start(work)
    }

    /** Another layout for the same photos and words, or the first one. */
    fun choose(next: PhotoTemplate) {
        val now = work
        if (now == null) start(LayoutWork(next)) else steps.step("layout", now.on(next))
        aimed = null
    }

    /** The page became a layout of the user's [own]; it looks as before. */
    fun adopt(own: OwnLayout) {
        steps.step("own", work?.copy(template = own.template, edits = own.edits) ?: return)
    }

    /** A photo from the camera. Nothing before it can be taken back, or the photo itself would disappear again. */
    fun take(place: Int, photo: LayoutPhoto) {
        start(work?.with(place, photo) ?: return)
    }

    /** Photos from the phone, the first one [at] a certain place. */
    fun fill(photos: List<LayoutPhoto>, at: Int? = null) {
        val now = work ?: return
        if (photos.isEmpty()) return
        aimed = null
        steps.step("fill", now.filled(photos, at))
    }

    fun change(control: String, edits: TemplateEdits) {
        steps.step(control, work?.copy(edits = edits) ?: return)
    }

    fun swap(first: Int, second: Int) {
        steps.step("swap", work?.swapped(first, second) ?: return)
    }

    fun undo() {
        aimed = null
        steps.undo()
    }

    /** The camera fills this place next, or takes its photo again; null goes back to the first empty one. */
    fun aim(place: Int?) {
        aimed = place?.takeIf { it in 0 until progress.slotCount }
    }

    /** What the layout can tell about its photos. [own] are the packages of the user; [live] is the photo the camera is about to take. */
    fun notes(catalog: RecipeCatalog, own: List<OwnCombo>, live: PhotoCredit? = null): LayoutNotes {
        val credits = photos.toSortedMap().values.map { it.facts.credit(catalog, own) }
        return LayoutNotes.of(if (live == null) credits else credits + live, catalog, palette.map { Color(it) })
    }
}

/** The part that survives the end of the app. */
fun LayoutWork<LayoutPhoto>.kept(): KeptLayout =
    KeptLayout(template.id, photos.mapValues { it.value.facts }, edits, own = template.takeIf { it.group == TemplateGroup.OWN })
