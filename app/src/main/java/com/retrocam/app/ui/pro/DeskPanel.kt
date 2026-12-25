package com.retrocam.app.ui.pro

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.retrocam.app.camera.ProSettings
import com.retrocam.app.recipe.ColorGrade
import com.retrocam.app.recipe.CurveChannel
import com.retrocam.app.recipe.GradePresets
import com.retrocam.app.recipe.GradeSlider
import com.retrocam.app.recipe.LookStrength
import com.retrocam.app.recipe.MixerBand
import com.retrocam.app.recipe.ToneRegion
import com.retrocam.app.ui.AppIcon
import com.retrocam.app.ui.CameraMode
import com.retrocam.app.ui.CameraValues
import com.retrocam.app.ui.Dial
import com.retrocam.app.ui.DialRing
import com.retrocam.app.ui.LineIcon
import com.retrocam.app.ui.LookChoice
import com.retrocam.app.ui.PanelSize
import com.retrocam.app.ui.comboReadout
import com.retrocam.app.ui.effectReadout
import com.retrocam.app.ui.equipmentReadouts
import com.retrocam.app.ui.kit.AskDialog
import com.retrocam.app.ui.kit.EngravedLabel
import com.retrocam.app.ui.kit.Hairline
import com.retrocam.app.ui.kit.HoldKey
import com.retrocam.app.ui.kit.NameDialog
import com.retrocam.app.ui.kit.Readout
import com.retrocam.app.ui.kit.ReadoutRow
import com.retrocam.app.ui.kit.TabMark
import com.retrocam.app.ui.kit.TabStrip
import com.retrocam.app.ui.kit.pushKey
import com.retrocam.app.ui.theme.Finish
import com.retrocam.app.ui.valueReadouts
import kotlin.math.abs
import kotlin.math.roundToInt

/** One field of the desk: what the display shows and what the ring below it turns. */
private class DeskItem(
    val key: String,
    val label: String,
    val value: String,
    val changed: Boolean = false,
    val enabled: Boolean = true,
    val weight: Float = 1f,
    /** A field with a task of its own does it at once and never takes the ring. */
    val act: (() -> Unit)? = null,
    /** What another touch on the chosen field does. */
    val more: (() -> Unit)? = null,
    val opens: Boolean = false,
    val ring: @Composable (Dp) -> Unit = {},
)

/** What the desk of the camera has on top of the one for finished photos. */
@Immutable
class DeskCamera(val values: CameraValues, val aids: ViewAids, val onAids: (ViewAids) -> Unit)

/**
 * The control panel for professionals: a row of pages, the values of the open page, and the one ring that
 * turns the chosen value. As tall as [ControlPanel], because a resized viewfinder reopens the camera.
 */
