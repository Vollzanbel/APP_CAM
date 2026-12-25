package com.retrocam.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateRotation
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.retrocam.app.recipe.HexColorParser
import com.retrocam.app.template.PhotoTemplate
import com.retrocam.app.template.SeamStyle
import com.retrocam.app.template.SnapGuide
import com.retrocam.app.template.Snapped
import com.retrocam.app.template.TemplateEdits
import com.retrocam.app.template.TemplateGeometry
import com.retrocam.app.template.TemplateSeams
import com.retrocam.app.template.TemplateSnap
import com.retrocam.app.ui.kit.Cover
import com.retrocam.app.ui.kit.Feel
import com.retrocam.app.ui.kit.Hairline
import com.retrocam.app.ui.kit.KeyTone
import com.retrocam.app.ui.kit.LocalTouch
import com.retrocam.app.ui.kit.TextKey
import com.retrocam.app.ui.kit.engraved
import com.retrocam.app.ui.kit.pushKey
import com.retrocam.app.ui.theme.RetroAccent
import com.retrocam.app.ui.theme.RetroSurfaceHigh
import com.retrocam.app.ui.theme.RetroTextPrimary
import com.retrocam.app.ui.theme.RetroTextSecondary
import kotlin.math.abs

private enum class EditMode(val label: String, val hint: String) {
    CONTENT("Geser isi foto", "Geser untuk menggeser isi foto, cubit untuk memperbesar."),
    FRAME("Pindah bingkai", "Geser untuk memindah, cubit untuk ukuran, putar dua jari untuk memiringkan."),
    SEAM("Geser batas", "Geser untuk memberi ruang lebih pada salah satu foto."),
}

/** Backgrounds that suit photos; the designed one always comes first in the row. */
private val BackgroundColors = listOf("#FFFFFF", "#F4EFE6", "#111111", "#CDBBA6", "#F2D5D9", "#BFD9EA", "#A9BBA0", "#D98E6A")

/**
 * Shown once every slot has a photo: a small editor for the position of the photos, then saving. The
 * picture is drawn live and only put together in full size when it is saved.
 */
