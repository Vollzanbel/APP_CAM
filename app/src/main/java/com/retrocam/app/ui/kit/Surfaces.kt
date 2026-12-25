package com.retrocam.app.ui.kit

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import com.retrocam.app.ui.theme.Engraving
import com.retrocam.app.ui.theme.Finish
import com.retrocam.app.ui.theme.RetroTextSecondary
import kotlin.random.Random

/** Corners as they come off a milling machine; nothing in the app is rounder than this except real wheels. */
object Corners {
    val key = RoundedCornerShape(5.dp)
    val picture = RoundedCornerShape(3.dp)
    val sheet = RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp)
}

/** The painted metal all screens lie on: the finish with the fine grain of baked paint. */
fun Modifier.bodyPaint(): Modifier = drawBehind {
    drawRect(Finish.current.body)
    if (!com.retrocam.app.Off.has("grain")) drawRect(grain)
}

/** A part screwed onto the body: lit along its upper edge, in shadow along its lower one. */
@Composable
fun Modifier.plate(shape: Shape = Corners.key, color: Color = Finish.current.plate): Modifier = this
    .clip(shape)
    .background(color)
    .drawWithContent {
        drawContent()
        val width = 1.dp.toPx()
        drawLine(Color.White.copy(alpha = 0.07f), Offset(0f, width / 2f), Offset(size.width, width / 2f), width)
        drawLine(Color.Black.copy(alpha = 0.45f), Offset(0f, size.height - width / 2f), Offset(size.width, size.height - width / 2f), width)
    }

@Composable
fun Hairline(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(1.dp).background(Finish.current.line))
}

/** Words cut into the body, always in capitals. Screen readers get the text as it was written. */
@Composable
fun EngravedLabel(text: String, modifier: Modifier = Modifier, color: Color = RetroTextSecondary, style: TextStyle = Engraving.label) {
    Text(
        text = engraved(text.uppercase(), style),
        style = style,
        color = color,
        maxLines = 1,
        softWrap = false,
        modifier = modifier.clearAndSetSemantics { this.text = AnnotatedString(text) },
    )
}

/** Numbers and short words in the lettering of a lens. */
@Composable
fun EngravedText(text: String, modifier: Modifier = Modifier, color: Color = Finish.current.ink, style: TextStyle = Engraving.mark) {
    Text(
        text = engraved(text, style),
        style = style,
        color = color,
        maxLines = 1,
        softWrap = false,
        modifier = modifier.clearAndSetSemantics { this.text = AnnotatedString(text) },
    )
}

private const val GRAIN_SIZE = 128

/** Light and dark specks, hardly visible; without them large dark areas look like a hole in the screen. */
private val grain: ShaderBrush by lazy {
    val tile = ImageBitmap(GRAIN_SIZE, GRAIN_SIZE)
    val canvas = Canvas(tile)
    val random = Random(11)
    for ((color, count) in listOf(
        Color.White.copy(alpha = 0.020f) to 3_800,
        Color.White.copy(alpha = 0.036f) to 1_500,
        Color.Black.copy(alpha = 0.16f) to 3_600,
    )) {
        val points = List(count) { Offset(random.nextInt(GRAIN_SIZE) + 0.5f, random.nextInt(GRAIN_SIZE) + 0.5f) }
        canvas.drawPoints(PointMode.Points, points, Paint().apply { this.color = color; strokeWidth = 1f })
    }
    ShaderBrush(ImageShader(tile, TileMode.Repeated, TileMode.Repeated))
}
