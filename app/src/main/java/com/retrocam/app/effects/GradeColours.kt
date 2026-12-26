package com.retrocam.app.effects

import com.retrocam.app.recipe.BandShift
import com.retrocam.app.recipe.ColorGrade
import com.retrocam.app.recipe.CurveChannel
import com.retrocam.app.recipe.DyeShift
import com.retrocam.app.recipe.FinalRecipe
import com.retrocam.app.recipe.HexColorParser
import com.retrocam.app.recipe.MixerBand
import com.retrocam.app.recipe.RgbColor
import com.retrocam.app.recipe.ToneRegion
import java.util.stream.IntStream
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sin

/**
 * The colours of a look and the work done by hand on top of it, as one function from colour to colour.
 * Light and white balance come first, as if the picture had been taken that way; then the dyes of the film and
 * the look exactly as the shader draws it without a grade; then curves, mixer and wheels on the colours one
 * sees; last an imported colour table. Holds no state, so several threads can use one instance.
 */
class GradeColours(private val recipe: FinalRecipe, private val table: CubeLut? = null) {

    private val grade: ColorGrade = recipe.grade
    private val highlightTint = HexColorParser.parseOrDefault(recipe.highlightTintHex, RgbColor(1f, 1f, 1f))
    private val shadowTint = HexColorParser.parseOrDefault(recipe.shadowTintHex, RgbColor(0f, 0f, 0f))

    private val gains = gains(grade)
    private val hasTone = grade.shadows != 0f || grade.highlights != 0f
    private val hasLight = hasTone || gains.any { it != 1f } || grade.contrast != 0f || grade.whites != 0f || grade.blacks != 0f

    private val hues = MixerBand.entries.map { it.hue }.toFloatArray()
    private val shifts = MixerBand.entries.map { grade.band(it) }.toTypedArray<BandShift>()
    private val mixes = shifts.any { !it.isNeutral }

    /** A black and white look has no colours left afterwards, so there the mixer decides how bright each becomes. */
    private val mixesFirst = mixes && recipe.saturation < 0.05f
    private val wheels = ToneRegion.entries.map { grade.wheel(it) }
    private val hasWheels = wheels.any { !it.isNeutral }
    private val hasLab = hasWheels || grade.vibrance != 0f || grade.saturation != 0f || (mixes && !mixesFirst)

    private val dyes = MixerBand.entries.map { recipe.dyes[it] ?: DyeShift() }.toTypedArray()
    private val hasDyes = recipe.hasDyes

    /** Below the full strength colours stay on the straight way between their own and the one of the film. */
    private val dyed = recipe.dyed.coerceIn(0f, 1f)

    /** Above it they still end where they do, only stronger, and lighter or darker. */
    private val overdyed = recipe.dyed.coerceAtLeast(1f)

    private val master = curve(CurveChannel.MASTER)
    private val channels = arrayOf(curve(CurveChannel.RED), curve(CurveChannel.GREEN), curve(CurveChannel.BLUE))
    private val hasCurves = master != null || channels.any { it != null }

    /** Changes the three values of [rgb], each 0 to 1. */
    fun apply(rgb: FloatArray) {
        if (hasLight) light(rgb)
        if (mixesFirst) {
            OkColor.fromScreen(rgb)
            mix(rgb)
            OkColor.toScreen(rgb)
        }
        if (hasDyes) {
            OkColor.fromScreen(rgb)
            dye(rgb)
            OkColor.toScreen(rgb)
        }
        val look = ColorGradeMath.applyColorGrade(RgbColor(rgb[0], rgb[1], rgb[2]), recipe, highlightTint, shadowTint)
        rgb[0] = look.r
        rgb[1] = look.g
        rgb[2] = look.b
        if (hasCurves) {
            for (i in 0..2) {
                val v = master?.at(rgb[i]) ?: rgb[i]
                rgb[i] = channels[i]?.at(v) ?: v
            }
        }
        if (grade.fade > 0f) for (i in 0..2) rgb[i] = rgb[i] * (1f - 0.22f * grade.fade) + 0.14f * grade.fade
        if (hasLab) {
            OkColor.fromScreen(rgb)
            strength(rgb)
            if (mixes && !mixesFirst) mix(rgb)
            if (hasWheels) wheel(rgb)
            OkColor.toScreen(rgb)
        }
        table?.mix(rgb, grade.lutAmount)
        for (i in 0..2) rgb[i] = rgb[i].coerceIn(0f, 1f)
    }

