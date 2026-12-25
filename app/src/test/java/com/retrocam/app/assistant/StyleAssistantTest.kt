package com.retrocam.app.assistant

import com.retrocam.app.recipe.ComboCatalog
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
