package com.retrocam.app.ui.pro

import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import com.retrocam.app.recipe.ColorGrade
import com.retrocam.app.recipe.GradePresets
import com.retrocam.app.recipe.scaled
import com.retrocam.app.ui.kit.Steps

/**
 * Keeps the work on the colours of a look. Every step can be taken back, and the whole grade can be made
 * weaker or stronger without forgetting what it was. [clock] counts milliseconds.
 */
@Stable
class GradeBench(start: ColorGrade = ColorGrade.NEUTRAL, clock: () -> Long = { System.nanoTime() / 1_000_000 }) {

    private data class Step(val base: ColorGrade, val amount: Float)

    private val steps = Steps(Step(start, 1f), clock)

    /** The grade as it was put together, before [amount] makes it weaker or stronger. */
    val base: ColorGrade get() = steps.now.base
    val amount: Float get() = steps.now.amount

    /** What the picture gets. */
    val grade: ColorGrade by derivedStateOf { steps.now.base.scaled(steps.now.amount) }
    val canUndo: Boolean get() = steps.canUndo

    /** Puts another grade on the bench because the whole look changed; nothing of it can be taken back. */
    fun start(grade: ColorGrade) {
        if (grade == this.grade && !canUndo) return
        steps.start(Step(grade, 1f))
    }

    /** One movement of [control]. */
    fun change(control: String, next: ColorGrade) = steps.step(control, Step(next, 1f))

    fun changeAmount(amount: Float) = steps.step("amount", steps.now.copy(amount = if (amount.isFinite()) amount.coerceIn(0f, MOST) else 1f))

    fun undo() = steps.undo()

    /** All steps for [restore], the present one last. */
    fun save(): List<String> = steps.all.flatMap { listOf(GradePresets.encodeGrade(it.base).orEmpty(), it.amount.toString()) }

    companion object {
        /** A grade can be pushed this far beyond what was set. */
        const val MOST = 1.5f

        fun restore(saved: List<String>): GradeBench = GradeBench().apply {
            steps.restore(saved.chunked(2) { (grade, amount) -> Step(GradePresets.decodeGrade(grade), amount.toFloat()) })
        }
    }
}
