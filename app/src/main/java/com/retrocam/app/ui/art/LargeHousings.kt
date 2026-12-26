package com.retrocam.app.ui.art

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// Bigger cameras for still pictures, from the box of a family to the camera of the press.

private val Shade = Color.Black.copy(alpha = 0.45f)

/** Digital SLR: a thick grip, a high finder, and a wide lens with a coloured ring. */
internal fun StudioPen.dslr(look: CameraLook) {
    val body = look.body
    val r = 7.4f * look.lens
    ground(18f, 24.8f, 34f)
    knob(26.2f, 5.4f, 4.6f, 2.4f, Soot)
    side(body, 1.8f, 9f, shape(11.8f, 9.6f, 13.6f, 3.4f, 15f, 1.9f, 23f, 1.9f, 24.4f, 3.4f, 26.2f, 9.6f), shine = 0.36f)
    line(13.8f, 4.8f, 24.2f, 4.8f, 0.16f, Shade)
    plastic(3.4f, 7.2f, 29.6f, 16.8f, 3f, body)
    skin(26f, 11f, 6.4f, 11.6f, 1.6f, look.skin)
    plastic(2f, 7.6f, 8.8f, 16.8f, 3f, body.lit(0.05f))
    skin(2.7f, 11.2f, 7.2f, 12f, 2.4f, look.skin)
    metal(4.4f, 8f, 3.4f, 1.5f, 0.7f, Chrome)
    lens(18.8f, 15.2f, r, Soot, look.coating, glass = 0.58f)
    ring(18.8f, 15.2f, r * 0.92f, 0.42f, look.trim)
    dot(10.9f, 9.6f, 0.45f, Color(0xFF8E2A22))
}

/** Large zoom with a small body that tilts behind it. */
internal fun StudioPen.barrel(look: CameraLook) {
    ground(17f, 24.8f, 33f)
    metal(24.4f, 5.2f, 4f, 1.6f, 0.6f, look.trim)
    metal(18f, 6.2f, 15.4f, 15f, 1.8f, look.body)
    skin(27.4f, 7.8f, 5.2f, 12.6f, 1.6f, look.skin)
    dot(25.4f, 9f, 0.5f, Color(0xFFC4472E))
    plastic(8f, 1.4f, 10.4f, 5f, 1.4f, look.body)
    flash(9.4f, 2.3f, 7.6f, 2.4f)
    lens(13.2f, 14.4f, 9.6f * look.lens, look.trim, look.coating, glass = 0.60f)
    ring(13.2f, 14.4f, 8.9f * look.lens, 0.3f, Color(0xFF4C74B0))
}

/** Press camera for sheet film: bellows, a finder made of wire, and a flash gun at its side. */
internal fun StudioPen.press(look: CameraLook) {
    ground(19f, 25.2f, 33f)
    line(15.4f, 3.4f, 15.4f, 0.6f, 0.36f, Steel)
    line(26.8f, 3.4f, 26.8f, 0.6f, 0.36f, Steel)
    line(15.2f, 0.6f, 27f, 0.6f, 0.36f, Steel)
    plastic(11.2f, 3.2f, 19.8f, 21.2f, 1f, look.body)
    skin(12f, 4f, 18.2f, 19.6f, 0.5f, look.skin)
    for (i in 0..4) box(13.2f + i * 0.8f, 5.4f + i * 0.8f, 15.8f - i * 1.6f, 15.8f - i * 1.6f, 0.3f, if (i % 2 == 0) Color(0xFF08080A) else Color(0xFF35363A))
    metal(16.8f, 9f, 8.6f, 8.6f, 0.5f, look.trim)
    lens(21.1f, 13.3f, 3.8f * look.lens, Chrome, look.coating, glass = 0.54f)
    metal(14.4f, 21.6f, 13.4f, 1.7f, 0.3f, look.trim)
    metal(6.6f, 17.6f, 5.4f, 1.3f, 0.3f, Steel)
    metal(4.2f, 8f, 3.4f, 16.6f, 1.2f, Chrome)
    for (i in 0..5) line(4.4f, 17.4f + i, 7.4f, 17.4f + i, 0.26f, Shade)
    dot(5.9f, 14.2f, 0.6f, Color(0xFFB5402C))
    disc(5.9f, 6.4f, 5.4f, Chrome)
    disc(5.9f, 6.4f, 4.4f, Color(0xFFE6E8EA))
    ball(5.9f, 6.4f, 1.9f, Color(0xFFBFD3E6))
}

/** Box camera with one simple lens and a strap to carry it. */
internal fun StudioPen.boxCamera(look: CameraLook) {
    ground(18f, 25f, 26f)
    line(11.4f, 5f, 12.8f, 1.6f, 1.3f, look.skin)
    line(12.6f, 1.6f, 23.4f, 1.6f, 1.3f, look.skin.lit(0.12f))
    line(23.2f, 1.6f, 24.6f, 5f, 1.3f, look.skin)
    plastic(6.8f, 4.2f, 22.4f, 20.4f, 2.8f, look.body)
    if (fine) for (i in 0..2) {
        line(8.4f + i * 1.1f, 7f, 8.4f + i * 1.1f, 22.4f, 0.3f, Shade)
        line(27.6f - i * 1.1f, 7f, 27.6f - i * 1.1f, 22.4f, 0.3f, Shade)
    }
    window(13.2f, 5.4f, 9.6f, 3.6f)
    disc(18f, 16.4f, 6.4f, look.trim)
    lens(18f, 16.4f, 4.9f * look.lens, look.body, look.coating, glass = 0.40f)
}

