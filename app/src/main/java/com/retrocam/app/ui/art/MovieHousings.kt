package com.retrocam.app.ui.art

import androidx.compose.ui.graphics.Color

// Film and cinema cameras. They are drawn from the side, because that is where they can be told apart.

private val Shade = Color.Black.copy(alpha = 0.35f)
private val Record = Color(0xFFC23A2C)

/** Small film camera on a pistol grip. */
internal fun StudioPen.pistolGrip(look: CameraLook) {
    val high = 8.2f * look.lens
    ground(20.5f, 24.9f, 18f)
    side(look.skin, 14f, 10.6f, shape(18.2f, 13.6f, 25.6f, 13.6f, 24.2f, 24.6f, 18.8f, 24.6f), shine = 0.22f)
    if (fine) for (i in 0..5) line(19f, 17.4f + i * 1.1f, 24.4f - i * 0.1f, 17.4f + i * 1.1f, 0.16f, Shade)
    metal(16.8f, 15.4f, 1.3f, 2.8f, 0.5f, look.trim)
    plastic(28.8f, 4.4f, 5f, 4f, 1f, Ink)
    metal(10.4f, 3.4f, 19.6f, 12f, 1.8f, look.body)
    skin(17.4f, 6.2f, 11.4f, 7.8f, 1f, look.skin)
    disc(14f, 7f, 1.7f, look.trim)
    line(14f, 7f, 14.9f, 6.1f, 0.24f, Ink)
    dot(13f, 12.6f, 0.45f, Record)
    line(17.6f, 4.7f, 26.6f, 4.7f, 0.3f, look.body.shaded(0.4f).copy(alpha = 0.7f))
    val top = 9.4f - high / 2
    metal(2.8f, top, 8.2f, high, 0.7f, look.trim)
    for (i in 0..3) line(5f + i * 1.2f, top + 0.4f, 5f + i * 1.2f, top + high - 0.4f, 0.24f, Shade)
    sideGlass(2.9f, 9.4f, 1.1f, high * 0.46f, look.coating)
}

/** Upright film camera with a crank. Three lenses on a turret, or a single one when its size is not the usual one. */
internal fun StudioPen.cineBox(look: CameraLook) {
    ground(18f, 24.8f, 24f)
    plastic(12f, 2.2f, 1.7f, 2.6f, 0.4f, look.skin)
    plastic(22.3f, 2.2f, 1.7f, 2.6f, 0.4f, look.skin)
    plastic(11.2f, 1.2f, 13.6f, 1.7f, 0.8f, look.skin)
    metal(26.8f, 12.4f, 2f, 2.8f, 0.4f, look.trim)
    line(28.6f, 13.8f, 31.8f, 18.6f, 0.9f, look.trim.shaded(0.15f))
    plastic(30.4f, 17.8f, 3.8f, 2f, 0.9f, Ink)
    metal(8.2f, 4f, 19.6f, 20.4f, 3.2f, look.body)
    skin(9.3f, 5.2f, 17.4f, 18f, 2.4f, look.skin)
    if (look.lens == 1f) {
        disc(18f, 14.8f, 7.6f, look.trim)
        lens(18f, 10.8f, 3.1f, Soot, look.coating, glass = 0.60f)
        lens(14.5f, 17f, 2.7f, Soot, look.coating, glass = 0.54f)
        lens(21.5f, 17f, 2.7f, Soot, look.coating, glass = 0.50f)
        dot(18f, 14.8f, 0.6f, Ink)
    } else {
        lens(18f, 14.8f, 6.8f * look.lens, look.trim, look.coating, glass = 0.62f)
    }
    window(21.8f, 5.0f, 4.4f, 2.4f)
}

