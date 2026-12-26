package com.retrocam.app.ui.pro

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.retrocam.app.effects.GradeColours
import com.retrocam.app.recipe.MixerBand
import com.retrocam.app.ui.kit.RingMark
import com.retrocam.app.ui.kit.ScaleRing
import com.retrocam.app.ui.kit.ValueRing
import com.retrocam.app.ui.kit.perCent
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private const val FULL = 360f
private const val DEGREES = 5f

/** The ring for one value of a grade. */
@Composable
fun NumberRing(number: GradeNumber, value: Float, onValue: (Float) -> Unit, height: Dp, modifier: Modifier = Modifier) {
    ValueRing(
        label = number.label,
        value = value,
        text = number.text(value),
        range = number.low..number.high,
        rest = number.rest,
        onValue = onValue,
        height = height,
        modifier = modifier,
        word = { if (number.unit == NumberUnit.EXPOSURE) stops(it) else perCent(it, number.plus) },
    )
}

/** The direction of a colour wheel, with the names of the colours it points at. */
@Composable
fun HueRing(hue: Float, onHue: (Float) -> Unit, height: Dp, modifier: Modifier = Modifier) {
    ScaleRing(
        label = "Arah warna",
        value = "${WheelMath.word(hue)}, ${hue.roundToInt()} derajat",
        marks = remember {
            val lines = (0..(FULL / DEGREES).toInt()).map { RingMark(it.toFloat(), rank = 0) }.filter { line -> MixerBand.entries.none { abs(it.hue / DEGREES - line.at) < 0.45f } }
            (lines + MixerBand.entries.map { RingMark(it.hue / DEGREES, it.label, rank = 2) }).sortedBy { it.at }
        },
        range = 0f..FULL / DEGREES,
        position = hue / DEGREES,
        onTurn = { onHue((it * DEGREES).roundToInt().toFloat()) },
        modifier = modifier,
        stops = remember { MixerBand.entries.map { it.hue / DEGREES }.toFloatArray() },
        step = 13.dp,
        height = height,
        reach = 0.5f,
    )
}

private fun stops(value: Float): String {
    val stops = value * GradeColours.EXPOSURE_STOPS
    val whole = abs(stops - stops.roundToInt()) < 0.01f
    val text = if (whole) "${stops.roundToInt()}" else "%.1f".format(Locale.US, stops)
    return if (stops > 0f) "+$text" else text
}