/** Rangefinder for very wide pictures. */
internal fun StudioPen.panorama(look: CameraLook) {
    ground(18f, 22f, 36f)
    knob(3.6f, 5.0f, 4f, 2f, look.body)
    knob(26.6f, 4.8f, 4f, 2.2f, look.body)
    metal(31.4f, 5.6f, 1.6f, 1.3f, 0.4f, Chrome)
    metal(0.8f, 6.6f, 34.4f, 14.8f, 2f, look.body)
    skin(0.8f, 10.6f, 34.4f, 8.8f, 0f, look.skin)
    line(1f, 10.6f, 35f, 10.6f, 0.14f, Shade)
    window(26.4f, 7.4f, 5f, 2.6f)
    window(19.8f, 7.6f, 3.6f, 2.2f)
    window(8.6f, 7.7f, 2f, 1.9f)
    lens(17.2f, 14.6f, 6.4f * look.lens, look.trim, look.coating, glass = 0.54f)
}

/** Panorama camera whose lens swings behind a wide slit. */
internal fun StudioPen.swingLens(look: CameraLook) {
    ground(18f, 24.4f, 35f)
    plastic(12.4f, 1.6f, 11.2f, 6.6f, 1.2f, look.body)
    window(13.6f, 2.7f, 8.8f, 3.8f)
    knob(4.6f, 5.8f, 4.4f, 2f, look.trim)
    metal(28f, 6.2f, 3.2f, 1.6f, 0.6f, look.trim)
    plastic(2f, 7.4f, 32f, 16.2f, 3.4f, look.body)
    skin(3.2f, 8.8f, 29.6f, 13.4f, 2.4f, look.skin)
    box(6f, 10f, 24f, 11f, 3.4f, Color(0xFF070708))
    box(
        7f, 11f, 22f, 9f, 2.6f,
        Brush.horizontalGradient(listOf(Color(0xFF16171A), Color(0xFF7C8187), Color(0xFF9AA0A6), Color(0xFF5B5F64), Color(0xFF16171A)), startX = x(7f), endX = x(29f)),
    )
    box(15.6f, 11f, 5.6f, 9f, 0.2f, Color(0xFF0C0C0E))
    glass(18.4f, 15.5f, 2.3f * look.lens, look.coating)
}

/** Folding camera for film that is pulled out and peeled apart. */
internal fun StudioPen.packFilm(look: CameraLook) {
    ground(18f, 24.6f, 36f)
    box(0.4f, 14.4f, 4f, 3.6f, 0.2f, Color(0xFFEDEAE2))
    line(1f, 16.2f, 3f, 16.2f, 0.3f, Ink)
    metal(9.8f, 2.6f, 16.4f, 5f, 1f, look.trim)
    window(11.2f, 3.7f, 3.6f, 2.7f)
    window(20.2f, 3.7f, 4.4f, 2.7f)
    metal(2.8f, 7.6f, 30.4f, 16.2f, 1.8f, look.body)
    skin(3.6f, 8.8f, 28.8f, 13.8f, 1f, look.skin)
    side(Ink, 8f, 15f, shape(7.4f, 22.8f, 10.8f, 8.4f, 25.2f, 8.4f, 28.6f, 22.8f), shine = 0.14f)
    for (i in 0..2) {
        line(8.2f + i * 0.8f, 22f, 10.8f + i * 0.5f, 10f, 0.16f, Color.White.copy(alpha = 0.18f))
        line(27.8f - i * 0.8f, 22f, 25.2f - i * 0.5f, 10f, 0.16f, Color.White.copy(alpha = 0.18f))
    }
    metal(10.8f, 9.2f, 14.4f, 12f, 1f, look.trim)
    lens(16.6f, 15.2f, 4.2f * look.lens, Soot, look.coating, glass = 0.54f)
    dot(22.9f, 12.4f, 1.3f, Ink)
    dot(22.9f, 12.4f, 0.8f, Color(0xFF6B7F92))
    dot(22.9f, 18f, 1f, Color(0xFFB5402C))
}

/** Family camera with a flash cube on top. */
internal fun StudioPen.instamatic(look: CameraLook) {
    ground(18f, 24.4f, 31f)
    metal(21f, 6.4f, 5.2f, 1.6f, 0.3f, look.trim)
    box(20.4f, 1f, 6.4f, 5.8f, 0.5f, Brush.linearGradient(listOf(Color(0xFFDDEAF5), Color(0xFF7E95A8), Color(0xFF3C4A57)), start = at(20.4f, 1f), end = at(26.8f, 6.8f)))
    ball(23.6f, 3.9f, 1.8f, Color(0xFFEAF2F8))
    rim(20.4f, 1f, 6.4f, 5.8f, 0.5f, 0.7f)
    metal(4.4f, 7.4f, 27.2f, 16f, 1.6f, look.body)
    skin(4.4f, 11.4f, 27.2f, 9.8f, 0f, look.skin)
    line(4.6f, 11.4f, 31.4f, 11.4f, 0.14f, Shade)
    window(7f, 8.2f, 6f, 2.5f)
    metal(12.2f, 9.8f, 11.6f, 11.8f, 1f, look.trim)
    lens(18f, 15.7f, 4.6f * look.lens, Soot, look.coating, glass = 0.42f)
}
