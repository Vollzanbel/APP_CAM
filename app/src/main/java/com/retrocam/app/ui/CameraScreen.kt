package com.retrocam.app.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Surface
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Surface as ComposeSurface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import com.retrocam.app.camera.CameraController
import com.retrocam.app.camera.ExposureCompensationMath
import com.retrocam.app.camera.FrameRatio
import com.retrocam.app.camera.FrameTransform
import com.retrocam.app.camera.SelfTimer
import com.retrocam.app.effects.CaptureProcessor
import com.retrocam.app.effects.EffectEngine
import com.retrocam.app.effects.PreviewPerfSnapshot
import com.retrocam.app.effects.PreviewPerformanceController
import com.retrocam.app.recipe.CameraSpec
import com.retrocam.app.recipe.ComboSpec
import com.retrocam.app.recipe.FavoriteCategory
import com.retrocam.app.recipe.FavoriteIds
import com.retrocam.app.recipe.FilmSpec
import com.retrocam.app.recipe.FinalRecipe
import com.retrocam.app.recipe.LensSpec
import com.retrocam.app.recipe.RecipeCatalog
import com.retrocam.app.storage.BitmapScaler
import com.retrocam.app.storage.GalleryRepository
import com.retrocam.app.storage.PhotoSaver
import com.retrocam.app.storage.RecipeExifMetadata
import com.retrocam.app.template.PhotoTemplate
import com.retrocam.app.template.TemplateSession
import com.retrocam.app.template.TemplateSlot
import com.retrocam.app.ui.theme.RetroDarkBackground
import com.retrocam.app.ui.theme.RetroSurface
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Viewfinder focus frame: normalized position plus whether AE/AF is held. */
private data class FocusMark(val u: Float, val v: Float, val locked: Boolean, val id: Long)

