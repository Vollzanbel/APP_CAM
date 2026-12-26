package com.retrocam.app.ui.art

import androidx.compose.ui.graphics.Color
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Paints one camera from the front in the field of a [StudioPen]. */
internal class CameraPainter(private val pen: StudioPen, private val look: CameraLook) {

    private val body = look.body
    private val skin = look.skin
    private val trim = look.trim

    fun paint() = when (look.housing) {
        Housing.RANGEFINDER -> rangefinder()
        Housing.SLR -> slr()
        Housing.CARD -> card()
        Housing.SLIDE -> slide()
        Housing.GRIP -> grip()
        Housing.BRIDGE -> bridge()
        Housing.FLOPPY -> floppy()
        Housing.POINT_SHOOT -> pointShoot()
        Housing.CLAMSHELL -> clamshell()
        Housing.HALF_FRAME -> halfFrame()
        Housing.POCKET -> pocket()
        Housing.DISPOSABLE -> disposable()
        Housing.TOY_ROLL -> toyRoll()
        Housing.TOY_BOX -> toyBox()
        Housing.EYEBALL -> eyeball()
        Housing.FOLDING -> folding()
        Housing.WEDGE -> wedge()
        Housing.INSTAX -> instax()
        Housing.TWIN_LENS -> twinLens()
        Housing.CUBE -> cube()
        Housing.HAND_CAMCORDER -> handCamcorder()
        Housing.SHOULDER_CAMCORDER -> shoulderCamcorder()
        Housing.PHONE -> phone()
        Housing.SLIDER_PHONE -> sliderPhone()
        Housing.PISTOL_GRIP -> pen.pistolGrip(look)
        Housing.CINE_BOX -> pen.cineBox(look)
        Housing.REEL_CAMERA -> pen.reelCamera(look)
        Housing.SHOULDER_FILM -> pen.shoulderFilm(look)
        Housing.CINEMA_BLOCK -> pen.cinemaBlock(look)
        Housing.STICK -> pen.stick(look)
        Housing.ACTION -> pen.action(look)
        Housing.KEYCHAIN -> pen.keychain(look)
        Housing.WEBCAM -> pen.webcam(look)
        Housing.FLIP_PHONE -> pen.flipPhone(look)
        Housing.BAR_PHONE -> pen.barPhone(look)
        Housing.ANTENNA_PHONE -> pen.antennaPhone(look)
        Housing.SWIVEL -> pen.swivel(look)
        Housing.CONSOLE -> pen.console(look)
        Housing.SLIM -> pen.slim(look)
        Housing.BRICK -> pen.brick(look)
        Housing.DSLR -> pen.dslr(look)
        Housing.BARREL -> pen.barrel(look)
        Housing.PRESS -> pen.press(look)
        Housing.BOX -> pen.boxCamera(look)
        Housing.PANORAMA -> pen.panorama(look)
        Housing.SWING_LENS -> pen.swingLens(look)
        Housing.PACK_FILM -> pen.packFilm(look)
        Housing.INSTAMATIC -> pen.instamatic(look)
    }

    private fun mainLens(cx: Float, cy: Float, radius: Float, glass: Float = 0.56f) =
        pen.lens(cx, cy, radius * look.lens, trim, look.coating, glass)

    private fun rangefinder() = with(pen) {
        ground(18f, 23f, 32f)
        knob(5.2f, 4.7f, 3.4f, 1.8f, body)
        knob(20.4f, 4.3f, 3.8f, 2.2f, body)
        metal(25.6f, 5.0f, 1.5f, 1.4f, 0.4f, Chrome)
        metal(27.6f, 5.3f, 3.6f, 0.9f, 0.4f, body)
        metal(3f, 6f, 30f, 16.4f, 2.8f, body)
        skin(3f, 10.7f, 30f, 9.6f, 0f, skin)
        line(3.2f, 10.7f, 32.8f, 10.7f, 0.14f, Color.Black.copy(alpha = 0.5f))
        line(3.2f, 20.3f, 32.8f, 20.3f, 0.14f, Color.White.copy(alpha = 0.18f))
        window(26.2f, 7.1f, 4.9f, 2.7f)
        window(20.6f, 7.4f, 3.6f, 2.1f)
        window(15.8f, 7.6f, 1.9f, 1.7f)
        mainLens(16.4f, 14.9f, 6.5f)
    }

