package com.retrocam.app.search

import com.retrocam.app.recipe.CameraNames
import com.retrocam.app.recipe.look
import java.time.LocalDate
import java.time.YearMonth

/** One line of the index: a word, how many photos it stands for, and what finds them. */
data class IndexLine(val text: String, val count: Int, val query: String = text)

/** What there is to find in a gallery, like the last pages of a book. */
class IndexPart(val title: String, val lines: List<IndexLine>)

class PhotoIndex(
    val parts: List<IndexPart> = emptyList(),
    /** Every line there is, also those that are left out of the [parts]. */
    private val all: List<IndexLine> = emptyList(),
) {
    val isEmpty: Boolean get() = parts.isEmpty()

    /** Ways to go on with what has been written of a [query] so far, those with the most photos first. */
    fun complete(query: String): List<IndexLine> {
        if (query.lastOrNull()?.isLetterOrDigit() != true) return emptyList()
        val words = wordsOf(query)
        val pieces = query.trim().split(Spaces)
        // Where the last one, two, ... words begin. "ae-1" is one piece of two words, and a name replaces all of it or nothing.
        val starts = pieces.indices.associateBy { place -> pieces.drop(place).sumOf { wordsOf(it).size } }
        return all.mapNotNull { line ->
            val names = wordsOf(line.query)
            // As many of the last words as belong to this name: "kucing per" becomes "Kucing persia" and not "kucing Kucing persia".
            val length = minOf(words.size, names.size).downTo(1).firstOrNull { it in starts && names.goOnFrom(words.takeLast(it)) } ?: return@mapNotNull null
            // "biru" already is "Biru", although its line would find it as "warna biru".
            if (names == words.takeLast(length) || wordsOf(line.text).let { it == words.takeLast(it.size) }) return@mapNotNull null
            val before = pieces.take(starts.getValue(length)).joinToString(" ")
            line.copy(query = if (before.isEmpty()) line.query else before + " " + line.query) to names[0].startsWith(words[words.size - length])
        }.sortedWith(compareByDescending<Pair<IndexLine, Boolean>> { it.second }.thenByDescending { it.first.count }).map { it.first }.distinctBy { it.query.lowercase() }.take(MOST_COMPLETIONS)
    }

    private fun List<String>.goOnFrom(written: List<String>): Boolean = (0..size - written.size).any { start ->
        written.indices.all { if (it == written.lastIndex) this[start + it].startsWith(written[it]) else this[start + it] == written[it] }
    }

    companion object {
        private val Spaces = Regex("\\s+")
        private const val MOST_COMPLETIONS = 8

        /** So much of a broader word may come from a narrower one before it says nothing new. */
        private const val MOSTLY = 0.8f
        private const val MOST_THINGS = 40
        private const val MOST_LINES = 12

        fun of(search: PhotoSearch, photos: List<Searched>): PhotoIndex {
            val content = contentOf(search, photos)
            val catalog = search.catalog
            val looks = photos.mapNotNull { it.note?.look }
            fun <T> lines(name: String, entries: List<T>, text: (T) -> String, count: (T) -> Int) =
                entries.map { IndexLine(text(it), count(it), name + " " + text(it)) }.filter { it.count > 0 }.sortedByDescending { it.count }
            val cameras = lines("kamera", catalog.cameras, { CameraNames.short(it) }) { camera -> looks.count { it.camera == camera.id } }
            val lenses = lines("lensa", catalog.lenses, { it.displayName }) { lens -> looks.count { it.lens == lens.id } }
            val films = lines("film", catalog.films, { it.displayName }) { film -> looks.count { it.film == film.id } }
            val packages = lines("paket", catalog.combos.map { it.displayName to it.look } + search.own.map { it.name to it.ids }, { it.first }) { (_, look) -> looks.count { it == look } }
            val themes = lines("tema", search.themes, { it.displayName }) { theme -> photos.count { it.note?.theme == theme.id } }
            val months = photos.groupingBy { YearMonth.from(it.taken) }.eachCount().toSortedMap(reverseOrder()).map { (month, count) -> IndexLine(TimeWords.MONTH_NAMES[month.monthValue - 1] + " " + month.year, count) }
            val years = photos.groupingBy { it.taken.year }.eachCount().toSortedMap(reverseOrder()).map { (year, count) -> IndexLine("$year", count) }
            val colours = ColourName.entries.filter { it.isColour }.map { colour -> ("warna " + colour.label.lowercase()).let { IndexLine(colour.label, search.count(it, photos), it) } }.filter { it.count > 0 }.sortedByDescending { it.count }
            val kinds = listOf("Foto", "Video", "Paparan ganda").map { IndexLine(it, search.count(it, photos)) }.filter { it.count > 0 }
            val parts = listOf(
                IndexPart("Isi foto", content.things.take(MOST_THINGS).sortedBy { it.text }),
                IndexPart("Cara memotret", content.ways.take(MOST_LINES)),
                IndexPart("Warna", colours),
                IndexPart("Waktu", if (months.size <= MOST_LINES) months else months.take(MOST_LINES) + years.filter { year -> months.drop(MOST_LINES).any { it.text.endsWith(year.text) } }),
                IndexPart("Kamera", cameras.take(MOST_LINES)),
                IndexPart("Film", films.take(MOST_LINES)),
                IndexPart("Lensa", lenses.take(MOST_LINES)),
                IndexPart("Paket", packages.take(MOST_LINES)),
                IndexPart("Tema video", themes.take(MOST_LINES)),
                IndexPart("Jenis", if (kinds.size > 1) kinds else emptyList()),
            )
            return PhotoIndex(parts.filter { it.lines.isNotEmpty() }, content.things + content.ways + colours + months + years + cameras + films + lenses + packages + themes + kinds)
        }

        private fun PhotoSearch.count(name: String, photos: List<Searched>): Int = find(read("$name ", LocalDate.now()), photos).sure.size

        private class Content(val things: List<IndexLine>, val ways: List<IndexLine>)

        /** What the photos clearly show, the most frequent first. */
        private fun contentOf(search: PhotoSearch, photos: List<Searched>): Content {
            val things = search.vocabulary.things
            val counts = IntArray(things.size)
            val lessons = HashMap<String, Int>()
            for (photo in photos) {
                val note = photo.note ?: continue
                val marks = note.sight?.things ?: continue
                val said = search.taughtAbout(note).filter { it.thing.confidence >= PhotoSearch.SURE }
                if (said.isEmpty()) {
                    for (i in 0 until marks.size) if (marks.sure(i) >= PhotoSearch.SURE) counts[marks.places[i].toInt()]++
                } else {
                    for (place in things.indices) if ((search.sure(note, place) ?: 0f) >= PhotoSearch.SURE) counts[place]++
                    for (match in said) lessons.merge(match.thing.word, 1, Int::plus)
                }
            }
            val largest = IntArray(things.size)
            for (k in things.indices) for (a in search.vocabulary.above[k]) largest[a] = maxOf(largest[a], counts[k])
            val (ways, seen) = things.indices.filter { counts[it] > 0 && largest[it] < counts[it] * MOSTLY }.partition { search.isManner(it) }
            fun lines(places: List<Int>) = places.map { IndexLine(things[it].word, counts[it]) }
            val known = things.mapTo(HashSet()) { it.word }
            val taught = lessons.filterKeys { it !in known }.map { (word, count) -> IndexLine(word, count) }
            return Content((lines(seen) + taught).sortedByDescending { it.count }, lines(ways).sortedByDescending { it.count })
        }
    }
}
