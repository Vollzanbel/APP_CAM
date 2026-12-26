package com.retrocam.app.ui.film

import android.Manifest
import android.app.Activity
import android.content.pm.ActivityInfo
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import com.retrocam.app.camera.CameraController
import com.retrocam.app.camera.FilmOrder
import com.retrocam.app.camera.FrameTransform
import com.retrocam.app.camera.Hold
import com.retrocam.app.camera.HoldSensor
import com.retrocam.app.camera.ProSettings
import com.retrocam.app.effects.EffectEngine
import com.retrocam.app.effects.StampTime
import com.retrocam.app.storage.RecipeExifMetadata
import com.retrocam.app.storage.VideoStore
import com.retrocam.app.ui.CameraMode
import com.retrocam.app.ui.LookChoice
import com.retrocam.app.ui.hasPermission
import com.retrocam.app.video.FastRecorder
import com.retrocam.app.video.LabOrder
import com.retrocam.app.video.VideoAbilities
import com.retrocam.app.video.VideoNotes
import com.retrocam.app.video.VideoRecorder
import com.retrocam.app.video.VideoSetup
import com.retrocam.app.video.VideoTheme
import com.retrocam.app.video.VideoWords
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** What the camera screen needs for filming. */
class FilmRig(
    /** What the rings turn; null while the camera takes photos. */
    val values: FilmValues?,
    /** What the session of the camera is set up for; null for photos. */
    val camera: FilmOrder?,
    /** Width to height of the picture as it lies on the screen. */
    val aspect: Float,
    /** Starts a recording, or ends the one that runs. */
    val toggle: () -> Unit,
)

/** Puts together the wishes of the user, what the camera can do, and the way the phone is held. */
@Composable
fun rememberFilmRig(
    mode: CameraMode,
    studio: FilmStudio,
    session: FilmSession,
    engine: EffectEngine,
    controller: CameraController,
    /** Null until the camera was set up for a video once. */
    abilities: VideoAbilities?,
    look: LookChoice,
    /** The date is drawn into the picture. */
    stamped: Boolean,
    pro: ProSettings,
    onPro: (ProSettings) -> Unit,
    displayRotation: Int,
    screenUpright: Boolean,
    onMessage: (String) -> Unit,
): FilmRig {
    val context = LocalContext.current
    val busy = session.stage != FilmStage.READY
    KeepStill(busy)
    KeepAwake(busy || session.developing != null)
    val turned = rememberTurn(displayRotation, awake = mode.films, frozen = busy)
    val heldUpright = screenUpright == (turned % 180 == 0)

    val setup = studio.setup(mode)
    val order = abilities?.allowed(setup.order) ?: setup.order
    val possible = abilities ?: VideoAbilities()
    val theme = remember(studio.themes, look.ids, look.grade, setup, possible) {
        studio.themes.firstOrNull { it.isChosen(look.ids, look.grade, setup, possible) }
    }

    fun take(next: VideoSetup) {
        studio.change(mode, next)
        val after = possible.allowed(next.order)
        when {
            after.shape.cinema && !order.shape.cinema && heldUpright -> onMessage("Gambar bioskop melebar. Pegang HP mendatar agar memenuhi layar.")
            after.isFast && !order.isFast -> onMessage(VideoWords.rate(after.rate))
        }
    }

    fun choose(next: VideoTheme?) {
        val usual = if (mode == CameraMode.VIDEO_PRO) VideoSetup.PRO else VideoSetup()
        val wanted = if (next == null) {
            look.onOwn()
            usual.copy(order = usual.order.copy(size = setup.order.size, quality = setup.order.quality, codec = setup.order.codec), sound = setup.sound)
        } else {
            look.onTake(next.look, next.grade)
            setup.copy(order = next.order(setup.order, possible), angle = next.angle)
        }
        take(wanted)
        onPro(pro.copy(angle = wanted.angle, shutterNs = null))
    }

    val currentNotes by rememberUpdatedState {
        VideoNotes(look = RecipeExifMetadata.fromSpecs(look.camera, look.lens, look.film, look.strength, look.grade), order = order, theme = theme?.id)
    }

    fun begin(withSound: Boolean) = session.start(order, withSound, notes = { currentNotes() }) { onBroken ->
        val fast = controller.fastCapture
        if (!order.isFast || fast == null) {
            VideoRecorder(context, engine, order, heldUpright, turned, setup.sound, onBroken)
        } else {
            val now = StampTime.of(System.currentTimeMillis())
            val work = LabOrder(
                order = order.copy(sound = withSound),
                heldUpright = heldUpright,
                heldDegrees = turned,
                mirror = controller.isFrontCamera(),
                sound = setup.sound,
                dateStamp = stamped,
                day = now.day,
                minute = now.minute,
            )
            FastRecorder(context, fast, work, onBroken)
        }
    }

    val microphone = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) onMessage("Tanpa izin mikrofon, video direkam tanpa suara")
        begin(withSound = granted)
    }

    val picture = order.picture(heldUpright)
    val aspect = picture.width / picture.height.toFloat()
    return FilmRig(
        values = if (!mode.films) null else FilmValues(setup, order, possible, studio.themes, theme, heldUpright, session.stage, onSetup = ::take, onTheme = ::choose),
        camera = if (mode.films) FilmOrder(setup.order) else null,
        aspect = if (turned % 180 == 0) aspect else 1f / aspect,
        toggle = {
            when {
                busy -> session.stop()
                !order.hasSound || hasPermission(context, Manifest.permission.RECORD_AUDIO) -> begin(withSound = order.hasSound)
                else -> microphone.launch(Manifest.permission.RECORD_AUDIO)
            }
        },
    )
}

