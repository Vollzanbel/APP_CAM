package com.retrocam.app.ui.layout

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.retrocam.app.template.OwnLayouts
import com.retrocam.app.template.PhotoTemplate
import com.retrocam.app.template.TemplateEdits
import com.retrocam.app.template.TemplateGroup
import com.retrocam.app.template.TemplatePage
import com.retrocam.app.ui.AppIcon
import com.retrocam.app.ui.DrawerTitle
import com.retrocam.app.ui.IconAction
import com.retrocam.app.ui.WordTab
import com.retrocam.app.ui.kit.AskDialog
import com.retrocam.app.ui.kit.Drawer
import com.retrocam.app.ui.kit.EngravedLabel
import com.retrocam.app.ui.kit.Hairline
import com.retrocam.app.ui.kit.KeyTone
import com.retrocam.app.ui.kit.NameDialog
import com.retrocam.app.ui.kit.TabMark
import com.retrocam.app.ui.kit.TabStrip
import com.retrocam.app.ui.kit.TextKey
import com.retrocam.app.ui.kit.pushKey
import com.retrocam.app.ui.kit.rememberHeavyFling
import com.retrocam.app.ui.marked
import com.retrocam.app.ui.theme.Finish
import com.retrocam.app.ui.theme.RetroTextSecondary

/** Everything the list of layouts shows. */
@Immutable
class LayoutShelf(
    /** The layouts that came with the app. */
    ready: List<PhotoTemplate>,
    val memory: LayoutMemory = LayoutMemory(),
    /** Photos that stand in the small pictures where the user has none yet. */
    val samples: List<ImageBitmap> = emptyList(),
    /** The equipment chosen now, so the small pictures name what the user would get. */
    val notes: LayoutNotes = LayoutNotes(),
    val own: OwnLayoutShelf = OwnLayoutShelf(),
) {
    /** All layouts, those of the user first. */
    val templates: List<PhotoTemplate> = own.layouts + ready

    /** The [template] as it is called now. */
    fun current(template: PhotoTemplate): PhotoTemplate = templates.firstOrNull { it.id == template.id } ?: template

    /** All layouts that are [alike] the [chosen] one, which is among them even when it was deleted in the meantime. */
    fun around(chosen: PhotoTemplate, alike: (PhotoTemplate) -> Boolean): List<PhotoTemplate> =
        templates.filter(alike).let { found -> if (found.any { it.id == chosen.id }) found else listOf(chosen) + found }

    /** A layout for [count] photos: the one used last, or else the first with just enough places. */
    fun startFor(count: Int): PhotoTemplate? =
        memory.layouts.firstNotNullOfOrNull { id -> templates.firstOrNull { it.id == id && it.slots.size == count } }
            ?: templates.filter { it.slots.size >= count }.minByOrNull { it.slots.size }
            ?: templates.maxByOrNull { it.slots.size }
}

/** How many photos a layout may have. */
private enum class PhotoCount(val label: String, val range: IntRange) {
    ONE("1", 1..1),
    TWO("2", 2..2),
    THREE("3", 3..3),
    FOUR("4", 4..4),
    MORE("5+", 5..99),
}

private const val COLUMNS = 3

/** What the keys beside a layout of the user ask before they do anything. */
private enum class OwnQuestion { RENAME, REMOVE }

