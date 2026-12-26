package com.retrocam.app.ui.film

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.retrocam.app.ui.AppIcon
import com.retrocam.app.ui.LineIcon
import com.retrocam.app.ui.kit.Feel
import com.retrocam.app.ui.kit.LocalTouch
import com.retrocam.app.ui.kit.RoundKey
import com.retrocam.app.ui.theme.Finish
import com.retrocam.app.ui.theme.RetroAccent
import com.retrocam.app.ui.theme.RetroTextPrimary
import com.retrocam.app.ui.theme.RetroTextSecondary
import com.retrocam.app.video.ClipPart
import com.retrocam.app.video.VideoWords
import kotlin.math.abs
import kotlin.math.roundToInt

/** What a finger on the strip has taken hold of. */
private enum class Grip { START, END, NEEDLE }

/**
 * A whole video as a strip of film. Two jaws hold the [part] that is used, and the needle stands at the picture on the
 * screen. A finger takes whatever lies closest to it.
 */
@Composable
fun TrimStrip(
    /** Pictures from the whole length, evenly spread; null for those that are not there yet. */
    frames: List<ImageBitmap?>,
    /** Length of the video, like all times here in microseconds. */
    length: Long,
    part: ClipPart,
    place: Long,
    /** What becomes of the part, in a few words. */
    result: String,
    onPart: (ClipPart) -> Unit,
    onPlace: (Long) -> Unit,
    modifier: Modifier = Modifier,
    /** True as long as a finger holds something. */
    onHeld: (Boolean) -> Unit = {},
) {
    val touch = LocalTouch.current
    val now by rememberUpdatedState(part)
    val change by rememberUpdatedState(onPart)
    val wind by rememberUpdatedState(onPlace)
    val hold by rememberUpdatedState(onHeld)
    val accent = RetroAccent
    val needle = RetroTextPrimary
    Column(modifier) {
        Row(modifier = Modifier.fillMaxWidth().padding(bottom = 5.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            TimeText(VideoWords.place(part.from))
            Text(text = result, style = MaterialTheme.typography.labelMedium, color = RetroTextPrimary, maxLines = 1)
            TimeText(VideoWords.place(part.until))
        }
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .semantics { contentDescription = "Bagian yang dipakai, ${VideoWords.place(part.from)} sampai ${VideoWords.place(part.until)}" }
                .pointerInput(length) {
                    val jaw = JawWidth.toPx()
                    val room = (size.width - 2 * jaw).coerceAtLeast(1f)
                    fun at(time: Long): Float = jaw + room * (time / length.coerceAtLeast(1L).toFloat())
                    fun time(x: Float): Long = ((x - jaw) / room * length).toLong().coerceIn(0L, length)
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        down.consume()
                        val toStart = abs(down.position.x - (at(now.from) - jaw / 2f))
                        val toEnd = abs(down.position.x - (at(now.until) + jaw / 2f))
                        val grip = when {
                            minOf(toStart, toEnd) > Reach.toPx() -> Grip.NEEDLE
                            toStart <= toEnd -> Grip.START
                            else -> Grip.END
                        }
                        // What is held stays under the finger where it was taken.
                        val lead = when (grip) {
                            Grip.START -> at(now.from) - down.position.x
                            Grip.END -> at(now.until) - down.position.x
                            Grip.NEEDLE -> 0f
                        }
                        fun move(x: Float) {
                            val wanted = time(x + lead)
                            when (grip) {
                                Grip.NEEDLE -> wind(wanted.coerceIn(now.from, now.until))
                                Grip.START -> now.startingAt(wanted).takeIf { it != now }?.let {
                                    if (it.length <= ClipPart.LEAST) touch.feel(Feel.STOP)
                                    change(it)
                                    wind(it.from)
                                }
                                Grip.END -> now.endingAt(wanted, length).takeIf { it != now }?.let {
                                    if (it.length <= ClipPart.LEAST) touch.feel(Feel.STOP)
                                    change(it)
                                    wind(it.until)
                                }
                            }
                        }
                        hold(true)
                        touch.feel(Feel.PRESS)
                        if (grip == Grip.NEEDLE) move(down.position.x)
                        horizontalDrag(down.id) {
                            it.consume()
                            move(it.position.x)
                        }
                        hold(false)
                    }
                },
        ) {
            val jaw = JawWidth.toPx()
            val room = size.width - 2 * jaw
            fun at(time: Long): Float = jaw + room * (time / length.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
            drawStrip(frames, jaw, room)
            val from = at(part.from)
            val until = at(part.until)
            drawRect(Color.Black.copy(alpha = 0.66f), Offset(jaw, 0f), Size((from - jaw).coerceAtLeast(0f), size.height))
            drawRect(Color.Black.copy(alpha = 0.66f), Offset(until, 0f), Size((jaw + room - until).coerceAtLeast(0f), size.height))
            drawJaws(from, until, jaw, accent)
            drawNeedle(at(place.coerceIn(part.from, part.until)), needle)
        }
    }
}

