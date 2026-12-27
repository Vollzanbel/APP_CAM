package com.retrocam.app.ui

import android.Manifest
import android.app.Activity
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.view.Surface
import android.view.View
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import com.retrocam.app.assistant.LiveReader
import com.retrocam.app.assistant.LiveReading
import com.retrocam.app.assistant.OwnThingStore
import com.retrocam.app.assistant.SharedRecognizer
import com.retrocam.app.assistant.Spot
import com.retrocam.app.camera.CameraController
import com.retrocam.app.camera.CaptureStage
import com.retrocam.app.camera.Exposure
import com.retrocam.app.camera.ExposureCompensationMath
import com.retrocam.app.camera.FilmOrder
import com.retrocam.app.camera.FlashSetting
import com.retrocam.app.camera.FrameRatio
import com.retrocam.app.camera.FrameTransform
import com.retrocam.app.camera.PhotoPlan
import com.retrocam.app.camera.PhotoResult
import com.retrocam.app.camera.PhotoSeries
import com.retrocam.app.camera.PhotoSource
import com.retrocam.app.camera.ProDial
import com.retrocam.app.camera.ProLimits
import com.retrocam.app.camera.ProMath
import com.retrocam.app.camera.ProMeter
import com.retrocam.app.camera.ProReading
import com.retrocam.app.camera.ProSettings
import com.retrocam.app.camera.SelfTimer
import com.retrocam.app.camera.TimerUse
import com.retrocam.app.effects.CaptureProcessor
import com.retrocam.app.effects.CubeLut
import com.retrocam.app.effects.EffectEngine
import com.retrocam.app.effects.PreviewAssist
import com.retrocam.app.effects.PreviewPerfSnapshot
import com.retrocam.app.effects.PreviewPerformanceController
import com.retrocam.app.effects.screenPicture
import com.retrocam.app.recipe.FinalRecipe
import com.retrocam.app.recipe.LookIds
import com.retrocam.app.recipe.ShootingSetup
import com.retrocam.app.settings.AppSettings
import com.retrocam.app.storage.GalleryRepository
import com.retrocam.app.storage.PhotoSaver
import com.retrocam.app.storage.RecipeExifMetadata
import com.retrocam.app.storage.uri
import com.retrocam.app.template.PagePick
import com.retrocam.app.template.PhotoTemplate
import com.retrocam.app.ui.film.FilmCounter
import com.retrocam.app.ui.film.FilmSession
import com.retrocam.app.ui.film.FilmStage
import com.retrocam.app.ui.film.FilmStudio
import com.retrocam.app.ui.film.RecordRow
import com.retrocam.app.ui.film.ShapeDrawer
import com.retrocam.app.ui.film.ThemeDrawer
import com.retrocam.app.ui.film.rememberFilmRig
import com.retrocam.app.ui.kit.Feel
import com.retrocam.app.ui.kit.LocalTouch
import com.retrocam.app.ui.kit.bodyPaint
import com.retrocam.app.ui.layout.LayoutBackHandler
import com.retrocam.app.ui.layout.LayoutDrawer
import com.retrocam.app.ui.layout.LayoutEditor
import com.retrocam.app.ui.layout.LayoutSession
import com.retrocam.app.ui.layout.LayoutShelf
import com.retrocam.app.ui.layout.LayoutWriting
import com.retrocam.app.ui.layout.LiveLayout
import com.retrocam.app.ui.layout.credit
import com.retrocam.app.ui.layout.layoutGridHeight
import com.retrocam.app.ui.layout.rememberLayoutPicker
import com.retrocam.app.ui.pro.DeskCamera
import com.retrocam.app.ui.pro.DeskPanel
import com.retrocam.app.ui.pro.DeskState
import com.retrocam.app.ui.pro.DeskTab
import com.retrocam.app.ui.pro.GradeBench
import com.retrocam.app.ui.pro.GradeShelf
import com.retrocam.app.ui.pro.HistogramRoom
import com.retrocam.app.ui.pro.LevelGauge
import com.retrocam.app.ui.pro.Magnifier
import com.retrocam.app.ui.pro.ProFinder
import com.retrocam.app.ui.pro.ViewAids
import com.retrocam.app.ui.pro.bandAt
import com.retrocam.app.ui.pro.pixels
import com.retrocam.app.video.VideoShape
import com.retrocam.app.video.VideoWords
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.ceil

/** Viewfinder focus frame: normalized position plus whether AE/AF is held. */
private data class FocusMark(val u: Float, val v: Float, val locked: Boolean, val id: Long)

/** The strength ring on the picture: away, there for a moment after a new look, or opened on purpose. */
private enum class EffectDialPlace { AWAY, BRIEFLY, KEPT }

