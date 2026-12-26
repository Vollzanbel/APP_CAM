package com.retrocam.app.ui.kit

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Some work that can be taken back step by step. What one control does without a longer pause is one step,
 * so a turn of a ring is taken back as a whole. [clock] counts milliseconds.
 */
@Stable
class Steps<T>(start: T, private val clock: () -> Long = { System.nanoTime() / 1_000_000 }) {

    var now by mutableStateOf(start)
        private set
    private var past by mutableStateOf<List<T>>(emptyList())
    private var lastControl: String? = null
    private var lastTime = 0L

    val canUndo: Boolean get() = past.isNotEmpty()

    /** Every step for [restore], the present one last. */
    val all: List<T> get() = past + now

    /** Begins anew from [state]; nothing before it can be taken back. */
    fun start(state: T) = restore(listOf(state))

    fun restore(steps: List<T>) {
        now = steps.lastOrNull() ?: return
        past = steps.dropLast(1)
        lastControl = null
    }

    fun step(control: String, next: T) {
        if (next == now) return
        val time = clock()
        if (control != lastControl || time - lastTime > PAUSE_MS) past = (past + now).takeLast(DEPTH)
        lastControl = control
        lastTime = time
        now = next
    }

    fun undo() {
        now = past.lastOrNull() ?: return
        past = past.dropLast(1)
        lastControl = null
    }

    private companion object {
        const val PAUSE_MS = 900L
        const val DEPTH = 40
    }
}
