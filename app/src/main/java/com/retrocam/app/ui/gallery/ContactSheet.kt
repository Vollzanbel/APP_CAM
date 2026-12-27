package com.retrocam.app.ui.gallery

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.retrocam.app.ui.AppIcon
import com.retrocam.app.ui.LineIcon
import com.retrocam.app.ui.kit.Corners
import com.retrocam.app.ui.kit.EngravedText
import com.retrocam.app.ui.kit.engraved
import com.retrocam.app.ui.kit.pushKey
import com.retrocam.app.ui.kit.rememberHeavyFling
import com.retrocam.app.ui.theme.Engraving
import com.retrocam.app.ui.theme.RetroAccent
import com.retrocam.app.ui.theme.RetroDarkBackground
import com.retrocam.app.ui.theme.RetroTextSecondary
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** Strips of film side by side. */
@Composable
fun ContactSheet(state: LazyGridState, modifier: Modifier = Modifier, content: LazyGridScope.() -> Unit) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 116.dp),
        state = state,
        flingBehavior = rememberHeavyFling(),
        verticalArrangement = Arrangement.spacedBy(7.dp),
        contentPadding = PaddingValues(top = 10.dp, bottom = 18.dp),
        modifier = modifier.fillMaxSize(),
        content = content,
    )
}

/** What is exposed along the edge of a film next to a picture: its [number] and the name of the film. */
data class FilmEdge(val number: String, val film: String)

/**
 * One frame of a contact sheet: perforation above and below, the picture in between, and the edge print.
 * Neighbours join up to a strip. The photo looked at last is circled with a grease pencil.
 */
@Composable
fun GalleryTile(
    photo: ImageBitmap?,
    failed: Boolean,
    label: String,
    edge: FilmEdge,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    circled: Boolean = false,
    /** How long the video lasts, such as "0:12"; null for a photo. */
    length: String? = null,
) {
    val body = RetroDarkBackground
    val accent = RetroAccent
    Column(
        modifier = modifier
            .fillMaxWidth()
            .drawBehind {
                drawRect(FilmBase)
                drawPerforation(body)
            }
            .pushKey(depth = 0.03f, onClick = onClick)
            .semantics { contentDescription = if (length == null) label else "Video $length, $label" }
            .padding(top = PerforationHeight),
    ) {
        Box(
            modifier = Modifier
                .padding(horizontal = 4.dp)
                .fillMaxWidth()
                .aspectRatio(1f)
                .drawWithContent {
                    drawContent()
                    if (circled) drawGreasePencil(accent)
                },
            contentAlignment = Alignment.Center,
        ) {
            if (photo != null) {
                Image(bitmap = photo, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            } else {
                Box(Modifier.fillMaxSize().background(Color(0xFF1D1712)), contentAlignment = Alignment.Center) {
                    if (failed) Text(text = "Gagal memuat", style = MaterialTheme.typography.labelMedium, color = RetroTextSecondary)
                }
            }
            if (length != null) LengthMark(length, Modifier.align(Alignment.BottomEnd).padding(5.dp))
        }
        Row(
            modifier = Modifier.fillMaxWidth().height(PerforationHeight + EdgePrintHeight).padding(start = 5.dp, end = 5.dp, top = 3.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            EngravedText(edge.number, color = EdgePrint, style = Engraving.label)
            Text(
                text = engraved(edge.film.uppercase(), Engraving.label),
                style = Engraving.label,
                color = EdgePrint.copy(alpha = 0.72f),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip,
                modifier = Modifier.weight(1f).clearAndSetSemantics { },
            )
        }
    }
}

/** Tells a video from a photo. */
@Composable
private fun LengthMark(length: String, modifier: Modifier) {
    Row(
        modifier = modifier.clip(Corners.key).background(Color.Black.copy(alpha = 0.62f)).clearAndSetSemantics { }.padding(horizontal = 6.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LineIcon(icon = AppIcon.PLAY, tint = RetroAccent, modifier = Modifier.size(9.dp))
        Text(text = length, style = Engraving.digits.copy(fontSize = 11.sp, lineHeight = 12.sp), color = Color.White, maxLines = 1, softWrap = false)
    }
}

private fun DrawScope.drawPerforation(hole: Color) {
    val pitch = 11.dp.toPx()
    val holeSize = Size(6.5.dp.toPx(), 5.dp.toPx())
    val corner = CornerRadius(1.6.dp.toPx())
    val count = (size.width / pitch).roundToInt().coerceAtLeast(1)
    val step = size.width / count
    val above = (PerforationHeight.toPx() - holeSize.height) / 2f
    for (index in 0 until count) {
        val x = step * (index + 0.5f) - holeSize.width / 2f
        drawRoundRect(hole, Offset(x, above), holeSize, corner)
        drawRoundRect(hole, Offset(x, size.height - above - holeSize.height), holeSize, corner)
    }
}

/** A quick loop drawn by hand: it does not close, and its line gets thinner and thicker. */
private fun DrawScope.drawGreasePencil(color: Color) {
    val points = 46
    var before: Offset? = null
    for (index in 0..points) {
        val part = index / points.toFloat()
        val angle = (-1.9f + part * 6.75f)
        val wobble = 1f + 0.035f * sin(part * 9.5f) - 0.05f * part
        val at = Offset(
            center.x + cos(angle) * size.width * 0.445f * wobble,
            center.y + sin(angle) * size.height * 0.415f * (2f - wobble),
        )
        before?.let { drawLine(color.copy(alpha = 0.9f), it, at, strokeWidth = (2.4f + 1.1f * sin(part * 7f)).dp.toPx(), cap = StrokeCap.Round) }
        before = at
    }
}

private val PerforationHeight = 11.dp
private val EdgePrintHeight = 15.dp
private val FilmBase = Color(0xFF1D1A17)
private val EdgePrint = Color(0xFFDDD6C8)