@Composable
fun CameraScreen(
    lifecycleOwner: LifecycleOwner,
    look: LookChoice,
    /** What the chosen look comes down to; the engine draws this. */
    recipe: FinalRecipe,
    mode: CameraMode,
    onMode: (CameraMode) -> Unit,
    pro: ProSettings,
    onPro: (ProSettings) -> Unit,
    settings: AppSettings,
    onSettings: (AppSettings) -> Unit,
    /** How videos are recorded, and the recording that runs. */
    studio: FilmStudio,
    filming: FilmSession,
    /** Several exposures on the same film, while that is on. */
    exposures: DoubleExposure,
    /** The desks of the two professional modes, and what lies on both of them. */
    photoDesk: DeskState,
    filmDesk: DeskState,
    bench: GradeBench,
    shelf: GradeShelf,
    colourTables: (String) -> CubeLut?,
    onToggleDateStamp: () -> Unit,
    frameRatio: FrameRatio?,
    onFrameRatio: (FrameRatio?) -> Unit,
    /** All layouts for several photos, and the one that is being filled. */
    layouts: LayoutShelf,
    layoutSession: LayoutSession,
    /** False until the user has compared both photo results; the first photos then show both. */
    photoResultKnown: Boolean,
    onChoosePhotoResult: (PhotoResult) -> Unit,
    tipsSeen: Set<String>,
    onTipSeen: (FeatureTip) -> Unit,
    /** Emits once for every press of a volume key. */
    shutterKeys: Flow<Unit>,
    onOpenGallery: () -> Unit,
    onOpenSettings: () -> Unit,
    /** Gets what the camera sees without any look, or null when there is no picture yet. */
    onOpenAssistant: (Bitmap?) -> Unit,
    /** Settings that came along with a package from another screen, until the camera has them. */
    wantedSetup: ShootingSetup? = null,
    onSetupTaken: () -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val touch = LocalTouch.current
    val configuration = LocalConfiguration.current
    val displayRotation = rememberDisplayRotation()

    val requiredPermissions = remember {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            arrayOf(Manifest.permission.CAMERA, Manifest.permission.WRITE_EXTERNAL_STORAGE)
        } else {
            arrayOf(Manifest.permission.CAMERA)
        }
    }
    var hasCameraPermission by remember { mutableStateOf(hasPermission(context, Manifest.permission.CAMERA)) }
    var cameraError by remember { mutableStateOf<String?>(null) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var isCapturing by remember { mutableStateOf(false) }
    // Leaving this screen closes the camera, so navigation waits until the running photo is saved.
    var pendingNavigation by remember { mutableStateOf<(() -> Unit)?>(null) }
    var viewportSize by remember { mutableStateOf(IntSize(3, 4)) }
    var latestPhoto by remember { mutableStateOf<ImageBitmap?>(null) }
    var savedPhotoCount by remember { mutableIntStateOf(0) }
    var timer by rememberSaveable(stateSaver = TimerSaver) { mutableStateOf(SelfTimer.OFF) }
    var secondsLeft by remember { mutableIntStateOf(0) }
    // The photos the phone takes by itself; null while every photo needs its own press.
    var series by remember { mutableStateOf<PhotoSeries?>(null) }
    var exposureBounds by remember { mutableStateOf(ExposureCompensationMath.ExposureBounds.UNSUPPORTED) }
    var exposureEv by remember { mutableFloatStateOf(0f) }
    var previewPerf by remember { mutableStateOf(PreviewPerfSnapshot()) }
    var controls by remember { mutableStateOf(CameraController.ControlsState()) }
    var focusMark by remember { mutableStateOf<FocusMark?>(null) }

    // What the running photo is waiting for; null when no photo is being made.
    var captureStage by remember { mutableStateOf<CaptureStage?>(null) }
    var captureStartedAt by remember { mutableLongStateOf(0L) }
    // Both results of the last photo while the user decides which one stays.
    var photoChoice by remember { mutableStateOf<Map<PhotoSource, Uri>?>(null) }
    var choicePictures by remember { mutableStateOf<Map<PhotoSource, ImageBitmap?>>(emptyMap()) }
    // Text shown until the camera delivers its first picture.
    var cameraOpening by remember { mutableStateOf<String?>("Membuka kamera") }

    var dial by rememberSaveable { mutableStateOf(mode.firstDial) }
    // The modes the two kinds of panel belong to; each still shows while it makes room for the other.
    var simpleMode by rememberSaveable { mutableStateOf(if (mode.hasDesk) CameraMode.PHOTO else mode) }
    var deskMode by rememberSaveable { mutableStateOf(if (mode.hasDesk) mode else CameraMode.PRO) }
    val desk = if (deskMode == CameraMode.VIDEO_PRO) filmDesk else photoDesk
    var pickerTab by rememberSaveable { mutableStateOf<PickerTab?>(null) }
    var showRatio by rememberSaveable { mutableStateOf(false) }
    var showTimer by rememberSaveable { mutableStateOf(false) }
    var showLayouts by rememberSaveable { mutableStateOf(false) }
    var showThemes by rememberSaveable { mutableStateOf(false) }
    var effectDial by remember { mutableStateOf(EffectDialPlace.AWAY) }
    var effectHeld by remember { mutableStateOf(false) }

    var liveReading by remember { mutableStateOf<LiveReading?>(null) }
    var liveFailed by remember { mutableStateOf(false) }
    // What the user points at in the AI mode; null lets the assistant look at the whole picture.
    var liveSpot by remember { mutableStateOf<Spot?>(null) }
    // What the camera chose by itself, and what the light meter says once it no longer does.
    var proReading by remember { mutableStateOf(ProReading()) }
    var meterStops by remember { mutableStateOf<Float?>(null) }
    // How long the shutter stays open for the running photo; 0 for all photos that are over in a moment.
    var exposingNs by remember { mutableLongStateOf(0L) }

    // These two aids end with the professional modes; the others are kept in the settings.
    var falseColour by remember { mutableStateOf(false) }
    var magnifier by remember { mutableStateOf(Magnifier.OFF) }
    // The place touched last, in parts of the whole picture. The magnifier shows what lies around it.
    var lastSpot by remember { mutableStateOf(PictureMiddle) }
    var colourHintSeen by rememberSaveable { mutableStateOf(false) }
    val aids = ViewAids(
        histogram = settings.histogram,
        level = settings.level,
        zebra = settings.zebra,
        peaking = settings.peaking,
        grid = settings.gridKind.takeIf { settings.grid },
        falseColour = falseColour,
        magnifier = magnifier,
    )
    val assist = if (mode.hasDesk) aids.assist(manualFocus = pro.focus != null, centerX = lastSpot.x, centerY = lastSpot.y) else PreviewAssist.OFF
    // What the colour work starts from.
    val plainRecipe = remember(look.ids, look.strength, recipe.dateStampEnabled) { look.recipe(graded = false).copy(dateStampEnabled = recipe.dateStampEnabled) }
    val shownRecipe = if (desk.comparing) plainRecipe else recipe

    // A layout only takes part in its own mode; in the others it waits with its photos.
    val layout = layoutSession.bench
    val page = layout.page.takeIf { mode == CameraMode.TEMPLATE }
    val layoutProgress = layout.progress
    val layoutFull = page != null && layoutProgress.isComplete
    // Stays in the last place while the finished layout covers it, so the camera surface does not jump around.
    val liveSlot = layoutProgress.active ?: (layoutProgress.slotCount - 1).coerceAtLeast(0)
    // The desk of the layout lies over the camera.
    var arranging by rememberSaveable { mutableStateOf(false) }
    // The number of the words on the layout that are being written.
    var writing by rememberSaveable { mutableStateOf<Int?>(null) }
    // While the camera fills a place, the line about the equipment follows the rings.
    val layoutNotes = remember(look.ids, look.named.name, look.shelf.combos, layout.photos, layout.palette, layoutFull) {
        layout.notes(look.catalog, look.shelf.combos, live = if (layoutFull) null else look.credit())
    }
    val pickPhotos = rememberLayoutPicker(layoutSession, onPicked = { arranging = true })

    // In the other modes the film waits with what it has seen.
    val doubling = exposures.isOn && (mode == CameraMode.PHOTO || mode == CameraMode.PRO)
    val timerUse = when {
        mode.films -> TimerUse.VIDEO
        page != null -> TimerUse.LAYOUT
        doubling -> TimerUse.EXPOSURES
        else -> TimerUse.PHOTOS
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { results ->
        hasCameraPermission = results[Manifest.permission.CAMERA] == true || hasPermission(context, Manifest.permission.CAMERA)
    }
    LaunchedEffect(Unit) {
        if (requiredPermissions.any { !hasPermission(context, it) }) permissionLauncher.launch(requiredPermissions)
    }

    LaunchedEffect(statusMessage) {
        statusMessage?.let { text ->
            // Long enough to be read.
            delay((1500L + 45L * text.length).coerceIn(2500L, 6000L))
            statusMessage = null
        }
    }
    LaunchedEffect(focusMark) {
        val mark = focusMark
        if (mark != null && !mark.locked) {
            delay(1200)
            focusMark = null
        }
    }

    val currentlyCapturing by rememberUpdatedState(isCapturing)
    val effectEngine = remember(context) { EffectEngine(context, colourTables) }
    val captureProcessor = remember(context) { CaptureProcessor(context, colourTables) }
    val photoSaver = remember(context) { PhotoSaver(context) }
    val cameraController = remember(context) { CameraController(context) }
    val galleryRepository = remember(context) { GalleryRepository(context) }

    val isSaving = isCapturing || filming.stage == FilmStage.SAVING
    fun navigateWhenSaved(navigate: () -> Unit) {
        if (isSaving) {
            pendingNavigation = navigate
            statusMessage = if (isCapturing) "Menyimpan foto dulu..." else "Menyimpan video dulu..."
        } else if (filming.stage != FilmStage.READY) {
            statusMessage = "Hentikan rekaman dulu"
        } else {
            navigate()
        }
    }
    LaunchedEffect(isSaving) {
        if (!isSaving) {
            pendingNavigation?.let { navigate ->
                pendingNavigation = null
                navigate()
            }
        }
    }

    /** Ends the countdown, and with it the photos that would have followed. */
    fun stopTimer() {
        secondsLeft = 0
        series = null
    }

    /** Photos that were taken already move on to the new layout. */
    fun chooseLayout(choice: PhotoTemplate) {
        if (choice.id == layout.template?.id || isCapturing) return
        layout.choose(choice)
        focusMark = null
    }

    /** The camera fills this place next, or takes its photo again. */
    fun shootInto(place: Int) {
        val again = place in layout.progress.filled
        layout.aim(place)
        statusMessage = if (again) "Ambil ulang foto ${place + 1}. Tombol kembali untuk batal." else "Foto ${place + 1} diambil berikutnya"
    }

    /** A finger on the layout beside the picture of the camera. */
    fun touchLayout(pick: PagePick?) {
        when {
            isCapturing -> Unit
            // Nothing is left to photograph, so everything is about the desk.
            layoutFull -> {
                pick?.let(layoutSession.desk::pick)
                arranging = true
            }
            pick is PagePick.Photo -> shootInto(pick.slot)
            pick is PagePick.Words -> writing = pick.index
            pick == PagePick.Info -> {
                layoutSession.desk.pick(pick)
                arranging = true
            }
        }
    }

    fun applyPro(next: ProSettings) {
        onPro(next)
        cameraController.setProSettings(next)
    }

    fun changePro(next: ProSettings) {
        applyPro(next)
        // The opening of the shutter belongs to the way videos are recorded, so it is kept like the rest of that.
        if (mode.films) studio.change(mode, studio.setup(mode).copy(angle = next.angle))
    }

    /** Sets the camera to what a package suggests; every ring and key can change it again. */
    fun setUp(setup: ShootingSetup) {
        stopTimer()
        cameraController.setUp(FlashSetting.valueOf(setup.flash.name), setup.zoom)
        exposureEv = cameraController.setExposureCompensationEv(setup.light)
        timer = timer.copy(delay = setup.timer, photos = 1)
        if (setup.stamp != null && setup.stamp != recipe.dateStampEnabled) onToggleDateStamp()
        touch.feel(Feel.DONE)
        // Whether there is a flash is only known once the camera is open.
        val words = setup.words(mode.films).drop(if (controls.hasFlash || cameraOpening != null) 0 else 1)
        statusMessage = "Setelan terpasang: ${words.joinToString(", ").lowercase()}"
    }
    LaunchedEffect(wantedSetup) {
        wantedSetup?.let {
            setUp(it)
            onSetupTaken()
        }
    }

    val screenUpright = configuration.orientation == Configuration.ORIENTATION_PORTRAIT
    val film = rememberFilmRig(
        mode = mode,
        studio = studio,
        session = filming,
        engine = effectEngine,
        controller = cameraController,
        abilities = controls.film,
        look = look,
        stamped = recipe.dateStampEnabled,
        pro = pro,
        onPro = { changePro(it) },
        displayRotation = displayRotation,
        screenUpright = screenUpright,
        onMessage = { statusMessage = it },
    )

    fun changeAids(next: ViewAids) {
        falseColour = next.falseColour
        magnifier = next.magnifier
        val kept = settings.copy(
            histogram = next.histogram,
            level = next.level,
            zebra = next.zebra,
            peaking = next.peaking,
            grid = next.grid != null,
            gridKind = next.grid ?: settings.gridKind,
        )
        if (kept != settings) onSettings(kept)
    }

    /** While a photo or a video is being made the mode stays; the ring then turns back by itself. */
    fun changeMode(next: CameraMode) {
        if (next == mode || isCapturing || filming.stage != FilmStage.READY) return
        stopTimer()
        statusMessage = null
        effectDial = EffectDialPlace.AWAY
        if (mode.hasDesk || mode.films || next.films) applyPro(ProSettings(angle = if (next.films) studio.setup(next).angle else null))
        if (!next.hasDesk) {
            falseColour = false
            magnifier = Magnifier.OFF
        }
        touch.feel(Feel.SWITCH)
        dial = next.firstDial
        if (next.hasDesk) deskMode = next else simpleMode = next
        arranging = false
        layout.aim(null)
        onMode(next)
        if (next == CameraMode.TEMPLATE && layout.template == null) showLayouts = true
    }

    /** Puts several exposures onto the same film, or lets every photo stand alone again. */
    fun toggleExposures() {
        if (isCapturing) return
        stopTimer()
        if (doubling) {
            touch.feel(Feel.SWITCH)
            statusMessage = if (exposures.shots.isEmpty()) "Paparan ganda mati" else "Paparan ganda mati, foto di film dilepas"
            exposures.end()
        } else {
            if (mode != CameraMode.PHOTO && mode != CameraMode.PRO) changeMode(CameraMode.PHOTO) else touch.feel(Feel.SWITCH)
            if (!exposures.isOn) exposures.start()
            statusMessage = "Paparan ganda nyala. Ambil foto ${exposures.shots.size + 1} dari ${exposures.count}."
        }
    }

    fun undoExposure() {
        exposures.undo()
        touch.feel(Feel.SWITCH)
        statusMessage = "Foto terakhir dilepas dari film"
    }

    /** Holds the value that the camera has chosen right now, or gives it back to the camera. */
    fun toggleAutomatic(value: ProDial) {
        val next = pro.toggled(value, proReading, controls.proLimits)
        statusMessage = when {
            next == pro -> "Putar cincin untuk memilih"
            next.isAuto(value) -> "${value.label} kembali otomatis"
            else -> "${value.label} diatur sendiri. Sentuh lagi untuk otomatis."
        }
        if (next == pro) return
        touch.feel(Feel.SWITCH)
        changePro(next)
    }

    /** With ISO and time set by hand the light meter tells how far the photo is off; this follows it. */
    fun followMeter() {
        val stops = meterStops ?: return
        val next = ProMath.matched(pro, stops, controls.proLimits, rate = film.values?.order?.rate)
        statusMessage = if (next == pro) "Paparan sudah pas" else "Paparan disesuaikan dengan meter cahaya"
        if (next == pro) return
        touch.feel(Feel.SWITCH)
        changePro(next)
    }

    /** Second touch on a readout, or a touch on the name on the ring. */
    fun open(choice: Dial) {
        stopTimer()
        val list = choice.list
        val value = choice.pro
        val order = film.values?.order
        when {
            choice.shapesFile && filming.stage != FilmStage.READY -> statusMessage = "Terkunci selama merekam"
            choice == Dial.THEME -> showThemes = true
            choice == Dial.SIZE && order != null -> statusMessage = "${order.size.about}. ${VideoWords.weight(order, screenUpright)}"
            choice == Dial.RATE && order != null -> statusMessage = VideoWords.rate(order.rate)
            list != null -> pickerTab = list
            value != null -> toggleAutomatic(value)
            choice == Dial.TEMPLATE -> showLayouts = true
            choice == Dial.FILL -> if (!isCapturing) pickPhotos(null)
            choice == Dial.ARRANGE -> if (!isCapturing) arranging = true
            choice == Dial.EFFECT -> effectDial = if (effectDial == EffectDialPlace.AWAY) EffectDialPlace.KEPT else EffectDialPlace.AWAY
            choice == Dial.LIGHT && pro.fullyManual -> followMeter()
            choice == Dial.LIGHT -> statusMessage = "Ketuk cincinnya dua kali untuk kembali ke 0"
            choice == Dial.ZOOM -> statusMessage = "Ketuk cincinnya dua kali untuk kembali ke 1x"
        }
    }

    // The later handler wins, so an open drawer closes before anything else happens.
    BackHandler(enabled = mode != CameraMode.PHOTO) { changeMode(CameraMode.PHOTO) }
    BackHandler(enabled = filming.stage != FilmStage.READY) { statusMessage = "Tekan tombol merah untuk mengakhiri rekaman" }
    BackHandler(enabled = mode == CameraMode.AI && liveSpot != null) { liveSpot = null }
    BackHandler(enabled = doubling) { if (isCapturing || exposures.shots.isEmpty()) toggleExposures() else undoExposure() }
    BackHandler(enabled = magnifier != Magnifier.OFF) { magnifier = Magnifier.OFF }
    BackHandler(enabled = page != null && layoutProgress.aimed != null) {
        layout.aim(null)
        // Whoever wanted to take a photo of a full layout again came from the desk.
        if (layout.progress.isComplete) arranging = true
    }
    BackHandler(enabled = effectDial != EffectDialPlace.AWAY) { effectDial = EffectDialPlace.AWAY }
    BackHandler(enabled = secondsLeft > 0 || series != null) { stopTimer() }
    BackHandler(enabled = pickerTab != null || showRatio || showTimer || showLayouts || showThemes) {
        pickerTab = null
        showRatio = false
        showTimer = false
        showLayouts = false
        showThemes = false
    }
    if (arranging && page != null) LayoutBackHandler(layoutSession) { arranging = false }
    // Both photos are already in the gallery, so leaving the comparison keeps them.
    BackHandler(enabled = photoChoice != null) { photoChoice = null }

    val tip = when {
        !hasCameraPermission || cameraOpening != null -> null
        showLayouts -> FeatureTip.TEMPLATE
        pickerTab == PickerTab.COMBO -> FeatureTip.COMBO
        arranging && page != null -> FeatureTip.LAYOUT
        doubling -> FeatureTip.EXPOSURES
        mode == CameraMode.AI -> FeatureTip.SEEING
        mode == CameraMode.PRO -> FeatureTip.DESK
        mode == CameraMode.VIDEO -> FeatureTip.VIDEO
        mode == CameraMode.VIDEO_PRO -> FeatureTip.VIDEO_PRO
        else -> FeatureTip.RINGS
    }?.takeIf { it.name !in tipsSeen }
    BackHandler(enabled = tip != null) { tip?.let(onTipSeen) }

    LaunchedEffect(savedPhotoCount, filming.saved) {
        latestPhoto = withContext(Dispatchers.IO) {
            galleryRepository.entries(most = 1).getOrNull()?.firstOrNull()
                ?.let { galleryRepository.loadThumbnail(it.uri, LATEST_PHOTO_PX) }
                ?.asImageBitmap()
        }
    }

    LaunchedEffect(layoutSession.message, arranging) {
        // The desk shows it by itself.
        if (!arranging && mode == CameraMode.TEMPLATE) layoutSession.message?.let {
            statusMessage = it
            layoutSession.message = null
        }
    }
    LaunchedEffect(filming.message) {
        filming.message?.let {
            touch.feel(Feel.DONE)
            statusMessage = it
            filming.message = null
        }
    }
    // Nothing about the file can change while it is written, so the desk shows what still can.
    LaunchedEffect(filming.stage) {
        if (filming.stage.isRecording && (filmDesk.tab == DeskTab.FORMAT || filmDesk.tab == DeskTab.SOUND)) filmDesk.tab = DeskTab.CAMERA
    }
    LaunchedEffect(layoutSession.saved) {
        if (!layoutSession.saved) return@LaunchedEffect
        layoutSession.saved = false
        arranging = false
        savedPhotoCount++
        touch.feel(Feel.DONE)
        statusMessage = "Susunan foto tersimpan"
    }

    var appliedLook by remember { mutableStateOf<LookIds?>(null) }
    var applyingStyle by remember { mutableStateOf(false) }
    var newLook by remember { mutableStateOf(false) }
    val styleProgress = remember { Animatable(0f) }
    LaunchedEffect(effectEngine, shownRecipe) {
        // Quick steps through several styles are worked out once, for the style the user stops at.
        // Everything else, like the strength of the effect, follows the finger at once.
        if (appliedLook != null && appliedLook != look.ids) {
            applyingStyle = true
            styleProgress.snapTo(0f)
            styleProgress.animateTo(1f, tween(STYLE_CHANGE_MS, easing = LinearEasing))
            newLook = true
        }
        effectEngine.setRecipe(shownRecipe)
        appliedLook = look.ids
        applyingStyle = false
    }
    // How much of a new look is wanted is asked right away, but not behind an open list.
    LaunchedEffect(newLook, pickerTab) {
        if (newLook && pickerTab == null) {
            newLook = false
            if (settings.effectDial && effectDial == EffectDialPlace.AWAY) effectDial = EffectDialPlace.BRIEFLY
        }
    }
    LaunchedEffect(effectDial, effectHeld, look.strength) {
        if (effectDial == EffectDialPlace.BRIEFLY && !effectHeld) {
            delay(EFFECT_DIAL_MS)
            effectDial = EffectDialPlace.AWAY
        }
    }

    LaunchedEffect(effectEngine, assist) { effectEngine.setAssist(assist) }
    LaunchedEffect(effectEngine, doubling, exposures.shots, exposures.mix) {
        effectEngine.setEarlier(if (doubling) exposures.shots.map(Exposure::small) else emptyList(), exposures.mix)
    }
    LaunchedEffect(mode, desk.tab) {
        if (!mode.hasDesk) return@LaunchedEffect
        // The strength ring belongs to the page with the equipment.
        if (desk.tab != DeskTab.LOOK) effectDial = EffectDialPlace.AWAY
        if (desk.tab == DeskTab.MIXER && !colourHintSeen) {
            colourHintSeen = true
            statusMessage = "Ketuk gambar untuk memilih warna"
        }
    }
    val noControls = mode.hasDesk && cameraOpening == null && ProDial.entries.none { controls.proLimits.supports(it) }
    LaunchedEffect(noControls) {
        if (noControls) statusMessage = if (film.values?.order?.isFast == true) VideoWords.FAST_ALONE else "Kamera ini tidak memberi kendali ISO dan kecepatan. Warna tetap bisa diatur."
    }
    LaunchedEffect(controls.refused) {
        val order = film.values?.order
        if (order != null) controls.refused?.let { statusMessage = VideoWords.refused(it.size, it.rate, instead = order.rate) }
    }

    DisposableEffect(effectEngine) {
        effectEngine.onCameraShown = {
            cameraOpening = null
            cameraError = null
        }
        onDispose { effectEngine.onCameraShown = null }
    }
    // A camera that never delivers must not leave the screen covered for good.
    LaunchedEffect(cameraOpening, hasCameraPermission) {
        if (cameraOpening != null && hasCameraPermission) {
            delay(OPENING_LIMIT_MS)
            cameraOpening = null
        }
    }

    // A camera stops measuring as soon as ISO or time is set by hand. From then on the moving picture itself
    // tells how bright the photo gets, so the app looks at a small copy of it a few times a second. The same goes for a
    // video at a pace the camera cannot keep by itself.
    val metering = mode.hasDesk || mode.films && (pro.angle != null || controls.film?.needsOwnLight(film.values?.order?.rate ?: 0) == true)
    LaunchedEffect(cameraController, effectEngine, mode, metering) {
        proReading = ProReading()
        meterStops = null
        while (metering) {
            if (!currentlyCapturing && cameraOpening == null) {
                val brightness = effectEngine.screenPicture(FinalRecipe.NEUTRAL, METER_SHORT_SIDE, alone = true)?.let { picture ->
                    withContext(Dispatchers.Default) { ProMeter.brightness(picture.pixels(), picture.width, picture.height).also { picture.recycle() } }
                }
                if (brightness != null && !currentlyCapturing) {
                    meterStops = cameraController.followLight(brightness)
                    proReading = cameraController.proReading().calmed(proReading)
                }
            }
            delay(if (mode.films) FILM_METER_PAUSE_MS else METER_PAUSE_MS)
        }
    }
    // Some phones promise to take a colour temperature and then ignore it; the camera finds that out.
    LaunchedEffect(controls.proLimits, pro.kelvin) {
        if (pro.kelvin != null && controls.proLimits != ProLimits() && controls.proLimits.whitePoint == null) {
            changePro(pro.copy(kelvin = null))
            statusMessage = "HP ini tidak menerima angka Kelvin dari aplikasi. Warna cahaya kembali otomatis."
        }
    }

    /** Hands what the camera sees to the assistant, without the look that is on right now. */
    fun askAssistant() = navigateWhenSaved {
        scope.launch { onOpenAssistant(effectEngine.screenPicture(FinalRecipe.NEUTRAL)) }
    }

    // Reads the moving picture. The pause grows with the work, so a slow phone keeps a smooth preview.
    LaunchedEffect(effectEngine, mode) {
        liveReading = null
        liveFailed = false
        liveSpot = null
        if (mode != CameraMode.AI) return@LaunchedEffect
        val reader = SharedRecognizer.use(context) { LiveReader(OwnThingStore(context).refresh(it)) }
        liveFailed = reader == null
        while (reader != null) {
            val started = SystemClock.elapsedRealtime()
            if (!currentlyCapturing && cameraOpening == null) {
                val spot = liveSpot
                val picture = effectEngine.screenPicture(FinalRecipe.NEUTRAL, LIVE_SHORT_SIDE)
                if (picture != null) {
                    val reading = SharedRecognizer.use(context) { reader.read(it, picture, spot) }
                    picture.recycle()
                    liveFailed = reading == null
                    // The user may have pointed at something else in the meantime.
                    if (spot == liveSpot) liveReading = reading
                }
            }
            val pause = ((SystemClock.elapsedRealtime() - started) * 2).coerceIn(LIVE_PAUSE_MS, LIVE_LONGEST_PAUSE_MS)
            // A question is answered at once, not after the pause.
            withTimeoutOrNull(pause) {
                val before = liveSpot
                snapshotFlow { liveSpot }.first { it != before }
            }
        }
    }

    LaunchedEffect(effectEngine, hasCameraPermission, settings.showPerformance) {
        while (hasCameraPermission && settings.showPerformance) {
            delay(1000)
            previewPerf = effectEngine.getPreviewPerfSnapshot()
        }
    }

    DisposableEffect(cameraController, effectEngine) {
        // Values set by hand before a visit to another screen are still wanted.
        cameraController.setProSettings(pro)
        onDispose {
            cameraController.release()
            effectEngine.release()
        }
    }

    var cameraOpened by remember { mutableStateOf(false) }
    var openedFilm by remember { mutableStateOf<FilmOrder?>(null) }
    // Inside a layout the camera keeps one full frame: reopening it for every place would cost a second each.
    val sidewaysDisplay = displayRotation == Surface.ROTATION_90 || displayRotation == Surface.ROTATION_270
    val cameraShape = when {
        // For a video the camera always gives everything, and the picture is cut out of it.
        mode.films -> FilmFrame
        page == null -> viewportSize
        sidewaysDisplay -> IntSize(4, 3)
        else -> IntSize(3, 4)
    }
    LaunchedEffect(hasCameraPermission, displayRotation, cameraShape, film.camera) {
        if (hasCameraPermission && viewportSize.width > 0 && viewportSize.height > 0) {
            if (cameraOpened && film.camera != openedFilm) cameraOpening = if (film.camera == null) "Menyiapkan foto" else "Menyiapkan video"
            // The engine already crops to the new shape; several quick ratio steps reopen the camera once.
            if (cameraOpened) delay(REOPEN_DELAY_MS)
            cameraOpened = true
            openedFilm = film.camera
            // Rebinding drops any AE/AF lock held by the camera.
            focusMark = null
            cameraController.bindToEffectEngine(
                lifecycleOwner = lifecycleOwner,
                effectEngine = effectEngine,
                targetRotation = displayRotation,
                viewportWidth = cameraShape.width,
                viewportHeight = cameraShape.height,
                film = film.camera,
                onExposureStateChanged = { bounds, appliedEv ->
                    exposureBounds = bounds
                    exposureEv = appliedEv
                },
                onControlsStateChanged = { state -> controls = state },
                onError = {
                    cameraOpening = null
                    cameraError = it.localizedMessage ?: "Gagal membuka kamera"
                },
            )
        }
    }

    val recipeMetadata = { RecipeExifMetadata.fromSpecs(look.camera, look.lens, look.film, look.strength, look.grade) }

    fun startCapture() {
        isCapturing = true
        effectDial = EffectDialPlace.AWAY
        touch.feel(Feel.SHUTTER)
        captureStartedAt = SystemClock.elapsedRealtime()
        captureStage = CaptureStage.TAKING
        exposingNs = cameraController.longExposureNs ?: 0L
        cameraError = null
        // The photo gets the style already chosen, even when the preview is still changing to it.
        effectEngine.setRecipe(recipe)
    }

    /** Ends a photo; the note about it stays long enough to be read on a fast phone. */
    fun finishCapture(message: String?) {
        scope.launch {
            delay((MIN_CAPTURE_STATUS_MS - (SystemClock.elapsedRealtime() - captureStartedAt)).coerceAtLeast(0L))
            captureStage = null
            exposingNs = 0L
            isCapturing = false
            series = series?.next()
            if (series != null) {
                secondsLeft = PhotoSeries.wait(timer.pause, SystemClock.elapsedRealtime() - captureStartedAt)
            } else if (message != null) {
                statusMessage = message
            }
        }
    }

    // Turning the phone builds the screen anew, which would end what is still running.
    val holdsStill = exposingNs > 0L || series != null
    DisposableEffect(holdsStill) {
        val activity = context as? Activity
        if (holdsStill) activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LOCKED
        onDispose { if (holdsStill) activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED }
    }
    StayAwake(LocalView.current, series != null)
    val exposed = remember { Animatable(0f) }
    LaunchedEffect(captureStage) {
        exposed.snapTo(0f)
        if (captureStage == CaptureStage.EXPOSING) exposed.animateTo(1f, tween((exposingNs / 1_000_000L).toInt(), easing = LinearEasing))
    }

    /** The flash stays off while ISO or time is set by hand. During a video there is only the picture on the screen. */
    fun photoPlan(inTemplate: Boolean) = if (mode.films) PhotoPlan(setOf(PhotoSource.SCREEN)) else PhotoPlan.of(
        result = if (photoResultKnown) settings.photoResult else PhotoResult.ASK,
        flash = if (pro.manualExposure) FlashSetting.OFF else controls.flash,
        keepOriginal = settings.keepOriginal,
        inTemplate = inTemplate,
        longExposure = exposingNs > 0L,
        single = inTemplate || doubling || series != null,
    )

    fun captureFailed(t: Throwable) {
        series = null
        if (t is CameraController.ExposureStopped) {
            finishCapture(message = "Foto dibatalkan")
        } else {
            cameraError = t.localizedMessage ?: "Gagal menyimpan foto"
            finishCapture(message = null)
        }
    }

    fun takeLayoutPhoto(place: Int) {
        val metadata = recipeMetadata()
        cameraController.capture(
            effectEngine = effectEngine,
            captureProcessor = captureProcessor,
            plan = photoPlan(inTemplate = true),
            finish = { photo, _, shot -> layoutSession.keep(photo, metadata, shot) },
            onStage = { captureStage = it },
        ) { result ->
            result.fold(
                onSuccess = {
                    layoutSession.take(place, it.pictures.values.first())
                    if (layout.progress.isComplete) arranging = true
                },
                onFailure = { t ->
                    series = null
                    cameraError = t.localizedMessage ?: "Gagal mengambil foto"
                },
            )
            finishCapture(message = null)
        }
    }

    /** The film sees this photo and stays in the camera; only after the last one a picture is made of all of them. */
    fun takeExposure() {
        cameraController.expose(
            effectEngine = effectEngine,
            plan = photoPlan(inTemplate = false),
            saveOriginal = { jpeg, rotation -> photoSaver.saveOriginal(jpeg, rotation).getOrThrow() },
            onStage = { captureStage = it },
        ) { result ->
            result.fold(
                onSuccess = {
                    exposures.add(it)
                    val next = "Sekarang foto ${exposures.shots.size + 1} dari ${exposures.count}."
                    finishCapture(message = if (it.originalFailed) "Foto asli gagal disimpan. $next" else next)
                },
                onFailure = ::captureFailed,
            )
        }
    }

    fun takePhoto() {
        if (isCapturing || layoutFull || photoChoice != null) return
        startCapture()
        if (page != null) {
            takeLayoutPhoto(liveSlot)
            return
        }
        if (doubling && !exposures.isLast) {
            takeExposure()
            return
        }
        val long = exposingNs > 0L
        val plan = photoPlan(inTemplate = false)
        val metadata = recipeMetadata()?.copy(exposures = exposures.count.takeIf { doubling })
        cameraController.capture(
            effectEngine = effectEngine,
            captureProcessor = captureProcessor,
            plan = plan,
            finish = { photo, _, shot -> photoSaver.saveJpeg(bitmap = photo, metadata = metadata, shot = shot).getOrThrow() },
            saveOriginal = { jpeg, rotation -> photoSaver.saveOriginal(jpeg, rotation).getOrThrow() },
            earlier = if (doubling) exposures.shots else emptyList(),
            mix = exposures.mix,
            onStage = { captureStage = it },
        ) { result ->
            result.fold(
                onSuccess = { captured ->
                    savedPhotoCount++
                    if (doubling) exposures.windOn()
                    if (captured.pictures.size > 1) photoChoice = captured.pictures
                    finishCapture(
                        message = when {
                            captured.originalFailed -> "Foto tersimpan, tetapi foto asli gagal disimpan"
                            captured.pictures.size > 1 -> null
                            doubling -> "Paparan ganda tersimpan"
                            series != null -> "${series?.total} foto tersimpan"
                            photoResultKnown && settings.photoResult != PhotoResult.CAMERA && PhotoSource.SCREEN !in plan.sources ->
                                if (long) "Foto tersimpan. Bukaan panjang memakai hasil kamera." else "Foto tersimpan. Lampu kilat memakai hasil kamera."
                            else -> "Foto tersimpan"
                        },
                    )
                },
                onFailure = ::captureFailed,
            )
        }
    }

    LaunchedEffect(photoChoice) {
        choicePictures = emptyMap()
        for ((source, uri) in photoChoice.orEmpty()) {
            val picture = withContext(Dispatchers.IO) { galleryRepository.loadPreviewBitmap(uri, CHOICE_MAX_EDGE_PX) }
            choicePictures = choicePictures + (source to picture?.asImageBitmap())
        }
    }

    fun keepOnly(source: PhotoSource) {
        val rejected = photoChoice.orEmpty().filterKeys { it != source }.values
        photoChoice = null
        scope.launch {
            val deleted = withContext(Dispatchers.IO) {
                rejected.map { galleryRepository.delete(it) }.all { it == GalleryRepository.Deletion.Done }
            }
            savedPhotoCount++
            statusMessage = if (deleted) "Foto tersimpan" else "Kedua hasil masih ada di galeri"
        }
    }

    /** Chooses the family of colours that lies at [spot], seen without the colour work. */
    fun pickColour(spot: Offset) {
        scope.launch {
            val picture = effectEngine.screenPicture(plainRecipe, PICK_SHORT_SIDE) ?: return@launch
            val band = withContext(Dispatchers.Default) { picture.bandAt(spot.x, spot.y).also { picture.recycle() } }
            touch.feel(if (band == null) Feel.STOP else Feel.LAND)
            if (band != null) desk.band = band else statusMessage = "Bagian ini hampir tanpa warna"
        }
    }

    /** A finger on the picture; [u] and [v] are parts of what is on screen right now. */
    fun touchPicture(u: Float, v: Float, held: Boolean) {
        // A tap beside the strength ring only puts it away.
        if (effectDial != EffectDialPlace.AWAY) {
            effectDial = EffectDialPlace.AWAY
            return
        }
        val (left, top, width, height) = assist.part()
        val spot = Offset(left + u * width, top + v * height)
        if (mode.hasDesk && desk.tab == DeskTab.MIXER && !held) {
            pickColour(spot)
            return
        }
        lastSpot = spot
        if (mode == CameraMode.AI && !held) {
            // The frame of the thing itself shows where the camera looks, so no focus frame is needed.
            touch.feel(Feel.PRESS)
            liveSpot = if (liveSpot != null && liveReading?.spot?.main?.part?.contains(u, v) == true) null else Spot(u, v)
            cameraController.focusAt(spot.x, spot.y, false)
            return
        }
        if (pro.focus != null) {
            if (magnifier == Magnifier.OFF) statusMessage = "Fokus sedang diatur sendiri di mode Pro"
            return
        }
        if (cameraController.focusAt(spot.x, spot.y, held)) {
            touch.feel(if (held) Feel.LAND else Feel.PRESS)
            focusMark = FocusMark(spot.x, spot.y, held, System.nanoTime())
        } else {
            focusMark = null
            statusMessage = "Kamera ini tidak mendukung fokus sentuh"
        }
    }
    val currentTouchPicture by rememberUpdatedState { u: Float, v: Float, held: Boolean -> touchPicture(u, v, held) }

    val currentRelease by rememberUpdatedState { if (mode.films) film.toggle() else takePhoto() }
    LaunchedEffect(secondsLeft) {
        if (secondsLeft > 0) {
            // Between two photos far apart only the end is worth a click.
            if ((series?.number ?: 1) == 1 || secondsLeft <= LAST_SECONDS) touch.feel(Feel.NOTCH)
            delay(1000)
            secondsLeft--
            if (secondsLeft == 0) currentRelease()
        }
    }

    fun pressShutter() {
        when {
            captureStage == CaptureStage.EXPOSING -> {
                series = null
                cameraController.stopExposure()
            }
            // Whatever lies over the picture, a recording can always be ended.
            filming.stage != FilmStage.READY -> {
                touch.feel(Feel.SHUTTER)
                film.toggle()
            }
            (arranging && page != null) || writing != null || photoChoice != null || tip != null -> Unit
            secondsLeft > 0 || series != null -> {
                val taken = (series?.number ?: 1) - (if (isCapturing) 0 else 1)
                stopTimer()
                if (taken > 0) statusMessage = "Berhenti setelah $taken foto"
            }
            layoutFull -> arranging = true
            cameraOpening != null -> statusMessage = STILL_OPENING
            mode == CameraMode.AI -> askAssistant()
            mode == CameraMode.TEMPLATE && page == null -> showLayouts = true
            isCapturing -> Unit
            else -> {
                effectDial = EffectDialPlace.AWAY
                series = PhotoSeries.of(timer.more(timerUse, emptyPlaces = layoutProgress.slotCount - layoutProgress.filled.size))
                if (timer.delay > 0) {
                    secondsLeft = timer.delay
                } else if (mode.films) {
                    touch.feel(Feel.SHUTTER)
                    film.toggle()
                } else {
                    takePhoto()
                }
            }
        }
    }

    val currentPressShutter by rememberUpdatedState { pressShutter() }
    LaunchedEffect(shutterKeys) {
        shutterKeys.collect { if (hasCameraPermission) currentPressShutter() }
    }

    // The camera closes in the background, so a running timer must not fire there, and a video ends there.
    DisposableEffect(lifecycleOwner, filming) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                stopTimer()
                cameraController.stopExposure()
                filming.stop()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    if (!hasCameraPermission) {
        CameraPermissionPrompt(onRequest = { permissionLauncher.launch(requiredPermissions) })
        return
    }

    val landscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val size = if (configuration.screenHeightDp < (if (landscape) 380 else 740)) PanelSize.COMPACT else PanelSize.NORMAL
    val values = CameraValues(
        zoom = controls.zoomRatio,
        zoomBounds = controls.zoomBounds,
        onZoom = cameraController::setZoomRatio,
        ev = exposureEv,
        evBounds = exposureBounds,
        onEv = { exposureEv = cameraController.setExposureCompensationEv(it) },
        limits = controls.proLimits,
        pro = pro,
        reading = proReading,
        stops = meterStops,
        onPro = { changePro(it) },
        // The ring stays within one kind of layout; the list shows all of them.
        templates = remember(layouts.templates, layout.template) {
            (layout.template ?: layouts.templates.firstOrNull())?.let { here -> layouts.around(here) { it.group == here.group } }.orEmpty()
        },
        template = page?.let { layout.template }?.let(layouts::current),
        onTemplate = { chooseLayout(it) },
        film = film.values,
    )

    Box(modifier = Modifier.fillMaxSize().bodyPaint().systemBarsPadding().displayCutoutPadding()) {
        CameraLayout(
            landscape = landscape,
            size = size,
            menu = {
                CameraQuickActions(
                    hasFlash = controls.hasFlash,
                    flash = controls.flash,
                    timer = timer.badge(timerUse, places = layoutProgress.slotCount),
                    customRatio = film.values?.let { it.order.shape != VideoShape.WIDE } ?: (frameRatio != null && page == null),
                    comboActive = film.values?.let { it.theme != null } ?: !look.named.byHand,
                    gridEnabled = settings.grid,
                    dateStampEnabled = recipe.dateStampEnabled,
                    onCycleFlash = {
                        statusMessage = if (mode.films) {
                            if (controls.flash == FlashSetting.TORCH) "Lampu mati" else "Lampu nyala"
                        } else if (pro.manualExposure && controls.flash.next().needsAutoExposure) {
                            "Lampu kilat mati selama ISO atau kecepatan diatur sendiri"
                        } else {
                            controls.flash.next().label
                        }
                        cameraController.cycleFlash()
                    },
                    onOpenTimer = {
                        if (secondsLeft > 0 || series != null) stopTimer() else if (filming.stage != FilmStage.READY) statusMessage = "Terkunci selama merekam" else showTimer = true
                    },
                    onOpenRatio = {
                        stopTimer()
                        if (filming.stage != FilmStage.READY) statusMessage = "Terkunci selama merekam" else if (page == null) showRatio = true else statusMessage = "Rasio mengikuti susunan foto. Bentuk gambarnya ada di Atur, halaman Susunan."
                    },
                    onOpenCombos = { open(if (mode.films) Dial.THEME else Dial.COMBO) },
                    onToggleGrid = { onSettings(settings.copy(grid = !settings.grid)) },
                    onToggleDateStamp = {
                        statusMessage = if (recipe.dateStampEnabled) "Cap tanggal mati" else "Cap tanggal nyala"
                        onToggleDateStamp()
                    },
                    onOpenSettings = { navigateWhenSaved(onOpenSettings) },
                    vertical = landscape,
                    films = mode.films,
                    exposures = if (mode.films) null else if (doubling) exposures.count else 0,
                    onToggleExposures = { toggleExposures() },
                )
            },
            viewfinder = {
                val landscapeDisplay = landscape || sidewaysDisplay
                val viewfinderAspect = page?.aspect
                    ?: film.aspect.takeIf { mode.films }
                    ?: frameRatio?.displayAspect(landscapeDisplay)
                    ?: FrameTransform.resolveDisplayAspectRatio(aspectRatio = recipe.aspectRatio, isLandscapeDisplay = landscapeDisplay)
                Box(modifier = Modifier.aspectRatio(viewfinderAspect, matchHeightConstraintsFirst = true)) {
                    // The camera picture fills the frame, or only the place of the next photo.
                    val liveArea = Modifier.fillMaxSize().slotBounds(page, liveSlot)
                    PreviewSurface(
                        effectEngine = effectEngine,
                        modifier = liveArea.onSizeChanged { if (it.width > 0 && it.height > 0) viewportSize = it },
                    )

                    if (page != null) LiveLayout(layout, layoutNotes, onTap = { touchLayout(it) }, modifier = Modifier.fillMaxSize())

                    if (settings.grid && !layoutFull) GridOverlay(modifier = liveArea, kind = settings.gridKind)

                    if (!layoutFull) Box(
                        modifier = liveArea
                            .pointerInput(cameraController) {
                                detectTransformGestures { _, _, zoom, _ -> if (zoom != 1f) cameraController.zoomBy(zoom) }
                            }
                            .pointerInput(cameraController) {
                                detectTapGestures(
                                    onLongPress = { currentTouchPicture(it.x / this.size.width, it.y / this.size.height, true) },
                                    onTap = { currentTouchPicture(it.x / this.size.width, it.y / this.size.height, false) },
                                )
                            },
                    )

                    focusMark?.let { mark ->
                        val (left, top, width, height) = assist.part()
                        val u = (mark.u - left) / width
                        val v = (mark.v - top) / height
                        if (u in 0f..1f && v in 0f..1f) FocusFrame(u = u, v = v, locked = mark.locked, modifier = liveArea)
                    }

                    val effectShown = effectDial != EffectDialPlace.AWAY && secondsLeft == 0 && !isCapturing && cameraOpening == null
                    val undisturbed = !effectShown && secondsLeft == 0 && cameraOpening == null && !layoutFull
                    if (settings.level && undisturbed) {
                        LevelGauge(displayDegrees = displayRotation * 90, owner = lifecycleOwner, modifier = liveArea)
                    }
                    if (mode.hasDesk && cameraOpening == null) {
                        val room = if (mode.films) CounterRoom else if (doubling) PlateRoom else 0.dp
                        ProFinder(effectEngine, desk, bench, plate = settings.histogram, pads = undisturbed, meter = meterStops, modifier = liveArea.padding(bottom = room))
                    }
                    film.values?.takeIf { cameraOpening == null && secondsLeft == 0 }?.let {
                        FilmCounter(filming, it, Modifier.align(Alignment.BottomCenter).padding(bottom = 10.dp))
                    }
                    if (doubling && cameraOpening == null && secondsLeft == 0) {
                        ExposurePlate(
                            taken = exposures.shots.size,
                            count = exposures.count,
                            mix = exposures.mix,
                            onCount = exposures::nextCount,
                            onMix = {
                                exposures.nextMix()
                                statusMessage = exposures.mix.about
                            },
                            onUndo = { undoExposure() },
                            onClose = { toggleExposures() },
                            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 10.dp),
                            enabled = !isCapturing,
                        )
                    }
                    if (mode == CameraMode.AI && !effectShown) AiFinder(reading = liveReading, failed = liveFailed, asking = liveSpot != null && liveReading?.spot == null, modifier = Modifier.fillMaxSize())
                    AnimatedVisibility(visible = effectShown, enter = fadeIn(tween(140)), exit = fadeOut(tween(300))) {
                        EffectDial(strength = look.strength, onStrength = look.onStrength, onHeld = { effectHeld = it })
                    }

                    cameraOpening?.takeIf { !layoutFull }?.let { CameraOpening(text = it, modifier = liveArea) }
                    if (page == null) FinderCornersMask(Modifier.fillMaxSize())

                    // Between two photos far apart the picture stays free until the last seconds.
                    val waiting = series?.takeIf { it.number > 1 && secondsLeft > LAST_SECONDS }
                    if (secondsLeft > 0 && waiting == null) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .pointerInput(Unit) { detectTapGestures { stopTimer() } },
                            contentAlignment = Alignment.Center,
                        ) { CountdownNumber(seconds = secondsLeft) }
                    }

                    Column(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(12.dp)
                            .padding(top = if (mode.hasDesk && settings.histogram) HistogramRoom else 0.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        if (focusMark?.locked == true) {
                            ViewfinderChip(text = "Fokus & cahaya terkunci", active = true, icon = AppIcon.LOCK)
                        }
                        if (settings.showPerformance) {
                            PreviewPerformanceController.formatCompactBadge(previewPerf)?.let {
                                ViewfinderChip(text = it, active = previewPerf.isDowngraded)
                            }
                        }
                        cameraError?.let { ViewfinderMessage(text = it, isError = true) }
                        val stage = captureStage
                        when {
                            stage == CaptureStage.EXPOSING -> {
                                val secondsToGo = ceil((1f - exposed.value) * exposingNs / 1e9f).toInt()
                                ViewfinderStatus(
                                    icon = AppIcon.TIMER,
                                    text = if (exposingNs >= COUNTED_NS) "${stage.label}. $secondsToGo detik lagi" else stage.label,
                                    progress = exposed.value,
                                )
                            }
                            stage != null -> ViewfinderStatus(icon = AppIcon.LENS, text = series?.let { "Foto ${it.number} dari ${it.total}" } ?: stage.label)
                            waiting != null -> ViewfinderStatus(
                                icon = AppIcon.TIMER,
                                text = "Foto ${waiting.number} dari ${waiting.total}, $secondsLeft detik lagi",
                                progress = 1f - secondsLeft.toFloat() / timer.pause,
                            )
                            applyingStyle -> ViewfinderStatus(icon = AppIcon.COMBO, text = "Menerapkan gaya", progress = styleProgress.value)
                            else -> {
                                filming.developing?.let { ViewfinderStatus(icon = AppIcon.LENS, text = VideoWords.developing(it.part, it.waiting), progress = it.part) }
                                statusMessage?.let { ViewfinderMessage(text = it, isError = false) }
                            }
                        }
                    }
                }
            },
            panel = {
                Column {
                    Crossfade(targetState = mode.hasDesk, animationSpec = tween(180), label = "panel") { professional ->
                        if (professional) {
                            DeskPanel(
                                desk = desk,
                                bench = bench,
                                shelf = shelf,
                                look = look,
                                onOpen = { open(it) },
                                onHint = { statusMessage = it },
                                camera = DeskCamera(values, aids, onAids = { changeAids(it) }),
                                size = size,
                            )
                        } else {
                            val shownDial = when {
                                !dial.fits(simpleMode) -> simpleMode.firstDial
                                dial.shapesFile && filming.stage != FilmStage.READY -> Dial.ZOOM
                                else -> dial
                            }
                            ControlPanel(
                                upper = equipmentReadouts(look),
                                lower = valueReadouts(simpleMode, look, values),
                                dial = shownDial,
                                onDial = { dial = it },
                                onOpen = { open(it) },
                                ring = { DialRing(dial = shownDial, look = look, camera = values, onOpen = { open(it) }, height = size.ring) },
                                size = size,
                            )
                        }
                    }
                    ModeRing(mode = mode, onMode = { changeMode(it) }, height = size.modes)
                }
            },
            shutter = {
                val flip = flip@{
                    if (isCapturing || cameraOpening != null || filming.stage != FilmStage.READY) return@flip
                    cameraError = null
                    focusMark = null
                    proReading = ProReading()
                    meterStops = null
                    magnifier = Magnifier.OFF
                    lastSpot = PictureMiddle
                    cameraOpening = "Mengganti kamera"
                    cameraController.toggleLensFacing(
                        onError = {
                            cameraOpening = null
                            cameraError = it.localizedMessage ?: "Gagal ganti kamera"
                        },
                    )
                    // Every camera has its own limits, so the manual values start over.
                    applyPro(ProSettings(angle = if (mode.films) studio.setup(mode).angle else null))
                }
                if (mode.films) RecordRow(
                    latest = latestPhoto,
                    stage = filming.stage,
                    countingDown = secondsLeft > 0,
                    onOpenGallery = { navigateWhenSaved(onOpenGallery) },
                    onShutter = { pressShutter() },
                    onPause = {
                        touch.feel(Feel.SWITCH)
                        filming.togglePause()
                    },
                    onPhoto = { takePhoto() },
                    onFlipCamera = flip,
                    size = size.shutter,
                ) else ShutterRow(
                    latestPhoto = latestPhoto,
                    isCapturing = isCapturing,
                    stops = when {
                        captureStage == CaptureStage.EXPOSING -> "Hentikan bukaan rana"
                        series != null -> "Hentikan foto beruntun"
                        secondsLeft > 0 -> "Batalkan timer"
                        else -> null
                    },
                    mode = when {
                        layoutFull -> ShutterMode.ARRANGE
                        mode == CameraMode.AI -> ShutterMode.AI
                        mode == CameraMode.PRO -> ShutterMode.PRO
                        else -> ShutterMode.PHOTO
                    },
                    progress = when {
                        page != null && !layoutFull -> "${liveSlot + 1}/${layoutProgress.slotCount}"
                        doubling -> "${exposures.shots.size + 1}/${exposures.count}"
                        else -> null
                    },
                    size = size.shutter,
                    onOpenGallery = { navigateWhenSaved(onOpenGallery) },
                    onShutter = { pressShutter() },
                    onFlipCamera = flip,
                )
            },
        )

        film.values?.let { values ->
            ShapeDrawer(visible = showRatio, film = values, onDismiss = { showRatio = false }, side = landscape)
            ThemeDrawer(
                visible = showThemes,
                themes = studio.themes,
                chosen = values.theme,
                catalog = look.catalog,
                onChoose = { values.onTheme(it) },
                onDismiss = { showThemes = false },
                side = landscape,
            )
        }
        RatioDrawer(
            visible = showRatio && !mode.films,
            chosen = frameRatio,
            cameraRatio = FrameRatio.ofRecipe(recipe.aspectRatio),
            onChoose = onFrameRatio,
            onDismiss = { showRatio = false },
            side = landscape,
        )
        TimerDrawer(visible = showTimer, timer = timer, use = timerUse, onChange = { timer = it }, onDismiss = { showTimer = false }, side = landscape)
        LayoutDrawer(
            visible = showLayouts,
            shelf = layouts,
            chosen = layout.template,
            photos = remember(layout.pictures) { layout.pictures.toSortedMap().values.toList() },
            onChoose = { choice ->
                chooseLayout(choice)
                if (mode != CameraMode.TEMPLATE) changeMode(CameraMode.TEMPLATE)
            },
            onFill = {
                showLayouts = false
                pickPhotos(null)
            },
            onDismiss = { showLayouts = false },
            side = landscape,
            gridHeight = layoutGridHeight(configuration.screenHeightDp),
        )
        PickerDrawer(tab = pickerTab, onTabChange = { pickerTab = it }, look = look, onDismiss = { pickerTab = null }, side = landscape, onSetUp = { setUp(it) })

        if (arranging && page != null) {
            LayoutEditor(
                bench = layout,
                desk = layoutSession.desk,
                notes = layoutNotes,
                shelf = layouts,
                busy = layoutSession.busy,
                message = layoutSession.message,
                onMessage = { layoutSession.message = it },
                onSave = { layoutSession.save(look.catalog, look.shelf.combos, layouts.memory) },
                onStartOver = {
                    layoutSession.startOver()
                    arranging = false
                },
                onPick = pickPhotos,
                onBack = { arranging = false },
                onShoot = { place ->
                    arranging = false
                    if (place != null) shootInto(place)
                },
                onKeep = layoutSession::saveSingle,
                landscape = landscape,
                size = size,
                gridHeight = layoutGridHeight(configuration.screenHeightDp),
            )
        }
        writing?.let { LayoutWriting(layout, layoutSession.desk, layoutNotes, layouts.memory.captions, it, onClose = { writing = null }) }

        if (photoChoice != null && !isCapturing) {
            PhotoChoice(
                pictures = choicePictures,
                firstTime = !photoResultKnown,
                onKeep = { source ->
                    keepOnly(source)
                    if (!photoResultKnown) onChoosePhotoResult(if (source == PhotoSource.CAMERA) PhotoResult.CAMERA else PhotoResult.SCREEN)
                },
                onKeepBoth = {
                    photoChoice = null
                    statusMessage = "Kedua foto tersimpan"
                    if (!photoResultKnown) onChoosePhotoResult(PhotoResult.ASK)
                },
            )
        }

        if (tip != null) FeatureTipCard(tip = tip, onDone = { onTipSeen(tip) })
    }
}

