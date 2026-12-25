package com.retrocam.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.retrocam.app.camera.CameraControlsMath
import com.retrocam.app.camera.ExposureCompensationMath
import com.retrocam.app.camera.ZoomBounds
import com.retrocam.app.ui.theme.RetroAmber
import com.retrocam.app.ui.theme.RetroSurface
import com.retrocam.app.ui.theme.RetroTextPrimary
import com.retrocam.app.ui.theme.RetroTextSecondary
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Row under the picture: zoom ruler, or the brightness slider while [showExposure]. Its height never
 * changes, because a resized viewfinder reopens the camera.
 */
@Composable
fun LensControlsRow(
    zoomRatio: Float,
    zoomBounds: ZoomBounds,
    onZoomBy: (Float) -> Unit,
    onResetZoom: () -> Unit,
    exposureBounds: ExposureCompensationMath.ExposureBounds,
    exposureEv: Float,
    showExposure: Boolean,
    onExposureChange: (Float) -> Unit,
    onToggleExposure: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(44.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (showExposure && exposureBounds.supported) {
            TickOnChange((exposureEv * 3f).roundToInt())
            ViewfinderChip(text = "Nol", active = false, onClick = { onExposureChange(0f) }, container = RetroSurface)
            Slider(
                value = exposureEv.coerceIn(exposureBounds.minEv, exposureBounds.maxEv),
                onValueChange = onExposureChange,
                valueRange = exposureBounds.minEv..exposureBounds.maxEv,
                modifier = Modifier
                    .weight(1f)
                    .semantics { contentDescription = "Kecerahan foto" },
                colors = SliderDefaults.colors(
                    thumbColor = RetroAmber,
                    activeTrackColor = RetroAmber,
                    inactiveTrackColor = RetroTextPrimary.copy(alpha = 0.3f),
                ),
            )
        } else if (zoomBounds.supported) {
            ViewfinderChip(
                text = CameraControlsMath.formatZoom(zoomRatio),
                active = abs(zoomRatio - 1f) > 0.04f,
                onClick = onResetZoom,
                container = RetroSurface,
            )
            ZoomDial(ratio = zoomRatio, bounds = zoomBounds, onZoomBy = onZoomBy, modifier = Modifier.weight(1f))
        } else {
            Spacer(modifier = Modifier.weight(1f))
        }
        if (exposureBounds.supported) {
            ViewfinderChip(
                text = ExposureCompensationMath.formatEv(exposureEv),
                active = showExposure || exposureEv != 0f,
                icon = AppIcon.EXPOSURE,
                onClick = onToggleExposure,
                container = RetroSurface,
            )
        }
    }
}

/** Ruler sliding under a fixed marker, like the zoom ring of a real lens. */
@Composable
fun ZoomDial(ratio: Float, bounds: ZoomBounds, onZoomBy: (Float) -> Unit, modifier: Modifier = Modifier) {
    val ticks = remember(bounds) { CameraControlsMath.zoomTicks(bounds) }
    val measurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelSmall
    val zoomBy by rememberUpdatedState(onZoomBy)
    // Also while pinching the picture: every line passing the marker is one notch.
    TickOnChange(ticks.count { it.ratio <= ratio + 0.001f }, resetKey = bounds)
    Canvas(
        modifier = modifier
            .fillMaxSize()
            .clip(CircleShape)
            .background(RetroSurface)
            .pointerInput(Unit) {
                detectHorizontalDragGestures { change, drag ->
                    change.consume()
                    zoomBy(CameraControlsMath.dialZoomFactor(drag.toDp().value))
                }
            }
            .padding(vertical = 5.dp)
            .semantics {
                contentDescription = "Geser untuk zoom"
                stateDescription = CameraControlsMath.formatZoom(ratio)
            },
    ) {
        val center = size.width / 2f
        for (tick in ticks) {
            val x = center + CameraControlsMath.dialOffsetDp(tick.ratio, ratio).dp.toPx()
            // Ticks fade out before the rounded ends.
            val alpha = 1f - (abs(x - center) / (center * 0.92f)).let { it * it * it }
            if (alpha <= 0.02f) continue
            val labelled = tick.label != null
            val color = (if (labelled) RetroTextPrimary else RetroTextSecondary).copy(alpha = alpha.coerceAtMost(1f))
            drawLine(
                color = color,
                start = Offset(x, size.height - (if (labelled) 13.dp else 8.dp).toPx()),
                end = Offset(x, size.height),
                strokeWidth = 1.5.dp.toPx(),
                cap = StrokeCap.Round,
            )
            if (tick.label != null) {
                val text = measurer.measure(tick.label, labelStyle)
                drawText(text, color = color, topLeft = Offset(x - text.size.width / 2f, 0f))
            }
        }
        drawLine(
            color = RetroAmber,
            start = Offset(center, size.height - 17.dp.toPx()),
            end = Offset(center, size.height),
            strokeWidth = 2.5.dp.toPx(),
            cap = StrokeCap.Round,
        )
    }
}