    private fun slr() = with(pen) {
        ground(18f, 23.4f, 32f)
        knob(5.2f, 6.1f, 3.8f, 2.2f, body)
        knob(25.0f, 5.8f, 3.9f, 2.4f, body)
        metal(29.6f, 6.9f, 1.4f, 1.3f, 0.4f, Chrome)
        side(body, 3.4f, 6f, shape(12.2f, 9f, 14.4f, 3.6f, 21.6f, 3.6f, 23.8f, 9f), shine = 0.42f)
        metal(3f, 8f, 30f, 14.8f, 2.2f, body)
        side(body, 3.4f, 9f, shape(12.6f, 11.4f, 13.4f, 6.4f, 22.6f, 6.4f, 23.4f, 11.4f), shine = 0.30f)
        skin(3f, 11.6f, 30f, 9.0f, 0f, skin)
        line(3.2f, 11.6f, 32.8f, 11.6f, 0.14f, Color.Black.copy(alpha = 0.5f))
        line(3.2f, 20.6f, 32.8f, 20.6f, 0.14f, Color.White.copy(alpha = 0.18f))
        dot(28.6f, 14f, 0.55f, Color(0xFF8E2A22))
        mainLens(18f, 15.4f, 6.9f)
    }

    private fun card() = with(pen) {
        ground(18f, 22.9f, 30f)
        metal(7.4f, 5.9f, 4.6f, 1.6f, 0.5f, trim)
        metal(13.2f, 6.3f, 2.4f, 1f, 0.4f, trim)
        metal(4f, 7f, 28f, 15.4f, 2.3f, body)
        if (fine) for (i in 0..8) line(4.8f, 9.2f + i * 1.45f, 31.2f, 9.2f + i * 1.45f, 0.07f, Color.White.copy(alpha = 0.07f))
        flash(6.6f, 9.1f, 4.6f, 2.5f)
        dot(13.1f, 10.3f, 0.6f, Color(0xFF3A1512))
        line(6.8f, 19.4f, 11.6f, 19.4f, 0.42f, body.shaded(0.45f).copy(alpha = 0.7f))
        mainLens(20.9f, 14.7f, 5.9f, 0.50f)
    }

    private fun slide() = with(pen) {
        ground(18f, 22.8f, 31f)
        metal(9f, 6.1f, 4f, 1.4f, 0.5f, body)
        metal(3.5f, 7f, 29f, 15.2f, 1.6f, body.shaded(0.28f))
        flash(18.6f, 8.2f, 4.2f, 2.0f)
        dot(24.6f, 9.2f, 0.45f, Color(0xFFB9562E))
        // The cover slides down and frees the lens.
        metal(3.5f, 11.0f, 29f, 11.2f, 1.6f, body)
        line(13f, 13.0f, 23f, 13.0f, 0.5f, body.shaded(0.35f))
        line(13f, 13.35f, 23f, 13.35f, 0.14f, Color.White.copy(alpha = 0.35f))
        box(26.0f, 7.5f, 5.4f, 3.3f, 0.6f, Color(0xFF0C0C0E))
        glass(28.7f, 9.15f, 1.25f, look.coating)
        line(5.4f, 19.6f, 10f, 19.6f, 0.42f, body.shaded(0.45f).copy(alpha = 0.7f))
    }

    private fun grip() = with(pen) {
        ground(18f, 23.1f, 31f)
        knob(23.6f, 5.7f, 4.6f, 2.6f, trim)
        metal(5.8f, 6.5f, 3.2f, 1.6f, 0.6f, trim)
        metal(15.2f, 6.9f, 6f, 1.3f, 0.2f, Steel)
        plastic(3.5f, 7.8f, 29f, 14.8f, 1.9f, body)
        skin(3.9f, 9.2f, 5.6f, 12.6f, 1.6f, skin)
        line(9.6f, 9f, 9.6f, 21.8f, 0.2f, Color.Black.copy(alpha = 0.45f))
        window(26.6f, 9.2f, 4.0f, 2.2f)
        dot(12.0f, 10.3f, 0.55f, Color(0xFF4A1C16))
        mainLens(19.3f, 15.1f, 6.4f)
    }

