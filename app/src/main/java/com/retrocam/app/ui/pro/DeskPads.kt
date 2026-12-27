package com.retrocam.app.ui.pro

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.retrocam.app.effects.OkColor
import com.retrocam.app.effects.ToneCurve
import com.retrocam.app.recipe.ColorGrade
import com.retrocam.app.recipe.CurveChannel
import com.retrocam.app.recipe.MixerBand
import com.retrocam.app.recipe.ToneRegion
import com.retrocam.app.recipe.WheelShift
import com.retrocam.app.ui.kit.Corners
import com.retrocam.app.ui.kit.EngravedLabel
import com.retrocam.app.ui.kit.Feel
import com.retrocam.app.ui.kit.LocalTouch
import com.retrocam.app.ui.kit.pushKey
import com.retrocam.app.ui.theme.Engraving
import com.retrocam.app.ui.theme.RetroAccent
import com.retrocam.app.ui.underlined
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * What lies on the picture for the open page: colours to pick, four wheels, or a curve. They do the same as
 * the ring, but two values at once. Pages that only need the ring show nothing.
 */
@Composable
fun DeskPads(desk: DeskState, bench: GradeBench, modifier: Modifier = Modifier, histogram: Histogram? = null) {
    val page = desk.tab.takeIf { it == DeskTab.MIXER || it == DeskTab.WHEELS || it == DeskTab.CURVES }
    BoxWithConstraints(modifier = modifier, contentAlignment = Alignment.BottomCenter) {
        val room = DpSize(maxWidth, maxHeight)
        AnimatedVisibility(visible = !desk.comparing, enter = fadeIn(tween(120)), exit = fadeOut(tween(120))) {
            Crossfade(targetState = page, animationSpec = tween(180), label = "pads") { shown ->
                Box(Modifier.fillMaxWidth().padding(8.dp), contentAlignment = Alignment.BottomCenter) {
                    when (shown) {
                        DeskTab.MIXER -> ColourDots(desk, bench, room)
                        DeskTab.WHEELS -> WheelRow(desk, bench, room)
                        DeskTab.CURVES -> CurvePad(desk, bench, room, histogram)
                        else -> Unit
                    }
                }
            }
        }
    }
}

/** The dark ground of the controls. A finger that lands between them must not reach the picture below. */
private fun Modifier.pad(): Modifier = clip(Corners.key).background(Color.Black.copy(alpha = 0.52f)).pointerInput(Unit) {}

/** A colour of the OkLCh circle as the screen shows it. */
internal fun hueColour(hue: Float, lightness: Float = 0.72f, chroma: Float = 0.13f): Color {
    val angle = hue * PI.toFloat() / 180f
    val lab = floatArrayOf(lightness, cos(angle) * chroma, sin(angle) * chroma)
    OkColor.toScreen(lab)
    return Color(lab[0], lab[1], lab[2])
}

// ---- Mixer

/** The eight colour families; the rim shows the colour as it was, the middle as it becomes. */
@Composable
private fun ColourDots(desk: DeskState, bench: GradeBench, room: DpSize) {
    val field = ((room.width - 28.dp) / MixerBand.entries.size).coerceAtMost(44.dp)
    Row(Modifier.pad().padding(horizontal = 4.dp)) {
        for (band in MixerBand.entries) {
            val chosen = band == desk.band
            val shift = bench.grade.band(band)
            val before = remember(band) { hueColour(band.hue) }
            val after = hueColour(
                hue = band.hue + shift.hue * 30f,
                lightness = (0.72f + shift.luminance * 0.2f).coerceIn(0.2f, 0.95f),
                chroma = 0.13f * (1f + shift.saturation),
            )
            Box(
                modifier = Modifier
                    .size(field, 46.dp)
                    .pushKey(role = Role.RadioButton, depth = 0.12f) { desk.band = band }
                    .semantics {
                        contentDescription = band.label
                        selected = chosen
                    }
                    .drawBehind {
                        val radius = minOf(size.width * 0.5f - 3.dp.toPx(), (if (chosen) 13.dp else 10.dp).toPx())
                        drawCircle(before, radius)
                        drawCircle(Color.Black.copy(alpha = 0.55f), radius - 2.4.dp.toPx())
                        drawCircle(after, radius - 3.6.dp.toPx())
                        if (chosen) drawCircle(Color.White, radius + 1.6.dp.toPx(), style = Stroke(1.6.dp.toPx()))
                        if (!shift.isNeutral) drawCircle(Color.White, 1.7.dp.toPx(), Offset(center.x, size.height - 4.5.dp.toPx()))
                    },
            )
        }
    }
}