    private fun light(rgb: FloatArray) {
        for (i in 0..2) {
            var x = lit(rgb[i].coerceIn(0f, 1f), gains[i])
            if (grade.blacks != 0f) x += grade.blacks * 0.12f * (1f - x).pow(6)
            if (grade.whites != 0f) x += grade.whites * 0.15f * x.pow(5)
            rgb[i] = x.coerceIn(0f, 1f)
        }
        if (hasTone) {
            // Half by brightness, half per channel: colours neither wash out nor turn garish.
            val luma = 0.2126f * rgb[0] + 0.7152f * rgb[1] + 0.0722f * rgb[2]
            val ratio = if (luma > 0.0005f) tone(luma) / luma else 1f
            for (i in 0..2) rgb[i] = (0.5f * tone(rgb[i]) + 0.5f * rgb[i] * ratio).coerceIn(0f, 1f)
        }
        if (grade.contrast != 0f) {
            val luma = 0.2126f * rgb[0] + 0.7152f * rgb[1] + 0.0722f * rgb[2]
            val ratio = if (luma > 0.0005f) contrast(luma) / luma else 1f
            for (i in 0..2) rgb[i] = (0.6f * contrast(rgb[i]) + 0.4f * rgb[i] * ratio).coerceIn(0f, 1f)
        }
    }

    /** More light bends into a shoulder, so white stays white and bright skin keeps its shape. */
    private fun lit(x: Float, gain: Float): Float {
        if (gain <= 1f) return x * gain
        val start = KNEE / gain
        if (x <= start) return x * gain
        val slope = gain * (1f - start) / (1f - KNEE)
        val t = (x - start) / (1f - start)
        return KNEE + (1f - KNEE) * slope * t / (1f + (slope - 1f) * t)
    }

    private fun tone(x: Float): Float {
        val s = grade.shadows
        val h = grade.highlights
        var y = x
        val dark = 1f - y
        if (s > 0f) y += s * 2f * y * dark.pow(4) else if (s < 0f) y += s * 4f * y * y * dark.pow(3)
        val u = 1f - y
        if (h < 0f) y -= -h * 2f * u * (1f - u).pow(4) else if (h > 0f) y += h * 4f * u * u * (1f - u).pow(3)
        return y.coerceIn(0f, 1f)
    }

    private fun contrast(x: Float): Float {
        val c = grade.contrast
        if (c < 0f) return x - c * (x - x * x * (3f - 2f * x))
        val power = 1f + 0.9f * c
        val up = x.pow(power)
        val down = (1f - x).pow(power)
        return up / (up + down)
    }

    /** Vibrance and saturation, on lightness, a and b. */
    private fun strength(lab: FloatArray) {
        val chroma = hypot(lab[1], lab[2])
        // Colours that are already strong get less, or they would lose all their shades.
        var factor = 1f + grade.saturation * if (grade.saturation > 0f) 1f - 0.65f * smooth(0.08f, 0.28f, chroma) else 1f
        val v = grade.vibrance
        if (v != 0f) {
            val pale = 1f - smooth(0f, 0.24f, chroma)
            val hue = hue(lab)
            val skin = smooth(28f, 45f, hue) * (1f - smooth(72f, 92f, hue))
            factor *= if (v > 0f) 1f + v * (0.15f + 0.95f * pale) * (1f - 0.55f * skin) else 1f + v * (0.35f + 0.5f * pale)
        }
        lab[1] *= factor
        lab[2] *= factor
    }