@Composable
fun DeskPanel(
    desk: DeskState,
    bench: GradeBench,
    shelf: GradeShelf,
    look: LookChoice,
    onOpen: (Dial) -> Unit,
    /** Gets a sentence about the chosen value when it is touched again. */
    onHint: (String) -> Unit,
    modifier: Modifier = Modifier,
    /** Null for a finished photo; the pages of the camera are then left out. */
    camera: DeskCamera? = null,
    size: PanelSize = PanelSize.NORMAL,
) {
    val finish = Finish.current
    var naming by remember { mutableStateOf(false) }
    var asking by remember { mutableStateOf<Ask?>(null) }
    val tabs = if (camera == null) PHOTO_TABS else DeskTab.entries
    val tab = if (desk.tab in tabs) desk.tab else tabs.first()
    val pages = DeskPages(desk, bench, shelf, look, camera, onOpen, onHint, onName = { naming = true }, onAsk = { asking = it })
    val items = pages.items(tab)
    val turnable = items.filter { it.act == null }
    val chosen = turnable.firstOrNull { it.key == desk.field(tab) && it.enabled } ?: turnable.firstOrNull { it.enabled } ?: items.first()

    Column(modifier = modifier.fillMaxWidth()) {
        Hairline()
        Row(Modifier.fillMaxWidth().height(size.upperRow), verticalAlignment = Alignment.CenterVertically) {
            TabStrip(
                tabs = tabs.map { TabMark(it, it.label, pages.changed(it)) },
                selected = tab,
                onSelect = { desk.tab = it },
                height = size.upperRow,
                modifier = Modifier.weight(1f),
            )
            Box(Modifier.padding(vertical = 8.dp).width(1.dp).fillMaxHeight().background(finish.line))
            HoldKey(
                text = "A/B",
                description = "Tahan untuk melihat gambar tanpa racikan warna",
                enabled = !bench.grade.isNeutral,
                onHold = { desk.comparing = it },
                modifier = Modifier.width(44.dp).fillMaxHeight(),
            )
            Box(
                modifier = Modifier
                    .width(42.dp)
                    .fillMaxHeight()
                    .pushKey(enabled = bench.canUndo, onClick = bench::undo)
                    .semantics { contentDescription = "Urungkan perubahan warna" }
                    .alpha(if (bench.canUndo) 1f else 0.35f),
                contentAlignment = Alignment.Center,
            ) { LineIcon(AppIcon.UNDO, tint = finish.ink, modifier = Modifier.size(19.dp)) }
        }
        Hairline()
        Row(Modifier.fillMaxWidth().height(size.lowerRow), verticalAlignment = Alignment.CenterVertically) {
            // Every page scrolls for itself.
            key(tab) {
                ReadoutRow(
                    items = items.map { Readout(it.key, it.label, it.value, it.changed, it.enabled, it.weight, it.opens) },
                    selected = chosen.key,
                    onSelect = { key ->
                        val item = items.first { it.key == key }
                        when {
                            item.act != null -> item.act.invoke()
                            item.key == chosen.key -> item.more?.invoke()
                            else -> desk.choose(tab, key)
                        }
                    },
                    height = size.lowerRow,
                    dense = true,
                    // Names need more room than numbers.
                    least = if (tab == DeskTab.LOOK) 86.dp else 66.dp,
                    modifier = Modifier.weight(1f),
                )
            }
            pages.reset(tab, chosen.key)?.let { reset ->
                Box(Modifier.padding(vertical = 8.dp).width(1.dp).fillMaxHeight().background(finish.line))
                Box(
                    modifier = Modifier
                        .width(46.dp)
                        .fillMaxHeight()
                        .pushKey(enabled = reset.enabled, onClick = reset.act)
                        .semantics { contentDescription = reset.description }
                        .alpha(if (reset.enabled) 1f else 0.35f),
                    contentAlignment = Alignment.Center,
                ) { EngravedLabel(reset.label, color = finish.ink, modifier = Modifier.clearAndSetSemantics { }) }
            }
        }
        Box(Modifier.fillMaxWidth().height(size.ring)) {
            Crossfade(targetState = tab to chosen.key, animationSpec = tween(150), label = "ring") { (shownTab, key) ->
                (if (shownTab == tab) items else pages.items(shownTab)).firstOrNull { it.key == key }?.ring?.invoke(size.ring)
            }
        }
    }

    if (naming) {
        NameDialog(
            title = "Simpan racikan warna",
            text = "Beri nama yang mudah diingat. Nama yang sama menimpa yang lama.",
            start = GradePresets.nextName(shelf.own),
            onDone = { name ->
                naming = false
                shelf.onSave(name, bench.grade)
            },
            onDismiss = { naming = false },
        )
    }
    asking?.let { ask ->
        AskDialog(
            title = ask.title,
            text = ask.text,
            confirm = ask.confirm,
            onConfirm = {
                asking = null
                ask.act()
            },
            onDismiss = { asking = null },
        )
    }
}

private class Ask(val title: String, val text: String, val confirm: String, val act: () -> Unit)

/** The key beside the values: brings the page back to its normal state. */
private class PageReset(val label: String, val description: String, val enabled: Boolean, val act: () -> Unit)

/** The pages for a finished photo: nothing that belongs to a camera. */
val PHOTO_TABS: List<DeskTab> = DeskTab.entries - DeskTab.CAMERA - DeskTab.TOOLS

