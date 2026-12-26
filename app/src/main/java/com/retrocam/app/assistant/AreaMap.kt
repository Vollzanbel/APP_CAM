package com.retrocam.app.assistant

import kotlin.math.max
import kotlin.math.min

/** A part of a picture. Its edges run from 0 to 1. */
data class PicturePart(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top

    fun contains(u: Float, v: Float): Boolean = u in left..right && v in top..bottom

    /** A part that fills the picture would only be looked at twice. */
    val isWorthACloserLook: Boolean get() = width * height < 0.7f

    companion object {
        val WHOLE = PicturePart(0f, 0f, 1f, 1f)
    }
}

/** How much of the picture one kind of area takes, from 0 to 1. */
data class AreaShare(val word: String, val share: Float) {
    val percent: Int get() = (share * 100 + 0.5f).toInt()
}

/** What a picture is mostly about: the kind of area it consists of, how sure that is, how much it covers, and where it lies. */
data class MainPart(
    val area: Int,
    val confidence: Float,
    val share: Float,
    val part: PicturePart,
    /** How likely this kind of area is the subject and not only the background, from 0 to 1. */
    val weight: Float,
)

/**
 * What lies where in a picture. The model divides it into [grid] x [grid] squares; [chances] holds for each of
 * them, row by row, how sure every kind of area is.
 */
class AreaMap(private val vocabulary: Vocabulary, private val chances: FloatArray) {

    private val grid = vocabulary.model.grid
    private val kinds = vocabulary.areas.size

    init {
        require(chances.size == grid * grid * kinds)
    }

    private fun chance(square: Int, area: Int): Float = chances[square * kinds + area]

    private val clearest = IntArray(grid * grid) { square -> (0 until kinds).maxBy { chance(square, it) } }

    /** The largest areas first; what covers hardly anything is left out. */
    val shares: List<AreaShare> = vocabulary.areas
        .mapIndexed { area, word -> AreaShare(word.word, (0 until grid * grid).sumOf { chance(it, area).toDouble() }.toFloat() / (grid * grid)) }
        .filter { it.share >= SMALLEST_SHARE }
        .sortedByDescending { it.share }


    /** How much of the picture everything covers that belongs to one group of the vocabulary. */
    fun cover(group: Int): Float {
        val own = vocabulary.areas.indices.filter { vocabulary.areas[it].group == group }
        return (0 until grid * grid).sumOf { square -> own.sumOf { chance(square, it).toDouble() } }.toFloat() / (grid * grid)
    }

    /** The kind of area at a spot, and how sure it is there. */
    fun at(u: Float, v: Float): Pair<Int, Float> {
        val square = squareAt(u, v)
        return clearest[square] to chance(square, clearest[square])
    }

    /**
     * The thing the picture is about: the largest connected patch of something that people take pictures of, where
     * the middle counts more than the edge. Null when the picture shows only sky, walls, and the like.
     */
    val main: MainPart? = patches()
        .filter { it.size >= SMALLEST_PATCH }
        .map { patch -> patch to patch.sumOf { (chance(it, clearest[it]) * middle(it)).toDouble() }.toFloat() * weightOf(clearest[patch.first()]) }
        .filter { it.second > 0f }
        .maxByOrNull { it.second }
        ?.let { (patch, _) ->
            val area = clearest[patch.first()]
            MainPart(area, patch.map { chance(it, area) }.average().toFloat(), patch.size.toFloat() / (grid * grid), around(patch), min(1f, weightOf(area)))
        }

    /** What to look at more closely when the user points at a spot: the patch that lies there, or its surroundings. */
    fun partAt(u: Float, v: Float): PicturePart {
        val patch = patches().first { squareAt(u, v) in it }
        val part = around(patch)
        if (weightOf(clearest[patch.first()]) > 0f && max(part.width, part.height) <= LARGEST_PART) return part
        return square(u, v, SPOT)
    }

    private fun weightOf(area: Int): Float = WEIGHTS[vocabulary.groups[vocabulary.areas[area].group].id] ?: 0f

    private fun squareAt(u: Float, v: Float): Int = (v * grid).toInt().coerceIn(0, grid - 1) * grid + (u * grid).toInt().coerceIn(0, grid - 1)

    /** 1 in the middle of the picture and less towards its corners. */
    private fun middle(square: Int): Float {
        val x = (square % grid + 0.5f) / grid - 0.5f
        val y = (square / grid + 0.5f) / grid - 0.5f
        return 1f - 1.2f * (x * x + y * y)
    }

    /** Squares of the same kind that touch each other. */
    private fun patches(): List<List<Int>> {
        val seen = BooleanArray(grid * grid)
        return buildList {
            for (start in seen.indices) {
                if (seen[start]) continue
                val patch = arrayListOf(start)
                seen[start] = true
                var next = 0
                while (next < patch.size) {
                    val square = patch[next++]
                    val x = square % grid
                    val beside = listOfNotNull(
                        (square - 1).takeIf { x > 0 }, (square + 1).takeIf { x < grid - 1 },
                        (square - grid).takeIf { it >= 0 }, (square + grid).takeIf { it < grid * grid },
                    )
                    for (other in beside) if (!seen[other] && clearest[other] == clearest[start]) {
                        seen[other] = true
                        patch += other
                    }
                }
                add(patch)
            }
        }
    }

    /** The patch with a little of what is next to it, and never less than the recognition can work with. */
    private fun around(patch: List<Int>): PicturePart {
        val room = 0.6f / grid
        val left = patch.minOf { it % grid } / grid.toFloat() - room
        val right = (patch.maxOf { it % grid } + 1) / grid.toFloat() + room
        val top = patch.minOf { it / grid } / grid.toFloat() - room
        val bottom = (patch.maxOf { it / grid } + 1) / grid.toFloat() + room
        val (from, to) = span(left, right)
        val (upper, lower) = span(top, bottom)
        return PicturePart(from, upper, to, lower)
    }

    /** Moves away from the edge of the picture instead of getting smaller there. */
    private fun square(u: Float, v: Float, size: Float): PicturePart {
        val left = (u - size / 2).coerceIn(0f, 1f - size)
        val top = (v - size / 2).coerceIn(0f, 1f - size)
        return PicturePart(left, top, left + size, top + size)
    }

    /** From [from] to [to], at least [SMALLEST_PART] long and inside the picture. */
    private fun span(from: Float, to: Float): Pair<Float, Float> {
        val length = max(min(1f, to) - max(0f, from), SMALLEST_PART)
        val start = ((max(0f, from) + min(1f, to)) / 2 - length / 2).coerceIn(0f, 1f - length)
        return start to start + length
    }

    companion object {
        private const val SMALLEST_SHARE = 0.04f
        private const val SMALLEST_PATCH = 4
        private const val SMALLEST_PART = 0.28f
        private const val LARGEST_PART = 0.8f
        private const val SPOT = 0.4f

        /**
         * How much each kind of area is what a photo is about. A cat stays the main thing on a sofa that is far
         * larger. Everything that is missing is only background.
         */
        internal val WEIGHTS = mapOf(
            "person" to 1f, "animal" to 1.3f, "food" to 1.2f, "vehicle" to 1.1f, "electronic" to 1.1f, "tool" to 1.2f,
            "furniture" to 0.2f, "clothing" to 0.15f, "plant" to 0.1f,
        )
    }
}
