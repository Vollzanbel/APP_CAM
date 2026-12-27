package com.retrocam.app.assistant

import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min

/** The answers of the model for one picture or a part of it, in the order of the [Vocabulary]; most run from 0 to 1. */
class RawReading(
    val things: FloatArray,
    val groups: FloatArray,
    /** For each square of the grid how sure every kind of area is. */
    val areas: FloatArray,
    /** What the picture shows as a direction of length 1; similar pictures point the same way. */
    val direction: FloatArray,
) {
    /** 1 for the same picture, about 0 for two that have nothing in common. */
    fun likeness(other: FloatArray): Float {
        var sum = 0f
        for (i in direction.indices) sum += direction[i] * other[i]
        return sum
    }
}

/** One thing in the picture by its own word, such as "Kucing", and how sure that is from 0 to 1. */
data class FoundThing(val word: String, val confidence: Float, /** Named by the user. */ val own: Boolean = false) {
    val percent: Int get() = (confidence * 100).toInt()
}

/** The kind a picture belongs to, such as "Hewan". */
data class FoundGroup(val group: ThingGroup, val confidence: Float) {
    val percent: Int get() = (confidence * 100).toInt()
}

/** Where the main thing lies and what it is; a thing without a name is at least a "Benda". */
data class MarkedThing(
    val part: PicturePart,
    val thing: FoundThing,
    /** How much of the picture it covers, from 0 to 1. */
    val share: Float = part.width * part.height,
)

/** Everything a picture tells, in words the user knows. */
data class PictureReading(
    /** What is clearly there, the most telling first. A narrow word replaces the broad one when it is about as sure. */
    val things: List<FoundThing>,
    /** What it could be as well, but is not sure enough to say so. */
    val maybe: List<FoundThing> = emptyList(),
    /** The kinds of subject, the clearest first. */
    val groups: List<FoundGroup> = emptyList(),
    /** How the photo is taken, such as "Jarak dekat" or "Siluet". */
    val manner: List<FoundThing> = emptyList(),
    /** What the picture consists of, the largest part first. */
    val areas: List<AreaShare> = emptyList(),
    val main: MarkedThing? = null,
    /** Every kind of subject, also those nobody needs to hear of. */
    val kinds: List<SeenKind> = emptyList(),
    /** How sure the words are that tell what a photo is taken for, see [PurposeGuess]. */
    val signs: Map<String, Float> = emptyMap(),
    /** Everything the picture can be called, also by broader words, and how much each word counts from 0 to 1. */
    val words: Map<String, Float> = emptyMap(),
) {
    /**
     * What to say first. When no word is sure, the kind of subject is, or what most of the picture consists of,
     * and at last that it is unknown.
     */
    val headline: FoundThing = things.firstOrNull()
        ?: groups.firstOrNull { it.confidence >= CLEAR }?.let { FoundThing(it.group.name, it.confidence) }
        ?: main?.thing?.takeIf { it.confidence >= CLEAR }
        ?: areas.firstOrNull { it.share >= CLEAR }?.let { FoundThing(it.word, it.share) }
        ?: FoundThing(UNKNOWN, 1f - (maybe.maxOfOrNull { it.confidence } ?: 0f))

    /** False when not even the kind of subject is clear. */
    val isKnown: Boolean get() = headline.word != UNKNOWN

    companion object {
        const val CLEAR = 0.5f
        const val UNKNOWN = "Tidak dikenal"
    }
}

/** Turns the numbers of the model into words. */
class PictureReader(val vocabulary: Vocabulary) {

    private val manner = vocabulary.groupOf(SubjectKind.SHOT.id)
    private val signs = vocabulary.things.indices.filter { vocabulary.things[it].word in PurposeGuess.SIGNS }
    private val closeUp = BooleanArray(vocabulary.groups.size) { vocabulary.groups[it].id in SEEN_CLOSER }

    fun map(raw: RawReading): AreaMap = AreaMap(vocabulary, raw.areas)

