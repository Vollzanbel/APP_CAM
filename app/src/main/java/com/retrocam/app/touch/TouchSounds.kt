package com.retrocam.app.touch

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.retrocam.app.ui.kit.Feel
import java.util.EnumMap
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/** The sounds of the controls, calculated instead of recorded, so they are small and free of any licence. */
object SoundShapes {

    const val SAMPLE_RATE = 44_100

    /** Metal against metal: a short crack for the contact, a tone for the size of what moves. */
    fun of(feel: Feel): ShortArray = when (feel) {
        Feel.TICK -> shape(0.012f, 0.15f) { t, noise, _ -> 0.6f * crack(t, noise, 0f, 0.0008f) + 0.5f * tone(t, 0f, 2_100f, 0.0016f) }
        Feel.NOTCH -> shape(0.034f, 0.32f) { t, noise, dull ->
            0.55f * crack(t, noise, 0f, 0.0012f) + 0.5f * tone(t, 0f, 1_050f, 0.0035f) + 0.8f * tone(t, 0f, 330f, 0.007f) + 0.4f * crack(t, dull, 0.004f, 0.004f)
        }
        Feel.LAND -> shape(0.085f, 0.40f) { t, _, dull -> tone(t, 0f, 215f, 0.018f) + 0.3f * tone(t, 0f, 470f, 0.006f) + 0.9f * crack(t, dull, 0f, 0.008f) }
        Feel.PRESS -> shape(0.045f, 0.30f) { t, noise, dull -> 0.35f * crack(t, noise, 0f, 0.0012f) + 0.8f * tone(t, 0f, 290f, 0.008f) + 0.8f * crack(t, dull, 0f, 0.005f) }
        Feel.RELEASE -> shape(0.030f, 0.17f) { t, noise, dull -> 0.4f * crack(t, noise, 0f, 0.0009f) + 0.7f * tone(t, 0f, 520f, 0.004f) + 0.4f * crack(t, dull, 0f, 0.003f) }
        Feel.STOP -> shape(0.080f, 0.42f) { t, _, dull -> tone(t, 0f, 175f, 0.017f) + crack(t, dull, 0f, 0.006f) }
        Feel.SWITCH -> shape(0.100f, 0.36f) { t, noise, dull ->
            0.5f * crack(t, noise, 0f, 0.0014f) + 0.7f * tone(t, 0f, 640f, 0.005f) + 0.8f * crack(t, noise, 0.044f, 0.0016f) + tone(t, 0.044f, 340f, 0.011f) + 0.6f * crack(t, dull, 0.044f, 0.006f)
        }
        // Two clacks with a low body, like a mirror going up and down.
        Feel.SHUTTER -> shape(0.13f, 0.62f) { t, noise, _ ->
            crack(t, noise, 0f, 0.004f) + 0.8f * crack(t, noise, 0.058f, 0.007f) + 0.5f * tone(t, 0f, 210f, 0.014f) + 0.4f * tone(t, 0.058f, 165f, 0.018f)
        }
        Feel.DONE -> shape(0.42f, 0.2f) { t, _, _ -> tone(t, 0f, 784f, 0.09f) + tone(t, 0.09f, 1_175f, 0.1f) }
    }

    /**
     * [peak] is the loudest point from 0 to 1. Besides plain noise the wave gets a muffled one for heavy
     * parts. The end fades to nothing, otherwise it would crackle.
     */
    private fun shape(seconds: Float, peak: Float, wave: (t: Float, noise: Float, dull: Float) -> Float): ShortArray {
        val random = Random(7)
        val count = (seconds * SAMPLE_RATE).toInt()
        var dull = 0f
        val raw = FloatArray(count) {
            val noise = random.nextFloat() * 2f - 1f
            dull += (noise - dull) * 0.12f
            wave(it / SAMPLE_RATE.toFloat(), noise, dull * 3f) * ((count - 1 - it) / (count * 0.2f)).coerceAtMost(1f)
        }
        val loudest = raw.maxOf { abs(it) }.coerceAtLeast(1e-6f)
        return ShortArray(count) { (raw[it] / loudest * peak * Short.MAX_VALUE).toInt().toShort() }
    }

    private fun crack(t: Float, noise: Float, start: Float, decay: Float): Float =
        if (t < start) 0f else noise * exp(-(t - start) / decay)

    private fun tone(t: Float, start: Float, hertz: Float, decay: Float): Float {
        if (t < start) return 0f
        val since = t - start
        return (sin(2.0 * PI * hertz * since) * exp(-since / decay) * (since / 0.0006f).coerceAtMost(1f)).toFloat()
    }
}

/** Plays the sounds as touch feedback, so they follow the silent mode of the phone. Not for the main thread. */
internal class SoundPlayer {

    private val tracks = EnumMap<Feel, AudioTrack>(Feel::class.java)

    fun play(feel: Feel, strength: Float) {
        val track = tracks.getOrPut(feel) { load(SoundShapes.of(feel)) }
        track.stop()
        track.reloadStaticData()
        track.setVolume(strength.coerceIn(0f, 1f))
        track.play()
    }

    fun release() {
        tracks.values.forEach { it.release() }
        tracks.clear()
    }

    private fun load(samples: ShortArray): AudioTrack = AudioTrack.Builder()
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build(),
        )
        .setAudioFormat(
            AudioFormat.Builder()
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setSampleRate(SoundShapes.SAMPLE_RATE)
                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                .build(),
        )
        .setTransferMode(AudioTrack.MODE_STATIC)
        .setBufferSizeInBytes(samples.size * 2)
        .build()
        .apply { write(samples, 0, samples.size) }
}
