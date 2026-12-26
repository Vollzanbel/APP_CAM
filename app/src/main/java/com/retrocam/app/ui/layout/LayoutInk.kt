package com.retrocam.app.ui.layout

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextMeasurer
import com.retrocam.app.recipe.CameraSpec
import com.retrocam.app.recipe.FilmSpec
import com.retrocam.app.recipe.HexColorParser
import com.retrocam.app.recipe.LensSpec
import com.retrocam.app.recipe.LookIds
import com.retrocam.app.recipe.RecipeCatalog
import com.retrocam.app.template.LayoutCredit
import com.retrocam.app.template.PhotoCredit

/** What happens to words the user has not written yet. */
enum class WordStage {
    /** The hints stand there as an example. */
    SAMPLE,

    /** The hints are pale, because somebody still has to write. */
    DRAFT,

    /** Only what was written is printed. */
    FINISHED,
}

/** Everything a layout can tell about its photos: names, pictures of the equipment, and their colours. */
@Immutable
class LayoutNotes(
    val credit: LayoutCredit = LayoutCredit(emptyList()),
    val camera: CameraSpec? = null,
    val lens: LensSpec? = null,
    val film: FilmSpec? = null,
    /** The main colours of the photos. */
    val palette: List<Color> = emptyList(),
) {
    companion object {
        /** The pictures show the equipment of the first photo that has any. */
        fun of(photos: List<PhotoCredit>, catalog: RecipeCatalog, palette: List<Color> = emptyList()): LayoutNotes {
            val credit = LayoutCredit(photos)
            val look: LookIds? = photos.firstNotNullOfOrNull { it.look }
            return LayoutNotes(
                credit = credit,
                camera = catalog.cameras.firstOrNull { it.id == look?.camera },
                lens = catalog.lenses.firstOrNull { it.id == look?.lens },
                film = catalog.films.firstOrNull { it.id == look?.film },
                palette = palette,
            )
        }
    }
}

/** What a layout is drawn with besides its photos. */
@Immutable
class LayoutInk(val measurer: TextMeasurer, val notes: LayoutNotes = LayoutNotes(), val stage: WordStage = WordStage.FINISHED)

internal fun paint(hex: String): Color = HexColorParser.parseOrDefault(hex).let { Color(it.r, it.g, it.b) }
