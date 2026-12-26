package com.retrocam.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.retrocam.app.recipe.CameraGroup
import com.retrocam.app.recipe.CameraNames
import com.retrocam.app.recipe.CameraNotes
import com.retrocam.app.recipe.CameraSearchFilter
import com.retrocam.app.recipe.CameraSpec
import com.retrocam.app.recipe.ComboSpec
import com.retrocam.app.recipe.FavoriteCategory
import com.retrocam.app.recipe.FavoritesSorter
import com.retrocam.app.recipe.FilmGroup
import com.retrocam.app.recipe.FilmSpec
import com.retrocam.app.recipe.LensGroup
import com.retrocam.app.recipe.LensSpec
import com.retrocam.app.recipe.RecipeCatalog
import com.retrocam.app.ui.kit.Drawer
import com.retrocam.app.ui.kit.KeyTone
import com.retrocam.app.ui.kit.TextKey
import com.retrocam.app.ui.kit.pushKey
import com.retrocam.app.ui.kit.rememberHeavyFling
import com.retrocam.app.ui.theme.RetroAccent
import com.retrocam.app.ui.theme.RetroTextSecondary

enum class PickerTab(val label: String) {
    COMBO("Paket"),
    CAMERA("Kamera"),
    LENS("Lensa"),
    FILM("Film"),
}

/**
 * The full lists with pictures and explanations, one part of the look at a time. The drawer stays low
 * enough to keep the live picture visible, because every choice changes it at once. On its [side] for a
 * phone held sideways.
 */