    /** The film turns whole families of colours into others. Greys stay grey, and a deep colour becomes darker, not paler. */
    private fun dye(lab: FloatArray) {
        val chroma = hypot(lab[1], lab[2])
        val coloured = smooth(0.012f, 0.055f, chroma)
        if (coloured <= 0f) return
        val hue = hue(lab)
        val (below, above, part) = neighbours(hue)
        val a = dyes[below]
        val b = dyes[above]
        val turn = (a.turn + (b.turn - a.turn) * part) * coloured
        val strength = (1f + (a.strength + (b.strength - a.strength) * part - 1f) * coloured * overdyed).coerceAtLeast(0f)
        val light = (a.light + (b.light - a.light) * part) * smooth(0.012f, 0.13f, chroma) * overdyed
        val deep = recipe.density * smooth(0.04f, 0.26f, chroma) * overdyed
        // Dyes work on the light that comes through, so a dark colour cannot become brighter than its surroundings.
        val lit = (lab[0] + light * (if (light > 0f) 0.42f * (1f - lab[0] * 0.55f) else 0.50f * lab[0])) * (1f - 0.24f * deep)
        val angle = (hue + turn) * RADIANS
        val strong = chroma * strength * (1f + 0.16f * deep)
        lab[0] += (lit - lab[0]) * dyed
        lab[1] += (cos(angle) * strong - lab[1]) * dyed
        lab[2] += (sin(angle) * strong - lab[2]) * dyed
    }

    private data class Neighbours(val below: Int, val above: Int, val part: Float)

    /** The two families a colour lies between, and how far it is on the way from one to the other. */
    private fun neighbours(hue: Float): Neighbours {
        var above = hues.indexOfFirst { it > hue }
        if (above < 0) above = 0
        val below = (above + hues.size - 1) % hues.size
        val gap = (hues[above] - hues[below]).mod(360f)
        return Neighbours(below, above, smooth(0f, 1f, (hue - hues[below]).mod(360f) / gap))
    }

    private fun mix(lab: FloatArray) {
        val chroma = hypot(lab[1], lab[2])
        val coloured = smooth(0.012f, 0.055f, chroma)
        if (coloured <= 0f) return
        val hue = hue(lab)
        val (below, above, part) = neighbours(hue)
        val a = shifts[below]
        val b = shifts[above]
        val turn = (a.hue + (b.hue - a.hue) * part) * 30f * coloured
        val more = (a.saturation + (b.saturation - a.saturation) * part) * coloured
        val lift = (a.luminance + (b.luminance - a.luminance) * part) * 0.20f * smooth(0.012f, 0.13f, chroma)
        val angle = (hue + turn) * RADIANS
        val strong = chroma * (1f + more)
        lab[0] += lift
        lab[1] = cos(angle) * strong
        lab[2] = sin(angle) * strong
    }

    private fun wheel(lab: FloatArray) {
        val place = lab[0] + 0.2f * grade.balance
        val low = 1f - smooth(0.15f, 0.60f, place)
        val high = smooth(0.55f, 0.95f, place)
        val weights = floatArrayOf(low, (1f - low - high).coerceAtLeast(0f), high, 1f)
        // Black and white paper carry no colour.
        val tint = 0.11f * smooth(0f, 0.3f, lab[0]) * (1f - smooth(0.88f, 1f, lab[0]))
        for (i in weights.indices) {
            val shift = wheels[i]
            lab[0] += weights[i] * shift.luminance * 0.18f
            lab[1] += weights[i] * shift.x * tint
            lab[2] += weights[i] * shift.y * tint
        }
    }

    private fun hue(lab: FloatArray): Float = (atan2(lab[2], lab[1]) / RADIANS).mod(360f)

    private fun curve(channel: CurveChannel): ToneCurve? = grade.curves[channel]?.let { ToneCurve(grade.curve(channel)) }

