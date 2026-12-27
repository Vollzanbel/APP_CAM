package com.retrocam.app.ui.layout

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.retrocam.app.template.OwnLayouts
import com.retrocam.app.template.PagePick
import com.retrocam.app.template.TemplateEdits
import com.retrocam.app.ui.AppIcon
import com.retrocam.app.ui.PanelSize
import com.retrocam.app.ui.ScreenHeader
import com.retrocam.app.ui.UndoKey
import com.retrocam.app.ui.ViewfinderMessage
import com.retrocam.app.ui.ViewfinderStatus
import com.retrocam.app.ui.kit.AskDialog
import com.retrocam.app.ui.kit.Cover
import com.retrocam.app.ui.kit.DeskBoard
import com.retrocam.app.ui.kit.DeskLine
import com.retrocam.app.ui.kit.Feel
import com.retrocam.app.ui.kit.KeyTone
import com.retrocam.app.ui.kit.LocalTouch
import com.retrocam.app.ui.kit.NameDialog
import com.retrocam.app.ui.kit.TabMark
import com.retrocam.app.ui.kit.TextKey
import kotlinx.coroutines.delay

/**
 * Where a layout is worked on: the picture, as large as it can be, and below it the desk with everything that
 * can be changed. Photos are added and taken again from here too.
 */
