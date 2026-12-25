package com.retrocam.app.sound

import com.retrocam.app.ui.UiSound
import kotlin.math.abs
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SoundShapesTest {

    @Test
    fun sounds_areShortAudibleAndEndQuietly() {
        for (sound in UiSound.entries) {
            val samples = SoundShapes.of(sound)
            val loudest = samples.maxOf { abs(it.toInt()) }
            assertTrue("$sound is heard", loudest > 3_000)
            assertTrue("$sound is not harsh", loudest < 22_000)
            assertTrue("$sound is short", samples.size < SoundShapes.SAMPLE_RATE / 2)
            assertTrue("$sound ends without a crack", abs(samples.last().toInt()) < 40)
            assertArrayEquals("$sound is the same every time", samples, SoundShapes.of(sound))
        }
    }
}
