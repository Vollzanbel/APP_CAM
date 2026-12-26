package com.retrocam.app.assistant

import android.graphics.Bitmap

/**
 * Names what the camera sees while it moves: first the whole picture, then the main thing or the [Spot] the user
 * pointed at from closer. One instance per visit to the AI mode.
 */
class LiveReader(private val own: OwnThings) {

    private val whole = SteadyReading()
    private val near = SteadyReading()
    private val pointed = SteadyReading()
    private var shown = emptySet<String>()
    private var lastSpot: Spot? = null

    /** Slow; call it off the main thread. */
    fun read(recognizer: PictureRecognizer, picture: Bitmap, spot: Spot?): LiveReading {
        val reader = recognizer.reader
        val pixels = Pixels.of(picture)
        val seen = whole.add(recognizer.look(pixels))
        val map = reader.map(seen)
        if (spot != lastSpot) pointed.forget()
        lastSpot = spot
        val main = map.main?.part?.takeIf { it.isWorthACloserLook }
        val closer = if (main == null || spot != null) null else near.add(recognizer.look(pixels, main))
        val reading = reader.read(seen, map, closer, own, shown)
        shown = reading.things.mapTo(HashSet()) { it.word }
        if (spot == null) return LiveReading(reading)
        val part = map.partAt(spot.u, spot.v)
        return LiveReading(reading, reader.readPart(pointed.add(recognizer.look(pixels, part)), part, map, spot.u, spot.v, own))
    }
}
