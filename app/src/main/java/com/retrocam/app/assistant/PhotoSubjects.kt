package com.retrocam.app.assistant

import com.retrocam.app.recipe.StyleGoal
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** One thing the image recognition named, with how sure it is from 0 to 1. */
data class PhotoLabel(val text: String, val confidence: Float)

/** A kind of subject in words the user knows, and what it means for the choice of a look. */
@Serializable
data class PhotoSubject(
    val id: String,
    val name: String,
    /** How strongly the subject speaks for each purpose, from 0 to 1. */
    val goals: Map<StyleGoal, Float>,
    /** Names used by the image recognition, and how clearly each one stands for this subject. */
    val labels: Map<String, Float>,
    /**
     * Names with two meanings: a cat has ears too, and "Building" is also said of its inside. Such a name
     * does not count when one of the listed subjects is clearly in the picture.
     */
    val unless: Map<String, List<String>> = emptyMap(),
    /** The names in the language of the user; several may share one word. */
    val words: Map<String, String> = emptyMap(),
)

data class FoundSubject(val subject: PhotoSubject, val confidence: Float) {
    val percent: Int get() = (confidence * 100).toInt()
}

/** One thing in the picture by its own word, such as "Kucing"; a [FoundSubject] is the kind it belongs to. */
data class FoundThing(val word: String, val confidence: Float) {
    val percent: Int get() = (confidence * 100).toInt()
}

@Serializable
data class SubjectBundle(val schemaVersion: Int, val subjects: List<PhotoSubject>)

/** Translates the names of the image recognition into a few subjects; unknown names are ignored. */
class SubjectCatalog(val subjects: List<PhotoSubject>) {

    private val byLabel: Map<String, Pair<PhotoSubject, Float>> =
        subjects.flatMap { subject -> subject.labels.map { (label, weight) -> label to (subject to weight) } }.toMap()

    /** The clearest subjects first. */
    fun find(labels: List<PhotoLabel>): List<FoundSubject> =
        subjectsOf(meant(labels)).sortedByDescending { it.confidence }.take(MAX_SUBJECTS)

    /** The things themselves, the clearest first. Stricter than [find], because a wrong word is easy to see. */
    fun things(labels: List<PhotoLabel>): List<FoundThing> = meant(labels)
        .filter { it.confidence >= CLEAR_THING }
        .mapNotNull { label -> byLabel[label.text]?.first?.words?.get(label.text)?.let { FoundThing(it, label.confidence) } }
        .groupBy { it.word }
        .map { (_, same) -> same.maxBy { it.confidence } }
        .sortedByDescending { it.confidence }
        .take(MAX_THINGS)

    /** Leaves out names with two meanings where the other meaning fits better. */
    private fun meant(labels: List<PhotoLabel>): List<PhotoLabel> {
        val sure = subjectsOf(labels.filter { rivals(it).isEmpty() }).associate { it.subject.id to it.confidence }
        return labels.filter { label -> rivals(label).none { (sure[it] ?: 0f) >= label.confidence * CLEAR_RIVAL } }
    }

    private fun rivals(label: PhotoLabel): List<String> = byLabel[label.text]?.first?.unless?.get(label.text).orEmpty()

    private fun subjectsOf(labels: List<PhotoLabel>): List<FoundSubject> = labels
        .mapNotNull { label -> byLabel[label.text]?.let { (subject, weight) -> FoundSubject(subject, (label.confidence * weight).coerceIn(0f, 1f)) } }
        .groupBy { it.subject.id }
        .map { (_, found) -> found.maxBy { it.confidence } }
        .filter { it.confidence >= MIN_CONFIDENCE }

    companion object {
        const val PATH = "photo_subjects.json"
        const val CURRENT_SCHEMA_VERSION = 2

        /** Names below this are mostly guesses. */
        const val MIN_CONFIDENCE = 0.4f
        const val CLEAR_THING = 0.55f
        private const val MAX_SUBJECTS = 4
        private const val MAX_THINGS = 6

        /** A rival subject has to be about this sure, compared with the name that has two meanings. */
        private const val CLEAR_RIVAL = 0.6f

        private val json = Json { ignoreUnknownKeys = false }

        /** Fails on a broken file; the assistant then works without subjects. */
        fun parse(raw: String): SubjectCatalog {
            val bundle = json.decodeFromString(SubjectBundle.serializer(), raw)
            require(bundle.schemaVersion == CURRENT_SCHEMA_VERSION) { "subjects.schemaVersion must be $CURRENT_SCHEMA_VERSION" }
            val labels = bundle.subjects.flatMap { it.labels.keys }
            require(labels.size == labels.toSet().size) { "a label belongs to one subject only" }
            require(bundle.subjects.map { it.id }.toSet().size == bundle.subjects.size) { "subject ids must differ" }
            val ids = bundle.subjects.map { it.id }
            for (subject in bundle.subjects) {
                val weights = subject.goals.values + subject.labels.values
                require(subject.goals.isNotEmpty() && subject.labels.isNotEmpty() && weights.all { it > 0f && it <= 1f }) { "bad subject ${subject.id}" }
                require(subject.unless.all { (label, rivals) -> label in subject.labels && ids.containsAll(rivals) }) { "bad exception in ${subject.id}" }
            }
            return SubjectCatalog(bundle.subjects)
        }
    }
}