/** Nobody touches the phone while it takes photos by itself, and its screen would go dark in between. */
@Composable
private fun StayAwake(view: View, awake: Boolean) = DisposableEffect(view, awake) {
    if (awake) view.keepScreenOn = true
    onDispose { if (awake) view.keepScreenOn = false }
}

private val TimerSaver = listSaver<SelfTimer, Any>(
    save = { listOf(it.delay, it.photos, it.pause, it.fills) },
    restore = { SelfTimer(it[0] as Int, it[1] as Int, it[2] as Int, it[3] as Boolean) },
)

private val PictureMiddle = Offset(0.5f, 0.5f)
private const val STILL_OPENING = "Tunggu sebentar, kamera sedang dibuka"
private const val LATEST_PHOTO_PX = 200

/** The seconds that are counted over the picture, also between two photos of a series. */
private const val LAST_SECONDS = 3
private const val REOPEN_DELAY_MS = 300L
private const val STYLE_CHANGE_MS = 450
private const val EFFECT_DIAL_MS = 3_400L
private const val MIN_CAPTURE_STATUS_MS = 700L
private const val OPENING_LIMIT_MS = 6000L
private const val CHOICE_MAX_EDGE_PX = 4096

/** Enough to look at a small part of the picture as well, and quick to copy. */
private const val LIVE_SHORT_SIDE = 640
private const val PICK_SHORT_SIDE = 240

/** The light meter needs hardly any detail, but a look every moment. */
private const val METER_SHORT_SIDE = 48
private const val METER_PAUSE_MS = 220L

/** In a video every step of the light shows, so there have to be more of them. */
private const val FILM_METER_PAUSE_MS = 110L

/** The shape of all sessions for videos. */
private val FilmFrame = IntSize(16, 9)

/** Keeps the counter of a video free, or the plate about several exposures. */
private val CounterRoom = 44.dp
private val PlateRoom = 54.dp

/** From here on the seconds of an exposure are counted down. */
private const val COUNTED_NS = 2_000_000_000L
private const val LIVE_PAUSE_MS = 350L
private const val LIVE_LONGEST_PAUSE_MS = 4000L
