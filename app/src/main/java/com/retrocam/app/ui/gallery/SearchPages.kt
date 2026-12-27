package com.retrocam.app.ui.gallery

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.retrocam.app.search.ColourName
import com.retrocam.app.search.IndexLine
import com.retrocam.app.search.PhotoIndex
import com.retrocam.app.search.UnknownWord
import com.retrocam.app.search.putRight
import com.retrocam.app.storage.GalleryEntry
import com.retrocam.app.ui.AppIcon
import com.retrocam.app.ui.BlockTitle
import com.retrocam.app.ui.IconAction
import com.retrocam.app.ui.Note
import com.retrocam.app.ui.SearchField
import com.retrocam.app.ui.WordTab
import com.retrocam.app.ui.kit.Corners
import com.retrocam.app.ui.kit.EngravedText
import com.retrocam.app.ui.kit.Hairline
import com.retrocam.app.ui.kit.pushKey
import com.retrocam.app.ui.kit.rememberHeavyFling
import com.retrocam.app.ui.theme.Finish
import com.retrocam.app.ui.theme.RetroTextPrimary
import com.retrocam.app.ui.theme.RetroTextSecondary

/** Takes the place of the title while somebody searches: the words, ways to go on with them, and what is wrong with them. */
@Composable
fun SearchHead(
    query: String,
    completions: List<IndexLine>,
    unknown: List<UnknownWord>,
    learning: Learning?,
    isBlind: Boolean,
    onQuery: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        Row(modifier = Modifier.fillMaxWidth().height(HEAD_HEIGHT).padding(start = 4.dp, end = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            IconAction(icon = AppIcon.BACK, label = "Kembali", onClick = onBack)
            SearchField(query = query, onQueryChange = onQuery, placeholder = "Cari kucing, pantai, kemarin, Canon", modifier = Modifier.weight(1f).padding(start = 4.dp))
        }
        if (completions.isNotEmpty()) {
            LazyRow(contentPadding = PaddingValues(horizontal = 9.dp)) {
                items(completions, key = { it.query }) { line -> WordTab(text = "${line.text}  ${line.count}", selected = false, onClick = { onQuery(line.query) }) }
            }
        }
        for (word in unknown) {
            val meant = word.meant
            Row(modifier = Modifier.fillMaxWidth().padding(start = 18.dp, end = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "“${word.word}” tidak dikenal.",
                    style = MaterialTheme.typography.bodySmall,
                    color = RetroTextSecondary,
                    modifier = Modifier.weight(1f).padding(vertical = 10.dp),
                )
                if (meant != null) WordTab(text = "Maksud Anda $meant?", selected = true, onClick = { onQuery(putRight(query, word)) })
            }
        }
        Hairline()
        SearchState(learning, isBlind)
    }
}

/** Takes the place of the words when photos like another one are looked for. */
@Composable
fun AlikeHead(photo: ImageBitmap?, learning: Learning?, isBlind: Boolean, onBack: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier) {
        Row(modifier = Modifier.fillMaxWidth().height(HEAD_HEIGHT).padding(start = 4.dp, end = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            IconAction(icon = AppIcon.BACK, label = "Kembali", onClick = onBack)
            Spacer(Modifier.width(4.dp))
            if (photo != null) {
                Image(bitmap = photo, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.size(44.dp).clip(Corners.picture))
            } else {
                Box(Modifier.size(44.dp).clip(Corners.picture).background(Finish.current.plate))
            }
            Text(text = "Mirip dengan ini", style = MaterialTheme.typography.titleMedium, color = RetroTextPrimary, modifier = Modifier.padding(start = 13.dp))
        }
        Hairline()
        SearchState(learning, isBlind)
    }
}

@Composable
private fun SearchState(learning: Learning?, isBlind: Boolean) {
    if (isBlind) {
        Note("Isi foto tidak bisa dikenali di HP ini, jadi pencarian memakai kamera, lensa, film, paket, dan tanggalnya.")
        Hairline()
    } else if (learning != null) {
        WorkLine(learning.text, learning.part)
    }
}

