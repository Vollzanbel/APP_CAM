package com.retrocam.app.storage

/**
 * How much of the shared photo library RetroCam may read. Photos taken by the current installation
 * are always readable; anything older (e.g. before a reinstall) needs the system photo permission.
 */
enum class GalleryAccess {
    FULL,
    SELECTED_ONLY,
    OWN_PHOTOS_ONLY,
}

/** Pure-Kotlin mapping of Android versions to photo permissions, unit-testable without a device. */
object GalleryAccessPolicy {

    const val READ_EXTERNAL_STORAGE = "android.permission.READ_EXTERNAL_STORAGE"
    const val READ_MEDIA_IMAGES = "android.permission.READ_MEDIA_IMAGES"
    const val READ_MEDIA_VISUAL_USER_SELECTED = "android.permission.READ_MEDIA_VISUAL_USER_SELECTED"

    fun requiredPermissions(sdkInt: Int): List<String> = when {
        sdkInt >= 34 -> listOf(READ_MEDIA_IMAGES, READ_MEDIA_VISUAL_USER_SELECTED)
        sdkInt >= 33 -> listOf(READ_MEDIA_IMAGES)
        else -> listOf(READ_EXTERNAL_STORAGE)
    }

    fun resolve(sdkInt: Int, isGranted: (String) -> Boolean): GalleryAccess {
        val fullPermission = if (sdkInt >= 33) READ_MEDIA_IMAGES else READ_EXTERNAL_STORAGE
        return when {
            isGranted(fullPermission) -> GalleryAccess.FULL
            sdkInt >= 34 && isGranted(READ_MEDIA_VISUAL_USER_SELECTED) -> GalleryAccess.SELECTED_ONLY
            else -> GalleryAccess.OWN_PHOTOS_ONLY
        }
    }
}
