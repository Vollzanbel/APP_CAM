package com.retrocam.app.search

import com.retrocam.app.assistant.OwnMatch
import com.retrocam.app.assistant.OwnThings
import com.retrocam.app.assistant.PictureReading
import com.retrocam.app.assistant.SubjectKind
import com.retrocam.app.assistant.Vocabulary
import com.retrocam.app.assistant.chanceOf
import com.retrocam.app.recipe.CameraGroup
import com.retrocam.app.recipe.CameraNames
import com.retrocam.app.recipe.FilmGroup
import com.retrocam.app.recipe.LookIds
import com.retrocam.app.recipe.OwnCombo
import com.retrocam.app.recipe.RecipeCatalog
import com.retrocam.app.recipe.look
import com.retrocam.app.video.VideoTheme
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.concurrent.ConcurrentHashMap

/** A photo or a video as the search sees it. */
class Searched(
    val id: Long,
    val isVideo: Boolean,
    val taken: LocalDateTime,
    /** Null as long as nothing is known about it. */
    val note: PhotoNote?,
)

/** How well a photo fits something somebody wants, from 0 to 1; null as long as nobody has looked at it. */
internal typealias Fit = (Searched) -> Float?

/** A word that means nothing to the search, and the one that is perhaps meant. */
data class UnknownWord(val word: String, val meant: String?)

/** The [query] with the word that was meant in the place of the unknown one. */
fun putRight(query: String, unknown: UnknownWord): String =
    query.trim().split(Regex("\\s+")).joinToString(" ") { piece -> unknown.meant?.takeIf { unknown.word in wordsOf(piece) } ?: piece }

/** What somebody looks for. Every wish has to come true. */
class Question internal constructor(internal val wishes: List<Fit>, val unknown: List<UnknownWord>) {
    val isEmpty: Boolean get() = wishes.isEmpty()
}

/** Numbers of the photos that fit, the newest first, and of those that perhaps do, the likeliest first. */
class FoundPhotos(val sure: List<Long> = emptyList(), val maybe: List<Long> = emptyList()) {
    val size: Int get() = sure.size + maybe.size
}

/**
 * Finds photos by what is in them, what they were made with, and when. [own] are the packages of the user, and
 * [lessons] what the user has taught the recognition.
 */
