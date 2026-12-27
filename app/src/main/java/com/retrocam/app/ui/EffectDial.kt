package com.retrocam.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.retrocam.app.recipe.LookPart
import com.retrocam.app.recipe.LookStrength
import com.retrocam.app.ui.kit.Corners
import com.retrocam.app.ui.kit.EngravedLabel
import com.retrocam.app.ui.kit.EngravedText
import com.retrocam.app.ui.kit.Feel
import com.retrocam.app.ui.kit.LocalTouch
import com.retrocam.app.ui.kit.RingEvents
import com.retrocam.app.ui.kit.RingState
import com.retrocam.app.ui.kit.RingTrack
import com.retrocam.app.ui.kit.RingWeight
import com.retrocam.app.ui.kit.engraved
import com.retrocam.app.ui.kit.pushKey
import com.retrocam.app.ui.theme.Engraving
import com.retrocam.app.ui.theme.RetroAccent
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/**
 * A ring lying on the picture right after something new was chosen: turning it sets how strongly the look
 * is used. Its middle stays open, so the change can be seen at once.
 */
@Composable
fun EffectDial(
    strength: LookStrength,
    onStrength: (LookStrength) -> Unit,
    modifier: Modifier = Modifier,
    /** True while a finger is on it; the caller then keeps it on the screen. */
    onHeld: (Boolean) -> Unit = {},
) {
    var part by remember { mutableStateOf(LookPart.ALL) }
    val arriving = remember { Animatable(0.9f) }
    LaunchedEffect(arriving) { arriving.animateTo(1f, spring(dampingRatio = 0.7f, stiffness = 300f)) }
    BoxWithConstraints(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val across = minOf(212.dp, maxWidth * 0.66f, maxHeight - 64.dp)
        if (across < 96.dp) return@BoxWithConstraints
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.graphicsLayer {
                scaleX = arriving.value
                scaleY = arriving.value
            },
        ) {
            StrengthRing(part, strength, onStrength, onHeld, across)
            val field = ((this@BoxWithConstraints.maxWidth - 24.dp) / LookPart.entries.size).coerceIn(50.dp, 68.dp)
            Row(
                modifier = Modifier
                    .clip(Corners.key)
                    .background(Color.Black.copy(alpha = 0.52f)),
            ) {
                for (choice in LookPart.entries) {
                    val chosen = choice == part
                    Column(
                        modifier = Modifier
                            .width(field)
                            .height(42.dp)
                            .underlined(chosen, inset = 9.dp)
                            .pushKey(label = "Atur kekuatan ${choice.label}") {
                                part = choice
                                onHeld(false)
                            },
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        EngravedLabel(
                            choice.label,
                            color = Color.White.copy(alpha = if (chosen) 1f else 0.68f),
                            style = if (field < 60.dp) Engraving.label.copy(fontSize = 8.sp, letterSpacing = 0.sp) else Engraving.label,
                        )
                        EngravedText("${strength.percent(choice)}", color = Color.White.copy(alpha = if (chosen) 1f else 0.8f), style = Engraving.mark)
                    }
                }
            }
        }
    }
}

