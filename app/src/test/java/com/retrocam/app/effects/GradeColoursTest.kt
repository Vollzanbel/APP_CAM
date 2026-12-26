package com.retrocam.app.effects

import com.retrocam.app.recipe.BandShift
import com.retrocam.app.recipe.ColorGrade
import com.retrocam.app.recipe.CurveChannel
import com.retrocam.app.recipe.DyeShift
import com.retrocam.app.recipe.FinalRecipe
import com.retrocam.app.recipe.GradeSlider
import com.retrocam.app.recipe.GradeTab
import com.retrocam.app.recipe.MixerBand
import com.retrocam.app.recipe.RgbColor
import com.retrocam.app.recipe.ToneRegion
import com.retrocam.app.recipe.WheelShift
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class GradeColoursTest {

    private val look = FinalRecipe(
        temp = 0.2f, tint = 0.05f, contrast = 1.2f, saturation = 1.1f, highlightRolloff = 0.4f, shadowLift = 0.05f,
        blackLift = 0.04f, highlightTintHex = "#FFE8C0", shadowTintHex = "#203040", tintStrength = 0.12f,
    )
    private val samples = listOf(0f, 0.05f, 0.2f, 0.4f, 0.6f, 0.8f, 0.95f, 1f).let { steps ->
        steps.flatMap { r -> steps.flatMap { g -> steps.map { b -> floatArrayOf(r, g, b) } } }
    }

    private fun grade(grade: ColorGrade, colour: FloatArray, on: FinalRecipe = FinalRecipe(), table: CubeLut? = null): FloatArray =
        colour.copyOf().also { GradeColours(on.copy(grade = grade), table).apply(it) }

    private fun luma(c: FloatArray) = 0.2126f * c[0] + 0.7152f * c[1] + 0.0722f * c[2]
    private fun lab(c: FloatArray) = c.copyOf().also { OkColor.fromScreen(it) }
    private fun chroma(c: FloatArray) = lab(c).let { hypot(it[1], it[2]) }
    private fun hue(c: FloatArray) = lab(c).let { Math.toDegrees(atan2(it[2], it[1]).toDouble()).mod(360.0).toFloat() }
    private fun assertSame(expected: FloatArray, actual: FloatArray, within: Float, what: String) {
        for (i in 0..2) assertEquals("$what ${expected.toList()}", expected[i], actual[i], within)
    }

    @Test
    fun `without work by hand the colours are those of the look`() {
        for (c in samples) {
            val plain = ColorGradeMath.applyColorGrade(RgbColor(c[0], c[1], c[2]), look)
            assertSame(floatArrayOf(plain.r, plain.g, plain.b), grade(ColorGrade.NEUTRAL, c, look), 0.0001f, "look")
        }
    }

    @Test
    fun `OkLab goes there and back`() {
        for (c in samples) assertSame(c, lab(c).also { OkColor.toScreen(it) }, 0.003f, "round trip")
    }

    @Test
    fun `every slider is neutral at zero and stays in range at its ends`() {
        for (slider in GradeSlider.entries) {
            assertTrue(slider.name, slider.write(ColorGrade.NEUTRAL, 0f).isNeutral)
            for (value in listOf(-1f, -0.5f, 0.5f, 1f)) {
                val set = slider.write(ColorGrade.NEUTRAL, value)
                assertEquals(slider.name, if (slider.oneSided) value.coerceAtLeast(0f) else value, slider.read(set), 0f)
                for (c in samples) for (v in grade(set, c, look)) assertTrue("${slider.name} $value", v in 0f..1f)
            }
        }
        assertEquals(GradeSlider.entries.size, GradeSlider.entries.map { it.label }.toSet().size)
    }

    @Test
    fun `light sliders keep the order of brightness`() {
        val light = GradeSlider.of(GradeTab.LIGHT)
        for (slider in light) for (value in listOf(-1f, 1f)) {
            val set = slider.write(ColorGrade.NEUTRAL, value)
            var last = -1f
            for (i in 0..100) {
                val v = grade(set, FloatArray(3) { i / 100f })[0]
                assertTrue("${slider.name} $value at $i: $last > $v", v >= last - 0.0002f)
                last = v
            }
        }
    }

    @Test
    fun `greys stay grey under light curves and mixer`() {
        val all = ColorGrade(exposure = 0.4f, contrast = 0.5f, highlights = -0.6f, shadows = 0.7f, whites = 0.3f, blacks = -0.4f, fade = 0.3f, vibrance = 1f, saturation = 0.6f)
            .withCurve(CurveChannel.MASTER, listOf(0f, 0.2f, 0.5f, 0.8f, 1f))
            .let { MixerBand.entries.fold(it) { g, band -> g.withBand(band, BandShift(0.8f, 1f, 1f)) } }
        for (i in 0..20) {
            val c = grade(all, FloatArray(3) { i / 20f })
            assertTrue("$i ${c.toList()}", c.max() - c.min() < 0.004f)
        }
    }

    @Test
    fun `one stop of light is one stop and white stays white`() {
        val up = grade(ColorGrade(exposure = 0.5f), floatArrayOf(0.2f, 0.2f, 0.2f))[0]
        assertEquals(2f, OkColor.toLinear(up) / OkColor.toLinear(0.2f), 0.35f)
        assertEquals(1f, grade(ColorGrade(exposure = 1f), floatArrayOf(1f, 1f, 1f))[0], 0.0001f)
        val sky = grade(ColorGrade(exposure = 1f), floatArrayOf(0.8f, 0.8f, 0.8f))[0]
        assertTrue("clouds keep their shape: $sky", sky < 0.99f)
    }

    @Test
    fun `warm light keeps the brightness and turns the colours`() {
        val grey = floatArrayOf(0.45f, 0.45f, 0.45f)
        val warm = grade(ColorGrade(temperature = 1f), grey)
        val cool = grade(ColorGrade(temperature = -1f), grey)
        assertTrue(warm[0] > warm[2] + 0.1f)
        assertTrue(cool[2] > cool[0] + 0.1f)
        assertEquals(luma(grey), luma(warm), 0.03f)
        assertEquals(luma(grey), luma(cool), 0.03f)
        val pink = grade(ColorGrade(tint = 1f), grey)
        assertTrue(pink[0] > pink[1] && pink[2] > pink[1])
    }

    @Test
    fun `shadows and highlights work on their own part`() {
        val dark = floatArrayOf(0.15f, 0.15f, 0.15f)
        val bright = floatArrayOf(0.85f, 0.85f, 0.85f)
        val open = ColorGrade(shadows = 1f)
        assertTrue(grade(open, dark)[0] > 0.28f)
        assertEquals(0.85f, grade(open, bright)[0], 0.01f)
        val saved = ColorGrade(highlights = -1f)
        assertTrue(grade(saved, bright)[0] < 0.72f)
        assertEquals(0.15f, grade(saved, dark)[0], 0.01f)
    }

    @Test
    fun `the mixer changes only its own family`() {
        val blue = floatArrayOf(0.2f, 0.4f, 0.85f)
        val skin = floatArrayOf(0.82f, 0.62f, 0.5f)
        assertEquals(MixerBand.BLUE, MixerBand.nearest(hue(blue)))
        assertEquals(MixerBand.ORANGE, MixerBand.nearest(hue(skin)))
        val noBlue = ColorGrade().withBand(MixerBand.BLUE, BandShift(saturation = -1f))
        assertTrue(chroma(grade(noBlue, blue)) < chroma(blue) * 0.3f)
        assertSame(skin, grade(noBlue, skin), 0.004f, "skin")
        val teal = ColorGrade().withBand(MixerBand.BLUE, BandShift(hue = -1f))
        assertTrue(hue(grade(teal, blue)) < hue(blue) - 15f)
        val deep = ColorGrade().withBand(MixerBand.BLUE, BandShift(luminance = -1f))
        assertTrue(lab(grade(deep, blue))[0] < lab(blue)[0] - 0.1f)
    }

    private val purple = FinalRecipe(
        dyes = mapOf(
            MixerBand.YELLOW to DyeShift(turn = -92f), MixerBand.GREEN to DyeShift(turn = -195f, strength = 1.25f),
            MixerBand.AQUA to DyeShift(turn = -70f),
        ),
    )

    @Test
    fun `dyes turn one family into another and leave greys and skin alone`() {
        val leaf = floatArrayOf(0.3f, 0.55f, 0.25f)
        val turned = hue(grade(ColorGrade.NEUTRAL, leaf, purple))
        assertTrue("leaves become purple: $turned", turned in 270f..340f)
        for (i in 0..20) {
            val grey = grade(ColorGrade.NEUTRAL, FloatArray(3) { i / 20f }, purple)
            assertTrue("$i ${grey.toList()}", grey.max() - grey.min() < 0.004f)
        }
        val red = floatArrayOf(0.8f, 0.2f, 0.2f)
        assertSame(red, grade(ColorGrade.NEUTRAL, red, purple), 0.01f, "red")
    }

    @Test
    fun `less of a film lies on the straight way between both colours`() {
        val leaf = floatArrayOf(0.3f, 0.55f, 0.25f)
        val own = lab(leaf)
        val film = lab(grade(ColorGrade.NEUTRAL, leaf, purple))
        val half = lab(grade(ColorGrade.NEUTRAL, leaf, purple.copy(dyed = 0.5f)))
        for (i in 0..2) assertEquals("$i", (own[i] + film[i]) / 2f, half[i], 0.012f)
        assertSame(leaf, grade(ColorGrade.NEUTRAL, leaf, purple.copy(dyed = 0f)), 0.0001f, "none")
        val more = grade(ColorGrade.NEUTRAL, leaf, purple.copy(dyed = 1.5f))
        assertEquals("the family stays the same", hue(OkColorScreen(film)), hue(more), 4f)
        assertTrue(chroma(more) > hypot(film[1], film[2]))
    }

    @Test
    fun `dense dyes make strong colours deeper and spare pale ones`() {
        val dense = FinalRecipe(density = 1f)
        val red = floatArrayOf(0.85f, 0.12f, 0.12f)
        val skin = floatArrayOf(0.82f, 0.66f, 0.56f)
        assertTrue(lab(grade(ColorGrade.NEUTRAL, red, dense))[0] < lab(red)[0] - 0.08f)
        assertEquals(lab(skin)[0], lab(grade(ColorGrade.NEUTRAL, skin, dense))[0], 0.03f)
    }

    @Test
    fun `in black and white the dyes decide how bright a colour becomes`() {
        val ortho = FinalRecipe(saturation = 0f, dyes = mapOf(MixerBand.RED to DyeShift(light = -0.9f), MixerBand.BLUE to DyeShift(light = 0.8f)))
        val plain = FinalRecipe(saturation = 0f)
        val red = floatArrayOf(0.8f, 0.15f, 0.15f)
        val sky = floatArrayOf(0.35f, 0.55f, 0.9f)
        assertTrue(grade(ColorGrade.NEUTRAL, red, ortho)[0] < grade(ColorGrade.NEUTRAL, red, plain)[0] - 0.08f)
        assertTrue(grade(ColorGrade.NEUTRAL, sky, ortho)[0] > grade(ColorGrade.NEUTRAL, sky, plain)[0] + 0.08f)
        assertEquals(0f, chroma(grade(ColorGrade.NEUTRAL, sky, ortho)), 0.004f)
    }

    @Test
    fun `families of dyes meet without a jump`() {
        var last: FloatArray? = null
        for (step in 0..720) {
            val angle = Math.toRadians(step / 2.0)
            val c = floatArrayOf(0.6f, (0.09 * kotlin.math.cos(angle)).toFloat(), (0.09 * kotlin.math.sin(angle)).toFloat()).also { OkColor.toScreen(it) }
            val now = lab(grade(ColorGrade.NEUTRAL, c, purple))
            last?.let { before -> for (i in 0..2) assertTrue("step $step", abs(now[i] - before[i]) < 0.02f) }
            last = now
        }
    }

    private fun OkColorScreen(lab: FloatArray) = lab.copyOf().also { OkColor.toScreen(it) }

    @Test
    fun `red and magenta meet without a jump`() {
        val set = ColorGrade().withBand(MixerBand.MAGENTA, BandShift(luminance = 1f)).withBand(MixerBand.RED, BandShift(luminance = -1f))
        var last = Float.NaN
        for (step in 0..720) {
            val angle = Math.toRadians(step / 2.0)
            val c = floatArrayOf(0.6f, (0.09 * kotlin.math.cos(angle)).toFloat(), (0.09 * kotlin.math.sin(angle)).toFloat()).also { OkColor.toScreen(it) }
            val lightness = lab(grade(set, c))[0]
            if (!last.isNaN()) assertTrue("step $step", abs(lightness - last) < 0.02f)
            last = lightness
        }
    }

    @Test
    fun `in black and white the mixer decides how bright a colour becomes`() {
        val mono = FinalRecipe(saturation = 0f)
        val sky = floatArrayOf(0.35f, 0.55f, 0.9f)
        val plain = grade(ColorGrade.NEUTRAL, sky, mono)
        val red = grade(ColorGrade().withBand(MixerBand.BLUE, BandShift(luminance = -1f)), sky, mono)
        assertTrue("a red filter darkens the sky", red[0] < plain[0] - 0.08f)
        assertEquals(red[0], red[2], 0.002f)
    }

    @Test
    fun `vibrance spares skin and strong colours`() {
        val set = ColorGrade(vibrance = 1f)
        fun more(c: FloatArray) = chroma(grade(set, c)) / chroma(c)
        val paleBlue = floatArrayOf(0.5f, 0.56f, 0.66f)
        val paleSkin = floatArrayOf(0.72f, 0.6f, 0.52f)
        val strongRed = floatArrayOf(0.85f, 0.15f, 0.12f)
        assertTrue(more(paleBlue) > 1.6f)
        assertTrue(more(paleSkin) < more(paleBlue) - 0.3f)
        assertTrue(more(strongRed) < 1.2f)
    }

    @Test
    fun `wheels colour their own tones and leave black and white alone`() {
        val set = ColorGrade().withWheel(ToneRegion.SHADOWS, WheelShift(x = -0.6f, y = -0.6f))
        val dark = FloatArray(3) { 0.15f }
        val bright = FloatArray(3) { 0.9f }
        assertTrue(chroma(grade(set, dark)) > 0.03f)
        assertTrue("cool shadows", grade(set, dark).let { it[2] > it[0] })
        assertTrue(chroma(grade(set, bright)) < 0.004f)
        assertTrue(grade(set, FloatArray(3) { 0f }).max() < 0.02f)
        val light = ColorGrade().withWheel(ToneRegion.HIGHLIGHTS, WheelShift(luminance = -1f))
        assertTrue(grade(light, bright)[0] < 0.75f)
        assertEquals(0.15f, grade(light, dark)[0], 0.004f)
    }

    @Test
    fun `a wheel stays inside its circle`() {
        val shift = ColorGrade().withWheel(ToneRegion.ALL, WheelShift(1f, 1f)).wheel(ToneRegion.ALL)
        assertEquals(1f, hypot(shift.x, shift.y), 0.001f)
    }

    @Test
    fun `curves pass through their points without overshooting`() {
        val heights = listOf(0.1f, 0.15f, 0.7f, 0.72f, 1f)
        heights.forEachIndexed { i, y -> assertEquals(y, ToneCurve.height(heights, i / 4f), 0.0001f) }
        var last = 0f
        for (i in 0..400) {
            val y = ToneCurve.height(heights, i / 400f)
            assertTrue("$i", y >= last - 0.00001f)
            last = y
        }
        for (i in 0..50) assertEquals(i / 50f, ToneCurve(ColorGrade.STRAIGHT).at(i / 50f), 0.0001f)
        assertTrue(ColorGrade().withCurve(CurveChannel.RED, ColorGrade.STRAIGHT).isNeutral)
        val red = ColorGrade().withCurve(CurveChannel.RED, listOf(0f, 0.35f, 0.65f, 0.85f, 1f))
        val c = grade(red, FloatArray(3) { 0.5f })
        assertEquals(0.65f, c[0], 0.001f)
        assertEquals(0.5f, c[1], 0.001f)
    }

    @Test
    fun `less of a grade lies between nothing and all of it`() {
        val full = ColorGrade(exposure = 0.6f, saturation = -0.8f, fade = 0.4f, vignette = 0.5f, lut = "x", lutAmount = 0.8f)
            .withBand(MixerBand.GREEN, BandShift(hue = 0.4f))
            .withWheel(ToneRegion.SHADOWS, WheelShift(0.4f, -0.2f, 0.2f))
            .withCurve(CurveChannel.BLUE, listOf(0.2f, 0.3f, 0.5f, 0.7f, 0.9f))
        assertTrue(full.scaled(0f).isNeutral)
        assertEquals(full, full.scaled(1f))
        val half = full.scaled(0.5f)
        assertEquals(0.3f, half.exposure, 0.0001f)
        assertEquals(0.2f, half.band(MixerBand.GREEN).hue, 0.0001f)
        assertEquals(-0.1f, half.wheel(ToneRegion.SHADOWS).y, 0.0001f)
        assertEquals(0.1f, half.curve(CurveChannel.BLUE)[0], 0.0001f)
        assertEquals(0.4f, half.lutAmount, 0.0001f)
    }

    @Test
    fun `resetting a page leaves the other pages`() {
        var full = GradeSlider.entries.fold(ColorGrade()) { g, slider -> slider.write(g, 0.5f) }
        full = full.withBand(MixerBand.RED, BandShift(0.5f)).withWheel(ToneRegion.ALL, WheelShift(0.5f)).withCurve(CurveChannel.RED, listOf(0.1f, 0.2f, 0.3f, 0.4f, 0.5f)).copy(lut = "a")
        for (tab in GradeTab.entries.filter { it != GradeTab.PRESETS }) {
            val left = tab.reset(full)
            assertFalse(tab.name, tab.changes(left))
            for (other in GradeTab.entries.filter { it != tab && it != GradeTab.PRESETS }) assertTrue("$tab $other", other.changes(left))
        }
        assertTrue(GradeTab.PRESETS.reset(full).isNeutral)
    }

    @Test
    fun `a grade survives being stored`() {
        val full = ColorGrade(exposure = 0.25f, lut = "Senja", lutAmount = 0.5f).withBand(MixerBand.AQUA, BandShift(0.1f, 0.2f, 0.3f)).withCurve(CurveChannel.MASTER, listOf(0f, 0.2f, 0.5f, 0.8f, 1f))
        assertEquals(full, Json.decodeFromString<ColorGrade>(Json.encodeToString(full)).safe())
        val wild = ColorGrade(exposure = 9f, fade = -3f, saturation = Float.NaN, lut = " ").safe()
        assertEquals(1f, wild.exposure, 0f)
        assertEquals(0f, wild.fade, 0f)
        assertEquals(0f, wild.saturation, 0f)
        assertEquals(null, wild.lut)
    }

    @Test
    fun `details change what the look already has`() {
        val rough = FinalRecipe(combinedNoiseAmount = 0.4f, vignetteStrength = 0.5f, bloomIntensity = 0f)
        val clean = ColorGrade(grain = -1f, vignette = -0.5f).applyTo(rough)
        assertEquals(0f, clean.combinedNoiseAmount, 0f)
        assertEquals(0.25f, clean.vignetteStrength, 0.0001f)
        val glowing = ColorGrade(bloom = 1f).applyTo(rough)
        assertEquals(0.9f, glowing.bloomIntensity, 0.0001f)
        assertTrue(glowing.bloomRadius > 0.01f)
        assertTrue("details do not ask for a colour table", glowing.grade.isNeutral)
        assertEquals(rough, ColorGrade.NEUTRAL.applyTo(rough))
    }

    @Test
    fun `a baked table answers like the function`() {
        val recipe = look.copy(grade = ColorGrade(exposure = 0.3f, contrast = 0.3f, temperature = -0.4f, saturation = 0.2f).withWheel(ToneRegion.SHADOWS, WheelShift(-0.4f, -0.3f)))
        val colours = GradeColours(recipe)
        val baked = colours.bake(GradeColours.SCREEN_STEPS)
        val rgb = FloatArray(baked.size / 4 * 3) { baked[it / 3 * 4 + it % 3] }
        val table = CubeLut("bake", GradeColours.SCREEN_STEPS, rgb)
        val random = java.util.Random(4)
        val misses = List(4000) {
            val c = FloatArray(3) { random.nextFloat() }
            val exact = c.copyOf().also(colours::apply)
            val looked = c.copyOf().also { table.mix(it, 1f) }
            (0..2).maxOf { abs(exact[it] - looked[it]) } to c
        }.sortedBy { it.first }
        val summary = "half under ${misses[2000].first}, 99 % under ${misses[3960].first}, worst ${misses.last().first} at ${misses.takeLast(6).map { it.second.toList() }}"
        // The few larger ones are a channel close to zero in a strong colour, where nobody sees them.
        assertTrue(summary, misses[2000].first < 0.001f && misses[3960].first < 0.035f && misses.last().first < 0.08f)
    }

    @Test
    fun `a cube file is read and stored`() {
        val lines = sequence {
            yield("# made by a test")
            yield("TITLE \"Senja Hangat\"")
            yield("LUT_3D_SIZE 3")
            yield("DOMAIN_MIN 0.0 0.0 0.0")
            yield("DOMAIN_MAX 1.0 1.0 1.0")
            for (b in 0..2) for (g in 0..2) for (r in 0..2) yield("${r / 2f} ${g / 2f} ${b / 4f}")
        }
        val lut = CubeLut.parse(lines, "berkas")
        assertEquals("Senja Hangat", lut.title)
        val c = floatArrayOf(0.3f, 0.7f, 0.8f).also { lut.mix(it, 1f) }
        assertSame(floatArrayOf(0.3f, 0.7f, 0.4f), c, 0.0001f, "table")
        val half = floatArrayOf(0.3f, 0.7f, 0.8f).also { lut.mix(it, 0.5f) }
        assertEquals(0.6f, half[2], 0.0001f)
        val copy = CubeLut.read(ByteArrayInputStream(ByteArrayOutputStream().also(lut::write).toByteArray()))
        assertEquals(lut.title, copy.title)
        assertSame(c, floatArrayOf(0.3f, 0.7f, 0.8f).also { copy.mix(it, 1f) }, 0.0002f, "stored")
    }

    @Test
    fun `a file with curves works and a broken one is refused in plain words`() {
        val curves = sequenceOf("LUT_1D_SIZE 2", "0 0 0", "0.5 1 1")
        val c = floatArrayOf(0.8f, 0.8f, 0.8f).also { CubeLut.parse(curves, "a").mix(it, 1f) }
        assertSame(floatArrayOf(0.4f, 0.8f, 0.8f), c, 0.001f, "curves")
        for (broken in listOf(sequenceOf("halo"), sequenceOf("LUT_3D_SIZE 2", "0 0 0"), sequenceOf("LUT_3D_SIZE 400"), sequenceOf("1 2 3"))) {
            assertThrows(IllegalArgumentException::class.java) { CubeLut.parse(broken, "a") }
        }
    }
}
