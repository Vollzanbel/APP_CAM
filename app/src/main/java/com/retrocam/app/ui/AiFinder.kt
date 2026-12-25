package com.retrocam.app.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.retrocam.app.assistant.LiveReading
import com.retrocam.app.ui.theme.RetroAmber

/** The AI mode over the camera picture: what the assistant sees right now, before anything is judged. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiFinder(reading: LiveReading?, failed: Boolean, modifier: Modifier = Modifier) {
    Box(modifier = modifier) {
        FinderCorners(Modifier.fillMaxSize().padding(14.dp))
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 34.dp, vertical = 54.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // The words fade when they change; the numbers just count along.
            val things = reading?.things.orEmpty().take(MAX_WORDS)
            Crossfade(targetState = things.map { it.word }, animationSpec = tween(260), label = "things") { words ->
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    for (word in words) {
                        val percent = things.firstOrNull { it.word == word }?.percent
                        ViewfinderChip(text = if (percent == null) word else "$word $percent%", active = word == words.first())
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
                color = Color.White,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.Black.copy(alpha = 0.6f))
                    .padding(horizontal = 12.dp, vertical = 7.dp),
            )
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
    Canvas(modifier = modifier) {
        val inset = breath * 6.dp.toPx()
        val arm = 26.dp.toPx()
        val color = RetroAmber.copy(alpha = 0.55f + 0.4f * breath)
        for ((x, dx) in listOf(inset to arm, size.width - inset to -arm)) {
            for ((y, dy) in listOf(inset to arm, size.height - inset to -arm)) {
                drawLine(color, Offset(x, y), Offset(x + dx, y), strokeWidth = 2.5.dp.toPx(), cap = StrokeCap.Round)
                drawLine(color, Offset(x, y), Offset(x, y + dy), strokeWidth = 2.5.dp.toPx(), cap = StrokeCap.Round)
            }
        }
    }
}

private const val MAX_WORDS = 3
