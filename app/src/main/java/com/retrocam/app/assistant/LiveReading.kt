package com.retrocam.app.assistant

/** What the AI mode shows over the moving camera picture. */
data class LiveReading(
    val picture: PictureReading,
    /** The part the user pointed at, seen by itself; null when nobody has pointed at anything. */
    val spot: PictureReading? = null,
)

/** A place in the picture, from 0 to 1 in both directions. */
data class Spot(val u: Float, val v: Float)
