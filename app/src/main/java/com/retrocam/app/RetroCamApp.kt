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
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.LifecycleOwner
import com.retrocam.app.assistant.AssistantSession
import com.retrocam.app.camera.PhotoResult
import com.retrocam.app.camera.ProSettings
import com.retrocam.app.recipe.AppUpdateLog
import com.retrocam.app.recipe.ColorGrade
import com.retrocam.app.recipe.FavoriteCategory
import com.retrocam.app.recipe.FavoritesStore
import com.retrocam.app.recipe.FinalRecipe
import com.retrocam.app.recipe.LookIds
import com.retrocam.app.recipe.LookStrength
import com.retrocam.app.recipe.RecipeRepository
import com.retrocam.app.recipe.SavedLook
import com.retrocam.app.recipe.look
import com.retrocam.app.settings.AppSettings
import com.retrocam.app.settings.SettingsStore
import com.retrocam.app.storage.LutStore
import com.retrocam.app.template.PhotoTemplate
import com.retrocam.app.template.TemplateCatalog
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
import com.retrocam.app.ui.LookState
import com.retrocam.app.ui.ScreenMotion
import com.retrocam.app.ui.SettingsLink
import com.retrocam.app.ui.SettingsScreen
import com.retrocam.app.ui.UpdateLogScreen
import com.retrocam.app.ui.WelcomeScreen
import com.retrocam.app.ui.kit.LocalTouch
import com.retrocam.app.ui.kit.bodyPaint
import com.retrocam.app.ui.layout.LayoutMemory
import com.retrocam.app.ui.layout.LayoutNotes
import com.retrocam.app.ui.layout.LayoutScreen
import com.retrocam.app.ui.layout.LayoutSessions
import com.retrocam.app.ui.layout.LayoutShelf
import com.retrocam.app.ui.layout.credit
import com.retrocam.app.ui.layout.rememberLayoutSamples
import com.retrocam.app.ui.pro.DeskState
import com.retrocam.app.ui.pro.rememberGradeShelf
import com.retrocam.app.ui.recipe
import com.retrocam.app.ui.theme.Finish
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop

private enum class AppScreen { CAMERA, GALLERY, EDIT, LAYOUT, SETTINGS, UPDATE_LOG, LICENSES, CALIBRATION, ASSISTANT }

