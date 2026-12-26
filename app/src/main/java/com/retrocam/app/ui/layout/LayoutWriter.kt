package com.retrocam.app.ui.layout

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.retrocam.app.template.LayoutCredit
import com.retrocam.app.template.PagePick
import com.retrocam.app.template.TemplatePage
import com.retrocam.app.template.TextFont
import com.retrocam.app.ui.ViewfinderChip
import com.retrocam.app.ui.kit.Corners
import com.retrocam.app.ui.kit.EngravedLabel
import com.retrocam.app.ui.kit.KeyTone
import com.retrocam.app.ui.kit.TextKey
import com.retrocam.app.ui.kit.plate
import com.retrocam.app.ui.kit.rememberHeavyFling
import com.retrocam.app.ui.theme.Finish
import kotlinx.coroutines.delay

/** For anyone who does not know what to write. */
private val Suggestions = listOf("Sedang bersantai", "Akhir pekan", "Di jalan", "Pulang", "Kopi pertama", "Hari yang baik", "Bersama teman", "Hujan sore")

/** What the photos themselves can tell. */
private val Facts = listOf("{tanggal}", "{hari}", "{jam}", "{kamera}", "{lensa}", "{film}", "{paket}")

private const val LONGEST = 160

/** Stands for words that are not on the page yet. */
internal const val NEW_WORDS = -1

/** Writes the words with the number [index] on the bench, or puts new ones on the page. */
@Composable
internal fun LayoutWriting(bench: LayoutBench, desk: LayoutDesk, notes: LayoutNotes, captions: List<String>, index: Int, onClose: () -> Unit) {
    val template = bench.template ?: return
    val page = bench.page ?: return
    val words = page.texts.getOrNull(index)
    // What a layout prints by itself, such as the date, can be written over too.
    val printed = words?.takeIf { it.hint == null }?.let { notes.credit.fill(it.text) }.orEmpty()
    LayoutWriter(
        start = bench.edits.text(index).written ?: printed,
        font = words?.let { bench.edits.text(index).font ?: it.font } ?: TextFont.HAND,
        credit = notes.credit,
        captions = captions,
        onDone = { text ->
            onClose()
            val edits = bench.edits
            if (words != null) {
                if (text.trim() != printed || edits.text(index).written != null) bench.change("write", edits.written(template, index, text))
            } else if (text.isNotBlank()) {
                bench.change("write", edits.withAdded(TemplatePage.newWords(page, edits, text)))
                desk.pick(PagePick.Words(page.texts.size))
            }
        },
        onDismiss = onClose,
    )
}

/** Writes on a layout, in the lettering the words have there. [start] is what they say now, [captions] is what was written before. */
@Composable
fun LayoutWriter(start: String, font: TextFont, credit: LayoutCredit, captions: List<String>, onDone: (String) -> Unit, onDismiss: () -> Unit) {
    var words by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue(start, TextRange(start.length))) }
    val finish = Finish.current

    fun write(text: String) {
        val kept = text.take(LONGEST)
        words = TextFieldValue(kept, TextRange(kept.length))
    }

    /** Puts [more] where the cursor stands. */
    fun add(more: String) {
        val before = words.text.take(words.selection.min)
        val next = before + (if (before.isEmpty() || before.last().isWhitespace()) "" else " ") + more
        words = TextFieldValue((next + words.text.drop(words.selection.max)).take(LONGEST), TextRange(next.length.coerceAtMost(LONGEST)))
    }

    Dialog(onDismissRequest = onDismiss) {
        val keyboard = LocalSoftwareKeyboardController.current
        val field = remember { FocusRequester() }
        LaunchedEffect(field) {
            // The window has to be there before it can take the keyboard.
            delay(120)
            field.requestFocus()
            keyboard?.show()
        }
        Column(
            modifier = Modifier.widthIn(max = 380.dp).plate(Corners.key, finish.plateHigh).padding(top = 18.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(text = "Tulis di susunan", style = MaterialTheme.typography.titleMedium, color = finish.ink, modifier = Modifier.padding(horizontal = 20.dp))
            BasicTextField(
                value = words,
                onValueChange = { if (it.text.length <= LONGEST) words = it },
                textStyle = TextStyle(fontFamily = CaptionFonts.of(font), fontWeight = CaptionFonts.weight(font), fontSize = 24.sp, lineHeight = 30.sp, color = finish.ink),
                cursorBrush = SolidColor(finish.accent),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                maxLines = 4,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .focusRequester(field)
                    .semantics { contentDescription = "Tulisan" }
                    .drawBehind { drawLine(finish.accent, Offset(0f, size.height), Offset(size.width, size.height), 1.5.dp.toPx()) }
                    .heightIn(min = 46.dp)
                    .padding(vertical = 8.dp),
            )
            ReadyWords("Dari foto", remember(credit) { Facts.map(credit::fill).filter(String::isNotEmpty) }, ::add)
            ReadyWords(if (captions.isEmpty()) "Contoh" else "Pernah ditulis", remember(captions) { (captions + Suggestions).distinct() }, ::write)
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextKey(text = "Batal", onClick = onDismiss, tone = KeyTone.QUIET)
                TextKey(
                    text = "Selesai",
                    onClick = {
                        keyboard?.hide()
                        onDone(words.text)
                    },
                    tone = KeyTone.MAIN,
                )
            }
        }
    }
}

/** A row of words that are written with one touch. */
@Composable
private fun ReadyWords(label: String, words: List<String>, onChoose: (String) -> Unit) {
    val finish = Finish.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        EngravedLabel(label, color = finish.inkFaint, modifier = Modifier.padding(horizontal = 20.dp))
        LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(7.dp), flingBehavior = rememberHeavyFling()) {
            items(words) { text -> ViewfinderChip(text = text.replace('\n', ' '), active = false, container = finish.plate, onClick = { onChoose(text) }) }
        }
    }
}
