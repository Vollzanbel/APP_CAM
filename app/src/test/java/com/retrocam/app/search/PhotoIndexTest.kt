package com.retrocam.app.search

import com.retrocam.app.assistant.OwnThing
import com.retrocam.app.assistant.Readings
import com.retrocam.app.recipe.appCatalog
import com.retrocam.app.recipe.look
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PhotoIndexTest {

    private val taught = OwnThing("1", "Si Belang", instead = listOf("Kucing"), direction = Readings.pointing(1))
    private val search = Gallery.search(emptyList(), taught)

    private val photos = listOf(
        Gallery.photo(1, Gallery.sight("Kucing persia" to 0.9f, "Sofa" to 0.8f, colours = mapOf(ColourName.BLUE to 0.4f)), look = Gallery.look(camera = "Canon AE-1", film = "Surya 200")),
        Gallery.photo(2, Gallery.sight("Kucing" to 0.8f, "Jarak dekat" to 0.9f, colours = mapOf(ColourName.GREY to 0.9f)), look = Gallery.look(camera = "Canon AE-1"), taken = Gallery.today.minusMonths(1).atTime(9, 0)),
        Gallery.photo(3, Gallery.sight("Kopi" to 0.9f), look = appCatalog.combos.first { it.displayName == "Kopi Sore" }.look, taken = Gallery.today.minusYears(2).atTime(9, 0), exposures = 2),
        Gallery.photo(4, Gallery.sight("Kucing" to 0.8f, direction = Readings.pointing(1)), theme = Gallery.theme("Vlog Harian"), isVideo = true),
        Gallery.photo(5, sight = null),
    )
    private val index = PhotoIndex.of(search, photos)

    private fun lines(title: String) = index.parts.first { it.title == title }.lines

    @Test
    fun theIndexNamesWhatThePhotosShow() {
        val seen = lines("Isi foto").associate { it.text to it.count }
        // The animal the user has given a name is no cat any more, but still an animal.
        assertEquals(mapOf("Hewan" to 3, "Kopi" to 1, "Kucing" to 2, "Kucing persia" to 1, "Si Belang" to 1, "Sofa" to 1), seen)
        assertEquals("like the last pages of a book", seen.keys.sorted(), lines("Isi foto").map { it.text })
        assertEquals(listOf("Jarak dekat"), lines("Cara memotret").map { it.text })
        assertEquals("grey is no colour to look for", listOf(IndexLine("Biru", 1, "warna biru")), lines("Warna"))
        assertEquals(listOf("Desember 2026", "November 2026", "Desember 2024"), lines("Waktu").map { it.text })
        assertEquals(listOf(3, 1, 1), lines("Waktu").map { it.count })
        assertEquals(2, lines("Kamera").first { "AE-1" in it.text }.count)
        assertEquals(listOf("Kopi Sore"), lines("Paket").map { it.text })
        assertEquals(listOf("Vlog Harian"), lines("Tema video").map { it.text })
        assertEquals(listOf(4, 1, 1), lines("Jenis").map { it.count })
    }

    @Test
    fun everyLineFindsAsManyPhotosAsItSays() {
        for (part in index.parts) for (line in part.lines) {
            val found = search.find(search.read(line.query, Gallery.today), photos).sure.size
            // "Kucing" also finds what "Kucing persia" does, so it can only be more.
            assertTrue("${part.title}: ${line.query} says ${line.count}, finds $found", found >= line.count)
            assertTrue(search.read(line.query + " ", Gallery.today).unknown.isEmpty())
        }
    }

    @Test
    fun aBroadWordThatSaysNothingNew_isLeftOut() {
        val cats = PhotoIndex.of(search, listOf(Gallery.of(1, "Kucing" to 0.9f), Gallery.of(2, "Kucing" to 0.9f)))
        assertEquals(listOf("Kucing"), cats.parts.first { it.title == "Isi foto" }.lines.map { it.text })
        val both = PhotoIndex.of(search, listOf(Gallery.of(1, "Kucing" to 0.9f), Gallery.of(2, "Anjing" to 0.9f)))
        assertEquals(listOf("Anjing", "Hewan", "Kucing"), both.parts.first { it.title == "Isi foto" }.lines.map { it.text })
        assertTrue(PhotoIndex.of(search, emptyList()).isEmpty)
    }

    @Test
    fun completionsGoOnFromWhatIsWritten() {
        fun ways(query: String) = index.complete(query).map { it.query }
        assertEquals("those with the most photos first", listOf("Kucing", "Kucing persia"), ways("ku"))
        assertEquals("a whole word is not offered again", listOf("Kucing persia"), ways("kucing"))
        assertEquals("the last words become the name", listOf("Kucing persia"), ways("kucing per"))
        assertEquals(listOf("sofa Kucing", "sofa Kucing persia"), ways("sofa ku"))
        val canon = lines("Kamera").first { "AE-1" in it.text }.query
        assertEquals(listOf(canon), ways("canon"))
        assertEquals("a name with a sign in it stays whole", listOf("kopi " + canon), ways("kopi ae-1"))
        assertEquals("the kind of equipment is a beginning as well", listOf("film Surya 200"), ways("film").filter { "Surya" in it })
        assertEquals(listOf("sofa warna biru"), ways("sofa bir"))
        assertEquals("the word itself is no way to go on", emptyList<String>(), ways("sofa biru"))
        assertEquals(emptyList<String>(), ways("surya 200"))
        assertTrue("after a space the word is finished", ways("ku ").isEmpty())
        assertTrue(ways("").isEmpty())
        assertFalse(ways("dese").isEmpty())
    }

    @Test
    fun aLongTimeIsToldInYears() {
        val years = PhotoIndex.of(search, (0L..30L).map { Gallery.photo(it, taken = Gallery.today.minusMonths(it).atTime(9, 0)) }).parts.first { it.title == "Waktu" }.lines
        assertEquals("Desember 2026", years.first().text)
        assertEquals(listOf("2025", "2024"), years.map { it.text }.filter { it.length == 4 })
    }
}
