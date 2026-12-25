package com.retrocam.app.ui.pro

import com.retrocam.app.effects.GradeColours
import com.retrocam.app.recipe.ColorGrade
import com.retrocam.app.recipe.CurveChannel
import com.retrocam.app.recipe.GradeSlider
import com.retrocam.app.recipe.MixerBand
import com.retrocam.app.recipe.ToneRegion
import com.retrocam.app.recipe.WheelShift
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

/** How the ring and the display write a [GradeNumber]. */
enum class NumberUnit { PERCENT, EXPOSURE }

/** A value of a grade that one ring turns, from [low] to [high] with a notch at [rest]. */
class GradeNumber(
    /** Unique among all numbers; also names the step that can be taken back. */
    val key: String,
    val label: String,
    val hint: String,
    val read: (ColorGrade) -> Float,
    val write: (ColorGrade, Float) -> ColorGrade,
    val low: Float = -1f,
    val high: Float = 1f,
    val rest: Float = 0f,
    val unit: NumberUnit = NumberUnit.PERCENT,
    /** Whether a plus sign belongs to values above zero. */
    val plus: Boolean = low < 0f,
) {
    fun text(value: Float): String = when (unit) {
        NumberUnit.PERCENT -> signed((value * 100f).roundToInt(), plus)
        NumberUnit.EXPOSURE -> (value * GradeColours.EXPOSURE_STOPS).let { stops ->
            if (abs(stops) < 0.05f) "0" else String.format(Locale.US, "%+.1f", stops)
        }
    }
}

private fun signed(number: Int, plus: Boolean): String = if (plus && number > 0) "+$number" else number.toString()

/** The numbers that belong to one page, for the colour, part, or channel chosen on it. */
object GradeNumbers {

    fun of(slider: GradeSlider) = GradeNumber(
        key = slider.name,
        label = slider.label,
        hint = slider.hint,
        read = slider.read,
        write = slider::write,
        low = if (slider.oneSided) 0f else -1f,
        unit = if (slider == GradeSlider.EXPOSURE) NumberUnit.EXPOSURE else NumberUnit.PERCENT,
    )

    fun of(band: MixerBand): List<GradeNumber> {
        val name = band.label.lowercase()
        return listOf(
            GradeNumber("${band.name}_hue", "Rona", "Geser warna $name ke warna tetangganya", { it.band(band).hue }, { g, v -> g.withBand(band, g.band(band).copy(hue = v)) }),
            GradeNumber("${band.name}_saturation", "Saturasi", "Kekuatan warna $name", { it.band(band).saturation }, { g, v -> g.withBand(band, g.band(band).copy(saturation = v)) }),
            GradeNumber("${band.name}_luminance", "Terang", "Terang gelapnya warna $name", { it.band(band).luminance }, { g, v -> g.withBand(band, g.band(band).copy(luminance = v)) }),
        )
    }

    /** Strength and brightness of a wheel; [hue] is used while the wheel still stands in its middle. */
    fun of(region: ToneRegion, hue: Float): List<GradeNumber> {
        val name = REGION_WORDS.getValue(region)
        return listOf(
            GradeNumber("${region.name}_strength", "Kuat", "Seberapa banyak warna masuk ke $name", { WheelMath.strength(it.wheel(region)) }, { g, v ->
                val now = g.wheel(region)
                g.withWheel(region, WheelMath.at(WheelMath.hue(now) ?: hue, v, now.luminance))
            }, low = 0f),
            GradeNumber("${region.name}_luminance", "Terang", "Terang gelapnya $name", { it.wheel(region).luminance }, { g, v -> g.withWheel(region, g.wheel(region).copy(luminance = v)) }),
        )
    }

    /** The five points of a curve, read as the distance from a straight line. */
    fun of(channel: CurveChannel): List<GradeNumber> = POINT_NAMES.mapIndexed { place, name ->
        val straight = ColorGrade.STRAIGHT[place]
        GradeNumber(
            key = "${channel.name}_$place",
            label = name,
            hint = POINT_HINTS[place],
            read = { it.curve(channel)[place] - straight },
            write = { g, v -> g.withCurve(channel, g.curve(channel).toMutableList().also { it[place] = straight + v }) },
            low = maxOf(-straight, -0.5f),
            high = minOf(1f - straight, 0.5f),
            plus = true,
        )
    }

    private val REGION_WORDS = mapOf(
        ToneRegion.SHADOWS to "bagian gelap",
        ToneRegion.MIDTONES to "bagian tengah",
        ToneRegion.HIGHLIGHTS to "bagian terang",
        ToneRegion.ALL to "seluruh gambar",
    )
    private val POINT_NAMES = listOf("Hitam", "Gelap", "Tengah", "Terang", "Putih")
    private val POINT_HINTS = listOf(
        "Titik hitam: naikkan untuk hitam yang pudar",
        "Bagian gelap, misalnya rambut dan bayangan",
        "Bagian tengah, misalnya kulit",
        "Bagian terang, misalnya langit",
        "Titik putih: turunkan untuk putih yang lembut",
    )
}

/** A colour wheel as direction and distance. The direction is a hue of the OkLCh circle, counted against the clock. */
object WheelMath {

    fun strength(shift: WheelShift): Float = hypot(shift.x, shift.y).coerceAtMost(1f)

    /** Null in the middle, where a wheel points nowhere. */
    fun hue(shift: WheelShift): Float? =
        if (strength(shift) < 0.004f) null else (atan2(shift.y, shift.x) * 180f / PI.toFloat()).mod(360f)

    fun at(hue: Float, strength: Float, luminance: Float): WheelShift {
        val angle = hue * PI.toFloat() / 180f
        val length = strength.coerceIn(0f, 1f)
        return WheelShift(cos(angle) * length, sin(angle) * length, luminance)
    }

    /** The colour family a direction points at, to put it into words. */
    fun word(hue: Float): String = MixerBand.nearest(hue).label
}