@Composable
fun CameraScreen(
    lifecycleOwner: LifecycleOwner,
    catalog: RecipeCatalog,
    selectedCamera: CameraSpec?,
    selectedLens: LensSpec?,
    selectedFilm: FilmSpec?,
    activeRecipe: FinalRecipe,
    gridEnabled: Boolean,
    onToggleGrid: () -> Unit,
    onToggleDateStamp: () -> Unit,
    onSelectCamera: (CameraSpec) -> Unit,
    onSelectLens: (LensSpec) -> Unit,
    onSelectFilm: (FilmSpec) -> Unit,
    onSelectCombo: (ComboSpec) -> Unit,
    onOpenGallery: () -> Unit,
    onOpenSettings: () -> Unit,
    favoriteIds: FavoriteIds = FavoriteIds(),
    onToggleFavorite: (FavoriteCategory, String) -> Unit = { _, _ -> },
    showPerformance: Boolean = false,
    frameRatio: FrameRatio? = null,
    onChooseRatio: (FrameRatio?) -> Unit = {},
    templates: List<PhotoTemplate>,
    templateSession: TemplateSession,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val configuration = LocalConfiguration.current
    var displayRotation by remember { mutableIntStateOf(readDisplayRotation(context)) }

    DisposableEffect(context) {
        val displayManager = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
        val listener = object : DisplayManager.DisplayListener {
            override fun onDisplayAdded(displayId: Int) = Unit
            override fun onDisplayRemoved(displayId: Int) = Unit
            override fun onDisplayChanged(displayId: Int) {
                displayRotation = readDisplayRotation(context)
            }
        }
        displayManager?.registerDisplayListener(listener, Handler(Looper.getMainLooper()))
        onDispose {
            displayManager?.unregisterDisplayListener(listener)
        }
    }

    LaunchedEffect(configuration.orientation) {
        displayRotation = readDisplayRotation(context)
    }

    val requiredPermissions = remember {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            arrayOf(Manifest.permission.CAMERA, Manifest.permission.WRITE_EXTERNAL_STORAGE)
        } else {
            arrayOf(Manifest.permission.CAMERA)
        }
    }

    var hasCameraPermission by remember {
        mutableStateOf(hasPermission(context, Manifest.permission.CAMERA))
    }
    var cameraError by remember { mutableStateOf<String?>(null) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var isCapturing by remember { mutableStateOf(false) }
    // Leaving this screen closes the camera, so navigation waits until the running photo is saved.
    var pendingNavigation by remember { mutableStateOf<(() -> Unit)?>(null) }
    var viewportSize by remember { mutableStateOf(IntSize(3, 4)) }
    var pickerTab by rememberSaveable { mutableStateOf<PickerTab?>(null) }
    var showRatio by rememberSaveable { mutableStateOf(false) }
    var showTemplates by rememberSaveable { mutableStateOf(false) }
    var showExposure by rememberSaveable { mutableStateOf(false) }
    var latestPhoto by remember { mutableStateOf<ImageBitmap?>(null) }
    var savedPhotoCount by remember { mutableIntStateOf(0) }
    var timer by rememberSaveable { mutableStateOf(SelfTimer.OFF) }
    var secondsLeft by remember { mutableIntStateOf(0) }
    var exposureBounds by remember { mutableStateOf(ExposureCompensationMath.ExposureBounds.UNSUPPORTED) }
    var exposureEv by remember { mutableFloatStateOf(0f) }
    var previewPerf by remember { mutableStateOf(PreviewPerfSnapshot()) }
    var controls by remember { mutableStateOf(CameraController.ControlsState()) }
    var focusMark by remember { mutableStateOf<FocusMark?>(null) }

    val template = templateSession.template
    val templateProgress = templateSession.progress
    // Stays on the last slot while the result is shown, so the camera surface does not jump around.
    val liveSlot = templateProgress.active ?: (templateProgress.slotCount - 1).coerceAtLeast(0)
    val templateDone = template != null && templateProgress.isComplete
    var templatePicture by remember { mutableStateOf<ImageBitmap?>(null) }
    var templateFailed by remember { mutableStateOf(false) }
    // Runs once the user agrees to lose the photos already taken for the template.
    var confirmDiscard by remember { mutableStateOf<(() -> Unit)?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { results ->
        hasCameraPermission = results[Manifest.permission.CAMERA] == true ||
            hasPermission(context, Manifest.permission.CAMERA)
    }

    LaunchedEffect(Unit) {
        val missing = requiredPermissions.any { !hasPermission(context, it) }
        if (missing) {
            permissionLauncher.launch(requiredPermissions)
        }
    }

    LaunchedEffect(statusMessage) {
        if (statusMessage != null) {
            delay(2500)
            statusMessage = null
        }
    }

    fun discardTemplatePhotos(then: () -> Unit) {
        if (templateSession.photos.isEmpty()) then() else confirmDiscard = then
    }

    // The later handler wins, so an open sheet closes before anything else happens.
    BackHandler(enabled = templateDone) { discardTemplatePhotos { templateSession.clear() } }
    BackHandler(enabled = templateProgress.retake != null) { templateSession.cancelRetake() }
    BackHandler(enabled = pickerTab != null || showRatio || showTemplates) {
        pickerTab = null
        showRatio = false
        showTemplates = false
    }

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

    LaunchedEffect(focusMark) {
        val mark = focusMark
        if (mark != null && !mark.locked) {
            delay(1200)
            focusMark = null
        }
    }

    val currentlyCapturing by rememberUpdatedState(isCapturing)
    val effectEngine = remember(context) { EffectEngine(context) }
    val captureProcessor = remember(context) { CaptureProcessor(context) }
    val photoSaver = remember(context) { PhotoSaver(context) }
    val cameraController = remember(context) { CameraController(context) }
    val galleryRepository = remember(context) { GalleryRepository(context) }

    LaunchedEffect(savedPhotoCount) {
        latestPhoto = withContext(Dispatchers.IO) {
            galleryRepository.loadPage(offset = 0, pageSize = 1, catalog = catalog).items.firstOrNull()
                ?.let { galleryRepository.loadThumbnail(it.uri, LATEST_PHOTO_PX) }
                ?.asImageBitmap()
        }
    }

    LaunchedEffect(effectEngine, activeRecipe) {
        effectEngine.setRecipe(activeRecipe)
    }

    LaunchedEffect(effectEngine, hasCameraPermission, showPerformance) {
        if (!hasCameraPermission || !showPerformance) return@LaunchedEffect
        while (true) {
            delay(1000)
            previewPerf = effectEngine.getPreviewPerfSnapshot()
        }
    }

    DisposableEffect(cameraController, effectEngine) {
        onDispose {
            cameraController.release()
            effectEngine.release()
        }
    }

    var cameraOpened by remember { mutableStateOf(false) }
    // Inside a template the camera keeps one full frame: reopening it for every slot would cost a second each.
    val sidewaysDisplay = displayRotation == Surface.ROTATION_90 || displayRotation == Surface.ROTATION_270
    val cameraShape = when {
        template == null -> viewportSize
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
                onError = { cameraError = it.localizedMessage ?: "Gagal membuka kamera" },
            )
        }
    }

    val recipeMetadata = {
        RecipeExifMetadata.fromSpecs(camera = selectedCamera, lens = selectedLens, film = selectedFilm)
    }

    fun takeTemplatePhoto(slotIndex: Int, slot: TemplateSlot) {
        cameraController.capture(
            effectEngine = effectEngine,
            captureProcessor = captureProcessor,
            finish = { photo ->
                BitmapScaler.cropTo(
                    source = photo,
                    width = slot.width * TEMPLATE_OUTPUT_SCALE,
                    height = slot.height * TEMPLATE_OUTPUT_SCALE,
                ).asImageBitmap()
            },
        ) { result ->
            isCapturing = false
            result.fold(
                onSuccess = { templateSession.add(slotIndex, it) },
                onFailure = { t -> cameraError = t.localizedMessage ?: "Gagal mengambil foto" },
            )
        }
    }

    fun takePhoto() {
        if (isCapturing || templateDone) return
        isCapturing = true
        cameraError = null
        val slot = template?.slots?.getOrNull(liveSlot)
        if (slot != null) {
            takeTemplatePhoto(liveSlot, slot)
            return
        }
        cameraController.capturePhoto(
            effectEngine = effectEngine,
            captureProcessor = captureProcessor,
            photoSaver = photoSaver,
            metadata = recipeMetadata(),
        ) { result ->
            isCapturing = false
            result.fold(
                onSuccess = {
                    savedPhotoCount++
                    statusMessage = "Foto tersimpan"
                },
                onFailure = { t -> cameraError = t.localizedMessage ?: "Gagal menyimpan foto" },
            )
        }
    }

    val textMeasurer = rememberTextMeasurer(cacheSize = 0)
    LaunchedEffect(templateDone, template) {
        templatePicture = null
        templateFailed = false
        if (!templateDone || template == null) return@LaunchedEffect
        val photos = templateSession.photos.toMap()
        withContext(Dispatchers.Default) { runCatching { composeTemplate(template, photos, textMeasurer) } }
            .onSuccess { templatePicture = it }
            .onFailure { templateFailed = true }
    }

    fun saveTemplate(picture: ImageBitmap) {
        if (isCapturing) return
        isCapturing = true
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                photoSaver.saveJpeg(bitmap = picture.asAndroidBitmap(), metadata = recipeMetadata())
            }
            isCapturing = false
            result.fold(
                onSuccess = {
                    templateSession.clear()
                    savedPhotoCount++
                    statusMessage = "Susunan foto tersimpan"
                },
                onFailure = { t ->
                    Toast.makeText(context, t.localizedMessage ?: "Gagal menyimpan susunan", Toast.LENGTH_LONG).show()
                },
            )
        }
    }

    val currentTakePhoto by rememberUpdatedState { takePhoto() }
    LaunchedEffect(secondsLeft) {
        if (secondsLeft > 0) {
            delay(1000)
            secondsLeft--
            if (secondsLeft == 0) currentTakePhoto()
        }
    }

    // The camera closes in the background, so a running timer must not fire there.
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) secondsLeft = 0
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    ComposeSurface(
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .displayCutoutPadding(),
        color = RetroDarkBackground,
    ) {
        if (!hasCameraPermission) {
            CameraPermissionPrompt(onRequest = { permissionLauncher.launch(requiredPermissions) })
            return@ComposeSurface
        }

        val landscapeWindow = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        Box(modifier = Modifier.fillMaxSize()) {
            CameraLayout(
                landscape = landscapeWindow,
                quickActions = {
                    CameraQuickActions(
                        hasFlash = controls.hasFlash,
                        flash = controls.flash,
                        timer = timer,
                        customRatio = frameRatio != null && template == null,
                        templateActive = template != null,
                        gridEnabled = gridEnabled,
                        dateStampEnabled = activeRecipe.dateStampEnabled,
                        onCycleFlash = {
                            statusMessage = controls.flash.next().label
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
                            if (template == null) showRatio = true else statusMessage = "Rasio mengikuti susunan foto"
                        },
                        onOpenTemplates = {
                            secondsLeft = 0
                            showTemplates = true
                        },
                        onToggleGrid = onToggleGrid,
                        onToggleDateStamp = {
                            statusMessage = if (activeRecipe.dateStampEnabled) "Cap tanggal mati" else "Cap tanggal nyala"
                            onToggleDateStamp()
                        },
                        onOpenSettings = { navigateWhenSaved(onOpenSettings) },
                    )
                },
                viewfinder = {
                    val landscapeDisplay = landscapeWindow || sidewaysDisplay
                    val viewfinderAspect = template?.aspect
                        ?: frameRatio?.displayAspect(landscapeDisplay)
                        ?: FrameTransform.resolveDisplayAspectRatio(
                            aspectRatio = activeRecipe.aspectRatio,
                            isLandscapeDisplay = landscapeDisplay,
                        )
                    Box(
                        modifier = Modifier
                            .aspectRatio(viewfinderAspect, matchHeightConstraintsFirst = true),
                    ) {
                        // The camera picture fills the frame, or only the slot of the next photo.
                        val liveArea = Modifier
                            .fillMaxSize()
                            .slotBounds(template, liveSlot)
                        PreviewSurface(
                            effectEngine = effectEngine,
                            modifier = liveArea.onSizeChanged { size ->
                                if (size.width > 0 && size.height > 0) viewportSize = size
                            },
                        )

                        if (template != null) {
                            TemplateView(
                                template = template,
                                photos = templateSession.photos,
                                liveSlot = liveSlot,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .pointerInput(template) {
                                        detectTapGestures { at ->
                                            val slot = template.slotAt(at.x / size.width, at.y / size.height)
                                            if (slot != null && !currentlyCapturing && slot in templateSession.progress.filled) {
                                                templateSession.retake(slot)
                                                statusMessage = "Ambil ulang foto ${slot + 1}. Tombol kembali untuk batal."
                                            }
                                        }
                                    },
                            )
                        }

                        if (gridEnabled) GridOverlay(modifier = liveArea)

                        Box(
                            modifier = liveArea
                                .pointerInput(cameraController) {
                                    detectTransformGestures { _, _, zoom, _ ->
                                        if (zoom != 1f) cameraController.zoomBy(zoom)
                                    }
                                }
                                .pointerInput(cameraController) {
                                    fun focus(at: Offset, lock: Boolean) {
                                        if (size.width <= 0 || size.height <= 0) return
                                        val u = at.x / size.width
                                        val v = at.y / size.height
                                        if (cameraController.focusAt(u, v, lock)) {
                                            focusMark = FocusMark(u, v, lock, System.nanoTime())
                                        } else {
                                            focusMark = null
                                            statusMessage = "Kamera ini tidak mendukung fokus sentuh"
                                        }
                                    }
                                    detectTapGestures(
                                        onLongPress = { focus(it, lock = true) },
                                        onTap = { focus(it, lock = false) },
                                    )
                                },
                        )

                        focusMark?.let { mark ->
                            FocusFrame(
                                u = mark.u,
                                v = mark.v,
                                locked = mark.locked,
                                modifier = liveArea,
                            )
                        }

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
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            if (focusMark?.locked == true) {
                                ViewfinderChip(text = "Fokus & cahaya terkunci", active = true, icon = AppIcon.LOCK)
                            }
                            if (showPerformance) {
                                PreviewPerformanceController.formatCompactBadge(previewPerf)?.let {
                                    ViewfinderChip(text = it, active = previewPerf.isDowngraded)
                                }
                            }
                            cameraError?.let { ViewfinderMessage(text = it, isError = true) }
                            statusMessage?.let { ViewfinderMessage(text = it, isError = false) }
                        }

                    }
                },
                lensControls = {
                    LensControlsRow(
                        zoomRatio = controls.zoomRatio,
                        zoomBounds = controls.zoomBounds,
                        onZoomBy = cameraController::zoomBy,
                        onResetZoom = { cameraController.setZoomRatio(1f) },
                        exposureBounds = exposureBounds,
                        exposureEv = exposureEv,
                        showExposure = showExposure,
                        onExposureChange = { exposureEv = cameraController.setExposureCompensationEv(it) },
                        onToggleExposure = { showExposure = !showExposure },
                    )
                },
                recipe = {
                    RecipeSummary(
                        camera = selectedCamera,
                        lens = selectedLens,
                        film = selectedFilm,
                        onOpenPicker = { pickerTab = it },
                        stacked = landscapeWindow,
                        comboActive = catalog.combos.any {
                            it.matches(selectedCamera?.id, selectedLens?.id, selectedFilm?.id)
                        },
                    )
                },
                shutter = {
                    ShutterRow(
                        latestPhoto = latestPhoto,
                        isCapturing = isCapturing,
                        countingDown = secondsLeft > 0,
                        progress = if (template != null) "${liveSlot + 1}/${templateProgress.slotCount}" else null,
                        onOpenGallery = { navigateWhenSaved(onOpenGallery) },
                        onShutter = {
                            when {
                                secondsLeft > 0 -> secondsLeft = 0
                                timer.seconds > 0 -> secondsLeft = timer.seconds
                                else -> takePhoto()
                            }
                        },
                        onFlipCamera = {
                            cameraError = null
                            focusMark = null
                            cameraController.toggleLensFacing(
                                onError = { cameraError = it.localizedMessage ?: "Gagal ganti kamera" },
                            )
                        },
                    )
                },
            )

            if (showRatio) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) { detectTapGestures { showRatio = false } },
                )
                RatioSheet(
                    chosen = frameRatio,
                    cameraRatio = FrameRatio.ofRecipe(activeRecipe.aspectRatio),
                    onChoose = onChooseRatio,
                    onDismiss = { showRatio = false },
                    sidePanel = landscapeWindow,
                    modifier = Modifier.align(if (landscapeWindow) Alignment.CenterEnd else Alignment.BottomCenter),
                )
            }

            if (showTemplates) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) { detectTapGestures { showTemplates = false } },
                )
                TemplateSheet(
                    templates = templates,
                    chosen = template,
                    onChoose = { choice ->
                        if (choice?.id != template?.id && !isCapturing) {
                            discardTemplatePhotos {
                                templateSession.start(choice)
                                focusMark = null
                            }
                        }
                    },
                    onDismiss = { showTemplates = false },
                    sidePanel = landscapeWindow,
                    modifier = Modifier.align(if (landscapeWindow) Alignment.CenterEnd else Alignment.BottomCenter),
                )
            }

            if (template != null && templateDone) {
                TemplateResult(
                    template = template,
                    picture = templatePicture,
                    failed = templateFailed,
                    saving = isCapturing,
                    onRetake = { slot ->
                        templateSession.retake(slot)
                        statusMessage = "Ambil ulang foto ${slot + 1}. Tombol kembali untuk batal."
                    },
                    onDiscard = { discardTemplatePhotos { templateSession.clear() } },
                    onSave = { templatePicture?.let(::saveTemplate) },
                )
            }

            confirmDiscard?.let { discard ->
                AlertDialog(
                    onDismissRequest = { confirmDiscard = null },
                    containerColor = RetroSurface,
                    title = { Text(text = "Buang foto yang sudah diambil?") },
                    text = { Text(text = "${templateSession.photos.size} foto di susunan ini belum disimpan dan akan hilang.") },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                confirmDiscard = null
                                discard()
                            },
                        ) { Text(text = "Buang") }
                    },
                    dismissButton = { TextButton(onClick = { confirmDiscard = null }) { Text(text = "Batal") } },
                )
            }

            pickerTab?.let { tab ->
                // Tapping the picture closes the sheet.
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) { detectTapGestures { pickerTab = null } },
                )
                PickerSheet(
                    catalog = catalog,
                    tab = tab,
                    onTabChange = { pickerTab = it },
                    selectedCamera = selectedCamera,
                    selectedLens = selectedLens,
                    selectedFilm = selectedFilm,
                    favoriteIds = favoriteIds,
                    onToggleFavorite = onToggleFavorite,
                    onSelectCamera = onSelectCamera,
                    onSelectLens = onSelectLens,
                    onSelectFilm = onSelectFilm,
                    onSelectCombo = onSelectCombo,
                    onDismiss = { pickerTab = null },
                    sidePanel = landscapeWindow,
                    modifier = Modifier.align(if (landscapeWindow) Alignment.CenterEnd else Alignment.BottomCenter),
                )
            }
        }
    }
}

