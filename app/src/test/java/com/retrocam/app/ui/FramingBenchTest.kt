package com.retrocam.app.ui

import com.retrocam.app.edit.Framing
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FramingBenchTest {

    private var time = 0L
    private val photo = 4f / 3f
    private val bench = FramingBench(clock = { time })

    private fun later() {
        time += 5_000
    }

    private fun shape(name: String) = bench.hold(FrameHold.named(name), photo)

    @Test
    fun `every step can be taken back`() {
        assertFalse(bench.canUndo)
        shape("1:1")
        later()
        bench.tilt(2f)
        bench.tilt(2.4f)
        bench.tilt(3f)
        later()
        bench.turn()
        later()
        bench.undo()
        assertEquals(0, bench.framing.quarters)
        // One turn of the ring is one step, however many values it passed.
        assertEquals(3f, bench.framing.tilt, 0f)
        bench.undo()
        assertEquals(0f, bench.framing.tilt, 0f)
        assertEquals("1:1", bench.hold.name)
        bench.undo()
        assertTrue(bench.framing.isWhole && bench.hold.isFree)
        assertFalse(bench.canUndo)
    }

    @Test
    fun `a reset is a step as well`() {
        shape("4:5")
        later()
        bench.mirror()
        later()
        bench.reset()
        assertTrue(bench.framing.isWhole && bench.hold.isFree)
        bench.undo()
        assertTrue(bench.framing.mirrored)
        assertEquals("4:5", bench.hold.name)
    }

    @Test
    fun `the ring shows the shape that is seen after a quarter turn`() {
        shape("4:5")
        later()
        bench.turn()
        assertEquals("5:4", bench.hold.name)
        assertEquals(1.25f, bench.framing.frame(photo).shape, 0.001f)
        // Every shape on the ring has its counterpart there.
        for (hold in FrameHold.ALL) assertEquals(hold, hold.turned.turned)
        assertEquals(FrameHold.OWN, FrameHold.OWN.turned)
    }

    @Test
    fun `a frame that is let loose keeps the shape it has`() {
        shape("16:9")
        later()
        shape("Bebas")
        assertTrue(bench.hold.isFree)
        assertEquals(16f / 9f, bench.framing.frame(photo).shape, 0.001f)
        later()
        shape("Asli")
        assertEquals(photo, bench.framing.frame(photo).shape, 0.001f)
        assertTrue(bench.framing.isWhole)
    }

    @Test
    fun `only what no finger did is shown as a movement`() {
        shape("1:1")
        assertNotNull(bench.glide)
        later()
        bench.tilt(1f)
        assertNull(bench.glide)
        val start = bench.framing
        bench.drag(start.pulled(photo, 1, 1, -0.2f, -0.2f, keep = true))
        assertNull(bench.glide)
        // The frame that was pulled moves back to the middle.
        bench.settle(start)
        assertEquals(start, bench.glide?.view)
        assertEquals(bench.framing, bench.glide?.frame)
    }

    @Test
    fun `the work survives being written down`() {
        shape("3:4")
        later()
        bench.turn()
        later()
        bench.drag(bench.framing.zoomed(photo, 1.7f).moved(photo, 0.1f, -0.05f))
        bench.field = FramingBench.TILT
        val again = FramingBench.restore(bench.save())
        assertEquals(bench.framing, again.framing)
        assertEquals(bench.hold, again.hold)
        assertEquals(FramingBench.TILT, again.field)
        again.undo()
        again.undo()
        assertEquals("3:4", again.hold.name)
        assertEquals(0, again.framing.quarters)
        assertTrue(FramingBench.restore(emptyList()).framing.isWhole)
        assertEquals(Framing.WHOLE, FramingBench.restore(listOf("shape", "broken", "Bebas")).framing)
    }

    @Test
    fun `angles are written with a sign and a comma`() {
        assertEquals("0,0\u00B0", SlantWords.degrees(0f))
        assertEquals("0,0\u00B0", SlantWords.degrees(-0.04f))
        assertEquals("+2,5\u00B0", SlantWords.degrees(2.5f))
        assertEquals("-12,3\u00B0", SlantWords.degrees(-12.31f))
    }
}
