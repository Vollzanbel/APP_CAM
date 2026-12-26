package com.retrocam.app.video

import com.retrocam.app.recipe.ColorGrade
import com.retrocam.app.recipe.LookIds
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
enum class ThemeGroup(val label: String) {
    @SerialName("cinema") CINEMA("Sinematik"),
    @SerialName("moment") MOMENT("Momen"),
    @SerialName("motion") MOTION("Gerak & waktu"),
}

/** What a video should become: a look together with the way it is filmed. */
@Serializable
data class VideoTheme(
    val id: String,
    val displayName: String,
    val group: ThemeGroup,
    /** What it is good for, in plain words. */
    val suitedFor: String,
    /** How to film with it. */
    val tip: String,
    val cameraId: String,
    val lensId: String,
    val filmId: String,
    /** Colour work on top of the equipment. */
    val grade: ColorGrade = ColorGrade.NEUTRAL,
    val rate: Int,
    val shape: VideoShape,
    val bars: Boolean = false,
    val speed: Float = 1f,
    /** How far the shutter opens, in degrees; null leaves it to the camera. */
    val angle: Float? = null,
    val sound: Boolean = true,
    val steady: Boolean = true,
) {
    val look: LookIds get() = LookIds(cameraId, lensId, filmId)

    /** [now] changed to this theme, as far as the camera can follow. Size, quality, and codec stay as they are. */
    fun order(now: VideoOrder, abilities: VideoAbilities): VideoOrder =
        abilities.allowed(now.copy(rate = rate, shape = shape, bars = bars, speed = speed, sound = sound, steady = steady && abilities.steady))

    /** Whether everything is still the way this theme has set it. */
    fun isChosen(ids: LookIds?, grade: ColorGrade, setup: VideoSetup, abilities: VideoAbilities): Boolean {
        val order = abilities.allowed(setup.order)
        return ids == look && grade == this.grade && setup.angle == angle && order(order, abilities) == order.copy(steady = order.steady && abilities.steady)
    }
}

@Serializable
private data class ThemeFile(val schemaVersion: Int, val themes: List<VideoTheme>)

object VideoThemes {
    const val PATH = "video_themes.json"
    const val CURRENT_SCHEMA_VERSION = 1

    private val json = Json { ignoreUnknownKeys = false }

    /** The themes whose equipment exists; [onProblem] hears about the others. */
    fun parse(raw: String, cameraIds: Set<String>, lensIds: Set<String>, filmIds: Set<String>, onProblem: (String) -> Unit): List<VideoTheme> {
        val file = try {
            json.decodeFromString(ThemeFile.serializer(), raw)
        } catch (t: Throwable) {
            onProblem("$PATH cannot be read: ${t.message}")
            return emptyList()
        }
        if (file.schemaVersion != CURRENT_SCHEMA_VERSION) {
            onProblem("$PATH has version ${file.schemaVersion} instead of $CURRENT_SCHEMA_VERSION")
            return emptyList()
        }
        val seen = HashSet<String>()
        return file.themes.filter { theme ->
            val problem = when {
                !seen.add(theme.id) -> "its id is used twice"
                listOf(theme.id, theme.displayName, theme.suitedFor, theme.tip).any { it.isBlank() } -> "a text is missing"
                theme.cameraId !in cameraIds -> "there is no camera ${theme.cameraId}"
                theme.lensId !in lensIds -> "there is no lens ${theme.lensId}"
                theme.filmId !in filmIds -> "there is no film ${theme.filmId}"
                theme.rate !in VideoOrder.RATES -> "nobody films ${theme.rate} pictures per second"
                theme.speed !in VideoSpeeds.forRate(theme.rate) -> "the speed ${theme.speed} does not fit ${theme.rate} pictures per second"
                theme.angle != null && theme.angle !in ShutterAngle.CHOICES -> "the shutter has no angle ${theme.angle}"
                theme.grade != theme.grade.safe() -> "a colour value is out of range"
                else -> null
            }
            if (problem != null) onProblem("${theme.id}: $problem")
            problem == null
        }
    }
}
