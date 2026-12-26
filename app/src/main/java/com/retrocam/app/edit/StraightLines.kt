package com.retrocam.app.edit

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/** A long straight line in a photo, or the edge of something. */
internal data class StraightLine(
    /** True when it stands rather than lies. */
    val stands: Boolean,
    /** Degrees it is turned clockwise away from upright, or from level. */
    val lean: Float,
    /** Its length, in parts of the side of the photo it runs along. */
    val length: Float,
    /** Where it passes: -1 at the left or upper edge of the photo, 0 in the middle, 1 at the other edge. */
    val place: Float,
)

/**
 * Finds the long lines of a photo that nearly stand or nearly lie. Wherever light and dark meet, the place votes for
 * the lines that could pass through it; lines with many votes are really there.
 */
internal object StraightLines {

    /** [pixels] are ARGB, row by row. */
    fun of(pixels: IntArray, width: Int, height: Int): List<StraightLine> {
        val scale = min(1f, EDGE / max(width, height).toFloat())
        val w = (width * scale).roundToInt()
        val h = (height * scale).roundToInt()
        if (min(w, h) < SMALLEST) return emptyList()
        val grey = FloatArray(width * height) { at ->
            val pixel = pixels[at]
            (0.30f * (pixel shr 16 and 255) + 0.59f * (pixel shr 8 and 255) + 0.11f * (pixel and 255)) / 255f
        }
        val small = blurred(narrowed(narrowed(grey, width, height, w), height, w, h), w, h)

        // How light changes at every place but the outermost ones, evened out over its neighbours.
        val across = w - 2
        val down = h - 2
        var xx = FloatArray(across * down)
        var yy = FloatArray(across * down)
        var xy = FloatArray(across * down)
        for (y in 0 until down) for (x in 0 until across) {
            val from = (y + 1) * w + x + 1
            val dx = (small[from + 1] - small[from - 1]) / 2f
            val dy = (small[from + w] - small[from - w]) / 2f
            val to = y * across + x
            xx[to] = dx * dx
            yy[to] = dy * dy
            xy[to] = dx * dy
        }
        xx = blurred(xx, across, down)
        yy = blurred(yy, across, down)
        xy = blurred(xy, across, down)
        val strength = FloatArray(xx.size) { sqrt(xx[it] + yy[it]) }
        val strong = strength.copyOf().apply { sort() }[(0.9f * (strength.size - 1)).toInt()]
        val least = max(0.010f, 0.15f * strong)

        val standing = Search(stands = true, w, h)
        val lying = Search(stands = false, w, h)
        for (y in 0 until down) for (x in 0 until across) {
            val at = y * across + x
            if (strength[at] < least) continue
            val difference = xx[at] - yy[at]
            // 1 along a clean edge, 0 where light changes to all sides, as in leaves.
            val clean = sqrt(difference * difference + 4f * xy[at] * xy[at]) / (xx[at] + yy[at])
            val straight = ((clean - 0.75f) / 0.25f).coerceIn(0f, 1f)
            val weight = min(1f, strength[at] / strong) * straight
            if (weight < 0.02f) continue
            val pull = strength[at] / strong * straight
            val turn = (0.5f * atan2(2f * xy[at], difference)) / RADIANS
            val fromX = x - (across - 1) / 2f
            val fromY = y - (down - 1) / 2f
            standing.add(fromX, fromY, turn, weight, pull)
            lying.add(fromX, fromY, if (turn > 0f) turn - 90f else turn + 90f, weight, pull)
        }
        return standing.lines() + lying.lines()
    }

    /** Finds the lines of one direction. Ways are counted along such a line, and across it. */
    private class Search(private val stands: Boolean, private val width: Int, private val height: Int) {
        private val reach = (hypot(width.toFloat(), height.toFloat()) / 2f).toInt() + 3
        private val row = 2 * reach + 1
        private val cosines = FloatArray(LEANS) { cos(leanAt(it) * RADIANS) }
        private val sines = FloatArray(LEANS) { sin(leanAt(it) * RADIANS) }

        /** What speaks for every line, by how far it leans and how far from the middle it passes. */
        private val votes = FloatArray(LEANS * row)

        // The edges, one after the other: along, across, the turn of their direction, and their pull.
        private var edges = FloatArray(4 * 4_096)
        private var count = 0

        /**
         * An edge [x], [y] beside the middle, whose direction is turned by [turn] degrees. All clear edges have the
         * same [weight] as votes; their [pull] is greatest right where light meets dark, and says where a line runs.
         */
        fun add(x: Float, y: Float, turn: Float, weight: Float, pull: Float) {
            val first = max(0, ceil((turn - NEAR + REACH) / STEP).toInt())
            val last = min(LEANS - 1, floor((turn + NEAR + REACH) / STEP).toInt())
            if (first > last) return
            val along = if (stands) y else x
            // Above a line that lies is what is right of one that stands; so both follow the same formulas.
            val across = if (stands) x else -y
            if (4 * count == edges.size) edges = edges.copyOf(2 * edges.size)
            edges[4 * count] = along
            edges[4 * count + 1] = across
            edges[4 * count + 2] = turn
            edges[4 * count + 3] = pull
            count++
            for (lean in first..last) votes[lean * row + (beside(along, across, lean) + reach).roundToInt()] += weight * (1f - abs(turn - leanAt(lean)) / NEAR)
        }

