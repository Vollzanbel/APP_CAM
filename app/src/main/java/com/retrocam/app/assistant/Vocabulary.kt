package com.retrocam.app.assistant

import com.retrocam.app.recipe.StyleGoal
import kotlin.math.log10
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** A kind of subject, such as "Hewan", and how strongly it speaks for each purpose, from 0 to 1. */
@Serializable
data class ThingGroup(val id: String, val name: String, val goals: Map<StyleGoal, Float>)

/** One thing the recognition knows. The numbers are places in the lists of the [Vocabulary]. */
@Serializable
data class ThingWord(
    val word: String,
    val group: Int,
    /** The broader word, such as "Kucing" for "Kucing persia"; -1 when there is none. */
    val broader: Int,
    /** Confirmed photos it was learned from; 0 when there was only a description. */
    val pictures: Int,
    /** How common it is in photos in general, from 0 to 1. */
    val usual: Float,
)

/** Something a part of a picture can consist of, such as "Langit". */
@Serializable
data class AreaWord(val word: String, val group: Int)

/** How well the recognition did with photos it had never seen. Everything but the number of photos runs from 0 to 1. */
@Serializable
data class Measured(
    val pictures: Int,
    /** How often the first word was right, and how often the first three were. */
    val first: Float,
    val three: Float,
    /** Photos that got a word of their own, and photos for which at least the kind was clear. */
    val named: Float,
    val grouped: Float,
    val precision: Float,
    /** Squares of a picture whose area was right, and by how much the share of an area is off. */
    val areas: Float,
    val shares: Float,
)

/** Turns how much a picture resembles an example of the user into how sure it shows the same. */
@Serializable
data class OwnScale(val slope: Float, val start: Float)

/** The model file that belongs to the words. The build fetches it and compares it with [sha256]. */
@Serializable
data class ModelFile(val file: String, val sha256: String, val bytes: Long, val size: Int, val grid: Int, val embedding: Int)

/** Everything the recognition knows, in the order in which the model answers. Made by tools/ai. */
@Serializable
data class Vocabulary(
    val schemaVersion: Int,
    /** Fingerprint of the lists in tools/ai this was made from. */
    val words: String,
    val measured: Measured,
    val own: OwnScale,
    val groups: List<ThingGroup>,
    val areas: List<AreaWord>,
    val things: List<ThingWord>,
    val model: ModelFile,
) {
    /** For each thing the places of all its broader words. */
    val above: List<IntArray> by lazy {
        things.map { thing -> generateSequence(thing.broader.takeIf { it >= 0 }) { at -> things[at].broader.takeIf { it >= 0 } }.toList().toIntArray() }
    }

    /**
     * What each word gains when the words of a picture are put in order. Trees and the sky are in very many photos,
     * so "Kastel" says more about one than "Pohon"; train.py measures with the same rule.
     */
    val telling: FloatArray by lazy { FloatArray(things.size) { TELLING * (-log10(things[it].usual.coerceAtLeast(1e-9f)) / 3f).coerceIn(0f, 1f) } }

    fun groupOf(id: String): Int = groups.indexOfFirst { it.id == id }

    companion object {
        const val PATH = "recognition.json"
        const val CURRENT_SCHEMA_VERSION = 1
        private const val TELLING = 0.25f

        private val json = Json { ignoreUnknownKeys = false }

        /** Fails on a broken file; the assistant then works without words. */
        fun parse(raw: String): Vocabulary {
            val read = json.decodeFromString(serializer(), raw)
            require(read.schemaVersion == CURRENT_SCHEMA_VERSION) { "recognition.schemaVersion must be $CURRENT_SCHEMA_VERSION" }
            require(read.groups.map { it.id }.toSet().size == read.groups.size) { "group ids must differ" }
            require(read.things.map { it.word }.toSet().size == read.things.size) { "words must differ" }
            require((read.things.map { it.group } + read.areas.map { it.group }).all { it in read.groups.indices }) { "a group is missing" }
            require(read.things.all { it.usual in 0f..1f }) { "how common a thing is runs from 0 to 1" }
            for ((place, thing) in read.things.withIndex()) {
                require(thing.broader == -1 || thing.broader in read.things.indices && read.things[thing.broader].group == thing.group) { "bad broader word of ${thing.word}" }
                var steps = 0
                var at = place
                while (read.things[at].broader >= 0) {
                    at = read.things[at].broader
                    require(++steps < DEEPEST) { "the broader words of ${thing.word} go round in circles" }
                }
            }
            // The answers of the model are told apart by their size.
            val sizes = listOf(read.things.size, read.groups.size, read.model.embedding)
            require(sizes.toSet().size == sizes.size) { "two answers of the model have the same size" }
            return read
        }

        private const val DEEPEST = 8
    }
}