/** What stands below a video that is being cut: the key that plays it, and beside it the [strip]. */
@Composable
fun TrimRow(playing: Boolean, enabled: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier, strip: @Composable (Modifier) -> Unit) {
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        RoundKey(description = if (playing) "Jeda video" else "Putar video", onClick = onToggle, size = 54.dp, enabled = enabled) {
            LineIcon(icon = if (playing) AppIcon.PAUSE else AppIcon.PLAY, tint = Finish.current.ringInk, modifier = Modifier.size(20.dp))
        }
        strip(Modifier.weight(1f))
    }
}

@Composable
private fun TimeText(text: String) = Text(text = text, style = MaterialTheme.typography.labelMedium, color = RetroTextSecondary, maxLines = 1)

/** The film with its holes and pictures, between the places where the jaws can go. */
private fun DrawScope.drawStrip(frames: List<ImageBitmap?>, left: Float, width: Float) {
    drawRect(FilmBase, Offset(left, 0f), Size(width, size.height))
    val edge = 8.dp.toPx()
    val pitch = 10.dp.toPx()
    val hole = Size(5.5.dp.toPx(), 3.8.dp.toPx())
    val count = (width / pitch).roundToInt().coerceAtLeast(1)
    for (index in 0 until count) {
        val x = left + width / count * (index + 0.5f) - hole.width / 2f
        for (y in listOf((edge - hole.height) / 2f, size.height - (edge + hole.height) / 2f)) drawRoundRect(Hole, Offset(x, y), hole, CornerRadius(1.2.dp.toPx()))
    }
    if (frames.isEmpty()) return
    val each = width / frames.size
    val high = size.height - 2 * edge
    frames.forEachIndexed { index, frame ->
        if (frame == null) return@forEachIndexed
        val x = left + each * index
        clipRect(x, edge, x + each - 1f, edge + high) {
            val scale = maxOf(each / frame.width, high / frame.height)
            val drawn = IntSize((frame.width * scale).roundToInt(), (frame.height * scale).roundToInt())
            drawImage(frame, dstOffset = IntOffset((x + (each - drawn.width) / 2f).roundToInt(), (edge + (high - drawn.height) / 2f).roundToInt()), dstSize = drawn)
        }
    }
}

private fun DrawScope.drawJaws(from: Float, until: Float, jaw: Float, color: Color) {
    val bar = 2.dp.toPx()
    val round = CornerRadius(3.dp.toPx())
    drawRect(color, Offset(from, 0f), Size((until - from).coerceAtLeast(0f), bar))
    drawRect(color, Offset(from, size.height - bar), Size((until - from).coerceAtLeast(0f), bar))
    for (left in listOf(from - jaw, until)) {
        drawRoundRect(color, Offset(left, 0f), Size(jaw, size.height), round)
        // Two grooves for the finger.
        for (step in listOf(-1.6f, 1.6f)) {
            val x = left + jaw / 2f + step.dp.toPx()
            drawLine(Color.Black.copy(alpha = 0.55f), Offset(x, size.height * 0.34f), Offset(x, size.height * 0.66f), strokeWidth = 1.2.dp.toPx())
        }
    }
}

private fun DrawScope.drawNeedle(x: Float, color: Color) {
    val half = 4.dp.toPx()
    drawLine(Color.Black.copy(alpha = 0.5f), Offset(x, 0f), Offset(x, size.height), strokeWidth = 4.dp.toPx())
    drawLine(color, Offset(x, 0f), Offset(x, size.height), strokeWidth = 2.dp.toPx())
    drawPath(
        Path().apply {
            moveTo(x - half, -2.dp.toPx())
            lineTo(x + half, -2.dp.toPx())
            lineTo(x, 5.dp.toPx())
            close()
        },
        color,
    )
}

private val JawWidth = 13.dp
private val Reach = 26.dp
private val FilmBase = Color(0xFF241A12)
private val Hole = Color(0xFF0E0B09)