@Composable
fun BoxScope.PickerDrawer(
    tab: PickerTab?,
    onTabChange: (PickerTab) -> Unit,
    look: LookChoice,
    onDismiss: () -> Unit,
    side: Boolean = false,
    listHeight: Dp = 312.dp,
) {
    // Keeps the drawer filled while it goes back.
    var last by remember { mutableStateOf(PickerTab.CAMERA) }
    if (tab != null) SideEffect { last = tab }
    val shown = tab ?: last
    Drawer(
        visible = tab != null,
        side = side,
        onDismiss = onDismiss,
        head = {
            for (entry in PickerTab.entries) WordTab(entry.label, selected = entry == shown, onClick = { onTabChange(entry) })
            Spacer(modifier = Modifier.weight(1f))
            IconAction(icon = AppIcon.CLOSE, label = "Tutup pilihan", onClick = onDismiss)
        },
    ) {
        val listSize = if (side) Modifier.weight(1f) else Modifier.height(listHeight)
        when (shown) {
            PickerTab.COMBO -> PickerList(listSize, items = look.catalog.combos, key = { it.id }, selectedKey = look.combo?.id) { combo ->
                ComboRow(combo = combo, catalog = look.catalog, selected = combo == look.combo, onClick = { look.onCombo(combo) })
            }

            PickerTab.CAMERA -> CameraPicker(look, listSize)

            PickerTab.LENS -> {
                var group by rememberSaveable { mutableStateOf<LensGroup?>(null) }
                val lenses = remember(look.catalog.lenses, look.favorites.lensIds, group) {
                    FavoritesSorter.sortLenses(look.catalog.lenses, look.favorites).filter { lens -> group?.contains(lens) ?: true }
                }
                GroupTabs(groups = LensGroup.entries, selected = group, label = { it.label }, onSelect = { group = it })
                PickerList(listSize, items = lenses, key = { it.id }, selectedKey = look.lens?.id) { lens ->
                    IndexRow(
                        title = lens.displayName,
                        subtitle = lens.group?.label,
                        description = lens.notes,
                        selected = lens.id == look.lens?.id,
                        onClick = { look.onLens(lens) },
                        art = { LensArt(lens, ArtSize) },
                        trailing = { Star(lens.displayName, look, FavoriteCategory.LENS, lens.id) },
                    )
                }
            }

            PickerTab.FILM -> {
                var group by rememberSaveable { mutableStateOf<FilmGroup?>(null) }
                val films = remember(look.catalog.films, look.favorites.filmIds, group) {
                    FavoritesSorter.sortFilms(look.catalog.films, look.favorites).filter { film -> group?.contains(film) ?: true }
                }
                GroupTabs(groups = FilmGroup.entries, selected = group, label = { it.label }, onSelect = { group = it })
                PickerList(listSize, items = films, key = { it.id }, selectedKey = look.film?.id) { film ->
                    IndexRow(
                        title = film.displayName,
                        subtitle = FilmGroup.entries.firstOrNull { it.contains(film) }?.label,
                        description = film.notes,
                        selected = film.id == look.film?.id,
                        onClick = { look.onFilm(film) },
                        art = { FilmArt(film, ArtSize) },
                        trailing = { Star(film.displayName, look, FavoriteCategory.FILM, film.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun ColumnScope.CameraPicker(look: LookChoice, listSize: Modifier) {
    var query by rememberSaveable { mutableStateOf("") }
    var group by rememberSaveable { mutableStateOf<CameraGroup?>(null) }
    val catalog = look.catalog
    val cameras = remember(catalog.cameras, look.favorites.cameraIds, query, group) {
        val sorted = FavoritesSorter.sortCameras(catalog.cameras, look.favorites)
        CameraSearchFilter.filterCameras(sorted, query).filter { camera -> group?.contains(camera) ?: true }
    }

    SearchField(
        query = query,
        onQueryChange = { query = it },
        placeholder = "Cari dari ${catalog.cameras.size} kamera",
        modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 2.dp),
    )
    GroupTabs(groups = CameraGroup.entries, selected = group, label = { it.label }, onSelect = { group = it })
    if (cameras.isEmpty()) {
        Column(modifier = listSize.fillMaxWidth(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            Text(text = "Tidak ada kamera yang cocok.", style = MaterialTheme.typography.bodyMedium, color = RetroTextSecondary)
            TextKey(
                text = "Tampilkan semua",
                tone = KeyTone.QUIET,
                onClick = {
                    query = ""
                    group = null
                },
            )
        }
    } else {
        PickerList(listSize, items = cameras, key = { it.id }, selectedKey = look.camera?.id) { camera ->
            IndexRow(
                title = CameraNames.model(camera),
                subtitle = listOfNotNull(CameraNames.brand(camera), CameraNotes.decade(camera)).joinToString(" · "),
                description = CameraNotes.describe(camera),
                selected = camera.id == look.camera?.id,
                onClick = { look.onCamera(camera) },
                art = { CameraArt(camera, ArtSize) },
                trailing = { Star(CameraNames.model(camera), look, FavoriteCategory.CAMERA, camera.id) },
            )
        }
    }
}

@Composable
private fun <T : Any> PickerList(listSize: Modifier, items: List<T>, key: (T) -> String, selectedKey: String?, row: @Composable (T) -> Unit) {
    // Opens at the active choice, but does not jump around while the user picks others.
    val state = rememberLazyListState(items.indexOfFirst { key(it) == selectedKey }.coerceAtLeast(0))
    LazyColumn(
        state = state,
        flingBehavior = rememberHeavyFling(),
        contentPadding = PaddingValues(bottom = 14.dp),
        modifier = listSize.fillMaxWidth(),
    ) {
        items(items, key = key) { item -> row(item) }
    }
}

@Composable
private fun Star(title: String, look: LookChoice, category: FavoriteCategory, id: String) {
    val favorite = look.favorites.isFavorite(category, id)
    Box(
        modifier = Modifier
            .size(48.dp)
            .pushKey(depth = 0.12f) { look.onFavorite(category, id) }
            .semantics { contentDescription = if (favorite) "Hapus $title dari favorit" else "Jadikan $title favorit" },
        contentAlignment = Alignment.Center,
    ) {
        LineIcon(
            icon = if (favorite) AppIcon.STAR_FILLED else AppIcon.STAR,
            tint = if (favorite) RetroAccent else RetroTextSecondary.copy(alpha = 0.7f),
            modifier = Modifier.size(17.dp),
        )
    }
}

@Composable
internal fun ComboRow(combo: ComboSpec, catalog: RecipeCatalog, selected: Boolean, onClick: () -> Unit) {
    val camera = catalog.cameras.firstOrNull { it.id == combo.cameraId }
    val lens = catalog.lenses.firstOrNull { it.id == combo.lensId }
    val film = catalog.films.firstOrNull { it.id == combo.filmId }
    IndexRow(
        title = combo.displayName,
        subtitle = combo.suitedFor,
        description = listOfNotNull(camera?.let(CameraNames::short), lens?.displayName, film?.displayName).joinToString(" · ") + "\n" + combo.tip,
        selected = selected,
        onClick = onClick,
        art = { EquipmentArt(camera, lens, film) },
    )
}

/** A camera with its lens and its film, for a list of whole looks. */
@Composable
internal fun EquipmentArt(camera: CameraSpec?, lens: LensSpec?, film: FilmSpec?) {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        if (camera != null) CameraArt(camera, ArtSize)
        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            if (lens != null) LensArt(lens, Modifier.size(28.dp, 20.dp))
            if (film != null) FilmArt(film, Modifier.size(28.dp, 20.dp))
        }
    }
}

private val ArtSize = Modifier.size(61.dp, 44.dp)
