package com.retrocam.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.retrocam.app.camera.CameraControlsMath
import com.retrocam.app.camera.ExposureCompensationMath
import com.retrocam.app.recipe.ColorGrade
import com.retrocam.app.recipe.ComboGroup
import com.retrocam.app.recipe.ComboSearch
import com.retrocam.app.recipe.ComboSpec
import com.retrocam.app.recipe.FavoriteCategory
import com.retrocam.app.recipe.FavoriteIds
import com.retrocam.app.recipe.FavoritesSorter
import com.retrocam.app.recipe.FlashUse
import com.retrocam.app.recipe.LookIds
import com.retrocam.app.recipe.LookPart
import com.retrocam.app.recipe.LookStrength
import com.retrocam.app.recipe.NamedLook
import com.retrocam.app.recipe.OwnCombo
import com.retrocam.app.recipe.OwnCombos
import com.retrocam.app.recipe.ShootingSetup
import com.retrocam.app.recipe.look
import com.retrocam.app.ui.kit.AskDialog
import com.retrocam.app.ui.kit.EngravedLabel
import com.retrocam.app.ui.kit.EngravedText
import com.retrocam.app.ui.kit.KeyTone
import com.retrocam.app.ui.kit.NameDialog
import com.retrocam.app.ui.kit.TextKey
import com.retrocam.app.ui.kit.rememberHeavyFling
import com.retrocam.app.ui.theme.Finish
import com.retrocam.app.ui.theme.RetroAccent
import com.retrocam.app.ui.theme.RetroTextSecondary
import kotlin.math.abs

/** One line of the list of packages. */
internal sealed interface ComboLine {
    val key: String

    class Title(val text: String) : ComboLine {
        override val key = "title $text"
    }

    /** What was put together by hand and is no package yet. */
    data object ByHand : ComboLine {
        override val key = "by hand"
    }

    /** Says how to get a package of one's own. */
    data object NoneYet : ComboLine {
        override val key = "none yet"
    }

    class Own(val combo: OwnCombo) : ComboLine {
        override val key = keyOf(combo)
    }

    class Ready(val combo: ComboSpec) : ComboLine {
        override val key = combo.id
    }

    companion object {
        /** The word above the list for the packages of the user; the others stand for the groups. */
        const val MINE = "Milik saya"
        val tabs: List<String> = listOf(MINE) + ComboGroup.entries.map { it.label }

        private fun keyOf(own: OwnCombo) = "own ${own.name}"

        /** The line that belongs to the look in use. */
        fun keyOf(named: NamedLook): String = named.own?.let(::keyOf) ?: named.combo?.id ?: ByHand.key

        /** The lines under one of the [tabs], or under all of them. */
        fun of(search: ComboSearch, own: List<OwnCombo>, favorites: FavoriteIds, tab: String?, query: String): List<ComboLine> {
            val words = ComboSearch.wordsOf(query)
            val byHand = if (words.isEmpty()) listOf(ByHand) else emptyList()
            val mine = own.filter { search.fits(it, words) }.map(::Own)
            if (tab == MINE) return byHand + mine + if (own.isEmpty() && words.isEmpty()) listOf(NoneYet) else emptyList()
            val group = ComboGroup.entries.firstOrNull { it.label == tab }
            val ready = search.find(query).filter { group == null || it.group == group }
            return when {
                group != null -> (if (words.isEmpty()) FavoritesSorter.sortCombos(ready, favorites) else ready).map(::Ready)
                // Whoever looks for something wants the best answer first, whatever group it is in.
                words.isNotEmpty() -> mine + ready.map(::Ready)
                else -> {
                    val (liked, others) = ready.partition { it.id in favorites.comboIds }
                    byHand + mine + titled("Favorit", liked) + ComboGroup.entries.flatMap { chapter -> titled(chapter.label, others.filter { it.group == chapter }) }
                }
            }
        }

        private fun titled(title: String, combos: List<ComboSpec>): List<ComboLine> = if (combos.isEmpty()) emptyList() else listOf(Title(title)) + combos.map(::Ready)
    }
}