/** What belongs to the activity and outlives a single screen. */
class AppHost(
    val owner: LifecycleOwner,
    val store: SettingsStore,
    val layouts: LayoutSessions,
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

    val lutStore = remember { LutStore(context) }
    val colourTables = remember(lutStore) { lutStore::load }

    val looks = rememberSaveable(saver = LookState.saver(catalog)) { LookState(catalog, saved.look) }
    val desk = rememberSaveable(saver = DeskState.saver) { DeskState() }
    val shelf = rememberGradeShelf(saved.ownGrades, host.store::saveOwnGrades, lutStore)
    val layoutMemory = remember { LayoutMemory(saved.layouts, saved.captions) { host.store.saveLayoutMemory(it.layouts, it.captions) } }
    val layoutSamples = rememberLayoutSamples()
    var favorites by remember { mutableStateOf(favoritesStore.load()) }
    var settings by remember { mutableStateOf(saved.settings) }
    var mode by rememberSaveable { mutableStateOf(CameraMode.PHOTO) }
    var pro by remember { mutableStateOf(ProSettings()) }
    // The date stamp as the user set it for one camera model; every other model decides for itself.
    var dateStamp by rememberSaveable { mutableStateOf<Pair<String, Boolean>?>(null) }
    var frameRatio by remember { mutableStateOf(saved.frameRatio) }
    var photoResultKnown by rememberSaveable { mutableStateOf(saved.photoResultKnown) }
    var tipsSeen by remember { mutableStateOf(saved.tipsSeen) }
    var showWelcome by rememberSaveable { mutableStateOf(!saved.welcomeSeen) }
    // Values under test last until something about the look changes.
    var testRecipe by remember(looks.ids, looks.strength, looks.bench.grade) { mutableStateOf<FinalRecipe?>(null) }

    var screen by rememberSaveable { mutableStateOf(AppScreen.CAMERA) }
    var editPhoto by rememberSaveable { mutableStateOf<Uri?>(null) }
    // Look the assistant suggested for the photo being edited; null starts with the camera's look.
    var editComboId by rememberSaveable { mutableStateOf<String?>(null) }
    var editPhotoTime by rememberSaveable { mutableStateOf<Long?>(null) }
    // The photo a layout is started with; null when photos are chosen there.
    var layoutPhoto by rememberSaveable { mutableStateOf<Uri?>(null) }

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
    val look = looks.choice(favorites, toggleFavorite)
    val ownStamp = dateStamp?.takeIf { it.first == looks.ids.camera }?.second
    val baseRecipe = remember(looks.ids, looks.strength, looks.bench.grade, ownStamp) {
        val composed = look.recipe()
        ownStamp?.let { composed.copy(dateStampEnabled = it) } ?: composed
    }
    val recipe = testRecipe ?: baseRecipe
    val layouts = remember(templates, layoutSamples, looks.ids, look.grade.isNeutral) {
        LayoutShelf(templates, layoutMemory, layoutSamples, LayoutNotes.of(listOfNotNull(look.credit()), catalog))
    }

    // A turning ring changes the look many times a second; what it ends at is kept.
    LaunchedEffect(looks) {
        snapshotFlow { looks.saved() }.drop(1).collectLatest {
            delay(SAVE_PAUSE_MS)
            host.store.saveLook(it)
        }
    }

    SideEffect {
        host.touch.sounds = settings.sounds
        host.touch.vibration = settings.vibration
        host.onVolumeKeys(settings.volumeShutter && screen == AppScreen.CAMERA && !showWelcome)
    }
    // A layout that was not finished before the app was closed is still there.
    LaunchedEffect(host) {
        host.layouts.camera.restore(templates)
        host.layouts.gallery.restore(templates)
    }
    // The camera and the assistant would otherwise share the graphics chip for results nobody sees.
    LaunchedEffect(screen) { if (screen == AppScreen.CAMERA) host.assistant.stop() }

    // Declared before the screens so their own handlers (photo viewer, picker) win.
    BackHandler(enabled = screen != AppScreen.CAMERA) {
        screen = when (screen) {
            AppScreen.CALIBRATION, AppScreen.UPDATE_LOG, AppScreen.LICENSES -> AppScreen.SETTINGS
            AppScreen.EDIT -> if (editComboId == null) AppScreen.GALLERY else AppScreen.ASSISTANT
            AppScreen.LAYOUT -> AppScreen.GALLERY
            else -> AppScreen.CAMERA
        }
    }

    CompositionLocalProvider(LocalTouch provides host.touch) {
        ScreenMotion(key = if (showWelcome) "welcome" else screen, enabled = !showWelcome && screen != AppScreen.CAMERA) {
            val page = Modifier.bodyPaint().systemBarsPadding().displayCutoutPadding()
            if (showWelcome) {
                WelcomeScreen(
                    catalog = catalog,
                    layouts = layouts,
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
                    onSettings = { change(it) },
                    desk = desk,
                    bench = looks.bench,
                    shelf = shelf,
                    colourTables = colourTables,
                    onToggleDateStamp = {
                        val next = !recipe.dateStampEnabled
                        dateStamp = looks.ids.camera to next
                        testRecipe = testRecipe?.copy(dateStampEnabled = next)
                    },
                    frameRatio = frameRatio,
                    onFrameRatio = {
                        frameRatio = it
                        host.store.saveFrameRatio(it)
                    },
                    layouts = layouts,
                    layoutSession = host.layouts.camera,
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
                        looks.take(LookIds(metadata.cameraId, metadata.lensId, metadata.filmId), metadata.grade ?: ColorGrade.NEUTRAL)
                        looks.strength = LookStrength.decode(metadata.strength)
                        screen = AppScreen.CAMERA
                    },
                    onEditPhoto = { uri, time ->
                        editPhoto = uri
                        editPhotoTime = time
                        editComboId = null
                        screen = AppScreen.EDIT
                    },
                    onArrange = { uri ->
                        layoutPhoto = uri
                        screen = AppScreen.LAYOUT
                    },
                    onBack = { screen = AppScreen.CAMERA },
                )

                AppScreen.LAYOUT -> LayoutScreen(
                    session = host.layouts.gallery,
                    shelf = layouts,
                    catalog = catalog,
                    photo = layoutPhoto,
                    tipsSeen = tipsSeen,
                    onTipSeen = { tipSeen(it) },
                    onSaved = { screen = AppScreen.GALLERY },
                    onBack = { screen = AppScreen.GALLERY },
                )

                AppScreen.EDIT -> editPhoto?.let { uri ->
                    val combo = catalog.combos.firstOrNull { it.id == editComboId }
                    EditScreen(
                        photo = uri,
                        galleryTimeMillis = editPhotoTime,
                        catalog = catalog,
                        start = combo?.let { SavedLook(it.look) } ?: looks.saved(),
                        favorites = favorites,
                        onToggleFavorite = toggleFavorite,
                        shelf = shelf,
                        colourTables = colourTables,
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
                        looks.take(combo.look)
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
                    colourTables = colourTables,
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

private const val SAVE_PAUSE_MS = 400L
private const val DOWNLOAD_PAGE = "https://github.com/Vollzanbel/APP_CAM/releases/latest"
