package com.retrocam.app.ui.pro

import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner

/** The line that shows whether the phone is held straight; nothing on a phone without the sensor. */
@Composable
fun LevelGauge(displayDegrees: Int, owner: LifecycleOwner, modifier: Modifier = Modifier) {
    val lean by rememberLean(displayDegrees, owner)
    LevelLine(lean, modifier)
}

/** How far the picture leans while the app is in front. The value stays null while the phone lies flat. */
@Composable
private fun rememberLean(displayDegrees: Int, owner: LifecycleOwner): State<Float?> {
    val context = LocalContext.current
    val lean = remember { mutableStateOf<Float?>(null) }
    val degrees by rememberUpdatedState(displayDegrees)
    DisposableEffect(owner) {
        val manager = context.getSystemService(SensorManager::class.java)
        val sensor = manager?.getDefaultSensor(Sensor.TYPE_GRAVITY) ?: manager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val measured = LevelMath.lean(event.values[0], event.values[1], event.values[2], degrees)
                lean.value = measured?.let { LevelMath.smooth(lean.value, it) }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        val watcher = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> if (sensor != null) manager?.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_GAME)
                Lifecycle.Event.ON_PAUSE -> manager?.unregisterListener(listener)
                else -> Unit
            }
        }
        // An observer added to a running screen is told about its resume at once.
        owner.lifecycle.addObserver(watcher)
        onDispose {
            owner.lifecycle.removeObserver(watcher)
            manager?.unregisterListener(listener)
            lean.value = null
        }
    }
    return lean
}
