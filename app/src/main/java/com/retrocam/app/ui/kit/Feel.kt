package com.retrocam.app.ui.kit

import androidx.compose.runtime.staticCompositionLocalOf

/** What a hand notices at a control: a short vibration together with a sound of the same weight. */
enum class Feel {
    /** A small line passes the marker of a ring. */
    TICK,

    /** A ring falls into its next notch. */
    NOTCH,

    /** Something heavy comes to rest: a ring, a sheet. */
    LAND,

    /** The finger pushes a control down. */
    PRESS,

    /** The control comes back up. */
    RELEASE,

    /** A ring meets its end, or something cannot be done. */
    STOP,

    /** A mode goes on or off. */
    SWITCH,

    /** A photo is being taken. */
    SHUTTER,

    /** Something the user waited for is ready. */
    DONE,
}

/** How strongly the phone vibrates under the finger. */
enum class VibrationLevel(val label: String, val factor: Float) {
    OFF("Mati", 0f),
    SOFT("Halus", 0.45f),
    NORMAL("Sedang", 0.75f),
    STRONG("Kuat", 1f),
    ;

    companion object {
        fun decode(name: String?): VibrationLevel = entries.firstOrNull { it.name == name } ?: NORMAL
    }
}

fun interface Touch {
    /** [strength] from 0 to 1; a slowly turned ring clicks softer than a fast one. */
    fun feel(what: Feel, strength: Float)

    fun feel(what: Feel) = feel(what, 1f)
}

/** Nothing happens unless the activity provides the phone's own vibration and sound. */
val LocalTouch = staticCompositionLocalOf { Touch { _, _ -> } }