// ---- Wheels

/** One wheel per part of the picture, side by side as on a colour grading desk. */
@Composable
private fun WheelRow(desk: DeskState, bench: GradeBench, room: DpSize) {
    val across = minOf((room.width - 58.dp) / ToneRegion.entries.size, room.height * 0.42f, 88.dp)
    if (across < 40.dp) return
    Row(
        modifier = Modifier.pad().padding(start = 6.dp, end = 6.dp, top = 7.dp, bottom = 5.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        for (region in ToneRegion.entries) {
            val chosen = region == desk.region
            val shift = bench.grade.wheel(region)
            Column(Modifier.width(across), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Wheel(region, desk, bench, chosen, Modifier.size(across))
                val letters = if (across < 66.dp) Engraving.label.copy(fontSize = 8.sp, letterSpacing = 0.sp) else Engraving.label
                Row(Modifier.underlined(chosen).padding(bottom = 4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    EngravedLabel(region.label, color = Color.White.copy(alpha = if (chosen) 1f else 0.72f), style = letters)
                    val light = (shift.luminance * 100f).roundToInt()
                    if (light != 0 && across >= 80.dp) EngravedLabel(if (light > 0) "+$light" else "$light", color = Color.White, style = letters)
                }
            }
        }
    }
}

/**
 * Pushes colour into one [region]: the direction is the colour, the distance from the middle how much of
 * it. The point moves slower than the finger, because small steps matter here.
 */
@Composable
private fun Wheel(region: ToneRegion, desk: DeskState, bench: GradeBench, chosen: Boolean, modifier: Modifier) {
    val touch = LocalTouch.current
    val accent = RetroAccent
    val shift = bench.grade.wheel(region)
    val strength = WheelMath.strength(shift)
    val hue = WheelMath.hue(shift)
    Spacer(
        modifier = modifier
            .semantics {
                contentDescription = "Roda ${region.label}"
                stateDescription = if (hue == null) "di tengah" else "${WheelMath.word(hue)}, ${(strength * 100f).roundToInt()} persen"
            }
            .pointerInput(region) {
                var lastTap = 0L
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    touch.feel(Feel.PRESS, 0.6f)
                    desk.region = region
                    val radius = size.width / 2f
                    val now = bench.grade.wheel(region)
                    var place = Offset(now.x, now.y)
                    var inMiddle = place == Offset.Zero
                    var travelled = 0f
                    while (true) {
                        val pointer = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                        val move = pointer.positionChange()
                        pointer.consume()
                        if (!pointer.pressed) {
                            val tapped = travelled < viewConfiguration.touchSlop
                            if (tapped && pointer.uptimeMillis - lastTap < DOUBLE_TAP_MS) {
                                touch.feel(Feel.LAND)
                                bench.change("${region.name}_middle", bench.grade.withWheel(region, WheelShift()))
                            }
                            lastTap = if (tapped) pointer.uptimeMillis else 0L
                            break
                        }
                        if (move == Offset.Zero) continue
                        travelled += move.getDistance()
                        // A resting finger always trembles a little.
                        if (travelled < viewConfiguration.touchSlop * 0.5f) continue
                        place += Offset(move.x, -move.y) / radius * WHEEL_GEAR
                        val length = place.getDistance()
                        if (length > 1f) {
                            place /= length
                            if (length - move.getDistance() / radius * WHEEL_GEAR <= 1f) touch.feel(Feel.STOP, 0.6f)
                        }
                        // The middle holds the point, so "no colour" can be found without looking.
                        val held = length < MIDDLE
                        if (held != inMiddle) touch.feel(if (held) Feel.NOTCH else Feel.TICK)
                        inMiddle = held
                        val light = bench.grade.wheel(region).luminance
                        val next = if (held) WheelShift(luminance = light) else WheelShift(place.x, place.y, light)
                        WheelMath.hue(next)?.let { desk.point(region, it) }
                        bench.change("${region.name}_wheel", bench.grade.withWheel(region, next))
                    }
                }
            }
            .drawBehind {
                val outer = size.minDimension / 2f
                val rim = 3.4.dp.toPx()
                drawCircle(Color.Black.copy(alpha = 0.42f), outer)
                drawCircle(rimBrush, outer - rim / 2f, alpha = if (chosen) 1f else 0.62f, style = Stroke(rim))
                val inner = outer - rim - 1.dp.toPx()
                val thin = 0.8.dp.toPx()
                for (part in listOf(0.5f, 1f)) drawCircle(Color.White.copy(alpha = 0.15f), inner * part, style = Stroke(thin))
                drawLine(Color.White.copy(alpha = 0.15f), center - Offset(inner, 0f), center + Offset(inner, 0f), thin)
                drawLine(Color.White.copy(alpha = 0.15f), center - Offset(0f, inner), center + Offset(0f, inner), thin)
                val point = center + Offset(shift.x, -shift.y) * (inner - 4.dp.toPx())
                val colour = if (hue == null) Color.White else hueColour(hue, chroma = 0.05f + 0.1f * strength)
                if (hue != null) drawLine(colour, center, point, 1.6.dp.toPx())
                drawCircle(Color.Black.copy(alpha = 0.6f), 6.4.dp.toPx(), point)
                drawCircle(colour, 5.dp.toPx(), point)
                drawCircle(if (chosen) accent else Color.White.copy(alpha = 0.9f), 5.4.dp.toPx(), point, style = Stroke(1.4.dp.toPx()))
            },
    )
}

/** The colour circle against the clock, starting on the right: pink, yellow at the top, green, blue at the bottom. */
private val rimBrush: Brush by lazy { Brush.sweepGradient(List(37) { hueColour(360f - it * 10f, chroma = 0.14f) }) }

// ---- Curve

/** The curve of the chosen channel with its five points, over the brightness of the picture. */
@Composable
private fun CurvePad(desk: DeskState, bench: GradeBench, room: DpSize, histogram: Histogram?) {
    // Half of the picture stays free, unless it is so flat that nothing could be touched any more.
    val tall = maxOf(room.height * 0.52f, minOf(room.height - 34.dp, 128.dp))
    val across = minOf(room.width - 64.dp, tall, 188.dp)
    if (across < 88.dp) return
    Row(Modifier.pad(), verticalAlignment = Alignment.CenterVertically) {
        Column {
            for (channel in CurveChannel.entries) {
                val chosen = channel == desk.channel
                val changed = bench.grade.curves[channel] != null
                Box(
                    modifier = Modifier
                        .size(38.dp, (across + 16.dp) / CurveChannel.entries.size)
                        .pushKey(role = Role.RadioButton, depth = 0.12f) { desk.channel = channel }
                        .semantics {
                            contentDescription = "Kanal ${channel.label}"
                            selected = chosen
                        }
                        .drawBehind {
                            val colour = channelColour(channel)
                            if (chosen) drawCircle(colour, 6.5.dp.toPx()) else drawCircle(colour.copy(alpha = 0.75f), 5.5.dp.toPx(), style = Stroke(1.6.dp.toPx()))
                            if (chosen) drawCircle(Color.White, 9.6.dp.toPx(), style = Stroke(1.4.dp.toPx()))
                            if (changed) drawCircle(RetroAccent, 1.8.dp.toPx(), center + Offset(12.dp.toPx(), -8.dp.toPx()))
                        },
                )
            }
        }
        CurveGraph(desk, bench, histogram, Modifier.padding(end = 8.dp, top = 8.dp, bottom = 8.dp).size(across))
    }
}

private fun channelColour(channel: CurveChannel): Color = when (channel) {
    CurveChannel.MASTER -> Color(0xFFF2EDE2)
    CurveChannel.RED -> Color(0xFFFF6A5C)
    CurveChannel.GREEN -> Color(0xFF67D27B)
    CurveChannel.BLUE -> Color(0xFF6FA8FF)
}

@Composable
private fun CurveGraph(desk: DeskState, bench: GradeBench, histogram: Histogram?, modifier: Modifier) {
    val touch = LocalTouch.current
    val accent = RetroAccent
    val grade = bench.grade
    val lines = remember(grade.curves) { CurveChannel.entries.associateWith { ToneCurve(grade.curve(it)) } }
    Spacer(
        modifier = modifier
            .semantics { contentDescription = "Kurva ${desk.channel.label}" }
            .pointerInput(Unit) {
                var lastTap = 0L
                var lastPlace = -1
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    touch.feel(Feel.PRESS, 0.6f)
                    val last = ColorGrade.CURVE_POINTS - 1
                    val place = (down.position.x / size.width * last).roundToInt().coerceIn(0, last)
                    desk.choose(DeskTab.CURVES, curveKey(place))
                    val number = GradeNumbers.of(desk.channel)[place]
                    var value = number.read(bench.grade)
                    var straight = value == 0f
                    var travelled = 0f
                    while (true) {
                        val pointer = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                        val move = pointer.positionChange()
                        pointer.consume()
                        if (!pointer.pressed) {
                            val tapped = travelled < viewConfiguration.touchSlop
                            if (tapped && place == lastPlace && pointer.uptimeMillis - lastTap < DOUBLE_TAP_MS) {
                                touch.feel(Feel.LAND)
                                bench.change("${number.key}_middle", number.write(bench.grade, 0f))
                            }
                            lastTap = if (tapped) pointer.uptimeMillis else 0L
                            lastPlace = place
                            break
                        }
                        if (move == Offset.Zero) continue
                        travelled += move.getDistance()
                        if (travelled < viewConfiguration.touchSlop * 0.5f) continue
                        val before = value
                        value = (value - move.y / size.height * CURVE_GEAR).coerceIn(number.low, number.high)
                        if (value != before && (value == number.low || value == number.high)) touch.feel(Feel.STOP, 0.6f)
                        val held = abs(value) < STRAIGHT_HOLD
                        if (held != straight) touch.feel(if (held) Feel.NOTCH else Feel.TICK)
                        straight = held
                        bench.change(number.key, number.write(bench.grade, if (held) 0f else value))
                    }
                }
            }
            .drawBehind {
                val thin = 0.8.dp.toPx()
                histogram?.let { drawTones(it, desk.channel) }
                for (i in 0..4) {
                    val at = size.width * i / 4f
                    drawLine(Color.White.copy(alpha = 0.14f), Offset(at, 0f), Offset(at, size.height), thin)
                    drawLine(Color.White.copy(alpha = 0.14f), Offset(0f, at), Offset(size.width, at), thin)
                }
                drawLine(Color.White.copy(alpha = 0.28f), Offset(0f, size.height), Offset(size.width, 0f), thin)
                for (channel in CurveChannel.entries) {
                    if (channel != desk.channel && grade.curves[channel] != null) drawCurve(lines.getValue(channel), channelColour(channel).copy(alpha = 0.5f), 1.2.dp.toPx())
                }
                val colour = channelColour(desk.channel)
                val line = lines.getValue(desk.channel)
                drawCurve(line, Color.Black.copy(alpha = 0.5f), 4.dp.toPx())
                drawCurve(line, colour, 2.dp.toPx())
                val chosen = desk.field(DeskTab.CURVES)
                grade.curve(desk.channel).forEachIndexed { place, height ->
                    val point = Offset(size.width * place / (ColorGrade.CURVE_POINTS - 1f), size.height * (1f - height))
                    val held = curveKey(place) == chosen
                    drawCircle(Color.Black.copy(alpha = 0.6f), (if (held) 7.6.dp else 5.6.dp).toPx(), point)
                    drawCircle(if (held) accent else colour, (if (held) 6.dp else 4.2.dp).toPx(), point)
                    if (held) drawCircle(Color.White, 6.4.dp.toPx(), point, style = Stroke(1.4.dp.toPx()))
                }
            },
    )
}

