package com.retrocam.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.retrocam.app.camera.PhotoResult
import com.retrocam.app.ui.theme.RetroAmber
import com.retrocam.app.ui.theme.RetroDarkBackground
import com.retrocam.app.ui.theme.RetroError
import com.retrocam.app.ui.theme.RetroSurface
import com.retrocam.app.ui.theme.RetroSurfaceBorder
import com.retrocam.app.ui.theme.RetroTextPrimary
import com.retrocam.app.ui.theme.RetroTextSecondary

@Composable
fun SettingsScreen(
    gridEnabled: Boolean,
    onToggleGrid: () -> Unit,
    volumeShutter: Boolean,
    onToggleVolumeShutter: () -> Unit,
    soundsEnabled: Boolean,
    onToggleSounds: () -> Unit,
    photoResult: PhotoResult,
    onChoosePhotoResult: (PhotoResult) -> Unit,
    keepOriginal: Boolean,
    onToggleKeepOriginal: () -> Unit,
    showPerformance: Boolean,
    onTogglePerformance: () -> Unit,
    catalogSummary: String,
    catalogErrorCount: Int,
    versionName: String,
    onOpenUpdateLog: () -> Unit,
    onOpenGuide: () -> Unit,
    onOpenCalibrationDebug: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(RetroDarkBackground),
    ) {
        ScreenHeader(title = "Pengaturan", onBack = onBack)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            SettingsGroup(title = "Kamera") {
                SwitchRow(
                    title = "Garis bantu",
                    detail = "Garis sepertiga untuk meluruskan foto. Tidak ikut tersimpan.",
                    checked = gridEnabled,
                    onToggle = onToggleGrid,
                )
                SwitchRow(
                    title = "Tombol volume untuk memotret",
                    detail = "Hanya di layar kamera.",
                    checked = volumeShutter,
                    onToggle = onToggleVolumeShutter,
                )
                SwitchRow(
                    title = "Suara",
                    detail = "Bunyi rana, zoom, dan pergantian mode. Mengikuti mode senyap HP.",
                    checked = soundsEnabled,
                    onToggle = onToggleSounds,
                )
            }
            SettingsGroup(title = "Hasil foto") {
                for (choice in PhotoResult.entries) {
                    ChoiceRow(
                        title = choice.label,
                        detail = choice.detail,
                        selected = choice == photoResult,
                        onClick = { onChoosePhotoResult(choice) },
                    )
                }
                SwitchRow(
                    title = "Simpan juga foto asli",
                    detail = "Foto tanpa gaya, di album RetroCam Asli. Memakai lebih banyak memori.",
                    checked = keepOriginal,
                    onToggle = onToggleKeepOriginal,
                )
            }
            SettingsGroup(title = "Tentang") {
                InfoRow(title = "Lokasi foto", detail = "Pictures/RetroCam")
                InfoRow(title = "Koleksi", detail = catalogSummary)
                if (catalogErrorCount > 0) {
                    InfoRow(
                        title = "Resep gagal dimuat",
                        detail = "$catalogErrorCount berkas. Rinciannya ada di Kalibrasi.",
                        isError = true,
                    )
                }
                LinkRow(
                    title = "Lihat panduan lagi",
                    detail = "Halaman perkenalan, perbandingan hasil foto, dan penjelasan fitur muncul kembali.",
                    onClick = onOpenGuide,
                )
                LinkRow(title = "Riwayat pembaruan", detail = "Versi $versionName", onClick = onOpenUpdateLog)
            }
            SettingsGroup(title = "Untuk pengujian") {
                SwitchRow(
                    title = "Info performa",
                    detail = "Tampilkan waktu proses gambar di layar kamera.",
                    checked = showPerformance,
                    onToggle = onTogglePerformance,
                )
                LinkRow(
                    title = "Kalibrasi",
                    detail = "Atur nilai efek dan periksa resep.",
                    onClick = onOpenCalibrationDebug,
                )
            }
        }
    }
}

@Composable
private fun SettingsGroup(title: String, content: @Composable ColumnScope.() -> Unit) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        color = RetroTextSecondary,
        modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 8.dp),
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(RetroSurface),
        content = content,
    )
}

@Composable
private fun SwitchRow(title: String, detail: String, checked: Boolean, onToggle: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Switch, onValueChange = { onToggle() })
            .heightIn(min = 64.dp)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RowText(
            title = title,
            detail = detail,
            modifier = Modifier
                .weight(1f)
                .padding(end = 16.dp),
        )
        Switch(
            checked = checked,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(
                checkedThumbColor = RetroDarkBackground,
                checkedTrackColor = RetroAmber,
                uncheckedThumbColor = RetroTextSecondary,
                uncheckedTrackColor = RetroSurfaceBorder,
                uncheckedBorderColor = RetroSurfaceBorder,
            ),
        )
    }
}

@Composable
private fun ChoiceRow(title: String, detail: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .heightIn(min = 64.dp)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RowText(
            title = title,
            detail = detail,
            modifier = Modifier
                .weight(1f)
                .padding(end = 16.dp),
        )
        RadioButton(
            selected = selected,
            onClick = null,
            colors = RadioButtonDefaults.colors(selectedColor = RetroAmber, unselectedColor = RetroTextSecondary),
        )
    }
}

@Composable
private fun LinkRow(title: String, detail: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 64.dp)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RowText(title = title, detail = detail, modifier = Modifier.weight(1f))
        LineIcon(icon = AppIcon.CHEVRON, tint = RetroTextSecondary, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun InfoRow(title: String, detail: String, isError: Boolean = false) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RowText(title = title, detail = detail, detailIsError = isError)
    }
}

@Composable
private fun RowText(
    title: String,
    detail: String,
    modifier: Modifier = Modifier,
    detailIsError: Boolean = false,
) {
    Column(modifier = modifier) {
        Text(text = title, style = MaterialTheme.typography.bodyLarge, color = RetroTextPrimary)
        Text(
            text = detail,
            style = MaterialTheme.typography.bodySmall,
            color = if (detailIsError) RetroError else RetroTextSecondary,
        )
    }
}