    private fun bridge() = with(pen) {
        ground(18f, 23.4f, 30f)
        plastic(11.4f, 4.2f, 14.8f, 6f, 1.8f, body)
        flash(14f, 5.2f, 9.6f, 2.0f)
        knob(27f, 6.2f, 4f, 2.2f, trim)
        plastic(4f, 7.8f, 28f, 15f, 2.2f, body)
        skin(4f, 8.6f, 6.6f, 14.2f, 2.2f, skin)
        metal(5.6f, 6.7f, 3.4f, 1.6f, 0.7f, Chrome)
        dot(27.6f, 11.8f, 0.8f, Color(0xFF3A1512))
        line(26.6f, 20.4f, 30.4f, 20.4f, 0.42f, body.lit(0.35f).copy(alpha = 0.7f))
        mainLens(18.8f, 15.4f, 6.6f)
    }

    private fun floppy() = with(pen) {
        ground(18f, 24f, 31f)
        metal(6f, 3.9f, 3.6f, 1.5f, 0.5f, trim)
        plastic(3.6f, 5f, 28.8f, 18.4f, 1.3f, body)
        plastic(3.6f, 5f, 28.8f, 4.6f, 1.3f, body.shaded(0.16f))
        flash(20.6f, 6.1f, 6.4f, 2.4f)
        window(28.2f, 6.2f, 3f, 2.2f)
        box(17.6f, 12.6f, 12.6f, 0.8f, 0.2f, Color(0xFF101113))
        line(17.6f, 13.5f, 30.2f, 13.5f, 0.1f, Color.White.copy(alpha = 0.3f))
        for (i in 0..4) line(20f + i * 1.7f, 16.6f, 20f + i * 1.7f, 20.6f, 0.4f, body.shaded(0.35f))
        pen.lens(10.4f, 14.6f, 4.9f, trim, look.coating)
    }

    private fun pointShoot() = with(pen) {
        ground(18f, 23f, 31f)
        metal(6.4f, 5.9f, 3.6f, 1.6f, 0.7f, trim)
        metal(22f, 6.2f, 3f, 1.1f, 0.5f, trim)
        metal(3.5f, 7f, 29f, 15.4f, 3.1f, body)
        // Raised field that holds finder and lens.
        plastic(11.2f, 8.1f, 12.4f, 13.2f, 2.2f, body.shaded(0.10f))
        window(13.6f, 8.9f, 4.6f, 1.9f)
        window(19.2f, 9.0f, 1.6f, 1.6f)
        window(21.2f, 9.0f, 1.6f, 1.6f)
        flash(25f, 8.8f, 5.4f, 2.9f)
        line(5.6f, 19.6f, 9.2f, 19.6f, 0.36f, body.shaded(0.5f).copy(alpha = 0.6f))
        dot(27.8f, 17.8f, 0.35f, Color(0xFFC4472E))
        mainLens(17.4f, 15.8f, 4.9f, 0.48f)
    }

    private fun clamshell() = with(pen) {
        ground(18f, 23f, 31f)
        dot(9.2f, 7.4f, 1.1f, Color(0xFFB5402C))
        plastic(3f, 7.4f, 30f, 15f, 5.4f, body.shaded(0.12f))
        box(11.4f, 8.2f, 12.4f, 13.4f, 1.6f, Color(0xFF0E0E10))
        window(13.4f, 9f, 4.4f, 1.9f)
        window(19.4f, 9f, 2.6f, 1.6f)
        flash(25.4f, 9.4f, 5.0f, 2.8f)
        mainLens(17.4f, 16.0f, 4.5f, 0.5f)
        // The cover, pushed aside.
        side(
            body, 7.4f, 15f,
            androidx.compose.ui.graphics.Path().apply {
                moveTo(x(8.4f), y(7.4f)); lineTo(x(11.2f), y(7.4f))
                quadraticTo(x(13.0f), y(14.9f), x(11.2f), y(22.4f)); lineTo(x(8.4f), y(22.4f))
                quadraticTo(x(3f), y(22.4f), x(3f), y(17f)); lineTo(x(3f), y(12.8f)); quadraticTo(x(3f), y(7.4f), x(8.4f), y(7.4f)); close()
            },
            shine = 0.34f,
        )
        for (i in 0..3) line(8.4f + i * 0.8f, 12.4f, 8.4f + i * 0.8f, 17.4f, 0.26f, body.shaded(0.5f))
    }