/** What the keys under a package ask before they do anything. */
private enum class ShelfQuestion { KEEP, RENAME, REMOVE }

/**
 * All packages, found by their group or by words. The chosen one opens in its place and tells how the photo comes
 * to look and how to take it; [onSetUp] sets the camera accordingly.
 */
@Composable
internal fun ColumnScope.ComboPicker(look: LookChoice, listSize: Modifier, onSetUp: ((ShootingSetup) -> Unit)?) {
    val own = look.shelf.combos
    val search = remember(look.catalog) { ComboSearch(look.catalog) }
    var query by rememberSaveable { mutableStateOf("") }
    var tab by rememberSaveable { mutableStateOf<String?>(null) }
    var question by rememberSaveable { mutableStateOf<ShelfQuestion?>(null) }
    val lines = remember(search, own, look.favorites.comboIds, tab, query) { ComboLine.of(search, own, look.favorites, tab, query) }

    SearchField(
        query = query,
        onQueryChange = { query = it },
        placeholder = "Cari dari ${look.catalog.combos.size} paket, misalnya kucing",
        modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 2.dp),
    )
    GroupTabs(groups = ComboLine.tabs, selected = tab, label = { it }, onSelect = { tab = it })
    if (lines.isEmpty()) {
        NothingFound("Tidak ada paket yang cocok.", listSize) {
            query = ""
            tab = null
        }
    } else {
        ComboList(lines, listKey = tab.orEmpty() + query, look, search, onSetUp, onAsk = { question = it }, modifier = listSize)
    }

    val mine = look.named.own
    when (question) {
        ShelfQuestion.KEEP -> NameDialog(
            title = "Simpan jadi paket",
            text = "Kamera, lensa, film, kekuatan efek, dan racikan warna ikut tersimpan. Nama yang sama menimpa paket yang lama.",
            start = look.suggestedName,
            longest = OwnCombos.NAME_LENGTH,
            onDone = { name ->
                question = null
                look.keep(name)
                // In a group of the app nobody would see where it went.
                if (tab != null) tab = ComboLine.MINE
                query = ""
            },
            onDismiss = { question = null },
        )
        ShelfQuestion.RENAME -> if (mine != null) NameDialog(
            title = "Ganti nama paket",
            text = "Nama ini juga bisa tercetak di bawah foto pada susunan.",
            start = mine.name,
            longest = OwnCombos.NAME_LENGTH,
            confirm = "Ganti",
            onDone = { name ->
                question = null
                look.shelf.rename(mine, name)
            },
            onDismiss = { question = null },
        )
        ShelfQuestion.REMOVE -> if (mine != null) AskDialog(
            title = "Hapus paket ini?",
            text = "\"${mine.name}\" hilang dari daftar. Foto yang dibuat dengannya tidak berubah.",
            confirm = "Hapus",
            onConfirm = {
                question = null
                look.shelf.remove(mine)
            },
            onDismiss = { question = null },
        )
        null -> Unit
    }
}

