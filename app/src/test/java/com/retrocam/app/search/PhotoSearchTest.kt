package com.retrocam.app.search

import com.retrocam.app.assistant.OwnThing
import com.retrocam.app.assistant.Readings
import com.retrocam.app.recipe.OwnCombo
import com.retrocam.app.recipe.appCatalog
import com.retrocam.app.recipe.look
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PhotoSearchTest {

    private val search = Gallery.search()

    private fun PhotoSearch.sure(query: String, photos: List<Searched>) = find(read(query, Gallery.today), photos).sure

    private fun PhotoSearch.maybe(query: String, photos: List<Searched>) = find(read(query, Gallery.today), photos).maybe

    private val pets = listOf(
        Gallery.of(1, "Kucing persia" to 0.9f, "Sofa" to 0.8f),
        Gallery.of(2, "Anjing" to 0.9f, "Orang" to 0.9f),
        Gallery.of(3, "Kucing" to 0.35f),
        Gallery.of(4, "Kucing" to 0.8f, "Anjing" to 0.7f),
        Gallery.of(5, "Kopi" to 0.9f),
    )

    @Test
    fun aWordFindsWhatIsInThePicture() {
        assertEquals(listOf(1L, 4L), search.sure("kucing", pets))
        assertEquals("what is not certain comes after it", listOf(3L), search.maybe("kucing", pets))
        assertEquals("a broad word means all kinds of it", listOf(1L, 2L, 4L), search.sure("hewan", pets))
        assertEquals("a narrow one only its own", listOf(1L), search.sure("Kucing Persia", pets))
        assertEquals("a part of a name is enough", listOf(1L), search.sure("persia", pets))
        assertEquals("other words for the same", listOf(1L, 4L), search.sure("cat", pets))
        assertEquals(listOf(5L), search.sure("ngopi", pets))
        assertEquals("endings change nothing", listOf(1L, 4L), search.sure("kucingku", pets))
        assertEquals(emptyList<Long>(), search.sure("gajah", pets))
    }

    @Test
    fun severalWordsHaveToFitTogether() {
        assertEquals(listOf(1L), search.sure("kucing di sofa", pets))
        assertEquals(listOf(4L), search.sure("kucing dan anjing", pets))
        assertEquals(listOf(1L), search.sure("kucing tanpa anjing", pets))
        assertEquals(listOf(1L, 2L, 4L), search.sure("kucing atau anjing", pets))
        assertEquals(listOf(2L), search.sure("anjing dengan orang", pets))
        assertEquals("nothing sure is only perhaps there", listOf(4L), search.sure("anjing bukan orang", pets))
        assertEquals("words that say nothing alone ask for nothing", 0, search.find(search.read("di dan yang", Gallery.today), pets).size)
    }

    @Test
    fun theLongestNameCounts() {
        val food = listOf(Gallery.of(1, "Nasi goreng" to 0.9f), Gallery.of(2, "Nasi" to 0.9f), Gallery.of(3, "Kentang goreng" to 0.9f), Gallery.of(4, "Foto dari atas" to 0.9f, "Kopi" to 0.8f))
        assertEquals(listOf(1L), search.sure("nasi goreng", food))
        assertEquals("rice, fried or not", listOf(1L, 2L), search.sure("nasi", food))
        assertEquals("fried things of all kinds", listOf(1L, 3L), search.sure("goreng", food))
        assertEquals("an old photo is not any photo", listOf(4L), search.sure("foto dari atas", food))
        assertEquals(listOf(4L), search.sure("foto dari atas kopi", food))
    }

    @Test
    fun namesOfThingsWinOverNamesOfEquipment() {
        val sunset = listOf(
            Gallery.photo(1, Gallery.sight("Matahari terbenam" to 0.9f)),
            Gallery.photo(2, Gallery.sight("Meja" to 0.9f), look = Gallery.look(film = "Senja 400")),
        )
        assertEquals(listOf(1L), search.sure("senja", sunset))
        assertEquals("the film of that name comes after it", listOf(2L), search.maybe("senja", sunset))
        assertEquals("with the kind before it there is no doubt", listOf(2L), search.sure("film senja", sunset))
        assertEquals(emptyList<Long>(), search.maybe("film senja", sunset))
        assertEquals("nor with the number behind it", listOf(2L), search.sure("senja 400", sunset))
    }

    @Test
    fun equipmentIsFoundByItsNameAndByAPartOfIt() {
        val canon = Gallery.look(camera = "Canon AE-1", film = "Surya 200")
        val nikon = Gallery.look(camera = "Nikon FM2", lens = "Prisma", film = "Harian 200")
        val leica = Gallery.look(camera = "Leica M6", film = "Monokrom 400")
        val photos = listOf(Gallery.photo(1, look = canon), Gallery.photo(2, look = nikon), Gallery.photo(3, look = leica), Gallery.photo(4, look = null))
        for (query in listOf("canon ae-1", "ae-1", "AE1", "kamera canon ae-1", "canon", "kamera canon", "cano")) assertEquals(query, listOf(1L), search.sure(query, photos))
        assertEquals(listOf(2L), search.sure("lensa prisma", photos))
        assertEquals("a number belongs to the films", listOf(1L, 2L), search.sure("200", photos))
        assertEquals(listOf(1L), search.sure("film surya", photos))
        assertEquals("all films of one kind", listOf(3L), search.sure("film hitam putih", photos))
        assertEquals(listOf(1L), search.sure("foto kamera canon film surya", photos))
        assertEquals(emptyList<Long>(), search.sure("kamera canon film harian", photos))
    }

    @Test
    fun packagesAndThemesAreFoundByName() {
        val combo = appCatalog.combos.first { it.displayName == "Kopi Sore" }
        val own = OwnCombo("Jalan ke Bandung", Gallery.look(camera = "Leica M3", film = "Kirana 100"))
        val photos = listOf(
            Gallery.photo(1, look = combo.look),
            Gallery.photo(2, look = own.ids),
            Gallery.photo(3, Gallery.sight("Kopi" to 0.9f), taken = Gallery.today.atTime(16, 0)),
            Gallery.photo(4, isVideo = true, theme = Gallery.theme("Vlog Harian")),
        )
        val search = Gallery.search(listOf(own))
        assertEquals(listOf(1L), search.sure("paket kopi sore", photos))
        assertEquals("without that word it is coffee in the afternoon", listOf(3L), search.sure("kopi sore", photos))
        assertEquals(listOf(2L), search.sure("paket jalan ke bandung", photos))
        assertEquals(listOf(2L), search.sure("bandung", photos))
        assertEquals(listOf(4L), search.sure("tema vlog harian", photos))
        assertEquals(listOf(4L), search.sure("vlog", photos))
    }

    @Test
    fun whatAFileIsAndWhenItWasTaken() {
        val photos = listOf(
            Gallery.photo(1, Gallery.sight("Kucing" to 0.9f), taken = Gallery.today.atTime(20, 0)),
            Gallery.photo(2, Gallery.sight("Kucing" to 0.9f), taken = Gallery.today.minusDays(1).atTime(8, 0), exposures = 2),
            Gallery.photo(3, Gallery.sight("Kucing" to 0.9f), taken = Gallery.today.minusYears(1).atTime(12, 0), isVideo = true),
            Gallery.photo(4, Gallery.sight("Malam hari" to 0.9f), taken = Gallery.today.minusYears(1).atTime(12, 0)),
        )
        assertEquals(listOf(1L, 2L, 4L), search.sure("foto", photos))
        assertEquals(listOf(3L), search.sure("video", photos))
        assertEquals(listOf(3L), search.sure("videonya kucing", photos))
        assertEquals(listOf(2L), search.sure("paparan ganda", photos))
        assertEquals(listOf(1L), search.sure("kucing hari ini", photos))
        assertEquals(listOf(2L), search.sure("kucing kemaren pagi", photos))
        assertEquals(listOf(3L, 4L), search.sure("tahun lalu", photos))
        assertEquals("the hour, or what it looks like", listOf(1L, 4L), search.sure("malam", photos))
        assertEquals(listOf(3L), search.sure("video 2025", photos))
        assertEquals("\"yang\" changes nothing", listOf(3L, 4L), search.sure("tahun yang lalu", photos))
    }

    @Test
    fun areasAndColoursCount_whenThereIsEnoughOfThem() {
        val sea = Gallery.sight(areas = { _, y -> if (y < 6) "Langit" else if (y < 12) "Air" else "Tanah & batu" }, colours = mapOf(ColourName.BLUE to 0.5f, ColourName.BLACK to 0.2f))
        val wall = Gallery.sight(colours = mapOf(ColourName.RED to 0.06f, ColourName.BLACK to 0.6f))
        val photos = listOf(Gallery.photo(1, sea), Gallery.photo(2, wall))
        assertEquals(listOf(1L), search.sure("air", photos))
        assertEquals(listOf(2L), search.sure("dinding", listOf(Gallery.photo(2, Gallery.sight("Tembok" to 0.9f)))))
        assertEquals("a thin line of it is not sure", emptyList<Long>(), search.sure("batu", photos))
        assertEquals(listOf(1L), search.maybe("batu", photos))
        assertEquals(listOf(1L), search.sure("biru", photos))
        assertEquals("some shadow is in every photo", listOf(2L), search.sure("hitam", photos))
        assertEquals("a small red spot", listOf(2L), search.maybe("merah", photos))
        assertEquals("chocolate is not only a colour", listOf(3L), search.sure("cokelat", listOf(Gallery.of(3, "Cokelat" to 0.9f))))
        val wood = listOf(Gallery.photo(4, Gallery.sight(colours = mapOf(ColourName.BROWN to 0.7f))))
        assertEquals("a brown picture is only perhaps meant", listOf(4L), search.maybe("cokelat", wood))
        assertEquals("unless it is the colour that is asked for", listOf(4L), search.sure("warna cokelat", wood))
        assertEquals(listOf(4L), search.sure("berwarna coklat", wood))
        assertEquals("a colour still to come is no wrong word", emptyList<UnknownWord>(), search.read("foto warna ", Gallery.today).unknown)
    }

    @Test
    fun aNameOfTwoWordsCanAlsoMeanBoth() {
        val sky: (Int, Int) -> String = { _, y -> if (y < 9) "Langit" else "Air" }
        val photos = listOf(
            Gallery.photo(1, Gallery.sight(areas = sky, colours = mapOf(ColourName.BLUE to 0.6f))),
            Gallery.photo(2, Gallery.sight(areas = sky, colours = mapOf(ColourName.ORANGE to 0.6f))),
            Gallery.photo(3, Gallery.sight("Langit biru" to 0.8f)),
            Gallery.photo(4, Gallery.sight("Anak kecil" to 0.9f, "Kucing" to 0.9f)),
            Gallery.photo(5, Gallery.sight("Anak kucing" to 0.9f)),
        )
        assertEquals("a sky, and blue", listOf(1L, 3L), search.sure("langit biru", photos))
        assertEquals(listOf(5L), search.sure("anak kucing", photos))
        assertEquals("a child with a cat is only a guess", listOf(4L), search.maybe("anak kucing", photos))
    }

    @Test
    fun aWrongWordIsPutRightInItsPlace() {
        assertEquals("foto kucing di pantai", putRight("foto  Kucimg, di pantai", UnknownWord("kucimg", "kucing")))
        assertEquals("nobody knows what is meant", "foto xyzzy", putRight("foto xyzzy", UnknownWord("xyzzy", null)))
    }

    @Test
    fun everydaySentencesAreUnderstood() {
        val sentence = search.read("foto kucing saya yg sedang di atas sofa bersama anjing", Gallery.today)
        assertTrue(sentence.unknown.isEmpty())
        val photos = listOf(Gallery.of(1, "Kucing" to 0.9f, "Sofa" to 0.9f, "Anjing" to 0.8f), Gallery.of(2, "Kucing" to 0.9f, "Sofa" to 0.9f), Gallery.of(3, "Foto dari atas" to 0.9f, "Kucing" to 0.9f))
        assertEquals(listOf(1L), search.find(sentence, photos).sure)
        assertEquals("words of a name still count together", listOf(3L), search.sure("kucing dari atas", photos))
        assertEquals(listOf(1L), search.sure("orang dari belakang", listOf(Gallery.of(1, "Orang dari belakang" to 0.9f))))
    }

    @Test
    fun photosNobodyHasLookedAtYet_areFoundByWhatTheirFileSays() {
        val photos = listOf(Gallery.photo(1, sight = null, look = Gallery.look(camera = "Canon AE-1")), Searched(2, false, Gallery.today.atTime(9, 0), null))
        assertEquals(listOf(1L), search.sure("canon", photos))
        assertEquals(listOf(1L, 2L), search.sure("hari ini", photos))
        assertEquals(listOf(1L, 2L), search.sure("foto", photos))
        assertEquals(0, search.find(search.read("kucing", Gallery.today), photos).size)
        assertEquals("nobody knows whether there is no cat", 0, search.find(search.read("tanpa kucing", Gallery.today), photos).size)
    }

    @Test
    fun aWordThatIsStillBeingWrittenFindsWhatBeginsWithIt() {
        assertEquals(listOf(1L, 4L), search.sure("kuc", pets))
        assertEquals("two letters say too little, and are not wrong", emptyList<UnknownWord>(), search.read("ku", Gallery.today).unknown)
        assertTrue("it may still become the end of the week", search.read("akhi", Gallery.today).unknown.isEmpty())
        assertEquals("after a space it is finished", listOf("akhi"), search.read("akhi ", Gallery.today).unknown.map { it.word })
    }

    @Test
    fun wordsNobodyKnowsAreNamed_withWhatIsPerhapsMeant() {
        val question = search.read("kuicng di sofa ", Gallery.today)
        assertEquals(listOf(UnknownWord("kuicng", "kucing")), question.unknown)
        assertEquals("the rest still counts", listOf(1L), search.find(question, pets).sure)
        assertEquals(listOf(UnknownWord("xyzzy", null)), search.read("xyzzy ", Gallery.today).unknown)
        assertEquals("a slip is only a question, never an answer", 0, search.find(search.read("kuicng", Gallery.today), pets).size)
        assertEquals("canon", search.read("cannon ", Gallery.today).unknown.single().meant)
    }

    @Test
    fun whatTheUserHasTaughtCounts() {
        val belang = OwnThing("1", "Si Belang", instead = listOf("Harimau"), direction = Readings.pointing(1))
        val search = Gallery.search(emptyList(), belang)
        val photos = listOf(
            Gallery.photo(1, Gallery.sight("Harimau" to 0.8f, direction = Readings.pointing(1))),
            Gallery.photo(2, Gallery.sight("Harimau" to 0.8f, direction = Readings.pointing(2))),
        )
        assertEquals(listOf(1L), search.sure("si belang", photos))
        assertEquals(listOf(1L), search.sure("belang", photos))
        assertEquals("it was wrong there, and there only", listOf(2L), search.sure("harimau", photos))
        val kitten = Gallery.search(emptyList(), OwnThing("2", "Anak kucing", instead = emptyList(), direction = Readings.pointing(2)))
        assertEquals("a word the recognition knows brings its broader ones along", listOf(2L), kitten.sure("kucing", photos))
    }

    @Test
    fun similarPhotosPointTheSameWay() {
        fun toward(id: Long, like: Float) = Gallery.photo(id, Gallery.sight(direction = Readings.pointing(id.toInt(), like)))
        val photos = listOf(toward(1, 0.05f), toward(2, 0.25f), toward(3, 0.6f), toward(4, 0.9f), Gallery.photo(5, sight = null), Gallery.photo(6, Gallery.sight(direction = Readings.pointing(0))))
        val found = search.similar(photos.last().note!!, photos)
        assertEquals("the most alike first, and not the photo itself", listOf(4L, 3L), found.sure)
        assertEquals(listOf(2L), found.maybe)
        assertEquals("the main thing of a picture counts as well", listOf(7L), search.similar(photos.last().note!!, listOf(Gallery.photo(7, Gallery.sight(direction = Readings.pointing(8), near = Readings.pointing(0))))).sure)
        assertEquals(0, search.similar(photos[4].note!!, photos).size)
    }

    @Test
    fun theWordsTheAppShowsLeadToWhatTheyName() {
        val vocabulary = Readings.vocabulary
        for ((place, thing) in vocabulary.things.withIndex()) {
            val photo = Gallery.of(1, thing.word to 1f)
            assertEquals(thing.word, listOf(1L), search.sure(thing.word + " ", listOf(photo)))
            assertTrue(place >= 0)
        }
        for (area in vocabulary.areas) assertEquals(area.word, listOf(1L), search.sure(area.word + " ", listOf(Gallery.photo(1, Gallery.sight(areas = { _, _ -> area.word })))))
        for (camera in appCatalog.cameras) assertEquals(camera.displayName, listOf(1L), search.sure("kamera " + camera.displayName, listOf(Gallery.photo(1, look = Gallery.look(camera = camera.displayName)))))
        for (film in appCatalog.films) assertEquals(film.displayName, listOf(1L), search.sure("film " + film.displayName, listOf(Gallery.photo(1, look = Gallery.look(film = film.displayName)))))
        for (lens in appCatalog.lenses) assertEquals(lens.displayName, listOf(1L), search.sure("lensa " + lens.displayName, listOf(Gallery.photo(1, look = Gallery.look(lens = lens.displayName)))))
        for (combo in appCatalog.combos) assertEquals(combo.displayName, listOf(1L), search.sure("paket " + combo.displayName, listOf(Gallery.photo(1, look = combo.look))))
        for (colour in ColourName.entries) assertEquals(colour.label, listOf(1L), search.sure("warna " + colour.label, listOf(Gallery.photo(1, Gallery.sight(colours = mapOf(colour to 0.6f))))))
    }
}
