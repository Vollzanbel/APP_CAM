package com.retrocam.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Original line icons drawn on a 24 x 24 grid, so the app ships no third-party artwork. */
enum class AppIcon {
    FLASH_OFF,
    FLASH_AUTO,
    FLASH_ON,
    TORCH,
    GRID,
    DATE,
    TIMER,
    RATIO,
    LAYERS,
    TURN,
    CROP,
    PLUS,
    MINUS,
    SETTINGS,
    EXPOSURE,
    FLIP,
    GALLERY,
    BACK,
    CLOSE,
    CHEVRON,
    SHARE,
    SEARCH,
    ALIKE,
    REFRESH,
    LOCK,
    STAR,
    STAR_FILLED,
    LENS,
    COMBO,
    TEMPLATE,
    EDIT,
    PRO,
    TRASH,
    ASSISTANT,
    UNDO,
    PHOTO,
    VIDEO,
    PLAY,
    PAUSE,
    MICROPHONE,
}

@Composable
fun LineIcon(
    icon: AppIcon,
    tint: Color,
    modifier: Modifier = Modifier.size(24.dp),
) {
    Canvas(modifier = modifier) { IconPen(this, tint).draw(icon) }
}

/** Generic camera silhouette for the catalog's `iconType`; unknown types use the compact camera. */
@Composable
fun CameraTypeIcon(
    iconType: String,
    tint: Color,
    modifier: Modifier = Modifier.size(24.dp),
) {
    Canvas(modifier = modifier) { IconPen(this, tint).drawCamera(iconType) }
}

private class IconPen(private val scope: DrawScope, private val tint: Color) {
    private val unit = scope.size.minDimension / 24f
    private val stroke = Stroke(width = 1.6f * unit, cap = StrokeCap.Round, join = StrokeJoin.Round)

