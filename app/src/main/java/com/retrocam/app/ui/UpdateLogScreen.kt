package com.retrocam.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.retrocam.app.recipe.AppUpdate
import com.retrocam.app.ui.theme.RetroAmber
import com.retrocam.app.ui.theme.RetroDarkBackground
import com.retrocam.app.ui.theme.RetroSurface
import com.retrocam.app.ui.theme.RetroTextPrimary
import com.retrocam.app.ui.theme.RetroTextSecondary

@Composable
fun UpdateLogScreen(
    updates: List<AppUpdate>,
    installedVersion: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(RetroDarkBackground),
    ) {
        ScreenHeader(title = "Riwayat pembaruan", onBack = onBack)
        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            items(updates, key = { it.version }) { update ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(RetroSurface)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Versi ${update.version}",
                                style = MaterialTheme.typography.titleMedium,
                                color = RetroTextPrimary,
                            )
                            Text(
                                text = update.date,
                                style = MaterialTheme.typography.bodySmall,
                                color = RetroTextSecondary,
                            )
                        }
                        if (update.version == installedVersion) {
                            Text(
                                text = "Terpasang",
                                style = MaterialTheme.typography.labelMedium,
                                color = RetroAmber,
                            )
                        }
                    }
                    UpdateLines("Ditambahkan", update.added)
                    UpdateLines("Diubah", update.changed)
                    UpdateLines("Diperbaiki", update.fixed)
                }
            }
        }
    }
}

@Composable
private fun UpdateLines(title: String, lines: List<String>) {
    if (lines.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(text = title, style = MaterialTheme.typography.labelLarge, color = RetroTextSecondary)
        for (line in lines) {
            Row {
                Text(text = "•", style = MaterialTheme.typography.bodyMedium, color = RetroTextSecondary)
                Text(
                    text = line,
                    style = MaterialTheme.typography.bodyMedium,
                    color = RetroTextPrimary,
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
        }
    }
}
