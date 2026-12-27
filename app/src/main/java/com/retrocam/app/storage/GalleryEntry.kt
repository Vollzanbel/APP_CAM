package com.retrocam.app.storage

/** A photo or a video, as far as the phone knows it without opening its file. */
data class GalleryEntry(
    val mediaId: Long,
    val isVideo: Boolean,
    val addedSeconds: Long,
    /** When its file was written last. */
    val changedSeconds: Long,
    /** How long a video lasts. */
    val lengthMs: Long = 0L,
)
