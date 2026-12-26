package com.retrocam.app.video

import android.net.Uri

/** A recording, from its start until it lies in the gallery. One instance per recording. */
interface RunningVideo {

    /** Nanoseconds of video until now. */
    val length: Long
    val bytes: Long

    /** Bytes that will be needed in addition once the recording is over. */
    val owed: Long get() = 0L

    /** The loudest sound of the last moment from 0 to 1, or null without a microphone. */
    val level: Float?

    /** Opens everything and starts. [withSound] is false while the permission for the microphone is missing. */
    suspend fun start(withSound: Boolean)

    fun pause()

    fun resume()

    /** Ends the recording and puts it into the gallery. Null when it goes to the [Darkroom] first and gets there later. */
    suspend fun stop(notes: VideoNotes): Recorded?

    /** Ends the recording without keeping anything. */
    suspend fun discard()
}

/** A finished recording. */
data class Recorded(
    val uri: Uri,
    val lengthNs: Long,
    /** Pictures the phone was too slow for. */
    val missed: Int,
    /** Sound was wanted, but no microphone could be opened. */
    val lostSound: Boolean,
    /** The encoder could not do the wanted size, so the video got this one. */
    val smaller: PixelSize?,
)
