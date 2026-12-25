package com.retrocam.app.template

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin

/** Outlines of the template forms and the question which photo lies under a finger. */
object TemplateGeometry {

    private const val ROUND_STEPS = 180
    private const val TEAR_STEP = 16f

    /**
     * Corners of a form around its own middle as x, y, x, y..., in template units. [grow] makes it
     * larger on every side; torn paper also gets a different edge, so a border never runs parallel.
     */
    fun outline(
        form: TemplateForm,
        width: Float,
        height: Float,
        points: List<Float> = emptyList(),
        grow: Float = 0f,
    ): FloatArray {
        val w = width / 2f + grow
        val h = height / 2f + grow
        return when (form) {
            TemplateForm.RECT -> floatArrayOf(-w, -h, w, -h, w, h, -w, h)
            TemplateForm.POLYGON -> FloatArray(points.size) { i -> if (i % 2 == 0) (points[i] * 2f - 1f) * w else (points[i] * 2f - 1f) * h }
            TemplateForm.OVAL -> round(w, h) { 1f }
            TemplateForm.BLOB -> round(w, h) { a -> 0.86f + 0.09f * sin(2f * a + 0.6f) + 0.05f * sin(3f * a + 2f) }
            TemplateForm.FLOWER -> round(w, h) { a -> 0.9f + 0.1f * cos(8f * a) }
            TemplateForm.ARCH -> arch(w, h)
            TemplateForm.TORN -> torn(w, h, seed = if (grow > 0f) 7 else 3)
        }
    }

    /** True when a point of the picture lies on the photo or its paper border, wherever [edit] moved it. */
    fun contains(slot: TemplateSlot, edit: SlotEdit, px: Float, py: Float): Boolean {
        val (lx, ly) = toSlot(slot, edit, px, py)
        val frame = slot.frame
        val onPaper = frame != null && slot.form == TemplateForm.RECT &&
            lx in -(slot.width / 2f + frame.side)..(slot.width / 2f + frame.side) &&
            ly in -(slot.height / 2f + frame.top)..(slot.height / 2f + frame.bottom)
        return onPaper || inside(outline(slot.form, slot.width.toFloat(), slot.height.toFloat(), slot.points), lx, ly)
    }

    /** A point of the picture seen from the middle of the unturned slot. */
    fun toSlot(slot: TemplateSlot, edit: SlotEdit, px: Float, py: Float): Pair<Float, Float> {
        val dx = px - slot.centerX - edit.moveX
        val dy = py - slot.centerY - edit.moveY
        val (x, y) = turn(dx, dy, -(slot.rotation + edit.turn))
        return x / edit.size to y / edit.size
    }

    /** Turns a direction clockwise on screen. */
    fun turn(dx: Float, dy: Float, degrees: Float): Pair<Float, Float> {
        val a = degrees * PI.toFloat() / 180f
        return dx * cos(a) - dy * sin(a) to dx * sin(a) + dy * cos(a)
    }

    private fun round(w: Float, h: Float, radius: (Float) -> Float): FloatArray {
        val result = FloatArray(ROUND_STEPS * 2)
        for (i in 0 until ROUND_STEPS) {
            val a = i * 2f * PI.toFloat() / ROUND_STEPS
            result[i * 2] = w * radius(a) * cos(a)
            result[i * 2 + 1] = h * radius(a) * sin(a)
        }
        return result
    }

    private fun arch(w: Float, h: Float): FloatArray {
        val points = ArrayList<Float>()
        val middle = -h + w.coerceAtMost(h * 2f)
        for (i in 0..ROUND_STEPS / 2) {
            val a = PI.toFloat() + i * PI.toFloat() / (ROUND_STEPS / 2)
            points += w * cos(a)
            points += middle + (middle + h) * sin(a)
        }
        points += listOf(w, h, -w, h)
        return points.toFloatArray()
    }

    private fun torn(w: Float, h: Float, seed: Int): FloatArray {
        val corners = floatArrayOf(-w, -h, w, -h, w, h, -w, h)
        val points = ArrayList<Float>()
        var step = 0
        for (side in 0 until 4) {
            val x1 = corners[side * 2]
            val y1 = corners[side * 2 + 1]
            val x2 = corners[(side * 2 + 2) % 8]
            val y2 = corners[(side * 2 + 3) % 8]
            val length = hypot(x2 - x1, y2 - y1)
            val count = max(1, (length / TEAR_STEP).toInt())
            for (i in 0 until count) {
                val t = i.toFloat() / count
                // Only inwards, so torn paper never becomes larger than its slot.
                val depth = 9f * noise(step, seed) + 5f * (1f + sin(t * length / 70f + seed + side))
                points += x1 + (x2 - x1) * t - (y2 - y1) / length * depth
                points += y1 + (y2 - y1) * t + (x2 - x1) / length * depth
                step++
            }
        }
        return points.toFloatArray()
    }

    /** Same "random" value from 0 to 1 on every call, so the paper looks identical on screen and when saved. */
    private fun noise(index: Int, seed: Int): Float {
        val value = sin(index * 12.9898 + seed * 78.233) * 43758.5453
        return (value - floor(value)).toFloat()
    }

    private fun inside(outline: FloatArray, px: Float, py: Float): Boolean {
        var result = false
        var j = outline.size - 2
        for (i in outline.indices step 2) {
            val yi = outline[i + 1]
            val yj = outline[j + 1]
            if ((yi > py) != (yj > py) && px < (outline[j] - outline[i]) * (py - yi) / (yj - yi) + outline[i]) {
                result = !result
            }
            j = i
        }
        return result
    }
}
