package com.retrocam.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.retrocam.app.template.PhotoTemplate
import com.retrocam.app.template.SeamStyle
import com.retrocam.app.template.TemplateEdits
import com.retrocam.app.template.TemplateSeams
import com.retrocam.app.ui.kit.Drawer
import com.retrocam.app.ui.kit.Hairline
import com.retrocam.app.ui.kit.pushKey
import com.retrocam.app.ui.kit.rememberHeavyFling
import com.retrocam.app.ui.theme.RetroAccent
import com.retrocam.app.ui.theme.RetroTextPrimary
import com.retrocam.app.ui.theme.RetroTextSecondary

/** All layouts for several photos, as small pictures. */
@Composable
fun BoxScope.TemplateDrawer(
    visible: Boolean,
    templates: List<PhotoTemplate>,
    chosen: PhotoTemplate?,
    onChoose: (PhotoTemplate) -> Unit,
    onDismiss: () -> Unit,
    side: Boolean = false,
    gridHeight: Dp = 344.dp,
) {
    Drawer(
        visible = visible,
        side = side,
        onDismiss = onDismiss,
        head = { DrawerTitle("Susunan foto", closeLabel = "Tutup susunan foto", onDismiss = onDismiss) },
    ) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            state = rememberLazyGridState((templates.indexOfFirst { it.id == chosen?.id } / 3 * 3).coerceAtLeast(0)),
            flingBehavior = rememberHeavyFling(),
            modifier = if (side) Modifier.weight(1f) else Modifier.height(gridHeight),
        ) {
            items(templates, key = { it.id }) { template ->
                TemplateChoice(template = template, selected = template.id == chosen?.id, onClick = { onChoose(template) })
            }
        }
        Hairline()
        Text(
            text = chosen?.description ?: "Pilih susunan, lalu potret satu per satu sampai semua kotak terisi.",
            style = MaterialTheme.typography.bodySmall,
            color = RetroTextSecondary,
            minLines = 2,
            maxLines = 2,
            modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 16.dp),
        )
    }
}

@Composable
private fun TemplateChoice(template: PhotoTemplate, selected: Boolean, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(168.dp)
            .marked(selected)
            .pushKey(role = Role.RadioButton, depth = 0.035f, onClick = onClick)
            .semantics { this.selected = selected }
            .padding(start = 12.dp, end = 12.dp, top = 14.dp, bottom = 9.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
            TemplateView(
                // The line shows how the photos are divided.
                template = TemplateSeams.arrange(template, TemplateEdits(seam = SeamStyle.LINE)),
                photos = emptyMap(),
                modifier = Modifier.aspectRatio(template.aspect, matchHeightConstraintsFirst = true),
            )
        }
        Text(
            text = template.displayName,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) RetroAccent else RetroTextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 8.dp),
        )
        Text(text = "${template.slots.size} foto", style = MaterialTheme.typography.labelSmall, color = RetroTextSecondary, maxLines = 1)
    }
}
