package com.retrocam.app.effects

import com.retrocam.app.recipe.RgbColor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.hypot

class SharpenFlareEffectTest {

    private val eps = 1e-5f
    private val gray = RgbColor(0.4f, 0.4f, 0.4f)

    /** Vertical edge at u = 0.5: dark on the left, bright on the right. */
    private val edge: (Float, Float) -> RgbColor = { u, _ ->
        if (u < 0.5f) RgbColor(0.3f, 0.3f, 0.3f) else RgbColor(0.6f, 0.6f, 0.6f)
    }

    /** Single strong light source near the top-left corner on a dark scene. */
    private val lampTopLeft: (Float, Float) -> RgbColor = { u, v ->
        if (hypot(u - 0.3f, v - 0.3f) < 0.05f) RgbColor(1f, 1f, 1f) else RgbColor(0.1f, 0.1f, 0.1f)
    }

    @Test
    fun sharpen_isZeroWhenDisabledOrOnFlatField() {
        for (quality in RenderQuality.values()) {
            assertEquals(0f, OpticsMath.sharpenDetail(0.5f, 0.5f, 0.75f, 0f, quality, edge), eps)
            assertEquals(0f, OpticsMath.sharpenDetail(0.5f, 0.5f, 0.75f, 1f, quality) { _, _ -> gray }, eps)
        }
    }

    @Test
    fun sharpen_increasesEdgeContrastMonotonicallyInEveryTier() {
        for (quality in RenderQuality.values()) {
            val brightSide = OpticsMath.sharpenDetail(0.5001f, 0.5f, 0.75f, 0.5f, quality, edge)
            val darkSide = OpticsMath.sharpenDetail(0.4999f, 0.5f, 0.75f, 0.5f, quality, edge)
            assertTrue("Bright side of edge must get brighter ($quality)", brightSide > 0f)
            assertTrue("Dark side of edge must get darker ($quality)", darkSide < 0f)

            val mild = OpticsMath.sharpenDetail(0.5001f, 0.5f, 0.75f, 0.2f, quality, edge)
            assertTrue("More sharpen must add more detail ($quality)", brightSide > mild)
        }
    }

    @Test
    fun sharpen_ignoresFaintNoiseAndLimitsHalos() {
        val faintNoise: (Float, Float) -> RgbColor = { u, v ->
            if (u == 0.5f && v == 0.5f) RgbColor(0.403f, 0.403f, 0.403f) else gray
        }
        assertEquals(0f, OpticsMath.sharpenDetail(0.5f, 0.5f, 0.75f, 1f, RenderQuality.PHOTO, faintNoise), eps)

        val hardImpulse: (Float, Float) -> RgbColor = { u, v ->
            if (u == 0.5f && v == 0.5f) RgbColor(1f, 1f, 1f) else RgbColor(0f, 0f, 0f)
        }
        assertEquals(0.12f, OpticsMath.sharpenDetail(0.5f, 0.5f, 0.75f, 1f, RenderQuality.PHOTO, hardImpulse), eps)
    }

    @Test
    fun flare_leavesSceneUntouchedWhenDisabledOrWithoutStrongLight() {
        for (quality in RenderQuality.values()) {
            val off = OpticsMath.applyLensFlare(gray, 0.7f, 0.7f, 0.75f, 0f, 0.8f, quality, lampTopLeft)
            assertEquals(gray, off)
            val noLight = OpticsMath.applyLensFlare(gray, 0.7f, 0.7f, 0.75f, 1f, 0.8f, quality) { _, _ -> gray }
            assertEquals(gray, noLight)
        }
    }

    @Test
    fun flare_mirrorsStrongLightThroughCenterWithWarmGhostInEveryTier() {
        for (quality in RenderQuality.values()) {
            val ghost = OpticsMath.applyLensFlare(gray, 0.7f, 0.7f, 1f, 0.5f, 0.8f, quality, lampTopLeft)
            assertTrue("Ghost must brighten the mirrored position ($quality)", ghost.r > gray.r + 0.01f)
            assertTrue("Dominant ghost must be warm ($quality)", ghost.r > ghost.b)

            val elsewhere = OpticsMath.applyLensFlare(gray, 0.9f, 0.2f, 1f, 0.5f, 0.8f, quality, lampTopLeft)
            assertEquals("Area away from the ghosts must stay unchanged ($quality)", gray, elsewhere)
        }
    }

    @Test
    fun shaderAndBinder_actuallyConsumeSharpenAndFlare() {
        val frag = resolve("src/main/assets/shaders/retro_pipeline.frag").readText()
        val mainBody = frag.substringAfter("void main()")
        val bloom = mainBody.indexOf("applyBloomAndHalation(")
        val flare = mainBody.indexOf("applyLensFlare(")
        val grade = mainBody.indexOf("applyColorGrade(")
        val sharpen = mainBody.indexOf("computeSharpenDetail(")
        val grain = mainBody.indexOf("applyFilmGrain(")
        assertTrue(bloom in 0 until flare)
        assertTrue(flare < grade)
        assertTrue(grade < sharpen)
        assertTrue(sharpen < grain)

        // Regression guard: both values used to be composed and shown as sliders but never bound.
        val binder = resolve("src/main/java/com/retrocam/app/effects/EffectUniforms.kt").readText()
        assertTrue(binder.contains("glUniform1f(uSharpen, recipe.sharpen)"))
        assertTrue(binder.contains("glUniform1f(uFlare, recipe.flare)"))
    }

    private fun resolve(relative: String): File =
        listOf(File(relative), File("app/$relative")).firstOrNull { it.isFile }
            ?: error("Could not find $relative from ${File(".").absolutePath}")
}
