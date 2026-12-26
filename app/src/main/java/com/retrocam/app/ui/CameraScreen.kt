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
import com.retrocam.app.camera.ExposureCompensationMath
import com.retrocam.app.camera.FlashSetting
import com.retrocam.app.camera.FrameRatio
import com.retrocam.app.camera.FrameTransform
import com.retrocam.app.camera.PhotoPlan
import com.retrocam.app.camera.PhotoResult
import com.retrocam.app.camera.PhotoSource
import com.retrocam.app.camera.ProDial
import com.retrocam.app.camera.ProLimits
import com.retrocam.app.camera.ProMath
import com.retrocam.app.camera.ProMeter
import com.retrocam.app.camera.ProReading
import com.retrocam.app.camera.ProSettings
import com.retrocam.app.camera.SelfTimer
import com.retrocam.app.effects.CaptureProcessor
import com.retrocam.app.effects.CubeLut
import com.retrocam.app.effects.EffectEngine
import com.retrocam.app.effects.PreviewAssist
import com.retrocam.app.effects.PreviewPerfSnapshot
import com.retrocam.app.effects.PreviewPerformanceController
import com.retrocam.app.effects.screenPicture
import com.retrocam.app.recipe.FinalRecipe
import com.retrocam.app.recipe.LookIds
import com.retrocam.app.settings.AppSettings
import com.retrocam.app.storage.GalleryRepository
import com.retrocam.app.storage.PhotoSaver
import com.retrocam.app.storage.RecipeExifMetadata
import com.retrocam.app.template.PagePick
import com.retrocam.app.template.PhotoTemplate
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
    /** The desk of the Pro mode and what lies on it. */
    desk: DeskState,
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
    var timer by rememberSaveable { mutableStateOf(SelfTimer.OFF) }
    var secondsLeft by remember { mutableIntStateOf(0) }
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
    // The mode the simple panel belongs to; it still shows while it makes room for the desk.
    var simpleMode by rememberSaveable { mutableStateOf(if (mode == CameraMode.PRO) CameraMode.PHOTO else mode) }
    var pickerTab by rememberSaveable { mutableStateOf<PickerTab?>(null) }
    var showRatio by rememberSaveable { mutableStateOf(false) }
    var showLayouts by rememberSaveable { mutableStateOf(false) }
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

    // These two aids end with the Pro mode; the others are kept in the settings.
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
    val assist = if (mode == CameraMode.PRO) aids.assist(manualFocus = pro.focus != null, centerX = lastSpot.x, centerY = lastSpot.y) else PreviewAssist.OFF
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
    val layoutNotes = remember(look.ids, look.grade.isNeutral, layout.photos, layout.palette, layoutFull) {
        layout.notes(look.catalog, live = if (layoutFull) null else look.credit())
    }
    val pickPhotos = rememberLayoutPicker(layoutSession, onPicked = { arranging = true })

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

    fun navigateWhenSaved(navigate: () -> Unit) {
        if (isCapturing) {
            pendingNavigation = navigate
            statusMessage = "Menyimpan foto dulu..."
        } else {
            navigate()
        }
    }
    LaunchedEffect(isCapturing) {
        if (!isCapturing) {
            pendingNavigation?.let { navigate ->
                pendingNavigation = null
                navigate()
            }
        }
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

    fun changePro(next: ProSettings) {
        onPro(next)
        cameraController.setProSettings(next)
    }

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

    /** While a photo is being made the mode stays; the ring then turns back by itself. */
    fun changeMode(next: CameraMode) {
        if (next == mode || isCapturing) return
        secondsLeft = 0
        statusMessage = null
        effectDial = EffectDialPlace.AWAY
        if (mode == CameraMode.PRO) {
            changePro(ProSettings())
            falseColour = false
            magnifier = Magnifier.OFF
        }
        touch.feel(Feel.SWITCH)
        dial = next.firstDial
        if (next != CameraMode.PRO) simpleMode = next
        arranging = false
        layout.aim(null)
        onMode(next)
        if (next == CameraMode.TEMPLATE && layout.template == null) showLayouts = true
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
        val next = ProMath.matched(pro, stops, controls.proLimits)
        statusMessage = if (next == pro) "Paparan sudah pas" else "Paparan disesuaikan dengan meter cahaya"
        if (next == pro) return
        touch.feel(Feel.SWITCH)
        changePro(next)
    }

    /** Second touch on a readout, or a touch on the name on the ring. */
    fun open(choice: Dial) {
        secondsLeft = 0
        val list = choice.list
        val value = choice.pro
        when {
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
    BackHandler(enabled = mode == CameraMode.AI && liveSpot != null) { liveSpot = null }
    BackHandler(enabled = magnifier != Magnifier.OFF) { magnifier = Magnifier.OFF }
    BackHandler(enabled = page != null && layoutProgress.aimed != null) {
        layout.aim(null)
        // Whoever wanted to take a photo of a full layout again came from the desk.
        if (layout.progress.isComplete) arranging = true
    }
    BackHandler(enabled = effectDial != EffectDialPlace.AWAY) { effectDial = EffectDialPlace.AWAY }
    BackHandler(enabled = pickerTab != null || showRatio || showLayouts) {
        pickerTab = null
        showRatio = false
        showLayouts = false
    }
    if (arranging && page != null) LayoutBackHandler(layoutSession) { arranging = false }
    // Both photos are already in the gallery, so leaving the comparison keeps them.
    BackHandler(enabled = photoChoice != null) { photoChoice = null }

    val tip = when {
        !hasCameraPermission || cameraOpening != null -> null
        showLayouts -> FeatureTip.TEMPLATE
        arranging && page != null -> FeatureTip.LAYOUT
        mode == CameraMode.AI -> FeatureTip.SEEING
        mode == CameraMode.PRO -> FeatureTip.DESK
        else -> FeatureTip.RINGS
    }?.takeIf { it.name !in tipsSeen }
    BackHandler(enabled = tip != null) { tip?.let(onTipSeen) }

    LaunchedEffect(savedPhotoCount) {
        latestPhoto = withContext(Dispatchers.IO) {
            galleryRepository.loadPage(offset = 0, pageSize = 1, catalog = look.catalog).items.firstOrNull()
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
    LaunchedEffect(mode, desk.tab) {
        if (mode != CameraMode.PRO) return@LaunchedEffect
        // The strength ring belongs to the page with the equipment.
        if (desk.tab != DeskTab.LOOK) effectDial = EffectDialPlace.AWAY
        if (desk.tab == DeskTab.MIXER && !colourHintSeen) {
            colourHintSeen = true
            statusMessage = "Ketuk gambar untuk memilih warna"
        }
    }
    val noControls = mode == CameraMode.PRO && cameraOpening == null && ProDial.entries.none { controls.proLimits.supports(it) }
    LaunchedEffect(noControls) {
        if (noControls) statusMessage = "Kamera ini tidak memberi kendali ISO dan kecepatan. Warna tetap bisa diatur."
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
    // tells how bright the photo gets, so the app looks at a small copy of it a few times a second.
    LaunchedEffect(cameraController, effectEngine, mode) {
        proReading = ProReading()
        meterStops = null
        while (mode == CameraMode.PRO) {
            if (!currentlyCapturing && cameraOpening == null) {
                val brightness = effectEngine.screenPicture(FinalRecipe.NEUTRAL, METER_SHORT_SIDE)?.let { picture ->
                    withContext(Dispatchers.Default) { ProMeter.brightness(picture.pixels(), picture.width, picture.height).also { picture.recycle() } }
                }
                if (brightness != null && !currentlyCapturing) {
                    meterStops = cameraController.followLight(brightness)
                    proReading = cameraController.proReading().calmed(proReading)
                }
            }
            delay(METER_PAUSE_MS)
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
    // Inside a layout the camera keeps one full frame: reopening it for every place would cost a second each.
    val sidewaysDisplay = displayRotation == Surface.ROTATION_90 || displayRotation == Surface.ROTATION_270
    val cameraShape = when {
        page == null -> viewportSize
        sidewaysDisplay -> IntSize(4, 3)
        else -> IntSize(3, 4)
    }
    LaunchedEffect(hasCameraPermission, displayRotation, cameraShape) {
        if (hasCameraPermission && viewportSize.width > 0 && viewportSize.height > 0) {
            // The engine already crops to the new shape; several quick ratio steps reopen the camera once.
            if (cameraOpened) delay(REOPEN_DELAY_MS)
            cameraOpened = true
            // Rebinding drops any AE/AF lock held by the camera.
            focusMark = null
            cameraController.bindToEffectEngine(
                lifecycleOwner = lifecycleOwner,
                effectEngine = effectEngine,
                targetRotation = displayRotation,
                viewportWidth = cameraShape.width,
                viewportHeight = cameraShape.height,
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
            if (message != null) statusMessage = message
        }
    }

    // Turning the phone builds the screen anew, which would end an exposure that is still running.
    DisposableEffect(exposingNs > 0L) {
        val activity = context as? Activity
        if (exposingNs > 0L) activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LOCKED
        onDispose { if (exposingNs > 0L) activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED }
    }
    val exposed = remember { Animatable(0f) }
    LaunchedEffect(captureStage) {
        exposed.snapTo(0f)
        if (captureStage == CaptureStage.EXPOSING) exposed.animateTo(1f, tween((exposingNs / 1_000_000L).toInt(), easing = LinearEasing))
    }

    /** The flash stays off while ISO or time is set by hand. */
    fun photoPlan(inTemplate: Boolean) = PhotoPlan.of(
        result = if (photoResultKnown) settings.photoResult else PhotoResult.ASK,
        flash = if (pro.manualExposure) FlashSetting.OFF else controls.flash,
        keepOriginal = settings.keepOriginal,
        inTemplate = inTemplate,
        longExposure = exposingNs > 0L,
    )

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
                onFailure = { t -> cameraError = t.localizedMessage ?: "Gagal mengambil foto" },
            )
            finishCapture(message = null)
        }
    }

    fun takePhoto() {
        if (isCapturing || layoutFull || photoChoice != null) return
        startCapture()
        if (page != null) {
            takeLayoutPhoto(liveSlot)
            return
        }
        val long = exposingNs > 0L
        val plan = photoPlan(inTemplate = false)
        val metadata = recipeMetadata()
        cameraController.capture(
            effectEngine = effectEngine,
            captureProcessor = captureProcessor,
            plan = plan,
            finish = { photo, _, shot -> photoSaver.saveJpeg(bitmap = photo, metadata = metadata, shot = shot).getOrThrow() },
            saveOriginal = { jpeg, rotation -> photoSaver.saveOriginal(jpeg, rotation).getOrThrow() },
            onStage = { captureStage = it },
        ) { result ->
            result.fold(
                onSuccess = { captured ->
                    savedPhotoCount++
                    if (captured.pictures.size > 1) photoChoice = captured.pictures
                    finishCapture(
                        message = when {
                            captured.originalFailed -> "Foto tersimpan, tetapi foto asli gagal disimpan"
                            captured.pictures.size > 1 -> null
                            photoResultKnown && settings.photoResult != PhotoResult.CAMERA && PhotoSource.SCREEN !in plan.sources ->
                                if (long) "Foto tersimpan. Bukaan panjang memakai hasil kamera." else "Foto tersimpan. Lampu kilat memakai hasil kamera."
                            else -> "Foto tersimpan"
                        },
                    )
                },
                onFailure = { t ->
                    if (t is CameraController.ExposureStopped) {
                        finishCapture(message = "Foto dibatalkan")
                    } else {
                        cameraError = t.localizedMessage ?: "Gagal menyimpan foto"
                        finishCapture(message = null)
                    }
                },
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
        if (mode == CameraMode.PRO && desk.tab == DeskTab.MIXER && !held) {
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

    val currentTakePhoto by rememberUpdatedState { takePhoto() }
    LaunchedEffect(secondsLeft) {
        if (secondsLeft > 0) {
            touch.feel(Feel.NOTCH)
            delay(1000)
            secondsLeft--
            if (secondsLeft == 0) currentTakePhoto()
        }
    }

    fun pressShutter() {
        when {
            captureStage == CaptureStage.EXPOSING -> cameraController.stopExposure()
            (arranging && page != null) || writing != null || photoChoice != null || tip != null -> Unit
            secondsLeft > 0 -> secondsLeft = 0
            layoutFull -> arranging = true
            cameraOpening != null -> statusMessage = STILL_OPENING
            mode == CameraMode.AI -> askAssistant()
            mode == CameraMode.TEMPLATE && page == null -> showLayouts = true
            timer.seconds > 0 -> if (!isCapturing) {
                effectDial = EffectDialPlace.AWAY
                secondsLeft = timer.seconds
            }
            else -> takePhoto()
        }
    }

    val currentPressShutter by rememberUpdatedState { pressShutter() }
    LaunchedEffect(shutterKeys) {
        shutterKeys.collect { if (hasCameraPermission) currentPressShutter() }
    }

    // The camera closes in the background, so a running timer must not fire there.
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                secondsLeft = 0
                cameraController.stopExposure()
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
        templates = remember(layouts.templates, layout.template?.group) { layouts.templates.filter { it.group == (layout.template ?: layouts.templates.firstOrNull())?.group } },
        template = page?.let { layout.template },
        onTemplate = { chooseLayout(it) },
    )

    Box(modifier = Modifier.fillMaxSize().bodyPaint().systemBarsPadding().displayCutoutPadding()) {
        CameraLayout(
            landscape = landscape,
            size = size,
            menu = {
                CameraQuickActions(
                    hasFlash = controls.hasFlash,
                    flash = controls.flash,
                    timer = timer,
                    customRatio = frameRatio != null && page == null,
                    comboActive = look.combo != null,
                    gridEnabled = settings.grid,
                    dateStampEnabled = recipe.dateStampEnabled,
                    onCycleFlash = {
                        statusMessage = if (pro.manualExposure && controls.flash.next().needsAutoExposure) {
                            "Lampu kilat mati selama ISO atau kecepatan diatur sendiri"
                        } else {
                            controls.flash.next().label
                        }
                        cameraController.cycleFlash()
                    },
                    onCycleTimer = {
                        if (secondsLeft > 0) {
                            secondsLeft = 0
                        } else {
                            timer = timer.next()
                            statusMessage = timer.label
                        }
                    },
                    onOpenRatio = {
                        secondsLeft = 0
                        if (page == null) showRatio = true else statusMessage = "Rasio mengikuti susunan foto. Bentuk gambarnya ada di Atur, halaman Susunan."
                    },
                    onOpenCombos = { open(Dial.COMBO) },
                    onToggleGrid = { onSettings(settings.copy(grid = !settings.grid)) },
                    onToggleDateStamp = {
                        statusMessage = if (recipe.dateStampEnabled) "Cap tanggal mati" else "Cap tanggal nyala"
                        onToggleDateStamp()
                    },
                    onOpenSettings = { navigateWhenSaved(onOpenSettings) },
                    vertical = landscape,
                )
            },
            viewfinder = {
                val landscapeDisplay = landscape || sidewaysDisplay
                val viewfinderAspect = page?.aspect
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
                    if (mode == CameraMode.PRO && cameraOpening == null) {
                        ProFinder(effectEngine, desk, bench, plate = settings.histogram, pads = undisturbed, meter = meterStops, modifier = liveArea)
                    }
                    if (mode == CameraMode.AI && !effectShown) AiFinder(reading = liveReading, failed = liveFailed, asking = liveSpot != null && liveReading?.spot == null, modifier = Modifier.fillMaxSize())
                    AnimatedVisibility(visible = effectShown, enter = fadeIn(tween(140)), exit = fadeOut(tween(300))) {
                        EffectDial(strength = look.strength, onStrength = look.onStrength, onHeld = { effectHeld = it })
                    }

                    cameraOpening?.takeIf { !layoutFull }?.let { CameraOpening(text = it, modifier = liveArea) }
                    if (page == null) FinderCornersMask(Modifier.fillMaxSize())

                    if (secondsLeft > 0) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .pointerInput(Unit) { detectTapGestures { secondsLeft = 0 } },
                            contentAlignment = Alignment.Center,
                        ) { CountdownNumber(seconds = secondsLeft) }
                    }

                    Column(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(12.dp)
                            .padding(top = if (mode == CameraMode.PRO && settings.histogram) HistogramRoom else 0.dp),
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
                            stage != null -> ViewfinderStatus(icon = AppIcon.LENS, text = stage.label)
                            applyingStyle -> ViewfinderStatus(icon = AppIcon.COMBO, text = "Menerapkan gaya", progress = styleProgress.value)
                            else -> statusMessage?.let { ViewfinderMessage(text = it, isError = false) }
                        }
                    }
                }
            },
            panel = {
                Column {
                    Crossfade(targetState = mode == CameraMode.PRO, animationSpec = tween(180), label = "panel") { professional ->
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
                            val shownDial = if (dial.fits(simpleMode)) dial else simpleMode.firstDial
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
                ShutterRow(
                    latestPhoto = latestPhoto,
                    isCapturing = isCapturing,
                    countingDown = secondsLeft > 0,
                    mode = when {
                        layoutFull -> ShutterMode.ARRANGE
                        mode == CameraMode.AI -> ShutterMode.AI
                        mode == CameraMode.PRO -> ShutterMode.PRO
                        else -> ShutterMode.PHOTO
                    },
                    progress = if (page != null && !layoutFull) "${liveSlot + 1}/${layoutProgress.slotCount}" else null,
                    size = size.shutter,
                    stoppable = captureStage == CaptureStage.EXPOSING,
                    onOpenGallery = { navigateWhenSaved(onOpenGallery) },
                    onShutter = { pressShutter() },
                    onFlipCamera = flip@{
                        if (isCapturing || cameraOpening != null) return@flip
                        cameraError = null
                        focusMark = null
                        // Every camera has its own limits, so the manual values start over.
                        onPro(ProSettings())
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
                    },
                )
            },
        )

        RatioDrawer(
            visible = showRatio,
            chosen = frameRatio,
            cameraRatio = FrameRatio.ofRecipe(recipe.aspectRatio),
            onChoose = onFrameRatio,
            onDismiss = { showRatio = false },
            side = landscape,
        )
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
        PickerDrawer(tab = pickerTab, onTabChange = { pickerTab = it }, look = look, onDismiss = { pickerTab = null }, side = landscape)

        if (arranging && page != null) {
            LayoutEditor(
                bench = layout,
                desk = layoutSession.desk,
                notes = layoutNotes,
                shelf = layouts,
                busy = layoutSession.busy,
                message = layoutSession.message,
                onMessage = { layoutSession.message = it },
                onSave = { layoutSession.save(look.catalog, layouts.memory) },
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

private val PictureMiddle = Offset(0.5f, 0.5f)
private const val STILL_OPENING = "Tunggu sebentar, kamera sedang dibuka"
private const val LATEST_PHOTO_PX = 200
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

/** From here on the seconds of an exposure are counted down. */
private const val COUNTED_NS = 2_000_000_000L
private const val LIVE_PAUSE_MS = 350L
private const val LIVE_LONGEST_PAUSE_MS = 4000L
