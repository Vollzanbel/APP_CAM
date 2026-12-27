package com.retrocam.app.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ColourNameTest {

    private fun of(r: Int, g: Int, b: Int) = ColourName.of(0xFF shl 24 or (r shl 16) or (g shl 8) or b)

    @Test
    fun plainColoursHaveTheirNames() {
        assertEquals(ColourName.RED, of(200, 20, 30))
        assertEquals(ColourName.ORANGE, of(245, 140, 20))
        assertEquals(ColourName.YELLOW, of(250, 215, 40))
        assertEquals(ColourName.GREEN, of(50, 140, 60))
        assertEquals("a leaf in the shade", ColourName.GREEN, of(60, 80, 45))
        assertEquals("the sky", ColourName.BLUE, of(120, 170, 230))
        assertEquals("the sea", ColourName.BLUE, of(20, 90, 120))
        assertEquals(ColourName.PURPLE, of(120, 60, 180))
        assertEquals(ColourName.PINK, of(245, 150, 190))
        assertEquals("a pale rose", ColourName.PINK, of(240, 190, 195))
        assertEquals("wine", ColourName.RED, of(90, 20, 45))
        assertEquals("wood", ColourName.BROWN, of(120, 75, 40))
        assertEquals(ColourName.WHITE, of(245, 244, 240))
        assertEquals(ColourName.GREY, of(130, 132, 128))
        assertEquals(ColourName.BLACK, of(18, 16, 20))
        assertEquals("almost black, though it is a little blue", ColourName.BLACK, of(28, 30, 48))
    }

    @Test
    fun skinHasNoColourName() {
        for ((r, g, b) in listOf(Triple(236, 188, 160), Triple(224, 172, 135), Triple(205, 150, 115), Triple(198, 134, 66))) assertNull("$r $g $b", of(r, g, b))
    }

    @Test
    fun sharesTellHowMuchOfAPictureIsOfOneColour() {
        val red = 0xFFC8141E.toInt()
        val blue = 0xFF1E3CC8.toInt()
        val shares = ColourName.shares(IntArray(400) { if (it < 100) red else blue })
        assertEquals(0.25f, shares[ColourName.RED.ordinal], 1e-6f)
        assertEquals(0.75f, shares[ColourName.BLUE.ordinal], 1e-6f)
        assertEquals(ColourName.entries.size, shares.size)
        assertTrue(ColourName.shares(IntArray(0)).all { it == 0f })
        assertEquals("white, grey, and black are in every photo", listOf(ColourName.WHITE, ColourName.GREY, ColourName.BLACK), ColourName.entries.filter { !it.isColour })
    }
}
