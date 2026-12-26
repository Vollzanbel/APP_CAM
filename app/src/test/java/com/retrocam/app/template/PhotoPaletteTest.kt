package com.retrocam.app.template

import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PhotoPaletteTest {

    private fun colour(r: Int, g: Int, b: Int) = (255 shl 24) or (r shl 16) or (g shl 8) or b
    private fun near(a: Int, b: Int) = listOf(16, 8, 0).all { abs((a shr it and 255) - (b shr it and 255)) <= 6 }

    @Test
    fun aPlainPictureHasOneColour() {
        val palette = PhotoPalette.of(IntArray(400) { colour(40, 120, 200) })
        assertEquals(1, palette.size)
        assertTrue(near(colour(40, 120, 200), palette.single()))
        assertTrue(PhotoPalette.of(IntArray(0)).isEmpty())
    }

    @Test
    fun aSmallRedBoatOnABlueSeaCounts() {
        val sea = IntArray(960) { i -> colour(30 + i % 40, 90 + i % 50, 170 + i % 60) }
        val boat = IntArray(30) { colour(210, 40, 30) }
        val palette = PhotoPalette.of(sea + boat)
        assertEquals(PhotoPalette.COLOURS, palette.size)
        assertTrue("$palette", palette.any { near(colour(210, 40, 30), it) })
    }

    @Test
    fun coloursRunFromDarkToLight_andNeverChangeByThemselves() {
        val pixels = IntArray(900) { i -> colour(i * 7 % 256, i * 13 % 256, i * 29 % 256) }
        val palette = PhotoPalette.of(pixels)
        assertEquals(palette, PhotoPalette.of(pixels))
        val light = palette.map { 0.2126 * (it shr 16 and 255) + 0.7152 * (it shr 8 and 255) + 0.0722 * (it and 255) }
        assertTrue("$light", light.first() < light.last())
        assertEquals(palette.size, palette.toSet().size)
    }
}