    fun draw(icon: AppIcon) {
        when (icon) {
            AppIcon.FLASH_OFF -> {
                bolt(0f)
                line(4f, 3.5f, 20f, 20.5f)
            }
            AppIcon.FLASH_AUTO -> {
                bolt(-3f)
                poly(15.4f, 21f, 18.1f, 14f, 20.8f, 21f)
                line(16.4f, 18.8f, 19.8f, 18.8f)
            }
            AppIcon.FLASH_ON -> bolt(0f, filled = true)
            AppIcon.TORCH -> {
                poly(7f, 3f, 17f, 3f, 17f, 7f, 14.5f, 10.5f, 14.5f, 21f, 9.5f, 21f, 9.5f, 10.5f, 7f, 7f, closed = true)
                line(12f, 13f, 12f, 15.5f)
            }
            AppIcon.GRID -> {
                box(3.5f, 3.5f, 17f, 17f, 2f)
                line(9.2f, 3.5f, 9.2f, 20.5f)
                line(14.8f, 3.5f, 14.8f, 20.5f)
                line(3.5f, 9.2f, 20.5f, 9.2f)
                line(3.5f, 14.8f, 20.5f, 14.8f)
            }
            AppIcon.DATE -> {
                box(3.5f, 5f, 17f, 15.5f, 2.5f)
                line(3.5f, 10f, 20.5f, 10f)
                line(8f, 3f, 8f, 6.5f)
                line(16f, 3f, 16f, 6.5f)
            }
            AppIcon.TIMER -> {
                circle(12f, 13.5f, 7.5f)
                line(12f, 13.5f, 12f, 9.5f)
                line(12f, 13.5f, 14.6f, 15f)
                line(9.8f, 2.8f, 14.2f, 2.8f)
                line(12f, 2.8f, 12f, 6f)
            }
            AppIcon.RATIO -> {
                poly(3.5f, 9.5f, 3.5f, 4.5f, 8.5f, 4.5f)
                poly(20.5f, 14.5f, 20.5f, 19.5f, 15.5f, 19.5f)
                box(7.5f, 8f, 9f, 8f, 1.2f)
            }
            // Two frames on the same piece of film.
            AppIcon.LAYERS -> {
                box(2.8f, 4.5f, 12.4f, 10f, 1.4f)
                box(8.8f, 9.5f, 12.4f, 10f, 1.4f)
            }
            AppIcon.TURN -> {
                box(3.5f, 11.5f, 12f, 8.5f, 1.5f)
                arc(12.5f, 11f, 7f, -90f, 75f)
                poly(16.4f, 9.4f, 19.6f, 12.2f, 21.8f, 8.6f)
            }
            // Two angles that enclose what is kept, as on the easel of an enlarger.
            AppIcon.CROP -> {
                poly(7f, 2.8f, 7f, 17f, 21.2f, 17f)
                poly(2.8f, 7f, 17f, 7f, 17f, 21.2f)
            }
            AppIcon.PLUS -> {
                line(12f, 6f, 12f, 18f)
                line(6f, 12f, 18f, 12f)
            }
            AppIcon.MINUS -> line(6f, 12f, 18f, 12f)
            AppIcon.SETTINGS -> {
                line(3.5f, 7f, 12.5f, 7f)
                circle(15f, 7f, 2.5f)
                line(17.5f, 7f, 20.5f, 7f)
                line(3.5f, 17f, 6.5f, 17f)
                circle(9f, 17f, 2.5f)
                line(11.5f, 17f, 20.5f, 17f)
            }
            AppIcon.EXPOSURE -> {
                circle(12f, 12f, 3.8f)
                for (i in 0 until 8) {
                    val a = (i * PI / 4).toFloat()
                    line(12f + 6.8f * cos(a), 12f + 6.8f * sin(a), 12f + 9f * cos(a), 12f + 9f * sin(a))
                }
            }
            AppIcon.FLIP -> {
                arc(12f, 12f, 8f, 200f, 130f)
                poly(15.2f, 6.6f, 18.9f, 8f, 19.6f, 4.1f)
                arc(12f, 12f, 8f, 20f, 130f)
                poly(8.8f, 17.4f, 5.1f, 16f, 4.4f, 19.9f)
            }
            AppIcon.GALLERY -> {
                box(3.5f, 4.5f, 17f, 15f, 2.5f)
                circle(8.5f, 9.3f, 1.5f)
                poly(4.5f, 17.5f, 10f, 12.5f, 13.5f, 15.5f, 16f, 13f, 20f, 17f)
            }
            AppIcon.BACK -> poly(14.5f, 5f, 7.5f, 12f, 14.5f, 19f)
            AppIcon.CLOSE -> {
                line(6f, 6f, 18f, 18f)
                line(18f, 6f, 6f, 18f)
            }
            AppIcon.CHEVRON -> poly(9.5f, 6f, 15.5f, 12f, 9.5f, 18f)
            AppIcon.SHARE -> {
                circle(18f, 5.5f, 2.5f)
                circle(6f, 12f, 2.5f)
                circle(18f, 18.5f, 2.5f)
                line(8.2f, 10.8f, 15.8f, 6.7f)
                line(8.2f, 13.2f, 15.8f, 17.3f)
            }
            AppIcon.SEARCH -> {
                circle(10.5f, 10.5f, 6.5f)
                line(15.3f, 15.3f, 20.5f, 20.5f)
            }
            // Two pictures of the same hill.
            AppIcon.ALIKE -> for (x in listOf(2.6f, 13f)) {
                box(x, 6f, 8.4f, 12f, 1.4f)
                poly(x + 1.4f, 15.6f, x + 4.2f, 11.4f, x + 7f, 15.6f)
            }
            AppIcon.REFRESH -> {
                arc(12f, 12f, 8f, -60f, 300f)
                poly(6.6f, 8.8f, 8f, 5.1f, 4.1f, 4.4f)
            }
            AppIcon.LOCK -> {
                box(5.5f, 10.5f, 13f, 10f, 2f)
                arc(12f, 10.5f, 4f, 180f, 180f)
            }
            AppIcon.STAR -> star(filled = false)
            AppIcon.STAR_FILLED -> star(filled = true)
            AppIcon.LENS -> {
                circle(12f, 12f, 8.8f)
                circle(12f, 12f, 5.4f)
                arc(12f, 12f, 2.8f, 180f, 90f)
            }
            AppIcon.COMBO -> poly(
                12f, 3f, 14.2f, 9.8f, 21f, 12f, 14.2f, 14.2f, 12f, 21f, 9.8f, 14.2f, 3f, 12f, 9.8f, 9.8f,
                closed = true,
            )
            AppIcon.TEMPLATE -> {
                box(3.5f, 3.5f, 17f, 9f, 1.5f)
                box(3.5f, 15.5f, 7.2f, 5f, 1.2f)
                box(13.3f, 15.5f, 7.2f, 5f, 1.2f)
            }
            AppIcon.EDIT -> {
                poly(4f, 20f, 4.8f, 15.8f, 15.8f, 4.8f, 19.2f, 8.2f, 8.2f, 19.2f, closed = true)
                line(13.4f, 7.2f, 16.8f, 10.6f)
            }
            AppIcon.PRO -> {
                circle(12f, 13f, 6f)
                line(12f, 13f, 14.8f, 10.2f)
                for (degrees in listOf(180, 225, 270, 315, 360)) {
                    val a = (degrees * PI / 180).toFloat()
                    line(12f + 8.6f * cos(a), 13f + 8.6f * sin(a), 12f + 9.8f * cos(a), 13f + 9.8f * sin(a))
                }
            }
            AppIcon.TRASH -> {
                line(4f, 6.5f, 20f, 6.5f)
                poly(9f, 6.5f, 9f, 3.5f, 15f, 3.5f, 15f, 6.5f)
                poly(6f, 6.5f, 7f, 20.5f, 17f, 20.5f, 18f, 6.5f)
                line(10.2f, 10.5f, 10.5f, 16.5f)
                line(13.8f, 10.5f, 13.5f, 16.5f)
            }
            AppIcon.UNDO -> {
                arc(12.5f, 13f, 6.5f, -160f, 265f)
                poly(5.2f, 5.2f, 6.2f, 10.6f, 11.6f, 9.8f)
            }
            AppIcon.PHOTO -> {
                box(3f, 7f, 18f, 12.5f, 2f)
                circle(12f, 13.2f, 3.7f)
                poly(8.4f, 7f, 9.9f, 4.2f, 14.1f, 4.2f, 15.6f, 7f)
            }
            AppIcon.VIDEO -> {
                box(2.5f, 6.5f, 13f, 11f, 2f)
                poly(15.5f, 10.6f, 21.5f, 7.6f, 21.5f, 16.4f, 15.5f, 13.4f)
            }
            AppIcon.PLAY -> poly(8f, 5f, 19f, 12f, 8f, 19f, closed = true, filled = true)
            AppIcon.PAUSE -> for (x in listOf(6.8f, 14.2f)) poly(x, 5.5f, x + 3f, 5.5f, x + 3f, 18.5f, x, 18.5f, closed = true, filled = true)
            AppIcon.MICROPHONE -> {
                box(9f, 3f, 6f, 11f, 3f)
                arc(12f, 11f, 6.4f, 0f, 180f)
                line(12f, 17.4f, 12f, 21f)
                line(8.5f, 21f, 15.5f, 21f)
            }
            // A wand with sparks.
            AppIcon.ASSISTANT -> {
                poly(3.6f, 18.6f, 13.6f, 8.6f, 15.4f, 10.4f, 5.4f, 20.4f, closed = true)
                line(11.4f, 10.8f, 13.2f, 12.6f)
                line(16.6f, 3f, 16.6f, 6.2f)
                line(15f, 4.6f, 18.2f, 4.6f)
                line(20f, 9.6f, 20f, 12.4f)
                line(18.6f, 11f, 21.4f, 11f)
                line(8.4f, 3.8f, 8.4f, 6.2f)
                line(7.2f, 5f, 9.6f, 5f)
            }
        }
    }