@Composable
private fun StrengthRing(part: LookPart, strength: LookStrength, onStrength: (LookStrength) -> Unit, onHeld: (Boolean) -> Unit, across: Dp) {
    val touch = LocalTouch.current
    val scope = rememberCoroutineScope()
    val now by rememberUpdatedState(strength)
    val change by rememberUpdatedState(onStrength)
    val held by rememberUpdatedState(onHeld)
    val turnedPart by rememberUpdatedState(part)
    val track = remember { RingTrack(range = 0f..LAST) }
    val state = remember { RingState(strength.of(part) * 100f / STEP) }
    val events = remember(state, track) {
        object : RingEvents {
            private var sent = Float.NaN
            override fun onMove(place: Float) {
                val next = place.roundToInt().toFloat()
                if (next == sent) return
                sent = next
                change(now.with(turnedPart, next * STEP / 100f))
            }

            override fun onLine(line: Int, speed: Float) = touch.feel(if (line % 5 == 0) Feel.NOTCH else Feel.TICK, (0.55f + speed * 0.012f).coerceAtMost(1f))
            override fun onLand(place: Float, distance: Float) {
                if (distance > 2f) touch.feel(Feel.LAND, 0.45f)
            }

            override fun onEnd() = touch.feel(Feel.STOP)
        }
    }
    val target = strength.of(part) * 100f / STEP
    LaunchedEffect(part, target) { if (!state.turning && state.position != target) state.glideTo(target, track, RingWeight.FINE) }

    val measurer = rememberTextMeasurer(cacheSize = 16)
    val percent = strength.percent(part)
    Box(
        modifier = Modifier
            .size(across)
            .semantics {
                contentDescription = "Kekuatan efek ${part.label}"
                stateDescription = "$percent persen, ${LookStrength.word(percent)}"
                progressBarRangeInfo = ProgressBarRangeInfo(percent.toFloat(), 0f..LookStrength.MAX * 100f)
                setProgress { value -> onStrength(strength.with(part, value / 100f)); true }
            }
            .pointerInput(state, track) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    held(true)
                    state.grab(track, RingWeight.FINE)
                    scope.launch { state.follow(track, RingWeight.FINE, events) }
                    var before = down.position
                    var time = down.uptimeMillis
                    var speed = 0f
                    while (true) {
                        val pointer = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                        if (!pointer.pressed) {
                            // A finger that waited before it left did not push.
                            if (pointer.uptimeMillis - time > 60) speed = 0f
                            break
                        }
                        val turn = turnBetween(before, pointer.position, size.width / 2f)
                        val millis = (pointer.uptimeMillis - time).coerceAtLeast(1L)
                        speed = speed * 0.55f + turn * 1_000f / millis * 0.45f
                        state.pull(turn)
                        before = pointer.position
                        time = pointer.uptimeMillis
                        pointer.consume()
                    }
                    held(false)
                    scope.launch { state.letGo(speed, track, RingWeight.FINE, events) }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.matchParentSize()) {
            drawBand()
            for (step in 0..LAST.toInt()) {
                val labelled = step % 10 == 0
                // More lies to the left of the marker, so turning clockwise adds.
                rotate(-(step - state.shown) * DEGREES) {
                    val top = center.y - size.minDimension / 2f + 4.dp.toPx()
                    val length = (if (labelled) 12.dp else if (step % 5 == 0) 10.dp else 6.dp).toPx()
                    drawLine(Color.White.copy(alpha = if (labelled) 0.95f else 0.6f), Offset(center.x, top), Offset(center.x, top + length), strokeWidth = (if (labelled) 1.8.dp else 1.1.dp).toPx(), cap = StrokeCap.Round)
                    if (labelled) {
                        val text = measurer.measure(engraved("${step * STEP.toInt()}", Engraving.mark), Engraving.mark.copy(fontSize = 11.sp, color = Color.White))
                        drawText(text, topLeft = Offset(center.x - text.size.width / 2f, top + length + 1.dp.toPx()))
                    }
                }
            }
            val width = 2.6.dp.toPx()
            drawRect(RetroAccent, Offset(center.x - width / 2f, center.y - size.minDimension / 2f - 1.dp.toPx()), Size(width, 17.dp.toPx()))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            val letters = ((across - BAND * 2).value * 0.29f).coerceIn(18f, 34f)
            EngravedText("$percent%", color = Color.White, style = Engraving.markLarge.copy(fontSize = letters.sp, lineHeight = (letters + 4f).sp, shadow = glow))
            EngravedLabel(LookStrength.word(percent), color = Color.White, style = Engraving.label.copy(fontSize = 11.sp, shadow = glow))
        }
    }
}

private fun DrawScope.drawBand() {
    val outer = size.minDimension / 2f
    val width = BAND.toPx()
    drawCircle(Color.Black.copy(alpha = 0.46f), radius = outer - width / 2f, style = Stroke(width))
    drawCircle(Color.White.copy(alpha = 0.28f), radius = outer - 0.5.dp.toPx(), style = Stroke(1.dp.toPx()))
    drawCircle(Color.White.copy(alpha = 0.16f), radius = outer - width, style = Stroke(1.dp.toPx()))
}

/** Notches between two places of a finger, around the middle of the ring or, close to it, sideways. */
private fun turnBetween(from: Offset, to: Offset, radius: Float): Float {
    val middle = Offset(radius, radius)
    val a = from - middle
    val b = to - middle
    if (minOf(a.getDistance(), b.getDistance()) < radius * 0.45f) return (to.x - from.x) / radius * (180f / PI.toFloat()) / DEGREES
    var degrees = (atan2(b.y, b.x) - atan2(a.y, a.x)) * 180f / PI.toFloat()
    if (degrees > 180f) degrees -= 360f
    if (degrees < -180f) degrees += 360f
    return degrees / DEGREES
}

/** Per cent of one notch, the last notch, and how far apart two of them are. */
private const val STEP = 5f
private const val LAST = LookStrength.MAX * 100f / STEP
private const val DEGREES = 9f

/** Width of the ring itself. */
private val BAND = 36.dp

private val glow = Shadow(color = Color.Black.copy(alpha = 0.75f), offset = Offset(0f, 1f), blurRadius = 10f)
