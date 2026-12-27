package com.retrocam.app.ui.layout

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.retrocam.app.template.InfoEdit
import com.retrocam.app.template.InfoField
import com.retrocam.app.template.InfoStyle
import com.retrocam.app.template.PageFormat
import com.retrocam.app.template.PageHold
import com.retrocam.app.template.PagePick
import com.retrocam.app.template.PaperKind
import com.retrocam.app.template.PhotoTemplate
import com.retrocam.app.template.SeamStyle
import com.retrocam.app.template.SlotEdit
import com.retrocam.app.template.SlotTone
import com.retrocam.app.template.TemplateEdits
import com.retrocam.app.template.TemplatePage
import com.retrocam.app.template.TemplateSeam
import com.retrocam.app.template.TemplateSeams
import com.retrocam.app.template.TextEdit
import com.retrocam.app.template.TextFont
import com.retrocam.app.template.TextSide
import com.retrocam.app.ui.kit.DeskItem
import com.retrocam.app.ui.kit.DeskReset
import com.retrocam.app.ui.kit.EngravedLabel
import com.retrocam.app.ui.kit.NameRing
import com.retrocam.app.ui.kit.Swatch
import com.retrocam.app.ui.kit.SwatchRing
import com.retrocam.app.ui.kit.TurnRing
import com.retrocam.app.ui.kit.ValueRing
import com.retrocam.app.ui.kit.WordRing
import com.retrocam.app.ui.kit.perCent
import com.retrocam.app.ui.kit.roomFor
import kotlin.math.abs
import kotlin.math.round
import kotlin.math.roundToInt

/** What the desk cannot do by itself. */
class LayoutTasks(
    /** Says something about a value that was touched twice. */
    val onHint: (String) -> Unit,
    /** Writes the words with a number, or new ones for null. */
    val onWrite: (Int?) -> Unit,
    /** Opens the list of layouts. */
    val onList: () -> Unit,
    /** Takes a photo of the phone for a place. */
    val onPick: (Int) -> Unit,
    /** Takes a new photo for a place; null where there is no camera. */
    val onShoot: ((Int) -> Unit)?,
    /** Puts one photo into the gallery by itself; null where all of them are there already. */
    val onKeep: ((Int) -> Unit)?,
    /** Makes a layout of the user's own out of the page. */
    val onOwn: () -> Unit,
    val onStartOver: () -> Unit,
)

