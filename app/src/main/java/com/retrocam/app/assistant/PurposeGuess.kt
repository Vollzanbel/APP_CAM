package com.retrocam.app.assistant

import com.retrocam.app.recipe.StyleGoal

/** The kinds of subject the recognition knows, by their id in the [Vocabulary]. */
enum class SubjectKind(val id: String) {
    PERSON("person"), ANIMAL("animal"), FOOD("food"), PLANT("plant"), NATURE("nature"), WATER("water"), SKY("sky"),
    BUILDING("building"), ROAD("road"), VEHICLE("vehicle"), ROOM("room"), FURNITURE("furniture"), ELECTRONIC("electronic"),
    TOY("toy"), CLOTHING("clothing"), TEXT("text"), ART("art"), TOOL("tool"), SPORT("sport"), EVENT("event"),
    SURFACE("surface"), LIGHT("light"), SHOT("shot"),
}

/** How sure a kind of subject is, and how much of the picture it covers, both from 0 to 1. */
data class SeenKind(val group: ThingGroup, val sure: Float, val cover: Float)

/**
 * What a photo is taken for, judged by its content. Words alone cannot tell: a road, a motorcycle, and its rider are
 * all certain in the same photo, and the figure on a shelf has a face and clothes as well. So a subject counts as
 * much as the part of the picture it covers, and what only surrounds it steps back. The numbers were set with
 * photos of Open Images that had been sorted by hand; docs/AI.md says how often they are right.
 */
internal object PurposeGuess {

    /** Things that look like people. */
    private val FIGURES = setOf(
        "Figur", "Figur anime", "Robot mainan", "Lego", "Boneka", "Boneka orang", "Tokoh kartun", "Pahlawan super", "Miniatur", "Patung", "Wayang", "Robot",
    )

    /** Plants people look at from close by; trees and bushes belong to the landscape. */
    private val SMALL_PLANTS = setOf("Bunga", "Tanaman hias", "Kaktus", "Bonsai", "Bibit", "Jarak dekat")

    /** Things that look like vehicles. */
    private val MODELS = setOf("Mobil mainan", "Miniatur", "Lego")
    private val FACE = setOf("Wajah")
    private val HANDS = setOf("Tangan", "Jari")

    /** Every word whose chance has to be known, clear or not. */
    val SIGNS = FIGURES + SMALL_PLANTS + MODELS + FACE + HANDS

    /** How much each purpose fits, from 0 to 1. A purpose that is missing only shows in light and colours. */
    fun of(reading: PictureReading, brightness: Float): Map<StyleGoal, Float> {
        val weights = weigh(reading, brightness)
        val goals = HashMap<StyleGoal, Float>()
        for (seen in reading.kinds) {
            val weight = weights[seen.group.id] ?: continue
            for ((goal, share) in seen.group.goals) goals[goal] = maxOf(goals[goal] ?: 0f, weight * share)
        }
        return goals
    }

