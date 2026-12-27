package com.retrocam.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.retrocam.app.ui.kit.Corners
import com.retrocam.app.ui.kit.EngravedLabel
import com.retrocam.app.ui.kit.EngravedText
import com.retrocam.app.ui.kit.Hairline
import com.retrocam.app.ui.kit.engraved
import com.retrocam.app.ui.kit.plate
import com.retrocam.app.ui.kit.pushKey
import com.retrocam.app.ui.kit.pushOf
import com.retrocam.app.ui.kit.sinking
import com.retrocam.app.ui.theme.Finish
import com.retrocam.app.ui.theme.RetroAccent
import com.retrocam.app.ui.theme.RetroTextPrimary
import com.retrocam.app.ui.theme.RetroTextSecondary

/** 48 dp icon button; [label] is what screen readers announce, [badge] a tiny value next to the icon. */
@Composable
fun IconAction(
    icon: AppIcon,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    enabled: Boolean = true,
    badge: String? = null,
) {
    Box(
        modifier = modifier
            .size(48.dp)
            .pushKey(enabled = enabled, depth = 0.10f, onClick = onClick)
            .semantics { contentDescription = label }
            .alpha(if (enabled) 1f else 0.35f),
        contentAlignment = Alignment.Center,
    ) {
        LineIcon(icon = icon, tint = if (active) RetroAccent else RetroTextPrimary, modifier = Modifier.size(22.dp))
        if (badge != null) EngravedText(text = badge, color = RetroAccent, modifier = Modifier.offset(x = 16.dp, y = (-9).dp))
    }
}

/** Takes the last change back; the last key in the row of pages of a desk. */
@Composable
fun UndoKey(label: String, enabled: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .width(42.dp)
            .fillMaxHeight()
            .pushKey(enabled = enabled, onClick = onClick)
            .semantics { contentDescription = label }
            .alpha(if (enabled) 1f else 0.35f),
        contentAlignment = Alignment.Center,
    ) { LineIcon(AppIcon.UNDO, tint = Finish.current.ink, modifier = Modifier.size(19.dp)) }
}

/** Shared head of the secondary screens: back, title, optional subtitle and actions, closed by a line. */
@Composable
fun ScreenHeader(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 60.dp)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconAction(icon = AppIcon.BACK, label = "Kembali", onClick = onBack)
            Column(modifier = Modifier.weight(1f).padding(start = 4.dp)) {
                val style = MaterialTheme.typography.titleLarge
                Text(text = engraved(title, style), style = style, color = RetroTextPrimary)
                if (subtitle != null) Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = RetroTextSecondary)
            }
            actions()
        }
        Hairline()
    }
}

/** One word of a row of choices; the chosen one is lit and underlined. */
@Composable
fun WordTab(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val finish = Finish.current
    Box(
        modifier = modifier
            .pushKey(enabled = enabled, depth = 0.05f, onClick = onClick)
            .semantics { this.selected = selected }
            .alpha(if (enabled) 1f else 0.4f)
            .drawBehind {
                if (!selected) return@drawBehind
                val line = 2.dp.toPx()
                val inset = 9.dp.toPx()
                drawRect(finish.accent, Offset(inset, size.height - line), Size(size.width - 2 * inset, line))
            }
            .heightIn(min = 40.dp)
            .padding(horizontal = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) finish.ink else finish.inkSoft,
            maxLines = 1,
            softWrap = false,
        )
    }
}

/** "All" plus one word per group; touching the chosen group shows everything again. */
@Composable
fun <T : Any> GroupTabs(groups: List<T>, selected: T?, label: (T) -> String, onSelect: (T?) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier) {
        LazyRow(contentPadding = PaddingValues(horizontal = 9.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            item(key = "all") { WordTab(text = "Semua", selected = selected == null, onClick = { onSelect(null) }) }
            items(groups, key = { "group " + label(it) }) { group ->
                WordTab(text = label(group), selected = group == selected, onClick = { onSelect(if (group == selected) null else group) })
            }
        }
        Hairline()
    }
}

/** Heading of a block in a list. */
@Composable
fun BlockTitle(text: String, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth()) {
        EngravedLabel(text, color = RetroAccent, modifier = Modifier.padding(start = 18.dp, top = 22.dp, bottom = 9.dp))
        Hairline()
    }
}