    private fun halfFrame() = with(pen) {
        ground(18f, 23f, 27f)
        metal(23f, 5.3f, 2.2f, 1.4f, 0.4f, Chrome)
        knob(8.4f, 5.2f, 3.2f, 1.6f, body)
        metal(5.6f, 6.4f, 24.8f, 16f, 2.3f, body)
        skin(5.6f, 10.4f, 24.8f, 9.8f, 0f, skin)
        line(5.8f, 10.4f, 30.2f, 10.4f, 0.14f, Color.Black.copy(alpha = 0.5f))
        window(19.8f, 7.3f, 5.2f, 2.3f)
        dot(15.4f, 8.5f, 0.55f, Color(0xFF7E2B22))
        val r = 6.5f * look.lens
        lens(17.4f, 15f, r, trim, look.coating, glass = 0.36f, front = Color(0xFF2A2C30))
        // The light meter: a ring of tiny lenses around the real one.
        val cells = 22
        for (i in 0 until cells) {
            val a = (i * 2 * PI / cells).toFloat()
            dot(17.4f + r * 0.66f * cos(a), 15f + r * 0.66f * sin(a), r * 0.082f, Color(0xFFAEB9C2).copy(alpha = 0.75f))
        }
    }

    private fun pocket() = with(pen) {
        ground(18f, 23f, 27f)
        metal(8.6f, 6.9f, 2f, 1.3f, 0.4f, Chrome)
        metal(6f, 7.8f, 24f, 14.6f, 1.6f, body)
        skin(6f, 11.2f, 24f, 9.6f, 0f, skin)
        line(6.2f, 11.2f, 29.8f, 11.2f, 0.14f, Color.Black.copy(alpha = 0.5f))
        window(20.4f, 8.4f, 4.6f, 2.0f)
        window(12.2f, 8.6f, 1.9f, 1.6f)
        for (cx in listOf(9.9f, 26.1f)) {
            dot(cx + 0.1f, 15.9f, 2.7f, Color.Black.copy(alpha = 0.4f))
            dot(cx, 15.6f, 2.6f, trim.shaded(0.30f))
            for (i in 0 until 16) {
                val a = (i * 2 * PI / 16).toFloat()
                line(cx + 2.1f * cos(a), 15.6f + 2.1f * sin(a), cx + 2.6f * cos(a), 15.6f + 2.6f * sin(a), 0.16f, Color.Black.copy(alpha = 0.5f))
            }
            dot(cx, 15.6f, 1.9f, trim.lit(0.12f))
            line(cx, 14.1f, cx, 15.2f, 0.26f, Ink)
        }
        mainLens(18f, 15.7f, 4.9f, 0.52f)
    }

    private fun disposable() = with(pen) {
        ground(18f, 22.8f, 29f)
        knob(25.6f, 6.0f, 4.2f, 1.6f, Soot)
        plastic(7.4f, 6.2f, 2.8f, 1.2f, 0.5f, skin)
        plastic(4.4f, 7f, 27.2f, 15.2f, 1.1f, body)
        // Printed sleeve.
        side(skin, 7f, 15.2f, shape(4.4f, 15.8f, 12.6f, 15.8f, 9.4f, 22.2f, 4.4f, 22.2f), shine = 0.2f)
        side(skin, 7f, 15.2f, shape(20.6f, 15.8f, 31.6f, 15.8f, 31.6f, 22.2f, 17.4f, 22.2f), shine = 0.2f)
        line(6.2f, 9.2f, 10.2f, 9.2f, 0.55f, skin)
        line(6.2f, 10.7f, 8.8f, 10.7f, 0.4f, skin.copy(alpha = 0.7f))
        plastic(11.8f, 8f, 9.4f, 11.4f, 1.4f, Ink)
        window(14.2f, 8.7f, 4.6f, 1.9f)
        flash(23f, 8.4f, 7f, 4.6f)
        pen.lens(16.5f, 15f, 3.5f, Soot, look.coating, glass = 0.42f)
    }

