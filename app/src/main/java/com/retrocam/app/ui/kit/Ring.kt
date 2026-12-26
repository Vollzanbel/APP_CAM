package com.retrocam.app.ui.kit

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.retrocam.app.ui.theme.AppFonts
import com.retrocam.app.ui.theme.Engraving
import com.retrocam.app.ui.theme.Finish
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** One line engraved on a ring at [at] notches; the higher the [rank], the longer the line. */
@Immutable
data class RingMark(val at: Float, val label: String? = null, val rank: Int = 0, val accent: Boolean = false)

private val RING_HEIGHT = 56.dp

/** How much a long name may be squeezed. */
private const val NARROWEST = 0.76f

/**
 * A ring with names, one per notch. [endless] rings have no first and last name. The choice counts when
 * the ring lies still, so passing twenty names on the way does not try out all of them.
 */
@Composable
fun NameRing(
    label: String,
    names: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    step: Dp = 172.dp,
    height: Dp = RING_HEIGHT,
    endless: Boolean = true,
    style: TextStyle = nameStyle,
    /** For names that each show a lettering of their own; replaces [style]. */
    styles: List<TextStyle>? = null,
    /** Without metal the names stand on the body itself, for a ring that must not outshine the main one. */
    metal: Boolean = true,
    /** A tap on the name under the marker. */
    onOpen: (() -> Unit)? = null,
) {
    val measurer = rememberTextMeasurer(cacheSize = 48)
    ChoiceRing(label, names, selected, onSelect, step, height, endless, metal, onOpen, modifier) { face ->
        face.notches(names.size, endless) { place, index ->
            val near = face.near(place.toFloat())
            val color = if (metal) mix(face.finish.ringInkSoft, face.finish.ringInk, near) else mix(face.finish.inkSoft, face.finish.accent, near)
            engrave(measurer, names[index], styles?.get(index) ?: style, face, place.toFloat(), size.height * (if (metal) 0.54f else 0.5f), color, widest = step.toPx() - 14.dp.toPx(), cut = metal)
        }
        if (metal) dots(face)
    }
}

/** A dab of enamel and what it is called. */
@Immutable
data class Swatch(val name: String, val color: Color)

/** A ring with colours; the name of the one under the marker stands below it. */
@Composable
fun SwatchRing(
    label: String,
    swatches: List<Swatch>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    step: Dp = 45.dp,
    height: Dp = RING_HEIGHT,
) {
    val measurer = rememberTextMeasurer(cacheSize = 16)
    ChoiceRing(label, remember(swatches) { swatches.map { it.name } }, selected, onSelect, step, height, endless = false, metal = true, onOpen = null, modifier) { face ->
        face.notches(swatches.size, endless = false) { place, index ->
            enamel(face, place.toFloat(), swatches[index].color)
            // Names are longer than the way to the next colour, so only the closest one shows.
            val near = (face.near(place.toFloat()) * 2f - 1f).coerceAtLeast(0f)
            if (near > 0f) engrave(measurer, swatches[index].name, swatchStyle, face, place.toFloat(), size.height * 0.745f, face.finish.ringInk.copy(alpha = near), widest = Float.MAX_VALUE)
        }
    }
}

/** Paint poured into a hollow of the ring: its upper edge lies in shadow, the lower one catches the light. */
private fun DrawScope.enamel(face: RingFace, at: Float, color: Color) {
    val angle = face.angle(at)
    if (abs(angle) > RingMath.EDGE) return
    val area = Size(31.dp.toPx() * RingMath.squeeze(angle), size.height * 0.35f)
    val corner = Offset(face.x(angle) - area.width / 2f, size.height * 0.36f - area.height / 2f)
    val round = CornerRadius(3.dp.toPx())
    val edge = 1.dp.toPx()
    drawRoundRect(Color.Black.copy(alpha = 0.55f), corner - Offset(0f, edge), area, round)
    drawRoundRect(Color.White.copy(alpha = 0.22f), corner + Offset(0f, edge), area, round)
    drawRoundRect(color, corner, area, round)
    drawRoundRect(Brush.verticalGradient(0f to Color.White.copy(alpha = 0.20f), 0.45f to Color.Transparent, startY = corner.y, endY = corner.y + area.height), corner, area, round)
}

