package com.retrocam.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.retrocam.app.recipe.CameraGroup
import com.retrocam.app.recipe.CameraNames
import com.retrocam.app.recipe.CameraNotes
import com.retrocam.app.recipe.CameraSearchFilter
import com.retrocam.app.recipe.CameraSpec
import com.retrocam.app.recipe.ComboSpec
import com.retrocam.app.recipe.FavoriteCategory
import com.retrocam.app.recipe.FavoriteIds
import com.retrocam.app.recipe.FavoritesSorter
import com.retrocam.app.recipe.FilmGroup
import com.retrocam.app.recipe.FilmSpec
import com.retrocam.app.recipe.LensSpec
import com.retrocam.app.recipe.RecipeCatalog
import com.retrocam.app.ui.theme.RetroAmber
import com.retrocam.app.ui.theme.RetroDarkBackground
import com.retrocam.app.ui.theme.RetroSurface
import com.retrocam.app.ui.theme.RetroTextPrimary
import com.retrocam.app.ui.theme.RetroTextSecondary

enum class PickerTab(val label: String) {
    COMBO("Paket"),
    CAMERA("Kamera"),
    LENS("Lensa"),
    FILM("Film"),
}

/**
 * Bottom sheet for one part of the recipe at a time. It stays low enough to keep the live preview
 * visible, because every tap changes the picture immediately. In landscape it becomes a [sidePanel].
 * The choices are long rows that scroll down; [compact] shows fewer of them at once, which leaves
 * more of a small screen for the picture.
 */
