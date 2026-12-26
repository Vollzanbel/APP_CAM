package com.retrocam.app.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.retrocam.app.camera.SelfTimer
import com.retrocam.app.camera.TimerUse
import com.retrocam.app.ui.kit.Drawer
import com.retrocam.app.ui.kit.EngravedLabel
import com.retrocam.app.ui.kit.Hairline
import com.retrocam.app.ui.theme.Finish

/** Everything a press on the shutter can set off by itself. Below it stands what will happen, in plain words. */
@Composable
fun BoxScope.TimerDrawer(
    visible: Boolean,
    timer: SelfTimer,
    use: TimerUse,
    onChange: (SelfTimer) -> Unit,
    onDismiss: () -> Unit,
    side: Boolean = false,
) {
    Drawer(
        visible = visible,
        side = side,
        onDismiss = onDismiss,
        head = { DrawerTitle("Timer", closeLabel = "Tutup timer", onDismiss = onDismiss) },
    ) {
        val goesOn = use == TimerUse.PHOTOS && timer.photos > 1 || use == TimerUse.LAYOUT && timer.fills
        ChoiceLine("Tunda", SelfTimer.DELAYS, timer.delay, { if (it == 0) "Mati" else "$it dtk" }, onChoose = { onChange(timer.copy(delay = it)) })
        if (use == TimerUse.PHOTOS) {
            ChoiceLine("Jumlah", SelfTimer.PHOTOS, timer.photos, Int::toString, onChoose = { onChange(timer.copy(photos = it)) })
        }
        if (use == TimerUse.LAYOUT) {
            ChoiceLine("Isi kotak", listOf(false, true), timer.fills, { if (it) "Semua sekaligus" else "Satu per satu" }, onChoose = { onChange(timer.copy(fills = it)) })
        }
        if (use == TimerUse.PHOTOS || use == TimerUse.LAYOUT) {
            ChoiceLine("Jeda", SelfTimer.PAUSES, timer.pause, { "$it dtk" }, onChoose = { onChange(timer.copy(pause = it)) }, enabled = goesOn)
        }
        Text(
            text = timer.words(use) + if (use == TimerUse.EXPOSURES) " Selama paparan ganda nyala, foto diambil satu per satu." else "",
            style = MaterialTheme.typography.bodySmall,
            color = Finish.current.inkSoft,
            minLines = 3,
            modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 18.dp),
        )
    }
}

/** A name and the values it can have. */
@Composable
private fun <T> ChoiceLine(name: String, choices: List<T>, chosen: T, label: (T) -> String, onChoose: (T) -> Unit, enabled: Boolean = true) {
    Row(Modifier.fillMaxWidth().heightIn(min = 50.dp).padding(start = 18.dp), verticalAlignment = Alignment.CenterVertically) {
        EngravedLabel(name, color = Finish.current.inkFaint, modifier = Modifier.width(78.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically) {
            for (choice in choices) {
                WordTab(
                    text = label(choice),
                    selected = choice == chosen && enabled,
                    onClick = { onChoose(choice) },
                    enabled = enabled,
                    modifier = Modifier.semantics { contentDescription = "$name ${label(choice)}" },
                )
            }
        }
    }
    Hairline()
}
