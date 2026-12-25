package com.retrocam.app.ui.theme

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color

/**
 * The material the app is made of, like the versions one camera is sold in. Each color is named after
 * the place it belongs to, so a new finish only needs a new entry.
 */
enum class Finish(
    val label: String,
    /** Background of every screen. */
    val body: Color,
    /** Parts lying on the body: sheets, keys, readouts. */
    val plate: Color,
    /** A chosen or pressed part. */
    val plateHigh: Color,
    /** Hairlines between parts. */
    val line: Color,
    val ink: Color,
    val inkSoft: Color,
    val inkFaint: Color,
    val accent: Color,
    val onAccent: Color,
    /** The turning ring, from its lit edge to its shaded one. */
    val ringLight: Color,
    val ringMiddle: Color,
    val ringDark: Color,
    val ringInk: Color,
    val ringInkSoft: Color,
) {
    BLACK(
        label = "Hitam",
        body = Color(0xFF0E0D0C),
        plate = Color(0xFF181614),
        plateHigh = Color(0xFF26221E),
        line = Color(0xFF2E2A26),
        ink = Color(0xFFEFE8DA),
        inkSoft = Color(0xFFA69E91),
        inkFaint = Color(0xFF867D71),
        accent = Color(0xFFFF5A2E),
        onAccent = Color(0xFF180701),
        ringLight = Color(0xFF3A3530),
        ringMiddle = Color(0xFF211E1B),
        ringDark = Color(0xFF100F0D),
        ringInk = Color(0xFFF3ECDE),
        ringInkSoft = Color(0xFF9C9386),
    ),
    SILVER(
        label = "Perak",
        body = Color(0xFF111110),
        plate = Color(0xFF1B1A19),
        plateHigh = Color(0xFF2A2927),
        line = Color(0xFF32302E),
        ink = Color(0xFFF1EFEA),
        inkSoft = Color(0xFFA9A59E),
        inkFaint = Color(0xFF87837B),
        accent = Color(0xFFF04A24),
        onAccent = Color(0xFF180701),
        ringLight = Color(0xFFEFECE6),
        ringMiddle = Color(0xFFC3BFB7),
        ringDark = Color(0xFF8B877F),
        ringInk = Color(0xFF181614),
        ringInkSoft = Color(0xFF5C5850),
    ),
    TITANIUM(
        label = "Titanium",
        body = Color(0xFF12100D),
        plate = Color(0xFF1D1A16),
        plateHigh = Color(0xFF2C2821),
        line = Color(0xFF363027),
        ink = Color(0xFFF0E9DC),
        inkSoft = Color(0xFFADA392),
        inkFaint = Color(0xFF8C8170),
        accent = Color(0xFFFF7A2B),
        onAccent = Color(0xFF1A0A00),
        ringLight = Color(0xFFBFB3A1),
        ringMiddle = Color(0xFF938877),
        ringDark = Color(0xFF5F574A),
        ringInk = Color(0xFF16130F),
        ringInkSoft = Color(0xFF40392F),
    ),
    OLIVE(
        label = "Zaitun",
        body = Color(0xFF0F110C),
        plate = Color(0xFF1A1D14),
        plateHigh = Color(0xFF282C1E),
        line = Color(0xFF323726),
        ink = Color(0xFFEEEBD9),
        inkSoft = Color(0xFFA6A58E),
        inkFaint = Color(0xFF85866D),
        accent = Color(0xFFFFB02E),
        onAccent = Color(0xFF1B1000),
        ringLight = Color(0xFF545A3E),
        ringMiddle = Color(0xFF363B27),
        ringDark = Color(0xFF1A1D12),
        ringInk = Color(0xFFF2EED6),
        ringInkSoft = Color(0xFFA9A88A),
    ),
    NIGHT(
        label = "Biru malam",
        body = Color(0xFF0B0E13),
        plate = Color(0xFF141922),
        plateHigh = Color(0xFF202834),
        line = Color(0xFF28313F),
        ink = Color(0xFFE8ECF1),
        inkSoft = Color(0xFF99A3B1),
        inkFaint = Color(0xFF778294),
        accent = Color(0xFFFFC145),
        onAccent = Color(0xFF1B1200),
        ringLight = Color(0xFF374557),
        ringMiddle = Color(0xFF202A37),
        ringDark = Color(0xFF0D1219),
        ringInk = Color(0xFFEDF1F6),
        ringInkSoft = Color(0xFF8E9AAA),
    ),
    ;

    companion object {
        /** The finish in use. A state, so every screen follows a change at once. */
        var current by mutableStateOf(BLACK)

        fun named(name: String?): Finish = entries.firstOrNull { it.name == name } ?: BLACK
    }
}
