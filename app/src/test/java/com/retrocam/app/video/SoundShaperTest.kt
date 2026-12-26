package com.retrocam.app.video

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SoundShaperTest {

    private val rate = 48_000

    private fun tone(hertz: Float, size: Float, frames: Int = rate / 2, channels: Int = 1) =
        ShortArray(frames * channels) { (sin(2 * PI * hertz * (it / channels) / rate) * size * 32767).toInt().toShort() }

    /** Loudest value of the second half, where a filter has settled. */
    private fun ShortArray.settled(): Float = drop(size / 2).maxOf { abs(it.toInt()) } / 32768f

    @Test
    fun `without settings a quiet sound stays as it is`() {
        val sound = tone(440f, 0.5f)
        val before = sound.copyOf()
        val peak = SoundShaper(SoundSettings(), rate, 1).shape(sound, sound.size)
        assertEquals(0.5f, peak, 0.01f)
        for (i in sound.indices) assertTrue("$i", abs(sound[i] - before[i]) <= 1)
    }

    @Test
    fun `six decibels are twice as loud`() {
        val sound = tone(440f, 0.2f)
        val peak = SoundShaper(SoundSettings(gain = 6), rate, 1).shape(sound, sound.size)
        assertEquals(0.4f, peak, 0.01f)
        val quieter = tone(440f, 0.2f)
        assertEquals(0.1f, SoundShaper(SoundSettings(gain = -6), rate, 1).shape(quieter, quieter.size), 0.01f)
    }

    @Test
    fun `too loud a sound is pressed together and never cut off`() {
        val sound = tone(440f, 0.9f)
        val peak = SoundShaper(SoundSettings(gain = 18), rate, 1).shape(sound, sound.size)
        assertTrue("$peak", peak in 0.9f..0.9999f)
        // Louder stays louder: no flat tops.
        val steps = ShortArray(100) { (it * 327).toShort() }
        SoundShaper(SoundSettings(gain = 18), rate, 1).shape(steps, steps.size)
        steps.toList().zipWithNext { a, b -> assertTrue("$a $b", b >= a) }
        assertTrue(steps.last() > steps[60])
    }

    @Test
    fun `the low cut takes the rumble and leaves the voice`() {
        val rumble = tone(25f, 0.5f)
        SoundShaper(SoundSettings(lowCut = true), rate, 1).shape(rumble, rumble.size)
        assertTrue("${rumble.settled()}", rumble.settled() < 0.05f)
        val voice = tone(300f, 0.5f)
        SoundShaper(SoundSettings(lowCut = true), rate, 1).shape(voice, voice.size)
        assertEquals(0.5f, voice.settled(), 0.02f)
    }

    @Test
    fun `both sides of a stereo sound are kept apart`() {
        val sound = ShortArray(rate) { if (it % 2 == 0) (sin(2 * PI * 400 * (it / 2) / rate) * 16_000).toInt().toShort() else 0 }
        SoundShaper(SoundSettings(lowCut = true), rate, 2).shape(sound, sound.size)
        for (i in 1 until sound.size step 2) assertEquals(0, sound[i].toInt())
    }

    @Test
    fun `only the given part is touched`() {
        val sound = ShortArray(10) { 1_000 }
        SoundShaper(SoundSettings(gain = 6), rate, 1).shape(sound, 5)
        assertTrue(sound[4] > 1_900)
        assertEquals(1_000, sound[5].toInt())
    }

    @Test
    fun `the voice from the middle is heard on both sides`() {
        val round = shortArrayOf(1_000, 2_000, 10_000, 500, 300, 300, 0, 0, 0, 9_000, 9_000, 9_000)
        assertEquals(listOf(8_070, 9_070, 0, 0), SoundShaper.toStereo(round, 6).map { it.toInt() })
        val loud = shortArrayOf(30_000, -30_000, 20_000, 0, 0, 0)
        assertEquals("never turned over", listOf(32_767, -15_860), SoundShaper.toStereo(loud, 6).map { it.toInt() })
        assertEquals("four channels have no middle", listOf(1, 2), SoundShaper.toStereo(shortArrayOf(1, 2, 30_000, 30_000), 4).map { it.toInt() })
        val two = shortArrayOf(1, 2, 3, 4)
        assertTrue(SoundShaper.toStereo(two, 2) === two)
    }

    @Test
    fun `decibels count down from the loudest sound`() {
        assertEquals(0f, SoundShaper.decibels(1f), 0.001f)
        assertEquals(-6f, SoundShaper.decibels(0.5f), 0.03f)
        assertEquals(SoundShaper.QUIETEST, SoundShaper.decibels(0f), 0f)
        assertEquals(SoundShaper.QUIETEST, SoundShaper.decibels(1e-6f), 0f)
    }
}
