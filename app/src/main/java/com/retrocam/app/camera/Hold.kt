package com.retrocam.app.camera

import android.content.Context
import android.view.OrientationEventListener
import kotlin.math.abs
import kotlin.math.roundToInt

/** Which way the phone is held. Its screen may be locked and stay as it is while the phone turns. */
object Hold {
    /** A quarter turn is only taken over once the phone has clearly passed the middle between two of them. */
    private const val CLEARLY = 60

    /**
     * The quarter the phone stands in, after it was in [current]. [tilt] is what the sensor reports: degrees clockwise
     * from upright. The answer counts like the rotation of a display, so against the clock.
     */
    fun quarter(current: Int, tilt: Int): Int {
        val turned = FrameTransform.normalizeRotation(360 - current)
        val away = abs((tilt - turned + 540) % 360 - 180)
        if (away <= CLEARLY) return current
        return (360 - (tilt / 90f).roundToInt() * 90 % 360) % 360
    }

    /** How far the phone is turned against its screen. */
    fun against(held: Int, displayRotation: Int): Int = FrameTransform.normalizeRotation(held - FrameTransform.surfaceRotationToDegrees(displayRotation))
}

/** Tells [onTurn] each time the phone is held another way; see [Hold.quarter]. */
class HoldSensor(context: Context, start: Int, private val onTurn: (Int) -> Unit) : OrientationEventListener(context.applicationContext) {
    private var held = start

    override fun onOrientationChanged(orientation: Int) {
        // A phone that lies flat keeps what it was.
        if (orientation == ORIENTATION_UNKNOWN) return
        val next = Hold.quarter(held, orientation)
        if (next == held) return
        held = next
        onTurn(next)
    }
}
