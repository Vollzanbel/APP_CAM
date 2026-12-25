package com.retrocam.app.ui.pro

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.retrocam.app.effects.GradeColours
import com.retrocam.app.recipe.MixerBand
import com.retrocam.app.ui.kit.NameRing
import com.retrocam.app.ui.kit.RingMark
import com.retrocam.app.ui.kit.ScaleRing
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/** Lines per whole value: one line stands for 5 %. */
private const val LINES = 20f
private const val FULL = 360f
private const val DEGREES = 5f

/** The ring for one value of a grade: free everywhere, with a notch where the value rests. */
@Composable
fun NumberRing(number: GradeNumber, value: Float, onValue: (Float) -> Unit, height: Dp, modifier: Modifier = Modifier) {
    ScaleRing(
        label = number.label,
        value = number.text(value),
        marks = remember(number.key) { numberMarks(number.low, number.high) { if (number.unit == NumberUnit.EXPOSURE) stops(it) else signed(it, number.plus) } },
        range = number.low * LINES..number.high * LINES,
        position = value * LINES,
        // Whole per cents: a value one can read off and set again.
        onTurn = { onValue((it * 100f / LINES).roundToInt() / 100f) },
        modifier = modifier,
        stops = remember(number.key) { floatArrayOf(number.rest * LINES) },
        step = 22.dp,
        height = height,
        reach = 0.6f,
        onReset = { onValue(number.rest) },
    )
}

/** How much of something is used, from nothing to [most], with a notch at the full amount. */
@Composable
fun AmountRing(label: String, amount: Float, onAmount: (Float) -> Unit, height: Dp, most: Float = 1f, modifier: Modifier = Modifier) {
    ScaleRing(
        label = label,
        value = "${(amount * 100f).roundToInt()} persen",
        marks = remember(most) { numberMarks(0f, most) { signed(it, plus = false) } },
        range = 0f..most * LINES,
        position = amount * LINES,
        onTurn = { onAmount((it * 100f / LINES).roundToInt() / 100f) },
        modifier = modifier,
        stops = remember { floatArrayOf(LINES) },
        step = 22.dp,
        height = height,
        reach = 0.6f,
        onReset = { onAmount(1f) },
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

/** A ring with a few words, such as on and off. */
@Composable
fun WordRing(label: String, words: List<String>, selected: Int, onSelect: (Int) -> Unit, height: Dp, modifier: Modifier = Modifier, step: Dp = 116.dp, endless: Boolean = false, onOpen: (() -> Unit)? = null) =
    NameRing(label = label, names = words, selected = selected, onSelect = onSelect, modifier = modifier, step = step, height = height, endless = endless, onOpen = onOpen)

private fun numberMarks(low: Float, high: Float, word: (Float) -> String): List<RingMark> =
    ((low * LINES).roundToInt()..(high * LINES).roundToInt()).map { line ->
        val named = line % 5 == 0
        RingMark(line.toFloat(), if (named) word(line / LINES) else null, rank = if (line % 10 == 0) 2 else if (named) 1 else 0)
    }

private fun signed(value: Float, plus: Boolean): String = (value * 100f).roundToInt().let { if (plus && it > 0) "+$it" else "$it" }

private fun stops(value: Float): String {
    val stops = value * GradeColours.EXPOSURE_STOPS
    val whole = abs(stops - stops.roundToInt()) < 0.01f
    val text = if (whole) "${stops.roundToInt()}" else "%.1f".format(Locale.US, stops)
    return if (stops > 0f) "+$text" else text
}
