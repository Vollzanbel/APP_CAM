package com.retrocam.app.assistant

import kotlin.math.roundToInt
import kotlin.math.sqrt

/** One lesson of the user: what a picture shows, and what the app had said instead. */
class OwnThing(
    val id: String,
    val word: String,
    /** Words that were wrong for this picture. */
    val instead: List<String>,
    val direction: FloatArray,
)

/** A lesson that fits the picture. */
class OwnMatch(val thing: FoundThing, val instead: List<String>)

/**
 * What the user has taught the recognition. The model stays as it is; a new picture is compared with the
 * examples, and one that points almost the same way gets the name of the example.
 */
class OwnThings(val lessons: List<OwnThing> = emptyList()) {

    /** The clearest first, each name once. */
    fun find(readings: List<RawReading>, scale: OwnScale): List<OwnMatch> = find(scale) { lesson -> readings.maxOf { it.likeness(lesson) } }

    /** The same for a picture of which is only known how much it is like a direction, with all that are at least as sure as [least]. */
    fun find(scale: OwnScale, least: Float = PictureReading.CLEAR, likeness: (FloatArray) -> Float): List<OwnMatch> = lessons
        .map { lesson -> lesson to likeness(lesson.direction) }
        .groupBy { (lesson, _) -> lesson.word }
        .map { (word, same) ->
            val chance = chanceOf(scale.slope * same.maxOf { it.second } + scale.start)
            OwnMatch(FoundThing(word, chance, own = true), same.filter { chanceOf(scale.slope * it.second + scale.start) >= PictureReading.CLEAR }.flatMap { it.first.instead }.distinct())
        }
        .filter { it.thing.confidence >= least }
        .sortedByDescending { it.thing.confidence }

    companion object {
        /** Whole numbers from -127 to 127 are exact enough for a direction and take a quarter of the room. */
        fun pack(direction: FloatArray): ByteArray {
            val largest = direction.maxOf { kotlin.math.abs(it) }.coerceAtLeast(1e-6f)
            return ByteArray(direction.size) { (direction[it] / largest * 127).roundToInt().toByte() }
        }

        fun unpack(packed: ByteArray): FloatArray {
            val length = sqrt(packed.sumOf { (it * it).toDouble() }).toFloat().coerceAtLeast(1e-6f)
            return FloatArray(packed.size) { packed[it] / length }
        }

        /** How much a [packed] direction points the way of another one of length 1. */
        fun likeness(packed: ByteArray, direction: FloatArray): Float {
            var sum = 0f
            var length = 0
            for (i in packed.indices) {
                sum += packed[i] * direction[i]
                length += packed[i] * packed[i]
            }
            return if (length == 0) 0f else sum / sqrt(length.toFloat())
        }
    }
}