    /** A colour table of [size] steps per channel for the graphics chip: red fastest, four values each. */
    fun bake(size: Int): FloatArray {
        val values = FloatArray(size * size * size * 4)
        val step = 1f / (size - 1)
        IntStream.range(0, size).parallel().forEach { blue ->
            val rgb = FloatArray(3)
            var at = blue * size * size * 4
            for (green in 0 until size) {
                for (red in 0 until size) {
                    rgb[0] = red * step
                    rgb[1] = green * step
                    rgb[2] = blue * step
                    apply(rgb)
                    values[at] = rgb[0]
                    values[at + 1] = rgb[1]
                    values[at + 2] = rgb[2]
                    values[at + 3] = 1f
                    at += 4
                }
            }
        }
        return values
    }

    companion object {
        /** Steps per channel: enough for the screen, and finer for the saved photo. */
        const val SCREEN_STEPS = 33
        const val PHOTO_STEPS = 49

        const val EXPOSURE_STOPS = 2f
        private const val KNEE = 0.6f
        private const val RADIANS = (PI / 180.0).toFloat()

        /** Light per channel, as factors on the stored values: brighter pictures and warmer light without a change of brightness. */
        private fun gains(grade: ColorGrade): FloatArray {
            if (grade.exposure == 0f && grade.temperature == 0f && grade.tint == 0f) return floatArrayOf(1f, 1f, 1f)
            val red = 2f.pow(0.42f * grade.temperature + 0.16f * grade.tint)
            val green = 2f.pow(-0.30f * grade.tint)
            val blue = 2f.pow(-0.62f * grade.temperature + 0.16f * grade.tint)
            val same = 0.2126f * red + 0.7152f * green + 0.0722f * blue
            val light = 2f.pow(grade.exposure * EXPOSURE_STOPS)
            return floatArrayOf(red, green, blue).map { (it * light / same).pow(1f / 2.2f) }.toFloatArray()
        }

        internal fun smooth(from: Float, to: Float, value: Float): Float {
            val t = ((value - from) / (to - from)).coerceIn(0f, 1f)
            return t * t * (3f - 2f * t)
        }
    }
}

/** A smooth line through evenly spaced [heights] that never overshoots between two points. */
class ToneCurve(heights: List<Float>) {

    private val values = FloatArray(STEPS + 1) { height(heights, it / STEPS.toFloat()) }

    fun at(x: Float): Float {
        val place = x.coerceIn(0f, 1f) * STEPS
        val i = place.toInt().coerceAtMost(STEPS - 1)
        return values[i] + (values[i + 1] - values[i]) * (place - i)
    }

    companion object {
        private const val STEPS = 512

        /** Monotone cubic interpolation after Fritsch and Carlson. */
        fun height(heights: List<Float>, x: Float): Float {
            val last = heights.size - 1
            val place = x.coerceIn(0f, 1f) * last
            val i = place.toInt().coerceAtMost(last - 1)
            val t = place - i
            val rise = heights[i + 1] - heights[i]
            val from = tangent(heights, i)
            val to = tangent(heights, i + 1)
            val value = heights[i] + t * (from + t * (3f * rise - 2f * from - to + t * (from + to - 2f * rise)))
            return value.coerceIn(0f, 1f)
        }

        private fun tangent(heights: List<Float>, i: Int): Float {
            val last = heights.size - 1
            fun rise(at: Int) = heights[at + 1] - heights[at]
            if (i == 0) return end(rise(0), rise(1))
            if (i == last) return end(rise(last - 1), rise(last - 2))
            val before = rise(i - 1)
            val after = rise(i)
            return if (before * after <= 0f) 0f else 2f * before * after / (before + after)
        }

        private fun end(near: Float, far: Float): Float {
            val slope = (3f * near - far) / 2f
            return if (slope * near <= 0f) 0f else if (abs(slope) > 3f * abs(near)) 3f * near else slope
        }
    }
}
