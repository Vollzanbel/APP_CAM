package com.retrocam.app.assistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PictureReadingTest {

    private val reader = PictureReader(Readings.vocabulary)

    /** A cat in the middle of a wall. */
    private fun cat(x: Int, y: Int) = if (x in 5..8 && y in 4..9) "Hewan" else "Tembok"

    @Test
    fun narrowWordsReplaceBroadOnes_whenTheyAreAboutAsSure() {
        val reading = reader.read(Readings.of("Kucing persia" to 0.7f, "Kucing" to 0.9f, "Sofa" to 0.8f, areas = ::cat))
        assertEquals(listOf("Kucing persia", "Sofa"), reading.things.map { it.word })
        val unsure = Readings.of("Kucing persia" to 0.62f, "Kucing" to 0.9f, "Sofa" to 0.55f, areas = ::cat)
        assertEquals("the broad word is far surer", listOf("Kucing", "Kucing persia", "Sofa"), reader.read(unsure).things.map { it.word })
        assertEquals("and does not jump back and forth", listOf("Kucing persia", "Sofa"), reader.read(unsure, shown = setOf("Kucing persia")).things.map { it.word })
        assertEquals("a far surer word goes first anyway", listOf("Sofa", "Kucing persia"), reader.read(Readings.of("Kucing persia" to 0.52f, "Kucing" to 0.6f, "Sofa" to 0.99f, areas = ::cat)).things.map { it.word })
        assertEquals("the main thing goes first when it is about as sure", listOf("Kucing persia", "Sofa"), reader.read(Readings.of("Kucing persia" to 0.75f, "Sofa" to 0.8f, areas = ::cat)).things.map { it.word })
        assertEquals("the kind is as sure as its clearest thing", 0.9f, reading.kinds.first { it.group.id == "animal" }.sure, 1e-6f)
        assertEquals("Hewan", reading.groups.first().group.name)
    }

    @Test
    fun tellingWords_goBeforeWhatIsEverywhere() {
        val castle = reader.read(Readings.of("Pohon" to 0.99f, "Langit" to 0.99f, "Rumput" to 0.95f, "Kastel" to 0.9f, areas = { _, y -> if (y < 5) "Langit" else if (y < 9) "Bangunan" else "Tanaman" }))
        assertEquals("Kastel", castle.headline.word)
        assertEquals(90, castle.headline.percent)
        val park = reader.read(Readings.of("Pohon" to 0.99f, "Kastel" to 0.55f))
        assertEquals("a guess does not push a certain word aside", "Pohon", park.headline.word)
        val telling = Readings.vocabulary.telling
        assertTrue(telling[Readings.placeOf("Kastel")] > telling[Readings.placeOf("Pohon")])
        assertTrue(telling.all { it in 0f..0.25f })
    }

    @Test
    fun unclearPictures_stillGetAnAnswer() {
        val kind = reader.read(Readings.of("Gelas" to 0.3f, "Botol" to 0.25f, "Vas bunga" to 0.05f, groups = mapOf("tool" to 0.8f)))
        assertTrue(kind.things.isEmpty())
        assertEquals(listOf("Gelas", "Botol"), kind.maybe.map { it.word })
        assertEquals(Readings.vocabulary.groups.first { it.id == "tool" }.name, kind.headline.word)

        val thing = reader.read(Readings.of("Gelas" to 0.3f, areas = { x, y -> if (x in 4..9 && y in 4..9) "Benda" else "Lantai" }))
        assertEquals("an unknown thing is a thing", "Benda", thing.headline.word)
        assertEquals(90, thing.headline.percent)
        assertTrue(thing.isKnown)

        val wall = reader.read(Readings.of())
        assertEquals("Tembok", wall.headline.word)
        val nothing = reader.read(Readings.of("Gelas" to 0.3f, sure = 0.2f))
        assertFalse(nothing.isKnown)
        assertEquals(PictureReading.UNKNOWN, nothing.headline.word)
        assertEquals(70, nothing.headline.percent)
    }

    @Test
    fun secondLook_addsThingsButNoLandscapes() {
        val whole = Readings.of("Pantai" to 0.8f, areas = ::cat)
        val near = Readings.of("Kucing oranye" to 0.9f, "Gurun" to 0.9f)
        val reading = reader.read(whole, near = near)
        assertEquals(setOf("Pantai", "Kucing oranye"), reading.things.map { it.word }.toSet())
        assertEquals("a part tells a little less", 85, reading.things.first { it.word == "Kucing oranye" }.percent)
        assertEquals("Kucing oranye", reading.main?.thing?.word)
        assertEquals(24f / 196f, reading.main!!.share, 1e-4f)
    }

    @Test
    fun noWordIsMuchSurerThanItsWholeKindOfSubject() {
        // "Crane" is a bird and a machine. No animal in the picture means that it is the machine.
        val harbour = Readings.of("Bangau" to 0.89f, "Pelabuhan" to 0.76f, groups = mapOf("animal" to 0.11f))
        val reading = reader.read(harbour)
        assertEquals(listOf("Pelabuhan"), reading.things.map { it.word })
        assertEquals("it is still possible", listOf("Bangau"), reading.maybe.map { it.word })
        assertTrue("and no animal is announced", reading.groups.none { it.group.id == "animal" })
        assertEquals(0.353f, reader.chances(harbour, null).first[Readings.placeOf("Bangau")], 1e-3f)

        val lake = Readings.of("Bangau" to 0.89f, groups = mapOf("animal" to 0.35f))
        assertEquals("a small bird is enough for its word", 0.89f, reader.read(lake).things.single { it.word == "Bangau" }.confidence, 1e-6f)
        val near = Readings.of("Bangau" to 0.8f, groups = mapOf("animal" to 0.7f))
        assertEquals("so is the closer look", 0.89f, reader.read(harbour, near = near).things.first { it.word == "Bangau" }.confidence, 1e-6f)

        val map = AreaMap(Readings.vocabulary, Readings.of(areas = ::cat).areas)
        val part = reader.readPart(harbour, map.partAt(0.05f, 0.05f), map, 0.05f, 0.05f)
        assertEquals("a part that is asked for follows the same rule", "Pelabuhan", part.headline.word)
    }

    @Test
    fun wordsThatWereShown_stayALittleLonger() {
        val weak = Readings.of("Kucing" to 0.45f)
        assertTrue(reader.read(weak).things.isEmpty())
        assertEquals(listOf("Kucing"), reader.read(weak, shown = setOf("Kucing")).things.map { it.word })
        assertTrue(reader.read(Readings.of("Kucing" to 0.35f), shown = setOf("Kucing")).things.isEmpty())
    }

    @Test
    fun kindsOfPhotosAreKeptApart() {
        val reading = reader.read(Readings.of("Jarak dekat" to 0.9f, "Bunga" to 0.8f))
        assertEquals(listOf("Bunga"), reading.things.map { it.word })
        assertEquals(listOf("Jarak dekat"), reading.manner.map { it.word })
        assertTrue(reading.groups.none { it.group.id == "shot" })
    }

    @Test
    fun everyWordForThePictureCounts_theBroadOnesLess() {
        val words = reader.read(Readings.of("Kucing persia" to 0.9f, "Sofa" to 0.8f, "Jarak dekat" to 0.9f, areas = ::cat)).words
        assertEquals(0.9f, words.getValue("Kucing persia"), 1e-4f)
        assertEquals("one step broader", 0.9f * 0.75f, words.getValue("Kucing"), 1e-4f)
        assertEquals("two steps broader", 0.9f * 0.75f * 0.75f, words.getValue("Hewan"), 1e-4f)
        assertEquals("what is said second counts less", 0.8f * 0.88f, words.getValue("Sofa"), 1e-4f)
        assertEquals("and so does the way the photo is taken", 0.9f * 0.8f, words.getValue("Jarak dekat"), 1e-4f)
        assertFalse("Anjing" in words)
        assertTrue("nothing is clear, so nothing is claimed", reader.read(Readings.of("Gelas" to 0.3f)).words.isEmpty())
    }

    @Test
    fun areas_addUpToTheWholePicture() {
        val map = AreaMap(Readings.vocabulary, Readings.of(sure = 1f, areas = { _, y -> if (y < 7) "Langit" else if (y < 11) "Air" else "Tanah & batu" }).areas)
        assertEquals(listOf("Langit", "Air", "Tanah & batu"), map.shares.map { it.word })
        assertEquals(listOf(50, 29, 21), map.shares.map { it.percent })
        assertNull("scenery has no main thing", map.main)
        assertEquals("Air", Readings.vocabulary.areas[map.at(0.5f, 0.6f).first].word)
    }

    @Test
    fun mainThing_isTheOneInTheMiddle() {
        // A person at the edge, a cat of the same size in the middle, and one single square that is noise.
        val map = AreaMap(Readings.vocabulary, Readings.of(areas = { x, y -> if (x in 5..8 && y in 5..8) "Hewan" else if (x < 3 && y < 5) "Orang" else if (x == 12 && y == 12) "Makanan" else "Rumput" }).areas)
        val main = map.main
        assertNotNull(main)
        assertEquals("Hewan", Readings.vocabulary.areas[main!!.area].word)
        assertTrue(main.part.contains(0.5f, 0.5f) && !main.part.contains(0.1f, 0.1f))
        assertTrue(main.part.width >= 0.28f && main.part.isWorthACloserLook)

        val spot = map.partAt(0.1f, 0.1f)
        assertTrue("the part follows the thing that was touched", spot.contains(0.1f, 0.1f) && spot.right < 0.5f)
        val grass = map.partAt(0.9f, 0.6f)
        assertEquals("on a wide area only the surroundings count", 0.4f, grass.width, 1e-4f)
        assertTrue(grass.right <= 1f && grass.contains(0.9f, 0.6f))
    }

    @Test
    fun whatLiesBelowTheMainThing_staysBackground() {
        // A cat on a sofa that takes half of the picture, with a plant beside it.
        val map = AreaMap(Readings.vocabulary, Readings.of(areas = { x, y -> if (x in 6..9 && y in 4..7) "Hewan" else if (y in 5..11) "Perabot" else if (x > 10) "Tanaman" else "Tembok" }).areas)
        assertEquals("Hewan", Readings.vocabulary.areas[map.main!!.area].word)
        val sofa = AreaMap(Readings.vocabulary, Readings.of(areas = { _, y -> if (y in 5..11) "Perabot" else "Tembok" }).areas)
        assertEquals("alone it is what the picture is about", "Perabot", Readings.vocabulary.areas[sofa.main!!.area].word)
    }

    @Test
    fun askedPart_isNamedByItself() {
        val map = AreaMap(Readings.vocabulary, Readings.of(areas = ::cat).areas)
        val part = map.partAt(0.05f, 0.05f)
        val known = reader.readPart(Readings.of("Lukisan" to 0.8f), part, map, 0.05f, 0.05f)
        assertEquals("Lukisan", known.main?.thing?.word)
        val unknown = reader.readPart(Readings.of("Lukisan" to 0.3f), part, map, 0.05f, 0.05f)
        assertEquals("what cannot be named is at least the area it lies in", "Tembok", unknown.headline.word)
        assertEquals(listOf("Lukisan"), unknown.maybe.map { it.word })
    }

    @Test
    fun lessons_nameWhatLooksAlike() {
        val lesson = OwnThing("1", "Motor kesayangan", instead = listOf("Sepeda"), direction = Readings.pointing(0))
        val own = OwnThings(listOf(lesson))
        val alike = Readings.of("Sepeda" to 0.8f, "Jalan raya" to 0.7f, direction = Readings.pointing(1, like = 0.9f))
        val reading = reader.read(alike, own = own)
        assertEquals("the name of the user goes first and the wrong word is gone", listOf("Motor kesayangan", "Jalan raya"), reading.things.map { it.word })
        assertTrue(reading.things.first().own)
        val other = reader.read(Readings.of("Sepeda" to 0.8f, direction = Readings.pointing(1, like = 0.2f)), own = own)
        assertEquals(listOf("Sepeda"), other.things.map { it.word })
    }

    @Test
    fun lessonWithAKnownWord_countsForItsKind() {
        val own = OwnThings(listOf(OwnThing("1", "Kucing", instead = listOf("Anjing"), direction = Readings.pointing(0))))
        val reading = reader.read(Readings.of("Anjing" to 0.9f, "Kucing" to 0.2f), own = own)
        assertEquals("each word once", listOf("Kucing"), reading.things.map { it.word })
        assertTrue(reading.kinds.first { it.group.id == "animal" }.sure > 0.9f)
    }

    @Test
    fun onlyRealMistakesAreHeldAgainstAWord() {
        val reading = reader.read(Readings.of("Kucing" to 0.9f))
        assertEquals(listOf("Kucing"), reader.wrongFor("Anjing", reading))
        assertEquals("narrower is not wrong", emptyList<String>(), reader.wrongFor("kucing persia", reading))
        assertEquals("broader is not wrong", emptyList<String>(), reader.wrongFor("Hewan", reading))
        assertEquals(listOf("Kucing"), reader.wrongFor("Boneka saya", reading))
        assertEquals(emptyList<String>(), reader.wrongFor("Anjing", null))
    }

    @Test
    fun directions_surviveBeingPacked() {
        val direction = FloatArray(1024) { kotlin.math.sin(it * 0.7f) }.let { raw -> val length = kotlin.math.sqrt(raw.sumOf { (it * it).toDouble() }).toFloat(); FloatArray(raw.size) { raw[it] / length } }
        val again = OwnThings.unpack(OwnThings.pack(direction))
        assertEquals(1f, Readings.of(direction = direction).likeness(again), 1e-3f)
    }

    @Test
    fun toFindAPictureAgain_broadWordsAndKindsCountAsMuchAsTheNarrowOne() {
        val (things, groups) = reader.chances(Readings.of("Kucing persia" to 0.9f, "Pantai" to 0.6f), Readings.of("Sofa" to 0.8f, "Gurun" to 0.9f))
        for (word in listOf("Kucing persia", "Kucing", "Hewan")) assertEquals(word, 0.9f, things[Readings.placeOf(word)], 1e-6f)
        assertEquals("the closer look counts a little less", 0.76f, things[Readings.placeOf("Sofa")], 1e-6f)
        assertEquals("and knows nothing about the surroundings", 0f, things[Readings.placeOf("Gurun")], 0f)
        assertEquals(0.9f, groups[Readings.vocabulary.groupOf("animal")], 1e-6f)
        assertEquals(0.6f, groups[Readings.vocabulary.groupOf("water")], 1e-6f)
    }

    @Test
    fun aPackedDirection_isComparedWithoutUnpackingIt() {
        val packed = OwnThings.pack(Readings.pointing(3, like = 0.6f))
        assertEquals(0.6f, OwnThings.likeness(packed, Readings.pointing(0)), 0.01f)
        assertEquals(1f, OwnThings.likeness(packed, OwnThings.unpack(packed)), 1e-4f)
        assertEquals(0f, OwnThings.likeness(ByteArray(4), FloatArray(4) { 1f }), 0f)
    }

    @Test
    fun steadyReading_doesNotFlicker_butFollowsANewScene() {
        val steady = SteadyReading()
        fun cat(chance: Float, direction: FloatArray) = steady.add(Readings.of("Kucing" to chance, direction = direction)).things[Readings.placeOf("Kucing")]
        assertEquals("the first picture counts in full", 0.9f, cat(0.9f, Readings.pointing(0)), 1e-6f)
        assertEquals("missing once is not gone", 0.405f, cat(0f, Readings.pointing(1, like = 0.95f)), 1e-3f)
        assertEquals("another scene counts at once", 0f, cat(0f, Readings.pointing(2)), 1e-6f)
    }

    @Test
    fun finder_saysWhatToDoNext() {
        val unknown = reader.read(Readings.of(sure = 0.2f))
        val cat = reader.read(Readings.of("Kucing" to 0.9f, areas = ::cat))
        assertEquals("Hewan. Tekan tombol AI untuk saran gaya, sentuh benda untuk bertanya.", com.retrocam.app.ui.finderHint(LiveReading(cat), failed = false, asking = false))
        assertTrue("Belum dikenal" in com.retrocam.app.ui.finderHint(LiveReading(unknown), failed = false, asking = false))
        assertTrue("sentuh" in com.retrocam.app.ui.finderHint(LiveReading(cat, spot = cat), failed = false, asking = false))
        assertTrue("tidak berjalan" in com.retrocam.app.ui.finderHint(null, failed = true, asking = false))
    }
}
