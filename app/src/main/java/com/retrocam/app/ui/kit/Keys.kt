package com.retrocam.app.ui.kit

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.retrocam.app.ui.theme.Finish

/** A round metal key; [content] lies on it. */
@Composable
fun RoundKey(
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 52.dp,
    enabled: Boolean = true,
    content: @Composable BoxScope.() -> Unit,
) {
    val finish = Finish.current
    Box(
        modifier = modifier
            .size(size)
            .pushKey(enabled = enabled, onClick = onClick)
            .semantics { contentDescription = description }
            .drawBehind {
                val radius = this.size.minDimension / 2f
                drawCircle(Color.Black.copy(alpha = 0.5f), radius, center + Offset(0f, 1.5.dp.toPx()))
                drawCircle(Brush.verticalGradient(listOf(finish.ringLight, finish.ringMiddle, finish.ringDark)), radius)
                drawCircle(Brush.verticalGradient(listOf(finish.ringMiddle, mix(finish.ringMiddle, finish.ringDark, 0.5f))), radius - 1.6.dp.toPx())
            }
            .alpha(if (enabled) 1f else 0.4f),
        contentAlignment = Alignment.Center,
        content = content,
    )
}

/** How loud a key speaks. */
enum class KeyTone { MAIN, PLAIN, QUIET }

/** A flat key with words on it. */
@Composable
fun TextKey(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tone: KeyTone = KeyTone.PLAIN,
    enabled: Boolean = true,
    icon: (@Composable (Color) -> Unit)? = null,
) {
    val finish = Finish.current
    val ink = when (tone) {
        KeyTone.MAIN -> finish.onAccent
        KeyTone.PLAIN -> finish.ink
        KeyTone.QUIET -> finish.inkSoft
    }
    Row(
        modifier = modifier
            .pushKey(enabled = enabled, depth = 0.03f, onClick = onClick)
            .drawBehind {
                if (tone == KeyTone.QUIET) return@drawBehind
                val face = if (tone == KeyTone.MAIN) finish.accentFace else finish.plateHigh
                val corner = CornerRadius(5.dp.toPx())
                drawRoundRect(Color.Black.copy(alpha = 0.55f), Offset(0f, 2.dp.toPx()), size, corner)
                drawRoundRect(Brush.verticalGradient(listOf(mix(face, Color.White, 0.10f), face, mix(face, Color.Black, 0.10f))), Offset.Zero, size, corner)
                drawRoundRect(Color.White.copy(alpha = 0.10f), Offset(0.5f, 0.5f), Size(size.width - 1f, size.height - 1f), corner, style = Stroke(1f))
            }
            .alpha(if (enabled) 1f else 0.4f)
            .heightIn(min = 46.dp)
            .padding(horizontal = if (tone == KeyTone.QUIET) 12.dp else 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp, Alignment.CenterHorizontally),
    ) {
        icon?.invoke(ink)
        Text(text = text, style = MaterialTheme.typography.titleSmall, color = ink, maxLines = 1)
    }
}

/** A lever in a slot: pushed to the right it uncovers the accent color, like the switch of a camera. */
@Composable
fun LeverSwitch(on: Boolean, description: String, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val finish = Finish.current
    val touch = LocalTouch.current
    val place by animateFloatAsState(if (on) 1f else 0f, spring(dampingRatio = 0.72f, stiffness = 520f), label = "lever")
    val source = remember { MutableInteractionSource() }
    val push = pushOf(source, feelRelease = false)
    Box(
        modifier = modifier
            .size(width = 52.dp, height = 28.dp)
            .clickable(interactionSource = source, indication = null, enabled = enabled, role = Role.Switch) {
                touch.feel(Feel.SWITCH)
                onChange(!on)
            }
            .semantics { contentDescription = description }
            .alpha(if (enabled) 1f else 0.4f)
            .drawBehind { drawLever(finish, place, push.value) },
    )
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawLever(finish: Finish, place: Float, push: Float) {
    val corner = CornerRadius(4.dp.toPx())
    drawRoundRect(mix(finish.body, Color.Black, 0.5f), Offset.Zero, size, corner)
    drawRoundRect(finish.line, Offset.Zero, size, corner, style = Stroke(1.dp.toPx()))
    val gap = 3.dp.toPx()
    val width = size.width * 0.52f
    val x = gap + (size.width - width - 2 * gap) * place
    if (place > 0.02f) drawRoundRect(finish.accent, Offset(gap, gap), Size(x + width / 2f - gap, size.height - 2 * gap), CornerRadius(2.5.dp.toPx()))
    val top = gap + 0.6.dp.toPx() * push
    val area = Size(width, size.height - 2 * gap)
    drawRoundRect(Brush.verticalGradient(listOf(mix(finish.ringLight, Color.White, 0.12f), finish.ringMiddle, finish.ringDark), startY = top, endY = top + area.height), Offset(x, top), area, CornerRadius(2.5.dp.toPx()))
    for (i in -2..2) {
        val at = x + width / 2f + i * 3.dp.toPx()
        drawLine(Color.Black.copy(alpha = 0.5f), Offset(at, top + 5.dp.toPx()), Offset(at, top + area.height - 5.dp.toPx()), 1.dp.toPx())
        drawLine(Color.White.copy(alpha = 0.14f), Offset(at + 1.dp.toPx(), top + 5.dp.toPx()), Offset(at + 1.dp.toPx(), top + area.height - 5.dp.toPx()), 0.7.dp.toPx())
    }
}
