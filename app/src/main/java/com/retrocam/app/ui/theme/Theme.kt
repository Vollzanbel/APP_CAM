package com.retrocam.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

val RetroDarkBackground: Color get() = Finish.current.body
val RetroSurface: Color get() = Finish.current.plate
val RetroSurfaceHigh: Color get() = Finish.current.plateHigh
val RetroSurfaceBorder: Color get() = Finish.current.line
val RetroAccent: Color get() = Finish.current.accent
val RetroOnAccent: Color get() = Finish.current.onAccent
val RetroTextPrimary: Color get() = Finish.current.ink
val RetroTextSecondary: Color get() = Finish.current.inkSoft
val RetroTextFaint: Color get() = Finish.current.inkFaint
val RetroError = Color(0xFFFF8A75)

/** Lettering that is cut into the body instead of printed on a page. */
object Engraving {
    /** Short words over a value, always in capitals. */
    val label = TextStyle(fontFamily = AppFonts.engravedWide, fontSize = 9.5.sp, letterSpacing = 0.08.em, lineHeight = 13.sp)

    /** Numbers and words on a ring or a key. */
    val mark = TextStyle(fontFamily = AppFonts.engraved, fontSize = 14.sp, letterSpacing = 0.03.em, lineHeight = 18.sp)
    val markLarge = TextStyle(fontFamily = AppFonts.engraved, fontSize = 18.sp, letterSpacing = 0.03.em, lineHeight = 22.sp)
    val digits = TextStyle(fontFamily = AppFonts.digits, fontSize = 13.sp, letterSpacing = 0.04.em, lineHeight = 16.sp)
}

private fun narrow(size: Double, line: Double, weight: FontWeight = FontWeight.SemiBold) =
    TextStyle(fontFamily = AppFonts.narrow, fontWeight = weight, fontSize = size.sp, lineHeight = line.sp)

private fun text(size: Double, line: Double) =
    TextStyle(fontFamily = AppFonts.text, fontWeight = FontWeight.Normal, fontSize = size.sp, lineHeight = line.sp)

private val RetroTypography = Typography(
    displayLarge = narrow(56.0, 60.0),
    displayMedium = narrow(46.0, 50.0),
    displaySmall = narrow(36.0, 40.0),
    headlineLarge = narrow(31.0, 36.0),
    headlineMedium = narrow(27.0, 32.0),
    headlineSmall = narrow(24.0, 29.0),
    titleLarge = narrow(22.0, 27.0),
    titleMedium = narrow(18.0, 23.0),
    titleSmall = narrow(16.0, 20.0),
    bodyLarge = text(16.0, 23.0),
    bodyMedium = text(15.0, 21.0),
    bodySmall = text(13.5, 18.5),
    labelLarge = narrow(15.0, 19.0, FontWeight.Medium),
    labelMedium = narrow(13.5, 17.0, FontWeight.Medium),
    labelSmall = Engraving.mark.copy(fontSize = 11.5.sp, lineHeight = 15.sp),
)

@Composable
fun RetroCamTheme(content: @Composable () -> Unit) {
    val finish = Finish.current
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = finish.accent,
            onPrimary = finish.onAccent,
            secondary = finish.accent,
            onSecondary = finish.onAccent,
            background = finish.body,
            onBackground = finish.ink,
            surface = finish.plate,
            onSurface = finish.ink,
            surfaceVariant = finish.plate,
            onSurfaceVariant = finish.inkSoft,
            surfaceContainerHigh = finish.plate,
            outline = finish.line,
            error = RetroError,
        ),
        typography = RetroTypography,
        content = content,
    )
}
