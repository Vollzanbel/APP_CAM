package com.retrocam.app.edit

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.tan
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PhotoLeanTest {

    private val width = 600
    private val height = 450

    /**
     * The lean that is found in a scene. [scene] gives the brightness at a place, counted from the middle in pixels of the
     * photo; the camera was held turned, so the scene lies turned clockwise by [lean] in the photo.
     */
    private fun found(lean: Float, noise: Float = 0.02f, scene: (Float, Float) -> Float): Float? {
        val random = Random(7)
        val c = cos(Math.toRadians(lean.toDouble())).toFloat()
        val s = sin(Math.toRadians(lean.toDouble())).toFloat()
        val pixels = IntArray(width * height) { at ->
            var light = 0f
            for (part in 0 until 4) {
                val x = at % width + 0.25f + 0.5f * (part % 2) - width / 2f
                val y = at / width + 0.25f + 0.5f * (part / 2) - height / 2f
                light += scene(x * c + y * s, y * c - x * s) / 4f
            }
            val level = ((light + (random.nextFloat() - 0.5f) * noise) * 255f).toInt().coerceIn(0, 255)
            (255 shl 24) or (level shl 16) or (level shl 8) or level
        }
        return PhotoLean.of(pixels, width, height)
    }

    /** A house front: windows in rows, with a door frame. */
    private val front = { x: Float, y: Float ->
        val inWindow = Math.floorMod(x.toInt() + 1000, 110) in 25..85 && Math.floorMod(y.toInt() + 1000, 120) in 30..95
        if (inWindow) 0.25f else 0.75f
    }

    private fun assertFound(expected: Float, found: Float?, within: Float = 0.3f) {
        assertNotNull("nothing found, wanted $expected", found)
        assertEquals(expected, found!!, within)
    }

    @Test
    fun `a house front tells how the camera was held`() {
        for (lean in listOf(-9f, -4.2f, -1f, 0f, 0.6f, 2.5f, 7f)) assertFound(lean, found(lean, scene = front))
    }

    @Test
    fun `the horizon alone is enough`() {
        for (lean in listOf(-6f, -1.5f, 0f, 3f)) assertFound(lean, found(lean) { _, y -> if (y < 40f) 0.8f else 0.35f })
    }

    @Test
    fun `a tower that is looked up at still stands`() {
        // Its edges meet far above the photo, so they lean toward each other.
        val tower = { x: Float, y: Float ->
            val spread = 1f + y / 2_600f
            if (Math.floorMod((x / spread).toInt() + 1000, 90) in 20..60) 0.3f else 0.7f
        }
        for (lean in listOf(-5f, 0f, 3f)) assertFound(lean, found(lean, scene = tower), within = 0.6f)
    }

    @Test
    fun `a wall that runs away from the camera gives no answer`() {
        // All its edges run toward one place to the right of the photo, far below the middle.
        val shelves = { x: Float, y: Float ->
            val slope = (y - 260f) / (x - 700f)
            if (Math.floorMod((slope * 14f + 100f).toInt(), 2) == 0) 0.3f else 0.7f
        }
        val answer = found(0f, scene = shelves)
        assertTrue("$answer", answer == null || abs(answer) < 1.5f)
    }

    @Test
    fun `without a straight line there is no answer`() {
        assertNull(found(0f) { _, _ -> 0.5f })
        assertNull(found(0f, noise = 0.6f) { _, _ -> 0.5f })
        assertNull(found(0f) { x, y -> if (hypot(x, y) < 150f) 0.8f else 0.3f })
        // Something that lies at a slant of its own is no horizon.
        assertNull(found(0f) { x, y -> if (y < x * tan(Math.toRadians(35.0)).toFloat()) 0.8f else 0.3f })
    }

    @Test
    fun `a photo in the mirror leans to the other side`() {
        val right = found(5f, scene = front)
        val left = found(-5f) { x, y -> front(-x, y) }
        assertFound(5f, right)
        assertFound(-right!!, left, within = 0.15f)
    }

    @Test
    fun `a tiny picture is left alone`() {
        assertNull(PhotoLean.of(IntArray(20 * 20) { if (it % 20 < 10) -1 else 0 }, 20, 20))
    }
}
