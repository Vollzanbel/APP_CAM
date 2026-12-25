package com.retrocam.app

import android.content.Context
import android.content.Intent
import android.content.res.AssetManager
import android.net.Uri
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.LifecycleOwner
import com.retrocam.app.assistant.AssistantSession
import com.retrocam.app.camera.PhotoResult
import com.retrocam.app.camera.ProSettings
import com.retrocam.app.recipe.AppUpdateLog
import com.retrocam.app.recipe.FavoriteCategory
import com.retrocam.app.recipe.FavoritesStore
import com.retrocam.app.recipe.FinalRecipe
import com.retrocam.app.recipe.LookIds
import com.retrocam.app.recipe.LookStrength
import com.retrocam.app.recipe.RecipeRepository
import com.retrocam.app.recipe.available
import com.retrocam.app.recipe.comboOf
import com.retrocam.app.recipe.look
import com.retrocam.app.settings.AppSettings
import com.retrocam.app.settings.SettingsStore
import com.retrocam.app.template.PhotoTemplate
import com.retrocam.app.template.TemplateCatalog
import com.retrocam.app.template.TemplateSession
import com.retrocam.app.touch.PhoneTouch
import com.retrocam.app.ui.AboutApp
import com.retrocam.app.ui.AssistantScreen
import com.retrocam.app.ui.CalibrationDebugScreen
import com.retrocam.app.ui.CameraMode
import com.retrocam.app.ui.CameraScreen
import com.retrocam.app.ui.EditScreen
import com.retrocam.app.ui.FeatureTip
import com.retrocam.app.ui.GalleryScreen
import com.retrocam.app.ui.LicensesScreen
import com.retrocam.app.ui.LookChoice
import com.retrocam.app.ui.LookIdsSaver
import com.retrocam.app.ui.LookStrengthSaver
import com.retrocam.app.ui.ScreenMotion
import com.retrocam.app.ui.SettingsLink
import com.retrocam.app.ui.SettingsScreen
import com.retrocam.app.ui.UpdateLogScreen
import com.retrocam.app.ui.WelcomeScreen
import com.retrocam.app.ui.kit.LocalTouch
import com.retrocam.app.ui.kit.bodyPaint
import com.retrocam.app.ui.recipe
import com.retrocam.app.ui.theme.Finish
import kotlinx.coroutines.flow.Flow

private enum class AppScreen { CAMERA, GALLERY, EDIT, SETTINGS, UPDATE_LOG, LICENSES, CALIBRATION, ASSISTANT }

/** What belongs to the activity and outlives a single screen. */
class AppHost(
    val owner: LifecycleOwner,
    val store: SettingsStore,
    val templates: TemplateSession,
    val assistant: AssistantSession,
    val touch: PhoneTouch,
    /** Emits once for every press of a volume key. */
    val shutterKeys: Flow<Unit>,
    /** Decides whether the volume keys take photos right now. */
    val onVolumeKeys: (takePhotos: Boolean) -> Unit,
)

