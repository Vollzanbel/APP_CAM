package com.retrocam.app.ui.theme

import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.retrocam.app.R

/** The lettering of the app. All of it is under the SIL Open Font License; see assets/licenses. */
object AppFonts {

    /** Sentences. */
    val text = FontFamily(
        Font(R.font.barlow_regular, FontWeight.Normal),
        Font(R.font.barlow_medium, FontWeight.Medium),
        Font(R.font.barlow_semibold, FontWeight.SemiBold),
    )

    /** Names and titles, which have to fit in little space. */
    val narrow = FontFamily(
        Font(R.font.barlow_semi_condensed_medium, FontWeight.Medium),
        Font(R.font.barlow_semi_condensed_semibold, FontWeight.SemiBold),
    )

    /** Letters as they are cut into lenses and camera bodies. */
    val engraved = FontFamily(Font(R.font.routed_gothic))
    val engravedWide = FontFamily(Font(R.font.routed_gothic_wide))

    /** Seven-segment digits of counters. */
    val digits = FontFamily(Font(R.font.dseg7_classic_mini_bold))
}
