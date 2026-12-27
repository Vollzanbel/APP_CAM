package com.retrocam.app.template

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.math.sin

/** How wide the soft edge of a photo is on each of its sides, in template units. */
data class SoftEdge(val left: Float, val top: Float, val right: Float, val bottom: Float)

/** Outlines of the template forms, their soft edges, and the question which photo lies under a finger. */
object TemplateGeometry {

    private const val ROUND_STEPS = 180
    private const val TEAR_STEP = 16f

    /** Distance from one tooth of a stamp to the next, and of the bows and the ends of tape. */
    private const val TOOTH = 30f
    private const val BOW = 52f
    private const val JAG = 11f

    /** A soft edge may be this many times as wide as its side lies inside the page. */
    private const val MELTING = 10f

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
            TemplateForm.HEART -> heart(w, h)
            TemplateForm.STAR -> points(5, w, h, inner = 0.5f, fill = true)
            TemplateForm.BURST -> points(28, w, h, inner = 0.84f)
            TemplateForm.SPARK -> bulge(w, h, 0.55f)
            TemplateForm.TUBE -> bulge(w, h, 6f)
            TemplateForm.HEXAGON -> floatArrayOf(-w, 0f, -w / 2f, -h, w / 2f, -h, w, 0f, w / 2f, h, -w / 2f, h)
            TemplateForm.WAVE -> wave(w, h)
            TemplateForm.SCALLOP -> scallop(w, h)
            TemplateForm.STAMP -> stamp(w, h)
            TemplateForm.TICKET -> ticket(w, h)
            TemplateForm.TAPE -> tape(w, h)
            TemplateForm.BARCODE -> floatArrayOf(-w, -h, w, -h, w, h, -w, h)
            TemplateForm.CORNER -> floatArrayOf(-w, -h, w, -h, -w, h)
            TemplateForm.CIRCLED -> circled(w, h)
            TemplateForm.UNDERLINE -> floatArrayOf(-w, -h * 0.35f, 0f, -h * 0.75f, w, -h, w * 0.1f, h * 0.05f, -w * 0.72f, h * 0.45f, 0f, h * 0.55f, w * 0.66f, h)
            TemplateForm.ARROW -> arrow(w, h)
            TemplateForm.CROSS -> floatArrayOf(-w, -h * 0.92f, w * 0.94f, h, 0f, 0f, w, -h, -w * 0.9f, h * 0.96f)
            TemplateForm.CLIP -> clip(w, h)
        }
    }

    /** Bars of a barcode as start and width of each, in parts of the whole width. */
    fun bars(count: Int = 46): List<Pair<Float, Float>> {
        val widths = List(count * 2) { 1f + floor(noise(it, 11) * 3f) }
        val all = widths.sum()
        var at = 0f
        return widths.chunked(2) { (bar, gap) -> (at / all to bar / all).also { at += bar + gap } }
    }

    /** True when a point of the picture lies on the photo or its paper border, wherever [edit] moved it. */
    fun contains(slot: TemplateSlot, edit: SlotEdit, px: Float, py: Float): Boolean {
        val (lx, ly) = toSlot(slot, edit, px, py)
        val frame = slot.frame
        val onPaper = frame != null && (slot.form == TemplateForm.RECT || frame.form != null) &&
            lx in -(slot.width / 2f + frame.side)..(slot.width / 2f + frame.side) &&
            ly in -(slot.height / 2f + frame.top)..(slot.height / 2f + frame.bottom)
        return onPaper || inside(outline(slot.form, slot.width.toFloat(), slot.height.toFloat(), slot.points), lx, ly)
    }

    /**
     * The soft edge of a photo where [edit] put it. There is nothing to melt into beyond the border of the page, so a
     * side that lies there stays sharp, and one close to it has only a narrow soft edge.
     */
    fun softEdge(page: PhotoTemplate, slot: TemplateSlot, edit: SlotEdit): SoftEdge {
        val w = slot.width / 2f
        val h = slot.height / 2f
        val move = edit.move

        fun inside(x: Float, y: Float): Float {
            val (dx, dy) = turn(x * move.size, y * move.size, slot.rotation + move.turn)
            val px = slot.centerX + move.x + dx
            val py = slot.centerY + move.y + dy
            return minOf(px, py, page.width - px, page.height - py)
        }

        // The ends of a side can lie on other borders of the page while the side itself runs right across it.
        fun between(x1: Float, y1: Float, x2: Float, y2: Float, half: Float): Float =
            (maxOf(inside(x1, y1), inside((x1 + x2) / 2f, (y1 + y2) / 2f), inside(x2, y2)) * MELTING / move.size).coerceIn(0f, half * slot.feather)

        return SoftEdge(
            left = between(-w, -h, -w, h, w),
            top = between(-w, -h, w, -h, h),
            right = between(w, -h, w, h, w),
            bottom = between(-w, h, w, h, h),
        )
    }

    /** A point of the picture seen from the middle of the unturned slot. */
    fun toSlot(slot: TemplateSlot, edit: SlotEdit, px: Float, py: Float): Pair<Float, Float> {
        val dx = px - slot.centerX - edit.move.x
        val dy = py - slot.centerY - edit.move.y
        val (x, y) = turn(dx, dy, -(slot.rotation + edit.move.turn))
        return x / edit.move.size to y / edit.move.size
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

    /** [count] points; [fill] stretches the star until it touches all sides of its box. */
    private fun points(count: Int, w: Float, h: Float, inner: Float, fill: Boolean = false): FloatArray {
        val corners = List(count * 2) { i ->
            val a = -PI.toFloat() / 2f + i * PI.toFloat() / count
            val r = if (i % 2 == 0) 1f else inner
            r * cos(a) to r * sin(a)
        }
        val low = if (fill) corners.minOf { it.second } else -1f
        val high = if (fill) corners.maxOf { it.second } else 1f
        val wide = if (fill) corners.maxOf { it.first } else 1f
        return corners.flatMap { (x, y) -> listOf(x / wide * w, ((y - low) / (high - low) * 2f - 1f) * h) }.toFloatArray()
    }

    /** Between a star with four points (small [power]), an ellipse (2), and a rectangle (large). */
    private fun bulge(w: Float, h: Float, power: Float): FloatArray {
        val result = FloatArray(ROUND_STEPS * 2)
        for (i in 0 until ROUND_STEPS) {
            val a = i * 2f * PI.toFloat() / ROUND_STEPS
            result[i * 2] = w * sign(cos(a)) * abs(cos(a)).pow(2f / power)
            result[i * 2 + 1] = h * sign(sin(a)) * abs(sin(a)).pow(2f / power)
        }
        return result
    }

    private fun heart(w: Float, h: Float): FloatArray {
        val result = FloatArray(ROUND_STEPS * 2)
        for (i in 0 until ROUND_STEPS) {
            val a = i * 2f * PI.toFloat() / ROUND_STEPS
            val y = 13f * cos(a) - 5f * cos(2f * a) - 2f * cos(3f * a) - cos(4f * a)
            result[i * 2] = w * sin(a) * sin(a) * sin(a)
            // The highest place of this curve is 11.97, the lowest -17.
            result[i * 2 + 1] = h * (1f - (y + 17f) / 28.97f * 2f)
        }
        return result
    }

    private fun wave(w: Float, h: Float): FloatArray {
        val height = min(h * 0.1f, w * 0.045f)
        val steps = 96
        val top = List(steps + 1) { i ->
            val t = i.toFloat() / steps
            Pair((t * 2f - 1f) * w, height * (1f - sin(t * 4f * 2f * PI.toFloat())))
        }
        return (top.flatMap { (x, dy) -> listOf(x, -h + dy) } + top.reversed().flatMap { (x, dy) -> listOf(x, h - 2f * height + dy) }).toFloatArray()
    }

    /** Walks around the rectangle and lets [side] add what lies along each edge: start, direction, and length. */
    private fun around(w: Float, h: Float, side: MutableList<Float>.(x: Float, y: Float, dx: Float, dy: Float, length: Float) -> Unit): FloatArray {
        val points = ArrayList<Float>()
        points.side(-w, -h, 1f, 0f, 2f * w)
        points.side(w, -h, 0f, 1f, 2f * h)
        points.side(w, h, -1f, 0f, 2f * w)
        points.side(-w, h, 0f, -1f, 2f * h)
        return points.toFloatArray()
    }

    /** Half circles along an edge, cut in ([depth] above 0) or standing out. The inside lies on the right of the way. */
    private fun MutableList<Float>.bows(x: Float, y: Float, dx: Float, dy: Float, length: Float, count: Int, radius: Float, depth: Float) {
        val step = length / count
        for (i in 0 until count) {
            val middle = (i + 0.5f) * step
            for (k in 0..8) {
                val a = PI.toFloat() * k / 8f
                val along = middle - radius * cos(a)
                val across = depth * sin(a)
                this += x + dx * along - dy * across
                this += y + dy * along + dx * across
            }
        }
    }

    private fun stamp(w: Float, h: Float) = around(w, h) { x, y, dx, dy, length ->
        this += x
        this += y
        bows(x, y, dx, dy, length, max(2, (length / TOOTH).roundToInt()), TOOTH * 0.29f, TOOTH * 0.29f)
    }

    private fun scallop(w: Float, h: Float): FloatArray {
        val out = BOW * 0.36f
        return around(w - out, h - out) { x, y, dx, dy, length ->
            val count = max(2, (length / BOW).roundToInt())
            bows(x, y, dx, dy, length, count, length / count / 2f, -out)
        }
    }

    private fun ticket(w: Float, h: Float): FloatArray {
        val bite = min(w, h) * 0.16f
        return around(w, h) { x, y, dx, dy, length ->
            this += x
            this += y
            if (dy != 0f) bows(x, y, dx, dy, length, count = 1, radius = bite, depth = bite)
        }
    }

    private fun tape(w: Float, h: Float): FloatArray {
        val teeth = max(3, (2f * h / JAG).roundToInt())
        val right = List(teeth * 2 + 1) { i -> listOf(w - if (i % 2 == 0) 0f else JAG * 0.55f, -h + i * h / teeth) }
        val left = List(teeth * 2 + 1) { i -> listOf(-w + if (i % 2 == 0) JAG * 0.55f else 0f, h - i * h / teeth) }
        return (right + left).flatten().toFloatArray()
    }

    /** A pencil that goes round once and a little further, never quite where it began. */
    private fun circled(w: Float, h: Float): FloatArray {
        val steps = 120
        val points = ArrayList<Float>()
        for (i in 0..steps) {
            val t = i.toFloat() / steps
            val a = -2.2f + t * 2f * PI.toFloat() * 1.12f
            val r = 0.9f + 0.1f * t + 0.025f * sin(3f * a + 1f)
            points += w * r * cos(a)
            points += h * r * sin(a)
        }
        return points.toFloatArray()
    }

    private fun arrow(w: Float, h: Float): FloatArray {
        val points = ArrayList<Float>()
        for (i in 0..24) {
            val t = i / 24f
            // From the lower left over a bow to the upper right.
            points += -w + 2f * w * t
            points += h * 0.9f - 1.5f * h * t.pow(0.6f) - 0.25f * h * sin(t * PI.toFloat())
        }
        val tipX = points[points.size - 2]
        val tipY = points.last()
        val head = min(w, h) * 0.55f
        points += listOf(tipX - head, tipY - head * 0.55f, tipX, tipY, tipX - head * 0.72f, tipY + head * 0.75f)
        return points.toFloatArray()
    }

    /** Bent wire: three turns, each around the one before. */
    private fun clip(w: Float, h: Float): FloatArray {
        val points = ArrayList<Float>()
        fun turn(left: Float, right: Float, y: Float, below: Boolean, toRight: Boolean) {
            val middle = (left + right) / 2f
            val r = (right - left) / 2f
            for (k in 0..14) {
                val a = PI.toFloat() * k / 14f
                points += middle + (if (toRight) -r else r) * cos(a)
                points += y + (if (below) r else -r) * sin(a)
            }
        }
        points += listOf(-w * 0.42f, -h * 0.3f)
        turn(-w * 0.42f, w * 0.62f, h * 0.62f, below = true, toRight = true)
        turn(-w, w * 0.62f, -h + w * 0.81f, below = false, toRight = false)
        turn(-w, w, h - w, below = true, toRight = true)
        points += listOf(w, -h * 0.45f)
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
    fun noise(index: Int, seed: Int): Float {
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