/** Studio film camera: the reels turn in two round chambers on top. */
internal fun StudioPen.reelCamera(look: CameraLook) {
    ground(19f, 24.8f, 32f)
    plastic(17.6f, 3.6f, 9f, 7f, 0.4f, look.skin)
    for (cx in listOf(17.4f, 26.8f)) {
        plastic(cx - 4.7f, 0.8f, 9.4f, 9.4f, 4.7f, look.skin)
        ring(cx, 5.5f, 2.9f, 0.2f, Color.White.copy(alpha = 0.16f))
        dot(cx, 5.5f, 0.8f, look.trim)
    }
    metal(26.6f, 8.8f, 7.4f, 2.8f, 1.2f, Ink)
    metal(11.4f, 10.2f, 20f, 11f, 1.1f, look.body)
    plastic(14.2f, 12f, 9.2f, 7.4f, 0.6f, look.body.lit(0.08f))
    screen(24.8f, 12.4f, 5f, 2.6f, look.coating)
    disc(27.2f, 18f, 1.4f, look.trim)
    dot(16f, 17.6f, 0.45f, Record)
    line(3f, 22.6f, 31f, 22.6f, 0.8f, Steel)
    matteBox(look, 15.4f)
}

/** Film camera for the shoulder: the reel lies in a round chamber at the back. */
internal fun StudioPen.shoulderFilm(look: CameraLook) {
    ground(19f, 24.4f, 32f)
    plastic(12.4f, 2.6f, 13f, 1.8f, 0.8f, Ink)
    plastic(14f, 3.8f, 1.8f, 4f, 0.3f, Ink)
    plastic(22.4f, 3.8f, 1.8f, 4f, 0.3f, Ink)
    plastic(19.8f, 6.4f, 14f, 14.4f, 6.2f, look.skin)
    ring(26.6f, 13.6f, 4.6f, 0.22f, Color.White.copy(alpha = 0.15f))
    dot(26.6f, 13.6f, 1f, look.trim)
    metal(11.4f, 7.2f, 10.6f, 13.2f, 1.4f, look.body)
    plastic(13.2f, 4.9f, 8.4f, 2.6f, 1.2f, Ink)
    screen(13.4f, 9.4f, 5.2f, 2.4f, look.coating)
    disc(16f, 16f, 1.9f, look.trim)
    line(16f, 16f, 17f, 15f, 0.24f, Ink)
    side(Ink, 20f, 4.4f, shape(17.6f, 20f, 28f, 20f, 26.6f, 23.2f, 20.4f, 23.6f), shine = 0.16f)
    matteBox(look, 13.8f)
}

/** Digital cinema camera: a plain block between a hood and a battery. */
internal fun StudioPen.cinemaBlock(look: CameraLook) {
    ground(19f, 24.6f, 33f)
    plastic(9.4f, 2f, 18f, 1.9f, 0.8f, look.skin)
    plastic(11.6f, 3.4f, 2f, 3.6f, 0.3f, look.skin)
    plastic(23.2f, 3.4f, 2f, 3.6f, 0.3f, look.skin)
    plastic(28.4f, 7.6f, 5.2f, 12.6f, 0.8f, Ink)
    if (fine) for (i in 0..4) line(29.4f, 9.8f + i * 1.9f, 32.8f, 9.8f + i * 1.9f, 0.2f, Color.White.copy(alpha = 0.14f))
    metal(11f, 6.4f, 18f, 14.6f, 1.2f, look.body)
    plastic(13.4f, 8.2f, 13.6f, 8f, 0.6f, look.body.shaded(0.22f))
    screen(14.6f, 9.2f, 7.4f, 4f, look.coating)
    for (i in 0..2) dot(23.8f + i * 1.2f, 10.2f, 0.36f, look.body.lit(0.35f))
    for (i in 0..2) dot(23.8f + i * 1.2f, 12f, 0.36f, look.body.lit(0.35f))
    disc(16f, 18.4f, 1.1f, look.trim)
    dot(25.4f, 18.4f, 0.8f, Record)
    line(3f, 22.6f, 30.4f, 22.6f, 0.8f, Steel)
    matteBox(look, 14f)
}

/** Lens with the square hood in front of it, both pointing to the left. */
private fun StudioPen.matteBox(look: CameraLook, cy: Float) {
    val r = 4.3f * look.lens
    metal(5.4f, cy - r, 6.4f, r * 2f, 0.6f, look.trim)
    for (i in 0..3) line(7.4f + i * 1.1f, cy - r + 0.4f, 7.4f + i * 1.1f, cy + r - 0.4f, 0.24f, Shade)
    side(Ink, cy - 7f, 14f, shape(1.6f, cy - 7f, 6f, cy - 5f, 6f, cy + 5f, 1.6f, cy + 7f), shine = 0.22f)
    sideGlass(2f, cy, 0.95f, 5.4f, look.coating)
}
