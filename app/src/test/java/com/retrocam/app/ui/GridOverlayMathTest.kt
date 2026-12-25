package com.retrocam.app.ui

import com.retrocam.app.ui.pro.GridKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GridOverlayMathTest {

    @Test
    fun `thirds divide every picture into nine equal fields`() {
        val lines = GridOverlayMath.lines(GridKind.THIRDS, 900f, 1200f)
        assertEquals(4, lines.size)
        assertEquals(300f, lines[0].startX, 0.01f)
        assertEquals(600f, lines[1].startX, 0.01f)
        assertEquals(400f, lines[2].startY, 0.01f)
        assertEquals(800f, lines[3].startY, 0.01f)
        assertEquals(1200f, lines[0].endY, 0.01f)
        assertEquals(900f, lines[2].endX, 0.01f)
    }

    @Test
    fun `every kind stays inside the picture and is the same from both sides`() {
        for (kind in GridKind.entries) {
            for ((width, height) in listOf(900f to 1200f, 1200f to 900f, 1000f to 1000f, 360f to 840f)) {
                val lines = GridOverlayMath.lines(kind, width, height)
                assertTrue("$kind", lines.isNotEmpty())
                for (line in lines) {
                    assertTrue("$kind $line", line.startX in 0f..width && line.endX in 0f..width && line.startY in 0f..height && line.endY in 0f..height)
                }
                val upright = lines.filter { it.startX == it.endX }.map { it.startX }.sorted()
                for ((left, right) in upright.zip(upright.reversed())) assertEquals("$kind", width, left + right, 0.1f)
            }
        }
    }

    @Test
    fun `squares are square`() {
        val lines = GridOverlayMath.lines(GridKind.SQUARES, 900f, 1200f)
        val across = lines.filter { it.startX == it.endX }.map { it.startX }.sorted()
        val down = lines.filter { it.startY == it.endY }.map { it.startY }.sorted()
        assertEquals(listOf(225f, 450f, 675f), across)
        assertEquals(225f, down[1] - down[0], 0.01f)
    }

    @Test
    fun `no picture, no lines`() {
        assertTrue(GridKind.entries.all { GridOverlayMath.lines(it, 0f, 100f).isEmpty() && GridOverlayMath.lines(it, 100f, -1f).isEmpty() })
    }
}
