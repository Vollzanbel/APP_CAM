package com.retrocam.app.ui.film

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.retrocam.app.camera.ProDial
import com.retrocam.app.ui.CameraValues
import com.retrocam.app.ui.kit.DeskItem
import com.retrocam.app.ui.kit.DeskReset
import com.retrocam.app.ui.kit.WordRing
import com.retrocam.app.ui.kit.roomFor
import com.retrocam.app.video.ShutterAngle
import com.retrocam.app.video.SoundSettings
import com.retrocam.app.video.VideoCodec
import com.retrocam.app.video.VideoQuality
import com.retrocam.app.video.VideoShape
import com.retrocam.app.video.VideoSpeeds
import com.retrocam.app.video.VideoWords

/** What a video adds to the desk: the rest of its format, its sound, and the angle of the shutter. */
internal class FilmPages(private val film: FilmValues, private val onHint: (String) -> Unit) {

    private val order = film.order
    private val sound = film.setup.sound
    val soundChanged: Boolean = sound != SoundSettings() || !order.sound

    fun format(): List<DeskItem> = listOfNotNull(
        choice("shape", "Bentuk", "Bentuk gambar", VideoShape.entries, order.shape, { it.label(film.heldUpright) }, order.shape.about, step = 92.dp) {
            film.change(order.copy(shape = it))
        },
        choice("speed", "Waktu", "Kecepatan waktu", VideoSpeeds.forRate(order.rate), order.speed, VideoSpeeds::label, VideoWords.speed(order), changed = order.speed != 1f) {
            film.change(order.copy(speed = it))
        },
        choice("quality", "Mutu", "Mutu video", VideoQuality.entries, order.quality, { it.label }, "${order.quality.about}. ${VideoWords.weight(order, film.heldUpright)}") {
            film.change(order.copy(quality = it))
        },
        choice("codec", "Kodek", "Cara menyimpan", VideoCodec.entries, order.codec, { it.label }, order.codec.about) {
            film.change(order.copy(codec = it))
        },
        choice("bars", "Batang", "Batang hitam", ON_OFF, order.bars, ::word, "Berkasnya tetap 16:9 dan sisanya hitam, pas untuk TV", enabled = order.shape != VideoShape.WIDE, changed = order.bars) {
            film.change(order.copy(bars = it))
        },
        if (film.isFinished) null else choice("steady", "Stabil", "Penstabil gambar", ON_OFF, order.steady && film.abilities.steady, ::word, "Meredam goyangan tangan, gambarnya sedikit lebih sempit", enabled = film.abilities.steady) {
            film.change(order.copy(steady = it))
        },
    )

    fun sound(): List<DeskItem> {
        val possible = order.speed == 1f
        val (label, title, about) = if (film.isFinished) Triple("Suara", "Suara video", "Suara aslinya ikut disimpan") else Triple("Rekam", "Rekam suara", "Mikrofon HP ikut merekam")
        return listOf(
            choice("sound", label, title, ON_OFF, order.hasSound, ::word, if (possible) about else "Suara hanya ada pada kecepatan asli", enabled = possible, changed = !order.sound) {
                film.change(order.copy(sound = it))
            },
            choice("gain", "Kuat", "Kekuatan suara", SoundSettings.GAINS, sound.gain, { if (it > 0) "+$it dB" else "$it dB" }, "Naikkan untuk suara yang jauh, turunkan di tempat ramai", enabled = order.hasSound, changed = sound.gain != 0, step = 84.dp) {
                film.onSetup(film.setup.copy(sound = sound.copy(gain = it)))
            },
            choice("low_cut", "Potong angin", "Potong suara angin", ON_OFF, sound.lowCut, ::word, "Meredam gemuruh angin dan suara tangan di HP", enabled = order.hasSound, changed = sound.lowCut) {
                film.onSetup(film.setup.copy(sound = sound.copy(lowCut = it)))
            },
        )
    }

    /** The shutter as cinema cameras count it. It can be turned while a video runs, like the other values of the camera. */
    fun angle(camera: CameraValues): DeskItem {
        val angle = camera.pro.angle
        val words = listOf("Auto") + ShutterAngle.CHOICES.map(VideoWords::degrees)
        return DeskItem(
            key = ANGLE,
            label = "Rana",
            value = angle?.let(VideoWords::degrees) ?: "Auto",
            changed = angle != null,
            enabled = camera.limits.supports(ProDial.SHUTTER),
            more = { onHint(VideoWords.angle(angle, order.rate)) },
            ring = { height ->
                WordRing("Bukaan rana", words, ShutterAngle.CHOICES.indexOf(angle) + 1, {
                    camera.onPro(camera.pro.copy(angle = ShutterAngle.CHOICES.getOrNull(it - 1), shutterNs = null))
                }, height, step = 84.dp)
            },
        )
    }

    fun resetFormat(): DeskReset {
        val usual = film.usual.copy(sound = order.sound)
        return DeskReset("Awal", "Kembalikan format ke awal", !film.locked && order != film.abilities.allowed(usual)) { film.change(usual) }
    }

    fun resetSound() = DeskReset("Awal", "Kembalikan pengaturan suara ke awal", !film.locked && soundChanged) {
        film.onSetup(film.setup.copy(order = order.copy(sound = true), sound = SoundSettings()))
    }

    private fun <T> choice(
        key: String,
        label: String,
        title: String,
        entries: List<T>,
        now: T,
        word: (T) -> String,
        hint: String,
        enabled: Boolean = true,
        changed: Boolean = false,
        step: Dp = 116.dp,
        change: (T) -> Unit,
    ) = DeskItem(
        key = key,
        label = label,
        value = word(now),
        changed = changed,
        enabled = enabled,
        weight = roomFor(label),
        more = { onHint(hint) },
        ring = { height ->
            if (film.locked) LockedRing(film.stage, height) else WordRing(title, entries.map(word), entries.indexOf(now).coerceAtLeast(0), { change(entries[it]) }, height, step = step)
        },
    )

    companion object {
        const val ANGLE = "angle"
        private val ON_OFF = listOf(false, true)
        private fun word(on: Boolean) = if (on) "Nyala" else "Mati"
    }
}