    /**
     * [near] is a second look at the main thing alone, which knows small things better; what the surroundings are
     * only the [whole] picture tells. Words in [shown] stay a little longer, so they do not come and go.
     */
    fun read(whole: RawReading, map: AreaMap = map(whole), near: RawReading? = null, own: OwnThings = OwnThings(), shown: Set<String> = emptySet()): PictureReading {
        val (chance, kinds) = together(whole, near)
        val taught = own.find(listOfNotNull(whole, near), vocabulary.own)
        val words = Words(chance, shown, taught)
        for ((k, thing) in vocabulary.things.withIndex()) kinds[thing.group] = max(kinds[thing.group], words.chance[k])

        val main = map.main
        val preferred = main?.let { groupsOf(it) }.orEmpty()
        val bonus = MAIN_BONUS * (main?.weight ?: 0f)
        val things = taught.map { it.thing } + words.clear.filter { vocabulary.things[it].group != manner && !words.isTaught(it) }
            .sortedByDescending { words.rank(it) + if (vocabulary.things[it].group in preferred) bonus else 0f }
            .map { words.found(it) }
            .take(MOST_THINGS)
        val ways = words.clear.filter { vocabulary.things[it].group == manner }.sortedByDescending { words.chance[it] }.take(MOST_GUESSES).map { words.found(it) }
        val firstKind = things.firstOrNull()?.let { first -> vocabulary.things.firstOrNull { it.word == first.word }?.group }
        return PictureReading(
            things = things,
            maybe = words.maybe.filter { vocabulary.things[it].group != manner }.take(MOST_GUESSES).map { words.found(it) },
            groups = kinds.indices.filter { it != manner && kinds[it] >= CLEAR_GROUP }
                .sortedByDescending { kinds[it] + if (it == firstKind) MAIN_BONUS else 0f }
                .take(MOST_GROUPS)
                .map { FoundGroup(vocabulary.groups[it], kinds[it]) },
            manner = ways,
            areas = map.shares,
            main = main?.let { part -> MarkedThing(part.part, nameOf(part, words, preferred, taught), part.share) },
            kinds = vocabulary.groups.mapIndexed { place, group -> SeenKind(group, kinds[place], map.cover(place)) },
            signs = signs.associate { vocabulary.things[it].word to words.chance[it] },
            words = callings(things, ways),
        )
    }

    /** How sure all words and all kinds of subject are after both looks. */
    private fun together(whole: RawReading, near: RawReading?): Pair<FloatArray, FloatArray> {
        val chance = whole.things.copyOf()
        val kinds = whole.groups.copyOf()
        if (near != null) {
            for (k in chance.indices) if (closeUp[vocabulary.things[k].group]) chance[k] = max(chance[k], near.things[k] * NEAR_TRUST)
            for (g in kinds.indices) if (closeUp[g]) kinds[g] = max(kinds[g], near.groups[g] * NEAR_TRUST)
        }
        return kept(chance, kinds) to kinds
    }

    /**
     * A word whose whole kind of subject is hardly in the picture is mostly a mistake: a "Bangau" where no animal is
     * seen is the crane of a harbour. So no word is much surer than its kind; train.py measures with the same rule.
     */
    private fun kept(chance: FloatArray, kinds: FloatArray) =
        FloatArray(chance.size) { min(chance[it], ALONE + FOLLOWS * kinds[vocabulary.things[it].group]) }

    /** How sure every word and every kind of subject is, in the order of the vocabulary, to find the picture again by them. */
    fun chances(whole: RawReading, near: RawReading?): Pair<FloatArray, FloatArray> {
        val (chance, kinds) = together(whole, near)
        for (k in chance.indices) for (a in vocabulary.above[k]) chance[a] = max(chance[a], chance[k])
        for ((k, thing) in vocabulary.things.withIndex()) kinds[thing.group] = max(kinds[thing.group], chance[k])
        return chance to kinds
    }

