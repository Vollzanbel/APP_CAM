package com.retrocam.app.ui.kit

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.retrocam.app.ui.theme.Engraving
import com.retrocam.app.ui.theme.Finish
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** What the big button stands for right now. */
enum class ShutterFace {
    /** Takes a photo. */
    PHOTO,

    /** Looks at the scene instead of taking a photo. */
    SCAN,

    /** Stops what is running, like the timer. */
    STOP,

    /** Starts a video. */
    RECORD,

    /** Ends the running video. */
    RECORDING,
}

/**
 * The shutter button: a turned metal collar with a loose, slightly domed key in it. The key sinks deep
 * and comes back late. [label] and [detail] are engraved on it.
 */
@Composable
fun ShutterKey(
    face: ShutterFace,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    detail: String? = null,
    busy: Boolean = false,
    enabled: Boolean = true,
    size: Dp = 84.dp,
) {
    val finish = Finish.current
    val source = remember { MutableInteractionSource() }
    // Its release is the photo itself, which has its own sound.
    val push = pushOf(source, feelRelease = false)
    val hot = face == ShutterFace.SCAN || face == ShutterFace.RECORD || face == ShutterFace.RECORDING
    val key by animateColorAsState(if (hot) finish.accent else Color(0xFFF2ECE0), tween(260), label = "key")
    // Square while pressing it ends something.
    val square by animateFloatAsState(if (face == ShutterFace.STOP || face == ShutterFace.RECORDING) 1f else 0f, spring(0.7f, 380f), label = "square")
    val sunk by animateFloatAsState(if (busy) 1f else 0f, spring(0.8f, 500f), label = "busy")
    Box(
        modifier = modifier
            .size(size)
            .clickable(interactionSource = source, indication = null, enabled = enabled && !busy, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description }
            .drawBehind {
                if (com.retrocam.app.Off.has("shutter")) return@drawBehind
                drawCollar(finish)
                drawKey(key, push.value.coerceAtLeast(sunk * 0.8f), square, busy)
            },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.graphicsLayer {
                val amount = push.value.coerceAtLeast(sunk * 0.8f)
                scaleX = 1f - 0.08f * amount
                scaleY = scaleX
                translationY = 2.dp.toPx() * amount
                alpha = 1f - square
            },
        ) {
            val ink = if (hot) finish.onAccent else Color(0xFF1C1814)
            if (label != null) EngravedText(label, color = ink, style = if (detail == null) Engraving.markLarge else Engraving.mark)
            if (detail != null) EngravedText(detail, color = ink, style = if (label == null) Engraving.markLarge else Engraving.mark)
        }
    }
}

private fun DrawScope.drawCollar(finish: Finish) {
    val radius = size.minDimension / 2f
    // Turned metal reflects in rays, so the light runs around the collar.
    val turned = Brush.sweepGradient(
        0f to finish.ringMiddle,
        0.10f to finish.ringDark,
        0.22f to finish.ringMiddle,
        0.34f to finish.ringDark,
        0.52f to finish.ringLight,
        0.62f to finish.ringMiddle,
        0.78f to mix(finish.ringLight, Color.White, 0.25f),
        0.90f to finish.ringMiddle,
        1f to finish.ringMiddle,
        center = center,
    )
    drawCircle(Color.Black.copy(alpha = 0.5f), radius, center + Offset(0f, 1.5.dp.toPx()))
    drawCircle(turned, radius)
    val ridges = ArrayList<Offset>(RIDGES * 2)
    for (i in 0 until RIDGES) {
        val a = (i * 2.0 * PI / RIDGES).toFloat()
        ridges += center + Offset(cos(a), sin(a)) * (radius - 0.6.dp.toPx())
        ridges += center + Offset(cos(a), sin(a)) * (radius - 3.4.dp.toPx())
    }
    if (!com.retrocam.app.Off.has("grip")) drawPoints(ridges, PointMode.Lines, Color.Black.copy(alpha = 0.55f), strokeWidth = 1.2.dp.toPx())
    drawCircle(Color.White.copy(alpha = 0.16f), radius - 4.2.dp.toPx(), style = Stroke(0.8.dp.toPx()))
    drawCircle(Color(0xFF050504), radius - 6.5.dp.toPx())
}

private fun DrawScope.drawKey(color: Color, push: Float, square: Float, busy: Boolean) {
    val full = size.minDimension / 2f - 8.5.dp.toPx()
    val radius = full * (1f - 0.065f * push) * (1f - 0.42f * square)
    val middle = center + Offset(0f, 2.dp.toPx() * push)
    val corner = radius * (1f - 0.72f * square)
    val lit = mix(color, Color.White, 0.55f)
    val shaded = mix(color, Color.Black, 0.26f + 0.16f * push)
    val area = Size(radius * 2f, radius * 2f)
    val topLeft = middle - Offset(radius, radius)
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(lit, mix(color, Color.Black, 0.10f * push), shaded), startY = topLeft.y, endY = topLeft.y + area.height),
        topLeft = topLeft,
        size = area,
        cornerRadius = CornerRadius(corner, corner),
    )
    // The dome: a slightly darker, softly lit face inside the bright rim.
    val rim = 2.4.dp.toPx()
    drawRoundRect(
        brush = Brush.radialGradient(
            0f to mix(color, Color.White, 0.22f * (1f - push)),
            0.75f to mix(color, Color.Black, 0.05f + 0.10f * push),
            1f to mix(color, Color.Black, 0.14f + 0.12f * push),
            center = middle - Offset(radius * 0.25f, radius * 0.38f),
            radius = radius * 1.7f,
        ),
        topLeft = topLeft + Offset(rim, rim),
        size = Size(area.width - 2 * rim, area.height - 2 * rim),
        cornerRadius = CornerRadius((corner - rim).coerceAtLeast(0f)),
    )
    if (busy) drawRoundRect(Color.Black.copy(alpha = 0.35f), topLeft, area, CornerRadius(corner, corner))
}

private const val RIDGES = 96