@Composable
fun TemplateEditor(
    template: PhotoTemplate,
    photos: Map<Int, ImageBitmap>,
    edits: TemplateEdits,
    saving: Boolean,
    onEdit: (TemplateEdits) -> Unit,
    onSwap: (Int, Int) -> Unit,
    onRetake: (Int) -> Unit,
    onDiscard: () -> Unit,
    onSave: () -> Unit,
    modifier: Modifier = Modifier,
    landscape: Boolean = false,
) {
    var selected by remember(template) { mutableStateOf<Int?>(null) }
    var swapping by remember(template) { mutableStateOf(false) }
    var mode by remember(template) { mutableStateOf(if (template.loose) EditMode.FRAME else EditMode.CONTENT) }
    var snapping by remember { mutableStateOf(true) }
    var guides by remember(template) { mutableStateOf(emptyList<SnapGuide>()) }
    val touch = LocalTouch.current

    val picture = @Composable { areaModifier: Modifier ->
        Box(modifier = areaModifier, contentAlignment = Alignment.Center) {
            TemplateView(
                template = TemplateSeams.arrange(template, edits),
                photos = photos,
                edits = edits,
                selected = selected.takeIf { !saving && guides.isEmpty() },
                guides = guides,
                modifier = Modifier
                    .aspectRatio(template.aspect, matchHeightConstraintsFirst = true)
                    .clipToBounds()
                    .semantics { contentDescription = "Hasil susunan ${template.displayName}" }
                    .editGestures(
                        template = template,
                        edits = edits,
                        mode = mode,
                        snapping = snapping,
                        enabled = !saving,
                        onTap = { slot ->
                            val first = selected
                            if (swapping && first != null && slot != null && slot != first) {
                                touch.feel(Feel.LAND)
                                onSwap(first, slot)
                            } else {
                                touch.feel(Feel.PRESS)
                            }
                            selected = if (swapping || slot != first) slot else null
                            swapping = false
                        },
                        onDrag = { slot, snapped ->
                            // The shared line belongs to both photos.
                            selected = slot.takeIf { mode != EditMode.SEAM }
                            swapping = false
                            if (snapped.guides.any { it !in guides }) touch.feel(Feel.NOTCH)
                            guides = snapped.guides
                            onEdit(snapped.edits)
                        },
                        onDragEnd = { guides = emptyList() },
                    ),
            )
            if (saving) ViewfinderStatus(icon = AppIcon.TEMPLATE, text = "Menyimpan susunan")
        }
    }
    val tools = @Composable {
        Hairline()
        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 9.dp), verticalAlignment = Alignment.CenterVertically) {
            // Two joined photos have a shared line instead of loose frames.
            for (choice in EditMode.entries - (if (template.seam != null) EditMode.FRAME else EditMode.SEAM)) {
                WordTab(text = choice.label, selected = choice == mode, onClick = { mode = choice })
            }
            Spacer(modifier = Modifier.weight(1f))
            WordTab(text = "Pas", selected = snapping, enabled = !saving, onClick = { snapping = !snapping })
        }
        Hairline()
        Text(
            text = when {
                swapping -> "Ketuk foto lain untuk bertukar tempat."
                selected == null -> "Ketuk foto untuk memilihnya. ${mode.hint}"
                else -> mode.hint
            },
            style = MaterialTheme.typography.bodySmall,
            color = if (swapping) RetroAccent else RetroTextSecondary,
            minLines = 2,
            maxLines = 3,
            modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 10.dp, bottom = 6.dp),
        )
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val slot = selected
            EditorAction(AppIcon.LENS, "Ambil ulang", enabled = slot != null && !saving) { slot?.let(onRetake) }
            EditorAction(AppIcon.FLIP, "Tukar", enabled = slot != null && !saving, active = swapping) { swapping = !swapping }
            EditorAction(AppIcon.REFRESH, "Semula", enabled = edits != TemplateEdits() && !saving) { onEdit(TemplateEdits()) }
        }
        Row(
            modifier = Modifier.heightIn(min = 52.dp).horizontalScroll(rememberScrollState()).padding(horizontal = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (template.seam != null) {
                for (style in SeamStyle.entries) {
                    WordTab(text = style.label, selected = style == edits.seam, onClick = { if (!saving) onEdit(edits.copy(seam = style)) })
                }
            }
            // Joined photos cover the background, except for the line between them.
            if (template.seam == null || edits.seam == SeamStyle.LINE) PaperColors(template, edits, enabled = !saving, onEdit = onEdit)
        }
        Hairline()
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextKey(text = "Ulang dari awal", onClick = onDiscard, enabled = !saving, modifier = Modifier.weight(1f))
            TextKey(text = if (saving) "Menyimpan..." else "Simpan", onClick = { if (!saving) onSave() }, tone = KeyTone.MAIN, modifier = Modifier.weight(1f))
        }
    }

    Cover(modifier.pointerInput(Unit) { detectTapGestures { selected = null } }) {
        if (landscape) {
            Row(modifier = Modifier.fillMaxSize()) {
                picture(Modifier.weight(1f).fillMaxHeight().padding(14.dp))
                Column(
                    modifier = Modifier.width(336.dp).fillMaxHeight(),
                    verticalArrangement = Arrangement.Center,
                ) { tools() }
            }
        } else {
            Column(modifier = Modifier.fillMaxSize()) {
                val title = MaterialTheme.typography.titleLarge
                Text(
                    text = engraved("Atur susunan", title),
                    style = title,
                    color = RetroTextPrimary,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                )
                picture(Modifier.weight(1f).fillMaxWidth().padding(start = 18.dp, end = 18.dp, bottom = 14.dp))
                tools()
            }
        }
    }
}

@Composable
private fun EditorAction(icon: AppIcon, text: String, enabled: Boolean, active: Boolean = false, onClick: () -> Unit) {
    ViewfinderChip(
        text = text,
        active = active,
        icon = icon,
        enabled = enabled,
        onClick = onClick,
        container = RetroSurfaceHigh,
    )
}