/** All screens and the choices they share. */
@Composable
fun RetroCamApp(host: AppHost) {
    val context = LocalContext.current
    val catalog = remember { RecipeRepository.loadFromAssets(context.applicationContext.assets) }
    val templates = remember { loadTemplates(context.assets) }
    val favoritesStore = remember { FavoritesStore(context.applicationContext) }
    val saved = remember { host.store.load() }
    val version = remember { context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty() }

    var ids by rememberSaveable(stateSaver = LookIdsSaver) { mutableStateOf(catalog.available(saved.look)) }
    var ownIds by rememberSaveable(stateSaver = LookIdsSaver) { mutableStateOf(catalog.available(saved.ownLook)) }
    var strength by rememberSaveable(stateSaver = LookStrengthSaver) { mutableStateOf(saved.strength) }
    var favorites by remember { mutableStateOf(favoritesStore.load()) }
    var settings by remember { mutableStateOf(saved.settings) }
    var mode by rememberSaveable { mutableStateOf(CameraMode.PHOTO) }
    var pro by remember { mutableStateOf(ProSettings()) }
    // Null leaves the date stamp to the camera model.
    var dateStamp by rememberSaveable { mutableStateOf<Boolean?>(null) }
    var frameRatio by remember { mutableStateOf(saved.frameRatio) }
    var photoResultKnown by rememberSaveable { mutableStateOf(saved.photoResultKnown) }
    var tipsSeen by remember { mutableStateOf(saved.tipsSeen) }
    var showWelcome by rememberSaveable { mutableStateOf(!saved.welcomeSeen) }
    var testRecipe by remember { mutableStateOf<FinalRecipe?>(null) }

    var screen by rememberSaveable { mutableStateOf(AppScreen.CAMERA) }
    var editPhoto by rememberSaveable { mutableStateOf<Uri?>(null) }
    // Look the assistant suggested for the photo being edited; null starts with the camera's look.
    var editComboId by rememberSaveable { mutableStateOf<String?>(null) }
    var editPhotoTime by rememberSaveable { mutableStateOf<Long?>(null) }

    fun choose(next: LookIds) {
        if (next.camera != ids.camera) dateStamp = null
        ids = next
        // Leaving the packages brings back what was put together by hand before.
        if (catalog.comboOf(next) == null) ownIds = next
        testRecipe = null
        host.store.saveLook(ids, ownIds)
    }

    fun changeStrength(next: LookStrength) {
        strength = next
        testRecipe = null
        host.store.saveStrength(next)
    }

    fun change(next: AppSettings) {
        settings = next
        Finish.current = next.finish
        host.store.saveSettings(next)
    }

    fun choosePhotoResult(result: PhotoResult) {
        change(settings.copy(photoResult = result))
        photoResultKnown = true
        host.store.savePhotoResultKnown(true)
    }

    fun tipSeen(tip: FeatureTip) {
        tipsSeen = tipsSeen + tip.name
        host.store.saveTipsSeen(tipsSeen)
    }

    val toggleFavorite = { category: FavoriteCategory, id: String -> favorites = favoritesStore.toggle(category, id) }
    val look = LookChoice(
        catalog = catalog,
        camera = catalog.cameras.firstOrNull { it.id == ids.camera },
        lens = catalog.lenses.firstOrNull { it.id == ids.lens },
        film = catalog.films.firstOrNull { it.id == ids.film },
        strength = strength,
        favorites = favorites,
        onCamera = { choose(ids.copy(camera = it.id)) },
        onLens = { choose(ids.copy(lens = it.id)) },
        onFilm = { choose(ids.copy(film = it.id)) },
        onCombo = { choose(it.look) },
        onOwn = { choose(ownIds) },
        onStrength = { changeStrength(it) },
        onFavorite = toggleFavorite,
    )
    val baseRecipe = remember(ids, strength, dateStamp, catalog) {
        val composed = look.recipe()
        dateStamp?.let { composed.copy(dateStampEnabled = it) } ?: composed
    }
    val recipe = testRecipe ?: baseRecipe

    SideEffect {
        host.touch.sounds = settings.sounds
        host.touch.vibration = settings.vibration
        host.onVolumeKeys(settings.volumeShutter && screen == AppScreen.CAMERA && !showWelcome)
    }
    // The camera and the assistant would otherwise share the graphics chip for results nobody sees.
    LaunchedEffect(screen) { if (screen == AppScreen.CAMERA) host.assistant.stop() }

    // Declared before the screens so their own handlers (photo viewer, picker) win.
    BackHandler(enabled = screen != AppScreen.CAMERA) {
        screen = when (screen) {
            AppScreen.CALIBRATION, AppScreen.UPDATE_LOG, AppScreen.LICENSES -> AppScreen.SETTINGS
            AppScreen.EDIT -> if (editComboId == null) AppScreen.GALLERY else AppScreen.ASSISTANT
            else -> AppScreen.CAMERA
        }
    }

    CompositionLocalProvider(LocalTouch provides host.touch) {
        ScreenMotion(key = if (showWelcome) "welcome" else screen, enabled = !showWelcome && screen != AppScreen.CAMERA) {
            val page = Modifier.bodyPaint().systemBarsPadding().displayCutoutPadding()
            if (showWelcome) {
                WelcomeScreen(
                    catalog = catalog,
                    templates = templates,
                    onDone = {
                        showWelcome = false
                        host.store.saveWelcomeSeen()
                        // The guide has just explained it.
                        tipSeen(FeatureTip.RINGS)
                    },
                )
            } else when (screen) {
                AppScreen.CAMERA -> CameraScreen(
                    lifecycleOwner = host.owner,
                    look = look,
                    recipe = recipe,
                    mode = mode,
                    onMode = { mode = it },
                    pro = pro,
                    onPro = { pro = it },
                    settings = settings,
                    onToggleGrid = { change(settings.copy(grid = !settings.grid)) },
                    onToggleDateStamp = {
                        val next = !recipe.dateStampEnabled
                        dateStamp = next
                        testRecipe = testRecipe?.copy(dateStampEnabled = next)
                    },
                    frameRatio = frameRatio,
                    onFrameRatio = {
                        frameRatio = it
                        host.store.saveFrameRatio(it)
                    },
                    templates = templates,
                    templateSession = host.templates,
                    photoResultKnown = photoResultKnown,
                    onChoosePhotoResult = { choosePhotoResult(it) },
                    tipsSeen = tipsSeen,
                    onTipSeen = { tipSeen(it) },
                    shutterKeys = host.shutterKeys,
                    onOpenGallery = { screen = AppScreen.GALLERY },
                    onOpenSettings = { screen = AppScreen.SETTINGS },
                    onOpenAssistant = { picture ->
                        host.assistant.startWithCamera(picture, catalog)
                        screen = AppScreen.ASSISTANT
                    },
                )

                AppScreen.GALLERY -> GalleryScreen(
                    catalog = catalog,
                    onReuseRecipe = { metadata ->
                        choose(catalog.available(LookIds(metadata.cameraId, metadata.lensId, metadata.filmId)))
                        changeStrength(LookStrength.decode(metadata.strength))
                        screen = AppScreen.CAMERA
                    },
                    onEditPhoto = { uri, time ->
                        editPhoto = uri
                        editPhotoTime = time
                        editComboId = null
                        screen = AppScreen.EDIT
                    },
                    onBack = { screen = AppScreen.CAMERA },
                )

                AppScreen.EDIT -> editPhoto?.let { uri ->
                    val combo = catalog.combos.firstOrNull { it.id == editComboId }
                    EditScreen(
                        photo = uri,
                        galleryTimeMillis = editPhotoTime,
                        catalog = catalog,
                        start = combo?.look ?: ids,
                        startStrength = if (combo == null) strength else LookStrength.FULL,
                        favorites = favorites,
                        onToggleFavorite = toggleFavorite,
                        onSaved = { screen = AppScreen.GALLERY },
                        onBack = { screen = if (combo == null) AppScreen.GALLERY else AppScreen.ASSISTANT },
                    )
                }

                AppScreen.SETTINGS -> SettingsScreen(
                    settings = settings,
                    onChange = { if (it.photoResult != settings.photoResult) choosePhotoResult(it.photoResult) else change(it) },
                    about = AboutApp(
                        version = version,
                        collection = "${catalog.cameras.size} kamera, ${catalog.lenses.size} lensa, ${catalog.films.size} film, " +
                            "${catalog.combos.size} paket, ${templates.size} susunan",
                        brokenRecipes = catalog.loadErrors.size,
                    ),
                    onOpen = { link ->
                        when (link) {
                            SettingsLink.GUIDE -> {
                                host.store.restartGuide()
                                photoResultKnown = false
                                tipsSeen = emptySet()
                                screen = AppScreen.CAMERA
                                showWelcome = true
                            }
                            SettingsLink.UPDATE_LOG -> screen = AppScreen.UPDATE_LOG
                            SettingsLink.LICENSES -> screen = AppScreen.LICENSES
                            SettingsLink.CALIBRATION -> screen = AppScreen.CALIBRATION
                            SettingsLink.DOWNLOAD -> openInBrowser(context, DOWNLOAD_PAGE)
                        }
                    },
                    onBack = { screen = AppScreen.CAMERA },
                    modifier = page,
                )

                AppScreen.ASSISTANT -> AssistantScreen(
                    session = host.assistant,
                    catalog = catalog,
                    onUseCombo = { combo ->
                        choose(combo.look)
                        // The suggestion is there to be photographed with.
                        mode = CameraMode.PHOTO
                        screen = AppScreen.CAMERA
                    },
                    onEditPhoto = { uri, combo ->
                        editPhoto = uri
                        editPhotoTime = null
                        editComboId = combo.id
                        screen = AppScreen.EDIT
                    },
                    onBack = { screen = AppScreen.CAMERA },
                )

                AppScreen.UPDATE_LOG -> UpdateLogScreen(
                    updates = AppUpdateLog.entries,
                    installedVersion = version,
                    onBack = { screen = AppScreen.SETTINGS },
                    modifier = page,
                )

                AppScreen.LICENSES -> LicensesScreen(onBack = { screen = AppScreen.SETTINGS }, modifier = page)

                AppScreen.CALIBRATION -> CalibrationDebugScreen(
                    catalog = catalog,
                    selectedCamera = look.camera,
                    selectedFilm = look.film,
                    baseRecipe = baseRecipe,
                    currentRecipe = recipe,
                    onApplyPreviewOverride = { testRecipe = it },
                    onResetOverride = { testRecipe = null },
                    onBack = { screen = AppScreen.SETTINGS },
                )
            }
        }
    }
}

private fun loadTemplates(assets: AssetManager): List<PhotoTemplate> = runCatching {
    assets.open(TemplateCatalog.PATH).bufferedReader().use { it.readText() }
}.map { raw -> TemplateCatalog.parse(raw) { Log.w("RetroCamApp", "Skipped template: $it") } }
    .getOrDefault(emptyList())

/** The app has no internet access of its own; the browser of the phone opens the page. */
private fun openInBrowser(context: Context, address: String) {
    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(address)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        .onFailure { Toast.makeText(context, "Tidak ada peramban di HP ini.", Toast.LENGTH_LONG).show() }
}

private const val DOWNLOAD_PAGE = "https://github.com/Vollzanbel/APP_CAM/releases/latest"
