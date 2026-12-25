package com.retrocam.app.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import com.retrocam.app.camera.FrameRatio
import com.retrocam.app.ui.kit.Corners
import com.retrocam.app.ui.kit.Drawer
import com.retrocam.app.ui.kit.EngravedLabel
import com.retrocam.app.ui.kit.EngravedText
import com.retrocam.app.ui.kit.Hairline
import com.retrocam.app.ui.kit.plate
import com.retrocam.app.ui.kit.pushKey
import com.retrocam.app.ui.theme.Engraving
import com.retrocam.app.ui.theme.Finish
import com.retrocam.app.ui.theme.RetroAccent
import com.retrocam.app.ui.theme.RetroTextPrimary
import com.retrocam.app.ui.theme.RetroTextSecondary

/**
 * Picture shape: the camera's own ([chosen] = null), a preset, or free numbers. Every tap shows live.
 * On its [side] the phone is held sideways, so shapes and numbers are shown the way they are seen then.
 */
@Composable
fun BoxScope.RatioDrawer(
    visible: Boolean,
    chosen: FrameRatio?,
    cameraRatio: FrameRatio,
    onChoose: (FrameRatio?) -> Unit,
    onDismiss: () -> Unit,
    side: Boolean = false,
) {
    fun FrameRatio.asSeen() = if (side) turned() else this
    val current = (chosen ?: cameraRatio).asSeen()
    val chooseSeen = { ratio: FrameRatio -> onChoose(ratio.asSeen()) }
    Drawer(
        visible = visible,
        side = side,
        onDismiss = onDismiss,
        head = { DrawerTitle("Rasio foto", closeLabel = "Tutup rasio", onDismiss = onDismiss) },
    ) {
        Row(modifier = Modifier.fillMaxWidth()) {
            RatioChoice("Auto", cameraRatio.asSeen(), selected = chosen == null, onClick = { onChoose(null) }, modifier = Modifier.weight(1f))
            for (preset in FrameRatio.PRESETS) {
                RatioChoice(preset.formatName, preset.asSeen(), selected = chosen?.sameShapeAs(preset) == true, onClick = { onChoose(preset) }, modifier = Modifier.weight(1f))
            }
        }
        Hairline()
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 8.dp, top = 14.dp, bottom = 22.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SideStepper("Lebar", current.width, change = { current.copy(width = it) }, onChoose = chooseSeen, modifier = Modifier.weight(1f))
            SideStepper("Tinggi", current.height, change = { current.copy(height = it) }, onChoose = chooseSeen, modifier = Modifier.weight(1f))
            IconAction(icon = AppIcon.TURN, label = "Putar tegak atau mendatar", enabled = current.width != current.height, onClick = { chooseSeen(current.turned()) })
        }
    }
}

/** Title and close key of a drawer without tabs. */
@Composable
fun androidx.compose.foundation.layout.RowScope.DrawerTitle(text: String, closeLabel: String, onDismiss: () -> Unit) {
    EngravedText(text, style = Engraving.markLarge, color = RetroTextPrimary, modifier = Modifier.weight(1f))
    IconAction(icon = AppIcon.CLOSE, label = closeLabel, onClick = onDismiss)
}

@Composable
private fun RatioChoice(label: String, shape: FrameRatio, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val tint = if (selected) RetroAccent else RetroTextSecondary
    Column(
        modifier = modifier
            .marked(selected)
            .pushKey(role = Role.RadioButton, onClick = onClick)
            .semantics { this.selected = selected }
            .height(82.dp)
            .padding(vertical = 13.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(modifier = Modifier.size(30.dp), contentAlignment = Alignment.Center) {
            val aspect = shape.displayAspect(isLandscapeDisplay = false)
            Box(Modifier.aspectRatio(aspect, matchHeightConstraintsFirst = aspect < 1f).border(1.6.dp, tint, RoundedCornerShape(1.5.dp)))
        }
        Spacer(modifier = Modifier.weight(1f))
        Text(text = label, style = MaterialTheme.typography.labelMedium, color = if (selected) RetroAccent else RetroTextPrimary, maxLines = 1)
    }
}

/** Free value for one side; steps that would make the picture too narrow are switched off. */
@Composable
private fun SideStepper(name: String, value: Int, change: (Int) -> FrameRatio, onChoose: (FrameRatio) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier = modifier.height(56.dp).plate(Corners.key, Finish.current.plateHigh), verticalAlignment = Alignment.CenterVertically) {
        val less = change(value - 1)
        val more = change(value + 1)
        IconAction(icon = AppIcon.MINUS, label = "Kurangi $name", enabled = less.isValid, onClick = { onChoose(less) })
        Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            EngravedLabel(name)
            EngravedText(text = value.toString(), style = Engraving.markLarge, color = RetroTextPrimary)
        }
        IconAction(icon = AppIcon.PLUS, label = "Tambah $name", enabled = more.isValid, onClick = { onChoose(more) })
    }
}
