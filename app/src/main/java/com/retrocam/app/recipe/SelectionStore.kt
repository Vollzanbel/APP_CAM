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
        val soundsEnabled: Boolean = true,
        /** The guide was finished or skipped. */
        val welcomeSeen: Boolean = false,
        /** The user has compared both photo results once and knows the choice. */
        val photoResultKnown: Boolean = false,
        /** Names of the features whose one-time explanation was read. */
        val tipsSeen: Set<String> = emptySet(),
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
        soundsEnabled = prefs.getBoolean(KEY_SOUNDS, true),
        welcomeSeen = prefs.getBoolean(KEY_WELCOME_SEEN, false),
        // Whoever already chose a result in the settings does not need the comparison.
        photoResultKnown = prefs.getBoolean(KEY_PHOTO_RESULT_KNOWN, prefs.contains(KEY_PHOTO_RESULT)),
        tipsSeen = prefs.getStringSet(KEY_TIPS_SEEN, null).orEmpty().toSet(),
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
        prefs.edit().putString(KEY_PHOTO_RESULT, result.name).putBoolean(KEY_PHOTO_RESULT_KNOWN, true).apply()
    }

    fun saveWelcomeSeen() {
        prefs.edit().putBoolean(KEY_WELCOME_SEEN, true).apply()
    }

    fun saveTipsSeen(tips: Set<String>) {
        prefs.edit().putStringSet(KEY_TIPS_SEEN, tips).apply()
    }

    /** The guide, the first comparison, and the explanations appear again; all choices stay. */
    fun restartGuide() {
        prefs.edit()
            .putBoolean(KEY_WELCOME_SEEN, false)
            .putBoolean(KEY_PHOTO_RESULT_KNOWN, false)
            .remove(KEY_TIPS_SEEN)
            .apply()
    }

    fun saveKeepOriginal(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_KEEP_ORIGINAL, enabled).apply()
    }

    fun saveVolumeShutter(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_VOLUME_SHUTTER, enabled).apply()
    }

    fun saveSoundsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SOUNDS, enabled).apply()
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
        private const val KEY_SOUNDS = "sounds"
        private const val KEY_WELCOME_SEEN = "welcome_seen"
        private const val KEY_PHOTO_RESULT_KNOWN = "photo_result_known"
        private const val KEY_TIPS_SEEN = "tips_seen"
    }
}
