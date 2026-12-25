package com.retrocam.app.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.retrocam.app.assistant.LiveReading
import com.retrocam.app.ui.kit.EngravedText
import com.retrocam.app.ui.theme.Engraving
import com.retrocam.app.ui.theme.RetroAccent
import com.retrocam.app.ui.theme.RetroTextPrimary

/** The AI mode over the camera picture: what the assistant sees right now, before anything is judged. */
@Composable
fun AiFinder(reading: LiveReading?, failed: Boolean, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier = modifier) {
        // A flat picture leaves less room for words.
        val lines = if (maxHeight < 220.dp) 1 else if (maxHeight < 320.dp) 2 else MAX_WORDS
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            FinderCorners(Modifier.weight(1f).fillMaxWidth().padding(14.dp))
            // Like the data strip in the finder of a camera, along the whole lower edge.
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.64f))
                    .padding(start = 16.dp, end = 16.dp, top = 11.dp, bottom = 13.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                // The words fade when they change; the numbers just count along.
                val things = reading?.things.orEmpty().take(lines)
                Crossfade(targetState = things.map { it.word }, animationSpec = tween(260), label = "things") { words ->
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        words.forEachIndexed { index, word ->
                            ThingBar(word = word, percent = things.firstOrNull { it.word == word }?.percent, first = index == 0, ink = Color.White)
                        }
                    }
                }
                val kind = reading?.subjects?.firstOrNull()?.subject?.name
                Text(
                    text = when {
                        failed -> "Pengenalan tidak berjalan di HP ini. Tombol AI tetap memberi saran dari cahaya dan warna."
                        reading == null -> "Melihat isi gambar..."
                        kind == null -> "Belum ada yang jelas. Coba mendekat atau cari cahaya."
                        else -> "$kind. Tekan tombol AI untuk saran gaya."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.86f),
                )
            }
        }
    }
}

/** One recognised thing: its name, how sure the assistant is, and the same as a line. The [first] one is the largest. */
@Composable
fun ThingBar(word: String, percent: Int?, first: Boolean, modifier: Modifier = Modifier, ink: Color = RetroTextPrimary) {
    val accent = RetroAccent
    val filled by animateFloatAsState(((percent ?: 0) / 100f).coerceIn(0f, 1f), spring(dampingRatio = 1f, stiffness = 160f), label = "sure")
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = word.replaceFirstChar(Char::uppercase),
                style = if (first) MaterialTheme.typography.titleMedium else MaterialTheme.typography.labelLarge,
                color = if (first) ink else ink.copy(alpha = 0.78f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (percent != null) {
                EngravedText("$percent%", color = if (first) accent else ink.copy(alpha = 0.78f), style = if (first) Engraving.markLarge.copy(fontSize = 24.sp) else Engraving.mark)
            }
        }
        Canvas(Modifier.fillMaxWidth().height(if (first) 3.dp else 2.dp)) {
            drawRect(ink.copy(alpha = 0.18f))
            drawRect(if (first) accent else ink.copy(alpha = 0.6f), size = Size(size.width * filled, size.height))
        }
    }
}

/** Four corners that breathe slowly, as a sign that the picture is being read. */
@Composable
private fun FinderCorners(modifier: Modifier) {
    val breath by rememberInfiniteTransition(label = "finder").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1_600, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "breath",
    )
    val accent = RetroAccent
    Canvas(modifier = modifier) {
        val inset = breath * 6.dp.toPx()
        val arm = 24.dp.toPx()
        val width = 2.dp.toPx()
        val color = accent.copy(alpha = 0.55f + 0.4f * breath)
        for ((x, dx) in listOf(inset to arm, size.width - inset to -arm)) {
            for ((y, dy) in listOf(inset to arm, size.height - inset to -arm)) {
                drawLine(color, Offset(x - width / 2f * (if (dx > 0) 1 else -1), y), Offset(x + dx, y), strokeWidth = width)
                drawLine(color, Offset(x, y), Offset(x, y + dy), strokeWidth = width)
            }
        }
    }
}

private const val MAX_WORDS = 3
