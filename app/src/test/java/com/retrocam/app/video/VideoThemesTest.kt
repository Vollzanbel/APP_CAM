package com.retrocam.app.video

import com.retrocam.app.recipe.ColorGrade
import com.retrocam.app.recipe.RecipeCatalog
import com.retrocam.app.recipe.RecipeCatalogLoader
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoThemesTest {

    private val assets = listOf(File("src/main/assets"), File("app/src/main/assets")).first { it.isDirectory }
    private val shipped = File(assets, VideoThemes.PATH).readText()
    private val catalog: RecipeCatalog by lazy {
        fun raw(folder: String) = File(assets, folder).listFiles().orEmpty().filter { it.extension == "json" }.associate { "$folder/${it.name}" to it.readText() }
        RecipeCatalogLoader.loadFromRaw(raw("cameras"), raw("lenses"), raw("films"), raw("archetypes"), combosRaw = """{"schemaVersion":2,"combos":[]}""")
    }
    private val everything = VideoAbilities(
        fastest = VideoSize.entries.associateWith { 60 },
        ownPace = true,
        fast = mapOf(VideoSize.FULL_HD to setOf(120, 240)),
        steady = true,
    )

    private fun load(raw: String): Pair<List<VideoTheme>, List<String>> {
        val problems = ArrayList<String>()
        val themes = VideoThemes.parse(raw, catalog.cameras.map { it.id }.toSet(), catalog.lenses.map { it.id }.toSet(), catalog.films.map { it.id }.toSet()) { problems += it }
        return themes to problems
    }

    @Test
    fun `every shipped theme loads and is different`() {
        val (themes, problems) = load(shipped)
        assertTrue(problems.toString(), problems.isEmpty())
        assertEquals(COUNT, themes.size)
        assertEquals(COUNT, themes.map { it.displayName }.toSet().size)
        assertEquals("two themes with the same settings", COUNT, themes.map { listOf(it.look, it.grade, it.rate, it.shape, it.bars, it.speed, it.angle) }.toSet().size)
        assertEquals("every group has something", ThemeGroup.entries.toSet(), themes.map { it.group }.toSet())
    }

    @Test
    fun `the texts are short and professional`() {
        for (theme in load(shipped).first) {
            assertTrue(theme.id, theme.displayName.length <= 18)
            assertTrue("${theme.id}: ${theme.suitedFor.length}", theme.suitedFor.length <= 60)
            assertTrue("${theme.id}: ${theme.tip.length}", theme.tip.length <= 130 && theme.tip.endsWith("."))
            val text = "${theme.displayName} ${theme.suitedFor} ${theme.tip}".lowercase()
            for (word in listOf("mainan", "lofi", "lo-fi", "murahan", "simulasi")) assertFalse(theme.id, word in text)
        }
    }

    @Test
    fun `a chosen theme stays chosen until something of it changes`() {
        for (theme in load(shipped).first) for (abilities in listOf(everything, VideoAbilities())) {
            val setup = VideoSetup(theme.order(VideoOrder(), abilities), angle = theme.angle)
            fun VideoSetup.isTheme(grade: ColorGrade = theme.grade) = theme.isChosen(theme.look, grade, this, abilities)
            assertTrue("${theme.id} $abilities", setup.isTheme())
            assertTrue("the quality is a matter of taste", setup.copy(order = setup.order.copy(quality = VideoQuality.HIGH)).isTheme())
            assertFalse(setup.copy(order = setup.order.copy(bars = !theme.bars)).isTheme())
            assertFalse(setup.isTheme(theme.grade.copy(temperature = theme.grade.temperature + 0.2f)))
            assertFalse(theme.isChosen(null, theme.grade, setup, abilities))
        }
    }

    @Test
    fun `a broken theme is left out and reported`() {
        val (themes, problems) = load(shipped.replaceFirst("\"rate\": 24", "\"rate\": 23"))
        assertEquals(COUNT - 1, themes.size)
        assertEquals(1, problems.size)
        assertEquals(emptyList<VideoTheme>() to 1, load("{ rusak").let { it.first to it.second.size })
        assertEquals(emptyList<VideoTheme>() to 1, load("""{"schemaVersion":9,"themes":[]}""").let { it.first to it.second.size })
    }

    private companion object {
        const val COUNT = 32
    }
}
