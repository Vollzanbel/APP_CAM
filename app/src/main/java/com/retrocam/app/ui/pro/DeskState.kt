package com.retrocam.app.ui.pro

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.setValue
import com.retrocam.app.effects.LutEntry
import com.retrocam.app.recipe.ColorGrade
import com.retrocam.app.recipe.CurveChannel
import com.retrocam.app.recipe.GradePreset
import com.retrocam.app.recipe.GradeTab
import com.retrocam.app.recipe.MixerBand
import com.retrocam.app.recipe.ToneRegion

/** The pages of the desk. */
enum class DeskTab(val label: String, val grade: GradeTab? = null) {
    FORMAT("Format"),
    CAMERA("Kamera"),
    SOUND("Suara"),
    LOOK("Gaya"),
    LIGHT("Cahaya", GradeTab.LIGHT),
    COLOR("Warna", GradeTab.COLOR),
    MIXER("Campuran", GradeTab.MIXER),
    WHEELS("Roda", GradeTab.WHEELS),
    CURVES("Kurva", GradeTab.CURVES),
    DETAIL("Detail", GradeTab.DETAIL),
    LUT("LUT", GradeTab.LUT),
    PRESETS("Simpanan", GradeTab.PRESETS),
    TOOLS("Alat"),
}

/** Which page of the desk is open and what is chosen on every page. */
@Stable
class DeskState(first: DeskTab = DeskTab.CAMERA) {
    var tab by mutableStateOf(first)
    var band by mutableStateOf(MixerBand.ORANGE)
    var region by mutableStateOf(ToneRegion.SHADOWS)
    var channel by mutableStateOf(CurveChannel.MASTER)

    /** The picture is shown without the colour work while this is true. */
    var comparing by mutableStateOf(false)

    private val fields = mutableStateMapOf<DeskTab, String>()
    private val directions = mutableStateMapOf<ToneRegion, Float>()

    fun field(tab: DeskTab): String? = fields[tab]

    fun choose(tab: DeskTab, field: String) {
        fields[tab] = field
    }

    /** The direction last given to a wheel. In its middle a wheel has none of its own. */
    fun direction(region: ToneRegion): Float = directions[region] ?: FIRST_DIRECTIONS.getValue(region)

    fun point(region: ToneRegion, hue: Float) {
        directions[region] = hue.mod(360f)
    }

    fun save(): List<String> = listOf(tab.name, band.name, region.name, channel.name) + fields.flatMap { (tab, field) -> listOf(tab.name, field) }

    companion object {
        // Cool shadows and warm light are where most colour work starts.
        private val FIRST_DIRECTIONS = mapOf(ToneRegion.SHADOWS to 220f, ToneRegion.MIDTONES to 60f, ToneRegion.HIGHLIGHTS to 70f, ToneRegion.ALL to 60f)

        fun restore(saved: List<String>): DeskState = DeskState(DeskTab.valueOf(saved[0])).apply {
            band = MixerBand.valueOf(saved[1])
            region = ToneRegion.valueOf(saved[2])
            channel = CurveChannel.valueOf(saved[3])
            for (pair in saved.drop(4).chunked(2)) choose(DeskTab.valueOf(pair[0]), pair[1])
        }

        val saver: Saver<DeskState, List<String>> = Saver(save = { it.save() }, restore = ::restore)
    }
}

/** Ready-made grades and colour tables, and what can be done with them. */
@Immutable
class GradeShelf(
    /** Made for the app. */
    val presets: List<GradePreset> = emptyList(),
    /** Saved by the user. */
    val own: List<GradePreset> = emptyList(),
    val tables: List<LutEntry> = emptyList(),
    val onSave: (name: String, grade: ColorGrade) -> Unit = { _, _ -> },
    val onDelete: (GradePreset) -> Unit = {},
    /** Lets the user pick a file with a colour table, which then goes onto this bench. */
    val onImport: (GradeBench) -> Unit = {},
    val onDeleteTable: (LutEntry) -> Unit = {},
) {
    val all: List<GradePreset> = presets + own
}