/** Sheets of coloured paper to put the photos on. */
@Composable
private fun PaperColors(template: PhotoTemplate, edits: TemplateEdits, enabled: Boolean, onEdit: (TemplateEdits) -> Unit) {
    val colors = listOf(template.background) + BackgroundColors.filterNot { it.equals(template.background, ignoreCase = true) }
    val accent = RetroAccent
    for (hex in colors) {
        val chosen = hex == (edits.background ?: template.background)
        val fill = HexColorParser.parseOrDefault(hex).let { Color(it.r, it.g, it.b) }
        Box(
            modifier = Modifier
                .size(width = 36.dp, height = 48.dp)
                .pushKey(enabled = enabled, role = Role.RadioButton, depth = 0.10f) {
                    onEdit(edits.copy(background = hex.takeIf { it != template.background }))
                }
                .semantics {
                    contentDescription = "Warna latar $hex"
                    this.selected = chosen
                }
                .drawBehind {
                    if (chosen) drawRect(accent, Offset(6.dp.toPx(), size.height - 5.dp.toPx()), Size(size.width - 12.dp.toPx(), 2.dp.toPx()))
                },
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(width = 24.dp, height = 30.dp)
                    .background(fill)
                    .border(1.dp, Color.White.copy(alpha = 0.16f)),
            )
        }
    }
}

/** A tap picks a photo; one or two fingers move whatever the [mode] is about. */
@Composable
private fun Modifier.editGestures(
    template: PhotoTemplate,
    edits: TemplateEdits,
    mode: EditMode,
    snapping: Boolean,
    enabled: Boolean,
    onTap: (Int?) -> Unit,
    onDrag: (Int, Snapped) -> Unit,
    onDragEnd: () -> Unit,
): Modifier {
    val currentEdits by rememberUpdatedState(edits)
    val currentTap by rememberUpdatedState(onTap)
    val currentDrag by rememberUpdatedState(onDrag)
    val currentDragEnd by rememberUpdatedState(onDragEnd)
    return pointerInput(template, mode, snapping, enabled) {
        if (!enabled) return@pointerInput
        awaitEachGesture {
            val down = awaitFirstDown()
            val slot = TemplateSeams.arrange(template, currentEdits)
                .slotAt(down.position.x / size.width, down.position.y / size.height, currentEdits)
            // Fingers can move several times before the screen is drawn again, so the gesture counts on its own.
            // It also stays unsnapped, so a longer drag leaves a snapped position again.
            var changed = currentEdits
            var travelled = Offset.Zero
            var dragging = false
            while (true) {
                val event = awaitPointerEvent()
                if (event.changes.none { it.pressed }) break
                val pan = event.calculatePan()
                val zoom = event.calculateZoom()
                val turn = event.calculateRotation()
                travelled += pan
                if (!dragging && (travelled.getDistance() > viewConfiguration.touchSlop || abs(zoom - 1f) > 0.01f || abs(turn) > 0.5f)) {
                    dragging = true
                }
                if (dragging && slot != null && event.calculateCentroid() != Offset.Unspecified) {
                    changed = changed.dragged(template, slot, mode, pan * (template.width / size.width.toFloat()), zoom, turn)
                    currentDrag(slot, if (snapping) changed.snapped(template, slot, mode) else Snapped(changed))
                }
                event.changes.forEach { if (it.positionChanged()) it.consume() }
            }
            if (dragging) currentDragEnd() else currentTap(slot)
        }
    }
}

private fun TemplateEdits.snapped(template: PhotoTemplate, index: Int, mode: EditMode): Snapped = when (mode) {
    EditMode.CONTENT -> TemplateSnap.content(TemplateSeams.arrange(template, this), this, index)
    EditMode.FRAME -> TemplateSnap.frame(template, this, index)
    EditMode.SEAM -> TemplateSnap.seam(template, this)
}

private fun TemplateEdits.dragged(
    template: PhotoTemplate,
    index: Int,
    mode: EditMode,
    pan: Offset,
    zoom: Float,
    turn: Float,
): TemplateEdits {
    val slot = TemplateSeams.arrange(template, this).slots[index]
    val edit = of(index)
    return when (mode) {
        EditMode.FRAME -> onTop(index).with(index, edit.moved(slot, template, pan.x, pan.y, zoom, turn))
        EditMode.CONTENT -> {
            // The finger moves along the screen, but the photo moves along its tilted frame.
            val (dx, dy) = TemplateGeometry.turn(pan.x, pan.y, -(slot.rotation + edit.turn))
            with(index, edit.shifted(dx / (slot.width * edit.size), dy / (slot.height * edit.size), zoom))
        }
        EditMode.SEAM -> copy(
            seamShift = TemplateSeams.clampShift(template, seamShift + if (template.seam?.vertical == true) pan.x else pan.y),
        )
    }
}
