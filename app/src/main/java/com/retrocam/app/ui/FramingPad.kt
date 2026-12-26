package com.retrocam.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.retrocam.app.edit.Framing
import com.retrocam.app.ui.kit.Feel
import com.retrocam.app.ui.kit.LocalTouch
import com.retrocam.app.ui.theme.RetroAccent
import kotlin.math.abs
import kotlin.math.min

/** Room around the frame: for its corners, and beside them for the gesture that leads back on many phones. */
private val SideRoom = 30.dp
private val EndRoom = 22.dp

private val CornerReach = 34.dp
private val EdgeReach = 22.dp

private const val DIM = 0.66f
private const val DIM_HELD = 0.42f

/** Where the photo lies and where the frame is, in pixels of the screen and as seen from the middle of the pad. */
private data class Seen(
    /** Place of the photo that lies in the middle, in heights of the turned photo. */
    val x: Float,
    val y: Float,
    /** Pixels for one height of the turned photo. */
    val scale: Float,
    val frameX: Float,
    val frameY: Float,
    val width: Float,
    val height: Float,
    val tilt: Float,
    /** All of it turned by this many degrees. */
    val angle: Float = 0f,
    /** All of it as wide as this; -1 for its mirror picture. */
    val flip: Float = 1f,
) {
    fun towards(other: Seen, part: Float): Seen {
        fun mix(from: Float, to: Float) = from + (to - from) * part
        return Seen(
            mix(x, other.x), mix(y, other.y), mix(scale, other.scale), mix(frameX, other.frameX), mix(frameY, other.frameY),
            mix(width, other.width), mix(height, other.height), mix(tilt, other.tilt), mix(angle, other.angle), mix(flip, other.flip),
        )
    }
}

/** The frame of [frame] on a photo that lies as in [view] and is as large as the frame of [scale] allows. */
private fun Density.seen(photo: Float, area: Size, frame: Framing, view: Framing = frame, scale: Framing = frame): Seen {
    val kept = frame.frame(photo)
    val middle = view.frame(photo)
    val unit = scale.frame(photo).let { min((area.width - 2 * SideRoom.toPx()) / it.width, (area.height - 2 * EndRoom.toPx()) / it.height) }.coerceAtLeast(1f)
    val (x, y) = frame.asSeen(kept.x - middle.x, kept.y - middle.y)
    return Seen(middle.x, middle.y, unit, x * unit, y * unit, kept.width * unit, kept.height * unit, frame.tilt)
}

/** Which side of the frame is held: -1 the left or upper one, 1 the right or lower one, 0 none. */
private data class Grip(val sideX: Int, val sideY: Int)

/** The side or corner that a finger takes hold of [x], [y] beside the middle; null for the photo itself. */
private fun Seen.gripAt(x: Float, y: Float, corner: Float, edge: Float): Grip? {
    val fromMiddleX = abs(x - frameX)
    val fromMiddleY = abs(y - frameY)
    // In a small frame the middle stays free for moving the photo.
    val inX = min(corner, width / 3.2f)
    val inY = min(corner, height / 3.2f)
    val outX = fromMiddleX - width / 2f
    val outY = fromMiddleY - height / 2f
    if (outX > corner || outY > corner) return null
    val sideX = if (x < frameX) -1 else 1
    val sideY = if (y < frameY) -1 else 1
    return when {
        outX > -inX && outY > -inY -> Grip(sideX, sideY)
        outX > -min(edge, inX) && outX < edge -> Grip(sideX, 0)
        outY > -min(edge, inY) && outY < edge -> Grip(0, sideY)
        else -> null
    }
}

/**
 * A photo below a frame. The frame stays in the middle: a finger on the photo pushes it along below, two fingers bring
 * it closer, and the sides and corners of the frame can be pulled.
 */
