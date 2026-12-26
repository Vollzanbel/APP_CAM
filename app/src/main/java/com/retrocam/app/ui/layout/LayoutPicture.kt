package com.retrocam.app.ui.layout

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateRotation
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.retrocam.app.template.PageHold
import com.retrocam.app.template.PagePick
import com.retrocam.app.template.PhotoCredit
import com.retrocam.app.template.SnapGuide
import com.retrocam.app.template.Snapped
import com.retrocam.app.template.TemplatePage
import com.retrocam.app.template.TemplateSeams
import com.retrocam.app.ui.LookChoice
import com.retrocam.app.ui.kit.Feel
import com.retrocam.app.ui.kit.LocalTouch
import kotlin.math.abs

/** How close to the line between two joined photos a finger takes hold of it. */
private val SeamReach = 24.dp

/** What moves when fingers drag something they touched. Null when nothing there can be moved. */
private fun LayoutBench.hold(desk: LayoutDesk, pick: PagePick?): PageHold? = when (pick) {
    is PagePick.Photo -> if (framed(desk)) PageHold.Frame(pick.slot) else photos[pick.slot]?.let { PageHold.Content(pick.slot, it.aspect) }
    is PagePick.Words -> PageHold.Words(pick.index)
    PagePick.Info -> PageHold.Info
    null -> null
}

/** True when a finger moves the frame of a photo and not the photo in it. Joined photos have no frames. */
internal fun LayoutBench.framed(desk: LayoutDesk): Boolean = template?.let { it.seam == null && (desk.framed ?: it.loose) } ?: false

/** What a photo taken now would tell about its equipment. */
fun LookChoice.credit(): PhotoCredit? {
    val credit = PhotoCredit.of(catalog, ids ?: return null, takenAt = System.currentTimeMillis())
    // Colours worked on by hand are no longer those of the package.
    return if (grade.isNeutral) credit else credit.copy(combo = null)
}

/** The layout over the picture of the camera, which shows through the place of the next photo. */
@Composable
fun LiveLayout(bench: LayoutBench, notes: LayoutNotes, onTap: (PagePick?) -> Unit, modifier: Modifier = Modifier) {
    val page = bench.page ?: return
    val tap by rememberUpdatedState(onTap)
    TemplateView(
        page = page,
        photos = bench.pictures,
        edits = bench.edits,
        notes = notes,
        liveSlot = bench.progress.active,
        modifier = modifier.pointerInput(bench) {
            detectTapGestures { at ->
                val now = bench.page ?: return@detectTapGestures
                val unit = size.width / now.width.toFloat()
                tap(TemplatePage.pickAt(now, bench.edits, at.x / unit, at.y / unit))
            }
        },
    )
}

/** The layout under the fingers: a tap chooses something, one finger moves it, two fingers resize and turn it as well. */
@Composable
internal fun LayoutPicture(
    bench: LayoutBench,
    desk: LayoutDesk,
    notes: LayoutNotes,
    enabled: Boolean,
    onTap: (PagePick?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val page = bench.page ?: return
    val touch = LocalTouch.current
    val tap by rememberUpdatedState(onTap)
    var guides by remember { mutableStateOf(emptyList<SnapGuide>()) }
    TemplateView(
        page = page,
        photos = bench.pictures,
        edits = bench.edits,
        notes = notes,
        selected = desk.picked(page, bench.edits).takeIf { enabled && guides.isEmpty() },
        guides = guides,
        modifier = modifier
            .aspectRatio(page.aspect, matchHeightConstraintsFirst = true)
            .semantics { contentDescription = "Susunan ${page.displayName}" }
            .pointerInput(bench, desk, enabled) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown()
                    val template = bench.template ?: return@awaitEachGesture
                    val start = bench.page ?: return@awaitEachGesture
                    val unit = size.width / start.width.toFloat()
                    val x = down.position.x / unit
                    val y = down.position.y / unit
                    val under = TemplatePage.pickAt(start, bench.edits, x, y)
                    val onLine = (under == null || under is PagePick.Photo) && TemplateSeams.isOn(start, x, y, SeamReach.toPx() / unit)
                    var hold = if (onLine) PageHold.Seam else bench.hold(desk, under)
                    // Fingers can move several times before the screen is drawn again, so the gesture counts on its own.
                    // It also stays unsnapped, so a longer drag leaves a tidy place again.
                    var changed = bench.edits
                    var way = Offset.Zero
                    var dragging = false
                    while (true) {
                        val event = awaitPointerEvent()
                        if (event.changes.none { it.pressed }) break
                        val pan = event.calculatePan()
                        val zoom = event.calculateZoom()
                        val turn = event.calculateRotation()
                        way += pan
                        if (!dragging && (way.getDistance() > viewConfiguration.touchSlop || abs(zoom - 1f) > 0.01f || abs(turn) > 0.5f)) {
                            dragging = true
                            // Words are small, and two fingers around them rarely both lie on them.
                            val chosen = desk.picked(start, changed).takeIf { event.changes.count { it.pressed } > 1 && it !is PagePick.Photo }
                            if (chosen != null) hold = bench.hold(desk, chosen)
                            if (hold == PageHold.Seam) desk.showSeam() else (chosen ?: under)?.let(desk::pick)
                        }
                        val held = hold
                        if (dragging && held != null && event.calculateCentroid() != Offset.Unspecified) {
                            changed = held.moved(template, changed, pan.x / unit, pan.y / unit, zoom, turn)
                            val snapped = if (desk.snapping) held.snapped(template, changed) else Snapped(changed)
                            if (snapped.guides.any { it !in guides }) touch.feel(Feel.NOTCH)
                            guides = snapped.guides
                            bench.change("hold", snapped.edits)
                        }
                        event.changes.forEach { if (it.positionChanged()) it.consume() }
                    }
                    guides = emptyList()
                    if (!dragging) tap(under)
                }
            },
    )
}
