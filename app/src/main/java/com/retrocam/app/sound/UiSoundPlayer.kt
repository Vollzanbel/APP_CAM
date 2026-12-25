package com.retrocam.app.sound

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.SystemClock
import android.util.Log
import com.retrocam.app.ui.UiSound
import com.retrocam.app.ui.UiSounds
import java.util.EnumMap
import java.util.concurrent.Executors

/** Plays the sounds as touch feedback, so they follow the silent mode of the phone. */
class UiSoundPlayer(@Volatile var enabled: Boolean) : UiSounds {

    // Audio calls can block for a moment; the screen must never wait for them.
    private val worker = Executors.newSingleThreadExecutor()
    private val tracks = EnumMap<UiSound, AudioTrack>(UiSound::class.java)
    private var lastTick = 0L

    override fun play(sound: UiSound) {
        if (!enabled || worker.isShutdown) return
        if (sound == UiSound.TICK) {
            val now = SystemClock.elapsedRealtime()
            if (now - lastTick < TICK_PAUSE_MS) return
            lastTick = now
        }
        worker.execute {
            runCatching {
                val track = tracks.getOrPut(sound) { load(SoundShapes.of(sound)) }
                track.stop()
                track.reloadStaticData()
                track.play()
            }.onFailure { Log.w("UiSoundPlayer", "$sound cannot be played", it) }
        }
    }

    fun release() {
        if (worker.isShutdown) return
        worker.execute { tracks.values.forEach { it.release() } }
        worker.shutdown()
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

    private companion object {
        /** Faster notches melt into one noise. */
        const val TICK_PAUSE_MS = 40L
    }
}
