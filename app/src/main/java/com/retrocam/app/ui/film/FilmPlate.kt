package com.retrocam.app.ui.film

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.retrocam.app.ui.kit.Corners
import com.retrocam.app.ui.kit.EngravedText
import com.retrocam.app.ui.theme.Engraving
import com.retrocam.app.ui.theme.RetroAccent
import com.retrocam.app.video.SoundShaper
import com.retrocam.app.video.VideoSpeeds
import com.retrocam.app.video.VideoWords

/** What the recorder is doing. */
enum class FilmStage(val label: String) {
    READY("Siap merekam"),
    STARTING("Memulai rekaman"),
    RUNNING("Merekam"),
    PAUSED("Rekaman dijeda"),
    SAVING("Menyimpan video"),
    ;

    val isRecording: Boolean get() = this == RUNNING || this == PAUSED
}

/**
 * The counter of a camcorder on the lower edge of the picture: whether it runs, for how long, how loud it is, and how
 * much more fits onto the phone.
 */
@Composable
fun FilmPlate(
    stage: FilmStage,
    length: Long,
    /** The loudest sound of the last moment from 0 to 1; null without sound. */
    level: Float?,
    /** How long the free room lasts; null when nobody needs to care. */
    room: String?,
    speed: Float,
    modifier: Modifier = Modifier,
) {
    val time = VideoWords.clock(length)
    // Before and after the recording there is something more important than the free room.
    val waits = stage == FilmStage.STARTING || stage == FilmStage.SAVING
    val note = if (waits) stage.label else room?.let { "sisa $it" }
    BoxWithConstraints(modifier) {
        val plenty = maxWidth >= (if (level == null) 170.dp else 236.dp) + (if (speed == 1f) 0.dp else 70.dp)
        Plate(stage, time, lit = stage != FilmStage.RUNNING || length / HALF_SECOND % 2 == 0L, level, note, note.takeIf { plenty || waits }, speed)
    }
}

@Composable
private fun Plate(stage: FilmStage, time: String, lit: Boolean, level: Float?, note: String?, shownNote: String?, speed: Float) {
    Row(
        modifier = Modifier
            .clip(Corners.key)
            .background(Color.Black.copy(alpha = 0.6f))
            .clearAndSetSemantics { contentDescription = listOfNotNull(stage.label, time, note.takeIf { it != stage.label }).joinToString(", ") }
            .padding(horizontal = 10.dp)
            .height(30.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        // Every other half second of the video the lamp is dark.
        StageLamp(stage, lit)
        Text(
            text = time,
            style = Engraving.digits.copy(fontSize = 16.sp, lineHeight = 18.sp),
            color = if (stage.isRecording) RetroAccent else Color.White.copy(alpha = 0.85f),
            maxLines = 1,
            softWrap = false,
        )
        if (speed != 1f) EngravedText(VideoSpeeds.label(speed), color = Color.White)
        if (level != null) LoudnessScale(level)
        if (shownNote != null) Text(text = shownNote, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.8f), maxLines = 1, softWrap = false)
    }
}

@Composable
private fun StageLamp(stage: FilmStage, lit: Boolean) = Canvas(Modifier.size(10.dp)) {
    val accent = RetroAccent
    when (stage) {
        FilmStage.PAUSED -> for (x in listOf(0.18f, 0.60f)) drawRect(accent, Offset(size.width * x, 0f), Size(size.width * 0.24f, size.height))
        FilmStage.RUNNING -> drawCircle(accent.copy(alpha = if (lit) 1f else 0.25f))
        else -> drawCircle(Color.White.copy(alpha = 0.75f), radius = size.minDimension / 2f - 0.8.dp.toPx(), style = Stroke(1.6.dp.toPx()))
    }
}

/** Twelve small bars for the loudness; the last two light up red, because from there on the sound gets rough. */
@Composable
private fun LoudnessScale(level: Float) {
    val loud by animateFloatAsState((1f - SoundShaper.decibels(level) / SoundShaper.QUIETEST).coerceIn(0f, 1f), tween(90), label = "level")
    Canvas(Modifier.size(58.dp, 10.dp)) {
        val step = size.width / BARS
        for (bar in 0 until BARS) {
            val lit = loud * BARS > bar + 0.2f
            val color = if (bar >= BARS - TOO_LOUD) RetroAccent else Color.White
            drawRect(color.copy(alpha = if (lit) 1f else 0.22f), Offset(bar * step, 0f), Size(step * 0.62f, size.height))
        }
    }
}

private const val HALF_SECOND = 500_000_000L
private const val BARS = 12
private const val TOO_LOUD = 2