/** The plate for [session]. Only this part is drawn again for every step of the counter. */
@Composable
fun FilmCounter(session: FilmSession, film: FilmValues, modifier: Modifier = Modifier) {
    var free by remember { mutableStateOf<Long?>(null) }
    LaunchedEffect(session) {
        while (true) {
            free = withContext(Dispatchers.IO) { VideoStore.room() - VideoRecorder.LEAST_ROOM }
            delay(ROOM_PAUSE_MS)
        }
    }
    FilmPlate(
        stage = session.stage,
        length = session.length,
        level = session.level,
        room = free?.let { VideoWords.room(it, film.order.roomAMinute(film.heldUpright)) },
        speed = film.order.speed,
        modifier = modifier,
    )
}

/** While a video is recorded the screen does not turn. */
@Composable
private fun KeepStill(still: Boolean) {
    val activity = LocalContext.current as? Activity
    DisposableEffect(still) {
        if (still) activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LOCKED
        onDispose { if (still) activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED }
    }
}

/** Nor does it go dark, and that also helps a video that is still being worked on. */
@Composable
internal fun KeepAwake(awake: Boolean) {
    val view = LocalView.current
    DisposableEffect(awake) {
        view.keepScreenOn = awake
        onDispose { view.keepScreenOn = false }
    }
}

/** How far the phone is turned against its screen, in degrees. While [frozen] the answer stays as it is. */
@Composable
private fun rememberTurn(displayRotation: Int, awake: Boolean, frozen: Boolean): Int {
    val context = LocalContext.current
    var held by remember { mutableIntStateOf(FrameTransform.surfaceRotationToDegrees(displayRotation)) }
    var turned by remember { mutableIntStateOf(0) }
    DisposableEffect(awake) {
        val sensor = if (awake) HoldSensor(context, held) { held = it } else null
        sensor?.enable()
        onDispose { sensor?.disable() }
    }
    LaunchedEffect(held, displayRotation, awake, frozen) {
        if (frozen) return@LaunchedEffect
        val next = if (awake) Hold.against(held, displayRotation) else 0
        if (next != 0) {
            // A screen that may turn follows the phone by itself after a moment.
            val follows = Settings.System.getInt(context.contentResolver, Settings.System.ACCELEROMETER_ROTATION, 0) != 0
            delay(if (follows) SCREEN_TURNS_MS else CALM_MS)
        }
        turned = next
    }
    return turned
}

private const val ROOM_PAUSE_MS = 4_000L
private const val SCREEN_TURNS_MS = 1_200L
private const val CALM_MS = 350L
