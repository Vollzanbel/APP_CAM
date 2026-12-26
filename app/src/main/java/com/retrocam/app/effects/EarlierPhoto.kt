package com.retrocam.app.effects

import android.graphics.Bitmap

/** An exposure that was already on the film when a photo was taken on it. */
interface EarlierPhoto {

    /** How the opened picture has to be turned clockwise, and mirrored afterwards, to be upright. */
    val rotationDegrees: Int
    val mirrorHorizontal: Boolean

    /** The picture is only there while [work] runs, because a few photos in full size would fill the memory. */
    fun <T> open(work: (Bitmap) -> T): T
}