class PhotoSearch(
    internal val vocabulary: Vocabulary,
    internal val catalog: RecipeCatalog,
    internal val themes: List<VideoTheme> = emptyList(),
    internal val own: List<OwnCombo> = emptyList(),
    internal val lessons: OwnThings = OwnThings(),
) {

    /** Something that can be meant by its names or by a part of them. */
    private class Term(val names: List<List<String>>, val fit: Fit) {
        fun isCalled(phrase: List<String>) = phrase in names

        fun holds(phrase: List<String>): Boolean {
            if (phrase.first() in SearchWords.FILLERS || phrase.last() in SearchWords.FILLERS) return false
            return names.any { it.holds(phrase) } || phrase.size == 1 && isModel(phrase[0]) && names.any { phrase[0] in it.joinToString("") }
        }

        /** "ae1" is the "AE-1". A number alone has to stand there as it is: "200" is not the "1200". */
        private fun isModel(word: String) = word.length >= SHORTEST_START && word.any(Char::isDigit) && word.any(Char::isLetter)

        fun begins(start: String) = names.any { name -> name.any { it.startsWith(start) } }

        fun with(name: String?) = if (name == null) this else Term(names + listOf(wordsOf(name)), fit)
    }

    private class Reading(val length: Int, val fit: Fit)

    private val places = vocabulary.things.withIndex().associate { (place, thing) -> thing.word to place }
    private val manner = vocabulary.groupOf(SubjectKind.SHOT.id)
    private val taught = ConcurrentHashMap<PhotoNote, List<OwnMatch>>()

    /** What a file is for certain. */
    private val facts = HashMap<List<String>, Fit>()

    /** Everything that can be in a picture, by its whole name. */
    private val contents = HashMap<List<String>, MutableList<Fit>>()

    /** The things alone, which can be found by a part of their name as well. */
    private val things: List<Term>

    private val cameras = catalog.cameras.map { camera ->
        val names = listOf(camera.displayName, CameraNames.short(camera), CameraNames.brand(camera) + " " + CameraNames.model(camera)) + camera.aliases
        term(names) { it.note?.look?.camera == camera.id }
    }
    private val lenses = catalog.lenses.map { lens -> term(listOf(lens.displayName)) { it.note?.look?.lens == lens.id } }
    private val films = catalog.films.map { film -> term(listOf(film.displayName)) { it.note?.look?.film == film.id } }
    private val packages = catalog.combos.map { made(it.displayName, it.look) } + own.map { made(it.name, it.ids) }
    private val themeTerms = themes.map { theme -> term(listOf(theme.displayName)) { it.note?.theme == theme.id } }
    private val colours = ColourName.entries.map { colour -> Term((listOf(colour.label) + colour.calledToo).map(::wordsOf)) { photo -> photo.note?.sight?.colours?.let { covers(it[colour.ordinal], colour.enough) } } }

    /** "film senja" is the film of that name and not the hour, "film hitam putih" are all of them, and "warna cokelat" is not chocolate. */
    private val kinds = mapOf(
        "kamera" to cameras.zip(catalog.cameras) { term, camera -> term.with(CameraGroup.entries.firstOrNull { it.contains(camera) }?.label) },
        "lensa" to lenses.zip(catalog.lenses) { term, lens -> term.with(lens.group?.label) },
        "film" to films.zip(catalog.films) { term, film -> term.with(FilmGroup.entries.firstOrNull { it.contains(film) }?.label) },
        "paket" to packages,
        "tema" to themeTerms,
        "warna" to colours,
    )

    init {
        fun add(name: List<String>, fit: Fit) {
            if (name.isNotEmpty()) contents.getOrPut(name) { ArrayList() } += fit
        }
        things = vocabulary.things.mapIndexed { place, thing -> Term(namesOf(thing.word), thingAt(place)) } +
            lessons.lessons.map { it.word }.distinct().map { word -> Term(listOf(wordsOf(word)), lesson(word)) }
        for (term in things) for (name in term.names) add(name, term.fit)
        // One of "laba-laba" is still a spider, but one of "langit-langit" is the sky.
        for (term in things) for (name in term.names) if (name.size == 2 && name[0] == name[1] && name.take(1) !in contents) add(name.take(1), term.fit)
        vocabulary.areas.forEachIndexed { place, area -> for (name in namesOf(area.word)) add(name) { photo -> photo.note?.sight?.areas?.let { covers(it[place], ENOUGH) } } }
        for (same in SearchWords.same) for (word in same.words) places[word]?.let { place -> add(same.phrase, thingAt(place).let { if (same.weak) weak(it) else it }) }
        for (colour in colours) for (name in colour.names) add(name, if (name in contents) weak(colour.fit) else colour.fit)
        // A kind of subject says less than any word of its own.
        vocabulary.groups.forEachIndexed { place, group ->
            for (name in namesOf(group.name)) if (name !in contents) add(name) { photo -> photo.note?.sight?.let { minOf(1f, it.groups[place] * GROUP) } }
        }
        for (name in listOf("foto", "photo")) facts[listOf(name)] = { if (it.isVideo) 0f else 1f }
        for (name in listOf("video", "klip", "rekaman")) facts[listOf(name)] = { if (it.isVideo) 1f else 0f }
        for (name in listOf("paparan ganda", "double exposure", "ganda")) facts[wordsOf(name)] = { photo -> photo.note?.let { if (it.exposures > 1) 1f else 0f } }
    }

    private fun term(names: List<String>, fits: (Searched) -> Boolean) = Term(names.map(::wordsOf).distinct()) { if (fits(it)) 1f else 0f }

    private fun made(name: String, look: LookIds) = term(listOf(name)) { it.note?.look == look }

    /** "Padi & gandum" can be called by either. */
    private fun namesOf(word: String): List<List<String>> = (listOf(word) + if ('&' in word) word.split("&") else emptyList()).map(::wordsOf).distinct()

    /** Something that covers [enough] of a picture is clearly there; it stays a little less sure than what the picture is about. */
    private fun covers(share: Float, enough: Float): Float = if (share == 0f) 0f else if (share < enough) SURE * share / enough else minOf(MOST_AREA, SURE + (share - enough))

    private fun thingAt(place: Int): Fit = { photo -> photo.note?.let { sure(it, place) } }

    private fun lesson(word: String): Fit = { photo ->
        photo.note?.takeIf { it.sight != null }?.let { note -> taughtAbout(note).firstOrNull { it.thing.word == word }?.thing?.confidence ?: 0f }
    }

    /** What the user has taught that fits a photo at least perhaps. */
    internal fun taughtAbout(note: PhotoNote): List<OwnMatch> {
        val directions = note.sight?.directions
        if (lessons.lessons.isEmpty() || directions.isNullOrEmpty()) return emptyList()
        return taught.getOrPut(note) { lessons.find(vocabulary.own, PERHAPS) { lesson -> directions.maxOf { OwnThings.likeness(it, lesson) } } }
    }

    /** How sure a photo shows the thing at [place], after what the user has said about photos like it. */
    internal fun sure(note: PhotoNote, place: Int): Float? {
        val seen = (note.sight ?: return null).things[place]
        val said = taughtAbout(note)
        if (said.isEmpty()) return seen
        val word = vocabulary.things[place].word
        val named = said.filter { match -> match.thing.word == word || places[match.thing.word]?.let { place in vocabulary.above[it] } == true }.maxOfOrNull { it.thing.confidence } ?: 0f
        return maxOf(named, if (said.any { word in it.instead }) 0f else seen)
    }

    internal fun isManner(place: Int): Boolean = vocabulary.things[place].group == manner

    /** Takes a [query] apart. Its last word may still be being written. */
    fun read(query: String, today: LocalDate): Question {
        // "minggu yang lalu" is "minggu lalu".
        val words = wordsOf(query).map { SearchWords.SPELLINGS[it] ?: it }.filter { it != "yang" }
        val time = TimeWords(today)
        val writing = query.lastOrNull()?.isLetterOrDigit() == true
        val wishes = ArrayList<Fit>()
        val unknown = ArrayList<UnknownWord>()
        var or = false
        var not = false
        var at = 0
        while (at < words.size) {
            val word = words[at]
            val found = longest(words, at, time)
            if (found == null || found.length == 1 && (word in SearchWords.FILLERS || word in SearchWords.OR || word in SearchWords.NOT)) {
                val unfinished = writing && at == words.lastIndex && (word.length < SHORTEST_START || time.begins(word))
                when {
                    word in SearchWords.OR -> or = wishes.isNotEmpty()
                    word in SearchWords.NOT -> not = true
                    word !in SearchWords.FILLERS && !unfinished -> unknown += UnknownWord(word, meant(word))
                }
                at++
                continue
            }
            val fit: Fit = if (not) ({ photo -> found.fit(photo)?.let { 1f - it } }) else found.fit
            if (or) wishes[wishes.lastIndex] = either(listOf(wishes.last(), fit)) else wishes += fit
            or = false
            not = false
            at += found.length
        }
        return Question(wishes, unknown)
    }

    /** Those of the [photos] that fit; they come with the newest first. */
    fun find(question: Question, photos: List<Searched>): FoundPhotos {
        if (question.isEmpty) return FoundPhotos()
        val sure = ArrayList<Long>()
        val maybe = ArrayList<Pair<Long, Float>>()
        for (photo in photos) {
            val fits = question.wishes.minOf { it(photo) ?: 0f }
            if (fits >= SURE) sure += photo.id else if (fits >= PERHAPS) maybe += photo.id to fits
        }
        return FoundPhotos(sure, maybe.sortedByDescending { it.second }.map { it.first })
    }

    /** Those of the [photos] that show the same as the one [note] is about, the most alike first. */
    fun similar(note: PhotoNote, photos: List<Searched>): FoundPhotos {
        val wanted = note.sight?.directions.orEmpty().map(OwnThings::unpack)
        if (wanted.isEmpty()) return FoundPhotos()
        val alike = photos.filter { it.id != note.mediaId }.mapNotNull { photo ->
            val directions = photo.note?.sight?.directions?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
            val likeness = directions.maxOf { one -> wanted.maxOf { OwnThings.likeness(one, it) } }
            photo.id to chanceOf(vocabulary.own.slope * likeness + vocabulary.own.start)
        }.sortedByDescending { it.second }
        val (sure, others) = alike.partition { it.second >= SURE }
        return FoundPhotos(sure.map { it.first }, others.filter { it.second >= PERHAPS }.map { it.first }.take(MOST_ALIKE))
    }

    /** The longest run of words from [at] that means something, and all that it can mean. */
    private fun longest(words: List<String>, at: Int, time: TimeWords): Reading? {
        ofKind(words, at)?.let { return it }
        val span = time.read(words, at)
        for (length in words.size - at downTo 1) {
            val phrase = words.subList(at, at + length)
            facts[phrase]?.let { return Reading(length, it) }
            val moment: Fit? = span?.takeIf { it.length == length }?.let { match -> { photo -> if (match.fits(photo.taken)) 1f else 0f } }
            val known = contents[phrase].orEmpty() + listOfNotNull(moment)
            val equipment = (cameras + lenses + films).filter { it.holds(phrase) }
            val called = equipment.filter { it.isCalled(phrase) }
            val fits = when {
                // Films and lenses are called after what they are good for; who writes "miniatur" rarely means the lens.
                known.isNotEmpty() -> known + apart(phrase) + (partsOf(phrase) + equipment.map { it.fit }).map(::weak)
                called.isNotEmpty() -> called.map { it.fit }
                else -> partsOf(phrase, time)
            }
            if (fits.isNotEmpty()) return Reading(length, either(fits))
        }
        return begun(words[at])
    }

    /** "film senja", "kamera canon ae-1", "paket kopi sore": a kind of equipment, and its name. */
    private fun ofKind(words: List<String>, at: Int): Reading? {
        val terms = kinds[words[at]] ?: return null
        for (length in words.size - at - 1 downTo 1) {
            val phrase = words.subList(at + 1, at + 1 + length)
            val fits = terms.filter { it.isCalled(phrase) }.ifEmpty { terms.filter { it.holds(phrase) } }
                .ifEmpty { if (length == 1 && phrase[0] !in SearchWords.FILLERS) terms.filter { it.begins(phrase[0]) } else emptyList() }
            if (fits.isNotEmpty()) return Reading(length + 1, either(fits.map { it.fit }))
        }
        return null
    }

    /** "langit biru" is also a sky and something blue. Without a colour it may be something else: "anak kucing" is no child with a cat. */
    private fun apart(phrase: List<String>): List<Fit> = (1 until phrase.size).mapNotNull { cut ->
        val (first, second) = phrase.subList(0, cut) to phrase.subList(cut, phrase.size)
        val sides = listOf(contents[first] ?: return@mapNotNull null, contents[second] ?: return@mapNotNull null).map(::either)
        val both: Fit = { photo -> sides[0](photo)?.let { one -> sides[1](photo)?.let { other -> minOf(one, other) } } }
        if (colours.count { it.isCalled(first) || it.isCalled(second) } == 1) both else weak(both)
    }

    private fun partsOf(phrase: List<String>): List<Fit> = things.filter { !it.isCalled(phrase) && it.holds(phrase) }.map { it.fit }

    /** What has the [phrase] in its name: cameras, then things, then the rest of the equipment, whose names are everyday words. */
    private fun partsOf(phrase: List<String>, time: TimeWords): List<Fit> {
        fun List<Term>.fits() = filter { it.holds(phrase) }.map { it.fit }
        val numbered = phrase.any { word -> word.any(Char::isDigit) }
        val first = (if (numbered) cameras + lenses + films else cameras).fits().ifEmpty { partsOf(phrase) }.ifEmpty { (lenses + films).fits() }
        // "kopi sore" is coffee in the afternoon and not the package of that name.
        val plain = phrase.size > 1 && phrase.all { listOf(it) in contents || time.read(listOf(it), 0) != null }
        return first.ifEmpty { if (plain) emptyList() else (packages + themeTerms).fits() }
    }

    /** A word nobody knows as it stands: the beginning of others, or one with an ending. */
    private fun begun(word: String): Reading? {
        if (word.length < SHORTEST_START || word in SearchWords.FILLERS || word in SearchWords.OR || word in SearchWords.NOT) return null
        for (ending in SearchWords.ENDINGS) {
            val stem = listOf(word.removeSuffix(ending))
            if (word.endsWith(ending)) (contents[stem] ?: facts[stem]?.let(::listOf))?.let { return Reading(1, either(it)) }
        }
        val fits = (contents.filterKeys { it[0].startsWith(word) }.flatMap { it.value } + things.filter { it.begins(word) }.map { it.fit })
            .ifEmpty { cameras.filter { it.begins(word) }.map { it.fit } }
            .ifEmpty { (lenses + films + packages + themeTerms).filter { it.begins(word) }.map { it.fit } }
        return if (fits.isEmpty()) null else Reading(1, either(fits))
    }

    /** The word that was meant if one letter of [word] is wrong. The most usual thing first, because everything else is a guess as well. */
    private fun meant(word: String): String? {
        if (word.length < SHORTEST_GUESS) return null
        val usual = vocabulary.things.indices.sortedByDescending { vocabulary.things[it].usual }.asSequence().flatMap { things[it].names.asSequence().flatten() }
        val others = contents.keys.asSequence().flatten() + cameras.asSequence().flatMap { it.names.asSequence().flatten() }
        return (usual + others).firstOrNull { it.length >= SHORTEST_GUESS - 1 && nearlyThe(it, word) }
    }

    private fun weak(fit: Fit): Fit = { photo -> fit(photo)?.let { it * WEAK } }

    private fun either(fits: List<Fit>): Fit = fits.singleOrNull() ?: { photo -> fits.mapNotNull { it(photo) }.maxOrNull() }

    companion object {
        const val SURE = PictureReading.CLEAR
        private const val PERHAPS = 0.25f

        /** Something that is only perhaps meant never counts as sure. */
        private const val WEAK = 0.48f

        /** A kind of subject is clear a little earlier than a word. */
        private const val GROUP = 1.25f

        /** How much of a picture has to be sky before somebody would say so. */
        private const val ENOUGH = 0.2f
        private const val MOST_AREA = 0.9f

        private const val SHORTEST_START = 3
        private const val SHORTEST_GUESS = 5
        private const val MOST_ALIKE = 24
    }
}
