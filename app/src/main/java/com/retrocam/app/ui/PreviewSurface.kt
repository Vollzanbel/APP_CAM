package com.retrocam.app.ui

import android.content.Context
import android.content.pm.PackageManager
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Surface
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.WindowManager
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.retrocam.app.effects.EffectEngine
import com.retrocam.app.template.PhotoTemplate
import com.retrocam.app.template.SlotEdit
import kotlin.math.roundToInt

/** Hosts the surface the effect engine draws the live preview on. */
@Composable
internal fun PreviewSurface(effectEngine: EffectEngine, modifier: Modifier = Modifier) {
    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            SurfaceView(ctx).apply {
                holder.addCallback(
                    object : SurfaceHolder.Callback {
                        override fun surfaceCreated(holder: SurfaceHolder) {
                            val frame = holder.surfaceFrame
                            attach(holder, frame.width(), frame.height())
                        }

                        override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) = attach(holder, width, height)

                        override fun surfaceDestroyed(holder: SurfaceHolder) {
                            effectEngine.detachPreviewSurface()
                        }

                        private fun attach(holder: SurfaceHolder, width: Int, height: Int) {
                            if (width > 0 && height > 0) effectEngine.attachPreviewSurface(holder.surface, width, height)
                        }
                    },
                )
            }
        },
    )
}

/** Limits the content to where the camera fills a photo of the [page] that fills the parent; without a page it fills everything. */
internal fun Modifier.slotBounds(page: PhotoTemplate?, slotIndex: Int): Modifier = layout { measurable, constraints ->
    val slot = page?.slots?.getOrNull(slotIndex)?.let { SlotEdit.upright(it, page).move.box(it.centerX, it.centerY, it.width, it.height) }
    val unit = if (page == null) 0f else constraints.maxWidth.toFloat() / page.width
    val left = ((slot?.x ?: 0) * unit).roundToInt()
    val top = ((slot?.y ?: 0) * unit).roundToInt()
    val right = if (slot == null) constraints.maxWidth else ((slot.x + slot.width) * unit).roundToInt()
    val bottom = if (slot == null) constraints.maxHeight else ((slot.y + slot.height) * unit).roundToInt()
    val content = measurable.measure(
        Constraints.fixed((right - left).coerceAtLeast(1), (bottom - top).coerceAtLeast(1)),
    )
    layout(constraints.maxWidth, constraints.maxHeight) { content.place(left, top) }
}

/** How the display is turned right now, as one of the `Surface.ROTATION_` values. */
@Composable
internal fun rememberDisplayRotation(): Int {
    val context = LocalContext.current
    val orientation = LocalConfiguration.current.orientation
    var rotation by remember { mutableIntStateOf(readDisplayRotation(context)) }
    DisposableEffect(context) {
        val displays = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
        val listener = object : DisplayManager.DisplayListener {
            override fun onDisplayAdded(displayId: Int) = Unit
            override fun onDisplayRemoved(displayId: Int) = Unit
            override fun onDisplayChanged(displayId: Int) {
                rotation = readDisplayRotation(context)
            }
        }
        displays?.registerDisplayListener(listener, Handler(Looper.getMainLooper()))
        onDispose { displays?.unregisterDisplayListener(listener) }
    }
    LaunchedEffect(orientation) { rotation = readDisplayRotation(context) }
    return rotation
}

private fun readDisplayRotation(context: Context): Int =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        context.display?.rotation ?: Surface.ROTATION_0
    } else {
        @Suppress("DEPRECATION")
        (context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager)?.defaultDisplay?.rotation ?: Surface.ROTATION_0
    }

internal fun hasPermission(context: Context, permission: String): Boolean =
    ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
