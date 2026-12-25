package com.retrocam.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.retrocam.app.camera.PhotoResult
import com.retrocam.app.settings.AppSettings
import com.retrocam.app.ui.kit.Feel
import com.retrocam.app.ui.kit.Hairline
import com.retrocam.app.ui.kit.LeverSwitch
import com.retrocam.app.ui.kit.LocalTouch
import com.retrocam.app.ui.kit.VibrationLevel
import com.retrocam.app.ui.kit.fadingSides
import com.retrocam.app.ui.kit.pushKey
import com.retrocam.app.ui.kit.rememberHeavyFling
import com.retrocam.app.ui.pro.GridKind
import com.retrocam.app.ui.theme.Finish
import com.retrocam.app.ui.theme.RetroAccent
import com.retrocam.app.ui.theme.RetroError
import com.retrocam.app.ui.theme.RetroTextPrimary
import com.retrocam.app.ui.theme.RetroTextSecondary

/** Pages and links the settings lead to. */
enum class SettingsLink { GUIDE, UPDATE_LOG, DOWNLOAD, LICENSES, CALIBRATION }

/** What the app says about itself. */
data class AboutApp(val version: String, val collection: String, val brokenRecipes: Int = 0)

@Composable
fun SettingsScreen(
    settings: AppSettings,
    onChange: (AppSettings) -> Unit,
    about: AboutApp,
    onOpen: (SettingsLink) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize()) {
        ScreenHeader(title = "Pengaturan", onBack = onBack)
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState(), flingBehavior = rememberHeavyFling())
                .padding(bottom = 28.dp),
        ) {
            BlockTitle("Badan kamera")
            FinishRow(settings.finish) { onChange(settings.copy(finish = it)) }
            ChoiceBar(
                title = "Getaran",
                detail = "Terasa saat cincin diputar dan tombol ditekan. Mengikuti setelan getar HP.",
                choices = VibrationLevel.entries,
                selected = settings.vibration,
                label = { it.label },
                onSelect = { onChange(settings.copy(vibration = it)) },
            )
            SwitchRow(
                title = "Suara",
                detail = "Bunyi rana, cincin, dan tombol. Mengikuti mode senyap HP.",
                on = settings.sounds,
                onChange = { onChange(settings.copy(sounds = it)) },
            )

            BlockTitle("Kamera")
            SwitchRow(
                title = "Cincin kekuatan efek",
                detail = "Muncul sebentar di tengah gambar setelah Anda memilih kamera, lensa, film, atau paket.",
                on = settings.effectDial,
                onChange = { onChange(settings.copy(effectDial = it)) },
            )
            ChoiceBar(
                title = "Garis bantu",
                detail = "Membantu menata gambar. Tidak ikut tersimpan di foto.",
                choices = listOf(null) + GridKind.entries,
                selected = settings.gridKind.takeIf { settings.grid },
                label = { it?.label ?: "Tanpa" },
                onSelect = { onChange(settings.copy(grid = it != null, gridKind = it ?: settings.gridKind)) },
            )
            SwitchRow(
                title = "Garis datar",
                detail = "Garis di tengah gambar yang menyala saat HP sudah lurus.",
                on = settings.level,
                onChange = { onChange(settings.copy(level = it)) },
            )
            SwitchRow(
                title = "Tombol volume untuk memotret",
                detail = "Hanya di layar kamera.",
                on = settings.volumeShutter,
                onChange = { onChange(settings.copy(volumeShutter = it)) },
            )

            BlockTitle("Hasil foto")
            for (choice in PhotoResult.entries) {
                IndexRow(
                    title = choice.label,
                    description = choice.detail,
                    selected = choice == settings.photoResult,
                    onClick = { onChange(settings.copy(photoResult = choice)) },
                )
            }
            SwitchRow(
                title = "Simpan juga foto asli",
                detail = "Foto tanpa gaya, di album RetroCam Asli. Memakai lebih banyak memori.",
                on = settings.keepOriginal,
                onChange = { onChange(settings.copy(keepOriginal = it)) },
            )

            BlockTitle("Tentang")
            InfoRow(title = "Lokasi foto", detail = "Pictures/RetroCam")
            InfoRow(title = "Koleksi", detail = about.collection)
            if (about.brokenRecipes > 0) {
                InfoRow(
                    title = "Resep gagal dimuat",
                    detail = "${about.brokenRecipes} berkas. Rinciannya ada di Kalibrasi.",
                    isError = true,
                )
            }
            LinkRow(title = "Riwayat pembaruan", detail = "Versi ${about.version}") { onOpen(SettingsLink.UPDATE_LOG) }
            LinkRow(title = "Unduh versi terbaru", detail = "Membuka halaman unduhan di peramban. Pasang di atas versi ini, foto dan pilihan tetap ada.") { onOpen(SettingsLink.DOWNLOAD) }
            LinkRow(title = "Lihat panduan lagi", detail = "Perkenalan, perbandingan hasil foto, dan penjelasan fitur muncul kembali.") { onOpen(SettingsLink.GUIDE) }
            LinkRow(title = "Lisensi", detail = "Huruf dan komponen buatan orang lain yang dipakai aplikasi ini.") { onOpen(SettingsLink.LICENSES) }

            BlockTitle("Untuk pengujian")
            SwitchRow(
                title = "Info performa",
                detail = "Tampilkan waktu proses gambar di layar kamera.",
                on = settings.showPerformance,
                onChange = { onChange(settings.copy(showPerformance = it)) },
            )
            LinkRow(title = "Kalibrasi", detail = "Atur nilai efek dan periksa resep.") { onOpen(SettingsLink.CALIBRATION) }
        }
    }
}