@Composable
private fun ComboList(
    lines: List<ComboLine>,
    /** Changes with everything that makes another list of it. */
    listKey: String,
    look: LookChoice,
    search: ComboSearch,
    onSetUp: ((ShootingSetup) -> Unit)?,
    onAsk: (ShelfQuestion) -> Unit,
    modifier: Modifier = Modifier,
) {
    val chosen = ComboLine.keyOf(look.named)
    val state = rememberLazyListState(lines.indexOfFirst { it.key == chosen }.coerceAtLeast(0))
    var shownKey by remember { mutableStateOf(listKey) }
    var shownChoice by remember { mutableStateOf(chosen) }
    LaunchedEffect(listKey, chosen) {
        val otherList = listKey != shownKey
        val otherChoice = chosen != shownChoice
        shownKey = listKey
        shownChoice = chosen
        val place = lines.indexOfFirst { it.key == chosen }
        // The line opens downwards, so it moves up to where all of it can be read.
        if (otherChoice && place >= 0) state.animateScrollToItem(place) else if (otherList) state.scrollToItem(0)
    }
    LazyColumn(state = state, flingBehavior = rememberHeavyFling(), contentPadding = PaddingValues(bottom = 14.dp), modifier = modifier.fillMaxWidth()) {
        items(lines, key = { it.key }, contentType = { it::class }) { line ->
            val open = line.key == chosen
            when (line) {
                is ComboLine.Title -> BlockTitle(line.text)
                ComboLine.NoneYet -> Note("Belum ada paket milik Anda. Pilih kamera, lensa, dan film sesuka hati, lalu simpan dari sini.")
                ComboLine.ByHand -> ComboRow(
                    title = OWN_LOOK,
                    about = "Alat yang Anda pilih sendiri",
                    look = look,
                    ids = look.ownLook ?: look.ids,
                    gear = withExtras(search.gear.line((look.ownLook ?: look.ids) ?: NOTHING), if (open) extras(look.strength, look.grade) else null),
                    open = open,
                    onClick = look.onOwn,
                ) { GuideKeys { TextKey("Simpan jadi paket", onClick = { onAsk(ShelfQuestion.KEEP) }) } }
                is ComboLine.Own -> ComboRow(
                    title = line.combo.name,
                    about = ComboLine.MINE,
                    look = look,
                    ids = line.combo.ids,
                    gear = withExtras(search.gear.line(line.combo.ids), extras(line.combo.strength, line.combo.grade)),
                    open = open,
                    onClick = { look.onOwnCombo(line.combo) },
                ) {
                    if (!look.named.kept) ChangedLine(look, "Perbarui", "Perbarui paket ini") { look.keep(line.combo.name) }
                    GuideKeys {
                        TextKey("Ganti nama", onClick = { onAsk(ShelfQuestion.RENAME) })
                        TextKey("Hapus", onClick = { onAsk(ShelfQuestion.REMOVE) }, tone = KeyTone.QUIET)
                    }
                }
                is ComboLine.Ready -> ComboRow(
                    title = line.combo.displayName,
                    about = line.combo.suitedFor,
                    look = look,
                    ids = line.combo.look,
                    gear = search.gear.line(line.combo.look),
                    open = open,
                    onClick = { look.onCombo(line.combo) },
                    trailing = { Star(line.combo.displayName, look, FavoriteCategory.COMBO, line.combo.id) },
                ) {
                    if (!look.named.kept) ChangedLine(look, "Simpan", "Simpan jadi paket") { onAsk(ShelfQuestion.KEEP) }
                    ComboGuide(line.combo, photographing = onSetUp != null, onSetUp = onSetUp)
                }
            }
        }
    }
}

