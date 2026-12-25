package com.retrocam.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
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
import com.retrocam.app.ui.theme.RetroAmber
import com.retrocam.app.ui.theme.RetroDarkBackground
import com.retrocam.app.ui.theme.RetroSurface
import com.retrocam.app.ui.theme.RetroSurfaceBorder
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
    val haptics = LocalHapticFeedback.current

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
                            if (swapping && first != null && slot != null && slot != first) onSwap(first, slot)
                            selected = if (swapping || slot != first) slot else null
                            swapping = false
                        },
                        onDrag = { slot, snapped ->
                            // The shared line belongs to both photos.
                            selected = slot.takeIf { mode != EditMode.SEAM }
                            swapping = false
                            if (snapped.guides.any { it !in guides }) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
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
        Text(
            text = when {
                swapping -> "Ketuk foto lain untuk bertukar tempat."
                selected == null -> "Ketuk foto untuk memilihnya. ${mode.hint}"
                else -> mode.hint
            },
            style = MaterialTheme.typography.bodySmall,
            color = if (swapping) RetroAmber else RetroTextSecondary,
            textAlign = TextAlign.Center,
            minLines = 2,
            maxLines = 3,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            // Two joined photos have a shared line instead of loose frames.
            for (choice in EditMode.entries - (if (template.seam != null) EditMode.FRAME else EditMode.SEAM)) {
                FilterPill(text = choice.label, selected = choice == mode, onClick = { mode = choice })
            }
            EditorAction(AppIcon.GRID, "Pas", enabled = !saving, active = snapping) { snapping = !snapping }
        }
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val slot = selected
            EditorAction(AppIcon.LENS, "Ambil ulang", enabled = slot != null && !saving) { slot?.let(onRetake) }
            EditorAction(AppIcon.FLIP, "Tukar", enabled = slot != null && !saving, active = swapping) { swapping = !swapping }
            EditorAction(AppIcon.REFRESH, "Semula", enabled = edits != TemplateEdits() && !saving) { onEdit(TemplateEdits()) }
        }
        Row(
            modifier = Modifier.heightIn(min = 38.dp).horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (template.seam != null) {
                for (style in SeamStyle.entries) {
                    FilterPill(text = style.label, selected = style == edits.seam, onClick = { if (!saving) onEdit(edits.copy(seam = style)) })
                }
            }
            // Joined photos cover the background, except for the line between them.
            if (template.seam == null || edits.seam == SeamStyle.LINE) BackgroundDots(template, edits, enabled = !saving, onEdit = onEdit)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onDiscard, enabled = !saving) { Text(text = "Ulang dari awal", color = RetroTextPrimary) }
            PrimaryButton(text = if (saving) "Menyimpan..." else "Simpan", onClick = { if (!saving) onSave() })
        }
    }

    val screen = modifier
        .fillMaxSize()
        .background(RetroDarkBackground)
        // Keeps taps from reaching the camera behind.
        .pointerInput(Unit) { detectTapGestures { selected = null } }
        .padding(16.dp)
    if (landscape) {
        Row(modifier = screen, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            picture(Modifier.weight(1f).fillMaxHeight())
            Column(
                modifier = Modifier.width(320.dp).fillMaxHeight(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
            ) { tools() }
        }
    } else {
        Column(
            modifier = screen,
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(text = "Atur susunan", style = MaterialTheme.typography.titleMedium, color = RetroTextPrimary)
            picture(Modifier.weight(1f).fillMaxWidth())
            tools()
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
        container = RetroSurface,
    )
}

@Composable
private fun BackgroundDots(template: PhotoTemplate, edits: TemplateEdits, enabled: Boolean, onEdit: (TemplateEdits) -> Unit) {
    val colors = listOf(template.background) + BackgroundColors.filterNot { it.equals(template.background, ignoreCase = true) }
    for (hex in colors) {
        val chosen = hex == (edits.background ?: template.background)
        val fill = HexColorParser.parseOrDefault(hex).let { Color(it.r, it.g, it.b) }
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .clickable(enabled = enabled, role = Role.RadioButton) {
                    onEdit(edits.copy(background = hex.takeIf { it != template.background }))
                }
                .semantics {
                    contentDescription = "Warna latar $hex"
                    this.selected = chosen
                },
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .background(fill, CircleShape)
                    .border(if (chosen) 2.5.dp else 1.dp, if (chosen) RetroAmber else RetroSurfaceBorder, CircleShape),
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
