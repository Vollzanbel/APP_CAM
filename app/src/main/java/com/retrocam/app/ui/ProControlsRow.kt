package com.retrocam.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.retrocam.app.camera.ProDial
import com.retrocam.app.camera.ProExposure
import com.retrocam.app.camera.ProLimits
import com.retrocam.app.camera.ProMath
import com.retrocam.app.camera.ProSettings
import com.retrocam.app.camera.ProWhiteBalance
import com.retrocam.app.ui.theme.RetroAmber
import com.retrocam.app.ui.theme.RetroSurface
import com.retrocam.app.ui.theme.RetroTextPrimary
import com.retrocam.app.ui.theme.RetroTextSecondary
import kotlin.math.roundToInt

/**
 * Manual controls in the place of the zoom ruler: four values, or the slider of the [open] one. Same
 * height as [LensControlsRow], because a resized viewfinder reopens the camera.
 */
@Composable
fun ProControlsRow(
    limits: ProLimits,
    settings: ProSettings,
    measured: ProExposure?,
    open: ProDial?,
    onOpen: (ProDial?) -> Unit,
    onChange: (ProSettings) -> Unit,
    modifier: Modifier = Modifier,
) {
    val exposure = ProMath.exposure(settings, measured, limits) ?: measured
    fun valueOf(dial: ProDial): String = when (dial) {
        ProDial.ISO -> exposure?.iso?.toString() ?: "Auto"
        ProDial.SHUTTER -> exposure?.let { ProMath.formatShutter(ProMath.standardShutter(it.shutterNs, limits)) } ?: "Auto"
        ProDial.WHITE_BALANCE -> settings.whiteBalance.label
        ProDial.FOCUS -> settings.focus?.let(ProMath::formatFocus) ?: "Auto"
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(44.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (open == null || !limits.supports(open)) {
            for (dial in ProDial.entries) {
                DialChip(
                    label = dial.label,
                    value = if (limits.supports(dial)) valueOf(dial) else "-",
                    manual = !settings.isAuto(dial),
                    enabled = limits.supports(dial),
                    onClick = { onOpen(dial) },
                )
            }
            return@Row
        }
        ViewfinderChip(
            text = "Auto",
            active = settings.isAuto(open),
            onClick = { onChange(settings.withAuto(open)) },
            container = RetroSurface,
        )
        when (open) {
            ProDial.ISO -> {
                val stops = ProMath.isoStops(limits)
                StopSlider(
                    label = "ISO",
                    count = stops.size,
                    index = ProMath.nearestIso(stops, (exposure ?: ProMath.TYPICAL).iso),
                    onIndex = { stops.getOrNull(it)?.let { iso -> onChange(settings.copy(iso = iso)) } },
                )
            }
            ProDial.SHUTTER -> {
                val stops = ProMath.shutterStops(limits)
                StopSlider(
                    label = "Kecepatan rana",
                    count = stops.size,
                    index = ProMath.nearestShutter(stops, (exposure ?: ProMath.TYPICAL).shutterNs),
                    onIndex = { stops.getOrNull(it)?.let { time -> onChange(settings.copy(shutterNs = time)) } },
                )
            }
            ProDial.FOCUS -> ProSlider(
                label = "Jarak fokus",
                value = settings.focus ?: 0f,
                range = 0f..1f,
                onValue = { onChange(settings.copy(focus = it)) },
            )
            ProDial.WHITE_BALANCE -> LazyRow(
                modifier = Modifier.weight(1f),
                // Starts with the chosen one in view.
                state = rememberLazyListState((limits.whiteBalances.indexOf(settings.whiteBalance) - 1).coerceAtLeast(0)),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                items(limits.whiteBalances.filter { it != ProWhiteBalance.AUTO }, key = { it.name }) { choice ->
                    FilterPill(
                        text = choice.label,
                        selected = choice == settings.whiteBalance,
                        onClick = { onChange(settings.copy(whiteBalance = choice)) },
                    )
                }
            }
        }
        ViewfinderChip(
            text = if (open == ProDial.WHITE_BALANCE) "Tutup" else valueOf(open),
            active = !settings.isAuto(open),
            icon = AppIcon.CLOSE,
            onClick = { onOpen(null) },
            container = RetroSurface,
        )
    }
}

@Composable
private fun RowScope.DialChip(label: String, value: String, manual: Boolean, enabled: Boolean, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .weight(1f)
            .fillMaxHeight()
            .clip(RoundedCornerShape(12.dp))
            .background(RetroSurface)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .alpha(if (enabled) 1f else 0.4f)
            .padding(horizontal = 4.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = RetroTextSecondary, maxLines = 1)
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            color = if (manual) RetroAmber else RetroTextPrimary,
            maxLines = 1,
        )
    }
}

@Composable
private fun RowScope.StopSlider(label: String, count: Int, index: Int, onIndex: (Int) -> Unit) {
    val sounds = LocalUiSounds.current
    ProSlider(
        label = label,
        value = index.toFloat(),
        range = 0f..(count - 1).coerceAtLeast(1).toFloat(),
        onValue = { value ->
            val next = value.roundToInt()
            if (next != index) {
                sounds.play(UiSound.TICK)
                onIndex(next)
            }
        },
    )
}

@Composable
private fun RowScope.ProSlider(label: String, value: Float, range: ClosedFloatingPointRange<Float>, onValue: (Float) -> Unit) {
    Box(modifier = Modifier.weight(1f)) {
        Slider(
            value = value.coerceIn(range),
            onValueChange = onValue,
            valueRange = range,
            modifier = Modifier.semantics { contentDescription = label },
            colors = SliderDefaults.colors(
                thumbColor = RetroAmber,
                activeTrackColor = RetroAmber,
                inactiveTrackColor = RetroTextPrimary.copy(alpha = 0.3f),
            ),
        )
    }
}