    /**
     * All words for a picture, to look up what suits it. What is said first counts most, a broader word says the same
     * less exactly, and how a photo is taken matters less than what it shows.
     */
    private fun callings(things: List<FoundThing>, manner: List<FoundThing>): Map<String, Float> {
        val found = HashMap<String, Float>()
        fun add(thing: FoundThing, weight: Float) {
            found[thing.word] = max(found[thing.word] ?: 0f, weight)
            val place = vocabulary.things.indexOfFirst { it.word == thing.word }
            if (place < 0) return
            var share = weight
            for (broader in vocabulary.above[place]) {
                share *= BROADER
                val word = vocabulary.things[broader].word
                found[word] = max(found[word] ?: 0f, share)
            }
        }
        things.forEachIndexed { rank, thing -> add(thing, thing.confidence * (1f - LATER * rank)) }
        for (way in manner) add(way, way.confidence * WAY)
        return found
    }

    /** What lies in one [part] of the picture that the user pointed at, seen by itself. [map] belongs to the whole picture. */
    fun readPart(near: RawReading, part: PicturePart, map: AreaMap, u: Float, v: Float, own: OwnThings = OwnThings()): PictureReading {
        val taught = own.find(listOf(near), vocabulary.own)
        val words = Words(kept(near.things, near.groups), emptySet(), taught)
        val (area, sure) = map.at(u, v)
        val things = taught.map { it.thing } + words.clear.filter { vocabulary.things[it].group != manner && !words.isTaught(it) }.sortedByDescending { words.rank(it) }.map { words.found(it) }
        val kind = vocabulary.areas[area]
        return PictureReading(
            things = things.take(MOST_THINGS),
            maybe = words.maybe.filter { vocabulary.things[it].group != manner }.take(MOST_GUESSES).map { words.found(it) },
            groups = near.groups.indices.filter { it != manner && near.groups[it] >= CLEAR_GROUP }.sortedByDescending { near.groups[it] }
                .take(MOST_GROUPS).map { FoundGroup(vocabulary.groups[it], near.groups[it]) },
            main = MarkedThing(part, things.firstOrNull() ?: FoundThing(kind.word, sure)),
        )
    }

    /** The word the app had said first, unless it is only a broader or a narrower one for what the user says. */
    fun wrongFor(word: String, reading: PictureReading?): List<String> {
        val said = reading?.things?.firstOrNull { !it.own }?.word ?: return emptyList()
        val place = vocabulary.things.indexOfFirst { it.word == said }
        val right = vocabulary.things.indexOfFirst { it.word.equals(word, ignoreCase = true) }
        val related = place < 0 || place == right || right >= 0 && (place in vocabulary.above[right] || right in vocabulary.above[place])
        return if (related) emptyList() else listOf(said)
    }

    /** The groups whose words can name a thing in this kind of area. */
    private fun groupsOf(main: MainPart): Set<Int> {
        val group = vocabulary.areas[main.area].group
        val ids = THINGS_IN[vocabulary.groups[group].id] ?: return setOf(group)
        return ids.map { vocabulary.groupOf(it) }.toSet()
    }

    private fun nameOf(main: MainPart, words: Words, groups: Set<Int>, taught: List<OwnMatch>): FoundThing =
        taught.firstOrNull()?.thing
            ?: words.clear.filter { vocabulary.things[it].group in groups }.maxByOrNull { words.rank(it) }?.let { words.found(it) }
            ?: FoundThing(vocabulary.areas[main.area].word, main.confidence)

