package com.retrocam.app.ui.layout

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** What was used before, the newest first: the first page of the list of layouts, and suggestions while writing. */
@Stable
class LayoutMemory(layouts: List<String> = emptyList(), captions: List<String> = emptyList(), private val onKeep: (LayoutMemory) -> Unit = {}) {

    /** Ids of the layouts. */
    var layouts by mutableStateOf(layouts)
        private set
    var captions by mutableStateOf(captions)
        private set

    /** After a picture was saved with a [layout] and the words the user [wrote] on it. */
    fun used(layout: String, wrote: List<String>) {
        layouts = (listOf(layout) + layouts).distinct().take(LAYOUTS)
        captions = (wrote.map(String::trim).filter(String::isNotEmpty) + captions).distinct().take(CAPTIONS)
        onKeep(this)
    }

    private companion object {
        const val LAYOUTS = 9
        const val CAPTIONS = 12
    }
}
