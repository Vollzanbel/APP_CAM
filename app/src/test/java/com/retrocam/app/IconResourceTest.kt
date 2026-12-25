package com.retrocam.app

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Android refuses a vector with an empty path and shows its own robot icon instead of the app icon.
 * The build does not notice, so the files are checked here.
 */
class IconResourceTest {

    private val drawables = File("src/main/res/drawable").listFiles().orEmpty().filter { it.extension == "xml" }

    @Test
    fun everyVectorPathHasSomethingToDraw() {
        assertTrue(drawables.isNotEmpty())
        for (file in drawables) {
            val paths = Regex("android:pathData=\"([^\"]*)\"").findAll(file.readText()).map { it.groupValues[1] }.toList()
            assertTrue("${file.name} draws nothing", paths.isNotEmpty())
            for (path in paths) assertTrue("${file.name}: bad path '$path'", VALID_PATH.matches(path))
        }
    }

    @Test
    fun launcherIconPointsToExistingDrawables() {
        for (name in listOf("ic_launcher", "ic_launcher_round")) {
            val icon = File("src/main/res/mipmap-anydpi-v26/$name.xml").readText()
            val used = Regex("@drawable/(\\w+)").findAll(icon).map { it.groupValues[1] }.toList()
            assertTrue(used.size >= 2)
            for (drawable in used) assertTrue("$name needs $drawable", drawables.any { it.nameWithoutExtension == drawable })
        }
    }

    private companion object {
        /** Starts with a move and draws at least one line after it. */
        val VALID_PATH = Regex("M[-\\d.]+,[-\\d.]+[a-zA-Z][-\\d.,a-zA-Z ]+")
    }
}
