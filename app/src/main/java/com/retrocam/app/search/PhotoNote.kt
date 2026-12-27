package com.retrocam.app.search

import com.retrocam.app.assistant.OwnThings
import com.retrocam.app.assistant.PictureReader
import com.retrocam.app.assistant.RawReading
import com.retrocam.app.recipe.LookIds
import kotlin.math.roundToInt

/**
 * Places in a list, and how sure each of them is from 0 to 1. Takes only a few bytes, because a gallery has
 * thousands of photos.
 */
class Marks(val places: ShortArray, val sureness: ByteArray) {

    val size: Int get() = places.size

    fun sure(index: Int): Float = (sureness[index].toInt() and 0xFF) / 255f

    /** 0 for a place that was not seen. */
    operator fun get(place: Int): Float {
        val index = places.indexOf(place.toShort())
        return if (index < 0) 0f else sure(index)
    }

    companion object {
        /** Everything in [values] that is at least as sure as [least]. */
        fun of(values: FloatArray, least: Float): Marks {
            val seen = values.indices.filter { values[it] >= least }
            return Marks(ShortArray(seen.size) { seen[it].toShort() }, ByteArray(seen.size) { (values[seen[it]].coerceIn(0f, 1f) * 255f).roundToInt().toByte() })
        }
    }
}

/** What the recognition saw in a photo. The places are those in the lists of its vocabulary. */
class Sight(
    val things: Marks,
    val groups: Marks,
    /** How much of the picture every kind of area covers. */
    val areas: Marks,
    /** How much of it has every [ColourName]. */
    val colours: Marks,
    /** Where the whole picture points, and its main thing when that was looked at by itself; see [OwnThings.pack]. */
    val directions: List<ByteArray>,
) {
    companion object {
        private const val LEAST_THING = 0.2f
        private const val LEAST_GROUP = 0.4f
        private const val LEAST_AREA = 0.04f
        private const val LEAST_COLOUR = 0.02f

        /** For a file without a picture that can be opened, so that nobody tries again and again. */
        val NOTHING = Marks(ShortArray(0), ByteArray(0)).let { Sight(it, it, it, it, emptyList()) }

        fun of(reader: PictureReader, whole: RawReading, near: RawReading?, colours: FloatArray): Sight {
            val (things, groups) = reader.chances(whole, near)
            val shares = reader.map(whole).shares.associate { it.word to it.share }
            return Sight(
                things = Marks.of(things, LEAST_THING),
                groups = Marks.of(groups, LEAST_GROUP),
                areas = Marks.of(FloatArray(reader.vocabulary.areas.size) { shares[reader.vocabulary.areas[it].word] ?: 0f }, LEAST_AREA),
                colours = Marks.of(colours, LEAST_COLOUR),
                directions = listOfNotNull(whole, near).map { OwnThings.pack(it.direction) },
            )
        }
    }
}

/** What the search knows about one photo or video, so that its file has to be opened only once. */
class PhotoNote(
    val mediaId: Long,
    /** When the file was changed last; one that was changed is read again. */
    val changedSeconds: Long,
    /** Null when the file does not say what it was made with. */
    val look: LookIds? = null,
    /** The id of the theme of a video. */
    val theme: String? = null,
    /** How many photos lie over each other. */
    val exposures: Int = 1,
    /** Null until the recognition has looked at the picture. */
    val sight: Sight? = null,
) {
    fun with(sight: Sight) = PhotoNote(mediaId, changedSeconds, look, theme, exposures, sight)
}
