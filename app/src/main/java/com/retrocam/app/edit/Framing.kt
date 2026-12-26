package com.retrocam.app.edit

import com.retrocam.app.camera.FrameTransform.Dimensions
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/** A frame that lies on a turned photo: its middle and its sides, measured in heights of that photo. */
data class PhotoFrame(val x: Float, val y: Float, val width: Float, val height: Float) {
    val shape: Float get() = width / height

    /** The frame [part] of the way from this one to [other]. */
    fun towards(other: PhotoFrame, part: Float): PhotoFrame {
        fun mix(from: Float, to: Float) = from + (to - from) * part
        return PhotoFrame(mix(x, other.x), mix(y, other.y), mix(width, other.width), mix(height, other.height))
    }
}

/**
 * How a photo is cut and turned. It is mirrored first, then turned by quarters, then by hand, and what lies in the
 * [frame] is kept; the frame never reaches beyond the photo. All numbers are parts of the photo, so they mean the
 * same for a small copy and for the whole file. Where a function asks for the photo, it wants its width by its
 * height before anything is turned.
 */
data class Framing(
    /** Quarter turns clockwise, 0 to 3. */
    val quarters: Int = 0,
    val mirrored: Boolean = false,
    /** Degrees the photo is turned clockwise by hand. */
    val tilt: Float = 0f,
    /** Middle of the frame, in parts of the turned photo. */
    val x: Float = 0.5f,
    val y: Float = 0.5f,
    /** Width by height of the frame; null stands for the shape of the photo itself. */
    val shape: Float? = null,
    /** How much closer the photo is than in the largest frame of this shape. A turned photo may need more than is asked for here. */
    val zoom: Float = 1f,
) {
    /** True when the photo stays exactly as it is. */
    val isWhole: Boolean get() = copy(shape = null) == WHOLE && shape == null

    /** Width by height of the photo after its quarter turns. */
    fun turned(photo: Float): Float = if (quarters % 2 == 0) photo else 1f / photo

    fun frame(photo: Float): PhotoFrame {
        val across = turned(photo)
        val largest = largest(photo)
        val closeness = max(zoom, loosest(photo))
        val width = largest.width / closeness
        val height = largest.height / closeness
        val reach = reach(width, height)
        return PhotoFrame(within(x * across, reach.first, across - reach.first), within(y, reach.second, 1f - reach.second), width, height)
    }

    // ---- What a hand does

    /** The photo pushed along below its frame. Ways are measured like the [frame], and as the eye sees them. */
    fun moved(photo: Float, dx: Float, dy: Float): Framing {
        val now = frame(photo)
        val (wayX, wayY) = onPhoto(-dx, -dy)
        return at(photo, now.x + wayX, now.y + wayY)
    }

    /** The photo brought closer by [factor], while the place [dx], [dy] beside the middle of the frame stays where it is. */
    fun zoomed(photo: Float, factor: Float, dx: Float = 0f, dy: Float = 0f): Framing {
        val now = frame(photo)
        val loosest = loosest(photo)
        val before = max(zoom, loosest)
        val after = (before * factor).coerceIn(loosest, max(loosest, CLOSEST))
        val rest = 1f - before / after
        val (wayX, wayY) = onPhoto(dx * rest, dy * rest)
        // As far away as it goes stays that, also when the photo is turned less later on.
        return copy(zoom = if (after <= loosest * 1.0001f) min(1f, loosest) else after).at(photo, now.x + wayX, now.y + wayY)
    }

    /**
     * One side or corner of the frame pulled by [dx], [dy]. [sideX] is -1 for the left side, 1 for the right one, and 0
     * when neither is held; [sideY] says the same of the upper and the lower one. [keep] holds on to the shape. The
     * frame goes as far as the photo reaches.
     */
    fun pulled(photo: Float, sideX: Int, sideY: Int, dx: Float, dy: Float, keep: Boolean): Framing {
        val start = frame(photo)
        if (keep) {
            val wide = start.width + sideX * dx
            val high = start.height + sideY * dy
            val growth = when {
                sideX != 0 && sideY != 0 -> (wide * start.width + high * start.height) / (start.width * start.width + start.height * start.height)
                sideX != 0 -> wide / start.width
                else -> high / start.height
            }
            val least = min(1f, NARROWEST * max(1f, turned(photo)) / min(start.width, start.height))
            val wanted = max(growth, least)
            return from(photo, stretched(photo, start, start.grown(sideX, sideY, start.width * wanted, start.height * wanted)), shape)
        }
        // One side after the other, so a corner slides along the edge of the photo.
        val wide = if (sideX == 0) start else stretched(photo, start, start.grown(sideX, 0, side(photo, start.width + dx * sideX, start.width, start.height), start.height))
        val high = if (sideY == 0) wide else stretched(photo, wide, wide.grown(0, sideY, wide.width, side(photo, wide.height + dy * sideY, wide.height, wide.width)))
        return from(photo, high, high.shape)
    }

    /** [degrees] turned by hand; the frame keeps its middle and becomes smaller where the photo would end. */
    fun tilted(degrees: Float): Framing = copy(tilt = degrees.coerceIn(-MOST_TILT, MOST_TILT))

    /** Everything that is seen turned clockwise by a quarter. */
    fun quarterTurned(): Framing = copy(quarters = (quarters + 1) % 4, x = 1f - y, y = x, shape = shape?.let { 1f / it })

    /** Everything that is seen, as in a mirror. */
    fun turnedOver(): Framing = copy(quarters = (4 - quarters) % 4, mirrored = !mirrored, tilt = if (tilt == 0f) 0f else -tilt, x = 1f - x)

    // ---- For the pixels

    /** Size of what is kept of a photo of [width] x [height] pixels. */
    fun size(width: Int, height: Int): Dimensions {
        val frame = frame(width.toFloat() / height)
        val unit = if (quarters % 2 == 0) height else width
        // At a slant the last row could lie half beside the photo.
        val spare = if (tilt == 0f) 0 else 1
        return Dimensions(((frame.width * unit).roundToInt() - spare).coerceAtLeast(1), ((frame.height * unit).roundToInt() - spare).coerceAtLeast(1))
    }

    /** Brings the pixels of a photo of [width] x [height] to their places, as the nine numbers of an Android matrix. */
    fun matrix(width: Int, height: Int): FloatArray {
        val frame = frame(width.toFloat() / height)
        val kept = size(width, height)
        val turnedWidth = if (quarters % 2 == 0) width else height
        val turnedHeight = if (quarters % 2 == 0) height else width
        val middleX = frame.x.toDouble() * turnedHeight
        val middleY = frame.y.toDouble() * turnedHeight
        // Where nothing is turned by hand, every pixel lands exactly on another one and stays as sharp as it was.
        val left = Math.round(middleX - kept.width / 2.0).coerceIn(0L, (turnedWidth - kept.width).coerceAtLeast(0).toLong())
        val top = Math.round(middleY - kept.height / 2.0).coerceIn(0L, (turnedHeight - kept.height).coerceAtLeast(0).toLong())
        val angle = tilt * PI / 180.0
        val c = cos(angle)
        val s = sin(angle)

        fun place(sourceX: Double, sourceY: Double): Pair<Double, Double> {
            val x = if (mirrored) width - sourceX else sourceX
            val (px, py) = when (quarters) {
                1 -> height - sourceY to x
                2 -> width - x to height - sourceY
                3 -> sourceY to width - x
                else -> x to sourceY
            }
            if (tilt == 0f) return px - left to py - top
            val dx = px - middleX
            val dy = py - middleY
            return dx * c - dy * s + kept.width / 2.0 to dx * s + dy * c + kept.height / 2.0
        }
        val start = place(0.0, 0.0)
        val right = place(1.0, 0.0)
        val down = place(0.0, 1.0)
        return doubleArrayOf(
            right.first - start.first, down.first - start.first, start.first,
            right.second - start.second, down.second - start.second, start.second,
            0.0, 0.0, 1.0,
        ).let { numbers -> FloatArray(9) { numbers[it].toFloat() } }
    }

    /** A way on the photo, as the eye sees it above the photo that lies at a slant. */
    fun asSeen(dx: Float, dy: Float): Pair<Float, Float> {
        val c = cos(tilt * RADIANS)
        val s = sin(tilt * RADIANS)
        return dx * c - dy * s to dx * s + dy * c
    }

    fun encode(): String = listOf(quarters, if (mirrored) 1 else 0, tilt, x, y, shape ?: 0f, zoom).joinToString(";")

    // ---- Geometry

    /** The largest frame of this shape on a photo that stands straight; only its sides count. */
    private fun largest(photo: Float): PhotoFrame {
        val across = turned(photo)
        val shape = shape ?: across
        return if (shape > across) PhotoFrame(0f, 0f, across, across / shape) else PhotoFrame(0f, 0f, shape, 1f)
    }

    /** The smallest zoom at which the tilted frame finds room on the photo. */
    private fun loosest(photo: Float): Float {
        val largest = largest(photo)
        val reach = reach(largest.width, largest.height)
        return max(2f * reach.first / turned(photo), 2f * reach.second)
    }

    /** Half the width and height a frame of these sides takes up on the photo, which lies at a slant below it. */
    private fun reach(width: Float, height: Float): Pair<Float, Float> {
        val c = abs(cos(tilt * RADIANS))
        val s = abs(sin(tilt * RADIANS))
        return (width * c + height * s) / 2f to (width * s + height * c) / 2f
    }

    /** A way the eye sees, as a way on the photo that lies at a slant. */
    private fun onPhoto(dx: Float, dy: Float): Pair<Float, Float> {
        val c = cos(tilt * RADIANS)
        val s = sin(tilt * RADIANS)
        return dx * c + dy * s to dy * c - dx * s
    }

    /** This frame around another place, or as close to it as the photo reaches. */
    private fun at(photo: Float, placeX: Float, placeY: Float): Framing {
        val across = turned(photo)
        val placed = copy(x = placeX / across, y = placeY).frame(photo)
        return copy(x = placed.x / across, y = placed.y)
    }

    private fun from(photo: Float, frame: PhotoFrame, shape: Float?): Framing {
        val next = copy(shape = shape)
        return next.copy(x = frame.x / turned(photo), y = frame.y, zoom = next.largest(photo).width / frame.width)
    }

    /** A frame with other sides, whose opposite side or corner stays where it is. */
    private fun PhotoFrame.grown(sideX: Int, sideY: Int, width: Float, height: Float): PhotoFrame {
        val (wayX, wayY) = onPhoto(sideX * (width - this.width) / 2f, sideY * (height - this.height) / 2f)
        return PhotoFrame(x + wayX, y + wayY, width, height)
    }

    /** A side as somebody [wanted] it, unless the frame would get too small or too long for a picture. */
    private fun side(photo: Float, wanted: Float, before: Float, other: Float): Float {
        val least = max(NARROWEST * max(1f, turned(photo)), other / LONGEST)
        val most = other * LONGEST
        return wanted.coerceIn(min(before, least), max(before, most))
    }

    /** As far from one frame [to] another as the photo reaches. */
    private fun stretched(photo: Float, start: PhotoFrame, to: PhotoFrame): PhotoFrame {
        val across = turned(photo)
        fun room(frame: PhotoFrame): FloatArray {
            val (reachX, reachY) = reach(frame.width, frame.height)
            return floatArrayOf(frame.x - reachX, across - frame.x - reachX, frame.y - reachY, 1f - frame.y - reachY)
        }
        val before = room(start)
        val after = room(to)
        var part = 1f
        for (edge in before.indices) if (after[edge] < 0f) part = min(part, max(before[edge], 0f) / (max(before[edge], 0f) - after[edge]))
        return start.towards(to, part)
    }

    companion object {
        val WHOLE = Framing()

        /** With a quarter turn this reaches every direction. */
        const val MOST_TILT = 45f

        /** Closer than this there is hardly a photo left. */
        const val CLOSEST = 12f

        /** The shortest side of a frame, in parts of the longer side of the photo. */
        const val NARROWEST = 0.06f

        /** The longest side of a frame, in lengths of the other one. */
        const val LONGEST = 4f

        private const val RADIANS = (PI / 180.0).toFloat()

        /** Null for a text that does not describe a framing. */
        fun decode(text: String?): Framing? {
            val parts = text?.split(";")?.map { it.toFloatOrNull()?.takeIf(Float::isFinite) ?: return null } ?: return null
            if (parts.size != 7 || parts[6] <= 0f || parts[5] < 0f) return null
            return Framing(parts[0].toInt().mod(4), parts[1] != 0f, parts[2].coerceIn(-MOST_TILT, MOST_TILT), parts[3], parts[4], parts[5].takeIf { it > 0f }, parts[6])
        }

        private fun within(value: Float, least: Float, most: Float): Float = if (least > most) (least + most) / 2f else value.coerceIn(least, most)
    }
}
