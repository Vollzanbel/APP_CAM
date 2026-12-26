package com.retrocam.app.ui.kit

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/** Lines per whole value: one line stands for 5 %. */
private const val LINES = 20f

/**
 * The ring for a value that is read in per cents: free everywhere, with a notch where it [rest]s. [text] is
 * the value as the display shows it, [word] writes the numbers of the scale.
 */
@Composable
fun ValueRing(
    label: String,
    value: Float,
    text: String,
    range: ClosedFloatingPointRange<Float>,
    rest: Float,
    onValue: (Float) -> Unit,
    height: Dp,
    modifier: Modifier = Modifier,
    word: (Float) -> String = { perCent(it, plus = range.start < 0f) },
) {
    ScaleRing(
        label = label,
        value = text,
        marks = remember(range, rest) {
            ((range.start * LINES).roundToInt()..(range.endInclusive * LINES).roundToInt()).map { line ->
                val named = line % 5 == 0
                RingMark(line.toFloat(), if (named) word(line / LINES) else null, rank = if (line % 10 == 0) 2 else if (named) 1 else 0)
            }
        },
        range = remember(range) { range.start * LINES..range.endInclusive * LINES },
        position = value * LINES,
        // Whole per cents: a value one can read off and set again.
        onTurn = { onValue((it * 100f / LINES).roundToInt() / 100f) },
        modifier = modifier,
        stops = remember(rest) { floatArrayOf(rest * LINES) },
        step = 22.dp,
        height = height,
        reach = 0.6f,
        onReset = { onValue(rest) },
    )
}

/** How much of something is used, from nothing to [most], with a notch at the full amount. */
@Composable
fun AmountRing(label: String, amount: Float, onAmount: (Float) -> Unit, height: Dp, modifier: Modifier = Modifier, least: Float = 0f, most: Float = 1f) =
    ValueRing(label, amount, "${(amount * 100f).roundToInt()} persen", least..most, rest = 1f, onAmount, height, modifier)

/** How far something is turned to either side, in degrees. It catches where things stand straight; [rest] is where a double tap brings it. */
@Composable
fun TurnRing(label: String, degrees: Float, onDegrees: (Float) -> Unit, height: Dp, modifier: Modifier = Modifier, rest: Float = 0f) {
    ScaleRing(
        label = label,
        value = "${degrees.roundToInt()} derajat",
        marks = turnMarks,
        range = turnRange,
        position = degrees.coerceIn(turnRange),
        onTurn = { onDegrees(it.roundToInt().toFloat()) },
        modifier = modifier,
        stops = turnStops,
        step = 10.dp,
        height = height,
        reach = 1.3f,
        onReset = { onDegrees(rest) },
    )
}

/** Turns something by tenths of a degree, up to [most] degrees to either side. It catches where things stand straight. */
@Composable
fun SlantRing(label: String, degrees: Float, text: String, most: Float, onDegrees: (Float) -> Unit, height: Dp, modifier: Modifier = Modifier) {
    ScaleRing(
        label = label,
        value = text,
        marks = remember(most) {
            (-most.roundToInt()..most.roundToInt()).map { RingMark(it.toFloat(), if (it % 5 == 0) "$it" else null, rank = if (it % 15 == 0) 2 else if (it % 5 == 0) 1 else 0) }
        },
        range = remember(most) { -most..most },
        position = degrees,
        onTurn = { onDegrees((it * 10f).roundToInt() / 10f) },
        modifier = modifier,
        stops = straight,
        step = 19.dp,
        height = height,
        reach = 0.35f,
        onReset = { onDegrees(0f) },
    )
}

/** A ring with a few words, such as on and off. */
@Composable
fun WordRing(label: String, words: List<String>, selected: Int, onSelect: (Int) -> Unit, height: Dp, modifier: Modifier = Modifier, step: Dp = 116.dp, endless: Boolean = false, onOpen: (() -> Unit)? = null) =
    NameRing(label = label, names = words, selected = selected, onSelect = onSelect, modifier = modifier, step = step, height = height, endless = endless, onOpen = onOpen)

/** A part of a whole in per cents, with a [plus] sign where values may also be below zero. */
fun perCent(value: Float, plus: Boolean = false): String = (value * 100f).roundToInt().let { if (plus && it > 0) "+$it" else "$it" }

private val straight = floatArrayOf(0f)
private val turnRange = -180f..180f
private val turnMarks = (-180..180).map { RingMark(it.toFloat(), if (it % 15 == 0) "$it" else null, rank = if (it % 45 == 0) 2 else if (it % 5 == 0) 1 else 0) }
private val turnStops = floatArrayOf(-180f, -135f, -90f, -45f, 0f, 45f, 90f, 135f, 180f)