/** A whole look with its three pictures; [guide] lies below the line of the chosen one. */
@Composable
private fun ComboRow(
    title: String,
    about: String,
    look: LookChoice,
    ids: LookIds?,
    gear: String,
    open: Boolean,
    onClick: () -> Unit,
    trailing: (@Composable () -> Unit)? = null,
    guide: @Composable ColumnScope.() -> Unit,
) {
    val catalog = look.catalog
    IndexRow(
        title = title,
        subtitle = about,
        description = gear,
        selected = open,
        onClick = onClick,
        art = { EquipmentArt(catalog.cameras.firstOrNull { it.id == ids?.camera }, catalog.lenses.firstOrNull { it.id == ids?.lens }, catalog.films.firstOrNull { it.id == ids?.film }) },
        trailing = trailing ?: { Spacer(Modifier.width(14.dp)) },
        below = if (!open) null else {
            {
                val arriving = remember { Animatable(0f) }
                LaunchedEffect(arriving) { arriving.animateTo(1f, tween(220)) }
                Column(
                    modifier = Modifier.fillMaxWidth().graphicsLayer { alpha = arriving.value }.padding(start = 14.dp, end = 14.dp, top = 7.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    content = guide,
                )
            }
        },
    )
}

/** What to expect of a package and how to photograph with it. With [onSetUp] a key puts its settings on the camera. */
@Composable
internal fun ComboGuide(combo: ComboSpec, photographing: Boolean, onSetUp: ((ShootingSetup) -> Unit)? = null) {
    GuideLine("Hasil") { GuideText(combo.result) }
    if (photographing) {
        val words = combo.setup.words().joinToString(" \u00B7 ")
        if (onSetUp == null) GuideLine("Setelan") { GuideText(words) } else GuideDeed("Setelan", words, "Pasang", "Pasang setelan") { onSetUp(combo.setup) }
        GuideLine("Cara") { ComboSteps(combo) }
    }
    combo.avoid?.let { GuideLine("Hindari") { GuideText(it) } }
}

/** Says what is no longer as the package has it, with the key that keeps it so. */
@Composable
private fun ChangedLine(look: LookChoice, key: String, description: String, onKeep: () -> Unit) {
    GuideDeed("Diubah", extras(look.strength, look.grade) ?: "Efek 100%", key, description, onKeep)
}

/** The steps of a package with their numbers. */
@Composable
internal fun ComboSteps(combo: ComboSpec, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(5.dp)) {
        combo.steps.forEachIndexed { index, step ->
            Row {
                EngravedText("${index + 1}", color = RetroAccent, modifier = Modifier.width(15.dp).alignByBaseline())
                GuideText(step, Modifier.alignByBaseline())
            }
        }
    }
}

/** A word cut into the body, and what it says beside it, right below the names of the list. */
@Composable
internal fun GuideLine(label: String, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Row(modifier) {
        EngravedLabel(label, color = RetroTextSecondary, modifier = Modifier.width(74.dp).alignByBaseline())
        Box(Modifier.alignByBaseline()) { content() }
    }
}

/** A line with the key that does what it says. */
@Composable
private fun GuideDeed(label: String, text: String, key: String, description: String, onClick: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        GuideLine(label, Modifier.weight(1f)) { GuideText(text) }
        TextKey(key, onClick = onClick, modifier = Modifier.semantics { contentDescription = description })
    }
}

@Composable
internal fun GuideText(text: String, modifier: Modifier = Modifier) {
    Text(text = text, style = MaterialTheme.typography.bodySmall, color = Finish.current.ink, modifier = modifier)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GuideKeys(keys: @Composable () -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 2.dp)) { keys() }
}

/** What a look has besides its equipment, or null when there is nothing to tell. */
private fun extras(strength: LookStrength, grade: ColorGrade): String? {
    val all = strength.percent(LookPart.ALL)
    val effect = if (strength.looksLike(LookStrength.FULL)) null else if (all != 100) "Efek $all%" else "Efek diatur per alat"
    return listOfNotNull(effect, "Racikan warna sendiri".takeIf { !grade.isNeutral }).joinToString(" \u00B7 ").ifEmpty { null }
}

private fun withExtras(gear: String, extras: String?): String = if (extras == null) gear else gear + "\n" + extras

/** The settings in words. The flash and the zoom are always named, the others only when they are not as usual. */
internal fun ShootingSetup.words(films: Boolean = false): List<String> = listOfNotNull(
    if (!films) flash.label else if (flash == FlashUse.ON) "Lampu nyala" else "Lampu mati",
    "Zoom " + CameraControlsMath.formatZoom(zoom).replace(".0x", "x"),
    if (abs(light) >= 0.05f) "Cahaya " + ExposureCompensationMath.formatEv(light).removeSuffix(" EV") else null,
    if (timer > 0) "Timer $timer detik" else null,
    stamp?.let { if (it) "Cap tanggal nyala" else "Cap tanggal mati" },
)

private val NOTHING = LookIds("", "", "")
