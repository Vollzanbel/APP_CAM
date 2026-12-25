package com.retrocam.app.ui.pro

import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.retrocam.app.recipe.ColorGrade
import com.retrocam.app.recipe.GradePresets
import com.retrocam.app.recipe.scaled

/**
 * Keeps the work on the colours of a look. Every step can be taken back, and the whole grade can be made
 * weaker or stronger without forgetting what it was. [clock] counts milliseconds.
 */
@Stable
class GradeBench(start: ColorGrade = ColorGrade.NEUTRAL, private val clock: () -> Long = { System.nanoTime() / 1_000_000 }) {

    private data class Step(val base: ColorGrade, val amount: Float)

    private var now by mutableStateOf(Step(start, 1f))
    private var past by mutableStateOf<List<Step>>(emptyList())
    private var lastControl: String? = null
    private var lastTime = 0L

    /** The grade as it was put together, before [amount] makes it weaker or stronger. */
    val base: ColorGrade get() = now.base
    val amount: Float get() = now.amount

    /** What the picture gets. */
    val grade: ColorGrade by derivedStateOf { now.base.scaled(now.amount) }
    val canUndo: Boolean get() = past.isNotEmpty()

    /** Puts another grade on the bench because the whole look changed; nothing of it can be taken back. */
    fun start(grade: ColorGrade) {
        if (grade == this.grade && !canUndo) return
        now = Step(grade, 1f)
        past = emptyList()
        lastControl = null
    }

    /** One movement of [control]. A turn of the same ring is taken back as a whole. */
    fun change(control: String, next: ColorGrade) = step(control, Step(next, 1f))

    fun changeAmount(amount: Float) = step("amount", now.copy(amount = if (amount.isFinite()) amount.coerceIn(0f, MOST) else 1f))

    fun undo() {
        now = past.lastOrNull() ?: return
        past = past.dropLast(1)
        lastControl = null
    }

    /** All steps for [restore], the present one last. */
    fun save(): List<String> = (past + now).flatMap { listOf(GradePresets.encodeGrade(it.base).orEmpty(), it.amount.toString()) }

    private fun step(control: String, next: Step) {
        if (next == now) return
        val time = clock()
        if (control != lastControl || time - lastTime > PAUSE_MS) past = (past + now).takeLast(DEPTH)
        lastControl = control
        lastTime = time
        now = next
    }

    companion object {
        /** A grade can be pushed this far beyond what was set. */
        const val MOST = 1.5f
        private const val PAUSE_MS = 900L
        private const val DEPTH = 40

        fun restore(saved: List<String>): GradeBench = GradeBench().apply {
            val steps = saved.chunked(2) { (grade, amount) -> Step(GradePresets.decodeGrade(grade), amount.toFloat()) }
            now = steps.lastOrNull() ?: now
            past = steps.dropLast(1)
        }
    }
}
