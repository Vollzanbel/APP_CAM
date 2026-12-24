package com.retrocam.app.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Surface
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import com.retrocam.app.camera.CameraController
import com.retrocam.app.camera.CameraControlsMath
import com.retrocam.app.camera.ExposureCompensationMath
import com.retrocam.app.camera.FlashSetting
import com.retrocam.app.camera.FrameTransform
import com.retrocam.app.effects.CaptureProcessor
import com.retrocam.app.effects.EffectEngine
import com.retrocam.app.effects.PreviewPerfSnapshot
import com.retrocam.app.effects.PreviewPerformanceController
import com.retrocam.app.recipe.CameraSpec
import com.retrocam.app.recipe.FavoriteCategory
import com.retrocam.app.recipe.FavoriteIds
import com.retrocam.app.recipe.FilmSpec
import com.retrocam.app.recipe.FinalRecipe
import com.retrocam.app.recipe.LensSpec
import com.retrocam.app.recipe.RecipeCatalog
import com.retrocam.app.storage.PhotoSaver
import com.retrocam.app.storage.RecipeExifMetadata
import com.retrocam.app.ui.theme.RetroAmber
import com.retrocam.app.ui.theme.RetroDarkBackground
import com.retrocam.app.ui.theme.RetroError
import com.retrocam.app.ui.theme.RetroSurface
import com.retrocam.app.ui.theme.RetroSurfaceBorder
import com.retrocam.app.ui.theme.RetroTextPrimary
import com.retrocam.app.ui.theme.RetroTextSecondary
import kotlinx.coroutines.delay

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
    onOpenGallery: () -> Unit,
    onOpenSettings: () -> Unit,
    favoriteIds: FavoriteIds = FavoriteIds(),
    onToggleFavorite: (FavoriteCategory, String) -> Unit = { _, _ -> },
) {
    val context = LocalContext.current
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
    var showPicker by rememberSaveable { mutableStateOf(false) }
    var exposureBounds by remember { mutableStateOf(ExposureCompensationMath.ExposureBounds.UNSUPPORTED) }
    var exposureEv by remember { mutableFloatStateOf(0f) }
    var previewPerf by remember { mutableStateOf(PreviewPerfSnapshot()) }
    var controls by remember { mutableStateOf(CameraController.ControlsState()) }
    var focusMark by remember { mutableStateOf<FocusMark?>(null) }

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

    BackHandler(enabled = showPicker) { showPicker = false }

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

    val effectEngine = remember(context) { EffectEngine(context) }
    val captureProcessor = remember(context) { CaptureProcessor(context) }
    val photoSaver = remember(context) { PhotoSaver(context) }
    val cameraController = remember(context) { CameraController(context) }

    LaunchedEffect(effectEngine, activeRecipe) {
        effectEngine.setRecipe(activeRecipe)
    }

    LaunchedEffect(effectEngine, hasCameraPermission) {
        if (!hasCameraPermission) return@LaunchedEffect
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

    LaunchedEffect(hasCameraPermission, displayRotation, viewportSize) {
        if (hasCameraPermission && viewportSize.width > 0 && viewportSize.height > 0) {
            // Rebinding drops any AE/AF lock held by the camera.
            focusMark = null
            cameraController.bindToEffectEngine(
                lifecycleOwner = lifecycleOwner,
                effectEngine = effectEngine,
                targetRotation = displayRotation,
                viewportWidth = viewportSize.width,
                viewportHeight = viewportSize.height,
                onExposureStateChanged = { bounds, appliedEv ->
                    exposureBounds = bounds
                    exposureEv = appliedEv
                },
                onControlsStateChanged = { state -> controls = state },
                onError = { cameraError = it.localizedMessage ?: "Gagal membuka kamera" },
            )
        }
    }

    ComposeSurface(
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding(),
        color = RetroDarkBackground,
    ) {
        if (!hasCameraPermission) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = "Izin kamera diperlukan",
                    style = MaterialTheme.typography.headlineSmall,
                    color = RetroTextPrimary,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "RetroCam membutuhkan akses kamera untuk menampilkan viewfinder dan menyimpan foto.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = RetroTextSecondary,
                )
                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = { permissionLauncher.launch(requiredPermissions) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = RetroAmber,
                        contentColor = RetroDarkBackground,
                    ),
                ) {
                    Text(text = "Izinkan Kamera")
                }
            }
            return@ComposeSurface
        }

        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "RetroCam",
                        style = MaterialTheme.typography.labelLarge,
                        color = RetroAmber,
                    )
                    PreviewPerformanceController.formatCompactBadge(previewPerf)?.let { badge ->
                        Text(
                            text = " · $badge",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (previewPerf.isDowngraded) RetroAmber else RetroTextSecondary,
                        )
                    }
                    if (catalog.loadErrors.isNotEmpty()) {
                        Text(
                            text = " · ${catalog.loadErrors.size} error JSON",
                            style = MaterialTheme.typography.labelSmall,
                            color = RetroError,
                        )
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(RetroSurface)
                            .border(
                                width = 1.dp,
                                color = if (gridEnabled) RetroAmber else RetroSurfaceBorder,
                                shape = RoundedCornerShape(14.dp),
                            )
                            .clickable(onClick = onToggleGrid)
                            .padding(horizontal = 9.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = "GRID",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (gridEnabled) RetroAmber else RetroTextSecondary,
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(RetroSurface)
                            .border(
                                width = 1.dp,
                                color = if (activeRecipe.dateStampEnabled) RetroAmber else RetroSurfaceBorder,
                                shape = RoundedCornerShape(14.dp),
                            )
                            .clickable(onClick = onToggleDateStamp)
                            .padding(horizontal = 9.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = "DATE",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (activeRecipe.dateStampEnabled) RetroAmber else RetroTextSecondary,
                        )
                    }
                    TextButton(onClick = { navigateWhenSaved(onOpenSettings) }) {
                        Text(text = "Pengaturan", color = RetroTextPrimary)
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center,
                ) {
                    val isLandscapeDisplay = displayRotation == Surface.ROTATION_90 ||
                        displayRotation == Surface.ROTATION_270 ||
                        configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
                    val viewfinderAspect = FrameTransform.resolveDisplayAspectRatio(
                        aspectRatio = activeRecipe.aspectRatio,
                        isLandscapeDisplay = isLandscapeDisplay,
                    )

                    Box(
                        modifier = Modifier
                            .aspectRatio(viewfinderAspect, matchHeightConstraintsFirst = true)
                            .clip(RoundedCornerShape(12.dp))
                            .border(1.dp, RetroSurfaceBorder, RoundedCornerShape(12.dp))
                            .onSizeChanged { size ->
                                if (size.width > 0 && size.height > 0) {
                                    viewportSize = size
                                }
                            },
                    ) {
                        AndroidView(
                            modifier = Modifier.fillMaxSize(),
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

                        if (gridEnabled) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val lines = GridOverlayMath.computeRuleOfThirdsLines(size.width, size.height)
                                val shadowColor = Color.Black.copy(alpha = 0.28f)
                                val lineColor = Color.White.copy(alpha = 0.48f)
                                for (seg in lines) {
                                    val start = Offset(seg.startX, seg.startY)
                                    val end = Offset(seg.endX, seg.endY)
                                    drawLine(
                                        color = shadowColor,
                                        start = start,
                                        end = end,
                                        strokeWidth = 2.5f,
                                    )
                                    drawLine(
                                        color = lineColor,
                                        start = start,
                                        end = end,
                                        strokeWidth = 1.2f,
                                    )
                                }
                            }
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxSize()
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
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val side = 64.dp.toPx()
                                drawRect(
                                    color = RetroAmber,
                                    topLeft = Offset(
                                        x = mark.u * size.width - side / 2f,
                                        y = mark.v * size.height - side / 2f,
                                    ),
                                    size = Size(side, side),
                                    style = Stroke(width = (if (mark.locked) 2.5f else 1.5f).dp.toPx()),
                                )
                            }
                            if (mark.locked) {
                                ViewfinderChip(
                                    text = "AE/AF TERKUNCI",
                                    active = true,
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(8.dp),
                                )
                            }
                        }

                        if (controls.hasFlash) {
                            ViewfinderChip(
                                text = controls.flash.label,
                                active = controls.flash != FlashSetting.OFF,
                                onClick = { cameraController.cycleFlash() },
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(8.dp),
                            )
                        }

                        if (controls.zoomBounds.supported) {
                            ViewfinderChip(
                                text = CameraControlsMath.formatZoom(controls.zoomRatio),
                                active = controls.zoomRatio != 1f,
                                onClick = { cameraController.setZoomRatio(1f) },
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(8.dp),
                            )
                        }
                    }
                }

                statusMessage?.let { msg ->
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = RetroAmber,
                    )
                }

                cameraError?.let { err ->
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodySmall,
                        color = RetroError,
                    )
                }

                if (exposureBounds.supported) {
                    Spacer(modifier = Modifier.height(6.dp))
                    ExposureCompensationBar(
                        bounds = exposureBounds,
                        currentEv = exposureEv,
                        onEvChange = { requestedEv ->
                            exposureEv = cameraController.setExposureCompensationEv(requestedEv)
                        },
                        onResetEv = {
                            exposureEv = cameraController.setExposureCompensationEv(0f)
                        },
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Three recipe slots: Camera | Lens | Film
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    RecipeSlotCard(
                        title = "CAMERA",
                        value = selectedCamera?.displayName ?: "-",
                        onClick = { showPicker = true },
                        modifier = Modifier.weight(1f),
                    ) {
                        CameraGlyph(tint = RetroTextPrimary, modifier = Modifier.size(22.dp))
                    }
                    RecipeSlotCard(
                        title = "LENS",
                        value = selectedLens?.displayName ?: "-",
                        onClick = { showPicker = true },
                        modifier = Modifier.weight(1f),
                    ) {
                        LensGlyph(tint = RetroTextPrimary, modifier = Modifier.size(22.dp))
                    }
                    RecipeSlotCard(
                        title = "FILM",
                        value = selectedFilm?.displayName ?: "-",
                        accentValue = true,
                        onClick = { showPicker = true },
                        modifier = Modifier.weight(1f),
                    ) {
                        FilmGlyph(tint = RetroAmber, modifier = Modifier.size(22.dp))
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ActionPillButton(
                        label = "Galeri",
                        onClick = { navigateWhenSaved(onOpenGallery) },
                    )

                    Box(
                        modifier = Modifier
                            .size(70.dp)
                            .clip(CircleShape)
                            .background(RetroSurface)
                            .border(
                                width = 3.dp,
                                color = if (isCapturing) RetroAmber else RetroTextPrimary,
                                shape = CircleShape,
                            )
                            .clickable(enabled = !isCapturing) {
                                isCapturing = true
                                cameraError = null
                                val metadata = RecipeExifMetadata.fromSpecs(
                                    camera = selectedCamera,
                                    lens = selectedLens,
                                    film = selectedFilm,
                                )
                                cameraController.capturePhoto(
                                    effectEngine = effectEngine,
                                    captureProcessor = captureProcessor,
                                    photoSaver = photoSaver,
                                    metadata = metadata,
                                ) { result ->
                                    isCapturing = false
                                    result.fold(
                                        onSuccess = {
                                            statusMessage = "Foto tersimpan ke galeri"
                                        },
                                        onFailure = { t ->
                                            cameraError = t.localizedMessage ?: "Gagal menyimpan foto"
                                        },
                                    )
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isCapturing) {
                                        RetroAmber.copy(alpha = 0.6f)
                                    } else {
                                        RetroTextPrimary
                                    },
                                ),
                        )
                    }

                    ActionPillButton(
                        label = "Balik",
                        onClick = {
                            cameraError = null
                            focusMark = null
                            cameraController.toggleLensFacing(
                                onError = { cameraError = it.localizedMessage ?: "Gagal ganti kamera" },
                            )
                        },
                    )
                }
            }

            if (showPicker) {
                PickerSheet(
                    catalog = catalog,
                    selectedCamera = selectedCamera,
                    selectedLens = selectedLens,
                    selectedFilm = selectedFilm,
                    favoriteIds = favoriteIds,
                    onToggleFavorite = onToggleFavorite,
                    onSelectCamera = onSelectCamera,
                    onSelectLens = onSelectLens,
                    onSelectFilm = onSelectFilm,
                    onDismiss = { showPicker = false },
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }
        }
    }
}