/** The versions this camera comes in, as chips of painted metal. */
@Composable
private fun FinishRow(chosen: Finish, onChoose: (Finish) -> Unit) {
    Column {
        Row(modifier = Modifier.fillMaxWidth()) {
            for (finish in Finish.entries) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .marked(finish == chosen)
                        .pushKey(role = Role.RadioButton, onClick = { onChoose(finish) })
                        .semantics {
                            selected = finish == chosen
                            contentDescription = "Badan ${finish.label}"
                        }
                        .padding(top = 14.dp, bottom = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Canvas(Modifier.size(width = 46.dp, height = 34.dp)) { drawFinish(finish) }
                    Text(
                        text = finish.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (finish == chosen) RetroAccent else RetroTextPrimary,
                        maxLines = 1,
                    )
                }
            }
        }
        Hairline()
    }
}

/** Body paint with a piece of the ring and the marker, as a small sample. */
private fun DrawScope.drawFinish(finish: Finish) {
    val corner = CornerRadius(3.dp.toPx())
    drawRoundRect(finish.plateHigh, cornerRadius = corner)
    val top = size.height * 0.38f
    val height = size.height * 0.40f
    drawRect(Brush.verticalGradient(listOf(finish.ringLight, finish.ringMiddle, finish.ringDark), startY = top, endY = top + height), Offset(0f, top), Size(size.width, height))
    val lines = 9
    for (index in 1 until lines) {
        val x = size.width * index / lines
        drawLine(finish.ringInk.copy(alpha = 0.7f), Offset(x, top + height * 0.45f), Offset(x, top + height * 0.82f), 1.dp.toPx())
    }
    drawRect(finish.accent, Offset(size.width / 2f - 1.dp.toPx(), top - 2.dp.toPx()), Size(2.dp.toPx(), height * 0.5f))
    drawRoundRect(Color.White.copy(alpha = 0.18f), cornerRadius = corner, style = Stroke(1.dp.toPx()))
}

@Composable
private fun SwitchRow(title: String, detail: String, on: Boolean, onChange: (Boolean) -> Unit) {
    val touch = LocalTouch.current
    Ruled(
        modifier = Modifier.toggleable(value = on, role = Role.Switch) {
            touch.feel(Feel.SWITCH)
            onChange(it)
        },
    ) {
        RowText(title = title, detail = detail, modifier = Modifier.weight(1f).padding(end = 18.dp))
        // The row is the switch; the lever only shows its position.
        LeverSwitch(on = on, description = title, onChange = onChange, modifier = Modifier.clearAndSetSemantics { })
    }
}

@Composable
private fun <T> ChoiceBar(title: String, detail: String, choices: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit) {
    Column {
        RowText(title = title, detail = detail, modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 12.dp))
        val place = rememberScrollState()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .fadingSides(before = { place.canScrollBackward }, after = { place.canScrollForward })
                .horizontalScroll(place, flingBehavior = rememberHeavyFling())
                .padding(start = 9.dp, end = 9.dp, top = 2.dp, bottom = 5.dp),
        ) {
            for (choice in choices) WordTab(text = label(choice), selected = choice == selected, onClick = { onSelect(choice) })
        }
        Hairline()
    }
}

@Composable
private fun LinkRow(title: String, detail: String, onClick: () -> Unit) {
    Ruled(modifier = Modifier.pushKey(depth = 0.012f, onClick = onClick)) {
        RowText(title = title, detail = detail, modifier = Modifier.weight(1f).padding(end = 14.dp))
        LineIcon(icon = AppIcon.CHEVRON, tint = RetroTextSecondary, modifier = Modifier.size(16.dp))
    }
}

@Composable
private fun InfoRow(title: String, detail: String, isError: Boolean = false) {
    Ruled { RowText(title = title, detail = detail, detailIsError = isError) }
}

/** One line of the list, closed by a hairline. */
@Composable
private fun Ruled(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    Column {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .heightIn(min = 58.dp)
                .padding(horizontal = 18.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            content = content,
        )
        Hairline()
    }
}

@Composable
private fun RowText(title: String, detail: String, modifier: Modifier = Modifier, detailIsError: Boolean = false) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(text = title, style = MaterialTheme.typography.titleSmall, color = RetroTextPrimary)
        Text(
            text = detail,
            style = MaterialTheme.typography.bodySmall,
            color = if (detailIsError) RetroError else RetroTextSecondary,
        )
    }
}
