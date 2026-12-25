package com.retrocam.app

import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.retrocam.app.assistant.AssistantSession
import com.retrocam.app.camera.PhotoResult
import com.retrocam.app.recipe.AppUpdateLog
import com.retrocam.app.recipe.ComboSpec
import com.retrocam.app.recipe.FavoritesStore
import com.retrocam.app.recipe.FinalRecipe
import com.retrocam.app.recipe.RecipeCompositor
import com.retrocam.app.recipe.RecipeRepository
import com.retrocam.app.recipe.SelectionStore
import com.retrocam.app.sound.UiSoundPlayer
import com.retrocam.app.template.PhotoTemplate
import com.retrocam.app.template.TemplateCatalog
import com.retrocam.app.template.TemplateSession
import com.retrocam.app.ui.AssistantScreen
import com.retrocam.app.ui.CalibrationDebugScreen
import com.retrocam.app.ui.CameraScreen
import com.retrocam.app.ui.EditScreen
import com.retrocam.app.ui.GalleryScreen
import com.retrocam.app.ui.LocalUiSounds
import com.retrocam.app.ui.ScreenMotion
import com.retrocam.app.ui.SettingsScreen
import com.retrocam.app.ui.UpdateLogScreen
import com.retrocam.app.ui.WelcomeScreen
import com.retrocam.app.ui.theme.RetroCamTheme
import com.retrocam.app.ui.theme.RetroDarkBackground
import kotlinx.coroutines.flow.MutableSharedFlow

private enum class AppScreen {
    Camera,
    Gallery,
    Edit,
    Settings,
    UpdateLog,
    CalibrationDebug,
    Assistant,
}

class MainActivity : ComponentActivity() {