@Composable
fun FramingPad(photo: ImageBitmap, bench: FramingBench, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val touch = LocalTouch.current
    val aspect = photo.width.toFloat() / photo.height
    // The framing at the moment a side was taken hold of. Until it is let go the photo lies still.
    var held by remember { mutableStateOf<Framing?>(null) }
    var grip by remember { mutableStateOf<Grip?>(null) }
    var touched by remember { mutableStateOf(false) }
    val glide = bench.glide
    val way = remember(glide) { Animatable(if (glide == null) 1f else 0f) }
    LaunchedEffect(glide) {
        if (glide == null) return@LaunchedEffect
        var landed = false
        way.animateTo(1f, spring(dampingRatio = 0.92f, stiffness = 190f)) {
            if (!landed && value > 0.985f) {
                landed = true
                touch.feel(Feel.LAND, 0.4f)
            }
        }
    }
    val leaning = bench.field == FramingBench.TILT
    val dim by animateFloatAsState(if (touched) DIM_HELD else DIM, tween(180), label = "dim")
    val lines by animateFloatAsState(if (touched || leaning) 1f else 0.35f, tween(180), label = "lines")

    Canvas(
        modifier = modifier
            .clipToBounds()
            .semantics { contentDescription = "Foto di bawah bingkai potongan" }
            .pointerInput(bench, aspect, enabled) {
                if (!enabled) return@pointerInput
                val area = Size(size.width.toFloat(), size.height.toFloat())
                awaitEachGesture {
                    val down = awaitFirstDown()
                    val start = bench.framing
                    val before = seen(aspect, area, start)
                    val pulled = before.gripAt(down.position.x - area.width / 2f, down.position.y - area.height / 2f, CornerReach.toPx(), EdgeReach.toPx())
                    var gone = Offset.Zero
                    var pulling = false
                    var pushing = false
                    var stopped = false
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val fingers = event.changes.filter { it.pressed }
                            if (fingers.isEmpty()) break
                            if (pulled != null && !pushing && (pulling || fingers.size == 1)) {
                                // The finger that took hold leads, whatever other fingers do.
                                gone += (event.changes.firstOrNull { it.id == down.id } ?: fingers.first()).positionChange()
                                if (!pulling && gone.getDistance() > viewConfiguration.touchSlop) {
                                    pulling = true
                                    held = start
                                    grip = pulled
                                    touched = true
                                    touch.feel(Feel.PRESS, 0.6f)
                                }
                                if (pulling) {
                                    val next = start.pulled(aspect, pulled.sideX, pulled.sideY, gone.x / before.scale, gone.y / before.scale, keep = !bench.hold.isFree)
                                    // The end of the photo can be felt.
                                    val ends = next == bench.framing && gone.getDistance() > 0f && event.changes.any { it.positionChange() != Offset.Zero }
                                    if (ends && !stopped) touch.feel(Feel.STOP, 0.6f)
                                    stopped = ends
                                    bench.drag(next)
                                }
                            } else {
                                val pan = event.calculatePan()
                                val zoom = event.calculateZoom()
                                gone += pan
                                if (!pushing && (gone.getDistance() > viewConfiguration.touchSlop || abs(zoom - 1f) > 0.01f || fingers.size > 1)) {
                                    pushing = true
                                    touched = true
                                }
                                if (pushing) {
                                    val now = bench.framing
                                    val unit = seen(aspect, area, now).scale
                                    val middle = event.calculateCentroid().takeIf { it != Offset.Unspecified } ?: down.position
                                    bench.drag(
                                        now.zoomed(aspect, zoom, (middle.x - area.width / 2f) / unit, (middle.y - area.height / 2f) / unit)
                                            .moved(aspect, pan.x / unit, pan.y / unit),
                                    )
                                }
                            }
                            event.changes.forEach { it.consume() }
                        }
                    } finally {
                        // Also when the touch is taken away, for example because the phone turns.
                        if (pulling) bench.settle(start)
                        held = null
                        grip = null
                        touched = false
                    }
                }
            },
    ) {
        val framing = bench.framing
        val still = held
        val target = if (still == null) seen(aspect, size, framing) else seen(aspect, size, framing, still, still)
        val from = glide?.takeIf { still == null && way.value < 1f }?.let {
            seen(aspect, size, it.frame, it.view, it.scale).copy(angle = it.angle, flip = if (it.mirrored) -1f else 1f)
        }
        val now = from?.towards(target, way.value) ?: target
        withTransform({
            translate(center.x, center.y)
            scale(now.flip, 1f, Offset.Zero)
            rotate(now.angle, Offset.Zero)
        }) {
            draw(photo, framing, now, aspect)
            frame(now, dim, lines, fine = leaning, grip = grip)
        }
    }
}

