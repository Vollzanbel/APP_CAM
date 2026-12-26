package com.retrocam.app.ui.film

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.retrocam.app.ui.CameraMode
import com.retrocam.app.video.VideoAbilities
import com.retrocam.app.video.VideoOrder
import com.retrocam.app.video.VideoSetup
import com.retrocam.app.video.VideoSize
import com.retrocam.app.video.VideoSpeeds
import com.retrocam.app.video.VideoTheme

/** What the rings for a video turn, and what the camera can do with it. */
@Immutable
class FilmValues(
    val setup: VideoSetup,
    /** What the camera makes of the wish in [setup]. */
    val order: VideoOrder,
    val abilities: VideoAbilities = VideoAbilities(),
    val themes: List<VideoTheme> = emptyList(),
    val theme: VideoTheme? = null,
    val heldUpright: Boolean = true,
    /** What the recorder is doing. While it works, nothing that shapes the file can change. */
    val stage: FilmStage = FilmStage.READY,
    /** Where the format goes back to. */
    val usual: VideoOrder = VideoSetup.PRO.order,
    /** There is no sound that could be worked on. */
    val isSilent: Boolean = false,
    val onSetup: (VideoSetup) -> Unit = {},
    /** Null takes back what a theme has set. */
    val onTheme: (VideoTheme?) -> Unit = {},
) {
    val locked: Boolean get() = stage != FilmStage.READY

    /** It exists already and is only being worked on. */
    val isFinished: Boolean get() = abilities.taken != null

    fun change(next: VideoOrder) = onSetup(setup.copy(order = next))

    fun changeSize(size: VideoSize) = change(abilities.withSize(order, size))

    fun changeRate(rate: Int) {
        val next = abilities.withRate(order, rate)
        change(
            when {
                // Nobody takes so many pictures to see them at their usual speed.
                next.isFast && !order.isFast && order.speed == 1f -> next.copy(speed = VideoSpeeds.nearest(rate, SMOOTH / rate))
                !next.isFast && order.isFast -> next.copy(speed = 1f)
                else -> next
            },
        )
    }

    private companion object {
        const val SMOOTH = 30f
    }
}

/** How videos are recorded: one setup for each of the two modes, kept from one day to the next. */
@Stable
class FilmStudio(
    val themes: List<VideoTheme>,
    simple: VideoSetup,
    pro: VideoSetup,
    private val onKeep: (simple: VideoSetup, pro: VideoSetup) -> Unit = { _, _ -> },
) {
    private var simple by mutableStateOf(simple)
    private var pro by mutableStateOf(pro)

    fun setup(mode: CameraMode): VideoSetup = if (mode == CameraMode.VIDEO_PRO) pro else simple

    fun change(mode: CameraMode, next: VideoSetup) {
        if (next == setup(mode)) return
        if (mode == CameraMode.VIDEO_PRO) pro = next else simple = next
        onKeep(simple, pro)
    }
}