/** Limits the content to one photo slot of the [template] filling the parent; without a template it fills everything. */
private fun Modifier.slotBounds(template: PhotoTemplate?, slotIndex: Int): Modifier = layout { measurable, constraints ->
    val slot = template?.slots?.getOrNull(slotIndex)
    val unit = if (template == null) 0f else constraints.maxWidth.toFloat() / template.width
    val left = ((slot?.x ?: 0) * unit).roundToInt()
    val top = ((slot?.y ?: 0) * unit).roundToInt()
    val right = if (slot == null) constraints.maxWidth else ((slot.x + slot.width) * unit).roundToInt()
    val bottom = if (slot == null) constraints.maxHeight else ((slot.y + slot.height) * unit).roundToInt()
    val content = measurable.measure(
        Constraints.fixed((right - left).coerceAtLeast(1), (bottom - top).coerceAtLeast(1)),
    )
    layout(constraints.maxWidth, constraints.maxHeight) { content.place(left, top) }
}

/** Hosts the surface the effect engine draws the live preview on. */
@Composable
private fun PreviewSurface(effectEngine: EffectEngine, modifier: Modifier = Modifier) {
    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            SurfaceView(ctx).apply {
                holder.addCallback(
                    object : SurfaceHolder.Callback {
                        override fun surfaceCreated(holder: SurfaceHolder) {
                            val frame = holder.surfaceFrame
                            if (frame.width() > 0 && frame.height() > 0) {
                                effectEngine.attachPreviewSurface(
                                    holder.surface,
                                    frame.width(),
                                    frame.height(),
                                )
                            }
                        }

                        override fun surfaceChanged(
                            holder: SurfaceHolder,
                            format: Int,
                            width: Int,
                            height: Int,
                        ) {
                            if (width > 0 && height > 0) {
                                effectEngine.attachPreviewSurface(
                                    holder.surface,
                                    width,
                                    height,
                                )
                            }
                        }

                        override fun surfaceDestroyed(holder: SurfaceHolder) {
                            effectEngine.detachPreviewSurface()
                        }
                    },
                )
            }
        },
    )
}

private fun hasPermission(context: Context, permission: String): Boolean {
    return ContextCompat.checkSelfPermission(context, permission) ==
        PackageManager.PERMISSION_GRANTED
}

private fun readDisplayRotation(context: Context): Int {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        context.display?.rotation ?: Surface.ROTATION_0
    } else {
        @Suppress("DEPRECATION")
        val wm = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
        @Suppress("DEPRECATION")
        wm?.defaultDisplay?.rotation ?: Surface.ROTATION_0
    }
}

private const val LATEST_PHOTO_PX = 200
private const val REOPEN_DELAY_MS = 300L
