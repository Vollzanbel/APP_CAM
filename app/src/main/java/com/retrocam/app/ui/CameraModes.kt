package com.retrocam.app.ui

import androidx.compose.runtime.Immutable
import com.retrocam.app.camera.ProDial
import com.retrocam.app.recipe.CameraSpec
import com.retrocam.app.recipe.ColorGrade
import com.retrocam.app.recipe.ComboSpec
import com.retrocam.app.recipe.FavoriteCategory
import com.retrocam.app.recipe.FavoriteIds
import com.retrocam.app.recipe.FilmSpec
import com.retrocam.app.recipe.LensSpec
import com.retrocam.app.recipe.LookIds
import com.retrocam.app.recipe.LookStrength
import com.retrocam.app.recipe.NamedLook
import com.retrocam.app.recipe.OwnCombo
import com.retrocam.app.recipe.OwnCombos
import com.retrocam.app.recipe.RecipeCatalog
import com.retrocam.app.recipe.named

/** What the camera screen is used for; the words stand on the ring above the shutter. */
enum class CameraMode(val label: String) {
    AI("AI"),
    TEMPLATE("Susunan"),
    PHOTO("Foto"),
    PRO("Pro"),
    VIDEO("Video"),
    VIDEO_PRO("Video Pro"),
    ;

    /** Records videos instead of taking photos. */
    val films: Boolean get() = this == VIDEO || this == VIDEO_PRO

    /** Has the desk with its pages instead of two rows of values. */
    val hasDesk: Boolean get() = this == PRO || this == VIDEO_PRO

    /** What the ring turns right after changing to this mode. */
    val firstDial: Dial
        get() = when (this) {
            AI, PHOTO -> Dial.ZOOM
            TEMPLATE -> Dial.TEMPLATE
            VIDEO -> Dial.THEME
            PRO, VIDEO_PRO -> Dial.ISO
        }
}

/** Everything the big ring can turn. */
enum class Dial(val label: String) {
    CAMERA("Kamera"),
    LENS("Lensa"),
    FILM("Film"),
    ZOOM("Zoom"),
    LIGHT("Cahaya"),
    EFFECT("Efek"),
    COMBO("Paket"),
    TEMPLATE("Susunan"),
    FILL("Isi"),
    ARRANGE("Atur"),
    ISO("ISO"),
    SHUTTER("S"),
    WHITE_BALANCE("WB"),
    FOCUS("AF"),
    THEME("Tema"),
    SIZE("Ukuran"),
    RATE("FPS"),
    ;

    /** These do something at once and never take the ring. */
    val acts: Boolean get() = this == FILL || this == ARRANGE

    /** These shape the file of a video, so they stand still while it is written. */
    val shapesFile: Boolean get() = this == THEME || this == SIZE || this == RATE

    /** The list with pictures and explanations that belongs to this value. */
    val list: PickerTab?
        get() = when (this) {
            CAMERA -> PickerTab.CAMERA
            LENS -> PickerTab.LENS
            FILM -> PickerTab.FILM
            COMBO -> PickerTab.COMBO
            else -> null
        }

    /** Set for the values that the camera chooses by itself until somebody turns them. */
    val pro: ProDial?
        get() = when (this) {
            ISO -> ProDial.ISO
            SHUTTER -> ProDial.SHUTTER
            WHITE_BALANCE -> ProDial.WHITE_BALANCE
            FOCUS -> ProDial.FOCUS
            else -> null
        }

    /** Whether the value is still there after changing to [mode]. */
    fun fits(mode: CameraMode): Boolean = when (this) {
        CAMERA, LENS, FILM, ZOOM, LIGHT, EFFECT -> true
        COMBO -> mode == CameraMode.PHOTO || mode == CameraMode.AI
        TEMPLATE, FILL, ARRANGE -> mode == CameraMode.TEMPLATE
        ISO, SHUTTER, WHITE_BALANCE, FOCUS -> mode.hasDesk
        THEME, SIZE, RATE -> mode.films
    }
}

/** The chosen equipment, how strongly it is used, and how to change both. */
@Immutable
class LookChoice(
    val catalog: RecipeCatalog,
    val camera: CameraSpec?,
    val lens: LensSpec?,
    val film: FilmSpec?,
    val strength: LookStrength = LookStrength.FULL,
    /** Colours worked on by hand; part of the look in every mode. */
    val grade: ColorGrade = ColorGrade.NEUTRAL,
    /** The packages of the user. */
    val shelf: ComboShelf = ComboShelf(),
    /** The equipment that was put together by hand last. */
    val ownLook: LookIds? = null,
    val favorites: FavoriteIds = FavoriteIds(),
    val onCamera: (CameraSpec) -> Unit = {},
    val onLens: (LensSpec) -> Unit = {},
    val onFilm: (FilmSpec) -> Unit = {},
    val onCombo: (ComboSpec) -> Unit = {},
    val onOwnCombo: (OwnCombo) -> Unit = {},
    /** A whole look at once, with its colour work. */
    val onTake: (LookIds, ColorGrade) -> Unit = { _, _ -> },
    /** Brings back what was put together by hand before a package was chosen. */
    val onOwn: () -> Unit = {},
    val onStrength: (LookStrength) -> Unit = {},
    val onFavorite: (FavoriteCategory, String) -> Unit = { _, _ -> },
) {
    val ids: LookIds? = LookIds.of(camera?.id, lens?.id, film?.id)

    /** The package this is, of the app or of the user. */
    val named: NamedLook = if (ids == null) NamedLook() else catalog.named(ids, strength, grade, shelf.combos)

    /** What to call this look when it is kept. A package that was only turned up or down keeps its own name. */
    val suggestedName: String
        get() = named.own?.name
            ?: named.combo?.displayName?.let { it.take(OwnCombos.NAME_LENGTH - MINE.length).trimEnd() + MINE }
            ?: OwnCombos.nextName(shelf.combos)

    /** Puts everything that is chosen now on the shelf. */
    fun keep(name: String) {
        if (ids != null) shelf.keep(OwnCombo(name, ids, strength, grade))
    }

    private companion object {
        const val MINE = " saya"
    }
}
