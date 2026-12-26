package com.retrocam.app.ui.film

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.retrocam.app.recipe.CameraNames
import com.retrocam.app.recipe.RecipeCatalog
import com.retrocam.app.ui.DrawerTitle
import com.retrocam.app.ui.EquipmentArt
import com.retrocam.app.ui.GroupTabs
import com.retrocam.app.ui.IndexRow
import com.retrocam.app.ui.kit.Drawer
import com.retrocam.app.ui.kit.rememberHeavyFling
import com.retrocam.app.video.ThemeGroup
import com.retrocam.app.video.VideoSpeeds
import com.retrocam.app.video.VideoTheme
import com.retrocam.app.video.VideoWords

/** All themes with what they are good for and how to film with them. The picture stays visible, because every choice shows at once. */
@Composable
fun BoxScope.ThemeDrawer(
    visible: Boolean,
    themes: List<VideoTheme>,
    chosen: VideoTheme?,
    catalog: RecipeCatalog,
    onChoose: (VideoTheme) -> Unit,
    onDismiss: () -> Unit,
    side: Boolean = false,
    listHeight: Dp = 326.dp,
) {
    var group by rememberSaveable { mutableStateOf<ThemeGroup?>(null) }
    Drawer(
        visible = visible,
        side = side,
        onDismiss = onDismiss,
        head = { DrawerTitle("Tema video", closeLabel = "Tutup tema", onDismiss = onDismiss) },
    ) {
        GroupTabs(groups = ThemeGroup.entries, selected = group, label = { it.label }, onSelect = { group = it })
        val shown = remember(themes, group) { themes.filter { group == null || it.group == group } }
        val state = rememberLazyListState(shown.indexOf(chosen).coerceAtLeast(0))
        LazyColumn(
            state = state,
            flingBehavior = rememberHeavyFling(),
            contentPadding = PaddingValues(bottom = 14.dp),
            modifier = (if (side) Modifier.weight(1f) else Modifier.height(listHeight)).fillMaxWidth(),
        ) {
            items(shown, key = { it.id }) { theme -> ThemeRow(theme, catalog, selected = theme == chosen, onClick = { onChoose(theme) }) }
        }
    }
}

@Composable
private fun ThemeRow(theme: VideoTheme, catalog: RecipeCatalog, selected: Boolean, onClick: () -> Unit) {
    val camera = catalog.cameras.firstOrNull { it.id == theme.cameraId }
    val lens = catalog.lenses.firstOrNull { it.id == theme.lensId }
    val film = catalog.films.firstOrNull { it.id == theme.filmId }
    IndexRow(
        title = theme.displayName,
        subtitle = theme.suitedFor,
        description = listOfNotNull(camera?.let(CameraNames::short), lens?.displayName, film?.displayName).joinToString(" \u00B7 ") + "\n" + theme.format() + "\n" + theme.tip,
        selected = selected,
        onClick = onClick,
        art = { EquipmentArt(camera, lens, film) },
        descriptionLines = 5,
    )
}

/** Its format in one line, such as "24 FPS \u00B7 2.39:1 \u00B7 Rana 180\u00B0". */
private fun VideoTheme.format(): String = listOfNotNull(
    "$rate FPS",
    shape.label(heldUpright = false),
    angle?.let { "Rana ${VideoWords.degrees(it)}" },
    speed.takeIf { it != 1f }?.let(VideoSpeeds::label),
    "Tanpa suara".takeIf { !sound && speed == 1f },
).joinToString(" \u00B7 ")
