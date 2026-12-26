package com.retrocam.app.ui

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.setValue
import com.retrocam.app.edit.Framing
import com.retrocam.app.ui.kit.Steps
import kotlin.math.abs

/** What the frame is held to while somebody pulls at it. */
data class FrameHold(val name: String, /** Width by height; null for the shape of the photo. */ val shape: Float? = null, val isFree: Boolean = false) {
    companion object {
        val FREE = FrameHold("Bebas", isFree = true)
        val OWN = FrameHold("Asli")

        /** Shapes people know, standing first and then lying, as they pass by on the ring. */
        val ALL: List<FrameHold> = listOf(FREE, OWN) + listOf(1 to 1, 4 to 5, 3 to 4, 2 to 3, 9 to 16, 9 to 21, 5 to 4, 4 to 3, 3 to 2, 16 to 9, 21 to 9)
            .map { (width, height) -> FrameHold("$width:$height", width.toFloat() / height) }

        fun named(name: String): FrameHold = ALL.firstOrNull { it.name == name } ?: FREE
    }

    /** The same shape after a quarter turn. */
    val turned: FrameHold get() = if (shape == null) this else ALL.first { it.shape != null && abs(it.shape * shape - 1f) < 0.001f }
}

/** A change that did not come from a finger on the picture, so it can be followed with the eye. */
class FramingGlide(
    /** What was seen before: the frame of [frame], on a photo that lay as in [view] and was as large as in [scale]. */
    val frame: Framing,
    val view: Framing,
    val scale: Framing,
    /** Everything together stood turned by this much, in degrees. */
    val angle: Float = 0f,
    val mirrored: Boolean = false,
)

/** Keeps the work on the frame of a photo. Every step can be taken back. [clock] counts milliseconds. */
@Stable
class FramingBench(start: Framing = Framing.WHOLE, hold: FrameHold = FrameHold.FREE, clock: () -> Long = { System.nanoTime() / 1_000_000 }) {

    private data class Step(val framing: Framing, val hold: FrameHold)

    private val steps = Steps(Step(start, hold), clock)

    val framing: Framing get() = steps.now.framing
    val hold: FrameHold get() = steps.now.hold
    val canUndo: Boolean get() = steps.canUndo

    /** The value the ring turns. */
    var field by mutableStateOf(SHAPE)

    /** The latest change that is shown as a movement. */
    var glide by mutableStateOf<FramingGlide?>(null)
        private set

    /** What fingers on the picture do; it is seen at once. */
    fun drag(next: Framing) = steps.step("drag", steps.now.copy(framing = next))

    /** A side was pulled since [start] and is let go: the frame moves back to the middle. */
    fun settle(start: Framing) {
        glide = FramingGlide(framing, start, start)
    }

    fun tilt(degrees: Float) {
        glide = null
        steps.step("tilt", steps.now.copy(framing = framing.tilted(degrees)))
    }

    /** Turned by hand to a value that was found by itself. */
    fun straighten(degrees: Float) = show("straighten", steps.now.copy(framing = framing.tilted(degrees)))

    /** [photo] is the width by the height of the photo before anything is turned. */
    fun hold(next: FrameHold, photo: Float) = show(
        control = "shape",
        next = Step(framing.copy(shape = if (next.isFree) framing.frame(photo).shape else next.shape), next),
    )

    fun turn() {
        val before = framing
        steps.step("turn", Step(before.quarterTurned(), hold.turned))
        glide = FramingGlide(framing, framing, before, angle = -90f)
    }

    fun mirror() {
        steps.step("mirror", steps.now.copy(framing = framing.turnedOver()))
        glide = FramingGlide(framing, framing, framing, mirrored = true)
    }

    fun undo() = follow { steps.undo() }

    fun reset() = show("reset", Step(Framing.WHOLE, FrameHold.FREE))

    private fun show(control: String, next: Step) = follow { steps.step(control, next) }

    /** Shows the way from what is seen now to what [change] makes of it, unless the photo itself is turned. */
    private fun follow(change: () -> Unit) {
        val before = framing
        change()
        val turned = before.quarters != framing.quarters || before.mirrored != framing.mirrored
        glide = if (turned || before == framing) null else FramingGlide(before, before, before)
    }

    fun save(): List<String> = listOf(field) + steps.all.flatMap { listOf(it.framing.encode(), it.hold.name) }

    companion object {
        const val SHAPE = "shape"
        const val TILT = "tilt"

        fun restore(saved: List<String>): FramingBench = FramingBench().apply {
            field = saved.firstOrNull() ?: SHAPE
            steps.restore(saved.drop(1).chunked(2).mapNotNull { pair -> Framing.decode(pair[0])?.let { Step(it, FrameHold.named(pair.getOrElse(1) { "" })) } })
        }

        val saver: Saver<FramingBench, List<String>> = Saver(save = { it.save() }, restore = ::restore)
    }
}