    /** The chances of all words, with everything that follows from their order. */
    private inner class Words(val chance: FloatArray, shown: Set<String>, private val taught: List<OwnMatch>) {
        /** Clear words without the broader ones that only say the same less exactly. */
        val clear: List<Int>
        val maybe: List<Int>

        init {
            val things = vocabulary.things
            // The user has said that these are wrong for pictures like this one.
            val wrong = taught.flatMap { it.instead }.toSet()
            for (k in chance.indices) if (things[k].word in wrong) chance[k] = 0f
            for (match in taught) things.indexOfFirst { it.word == match.thing.word }.takeIf { it >= 0 }?.let { chance[it] = max(chance[it], match.thing.confidence) }
            // A cat is an animal, so "Hewan" is at least as sure as "Kucing".
            for (k in chance.indices) for (a in vocabulary.above[k]) if (things[a].word !in wrong) chance[a] = max(chance[a], chance[k])
            val sure = chance.indices.filter { chance[it] >= if (things[it].word in shown) STAYS else PictureReading.CLEAR }
            val said = sure.flatMapTo(HashSet()) { k ->
                val enough = if (things[k].word in shown) NARROW_STAYS else NARROW
                vocabulary.above[k].filter { chance[k] >= enough * chance[it] }
            }
            clear = sure.filter { it !in said }
            val possible = chance.indices.filter { chance[it] >= POSSIBLE && it !in sure }
            val broad = possible.flatMapTo(HashSet()) { vocabulary.above[it].asIterable() }
            maybe = possible.filter { it !in broad }.sortedByDescending { chance[it] }
        }

        fun found(k: Int) = FoundThing(vocabulary.things[k].word, chance[k])

        /** Where the word stands among the others: how sure it is, and how much it tells. */
        fun rank(k: Int): Float = chance[k] + vocabulary.telling[k]

        fun isTaught(k: Int): Boolean = taught.any { it.thing.word == vocabulary.things[k].word }
    }

    companion object {
        /** A closer look sees only a part, so it counts a little less. */
        private const val NEAR_TRUST = 0.95f
        private const val MAIN_BONUS = 0.1f
        private const val STAYS = 0.4f

        /** A narrow word takes the place of the broad one when it is at least so nearly as sure; train.py measures with the same number. */
        private const val NARROW = 0.75f
        private const val NARROW_STAYS = 0.65f

        /** How sure a word may be when its kind of subject is not there at all, and how much surer with every bit of it. */
        private const val ALONE = 0.1f
        private const val FOLLOWS = 2.3f
        private const val POSSIBLE = 0.15f
        private const val CLEAR_GROUP = 0.4f
        private const val MOST_THINGS = 6
        private const val MOST_GUESSES = 3
        private const val MOST_GROUPS = 4

        /** What a word counts in [PictureReading.words]: every step to a broader one, every place further back, and one for the way a photo is taken. */
        private const val BROADER = 0.75f
        private const val LATER = 0.12f
        private const val WAY = 0.8f

        /** Things keep their name when only they are in the picture; landscapes, rooms, and events do not. */
        internal val SEEN_CLOSER = setOf("person", "animal", "food", "plant", "vehicle", "furniture", "electronic", "toy", "clothing", "text", "art", "tool")

        /** A map of areas only knows a few kinds of things; toys, books, and clothes are all a "Benda" to it. */
        internal val THINGS_IN = mapOf(
            "tool" to listOf("tool", "toy", "electronic", "clothing", "text", "art", "sport", "furniture"),
            "electronic" to listOf("electronic", "tool", "toy", "art"),
            "furniture" to listOf("furniture", "tool", "electronic"),
            "clothing" to listOf("clothing", "toy", "furniture"),
            "food" to listOf("food", "tool"),
        )
    }
}

/**
 * Evens out the answers over several camera pictures, so a word does not flicker when the recognition wavers for
 * a moment. Another scene counts at once.
 */
class SteadyReading {

    private var last: RawReading? = null

    fun add(fresh: RawReading): RawReading {
        val before = last?.takeIf { it.likeness(fresh.direction) >= SAME_SCENE }
        val even = if (before == null) fresh else RawReading(
            mix(before.things, fresh.things), mix(before.groups, fresh.groups), mix(before.areas, fresh.areas), fresh.direction,
        )
        last = even
        return even
    }

    fun forget() {
        last = null
    }

    private fun mix(before: FloatArray, now: FloatArray) = FloatArray(now.size) { before[it] + (now[it] - before[it]) * NEW_SHARE }

    private companion object {
        const val NEW_SHARE = 0.55f
        const val SAME_SCENE = 0.55f
    }
}

/** From any number to a chance between 0 and 1. */
internal fun chanceOf(score: Float): Float = 1f / (1f + exp(-score))
