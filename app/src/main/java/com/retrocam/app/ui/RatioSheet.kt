package com.retrocam.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.retrocam.app.camera.FrameRatio
import com.retrocam.app.ui.theme.RetroAmber
import com.retrocam.app.ui.theme.RetroDarkBackground
import com.retrocam.app.ui.theme.RetroSurface
import com.retrocam.app.ui.theme.RetroTextPrimary
import com.retrocam.app.ui.theme.RetroTextSecondary

/**
 * Picture shape: the camera's own ([chosen] = null), a preset, or free numbers. Every tap shows live.
 * As a [sidePanel] the phone lies on its side, so shapes and numbers are shown the way they are seen then.
 */
@Composable
fun RatioSheet(
    chosen: FrameRatio?,
    cameraRatio: FrameRatio,
    onChoose: (FrameRatio?) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    sidePanel: Boolean = false,
) {
    fun FrameRatio.asSeen() = if (sidePanel) turned() else this
    val current = (chosen ?: cameraRatio).asSeen()
    val chooseSeen = { ratio: FrameRatio -> onChoose(ratio.asSeen()) }
    Surface(
        modifier = modifier.then(
            if (sidePanel) Modifier.width(380.dp).fillMaxHeight() else Modifier.fillMaxWidth(),
        ),
        color = RetroDarkBackground,
        shape = if (sidePanel) RectangleShape else RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
    ) {
        Column(
            modifier = Modifier.padding(top = 8.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.padding(start = 20.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Rasio foto",
                    style = MaterialTheme.typography.titleSmall,
                    color = RetroTextPrimary,
                    modifier = Modifier.weight(1f),
                )
                IconAction(icon = AppIcon.CLOSE, label = "Tutup rasio", onClick = onDismiss)
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                RatioCard(
                    label = "Auto",
                    shape = cameraRatio.asSeen(),
                    selected = chosen == null,
                    onClick = { onChoose(null) },
                    modifier = Modifier.weight(1f),
                )
                for (preset in FrameRatio.PRESETS) {
                    RatioCard(
                        label = preset.formatName,
                        shape = preset.asSeen(),
                        selected = chosen?.sameShapeAs(preset) == true,
                        onClick = { onChoose(preset) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SideStepper(
                    name = "Lebar",
                    value = current.width,
                    change = { current.copy(width = it) },
                    onChoose = chooseSeen,
                    modifier = Modifier.weight(1f),
                )
                SideStepper(
                    name = "Tinggi",
                    value = current.height,
                    change = { current.copy(height = it) },
                    onChoose = chooseSeen,
                    modifier = Modifier.weight(1f),
                )
                IconAction(
                    icon = AppIcon.TURN,
                    label = "Putar tegak atau mendatar",
                    enabled = current.width != current.height,
                    onClick = { chooseSeen(current.turned()) },
                )
            }
        }
    }
}

@Composable
private fun RatioCard(
    label: String,
    shape: FrameRatio,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val corner = RoundedCornerShape(14.dp)
    val tint = if (selected) RetroAmber else RetroTextSecondary
    Column(
        modifier = modifier
            .height(72.dp)
            .clip(corner)
            .background(RetroSurface)
            .then(if (selected) Modifier.border(1.5.dp, RetroAmber, corner) else Modifier)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .semantics { this.selected = selected }
            .padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(modifier = Modifier.size(28.dp), contentAlignment = Alignment.Center) {
            val aspect = shape.displayAspect(isLandscapeDisplay = false)
            Box(
                modifier = Modifier
                    .aspectRatio(aspect, matchHeightConstraintsFirst = aspect < 1f)
                    .border(1.5.dp, tint, RoundedCornerShape(3.dp)),
            )
        }
        Spacer(modifier = Modifier.weight(1f))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) RetroAmber else RetroTextPrimary,
            maxLines = 1,
        )
    }
}

/** Free value for one side; steps that would make the picture too narrow are switched off. */
@Composable
private fun SideStepper(
    name: String,
    value: Int,
    change: (Int) -> FrameRatio,
    onChoose: (FrameRatio) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .height(56.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(RetroSurface),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val less = change(value - 1)
        val more = change(value + 1)
        IconAction(icon = AppIcon.MINUS, label = "Kurangi $name", enabled = less.isValid, onClick = { onChoose(less) })
        Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(text = value.toString(), style = MaterialTheme.typography.titleSmall, color = RetroTextPrimary)
            Text(
                text = name,
                style = MaterialTheme.typography.labelSmall,
                color = RetroTextSecondary,
                textAlign = TextAlign.Center,
                maxLines = 1,
            )
        }
        IconAction(icon = AppIcon.PLUS, label = "Tambah $name", enabled = more.isValid, onClick = { onChoose(more) })
    }
}