/** The values on each page of the desk of the layouts, and what their rings change. */
internal class LayoutPages(
    private val bench: LayoutBench,
    private val desk: LayoutDesk,
    private val notes: LayoutNotes,
    private val shelf: LayoutShelf,
    private val tasks: LayoutTasks,
    private val template: PhotoTemplate,
    private val page: PhotoTemplate,
) {
    private val edits get() = bench.edits

    /** The arranged page without any change to its photos, for what they were designed to be. */
    private val designed = TemplatePage.arrange(template, edits.copy(slots = emptyMap()))
    private val place = desk.photo.coerceIn(page.slots.indices)
    private val index = desk.words.coerceIn(0, (page.texts.size - 1).coerceAtLeast(0))

    fun changed(tab: LayoutTab): Boolean = when (tab) {
        LayoutTab.LAYOUT -> edits.format != null || edits.seam != null || edits.seamShift != 0f
        LayoutTab.PHOTO -> edits.slots.any { (_, edit) -> edit != SlotEdit() }
        LayoutTab.WORDS -> edits.added.isNotEmpty() || edits.texts.any { (_, edit) -> edit != TextEdit() }
        LayoutTab.INFO -> edits.info != InfoEdit()
        LayoutTab.PAGE -> edits.background != null || edits.paper != null || edits.backdrop != null
    }

    fun reset(tab: LayoutTab): DeskReset = when (tab) {
        LayoutTab.LAYOUT -> back("Kembalikan seluruh susunan seperti semula", edits.asDesigned())
        LayoutTab.PHOTO -> back("Kembalikan foto ini seperti semula", edits.copy(slots = edits.slots - place, lifted = edits.lifted - place))
        // What was written stays; only its place and its lettering go back.
        LayoutTab.WORDS -> back("Kembalikan bentuk tulisan ini seperti semula", edits.copy(texts = edits.texts + (index to TextEdit(text = edits.text(index).text))))
        LayoutTab.INFO -> back("Kembalikan keterangan seperti semula", edits.copy(info = InfoEdit()))
        LayoutTab.PAGE -> back("Kembalikan latar seperti semula", edits.copy(background = null, paper = null, backdrop = null))
    }

    private fun back(description: String, next: TemplateEdits) = DeskReset("Semula", description, enabled = !same(next, edits)) { bench.change("reset", next) }

    /** An empty change is no change. */
    private fun same(a: TemplateEdits, b: TemplateEdits): Boolean = plain(a) == plain(b)

    private fun plain(edits: TemplateEdits) = edits.copy(slots = edits.slots.filterValues { it != SlotEdit() }, texts = edits.texts.filterValues { it != TextEdit() })

    fun items(tab: LayoutTab): List<DeskItem> = when (tab) {
        LayoutTab.LAYOUT -> layout()
        LayoutTab.PHOTO -> photo()
        LayoutTab.WORDS -> words()
        LayoutTab.INFO -> info()
        LayoutTab.PAGE -> paper()
    }

    private fun layout(): List<DeskItem> {
        val alike = shelf.around(template) { it.slots.size == template.slots.size }
        val seam = template.seam
        return listOfNotNull(
            DeskItem(
                key = "layout",
                label = "Susunan",
                value = template.displayName,
                weight = 1.8f,
                opens = true,
                more = tasks.onList,
                ring = { height ->
                    NameRing(
                        label = "Susunan dengan ${template.slots.size} foto",
                        names = remember(alike) { alike.map { it.displayName } },
                        selected = alike.indexOfFirst { it.id == template.id }.coerceAtLeast(0),
                        onSelect = { bench.choose(alike[it]) },
                        height = height,
                        onOpen = tasks.onList,
                    )
                },
            ),
            DeskItem("random", "Coba", "Acak", enabled = alike.size > 1, act = { alike.filter { it.id != template.id }.randomOrNull()?.let(bench::choose) }),
            choice("format", "Bentuk", "Bentuk gambar yang jadi. Selain Asli, kertasnya dilebarkan", PageFormat.entries, edits.format ?: template.format, template.format, { it.label }, step = 84.dp) { format ->
                bench.change("format", edits.copy(format = format.takeIf { it != template.format }))
            },
            seam?.let {
                choice("seam", "Batas", "Cara dua foto bertemu", SeamStyle.entries, edits.seam ?: seam.style, seam.style, { it.label }) { style ->
                    bench.change("seam", edits.copy(seam = style.takeIf { it != seam.style }))
                }
            },
            seam?.let(::seamShift),
            DeskItem("own", "Jadikan", "Milik saya", weight = 1.4f, act = tasks.onOwn),
            DeskItem("restart", "Mulai", "Ulang", act = tasks.onStartOver),
        )
    }

    /** How much of the picture belongs to the first photo. */
    private fun seamShift(seam: TemplateSeam): DeskItem {
        val across = TemplateSeams.across(template, seam).toFloat()
        val middle = (seam.from + seam.to) / 2f
        fun share(shift: Float) = (middle + TemplateSeams.clampShift(template, shift)) / across
        return number(
            key = SEAM_SHIFT,
            label = "Bagian",
            hint = "Seberapa banyak tempat untuk foto pertama. Garisnya juga bisa digeser di gambar",
            value = share(edits.seamShift),
            rest = middle / across,
            range = share(-across)..share(across),
        ) { bench.change(SEAM_SHIFT, edits.copy(seamShift = TemplateSeams.clampShift(template, it * across - middle))) }
    }

    private fun photo(): List<DeskItem> {
        val count = page.slots.size
        val slot = page.slots[place]
        val edit = edits.of(place)
        val photo = bench.photos[place]
        val joined = template.seam != null
        val tone = designed.slots[place].tone
        fun change(key: String, next: SlotEdit) = bench.change("${key}_$place", edits.with(place, next))
        return listOfNotNull(
            DeskItem("photo", "Foto", "${place + 1}/$count", more = { tasks.onHint("Foto yang sedang diatur. Bisa juga diketuk di gambar") }) { height ->
                WordRing("Foto yang diatur", (1..count).map { "$it" }, place, { desk.pick(PagePick.Photo(it)) }, height, step = 72.dp)
            }.takeIf { count > 1 },
            DeskItem("pick", if (photo == null) "Isi" else "Ganti", "Galeri", act = { tasks.onPick(place) }),
            tasks.onShoot?.let { shoot -> DeskItem("shoot", if (photo == null) "Isi" else "Ulang", "Potret", act = { shoot(place) }) },
            DeskItem("swap", "Tukar", if (desk.swapping) "Pilih" else "Tempat", changed = desk.swapping, enabled = photo != null, act = ::swap).takeIf { count > 1 },
            choice("hold", "Geser", "Apa yang ikut bergerak saat foto digeser di gambar", listOf(false, true), bench.framed(desk), template.loose, { if (it) "Bingkai" else "Isi foto" }) {
                desk.framed = it
            }.takeIf { !joined },
            number("zoom", "Zoom", "Memperbesar foto di dalam bingkainya", edit.zoom, rest = 1f, range = 1f..SlotEdit.MAX_ZOOM, enabled = photo != null) { zoom ->
                if (photo != null) bench.change("zoom_$place", PageHold.Content(place, photo.aspect).moved(template, edits, 0f, 0f, sizeBy = zoom / edits.of(place).zoom))
            },
            number("size", "Ukuran", "Besar bingkai foto ini", edit.move.size, rest = 1f, range = SlotEdit.SIZES) {
                change("size", edits.of(place).let { now -> now.copy(move = now.move.copy(size = it)) })
            }.takeIf { !joined },
            turn("turn", slot.rotation + edit.move.turn, slot.rotation) {
                change("turn", edits.of(place).let { now -> now.copy(move = now.move.copy(turn = it - slot.rotation)) })
            }.takeIf { !joined },
            choice("tone", "Cetak", "Foto ini dicetak berwarna, hitam putih, atau cokelat tua", SlotTone.entries, edit.tone ?: tone, tone, ::word, step = 132.dp) {
                change("tone", edits.of(place).copy(tone = it.takeIf { it != tone }))
            },
            number("light", "Terang", "Mencerahkan atau menggelapkan foto ini saja", edit.light - 1f, rest = 0f, range = (SlotEdit.LIGHTS.start - 1f)..(SlotEdit.LIGHTS.endInclusive - 1f)) {
                change("light", edits.of(place).copy(light = 1f + it))
            },
            choice("snap", "Pas", "Menarik benda ke tempat yang rapi saat digeser", listOf(false, true), desk.snapping, true, ::onOff) { desk.snapping = it },
            tasks.onKeep?.let { keep -> DeskItem("keep", "Simpan", "Satuan", enabled = photo?.own == true, act = { keep(place) }) },
        )
    }

    /** Two photos change at once; with more of them the other one has to be shown. */
    private fun swap() {
        if (page.slots.size == 2) {
            bench.swap(0, 1)
            return
        }
        desk.swapping = !desk.swapping
        if (desk.swapping) tasks.onHint("Ketuk foto lain untuk bertukar tempat")
    }

    private fun words(): List<DeskItem> {
        val add = DeskItem("add", "Tambah", "Tulisan", act = { tasks.onWrite(null) }) { RingNote("Belum ada tulisan di susunan ini") }
        val designed = page.texts.getOrNull(index) ?: return listOf(add)
        val edit = edits.text(index)
        val own = index >= template.texts.size
        val font = edit.font ?: designed.font
        fun change(key: String, next: TextEdit) = bench.change("${key}_$index", edits.withText(index, next))
        return listOfNotNull(
            DeskItem(
                key = "words",
                label = "Tulisan",
                value = said(index),
                changed = edit.written != null,
                weight = 1.7f,
                more = { tasks.onWrite(index) },
                ring = { height ->
                    NameRing("Tulisan yang diatur", page.texts.indices.map(::said), index, { desk.pick(PagePick.Words(it)) }, height = height, endless = false, onOpen = { tasks.onWrite(index) })
                },
            ),
            DeskItem("write", "Isi", "Tulis", act = { tasks.onWrite(index) }),
            DeskItem("font", "Huruf", font.label, changed = edit.font != null, weight = 1.3f, more = { tasks.onHint("Bentuk huruf tulisan ini") }) { height ->
                val fonts = remember(designed.font) { TextFont.entries.filter { it != TextFont.DIGITS || designed.font == TextFont.DIGITS } }
                NameRing(
                    label = "Huruf",
                    names = remember(fonts) { fonts.map { it.label } },
                    selected = fonts.indexOf(font),
                    onSelect = { change("font", edits.text(index).copy(font = fonts[it].takeIf { it != designed.font })) },
                    step = 148.dp,
                    height = height,
                    styles = remember(fonts) { fonts.map { TextStyle(fontFamily = CaptionFonts.of(it), fontWeight = CaptionFonts.weight(it), fontSize = 19.sp) } },
                )
            },
            number("text_size", "Ukuran", "Besar huruf", edit.move.size, rest = 1f, range = TextEdit.SIZES) {
                change("text_size", edits.text(index).let { now -> now.copy(move = now.move.copy(size = it)) })
            },
            colour("text_color", "Warna", "Warna tulisan", designed.color, edit.color, InkColours) { change("text_color", edits.text(index).copy(color = it)) },
            choice("align", "Rata", "Ke sisi mana tulisan dirapatkan", TextSide.entries, edit.align ?: designed.align, designed.align, { it.label }) {
                change("align", edits.text(index).copy(align = it.takeIf { it != designed.align }))
            },
            turn("text_turn", designed.rotation + edit.move.turn, designed.rotation) {
                change("text_turn", edits.text(index).let { now -> now.copy(move = now.move.copy(turn = it - designed.rotation)) })
            },
            add,
            if (own) {
                DeskItem("text_delete", "Hapus", "Tulisan", act = {
                    bench.change("text_delete", edits.withoutAdded(template, index))
                    desk.pick(PagePick.Words((index - 1).coerceAtLeast(0)))
                })
            } else {
                choice("text_shown", "Tampil", "Tulisan yang tidak ditampilkan tidak ikut dicetak", listOf(false, true), !edit.hidden, true, ::yesNo) { change("text_shown", edits.text(index).copy(hidden = !it)) }
            },
        )
    }

    /** The words with a number in one short line. */
    private fun said(index: Int): String {
        val words = page.texts[index]
        return (edits.text(index).written ?: notes.credit.fill(words.hint ?: words.text)).replace('\n', ' ').ifBlank { "Kosong" }
    }

    private fun info(): List<DeskItem> {
        val info = page.info
        val now = edits.info
        val usual = template.info?.fields ?: InfoField.USUAL
        val fields = now.fields ?: usual
        return listOf(
            choice("shown", "Tampil", "Nama kamera, lensa, dan film di bawah foto", listOf(false, true), info != null, template.info != null, ::yesNo) {
                bench.change("shown", edits.copy(info = edits.info.copy(shown = it.takeIf { it != (template.info != null) })))
            },
            DeskItem("style", "Gaya", info?.style?.label ?: "-", changed = now.style != null, enabled = info != null, weight = 1.5f, more = { tasks.onHint("Cara keterangan ditulis") }) { height ->
                val styles = InfoStyle.entries
                NameRing(
                    label = "Gaya keterangan",
                    names = remember { styles.map { it.label } },
                    selected = styles.indexOf(info?.style).coerceAtLeast(0),
                    onSelect = { bench.change("style", edits.copy(info = edits.info.copy(style = styles[it].takeIf { it != template.info?.style }))) },
                    step = 142.dp,
                    height = height,
                )
            },
        ) + InfoField.entries.map { field ->
            // A photo made elsewhere has no film, and nobody wants an empty place for it.
            val known = notes.credit.of(field) != null
            DeskItem(field.name, field.label, if (known) yesNo(field in fields) else "-", changed = (field in fields) != (field in usual), enabled = info != null && known, weight = roomFor(field.label), act = {
                val told = edits.info.fields ?: usual
                val next = if (field in told) told - field else told + field
                bench.change("fields", edits.copy(info = edits.info.copy(fields = next.takeIf { it != usual })))
            })
        } + listOf(
            colour("info_color", "Warna", "Warna keterangan", template.info?.color ?: page.info?.color ?: TemplatePage.DARK_INK, now.color, InkColours, enabled = info != null) {
                bench.change("info_color", edits.copy(info = edits.info.copy(color = it)))
            },
            number("info_size", "Ukuran", "Besar keterangan", now.move.size, rest = 1f, range = InfoEdit.SIZES, enabled = info != null) {
                bench.change("info_size", edits.copy(info = edits.info.let { info -> info.copy(move = info.move.copy(size = it)) }))
            },
        )
    }

    private fun paper(): List<DeskItem> {
        val blurred = page.backdrop != null
        return listOf(
            colour("background", "Warna", "Warna kertas di belakang foto", template.background, edits.background, PageColours) { bench.change("background", edits.copy(background = it)) },
            choice("paper", "Kertas", "Pola dan serat kertas", PaperKind.entries, edits.paper ?: template.paper.kind, template.paper.kind, { it.label }, step = 128.dp) {
                bench.change("paper", edits.copy(paper = it.takeIf { it != template.paper.kind }))
            },
            choice("blur", "Foto buram", "Foto pertama yang besar dan buram di belakang semuanya", listOf(false, true), blurred, template.backdrop != null, ::yesNo) {
                bench.change("blur", edits.copy(backdrop = it.takeIf { it != (template.backdrop != null) }))
            },
        )
    }

    /** A few words to choose from. */
    private fun <T> choice(key: String, label: String, hint: String, entries: List<T>, now: T, usual: T, word: (T) -> String, step: Dp = 116.dp, onChange: (T) -> Unit) = DeskItem(
        key = key,
        label = label,
        value = word(now),
        changed = now != usual,
        weight = roomFor(label),
        more = { tasks.onHint(hint) },
        ring = { height -> WordRing(label, entries.map(word), entries.indexOf(now).coerceAtLeast(0), { onChange(entries[it]) }, height, step = step) },
    )

    private fun number(key: String, label: String, hint: String, value: Float, rest: Float, range: ClosedFloatingPointRange<Float>, enabled: Boolean = true, onChange: (Float) -> Unit): DeskItem {
        val text = perCent(value, plus = range.start < 0f)
        return DeskItem(
            key = key,
            label = label,
            value = "$text%",
            changed = abs(value - rest) > 0.004f,
            enabled = enabled,
            more = { tasks.onHint(hint) },
            ring = { height -> ValueRing(label, value, "$text persen", range, rest, onChange, height) },
        )
    }

    private fun turn(key: String, degrees: Float, rest: Float, onChange: (Float) -> Unit): DeskItem {
        // Two fingers can turn something round and round; the ring knows one turn only.
        val shown = degrees - 360f * round(degrees / 360f)
        return DeskItem(
            key = key,
            label = "Miring",
            value = "${shown.roundToInt()}°",
            changed = abs(degrees - rest) > 0.4f,
            more = { tasks.onHint("Kemiringan dalam derajat. Dua jari di gambar juga bisa memutarnya") },
            ring = { height -> TurnRing("Kemiringan", shown, onChange, height, rest = rest) },
        )
    }

    /** Colours by name: the designed one first, and those of the photos last. */
    private fun colour(key: String, label: String, hint: String, designed: String, now: String?, colours: List<Pair<String, String>>, enabled: Boolean = true, onChange: (String?) -> Unit): DeskItem {
        val photos = bench.palette.mapIndexed { i, color -> "Dari foto ${i + 1}" to "#%06X".format(color and 0xFFFFFF) }
        val known = colours + photos
        // Colours of photos that were replaced in the meantime.
        val others = listOfNotNull(now?.takeIf { hex -> known.none { it.second == hex } }?.let { "Pilihan" to it })
        val all = known + others
        val chosen = if (now == null) 0 else all.indexOfFirst { it.second == now } + 1
        return DeskItem(
            key = key,
            label = label,
            value = if (chosen == 0) "Asli" else all[chosen - 1].first,
            changed = now != null,
            enabled = enabled,
            weight = 1.3f,
            more = { tasks.onHint(hint) },
            ring = { height ->
                val swatches = remember(all, designed) { listOf(Swatch("Asli", paint(designed))) + all.map { (name, hex) -> Swatch(name, paint(hex)) } }
                SwatchRing(hint, swatches, chosen, { onChange(all.getOrNull(it - 1)?.second) }, height = height)
            },
        )
    }

    companion object {
        const val SEAM_SHIFT = "seam_shift"

        private fun yesNo(yes: Boolean) = if (yes) "Ya" else "Tidak"
        private fun onOff(on: Boolean) = if (on) "Nyala" else "Mati"
        private fun word(tone: SlotTone) = when (tone) {
            SlotTone.COLOUR -> "Berwarna"
            SlotTone.MONO -> "Hitam putih"
            SlotTone.SEPIA -> "Sepia"
        }
    }
}

