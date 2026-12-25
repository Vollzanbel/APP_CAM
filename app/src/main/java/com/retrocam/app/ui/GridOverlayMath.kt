package com.retrocam.app.ui

import com.retrocam.app.ui.pro.GridKind
import kotlin.math.min

/** Places of the helping lines for every shape of the picture; pure math, so it can be tested. */
object GridOverlayMath {

    data class LineSegment(
        val startX: Float,
        val startY: Float,
        val endX: Float,
        val endY: Float,
    )

    /** Squares along the shorter side. */
    private const val SQUARES = 4
    private const val GOLDEN = 0.381966f

    fun lines(kind: GridKind, width: Float, height: Float): List<LineSegment> {
        if (width <= 0f || height <= 0f) return emptyList()
        return when (kind) {
            GridKind.THIRDS -> cross(width, height, listOf(1f / 3f, 2f / 3f))
            GridKind.GOLDEN -> cross(width, height, listOf(GOLDEN, 1f - GOLDEN))
            GridKind.CENTRE -> cross(width, height, listOf(0.5f))
            GridKind.DIAGONALS -> listOf(LineSegment(0f, 0f, width, height), LineSegment(width, 0f, 0f, height))
            GridKind.SQUARES -> {
                val side = min(width, height) / SQUARES
                around(width, side).map { LineSegment(it, 0f, it, height) } + around(height, side).map { LineSegment(0f, it, width, it) }
            }
        }
    }

    private fun cross(width: Float, height: Float, parts: List<Float>): List<LineSegment> =
        parts.map { LineSegment(width * it, 0f, width * it, height) } + parts.map { LineSegment(0f, height * it, width, height * it) }

    /** Places every [side], counted from the middle, so what is cut off at both ends is equally wide. */
    private fun around(length: Float, side: Float): List<Float> {
        val middle = length / 2f
        val half = ((middle - side * 0.02f) / side).toInt()
        return (-half..half).map { middle + it * side }
    }
}