@Composable
private fun ViewfinderChip(
    text: String,
    active: Boolean,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(RetroDarkBackground.copy(alpha = 0.62f))
            .border(
                width = 1.dp,
                color = if (active) RetroAmber else RetroSurfaceBorder,
                shape = RoundedCornerShape(16.dp),
            )
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = if (active) RetroAmber else RetroTextPrimary,
        )
    }
}

@Composable
private fun ExposureCompensationBar(
    bounds: ExposureCompensationMath.ExposureBounds,
    currentEv: Float,
    onEvChange: (Float) -> Unit,
    onResetEv: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(RetroSurface)
            .border(1.dp, RetroSurfaceBorder, RoundedCornerShape(10.dp))
            .padding(horizontal = 12.dp, vertical = 4.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = String.format(java.util.Locale.US, "%.1f", bounds.minEv),
                style = MaterialTheme.typography.labelSmall,
                color = RetroTextSecondary,
            )
            Spacer(modifier = Modifier.weight(1f))
            Text(
                text = ExposureCompensationMath.formatEv(currentEv),
                style = MaterialTheme.typography.labelSmall,
                color = RetroAmber,
                modifier = Modifier.clickable(onClick = onResetEv),
            )
            Spacer(modifier = Modifier.weight(1f))
            Text(
                text = String.format(java.util.Locale.US, "+%.1f", bounds.maxEv),
                style = MaterialTheme.typography.labelSmall,
                color = RetroTextSecondary,
            )
        }
        val stepCount = (bounds.maxIndex - bounds.minIndex - 1).coerceAtLeast(0)
        Slider(
            value = currentEv.coerceIn(bounds.minEv, bounds.maxEv),
            onValueChange = onEvChange,
            valueRange = bounds.minEv..bounds.maxEv,
            steps = stepCount,
            modifier = Modifier.height(28.dp),
            colors = SliderDefaults.colors(
                thumbColor = RetroAmber,
                activeTrackColor = RetroAmber,
                inactiveTrackColor = RetroSurfaceBorder,
                activeTickColor = RetroDarkBackground,
                inactiveTickColor = RetroTextSecondary,
            ),
        )
    }
}

@Composable
private fun RecipeSlotCard(
    title: String,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accentValue: Boolean = false,
    icon: @Composable () -> Unit,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(RetroSurface)
            .border(1.dp, RetroSurfaceBorder, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelSmall,
            color = RetroTextSecondary,
        )
        Spacer(modifier = Modifier.height(4.dp))
        icon()
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            color = if (accentValue) RetroAmber else RetroTextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ActionPillButton(
    label: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(24.dp))
            .background(RetroSurface)
            .border(1.dp, RetroSurfaceBorder, RoundedCornerShape(24.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = RetroTextPrimary,
        )
    }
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