/** Everything that can be found, like the last pages of a book. */
@Composable
fun IndexPages(index: PhotoIndex, state: LazyListState, onLine: (IndexLine) -> Unit, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier) {
        val columns = (maxWidth / COLUMN_WIDTH).toInt().coerceAtLeast(2)
        LazyColumn(state = state, flingBehavior = rememberHeavyFling(), contentPadding = PaddingValues(bottom = 18.dp), modifier = Modifier.fillMaxSize()) {
            for (part in index.parts) {
                // Read from top to bottom, one column after the other.
                val rows = (part.lines.size + columns - 1) / columns
                item(key = part.title) { BlockTitle(part.title) }
                items(count = rows, key = { "${part.title} $it" }) { row ->
                    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                        for (column in 0 until columns) {
                            if (column > 0) Box(Modifier.width(1.dp).fillMaxHeight().background(Finish.current.line))
                            val line = part.lines.getOrNull(row + column * rows)
                            if (line == null) Spacer(Modifier.weight(1f)) else IndexWord(line, onLine, Modifier.weight(1f))
                        }
                    }
                    Hairline()
                }
            }
        }
    }
}

@Composable
private fun IndexWord(line: IndexLine, onLine: (IndexLine) -> Unit, modifier: Modifier) {
    Row(
        modifier = modifier
            .fillMaxHeight()
            .pushKey(depth = 0.02f) { onLine(line) }
            .semantics(mergeDescendants = true) { contentDescription = "${line.text}, ${line.count}" }
            .heightIn(min = 42.dp)
            .padding(start = 18.dp, end = 14.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        paintOf(line)?.let { Box(Modifier.padding(end = 10.dp).size(11.dp).clip(Corners.picture).background(it)) }
        Text(
            text = line.text,
            style = MaterialTheme.typography.labelLarge,
            color = RetroTextPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).clearAndSetSemantics { },
        )
        EngravedText("${line.count}", color = RetroTextSecondary, modifier = Modifier.padding(start = 8.dp).clearAndSetSemantics { })
    }
}

/** The lines of colours show them. "Merah" alone could also be the name of something else, so the query decides. */
private fun paintOf(line: IndexLine): Color? {
    if (!line.query.startsWith("warna ")) return null
    return when (ColourName.entries.firstOrNull { it.label == line.text }) {
        ColourName.RED -> Color(0xFFC8372D)
        ColourName.ORANGE -> Color(0xFFE07B28)
        ColourName.YELLOW -> Color(0xFFE3BE3C)
        ColourName.GREEN -> Color(0xFF5E8A4C)
        ColourName.BLUE -> Color(0xFF3F78B0)
        ColourName.PURPLE -> Color(0xFF7C5A9E)
        ColourName.PINK -> Color(0xFFE08FA6)
        ColourName.BROWN -> Color(0xFF7A5236)
        else -> null
    }
}

/** The answer: first what fits, and below it what perhaps does. */
fun LazyGridScope.answer(found: Found, tile: @Composable (GalleryEntry) -> Unit) {
    fun title(text: String) = item(key = text, span = { GridItemSpan(maxLineSpan) }) { BlockTitle(text, Modifier.padding(bottom = 3.dp)) }
    if (found.sure.isNotEmpty()) title("${found.sure.size} cocok")
    items(found.sure, key = { it.mediaId }) { tile(it) }
    if (found.maybe.isNotEmpty()) title("${found.maybe.size} mungkin juga")
    items(found.maybe, key = { it.mediaId }) { tile(it) }
}

/** Stands where the contact sheet would be. */
@Composable
fun NothingThere(text: String, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize().padding(36.dp), contentAlignment = Alignment.Center) {
        Text(text = text, style = MaterialTheme.typography.bodyMedium, color = RetroTextSecondary, textAlign = TextAlign.Center)
    }
}

private val HEAD_HEIGHT = 60.dp
private val COLUMN_WIDTH = 178.dp
