package com.retrocam.app.ui.kit

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.retrocam.app.ui.theme.Finish

/** Asks for a short name; the suggestion [start] can be taken as it is. */
@Composable
fun NameDialog(title: String, text: String, start: String, onDone: (String) -> Unit, onDismiss: () -> Unit, longest: Int = 24, confirm: String = "Simpan") {
    var name by rememberSaveable { mutableStateOf(start) }
    val finish = Finish.current
    val keys = LocalSoftwareKeyboardController.current
    val done = {
        keys?.hide()
        onDone(name.trim().ifEmpty { start })
    }
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .widthIn(max = 340.dp)
                .plate(Corners.key, finish.plateHigh)
                .padding(start = 22.dp, end = 16.dp, top = 22.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(text = title, style = MaterialTheme.typography.titleMedium, color = finish.ink)
            Text(text = text, style = MaterialTheme.typography.bodyMedium, color = finish.inkSoft)
            BasicTextField(
                value = name,
                onValueChange = { name = it.replace('\n', ' ').take(longest) },
                singleLine = true,
                textStyle = MaterialTheme.typography.titleMedium.copy(color = finish.ink),
                cursorBrush = SolidColor(finish.accent),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { done() }),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 6.dp)
                    .semantics { contentDescription = "Nama" }
                    .drawBehind { drawLine(finish.accent, Offset(0f, size.height), Offset(size.width, size.height), 1.5.dp.toPx()) }
                    .padding(vertical = 9.dp),
            )
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextKey(text = "Batal", onClick = onDismiss, tone = KeyTone.QUIET)
                TextKey(text = confirm, onClick = done, tone = KeyTone.MAIN)
            }
        }
    }
}