private fun DrawScope.drawCurve(curve: ToneCurve, colour: Color, width: Float) {
    val path = Path()
    for (step in 0..CURVE_STEPS) {
        val x = step / CURVE_STEPS.toFloat()
        val y = size.height * (1f - curve.at(x))
        if (step == 0) path.moveTo(0f, y) else path.lineTo(size.width * x, y)
    }
    drawPath(path, colour, style = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

/** The tones of one channel as a faint shape behind its curve. */
private fun DrawScope.drawTones(histogram: Histogram, channel: CurveChannel) {
    val heights = when (channel) {
        CurveChannel.MASTER -> histogram.luma
        CurveChannel.RED -> histogram.red
        CurveChannel.GREEN -> histogram.green
        CurveChannel.BLUE -> histogram.blue
    }
    drawPath(tonePath(heights, size.width, size.height, size.height * 0.62f), channelColour(channel).copy(alpha = 0.2f))
}

/** The outline of [heights] standing on the line [bottom]. */
internal fun tonePath(heights: FloatArray, width: Float, bottom: Float, tall: Float): Path = Path().apply {
    moveTo(0f, bottom)
    heights.forEachIndexed { index, height -> lineTo(width * index / (heights.size - 1f), bottom - tall * height) }
    lineTo(width, bottom)
    close()
}

private const val DOUBLE_TAP_MS = 320L

/** How far the point of a wheel follows the finger; 1 would be the same way. */
private const val WHEEL_GEAR = 0.6f
private const val MIDDLE = 0.045f
private const val CURVE_GEAR = 0.75f
private const val STRAIGHT_HOLD = 0.012f
private const val CURVE_STEPS = 60