    fun drawCamera(iconType: String) {
        when (iconType) {
            "compact_film" -> {
                box(2.5f, 6.5f, 19f, 12.5f, 2f)
                box(9f, 8.2f, 6f, 1.8f, 0.6f)
                circle(12f, 14.2f, 3f)
                line(16f, 4.5f, 18.5f, 4.5f)
            }
            "slr_film" -> {
                poly(8f, 7f, 10f, 3.5f, 14f, 3.5f, 16f, 7f)
                box(2.5f, 7f, 19f, 12.5f, 2f)
                circle(12f, 13.3f, 4.4f)
                circle(12f, 13.3f, 1.8f)
            }
            "half_frame" -> {
                box(4f, 6f, 16f, 13.5f, 2f)
                circle(12f, 12.8f, 4.6f)
                circle(12f, 12.8f, 2f)
                line(6.5f, 3.8f, 9.5f, 3.8f)
            }
            "disposable" -> {
                box(2.5f, 6.5f, 19f, 12.5f, 1.5f)
                circle(10f, 12f, 2.6f)
                box(15f, 8.7f, 4f, 3.6f, 0.8f)
                line(5.5f, 16.7f, 18.5f, 16.7f)
            }
            "toy_lens" -> {
                box(8.5f, 3.8f, 7f, 4.2f, 1f)
                box(3f, 8f, 18f, 12f, 3f)
                circle(12f, 14f, 3.9f)
            }
            "instant" -> {
                poly(4f, 10f, 6.5f, 4.5f, 17.5f, 4.5f, 20f, 10f, 20f, 19.5f, 4f, 19.5f, closed = true)
                circle(12f, 11.2f, 3f)
                line(7f, 16.8f, 17f, 16.8f)
            }
            "medium_format" -> {
                box(5f, 3f, 14f, 18f, 2f)
                circle(12f, 7.8f, 2.2f)
                circle(12f, 15.2f, 3.4f)
            }
            "camcorder" -> {
                box(2.5f, 8f, 13f, 9.5f, 2f)
                poly(15.5f, 11.3f, 21.5f, 8.3f, 21.5f, 17.2f, 15.5f, 14.2f)
                line(5f, 5.2f, 11f, 5.2f)
            }
            "camera_phone" -> {
                box(6.5f, 2.5f, 11f, 19f, 2.5f)
                circle(12f, 8.2f, 2.8f)
                line(10f, 18.6f, 14f, 18.6f)
            }
            else -> {
                box(2.5f, 6.5f, 19f, 12.5f, 2.5f)
                circle(14f, 12.8f, 3.8f)
                circle(14f, 12.8f, 1.2f)
                line(5.5f, 10f, 7.5f, 10f)
                line(5.5f, 4.3f, 8.5f, 4.3f)
            }
        }
    }

