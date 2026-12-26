package com.retrocam.app.edit

import com.retrocam.app.camera.FrameTransform.Dimensions
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FramingTest {

    private val lying = 4f / 3f

    /** Where a pixel of the photo lands. */
    private fun FloatArray.place(x: Float, y: Float) = this[0] * x + this[1] * y + this[2] to this[3] * x + this[4] * y + this[5]

    /** Which place of the photo is seen at a pixel of the result. */
    private fun FloatArray.source(x: Float, y: Float): Pair<Float, Float> {
        val dx = x - this[2]
        val dy = y - this[5]
        val whole = this[0] * this[4] - this[1] * this[3]
        return (dx * this[4] - dy * this[1]) / whole to (dy * this[0] - dx * this[3]) / whole
    }

    /** The place on the turned photo that is seen [dx], [dy] beside the middle of the frame. */
    private fun Framing.seen(photo: Float, dx: Float, dy: Float): Pair<Float, Float> {
        val frame = frame(photo)
        val angle = Math.toRadians(tilt.toDouble())
        return (frame.x + dx * cos(angle) + dy * sin(angle)).toFloat() to (frame.y + dy * cos(angle) - dx * sin(angle)).toFloat()
    }

    private fun assertNear(expected: Pair<Float, Float>, actual: Pair<Float, Float>, within: Float = 0.001f) {
        assertEquals(expected.first, actual.first, within)
        assertEquals(expected.second, actual.second, within)
    }

    private fun assertOnPhoto(framing: Framing, photo: Float) {
        val frame = framing.frame(photo)
        for (sideX in listOf(-0.5f, 0.5f)) for (sideY in listOf(-0.5f, 0.5f)) {
            val (x, y) = framing.seen(photo, sideX * frame.width, sideY * frame.height)
            assertTrue("$framing $frame: $x of ${framing.turned(photo)}, $y", x > -0.0005f && x < framing.turned(photo) + 0.0005f && y > -0.0005f && y < 1.0005f)
        }
    }

    @Test
    fun `without a change every pixel stays where it is`() {
        assertTrue(Framing.WHOLE.isWhole)
        assertEquals(Dimensions(4000, 3000), Framing.WHOLE.size(4000, 3000))
        assertArrayEquals(floatArrayOf(1f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 1f), Framing.WHOLE.matrix(4000, 3000), 0f)
        assertFalse(Framing(shape = lying).isWhole)
        assertFalse(Framing.WHOLE.tilted(0.1f).isWhole)
    }

    @Test
    fun `a quarter turn brings the upper left corner to the upper right`() {
        val turned = Framing.WHOLE.quarterTurned()
        assertEquals(Dimensions(3000, 4000), turned.size(4000, 3000))
        assertNear(3000f to 0f, turned.matrix(4000, 3000).place(0f, 0f))
        assertNear(3000f to 4000f, turned.matrix(4000, 3000).place(4000f, 0f))
        val twice = turned.quarterTurned()
        assertNear(4000f to 3000f, twice.matrix(4000, 3000).place(0f, 0f))
        val thrice = twice.quarterTurned()
        assertNear(0f to 4000f, thrice.matrix(4000, 3000).place(0f, 0f))
        assertEquals(Framing.WHOLE, thrice.quarterTurned())
    }

    @Test
    fun `a mirror swaps left and right of what is seen`() {
        val over = Framing.WHOLE.turnedOver()
        assertNear(4000f to 0f, over.matrix(4000, 3000).place(0f, 0f))
        assertEquals(Framing.WHOLE, over.turnedOver())
        val start = Framing(quarters = 1, tilt = 7f, x = 0.42f, y = 0.55f, shape = 0.8f, zoom = 2f)
        val before = start.matrix(4000, 3000)
        val after = start.turnedOver().matrix(4000, 3000)
        val width = start.size(4000, 3000).width
        for ((x, y) in listOf(1700f to 1300f, 1900f to 1600f, 2300f to 1500f)) {
            val (seenX, seenY) = before.place(x, y)
            assertNear(width - seenX to seenY, after.place(x, y), 0.6f)
        }
    }

    @Test
    fun `turning by a quarter turns a finished cut as a whole`() {
        val start = Framing(mirrored = true, tilt = -11f, x = 0.6f, y = 0.4f, shape = 1.5f, zoom = 2.5f)
        val height = start.size(4000, 3000).height
        val before = start.matrix(4000, 3000)
        val after = start.quarterTurned().matrix(4000, 3000)
        for ((x, y) in listOf(1500f to 1200f, 1700f to 900f, 1300f to 1400f)) {
            val (seenX, seenY) = before.place(x, y)
            assertNear(height - seenY to seenX, after.place(x, y), 0.6f)
        }
    }

    @Test
    fun `no corner of the result is ever empty`() {
        val random = Random(5)
        repeat(3_000) {
            val photo = listOf(0.4f, 0.75f, 1f, lying, 1.78f, 2.6f)[it % 6]
            var framing = Framing(quarters = random.nextInt(4), mirrored = random.nextBoolean(), shape = if (it % 5 == 0) null else 0.3f + random.nextFloat() * 3f)
            repeat(12) {
                val way = { (random.nextFloat() - 0.5f) * 1.6f }
                framing = when (random.nextInt(7)) {
                    0 -> framing.moved(photo, way(), way())
                    1 -> framing.zoomed(photo, 0.3f + random.nextFloat() * 3f, way(), way())
                    2 -> framing.pulled(photo, random.nextInt(3) - 1, 1, way(), way(), keep = random.nextBoolean())
                    3 -> framing.pulled(photo, 1, random.nextInt(3) - 1, way(), way(), keep = random.nextBoolean())
                    4 -> framing.tilted((random.nextFloat() - 0.5f) * 100f)
                    5 -> framing.quarterTurned()
                    else -> framing.turnedOver()
                }
                assertOnPhoto(framing, photo)
            }
        }
    }

    @Test
    fun `the pixels of the result all come from the photo`() {
        val random = Random(8)
        repeat(400) {
            val framing = Framing(random.nextInt(4), random.nextBoolean(), if (it % 4 == 0) 0f else (random.nextFloat() - 0.5f) * 90f, random.nextFloat(), random.nextFloat(), 0.4f + random.nextFloat() * 2f, 1f + random.nextFloat() * 4f)
            val (width, height) = framing.size(1460, 1095)
            val matrix = framing.matrix(1460, 1095)
            for ((x, y) in listOf(0.5f to 0.5f, width - 0.5f to 0.5f, 0.5f to height - 0.5f, width - 0.5f to height - 0.5f)) {
                val (sourceX, sourceY) = matrix.source(x, y)
                assertTrue("$framing: $sourceX, $sourceY", sourceX > 0.4f && sourceX < 1459.6f && sourceY > 0.4f && sourceY < 1094.6f)
            }
        }
    }

    @Test
    fun `an untilted cut keeps every pixel sharp`() {
        val random = Random(3)
        repeat(200) {
            val matrix = Framing(random.nextInt(4), random.nextBoolean(), 0f, random.nextFloat(), random.nextFloat(), 0.4f + random.nextFloat() * 2f, 1f + random.nextFloat() * 4f).matrix(4000, 3000)
            for (number in matrix) assertEquals(Math.round(number).toFloat(), number, 0f)
            assertEquals(1f, abs(matrix[0]) + abs(matrix[1]), 0f)
        }
    }

    @Test
    fun `a tilted photo is shown closer and comes back when it stands straight again`() {
        val tilted = Framing.WHOLE.tilted(10f)
        val frame = tilted.frame(lying)
        assertTrue(frame.width < lying * 0.85f)
        assertEquals(lying, frame.shape, 0.001f)
        assertOnPhoto(tilted, lying)
        assertTrue(tilted.tilted(0f).isWhole)
        // Pinching together as far as it goes is not remembered as a closer photo either.
        assertTrue(tilted.zoomed(lying, 1.5f).zoomed(lying, 0.1f).tilted(0f).isWhole)
    }

    @Test
    fun `fingers move the photo from the first moment on`() {
        val start = Framing(shape = 1f, zoom = 2f)
        val atTheEdge = start.moved(lying, 5f, 0f)
        assertEquals(atTheEdge.frame(lying).width / 2f, atTheEdge.frame(lying).x, 0.0001f)
        // Whoever pushed too far does not have to come back all the way first.
        assertEquals(atTheEdge.frame(lying).x + 0.05f, atTheEdge.moved(lying, -0.05f, 0f).frame(lying).x, 0.0001f)
        val tilted = Framing.WHOLE.tilted(20f)
        assertTrue(tilted.zoomed(lying, 1.1f).frame(lying).width < tilted.frame(lying).width * 0.92f)
    }

    @Test
    fun `the place between two fingers stays below them`() {
        val start = Framing(tilt = 12f, x = 0.45f, y = 0.55f, shape = 1f, zoom = 3f)
        val under = start.seen(lying, 0.05f, -0.08f)
        // Twice as close the same place on the screen is half as far from the middle.
        assertNear(under, start.zoomed(lying, 2f, 0.05f, -0.08f).seen(lying, 0.025f, -0.04f))
    }

    @Test
    fun `a pulled side leaves the other one alone`() {
        val start = Framing(shape = 1f, zoom = 2f, tilt = 9f)
        val frame = start.frame(lying)
        val corner = start.seen(lying, -frame.width / 2f, frame.height / 2f)
        val pulled = start.pulled(lying, 1, -1, 0.1f, -0.07f, keep = false)
        val next = pulled.frame(lying)
        assertEquals(frame.width + 0.1f, next.width, 0.0005f)
        assertEquals(frame.height + 0.07f, next.height, 0.0005f)
        assertNear(corner, pulled.seen(lying, -next.width / 2f, next.height / 2f))
        val kept = start.pulled(lying, 1, 0, 0.1f, 0f, keep = true).frame(lying)
        assertEquals(1f, kept.shape, 0.0005f)
        assertEquals(frame.width + 0.1f, kept.width, 0.0005f)
    }

    @Test
    fun `a frame can neither vanish nor become a slit`() {
        val small = Framing.WHOLE.pulled(lying, 1, 1, -5f, -5f, keep = false).frame(lying)
        assertTrue(small.width >= 0.079f && small.height >= 0.079f)
        val slit = Framing.WHOLE.pulled(lying, 0, 1, 0f, -5f, keep = false).frame(lying)
        assertTrue(slit.shape <= Framing.LONGEST + 0.01f)
        val kept = Framing(shape = 16f / 9f).pulled(lying, -1, -1, 5f, 5f, keep = true).frame(lying)
        assertEquals(16f / 9f, kept.shape, 0.001f)
        assertTrue(kept.height >= 0.07f)
    }

    @Test
    fun `shapes can be tried one after the other`() {
        val start = Framing.WHOLE
        val wide = start.copy(shape = 16f / 9f)
        assertEquals(lying, wide.frame(lying).width, 0.0001f)
        assertEquals(1f, wide.copy(shape = 0.8f).frame(lying).height, 0.0001f)
        assertTrue(wide.copy(shape = null).isWhole)
        assertEquals(Dimensions(4000, 2250), wide.size(4000, 3000))
    }

    @Test
    fun `a framing survives being written down`() {
        for (framing in listOf(Framing.WHOLE, Framing(3, true, -7.3f, 0.31f, 0.62f, 0.8f, 2.5f))) assertEquals(framing, Framing.decode(framing.encode()))
        for (text in listOf(null, "", "1;2", "0;0;0;0.5;0.5;0;0", "0;0;x;0.5;0.5;0;1")) assertNull(Framing.decode(text))
    }
}