    private fun toyRoll() = with(pen) {
        ground(18f, 23.5f, 31f)
        plastic(11.6f, 2.8f, 12.8f, 6.6f, 1.3f, body)
        window(14.6f, 4.0f, 6.8f, 2.9f)
        knob(27f, 5.8f, 4.2f, 2.0f, skin)
        plastic(3.4f, 7.6f, 29.2f, 15.4f, 2.6f, body)
        skin(5f, 9.4f, 26f, 11.8f, 1.6f, skin.copy(alpha = 1f))
        metal(2.9f, 11.4f, 1.1f, 7f, 0.4f, Steel)
        metal(32f, 11.4f, 1.1f, 7f, 0.4f, Steel)
        mainLens(18f, 15.4f, 6.3f, 0.46f)
        line(24.6f, 18.4f, 26.6f, 19.6f, 0.5f, Chrome)
    }

    private fun toyBox() = with(pen) {
        ground(18f, 22.8f, 27f)
        knob(24.4f, 5.7f, 3.8f, 1.8f, trim)
        metal(8f, 6f, 2.6f, 1.4f, 0.5f, trim)
        plastic(5f, 7f, 26f, 15f, 3f, body)
        if (fine) for (i in 0..5) line(5.6f, 11.4f + i * 1.7f, 30.4f, 11.4f + i * 1.7f, 0.12f, Color.Black.copy(alpha = 0.16f))
        line(5.4f, 10.2f, 30.6f, 10.2f, 0.5f, skin.copy(alpha = 0.85f))
        window(22.4f, 7.7f, 4.8f, 2.0f)
        flash(7.2f, 7.8f, 4.2f, 1.8f)
        mainLens(17.6f, 15.6f, 5f, 0.44f)
    }

    private fun eyeball() = with(pen) {
        ground(18f, 24.4f, 20f)
        plastic(9.6f, 13f, 16.8f, 11f, 1f, body)
        box(11.4f, 17.4f, 13.2f, 4.6f, 0.4f, skin)
        for (i in 0..2) line(12.8f, 18.6f + i, 23.2f - i * 2.4f, 18.6f + i, 0.3f, Color.White.copy(alpha = 0.6f))
        for (i in 0..7) line(11.6f + i * 1.83f, 13.4f, 11.6f + i * 1.83f, 15.4f, 0.4f, body.shaded(0.35f))
        lens(18f, 8.2f, 6.2f, body, look.coating, glass = 0.40f, front = body.shaded(0.25f))
    }

    private fun folding() = with(pen) {
        ground(18f, 24f, 31f)
        // Bellows on both sides of the lens board.
        side(Ink, 9f, 11f, shape(6.4f, 19f, 10f, 8f, 26f, 8f, 29.6f, 19f), shine = 0.12f)
        for (i in 0..4) {
            line(7.2f + i * 0.55f, 18.4f, 10f + i * 0.4f, 9f, 0.12f, Color.White.copy(alpha = 0.16f))
            line(28.8f - i * 0.55f, 18.4f, 26f - i * 0.4f, 9f, 0.12f, Color.White.copy(alpha = 0.16f))
        }
        side(body, 2.6f, 6f, shape(10.6f, 8.4f, 13f, 3f, 23f, 3f, 25.4f, 8.4f), shine = 0.42f)
        window(14.4f, 4.2f, 7.2f, 2.6f)
        metal(9.6f, 8.2f, 16.8f, 11f, 0.8f, body)
        skin(10.4f, 9f, 15.2f, 9.4f, 0.5f, skin)
        lens(15.4f, 13.8f, 3.4f, trim, look.coating, glass = 0.5f)
        dot(21.6f, 13.8f, 1.5f, Ink)
        dot(21.6f, 13.8f, 0.9f, Color(0xFF6B7F92))
        dot(9.0f, 16.6f, 0.9f, Color(0xFFB5402C))
        metal(4.6f, 18.8f, 26.8f, 4.6f, 0.8f, body)
        box(6f, 20.4f, 24f, 0.9f, 0.3f, Color(0xFF0B0B0C))
        line(6f, 21.4f, 30f, 21.4f, 0.1f, Color.White.copy(alpha = 0.35f))
    }

