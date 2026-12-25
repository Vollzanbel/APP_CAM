package com.retrocam.app.sound

import com.retrocam.app.ui.UiSound
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/** The sounds of the app, calculated instead of recorded, so they are small and free of any licence. */
object SoundShapes {

    const val SAMPLE_RATE = 44_100

    fun of(sound: UiSound): ShortArray = when (sound) {
        // Two clacks with a low body, like a mirror going up and down.
        UiSound.SHUTTER -> shape(0.13f, 0.62f) { t, noise ->
            clack(t, noise, 0f, 0.004f) + 0.8f * clack(t, noise, 0.058f, 0.007f) + 0.5f * tone(t, 0f, 170f, 0.014f) + 0.4f * tone(t, 0.058f, 130f, 0.018f)
        }
        UiSound.TICK -> shape(0.012f, 0.24f) { t, noise -> 0.8f * tone(t, 0f, 2_400f, 0.002f) + 0.25f * clack(t, noise, 0f, 0.001f) }
        UiSound.SWITCH -> shape(0.12f, 0.2f) { t, _ -> tone(t, 0f, 660f, 0.018f) + tone(t, 0.045f, 990f, 0.022f) }
        UiSound.DONE -> shape(0.42f, 0.2f) { t, _ -> tone(t, 0f, 784f, 0.09f) + tone(t, 0.09f, 1_175f, 0.1f) }
    }

    /** [peak] is the loudest point from 0 to 1. The end fades to nothing, otherwise it would crackle. */
    private fun shape(seconds: Float, peak: Float, wave: (t: Float, noise: Float) -> Float): ShortArray {
        val random = Random(7)
        val count = (seconds * SAMPLE_RATE).toInt()
        val raw = FloatArray(count) { wave(it / SAMPLE_RATE.toFloat(), random.nextFloat() * 2f - 1f) * ((count - 1 - it) / (count * 0.2f)).coerceAtMost(1f) }
        val loudest = raw.maxOf { kotlin.math.abs(it) }.coerceAtLeast(1e-6f)
        return ShortArray(count) { (raw[it] / loudest * peak * Short.MAX_VALUE).toInt().toShort() }
    }

    private fun clack(t: Float, noise: Float, start: Float, decay: Float): Float =
        if (t < start) 0f else noise * exp(-(t - start) / decay)

    private fun tone(t: Float, start: Float, hertz: Float, decay: Float): Float {
        if (t < start) return 0f
        val since = t - start
        return (sin(2.0 * PI * hertz * since) * exp(-since / decay) * (since / 0.001f).coerceAtMost(1f)).toFloat()
    }
}