/** What all rings with one thing per notch have in common; [engraving] draws the things. */
@Composable
private fun ChoiceRing(
    label: String,
    names: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    step: Dp,
    height: Dp,
    endless: Boolean,
    metal: Boolean,
    onOpen: (() -> Unit)?,
    modifier: Modifier,
    engraving: DrawScope.(RingFace) -> Unit,
) {
    if (names.isEmpty()) return
    val count = names.size
    val track = remember(count, endless) { RingTrack(range = if (endless) null else 0f..(count - 1).toFloat()) }
    val state = remember(count) { RingState(selected.coerceIn(0, count - 1).toFloat()) }
    val touch = LocalTouch.current
    val current by rememberUpdatedState(selected)
    val select by rememberUpdatedState(onSelect)
    val asked = remember(count) { intArrayOf(-1) }
    val events = remember(state, track) {
        object : RingEvents {
            override fun onLine(line: Int, speed: Float) = touch.feel(Feel.NOTCH, (0.55f + speed * 0.05f).coerceAtMost(1f))
            override fun onRest(place: Float) = choose(place)
            override fun onLand(place: Float, distance: Float) {
                if (distance > 0.3f) touch.feel(Feel.LAND, 0.6f)
                choose(place)
            }

            override fun onEnd() = touch.feel(Feel.STOP)

            private fun choose(place: Float) {
                val index = place.roundToInt().mod(count)
                if (index != current) {
                    asked[0] = index
                    select(index)
                }
            }
        }
    }
    LaunchedEffect(selected, count, state.turning) {
        if (state.turning || selected !in 0 until count) return@LaunchedEffect
        // The choice may need a moment, or be refused; then the ring turns back.
        if (state.position.roundToInt().mod(count) == asked[0]) delay(600)
        if (state.position.roundToInt().mod(count) != selected) {
            asked[0] = -1
            val target = if (endless) RingMath.nearestTurn(state.position, selected, count) else selected.toFloat()
            state.glideTo(target, track, RingWeight.HEAVY)
        }
    }

    RingBody(
        state = state,
        track = track,
        weight = RingWeight.HEAVY,
        events = events,
        step = step,
        height = height,
        onTap = { place ->
            val index = place.roundToInt()
            when {
                !endless && index !in 0 until count -> false
                index == state.position.roundToInt() -> onOpen?.let { it(); true } ?: false
                else -> { select(index.mod(count)); true }
            }
        },
        modifier = modifier.semantics {
            contentDescription = label
            stateDescription = names[selected.coerceIn(0, count - 1)]
            progressBarRangeInfo = ProgressBarRangeInfo(selected.toFloat(), 0f..(count - 1).coerceAtLeast(1).toFloat(), (count - 2).coerceAtLeast(0))
            setProgress { value -> onSelect(value.roundToInt().coerceIn(0, count - 1)); true }
        },
        metal = metal,
        engraving = engraving,
    )
}

/** Small raised points between two names, so an empty stretch of the ring still shows how it turns. */
private fun DrawScope.dots(face: RingFace) {
    for (index in ceil(face.first).toInt() - 1..floor(face.last).toInt()) {
        val angle = face.angle(index + 0.5f)
        if (abs(angle) > RingMath.EDGE) continue
        drawCircle(face.finish.ringInkSoft.copy(alpha = 0.55f), 1.4.dp.toPx() * RingMath.squeeze(angle).coerceAtLeast(0.4f), Offset(face.x(angle), size.height * 0.54f))
    }
}

/**
 * A ring with a scale. [position] and the places reported by [onTurn] are in the unit of [marks]; what
 * they mean is up to the caller. The ring rests on [stops], or anywhere when there are none.
 */
