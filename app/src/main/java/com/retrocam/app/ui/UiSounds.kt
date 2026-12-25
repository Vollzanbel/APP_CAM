package com.retrocam.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback

/** Short sounds of the controls. */
enum class UiSound {
    /** A photo is being taken. */
    SHUTTER,

    /** One notch of a ruler, a slider, or the turning menu. */
    TICK,

    /** A mode went on or off. */
    SWITCH,

    /** Something the user waited for is ready. */
    DONE,
}

fun interface UiSounds {
    fun play(sound: UiSound)
}

/** Silent unless the activity provides a player. */
val LocalUiSounds = staticCompositionLocalOf { UiSounds {} }

/** A tick and a light vibration whenever [step] changes; a new [resetKey] starts over silently. */
@Composable
fun TickOnChange(step: Int, resetKey: Any? = null) {
    val sounds = LocalUiSounds.current
    val haptics = LocalHapticFeedback.current
    val last = remember(resetKey) { intArrayOf(step) }
    LaunchedEffect(step, resetKey) {
        if (last[0] != step) {
            last[0] = step
            sounds.play(UiSound.TICK)
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }
}