@Composable
fun PickerSheet(
    catalog: RecipeCatalog,
    tab: PickerTab,
    onTabChange: (PickerTab) -> Unit,
    selectedCamera: CameraSpec?,
    selectedLens: LensSpec?,
    selectedFilm: FilmSpec?,
    onSelectCamera: (CameraSpec) -> Unit,
    onSelectLens: (LensSpec) -> Unit,
    onSelectFilm: (FilmSpec) -> Unit,
    onSelectCombo: (ComboSpec) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    favoriteIds: FavoriteIds = FavoriteIds(),
    onToggleFavorite: (FavoriteCategory, String) -> Unit = { _, _ -> },
    sidePanel: Boolean = false,
    compact: Boolean = false,
) {
    Surface(
        modifier = modifier
            .then(if (sidePanel) Modifier.width(SIDE_PANEL_WIDTH).fillMaxHeight() else Modifier.fillMaxWidth())
            .imePadding(),
        color = RetroDarkBackground,
        shape = if (sidePanel) RectangleShape else RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
    ) {
        Column(modifier = Modifier.padding(top = 8.dp)) {
            val listSize = if (sidePanel) Modifier.weight(1f) else Modifier.height(if (compact) COMPACT_LIST_HEIGHT else LIST_HEIGHT)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 8.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                for (entry in PickerTab.entries) {
                    PickerTabLabel(entry.label, selected = entry == tab, onClick = { onTabChange(entry) })
                }
                Spacer(modifier = Modifier.weight(1f))
                IconAction(icon = AppIcon.CLOSE, label = "Tutup pilihan", onClick = onDismiss)
            }

            when (tab) {
                PickerTab.COMBO -> {
                    val active = catalog.combos.firstOrNull {
                        it.matches(selectedCamera?.id, selectedLens?.id, selectedFilm?.id)
                    }
                    PickerList(listSize, items = catalog.combos, key = { it.id }, selectedKey = active?.id) { combo ->
                        ComboRow(
                            combo = combo,
                            catalog = catalog,
                            selected = combo == active,
                            onClick = { onSelectCombo(combo) },
                        )
                    }
                }

                PickerTab.CAMERA -> CameraPicker(
                    catalog = catalog,
                    listSize = listSize,
                    selected = selectedCamera,
                    favoriteIds = favoriteIds,
                    onSelect = onSelectCamera,
                    onToggleFavorite = { onToggleFavorite(FavoriteCategory.CAMERA, it) },
                )

                PickerTab.LENS -> {
                    val lenses = remember(catalog.lenses, favoriteIds.lensIds) {
                        FavoritesSorter.sortLenses(catalog.lenses, favoriteIds)
                    }
                    PickerList(listSize, items = lenses, key = { it.id }, selectedKey = selectedLens?.id) { lens ->
                        PickerRow(
                            title = lens.displayName,
                            // Most names already are the focal length.
                            subtitle = "Setara ${lens.focalLengthEquiv}mm".takeIf { "${lens.focalLengthEquiv}mm" !in lens.displayName },
                            description = lens.notes,
                            selected = lens.id == selectedLens?.id,
                            favorite = favoriteIds.isFavorite(FavoriteCategory.LENS, lens.id),
                            onClick = { onSelectLens(lens) },
                            onToggleFavorite = { onToggleFavorite(FavoriteCategory.LENS, lens.id) },
                        ) { LensArt(lens = lens, modifier = Modifier.size(ART_SIZE)) }
                    }
                }

                PickerTab.FILM -> {
                    var group by rememberSaveable { mutableStateOf<FilmGroup?>(null) }
                    val films = remember(catalog.films, favoriteIds.filmIds, group) {
                        FavoritesSorter.sortFilms(catalog.films, favoriteIds)
                            .filter { film -> group?.contains(film) ?: true }
                    }
                    GroupPills(
                        groups = FilmGroup.entries,
                        selected = group,
                        label = { it.label },
                        onSelect = { group = it },
                    )
                    PickerList(listSize, items = films, key = { it.id }, selectedKey = selectedFilm?.id) { film ->
                        PickerRow(
                            title = film.displayName,
                            subtitle = FilmGroup.entries.firstOrNull { it.contains(film) }?.label,
                            description = film.notes,
                            selected = film.id == selectedFilm?.id,
                            favorite = favoriteIds.isFavorite(FavoriteCategory.FILM, film.id),
                            onClick = { onSelectFilm(film) },
                            onToggleFavorite = { onToggleFavorite(FavoriteCategory.FILM, film.id) },
                        ) { FilmArt(film = film, modifier = Modifier.size(ART_SIZE)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun CameraPicker(
    catalog: RecipeCatalog,
    listSize: Modifier,
    selected: CameraSpec?,
    favoriteIds: FavoriteIds,
    onSelect: (CameraSpec) -> Unit,
    onToggleFavorite: (String) -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var group by rememberSaveable { mutableStateOf<CameraGroup?>(null) }

    val cameras = remember(catalog.cameras, favoriteIds.cameraIds, query, group) {
        val sorted = FavoritesSorter.sortCameras(catalog.cameras, favoriteIds)
        CameraSearchFilter.filterCameras(sorted, query).filter { camera -> group?.contains(camera) ?: true }
    }

    SearchField(
        query = query,
        onQueryChange = { query = it },
        placeholder = "Cari dari ${catalog.cameras.size} kamera",
        modifier = Modifier.padding(horizontal = 16.dp),
    )
    GroupPills(
        groups = CameraGroup.entries,
        selected = group,
        label = { it.label },
        onSelect = { group = it },
    )

    if (cameras.isEmpty()) {
        Column(
            modifier = listSize.fillMaxWidth(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "Tidak ada kamera yang cocok.",
                style = MaterialTheme.typography.bodyMedium,
                color = RetroTextSecondary,
            )
            TextButton(
                onClick = {
                    query = ""
                    group = null
                },
            ) { Text(text = "Tampilkan semua", color = RetroAmber) }
        }
    } else {
        PickerList(listSize, items = cameras, key = { it.id }, selectedKey = selected?.id) { camera ->
            PickerRow(
                title = CameraNames.model(camera),
                subtitle = listOfNotNull(CameraNames.brand(camera), CameraNotes.decade(camera)).joinToString(" · "),
                description = CameraNotes.describe(camera),
                selected = camera.id == selected?.id,
                favorite = favoriteIds.isFavorite(FavoriteCategory.CAMERA, camera.id),
                onClick = { onSelect(camera) },
                onToggleFavorite = { onToggleFavorite(camera.id) },
            ) { CameraArt(camera = camera, modifier = Modifier.size(ART_SIZE)) }
        }
    }
}

/** "All" plus one pill per group; tapping the active group shows everything again. */
@Composable
private fun <T : Enum<T>> GroupPills(
    groups: List<T>,
    selected: T?,
    label: (T) -> String,
    onSelect: (T?) -> Unit,
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "all") { FilterPill(text = "Semua", selected = selected == null, onClick = { onSelect(null) }) }
        items(groups, key = { it.name }) { group ->
            FilterPill(
                text = label(group),
                selected = group == selected,
                onClick = { onSelect(if (group == selected) null else group) },
            )
        }
    }
}

@Composable
private fun <T : Any> PickerList(
    listSize: Modifier,
    items: List<T>,
    key: (T) -> String,
    selectedKey: String?,
    row: @Composable (T) -> Unit,
) {
    // Opens at the active choice, but does not jump around while the user picks others.
    val state = rememberLazyListState(items.indexOfFirst { key(it) == selectedKey }.coerceAtLeast(0))
    LazyColumn(
        state = state,
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = listSize.fillMaxWidth(),
    ) {
        items(items, key = key) { item -> row(item) }
    }
}

/** One long choice: picture on the left, name and explanation beside it, and [trailing] at the end. */
@Composable
private fun ChoiceRow(
    title: String,
    subtitle: String?,
    description: String,
    selected: Boolean,
    onClick: () -> Unit,
    art: @Composable () -> Unit,
    trailing: @Composable () -> Unit = {},
) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(RetroSurface)
            .then(if (selected) Modifier.border(1.5.dp, RetroAmber, shape) else Modifier)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .semantics { this.selected = selected }
            .padding(start = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        art()
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 14.dp, top = 12.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = if (selected) RetroAmber else RetroTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrEmpty()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = RetroTextPrimary.copy(alpha = 0.8f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = RetroTextSecondary,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
            )
        }
        trailing()
    }
}

@Composable
private fun PickerRow(
    title: String,
    subtitle: String?,
    description: String,
    selected: Boolean,
    favorite: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    art: @Composable () -> Unit,
) = ChoiceRow(
    title = title,
    subtitle = subtitle,
    description = description,
    selected = selected,
    onClick = onClick,
    art = art,
    trailing = {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .clickable(role = Role.Checkbox, onClick = onToggleFavorite)
                .semantics {
                    contentDescription = if (favorite) "Hapus $title dari favorit" else "Jadikan $title favorit"
                },
            contentAlignment = Alignment.Center,
        ) {
            LineIcon(
                icon = if (favorite) AppIcon.STAR_FILLED else AppIcon.STAR,
                tint = if (favorite) RetroAmber else RetroTextSecondary.copy(alpha = 0.7f),
                modifier = Modifier.size(18.dp),
            )
        }
    },
)

@Composable
private fun ComboRow(combo: ComboSpec, catalog: RecipeCatalog, selected: Boolean, onClick: () -> Unit) {
    val camera = catalog.cameras.firstOrNull { it.id == combo.cameraId }
    val lens = catalog.lenses.firstOrNull { it.id == combo.lensId }
    val film = catalog.films.firstOrNull { it.id == combo.filmId }
    ChoiceRow(
        title = combo.displayName,
        subtitle = combo.suitedFor,
        description = listOfNotNull(camera?.let(CameraNames::short), lens?.displayName, film?.displayName)
            .joinToString(" · ") + "\n" + combo.tip,
        selected = selected,
        onClick = onClick,
        art = {
            Column(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (camera != null) CameraArt(camera = camera, modifier = Modifier.size(ART_SIZE))
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (lens != null) LensArt(lens = lens, modifier = Modifier.size(20.dp))
                    if (film != null) FilmArt(film = film, modifier = Modifier.size(20.dp))
                }
            }
        },
        trailing = { Spacer(modifier = Modifier.width(12.dp)) },
    )
}

@Composable
private fun PickerTabLabel(text: String, selected: Boolean, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(role = Role.Tab, onClick = onClick)
            .semantics { this.selected = selected }
            .heightIn(min = 48.dp)
            .padding(horizontal = 12.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleSmall,
            color = if (selected) RetroTextPrimary else RetroTextSecondary,
        )
        Box(
            modifier = Modifier
                .padding(top = 4.dp)
                .size(width = 18.dp, height = 2.dp)
                .background(if (selected) RetroAmber else Color.Transparent, CircleShape),
        )
    }
}

@Composable
private fun SearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(46.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(RetroSurface)
            .padding(start = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LineIcon(icon = AppIcon.SEARCH, tint = RetroTextSecondary, modifier = Modifier.size(18.dp))
        Box(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 10.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (query.isEmpty()) {
                Text(
                    text = placeholder,
                    style = MaterialTheme.typography.bodyMedium,
                    color = RetroTextSecondary,
                    textAlign = TextAlign.Start,
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = RetroTextPrimary),
                cursorBrush = SolidColor(RetroAmber),
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { contentDescription = placeholder },
            )
        }
        if (query.isNotEmpty()) {
            IconAction(icon = AppIcon.CLOSE, label = "Hapus pencarian", onClick = { onQueryChange("") })
        }
    }
}

private val LIST_HEIGHT = 300.dp
private val COMPACT_LIST_HEIGHT = 190.dp
private val SIDE_PANEL_WIDTH = 380.dp
private val ART_SIZE = 44.dp
