package com.retrocam.app.ui.gallery

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.retrocam.app.ui.AppIcon
import com.retrocam.app.ui.LineIcon
import com.retrocam.app.ui.LoadingLine
import com.retrocam.app.ui.WordTab
import com.retrocam.app.ui.kit.AskDialog
import com.retrocam.app.ui.kit.DeskLine
import com.retrocam.app.ui.kit.Hairline
import com.retrocam.app.ui.kit.KeyTone
import com.retrocam.app.ui.kit.TextKey
import com.retrocam.app.ui.kit.pushKey
import com.retrocam.app.ui.theme.RetroAccent
import com.retrocam.app.ui.theme.RetroSurface
import com.retrocam.app.ui.theme.RetroTextFaint
import com.retrocam.app.ui.theme.RetroTextPrimary
import com.retrocam.app.ui.theme.RetroTextSecondary

@Composable
fun GalleryEmpty(onTakePhoto: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        LineIcon(icon = AppIcon.GALLERY, tint = RetroTextFaint, modifier = Modifier.size(44.dp))
        Spacer(modifier = Modifier.height(18.dp))
        Text(text = "Rolnya masih kosong", style = MaterialTheme.typography.titleLarge, color = RetroTextPrimary)
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Foto dan video yang Anda buat dengan RetroCam akan muncul di sini.",
            style = MaterialTheme.typography.bodyMedium,
            color = RetroTextSecondary,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(24.dp))
        TextKey(text = "Ambil foto", onClick = onTakePhoto, tone = KeyTone.MAIN)
    }
}

/** What can be done with everything on the phone, not only with what was made here: a new look, or a layout of several photos. */
@Composable
fun PhonePhotoKeys(onEdit: () -> Unit, onArrange: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier) {
        Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
            PhonePhotoKey(AppIcon.EDIT, "Edit dari HP", "Beri gaya pada foto atau video lama", onEdit, Modifier.weight(1f))
            DeskLine()
            PhonePhotoKey(AppIcon.TEMPLATE, "Susun foto dari HP", "Gabungkan jadi satu gambar", onArrange, Modifier.weight(1f))
        }
        Hairline()
    }
}

@Composable
private fun PhonePhotoKey(icon: AppIcon, title: String, text: String, onClick: () -> Unit, modifier: Modifier) {
    Row(
        modifier = modifier
            .fillMaxHeight()
            .pushKey(depth = 0.02f, onClick = onClick)
            .padding(start = 16.dp, end = 10.dp, top = 11.dp, bottom = 11.dp),
        horizontalArrangement = Arrangement.spacedBy(11.dp),
    ) {
        LineIcon(icon = icon, tint = RetroAccent, modifier = Modifier.padding(top = 1.dp).size(18.dp))
        Column {
            Text(text = title, style = MaterialTheme.typography.titleSmall, color = RetroTextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(text = text, style = MaterialTheme.typography.bodySmall, color = RetroTextSecondary)
        }
    }
}

/** Something that goes on while the gallery can be used: a video still gets its look, or the app gets to know the photos. */
@Composable
fun WorkLine(text: String, part: Float, modifier: Modifier = Modifier) {
    Column(modifier) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 11.dp),
            horizontalArrangement = Arrangement.spacedBy(11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LineIcon(icon = AppIcon.LENS, tint = RetroAccent, modifier = Modifier.size(16.dp))
            Text(text = text, style = MaterialTheme.typography.bodySmall, color = RetroTextPrimary, maxLines = 1)
            LoadingLine(Modifier.weight(1f), progress = part)
        }
        Hairline()
    }
}

/** Deleting cannot be undone, so it always takes a second tap. */
@Composable
fun DeleteDialog(isVideo: Boolean, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val what = if (isVideo) "Video" else "Foto"
    AskDialog(
        title = "Hapus ${what.lowercase()} ini?",
        text = "$what akan dihapus dari HP dan tidak bisa dikembalikan.",
        confirm = "Hapus",
        onConfirm = onConfirm,
        onDismiss = onDismiss,
    )
}

/** One-line hint with an action, e.g. asking for access to older photos. */
@Composable
fun NoticeCard(text: String, actionLabel: String, onAction: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(RetroSurface)
                .padding(start = 18.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                color = RetroTextSecondary,
                modifier = Modifier.weight(1f).padding(vertical = 8.dp),
            )
            WordTab(text = actionLabel, selected = true, onClick = onAction)
        }
        Hairline()
    }
}