    private fun bolt(dx: Float, filled: Boolean = false) = poly(
        13f + dx, 2.5f, 5.5f + dx, 13.5f, 11f + dx, 13.5f, 10f + dx, 21.5f, 18.5f + dx, 10f, 12.5f + dx, 10f,
        closed = true, filled = filled,
    )

    private fun star(filled: Boolean) {
        val points = FloatArray(20)
        for (i in 0 until 10) {
            val radius = if (i % 2 == 0) 9.2f else 4.1f
            val a = (-PI / 2 + i * PI / 5).toFloat()
            points[i * 2] = 12f + radius * cos(a)
            points[i * 2 + 1] = 12.6f + radius * sin(a)
        }
        poly(*points, closed = true, filled = filled)
    }

    private fun line(x1: Float, y1: Float, x2: Float, y2: Float) = scope.drawLine(
        color = tint,
        start = Offset(x1 * unit, y1 * unit),
        end = Offset(x2 * unit, y2 * unit),
        strokeWidth = stroke.width,
        cap = StrokeCap.Round,
    )

    private fun poly(vararg points: Float, closed: Boolean = false, filled: Boolean = false) {
        val path = Path().apply {
            moveTo(points[0] * unit, points[1] * unit)
            for (i in 2 until points.size step 2) lineTo(points[i] * unit, points[i + 1] * unit)
            if (closed) close()
        }
        if (filled) scope.drawPath(path, tint, style = Fill)
        scope.drawPath(path, tint, style = stroke)
    }

    private fun circle(cx: Float, cy: Float, radius: Float) =
        scope.drawCircle(tint, radius = radius * unit, center = Offset(cx * unit, cy * unit), style = stroke)

    private fun box(x: Float, y: Float, w: Float, h: Float, corner: Float) = scope.drawRoundRect(
        color = tint,
        topLeft = Offset(x * unit, y * unit),
        size = Size(w * unit, h * unit),
        cornerRadius = CornerRadius(corner * unit, corner * unit),
        style = stroke,
    )

    private fun arc(cx: Float, cy: Float, radius: Float, start: Float, sweep: Float) = scope.drawArc(
        color = tint,
        startAngle = start,
        sweepAngle = sweep,
        useCenter = false,
        topLeft = Offset((cx - radius) * unit, (cy - radius) * unit),
        size = Size(2f * radius * unit, 2f * radius * unit),
        style = stroke,
    )
}