private class DeskPages(
    private val desk: DeskState,
    private val bench: GradeBench,
    private val shelf: GradeShelf,
    private val look: LookChoice,
    private val camera: DeskCamera?,
    private val onOpen: (Dial) -> Unit,
    private val onHint: (String) -> Unit,
    private val onName: () -> Unit,
    private val onAsk: (Ask) -> Unit,
) {
    private val grade get() = bench.grade

    fun changed(tab: DeskTab): Boolean = when (tab) {
        DeskTab.CAMERA -> camera != null && (camera.values.pro != ProSettings() || abs(camera.values.ev) >= 0.05f)
        DeskTab.LOOK -> look.strength != LookStrength.FULL
        DeskTab.PRESETS -> false
        DeskTab.TOOLS -> camera?.aids?.any == true
        else -> tab.grade?.changes(grade) == true
    }

    /** On the page of the camera the [chosen] value goes back first; when it is automatic already, all of them do. */
    fun reset(tab: DeskTab, chosen: String): PageReset? = when (tab) {
        DeskTab.CAMERA -> camera?.values?.let { values ->
            val dial = Dial.entries.firstOrNull { it.name == chosen }
            val own = dial?.pro?.takeIf { !values.pro.isAuto(it) }
            when {
                own != null -> PageReset("Auto", "Kembalikan ${own.label} ke otomatis", true) { values.onPro(values.pro.withAuto(own)) }
                dial == Dial.LIGHT && abs(values.ev) >= 0.05f -> PageReset("Auto", "Kembalikan EV ke nol", true) { values.onEv(0f) }
                else -> PageReset("Auto", "Kembalikan semua ke otomatis", changed(tab)) {
                    values.onPro(ProSettings())
                    values.onEv(0f)
                }
            }
        }
        DeskTab.LOOK, DeskTab.TOOLS, DeskTab.PRESETS, DeskTab.LUT -> null
        else -> tab.grade?.let { page -> PageReset("Nol", "Kembalikan halaman ${tab.label} ke nol", page.changes(grade)) { bench.change("reset_$tab", page.reset(grade)) } }
    }

    fun items(tab: DeskTab): List<DeskItem> = when (tab) {
        DeskTab.CAMERA -> camera?.let { dials(valueReadouts(CameraMode.PRO, look, it.values).filter { item -> item.key != Dial.EFFECT }) }.orEmpty()
        DeskTab.LOOK -> dials(equipmentReadouts(look) + effectReadout(look.strength) + if (camera == null) listOf(comboReadout(look)) else emptyList())
        DeskTab.LIGHT, DeskTab.COLOR, DeskTab.DETAIL -> GradeSlider.of(checkNotNull(tab.grade)).map { number(GradeNumbers.of(it)) }
        DeskTab.MIXER -> mixer()
        DeskTab.WHEELS -> wheels()
        DeskTab.CURVES -> curves()
        DeskTab.LUT -> tables()
        DeskTab.PRESETS -> presets()
        DeskTab.TOOLS -> camera?.let { tools(it.aids, it.onAids) }.orEmpty()
    }

    private fun dials(readouts: List<Readout<Dial>>): List<DeskItem> = readouts.map { item ->
        DeskItem(
            key = item.key.name,
            label = item.label,
            value = item.value,
            changed = item.changed,
            enabled = item.enabled,
            weight = if (item.key == Dial.CAMERA || item.key == Dial.COMBO) 1.35f else 1f,
            // The light meter has no ring; a touch follows it.
            act = if (item.key == Dial.LIGHT && camera?.values?.pro?.fullyManual == true) ({ onOpen(item.key) }) else null,
            more = { onOpen(item.key) },
            opens = item.opens,
            ring = { height -> DialRing(item.key, look, camera?.values, onOpen, height = height) },
        )
    }

    private fun number(number: GradeNumber): DeskItem {
        val value = number.read(grade)
        return DeskItem(
            key = number.key,
            label = number.label,
            value = number.text(value),
            changed = abs(value - number.rest) > 0.004f,
            weight = roomFor(number.label),
            more = { onHint(number.hint) },
            ring = { height -> NumberRing(number, value, { bench.change(number.key, number.write(bench.grade, it)) }, height) },
        )
    }

    private fun mixer(): List<DeskItem> = listOf(
        DeskItem(
            key = "band",
            label = "Warna",
            value = desk.band.label,
            weight = 1.15f,
            more = { onHint("Ketuk gambar untuk memilih warna di tempat itu") },
            ring = { height -> WordRing("Warna yang diatur", MixerBand.entries.map { it.label }, desk.band.ordinal, { desk.band = MixerBand.entries[it] }, height, step = 104.dp, endless = true) },
        ),
        // The place of a value stays the same for every colour, so changing the colour keeps the field.
    ) + GradeNumbers.of(desk.band).mapIndexed { place, number -> renamed(number(number), MIXER_KEYS[place]) }

    private fun wheels(): List<DeskItem> {
        val region = desk.region
        val shift = grade.wheel(region)
        val hue = WheelMath.hue(shift) ?: desk.direction(region)
        val turned = WheelMath.strength(shift) > 0.004f
        val numbers = GradeNumbers.of(region, desk.direction(region))
        return listOf(
            DeskItem(
                key = "region",
                label = "Bagian",
                value = region.label,
                more = { onHint("Setiap roda mewarnai satu bagian gambar") },
                ring = { height -> WordRing("Bagian gambar", ToneRegion.entries.map { it.label }, region.ordinal, { desk.region = ToneRegion.entries[it] }, height, step = 104.dp) },
            ),
            DeskItem(
                key = "hue",
                label = "Arah",
                value = if (turned) WheelMath.word(hue) else "-",
                changed = turned,
                more = { onHint("Ke warna apa bagian ini digeser") },
                ring = { height ->
                    HueRing(hue, { next ->
                        desk.point(region, next)
                        val now = bench.grade.wheel(region)
                        // Turning a wheel that still stands in its middle has to show something.
                        val strength = WheelMath.strength(now).let { if (it < 0.004f) FIRST_STRENGTH else it }
                        bench.change("${region.name}_hue", bench.grade.withWheel(region, WheelMath.at(next, strength, now.luminance)))
                    }, height)
                },
            ),
            renamed(number(numbers[0]), "strength"),
            renamed(number(numbers[1]), "light"),
            number(GradeNumbers.of(GradeSlider.BALANCE)),
        )
    }

    private fun curves(): List<DeskItem> = listOf(
        DeskItem(
            key = "channel",
            label = "Kanal",
            value = desk.channel.label,
            more = { onHint("RGB mengubah terang, tiga lainnya mengubah warna") },
            ring = { height -> WordRing("Kanal kurva", CurveChannel.entries.map { it.label }, desk.channel.ordinal, { desk.channel = CurveChannel.entries[it] }, height, step = 104.dp) },
        ),
    ) + GradeNumbers.of(desk.channel).mapIndexed { place, number -> renamed(number(number), curveKey(place)) }

    private fun tables(): List<DeskItem> {
        val names = listOf(NOTHING) + shelf.tables.map { it.name }
        val table = shelf.tables.firstOrNull { it.id == grade.lut }
        val place = shelf.tables.indexOf(table) + 1
        return listOf(
            DeskItem(
                key = "table",
                label = "Tabel",
                value = table?.name ?: if (grade.lut != null) "Hilang" else NOTHING,
                changed = grade.lut != null,
                weight = 1.6f,
                more = { onHint("Tabel warna dari berkas .cube, dipasang di atas semua racikan") },
                ring = { height ->
                    WordRing("Tabel warna", names, place, { index ->
                        bench.change("table", bench.grade.copy(lut = shelf.tables.getOrNull(index - 1)?.id, lutAmount = 1f))
                    }, height, step = 150.dp, endless = false, onOpen = if (shelf.tables.isEmpty()) ({ shelf.onImport(bench) }) else null)
                },
            ),
            DeskItem(
                key = "table_amount",
                label = "Kuat",
                value = if (grade.lut == null) "-" else "${(grade.lutAmount * 100f).roundToInt()}%",
                enabled = grade.lut != null,
                more = { onHint("Seberapa banyak tabel warna dipakai") },
                ring = { height -> AmountRing("Kekuatan tabel", grade.lutAmount, { bench.change("table_amount", bench.grade.copy(lutAmount = it)) }, height) },
            ),
            DeskItem(key = "import", label = "Impor", value = ".cube", act = { shelf.onImport(bench) }),
            DeskItem(
                key = "table_delete",
                label = "Hapus",
                value = "Tabel",
                enabled = table != null,
                act = {
                    if (table != null) onAsk(
                        Ask("Hapus tabel ${table.name}?", "Foto yang sudah jadi tidak berubah. Berkas .cube di HP tetap ada.", "Hapus") {
                            bench.change("table", bench.grade.copy(lut = null, lutAmount = 1f))
                            shelf.onDeleteTable(table)
                        },
                    )
                },
            ),
        )
    }

    private fun presets(): List<DeskItem> {
        val place = shelf.all.indexOfFirst { it.grade == bench.base }
        val preset = shelf.all.getOrNull(place)
        val free = !bench.base.isNeutral && preset == null
        val names = listOf(if (free) "Racikan sendiri" else NOTHING) + shelf.all.map { it.name }
        return listOf(
            DeskItem(
                key = "preset",
                label = "Pilihan",
                value = names[place + 1],
                changed = !bench.base.isNeutral,
                weight = 1.6f,
                more = { onHint(preset?.about?.ifEmpty { null } ?: "Putar cincin untuk mencoba racikan yang sudah jadi") },
                ring = { height ->
                    WordRing("Racikan warna", names, place + 1, { index ->
                        val next = shelf.all.getOrNull(index - 1)
                        bench.change("preset", next?.grade ?: ColorGrade.NEUTRAL)
                        next?.about?.takeIf { it.isNotEmpty() }?.let(onHint)
                    }, height, step = 150.dp)
                },
            ),
            DeskItem(
                key = "preset_amount",
                label = "Kuat",
                value = "${(bench.amount * 100f).roundToInt()}%",
                changed = bench.amount != 1f,
                enabled = !bench.base.isNeutral,
                more = { onHint("Melemahkan atau menguatkan seluruh racikan warna") },
                ring = { height -> AmountRing("Kekuatan racikan", bench.amount, bench::changeAmount, height, most = GradeBench.MOST) },
            ),
            DeskItem(key = "preset_save", label = "Simpan", value = "Baru", enabled = !grade.isNeutral, act = onName),
            DeskItem(
                key = "preset_delete",
                label = "Hapus",
                value = "Simpanan",
                enabled = preset != null && preset in shelf.own,
                act = {
                    if (preset != null) onAsk(Ask("Hapus racikan ${preset.name}?", "Warna yang sedang dipakai tidak berubah.", "Hapus") { shelf.onDelete(preset) })
                },
            ),
        )
    }

    private fun tools(aids: ViewAids, onAids: (ViewAids) -> Unit): List<DeskItem> {
        fun <T> choice(key: String, label: String, hint: String, entries: List<T>, now: T, usual: T, word: (T) -> String, change: (T) -> ViewAids) = DeskItem(
            key = key,
            label = label,
            value = word(now),
            changed = now != usual,
            weight = roomFor(label),
            more = { onHint(hint) },
            ring = { height -> WordRing(label, entries.map(word), entries.indexOf(now).coerceAtLeast(0), { onAids(change(entries[it])) }, height) },
        )
        val onOff = listOf(false, true)
        val word = { on: Boolean -> if (on) "Nyala" else "Mati" }
        return listOf(
            choice("histogram", "Histogram", "Sebaran gelap ke terang di seluruh gambar", onOff, aids.histogram, false, word) { aids.copy(histogram = it) },
            choice("zebra", "Zebra", "Garis miring di bagian yang terlalu terang", ZebraLevel.entries, aids.zebra, ZebraLevel.OFF, { it.label }) { aids.copy(zebra = it) },
            choice("peaking", "Fokus", "Tepi benda yang tajam diberi warna", PeakingMode.entries, aids.peaking, PeakingMode.AUTO, { it.label }) { aids.copy(peaking = it) },
            choice("magnifier", "Kaca", "Memperbesar gambar untuk memeriksa ketajaman. Ketuk gambar untuk pindah tempat", Magnifier.entries, aids.magnifier, Magnifier.OFF, { it.label }) { aids.copy(magnifier = it) },
            choice("zones", "Zona", "Ungu dan biru: gelap. Hijau dan merah muda: pas. Kuning dan merah: terang", onOff, aids.falseColour, false, word) { aids.copy(falseColour = it) },
            choice("level", "Datar", "Garis yang menunjukkan apakah HP sudah lurus", onOff, aids.level, false, word) { aids.copy(level = it) },
            choice("grid", "Garis", "Garis bantu untuk menata gambar", listOf(null) + GridKind.entries, aids.grid, null, { it?.label ?: NOTHING }) { aids.copy(grid = it) },
        )
    }

    /** The same field under a name that does not depend on the chosen colour, part, or channel. */
    private fun renamed(item: DeskItem, key: String) =
        DeskItem(key, item.label, item.value, item.changed, item.enabled, item.weight, item.act, item.more, item.opens, item.ring)
}

/** The field of the curve page that belongs to a point of the curve. */
fun curveKey(place: Int): String = "point_$place"

/** Seven letters fit into a usual field; longer names get more room, so none is cut off. */
private fun roomFor(label: String): Float = (label.length * 0.135f + 0.09f).coerceAtLeast(1f)

private const val NOTHING = "Tanpa"
private const val FIRST_STRENGTH = 0.25f
private val MIXER_KEYS = listOf("band_hue", "band_saturation", "band_light")
