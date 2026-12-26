package com.retrocam.app.effects

import com.retrocam.app.recipe.CameraSpec
import com.retrocam.app.recipe.FinalRecipe
import com.retrocam.app.recipe.LensTrickSpec
import com.retrocam.app.recipe.RecipeCompositor
import com.retrocam.app.recipe.ReelSpec
import com.retrocam.app.recipe.SignalSpec
import com.retrocam.app.recipe.appCatalog
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LookUniformsTest {

    /** A look that uses everything there is. */
    private val full = plain().copy(
        dateStampEnabled = true,
        dateStampFormat = RecorderStamp.FORMAT,
        trick = LensTrickSpec(rays = 6, rayStrength = 0.5f, mist = 0.4f, swirl = 0.3f, miniature = 0.2f, prism = 0.1f, reeded = 0.6f, circle = 0.7f),
        reel = ReelSpec(weave = 0.5f, flicker = 0.4f, dust = 0.3f, scratches = 0.2f, gate = 0.05f),
        signal = SignalSpec(lines = 240, edge = 0.5f, bleed = 0.4f, jitter = 0.3f, wear = 0.2f, scan = 0.1f, ringing = 0.6f, blocks = 0.7f, tones = listOf("#000000", "#FFFFFF"), dither = 0.8f),
    )

    /** The picture, the matrix and the units belong to the painter itself. */
    private val painters = setOf("uInputTexture", "uTexMatrix", "uGradeCube", "uSoftMap", "uGlowMap", "uWideMap")

    @Test
    fun `every value of the main shader is told and none is told in vain`() {
        val told = WrittenValues().apply { look(full, frame, aspect = 1.5f, tableSteps = 33) }.numbers
        val asked = declared("retro_pipeline.frag") - painters
        assertEquals("nobody tells the shader these", emptySet<String>(), asked - told.keys)
        assertEquals("the shader does not know these", emptySet<String>(), told.keys - asked)
        assertEquals(RecorderStamp.ROW * 4, told.getValue("uStampLetters").size)
    }

    @Test
    fun `every value of the canvas shader is told and none is told in vain`() {
        val signal = full.signal!!
        val told = WrittenValues().apply { signal(signal, CanvasPlan.of(signal, 1.5f, 1080), CanvasPlan.TAPE, frame, 1620, 1080) }.numbers
        assertEquals(declared("signal.frag") - painters, told.keys)
        assertEquals(listOf(0f, 0f, 0f, 1f, 1f, 1f), told.getValue("uTones"))
    }

    @Test
    fun `sharpening and flare arrive as the recipe has them`() {
        // Both used to be composed and shown as sliders, but never told to the shader.
        val told = WrittenValues().apply { look(full.copy(sharpen = 0.31f, flare = 0.62f), frame, 1f) }.numbers
        assertEquals(listOf(0.31f), told["uSharpen"])
        assertEquals(listOf(0.62f), told["uFlare"])
    }

    @Test
    fun `a look without tricks leaves everything new switched off`() {
        val told = WrittenValues().apply { look(plain(), frame, 1f) }.numbers
        val off = listOf("uReeded", "uSwirl", "uMiniature", "uPrism", "uCircle", "uGlow", "uMist", "uWeave", "uFlicker", "uDust", "uScratches", "uGate", "uPoint")
        for (name in off) assertTrue(name, told.getValue(name).all { it.toFloat() == 0f })
        assertEquals(listOf<Number>(1), told["uPointSteps"])
    }

    private val frame = FrameRenderParams.forPhoto(taken = StampTime(981226, 20 * 60 + 15), marks = 77)

    private fun plain(): FinalRecipe {
        val camera: CameraSpec = appCatalog.cameras.first { it.signal == null && it.reel == null && it.trick == null }
        return RecipeCompositor.compose(camera, appCatalog.lenses.first(), appCatalog.films.first(), appCatalog.archetypes)
    }

    private fun declared(shader: String): Set<String> =
        Regex("""uniform\s+(?:highp\s+)?\w+\s+(\w+)(?:\[\d+])?;""").findAll(File("src/main/assets/shaders/$shader").readText()).map { it.groupValues[1] }.toSet()
}
