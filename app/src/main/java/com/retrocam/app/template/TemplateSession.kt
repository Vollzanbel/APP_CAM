package com.retrocam.app.template

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.ViewModel

/** Chosen template and the photos taken for it; survives turning the phone and visiting other screens. */
class TemplateSession : ViewModel() {

    var template by mutableStateOf<PhotoTemplate?>(null)
        private set
    var progress by mutableStateOf(TemplateProgress(0))
        private set
    var edits by mutableStateOf(TemplateEdits())
    private val taken = mutableStateMapOf<Int, ImageBitmap>()
    val photos: Map<Int, ImageBitmap> get() = taken

    /** Starts [template] with empty slots, or goes back to single photos with null. */
    fun start(template: PhotoTemplate?) {
        this.template = template
        clear()
    }

    fun clear() {
        taken.clear()
        edits = TemplateEdits()
        progress = TemplateProgress(template?.slots?.size ?: 0)
    }

    /** Photos of two slots change places. */
    fun swap(first: Int, second: Int) {
        val a = taken[first] ?: return
        val b = taken[second] ?: return
        taken[first] = b
        taken[second] = a
        edits = edits.withoutShift(first).withoutShift(second)
    }

    fun add(slot: Int, photo: ImageBitmap) {
        taken[slot] = photo
        progress = progress.taken(slot)
        edits = edits.withoutShift(slot)
    }

    fun retake(slot: Int) {
        progress = progress.retaking(slot)
    }

    fun cancelRetake() {
        progress = progress.cancelRetake()
    }
}
