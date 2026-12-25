package com.retrocam.app.assistant

import kotlinx.serialization.Serializable

/** How often the user called a reading right or wrong, by the kind of picture. */
@Serializable
data class AccuracyTally(val right: Map<String, Int> = emptyMap(), val wrong: Map<String, Int> = emptyMap()) {

    val rightCount: Int get() = right.values.sum()
    val total: Int get() = rightCount + wrong.values.sum()
    val percent: Int get() = if (total == 0) 0 else (rightCount * 100f / total + 0.5f).toInt()

    /** The kind that is wrong most often; one mistake alone says nothing yet. */
    val weakest: String? get() = wrong.filterValues { it >= 2 }.maxByOrNull { it.value }?.key

    fun add(kind: String, correct: Boolean): AccuracyTally = change(kind, correct, 1)

    /** Takes a judgement back, for when the user changes their mind. */
    fun remove(kind: String, correct: Boolean): AccuracyTally = change(kind, correct, -1)

    private fun change(kind: String, correct: Boolean, by: Int): AccuracyTally {
        fun Map<String, Int>.changed() = (this + (kind to ((this[kind] ?: 0) + by).coerceAtLeast(0))).filterValues { it > 0 }
        return if (correct) copy(right = right.changed()) else copy(wrong = wrong.changed())
    }
}
