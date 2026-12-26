package com.retrocam.app.ui.art

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// Cameras that hide in something else: phones, a toy on a key ring, a ball on a monitor, a games console.

private val Shade = Color.Black.copy(alpha = 0.35f)
private val Lamp = Color(0xFFC4472E)

/** Video camera with a single button, held upright, its plug folded out. */
internal fun StudioPen.stick(look: CameraLook) {
    ground(18f, 24.9f, 16f)
    metal(7.2f, 3.6f, 5.4f, 2.6f, 0.3f, Chrome)
    box(8f, 4.4f, 1f, 1f, 0.1f, Ink)
    plastic(11.6f, 1.2f, 12.8f, 23.4f, 2.4f, look.body)
    plastic(12.6f, 2.2f, 10.8f, 12.6f, 1.6f, look.skin)
    lens(18f, 7.6f, 3.4f * look.lens, look.trim, look.coating, glass = 0.58f)
    for (i in 0..2) dot(16.6f + i * 1.4f, 13f, 0.3f, Color.White.copy(alpha = 0.5f))
    line(15f, 21.6f, 21f, 21.6f, 0.4f, look.body.shaded(0.35f))
}

/** Small box for sports: the lens in one corner, a counter in the other. */
internal fun StudioPen.action(look: CameraLook) {
    ground(18f, 22.9f, 26f)
    metal(9.4f, 4.8f, 4.4f, 1.6f, 0.6f, look.trim)
    plastic(6.2f, 5.8f, 23.6f, 16.4f, 1.8f, look.body)
    metal(7.2f, 6.8f, 11.8f, 14.4f, 0.9f, look.skin)
    screen(8.6f, 8.2f, 6.4f, 4.4f, Color(0xFF9FB08C))
    if (fine) for (i in 0..5) line(8.6f, 14.8f + i, 17.4f, 14.8f + i, 0.18f, Shade)
    box(17.8f, 6.6f, 11.2f, 11.2f, 1.3f, Color(0xFF0E0E10))
    lens(23.4f, 12.2f, 5.1f * look.lens, Soot, look.coating, glass = 0.68f)
    dot(27.6f, 20f, 0.5f, Lamp)
}

/** Camera no bigger than the keys it hangs on. */
internal fun StudioPen.keychain(look: CameraLook) {
    ground(20f, 23.4f, 24f)
    ring(5.2f, 6.8f, 3.4f, 0.75f, Steel.shaded(0.35f))
    ring(5.1f, 6.7f, 3.4f, 0.32f, Chrome)
    ring(8.6f, 10.4f, 1.4f, 0.5f, Steel)
    metal(12.6f, 7.4f, 3.4f, 1.5f, 0.5f, look.trim)
    plastic(9.4f, 8.4f, 21.4f, 14.2f, 2f, look.body)
    box(9.4f, 17.6f, 21.4f, 1.1f, 0f, look.skin)
    box(9.4f, 19.2f, 21.4f, 0.6f, 0f, look.skin.lit(0.25f))
    window(11.4f, 9.8f, 4.6f, 2.5f)
    flash(25.8f, 9.8f, 3.6f, 2.2f)
    lens(20.6f, 15f, 4.7f * look.lens, look.trim, look.coating, glass = 0.5f)
}

/** Ball with one eye that sits on a monitor. */
internal fun StudioPen.webcam(look: CameraLook) {
    ground(18f, 24.8f, 22f)
    line(24f, 23.8f, 33f, 24.4f, 0.7f, Color(0xFF3B3C40))
    side(look.skin, 17f, 7.6f, shape(9.8f, 24.6f, 14f, 16.6f, 22f, 16.6f, 26.2f, 24.6f), shine = 0.2f)
    ball(18f, 10.6f, 9f, look.body)
    ring(18f, 10.6f, 5.6f, 0.2f, Shade)
    lens(18f, 10.6f, 3.9f * look.lens, look.trim, look.coating, glass = 0.56f)
    dot(18f, 17.7f, 0.4f, Color(0xFFD98B3A))
}

/** Folded phone with a window for the clock. */
internal fun StudioPen.flipPhone(look: CameraLook) {
    ground(18f, 25f, 19f)
    metal(10.2f, 20f, 15.6f, 4.8f, 1.8f, look.body.shaded(0.18f))
    metal(10.8f, 1.2f, 14.4f, 20.4f, 1.8f, look.body)
    metal(11.8f, 1.2f, 12.4f, 2f, 0.8f, look.trim)
    lens(18f, 6.7f, 2.3f * look.lens, look.trim, look.coating, glass = 0.62f)
    screen(12.8f, 10f, 10.4f, 6.6f, Color(0xFF7FA6D6))
    for (i in 0..3) dot(15.9f + i * 1.4f, 18.9f, 0.3f, Ink)
}

/** Round phone, seen from the back. */
internal fun StudioPen.barPhone(look: CameraLook) {
    ground(18f, 25f, 18f)
    plastic(10.8f, 1.4f, 14.4f, 23.2f, 5.6f, look.body)
    plastic(12.2f, 10f, 11.6f, 13.4f, 4.2f, look.skin)
    line(15.6f, 12f, 20.4f, 12f, 0.34f, Shade)
    plastic(13.8f, 2.8f, 8.4f, 6.4f, 2.8f, Ink)
    lens(18f, 6f, 2.5f * look.lens, look.trim, look.coating, glass = 0.62f)
}

