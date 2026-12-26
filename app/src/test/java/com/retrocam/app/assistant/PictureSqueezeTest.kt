package com.retrocam.app.assistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PictureSqueezeTest {

    private fun gray(value: Int) = 0xFF000000.toInt() or (value shl 16) or (value shl 8) or value

    @Test
    fun evenPicture_staysEven() {
        val squeezed = PictureSqueeze.squeeze(IntArray(300 * 200) { 0xFF204060.toInt() }, 300, 200, 32)
        assertEquals(32 * 32 * 3, squeezed.size)
        for (at in squeezed.indices step 3) {
            assertEquals(0x20.toFloat(), squeezed[at], 0.01f)
            assertEquals(0x40.toFloat(), squeezed[at + 1], 0.01f)
            assertEquals(0x60.toFloat(), squeezed[at + 2], 0.01f)
        }
    }

    @Test
    fun fineStripes_becomeGrayInsteadOfNoise() {
        val squeezed = PictureSqueeze.squeeze(IntArray(256 * 256) { gray(if (it % 2 == 0) 0 else 200) }, 256, 256, 16)
        assertTrue(squeezed.all { it in 90f..110f })
    }

    @Test
    fun sameNumbersAsWhileLearning() {
        // A slope of 8 pixels squeezed to 4, as Pillow does it with a triangle that reaches two pixels to each side.
        val row = IntArray(8) { gray(it * 10) }
        val squeezed = PictureSqueeze.squeeze(IntArray(64) { row[it % 8] }, 8, 8, 4)
        val expected = listOf(7.142857f, 25f, 45f, 62.857143f)
        for (x in 0 until 4) assertEquals(expected[x], squeezed[x * 3], 0.01f)
        assertEquals("every row is the same", squeezed[0], squeezed[4 * 3], 0.01f)
    }

    @Test
    fun aPart_isAllThatIsSeen() {
        // The right half is white. A part inside it must not know about the other half.
        val pixels = IntArray(100 * 50) { gray(if (it % 100 >= 50) 255 else 0) }
        val part = PictureSqueeze.squeeze(pixels, 100, 50, 8, PicturePart(0.55f, 0f, 1f, 1f))
        assertTrue(part.all { it > 254.9f })
        val enlarged = PictureSqueeze.squeeze(pixels, 100, 50, 64, PicturePart(0.4f, 0.4f, 0.6f, 0.6f))
        assertEquals(0f, enlarged[0], 0.01f)
        assertEquals(255f, enlarged[63 * 3], 0.01f)
    }
}
