package com.retrocam.app.touch

import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.Process
import android.os.SystemClock
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import androidx.annotation.RequiresApi
import com.retrocam.app.ui.kit.Feel
import com.retrocam.app.ui.kit.Touch
import com.retrocam.app.ui.kit.VibrationLevel

/**
 * Lets the phone answer every touch: a vibration with the weight of the control, and the sound that
 * belongs to it. Vibrations count as touch feedback, so the phone's own switch for them stays in charge.
 */
class PhoneTouch(context: Context) : Touch {

    @Volatile var sounds = true
    @Volatile var vibration = VibrationLevel.NORMAL

    /** A microphone is open and would hear both. */
    @Volatile var quiet = false

    private val vibrator = findVibrator(context.applicationContext)

    // The calls can block for a moment; the screen must never wait for them.
    private val thread = HandlerThread("Touch", Process.THREAD_PRIORITY_URGENT_DISPLAY).apply { start() }
    private val worker = Handler(thread.looper)
    private val player = SoundPlayer()
    private var lastLine = 0L

    private val primitives: Boolean by lazy {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && vibrator?.areAllPrimitivesSupported(
            VibrationEffect.Composition.PRIMITIVE_LOW_TICK,
            VibrationEffect.Composition.PRIMITIVE_TICK,
            VibrationEffect.Composition.PRIMITIVE_CLICK,
            VibrationEffect.Composition.PRIMITIVE_THUD,
        ) == true
    }

    override fun feel(what: Feel, strength: Float) {
        if (quiet) return
        if (what == Feel.TICK || what == Feel.NOTCH) {
            val now = SystemClock.uptimeMillis()
            // Faster lines melt into one noise.
            if (now - lastLine < LINE_PAUSE_MS) return
            lastLine = now
        }
        val amount = strength.coerceIn(0f, 1f)
        worker.post {
            runCatching { vibrate(what, amount * vibration.factor) }.onFailure { Log.w(TAG, "$what cannot be felt", it) }
            if (sounds) runCatching { player.play(what, 0.35f + 0.65f * amount) }.onFailure { Log.w(TAG, "$what cannot be heard", it) }
        }
    }

    fun release() {
        worker.post { player.release() }
        thread.quitSafely()
    }

    private fun vibrate(what: Feel, amount: Float) {
        val motor = vibrator ?: return
        if (amount <= 0f || !motor.hasVibrator()) return
        val effect = when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && primitives -> composed(what, amount)
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q -> VibrationEffect.createPredefined(ready(what))
            else -> single(what, amount, motor.hasAmplitudeControl())
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            motor.vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_TOUCH))
        } else {
            motor.vibrate(effect)
        }
    }

    @RequiresApi(Build.VERSION_CODES.S)
    private fun composed(what: Feel, amount: Float): VibrationEffect {
        val parts = VibrationEffect.startComposition()
        fun add(primitive: Int, scale: Float, pause: Int = 0) = parts.addPrimitive(primitive, (scale * amount).coerceIn(0.01f, 1f), pause)
        when (what) {
            Feel.TICK -> add(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, 0.55f)
            Feel.NOTCH -> add(VibrationEffect.Composition.PRIMITIVE_TICK, 0.95f)
            Feel.LAND -> add(VibrationEffect.Composition.PRIMITIVE_THUD, 0.55f)
            Feel.PRESS -> add(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.60f)
            Feel.RELEASE -> add(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, 0.70f)
            Feel.STOP -> add(VibrationEffect.Composition.PRIMITIVE_THUD, 0.90f)
            Feel.SWITCH -> {
                add(VibrationEffect.Composition.PRIMITIVE_TICK, 0.70f)
                add(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.90f, pause = 36)
            }
            Feel.SHUTTER -> {
                add(VibrationEffect.Composition.PRIMITIVE_CLICK, 1f)
                add(VibrationEffect.Composition.PRIMITIVE_THUD, 0.60f, pause = 46)
            }
            Feel.DONE -> {
                add(VibrationEffect.Composition.PRIMITIVE_TICK, 0.70f)
                add(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.80f, pause = 90)
            }
        }
        return parts.compose()
    }

    /** What phones without fine control have ready. */
    @RequiresApi(Build.VERSION_CODES.Q)
    private fun ready(what: Feel): Int = when (what) {
        Feel.TICK, Feel.RELEASE, Feel.NOTCH -> VibrationEffect.EFFECT_TICK
        Feel.PRESS, Feel.LAND, Feel.SWITCH -> VibrationEffect.EFFECT_CLICK
        Feel.STOP, Feel.SHUTTER -> VibrationEffect.EFFECT_HEAVY_CLICK
        Feel.DONE -> VibrationEffect.EFFECT_DOUBLE_CLICK
    }

    private fun single(what: Feel, amount: Float, amplitudes: Boolean): VibrationEffect {
        val (millis, power) = when (what) {
            Feel.TICK, Feel.RELEASE -> 6L to 0.35f
            Feel.NOTCH -> 9L to 0.55f
            Feel.PRESS, Feel.SWITCH, Feel.DONE -> 14L to 0.7f
            Feel.LAND, Feel.STOP -> 20L to 0.8f
            Feel.SHUTTER -> 24L to 1f
        }
        val amplitude = if (amplitudes) (255 * power * amount).toInt().coerceIn(1, 255) else VibrationEffect.DEFAULT_AMPLITUDE
        return VibrationEffect.createOneShot(millis, amplitude)
    }

    private companion object {
        const val TAG = "PhoneTouch"
        const val LINE_PAUSE_MS = 26L

        fun findVibrator(context: Context): Vibrator? =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
    }
}
