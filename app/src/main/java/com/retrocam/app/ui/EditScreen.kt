package com.retrocam.app.ui

import android.content.res.Configuration
import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.retrocam.app.effects.CaptureProcessor
import com.retrocam.app.recipe.FavoriteCategory
import com.retrocam.app.recipe.FavoriteIds
import com.retrocam.app.recipe.FinalRecipe
import com.retrocam.app.recipe.RecipeCatalog
import com.retrocam.app.recipe.RecipeCompositor
import com.retrocam.app.storage.PhotoImportMath
import com.retrocam.app.storage.PhotoImporter
import com.retrocam.app.storage.PhotoSaver
import com.retrocam.app.storage.RecipeExifMetadata
import com.retrocam.app.ui.theme.RetroDarkBackground
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Gives a photo from the phone the look of a camera, lens, and film. The result is a new file; the
 * original is only read. Choices made here do not change the camera screen.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@Composable
fun EditScreen(
    photo: Uri,
    /** When the gallery entry was made, for photos whose file does not say when they were taken. */
    galleryTimeMillis: Long?,
    catalog: RecipeCatalog,
    startCameraId: String?,
    startLensId: String?,
    startFilmId: String?,
    favoriteIds: FavoriteIds,
    onToggleFavorite: (FavoriteCategory, String) -> Unit,
    onSaved: () -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val configuration = LocalConfiguration.current
    val landscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val importer = remember(context) { PhotoImporter(context) }
    val processor = remember(context) { CaptureProcessor(context) }
    val saver = remember(context) { PhotoSaver(context) }
    // One at a time: quick choices must not pile up several GPU jobs.
    val renderDispatcher = remember { Dispatchers.Default.limitedParallelism(1) }

    var cameraId by rememberSaveable { mutableStateOf(startCameraId) }
    var lensId by rememberSaveable { mutableStateOf(startLensId) }
    var filmId by rememberSaveable { mutableStateOf(startFilmId) }
    var dateStamp by rememberSaveable { mutableStateOf(false) }
    var pickerTab by rememberSaveable { mutableStateOf<PickerTab?>(PickerTab.COMBO) }

    val camera = catalog.cameras.firstOrNull { it.id == cameraId } ?: catalog.cameras.firstOrNull()
    val lens = catalog.lenses.firstOrNull { it.id == lensId } ?: catalog.lenses.firstOrNull()
    val film = catalog.films.firstOrNull { it.id == filmId } ?: catalog.films.firstOrNull()
    val recipe = remember(camera, lens, film, dateStamp, catalog) {
        val composed = if (camera != null && lens != null && film != null) {
            RecipeCompositor.compose(camera, lens, film, catalog.archetypes, catalog.lookTagMap)
        } else {
            FinalRecipe.NEUTRAL
        }
        composed.copy(dateStampEnabled = dateStamp)
    }

    var source by remember { mutableStateOf<Bitmap?>(null) }
    var takenOn by remember { mutableStateOf<Int?>(null) }
    var hasLook by remember { mutableStateOf(false) }
    var picture by remember { mutableStateOf(EditPicture(working = OPENING)) }
    var saving by remember { mutableStateOf(false) }

    // The whole photo is kept, so its own size is also the output shape.
    fun render(bitmap: Bitmap): Bitmap = processor.process(
        sourceBitmap = bitmap,
        rotationDegrees = 0,
        mirrorHorizontal = false,
        viewportWidth = bitmap.width,
        viewportHeight = bitmap.height,
        recipe = recipe,
        dateYmd = takenOn,
    )

    LaunchedEffect(photo) {
        val loaded = withContext(Dispatchers.IO) {
            takenOn = importer.takenOn(photo) ?: galleryTimeMillis?.let(PhotoImportMath::dateYmd)
            hasLook = importer.hasRetroCamLook(photo)
            importer.load(photo, PhotoImporter.PREVIEW_PIXELS)
        }
        source = loaded
        picture = if (loaded == null) {
            EditPicture(error = "Foto ini tidak bisa dibuka. Pilih foto lain.")
        } else {
            EditPicture(original = loaded.asImageBitmap(), working = APPLYING)
        }
    }

    LaunchedEffect(source, recipe) {
        val bitmap = source ?: return@LaunchedEffect
        picture = picture.copy(working = APPLYING)
        // Several quick choices are worked out once, for the last one.
        delay(RENDER_DELAY_MS)
        val result = withContext(renderDispatcher) { runCatching { render(bitmap) } }
        picture = result.fold(
            onSuccess = { picture.copy(edited = it.asImageBitmap(), working = null, error = null) },
            onFailure = { picture.copy(working = null, error = "Gaya ini gagal diterapkan. Coba pilihan lain.") },
        )
    }

    fun save() {
        if (saving || source == null) return
        saving = true
        picture = picture.copy(working = "Menyimpan foto baru")
        scope.launch {
            val saved = withContext(renderDispatcher) {
                runCatching {
                    val full = importer.load(photo, PhotoImporter.FULL_PIXELS) ?: error("Foto asli tidak bisa dibaca")
                    val edited = try {
                        render(full)
                    } finally {
                        full.recycle()
                    }
                    try {
                        saver.saveJpeg(edited, metadata = RecipeExifMetadata.fromSpecs(camera, lens, film)).getOrThrow()
                    } finally {
                        edited.recycle()
                    }
                }
            }
            saving = false
            picture = picture.copy(working = null)
            saved.fold(
                onSuccess = {
                    Toast.makeText(context, "Foto baru tersimpan. Foto asli tetap ada.", Toast.LENGTH_LONG).show()
                    onSaved()
                },
                onFailure = { t ->
                    Toast.makeText(context, "Gagal menyimpan: ${t.localizedMessage}", Toast.LENGTH_LONG).show()
                },
            )
        }
    }

    BackHandler(enabled = saving || pickerTab != null) { if (!saving) pickerTab = null }

    EditLayout(
        landscape = landscape,
        picture = picture,
        note = if (hasLook) "Foto ini sudah punya gaya RetroCam. Gaya baru ditambahkan di atasnya." else null,
        dateStampEnabled = dateStamp,
        onToggleDateStamp = { dateStamp = !dateStamp },
        onBack = { if (!saving) onBack() },
        modifier = Modifier
            .background(RetroDarkBackground)
            .systemBarsPadding()
            .displayCutoutPadding(),
        controls = {
            val tab = pickerTab
            if (tab != null) {
                PickerSheet(
                    catalog = catalog,
                    tab = tab,
                    onTabChange = { pickerTab = it },
                    selectedCamera = camera,
                    selectedLens = lens,
                    selectedFilm = film,
                    favoriteIds = favoriteIds,
                    onToggleFavorite = onToggleFavorite,
                    onSelectCamera = { cameraId = it.id },
                    onSelectLens = { lensId = it.id },
                    onSelectFilm = { filmId = it.id },
                    onSelectCombo = { combo ->
                        cameraId = combo.cameraId
                        lensId = combo.lensId
                        filmId = combo.filmId
                    },
                    onDismiss = { pickerTab = null },
                    sidePanel = landscape,
                    compact = configuration.screenHeightDp < SMALL_SCREEN_DP,
                )
            } else {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    RecipeSummary(
                        camera = camera,
                        lens = lens,
                        film = film,
                        onOpenPicker = { pickerTab = it },
                        comboActive = catalog.combos.any { it.matches(camera?.id, lens?.id, film?.id) },
                    )
                    PrimaryButton(
                        text = if (saving) "Menyimpan..." else "Simpan sebagai foto baru",
                        onClick = { save() },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
    )
}

private const val RENDER_DELAY_MS = 250L
private const val OPENING = "Membuka foto"
private const val APPLYING = "Menerapkan gaya"
private const val SMALL_SCREEN_DP = 720
