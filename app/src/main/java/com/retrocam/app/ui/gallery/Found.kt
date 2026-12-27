package com.retrocam.app.ui.gallery

import androidx.compose.runtime.Immutable
import com.retrocam.app.storage.GalleryEntry

/** Photos and videos that fit, the newest first, and those that perhaps do, the likeliest first. */
@Immutable
class Found(val sure: List<GalleryEntry> = emptyList(), val maybe: List<GalleryEntry> = emptyList()) {
    val all: List<GalleryEntry> = sure + maybe

    fun without(entry: GalleryEntry) = Found(sure.filterNot { it.mediaId == entry.mediaId }, maybe.filterNot { it.mediaId == entry.mediaId })

    /** Where the photo with this number lies on the contact sheet of the answer, on which both parts have a title. Null when it was not found. */
    fun placeOf(mediaId: Long): Int? {
        val at = all.indexOfFirst { it.mediaId == mediaId }
        return if (at < 0) null else if (at < sure.size) at + 1 else at + 1 + (if (sure.isEmpty()) 0 else 1)
    }
}

/** Something that takes a while, told in words, and how much of it is done from 0 to 1. */
@Immutable
data class Learning(val text: String, val part: Float) {
    companion object {
        /** [done] of [count] are finished, and the rest takes [remaining]. */
        fun of(what: String, done: Int, count: Int, remaining: String? = null) =
            Learning("$what, ${done + 1} dari $count" + remaining?.let { ", $it" }.orEmpty(), done / count.coerceAtLeast(1).toFloat())
    }
}