/** In place of a ring that has nothing to turn. */
@Composable
private fun RingNote(text: String) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { EngravedLabel(text) }
}

/** Paper that suits photos. */
private val PageColours = listOf(
    "Putih" to "#FFFFFF",
    "Krem" to "#F4EFE6",
    "Kraft" to "#C9A77C",
    "Abu muda" to "#D9D8D3",
    "Hitam" to "#111111",
    "Arang" to "#2B2926",
    "Merah muda" to "#F2D5D9",
    "Persik" to "#F4C9A8",
    "Kuning mentega" to "#F6E3A1",
    "Hijau pucat" to "#BFD3B4",
    "Biru langit" to "#BFD9EA",
    "Ungu pucat" to "#D3C8E6",
    "Merah bata" to "#A6402E",
    "Hijau botol" to "#23443A",
    "Biru malam" to "#1C2A44",
    "Cokelat" to "#5A3A28",
)

/** Colours of pens and of printing ink. */
private val InkColours = listOf(
    "Tinta" to TemplatePage.DARK_INK,
    "Putih" to "#FFFFFF",
    "Krem" to TemplatePage.LIGHT_INK,
    "Merah" to "#C8321F",
    "Jingga" to "#E8622A",
    "Kuning" to "#F2C230",
    "Hijau" to "#2F6B4F",
    "Biru" to "#2C5AA0",
    "Ungu" to "#6A4A9C",
    "Merah muda" to "#E58CA3",
    "Cokelat" to "#6B4630",
    "Abu" to "#8A8580",
)
