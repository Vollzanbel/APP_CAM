package com.retrocam.app.ui.film

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.retrocam.app.ui.Dial
import com.retrocam.app.ui.kit.EngravedLabel
import com.retrocam.app.ui.kit.NameRing
import com.retrocam.app.ui.kit.Readout
import com.retrocam.app.ui.kit.WordRing
import com.retrocam.app.ui.theme.Finish

/** The rings for what a video is made of: its theme, its size, and its pace. */
@Composable
fun FilmRing(dial: Dial, film: FilmValues, onOpen: (Dial) -> Unit, height: Dp) {
    if (film.locked) {
        LockedRing(film.stage, height)
        return
    }
    when (dial) {
        Dial.THEME -> NameRing(
            label = "Tema video",
            names = remember(film.themes) { listOf(NO_THEME) + film.themes.map { it.displayName } },
            selected = film.themes.indexOf(film.theme) + 1,
            onSelect = { film.onTheme(film.themes.getOrNull(it - 1)) },
            height = height,
            onOpen = { onOpen(dial) },
        )

        Dial.SIZE -> {
            val sizes = film.abilities.sizes
            WordRing(
                label = "Ukuran video",
                words = sizes.map { it.label },
                selected = sizes.indexOf(film.order.size).coerceAtLeast(0),
                onSelect = { film.changeSize(sizes[it]) },
                height = height,
                step = 104.dp,
                onOpen = { onOpen(dial) },
            )
        }

        Dial.RATE -> {
            val rates = film.abilities.rates
            WordRing(
                label = "Gambar per detik",
                words = rates.map { it.toString() },
                selected = rates.indexOf(film.order.rate).coerceAtLeast(0),
                onSelect = { film.changeRate(rates[it]) },
                height = height,
                step = 78.dp,
                onOpen = { onOpen(dial) },
            )
        }

        else -> Unit
    }
}

/** The same three for the display above the ring. */
fun filmReadouts(film: FilmValues): List<Readout<Dial>> = listOf(
    themeReadout(film),
    Readout(Dial.SIZE, Dial.SIZE.label, film.order.size.label, enabled = !film.locked),
    Readout(Dial.RATE, Dial.RATE.label, film.order.rate.toString(), enabled = !film.locked),
)

fun themeReadout(film: FilmValues): Readout<Dial> =
    Readout(Dial.THEME, Dial.THEME.label, film.theme?.displayName ?: "Bebas", enabled = !film.locked, weight = 1.7f, opens = true)

/** Takes the place of a ring that must not turn right now. */
@Composable
fun LockedRing(stage: FilmStage, height: Dp) = Box(Modifier.fillMaxWidth().height(height), contentAlignment = Alignment.Center) {
    EngravedLabel(if (stage == FilmStage.SAVING) "Sedang menyimpan" else "Terkunci selama merekam", color = Finish.current.inkFaint)
}

/** The name on the ring while everything is chosen freely. */
internal const val NO_THEME = "Tanpa tema"