        /** How far from the middle a line passes that leans like this and goes through a place. */
        private fun beside(along: Float, across: Float, lean: Int): Float = across * cosines[lean] + along * sines[lean]

        fun lines(): List<StraightLine> {
            val side = if (stands) height else width
            val other = if (stands) width else height
            val left = widened(votes)
            val found = ArrayList<StraightLine>()
            while (found.size < MOST_LINES) {
                var best = 0
                for (at in left.indices) if (left[at] > left[best]) best = at
                if (left[best] < SHORTEST * side) break
                val lean = best / row
                val line = fitted(leanAt(lean), (best % row - reach).toFloat())
                val place = line.across / (other / 2f)
                found += StraightLine(stands, line.lean, min(1f, left[best] / side), if (stands) place else -place)
                // What crosses it there at nearly the same slant is the same line again.
                for (near in max(0, lean - 7)..min(LEANS - 1, lean + 7)) {
                    val middle = beside(line.along, line.across, near).roundToInt() + reach
                    for (at in max(0, middle - 5)..min(row - 1, middle + 5)) left[near * row + at] = 0f
                }
            }
            return found
        }

        /** Where the middle of a line lies, and how far it leans. */
        private class Fit(val along: Float, val across: Float, val lean: Float)

        /** The line that runs best through the edges close to a first guess. */
        private fun fitted(guess: Float, beside: Float): Fit {
            var fit = Fit(beside * sin(guess * RADIANS), beside * cos(guess * RADIANS), guess)
            // Every round lets in more of the line, until it does not turn any further.
            repeat(ROUNDS) {
                val c = cos(fit.lean * RADIANS)
                val s = sin(fit.lean * RADIANS)
                var pulls = 0.0
                var ways = 0.0
                var sides = 0.0
                var waysSquared = 0.0
                var both = 0.0
                for (edge in 0 until count) {
                    val along = edges[4 * edge] - fit.along
                    val across = edges[4 * edge + 1] - fit.across
                    val aside = across * c + along * s
                    if (abs(aside) > ROOM || abs(edges[4 * edge + 2] - guess) > NEAR) continue
                    val way = along * c - across * s
                    val pull = edges[4 * edge + 3].toDouble()
                    pulls += pull
                    ways += pull * way
                    sides += pull * aside
                    waysSquared += pull * way * way
                    both += pull * way * aside
                }
                if (pulls < 1.0) return fit
                val middle = ways / pulls
                val off = sides / pulls
                val spread = waysSquared / pulls - middle * middle
                val slope = if (spread > 1.0) (both / pulls - middle * off) / spread else 0.0
                fit = Fit(
                    along = (fit.along + middle * c + off * s).toFloat(),
                    across = (fit.across - middle * s + off * c).toFloat(),
                    lean = (fit.lean - atan(slope) / RADIANS).toFloat(),
                )
                if (abs(slope) < 0.0002) return fit
            }
            return fit
        }

        /** A line is two or three pixels wide. */
        private fun widened(from: FloatArray) = FloatArray(from.size) { at ->
            val place = at % row
            from[at] + (if (place > 0) from[at - 1] else 0f) + if (place < row - 1) from[at + 1] else 0f
        }
    }

    private fun leanAt(index: Int): Float = index * STEP - REACH

    /** A picture with [to] columns, each the average of those it stands for, and laid on its side. */
    private fun narrowed(from: FloatArray, width: Int, height: Int, to: Int): FloatArray {
        val step = width.toFloat() / to
        val out = FloatArray(to * height)
        for (x in 0 until to) {
            val start = x * step
            val end = start + step
            val first = start.toInt()
            val last = min(width, ceil(end).toInt()) - 1
            for (y in 0 until height) {
                var sum = 0f
                for (column in first..last) sum += from[y * width + column] * (min(end, column + 1f) - max(start, column.toFloat()))
                out[x * height + y] = sum / step
            }
        }
        return out
    }

    private fun blurred(from: FloatArray, width: Int, height: Int): FloatArray {
        val half = FloatArray(from.size) { at ->
            val y = at / width
            (from[if (y > 0) at - width else at] + 2f * from[at] + from[if (y < height - 1) at + width else at]) / 4f
        }
        return FloatArray(from.size) { at ->
            val x = at % width
            (half[if (x > 0) at - 1 else at] + 2f * half[at] + half[if (x < width - 1) at + 1 else at]) / 4f
        }
    }

    private const val RADIANS = (PI / 180.0).toFloat()

    /** The longer side of the copy that is searched. */
    private const val EDGE = 420
    private const val SMALLEST = 32

    /** Leans that are looked at, in degrees to either side. */
    private const val REACH = 20f
    private const val STEP = 0.5f
    private const val LEANS = 81

    /** An edge also votes for lines that lean a little differently. */
    private const val NEAR = 3f

    /** An edge this many pixels beside a line still belongs to it. */
    private const val ROOM = 2f
    private const val ROUNDS = 8
    private const val MOST_LINES = 24
    private const val SHORTEST = 0.13f
}
