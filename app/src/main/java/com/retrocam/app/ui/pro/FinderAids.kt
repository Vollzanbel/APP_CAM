package com.retrocam.app.ui.pro

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.retrocam.app.camera.ProMath
import com.retrocam.app.ui.kit.Corners
import com.retrocam.app.ui.kit.Feel
import com.retrocam.app.ui.kit.LocalTouch
import com.retrocam.app.ui.kit.engraved
import com.retrocam.app.ui.theme.Engraving
import com.retrocam.app.ui.theme.RetroAccent
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/** The tones of the live picture on a small plate; the ends light up when parts of it are pure black or pure white. */
@Composable
fun HistogramPlate(histogram: Histogram?, modifier: Modifier = Modifier) {
    val accent = RetroAccent
    Spacer(
        modifier = modifier
            .size(112.dp, 58.dp)
            .semantics { contentDescription = "Histogram" }
            .clip(Corners.key)
            .drawBehind {
                drawRect(Color.Black.copy(alpha = 0.56f))
                val edge = 5.dp.toPx()
                val width = size.width - 2 * edge
                val bottom = size.height - edge
                val tall = bottom - edge
                for (part in 1..3) drawLine(Color.White.copy(alpha = 0.13f), Offset(edge + width * part / 4f, edge), Offset(edge + width * part / 4f, bottom), 0.8.dp.toPx())
                drawLine(Color.White.copy(alpha = 0.3f), Offset(edge, bottom), Offset(size.width - edge, bottom), 0.8.dp.toPx())
                if (histogram == null) return@drawBehind
                translate(left = edge) {
                    // Where all three colours lie on top of each other the shape turns white.
                    for ((heights, colour) in listOf(histogram.red to Color(0xFFD8402F), histogram.green to Color(0xFF35A84E), histogram.blue to Color(0xFF3F78E0))) {
                        drawPath(tonePath(heights, width, bottom, tall), colour.copy(alpha = 0.62f), blendMode = BlendMode.Plus)
                    }
                    drawPath(tonePath(histogram.luma, width, bottom, tall), Color.White.copy(alpha = 0.85f), style = Stroke(1.dp.toPx()))
                }
                val mark = 5.dp.toPx()
                if (histogram.lostDark > LOST) drawRect(accent, Offset.Zero, Size(mark * 0.7f, size.height))
                if (histogram.lostBright > LOST) drawRect(accent, Offset(size.width - mark * 0.7f, 0f), Size(mark * 0.7f, size.height))
            },
    )
}

/** Room the plate takes from the top of the picture. */
val HistogramRoom = 66.dp

/**
 * The light meter of an exposure set by hand: how many [stops] the photo gets too bright or too dark, in
 * thirds from -3 to +3. Further away the needle turns into an arrow at the end.
 */
@Composable
fun MeterScale(stops: Float, modifier: Modifier = Modifier) {
    val accent = RetroAccent
    val measurer = rememberTextMeasurer(cacheSize = 8)
    val needle by animateFloatAsState(stops.coerceIn(-METER_END - 0.4f, METER_END + 0.4f), spring(dampingRatio = 0.9f, stiffness = 180f), label = "needle")
    Spacer(
        modifier = modifier
            .size(176.dp, 40.dp)
            .semantics { contentDescription = "Meter cahaya, ${ProMath.formatStops(stops)}" }
            .clip(Corners.key)
            .drawBehind {
                drawRect(Color.Black.copy(alpha = 0.56f))
                val edge = 17.dp.toPx()
                val third = (size.width - 2 * edge) / (METER_END * 6)
                val foot = 26.dp.toPx()
                fun place(at: Float) = size.width / 2f + at * 3f * third
                for (line in -METER_END.toInt() * 3..METER_END.toInt() * 3) {
                    val whole = line % 3 == 0
                    val x = place(line / 3f)
                    drawLine(Color.White.copy(alpha = if (whole) 0.95f else 0.55f), Offset(x, foot - (if (whole) 7.dp else 4.dp).toPx()), Offset(x, foot), (if (whole) 1.5.dp else 1.dp).toPx())
                    if (!whole) continue
                    val name = measurer.measure(engraved((abs(line) / 3).toString(), Engraving.label), Engraving.label)
                    drawText(name, Color.White.copy(alpha = 0.8f), Offset(x - name.size.width / 2f, 4.dp.toPx()))
                }
                // Signs at the ends say which side is the bright one.
                val sign = 3.dp.toPx()
                val level = foot - 3.5.dp.toPx()
                for (side in listOf(-1f, 1f)) {
                    val x = size.width / 2f + side * (size.width / 2f - 8.dp.toPx())
                    drawLine(Color.White.copy(alpha = 0.7f), Offset(x - sign, level), Offset(x + sign, level), 1.2.dp.toPx())
                    if (side > 0f) drawLine(Color.White.copy(alpha = 0.7f), Offset(x, level - sign), Offset(x, level + sign), 1.2.dp.toPx())
                }
                val x = place(needle.coerceIn(-METER_END, METER_END))
                val top = foot + 2.5.dp.toPx()
                val half = 4.5.dp.toPx()
                drawPath(
                    Path().apply {
                        when {
                            // Lies on its side and points out of the scale.
                            abs(needle) > METER_END + 0.05f -> {
                                val way = if (needle > 0f) 1f else -1f
                                moveTo(x - way * half, top)
                                lineTo(x + way * half, top + half)
                                lineTo(x - way * half, top + 2 * half)
                            }
                            else -> {
                                moveTo(x, top)
                                lineTo(x + half, top + 1.7f * half)
                                lineTo(x - half, top + 1.7f * half)
                            }
                        }
                        close()
                    },
                    accent,
                )
            },
    )
}

private const val METER_END = 3f

/** A line through the middle that stays level while the phone leans. [lean] is null while the phone lies flat. */
@Composable
fun LevelLine(lean: Float?, modifier: Modifier = Modifier) {
    if (lean == null) return
    val touch = LocalTouch.current
    val away = LevelMath.error(lean)
    val straight = abs(away) < LevelMath.STRAIGHT
    LaunchedEffect(straight) { if (straight) touch.feel(Feel.NOTCH, 0.7f) }
    val colour = if (straight) RetroAccent else Color.White
    Canvas(modifier = modifier) {
        val half = minOf(size.minDimension * 0.24f, 92.dp.toPx())
        val gap = half * 0.36f
        val thick = 1.8.dp.toPx()
        fun line(from: Offset, to: Offset, ink: Color, width: Float) {
            drawLine(Color.Black.copy(alpha = 0.4f * ink.alpha), from, to, width + 1.6.dp.toPx(), StrokeCap.Round)
            drawLine(ink, from, to, width, StrokeCap.Round)
        }
        // Two short marks belong to the camera, the line between them to the world.
        for (side in listOf(-1f, 1f)) {
            val near = center + turned(side * (half + 8.dp.toPx()), lean - away)
            val far = center + turned(side * (half + 20.dp.toPx()), lean - away)
            line(near, far, colour.copy(alpha = if (straight) 1f else 0.6f), thick)
            line(center + turned(side * gap, lean), center + turned(side * half, lean), colour, thick)
        }
        if (straight) drawCircle(colour, 2.2.dp.toPx())
    }
}

/** A point [far] along a line that leans the other way than the phone does. */
private fun turned(far: Float, lean: Float): Offset {
    val angle = -lean * PI.toFloat() / 180f
    return Offset(cos(angle) * far, sin(angle) * far)
}

/** From this share of the picture on, lost details are worth a warning. */
private const val LOST = 0.004f
