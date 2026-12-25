package com.retrocam.app.ui.theme

import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.retrocam.app.R

/** The lettering of the app. All of it is under the SIL Open Font License; see assets/licenses. */
object AppFonts {

    /** Sentences. */
    val text = if (com.retrocam.app.Off.has("fonts")) FontFamily.Default else FontFamily(
        Font(R.font.barlow_regular, FontWeight.Normal),
        Font(R.font.barlow_medium, FontWeight.Medium),
        Font(R.font.barlow_semibold, FontWeight.SemiBold),
    )

    /** Names and titles, which have to fit in little space. */
    val narrow = if (com.retrocam.app.Off.has("fonts")) FontFamily.Default else FontFamily(
        Font(R.font.barlow_semi_condensed_medium, FontWeight.Medium),
        Font(R.font.barlow_semi_condensed_semibold, FontWeight.SemiBold),
    )

    /** Letters as they are cut into lenses and camera bodies. */
    val engraved = if (com.retrocam.app.Off.has("fonts")) FontFamily.Default else FontFamily(Font(R.font.routed_gothic))
    val engravedWide = if (com.retrocam.app.Off.has("fonts")) FontFamily.Default else FontFamily(Font(R.font.routed_gothic_wide))

    /** Seven-segment digits of counters. */
    val digits = if (com.retrocam.app.Off.has("fonts")) FontFamily.Default else FontFamily(Font(R.font.dseg7_classic_mini_bold))
}
