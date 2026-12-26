package com.retrocam.app.storage

/**
 * How much of the shared photo library RetroCam may read. What the current installation has made
 * is always readable; anything older (e.g. before a reinstall) needs the system permissions for photos and videos.
 */
enum class GalleryAccess {
    FULL,
    SELECTED_ONLY,
    OWN_FILES_ONLY,
}

/** Pure-Kotlin mapping of Android versions to these permissions, unit-testable without a device. */
object GalleryAccessPolicy {

    const val READ_EXTERNAL_STORAGE = "android.permission.READ_EXTERNAL_STORAGE"
    const val READ_MEDIA_IMAGES = "android.permission.READ_MEDIA_IMAGES"
    const val READ_MEDIA_VIDEO = "android.permission.READ_MEDIA_VIDEO"
    const val READ_MEDIA_VISUAL_USER_SELECTED = "android.permission.READ_MEDIA_VISUAL_USER_SELECTED"

    fun requiredPermissions(sdkInt: Int): List<String> = when {
        sdkInt >= 34 -> listOf(READ_MEDIA_IMAGES, READ_MEDIA_VIDEO, READ_MEDIA_VISUAL_USER_SELECTED)
        sdkInt >= 33 -> listOf(READ_MEDIA_IMAGES, READ_MEDIA_VIDEO)
        else -> listOf(READ_EXTERNAL_STORAGE)
    }

    fun resolve(sdkInt: Int, isGranted: (String) -> Boolean): GalleryAccess {
        val full = if (sdkInt >= 33) listOf(READ_MEDIA_IMAGES, READ_MEDIA_VIDEO) else listOf(READ_EXTERNAL_STORAGE)
        return when {
            full.all(isGranted) -> GalleryAccess.FULL
            sdkInt >= 34 && isGranted(READ_MEDIA_VISUAL_USER_SELECTED) -> GalleryAccess.SELECTED_ONLY
            else -> GalleryAccess.OWN_FILES_ONLY
        }
    }
}