    private val templateSession: TemplateSession by viewModels()
    private val assistantSession: AssistantSession by viewModels()
    private val sounds = UiSoundPlayer(enabled = false)
    private val shutterKeys = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    /** True while the volume keys take photos; otherwise they change the volume as usual. */
    private var volumeKeysTakePhotos = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The app is always dark, so the system bar icons must stay light even on a phone in light mode.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        setContent {
            RetroCamTheme {
                val catalog = remember { RecipeRepository.loadFromAssets(applicationContext.assets) }
                val templates = remember { loadTemplates() }
                val selectionStore = remember { SelectionStore(applicationContext) }
                val favoritesStore = remember { FavoritesStore(applicationContext) }
                val initialSelection = remember { selectionStore.load() }
                var favoriteIds by remember { mutableStateOf(favoritesStore.load()) }

                var selectedCameraId by rememberSaveable {
                    mutableStateOf(
                        initialSelection.cameraId
                            ?.takeIf { id -> catalog.cameras.any { it.id == id } }
                            ?: catalog.cameras.firstOrNull()?.id,
                    )
                }
                var selectedLensId by rememberSaveable {
                    mutableStateOf(
                        initialSelection.lensId
                            ?.takeIf { id -> catalog.lenses.any { it.id == id } }
                            ?: catalog.lenses.firstOrNull()?.id,
                    )
                }
                var selectedFilmId by rememberSaveable {
                    mutableStateOf(
                        initialSelection.filmId
                            ?.takeIf { id -> catalog.films.any { it.id == id } }
                            ?: catalog.films.firstOrNull()?.id,
                    )
                }

                val selectedCamera = catalog.cameras.firstOrNull { it.id == selectedCameraId }
                    ?: catalog.cameras.firstOrNull()
                val selectedLens = catalog.lenses.firstOrNull { it.id == selectedLensId }
                    ?: catalog.lenses.firstOrNull()
                val selectedFilm = catalog.films.firstOrNull { it.id == selectedFilmId }
                    ?: catalog.films.firstOrNull()

                var dateStampOverride by rememberSaveable { mutableStateOf<Boolean?>(null) }
                var gridEnabled by rememberSaveable { mutableStateOf(initialSelection.gridEnabled) }
                var showPerformance by rememberSaveable { mutableStateOf(initialSelection.showPerformance) }
                var frameRatio by remember { mutableStateOf(initialSelection.frameRatio) }
                var photoResult by rememberSaveable { mutableStateOf(initialSelection.photoResult) }
                var keepOriginal by rememberSaveable { mutableStateOf(initialSelection.keepOriginal) }
                var volumeShutter by rememberSaveable { mutableStateOf(initialSelection.volumeShutter) }
                var soundsEnabled by rememberSaveable { mutableStateOf(initialSelection.soundsEnabled) }
                SideEffect { sounds.enabled = soundsEnabled }
                var photoResultKnown by rememberSaveable { mutableStateOf(initialSelection.photoResultKnown) }
                var tipsSeen by remember { mutableStateOf(initialSelection.tipsSeen) }
                var showWelcome by rememberSaveable { mutableStateOf(!initialSelection.welcomeSeen) }
                val choosePhotoResult = { choice: PhotoResult ->
                    photoResult = choice
                    photoResultKnown = true
                    selectionStore.savePhotoResult(choice)
                }
                val toggleGrid = {
                    gridEnabled = !gridEnabled
                    selectionStore.saveGridEnabled(gridEnabled)
                }
                val baseRecipe = remember(selectedCamera, selectedLens, selectedFilm, catalog.archetypes, dateStampOverride) {
                    val composed = if (selectedCamera != null && selectedLens != null && selectedFilm != null) {
                        RecipeCompositor.compose(
                            camera = selectedCamera,
                            lens = selectedLens,
                            film = selectedFilm,
                            archetypes = catalog.archetypes,
                            lookTagMap = catalog.lookTagMap,
                        )
                    } else {
                        FinalRecipe.NEUTRAL
                    }
                    val overrideEnabled = dateStampOverride
                    if (overrideEnabled != null) {
                        composed.copy(dateStampEnabled = overrideEnabled)
                    } else {
                        composed
                    }
                }
                var debugOverrideRecipe by remember { mutableStateOf<FinalRecipe?>(null) }
                val activeRecipe = debugOverrideRecipe ?: baseRecipe

                val versionName = remember { packageManager.getPackageInfo(packageName, 0).versionName.orEmpty() }
                var currentScreen by rememberSaveable { mutableStateOf(AppScreen.Camera) }
                var editPhoto by rememberSaveable { mutableStateOf<Uri?>(null) }
                // Look the assistant suggested for the photo being edited; null starts with the camera's look.
                var editComboId by rememberSaveable { mutableStateOf<String?>(null) }
                var editPhotoTime by rememberSaveable { mutableStateOf<Long?>(null) }
                SideEffect { volumeKeysTakePhotos = volumeShutter && currentScreen == AppScreen.Camera && !showWelcome }
                // The camera and the assistant would otherwise share the graphics chip for results nobody sees.
                DisposableEffect(currentScreen) {
                    if (currentScreen == AppScreen.Camera) assistantSession.stop()
                    onDispose { }
                }

                // Declared before the screens so their own handlers (photo viewer, picker) win.
                BackHandler(enabled = currentScreen != AppScreen.Camera) {
                    currentScreen = when (currentScreen) {
                        AppScreen.CalibrationDebug, AppScreen.UpdateLog -> AppScreen.Settings
                        AppScreen.Edit -> if (editComboId == null) AppScreen.Gallery else AppScreen.Assistant
                        else -> AppScreen.Camera
                    }
                }
                val selectCombo = { combo: ComboSpec ->
                    selectedCameraId = combo.cameraId
                    selectedLensId = combo.lensId
                    selectedFilmId = combo.filmId
                    dateStampOverride = null
                    debugOverrideRecipe = null
                    selectionStore.save(combo.cameraId, combo.lensId, combo.filmId)
                }
                CompositionLocalProvider(LocalUiSounds provides sounds) {
                    ScreenMotion(key = if (showWelcome) "welcome" else currentScreen, enabled = !showWelcome && currentScreen != AppScreen.Camera) {
                        if (showWelcome) {
                            WelcomeScreen(
                                catalog = catalog,
                                templates = templates,
                                onDone = {
                                    showWelcome = false
                                    selectionStore.saveWelcomeSeen()
                                },
                            )
                        } else when (currentScreen) {
                            AppScreen.Camera -> CameraScreen(
                                lifecycleOwner = this@MainActivity,
                                catalog = catalog,
                                selectedCamera = selectedCamera,
                                selectedLens = selectedLens,
                                selectedFilm = selectedFilm,
                                activeRecipe = activeRecipe,
                                gridEnabled = gridEnabled,
                                onToggleGrid = toggleGrid,
                                templates = templates,
                                templateSession = templateSession,
                                photoResult = photoResult,
                                photoResultKnown = photoResultKnown,
                                onChoosePhotoResult = choosePhotoResult,
                                tipsSeen = tipsSeen,
                                onTipSeen = { tip ->
                                    tipsSeen = tipsSeen + tip.name
                                    selectionStore.saveTipsSeen(tipsSeen)
                                },
                                keepOriginal = keepOriginal,
                                shutterKeys = shutterKeys,
                                frameRatio = frameRatio,
                                onChooseRatio = { ratio ->
                                    frameRatio = ratio
                                    selectionStore.saveFrameRatio(ratio)
                                },
                                showPerformance = showPerformance,
                                onToggleDateStamp = {
                                    val next = !activeRecipe.dateStampEnabled
                                    dateStampOverride = next
                                    debugOverrideRecipe = debugOverrideRecipe?.copy(dateStampEnabled = next)
                                },
                                onSelectCamera = { camera ->
                                    selectedCameraId = camera.id
                                    dateStampOverride = null
                                    debugOverrideRecipe = null
                                    selectionStore.save(camera.id, selectedLens?.id, selectedFilm?.id)
                                },
                                onSelectLens = { lens ->
                                    selectedLensId = lens.id
                                    debugOverrideRecipe = null
                                    selectionStore.save(selectedCamera?.id, lens.id, selectedFilm?.id)
                                },
                                onSelectFilm = { film ->
                                    selectedFilmId = film.id
                                    debugOverrideRecipe = null
                                    selectionStore.save(selectedCamera?.id, selectedLens?.id, film.id)
                                },
                                onSelectCombo = selectCombo,
                                onOpenGallery = { currentScreen = AppScreen.Gallery },
                                onOpenSettings = { currentScreen = AppScreen.Settings },
                                onOpenAssistant = { picture ->
                                    assistantSession.startWithCamera(picture, catalog)
                                    currentScreen = AppScreen.Assistant
                                },
                                favoriteIds = favoriteIds,
                                onToggleFavorite = { category, id ->
                                    favoriteIds = favoritesStore.toggle(category, id)
                                },
                            )
                            AppScreen.Gallery -> GalleryScreen(
                                catalog = catalog,
                                onReuseRecipe = { recipe ->
                                    selectedCameraId = recipe.cameraId
                                    selectedLensId = recipe.lensId
                                    selectedFilmId = recipe.filmId
                                    dateStampOverride = null
                                    debugOverrideRecipe = null
                                    selectionStore.save(recipe.cameraId, recipe.lensId, recipe.filmId)
                                    currentScreen = AppScreen.Camera
                                },
                                onEditPhoto = { uri, time ->
                                    editPhoto = uri
                                    editPhotoTime = time
                                    editComboId = null
                                    currentScreen = AppScreen.Edit
                                },
                                onBack = { currentScreen = AppScreen.Camera },
                            )
                            AppScreen.Edit -> editPhoto?.let { uri ->
                                val combo = catalog.combos.firstOrNull { it.id == editComboId }
                                EditScreen(
                                    photo = uri,
                                    galleryTimeMillis = editPhotoTime,
                                    catalog = catalog,
                                    startCameraId = combo?.cameraId ?: selectedCamera?.id,
                                    startLensId = combo?.lensId ?: selectedLens?.id,
                                    startFilmId = combo?.filmId ?: selectedFilm?.id,
                                    favoriteIds = favoriteIds,
                                    onToggleFavorite = { category, id -> favoriteIds = favoritesStore.toggle(category, id) },
                                    onSaved = { currentScreen = AppScreen.Gallery },
                                    onBack = { currentScreen = if (combo == null) AppScreen.Gallery else AppScreen.Assistant },
                                )
                            }
                            AppScreen.Settings -> SettingsScreen(
                                gridEnabled = gridEnabled,
                                onToggleGrid = toggleGrid,
                                volumeShutter = volumeShutter,
                                onToggleVolumeShutter = {
                                    volumeShutter = !volumeShutter
                                    selectionStore.saveVolumeShutter(volumeShutter)
                                },
                                soundsEnabled = soundsEnabled,
                                onToggleSounds = {
                                    soundsEnabled = !soundsEnabled
                                    selectionStore.saveSoundsEnabled(soundsEnabled)
                                },
                                photoResult = photoResult,
                                onChoosePhotoResult = choosePhotoResult,
                                keepOriginal = keepOriginal,
                                onToggleKeepOriginal = {
                                    keepOriginal = !keepOriginal
                                    selectionStore.saveKeepOriginal(keepOriginal)
                                },
                                showPerformance = showPerformance,
                                onTogglePerformance = {
                                    showPerformance = !showPerformance
                                    selectionStore.saveShowPerformance(showPerformance)
                                },
                                catalogSummary = "${catalog.cameras.size} kamera, ${catalog.lenses.size} lensa, " +
                                    "${catalog.films.size} film",
                                catalogErrorCount = catalog.loadErrors.size,
                                versionName = versionName,
                                onOpenUpdateLog = { currentScreen = AppScreen.UpdateLog },
                                onOpenGuide = {
                                    selectionStore.restartGuide()
                                    photoResultKnown = false
                                    tipsSeen = emptySet()
                                    currentScreen = AppScreen.Camera
                                    showWelcome = true
                                },
                                onOpenCalibrationDebug = { currentScreen = AppScreen.CalibrationDebug },
                                onBack = { currentScreen = AppScreen.Camera },
                                modifier = Modifier
                                    .background(RetroDarkBackground)
                                    .systemBarsPadding()
                                    .displayCutoutPadding(),
                            )
                            AppScreen.Assistant -> AssistantScreen(
                                session = assistantSession,
                                catalog = catalog,
                                onUseCombo = { combo ->
                                    selectCombo(combo)
                                    currentScreen = AppScreen.Camera
                                },
                                onEditPhoto = { uri, combo ->
                                    editPhoto = uri
                                    editPhotoTime = null
                                    editComboId = combo.id
                                    currentScreen = AppScreen.Edit
                                },
                                onBack = { currentScreen = AppScreen.Camera },
                            )
                            AppScreen.UpdateLog -> UpdateLogScreen(
                                updates = AppUpdateLog.entries,
                                installedVersion = versionName,
                                onBack = { currentScreen = AppScreen.Settings },
                                modifier = Modifier
                                    .background(RetroDarkBackground)
                                    .systemBarsPadding()
                                    .displayCutoutPadding(),
                            )
                            AppScreen.CalibrationDebug -> CalibrationDebugScreen(
                                catalog = catalog,
                                selectedCamera = selectedCamera,
                                selectedFilm = selectedFilm,
                                baseRecipe = baseRecipe,
                                currentRecipe = activeRecipe,
                                onApplyPreviewOverride = { overrideRecipe ->
                                    debugOverrideRecipe = overrideRecipe
                                },
                                onResetOverride = {
                                    debugOverrideRecipe = null
                                },
                                onBack = { currentScreen = AppScreen.Settings },
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        sounds.release()
        super.onDestroy()
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (!isShutterKey(keyCode)) return super.onKeyDown(keyCode, event)
        // Holding the key repeats the event; one press is one photo.
        if (event.repeatCount == 0) shutterKeys.tryEmit(Unit)
        return true
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean =
        isShutterKey(keyCode) || super.onKeyUp(keyCode, event)

    private fun isShutterKey(keyCode: Int): Boolean =
        volumeKeysTakePhotos && (keyCode == KeyEvent.KEYCODE_VOLUME_UP || keyCode == KeyEvent.KEYCODE_VOLUME_DOWN)

    private fun loadTemplates(): List<PhotoTemplate> = runCatching {
        assets.open(TemplateCatalog.PATH).bufferedReader().use { it.readText() }
    }.map { raw -> TemplateCatalog.parse(raw) { Log.w("MainActivity", "Skipped template: $it") } }
        .getOrDefault(emptyList())
}