/**
 * One line of an index: picture, name, explanation, and [trailing] at the end. Lines are ruled, not boxed;
 * the chosen one is lit and marked at its edge, and so is everything that opens [below] it.
 */
@Composable
fun IndexRow(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    description: String? = null,
    art: (@Composable () -> Unit)? = null,
    descriptionLines: Int = 4,
    trailing: @Composable () -> Unit = { Spacer(Modifier.width(14.dp)) },
    below: (@Composable () -> Unit)? = null,
) {
    val finish = Finish.current
    val source = remember { MutableInteractionSource() }
    val push = pushOf(source)
    Column(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().drawBehind {
                if (!selected) return@drawBehind
                drawRect(finish.plateHigh)
                drawRect(finish.accent, size = Size(3.dp.toPx(), size.height))
            },
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .selectable(selected = selected, interactionSource = source, indication = null, role = Role.RadioButton, onClick = onClick)
                    .sinking(push, depth = 0.015f)
                    .padding(start = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                art?.invoke()
                Column(
                    modifier = Modifier.weight(1f).padding(start = if (art == null) 4.dp else 13.dp, top = 11.dp, bottom = 11.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        color = if (selected) finish.accent else finish.ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (!subtitle.isNullOrEmpty()) {
                        Text(text = subtitle, style = MaterialTheme.typography.labelMedium, color = finish.ink.copy(alpha = 0.82f), maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    if (!description.isNullOrEmpty()) {
                        Text(text = description, style = MaterialTheme.typography.bodySmall, color = finish.inkSoft, maxLines = descriptionLines, overflow = TextOverflow.Ellipsis)
                    }
                }
                trailing()
            }
            below?.invoke()
        }
        Hairline()
    }
}

/** A place for the words somebody looks for. */
@Composable
fun SearchField(query: String, onQueryChange: (String) -> Unit, placeholder: String, modifier: Modifier = Modifier) {
    val finish = Finish.current
    val focus = LocalFocusManager.current
    var field by remember { mutableStateOf(TextFieldValue(query, TextRange(query.length))) }
    // Words that come from a list are gone on with at their end.
    if (field.text != query) field = TextFieldValue(query, TextRange(query.length))
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(44.dp)
            .plate(Corners.key, finish.plate)
            .padding(start = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LineIcon(icon = AppIcon.SEARCH, tint = finish.inkSoft, modifier = Modifier.size(17.dp))
        Box(modifier = Modifier.weight(1f).padding(horizontal = 10.dp), contentAlignment = Alignment.CenterStart) {
            if (query.isEmpty()) Text(text = placeholder, style = MaterialTheme.typography.bodyMedium, color = finish.inkSoft, maxLines = 1, overflow = TextOverflow.Ellipsis)
            BasicTextField(
                value = field,
                onValueChange = {
                    field = it
                    if (it.text != query) onQueryChange(it.text)
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = finish.ink),
                cursorBrush = SolidColor(finish.accent),
                modifier = Modifier.fillMaxWidth().semantics { contentDescription = placeholder },
            )
        }
        if (query.isNotEmpty()) IconAction(icon = AppIcon.CLOSE, label = "Hapus pencarian", onClick = { onQueryChange("") })
    }
}

/** A thin colored line under or beside something, for example the edge of a chosen picture. */
fun Modifier.marked(selected: Boolean): Modifier = drawBehind {
    if (!selected) return@drawBehind
    val finish = Finish.current
    drawRect(finish.plateHigh)
    drawRect(finish.accent, topLeft = Offset(0f, size.height - 3.dp.toPx()), size = Size(size.width, 3.dp.toPx()))
}

/**
 * The line in the accent colour under something chosen that lies on a picture. The words themselves stay white
 * there, because red letters are lost on a bright photo.
 */
fun Modifier.underlined(chosen: Boolean, inset: Dp = 0.dp): Modifier = drawBehind {
    if (!chosen) return@drawBehind
    val line = 2.dp.toPx()
    drawRect(Finish.current.accent, Offset(inset.toPx(), size.height - line), Size(size.width - 2 * inset.toPx(), line))
}

/** A quiet area for text that explains something. */
@Composable
fun Note(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = RetroTextSecondary,
        modifier = modifier.fillMaxWidth().background(Finish.current.plate).padding(horizontal = 18.dp, vertical = 12.dp),
    )
}