@Composable
fun ScaleRing(
    label: String,
    value: String,
    marks: List<RingMark>,
    range: ClosedFloatingPointRange<Float>,
    position: Float,
    onTurn: (Float) -> Unit,
    modifier: Modifier = Modifier,
    /** Places that hold the ring; null makes every mark a notch that it always falls into. */
    stops: FloatArray? = null,
    step: Dp = 10.dp,
    height: Dp = RING_HEIGHT,
    weight: RingWeight = RingWeight.FINE,
    reach: Float = 0.5f,
    /** Somebody else is changing the value all the time; the ring then goes along smoothly and without a sound. */
    live: Boolean = false,
    /** A double tap brings the ring back to its normal place. */
    onReset: (() -> Unit)? = null,
) {
    val touch = LocalTouch.current
    val track = remember(marks, range, stops, reach) {
        RingTrack(
            range = range,
            stops = stops,
            clicks = if (stops == null) null else FloatArray(marks.size) { marks[it].at },
            reach = reach,
        )
    }
    val state = remember(range) { RingState(position) }
    val turn by rememberUpdatedState(onTurn)
    // The place reported last, which must not be reported again while the ring lies still.
    val sent = remember(state) { floatArrayOf(Float.NaN) }
    val events = remember(state, track) {
        object : RingEvents {
            override fun onMove(place: Float) {
                val next = if (track.free) place else place.roundToInt().toFloat()
                if (next != sent[0]) {
                    sent[0] = next
                    turn(next)
                }
            }

            override fun onLine(line: Int, speed: Float) {
                val strong = marks.getOrNull(line)?.let { it.rank > 0 } ?: true
                touch.feel(if (strong) Feel.NOTCH else Feel.TICK, (0.5f + speed * 0.012f).coerceAtMost(1f))
            }

            override fun onLand(place: Float, distance: Float) {
                if (distance > 2.5f) touch.feel(Feel.LAND, 0.45f)
            }

            override fun onEnd() = touch.feel(Feel.STOP)
        }
    }
    LaunchedEffect(position) {
        if (state.turning || abs(state.position - position) <= 0.001f) return@LaunchedEffect
        // A value is often rounded to one that can be read, and the ring then settles on that.
        val rounded = state.position == sent[0] && abs(position - state.position) < 1f
        sent[0] = Float.NaN
        if (live || rounded) {
            state.glideTo(position, track, weight)
        } else {
            // Changed from outside, for example by pinching the picture: the ring goes along and still clicks.
            val before = track.line(state.position)
            state.jumpTo(position)
            if (track.line(position) != before) touch.feel(Feel.TICK, 0.5f)
        }
    }

    val measurer = rememberTextMeasurer(cacheSize = 32)
    RingBody(
        state = state,
        track = track,
        weight = weight,
        events = events,
        step = step,
        height = height,
        onTap = { false },
        onDoubleTap = onReset,
        modifier = modifier.semantics {
            contentDescription = label
            stateDescription = value
            progressBarRangeInfo = ProgressBarRangeInfo(position.coerceIn(range), range)
            setProgress { place -> onTurn(place.coerceIn(range)); true }
        },
    ) { face ->
        val bottom = size.height - 11.dp.toPx()
        for (mark in marks) {
            if (mark.at < face.first || mark.at > face.last) continue
            val angle = face.angle(mark.at)
            val x = face.x(angle)
            val near = (1f - abs(mark.at - state.shown) / 2f).coerceIn(0f, 1f)
            val color = if (mark.accent) face.finish.accent else mix(face.finish.ringInkSoft, face.finish.ringInk, if (mark.rank > 0) 0.75f else near)
            val long = when (mark.rank) { 0 -> 6.dp; 1 -> 10.dp; else -> 13.dp }.toPx()
            drawLine(color, Offset(x, bottom - long), Offset(x, bottom), strokeWidth = (if (mark.rank > 1) 1.8.dp else 1.3.dp).toPx() * RingMath.squeeze(angle).coerceAtLeast(0.45f), cap = StrokeCap.Round)
            if (mark.label != null) engrave(measurer, mark.label, Engraving.mark, face, mark.at, 17.dp.toPx(), color, widest = Float.MAX_VALUE)
        }
    }
}

/** What the drawing of a ring needs to know about its present place. */
private class RingFace(val finish: Finish, private val shown: Float, private val step: Float, private val radius: Float, private val middle: Float) {
    private val half = RingMath.EDGE * radius / step
    val first = shown - half
    val last = shown + half

    fun angle(at: Float): Float = RingMath.angle((at - shown) * step, radius)
    fun x(angle: Float): Float = middle + RingMath.place(angle, radius)

    /** How close a place is to the marker: 1 right below it, 0 from the next notch on. */
    fun near(at: Float): Float = (1f - abs(at - shown)).coerceIn(0f, 1f)

    /** Everything in sight, as its place on the ring and its number; an [endless] ring starts again after the last one. */
    inline fun notches(count: Int, endless: Boolean, draw: (place: Int, index: Int) -> Unit) {
        for (place in ceil(first).toInt()..floor(last).toInt()) if (endless || place in 0 until count) draw(place, place.mod(count))
    }
}

