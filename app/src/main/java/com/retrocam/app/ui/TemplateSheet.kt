package com.retrocam.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyHorizontalGrid
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.retrocam.app.template.PhotoTemplate
import com.retrocam.app.template.TemplateText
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
            val card = @Composable { template: PhotoTemplate? ->
                TemplateCard(template = template, selected = template?.id == chosen?.id, onClick = { onChoose(template) })
            }
            val choices = listOf(null) + templates
            if (sidePanel) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) { items(choices, key = { it?.id ?: "single" }) { card(it) } }
            } else {
                LazyHorizontalGrid(
                    rows = GridCells.Fixed(1),
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(CARD_HEIGHT),
                ) { items(choices, key = { it?.id ?: "single" }) { card(it) } }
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
            .width(112.dp)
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
                    template = template,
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

/** Shown once every slot has a photo. [picture] is null while it is being put together. */
@Composable
fun TemplateResult(
    template: PhotoTemplate,
    picture: ImageBitmap?,
    failed: Boolean,
    saving: Boolean,
    onRetake: (Int) -> Unit,
    onDiscard: () -> Unit,
    onSave: () -> Unit,
    onChangeTexts: (List<String>) -> Unit,
    modifier: Modifier = Modifier,
) {
    var editingTexts by remember { mutableStateOf(false) }
    if (editingTexts) {
        TemplateTextDialog(
            template = template,
            onDone = {
                editingTexts = false
                onChangeTexts(it)
            },
            onDismiss = { editingTexts = false },
        )
    }
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(RetroDarkBackground)
            // Keeps taps from reaching the camera behind.
            .pointerInput(Unit) { detectTapGestures {} }
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(text = "Hasil susunan", style = MaterialTheme.typography.titleMedium, color = RetroTextPrimary)
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
            when {
                picture != null -> Image(
                    bitmap = picture,
                    contentDescription = "Hasil susunan ${template.displayName}",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .aspectRatio(template.aspect, matchHeightConstraintsFirst = true)
                        .pointerInput(template, saving) {
                            detectTapGestures { at ->
                                val slot = template.slotAt(at.x / size.width, at.y / size.height)
                                if (slot != null && !saving) onRetake(slot)
                            }
                        },
                )
                failed -> Text(
                    text = "Susunan gagal dibuat. Ambil ulang atau pilih susunan lain.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                    textAlign = TextAlign.Center,
                )
                else -> ViewfinderStatus(icon = AppIcon.TEMPLATE, text = "Menyusun foto")
            }
        }
        Text(
            text = "Ada yang kurang pas? Ketuk fotonya untuk mengambil ulang.",
            style = MaterialTheme.typography.bodySmall,
            color = RetroTextSecondary,
            textAlign = TextAlign.Center,
        )
        if (template.texts.isNotEmpty()) {
            ViewfinderChip(
                text = "Ganti tulisan",
                active = false,
                icon = AppIcon.EDIT,
                onClick = { if (!saving) editingTexts = true },
                container = RetroSurface,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onDiscard, enabled = !saving) { Text(text = "Ulang dari awal", color = RetroTextPrimary) }
            PrimaryButton(
                text = if (saving) "Menyimpan..." else "Simpan ke galeri",
                onClick = { if (!saving && picture != null) onSave() },
            )
        }
    }
}

@Composable
private fun TemplateTextDialog(template: PhotoTemplate, onDone: (List<String>) -> Unit, onDismiss: () -> Unit) {
    var words by remember(template) { mutableStateOf(template.texts.map { shownText(it.text) }) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = RetroSurface,
        title = { Text(text = "Ganti tulisan") },
        text = { TemplateTextFields(words = words, onChange = { words = it }) },
        confirmButton = {
            TextButton(
                onClick = {
                    // An untouched date keeps following the calendar.
                    onDone(words.mapIndexed { i, word -> template.texts[i].text.takeIf { shownText(it) == word } ?: word.trim() })
                },
            ) { Text(text = "Pakai", color = RetroAmber) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(text = "Batal", color = RetroTextPrimary) } },
    )
}

private fun shownText(raw: String): String = raw.replace(TemplateText.DATE, templateDate())

@Composable
fun TemplateTextFields(words: List<String>, onChange: (List<String>) -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        for ((index, word) in words.withIndex()) {
            OutlinedTextField(
                value = word,
                onValueChange = { typed ->
                    onChange(words.toMutableList().also { it[index] = typed.replace("\n", " ").take(MAX_TEXT_LENGTH) })
                },
                label = { Text(text = "Tulisan ${index + 1}") },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = RetroAmber,
                    focusedLabelColor = RetroAmber,
                    cursorColor = RetroAmber,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

private const val MAX_TEXT_LENGTH = 40
private val CARD_HEIGHT = 172.dp