/** Early camera phone: a stub of an antenna, and a mirror beside the lens for a picture of oneself. */
internal fun StudioPen.antennaPhone(look: CameraLook) {
    ground(18f, 25f, 16f)
    plastic(21.2f, 0.4f, 2.4f, 4.4f, 1f, look.skin)
    plastic(11.8f, 2.8f, 12.4f, 22f, 2.4f, look.body)
    lens(15.6f, 7f, 2.1f * look.lens, look.trim, look.coating, glass = 0.62f)
    ball(20.6f, 7f, 1.7f, Chrome)
    metal(13f, 11.6f, 10f, 11.4f, 1f, look.body)
    line(15.4f, 13.4f, 20.6f, 13.4f, 0.34f, Shade)
}

/** Flat camera whose lens sits in a block that turns. */
internal fun StudioPen.swivel(look: CameraLook) {
    ground(18f, 23.4f, 34f)
    metal(25f, 6.2f, 4.2f, 1.6f, 0.6f, look.trim)
    plastic(11.6f, 7.4f, 21.6f, 15.2f, 1.6f, look.body)
    skin(28.2f, 9f, 3.8f, 12f, 1.2f, look.skin)
    line(15f, 19.8f, 22f, 19.8f, 0.4f, look.body.shaded(0.4f))
    line(15f, 10.4f, 25f, 10.4f, 0.16f, Shade)
    metal(10.6f, 9f, 1.8f, 12f, 0.3f, look.trim.shaded(0.35f))
    plastic(2.4f, 5.4f, 9f, 17.6f, 2.4f, look.skin)
    lens(6.9f, 11.4f, 3.7f * look.lens, look.trim, look.coating, glass = 0.54f)
    dot(6.9f, 19f, 0.5f, Lamp)
}

/** Folding games console with a small lens in the hinge. */
internal fun StudioPen.console(look: CameraLook) {
    ground(18f, 25.2f, 28f)
    plastic(5.8f, 0.6f, 24.4f, 11.8f, 1.8f, look.body)
    screen(10f, 2.2f, 16f, 8.4f, Color(0xFF7FB2C9))
    plastic(5.8f, 13.2f, 24.4f, 11.8f, 1.8f, look.body)
    screen(11.4f, 15f, 13.2f, 8.6f, Color(0xFF8FA5B4))
    box(7.0f, 18.2f, 3.2f, 1.05f, 0.2f, look.skin)
    box(8.07f, 17.1f, 1.05f, 3.2f, 0.2f, look.skin)
    for ((cx, cy) in listOf(27.4f to 17.3f, 27.4f to 20.1f, 26f to 18.7f, 28.8f to 18.7f)) dot(cx, cy, 0.6f, look.skin)
    plastic(8f, 11.4f, 20f, 2.8f, 1f, look.body.shaded(0.14f))
    lens(18f, 12.8f, 1.7f * look.lens, Soot, look.coating, glass = 0.64f)
}

/** Flat bar that goes into a shirt pocket. */
internal fun StudioPen.slim(look: CameraLook) {
    ground(18f, 21f, 35f)
    metal(6.4f, 6.9f, 4.6f, 1.5f, 0.5f, look.trim)
    metal(2f, 7.8f, 32f, 12.4f, 1.8f, look.body)
    skin(2f, 11f, 32f, 7.2f, 0f, look.skin)
    window(12.6f, 8.6f, 5.6f, 2.1f)
    line(5f, 14.6f, 12f, 14.6f, 0.4f, Color.White.copy(alpha = 0.3f))
    lens(26f, 14f, 4.9f * look.lens, look.trim, look.coating, glass = 0.5f)
}

/** Digital camera of the first years, held flat like binoculars. */
internal fun StudioPen.brick(look: CameraLook) {
    ground(18f, 23.2f, 35f)
    plastic(2.2f, 7.4f, 31.6f, 15f, 3.4f, look.body)
    plastic(2.2f, 7.4f, 31.6f, 6f, 3f, look.skin)
    window(14.6f, 8.9f, 5f, 2.8f)
    flash(21.8f, 8.7f, 6.2f, 3.2f)
    for (i in 0..4) line(25.6f + i * 1.3f, 16f, 25.6f + i * 1.3f, 20.2f, 0.42f, look.body.shaded(0.32f))
    line(14.6f, 18.4f, 20f, 18.4f, 0.4f, look.body.shaded(0.4f))
    lens(8.8f, 14.8f, 4.2f * look.lens, look.trim, look.coating, glass = 0.5f)
}

/** Display that is switched on: brighter towards the upper left. */
internal fun StudioPen.screen(x: Float, y: Float, w: Float, h: Float, color: Color) {
    box(x, y, w, h, 0.4f, Color(0xFF0A0B0D))
    box(
        x + 0.4f, y + 0.4f, w - 0.8f, h - 0.8f, 0.2f,
        Brush.linearGradient(listOf(color.lit(0.35f), color.shaded(0.25f), color.shaded(0.60f)), start = at(x, y), end = at(x + w, y + h)),
    )
    if (!fine) return
    line(x + w * 0.16f, y + h * 0.36f, x + w * 0.52f, y + h * 0.36f, 0.24f, Color.White.copy(alpha = 0.75f))
    line(x + w * 0.16f, y + h * 0.60f, x + w * 0.38f, y + h * 0.60f, 0.20f, Color.White.copy(alpha = 0.5f))
}
