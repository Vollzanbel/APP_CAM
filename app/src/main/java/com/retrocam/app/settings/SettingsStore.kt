package com.retrocam.app.settings

import android.content.Context
import com.retrocam.app.camera.FrameRatio
import com.retrocam.app.camera.PhotoResult
import com.retrocam.app.recipe.ColorGrade
import com.retrocam.app.recipe.GradePreset
import com.retrocam.app.recipe.GradePresets
import com.retrocam.app.recipe.LookIds
import com.retrocam.app.recipe.LookStrength
import com.retrocam.app.ui.OWN_LOOK
import com.retrocam.app.ui.kit.VibrationLevel
import com.retrocam.app.ui.pro.GridKind
import com.retrocam.app.ui.pro.PeakingMode
import com.retrocam.app.ui.pro.ZebraLevel
import com.retrocam.app.ui.theme.Finish

/** Everything the settings screen changes. */
data class AppSettings(
    val finish: Finish = Finish.BLACK,
    val vibration: VibrationLevel = VibrationLevel.NORMAL,
    val sounds: Boolean = true,
    /** Shows the strength ring on the picture after a new camera, lens, film, or package. */
    val effectDial: Boolean = true,
    val grid: Boolean = false,
    val gridKind: GridKind = GridKind.THIRDS,
    /** A line that shows whether the phone is held straight. */
    val level: Boolean = false,
    // These help in the Pro mode only.
    val histogram: Boolean = false,
    val zebra: ZebraLevel = ZebraLevel.OFF,
    val peaking: PeakingMode = PeakingMode.AUTO,
    val volumeShutter: Boolean = true,
    val photoResult: PhotoResult = PhotoResult.CAMERA,
    val keepOriginal: Boolean = false,
    val showPerformance: Boolean = false,
)

/** Keeps every choice of the user from one start of the app to the next. */
class SettingsStore(context: Context) {

    data class Saved(
        val look: LookIds?,
        /** The last combination put together by hand. */
        val ownLook: LookIds?,
        val strength: LookStrength,
        /** Colours worked on by hand, part of the last look. */
        val grade: ColorGrade,
        /** The same for [ownLook]. */
        val ownLookGrade: ColorGrade,
        /** Colour work the user saved under a name. */
        val ownGrades: List<GradePreset>,
        val settings: AppSettings,
        /** Null means every camera uses its own ratio. */
        val frameRatio: FrameRatio?,
        /** The guide was finished or skipped. */
        val welcomeSeen: Boolean,
        /** The user has compared both photo results once and knows the choice. */
        val photoResultKnown: Boolean,
        /** Names of the features whose one-time explanation was read. */
        val tipsSeen: Set<String>,
    )

    // The file keeps its first name, so an update of the app does not lose the choices made before.
    private val prefs = context.applicationContext.getSharedPreferences("retrocam_selection", Context.MODE_PRIVATE)

    fun load(): Saved {
        // Whoever already chose a result in the settings does not need the comparison.
        val resultKnown = prefs.getBoolean(PHOTO_RESULT_KNOWN, prefs.contains(PHOTO_RESULT))
        if (!prefs.contains(PHOTO_RESULT_KNOWN)) savePhotoResultKnown(resultKnown)
        val look = LookIds.of(prefs.getString(CAMERA, null), prefs.getString(LENS, null), prefs.getString(FILM, null))
        return Saved(
            look = look,
            ownLook = LookIds.decode(prefs.getString(OWN_LOOK, null)) ?: look,
            strength = LookStrength.decode(prefs.getString(STRENGTH, null)),
            grade = GradePresets.decodeGrade(prefs.getString(GRADE, null)),
            ownLookGrade = GradePresets.decodeGrade(prefs.getString(OWN_LOOK_GRADE, null)),
            ownGrades = GradePresets.decode(prefs.getString(OWN_GRADES, null)),
            settings = AppSettings(
                finish = Finish.named(prefs.getString(FINISH, null)),
                vibration = VibrationLevel.decode(prefs.getString(VIBRATION, null)),
                sounds = prefs.getBoolean(SOUNDS, true),
                effectDial = prefs.getBoolean(EFFECT_DIAL, true),
                grid = prefs.getBoolean(GRID, false),
                gridKind = named(prefs.getString(GRID_KIND, null), GridKind.THIRDS),
                level = prefs.getBoolean(LEVEL, false),
                histogram = prefs.getBoolean(HISTOGRAM, false),
                zebra = named(prefs.getString(ZEBRA, null), ZebraLevel.OFF),
                peaking = named(prefs.getString(PEAKING, null), PeakingMode.AUTO),
                volumeShutter = prefs.getBoolean(VOLUME_SHUTTER, true),
                photoResult = PhotoResult.decode(prefs.getString(PHOTO_RESULT, null)),
                keepOriginal = prefs.getBoolean(KEEP_ORIGINAL, false),
                showPerformance = prefs.getBoolean(SHOW_PERFORMANCE, false),
            ),
            frameRatio = FrameRatio.decode(prefs.getString(FRAME_RATIO, null)),
            welcomeSeen = prefs.getBoolean(WELCOME_SEEN, false),
            photoResultKnown = resultKnown,
            tipsSeen = prefs.getStringSet(TIPS_SEEN, null).orEmpty().toSet(),
        )
    }

