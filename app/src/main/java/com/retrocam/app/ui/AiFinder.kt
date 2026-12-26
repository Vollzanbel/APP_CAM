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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.retrocam.app.assistant.LiveReading
import com.retrocam.app.assistant.PictureReading
import com.retrocam.app.ui.theme.RetroAccent

/**
 * The AI mode over the camera picture: what the assistant sees right now, before anything is judged. [asking] is
 * true from the moment the user points at something until the answer is there.
 */
@Composable
fun AiFinder(reading: LiveReading?, failed: Boolean, asking: Boolean, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier = modifier) {
        // A flat picture leaves less room for words.
        val roomy = maxHeight >= 320.dp
        val spot = reading?.spot
        val shown = spot ?: reading?.picture
        // Where the recognition is only guessing, a frame would claim too much; what the user touched always gets one.
        val main = shown?.main?.takeIf { spot != null || it.thing.confidence >= FRAMED }
        var strip by remember { mutableIntStateOf(0) }
        val floor = (1f - strip.toFloat() / constraints.maxHeight).coerceIn(0.2f, 1f)
        if (main != null) SeenFrame(main.part, main.thing, color = if (spot != null) RetroAccent else Color.White, modifier = Modifier.fillMaxSize(), floor = floor)
        Column(Modifier.fillMaxSize()) {
            if (main == null) FinderCorners(Modifier.weight(1f).fillMaxWidth().padding(14.dp)) else Spacer(Modifier.weight(1f))
            // Like the data strip in the finder of a camera, along the whole lower edge.
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .onSizeChanged { strip = it.height }
                    .background(Color.Black.copy(alpha = 0.64f))
                    .padding(start = 16.dp, end = 16.dp, top = 11.dp, bottom = 13.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                if (shown != null) {
                    // The word fades when it changes; the number just counts along.
                    Crossfade(targetState = shown.headline.word, animationSpec = tween(260), label = "headline") { word ->
                        ThingBar(shown.headline.takeIf { it.word == word } ?: shown.headline.copy(word = word), first = true, ink = Color.White)
                    }
                    val line = shown.furtherWords()
                    if (line != null && roomy) {
                        Text(text = line, style = MaterialTheme.typography.labelLarge, color = Color.White.copy(alpha = 0.82f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    if (roomy && spot == null && shown.isKnown && shown.areas.isNotEmpty()) AreaScale(shown.areas.take(MOST_AREAS), ink = Color.White)
                }
                Text(text = finderHint(reading, failed, asking), style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.86f))
            }
        }
    }
}

/** What else is there, or what an unknown thing could be. */
private fun PictureReading.furtherWords(): String? = when {
    things.size > 1 -> things.drop(1).take(3).inOneLine()
    things.isEmpty() && maybe.isNotEmpty() -> "Mungkin ${maybe.inOneLine()}"
    else -> null
}

/** What to do next, in one sentence. */
fun finderHint(reading: LiveReading?, failed: Boolean, asking: Boolean): String = when {
    failed -> "Pengenalan tidak berjalan di HP ini. Tombol AI tetap memberi saran dari cahaya dan warna."
    reading == null -> "Menyiapkan pengenalan..."
    asking -> "Melihat bagian itu lebih dekat..."
    reading.spot != null -> "Bagian yang Anda sentuh. Sentuh lagi untuk seluruh gambar."
    !reading.picture.isKnown -> "Belum dikenal. Mendekat, cari cahaya, atau sentuh bendanya."
    else -> {
        val kind = reading.picture.groups.firstOrNull()?.group?.name?.takeIf { it != reading.picture.headline.word }
        (if (kind == null) "" else "$kind. ") + "Tekan tombol AI untuk saran gaya, sentuh benda untuk bertanya."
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

private const val MOST_AREAS = 5
private const val FRAMED = 0.35f
