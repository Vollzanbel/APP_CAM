package com.retrocam.app.ui.film

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.retrocam.app.ui.DrawerTitle
import com.retrocam.app.ui.kit.Drawer
import com.retrocam.app.ui.kit.Hairline
import com.retrocam.app.ui.kit.LeverSwitch
import com.retrocam.app.ui.kit.pushKey
import com.retrocam.app.ui.marked
import com.retrocam.app.ui.theme.RetroAccent
import com.retrocam.app.ui.theme.RetroTextPrimary
import com.retrocam.app.ui.theme.RetroTextSecondary
import com.retrocam.app.video.VideoShape

/** The shape of the picture, and whether the rest of a usual screen is filled with black. */
@Composable
fun BoxScope.ShapeDrawer(visible: Boolean, film: FilmValues, onDismiss: () -> Unit, side: Boolean = false) {
    val order = film.order
    Drawer(
        visible = visible,
        side = side,
        onDismiss = onDismiss,
        head = { DrawerTitle("Bentuk video", closeLabel = "Tutup bentuk", onDismiss = onDismiss) },
    ) {
        // On its side the drawer is narrow, so the shapes of the cinema get a row of their own.
        for (row in if (side) VideoShape.entries.groupBy { it.cinema }.values else listOf(VideoShape.entries)) {
            Row(modifier = Modifier.fillMaxWidth()) {
                for (shape in row) ShapeKey(shape, film.heldUpright, selected = shape == order.shape, onClick = { film.change(order.copy(shape = shape)) })
            }
            Hairline()
        }
        Text(
            text = order.shape.about + if (order.shape.cinema && film.heldUpright) ". Pegang HP mendatar agar gambarnya besar." else ".",
            style = MaterialTheme.typography.bodySmall,
            color = RetroTextSecondary,
            modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 12.dp),
        )
        Row(modifier = Modifier.fillMaxWidth().padding(start = 18.dp, end = 16.dp, top = 12.dp, bottom = 22.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f).padding(end = 14.dp)) {
                Text(text = "Batang hitam", style = MaterialTheme.typography.titleSmall, color = RetroTextPrimary)
                Text(text = "Berkasnya tetap 16:9 dan sisanya hitam, pas untuk TV.", style = MaterialTheme.typography.bodySmall, color = RetroTextSecondary)
            }
            LeverSwitch(on = order.bars, description = "Batang hitam", enabled = order.shape != VideoShape.WIDE, onChange = { film.change(order.copy(bars = it)) })
        }
    }
}

@Composable
private fun RowScope.ShapeKey(shape: VideoShape, heldUpright: Boolean, selected: Boolean, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .weight(1f)
            .marked(selected)
            .pushKey(role = Role.RadioButton, onClick = onClick)
            .semantics { this.selected = selected }
            .height(82.dp)
            .padding(vertical = 13.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(modifier = Modifier.size(32.dp), contentAlignment = Alignment.Center) {
            val aspect = if (heldUpright && !shape.cinema) 1f / shape.ratio else shape.ratio
            Box(Modifier.aspectRatio(aspect, matchHeightConstraintsFirst = aspect < 1f).border(1.6.dp, if (selected) RetroAccent else RetroTextSecondary, RoundedCornerShape(1.5.dp)))
        }
        Spacer(modifier = Modifier.weight(1f))
        Text(
            text = shape.label(heldUpright),
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) RetroAccent else RetroTextPrimary,
            maxLines = 1,
            softWrap = false,
        )
    }
}