    fun saveLook(look: LookIds, own: LookIds) {
        prefs.edit()
            .putString(CAMERA, look.camera)
            .putString(LENS, look.lens)
            .putString(FILM, look.film)
            .putString(OWN_LOOK, own.encode())
            .apply()
    }

    fun saveStrength(strength: LookStrength) {
        prefs.edit().putString(STRENGTH, strength.encode()).apply()
    }

    fun saveGrade(grade: ColorGrade, ownLook: ColorGrade) {
        prefs.edit()
            .putString(GRADE, GradePresets.encodeGrade(grade))
            .putString(OWN_LOOK_GRADE, GradePresets.encodeGrade(ownLook))
            .apply()
    }

    fun saveOwnGrades(grades: List<GradePreset>) {
        prefs.edit().putString(OWN_GRADES, GradePresets.encode(grades)).apply()
    }

    fun saveSettings(settings: AppSettings) {
        prefs.edit()
            .putString(FINISH, settings.finish.name)
            .putString(VIBRATION, settings.vibration.name)
            .putBoolean(SOUNDS, settings.sounds)
            .putBoolean(EFFECT_DIAL, settings.effectDial)
            .putBoolean(GRID, settings.grid)
            .putString(GRID_KIND, settings.gridKind.name)
            .putBoolean(LEVEL, settings.level)
            .putBoolean(HISTOGRAM, settings.histogram)
            .putString(ZEBRA, settings.zebra.name)
            .putString(PEAKING, settings.peaking.name)
            .putBoolean(VOLUME_SHUTTER, settings.volumeShutter)
            .putString(PHOTO_RESULT, settings.photoResult.name)
            .putBoolean(KEEP_ORIGINAL, settings.keepOriginal)
            .putBoolean(SHOW_PERFORMANCE, settings.showPerformance)
            .apply()
    }

    fun saveFrameRatio(ratio: FrameRatio?) {
        prefs.edit().putString(FRAME_RATIO, ratio?.encode()).apply()
    }

    fun savePhotoResultKnown(known: Boolean) {
        prefs.edit().putBoolean(PHOTO_RESULT_KNOWN, known).apply()
    }

    fun saveWelcomeSeen() {
        prefs.edit().putBoolean(WELCOME_SEEN, true).apply()
    }

    fun saveTipsSeen(tips: Set<String>) {
        prefs.edit().putStringSet(TIPS_SEEN, tips).apply()
    }

    /** The guide, the first comparison, and the explanations appear again; all choices stay. */
    fun restartGuide() {
        prefs.edit()
            .putBoolean(WELCOME_SEEN, false)
            .putBoolean(PHOTO_RESULT_KNOWN, false)
            .remove(TIPS_SEEN)
            .apply()
    }

    private inline fun <reified T : Enum<T>> named(name: String?, usual: T): T = enumValues<T>().firstOrNull { it.name == name } ?: usual

    private companion object {
        const val CAMERA = "camera_id"
        const val LENS = "lens_id"
        const val FILM = "film_id"
        const val OWN_LOOK = "own_look"
        const val STRENGTH = "strength"
        const val GRADE = "grade"
        const val OWN_LOOK_GRADE = "own_look_grade"
        const val OWN_GRADES = "own_grades"
        const val FINISH = "finish"
        const val VIBRATION = "vibration"
        const val SOUNDS = "sounds"
        const val EFFECT_DIAL = "effect_dial"
        const val GRID = "grid_enabled"
        const val GRID_KIND = "grid_kind"
        const val LEVEL = "level"
        const val HISTOGRAM = "histogram"
        const val ZEBRA = "zebra"
        const val PEAKING = "peaking"
        const val VOLUME_SHUTTER = "volume_shutter"
        const val PHOTO_RESULT = "photo_result"
        const val PHOTO_RESULT_KNOWN = "photo_result_known"
        const val KEEP_ORIGINAL = "keep_original"
        const val SHOW_PERFORMANCE = "show_performance"
        const val FRAME_RATIO = "frame_ratio"
        const val WELCOME_SEEN = "welcome_seen"
        const val TIPS_SEEN = "tips_seen"
    }
}
