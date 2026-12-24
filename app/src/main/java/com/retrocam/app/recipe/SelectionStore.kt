package com.retrocam.app.recipe

import android.content.Context

/**
 * Persists and restores the last chosen Camera, Lens, and Film IDs plus the display switches.
 */
class SelectionStore(context: Context) {

    data class SavedSelection(
        val cameraId: String?,
        val lensId: String?,
        val filmId: String?,
        val gridEnabled: Boolean = false,
        val showPerformance: Boolean = false,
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

    companion object {
        private const val PREFS_NAME = "retrocam_selection"
        private const val KEY_CAMERA_ID = "camera_id"
        private const val KEY_LENS_ID = "lens_id"
        private const val KEY_FILM_ID = "film_id"
        private const val KEY_GRID_ENABLED = "grid_enabled"
        private const val KEY_SHOW_PERFORMANCE = "show_performance"
    }
}
