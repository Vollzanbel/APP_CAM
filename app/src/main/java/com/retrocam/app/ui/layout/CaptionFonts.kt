package com.retrocam.app.ui.layout

import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.retrocam.app.R
import com.retrocam.app.template.TextFont
import com.retrocam.app.ui.theme.AppFonts

/** The lettering for the words on layouts. All of it may be used freely; see assets/licenses. */
object CaptionFonts {

    private val serif = FontFamily(Font(R.font.caption_serif))
    private val italic = FontFamily(Font(R.font.caption_serif_italic))
    private val magazine = FontFamily(Font(R.font.caption_magazine))
    private val poster = FontFamily(Font(R.font.caption_poster))
    private val seventies = FontFamily(Font(R.font.caption_seventies))
    private val hand = FontFamily(Font(R.font.caption_hand))
    private val pen = FontFamily(Font(R.font.caption_pen))
    private val letter = FontFamily(Font(R.font.caption_letter))
    private val marker = FontFamily(Font(R.font.caption_marker))
    private val typewriter = FontFamily(Font(R.font.caption_typewriter))
    private val terminal = FontFamily(Font(R.font.caption_terminal))
    private val mono = FontFamily(Font(R.font.caption_mono))
    private val invitation = FontFamily(Font(R.font.caption_invitation))

    fun of(font: TextFont): FontFamily = when (font) {
        TextFont.PLAIN -> AppFonts.text
        TextFont.NARROW -> AppFonts.narrow
        TextFont.ENGRAVED -> AppFonts.engraved
        TextFont.SERIF -> serif
        TextFont.ITALIC -> italic
        TextFont.MAGAZINE -> magazine
        TextFont.POSTER -> poster
        TextFont.SEVENTIES -> seventies
        TextFont.HAND -> hand
        TextFont.PEN -> pen
        TextFont.LETTER -> letter
        TextFont.MARKER -> marker
        TextFont.TYPEWRITER -> typewriter
        TextFont.MONO -> mono
        TextFont.TERMINAL -> terminal
        TextFont.INVITATION -> invitation
        TextFont.DIGITS -> AppFonts.digits
    }

    fun weight(font: TextFont): FontWeight = when (font) {
        TextFont.PLAIN -> FontWeight.Medium
        TextFont.NARROW -> FontWeight.SemiBold
        else -> FontWeight.Normal
    }
}
