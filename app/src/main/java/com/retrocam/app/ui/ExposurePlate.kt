package com.retrocam.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.retrocam.app.effects.ExposureMix
import com.retrocam.app.ui.kit.Corners
import com.retrocam.app.ui.kit.EngravedLabel
import com.retrocam.app.ui.kit.EngravedText
import com.retrocam.app.ui.kit.pushKey
import com.retrocam.app.ui.theme.RetroAccent

/**
 * What the film has seen so far, on the lower edge of the picture: how many exposures there are and how many there
 * will be, and how they come together. All of it can be changed until the last one.
 */
@Composable
fun ExposurePlate(
    taken: Int,
    count: Int,
    mix: ExposureMix,
    onCount: () -> Unit,
    onMix: () -> Unit,
    onUndo: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    /** False while a photo is being made. */
    enabled: Boolean = true,
) {
    BoxWithConstraints(modifier) {
        val plenty = maxWidth >= 260.dp
        // A tall, narrow picture has no room to spare.
        val tight = maxWidth < 215.dp
        val side = if (tight) 10.dp else 12.dp
        Row(
            modifier = Modifier.clip(Corners.key).background(Color.Black.copy(alpha = 0.64f)).height(40.dp).alpha(if (enabled) 1f else 0.5f),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PlateKey("Foto ${taken + 1} dari $count di film yang sama. Ketuk untuk mengubah jumlahnya.", enabled, onCount, side) {
                if (!tight) FilmFrames(taken, count)
                EngravedText("${taken + 1}/$count", color = Color.White)
            }
            Groove()
            PlateKey("Cara menyatu: ${mix.label}. Ketuk untuk mengganti.", enabled, onMix, side, Modifier.weight(1f, fill = false)) {
                if (plenty) EngravedLabel("Campur", color = Color.White.copy(alpha = 0.72f))
                EngravedText(mix.label, color = Color.White)
            }
            if (taken > 0) {
                Groove()
                PlateKey("Lepas foto terakhir dari film", enabled, onUndo, side) { LineIcon(AppIcon.UNDO, tint = Color.White, modifier = Modifier.size(17.dp)) }
            }
            // The entry in the wheel above does the same.
            if (tight && taken > 0) return@Row
            Groove()
            PlateKey("Matikan paparan ganda", enabled, onClose, side) { LineIcon(AppIcon.CLOSE, tint = Color.White, modifier = Modifier.size(17.dp)) }
        }
    }
}

@Composable
private fun PlateKey(
    description: String,
    enabled: Boolean,
    onClick: () -> Unit,
    side: Dp,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) = Row(
    modifier = modifier
        .fillMaxHeight()
        .pushKey(enabled = enabled, depth = 0.05f, onClick = onClick)
        .semantics { contentDescription = description }
        .padding(horizontal = side),
    verticalAlignment = Alignment.CenterVertically,
) { Row(Modifier.clearAndSetSemantics {}, Arrangement.spacedBy(8.dp), Alignment.CenterVertically, content) }

@Composable
private fun Groove() = Box(Modifier.width(1.dp).height(20.dp).background(Color.White.copy(alpha = 0.22f)))

/** One small frame for every exposure, each a little beside the one below it; those on the film are filled. */
@Composable
private fun FilmFrames(taken: Int, count: Int) {
    val shift = 6.dp
    Canvas(Modifier.size(width = 13.dp + shift * (count - 1), height = 16.dp)) {
        val frame = Size(12.dp.toPx(), 10.dp.toPx())
        val down = (size.height - frame.height - 1.dp.toPx()) / (count - 1)
        for (place in 0 until count) {
            val corner = Offset(0.5.dp.toPx() + shift.toPx() * place, 0.5.dp.toPx() + down * place)
            if (place < taken) drawRect(RetroAccent.copy(alpha = 0.6f), corner, frame)
            drawRect(if (place <= taken) RetroAccent else Color.White.copy(alpha = 0.6f), corner, frame, style = Stroke(1.2.dp.toPx()))
        }
    }
}