/** The metal itself, its movement, and the marker; [engraving] draws what is cut into it. */
@Composable
private fun RingBody(
    state: RingState,
    track: RingTrack,
    weight: RingWeight,
    events: RingEvents,
    step: Dp,
    height: Dp,
    onTap: (Float) -> Boolean,
    modifier: Modifier = Modifier,
    onDoubleTap: (() -> Unit)? = null,
    metal: Boolean = true,
    engraving: DrawScope.(RingFace) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val finish = Finish.current
    val tap by rememberUpdatedState(onTap)
    val doubleTap by rememberUpdatedState(onDoubleTap)
    Spacer(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clipToBounds()
            .pointerInput(state, step) {
                detectTapGestures(
                    onDoubleTap = if (doubleTap == null) null else { _ -> doubleTap?.invoke() },
                    onTap = { at ->
                        val radius = RingMath.radius(size.width / 2f)
                        val offset = RingMath.offsetAt(at.x - size.width / 2f, radius)
                        tap(state.shown + offset / step.toPx())
                    },
                )
            }
            .turnable(state, track, weight, events, step, scope)
            .drawWithCache {
                val radius = RingMath.radius(size.width / 2f)
                val steel = Brush.verticalGradient(
                    0f to mix(finish.ringLight, Color.White, 0.18f),
                    0.045f to finish.ringLight,
                    0.16f to mix(finish.ringLight, finish.ringMiddle, 0.75f),
                    0.72f to finish.ringMiddle,
                    1f to finish.ringDark,
                )
                val shade = if (metal) Color.Black else finish.body
                val turningAway = Brush.horizontalGradient(
                    0f to shade.copy(alpha = 0.92f),
                    0.07f to shade.copy(alpha = 0.66f),
                    0.22f to shade.copy(alpha = 0.22f),
                    0.38f to shade.copy(alpha = 0f),
                    0.62f to shade.copy(alpha = 0f),
                    0.78f to shade.copy(alpha = 0.22f),
                    0.93f to shade.copy(alpha = 0.66f),
                    1f to shade.copy(alpha = 0.92f),
                )
                val shine = Brush.horizontalGradient(
                    0.18f to Color.Transparent,
                    0.31f to Color.White.copy(alpha = 0.10f),
                    0.44f to Color.Transparent,
                )
                val stepPx = step.toPx()
                val pitch = 4.6.dp.toPx()
                val knurl = 6.5.dp.toPx()
                val lights = ArrayList<Offset>(256)
                val darks = ArrayList<Offset>(256)
                onDrawBehind {
                    val face = RingFace(finish, state.shown, stepPx, radius, size.width / 2f)
                    if (!metal) {
                        engraving(face)
                        drawRect(turningAway)
                        return@onDrawBehind
                    }
                    drawRect(steel)
                    drawGrip(state.shown * stepPx, radius, pitch, knurl, lights, darks, finish)
                    engraving(face)
                    drawRect(shine)
                    drawRect(turningAway)
                    drawMarker(finish)
                }
            },
    )
}

/** Fine ridges along both edges. They travel with the ring, which makes the turning visible anywhere. */
private fun DrawScope.drawGrip(turned: Float, radius: Float, pitch: Float, depth: Float, lights: ArrayList<Offset>, darks: ArrayList<Offset>, finish: Finish) {
    lights.clear()
    darks.clear()
    val reach = RingMath.EDGE * radius
    var offset = -reach - (turned - reach).mod(pitch)
    val bottom = size.height
    val shift = 1.1.dp.toPx()
    while (offset < reach) {
        val angle = RingMath.angle(offset, radius)
        if (abs(angle) <= RingMath.EDGE) {
            val x = size.width / 2f + RingMath.place(angle, radius)
            lights += Offset(x, 1.6.dp.toPx())
            lights += Offset(x, depth)
            lights += Offset(x, bottom - depth)
            lights += Offset(x, bottom - 1.6.dp.toPx())
            val dark = x + shift * RingMath.squeeze(angle)
            darks += Offset(dark, 1.6.dp.toPx())
            darks += Offset(dark, depth)
            darks += Offset(dark, bottom - depth)
            darks += Offset(dark, bottom - 1.6.dp.toPx())
        }
        offset += pitch
    }
    drawPoints(darks, PointMode.Lines, mix(finish.ringDark, Color.Black, 0.55f), strokeWidth = 1.5.dp.toPx())
    drawPoints(lights, PointMode.Lines, mix(finish.ringLight, Color.White, 0.10f).copy(alpha = 0.85f), strokeWidth = 0.9.dp.toPx())
    // The step between the grip and the smooth band.
    drawLine(Color.Black.copy(alpha = 0.45f), Offset(0f, depth + 0.8.dp.toPx()), Offset(size.width, depth + 0.8.dp.toPx()), strokeWidth = 1.dp.toPx())
    drawLine(Color.White.copy(alpha = 0.07f), Offset(0f, bottom - depth - 0.8.dp.toPx()), Offset(size.width, bottom - depth - 0.8.dp.toPx()), strokeWidth = 1.dp.toPx())
}

