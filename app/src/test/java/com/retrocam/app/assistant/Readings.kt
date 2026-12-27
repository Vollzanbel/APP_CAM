package com.retrocam.app.assistant

import java.io.File

/** Answers as the model gives them, made from words, for the tests of everything that comes after it. */
object Readings {

    val vocabulary: Vocabulary by lazy { Vocabulary.parse(raw) }

    val raw: String by lazy {
        listOf(File("src/main/assets"), File("app/src/main/assets")).first { it.isDirectory }.resolve(Vocabulary.PATH).readText()
    }

    /**
     * [areas] names what lies in each square, from its column and its row; [sure] is how sure the model is of that.
     * A kind of subject is as sure as the surest of its [things], unless [groups] says something else.
     */
    fun of(
        vararg things: Pair<String, Float>,
        groups: Map<String, Float> = emptyMap(),
        sure: Float = 0.9f,
        direction: FloatArray = pointing(0),
        areas: (Int, Int) -> String = { _, _ -> "Tembok" },
    ): RawReading {
        val grid = vocabulary.model.grid
        val kinds = vocabulary.areas.size
        val chances = FloatArray(grid * grid * kinds) { (1f - sure) / (kinds - 1) }
        for (y in 0 until grid) for (x in 0 until grid) {
            val area = areas(x, y)
            chances[(y * grid + x) * kinds + vocabulary.areas.indexOfFirst { it.word == area }.also { require(it >= 0) { area } }] = sure
        }
        return RawReading(
            things = FloatArray(vocabulary.things.size).also { for ((word, chance) in things) it[placeOf(word)] = chance },
            groups = FloatArray(vocabulary.groups.size).also {
                for ((word, chance) in things) vocabulary.things[placeOf(word)].group.let { at -> it[at] = maxOf(it[at], chance) }
                for ((id, chance) in groups) it[vocabulary.groupOf(id).also { at -> require(at >= 0) { id } }] = chance
            },
            areas = chances,
            direction = direction,
        )
    }

    fun placeOf(word: String): Int = vocabulary.things.indexOfFirst { it.word == word }.also { require(it >= 0) { word } }

    /** A direction of its own for every number. [like] turns it towards the direction 0. */
    fun pointing(number: Int, like: Float = 0f): FloatArray = FloatArray(vocabulary.model.embedding).also {
        it[0] = if (number == 0) 1f else like
        if (number > 0) it[number] = kotlin.math.sqrt(1f - like * like)
    }

    /** What the assistant knows about a picture in which only these kinds of subject are clear. [covers] tells how much of it they take. */
    fun kinds(vararg groups: Pair<String, Float>, covers: Map<String, Float>, signs: Map<String, Float> = emptyMap()) = PictureReading(
        things = emptyList(),
        groups = groups.map { (id, chance) -> FoundGroup(vocabulary.groups.first { it.id == id }, chance) }.sortedByDescending { it.confidence },
        kinds = vocabulary.groups.map { group -> SeenKind(group, groups.toMap()[group.id] ?: 0.02f, covers[group.id] ?: 0.01f) },
        signs = signs,
    )
}