private fun DrawScope.draw(photo: ImageBitmap, framing: Framing, seen: Seen, aspect: Float) = withTransform({
    rotate(seen.tilt, Offset.Zero)
    scale(seen.scale, seen.scale, Offset.Zero)
    // From here on the turned photo reaches from 0, 0 to its width and 1.
    translate(framing.turned(aspect) / 2f - seen.x, 0.5f - seen.y)
    rotate(framing.quarters * 90f, Offset.Zero)
    if (framing.mirrored) scale(-1f, 1f, Offset.Zero)
    val pixel = 1f / if (framing.quarters % 2 == 0) photo.height else photo.width
    scale(pixel, pixel, Offset.Zero)
    translate(-photo.width / 2f, -photo.height / 2f)
}) { drawImage(photo) }

private fun DrawScope.frame(seen: Seen, dim: Float, lines: Float, fine: Boolean, grip: Grip?) {
    val left = seen.frameX - seen.width / 2f
    val top = seen.frameY - seen.height / 2f
    val right = left + seen.width
    val bottom = top + seen.height
    val far = (size.width + size.height) * 2f
    clipRect(left, top, right, bottom, ClipOp.Difference) { drawRect(Color.Black.copy(alpha = dim), Offset(-far, -far), Size(2 * far, 2 * far)) }

    val hair = 1.dp.toPx()
    fun upright(x: Float, alpha: Float) = drawLine(Color.White.copy(alpha = alpha), Offset(x, top), Offset(x, bottom), hair)
    fun lying(y: Float, alpha: Float) = drawLine(Color.White.copy(alpha = alpha), Offset(left, y), Offset(right, y), hair)
    if (fine) {
        // Small squares from the middle outwards: something straight is always close to a line.
        val step = min(seen.width, seen.height) / 7f
        var at = 0f
        while (at < seen.width / 2f) {
            val alpha = if (at == 0f) 0.5f else 0.26f
            upright(seen.frameX + at, alpha)
            if (at > 0f) upright(seen.frameX - at, alpha)
            at += step
        }
        at = 0f
        while (at < seen.height / 2f) {
            val alpha = if (at == 0f) 0.5f else 0.26f
            lying(seen.frameY + at, alpha)
            if (at > 0f) lying(seen.frameY - at, alpha)
            at += step
        }
    } else {
        for (part in 1..2) {
            upright(left + seen.width * part / 3f, 0.55f * lines)
            lying(top + seen.height * part / 3f, 0.55f * lines)
        }
    }
    drawRect(Color.White.copy(alpha = 0.85f), Offset(left, top), Size(seen.width, seen.height), style = Stroke(hair))

    // Angles of metal at the corners, and a short bar where a side can be pulled.
    val thick = 3.dp.toPx()
    val gap = thick / 2f
    val arm = min(22.dp.toPx(), min(seen.width, seen.height) / 3f)
    for (sideX in intArrayOf(-1, 1)) for (sideY in intArrayOf(-1, 1)) {
        val x = seen.frameX + sideX * (seen.width / 2f + gap)
        val y = seen.frameY + sideY * (seen.height / 2f + gap)
        val color = if (grip == Grip(sideX, sideY)) RetroAccent else Color.White
        drawLine(color, Offset(x + sideX * gap, y), Offset(x - sideX * arm, y), thick)
        drawLine(color, Offset(x, y + sideY * gap), Offset(x, y - sideY * arm), thick)
    }
    val bar = 11.dp.toPx()
    for (side in intArrayOf(-1, 1)) {
        if (seen.height > 96.dp.toPx()) {
            val x = seen.frameX + side * (seen.width / 2f + gap)
            drawLine(if (grip == Grip(side, 0)) RetroAccent else Color.White, Offset(x, seen.frameY - bar), Offset(x, seen.frameY + bar), thick)
        }
        if (seen.width > 96.dp.toPx()) {
            val y = seen.frameY + side * (seen.height / 2f + gap)
            drawLine(if (grip == Grip(0, side)) RetroAccent else Color.White, Offset(seen.frameX - bar, y), Offset(seen.frameX + bar, y), thick)
        }
    }
}
