package com.retrocam.app.ui

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.retrocam.app.camera.Exposure
import com.retrocam.app.effects.ExposureMix

/** One photo of several exposures on the same film. It survives turning the phone and the way to another camera. */
@Stable
class DoubleExposure : ViewModel() {

    /** How many exposures make the photo; 0 while every photo stands alone. */
    var count by mutableIntStateOf(0)
        private set

    var mix by mutableStateOf(ExposureMix.EVEN)
        private set

    /** What the film has seen so far. */
    var shots by mutableStateOf<List<Exposure>>(emptyList())
        private set

    val isOn: Boolean get() = count > 0

    /** The next exposure finishes the photo. */
    val isLast: Boolean get() = shots.size + 1 >= count

    fun start() {
        count = FEWEST
    }

    /** Also takes what is there out of the camera. */
    fun end() {
        count = 0
        shots = emptyList()
    }

    fun nextCount() {
        count = countAfter(count, shots.size)
    }

    fun nextMix() {
        mix = mix.next()
    }

    fun add(exposure: Exposure) {
        shots = shots + exposure
    }

    /** Takes the last exposure back, which no real film allows. */
    fun undo() {
        shots = shots.dropLast(1)
    }

    /** The photo is made; the next one starts on a new piece of film. */
    fun windOn() {
        shots = emptyList()
    }

    companion object {
        const val FEWEST = 2
        const val MOST = 4

        /** What is on the film already cannot become less, and there is always one exposure to come. */
        fun countAfter(count: Int, taken: Int): Int = if (count < MOST) count + 1 else maxOf(FEWEST, taken + 1)
    }
}