/** All layouts as small pictures, by group and by the number of photos. A touch puts one on the bench at once. */
@Composable
fun BoxScope.LayoutDrawer(
    visible: Boolean,
    shelf: LayoutShelf,
    chosen: PhotoTemplate?,
    onChoose: (PhotoTemplate) -> Unit,
    onDismiss: () -> Unit,
    /** The photos of the user, shown in every layout. */
    photos: List<ImageBitmap> = emptyList(),
    /** Fills the chosen layout with photos of the phone; null leaves the key out. */
    onFill: (() -> Unit)? = null,
    side: Boolean = false,
    gridHeight: Dp = 344.dp,
) {
    Drawer(
        visible = visible,
        side = side,
        onDismiss = onDismiss,
        head = { DrawerTitle("Susunan foto", closeLabel = "Tutup susunan foto", onDismiss = onDismiss) },
    ) {
        val recent = shelf.memory.layouts.mapNotNull { id -> shelf.templates.firstOrNull { it.id == id } }
        var count by remember { mutableStateOf<PhotoCount?>(null) }
        // Null is the page with what was used last.
        var group by remember { mutableStateOf(chosen?.group ?: if (recent.isEmpty()) shelf.templates.firstOrNull()?.group else null) }
        fun fits(template: PhotoTemplate) = count?.let { template.slots.size in it.range } ?: true
        val groups = remember(shelf.templates, count) { shelf.templates.filter(::fits).map { it.group }.distinct() }
        // Nothing is left of a group that has no layout for so many photos.
        val open = group.takeIf { it in groups || (it == null && recent.any(::fits)) } ?: groups.first()
        val shown = if (open == null) recent.filter(::fits) else shelf.templates.filter { it.group == open && fits(it) }
        var question by remember { mutableStateOf<OwnQuestion?>(null) }

        TabStrip(
            tabs = (if (recent.any(::fits)) listOf<TabMark<TemplateGroup?>>(TabMark(null, "Terakhir")) else emptyList()) + groups.map { TabMark(it, it.label) },
            selected = open,
            onSelect = { group = it },
            modifier = Modifier.fillMaxWidth(),
        )
        Hairline()
        key(open, count) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(COLUMNS),
                state = rememberLazyGridState((shown.indexOfFirst { it.id == chosen?.id } / COLUMNS * COLUMNS).coerceAtLeast(0)),
                flingBehavior = rememberHeavyFling(),
                modifier = if (side) Modifier.weight(1f) else Modifier.height(gridHeight),
            ) {
                items(shown, key = { it.id }) { template ->
                    val selected = template.id == chosen?.id
                    LayoutChoice(template, shelf, photos, selected, onClick = { if (selected) onDismiss() else onChoose(template) })
                }
            }
        }
        Hairline()
        Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 9.dp), verticalAlignment = Alignment.CenterVertically) {
            EngravedLabel("Jumlah foto", color = Finish.current.inkFaint, modifier = Modifier.weight(1f))
            WordTab(text = "Semua", selected = count == null, onClick = { count = null })
            for (choice in PhotoCount.entries) {
                WordTab(
                    text = choice.label,
                    selected = count == choice,
                    onClick = { count = if (count == choice) null else choice },
                    modifier = Modifier.semantics { contentDescription = "Susunan dengan ${choice.label} foto" },
                )
            }
        }
        Hairline()
        val mine = chosen?.let(shelf::current)?.takeIf(shelf.own::has)
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(start = 18.dp, end = if (mine == null) 18.dp else 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = chosen?.description ?: open?.about ?: "Susunan yang terakhir Anda pakai.",
                style = MaterialTheme.typography.bodySmall,
                color = RetroTextSecondary,
                minLines = 2,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(top = 8.dp),
            )
            if (mine != null) {
                IconAction(AppIcon.EDIT, "Ganti nama susunan ini", onClick = { question = OwnQuestion.RENAME })
                IconAction(AppIcon.TRASH, "Hapus susunan ini", onClick = { question = OwnQuestion.REMOVE })
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (onFill != null) TextKey(text = "Isi dari galeri", onClick = onFill, enabled = chosen != null, modifier = Modifier.weight(1f))
            TextKey(text = "Pakai", onClick = onDismiss, enabled = chosen != null, tone = KeyTone.MAIN, modifier = Modifier.weight(1f))
        }
        if (mine != null) when (question) {
            OwnQuestion.RENAME -> NameDialog(
                title = "Ganti nama susunan",
                text = "Bentuk dan isinya tidak berubah.",
                start = mine.displayName,
                longest = OwnLayouts.NAME_LENGTH,
                confirm = "Ganti",
                onDone = { name ->
                    question = null
                    shelf.own.rename(mine, name)
                },
                onDismiss = { question = null },
            )
            OwnQuestion.REMOVE -> AskDialog(
                title = "Hapus susunan ini?",
                text = "\"${mine.displayName}\" hilang dari daftar. Gambar yang dibuat dengannya tidak berubah.",
                confirm = "Hapus",
                onConfirm = {
                    question = null
                    shelf.own.remove(mine)
                },
                onDismiss = { question = null },
            )
            null -> Unit
        }
    }
}

@Composable
private fun LayoutChoice(template: PhotoTemplate, shelf: LayoutShelf, photos: List<ImageBitmap>, selected: Boolean, onClick: () -> Unit) {
    val finish = Finish.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(172.dp)
            .marked(selected)
            .pushKey(role = Role.RadioButton, depth = 0.035f, onClick = onClick)
            .semantics { this.selected = selected }
            .padding(start = 10.dp, end = 10.dp, top = 12.dp, bottom = 9.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
            LayoutThumb(template, shelf, photos)
        }
        Text(
            text = template.displayName,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) finish.accent else finish.ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 8.dp),
        )
        Text(text = "${template.slots.size} foto", style = MaterialTheme.typography.bodySmall, color = finish.inkSoft, maxLines = 1)
    }
}

/** A layout as it would look: with the photos of the user first, and examples for the rest. */
@Composable
fun LayoutThumb(template: PhotoTemplate, shelf: LayoutShelf, photos: List<ImageBitmap>, modifier: Modifier = Modifier) {
    val page = remember(template) { TemplatePage.arrange(template, TemplateEdits()) }
    val filled = remember(template, photos, shelf.samples) { examples(template, photos, shelf.samples) }
    TemplateView(page = page, photos = filled, notes = shelf.notes, stage = WordStage.SAMPLE, modifier = modifier.aspectRatio(page.aspect, matchHeightConstraintsFirst = true))
}

/** Examples start at another picture for every layout, or all of them would look the same. */
private fun examples(template: PhotoTemplate, photos: List<ImageBitmap>, samples: List<ImageBitmap>): Map<Int, ImageBitmap> {
    val first = template.id.hashCode().mod(samples.size.coerceAtLeast(1))
    return template.slots.indices.mapNotNull { place ->
        val picture = photos.getOrNull(place) ?: samples.getOrNull((first + place) % samples.size.coerceAtLeast(1))
        picture?.let { place to it }
    }.toMap()
}
