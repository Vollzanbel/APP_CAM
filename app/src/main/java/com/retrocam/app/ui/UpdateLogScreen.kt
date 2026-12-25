package com.retrocam.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.dp
import com.retrocam.app.recipe.AppUpdate
import com.retrocam.app.ui.kit.EngravedLabel
import com.retrocam.app.ui.kit.EngravedText
import com.retrocam.app.ui.kit.Hairline
import com.retrocam.app.ui.kit.rememberHeavyFling
import com.retrocam.app.ui.theme.Engraving
import com.retrocam.app.ui.theme.RetroAccent
import com.retrocam.app.ui.theme.RetroTextPrimary
import com.retrocam.app.ui.theme.RetroTextSecondary

@Composable
fun UpdateLogScreen(updates: List<AppUpdate>, installedVersion: String, onBack: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxSize()) {
        ScreenHeader(title = "Riwayat pembaruan", onBack = onBack)
        LazyColumn(
            contentPadding = PaddingValues(bottom = 28.dp),
            flingBehavior = rememberHeavyFling(),
            modifier = Modifier.weight(1f).fillMaxWidth(),
        ) {
            items(updates, key = { it.version }) { update ->
                Row(modifier = Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 20.dp, bottom = 20.dp)) {
                    // The version stands in the margin, like the number of a page.
                    Column(modifier = Modifier.width(92.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        val installed = update.version == installedVersion
                        EngravedText(update.version, style = Engraving.markLarge, color = if (installed) RetroAccent else RetroTextPrimary)
                        if (installed) EngravedLabel("Terpasang", color = RetroAccent)
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(text = update.date, style = MaterialTheme.typography.labelLarge, color = RetroTextSecondary)
                        UpdateLines("Ditambahkan", update.added)
                        UpdateLines("Diubah", update.changed)
                        UpdateLines("Diperbaiki", update.fixed)
                    }
                }
                Hairline()
            }
        }
    }
}

@Composable
private fun UpdateLines(title: String, lines: List<String>) {
    if (lines.isEmpty()) return
    val accent = RetroAccent
    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        EngravedLabel(title)
        for (line in lines) {
            Text(
                text = line,
                style = MaterialTheme.typography.bodyMedium,
                color = RetroTextPrimary,
                modifier = Modifier
                    .drawBehind { drawRect(accent, Offset(0f, 9.dp.toPx()), Size(6.dp.toPx(), 1.5.dp.toPx())) }
                    .padding(start = 15.dp),
            )
        }
    }
}