    private fun wedge() = with(pen) {
        ground(18f, 24.2f, 32f)
        side(body, 4f, 11f, shape(4.6f, 14f, 8f, 3.8f, 28f, 3.8f, 31.4f, 14f), shine = 0.34f)
        flash(10f, 5f, 9.6f, 3f)
        plastic(4.6f, 11.4f, 26.8f, 12.4f, 1.6f, body)
        window(24f, 5.2f, 4f, 3f)
        // Stripe from the lens down to the slot.
        for ((i, color) in listOf(Color(0xFF3E7FB8), Color(0xFF4FA36B), Color(0xFFE9B949), Color(0xFFDD7A2F), Color(0xFFC2433A)).withIndex()) {
            box(13.4f + i * 1.05f, 15.4f, 1.05f, 4.2f, 0f, color)
        }
        lens(16f, 12.6f, 4.0f, trim, look.coating, glass = 0.52f)
        dot(24.8f, 14.4f, 1.7f, skin.shaded(0.2f))
        dot(24.8f, 14.2f, 1.45f, skin)
        dot(9.0f, 13.8f, 0.9f, Ink)
        dot(9.0f, 13.8f, 0.5f, Color(0xFF6B7F92))
        box(6.4f, 19.4f, 23.2f, 1.2f, 0.3f, Color(0xFF0B0B0C))
        line(6.4f, 20.8f, 29.6f, 20.8f, 0.12f, Color.White.copy(alpha = 0.35f))
    }

    private fun instax() = with(pen) {
        ground(18f, 24.2f, 26f)
        plastic(5.4f, 3f, 25.2f, 20.8f, 4.6f, body)
        plastic(5.4f, 16.6f, 25.2f, 7.2f, 4.0f, skin)
        box(5.4f, 15.6f, 25.2f, 3f, 0f, skin.shaded(0.06f))
        line(5.5f, 15.6f, 30.5f, 15.6f, 0.16f, Color.White.copy(alpha = 0.4f))
        window(9f, 5f, 4f, 2.8f)
        flash(21f, 4.8f, 6.8f, 3.4f)
        dot(9.2f, 12.8f, 1.5f, body.shaded(0.35f))
        dot(9.2f, 12.6f, 1.3f, Chrome)
        mainLens(18.4f, 13.8f, 6.0f, 0.42f)
    }

    private fun twinLens() = with(pen) {
        ground(18f, 25f, 20f)
        metal(9.8f, 1.6f, 16.4f, 5f, 0.8f, Color(0xFF3A3C40))
        metal(26f, 11.6f, 2.2f, 4f, 0.5f, body)
        metal(26f, 17.6f, 1.6f, 2.6f, 0.5f, body)
        metal(9.4f, 5.4f, 17.2f, 19f, 1f, body.shaded(0.1f))
        skin(10.2f, 6.4f, 15.6f, 17f, 0.6f, skin)
        metal(12.2f, 6.6f, 11.6f, 16.6f, 2.6f, body)
        lens(18f, 10.6f, 3.7f, trim, look.coating, glass = 0.62f)
        lens(18f, 18.4f, 4.1f, trim, look.coating, glass = 0.60f)
        dot(13.6f, 14.5f, 0.8f, Ink)
        dot(22.4f, 14.5f, 0.8f, Ink)
    }

    private fun cube() = with(pen) {
        ground(18f, 24.6f, 25f)
        metal(9.4f, 1.8f, 17.2f, 4f, 0.7f, Color(0xFF3A3C40))
        metal(27.4f, 10.6f, 2.6f, 6f, 0.6f, trim)
        dot(29.4f, 13.6f, 1.2f, trim.shaded(0.25f))
        metal(8f, 4.4f, 20f, 19.6f, 1.1f, body)
        skin(9.2f, 5.6f, 17.6f, 17.2f, 0.5f, skin)
        mainLens(18f, 14.4f, 7.5f, 0.62f)
        metal(24.6f, 21.4f, 1.8f, 1.4f, 0.3f, Chrome)
    }

