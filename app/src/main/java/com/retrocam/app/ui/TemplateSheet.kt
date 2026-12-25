package com.retrocam.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.retrocam.app.template.PhotoTemplate
import com.retrocam.app.template.SeamStyle
import com.retrocam.app.template.TemplateEdits
import com.retrocam.app.template.TemplateSeams
import com.retrocam.app.ui.theme.RetroAmber
import com.retrocam.app.ui.theme.RetroDarkBackground
import com.retrocam.app.ui.theme.RetroSurface
import com.retrocam.app.ui.theme.RetroTextPrimary
import com.retrocam.app.ui.theme.RetroTextSecondary

/** Chooses a layout for several photos; [chosen] = null is an ordinary single photo. */
@Composable
fun TemplateSheet(
    templates: List<PhotoTemplate>,
    chosen: PhotoTemplate?,
    onChoose: (PhotoTemplate?) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    sidePanel: Boolean = false,
) {
    Surface(
        modifier = modifier.then(
            if (sidePanel) Modifier.width(380.dp).fillMaxHeight() else Modifier.fillMaxWidth(),
        ),
        color = RetroDarkBackground,
        shape = if (sidePanel) RectangleShape else RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
    ) {
        Column(modifier = Modifier.padding(top = 8.dp, bottom = 16.dp)) {
            Row(
                modifier = Modifier.padding(start = 20.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Susunan foto",
                    style = MaterialTheme.typography.titleSmall,
                    color = RetroTextPrimary,
                    modifier = Modifier.weight(1f),
                )
                IconAction(icon = AppIcon.CLOSE, label = "Tutup susunan foto", onClick = onDismiss)
            }
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = if (sidePanel) Modifier.weight(1f) else Modifier.height(GRID_HEIGHT),
            ) {
                items(listOf(null) + templates, key = { it?.id ?: "single" }) { template ->
                    TemplateCard(
                        template = template,
                        selected = template?.id == chosen?.id,
                        onClick = { onChoose(template) },
                    )
                }
            }
            Text(
                text = chosen?.description ?: "Pilih susunan, lalu potret satu per satu sampai semua kotak terisi.",
                style = MaterialTheme.typography.bodySmall,
                color = RetroTextSecondary,
                minLines = 2,
                maxLines = 2,
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp),
            )
        }
    }
}

@Composable
private fun TemplateCard(template: PhotoTemplate?, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(CARD_HEIGHT)
            .clip(shape)
            .background(RetroSurface)
            .then(if (selected) Modifier.border(1.5.dp, RetroAmber, shape) else Modifier)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .semantics { this.selected = selected }
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentAlignment = Alignment.Center,
        ) {
            if (template == null) {
                LineIcon(icon = AppIcon.GALLERY, tint = if (selected) RetroAmber else RetroTextSecondary)
            } else {
                TemplateView(
                    // The line shows how the photos are divided.
                    template = TemplateSeams.arrange(template, TemplateEdits(seam = SeamStyle.LINE)),
                    photos = emptyMap(),
                    modifier = Modifier.aspectRatio(template.aspect, matchHeightConstraintsFirst = true),
                )
            }
        }
        Text(
            text = template?.displayName ?: "Satu foto",
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) RetroAmber else RetroTextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 8.dp),
        )
        Text(
            text = if (template == null) "Tanpa susunan" else "${template.slots.size} foto",
            style = MaterialTheme.typography.labelSmall,
            color = RetroTextSecondary,
            maxLines = 1,
        )
    }
}

private val CARD_HEIGHT = 164.dp
private val GRID_HEIGHT = 348.dp
