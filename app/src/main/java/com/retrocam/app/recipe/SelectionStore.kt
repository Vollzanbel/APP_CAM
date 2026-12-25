package com.retrocam.app.recipe

import android.content.Context
import com.retrocam.app.camera.FrameRatio
import com.retrocam.app.camera.PhotoResult

/**
 * Persists and restores the last chosen Camera, Lens, and Film IDs plus the picture ratio and
 * the display switches.
 */
class SelectionStore(context: Context) {

    data class SavedSelection(
        val cameraId: String?,
        val lensId: String?,
        val filmId: String?,
        val gridEnabled: Boolean = false,
        val showPerformance: Boolean = false,
        val frameRatio: FrameRatio? = null,
        val photoResult: PhotoResult = PhotoResult.CAMERA,
        val keepOriginal: Boolean = false,
        val volumeShutter: Boolean = true,
    )

    private val prefs = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE,
    )

    fun load(): SavedSelection = SavedSelection(
        cameraId = prefs.getString(KEY_CAMERA_ID, null),
        lensId = prefs.getString(KEY_LENS_ID, null),
        filmId = prefs.getString(KEY_FILM_ID, null),
        gridEnabled = prefs.getBoolean(KEY_GRID_ENABLED, false),
        showPerformance = prefs.getBoolean(KEY_SHOW_PERFORMANCE, false),
        frameRatio = FrameRatio.decode(prefs.getString(KEY_FRAME_RATIO, null)),
        photoResult = PhotoResult.decode(prefs.getString(KEY_PHOTO_RESULT, null)),
        keepOriginal = prefs.getBoolean(KEY_KEEP_ORIGINAL, false),
        volumeShutter = prefs.getBoolean(KEY_VOLUME_SHUTTER, true),
    )

    fun save(cameraId: String?, lensId: String?, filmId: String?) {
        prefs.edit()
            .putString(KEY_CAMERA_ID, cameraId)
            .putString(KEY_LENS_ID, lensId)
            .putString(KEY_FILM_ID, filmId)
            .apply()
    }

    fun saveGridEnabled(enabled: Boolean) {
        prefs.edit()
            .putBoolean(KEY_GRID_ENABLED, enabled)
            .apply()
    }

    fun saveShowPerformance(enabled: Boolean) {
        prefs.edit()
            .putBoolean(KEY_SHOW_PERFORMANCE, enabled)
            .apply()
    }

    fun savePhotoResult(result: PhotoResult) {
        prefs.edit().putString(KEY_PHOTO_RESULT, result.name).apply()
    }

    fun saveKeepOriginal(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_KEEP_ORIGINAL, enabled).apply()
    }

    fun saveVolumeShutter(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_VOLUME_SHUTTER, enabled).apply()
    }

    /** Null means every camera uses its own ratio. */
    fun saveFrameRatio(ratio: FrameRatio?) {
        prefs.edit()
            .putString(KEY_FRAME_RATIO, ratio?.encode())
            .apply()
    }

    companion object {
        private const val PREFS_NAME = "retrocam_selection"
        private const val KEY_CAMERA_ID = "camera_id"
        private const val KEY_LENS_ID = "lens_id"
        private const val KEY_FILM_ID = "film_id"
        private const val KEY_GRID_ENABLED = "grid_enabled"
        private const val KEY_SHOW_PERFORMANCE = "show_performance"
        private const val KEY_FRAME_RATIO = "frame_ratio"
        private const val KEY_PHOTO_RESULT = "photo_result"
        private const val KEY_KEEP_ORIGINAL = "keep_original"
        private const val KEY_VOLUME_SHUTTER = "volume_shutter"
    }
}