    /** How much every kind of subject counts in the picture, by its id. */
    private fun weigh(reading: PictureReading, brightness: Float): Map<String, Float> {
        val kinds = reading.kinds.associateBy { it.group.id }
        fun sure(kind: SubjectKind) = ramp(kinds[kind.id]?.sure ?: 0f, 0.2f, 0.9f)
        fun cover(vararg some: SubjectKind) = some.sumOf { (kinds[it.id]?.cover ?: 0f).toDouble() }.toFloat()
        fun sign(words: Set<String>) = words.maxOf { reading.signs[it] ?: 0f }

        // A hand that holds something up, or a shoe, is no portrait, though the map of areas calls it a person.
        val handOnly = ramp(sign(HANDS), 0.4f, 0.8f) * (1f - ramp(sign(FACE), 0.2f, 0.6f))
        val somebody = ramp(kinds[SubjectKind.PERSON.id]?.sure ?: 0f, 0.3f, 0.7f) * (1f - 0.8f * handOnly)
        val people = cover(SubjectKind.PERSON) * somebody
        // The same map takes a guitar for furniture, and the clothes somebody wears for cloth.
        val things = cover(SubjectKind.TOOL, SubjectKind.ELECTRONIC) + cover(SubjectKind.CLOTHING) * (1f - ramp(people, 0.05f, 0.15f)) +
            cover(SubjectKind.PERSON) - people + cover(SubjectKind.FURNITURE) * (1f - sure(SubjectKind.FURNITURE))
        val inside = cover(SubjectKind.ROOM, SubjectKind.FURNITURE, SubjectKind.SURFACE)
        val town = cover(SubjectKind.BUILDING, SubjectKind.ROAD, SubjectKind.VEHICLE)
        val open = cover(SubjectKind.NATURE, SubjectKind.WATER, SubjectKind.SKY)
        val besidePeople = 1f - 0.5f * ramp(people, 0.2f, 0.4f)

        // A map of areas takes a real person for a person; a figure is mostly a thing to it.
        val figure = ramp(sign(FIGURES), 0.5f, 0.85f) * (1f - ramp(people, 0.25f, 0.4f))
        val model = ramp(sign(MODELS), 0.5f, 0.85f)
        val toy = sure(SubjectKind.TOY) * grown(things + people * figure + cover(SubjectKind.VEHICLE) * model, 0.04f, 0.16f, 0.4f) * besidePeople
        val vehicle = sure(SubjectKind.VEHICLE) * grown(cover(SubjectKind.VEHICLE), 0.03f, 0.12f, 0.25f) * (1f - 0.7f * model)
        val event = sure(SubjectKind.EVENT) * grown(people, 0.05f, 0.3f, 0.75f) * (1f - 0.5f * figure)

        // Behind somebody, an animal, or a thing the landscape is only the background, and a plant in a room is none.
        val scenery = (1f - 0.6f * ramp(people, 0.08f, 0.25f)) * (1f - 0.5f * ramp(town, 0.15f, 0.35f)) *
            (1f - 0.5f * ramp(cover(SubjectKind.ANIMAL) + things, 0.05f, 0.18f)) * (1f - 0.6f * ramp(inside - open - town, 0.2f, 0.5f))
        val close = ramp(sign(SMALL_PLANTS), 0.4f, 0.8f)
        val green = grown(cover(SubjectKind.NATURE, SubjectKind.WATER, SubjectKind.PLANT), 0.08f, 0.35f, 0.2f)

        // Rooms are full of things, and that does not make one of them the subject.
        val room = grown(inside + 0.7f * things * sure(SubjectKind.ROOM), 0.15f, 0.5f, 0.2f) * (1f - 0.6f * ramp(people, 0.1f, 0.3f)) * (1f - 0.5f * toy) *
            (1f - 0.5f * ramp(cover(SubjectKind.ANIMAL, SubjectKind.FOOD), 0.12f, 0.35f)) * (1f - 0.6f * ramp(town + open, 0.2f, 0.45f))
        val thing = grown(things, 0.05f, 0.25f, 0.2f) * besidePeople * (1f - 0.45f * sure(SubjectKind.ROOM))
        // Food lies on a table; mushrooms in the woods are part of the woods, and a market is a place.
        val served = (1f - 0.4f * ramp(open + cover(SubjectKind.PLANT), 0.35f, 0.65f)) * (1f - 0.3f * ramp(town, 0.1f, 0.3f))
        // Seen from inside a building is a room.
        val outdoors = 1f - 0.5f * sure(SubjectKind.ROOM) * (1f - ramp(open, 0.05f, 0.2f))

        return SubjectKind.entries.associate { kind ->
            kind.id to when (kind) {
                SubjectKind.PERSON -> sure(kind) * grown(people, 0.03f, 0.2f, 0.2f) * (1f - 0.75f * figure) * (1f - 0.05f * event) * (1f - 0.6f * handOnly)
                SubjectKind.ANIMAL -> sure(kind) * grown(cover(kind), 0.03f, 0.15f, 0.25f)
                SubjectKind.TOY -> toy
                SubjectKind.FOOD -> sure(kind) * grown(cover(kind, SubjectKind.FURNITURE) + things, 0.05f, 0.3f, 0.5f) * besidePeople * served
                SubjectKind.VEHICLE -> vehicle * besidePeople
                // A vehicle that fills the picture is looked at like any other thing.
                SubjectKind.TOOL -> maxOf(sure(kind) * thing, vehicle * ramp(cover(SubjectKind.VEHICLE), 0.15f, 0.35f))
                SubjectKind.ELECTRONIC, SubjectKind.TEXT, SubjectKind.ART -> sure(kind) * thing
                SubjectKind.CLOTHING -> sure(kind) * thing * (1f - ramp(people, 0.05f, 0.2f))
                SubjectKind.PLANT -> sure(kind) * grown(cover(kind), 0.05f, 0.3f, 0.25f) * (0.3f + 0.7f * close)
                SubjectKind.NATURE -> maxOf(sure(kind), sure(SubjectKind.PLANT) * (1f - 0.6f * close)) * green * scenery
                SubjectKind.WATER -> sure(kind) * green * scenery
                // There is a sky above almost everything, so it only counts when little lies below it.
                SubjectKind.SKY -> 0.95f * sure(kind) * ramp(cover(kind), 0.1f, 0.4f) * (1f - 0.75f * ramp(town, 0.06f, 0.18f)) * scenery
                SubjectKind.BUILDING -> sure(kind) * grown(cover(kind), 0.04f, 0.2f, 0.15f) * besidePeople * outdoors
                SubjectKind.ROAD -> sure(kind) * grown(cover(kind), 0.05f, 0.25f, 0.2f) * besidePeople
                SubjectKind.ROOM, SubjectKind.FURNITURE -> sure(kind) * room
                SubjectKind.SURFACE -> 0.6f * sure(kind)
                SubjectKind.EVENT -> event
                SubjectKind.SPORT -> 0.6f * sure(kind)
                // Lamps are on in many rooms by day.
                SubjectKind.LIGHT -> 1.05f * sure(kind) * grown(-brightness, -0.5f, -0.3f, 0.35f) * besidePeople * (1f - 0.4f * sure(SubjectKind.ROOM) * ramp(inside, 0.3f, 0.6f))
                SubjectKind.SHOT -> 0.5f * sure(kind)
            }
        }
    }

    /** 1 for a subject that covers [enough], and still [least] for one that hardly covers anything. */
    private fun grown(cover: Float, little: Float, enough: Float, least: Float): Float = least + (1f - least) * ramp(cover, little, enough)
}

/** 0 at [from], 1 at [to], straight in between; works in both directions. */
internal fun ramp(value: Float, from: Float, to: Float): Float = ((value - from) / (to - from)).coerceIn(0f, 1f)