/** The fixed line the ring is read against. */
private fun DrawScope.drawMarker(finish: Finish) {
    val x = size.width / 2f
    val width = 2.4.dp.toPx()
    drawRect(finish.accent, Offset(x - width / 2f, 0f), Size(width, 8.dp.toPx()))
    drawRect(finish.accent, Offset(x - width / 2f, size.height - 8.dp.toPx()), Size(width, 8.dp.toPx()))
}

/** Letters cut into the metal: they are narrower where the ring turns away, and their upper edge lies in shadow. */
private fun DrawScope.engrave(measurer: TextMeasurer, text: String, style: TextStyle, face: RingFace, at: Float, centerY: Float, color: Color, widest: Float, cut: Boolean = true) {
    val angle = face.angle(at)
    if (abs(angle) > RingMath.EDGE) return
    // Long names are set a little narrower; what is still too long ends with dots.
    val room = if (widest == Float.MAX_VALUE) Constraints() else Constraints(maxWidth = (widest / NARROWEST).toInt())
    val layout = measurer.measure(engraved(text, style), style, overflow = TextOverflow.Ellipsis, maxLines = 1, softWrap = false, constraints = room)
    // Light catches the lower edge of a cut in bright metal; in dark metal the upper edge is in shadow.
    val bright = face.finish.ringMiddle.luminance() > 0.2f
    val edge = if (bright) Color.White.copy(alpha = 0.55f) else Color.Black.copy(alpha = 0.55f)
    val edgeShift = (if (bright) 0.8f else -0.9f).dp.toPx()
    val x = face.x(angle)
    val squeeze = RingMath.squeeze(angle) * (widest / layout.size.width).coerceAtMost(1f)
    withTransform({ scale(squeeze, 1f, Offset(x, centerY)) }) {
        val place = Offset(x - layout.size.width / 2f, centerY - layout.size.height / 2f)
        if (cut) drawText(layout, color = edge, topLeft = place + Offset(0f, edgeShift))
        drawText(layout, color = color, topLeft = place)
    }
}

/** The engraving font draws its "1" as a bare stroke; the version with a flag cannot be mistaken for an "I". */
fun engraved(text: String, style: TextStyle = Engraving.mark): AnnotatedString = buildAnnotatedString {
    val cut = style.fontFamily == AppFonts.engraved || style.fontFamily == AppFonts.engravedWide
    for (letter in text) {
        // That version is as wide as every other digit, which leaves a gap on its right.
        if (cut && letter == '1') withStyle(SpanStyle(letterSpacing = (-0.13).em)) { append('\uE111') } else append(letter)
    }
}

internal fun mix(from: Color, to: Color, part: Float): Color = lerp(from, to, part)

private val nameStyle = TextStyle(fontFamily = AppFonts.narrow, fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
private val swatchStyle = nameStyle.copy(fontSize = 13.sp)

/** Lets a finger turn [state] sideways, or up and down when [vertical]. A finger on a swinging ring stops it at once. */
@Composable
internal fun Modifier.turnable(
    state: RingState,
    track: RingTrack,
    weight: RingWeight,
    events: RingEvents,
    step: Dp,
    scope: CoroutineScope,
    vertical: Boolean = false,
): Modifier {
    val stepPx = with(LocalDensity.current) { step.toPx() }
    val drag = rememberDraggableState { delta -> state.pull(-delta / stepPx) }
    return draggable(
        state = drag,
        orientation = if (vertical) Orientation.Vertical else Orientation.Horizontal,
        startDragImmediately = state.turning && !state.held,
        onDragStarted = {
            state.grab(track, weight)
            scope.launch { state.follow(track, weight, events) }
        },
        onDragStopped = { velocity -> scope.launch { state.letGo(-velocity / stepPx, track, weight, events) } },
    )
}