    private fun handCamcorder() = with(pen) {
        ground(18f, 22.6f, 31f)
        plastic(25.4f, 4.6f, 9f, 4.6f, 1.2f, skin)
        plastic(8f, 7f, 24.6f, 13.4f, 2.4f, body)
        plastic(11.6f, 8.6f, 14.6f, 9.8f, 1.2f, body.lit(0.10f))
        line(12.6f, 16.4f, 18.6f, 16.4f, 0.4f, body.shaded(0.45f))
        skin(27.2f, 9.6f, 4.6f, 8.6f, 1.6f, skin)
        dot(29.4f, 12f, 0.95f, Color(0xFFC23A2C))
        plastic(12.4f, 5.4f, 7.4f, 2f, 0.8f, skin)
        // Barrel seen from the side, its front glass as a narrow ellipse.
        metal(2.6f, 8.4f, 6.6f, 10.4f, 0.8f, trim)
        for (i in 0..3) line(4.6f + i * 1.1f, 8.8f, 4.6f + i * 1.1f, 18.4f, 0.22f, Color.White.copy(alpha = 0.12f))
        sideGlass(2.6f, 13.6f, 1.2f, 4.7f, look.coating)
    }

    private fun shoulderCamcorder() = with(pen) {
        ground(18f, 23f, 33f)
        // Handle with the microphone in front.
        plastic(10f, 3.2f, 18.6f, 2.0f, 0.9f, skin)
        plastic(11.4f, 4.6f, 2.2f, 3.6f, 0.4f, skin)
        plastic(24.6f, 4.6f, 2.6f, 3.6f, 0.4f, skin)
        plastic(3.4f, 2.8f, 7.4f, 2.6f, 1.2f, Color(0xFF17181A))
        plastic(28.4f, 5.2f, 6.6f, 4.4f, 1f, skin)
        plastic(8f, 7.8f, 23.4f, 13f, 1.6f, body)
        plastic(13.6f, 9.4f, 13.4f, 9f, 0.8f, body.lit(0.08f))
        dot(29f, 12.4f, 0.95f, Color(0xFFC23A2C))
        for (i in 0..2) dot(15.6f + i * 2f, 16.8f, 0.5f, body.shaded(0.5f))
        metal(5.6f, 8.6f, 4.4f, 11.4f, 0.6f, Gray)
        for (i in 0..2) line(6.6f + i * 1.2f, 9f, 6.6f + i * 1.2f, 19.6f, 0.24f, Color.White.copy(alpha = 0.12f))
        side(Ink, 7f, 14.6f, shape(1.6f, 7f, 5.8f, 8.6f, 5.8f, 20f, 1.6f, 21.6f), shine = 0.2f)
        sideGlass(2.0f, 14.3f, 0.9f, 5.6f, look.coating)
    }

    private fun phone() = with(pen) {
        ground(18f, 25f, 17f)
        metal(11.4f, 1.2f, 13.2f, 23.6f, 2.3f, if (skin == Ink) Color(0xFF6E7378) else skin)
        plastic(12f, 1.8f, 12f, 22.4f, 1.9f, body)
        val r = 1.75f * look.lens
        if (look.lens > 1.1f) {
            plastic(12.6f, 3.2f, 10.8f, r * 2f + 1.4f, 1.2f, body.shaded(0.35f))
            lens(17.0f, 3.9f + r, r, Steel, look.coating, glass = 0.66f)
            flash(20.2f, 2.9f + r, 2.2f, 1.9f)
        } else {
            lens(15f, 5.2f, r, Steel, look.coating, glass = 0.66f)
            dot(18.2f, 5.2f, 0.55f, Color(0xFFE9E3D2))
        }
        dot(18f, 14.4f, 1.5f, body.lit(0.16f))
        line(16f, 21.6f, 20f, 21.6f, 0.3f, body.lit(0.22f))
    }

    private fun sliderPhone() = with(pen) {
        ground(18f, 25f, 17f)
        plastic(11.2f, 1.2f, 13.6f, 23.6f, 2.0f, body)
        metal(12.2f, 2.4f, 11.6f, 8.2f, 1.2f, skin)
        lens(15.8f, 6.5f, 2.7f, Ink, look.coating, glass = 0.62f)
        flash(19.6f, 4.8f, 3.4f, 2f)
        dot(20f, 8.6f, 0.5f, Ink)
        line(11.4f, 12.4f, 24.6f, 12.4f, 0.2f, Color.Black.copy(alpha = 0.55f))
        line(11.4f, 12.65f, 24.6f, 12.65f, 0.1f, Color.White.copy(alpha = 0.3f))
        for (i in 0..3) line(16f, 20f + i * 0.7f, 20f, 20f + i * 0.7f, 0.22f, body.shaded(0.5f))
    }

    private companion object {
        val Gray = Color(0xFF4C4F54)
    }
}
