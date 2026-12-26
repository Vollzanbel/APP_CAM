package com.retrocam.app.assistant

import com.retrocam.app.recipe.ComboCatalog
import com.retrocam.app.recipe.ComboGroup
import com.retrocam.app.recipe.ComboSpec
import com.retrocam.app.recipe.RecipeCatalogLoader
import com.retrocam.app.recipe.StyleGoal
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StyleAssistantTest {

    private val combos: List<ComboSpec> = run {
        val assets = listOf(File("src/main/assets"), File("app/src/main/assets")).first { it.isDirectory }
        fun raw(folder: String): Map<String, String> = File(assets, folder).listFiles().orEmpty()
            .filter { it.extension == "json" }
            .associate { "$folder/${it.name}" to it.readText() }
        RecipeCatalogLoader.loadFromRaw(
            raw("cameras"), raw("lenses"), raw("films"), raw("archetypes"),
            combosRaw = File(assets, ComboCatalog.PATH).readText(),
        ).combos
    }
    private val face = FaceBox(0.4f, 0.3f, 0.6f, 0.55f)

    private fun stats(
        brightness: Float = 0.5f,
        warmth: Float = 0.02f,
        color: Float = 0.2f,
        green: Float = 0.05f,
        blue: Float = 0.05f,
        black: Float = 0f,
        white: Float = 0f,
        contrast: Float = 0.2f,
        skin: SkinTone? = null,
    ) = PhotoStats(brightness, black, white, contrast, warmth, color, green, blue, skin)

    /** Every look keeps the scene as it is, so only purpose and light decide. */
    private fun best(scene: SceneReading, goal: StyleGoal? = null): ComboSpec =
        StyleAssistant.rank(scene, goal, combos.map { it to scene.stats }).first().combo

    @Test
    fun stats_measureLightAndColour() {
        val red = 0xFFFF0000.toInt()
        val gray = 0xFF808080.toInt()
        val half = PhotoStats.of(IntArray(100) { if (it < 50) red else gray }, 10, 10)
        assertEquals((0.299f + 0.502f) / 2f, half.brightness, 0.01f)
        assertEquals(0.5f, half.warmth, 0.01f)
        assertEquals(0.5f, half.colorfulness, 0.01f)
        assertNull(half.skin)

        val black = PhotoStats.of(IntArray(100) { 0xFF000000.toInt() }, 10, 10)
        assertEquals(1f, black.blackShare, 0f)
        assertTrue(black.isMonochrome)

        val leaves = PhotoStats.of(IntArray(100) { if (it < 70) 0xFF3C8C32.toInt() else 0xFF3C64DC.toInt() }, 10, 10)
        assertEquals(0.7f, leaves.greenShare, 0.01f)
        assertEquals(0.3f, leaves.blueShare, 0.01f)
    }

    @Test
    fun stats_readTheSkinInsideTheFaceOnly() {
        val pixels = IntArray(10_000) { 0xFF0000FF.toInt() }
        for (y in 30..55) for (x in 40..60) pixels[y * 100 + x] = 0xFFD9A07A.toInt()
        val skin = PhotoStats.of(pixels, 100, 100, listOf(face)).skin
        assertNotNull(skin)
        assertEquals(24f, skin!!.hue, 2f)
        assertEquals(0.44f, skin.saturation, 0.02f)
    }

    @Test
    fun automaticChoice_followsTheScene() {
        val portrait = SceneReading(stats(skin = SkinTone(22f, 0.35f, 0.5f)), listOf(face))
        assertEquals(StyleGoal.PORTRAIT, best(portrait).goals.first())
        val night = SceneReading(stats(brightness = 0.13f, black = 0.5f, warmth = 0.05f), emptyList())
        assertTrue(StyleGoal.NIGHT in best(night).goals)
        val beach = SceneReading(stats(brightness = 0.62f, warmth = -0.1f, blue = 0.6f, green = 0.1f), emptyList())
        assertEquals(StyleGoal.LANDSCAPE, best(beach).goals.first())
    }

    /** What is seen fills the picture, unless [covers] says otherwise. */
    private fun seen(vararg groups: Pair<String, Float>, covers: Map<String, Float> = groups.associate { (id, _) -> (if (id == "toy") "tool" else id) to 0.8f / groups.size }) =
        Readings.kinds(*groups, covers = covers)

    @Test
    fun recognisedSubject_beatsTheColours() {
        // A blue and green background used to turn every figure into a landscape.
        val colours = stats(blue = 0.5f, green = 0.3f)
        val guess = { reading: PictureReading?, faces: List<FaceBox> -> StyleAssistant.mainGoal(SceneReading(colours, faces, reading), null) }
        assertEquals(StyleGoal.LANDSCAPE, guess(null, emptyList()))
        assertEquals(StyleGoal.OBJECT, guess(seen("toy" to 0.85f), emptyList()))
        assertEquals("a figure has a face too", StyleGoal.OBJECT, guess(seen("toy" to 0.85f), listOf(face)))
        assertEquals(StyleGoal.PORTRAIT, guess(seen("person" to 0.8f, "toy" to 0.5f), listOf(face)))
        assertEquals(StyleGoal.INDOOR, guess(seen("room" to 0.8f, "furniture" to 0.7f), emptyList()))
        assertEquals(StyleGoal.FOOD, guess(seen("food" to 0.9f), emptyList()))
        assertEquals(StyleGoal.LANDSCAPE, guess(seen("water" to 0.7f), emptyList()))
        assertEquals(StyleGoal.STREET, guess(seen("building" to 0.8f), emptyList()))
    }

    @Test
    fun whatFillsThePicture_countsMoreThanWhatLiesBehindIt() {
        val guess = { reading: PictureReading -> StyleAssistant.mainGoal(SceneReading(stats(), emptyList(), reading), null) }
        val cat = arrayOf("animal" to 0.95f, "room" to 0.95f, "furniture" to 0.9f)
        assertEquals("a cat on a sofa", StyleGoal.OBJECT, guess(seen(*cat, covers = mapOf("animal" to 0.4f, "furniture" to 0.4f, "surface" to 0.2f))))
        assertEquals("a room with a cat somewhere", StyleGoal.INDOOR, guess(seen(*cat, covers = mapOf("animal" to 0.03f, "furniture" to 0.4f, "surface" to 0.5f))))
        val hiker = arrayOf("person" to 0.95f, "nature" to 0.95f)
        assertEquals("somebody far away in the mountains", StyleGoal.LANDSCAPE, guess(seen(*hiker, covers = mapOf("person" to 0.03f, "nature" to 0.6f, "sky" to 0.3f))))
        assertEquals("somebody in front of the mountains", StyleGoal.PORTRAIT, guess(seen(*hiker, covers = mapOf("person" to 0.35f, "nature" to 0.4f, "sky" to 0.2f))))
    }

    @Test
    fun figureInADimRoom_isStillAnObject() {
        val dim = SceneReading(stats(brightness = 0.2f, skin = null), emptyList(), seen("toy" to 0.8f, "furniture" to 0.6f))
        assertEquals(StyleGoal.OBJECT, StyleAssistant.mainGoal(dim, null))
        assertTrue(StyleAssistant.advise(dim, null).any { it.topic == AdviceTopic.FOCUS && "figur" in it.text })
    }

    @Test
    fun unreadablePicture_fallsBackToLightAndColour() {
        val beach = stats(brightness = 0.62f, warmth = -0.1f, blue = 0.6f, green = 0.1f)
        assertEquals(StyleGoal.LANDSCAPE, StyleAssistant.mainGoal(SceneReading(beach, emptyList(), seen(covers = emptyMap())), null))
        assertTrue("tidak bisa dikenali" in SceneReading(beach, emptyList()).content)
        assertEquals("Mainan & figur (yakin 80%)", SceneReading(beach, emptyList(), seen("toy" to 0.8f)).content)
    }

    @Test
    fun promisingLooks_areTheOnesThatWinLater() {
        val scenes = listOf(
            SceneReading(stats(), emptyList(), seen("toy" to 0.8f)),
            SceneReading(stats(brightness = 0.6f, blue = 0.4f), emptyList(), seen("water" to 0.8f)),
            SceneReading(stats(brightness = 0.12f), emptyList(), seen("event" to 0.8f)),
        )
        for (scene in scenes) for (goal in listOf(null) + StyleGoal.entries) {
            val order = StyleAssistant.promising(scene, goal, combos)
            assertEquals(combos.toSet(), order.toSet())
            assertTrue("$goal", best(scene, goal) in order.take(3))
        }
    }

    /** A picture full of one thing, read the way the app reads it. */
    private fun pictureOf(word: String, group: String, area: String, light: Float = 0.5f): SceneReading {
        val reading = PictureReader(Readings.vocabulary).read(Readings.of(word to 0.95f, groups = mapOf(group to 0.95f), areas = { x, y -> if (x in 3..10 && y in 3..11) area else "Tembok" }))
        return SceneReading(stats(brightness = light), emptyList(), reading)
    }

    @Test
    fun looksMadeForWhatIsInThePicture_goFirst() {
        for ((word, scene, group) in listOf(
            Triple("Kucing", pictureOf("Kucing", "animal", "Hewan"), ComboGroup.ANIMALS),
            Triple("Kopi", pictureOf("Kopi", "food", "Makanan"), ComboGroup.FOOD),
            Triple("Figur", pictureOf("Figur", "toy", "Benda"), ComboGroup.OBJECTS),
            Triple("Bunga", pictureOf("Bunga", "plant", "Tanaman", light = 0.55f), ComboGroup.NATURE),
        )) {
            val best = StyleAssistant.rank(scene, null, combos.map { it to scene.stats }).first()
            assertEquals("$word: ${best.combo.displayName}", group, best.combo.group)
            assertTrue("$word: ${best.combo.subjects}", word in best.combo.subjects)
            assertEquals("dibuat untuk ${word.lowercase()}", best.reasons.first())
            assertEquals(best.combo, StyleAssistant.promising(scene, null, combos).first())
        }
    }

    @Test
    fun broaderWord_helpsWhenTheExactOneIsOnNoList() {
        val listed = combos.flatMap { it.subjects }.toSet()
        val vocabulary = Readings.vocabulary
        val animals = vocabulary.groupOf("animal")
        // Nobody made a package for exactly this animal, but there are some for animals in general.
        val rare = vocabulary.things.indices.first { place -> vocabulary.things[place].group == animals && vocabulary.things[place].word !in listed && vocabulary.above[place].any { vocabulary.things[it].word in listed } }
        val scene = pictureOf(vocabulary.things[rare].word, "animal", "Hewan")
        val best = best(scene)
        assertTrue("${vocabulary.things[rare].word}: ${best.displayName}", best.subjects.any { it in scene.reading!!.words })
    }

    @Test
    fun chosenPurpose_winsOverTheThingsInThePicture() {
        val cat = pictureOf("Kucing", "animal", "Hewan")
        for (goal in StyleGoal.entries) assertTrue(goal.name, goal in best(cat, goal).goals)
    }

    @Test
    fun shortList_isVariedAndStartsWithTheBest() {
        for (scene in listOf(pictureOf("Kucing", "animal", "Hewan"), SceneReading(stats(brightness = 0.12f), emptyList()), SceneReading(stats(), listOf(face)))) {
            val order = StyleAssistant.promising(scene, null, combos)
            val short = StyleAssistant.shortlist(scene, null, combos)
            assertEquals(StyleAssistant.LOOKS, short.toSet().size)
            assertEquals(order.first(), short.first())
            assertTrue(short.groupingBy { it.filmId }.eachCount().values.all { it <= 2 })
            assertEquals("a longer list only adds to it", short, StyleAssistant.shortlist(scene, null, combos, 40).take(StyleAssistant.LOOKS))
            assertEquals(combos.toSet(), StyleAssistant.shortlist(scene, null, combos, combos.size).toSet())
        }
    }

    @Test
    fun chosenPurpose_winsOverTheGuess() {
        val scene = SceneReading(stats(brightness = 0.55f, blue = 0.5f), emptyList())
        for (goal in StyleGoal.entries) assertTrue(goal.name, goal in best(scene, goal).goals)
    }

    @Test
    fun ruinedPicture_losesAgainstTheSamePurpose() {
        val scene = SceneReading(stats(), emptyList())
        val street = combos.filter { StyleGoal.STREET in it.goals }
        val victim = StyleAssistant.rank(scene, StyleGoal.STREET, street.map { it to scene.stats }).first().combo
        val results = street.map { it to if (it == victim) stats(brightness = 0.2f, black = 0.45f) else scene.stats }
        val ranked = StyleAssistant.rank(scene, StyleGoal.STREET, results)
        assertTrue(ranked.first().combo != victim)
        assertEquals("sebagian bayangan jadi pekat", ranked.first { it.combo == victim }.caution)
    }

    @Test
    fun facesAvoidLooksThatDoNotSuitSkin() {
        val scene = SceneReading(stats(skin = SkinTone(22f, 0.35f, 0.5f)), listOf(face))
        val ranked = StyleAssistant.rank(scene, null, combos.map { it to scene.stats })
        assertFalse(ranked.take(5).any { it.combo.avoidFaces })
        val green = scene.stats.copy(skin = SkinTone(110f, 0.4f, 0.5f))
        val portrait = combos.first { it.id == "potret_lembut" }
        val wrongSkin = StyleAssistant.rank(scene, null, listOf(portrait to green)).single()
        assertEquals("warna kulit bisa bergeser", wrongSkin.caution)
    }

    @Test
    fun ranking_keepsEveryLookOnceAndNamesOneBest() {
        val scene = SceneReading(stats(), emptyList())
        val ranked = StyleAssistant.rank(scene, null, combos.map { it to scene.stats })
        assertEquals(combos.map { it.id }.toSet(), ranked.map { it.combo.id }.toSet())
        assertEquals(1, ranked.count { it.fit == StyleFit.BEST })
        assertEquals(ranked.map { it.score }.sortedDescending(), ranked.map { it.score })
        assertTrue(ranked.all { it.reasons.size <= 3 })
    }

    @Test
    fun advice_matchesTheConditionAndStaysShort() {
        val dark = SceneReading(stats(brightness = 0.12f, skin = SkinTone(20f, 0.4f, 0.1f)), listOf(face))
        val topics = StyleAssistant.advise(dark, null).map { it.topic }
        assertEquals(AdviceTopic.FLASH, topics.first())
        assertTrue(AdviceTopic.PRO in topics)
        val bright = SceneReading(stats(brightness = 0.8f, white = 0.2f), emptyList())
        assertTrue(StyleAssistant.advise(bright, null).any { it.topic == AdviceTopic.BRIGHTNESS })
        for (scene in listOf(dark, bright)) for (goal in listOf(null) + StyleGoal.entries) {
            val advice = StyleAssistant.advise(scene, goal)
            assertTrue(advice.size in 1..4 && advice.map { it.topic }.toSet().size == advice.size)
        }
    }

    @Test
    fun everyPurposeHasAtLeastTwoLooks() {
        for (goal in StyleGoal.entries) assertTrue(goal.name, combos.count { goal in it.goals } >= 2)
    }
}
