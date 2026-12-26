package com.retrocam.app.ui.film

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.clickable
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.retrocam.app.ui.AppIcon
import com.retrocam.app.ui.LineIcon
import com.retrocam.app.ui.kit.Corners
import com.retrocam.app.ui.kit.RoundKey
import com.retrocam.app.ui.theme.Engraving
import com.retrocam.app.ui.theme.Finish
import com.retrocam.app.ui.theme.RetroAccent
import com.retrocam.app.video.VideoWords

/**
 * What lies over a video in the viewer: a key in the middle while nothing moves, and a line on which it can be wound.
 * Times are microseconds.
 */
@Composable
fun ClipFace(playing: Boolean, place: Long, length: Long, onToggle: () -> Unit, onPlace: (Long) -> Unit, modifier: Modifier = Modifier) {
    val wind by rememberUpdatedState(onPlace)
    val accent = RetroAccent
    Box(modifier.fillMaxSize()) {
        Box(
            Modifier
                .fillMaxSize()
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onToggle),
        )
        if (!playing) {
            RoundKey(description = "Putar video", onClick = onToggle, modifier = Modifier.align(Alignment.Center), size = 68.dp) {
                LineIcon(icon = AppIcon.PLAY, tint = Finish.current.ringInk, modifier = Modifier.size(26.dp))
            }
        }
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(12.dp)
                .fillMaxWidth()
                .clip(Corners.key)
                .background(Color.Black.copy(alpha = 0.55f))
                .height(40.dp)
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ClipTime(place)
            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp)
                    .semantics { contentDescription = "Garis waktu video, ${VideoWords.clock(place * 1_000L)} dari ${VideoWords.clock(length * 1_000L)}" }
                    .pointerInput(length) {
                        fun move(x: Float) = wind((x / size.width.coerceAtLeast(1) * length).toLong().coerceIn(0L, length))
                        awaitEachGesture {
                            val down = awaitFirstDown()
                            // Without this the finger would turn the page.
                            down.consume()
                            move(down.position.x)
                            horizontalDrag(down.id) {
                                it.consume()
                                move(it.position.x)
                            }
                        }
                    },
            ) {
                val done = size.width * (place / length.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
                val y = size.height / 2f
                drawLine(Color.White.copy(alpha = 0.35f), Offset(0f, y), Offset(size.width, y), strokeWidth = 2.dp.toPx())
                drawLine(accent, Offset(0f, y), Offset(done, y), strokeWidth = 2.dp.toPx())
                drawLine(accent, Offset(done, y - 7.dp.toPx()), Offset(done, y + 7.dp.toPx()), strokeWidth = 3.dp.toPx())
            }
            ClipTime(length)
        }
    }
}

@Composable
private fun ClipTime(time: Long) = Text(
    text = VideoWords.clock(time * 1_000L),
    style = Engraving.digits.copy(fontSize = 12.sp, lineHeight = 14.sp),
    color = Color.White.copy(alpha = 0.9f),
    textAlign = TextAlign.Center,
    maxLines = 1,
    softWrap = false,
    modifier = Modifier.width(50.dp),
)
