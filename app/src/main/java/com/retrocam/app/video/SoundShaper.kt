package com.retrocam.app.video

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlinx.serialization.Serializable

/** How the microphone is set. */
@Serializable
data class SoundSettings(
    /** Louder or quieter by so many decibels. */
    val gain: Int = 0,
    /** Takes away the rumble of wind and hands. */
    val lowCut: Boolean = false,
) {
    companion object {
        val GAINS = listOf(-12, -9, -6, -3, 0, 3, 6, 9, 12, 15, 18)
    }
}

/** Works on the sound of the microphone before it is recorded. One instance per recording. */
class SoundShaper(settings: SoundSettings, rate: Int, private val channels: Int) {

    private val factor = 10f.pow(settings.gain / 20f)
    private val filter = if (settings.lowCut) LowCut(LOW_CUT_HERTZ, rate, channels) else null

    /** Changes [samples] in place and returns the loudest value among the first [count], from 0 to 1. */
    fun shape(samples: ShortArray, count: Int): Float {
        var peak = 0f
        for (i in 0 until count) {
            var value = samples[i] / FULL
            if (filter != null) value = filter.next(value, i % channels)
            value = limited(value * factor)
            peak = maxOf(peak, abs(value))
            samples[i] = (value * FULL).toInt().coerceIn(-32768, 32767).toShort()
        }
        return peak
    }

    /** Straight up to three quarters, then ever gentler: what is too loud is pressed instead of cut off. */
    private fun limited(value: Float): Float {
        val size = abs(value)
        if (size <= KNEE) return value
        val over = (size - KNEE) / (1f - KNEE)
        return (if (value < 0) -1f else 1f) * (KNEE + (1f - KNEE) * (over / (1f + over)))
    }

    /** A filter of second order that lets everything above [hertz] pass. */
    private class LowCut(hertz: Float, rate: Int, channels: Int) {
        private val b0: Float
        private val b1: Float
        private val a1: Float
        private val a2: Float
        private val before = Array(channels) { FloatArray(4) }

        init {
            val turn = 2.0 * PI * hertz / rate
            val alpha = sin(turn) / sqrt(2.0)
            val whole = 1.0 + alpha
            b0 = ((1.0 + cos(turn)) / 2.0 / whole).toFloat()
            b1 = (-(1.0 + cos(turn)) / whole).toFloat()
            a1 = (-2.0 * cos(turn) / whole).toFloat()
            a2 = ((1.0 - alpha) / whole).toFloat()
        }

        fun next(value: Float, channel: Int): Float {
            val old = before[channel]
            val result = b0 * value + b1 * old[0] + b0 * old[1] - a1 * old[2] - a2 * old[3]
            old[1] = old[0]
            old[0] = value
            old[3] = old[2]
            old[2] = result
            return result
        }
    }

    companion object {
        /** Sound of more than two [channels] for two ears: left, right, and what comes from the middle on both sides. */
        fun toStereo(samples: ShortArray, channels: Int): ShortArray {
            if (channels <= 2) return samples
            return ShortArray(samples.size / channels * 2) { i ->
                val frame = i / 2 * channels
                val middle = if (channels == 4) 0f else samples[frame + 2] * MIDDLE
                (samples[frame + i % 2] + middle).toInt().coerceIn(-32768, 32767).toShort()
            }
        }

        private const val MIDDLE = 0.707f
        private const val FULL = 32768f
        private const val KNEE = 0.75f
        private const val LOW_CUT_HERTZ = 90f

        /** Decibels below the loudest possible sound; silence is [QUIETEST]. */
        fun decibels(peak: Float): Float = if (peak <= 0f) QUIETEST else (20f * log10(peak)).coerceIn(QUIETEST, 0f)

        const val QUIETEST = -60f
    }
}