@Composable
fun LayoutEditor(
    bench: LayoutBench,
    desk: LayoutDesk,
    notes: LayoutNotes,
    shelf: LayoutShelf,
    /** What is being done; nothing can be touched meanwhile. */
    busy: String?,
    /** A sentence that lies on the picture for a while; it is taken away with null. */
    message: String?,
    onMessage: (String?) -> Unit,
    onSave: () -> Unit,
    onStartOver: () -> Unit,
    /** Takes photos of the phone for a certain place, or for all empty ones. */
    onPick: (Int?) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    /** Takes a new photo for a certain place, or for the first empty one; null where there is no camera. */
    onShoot: ((Int?) -> Unit)? = null,
    /** Puts one photo that was taken for the layout into the gallery by itself. */
    onKeep: ((Int) -> Unit)? = null,
    landscape: Boolean = false,
    size: PanelSize = PanelSize.NORMAL,
    gridHeight: Dp = 344.dp,
) {
    val template = shelf.current(bench.template ?: return)
    val page = bench.page ?: return
    val touch = LocalTouch.current
    // The number of the words that are being written.
    var writing by rememberSaveable { mutableStateOf<Int?>(null) }
    var asking by rememberSaveable { mutableStateOf(false) }
    // The page is about to become a layout of the user's own.
    var naming by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(message) {
        if (message == null) return@LaunchedEffect
        delay((1500L + 45L * message.length).coerceIn(2500L, 6000L))
        onMessage(null)
    }

    /** What a finger on the picture means. */
    fun tapped(pick: PagePick?) {
        when (pick) {
            is PagePick.Photo -> when {
                desk.swapping && pick.slot != desk.photo -> {
                    touch.feel(Feel.LAND)
                    bench.swap(desk.photo, pick.slot)
                    desk.pick(pick)
                }
                pick.slot !in bench.photos -> {
                    touch.feel(Feel.PRESS)
                    desk.pick(pick)
                    if (onShoot != null) onShoot(pick.slot) else onPick(pick.slot)
                }
                else -> {
                    touch.feel(Feel.PRESS)
                    desk.pick(pick)
                }
            }
            is PagePick.Words -> {
                touch.feel(Feel.PRESS)
                val again = desk.picked(page, bench.edits) == pick
                // The pale words of a layout are there to be written over.
                val open = page.texts[pick.index].hint != null && bench.edits.text(pick.index).written == null
                desk.pick(pick)
                if (again || open) writing = pick.index
            }
            PagePick.Info -> {
                touch.feel(Feel.PRESS)
                desk.pick(pick)
            }
            null -> {
                desk.swapping = false
                desk.tab = LayoutTab.PAGE
            }
        }
    }

    val tasks = LayoutTasks(
        onHint = onMessage,
        onWrite = { writing = it ?: NEW_WORDS },
        onList = { desk.listing = true },
        onPick = onPick,
        onShoot = onShoot,
        onKeep = onKeep,
        onOwn = { naming = true },
        onStartOver = { if (bench.photos.isEmpty() && bench.edits == TemplateEdits()) onStartOver() else asking = true },
    )
    val pages = LayoutPages(bench, desk, notes, shelf, tasks, template, page)
    val progress = bench.progress

    val header = @Composable {
        ScreenHeader(
            title = "Atur susunan",
            subtitle = "${template.displayName}, ${if (progress.isComplete) "${progress.slotCount} foto" else "${progress.filled.size} dari ${progress.slotCount} foto"}",
            onBack = onBack,
            actions = {
                val missing = progress.slotCount - progress.filled.size
                TextKey(
                    text = when {
                        missing == 0 -> "Simpan"
                        onShoot != null -> "Potret"
                        else -> "Isi $missing foto"
                    },
                    onClick = {
                        when {
                            missing == 0 -> onSave()
                            onShoot != null -> onShoot(null)
                            else -> onPick(null)
                        }
                    },
                    enabled = busy == null,
                    tone = KeyTone.MAIN,
                    modifier = Modifier.padding(end = 10.dp),
                )
            },
        )
    }
    val picture = @Composable { area: Modifier ->
        Box(modifier = area, contentAlignment = Alignment.Center) {
            LayoutPicture(bench, desk, notes, enabled = busy == null, onTap = ::tapped)
            if (message != null && busy == null) ViewfinderMessage(text = message, isError = false, modifier = Modifier.align(Alignment.TopCenter).padding(top = 6.dp))
            if (busy != null) ViewfinderStatus(icon = AppIcon.TEMPLATE, text = busy, modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 10.dp))
        }
    }
    val board = @Composable {
        DeskBoard(
            pages = LayoutTab.entries.map { TabMark(it, it.label, pages.changed(it)) },
            open = desk.tab,
            onOpen = {
                desk.swapping = false
                desk.tab = it
            },
            items = pages::items,
            field = desk::field,
            onField = desk::choose,
            size = size.desk,
            reset = { tab, _ -> pages.reset(tab) },
        ) {
            DeskLine()
            UndoKey("Urungkan perubahan terakhir", enabled = bench.canUndo, onClick = bench::undo)
        }
    }

    Cover(modifier) {
        if (landscape) {
            Row(Modifier.fillMaxSize()) {
                Column(Modifier.weight(1f).fillMaxHeight()) {
                    header()
                    picture(Modifier.weight(1f).fillMaxWidth().padding(12.dp))
                }
                Column(Modifier.width(336.dp).fillMaxHeight(), verticalArrangement = Arrangement.Center) { board() }
            }
        } else {
            Column(Modifier.fillMaxSize()) {
                header()
                picture(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp))
                board()
            }
        }
        LayoutDrawer(
            visible = desk.listing,
            shelf = shelf,
            chosen = template,
            photos = bench.pictures.toSortedMap().values.toList(),
            onChoose = bench::choose,
            onDismiss = { desk.listing = false },
            side = landscape,
            gridHeight = gridHeight,
        )
        if (busy != null) Box(Modifier.fillMaxSize().untouchable())
    }

    writing?.let { LayoutWriting(bench, desk, notes, shelf.memory.captions, it, onClose = { writing = null }) }
    if (naming) {
        NameDialog(
            title = "Jadikan susunan sendiri",
            text = "Letak, bingkai, kertas, huruf, dan keterangannya masuk ke daftar Milik saya, tanpa fotonya. Nama yang sama menimpa susunan yang lama.",
            start = shelf.own.suggestedName(template),
            longest = OwnLayouts.NAME_LENGTH,
            onDone = { name ->
                naming = false
                bench.adopt(shelf.own.keep(template, bench.edits, name))
                touch.feel(Feel.DONE)
                onMessage("Tersimpan di daftar Milik saya")
            },
            onDismiss = { naming = false },
        )
    }
    if (asking) {
        AskDialog(
            title = "Mulai dari awal?",
            text = "Semua foto dan tulisan di susunan ini dilepas. Foto yang sudah ada di galeri tidak berubah.",
            confirm = "Mulai ulang",
            onConfirm = {
                asking = false
                onStartOver()
            },
            onDismiss = { asking = false },
        )
    }
}

/** Nothing below can be touched. */
private fun Modifier.untouchable(): Modifier = pointerInput(Unit) {
    awaitPointerEventScope { while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() } }
}
