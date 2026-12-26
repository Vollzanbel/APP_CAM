package com.retrocam.app.edit

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * Finds out how far a photo leans, from the walls, the door frames, and the horizon in it. Many photos have nothing
 * of the kind, and then there is no answer: a wrong one would be worse.
 */
object PhotoLean {

    /** Degrees the photo lies turned clockwise, up to [MOST] to either side; null when nothing in it tells. [pixels] are ARGB, row by row. */
    fun of(pixels: IntArray, width: Int, height: Int): Float? = guess(pixels, width, height).takeIf { it.strength >= ENOUGH && it.sure >= SURE }?.lean

    /** The best answer there is, however little speaks for it. */
    internal fun guess(pixels: IntArray, width: Int, height: Int): Guess {
        val (standing, lying) = StraightLines.of(pixels, width, height).partition { it.stands }
        val upright = support(standing, FAN_STANDING)
        val level = support(lying, FAN_LYING)
        val seen = FloatArray(LEANS) { UPRIGHT * upright[it] + level[it] }
        val total = FloatArray(LEANS) { seen[it] * bell(leanAt(it), USUAL) }
        val best = total.indices.maxBy { total[it] }
        val lean = leanAt(best)
        val rival = total.indices.maxOf { if (abs(leanAt(it) - lean) > APART) total[it] else 0f }
        val near = total.indices.filter { abs(leanAt(it) - lean) <= SOFT }
        // What is usual only helps to choose; how far the photo leans, the lines alone tell.
        val middle = near.sumOf { leanAt(it) * seen[it].toDouble() } / near.sumOf { seen[it].toDouble() }.coerceAtLeast(1e-9)
        return Guess(middle.toFloat(), total[best], 1f - rival / total[best].coerceAtLeast(1e-9f))
    }

    internal class Guess(
        val lean: Float,
        /** What the lines that fit it add up to; about 1 for one long line through the middle of the photo. */
        val strength: Float,
        /** 1 when no other answer comes near, 0 when another one is as good. */
        val sure: Float,
    )

    /**
     * How well every lean explains [lines]. When the camera looks up at a building, its walls lean toward each other:
     * the more, the farther they are from the middle. [usual] says how many degrees of that at the edge of a photo are
     * nothing special. Lines that lie are allowed almost none, because the edge of a wall that runs away from the
     * camera says nothing about the horizon.
     */
    private fun support(lines: List<StraightLine>, usual: Float): FloatArray {
        val best = FloatArray(LEANS)
        val weights = lines.map { it.length.pow(2.5f) * bell(it.place, 0.8f) }
        val most = (max(1f, 2.6f * usual / FAN_STEP)).toInt()
        for (step in -most..most) {
            val fan = step * FAN_STEP
            // Any two lines fit some fan. Only what a third one confirms counts for it.
            val doubt = min(1f, abs(fan) / 3f)
            val rarity = bell(fan, usual)
            for (at in best.indices) {
                var sum = 0f
                var largest = 0f
                for (index in lines.indices) {
                    val part = weights[index] * bell(leanAt(at) - lines[index].lean + fan * lines[index].place, SOFT)
                    sum += part
                    largest = max(largest, part)
                }
                best[at] = max(best[at], (sum - doubt * largest) * rarity)
            }
        }
        return best
    }

    private fun leanAt(index: Int): Float = index * STEP - MOST

    private fun bell(value: Float, width: Float): Float = exp(-0.5f * (value / width) * (value / width))

    private const val MOST = 12f
    private const val STEP = 0.1f
    private const val LEANS = 241

    /** Photos usually lean by less than this. */
    private const val USUAL = 7f

    /** Lines that differ by less support the same answer. */
    private const val SOFT = 0.8f
    private const val FAN_STEP = 1.5f
    private const val FAN_STANDING = 8f
    private const val FAN_LYING = 1f

    /** Something that stands is trusted a little more than something that lies. */
    private const val UPRIGHT = 1.25f

    // Measured on 436 photos of all kinds, each turned to six positions: with these values a third of the photos get an
    // answer, 97 of 100 answers are within half a degree, and 2 of 100 are wrong.
    private const val ENOUGH = 0.3f
    private const val SURE = 0.5f
    private const val APART = 1.8f
}
